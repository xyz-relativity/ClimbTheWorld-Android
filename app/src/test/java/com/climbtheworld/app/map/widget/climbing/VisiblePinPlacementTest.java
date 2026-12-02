package com.climbtheworld.app.map.widget.climbing;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import com.climbtheworld.app.map.model.MapCoordinate;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class VisiblePinPlacementTest {
	private static final double DELTA = 1e-9;

	// A hull from 45 to 46 north and 24 to 26 east.
	private final VisiblePinPlacement hull =
			new VisiblePinPlacement(box(45, 24, 46, 26));

	@Test
	public void hullAllInViewHasItsPinInItsMiddle() {
		MapCoordinate center = hull.centerIn(box(40, 20, 50, 30));

		assertEquals(45.5, center.getLatitude(), DELTA);
		assertEquals(25, center.getLongitude(), DELTA);
	}

	@Test
	public void hullHalfOutOfViewHasItsPinInTheMiddleOfThePartInView() {
		// The view covers the west half of the hull, and more to the west and south.
		MapCoordinate center = hull.centerIn(box(40, 20, 45.5, 25));

		assertEquals(45.25, center.getLatitude(), DELTA);
		assertEquals(24.5, center.getLongitude(), DELTA);
	}

	@Test
	public void viewInsideTheHullHasThePinInItsMiddle() {
		MapCoordinate center = hull.centerIn(box(45.2, 24.2, 45.4, 24.6));

		assertEquals(45.3, center.getLatitude(), DELTA);
		assertEquals(24.4, center.getLongitude(), DELTA);
	}

	@Test
	public void turnedViewIsCutAlongItsOwnEdges() {
		// A view standing on its corner, in the middle of the hull and all inside it.
		MapCoordinate center = hull.centerIn(Arrays.asList(new MapCoordinate(45.9, 25),
				new MapCoordinate(45.5, 25.4), new MapCoordinate(45.1, 25),
				new MapCoordinate(45.5, 24.6)));

		assertEquals(45.5, center.getLatitude(), DELTA);
		assertEquals(25, center.getLongitude(), DELTA);
	}

	@Test
	public void hullOutOfViewHasNoPin() {
		assertNull(hull.centerIn(box(10, 10, 20, 20)));
	}

	@Test
	public void hullOnlyTouchingTheViewHasNoPin() {
		assertNull(hull.centerIn(box(46, 24, 47, 26)));
	}

	@Test
	public void closedRingIsTheSameHull() {
		List<MapCoordinate> closed = new ArrayList<>(box(45, 24, 46, 26));
		closed.add(closed.get(0));

		MapCoordinate center = new VisiblePinPlacement(closed).centerIn(box(40, 20, 50, 30));

		assertEquals(45.5, center.getLatitude(), DELTA);
		assertEquals(25, center.getLongitude(), DELTA);
	}

	@Test
	public void hullOrViewOfNoAreaHasNoPin() {
		List<MapCoordinate> line = Arrays.asList(new MapCoordinate(45, 24),
				new MapCoordinate(46, 26), new MapCoordinate(45, 24));

		assertNull(new VisiblePinPlacement(line).centerIn(box(40, 20, 50, 30)));
		assertNull(new VisiblePinPlacement(Collections.emptyList())
				.centerIn(box(40, 20, 50, 30)));
		assertNull(hull.centerIn(line));
		assertNull(hull.centerIn(null));
	}

	@Test
	public void viewFoldedOverItselfHasNoPin() {
		// The corners out of order: a bow tie.
		assertNull(hull.centerIn(Arrays.asList(new MapCoordinate(40, 20),
				new MapCoordinate(50, 30), new MapCoordinate(50, 20),
				new MapCoordinate(40, 30))));
	}

	private static List<MapCoordinate> box(double south, double west, double north,
	                                       double east) {
		return Arrays.asList(new MapCoordinate(south, west), new MapCoordinate(south, east),
				new MapCoordinate(north, east), new MapCoordinate(north, west));
	}
}
