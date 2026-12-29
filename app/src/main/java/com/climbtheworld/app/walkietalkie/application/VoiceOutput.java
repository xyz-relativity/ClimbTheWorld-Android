package com.climbtheworld.app.walkietalkie.application;

import android.media.AudioDeviceInfo;
import android.os.Build;

import androidx.annotation.RequiresApi;

import java.util.List;
import java.util.function.ToIntFunction;

/** Which of the connected devices the buddies are heard on. */
final class VoiceOutput {
	private VoiceOutput() {
		// Hide utility class constructor.
	}

	/**
	 * A headset if there is one, the wireless ones first, and the loudspeaker otherwise. Never
	 * the earpiece, which Android takes when it is left the choice: it cannot be heard with the
	 * phone in a pocket or on a harness.
	 *
	 * @param typeOf the AudioDeviceInfo type of a device
	 * @return null when there is none of them
	 */
	@RequiresApi(Build.VERSION_CODES.S)
	static <D> D choose(List<D> devices, ToIntFunction<D> typeOf) {
		int[] preferredTypes = {
				AudioDeviceInfo.TYPE_BLE_HEADSET,
				AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
				AudioDeviceInfo.TYPE_WIRED_HEADSET,
				AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
				AudioDeviceInfo.TYPE_USB_HEADSET,
				AudioDeviceInfo.TYPE_USB_DEVICE,
				AudioDeviceInfo.TYPE_HEARING_AID,
				AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
		};

		for (int preferredType : preferredTypes) {
			for (D device : devices) {
				if (typeOf.applyAsInt(device) == preferredType) {
					return device;
				}
			}
		}
		return null;
	}

	/** Whether the type is of a headset on a cable, in the headphone jack or on USB. */
	static boolean isCabledHeadset(int type) {
		return type == AudioDeviceInfo.TYPE_WIRED_HEADSET
				|| type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES
				|| type == AudioDeviceInfo.TYPE_USB_HEADSET
				// What Android takes a USB sound adapter for when it does not say what is on it.
				|| type == AudioDeviceInfo.TYPE_USB_DEVICE;
	}
}
