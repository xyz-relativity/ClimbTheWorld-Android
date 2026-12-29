package com.climbtheworld.app.map.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import com.climbtheworld.app.configs.Configs;
import com.climbtheworld.app.map.DisplayableGeoNode;
import com.climbtheworld.app.map.marker.RouteStartPins;
import com.climbtheworld.app.map.model.MapCoordinate;
import com.climbtheworld.app.map.model.MapZoomLevels;
import com.climbtheworld.app.map.widget.climbing.ClimbingGeometryBuilder;
import com.climbtheworld.app.map.widget.climbing.PinZoomWindows;
import com.climbtheworld.app.map.widget.climbing.RouteNumbers;
import com.climbtheworld.app.map.widget.climbing.RouteRelation;
import com.climbtheworld.app.map.widget.climbing.RouteStartPicks;
import com.climbtheworld.app.map.widget.climbing.RouteWay;
import com.climbtheworld.app.storage.DataManager;
import com.climbtheworld.app.storage.database.GeoNode;
import com.climbtheworld.app.storage.database.OsmCollectionEntity;
import com.climbtheworld.app.storage.database.OsmNode;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

@RunWith(RobolectricTestRunner.class)
public class MapLibreMapWidgetTest {
	@Test
	public void artificialPoiIsVisibleAtAreaZoom() throws Exception {
		GeoNode gym = nodeWithTags(new JSONObject()
				.put("sport", "climbing")
				.put("leisure", "sports_centre"));
		// A climbing hall is a building area, shown with a pin at its center.
		GeoNode buildingGym = new GeoNode(new JSONObject()
				.put("id", 2L)
				.put("type", "way")
				.put("tags", new JSONObject()
						.put("sport", "climbing")
						.put("building", "yes")));
		GeoNode crag = nodeWithTags(new JSONObject()
				.put("sport", "climbing")
				.put("climbing", "crag"));

		assertTrue(MapLibreMapWidget.isPoiVisibleAtZoom(gym, MapZoomLevels.AREA_MIN));
		assertTrue(MapLibreMapWidget.isPoiVisibleAtZoom(buildingGym, MapZoomLevels.AREA_MIN));
		assertFalse(MapLibreMapWidget.isPoiVisibleAtZoom(crag, MapZoomLevels.AREA_MIN));
		assertFalse(MapLibreMapWidget.isPoiVisibleAtZoom(gym,
				MapZoomLevels.AREA_MIN - 0.01));
	}

	@Test
	public void allPoisAreVisibleAtTheRegularPoiZoom() throws Exception {
		GeoNode crag = nodeWithTags(new JSONObject()
				.put("sport", "climbing")
				.put("climbing", "crag"));

		assertTrue(MapLibreMapWidget.isPoiVisibleAtZoom(crag,
				MapZoomLevels.POI_AND_ROUTE_MIN));
	}

	@Test
	public void nodeOfACragShowsFromWhereTheCragHandsOver() throws Exception {
		GeoNode route = nodeWithTags(new JSONObject()
				.put("sport", "climbing")
				.put("climbing", "route_bottom"));
		GeoNode gym = nodeWithTags(new JSONObject()
				.put("sport", "climbing")
				.put("leisure", "sports_centre"));

		// Sooner than the nodes in no crag, for a crag of few routes.
		assertTrue(MapLibreMapWidget.isPoiVisibleAtZoom(route, 16, 16f));
		assertFalse(MapLibreMapWidget.isPoiVisibleAtZoom(route, 15.9, 16f));
		// Later, for a crowded one.
		assertFalse(MapLibreMapWidget.isPoiVisibleAtZoom(route,
				MapZoomLevels.POI_AND_ROUTE_MIN, 19.5f));
		assertTrue(MapLibreMapWidget.isPoiVisibleAtZoom(route, 19.5, 19.5f));
		// One in no crag, as before.
		assertFalse(MapLibreMapWidget.isPoiVisibleAtZoom(route, 17.9, null));
		assertTrue(MapLibreMapWidget.isPoiVisibleAtZoom(route,
				MapZoomLevels.POI_AND_ROUTE_MIN, null));
		// A gym shows from the area level wherever it is.
		assertTrue(MapLibreMapWidget.isPoiVisibleAtZoom(gym, MapZoomLevels.AREA_MIN, 19.5f));
	}

	@Test
	public void pinsOfARouteWayShowWithItsLine() throws Exception {
		Map<Long, OsmNode> nodes = new HashMap<>();
		OsmNode bottom = node(nodes, 11L, new JSONObject()
				.put("sport", "climbing")
				.put("climbing", "route_bottom")
				.put("name", "Sport 400"));
		OsmNode top = node(nodes, 12L, new JSONObject()
				.put("sport", "climbing")
				.put("climbing", "route_top"));
		OsmNode loose = node(nodes, 13L, new JSONObject()
				.put("sport", "climbing")
				.put("climbing", "route_bottom")
				.put("name", "Loose"));
		OsmNode crowded = node(nodes, 14L, new JSONObject()
				.put("sport", "climbing")
				.put("climbing", "route_bottom")
				.put("name", "Crowded"));
		OsmCollectionEntity way = routeWay(bottom, top);
		RouteWay route = RouteWay.fromWay(way, nodes);
		// The crag lists the bottom only; another, of routes 2 m apart, the crowded node.
		PinZoomWindows.Result zooms = PinZoomWindows.compute(Arrays.asList(
				new PinZoomWindows.Site("crag", false, new MapCoordinate(46.2259683, -73.7403424),
						60, Collections.emptyList(), routeStarts(0.00025, 4),
						Collections.singletonList(11L)),
				new PinZoomWindows.Site("crowded", false,
						new MapCoordinate(46.2259683, -73.7403424), 10, Collections.emptyList(),
						routeStarts(0.000025, 6), Collections.singletonList(14L)),
				// Each the only crag of its area, so that it hands over as its own routes say.
				new PinZoomWindows.Site("area", true, new MapCoordinate(46.2259683, -73.7403424),
						0, Collections.singletonList("crag"), Collections.emptyList(),
						Collections.emptyList()),
				new PinZoomWindows.Site("crowdedArea", true,
						new MapCoordinate(46.2259683, -73.7403424), 0,
						Collections.singletonList("crowded"), Collections.emptyList(),
						Collections.emptyList())));
		float cragHandsOver = zooms.window("crag").handover;
		assertTrue(cragHandsOver < MapZoomLevels.POI_AND_ROUTE_MIN);
		// The line shows with the first of its nodes, see ClimbingGeometryBuilder.wayMinZoom.
		ClimbingGeometryBuilder.GeometrySpec line = new ClimbingGeometryBuilder.GeometrySpec(
				"route|way|1", route.path, false, 0, route.color, cragHandsOver, 0, null, null,
				0, false, Collections.emptyList(), Collections.emptySortedMap(), 0, way, route);
		Map<Long, DisplayableGeoNode> pois = new HashMap<>();
		pois.put(bottom.osmID, new DisplayableGeoNode(new GeoNode(bottom.jsonNodeInfo)));
		pois.put(loose.osmID, new DisplayableGeoNode(new GeoNode(loose.jsonNodeInfo)));
		pois.put(crowded.osmID, new DisplayableGeoNode(new GeoNode(crowded.jsonNodeInfo)));
		MapLibreMapWidget.addRouteWay(pois, route);

		Map<Long, Float> minZooms = MapLibreMapWidget.poiMinZooms(pois.values(), zooms,
				Collections.singletonList(line), Collections.emptyMap());

		assertEquals(cragHandsOver, minZooms.get(bottom.osmID), 0);
		// The top is in no crag, and goes with the route.
		assertEquals(cragHandsOver, minZooms.get(top.osmID), 0);
		// One in no crag shows from the POI level, as those not told.
		assertFalse(minZooms.containsKey(loose.osmID));
		assertEquals(zooms.window("crowded").handover, minZooms.get(crowded.osmID), 0);
		assertTrue(minZooms.get(crowded.osmID) > MapZoomLevels.POI_AND_ROUTE_MIN);
	}

	@Test
	public void anEditedCragGoesInTheMiddleOfItsHullAsTheMapPutsItsPin() throws Exception {
		OsmCollectionEntity crag = new OsmCollectionEntity(new JSONObject()
				.put("id", 5L)
				.put("type", "relation")
				.put("members", new JSONArray())
				.put("tags", new JSONObject()
						.put("type", "site")
						.put("sport", "climbing")
						.put("climbing", "crag")
						.put("name", "Crag")));
		MapCoordinate hullMiddle = new MapCoordinate(45, 26);
		ClimbingGeometryBuilder.GeometrySpec hull = new ClimbingGeometryBuilder.GeometrySpec(
				"crag|relation|5", Arrays.asList(new MapCoordinate(45, 25.999),
				new MapCoordinate(45.001, 26), new MapCoordinate(45, 26.001)), true, 0, 0, 12, 0,
				hullMiddle, "Crag", 3, false, Collections.emptyList(),
				Collections.emptySortedMap(), 15, crag, null);
		Map<String, ClimbingGeometryBuilder.GeometrySpec> hulls =
				MapLibreMapWidget.hullsByCollection(Collections.singletonList(hull));
		// Its pin, placed in the middle of its members, a little off the hull's middle.
		GeoNode pin = new GeoNode(crag.jsonNodeInfo);
		pin.updatePOILocation(45.0002, 26.0003, 0);
		// A node of the same ID, as nodes and relations number apart.
		GeoNode node = new GeoNode(new JSONObject().put("type", "node").put("id", 5L)
				.put("lat", 45.1).put("lon", 26.1));

		assertSame(hullMiddle, MapLibreMapWidget.editMarkerLocation(pin, hulls));
		MapCoordinate nodePlace = MapLibreMapWidget.editMarkerLocation(node, hulls);
		assertEquals(45.1, nodePlace.getLatitude(), 0);
		assertEquals(26.1, nodePlace.getLongitude(), 0);
		// Not loaded: where it is.
		MapCoordinate own = MapLibreMapWidget.editMarkerLocation(pin, Collections.emptyMap());
		assertEquals(45.0002, own.getLatitude(), 0);
		assertEquals(26.0003, own.getLongitude(), 0);
	}

	@Test
	public void everyRelationPinOfTheZoomShows() {
		List<ClimbingGeometryBuilder.GeometrySpec> geometries = new ArrayList<>();
		// More crags in no area than the map ever showed at once, showing from the area level,
		// and one whose pin comes later.
		for (int index = 0; index < 500; index++) {
			geometries.add(relationPin("crag" + index, 24 + index * 0.01,
					MapZoomLevels.AREA_MIN));
		}
		geometries.add(relationPin("later", 26.1, 12));

		List<ClimbingGeometryBuilder.GeometrySpec> atAreaLevel =
				MapLibreMapWidget.hullLabelsToShow(geometries, MapZoomLevels.AREA_MIN);
		List<ClimbingGeometryBuilder.GeometrySpec> closer =
				MapLibreMapWidget.hullLabelsToShow(geometries, 12);

		// All of them showing at the zoom, as loaded.
		assertEquals(500, atAreaLevel.size());
		assertEquals("crag0", atAreaLevel.get(0).key);
		assertEquals("crag499", atAreaLevel.get(499).key);
		assertEquals(501, closer.size());
		assertEquals("later", closer.get(500).key);
		assertTrue(MapLibreMapWidget.hullLabelsToShow(geometries, 6.9).isEmpty());
	}

	/** The hull of a named relation at the longitude, its pin showing from the zoom to 18. */
	private static ClimbingGeometryBuilder.GeometrySpec relationPin(String key, double longitude,
	                                                              float fromZoom) {
		return new ClimbingGeometryBuilder.GeometrySpec(key, Arrays.asList(
				new MapCoordinate(45, longitude), new MapCoordinate(45.001, longitude),
				new MapCoordinate(45, longitude + 0.001)), true, 0, 0, fromZoom, 0,
				new MapCoordinate(45, longitude), key, 3, false, Collections.emptyList(),
				Collections.emptySortedMap(), MapZoomLevels.POI_AND_ROUTE_MIN, null, null);
	}

	/** Route starts in a row to the east, that many degrees from one to the next. */
	private static List<MapCoordinate> routeStarts(double stepDegrees, int count) {
		List<MapCoordinate> starts = new ArrayList<>();
		for (int index = 0; index < count; index++) {
			starts.add(new MapCoordinate(46.2259683, -73.7403424 + index * stepDegrees));
		}
		return starts;
	}

	@Test
	public void headingAccuracyWedgeRoundsUpToWholeSteps() {
		assertEquals(5, MapLibreMapWidget.headingAccuracyWedgeDegrees(0.5));
		assertEquals(5, MapLibreMapWidget.headingAccuracyWedgeDegrees(5));
		assertEquals(10, MapLibreMapWidget.headingAccuracyWedgeDegrees(5.1));
		// Beyond half a turn, every way is as likely: a full circle.
		assertEquals(180, MapLibreMapWidget.headingAccuracyWedgeDegrees(400));
	}

	@Test
	public void noHeadingAccuracyWedgeWithoutAnAccuracy() {
		assertEquals(0, MapLibreMapWidget.headingAccuracyWedgeDegrees(Double.NaN));
		assertEquals(0, MapLibreMapWidget.headingAccuracyWedgeDegrees(0));
	}

	@Test
	public void theSamePoiKeepsItsPin() throws Exception {
		assertEquals(poiIconKey("route_bottom"), poiIconKey("route_bottom"));
	}

	@Test
	public void aRouteTopGetsItsOwnPin() throws Exception {
		// The same node once edited into the top of its route, which has the shorter pin.
		assertNotEquals(poiIconKey("route_bottom"), poiIconKey("route_top"));
	}

	@Test
	public void aNewLengthGetsANewPin() throws Exception {
		// The same route once its length was edited, which its pin shows.
		assertNotEquals(poiIconKey(new JSONObject()
						.put("sport", "climbing")
						.put("climbing", "route_bottom")
						.put("climbing:length", "25")),
				poiIconKey(new JSONObject()
						.put("sport", "climbing")
						.put("climbing", "route_bottom")
						.put("climbing:length", "30")));
	}

	@Test
	public void newRouteStylesGetANewPin() throws Exception {
		// The same crag once a route of another style was mapped in it, or a filter left only
		// routes of other styles, which its pin shows.
		JSONObject crag = new JSONObject().put("sport", "climbing").put("climbing", "crag");
		GeoNode styled = nodeWithTags(crag);
		styled.pinStyles = Collections.singletonList(GeoNode.ClimbingStyle.trad);

		assertNotEquals(poiIconKey(crag),
				MapLibreMapWidget.poiIconKey(new DisplayableGeoNode(styled)));
	}

	@Test
	public void newRouteGradesGetANewPin() throws Exception {
		// The same crag once a route of another grade was mapped in it, or a filter left only
		// routes of other grades, which the spokes of its pin show.
		JSONObject crag = new JSONObject().put("sport", "climbing").put("climbing", "crag");
		GeoNode graded = nodeWithTags(crag);
		graded.pinGrades = new TreeMap<>(Collections.singletonMap(12, 3));

		assertNotEquals(poiIconKey(crag),
				MapLibreMapWidget.poiIconKey(new DisplayableGeoNode(graded)));

		// And another once it has the grade halo, even empty, as when the user's settings turn
		// the halo on.
		GeoNode ungraded = nodeWithTags(crag);
		ungraded.pinGrades = new TreeMap<>();
		assertNotEquals(poiIconKey(crag),
				MapLibreMapWidget.poiIconKey(new DisplayableGeoNode(ungraded)));
	}

	@Test
	public void routeTopIsPinnedWhereverItsBottomIs() throws Exception {
		Map<Long, OsmNode> nodes = new HashMap<>();
		OsmNode bottom = node(nodes, 11L, new JSONObject()
				.put("sport", "climbing")
				.put("climbing", "route_bottom")
				.put("name", "Sport 400"));
		OsmNode top = node(nodes, 12L, new JSONObject()
				.put("sport", "climbing")
				.put("climbing", "route_top"));
		RouteWay route = RouteWay.fromWay(routeWay(bottom, top), nodes);

		// Looking at the top of a 400 m route, its bottom is beyond the loaded area.
		Map<Long, DisplayableGeoNode> pois = new HashMap<>();
		MapLibreMapWidget.addRouteWay(pois, route);
		assertSame(route.top, pois.get(top.osmID).geoNode);
	}

	@Test
	public void bareBottomIsPinnedWithTheRouteAndItsTopToo() throws Exception {
		// As the OSM wiki maps it: a bare route_bottom, the details on the way, and the way
		// ending at a viewpoint.
		Map<Long, OsmNode> nodes = new HashMap<>();
		OsmNode bottom = node(nodes, 11L, new JSONObject()
				.put("sport", "climbing")
				.put("climbing", "route_bottom"));
		OsmNode top = node(nodes, 12L, new JSONObject().put("tourism", "viewpoint"));
		OsmCollectionEntity way = routeWay(bottom, top);
		way.getTags().put("name", "Via dello Spigolo").put("climbing:grade:uiaa", "4+")
				.put("climbing:trad", "yes");
		RouteWay route = RouteWay.fromWay(way, nodes);

		// The loaded pins: the bottom has none of its own.
		Map<Long, DisplayableGeoNode> pois = new HashMap<>();
		MapLibreMapWidget.addRouteWay(pois, route);
		assertEquals(2, pois.size());
		RouteWay.Start start = (RouteWay.Start) pois.get(bottom.osmID).geoNode;
		assertSame(route.start, start);
		assertEquals("Via dello Spigolo", start.getName());
		assertEquals(route.color, RouteWay.gradeColor(start.getTags()));
		// A tap opens the way, see RouteStandIn.
		assertEquals(Collections.singletonList(route.details), start.routes);
		assertEquals(1L, start.routes.get(0).osmID);
		RouteWay.Top routeTop = (RouteWay.Top) pois.get(top.osmID).geoNode;
		assertSame(route.top, routeTop);
		assertEquals(Collections.singletonList(route.details), routeTop.routes);
		assertEquals(Collections.singletonList(route.grade), routeTop.cellGrades());
		// The start is drawn as the route, not as a bare route_bottom.
		assertNotEquals(MapLibreMapWidget.poiIconKey(DataManager.toDisplayableNode(bottom)),
				MapLibreMapWidget.poiIconKey(pois.get(bottom.osmID)));

		// Both show with the line.
		ClimbingGeometryBuilder.GeometrySpec line = new ClimbingGeometryBuilder.GeometrySpec(
				"route|way|1", route.path, false, 0, route.color, 16.5f, 0, null, null, 0, false,
				Collections.emptyList(), Collections.emptySortedMap(), 0, way, route);
		Map<Long, Float> minZooms = MapLibreMapWidget.poiMinZooms(Collections.emptyList(), null,
				Collections.singletonList(line), Collections.emptyMap());
		assertEquals(16.5f, minZooms.get(bottom.osmID), 0);
		assertEquals(16.5f, minZooms.get(top.osmID), 0);
	}

	@Test
	public void startOfARouteTakesTheNodeFromTheTopOfAnother() throws Exception {
		Map<Long, OsmNode> nodes = new HashMap<>();
		OsmNode lowerStart = node(nodes, 11L, new JSONObject().put("climbing", "route_bottom"));
		OsmNode ledge = node(nodes, 12L, new JSONObject().put("climbing", "route_bottom"));
		OsmNode upperTop = node(nodes, 13L, new JSONObject().put("climbing", "route_top"));
		RouteWay lower = RouteWay.fromWay(routeWay(lowerStart, ledge), nodes);
		OsmCollectionEntity upperWay = routeWay(ledge, upperTop);
		upperWay.jsonNodeInfo.put("id", 2L);
		RouteWay upper = RouteWay.fromWay(new OsmCollectionEntity(upperWay.jsonNodeInfo), nodes);

		// Whichever comes first, as the bottom of the next pitch keeps its pin.
		for (List<RouteWay> order : Arrays.asList(Arrays.asList(lower, upper),
				Arrays.asList(upper, lower))) {
			Map<Long, DisplayableGeoNode> pois = new HashMap<>();
			for (RouteWay route : order) {
				MapLibreMapWidget.addRouteWay(pois, route);
			}
			assertEquals(3, pois.size());
			assertSame(lower.start, pois.get(lowerStart.osmID).geoNode);
			assertSame(upper.start, pois.get(ledge.osmID).geoNode);
			assertSame(upper.top, pois.get(upperTop.osmID).geoNode);
		}
	}

	@Test
	public void routesStartingAtTheSameBareNodeShareItsPin() throws Exception {
		Map<Long, OsmNode> nodes = new HashMap<>();
		OsmNode start = node(nodes, 11L, new JSONObject().put("climbing", "route_bottom"));
		OsmNode leftTop = node(nodes, 12L, new JSONObject());
		OsmNode rightTop = node(nodes, 13L, new JSONObject());
		OsmCollectionEntity leftWay = routeWay(start, leftTop);
		leftWay.jsonNodeInfo.put("id", 7L);
		leftWay.getTags().put("name", "Left").put("climbing:grade:uiaa", "5");
		leftWay = new OsmCollectionEntity(leftWay.jsonNodeInfo);
		RouteWay left = RouteWay.fromWay(leftWay, nodes);
		OsmCollectionEntity rightWay = routeWay(start, rightTop);
		rightWay.getTags().put("name", "Right").put("climbing:grade:uiaa", "7");
		RouteWay right = RouteWay.fromWay(rightWay, nodes);

		for (List<RouteWay> order : Arrays.asList(Arrays.asList(left, right),
				Arrays.asList(right, left))) {
			Map<Long, DisplayableGeoNode> pois = new HashMap<>();
			for (RouteWay route : order) {
				MapLibreMapWidget.addRouteWay(pois, route);
			}
			// One start, of both, the easiest first, as in the A.R. view; both tops.
			RouteWay.Start shared = (RouteWay.Start) pois.get(start.osmID).geoNode;
			assertEquals(Arrays.asList(left.details, right.details), shared.routes);
			assertEquals("Left", shared.pins.get(0).getName());
			assertEquals("Right", shared.pins.get(1).getName());
			assertSame(left.top, pois.get(leftTop.osmID).geoNode);
			assertSame(right.top, pois.get(rightTop.osmID).geoNode);
		}

		// It shows with the first of its routes to show.
		Map<Long, Float> minZooms = MapLibreMapWidget.poiMinZooms(Collections.emptyList(), null,
				Arrays.asList(routeLine(right, rightWay, 16.5f),
						routeLine(left, leftWay, 15.5f)), Collections.emptyMap());
		assertEquals(15.5f, minZooms.get(start.osmID), 0);
		assertEquals(15.5f, minZooms.get(leftTop.osmID), 0);
		assertEquals(16.5f, minZooms.get(rightTop.osmID), 0);
	}

	private static ClimbingGeometryBuilder.GeometrySpec routeLine(RouteWay route,
	                                                              OsmCollectionEntity way,
	                                                              float minZoom) {
		return new ClimbingGeometryBuilder.GeometrySpec("route|way|" + way.osmID, route.path,
				false, 0, route.color, minZoom, 0, null, null, 0, false, Collections.emptyList(),
				Collections.emptySortedMap(), 0, way, route);
	}

	@Test
	public void theStartPinIsDrawnAsItShows() throws Exception {
		Map<Long, OsmNode> nodes = new HashMap<>();
		OsmNode start = node(nodes, 11L, new JSONObject().put("climbing", "route_bottom"));
		OsmNode top = node(nodes, 12L, new JSONObject());
		OsmCollectionEntity easyWay = routeWay(start, top);
		easyWay.jsonNodeInfo.put("id", 7L);
		easyWay.getTags().put("name", "Easy").put("climbing:grade:uiaa", "5");
		OsmCollectionEntity hardWay = routeWay(start, top);
		hardWay.getTags().put("name", "Hard").put("climbing:grade:uiaa", "7");
		RouteWay.Start shared = RouteWay.fromWay(new OsmCollectionEntity(
				easyWay.jsonNodeInfo), nodes).start.with(RouteWay.fromWay(hardWay, nodes).start);

		// The pin of the route shown, as the route pin of a node of its own.
		DisplayableGeoNode easy = RouteStartPins.pinOf(shared, 0, route -> false,
				RouteNumbers.NONE);
		DisplayableGeoNode hard = RouteStartPins.pinOf(shared, 1, route -> false,
				RouteNumbers.NONE);
		assertEquals("Easy", easy.geoNode.getName());
		assertEquals("Hard", hard.geoNode.getName());
		assertEquals(DisplayableGeoNode.POI_ICON_ALPHA_VISIBLE, hard.getAlpha());
		DisplayableGeoNode faded = RouteStartPins.pinOf(shared, 1,
				route -> route.getName().equals("Hard"), RouteNumbers.NONE);
		assertEquals(DisplayableGeoNode.POI_ICON_ALPHA_HIDDEN, faded.getAlpha());

		// Drawn anew for another route, another band, another place of the pointer, or faded
		// out.
		RouteStartPicks.Shown first = new RouteStartPicks.Shown(0, Arrays.asList(0, 1));
		RouteStartPicks.Shown second = new RouteStartPicks.Shown(1, Arrays.asList(0, 1));
		RouteStartPicks.Shown alone = new RouteStartPicks.Shown(1, Collections.emptyList());
		RouteStartPicks.Shown turned = new RouteStartPicks.Shown(1, Arrays.asList(1, 0));
		Set<String> keys = new HashSet<>(Arrays.asList(
				MapLibreMapWidget.startIconKey(shared, easy, first),
				MapLibreMapWidget.startIconKey(shared, hard, second),
				MapLibreMapWidget.startIconKey(shared, hard, turned),
				MapLibreMapWidget.startIconKey(shared, hard, alone),
				MapLibreMapWidget.startIconKey(shared, faded, alone)));
		assertEquals(5, keys.size());
		assertEquals(MapLibreMapWidget.startIconKey(shared, easy, first),
				MapLibreMapWidget.startIconKey(shared,
						RouteStartPins.pinOf(shared, 0, route -> false, RouteNumbers.NONE),
						new RouteStartPicks.Shown(0, Arrays.asList(0, 1))));
	}

	@Test
	public void routeRelationKeepsItsStartOnABareBottom() throws Exception {
		Map<Long, OsmNode> nodes = new HashMap<>();
		OsmNode start = node(nodes, 11L, new JSONObject().put("climbing", "route_bottom"));
		OsmNode top = node(nodes, 13L, new JSONObject().put("climbing", "route_top"));
		OsmNode variant = node(nodes, 14L, new JSONObject());
		OsmCollectionEntity relation = new OsmCollectionEntity(new JSONObject()
				.put("id", 30L)
				.put("type", "relation")
				.put("members", new JSONArray()
						.put(new JSONObject().put("type", "way").put("ref", 9L)))
				.put("tags", new JSONObject()
						.put("type", "route")
						.put("sport", "climbing")
						.put("climbing", "route")
						.put("name", "Long Route")));
		relation.osmNodes = Arrays.asList(11L, 13L);
		RouteRelation routeRelation = RouteRelation.fromRelation(relation, nodes);
		RouteWay other = RouteWay.fromWay(routeWay(start, variant), nodes);
		Map<Long, DisplayableGeoNode> pois = new HashMap<>();

		MapLibreMapWidget.addRouteRelation(pois, routeRelation);
		MapLibreMapWidget.addRouteWay(pois, other);
		assertSame(routeRelation.start, pois.get(start.osmID).geoNode);
		assertSame(other.top, pois.get(variant.osmID).geoNode);
	}

	@Test
	public void routeTopStandsInForTheRouteTopPin() throws Exception {
		Map<Long, OsmNode> nodes = new HashMap<>();
		OsmNode bottom = node(nodes, 11L, new JSONObject()
				.put("sport", "climbing")
				.put("climbing", "route_bottom")
				.put("name", "Long Route"));
		OsmNode top = node(nodes, 12L, new JSONObject()
				.put("sport", "climbing")
				.put("climbing", "route_top")
				.put("name", "Top"));
		RouteWay route = RouteWay.fromWay(routeWay(bottom, top), nodes);
		Map<Long, DisplayableGeoNode> pois = new HashMap<>();
		pois.put(bottom.osmID, DataManager.toDisplayableNode(bottom));
		pois.put(top.osmID, DataManager.toDisplayableNode(top));

		MapLibreMapWidget.addRouteWay(pois, route);
		assertSame(route.top, pois.get(top.osmID).geoNode);
	}

	@Test
	public void routesEndingAtTheSameNodeShareTheTopPin() throws Exception {
		Map<Long, OsmNode> nodes = new HashMap<>();
		OsmNode left = node(nodes, 11L, new JSONObject()
				.put("sport", "climbing")
				.put("climbing", "route_bottom")
				.put("name", "Left"));
		OsmNode right = node(nodes, 13L, new JSONObject()
				.put("sport", "climbing")
				.put("climbing", "route_bottom")
				.put("name", "Right"));
		OsmNode top = node(nodes, 12L, new JSONObject()
				.put("sport", "climbing")
				.put("climbing", "route_top"));
		RouteWay leftRoute = RouteWay.fromWay(routeWay(left, top), nodes);
		RouteWay rightRoute = RouteWay.fromWay(routeWay(right, top), nodes);
		Map<Long, DisplayableGeoNode> pois = new HashMap<>();
		pois.put(top.osmID, DataManager.toDisplayableNode(top));

		MapLibreMapWidget.addRouteWay(pois, leftRoute);
		MapLibreMapWidget.addRouteWay(pois, rightRoute);
		assertEquals(1, pois.size());
		RouteWay.Top shared = (RouteWay.Top) pois.get(top.osmID).geoNode;
		assertEquals(2, shared.routes.size());
		assertSame(leftRoute.bottom, shared.routes.get(0));
		assertSame(rightRoute.bottom, shared.routes.get(1));
		// Its head has a slice for each of them, so it is not drawn as the top of one is.
		assertNotEquals(MapLibreMapWidget.poiIconKey(new DisplayableGeoNode(leftRoute.top)),
				MapLibreMapWidget.poiIconKey(pois.get(top.osmID)));
		// The tops of the routes of one grade are drawn alike, and share their image.
		assertEquals(imageId(new DisplayableGeoNode(leftRoute.top)),
				imageId(new DisplayableGeoNode(rightRoute.top)));

		// It shows with the first of its routes to show.
		List<ClimbingGeometryBuilder.GeometrySpec> lines = new ArrayList<>();
		float zoom = 17;
		for (RouteWay route : Arrays.asList(leftRoute, rightRoute)) {
			lines.add(new ClimbingGeometryBuilder.GeometrySpec("route|way|" + zoom, route.path,
					false, 0, route.color, zoom, 0, null, null, 0, false,
					Collections.emptyList(), Collections.emptySortedMap(), 0,
					routeWay(route == leftRoute ? left : right, top), route));
			zoom -= 1.5f;
		}
		Map<Long, Float> minZooms = MapLibreMapWidget.poiMinZooms(Collections.emptyList(), null,
				lines, Collections.emptyMap());
		assertEquals(17, minZooms.get(left.osmID), 0);
		assertEquals(15.5f, minZooms.get(right.osmID), 0);
		assertEquals(15.5f, minZooms.get(top.osmID), 0);
	}

	@Test
	public void bottomOfTheNextPitchKeepsItsPin() throws Exception {
		Map<Long, OsmNode> nodes = new HashMap<>();
		OsmNode bottom = node(nodes, 11L, new JSONObject()
				.put("sport", "climbing")
				.put("climbing", "route_bottom")
				.put("name", "Pitch 1"));
		OsmNode belay = node(nodes, 12L, new JSONObject()
				.put("sport", "climbing")
				.put("climbing", "route_bottom")
				.put("name", "Pitch 2"));
		RouteWay route = RouteWay.fromWay(routeWay(bottom, belay), nodes);
		Map<Long, DisplayableGeoNode> pois = new HashMap<>();
		pois.put(bottom.osmID, DataManager.toDisplayableNode(bottom));
		DisplayableGeoNode nextPitch = DataManager.toDisplayableNode(belay);
		pois.put(belay.osmID, nextPitch);

		MapLibreMapWidget.addRouteWay(pois, route);
		assertSame(nextPitch, pois.get(belay.osmID));
	}

	@Test
	public void routeRelationIsPinnedAtItsStartAndItsTop() throws Exception {
		Map<Long, OsmNode> nodes = new HashMap<>();
		// Named, so the start has a pin of its own, which the route takes the place of.
		OsmNode start = node(nodes, 11L, new JSONObject()
				.put("sport", "climbing")
				.put("climbing", "route_bottom")
				.put("name", "Start"));
		node(nodes, 12L, new JSONObject().put("climbing:bolt", "anchor"));
		OsmNode top = node(nodes, 13L, new JSONObject()
				.put("climbing", "route_top")
				.put("natural", "tree"));
		OsmCollectionEntity relation = new OsmCollectionEntity(new JSONObject()
				.put("id", 30L)
				.put("type", "relation")
				.put("members", new JSONArray()
						.put(new JSONObject().put("type", "way").put("ref", 1L))
						.put(new JSONObject().put("type", "way").put("ref", 2L)))
				.put("tags", new JSONObject()
						.put("type", "route")
						.put("sport", "climbing")
						.put("climbing", "route")
						.put("name", "Long Route")));
		relation.osmNodes = Arrays.asList(11L, 12L, 12L, 13L);
		RouteRelation route = RouteRelation.fromRelation(relation, nodes);
		Map<Long, DisplayableGeoNode> pois = new HashMap<>();
		pois.put(start.osmID, DataManager.toDisplayableNode(start));

		MapLibreMapWidget.addRouteRelation(pois, route);
		assertEquals(2, pois.size());
		assertSame(route.start, pois.get(start.osmID).geoNode);
		assertSame(route.top, pois.get(top.osmID).geoNode);

		// The anchor between its pitches has the pin of the pitch starting from it.
		List<ClimbingGeometryBuilder.GeometrySpec> lines = new ArrayList<>();
		long[][] pitchNodes = {{11L, 12L}, {12L, 13L}};
		for (int index = 0; index < pitchNodes.length; index++) {
			OsmCollectionEntity way = new OsmCollectionEntity(new JSONObject()
					.put("id", index + 1L)
					.put("type", "way")
					.put("nodes", new JSONArray().put(pitchNodes[index][0])
							.put(pitchNodes[index][1]))
					.put("tags", new JSONObject().put("sport", "climbing")
							.put("climbing", "route")));
			RouteWay pitch = RouteWay.fromWay(way, nodes);
			lines.add(new ClimbingGeometryBuilder.GeometrySpec("route|way|" + index, pitch.path,
					false, 0, pitch.color, 17 + index, 0, null, null, 0, false,
					Collections.emptyList(), Collections.emptySortedMap(), 0, way, pitch));
		}
		Map<Long, RouteRelation> pitchRoutes = RouteRelation.byPitch(List.of(route));
		MapLibreMapWidget.addPitchAnchors(pois, lines, pitchRoutes);
		assertEquals(3, pois.size());
		RouteWay.Top anchor = (RouteWay.Top) pois.get(12L).geoNode;
		assertTrue(anchor.isRouteTop());
		assertEquals(2L, anchor.routes.get(0).osmID);
		assertEquals(2, ((RouteRelation.Pitch) anchor.routes.get(0)).number);
		// It is drawn as an anchor on the way up, and not as the top of a route of its grade.
		RouteWay.Top topOfTheSame = RouteWay.fromWay(routeWay(start, nodes.get(12L)), nodes).top;
		assertEquals(anchor.cellGrades(), topOfTheSame.cellGrades());
		assertNotEquals(MapLibreMapWidget.poiIconKey(new DisplayableGeoNode(topOfTheSame)),
				MapLibreMapWidget.poiIconKey(pois.get(12L)));
		// The pins of the route were left as they are.
		assertSame(route.start, pois.get(start.osmID).geoNode);
		assertSame(route.top, pois.get(top.osmID).geoNode);

		// The route shows whole, its anchor too, with the last of its pitches.
		Map<Long, Float> minZooms = MapLibreMapWidget.poiMinZooms(Collections.emptyList(), null,
				lines, pitchRoutes);
		assertEquals(18f, minZooms.get(start.osmID), 0);
		assertEquals(18f, minZooms.get(12L), 0);
		assertEquals(18f, minZooms.get(top.osmID), 0);
	}

	private static OsmNode node(Map<Long, OsmNode> nodes, long id, JSONObject tags)
			throws Exception {
		OsmNode node = new OsmNode(new JSONObject().put("type", "node").put("id", id)
				.put("lat", 46.2259683 + id * 1e-5).put("lon", -73.7403424).put("tags", tags));
		nodes.put(id, node);
		return node;
	}

	@Test
	public void theHeadingChangesOnceTurnedByADegree() {
		assertFalse(MapLibreMapWidget.headingChanged(10, 10.5));
		assertTrue(MapLibreMapWidget.headingChanged(10, 11));
		assertTrue(MapLibreMapWidget.headingChanged(11, 10));
		// Across north.
		assertTrue(MapLibreMapWidget.headingChanged(359.5, 0.5));
		assertFalse(MapLibreMapWidget.headingChanged(359.8, 0.2));
	}

	@Test
	public void theMapTurnsWithEveryReadingButTheJitterOfAStillDevice() {
		// A device lying still.
		assertFalse(MapLibreMapWidget.cameraBearingChanged(10, 10.02));
		assertFalse(MapLibreMapWidget.cameraBearingChanged(10, 9.98));
		// Turning slowly, at 5 degrees per second read 50 times a second.
		assertTrue(MapLibreMapWidget.cameraBearingChanged(10, 10.1));
		assertTrue(MapLibreMapWidget.cameraBearingChanged(10, 9.9));
		// Across north.
		assertFalse(MapLibreMapWidget.cameraBearingChanged(359.99, 0.01));
		assertTrue(MapLibreMapWidget.cameraBearingChanged(359.95, 0.05));
	}

	@Test
	public void noHeadingShowsDifferentlyFromAnyHeading() {
		assertTrue(MapLibreMapWidget.headingChanged(Double.NaN, 10));
		assertTrue(MapLibreMapWidget.headingChanged(10, Double.NaN));
		assertFalse(MapLibreMapWidget.headingChanged(Double.NaN, Double.NaN));
	}

	@Test
	public void theCameraStaysOnTheObserverOnceTheirPositionIsReal() {
		MapCoordinate madeUp = new MapCoordinate(
				(float) Configs.ConfigKey.virtualCameraDegLat.defaultVal,
				(float) Configs.ConfigKey.virtualCameraDegLon.defaultVal);
		MapCoordinate real = new MapCoordinate(46.2259683, -73.7403424);

		assertTrue(MapLibreMapWidget.staysOnObserver(true, real));
		assertFalse(MapLibreMapWidget.staysOnObserver(false, real));
		// Following waits for the first real position.
		assertFalse(MapLibreMapWidget.staysOnObserver(true, madeUp));
		assertFalse(MapLibreMapWidget.staysOnObserver(false, madeUp));
	}

	@Test
	public void unusedImagesArePrunedAndForgotten() {
		Set<String> registered = new HashSet<>(Arrays.asList("gone", "kept", "gone too"));
		List<String> removed = new ArrayList<>();
		MapLibreMapWidget.pruneImages(registered,
				new HashSet<>(Arrays.asList("kept", "never registered")), removed::add);
		assertEquals(Collections.singleton("kept"), registered);
		assertEquals(new HashSet<>(Arrays.asList("gone", "gone too")), new HashSet<>(removed));
	}

	@Test
	public void aViewZoomedInWellPastItsLoadIsLoadedAgain() {
		assertFalse(MapLibreMapWidget.isZoomedInPastLoad(7, 7));
		assertFalse(MapLibreMapWidget.isZoomedInPastLoad(7, 8.9));
		assertTrue(MapLibreMapWidget.isZoomedInPastLoad(7, 9));
		assertTrue(MapLibreMapWidget.isZoomedInPastLoad(7, 14));
		// Zoomed out, the view leaves the loaded area, which loads it again.
		assertFalse(MapLibreMapWidget.isZoomedInPastLoad(12, 5));
	}

	@Test
	public void imagesGoToTheStyleInBatchesOfLimitedSize() {
		Map<String, Integer> images = new LinkedHashMap<>();
		images.put("a", 40);
		images.put("b", 40);
		images.put("c", 40);
		images.put("big", 500);
		images.put("d", 10);
		List<HashMap<String, Integer>> batches =
				MapLibreMapWidget.imageBatches(images, Integer::longValue, 100);
		// Two fit, the third does not; one bigger than a batch goes alone.
		assertEquals(4, batches.size());
		assertEquals(new HashSet<>(Arrays.asList("a", "b")), batches.get(0).keySet());
		assertEquals(Collections.singleton("c"), batches.get(1).keySet());
		assertEquals(Collections.singleton("big"), batches.get(2).keySet());
		assertEquals(Collections.singleton("d"), batches.get(3).keySet());
		Map<String, Integer> all = new HashMap<>();
		for (HashMap<String, Integer> batch : batches) {
			all.putAll(batch);
		}
		assertEquals(images, all);
	}

	@Test
	public void noImagesMakeNoBatch() {
		assertTrue(MapLibreMapWidget.imageBatches(
				new HashMap<String, Integer>(), Integer::longValue, 100).isEmpty());
	}

	@Test
	public void routeTopsDrawnAlikeShareOnePinImage() throws Exception {
		DisplayableGeoNode top = new DisplayableGeoNode(nodeWithTags(new JSONObject()
				.put("sport", "climbing").put("climbing", "route_top")));
		DisplayableGeoNode otherTop = new DisplayableGeoNode(new GeoNode(new JSONObject()
				.put("id", 2L).put("type", "node").put("lat", 46).put("lon", 25)
				.put("tags", new JSONObject().put("sport", "climbing")
						.put("climbing", "route_top").put("name", "Belay"))));
		// Two tops whose routes are not known, which draw alike.
		assertEquals(MapLibreMapWidget.poiIconKey(top), MapLibreMapWidget.poiIconKey(otherTop));
		assertEquals(imageId(top), imageId(otherTop));
		// A faded top is drawn apart.
		otherTop.setGhost(true);
		assertNotEquals(imageId(top), imageId(otherTop));
	}

	@Test
	public void otherPinsKeepAnImageOfTheirOwn() throws Exception {
		JSONObject tags = new JSONObject().put("sport", "climbing")
				.put("climbing", "route_bottom").put("name", "Route");
		DisplayableGeoNode route = new DisplayableGeoNode(nodeWithTags(tags));
		DisplayableGeoNode sameLooking = new DisplayableGeoNode(new GeoNode(new JSONObject()
				.put("id", 2L).put("type", "node").put("lat", 45).put("lon", 24)
				.put("tags", tags)));
		assertNotEquals(imageId(route), imageId(sameLooking));
		assertNotEquals(imageId(route), imageId(new DisplayableGeoNode(nodeWithTags(
				new JSONObject().put("sport", "climbing").put("climbing", "route_top")))));
	}

	private static String imageId(DisplayableGeoNode poi) {
		return MapLibreMapWidget.poiImageId(poi, MapLibreMapWidget.poiIconKey(poi));
	}

	@Test
	public void theCacheDropsTheLeastRecentlyUsedPin() {
		Map<String, Integer> cache = MapLibreMapWidget.lruCache(2);
		cache.put("first", 1);
		cache.put("second", 2);
		assertEquals(Integer.valueOf(1), cache.get("first"));
		cache.put("third", 3);
		assertEquals(new HashSet<>(Arrays.asList("first", "third")), cache.keySet());
	}

	private static OsmCollectionEntity routeWay(OsmNode bottom, OsmNode top) throws Exception {
		return new OsmCollectionEntity(new JSONObject()
				.put("id", 1L)
				.put("type", "way")
				.put("nodes", new JSONArray().put(bottom.osmID).put(top.osmID))
				.put("tags", new JSONObject()
						.put("sport", "climbing")
						.put("climbing", "route")));
	}

	private String poiIconKey(String climbing) throws Exception {
		return poiIconKey(new JSONObject()
				.put("sport", "climbing")
				.put("climbing", climbing));
	}

	private String poiIconKey(JSONObject tags) throws Exception {
		return MapLibreMapWidget.poiIconKey(new DisplayableGeoNode(nodeWithTags(tags)));
	}

	private GeoNode nodeWithTags(JSONObject tags) throws Exception {
		return new GeoNode(new JSONObject()
				.put("id", 1L)
				.put("type", "node")
				.put("lat", 45)
				.put("lon", 24)
				.put("tags", tags));
	}
}
