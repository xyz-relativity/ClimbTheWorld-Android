package com.climbtheworld.app.map.style;

import java.util.Objects;

/**
 * A named MapLibre style available to the application: a style endpoint, or a style the
 * application writes itself, see {@link #ofJson}.
 */
public final class MapStyleDefinition {
	/**
	 * What colours the ground of a style.
	 */
	public enum Ground {
		// The style's own land cover.
		BASE_MAP(ReliefLook.OVER_BASE_MAP),
		// Coloured by slope in the colours of the elevation tints, see SlopeShading.
		SLOPES(ReliefLook.OVER_SLOPES),
		// Tints by elevation, see ColorReliefShading.
		COLOR_RELIEF(ReliefLook.OVER_COLOR_RELIEF);

		private final ReliefLook relief;

		Ground(ReliefLook relief) {
			this.relief = relief;
		}

		/**
		 * @return how the relief is shaded over this ground, see {@link TerrainShading}
		 */
		public ReliefLook getRelief() {
			return relief;
		}
	}

	private final String id;
	private final String displayName;
	// Null for a style given as JSON.
	private final String styleUrl;
	// The style itself, for one with no endpoint; null for a style at an endpoint.
	private final String styleJson;
	// The layer of the style the relief is shaded under, see TerrainShading; null for none.
	private final String shadingBelowLayerId;
	private final Ground ground;
	// The layer of the style its ground is coloured under, unless BASE_MAP; null for that.
	private final String groundBelowLayerId;

	public MapStyleDefinition(String id, String displayName, String styleUrl) {
		this(id, displayName, styleUrl, null);
	}

	/**
	 * @param shadingBelowLayerId the layer of the style to shade the relief under, see
	 *                            {@link TerrainShading}; null to leave the style as it is
	 */
	public MapStyleDefinition(String id, String displayName, String styleUrl,
			String shadingBelowLayerId) {
		this(id, displayName, styleUrl, shadingBelowLayerId, Ground.BASE_MAP, null);
	}

	/**
	 * @param shadingBelowLayerId the layer of the style to shade the relief under, see
	 *                            {@link TerrainShading}; null to leave the style as it is
	 * @param ground              what colours the ground
	 * @param groundBelowLayerId  the layer of the style to colour the ground under, covering the
	 *                            layers below it; null for the style's own, BASE_MAP
	 */
	public MapStyleDefinition(String id, String displayName, String styleUrl,
			String shadingBelowLayerId, Ground ground, String groundBelowLayerId) {
		this(id, displayName, requireNonEmpty(styleUrl, "styleUrl"), null, shadingBelowLayerId,
				ground, groundBelowLayerId);
	}

	private MapStyleDefinition(String id, String displayName, String styleUrl, String styleJson,
			String shadingBelowLayerId, Ground ground, String groundBelowLayerId) {
		this.id = requireNonEmpty(id, "id");
		this.displayName = requireNonEmpty(displayName, "displayName");
		this.styleUrl = styleUrl;
		this.styleJson = styleJson;
		this.shadingBelowLayerId = shadingBelowLayerId == null ? null
				: requireNonEmpty(shadingBelowLayerId, "shadingBelowLayerId");
		if (ground == null) {
			throw new IllegalArgumentException("ground must not be null");
		}
		this.ground = ground;
		if (ground == Ground.BASE_MAP) {
			if (groundBelowLayerId != null) {
				throw new IllegalArgumentException("the style's own ground is not coloured");
			}
			this.groundBelowLayerId = null;
		} else {
			this.groundBelowLayerId = requireNonEmpty(groundBelowLayerId, "groundBelowLayerId");
		}
	}

	/**
	 * @param styleJson the MapLibre style itself, for a base map with no style endpoint, as one
	 *                  of raster tiles
	 * @return a style drawn as it is given: its relief is not shaded, its ground is its own
	 */
	public static MapStyleDefinition ofJson(String id, String displayName, String styleJson) {
		return new MapStyleDefinition(id, displayName, null,
				requireNonEmpty(styleJson, "styleJson"), null, Ground.BASE_MAP, null);
	}

	private static String requireNonEmpty(String value, String name) {
		if (value == null || value.trim().isEmpty()) {
			throw new IllegalArgumentException(name + " must not be empty");
		}
		return value;
	}

	public String getId() {
		return id;
	}

	public String getDisplayName() {
		return displayName;
	}

	/**
	 * @return the endpoint of the style, null for a style given as JSON, see
	 * {@link #getStyleJson}
	 */
	public String getStyleUrl() {
		return styleUrl;
	}

	/**
	 * @return the style itself, null for a style at an endpoint, see {@link #getStyleUrl}
	 */
	public String getStyleJson() {
		return styleJson;
	}

	/**
	 * @return whether the relief is shaded over the style, see {@link TerrainShading}
	 */
	public boolean hasTerrainShading() {
		return shadingBelowLayerId != null;
	}

	/**
	 * @return the layer of the style the relief is shaded under, null when it is not shaded
	 */
	public String getShadingBelowLayerId() {
		return shadingBelowLayerId;
	}

	/**
	 * @return what colours the ground of the style
	 */
	public Ground getGround() {
		return ground;
	}

	/**
	 * @return the layer of the style its ground is coloured under, null for its own, BASE_MAP
	 */
	public String getGroundBelowLayerId() {
		return groundBelowLayerId;
	}

	@Override
	public boolean equals(Object other) {
		if (this == other) {
			return true;
		}
		if (!(other instanceof MapStyleDefinition)) {
			return false;
		}

		MapStyleDefinition definition = (MapStyleDefinition) other;
		return id.equals(definition.id)
				&& displayName.equals(definition.displayName)
				&& Objects.equals(styleUrl, definition.styleUrl)
				&& Objects.equals(styleJson, definition.styleJson)
				&& Objects.equals(shadingBelowLayerId, definition.shadingBelowLayerId)
				&& ground == definition.ground
				&& Objects.equals(groundBelowLayerId, definition.groundBelowLayerId);
	}

	@Override
	public int hashCode() {
		return Objects.hash(id, displayName, styleUrl, styleJson, shadingBelowLayerId, ground,
				groundBelowLayerId);
	}
}
