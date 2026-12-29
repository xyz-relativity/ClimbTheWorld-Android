package com.climbtheworld.app.map.terrain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;

public class SlopeHeatMapTest {
	private static final List<SlopeOverlayLook.Stop> STOPS = SlopeOverlayLook.HEAT;

	private static int alpha(int argb) {
		return argb >>> 24;
	}

	private static double luminance(int argb) {
		return 0.299 * ((argb >> 16) & 0xff) + 0.587 * ((argb >> 8) & 0xff) + 0.114 * (argb & 0xff);
	}

	@Test
	public void eachStopHasItsColour() {
		for (SlopeOverlayLook.Stop stop : STOPS) {
			assertEquals(stop.degrees + "°", stop.argb, SlopeHeatMap.color(stop.degrees));
		}
	}

	@Test
	public void coloursAreMixedBetweenTheStops() {
		// Halfway from 0xffe1b17d at 22° to 0xffe07e54 at 32°.
		assertEquals(0xffe19869, SlopeHeatMap.color(27));
		// Fading in from flat ground.
		int fading = SlopeHeatMap.color(7.5f);
		assertEquals(0x80, alpha(fading));
		assertEquals(0xe0ca98, fading & 0xffffff);
	}

	@Test
	public void flatGroundIsClearAndSteeperGroundDarker() {
		assertEquals(0, alpha(SlopeHeatMap.color(0)));
		assertEquals(0, alpha(SlopeHeatMap.color(2)));
		assertEquals(SlopeHeatMap.color(88), SlopeHeatMap.color(90));
		for (int i = 1; i < STOPS.size(); i++) {
			assertTrue(STOPS.get(i).degrees > STOPS.get(i - 1).degrees);
			assertTrue(luminance(STOPS.get(i).argb) <= luminance(STOPS.get(i - 1).argb));
			assertTrue(i == 0 || alpha(STOPS.get(i).argb) == 0xff);
		}
	}

	@Test
	public void groundNotKnownIsClear() {
		assertEquals(0, SlopeHeatMap.color(Float.NaN));
	}

	@Test
	public void everyPixelOfTheTileHasTheColourOfItsSlope() {
		SlopeGrid slopes = TestGround.slopes(TestGround.hills(), 0, 0);
		int[] colors = SlopeHeatMap.colors(slopes);
		assertEquals(512 * 512, colors.length);
		for (int y = 0; y < 512; y += 73) {
			for (int x = 0; x < 512; x += 73) {
				assertEquals(SlopeHeatMap.color(slopes.slope(x, y)), colors[y * 512 + x]);
			}
		}
	}
}
