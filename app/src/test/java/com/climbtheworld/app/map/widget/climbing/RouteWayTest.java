package com.climbtheworld.app.map.widget.climbing;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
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

		assertEquals(Collections.singletonList(hard), hardRoute.top.sliceGrades());
		assertEquals(Collections.singletonList(-1), ungraded.top.sliceGrades());
		RouteWay.Top shared = hardRoute.top.with(ungraded.top).with(easyRoute.top);
		assertEquals(Arrays.asList(easy, hard, -1), shared.sliceGrades());
		assertEquals(shared.sliceGrades(), RouteWay.Top.sliceGrades(shared));
		// However they were put together.
		assertEquals(shared.sliceGrades(),
				easyRoute.top.with(hardRoute.top).with(ungraded.top).sliceGrades());
		// A route counts once.
		assertEquals(shared.sliceGrades(), shared.with(hardRoute.top).sliceGrades());

		// A route_top node by itself: its routes are not known.
		assertTrue(RouteWay.Top.sliceGrades(new GeoNode(new JSONObject(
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
		assertTrue(RouteWay.fromWay(way(routeWayTags(), bottom(), top()), nodes).bottomPinned);

		OsmNode unnamed = node(1, LATITUDE, LONGITUDE, new JSONObject()
				.put("climbing", "route_bottom").put("sport", "climbing"));
		assertFalse(RouteWay.fromWay(way(routeWayTags(), unnamed, top()), nodes).bottomPinned);
	}

	@Test
	public void needsTwoKnownNodes() throws JSONException {
		OsmNode bottom = bottom();
		OsmCollectionEntity way = way(routeWayTags(), bottom, top());
		nodes.remove(14288355603L);
		assertNull(RouteWay.fromWay(way, nodes));
	}
}
