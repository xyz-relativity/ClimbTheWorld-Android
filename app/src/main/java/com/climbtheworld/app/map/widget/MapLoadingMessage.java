package com.climbtheworld.app.map.widget;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.climbtheworld.app.R;

import org.maplibre.android.maps.MapView;

/**
 * Tells, in the middle of a map, that it is loading, while it has no style to draw yet and so
 * stays blank. That takes seconds for the first map after the app starts, should MapLibre still
 * be reading its whole tile cache, see MapLibreMapWidget.applyCacheSize, and for a style that is
 * not in the cache over a slow network. A map that opens at once, as most do, shows no message.
 * <p>
 * The message is drawn as the foreground of the map view, not as a view in it: until its first
 * style has loaded and drawn, MapLibre covers the map view and all the views in it with a plain
 * colour as its foreground (MapLibreMapOptions.foregroundLoadColor), which it takes away itself.
 * The message is drawn over that cover, and goes with it.
 * <p>
 * Only to be used from the main thread.
 */
final class MapLoadingMessage {
	// How long a map may stay blank before it says so.
	private static final long DELAY_MS = 500;
	private static final int BACKGROUND_COLOR = 0xcc000000;
	private static final float TEXT_SIZE_SP = 14;
	private static final float PADDING_HORIZONTAL_DP = 14;
	private static final float PADDING_VERTICAL_DP = 8;
	private static final float CORNER_RADIUS_DP = 18;
	private static final float OUTLINE_WIDTH_DP = 1;
	// Kept free between the message and the sides of a map too narrow for its text on one line.
	private static final float MARGIN_DP = 8;
	private final Handler handler = new Handler(Looper.getMainLooper());
	private final MapView mapView;
	private final Runnable show = this::show;
	// The foreground of the map view while the message shows, null otherwise.
	private Foreground shown;

	MapLoadingMessage(MapView mapView) {
		this.mapView = mapView;
	}

	/**
	 * The map starts loading its style: shows the message should it still be loading a moment
	 * from now, until {@link #hide} is called.
	 */
	void showSoon() {
		handler.removeCallbacks(show);
		handler.postDelayed(show, DELAY_MS);
	}

	/**
	 * The map has its style, or is gone.
	 */
	void hide() {
		handler.removeCallbacks(show);
		if (shown == null) {
			return;
		}
		// Unless MapLibre took its cover away meanwhile, and the message with it.
		if (mapView.getForeground() == shown) {
			mapView.setForeground(shown.under);
		}
		shown = null;
	}

	private void show() {
		if (shown != null) {
			return;
		}
		float density = mapView.getResources().getDisplayMetrics().density;
		shown = new Foreground(mapView.getForeground(), create(density),
				Math.round(MARGIN_DP * density));
		mapView.setForeground(shown);
	}

	// In the style of the count badge, shape_count_badge.
	private TextView create(float density) {
		GradientDrawable background = new GradientDrawable();
		background.setColor(BACKGROUND_COLOR);
		background.setCornerRadius(CORNER_RADIUS_DP * density);
		background.setStroke(Math.round(OUTLINE_WIDTH_DP * density), Color.WHITE);
		TextView text = new TextView(mapView.getContext());
		text.setText(R.string.map_loading);
		text.setTextColor(Color.WHITE);
		text.setTextSize(TEXT_SIZE_SP);
		text.setGravity(Gravity.CENTER);
		text.setBackground(background);
		int horizontal = Math.round(PADDING_HORIZONTAL_DP * density);
		int vertical = Math.round(PADDING_VERTICAL_DP * density);
		text.setPadding(horizontal, vertical, horizontal, vertical);
		return text;
	}

	/**
	 * The message in the middle of the map view, over what covered the map view before, if
	 * anything. The message is a view that is in no layout, laid out and drawn here.
	 */
	private static final class Foreground extends Drawable {
		// MapLibre's cover, or null once it is gone.
		@Nullable
		final Drawable under;
		private final TextView message;
		private final int margin;

		Foreground(@Nullable Drawable under, TextView message, int margin) {
			this.under = under;
			this.message = message;
			this.margin = margin;
		}

		@Override
		protected void onBoundsChange(@NonNull Rect bounds) {
			if (under != null) {
				under.setBounds(bounds);
			}
			message.measure(atMost(bounds.width() - 2 * margin),
					atMost(bounds.height() - 2 * margin));
			message.layout(0, 0, message.getMeasuredWidth(), message.getMeasuredHeight());
		}

		private static int atMost(int size) {
			return View.MeasureSpec.makeMeasureSpec(Math.max(0, size), View.MeasureSpec.AT_MOST);
		}

		@Override
		public void draw(@NonNull Canvas canvas) {
			if (under != null) {
				under.draw(canvas);
			}
			Rect bounds = getBounds();
			canvas.save();
			canvas.translate(bounds.left + (bounds.width() - message.getWidth()) / 2f,
					bounds.top + (bounds.height() - message.getHeight()) / 2f);
			message.draw(canvas);
			canvas.restore();
		}

		@Override
		public void setAlpha(int alpha) {
			// Always drawn as it is.
		}

		@Override
		public void setColorFilter(@Nullable ColorFilter colorFilter) {
			// Always drawn as it is.
		}

		@Override
		public int getOpacity() {
			return PixelFormat.TRANSLUCENT;
		}
	}
}
