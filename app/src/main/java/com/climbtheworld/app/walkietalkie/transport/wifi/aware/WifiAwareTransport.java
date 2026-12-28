package com.climbtheworld.app.walkietalkie.transport.wifi.aware;

import android.annotation.SuppressLint;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.net.wifi.aware.AttachCallback;
import android.net.wifi.aware.WifiAwareManager;
import android.net.wifi.aware.WifiAwareSession;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

import com.climbtheworld.app.R;
import com.climbtheworld.app.configs.Configs;
import com.climbtheworld.app.utils.views.dialogs.DialogBuilder;
import com.climbtheworld.app.walkietalkie.ClientType;
import com.climbtheworld.app.walkietalkie.ITransportEvents;
import com.climbtheworld.app.walkietalkie.ITransportLayer;
import com.climbtheworld.app.walkietalkie.WalkieTalkiePermissions;

public class WifiAwareTransport implements ITransportLayer {
	private static final String TAG = WifiAwareTransport.class.getSimpleName();
	private static final long RECOVERY_DELAY_MS = 2_000;
	private final Context context;
	private final Configs configs;
	private final ITransportEvents transportEventsListener;
	private final Handler lifecycleHandler = new Handler(Looper.getMainLooper());
	private final Runnable restartRunnable = new Runnable() {
		@Override
		public void run() {
			restartScheduled = false;
			if (!destroyed && wifiAwareManager != null && wifiAwareManager.isAvailable()) {
				startAwareSession();
			}
		}
	};
	private final BroadcastReceiver awareStateReceiver = new BroadcastReceiver() {
		@Override
		public void onReceive(Context receiverContext, Intent intent) {
			handleAvailabilityChanged();
		}
	};
	private String callsign;
	private String channel;
	private WifiAwareManager wifiAwareManager;
	private WifiAwareSession awareSession;
	private HandlerThread awareThread;
	private Handler backgroundHandler;
	private PubSubManager pubSubManager;
	// Whether the start was given up for want of the permission, see retryWithPermissions.
	private boolean permissionMissing;
	private boolean receiverRegistered;
	private boolean attachInProgress;
	private boolean restartScheduled;
	private long restartDueAtMs;
	private final AttachBackoff attachBackoff = new AttachBackoff();
	private boolean destroyed;
	// Kept for the sessions to come: a recovery starts a new PubSubManager.
	private boolean distanceShown;
	private int sessionGeneration;
	private volatile LayerStatus layerStatus = LayerStatus.GRAY;

	public WifiAwareTransport(Context context, Configs configs,
	                          ITransportEvents transportEventsListener) {
		this.context = context.getApplicationContext();
		this.configs = configs;
		this.transportEventsListener = transportEventsListener;
		this.channel = configs.getString(Configs.ConfigKey.intercomChannel);
		this.callsign = configs.getCallsign();

		initWifiAware();
	}

	/** Whether this phone can connect to others at all, whatever the permissions. */
	public static boolean isSupported(Context context) {
		// The data path needs WifiAwareNetworkSpecifier.Builder#setPmk, which is API 30+.
		return Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
				&& context.getPackageManager().hasSystemFeature(PackageManager.FEATURE_WIFI_AWARE);
	}

	@SuppressLint("UnspecifiedRegisterReceiverFlag")
	private void initWifiAware() {
		// The screen tells the user, and does not start the walkie-talkie then.
		if (!isSupported(context)) {
			Log.e(TAG, "Wi-Fi Aware is not supported on this device.");
			return;
		}

		// The screen tells the user, for as long as it is missing.
		permissionMissing = !WalkieTalkiePermissions.canUseWifiAware(context);
		if (permissionMissing) {
			Log.e(TAG, "Wi-Fi Aware is missing its permission.");
			return;
		}

		wifiAwareManager = (WifiAwareManager) context.getSystemService(Context.WIFI_AWARE_SERVICE);
		context.registerReceiver(awareStateReceiver,
				new IntentFilter(WifiAwareManager.ACTION_WIFI_AWARE_STATE_CHANGED));
		receiverRegistered = true;
		handleAvailabilityChanged();
	}

	private void handleAvailabilityChanged() {
		lifecycleHandler.post(() -> {
			if (destroyed || wifiAwareManager == null) {
				return;
			}

			if (!wifiAwareManager.isAvailable()) {
				Log.w(TAG, "Wi-Fi Aware became unavailable; suspending transport.");
				lifecycleHandler.removeCallbacks(restartRunnable);
				restartScheduled = false;
				setLayerStatus(LayerStatus.RED);
				resetAwareResources();
				return;
			}

			attachBackoff.onAvailable();
			if (awareSession == null && !attachInProgress && !restartScheduled) {
				startAwareSession();
			}
		});
	}

	private void startAwareSession() {
		if (destroyed || attachInProgress || awareSession != null || wifiAwareManager == null ||
				!wifiAwareManager.isAvailable()) {
			return;
		}

		// The callback keeps its own thread: a reset may have put another one in the field, or
		// none, by the time the attach is answered.
		final HandlerThread thread = new HandlerThread("WiFiAwareSingleWorker");
		thread.start();
		awareThread = thread;
		backgroundHandler = new Handler(thread.getLooper());
		attachInProgress = true;
		setLayerStatus(LayerStatus.YELLOW);
		final int generation = ++sessionGeneration;

		wifiAwareManager.attach(new AttachCallback() {
			@Override
			public void onAttached(WifiAwareSession session) {
				super.onAttached(session);
				lifecycleHandler.post(() -> handleAttached(session, generation, thread));
			}

			@Override
			public void onAttachFailed() {
				super.onAttachFailed();
				lifecycleHandler.post(() -> handleAttachFailed(generation, thread));
			}
		}, backgroundHandler);
	}

	private void handleAttached(WifiAwareSession session, int generation, HandlerThread thread) {
		if (destroyed || generation != sessionGeneration) {
			// A reset gave up on this attach and left its thread running for this answer. Nobody
			// uses the session: until it is closed, the system keeps this app attached to Wi-Fi
			// Aware, with the radio on.
			session.close();
			thread.quitSafely();
			return;
		}

		attachInProgress = false;
		awareSession = session;
		attachBackoff.onAttached();
		Log.d(TAG, "Successfully attached to Wi-Fi Aware session.");

		pubSubManager = new PubSubManager(backgroundHandler, context, channel, awareSession,
				transportEventsListener, this).withCallsign(callsign);
		pubSubManager.setRangingEnabled(distanceShown);
		try {
			pubSubManager.startPubSub();
		} catch (RuntimeException e) {
			// The system refused the publish or the subscribe: Android 11 takes no "_" in the
			// service name, and a permission may have been revoked since the check. It would
			// refuse an attach and start again just the same, so none is scheduled: the next
			// start is a channel change, Wi-Fi Aware coming back or the walkie-talkie restarted.
			Log.e(TAG, "Failed to start publishing and subscribing; not retrying.", e);
			resetAwareResources();
			// The attach worked, so the message is not the attach one: it points at the channel
			// name, which the user can change.
			showFailure(R.string.wifi_aware_channel_refused);
		}
	}

	private void handleAttachFailed(int generation, HandlerThread thread) {
		if (destroyed || generation != sessionGeneration) {
			// The thread of an attach a reset gave up on only waited for this answer.
			thread.quitSafely();
			return;
		}

		attachInProgress = false;
		Log.e(TAG, "Failed to attach to Wi-Fi Aware service; scheduling recovery.");
		// The status stays red while it fails, but the toast is for the first failure only: the
		// attach is retried until it works, and a toast each time would pile up.
		if (attachBackoff.showFailure()) {
			showFailure(R.string.wifi_aware_attach_failed);
		} else {
			setLayerStatus(LayerStatus.RED);
		}
		scheduleRecoveryOnMain("attach failed", attachBackoff.nextDelayMs());
	}

	private void showFailure(int messageId) {
		setLayerStatus(LayerStatus.RED);
		DialogBuilder.toastOnMainThread(context, context.getString(messageId));
	}

	void requestRecovery(PubSubManager source, String reason) {
		lifecycleHandler.post(() -> {
			if (source == pubSubManager) {
				scheduleRecoveryOnMain(reason);
			}
		});
	}

	private void scheduleRecovery(String reason) {
		lifecycleHandler.post(() -> scheduleRecoveryOnMain(reason));
	}

	private void scheduleRecoveryOnMain(String reason) {
		scheduleRecoveryOnMain(reason, RECOVERY_DELAY_MS);
	}

	private void scheduleRecoveryOnMain(String reason, long delayMs) {
		if (destroyed) {
			return;
		}

		long dueAtMs = SystemClock.uptimeMillis() + delayMs;
		if (restartScheduled) {
			// After failed attaches the restart may be up to a minute away; a channel change
			// still restarts within its usual delay. Nothing is held while a restart waits, so
			// there is nothing to reset.
			if (dueAtMs < restartDueAtMs) {
				Log.w(TAG, "Bringing the Wi-Fi Aware restart forward after: " + reason);
				lifecycleHandler.removeCallbacks(restartRunnable);
				restartDueAtMs = dueAtMs;
				lifecycleHandler.postAtTime(restartRunnable, dueAtMs);
			}
			return;
		}

		Log.w(TAG, "Restarting Wi-Fi Aware transport in " + delayMs + " ms after: " + reason);
		restartScheduled = true;
		if (layerStatus != LayerStatus.RED) {
			setLayerStatus(LayerStatus.YELLOW);
		}
		resetAwareResources();
		restartDueAtMs = dueAtMs;
		lifecycleHandler.postAtTime(restartRunnable, dueAtMs);
	}

	private void resetAwareResources() {
		++sessionGeneration;
		boolean attachPending = attachInProgress;
		attachInProgress = false;

		PubSubManager manager = pubSubManager;
		pubSubManager = null;
		if (manager != null) {
			manager.onDestroy();
		}

		WifiAwareSession session = awareSession;
		awareSession = null;
		if (session != null) {
			session.close();
		}

		HandlerThread threadToQuit = awareThread;
		Handler handlerToDrain = backgroundHandler;
		awareThread = null;
		backgroundHandler = null;
		if (attachPending) {
			// The system answers the attach on this thread, and a looper that has quit drops the
			// answer: the session would never be closed, and this app would stay attached to
			// Wi-Fi Aware until the process dies. So the thread stays until handleAttached or
			// handleAttachFailed gets the answer and quits it.
			return;
		}
		if (handlerToDrain != null && threadToQuit != null) {
			if (!handlerToDrain.post(threadToQuit::quitSafely)) {
				threadToQuit.quitSafely();
			}
		} else if (threadToQuit != null) {
			threadToQuit.quitSafely();
		}
	}

	@Override
	public void sendData(byte[] data) {
		PubSubManager manager = pubSubManager;
		if (manager != null) {
			manager.sendData(data);
		}
	}

	@Override
	public ClientType getType() {
		return ClientType.WIFI_AWARE;
	}

	@Override
	public LayerStatus getLayerStatus() {
		return layerStatus;
	}

	private void setLayerStatus(LayerStatus status) {
		if (layerStatus == status) {
			return;
		}
		layerStatus = status;
		if (transportEventsListener != null) {
			transportEventsListener.onLayerStatusChanged(this, status);
		}
	}

	void onDataPathStatusChanged(PubSubManager source, boolean hasActiveChannel) {
		lifecycleHandler.post(() -> {
			if (destroyed || source != pubSubManager) {
				return;
			}
			setLayerStatus(hasActiveChannel ? LayerStatus.GREEN : LayerStatus.YELLOW);
		});
	}

	@Override
	public void notifyConfigChange() {
		String configuredChannel = configs.getString(Configs.ConfigKey.intercomChannel);
		if (!channel.equals(configuredChannel)) {
			channel = configuredChannel;
			scheduleRecovery("channel changed");
		}

		String configuredCallsign = configs.getCallsign();
		if (!callsign.equals(configuredCallsign)) {
			callsign = configuredCallsign;
			PubSubManager manager = pubSubManager;
			if (manager != null) {
				manager.setCallsign(callsign);
			}
		}
	}

	@Override
	public void retryWithPermissions() {
		lifecycleHandler.post(() -> {
			if (!destroyed && permissionMissing) {
				initWifiAware();
			}
		});
	}

	@Override
	public void setDistanceShown(boolean shown) {
		distanceShown = shown;
		PubSubManager manager = pubSubManager;
		if (manager != null) {
			manager.setRangingEnabled(shown);
		}
	}

	@Override
	public void onDestroy() {
		destroyed = true;
		layerStatus = LayerStatus.GRAY;
		lifecycleHandler.removeCallbacks(restartRunnable);
		restartScheduled = false;
		resetAwareResources();

		if (receiverRegistered) {
			try {
				context.unregisterReceiver(awareStateReceiver);
			} catch (IllegalArgumentException e) {
				Log.w(TAG, "Wi-Fi Aware state receiver was already unregistered.", e);
			}
			receiverRegistered = false;
		}
	}
}
