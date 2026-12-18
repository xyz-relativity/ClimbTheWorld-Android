package com.climbtheworld.app.map.widget.climbing;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import com.climbtheworld.app.map.model.MapCoordinate;
import com.climbtheworld.app.storage.database.ClimbingTags;
import com.climbtheworld.app.storage.database.GeoNode;
import com.climbtheworld.app.storage.database.OsmCollectionEntity;
import com.climbtheworld.app.storage.database.OsmEntity;
import com.climbtheworld.app.storage.database.OsmNode;
import com.climbtheworld.app.utils.Globals;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RunWith(RobolectricTestRunner.class)
public class RouteWayTest {
	private static final double LATITUDE = 46.2259683;
	private static final double LONGITUDE = -73.7403424;
	private final Map<Long, OsmNode> nodes = new HashMap<>();

	// Granny Z, as mapped: the details on the bottom, a bare top, and a bare way between them.
	private OsmNode bottom() throws JSONException {
		return node(9974699415L, LATITUDE, LONGITUDE, new JSONObject()
				.put("climbing", "route_bottom").put("sport", "climbing").put("name", "Granny Z")
				.put("climbing:grade:yds_class", "5.7").put("climbing:bolts", "8"));
	}

	private OsmNode top() throws JSONException {
		return node(14288355603L, 46.2260824, -73.7403542, new JSONObject()
				.put("climbing", "route_top").put("sport", "climbing"));
	}

	private OsmNode node(long id, double latitude, double longitude, JSONObject tags)
			throws JSONException {
		OsmNode node = new OsmNode(new JSONObject().put("type", "node").put("id", id)
				.put("lat", latitude).put("lon", longitude).put("tags", tags));
		nodes.put(id, node);
		return node;
	}

	private static OsmCollectionEntity way(JSONObject tags, OsmNode... path)
			throws JSONException {
		JSONArray ids = new JSONArray();
		for (OsmNode node : path) {
			ids.put(node.osmID);
		}
		return new OsmCollectionEntity(new JSONObject().put("type", "way").put("id", 1568644445L)
				.put("nodes", ids).put("tags", tags));
	}

	private static JSONObject routeWayTags() throws JSONException {
		return new JSONObject().put("climbing", "route").put("sport", "climbing");
	}

	@Test
	public void runsFromTheBottomToTheTop() throws JSONException {
		OsmNode bottom = bottom();
		OsmNode top = top();
		RouteWay route = RouteWay.fromWay(way(routeWayTags(), bottom, top), nodes);
		assertEquals(bottom.osmID, route.bottom.getID());
		assertEquals(top.osmID, route.top.getID());

		// Drawn from the top, the route_top tag tells.
		RouteWay reversed = RouteWay.fromWay(way(routeWayTags(), top, bottom), nodes);
		assertEquals(bottom.osmID, reversed.bottom.getID());
		assertEquals(top.osmID, reversed.top.getID());
		assertEquals(Arrays.asList(
				new MapCoordinate(bottom.decimalLatitude, bottom.decimalLongitude),
				new MapCoordinate(top.decimalLatitude, top.decimalLongitude)), reversed.path);
	}

	@Test
	public void topIsTheAnchorAndLeavesTheGradeToTheRoute() throws JSONException {
		OsmNode bottom = bottom();
		RouteWay route = RouteWay.fromWay(way(routeWayTags(), bottom, top()), nodes);
		int levelId = GeoNode.getLevelId(bottom.getTags(), ClimbingTags.KEY_GRADE_TAG);
		assertTrue(levelId >= 0);

		assertTrue(route.top.isRouteTop());
		assertTrue("No grade", route.top.getLevelId(ClimbingTags.KEY_GRADE_TAG) < 0);
		assertEquals("", route.top.getName());
		assertFalse(route.top.getTags().has("climbing:bolts"));
		assertEquals(Globals.gradeToColorState(levelId).getDefaultColor(), route.color);
		assertEquals(1, route.top.routes.size());
		assertSame("A tap shows the route", route.bottom, route.top.routes.get(0));
	}

	@Test
	public void routesEndingAtTheSameNodeShareTheirTop() throws JSONException {
		OsmNode top = top();
		RouteWay first = RouteWay.fromWay(way(routeWayTags(), bottom(), top), nodes);
		RouteWay second = RouteWay.fromWay(way(routeWayTags(), node(3, 46.226, -73.7403,
				new JSONObject().put("climbing", "route_bottom").put("sport", "climbing")
						.put("name", "Neighbour").put("climbing:grade:uiaa", "7")), top), nodes);
		RouteWay elsewhere = RouteWay.fromWay(way(routeWayTags(), bottom(),
				node(4, 46.2261, -73.7404, new JSONObject())), nodes);

		Map<Long, RouteWay.Top> tops = RouteWay.Top.byNode(
				Arrays.asList(first.top, elsewhere.top, second.top));
		assertEquals(Arrays.asList(top.osmID, 4L), new ArrayList<>(tops.keySet()));
		RouteWay.Top shared = tops.get(top.osmID);
		assertEquals(top.osmID, shared.getID());
		assertTrue(shared.isRouteTop());
		assertEquals(Arrays.asList(first.bottom, second.bottom), shared.routes);
		assertSame(first.bottom, shared.routes.get(0));
		assertSame(second.bottom, shared.routes.get(1));
		assertSame("A top of one route stays as it is", elsewhere.top, tops.get(4L));
		assertEquals(Arrays.asList(first.bottom, second.bottom),
				RouteStandIn.routesOf(shared));
		assertEquals(Collections.singletonList(first.bottom),
				RouteStandIn.routesOf(first.bottom));

		// A route counts once, as one loaded again, or two ways from the same bottom.
		assertSame(shared, shared.with(first.top));
		assertSame(first.top, first.top.with(RouteWay.fromWay(
				way(routeWayTags(), bottom(), top), nodes).top));
	}

	@Test
	public void topHasASliceForEachRouteEasiestFirst() throws JSONException {
		OsmNode top = top();
		int easy = GeoNode.getLevelId(new JSONObject().put("climbing:grade:uiaa", "4"),
				ClimbingTags.KEY_GRADE_TAG);
		int hard = GeoNode.getLevelId(new JSONObject().put("climbing:grade:uiaa", "7"),
				ClimbingTags.KEY_GRADE_TAG);
		assertTrue(easy >= 0 && easy < hard);
		// The grade on the bottom, on the way, and nowhere.
		RouteWay hardRoute = RouteWay.fromWay(way(routeWayTags(), node(3, 46.226, -73.7403,
				new JSONObject().put("climbing", "route_bottom").put("sport", "climbing")
						.put("name", "Hard").put("climbing:grade:uiaa", "7")), top), nodes);
		RouteWay ungraded = RouteWay.fromWay(way(routeWayTags(), node(4, 46.226, -73.7404,
				new JSONObject().put("climbing", "route_bottom").put("sport", "climbing")
						.put("name", "Project")), top), nodes);
		RouteWay easyRoute = RouteWay.fromWay(way(
				routeWayTags().put("climbing:grade:uiaa", "4"), node(5, 46.226, -73.7405,
						new JSONObject().put("climbing", "route_bottom")
								.put("sport", "climbing").put("name", "Easy")), top), nodes);

		assertEquals(Collections.singletonList(hard), hardRoute.top.cellGrades());
		assertEquals(Collections.singletonList(-1), ungraded.top.cellGrades());
		RouteWay.Top shared = hardRoute.top.with(ungraded.top).with(easyRoute.top);
		assertEquals(Arrays.asList(easy, hard, -1), shared.cellGrades());
		assertEquals(shared.cellGrades(), RouteWay.Top.cellGrades(shared));
		// However they were put together.
		assertEquals(shared.cellGrades(),
				easyRoute.top.with(hardRoute.top).with(ungraded.top).cellGrades());
		// A route counts once.
		assertEquals(shared.cellGrades(), shared.with(hardRoute.top).cellGrades());

		// A route_top node by itself: its routes are not known.
		assertTrue(RouteWay.Top.cellGrades(new GeoNode(new JSONObject(
				top.jsonNodeInfo.toString()))).isEmpty());
	}

	@Test
	public void gradeOnTheWayWhenNotOnTheBottom() throws JSONException {
		OsmNode bottom = node(1, LATITUDE, LONGITUDE, new JSONObject()
				.put("climbing", "route_bottom").put("sport", "climbing").put("name", "Route"));
		RouteWay route = RouteWay.fromWay(
				way(routeWayTags().put("climbing:grade:uiaa", "7"), bottom, top()), nodes);
		int levelId = GeoNode.getLevelId(new JSONObject().put("climbing:grade:uiaa", "7"),
				ClimbingTags.KEY_GRADE_TAG);
		assertTrue(levelId >= 0);
		assertEquals(Globals.gradeToColorState(levelId).getDefaultColor(), route.color);
		assertTrue(route.top.getLevelId(ClimbingTags.KEY_GRADE_TAG) < 0);
	}

	@Test
	public void untaggedTopIsTheEndOfTheWay() throws JSONException {
		OsmNode bottom = bottom();
		OsmNode end = node(2, 46.2260824, -73.7403542, new JSONObject());
		RouteWay route = RouteWay.fromWay(way(routeWayTags(), bottom, end), nodes);
		assertEquals(end.osmID, route.top.getID());
		assertEquals(OsmEntity.EntityClimbingType.route, route.top.getNodeType());
		assertTrue(route.top.isRouteTop());
	}

	@Test
	public void bottomWithAPinOfItsOwn() throws JSONException {
		RouteWay pinned = RouteWay.fromWay(way(routeWayTags(), bottom(), top()), nodes);
		assertTrue(pinned.bottomPinned);
		assertNull("It is the route's pin", pinned.start);
		assertSame(pinned.bottom, pinned.details);

		OsmNode unnamed = node(1, LATITUDE, LONGITUDE, new JSONObject()
				.put("climbing", "route_bottom").put("sport", "climbing"));
		RouteWay route = RouteWay.fromWay(way(routeWayTags(), unnamed, top()), nodes);
		assertFalse(route.bottomPinned);
		assertNotNull(route.start);
	}

	// Spigolo Bonatti (way 1364017078), as the OSM wiki maps a route way: the details on the way,
	// a bare route_bottom and a bare route_top.
	private OsmCollectionEntity spigoloBonatti() throws JSONException {
		OsmNode start = node(3856858937L, 42.3950, 11.1031, new JSONObject()
				.put("climbing", "route_bottom").put("sport", "climbing"));
		OsmNode end = node(3856858940L, 42.3952, 11.1033, new JSONObject()
				.put("climbing", "route_top"));
		return new OsmCollectionEntity(new JSONObject().put("type", "way")
				.put("id", 1364017078L)
				.put("nodes", new JSONArray().put(start.osmID).put(end.osmID))
				.put("tags", routeWayTags().put("name", "Spigolo Bonatti")
						.put("climbing:grade:french", "6a").put("climbing:sport", "yes")
						.put("climbing:multipitch", "yes").put("climbing:length", "120")));
	}

	@Test
	public void bareBottomHasTheStartOfTheRouteFromTheWay() throws JSONException {
		OsmCollectionEntity way = spigoloBonatti();
		RouteWay route = RouteWay.fromWay(way, nodes);
		int grade = GeoNode.getLevelId(way.getTags(), ClimbingTags.KEY_GRADE_TAG);
		assertTrue(grade >= 0);

		// The start: the bottom node, with the details of the way.
		RouteWay.Start start = route.start;
		assertEquals(3856858937L, start.getID());
		assertEquals("node", start.jsonNodeInfo.optString(ClimbingTags.KEY_TYPE));
		assertEquals(42.3950, start.decimalLatitude, 0);
		assertEquals(11.1031, start.decimalLongitude, 0);
		assertEquals("Spigolo Bonatti", start.getName());
		assertEquals(OsmEntity.EntityClimbingType.route, start.getNodeType());
		assertFalse(start.isRouteTop());
		assertEquals(grade, start.getLevelId(ClimbingTags.KEY_GRADE_TAG));
		assertEquals("120", start.getTags().optString("climbing:length"));
		assertTrue(start.getClimbingStyles().contains(GeoNode.ClimbingStyle.sport));

		// A tap opens the way, which the display filters test, and so does its top.
		assertSame(route.details, start.routes.get(0));
		assertEquals(1, start.pins.size());
		assertEquals("Spigolo Bonatti", start.pins.get(0).getName());
		assertFalse(start.pins.get(0) instanceof RouteStandIn);
		assertEquals(Collections.singletonList(route.details), RouteStandIn.filteredBy(start));
		assertEquals(1364017078L, route.details.osmID);
		assertEquals("way", route.details.jsonNodeInfo.optString(ClimbingTags.KEY_TYPE));
		assertEquals("Spigolo Bonatti", route.details.getName());
		assertEquals(42.3950, route.details.decimalLatitude, 0);
		assertFalse("No elevation of its own", route.details.getTags().has("ele"));
		assertSame(route.details, route.top.routes.get(0));

		// Its top, with the cell of its grade.
		assertEquals(3856858940L, route.top.getID());
		assertTrue(route.top.isRouteTop());
		assertEquals(Collections.singletonList(grade), route.top.cellGrades());
		assertEquals(Globals.gradeToColorState(grade).getDefaultColor(), route.color);
		// The nodes as stored are left alone.
		assertEquals("route_bottom", route.bottom.getTags().optString("climbing"));
		assertFalse(nodes.get(3856858937L).getTags().has("name"));
	}

	@Test
	public void viewpointAtTheEndIsTheTop() throws JSONException {
		// Via dello Spigolo (way 383957239): it ends at a viewpoint, not tagged as its top.
		OsmNode start = node(9893823483L, 42.3793, 11.1829, new JSONObject()
				.put("climbing", "route_bottom").put("sport", "climbing"));
		OsmNode viewpoint = node(3872596649L, 42.3797, 11.1832, new JSONObject()
				.put("tourism", "viewpoint"));
		OsmCollectionEntity way = new OsmCollectionEntity(new JSONObject().put("type", "way")
				.put("id", 383957239L)
				.put("nodes", new JSONArray().put(start.osmID).put(viewpoint.osmID))
				.put("tags", routeWayTags().put("name", "Via dello Spigolo")
						.put("climbing:grade:uiaa", "4+").put("climbing:trad", "yes")));
		RouteWay route = RouteWay.fromWay(way, nodes);

		assertEquals(viewpoint.osmID, route.top.getID());
		assertTrue(route.top.isRouteTop());
		assertEquals("viewpoint", route.top.getTags().optString("tourism"));
		assertEquals(Collections.singletonList(
						GeoNode.getLevelId(way.getTags(), ClimbingTags.KEY_GRADE_TAG)),
				route.top.cellGrades());
		assertEquals(start.osmID, route.start.getID());
		assertEquals("Via dello Spigolo", route.start.getName());
	}

	@Test
	public void routesStartingAtTheSameBareNodeShareItsStart() throws JSONException {
		OsmNode start = node(1, LATITUDE, LONGITUDE, new JSONObject()
				.put("climbing", "route_bottom").put("sport", "climbing"));
		OsmNode top = node(2, 46.2261, -73.7404, new JSONObject());
		RouteWay.Start hard = startOf(30, "Hard", "7", start, top);
		RouteWay.Start easy = startOf(40, "Easy", "5", start, top);
		RouteWay.Start alsoEasy = startOf(20, "Also easy", "5", start, top);
		RouteWay.Start ungraded = startOf(10, "Ungraded", null, start, top);

		// The easiest first, of a grade by the ID of the way, and those of no grade last,
		// whatever the order they come in.
		List<String> expected = Arrays.asList("Also easy", "Easy", "Hard", "Ungraded");
		for (List<RouteWay.Start> order : Arrays.asList(
				Arrays.asList(hard, easy, alsoEasy, ungraded),
				Arrays.asList(ungraded, alsoEasy, easy, hard))) {
			Map<Long, RouteWay.Start> starts = RouteWay.Start.byNode(order);
			assertEquals(Collections.singleton(1L), starts.keySet());
			RouteWay.Start shared = starts.get(1L);
			assertEquals(expected, names(shared.pins));
			assertEquals(expected, names(shared.routes));
			assertEquals("way", shared.routes.get(0).jsonNodeInfo.optString("type"));
			// The start itself is the node, as the pin of the first.
			assertEquals(1L, shared.getID());
			assertEquals("Also easy", shared.getName());
			assertEquals(Arrays.asList(0, 2), shared.shownPins(
					route -> route.getName().startsWith("A") || route.getName().equals("Hard")));
		}

		// A route already there brings nothing.
		assertSame(hard, hard.with(hard));
		RouteWay.Start both = hard.with(easy);
		assertSame(both, both.with(startOf(30, "Hard", "7", start, top)));
	}

	private RouteWay.Start startOf(long wayId, String name, String grade, OsmNode... path)
			throws JSONException {
		JSONObject tags = routeWayTags().put("name", name);
		if (grade != null) {
			tags.put("climbing:grade:uiaa", grade);
		}
		return RouteWay.fromWay(wayWithId(wayId, tags, path), nodes).start;
	}

	private static List<String> names(List<GeoNode> nodes) {
		List<String> result = new ArrayList<>();
		for (GeoNode node : nodes) {
			result.add(node.getName());
		}
		return result;
	}

	private static OsmCollectionEntity wayWithId(long id, JSONObject tags, OsmNode... path)
			throws JSONException {
		OsmCollectionEntity way = way(tags, path);
		way.jsonNodeInfo.put("id", id);
		return new OsmCollectionEntity(way.jsonNodeInfo);
	}

	@Test
	public void needsTwoKnownNodes() throws JSONException {
		OsmNode bottom = bottom();
		OsmCollectionEntity way = way(routeWayTags(), bottom, top());
		nodes.remove(14288355603L);
		assertNull(RouteWay.fromWay(way, nodes));
	}
}
