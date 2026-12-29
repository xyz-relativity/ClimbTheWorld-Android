package com.climbtheworld.app.map.terrain;

import com.climbtheworld.app.storage.TerrainElevation;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;

/**
 * The outline of the cliffs of a terrain tile: the lines along which the slope of the ground
 * passes {@link SlopeOverlayLook#CLIFF_DEGREES}, each the foot of a cliff, where the flatter
 * ground past the line is lower, or its top, where it is higher.
 * <p>
 * The lines are traced between the pixels by marching squares: each square of four pixels, some
 * steep and some not, is crossed by a piece of line, from one of its sides to another. The pieces
 * all go the same way, with the steep ground on their left on a map with the north up, so that
 * each starts where another ends. A tile also traces the squares it shares with the tiles to its
 * east and south, where its lines meet theirs, see {@link SlopeGrid}.
 */
public final class CliffOutline {
	/** The property of the features of {@link #toGeoJson} telling what a line is. */
	public static final String KIND_PROPERTY = "kind";
	private static final int SIZE = SlopeGrid.SIZE;
	private static final int TILE_SIZE = TerrainElevation.TILE_SIZE;
	private static final int NONE = -1;
	// 1 cm.
	private static final double DEGREE_PRECISION = 1e7;

	private final SlopeGrid slopes;
	private final float threshold;
	// A line crosses the sides of the squares, each between two pixels next to each other: the
	// side is told by twice the index of its west or north pixel, plus one when it goes south.
	// The side each piece of line ends on, by the one it starts from.
	private final int[] next = new int[2 * SIZE * SIZE];
	// The sides a piece ends on.
	private final boolean[] ended = new boolean[2 * SIZE * SIZE];
	private final List<Line> lines = new ArrayList<>();

	private CliffOutline(SlopeGrid slopes, float threshold) {
		this.slopes = slopes;
		this.threshold = threshold;
	}

	/**
	 * @return the outline of the cliffs of the tile, each line of one kind from end to end
	 */
	public static List<Line> trace(SlopeGrid slopes) {
		return trace(slopes, SlopeOverlayLook.CLIFF_DEGREES);
	}

	static List<Line> trace(SlopeGrid slopes, float thresholdDegrees) {
		CliffOutline outline = new CliffOutline(slopes, thresholdDegrees);
		outline.crossSquares();
		outline.joinPieces();
		return outline.lines;
	}

	/**
	 * @param tile the tile the lines were traced on
	 * @return the lines as a GeoJSON feature collection, a LineString each, with its
	 * {@link Kind#id} as {@link #KIND_PROPERTY}
	 */
	public static String toGeoJson(List<Line> lines, TerrainTileId tile) {
		StringBuilder json = new StringBuilder("{\"type\":\"FeatureCollection\",\"features\":[");
		for (int i = 0; i < lines.size(); i++) {
			Line line = lines.get(i);
			json.append(i > 0 ? "," : "")
					.append("{\"type\":\"Feature\",\"properties\":{\"").append(KIND_PROPERTY)
					.append("\":\"").append(line.kind.id)
					.append("\"},\"geometry\":{\"type\":\"LineString\",\"coordinates\":[");
			for (int point = 0; point < line.x.length; point++) {
				double[] coordinates = TerrainElevation.toCoordinates(
						tile.x() + line.x[point] / TILE_SIZE,
						tile.y() + line.y[point] / TILE_SIZE, tile.zoom());
				json.append(point > 0 ? ",[" : "[").append(round(coordinates[1]))
						.append(',').append(round(coordinates[0])).append(']');
			}
			json.append("]}}");
		}
		return json.append("]}").toString();
	}

	private static double round(double degrees) {
		return Math.round(degrees * DEGREE_PRECISION) / DEGREE_PRECISION;
	}

	/** Finds the pieces of line crossing each square. */
	private void crossSquares() {
		Arrays.fill(next, NONE);
		for (int y = 0; y < SIZE - 1; y++) {
			for (int x = 0; x < SIZE - 1; x++) {
				crossSquare(x, y);
			}
		}
	}

	private void crossSquare(int x, int y) {
		float northWest = slopes.slope(x, y);
		float northEast = slopes.slope(x + 1, y);
		float southEast = slopes.slope(x + 1, y + 1);
		float southWest = slopes.slope(x, y + 1);
		float sum = northWest + northEast + southEast + southWest;
		if (Float.isNaN(sum)) {
			return;
		}
		int north = side(x, y, false);
		int east = side(x + 1, y, true);
		int south = side(x, y + 1, false);
		int west = side(x, y, true);
		int steep = (northWest >= threshold ? 1 : 0) | (northEast >= threshold ? 2 : 0)
				| (southEast >= threshold ? 4 : 0) | (southWest >= threshold ? 8 : 0);
		switch (steep) {
			case 1:
				cross(west, north);
				break;
			case 2:
				cross(north, east);
				break;
			case 3:
				cross(west, east);
				break;
			case 4:
				cross(east, south);
				break;
			case 6:
				cross(north, south);
				break;
			case 7:
				cross(west, south);
				break;
			case 8:
				cross(south, west);
				break;
			case 9:
				cross(south, north);
				break;
			case 11:
				cross(south, east);
				break;
			case 12:
				cross(east, west);
				break;
			case 13:
				cross(east, north);
				break;
			case 14:
				cross(north, west);
				break;
			// Steep at two opposite corners, which are of one cliff when the middle is steep too.
			case 5:
				if (sum / 4 >= threshold) {
					cross(east, north);
					cross(west, south);
				} else {
					cross(west, north);
					cross(east, south);
				}
				break;
			case 10:
				if (sum / 4 >= threshold) {
					cross(north, west);
					cross(south, east);
				} else {
					cross(north, east);
					cross(south, west);
				}
				break;
			default:
				// All steep, or none.
				break;
		}
	}

	private static int side(int x, int y, boolean southward) {
		return 2 * (y * SIZE + x) + (southward ? 1 : 0);
	}

	private void cross(int from, int to) {
		next[from] = to;
		ended[to] = true;
	}

	/** Joins the pieces end to end into lines, first those with ends, then the rings left. */
	private void joinPieces() {
		for (int side = 0; side < next.length; side++) {
			if (next[side] != NONE && !ended[side]) {
				addLines(follow(side), false);
			}
		}
		for (int side = 0; side < next.length; side++) {
			if (next[side] != NONE) {
				addLines(follow(side), true);
			}
		}
	}

	/**
	 * @return the sides crossed from the one given on, which is also the last one for a ring. The
	 * pieces are forgotten as they are followed
	 */
	private int[] follow(int start) {
		int[] sides = new int[64];
		int count = 0;
		int side = start;
		while (side != NONE) {
			if (count == sides.length) {
				sides = Arrays.copyOf(sides, 2 * count);
			}
			sides[count++] = side;
			int following = next[side];
			next[side] = NONE;
			side = following;
		}
		return Arrays.copyOf(sides, count);
	}

	/**
	 * Adds the line crossing the sides, cut where it goes from foot to top. A small ring is left
	 * out; a line with ends goes on in the next tile, however short it is.
	 */
	private void addLines(int[] sides, boolean ring) {
		double[] x = new double[sides.length];
		double[] y = new double[sides.length];
		for (int i = 0; i < sides.length; i++) {
			int pixel = sides[i] / 2;
			x[i] = pixel % SIZE;
			y[i] = pixel / SIZE;
			// How far along the side the slope is that of the outline.
			float from = slopes.slope(pixel % SIZE, pixel / SIZE);
			if (sides[i] % 2 == 0) {
				x[i] += (threshold - from)
						/ (slopes.slope(pixel % SIZE + 1, pixel / SIZE) - from);
			} else {
				y[i] += (threshold - from)
						/ (slopes.slope(pixel % SIZE, pixel / SIZE + 1) - from);
			}
		}
		if (ring && lengthMeters(x, y) < SlopeOverlayLook.MIN_RING_METERS) {
			return;
		}

		int[] votes = new int[sides.length - 1];
		for (int i = 0; i < votes.length; i++) {
			votes[i] = vote(x[i], y[i], x[i + 1], y[i + 1]);
		}
		Kind[] kinds = kinds(votes, ring);
		int start = 0;
		if (ring) {
			// Not to be cut anywhere but where the kind changes.
			while (start < kinds.length
					&& kinds[start] == kinds[(start + kinds.length - 1) % kinds.length]) {
				start++;
			}
			start %= kinds.length;
		}
		for (int done = 0; done < kinds.length; ) {
			Kind kind = kinds[(start + done) % kinds.length];
			int length = 1;
			while (done + length < kinds.length
					&& kinds[(start + done + length) % kinds.length] == kind) {
				length++;
			}
			double[] lineX = new double[length + 1];
			double[] lineY = new double[length + 1];
			for (int i = 0; i <= length; i++) {
				// The last point of a ring is its first one.
				int point = ring ? (start + done + i) % kinds.length : done + i;
				lineX[i] = x[point];
				lineY[i] = y[point];
			}
			lines.add(simplified(kind, lineX, lineY));
			done += length;
		}
	}

	private double lengthMeters(double[] x, double[] y) {
		double length = 0;
		for (int i = 1; i < x.length; i++) {
			length += Math.hypot(x[i] - x[i - 1], y[i] - y[i - 1])
					* slopes.pixelMeters((int) y[i]);
		}
		return length;
	}

	/**
	 * Whether the ground falls or rises where a piece of line leaves the cliff, square to the
	 * piece.
	 *
	 * @return below 0 when it falls, the foot of the cliff; above 0 when it rises, its top; 0
	 * when it does neither, or the piece has no length
	 */
	private int vote(double fromX, double fromY, double toX, double toY) {
		double middleX = (fromX + toX) / 2;
		double middleY = (fromY + toY) / 2;
		int left = Math.min((int) middleX, SIZE - 2);
		int top = Math.min((int) middleY, SIZE - 2);
		double shareX = middleX - left;
		double shareY = middleY - top;
		double eastward = mix(mix(slopes.eastward(left, top),
				slopes.eastward(left + 1, top), shareX), mix(slopes.eastward(left, top + 1),
				slopes.eastward(left + 1, top + 1), shareX), shareY);
		double southward = mix(mix(slopes.southward(left, top),
				slopes.southward(left + 1, top), shareX), mix(slopes.southward(left, top + 1),
				slopes.southward(left + 1, top + 1), shareX), shareY);
		// The cliff is on the left of the piece, so the way out of it is to the right.
		double outX = fromY - toY;
		double outY = toX - fromX;
		return (int) Math.signum(eastward * outX + southward * outY);
	}

	private static double mix(double from, double to, double share) {
		return from + (to - from) * share;
	}

	/**
	 * The kind of each piece of a line, as most of the pieces around it have it, itself included:
	 * at the ends of a cliff, where the ground neither falls nor rises across the line, single
	 * pieces would otherwise go from one to the other.
	 */
	static Kind[] kinds(int[] votes, boolean ring) {
		int reach = SlopeOverlayLook.VOTING_NEIGHBOURS;
		Kind[] kinds = new Kind[votes.length];
		Kind last = null;
		int firstKnown = votes.length;
		for (int i = 0; i < votes.length; i++) {
			int sum = 0;
			for (int j = i - reach; j <= i + reach; j++) {
				if (ring) {
					sum += votes[Math.floorMod(j, votes.length)];
				} else if (j >= 0 && j < votes.length) {
					sum += votes[j];
				}
			}
			if (sum == 0) {
				sum = votes[i];
			}
			if (sum != 0) {
				last = sum < 0 ? Kind.FOOT : Kind.TOP;
				firstKnown = Math.min(firstKnown, i);
			}
			// As the piece before it when there is no telling.
			kinds[i] = last;
		}
		Arrays.fill(kinds, 0, firstKnown,
				firstKnown < votes.length ? kinds[firstKnown] : Kind.TOP);
		return kinds;
	}

	/**
	 * The line without the points it does without, by Douglas-Peucker, its ends kept, placed from
	 * the corner of the tile rather than from its first pixel.
	 */
	private static Line simplified(Kind kind, double[] x, double[] y) {
		boolean[] kept = new boolean[x.length];
		kept[0] = true;
		kept[x.length - 1] = true;
		int count = 2;
		Deque<int[]> stretches = new ArrayDeque<>();
		stretches.push(new int[]{0, x.length - 1});
		while (!stretches.isEmpty()) {
			int[] stretch = stretches.pop();
			int farthest = NONE;
			double farthestDistance = SlopeOverlayLook.SIMPLIFY_PIXELS;
			for (int i = stretch[0] + 1; i < stretch[1]; i++) {
				double distance = distance(x[i], y[i], x[stretch[0]], y[stretch[0]],
						x[stretch[1]], y[stretch[1]]);
				if (distance > farthestDistance) {
					farthest = i;
					farthestDistance = distance;
				}
			}
			if (farthest != NONE) {
				kept[farthest] = true;
				count++;
				stretches.push(new int[]{stretch[0], farthest});
				stretches.push(new int[]{farthest, stretch[1]});
			}
		}
		double[] keptX = new double[count];
		double[] keptY = new double[count];
		int index = 0;
		for (int i = 0; i < x.length; i++) {
			if (kept[i]) {
				// The middle of a pixel is half a pixel in from its corner.
				keptX[index] = x[i] + 0.5;
				keptY[index++] = y[i] + 0.5;
			}
		}
		return new Line(kind, keptX, keptY);
	}

	/** How far a point is from the stretch between two others, which may be the same. */
	private static double distance(double x, double y, double fromX, double fromY, double toX,
	                               double toY) {
		double alongX = toX - fromX;
		double alongY = toY - fromY;
		double squaredLength = alongX * alongX + alongY * alongY;
		double share = squaredLength == 0 ? 0 : Math.max(0, Math.min(1,
				((x - fromX) * alongX + (y - fromY) * alongY) / squaredLength));
		return Math.hypot(x - fromX - share * alongX, y - fromY - share * alongY);
	}

	/** What a line of the outline is to its cliff. */
	public enum Kind {
		/** The flatter ground past the line is lower. */
		FOOT("foot"),
		/** The flatter ground past the line is higher. */
		TOP("top");

		/** Its name in the features of {@link #toGeoJson}. */
		public final String id;

		Kind(String id) {
			this.id = id;
		}
	}

	/**
	 * A line of the outline, by the positions of its points, in pixels of the terrain from the
	 * north west corner of the tile. The line of a whole ring ends on the point it starts from.
	 */
	public record Line(Kind kind, double[] x, double[] y) {
	}
}
