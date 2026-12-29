"""What an OpenStreetMap element is as a climbing feature, by the rules of the app.

These have to stay the same as in the app: OsmUtils.buildCountryQuery and ClimbingFeature.
"""

import re

SPORT_CLIMBING = r"(^|;) *climbing *(;|$)"
CLIMBING_NODES = {"route_bottom", "route_top", "route", "crag", "boulder"}
CLIMBING_WAYS = {"route", "boulder"}
FACILITY_LEISURE = {"sports_centre", "sports_hall", "pitch"}
GRADE_PREFIX = "climbing:grade:"


def is_climbing_sport(sport):
    return re.search(SPORT_CLIMBING, sport) is not None


def is_facility(tags, building_counts):
    return is_climbing_sport(tags.get("sport", "")) and (
        tags.get("leisure") in FACILITY_LEISURE
        or tags.get("tower:type") == "climbing"
        or building_counts and tags.get("building", "no") != "no")


def feature(element):
    """"route", "crag", "area", "artificial" (gyms, walls and towers), or None for anything else."""
    kind = element["type"]
    tags = element.get("tags", {})
    site = kind == "relation" and tags.get("type") == "site"
    match tags.get("climbing"):
        case "route_bottom" | "route_top" if kind == "node":
            return "route"
        case "route":
            return "route"
        # Without a grade it is mostly a rock whose problems are mapped apart.
        case "boulder" if kind != "relation" and any(key.startswith(GRADE_PREFIX) for key in tags):
            return "route"
        case "crag" if kind == "node" or site:
            return "crag"
        case "area" if site:
            return "area"
    return "artificial" if is_facility(tags, building_counts=kind != "node") else None
