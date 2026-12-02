package com.climbtheworld.app.map.widget.climbing;

import com.climbtheworld.app.map.model.MapCoordinate;

import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;

import java.util.List;

/**
 * Where the map stands the pin of a crag or area: in the middle of the part of its hull that is
 * on the screen, so that a hull larger than the screen, or half off it, still shows its pin.
 * With the whole hull on the screen, that is the middle of the hull, where the details dialog
 * and the A.R. views have the pin whatever the screen shows.
 */
public final class VisiblePinPlacement {
	private static final GeometryFactory GEOMETRY = new GeometryFactory();

	// The hull, or null for one of less than three points.
	private final Geometry hull;

	/** @param hull the corners of the hull in order, the first repeated as the last or not */
	public VisiblePinPlacement(List<MapCoordinate> hull) {
		this.hull = toPolygon(hull);
	}

	/**
	 * @param view the corners of the part of the map the pin may stand in, in order: the screen,
	 *             less the room the pin takes around its point
	 * @return the middle of the part of the hull in the view, or null where none of it is
	 */
	public MapCoordinate centerIn(List<MapCoordinate> view) {
		Geometry viewPolygon = toPolygon(view);
		if (hull == null || viewPolygon == null) {
			return null;
		}
		try {
			Geometry visible = hull.intersection(viewPolygon);
			if (visible.isEmpty() || visible.getArea() <= 0) {
				return null;
			}
			Point center = visible.getCentroid();
			return new MapCoordinate(center.getY(), center.getX());
		} catch (RuntimeException invalidShape) {
			// A view folded over itself, as one reaching past the horizon: no telling.
			return null;
		}
	}

	private static Geometry toPolygon(List<MapCoordinate> corners) {
		if (corners == null || corners.size() < 3) {
			return null;
		}
		boolean closed = corners.get(0).equals(corners.get(corners.size() - 1));
		Coordinate[] ring = new Coordinate[corners.size() + (closed ? 0 : 1)];
		for (int index = 0; index < corners.size(); index++) {
			MapCoordinate corner = corners.get(index);
			ring[index] = new Coordinate(corner.getLongitude(), corner.getLatitude());
		}
		if (!closed) {
			ring[ring.length - 1] = new Coordinate(ring[0]);
		}
		if (ring.length < 4) {
			return null;
		}
		Geometry polygon = GEOMETRY.createPolygon(ring);
		return polygon.isValid() && polygon.getArea() > 0 ? polygon : null;
	}
}
