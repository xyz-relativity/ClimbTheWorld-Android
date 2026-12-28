package com.climbtheworld.app.walkietalkie.application;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothHeadset;
import android.bluetooth.BluetoothProfile;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioDeviceCallback;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.os.Build;
import android.util.Log;

/**
 * Has the buddies heard on a headset or on the loudspeaker, see VoiceOutput, from start to stop.
 * Android would otherwise take the earpiece.
 * <p>
 * It is the service's, not the screen's: voice is played for as long as the service runs, and
 * Android may close the screen before that.
 * <p>
 * For one start and one stop, both on the main thread, where Android's callbacks come too.
 */
final class VoiceRouting {
	private static final String TAG = VoiceRouting.class.getSimpleName();
	private final Context context;
	private final AudioManager audioManager;
	private boolean running;
	private BluetoothHeadset bluetoothHeadset;
	// The headset proxy to close, from when it first connects: unlike bluetoothHeadset, it is
	// kept while Bluetooth is off.
	private BluetoothProfile headsetProxy;
	private boolean previousSpeakerphoneOn;
	private boolean previousBluetoothScoOn;
	private int previousAudioMode;
	private final BluetoothProfile.ServiceListener profileListener =
			new BluetoothProfile.ServiceListener() {
				public void onServiceConnected(int profile, BluetoothProfile proxy) {
					if (profile != BluetoothProfile.HEADSET) {
						return;
					}
					if (!running) {
						// Stopped before the proxy connected, with nothing yet to close: a proxy
						// can only be closed once it is there, so it is now.
						closeHeadsetProxy(proxy);
						return;
					}
					headsetProxy = proxy;
					bluetoothHeadset = (BluetoothHeadset) proxy;
					route();
				}

				public void onServiceDisconnected(int profile) {
					if (profile == BluetoothProfile.HEADSET) {
						bluetoothHeadset = null;
						route();
					}
				}
			};
	private final BroadcastReceiver bluetoothConnectReceiver = new BroadcastReceiver() {
		@Override
		public void onReceive(Context context, Intent intent) {
			route();
		}
	};

	// Android says here of every device that comes or goes, a headset on a cable included. It
	// starts with those there already, as it is registered: the same choice is then made again,
	// which changes nothing.
	private final AudioDeviceCallback audioDeviceCallback = new AudioDeviceCallback() {
		@Override
		public void onAudioDevicesAdded(AudioDeviceInfo[] addedDevices) {
			route();
		}

		@Override
		public void onAudioDevicesRemoved(AudioDeviceInfo[] removedDevices) {
			route();
		}
	};

	VoiceRouting(Context context) {
		// The application's: the headset proxy keeps its context until it is closed, which may
		// be long after the service is gone, see profileListener.
		this.context = context.getApplicationContext();
		this.audioManager =
				(AudioManager) this.context.getSystemService(Context.AUDIO_SERVICE);
	}

	void start() {
		running = true;

		previousAudioMode = audioManager.getMode();
		previousSpeakerphoneOn = audioManager.isSpeakerphoneOn();
		previousBluetoothScoOn = audioManager.isBluetoothScoOn();
		audioManager.setMode(AudioManager.MODE_IN_COMMUNICATION);
		route();
		audioManager.registerAudioDeviceCallback(audioDeviceCallback, null);

		IntentFilter bluetoothFilter = new IntentFilter();
		bluetoothFilter.addAction(BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED);
		bluetoothFilter.addAction(BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED);
		context.registerReceiver(bluetoothConnectReceiver, bluetoothFilter);
		BluetoothAdapter bluetoothAdapter = BluetoothAdapter.getDefaultAdapter();
		if (bluetoothAdapter != null) {
			bluetoothAdapter.getProfileProxy(context, profileListener, BluetoothProfile.HEADSET);
		}
	}

	/** Gives the audio back as it was found. */
	void stop() {
		running = false;

		context.unregisterReceiver(bluetoothConnectReceiver);
		// One that has not connected yet is closed as it does, see profileListener.
		if (headsetProxy != null) {
			closeHeadsetProxy(headsetProxy);
		}
		headsetProxy = null;
		bluetoothHeadset = null;

		audioManager.unregisterAudioDeviceCallback(audioDeviceCallback);
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
			audioManager.clearCommunicationDevice();
		} else {
			audioManager.stopBluetoothSco();
			audioManager.setBluetoothScoOn(previousBluetoothScoOn);
			audioManager.setSpeakerphoneOn(previousSpeakerphoneOn);
		}
		audioManager.setMode(previousAudioMode);
	}

	private void route() {
		// A callback may be on its way as this stops.
		if (!running) {
			return;
		}

		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
			AudioDeviceInfo device = VoiceOutput.choose(
					audioManager.getAvailableCommunicationDevices(), AudioDeviceInfo::getType);
			if (device == null) {
				Log.w(TAG, "No communication audio device is available.");
				return;
			}
			try {
				if (!audioManager.setCommunicationDevice(device)) {
					Log.w(TAG, "Failed to select communication audio device type: "
							+ device.getType());
				}
			} catch (IllegalArgumentException e) {
				// Gone since it was listed: audioDeviceCallback is told, and chooses again.
				Log.w(TAG, "The communication audio device is gone, type: " + device.getType(),
						e);
			}
			return;
		}

		boolean bluetoothConnected = isLegacyBluetoothHeadsetConnected();
		if (bluetoothConnected) {
			audioManager.setSpeakerphoneOn(false);
			audioManager.startBluetoothSco();
			audioManager.setBluetoothScoOn(true);
		} else {
			audioManager.stopBluetoothSco();
			audioManager.setBluetoothScoOn(false);
			// The loudspeaker, once on, is taken over a headset on a cable.
			audioManager.setSpeakerphoneOn(!isCabledHeadsetConnected());
		}
	}

	private boolean isCabledHeadsetConnected() {
		for (AudioDeviceInfo device : audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
			if (VoiceOutput.isCabledHeadset(device.getType())) {
				return true;
			}
		}
		return false;
	}

	private boolean isLegacyBluetoothHeadsetConnected() {
		if (bluetoothHeadset != null) {
			try {
				if (!bluetoothHeadset.getConnectedDevices().isEmpty()) {
					return true;
				}
			} catch (SecurityException e) {
				Log.w(TAG, "Bluetooth headset connection state is unavailable.", e);
			}
		}

		for (AudioDeviceInfo device : audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
			if (device.getType() == AudioDeviceInfo.TYPE_BLUETOOTH_SCO) {
				return true;
			}
		}
		return false;
	}

	private static void closeHeadsetProxy(BluetoothProfile proxy) {
		BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
		if (adapter != null) {
			adapter.closeProfileProxy(BluetoothProfile.HEADSET, proxy);
		}
	}
}
