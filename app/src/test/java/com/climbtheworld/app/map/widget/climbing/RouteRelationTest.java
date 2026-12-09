package com.climbtheworld.app.map.widget.climbing;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import com.climbtheworld.app.storage.database.OsmCollectionEntity;
import com.climbtheworld.app.storage.database.OsmEntity;
import com.climbtheworld.app.storage.database.OsmNode;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RunWith(RobolectricTestRunner.class)
public class RouteRelationTest {
	private final Map<Long, OsmNode> nodes = new HashMap<>();

	@Test
	public void pinsTheRouteAtItsStartAndItsTopInItsGrade() throws Exception {
		OsmCollectionEntity relation = multiPitch(new JSONObject()
						.put("sport", "climbing")
						.put("climbing", "route_bottom"),
				new JSONObject()
						.put("climbing", "route_top")
						.put("natural", "tree"));

		RouteRelation route = RouteRelation.fromRelation(relation, nodes);

		// The start is the route_bottom, as the route.
		assertEquals(10L, route.start.getID());
		assertEquals("Flåklypa Grand Prix", route.start.getName());
		assertEquals(OsmEntity.EntityClimbingType.route, route.start.getNodeType());
		assertFalse(route.start.isRouteTop());
		assertEquals(nodes.get(10L).decimalLatitude, route.start.decimalLatitude, 0);
		// The top is the route_top, the anchor, which leaves the grade to the route.
		assertEquals(13L, route.top.getID());
		assertTrue(route.top.isRouteTop());
		assertFalse(route.top.getTags().has("climbing:grade:norwegian"));
		assertEquals(RouteWay.gradeColor(relation.getTags()), route.color);
		// Both leave the details to the relation, at the start.
		assertEquals(1, route.start.routes.size());
		assertSame(route.route, route.start.routes.get(0));
		assertEquals(1, route.top.routes.size());
		assertSame(route.route, route.top.routes.get(0));
		assertEquals("relation", route.route.jsonNodeInfo.getString("type"));
		assertEquals(21237508L, route.route.osmID);
		assertEquals(OsmEntity.EntityClimbingType.route, route.route.getNodeType());
		assertEquals(route.start.decimalLatitude, route.route.decimalLatitude, 0);
		assertEquals(route.start.decimalLongitude, route.route.decimalLongitude, 0);

		assertEquals(new HashSet<>(Arrays.asList(20L, 21L, 22L)), route.pitchIds);
		Map<Long, RouteRelation> byPitch = RouteRelation.byPitch(List.of(route));
		assertSame(route, byPitch.get(21L));
		assertNull(byPitch.get(10L));
	}

	@Test
	public void runsAlongItsMembersWhereItsEndsAreNotTagged() throws Exception {
		RouteRelation route = RouteRelation.fromRelation(
				multiPitch(new JSONObject(), new JSONObject()), nodes);
		assertEquals(10L, route.start.getID());
		assertEquals(13L, route.top.getID());

		// Listed from the top down, with only the top tagged.
		OsmCollectionEntity topDown = multiPitch(new JSONObject(),
				new JSONObject().put("climbing", "route_top"));
		Collections.reverse(topDown.osmNodes);
		route = RouteRelation.fromRelation(topDown, nodes);
		assertEquals(10L, route.start.getID());
		assertEquals(13L, route.top.getID());
		assertEquals(nodes.get(10L), RouteRelation.findStart(topDown, nodes));
	}

	@Test
	public void isNoneForOtherCollectionsOrWithoutTwoKnownEnds() throws Exception {
		OsmCollectionEntity relation = multiPitch(new JSONObject(), new JSONObject());

		JSONObject crag = new JSONObject(relation.jsonNodeInfo.toString());
		crag.getJSONObject("tags").put("climbing", "crag");
		assertNull(RouteRelation.fromRelation(new OsmCollectionEntity(crag), nodes));
		JSONObject way = new JSONObject(relation.jsonNodeInfo.toString()).put("type", "way");
		assertNull(RouteRelation.fromRelation(new OsmCollectionEntity(way), nodes));

		relation.osmNodes = Arrays.asList(10L, 99L);
		assertNull(RouteRelation.fromRelation(relation, nodes));
		assertNull(RouteRelation.findStart(relation, nodes));
	}

	@Test
	public void anchorsBetweenItsPitchesAreOfThePitchesStartingThere() throws Exception {
		RouteRelation route = RouteRelation.fromRelation(
				multiPitch(new JSONObject(), new JSONObject()), nodes);
		RouteWay first = pitch(20L, 10L, 11L, new JSONObject());
		RouteWay second = pitch(21L, 11L, 12L, new JSONObject().put("climbing:grade:uiaa", "6"));
		RouteWay third = pitch(22L, 12L, 13L, new JSONObject()
				.put("climbing:grade:uiaa", "4").put("name", "Exit crack"));

		// The first starts where the route does, at its pin.
		assertFalse(route.startsAtAnchor(first));
		assertTrue(route.startsAtAnchor(second));
		// In any order, as they are loaded.
		Map<Long, RouteWay.Top> anchors = RouteWay.Top.byNode(
				route.anchors(Arrays.asList(third, first, second)));
		assertEquals(new HashSet<>(Arrays.asList(11L, 12L)), anchors.keySet());

		RouteWay.Top belay = anchors.get(11L);
		assertTrue(belay.isRouteTop());
		// With the pin of an anchor on the way up, and not of the top of a route.
		assertTrue(belay.isPitchAnchor());
		assertTrue(RouteWay.Top.isPitchAnchor(belay));
		assertFalse(route.top.isPitchAnchor());
		assertFalse(RouteWay.Top.isPitchAnchor(route.route));
		assertEquals(nodes.get(11L).decimalLatitude, belay.decimalLatitude, 0);
		// It is the anchor of the pitch starting from it, in the colour of its grade.
		assertEquals(Collections.singletonList(second.grade), belay.sliceGrades());
		assertTrue(second.grade >= 0);
		assertEquals(1, belay.routes.size());
		RouteRelation.Pitch pitch = (RouteRelation.Pitch) belay.routes.get(0);
		assertEquals("way", pitch.jsonNodeInfo.getString("type"));
		assertEquals(21L, pitch.osmID);
		assertEquals(OsmEntity.EntityClimbingType.route, pitch.getNodeType());
		assertEquals(2, pitch.number);
		assertEquals("Flåklypa Grand Prix, pitch 2", pitch.getName());
		assertEquals(nodes.get(11L).decimalLatitude, pitch.decimalLatitude, 0);
		// A tap opens the pitch; the display filters take it with its route.
		assertEquals(Collections.singletonList(pitch), RouteStandIn.routesOf(belay));
		assertEquals(Collections.singletonList(route.route), RouteStandIn.filteredBy(belay));
		assertSame(route.route, pitch.route);
		// The stored way keeps its tags.
		assertFalse(second.wayInfo.getJSONObject("tags").has("name"));

		RouteRelation.Pitch named = (RouteRelation.Pitch) anchors.get(12L).routes.get(0);
		assertEquals(3, named.number);
		assertEquals("Exit crack", named.getName());

		// Without the pitches under it, a pitch is not numbered.
		RouteRelation.Pitch alone = (RouteRelation.Pitch) route.anchors(
				Collections.singletonList(second)).get(0).routes.get(0);
		assertEquals(0, alone.number);
		assertEquals("Flåklypa Grand Prix", alone.getName());
	}

	@Test
	public void pitchesStartingFromTheSameAnchorShareItsPin() throws Exception {
		RouteRelation route = RouteRelation.fromRelation(
				multiPitch(new JSONObject(), new JSONObject()), nodes);
		RouteWay first = pitch(20L, 10L, 11L, new JSONObject());
		RouteWay second = pitch(21L, 11L, 12L, new JSONObject().put("climbing:grade:uiaa", "6"));
		RouteWay variant = pitch(23L, 11L, 12L, new JSONObject().put("climbing:grade:uiaa", "4"));

		Map<RouteWay, RouteRelation> pitches = new LinkedHashMap<>();
		pitches.put(first, route);
		pitches.put(second, route);
		pitches.put(variant, route);
		List<RouteWay.Top> anchors = new ArrayList<>(RouteRelation.anchorsOf(pitches));
		assertEquals(1, anchors.size());
		assertEquals(11L, anchors.get(0).getID());
		assertEquals(2, anchors.get(0).routes.size());
		// The easiest first, as on any top.
		assertEquals(Arrays.asList(variant.grade, second.grade), anchors.get(0).sliceGrades());
		assertEquals(2, ((RouteRelation.Pitch) anchors.get(0).routes.get(1)).number);

		// A route ending at the anchor shares the pin with the pitches starting from it.
		RouteWay other = RouteWay.fromWay(way(30L, 14L, 11L, new JSONObject()), nodes(14L));
		RouteWay.Top shared = other.top.with(anchors.get(0));
		assertEquals(3, shared.routes.size());
		assertFalse(shared.isPitchAnchor());
		assertEquals(Arrays.asList(other.bottom, route.route, route.route),
				RouteStandIn.filteredBy(shared));
	}

	@Test
	public void aPitchStartingAtAPinnedBottomLeavesItItsPin() throws Exception {
		RouteRelation route = RouteRelation.fromRelation(
				multiPitch(new JSONObject(), new JSONObject()), nodes);
		// Mapped as the start of a route of its own, which the map pins as one.
		node(11L, new JSONObject().put("sport", "climbing").put("climbing", "route_bottom")
				.put("name", "Second pitch"));
		RouteWay second = pitch(21L, 11L, 12L, new JSONObject());

		assertTrue(second.bottomPinned);
		assertFalse(route.startsAtAnchor(second));
		assertTrue(route.anchors(Collections.singletonList(second)).isEmpty());
	}

	private RouteWay pitch(long id, long from, long to, JSONObject tags) throws Exception {
		return RouteWay.fromWay(way(id, from, to, tags), nodes);
	}

	private static OsmCollectionEntity way(long id, long from, long to, JSONObject tags)
			throws Exception {
		return new OsmCollectionEntity(new JSONObject().put("type", "way").put("id", id)
				.put("nodes", new JSONArray().put(from).put(to))
				.put("tags", tags.put("sport", "climbing").put("climbing", "route")));
	}

	// The nodes, with one more: the named bottom of a route of its own.
	private Map<Long, OsmNode> nodes(long bottomId) throws Exception {
		node(bottomId, new JSONObject().put("sport", "climbing")
				.put("climbing", "route_bottom").put("name", "Neighbour"));
		return nodes;
	}

	/**
	 * A multi-pitch route as relation 21237508: the details on the relation, its pitches as
	 * climbing=route ways from its bottom (10), through bare belays (11, 12), to its top (13).
	 * Its nodes are those of its pitches in member order, as the importer resolves them.
	 */
	private OsmCollectionEntity multiPitch(JSONObject bottomTags, JSONObject topTags)
			throws Exception {
		node(10L, bottomTags);
		node(11L, new JSONObject().put("climbing:bolt", "anchor"));
		node(12L, new JSONObject().put("climbing:bolt", "anchor"));
		node(13L, topTags);
		OsmCollectionEntity relation = new OsmCollectionEntity(new JSONObject()
				.put("id", 21237508L)
				.put("type", "relation")
				.put("members", new JSONArray()
						.put(new JSONObject().put("type", "way").put("ref", 20L).put("role", ""))
						.put(new JSONObject().put("type", "way").put("ref", 21L).put("role", ""))
						.put(new JSONObject().put("type", "way").put("ref", 22L).put("role", "")))
				.put("tags", new JSONObject()
						.put("type", "route")
						.put("route", "climbing")
						.put("sport", "climbing")
						.put("climbing", "route")
						.put("climbing:pitches", "3")
						.put("climbing:grade:norwegian", "5+")
						.put("name", "Flåklypa Grand Prix")));
		relation.osmNodes = Arrays.asList(10L, 11L, 11L, 12L, 12L, 13L);
		return relation;
	}

	private void node(long id, JSONObject tags) throws Exception {
		nodes.put(id, new OsmNode(new JSONObject().put("type", "node").put("id", id)
				.put("lat", 60.452334 + id * 1e-4).put("lon", 9.3087097).put("tags", tags)));
	}
}
