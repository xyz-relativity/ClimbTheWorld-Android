package com.climbtheworld.app.map.widget;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

import androidx.annotation.NonNull;

import com.climbtheworld.app.configs.Configs;

import org.maplibre.android.MapLibre;
import org.maplibre.android.offline.OfflineManager;
import org.maplibre.android.storage.FileSource;

import java.io.File;

/**
 * Gives MapLibre's tile cache, which all the maps share, the size of the settings,
 * Configs.ConfigKey.mapCacheSizeMb: once the first map of the app has opened, and as the user
 * leaves the settings after changing it. A smaller size drops the tiles seen the longest ago at
 * once.
 * <p>
 * MapLibre only keeps the size while the app runs, and allows the cache 50 MB until told, so it
 * is told again each time the app starts. The first time, it works out how much the cache
 * holds by reading the whole cache file (maplibre-native 13.8,
 * OfflineDatabase::initAmbientCacheSize), which takes seconds for a cache of hundreds of
 * megabytes, on the one thread that also reads the style and the tiles from the cache. Told
 * before the first map opened, as MapLibre's documentation asks, that map stayed blank
 * meanwhile, whatever of it was cached.
 * <p>
 * So the first map opens from the cache first, see {@link #onMapCreated}: MapLibre is told the
 * size a moment after its style loaded, behind what the map asked the cache for by then. Until
 * it is told, MapLibre is kept off the network, see {@link #holdsDownloads}: a tile downloaded
 * before would be stored under the 50 MB, dropping the rest of the cache.
 * <p>
 * Only to be used from the main thread.
 */
final class MapCacheLimit {
	private static final String TAG = MapCacheLimit.class.getSimpleName();
	// MapLibre's cache file, in FileSource.getResourcesCachePath. The name is not part of
	// MapLibre's API: should it change, the file reads as empty, and the size is set before the
	// first map opens, as it was.
	private static final String CACHE_FILE = "mbgl-offline.db";
	// A cache file up to this size is read in no time, so the first map does not wait to
	// download for it: one of a new install, or just cleared.
	private static final long QUICK_CACHE_BYTES = 50L * 1024 * 1024;
	// How long after its style loaded the first map has to ask the cache for what it shows:
	// its tiles, and the glyphs and icons they need.
	private static final long AFTER_STYLE_MS = 1000;
	// How long the first map has to load its style, which only a style no longer in the cache
	// takes: it needs the network.
	private static final long AT_THE_LATEST_MS = 3000;
	private static final Handler handler = new Handler(Looper.getMainLooper());
	// The size MapLibre's tile cache was last given, in megabytes, 0 before the first.
	private static int appliedSizeMb;
	// Sets the size and lets MapLibre download again, while the first map opens from the cache;
	// null before and after.
	private static Runnable pending;
	// Whether a style loaded since, see onStyleLoaded.
	private static boolean styleLoaded;

	private MapCacheLimit() {
		//hide constructor.
	}

	/**
	 * A map is being made, before it asks for anything. The first of the app with a cache worth
	 * the wait opens from the cache, and has the size set once its style loaded, see
	 * {@link #onStyleLoaded}, or after AT_THE_LATEST_MS; MapDataConnection.apply is to be called
	 * after this.
	 */
	static void onMapCreated(Context context) {
		if (appliedSizeMb != 0 || pending != null) {
			return;
		}
		Context application = context.getApplicationContext();
		MapLibre.getInstance(application);
		File cache = new File(FileSource.getResourcesCachePath(application), CACHE_FILE);
		if (cache.length() <= QUICK_CACHE_BYTES) {
			apply(application);
			return;
		}
		pending = () -> {
			pending = null;
			// In this order: the size is set before anything downloaded from here on is
			// stored, as MapLibre's cache does one thing after the other.
			apply(application);
			MapDataConnection.apply(application);
		};
		handler.postDelayed(pending, AT_THE_LATEST_MS);
	}

	/**
	 * A map loaded its style. The first to, while the size waits to be set, has AFTER_STYLE_MS
	 * left to ask the cache for what it shows.
	 */
	static void onStyleLoaded() {
		if (pending == null || styleLoaded) {
			return;
		}
		styleLoaded = true;
		handler.removeCallbacks(pending);
		handler.postDelayed(pending, AFTER_STYLE_MS);
	}

	/**
	 * @return whether MapLibre is to stay off the network, as its cache has yet to be given
	 * its size, see MapDataConnection.apply
	 */
	static boolean holdsDownloads() {
		return pending != null;
	}

	/**
	 * Gives the cache the size of the settings now, unless it has it.
	 */
	static void apply(Context context) {
		if (pending != null) {
			// The settings were left while the first map opens: no longer waiting for it.
			Runnable setNow = pending;
			handler.removeCallbacks(setNow);
			setNow.run();
			return;
		}
		final int sizeMb = Configs.instance(context).getInt(Configs.ConfigKey.mapCacheSizeMb);
		if (sizeMb == appliedSizeMb) {
			return;
		}
		Context application = context.getApplicationContext();
		MapLibre.getInstance(application);
		final long started = SystemClock.elapsedRealtime();
		OfflineManager.getInstance(application).setMaximumAmbientCacheSize(
				MapCacheSize.bytes(sizeMb), new OfflineManager.FileSourceCallback() {
					@Override
					public void onSuccess() {
						// The first time of a run, how long MapLibre took to read the cache
						// file, during which it reads nothing else from the cache.
						Log.i(TAG, "Cache size of " + sizeMb + " MB set in "
								+ (SystemClock.elapsedRealtime() - started) + " ms");
					}

					@Override
					public void onError(@NonNull String message) {
						Log.w(TAG, "Cache size of " + sizeMb + " MB not set: " + message);
					}
				});
		appliedSizeMb = sizeMb;
	}
}
