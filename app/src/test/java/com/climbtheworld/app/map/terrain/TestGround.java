package com.climbtheworld.app.map.terrain;

import com.climbtheworld.app.storage.TerrainElevation;

import java.util.function.Predicate;

/**
 * Made up ground around a terrain tile in the Laurentians, given by its elevation in pixels of the
 * terrain from the north west corner of the tile, and the tiles the terrain would have of it.
 */
final class TestGround {
	static final TerrainTileId TILE = new TerrainTileId(17, 38531, 46605);
	private static final int TILE_SIZE = TerrainElevation.TILE_SIZE;

	interface Ground {
		double elevation(int x, int y);
	}

	private TestGround() {
	}

	/** The side of a pixel on the ground, in the middle of the tile, in meters. */
	static double pixelMeters(TerrainTileId tile) {
		double latitude = TerrainElevation.toCoordinates(tile.x(), tile.y() + 0.5, tile.zoom())[0];
		return 40075016.686 / (512.0 * (1 << tile.zoom())) * Math.cos(Math.toRadians(latitude));
	}

	/** The slopes of the tile that many tiles away from TILE, with all the tiles around known. */
	static SlopeGrid slopes(Ground ground, int columns, int rows) {
		return slopes(ground, columns, rows, tile -> true);
	}

	/**
	 * @param known whether a tile around the one asked for is known; that one always is
	 */
	static SlopeGrid slopes(Ground ground, int columns, int rows, Predicate<TerrainTileId> known) {
		TerrainTileId tile = TILE.neighbour(columns, rows);
		float[][] tiles = new float[SlopeGrid.TILES][];
		for (int row = -1; row <= 1; row++) {
			for (int column = -1; column <= 1; column++) {
				if ((row == 0 && column == 0) || known.test(tile.neighbour(column, row))) {
					tiles[SlopeGrid.tileIndex(column, row)] =
							elevations(ground, columns + column, rows + row);
				}
			}
		}
		return new SlopeGrid(tile, tiles);
	}

	static float[] elevations(Ground ground, int columns, int rows) {
		float[] elevations = new float[TILE_SIZE * TILE_SIZE];
		for (int y = 0; y < TILE_SIZE; y++) {
			for (int x = 0; x < TILE_SIZE; x++) {
				elevations[y * TILE_SIZE + x] = (float) ground.elevation(
						columns * TILE_SIZE + x, rows * TILE_SIZE + y);
			}
		}
		return elevations;
	}

	/** Hills, valleys and cliffs every which way, the same each time. */
	static Ground hills() {
		double meters = pixelMeters(TILE);
		return (x, y) -> meters * (60 * Math.sin(x / 47.0 + Math.sin(y / 61.0))
				+ 45 * Math.cos(y / 39.0 - x / 83.0) + 6 * Math.sin(x / 7.0) * Math.cos(y / 9.0));
	}
}
