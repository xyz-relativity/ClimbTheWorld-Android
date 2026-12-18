package com.climbtheworld.app.map.widget.climbing;

import android.content.Context;

import com.climbtheworld.app.map.model.MapBounds;
import com.climbtheworld.app.storage.DataManager;
import com.climbtheworld.app.storage.database.ClimbingTags;
import com.climbtheworld.app.storage.database.GeoNode;
import com.climbtheworld.app.storage.database.OsmCollectionEntity;
import com.climbtheworld.app.storage.database.OsmEntity;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The numbers of routes in their crags, see {@link ClimbingRouteCounter#numberRoutes}, which the
 * map and augmented reality route pins show in front of the name: of a route node, by its ID; of
 * a route relation, by the ID of the node it starts at, where its pin is; and of a route way
 * whose bottom has no pin of its own, by the ID of the way, as several of them may start at the
 * same node, each with its own pin, see RouteWay.Start.
 */
public final class RouteNumbers {
	/** No route numbered. */
	public static final RouteNumbers NONE = new RouteNumbers();

	private final Map<Long, Integer> nodes = new HashMap<>();
	private final Map<Long, Integer> ways = new HashMap<>();

	RouteNumbers() {
	}

	void putNode(long nodeId, int number) {
		nodes.put(nodeId, number);
	}

	void putWay(long wayId, int number) {
		ways.put(wayId, number);
	}

	// The numbers of another crag, which take over where both number the same route.
	private void putAll(RouteNumbers other) {
		nodes.putAll(other.nodes);
		ways.putAll(other.ways);
	}

	/**
	 * @param route a route node, the start of a route relation, or a route way, at its bottom,
	 *              see RouteWay.details
	 * @return its number, 0 when it is not numbered; crag and area relations never are, though
	 * their IDs may match a node's or a way's
	 */
	public int of(GeoNode route) {
		String osmType = route.jsonNodeInfo.optString(ClimbingTags.KEY_TYPE,
				OsmEntity.EntityOsmType.node.name());
		Map<Long, Integer> numbers = OsmEntity.EntityOsmType.node.name().equals(osmType) ? nodes
				: OsmEntity.EntityOsmType.way.name().equals(osmType) ? ways : null;
		Integer number = numbers != null ? numbers.get(route.osmID) : null;
		return number != null ? number : 0;
	}

	/** @return the numbers by node ID, of route nodes and of the starts of route relations */
	public Map<Long, Integer> nodes() {
		return Collections.unmodifiableMap(nodes);
	}

	/** @return the numbers by way ID, of the route ways whose bottom has no pin of its own */
	public Map<Long, Integer> ways() {
		return Collections.unmodifiableMap(ways);
	}

	/**
	 * Looks up the numbers of the routes of the crags in the bounds. Must run off the UI thread.
	 */
	public static RouteNumbers load(Context context, MapBounds bounds) {
		return load(context, bounds, new DataManager());
	}

	/**
	 * Looks up the numbers of the routes of the crags in the bounds. Must run off the UI thread.
	 *
	 * @param dataManager reads the crags and their routes; a CachedDataManager shares what it
	 *                    read with the other loaders of the view
	 */
	public static RouteNumbers load(Context context, MapBounds bounds, DataManager dataManager) {
		ClimbingRouteCounter routeCounter = ClimbingRouteCounter.forDatabase(context, dataManager);
		RouteNumbers result = new RouteNumbers();
		List<Long> ids = dataManager.loadCollectionBBox(context, bounds,
				OsmEntity.EntityClimbingType.crag);
		for (OsmCollectionEntity crag : dataManager.loadCollectionData(context, ids).values()) {
			result.putAll(routeCounter.numberRoutes(crag));
		}
		return result;
	}
}
