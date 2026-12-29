package com.climbtheworld.app.map.terrain;

import com.climbtheworld.app.map.model.MapBounds;
import com.climbtheworld.app.map.model.MapCoordinate;
import com.climbtheworld.app.storage.TerrainElevation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Which terrain tiles the slope overlay takes for a view, see {@link SlopeOverlayLook#MIN_ZOOM}.
 */
public final class TerrainTileCover {
	// Where the tiles end, north and south.
	private static final double MAX_LATITUDE = TerrainElevation.toCoordinates(0, 0, 0)[0];

	private TerrainTileCover() {
	}

	/**
	 * The tiles covering the view, of the zoom of the map, or of the first one below at which they
	 * are no more than {@link SlopeOverlayLook#MAX_TILES}.
	 *
	 * @param mapZoom the zoom of the map, whose tiles are as large as those of the terrain
	 * @return the tiles, those nearest to the middle of the view first; none for a map zoomed out
	 * too far, or showing too much
	 */
	public static List<TerrainTileId> of(MapBounds view, double mapZoom) {
		if (!Double.isFinite(view.getNorth()) || !Double.isFinite(view.getSouth())
				|| !Double.isFinite(view.getEast()) || !Double.isFinite(view.getWest())) {
			// A map with no size yet.
			return Collections.emptyList();
		}
		int finest = (int) Math.floor(Math.min(SlopeOverlayLook.MAX_ZOOM, mapZoom));
		for (int zoom = finest; zoom >= SlopeOverlayLook.MIN_ZOOM; zoom--) {
			List<Range> ranges = ranges(view, zoom);
			long count = 0;
			for (Range range : ranges) {
				count += range.count();
			}
			if (count <= SlopeOverlayLook.MAX_TILES) {
				return tiles(ranges, view.getCenter(), zoom);
			}
		}
		return Collections.emptyList();
	}

	/**
	 * The most detailed tiles there are for those of a view: a tile that does not exist gives way
	 * to the one covering it, down to {@link SlopeOverlayLook#MIN_ZOOM}, along with the others that
	 * one covers, so that no two of them overlap.
	 *
	 * @param missing whether a tile is known not to exist
	 * @return the tiles in the order of the cover; none where there are none
	 */
	public static Set<TerrainTileId> finest(List<TerrainTileId> cover,
	                                        Predicate<TerrainTileId> missing) {
		Set<TerrainTileId> found = new LinkedHashSet<>();
		for (TerrainTileId tile : cover) {
			TerrainTileId existing = tile;
			while (existing.zoom() >= SlopeOverlayLook.MIN_ZOOM && missing.test(existing)) {
				existing = existing.parent();
			}
			if (existing.zoom() >= SlopeOverlayLook.MIN_ZOOM) {
				found.add(existing);
			}
		}
		Set<TerrainTileId> finest = new LinkedHashSet<>();
		for (TerrainTileId tile : found) {
			TerrainTileId covering = tile;
			for (TerrainTileId other : found) {
				if (covering.isWithin(other)) {
					covering = other;
				}
			}
			finest.add(covering);
		}
		return finest;
	}

	/**
	 * @return whether part of the tile is in the view, as those of {@link #of} are
	 */
	public static boolean intersects(TerrainTileId tile, MapBounds view) {
		for (Range range : ranges(view, tile.zoom())) {
			if (range.contains(tile)) {
				return true;
			}
		}
		return false;
	}

	private static List<Range> ranges(MapBounds view, int zoom) {
		List<Range> ranges = new ArrayList<>();
		for (MapBounds part : view.splitAtAntimeridian()) {
			double[] northWest = TerrainElevation.toTileCoordinates(
					clampLatitude(part.getNorth()), part.getWest(), zoom);
			double[] southEast = TerrainElevation.toTileCoordinates(
					clampLatitude(part.getSouth()), part.getEast(), zoom);
			ranges.add(new Range(clamp(northWest[0], zoom), clamp(southEast[0], zoom),
					clamp(northWest[1], zoom), clamp(southEast[1], zoom)));
		}
		return ranges;
	}

	private static double clampLatitude(double latitude) {
		return Math.max(-MAX_LATITUDE, Math.min(MAX_LATITUDE, latitude));
	}

	private static int clamp(double position, int zoom) {
		return (int) Math.max(0, Math.min((1 << zoom) - 1, Math.floor(position)));
	}

	private static List<TerrainTileId> tiles(List<Range> ranges, MapCoordinate centre, int zoom) {
		List<TerrainTileId> tiles = new ArrayList<>();
		for (Range range : ranges) {
			for (int y = range.top; y <= range.bottom; y++) {
				for (int x = range.left; x <= range.right; x++) {
					tiles.add(new TerrainTileId(zoom, x, y));
				}
			}
		}
		double[] middle = TerrainElevation.toTileCoordinates(clampLatitude(centre.getLatitude()),
				centre.getLongitude(), zoom);
		tiles.sort(Comparator.comparingDouble(tile -> {
			// The shorter way around the world.
			double columns = Math.abs(tile.x() + 0.5 - middle[0]);
			return Math.hypot(Math.min(columns, (1 << zoom) - columns),
					tile.y() + 0.5 - middle[1]);
		}));
		return tiles;
	}

	/** The tiles of a box, its sides included. */
	private record Range(int left, int right, int top, int bottom) {
		long count() {
			return (right - left + 1L) * (bottom - top + 1L);
		}

		boolean contains(TerrainTileId tile) {
			return tile.x() >= left && tile.x() <= right && tile.y() >= top && tile.y() <= bottom;
		}
	}
}
