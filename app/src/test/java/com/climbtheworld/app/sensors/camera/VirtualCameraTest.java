package com.climbtheworld.app.sensors.camera;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.climbtheworld.app.configs.Configs;
import com.climbtheworld.app.utils.Globals;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public class VirtualCameraTest {
	private static final float MADE_UP_LATITUDE =
			(float) Configs.ConfigKey.virtualCameraDegLat.defaultVal;
	private static final float MADE_UP_LONGITUDE =
			(float) Configs.ConfigKey.virtualCameraDegLon.defaultVal;

	@Test
	public void theDefaultOfTheSettingsIsNoRealPosition() {
		assertFalse(VirtualCamera.isRealPosition(MADE_UP_LATITUDE, MADE_UP_LONGITUDE));
		// As a double that the settings' float was rounded from.
		assertFalse(VirtualCamera.isRealPosition(45.35384, 24.63507));
	}

	@Test
	public void theCameraStartsWithNoRealPosition() {
		// Globals has the default of the settings written out again, see Globals.virtualCamera.
		VirtualCamera camera = Globals.virtualCamera;
		assertFalse(VirtualCamera.isRealPosition(camera.decimalLatitude, camera.decimalLongitude));
	}

	@Test
	public void anyOtherPositionIsReal() {
		assertTrue(VirtualCamera.isRealPosition(46.2259683, -73.7403424));
		assertTrue(VirtualCamera.isRealPosition(0, 0));
		// On the same parallel or meridian as the default, or right next to it.
		assertTrue(VirtualCamera.isRealPosition(MADE_UP_LATITUDE, -73.7403424));
		assertTrue(VirtualCamera.isRealPosition(46.2259683, MADE_UP_LONGITUDE));
		assertTrue(VirtualCamera.isRealPosition(MADE_UP_LATITUDE + 0.0001, MADE_UP_LONGITUDE));
	}
}
