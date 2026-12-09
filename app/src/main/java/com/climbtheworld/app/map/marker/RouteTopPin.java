package com.climbtheworld.app.map.marker;

/**
 * The head of the pin of a route top, in dp on the viewport of ic_poi_route_top, the drawable
 * of what hangs under it: a circle the size of the head of a route pin, cut from its top,
 * clockwise, in one equal slice for each route ending there, or pitch starting from it, see
 * RouteWay.Top, with the two bolts of the anchor on its lower edge, where the chains of the
 * drawable start. PoiMarkerDrawable draws it.
 */
final class RouteTopPin {
	static final float HEAD_CENTER_X = 12f;
	static final float HEAD_CENTER_Y = 12f;
	static final float HEAD_RADIUS = 11.5f;
	// Of the outline of the head and of the lines between its slices.
	static final float LINE_WIDTH = 1f;
	static final float BOLT_RADIUS = 1.5f;
	// How far round the head the bolts are, from its lowest point, one on each side.
	private static final double BOLT_DEGREES = 36;
	static final float BOLT_OFFSET_X =
			(float) (HEAD_RADIUS * Math.sin(Math.toRadians(BOLT_DEGREES)));
	static final float BOLT_Y =
			(float) (HEAD_CENTER_Y + HEAD_RADIUS * Math.cos(Math.toRadians(BOLT_DEGREES)));
	// Where the first slice starts: the top of the head, in the degrees of Canvas.drawArc.
	private static final float FIRST_SLICE_DEGREES = -90f;

	private RouteTopPin() {
	}

	/** How much of the head each of the slices takes. */
	static float sweepDegrees(int slices) {
		return 360f / slices;
	}

	/** Where a slice starts, and the line between it and the one before. */
	static float startDegrees(int index, int slices) {
		return FIRST_SLICE_DEGREES + index * sweepDegrees(slices);
	}

	/**
	 * What the head says of how many routes end there: their count, for one route too, as a
	 * head with nothing on it does not read as an anchor; nothing when they are not known.
	 */
	static String count(int slices) {
		return slices > 0 ? String.valueOf(slices) : "";
	}
}
