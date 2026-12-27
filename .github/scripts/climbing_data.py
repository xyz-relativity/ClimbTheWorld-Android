#!/usr/bin/env python3
"""Writes the climbing data of the whole world, from OpenStreetMap, to one file.

climbing.json.gz has the elements the app downloads for a country (OsmUtils.buildCountryQuery), for
all countries at once, in the format of an Overpass answer. Each element also has "countries", the
ISO 3166-1 codes of the countries whose download it is part of. climbing-info.json tells how old the
data is and what is in it, without downloading it.

The data comes from Postpass (https://postpass.geofabrik.de), an SQL database of OpenStreetMap that
is updated every few minutes. It is a free service: the queries go one at a time, use its indexes
where there is one, and name who is asking. Only the nodes of closed ways are looked up in Overpass,
by the ID of the way, as Postpass has no place for them.
"""

import argparse
import collections
import gzip
import hashlib
import json
import pathlib
import re
import sys
import time
import urllib.error
import urllib.parse
import urllib.request

POSTPASS = "https://postpass.geofabrik.de/api/interpreter"
TAGINFO = "https://taginfo.openstreetmap.org/api/4/key/values"
# Asked in turn, each for the ways the ones before it did not have: a server with a database for each
# region, starting with Europe, then one with the whole world, which is often too busy to answer.
OVERPASS = tuple(f"https://ovp.dresel.systems/{region}/interpreter" for region in (
    "api", "api-na", "api-as", "api-af", "api-oc", "api-sa", "api-ca")) + (
    "https://overpass.private.coffee/api/interpreter",)
TIMEOUT_SECONDS = 300
OVERPASS_TIMEOUT_SECONDS = 60
RETRY_WAITS_SECONDS = (60, 180)

DATA_FILE = "climbing.json.gz"
INFO_FILE = "climbing-info.json"
COPYRIGHT = ("The data included in this document is from www.openstreetmap.org. "
             "The data is made available under ODbL.")

# The rules of OsmUtils.buildCountryQuery, which have to stay the same as there.
SPORT_CLIMBING = r"(^|;) *climbing *(;|$)"
CLIMBING_NODES = {"route_bottom", "route_top", "route", "crag", "boulder"}
CLIMBING_WAYS = {"route", "boulder"}
FACILITY_LEISURE = {"sports_centre", "sports_hall", "pitch"}

MEMBER_TYPES = {"N": "node", "W": "way", "R": "relation"}
TYPE_ORDER = ("node", "way", "relation")

# A new file that lost more than this is taken for a fault of the source, such as a country whose
# border is broken in OpenStreetMap for a while, and is not published.
MAX_LOSS = 0.1
MAX_COUNTRY_LOSS = 0.3
MIN_COUNTRY_ELEMENTS = 20
# The closed ways whose nodes may stay unknown, as one just changed, before the run fails.
MAX_UNKNOWN_OUTLINES = 0.05


class Failure(Exception):
    pass


# --- Asking the servers ---

class Source:
    """Asks the servers, and keeps their answers in a folder, if given one, to work from later."""

    def __init__(self, user_agent, raw):
        self.user_agent = user_agent
        self.raw = raw
        self.timestamps = []

    def postpass(self, name, sql):
        form = urllib.parse.urlencode({"options[geojson]": "false", "data": sql}).encode()
        answer = self._answer(name, urllib.request.Request(POSTPASS, data=form), "result")
        # When the data was last updated, not when it was asked for.
        self.timestamps.append(answer["postpass_properties"]["timestamp"])
        return answer["result"]

    def climbing_sports(self):
        """The values of sport on ways that have climbing in them, such as "climbing;fitness"."""
        values = set()
        page = 1
        while True:
            query = urllib.parse.urlencode({"key": "sport", "query": "climbing", "filter": "ways",
                                            "sortname": "value", "sortorder": "asc",
                                            "page": page, "rp": 999})
            answer = self._answer(f"sports-{page}", urllib.request.Request(f"{TAGINFO}?{query}"),
                                  "data")
            values.update(item["value"] for item in answer["data"])
            if page * 999 >= answer["total"]:
                return sorted(value for value in values if is_climbing_sport(value))
            page += 1

    def way_nodes(self, way_ids):
        """The place of the nodes of these ways, by node ID, from the first servers that have them."""
        places = {}
        missing = set(way_ids)
        for index, server in enumerate(OVERPASS):
            if not missing:
                break
            ids = ",".join(map(str, sorted(missing)))
            query = f"[out:json][timeout:{OVERPASS_TIMEOUT_SECONDS}];way(id:{ids});out skel;node(w);out skel;"
            request = urllib.request.Request(server, urllib.parse.urlencode({"data": query}).encode())
            try:
                answer = self._answer(f"outlines-{index}", request, "elements",
                                      OVERPASS_TIMEOUT_SECONDS + 10, ())
            except Failure as failure:
                print(f"{server}: {failure}", file=sys.stderr)
                continue
            if "runtime error" in answer.get("remark", ""):
                print(f"{server}: {answer['remark']}", file=sys.stderr)
                continue
            for element in answer["elements"]:
                if element["type"] == "node":
                    places[element["id"]] = (element["lat"], element["lon"])
                else:
                    missing.discard(element["id"])
        return places

    def _answer(self, name, request, content, timeout=TIMEOUT_SECONDS, waits=RETRY_WAITS_SECONDS):
        kept = self.raw / f"{name}.json" if self.raw else None
        if kept and kept.exists():
            return json.loads(kept.read_bytes())
        started = time.monotonic()
        body = self._fetch(name, request, timeout, waits)
        try:
            answer = json.loads(body)
        except ValueError:
            answer = {}
        if content not in answer:
            raise Failure(f"{name}: no {content} in the answer: {body[:300]!r}")
        print(f"{name}: {len(answer[content])} rows, {len(body) / 1e6:.1f} MB, "
              f"{time.monotonic() - started:.0f} s", file=sys.stderr)
        if kept:
            kept.write_bytes(body)
        return answer

    def _fetch(self, name, request, timeout, waits):
        request.add_header("User-Agent", self.user_agent)
        request.add_header("Accept-Encoding", "gzip")
        for wait in (*waits, None):
            try:
                with urllib.request.urlopen(request, timeout=timeout) as response:
                    body = response.read()
                    if response.headers.get("Content-Encoding") == "gzip":
                        body = gzip.decompress(body)
                    return body
            except urllib.error.HTTPError as error:
                problem = f"HTTP {error.code}: {error.read()[:300]!r}"
                # The server refuses the request itself, so asking again changes nothing.
                if error.code < 500 and error.code != 429:
                    wait = None
            except (OSError, EOFError) as error:
                problem = str(error)
            if wait is None:
                raise Failure(f"{name}: {problem}")
            print(f"{name}: {problem}, trying again in {wait} s", file=sys.stderr)
            time.sleep(wait)


def literal(text):
    return "'" + text.replace("'", "''") + "'"


def queries(climbing_sports):
    """The SQL for each part of the data."""
    def values(items):
        return "(" + ", ".join(map(literal, sorted(items))) + ")"

    sport = f"tags->>'sport' ~ {literal(SPORT_CLIMBING)}"
    # Few points and lines have a sport, so their index on tag keys is enough. Millions of areas do,
    # and going through them takes minutes, so those are found by the exact values of the sport.
    by_key = "(tags ? 'climbing' OR tags ? 'sport')"
    by_value = "(" + " OR ".join(["tags ? 'climbing'"] + [
        "tags @> " + literal(json.dumps({"sport": value}, ensure_ascii=False))
        for value in climbing_sports]) + ")"
    # What build_elements() may use of what those find.
    node = f"FROM postpass_point WHERE {by_key} AND (tags->>'climbing' IN {values(CLIMBING_NODES)} OR {sport})"
    is_route = f"tags->>'climbing' IN {values(CLIMBING_WAYS)}"
    way = (f"osm_type = 'W' AND ({is_route} OR {sport} AND (tags->>'leisure' IN {values(FACILITY_LEISURE)}"
           f" OR tags->>'tower:type' = 'climbing' OR tags ? 'building'))")
    line = f"FROM postpass_line WHERE {by_key} AND {way}"
    area = f"FROM postpass_polygon WHERE {by_value} AND {way}"
    return {
        "nodes": f"SELECT osm_id AS id, ST_Y(geom) AS lat, ST_X(geom) AS lon, tags {node}",
        "ways": f"""
            SELECT g.osm_id AS id, g.tags, w.nodes,
                (ST_YMin(g.geom) + ST_YMax(g.geom)) / 2 AS lat,
                (ST_XMin(g.geom) + ST_XMax(g.geom)) / 2 AS lon,
                CASE WHEN {is_route.replace("tags", "g.tags")} THEN ST_AsGeoJSON(g.geom, 7)::json END AS shape
            FROM (SELECT osm_id, tags, geom {line} UNION ALL SELECT osm_id, tags, geom {area}) g
            JOIN planet_osm_ways w ON w.id = g.osm_id""",
        # The nodes with tags of the route ways, whatever the tags, as the app may edit them.
        "way-nodes": f"""
            SELECT p.osm_id AS id, ST_Y(p.geom) AS lat, ST_X(p.geom) AS lon, p.tags
            FROM (SELECT osm_id FROM postpass_line WHERE tags ? 'climbing' AND osm_type = 'W' AND {is_route}
                UNION ALL SELECT osm_id FROM postpass_polygon
                WHERE tags ? 'climbing' AND osm_type = 'W' AND {is_route}) g
            JOIN planet_osm_ways w ON w.id = g.osm_id
            CROSS JOIN LATERAL unnest(w.nodes) AS n(id)
            JOIN postpass_point p ON p.osm_type = 'N' AND p.osm_id = n.id""",
        # There is no index on the tags of relations, so this one reads them all.
        "relations": f"SELECT id, members, tags FROM planet_osm_rels WHERE tags ? 'climbing' OR {sport}",
        # The exact borders, from the same relations as the areas of the app's query. A border is
        # large, so its box, kept apart, first leaves out what is nowhere near.
        "countries": f"""
            WITH country AS MATERIALIZED (SELECT tags->>'ISO3166-1' AS iso, geom, ST_Envelope(geom) AS box
                FROM postpass_polygon WHERE tags ? 'ISO3166-1'),
            element AS MATERIALIZED (SELECT 'node' AS type, osm_id, geom {node}
                UNION ALL SELECT 'way', osm_id, geom {line}
                UNION ALL SELECT 'way', osm_id, geom {area})
            SELECT country.iso, inside.type, inside.ids FROM country LEFT JOIN LATERAL (
                SELECT element.type, array_agg(element.osm_id) AS ids FROM element
                WHERE country.box && element.geom AND ST_Intersects(country.geom, element.geom)
                GROUP BY element.type) inside ON true""",
    }


# --- Putting the elements together ---

def is_climbing_sport(sport):
    return re.search(SPORT_CLIMBING, sport) is not None


def is_facility(tags, building_counts):
    return is_climbing_sport(tags.get("sport", "")) and (
        tags.get("leisure") in FACILITY_LEISURE
        or tags.get("tower:type") == "climbing"
        or building_counts and tags.get("building", "no") != "no")


def way_points(way):
    """The points of the shape of a way, as places, or None if it is not a single line or outline."""
    shape = way["shape"]
    points = shape["coordinates"]
    # The parts of a multi shape, then the rings of an area.
    for _ in range({"LineString": 0, "MultiLineString": 1, "Polygon": 1, "MultiPolygon": 2}[shape["type"]]):
        if len(points) != 1:
            return None
        points = points[0]
    return [(round(lat, 7), round(lon, 7)) for lon, lat in points]


def is_outline(way):
    return way["shape"] is not None and way["shape"]["type"].endswith("Polygon")


def pair_nodes(way, known, outline_nodes):
    """The place of each node of a route way, or None when that is not certain.

    Postpass has no place for a node without tags. The points of a line are its nodes, in order, but
    two nodes at one place make a single point, so then the numbers differ. The points of an area may
    start at any of its nodes, and go either way around, so those of its nodes come from Overpass,
    which may be a day behind: they have to be the same points. A wrong place must never get out, as
    the app could upload it.
    """
    points = way_points(way)
    if points is None:
        return None
    node_ids = way["nodes"]
    if is_outline(way):
        if not all(node_id in outline_nodes for node_id in node_ids):
            return None
        places = {node_id: tuple(round(value, 7) for value in outline_nodes[node_id])
                  for node_id in node_ids}
        if set(places.values()) != set(points):
            return None
    else:
        if len(points) != len(node_ids):
            return None
        places = {}
        for node_id, place in zip(node_ids, points):
            if places.setdefault(node_id, place) != place:
                return None
    if any(node_id in known and not same_place(place, known[node_id])
           for node_id, place in places.items()):
        return None
    return places


def same_place(place, node):
    return abs(place[0] - node["lat"]) < 2e-7 and abs(place[1] - node["lon"]) < 2e-7


def relation_members(relation):
    return [{"type": MEMBER_TYPES[member["type"]], "ref": member["ref"], "role": member["role"]}
            for member in relation["members"]]


def build_elements(data, outline_nodes):
    """The elements of the file, and the IDs of the route ways whose nodes are not known.

    :param data: the answers to queries()
    :param outline_nodes: the places of the nodes of the closed route ways, by node ID
    """
    codes = collections.defaultdict(set)
    for row in data["countries"]:
        for osm_id in row["ids"] or ():
            codes[row["type"], osm_id].add(row["iso"].strip().upper())

    known = {}
    for node in data["nodes"] + data["way-nodes"]:
        known[node["id"]] = node
    elements = {}

    def add_node(osm_id, lat, lon, tags, countries):
        element = elements.setdefault(("node", osm_id), {
            "type": "node", "id": osm_id, "lat": round(lat, 7), "lon": round(lon, 7),
            **({"tags": tags} if tags else {}), "countries": set()})
        element["countries"] |= countries

    # What the crags and areas are found from. Named or not, but only named nodes have a pin.
    seeds = set()
    for node in data["nodes"]:
        tags = node["tags"]
        key = ("node", node["id"])
        climbing = tags.get("climbing") in CLIMBING_NODES
        if climbing:
            seeds.add(key)
        if "name" in tags and (climbing or is_facility(tags, building_counts=False)):
            add_node(node["id"], node["lat"], node["lon"], tags, codes[key])

    without_nodes = []
    for way in data["ways"]:
        tags = way["tags"]
        key = ("way", way["id"])
        route = tags.get("climbing") in CLIMBING_WAYS
        if not route and not is_facility(tags, building_counts=True):
            continue
        element = {"type": "way", "id": way["id"], "nodes": way["nodes"], "tags": tags,
                   "countries": set(codes[key])}
        places = None
        if route:
            seeds.add(key)
            places = pair_nodes(way, known, outline_nodes)
            if places is None:
                without_nodes.append(way["id"])
        if places is None:
            # The app puts a way none of whose nodes it has at its center.
            element["center"] = {"lat": round(way["lat"], 7), "lon": round(way["lon"], 7)}
        else:
            for node_id, (lat, lon) in places.items():
                add_node(node_id, lat, lon, known.get(node_id, {}).get("tags"), codes[key])
        elements[key] = element

    # The relations of the routes, then those holding them, in the countries of what they hold.
    relations = {("relation", relation["id"]): relation for relation in data["relations"]}
    parents = collections.defaultdict(set)
    found = {}
    pending = []
    for key, relation in relations.items():
        for member in relation_members(relation):
            member_key = (member["type"], member["ref"])
            if member_key in seeds:
                found.setdefault(key, set()).update(codes[member_key])
            elif member_key in relations:
                parents[member_key].add(key)
    pending.extend(found)
    while pending:
        key = pending.pop()
        for parent in parents[key]:
            if parent not in found or not found[key] <= found[parent]:
                found.setdefault(parent, set()).update(found[key])
                pending.append(parent)
    for key, countries in found.items():
        relation = relations[key]
        elements[key] = {"type": "relation", "id": relation["id"],
                         "members": relation_members(relation), "tags": relation["tags"],
                         "countries": countries}

    result = sorted(elements.values(), key=lambda item: (TYPE_ORDER.index(item["type"]), item["id"]))
    for element in result:
        element["countries"] = sorted(element["countries"])
    return result, without_nodes


# --- Checking and writing ---

def describe(elements, timestamp):
    types = collections.Counter(element["type"] for element in elements)
    countries = collections.Counter(code for element in elements for code in element["countries"])
    return {"timestamp": timestamp, "copyright": COPYRIGHT, "file": DATA_FILE,
            "elements": {name: types[name] for name in TYPE_ORDER},
            "countries": dict(sorted(countries.items()))}


def losses(previous, info):
    """What went missing since the previous file, more than mappers would take out in a day."""
    found = []
    for name, before in previous["elements"].items():
        now = info["elements"].get(name, 0)
        if now < before * (1 - MAX_LOSS):
            found.append(f"{name}s: {before} before, {now} now")
    for code, before in previous["countries"].items():
        now = info["countries"].get(code, 0)
        if before >= MIN_COUNTRY_ELEMENTS and now < before * (1 - MAX_COUNTRY_LOSS):
            found.append(f"{code}: {before} before, {now} now")
    return found


def load_previous(location, user_agent):
    """The info of the published file, or None if there is none yet."""
    if not location.startswith("https://"):
        return json.loads(pathlib.Path(location).read_bytes())
    request = urllib.request.Request(location, headers={"User-Agent": user_agent})
    try:
        with urllib.request.urlopen(request, timeout=60) as response:
            return json.loads(response.read())
    except urllib.error.HTTPError as error:
        if error.code == 404:
            return None
        raise Failure(f"The published file cannot be compared with: HTTP {error.code}") from error
    except OSError as error:
        raise Failure(f"The published file cannot be compared with: {error}") from error


def write(folder, elements, info):
    content = json.dumps({"version": 0.6, "generator": "ClimbTheWorld",
                          "osm3s": {"timestamp_osm_base": info["timestamp"], "copyright": COPYRIGHT},
                          "elements": elements}, ensure_ascii=False, separators=(",", ":")).encode()
    # No time in the header, so the same data always makes the same file.
    packed = gzip.compress(content, 9, mtime=0)
    info.update(size=len(packed), unpackedSize=len(content), sha256=hashlib.sha256(packed).hexdigest())
    folder.mkdir(parents=True, exist_ok=True)
    (folder / DATA_FILE).write_bytes(packed)
    (folder / INFO_FILE).write_text(json.dumps(info, indent=1) + "\n")


def summary(info, elements, without_nodes, no_border):
    nowhere = sum(not element["countries"] for element in elements)
    largest = sorted(info["countries"].items(), key=lambda item: -item[1])[:15]
    lines = ["## Climbing data", "",
             f"- Data as of {info['timestamp']}",
             f"- {info['size'] / 1e6:.2f} MB, {info['unpackedSize'] / 1e6:.1f} MB unpacked",
             "- " + ", ".join(f"{count} {name}s" for name, count in info["elements"].items()),
             f"- {len(info['countries'])} countries with climbing, {nowhere} elements in none",
             f"- {len(without_nodes)} route ways placed by their center, as their nodes are not known"
             + (": " + ", ".join(map(str, without_nodes[:20])) if without_nodes else "")]
    if no_border:
        lines.append(f"- No border found for: {', '.join(no_border)}")
    lines += ["", "| Country | Elements |", "|---|---|"]
    lines += [f"| {code} | {count} |" for code, count in largest]
    return "\n".join(lines)


def main():
    parser = argparse.ArgumentParser(description=__doc__.split("\n", maxsplit=1)[0])
    parser.add_argument("--out", type=pathlib.Path, required=True, help="folder to write the files to")
    parser.add_argument("--user-agent", required=True,
                        help="who is asking, which the servers require, with a way to reach them")
    parser.add_argument("--countries", type=pathlib.Path,
                        help="the app's country_bbox.csv, to report the countries with no border")
    parser.add_argument("--previous", help="file or https address of the published " + INFO_FILE)
    parser.add_argument("--accept-losses", action="store_true",
                        help="write the files even if much is missing since the previous ones")
    parser.add_argument("--raw", type=pathlib.Path,
                        help="folder to keep the answers of the servers in, and to reuse them from")
    options = parser.parse_args()
    if options.raw:
        options.raw.mkdir(parents=True, exist_ok=True)

    previous = load_previous(options.previous, options.user_agent) if options.previous else None
    source = Source(options.user_agent, options.raw)
    data = {name: source.postpass(name, sql)
            for name, sql in queries(source.climbing_sports()).items()}
    outlines = [way["id"] for way in data["ways"] if is_outline(way)]
    elements, without_nodes = build_elements(data, source.way_nodes(outlines))
    unknown = set(outlines) & set(without_nodes)
    if len(unknown) > len(outlines) * MAX_UNKNOWN_OUTLINES:
        raise Failure(f"The nodes of {len(unknown)} of the {len(outlines)} closed ways are not known")
    info = describe(elements, min(source.timestamps))
    if not all(info["elements"].values()):
        raise Failure(f"A kind of element is missing altogether: {info['elements']}")
    if previous and not options.accept_losses:
        found = losses(previous, info)
        if found:
            raise Failure("Too much is missing since the published file: " + "; ".join(found))

    no_border = []
    if options.countries:
        borders = {row["iso"].strip().upper() for row in data["countries"]}
        rows = options.countries.read_text(encoding="utf-8").splitlines()[1:]
        no_border = sorted({row.split(",")[0] for row in rows if row.strip()} - borders)
    write(options.out, elements, info)
    print(summary(info, elements, without_nodes, no_border))


if __name__ == "__main__":
    try:
        main()
    except Failure as failure:
        sys.exit(f"::error::{failure}")
