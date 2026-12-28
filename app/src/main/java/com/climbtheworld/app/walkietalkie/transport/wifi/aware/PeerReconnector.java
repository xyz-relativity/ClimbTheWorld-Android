package com.climbtheworld.app.walkietalkie.transport.wifi.aware;

import java.util.HashMap;
import java.util.Map;

/**
 * Keeps asking each peer for a data path until there is one, or until the peer is gone.
 * <p>
 * Asking once is not enough, however often the message itself is sent again. A peer out of reach
 * for a moment gets none of them, and Android may never report it lost and found again, which is
 * all that would start over. A peer that did get the message ignores it while it has yet to
 * notice that the last path is gone, and its answer may be lost too.
 * <p>
 * The asks come at growing intervals, as each is a radio message to a peer that may stay out of
 * reach for long.
 */
final class PeerReconnector<P> {
	// The peer was in reach a moment ago, so it is asked again soon.
	static final long AFTER_FAILURE_MS = 1_000;
	// Leaves time for the message to be sent again and for an answered ask to give a path.
	static final long FIRST_INTERVAL_MS = 4_000;
	// How long a peer back in reach may wait to be heard again.
	static final long MAX_INTERVAL_MS = 16_000;

	interface Asker<P> {
		/**
		 * Asks the peer for a data path, if it still has none.
		 *
		 * @return whether the peer is to be asked again later
		 */
		boolean ask(P peer);
	}

	private final ReliableMessageSender.Scheduler scheduler;
	private final Asker<P> asker;
	private final Map<P, Loop> loops = new HashMap<>();
	private boolean closed;

	PeerReconnector(ReliableMessageSender.Scheduler scheduler, Asker<P> asker) {
		this.scheduler = scheduler;
		this.asker = asker;
	}

	/** The peer was just asked for a path, as it was found: asks again unless it gets one. */
	void onAsked(P peer) {
		start(peer, FIRST_INTERVAL_MS, nextInterval(FIRST_INTERVAL_MS));
	}

	/** The path to the peer was lost, or could not be made: asks for another. */
	void onPathFailed(P peer) {
		start(peer, AFTER_FAILURE_MS, FIRST_INTERVAL_MS);
	}

	/** The peer has its path, or is gone. */
	synchronized void stop(P peer) {
		Loop loop = loops.remove(peer);
		if (loop != null) {
			scheduler.cancel(loop);
		}
	}

	synchronized void close() {
		closed = true;
		for (Loop loop : loops.values()) {
			scheduler.cancel(loop);
		}
		loops.clear();
	}

	private synchronized void start(P peer, long delayMillis, long nextInterval) {
		if (closed) {
			return;
		}
		stop(peer);
		Loop loop = new Loop(peer, nextInterval);
		loops.put(peer, loop);
		schedule(loop, delayMillis);
	}

	private void schedule(Loop loop, long delayMillis) {
		if (!scheduler.schedule(loop, delayMillis)) {
			loops.remove(loop.peer);
		}
	}

	private synchronized boolean isCurrent(Loop loop) {
		return loops.get(loop.peer) == loop;
	}

	private static long nextInterval(long interval) {
		return Math.min(interval * 2, MAX_INTERVAL_MS);
	}

	private final class Loop implements Runnable {
		private final P peer;
		private long interval;

		private Loop(P peer, long interval) {
			this.peer = peer;
			this.interval = interval;
		}

		@Override
		public void run() {
			if (!isCurrent(this)) {
				return;
			}
			// Without the lock: the asker takes locks of its own, which are held as the other
			// methods are called.
			boolean askAgain = asker.ask(peer);
			synchronized (PeerReconnector.this) {
				if (!isCurrent(this)) {
					// Stopped, or started over, meanwhile.
					return;
				}
				if (!askAgain) {
					loops.remove(peer);
					return;
				}
				schedule(this, interval);
				interval = nextInterval(interval);
			}
		}
	}
}
