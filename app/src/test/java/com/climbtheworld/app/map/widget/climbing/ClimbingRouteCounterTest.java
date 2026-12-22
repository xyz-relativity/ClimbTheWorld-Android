package com.climbtheworld.app.map.widget.climbing;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.climbtheworld.app.converter.tools.GradeSystem;
import com.climbtheworld.app.map.model.MapCoordinate;
import com.climbtheworld.app.storage.DataManager;
import com.climbtheworld.app.storage.database.ClimbingTags;
import com.climbtheworld.app.storage.database.GeoNode;
import com.climbtheworld.app.storage.database.OsmCollectionEntity;
import com.climbtheworld.app.storage.database.OsmEntity;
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
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.function.Predicate;

@RunWith(RobolectricTestRunner.class)
public class ClimbingRouteCounterTest {
	private final Map<Long, OsmNode> nodes = new HashMap<>();
	private final Map<String, OsmCollectionEntity> collections = new HashMap<>();
	private final ClimbingRouteCounter counter = new ClimbingRouteCounter(
			new ClimbingRouteCounter.EntitySource() {
				@Override
				public Map<Long, OsmNode> loadNodes(List<Long> ids) {
					return select(nodes, ids);
				}

				@Override
				public Map<String, OsmCollectionEntity> loadCollections(List<Long> ids) {
					return selectCollections(ids);
				}
			});

	private static <T> Map<Long, T> select(Map<Long, T> source, List<Long> ids) {
		Map<Long, T> result = new HashMap<>();
		for (Long id : ids) {
			if (source.containsKey(id)) {
				result.put(id, source.get(id));
			}
		}
		return result;
	}

	private static JSONObject route(String... styleTags) throws JSONException {
		JSONObject tags = new JSONObject().put("sport", "climbing").put("climbing",
				"route_bottom");
		for (int index = 0; index + 1 < styleTags.length; index += 2) {
			tags.put(styleTags[index], styleTags[index + 1]);
		}
		return tags;
	}

	private static JSONObject routeTop(String... styleTags) throws JSONException {
		return route(styleTags).put("climbing", "route_top");
	}

	private static JSONObject group(String climbingType) throws JSONException {
		return new JSONObject().put("sport", "climbing").put("climbing", climbingType);
	}

	/** The tags of a crag or area relation, a site relation as the OSM wiki has it. */
	private static JSONObject site(String climbingType) throws JSONException {
		return group(climbingType).put("type", "site");
	}

	private static JSONArray members(Object... typeAndRef) throws JSONException {
		JSONArray result = new JSONArray();
		for (int index = 0; index + 1 < typeAndRef.length; index += 2) {
			result.put(new JSONObject().put("type", typeAndRef[index])
					.put("ref", typeAndRef[index + 1]));
		}
		return result;
	}

	@Test
	public void countsNestedRoutesOncePerStyleAndIgnoresCycles() throws JSONException {
		addNode(10, route("climbing:sport", "yes", "climbing:trad", "yes"));
		addNode(11, route("climbing:sport", "yes", "climbing:ice", "no"));
		addNode(30, new JSONObject());
		addCollection(20, "way", route("climbing:boulder", "yes").put("climbing", "route"),
				new JSONArray());
		addCollection(20, "relation", site("crag"), new JSONArray());
		OsmCollectionEntity crag = addCollection(2, "relation", site("crag"),
				members("node", 11, "way", 20, "relation", 1));
		crag.osmNodes = Arrays.asList(11L, 30L);
		OsmCollectionEntity area = addCollection(1, "relation", site("area"),
				members("node", 10, "relation", 2));
		area.osmNodes = Arrays.asList(10L, 11L, 30L);

		ClimbingRouteCounter.RouteSummary areaSummary = counter.summarize(area);
		assertEquals(3, areaSummary.getRouteCount());
		assertEquals(Integer.valueOf(2),
				areaSummary.getStyleCounts().get(GeoNode.ClimbingStyle.sport));
		assertEquals(Integer.valueOf(1),
				areaSummary.getStyleCounts().get(GeoNode.ClimbingStyle.trad));
		assertEquals(Integer.valueOf(1),
				areaSummary.getStyleCounts().get(GeoNode.ClimbingStyle.boulder));
		assertFalse(areaSummary.getStyleCounts().containsKey(GeoNode.ClimbingStyle.ice));

		ClimbingRouteCounter.RouteSummary cragSummary = counter.summarize(crag);
		assertEquals(2, cragSummary.getRouteCount());
		assertEquals(Integer.valueOf(1),
				cragSummary.getStyleCounts().get(GeoNode.ClimbingStyle.sport));
		assertEquals(Integer.valueOf(1),
				cragSummary.getStyleCounts().get(GeoNode.ClimbingStyle.boulder));
	}

	@Test
	public void routeNodeCountsItselfAndOtherNodesCountNothing() throws JSONException {
		OsmNode routeNode = addNode(10, route("climbing:sport", "yes"));
		OsmNode cragNode = addNode(11, group("crag").put("climbing:sport", "12"));

		assertEquals(1, counter.summarize(routeNode).getRouteCount());
		assertEquals(Integer.valueOf(1),
				counter.summarize(routeNode).getStyleCounts().get(GeoNode.ClimbingStyle.sport));
		assertEquals(0, counter.summarize(cragNode).getRouteCount());
		assertEquals(0, counter.summarize(cragNode).getStyleCounts().size());
	}

	@Test
	public void groupsStyleRoutesByGradeEasiestFirstWithUnknownLast() throws JSONException {
		String hard = GradeSystem.uiaa.getGrade(20);
		String easy = GradeSystem.uiaa.getGrade(10);
		int hardIndex = GradeSystem.uiaa.indexOf(hard);
		int easyIndex = GradeSystem.uiaa.indexOf(easy);
		addNode(10, route("climbing:sport", "yes", "climbing:grade:uiaa", hard));
		addNode(11, route("climbing:sport", "yes", "climbing:grade:uiaa", easy));
		addNode(12, route("climbing:sport", "yes", "climbing:grade:uiaa", hard));
		addNode(13, route("climbing:sport", "yes"));
		OsmCollectionEntity crag = addCollection(2, "relation", site("crag"), new JSONArray());
		crag.osmNodes = Arrays.asList(10L, 11L, 12L, 13L);

		SortedMap<Integer, Integer> grades =
				counter.summarize(crag).getGradeCounts(GeoNode.ClimbingStyle.sport);
		assertEquals(Arrays.asList(easyIndex, hardIndex, ClimbingRouteCounter.UNKNOWN_GRADE),
				new ArrayList<>(grades.keySet()));
		assertEquals(Integer.valueOf(1), grades.get(easyIndex));
		assertEquals(Integer.valueOf(2), grades.get(hardIndex));
		assertEquals(Integer.valueOf(1), grades.get(ClimbingRouteCounter.UNKNOWN_GRADE));
		assertEquals(easyIndex, counter.summarize(crag).getMinGrade());
		assertEquals(hardIndex, counter.summarize(crag).getMaxGrade());
		assertTrue(counter.summarize(crag).getGradeCounts(GeoNode.ClimbingStyle.trad).isEmpty());
	}

	@Test
	public void countsRoutesWithNoStyleApartWithTheirGrades() throws JSONException {
		String grade = GradeSystem.uiaa.getGrade(15);
		int gradeIndex = GradeSystem.uiaa.indexOf(grade);
		// As at Geyikbayırı's Anatolia: a name and a grade, but no climbing:<style> tag.
		addNode(10, route("climbing:grade:uiaa", grade));
		addNode(11, route("climbing:grade:uiaa", grade));
		addNode(12, route());
		// A style tagged "no" is no style either.
		addNode(13, route("climbing:sport", "no"));
		addNode(14, route("climbing:sport", "yes", "climbing:grade:uiaa", grade));
		OsmCollectionEntity crag = addCollection(2, "relation", site("crag"), new JSONArray());
		crag.osmNodes = Arrays.asList(10L, 11L, 12L, 13L, 14L);

		ClimbingRouteCounter.RouteSummary summary = counter.summarize(crag);
		assertEquals(5, summary.getRouteCount());
		assertEquals(4, summary.getUnstyledRouteCount());
		assertEquals(Arrays.asList(gradeIndex, ClimbingRouteCounter.UNKNOWN_GRADE),
				new ArrayList<>(summary.getUnstyledGradeCounts().keySet()));
		assertEquals(Integer.valueOf(2), summary.getUnstyledGradeCounts().get(gradeIndex));
		assertEquals(Integer.valueOf(2),
				summary.getUnstyledGradeCounts().get(ClimbingRouteCounter.UNKNOWN_GRADE));
		assertEquals(Collections.singletonMap(GeoNode.ClimbingStyle.sport, 1),
				summary.getStyleCounts());

		assertEquals(0, counter.summarize(nodes.get(14L)).getUnstyledRouteCount());
		assertEquals(1, counter.summarize(nodes.get(12L)).getUnstyledRouteCount());
	}

	@Test
	public void tracksShortestAndLongestRouteLength() throws JSONException {
		addNode(10, route("climbing:sport", "yes", "climbing:length", "25"));
		addNode(11, route("climbing:sport", "yes", "climbing:length", "12.5 m"));
		addNode(12, route("climbing:sport", "yes", "climbing:length", "40 ft"));
		addNode(13, route("climbing:sport", "yes"));
		OsmCollectionEntity crag = addCollection(2, "relation", site("crag"), new JSONArray());
		crag.osmNodes = Arrays.asList(10L, 11L, 12L, 13L);

		ClimbingRouteCounter.RouteSummary summary = counter.summarize(crag);
		assertEquals(12.5, summary.getMinLength(), 0);
		assertEquals(25, summary.getMaxLength(), 0);

		OsmCollectionEntity empty = addCollection(3, "relation", site("crag"), new JSONArray());
		empty.osmNodes = List.of(13L);
		assertTrue(Double.isNaN(counter.summarize(empty).getMinLength()));
		assertTrue(Double.isNaN(counter.summarize(empty).getMaxLength()));
		assertEquals(ClimbingRouteCounter.UNKNOWN_GRADE, counter.summarize(empty).getMinGrade());
		assertEquals(ClimbingRouteCounter.UNKNOWN_GRADE, counter.summarize(empty).getMaxGrade());
	}

	@Test
	public void keepsTheNamesOfNamedRoutesIncludingNestedOnes() throws JSONException {
		addNode(10, route("climbing:sport", "yes", "name", "Été indien"));
		addNode(11, route("climbing:sport", "yes"));
		addNode(12, group("crag").put("name", "Not a route"));
		addCollection(20, "way",
				route("climbing:trad", "yes", "name", " Fissure ").put("climbing", "route"),
				new JSONArray());
		OsmCollectionEntity crag = addCollection(2, "relation", site("crag"),
				members("node", 10, "node", 11, "node", 12, "way", 20));
		crag.osmNodes = Arrays.asList(10L, 11L, 12L);

		assertEquals(new HashSet<>(Arrays.asList("Été indien", "Fissure")),
				new HashSet<>(counter.summarize(crag).getRouteNames()));
		assertTrue(counter.summarize(nodes.get(11L)).getRouteNames().isEmpty());
	}

	@Test
	public void countsARouteWayAndItsTaggedEndsOnce() throws JSONException {
		addNode(10, route("climbing:sport", "yes", "name", "Dharma"));
		addNode(11, routeTop("climbing:sport", "yes", "name", "Dharma"));
		addNode(12, new JSONObject());
		OsmCollectionEntity way = addCollection(20, "way",
				route("climbing:sport", "yes", "name", "Dharma").put("climbing", "route"),
				new JSONArray());
		way.osmNodes = Arrays.asList(10L, 12L, 11L);
		OsmCollectionEntity crag = addCollection(2, "relation", site("crag"),
				members("way", 20));
		crag.osmNodes = Arrays.asList(10L, 12L, 11L);

		ClimbingRouteCounter.RouteSummary cragSummary = counter.summarize(crag);
		assertEquals(1, cragSummary.getRouteCount());
		assertEquals(Integer.valueOf(1),
				cragSummary.getStyleCounts().get(GeoNode.ClimbingStyle.sport));
		assertEquals(List.of("Dharma"), cragSummary.getRouteNames());
		assertEquals(1, counter.summarize(way).getRouteCount());
	}

	@Test
	public void countsARouteTopOnlyWhenNoOtherRouteHasItsName() throws JSONException {
		addNode(10, route("climbing:sport", "yes", "name", "Été indien"));
		addNode(11, routeTop("climbing:sport", "yes", "name", " ete INDIEN "));
		addNode(12, routeTop("climbing:sport", "yes", "name", "Apoplexie"));
		addNode(13, routeTop("climbing:sport", "yes"));
		OsmCollectionEntity crag = addCollection(2, "relation", site("crag"),
				members("node", 10, "node", 11, "node", 12, "node", 13));
		crag.osmNodes = Arrays.asList(10L, 11L, 12L, 13L);

		ClimbingRouteCounter.RouteSummary summary = counter.summarize(crag);
		assertEquals(2, summary.getRouteCount());
		assertEquals(Integer.valueOf(2),
				summary.getStyleCounts().get(GeoNode.ClimbingStyle.sport));
		assertEquals(new HashSet<>(Arrays.asList("Été indien", "Apoplexie")),
				new HashSet<>(summary.getRouteNames()));
		// On its own, a top is the route it marks.
		assertEquals(1, counter.summarize(nodes.get(13L)).getRouteCount());
	}

	@Test
	public void numbersCragRoutesInMemberOrderSkippingTops() throws JSONException {
		addNode(10, route("name", "Dharma"));
		addNode(11, routeTop("name", "Dharma"));
		addNode(12, new JSONObject().put("tourism", "viewpoint"));
		addNode(13, route("name", "Apoplexie"));
		addCollection(20, "way", route("name", "Fissure").put("climbing", "route"),
				new JSONArray());
		OsmCollectionEntity crag = addCollection(2, "relation", site("crag"),
				members("node", 10, "node", 11, "node", 12, "way", 20, "node", 99, "node", 13));

		Map<Long, Integer> expected = new HashMap<>();
		expected.put(10L, 1);
		expected.put(13L, 3);
		assertEquals(expected, counter.numberRoutes(crag).nodes());
		assertTrue(counter.numberRoutes(crag).ways().isEmpty());

		OsmCollectionEntity area = addCollection(1, "relation", site("area"),
				members("node", 10, "node", 13));
		assertTrue(counter.numberRoutes(area).nodes().isEmpty());
		assertTrue(counter.numberRoutes(area).ways().isEmpty());
	}

	@Test
	public void countsARouteRelationOnceWithoutItsPitches() throws JSONException {
		OsmCollectionEntity crag = cragWithAMultiPitch();

		ClimbingRouteCounter.RouteSummary summary = counter.summarize(crag);
		assertEquals(3, summary.getRouteCount());
		assertEquals(new HashSet<>(Arrays.asList("Apoplexie", "Long Route", "Dharma")),
				new HashSet<>(summary.getRouteNames()));
		assertEquals(1, counter.summarize(collections.get("relation|30")).getRouteCount());
	}

	@Test
	public void givesTheNodesOfItsRouteWaysAndRelationsNestedOnesIncluded() throws JSONException {
		OsmCollectionEntity crag = cragWithAMultiPitch();
		addNode(50, route("name", "Fissure"));
		addNode(51, new JSONObject());
		addNode(52, routeTop("name", "Fissure"));
		addCollection(22, "way", route("name", "Fissure").put("climbing", "route"),
				new JSONArray()).osmNodes = Arrays.asList(50L, 51L, 52L);
		OsmCollectionEntity area = addCollection(1, "relation", site("area"),
				members("relation", 2, "way", 22));
		area.osmNodes = Arrays.asList(40L, 10L, 11L, 11L, 12L, 41L, 50L, 51L, 52L);

		// The route relation's start, top and the anchor between its pitches, but not the routes
		// mapped as nodes.
		assertEquals(new HashSet<>(Arrays.asList(10L, 11L, 12L)),
				counter.summarize(crag).getRoutePartNodes());
		// Those of the crags it holds too, and the points along the line of a route way.
		assertEquals(new HashSet<>(Arrays.asList(10L, 11L, 12L, 50L, 51L, 52L)),
				counter.summarize(area).getRoutePartNodes());
		assertTrue(counter.summarize(nodes.get(40L)).getRoutePartNodes().isEmpty());
	}

	@Test
	public void pinShowsTheMappedRouteCountOnACopyOfTheCrag() throws JSONException {
		addNode(10, route());
		addNode(11, route());
		OsmCollectionEntity crag = addCollection(2, "relation",
				site("crag").put(ClimbingTags.KEY_ROUTES, "12"), members("node", 10, "node", 11));
		crag.osmNodes = Arrays.asList(10L, 11L);

		GeoNode pin = counter.pin(crag, new MapCoordinate(45.5, 24.5));

		assertEquals("2", pin.getKey(ClimbingTags.KEY_ROUTES));
		assertEquals(OsmEntity.EntityClimbingType.crag, pin.getNodeType());
		assertEquals(45.5, pin.decimalLatitude, 0);
		assertEquals(24.5, pin.decimalLongitude, 0);
		// The crag keeps its own tags, and no location.
		assertEquals("12", crag.getTags().optString(ClimbingTags.KEY_ROUTES));
		assertFalse(crag.jsonNodeInfo.has(ClimbingTags.KEY_LAT));
	}

	@Test
	public void pinWithoutMappedRoutesShowsTheCragsOwnCountOrNone() throws JSONException {
		OsmCollectionEntity tagged = addCollection(2, "relation",
				site("crag").put(ClimbingTags.KEY_ROUTES, "12"), new JSONArray());
		OsmCollectionEntity untagged = addCollection(3, "relation", site("crag"), new JSONArray());

		assertEquals("12", counter.pin(tagged, new MapCoordinate(45, 24))
				.getKey(ClimbingTags.KEY_ROUTES));
		assertEquals("", ClimbingRouteCounter.pin(untagged, new MapCoordinate(45, 24), 0)
				.getKey(ClimbingTags.KEY_ROUTES));
	}

	@Test
	public void filteredPinCountsOnlyTheMatchingRoutesWhileTheSummaryKeepsAll()
			throws JSONException {
		addNode(10, route("climbing:sport", "yes"));
		addNode(11, route("climbing:trad", "yes"));
		addNode(12, route("climbing:sport", "yes", "climbing:trad", "yes"));
		OsmCollectionEntity crag = addCollection(2, "relation",
				site("crag").put(ClimbingTags.KEY_ROUTES, "12"),
				members("node", 10, "node", 11, "node", 12));
		crag.osmNodes = Arrays.asList(10L, 11L, 12L);

		ClimbingRouteCounter.RouteSummary summary = sportOnly().summarize(crag);
		assertEquals(3, summary.getRouteCount());
		assertEquals(2, summary.getMatchingRouteCount());
		assertTrue(summary.isFiltered());
		assertEquals(Integer.valueOf(2),
				summary.getStyleCounts().get(GeoNode.ClimbingStyle.trad));

		GeoNode pin = sportOnly().pin(crag, new MapCoordinate(45, 24));
		assertEquals("2", pin.getKey(ClimbingTags.KEY_ROUTES));
		assertTrue(pin.routeCountFiltered);
		assertEquals("12", crag.getTags().optString(ClimbingTags.KEY_ROUTES));
	}

	@Test
	public void filteredPinShowsZeroWhenNoRouteMatches() throws JSONException {
		addNode(11, route("climbing:trad", "yes"));
		OsmCollectionEntity crag = addCollection(2, "relation", site("crag"),
				members("node", 11));
		crag.osmNodes = Collections.singletonList(11L);

		GeoNode pin = sportOnly().pin(crag, new MapCoordinate(45, 24));

		assertEquals("0", pin.getKey(ClimbingTags.KEY_ROUTES));
		assertTrue(pin.routeCountFiltered);
	}

	@Test
	public void filteredPinWithoutMappedRoutesShowsTheCragsOwnCountUnfiltered()
			throws JSONException {
		OsmCollectionEntity tagged = addCollection(2, "relation",
				site("crag").put(ClimbingTags.KEY_ROUTES, "12"), new JSONArray());

		ClimbingRouteCounter.RouteSummary summary = sportOnly().summarize(tagged);
		assertFalse(summary.isFiltered());
		GeoNode pin = sportOnly().pin(tagged, new MapCoordinate(45, 24));
		assertEquals("12", pin.getKey(ClimbingTags.KEY_ROUTES));
		assertFalse(pin.routeCountFiltered);
	}

	@Test
	public void cragPinShowsItsOwnStylesMergedWithThoseOfAllItsRoutes() throws JSONException {
		addNode(10, route("climbing:toprope", "yes"));
		addNode(11, route("climbing:trad", "yes", "climbing:sport", "no"));
		addNode(12, route());
		OsmCollectionEntity crag = addCollection(2, "relation",
				site("crag").put("climbing:boulder", "yes"),
				members("node", 10, "node", 11, "node", 12));
		crag.osmNodes = Arrays.asList(10L, 11L, 12L);

		GeoNode pin = counter.pin(crag, new MapCoordinate(45, 24));

		List<GeoNode.ClimbingStyle> merged = Arrays.asList(GeoNode.ClimbingStyle.trad,
				GeoNode.ClimbingStyle.toprope, GeoNode.ClimbingStyle.boulder);
		assertEquals(merged, pin.getPinStyles());
		assertEquals(merged, DataManager.toDisplayableNode(crag, counter).getGeoNode()
				.getPinStyles());
		// Its own tags stay as they are, for its details and the display filters.
		assertEquals(Collections.singletonList(GeoNode.ClimbingStyle.boulder),
				pin.getClimbingStyles());
	}

	@Test
	public void filteredCragPinShowsOnlyTheStylesOfTheMatchingRoutes() throws JSONException {
		addNode(10, route("climbing:sport", "yes"));
		addNode(11, route("climbing:trad", "yes"));
		addNode(12, route("climbing:sport", "yes", "climbing:toprope", "yes"));
		OsmCollectionEntity crag = addCollection(2, "relation",
				site("crag").put("climbing:boulder", "yes"),
				members("node", 10, "node", 11, "node", 12));
		crag.osmNodes = Arrays.asList(10L, 11L, 12L);

		GeoNode pin = sportOnly().pin(crag, new MapCoordinate(45, 24));

		// Neither the trad route nor the crag's own boulder tag: the pin counts only the others.
		List<GeoNode.ClimbingStyle> matching = Arrays.asList(GeoNode.ClimbingStyle.sport,
				GeoNode.ClimbingStyle.toprope);
		assertEquals(matching, pin.getPinStyles());
		assertEquals(matching, DataManager.toDisplayableNode(crag, sportOnly()).getGeoNode()
				.getPinStyles());
	}

	@Test
	public void filteredCragPinOfNoMatchingRouteKeepsAllItsStyles() throws JSONException {
		addNode(10, route("climbing:toprope", "yes"));
		addNode(11, route("climbing:trad", "yes"));
		OsmCollectionEntity crag = addCollection(2, "relation",
				site("crag").put("climbing:boulder", "yes"), members("node", 10, "node", 11));
		crag.osmNodes = Arrays.asList(10L, 11L);

		// Left out by the filter, as a route pin it leaves out, which keeps its own block.
		GeoNode pin = sportOnly().pin(crag, new MapCoordinate(45, 24));

		assertEquals("0", pin.getKey(ClimbingTags.KEY_ROUTES));
		assertEquals(Arrays.asList(GeoNode.ClimbingStyle.trad, GeoNode.ClimbingStyle.toprope,
				GeoNode.ClimbingStyle.boulder), pin.getPinStyles());
	}

	@Test
	public void filteredCragPinOfMatchingUnstyledRoutesShowsTheUnknownStyle()
			throws JSONException {
		addNode(10, route());
		addNode(11, route("climbing:trad", "yes"));
		OsmCollectionEntity crag = addCollection(2, "relation",
				site("crag").put("climbing:boulder", "yes"), members("node", 10, "node", 11));
		crag.osmNodes = Arrays.asList(10L, 11L);

		GeoNode pin = filteredBy(route -> route.getClimbingStyles().isEmpty())
				.pin(crag, new MapCoordinate(45, 24));

		assertEquals("1", pin.getKey(ClimbingTags.KEY_ROUTES));
		assertTrue(pin.getPinStyles().isEmpty());
	}

	@Test
	public void cragPinShowsTheGradesOfItsRoutesEachCountedOnce() throws JSONException {
		String easy = GradeSystem.uiaa.getGrade(5);
		String hard = GradeSystem.uiaa.getGrade(20);
		int easyIndex = GradeSystem.uiaa.indexOf(easy);
		int hardIndex = GradeSystem.uiaa.indexOf(hard);
		// Two styles, one route.
		addNode(10, route("climbing:sport", "yes", "climbing:trad", "yes",
				"climbing:grade:uiaa", hard));
		addNode(11, route("climbing:grade:uiaa", hard));
		addNode(12, route("climbing:sport", "yes", "climbing:grade:uiaa", easy));
		// No grade, no spoke.
		addNode(13, route("climbing:sport", "yes"));
		OsmCollectionEntity crag = addCollection(2, "relation", site("crag"),
				members("node", 10, "node", 11, "node", 12, "node", 13));
		crag.osmNodes = Arrays.asList(10L, 11L, 12L, 13L);

		GeoNode pin = counter.pin(crag, new MapCoordinate(45, 24));

		assertEquals(Arrays.asList(easyIndex, hardIndex),
				new ArrayList<>(pin.getPinGrades().keySet()));
		assertEquals(Integer.valueOf(1), pin.getPinGrades().get(easyIndex));
		assertEquals(Integer.valueOf(2), pin.getPinGrades().get(hardIndex));
		assertEquals(pin.getPinGrades(), DataManager.toDisplayableNode(crag, counter)
				.getGeoNode().getPinGrades());
		// A pin of no counted route has none.
		assertTrue(DataManager.toDisplayableNode(crag).getGeoNode().getPinGrades().isEmpty());
	}

	@Test
	public void filteredCragPinShowsOnlyTheGradesOfTheMatchingRoutes() throws JSONException {
		String easy = GradeSystem.uiaa.getGrade(5);
		String hard = GradeSystem.uiaa.getGrade(20);
		int easyIndex = GradeSystem.uiaa.indexOf(easy);
		addNode(10, route("climbing:sport", "yes", "climbing:grade:uiaa", easy));
		addNode(11, route("climbing:trad", "yes", "climbing:grade:uiaa", hard));
		addNode(12, route("climbing:trad", "yes", "climbing:grade:uiaa", easy));
		OsmCollectionEntity crag = addCollection(2, "relation", site("crag"),
				members("node", 10, "node", 11, "node", 12));
		crag.osmNodes = Arrays.asList(10L, 11L, 12L);

		GeoNode pin = sportOnly().pin(crag, new MapCoordinate(45, 24));

		// Neither trad route: the pin counts only the sport one.
		assertEquals(Collections.singletonMap(easyIndex, 1), pin.getPinGrades());
		assertEquals(pin.getPinGrades(), DataManager.toDisplayableNode(crag, sportOnly())
				.getGeoNode().getPinGrades());
	}

	@Test
	public void filteredCragPinOfNoMatchingRouteKeepsAllItsGrades() throws JSONException {
		String grade = GradeSystem.uiaa.getGrade(20);
		addNode(10, route("climbing:trad", "yes", "climbing:grade:uiaa", grade));
		OsmCollectionEntity crag = addCollection(2, "relation", site("crag"),
				members("node", 10));
		crag.osmNodes = Collections.singletonList(10L);

		// Left out by the filter, it keeps its look, as it keeps its styles.
		GeoNode pin = sportOnly().pin(crag, new MapCoordinate(45, 24));

		assertEquals("0", pin.getKey(ClimbingTags.KEY_ROUTES));
		assertEquals(Collections.singletonMap(GradeSystem.uiaa.indexOf(grade), 1),
				pin.getPinGrades());
	}

	@Test
	public void cragPinHasNoGradeHaloWhenTheSettingsTurnItOff() throws JSONException {
		addNode(10, route("climbing:sport", "yes"));
		OsmCollectionEntity crag = addCollection(2, "relation", site("crag"),
				members("node", 10));
		crag.osmNodes = Collections.singletonList(10L);
		ClimbingRouteCounter noHalo = counter(null, false);

		GeoNode pin = noHalo.pin(crag, new MapCoordinate(45, 24));

		assertFalse(pin.hasGradeHalo());
		assertTrue(pin.getPinGrades().isEmpty());
		assertFalse(DataManager.toDisplayableNode(crag, noHalo).getGeoNode().hasGradeHalo());
		// The rest of the pin is as with it.
		assertEquals("1", pin.getKey(ClimbingTags.KEY_ROUTES));
		assertEquals(Collections.singletonList(GeoNode.ClimbingStyle.sport), pin.getPinStyles());
		// With it, even a crag of no graded route has the halo, empty.
		GeoNode withHalo = counter.pin(crag, new MapCoordinate(45, 24));
		assertTrue(withHalo.hasGradeHalo());
		assertTrue(withHalo.getPinGrades().isEmpty());
		assertTrue(DataManager.toDisplayableNode(crag, counter).getGeoNode().hasGradeHalo());
		// A pin made without counting its routes has none.
		assertFalse(DataManager.toDisplayableNode(crag).getGeoNode().hasGradeHalo());
		// Drawn anew when the setting changes.
		assertFalse(ClimbingRouteCounter.pinGradesKey(pin.pinGrades)
				.equals(ClimbingRouteCounter.pinGradesKey(withHalo.pinGrades)));
	}

	@Test
	public void pinGradesKeyTellsTheGradesAndTheirCountsApart() {
		SortedMap<Integer, Integer> grades = new TreeMap<>();
		assertEquals("", ClimbingRouteCounter.pinGradesKey(grades));
		grades.put(3, 12);
		grades.put(31, 2);
		String key = ClimbingRouteCounter.pinGradesKey(grades);
		grades.put(3, 1);
		grades.put(312, 2);
		grades.remove(31);
		assertFalse(key.equals(ClimbingRouteCounter.pinGradesKey(grades)));
	}

	@Test
	public void cragPinOfNoStyledRouteShowsItsOwnStylesOnly() throws JSONException {
		addNode(12, route());
		OsmCollectionEntity unstyled = addCollection(2, "relation", site("crag"),
				members("node", 12));
		unstyled.osmNodes = Collections.singletonList(12L);
		OsmCollectionEntity tagged = addCollection(3, "relation",
				site("crag").put("climbing:sport", "12"), new JSONArray());

		assertTrue(counter.pin(unstyled, new MapCoordinate(45, 24)).getPinStyles().isEmpty());
		assertEquals(Collections.singletonList(GeoNode.ClimbingStyle.sport),
				counter.pin(tagged, new MapCoordinate(45, 24)).getPinStyles());
	}

	@Test
	public void filteredCountTakesARouteRelationAndARouteWayWithItsEndsOnce()
			throws JSONException {
		OsmCollectionEntity crag = cragWithAMultiPitch();
		addNode(50, route("name", "Corner"));
		addNode(51, routeTop("name", "Corner"));
		addCollection(60, "way", route("climbing:sport", "yes", "name", "Corner")
				.put("climbing", "route"), new JSONArray()).osmNodes = Arrays.asList(50L, 51L);
		crag.jsonNodeInfo.getJSONArray("members").put(new JSONObject()
				.put("type", "way").put("ref", 60));
		List<Long> cragNodes = new ArrayList<>(crag.osmNodes);
		cragNodes.addAll(Arrays.asList(50L, 51L));
		crag.osmNodes = cragNodes;

		ClimbingRouteCounter.RouteSummary summary = sportOnly().summarize(crag);

		assertEquals(4, summary.getRouteCount());
		assertEquals(4, summary.getMatchingRouteCount());
	}

	@Test
	public void matchingCountsPerStyleAndGradeCoverOnlyTheMatchingRoutes() throws JSONException {
		String hard = GradeSystem.uiaa.getGrade(20);
		String easy = GradeSystem.uiaa.getGrade(10);
		int hardIndex = GradeSystem.uiaa.indexOf(hard);
		int easyIndex = GradeSystem.uiaa.indexOf(easy);
		addNode(10, route("climbing:sport", "yes", "climbing:grade:uiaa", hard, "name", "Alpha"));
		addNode(11, route("climbing:sport", "yes", "climbing:grade:uiaa", hard, "name", "Beta"));
		addNode(12, route("climbing:trad", "yes", "climbing:grade:uiaa", easy, "name", "Gamma"));
		addNode(13, route("climbing:grade:uiaa", easy, "name", "Ant"));
		addNode(14, route("climbing:grade:uiaa", hard, "name", "Delta"));
		OsmCollectionEntity crag = addCollection(2, "relation", site("crag"), new JSONArray());
		crag.osmNodes = Arrays.asList(10L, 11L, 12L, 13L, 14L);

		ClimbingRouteCounter.RouteSummary summary =
				filteredBy(route -> route.getName().startsWith("A")).summarize(crag);

		assertTrue(summary.isFiltered());
		assertEquals(2, summary.getMatchingRouteCount());
		// The counts still cover all the routes.
		assertEquals(Integer.valueOf(2), summary.getStyleCounts().get(GeoNode.ClimbingStyle.sport));
		assertEquals(Integer.valueOf(2),
				summary.getGradeCounts(GeoNode.ClimbingStyle.sport).get(hardIndex));
		assertEquals(2, summary.getUnstyledRouteCount());
		// The matching ones apart.
		assertEquals(1, summary.getMatchingStyleCount(GeoNode.ClimbingStyle.sport));
		assertEquals(0, summary.getMatchingStyleCount(GeoNode.ClimbingStyle.trad));
		assertEquals(0, summary.getMatchingStyleCount(GeoNode.ClimbingStyle.boulder));
		assertEquals(Collections.singletonMap(hardIndex, 1),
				new HashMap<>(summary.getMatchingGradeCounts(GeoNode.ClimbingStyle.sport)));
		assertTrue(summary.getMatchingGradeCounts(GeoNode.ClimbingStyle.trad).isEmpty());
		assertEquals(Collections.singletonMap(easyIndex, 1),
				new HashMap<>(summary.getMatchingUnstyledGradeCounts()));
		assertEquals(1, summary.getMatchingUnstyledRouteCount());
	}

	@Test
	public void unfilteredMatchingCountsAreTheCounts() throws JSONException {
		String grade = GradeSystem.uiaa.getGrade(20);
		addNode(10, route("climbing:sport", "yes", "climbing:grade:uiaa", grade));
		addNode(11, route("climbing:grade:uiaa", grade));
		OsmCollectionEntity crag = addCollection(2, "relation", site("crag"), new JSONArray());
		crag.osmNodes = Arrays.asList(10L, 11L);

		ClimbingRouteCounter.RouteSummary summary = counter.summarize(crag);

		assertFalse(summary.isFiltered());
		assertEquals(1, summary.getMatchingStyleCount(GeoNode.ClimbingStyle.sport));
		assertEquals(summary.getGradeCounts(GeoNode.ClimbingStyle.sport),
				summary.getMatchingGradeCounts(GeoNode.ClimbingStyle.sport));
		assertEquals(summary.getUnstyledGradeCounts(), summary.getMatchingUnstyledGradeCounts());
		assertEquals(1, summary.getMatchingUnstyledRouteCount());
	}

	@Test
	public void filteredOutPinsAreThoseOfNoMatchingRouteOrNotMatchingThemselves()
			throws JSONException {
		OsmNode sport = addNode(10, route("climbing:sport", "yes"));
		OsmNode trad = addNode(11, route("climbing:trad", "yes"));
		OsmNode sportCragNode = addNode(12, group("crag").put("climbing:sport", "yes"));
		OsmNode cragNode = addNode(13, group("crag"));
		OsmCollectionEntity tradCrag = addCollection(2, "relation", site("crag"),
				members("node", 11));
		tradCrag.osmNodes = Collections.singletonList(11L);
		OsmCollectionEntity mixedCrag = addCollection(3, "relation", site("crag"),
				members("node", 10, "node", 11));
		mixedCrag.osmNodes = Arrays.asList(10L, 11L);
		ClimbingRouteCounter sportOnly = sportOnly();
		MapCoordinate location = new MapCoordinate(45, 24);

		// A crag of no matching route, by the count on its pin, as the map's
		// GeometrySpec.isFilteredOut.
		assertTrue(sportOnly.isFilteredOut(sportOnly.pin(tradCrag, location)));
		assertFalse(sportOnly.isFilteredOut(sportOnly.pin(mixedCrag, location)));
		// A route by its own tags, as the map's pins.
		assertTrue(sportOnly.isFilteredOut(new GeoNode(trad.jsonNodeInfo)));
		assertFalse(sportOnly.isFilteredOut(new GeoNode(sport.jsonNodeInfo)));
		// The top of a route mapped as a way, by the route.
		RouteWay.Top top = new RouteWay.Top(new JSONObject(sport.jsonNodeInfo.toString()),
				new GeoNode(trad.jsonNodeInfo));
		assertTrue(sportOnly.isFilteredOut(top));
		// The top of several routes, as long as one of them matches.
		assertFalse(sportOnly.isFilteredOut(top.with(new RouteWay.Top(
				new JSONObject(sport.jsonNodeInfo.toString()),
				new GeoNode(sport.jsonNodeInfo)))));
		// Anything else holding no route, as the map's pins.
		assertFalse(sportOnly.isFilteredOut(new GeoNode(sportCragNode.jsonNodeInfo)));
		assertTrue(sportOnly.isFilteredOut(new GeoNode(cragNode.jsonNodeInfo)));
		// Nothing while no filter is on.
		assertFalse(counter.isFilteredOut(counter.pin(tradCrag, location)));
		assertFalse(counter.isFilteredOut(new GeoNode(cragNode.jsonNodeInfo)));
		assertFalse(ClimbingRouteCounter.isFilteredOut(sportOnly.pin(tradCrag, location), null));
	}

	@Test
	public void unfilteredCountCountsAllRoutesUnmarked() throws JSONException {
		addNode(10, route());
		OsmCollectionEntity crag = addCollection(2, "relation", site("crag"),
				members("node", 10));
		crag.osmNodes = Collections.singletonList(10L);

		ClimbingRouteCounter.RouteSummary summary = counter.summarize(crag);
		assertFalse(summary.isFiltered());
		assertEquals(1, summary.getMatchingRouteCount());
		assertFalse(counter.pin(crag, new MapCoordinate(45, 24)).routeCountFiltered);
	}

	@Test
	public void numbersARouteWayAtABareBottom() throws JSONException {
		// As the OSM wiki maps it: a bare route_bottom, the details on the way, whose pin is the
		// start of the route, see RouteWay.Start.
		addNode(10, route());
		addNode(11, new JSONObject().put("tourism", "viewpoint"));
		addCollection(20, "way", route("name", "Via dello Spigolo").put("climbing", "route"),
				new JSONArray()).osmNodes = Arrays.asList(10L, 11L);
		// Drawn from the top, with its details on a bottom of its own.
		addNode(12, routeTop());
		addNode(13, route("name", "Dharma"));
		addCollection(21, "way", route().put("climbing", "route"),
				new JSONArray()).osmNodes = Arrays.asList(12L, 13L);
		addNode(14, route("name", "Apoplexie"));
		// Another route from the same bare bottom, whose pin stands next to that of the first.
		addNode(15, new JSONObject());
		addCollection(22, "way", route("name", "Variante").put("climbing", "route"),
				new JSONArray()).osmNodes = Arrays.asList(10L, 15L);
		OsmCollectionEntity crag = addCollection(2, "relation", site("crag"),
				members("way", 20, "way", 21, "node", 14, "way", 22));

		// Each by its way, as they share the node.
		RouteNumbers numbers = counter.numberRoutes(crag);
		assertEquals(Collections.singletonMap(14L, 3), numbers.nodes());
		Map<Long, Integer> expected = new HashMap<>();
		expected.put(20L, 1);
		expected.put(22L, 4);
		assertEquals(expected, numbers.ways());
		assertEquals(1, numbers.of(new GeoNode(new JSONObject().put("type", "way")
				.put("id", 20L))));
		assertEquals(4, numbers.of(new GeoNode(new JSONObject().put("type", "way")
				.put("id", 22L))));
		assertEquals(3, numbers.of(new GeoNode(new JSONObject().put("id", 14L))));
		// The bare node has none of its own, and a relation of the same ID is no route.
		assertEquals(0, numbers.of(new GeoNode(new JSONObject().put("type", "node")
				.put("id", 10L))));
		assertEquals(0, numbers.of(new GeoNode(new JSONObject().put("type", "relation")
				.put("id", 14L))));
		assertEquals(0, RouteNumbers.NONE.of(new GeoNode(new JSONObject().put("type", "way")
				.put("id", 20L))));
	}

	@Test
	public void numbersARouteRelationAtItsStart() throws JSONException {
		OsmCollectionEntity crag = cragWithAMultiPitch();

		Map<Long, Integer> expected = new HashMap<>();
		expected.put(40L, 1);
		expected.put(10L, 2);
		expected.put(41L, 3);
		assertEquals(expected, counter.numberRoutes(crag).nodes());
	}

	/**
	 * A crag of a route, a multi-pitch route relation of two pitch ways from its route_bottom (10)
	 * to its route_top (12), and another route.
	 */
	private OsmCollectionEntity cragWithAMultiPitch() throws JSONException {
		addNode(40, route("climbing:sport", "yes", "name", "Apoplexie"));
		addNode(41, route("climbing:sport", "yes", "name", "Dharma"));
		addNode(10, route());
		addNode(11, new JSONObject().put("climbing:bolt", "anchor"));
		addNode(12, new JSONObject().put("climbing", "route_top").put("natural", "tree"));
		addCollection(20, "way", route("climbing:sport", "yes").put("climbing", "route"),
				new JSONArray()).osmNodes = Arrays.asList(10L, 11L);
		addCollection(21, "way", route("climbing:sport", "yes").put("climbing", "route"),
				new JSONArray()).osmNodes = Arrays.asList(11L, 12L);
		addCollection(30, "relation", route("climbing:sport", "yes", "name", "Long Route",
						"type", "route", "route", "climbing").put("climbing", "route"),
				members("way", 20, "way", 21)).osmNodes = Arrays.asList(10L, 11L, 11L, 12L);
		OsmCollectionEntity crag = addCollection(2, "relation", site("crag"),
				members("node", 40, "relation", 30, "node", 41));
		crag.osmNodes = Arrays.asList(40L, 10L, 11L, 11L, 12L, 41L);
		return crag;
	}

	/** A counter of the same data that counts apart the sport routes, as a style filter would. */
	private ClimbingRouteCounter sportOnly() {
		return filteredBy(route -> route.getClimbingStyles().contains(GeoNode.ClimbingStyle.sport));
	}

	/** A counter of the same data that counts apart the routes matching the filter. */
	private ClimbingRouteCounter filteredBy(Predicate<GeoNode> routeFilter) {
		return counter(routeFilter, true);
	}

	/**
	 * @param gradeHalo whether the user's settings show the grade halo of the pins
	 */
	private ClimbingRouteCounter counter(Predicate<GeoNode> routeFilter, boolean gradeHalo) {
		return new ClimbingRouteCounter(new ClimbingRouteCounter.EntitySource() {
			@Override
			public Map<Long, OsmNode> loadNodes(List<Long> ids) {
				return select(nodes, ids);
			}

			@Override
			public Map<String, OsmCollectionEntity> loadCollections(List<Long> ids) {
				return selectCollections(ids);
			}
		}, routeFilter, gradeHalo);
	}

	private Map<String, OsmCollectionEntity> selectCollections(List<Long> ids) {
		Map<String, OsmCollectionEntity> result = new HashMap<>();
		for (OsmCollectionEntity collection : collections.values()) {
			if (ids.contains(collection.osmID)) {
				result.put(DataManager.collectionKey(collection.osmType, collection.osmID),
						collection);
			}
		}
		return result;
	}

	private OsmNode addNode(long id, JSONObject tags) throws JSONException {
		OsmNode node = new OsmNode(new JSONObject()
				.put("type", "node").put("id", id).put("lat", 45.0).put("lon", 24.0)
				.put("tags", tags));
		nodes.put(id, node);
		return node;
	}

	private OsmCollectionEntity addCollection(long id, String type, JSONObject tags,
	                                          JSONArray members) throws JSONException {
		JSONObject json = new JSONObject().put("type", type).put("id", id).put("tags", tags);
		if ("relation".equals(type)) {
			json.put("members", members);
		}
		OsmCollectionEntity collection = new OsmCollectionEntity(json);
		collections.put(DataManager.collectionKey(collection.osmType, collection.osmID),
				collection);
		return collection;
	}
}
