package com.climbtheworld.app.walkietalkie;

import java.util.UUID;

public interface ITransportEvents {
	void onClientEvent(ITransportLayer transport, TransportPeer peer, ClientEvent event);

	void onData(UUID clientUUID, byte[] data);

	void onLayerStatusChanged(ITransportLayer transport, ITransportLayer.LayerStatus status);

	enum ClientEvent {
		CONNECT, UPDATE, DISCONNECT
	}

	class TransportPeer {
		public UUID clientUUID;
		public String callsign;
		public double distanceMeters;
		// Whether voice can go to the peer and come from it: one found is not connected yet.
		public boolean connected;

		public TransportPeer(UUID clientUUID, String callsign, double distanceMeters,
		                     boolean connected) {
			this.clientUUID = clientUUID;
			this.callsign = callsign;
			this.distanceMeters = distanceMeters;
			this.connected = connected;
		}
	}
}
