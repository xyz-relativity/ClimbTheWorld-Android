package com.climbtheworld.app.map.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class MapCacheSizeTest {
	@Test
	public void theDefaultIsOneOfTheSteps() {
		assertEquals(MapCacheSize.DEFAULT_MB,
				MapCacheSize.sizeAt(MapCacheSize.stepOf(MapCacheSize.DEFAULT_MB)));
	}

	@Test
	public void theStepsGoFromTheSmallestToTheLargestSize() {
		assertEquals(MapCacheSize.MIN_MB, MapCacheSize.sizeAt(0));
		assertEquals(MapCacheSize.MAX_MB, MapCacheSize.sizeAt(MapCacheSize.maxStep()));
		for (int step = 1; step <= MapCacheSize.maxStep(); step++) {
			assertTrue(MapCacheSize.sizeAt(step) > MapCacheSize.sizeAt(step - 1));
		}
	}

	@Test
	public void eachStepIsFoundBack() {
		for (int step = 0; step <= MapCacheSize.maxStep(); step++) {
			assertEquals(step, MapCacheSize.stepOf(MapCacheSize.sizeAt(step)));
		}
	}

	@Test
	public void aSizeBetweenStepsTakesTheClosest() {
		// The 300 MB of before the setting.
		assertEquals(250, MapCacheSize.sizeAt(MapCacheSize.stepOf(300)));
		assertEquals(MapCacheSize.MIN_MB, MapCacheSize.sizeAt(MapCacheSize.stepOf(1)));
		assertEquals(MapCacheSize.MAX_MB,
				MapCacheSize.sizeAt(MapCacheSize.stepOf(Integer.MAX_VALUE / 2)));
	}

	@Test
	public void aStepOutOfTheSliderIsClamped() {
		assertEquals(MapCacheSize.MIN_MB, MapCacheSize.sizeAt(-1));
		assertEquals(MapCacheSize.MAX_MB, MapCacheSize.sizeAt(MapCacheSize.maxStep() + 1));
	}

	@Test
	public void sizesAreInMegabytesOf1024Kilobytes() {
		assertEquals(300L * 1024L * 1024L, MapCacheSize.bytes(300));
		assertEquals(10L * 1024L * 1024L * 1024L, MapCacheSize.bytes(10 * MapCacheSize.MB_PER_GB));
	}

	@Test
	public void wholeGigabytesReadInGigabytes() {
		assertTrue(MapCacheSize.inGigabytes(MapCacheSize.MB_PER_GB));
		assertTrue(MapCacheSize.inGigabytes(10 * MapCacheSize.MB_PER_GB));
		assertFalse(MapCacheSize.inGigabytes(500));
		assertFalse(MapCacheSize.inGigabytes(1536));
	}
}
