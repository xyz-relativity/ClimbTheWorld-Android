package com.climbtheworld.app.map.marker;

import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.text.TextPaint;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.res.ResourcesCompat;

import com.climbtheworld.app.R;
import com.climbtheworld.app.configs.Configs;
import com.climbtheworld.app.converter.tools.GradeSystem;
import com.climbtheworld.app.map.DisplayableGeoNode;
import com.climbtheworld.app.map.widget.climbing.RouteLength;
import com.climbtheworld.app.map.widget.climbing.RouteWay;
import com.climbtheworld.app.storage.database.ClimbingTags;
import com.climbtheworld.app.storage.database.OsmEntity;
import com.climbtheworld.app.utils.Globals;
import com.climbtheworld.app.utils.constants.Constants;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Semaphore;

public class PoiMarkerDrawable extends Drawable {
	/**
	 * The look of route pins. The maps, the augmented reality view and the route lists of a crag
	 * use slim ones, so that the routes along a cliff overlap less, and everything else the regular
	 * ones. Crag, area and gym pins look the same with both.
	 */
	public enum PinShape {
		regular,
		slim
	}

	final WeakReference<AppCompatActivity> parentRef;
	final DisplayableGeoNode poi;
	private final boolean slim;
	private final boolean routeTop;
	// Whether the route top is the anchor between two pitches of a route, which has an icon
	// of its own in the head of the same pin, see RouteWay.Top.isPitchAnchor.
	private final boolean pitchAnchor;
	// The grades of the routes a route top is the anchor of, one cell of its body for each,
	// see RouteWay.Top.cellGrades; none for any other pin, and for a top whose routes are not
	// known.
	private final List<Integer> topGrades;
	private Paint topPaint;
	// The outline of the pin of a route top and the lines closing its cells, in dp, see
	// RouteTopPin.
	private Path topOutline;
	private Path topLines;
	// The icon in its head, null if it could not be loaded.
	private Drawable topIcon;
	// The length of the route, which slim route pins show on their right, null without one.
	private final String lengthLabel;
	// The room on either side of the pin for its length.
	private final int lengthMargin;
	// The room around the pin for the ring of a crag's or area's grades: on either side, and
	// above. The pin itself is drawn that far in and down.
	private final int ringMargin;
	private final int ringTop;
	// Whether the pin has that ring.
	private final boolean gradeHalo;
	// The size of the pin itself, without the room around it.
	private int pinWidth;
	private int pinHeight;
	private Paint lengthPaint;
	private TextPaint lengthTextPaint;
	private float lengthTextBaseline;
	private float lengthLineX;
	private Path lengthLines;
	private Path lengthArrows;
	// The slices of the grade chart of a crag's or area's pin, none for any other.
	private List<GradePie.Slice> pieSlices = Collections.emptyList();
	private Paint piePaint;
	private final RectF pieOval = new RectF();
	private float pieCenterY;
	private Path pieClip;
	private String gradeString;
	private float gradeBaseline;
	private Paint backgroundPaint;
	private int IntrinsicWidth;
	private int IntrinsicHeight;
	private TextPaint gradeTextPaint;
	private Paint styleIconPaint;
	private Bitmap originalBitmap;
	private int centerX;
	private TextPaint nameTextPaint;
	private TextPaint routeCountTextPaint;
	private String routeCountString;
	// The baseline of the first line of a crag's or area's name, see getGroupNameBaseline.
	private float groupNameBaseline;
	// Whether the pin wears the filter badge, its count covering only the routes matching the
	// display filters, see GeoNode.routeCountFiltered.
	private boolean filterBadge;
	private ArrayList<String> nameSplit;
	private ColorStateList color;
	ColorFilter colorFilter = null;
	int alpha;
	private final float scale = 1;

	private final Semaphore refreshLock = new Semaphore(1);
	private boolean isRendererPrepared = false;

	//positioning constants:
	private final static int TEXT_PADDING = Globals.convertDpToPixel(0).intValue();

	private final static int GRADE_TOP_OFFSET = Globals.convertDpToPixel(24).intValue();
	private final static int GRADE_HORIZONTAL_MARGIN = Globals.convertDpToPixel(14).intValue();
	private final static float GRADE_FONT_SIZE = Globals.convertDpToPixel(18).floatValue();
	private final static float GRADE_OUTLINE_STRENGTH = Globals.convertDpToPixel(3).floatValue();

	private final static int NAME_TOP_OFFSET = Globals.convertDpToPixel(35).intValue();
	// Artificial pins have their glyph at the top of the big circle, so the name sits just under
	// it.
	private final static int ARTIFICIAL_NAME_TOP_OFFSET = Globals.convertDpToPixel(29).intValue();

	// Crag and area pins. The big circle holds, from the top, the type glyph, the name on one or
	// two lines, and the route count, which stays in its place whatever the lines of the name.
	// Around it, on the outside, runs the ring of the routes' grades, one slice for each grade,
	// see GradePie, from one side of the second circle to the other: the drawable is that
	// much wider and taller than the pin, which keeps the size of the other round pins. The
	// second circle holds the style block.
	// Where the drawing of the type glyph ends, as the layouts of the crag and area pins place
	// it: the name sits half way between it and the route count, as far from the one as from
	// the other, on one line or two.
	private final static float GROUP_GLYPH_BOTTOM = Globals.convertDpToPixel(12.3).floatValue();
	// Each line of the name is as wide as the big circle is where it sits.
	private final static int GROUP_NAME_SINGLE_MARGIN = Globals.convertDpToPixel(7).intValue();
	private final static int[] GROUP_NAME_HORIZONTAL_MARGIN = new int[]{
			Globals.convertDpToPixel(10).intValue(), //First line
			Globals.convertDpToPixel(9).intValue() //Second line
	};
	private final static float GROUP_ROUTE_COUNT_BASELINE = Globals.convertDpToPixel(42.5).floatValue();
	// Off the outline of the big circle, on each side.
	private final static float GROUP_ROUTE_COUNT_PADDING = Globals.convertDpToPixel(2).floatValue();
	// Small enough for its corners to stay inside the second circle.
	private final static float GROUP_STYLE_ICON_SIZE = Globals.convertDpToPixel(9).floatValue();
	// The room the ring takes around the pin: on each side, and above it.
	private final static int GROUP_RING_MARGIN = Globals.convertDpToPixel(7.5).intValue();
	private final static int GROUP_RING_TOP = Globals.convertDpToPixel(8).intValue();
	// The ring of the grade chart, around the big circle, from its middle: its inner edge, under
	// the outline of the big circle so that no gap shows, its outer edge, and the thin black
	// line that closes it there.
	private final static float PIE_INNER_RADIUS = Globals.convertDpToPixel(24.5).floatValue();
	private final static float PIE_OUTER_RADIUS = Globals.convertDpToPixel(
			24.5 + DisplayableGeoNode.GRADE_RING_WIDTH_DP).floatValue();
	private final static float PIE_EDGE_RADIUS = Globals.convertDpToPixel(
			24.5 + DisplayableGeoNode.GRADE_RING_WIDTH_DP + 0.3).floatValue();
	private final static float PIE_EDGE_WIDTH = Globals.convertDpToPixel(0.9).floatValue();
	// The ring starts at the second circle and comes back to it: from 15 degrees left of the
	// bottom, clockwise, to 15 degrees right of it, where the middle of the ring meets the
	// circle. Its two ends go on under the circle, whose outline cuts them.
	private final static float PIE_START_DEGREES = 105;
	private final static float PIE_SWEEP_DEGREES = 330;
	private final static float PIE_UNDERLAP_DEGREES = 6;
	// A lone route still shows next to a large count: the least share of the ring's width a
	// slice with routes fills.
	private final static float PIE_MIN_FILL = 0.3f;
	// The thin line between two slices.
	private final static float PIE_LINE_WIDTH = Globals.convertDpToPixel(0.35).floatValue();
	// The band of each grade index, a slice of the ring each: every grade its own.
	private static int[] gradeBands;

	// ic_poi_info geometry, in its vector viewport units: the big circle, and the second one, as
	// wide as their outlines.
	private final static float PIN_VIEWPORT_WIDTH = 33.86667f;
	private final static float PIN_VIEWPORT_HEIGHT = 52.916664f;
	private final static float PIN_BIG_CIRCLE_CENTER_Y = 17.3249f;
	private final static float PIN_BIG_CIRCLE_RADIUS_X = 16.2727f;
	private final static float PIN_BIG_CIRCLE_RADIUS_Y = 16.6627f;
	private final static float PIN_SECOND_CIRCLE_CENTER_Y = 39.5418f;
	private final static float PIN_SECOND_CIRCLE_RADIUS_X = 5.4242f;
	private final static float PIN_SECOND_CIRCLE_RADIUS_Y = 5.5542f;
	private final static int[] NAME_HORIZONTAL_MARGIN = new int[]{
			Globals.convertDpToPixel(8).intValue(), //First line
			Globals.convertDpToPixel(24).intValue() //Second line
	};
	private final static float NAME_FONT_SIZE = Globals.convertDpToPixel(9).floatValue();
	private final static float NAME_OUTLINE_STRENGTH =
			Globals.convertDpToPixel(DisplayableGeoNode.MARKER_TEXT_OUTLINE_DP).floatValue();
	private final static float ROUTE_COUNT_FONT_SIZE = Globals.convertDpToPixel(9).floatValue();
	private final static float ROUTE_COUNT_OUTLINE_STRENGTH =
			Globals.convertDpToPixel(DisplayableGeoNode.MARKER_TEXT_OUTLINE_DP).floatValue();
	private final static float FILTER_BADGE_SIZE =
			Globals.convertDpToPixel(DisplayableGeoNode.FILTER_BADGE_DP).floatValue();

	private final static int STYLE_TOP_OFFSET = Globals.convertDpToPixel(57).intValue();
	private final static float STYLE_ICON_SIZE = Globals.convertDpToPixel(10).floatValue();

	// ic_poi_route geometry; its viewport is in dp.
	private final static float SLIM_HEAD_CENTER_Y = Globals.convertDpToPixel(12).floatValue();
	private final static float SLIM_GRADE_MAX_WIDTH = Globals.convertDpToPixel(19).floatValue();
	private final static float SLIM_NAME_TOP = Globals.convertDpToPixel(25).floatValue();
	private final static float SLIM_NAME_BOTTOM = Globals.convertDpToPixel(63).floatValue();
	private final static float SLIM_STYLE_CENTER_Y = Globals.convertDpToPixel(70).floatValue();
	// The pin of a route top is drawn in dp, see RouteTopPin and drawTop: how many pixels
	// each is.
	private final static float TOP_DP = Globals.convertDpToPixel(1).floatValue();
	// Narrower letters fit more of the grade in the head and of the name along the body.
	private final static String SLIM_FONT_FAMILY = "sans-serif-condensed";

	// The length of a route, measured along the body of ic_poi_route as an engineering drawing
	// would: an extension line off the top of the body, under the head, and one off the bottom of
	// its rounded end, and between them, right of the pin, a dimension line with an arrow at each
	// end, broken by the length. The pin gets as much room on its left as on its right, so that
	// its tip stays half way across.
	private final static int LENGTH_MARGIN = Globals.convertDpToPixel(5).intValue();
	private final static float LENGTH_TOP = Globals.convertDpToPixel(21.12).floatValue();
	private final static float LENGTH_BOTTOM = Globals.convertDpToPixel(78.71).floatValue();
	// Where the extension lines start, a little off the outline, in from the right of the pin.
	private final static float LENGTH_TOP_EXTENSION_INSET = Globals.convertDpToPixel(3.5).floatValue();
	private final static float LENGTH_BOTTOM_EXTENSION_INSET = Globals.convertDpToPixel(7).floatValue();
	private final static float LENGTH_EXTENSION_OVERSHOOT = Globals.convertDpToPixel(1.5).floatValue();
	// Out from the right of the pin.
	private final static float LENGTH_LINE_OFFSET = Globals.convertDpToPixel(0.5).floatValue();
	private final static float LENGTH_LINE_WIDTH = Globals.convertDpToPixel(0.75).floatValue();
	private final static float LENGTH_ARROW_LENGTH = Globals.convertDpToPixel(3).floatValue();
	private final static float LENGTH_ARROW_HALF_WIDTH = Globals.convertDpToPixel(1).floatValue();
	private final static float LENGTH_FONT_SIZE = Globals.convertDpToPixel(8).floatValue();
	private final static float LENGTH_TEXT_GAP = Globals.convertDpToPixel(1).floatValue();
	private final static float LENGTH_OUTLINE_STRENGTH =
			Globals.convertDpToPixel(DisplayableGeoNode.MARKER_TEXT_OUTLINE_DP).floatValue();

	Runnable backendRunnable = () -> {
		prepareForRender();
		refreshLock.release();
	};
	private Bitmap styleIcon;

	public PoiMarkerDrawable(AppCompatActivity parent, DisplayableGeoNode poi) {
		this(parent, poi, poi.getAlpha());
	}

	public PoiMarkerDrawable(AppCompatActivity parent, DisplayableGeoNode poi, int alpha) {
		this(parent, poi, alpha, PinShape.regular);
	}

	public PoiMarkerDrawable(AppCompatActivity parent, DisplayableGeoNode poi, PinShape shape) {
		this(parent, poi, poi.getAlpha(), shape);
	}

	public PoiMarkerDrawable(AppCompatActivity parent, DisplayableGeoNode poi, int alpha,
	                         PinShape shape) {
		super();
		this.parentRef = new WeakReference<>(parent);
		this.poi = poi;
		this.alpha = alpha;
		OsmEntity.EntityClimbingType nodeType = poi.getGeoNode().getNodeType();
		this.slim = shape == PinShape.slim
				&& (nodeType == OsmEntity.EntityClimbingType.route || nodeType == OsmEntity.EntityClimbingType.others);
		this.routeTop = slim && poi.getGeoNode().isRouteTop();
		// The route top marker is the anchor of all the routes ending there: its body tells how
		// many they are and of which grades, under the icon of the anchor in its head, see
		// drawTop. It leaves the name and the length to the route bottom pins.
		this.topGrades = routeTop ? RouteWay.Top.cellGrades(poi.getGeoNode())
				: Collections.emptyList();
		this.pitchAnchor = routeTop && RouteWay.Top.isPitchAnchor(poi.getGeoNode());
		this.lengthLabel = slim && !routeTop ? RouteLength.label(
				poi.getGeoNode().getKey(ClimbingTags.KEY_LENGTH), Locale.getDefault()) : null;
		this.lengthMargin = lengthLabel != null ? LENGTH_MARGIN : 0;
		// A crag's or area's pin has the ring of its routes' grades, unless the user's settings
		// turn it off: the pin then says so, see GeoNode.hasGradeHalo.
		this.gradeHalo = isGroupIcon() && poi.getGeoNode().hasGradeHalo();
		this.ringMargin = gradeHalo ? GROUP_RING_MARGIN : 0;
		this.ringTop = gradeHalo ? GROUP_RING_TOP : 0;

		// Only the size is needed until the pin is drawn, and prepareForRender works out the
		// background again, as the alpha, the node or the grade system may change in between.
		prepareBackgroundIcon(parentRef.get(), poi);
	}

	@Override
	public void draw(@NonNull Canvas canvas) {
		renderDrawable(canvas, 0, 0, scale);
	}

	private void renderDrawable(Canvas canvas, int offsetX, int offsetY, float scale) {
		renderDrawable(canvas, offsetX, offsetY, scale, originalBitmap, styleIcon);
	}

	/**
	 * @param background the pin, originalBitmap or the same drawn bigger, which takes the place of
	 *                   originalBitmap
	 * @param styleBitmap the style icon, styleIcon or the same drawn bigger, null without one
	 */
	private void renderDrawable(Canvas canvas, int offsetX, int offsetY, float scale,
	                            Bitmap background, Bitmap styleBitmap) {
		if (isRendererPrepared) {
			canvas.save();
			canvas.translate(offsetX, offsetY);
			canvas.scale(scale, scale, IntrinsicWidth / 2f, IntrinsicHeight);
			// Everything is placed from the top of the pin, under the room for the ring.
			canvas.translate(0, ringTop);
			// Under the pin, so that its outline stays whole.
			drawLength(canvas);
			drawPie(canvas);

			//draw background
			if (routeTop) {
				// Drawn as it is, as its length changes with its routes.
				drawTop(canvas);
			} else {
				drawBitmap(canvas, background, lengthMargin + ringMargin, 0,
						originalBitmap.getWidth(), originalBitmap.getHeight(), backgroundPaint);
			}

			//draw grade text
			//outline
			this.gradeTextPaint.setStyle(Paint.Style.STROKE);
			this.gradeTextPaint.setStrokeWidth(GRADE_OUTLINE_STRENGTH);
			this.gradeTextPaint.setColor(Color.WHITE);
			this.gradeTextPaint.setAlpha(alpha);
			canvas.drawText(gradeString, 0, gradeString.length(), centerX, gradeBaseline, gradeTextPaint);

			//text
			this.gradeTextPaint.setStyle(Paint.Style.FILL);
			this.gradeTextPaint.setColor(Color.BLACK);
			this.gradeTextPaint.setAlpha(alpha);
			canvas.drawText(gradeString, 0, gradeString.length(), centerX, gradeBaseline, gradeTextPaint);

			//draw name text
			if (slim) {
				drawSlimName(canvas);
			} else {
				for (int i = 0; i < nameSplit.size(); ++i) {
					drawNameLine(canvas, nameSplit.get(i), centerX, getNameBaseline(i));
				}
			}

			if (!routeCountString.isEmpty()) {
				float routeCountBaseline = getRouteCountBaseline();
				routeCountTextPaint.setStyle(Paint.Style.STROKE);
				routeCountTextPaint.setStrokeWidth(ROUTE_COUNT_OUTLINE_STRENGTH);
				routeCountTextPaint.setColor(Color.WHITE);
				routeCountTextPaint.setAlpha(alpha);
				canvas.drawText(routeCountString, centerX, routeCountBaseline,
						routeCountTextPaint);
				routeCountTextPaint.setStyle(Paint.Style.FILL);
				routeCountTextPaint.setColor(Color.BLACK);
				routeCountTextPaint.setAlpha(alpha);
				canvas.drawText(routeCountString, centerX, routeCountBaseline,
						routeCountTextPaint);
			}

			if (styleBitmap != null) {
				float styleCenterY;
				if (slim) {
					styleCenterY = SLIM_STYLE_CENTER_Y;
				} else if (isGroupIcon()) {
					styleCenterY = getSecondCircleCenterY();
				} else {
					styleCenterY = STYLE_TOP_OFFSET;
				}
				drawBitmap(canvas, styleBitmap, centerX - (styleIcon.getWidth() / 2f),
						styleCenterY - (styleIcon.getHeight() / 2f), styleIcon.getWidth(),
						styleIcon.getHeight(), styleIconPaint);
			}

			// Over the rest, on the bottom right of the main circle.
			AppCompatActivity parent = parentRef.get();
			if (filterBadge && parent != null) {
				MarkerUtils.drawFilterBadge(parent, canvas, getFilterBadgeCenterX(),
						(float) (pinHeight * (PIN_BIG_CIRCLE_CENTER_Y
								+ Math.sqrt(0.5) * PIN_BIG_CIRCLE_RADIUS_Y) / PIN_VIEWPORT_HEIGHT),
						FILTER_BADGE_SIZE, alpha);
			}

			//done
			canvas.restore();
		} else {
			prepareForRender(true);
		}
	}

	// A bitmap drawn bigger than the given size goes into it, where the canvas is scaled up as much,
	// so that it lands pixel for pixel.
	private static void drawBitmap(Canvas canvas, Bitmap bitmap, float left, float top, int width,
	                               int height, Paint paint) {
		if (bitmap.getWidth() == width && bitmap.getHeight() == height) {
			canvas.drawBitmap(bitmap, left, top, paint);
		} else {
			canvas.drawBitmap(bitmap, null, new RectF(left, top, left + width, top + height),
					paint);
		}
	}

	private void drawNameLine(Canvas canvas, String line, float x, float baseline) {
		//outline
		this.nameTextPaint.setStyle(Paint.Style.STROKE);
		this.nameTextPaint.setStrokeWidth(NAME_OUTLINE_STRENGTH);
		this.nameTextPaint.setColor(Color.WHITE);
		this.nameTextPaint.setAlpha(alpha);
		canvas.drawText(line, 0, line.length(), x, baseline, nameTextPaint);

		//text
		this.nameTextPaint.setStyle(Paint.Style.FILL);
		this.nameTextPaint.setColor(Color.BLACK);
		this.nameTextPaint.setAlpha(alpha);
		canvas.drawText(line, 0, line.length(), x, baseline, nameTextPaint);
	}

	// The name runs down the body, reading top to bottom, so it starts next to the grade.
	private void drawSlimName(Canvas canvas) {
		if (nameSplit.isEmpty()) {
			return;
		}
		Paint.FontMetrics metrics = nameTextPaint.getFontMetrics();
		canvas.save();
		canvas.translate(centerX, SLIM_NAME_TOP);
		canvas.rotate(90);
		drawNameLine(canvas, nameSplit.get(0), 0, -(metrics.ascent + metrics.descent) / 2f);
		canvas.restore();
	}

	// The pin of a route top, the anchor of the routes ending there: the route pin's shape, its
	// body a stack of cells, one for each of those routes, in the colour of its grade, the
	// easiest under the head, each closed by a black line, and so as long as they are many,
	// see RouteTopPin; one empty cell when the routes are not known. The head and the end are
	// white, and the head holds the icon of the anchor: the two bolts chained down to a ring
	// of a top, ic_route_top, or the two bolts of the anchor between two pitches,
	// ic_pitch_anchor.
	private void drawTop(Canvas canvas) {
		if (topPaint == null || topOutline == null) {
			return;
		}
		float left = centerX - pinWidth / 2f;
		// The cells, the lines, the outline and the icon are drawn whole, then shown as
		// see-through as the pin: drawn see-through one over the other, each would show through
		// the next.
		canvas.saveLayerAlpha(left, 0, left + pinWidth, pinHeight, alpha);
		canvas.translate(left, 0);
		canvas.scale(TOP_DP, TOP_DP);

		int routes = topGrades.size();
		int cells = RouteTopPin.cells(routes);
		float bodyBottom = RouteTopPin.bodyBottom(routes);
		int fillAlpha = Math.round(DisplayableGeoNode.POI_FILL_ALPHA * 255);
		canvas.save();
		canvas.clipPath(topOutline);
		topPaint.setStyle(Paint.Style.FILL);
		topPaint.setColor(DisplayableGeoNode.ROUTE_TOP_COLOR);
		topPaint.setAlpha(fillAlpha);
		// The head, then the rounded end and the tip.
		canvas.drawRect(0, 0, RouteTopPin.WIDTH, RouteTopPin.BODY_TOP, topPaint);
		canvas.drawRect(0, bodyBottom, RouteTopPin.WIDTH, RouteTopPin.height(routes), topPaint);
		for (int index = 0; index < cells; index++) {
			topPaint.setColor(index < routes
					? Globals.gradeToColorState(topGrades.get(index)).getDefaultColor()
					: DisplayableGeoNode.ROUTE_TOP_COLOR);
			topPaint.setAlpha(fillAlpha);
			canvas.drawRect(RouteTopPin.BODY_LEFT, RouteTopPin.cellTop(index, routes),
					RouteTopPin.BODY_RIGHT, RouteTopPin.cellTop(index + 1, routes), topPaint);
		}
		canvas.restore();

		topPaint.setColor(Color.BLACK);
		topPaint.setStyle(Paint.Style.STROKE);
		topPaint.setStrokeWidth(RouteTopPin.LINE_WIDTH);
		canvas.drawPath(topLines, topPaint);
		canvas.drawPath(topOutline, topPaint);
		if (topIcon != null) {
			// Its viewport is the square of the head.
			topIcon.setBounds(0, 0, Math.round(RouteTopPin.WIDTH),
					Math.round(2 * RouteTopPin.HEAD_CENTER_Y));
			topIcon.draw(canvas);
		}
		canvas.restore();
	}

	// The ring around the big circle of a crag's or area's pin: grey, so that every grade colour
	// stands out from it, cut by thin light lines in one slice for each grade, each filled in
	// the colour of its grade as far as it has routes, see GradePie, and closed by a thin black
	// line on its outside. The pin, drawn over it, gives it its inner edge and its two ends.
	private void drawPie(Canvas canvas) {
		if (!gradeHalo || piePaint == null || pieClip == null) {
			// Only crags and areas have one, and only while the user's settings show it.
			return;
		}
		canvas.save();
		canvas.clipOutPath(pieClip);
		// The ring, its slices and its lines are drawn whole, then shown as see-through as the
		// circles of the pin, all alike: drawn see-through one over the other, the ring would
		// show through its slices.
		canvas.saveLayerAlpha(centerX - PIE_OUTER_RADIUS, pieCenterY - PIE_OUTER_RADIUS,
				centerX + PIE_OUTER_RADIUS, pieCenterY + PIE_OUTER_RADIUS,
				Math.round(DisplayableGeoNode.POI_FILL_ALPHA * alpha));
		float width = PIE_OUTER_RADIUS - PIE_INNER_RADIUS;
		// The empty ring, its two ends going on under the second circle.
		piePaint.setColor(DisplayableGeoNode.GRADE_RING_COLOR);
		drawPieArc(canvas, PIE_INNER_RADIUS, PIE_OUTER_RADIUS,
				PIE_START_DEGREES - PIE_UNDERLAP_DEGREES,
				PIE_SWEEP_DEGREES + 2 * PIE_UNDERLAP_DEGREES);
		for (int index = 0; index < pieSlices.size(); index++) {
			GradePie.Slice slice = pieSlices.get(index);
			if (slice.fill() <= 0) {
				continue;
			}
			piePaint.setColor(Globals.gradeToColorState(slice.grade()).getDefaultColor());
			// The first and the last go on under the second circle, as the ring.
			float before = index == 0 ? PIE_UNDERLAP_DEGREES : 0;
			float after = index + 1 == pieSlices.size() ? PIE_UNDERLAP_DEGREES : 0;
			drawPieArc(canvas, PIE_INNER_RADIUS, PIE_INNER_RADIUS + slice.fill() * width,
					slice.startDegrees() - before, slice.sweepDegrees() + before + after);
		}
		// Between each slice and the one before.
		piePaint.setColor(DisplayableGeoNode.GRADE_RING_LINE_COLOR);
		piePaint.setStrokeWidth(PIE_LINE_WIDTH);
		for (int index = 1; index < pieSlices.size(); index++) {
			double angle = Math.toRadians(pieSlices.get(index).startDegrees());
			float directionX = (float) Math.cos(angle);
			float directionY = (float) Math.sin(angle);
			canvas.drawLine(centerX + directionX * PIE_INNER_RADIUS,
					pieCenterY + directionY * PIE_INNER_RADIUS,
					centerX + directionX * PIE_OUTER_RADIUS,
					pieCenterY + directionY * PIE_OUTER_RADIUS, piePaint);
		}
		canvas.restore();
		// The outer edge of the ring, as the outline of the pin.
		piePaint.setColor(Color.BLACK);
		piePaint.setAlpha(alpha);
		drawPieArc(canvas, PIE_EDGE_RADIUS - PIE_EDGE_WIDTH / 2,
				PIE_EDGE_RADIUS + PIE_EDGE_WIDTH / 2, PIE_START_DEGREES - PIE_UNDERLAP_DEGREES,
				PIE_SWEEP_DEGREES + 2 * PIE_UNDERLAP_DEGREES);
		canvas.restore();
	}

	// The piece of the ring between the two radii, over the angles, in the paint's colour.
	private void drawPieArc(Canvas canvas, float innerRadius, float outerRadius,
	                        float startDegrees, float sweepDegrees) {
		float radius = (innerRadius + outerRadius) / 2;
		pieOval.set(centerX - radius, pieCenterY - radius, centerX + radius,
				pieCenterY + radius);
		piePaint.setStrokeWidth(outerRadius - innerRadius);
		canvas.drawArc(pieOval, startDegrees, sweepDegrees, false, piePaint);
	}

	// Black on a white outline, as the text of the pin.
	private void drawLength(Canvas canvas) {
		if (lengthLabel == null) {
			return;
		}
		lengthPaint.setColor(Color.WHITE);
		lengthPaint.setAlpha(alpha);
		lengthPaint.setStyle(Paint.Style.STROKE);
		lengthPaint.setStrokeCap(Paint.Cap.ROUND);
		lengthPaint.setStrokeWidth(LENGTH_LINE_WIDTH + LENGTH_OUTLINE_STRENGTH);
		canvas.drawPath(lengthLines, lengthPaint);
		lengthPaint.setStyle(Paint.Style.FILL_AND_STROKE);
		lengthPaint.setStrokeWidth(LENGTH_OUTLINE_STRENGTH);
		canvas.drawPath(lengthArrows, lengthPaint);

		lengthPaint.setColor(Color.BLACK);
		lengthPaint.setAlpha(alpha);
		lengthPaint.setStyle(Paint.Style.STROKE);
		lengthPaint.setStrokeCap(Paint.Cap.BUTT);
		lengthPaint.setStrokeWidth(LENGTH_LINE_WIDTH);
		canvas.drawPath(lengthLines, lengthPaint);
		lengthPaint.setStyle(Paint.Style.FILL);
		canvas.drawPath(lengthArrows, lengthPaint);

		// Reading top to bottom, as the name along the body.
		canvas.save();
		canvas.translate(lengthLineX, (LENGTH_TOP + LENGTH_BOTTOM) / 2);
		canvas.rotate(90);
		lengthTextPaint.setStyle(Paint.Style.STROKE);
		lengthTextPaint.setStrokeWidth(LENGTH_OUTLINE_STRENGTH);
		lengthTextPaint.setColor(Color.WHITE);
		lengthTextPaint.setAlpha(alpha);
		canvas.drawText(lengthLabel, 0, lengthTextBaseline, lengthTextPaint);
		lengthTextPaint.setStyle(Paint.Style.FILL);
		lengthTextPaint.setColor(Color.BLACK);
		lengthTextPaint.setAlpha(alpha);
		canvas.drawText(lengthLabel, 0, lengthTextBaseline, lengthTextPaint);
		canvas.restore();
	}

	private void prepareForRender(boolean async) {
		if (async && refreshLock.tryAcquire()) {
			Constants.ASYNC_TASK_EXECUTOR.execute(backendRunnable);
		} else {
			backendRunnable.run();
		}
	}

	private void prepareForRender() {
		prepareBackground(parentRef.get(), poi);
		prepareTop();
		prepareLengthRender();
		preparePie();
		prepareGradeText();
		prepareNameText();
		prepareRouteCountText();
		prepareStyleRender();
	}

	// The paint, the outline, the lines closing the cells and the icon of the pin of a route
	// top, see drawTop. The outline is that of ic_poi_route, in dp, with the body as long as
	// the cells need: from the left of the body, under the head, down round its end to the
	// tip, up its right side, and over the head.
	private void prepareTop() {
		if (!routeTop) {
			return;
		}
		topPaint = new Paint();
		topPaint.setAntiAlias(true);
		topPaint.setStrokeJoin(Paint.Join.ROUND);

		int routes = topGrades.size();
		float bodyBottom = RouteTopPin.bodyBottom(routes);
		float endSweep = RouteTopPin.endSweepDegrees();
		RectF end = new RectF(RouteTopPin.BODY_LEFT, bodyBottom - RouteTopPin.END_RADIUS,
				RouteTopPin.BODY_RIGHT, bodyBottom + RouteTopPin.END_RADIUS);
		RectF head = new RectF(RouteTopPin.HEAD_CENTER_X - RouteTopPin.HEAD_RADIUS,
				RouteTopPin.HEAD_CENTER_Y - RouteTopPin.HEAD_RADIUS,
				RouteTopPin.HEAD_CENTER_X + RouteTopPin.HEAD_RADIUS,
				RouteTopPin.HEAD_CENTER_Y + RouteTopPin.HEAD_RADIUS);
		Path outline = new Path();
		outline.moveTo(RouteTopPin.BODY_LEFT, RouteTopPin.BODY_TOP);
		outline.lineTo(RouteTopPin.BODY_LEFT, bodyBottom);
		outline.arcTo(end, 180, -endSweep, false);
		outline.lineTo(RouteTopPin.TIP_LEFT, bodyBottom + RouteTopPin.TIP_SHOULDER);
		outline.lineTo(RouteTopPin.HEAD_CENTER_X, bodyBottom + RouteTopPin.TIP_POINT);
		outline.lineTo(RouteTopPin.TIP_RIGHT, bodyBottom + RouteTopPin.TIP_SHOULDER);
		outline.arcTo(end, endSweep, -endSweep, false);
		outline.lineTo(RouteTopPin.BODY_RIGHT, RouteTopPin.BODY_TOP);
		outline.arcTo(head, RouteTopPin.headStartDegrees(), RouteTopPin.headSweepDegrees(),
				false);
		outline.close();
		topOutline = outline;

		// Over each cell and under the last: across the body.
		Path lines = new Path();
		for (int index = 0; index <= RouteTopPin.cells(routes); index++) {
			float lineY = RouteTopPin.cellTop(index, routes);
			lines.moveTo(RouteTopPin.BODY_LEFT, lineY);
			lines.lineTo(RouteTopPin.BODY_RIGHT, lineY);
		}
		topLines = lines;

		AppCompatActivity parent = parentRef.get();
		Drawable icon = parent == null ? null : ResourcesCompat.getDrawable(
				parent.getResources(),
				pitchAnchor ? R.drawable.ic_pitch_anchor : R.drawable.ic_route_top, null);
		// Its own, as the pins are drawn from several threads.
		topIcon = icon == null ? null : icon.mutate();
	}

	private boolean isGroupIcon() {
		OsmEntity.EntityClimbingType nodeType = poi.getGeoNode().getNodeType();
		return nodeType == OsmEntity.EntityClimbingType.area || nodeType == OsmEntity.EntityClimbingType.crag;
	}

	// The baseline of the first line of a crag's or area's name: the name, from the top of its
	// capitals to the baseline of its last line, is half way between the bottom of the glyph and
	// the top of the route count, brackets included, so that it is as far from the one as from
	// the other. The count keeps its place without a count to show.
	private float getGroupNameBaseline() {
		Rect bounds = new Rect();
		nameTextPaint.getTextBounds("H", 0, 1, bounds);
		float capitalHeight = -bounds.top;
		// The count is written as the name, in the same size.
		nameTextPaint.getTextBounds("(", 0, 1, bounds);
		float countTop = GROUP_ROUTE_COUNT_BASELINE + bounds.top;
		float nameHeight = capitalHeight + (Math.max(nameSplit.size(), 1) - 1) * NAME_FONT_SIZE;
		return GROUP_GLYPH_BOTTOM + (countTop - GROUP_GLYPH_BOTTOM - nameHeight) / 2
				+ capitalHeight;
	}

	private float getNameBaseline(int line) {
		if (isGroupIcon()) {
			return groupNameBaseline + NAME_FONT_SIZE * line;
		}
		int topOffset = poi.getGeoNode().getNodeType() == OsmEntity.EntityClimbingType.artificial
				? ARTIFICIAL_NAME_TOP_OFFSET : NAME_TOP_OFFSET;
		return topOffset + NAME_FONT_SIZE * line + TEXT_PADDING * line;
	}

	// The second circle holds the style block of a crag's or area's pin.
	private float getSecondCircleCenterY() {
		return pinHeight * PIN_SECOND_CIRCLE_CENTER_Y / PIN_VIEWPORT_HEIGHT;
	}

	private float getStyleIconSize() {
		return isGroupIcon() ? GROUP_STYLE_ICON_SIZE : STYLE_ICON_SIZE;
	}

	// On the bottom right of the big circle, half way between its right and its bottom.
	private float getFilterBadgeCenterX() {
		return (float) (centerX + Math.sqrt(0.5) * pinWidth * PIN_BIG_CIRCLE_RADIUS_X
				/ PIN_VIEWPORT_WIDTH);
	}

	// At the bottom of the big circle, whatever the lines of the name.
	private float getRouteCountBaseline() {
		return GROUP_ROUTE_COUNT_BASELINE;
	}

	// The middle of the big circle.
	private float getBigCircleCenterY() {
		return pinHeight * PIN_BIG_CIRCLE_CENTER_Y / PIN_VIEWPORT_HEIGHT;
	}

	// How wide the route count may be, brackets included: the big circle at the bottom of the
	// count, where it is the narrowest, and no further than the filter badge next to it.
	private float getRouteCountWidth() {
		float radiusX = pinWidth * PIN_BIG_CIRCLE_RADIUS_X / PIN_VIEWPORT_WIDTH;
		// The brackets go under the baseline.
		float offsetY = (GROUP_ROUTE_COUNT_BASELINE + routeCountTextPaint.getFontMetrics().descent
				- getBigCircleCenterY())
				/ (pinHeight * PIN_BIG_CIRCLE_RADIUS_Y / PIN_VIEWPORT_HEIGHT);
		float halfWidth = (float) (radiusX * Math.sqrt(Math.max(0, 1 - offsetY * offsetY)))
				- GROUP_ROUTE_COUNT_PADDING;
		if (filterBadge) {
			halfWidth = Math.min(halfWidth,
					getFilterBadgeCenterX() - FILTER_BADGE_SIZE / 2 - centerX);
		}
		return 2 * Math.max(halfWidth, 0);
	}

	private void preparePie() {
		if (!gradeHalo) {
			return;
		}
		piePaint = new Paint();
		piePaint.setAntiAlias(true);
		piePaint.setStyle(Paint.Style.STROKE);
		piePaint.setStrokeCap(Paint.Cap.BUTT);
		pieCenterY = getBigCircleCenterY();
		// The ring stops under the outline of the second circle, half way across its outer half.
		float secondCenterY = getSecondCircleCenterY();
		float secondRadiusX = pinWidth * (PIN_SECOND_CIRCLE_RADIUS_X + 0.25f)
				/ PIN_VIEWPORT_WIDTH;
		float secondRadiusY = pinHeight * (PIN_SECOND_CIRCLE_RADIUS_Y + 0.25f)
				/ PIN_VIEWPORT_HEIGHT;
		pieClip = new Path();
		pieClip.addOval(new RectF(centerX - secondRadiusX, secondCenterY - secondRadiusY,
				centerX + secondRadiusX, secondCenterY + secondRadiusY), Path.Direction.CW);
		pieSlices = GradePie.slices(poi.getGeoNode().getPinGrades(), getGradeBands(),
				PIE_START_DEGREES, PIE_SWEEP_DEGREES, PIE_MIN_FILL);
	}

	// Worked out once: the grade table does not change.
	private static synchronized int[] getGradeBands() {
		if (gradeBands == null) {
			// Every grade a slice of its own; GradePie.bands would give one to each whole
			// grade instead.
			int[] bands = new int[GradeSystem.maxGrades];
			for (int grade = 0; grade < bands.length; grade++) {
				bands[grade] = grade;
			}
			gradeBands = bands;
		}
		return gradeBands;
	}

	private void prepareRouteCountText() {
		routeCountString = isGroupIcon() ? poi.getGeoNode().getKey(ClimbingTags.KEY_ROUTES) : "";
		if (routeCountString == null) {
			routeCountString = "";
		}
		filterBadge = !routeCountString.isEmpty() && poi.getGeoNode().routeCountFiltered;
		if (!routeCountString.isEmpty()) {
			// In brackets, which set it apart from the name above it.
			routeCountString = "(" + routeCountString + ")";
		}
		routeCountTextPaint = new TextPaint();
		routeCountTextPaint.setAntiAlias(true);
		routeCountTextPaint.setSubpixelText(true);
		routeCountTextPaint.setTextSize(ROUTE_COUNT_FONT_SIZE);
		routeCountTextPaint.setTextAlign(Paint.Align.CENTER);
		routeCountTextPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
		routeCountTextPaint.setAlpha(alpha);

		// Shrink long counts so they stay inside the big circle and off the filter badge.
		if (!routeCountString.isEmpty()) {
			float availableWidth = getRouteCountWidth();
			float textWidth = routeCountTextPaint.measureText(routeCountString);
			if (textWidth > availableWidth && textWidth > 0) {
				routeCountTextPaint.setTextSize(ROUTE_COUNT_FONT_SIZE * availableWidth / textWidth);
			}
		}
	}

	private void prepareLengthRender() {
		if (lengthLabel == null) {
			return;
		}
		lengthPaint = new Paint();
		lengthPaint.setAntiAlias(true);
		lengthPaint.setStrokeJoin(Paint.Join.ROUND);

		lengthTextPaint = new TextPaint();
		lengthTextPaint.setAntiAlias(true);
		lengthTextPaint.setSubpixelText(true);
		lengthTextPaint.setTypeface(Typeface.create(SLIM_FONT_FAMILY, Typeface.BOLD));
		lengthTextPaint.setTextSize(LENGTH_FONT_SIZE);
		lengthTextPaint.setTextAlign(Paint.Align.CENTER);
		lengthTextPaint.setLinearText(true);
		// Shrunk to fit between the arrows.
		float available = LENGTH_BOTTOM - LENGTH_TOP - 2 * (LENGTH_ARROW_LENGTH + LENGTH_TEXT_GAP);
		float textWidth = lengthTextPaint.measureText(lengthLabel);
		if (textWidth > available) {
			lengthTextPaint.setTextSize(LENGTH_FONT_SIZE * available / textWidth);
			textWidth = available;
		}
		// Centred on the line by the digits, whatever the separator.
		Rect digit = new Rect();
		lengthTextPaint.getTextBounds("0", 0, 1, digit);
		lengthTextBaseline = -digit.exactCenterY();

		float pinRight = IntrinsicWidth - lengthMargin;
		lengthLineX = pinRight + LENGTH_LINE_OFFSET;
		float extensionEnd = lengthLineX + LENGTH_EXTENSION_OVERSHOOT;
		float middle = (LENGTH_TOP + LENGTH_BOTTOM) / 2;
		lengthLines = new Path();
		lengthLines.moveTo(pinRight - LENGTH_TOP_EXTENSION_INSET, LENGTH_TOP);
		lengthLines.lineTo(extensionEnd, LENGTH_TOP);
		lengthLines.moveTo(pinRight - LENGTH_BOTTOM_EXTENSION_INSET, LENGTH_BOTTOM);
		lengthLines.lineTo(extensionEnd, LENGTH_BOTTOM);
		// From the arrows, which hold the ends of the line.
		lengthLines.moveTo(lengthLineX, LENGTH_TOP + LENGTH_ARROW_LENGTH);
		lengthLines.lineTo(lengthLineX, middle - textWidth / 2 - LENGTH_TEXT_GAP);
		lengthLines.moveTo(lengthLineX, middle + textWidth / 2 + LENGTH_TEXT_GAP);
		lengthLines.lineTo(lengthLineX, LENGTH_BOTTOM - LENGTH_ARROW_LENGTH);

		lengthArrows = new Path();
		addLengthArrow(lengthLineX, LENGTH_TOP, LENGTH_ARROW_LENGTH);
		addLengthArrow(lengthLineX, LENGTH_BOTTOM, -LENGTH_ARROW_LENGTH);
	}

	// Its tip on the extension line, and its base the given length below it, or above it.
	private void addLengthArrow(float x, float tipY, float length) {
		lengthArrows.moveTo(x, tipY);
		lengthArrows.lineTo(x - LENGTH_ARROW_HALF_WIDTH, tipY + length);
		lengthArrows.lineTo(x + LENGTH_ARROW_HALF_WIDTH, tipY + length);
		lengthArrows.close();
	}

	private void prepareStyleRender() {
		if ((poi.getGeoNode().getNodeType() != OsmEntity.EntityClimbingType.route && !isGroupIcon())
				|| routeTop) {
			return;
		}

		this.styleIconPaint = new Paint();
		this.styleIconPaint.setAntiAlias(true);
		this.styleIconPaint.setFilterBitmap(true);
		this.styleIconPaint.setDither(true);
		this.styleIconPaint.setAlpha(alpha);
		this.styleIconPaint.setTextAlign(Paint.Align.CENTER);

		styleIcon = ((BitmapDrawable) MarkerUtils.getStyleIcon(parentRef.get(),
				poi.geoNode.getPinStyles(), (int) getStyleIconSize())).getBitmap();
	}

	private void prepareBackground(AppCompatActivity parent, DisplayableGeoNode poi) {
		this.backgroundPaint = new Paint();
		this.backgroundPaint.setAntiAlias(true);
		this.backgroundPaint.setFilterBitmap(true);
		this.backgroundPaint.setDither(true);
		this.backgroundPaint.setAlpha(alpha);
		this.backgroundPaint.setTextAlign(Paint.Align.CENTER);

		this.gradeString = getGradeString();
		prepareBackgroundIcon(parent, poi);
	}

	// The tinted pin and the size it gives the drawable.
	private void prepareBackgroundIcon(AppCompatActivity parent, DisplayableGeoNode poi) {
		this.color = ColorStateList.valueOf(DisplayableGeoNode.POI_DEFAULT_COLOR).withAlpha(255);
		if (routeTop) {
			color = ColorStateList.valueOf(DisplayableGeoNode.ROUTE_TOP_COLOR).withAlpha(255);
		} else if (poi.geoNode.getNodeType() == OsmEntity.EntityClimbingType.route) {
			color = Globals.gradeToColorState(poi.geoNode.getLevelId(ClimbingTags.KEY_GRADE_TAG));
		} else if (poi.geoNode.getNodeType() == OsmEntity.EntityClimbingType.area
				|| poi.geoNode.getNodeType() == OsmEntity.EntityClimbingType.crag) {
			color = ColorStateList.valueOf(
					DisplayableGeoNode.getHullPinColor(poi.geoNode.getNodeType()));
		} else if (poi.geoNode.getNodeType() == OsmEntity.EntityClimbingType.artificial) {
			color = ColorStateList.valueOf(
					DisplayableGeoNode.getArtificialPinColor(poi.geoNode.getArtificialKind()));
		}

		if (routeTop) {
			// Drawn as it is, see drawTop: no bitmap, and the size RouteTopPin gives it.
			this.pinWidth = Globals.convertDpToPixel(RouteTopPin.WIDTH).intValue();
			this.pinHeight = (int) Math.round(
					Globals.dpToPixel(RouteTopPin.height(topGrades.size())));
			this.originalBitmap = null;
		} else {
			Drawable drawable = getBackgroundIcon(parent, poi, 1);
			this.pinWidth = drawable.getIntrinsicWidth();
			this.pinHeight = drawable.getIntrinsicHeight();
			this.originalBitmap = ((BitmapDrawable) drawable).getBitmap();
		}
		this.IntrinsicWidth = pinWidth + 2 * lengthMargin + 2 * ringMargin;
		this.IntrinsicHeight = pinHeight + ringTop;
		this.centerX = IntrinsicWidth / 2;
	}

	// The tinted pin in the colour prepareBackgroundIcon worked out, the given times its size.
	// A route top has none, see drawTop.
	private Drawable getBackgroundIcon(AppCompatActivity parent, DisplayableGeoNode poi,
	                                   float scale) {
		return slim
				? MarkerUtils.getSlimRouteIcon(parent, color, scale)
				: MarkerUtils.getPoiIcon(parent, poi.geoNode, color, scale);
	}

	private void prepareNameText() {
		this.nameTextPaint = new TextPaint();
		this.nameTextPaint.setStyle(Paint.Style.FILL);
		this.nameTextPaint.setAntiAlias(true);
		this.nameTextPaint.setSubpixelText(true);
		this.nameTextPaint.setAlpha(alpha);
		this.nameTextPaint.setTypeface(slim ? Typeface.create(SLIM_FONT_FAMILY, Typeface.BOLD)
				: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
		this.nameTextPaint.setLetterSpacing(-0.05f);
		this.nameTextPaint.setTextSize(NAME_FONT_SIZE);
		this.nameTextPaint.setTextAlign(slim ? Paint.Align.LEFT : Paint.Align.CENTER);
		this.nameTextPaint.setLinearText(true);

		// The route top marker leaves the name to the route bottom pin.
		String name = routeTop ? "" : poi.geoNode.getName();
		if (!routeTop && poi.getRouteNumber() > 0) {
			name = poi.getRouteNumber() + "." + name;
		}
		this.nameSplit = new ArrayList<>();
		if (slim) {
			// A single line along the body, cut short if need be.
			if (!name.isEmpty()) {
				nameSplit.add(TextUtils.ellipsize(name, nameTextPaint,
						SLIM_NAME_BOTTOM - SLIM_NAME_TOP, TextUtils.TruncateAt.END).toString());
			}
		} else if (isGroupIcon() && nameTextPaint.measureText(name)
				<= pinWidth - GROUP_NAME_SINGLE_MARGIN) {
			// A lone line sits where the big circle is widest.
			if (!name.isEmpty()) {
				nameSplit.add(name);
			}
		} else if (!name.isEmpty()) {
			int[] margins = isGroupIcon() ? GROUP_NAME_HORIZONTAL_MARGIN : NAME_HORIZONTAL_MARGIN;
			int breakPos = nameTextPaint.breakText(name, true, pinWidth - margins[0], null);
			if (breakPos < name.length()) {
				String line1 = name.substring(0, breakPos).trim();
				int spaceIndex = line1.lastIndexOf("-");
				if (spaceIndex != -1 && spaceIndex >= breakPos / 2 && spaceIndex != breakPos) {
					breakPos = spaceIndex + 1; //include the dash in the first line
					nameSplit.add(name.substring(0, breakPos).trim());
				} else {
					spaceIndex = line1.lastIndexOf(" ");
					if (spaceIndex != -1 && spaceIndex >= breakPos / 2) {
						breakPos = spaceIndex;
						nameSplit.add(name.substring(0, breakPos).trim());
					} else {
						breakPos = line1.length() - 1; //replace last character with a dash and move it on the next line
						nameSplit.add(line1.substring(0, breakPos) + "-");
					}
				}

				String line2 = name.substring(breakPos).trim();
				breakPos = nameTextPaint.breakText(line2, true, pinWidth - margins[1], null);
				if (breakPos < line2.length()) {
					nameSplit.add(line2.substring(0, Math.max(breakPos - 3, 0)).trim() + "...");
				} else {
					nameSplit.add(line2.substring(0, breakPos));
				}
			} else {
				nameSplit.add(name.substring(0, breakPos));
			}
		}
		if (isGroupIcon()) {
			groupNameBaseline = getGroupNameBaseline();
		}
		isRendererPrepared = true;
	}

	private void prepareGradeText() {
		Rect rect = new Rect();
		this.gradeTextPaint = new TextPaint();
		this.gradeTextPaint.setAntiAlias(true);
		this.gradeTextPaint.setSubpixelText(true);
		this.gradeTextPaint.setFakeBoldText(true);
		this.gradeTextPaint.setAlpha(alpha);
		this.gradeTextPaint.setTypeface(slim ? Typeface.create(SLIM_FONT_FAMILY, Typeface.BOLD)
				: Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
		this.gradeTextPaint.setLetterSpacing(-0.05f);
		float fontSize = GRADE_FONT_SIZE;
		this.gradeTextPaint.setTextSize(fontSize);
		this.gradeTextPaint.setTextAlign(Paint.Align.CENTER);
		this.gradeTextPaint.setLinearText(true);
		this.gradeTextPaint.getTextBounds(gradeString, 0, gradeString.length(), rect);
		float maxWidth = slim ? SLIM_GRADE_MAX_WIDTH : pinWidth - GRADE_HORIZONTAL_MARGIN;
		float sizeW = Math.round(maxWidth) * fontSize / (float) (rect.width());
		this.gradeTextPaint.setTextSize(Math.min(sizeW, fontSize));

		if (slim) {
			// Centred on the drawn grade rather than on the font metrics, so that it sits in the
			// middle of the head whatever its size.
			this.gradeTextPaint.getTextBounds(gradeString, 0, gradeString.length(), rect);
			this.gradeBaseline = SLIM_HEAD_CENTER_Y - rect.exactCenterY();
		} else {
			this.gradeBaseline = GRADE_TOP_OFFSET;
		}
	}

	private String getGradeString() {
		if (routeTop) {
			// Its cells tell the grades of its routes.
			return "";
		}
		if (poi.geoNode.getNodeType() == OsmEntity.EntityClimbingType.others) {
			return MarkerUtils.UNKNOWN_TYPE;
		} else if (poi.geoNode.getNodeType() == OsmEntity.EntityClimbingType.route) {
			return GradeSystem.fromString(Configs.instance(parentRef).getString(Configs.ConfigKey.usedGradeSystem)).getGrade(poi.geoNode.getLevelId(ClimbingTags.KEY_GRADE_TAG));
		}

		return "";
	}

	@Override
	public int getIntrinsicWidth() {
		return IntrinsicWidth;
	}

	@Override
	public int getIntrinsicHeight() {
		return IntrinsicHeight;
	}

	@Override
	public void setAlpha(int i) {
		this.alpha = i;
	}

	@Override
	public void setColorFilter(@Nullable ColorFilter colorFilter) {
		this.colorFilter = colorFilter;
	}

	@Override
	public int getOpacity() {
		return PixelFormat.TRANSLUCENT;
	}

	public Drawable getDrawable() {
		if (!isRendererPrepared) {
			prepareForRender(false);
		}
		Bitmap newBitmap = Bitmap.createBitmap(getIntrinsicWidth(), getIntrinsicHeight(), Bitmap.Config.ARGB_8888);
		Canvas canvas = new Canvas(newBitmap);
		renderDrawable(canvas, 0, 0, 1);
		return new BitmapDrawable(parentRef.get().getResources(), newBitmap);
	}

	/**
	 * The pin in a bitmap the given times its size, for a view that shows it that big: the texts
	 * and lines are drawn at that size, and the pin and its style icon are taken from their vectors
	 * at that size, so that it is the pin of getDrawable() made bigger without being stretched.
	 * Its intrinsic size is the bitmap's, the given times getDrawable()'s.
	 */
	public Drawable getDrawable(float scale) {
		if (scale == 1) {
			return getDrawable();
		}
		if (!isRendererPrepared) {
			prepareForRender(false);
		}
		AppCompatActivity parent = parentRef.get();
		// A route top is drawn as it is, at any size, see drawTop.
		Bitmap background = routeTop ? null
				: ((BitmapDrawable) getBackgroundIcon(parent, poi, scale)).getBitmap();
		Bitmap styleBitmap = styleIcon == null ? null : ((BitmapDrawable) MarkerUtils.getStyleIcon(
				parent, poi.geoNode.getPinStyles(), (int) getStyleIconSize(), scale)).getBitmap();

		Bitmap newBitmap = Bitmap.createBitmap(IconScale.px(getIntrinsicWidth(), scale),
				IconScale.px(getIntrinsicHeight(), scale), Bitmap.Config.ARGB_8888);
		Canvas canvas = new Canvas(newBitmap);
		// Every position and size is worked out at 1, so the pin keeps its proportions.
		canvas.scale(scale, scale);
		renderDrawable(canvas, 0, 0, 1, background, styleBitmap);
		// Only once drawn, as the canvas scales what it draws by the bitmap's density: at the
		// resources' density the drawable's size is the bitmap's in pixels.
		newBitmap.setDensity(parent.getResources().getDisplayMetrics().densityDpi);
		return new BitmapDrawable(parent.getResources(), newBitmap);
	}
}
