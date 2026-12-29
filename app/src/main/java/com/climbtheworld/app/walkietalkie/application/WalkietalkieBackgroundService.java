package com.climbtheworld.app.walkietalkie.application;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.os.Binder;
import android.os.IBinder;
import android.os.PowerManager;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.app.ServiceCompat;
import androidx.core.content.ContextCompat;

import com.climbtheworld.app.R;
import com.climbtheworld.app.activities.WalkieTalkieActivity;
import com.climbtheworld.app.configs.Configs;
import com.climbtheworld.app.utils.constants.Constants;
import com.climbtheworld.app.walkietalkie.ITransportEvents;
import com.climbtheworld.app.walkietalkie.ITransportLayer;
import com.climbtheworld.app.walkietalkie.WalkieTalkiePermissions;
import com.climbtheworld.app.walkietalkie.application.audiotools.IRecordingListener;
import com.climbtheworld.app.walkietalkie.application.audiotools.PlaybackThread;
import com.climbtheworld.app.walkietalkie.application.audiotools.RecordingThread;
import com.climbtheworld.app.walkietalkie.application.states.WalkietalkieHandler;
import com.climbtheworld.app.walkietalkie.transport.wifi.aware.WifiAwareTransport;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

public class WalkietalkieBackgroundService extends Service {
	private static final String TAG = WalkietalkieBackgroundService.class.getSimpleName();
	private static final int SERVICE_ID = 682987;
	private final Map<UUID, Client> activeClients = new ConcurrentHashMap<>();
	private final Map<UUID, PlaybackThread> playbackThreads = new ConcurrentHashMap<>();
	// Read by the audio thread as it sends, see sendData, while the service may be ending.
	private final List<ITransportLayer> transportLayers = new CopyOnWriteArrayList<>();
	// Null without the permission to record, see startRecorder.
	private RecordingThread recordingThread;
	// The recording state of a screen that is gone, carrying on until the next screen brings its
	// own, see detachUi.
	private WalkietalkieHandler leftState;
	// Null until startIntercom.
	private VoiceRouting voiceRouting;
	private Notification notification;
	// The foreground service types last declared, see declareForegroundTypes.
	private int foregroundTypes;
	private Context parent;
	private PowerManager.WakeLock wakeLock;
	private Configs configs;
	private volatile IUiClientEvent uiEventListener;
	private boolean intercomStarted;

	public synchronized void startIntercom(IUiClientEvent uiEventListener, Configs configs) {
		this.uiEventListener = uiEventListener;
		this.configs = configs;

		if (intercomStarted) {
			updateConfigs();
			// The caller hands over its recording state next, as after a first start.
			retryWithPermissions(null);
			return;
		}
		intercomStarted = true;

		PowerManager pm = (PowerManager) getSystemService(WalkieTalkieActivity.POWER_SERVICE);
		wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "app:intercom");
		wakeLock.acquire();

		voiceRouting = new VoiceRouting(this);
		voiceRouting.start();
		startRecorder();

		initializeWifiAware(configs);
		updateConfigs();
	}

	/**
	 * Starts what was given up for want of a permission the user has granted since: granting one
	 * in the system settings does not restart the app. What runs already is left as it is.
	 *
	 * @param recordingState the screen's state, for the recorder when it is only made now
	 */
	public synchronized void retryWithPermissions(WalkietalkieHandler recordingState) {
		if (!intercomStarted) {
			return;
		}

		// First, as Android only lets a service of the microphone type record in the background.
		declareForegroundTypes();
		if (recordingThread == null) {
			startRecorder();
			setRecordingState(recordingState);
		}
		for (ITransportLayer transport : transportLayers) {
			transport.retryWithPermissions();
		}
	}

	/** Makes the recorder, unless it is not allowed to record: it would try over and over. */
	private void startRecorder() {
		if (!WalkieTalkiePermissions.canRecord(this)) {
			Log.w(TAG, "The recorder is missing the microphone permission.");
			return;
		}
		recordingThread = new RecordingThread();
		Constants.AUDIO_RECORDER_EXECUTOR.execute(recordingThread);
	}

	private void initializeWifiAware(Configs configs) {
		transportLayers.add(new WifiAwareTransport(parent, configs, new ITransportEvents() {
			@Override
			public void onClientEvent(ITransportLayer transport, TransportPeer peer,
			                          ClientEvent event) {
				Log.d(TAG, "Got client backend event: " + event + " for: " + peer.callsign + ".");

				if (event == ClientEvent.CONNECT || event == ClientEvent.UPDATE) {
					activeClients.put(peer.clientUUID,
							new Client(peer.clientUUID.toString(), peer.callsign, transport)
									.withDistance(peer.distanceMeters)
									.withConnected(peer.connected));
					startPlayback(peer.clientUUID);
				} else if (event == ClientEvent.DISCONNECT) {
					activeClients.remove(peer.clientUUID);
					stopPlayback(peer.clientUUID);
				}

				IUiClientEvent listener = uiEventListener;
				if (listener != null) {
					listener.notifyClientChange();
				}
			}

			@Override
			public void onData(UUID clientUUID, byte[] data) {
				PlaybackThread playbackThread = playbackThreads.get(clientUUID);
				if (playbackThread == null) {
					Log.w(TAG, "Dropping voice packet for inactive client: " + clientUUID + ".");
					return;
				}
				playbackThread.enqueuePacket(data);
			}

			@Override
			public void onLayerStatusChanged(ITransportLayer transport,
			                                 ITransportLayer.LayerStatus status) {
				Log.d(TAG, "Transport " + transport.getType() + " status: " + status + ".");

				IUiClientEvent listener = uiEventListener;
				if (listener != null) {
					listener.notifyClientChange();
				}
			}
		}));
	}

	private void startPlayback(UUID clientUUID) {
		// Every update of a peer comes through here: a thread is only built for one without.
		if (playbackThreads.containsKey(clientUUID)) {
			return;
		}

		PlaybackThread newPlaybackThread = new PlaybackThread(clientUUID);
		PlaybackThread existingPlaybackThread = playbackThreads.putIfAbsent(clientUUID,
				newPlaybackThread);
		if (existingPlaybackThread == null) {
			newPlaybackThread.start();
		}
	}

	private void stopPlayback(UUID clientUUID) {
		PlaybackThread playbackThread = playbackThreads.remove(clientUUID);
		if (playbackThread != null) {
			playbackThread.stopPlayback();
		}
	}

	public void updateConfigs() {
		for (ITransportLayer transport : transportLayers) {
			transport.notifyConfigChange();
		}
	}

	public void setRecordingState(WalkietalkieHandler activeState) {
		if (activeState == null) {
			return;
		}

		activeState.setPlaybackMonitor(this::getLastAudioPlayedMs);
		if (recordingThread != null) {
			recordingThread.setAudioListener((IRecordingListener) activeState);
		}
		activeState.setDataChannelListener(new WalkietalkieHandler.IDataEvent() {
			@Override
			public void onData(byte[] frame, int numberOfReadBytes) {
				sendData(Arrays.copyOfRange(frame, 0, numberOfReadBytes));
			}
		});

		// Only once the recorder feeds the new state, so the old one gets no more frames.
		finishLeftState();
	}

	private void finishLeftState() {
		if (leftState != null) {
			leftState.finish();
			leftState = null;
		}
	}

	/**
	 * Lets go of a screen that is going away: its listener and its recording state hold the
	 * activity and its views, and the service outlives them. The screen says so itself, before
	 * each unbind, as Android does not tell the service of every unbind, see onUnbind.
	 * <p>
	 * With no screen, voice is still received and played. It is sent too in hands-free, whose
	 * state then stays here without its screen, until the next one brings its own. Otherwise
	 * there is no button to push, and the state goes with the screen.
	 *
	 * @param uiEventListener the screen's listener, as given to startIntercom
	 * @param recordingState  the screen's state, as last given to setRecordingState, if any
	 * @param runsOn          whether the walkie-talkie runs on without the screen
	 * @return whether the state stays here, to be finished here: the caller finishes it otherwise
	 */
	public synchronized boolean detachUi(IUiClientEvent uiEventListener,
	                                     WalkietalkieHandler recordingState, boolean runsOn) {
		// What another screen has put in place since, by binding in its turn, stays.
		if (this.uiEventListener == uiEventListener) {
			this.uiEventListener = null;
			// A screen that is gone shows nothing, even if it never said so, see setUiVisible.
			setDistanceShown(false);
		}
		if (recordingState == null) {
			return false;
		}
		boolean carriesOn = recordingState.leaveScreen();
		if (recordingThread == null) {
			return false;
		}
		IRecordingListener audioListener = (IRecordingListener) recordingState;
		if (runsOn && carriesOn && recordingThread.hasAudioListener(audioListener)) {
			leftState = recordingState;
			return true;
		}
		recordingThread.removeAudioListener(audioListener);
		return false;
	}

	/**
	 * Says whether the screen is showing. The distance to the peers is only measured while it
	 * is: with the screen off, or another app in front, nobody reads it, and measuring it is a
	 * radio burst to every peer, which the service would repeat for as long as it runs.
	 *
	 * @param uiEventListener the screen's listener, as given to startIntercom
	 */
	public synchronized void setUiVisible(IUiClientEvent uiEventListener, boolean visible) {
		// A screen that another one has replaced, by binding in its turn, no longer has a say:
		// it is stopped after the new one has started.
		if (this.uiEventListener != uiEventListener) {
			return;
		}
		setDistanceShown(visible);
	}

	private void setDistanceShown(boolean shown) {
		for (ITransportLayer transport : transportLayers) {
			transport.setDistanceShown(shown);
		}
	}

	private long getLastAudioPlayedMs() {
		long lastAudioPlayedMs = 0;
		for (PlaybackThread playbackThread : playbackThreads.values()) {
			lastAudioPlayedMs = Math.max(lastAudioPlayedMs, playbackThread.getLastAudioPlayedMs());
		}
		return lastAudioPlayedMs;
	}

	@Nullable
	@Override
	public IBinder onBind(Intent intent) {
		return new LocalBinder();
	}

	@Override
	public boolean onUnbind(Intent intent) {
		// Only the first unbind of the service's life gets here: as this returns false, Android
		// hands the same binder to the later binds and no longer says when they are gone. So the
		// screens are let go of in detachUi, and this is left for one that did not call it. A
		// state that detachUi kept has no screen to let go of.
		uiEventListener = null;
		setDistanceShown(false);
		if (recordingThread != null && leftState == null) {
			recordingThread.setAudioListener(null);
		}
		return super.onUnbind(intent);
	}

	@Override
	public int onStartCommand(Intent intent, int flags, int startId) {
		return START_NOT_STICKY;
	}

	@Override
	public void onCreate() {
		super.onCreate();

		String channelId = "intercomService";
		NotificationChannel channel = new NotificationChannel(channelId,
				getString(R.string.walkie_talkie_notification_channel),
				NotificationManager.IMPORTANCE_DEFAULT);
		((NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE))
				.createNotificationChannel(channel);

		// The walkie-talkie screen is the only one that controls or stops the service, and closing
		// it stops the service: while this shows, the screen is in the app's task. The tap brings
		// that task back and reuses the screen in it, rather than open a second one that would
		// bind again.
		Intent screenIntent = new Intent(this, WalkieTalkieActivity.class)
				.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP
						| Intent.FLAG_ACTIVITY_SINGLE_TOP);
		PendingIntent openScreen = PendingIntent.getActivity(this, 0, screenIntent,
				PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

		notification = new NotificationCompat.Builder(this, channelId)
				.setContentTitle(getText(R.string.walkie_talkie_notification))
				.setContentText(getText(R.string.walkie_talkie_notification_rational))
				.setSmallIcon(R.drawable.ic_walkietalkie)
				.setContentIntent(openScreen)
				// It is posted again with each change of the types, which is no news to the user.
				.setOnlyAlertOnce(true)
				.build();
		declareForegroundTypes();
		parent = getApplicationContext();
	}

	/**
	 * Makes this a foreground service of the types its permissions allow, unless it already is.
	 */
	private void declareForegroundTypes() {
		// Without explicit types every manifest type is claimed, and starting a location or
		// microphone service without its runtime permission throws on Android 14+.
		int serviceTypes = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK;
		if (WalkieTalkiePermissions.canRecord(this)) {
			serviceTypes |= ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE;
		}
		if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
				== PackageManager.PERMISSION_GRANTED
				|| ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
				== PackageManager.PERMISSION_GRANTED) {
			serviceTypes |= ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION;
		}
		if (serviceTypes == foregroundTypes) {
			return;
		}
		ServiceCompat.startForeground(this, SERVICE_ID, notification, serviceTypes);
		foregroundTypes = serviceTypes;
	}

	@Override
	public synchronized void onDestroy() {
		uiEventListener = null;
		intercomStarted = false;

		for (Client client : activeClients.values()) {
			client.onDestroy();
		}
		activeClients.clear();

		for (ITransportLayer transport : transportLayers) {
			transport.onDestroy();
		}
		transportLayers.clear();

		for (PlaybackThread playbackThread : playbackThreads.values()) {
			playbackThread.stopPlayback();
		}
		playbackThreads.clear();

		if (recordingThread != null) {
			recordingThread.cancel();
			recordingThread = null;
		}
		finishLeftState();

		if (voiceRouting != null) {
			voiceRouting.stop();
			voiceRouting = null;
		}

		if (wakeLock != null && wakeLock.isHeld()) {
			wakeLock.release();
		}
		wakeLock = null;

		super.onDestroy();
	}

	/**
	 * Sends a voice packet to every peer: once through each transport, which sends it to all of
	 * its peers. Sent once for each peer, it would reach each of them as many times as there
	 * are peers.
	 */
	public void sendData(byte[] data) {
		if (activeClients.isEmpty()) {
			return;
		}
		for (ITransportLayer transport : transportLayers) {
			transport.sendData(data);
		}
	}

	public List<Client> getUiClientList() {
		return activeClients.values().stream()
				.sorted(Comparator.comparing(uiClient -> uiClient.callSign))
				.collect(Collectors.toList());
	}

	public class LocalBinder extends Binder {
		public WalkietalkieBackgroundService getService() {
			return WalkietalkieBackgroundService.this;
		}
	}
}
