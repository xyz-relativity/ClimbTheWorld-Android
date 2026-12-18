package com.climbtheworld.app.augmentedreality;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import com.climbtheworld.app.map.widget.climbing.RouteRelation;
import com.climbtheworld.app.map.widget.climbing.RouteStartPicks;
import com.climbtheworld.app.map.widget.climbing.RouteWay;
import com.climbtheworld.app.storage.database.GeoNode;
import com.climbtheworld.app.storage.database.OsmCollectionEntity;
import com.climbtheworld.app.storage.database.OsmNode;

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
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@RunWith(RobolectricTestRunner.class)
public class RouteLineTest {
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
	public void isTheRouteOfTheWay() throws JSONException {
		OsmCollectionEntity way = way(routeWayTags(), bottom(), top());
		RouteWay routeWay = RouteWay.fromWay(way, nodes);
		RouteLine route = RouteLine.fromWay(way, nodes);
		assertEquals(routeWay.bottom.getID(), route.bottom.getID());
		assertEquals(routeWay.top.getID(), route.top.getID());
		assertEquals(routeWay.color, route.color);
		assertSame("A tap shows the route", route.bottom, route.top.routes.get(0));

		nodes.remove(14288355603L);
		assertNull(RouteLine.fromWay(way, nodes));
	}

	@Test
	public void lineClimbsFromTheFootOfTheWallToTheTop() throws JSONException {
		RouteLine route = RouteLine.fromWay(way(routeWayTags(), bottom(), top()), nodes);
		// The ground rises 10 m for every 10 m north.
		route.build(LATITUDE, LONGITUDE, (latitude, longitude, distance) ->
				300 + (latitude - LATITUDE) * ClimbingHull.METERS_PER_DEGREE, 295);
		ClimbingHull.GroundLine line = route.getLine();
		assertTrue(line.size > 2);
		assertEquals(0, line.east[0], 1e-9);
		assertEquals(0, line.north[0], 1e-9);
		assertEquals("Where the bottom pin stands", 295, line.elevation[0], 1e-9);
		int last = line.size - 1;
		double topNorth = (46.2260824 - LATITUDE) * ClimbingHull.METERS_PER_DEGREE;
		assertEquals(topNorth, line.north[last], 1e-6);
		assertEquals("On the ground at the top", 300 + topNorth, line.elevation[last], 1e-6);
	}

	@Test
	public void lineStartsOnTheGroundUntilTheFootIsKnown() throws JSONException {
		RouteLine route = RouteLine.fromWay(way(routeWayTags(), bottom(), top()), nodes);
		route.build(LATITUDE, LONGITUDE, (latitude, longitude, distance) -> 300, Double.NaN);
		assertEquals(300, route.getLine().elevation[0], 1e-9);
	}

	@Test
	public void topsGoneOrOfOtherRoutesAreGiven() throws JSONException {
		OsmNode bottom = bottom();
		OsmNode top = top();
		RouteLine kept = RouteLine.fromWay(way(routeWayTags(), bottom, top), nodes);
		RouteLine gone = RouteLine.fromWay(way(routeWayTags(), bottom,
				node(3, 46.226, -73.7403, new JSONObject())), nodes);
		RouteLines routeLines = new RouteLines();
		assertTrue(routeLines.setRoutes(Arrays.asList(kept, gone),
				Collections.emptyList()).isEmpty());
		assertTrue(routeLines.isTop(3));

		// Loaded again as it was, the top keeps its pin.
		RouteLine reloaded = RouteLine.fromWay(way(routeWayTags(), bottom, top), nodes);
		List<GeoNode> stale = routeLines.setRoutes(Collections.singletonList(reloaded),
				Collections.emptyList());
		assertEquals(Collections.singletonList(gone.top), stale);
		assertSame(gone.top, stale.get(0));
		assertTrue(routeLines.isTop(top.osmID));
		assertFalse(routeLines.isTop(3));
		assertFalse(routeLines.isTop(bottom.osmID));

		// Another route now ends there: a tap on the pin opens other routes.
		RouteLine neighbour = RouteLine.fromWay(way(routeWayTags(),
				node(4, 46.226, -73.7404, new JSONObject()), top), nodes);
		stale = routeLines.setRoutes(Arrays.asList(reloaded, neighbour),
				Collections.emptyList());
		assertEquals(1, stale.size());
		assertSame(reloaded.top, stale.get(0));
	}

	@Test
	public void topIsThatOfAllTheRoutesOfTheirOwnEndingThere() throws JSONException {
		OsmNode bottom = bottom();
		OsmNode top = top();
		RouteLine first = RouteLine.fromWay(way(routeWayTags(), bottom, top), nodes);
		RouteLine last = RouteLine.fromWay(way(routeWayTags(),
				node(3, 46.226, -73.7403, new JSONObject()), top), nodes);
		RouteLines routeLines = new RouteLines();
		routeLines.setRoutes(Arrays.asList(first, last), Collections.emptyList());
		RouteWay.Top shared = routeLines.getTop(top.osmID);
		assertEquals(top.osmID, shared.getID());
		assertEquals(Arrays.asList(first.bottom, last.way.details), shared.routes);
		assertEquals(Collections.singletonList(shared), new ArrayList<>(routeLines.getTops()));
		assertNull(routeLines.getTop(bottom.osmID));

		// A pitch of a route relation leaves its top to the relation.
		OsmCollectionEntity relation = new OsmCollectionEntity(new JSONObject()
				.put("type", "relation").put("id", 21237508L)
				.put("members", new JSONArray().put(new JSONObject().put("type", "way")
						.put("ref", 1568644445L).put("role", "")))
				.put("tags", routeWayTags().put("type", "route").put("route", "climbing")));
		relation.osmNodes = Arrays.asList(bottom.osmID, top.osmID);
		RouteRelation routeRelation = RouteRelation.fromRelation(relation, nodes);
		RouteLine pitch = RouteLine.fromWay(way(routeWayTags(), bottom, top), nodes,
				routeRelation);
		assertEquals(relation.osmID, pitch.routeRelation.route.osmID);
		routeLines.setRoutes(Collections.singletonList(pitch), Collections.emptyList());
		assertTrue(routeLines.isTop(top.osmID));
		assertNull(routeLines.getTop(top.osmID));

		// Along with a route of its own, the top is that route's.
		routeLines.setRoutes(Arrays.asList(first, pitch), Collections.emptyList());
		assertSame(first.top, routeLines.getTop(top.osmID));

		// The relation has its top, which a route of its own ending there shares.
		routeLines.setRoutes(Collections.singletonList(pitch),
				Collections.singletonList(routeRelation));
		assertSame(routeRelation.top, routeLines.getTop(top.osmID));
		routeLines.setRoutes(Arrays.asList(last, pitch),
				Collections.singletonList(routeRelation));
		assertEquals(Arrays.asList(routeRelation.route, last.way.details),
				routeLines.getTop(top.osmID).routes);
	}

	@Test
	public void bareBottomIsPinnedWithTheRouteAsOnTheMap() throws JSONException {
		// As the OSM wiki maps it: a bare route_bottom, the details on the way.
		OsmNode bare = node(5, 46.2258, -73.7403, new JSONObject()
				.put("climbing", "route_bottom").put("sport", "climbing"));
		OsmNode viewpoint = node(6, 46.2261, -73.7403, new JSONObject()
				.put("tourism", "viewpoint"));
		RouteLine route = RouteLine.fromWay(way(routeWayTags().put("name", "Spigolo")
				.put("climbing:grade:uiaa", "6"), bare, viewpoint), nodes);
		RouteLines routeLines = new RouteLines();
		assertTrue(routeLines.setRoutes(Collections.singletonList(route),
				Collections.emptyList()).isEmpty());

		// Its start, and its top, at the viewpoint.
		assertEquals(Collections.singletonList(route.way.start),
				new ArrayList<>(routeLines.getStarts()));
		assertEquals("Spigolo", route.way.start.getName());
		assertSame(route.top, routeLines.getTop(viewpoint.osmID));
		assertSame(route.way.details, route.top.routes.get(0));

		// Loaded again as it was, its start keeps its pin; once the way changed, it goes.
		RouteLine reloaded = RouteLine.fromWay(way(routeWayTags().put("name", "Spigolo")
				.put("climbing:grade:uiaa", "6"), bare, viewpoint), nodes);
		assertTrue(routeLines.setRoutes(Collections.singletonList(reloaded),
				Collections.emptyList()).isEmpty());
		RouteLine renamed = RouteLine.fromWay(way(routeWayTags().put("name", "Spigolo Bonatti")
				.put("climbing:grade:uiaa", "6"), bare, viewpoint), nodes);
		List<GeoNode> stale = routeLines.setRoutes(Collections.singletonList(renamed),
				Collections.emptyList());
		assertTrue(stale.contains(reloaded.way.start));
		assertSame(renamed.way.start, routeLines.getStarts().iterator().next());

		// The bottom of the next pitch has its start, which the top of the one below leaves it.
		OsmNode upperTop = node(7, 46.2262, -73.7403, new JSONObject());
		RouteLine upper = RouteLine.fromWay(way(routeWayTags(), viewpoint, upperTop), nodes);
		stale = routeLines.setRoutes(Arrays.asList(renamed, upper), Collections.emptyList());
		assertTrue(stale.contains(renamed.top));
		assertNull(routeLines.getTop(viewpoint.osmID));
		Set<Long> startIds = new HashSet<>();
		for (RouteWay.Start start : routeLines.getStarts()) {
			startIds.add(start.getID());
		}
		assertEquals(new HashSet<>(Arrays.asList(bare.osmID, viewpoint.osmID)), startIds);
		assertTrue("Its line still ends there", routeLines.isTop(viewpoint.osmID));

		// A pitch of a route relation leaves its start to the relation, and so does a route
		// of its own starting where a route relation does.
		OsmCollectionEntity relation = new OsmCollectionEntity(new JSONObject()
				.put("type", "relation").put("id", 21237508L)
				.put("members", new JSONArray().put(new JSONObject().put("type", "way")
						.put("ref", 1568644445L).put("role", "")))
				.put("tags", routeWayTags().put("type", "route").put("route", "climbing")));
		relation.osmNodes = Arrays.asList(bare.osmID, viewpoint.osmID);
		RouteRelation routeRelation = RouteRelation.fromRelation(relation, nodes);
		RouteLine pitch = RouteLine.fromWay(way(routeWayTags(), bare, viewpoint), nodes,
				routeRelation);
		routeLines.setRoutes(Collections.singletonList(pitch),
				Collections.singletonList(routeRelation));
		assertTrue(routeLines.getStarts().isEmpty());
		routeLines.setRoutes(Arrays.asList(pitch, renamed),
				Collections.singletonList(routeRelation));
		assertTrue(routeLines.getStarts().isEmpty());
	}

	@Test
	public void routesStartingAtTheSameBareNodeShareItsPinAsOnTheMap() throws JSONException {
		OsmNode bare = node(5, 46.2258, -73.7403, new JSONObject()
				.put("climbing", "route_bottom").put("sport", "climbing"));
		OsmNode leftTop = node(6, 46.2261, -73.7404, new JSONObject());
		OsmNode rightTop = node(7, 46.2261, -73.7402, new JSONObject());
		RouteLine hard = RouteLine.fromWay(wayWithId(10, routeWayTags().put("name", "Hard")
				.put("climbing:grade:uiaa", "7"), bare, rightTop), nodes);
		RouteLine easy = RouteLine.fromWay(wayWithId(20, routeWayTags().put("name", "Easy")
				.put("climbing:grade:uiaa", "5"), bare, leftTop), nodes);
		RouteLines routeLines = new RouteLines();
		routeLines.setRoutes(Arrays.asList(hard, easy), Collections.emptyList());

		// One start, of both, the easiest first; each its own top.
		assertEquals(1, routeLines.getStarts().size());
		RouteWay.Start shared = routeLines.getStarts().iterator().next();
		assertEquals(bare.osmID, shared.getID());
		assertEquals(Arrays.asList(easy.way.details, hard.way.details), shared.routes);
		assertSame(hard.top, routeLines.getTop(rightTop.osmID));
		assertSame(easy.top, routeLines.getTop(leftTop.osmID));

		// Loaded again as they were, it keeps its pin; once one more route starts there, it
		// goes, to be drawn with it.
		assertTrue(routeLines.setRoutes(Arrays.asList(easy, hard), Collections.emptyList())
				.isEmpty());
		RouteLine another = RouteLine.fromWay(wayWithId(30, routeWayTags()
				.put("name", "Another"), bare, leftTop), nodes);
		List<GeoNode> stale = routeLines.setRoutes(Arrays.asList(easy, hard, another),
				Collections.emptyList());
		assertTrue(stale.contains(shared));
		assertEquals(3, routeLines.getStarts().iterator().next().routes.size());
	}

	@Test
	public void linesOfTheOthersOfAStartFadeAsOnTheMap() throws JSONException {
		OsmNode bare = node(8, 46.2258, -73.7403, new JSONObject()
				.put("climbing", "route_bottom").put("sport", "climbing"));
		OsmNode top = node(9, 46.2261, -73.7404, new JSONObject());
		RouteLine hard = RouteLine.fromWay(wayWithId(40, routeWayTags().put("name", "Hard")
				.put("climbing:grade:uiaa", "7"), bare, top), nodes);
		RouteLine easy = RouteLine.fromWay(wayWithId(50, routeWayTags().put("name", "Easy")
				.put("climbing:grade:uiaa", "5"), bare, top), nodes);
		RouteLine alone = RouteLine.fromWay(way(routeWayTags(), bottom(), top()), nodes);
		RouteLines routeLines = new RouteLines();
		routeLines.setRoutes(Arrays.asList(hard, easy, alone), Collections.emptyList());

		// The pin shows the easiest first: the other fades.
		assertFalse(routeLines.fades(easy, route -> true));
		assertTrue(routeLines.fades(hard, route -> true));
		RouteWay.Start start = null;
		for (RouteWay.Start each : routeLines.getStarts()) {
			if (each.getID() == bare.osmID) {
				start = each;
			}
		}
		RouteStartPicks.shared().step(start, route -> true, 1);
		try {
			assertTrue(routeLines.fades(easy, route -> true));
			assertFalse(routeLines.fades(hard, route -> true));
		} finally {
			RouteStartPicks.shared().step(start, route -> true, -1);
		}
		// With only one let through, its pin has no arrow, and nothing fades.
		assertFalse(routeLines.fades(hard, route -> route.getName().equals("Easy")));
		// Nor a route whose bottom is a pin of its own.
		assertFalse(routeLines.fades(alone, route -> true));
	}

	private static OsmCollectionEntity wayWithId(long id, JSONObject tags, OsmNode... path)
			throws JSONException {
		OsmCollectionEntity way = way(tags, path);
		way.jsonNodeInfo.put("id", id);
		return new OsmCollectionEntity(way.jsonNodeInfo);
	}

	@Test
	public void laidOutAroundTheObserverOnce() throws JSONException {
		RouteLine route = RouteLine.fromWay(way(routeWayTags(), bottom(), top()), nodes);
		RouteLines routeLines = new RouteLines();
		routeLines.setRoutes(Collections.singletonList(route), Collections.emptyList());
		int[] bottomLookups = {0};
		RouteLines.BottomElevation bottoms = (node, distance) -> {
			bottomLookups[0]++;
			return 295;
		};
		routeLines.update(LATITUDE, LONGITUDE, (latitude, longitude, distance) -> 300, bottoms,
				0, 0);
		assertEquals(1, bottomLookups[0]);
		assertEquals(295, route.getLine().elevation[0], 1e-9);

		// Still, it is left as is.
		routeLines.update(LATITUDE, LONGITUDE, (latitude, longitude, distance) -> 300, bottoms,
				0, 0);
		assertEquals(1, bottomLookups[0]);

		// The terrain loaded more.
		routeLines.update(LATITUDE, LONGITUDE, (latitude, longitude, distance) -> 300, bottoms,
				1, ClimbingHulls.TERRAIN_REBUILD_DELAY_MS);
		assertEquals(2, bottomLookups[0]);
	}
}
