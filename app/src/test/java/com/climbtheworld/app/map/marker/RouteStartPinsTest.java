package com.climbtheworld.app.map.marker;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;

/**
 * A tap beside the head of the pin of a start steps to another route, one on the band of them
 * all, above it, lists them, and any other opens the route shown; the band turns with the
 * carousel, the route shown under the pointer, see RouteStartPins.
 */
public class RouteStartPinsTest {
	private static final float HEAD_HALF_WIDTH = 12;
	private static final float HEAD_TOP = 87.5f;

	private static RouteStartPins.Tap tap(float offset, float height) {
		return RouteStartPins.tapAt(offset, height, true, HEAD_HALF_WIDTH, HEAD_TOP);
	}

	@Test
	public void aTapOnThePinOpensItsRoute() {
		assertEquals(RouteStartPins.Tap.ROUTE, tap(0, 0));
		assertEquals(RouteStartPins.Tap.ROUTE, tap(0, 75));
		assertEquals(RouteStartPins.Tap.ROUTE, tap(-HEAD_HALF_WIDTH, 40));
		assertEquals(RouteStartPins.Tap.ROUTE, tap(HEAD_HALF_WIDTH, HEAD_TOP));
	}

	@Test
	public void aTapBesideItStepsToThatSide() {
		assertEquals(RouteStartPins.Tap.PREVIOUS, tap(-HEAD_HALF_WIDTH - 1, 75));
		assertEquals(RouteStartPins.Tap.PREVIOUS, tap(-20, 40));
		assertEquals(RouteStartPins.Tap.NEXT, tap(HEAD_HALF_WIDTH + 1, 75));
		assertEquals(RouteStartPins.Tap.NEXT, tap(20, 40));
		assertEquals(-1, RouteStartPins.Tap.PREVIOUS.direction());
		assertEquals(1, RouteStartPins.Tap.NEXT.direction());
		assertEquals(0, RouteStartPins.Tap.ROUTE.direction());
		assertEquals(0, RouteStartPins.Tap.LIST.direction());
	}

	@Test
	public void aTapOnTheBandListsTheRoutes() {
		assertEquals(RouteStartPins.Tap.LIST, tap(0, HEAD_TOP + 1));
		assertEquals(RouteStartPins.Tap.LIST, tap(-20, HEAD_TOP + 5));
		assertEquals(RouteStartPins.Tap.LIST, tap(20, HEAD_TOP + 9));
	}

	@Test
	public void aPinWithNoBandOpensItsRouteWherever() {
		assertEquals(RouteStartPins.Tap.ROUTE,
				RouteStartPins.tapAt(20, 75, false, HEAD_HALF_WIDTH, HEAD_TOP));
		assertEquals(RouteStartPins.Tap.ROUTE,
				RouteStartPins.tapAt(0, HEAD_TOP + 5, false, HEAD_HALF_WIDTH, HEAD_TOP));
	}

	@Test
	public void theBandTurnsTheRouteShownUnderThePointer() {
		// Three routes: the one shown in the middle, the next on the right, the one before it
		// on the left.
		assertCells(RouteStartPins.bandCells(3),
				0, -55 / 3f, 55 / 3f, 1,
				1, 55 / 3f, 55, 1,
				2, -55, -55 / 3f, 1);
	}

	@Test
	public void theRouteFarthestRoundIsHalfAtEachEndAndHalfAsTall() {
		// Four: the third from the one shown is as far round the wheel either way.
		assertCells(RouteStartPins.bandCells(4),
				0, -13.75f, 13.75f, 1,
				1, 13.75f, 41.25f, 1,
				2, -55, -41.25f, 0.5f,
				2, 41.25f, 55, 0.5f,
				3, -41.25f, -13.75f, 1);
		// Two: the other is either side of it.
		assertCells(RouteStartPins.bandCells(2),
				0, -27.5f, 27.5f, 1,
				1, -55, -27.5f, 0.5f,
				1, 27.5f, 55, 0.5f);
	}

	@Test
	public void theCellsCoverTheBandOnceHoweverManyTheRoutes() {
		for (int count = 2; count <= 40; count++) {
			float covered = 0;
			int halves = 0;
			for (float[] cell : RouteStartPins.bandCells(count)) {
				covered += cell[2] - cell[1];
				assertTrue(cell[1] >= -RouteStartPins.BAND_HALF_ANGLE - 1e-3f);
				assertTrue(cell[2] <= RouteStartPins.BAND_HALF_ANGLE + 1e-3f);
				if (cell[3] < 1) {
					halves++;
				}
			}
			assertEquals(2 * RouteStartPins.BAND_HALF_ANGLE, covered, 1e-2f);
			// Only an even count splits one, at both ends.
			assertEquals("halves of " + count, count % 2 == 0 ? 2 : 0, halves);
		}
	}

	// Each cell: how many round the carousel from the route shown, where it starts and ends,
	// how tall it is.
	private static void assertCells(List<float[]> cells, float... expected) {
		assertEquals(expected.length / 4, cells.size());
		for (int i = 0; i < cells.size(); i++) {
			assertEquals("route of cell " + i, expected[4 * i], cells.get(i)[0], 0);
			assertEquals("start of cell " + i, expected[4 * i + 1], cells.get(i)[1], 1e-3f);
			assertEquals("end of cell " + i, expected[4 * i + 2], cells.get(i)[2], 1e-3f);
			assertEquals("height of cell " + i, expected[4 * i + 3], cells.get(i)[3], 0);
		}
	}
}
