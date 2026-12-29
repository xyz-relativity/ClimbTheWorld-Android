package com.climbtheworld.app.walkietalkie.application.states;

import android.content.res.Resources;
import android.graphics.PorterDuff;
import android.os.SystemClock;
import android.util.Base64;
import android.util.Log;
import android.widget.ImageView;
import android.widget.ProgressBar;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.Lifecycle;

import com.climbtheworld.app.R;
import com.climbtheworld.app.utils.constants.Constants;
import com.climbtheworld.app.walkietalkie.application.audiotools.OpusTools;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import needle.Needle;

abstract public class WalkietalkieHandler {
	private static final String TAG = WalkietalkieHandler.class.getSimpleName();
	private OpusTools.Encoder encoder;
	private final List<byte[]> endBleep = new ArrayList<>();
	// What the screen shows of the state, null once the screen is gone, see leaveScreen. It is
	// all the state has of the screen.
	private volatile FeedBackDisplay feedbackView;
	private IDataEvent dataChannelListener;
	private volatile IPlaybackMonitor playbackMonitor;
	private final LevelMeter levelMeter = new LevelMeter();
	private boolean finished;

	WalkietalkieHandler(AppCompatActivity parent) {
		feedbackView = new FeedBackDisplay(parent.getLifecycle(),
				parent.findViewById(R.id.progressBar), parent.findViewById(R.id.microphoneIcon));

		loadEndBleepData(parent.getResources()); // disable bleep for now
	}

	/**
	 * Lets go of the screen, which is going away: its views would keep the whole of it. Called on
	 * the main thread.
	 *
	 * @return whether the state can carry on without a screen
	 */
	public boolean leaveScreen() {
		feedbackView = null;
		return false;
	}

	public void setDataChannelListener(IDataEvent dataChannelListener) {
		this.dataChannelListener = dataChannelListener;
	}

	public void setPlaybackMonitor(IPlaybackMonitor playbackMonitor) {
		this.playbackMonitor = playbackMonitor;
	}

	boolean isReceiving(long echoTailMs) {
		IPlaybackMonitor monitor = playbackMonitor;
		return monitor != null
				&& SystemClock.elapsedRealtime() - monitor.getLastAudioPlayedMs() < echoTailMs;
	}

	private void loadEndBleepData(Resources resources) {
		try {
			BufferedReader reader = new BufferedReader(
					new InputStreamReader(resources.openRawResource(R.raw.end_bleep)));
			String line = reader.readLine();

			while (line != null) {
				byte[] decodedBytes = Base64.decode(line, Base64.DEFAULT);
				endBleep.add(decodedBytes);
				line = reader.readLine();
			}

			reader.close();
		} catch (IOException e) {
			Log.e(TAG, e.getMessage(), e);
		}
	}

	/**
	 * Shows the peak of an audio frame on the level bar, when it changes what the bar shows and
	 * the screen is there to see it, see LevelMeter.
	 */
	void updateEnergy(double energy) {
		FeedBackDisplay display = feedbackView;
		boolean visible = display != null
				&& display.lifecycle.getCurrentState().isAtLeast(Lifecycle.State.STARTED);
		final int level = levelMeter.next(energy, SystemClock.elapsedRealtime(), visible);
		if (level != LevelMeter.NONE) {
			runOnUiThread(() -> display.energyDisplay.setProgress(level));
		}
	}

	/** Empties the level bar, as once a recording is done. Runs on the UI thread. */
	void clearEnergy() {
		levelMeter.barChanged();
		FeedBackDisplay display = feedbackView;
		if (display != null) {
			display.energyDisplay.setProgress(0);
		}
	}

	/** Colours the microphone icon, one of the MIC colours. Runs on the UI thread. */
	void showMic(int color) {
		FeedBackDisplay display = feedbackView;
		if (display != null) {
			display.mic.setColorFilter(color, PorterDuff.Mode.MULTIPLY);
		}
	}

	void runOnUiThread(Runnable r) {
		Needle.onMainThread().execute(r);
	}

	private void sendData(final byte[] frame, final int numberOfReadBytes) {
		if (numberOfReadBytes > 0 && dataChannelListener != null) {
			Constants.AUDIO_TASK_EXECUTOR.execute(
					() -> dataChannelListener.onData(frame, numberOfReadBytes));
		}
	}

	synchronized void encodeAndSend(final short[] samples, final int numberOfSamples) {
		if (finished) {
			// A frame already in flight when the recorder switched states must not revive the encoder.
			return;
		}

		List<byte[]> packets;
		try {
			packets = encodeWithRecovery(samples, numberOfSamples);
		} catch (IllegalArgumentException | IllegalStateException e) {
			Log.w(TAG, "Unable to encode an Opus audio frame.", e);
			packets = Collections.emptyList();
		}

		for (byte[] packet : packets) {
			sendData(packet, packet.length);
		}
	}

	private synchronized List<byte[]> encodeWithRecovery(short[] samples, int numberOfSamples) {
		if (encoder == null) {
			encoder = OpusTools.createEncoder();
		}
		try {
			return encoder.encode(samples, numberOfSamples);
		} catch (IllegalStateException e) {
			Log.w(TAG, "Restarting reclaimed Opus encoder.", e);
			releaseEncoder();
			encoder = OpusTools.createEncoder();
			return encoder.encode(samples, numberOfSamples);
		}
	}

	protected final synchronized void releaseEncoder() {
		if (encoder != null) {
			encoder.close();
			encoder = null;
		}
	}

	synchronized void sendEndBleep() {
		for (byte[] sample : endBleep) {
			sendData(sample, sample.length);
		}
	}

	synchronized boolean isFinished() {
		return finished;
	}

	public synchronized void finish() {
		finished = true;
		releaseEncoder();
	}

	public interface IDataEvent {
		void onData(byte[] frame, int numberOfReadBytes);
	}

	public interface IPlaybackMonitor {
		// SystemClock.elapsedRealtime() when received audio was last played, 0 if never.
		long getLastAudioPlayedMs();
	}

	private static final class FeedBackDisplay {
		private final Lifecycle lifecycle;
		private final ProgressBar energyDisplay;
		private final ImageView mic;

		private FeedBackDisplay(Lifecycle lifecycle, ProgressBar energyDisplay, ImageView mic) {
			this.lifecycle = lifecycle;
			this.energyDisplay = energyDisplay;
			this.mic = mic;
		}
	}
}
