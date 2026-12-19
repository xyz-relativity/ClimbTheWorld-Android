package com.climbtheworld.app.map.marker;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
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

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * The pin of the routes starting at a node with no pin of its own, see RouteWay.Start: the slim
 * route pin of one of them, see RouteStartPicks, with a black arrow on each side of its head,
 * pointing out, to step to the route before or after it, round and round as a carousel, the
 * easiest first, as their order goes. Around the top of its head runs a band of a cell for each
 * of the routes the arrows step through, in the colour of its grade, as wide as the grade ring of
 * a crag's pin, under a pointer at its top: the band turns as a wheel with the carousel, so that
 * the cell of the route shown is under the pointer, the one after it to its right, the one
 * before it to its left, and for an even count the route farthest round split, half at each end,
 * each half as tall, see bandCells. A tap beside the head steps that way, one on the band, above
 * the head, lists the routes starting there, and any other opens the route shown, see tapAt. The
 * drawing is as wide on both sides of the tip of the pin, so that the map and the AR views put the
 * tip on the node, as for any pin. The pin of a single route has no arrow and no band, and is
 * drawn as any route pin.
 */
public final class RouteStartPins {
	// ic_poi_route geometry, see PoiMarkerDrawable: its height, from the top to the tip, the
	// middle of the head, down from the top, and half its width.
	private static final float PIN_HEIGHT_DP = 88;
	private static final float HEAD_CENTER_Y_DP = 12;
	private static final float HEAD_HALF_WIDTH_DP = 12;
	private static final float HEAD_RADIUS_DP = 11.5f;
	// The band, out from the middle of the head, from the outline of the head, as wide as the
	// grade ring of a crag's pin, and how far it goes down on either side of the top, in
	// degrees, short of the arrows.
	private static final float BAND_OUTER_RADIUS_DP = HEAD_RADIUS_DP
			+ DisplayableGeoNode.GRADE_RING_WIDTH_DP;
	static final float BAND_HALF_ANGLE = 55;
	// The lines between its cells and around it. Their fill is as see-through as that of the
	// pins, see DisplayableGeoNode.POI_FILL_ALPHA.
	private static final float BAND_OUTLINE_DP = 0.75f;
	// The pointer over the band, pointing at it: how far above it, its height and half its width.
	private static final float POINTER_GAP_DP = 1.5f;
	private static final float POINTER_HEIGHT_DP = 7;
	private static final float POINTER_HALF_WIDTH_DP = 5;
	// The arrows, out from the middle of the head: from their base to their point, and half the
	// height of their base.
	private static final float ARROW_BASE_DP = 14;
	private static final float ARROW_POINT_DP = 22.5f;
	private static final float ARROW_HALF_HEIGHT_DP = 6.5f;
	// Around the arrows and the pointer, as around the texts and the length of the pins.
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
	 * @param shown the route shown and the band, and so whether it has arrows and a band
	 * @return the drawing, the tip of the pin half way across its bottom
	 */
	public static Drawable getDrawable(AppCompatActivity parent, RouteWay.Start start,
	                                   DisplayableGeoNode pin, RouteStartPicks.Shown shown) {
		return getDrawable(parent, start, pin, shown, pin.getAlpha());
	}

	/**
	 * @param pin   the pin of the route shown, see pinOf
	 * @param shown the route shown and the band, and so whether it has arrows and a band
	 * @param alpha that of the pin, its band and its arrows, as the see-through pin of the AR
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
		// for the band and its pointer.
		int halfWidth = Math.max((bitmap.getWidth() + 1) / 2,
				(int) Math.ceil(dp(ARROW_POINT_DP + ARROW_OUTLINE_DP / 2)));
		int top = (int) Math.ceil(dp(BAND_OUTER_RADIUS_DP + POINTER_GAP_DP + POINTER_HEIGHT_DP
				+ ARROW_OUTLINE_DP / 2 - HEAD_CENTER_Y_DP));
		Bitmap result = Bitmap.createBitmap(2 * halfWidth, top + bitmap.getHeight(),
				Bitmap.Config.ARGB_8888);
		Canvas canvas = new Canvas(result);
		float centerY = top + dp(HEAD_CENTER_Y_DP);
		drawBand(canvas, start, shown, halfWidth, centerY, alpha);
		canvas.drawBitmap(bitmap, halfWidth - bitmap.getWidth() / 2f, top, null);

		Path arrows = new Path();
		addArrow(arrows, halfWidth, centerY, -1);
		addArrow(arrows, halfWidth, centerY, 1);
		float pointerTip = centerY - dp(BAND_OUTER_RADIUS_DP + POINTER_GAP_DP);
		arrows.moveTo(halfWidth, pointerTip);
		arrows.lineTo(halfWidth - dp(POINTER_HALF_WIDTH_DP), pointerTip - dp(POINTER_HEIGHT_DP));
		arrows.lineTo(halfWidth + dp(POINTER_HALF_WIDTH_DP), pointerTip - dp(POINTER_HEIGHT_DP));
		arrows.close();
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

	// The band of the routes around the top of the head, under the pin, whose head hides its
	// inner edge.
	private static void drawBand(Canvas canvas, RouteWay.Start start,
	                             RouteStartPicks.Shown shown, float centerX, float centerY,
	                             int alpha) {
		Paint fill = new Paint();
		fill.setAntiAlias(true);
		fill.setStyle(Paint.Style.FILL);
		Paint outline = new Paint();
		outline.setAntiAlias(true);
		outline.setStyle(Paint.Style.STROKE);
		outline.setStrokeJoin(Paint.Join.ROUND);
		outline.setStrokeWidth(dp(BAND_OUTLINE_DP));
		outline.setColor(Color.BLACK);
		outline.setAlpha(alpha);
		float inner = dp(HEAD_RADIUS_DP);
		RectF innerOval = new RectF(centerX - inner, centerY - inner, centerX + inner,
				centerY + inner);
		int count = shown.band().size();
		for (float[] cell : bandCells(count)) {
			// The route that many round the carousel from the one shown.
			int index = shown.band().get((shown.position() + (int) cell[0]) % count);
			// Clockwise from the top, as the canvas turns.
			float from = -90 + cell[1];
			float sweep = cell[2] - cell[1];
			float outer = dp(HEAD_RADIUS_DP + (BAND_OUTER_RADIUS_DP - HEAD_RADIUS_DP) * cell[3]);
			RectF outerOval = new RectF(centerX - outer, centerY - outer, centerX + outer,
					centerY + outer);
			Path path = new Path();
			path.arcTo(outerOval, from, sweep, true);
			path.arcTo(innerOval, from + sweep, -sweep, false);
			path.close();
			fill.setColor(Globals.gradeToColorState(start.pins.get(index)
					.getLevelId(ClimbingTags.KEY_GRADE_TAG)).getDefaultColor());
			fill.setAlpha(Math.round(alpha * DisplayableGeoNode.POI_FILL_ALPHA));
			canvas.drawPath(path, fill);
			canvas.drawPath(path, outline);
		}
	}

	/**
	 * Where the cells of the band are, turned so that the route shown is under the pointer, at
	 * the top: the band holds all the routes once, each as wide, the one after the route shown
	 * to its right, and so on round the carousel, the one before it to its left; so that, for an
	 * even count, the route farthest round, at the ends of the band, has half its cell at each,
	 * each half as tall, out from the head, to tell it is split.
	 *
	 * @param count of the routes, the one shown included
	 * @return the pieces of their cells, each from left to right: how many routes round the
	 * carousel from the one shown (0 for it, 1 for the one after it), where it starts and ends,
	 * in degrees clockwise from the top, and how tall it is, as a share of the band's width
	 */
	static List<float[]> bandCells(int count) {
		float span = 2 * BAND_HALF_ANGLE;
		float width = span / count;
		List<float[]> cells = new ArrayList<>();
		for (int route = 0; route < count; route++) {
			float middle = route * width;
			// Round the wheel: past the right end it comes back in at the left.
			middle = ((middle + BAND_HALF_ANGLE) % span + span) % span - BAND_HALF_ANGLE;
			List<float[]> pieces = new ArrayList<>();
			for (float turn : new float[]{-span, 0, span}) {
				float from = Math.max(middle + turn - width / 2, -BAND_HALF_ANGLE);
				float to = Math.min(middle + turn + width / 2, BAND_HALF_ANGLE);
				if (to - from > 1e-3f) {
					pieces.add(new float[]{route, from, to, 1});
				}
			}
			for (float[] piece : pieces) {
				if (pieces.size() > 1) {
					piece[3] = 0.5f;
				}
				cells.add(piece);
			}
		}
		return cells;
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
	 * @param shown            what the pin shows: with no arrow and no band, any tap opens its
	 *                         route
	 * @return what the tap does: on the band, above the head, it lists the routes; beside the
	 * head, on either side, it steps that way; anywhere else it opens the route shown
	 */
	public static Tap tapAt(float offsetPx, float heightAboveTipPx,
	                        RouteStartPicks.Shown shown) {
		return tapAt(offsetPx, heightAboveTipPx, shown.hasArrows(), dp(HEAD_HALF_WIDTH_DP),
				dp(PIN_HEIGHT_DP - (HEAD_CENTER_Y_DP - HEAD_RADIUS_DP)));
	}

	static Tap tapAt(float offsetPx, float heightAboveTipPx, boolean banded,
	                 float headHalfWidthPx, float headTopPx) {
		if (!banded) {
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
