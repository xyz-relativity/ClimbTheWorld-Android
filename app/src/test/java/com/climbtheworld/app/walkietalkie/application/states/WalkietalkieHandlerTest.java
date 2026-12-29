package com.climbtheworld.app.walkietalkie.application.states;

import static org.junit.Assert.assertFalse;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import android.content.res.Resources;
import android.graphics.PorterDuff;
import android.view.View;
import android.widget.ImageView;
import android.widget.ProgressBar;

import androidx.appcompat.app.AppCompatActivity;

import com.climbtheworld.app.R;

import org.junit.Before;
import org.junit.Test;

import java.io.ByteArrayInputStream;

public class WalkietalkieHandlerTest {
	private final AppCompatActivity screen = mock(AppCompatActivity.class);
	private final ProgressBar levelBar = mock(ProgressBar.class);
	private final ImageView mic = mock(ImageView.class);
	private PushToTalkState state;

	@Before
	public void openTheScreen() {
		Resources resources = mock(Resources.class);
		when(resources.openRawResource(anyInt())).thenReturn(new ByteArrayInputStream(new byte[0]));
		View button = mock(View.class);
		when(screen.getResources()).thenReturn(resources);
		when(screen.findViewById(R.id.progressBar)).thenReturn(levelBar);
		when(screen.findViewById(R.id.microphoneIcon)).thenReturn(mic);
		when(screen.findViewById(R.id.pushToTalkButton)).thenReturn(button);
		state = new PushToTalkState(screen);
		clearInvocations(levelBar, mic);
	}

	@Test
	public void screenShowsTheState() {
		state.showMic(1);
		state.clearEnergy();

		verify(mic).setColorFilter(1, PorterDuff.Mode.MULTIPLY);
		verify(levelBar).setProgress(0);
	}

	@Test
	public void screenLeftIsNotTouchedAgain() {
		state.leaveScreen();
		state.showMic(1);
		state.clearEnergy();

		verifyNoMoreInteractions(levelBar, mic);
	}

	@Test
	public void pushToTalkGoesWithItsButton() {
		assertFalse(state.leaveScreen());
	}
}
