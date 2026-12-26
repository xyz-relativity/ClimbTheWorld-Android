package com.climbtheworld.app.map.terrain;

import com.climbtheworld.app.storage.TerrainElevation;

/**
 * Which terrain tile, by its place at its zoom: x counts east from the antimeridian, y south from
 * the north edge of the world.
 */
public record TerrainTileId(int zoom, int x, int y) {
	/**
	 * @return the tile covering this one at the zoom below
	 */
	public TerrainTileId parent() {
		return new TerrainTileId(zoom - 1, x >> 1, y >> 1);
	}

	/**
	 * @param columns how many tiles to the east, around the world
	 * @param rows    how many tiles to the south
	 * @return the tile there at the same zoom, null past the north and south edges of the world
	 */
	public TerrainTileId neighbour(int columns, int rows) {
		int count = 1 << zoom;
		if (y + rows < 0 || y + rows >= count) {
			return null;
		}
		return new TerrainTileId(zoom, Math.floorMod(x + columns, count), y + rows);
	}

	/**
	 * @return whether the other tile covers this one: a tile of a zoom below, or this one
	 */
	public boolean isWithin(TerrainTileId other) {
		int levels = zoom - other.zoom;
		return levels >= 0 && x >> levels == other.x && y >> levels == other.y;
	}

	public double north() {
		return TerrainElevation.toCoordinates(x, y, zoom)[0];
	}

	public double south() {
		return TerrainElevation.toCoordinates(x, y + 1, zoom)[0];
	}

	public double west() {
		return TerrainElevation.toCoordinates(x, y, zoom)[1];
	}

	public double east() {
		return TerrainElevation.toCoordinates(x + 1, y, zoom)[1];
	}
}
