package com.climbtheworld.app.walkietalkie.application;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.climbtheworld.app.walkietalkie.ClientType;
import com.climbtheworld.app.walkietalkie.ITransportLayer;
import com.climbtheworld.app.walkietalkie.ITransportLayer.LayerStatus;

import org.junit.Test;

public class ClientTest {
	private static Client buddyOf(LayerStatus transportStatus) {
		ITransportLayer transport = mock(ITransportLayer.class);
		when(transport.getType()).thenReturn(ClientType.WIFI_AWARE);
		when(transport.getLayerStatus()).thenReturn(transportStatus);
		return new Client("id", "buddy", transport);
	}

	@Test
	public void buddyIsNotConnectedUntilToldSo() {
		assertFalse(buddyOf(LayerStatus.GREEN).connected);
	}

	@Test
	public void statusIsTheBuddysOwnWhateverTheOthersHave() {
		// Green for the transport is another buddy connected, yellow is none yet.
		for (LayerStatus transportStatus : new LayerStatus[]{LayerStatus.GREEN,
				LayerStatus.YELLOW}) {
			assertEquals(LayerStatus.GREEN,
					buddyOf(transportStatus).withConnected(true).getStatus());
			assertEquals(LayerStatus.YELLOW,
					buddyOf(transportStatus).withConnected(false).getStatus());
		}
	}

	@Test
	public void failedTransportShowsOnEveryBuddy() {
		assertEquals(LayerStatus.RED, buddyOf(LayerStatus.RED).withConnected(true).getStatus());
	}
}
