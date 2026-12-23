package com.climbtheworld.app.map.style;

/**
 * The satellite imagery drawn as the ground of a base map, for
 * {@link MapStyleDefinition.Ground#SATELLITE}: the Sentinel-2 cloudless mosaic of EOX, from the
 * tiles of <a href="https://maps.eox.at">EOX::Maps</a>. Free to use with its attribution; the
 * mosaic of this year is under CC BY-NC-SA 4.0, so for non-commercial use only.
 */
public final class SatelliteImagery {
	// The year of the mosaic: the latest EOX serves.
	public static final int YEAR = 2025;
	// EOX names the tiles by row, then column: {z}/{y}/{x}.
	public static final String TILE_URL = "https://tiles.maps.eox.at/wmts/1.0.0/s2cloudless-"
			+ YEAR + "_3857/default/g/{z}/{y}/{x}.jpg";
	// As EOX asks for it. MapLibre lists the links of an attribution, each by its own text, so
	// all of it is inside the link.
	public static final String ATTRIBUTION = "<a href='https://s2maps.eu'>Sentinel-2 cloudless "
			+ "by EOX IT Services GmbH (Contains modified Copernicus Sentinel data " + YEAR
			+ ")</a>";
	public static final int TILE_SIZE = 256;
	// The imagery has a pixel for every 10 m, which these tiles show in full: EOX serves finer
	// ones, but only scaled up from them, so the map does the scaling and fetches less.
	public static final int MAX_ZOOM = 14;

	private SatelliteImagery() {
	}
}
