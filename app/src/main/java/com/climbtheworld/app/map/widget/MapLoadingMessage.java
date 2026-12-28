package com.climbtheworld.app.map.widget;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import com.climbtheworld.app.R;

import org.maplibre.android.maps.MapView;

/**
 * Tells, in the middle of a map, that it is loading, while it has no style to draw yet and so
 * stays blank. That takes seconds for the first map after the app starts, as MapLibre reads its
 * whole tile cache first, see MapLibreMapWidget.applyCacheSize, and for a style that is not in
 * the cache over a slow network. A map that opens at once, as most do, shows no message.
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
	private final Handler handler = new Handler(Looper.getMainLooper());
	private final MapView mapView;
	private final Runnable show = this::show;
	// Made the first time it shows.
	private TextView message;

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
		if (message != null) {
			message.setVisibility(View.GONE);
		}
	}

	private void show() {
		if (message == null) {
			message = create();
			// Added last, so above the map and MapLibre's own views.
			mapView.addView(message, new FrameLayout.LayoutParams(
					ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
					Gravity.CENTER));
		}
		message.setVisibility(View.VISIBLE);
	}

	// In the style of the count badge, shape_count_badge.
	private TextView create() {
		float density = mapView.getResources().getDisplayMetrics().density;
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
}
