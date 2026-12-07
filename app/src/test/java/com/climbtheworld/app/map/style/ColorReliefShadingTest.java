package com.climbtheworld.app.map.style;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ColorReliefShadingTest {
	private static final Pattern HEX = Pattern.compile("#[0-9a-f]{6}");
	private static final Pattern RGBA =
			Pattern.compile("rgba\\((\\d{1,3}),(\\d{1,3}),(\\d{1,3}),([01](?:\\.\\d+)?)\\)");

	@Test
	public void tintsRiseStrictlyFromSeaLevel() {
		List<ColorReliefShading.Tint> tints = ColorReliefShading.TINTS;
		assertTrue(tints.size() >= 2);
		assertEquals(0, tints.get(0).elevationMeters);
		for (int i = 1; i < tints.size(); i++) {
			assertTrue("tint " + i,
					tints.get(i).elevationMeters > tints.get(i - 1).elevationMeters);
		}
	}

	@Test
	public void tintsAreValidColoursOpaqueAboveSeaLevel() {
		List<ColorReliefShading.Tint> tints = ColorReliefShading.TINTS;
		// At sea level and below, the ground under the tints shows.
		assertEquals(0, alpha(tints.get(0).color), 0);
		for (int i = 1; i < tints.size(); i++) {
			assertEquals(tints.get(i).color, 1, alpha(tints.get(i).color), 0);
		}
	}

	@Test
	public void tintsAreThoseOfMapLibresTerrainDemo() {
		// TerrainActivity of maplibre-native#4190, the "3D Terrain" screen of its test app.
		List<Integer> elevations =
				Arrays.asList(0, 250, 750, 1250, 1750, 2250, 2750, 3250, 3750, 4250, 4478);
		List<String> colors = Arrays.asList("rgba(0,0,0,0)", "#aee0a0", "#c8e878", "#eee8a0",
				"#e8cf7a", "#dcac5f", "#c8864a", "#b06a45", "#9c7f70", "#d8d4cc", "#ffffff");
		List<ColorReliefShading.Tint> tints = ColorReliefShading.TINTS;
		assertEquals(elevations.size(), tints.size());
		for (int i = 0; i < tints.size(); i++) {
			assertEquals((int) elevations.get(i), tints.get(i).elevationMeters);
			assertEquals(colors.get(i), tints.get(i).color);
		}
		assertEquals("#d8e4ec", ColorReliefShading.GROUND_COLOR);
	}

	@Test
	public void colorAtGivesTheTintAtThatElevation() {
		for (ColorReliefShading.Tint tint : ColorReliefShading.TINTS) {
			assertEquals(tint.color, ColorReliefShading.colorAt(tint.elevationMeters));
		}
	}

	@Test(expected = IllegalArgumentException.class)
	public void colorAtRefusesAnElevationOfNoTint() {
		ColorReliefShading.colorAt(1000);
	}

	@Test
	public void groundIsAnOpaqueColour() {
		assertEquals(1, alpha(ColorReliefShading.GROUND_COLOR), 0);
	}

	@Test
	public void reliefIsTheSubtleOneOfTheDemo() {
		assertEquals(0.3f, ColorReliefShading.RELIEF_EXAGGERATION, 0);
		// The style spec caps hillshade-exaggeration at 1.
		assertTrue(ColorReliefShading.RELIEF_EXAGGERATION > 0
				&& ColorReliefShading.RELIEF_EXAGGERATION <= 1);
		assertEquals(1, alpha(ColorReliefShading.RELIEF_SHADOW_COLOR), 0);
		assertEquals(1, alpha(ColorReliefShading.RELIEF_HIGHLIGHT_COLOR), 0);
		assertEquals(0xff, ColorReliefShading.RELIEF_ACCENT_COLOR >>> 24);
		assertTrue(ColorReliefShading.RELIEF_LIT_FROM_THE_MAP);
	}

	/**
	 * @return the alpha of a "#rrggbb" or "rgba(r,g,b,a)" colour, failing on anything else
	 */
	static double alpha(String color) {
		if (HEX.matcher(color).matches()) {
			return 1;
		}
		Matcher rgba = RGBA.matcher(color);
		assertTrue(color, rgba.matches());
		for (int channel = 1; channel <= 3; channel++) {
			assertTrue(color, Integer.parseInt(rgba.group(channel)) <= 255);
		}
		double alpha = Double.parseDouble(rgba.group(4));
		assertTrue(color, alpha <= 1);
		return alpha;
	}
}
