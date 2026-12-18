package com.climbtheworld.app.map.widget.climbing;

import com.climbtheworld.app.storage.database.ClimbingTags;
import com.climbtheworld.app.storage.database.GeoNode;
import com.climbtheworld.app.storage.database.OsmEntity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;

/**
 * Which route the pin of a start shows, where several routes start, see RouteWay.Start: the one
 * the user stepped to with the arrows beside its head, see RouteStartPins, the same in every
 * view, until the app is closed. At first, and while the display filters leave it out, the first
 * of those they let through, the easiest. The arrows step only through those, round and round as
 * a carousel: after the last comes the first again. Behind its head stand those of the others, in
 * the order the right arrow brings them, see Shown.behind.
 */
public final class RouteStartPicks {
	private static final RouteStartPicks SHARED = new RouteStartPicks();

	// The route picked at each start, by the ID of its node, see key.
	private final Map<Long, String> picks = new ConcurrentHashMap<>();
	private final List<Runnable> listeners = new CopyOnWriteArrayList<>();

	// The views share one, see shared.
	RouteStartPicks() {
	}

	/**
	 * What the pin of a start shows.
	 *
	 * @param index  of the route it shows, in RouteWay.Start.routes and pins
	 * @param behind the others the arrows step to, whose heads stand behind its own: the one
	 *               after it nearest, which the right arrow brings, and so on round the carousel,
	 *               the one before it, which the left arrow brings, farthest; none for a pin with
	 *               no arrow
	 */
	public record Shown(int index, List<Integer> behind) {
		public Shown {
			behind = Collections.unmodifiableList(new ArrayList<>(behind));
		}

		/**
		 * @return whether it has an arrow on each side of its head, to step to the others
		 */
		public boolean hasArrows() {
			return !behind.isEmpty();
		}
	}

	/**
	 * The picks of the views of the app, which they all show.
	 */
	public static RouteStartPicks shared() {
		return SHARED;
	}

	/**
	 * @param steppable whether a route can be stepped to, by its details: those the display
	 *                  filters let through. With none, the pin shows the route picked, or the
	 *                  first, with no arrow, as the display filters fade it out or hide it.
	 */
	public Shown shown(RouteWay.Start start, Predicate<GeoNode> steppable) {
		List<Integer> indexes = start.shownPins(steppable);
		if (indexes.isEmpty()) {
			indexes = start.shownPins(route -> true);
			return new Shown(indexes.get(position(start, indexes)), Collections.emptyList());
		}
		int position = position(start, indexes);
		List<Integer> behind = new ArrayList<>();
		for (int step = 1; step < indexes.size(); step++) {
			behind.add(indexes.get((position + step) % indexes.size()));
		}
		return new Shown(indexes.get(position), behind);
	}

	/**
	 * Steps the pin of a start to the route before or after the one it shows, round the
	 * carousel, and tells the listeners.
	 *
	 * @param direction -1 for the route before, 1 for the one after, 0 for none, see
	 *                  RouteStartPins.Tap.direction
	 * @return whether it stepped: not for a pin with no arrow
	 */
	public boolean step(RouteWay.Start start, Predicate<GeoNode> steppable, int direction) {
		List<Integer> indexes = start.shownPins(steppable);
		if (direction == 0 || indexes.size() < 2) {
			return false;
		}
		int to = Math.floorMod(position(start, indexes) + direction, indexes.size());
		picks.put(start.getID(), key(start.routes.get(indexes.get(to))));
		for (Runnable listener : listeners) {
			listener.run();
		}
		return true;
	}

	/**
	 * Tells the listener, on the thread that stepped, the main one, whenever a pin steps, until
	 * removed.
	 */
	public void addListener(Runnable listener) {
		listeners.add(listener);
	}

	public void removeListener(Runnable listener) {
		listeners.remove(listener);
	}

	// Where the route picked is among those of the indexes, or the first.
	private int position(RouteWay.Start start, List<Integer> indexes) {
		String pick = picks.get(start.getID());
		if (pick != null) {
			for (int position = 0; position < indexes.size(); position++) {
				if (pick.equals(key(start.routes.get(indexes.get(position))))) {
					return position;
				}
			}
		}
		return 0;
	}

	// A route mapped as a way and a route relation may share an ID.
	private static String key(GeoNode route) {
		return route.jsonNodeInfo.optString(ClimbingTags.KEY_TYPE,
				OsmEntity.EntityOsmType.node.name()) + "/" + route.osmID;
	}
}
