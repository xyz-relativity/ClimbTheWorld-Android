package com.climbtheworld.app.map.terrain;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.climbtheworld.app.map.terrain.CliffOutline.Kind;
import com.climbtheworld.app.map.terrain.CliffOutline.Line;
import com.climbtheworld.app.storage.TerrainElevation;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class CliffOutlineTest {
	private static final double METERS = TestGround.pixelMeters(TestGround.TILE);
	// Where the lines of a tile end on its west and north sides, and on its east and south ones:
	// the middle of its first pixels, and of those of the next tiles.
	private static final double FIRST = 0.5;
	private static final double LAST = 512.5;

	/**
	 * Ground rising at 70° for that many pixels, by the distance past the line where it starts to;
	 * flat on either side.
	 */
	private static double cliff(double distance, double widthPixels) {
		return Math.tan(Math.toRadians(70)) * METERS
				* Math.max(0, Math.min(widthPixels, distance));
	}

	private static List<Line> trace(TestGround.Ground ground) {
		return CliffOutline.trace(TestGround.slopes(ground, 0, 0));
	}

	private static List<Line> only(List<Line> lines, Kind kind) {
		List<Line> result = new ArrayList<>();
		for (Line line : lines) {
			if (line.kind() == kind) {
				result.add(line);
			}
		}
		return result;
	}

	private static boolean isRing(Line line) {
		int last = line.x().length - 1;
		return line.x()[0] == line.x()[last] && line.y()[0] == line.y()[last];
	}

	private static double lengthMeters(Line line) {
		double length = 0;
		for (int i = 1; i < line.x().length; i++) {
			length += Math.hypot(line.x()[i] - line.x()[i - 1], line.y()[i] - line.y()[i - 1]);
		}
		return length * METERS;
	}

	@Test
	public void aCliffHasItsFootOnTheLowSideAndItsTopOnTheHighOne() {
		// Rises from the 200th pixel to the 210th, going east.
		List<Line> lines = trace((x, y) -> cliff(x - 200, 10));
		assertEquals(2, lines.size());
		Line foot = only(lines, Kind.FOOT).get(0);
		Line top = only(lines, Kind.TOP).get(0);
		for (Line line : lines) {
			// Straight across the tile, so just its two ends.
			assertEquals(2, line.x().length);
			assertEquals(LAST - FIRST, Math.abs(line.y()[1] - line.y()[0]), 1e-9);
		}
		// The slope at the ends of the rise is that of half of it, the pixel past them flat.
		double half = Math.toDegrees(Math.atan(Math.tan(Math.toRadians(70)) / 2));
		double flatShare = SlopeOverlayLook.CLIFF_DEGREES / half;
		assertEquals(199 + flatShare + 0.5, foot.x()[0], 0.01);
		assertEquals(211 - flatShare + 0.5, top.x()[0], 0.01);
	}

	@Test
	public void footAndTopAreOnTheirSidesWhicheverWayTheCliffFaces() {
		for (int aspect = 0; aspect < 360; aspect += 15) {
			double cos = Math.cos(Math.toRadians(aspect));
			double sin = Math.sin(Math.toRadians(aspect));
			List<Line> lines = trace((x, y) ->
					cliff((x - 256) * cos + (y - 256) * sin, 12));
			assertEquals("facing " + aspect, 2, lines.size());
			for (Line line : lines) {
				for (int i = 0; i < line.x().length; i++) {
					double distance = (line.x()[i] - 0.5 - 256) * cos
							+ (line.y()[i] - 0.5 - 256) * sin;
					assertEquals("facing " + aspect, line.kind() == Kind.FOOT ? 0 : 12, distance,
							1);
				}
			}
		}
	}

	@Test
	public void groundNotSteepEnoughHasNoOutline() {
		double rise = Math.tan(Math.toRadians(SlopeOverlayLook.CLIFF_DEGREES - 2)) * METERS;
		assertTrue(trace((x, y) -> rise * Math.max(0, Math.min(40, x - 200))).isEmpty());
		assertTrue(trace((x, y) -> 12).isEmpty());
		// Steep all over: no edge to draw.
		assertTrue(trace((x, y) -> 3 * METERS * x).isEmpty());
	}

	@Test
	public void aButteHasItsFootAroundItsTopAndAPitTheOtherWayRound() {
		TestGround.Ground butte =
				(x, y) -> cliff(100 - Math.hypot(x - 256, y - 256), 15);
		List<Line> lines = trace(butte);
		assertEquals(2, lines.size());
		for (Line line : lines) {
			assertTrue(isRing(line));
			assertEquals(line.kind() == Kind.FOOT ? 100 : 85,
					Math.hypot(line.x()[0] - 256.5, line.y()[0] - 256.5), 1);
		}
		assertEquals(1, only(lines, Kind.FOOT).size());

		lines = trace((x, y) -> -butte.elevation(x, y));
		assertEquals(2, lines.size());
		for (Line line : lines) {
			assertEquals(line.kind() == Kind.TOP ? 100 : 85,
					Math.hypot(line.x()[0] - 256.5, line.y()[0] - 256.5), 1);
		}
		assertEquals(1, only(lines, Kind.TOP).size());
	}

	@Test
	public void aSteepPatchOnAHillsideHasItsTopUphillAndItsFootDownhill() {
		// A cliff on ground falling south at 30°, dying out on both sides, over a flatter stretch
		// where the ground catches up with the hillside: one ring, cut in two.
		double gentle = Math.tan(Math.toRadians(30)) * METERS;
		List<Line> lines = trace((x, y) -> {
			double across = Math.max(0, 1 - Math.pow((x - 256) / 40.0, 4));
			double drop = cliff(y - 250, 14) * (1 - Math.max(0, Math.min(1, (y - 264) / 80.0)));
			return -gentle * y - across * drop;
		});
		assertEquals(2, lines.size());
		Line foot = only(lines, Kind.FOOT).get(0);
		Line top = only(lines, Kind.TOP).get(0);
		int lastFoot = foot.x().length - 1;
		int lastTop = top.x().length - 1;
		// Each starts where the other ends.
		assertEquals(foot.x()[lastFoot], top.x()[0], 0);
		assertEquals(foot.y()[lastFoot], top.y()[0], 0);
		assertEquals(top.x()[lastTop], foot.x()[0], 0);
		assertEquals(top.y()[lastTop], foot.y()[0], 0);
		assertTrue(foot.y()[lastFoot / 2] > top.y()[lastTop / 2]);
	}

	@Test
	public void smallRingsAreLeftOut() {
		// The perimeter of the foot of a block, of the radius given.
		double smallest = SlopeOverlayLook.MIN_RING_METERS / (2 * Math.PI) / METERS;
		TestGround.Ground small =
				(x, y) -> cliff(0.6 * smallest - Math.hypot(x - 256, y - 256), 50);
		TestGround.Ground large =
				(x, y) -> cliff(1.6 * smallest - Math.hypot(x - 256, y - 256), 50);
		assertTrue(trace(small).isEmpty());
		assertFalse(trace(large).isEmpty());
	}

	@Test
	public void aShortLineAcrossTheEdgeOfTheTileIsKept() {
		// The small block again, half of it in the next tile.
		double smallest = SlopeOverlayLook.MIN_RING_METERS / (2 * Math.PI) / METERS;
		TestGround.Ground block =
				(x, y) -> cliff(0.6 * smallest - Math.hypot(x - 511.5, y - 256), 50);
		List<Line> lines = trace(block);
		assertFalse(lines.isEmpty());
		assertTrue(lengthMeters(lines.get(0)) < SlopeOverlayLook.MIN_RING_METERS);
	}

	/** The points where lines end, and how many do. */
	private static Map<String, Integer> ends(List<Line> lines) {
		Map<String, Integer> ends = new HashMap<>();
		for (Line line : lines) {
			if (isRing(line)) {
				continue;
			}
			for (int i : new int[]{0, line.x().length - 1}) {
				ends.merge(line.x()[i] + "," + line.y()[i], 1, Integer::sum);
			}
		}
		return ends;
	}

	@Test
	public void linesOnlyEndAtTheEdgeOfTheTileAndWhereTheirKindChanges() {
		List<Line> lines = trace(TestGround.hills());
		assertTrue(lines.size() > 20);
		assertFalse(only(lines, Kind.FOOT).isEmpty());
		assertFalse(only(lines, Kind.TOP).isEmpty());
		for (Map.Entry<String, Integer> end : ends(lines).entrySet()) {
			String[] point = end.getKey().split(",");
			double x = Double.parseDouble(point[0]);
			double y = Double.parseDouble(point[1]);
			boolean atTheEdge = x == FIRST || x == LAST || y == FIRST || y == LAST;
			assertEquals(end.getKey(), atTheEdge ? 1 : 2, (int) end.getValue());
		}
	}

	/** Where lines end on a side of the tile, sorted. */
	private static List<Double> endsAt(List<Line> lines, boolean alongX, double side) {
		List<Double> ends = new ArrayList<>();
		for (Line line : lines) {
			for (int i : new int[]{0, line.x().length - 1}) {
				if (!isRing(line) && (alongX ? line.y() : line.x())[i] == side) {
					ends.add((alongX ? line.x() : line.y())[i]);
				}
			}
		}
		Collections.sort(ends);
		return ends;
	}

	private static void assertMeet(List<Double> ends, List<Double> starts) {
		assertTrue(ends.size() >= 3);
		assertEquals(ends.size(), starts.size());
		for (int i = 0; i < ends.size(); i++) {
			assertEquals(ends.get(i), starts.get(i), 1e-3);
		}
	}

	@Test
	public void theLinesOfTilesNextToEachOtherMeet() {
		TestGround.Ground hills = TestGround.hills();
		List<Line> tile = trace(hills);
		assertMeet(endsAt(tile, false, LAST), endsAt(
				CliffOutline.trace(TestGround.slopes(hills, 1, 0)), false, FIRST));
		assertMeet(endsAt(tile, true, LAST), endsAt(
				CliffOutline.trace(TestGround.slopes(hills, 0, 1)), true, FIRST));

		// They are at the same place on the map.
		double[] west = TerrainElevation.toCoordinates(TestGround.TILE.x() + LAST / 512,
				TestGround.TILE.y() + 0.25, 17);
		double[] east = TerrainElevation.toCoordinates(
				TestGround.TILE.neighbour(1, 0).x() + FIRST / 512,
				TestGround.TILE.y() + 0.25, 17);
		assertArrayEquals(west, east, 1e-9);
	}

	@Test
	public void theLinesOfATileAloneStopShortOfTheNextOne() {
		// What the overlay draws a tile again for, once the one next to it is there: here, a cliff
		// going on past the edge seems to end there.
		TestGround.Ground cliff = (x, y) -> cliff(x - 509, 12);
		SlopeGrid alone = TestGround.slopes(cliff, 0, 0, tile -> false);
		assertFalse(only(CliffOutline.trace(alone), Kind.TOP).isEmpty());
		assertTrue(only(trace(cliff), Kind.TOP).isEmpty());
	}

	@Test
	public void aPieceAloneInItsKindGoesWithThoseAroundIt() {
		Kind foot = Kind.FOOT;
		Kind top = Kind.TOP;
		assertArrayEquals(new Kind[]{foot, foot, foot, foot, foot, foot, foot, foot},
				CliffOutline.kinds(new int[]{-1, -1, -1, 1, -1, -1, -1, -1}, false));
		assertArrayEquals(
				new Kind[]{foot, foot, foot, foot, foot, top, top, top, top, top},
				CliffOutline.kinds(new int[]{-1, -1, -1, -1, -1, 1, 1, 1, 1, 1}, false));
		// Around the start of a ring.
		assertArrayEquals(new Kind[]{top, top, top, top, top, top, top, top},
				CliffOutline.kinds(new int[]{-1, 1, 1, 1, 1, 1, 1, 1}, true));
		// Along the slope, or of no length: as the piece before, or else the first that tells.
		assertArrayEquals(new Kind[]{top, top, top, top, top, top, top},
				CliffOutline.kinds(new int[]{0, 0, 0, 0, 0, 0, 1}, false));
		assertArrayEquals(new Kind[]{top, top},
				CliffOutline.kinds(new int[]{0, 0}, false));
	}

	@Test
	public void geoJsonHoldsALineStringForEachLine() {
		// The quarter of the world north of the equator and east of Greenwich.
		TerrainTileId tile = new TerrainTileId(1, 1, 0);
		List<Line> lines = Arrays.asList(
				new Line(Kind.FOOT, new double[]{0, 256, 512}, new double[]{0, 512, 512}),
				new Line(Kind.TOP, new double[]{128, 128}, new double[]{0, 512}));
		// Longitude first, to about a centimeter.
		assertEquals("{\"type\":\"FeatureCollection\",\"features\":["
						+ "{\"type\":\"Feature\",\"properties\":{\"kind\":\"foot\"},"
						+ "\"geometry\":{\"type\":\"LineString\",\"coordinates\":"
						+ "[[0.0,85.0511288],[90.0,0.0],[180.0,0.0]]}},"
						+ "{\"type\":\"Feature\",\"properties\":{\"kind\":\"top\"},"
						+ "\"geometry\":{\"type\":\"LineString\",\"coordinates\":"
						+ "[[45.0,85.0511288],[45.0,0.0]]}}]}",
				CliffOutline.toGeoJson(lines, tile));
		assertEquals("{\"type\":\"FeatureCollection\",\"features\":[]}",
				CliffOutline.toGeoJson(Collections.emptyList(), tile));
	}
}
