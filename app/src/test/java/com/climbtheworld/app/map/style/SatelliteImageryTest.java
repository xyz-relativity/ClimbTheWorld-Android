package com.climbtheworld.app.map.style;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public class SatelliteImageryTest {
	@Test
	public void theStyleDrawsTheOverlayOverTheImageryOverTheGround() throws Exception {
		JSONArray layers = new JSONObject(SatelliteImagery.styleJson()).getJSONArray("layers");
		assertEquals(3, layers.length());
		assertEquals("background", layers.getJSONObject(0).getString("type"));
		assertEquals(SatelliteImagery.GROUND_COLOR, layers.getJSONObject(0)
				.getJSONObject("paint").getString("background-color"));
		assertEquals("raster", layers.getJSONObject(1).getString("type"));
		assertEquals(SatelliteImagery.IMAGERY_ID, layers.getJSONObject(1).getString("source"));
		assertEquals("raster", layers.getJSONObject(2).getString("type"));
		assertEquals(SatelliteImagery.OVERLAY_ID, layers.getJSONObject(2).getString("source"));
	}

	@Test
	public void theStyleIsOfTheVersionMapLibreReads() throws Exception {
		assertEquals(8, new JSONObject(SatelliteImagery.styleJson()).getInt("version"));
	}

	@Test
	public void bothSourcesAreRasterTilesWithTheirAttribution() throws Exception {
		JSONObject sources = new JSONObject(SatelliteImagery.styleJson()).getJSONObject("sources");
		assertEquals(2, sources.length());
		assertSource(sources.getJSONObject(SatelliteImagery.IMAGERY_ID),
				SatelliteImagery.IMAGERY_TILE_URL, SatelliteImagery.IMAGERY_MAX_ZOOM,
				SatelliteImagery.IMAGERY_ATTRIBUTION);
		assertSource(sources.getJSONObject(SatelliteImagery.OVERLAY_ID),
				SatelliteImagery.OVERLAY_TILE_URL, SatelliteImagery.OVERLAY_MAX_ZOOM,
				SatelliteImagery.OVERLAY_ATTRIBUTION);
	}

	private static void assertSource(JSONObject source, String tileUrl, int maxZoom,
			String attribution) throws Exception {
		assertEquals("raster", source.getString("type"));
		assertEquals(1, source.getJSONArray("tiles").length());
		assertEquals(tileUrl, source.getJSONArray("tiles").getString(0));
		assertEquals(SatelliteImagery.TILE_SIZE, source.getInt("tileSize"));
		assertEquals(maxZoom, source.getInt("maxzoom"));
		assertEquals(attribution, source.getString("attribution"));
	}

	@Test
	public void theTilesAreNamedByRowThenColumnAsEoxServesThem() {
		for (String url : new String[]{SatelliteImagery.IMAGERY_TILE_URL,
				SatelliteImagery.OVERLAY_TILE_URL}) {
			assertTrue(url, url.startsWith("https://tiles.maps.eox.at/wmts/1.0.0/"));
			assertTrue(url, url.contains("_3857/default/g/{z}/{y}/{x}."));
		}
	}

	@Test
	public void theImageryIsCreditedForTheYearOfItsTiles() {
		String year = String.valueOf(SatelliteImagery.IMAGERY_YEAR);
		assertTrue(SatelliteImagery.IMAGERY_TILE_URL.contains("s2cloudless-" + year + "_3857"));
		assertTrue(SatelliteImagery.IMAGERY_ATTRIBUTION.contains(
				"Contains modified Copernicus Sentinel data " + year));
		assertTrue(SatelliteImagery.IMAGERY_ATTRIBUTION.contains("https://s2maps.eu"));
		assertTrue(SatelliteImagery.IMAGERY_ATTRIBUTION.contains("EOX IT Services GmbH"));
	}

	@Test
	public void theOverlayIsCreditedToOpenStreetMapAndEox() {
		String attribution = SatelliteImagery.OVERLAY_ATTRIBUTION;
		assertTrue(attribution.contains("https://www.openstreetmap.org/copyright"));
		assertTrue(attribution.contains("OpenStreetMap contributors"));
		assertTrue(attribution.contains("https://maps.eox.at/#data"));
		assertTrue(attribution.contains("https://eox.at"));
	}

	@Test
	public void everyCreditIsInsideALinkAsMapLibreListsOnlyTheLinks() {
		for (String attribution : new String[]{SatelliteImagery.IMAGERY_ATTRIBUTION,
				SatelliteImagery.OVERLAY_ATTRIBUTION}) {
			String outsideLinks = attribution.replaceAll("<a href='[^']*'>[^<]*</a>", "");
			assertEquals(attribution, "", outsideLinks.trim());
		}
	}

	@Test
	public void theOverlayFadesOutOnceScaledUpFourTimes() throws Exception {
		// Tiles of 256 pixels show full size one map zoom under their own.
		float fullSizeZoom = SatelliteImagery.OVERLAY_MAX_ZOOM - 1;
		assertEquals(fullSizeZoom + 2, SatelliteImagery.OVERLAY_FADE_FROM_ZOOM, 0);
		assertTrue(SatelliteImagery.OVERLAY_HIDDEN_ZOOM > SatelliteImagery.OVERLAY_FADE_FROM_ZOOM);

		JSONObject overlay = new JSONObject(SatelliteImagery.styleJson()).getJSONArray("layers")
				.getJSONObject(2);
		assertEquals(SatelliteImagery.OVERLAY_HIDDEN_ZOOM, overlay.getDouble("maxzoom"), 0);
		JSONArray opacity = overlay.getJSONObject("paint").getJSONArray("raster-opacity");
		assertEquals("interpolate", opacity.getString(0));
		assertEquals("zoom", opacity.getJSONArray(2).getString(0));
		assertEquals(SatelliteImagery.OVERLAY_FADE_FROM_ZOOM, opacity.getDouble(3), 0);
		assertEquals(1, opacity.getDouble(4), 0);
		assertEquals(SatelliteImagery.OVERLAY_HIDDEN_ZOOM, opacity.getDouble(5), 0);
		assertEquals(0, opacity.getDouble(6), 0);
	}

	@Test
	public void theImageryStaysAtEveryZoom() throws Exception {
		JSONObject imagery = new JSONObject(SatelliteImagery.styleJson()).getJSONArray("layers")
				.getJSONObject(1);
		assertFalse(imagery.has("maxzoom"));
		assertFalse(imagery.has("minzoom"));
	}

	@Test
	public void theStyleHasTheFontsOfTheLabelsTheAppDraws() throws Exception {
		String glyphs = new JSONObject(SatelliteImagery.styleJson()).getString("glyphs");
		assertEquals(SatelliteImagery.GLYPHS_URL, glyphs);
		assertTrue(glyphs.contains("{fontstack}"));
		assertTrue(glyphs.contains("{range}"));
	}
}
