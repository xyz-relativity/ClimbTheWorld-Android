package com.climbtheworld.app.map.marker;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

import androidx.appcompat.app.AppCompatActivity;

import com.climbtheworld.app.map.DisplayableGeoNode;
import com.climbtheworld.app.map.widget.climbing.RouteNumbers;
import com.climbtheworld.app.map.widget.climbing.RouteStartPicks;
import com.climbtheworld.app.map.widget.climbing.RouteWay;
import com.climbtheworld.app.storage.database.ClimbingTags;
import com.climbtheworld.app.storage.database.GeoNode;
import com.climbtheworld.app.utils.Globals;

import java.util.function.Predicate;

/**
 * The pin of the routes starting at a node with no pin of its own, see RouteWay.Start: the slim
 * route pin of one of them, see RouteStartPicks, with a black arrow on each side of its head,
 * pointing out, to step to the route before or after it, round and round as a carousel, the
 * easiest first, as their order goes. Behind its head, stacked up like a deck, stand the heads of
 * the others the arrows step to, each in the colour of its grade, each a little smaller than the
 * one in front of it, in the order the right arrow brings them, the next nearest. A tap beside
 * the head steps that way, one on the stack, above the head, lists the routes starting there,
 * and any other opens the route shown, see tapAt. The drawing is as wide on both sides of the tip
 * of the pin, so that the map and the AR views put the tip on the node, as for any pin, and has
 * room enough above the head for a finger to hit the stack. The pin of a single route has no
 * arrow and no stack, and is drawn as any route pin.
 */
public final class RouteStartPins {
	// ic_poi_route geometry, see PoiMarkerDrawable: its height, from the top to the tip, the
	// middle of the head, down from the top, and half its width.
	private static final float PIN_HEIGHT_DP = 88;
	private static final float HEAD_CENTER_Y_DP = 12;
	private static final float HEAD_HALF_WIDTH_DP = 12;
	private static final float HEAD_RADIUS_DP = 11.5f;
	// Each head of the stack shows this much above the one in front of it, with a radius this
	// much smaller, but no smaller than the least, so that the stack tells how many routes there
	// are however many they are.
	private static final float STACK_STEP_DP = 3.6f;
	private static final float STACK_SHRINK_DP = 1;
	private static final float STACK_MIN_RADIUS_DP = 5;
	// The least height above the head that a tap lists the routes from, however low the stack:
	// the drawing gets that much room above the head.
	private static final float STACK_MIN_TAP_DP = 10;
	// The outline of the heads, as that of the pin, ic_poi_route, and its fill.
	private static final float STACK_OUTLINE_DP = 1;
	private static final float STACK_FILL_ALPHA = 0.95f;
	// The arrows, out from the middle of the head: from their base to their point, and half the
	// height of their base.
	private static final float ARROW_BASE_DP = 14;
	private static final float ARROW_POINT_DP = 22.5f;
	private static final float ARROW_HALF_HEIGHT_DP = 6.5f;
	// Around the arrows, as around the texts and the length of the pins.
	private static final float ARROW_OUTLINE_DP = DisplayableGeoNode.MARKER_TEXT_OUTLINE_DP;

	private RouteStartPins() {
		//hide constructor
	}

	/**
	 * The pin of the route of a start to draw, see getDrawable.
	 *
	 * @param index   of the route, in pins and routes, see RouteStartPicks.Shown.index
	 * @param ghost   whether the display filters fade out a route, by its details
	 * @param numbers the numbers of the routes in their crags
	 */
	public static DisplayableGeoNode pinOf(RouteWay.Start start, int index,
	                                       Predicate<GeoNode> ghost, RouteNumbers numbers) {
		GeoNode route = start.routes.get(index);
		DisplayableGeoNode pin = new DisplayableGeoNode(start.pins.get(index));
		pin.setGhost(ghost.test(route));
		pin.setRouteNumber(numbers.of(route));
		return pin;
	}

	/**
	 * @param pin   the pin of the route shown, see pinOf, with its alpha, faded out by the
	 *              display filters or not
	 * @param shown the routes behind it, and so whether it has arrows
	 * @return the drawing, the tip of the pin half way across its bottom
	 */
	public static Drawable getDrawable(AppCompatActivity parent, RouteWay.Start start,
	                                   DisplayableGeoNode pin, RouteStartPicks.Shown shown) {
		return getDrawable(parent, start, pin, shown, pin.getAlpha());
	}

	/**
	 * @param pin   the pin of the route shown, see pinOf
	 * @param shown the routes behind it, and so whether it has arrows
	 * @param alpha that of the pin, its stack and its arrows, as the see-through pin of the AR
	 *              views
	 * @return the drawing, the tip of the pin half way across its bottom
	 */
	public static Drawable getDrawable(AppCompatActivity parent, RouteWay.Start start,
	                                   DisplayableGeoNode pin, RouteStartPicks.Shown shown,
	                                   int alpha) {
		Bitmap bitmap = ((BitmapDrawable) new PoiMarkerDrawable(parent, pin, alpha,
				PoiMarkerDrawable.PinShape.slim).getDrawable()).getBitmap();
		if (!shown.hasArrows()) {
			return new BitmapDrawable(parent.getResources(), bitmap);
		}

		// As much room on both sides, for the tip to stay half way across, and above the pin
		// for the stack.
		int halfWidth = Math.max((bitmap.getWidth() + 1) / 2,
				(int) Math.ceil(dp(ARROW_POINT_DP + ARROW_OUTLINE_DP / 2)));
		int stackHeight = (int) Math.ceil(dp(Math.max(STACK_STEP_DP * shown.behind().size(),
				STACK_MIN_TAP_DP - (HEAD_CENTER_Y_DP - HEAD_RADIUS_DP))));
		Bitmap result = Bitmap.createBitmap(2 * halfWidth, stackHeight + bitmap.getHeight(),
				Bitmap.Config.ARGB_8888);
		Canvas canvas = new Canvas(result);
		drawStack(canvas, start, shown, halfWidth, stackHeight, alpha);
		canvas.drawBitmap(bitmap, halfWidth - bitmap.getWidth() / 2f, stackHeight, null);

		Path arrows = new Path();
		float centerY = stackHeight + dp(HEAD_CENTER_Y_DP);
		addArrow(arrows, halfWidth, centerY, -1);
		addArrow(arrows, halfWidth, centerY, 1);
		Paint paint = new Paint();
		paint.setAntiAlias(true);
		paint.setStrokeJoin(Paint.Join.ROUND);
		paint.setStyle(Paint.Style.STROKE);
		paint.setStrokeWidth(dp(ARROW_OUTLINE_DP));
		paint.setColor(Color.WHITE);
		paint.setAlpha(alpha);
		canvas.drawPath(arrows, paint);
		paint.setStyle(Paint.Style.FILL);
		paint.setColor(Color.BLACK);
		paint.setAlpha(alpha);
		canvas.drawPath(arrows, paint);
		return new BitmapDrawable(parent.getResources(), result);
	}

	// The heads of the routes behind, the farthest first, under those in front of them.
	private static void drawStack(Canvas canvas, RouteWay.Start start,
	                              RouteStartPicks.Shown shown, float centerX, float pinTop,
	                              int alpha) {
		Paint fill = new Paint();
		fill.setAntiAlias(true);
		fill.setStyle(Paint.Style.FILL);
		Paint outline = new Paint();
		outline.setAntiAlias(true);
		outline.setStyle(Paint.Style.STROKE);
		outline.setStrokeWidth(dp(STACK_OUTLINE_DP));
		outline.setColor(Color.BLACK);
		outline.setAlpha(alpha);
		// The top of the head of the pin, the middle of its outline.
		float pinHeadTop = pinTop + dp(HEAD_CENTER_Y_DP - HEAD_RADIUS_DP);
		for (int depth = shown.behind().size(); depth >= 1; depth--) {
			GeoNode route = start.pins.get(shown.behind().get(depth - 1));
			float radius = dp(stackRadius(depth));
			float top = pinHeadTop - dp(STACK_STEP_DP * depth);
			fill.setColor(Globals.gradeToColorState(
					route.getLevelId(ClimbingTags.KEY_GRADE_TAG)).getDefaultColor());
			fill.setAlpha(Math.round(alpha * STACK_FILL_ALPHA));
			canvas.drawCircle(centerX, top + radius, radius, fill);
			canvas.drawCircle(centerX, top + radius, radius, outline);
		}
	}

	/**
	 * @param depth how far back in the stack, the head of the pin being 0
	 * @return the radius of the head there, in dp
	 */
	static float stackRadius(int depth) {
		return Math.max(STACK_MIN_RADIUS_DP, HEAD_RADIUS_DP - STACK_SHRINK_DP * depth);
	}

	// An arrow beside the head, pointing out on the side of the sign.
	private static void addArrow(Path path, float centerX, float centerY, int side) {
		path.moveTo(centerX + side * dp(ARROW_BASE_DP), centerY - dp(ARROW_HALF_HEIGHT_DP));
		path.lineTo(centerX + side * dp(ARROW_POINT_DP), centerY);
		path.lineTo(centerX + side * dp(ARROW_BASE_DP), centerY + dp(ARROW_HALF_HEIGHT_DP));
		path.close();
	}

	/**
	 * What a tap on the drawing does.
	 */
	public enum Tap {
		// Steps to the route before, see RouteStartPicks.step.
		PREVIOUS,
		// Steps to the route after.
		NEXT,
		// Lists the routes starting there.
		LIST,
		// Opens the route shown.
		ROUTE;

		/**
		 * @return which way it steps, see RouteStartPicks.step: 0 for none
		 */
		public int direction() {
			return this == PREVIOUS ? -1 : this == NEXT ? 1 : 0;
		}
	}

	/**
	 * @param offsetPx         how far right of the node the tap is, in pixels of the drawing as
	 *                         drawn by getDrawable, negative for left
	 * @param heightAboveTipPx how far above the node the tap is, likewise
	 * @param shown            what the pin shows: with no arrow and no stack, any tap opens its
	 *                         route
	 * @return what the tap does: on the stack, above the head, it lists the routes; beside the
	 * head, on either side, it steps that way; anywhere else it opens the route shown
	 */
	public static Tap tapAt(float offsetPx, float heightAboveTipPx,
	                        RouteStartPicks.Shown shown) {
		return tapAt(offsetPx, heightAboveTipPx, shown.hasArrows(), dp(HEAD_HALF_WIDTH_DP),
				dp(PIN_HEIGHT_DP - (HEAD_CENTER_Y_DP - HEAD_RADIUS_DP)));
	}

	static Tap tapAt(float offsetPx, float heightAboveTipPx, boolean stacked,
	                 float headHalfWidthPx, float headTopPx) {
		if (!stacked) {
			return Tap.ROUTE;
		}
		if (heightAboveTipPx > headTopPx) {
			return Tap.LIST;
		}
		if (offsetPx < -headHalfWidthPx) {
			return Tap.PREVIOUS;
		}
		return offsetPx > headHalfWidthPx ? Tap.NEXT : Tap.ROUTE;
	}

	private static float dp(float dp) {
		return (float) Globals.dpToPixel(dp);
	}
}
