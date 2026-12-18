package com.climbtheworld.app.augmentedreality;

import com.climbtheworld.app.map.widget.climbing.RouteRelation;
import com.climbtheworld.app.map.widget.climbing.RouteStartPicks;
import com.climbtheworld.app.map.widget.climbing.RouteWay;
import com.climbtheworld.app.storage.database.GeoNode;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * The routes mapped as a way around the observer, laid out on the terrain for the AR view. Only
 * to be used from the main thread.
 */
public class RouteLines {
	/**
	 * Elevation of the bottom of a route, where its pin stands.
	 */
	public interface BottomElevation {
		/**
		 * @return the elevation above sea level in meters, or NaN while it is not known
		 */
		double getElevation(GeoNode bottom, double distanceMeters);
	}

	private List<RouteLine> routes = Collections.emptyList();
	private final Set<Long> topIds = new HashSet<>();
	// The tops that are pinned, by their node, see getTop.
	private Map<Long, RouteWay.Top> tops = Collections.emptyMap();
	// The starts that are pinned, by their node, see getStarts.
	private Map<Long, RouteWay.Start> starts = Collections.emptyMap();
	private boolean changed;
	private final LayoutOrigin origin = new LayoutOrigin();
	private int terrainVersion;
	private long builtAtMillis;

	/**
	 * Replaces the routes.
	 *
	 * @param relations the route relations, whose tops are pinned along with those of the routes
	 *                  of their own, and the anchors between their pitches, as the map does,
	 *                  see RouteRelation.anchors
	 * @return the tops and starts whose pin is to go: those no longer there, and those whose
	 * routes are no longer the same, as a pin is kept for any pin of its node
	 */
	public List<GeoNode> setRoutes(List<RouteLine> loaded, List<RouteRelation> relations) {
		List<RouteWay.Top> pinned = new ArrayList<>();
		Set<Long> relationStarts = new HashSet<>();
		for (RouteRelation relation : relations) {
			pinned.add(relation.top);
			relationStarts.add(relation.start.getID());
		}
		topIds.clear();
		Map<RouteWay, RouteRelation> pitches = new LinkedHashMap<>();
		List<RouteWay.Start> pinnedStarts = new ArrayList<>();
		for (RouteLine route : loaded) {
			topIds.add(route.top.getID());
			// A pitch of a route relation leaves its start and its top to the relation, and
			// gives the anchor it starts from its pin.
			if (route.routeRelation == null) {
				pinned.add(route.top);
				// A route relation starting at the same node keeps its pin there, as on the map.
				if (route.way.start != null && !relationStarts.contains(route.bottom.getID())) {
					pinnedStarts.add(route.way.start);
				}
			} else {
				pitches.put(route.way, route.routeRelation);
			}
		}
		for (RouteWay.Top anchor : RouteRelation.anchorsOf(pitches)) {
			topIds.add(anchor.getID());
			pinned.add(anchor);
		}
		Map<Long, RouteWay.Start> loadedStarts = RouteWay.Start.byNode(pinnedStarts);
		Map<Long, RouteWay.Top> loadedTops = RouteWay.Top.byNode(pinned);
		// The bottom of a route can be the top of others: its start has the pin there, as on the
		// map, and as a node of its own would.
		loadedTops.keySet().removeAll(loadedStarts.keySet());
		List<GeoNode> stale = new ArrayList<>();
		for (RouteWay.Top earlier : tops.values()) {
			RouteWay.Top top = loadedTops.get(earlier.getID());
			if (top == null || !sameRoutes(earlier, top)) {
				stale.add(earlier);
			}
		}
		for (RouteWay.Start earlier : starts.values()) {
			RouteWay.Start start = loadedStarts.get(earlier.getID());
			if (start == null || !sameRoutes(earlier, start)) {
				stale.add(earlier);
			}
		}
		routes = loaded;
		tops = loadedTops;
		starts = loadedStarts;
		changed = true;
		return stale;
	}

	// Whether a tap on either opens the same routes, as they are now, and their pins draw alike.
	private static boolean sameRoutes(RouteWay.Start earlier, RouteWay.Start loaded) {
		return sameNodes(earlier.routes, loaded.routes) && sameNodes(earlier.pins, loaded.pins);
	}

	// Whether a tap on either opens the same routes, as they are now, and their pins draw alike.
	private static boolean sameRoutes(RouteWay.Top earlier, RouteWay.Top loaded) {
		return earlier.cellGrades().equals(loaded.cellGrades())
				&& sameNodes(earlier.routes, loaded.routes);
	}

	private static boolean sameNodes(List<GeoNode> earlier, List<GeoNode> loaded) {
		if (earlier.size() != loaded.size()) {
			return false;
		}
		for (int index = 0; index < earlier.size(); index++) {
			if (!earlier.get(index).toJSONString().equals(loaded.get(index).toJSONString())) {
				return false;
			}
		}
		return true;
	}

	/**
	 * Lays the routes out on the terrain around the observer again when they changed, the
	 * observer moved, or, now and then, when the terrain loaded more, as the hulls are, see
	 * {@link ClimbingHulls#update}.
	 *
	 * @param ground         source of the ground elevation along the routes and at their top
	 * @param bottoms        source of the elevation of their bottom
	 * @param terrainVersion changes whenever the elevations may have changed
	 */
	public void update(double latitude, double longitude,
	                   TerrainWireframe.ElevationSource ground, BottomElevation bottoms,
	                   int terrainVersion, long nowMillis) {
		boolean moved = origin.needsLayout(latitude, longitude);
		boolean terrainChanged = terrainVersion != this.terrainVersion
				&& nowMillis - builtAtMillis >= ClimbingHulls.TERRAIN_REBUILD_DELAY_MS;
		if (!changed && !moved && !terrainChanged) {
			return;
		}

		changed = false;
		origin.moveTo(latitude, longitude);
		this.terrainVersion = terrainVersion;
		builtAtMillis = nowMillis;
		for (RouteLine route : routes) {
			double distance = Math.hypot(origin.eastOf(route.bottom.decimalLongitude),
					origin.northOf(route.bottom.decimalLatitude));
			route.build(latitude, longitude, ground, bottoms.getElevation(route.bottom, distance));
		}
	}

	public List<RouteLine> getRoutes() {
		return routes;
	}

	/**
	 * @return whether the node is the top of one of the routes, which shows with it
	 */
	public boolean isTop(long nodeId) {
		return topIds.contains(nodeId);
	}

	/**
	 * The top pinned at a node: the one top of all the routes ending there, those mapped as a way
	 * and the route relations, but not their pitches, which leave it to the relation, and of
	 * the pitches starting there, between two pitches of a route relation.
	 *
	 * @return the top, null when no route of its own ends at the node and no pitch starts there,
	 * or when a route mapped as a way has its start there, see getStarts
	 */
	public RouteWay.Top getTop(long nodeId) {
		return tops.get(nodeId);
	}

	/**
	 * @return the tops that are pinned, one for each node routes end at, see getTop
	 */
	public Collection<RouteWay.Top> getTops() {
		return tops.values();
	}

	/**
	 * @return the starts that are pinned, of the routes of their own mapped as a way whose
	 * bottom has no pin of its own, one for each node, of all the routes starting there, see
	 * RouteWay.Start.byNode; none where a route relation starts
	 */
	public Collection<RouteWay.Start> getStarts() {
		return starts.values();
	}

	/**
	 * Whether the line of the route fades, as one of the others of the routes starting at its
	 * bottom, whose pin shows another, see RouteStartPicks.fades.
	 *
	 * @param steppable whether a route can be stepped to, as for the pins of the starts
	 */
	public boolean fades(RouteLine route, Predicate<GeoNode> steppable) {
		return route.way.start != null && RouteStartPicks.shared().fades(
				starts.get(route.way.start.getID()), steppable, route.way.details);
	}

	/** Where the routes were laid out from, as of the last {@link #update} */
	LayoutOrigin getOrigin() {
		return origin;
	}
}
