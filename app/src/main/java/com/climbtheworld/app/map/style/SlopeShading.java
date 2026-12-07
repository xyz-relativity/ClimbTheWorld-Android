package com.climbtheworld.app.map.style;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * The ground coloured by its slope, for the styles that ask for it, see
 * {@link MapStyleDefinition.Ground#SLOPES}, in the colours of the elevation tints of
 * {@link ColorReliefShading}, going up them as the ground gets steeper: yellow-green where it is
 * flat, then pale yellow, ochre, orange-brown, rust and grey-brown, and light grey on the cliffs,
 * the colour changing gradually in between. The relief is shaded over it as on the other styles,
 * see {@link TerrainShading}, from the same terrain tiles.
 * <p>
 * MapLibre has no slope layer, but a hillshade layer of the "basic" method lit from straight
 * above shades by the slope alone, whichever way the ground faces. Its light then falls on the
 * ground at the angle θ' of the slope the layer sees, tan θ' = 2 × exaggeration × the slope's
 * tangent as MapLibre prepares it (see {@link #preparedSlopeBoost}). It draws its highlight colour
 * with an opacity of 2 cos θ' - 1: in full on flat ground, fading out to nothing where cos θ' =
 * 0.5. So each of the {@link #BANDS} is such a layer, drawing its colour alone, faded out at its
 * own slope, the flatter ones over the steeper ones, over a ground of {@link #GROUND_COLOR}: as
 * the slope grows, the colour of each band gives way to those of the steeper ones under it. All
 * those layers share the terrain tiles MapLibre prepares, once for each tile.
 */
public final class SlopeShading {
	// The light straight above.
	public static final float LIGHT_ALTITUDE_DEGREES = 90;
	// MapLibre prepares the slopes of terrain tiles below this zoom steeper than they are, see
	// preparedSlopeBoost.
	public static final int UNBOOSTED_ZOOM = 15;
	// The exaggeration undoes that from this zoom of terrain tiles on and stays as it is below it,
	// so zoomed out, whole mountainsides take the colours of the steep ground and the valleys stay
	// green. Undoing it further would weaken the cliffs too: MapLibre caps the prepared slope.
	public static final int HELD_BELOW_ZOOM = 12;
	// The style spec caps hillshade-exaggeration at 1.
	public static final float MAX_EXAGGERATION = 1;
	// Which leaves the flattest slope a band can fade out at, on the terrain tiles of
	// UNBOOSTED_ZOOM and finer: tan θ' is at most 2 tan θ there, so about 40.9°.
	public static final double FLATTEST_FADE_OUT_DEGREES =
			Math.toDegrees(Math.atan(Math.sqrt(3) / (2 * MAX_EXAGGERATION)));
	// The colour a band's layer draws where it is steep: none.
	public static final String CLEAR = "rgba(0,0,0,0)";
	// The colours, from the flat ground to the cliffs, by the elevation of their tint: the flattest
	// band shows on its own on flat ground, then each band gives way to the next one, gone at the
	// slope given.
	public static final List<Band> BANDS = Collections.unmodifiableList(Arrays.asList(
			new Band(41, 750),
			new Band(46, 1250),
			new Band(52, 2250),
			new Band(60, 2750),
			new Band(69, 3250),
			new Band(80, 3750)));
	// The ground under the bands, the colour of the cliffs, steeper than all of them.
	public static final String GROUND_COLOR = ColorReliefShading.colorAt(4250);
	// The relief shaded over the slope colours, subtler than over Liberty and grey rather than
	// brown, as MapLibre's 3D terrain demo shades its colour relief. From TerrainShading.WORLD_ZOOM
	// to TerrainShading.REGION_ZOOM, as over Liberty.
	public static final float RELIEF_WORLD_EXAGGERATION = 0.6f;
	public static final float RELIEF_EXAGGERATION = 0.3f;
	public static final String RELIEF_SHADOW_COLOR = "#4a4a4a";
	public static final String RELIEF_HIGHLIGHT_COLOR = "#ffffff";

	private SlopeShading() {
	}

	/**
	 * A colour of the ground by its slope, drawn by a hillshade layer of its own.
	 */
	public static final class Band {
		// The slope from which the colour is gone, with that of the steeper bands showing in full.
		public final double fadedOutDegrees;
		// The elevation of the tint of ColorReliefShading whose colour this is.
		public final int tintElevationMeters;
		// A CSS colour, as the style spec takes it.
		public final String color;

		Band(double fadedOutDegrees, int tintElevationMeters) {
			this.fadedOutDegrees = fadedOutDegrees;
			this.tintElevationMeters = tintElevationMeters;
			this.color = ColorReliefShading.colorAt(tintElevationMeters);
		}

		/**
		 * @param tileZoom the zoom of the terrain tiles shaded
		 * @return the exaggeration of the band's layer over them: its colour fades out at
		 * fadedOutDegrees, as far as MAX_EXAGGERATION allows
		 */
		public float exaggeration(int tileZoom) {
			int zoom = Math.max(tileZoom, HELD_BELOW_ZOOM);
			// Gone where cos θ' = 0.5, so tan θ' = √3.
			double exaggeration = Math.sqrt(3) / (2 * Math.tan(Math.toRadians(fadedOutDegrees))
					* preparedSlopeBoost(zoom));
			return (float) Math.min(MAX_EXAGGERATION, exaggeration);
		}
	}

	/**
	 * @param tileZoom the zoom of the terrain tiles shaded
	 * @return the map zoom from which MapLibre shades the terrain tiles of that zoom: it takes
	 * those of the rounded zoom
	 */
	public static float firstMapZoom(int tileZoom) {
		return tileZoom - 0.5f;
	}

	/**
	 * How much steeper than it is MapLibre prepares the slope of the terrain tiles of a zoom, for
	 * the hillshade layers to shade the coarser terrain of the lower zooms about as strongly, as
	 * its hillshade_prepare shader does (13.8.0): {@code exaggeration = zoom < 15.0 ? (zoom -
	 * 15.0) * exaggerationFactor : 0.0}, the slope divided by {@code pow(2.0, exaggeration)}.
	 * It then caps each of the slope's two components at 4.
	 */
	static double preparedSlopeBoost(int tileZoom) {
		if (tileZoom >= UNBOOSTED_ZOOM) {
			return 1;
		}
		double factor = tileZoom < 2 ? 0.4 : tileZoom < 4.5 ? 0.35 : 0.3;
		return Math.pow(2, (UNBOOSTED_ZOOM - tileZoom) * factor);
	}
}
