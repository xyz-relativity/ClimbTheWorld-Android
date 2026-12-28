package com.climbtheworld.app.walkietalkie;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.annotation.StringRes;
import androidx.core.content.ContextCompat;

import com.climbtheworld.app.R;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * The permissions the walkie-talkie cannot work without: the one to find the buddies, and the
 * microphone. The others it asks for only add to it: Bluetooth for headsets and, where it is not
 * what finds the buddies, location for the distance to them.
 */
public final class WalkieTalkiePermissions {
	private WalkieTalkiePermissions() {
	}

	/**
	 * The permission Wi-Fi Aware asks for: its publish and subscribe throw a SecurityException
	 * without it.
	 *
	 * @param sdk the Android version, as Build.VERSION.SDK_INT
	 */
	static String wifiAware(int sdk) {
		return sdk >= Build.VERSION_CODES.TIRAMISU
				? Manifest.permission.NEARBY_WIFI_DEVICES : Manifest.permission.ACCESS_FINE_LOCATION;
	}

	/**
	 * What finding the buddies and talking to them takes. From Android 17 on, the voice needs a
	 * permission of its own, which the user sees as the same one, "Nearby devices".
	 *
	 * @param sdk the Android version, as Build.VERSION.SDK_INT
	 */
	static List<String> buddies(int sdk) {
		return sdk >= Build.VERSION_CODES.CINNAMON_BUN
				? Arrays.asList(wifiAware(sdk), Manifest.permission.ACCESS_LOCAL_NETWORK)
				: Collections.singletonList(wifiAware(sdk));
	}

	/**
	 * What to tell the user when one of buddies is missing, by the name Android's settings give it.
	 *
	 * @param sdk the Android version, as Build.VERSION.SDK_INT
	 */
	@StringRes
	public static int buddiesMessage(int sdk) {
		return sdk >= Build.VERSION_CODES.TIRAMISU
				? R.string.walkie_talkie_missing_nearby_devices
				: R.string.walkie_talkie_missing_location;
	}

	/** Whether Wi-Fi Aware can be started. */
	public static boolean canUseWifiAware(Context context) {
		return isGranted(context, wifiAware(Build.VERSION.SDK_INT));
	}

	/** Whether the buddies can be found and talked to. */
	public static boolean canReachBuddies(Context context) {
		for (String permission : buddies(Build.VERSION.SDK_INT)) {
			if (!isGranted(context, permission)) {
				return false;
			}
		}
		return true;
	}

	/** Whether the microphone can be recorded. */
	public static boolean canRecord(Context context) {
		return isGranted(context, Manifest.permission.RECORD_AUDIO);
	}

	private static boolean isGranted(Context context, String permission) {
		return ContextCompat.checkSelfPermission(context, permission)
				== PackageManager.PERMISSION_GRANTED;
	}
}
