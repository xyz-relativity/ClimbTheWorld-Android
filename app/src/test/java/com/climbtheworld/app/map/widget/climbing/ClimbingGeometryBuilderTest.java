package com.climbtheworld.app.map.widget.climbing;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.Color;

import androidx.core.graphics.ColorUtils;

import com.climbtheworld.app.map.DisplayableGeoNode;
import com.climbtheworld.app.map.model.MapBounds;
import com.climbtheworld.app.map.model.MapCoordinate;
import com.climbtheworld.app.map.model.MapZoomLevels;
import com.climbtheworld.app.storage.DataManager;
import com.climbtheworld.app.storage.database.ClimbingTags;
import com.climbtheworld.app.storage.database.GeoNode;
import com.climbtheworld.app.storage.database.OsmCollectionEntity;
import com.climbtheworld.app.storage.database.OsmEntity;
import com.climbtheworld.app.storage.database.OsmNode;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.function.Function;

@RunWith(RobolectricTestRunner.class)
public class ClimbingGeometryBuilderTest {
	private static final String EMPTY_FEATURE_COLLECTION =
			"{\"type\":\"FeatureCollection\",\"features\":[]}";
	private final ClimbingGeometryBuilder builder = new ClimbingGeometryBuilder();

	@Test
	public void areaLabelContainsEscapedNameAndRelationLabelIconBelowCragZoom() {
		ClimbingGeometryBuilder.GeometrySpec area = geometry(
				9, 11, "Grand \"Wall\"", 12);

		String labels = builder.buildHullLabelGeoJson(Collections.singletonList(area), 10.5);

		assertTrue(labels.contains("\"labelKey\":\"key\""));
		assertTrue(labels.contains("\"name\":\"Grand \\\"Wall\\\"\""));
		assertTrue(labels.contains("\"labelIcon\":\"ctw-hull-label-key-12\""));
		assertTrue(labels.contains("\"coordinates\":[24.5,45.5]"));
	}

	@Test
	public void areaLabelIsHiddenWhenCragsStartShowing() {
		ClimbingGeometryBuilder.GeometrySpec area = geometry(9, 11, "Grand Wall", 12);

		assertEquals(EMPTY_FEATURE_COLLECTION,
				builder.buildHullLabelGeoJson(Collections.singletonList(area), 11));
	}

	@Test
	public void cragLabelIsHiddenWhenRoutesAndPoisStartShowing() {
		ClimbingGeometryBuilder.GeometrySpec crag = geometry(11, 16, "North Crag", 37);

		assertTrue(builder.buildHullLabelGeoJson(Collections.singletonList(crag), 15.99)
				.contains("ctw-hull-label-key"));
		assertEquals(EMPTY_FEATURE_COLLECTION,
				builder.buildHullLabelGeoJson(Collections.singletonList(crag), 16));
	}

	@Test
	public void areaLabelUsesTotalRouteCountForPoiIcon() throws Exception {
		OsmCollectionEntity area = new OsmCollectionEntity(new JSONObject()
				.put("id", 456L)
				.put("type", "relation")
				.put("tags", new JSONObject()
						.put("type", "site")
						.put("sport", "climbing")
						.put("climbing", "area")
						.put("name", "Grand Area")));
		List<ClimbingGeometryBuilder.GeometrySpec> geometries = new ArrayList<>();

		builder.addGeometry(geometries, area, Arrays.asList(
				new MapCoordinate(45, 24),
				new MapCoordinate(46, 24),
				new MapCoordinate(45, 25)), 27, null);

		assertEquals(1, geometries.size());
		assertEquals(OsmEntity.EntityClimbingType.area,
				new GeoNode(new JSONObject(area.jsonNodeInfo.toString())).getNodeType());
		assertEquals(27, geometries.get(0).relationElementCount);
		assertTrue(geometries.get(0).getLabelImageId().endsWith("-27"));
	}

	@Test
	public void filteredRouteCountMarksTheLabelAndThePin() throws Exception {
		OsmCollectionEntity area = new OsmCollectionEntity(new JSONObject()
				.put("id", 458L)
				.put("type", "relation")
				.put("tags", new JSONObject()
						.put("type", "site")
						.put("sport", "climbing")
						.put("climbing", "area")
						.put("name", "Grand Area")));
		List<MapCoordinate> triangle = Arrays.asList(
				new MapCoordinate(45, 24),
				new MapCoordinate(46, 24),
				new MapCoordinate(45, 25));
		List<ClimbingGeometryBuilder.GeometrySpec> filtered = new ArrayList<>();
		List<ClimbingGeometryBuilder.GeometrySpec> unfiltered = new ArrayList<>();

		builder.addGeometry(filtered, area, triangle, 0, true, null);
		builder.addGeometry(unfiltered, area, triangle, 0, false, null);

		ClimbingGeometryBuilder.GeometrySpec geometry = filtered.get(0);
		assertTrue(geometry.routeCountFiltered);
		assertNotEquals(unfiltered.get(0).getLabelImageId(), geometry.getLabelImageId());
		GeoNode pin = geometry.pin(geometry.labelCoordinate);
		assertEquals("0", pin.getKey(ClimbingTags.KEY_ROUTES));
		assertTrue(pin.routeCountFiltered);
		GeoNode unfilteredPin = unfiltered.get(0).pin(unfiltered.get(0).labelCoordinate);
		assertEquals("", unfilteredPin.getKey(ClimbingTags.KEY_ROUTES));
		assertFalse(unfilteredPin.routeCountFiltered);
	}

	@Test
	public void unnamedAreaHasNoLabelButKeepsItsRouteCountForItsPin() throws Exception {
		OsmCollectionEntity area = new OsmCollectionEntity(new JSONObject()
				.put("id", 457L)
				.put("type", "relation")
				.put("tags", new JSONObject()
						.put("type", "site")
						.put("sport", "climbing")
						.put("climbing", "area")));
		List<ClimbingGeometryBuilder.GeometrySpec> geometries = new ArrayList<>();

		builder.addGeometry(geometries, area, Arrays.asList(
				new MapCoordinate(45, 24),
				new MapCoordinate(46, 24),
				new MapCoordinate(45, 25)), 27, null);

		assertEquals(1, geometries.size());
		assertNull(geometries.get(0).labelCoordinate);
		assertEquals(27, geometries.get(0).relationElementCount);
	}

	@Test
	public void climbingRouteWayUsesRouteLineZoomLimit() throws Exception {
		OsmCollectionEntity route = new OsmCollectionEntity(new JSONObject()
				.put("id", 123L)
				.put("type", "way")
				.put("tags", new JSONObject()
						.put("sport", "climbing")
						.put("climbing", "route")));
		List<ClimbingGeometryBuilder.GeometrySpec> geometries = new ArrayList<>();

		builder.addGeometry(geometries, route, Arrays.asList(
				new MapCoordinate(45, 24), new MapCoordinate(46, 25)));

		assertEquals(OsmEntity.EntityClimbingType.route, route.entityClimbingType);
		assertEquals(OsmEntity.EntityClimbingType.route,
				new GeoNode(new JSONObject(route.jsonNodeInfo.toString())).getNodeType());
		assertEquals(1, geometries.size());
		assertFalse(geometries.get(0).polygon);
		assertEquals(MapZoomLevels.POI_AND_ROUTE_MIN, geometries.get(0).minZoom, 0);
		assertEquals(EMPTY_FEATURE_COLLECTION,
				builder.buildWayGeoJson(geometries, MapZoomLevels.POI_AND_ROUTE_MIN - 0.01,
						geometry -> false, geometry -> false));
		assertTrue(builder.buildWayGeoJson(geometries, MapZoomLevels.POI_AND_ROUTE_MIN,
				geometry -> false, geometry -> false).contains("LineString"));
	}

	@Test
	public void routeWayIsDrawnInTheColourOfItsGradeAsInTheArView() throws Exception {
		Map<Long, OsmNode> nodes = new HashMap<>();
		OsmCollectionEntity way = routeWay(nodes);
		RouteWay route = ClimbingGeometryBuilder.toRouteWay(way, nodes);
		List<ClimbingGeometryBuilder.GeometrySpec> geometries = new ArrayList<>();
		builder.addGeometry(geometries, way, route.path, -1, route);
		builder.addGeometry(geometries, way(2L, new JSONObject()
				.put("sport", "climbing")
				.put("leisure", "sports_centre")), route.path);

		assertSame(route, geometries.get(0).route);
		String geoJson = builder.buildWayGeoJson(geometries, MapZoomLevels.POI_AND_ROUTE_MIN,
				geometry -> false, geometry -> false);
		assertTrue(geoJson, geoJson.contains("{\"color\":\""
				+ rgba(ColorUtils.setAlphaComponent(route.color, DisplayableGeoNode.LINE_ALPHA))
				+ "\",\"casingColor\":\"" + rgba(DisplayableGeoNode.LINE_CASING_COLOR) + "\"}"));
		// Other ways stay grey, without the dark edge.
		assertTrue(geoJson, geoJson.contains("{\"color\":\"" + rgba(0xee3c3c3c) + "\"}"));
	}

	@Test
	public void ghostRouteWayFadesOutLikeItsPins() throws Exception {
		Map<Long, OsmNode> nodes = new HashMap<>();
		OsmCollectionEntity way = routeWay(nodes);
		RouteWay route = ClimbingGeometryBuilder.toRouteWay(way, nodes);
		List<ClimbingGeometryBuilder.GeometrySpec> geometries = new ArrayList<>();
		builder.addGeometry(geometries, way, route.path, -1, route);
		builder.addGeometry(geometries, way(2L, new JSONObject()
				.put("sport", "climbing")
				.put("leisure", "sports_centre")), route.path);

		String geoJson = builder.buildWayGeoJson(geometries, MapZoomLevels.POI_AND_ROUTE_MIN,
				geometry -> true, geometry -> true);
		int hidden = DisplayableGeoNode.POI_ICON_ALPHA_HIDDEN;
		// As a ghost, however it fades as one of the others of its start.
		assertTrue(geoJson, geoJson.contains("{\"color\":\"" + rgba(ColorUtils.setAlphaComponent(
				route.color, DisplayableGeoNode.LINE_ALPHA * hidden / 255))
				+ "\",\"casingColor\":\"" + rgba(ColorUtils.setAlphaComponent(
				DisplayableGeoNode.LINE_CASING_COLOR,
				Color.alpha(DisplayableGeoNode.LINE_CASING_COLOR) * hidden / 255)) + "\"}"));
		// Only route lines fade with their pins.
		assertTrue(geoJson, geoJson.contains("{\"color\":\"" + rgba(0xee3c3c3c) + "\"}"));
	}

	@Test
	public void otherRouteOfAStartFadesLessThanAGhost() throws Exception {
		Map<Long, OsmNode> nodes = new HashMap<>();
		OsmCollectionEntity way = routeWay(nodes);
		RouteWay route = ClimbingGeometryBuilder.toRouteWay(way, nodes);
		List<ClimbingGeometryBuilder.GeometrySpec> geometries = new ArrayList<>();
		builder.addGeometry(geometries, way, route.path, -1, route);
		builder.addGeometry(geometries, way(2L, new JSONObject()
				.put("sport", "climbing")
				.put("leisure", "sports_centre")), route.path);

		String geoJson = builder.buildWayGeoJson(geometries, MapZoomLevels.POI_AND_ROUTE_MIN,
				geometry -> false, geometry -> true);
		float fade = DisplayableGeoNode.LINE_OTHER_ROUTE_ALPHA;
		assertTrue(geoJson, geoJson.contains("{\"color\":\"" + rgba(ColorUtils.setAlphaComponent(
				route.color, Math.round(DisplayableGeoNode.LINE_ALPHA * fade)))
				+ "\",\"casingColor\":\"" + rgba(ColorUtils.setAlphaComponent(
				DisplayableGeoNode.LINE_CASING_COLOR,
				Math.round(Color.alpha(DisplayableGeoNode.LINE_CASING_COLOR) * fade))) + "\"}"));
		assertTrue(fade > DisplayableGeoNode.POI_ICON_ALPHA_HIDDEN / 255f);
		// Only route lines.
		assertTrue(geoJson, geoJson.contains("{\"color\":\"" + rgba(0xee3c3c3c) + "\"}"));
	}

	@Test
	public void onlyClimbingRouteWaysAreRoutes() throws Exception {
		Map<Long, OsmNode> nodes = new HashMap<>();
		OsmCollectionEntity route = routeWay(nodes);
		assertNotNull(ClimbingGeometryBuilder.toRouteWay(route, nodes));

		JSONObject crag = new JSONObject(route.jsonNodeInfo.toString());
		crag.getJSONObject("tags").put("climbing", "crag");
		assertNull(ClimbingGeometryBuilder.toRouteWay(new OsmCollectionEntity(crag), nodes));
		JSONObject relation = new JSONObject(route.jsonNodeInfo.toString()).put("type", "relation");
		assertNull(ClimbingGeometryBuilder.toRouteWay(new OsmCollectionEntity(relation), nodes));
	}

	@Test
	public void waysUsePoiZoomLimit() throws Exception {
		List<MapCoordinate> line = Arrays.asList(
				new MapCoordinate(45, 24), new MapCoordinate(46, 25));
		List<ClimbingGeometryBuilder.GeometrySpec> geometries = new ArrayList<>();
		builder.addGeometry(geometries, way(1L, new JSONObject()
				.put("sport", "climbing")
				.put("climbing", "route")), line);
		builder.addGeometry(geometries, way(2L, new JSONObject()
				.put("sport", "climbing")
				.put("leisure", "sports_centre")), line);

		assertEquals(2, geometries.size());
		assertEquals(MapZoomLevels.POI_AND_ROUTE_MIN, geometries.get(0).minZoom, 0);
		assertEquals(MapZoomLevels.AREA_MIN, geometries.get(1).minZoom, 0);
	}

	@Test
	public void collectionsThatAreNoClimbingFeatureAreNotDrawn() throws Exception {
		List<MapCoordinate> triangle = Arrays.asList(
				new MapCoordinate(45, 24),
				new MapCoordinate(46, 24),
				new MapCoordinate(45, 25));
		List<ClimbingGeometryBuilder.GeometrySpec> geometries = new ArrayList<>();
		OsmCollectionEntity cliff = way(1L, new JSONObject()
				.put("sport", "climbing")
				.put("natural", "cliff"));
		OsmCollectionEntity cragWay = way(2L, new JSONObject()
				.put("sport", "climbing")
				.put("climbing", "crag"));
		OsmCollectionEntity multipolygonCrag = relation(3L, new JSONObject()
				.put("type", "multipolygon")
				.put("sport", "climbing")
				.put("climbing", "crag"));
		for (OsmCollectionEntity collection : Arrays.asList(cliff, cragWay, multipolygonCrag)) {
			assertEquals(OsmEntity.EntityClimbingType.others, collection.entityClimbingType);
			builder.addGeometry(geometries, collection, triangle);
		}

		assertEquals(Collections.emptyList(), geometries);
	}

	@Test
	public void artificialHullUsesAreaZoomLimit() throws Exception {
		List<ClimbingGeometryBuilder.GeometrySpec> geometries = new ArrayList<>();
		List<MapCoordinate> triangle = Arrays.asList(
				new MapCoordinate(45, 24),
				new MapCoordinate(46, 24),
				new MapCoordinate(45, 25));
		builder.addGeometry(geometries, gymRelation(1L), triangle);

		assertEquals(MapZoomLevels.AREA_MIN, geometries.get(0).minZoom, 0);
		assertEquals(EMPTY_FEATURE_COLLECTION,
				builder.buildHullGeoJson(geometries, MapZoomLevels.AREA_MIN - 0.01));
		assertTrue(builder.buildHullGeoJson(geometries, MapZoomLevels.AREA_MIN)
				.contains("Polygon"));
	}

	@Test
	public void cragWithOneRouteGetsHull() throws Exception {
		List<ClimbingGeometryBuilder.GeometrySpec> geometries = new ArrayList<>();

		builder.addGeometry(geometries, namedCrag(), Collections.singletonList(
				new MapCoordinate(45, 24)), 1, null);

		assertEquals(1, geometries.size());
		assertTrue(geometries.get(0).polygon);
		assertTrue(geometries.get(0).coordinates.size() >= 3);
		assertEquals(45, geometries.get(0).labelCoordinate.getLatitude(), 1e-9);
		assertEquals(24, geometries.get(0).labelCoordinate.getLongitude(), 1e-9);
	}

	@Test
	public void cragWithTwoRoutesGetsHull() throws Exception {
		List<ClimbingGeometryBuilder.GeometrySpec> geometries = new ArrayList<>();

		builder.addGeometry(geometries, namedCrag(), Arrays.asList(
				new MapCoordinate(45, 24), new MapCoordinate(45.001, 24.001)), 2, null);

		assertEquals(1, geometries.size());
		assertTrue(geometries.get(0).polygon);
		assertTrue(geometries.get(0).coordinates.size() >= 3);
		assertEquals(45.0005, geometries.get(0).labelCoordinate.getLatitude(), 1e-9);
		assertEquals(24.0005, geometries.get(0).labelCoordinate.getLongitude(), 1e-9);
		assertTrue(builder.buildHullGeoJson(geometries, MapZoomLevels.CRAG_MIN)
				.contains("Polygon"));
	}

	@Test
	public void cragLabelShowsTheStylesWorkedOutWithItsRoutes() throws Exception {
		List<MapCoordinate> triangle = Arrays.asList(
				new MapCoordinate(45, 24),
				new MapCoordinate(46, 24),
				new MapCoordinate(45, 25));
		List<ClimbingGeometryBuilder.GeometrySpec> styled = new ArrayList<>();
		List<ClimbingGeometryBuilder.GeometrySpec> unstyled = new ArrayList<>();
		builder.addGeometry(styled, namedCrag(), triangle, 2, false,
				new HashSet<>(Arrays.asList(GeoNode.ClimbingStyle.trad,
						GeoNode.ClimbingStyle.sport)), null);
		// Without them, its own.
		builder.addGeometry(unstyled, namedCrag(), triangle, 2, false, null);

		ClimbingGeometryBuilder.GeometrySpec geometry = styled.get(0);
		// Drawn again once they change, as a filter or a newly mapped route can do.
		assertNotEquals(unstyled.get(0).getLabelImageId(), geometry.getLabelImageId());
		assertEquals(Arrays.asList(GeoNode.ClimbingStyle.sport, GeoNode.ClimbingStyle.trad),
				geometry.pin(geometry.labelCoordinate).getPinStyles());
		assertTrue(unstyled.get(0).pin(unstyled.get(0).labelCoordinate).getPinStyles()
				.isEmpty());
	}

	@Test
	public void cragLabelShowsTheGradesOfItsRoutes() throws Exception {
		List<MapCoordinate> triangle = Arrays.asList(
				new MapCoordinate(45, 24),
				new MapCoordinate(46, 24),
				new MapCoordinate(45, 25));
		SortedMap<Integer, Integer> grades = new TreeMap<>();
		grades.put(12, 3);
		List<ClimbingGeometryBuilder.GeometrySpec> graded = new ArrayList<>();
		List<ClimbingGeometryBuilder.GeometrySpec> ungraded = new ArrayList<>();
		builder.addGeometry(graded, namedCrag(), triangle, 3, false,
				new HashSet<GeoNode.ClimbingStyle>(), grades, null);
		builder.addGeometry(ungraded, namedCrag(), triangle, 3, false, null);

		ClimbingGeometryBuilder.GeometrySpec geometry = graded.get(0);
		// Drawn again once they change, as a filter or a newly mapped route can do.
		assertNotEquals(ungraded.get(0).getLabelImageId(), geometry.getLabelImageId());
		assertEquals(grades, geometry.pin(geometry.labelCoordinate).getPinGrades());
		assertEquals(0, ungraded.get(0).pin(geometry.labelCoordinate).getPinGrades().size());

		// Without the grade halo, as the user's settings may have it: another pin again.
		List<ClimbingGeometryBuilder.GeometrySpec> noHalo = new ArrayList<>();
		builder.addGeometry(noHalo, namedCrag(), triangle, 3, false,
				new HashSet<GeoNode.ClimbingStyle>(), null, null);
		assertNotEquals(ungraded.get(0).getLabelImageId(), noHalo.get(0).getLabelImageId());
		assertNotEquals(geometry.getLabelImageId(), noHalo.get(0).getLabelImageId());
		assertFalse(noHalo.get(0).pin(geometry.labelCoordinate).hasGradeHalo());
		assertTrue(ungraded.get(0).pin(geometry.labelCoordinate).hasGradeHalo());
	}

	@Test
	public void onlyAFilteredCountOfNoRouteIsFilteredOut() throws Exception {
		List<MapCoordinate> triangle = Arrays.asList(
				new MapCoordinate(45, 24),
				new MapCoordinate(46, 24),
				new MapCoordinate(45, 25));
		List<ClimbingGeometryBuilder.GeometrySpec> geometries = new ArrayList<>();
		builder.addGeometry(geometries, relation(1L, "crag"), triangle, 0, true, null);
		builder.addGeometry(geometries, relation(2L, "area"), triangle, 0, true, null);
		builder.addGeometry(geometries, relation(3L, "crag"), triangle, 2, true, null);
		builder.addGeometry(geometries, relation(4L, "crag"), triangle, 0, false, null);

		assertTrue(geometries.get(0).isFilteredOut());
		assertTrue(geometries.get(1).isFilteredOut());
		assertFalse(geometries.get(2).isFilteredOut());
		assertFalse(geometries.get(3).isFilteredOut());
	}

	@Test
	public void hullsOfNoMatchingRouteFadeOutAsGhostPins() throws Exception {
		List<MapCoordinate> triangle = Arrays.asList(
				new MapCoordinate(45, 24),
				new MapCoordinate(46, 24),
				new MapCoordinate(45, 25));
		List<ClimbingGeometryBuilder.GeometrySpec> matching = new ArrayList<>();
		builder.addGeometry(matching, relation(1L, "area"), triangle, 3, true, null);
		List<ClimbingGeometryBuilder.GeometrySpec> filteredOut = new ArrayList<>();
		builder.addGeometry(filteredOut, relation(1L, "area"), triangle, 0, true, null);

		String shown = builder.buildHullGeoJson(matching, MapZoomLevels.AREA_MIN);
		String faded = builder.buildHullGeoJson(filteredOut, MapZoomLevels.AREA_MIN);

		int outline = 0xff000000;
		assertTrue(shown.contains(property(ClimbingGeometryBuilder.HULL_FILL_COLOR_PROPERTY,
				DisplayableGeoNode.AREA_HULL_COLOR)));
		assertTrue(shown.contains(property(ClimbingGeometryBuilder.HULL_OUTLINE_COLOR_PROPERTY,
				outline)));
		assertTrue(faded.contains(property(ClimbingGeometryBuilder.HULL_FILL_COLOR_PROPERTY,
				ghost(DisplayableGeoNode.AREA_HULL_COLOR))));
		assertTrue(faded.contains(property(ClimbingGeometryBuilder.HULL_OUTLINE_COLOR_PROPERTY,
				ghost(outline))));
	}

	@Test
	public void theMapCentresOnACragOrAreaWithinTheZoomsOfItsPin() throws Exception {
		PinZoomWindows.Result zooms = PinZoomWindows.compute(Collections.singletonList(
				new PinZoomWindows.Site(ClimbingGeometryBuilder.siteKey(3L), false,
						new MapCoordinate(45, 24), 60, Collections.emptyList(),
						Arrays.asList(new MapCoordinate(45, 24), new MapCoordinate(45.0005, 24)),
						Collections.emptyList())));

		assertSame(zooms.window("3"), ClimbingGeometryBuilder.pinWindow(zooms,
				relation(3L, "crag")));
		// One with no zooms of its own, as one of no node stored: those of its kind.
		PinZoomWindows.Window area = ClimbingGeometryBuilder.pinWindow(zooms,
				relation(1L, "area"));
		assertEquals(MapZoomLevels.AREA_MIN, area.start, 0);
		assertEquals(MapZoomLevels.CRAG_MIN, area.handover, 0);
		PinZoomWindows.Window crag = ClimbingGeometryBuilder.pinWindow(zooms,
				relation(2L, "crag"));
		assertEquals(MapZoomLevels.CRAG_MIN, crag.start, 0);
		assertEquals(MapZoomLevels.POI_AND_ROUTE_MIN, crag.handover, 0);
	}

	@Test
	public void theEditorsFadeOutTheHullsTheyAskFor() throws Exception {
		List<MapCoordinate> triangle = Arrays.asList(
				new MapCoordinate(45, 24),
				new MapCoordinate(46, 24),
				new MapCoordinate(45, 25));
		List<ClimbingGeometryBuilder.GeometrySpec> geometries = new ArrayList<>();
		// One the display filters would fade out, kept, and one they would keep, faded.
		builder.addGeometry(geometries, relation(1L, "crag"), triangle, 0, true, null);
		builder.addGeometry(geometries, relation(2L, "crag"), triangle, 3, true, null);
		String edited = ClimbingGeometryBuilder.collectionKey(geometries.get(0).collection);

		String hulls = builder.buildHullGeoJson(geometries, MapZoomLevels.CRAG_MIN,
				geometry -> !ClimbingGeometryBuilder.collectionKey(geometry.collection)
						.equals(edited));

		assertEquals("relation|1", edited);
		assertTrue(hulls.contains(property(ClimbingGeometryBuilder.HULL_FILL_COLOR_PROPERTY,
				DisplayableGeoNode.CRAG_HULL_COLOR)));
		assertTrue(hulls.contains(property(ClimbingGeometryBuilder.HULL_FILL_COLOR_PROPERTY,
				ghost(DisplayableGeoNode.CRAG_HULL_COLOR))));
	}

	private String property(String name, int color) {
		return "\"" + name + "\":\"" + rgba(color) + "\"";
	}

	private static int ghost(int color) {
		return ColorUtils.setAlphaComponent(color,
				Color.alpha(color) * DisplayableGeoNode.POI_ICON_ALPHA_HIDDEN / 255);
	}

	@Test
	public void hullsAreEmittedAreaThenCrag() throws Exception {
		List<ClimbingGeometryBuilder.GeometrySpec> geometries = new ArrayList<>();
		List<MapCoordinate> triangle = Arrays.asList(
				new MapCoordinate(45, 24),
				new MapCoordinate(46, 24),
				new MapCoordinate(45, 25));
		builder.addGeometry(geometries, relation(2L, "crag"), triangle);
		builder.addGeometry(geometries, relation(3L, "area"), triangle);

		String fills = builder.buildHullGeoJson(geometries, MapZoomLevels.POI_AND_ROUTE_MIN);

		int area =
				fills.indexOf(rgba(com.climbtheworld.app.map.DisplayableGeoNode.AREA_HULL_COLOR));
		int crag =
				fills.indexOf(rgba(com.climbtheworld.app.map.DisplayableGeoNode.CRAG_HULL_COLOR));
		assertTrue(area >= 0 && crag >= 0);
		assertTrue(area < crag);
	}

	@Test
	public void routeRelationsGetNoHull() throws Exception {
		List<ClimbingGeometryBuilder.GeometrySpec> geometries = new ArrayList<>();
		List<MapCoordinate> triangle = Arrays.asList(
				new MapCoordinate(45, 24),
				new MapCoordinate(46, 24),
				new MapCoordinate(45, 25));
		// A multi-pitch route with its pitches as members, as relation 21237508.
		OsmCollectionEntity multiPitch = new OsmCollectionEntity(new JSONObject()
				.put("id", 1L)
				.put("type", "relation")
				.put("tags", new JSONObject()
						.put("type", "route")
						.put("route", "climbing")
						.put("sport", "climbing")
						.put("climbing", "route")
						.put("climbing:pitches", "7")
						.put("name", "Long Route")));
		builder.addGeometry(geometries, multiPitch, triangle);
		builder.addGeometry(geometries, relation(2L, "route"), triangle);
		// Even without climbing=route.
		builder.addGeometry(geometries, new OsmCollectionEntity(new JSONObject()
				.put("id", 3L)
				.put("type", "relation")
				.put("tags", new JSONObject()
						.put("type", "route")
						.put("route", "climbing")
						.put("sport", "climbing"))), triangle);

		assertEquals(OsmEntity.EntityClimbingType.route, multiPitch.entityClimbingType);
		assertEquals(Collections.emptyList(), geometries);
		assertTrue(ClimbingGeometryBuilder.isRouteRelation(multiPitch));
		assertFalse(ClimbingGeometryBuilder.isRouteRelation(relation(4L, "crag")));
		// Its pitches, mapped as ways, are still drawn as routes.
		Map<Long, OsmNode> nodes = new HashMap<>();
		OsmCollectionEntity pitch = routeWay(nodes);
		assertFalse(ClimbingGeometryBuilder.isRouteRelation(pitch));
		builder.addGeometry(geometries, pitch, triangle);
		assertEquals(1, geometries.size());
		assertFalse(geometries.get(0).polygon);
	}

	@Test
	public void cragAndAreaHullsAreBuiltAroundTheirRoutesOnly() throws Exception {
		Map<Long, OsmNode> nodes = new HashMap<>();
		node(nodes, 1L, 45.1, 24, new JSONObject()
				.put("sport", "climbing")
				.put("climbing", "route_bottom"));
		node(nodes, 2L, 45.2, 24, new JSONObject()
				.put("sport", "climbing")
				.put("climbing", "route")
				.put("name", "Node Route"));
		node(nodes, 3L, 45.3, 24, new JSONObject()
				.put("sport", "climbing")
				.put("climbing", "boulder")
				.put("climbing:grade:font", "6a"));
		// Without sport=climbing, a route_bottom is still where a route starts.
		node(nodes, 4L, 45.4, 24, new JSONObject().put("climbing", "route_bottom"));
		node(nodes, 5L, 45.5, 24, new JSONObject()
				.put("sport", "climbing")
				.put("climbing", "route_top"));
		// Left out: a belay, and an outline of the rock.
		node(nodes, 6L, 45.6, 24, new JSONObject().put("climbing:bolt", "anchor"));
		node(nodes, 7L, 45.7, 24, new JSONObject());
		// Of a route mapped as a way or a relation: a point along its line, and the anchor
		// between two of its pitches.
		node(nodes, 8L, 45.8, 24, new JSONObject());
		node(nodes, 9L, 45.9, 24, new JSONObject().put("climbing:bolt", "anchor"));
		List<Long> all = Arrays.asList(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L, 9L);
		Set<Long> routeParts = new HashSet<>(Arrays.asList(1L, 8L, 9L, 5L));
		List<MapCoordinate> routes = Arrays.asList(new MapCoordinate(45.1, 24),
				new MapCoordinate(45.2, 24), new MapCoordinate(45.3, 24),
				new MapCoordinate(45.4, 24), new MapCoordinate(45.5, 24),
				new MapCoordinate(45.8, 24), new MapCoordinate(45.9, 24));

		for (String type : Arrays.asList("crag", "area")) {
			OsmCollectionEntity relation = relation(1L, type);
			relation.osmNodes = all;
			assertEquals(type, routes,
					ClimbingGeometryBuilder.toCoordinates(relation, nodes, routeParts));
			// A top alone is still of a route.
			relation.osmNodes = Arrays.asList(5L, 6L, 7L);
			assertEquals(type, Collections.singletonList(new MapCoordinate(45.5, 24)),
					ClimbingGeometryBuilder.toCoordinates(relation, nodes,
							Collections.emptySet()));
			// Without any route, there is no hull.
			relation.osmNodes = Arrays.asList(6L, 7L, 8L, 9L);
			assertTrue(type, ClimbingGeometryBuilder.toCoordinates(relation, nodes,
					Collections.emptySet()).isEmpty());
		}
		// Other relations, and ways, are drawn through all their nodes.
		OsmCollectionEntity gym = gymRelation(2L);
		gym.osmNodes = all;
		assertEquals(all.size(), ClimbingGeometryBuilder.toCoordinates(gym, nodes,
				Collections.emptySet()).size());
		OsmCollectionEntity gymWay = way(3L, new JSONObject()
				.put("sport", "climbing")
				.put("leisure", "sports_centre"));
		gymWay.osmNodes = all;
		assertEquals(all.size(), ClimbingGeometryBuilder.toCoordinates(gymWay, nodes,
				Collections.emptySet()).size());
	}

	@Test
	public void areaAndCragShowBetweenZoomsOfTheirOwn() throws Exception {
		List<MapCoordinate> triangle = Arrays.asList(new MapCoordinate(45, 24),
				new MapCoordinate(45.001, 24), new MapCoordinate(45, 24.001));
		PinZoomWindows.Result zooms = PinZoomWindows.compute(Arrays.asList(
				site(1L, true, new MapCoordinate(45, 24), Arrays.asList(2L, 3L),
						Collections.emptyList(), Collections.emptyList()),
				site(2L, false, new MapCoordinate(45, 24), Collections.emptyList(),
						spaced(45, 24, 4), Arrays.asList(21L, 22L)),
				site(3L, false, new MapCoordinate(45.01, 24), Collections.emptyList(),
						spaced(45.01, 24, 4), Collections.emptyList())));
		PinZoomWindows.Window area = zooms.window(ClimbingGeometryBuilder.siteKey(1L));
		PinZoomWindows.Window crag = zooms.window(ClimbingGeometryBuilder.siteKey(2L));

		List<ClimbingGeometryBuilder.GeometrySpec> geometries = new ArrayList<>();
		builder.addGeometry(geometries, relation(1L, "area"), triangle, 8, false,
				Collections.emptyList(), Collections.emptySortedMap(), null, zooms);
		builder.addGeometry(geometries, relation(2L, "crag"), triangle, 4, false,
				Collections.emptyList(), Collections.emptySortedMap(), null, zooms);
		// One with no zooms of its own keeps the levels of its kind.
		builder.addGeometry(geometries, relation(9L, "crag"), triangle, 4, false,
				Collections.emptyList(), Collections.emptySortedMap(), null, zooms);

		// The hull comes with the pin and stays; the pin goes where the area hands over.
		assertEquals(MapZoomLevels.AREA_MIN, geometries.get(0).minZoom, 0);
		assertEquals(0, geometries.get(0).maxZoom, 0);
		assertEquals(area.handover, geometries.get(0).labelMaxZoom, 0);
		assertTrue(area.handover < MapZoomLevels.CRAG_MIN);
		// The crag shows from where its area hands over.
		assertEquals(area.handover, geometries.get(1).minZoom, 0);
		assertEquals(crag.handover, geometries.get(1).labelMaxZoom, 0);
		assertEquals(MapZoomLevels.CRAG_MIN, geometries.get(2).minZoom, 0);
		assertEquals(MapZoomLevels.POI_AND_ROUTE_MIN, geometries.get(2).labelMaxZoom, 0);
	}

	@Test
	public void routeWayShowsWithThePinsOfItsNodes() throws Exception {
		Map<Long, OsmNode> nodes = new HashMap<>();
		OsmCollectionEntity way = routeWay(nodes);
		way.osmNodes = Arrays.asList(11L, 12L);
		List<MapCoordinate> line = ClimbingGeometryBuilder.toCoordinates(way, nodes,
				Collections.emptySet());
		// The bottom is in a crag of an area, which lists only where the route starts.
		PinZoomWindows.Result zooms = PinZoomWindows.compute(Arrays.asList(
				site(5L, false, new MapCoordinate(46.2259683, -73.7403424),
						Collections.emptyList(), spaced(46.2259683, -73.7403424, 4),
						Collections.singletonList(11L)),
				site(6L, true, new MapCoordinate(46.2259683, -73.7403424),
						Collections.singletonList(5L), Collections.emptyList(),
						Collections.emptyList())));
		float cragHandsOver = zooms.window(ClimbingGeometryBuilder.siteKey(5L)).handover;
		assertTrue(cragHandsOver < MapZoomLevels.POI_AND_ROUTE_MIN);

		List<ClimbingGeometryBuilder.GeometrySpec> geometries = new ArrayList<>();
		builder.addGeometry(geometries, way, line, -1, false, Collections.emptyList(),
				Collections.emptySortedMap(), ClimbingGeometryBuilder.toRouteWay(way, nodes),
				zooms);
		// A gym's outline stays at the area level.
		OsmCollectionEntity gymWay = way(3L, new JSONObject()
				.put("sport", "climbing")
				.put("leisure", "sports_centre"));
		gymWay.osmNodes = Arrays.asList(11L, 12L);
		builder.addGeometry(geometries, gymWay, line, -1, false, Collections.emptyList(),
				Collections.emptySortedMap(), null, zooms);

		assertEquals(cragHandsOver, geometries.get(0).minZoom, 0);
		assertEquals(MapZoomLevels.AREA_MIN, geometries.get(1).minZoom, 0);
	}

	@Test
	public void sitesAreTheAreaAndCragRelationsWithWhatTheyHold() throws Exception {
		Map<Long, OsmNode> nodes = new HashMap<>();
		JSONObject routeStart = new JSONObject().put("sport", "climbing")
				.put("climbing", "route_bottom");
		node(nodes, 21L, 45.001, 24.001, routeStart);
		node(nodes, 22L, 45.001, 24.002, routeStart);
		// Of the area itself: a route in none of its crags, and the top of one.
		node(nodes, 30L, 45.004, 24.004, routeStart);
		node(nodes, 31L, 45.005, 24.004, new JSONObject().put("sport", "climbing")
				.put("climbing", "route_top"));
		OsmCollectionEntity area = relation(1L, "area", 2L, 3L, 7L, 9L);
		area.osmNodes = Arrays.asList(21L, 22L, 30L, 31L, 41L);
		box(area, 45.01, 24.01, 45, 24);
		OsmCollectionEntity crag = relation(2L, "crag");
		crag.osmNodes = Arrays.asList(21L, 22L);
		box(crag, 45.001, 24.002, 45.001, 24.001);
		// Out of the bounds, so read for the area: a crag, and its node, loaded as the area's.
		node(nodes, 41L, 45.009, 24.009, routeStart);
		OsmCollectionEntity outside = relation(3L, "crag");
		outside.osmNodes = Collections.singletonList(41L);
		box(outside, 45.009, 24.009, 45.009, 24.009);
		OsmCollectionEntity gym = gymRelation(4L);
		// A way of the same ID as a member comes along, a route relation, and a crag none of
		// whose nodes is stored, which is nowhere.
		List<OsmCollectionEntity> stored = Arrays.asList(outside, way(3L, new JSONObject()),
				relation(7L, "crag"), relation(9L, "route"));
		List<List<Long>> read = new ArrayList<>();

		List<PinZoomWindows.Site> sites = ClimbingGeometryBuilder.toSites(
				Arrays.asList(area, crag, gym), nodes, ids -> {
					read.add(new ArrayList<>(ids));
					return stored;
				});

		assertEquals(1, read.size());
		assertEquals(new HashSet<>(Arrays.asList(3L, 7L, 9L)), new HashSet<>(read.get(0)));
		assertEquals(3, sites.size());
		PinZoomWindows.Site areaSite = sites.get(0);
		assertEquals(ClimbingGeometryBuilder.siteKey(1L), areaSite.key);
		assertTrue(areaSite.area);
		assertEquals(Arrays.asList(ClimbingGeometryBuilder.siteKey(2L),
				ClimbingGeometryBuilder.siteKey(3L)), areaSite.children);
		// Only its own route start: not those of its crags, nor the top.
		assertEquals(Collections.singletonList(new MapCoordinate(45.004, 24.004)),
				areaSite.routeStarts);
		assertEquals(area.osmNodes, new ArrayList<>(areaSite.nodes));
		assertEquals(45.005, areaSite.center.getLatitude(), 1e-9);
		assertEquals(24.005, areaSite.center.getLongitude(), 1e-9);
		// The longer side: 0.01 degrees of latitude.
		assertEquals(1112, areaSite.sizeMeters, 1);
		PinZoomWindows.Site cragSite = sites.get(1);
		assertFalse(cragSite.area);
		assertTrue(cragSite.children.isEmpty());
		assertEquals(2, cragSite.routeStarts.size());
		// The one out of the bounds holds its routes as one in them, so that the zooms are
		// the same whatever the bounds; only its nodes are not told, none being in the bounds.
		PinZoomWindows.Site outsideSite = sites.get(2);
		assertEquals(ClimbingGeometryBuilder.siteKey(3L), outsideSite.key);
		assertEquals(Collections.singletonList(new MapCoordinate(45.009, 24.009)),
				outsideSite.routeStarts);
		assertTrue(outsideSite.nodes.isEmpty());
	}

	@Test
	public void sitesOutOfTheBoundsAreReadDownTheNest() throws Exception {
		Map<Long, OsmNode> nodes = new HashMap<>();
		JSONObject routeStart = new JSONObject().put("sport", "climbing")
				.put("climbing", "route_bottom");
		node(nodes, 21L, 45.001, 24.001, routeStart);
		node(nodes, 51L, 45.008, 24.008, routeStart);
		node(nodes, 52L, 45.008, 24.0081, routeStart);
		// In the bounds: the area and one crag. Out of them: a sector of the area, and the
		// crag of that sector.
		OsmCollectionEntity area = relation(1L, "area", 2L, 5L);
		area.osmNodes = Arrays.asList(21L, 51L, 52L);
		box(area, 45.01, 24.01, 45, 24);
		OsmCollectionEntity crag = relation(2L, "crag");
		crag.osmNodes = Collections.singletonList(21L);
		box(crag, 45.001, 24.001, 45.001, 24.001);
		OsmCollectionEntity sector = relation(5L, "area", 6L);
		sector.osmNodes = Arrays.asList(51L, 52L);
		box(sector, 45.008, 24.0081, 45.008, 24.008);
		OsmCollectionEntity sectorCrag = relation(6L, "crag");
		sectorCrag.osmNodes = Arrays.asList(51L, 52L);
		box(sectorCrag, 45.008, 24.0081, 45.008, 24.008);
		Map<Long, OsmCollectionEntity> stored = new HashMap<>();
		stored.put(5L, sector);
		stored.put(6L, sectorCrag);
		List<List<Long>> read = new ArrayList<>();

		List<PinZoomWindows.Site> sites = ClimbingGeometryBuilder.toSites(
				Arrays.asList(area, crag), nodes, ids -> {
					read.add(new ArrayList<>(ids));
					List<OsmCollectionEntity> found = new ArrayList<>();
					for (Long id : ids) {
						if (stored.containsKey(id)) {
							found.add(stored.get(id));
						}
					}
					return found;
				});

		// A level of the nest a read.
		assertEquals(Arrays.asList(Collections.singletonList(5L), Collections.singletonList(6L)),
				read);
		assertEquals(4, sites.size());
		PinZoomWindows.Site sectorSite = sites.get(2);
		assertEquals(ClimbingGeometryBuilder.siteKey(5L), sectorSite.key);
		assertTrue(sectorSite.area);
		assertEquals(Collections.singletonList(ClimbingGeometryBuilder.siteKey(6L)),
				sectorSite.children);
		// Its routes are its crag's.
		assertTrue(sectorSite.routeStarts.isEmpty());
		PinZoomWindows.Site sectorCragSite = sites.get(3);
		assertEquals(ClimbingGeometryBuilder.siteKey(6L), sectorCragSite.key);
		assertEquals(2, sectorCragSite.routeStarts.size());
		assertTrue(sectorCragSite.nodes.isEmpty());
	}

	@Test
	public void cragsHandOverAtTheSameZoomWhicheverOfThemTheBoundsTakeIn() throws Exception {
		Map<Long, OsmNode> nodes = new HashMap<>();
		JSONObject routeStart = new JSONObject().put("sport", "climbing")
				.put("climbing", "route_bottom");
		// Three crags of one area, their routes about 20 m, 5 m and 2 m apart.
		double[] spacings = {0.00025, 0.00006, 0.000025};
		List<OsmCollectionEntity> crags = new ArrayList<>();
		List<Long> areaNodes = new ArrayList<>();
		long nodeId = 100;
		for (int index = 0; index < spacings.length; index++) {
			double latitude = 45.001 + index * 0.004;
			OsmCollectionEntity crag = relation(2L + index, "crag");
			List<Long> cragNodes = new ArrayList<>();
			for (int route = 0; route < 5; route++) {
				node(nodes, nodeId, latitude, 24.001 + route * spacings[index], routeStart);
				cragNodes.add(nodeId++);
			}
			crag.osmNodes = cragNodes;
			areaNodes.addAll(cragNodes);
			box(crag, latitude, 24.001 + 4 * spacings[index], latitude, 24.001);
			crags.add(crag);
		}
		OsmCollectionEntity area = relation(1L, "area", 2L, 3L, 4L);
		area.osmNodes = areaNodes;
		box(area, 45.01, 24.01, 45, 24);
		Function<List<Long>, Collection<OsmCollectionEntity>> stored = ids -> {
			List<OsmCollectionEntity> found = new ArrayList<>();
			for (OsmCollectionEntity crag : crags) {
				if (ids.contains(crag.osmID)) {
					found.add(crag);
				}
			}
			return found;
		};

		List<OsmCollectionEntity> all = new ArrayList<>(crags);
		all.add(area);
		float handover = PinZoomWindows.compute(ClimbingGeometryBuilder.toSites(all, nodes,
				stored)).window(ClimbingGeometryBuilder.siteKey(2L)).handover;

		// A view of one crag only loads it and the area, whose nodes are those of them all.
		for (OsmCollectionEntity crag : crags) {
			PinZoomWindows.Result zooms = PinZoomWindows.compute(ClimbingGeometryBuilder.toSites(
					Arrays.asList(area, crag), nodes, stored));
			assertEquals(handover, zooms.window(ClimbingGeometryBuilder.siteKey(crag.osmID))
					.handover, 0);
			assertEquals(handover, zooms.nodeZoom(crag.osmNodes.get(0)), 0);
		}
	}

	@Test
	public void noSitesReadNothingMore() throws Exception {
		assertTrue(ClimbingGeometryBuilder.toSites(
				Collections.singletonList(gymRelation(4L)), Collections.emptyMap(), ids -> {
					throw new AssertionError("Nothing to read");
				}).isEmpty());
	}

	private static PinZoomWindows.Site site(long id, boolean area, MapCoordinate center,
	                                        List<Long> children,
	                                        List<MapCoordinate> routeStarts, List<Long> nodes) {
		List<String> childKeys = new ArrayList<>();
		for (Long child : children) {
			childKeys.add(ClimbingGeometryBuilder.siteKey(child));
		}
		return new PinZoomWindows.Site(ClimbingGeometryBuilder.siteKey(id), area, center, 100,
				childKeys, routeStarts, nodes);
	}

	/** Route starts in a row to the east, about 20 m from one to the next. */
	private static List<MapCoordinate> spaced(double latitude, double longitude, int count) {
		List<MapCoordinate> starts = new ArrayList<>();
		for (int index = 0; index < count; index++) {
			starts.add(new MapCoordinate(latitude, longitude + index * 0.00025));
		}
		return starts;
	}

	private static void box(OsmCollectionEntity collection, double north, double east,
	                        double south, double west) {
		collection.bBoxNorth = north;
		collection.bBoxEast = east;
		collection.bBoxSouth = south;
		collection.bBoxWest = west;
	}

	/** A site relation of the climbing type, its members the relations of the IDs. */
	private OsmCollectionEntity relation(long id, String climbingType, long... members)
			throws Exception {
		JSONArray memberArray = new JSONArray();
		for (long member : members) {
			memberArray.put(new JSONObject().put("type", "relation").put("ref", member)
					.put("role", ""));
		}
		return new OsmCollectionEntity(new JSONObject()
				.put("id", id)
				.put("type", "relation")
				.put("members", memberArray)
				.put("tags", new JSONObject()
						.put("type", "site")
						.put("sport", "climbing")
						.put("climbing", climbingType)));
	}

	private OsmCollectionEntity relation(long id, JSONObject tags) throws Exception {
		return new OsmCollectionEntity(new JSONObject()
				.put("id", id)
				.put("type", "relation")
				.put("tags", tags));
	}

	/** A gym mapped as a multipolygon. */
	private OsmCollectionEntity gymRelation(long id) throws Exception {
		return relation(id, new JSONObject()
				.put("type", "multipolygon")
				.put("sport", "climbing")
				.put("leisure", "sports_centre"));
	}

	private OsmCollectionEntity relation(long id, String climbingType) throws Exception {
		return new OsmCollectionEntity(new JSONObject()
				.put("id", id)
				.put("type", "relation")
				.put("tags", new JSONObject()
						.put("type", "site")
						.put("sport", "climbing")
						.put("climbing", climbingType)));
	}

	private OsmCollectionEntity namedCrag() throws Exception {
		return new OsmCollectionEntity(new JSONObject()
				.put("id", 789L)
				.put("type", "relation")
				.put("tags", new JSONObject()
						.put("type", "site")
						.put("sport", "climbing")
						.put("climbing", "crag")
						.put("name", "Small Crag")));
	}

	// A multi-pitch route: the details on the bottom, a bare top, and a bare way between them.
	private OsmCollectionEntity routeWay(Map<Long, OsmNode> nodes) throws Exception {
		OsmNode bottom = node(nodes, 11L, 46.2259683, -73.7403424, new JSONObject()
				.put("sport", "climbing")
				.put("climbing", "route_bottom")
				.put("name", "Long Route")
				.put("climbing:grade:uiaa", "6+"));
		OsmNode top = node(nodes, 12L, 46.2260824, -73.7403542, new JSONObject());
		return new OsmCollectionEntity(new JSONObject()
				.put("id", 1L)
				.put("type", "way")
				.put("nodes", new JSONArray().put(bottom.osmID).put(top.osmID))
				.put("tags", new JSONObject()
						.put("sport", "climbing")
						.put("climbing", "route")
						.put("climbing:pitches", "3")));
	}

	private static OsmNode node(Map<Long, OsmNode> nodes, long id, double latitude,
	                            double longitude, JSONObject tags) throws Exception {
		OsmNode node = new OsmNode(new JSONObject().put("type", "node").put("id", id)
				.put("lat", latitude).put("lon", longitude).put("tags", tags));
		nodes.put(id, node);
		return node;
	}

	private OsmCollectionEntity way(long id, JSONObject tags) throws Exception {
		return new OsmCollectionEntity(new JSONObject()
				.put("id", id)
				.put("type", "way")
				.put("tags", tags));
	}

	private String rgba(int color) {
		return "rgba(" + (color >> 16 & 0xff) + "," + (color >> 8 & 0xff) + ","
				+ (color & 0xff) + "," + (color >>> 24) / 255.0 + ")";
	}

	@Test
	public void aLoadWithoutTypesReadsEveryFeatureType() {
		List<String> boxesRead = new ArrayList<>();
		DataManager dataManager = new DataManager() {
			@Override
			public List<Long> loadCollectionBBox(Context context, MapBounds bounds,
			                                     OsmEntity.EntityClimbingType... types) {
				for (OsmEntity.EntityClimbingType type : types) {
					boxesRead.add(type.name());
				}
				return Collections.emptyList();
			}

			@Override
			public Map<String, OsmCollectionEntity> loadCollectionData(Context context,
			                                                           List<Long> ids) {
				return Collections.emptyMap();
			}
		};

		assertTrue(builder.load(RuntimeEnvironment.getApplication(),
				MapBounds.fromUnwrapped(46, 25, 45, 24), dataManager).isEmpty());

		List<String> features = new ArrayList<>();
		for (OsmEntity.EntityClimbingType type : OsmEntity.EntityClimbingType.features()) {
			features.add(type.name());
		}
		assertEquals(features, boxesRead);
	}

	@Test
	public void zoomLevelsAreWhereTheGeometriesAndTheirLabelsComeAndGo() {
		ClimbingGeometryBuilder.GeometrySpec capped = new ClimbingGeometryBuilder.GeometrySpec(
				"capped", Arrays.asList(new MapCoordinate(45, 24), new MapCoordinate(46, 24)),
				false, 0, 0, 12, 16, null, null, 0, false, Collections.emptyList(),
				Collections.emptySortedMap(), 0, null, null);
		Set<Float> levels = ClimbingGeometryBuilder.zoomLevels(Arrays.asList(
				geometry(MapZoomLevels.AREA_MIN, MapZoomLevels.CRAG_MIN, "Area", 3),
				geometry(MapZoomLevels.CRAG_MIN, 0, "Crag", 2),
				capped));
		assertEquals(new HashSet<>(Arrays.asList(MapZoomLevels.AREA_MIN, MapZoomLevels.CRAG_MIN,
				12f, 16f)), levels);
	}

	@Test
	public void noZoomLevelsWithoutGeometries() {
		assertTrue(ClimbingGeometryBuilder.zoomLevels(Collections.emptyList()).isEmpty());
	}

	private ClimbingGeometryBuilder.GeometrySpec geometry(float minZoom, float labelMaxZoom,
	                                                      String name, int elementCount) {
		return new ClimbingGeometryBuilder.GeometrySpec("key", Arrays.asList(
				new MapCoordinate(45, 24),
				new MapCoordinate(46, 24),
				new MapCoordinate(45, 25)), true, 0, 0, minZoom, 0,
				new MapCoordinate(45.5, 24.5), name, elementCount, false, Collections.emptyList(),
				Collections.emptySortedMap(), labelMaxZoom, null, null);
	}
}
