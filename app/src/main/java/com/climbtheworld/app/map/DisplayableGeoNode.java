package com.climbtheworld.app.map;

import android.graphics.Color;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.ColorUtils;

import com.climbtheworld.app.storage.database.GeoNode;
import com.climbtheworld.app.storage.database.OsmEntity;
import com.climbtheworld.app.utils.views.dialogs.NodeDialogBuilder;

public class DisplayableGeoNode {
	public static final int CLUSTER_DEFAULT_COLOR = Color.parseColor("#ff0088ff");
	public static final int POI_DEFAULT_COLOR = Color.parseColor("#ffeeeeee");
	// The head of the pin of a route top whose routes are not known, such as a route_top node by
	// itself: white, in no grade's colour. That of a top of known routes is in the colours of
	// their grades.
	public static final int ROUTE_TOP_COLOR = Color.WHITE;
	// Translucency shared by every convex hull fill, on the map and in the AR view: light, so the
	// map and the rock show through, and a crag inside its area stays readable where the two fills
	// stack.
	public static final int HULL_FILL_ALPHA = 0x20;
	// Translucent fills of the area and crag convex hulls.
	public static final int AREA_HULL_COLOR = ColorUtils.setAlphaComponent(
			Color.parseColor("#00ffff"), HULL_FILL_ALPHA); //#20cdffd8  #20e6ffed
	public static final int CRAG_HULL_COLOR = ColorUtils.setAlphaComponent(
			Color.parseColor("#ffff00"), HULL_FILL_ALPHA); //#20dbedff  #20f1f8ff
	// Pins of artificial climbing: magenta for gyms, violet for the walls, towers and blocks
	// outdoors. Both stay clear of the red to green of the grades, the crag yellow, the area cyan
	// and the cluster blue.
	public static final int ARTIFICIAL_INDOOR_PIN_COLOR = Color.parseColor("#ffff4fd8");
	public static final int ARTIFICIAL_OUTDOOR_PIN_COLOR = Color.parseColor("#ff9a6bff");
	// Lines on the ground: the outlines of the hulls in the AR view, and the routes mapped as a
	// way, there and on the map. A dark edge along the line keeps it readable over bright rock,
	// sky and map.
	public static final int LINE_ALPHA = 0xe0;
	public static final int LINE_CASING_COLOR = Color.argb(0x80, 0, 0, 0);
	public static final float LINE_WIDTH_DP = 3;
	public static final float LINE_CASING_WIDTH_DP = 5;
	// The lines of the routes starting at a node whose pin shows another of them, faded so that
	// the line of the one shown stands out, see RouteStartPicks.fades: their alpha times this,
	// still more than that of a route the display filters leave out, see POI_ICON_ALPHA_HIDDEN.
	public static final float LINE_OTHER_ROUTE_ALPHA = 0.3f;
	// How opaque the round pins fill their circles, see ic_poi_info.
	public static final float POI_FILL_ALPHA = 0.95f;
	// The ring of the grade chart around a crag's or area's pin, see PoiMarkerDrawable: a medium
	// grey, which every grade colour stands out from, and the thin light lines between its
	// slices. The ring and what is on it are shown as see-through as the pin's circles.
	public static final int GRADE_RING_COLOR = Color.rgb(0x90, 0x90, 0x90);
	public static final int GRADE_RING_LINE_COLOR = Color.argb(0xb0, 0xff, 0xff, 0xff);
	// How wide the ring is, out from the outline of the big circle, in dp; as wide, the band of
	// the routes around the head of the pin of their start, see RouteStartPins.
	public static final float GRADE_RING_WIDTH_DP = 6.8f;
	public static final int POI_ICON_ALPHA_VISIBLE = 255;
	public static final int POI_ICON_ALPHA_HIDDEN = 30;
	// The same, for a view faded out with a pin the display filters leave out, as the names, rows
	// and bar shares of the routes they leave out in the details dialog.
	public static final float GHOST_VIEW_ALPHA = POI_ICON_ALPHA_HIDDEN / 255f;
	// A pin drawn see-through: in the A.R., the route being aligned on, where the A.R. has it
	// until
	// it is dropped, see AugmentedRealityScene.showOnly.
	public static final int POI_ICON_ALPHA_SEE_THROUGH = 100;
	public static final int CLUSTER_ICON_ALPHA = 200;
	public static final int POI_ICON_DP_SIZE = 76;
	public static final int CLUSTER_ICON_DP_SIZE = 76;
	// White outline drawn around the labels on every marker, so the text stays readable over the
	// marker tint and the map underneath.
	public static final float MARKER_TEXT_OUTLINE_DP = 2;
	// The filter badge, on the bottom right of the main circle of the pins that group nodes while
	// their count covers only what matches the display filters: crag and area pins, and map
	// clusters, see MarkerUtils.drawFilterBadge.
	public static final float FILTER_BADGE_DP = 14;
	public static final float CLUSTER_FILTER_BADGE_DP = 22;
	public final GeoNode geoNode;
	private int alpha = POI_ICON_ALPHA_VISIBLE;
	// Position of the route in its crag, or 0 when it is not numbered.
	private int routeNumber = 0;

	private boolean showPoiInfoDialog;

	public DisplayableGeoNode(GeoNode geoNode) {
		this(geoNode, false);
	}

	public DisplayableGeoNode(GeoNode geoNode, boolean showPoiInfoDialog) {
		this.geoNode = geoNode;
		this.showPoiInfoDialog = showPoiInfoDialog;
	}

	/**
	 * Pin colour for area and crag POIs: their hull colour, as opaque as the default pin, so the
	 * pin matches its hull.
	 */
	public static int getHullPinColor(OsmEntity.EntityClimbingType type) {
		switch (type) {
			case area:
				return toPinColor(AREA_HULL_COLOR);
			case crag:
				return toPinColor(CRAG_HULL_COLOR);
			default:
				return POI_DEFAULT_COLOR;
		}
	}

	/**
	 * Pin colour for artificial climbing: one for gyms, another for what is outdoors.
	 */
	public static int getArtificialPinColor(GeoNode.ArtificialKind kind) {
		return kind.isIndoor() ? ARTIFICIAL_INDOOR_PIN_COLOR : ARTIFICIAL_OUTDOOR_PIN_COLOR;
	}

	private static int toPinColor(int hullColor) {
		return ColorUtils.setAlphaComponent(hullColor, Color.alpha(POI_DEFAULT_COLOR));
	}

	public boolean isShowPoiInfoDialog() {
		return showPoiInfoDialog;
	}

	private boolean setShowPoiInfoDialog(boolean showPoiInfoDialog) {
		boolean oldVisibility = this.showPoiInfoDialog;
		this.showPoiInfoDialog = showPoiInfoDialog;

		return oldVisibility != this.showPoiInfoDialog;
	}

	public boolean setGhost(boolean isGhost) {
		boolean visibilityChanged = setVisibility(!isGhost);
		boolean dialogChanged = setShowPoiInfoDialog(!isGhost);
		return visibilityChanged || dialogChanged;
	}

	public GeoNode getGeoNode() {
		return geoNode;
	}

	/**
	 * @return the position of the route in its crag, or 0 when it is not numbered; see
	 * ClimbingRouteCounter#numberRoutes. The pin shows it in front of the name.
	 */
	public int getRouteNumber() {
		return routeNumber;
	}

	public void setRouteNumber(int routeNumber) {
		this.routeNumber = routeNumber;
	}

	public void showOnClickDialog(AppCompatActivity parent) {
		NodeDialogBuilder.showNodeInfoDialog(parent, geoNode);
	}

	public boolean setVisibility(boolean visible) {
		int oldAlpha = alpha;
		if (visible) {
			alpha = POI_ICON_ALPHA_VISIBLE;
		} else {
			alpha = POI_ICON_ALPHA_HIDDEN;
		}

		return oldAlpha != alpha;
	}

	public boolean isVisible() {
		return alpha == POI_ICON_ALPHA_VISIBLE;
	}

	public int getAlpha() {
		return alpha;
	}

	public boolean isGhost() {
		return (alpha == POI_ICON_ALPHA_HIDDEN && !showPoiInfoDialog);
	}
}
