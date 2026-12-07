package com.climbtheworld.app.map.style;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;

/**
 * The slope colours, worked out as MapLibre (13.8.0) draws them: the terrain's slope as its
 * hillshade_prepare shader prepares it, then the "basic" hillshade of each band's layer lit by
 * {@link SlopeShading#LIGHT_ALTITUDE_DEGREES}, the flattest band on top, over the ground of
 * {@link SlopeShading#GROUND_COLOR}.
 */
public class SlopeShadingTest {
	// MapLibre's default light direction, which a light straight above should not depend on.
	private static final double LIGHT_DIRECTION_DEGREES = 335;
	private static final List<SlopeShading.Band> BANDS = SlopeShading.BANDS;
	// The index of the ground in what shares() returns.
	private static final int GROUND = BANDS.size();

	@Test
	public void bandsGoUpTheTintsOfTheColourReliefAsTheSlopeGrows() {
		assertTrue(BANDS.size() >= 2);
		for (int i = 0; i < BANDS.size(); i++) {
			SlopeShading.Band band = BANDS.get(i);
			assertEquals(ColorReliefShading.colorAt(band.tintElevationMeters), band.color);
			if (i > 0) {
				SlopeShading.Band flatter = BANDS.get(i - 1);
				assertTrue("band " + i, band.fadedOutDegrees > flatter.fadedOutDegrees);
				assertTrue("band " + i,
						band.tintElevationMeters > flatter.tintElevationMeters);
			}
		}
		// The cliffs, steeper than every band, in the colour of a tint higher up still.
		assertEquals(ColorReliefShading.colorAt(4250), SlopeShading.GROUND_COLOR);
		assertTrue(4250 > BANDS.get(BANDS.size() - 1).tintElevationMeters);
	}

	@Test
	public void bandsAreTheElevationTintsFromYellowGreenToGrey() {
		String[] colors = {"#c8e878", "#eee8a0", "#dcac5f", "#c8864a", "#b06a45", "#9c7f70"};
		double[] fadedOut = {41, 46, 52, 60, 69, 80};
		assertEquals(colors.length, BANDS.size());
		for (int i = 0; i < colors.length; i++) {
			assertEquals(colors[i], BANDS.get(i).color);
			assertEquals(fadedOut[i], BANDS.get(i).fadedOutDegrees, 0);
		}
		assertEquals("#d8d4cc", SlopeShading.GROUND_COLOR);
		assertEquals("rgba(0,0,0,0)", SlopeShading.CLEAR);
	}

	@Test
	public void noBandFadesOutFlatterThanTheExaggerationCapAllows() {
		assertEquals(40.89, SlopeShading.FLATTEST_FADE_OUT_DEGREES, 0.01);
		assertTrue(BANDS.get(0).fadedOutDegrees >= SlopeShading.FLATTEST_FADE_OUT_DEGREES);
		assertTrue(BANDS.get(BANDS.size() - 1).fadedOutDegrees < 90);
	}

	@Test
	public void exaggerationUndoesTheBoostOfMapLibreFromZoom12() {
		SlopeShading.Band flattest = BANDS.get(0);
		assertEquals(0.534, flattest.exaggeration(12), 0.001);
		assertEquals(0.657, flattest.exaggeration(13), 0.001);
		assertEquals(0.809, flattest.exaggeration(14), 0.001);
		assertEquals(0.996, flattest.exaggeration(15), 0.001);
		assertEquals(flattest.exaggeration(15), flattest.exaggeration(17), 0);
	}

	@Test
	public void exaggerationIsHeldBelowZoom12() {
		for (SlopeShading.Band band : BANDS) {
			for (int zoom = 0; zoom < SlopeShading.HELD_BELOW_ZOOM; zoom++) {
				assertEquals(band.exaggeration(SlopeShading.HELD_BELOW_ZOOM),
						band.exaggeration(zoom), 0);
			}
		}
	}

	@Test
	public void exaggerationNeverExceedsTheStyleSpecCapNorDecreases() {
		// The style spec caps hillshade-exaggeration at 1.
		assertTrue(SlopeShading.MAX_EXAGGERATION <= 1);
		for (SlopeShading.Band band : BANDS) {
			float previous = 0;
			for (int zoom = 0; zoom <= 22; zoom++) {
				float exaggeration = band.exaggeration(zoom);
				String where = band.fadedOutDegrees + "°, zoom " + zoom;
				assertTrue(where, exaggeration > 0);
				assertTrue(where, exaggeration <= SlopeShading.MAX_EXAGGERATION);
				assertTrue(where, exaggeration >= previous);
				previous = exaggeration;
			}
		}
	}

	@Test
	public void exaggerationStepsWhereMapLibreTakesTheNextTiles() {
		// MapLibre takes the terrain tiles of the rounded zoom.
		assertEquals(12.5f, SlopeShading.firstMapZoom(13), 0);
		assertEquals(14.5f, SlopeShading.firstMapZoom(SlopeShading.UNBOOSTED_ZOOM), 0);
	}

	@Test
	public void preparedSlopeIsBoostedBelowZoom15AsMapLibreDoes() {
		assertEquals(Math.pow(2, 0.9), SlopeShading.preparedSlopeBoost(12), 1e-12);
		assertEquals(Math.pow(2, 0.3), SlopeShading.preparedSlopeBoost(14), 1e-12);
		assertEquals(Math.pow(2, 13 * 0.35), SlopeShading.preparedSlopeBoost(2), 1e-12);
		assertEquals(Math.pow(2, 14 * 0.4), SlopeShading.preparedSlopeBoost(1), 1e-12);
		assertEquals(1, SlopeShading.preparedSlopeBoost(15), 0);
		assertEquals(1, SlopeShading.preparedSlopeBoost(17), 0);
	}

	@Test
	public void eachBandFadesOutAtItsSlopeFromZoom12() {
		for (SlopeShading.Band band : BANDS) {
			for (int zoom = SlopeShading.HELD_BELOW_ZOOM; zoom <= 17; zoom++) {
				String where = band.fadedOutDegrees + "°, zoom " + zoom;
				// Where MapLibre's cap on the prepared slope lets it.
				if (SlopeShading.preparedSlopeBoost(zoom)
						* Math.tan(Math.toRadians(band.fadedOutDegrees)) > 4) {
					continue;
				}
				assertEquals(where, 0, opacity(band, band.fadedOutDegrees, 0, zoom), 1e-4);
				assertTrue(where, opacity(band, band.fadedOutDegrees - 1, 0, zoom) > 0);
			}
		}
	}

	@Test
	public void flatGroundIsTheFlattestBandsColour() {
		for (int zoom = 1; zoom <= 22; zoom++) {
			assertEquals("zoom " + zoom, 1, shares(0, 0, zoom)[0], 1e-9);
		}
	}

	@Test
	public void eachColourShowsMostOnItsOwnSlopesTheSameFromZoom12() {
		// The colour showing most, from the flat ground on: a band from the slope given.
		int[] from = {0, 31, 35, 39, 46, 55, 71};
		for (int zoom = SlopeShading.HELD_BELOW_ZOOM; zoom <= 17; zoom++) {
			for (int slope = 0; slope < 90; slope++) {
				int expected = 0;
				while (expected + 1 < from.length && slope >= from[expected + 1]) {
					expected++;
				}
				// Below zoom 14, MapLibre's cap on the prepared slope leaves the cliffs half in
				// the steepest band's colour.
				if (expected == GROUND && zoom < 14) {
					expected = GROUND - 1;
				}
				assertEquals("zoom " + zoom + ", slope " + slope, expected,
						mostShown(shares(slope, 0, zoom)));
			}
		}
	}

	@Test
	public void coloursOnlyGoUpTheBandsAsTheSlopeGrows() {
		for (int zoom = 8; zoom <= 17; zoom++) {
			int previous = 0;
			for (int slope = 0; slope < 90; slope++) {
				int shown = mostShown(shares(slope, 0, zoom));
				assertTrue("zoom " + zoom + ", slope " + slope, shown >= previous);
				previous = shown;
			}
		}
	}

	@Test
	public void zoomedOutWholeMountainsidesTakeTheColoursOfSteepGround() {
		// Held below zoom 12: a 30° mountainside is orange-brown at zoom 10, yellow-green from
		// zoom 12.
		assertEquals(0, mostShown(shares(30, 0, 12)));
		assertEquals(3, mostShown(shares(30, 0, 10)));
	}

	@Test
	public void slopeAloneMattersWhicheverWayTheGroundFaces() {
		// Up to where MapLibre caps the prepared slope, which it does along x and y.
		for (int zoom = 12; zoom <= 17; zoom++) {
			for (int slope = 5; slope <= 60; slope += 5) {
				double[] facingEast = shares(slope, 0, zoom);
				for (int facing = 15; facing < 360; facing += 15) {
					double[] facingElsewhere = shares(slope, facing, zoom);
					for (int i = 0; i < facingEast.length; i++) {
						assertEquals("zoom " + zoom + ", slope " + slope + ", facing " + facing,
								facingEast[i], facingElsewhere[i], 1e-6);
					}
				}
			}
		}
	}

	@Test
	public void reliefOverTheSlopesIsSubtlerThanOverLiberty() {
		assertTrue(SlopeShading.RELIEF_WORLD_EXAGGERATION <= TerrainShading.WORLD_EXAGGERATION);
		assertTrue(SlopeShading.RELIEF_EXAGGERATION <= TerrainShading.EXAGGERATION);
		assertTrue(SlopeShading.RELIEF_WORLD_EXAGGERATION >= SlopeShading.RELIEF_EXAGGERATION);
		assertTrue(SlopeShading.RELIEF_EXAGGERATION > 0);
	}

	/**
	 * @return the share of each band's colour in the colour of ground of the given slope, facing
	 * the given way, on terrain tiles of the given zoom, in the order of the bands, then that of
	 * the ground's colour: together 1
	 */
	private static double[] shares(double slopeDegrees, double facingDegrees, int tileZoom) {
		double[] shares = new double[BANDS.size() + 1];
		// What the layers drawn over a layer leave of it, from the flattest band's, on top.
		double left = 1;
		for (int i = 0; i < BANDS.size(); i++) {
			double opacity = opacity(BANDS.get(i), slopeDegrees, facingDegrees, tileZoom);
			shares[i] = left * opacity;
			left *= 1 - opacity;
		}
		shares[GROUND] = left;
		return shares;
	}

	/**
	 * @return the opacity of a band's layer over ground of the given slope, facing the given way,
	 * on terrain tiles of the given zoom
	 */
	private static double opacity(SlopeShading.Band band, double slopeDegrees,
			double facingDegrees, int tileZoom) {
		// hillshade_prepare: the slope's tangent along x and y, boosted below zoom 15, each
		// capped at 4 as the texture holding them keeps d / 8 + 0.5 between 0 and 1.
		double tangent = SlopeShading.preparedSlopeBoost(tileZoom)
				* Math.tan(Math.toRadians(slopeDegrees));
		double derivX = clamp(tangent * Math.cos(Math.toRadians(facingDegrees)), -4, 4);
		double derivY = clamp(tangent * Math.sin(Math.toRadians(facingDegrees)), -4, 4);

		// hillshade, basic_hillshade.
		double exaggeration = band.exaggeration(tileZoom);
		derivX *= exaggeration * 2;
		derivY *= exaggeration * 2;
		double azimuth = Math.toRadians(LIGHT_DIRECTION_DEGREES) + Math.PI;
		// In single precision, as the shader has it.
		double altitude = (float) Math.toRadians(SlopeShading.LIGHT_ALTITUDE_DEGREES);
		double cosAltitude = (float) Math.cos(altitude);
		double sinAltitude = (float) Math.sin(altitude);
		double cang = (sinAltitude - (derivY * Math.cos(azimuth) * cosAltitude
				- derivX * Math.sin(azimuth) * cosAltitude))
				/ Math.sqrt(1 + derivX * derivX + derivY * derivY);
		double shade = clamp(cang, 0, 1);
		// The highlight, the band's colour, fading out; the shadow is clear.
		return shade > 0.5 ? 2 * shade - 1 : 0;
	}

	/**
	 * @return the index of the largest share
	 */
	private static int mostShown(double[] shares) {
		int most = 0;
		for (int i = 1; i < shares.length; i++) {
			if (shares[i] > shares[most]) {
				most = i;
			}
		}
		return most;
	}

	private static double clamp(double value, double min, double max) {
		return Math.max(min, Math.min(max, value));
	}
}
