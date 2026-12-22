package com.climbtheworld.app.map.widget.climbing;

import com.climbtheworld.app.map.model.MapCoordinate;
import com.climbtheworld.app.storage.DataManager;
import com.climbtheworld.app.storage.database.ClimbingTags;
import com.climbtheworld.app.storage.database.GeoNode;
import com.climbtheworld.app.storage.database.OsmCollectionEntity;
import com.climbtheworld.app.storage.database.OsmEntity;
import com.climbtheworld.app.storage.database.OsmNode;
import com.climbtheworld.app.utils.Globals;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * A route mapped as a way from its bottom to its top (climbing=route), which the map and the AR
 * view draw as a line in the colour of its grade, up to the anchor pin at its top, which has
 * a cell in that colour too. The grade and the other details of the route are on its bottom, see
 * route_top_note, or else on the way. A bottom with no pin of its own, as the OSM wiki maps it, a
 * bare route_bottom node with the details on the way, has the pin of the route, see Start, which
 * steps to the other routes starting there.
 */
public final class RouteWay {
	/**
	 * The start of the routes whose bottom has no pin of its own, at a node, as a POI: the pin of
	 * each of them, that node carrying the details of its way, so the pin shows the route there
	 * and takes its number in the crag, as RouteRelation.Start does for a route relation. The
	 * routes starting at the same node share one pin, which shows one of them and steps to the
	 * others in the order of pins, see RouteStartPicks and RouteStartPins; a tap on it opens the
	 * way of the one it shows.
	 */
	public static final class Start extends RouteStandIn {
		// The easiest first, those of no known grade last, and of a grade by the ID of their way,
		// so the same in every view whatever order the routes were loaded in.
		private static final Comparator<StartPin> ORDER = Comparator
				.comparing((StartPin pin) -> pin.grade() < 0)
				.thenComparingInt(StartPin::grade)
				.thenComparingLong(pin -> pin.route().osmID);

		// The pin of each of the routes, in their order, see ORDER: the node with the details of
		// its way. The start itself is the node with those of the first.
		public final List<GeoNode> pins;

		Start(JSONObject pinInfo, GeoNode route) {
			this(pinInfo, Collections.singletonList(route),
					Collections.singletonList(new GeoNode(pinInfo)));
		}

		private Start(JSONObject jsonNodeInfo, List<GeoNode> routes, List<GeoNode> pins) {
			super(jsonNodeInfo, routes);
			this.pins = Collections.unmodifiableList(pins);
		}

		/**
		 * @return the start of the routes of both, which start at the same node; this one when
		 * the other brings no route of its own
		 */
		public Start with(Start other) {
			List<StartPin> merged = new ArrayList<>();
			List<GeoNode> mergedRoutes = new ArrayList<>(routes);
			for (int index = 0; index < routes.size(); index++) {
				merged.add(new StartPin(routes.get(index), pins.get(index)));
			}
			for (int index = 0; index < other.routes.size(); index++) {
				GeoNode route = other.routes.get(index);
				if (!holds(mergedRoutes, route)) {
					mergedRoutes.add(route);
					merged.add(new StartPin(route, other.pins.get(index)));
				}
			}
			if (merged.size() == routes.size()) {
				return this;
			}
			merged.sort(ORDER);
			List<GeoNode> sortedRoutes = new ArrayList<>();
			List<GeoNode> sortedPins = new ArrayList<>();
			for (StartPin pin : merged) {
				sortedRoutes.add(pin.route());
				sortedPins.add(pin.pin());
			}
			return new Start(sortedPins.get(0).jsonNodeInfo, sortedRoutes, sortedPins);
		}

		/**
		 * @param shown whether a route shows, by its details
		 * @return the indexes of the pins of the routes that show, in pins and routes, in order
		 */
		public List<Integer> shownPins(Predicate<GeoNode> shown) {
			List<Integer> result = new ArrayList<>();
			for (int index = 0; index < routes.size(); index++) {
				if (shown.test(routes.get(index))) {
					result.add(index);
				}
			}
			return result;
		}

		/**
		 * One start for each node: the routes starting at the same node share it, and its pin.
		 *
		 * @param starts the starts of the routes, each of its own route
		 * @return the starts by the ID of their node, in the order of their first route
		 */
		public static Map<Long, Start> byNode(Iterable<Start> starts) {
			Map<Long, Start> result = new LinkedHashMap<>();
			for (Start start : starts) {
				result.merge(start.getID(), start, Start::with);
			}
			return result;
		}

		private record StartPin(GeoNode route, GeoNode pin) {
			// That of the pin, under 0 for none known.
			int grade() {
				return pin.getLevelId(ClimbingTags.KEY_GRADE_TAG);
			}
		}
	}

	/**
	 * The top of the routes ending at a node, as a POI: the anchor they share. Its pin tells how
	 * many they are and of which grades, its body a stack of one cell for each, see cellGrades,
	 * and leaves their names and the rest to the routes.
	 * <p>
	 * The anchor between two pitches of a route relation is one too, of the pitches starting
	 * from it, see RouteRelation.anchors: what is climbed next from there, with an icon of its
	 * own in the head of the pin, see isPitchAnchor. An anchor routes end at and pitches start
	 * from is of them all, and has the icon of a top.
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
		 * The cells of the body of the pin: the grade of each of the routes, the easiest first,
		 * those of no known grade last, each under 0. The pin draws them from under its head,
		 * down, so tops of routes of the same grades look the same.
		 */
		public List<Integer> cellGrades() {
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
		 * @return the cells of the body of the pin of the POI, see cellGrades; none for
		 * anything but the top of routes, such as a route_top node by itself, whose routes are
		 * not known
		 */
		public static List<Integer> cellGrades(GeoNode poi) {
			return poi instanceof Top ? ((Top) poi).cellGrades() : Collections.emptyList();
		}

		/**
		 * @return whether no route ends here, only pitches of route relations start: an anchor
		 * on the way up, with the pin of one, and not the top of a route
		 */
		public boolean isPitchAnchor() {
			for (GeoNode route : routes) {
				if (!(route instanceof RouteRelation.Pitch)) {
					return false;
				}
			}
			return true;
		}

		/** @return whether the POI is the anchor between pitches, see isPitchAnchor */
		public static boolean isPitchAnchor(GeoNode poi) {
			return poi instanceof Top && ((Top) poi).isPitchAnchor();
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
	// The pin of the route at its bottom when the bottom has none of its own, null when it has:
	// for a route of its own, as a pitch of a route relation goes with the relation. The routes
	// starting at the same node share one, see Start.byNode.
	public final Start start;
	// What holds the details of the route, which its pins open and the display filters test: its
	// bottom when it has a pin of its own, or else the way, at its bottom.
	public final GeoNode details;
	public final Top top;
	// The grade, as the pins of the route and its line show it: that of its bottom, or else of
	// the way; under 0 for none known.
	public final int grade;
	// In the colour of the grade, as the pins of the route.
	public final int color;
	// The way, from the bottom to the top.
	public final List<MapCoordinate> path;
	// The way as stored, which holds the details of the route when its bottom has no pin.
	final JSONObject wayInfo;

	private RouteWay(GeoNode bottom, boolean bottomPinned, Start start, GeoNode details, Top top,
	                 int grade, int color, List<MapCoordinate> path, JSONObject wayInfo) {
		this.bottom = bottom;
		this.bottomPinned = bottomPinned;
		this.start = start;
		this.details = details;
		this.top = top;
		this.grade = grade;
		this.color = color;
		this.path = path;
		this.wayInfo = wayInfo;
	}

	/**
	 * The route along a climbing=route way. It runs from the bottom to the top, which the
	 * route_top tag tells apart when the way was drawn the other way round. Its top is the node it
	 * ends at, whatever that is tagged with, if anything.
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
		boolean bottomPinned = DataManager.hasPin(bottomNode);
		GeoNode details = bottomPinned ? bottom : wayAt(way, bottomNode);

		List<MapCoordinate> path = new ArrayList<>();
		for (OsmNode node : nodePath) {
			path.add(new MapCoordinate(node.decimalLatitude, node.decimalLongitude));
		}
		int grade = GeoNode.getLevelId(gradeTags, ClimbingTags.KEY_GRADE_TAG);
		return new RouteWay(bottom, bottomPinned,
				bottomPinned ? null : toStart(bottomNode, way, details), details,
				toTop(nodePath.get(nodePath.size() - 1), details, grade), grade,
				gradeColor(gradeTags), Collections.unmodifiableList(path), way.jsonNodeInfo);
	}

	/**
	 * @return the way as a POI at its bottom, as the pins of the route open it and the display
	 * filters test it, as a search result does, see DataManager.find
	 */
	private static GeoNode wayAt(OsmCollectionEntity way, OsmNode bottom) throws JSONException {
		GeoNode result = new GeoNode(new JSONObject(way.jsonNodeInfo.toString()));
		// No elevation, which would be written in its tags.
		result.updatePOILocation(bottom.decimalLatitude, bottom.decimalLongitude, 0);
		return result;
	}

	/**
	 * @param route the way, at its bottom, see wayAt
	 * @return the start of the route at its bottom: that node with the tags of the way
	 */
	private static Start toStart(OsmNode bottom, OsmCollectionEntity way, GeoNode route)
			throws JSONException {
		JSONObject startInfo = new JSONObject(bottom.jsonNodeInfo.toString());
		startInfo.put(ClimbingTags.KEY_TAGS, new JSONObject(way.getTags().toString()));
		return new Start(startInfo, route);
	}

	/**
	 * @param route the route the top stands for
	 * @param grade the grade of the route, as its pins and its line show it, under 0 for none
	 * @return the top of the route, at the node, as a route_top
	 */
	static Top toTop(OsmNode node, GeoNode route, int grade) throws JSONException {
		return toTop(node.jsonNodeInfo, route, grade);
	}

	/**
	 * @param nodeInfo the node of the anchor, as stored
	 * @param route    the route, or the pitch, the anchor stands for
	 * @param grade    its grade, as its pins and its line show it, under 0 for none
	 * @return the anchor at the node, as a route_top
	 */
	static Top toTop(JSONObject nodeInfo, GeoNode route, int grade) throws JSONException {
		JSONObject topInfo = new JSONObject(nodeInfo.toString());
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

	// Whether the routes hold the route: a route mapped as a way and a route relation may share
	// an ID.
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

	/** @return whether the element is the top of a route, a route_top */
	static boolean isRouteTop(OsmEntity element) {
		return ClimbingTags.VALUE_ROUTE_TOP.equals(
				element.getTags().optString(ClimbingTags.KEY_CLIMBING));
	}
}
