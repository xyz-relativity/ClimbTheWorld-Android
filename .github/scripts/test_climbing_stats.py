"""Tests of climbing_stats.py: python3 -m unittest discover .github/scripts"""

import json
import pathlib
import re
import unittest

import climbing_stats
from climbing_tags import feature

APP = pathlib.Path(__file__).parents[2] / "app/src/main"
JAVA = APP / "java/com/climbtheworld/app"


def node(osm_id, climbing="route_bottom", countries=("AT",), **tags):
    return {"type": "node", "id": osm_id, "lat": 1, "lon": 2, "countries": list(countries),
            "tags": tagged(climbing, tags)}


def way(osm_id, nodes, climbing="route", countries=("AT",), **tags):
    return {"type": "way", "id": osm_id, "nodes": nodes, "countries": list(countries),
            "tags": tagged(climbing, tags)}


def relation(osm_id, members, climbing, countries=("AT",), **tags):
    return {"type": "relation", "id": osm_id, "countries": list(countries),
            "members": [{"type": kind, "ref": ref, "role": ""} for kind, ref in members],
            "tags": tagged(climbing, tags)}


def tagged(climbing, tags):
    """grade_french stands for climbing:grade:french."""
    named = {re.sub("^(grade_|style_)", {"g": "climbing:grade:", "s": "climbing:"}.get(key[0], ""), key): value
             for key, value in tags.items()}
    return {**({"climbing": climbing} if climbing else {}), **named}


def counted(*elements):
    return [(route["type"], route["id"]) for route in climbing_stats.find_routes(elements)]


class FeatureTest(unittest.TestCase):
    def test_tells_the_features_apart(self):
        self.assertEqual("route", feature(node(1)))
        self.assertEqual("route", feature(node(1, "boulder", grade_font="6A")))
        self.assertIsNone(feature(node(1, "boulder")))
        self.assertEqual("crag", feature(node(1, "crag")))
        self.assertIsNone(feature(way(1, [], "crag")))
        self.assertEqual("crag", feature(relation(1, [], "crag", type="site")))
        self.assertIsNone(feature(relation(1, [], "area", type="multipolygon")))
        self.assertEqual("area", feature(relation(1, [], "area", type="site")))
        self.assertEqual("artificial", feature(node(1, None, sport="climbing", leisure="sports_centre")))
        self.assertIsNone(feature(node(1, None, sport="climbing", building="yes")))
        self.assertEqual("artificial", feature(way(1, [], None, sport="climbing", building="yes")))


class RoutesTest(unittest.TestCase):
    def test_counts_a_route_mapped_as_a_line_once(self):
        self.assertEqual([("way", 9)], counted(node(1), node(2, "route_top", name="Line"), way(9, [1, 2])))

    def test_counts_the_pitches_of_a_route_as_part_of_it(self):
        self.assertEqual([("relation", 5), ("node", 4)], counted(
            node(1), node(4), way(8, [1, 2]), way(9, [2, 3]), relation(5, [("way", 8), ("way", 9)], "route")))

    def test_counts_the_routes_of_a_crag(self):
        self.assertEqual([("node", 1), ("node", 2)], counted(
            node(1), node(2), relation(5, [("node", 1), ("node", 2)], "crag", type="site")))

    def test_counts_a_top_only_when_nothing_else_is_its_route(self):
        self.assertEqual([("node", 1), ("node", 4)], counted(
            node(1, name="Élan"), node(2, "route_top", name="elan"), node(3, "route_top"),
            node(4, "route_top", name="Alone")))


class GradesTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.table = climbing_stats.GradeTable(APP)

    def assert_same(self, first, second):
        self.assertIsNotNone(self.table.row(first), first)
        self.assertEqual(self.table.row(first), self.table.row(second), (first, second))

    def test_reads_the_grades_of_every_system(self):
        for column, (name, keys, _) in enumerate(climbing_stats.GRADE_SYSTEMS):
            for key in keys:
                for grade in {row[column] for row in self.table.rows} - {""}:
                    row = self.table.row({f"climbing:grade:{key}": f" {grade.lower()} "})
                    self.assertEqual(grade, self.table.rows[row][column], name)

    def test_reads_other_ways_to_write_a_grade(self):
        self.assert_same({"climbing:grade:yds_class": "5.10"}, {"climbing:grade:yds_class": "5.10b"})
        self.assert_same({"climbing:grade:yds_class": "5.9+"}, {"climbing:grade:yds": "5.9"})
        self.assert_same({"climbing:grade:hueco": "V3+"}, {"climbing:grade:hueco": "V3"})

    def test_reads_a_grade_between_two_as_the_harder_one(self):
        self.assert_same({"climbing:grade:uiaa": "7+/8-"}, {"climbing:grade:uiaa": "8-"})
        self.assert_same({"climbing:grade:yds_class": "5.10b/c"}, {"climbing:grade:yds_class": "5.10c"})

    def test_prefers_uiaa_then_the_first_it_can_read(self):
        self.assert_same({"climbing:grade:french": "4a", "climbing:grade:uiaa": "9"}, {"climbing:grade:uiaa": "9"})
        self.assert_same({"climbing:grade:french": "?", "climbing:grade:saxon": "VI"}, {"climbing:grade:saxon": "VI"})

    def test_leaves_out_what_is_no_grade(self):
        for tags in ({}, {"climbing:grade:uiaa": "?"}, {"climbing:grade:uiaa:max": "8"},
                     {"climbing:grade:ice": "WI4"}):
            self.assertIsNone(self.table.row(tags), tags)


class AppTest(unittest.TestCase):
    """What is written here again has to be as in the app."""

    def test_has_the_grade_systems_of_the_app(self):
        source = (JAVA / "converter/tools/GradeSystem.java").read_text("utf-8")
        keys = re.findall(r'^\t\w+\("[^"]+", "([^"]+)", R\.', source, re.MULTILINE)
        self.assertEqual(["|".join(system[1]) for system in climbing_stats.GRADE_SYSTEMS], keys)

    def test_has_the_styles_of_the_app(self):
        source = (JAVA / "storage/database/GeoNode.java").read_text("utf-8")
        styles = re.search(r"enum ClimbingStyle \{(.*?);", source, re.DOTALL).group(1)
        self.assertCountEqual(climbing_stats.STYLES, re.findall(r"(\w+)\(R", styles))


class PageTest(unittest.TestCase):
    def stats(self, *elements):
        info = {"timestamp": "2026-12-27T15:33:36Z", "size": 123, "file": "climbing.json.gz"}
        html = climbing_stats.page(elements, info, APP)
        content = re.search(r'<script type="application/json" id="stats">(.*?)</script>', html, re.DOTALL)
        return json.loads(content.group(1))

    def test_counts_a_place_on_a_border_in_each_country_but_once_in_the_world(self):
        stats = self.stats(
            node(1, countries=("AT", "DE"), grade_uiaa="6", style_sport="yes", style_trad="no",
                 **{"climbing:bolted": "yes"}),
            node(2), node(3, "crag"), relation(4, [("node", 2)], "area", type="site"))
        self.assertEqual([2, 1, 1, 0], [stats["world"][key] for key in ("routes", "crags", "areas", "artificial")])
        self.assertEqual({"AT": 2, "DE": 1}, {place["code"]: place["routes"] for place in stats["countries"]})
        self.assertEqual("Austria", stats["countries"][0]["name"])
        germany = stats["countries"][1]
        self.assertEqual([1, 1, 1], [germany["graded"], germany["styled"], sum(germany["grades"])])
        self.assertEqual({"sport": 1}, {style: count for style, count in zip(stats["styles"], germany["styles"])
                                        if count})
        self.assertEqual({"Bolts": 1}, {name: count for name, count in zip(stats["details"], germany["details"])
                                        if count})

    def test_shows_a_place_in_no_country_in_the_world_only(self):
        stats = self.stats(node(1, countries=()))
        self.assertEqual((1, []), (stats["world"]["routes"], stats["countries"]))

    def test_figures_cannot_end_their_script_element(self):
        template = climbing_stats.TEMPLATE.read_text("utf-8")
        self.assertEqual(1, template.count(climbing_stats.PLACEHOLDER))
        element = node(1)
        info = {"timestamp": "</script><script>", "size": 1, "file": "climbing.json.gz"}
        html = climbing_stats.page([element], info, APP)
        self.assertEqual(template.count("<script"), html.count("<script"))


if __name__ == "__main__":
    unittest.main()
