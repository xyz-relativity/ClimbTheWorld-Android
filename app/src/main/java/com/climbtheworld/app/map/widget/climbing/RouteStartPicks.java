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
 * a carousel: after the last comes the first again. Around the top of its head turns a band of
 * all of them, the one shown under a pointer at its top, see Shown.band, and the lines of the
 * others fade, see fades.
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
	 * @param index of the route it shows, in RouteWay.Start.routes and pins
	 * @param band  the routes the arrows step through, the one shown among them, in their order,
	 *              the easiest first, whose cells the band turns round; none for a pin with no
	 *              arrow
	 */
	public record Shown(int index, List<Integer> band) {
		public Shown {
			band = Collections.unmodifiableList(new ArrayList<>(band));
		}

		/**
		 * @return whether it has an arrow on each side of its head, to step to the others
		 */
		public boolean hasArrows() {
			return !band.isEmpty();
		}

		/**
		 * @return where the route shown is in the band, which the band turns to under its
		 * pointer
		 */
		public int position() {
			return band.indexOf(index);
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
		return new Shown(indexes.get(position(start, indexes)),
				indexes.size() < 2 ? Collections.emptyList() : indexes);
	}

	/**
	 * Whether the line of a route fades, as one of the others the pin of its start steps to,
	 * while it shows another, so that the line of the one shown stands out. Those the display
	 * filters leave out are not, being faded out or hidden as they are, nor the routes of a pin
	 * with no arrow.
	 *
	 * @param start     the pin of the routes starting at the node the route starts at, all of
	 *                  them, see RouteWay.Start.byNode; null for none
	 * @param steppable as for shown
	 * @param route     the route, by its details, see RouteWay.details
	 */
	public boolean fades(RouteWay.Start start, Predicate<GeoNode> steppable, GeoNode route) {
		// The pin of a single route has no arrow, as most: nothing to work out, for what the AR
		// view asks of every line each time it draws them.
		if (start == null || start.routes.size() < 2) {
			return false;
		}
		Shown shown = shown(start, steppable);
		String key = key(route);
		for (int index : shown.band()) {
			if (index != shown.index() && key.equals(key(start.routes.get(index)))) {
				return true;
			}
		}
		return false;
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
