package com.climbtheworld.app.augmentedreality;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.RelativeLayout;

import androidx.appcompat.app.AppCompatActivity;

import com.climbtheworld.app.R;
import com.climbtheworld.app.configs.Configs;
import com.climbtheworld.app.map.DisplayableGeoNode;
import com.climbtheworld.app.map.marker.MarkerUtils;
import com.climbtheworld.app.map.marker.PoiMarkerDrawable;
import com.climbtheworld.app.map.marker.RouteStartPins;
import com.climbtheworld.app.map.widget.climbing.RouteNumbers;
import com.climbtheworld.app.map.widget.climbing.RouteStartPicks;
import com.climbtheworld.app.map.widget.climbing.RouteWay;
import com.climbtheworld.app.sensors.camera.VirtualCamera;
import com.climbtheworld.app.storage.database.GeoNode;
import com.climbtheworld.app.utils.Globals;
import com.climbtheworld.app.utils.Vector2d;
import com.climbtheworld.app.utils.Vector4d;
import com.climbtheworld.app.utils.constants.UIConstants;
import com.climbtheworld.app.utils.views.dialogs.NodeDialogBuilder;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;

/**
 * Created by xyz on 12/27/17.
 */

public class AugmentedRealityViewManager {
	// How many pins are kept out of view at most, see hidePOIFromView. Thousands of pins can be
	// within the view distance, and each one kept holds the bitmap of its icon, a hundred
	// kilobytes or so, and is one more child for the container to measure whenever a pin is
	// added or dropped. Twice the default of maxNodesShowCountLimit covers a full view on
	// either side of the one on display, enough for turning back and forth along a crag, in
	// 20 to 30 megabytes.
	private static final int MAX_HIDDEN_PINS = 200;
	// Where the pins reach their far size, the farthest view distance the settings allow, and
	// the exponent they shrink along up to there, see calculateScale. Neither changes, so they
	// are worked out once rather than for each pin on every frame.
	private static final double FAR_PIN_DISTANCE_METERS =
			(int) Configs.ConfigKey.maxNodesShowDistanceLimit.maxValue;
	private static final double PIN_SIZE_EXPONENT = AugmentedRealityUtils.perspectiveExponent(
			UIConstants.UI_NEAR_PIN_DISTANCE_METERS, UIConstants.UI_NEAR_PIN_HEIGHT_DP,
			FAR_PIN_DISTANCE_METERS, UIConstants.UI_FAR_PIN_HEIGHT_DP);

	private final Map<GeoNode, View> toDisplay = new HashMap<>(); //Visible POIs
	// The pins out of view for now, invisible in the container, see hidePOIFromView.
	private final HiddenPins<GeoNode, View> hiddenPins = new HiddenPins<>(MAX_HIDDEN_PINS);
	private RouteNumbers routeNumbers = RouteNumbers.NONE;
	// Which routes of a start show their pin there, see RouteWay.Start: those the display
	// filters leave out do not, as the pins they leave out.
	private Predicate<GeoNode> routeShown = route -> true;
	// The node whose pin is drawn see-through, and lets taps through, null for none, see
	// setSeeThrough.
	private Long seeThroughNodeId;
	private final ViewGroup container;
	// Where the observer is and looks.
	private final VirtualCamera camera;
	private Vector2d viewSize = new Vector2d(0, 0);
	private Vector2d containerSize = new Vector2d(0, 0);
	// Takes the position of each pin in turn, see updateViewElement, rather than one more
	// object to collect for each pin on every frame. The pins are only placed on the UI thread.
	private final Vector4d pinPosition = new Vector4d();

	public AugmentedRealityViewManager(ViewGroup container, VirtualCamera camera) {
		this.container = container;
		this.camera = camera;
	}

	/**
	 * Size of the visible area, which matches the camera view.
	 */
	public Vector2d getViewSize() {
		return viewSize;
	}

	/**
	 * Size of the container, which is larger than the visible area and centred on it.
	 */
	public Vector2d getContainerSize() {
		return containerSize;
	}

	/**
	 * Sizes the container to the view it is in, its parent. Again whenever the view's size
	 * changes, as the container no longer follows it once sized.
	 */
	public void postInit() {
		View view = (View) container.getParent();
		viewSize = new Vector2d(view.getWidth(), view.getHeight());
		// Until the camera tells its angle of view, one that fits the view.
		camera.fitAngleOfView(viewSize);

		// The container is rotated to follow the device roll, so it is grown into a square as
		// wide as the view diagonal and centred on the view, to keep covering it at any angle.
		int side = (int) Math.ceil(Math.hypot(viewSize.x, viewSize.y));
		int horizontalOffset = (int) Math.ceil((side - viewSize.x) / 2);
		int verticalOffset = (int) Math.ceil((side - viewSize.y) / 2);

		RelativeLayout.LayoutParams params =
				(RelativeLayout.LayoutParams) container.getLayoutParams();
		params.setMargins(-horizontalOffset, -verticalOffset, -horizontalOffset, -verticalOffset);
		params.width = side;
		params.height = side;
		container.setLayoutParams(params);

		containerSize = new Vector2d(side, side);
	}

	private void deleteViewFromContainer(View button) {
		container.removeView(button);
	}

	private void addViewToContainer(View button) {
		container.addView(button);
	}


	private View addViewElementFromTemplate(AppCompatActivity parent, final GeoNode poi) {
		LayoutInflater inflater =
				(LayoutInflater) parent.getSystemService(Context.LAYOUT_INFLATER_SERVICE);
		View newViewElement = inflater.inflate(R.layout.button_topo_display, container, false);
		// The POI the pin is drawn from, see addOrUpdatePOIToView.
		newViewElement.setTag(poi);

		// Only POIs that pass the display filters reach this point, so they are all interactive.
		// The top of a route, and the start of a route relation, open the route, see
		// NodeDialogBuilder#showNodeInfoDialog, and the start of the routes whose bottom has no
		// pin of its own the route it shows, but beside its head, which steps to another, and on
		// the stack above it, which lists them, see RouteStartPins.
		float[] touch = {Float.NaN, Float.NaN};
		newViewElement.setOnTouchListener((view, event) -> {
			if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
				// In the pin's own pixels, however it is scaled and turned.
				touch[0] = event.getX();
				touch[1] = event.getY();
			}
			return false;
		});
		newViewElement.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View view) {
				GeoNode tapped = tapped(poi, touch[0] - view.getWidth() / 2f,
						view.getHeight() - touch[1]);
				if (tapped != null) {
					NodeDialogBuilder.showNodeInfoDialog(parent, tapped);
				}
			}
		});
		style(parent, newViewElement, poi);

		return newViewElement;
	}

	/**
	 * @param offsetPx         how far right of the middle of its pin the tap was, in the pin's
	 *                         pixels
	 * @param heightAboveTipPx how far above its tip, likewise
	 * @return what a tap on the pin of the POI opens: for a start, the route it shows, see
	 * RouteStartPicks, or itself, whose routes NodeDialogBuilder lists, for a tap on its stack;
	 * or else the POI; null when it stepped the start to another route, which its pin then shows,
	 * see redrawStarts
	 */
	private GeoNode tapped(GeoNode poi, float offsetPx, float heightAboveTipPx) {
		if (!(poi instanceof RouteWay.Start)) {
			return poi;
		}
		RouteWay.Start start = (RouteWay.Start) poi;
		RouteStartPicks.Shown shown = RouteStartPicks.shared().shown(start, routeShown);
		RouteStartPins.Tap tap = RouteStartPins.tapAt(offsetPx, heightAboveTipPx, shown);
		if (RouteStartPicks.shared().step(start, routeShown, tap.direction())) {
			return null;
		}
		return tap == RouteStartPins.Tap.LIST ? start : start.routes.get(shown.index());
	}

	/**
	 * Which routes of a start its pin steps through, see RouteStartPicks: those the display
	 * filters let through. The pins drawn before a change are to go, see
	 * AugmentedRealityScene.clearPins.
	 *
	 * @param routeShown whether a route shows, by its details
	 */
	public void setRouteFilter(Predicate<GeoNode> routeShown) {
		this.routeShown = routeShown;
	}

	/**
	 * Gives a pin its icon, and whether it takes taps: the see-through pin lets them through, to
	 * what is under it.
	 */
	private void style(AppCompatActivity parent, View pin, GeoNode poi) {
		setIcon((ImageButton) pin, createIcon(parent, poi));
		pin.setClickable(!isSeeThrough(poi));
	}

	private boolean isSeeThrough(GeoNode poi) {
		return seeThroughNodeId != null && seeThroughNodeId == poi.getID();
	}

	/**
	 * Draws the pin of a node see-through, and lets taps through it, as the pin of the route being
	 * aligned on is drawn where the A.R. has it until it is dropped, see
	 * AugmentedRealityScene.showOnly, and redraws the pins on display this changes. The ones
	 * kept out of view are dropped instead, to be drawn again once back in view.
	 *
	 * @param nodeId null for none
	 */
	public void setSeeThrough(AppCompatActivity parent, Long nodeId) {
		Long previous = seeThroughNodeId;
		if (Objects.equals(previous, nodeId)) {
			return;
		}
		seeThroughNodeId = nodeId;
		for (Map.Entry<GeoNode, View> entry : toDisplay.entrySet()) {
			long id = entry.getKey().getID();
			if ((previous != null && previous == id) || (nodeId != null && nodeId == id)) {
				style(parent, entry.getValue(), entry.getKey());
			}
		}
		dropHidden(poi -> (previous != null && previous == poi.getID())
				|| (nodeId != null && nodeId == poi.getID()));
	}

	/**
	 * @return the view of the see-through pin, null while it is not on display; its tip is on the
	 * node, see placePin
	 */
	public View getSeeThroughPin() {
		if (seeThroughNodeId == null) {
			return null;
		}
		for (Map.Entry<GeoNode, View> entry : toDisplay.entrySet()) {
			if (entry.getKey().getID() == seeThroughNodeId) {
				return entry.getValue();
			}
		}
		return null;
	}

	/**
	 * Gives an A.R. pin its icon. The pin is laid out at the icon's own size, and only scaled
	 * when drawn, see placePin.
	 */
	public static void setIcon(ImageView pin, Drawable icon) {
		pin.setImageDrawable(icon);
		ViewGroup.LayoutParams params = pin.getLayoutParams();
		params.width = icon.getIntrinsicWidth();
		params.height = icon.getIntrinsicHeight();
		pin.setLayoutParams(params);
	}

	private Drawable createIcon(AppCompatActivity parent, GeoNode poi) {
		int alpha = isSeeThrough(poi) ? DisplayableGeoNode.POI_ICON_ALPHA_SEE_THROUGH
				: DisplayableGeoNode.POI_ICON_ALPHA_VISIBLE;
		if (poi instanceof RouteWay.Start) {
			// The pin of the route it shows, with arrows to the others the display filters let
			// through and their heads stacked behind its own, as on the map.
			RouteWay.Start start = (RouteWay.Start) poi;
			RouteStartPicks.Shown shown = RouteStartPicks.shared().shown(start, routeShown);
			return RouteStartPins.getDrawable(parent, start, RouteStartPins.pinOf(start,
					shown.index(), route -> false, routeNumbers), shown, alpha);
		}
		DisplayableGeoNode displayable = new DisplayableGeoNode(poi);
		displayable.setRouteNumber(routeNumbers.of(poi));
		return createIcon(parent, displayable, alpha);
	}

	/**
	 * The icon of a pin, as the A.R. views draw them.
	 */
	public static Drawable createIcon(AppCompatActivity parent, DisplayableGeoNode poi) {
		return createIcon(parent, poi, DisplayableGeoNode.POI_ICON_ALPHA_VISIBLE);
	}

	/**
	 * The icon of a pin, as the A.R. views draw them, with an alpha of its own: see-through for
	 * the route being aligned on, where the A.R. has it until it is dropped.
	 */
	public static Drawable createIcon(AppCompatActivity parent, DisplayableGeoNode poi,
	                                  int alpha) {
		return new PoiMarkerDrawable(parent, poi, alpha, PoiMarkerDrawable.PinShape.slim)
				.getDrawable();
	}

	/**
	 * Redraws the pins of the starts on display, after one stepped to another route, here or in
	 * another view, see RouteStartPicks. Those kept out of view are dropped instead, to be drawn
	 * again once back in view.
	 */
	public void redrawStarts(AppCompatActivity parent) {
		for (Map.Entry<GeoNode, View> entry : toDisplay.entrySet()) {
			if (entry.getKey() instanceof RouteWay.Start) {
				setIcon((ImageButton) entry.getValue(), createIcon(parent, entry.getKey()));
			}
		}
		dropHidden(poi -> poi instanceof RouteWay.Start);
	}

	/**
	 * Sets the crag route numbers shown on the pins, and redraws the pins on display whose
	 * numbers changed. The ones kept out of view are dropped instead, to be drawn again once
	 * back in view.
	 */
	public void setRouteNumbers(AppCompatActivity parent, RouteNumbers routeNumbers) {
		RouteNumbers previous = this.routeNumbers;
		this.routeNumbers = routeNumbers;
		for (Map.Entry<GeoNode, View> entry : toDisplay.entrySet()) {
			GeoNode poi = entry.getKey();
			if (!numbersOf(previous, poi).equals(numbersOf(routeNumbers, poi))) {
				setIcon((ImageButton) entry.getValue(), createIcon(parent, poi));
			}
		}
		dropHidden(poi -> !numbersOf(previous, poi).equals(numbersOf(routeNumbers, poi)));
	}

	// The numbers the pin of the POI shows: of each route of a start, or of the POI.
	private static List<Integer> numbersOf(RouteNumbers routeNumbers, GeoNode poi) {
		List<Integer> result = new ArrayList<>();
		if (poi instanceof RouteWay.Start) {
			for (GeoNode route : ((RouteWay.Start) poi).routes) {
				result.add(routeNumbers.of(route));
			}
		} else {
			result.add(routeNumbers.of(poi));
		}
		return result;
	}

	private void updateViewElement(View pButton, GeoNode poi, float stackOrder) {
		Drawable icon = ((ImageButton) pButton).getDrawable();
		double iconWidth = icon.getIntrinsicWidth();
		double iconHeight = icon.getIntrinsicHeight();

		Vector4d pos = pinPosition;
		AugmentedRealityUtils.getXYPosition(poi.difDegAngle, poi.elevationDegAngle,
				-camera.degPitch,
				0, camera.screenRotation, iconWidth, iconHeight,
				camera.angleOfViewDeg, viewSize, containerSize, pos);

		// The position centres the icon on the POI.
		placePin(pButton, pos.x + iconWidth / 2, pos.y + iconHeight / 2, poi.distanceMeters,
				(float) pos.w);

		// Z decides both draw order and touch dispatch order, so the caller's stacking is kept
		// without reordering the container's children on every frame.
		pButton.setZ(stackOrder);
	}

	/**
	 * Puts an A.R. pin over a point of the view. As on the map, it is the pin tip at the bottom of
	 * the icon that points at it, so the POI sits on the terrain.
	 *
	 * @param distance how far the POI is, which sets the pin's size
	 * @param rotation clockwise, in degrees
	 */
	public static void placePin(View pin, double x, double y, double distance, float rotation) {
		Drawable icon = ((ImageView) pin).getDrawable();
		int width = icon.getIntrinsicWidth();
		int height = icon.getIntrinsicHeight();
		pin.setX((float) (x - width / 2.0));
		pin.setY((float) (y - height));
		// Scaling and turning around the tip keeps it on the POI.
		pin.setPivotX(width / 2f);
		pin.setPivotY(height);
		float scale = calculateScale(distance);
		pin.setScaleX(scale);
		pin.setScaleY(scale);
		pin.setRotation(rotation);
	}

	/**
	 * The scale of a pin at the given distance. The distance gives the height of a crag pin, and
	 * the taller route pins are scaled alike, so that they keep their size relative to it.
	 */
	private static float calculateScale(double distance) {
		double heightDp = AugmentedRealityUtils.perspectiveSizeAlong(distance,
				UIConstants.UI_NEAR_PIN_DISTANCE_METERS, UIConstants.UI_NEAR_PIN_HEIGHT_DP,
				FAR_PIN_DISTANCE_METERS, PIN_SIZE_EXPONENT);
		// The density is still read for each pin, as nothing tells this of the display changing.
		return (float) (Globals.dpToPixel(heightDp)
				/ MarkerUtils.IconType.poiRouteIcon.getIconPxHeight());
	}

	/**
	 * Takes the pin of a POI off the view for good, on display or kept out of view, as one that
	 * is no longer there, or whose drawing no longer holds: the next addOrUpdatePOIToView draws
	 * it anew.
	 */
	public void removePOIFromView(GeoNode poi) {
		View button = toDisplay.remove(poi);
		if (button != null) {
			deleteViewFromContainer(button);
		}
		button = hiddenPins.take(poi);
		if (button != null) {
			deleteViewFromContainer(button);
		}
	}

	/**
	 * Takes the pin of a POI out of view for now, as one the camera turned away from: it is
	 * kept as drawn, for addOrUpdatePOIToView to show it again, rather than inflated and drawn
	 * anew each time the camera turns back. Only MAX_HIDDEN_PINS are kept, the ones hidden last.
	 */
	public void hidePOIFromView(GeoNode poi) {
		View button = toDisplay.remove(poi);
		if (button == null) {
			return;
		}
		// Invisible, the pin is neither drawn nor tapped, and unlike removing it or making it
		// gone, this asks for no layout of the container and all its pins.
		button.setVisibility(View.INVISIBLE);
		// A press under way is let go, as it was when the pin was removed: it would still open
		// the POI once the finger lifts where the pin was.
		button.setPressed(false);
		View dropped = hiddenPins.hide((GeoNode) button.getTag(), button);
		if (dropped != null) {
			deleteViewFromContainer(dropped);
		}
	}

	/**
	 * @param poi null for none
	 * @return whether the pin on display for the POI's node is drawn from this very POI, rather
	 * than from another POI of the same node, see addOrUpdatePOIToView
	 */
	public boolean isDrawnFrom(GeoNode poi) {
		if (poi == null) {
			return false;
		}
		View button = toDisplay.get(poi);
		return button != null && button.getTag() == poi;
	}

	/**
	 * Drops all the pins kept out of view, as after a change of what the pins are drawn from.
	 */
	public void removeHiddenPOIs() {
		dropHidden(poi -> true);
	}

	private void dropHidden(Predicate<GeoNode> stale) {
		for (View button : hiddenPins.takeIf(stale)) {
			deleteViewFromContainer(button);
		}
	}

	public void addOrUpdatePOIToView(AppCompatActivity parent, GeoNode poi, float stackOrder) {
		View button = toDisplay.get(poi);
		if (button == null) {
			button = hiddenPins.take(poi);
			// A pin kept out of view only comes back for the very POI it was drawn from: the
			// pins of a node, of the top of a route ending at it and of a crag loaded again
			// share its ID, and may well draw differently.
			if (button != null && button.getTag() != poi) {
				deleteViewFromContainer(button);
				button = null;
			}
			if (button == null) {
				button = addViewElementFromTemplate(parent, poi);
				addViewToContainer(button);
			} else {
				button.setVisibility(View.VISIBLE);
			}
			toDisplay.put(poi, button);
		}

		// Placed, scaled and stacked anew on every frame, so a pin shown again is as a new one.
		updateViewElement(button, poi, stackOrder);
	}

	public View getContainer() {
		return container;
	}

	public void setRotation(float w) {
		container.setRotation(w);
	}
}
