package com.climbtheworld.app.map.terrain;

import com.climbtheworld.app.storage.TerrainElevation;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * What the slope overlay of the editors' maps looks like, and where it shows: the ground coloured
 * by its slope, see {@link SlopeHeatMap}, and the outline of its cliffs, see {@link CliffOutline}.
 * All of it is in this one place, to be tuned. The colours are taken from screenshots of another
 * map, which do not tell which slope has which colour: the slopes are picked to look alike.
 */
public final class SlopeOverlayLook {
	// The colour of the ground by its slope, mixed in between: clear where it is flat, so that the
	// map shows, then pale yellow, orange, red, crimson, and dark purple on the walls.
	public static final List<Stop> HEAT = Collections.unmodifiableList(Arrays.asList(
			new Stop(3, 0x00e0ca98),
			new Stop(12, 0xffe0ca98),
			new Stop(22, 0xffe1b17d),
			new Stop(32, 0xffe07e54),
			new Stop(42, 0xffd84a3b),
			new Stop(50, 0xffc42c37),
			new Stop(58, 0xffa01145),
			new Stop(68, 0xff7f0c59),
			new Stop(78, 0xff5f0953),
			new Stop(88, 0xff4b074e)));
	// Lets the relief shading and the ground of the map show a little through the heat map.
	public static final float HEAT_OPACITY = 0.8f;

	// Ground this steep is a cliff: the outline follows this slope.
	public static final float CLIFF_DEGREES = 50;
	// Outlines closing on themselves sooner than this are left out: noise and lone blocks.
	public static final double MIN_RING_METERS = 10;
	// How many pieces of the outline on either side of one have a say in whether it is the foot or
	// the top of the cliff. A piece crosses one pixel of the terrain.
	public static final int VOTING_NEIGHBOURS = 3;
	// How far the outline may stray from the slope it follows for having fewer points, in pixels
	// of the terrain.
	public static final double SIMPLIFY_PIXELS = 0.25;
	// Where the ground past the cliff is lower, and where it is higher.
	public static final int FOOT_COLOR = 0xff00aaff;
	public static final int TOP_COLOR = 0xff191919;
	public static final float OUTLINE_WIDTH_DP = 2;

	// The terrain tiles the overlay is made from: those of the zoom of the map, as far as there are
	// any. Coarser ones than these cover the world at about 30 m, which flattens every cliff, so
	// below this zoom, and where only those exist, the overlay does not show.
	public static final int MIN_ZOOM = TerrainElevation.DETAIL_ZOOM;
	public static final int MAX_ZOOM = TerrainElevation.MAX_ZOOM;
	// A view over more tiles than this, as a tilted one, takes coarser ones. The terrain holds 24
	// tiles, some of which the A.R. placement of the node editor uses.
	public static final int MAX_TILES = 12;

	private SlopeOverlayLook() {
	}

	/**
	 * The colour of the ground at a slope.
	 */
	public static final class Stop {
		public final float degrees;
		public final int argb;

		Stop(float degrees, int argb) {
			this.degrees = degrees;
			this.argb = argb;
		}
	}
}
