package com.climbtheworld.app.map.widget.climbing;

import com.climbtheworld.app.map.model.MapCoordinate;
import com.climbtheworld.app.storage.DataManager;
import com.climbtheworld.app.storage.database.ClimbingTags;
import com.climbtheworld.app.storage.database.GeoNode;
import com.climbtheworld.app.storage.database.OsmCollectionEntity;
import com.climbtheworld.app.storage.database.OsmNode;
import com.climbtheworld.app.utils.Globals;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * A route mapped as a way from its bottom to its top (climbing=route), which the map and the AR
 * view draw as a line in the colour of its grade, up to the anchor pin at its top, whose head
 * is in that colour too. The grade and the other details of the route are on its bottom, see
 * route_top_note, or else on the way.
 */
public final class RouteWay {
	/**
	 * The top of the routes ending at a node, as a POI: the anchor they share. Its pin tells how
	 * many they are and of which grades, its head cut in one slice for each, see sliceGrades,
	 * and leaves their names and the rest to the routes.
	 */
	public static final class Top extends RouteStandIn {
		// The grade of each of the routes, as its pins and its line show it: that of its bottom,
		// or else of the way; under 0 for none known.
		private final List<Integer> grades;

		Top(JSONObject jsonNodeInfo, GeoNode route) {
			this(jsonNodeInfo, route, route.getLevelId(ClimbingTags.KEY_GRADE_TAG));
		}

		Top(JSONObject jsonNodeInfo, GeoNode route, int grade) {
			this(jsonNodeInfo, Collections.singletonList(route), Collections.singletonList(grade));
		}

		private Top(JSONObject jsonNodeInfo, List<GeoNode> routes, List<Integer> grades) {
			super(jsonNodeInfo, routes);
			this.grades = Collections.unmodifiableList(grades);
		}

		/**
		 * The slices of the head of the pin: the grade of each of the routes, the easiest first,
		 * those of no known grade last, each under 0. The pin draws them from the top of the
		 * head, clockwise, so tops of routes of the same grades look the same.
		 */
		public List<Integer> sliceGrades() {
			List<Integer> known = new ArrayList<>();
			List<Integer> unknown = new ArrayList<>();
			for (int grade : grades) {
				(grade >= 0 ? known : unknown).add(grade >= 0 ? grade : -1);
			}
			Collections.sort(known);
			known.addAll(unknown);
			return known;
		}

		/**
		 * @return the slices of the head of the pin of the POI, see sliceGrades; none for
		 * anything but the top of routes, such as a route_top node by itself, whose routes are
		 * not known
		 */
		public static List<Integer> sliceGrades(GeoNode poi) {
			return poi instanceof Top ? ((Top) poi).sliceGrades() : Collections.emptyList();
		}

		/**
		 * @return the top of the routes of both, which end at the same node; this one when the
		 * other brings no route of its own
		 */
		public Top with(Top other) {
			List<GeoNode> merged = new ArrayList<>(routes);
			List<Integer> mergedGrades = new ArrayList<>(grades);
			for (int index = 0; index < other.routes.size(); index++) {
				GeoNode route = other.routes.get(index);
				if (!holds(merged, route)) {
					merged.add(route);
					mergedGrades.add(other.grades.get(index));
				}
			}
			return merged.size() == routes.size() ? this
					: new Top(jsonNodeInfo, merged, mergedGrades);
		}

		// A route mapped as a way and a route relation may share an ID.
		private static boolean holds(List<GeoNode> routes, GeoNode route) {
			for (GeoNode held : routes) {
				if (held.osmID == route.osmID && osmType(held).equals(osmType(route))) {
					return true;
				}
			}
			return false;
		}

		private static String osmType(GeoNode route) {
			return route.jsonNodeInfo.optString(ClimbingTags.KEY_TYPE);
		}

		/**
		 * One top for each node: several routes ending at the same node share its anchor, and so
		 * its pin.
		 *
		 * @param tops the tops of the routes, each of its own route
		 * @return the tops by the ID of their node, in the order of their first route
		 */
		public static Map<Long, Top> byNode(Iterable<Top> tops) {
			Map<Long, Top> result = new LinkedHashMap<>();
			for (Top top : tops) {
				result.merge(top.getID(), top, Top::with);
			}
			return result;
		}
	}

	public final GeoNode bottom;
	// Whether the bottom has a pin of its own, which the top goes with.
	public final boolean bottomPinned;
	public final Top top;
	// In the colour of the grade, as the pins of the route.
	public final int color;
	// The way, from the bottom to the top.
	public final List<MapCoordinate> path;

	private RouteWay(GeoNode bottom, boolean bottomPinned, Top top, int color,
	                 List<MapCoordinate> path) {
		this.bottom = bottom;
		this.bottomPinned = bottomPinned;
		this.top = top;
		this.color = color;
		this.path = path;
	}

	/**
	 * The route along a climbing=route way. It runs from the bottom to the top, which the
	 * route_top tag tells apart when the way was drawn the other way round.
	 *
	 * @param nodes the nodes of the way, by ID
	 * @return the route, null when fewer than two of its nodes are known
	 */
	public static RouteWay fromWay(OsmCollectionEntity way, Map<Long, OsmNode> nodes)
			throws JSONException {
		List<OsmNode> nodePath = new ArrayList<>();
		for (Long nodeId : way.osmNodes) {
			OsmNode node = nodes.get(nodeId);
			if (node != null) {
				nodePath.add(node);
			}
		}
		if (nodePath.size() < 2) {
			return null;
		}
		if (isRouteTop(nodePath.get(0)) && !isRouteTop(nodePath.get(nodePath.size() - 1))) {
			Collections.reverse(nodePath);
		}

		OsmNode bottomNode = nodePath.get(0);
		JSONObject gradeTags = GeoNode.getLevelId(bottomNode.getTags(),
				ClimbingTags.KEY_GRADE_TAG) >= 0 ? bottomNode.getTags() : way.getTags();
		GeoNode bottom = new GeoNode(new JSONObject(bottomNode.jsonNodeInfo.toString()));

		List<MapCoordinate> path = new ArrayList<>();
		for (OsmNode node : nodePath) {
			path.add(new MapCoordinate(node.decimalLatitude, node.decimalLongitude));
		}
		return new RouteWay(bottom, DataManager.hasPin(bottomNode),
				toTop(nodePath.get(nodePath.size() - 1), bottom,
						GeoNode.getLevelId(gradeTags, ClimbingTags.KEY_GRADE_TAG)),
				gradeColor(gradeTags), Collections.unmodifiableList(path));
	}

	/**
	 * @param route the route the top stands for
	 * @param grade the grade of the route, as its pins and its line show it, under 0 for none
	 * @return the top of the route, at the node, as a route_top
	 */
	static Top toTop(OsmNode node, GeoNode route, int grade) throws JSONException {
		JSONObject topInfo = new JSONObject(node.jsonNodeInfo.toString());
		JSONObject topTags = topInfo.optJSONObject(ClimbingTags.KEY_TAGS);
		if (topTags == null) {
			topTags = new JSONObject();
			topInfo.put(ClimbingTags.KEY_TAGS, topTags);
		}
		// Where the way gives it away rather than the tag, so it shows as a top all the same.
		topTags.put(ClimbingTags.KEY_CLIMBING, ClimbingTags.VALUE_ROUTE_TOP);
		if (!topTags.has(ClimbingTags.KEY_SPORT)) {
			topTags.put(ClimbingTags.KEY_SPORT, ClimbingTags.VALUE_CLIMBING);
		}
		return new Top(topInfo, route, grade);
	}

	/**
	 * @return the colour of the grade in the tags, as the pins of the route
	 */
	public static int gradeColor(JSONObject gradeTags) {
		return Globals.gradeToColorState(GeoNode.getLevelId(gradeTags,
				ClimbingTags.KEY_GRADE_TAG)).getDefaultColor();
	}

	/**
	 * The node a route way starts at, as fromWay picks it: the first, unless it is a route_top
	 * and the last is not.
	 *
	 * @param nodes finds a node of the way by ID, null for one not stored
	 * @return null for a way of fewer than two nodes
	 */
	public static Long bottomNodeId(List<Long> nodeIds, Function<Long, OsmNode> nodes) {
		if (nodeIds.size() < 2) {
			return null;
		}
		Long first = nodeIds.get(0);
		Long last = nodeIds.get(nodeIds.size() - 1);
		OsmNode firstNode = nodes.apply(first);
		OsmNode lastNode = nodes.apply(last);
		return firstNode != null && isRouteTop(firstNode)
				&& (lastNode == null || !isRouteTop(lastNode)) ? last : first;
	}

	static boolean isRouteTop(OsmNode node) {
		return ClimbingTags.VALUE_ROUTE_TOP.equals(
				node.getTags().optString(ClimbingTags.KEY_CLIMBING));
	}
}
