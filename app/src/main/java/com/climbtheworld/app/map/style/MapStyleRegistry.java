package com.climbtheworld.app.map.style;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * The application's supported basemap styles.
 */
public final class MapStyleRegistry {
	private static final String LIBERTY_URL = "https://tiles.openfreemap.org/styles/liberty";
	// Liberty's rivers in tunnels, the first of its layers drawn over the relief: its other
	// rivers, lakes, roads and labels come after them.
	private static final String LIBERTY_SHADING_BELOW = "waterway_tunnel";
	// Liberty's glaciers: a ground coloured under them covers Liberty's background, parks, towns,
	// woods and grass, and leaves its glaciers, wetlands and the rest of its land cover over it.
	private static final String LIBERTY_GROUND_BELOW = "landcover_ice";

	// With the relief shaded in, see TerrainShading: under its rivers, lakes, roads and labels,
	// over its land cover.
	public static final MapStyleDefinition OPEN_FREE_MAP_LIBERTY = new MapStyleDefinition(
			"openfreemap-liberty",
			"OpenFreeMap Liberty",
			LIBERTY_URL,
			LIBERTY_SHADING_BELOW);
	// Liberty with its ground tinted by elevation, see ColorReliefShading, and the relief shaded
	// over it.
	public static final MapStyleDefinition OPEN_FREE_MAP_COLOR_RELIEF = new MapStyleDefinition(
			"openfreemap-color-relief",
			"Colour relief",
			LIBERTY_URL,
			LIBERTY_SHADING_BELOW,
			MapStyleDefinition.Ground.COLOR_RELIEF,
			LIBERTY_GROUND_BELOW);
	// Liberty with its ground coloured by slope, see SlopeShading, and the relief shaded over it.
	public static final MapStyleDefinition OPEN_FREE_MAP_SLOPES = new MapStyleDefinition(
			"openfreemap-slopes",
			"Slopes",
			LIBERTY_URL,
			LIBERTY_SHADING_BELOW,
			MapStyleDefinition.Ground.SLOPES,
			LIBERTY_GROUND_BELOW);
	// Liberty with the satellite imagery of EOX as its ground, see SatelliteImagery, in place of
	// its land cover: under what the other styles draw over their relief, Liberty's rivers,
	// lakes, roads, buildings, borders and labels. Its relief is not shaded: the imagery has the
	// shadows of the ground itself.
	public static final MapStyleDefinition EOX_SATELLITE = new MapStyleDefinition(
			"eox-satellite",
			"Satellite",
			LIBERTY_URL,
			null,
			MapStyleDefinition.Ground.SATELLITE,
			LIBERTY_SHADING_BELOW);

	private static final List<MapStyleDefinition> AVAILABLE_STYLES = Collections.unmodifiableList(
			Arrays.asList(OPEN_FREE_MAP_LIBERTY, OPEN_FREE_MAP_COLOR_RELIEF, OPEN_FREE_MAP_SLOPES,
					EOX_SATELLITE));
	// The styles no longer offered, by the id saved for them, and the style shown in their place.
	private static final Map<String, MapStyleDefinition> REPLACED_STYLES =
			Collections.singletonMap("opentopomap", OPEN_FREE_MAP_COLOR_RELIEF);

	private MapStyleRegistry() {
	}

	public static MapStyleDefinition getDefaultStyle() {
		return OPEN_FREE_MAP_LIBERTY;
	}

	public static MapStyleDefinition getStyle(String id) {
		for (MapStyleDefinition style : AVAILABLE_STYLES) {
			if (style.getId().equals(id)) {
				return style;
			}
		}
		MapStyleDefinition replacement = REPLACED_STYLES.get(id);
		return replacement != null ? replacement : getDefaultStyle();
	}

	public static List<MapStyleDefinition> getAvailableStyles() {
		return AVAILABLE_STYLES;
	}
}
