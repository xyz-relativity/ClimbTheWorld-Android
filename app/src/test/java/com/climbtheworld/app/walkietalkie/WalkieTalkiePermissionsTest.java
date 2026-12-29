package com.climbtheworld.app.walkietalkie;

import static org.junit.Assert.assertEquals;

import android.Manifest;

import com.climbtheworld.app.R;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

public class WalkieTalkiePermissionsTest {
	private static final int ANDROID_10 = 29;
	private static final int ANDROID_12L = 32;
	private static final int ANDROID_13 = 33;
	private static final int ANDROID_16 = 36;
	private static final int ANDROID_17 = 37;

	@Test
	public void wifiAwareNeedsLocationUpToAndroid12() {
		assertEquals(Manifest.permission.ACCESS_FINE_LOCATION,
				WalkieTalkiePermissions.wifiAware(ANDROID_10));
		assertEquals(Manifest.permission.ACCESS_FINE_LOCATION,
				WalkieTalkiePermissions.wifiAware(ANDROID_12L));
	}

	@Test
	public void wifiAwareNeedsNearbyDevicesFromAndroid13() {
		assertEquals(Manifest.permission.NEARBY_WIFI_DEVICES,
				WalkieTalkiePermissions.wifiAware(ANDROID_13));
		// The local network is for the voice: Wi-Fi Aware starts without it.
		assertEquals(Manifest.permission.NEARBY_WIFI_DEVICES,
				WalkieTalkiePermissions.wifiAware(ANDROID_17));
	}

	@Test
	public void buddiesNeedOnlyWifiAwareUpToAndroid16() {
		assertEquals(Collections.singletonList(Manifest.permission.ACCESS_FINE_LOCATION),
				WalkieTalkiePermissions.buddies(ANDROID_12L));
		assertEquals(Collections.singletonList(Manifest.permission.NEARBY_WIFI_DEVICES),
				WalkieTalkiePermissions.buddies(ANDROID_13));
		assertEquals(Collections.singletonList(Manifest.permission.NEARBY_WIFI_DEVICES),
				WalkieTalkiePermissions.buddies(ANDROID_16));
	}

	@Test
	public void buddiesNeedTheLocalNetworkTooFromAndroid17() {
		assertEquals(Arrays.asList(Manifest.permission.NEARBY_WIFI_DEVICES,
						Manifest.permission.ACCESS_LOCAL_NETWORK),
				WalkieTalkiePermissions.buddies(ANDROID_17));
	}

	@Test
	public void messageNamesThePermissionOfTheAndroidVersion() {
		assertEquals(R.string.walkie_talkie_missing_location,
				WalkieTalkiePermissions.buddiesMessage(ANDROID_10));
		assertEquals(R.string.walkie_talkie_missing_location,
				WalkieTalkiePermissions.buddiesMessage(ANDROID_12L));
		assertEquals(R.string.walkie_talkie_missing_nearby_devices,
				WalkieTalkiePermissions.buddiesMessage(ANDROID_13));
		assertEquals(R.string.walkie_talkie_missing_nearby_devices,
				WalkieTalkiePermissions.buddiesMessage(ANDROID_17));
	}
}
