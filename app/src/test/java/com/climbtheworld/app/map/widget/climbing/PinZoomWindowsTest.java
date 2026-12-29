package com.climbtheworld.app.map.widget.climbing;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.climbtheworld.app.map.model.MapCoordinate;
import com.climbtheworld.app.map.model.MapZoomLevels;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class PinZoomWindowsTest {
	private static final double LATITUDE = 45;
	private static final double LONGITUDE = 25;
	private static final double METERS_PER_DEGREE = 111195.08;
	private static final double DELTA = 0.001;

	private final List<PinZoomWindows.Site> sites = new ArrayList<>();
	private long nextNode = 1;

	@Test
	public void cragHandsOverWhereItsRoutesStandSideBySide() {
		// 20 m from one to the next: a slim pin apart at zoom 16.
		crag("crag", at(0, 0), 60, routesAlong(0, 0, 20, 4));
		// An area no larger than its crag hands over to it as soon as it may.
		area("area", at(0, 0), 0, "crag");

		PinZoomWindows.Result result = compute();
		PinZoomWindows.Window window = result.window("crag");

		assertEquals(result.window("area").handover, window.start, DELTA);
		assertEquals(16f, window.handover, DELTA);
		assertTrue(window.showsPinAt(15));
		assertTrue(window.showsPinAt(15.9));
		assertFalse(window.showsPinAt(16));
		assertFalse(window.showsPinAt(window.start - 0.1));
		// Centred on, one step short of its routes.
		assertEquals(15.5f, window.lastPinZoom(), DELTA);
		assertTrue(window.showsPinAt(window.lastPinZoom()));
	}

	@Test
	public void theMapCentresOnAPinOfANarrowWindowWhereItStarts() {
		PinZoomWindows.Window window = new PinZoomWindows.Window(15.2f, 15.5f);
		assertEquals(15.2f, window.lastPinZoom(), DELTA);
		assertTrue(window.showsPinAt(window.lastPinZoom()));
	}

	@Test
	public void cragInNoAreaHandsOverAtTheLevelOfTheLoosePins() {
		// However far apart or close its routes: the crags in no area change all together.
		crag("sparse", at(0, 0), 60, routesAlong(0, 0, 20, 4));
		crag("crowded", at(500, 0), 10, routesAlong(500, 0, 2, 6));

		PinZoomWindows.Result result = compute();

		for (String key : Arrays.asList("sparse", "crowded")) {
			// From the area level, as an area in none: the first pin of its place.
			assertEquals(MapZoomLevels.AREA_MIN, result.window(key).start, DELTA);
			assertEquals(MapZoomLevels.POI_AND_ROUTE_MIN, result.window(key).handover, DELTA);
		}
	}

	@Test
	public void cragsOfOneAreaHandOverTogether() {
		// As Palissades de Charlevoix: five crags of a route or two, three walls of many.
		List<String> crags = new ArrayList<>();
		for (int index = 0; index < 5; index++) {
			crag("small" + index, at(index * 300, 0), 0, routesAlong(index * 300, 0, 1, 1));
			crags.add("small" + index);
		}
		crag("arches", at(0, 400), 42, routesAlong(0, 400, 7, 7));
		crag("ecole", at(400, 400), 154, routesAlong(400, 400, 9, 18));
		crag("golem", at(800, 400), 27, routesAlong(800, 400, 3.5, 4));
		crags.addAll(Arrays.asList("arches", "ecole", "golem"));
		area("palissades", at(600, 200), 1200, crags.toArray(new String[0]));

		PinZoomWindows.Result result = compute();

		float areaHandsOver = result.window("palissades").handover;
		// The small ones show their routes as soon as they may: so do all.
		for (String crag : crags) {
			assertEquals(crag, areaHandsOver, result.window(crag).start, DELTA);
			assertEquals(crag, PinZoomWindows.ROUTE_MIN, result.window(crag).handover, DELTA);
		}
	}

	@Test
	public void cragsOfOneAreaShowTheirRoutesOnceTheirPinsStandWellApart() {
		// As Rumney or Grand Morne: walls side by side along a cliff, 35 m from one to the
		// next, their routes 2 m apart, a slim pin apart at 19.5 only.
		List<String> walls = new ArrayList<>();
		for (int index = 0; index < 6; index++) {
			crag("wall" + index, at(index * 35, 0), 30, routesAlong(index * 35, 0, 2, 15));
			walls.add("wall" + index);
		}
		area("cliff", at(90, 0), 210, walls.toArray(new String[0]));

		PinZoomWindows.Result result = compute();

		// 35 m are CRAG_SPACING_DP on the screen at zoom 17.45: a wall or two fill the view.
		for (String wall : walls) {
			assertEquals(wall, 17.5f, result.window(wall).handover, DELTA);
		}
	}

	@Test
	public void cragsFarApartShowTheirRoutesAsSoonAsTheyMay() {
		crag("first", at(0, 0), 60, routesAlong(0, 0, 20, 4));
		crag("second", at(1000, 0), 20, routesAlong(1000, 0, 5, 5));
		crag("third", at(2000, 0), 10, routesAlong(2000, 0, 2, 6));
		area("area", at(1000, 0), 2000, "first", "second", "third");

		PinZoomWindows.Result result = compute();

		// Their pins stand well apart long before the routes may show, whatever their routes
		// would have by themselves: 16, 18 and 19.5. They change all together.
		for (String crag : Arrays.asList("first", "second", "third")) {
			assertEquals(crag, PinZoomWindows.ROUTE_MIN, result.window(crag).handover, DELTA);
		}
	}

	@Test
	public void cragAloneInItsAreaHandsOverWhereItsRoutesStandSideBySide() {
		crag("crag", at(0, 0), 20, routesAlong(0, 0, 5, 5));
		crag("empty", at(500, 0), 20, Collections.emptyList());
		area("area", at(250, 0), 500, "crag", "empty");

		PinZoomWindows.Result result = compute();

		// No other pin to stand apart from: 5 m from a route to the next, a slim pin at 18.
		assertEquals(18f, result.window("crag").handover, DELTA);
	}

	@Test
	public void subAreasAndCragsOfOneAreaChangeEachByThemselves() {
		crag("inner1", at(0, 0), 60, routesAlong(0, 0, 20, 4));
		crag("inner2", at(300, 0), 60, routesAlong(300, 0, 20, 4));
		area("sector", at(150, 0), 300, "inner1", "inner2");
		crag("wall", at(3000, 0), 10, routesAlong(3000, 0, 2, 6));
		crag("slab", at(3200, 0), 60, routesAlong(3200, 0, 20, 4));
		area("top", at(1500, 0), 3200, "sector", "wall", "slab");

		PinZoomWindows.Result result = compute();
		PinZoomWindows.Window sector = result.window("sector");

		// All three show from where the area hands over.
		assertEquals(result.window("top").handover, sector.start, DELTA);
		assertEquals(sector.start, result.window("wall").start, DELTA);
		// The sector is ready to show its crags as soon as it may: that does not bring out the
		// routes of the crags next to it, which change together once their pins stand well
		// apart, 200 m from one to the other: no sooner than the routes may show.
		assertEquals(13f, sector.start, DELTA);
		assertEquals(sector.start + PinZoomWindows.MIN_WINDOW, sector.handover, DELTA);
		assertEquals(PinZoomWindows.ROUTE_MIN, result.window("slab").handover, DELTA);
		assertEquals(PinZoomWindows.ROUTE_MIN, result.window("wall").handover, DELTA);
		assertEquals(sector.handover, result.window("inner1").start, DELTA);
		assertEquals(PinZoomWindows.ROUTE_MIN, result.window("inner1").handover, DELTA);
	}

	@Test
	public void longCliffOfCloseCragsHandsOverOnceItFillsTheScreen() {
		// As Geyikbayırı: crags 56 m from one to the next along 4.5 km. Their pins only stand
		// apart at zoom 16, where the area is ten screens long, its pin in the middle of it.
		List<String> crags = new ArrayList<>();
		for (int index = 0; index < 80; index++) {
			crag("crag" + index, at(index * 56, 0), 30, routesAlong(index * 56, 0, 3, 10));
			crags.add("crag" + index);
		}
		area("cliff", at(2240, 0), 4480, crags.toArray(new String[0]));

		PinZoomWindows.Result result = compute();

		// 4.5 km are as long as the screen is wide at zoom 12.5.
		assertEquals(12.5f, result.window("cliff").handover, DELTA);
		assertEquals(12.5f, result.window("crag0").start, DELTA);
	}

	@Test
	public void wideCragHandsOverOnceItFillsTheScreen() {
		// 40 routes 4 m apart along 160 m: by their spacing alone, at 18.5.
		crag("crag", at(80, 0), 160, routesAlong(0, 0, 4, 40));
		area("area", at(80, 0), 0, "crag");

		assertEquals(17f, compute().window("crag").handover, DELTA);
	}

	@Test
	public void crowdedCragHandsOverLater() {
		crag("crag", at(0, 0), 10, routesAlong(0, 0, 2, 6));
		area("area", at(0, 0), 0, "crag");

		assertEquals(19.5f, compute().window("crag").handover, DELTA);
	}

	@Test
	public void routesShowNoLaterThanTheCap() {
		crag("crag", at(0, 0), 3, routesAlong(0, 0, 0.6, 6));
		area("area", at(0, 0), 0, "crag");

		assertEquals(PinZoomWindows.ROUTE_MAX, compute().window("crag").handover, DELTA);
	}

	@Test
	public void clumpOfRoutesDecidesNotTheFewApart() {
		// Six within 35 m, two far off: most pins would overlap until the six stand apart.
		List<MapCoordinate> starts = routesAlong(0, 0, 7, 6);
		starts.add(at(60, 0));
		starts.add(at(80, 0));
		crag("crag", at(40, 0), 80, starts);
		area("area", at(40, 0), 0, "crag");

		assertEquals(17.5f, compute().window("crag").handover, DELTA);
	}

	@Test
	public void cragOfOneRouteHandsOverAsSoonAsItMay() {
		crag("crag", at(0, 0), 0, routesAlong(0, 0, 1, 1));
		area("area", at(0, 0), 0, "crag");

		PinZoomWindows.Window window = compute().window("crag");

		assertEquals(PinZoomWindows.ROUTE_MIN, window.handover, DELTA);
	}

	@Test
	public void cragWithoutRouteKeepsItsPinUntilTheLoosePinsShow() {
		crag("crag", at(0, 0), 50, Collections.emptyList());
		area("area", at(0, 0), 500);

		PinZoomWindows.Result result = compute();

		assertEquals(MapZoomLevels.POI_AND_ROUTE_MIN, result.window("crag").handover, DELTA);
		assertEquals(MapZoomLevels.AREA_MIN, result.window("area").start, DELTA);
		assertEquals(MapZoomLevels.POI_AND_ROUTE_MIN, result.window("area").handover, DELTA);
	}

	@Test
	public void nestedAreasEachGetZoomsOfTheirOwn() {
		crag("b1", at(-1620, 200), 180, routesAlong(-1620, 200, 20, 6));
		crag("b2", at(-900, 500), 60, routesAlong(-900, 500, 16, 4));
		crag("b3", at(-1100, -100), 40, routesAlong(-1100, -100, 15, 3));
		crag("c1", at(1400, -300), 50, routesAlong(1400, -300, 10, 5));
		crag("c2", at(1700, -700), 50, routesAlong(1700, -700, 10, 5));
		area("B", at(-1200, 250), 1100, "b1", "b2", "b3");
		area("C", at(1550, -500), 700, "c1", "c2");
		area("A", at(100, 0), 4800, "B", "C");

		PinZoomWindows.Result result = compute();
		PinZoomWindows.Window a = result.window("A");
		PinZoomWindows.Window b = result.window("B");
		PinZoomWindows.Window c = result.window("C");
		PinZoomWindows.Window b1 = result.window("b1");

		assertEquals(MapZoomLevels.AREA_MIN, a.start, DELTA);
		// B and C are 2.8 km apart: a round pin apart at zoom 10.
		assertEquals(10f, a.handover, DELTA);
		assertEquals(a.handover, b.start, DELTA);
		assertEquals(a.handover, c.start, DELTA);
		// The crags of B are about 600 m from one to the next, those of C 500 m: by itself B
		// would hand over at 12, C at 12.5. Members of A both, they do together.
		assertEquals(12f, b.handover, DELTA);
		assertEquals(b.handover, c.handover, DELTA);
		assertEquals(b.handover, b1.start, DELTA);
		assertEquals(c.handover, result.window("c1").start, DELTA);
		// The crags of B, about 600 m from one to the next, hand over together too, their
		// pins well apart long before the routes may show.
		assertEquals(PinZoomWindows.ROUTE_MIN, b1.handover, DELTA);
		assertEquals(b1.handover, result.window("b2").handover, DELTA);
		assertEquals(b1.handover, result.window("b3").handover, DELTA);
		// Never a pin along with those of what it holds.
		for (double zoom = 7; zoom < 20; zoom += 0.25) {
			assertFalse(a.showsPinAt(zoom) && b.showsPinAt(zoom));
			assertFalse(b.showsPinAt(zoom) && b1.showsPinAt(zoom));
		}
	}

	@Test
	public void areaOfFarApartPartsStillKeepsOneLevel() {
		crag("west", at(-200000, 0), 50, routesAlong(-200000, 0, 20, 3));
		crag("east", at(200000, 0), 50, routesAlong(200000, 0, 20, 3));
		area("area", at(0, 0), 400000, "west", "east");

		PinZoomWindows.Window window = compute().window("area");

		assertEquals(MapZoomLevels.AREA_MIN, window.start, DELTA);
		assertEquals(MapZoomLevels.AREA_MIN + PinZoomWindows.MIN_WINDOW, window.handover, DELTA);
	}

	@Test
	public void areaOfOneCragHandsOverBySize() {
		crag("crag", at(0, 0), 400, routesAlong(0, 0, 20, 20));
		area("area", at(0, 0), 400, "crag");
		area("tiny", at(5000, 0), 0, "lone");
		crag("lone", at(5000, 0), 0, routesAlong(5000, 0, 1, 1));

		PinZoomWindows.Result result = compute();

		// 400 m are two round pins long at zoom 14.
		assertEquals(14f, result.window("area").handover, DELTA);
		assertEquals(14f, result.window("crag").start, DELTA);
		assertEquals(MapZoomLevels.AREA_MIN + PinZoomWindows.MIN_WINDOW,
				result.window("tiny").handover, DELTA);
	}

	@Test
	public void cragInSeveralAreasWaitsForTheLast() {
		crag("shared", at(0, 0), 60, routesAlong(0, 0, 20, 4));
		crag("near", at(300, 0), 60, routesAlong(300, 0, 20, 4));
		crag("far", at(5000, 0), 60, routesAlong(5000, 0, 20, 4));
		area("tight", at(150, 0), 300, "shared", "near");
		area("wide", at(2500, 0), 5000, "shared", "far");

		PinZoomWindows.Result result = compute();

		assertTrue(result.window("tight").handover > result.window("wide").handover);
		assertEquals(result.window("tight").handover, result.window("shared").start, DELTA);
		assertEquals(result.window("wide").handover, result.window("far").start, DELTA);
	}

	@Test
	public void routesOfACragInAnAreaShowNoSoonerThanTheFloor() {
		// Les Grandes Dalles: two long routes starting 55 m apart, in a wide area.
		crag("dalles", at(0, 0), 55, routesAlong(0, 0, 55, 2));
		crag("other", at(3000, 0), 60, routesAlong(3000, 0, 20, 4));
		area("palissades", at(1500, 0), 3000, "dalles", "other");

		PinZoomWindows.Result result = compute();

		assertTrue(result.window("dalles").start < PinZoomWindows.ROUTE_MIN - 1);
		assertEquals(PinZoomWindows.ROUTE_MIN, result.window("dalles").handover, DELTA);
	}

	@Test
	public void boulderOfFacesShowsItsProblemsLate() {
		// Le bloc de l'Île Sainte-Hélène: one boulder whose faces are crags of a few problems
		// each, 10 m from one face to the next.
		List<String> faces = new ArrayList<>();
		for (int face = 0; face < 6; face++) {
			double angle = face * Math.PI / 3;
			double x = 10 * Math.cos(angle);
			double y = 10 * Math.sin(angle);
			crag("face" + face, at(x, y), 6, routesAlong(x, y, 1.5, 2 + face));
			faces.add("face" + face);
		}
		area("bloc", at(0, 0), 20, faces.toArray(new String[0]));

		PinZoomWindows.Result result = compute();

		assertEquals(18f, result.window("bloc").handover, DELTA);
		assertEquals(18f, result.window("face0").start, DELTA);
		// Faces 10 m apart: their pins stand well apart at zoom 19.26.
		assertEquals(19.5f, result.window("face0").handover, DELTA);
	}

	@Test
	public void deepNestKeepsALevelForEachUnderTheCap() {
		// Everything on one spot: each level would hand over as late as it may.
		crag("crag", at(0, 0), 1, routesAlong(0, 0, 0.1, 5));
		crag("twin", at(0.2, 0), 1, routesAlong(0.2, 0, 0.1, 5));
		area("inner", at(0, 0), 1, "crag", "twin");
		area("innerTwin", at(0.3, 0), 1);
		area("outer", at(0, 0), 1, "inner", "innerTwin");

		PinZoomWindows.Result result = compute();

		assertEquals(PinZoomWindows.ROUTE_MAX - 2, result.window("outer").handover, DELTA);
		assertEquals(PinZoomWindows.ROUTE_MAX - 1, result.window("inner").handover, DELTA);
		assertEquals(PinZoomWindows.ROUTE_MAX, result.window("crag").handover, DELTA);
	}

	@Test
	public void areaWithCragsAndLooseRoutesDoesNotWaitForTheRouteFloor() {
		crag("west", at(-1500, 0), 60, routesAlong(-1500, 0, 20, 4));
		crag("east", at(1500, 0), 60, routesAlong(1500, 0, 20, 4));
		List<MapCoordinate> loose = Collections.singletonList(at(0, 1500));
		long looseNode = nextNode;
		site("area", true, at(0, 0), 3000, Arrays.asList("west", "east"), loose);

		PinZoomWindows.Result result = compute();

		assertTrue(result.window("area").handover < PinZoomWindows.ROUTE_MIN);
		assertEquals(PinZoomWindows.ROUTE_MIN, result.nodeZoom(looseNode), DELTA);
	}

	@Test
	public void nodeShowsWhereItsCragHandsOver() {
		long first = nextNode;
		crag("crag", at(0, 0), 60, routesAlong(0, 0, 20, 4));
		area("area", at(500, 0), 1000, "crag", "other");
		crag("other", at(1000, 0), 60, routesAlong(1000, 0, 20, 4));

		PinZoomWindows.Result result = compute();

		assertEquals(result.window("crag").handover, result.nodeZoom(first), DELTA);
		assertEquals(MapZoomLevels.POI_AND_ROUTE_MIN, result.nodeZoom(987654321L), DELTA);
		assertTrue(result.nodeZoomLevels().contains(result.window("crag").handover));
	}

	@Test
	public void nodeInSeveralCragsWaitsForTheLast() {
		List<MapCoordinate> sparse = routesAlong(0, 0, 20, 4);
		List<MapCoordinate> crowded = routesAlong(0, 0, 2, 6);
		sites.add(new PinZoomWindows.Site("sparse", false, at(0, 0), 60,
				Collections.emptyList(), sparse, Arrays.asList(1L, 2L)));
		sites.add(new PinZoomWindows.Site("crowded", false, at(0, 0), 10,
				Collections.emptyList(), crowded, Arrays.asList(2L, 3L)));
		area("sparseArea", at(0, 0), 0, "sparse");
		area("crowdedArea", at(0, 0), 0, "crowded");

		PinZoomWindows.Result result = compute();

		assertEquals(16f, result.nodeZoom(1L), DELTA);
		assertEquals(19.5f, result.nodeZoom(2L), DELTA);
		assertEquals(19.5f, result.nodeZoom(3L), DELTA);
	}

	@Test
	public void wayShowsWithItsNodesInACrag() {
		sites.add(new PinZoomWindows.Site("crag", false, at(0, 0), 60,
				Collections.emptyList(), routesAlong(0, 0, 20, 4), Arrays.asList(1L, 2L)));
		area("area", at(0, 0), 0, "crag");

		PinZoomWindows.Result result = compute();

		// The bottom is in the crag, the top in none: it goes with the bottom.
		assertEquals(16f, result.wayZoom(Arrays.asList(1L, 50L)), DELTA);
		assertEquals(MapZoomLevels.POI_AND_ROUTE_MIN, result.wayZoom(Arrays.asList(50L, 51L)),
				DELTA);
		assertEquals(MapZoomLevels.POI_AND_ROUTE_MIN,
				result.wayZoom(Collections.emptyList()), DELTA);
	}

	@Test
	public void wayOfACrowdedCragWaitsWithItsNodes() {
		sites.add(new PinZoomWindows.Site("crag", false, at(0, 0), 10,
				Collections.emptyList(), routesAlong(0, 0, 2, 6), Arrays.asList(1L, 2L)));
		area("area", at(0, 0), 0, "crag");

		PinZoomWindows.Result result = compute();

		// Later than the nodes in no crag show, as the pins at its ends, and its top in no
		// crag does not bring it sooner: the pin of the crag still shows.
		assertEquals(19.5f, result.wayZoom(Arrays.asList(1L, 2L)), DELTA);
		assertEquals(19.5f, result.wayZoom(Arrays.asList(1L, 50L)), DELTA);
	}

	@Test
	public void wayThroughTwoCragsWaitsForTheLast() {
		sites.add(new PinZoomWindows.Site("sparse", false, at(0, 0), 60,
				Collections.emptyList(), routesAlong(0, 0, 20, 4), Arrays.asList(1L)));
		sites.add(new PinZoomWindows.Site("crowded", false, at(0, 0), 10,
				Collections.emptyList(), routesAlong(0, 0, 2, 6), Arrays.asList(2L)));
		area("sparseArea", at(0, 0), 0, "sparse");
		area("crowdedArea", at(0, 0), 0, "crowded");

		assertEquals(19.5f, compute().wayZoom(Arrays.asList(1L, 2L)), DELTA);
	}

	@Test
	public void relationsHoldingEachOtherEnd() {
		area("first", at(0, 0), 1000, "second");
		area("second", at(500, 0), 1000, "first");

		PinZoomWindows.Result result = compute();

		assertTrue(result.window("first").handover > result.window("first").start);
		assertTrue(result.window("second").handover > result.window("second").start);
	}

	@Test
	public void memberNotAmongTheSitesIsLeftOut() {
		area("area", at(0, 0), 1000, "missing");

		PinZoomWindows.Result result = compute();

		assertNull(result.window("missing"));
		assertEquals(MapZoomLevels.POI_AND_ROUTE_MIN, result.window("area").handover, DELTA);
		assertNull(PinZoomWindows.Result.EMPTY.window("area"));
	}

	@Test
	public void zoomShowingHalvesTheMetresEachLevel() {
		double zoom = PinZoomWindows.zoomShowing(100, 50, LATITUDE);

		assertEquals(zoom + 1, PinZoomWindows.zoomShowing(50, 50, LATITUDE), DELTA);
		assertEquals(zoom + 1, PinZoomWindows.zoomShowing(100, 100, LATITUDE), DELTA);
		// 512 dp are the world around at zoom 0.
		assertEquals(0, PinZoomWindows.zoomShowing(40075016.686, 512, 0), DELTA);
	}

	@Test
	public void distanceIsInMetres() {
		assertEquals(100, PinZoomWindows.distanceMeters(at(0, 0), at(100, 0)), 0.1);
		assertEquals(100, PinZoomWindows.distanceMeters(at(0, 0), at(0, 100)), 0.1);
	}

	private PinZoomWindows.Result compute() {
		return PinZoomWindows.compute(sites);
	}

	private void crag(String key, MapCoordinate center, double sizeMeters,
	                  List<MapCoordinate> routeStarts) {
		site(key, false, center, sizeMeters, Collections.emptyList(), routeStarts);
	}

	private void area(String key, MapCoordinate center, double sizeMeters, String... children) {
		site(key, true, center, sizeMeters, Arrays.asList(children), Collections.emptyList());
	}

	/** A site whose nodes are its route starts, numbered on from the last site's. */
	private void site(String key, boolean area, MapCoordinate center, double sizeMeters,
	                  List<String> children, List<MapCoordinate> routeStarts) {
		List<Long> nodes = new ArrayList<>();
		for (int index = 0; index < routeStarts.size(); index++) {
			nodes.add(nextNode++);
		}
		sites.add(new PinZoomWindows.Site(key, area, center, sizeMeters, children, routeStarts,
				nodes));
	}

	/** A point that many metres east and north of the test's origin. */
	private static MapCoordinate at(double eastMeters, double northMeters) {
		return new MapCoordinate(LATITUDE + northMeters / METERS_PER_DEGREE,
				LONGITUDE + eastMeters / (METERS_PER_DEGREE * Math.cos(Math.toRadians(LATITUDE))));
	}

	/** The starts of routes in a row to the east, from the point on. */
	private static List<MapCoordinate> routesAlong(double eastMeters, double northMeters,
	                                               double spacingMeters, int count) {
		List<MapCoordinate> starts = new ArrayList<>();
		for (int index = 0; index < count; index++) {
			starts.add(at(eastMeters + index * spacingMeters, northMeters));
		}
		return starts;
	}
}
