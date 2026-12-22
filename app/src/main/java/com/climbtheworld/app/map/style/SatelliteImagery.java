package com.climbtheworld.app.map.style;

/**
 * The satellite base map: the Sentinel-2 cloudless mosaic of EOX, with EOX's overlay of
 * OpenStreetMap data (borders, roads, rivers and place names) drawn over it, both from the tiles
 * of <a href="https://maps.eox.at">EOX::Maps</a>. Free to use with their attributions; the mosaic
 * of this year is under CC BY-NC-SA 4.0, so for non-commercial use only.
 */
public final class SatelliteImagery {
	// The year of the mosaic: the latest EOX serves.
	public static final int IMAGERY_YEAR = 2025;
	// EOX names the tiles by row, then column: {z}/{y}/{x}.
	public static final String IMAGERY_TILE_URL = "https://tiles.maps.eox.at/wmts/1.0.0/s2cloudless-"
			+ IMAGERY_YEAR + "_3857/default/g/{z}/{y}/{x}.jpg";
	// The overlay with bright labels, made for dark ground as the imagery.
	public static final String OVERLAY_TILE_URL =
			"https://tiles.maps.eox.at/wmts/1.0.0/overlay_bright_3857/default/g/{z}/{y}/{x}.png";
	// As EOX asks for them. MapLibre lists the links of an attribution, each by its own text, so
	// every link says by itself what it credits.
	public static final String IMAGERY_ATTRIBUTION = "<a href='https://s2maps.eu'>Sentinel-2 "
			+ "cloudless by EOX IT Services GmbH (Contains modified Copernicus Sentinel data "
			+ IMAGERY_YEAR + ")</a>";
	public static final String OVERLAY_ATTRIBUTION =
			"<a href='https://www.openstreetmap.org/copyright'>Overlay data © OpenStreetMap "
					+ "contributors</a> "
					+ "<a href='https://maps.eox.at/#data'>Overlay rendering © EOX and MapServer</a> "
					+ "<a href='https://eox.at'>EOX</a>";
	public static final int TILE_SIZE = 256;
	// The imagery has a pixel for every 10 m, which these tiles show in full: EOX serves finer
	// ones, but only scaled up from them, so the map does the scaling and fetches less.
	public static final int IMAGERY_MAX_ZOOM = 14;
	// The finest overlay tiles EOX serves.
	public static final int OVERLAY_MAX_ZOOM = 14;
	// Past its finest tiles the overlay is scaled up, its roads and names twice as large with
	// each zoom level. Tiles of 256 pixels show full size one map zoom under their own, so at
	// this map zoom the overlay is four times its size: it fades out from here,
	public static final float OVERLAY_FADE_FROM_ZOOM = 15;
	// and is gone here.
	public static final float OVERLAY_HIDDEN_ZOOM = 16;
	// Seen while the imagery loads: dark as the imagery, so the bright overlay stays readable.
	public static final String GROUND_COLOR = "#141a1f";
	// The fonts of the labels the app draws on the map itself, as the counts of the clusters:
	// those of OpenFreeMap, which the other styles get from Liberty.
	public static final String GLYPHS_URL =
			"https://tiles.openfreemap.org/fonts/{fontstack}/{range}.pbf";
	public static final String IMAGERY_ID = "eox-imagery";
	public static final String OVERLAY_ID = "eox-overlay";

	private SatelliteImagery() {
	}

	/**
	 * @return the MapLibre style of the satellite base map: the ground, the imagery over it, then
	 * the overlay
	 */
	public static String styleJson() {
		return "{\"version\":8,"
				+ "\"name\":\"EOX satellite\","
				+ "\"glyphs\":" + quote(GLYPHS_URL) + ","
				+ "\"sources\":{"
				+ quote(IMAGERY_ID) + ":"
				+ source(IMAGERY_TILE_URL, IMAGERY_MAX_ZOOM, IMAGERY_ATTRIBUTION) + ","
				+ quote(OVERLAY_ID) + ":"
				+ source(OVERLAY_TILE_URL, OVERLAY_MAX_ZOOM, OVERLAY_ATTRIBUTION)
				+ "},"
				+ "\"layers\":["
				+ "{\"id\":\"ground\",\"type\":\"background\","
				+ "\"paint\":{\"background-color\":" + quote(GROUND_COLOR) + "}},"
				+ "{\"id\":" + quote(IMAGERY_ID) + ",\"type\":\"raster\","
				+ "\"source\":" + quote(IMAGERY_ID) + "},"
				+ "{\"id\":" + quote(OVERLAY_ID) + ",\"type\":\"raster\","
				+ "\"source\":" + quote(OVERLAY_ID) + ","
				+ "\"maxzoom\":" + number(OVERLAY_HIDDEN_ZOOM) + ","
				+ "\"paint\":{\"raster-opacity\":[\"interpolate\",[\"linear\"],[\"zoom\"],"
				+ number(OVERLAY_FADE_FROM_ZOOM) + ",1,"
				+ number(OVERLAY_HIDDEN_ZOOM) + ",0]}}"
				+ "]}";
	}

	private static String source(String tileUrl, int maxZoom, String attribution) {
		return "{\"type\":\"raster\","
				+ "\"tiles\":[" + quote(tileUrl) + "],"
				+ "\"tileSize\":" + TILE_SIZE + ","
				+ "\"maxzoom\":" + maxZoom + ","
				+ "\"attribution\":" + quote(attribution) + "}";
	}

	private static String quote(String text) {
		return "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
	}

	// Whole numbers without the ".0" of a float.
	private static String number(float value) {
		return value == Math.rint(value) ? String.valueOf((long) value) : String.valueOf(value);
	}
}
