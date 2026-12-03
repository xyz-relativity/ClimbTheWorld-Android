package com.climbtheworld.app.map.widget;

/**
 * The sizes MapLibre's tile cache may take, which the slider of the settings steps through, see
 * Configs.ConfigKey.mapCacheSizeMb and MapLibreMapWidget.applyCacheSize. The cache keeps the map
 * tiles and the terrain seen, so the maps show them again without the internet. Once it is full,
 * MapLibre drops the tiles seen the longest ago.
 */
public final class MapCacheSize {
	public static final int MB_PER_GB = 1024;
	// In megabytes of 1024 * 1024 bytes. A multiple of MB_PER_GB reads in gigabytes.
	private static final int[] STEPS_MB = {100, 250, 500, MB_PER_GB, 2 * MB_PER_GB,
			3 * MB_PER_GB, 4 * MB_PER_GB, 6 * MB_PER_GB, 8 * MB_PER_GB, 10 * MB_PER_GB};
	public static final int MIN_MB = STEPS_MB[0];
	public static final int MAX_MB = STEPS_MB[STEPS_MB.length - 1];
	// It was 300 MB before the setting.
	public static final int DEFAULT_MB = MB_PER_GB;

	private MapCacheSize() {
		//hide constructor.
	}

	/** @return the highest step of the slider, the lowest being 0 */
	public static int maxStep() {
		return STEPS_MB.length - 1;
	}

	/** @return the size at the given step of the slider, in megabytes */
	public static int sizeAt(int step) {
		return STEPS_MB[Math.max(0, Math.min(maxStep(), step))];
	}

	/** @return the step of the slider closest to the given size in megabytes */
	public static int stepOf(int sizeMb) {
		int closest = 0;
		for (int step = 1; step < STEPS_MB.length; step++) {
			if (Math.abs(STEPS_MB[step] - sizeMb) < Math.abs(STEPS_MB[closest] - sizeMb)) {
				closest = step;
			}
		}
		return closest;
	}

	public static long bytes(int sizeMb) {
		return sizeMb * 1024L * 1024L;
	}

	/** @return whether the size reads in whole gigabytes rather than megabytes */
	public static boolean inGigabytes(int sizeMb) {
		return sizeMb >= MB_PER_GB && sizeMb % MB_PER_GB == 0;
	}
}
