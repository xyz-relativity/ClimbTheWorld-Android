"""Tests of climbing_data.py, without asking the servers: python3 -m unittest discover .github/scripts"""

import contextlib
import io
import json
import pathlib
import tempfile
import unittest
from unittest import mock

import climbing_data

APP = pathlib.Path(__file__).parents[2] / "app/src/main"


def node(osm_id, lat, lon, **tags):
    return {"id": osm_id, "lat": lat, "lon": lon, "tags": tags}


def way(osm_id, nodes, shape, **tags):
    return {"id": osm_id, "nodes": nodes, "shape": shape, "lat": 1.5, "lon": 2.5, "tags": tags}


def relation(osm_id, members, **tags):
    return {"id": osm_id, "tags": tags,
            "members": [{"type": kind, "ref": ref, "role": ""} for kind, ref in members]}


def line(*points):
    return {"type": "LineString", "coordinates": [[lon, lat] for lat, lon in points]}


def outline(*points):
    return {"type": "Polygon", "coordinates": [[[lon, lat] for lat, lon in points]]}


def build(nodes=(), ways=(), relations=(), countries=(), way_nodes=(), outline_nodes=None):
    elements, without_nodes = climbing_data.build_elements({
        "nodes": list(nodes), "ways": list(ways), "relations": list(relations),
        "way-nodes": list(way_nodes),
        "countries": [{"iso": iso, "type": kind, "ids": ids} for iso, kind, ids in countries],
    }, outline_nodes or {})
    return {(element["type"], element["id"]): element for element in elements}, without_nodes


class ElementsTest(unittest.TestCase):
    def test_keeps_named_nodes_and_facilities_only(self):
        elements, _ = build(nodes=[
            node(1, 1, 1, climbing="route_bottom", name="Route"),
            node(2, 1, 1, climbing="route_bottom"),
            node(3, 1, 1, sport="yoga;climbing", leisure="sports_centre", name="Gym"),
            node(4, 1, 1, sport="ice_climbing", leisure="sports_centre", name="Ice"),
            node(5, 1, 1, sport="climbing", building="yes", name="Only a way may be a building"),
        ], ways=[
            way(6, [60, 61], None, sport="climbing", building="yes"),
            way(7, [70, 71], None, sport="climbing", building="no"),
        ])
        self.assertEqual({("node", 1), ("node", 3), ("way", 6)}, set(elements))
        self.assertEqual({"lat": 1.5, "lon": 2.5}, elements["way", 6]["center"])

    def test_route_way_brings_its_nodes_with_their_tags(self):
        elements, without_nodes = build(
            ways=[way(1, [10, 11, 12], line((1, 1), (2, 2), (3, 3)), climbing="route")],
            way_nodes=[node(12, 3, 3, natural="peak")],
            countries=[("FR", "way", [1]), ("IT", "way", [1])])
        self.assertEqual([], without_nodes)
        self.assertNotIn("center", elements["way", 1])
        self.assertEqual({"type": "node", "id": 11, "lat": 2, "lon": 2, "countries": ["FR", "IT"]},
                         elements["node", 11])
        self.assertEqual({"natural": "peak"}, elements["node", 12]["tags"])

    def test_tags_are_in_the_order_of_overpass(self):
        elements, _ = build(nodes=[node(1, 1, 2, sport="climbing", name="A", climbing="crag")])
        self.assertEqual(["climbing", "name", "sport"], list(elements["node", 1]["tags"]))

    def test_crags_are_in_the_countries_of_what_they_hold_at_any_depth(self):
        elements, _ = build(
            nodes=[node(1, 1, 1, climbing="route_bottom"), node(2, 1, 1, climbing="crag", name="B")],
            relations=[relation(10, [("N", 1)], climbing="crag"),
                       relation(11, [("R", 10), ("N", 2)], climbing="area"),
                       # Areas holding each other, which mappers do by mistake.
                       relation(12, [("R", 11), ("R", 13)], climbing="area"),
                       relation(13, [("R", 12)], climbing="area"),
                       relation(14, [("W", 99)], climbing="crag")],
            countries=[("ch", "node", [1]), ("DE", "node", [2]), ("AQ", None, None)])
        self.assertNotIn(("node", 1), elements)
        self.assertEqual(["CH"], elements["relation", 10]["countries"])
        for osm_id in (11, 12, 13):
            self.assertEqual(["CH", "DE"], elements["relation", osm_id]["countries"])
        self.assertNotIn(("relation", 14), elements)
        self.assertEqual({"type": "node", "ref": 1, "role": ""},
                         elements["relation", 10]["members"][0])


class PairNodesTest(unittest.TestCase):
    CORNERS = {1: (0, 0), 2: (0, 1), 3: (1, 1)}

    def pair(self, nodes, shape, known=(), outline_nodes=None):
        return climbing_data.pair_nodes(way(9, nodes, shape, climbing="route"),
                                        {item["id"]: item for item in known}, outline_nodes or {})

    def test_line(self):
        self.assertEqual({1: (0, 0), 2: (0, 1)}, self.pair([1, 2], line((0, 0), (0, 1))))

    def test_line_with_two_nodes_at_one_place_is_not_certain(self):
        self.assertIsNone(self.pair([1, 2, 3], line((0, 0), (0, 1))))

    def test_line_not_matching_a_known_node_is_not_certain(self):
        self.assertIsNone(self.pair([1, 2], line((0, 0), (0, 1)), known=[node(2, 0, 1.001)]))

    def test_outline_takes_its_nodes_from_overpass_whatever_the_order_of_its_points(self):
        turned = outline((1, 1), (0, 1), (0, 0), (1, 1))
        self.assertEqual(self.CORNERS, self.pair([1, 2, 3, 1], turned, outline_nodes=self.CORNERS))

    def test_outline_changed_since_overpass_is_not_certain(self):
        moved = outline((1, 1), (0, 1.5), (0, 0), (1, 1))
        self.assertIsNone(self.pair([1, 2, 3, 1], moved, outline_nodes=self.CORNERS))
        self.assertIsNone(self.pair([1, 2, 3, 4, 1], outline((0, 0)), outline_nodes=self.CORNERS))


class LossesTest(unittest.TestCase):
    def info(self, nodes, **countries):
        return {"elements": {"node": nodes}, "countries": countries}

    def test_a_country_gone_is_found(self):
        self.assertEqual(["CH: 5000 before, 0 now"],
                         climbing_data.losses(self.info(100000, CH=5000), self.info(99000)))

    def test_small_changes_pass(self):
        self.assertEqual([], climbing_data.losses(self.info(100, CH=5000, AD=5),
                                                  self.info(95, CH=4500, FR=3)))

    def test_many_elements_gone_is_found(self):
        self.assertEqual(["nodes: 100 before, 80 now"],
                         climbing_data.losses(self.info(100), self.info(80)))


class WayNodesTest(unittest.TestCase):
    def test_asks_the_next_server_for_what_is_missing(self):
        asked = []

        def answer(_source, _name, request, *_):
            asked.append(request.data.decode())
            if len(asked) == 1:
                return {"elements": [{"type": "way", "id": 1}, {"type": "node", "id": 5, "lat": 1, "lon": 2}]}
            if len(asked) == 2:
                raise climbing_data.Failure("busy")
            return {"elements": [{"type": "way", "id": 2}, {"type": "node", "id": 6, "lat": 3, "lon": 4}]}

        with mock.patch.object(climbing_data.Source, "_answer", answer), \
                contextlib.redirect_stderr(io.StringIO()):
            places = climbing_data.Source("test", None).way_nodes([1, 2])
        self.assertEqual({5: (1, 2), 6: (3, 4)}, places)
        self.assertEqual(3, len(asked))
        self.assertIn("id%3A1%2C2", asked[0])
        self.assertIn("id%3A2%29", asked[2])


class WriteTest(unittest.TestCase):
    def test_same_data_makes_the_same_file(self):
        elements, _ = build(nodes=[node(1, 1, 1, climbing="route", name="Été")])
        with tempfile.TemporaryDirectory() as folder:
            files = []
            for name in ("a", "b"):
                info = climbing_data.describe(list(elements.values()), "2026-12-27T00:00:00Z")
                climbing_data.write(pathlib.Path(folder, name), list(elements.values()), info, APP)
                files.append(pathlib.Path(folder, name, climbing_data.DATA_FILE).read_bytes())
                written = json.loads(pathlib.Path(folder, name, climbing_data.INFO_FILE).read_text())
                self.assertEqual(len(files[0]), written["size"])
        self.assertEqual(files[0], files[1])


if __name__ == "__main__":
    unittest.main()
