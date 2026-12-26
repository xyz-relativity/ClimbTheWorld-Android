package com.climbtheworld.app.map.terrain;

import com.climbtheworld.app.storage.TerrainElevation;
import com.climbtheworld.app.utils.GeoUtils;

/**
 * The slope of the ground at each pixel of a terrain tile, by Horn's method: from the elevations
 * of the eight pixels around it. It also has those of the first column and the first row of the
 * tiles to the east and to the south, so that an outline traced between the pixels goes on from
 * one tile to the next: {@link #SIZE} pixels a side. It is worked out once, from arrays that do
 * not change, so any thread may make one and read it.
 */
public final class SlopeGrid {
	private static final int TILE_SIZE = TerrainElevation.TILE_SIZE;
	/** How many pixels it has a side. */
	public static final int SIZE = TILE_SIZE + 1;
	/** How many tiles it is made from: the tile and those around it. */
	public static final int TILES = 9;
	/** Where the tile itself is among them, see {@link #tileIndex}. */
	public static final int CENTRE = 4;
	private static final double EQUATOR_METERS = 2 * Math.PI * GeoUtils.EARTH_RADIUS_M;
	// The elevations of the pixels and one more on every side.
	private static final int PADDED_SIZE = SIZE + 2;

	private final float[] elevations = new float[PADDED_SIZE * PADDED_SIZE];
	private final float[] slopes = new float[SIZE * SIZE];
	// The side of a pixel on the ground, by row.
	private final double[] pixelMeters = new double[SIZE];

	/**
	 * @param tile  the tile whose slopes these are
	 * @param tiles the elevations of the tile and of those around it, each as
	 *              {@link TerrainElevation#getTile} gives them, by {@link #tileIndex}. Null for a
	 *              tile around it that is not known: the ground is then taken to go on level from
	 *              the edge
	 */
	public SlopeGrid(TerrainTileId tile, float[][] tiles) {
		for (int y = 0; y < SIZE; y++) {
			// Web Mercator scales the ground the same east and south.
			double latitude = TerrainElevation.toCoordinates(tile.x(),
					tile.y() + (y + 0.5) / TILE_SIZE, tile.zoom())[0];
			pixelMeters[y] = EQUATOR_METERS / ((double) TILE_SIZE * (1 << tile.zoom()))
					* Math.cos(Math.toRadians(latitude));
		}
		readElevations(tiles);
		for (int y = 0; y < SIZE; y++) {
			for (int x = 0; x < SIZE; x++) {
				// The method leaves out the pixel itself.
				slopes[y * SIZE + x] = Float.isNaN(elevations[index(x, y)]) ? Float.NaN
						: (float) Math.toDegrees(Math.atan(Math.hypot(eastward(x, y),
						southward(x, y))));
			}
		}
	}

	/**
	 * @param columns how many tiles to the east, from -1 to 1
	 * @param rows    how many tiles to the south, from -1 to 1
	 * @return where the elevations of the tile next to it go, see the constructor
	 */
	public static int tileIndex(int columns, int rows) {
		return (rows + 1) * 3 + columns + 1;
	}

	private static int index(int x, int y) {
		return (y + 1) * PADDED_SIZE + x + 1;
	}

	private void readElevations(float[][] tiles) {
		for (int y = -1; y <= SIZE; y++) {
			if (y < 0 || y >= TILE_SIZE) {
				for (int x = -1; x <= SIZE; x++) {
					elevations[index(x, y)] = elevation(tiles, x, y);
				}
				continue;
			}
			System.arraycopy(tiles[CENTRE], y * TILE_SIZE, elevations, index(0, y), TILE_SIZE);
			elevations[index(-1, y)] = elevation(tiles, -1, y);
			for (int x = TILE_SIZE; x <= SIZE; x++) {
				elevations[index(x, y)] = elevation(tiles, x, y);
			}
		}
	}

	/**
	 * The elevation of a pixel of the tile or of those around it, or of the nearest one of a tile
	 * that is known. First straight north or south, for two tiles side by side to agree on the
	 * pixels they share where the row of tiles next to both is not known.
	 */
	private static float elevation(float[][] tiles, int x, int y) {
		int column = Math.floorDiv(x, TILE_SIZE);
		int row = Math.floorDiv(y, TILE_SIZE);
		if (tiles[tileIndex(column, row)] == null) {
			y = clamp(y);
			row = 0;
		}
		if (tiles[tileIndex(column, row)] == null) {
			x = clamp(x);
			column = 0;
		}
		return tiles[tileIndex(column, row)]
				[(y - row * TILE_SIZE) * TILE_SIZE + x - column * TILE_SIZE];
	}

	private static int clamp(int pixel) {
		return Math.max(0, Math.min(TILE_SIZE - 1, pixel));
	}

	/**
	 * @return the slope of the ground at the pixel, in degrees; NaN where it is not known
	 */
	public float slope(int x, int y) {
		return slopes[y * SIZE + x];
	}

	/**
	 * @return how much the ground rises to the east at the pixel, in meters a meter
	 */
	double eastward(int x, int y) {
		int index = index(x, y);
		return (rowOrColumn(index + 1, PADDED_SIZE) - rowOrColumn(index - 1, PADDED_SIZE))
				/ (8 * pixelMeters[y]);
	}

	/**
	 * @return how much the ground rises to the south at the pixel, in meters a meter
	 */
	double southward(int x, int y) {
		int index = index(x, y);
		return (rowOrColumn(index + PADDED_SIZE, 1) - rowOrColumn(index - PADDED_SIZE, 1))
				/ (8 * pixelMeters[y]);
	}

	/** The three elevations in line around the index, the middle one twice. */
	private double rowOrColumn(int index, int step) {
		return (double) elevations[index - step] + 2.0 * elevations[index]
				+ elevations[index + step];
	}

	/**
	 * @return the side of a pixel of the row on the ground
	 */
	double pixelMeters(int y) {
		return pixelMeters[y];
	}
}
