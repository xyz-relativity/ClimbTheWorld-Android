package com.climbtheworld.app.utils;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.drawable.AnimatedVectorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.net.ConnectivityManager;
import android.util.DisplayMetrics;
import android.util.SparseIntArray;
import android.view.LayoutInflater;
import android.view.Surface;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.RelativeLayout;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.res.ResourcesCompat;
import androidx.vectordrawable.graphics.drawable.AnimatedVectorDrawableCompat;

import com.climbtheworld.app.R;
import com.climbtheworld.app.augmentedreality.AugmentedRealityUtils;
import com.climbtheworld.app.configs.Configs;
import com.climbtheworld.app.converter.tools.GradeSystem;
import com.climbtheworld.app.sensors.camera.VirtualCamera;
import com.climbtheworld.app.storage.database.AppDatabase;
import com.climbtheworld.app.storage.edit.OsmEditStore;
import com.climbtheworld.app.storage.services.DownloadProgressListener;
import com.climbtheworld.app.storage.services.DownloadService;
import com.climbtheworld.app.utils.constants.Constants;
import com.climbtheworld.app.utils.views.dialogs.DialogBuilder;
import com.google.android.material.bottomnavigation.BottomNavigationItemView;
import com.google.android.material.bottomnavigation.BottomNavigationMenuView;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import needle.UiRelatedTask;

/**
 * Created by xyz on 1/19/18.
 */

public class Globals {
	public static boolean showDownloadPopup = true;
	/**
	 * Refreshes a resumed screen's notifications when a download ends, see onResume. One per
	 * screen, as two can be resumed at once in split screen: a single field would lose the first
	 * one's listener, and with it the screen, to the download service's static list.
	 */
	private static final Map<AppCompatActivity, DownloadProgressListener> downloadListeners =
			new HashMap<>();

	private Globals() {
		//hide constructor
	}

	private static final SparseIntArray ORIENTATIONS = new SparseIntArray();

	static {
		ORIENTATIONS.append(Surface.ROTATION_0, 0);
		ORIENTATIONS.append(Surface.ROTATION_90, -90);
		ORIENTATIONS.append(Surface.ROTATION_180, 180);
		ORIENTATIONS.append(Surface.ROTATION_270, 90);
	}

	public static int orientationToAngle(int rotation) {
		return ORIENTATIONS.get(rotation);
	}

	// Made up until the first position, see VirtualCamera.isRealPosition: the same as the defaults
	// of Configs.ConfigKey.virtualCameraDegLat and virtualCameraDegLon, which cannot be read here,
	// as ConfigKey itself needs this class to load, through UIConstants.
	// The elevation stays unknown (0) until a location with a sea level altitude arrives.
	public static VirtualCamera virtualCamera = new VirtualCamera(
			45.35384f, 24.63507f,
			0f);
	public static Vector2d rotateCameraPreviewSize = new Vector2d(0, 0);
	public static String versionName = "";

	public static ColorStateList gradeToColorState(int gradeID) {
		return gradeToColorState(gradeID, 255);
	}

	public static ColorStateList gradeToColorState(int gradeID, int alpha) {
		float remapGradeScale = (float) AugmentedRealityUtils.remapScale(0f,
				GradeSystem.maxGrades,
				1f,
				0f,
				gradeID);

		return getColorGradient(remapGradeScale).withAlpha(alpha);
	}

	public static ColorStateList getColorGradient(float gradient) {
		return ColorStateList.valueOf(android.graphics.Color.HSVToColor(new float[]{gradient * 120f, 1f, 1f}));
	}

	/**
	 * Whether data would go over a metered network, such as mobile data or a phone's hotspot.
	 * Without any network it is not, so a download fails with a connection error instead.
	 */
	public static boolean isOnMeteredNetwork(Context context) {
		ConnectivityManager connectivity = context.getSystemService(ConnectivityManager.class);
		return connectivity.getActiveNetwork() != null && connectivity.isActiveNetworkMetered();
	}

	public static boolean allowDataDownload(Context parent) {
		return (Configs.instance(parent).getBoolean(Configs.ConfigKey.useMobileDataForRoutes) || !isOnMeteredNetwork(parent));
	}

	/**
	 * Whether map tiles may be downloaded now, the terrain's included: not over a metered network
	 * unless the user allows it. Safe off the main thread.
	 */
	public static boolean allowMapDownload(Context context) {
		return (Configs.instance(context).getBoolean(Configs.ConfigKey.useMobileDataForMap) || !isOnMeteredNetwork(context));
	}

	public static void onResume(final AppCompatActivity parent) {
		if (Configs.instance(parent).getBoolean(Configs.ConfigKey.keepScreenOn)) {
			parent.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
		}
		virtualCamera.onResume(parent);
		showNotifications(parent);
		// A download can finish while the screen stays in front, as under the download popup,
		// which does not pause it.
		if (downloadListeners.containsKey(parent)) {
			return;
		}
		DownloadProgressListener downloadListener = new DownloadProgressListener() {
			@Override
			public void onProgressChanged(String eventOwner, int progressEvent) {
				if (progressEvent == DownloadProgressListener.STATUS_DONE) {
					showNotifications(parent);
				}
			}

			@Override
			public void onProgressRestored(String eventOwner, int progressEvent) {
			}
		};
		downloadListeners.put(parent, downloadListener);
		DownloadService.addListener(downloadListener);
	}

	public static void onPause(final AppCompatActivity parent) {
		parent.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
		virtualCamera.onPause(parent);
		DownloadProgressListener downloadListener = downloadListeners.remove(parent);
		if (downloadListener != null) {
			DownloadService.removeListener(downloadListener);
		}
	}

	public static void showNotifications(final AppCompatActivity parent) {
		Constants.DB_EXECUTOR.execute(new UiRelatedTask() {

			boolean uploadNotification;
			boolean downloadNotification;

			@Override
			protected Object doWork() {
				AppDatabase appDb = AppDatabase.getInstance(parent);
				uploadNotification = new OsmEditStore(parent).hasChanges();
				downloadNotification = appDb.downloadedCountryDao().countAll() == 0;
				return null;
			}

			@Override
			protected void thenDoUiRelatedWork(Object o) {
				ColorStateList infoLevel = null;
				Configs configs = Configs.instance(parent);
				if (downloadNotification) {
					infoLevel = ColorStateList.valueOf(parent.getResources().getColor(android.R.color.holo_green_light));

					// Only on the screens that show the notification mark: the home, the tools,
					// the map and the A.R. view. Not over an editor, whose Save a download started
					// from the popup would refuse, nor the downloads screen itself. Skipped, it
					// stays due, for the next of those screens to resume.
					boolean showsNotificationMark =
							parent.findViewById(R.id.icon_notification) != null
							|| parent.findViewById(R.id.toolsButton) != null;
					if (showDownloadPopup && showsNotificationMark
							&& !configs.getBoolean(Configs.ConfigKey.isFirstRun)
							&& configs.getBoolean(Configs.ConfigKey.showDownloadClimbingData)) {
						DialogBuilder.buildDownloadRegionAlert(parent).show();
						showDownloadPopup = false;
					}
				}

				if (uploadNotification) {
					infoLevel = ColorStateList.valueOf(parent.getResources().getColor(android.R.color.holo_orange_dark));
				}

				//update icon on view (main activity and tools activity)
				if (parent.findViewById(R.id.icon_notification) != null) {
					if (infoLevel != null) {
						parent.findViewById(R.id.icon_notification).setVisibility(View.VISIBLE);
						((ImageView) parent.findViewById(R.id.icon_notification).findViewById(R.id.notificationIcon)).setImageTintList(infoLevel);

						Drawable d = ((ImageView) parent.findViewById(R.id.icon_notification).findViewById(R.id.notificationIcon)).getDrawable();
						animate(d, true);
					} else {
						parent.findViewById(R.id.icon_notification).setVisibility(View.GONE);
						Drawable d = ((ImageView) parent.findViewById(R.id.icon_notification).findViewById(R.id.notificationIcon)).getDrawable();
						animate(d, false);
					}
				}

				//update navigation bar.
				if (parent.findViewById(R.id.convertersNavigationBar) != null) {
					if (uploadNotification) {
						updateNavNotif(parent, 2, ColorStateList.valueOf(parent.getResources().getColor(android.R.color.holo_orange_dark)));
					} else {
						updateNavNotif(parent, 2, null);
					}
					if (downloadNotification) {
						updateNavNotif(parent, 1, ColorStateList.valueOf(parent.getResources().getColor(android.R.color.holo_green_light)));
					} else {
						updateNavNotif(parent, 1, null);
					}
				}

				//update float action
				if (parent.findViewById(R.id.toolsButton) != null) {
					LayerDrawable icon = (LayerDrawable) ResourcesCompat.getDrawable(parent.getResources(), R.drawable.ic_tools_floting_action_checkable, null);
					// Keep alpha/tint changes local to this icon instead of the shared ConstantState.
					icon.mutate();
					Drawable subIcon = icon.findDrawableByLayerId(R.id.icon_notification);
					if (infoLevel != null) {
						subIcon.setAlpha(255);
						subIcon.setTintList(infoLevel);

						animate(subIcon, true);
					} else {
						icon.findDrawableByLayerId(R.id.icon_notification).setAlpha(0);
						animate(subIcon, false);
					}
					((FloatingActionButton) parent.findViewById(R.id.toolsButton)).setImageDrawable(icon);
				}
			}
		});
	}

	private static void animate(Drawable icon, boolean start) {
		if (start) {
			if (icon instanceof AnimatedVectorDrawable) {
				((AnimatedVectorDrawable) icon).start();
			} else if (icon instanceof AnimatedVectorDrawableCompat) {
				((AnimatedVectorDrawableCompat) icon).start();
			}
		} else {
			if (icon instanceof AnimatedVectorDrawable) {
				((AnimatedVectorDrawable) icon).stop();
			} else if (icon instanceof AnimatedVectorDrawableCompat) {
				((AnimatedVectorDrawableCompat) icon).stop();
			}
		}
	}

	private static void updateNavNotif(final AppCompatActivity parent, int itemId, ColorStateList notificationIconColor) {
		BottomNavigationMenuView bottomNavigationMenuView =
				(BottomNavigationMenuView) ((BottomNavigationView) parent.findViewById(R.id.convertersNavigationBar)).getChildAt(0);

		BottomNavigationItemView itemView = (BottomNavigationItemView) bottomNavigationMenuView.getChildAt(itemId);

		if (notificationIconColor != null) {
			if (!(itemView.getChildAt(itemView.getChildCount() - 1) instanceof RelativeLayout)) {
				View badge = LayoutInflater.from(parent)
						.inflate(R.layout.icon_notification, bottomNavigationMenuView, false);

				int size = Globals.convertDpToPixel(24).intValue();

				ImageView img = badge.findViewById(R.id.notificationIcon);
				img.getLayoutParams().width = size;
				img.getLayoutParams().height = size;
				img.setImageTintList(notificationIconColor);

				Drawable d = img.getDrawable();
				animate(d, true);

				size = Globals.convertDpToPixel(10).intValue();

				badge.setPadding(size, 0, size, 0);

				itemView.addView(badge);
			}
		} else {
			if (itemView.getChildAt(itemView.getChildCount() - 1) instanceof RelativeLayout) {
				itemView.removeViewAt(itemView.getChildCount() - 1);
			}

			itemView = (BottomNavigationItemView) bottomNavigationMenuView.getChildAt(1);
			if (itemView.getChildAt(itemView.getChildCount() - 1) instanceof RelativeLayout) {
				itemView.removeViewAt(itemView.getChildCount() - 1);
			}
		}

		bottomNavigationMenuView.invalidate();
	}

	/**
	 * This method converts dp unit to equivalent pixels, depending on device density.
	 *
	 * @param dp A value in dp (density independent pixels) unit. Which we need to convert into pixels
	 * @return A float value to represent px equivalent to dp depending on device density
	 */
	public static Double convertDpToPixel(double dp) {
		return dpToPixel(dp);
	}

	/**
	 * convertDpToPixel as a plain double, for what converts on every frame: it makes no Double
	 * to collect.
	 */
	public static double dpToPixel(double dp) {
		return dp * ((double)Resources.getSystem().getDisplayMetrics().densityDpi / DisplayMetrics.DENSITY_DEFAULT);
	}

	/**
	 * This method converts device specific pixels to density independent pixels.
	 *
	 * @param px A value in px (pixels) unit. Which we need to convert into db
	 * @return A float value to represent dp equivalent to px value
	 */
	public static Double convertPixelsToDp(double px) {
		return px / ((float) Resources.getSystem().getDisplayMetrics().densityDpi / DisplayMetrics.DENSITY_DEFAULT);
	}

	public static String getDistanceString(String distance) {
		try {
			return getDistanceString(Double.parseDouble(distance));
		} catch (NumberFormatException e) {
			return distance;
		}
	}

	public static String getDistanceString(String distance, String displayUnits) {
		try {
			return getDistanceString(Double.parseDouble(distance), displayUnits);
		} catch (NumberFormatException e) {
			return distance;
		}
	}

	public static String getDistanceString(double distance, String displayUnits) {
		return String.format(Locale.getDefault(), "%.2f %s", distance, displayUnits);
	}

	public static String getDistanceString(double distance) {
		String displayDistUnits;
		if (distance > 1000) {
			displayDistUnits = "km";
			distance = distance / 1000;
		} else {
			displayDistUnits = "m";
		}

		return getDistanceString(distance, displayDistUnits);
	}

	public static Double reMap(double x, double inMin, double inMax, double outMin, double outMax) {
		return (x - inMin) * (outMax - outMin) / (inMax - inMin) + outMin;
	}

	public static boolean isEmptyOrWhitespace(String string) {
		return string == null || string.trim().isEmpty();
	}
}
