package com.climbtheworld.app.map.style;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SatelliteImageryTest {
	@Test
	public void theTilesAreNamedByRowThenColumnAsEoxServesThem() {
		String url = SatelliteImagery.TILE_URL;
		assertTrue(url, url.startsWith("https://tiles.maps.eox.at/wmts/1.0.0/s2cloudless-"));
		assertTrue(url, url.endsWith("_3857/default/g/{z}/{y}/{x}.jpg"));
	}

	@Test
	public void theImageryIsCreditedForTheYearOfItsTiles() {
		String year = String.valueOf(SatelliteImagery.YEAR);
		assertTrue(SatelliteImagery.TILE_URL.contains("s2cloudless-" + year + "_3857"));
		assertTrue(SatelliteImagery.ATTRIBUTION.contains(
				"Contains modified Copernicus Sentinel data " + year));
		assertTrue(SatelliteImagery.ATTRIBUTION.contains("https://s2maps.eu"));
		assertTrue(SatelliteImagery.ATTRIBUTION.contains("EOX IT Services GmbH"));
	}

	@Test
	public void theCreditIsInsideALinkAsMapLibreListsOnlyTheLinks() {
		String outsideLinks =
				SatelliteImagery.ATTRIBUTION.replaceAll("<a href='[^']*'>[^<]*</a>", "");
		assertEquals("", outsideLinks.trim());
	}

	@Test
	public void theMapFetchesNoTileFinerThanTheImagery() {
		// Sentinel-2 has a pixel for every 10 m: about that of a 256 pixel tile of zoom 14 at
		// the equator, 40075 km around.
		double metersPerPixel =
				40075016.686 / (SatelliteImagery.TILE_SIZE * Math.pow(2, SatelliteImagery.MAX_ZOOM));
		assertEquals(10, metersPerPixel, 1);
	}
}
