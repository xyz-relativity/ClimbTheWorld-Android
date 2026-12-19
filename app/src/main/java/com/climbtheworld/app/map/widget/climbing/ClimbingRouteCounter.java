package com.climbtheworld.app.map.widget.climbing;

import android.content.Context;

import com.climbtheworld.app.configs.Configs;
import com.climbtheworld.app.map.marker.NodeDisplayFilters;
import com.climbtheworld.app.map.marker.StyleGrid;
import com.climbtheworld.app.map.model.MapCoordinate;
import com.climbtheworld.app.storage.DataManager;
import com.climbtheworld.app.storage.database.ClimbingTags;
import com.climbtheworld.app.storage.database.GeoNode;
import com.climbtheworld.app.storage.database.OsmCollectionEntity;
import com.climbtheworld.app.storage.database.OsmEntity;
import com.climbtheworld.app.storage.database.OsmNode;
import com.climbtheworld.app.storage.edit.RelationMembers;
import com.climbtheworld.app.storage.logbook.LogBookFilter;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Predicate;

/**
 * Counts the unique climbing routes contained in an OSM entity, recursively through nested
 * relations, and groups them by climbing style. A route tagged with several styles counts
 * towards each of them, and one tagged with none is counted apart. A route mapped with several
 * elements (a route way and its bottom and top nodes, or a bottom and a top node with the same
 * name) counts once. Must run off the UI thread when backed by the database.
 * <p>
 * With a route filter, such as the display filters, it also counts the routes that match it,
 * which a crag's or area's pin shows instead of all of them, see {@link #pin}.
 */
public final class ClimbingRouteCounter {

	public interface EntitySource {
		Map<Long, OsmNode> loadNodes(List<Long> ids);

		Map<String, OsmCollectionEntity> loadCollections(List<Long> ids);
	}

	public static final class RouteSummary {
		private final int routeCount;
		private final int matchingRouteCount;
		private final boolean filtered;
		// Whether the pins show the grades of their routes, see pinGrades.
		private final boolean gradeHalo;
		private final Map<GeoNode.ClimbingStyle, Integer> styleCounts;
		private final Map<GeoNode.ClimbingStyle, SortedMap<Integer, Integer>> styleGradeCounts;
		private final SortedMap<Integer, Integer> unstyledGradeCounts;
		// The same of the routes matching the route filter, while filtered.
		private final Map<GeoNode.ClimbingStyle, Integer> matchingStyleCounts;
		private final Map<GeoNode.ClimbingStyle, SortedMap<Integer, Integer>>
				matchingStyleGradeCounts;
		private final SortedMap<Integer, Integer> matchingUnstyledGradeCounts;
		// Route count per grade index, each route once whatever its styles, unknown grades left
		// out; then the same of the routes matching the route filter. See pinGrades.
		private final SortedMap<Integer, Integer> gradeCounts;
		private final SortedMap<Integer, Integer> matchingGradeCounts;
		private final double minLength;
		private final double maxLength;
		private final int minGrade;
		private final int maxGrade;
		private final List<String> routeNames;
		private final Set<Long> routePartNodes;

		private RouteSummary(int routeCount, int matchingRouteCount, boolean filtered,
		                     boolean gradeHalo,
		                     Map<GeoNode.ClimbingStyle, Integer> styleCounts,
		                     Map<GeoNode.ClimbingStyle, SortedMap<Integer, Integer>> styleGradeCounts,
		                     SortedMap<Integer, Integer> unstyledGradeCounts,
		                     Map<GeoNode.ClimbingStyle, Integer> matchingStyleCounts,
		                     Map<GeoNode.ClimbingStyle, SortedMap<Integer, Integer>>
				                     matchingStyleGradeCounts,
		                     SortedMap<Integer, Integer> matchingUnstyledGradeCounts,
		                     SortedMap<Integer, Integer> gradeCounts,
		                     SortedMap<Integer, Integer> matchingGradeCounts,
		                     double minLength, double maxLength, int minGrade, int maxGrade,
		                     List<String> routeNames, Set<Long> routePartNodes) {
			this.routeCount = routeCount;
			this.matchingRouteCount = matchingRouteCount;
			this.filtered = filtered;
			this.gradeHalo = gradeHalo;
			this.styleCounts = Collections.unmodifiableMap(styleCounts);
			this.styleGradeCounts = Collections.unmodifiableMap(styleGradeCounts);
			this.unstyledGradeCounts = Collections.unmodifiableSortedMap(unstyledGradeCounts);
			this.matchingStyleCounts = Collections.unmodifiableMap(matchingStyleCounts);
			this.matchingStyleGradeCounts = Collections.unmodifiableMap(matchingStyleGradeCounts);
			this.matchingUnstyledGradeCounts =
					Collections.unmodifiableSortedMap(matchingUnstyledGradeCounts);
			this.gradeCounts = Collections.unmodifiableSortedMap(gradeCounts);
			this.matchingGradeCounts = Collections.unmodifiableSortedMap(matchingGradeCounts);
			this.minLength = minLength;
			this.maxLength = maxLength;
			this.minGrade = minGrade;
			this.maxGrade = maxGrade;
			this.routeNames = Collections.unmodifiableList(routeNames);
			this.routePartNodes = Collections.unmodifiableSet(routePartNodes);
		}

		/** The count of all the routes, whatever the route filter; the rest of it covers them all. */
		public int getRouteCount() {
			return routeCount;
		}

		/**
		 * The count of the routes that match the route filter, or of all of them when it is not
		 * filtered; see isFiltered.
		 */
		public int getMatchingRouteCount() {
			return filtered ? matchingRouteCount : routeCount;
		}

		/**
		 * @return whether only some routes may match: a route filter is on, and there are routes
		 * for it to sort. A pin then shows the matching count, even 0, with the filter badge.
		 */
		public boolean isFiltered() {
			return filtered;
		}

		/**
		 * Shortest route length in meters, or {@link Double#NaN} when no route has a length.
		 */
		public double getMinLength() {
			return minLength;
		}

		/**
		 * Longest route length in meters, or {@link Double#NaN} when no route has a length.
		 */
		public double getMaxLength() {
			return maxLength;
		}

		/**
		 * Easiest route grade index, or {@link #UNKNOWN_GRADE} when no route has a grade.
		 */
		public int getMinGrade() {
			return minGrade;
		}

		/**
		 * Hardest route grade index, or {@link #UNKNOWN_GRADE} when no route has a grade.
		 */
		public int getMaxGrade() {
			return maxGrade;
		}

		/**
		 * Route count per climbing style; styles without routes are absent. Routes without a
		 * style tag are counted apart, see getUnstyledRouteCount.
		 */
		public Map<GeoNode.ClimbingStyle, Integer> getStyleCounts() {
			return styleCounts;
		}

		/**
		 * Route count per grade index for one style, ordered easiest first. Routes without a
		 * recognised grade are counted under {@link #UNKNOWN_GRADE}. Grades without routes are
		 * absent.
		 */
		public SortedMap<Integer, Integer> getGradeCounts(GeoNode.ClimbingStyle style) {
			SortedMap<Integer, Integer> result = styleGradeCounts.get(style);
			return result != null ? Collections.unmodifiableSortedMap(result)
					: Collections.unmodifiableSortedMap(new TreeMap<>());
		}

		/**
		 * The count of the routes tagged with no climbing style, which getStyleCounts leaves
		 * out.
		 */
		public int getUnstyledRouteCount() {
			int result = 0;
			for (int count : unstyledGradeCounts.values()) {
				result += count;
			}
			return result;
		}

		/**
		 * Route count per grade index of the routes tagged with no climbing style, ordered as
		 * getGradeCounts.
		 */
		public SortedMap<Integer, Integer> getUnstyledGradeCounts() {
			return unstyledGradeCounts;
		}

		/**
		 * The count of the routes of the style that match the route filter, or of all of them
		 * when it is not filtered; see getStyleCounts. The details dialog fades the rest out.
		 */
		public int getMatchingStyleCount(GeoNode.ClimbingStyle style) {
			Integer result = (filtered ? matchingStyleCounts : styleCounts).get(style);
			return result != null ? result : 0;
		}

		/**
		 * Route count per grade index of the routes of the style that match the route filter,
		 * or of all of them when it is not filtered, ordered as getGradeCounts.
		 */
		public SortedMap<Integer, Integer> getMatchingGradeCounts(GeoNode.ClimbingStyle style) {
			if (!filtered) {
				return getGradeCounts(style);
			}
			SortedMap<Integer, Integer> result = matchingStyleGradeCounts.get(style);
			return result != null ? Collections.unmodifiableSortedMap(result)
					: Collections.unmodifiableSortedMap(new TreeMap<>(GRADE_ORDER));
		}

		/**
		 * Route count per grade index of the routes tagged with no climbing style that match the
		 * route filter, or of all of them when it is not filtered, ordered as getGradeCounts.
		 */
		public SortedMap<Integer, Integer> getMatchingUnstyledGradeCounts() {
			return filtered ? matchingUnstyledGradeCounts : unstyledGradeCounts;
		}

		/**
		 * The count of the routes tagged with no climbing style that match the route filter, or
		 * of all of them when it is not filtered.
		 */
		public int getMatchingUnstyledRouteCount() {
			int result = 0;
			for (int count : getMatchingUnstyledGradeCounts().values()) {
				result += count;
			}
			return result;
		}

		/**
		 * Names of the counted routes; unnamed routes are absent.
		 */
		public List<String> getRouteNames() {
			return routeNames;
		}

		/**
		 * The nodes of the routes mapped as ways and relations among those counted, nested
		 * members' included: their bottoms, their tops, the anchors between their pitches and
		 * the points along their lines. The hull of a crag or area is drawn around them, see
		 * ClimbingGeometryBuilder.toCoordinates.
		 */
		public Set<Long> getRoutePartNodes() {
			return routePartNodes;
		}
	}

	public static final int UNKNOWN_GRADE = -1;
	// pinGradesKey's of a pin without the grade halo.
	private static final String NO_GRADE_HALO_KEY = "nohalo";

	private static final class Accumulator {
		// Null for none.
		private final Predicate<GeoNode> routeFilter;
		private int routeCount = 0;
		private int matchingRouteCount = 0;
		private final Map<GeoNode.ClimbingStyle, Integer> styleCounts =
				new EnumMap<>(GeoNode.ClimbingStyle.class);
		private final Map<GeoNode.ClimbingStyle, SortedMap<Integer, Integer>> styleGradeCounts =
				new EnumMap<>(GeoNode.ClimbingStyle.class);
		private final SortedMap<Integer, Integer> unstyledGradeCounts = new TreeMap<>(GRADE_ORDER);
		private final Map<GeoNode.ClimbingStyle, Integer> matchingStyleCounts =
				new EnumMap<>(GeoNode.ClimbingStyle.class);
		private final Map<GeoNode.ClimbingStyle, SortedMap<Integer, Integer>>
				matchingStyleGradeCounts = new EnumMap<>(GeoNode.ClimbingStyle.class);
		private final SortedMap<Integer, Integer> matchingUnstyledGradeCounts =
				new TreeMap<>(GRADE_ORDER);
		private final SortedMap<Integer, Integer> gradeCounts = new TreeMap<>();
		private final SortedMap<Integer, Integer> matchingGradeCounts = new TreeMap<>();
		private double minLength = Double.NaN;
		private double maxLength = Double.NaN;
		private int minGrade = UNKNOWN_GRADE;
		private int maxGrade = UNKNOWN_GRADE;
		private final List<String> routeNames = new ArrayList<>();
		private final boolean gradeHalo;

		private Accumulator(Predicate<GeoNode> routeFilter, boolean gradeHalo) {
			this.routeFilter = routeFilter;
			this.gradeHalo = gradeHalo;
		}

		private void addRoute(OsmEntity route) {
			JSONObject tags = route.getTags();
			routeCount++;
			boolean matches =
					routeFilter != null && routeFilter.test(new GeoNode(route.jsonNodeInfo));
			if (matches) {
				matchingRouteCount++;
			}
			String name = tags.optString(ClimbingTags.KEY_NAME).trim();
			if (!name.isEmpty()) {
				routeNames.add(name);
			}
			double length = RouteLength.parse(tags.optString(ClimbingTags.KEY_LENGTH));
			if (!Double.isNaN(length)) {
				minLength = Double.isNaN(minLength) ? length : Math.min(minLength, length);
				maxLength = Double.isNaN(maxLength) ? length : Math.max(maxLength, length);
			}
			int grade = Math.max(GeoNode.getLevelId(tags, ClimbingTags.KEY_GRADE_TAG), UNKNOWN_GRADE);
			if (grade != UNKNOWN_GRADE) {
				minGrade = minGrade == UNKNOWN_GRADE ? grade : Math.min(minGrade, grade);
				maxGrade = Math.max(maxGrade, grade);
				increment(gradeCounts, grade);
				if (matches) {
					increment(matchingGradeCounts, grade);
				}
			}
			List<GeoNode.ClimbingStyle> styles = GeoNode.getClimbingStyles(tags);
			if (styles.isEmpty()) {
				increment(unstyledGradeCounts, grade);
				if (matches) {
					increment(matchingUnstyledGradeCounts, grade);
				}
			}
			for (GeoNode.ClimbingStyle style : styles) {
				increment(styleCounts, style);
				increment(gradeCounts(styleGradeCounts, style), grade);
				if (matches) {
					increment(matchingStyleCounts, style);
					increment(gradeCounts(matchingStyleGradeCounts, style), grade);
				}
			}
		}

		private static SortedMap<Integer, Integer> gradeCounts(
				Map<GeoNode.ClimbingStyle, SortedMap<Integer, Integer>> styleGradeCounts,
				GeoNode.ClimbingStyle style) {
			SortedMap<Integer, Integer> grades = styleGradeCounts.get(style);
			if (grades == null) {
				grades = new TreeMap<>(GRADE_ORDER);
				styleGradeCounts.put(style, grades);
			}
			return grades;
		}

		private static <K> void increment(Map<K, Integer> counts, K key) {
			Integer current = counts.get(key);
			counts.put(key, current == null ? 1 : current + 1);
		}

		/** @param routePartNodes see RouteSummary.getRoutePartNodes */
		private RouteSummary build(Set<Long> routePartNodes) {
			return new RouteSummary(routeCount, matchingRouteCount,
					routeFilter != null && routeCount > 0, gradeHalo, styleCounts, styleGradeCounts,
					unstyledGradeCounts, matchingStyleCounts, matchingStyleGradeCounts,
					matchingUnstyledGradeCounts, gradeCounts, matchingGradeCounts, minLength,
					maxLength, minGrade, maxGrade, routeNames, routePartNodes);
		}
	}

	// Easiest grade first, unknown grades last.
	private static final Comparator<Integer> GRADE_ORDER = (left, right) -> {
		if (left.equals(right)) {
			return 0;
		}
		if (left == UNKNOWN_GRADE) {
			return 1;
		}
		if (right == UNKNOWN_GRADE) {
			return -1;
		}
		return Integer.compare(left, right);
	};

	private final EntitySource source;
	// Null for none.
	private final Predicate<GeoNode> routeFilter;
	// Whether the pins it makes show the grades of their routes, see pinGrades.
	private final boolean gradeHalo;

	public ClimbingRouteCounter(EntitySource source) {
		this(source, null);
	}

	/**
	 * @param routeFilter the routes to count apart, see RouteSummary.getMatchingRouteCount; null
	 *                    for none
	 */
	public ClimbingRouteCounter(EntitySource source, Predicate<GeoNode> routeFilter) {
		this(source, routeFilter, true);
	}

	/**
	 * @param gradeHalo whether the pins of crags and areas show the grades of their routes, as
	 *                  the user's settings have it, see pinGrades
	 */
	public ClimbingRouteCounter(EntitySource source, Predicate<GeoNode> routeFilter,
	                            boolean gradeHalo) {
		this.source = source;
		this.routeFilter = routeFilter;
		this.gradeHalo = gradeHalo;
	}

	/**
	 * Counts apart the routes that match the display filters, while any is on, wherever a crag or
	 * area is drawn, see NodeDisplayFilters.routeFilter, and gives their pins the grades of their
	 * routes unless the user's settings turn the grade halo off, see pinGrades.
	 */
	public static ClimbingRouteCounter forDatabase(Context context) {
		return forDatabase(context, new DataManager());
	}

	/**
	 * @param dataManager reads the elements; a CachedDataManager shares what it read with the
	 *                    other loaders of a view
	 */
	public static ClimbingRouteCounter forDatabase(Context context, DataManager dataManager) {
		NodeDisplayFilters.prepare(context);
		Predicate<GeoNode> routeFilter = NodeDisplayFilters.routeFilter(Configs.instance(context));
		boolean gradeHalo = Configs.instance(context).getBoolean(Configs.ConfigKey.showGradeHalo);
		return new ClimbingRouteCounter(new EntitySource() {
			@Override
			public Map<Long, OsmNode> loadNodes(List<Long> ids) {
				return ids.isEmpty() ? Collections.emptyMap()
						: dataManager.loadNodeData(context, ids);
			}

			@Override
			public Map<String, OsmCollectionEntity> loadCollections(List<Long> ids) {
				return ids.isEmpty() ? Collections.emptyMap()
						: dataManager.loadCollectionData(context, ids);
			}
		}, routeFilter, gradeHalo);
	}

	/**
	 * A copy of the collection as its pin draws it, placed at the location. A crag's or area's
	 * pin shows the count of its mapped routes, or without any its own climbing:routes tag; the
	 * copy keeps the count out of the collection's tags. A crag's or area's style block shows the
	 * styles worked out with its routes, see pinStyles, and its grade spokes the grades of its
	 * routes, see pinGrades. The map, the A.R. view, the dialogs and the lists all draw
	 * collections through it.
	 */
	public static GeoNode pin(OsmCollectionEntity collection, MapCoordinate location,
	                          int routeCount) {
		return pin(collection, location, routeCount, false);
	}

	/**
	 * @param filtered whether the count is that of the routes matching the display filters, see
	 *                 RouteSummary.isFiltered: it shows even when 0, rather than the collection's
	 *                 own climbing:routes tag, and the pin wears the filter badge, see
	 *                 GeoNode.routeCountFiltered
	 */
	public static GeoNode pin(OsmCollectionEntity collection, MapCoordinate location,
	                          int routeCount, boolean filtered) {
		return pin(collection, location, routeCount, filtered,
				GeoNode.getClimbingStyles(collection.getTags()));
	}

	/**
	 * @param pinStyles the climbing styles its style block shows, see pinStyles
	 */
	public static GeoNode pin(OsmCollectionEntity collection, MapCoordinate location,
	                          int routeCount, boolean filtered,
	                          Collection<GeoNode.ClimbingStyle> pinStyles) {
		return pin(collection, location, routeCount, filtered, pinStyles, null);
	}

	/**
	 * @param pinGrades the route count per grade index its grade halo shows, see pinGrades;
	 *                  null for a pin without the halo
	 */
	public static GeoNode pin(OsmCollectionEntity collection, MapCoordinate location,
	                          int routeCount, boolean filtered,
	                          Collection<GeoNode.ClimbingStyle> pinStyles,
	                          SortedMap<Integer, Integer> pinGrades) {
		GeoNode result;
		try {
			result = new GeoNode(new JSONObject(collection.jsonNodeInfo.toString()));
		} catch (JSONException e) {
			throw new IllegalStateException(e);
		}
		result.updatePOILocation(location.getLatitude(), location.getLongitude(),
				location.getAltitudeMeters());
		if (routeCount > 0 || filtered) {
			result.setKey(ClimbingTags.KEY_ROUTES, Integer.toString(routeCount));
		}
		result.routeCountFiltered = filtered;
		result.pinStyles = StyleGrid.sorted(pinStyles);
		result.pinGrades = pinGrades;
		return result;
	}

	/**
	 * The collection's pin with the count, the styles and the grades it shows, see the static
	 * pin.
	 */
	public static GeoNode pin(OsmCollectionEntity collection, MapCoordinate location,
	                          RouteSummary routes) {
		return pin(collection, location, routes.getMatchingRouteCount(), routes.isFiltered(),
				pinStyles(collection, routes), pinGrades(routes));
	}

	/**
	 * The climbing styles the style block of the collection's pin shows, in StyleGrid.ORDER:
	 * while a display filter is on, those of its routes that match it, as the pin counts only
	 * them, rather than its own climbing:&lt;style&gt; tags; else its own merged with those of
	 * all its routes. One the filter leaves no route of keeps them all, as any pin the filters
	 * leave out keeps its look, faded out or hidden, see isFilteredOut.
	 */
	public static List<GeoNode.ClimbingStyle> pinStyles(OsmCollectionEntity collection,
	                                                    RouteSummary routes) {
		if (routes.isFiltered() && routes.getMatchingRouteCount() > 0) {
			return StyleGrid.sorted(routes.matchingStyleCounts.keySet());
		}
		Set<GeoNode.ClimbingStyle> result =
				new TreeSet<>(GeoNode.getClimbingStyles(collection.getTags()));
		result.addAll(routes.getStyleCounts().keySet());
		return StyleGrid.sorted(result);
	}

	/**
	 * The route count per grade index the grade halo of a crag's or area's pin shows, the ring
	 * around its big circle, easiest first, each route once whatever its styles, the routes of
	 * no known grade left out: while a display filter is on, of the routes that match it, as the
	 * pin counts only them; else of them all. One the filter leaves no route of keeps them all,
	 * as it keeps its styles, see pinStyles.
	 *
	 * @return null when the user's settings turn the halo off: the pin then has none, in every
	 * view, see GeoNode.hasGradeHalo
	 */
	public static SortedMap<Integer, Integer> pinGrades(RouteSummary routes) {
		if (!routes.gradeHalo) {
			return null;
		}
		return routes.isFiltered() && routes.getMatchingRouteCount() > 0
				? routes.matchingGradeCounts : routes.gradeCounts;
	}

	/**
	 * The grades a pin shows as text, for the keys of what is drawn from them, see pinGrades:
	 * empty without any, and not the same for a pin without the halo.
	 */
	public static String pinGradesKey(Map<Integer, Integer> pinGrades) {
		if (pinGrades == null) {
			return NO_GRADE_HALO_KEY;
		}
		StringBuilder result = new StringBuilder();
		for (Map.Entry<Integer, Integer> grade : pinGrades.entrySet()) {
			result.append(grade.getKey()).append('x').append(grade.getValue()).append('_');
		}
		return result.toString();
	}

	/** The collection's pin at the location, with its routes counted; see the static pin. */
	public GeoNode pin(OsmCollectionEntity collection, MapCoordinate location) {
		return pin(collection, location, summarize(collection));
	}

	/**
	 * Whether the display filters this counter counts by leave the pin out; see the static
	 * isFilteredOut.
	 */
	public boolean isFilteredOut(GeoNode pin) {
		return isFilteredOut(pin, routeFilter);
	}

	/**
	 * Whether the display filters leave the pin out, so the lists and dialogs fade it out as
	 * the map does the pins they leave out: a crag's or area's pin counting only the matching
	 * routes (see pin) when none matches, as ClimbingGeometryBuilder.GeometrySpec.isFilteredOut;
	 * any other, a route's included, when it does not match itself, as the map's pins; the top
	 * of routes, when none of them matches. Never while no filter is on.
	 *
	 * @param routeFilter the routes the display filters show, see
	 *                    NodeDisplayFilters.routeFilter; null while none is on
	 */
	public static boolean isFilteredOut(GeoNode pin, Predicate<GeoNode> routeFilter) {
		if (routeFilter == null) {
			return false;
		}
		if (pin.routeCountFiltered) {
			// The pin shows the count of the matching routes, see pin.
			return "0".equals(pin.getKey(ClimbingTags.KEY_ROUTES));
		}
		for (GeoNode route : RouteStandIn.filteredBy(pin)) {
			if (routeFilter.test(route)) {
				return false;
			}
		}
		return true;
	}

	public RouteSummary summarize(OsmNode node) {
		Accumulator accumulator = new Accumulator(routeFilter, gradeHalo);
		if (node.entityClimbingType == OsmEntity.EntityClimbingType.route) {
			accumulator.addRoute(node);
		}
		return accumulator.build(Collections.emptySet());
	}

	public RouteSummary summarize(OsmCollectionEntity collection) {
		return summarize(collection, null);
	}

	/**
	 * @param collectionNodes the already loaded {@link OsmCollectionEntity#osmNodes} of the
	 *                        collection, or null to load them from the source.
	 */
	public RouteSummary summarize(OsmCollectionEntity collection,
	                              Map<Long, OsmNode> collectionNodes) {
		Accumulator accumulator = new Accumulator(routeFilter, gradeHalo);
		Set<String> visited = new HashSet<>();
		visited.add(entityKey(collection.osmType.name(), collection.osmID));
		// Nodes of a route way or relation, such as its tagged bottom and top, are part of that
		// route rather than routes of their own.
		Set<Long> routePartNodes = new HashSet<>();
		if (collection.entityClimbingType == OsmEntity.EntityClimbingType.route) {
			// The pitches of a route relation are part of it rather than routes of their own.
			accumulator.addRoute(collection);
			routePartNodes.addAll(collection.osmNodes);
		} else {
			addContainedRouteCollections(collection, visited, accumulator, routePartNodes);
		}

		Map<Long, OsmNode> nodes = collectionNodes != null
				? collectionNodes : source.loadNodes(collection.osmNodes);
		List<OsmNode> routeTops = new ArrayList<>();
		for (OsmNode node : nodes.values()) {
			if (node.entityClimbingType != OsmEntity.EntityClimbingType.route
					|| routePartNodes.contains(node.osmID)
					|| !visited.add(entityKey(OsmEntity.EntityOsmType.node.name(), node.osmID))) {
				continue;
			}
			if (ClimbingTags.VALUE_ROUTE_TOP.equals(
					node.getTags().optString(ClimbingTags.KEY_CLIMBING))) {
				routeTops.add(node);
			} else {
				accumulator.addRoute(node);
			}
		}

		// A route_top usually marks the top of a route whose bottom is mapped too, and nothing
		// links the two but the name. So a top counts only when no other route has its name;
		// unnamed tops cannot be matched and never count.
		Set<String> routeNames = new HashSet<>();
		for (String name : accumulator.routeNames) {
			routeNames.add(LogBookFilter.normalize(name));
		}
		for (OsmNode routeTop : routeTops) {
			String name = LogBookFilter.normalize(
					routeTop.getTags().optString(ClimbingTags.KEY_NAME).trim());
			if (!name.isEmpty() && !routeNames.contains(name)) {
				accumulator.addRoute(routeTop);
			}
		}
		return accumulator.build(routePartNodes);
	}

	/**
	 * Numbers the routes of a crag relation in the order of its members, which mappers keep left
	 * to right along the wall, as on a topo. Route ways and relations among the members take a
	 * number too, but a route top does not: it belongs to the route its bottom numbers.
	 *
	 * @return the number of each route node member, by node ID, of each route relation member, by
	 * the ID of the node it starts at, and of each route way member whose bottom has no pin of
	 * its own, by way ID, as its pin shows it next to those of the other routes starting there,
	 * see RouteWay.Start; none for anything but a crag relation
	 */
	public RouteNumbers numberRoutes(OsmCollectionEntity crag) {
		RouteNumbers result = new RouteNumbers();
		List<JSONObject> members = RelationMembers.of(crag.jsonNodeInfo);
		if (crag.osmType != OsmEntity.EntityOsmType.relation
				|| crag.entityClimbingType != OsmEntity.EntityClimbingType.crag
				|| members.isEmpty()) {
			return result;
		}

		Map<Long, OsmNode> nodes = source.loadNodes(RelationMembers.nodeRefs(members));
		List<Long> collectionIds = RelationMembers.collectionRefs(members);
		Map<String, OsmCollectionEntity> collections = collectionIds.isEmpty()
				? Collections.emptyMap() : source.loadCollections(collectionIds);

		int number = 0;
		for (JSONObject member : members) {
			long memberId = RelationMembers.ref(member);
			OsmEntity.EntityOsmType memberOsmType = RelationMembers.osmType(member);
			if (memberOsmType == OsmEntity.EntityOsmType.node) {
				OsmNode node = nodes.get(memberId);
				if (node != null && takesRouteNumber(node)) {
					result.putNode(memberId, ++number);
				}
				continue;
			}
			if (memberOsmType == null) {
				continue;
			}
			OsmCollectionEntity collection = collections.get(
					DataManager.collectionKey(memberOsmType, memberId));
			if (collection != null && takesRouteNumber(collection)) {
				++number;
				numberPin(collection, number, result);
			}
		}
		return result;
	}

	/**
	 * Numbers the pin of a route mapped as a way or a relation, a member of a crag: the start of
	 * a route relation, see RouteRelation.Start, by its node, or a way whose bottom has no pin of
	 * its own, see RouteWay.Start, by the way. A bottom with a pin of its own has a number of its
	 * own, as a member of the crag.
	 */
	private void numberPin(OsmCollectionEntity route, int number, RouteNumbers numbers) {
		if (route.osmNodes.isEmpty()) {
			return;
		}
		Map<Long, OsmNode> routeNodes = source.loadNodes(route.osmNodes);
		if (route.osmType == OsmEntity.EntityOsmType.relation) {
			OsmNode start = RouteRelation.findStart(route, routeNodes);
			if (start != null) {
				numbers.putNode(start.osmID, number);
			}
			return;
		}
		Long bottomId = RouteWay.bottomNodeId(route.osmNodes, routeNodes::get);
		OsmNode bottom = bottomId != null ? routeNodes.get(bottomId) : null;
		if (bottom != null && !DataManager.hasPin(bottom)) {
			numbers.putWay(route.osmID, number);
		}
	}

	/** @return whether the member of a crag takes a route number; see numberRoutes. */
	public static boolean takesRouteNumber(OsmEntity member) {
		return member.entityClimbingType == OsmEntity.EntityClimbingType.route
				&& !ClimbingTags.VALUE_ROUTE_TOP.equals(
				member.getTags().optString(ClimbingTags.KEY_CLIMBING));
	}

	private void addContainedRouteCollections(OsmCollectionEntity parent, Set<String> visited,
	                                          Accumulator accumulator, Set<Long> routePartNodes) {
		List<JSONObject> members = RelationMembers.of(parent.jsonNodeInfo);
		List<Long> collectionIds = RelationMembers.collectionRefs(members);
		if (collectionIds.isEmpty()) {
			return;
		}

		Map<String, OsmCollectionEntity> collections = source.loadCollections(collectionIds);
		for (JSONObject member : members) {
			String memberType = member.optString(ClimbingTags.KEY_TYPE);
			OsmEntity.EntityOsmType memberOsmType = RelationMembers.osmType(member);
			if (memberOsmType == OsmEntity.EntityOsmType.node) {
				continue;
			}
			long memberId = RelationMembers.ref(member);
			if (!visited.add(entityKey(memberType, memberId)) || memberOsmType == null) {
				continue;
			}
			OsmCollectionEntity collection = collections.get(
					DataManager.collectionKey(memberOsmType, memberId));
			if (collection == null || !collection.osmType.name().equals(memberType)) {
				continue;
			}
			if (collection.entityClimbingType == OsmEntity.EntityClimbingType.route) {
				// The pitches of a route relation are part of it rather than routes of their own.
				accumulator.addRoute(collection);
				routePartNodes.addAll(collection.osmNodes);
			} else if (collection.osmType == OsmEntity.EntityOsmType.relation) {
				addContainedRouteCollections(collection, visited, accumulator, routePartNodes);
			}
		}
	}

	private static String entityKey(String osmType, long osmId) {
		return osmType + "|" + osmId;
	}
}
