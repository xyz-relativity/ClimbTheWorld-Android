package com.climbtheworld.app.map.style;

import java.util.Objects;

/**
 * A named MapLibre style endpoint available to the application.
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
		COLOR_RELIEF(ReliefLook.OVER_COLOR_RELIEF),
		// Satellite imagery, see SatelliteImagery. Its relief is not shaded, as the imagery has
		// the shadows of the ground itself; were it, as over the style's own land cover.
		SATELLITE(ReliefLook.OVER_BASE_MAP);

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
	private final String styleUrl;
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
		this.id = requireNonEmpty(id, "id");
		this.displayName = requireNonEmpty(displayName, "displayName");
		this.styleUrl = requireNonEmpty(styleUrl, "styleUrl");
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

	public String getStyleUrl() {
		return styleUrl;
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

	/**
	 * @return the layer of the style that what is drawn over its ground goes under, such as the
	 * slope overlay of the editors' maps: over what colours and shades the ground, under the
	 * rest. The one its relief is shaded under, or else the one its ground is coloured under; null
	 * when it has neither
	 */
	public String getOverlayBelowLayerId() {
		return shadingBelowLayerId != null ? shadingBelowLayerId : groundBelowLayerId;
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
				&& styleUrl.equals(definition.styleUrl)
				&& Objects.equals(shadingBelowLayerId, definition.shadingBelowLayerId)
				&& ground == definition.ground
				&& Objects.equals(groundBelowLayerId, definition.groundBelowLayerId);
	}

	@Override
	public int hashCode() {
		return Objects.hash(id, displayName, styleUrl, shadingBelowLayerId, ground,
				groundBelowLayerId);
	}
}
