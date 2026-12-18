package com.climbtheworld.app.map.widget.climbing;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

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
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * The pin of the routes starting at one node shows one of them, and steps to the others with
 * the arrows beside its head, see RouteStartPicks.
 */
@RunWith(RobolectricTestRunner.class)
public class RouteStartPicksTest {
	private static final Predicate<GeoNode> ALL = route -> true;
	private final Map<Long, OsmNode> nodes = new HashMap<>();
	private final RouteStartPicks picks = new RouteStartPicks();

	private OsmNode node(long id, JSONObject tags) throws JSONException {
		OsmNode node = new OsmNode(new JSONObject().put("type", "node").put("id", id)
				.put("lat", 47.3317 + nodes.size() * 1e-5).put("lon", 9.6107).put("tags", tags));
		nodes.put(id, node);
		return node;
	}

	private RouteWay.Start startOf(long wayId, String name, String grade, OsmNode bottom,
	                               OsmNode top) throws JSONException {
		OsmCollectionEntity way = new OsmCollectionEntity(new JSONObject().put("type", "way")
				.put("id", wayId).put("nodes", new JSONArray().put(bottom.osmID).put(top.osmID))
				.put("tags", new JSONObject().put("climbing", "route").put("sport", "climbing")
						.put("name", name).put("climbing:grade:uiaa", grade)));
		return RouteWay.fromWay(way, nodes).start;
	}

	// Schweizerplatte, as mapped: four routes from one bare route_bottom.
	private RouteWay.Start schweizerplatte() throws JSONException {
		OsmNode bottom = node(13529852632L, new JSONObject().put("climbing", "route_bottom")
				.put("sport", "climbing"));
		OsmNode top = node(13529852629L, new JSONObject());
		OsmNode otherTop = node(13529852630L, new JSONObject());
		return startOf(1474827401L, "Grümpel", "7", bottom, top)
				.with(startOf(1474827402L, "Osterblock", "7", bottom, top))
				.with(startOf(1474827403L, "Grümpel", "6+", bottom, top))
				.with(startOf(1474827404L, "La Traviata", "7+", bottom, otherTop));
	}

	private static String grade(RouteWay.Start start, RouteStartPicks.Shown shown) {
		return start.routes.get(shown.index()).getTags().optString("climbing:grade:uiaa")
				+ " " + start.routes.get(shown.index()).getName();
	}

	@Test
	public void showsTheEasiestFirstInABandOfThemAll() throws JSONException {
		RouteWay.Start start = schweizerplatte();
		RouteStartPicks.Shown shown = picks.shown(start, ALL);
		assertEquals("6+ Grümpel", grade(start, shown));
		assertTrue(shown.hasArrows());
		// All of them in their order, the easiest first, the band turned to the one shown.
		assertEquals(SCHWEIZERPLATTE, band(start, shown));
		assertEquals(0, shown.position());
	}

	private static final List<String> SCHWEIZERPLATTE = Arrays.asList("6+ Grümpel", "7 Grümpel",
			"7 Osterblock", "7+ La Traviata");

	private static List<String> band(RouteWay.Start start, RouteStartPicks.Shown shown) {
		List<String> result = new ArrayList<>();
		for (int index : shown.band()) {
			result.add(grade(start, new RouteStartPicks.Shown(index, Collections.emptyList())));
		}
		return result;
	}

	@Test
	public void stepsRoundAndRound() throws JSONException {
		RouteWay.Start start = schweizerplatte();
		assertFalse("A tap on the pin steps nowhere", picks.step(start, ALL, 0));

		// Left of the first is the last, as a carousel; the band turns to it.
		assertTrue(picks.step(start, ALL, -1));
		RouteStartPicks.Shown last = picks.shown(start, ALL);
		assertEquals("7+ La Traviata", grade(start, last));
		assertTrue(last.hasArrows());
		assertEquals(SCHWEIZERPLATTE, band(start, last));
		assertEquals(3, last.position());

		// Right of the last is the first again.
		assertTrue(picks.step(start, ALL, 1));
		assertEquals("6+ Grümpel", grade(start, picks.shown(start, ALL)));
		assertTrue(picks.step(start, ALL, 1));
		assertTrue(picks.step(start, ALL, 1));
		RouteStartPicks.Shown third = picks.shown(start, ALL);
		assertEquals("7 Osterblock", grade(start, third));
		assertEquals(SCHWEIZERPLATTE, band(start, third));
		assertEquals(2, third.position());
		assertTrue(picks.step(start, ALL, -1));
		assertEquals("7 Grümpel", grade(start, picks.shown(start, ALL)));
	}

	@Test
	public void keepsThePickAsTheStartIsLoadedAgain() throws JSONException {
		RouteWay.Start start = schweizerplatte();
		picks.step(start, ALL, 1);
		picks.step(start, ALL, 1);
		nodes.clear();
		// Its routes loaded again, as a new start of the same node.
		assertEquals("7 Osterblock", grade(start, picks.shown(schweizerplatte(), ALL)));
	}

	@Test
	public void stepsOnlyThroughTheRoutesTheFiltersLetThrough() throws JSONException {
		RouteWay.Start start = schweizerplatte();
		Predicate<GeoNode> sevens = route -> route.getTags().optString("climbing:grade:uiaa")
				.equals("7");
		RouteStartPicks.Shown shown = picks.shown(start, sevens);
		assertEquals("7 Grümpel", grade(start, shown));
		assertEquals(Arrays.asList("7 Grümpel", "7 Osterblock"), band(start, shown));
		assertEquals(0, shown.position());
		assertTrue(picks.step(start, sevens, 1));
		shown = picks.shown(start, sevens);
		assertEquals("7 Osterblock", grade(start, shown));
		assertEquals("La Traviata is left out", Arrays.asList("7 Grümpel", "7 Osterblock"),
				band(start, shown));
		assertEquals(1, shown.position());
		assertTrue(picks.step(start, sevens, 1));
		assertEquals("7 Grümpel", grade(start, picks.shown(start, sevens)));
		assertTrue(picks.step(start, sevens, 1));

		// The pick stays once the filter is off, and goes back to the first it lets through
		// while it leaves the pick out, alone, with no arrow.
		assertEquals("7 Osterblock", grade(start, picks.shown(start, ALL)));
		Predicate<GeoNode> traviata = route -> route.getName().equals("La Traviata");
		shown = picks.shown(start, traviata);
		assertEquals("7+ La Traviata", grade(start, shown));
		assertFalse(shown.hasArrows());
		assertFalse(picks.step(start, traviata, 1));
		assertEquals("7 Osterblock", grade(start, picks.shown(start, ALL)));
	}

	@Test
	public void showsThePickWithNoArrowOnceTheFiltersLetNoneThrough() throws JSONException {
		RouteWay.Start start = schweizerplatte();
		picks.step(start, ALL, 1);
		RouteStartPicks.Shown shown = picks.shown(start, route -> false);
		assertEquals("7 Grümpel", grade(start, shown));
		assertFalse(shown.hasArrows());
		assertTrue(shown.band().isEmpty());
		assertFalse(picks.step(start, route -> false, 1));
	}

	@Test
	public void theLinesOfTheOthersFade() throws JSONException {
		RouteWay.Start start = schweizerplatte();
		GeoNode easiest = start.routes.get(0);
		GeoNode traviata = start.routes.get(3);
		assertFalse("The one shown stands out", picks.fades(start, ALL, easiest));
		assertTrue(picks.fades(start, ALL, start.routes.get(1)));
		assertTrue(picks.fades(start, ALL, traviata));
		picks.step(start, ALL, -1);
		assertFalse(picks.fades(start, ALL, traviata));
		assertTrue(picks.fades(start, ALL, easiest));

		// Those the filters leave out are left to them, and with one let through, nothing
		// fades, as its pin has no arrow.
		Predicate<GeoNode> sevens = route -> route.getTags().optString("climbing:grade:uiaa")
				.equals("7");
		assertFalse(picks.fades(start, sevens, traviata));
		assertFalse(picks.fades(start, sevens, easiest));
		assertTrue(picks.fades(start, sevens, start.routes.get(2)));
		Predicate<GeoNode> traviataOnly = route -> route.getName().equals("La Traviata");
		for (GeoNode route : start.routes) {
			assertFalse(picks.fades(start, traviataOnly, route));
		}
		// Nor a route of no start, or of another.
		assertFalse(picks.fades(null, ALL, easiest));
		OsmNode bottom = node(1, new JSONObject().put("climbing", "route_bottom"));
		RouteWay.Start alone = startOf(10, "Alone", "5", bottom, node(2, new JSONObject()));
		assertFalse(picks.fades(alone, ALL, alone.routes.get(0)));
		assertFalse(picks.fades(start, ALL, alone.routes.get(0)));
	}

	@Test
	public void tellsTheListenersOfEachStep() throws JSONException {
		RouteWay.Start start = schweizerplatte();
		int[] told = {0};
		Runnable listener = () -> told[0]++;
		picks.addListener(listener);
		picks.step(start, ALL, 1);
		picks.step(start, ALL, -1);
		picks.step(start, ALL, 0);
		assertEquals("Not when it did not step", 2, told[0]);
		picks.removeListener(listener);
		picks.step(start, ALL, 1);
		assertEquals(2, told[0]);
	}

	@Test
	public void aStartOfOneRouteHasNoArrow() throws JSONException {
		OsmNode bottom = node(1, new JSONObject().put("climbing", "route_bottom"));
		RouteWay.Start start = startOf(10, "Alone", "5", bottom, node(2, new JSONObject()));
		RouteStartPicks.Shown shown = picks.shown(start, ALL);
		assertEquals(0, shown.index());
		assertFalse(shown.hasArrows());
		assertFalse(picks.step(start, ALL, 1));
		assertFalse(picks.step(start, ALL, -1));
	}
}
