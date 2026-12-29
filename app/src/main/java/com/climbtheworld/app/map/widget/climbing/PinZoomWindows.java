package com.climbtheworld.app.map.widget.climbing;

import com.climbtheworld.app.map.model.MapCoordinate;
import com.climbtheworld.app.map.model.MapZoomLevels;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The zooms between which the map shows the pin of each area and crag relation, and from which
 * it shows the pins of what they hold.
 * <p>
 * An area or crag hands over to what it holds, the areas and crags that are its members and the
 * starts of its own routes, at the zoom where their pins stop overlapping: where the distance
 * from one to its nearest neighbour, for the median of them, is the width of a pin on the
 * screen. Its pin shows from where its parent hands over, or from the area level for one in no
 * area, crag or area alike, up to there; what it holds shows from there. So a pin never shows along with those
 * of what it holds, and nested areas each get zooms of their own. One whose members are close
 * together for its size, as the crags along a long cliff, hands over once it is as long as the
 * screen is wide, sooner than its pins stand apart.
 * <p>
 * The crags of one area hand over together: once one pin of a level changes, they all do, so
 * that the crags of an area never show as pins for some and as routes for others. They do
 * once their pins stand well apart, CRAG_SPACING_DP from one to its nearest neighbour for the
 * median of them, however close together their routes still are: by then a crag or two fill
 * the view, and its routes are what is looked for. So do the areas of one area, by
 * themselves, at the zoom the first of them would by itself. The crags in no area, which
 * have no area to settle a zoom for them, hand over at the level of the loose pins.
 */
public final class PinZoomWindows {
	/** The pins of the routes of a crag or area show no sooner: their numbers load from here. */
	public static final float ROUTE_MIN = MapZoomLevels.CRAG_MIN;
	/** The pins of the routes of a crag or area show no later, however crowded it is. */
	public static final float ROUTE_MAX = 20f;
	/** The zoom levels every area and crag keeps its pin for, at least. */
	static final float MIN_WINDOW = 1f;
	/** The zooms are rounded to this step, so that the map redraws at few different zooms. */
	static final float ZOOM_STEP = 0.5f;
	/** The width on the screen of the round pin of an area or crag, see ic_poi_info. */
	static final float SITE_PIN_DP = 50f;
	/** The width on the screen of the slim pin of a route, see ic_poi_route. */
	static final float ROUTE_PIN_DP = 24f;
	/**
	 * An area or crag holding one thing only hands over once its longer side is this many of
	 * that thing's pins long on the screen.
	 */
	static final float LONE_CHILD_SPAN_PINS = 2f;
	/**
	 * An area or crag hands over no later than when its longer side is this long on the screen,
	 * about the width of a phone: its pin is in its middle, so a larger one would fill the
	 * screen with its hull and no pin, however close together what it holds still is.
	 */
	static final float MAX_SPAN_DP = 400f;
	/**
	 * The crags of one area or crag show their routes once their pins stand this far apart on
	 * the screen, about a third of the width of a phone, a little over two of their pins. From
	 * where the user wants the routes at Grand Morne (zoom 18.7), Chez Roger (17.3) and Rumney
	 * (17.6): there the routes are well short of a pin apart.
	 */
	static final float CRAG_SPACING_DP = 115f;
	/** Children closer than this are taken to be this far apart, in metres. */
	private static final double MIN_SPACING_METERS = 0.5;
	private static final double EARTH_CIRCUMFERENCE_METERS = 40075016.686;
	/** The width of the world at zoom 0, in density independent pixels, as MapLibre draws it. */
	private static final double WORLD_DP_AT_ZOOM_0 = 512;
	private static final double EARTH_RADIUS_METERS = 6371008.8;

	private PinZoomWindows() {
	}

	/** An area or crag relation, as far as its zooms depend on it. */
	public static final class Site {
		final String key;
		final boolean area;
		final MapCoordinate center;
		final double sizeMeters;
		final List<String> children;
		final List<MapCoordinate> routeStarts;
		final Collection<Long> nodes;

		/**
		 * @param key         identifies the relation among the sites
		 * @param area        whether it is an area, as opposed to a crag
		 * @param center      where its pin stands for its parent, roughly: the middle of its
		 *                    bounding box will do
		 * @param sizeMeters  the longer side of its bounding box
		 * @param children    the keys of the areas and crags that are its members; those not
		 *                    among the sites are left out
		 * @param routeStarts where its own routes start, those of its members left out
		 * @param nodes       the IDs of all its nodes, those of its members included
		 */
		public Site(String key, boolean area, MapCoordinate center, double sizeMeters,
		            List<String> children, List<MapCoordinate> routeStarts,
		            Collection<Long> nodes) {
			this.key = key;
			this.area = area;
			this.center = center;
			this.sizeMeters = sizeMeters;
			this.children = children;
			this.routeStarts = routeStarts;
			this.nodes = nodes;
		}
	}

	/** The zooms of an area or crag: its pin shows from start, up to handover left out. */
	public static final class Window {
		/** The pin and the hull show from here. */
		public final float start;
		/** The pin shows up to here, and what the area or crag holds from here. */
		public final float handover;

		Window(float start, float handover) {
			this.start = start;
			this.handover = handover;
		}

		public boolean showsPinAt(double zoom) {
			return zoom >= start && zoom < handover;
		}

		/**
		 * The zoom closest in at which the pin shows, and not yet what the area or crag holds:
		 * one step short of the handover, for centring the map on it.
		 */
		public float lastPinZoom() {
			return Math.max(start, handover - ZOOM_STEP);
		}
	}

	/** The zooms of the sites, and of the pins of their nodes. */
	public static final class Result {
		public static final Result EMPTY =
				new Result(Collections.emptyMap(), Collections.emptyMap());
		private final Map<String, Window> windows;
		private final Map<Long, Float> nodeZooms;

		Result(Map<String, Window> windows, Map<Long, Float> nodeZooms) {
			this.windows = windows;
			this.nodeZooms = nodeZooms;
		}

		/** @return the zooms of the site, or null for none of that key */
		public Window window(String key) {
			return windows.get(key);
		}

		/**
		 * @return the zoom from which the pin of the node shows: where the crag or area holding
		 * it hands over, the last of them for a node in several, or POI_AND_ROUTE_MIN for a node
		 * in none
		 */
		public float nodeZoom(long nodeId) {
			Float zoom = nodeZooms.get(nodeId);
			return zoom != null ? zoom : MapZoomLevels.POI_AND_ROUTE_MIN;
		}

		/**
		 * @return the zoom from which a way through the nodes shows, a route with its line, its
		 * bottom and its top: that of its nodes that are in a crag or area, the last of them to
		 * show, so that nothing of it shows along with the pin of a crag holding one of them.
		 * Its nodes in none go with it, as a crag often lists only where a route starts; a way
		 * of nodes in none shows from POI_AND_ROUTE_MIN
		 */
		public float wayZoom(Collection<Long> nodeIds) {
			float zoom = 0;
			for (Long nodeId : nodeIds) {
				Float nodeZoom = nodeZooms.get(nodeId);
				if (nodeZoom != null) {
					zoom = Math.max(zoom, nodeZoom);
				}
			}
			return zoom > 0 ? zoom : MapZoomLevels.POI_AND_ROUTE_MIN;
		}

		/** The zooms at which the pins of the nodes come. */
		public Set<Float> nodeZoomLevels() {
			return new HashSet<>(nodeZooms.values());
		}
	}

	public static Result compute(Collection<Site> sites) {
		Map<String, Site> byKey = new HashMap<>();
		for (Site site : sites) {
			byKey.put(site.key, site);
		}
		Map<String, List<Site>> parents = new HashMap<>();
		for (Site site : sites) {
			for (String child : site.children) {
				if (byKey.containsKey(child) && !child.equals(site.key)) {
					parents.computeIfAbsent(child, key -> new ArrayList<>()).add(site);
				}
			}
		}
		Resolver resolver = new Resolver(byKey, parents);
		Map<String, Window> windows = new HashMap<>();
		Map<Long, Float> nodeZooms = new HashMap<>();
		for (Site site : sites) {
			Window window = resolver.window(site);
			windows.put(site.key, window);
			float nodeZoom = Math.max(window.handover, ROUTE_MIN);
			for (Long node : site.nodes) {
				// A node in several waits for the last. Those of an area are its crags' too,
				// which hand over later than it does.
				nodeZooms.merge(node, nodeZoom, Math::max);
			}
		}
		return new Result(windows, nodeZooms);
	}

	/** Works the windows out from the top of the tree down, each once. */
	private static final class Resolver {
		private final Map<String, Site> sites;
		private final Map<String, List<Site>> parents;
		private final Map<String, Window> windows = new HashMap<>();
		private final Map<String, Integer> levelsBelow = new HashMap<>();
		// Where the areas, and the crags, of each area hand over, together, see membersHandover.
		private final Map<String, Float> membersHandovers = new HashMap<>();
		private final Map<String, Double> wantedZooms = new HashMap<>();
		// The sites being worked out, to stop at relations holding each other.
		private final Set<String> resolving = new HashSet<>();

		Resolver(Map<String, Site> sites, Map<String, List<Site>> parents) {
			this.sites = sites;
			this.parents = parents;
		}

		Window window(Site site) {
			Window known = windows.get(site.key);
			if (known != null) {
				return known;
			}
			// One in no area shows from the area level, a crag as an area: each is the first
			// pin of its place.
			float start = MapZoomLevels.AREA_MIN;
			// Where the areas and crags it is in have their members hand over, the last of
			// them; NaN for one in none, or one with nothing to hand over to.
			float together = Float.NaN;
			List<Site> siteParents = parents.get(site.key);
			if (siteParents != null && resolving.add(site.key)) {
				float handedOver = 0;
				for (Site parent : siteParents) {
					if (resolving.contains(parent.key)) {
						continue;
					}
					// One in several areas waits for the last of them.
					handedOver = Math.max(handedOver, window(parent).handover);
					float members = membersHandover(parent, site.area);
					if (!Float.isNaN(members)) {
						together = Float.isNaN(together) ? members : Math.max(together, members);
					}
				}
				resolving.remove(site.key);
				if (handedOver > 0) {
					start = handedOver;
				}
			}
			float handover;
			if (Double.isNaN(wanted(site))) {
				// Nothing to hand over to: the pin stays until the loose pins show.
				handover = limited(site, start, MapZoomLevels.POI_AND_ROUTE_MIN);
			} else if (!Float.isNaN(together)) {
				// With the other members of its area or crag.
				handover = Math.max(together, start);
			} else if (!site.area && siteParents == null) {
				// The crags in no area are next to each other on the map as those of one are,
				// with nothing to settle a zoom for them all but the level of the loose pins.
				handover = limited(site, start, MapZoomLevels.POI_AND_ROUTE_MIN);
			} else {
				handover = limited(site, start, wanted(site));
			}
			Window window = new Window(start, handover);
			windows.put(site.key, window);
			return window;
		}

		/**
		 * @param areas whether the members that are areas, as opposed to those that are crags:
		 *              they are pins of two levels, each changing by itself, so that an area
		 *              ready to show its crags does not bring out the routes of the crags next
		 *              to it
		 * @return the zoom at which the areas, or the crags, that are members of the site hand
		 * over to what they hold, all together, so that pins of two levels never mix among them.
		 * For the crags, where their pins stand well apart, see cragsHandoverZoom; for the
		 * areas, and for a crag by itself, the zoom the first of them to be ready would hand
		 * over at by itself. NaN for a site with no such member holding anything
		 */
		private float membersHandover(Site site, boolean areas) {
			String key = site.key + (areas ? "|areas" : "|crags");
			Float known = membersHandovers.get(key);
			if (known != null) {
				return known;
			}
			List<Double> wanted = new ArrayList<>();
			List<Site> holding = new ArrayList<>();
			int levels = 0;
			boolean toRoutes = false;
			for (String childKey : site.children) {
				Site child = sites.get(childKey);
				if (child == null || child == site || child.area != areas) {
					continue;
				}
				double zoom = wanted(child);
				if (Double.isNaN(zoom)) {
					continue;
				}
				wanted.add(zoom);
				holding.add(child);
				int childLevels = levelsBelow(child, new HashSet<>());
				levels = Math.max(levels, childLevels);
				toRoutes |= childLevels == 0 && !child.routeStarts.isEmpty();
			}
			float result = Float.NaN;
			if (!wanted.isEmpty()) {
				double ready = !areas && holding.size() > 1
						? cragsHandoverZoom(holding, site.center.getLatitude())
						: Collections.min(wanted);
				float start = window(site).handover;
				float earliest = start + MIN_WINDOW;
				if (toRoutes) {
					earliest = Math.max(earliest, ROUTE_MIN);
				}
				float latest = ROUTE_MAX - levels * MIN_WINDOW;
				result = earliest >= latest ? Math.max(latest, start)
						: Math.max(earliest, Math.min(latest, snap(ready)));
			}
			membersHandovers.put(key, result);
			return result;
		}

		/**
		 * @return where the site hands over when it would at the wanted zoom by itself: no
		 * sooner than a window after its start, no later than leaves a window to each level
		 * below it, and to routes no sooner than ROUTE_MIN
		 */
		private float limited(Site site, float start, double wanted) {
			float latest = latest(site);
			float earliest = start + MIN_WINDOW;
			if (!site.routeStarts.isEmpty() && levelsBelow(site, new HashSet<>()) == 0) {
				// Handing over to routes only. One holding areas or crags too hands over to
				// them when they are ready, and its own routes come at ROUTE_MIN, see compute.
				earliest = Math.max(earliest, ROUTE_MIN);
			}
			if (earliest >= latest) {
				// Too deep a nest for every level to keep a whole window: the cap wins.
				return Math.max(latest, start);
			}
			return Math.max(earliest, Math.min(latest, snap(wanted)));
		}

		/** The zoom the site would hand over at by itself, see handoverZoom, worked out once. */
		private double wanted(Site site) {
			Double known = wantedZooms.get(site.key);
			if (known == null) {
				known = handoverZoom(site, sites);
				wantedZooms.put(site.key, known);
			}
			return known;
		}

		/** Each level of areas and crags below keeps a window of its own under the cap. */
		private float latest(Site site) {
			return ROUTE_MAX - levelsBelow(site, new HashSet<>()) * MIN_WINDOW;
		}

		/** The levels of areas and crags nested in the site, 0 for one holding none. */
		private int levelsBelow(Site site, Set<String> path) {
			Integer known = levelsBelow.get(site.key);
			if (known != null) {
				return known;
			}
			int levels = 0;
			if (path.add(site.key)) {
				for (String childKey : site.children) {
					Site child = sites.get(childKey);
					if (child != null && !path.contains(childKey)) {
						levels = Math.max(levels, 1 + levelsBelow(child, path));
					}
				}
				path.remove(site.key);
			}
			levelsBelow.put(site.key, levels);
			return levels;
		}
	}

	private static float snap(double zoom) {
		return Math.round(zoom / ZOOM_STEP) * ZOOM_STEP;
	}

	/**
	 * @return the zoom at which the pins of what the site holds stop overlapping, or the site
	 * is MAX_SPAN_DP long on the screen if that comes sooner, however early or late; NaN for a
	 * site holding nothing
	 */
	static double handoverZoom(Site site, Map<String, Site> sites) {
		List<MapCoordinate> points = new ArrayList<>();
		List<Float> pinWidths = new ArrayList<>();
		for (String childKey : site.children) {
			Site child = sites.get(childKey);
			if (child != null && child != site) {
				points.add(child.center);
				pinWidths.add(SITE_PIN_DP);
			}
		}
		for (MapCoordinate routeStart : site.routeStarts) {
			points.add(routeStart);
			pinWidths.add(ROUTE_PIN_DP);
		}
		if (points.isEmpty()) {
			return Double.NaN;
		}
		double latitude = site.center.getLatitude();
		if (points.size() == 1) {
			if (site.sizeMeters < MIN_SPACING_METERS) {
				// No larger than what it holds: as soon as it may.
				return Double.NEGATIVE_INFINITY;
			}
			return zoomShowing(site.sizeMeters, LONE_CHILD_SPAN_PINS * pinWidths.get(0), latitude);
		}
		double apart = apartZoom(points, pinWidths, latitude);
		return site.sizeMeters < MIN_SPACING_METERS ? apart
				: Math.min(apart, zoomShowing(site.sizeMeters, MAX_SPAN_DP, latitude));
	}

	/**
	 * @return the zoom at which the crags of one area or crag, two of them at least, hand over
	 * to what they hold: where their pins stand CRAG_SPACING_DP apart, each from its nearest
	 * neighbour, for the median of them
	 */
	static double cragsHandoverZoom(List<Site> crags, double latitude) {
		List<MapCoordinate> centers = new ArrayList<>();
		for (Site crag : crags) {
			centers.add(crag.center);
		}
		return apartZoom(centers, Collections.nCopies(centers.size(), CRAG_SPACING_DP),
				latitude);
	}

	/**
	 * @return the zoom at which the points, two at least, stand apart: where the distance from
	 * one to its nearest neighbour is its width on the screen, for the median of them
	 */
	private static double apartZoom(List<MapCoordinate> points, List<Float> widths,
	                                double latitude) {
		List<Double> zooms = new ArrayList<>();
		for (int index = 0; index < points.size(); index++) {
			double nearest = Double.MAX_VALUE;
			for (int other = 0; other < points.size(); other++) {
				if (other != index) {
					nearest = Math.min(nearest, distanceMeters(points.get(index),
							points.get(other)));
				}
			}
			zooms.add(zoomShowing(Math.max(nearest, MIN_SPACING_METERS), widths.get(index),
					latitude));
		}
		Collections.sort(zooms);
		return zooms.get(zooms.size() / 2);
	}

	/** @return the zoom at which the metres are that long on the screen, at the latitude */
	static double zoomShowing(double meters, double dp, double latitude) {
		double metersPerDpAtZoom0 = EARTH_CIRCUMFERENCE_METERS
				* Math.cos(Math.toRadians(latitude)) / WORLD_DP_AT_ZOOM_0;
		return Math.log(metersPerDpAtZoom0 * dp / meters) / Math.log(2);
	}

	public static double distanceMeters(MapCoordinate first, MapCoordinate second) {
		double latitude1 = Math.toRadians(first.getLatitude());
		double latitude2 = Math.toRadians(second.getLatitude());
		double deltaLatitude = latitude2 - latitude1;
		double deltaLongitude = Math.toRadians(second.getLongitude() - first.getLongitude());
		double a = Math.sin(deltaLatitude / 2) * Math.sin(deltaLatitude / 2)
				+ Math.cos(latitude1) * Math.cos(latitude2)
				* Math.sin(deltaLongitude / 2) * Math.sin(deltaLongitude / 2);
		return 2 * EARTH_RADIUS_METERS * Math.asin(Math.min(1, Math.sqrt(a)));
	}
}
