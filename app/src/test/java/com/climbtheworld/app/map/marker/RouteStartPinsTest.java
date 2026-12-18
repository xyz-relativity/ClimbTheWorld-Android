package com.climbtheworld.app.map.marker;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/**
 * A tap beside the head of the pin of a start steps to another route, one on the stack of the
 * heads of the others, above it, lists them, and any other opens the route shown, see
 * RouteStartPins.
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
	public void aTapOnTheStackListsTheRoutes() {
		assertEquals(RouteStartPins.Tap.LIST, tap(0, HEAD_TOP + 1));
		assertEquals(RouteStartPins.Tap.LIST, tap(-20, HEAD_TOP + 5));
		assertEquals(RouteStartPins.Tap.LIST, tap(20, HEAD_TOP + 9));
	}

	@Test
	public void aPinWithNoStackOpensItsRouteWherever() {
		assertEquals(RouteStartPins.Tap.ROUTE,
				RouteStartPins.tapAt(20, 75, false, HEAD_HALF_WIDTH, HEAD_TOP));
		assertEquals(RouteStartPins.Tap.ROUTE,
				RouteStartPins.tapAt(0, HEAD_TOP + 5, false, HEAD_HALF_WIDTH, HEAD_TOP));
	}

	@Test
	public void eachHeadOfTheStackIsSmallerDownToTheLeast() {
		assertEquals(11.5f, RouteStartPins.stackRadius(0), 0);
		assertEquals(10.5f, RouteStartPins.stackRadius(1), 0);
		assertEquals(9.5f, RouteStartPins.stackRadius(2), 0);
		assertEquals(8.5f, RouteStartPins.stackRadius(3), 0);
		// However many the routes, so the stack still tells them apart.
		assertEquals(5f, RouteStartPins.stackRadius(7), 0);
		assertEquals(5f, RouteStartPins.stackRadius(30), 0);
	}
}
