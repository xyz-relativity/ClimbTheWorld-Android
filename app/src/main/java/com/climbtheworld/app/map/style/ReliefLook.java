package com.climbtheworld.app.map.style;

/**
 * How the relief is shaded over the ground of a style, see {@link TerrainShading} and
 * {@link MapStyleDefinition.Ground#getRelief}: the settings of its hillshade layer, its
 * exaggeration easing from {@link TerrainShading#WORLD_ZOOM} to
 * {@link TerrainShading#REGION_ZOOM}.
 */
public final class ReliefLook {
	// Over the base map's own land cover.
	public static final ReliefLook OVER_BASE_MAP = new ReliefLook(
			TerrainShading.WORLD_EXAGGERATION, TerrainShading.EXAGGERATION,
			TerrainShading.SHADOW_COLOR, TerrainShading.HIGHLIGHT_COLOR,
			TerrainShading.ACCENT_COLOR, false);
	// Over the slope colours, see SlopeShading.
	public static final ReliefLook OVER_SLOPES = new ReliefLook(
			SlopeShading.RELIEF_WORLD_EXAGGERATION, SlopeShading.RELIEF_EXAGGERATION,
			SlopeShading.RELIEF_SHADOW_COLOR, SlopeShading.RELIEF_HIGHLIGHT_COLOR,
			TerrainShading.ACCENT_COLOR, false);
	// Over the elevation tints, see ColorReliefShading.
	public static final ReliefLook OVER_COLOR_RELIEF = new ReliefLook(
			ColorReliefShading.RELIEF_EXAGGERATION, ColorReliefShading.RELIEF_EXAGGERATION,
			ColorReliefShading.RELIEF_SHADOW_COLOR, ColorReliefShading.RELIEF_HIGHLIGHT_COLOR,
			ColorReliefShading.RELIEF_ACCENT_COLOR, ColorReliefShading.RELIEF_LIT_FROM_THE_MAP);

	public final float worldExaggeration;
	public final float regionExaggeration;
	public final String shadowColor;
	public final String highlightColor;
	public final int accentColor;
	// Whether the light comes from a fixed direction on the map, turning on the screen as the map
	// turns, rather than from a fixed direction on the screen.
	public final boolean litFromTheMap;

	private ReliefLook(float worldExaggeration, float regionExaggeration, String shadowColor,
			String highlightColor, int accentColor, boolean litFromTheMap) {
		this.worldExaggeration = worldExaggeration;
		this.regionExaggeration = regionExaggeration;
		this.shadowColor = shadowColor;
		this.highlightColor = highlightColor;
		this.accentColor = accentColor;
		this.litFromTheMap = litFromTheMap;
	}
}
