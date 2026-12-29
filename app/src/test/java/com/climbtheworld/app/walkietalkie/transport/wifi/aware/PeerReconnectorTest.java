package com.climbtheworld.app.walkietalkie.transport.wifi.aware;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class PeerReconnectorTest {
	private final ManualScheduler scheduler = new ManualScheduler();
	// When each ask was made, as "<peer>@<time in ms>".
	private final List<String> asks = new ArrayList<>();
	// The peers that have a path or are gone, which are not to be asked again.
	private final Set<String> settled = new HashSet<>();
	private Runnable duringAsk = () -> {
	};
	private final PeerReconnector<String> reconnector = new PeerReconnector<>(scheduler, peer -> {
		if (settled.contains(peer)) {
			return false;
		}
		asks.add(peer + "@" + scheduler.now);
		duringAsk.run();
		return true;
	});

	@Test
	public void failedPathIsAskedForAtGrowingIntervalsWithoutGivingUp() {
		reconnector.onPathFailed("peer");
		scheduler.runUntil(65_000);

		assertEquals(Arrays.asList("peer@1000", "peer@5000", "peer@13000", "peer@29000",
				"peer@45000", "peer@61000"), asks);

		// Still there an hour later.
		asks.clear();
		scheduler.runUntil(3_600_000);
		assertEquals((3_600_000 - 65_000) / PeerReconnector.MAX_INTERVAL_MS, asks.size(), 1);
	}

	@Test
	public void peerAskedAsItWasFoundIsLeftTimeToAnswer() {
		reconnector.onAsked("peer");
		scheduler.runUntil(30_000);

		assertEquals(Arrays.asList("peer@4000", "peer@12000", "peer@28000"), asks);
	}

	@Test
	public void peerWithItsPathIsNotAskedAgain() {
		reconnector.onPathFailed("peer");
		scheduler.runUntil(2_000);
		reconnector.stop("peer");
		scheduler.runUntil(100_000);

		assertEquals(Collections.singletonList("peer@1000"), asks);
		assertEquals(0, scheduler.pending());
	}

	@Test
	public void loopEndsOnceThereIsNothingToAsk() {
		reconnector.onPathFailed("peer");
		scheduler.runUntil(2_000);
		settled.add("peer");
		scheduler.runUntil(100_000);

		assertEquals(Collections.singletonList("peer@1000"), asks);
		assertEquals(0, scheduler.pending());
	}

	@Test
	public void newFailureStartsOverWithoutASecondLoop() {
		reconnector.onPathFailed("peer");
		scheduler.runUntil(30_000);
		asks.clear();

		reconnector.onPathFailed("peer");
		assertEquals(1, scheduler.pending());
		scheduler.runUntil(36_000);

		assertEquals(Arrays.asList("peer@31000", "peer@35000"), asks);
	}

	@Test
	public void peersAreAskedApart() {
		reconnector.onPathFailed("near");
		reconnector.onPathFailed("far");
		scheduler.runUntil(1_000);
		reconnector.stop("near");
		scheduler.runUntil(5_000);

		assertEquals(Arrays.asList("near@1000", "far@1000", "far@5000"), asks);
	}

	@Test
	public void peerStoppedDuringTheAskIsNotAskedAgain() {
		duringAsk = () -> reconnector.stop("peer");
		reconnector.onPathFailed("peer");
		scheduler.runUntil(100_000);

		assertEquals(Collections.singletonList("peer@1000"), asks);
		assertEquals(0, scheduler.pending());
	}

	@Test
	public void failureDuringTheAskStartsOverWithoutASecondLoop() {
		duringAsk = () -> {
			duringAsk = () -> {
			};
			reconnector.onPathFailed("peer");
		};
		reconnector.onPathFailed("peer");
		scheduler.runUntil(7_000);

		assertEquals(Arrays.asList("peer@1000", "peer@2000", "peer@6000"), asks);
		assertEquals(1, scheduler.pending());
	}

	@Test
	public void closingEndsEveryLoopForGood() {
		reconnector.onPathFailed("one");
		reconnector.onAsked("other");
		reconnector.close();
		reconnector.onPathFailed("late");
		reconnector.onAsked("late");
		scheduler.runUntil(100_000);

		assertEquals(Collections.emptyList(), asks);
		assertEquals(0, scheduler.pending());
	}

	@Test
	public void peerCanBeAskedAgainAfterASchedulerRefused() {
		scheduler.refuse = true;
		reconnector.onPathFailed("peer");
		scheduler.refuse = false;
		reconnector.onPathFailed("peer");
		scheduler.runUntil(1_000);

		assertEquals(Collections.singletonList("peer@1000"), asks);
	}

	/** Runs the tasks by a clock of its own, in the order they are due. */
	private static final class ManualScheduler implements ReliableMessageSender.Scheduler {
		private static final class Entry {
			private final Runnable task;
			private final long dueAt;

			private Entry(Runnable task, long dueAt) {
				this.task = task;
				this.dueAt = dueAt;
			}
		}

		private final List<Entry> entries = new ArrayList<>();
		private long now;
		private boolean refuse;

		@Override
		public boolean schedule(Runnable task, long delayMillis) {
			if (refuse) {
				return false;
			}
			entries.add(new Entry(task, now + delayMillis));
			return true;
		}

		@Override
		public void cancel(Runnable task) {
			entries.removeIf(entry -> entry.task == task);
		}

		private int pending() {
			return entries.size();
		}

		private void runUntil(long time) {
			while (true) {
				Entry next = null;
				for (Entry entry : entries) {
					if (entry.dueAt <= time && (next == null || entry.dueAt < next.dueAt)) {
						next = entry;
					}
				}
				if (next == null) {
					now = time;
					return;
				}
				entries.remove(next);
				now = next.dueAt;
				next.task.run();
			}
		}
	}
}
