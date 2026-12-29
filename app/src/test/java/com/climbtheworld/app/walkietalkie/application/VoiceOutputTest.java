package com.climbtheworld.app.walkietalkie.application;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.media.AudioDeviceInfo;

import org.junit.Test;

import java.util.Arrays;

public class VoiceOutputTest {
	private static final int EARPIECE = AudioDeviceInfo.TYPE_BUILTIN_EARPIECE;
	private static final int SPEAKER = AudioDeviceInfo.TYPE_BUILTIN_SPEAKER;

	private static Integer choose(Integer... types) {
		return VoiceOutput.choose(Arrays.asList(types), type -> type);
	}

	@Test
	public void loudspeakerIsTakenWithoutAHeadset() {
		assertEquals((Integer) SPEAKER, choose(EARPIECE, SPEAKER));
	}

	@Test
	public void everyHeadsetIsTakenOverTheLoudspeaker() {
		for (int headset : new int[]{AudioDeviceInfo.TYPE_BLE_HEADSET,
				AudioDeviceInfo.TYPE_BLUETOOTH_SCO, AudioDeviceInfo.TYPE_WIRED_HEADSET,
				AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_USB_HEADSET,
				AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_HEARING_AID}) {
			assertEquals((Integer) headset, choose(EARPIECE, SPEAKER, headset));
		}
	}

	@Test
	public void wirelessHeadsetIsTakenOverACabledOne() {
		assertEquals((Integer) AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
				choose(SPEAKER, AudioDeviceInfo.TYPE_WIRED_HEADSET,
						AudioDeviceInfo.TYPE_BLUETOOTH_SCO));
	}

	@Test
	public void earpieceIsNeverTaken() {
		assertNull(choose(EARPIECE));
		assertNull(choose());
	}

	@Test
	public void onlyHeadsetsOnACableAreCabled() {
		for (int type : new int[]{AudioDeviceInfo.TYPE_WIRED_HEADSET,
				AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_USB_HEADSET,
				AudioDeviceInfo.TYPE_USB_DEVICE}) {
			assertTrue(VoiceOutput.isCabledHeadset(type));
		}
		for (int type : new int[]{EARPIECE, SPEAKER, AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
				AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_HDMI}) {
			assertFalse(VoiceOutput.isCabledHeadset(type));
		}
	}
}
