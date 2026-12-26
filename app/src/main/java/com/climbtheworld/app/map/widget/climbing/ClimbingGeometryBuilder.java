package com.climbtheworld.app.map.widget.climbing;

import android.content.Context;
import android.graphics.Color;

import androidx.core.graphics.ColorUtils;

import com.climbtheworld.app.map.DisplayableGeoNode;
import com.climbtheworld.app.map.marker.StyleGrid;
import com.climbtheworld.app.map.model.MapBounds;
import com.climbtheworld.app.map.model.MapCoordinate;
import com.climbtheworld.app.map.model.MapZoomLevels;
import com.climbtheworld.app.storage.DataManager;
import com.climbtheworld.app.storage.database.ClimbingTags;
import com.climbtheworld.app.storage.database.GeoNode;
import com.climbtheworld.app.storage.database.OsmCollectionEntity;
import com.climbtheworld.app.storage.database.OsmEntity;
import com.climbtheworld.app.storage.database.OsmNode;
import com.climbtheworld.app.storage.edit.RelationMembers;

import org.json.JSONException;
import org.locationtech.jts.algorithm.ConvexHull;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.GeometryFactory;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Builds immutable climbing geometry off the UI thread for MapLibre rendering.
 */
public final class ClimbingGeometryBuilder {
	public static final String LABEL_KEY_PROPERTY = "labelKey";
	public static final String LABEL_ICON_PROPERTY = "labelIcon";
	public static final String WAY_COLOR_PROPERTY = "color";
	// Only the routes mapped as a way have the dark edge, as in the AR view.
	public static final String WAY_CASING_COLOR_PROPERTY = "casingColor";
	// The colours of a hull's fill and outline, faded with its pin while the display filters
	// leave none of its routes, see GeometrySpec.isFilteredOut.
	public static final String HULL_FILL_COLOR_PROPERTY = "fillColor";
	public static final String HULL_OUTLINE_COLOR_PROPERTY = "outlineColor";

	public static final class GeometrySpec {
		private static final String LABEL_IMAGE_PREFIX = "ctw-hull-label-";

		public final String key;
		public final List<MapCoordinate> coordinates;
		public final boolean polygon;
		public final int fillColor;
		public final int strokeColor;
		public final float minZoom;
		public final float maxZoom;
		public final MapCoordinate labelCoordinate;
		public final String labelName;
		public final int relationElementCount;
		// Whether relationElementCount counts only the routes matching the display filters, see
		// ClimbingRouteCounter.RouteSummary.isFiltered.
		public final boolean routeCountFiltered;
		// The climbing styles the pin of the crag shows, see ClimbingRouteCounter.pinStyles.
		public final List<GeoNode.ClimbingStyle> pinStyles;
		// The route count per grade index the pin of the crag or area shows in its grade halo,
		// null for a pin without it, see ClimbingRouteCounter.pinGrades.
		public final SortedMap<Integer, Integer> pinGrades;
		public final float labelMaxZoom;
		public final OsmCollectionEntity collection;
		// The route a climbing=route way is drawn as, null for anything else.
		public final RouteWay route;

		public GeometrySpec(String key, List<MapCoordinate> coordinates, boolean polygon,
		                    int fillColor,
		             int strokeColor, float minZoom, float maxZoom, MapCoordinate labelCoordinate,
		             String labelName, int relationElementCount, boolean routeCountFiltered,
		             List<GeoNode.ClimbingStyle> pinStyles,
		             SortedMap<Integer, Integer> pinGrades, float labelMaxZoom,
		             OsmCollectionEntity collection, RouteWay route) {
			this.key = key;
			this.coordinates = coordinates;
			this.polygon = polygon;
			this.fillColor = fillColor;
			this.strokeColor = strokeColor;
			this.minZoom = minZoom;
			this.maxZoom = maxZoom;
			this.labelCoordinate = labelCoordinate;
			this.labelName = labelName;
			this.relationElementCount = relationElementCount;
			this.routeCountFiltered = routeCountFiltered;
			this.pinStyles = pinStyles;
			this.pinGrades = pinGrades;
			this.labelMaxZoom = labelMaxZoom;
			this.collection = collection;
			this.route = route;
		}

		public String getLabelImageId() {
			StringBuilder styles = new StringBuilder();
			for (GeoNode.ClimbingStyle style : pinStyles) {
				styles.append('-').append(style.name());
			}
			String grades = ClimbingRouteCounter.pinGradesKey(pinGrades);
			return LABEL_IMAGE_PREFIX + key.replace('|', '-') + styles + "-"
					+ relationElementCount + (routeCountFiltered ? "-filtered" : "")
					+ (grades.isEmpty() ? "" : "-" + grades);
		}

		/**
		 * The pin of the crag or area relation at the location, with its route count, its
		 * styles and its grades, as the map labels the hull and the A.R. view pins it; see
		 * ClimbingRouteCounter.pin.
		 */
		public GeoNode pin(MapCoordinate location) {
			return ClimbingRouteCounter.pin(collection, location, relationElementCount,
					routeCountFiltered, pinStyles, pinGrades);
		}

		/**
		 * @return whether the display filters leave none of the routes of the crag or area: the
		 * map fades its pin and its hull out, and a tap on the pin does nothing, as it does with
		 * any pin the filters leave out, while the A.R. view hides them, as it hides those pins
		 */
		public boolean isFilteredOut() {
			return routeCountFiltered && relationElementCount == 0;
		}

		public boolean isLabelVisibleAt(double zoom) {
			return labelCoordinate != null && labelName != null && !labelName.isEmpty()
					&& zoom >= minZoom && labelMaxZoom > 0 && zoom < labelMaxZoom;
		}

		/** Whether the hull, or the line, shows at the zoom. */
		public boolean isDrawnAt(double zoom) {
			return zoom >= minZoom && (maxZoom <= 0 || zoom <= maxZoom);
		}
	}

	/**
	 * The key of the collection among those of every OSM type, as the pins of the collections
	 * have it, see collectionKey(GeoNode).
	 */
	public static String collectionKey(OsmCollectionEntity collection) {
		return collection.osmType.name() + "|" + collection.osmID;
	}

	/** The key of the collection the pin is of, see collectionKey(OsmCollectionEntity). */
	public static String collectionKey(GeoNode pin) {
		return pin.jsonNodeInfo.optString(ClimbingTags.KEY_TYPE) + "|" + pin.osmID;
	}

	private static final int AREA_FILL_COLOR = DisplayableGeoNode.AREA_HULL_COLOR;
	private static final int CRAG_FILL_COLOR = DisplayableGeoNode.CRAG_HULL_COLOR;
	private static final int HULL_OUTLINE_COLOR = 0xff000000;
	private static final double AREA_PADDING_DEGREES = 0.00005;
	private static final double CRAG_PADDING_DEGREES = 0.00001;
	private static final double OTHER_PADDING_DEGREES = 0.00001;
	private static final int HULL_BUFFER_QUADRANT_SEGMENTS = 16;
	private static final int YELLOW_FILL_COLOR =
			ColorUtils.setAlphaComponent(0xffff00, DisplayableGeoNode.HULL_FILL_ALPHA);
	private static final int WAY_COLOR = 0xee3c3c3c;
	// How far around a point its areas and crags are looked for, see zoomsAt: those only
	// touching it are found too.
	private static final double ZOOMS_AT_MARGIN_DEGREES = 0.00005;

	private final DataManager dataManager = new DataManager();

	public List<GeometrySpec> load(Context context, MapBounds bounds) {
		return load(context, bounds, dataManager, OsmEntity.EntityClimbingType.features());
	}

	public List<GeometrySpec> load(Context context, MapBounds bounds,
	                               OsmEntity.EntityClimbingType... types) {
		return load(context, bounds, dataManager, types);
	}

	/**
	 * The geometry of every climbing feature type in the bounds.
	 *
	 * @param dataManager reads the collections and their nodes; a CachedDataManager shares what
	 *                    it read with the other loaders of the view
	 */
	public List<GeometrySpec> load(Context context, MapBounds bounds, DataManager dataManager) {
		return load(context, bounds, dataManager, OsmEntity.EntityClimbingType.features());
	}

	/**
	 * The geometry of the given types in the bounds: none without a type.
	 *
	 * @param dataManager see {@link #load(Context, MapBounds, DataManager)}
	 */
	public List<GeometrySpec> load(Context context, MapBounds bounds, DataManager dataManager,
	                               OsmEntity.EntityClimbingType... types) {
		return loadWithZooms(context, bounds, dataManager, types).geometries;
	}

	/** What a load read: the geometry, and the zooms from which the map shows the pins. */
	public static final class Loaded {
		public final List<GeometrySpec> geometries;
		/**
		 * The zooms of the area and crag relations, which their geometries have too, and of the
		 * pins of their nodes, see PinZoomWindows.
		 */
		public final PinZoomWindows.Result zooms;

		Loaded(List<GeometrySpec> geometries, PinZoomWindows.Result zooms) {
			this.geometries = geometries;
			this.zooms = zooms;
		}
	}

	/**
	 * The geometry of every climbing feature type in the bounds, with the zooms of the pins of
	 * the nodes, for the map.
	 *
	 * @param dataManager see {@link #load(Context, MapBounds, DataManager)}
	 */
	public Loaded loadWithZooms(Context context, MapBounds bounds, DataManager dataManager) {
		return loadWithZooms(context, bounds, dataManager,
				OsmEntity.EntityClimbingType.features());
	}

	private Loaded loadWithZooms(Context context, MapBounds bounds, DataManager dataManager,
	                             OsmEntity.EntityClimbingType... types) {
		ClimbingRouteCounter routeCounter = ClimbingRouteCounter.forDatabase(context, dataManager);
		// The collections of every type first, then their nodes in one read rather than one a
		// collection.
		List<OsmCollectionEntity> collections = new ArrayList<>();
		List<Long> nodeIds = new ArrayList<>();
		for (OsmEntity.EntityClimbingType type : types) {
			if (type == OsmEntity.EntityClimbingType.NAN) {
				continue;
			}
			List<Long> ids = dataManager.loadCollectionBBox(context, bounds, type);
			for (OsmCollectionEntity collection
					: dataManager.loadCollectionData(context, ids).values()) {
				collections.add(collection);
				nodeIds.addAll(collection.osmNodes);
			}
		}
		Map<Long, OsmNode> loadedNodes = nodeIds.isEmpty() ? Collections.emptyMap()
				: dataManager.loadNodeData(context, nodeIds);
		PinZoomWindows.Result zooms = PinZoomWindows.compute(toSites(collections, loadedNodes,
				ids -> dataManager.loadCollectionData(context, ids).values()));

		List<GeometrySpec> result = new ArrayList<>();
		for (OsmCollectionEntity collection : collections) {
			Map<Long, OsmNode> nodes = nodesOf(collection, loadedNodes);
			ClimbingRouteCounter.RouteSummary routes =
					collection.entityClimbingType == OsmEntity.EntityClimbingType.area
							|| collection.entityClimbingType == OsmEntity.EntityClimbingType.crag
							? routeCounter.summarize(collection, nodes) : null;
			List<MapCoordinate> coordinates = toCoordinates(collection, nodes,
					routes != null ? routes.getRoutePartNodes() : Collections.emptySet());
			// Hulls are drawn around any number of points, but a way needs two for its line.
			// A crag or area without any route has no hull, see toCoordinates.
			if (coordinates.isEmpty() || (coordinates.size() < 2
					&& collection.osmType == OsmEntity.EntityOsmType.way)) {
				continue;
			}
			int routeCount = -1;
			boolean routeCountFiltered = false;
			List<GeoNode.ClimbingStyle> pinStyles =
					GeoNode.getClimbingStyles(collection.getTags());
			SortedMap<Integer, Integer> pinGrades = Collections.emptySortedMap();
			if (routes != null) {
				routeCount = routes.getMatchingRouteCount();
				routeCountFiltered = routes.isFiltered();
				pinStyles = ClimbingRouteCounter.pinStyles(collection, routes);
				pinGrades = ClimbingRouteCounter.pinGrades(routes);
			}
			addGeometry(result, collection, coordinates, routeCount, routeCountFiltered,
					pinStyles, pinGrades, toRouteWay(collection, nodes), zooms);
		}
		return new Loaded(result, zooms);
	}

	/**
	 * The zooms at which the map shows the pin of the area or crag relation, as addGeometry
	 * gives them to its hull: its own, or the levels of its kind for one that has none, as one
	 * of no node stored. For centring the map on it, see PinZoomWindows.Window.lastPinZoom.
	 *
	 * @param zooms the zooms of the relations around it, see zoomsAt
	 */
	public static PinZoomWindows.Window pinWindow(PinZoomWindows.Result zooms,
	                                              OsmCollectionEntity relation) {
		PinZoomWindows.Window window = zooms.window(siteKey(relation.osmID));
		if (window != null) {
			return window;
		}
		return relation.entityClimbingType == OsmEntity.EntityClimbingType.area
				? new PinZoomWindows.Window(MapZoomLevels.AREA_MIN, MapZoomLevels.CRAG_MIN)
				: new PinZoomWindows.Window(MapZoomLevels.CRAG_MIN,
				MapZoomLevels.POI_AND_ROUTE_MIN);
	}

	/**
	 * The zooms of the area and crag relations at the point, and of the pins of their nodes,
	 * as a load of the map there gives them: for centring the map on one of them, or opening
	 * it where the pin of one of their nodes shows, without loading a view first.
	 */
	public static PinZoomWindows.Result zoomsAt(Context context, DataManager dataManager,
	                                            MapCoordinate point) {
		MapBounds bounds = new MapBounds(point.getLatitude() + ZOOMS_AT_MARGIN_DEGREES,
				point.getLongitude() + ZOOMS_AT_MARGIN_DEGREES,
				point.getLatitude() - ZOOMS_AT_MARGIN_DEGREES,
				point.getLongitude() - ZOOMS_AT_MARGIN_DEGREES);
		List<Long> ids = dataManager.loadCollectionBBox(context, bounds,
				OsmEntity.EntityClimbingType.area, OsmEntity.EntityClimbingType.crag);
		List<OsmCollectionEntity> collections =
				new ArrayList<>(dataManager.loadCollectionData(context, ids).values());
		List<Long> nodeIds = new ArrayList<>();
		for (OsmCollectionEntity collection : collections) {
			nodeIds.addAll(collection.osmNodes);
		}
		Map<Long, OsmNode> nodes = nodeIds.isEmpty() ? Collections.emptyMap()
				: dataManager.loadNodeData(context, nodeIds);
		return PinZoomWindows.compute(toSites(collections, nodes,
				missing -> dataManager.loadCollectionData(context, missing).values()));
	}

	/**
	 * The area and crag relations among the collections, as PinZoomWindows takes them. Their
	 * zooms depend on all they hold, never on the view: the areas and crags that are their
	 * members but not among the collections, being out of the bounds, are read too, and those
	 * these hold in turn, each with what it holds as one in the bounds, so that the crags of an
	 * area hand over at the same zoom whichever of them the bounds take in. Only their nodes
	 * are not told, none being in the bounds.
	 *
	 * @param loadedNodes     the nodes of the collections, those of their members included,
	 *                        nested ones too, as a relation stores them all
	 * @param loadCollections reads the ways and relations of the IDs
	 */
	static List<PinZoomWindows.Site> toSites(
			Collection<OsmCollectionEntity> collections, Map<Long, OsmNode> loadedNodes,
			Function<List<Long>, Collection<OsmCollectionEntity>> loadCollections) {
		// Those in the bounds first, then those read for them.
		Map<Long, OsmCollectionEntity> sites = new LinkedHashMap<>();
		for (OsmCollectionEntity collection : collections) {
			if (isSite(collection)) {
				sites.put(collection.osmID, collection);
			}
		}
		int inBounds = sites.size();
		Map<Long, List<Long>> memberIds = new HashMap<>();
		Set<Long> asked = new HashSet<>();
		List<OsmCollectionEntity> unread = new ArrayList<>(sites.values());
		// A level of the nest a turn, each member asked for once.
		while (!unread.isEmpty()) {
			List<Long> missing = new ArrayList<>();
			for (OsmCollectionEntity site : unread) {
				List<Long> members =
						RelationMembers.relationRefs(RelationMembers.of(site.jsonNodeInfo));
				memberIds.put(site.osmID, members);
				for (Long member : members) {
					if (!sites.containsKey(member) && asked.add(member)) {
						missing.add(member);
					}
				}
			}
			unread = new ArrayList<>();
			if (missing.isEmpty()) {
				break;
			}
			for (OsmCollectionEntity collection : loadCollections.apply(missing)) {
				// One without any node stored is nowhere: no pin to stand apart from.
				if (isSite(collection) && hasLocation(collection)
						&& !sites.containsKey(collection.osmID)) {
					sites.put(collection.osmID, collection);
					unread.add(collection);
				}
			}
		}

		List<PinZoomWindows.Site> result = new ArrayList<>();
		for (OsmCollectionEntity site : sites.values()) {
			List<String> children = new ArrayList<>();
			Set<Long> memberNodes = new HashSet<>();
			for (Long memberId : memberIds.get(site.osmID)) {
				OsmCollectionEntity member = sites.get(memberId);
				if (member != null && member != site) {
					children.add(siteKey(memberId));
					memberNodes.addAll(member.osmNodes);
				}
			}
			List<MapCoordinate> routeStarts = new ArrayList<>();
			for (Long nodeId : site.osmNodes) {
				OsmNode node = loadedNodes.get(nodeId);
				if (node != null && !memberNodes.contains(nodeId) && isRouteStart(node)) {
					routeStarts.add(new MapCoordinate(node.decimalLatitude, node.decimalLongitude));
				}
			}
			result.add(toSite(site, children, routeStarts,
					result.size() < inBounds ? site.osmNodes : Collections.emptyList()));
		}
		return result;
	}

	private static PinZoomWindows.Site toSite(OsmCollectionEntity site, List<String> children,
	                                          List<MapCoordinate> routeStarts,
	                                          Collection<Long> nodes) {
		MapCoordinate center = DataManager.collectionCenter(site);
		MapCoordinate south = new MapCoordinate(site.bBoxSouth, center.getLongitude());
		MapCoordinate north = new MapCoordinate(site.bBoxNorth, center.getLongitude());
		MapCoordinate west = new MapCoordinate(center.getLatitude(), site.bBoxWest);
		MapCoordinate east = new MapCoordinate(center.getLatitude(), site.bBoxEast);
		double size = Math.max(PinZoomWindows.distanceMeters(south, north),
				PinZoomWindows.distanceMeters(west, east));
		return new PinZoomWindows.Site(siteKey(site.osmID),
				site.entityClimbingType == OsmEntity.EntityClimbingType.area, center, size,
				children, routeStarts, nodes);
	}

	/** @return whether the collection is an area or crag relation, which has zooms of its own */
	private static boolean isSite(OsmCollectionEntity collection) {
		return collection.osmType == OsmEntity.EntityOsmType.relation
				&& (collection.entityClimbingType == OsmEntity.EntityClimbingType.area
				|| collection.entityClimbingType == OsmEntity.EntityClimbingType.crag)
				&& !isRouteRelation(collection);
	}

	/** @return whether the collection has a bounding box, see OsmCollectionEntity.computeCache */
	private static boolean hasLocation(OsmCollectionEntity collection) {
		return collection.bBoxNorth != 0 || collection.bBoxSouth != 0
				|| collection.bBoxEast != 0 || collection.bBoxWest != 0;
	}

	/** The key of an area or crag relation among the sites of PinZoomWindows. */
	public static String siteKey(long relationId) {
		return Long.toString(relationId);
	}

	/**
	 * The collection's own nodes among the loaded ones, by ID: the route counter takes them as
	 * the collection's, see ClimbingRouteCounter.summarize.
	 */
	private static Map<Long, OsmNode> nodesOf(OsmCollectionEntity collection,
	                                          Map<Long, OsmNode> loadedNodes) {
		Map<Long, OsmNode> nodes = new HashMap<>();
		for (Long id : collection.osmNodes) {
			OsmNode node = loadedNodes.get(id);
			if (node != null) {
				nodes.put(id, node);
			}
		}
		return nodes;
	}

	/**
	 * The zooms at which what is drawn of the geometries changes: where their hulls and lines
	 * come and go, and where their labels go. Between two zooms crossing none of them (see
	 * MapZoomLevels.crosses), the layers draw the same of the geometries.
	 */
	public static Set<Float> zoomLevels(List<GeometrySpec> geometries) {
		Set<Float> levels = new HashSet<>();
		for (GeometrySpec geometry : geometries) {
			levels.add(geometry.minZoom);
			if (geometry.maxZoom > 0) {
				levels.add(geometry.maxZoom);
			}
			if (geometry.labelMaxZoom > 0) {
				levels.add(geometry.labelMaxZoom);
			}
		}
		return levels;
	}

	/**
	 * The hulls in view at the zoom, as polygons in their fill and outline colours: one source
	 * for the fill and the outline, which a line layer draws along the polygons' rings. Those of
	 * the crags and areas the display filters leave no route of fade out, as their pins do, see
	 * GeometrySpec.isFilteredOut.
	 */
	public String buildHullGeoJson(List<GeometrySpec> geometries, double zoom) {
		return buildHullGeoJson(geometries, zoom, GeometrySpec::isFilteredOut);
	}

	/**
	 * @param ghosted whether a hull fades out like a ghost pin, see DisplayableGeoNode#setGhost:
	 *                the editors fade out all but those of what is being edited
	 */
	public String buildHullGeoJson(List<GeometrySpec> geometries, double zoom,
	                               Predicate<GeometrySpec> ghosted) {
		StringBuilder result = new StringBuilder("{\"type\":\"FeatureCollection\",\"features\":[");
		boolean firstFeature = true;
		for (GeometrySpec geometry : sortByHullDrawOrder(geometries)) {
			if (!geometry.polygon || !geometry.isDrawnAt(zoom)) {
				continue;
			}
			if (!firstFeature) {
				result.append(',');
			}
			firstFeature = false;
			boolean ghost = ghosted.test(geometry);
			result.append("{\"type\":\"Feature\",\"properties\":{\"")
					.append(HULL_FILL_COLOR_PROPERTY).append("\":\"")
					.append(toRgba(ghost ? toGhost(geometry.fillColor) : geometry.fillColor))
					.append("\",\"").append(HULL_OUTLINE_COLOR_PROPERTY).append("\":\"")
					.append(toRgba(ghost ? toGhost(geometry.strokeColor) : geometry.strokeColor))
					.append("\"},\"geometry\":{\"type\":\"Polygon\",\"coordinates\":[");
			appendClosedCoordinates(result, geometry.coordinates);
			result.append("]}}");
		}
		return result.append("]}").toString();
	}

	public String buildHullLabelGeoJson(List<GeometrySpec> geometries, double zoom) {
		return featureCollection(buildHullLabelFeatures(geometries, zoom));
	}

	/** The GeoJSON collection of the features, themselves GeoJSON. */
	public static String featureCollection(List<String> features) {
		StringBuilder result = new StringBuilder("{\"type\":\"FeatureCollection\",\"features\":[");
		for (int index = 0; index < features.size(); index++) {
			if (index > 0) {
				result.append(',');
			}
			result.append(features.get(index));
		}
		return result.append("]}").toString();
	}

	/**
	 * Builds one GeoJSON point feature per visible relation label, so the labels can share a
	 * source (and therefore a depth-sorted symbol layer) with the POI pins.
	 */
	public List<String> buildHullLabelFeatures(List<GeometrySpec> geometries, double zoom) {
		List<String> features = new ArrayList<>();
		for (GeometrySpec geometry : geometries) {
			if (!geometry.isLabelVisibleAt(zoom)) {
				continue;
			}
			StringBuilder result = new StringBuilder("{\"type\":\"Feature\",\"properties\":{\"")
					.append(LABEL_KEY_PROPERTY).append("\":");
			appendJsonString(result, geometry.key);
			result.append(",\"name\":");
			appendJsonString(result, geometry.labelName);
			result.append(",\"").append(LABEL_ICON_PROPERTY).append("\":");
			appendJsonString(result, geometry.getLabelImageId());
			result.append("},\"geometry\":{\"type\":\"Point\",\"coordinates\":");
			appendCoordinate(result, geometry.labelCoordinate);
			result.append("}}");
			features.add(result.toString());
		}
		return features;
	}

	/**
	 * @param ghosted whether a route mapped as a way fades out like a ghost pin, see
	 *                DisplayableGeoNode#setGhost
	 * @param faded   whether a route mapped as a way fades as one of the others of its start,
	 *                whose pin shows another, see RouteStartPicks.fades; less than a ghost
	 */
	public String buildWayGeoJson(List<GeometrySpec> geometries, double zoom,
	                              Predicate<GeometrySpec> ghosted,
	                              Predicate<GeometrySpec> faded) {
		StringBuilder result = new StringBuilder("{\"type\":\"FeatureCollection\",\"features\":[");
		boolean firstFeature = true;
		for (GeometrySpec geometry : geometries) {
			if (geometry.polygon || !geometry.isDrawnAt(zoom)) {
				continue;
			}
			if (!firstFeature) {
				result.append(',');
			}
			firstFeature = false;
			boolean ghost = geometry.route != null && ghosted.test(geometry);
			float fade = !ghost && geometry.route != null && faded.test(geometry)
					? DisplayableGeoNode.LINE_OTHER_ROUTE_ALPHA : 1;
			result.append("{\"type\":\"Feature\",\"properties\":{\"")
					.append(WAY_COLOR_PROPERTY).append("\":\"")
					.append(toRgba(ghost ? toGhost(geometry.strokeColor)
							: fade(geometry.strokeColor, fade)))
					.append('\"');
			if (geometry.route != null) {
				int casingColor = DisplayableGeoNode.LINE_CASING_COLOR;
				result.append(",\"").append(WAY_CASING_COLOR_PROPERTY).append("\":\"")
						.append(toRgba(ghost ? toGhost(casingColor) : fade(casingColor, fade)))
						.append('\"');
			}
			result.append("},\"geometry\":{\"type\":\"LineString\",\"coordinates\":");
			appendCoordinates(result, geometry.coordinates, false);
			result.append("}}");
		}
		return result.append("]}").toString();
	}

	/**
	 * MapLibre paints features of one layer in source order, so hulls are emitted bottom-up:
	 * areas first, then crags, then other climbing collections.
	 * The sort is stable, keeping the load order within each type.
	 */
	private static List<GeometrySpec> sortByHullDrawOrder(List<GeometrySpec> geometries) {
		List<GeometrySpec> sorted = new ArrayList<>(geometries);
		Collections.sort(sorted, (first, second) ->
				Integer.compare(hullDrawRank(first), hullDrawRank(second)));
		return sorted;
	}

	private static int hullDrawRank(GeometrySpec geometry) {
		if (geometry.collection == null) {
			return 2;
		}
		switch (geometry.collection.entityClimbingType) {
			case area:
				return 0;
			case crag:
				return 1;
			default:
				return 2;
		}
	}

	private void appendClosedCoordinates(StringBuilder result, List<MapCoordinate> coordinates) {
		appendCoordinates(result, coordinates, true);
	}

	private void appendCoordinates(StringBuilder result, List<MapCoordinate> coordinates, boolean close) {
		result.append('[');
		for (int index = 0; index < coordinates.size(); index++) {
			if (index > 0) {
				result.append(',');
			}
			appendCoordinate(result, coordinates.get(index));
		}
		if (close && !coordinates.isEmpty()
				&& !coordinates.get(0).equals(coordinates.get(coordinates.size() - 1))) {
			result.append(',');
			appendCoordinate(result, coordinates.get(0));
		}
		result.append(']');
	}

	private void appendCoordinate(StringBuilder result, MapCoordinate coordinate) {
		result.append('[').append(coordinate.getLongitude()).append(',')
				.append(coordinate.getLatitude()).append(']');
	}

	private void appendJsonString(StringBuilder result, String value) {
		result.append('"');
		for (int index = 0; index < value.length(); index++) {
			char character = value.charAt(index);
			switch (character) {
				case '"':
					result.append("\\\"");
					break;
				case '\\':
					result.append("\\\\");
					break;
				case '\b':
					result.append("\\b");
					break;
				case '\f':
					result.append("\\f");
					break;
				case '\n':
					result.append("\\n");
					break;
				case '\r':
					result.append("\\r");
					break;
				case '\t':
					result.append("\\t");
					break;
				default:
					if (character < 0x20) {
						result.append("\\u00");
						String hex = Integer.toHexString(character);
						if (hex.length() == 1) {
							result.append('0');
						}
						result.append(hex);
					} else {
						result.append(character);
					}
			}
		}
		result.append('"');
	}

	/** The line of a feature mapped as a way, in the colour; see {@link #toRouteWay} for route. */
	private GeometrySpec wayLine(OsmCollectionEntity collection, List<MapCoordinate> coordinates,
	                             int color, RouteWay route, PinZoomWindows.Result zooms) {
		return new GeometrySpec(geometryKey(collection), coordinates, false, 0, color,
				wayMinZoom(collection, zooms), 0, null, null, 0, false, Collections.emptyList(),
				Collections.emptySortedMap(), 0, collection, route);
	}

	/**
	 * The colour faded out as a pin the display filters leave out, see
	 * DisplayableGeoNode#setGhost.
	 */
	// The colour, as see-through as the share of its alpha.
	private static int fade(int color, float share) {
		return share >= 1 ? color
				: ColorUtils.setAlphaComponent(color, Math.round(Color.alpha(color) * share));
	}

	private static int toGhost(int color) {
		return ColorUtils.setAlphaComponent(color,
				Color.alpha(color) * DisplayableGeoNode.POI_ICON_ALPHA_HIDDEN / 255);
	}

	private String toRgba(int color) {
		int alpha = color >>> 24;
		int red = color >> 16 & 0xff;
		int green = color >> 8 & 0xff;
		int blue = color & 0xff;
		return "rgba(" + red + "," + green + "," + blue + "," + alpha / 255.0 + ")";
	}

	void addGeometry(List<GeometrySpec> result, OsmCollectionEntity collection,
	                 List<MapCoordinate> coordinates) {
		addGeometry(result, collection, coordinates, -1, null);
	}

	void addGeometry(List<GeometrySpec> result, OsmCollectionEntity collection,
	                 List<MapCoordinate> coordinates, int relationElementCountOverride,
	                 RouteWay route) {
		addGeometry(result, collection, coordinates, relationElementCountOverride, false, route);
	}

	/**
	 * @param routeCountFiltered whether relationElementCountOverride counts only the routes
	 *                           matching the display filters
	 * @param route              the route a climbing=route way is drawn as, see
	 *                           {@link #toRouteWay}
	 */
	void addGeometry(List<GeometrySpec> result, OsmCollectionEntity collection,
	                 List<MapCoordinate> coordinates, int relationElementCountOverride,
	                 boolean routeCountFiltered, RouteWay route) {
		addGeometry(result, collection, coordinates, relationElementCountOverride,
				routeCountFiltered, GeoNode.getClimbingStyles(collection.getTags()), route);
	}

	/**
	 * @param pinStyles the climbing styles the pin of a crag or area shows, see
	 *                  ClimbingRouteCounter.pinStyles
	 */
	void addGeometry(List<GeometrySpec> result, OsmCollectionEntity collection,
	                 List<MapCoordinate> coordinates, int relationElementCountOverride,
	                 boolean routeCountFiltered, Collection<GeoNode.ClimbingStyle> pinStyles,
	                 RouteWay route) {
		addGeometry(result, collection, coordinates, relationElementCountOverride,
				routeCountFiltered, pinStyles, Collections.emptySortedMap(), route);
	}

	/**
	 * @param pinGrades the route count per grade index the pin of a crag or area shows in its
	 *                  grade halo, null for a pin without it, see ClimbingRouteCounter.pinGrades
	 */
	void addGeometry(List<GeometrySpec> result, OsmCollectionEntity collection,
	                 List<MapCoordinate> coordinates, int relationElementCountOverride,
	                 boolean routeCountFiltered, Collection<GeoNode.ClimbingStyle> pinStyles,
	                 SortedMap<Integer, Integer> pinGrades, RouteWay route) {
		addGeometry(result, collection, coordinates, relationElementCountOverride,
				routeCountFiltered, pinStyles, pinGrades, route, PinZoomWindows.Result.EMPTY);
	}

	/**
	 * @param zooms the zooms of the area and crag relations and of the pins of their nodes, see
	 *              PinZoomWindows: the hull of an area or crag relation shows from where its
	 *              pin does, and its pin up to where it hands over to what it holds; a way
	 *              shows with the pins of its nodes. An area or crag without zooms of its own
	 *              shows from the level of its kind to the next
	 */
	void addGeometry(List<GeometrySpec> result, OsmCollectionEntity collection,
	                 List<MapCoordinate> coordinates, int relationElementCountOverride,
	                 boolean routeCountFiltered, Collection<GeoNode.ClimbingStyle> pinStyles,
	                 SortedMap<Integer, Integer> pinGrades, RouteWay route,
	                 PinZoomWindows.Result zooms) {
		// Route relations, such as the pitches of a multi-pitch route, get no hull, as in the AR
		// view.
		if (isRouteRelation(collection)) {
			return;
		}
		PinZoomWindows.Window window = collection.osmType == OsmEntity.EntityOsmType.relation
				? zooms.window(siteKey(collection.osmID)) : null;
		switch (collection.entityClimbingType) {
			case area:
				addHullPolygon(result, collection, coordinates, AREA_FILL_COLOR, HULL_OUTLINE_COLOR,
						AREA_PADDING_DEGREES,
						window != null ? window.start : MapZoomLevels.AREA_MIN, 0,
						window != null ? window.handover : MapZoomLevels.CRAG_MIN,
						relationElementCountOverride, routeCountFiltered, pinStyles, pinGrades);
				break;
			case route:
				if (collection.osmType == OsmEntity.EntityOsmType.way) {
					// In the colour of its grade, as in the AR view.
					result.add(wayLine(collection, coordinates, route != null
							? ColorUtils.setAlphaComponent(route.color, DisplayableGeoNode.LINE_ALPHA)
							: WAY_COLOR, route, zooms));
				}
				break;
			case crag:
				if (collection.osmType == OsmEntity.EntityOsmType.way) {
					result.add(wayLine(collection, coordinates, WAY_COLOR, null, zooms));
				} else {
					addHullPolygon(result, collection, coordinates, CRAG_FILL_COLOR,
							HULL_OUTLINE_COLOR, CRAG_PADDING_DEGREES,
							window != null ? window.start : MapZoomLevels.CRAG_MIN, 0,
							window != null ? window.handover : MapZoomLevels.POI_AND_ROUTE_MIN,
							relationElementCountOverride, routeCountFiltered, pinStyles,
							pinGrades);
				}
				break;
			case artificial:
				if (collection.osmType == OsmEntity.EntityOsmType.way) {
					result.add(wayLine(collection, coordinates, WAY_COLOR, null, zooms));
				} else {
					addHullPolygon(result, collection, coordinates, YELLOW_FILL_COLOR,
							HULL_OUTLINE_COLOR, OTHER_PADDING_DEGREES, MapZoomLevels.AREA_MIN, 0, 0, -1,
							false, pinStyles, pinGrades);
				}
				break;
			default:
				break;
		}
	}

	/**
	 * Ways are drawn only while their POIs are: gyms from the area level, everything else from
	 * where the pin of the first of its nodes shows, the POI level for nodes in no crag or area
	 * (see MapLibreMapWidget#isPoiVisibleAtZoom).
	 */
	private static float wayMinZoom(OsmCollectionEntity collection,
	                                PinZoomWindows.Result zooms) {
		return collection.entityClimbingType == OsmEntity.EntityClimbingType.artificial
				? MapZoomLevels.AREA_MIN : zooms.wayZoom(collection.osmNodes);
	}

	private void addHullPolygon(List<GeometrySpec> result, OsmCollectionEntity collection,
	                            List<MapCoordinate> coordinates, int fillColor, int strokeColor,
	                            double paddingDegrees, float minZoom, float maxZoom,
	                            float labelMaxZoom, int relationElementCountOverride,
	                            boolean routeCountFiltered,
	                            Collection<GeoNode.ClimbingStyle> pinStyles,
	                            SortedMap<Integer, Integer> pinGrades) {
		// One or two points are enough: their hull is a point or a line, which the padding buffers
		// into a polygon.
		if (coordinates.isEmpty()) {
			return;
		}
		Coordinate[] points = new Coordinate[coordinates.size()];
		for (int index = 0; index < coordinates.size(); index++) {
			MapCoordinate coordinate = coordinates.get(index);
			points[index] = new Coordinate(coordinate.getLongitude(), coordinate.getLatitude());
		}
		Geometry hull = new ConvexHull(points, new GeometryFactory()).getConvexHull();
		if (paddingDegrees > 0) {
			hull = hull.buffer(paddingDegrees, HULL_BUFFER_QUADRANT_SEGMENTS);
		}
		List<MapCoordinate> hullCoordinates = new ArrayList<>();
		for (Coordinate coordinate : hull.getCoordinates()) {
			hullCoordinates.add(new MapCoordinate(coordinate.y, coordinate.x));
		}
		if (hullCoordinates.size() >= 3) {
			String labelName = null;
			MapCoordinate labelCoordinate = null;
			int relationElementCount = 0;
			if (labelMaxZoom > 0 && collection.osmType == OsmEntity.EntityOsmType.relation) {
				// Counted for unnamed ones too, which the A.R. view pins without a label.
				relationElementCount = relationElementCountOverride >= 0
						? relationElementCountOverride : collection.osmMembers.size();
				labelName = collection.getTags().optString(ClimbingTags.KEY_NAME, "").trim();
				if (!labelName.isEmpty()) {
					Coordinate centroid = hull.getCentroid().getCoordinate();
					labelCoordinate = new MapCoordinate(centroid.y, centroid.x);
				}
			}
			result.add(new GeometrySpec(geometryKey(collection), hullCoordinates, true, fillColor,
					strokeColor, minZoom, maxZoom, labelCoordinate, labelName,
					relationElementCount, routeCountFiltered && relationElementCountOverride >= 0,
					StyleGrid.sorted(pinStyles), pinGrades, labelMaxZoom, collection, null));
		}
	}

	/**
	 * @return whether the collection is a relation of a route, tagged climbing=route or
	 * type=route
	 */
	static boolean isRouteRelation(OsmCollectionEntity collection) {
		return collection.osmType == OsmEntity.EntityOsmType.relation
				&& (collection.entityClimbingType == OsmEntity.EntityClimbingType.route
				|| ClimbingTags.VALUE_ROUTE.equals(
						collection.getTags().optString(ClimbingTags.KEY_TYPE)));
	}

	/**
	 * @return the route a climbing=route way is drawn as, null for anything else
	 */
	static RouteWay toRouteWay(OsmCollectionEntity collection, Map<Long, OsmNode> nodes) {
		if (collection.entityClimbingType != OsmEntity.EntityClimbingType.route
				|| collection.osmType != OsmEntity.EntityOsmType.way) {
			return null;
		}
		try {
			return RouteWay.fromWay(collection, nodes);
		} catch (JSONException ignore) {
			return null;
		}
	}

	private String geometryKey(OsmCollectionEntity collection) {
		return collection.entityClimbingType.name() + "|" + collection.osmType.name() + "|"
				+ collection.osmID;
	}

	/**
	 * The hull of a crag or area relation is drawn around its routes only: where they start,
	 * their tops, and the whole of those mapped as ways and relations, the anchors between their
	 * pitches and the points along their lines included. It leaves out belays and any outline of
	 * the rock mapped with them; without any route, it has none. Anything else is drawn through
	 * all its nodes.
	 *
	 * @param routePartNodes the nodes of the routes mapped as ways and relations the collection
	 *                       holds, see ClimbingRouteCounter.RouteSummary.getRoutePartNodes
	 */
	static List<MapCoordinate> toCoordinates(OsmCollectionEntity collection,
	                                         Map<Long, OsmNode> nodes,
	                                         Set<Long> routePartNodes) {
		boolean routesOnly = collection.osmType == OsmEntity.EntityOsmType.relation
				&& (collection.entityClimbingType == OsmEntity.EntityClimbingType.area
				|| collection.entityClimbingType == OsmEntity.EntityClimbingType.crag);
		List<MapCoordinate> coordinates = new ArrayList<>();
		for (Long nodeId : collection.osmNodes) {
			OsmNode node = nodes.get(nodeId);
			if (node != null && (!routesOnly || isRouteStart(node) || RouteWay.isRouteTop(node)
					|| routePartNodes.contains(nodeId))) {
				coordinates.add(new MapCoordinate(node.decimalLatitude, node.decimalLongitude));
			}
		}
		return coordinates;
	}

	/**
	 * @return whether the node is where a route starts: a route_bottom, or a route or boulder
	 * mapped as a node, but not a route_top
	 */
	private static boolean isRouteStart(OsmNode node) {
		return ClimbingTags.VALUE_ROUTE_BOTTOM.equals(
				node.getTags().optString(ClimbingTags.KEY_CLIMBING))
				|| ClimbingRouteCounter.takesRouteNumber(node);
	}
}
