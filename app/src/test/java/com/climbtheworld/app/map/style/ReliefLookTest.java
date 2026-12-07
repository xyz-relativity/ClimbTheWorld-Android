package com.climbtheworld.app.map.style;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ReliefLookTest {
	@Test
	public void libertyKeepsItsRelief() {
		ReliefLook relief = MapStyleDefinition.Ground.BASE_MAP.getRelief();
		assertSame(ReliefLook.OVER_BASE_MAP, relief);
		assertEquals(TerrainShading.WORLD_EXAGGERATION, relief.worldExaggeration, 0);
		assertEquals(TerrainShading.EXAGGERATION, relief.regionExaggeration, 0);
		assertEquals(TerrainShading.SHADOW_COLOR, relief.shadowColor);
		assertEquals(TerrainShading.HIGHLIGHT_COLOR, relief.highlightColor);
		assertEquals(TerrainShading.ACCENT_COLOR, relief.accentColor);
		assertFalse(relief.litFromTheMap);
	}

	@Test
	public void slopesHaveTheirSubtleGreyRelief() {
		ReliefLook relief = MapStyleDefinition.Ground.SLOPES.getRelief();
		assertSame(ReliefLook.OVER_SLOPES, relief);
		assertEquals(SlopeShading.RELIEF_WORLD_EXAGGERATION, relief.worldExaggeration, 0);
		assertEquals(SlopeShading.RELIEF_EXAGGERATION, relief.regionExaggeration, 0);
		assertEquals(SlopeShading.RELIEF_SHADOW_COLOR, relief.shadowColor);
		assertEquals(SlopeShading.RELIEF_HIGHLIGHT_COLOR, relief.highlightColor);
		assertFalse(relief.litFromTheMap);
	}

	@Test
	public void colorReliefHasTheReliefOfTheDemo() {
		ReliefLook relief = MapStyleDefinition.Ground.COLOR_RELIEF.getRelief();
		assertSame(ReliefLook.OVER_COLOR_RELIEF, relief);
		// The same at every zoom.
		assertEquals(ColorReliefShading.RELIEF_EXAGGERATION, relief.worldExaggeration, 0);
		assertEquals(ColorReliefShading.RELIEF_EXAGGERATION, relief.regionExaggeration, 0);
		assertEquals(ColorReliefShading.RELIEF_SHADOW_COLOR, relief.shadowColor);
		assertEquals(ColorReliefShading.RELIEF_HIGHLIGHT_COLOR, relief.highlightColor);
		assertEquals(ColorReliefShading.RELIEF_ACCENT_COLOR, relief.accentColor);
		assertTrue(relief.litFromTheMap);
	}

	@Test
	public void everyReliefStaysUnderTheStyleSpecCap() {
		for (MapStyleDefinition.Ground ground : MapStyleDefinition.Ground.values()) {
			ReliefLook relief = ground.getRelief();
			// The style spec caps hillshade-exaggeration at 1.
			assertTrue(ground.name(), relief.worldExaggeration > 0
					&& relief.worldExaggeration <= 1);
			assertTrue(ground.name(), relief.regionExaggeration > 0
					&& relief.regionExaggeration <= relief.worldExaggeration);
			assertEquals(ground.name(), 1, ColorReliefShadingTest.alpha(relief.shadowColor), 0);
			assertEquals(ground.name(), 1,
					ColorReliefShadingTest.alpha(relief.highlightColor), 0);
		}
	}
}
