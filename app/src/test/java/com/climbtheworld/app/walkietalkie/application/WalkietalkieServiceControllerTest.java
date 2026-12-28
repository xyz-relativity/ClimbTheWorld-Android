package com.climbtheworld.app.walkietalkie.application;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.content.Context;
import android.content.ServiceConnection;

import androidx.core.content.ContextCompat;

import com.climbtheworld.app.configs.Configs;
import com.climbtheworld.app.walkietalkie.application.states.WalkietalkieHandler;

import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

public class WalkietalkieServiceControllerTest {
	private final Context context = mock(Context.class);
	private final WalkietalkieBackgroundService service = mock(WalkietalkieBackgroundService.class);
	private final WalkietalkieHandler state = mock(WalkietalkieHandler.class);
	private final IUiClientEvent screen = mock(IUiClientEvent.class);
	private final WalkietalkieServiceController controller =
			new WalkietalkieServiceController(context, mock(Configs.class));

	@Before
	public void openTheScreen() {
		when(context.getApplicationContext()).thenReturn(context);
		when(context.getPackageName()).thenReturn("app");
		when(context.bindService(any(), any(ServiceConnection.class), anyInt())).thenReturn(true);
		WalkietalkieBackgroundService.LocalBinder binder =
				mock(WalkietalkieBackgroundService.LocalBinder.class);
		when(binder.getService()).thenReturn(service);

		controller.setRecordingState(state);
		// Starts the service, which there is none of here.
		try (MockedStatic<ContextCompat> ignored = mockStatic(ContextCompat.class)) {
			controller.initIntercom(screen);
		}
		ArgumentCaptor<ServiceConnection> connection =
				ArgumentCaptor.forClass(ServiceConnection.class);
		verify(context).bindService(any(), connection.capture(), anyInt());
		connection.getValue().onServiceConnected(null, binder);
	}

	@Test
	public void stateTheServiceKeepsCarriesOnWithoutTheScreen() {
		when(service.detachUi(screen, state, true)).thenReturn(true);

		controller.onDestroy(false);

		verify(state, never()).finish();
		verify(context, never()).stopService(any());
	}

	@Test
	public void stateTheServiceDoesNotKeepIsFinished() {
		when(service.detachUi(screen, state, true)).thenReturn(false);

		controller.onDestroy(false);

		verify(state).finish();
	}

	@Test
	public void nothingIsLeftToTheServiceAsTheWalkieTalkieIsClosed() {
		controller.onDestroy(true);

		verify(service).detachUi(eq(screen), eq(state), eq(false));
		verify(state).finish();
		verify(context).stopService(any());
	}
}
