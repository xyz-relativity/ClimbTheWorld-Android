package com.climbtheworld.app.augmentedreality;

import static com.climbtheworld.app.augmentedreality.TerrainWireframe.RAY_COUNT;
import static com.climbtheworld.app.augmentedreality.TerrainWireframe.sampleIndex;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.climbtheworld.app.utils.Vector2d;

import org.junit.Test;

/**
 * The angle of view made up for a view until the camera tells its own, see
 * VirtualCamera.fitAngleOfView.
 */
public class AngleOfViewFittingTest {
	private static final Vector2d PORTRAIT = new Vector2d(1080, 2100);
	private static final Vector2d LANDSCAPE = new Vector2d(2100, 1080);

	@Test
	public void theLongerSideOfTheViewSpansTheAngleGiven() {
		assertEquals(70, AugmentedRealityUtils.angleOfViewFitting(PORTRAIT, 70).y, 1e-9);
		assertEquals(70, AugmentedRealityUtils.angleOfViewFitting(LANDSCAPE, 70).x, 1e-9);
		assertEquals(70, AugmentedRealityUtils.angleOfViewFitting(new Vector2d(900, 900), 70).x,
				1e-9);
		assertTrue(AugmentedRealityUtils.angleOfViewFitting(PORTRAIT, 70).x < 45);
	}

	@Test
	public void theFocalLengthIsTheSameAcrossAndUp() {
		for (Vector2d viewSize : new Vector2d[]{PORTRAIT, LANDSCAPE, new Vector2d(900, 900)}) {
			Vector2d angleOfView = AugmentedRealityUtils.angleOfViewFitting(viewSize, 70);
			assertEquals(AugmentedRealityUtils.focalLength(angleOfView.x, viewSize.x),
					AugmentedRealityUtils.focalLength(angleOfView.y, viewSize.y), 1e-6);
		}
	}

	/** How much taller than wide the ring of terrain around the feet is drawn, looking down. */
	private static double ringStretch(Vector2d angleOfView, Vector2d viewSize) {
		TerrainWireframe wireframe = new TerrainWireframe(
				() -> new TerrainWireframe.ElevationSnapshot() {
					@Override
					public double getElevation(double latitude, double longitude,
					                           double distance) {
						return 100;
					}

					@Override
					public void applied() {
					}
				}, (work, done) -> {
					work.run();
					done.run();
				}, () -> {
				});
		wireframe.update(45.52, -73.535, 0, 0);
		wireframe.project(45.52, -73.535, 101.5, 0, -90,
				AugmentedRealityUtils.focalLength(angleOfView.x, viewSize.x),
				AugmentedRealityUtils.focalLength(angleOfView.y, viewSize.y), 0, 0);
		// The first ring, ahead and to the right.
		int ahead = sampleIndex(0, 0);
		int right = sampleIndex(RAY_COUNT / 4, 0);
		assertTrue(wireframe.isDrawable(ahead) && wireframe.isDrawable(right));
		return Math.abs(wireframe.getScreenY(ahead)) / Math.abs(wireframe.getScreenX(right));
	}

	@Test
	public void theRingAroundTheFeetIsACircleFromTheStart() {
		assertEquals(1, ringStretch(AugmentedRealityUtils.angleOfViewFitting(PORTRAIT, 70),
				PORTRAIT), 1e-4);
		assertEquals(1, ringStretch(AugmentedRealityUtils.angleOfViewFitting(LANDSCAPE, 70),
				LANDSCAPE), 1e-4);
		// With the fixed 70 by 60 degrees it started with, it was an ellipse.
		assertTrue(ringStretch(new Vector2d(70, 60), PORTRAIT) > 2);
	}
}
