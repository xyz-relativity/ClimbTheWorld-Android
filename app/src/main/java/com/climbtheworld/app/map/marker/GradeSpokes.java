package com.climbtheworld.app.map.marker;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The grade spokes of a crag's or area's pin: the histogram of its routes' grades bent around the
 * pin's small circle, one spoke per grade with routes, pointing away from the circle. Its axis is
 * the whole grade scale, whatever the routes, so that a grade is always at the same place, as in
 * {@link com.climbtheworld.app.utils.views.GradeHistogram}. It reads as a gauge, clockwise: from
 * the easiest grade at the lower left, up the left side, then, past the pin's big circle, down
 * the right side to the hardest at the lower right; the stem keeps the bottom. A spoke is as long
 * as its count against the largest count of the pin, so every pin uses its room, the total being
 * the count the pin shows.
 */
public final class GradeSpokes {
	// How far each side's fan reaches above the horizontal, where the big circle starts, and below
	// it, where the stem does.
	static final double RISE_DEGREES = 30;
	static final double FALL_DEGREES = 60;

	/** A grade's spoke, from the small circle outwards, in the units of the centre given. */
	public record Spoke(int grade, float startX, float startY, float endX, float endY) {
	}

	private GradeSpokes() {
	}

	/**
	 * @param gradeCounts route count per grade index; unknown grades (negative) and grades past
	 *                    the scale are left out
	 * @param gradeCount  how many grades the axis has
	 * @param centerX     the centre of the small circle, y growing downwards
	 * @param innerRadius where the spokes start, off the small circle
	 * @param maxLength   the length of the spoke of the largest count
	 * @param minLength   the least length of a spoke, so that a lone route shows next to a large
	 *                    count
	 * @return the spokes of the grades with routes, easiest first
	 */
	public static List<Spoke> spokes(Map<Integer, Integer> gradeCounts, int gradeCount,
	                                 float centerX, float centerY, float innerRadius,
	                                 float maxLength, float minLength) {
		List<Spoke> result = new ArrayList<>();
		int largest = 0;
		for (int grade = 0; grade < gradeCount; grade++) {
			largest = Math.max(largest, countOf(gradeCounts, grade));
		}
		if (largest <= 0) {
			return result;
		}
		for (int grade = 0; grade < gradeCount; grade++) {
			int count = countOf(gradeCounts, grade);
			if (count <= 0) {
				continue;
			}
			double angle = Math.toRadians(elevationDegrees(grade, gradeCount));
			// The easier half is on the left.
			double side = 2 * grade + 1 < gradeCount ? -1 : 1;
			double directionX = side * Math.cos(angle);
			double directionY = -Math.sin(angle);
			float length = Math.min(maxLength,
					Math.max(minLength, maxLength * count / largest));
			result.add(new Spoke(grade,
					(float) (centerX + directionX * innerRadius),
					(float) (centerY + directionY * innerRadius),
					(float) (centerX + directionX * (innerRadius + length)),
					(float) (centerY + directionY * (innerRadius + length))));
		}
		return result;
	}

	/**
	 * How far above the horizontal the grade's spoke points, below it when negative: the left
	 * side climbs from the lowest spoke to the highest over the easier half of the scale, the
	 * right side comes back down over the harder half.
	 */
	static double elevationDegrees(int grade, int gradeCount) {
		double position = (grade + 0.5) / gradeCount;
		double sweep = RISE_DEGREES + FALL_DEGREES;
		return position < 0.5 ? -FALL_DEGREES + 2 * position * sweep
				: RISE_DEGREES - 2 * (position - 0.5) * sweep;
	}

	private static int countOf(Map<Integer, Integer> gradeCounts, int grade) {
		Integer result = gradeCounts.get(grade);
		return result != null ? result : 0;
	}
}
