package com.climbtheworld.app.map.widget.climbing;

import android.content.Context;

import com.climbtheworld.app.R;

import com.climbtheworld.app.map.model.MapBounds;
import com.climbtheworld.app.storage.DataManager;
import com.climbtheworld.app.storage.database.ClimbingTags;
import com.climbtheworld.app.storage.database.GeoNode;
import com.climbtheworld.app.storage.database.OsmCollectionEntity;
import com.climbtheworld.app.storage.database.OsmEntity;
import com.climbtheworld.app.storage.database.OsmNode;
import com.climbtheworld.app.storage.edit.RelationMembers;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * A route mapped as a relation (climbing=route), usually of its pitches as climbing=route ways
 * from a route_bottom to a route_top node, with the details of the route on the relation. The
 * map and the AR view show it as a route pin at its start, in the colour of its grade, and the
 * anchor pin at its top. Its pitches show as routes mapped as a way, each in the colour of its
 * own grade, along with the route rather than on their own, and without a top of their own:
 * the anchor between two pitches has the anchor pin of the pitches starting from it, see
 * anchors.
 */
public final class RouteRelation {
	/**
	 * The start of the route as a POI: the node it starts from, carrying the details of the
	 * route, so its pin shows the route there and takes its number in the crag.
	 */
	public static final class Start extends RouteStandIn {
		Start(JSONObject jsonNodeInfo, GeoNode route) {
			super(jsonNodeInfo, Collections.singletonList(route));
		}
	}

	/**
	 * A pitch of the route as a POI: the way, with its own details, where it starts. The anchor
	 * it starts from opens it, see anchors. The display filters take it with its route, see
	 * RouteStandIn.filteredBy.
	 */
	public static final class Pitch extends GeoNode {
		// The route relation the way is a pitch of.
		public final GeoNode route;
		// Its place up the route, from 1; 0 when the pitches under it are not known.
		public final int number;

		Pitch(JSONObject jsonNodeInfo, GeoNode route, int number) {
			super(jsonNodeInfo);
			this.route = route;
			this.number = number;
		}
	}

	/**
	 * How a pitch with no name of its own is called, as formats: by its number, and by the
	 * name of its route and its number.
	 */
	public record PitchNames(String numbered, String ofRoute) {
		static final PitchNames DEFAULT = new PitchNames("Pitch %d", "%1$s, pitch %2$d");

		String of(String routeName, int number) {
			if (number <= 0) {
				return routeName;
			}
			return routeName.isEmpty() ? String.format(Locale.getDefault(), numbered, number)
					: String.format(Locale.getDefault(), ofRoute, routeName, number);
		}
	}

	// The relation, at its start.
	public final GeoNode route;
	public final Start start;
	public final RouteWay.Top top;
	// In the colour of the grade, as the pins of the route.
	public final int color;
	// The ways among its members: its pitches.
	public final Set<Long> pitchIds;
	private final PitchNames pitchNames;

	private RouteRelation(GeoNode route, Start start, RouteWay.Top top, int color,
	                      Set<Long> pitchIds, PitchNames pitchNames) {
		this.route = route;
		this.start = start;
		this.top = top;
		this.color = color;
		this.pitchIds = pitchIds;
		this.pitchNames = pitchNames;
	}

	/**
	 * Whether the pitch starts from an anchor of the route with the anchor pin: any but the
	 * first, which starts where the route does, at its pin, and one whose bottom has a pin of
	 * its own, a route's, which shows the pitch there.
	 */
	public boolean startsAtAnchor(RouteWay pitch) {
		return !pitch.bottomPinned && pitch.bottom.getID() != start.getID();
	}

	/**
	 * The anchors between the pitches of the route, as POIs: one for each node pitches start
	 * from, see startsAtAnchor, with the anchor pin of a route top, of those pitches. Its head
	 * is in the colour of the grade of the pitch, cut in slices where several start, and a tap
	 * opens the pitch, or lists them. A pitch with no name of its own is called by its route
	 * and its number, counted up from the start of the route.
	 *
	 * @param pitches the pitches of the route, as routes mapped as a way; those not loaded are
	 *                left out, and the pitches above them are then not numbered
	 * @return the anchors, each to be merged with any other top of its node, see
	 * RouteWay.Top.byNode
	 */
	public List<RouteWay.Top> anchors(Collection<RouteWay> pitches) throws JSONException {
		// The pitches starting from a node are as many pitches up as those ending there, plus
		// one, from the first, which starts where the route does.
		Map<Long, Integer> numbers = new HashMap<>();
		numbers.put(start.getID(), 1);
		for (int pass = 0; pass < pitches.size(); pass++) {
			boolean numbered = false;
			for (RouteWay pitch : pitches) {
				Integer number = numbers.get(pitch.bottom.getID());
				if (number != null && !numbers.containsKey(pitch.top.getID())) {
					numbers.put(pitch.top.getID(), number + 1);
					numbered = true;
				}
			}
			if (!numbered) {
				break;
			}
		}

		List<RouteWay.Top> result = new ArrayList<>();
		for (RouteWay pitch : pitches) {
			if (!startsAtAnchor(pitch)) {
				continue;
			}
			int number = numbers.getOrDefault(pitch.bottom.getID(), 0);
			JSONObject pitchInfo = new JSONObject(pitch.wayInfo.toString());
			JSONObject pitchTags = pitchInfo.optJSONObject(ClimbingTags.KEY_TAGS);
			if (pitchTags == null) {
				pitchTags = new JSONObject();
				pitchInfo.put(ClimbingTags.KEY_TAGS, pitchTags);
			}
			if (pitchTags.optString(ClimbingTags.KEY_NAME).trim().isEmpty()) {
				// Only for the lists and the dialog to tell it by: a way is not edited here.
				pitchTags.put(ClimbingTags.KEY_NAME, pitchNames.of(route.getName(), number));
			}
			Pitch poi = new Pitch(pitchInfo, route, number);
			poi.updatePOILocation(pitch.bottom.decimalLatitude, pitch.bottom.decimalLongitude,
					pitch.bottom.elevationMeters);
			result.add(RouteWay.toTop(pitch.bottom.jsonNodeInfo, poi, pitch.grade));
		}
		return new ArrayList<>(RouteWay.Top.byNode(result).values());
	}

	/**
	 * The anchors between the pitches of the routes, see anchors, for the map and the AR view
	 * alike.
	 *
	 * @param pitches the pitches that are loaded, each with the route relation it is a pitch of
	 * @return the anchors, one for each node, each to be merged with any other top of its node
	 */
	public static Collection<RouteWay.Top> anchorsOf(Map<RouteWay, RouteRelation> pitches) {
		Map<RouteRelation, List<RouteWay>> byRoute = new LinkedHashMap<>();
		for (Map.Entry<RouteWay, RouteRelation> pitch : pitches.entrySet()) {
			byRoute.computeIfAbsent(pitch.getValue(), route -> new ArrayList<>())
					.add(pitch.getKey());
		}
		List<RouteWay.Top> result = new ArrayList<>();
		for (Map.Entry<RouteRelation, List<RouteWay>> route : byRoute.entrySet()) {
			try {
				result.addAll(route.getKey().anchors(route.getValue()));
			} catch (JSONException ignore) {
			}
		}
		return RouteWay.Top.byNode(result).values();
	}

	/**
	 * @param nodes the nodes of the relation, by ID
	 * @return the route, null for anything but a route relation, or when its start and end are
	 * not known
	 */
	public static RouteRelation fromRelation(OsmCollectionEntity relation,
	                                         Map<Long, OsmNode> nodes) throws JSONException {
		return fromRelation(relation, nodes, PitchNames.DEFAULT);
	}

	/**
	 * @param pitchNames how its pitches with no name of their own are called
	 */
	public static RouteRelation fromRelation(OsmCollectionEntity relation,
	                                         Map<Long, OsmNode> nodes, PitchNames pitchNames)
			throws JSONException {
		if (relation.osmType != OsmEntity.EntityOsmType.relation
				|| relation.entityClimbingType != OsmEntity.EntityClimbingType.route) {
			return null;
		}
		OsmNode[] ends = findEnds(relation, nodes);
		if (ends == null) {
			return null;
		}

		JSONObject tags = relation.getTags();
		GeoNode route = new GeoNode(new JSONObject(relation.jsonNodeInfo.toString()));
		route.updatePOILocation(ends[0].decimalLatitude, ends[0].decimalLongitude, 0);
		JSONObject startInfo = new JSONObject(ends[0].jsonNodeInfo.toString());
		startInfo.put(ClimbingTags.KEY_TAGS, new JSONObject(tags.toString()));

		Set<Long> pitchIds = new HashSet<>();
		for (JSONObject member : RelationMembers.of(relation.jsonNodeInfo)) {
			if (RelationMembers.osmType(member) == OsmEntity.EntityOsmType.way) {
				pitchIds.add(RelationMembers.ref(member));
			}
		}
		return new RouteRelation(route, new Start(startInfo, route),
				RouteWay.toTop(ends[1], route,
						GeoNode.getLevelId(tags, ClimbingTags.KEY_GRADE_TAG)),
				RouteWay.gradeColor(tags),
				Collections.unmodifiableSet(pitchIds), pitchNames);
	}

	/**
	 * @param nodes the nodes of the relation, by ID
	 * @return the node the route relation starts from, null when it is not known
	 */
	public static OsmNode findStart(OsmCollectionEntity relation, Map<Long, OsmNode> nodes) {
		OsmNode[] ends = findEnds(relation, nodes);
		return ends != null ? ends[0] : null;
	}

	/**
	 * The route runs from its route_bottom to its route_top. Where they are not tagged, it runs
	 * along its members as listed, as a route way runs along its nodes.
	 *
	 * @return the start and the end of the route, null when they are not known
	 */
	private static OsmNode[] findEnds(OsmCollectionEntity relation, Map<Long, OsmNode> nodes) {
		List<OsmNode> path = new ArrayList<>();
		OsmNode bottom = null;
		OsmNode top = null;
		for (Long nodeId : relation.osmNodes) {
			OsmNode node = nodes.get(nodeId);
			if (node == null) {
				continue;
			}
			path.add(node);
			if (bottom == null && ClimbingTags.VALUE_ROUTE_BOTTOM.equals(
					node.getTags().optString(ClimbingTags.KEY_CLIMBING))) {
				bottom = node;
			}
			if (top == null && RouteWay.isRouteTop(node)) {
				top = node;
			}
		}
		if (path.size() < 2) {
			return null;
		}

		OsmNode first = path.get(0);
		OsmNode last = path.get(path.size() - 1);
		if (bottom == null) {
			bottom = top != null && top.osmID == first.osmID ? last : first;
		}
		if (top == null) {
			top = bottom.osmID == last.osmID ? first : last;
		}
		return bottom.osmID != top.osmID ? new OsmNode[]{bottom, top} : null;
	}

	/**
	 * @return the route relations by the IDs of their pitches
	 */
	public static Map<Long, RouteRelation> byPitch(List<RouteRelation> relations) {
		Map<Long, RouteRelation> result = new HashMap<>();
		for (RouteRelation relation : relations) {
			for (Long pitchId : relation.pitchIds) {
				result.put(pitchId, relation);
			}
		}
		return result;
	}

	/**
	 * @return the route relations within the bounds. Must run off the UI thread.
	 */
	public static List<RouteRelation> load(Context context, MapBounds bounds) {
		return load(context, bounds, new DataManager());
	}

	/**
	 * @param dataManager reads the relations and their nodes; a CachedDataManager shares what it
	 *                    read with the other loaders of the view
	 */
	public static List<RouteRelation> load(Context context, MapBounds bounds,
	                                       DataManager dataManager) {
		List<OsmCollectionEntity> relations = new ArrayList<>();
		List<Long> nodeIds = new ArrayList<>();
		for (OsmCollectionEntity collection : dataManager.loadCollectionData(context,
				dataManager.loadCollectionBBox(context, bounds,
						OsmEntity.EntityClimbingType.route)).values()) {
			if (collection.osmType == OsmEntity.EntityOsmType.relation) {
				relations.add(collection);
				nodeIds.addAll(collection.osmNodes);
			}
		}
		if (relations.isEmpty()) {
			return Collections.emptyList();
		}

		Map<Long, OsmNode> nodes = dataManager.loadNodeData(context, nodeIds);
		PitchNames pitchNames = new PitchNames(context.getString(R.string.pitch_number),
				context.getString(R.string.pitch_of_route));
		List<RouteRelation> result = new ArrayList<>();
		for (OsmCollectionEntity relation : relations) {
			try {
				RouteRelation route = fromRelation(relation, nodes, pitchNames);
				if (route != null) {
					result.add(route);
				}
			} catch (JSONException ignore) {
			}
		}
		return result;
	}
}
