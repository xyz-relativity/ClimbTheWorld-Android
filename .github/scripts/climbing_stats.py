"""Writes the page about the climbing data, with its figures for the world and for each country.

Routes are counted as the app counts those of a crag (ClimbingRouteCounter), and their grades are
read as it reads them (GradeSystem), with the grade table and the country names of its source.
"""

import collections
import json
import pathlib
import re
import unicodedata

from climbing_tags import GRADE_PREFIX, feature

TEMPLATE = pathlib.Path(__file__).with_name("climbing_page.html")
PLACEHOLDER = "{{STATS}}"

# The climbing:<style> tags of GeoNode.ClimbingStyle.
STYLES = ("sport", "trad", "multipitch", "toprope", "boulder", "ice", "mixed", "deepwater")
# What else is worth mapping about a route, each with the tags that tell it.
DETAILS = (
    ("Length", ("climbing:length",)),
    ("Bolts", ("climbing:bolts", "climbing:bolted")),
    ("Photo", ("wikimedia_commons", "image")),
    ("Website", ("website", "contact:website")),
    ("Description", ("description",)),
)
# The columns of GradeConverter.GRADE_TABLE: the name, the names of the system in climbing:grade:* and
# the field with the other ways to write its grades.
GRADE_SYSTEMS = (
    ("UIAA", ("uiaa",), None),
    ("UK technical", ("british_technical",), None),
    ("UK adjectival", ("british_adjectival",), "ukAdjGradeAliases"),
    ("French", ("french",), "frenchGradeAliases"),
    ("Saxon", ("saxon",), "saxonGradeAliases"),
    ("Nordic", ("norwegian",), None),
    ("Polish", ("polish",), "polishGradeAliases"),
    ("YDS", ("yds_class", "yds"), "yds"),
    ("V-scale", ("hueco",), "v"),
    ("Font", ("font", "fb", "fontainebleau"), "fontGradeAliases"),
)


class GradeTable:
    """The grade table of the app, whose rows are what the grades of all systems convert by."""

    def __init__(self, app):
        source = (app / "java/com/climbtheworld/app/converter/GradeConverter.java").read_text("utf-8")
        table = re.search(r"GRADE_TABLE = \{(.*?)\n\t\};", source, re.DOTALL).group(1)
        rows = [re.findall(r'"([^"]*)"', line.partition("//")[0]) for line in table.splitlines()]
        self.rows = [row for row in rows if row]
        if any(len(row) != len(GRADE_SYSTEMS) for row in self.rows):
            raise ValueError("The grade table of the app has other columns than GRADE_SYSTEMS")
        self._systems = {}
        for column, (_, keys, aliases) in enumerate(GRADE_SYSTEMS):
            grades = {}
            for index, row in enumerate(self.rows):
                if row[column]:
                    grades.setdefault(row[column].lower(), index)
            for written, meant in self._aliases(source, aliases):
                if meant.lower() in grades:
                    grades.setdefault(written.lower(), grades[meant.lower()])
            for key in keys:
                self._systems[key] = grades

    @staticmethod
    def _aliases(source, name):
        if name == "yds":
            pairs = [(f"5.{grade}{sign}", f"5.{grade}") for grade in range(10) for sign in "-+"]
            return pairs + [(f"5.{grade}{written}", f"5.{grade}{meant}") for grade in range(10, 16)
                            for written, meant in (("", "b"), ("-", "a"), ("+", "d"))]
        if name == "v":
            return [(f"V{grade}{sign}", f"V{grade}") for grade in range(1, 19) for sign in "-+"]
        if name is None:
            return []
        values = re.findall(r'"([^"]*)"', re.search(name + r" = new String\[]\{(.*?)};", source,
                                                    re.DOTALL).group(1))
        return list(zip(values[::2], values[1::2]))

    def row(self, tags):
        """The row of the grade of a route, or None: its UIAA grade before that of another system."""
        found = None
        for key in sorted(tags):
            parts = key.lower().split(":")
            if len(parts) != 3 or not key.lower().startswith(GRADE_PREFIX):
                continue
            row = self._row_of(self._systems.get(parts[2], {}), tags[key].strip().lower())
            if row is not None and parts[2] == "uiaa":
                return row
            if found is None:
                found = row
        return found

    @staticmethod
    def _row_of(grades, grade):
        easier, slash, harder = (part.strip() for part in grade.partition("/"))
        if grade in grades or not slash:
            return grades.get(grade)
        # Between two grades it is the harder one, which may be only the end of the easier one, like
        # the c of 5.10b/c.
        candidates = [harder] + [easier[:keep] + harder for keep in range(len(easier), 0, -1)]
        rows = [grades[easier]] if easier in grades else []
        rows += [grades[candidate] for candidate in candidates if candidate in grades][:1]
        return max(rows, default=None)


def normalize(name):
    decomposed = unicodedata.normalize("NFD", name.strip())
    return "".join(letter for letter in decomposed if not unicodedata.combining(letter)).lower()


def find_routes(elements):
    """The elements to count as routes, one for each route however many elements it is mapped with."""
    by_key = {(element["type"], element["id"]): element for element in elements}
    parts = set()

    def add_parts(element):
        if element["type"] == "way":
            keys = [("node", osm_id) for osm_id in element["nodes"]]
        else:
            keys = [(member["type"], member["ref"]) for member in element.get("members", ())]
        for key in keys:
            if key not in parts:
                parts.add(key)
                if key in by_key:
                    add_parts(by_key[key])

    # Relations before the ways that may be their pitches, and ways before their nodes.
    routes = []
    tops = []
    for kind in ("relation", "way", "node"):
        for element in elements:
            if (element["type"] != kind or (kind, element["id"]) in parts
                    or feature(element) != "route"):
                continue
            if element["tags"]["climbing"] == "route_top":
                tops.append(element)
                continue
            routes.append(element)
            if kind != "node":
                add_parts(element)

    # Only its name links a top to its route, so it is a route of its own if no other has its name.
    names = {(code, normalize(route["tags"].get("name", ""))) for route in routes
             for code in route["countries"]}
    for top in tops:
        name = normalize(top["tags"].get("name", ""))
        if name and not any((code, name) in names for code in top["countries"]):
            routes.append(top)
    return routes


def is_tagged(tags, style):
    return tags.get(f"climbing:{style}", "no").lower() != "no"


def count(elements, table):
    """The figures of the world, under None, and of each country, by its code."""
    figures = collections.defaultdict(lambda: {
        "routes": 0, "crags": 0, "areas": 0, "artificial": 0, "graded": 0, "styled": 0,
        "grades": [0] * len(table.rows), "styles": [0] * len(STYLES), "details": [0] * len(DETAILS)})
    names = {"crag": "crags", "area": "areas", "artificial": "artificial"}
    for element in elements:
        name = names.get(feature(element))
        if name:
            for code in (None, *element["countries"]):
                figures[code][name] += 1
    for route in find_routes(elements):
        tags = route["tags"]
        row = table.row(tags)
        styles = [index for index, style in enumerate(STYLES) if is_tagged(tags, style)]
        details = [index for index, (_, keys) in enumerate(DETAILS) if any(key in tags for key in keys)]
        for code in (None, *route["countries"]):
            country = figures[code]
            country["routes"] += 1
            country["graded"] += row is not None
            country["styled"] += bool(styles)
            if row is not None:
                country["grades"][row] += 1
            for style in styles:
                country["styles"][style] += 1
            for detail in details:
                country["details"][detail] += 1
    return figures


def country_names(app):
    """The names of the countries of the app, by code."""
    lines = (app / "res/raw/country_bbox.csv").read_text("utf-8").splitlines()[1:]
    return {line.split(",")[0]: line.split(",")[1] for line in lines if line.strip()}


def page(elements, info, app):
    """The page, as HTML that needs nothing but the data files next to it."""
    table = GradeTable(app)
    figures = count(elements, table)
    names = country_names(app)
    stats = {
        "timestamp": info["timestamp"], "size": info["size"], "file": info["file"],
        "allCountries": len(names),
        "styles": STYLES, "details": [name for name, _ in DETAILS],
        "scales": [{"name": name, "grades": [row[column] for row in table.rows]}
                   for column, (name, _, _) in enumerate(GRADE_SYSTEMS)],
        "world": figures.pop(None),
        "countries": [{"code": code, "name": names[code], **country}
                      for code, country in sorted(figures.items()) if code in names],
    }
    # A < could end the script element the figures are in.
    content = json.dumps(stats, ensure_ascii=False, separators=(",", ":")).replace("<", "\\u003c")
    template = TEMPLATE.read_text("utf-8")
    if template.count(PLACEHOLDER) != 1:
        raise ValueError(f"{TEMPLATE.name} has to have {PLACEHOLDER} once")
    return template.replace(PLACEHOLDER, content)
