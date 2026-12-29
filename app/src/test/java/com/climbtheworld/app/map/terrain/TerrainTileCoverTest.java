package com.climbtheworld.app.map.terrain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.climbtheworld.app.map.model.MapBounds;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class TerrainTileCoverTest {
	private static final TerrainTileId TILE = TestGround.TILE;

	/** The view from the middle of the tile to the middle of the one that far away. */
	private static MapBounds view(TerrainTileId tile, int columns, int rows) {
		TerrainTileId last = tile.neighbour(columns, rows);
		return new MapBounds((tile.north() + tile.south()) / 2, (last.west() + last.east()) / 2,
				(last.north() + last.south()) / 2, (tile.west() + tile.east()) / 2);
	}

	@Test
	public void tilesKnowTheirPlace() {
		assertTrue(TILE.north() > TILE.south());
		assertTrue(TILE.east() > TILE.west());
		assertEquals(TILE.east(), TILE.neighbour(1, 0).west(), 1e-12);
		assertEquals(TILE.south(), TILE.neighbour(0, 1).north(), 1e-12);

		TerrainTileId parent = TILE.parent();
		assertEquals(16, parent.zoom());
		assertTrue(TILE.isWithin(parent));
		assertTrue(TILE.isWithin(parent.parent()));
		assertTrue(TILE.isWithin(TILE));
		assertFalse(parent.isWithin(TILE));
		assertFalse(TILE.isWithin(parent.neighbour(1, 0)));
		assertFalse(TILE.isWithin(TILE.neighbour(1, 0)));

		// Around the world to the east and west, and no further than its edges north and south.
		assertEquals(new TerrainTileId(14, 0, 5), new TerrainTileId(14, 16383, 5).neighbour(1, 0));
		assertEquals(new TerrainTileId(14, 16383, 5), new TerrainTileId(14, 0, 5).neighbour(-1, 0));
		assertNull(new TerrainTileId(14, 3, 0).neighbour(0, -1));
		assertNull(new TerrainTileId(14, 3, 16383).neighbour(1, 1));
	}

	@Test
	public void aViewTakesTheTilesOfItsZoomTheNearestFirst() {
		List<TerrainTileId> cover = TerrainTileCover.of(view(TILE, 2, 2), 17.8);
		assertEquals(9, new HashSet<>(cover).size());
		assertEquals(9, cover.size());
		assertEquals(TILE.neighbour(1, 1), cover.get(0));
		for (TerrainTileId tile : cover) {
			assertEquals(17, tile.zoom());
			assertTrue(TerrainTileCover.intersects(tile, view(TILE, 2, 2)));
		}
		// The terrain has no finer tiles.
		assertEquals(cover, TerrainTileCover.of(view(TILE, 2, 2), 21));
	}

	@Test
	public void nothingShowsZoomedOut() {
		assertEquals(14, TerrainTileCover.of(view(TILE, 0, 0), 14).get(0).zoom());
		assertTrue(TerrainTileCover.of(view(TILE, 0, 0), 13.99).isEmpty());
	}

	@Test
	public void aWideViewTakesCoarserTiles() {
		// 6 by 4 tiles are too many, so the zoom below, of 4 by 3 at the most.
		List<TerrainTileId> cover = TerrainTileCover.of(view(TILE, 5, 3), 17);
		assertEquals(16, cover.get(0).zoom());
		assertTrue(cover.size() <= SlopeOverlayLook.MAX_TILES);
		for (int columns = 0; columns < 6; columns++) {
			for (int rows = 0; rows < 4; rows++) {
				assertTrue(cover.contains(TILE.neighbour(columns, rows).parent()));
			}
		}
		// As a tilted view up to the horizon: too many of any zoom.
		assertTrue(TerrainTileCover.of(view(TILE, 200, 200), 17).isEmpty());
	}

	@Test
	public void aViewAcrossTheAntimeridianTakesTilesOnBothSides() {
		TerrainTileId last = new TerrainTileId(15, 32767, 12000);
		List<TerrainTileId> cover = TerrainTileCover.of(view(last, 1, 0), 15);
		assertEquals(new HashSet<>(Arrays.asList(last, last.neighbour(1, 0))),
				new HashSet<>(cover));
		assertEquals(2, cover.size());
		assertTrue(TerrainTileCover.intersects(last.neighbour(1, 0), view(last, 1, 0)));
		assertFalse(TerrainTileCover.intersects(last.neighbour(-1, 0), view(last, 1, 0)));
	}

	@Test
	public void theTilesStopAtThePoles() {
		List<TerrainTileId> cover =
				TerrainTileCover.of(new MapBounds(90, 10.001, 85.05, 10), 14);
		assertFalse(cover.isEmpty());
		for (TerrainTileId tile : cover) {
			assertTrue(tile.y() >= 0 && tile.y() < 1 << 14);
		}
		assertFalse(TerrainTileCover.of(new MapBounds(-85.05, 10.001, -90, 10), 14).isEmpty());
	}

	@Test
	public void aMapWithNoSizeHasNoTiles() {
		assertTrue(TerrainTileCover.of(
				new MapBounds(Double.NaN, Double.NaN, Double.NaN, Double.NaN), 17).isEmpty());
	}

	@Test
	public void aTileThatDoesNotExistGivesWayToTheOneCoveringIt() {
		List<TerrainTileId> cover = Arrays.asList(TILE, TILE.neighbour(4, 0));
		assertEquals(new HashSet<>(cover), TerrainTileCover.finest(cover, tile -> false));

		Set<TerrainTileId> missing =
				new HashSet<>(Arrays.asList(TILE, TILE.parent()));
		assertEquals(Arrays.asList(TILE.parent().parent(), TILE.neighbour(4, 0)),
				new ArrayList<>(TerrainTileCover.finest(cover, missing::contains)));
	}

	@Test
	public void tilesOfTwoZoomsDoNotOverlap() {
		// Of the four tiles of one parent, one does not exist: the parent stands in for them all.
		TerrainTileId parent = TILE.parent();
		List<TerrainTileId> cover = new ArrayList<>();
		for (int i = 0; i < 4; i++) {
			cover.add(new TerrainTileId(17, 2 * parent.x() + i % 2, 2 * parent.y() + i / 2));
		}
		TerrainTileId beside = new TerrainTileId(17, 2 * parent.x() + 2, 2 * parent.y());
		cover.add(beside);
		assertEquals(new HashSet<>(Arrays.asList(parent, beside)),
				TerrainTileCover.finest(cover, cover.get(2)::equals));
	}

	@Test
	public void whereOnlyCoarseTerrainExistsThereAreNoTiles() {
		assertEquals(Collections.emptySet(), TerrainTileCover.finest(
				Arrays.asList(TILE, TILE.neighbour(1, 0)), tile -> true));
	}
}
