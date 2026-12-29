package com.climbtheworld.app.map.widget;

import static org.maplibre.android.style.layers.PropertyFactory.lineCap;
import static org.maplibre.android.style.layers.PropertyFactory.lineColor;
import static org.maplibre.android.style.layers.PropertyFactory.lineJoin;
import static org.maplibre.android.style.layers.PropertyFactory.lineWidth;
import static org.maplibre.android.style.layers.PropertyFactory.rasterOpacity;

import android.content.Context;
import android.graphics.Bitmap;
import android.widget.Toast;

import com.climbtheworld.app.R;
import com.climbtheworld.app.map.model.MapBounds;
import com.climbtheworld.app.map.style.MapStyleDefinition;
import com.climbtheworld.app.map.terrain.CliffOutline;
import com.climbtheworld.app.map.terrain.SlopeGrid;
import com.climbtheworld.app.map.terrain.SlopeHeatMap;
import com.climbtheworld.app.map.terrain.SlopeOverlayLook;
import com.climbtheworld.app.map.terrain.TerrainTileCover;
import com.climbtheworld.app.map.terrain.TerrainTileId;
import com.climbtheworld.app.storage.TerrainElevation;
import com.climbtheworld.app.utils.constants.Constants;

import org.maplibre.android.geometry.LatLng;
import org.maplibre.android.geometry.LatLngQuad;
import org.maplibre.android.maps.Style;
import org.maplibre.android.style.expressions.Expression;
import org.maplibre.android.style.layers.LineLayer;
import org.maplibre.android.style.layers.Property;
import org.maplibre.android.style.layers.RasterLayer;
import org.maplibre.android.style.sources.GeoJsonSource;
import org.maplibre.android.style.sources.ImageSource;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import needle.UiRelatedTask;

/**
 * The ground of a map coloured by its slope, with the outline of its cliffs, worked out from the
 * terrain tiles of {@link TerrainElevation}, see {@link SlopeOverlayLook}. Each tile of the
 * terrain is drawn by layers of its own, once it is there: an image of the colours, where the
 * styles colour their ground, so that the roads, paths and labels stay over it, and the lines of
 * the outline, over the base map and under what the app draws.
 * <p>
 * The map tells it what it shows; it then draws the tiles missing, one after the other, and takes
 * away those no longer wanted. Only to be used from the main thread, but for the drawing itself.
 */
final class SlopeOverlay {
	private static final String HEAT_ID = "ctw-slope-heat-";
	private static final String OUTLINE_ID = "ctw-cliff-outline-";
	private static final int TILE_SIZE = TerrainElevation.TILE_SIZE;

	private final Context context;
	// A tile came in, or turned out not to exist.
	private final Runnable terrainChanged = this::update;
	// The tiles on the map, each with the tiles around it that were known when it was drawn, see
	// known.
	private final Map<TerrainTileId, Integer> drawn = new HashMap<>();
	// The tiles the view is to show.
	private Set<TerrainTileId> wanted = Collections.emptySet();
	// Null while the overlay does not show.
	private TerrainElevation terrain;
	// Null while the map has none, or loads another.
	private Style style;
	private String heatBelowLayerId;
	private String outlineBelowLayerId;
	// Whether the overlay added the source crediting the terrain to the style, see addCredit.
	private boolean creditAdded;
	// Null until the map shows something.
	private MapBounds view;
	private double zoom;
	// Whether the user is to be told if there is no terrain fine enough here, see tellIfCoarse.
	private boolean tellIfCoarse;
	// Draws a tile, one at a time, null for none.
	private UiRelatedTask<Drawing> task;

	SlopeOverlay(Context context) {
		this.context = context;
	}

	/**
	 * Tells the user, once, if there turns out to be no terrain fine enough where the map is, when
	 * they turn the overlay on: nothing would show, and they would not know why.
	 */
	void tellIfCoarse() {
		tellIfCoarse = true;
	}

	void setShown(boolean shown) {
		if (shown == (terrain != null)) {
			return;
		}
		if (shown) {
			terrain = TerrainElevation.acquireShared(context);
			terrain.addListener(terrainChanged);
			addCredit();
			update();
			return;
		}
		terrain.removeListener(terrainChanged);
		TerrainElevation.releaseShared();
		terrain = null;
		tellIfCoarse = false;
		if (task != null) {
			task.cancel();
			task = null;
		}
		wanted = Collections.emptySet();
		removeAllBut(wanted);
		removeCredit();
	}

	/**
	 * The map loads another style, which drops what is on the one it had.
	 */
	void onStyleGone() {
		style = null;
		drawn.clear();
		creditAdded = false;
	}

	/**
	 * @param definition          what the style loaded is
	 * @param outlineBelowLayerId the first layer of the style drawn by the app, which the outline
	 *                            goes under
	 */
	void onStyleLoaded(Style style, MapStyleDefinition definition, String outlineBelowLayerId) {
		onStyleGone();
		this.style = style;
		this.heatBelowLayerId = definition.getOverlayBelowLayerId();
		this.outlineBelowLayerId = outlineBelowLayerId;
		addCredit();
		update();
	}

	/** The map shows this now. */
	void onViewChanged(MapBounds view, double zoom) {
		this.view = view;
		this.zoom = zoom;
		update();
	}

	/** The map goes, along with all that is on it. */
	void onDestroy() {
		onStyleGone();
		setShown(false);
	}

	/**
	 * Has the attribution dialog credit the terrain, as it lists the attributions of the sources
	 * of the style: the styles shading the relief have the terrain as a source, the others get it
	 * while the overlay shows. No layer draws it there, so MapLibre fetches none of its tiles.
	 */
	private void addCredit() {
		if (terrain != null && style != null
				&& style.getSource(MapLibreMapWidget.TERRAIN_SOURCE_ID) == null) {
			MapLibreMapWidget.addTerrainSource(style);
			creditAdded = true;
		}
	}

	private void removeCredit() {
		if (creditAdded && style != null) {
			style.removeSource(MapLibreMapWidget.TERRAIN_SOURCE_ID);
		}
		creditAdded = false;
	}

	/**
	 * Brings the map up to date with the view and with the terrain there is: takes away the tiles
	 * out of view, and has those missing drawn. The tiles of the zoom the map had stay until all
	 * those of the new one are there, so that zooming does not leave it bare meanwhile.
	 */
	private void update() {
		if (terrain == null || style == null || view == null) {
			return;
		}
		List<TerrainTileId> cover = TerrainTileCover.of(view, zoom);
		wanted = TerrainTileCover.finest(cover,
				tile -> terrain.isTileMissing(tile.zoom(), tile.x(), tile.y()));
		List<TerrainTileId> inView = new ArrayList<>();
		for (TerrainTileId tile : drawn.keySet()) {
			if (TerrainTileCover.intersects(tile, view)) {
				inView.add(tile);
			}
		}
		removeAllBut(inView);
		if (drawn.keySet().containsAll(wanted)) {
			removeAllBut(wanted);
		}
		if (tellIfCoarse && !cover.isEmpty() && wanted.isEmpty()) {
			tellIfCoarse = false;
			Toast.makeText(context, R.string.no_detailed_terrain, Toast.LENGTH_SHORT).show();
		}
		drawNext();
	}

	/**
	 * Has the next tile drawn, those nearest to the middle of the view first, and all those not
	 * held fetched. Once none is left to come, the tiles drawn before one next to them was there
	 * are drawn again: until then, their colours and lines stop short of it.
	 */
	private void drawNext() {
		TerrainTileId next = null;
		boolean loading = false;
		for (TerrainTileId tile : wanted) {
			if (drawn.containsKey(tile)) {
				continue;
			}
			if (terrain.getTile(tile.zoom(), tile.x(), tile.y()) == null) {
				loading |= terrain.isTileLoading(tile.zoom(), tile.x(), tile.y());
			} else if (next == null) {
				next = tile;
			}
		}
		// The next one follows once it is done.
		if (task != null) {
			return;
		}
		if (next == null && !loading) {
			next = nextToRedraw();
		}
		if (next != null) {
			draw(next, tilesAround(next));
		}
	}

	/** A tile drawn that more tiles are known around of than when it was, null for none. */
	private TerrainTileId nextToRedraw() {
		for (TerrainTileId tile : wanted) {
			Integer before = drawn.get(tile);
			if (before == null) {
				continue;
			}
			int now = known(tilesAround(tile));
			// Those known before included, or two tiles making way for each other in the memory
			// would have it drawn over and over. The tile itself may have made way too: it is then
			// fetched, and drawn once it is back.
			if (now != before && (now & before) == before
					&& terrain.getTile(tile.zoom(), tile.x(), tile.y()) != null) {
				return tile;
			}
		}
		return null;
	}

	/** The elevations of the tiles held around the tile, by {@link SlopeGrid#tileIndex}. */
	private float[][] tilesAround(TerrainTileId tile) {
		float[][] tiles = new float[SlopeGrid.TILES][];
		for (int rows = -1; rows <= 1; rows++) {
			for (int columns = -1; columns <= 1; columns++) {
				TerrainTileId neighbour = tile.neighbour(columns, rows);
				int index = SlopeGrid.tileIndex(columns, rows);
				if (neighbour != null && index != SlopeGrid.CENTRE) {
					tiles[index] = terrain.getHeldTile(neighbour.zoom(), neighbour.x(),
							neighbour.y());
				}
			}
		}
		return tiles;
	}

	/** Which of the tiles are known, a bit each. */
	private static int known(float[][] tiles) {
		int known = 0;
		for (int i = 0; i < tiles.length; i++) {
			if (tiles[i] != null) {
				known |= 1 << i;
			}
		}
		return known;
	}

	/**
	 * Draws a tile off the main thread, and puts it on the map if it is still to show.
	 *
	 * @param tiles the tiles around it, see tilesAround. The elevations never change, so another
	 *              thread may read them
	 */
	private void draw(TerrainTileId tile, float[][] tiles) {
		int known = known(tiles);
		tiles[SlopeGrid.CENTRE] = terrain.getTile(tile.zoom(), tile.x(), tile.y());
		task = new UiRelatedTask<Drawing>() {
			@Override
			protected Drawing doWork() {
				SlopeGrid slopes = new SlopeGrid(tile, tiles);
				String outline = CliffOutline.toGeoJson(CliffOutline.trace(slopes), tile);
				return new Drawing(Bitmap.createBitmap(SlopeHeatMap.colors(slopes), TILE_SIZE,
						TILE_SIZE, Bitmap.Config.ARGB_8888), outline);
			}

			@Override
			protected void thenDoUiRelatedWork(Drawing drawing) {
				if (isCanceled()) {
					return;
				}
				task = null;
				if (style != null && wanted.contains(tile)) {
					put(tile, drawing);
					drawn.put(tile, known);
					tellIfCoarse = false;
				}
				// MapLibre has its own copy of the pixels by now.
				drawing.heat.recycle();
				update();
			}
		};
		Constants.ASYNC_TASK_EXECUTOR.execute(task);
	}

	private void put(TerrainTileId tile, Drawing drawing) {
		String heatId = HEAT_ID + name(tile);
		String outlineId = OUTLINE_ID + name(tile);
		if (drawn.containsKey(tile)) {
			ImageSource heat = style.getSourceAs(heatId);
			if (heat != null) {
				heat.setImage(drawing.heat);
			}
			GeoJsonSource outline = style.getSourceAs(outlineId);
			if (outline != null) {
				outline.setGeoJson(drawing.outline);
			}
			return;
		}
		// Clockwise from the north west, in spite of what MapLibre's documentation says.
		LatLngQuad corners = new LatLngQuad(
				new LatLng(tile.north(), tile.west()), new LatLng(tile.north(), tile.east()),
				new LatLng(tile.south(), tile.east()), new LatLng(tile.south(), tile.west()));
		style.addSource(new ImageSource(heatId, corners, drawing.heat));
		MapLibreMapWidget.addLayerBelow(style, new RasterLayer(heatId, heatId)
				.withProperties(rasterOpacity(SlopeOverlayLook.HEAT_OPACITY)), heatBelowLayerId);
		style.addSource(new GeoJsonSource(outlineId, drawing.outline));
		MapLibreMapWidget.addLayerBelow(style, new LineLayer(outlineId, outlineId)
				.withProperties(
						lineColor(Expression.switchCase(
								Expression.eq(Expression.get(CliffOutline.KIND_PROPERTY),
										CliffOutline.Kind.FOOT.id),
								Expression.color(SlopeOverlayLook.FOOT_COLOR),
								Expression.color(SlopeOverlayLook.TOP_COLOR))),
						lineWidth(SlopeOverlayLook.OUTLINE_WIDTH_DP),
						lineJoin(Property.LINE_JOIN_ROUND),
						lineCap(Property.LINE_CAP_ROUND)), outlineBelowLayerId);
	}

	private void removeAllBut(Collection<TerrainTileId> kept) {
		for (TerrainTileId tile : new ArrayList<>(drawn.keySet())) {
			if (kept.contains(tile)) {
				continue;
			}
			drawn.remove(tile);
			if (style != null) {
				// The layers first: MapLibre keeps a source that a layer draws.
				style.removeLayer(HEAT_ID + name(tile));
				style.removeSource(HEAT_ID + name(tile));
				style.removeLayer(OUTLINE_ID + name(tile));
				style.removeSource(OUTLINE_ID + name(tile));
			}
		}
	}

	private static String name(TerrainTileId tile) {
		return tile.zoom() + "/" + tile.x() + "/" + tile.y();
	}

	/** What a tile is drawn as: its colours, and its outline as GeoJSON. */
	private record Drawing(Bitmap heat, String outline) {
	}
}
