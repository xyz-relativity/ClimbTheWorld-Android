package com.climbtheworld.app.walkietalkie.transport.wifi.aware;

import static com.climbtheworld.app.utils.constants.Constants.NETWORK_EXECUTOR;

import android.annotation.SuppressLint;
import android.content.Context;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.net.NetworkSpecifier;
import android.net.TransportInfo;
import android.net.wifi.aware.DiscoverySession;
import android.net.wifi.aware.PeerHandle;
import android.net.wifi.aware.WifiAwareNetworkInfo;
import android.net.wifi.aware.WifiAwareNetworkSpecifier;
import android.net.wifi.aware.WifiAwareSession;
import android.os.Handler;
import android.provider.Settings;
import android.util.Log;

import androidx.annotation.NonNull;

import com.climbtheworld.app.walkietalkie.ITransportEvents;
import com.climbtheworld.app.walkietalkie.transport.ObservableHashMap;
import com.climbtheworld.app.walkietalkie.transport.TransportUtilities;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class PubSubManager {
	private static final String TAG = PubSubManager.class.getSimpleName();
	private static final int UDP_PORT = 30183;
	private static final int MAX_BUFFER_SIZE = 256;
	private final Handler backgroundHandler;
	private final UUID instanceUUID;
	private final WifiAwareSession awareSession;
	private final ITransportEvents transportEventsListener;
	private final WifiAwareTransport wifiAwareTransport;
	private final RangingManager rangingManager;
	private final String channel;
	private final ConnectivityManager connectivityManager;
	private final Map<PeerHandle, ConnectivityManager.NetworkCallback> networkCallbacks =
			new ConcurrentHashMap<>();
	private final PeerConnectionStateMachine<PeerHandle> peerConnectionStates =
			new PeerConnectionStateMachine<>();
	private final Map<PeerHandle, Network> peerNetworks = new ConcurrentHashMap<>();
	private final Map<PeerHandle, DatagramSocket> peerSendSockets = new ConcurrentHashMap<>();
	private final Map<PeerHandle, InetAddress> peerIPv6Addresses = new ConcurrentHashMap<>();
	private final PeerRegistry<PeerHandle> peerRegistry = new PeerRegistry<>();
	private final PeerReconnector<PeerHandle> peerReconnector;
	// Held while a peer is told of, see triggerUiUpdate.
	private final Object uiUpdateLock = new Object();
	private DatagramSocket udpReceiveSocket;
	private Publisher publisher;
	private Subscriber subscriber;
	// Set by the screen's thread and read by the sessions' when they send it.
	private volatile String callsign = "";
	private ScheduledExecutorService scheduler;
	private boolean isHeartbeatRunning;
	private boolean isReceiverLoopRunning = false;
	private volatile boolean destroyed;
	// Set by the screen's thread and read by the heartbeat's, see setRangingEnabled.
	private volatile boolean rangingEnabled;

	public PubSubManager(Handler backgroundHandler, Context context,
	                     String channel,
	                     WifiAwareSession awareSession,
	                     ITransportEvents transportEventsListener,
	                     WifiAwareTransport wifiAwareTransport) {
		this.backgroundHandler = backgroundHandler;
		this.channel = channel;
		this.awareSession = awareSession;
		this.transportEventsListener = transportEventsListener;
		this.wifiAwareTransport = wifiAwareTransport;

		this.instanceUUID = computeInstanceUUID(context, channel);
		this.rangingManager = new RangingManager(context);
		this.peerReconnector = new PeerReconnector<>(new HandlerRetryScheduler(backgroundHandler),
				this::askForDataPath);

		this.connectivityManager =
				(ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
	}

	/**
	 * Stable across Wi-Fi Aware restarts, so peers recognise this device when they rediscover it.
	 * ANDROID_ID is per device and is not copied by backups or phone transfers. Hashing it with
	 * the channel keeps the ID broadcast in discovery from linking the device across channels.
	 */
	@SuppressLint("HardwareIds")
	private static UUID computeInstanceUUID(Context context, String channel) {
		String androidId = Settings.Secure.getString(context.getContentResolver(),
				Settings.Secure.ANDROID_ID);
		if (androidId == null || androidId.isEmpty()) {
			Log.w(TAG, "ANDROID_ID is unavailable; peers will see a restart as a new device.");
			return UUID.randomUUID();
		}
		return UUID.nameUUIDFromBytes(("ctw.walkietalkie." + androidId + "." + channel)
				.getBytes(StandardCharsets.UTF_8));
	}

	public RangingManager getRangingManager() {
		return rangingManager;
	}

	boolean isRangingEnabled() {
		return rangingEnabled;
	}

	/**
	 * Whether the heartbeat measures the distance to the peers. A ranging is a radio burst to
	 * each of them, and the distance is all it gives: it is only worth it while the distance is
	 * shown, not for the hours the walkie-talkie runs with its screen off. Nothing else stops
	 * with it: the peers stay known through discovery, and the heartbeat keeps sending its
	 * datagram.
	 */
	public void setRangingEnabled(boolean enabled) {
		if (rangingEnabled == enabled) {
			return;
		}
		rangingEnabled = enabled;

		Subscriber rangingSubscriber = subscriber;
		if (rangingSubscriber == null) {
			return;
		}
		if (enabled) {
			// Now, as the next heartbeat may be half a minute away.
			rangingSubscriber.requestRanging();
		} else {
			rangingSubscriber.forgetDistances();
		}
	}

	public String getCallsign() {
		return callsign;
	}

	public void setCallsign(String callsign) {
		this.callsign = callsign;
		// Each peer is told by the session that can message it: the subscriber for the peers
		// this device initiates the data path to, the publisher for those that initiated it.
		if (subscriber != null) {
			subscriber.updateCallsign();
		}
		if (publisher != null) {
			publisher.updateCallsign();
		}
	}

	public PubSubManager withCallsign(String callsign) {
		setCallsign(callsign);
		return this;
	}

	public WifiAwareSession getAwareSession() {
		return awareSession;
	}

	public String getEncryptionKey() {
		return ChannelKeys.encryptionKey(
				TransportUtilities.computeDigest("ctw.walkietalkie." + channel));
	}

	public String getServiceName() {
		return ChannelKeys.serviceName(getEncryptionKey());
	}

	public void startPubSub() {
		publisher = new Publisher(this);
		publisher.startPublishing(backgroundHandler);

		subscriber = new Subscriber(this);
		subscriber.startSubscribing(backgroundHandler);

		startHeartbeat();
	}

	public void onDestroy() {
		destroyed = true;
		peerReconnector.close();
		teardownAllChannels();
		stopHeartbeat();
		for (PubSubID peer : peerRegistry.clear()) {
			triggerUiUpdate(peer, ObservableHashMap.MapEvent.REMOVED);
		}

		if (publisher != null) {
			publisher.onDestroy();
		}

		if (subscriber != null) {
			subscriber.onDestroy();
		}
	}

	protected synchronized void startHeartbeat() {
		if (isHeartbeatRunning) return;

		// Create a single-threaded scheduler
		scheduler = Executors.newSingleThreadScheduledExecutor();
		isHeartbeatRunning = true;

		// Periodically keep the data paths busy and, while it is shown, refresh the distance to
		// the peers, see Subscriber#onHeartBeat.
		scheduler.scheduleWithFixedDelay(new Runnable() {
			@Override
			public void run() {
				try {
					if (publisher != null) {
						publisher.onHeartBeat();
					}

					if (subscriber != null) {
						subscriber.onHeartBeat();
					}

					// Wi-Fi Aware tears down data paths that stay idle; the receiver drops this.
					sendData(new byte[0]);
				} catch (Exception e) {
					Log.e(TAG, "Heartbeat task execution failed", e);
				}
			}
		}, 10 + new Random().nextInt(5), 20 + new Random().nextInt(10), TimeUnit.SECONDS);
	}

	private synchronized void stopHeartbeat() {
		if (!isHeartbeatRunning || scheduler == null) return;

		// Cancels the beats to come without waiting for one under way, as this runs on the main
		// thread. A beat finishing late finds the data paths already torn down by onDestroy and
		// sends nothing, and the manager that replaces this one has its own scheduler.
		scheduler.shutdown();

		isHeartbeatRunning = false;
	}

	/**
	 * Sends the data to every peer with a data path: the voice, from the audio worker, and the
	 * heartbeat's datagram, from its scheduler.
	 * <p>
	 * It does not take the manager's monitor, which the setup and the teardown of every peer's
	 * sockets take: a send waits for as long as the socket's buffer is full, and the peers found,
	 * lost or recovered meanwhile would wait with it. The sockets and the addresses are read from
	 * concurrent maps instead. A peer torn down during the loop is either skipped or has its
	 * socket closed under the send, which then fails as a send to a peer out of reach does. The
	 * voice all comes from one thread, so each peer still gets it in the order it was recorded.
	 */
	public void sendData(byte[] data) {
		if (peerSendSockets.isEmpty()) {
			Log.w(TAG, "Drop voice packet: No active client data channels connected.");
			return;
		}

		for (Map.Entry<PeerHandle, DatagramSocket> entry : peerSendSockets.entrySet()) {
			PeerHandle peer = entry.getKey();
			DatagramSocket socket = entry.getValue();
			InetAddress targetAddress = peerIPv6Addresses.get(peer);

			if (socket != null && targetAddress != null && !socket.isClosed()) {
				try {
					DatagramPacket packet =
							new DatagramPacket(data, data.length, targetAddress, UDP_PORT);
					socket.send(packet);
				} catch (Exception e) {
					if (socket.isClosed()) {
						// Torn down during the send: nothing failed that a recovery is not
						// already taking care of.
						Log.d(TAG, "Drop voice packet: data channel closed meanwhile: " + peer);
					} else {
						Log.e(TAG, "Failed sending voice packet to client session: " + peer, e);
					}
				}
			}
		}
	}

	public void onSubscriberPublisherChanged(PeerHandle peerHandle, PubSubID uuid,
	                                         ObservableHashMap.MapEvent event) {
		onPeerChanged("Publisher", PeerRegistry.Role.SUBSCRIBE, peerHandle, uuid, event, false);
	}

	public void onPublisherSubscriberChanged(PeerHandle peerHandle, PubSubID uuid,
	                                         ObservableHashMap.MapEvent event) {
		onPeerChanged("Subscriber", PeerRegistry.Role.PUBLISH, peerHandle, uuid, event, true);
	}

	/**
	 * A peer found, changed or lost by this side's session of the role.
	 *
	 * @param opensNetwork whether this side opens the data path to a peer found, as the publisher
	 *                     does
	 */
	private void onPeerChanged(String peerKind, PeerRegistry.Role role, PeerHandle peerHandle,
	                           PubSubID uuid, ObservableHashMap.MapEvent event,
	                           boolean opensNetwork) {
		Log.d(TAG, peerKind + " " + uuid.callsign + " has " + event + ": " + uuid.uuid);
		if (destroyed) {
			return;
		}

		if (event == ObservableHashMap.MapEvent.REMOVED) {
			applyRegistryChange(peerRegistry.lose(peerHandle));
			return;
		}

		PeerRegistry.Change<PeerHandle> change = peerRegistry.register(role, peerHandle, uuid);
		applyRegistryChange(change);
		peerConnectionStates.markDiscovered(peerHandle);
		if (opensNetwork) {
			initiateNetworkStack(peerHandle, publisher.getDiscoverySession(), true);
		}
		// As the registry holds the peer, not as the session reported it: the subscriber only
		// knows the callsign the peer was discovered with, see PeerRegistry#register.
		triggerUiUpdate(change.peer, change.newPeer ? ObservableHashMap.MapEvent.ADDED :
				ObservableHashMap.MapEvent.UPDATED);
	}

	/**
	 * The callsign a peer has now, as its publisher told our subscriber. Only what is shown of
	 * the peer changes: its data path and its handles are left alone, unlike with a peer
	 * reported by onPeerChanged.
	 */
	void onPeerCallsign(PeerHandle peerHandle, String callsign) {
		if (destroyed) {
			return;
		}

		PubSubID peer = peerRegistry.updateCallsign(peerHandle, callsign);
		if (peer == null) {
			Log.d(TAG, "Ignoring the callsign of a peer that is no longer known");
			return;
		}
		Log.d(TAG, "Peer " + peer.uuid + " has the callsign: " + peer.callsign);
		triggerUiUpdate(peer, ObservableHashMap.MapEvent.UPDATED);
	}

	private void applyRegistryChange(PeerRegistry.Change<PeerHandle> change) {
		for (PeerHandle staleHandle : change.staleHandles) {
			Log.d(TAG, "Dropping stale peer handle: " + staleHandle);
			peerReconnector.stop(staleHandle);
			teardownSinglePeerChannel(staleHandle);
			publisher.forgetPeer(staleHandle);
			subscriber.forgetPeer(staleHandle);
		}
		for (PubSubID lostPeer : change.lostPeers) {
			triggerUiUpdate(lostPeer, ObservableHashMap.MapEvent.REMOVED);
		}
	}

	void onDiscoverySessionTerminated(String role) {
		wifiAwareTransport.requestRecovery(this, role + " discovery session terminated");
	}

	// Builder#setPmk is API 30+; WifiAwareTransport does not start below that.
	@SuppressLint("NewApi")
	private void initiateNetworkStack(PeerHandle peerHandle,
	                                  DiscoverySession discoverySession,
	                                  boolean isPublisher) {
		if (!peerConnectionStates.beginRequest(peerHandle)) {
			PeerConnectionStateMachine.State state = peerConnectionStates.getState(peerHandle);
			Log.d(TAG, "Skipping duplicate network request for peer in state: " + state);
			if (isPublisher && state == PeerConnectionStateMachine.State.REQUESTING) {
				// The initiator asked again, so its last attempt never reached this pending
				// request: without a new READY it would wait forever.
				publisher.onNetworkReady(peerHandle);
			}
			return;
		}

		Log.d(TAG, "Starting network stack. Is Publisher:" + isPublisher);

		NetworkRequest networkRequest;
		try {
			NetworkSpecifier networkSpecifier;
			if (isPublisher) {
				networkSpecifier =
						new WifiAwareNetworkSpecifier.Builder(discoverySession,
								peerHandle)
								.setPmk(ChannelKeys.pmk(getEncryptionKey()))
								.setPort(UDP_PORT)
								.build();
			} else {
				networkSpecifier =
						new WifiAwareNetworkSpecifier.Builder(discoverySession,
								peerHandle)
								.setPmk(ChannelKeys.pmk(getEncryptionKey()))
								.build();
			}
			networkRequest = new NetworkRequest.Builder()
					.addTransportType(NetworkCapabilities.TRANSPORT_WIFI_AWARE)
					.setNetworkSpecifier(networkSpecifier)
					.build();
		} catch (RuntimeException e) {
			peerConnectionStates.requestFailed(peerHandle);
			Log.e(TAG, "Unable to build Wi-Fi Aware network request", e);
			return;
		}

		ConnectivityManager.NetworkCallback callback =
				new ConnectivityManager.NetworkCallback() {
					@Override
					public void onAvailable(@NonNull Network network) {
						if (networkCallbacks.get(peerHandle) != this ||
								!peerConnectionStates.markAvailable(peerHandle)) {
							Log.d(TAG, "Ignoring stale or duplicate network availability " +
									"callback");
							return;
						}

						Log.d(TAG, "Network available. Is Publisher:" + isPublisher);
						// Only the sockets to the peer go through its network, see
						// setupUdpSocketsForPeer. The whole app is not bound to it: the network
						// only reaches the peer, so the map tiles, the downloads and the uploads
						// would find no internet for as long as a peer is connected.
						peerNetworks.put(peerHandle, network);
						setupUdpSocketsForPeer(peerHandle, network);
					}

					@Override
					public void onBlockedStatusChanged(@NonNull Network network, boolean blocked) {
						Log.d(TAG, "Network blocked status changed. Is Publisher:" + isPublisher);
					}

					@Override
					public void onCapabilitiesChanged(@NonNull Network network,
					                                  @NonNull
					                                  NetworkCapabilities networkCapabilities) {
						if (networkCallbacks.get(peerHandle) != this) {
							Log.d(TAG, "Ignoring stale network capabilities callback");
							return;
						}

						Log.d(TAG, "Network capabilities changed. Is Publisher:" + isPublisher);
						// The system calls this on its own connectivity thread, where an exception
						// would crash the app. Without the peer's address nothing is sent to it,
						// see sendData, until a later change of the capabilities brings it.
						TransportInfo transportInfo = networkCapabilities.getTransportInfo();
						if (!(transportInfo instanceof WifiAwareNetworkInfo)) {
							Log.w(TAG, "No Wi-Fi Aware info on the data path yet: " +
									transportInfo);
							return;
						}
						InetAddress peerAddress =
								((WifiAwareNetworkInfo) transportInfo).getPeerIpv6Addr();
						if (peerAddress == null) {
							Log.w(TAG, "No peer address on the data path yet");
							return;
						}
						if (!peerAddress.equals(peerIPv6Addresses.put(peerHandle, peerAddress))) {
							onDataPathChanged(peerHandle);
						}
					}

					@Override
					public void onLinkPropertiesChanged(@NonNull Network network,
					                                    @NonNull LinkProperties linkProperties) {
						Log.d(TAG, "Network properties changed. Is Publisher:" + isPublisher);
					}

					@Override
					public void onLosing(@NonNull Network network, int maxMsToLive) {
						Log.d(TAG, "Network losing. Is Publisher:" + isPublisher);
					}

					@Override
					public void onLost(@NonNull Network network) {
						if (networkCallbacks.get(peerHandle) != this) {
							Log.d(TAG, "Ignoring stale network loss callback");
							return;
						}

						Log.d(TAG, "Network lost. Is Publisher:" + isPublisher);
						handlePeerPathFailure(peerHandle, isPublisher,
								"Wi-Fi Aware data path lost");
					}

					@Override
					public void onReserved(@NonNull NetworkCapabilities networkCapabilities) {
						Log.d(TAG, "Network reserved. Is Publisher:" + isPublisher);
					}

					@Override
					public void onUnavailable() {
						if (networkCallbacks.get(peerHandle) != this) {
							Log.d(TAG, "Ignoring stale network unavailable callback");
							return;
						}

						Log.d(TAG, "Network unavailable. Is Publisher:" + isPublisher);
						handlePeerPathFailure(peerHandle, isPublisher,
								"Wi-Fi Aware data path unavailable");
					}
				};

		networkCallbacks.put(peerHandle, callback);
		try {
			connectivityManager.requestNetwork(networkRequest, callback);
		} catch (RuntimeException e) {
			networkCallbacks.remove(peerHandle, callback);
			peerConnectionStates.requestFailed(peerHandle);
			Log.e(TAG, "Unable to request Wi-Fi Aware network", e);
			return;
		}

		if (isPublisher) {
			publisher.onNetworkReady(peerHandle);
		}
	}

	private void handlePeerPathFailure(PeerHandle peerHandle, boolean isPublisher,
	                                   String reason) {
		Log.w(TAG, "Recovering peer after: " + reason);
		teardownSinglePeerChannel(peerHandle);
		if (isPublisher || destroyed) {
			return;
		}
		peerReconnector.onPathFailed(peerHandle);
	}

	/**
	 * Asks the peer again for the data path this device initiates to it, for as long as the peer
	 * is known and has none. It is asked even while a path is requested here: the peer may have
	 * given up its side of it, and otherwise only repeats that it is ready.
	 *
	 * @return whether to ask again later
	 */
	private boolean askForDataPath(PeerHandle peerHandle) {
		// Waits for a setup of the peer's sockets under way, as it may still fail.
		synchronized (this) {
			if (destroyed || peerSendSockets.containsKey(peerHandle)) {
				return false;
			}
		}
		return subscriber.retryConnection(peerHandle);
	}

	/** The subscriber found the peer and asked it for a data path, see PeerReconnector. */
	void onDataPathAsked(PeerHandle peerHandle) {
		peerReconnector.onAsked(peerHandle);
	}

	private void setupUdpSocketsForPeer(PeerHandle peerHandle, Network network) {
		NETWORK_EXECUTOR.execute(() -> {
			synchronized (this) {
				if (peerConnectionStates.getState(peerHandle) !=
						PeerConnectionStateMachine.State.AVAILABLE ||
						!network.equals(peerNetworks.get(peerHandle))) {
					Log.d(TAG, "Ignoring socket setup for a stale peer network");
					return;
				}

				try {
					DatagramSocket sendSocket = new DatagramSocket();
					network.bindSocket(sendSocket);
					peerSendSockets.put(peerHandle, sendSocket);
					wifiAwareTransport.onDataPathStatusChanged(this, true);

					Log.d(TAG, "Outbound socket locked securely for client: " + peerHandle);

					if (!isReceiverLoopRunning || udpReceiveSocket == null ||
							udpReceiveSocket.isClosed()) {
						if (udpReceiveSocket != null) {
							udpReceiveSocket.close();
						}
						udpReceiveSocket = new DatagramSocket(UDP_PORT);
						network.bindSocket(udpReceiveSocket);
						startReceiverEngine();
					}
					peerReconnector.stop(peerHandle);
					onDataPathChanged(peerHandle);
				} catch (Exception e) {
					// Another path is still asked for: by this side, whose asks only stop once the
					// sockets are there, or by the peer, which loses the path given up here.
					Log.e(TAG, "Error initializing socket allocations for client handle", e);
					teardownSinglePeerChannel(peerHandle);
				}
			}
		});
	}

	private void teardownAllChannels() {
		stopReceiverEngine();
		for (PeerHandle peer : networkCallbacks.keySet()) {
			teardownSinglePeerChannel(peer);
		}
		networkCallbacks.clear();
		peerConnectionStates.clear();
		peerNetworks.clear();
		peerSendSockets.clear();
		peerIPv6Addresses.clear();
	}

	private synchronized void teardownSinglePeerChannel(PeerHandle targetPeer) {
		Log.d(TAG, "Cleaning standalone channel descriptors for client session: " + targetPeer);
		ConnectivityManager.NetworkCallback callback = networkCallbacks.remove(targetPeer);
		if (callback != null) {
			try {
				connectivityManager.unregisterNetworkCallback(callback);
			} catch (Exception e) {
				Log.e(TAG, "Error unregistering standalone client callback network hook", e);
			}
		}
		peerConnectionStates.remove(targetPeer);
		peerNetworks.remove(targetPeer);
		peerIPv6Addresses.remove(targetPeer);
		DatagramSocket socket = peerSendSockets.remove(targetPeer);
		if (socket != null) {
			try {
				socket.close();
			} catch (Exception e) {
				Log.e(TAG, "Failed closing specific destination channel socket context", e);
			}
			onDataPathChanged(targetPeer);
		}
		if (peerSendSockets.isEmpty()) {
			stopReceiverEngine();
			wifiAwareTransport.onDataPathStatusChanged(this, false);
		}
	}

	private void startReceiverEngine() {
		isReceiverLoopRunning = true;

		NETWORK_EXECUTOR.execute(() -> {
			byte[] receiveBuffer = new byte[MAX_BUFFER_SIZE];
			Log.d(TAG, "Shared UDP Inbound Voice worker loop is listening on port: " + UDP_PORT);

			while (isReceiverLoopRunning && udpReceiveSocket != null &&
					!udpReceiveSocket.isClosed()) {
				try {
					DatagramPacket packet = new DatagramPacket(receiveBuffer,
							receiveBuffer.length);
					udpReceiveSocket.receive(packet);

					int dataLength = packet.getLength();
					if (dataLength > 0) {
						UUID clientUUID = findClientUUID(packet.getAddress());
						if (clientUUID == null) {
							Log.w(TAG, "Dropping voice packet from unknown peer address: "
									+ packet.getAddress());
							continue;
						}

						byte[] voicePayload = new byte[dataLength];
						System.arraycopy(packet.getData(), 0, voicePayload, 0, dataLength);
						if (transportEventsListener != null) {
							transportEventsListener.onData(clientUUID, voicePayload);
						}
					}
				} catch (Exception e) {
					if (isReceiverLoopRunning) {
						Log.e(TAG, "Error encountered during multi-peer inbound buffer parsing",
								e);
					}
				}
			}
		});
	}

	private synchronized void stopReceiverEngine() {
		isReceiverLoopRunning = false;
		if (udpReceiveSocket != null) {
			try {
				udpReceiveSocket.close();
			} catch (Exception e) {
				Log.e(TAG, "Error during fallback receiver infrastructure termination", e);
			}
			udpReceiveSocket = null;
		}
	}

	private UUID findClientUUID(InetAddress sourceAddress) {
		for (Map.Entry<PeerHandle, InetAddress> entry : peerIPv6Addresses.entrySet()) {
			if (sourceAddress.equals(entry.getValue())) {
				return peerRegistry.getUUID(entry.getKey());
			}
		}
		return null;
	}

	/**
	 * Tells of a peer as it is now. Whether it is connected is read here, under the lock, rather
	 * than given: the peers' updates come from several threads, and one of them may otherwise
	 * tell of a data path that is gone after the update telling so.
	 */
	private void triggerUiUpdate(PubSubID peer, ObservableHashMap.MapEvent event) {
		synchronized (uiUpdateLock) {
			transportEventsListener.onClientEvent(wifiAwareTransport,
					new ITransportEvents.TransportPeer(peer.uuid, peer.callsign,
							peer.distanceMeters,
							peerRegistry.hasHandle(peer.uuid, this::hasDataPath)),
					toClientEvent(event));
		}
	}

	private static ITransportEvents.ClientEvent toClientEvent(ObservableHashMap.MapEvent event) {
		switch (event) {
			case ADDED:
				return ITransportEvents.ClientEvent.CONNECT;
			case REMOVED:
				return ITransportEvents.ClientEvent.DISCONNECT;
			default:
				return ITransportEvents.ClientEvent.UPDATE;
		}
	}

	/** Whether voice can go to the peer and come from it: both need its address too. */
	private boolean hasDataPath(PeerHandle peerHandle) {
		return peerSendSockets.containsKey(peerHandle)
				&& peerIPv6Addresses.containsKey(peerHandle);
	}

	/**
	 * Tells of the peer again, its data path being there or gone since. Not from the caller,
	 * which may hold the manager's monitor.
	 */
	private void onDataPathChanged(PeerHandle peerHandle) {
		backgroundHandler.post(() -> {
			// Together, so that a peer lost meanwhile is not told of again after its removal.
			synchronized (uiUpdateLock) {
				PubSubID peer = peerRegistry.get(peerHandle);
				if (peer != null) {
					triggerUiUpdate(peer, ObservableHashMap.MapEvent.UPDATED);
				}
			}
		});
	}

	public UUID getInstaceUUID() {
		return instanceUUID;
	}

	public void onNetworkReady(PeerHandle peerHandle) {
		initiateNetworkStack(peerHandle, subscriber.getDiscoverySession(), false);
	}
}
