package com.climbtheworld.app.walkietalkie.application;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.IBinder;
import android.util.Log;

import androidx.core.content.ContextCompat;

import com.climbtheworld.app.configs.Configs;
import com.climbtheworld.app.walkietalkie.application.states.WalkietalkieHandler;

import java.lang.ref.WeakReference;
import java.util.Collections;
import java.util.List;

public class WalkietalkieServiceController {
	private static final String TAG = WalkietalkieServiceController.class.getSimpleName();
	private final WeakReference<Context> parent;
	private final Configs configs;
	private ServiceConnection intercomServiceConnection;
	private Intent intercomServiceIntent;
	private WalkietalkieBackgroundService backgroundService;
	// The screen's listener, kept to tell the service which one to let go of, see onDestroy.
	private IUiClientEvent uiEventListener;
	private WalkietalkieHandler activeState;
	// Whether initIntercom has set all of this up, with no onDestroy since to release it.
	private boolean initialized;
	// Whether the screen is showing, kept to tell the service once it is bound.
	private boolean started;
	private boolean serviceBound;

	public WalkietalkieServiceController(Context parent, Configs configs) {
		this.parent = new WeakReference<>(parent);
		this.configs = configs;
	}

	/**
	 * Sets the walkie-talkie up for the screen: the service, started and bound. onDestroy lets
	 * go of it, after which it can be set up again.
	 * <p>
	 * Asked again before that, it does nothing, and the first listener stays: a second time
	 * round would bind the service again, while onDestroy only knows of the last binding. The
	 * first one would then keep the service running after the screen stopped it, and keep the
	 * screen with it.
	 */
	public void initIntercom(IUiClientEvent eventReceiver) {
		if (initialized) {
			Log.w(TAG, "The walkie-talkie is set up already.");
			return;
		}
		Context context = parent.get();
		if (context == null) {
			return;
		}
		initialized = true;
		Context applicationContext = context.getApplicationContext();

		uiEventListener = eventReceiver;
		intercomServiceIntent = new Intent(context, WalkietalkieBackgroundService.class);
		ContextCompat.startForegroundService(applicationContext, intercomServiceIntent);
		intercomServiceConnection = new ServiceConnection() {
			@Override
			public void onServiceConnected(ComponentName componentName, IBinder iBinder) {
				backgroundService =
						((WalkietalkieBackgroundService.LocalBinder) iBinder).getService();
				backgroundService.startIntercom(eventReceiver, configs);
				backgroundService.setUiVisible(eventReceiver, started);
				backgroundService.setRecordingState(activeState);
				// The service may have run on without a screen, as during a rotation: its buddies
				// are only told of as they change, so this screen has yet to show them.
				eventReceiver.notifyClientChange();
			}

			@Override
			public void onServiceDisconnected(ComponentName componentName) {
				backgroundService = null;
			}
		};
		serviceBound = applicationContext.bindService(intercomServiceIntent,
				intercomServiceConnection, Context.BIND_AUTO_CREATE);
	}

	public void updateConfigs() {
		if (backgroundService != null) {
			backgroundService.updateConfigs();
		}
	}

	/**
	 * Starts what the service gave up for want of a permission the user has granted since, as in
	 * the system settings. When the service is not bound yet, startIntercom does so once it is.
	 */
	public void retryWithPermissions() {
		if (backgroundService != null) {
			backgroundService.retryWithPermissions(activeState);
		}
	}

	public void onDestroy(boolean stopService) {
		initialized = false;
		WalkietalkieHandler lastState = activeState;
		activeState = null;

		// The service outlives the screen, and Android only tells it of the first unbind of its
		// life: it is told here, each time, to let go of this screen.
		boolean stateStays = backgroundService != null
				&& backgroundService.detachUi(uiEventListener, lastState, !stopService);

		Context context = parent.get();
		if (context != null && serviceBound && intercomServiceConnection != null) {
			context.getApplicationContext().unbindService(intercomServiceConnection);
			serviceBound = false;
		}
		backgroundService = null;
		intercomServiceConnection = null;
		uiEventListener = null;

		// Finished only once the recorder no longer feeds it, as in setRecordingState.
		if (lastState != null && !stateStays) {
			lastState.finish();
		}

		if (stopService && context != null && intercomServiceIntent != null) {
			context.getApplicationContext().stopService(intercomServiceIntent);
		}
		// Not kept for another onDestroy, which would stop the service of a later screen.
		intercomServiceIntent = null;
	}

	public void setRecordingState(WalkietalkieHandler newState) {
		WalkietalkieHandler previousState = activeState;
		activeState = newState;
		if (backgroundService != null) {
			backgroundService.setRecordingState(activeState);
		}

		// Finish only once the recorder feeds the new state, so the old one gets no more frames.
		if (previousState != null) {
			previousState.finish();
		}
	}

	public void onStart() {
		started = true;
		notifyUiVisible();
	}

	public void onStop() {
		started = false;
		notifyUiVisible();
	}

	private void notifyUiVisible() {
		if (backgroundService != null) {
			backgroundService.setUiVisible(uiEventListener, started);
		}
	}

	public List<Client> getUiClientList() {
		if (backgroundService == null) {
			return Collections.emptyList();
		}

		return backgroundService.getUiClientList();
	}
}
