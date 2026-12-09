package com.climbtheworld.app.map.widget.climbing;

import com.climbtheworld.app.storage.database.GeoNode;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A pin that stands for routes whose details are elsewhere: the top of the routes mapped as a
 * way that end at a node, see {@link RouteWay.Top}, or the start of a route relation, see
 * {@link RouteRelation.Start}. A tap on it opens its route, or lists them when it has several,
 * and the display filters leave it out when they do all its routes.
 */
public abstract class RouteStandIn extends GeoNode {
	// The routes, which hold their details, at least one: the bottom of a route way, or the
	// relation.
	public final List<GeoNode> routes;

	RouteStandIn(JSONObject jsonNodeInfo, List<GeoNode> routes) {
		super(jsonNodeInfo);
		this.routes = Collections.unmodifiableList(routes);
	}

	/**
	 * @return the routes the POI stands for, or the POI itself when it stands for none
	 */
	public static List<GeoNode> routesOf(GeoNode poi) {
		return poi instanceof RouteStandIn ? ((RouteStandIn) poi).routes
				: Collections.singletonList(poi);
	}

	/**
	 * @return what the display filters go by for the POI: the routes it stands for, see
	 * routesOf, and for a pitch of a route relation the route, which its pitches go with, see
	 * RouteRelation.Pitch
	 */
	public static List<GeoNode> filteredBy(GeoNode poi) {
		List<GeoNode> result = new ArrayList<>();
		for (GeoNode route : routesOf(poi)) {
			result.add(route instanceof RouteRelation.Pitch
					? ((RouteRelation.Pitch) route).route : route);
		}
		return result;
	}
}
