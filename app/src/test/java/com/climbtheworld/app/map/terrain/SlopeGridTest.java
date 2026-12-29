package com.climbtheworld.app.map.terrain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SlopeGridTest {
	private static final int LAST = SlopeGrid.SIZE - 1;

	/** Ground sloping down that way all over, at the angle it has in the middle of the tile. */
	private static TestGround.Ground plane(TerrainTileId tile, double degrees, double aspect) {
		double rise = Math.tan(Math.toRadians(degrees)) * TestGround.pixelMeters(tile);
		return (x, y) -> 300 - rise * (x * Math.sin(aspect) - y * Math.cos(aspect));
	}

	@Test
	public void aPlaneHasItsSlopeWhicheverWayItFaces() {
		for (double degrees : new double[]{0, 10, 45, 70}) {
			for (int aspect = 0; aspect < 360; aspect += 30) {
				SlopeGrid slopes = TestGround.slopes(
						plane(TestGround.TILE, degrees, Math.toRadians(aspect)), 0, 0);
				String message = degrees + "° facing " + aspect + "°";
				// To the last row and column, of the tiles next to it.
				for (int pixel : new int[]{0, 1, 256, LAST - 1, LAST}) {
					assertEquals(message, degrees, slopes.slope(pixel, 256), 0.1);
					assertEquals(message, degrees, slopes.slope(256, pixel), 0.1);
				}
			}
		}
	}

	@Test
	public void theSameRiseIsSteeperWhereThePixelsAreSmaller() {
		// A rise of 1 m a pixel, on the equator and at 60° north, where pixels are half as wide.
		TestGround.Ground ground = (x, y) -> x;
		float[] elevations = TestGround.elevations(ground, 0, 0);
		float[][] tiles = new float[SlopeGrid.TILES][];
		tiles[SlopeGrid.CENTRE] = elevations;
		double equator = Math.tan(Math.toRadians(new SlopeGrid(
				new TerrainTileId(14, 8192, 8191), tiles).slope(100, 100)));
		TerrainTileId north = new TerrainTileId(14, 8192, 4758);
		assertEquals(60, (north.north() + north.south()) / 2, 0.02);
		double halfway = Math.tan(Math.toRadians(new SlopeGrid(north, tiles).slope(100, 100)));

		// 40075016.686 m / (512 * 2^14) a pixel.
		assertEquals(1 / 4.7773, equator, 1e-3);
		assertEquals(2, halfway / equator, 0.01);
		// Twice as fine a zoom, twice as steep for the same elevations.
		double finer = Math.tan(Math.toRadians(new SlopeGrid(
				new TerrainTileId(15, 16384, 16383), tiles).slope(100, 100)));
		assertEquals(2, finer / equator, 1e-3);
	}

	@Test
	public void groundNotKnownHasNoSlopeNorDoesTheOneAroundIt() {
		SlopeGrid slopes = TestGround.slopes(
				(x, y) -> x == 100 && y == 200 ? Float.NaN : 5, 0, 0);
		for (int y = 197; y <= 203; y++) {
			for (int x = 97; x <= 103; x++) {
				boolean near = Math.abs(x - 100) <= 1 && Math.abs(y - 200) <= 1;
				assertEquals(x + "," + y, near, Float.isNaN(slopes.slope(x, y)));
			}
		}
	}

	@Test
	public void theGroundGoesOnLevelPastTheEdgeIntoATileNotKnown() {
		// Rises 1 m a pixel east: the last column of the tile then only sees half of it.
		double meters = TestGround.pixelMeters(TestGround.TILE);
		TestGround.Ground ground = (x, y) -> x * meters;
		SlopeGrid slopes = TestGround.slopes(ground, 0, 0, tile -> false);
		assertEquals(45, slopes.slope(300, 300), 0.1);
		assertEquals(Math.toDegrees(Math.atan(0.5)), slopes.slope(0, 300), 0.1);
		assertEquals(Math.toDegrees(Math.atan(0.5)), slopes.slope(LAST - 1, 300), 0.1);
		assertEquals(0, slopes.slope(LAST, 300), 0.1);
		assertEquals(45, slopes.slope(300, 0), 0.1);
		assertEquals(45, slopes.slope(300, LAST), 0.1);

		slopes = TestGround.slopes(ground, 0, 0);
		assertEquals(45, slopes.slope(0, 300), 0.1);
		assertEquals(45, slopes.slope(LAST, 300), 0.1);
	}

	@Test
	public void tilesNextToEachOtherAgreeOnThePixelsTheyShare() {
		SlopeGrid west = TestGround.slopes(TestGround.hills(), 0, 0);
		SlopeGrid east = TestGround.slopes(TestGround.hills(), 1, 0);
		SlopeGrid south = TestGround.slopes(TestGround.hills(), 0, 1);
		assertShareTheirSide(west, east, south);

		// As they do when the tiles further north or south are not known.
		int row = TestGround.TILE.y();
		SlopeGrid westAlone = TestGround.slopes(TestGround.hills(), 0, 0,
				tile -> tile.y() == row);
		SlopeGrid eastAlone = TestGround.slopes(TestGround.hills(), 1, 0,
				tile -> tile.y() == row);
		for (int y = 0; y < SlopeGrid.SIZE - 1; y++) {
			assertEquals(westAlone.slope(LAST, y), eastAlone.slope(0, y), 0);
		}
		assertFalse(west.slope(200, 0) == westAlone.slope(200, 0));
	}

	private static void assertShareTheirSide(SlopeGrid west, SlopeGrid east, SlopeGrid south) {
		float steepest = 0;
		for (int i = 0; i < SlopeGrid.SIZE; i++) {
			assertEquals(west.slope(LAST, i), east.slope(0, i), 0);
			// Of another tile, so to the last digit of the latitude.
			assertEquals(west.slope(i, LAST), south.slope(i, 0), 1e-3);
			steepest = Math.max(steepest, west.slope(LAST, i));
		}
		assertTrue(steepest > 40);
	}
}
