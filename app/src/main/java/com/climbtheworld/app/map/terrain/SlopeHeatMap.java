package com.climbtheworld.app.map.terrain;

import com.climbtheworld.app.storage.TerrainElevation;

import java.util.List;

/**
 * Colours the ground by its slope, in the colours of {@link SlopeOverlayLook#HEAT}.
 */
public final class SlopeHeatMap {
	private static final int TILE_SIZE = TerrainElevation.TILE_SIZE;
	// The colours are worked out once, for every tenth of a degree.
	private static final int STEPS_PER_DEGREE = 10;
	private static final int[] COLORS = new int[90 * STEPS_PER_DEGREE + 1];

	static {
		for (int step = 0; step < COLORS.length; step++) {
			COLORS[step] = mix(SlopeOverlayLook.HEAT, (float) step / STEPS_PER_DEGREE);
		}
	}

	private SlopeHeatMap() {
	}

	/**
	 * @return the colour of ground of that slope, as ARGB, not premultiplied; clear where the
	 * slope is not known, NaN
	 */
	public static int color(float slopeDegrees) {
		if (Float.isNaN(slopeDegrees)) {
			return 0;
		}
		int step = Math.round(slopeDegrees * STEPS_PER_DEGREE);
		return COLORS[Math.max(0, Math.min(COLORS.length - 1, step))];
	}

	/**
	 * @return the colour of each pixel of the tile, as {@link #color} gives it, row by row from
	 * the north west corner
	 */
	public static int[] colors(SlopeGrid slopes) {
		int[] colors = new int[TILE_SIZE * TILE_SIZE];
		for (int y = 0; y < TILE_SIZE; y++) {
			for (int x = 0; x < TILE_SIZE; x++) {
				colors[y * TILE_SIZE + x] = color(slopes.slope(x, y));
			}
		}
		return colors;
	}

	/** The colour at the slope, between those of the stops around it. */
	private static int mix(List<SlopeOverlayLook.Stop> stops, float degrees) {
		SlopeOverlayLook.Stop from = stops.get(0);
		for (SlopeOverlayLook.Stop to : stops) {
			if (degrees <= to.degrees) {
				if (to == from) {
					return to.argb;
				}
				float share = (degrees - from.degrees) / (to.degrees - from.degrees);
				int argb = 0;
				for (int shift = 24; shift >= 0; shift -= 8) {
					int channelFrom = (from.argb >>> shift) & 0xff;
					int channelTo = (to.argb >>> shift) & 0xff;
					argb |= Math.round(channelFrom + (channelTo - channelFrom) * share) << shift;
				}
				return argb;
			}
			from = to;
		}
		return from.argb;
	}
}
