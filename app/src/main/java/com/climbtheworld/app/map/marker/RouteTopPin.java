package com.climbtheworld.app.map.marker;

/**
 * The pin of an anchor, a route top or the anchor between two pitches, see RouteWay.Top, in dp:
 * the shape of the route pin, ic_poi_route, its head, its body, its rounded end and its tip,
 * with a body as long as the routes ending there, or pitches starting from it, are many. The
 * body is a stack of cells, one for each of them, in the colour of its grade, and the head
 * holds the icon of the anchor. PoiMarkerDrawable draws it.
 */
final class RouteTopPin {
	static final float WIDTH = 24f;
	static final float HEAD_CENTER_X = 12f;
	static final float HEAD_CENTER_Y = 12f;
	static final float HEAD_RADIUS = 11.5f;
	// Of the outline and of the lines between the cells.
	static final float LINE_WIDTH = 1f;
	// The body, from where it leaves the head.
	static final float BODY_LEFT = 5f;
	static final float BODY_RIGHT = 19f;
	static final float BODY_TOP = 21.12f;
	// Where the body of the route pin ends: an anchor's is never longer.
	static final float ROUTE_BODY_BOTTOM = 72f;
	static final float CELL_HEIGHT = 6f;
	// Under the body: its rounded end, a half circle as wide as the body, cut by the tip, which
	// leaves it that far down, goes straight down to its shoulders, and to its point.
	static final float END_RADIUS = (BODY_RIGHT - BODY_LEFT) / 2;
	static final float TIP_LEFT = 10f;
	static final float TIP_RIGHT = 14f;
	static final float TIP_START = 6.71f;
	static final float TIP_SHOULDER = 9f;
	static final float TIP_POINT = 15.5f;

	private RouteTopPin() {
	}

	/**
	 * How many cells the body has: one for each route, and one, left empty, when the routes
	 * are not known, so that the pin keeps its shape.
	 */
	static int cells(int routes) {
		return Math.max(routes, 1);
	}

	/**
	 * How long the body is: its cells one over the other, and no longer than the body of the
	 * route pin, so that an anchor of many routes does not stand over the pins around it.
	 */
	static float bodyLength(int routes) {
		return Math.min(cells(routes) * CELL_HEIGHT, ROUTE_BODY_BOTTOM - BODY_TOP);
	}

	/** How high each cell is: the cells of a body that would be too long share what it has. */
	static float cellHeight(int routes) {
		return bodyLength(routes) / cells(routes);
	}

	/** Where the body ends and its rounded end starts. */
	static float bodyBottom(int routes) {
		return BODY_TOP + bodyLength(routes);
	}

	/** Where a cell starts, counted from the head, and the line between it and the one before. */
	static float cellTop(int index, int routes) {
		return BODY_TOP + index * cellHeight(routes);
	}

	/** The height of the pin: its point is half the outline off the bottom edge. */
	static float height(int routes) {
		return bodyBottom(routes) + TIP_POINT + LINE_WIDTH / 2;
	}

	/**
	 * Where the outline of the head starts, on the right of the body, in the degrees of
	 * Path.arcTo: from 3 o'clock, clockwise.
	 */
	static float headStartDegrees() {
		return (float) Math.toDegrees(
				Math.atan2(BODY_TOP - HEAD_CENTER_Y, BODY_RIGHT - HEAD_CENTER_X));
	}

	/** How far round the outline of the head goes, over its top, to the left of the body. */
	static float headSweepDegrees() {
		return -(180 + 2 * headStartDegrees());
	}

	/**
	 * How far round the rounded end goes on each side, from the side of the body down to the
	 * tip.
	 */
	static float endSweepDegrees() {
		return (float) Math.toDegrees(
				Math.atan2(TIP_START, (TIP_RIGHT - TIP_LEFT) / 2));
	}
}
