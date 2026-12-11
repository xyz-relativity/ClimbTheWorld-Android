package com.climbtheworld.app.augmentedreality;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.climbtheworld.app.utils.GeoUtils;

import org.junit.Test;

public class CameraGlideTest {
	private static final double LATITUDE = 45.52;
	private static final double LONGITUDE = -73.535;
	private static final double METERS_PER_DEGREE = GeoUtils.EARTH_RADIUS_M * Math.PI / 180;
	private static final long FRAME_MS = 16;

	private final CameraGlide glide = new CameraGlide();
	// Where the camera is, as whoever draws moves it.
	private double latitude = LATITUDE;
	private double longitude = LONGITUDE;

	private static double north(double meters) {
		return LATITUDE + meters / METERS_PER_DEGREE;
	}

	private double metersNorth() {
		return (latitude - LATITUDE) * METERS_PER_DEGREE;
	}

	private void fix(double metersNorth, long nowMillis) {
		glide.moveTo(latitude, longitude, north(metersNorth), LONGITUDE, nowMillis);
	}

	private void frame(long nowMillis) {
		glide.advance(nowMillis);
		latitude = glide.getLatitude();
		longitude = glide.getLongitude();
	}

	@Test
	public void theFirstFixIsGoneToInAQuarterOfASecond() {
		fix(4, 1000);
		assertTrue(glide.isMoving());
		frame(1000);
		assertEquals(0, metersNorth(), 1e-6);
		frame(1000 + CameraGlide.MIN_DURATION_MS / 2);
		assertEquals(2, metersNorth(), 1e-6);
		assertTrue(glide.isMoving());

		frame(1000 + CameraGlide.MIN_DURATION_MS);
		assertEquals(north(4), latitude, 0);
		assertEquals(LONGITUDE, longitude, 0);
		assertFalse(glide.isMoving());
	}

	@Test
	public void drivingTheCameraNeverStopsNorHops() {
		// 15 meters a second, a fix a second, each a little early or late.
		long[] fixTimes = {0, 1000, 2030, 2990, 4020, 5000, 6020, 6990, 8000, 9000, 10000};
		int nextFix = 0;
		double slowest = Double.POSITIVE_INFINITY;
		double fastest = 0;
		for (long now = 0; now <= 10000; now += FRAME_MS) {
			while (nextFix < fixTimes.length && fixTimes[nextFix] <= now) {
				fix(15.0 * fixTimes[nextFix] / 1000, fixTimes[nextFix]);
				nextFix++;
			}
			double before = metersNorth();
			frame(now);
			// Once on its way: the first second, it has only the first fix to go to.
			if (now > 2500) {
				double speed = (metersNorth() - before) * 1000 / FRAME_MS;
				slowest = Math.min(slowest, speed);
				fastest = Math.max(fastest, speed);
			}
		}

		assertTrue("Never stops: " + slowest + " m/s at the slowest", slowest > 12);
		assertTrue("Never hops: " + fastest + " m/s at the fastest", fastest < 18);
		// About a fix behind.
		assertEquals(150 - 15 * 1.1, metersNorth(), 3);
	}

	@Test
	public void aFixComingWhileOnTheWayIsGoneToFromWhereTheCameraIsByThen() {
		fix(0, 0);
		frame(0);
		// A second after the one before: 1.1 seconds to it.
		fix(11, 1000);
		frame(1392);
		// Told 8 ms after the last frame, which the camera went on for.
		fix(22, 1400);
		frame(1400);
		assertEquals(4, metersNorth(), 1e-6);
		frame(3000);
		assertEquals(north(22), latitude, 0);
	}

	@Test
	public void aFixToldAgainChangesNothing() {
		fix(0, 0);
		frame(0);
		fix(10, 1000);
		frame(1500);
		double halfWay = metersNorth();
		assertTrue(halfWay > 4 && halfWay < 6);

		// Told again on another provider's report, as several times a second.
		fix(10, 1600);
		fix(10, 1700);
		frame(1700);
		assertEquals("Still on its way at the same pace", halfWay * 700 / 500, metersNorth(), 1e-6);
		frame(3000);
		assertFalse(glide.isMoving());

		fix(10, 3100);
		assertFalse("There already", glide.isMoving());
	}

	@Test
	public void fixesFarApartInTimeAreGoneToInTwoSeconds() {
		fix(0, 0);
		frame(0);
		// The phone stood still for a minute.
		fix(3, 60_000);
		frame(60_000 + CameraGlide.MAX_DURATION_MS / 2);
		assertEquals(1.5, metersNorth(), 1e-6);
		frame(60_000 + CameraGlide.MAX_DURATION_MS);
		assertFalse(glide.isMoving());
		assertEquals(north(3), latitude, 0);
	}

	@Test
	public void aFixFarAwayIsGoneToAtOnce() {
		fix(0, 0);
		frame(0);
		fix(2 * CameraGlide.MAX_DISTANCE_METERS, 1000);
		assertTrue(glide.isMoving());
		frame(1000);
		assertEquals(north(2 * CameraGlide.MAX_DISTANCE_METERS), latitude, 0);
		assertFalse(glide.isMoving());
	}

	@Test
	public void afterAResetTheNextFixIsGoneToAsTheFirst() {
		fix(0, 0);
		frame(0);
		fix(10, 1000);
		frame(1500);
		glide.reset();
		assertFalse(glide.isMoving());
		// Something else moved the camera in between.
		latitude = north(20);

		// The fix in use told again: the camera goes back to it.
		fix(10, 5000);
		assertTrue(glide.isMoving());
		frame(5000 + CameraGlide.MIN_DURATION_MS / 2);
		assertEquals(15, metersNorth(), 1e-6);
		frame(5000 + CameraGlide.MIN_DURATION_MS);
		assertEquals(north(10), latitude, 0);
	}
}
