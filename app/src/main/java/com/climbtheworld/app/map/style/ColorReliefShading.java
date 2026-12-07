package com.climbtheworld.app.map.style;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * The ground tinted by its elevation, for the styles that ask for it, see
 * {@link MapStyleDefinition.Ground#COLOR_RELIEF}: green lowlands through gold and brown to grey
 * and snow, with the relief shaded over it, from the terrain tiles of {@link TerrainShading}.
 * Its tints and its shading are those of MapLibre's 3D terrain demo, the "3D Terrain" screen of
 * its test app (TerrainActivity, maplibre-native#4190).
 */
public final class ColorReliefShading {
	// The ground under the tints, seen at and below sea level, where they fade out.
	public static final String GROUND_COLOR = "#d8e4ec";
	// Elevation in metres, and the colour of the ground there, mixed in between.
	public static final List<Tint> TINTS = Collections.unmodifiableList(Arrays.asList(
			new Tint(0, "rgba(0,0,0,0)"),
			new Tint(250, "#aee0a0"),
			new Tint(750, "#c8e878"),
			new Tint(1250, "#eee8a0"),
			new Tint(1750, "#e8cf7a"),
			new Tint(2250, "#dcac5f"),
			new Tint(2750, "#c8864a"),
			new Tint(3250, "#b06a45"),
			new Tint(3750, "#9c7f70"),
			new Tint(4250, "#d8d4cc"),
			new Tint(4478, "#ffffff")));
	// The relief shaded over the tints, kept subtle so as not to crush their colours, at every
	// zoom, lit from a fixed direction on the map rather than on the screen.
	public static final float RELIEF_EXAGGERATION = 0.3f;
	public static final String RELIEF_SHADOW_COLOR = "#4a4a4a";
	public static final String RELIEF_HIGHLIGHT_COLOR = "#ffffff";
	public static final int RELIEF_ACCENT_COLOR = 0xff8a8a8a;
	public static final boolean RELIEF_LIT_FROM_THE_MAP = true;

	private ColorReliefShading() {
	}

	/**
	 * @return the colour of the tint at that elevation
	 * @throws IllegalArgumentException if no tint is at that elevation
	 */
	public static String colorAt(int elevationMeters) {
		for (Tint tint : TINTS) {
			if (tint.elevationMeters == elevationMeters) {
				return tint.color;
			}
		}
		throw new IllegalArgumentException("No tint at " + elevationMeters + " m");
	}

	/**
	 * A colour the ground has at an elevation.
	 */
	public static final class Tint {
		public final int elevationMeters;
		// A CSS colour, as the style spec takes it.
		public final String color;

		Tint(int elevationMeters, String color) {
			this.elevationMeters = elevationMeters;
			this.color = color;
		}
	}
}
