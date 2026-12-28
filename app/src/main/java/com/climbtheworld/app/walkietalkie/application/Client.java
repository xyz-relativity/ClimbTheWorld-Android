package com.climbtheworld.app.walkietalkie.application;

import com.climbtheworld.app.walkietalkie.ITransportLayer;

import java.util.Comparator;
import java.util.TreeSet;

public class Client {
	public final String clientUUID;
	public String callSign = "";
	public TreeSet<ITransportLayer> transportClientSet =
			new TreeSet<>(Comparator.comparing(ITransportLayer::getType));
	public double distanceMeters = -1;
	public boolean connected;

	public Client(String clientUUID, String callSign, ITransportLayer client) {
		this.clientUUID = clientUUID;
		this.callSign = callSign;
		this.transportClientSet.add(client);
	}

	public Client withDistance(double distanceMeters) {
		this.distanceMeters = distanceMeters;
		return this;
	}

	public Client withConnected(boolean connected) {
		this.connected = connected;
		return this;
	}

	/**
	 * The status of this buddy. The transport's own only says whether it reaches any of them, so
	 * it is only shown when it reaches none, having failed or not started.
	 */
	public ITransportLayer.LayerStatus getStatus() {
		ITransportLayer.LayerStatus transportStatus = transportClientSet.first().getLayerStatus();
		if (transportStatus == ITransportLayer.LayerStatus.RED
				|| transportStatus == ITransportLayer.LayerStatus.GRAY) {
			return transportStatus;
		}
		return connected ? ITransportLayer.LayerStatus.GREEN : ITransportLayer.LayerStatus.YELLOW;
	}

	public void onDestroy() {
	}
}
