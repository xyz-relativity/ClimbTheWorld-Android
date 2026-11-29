package com.climbtheworld.app.map.marker;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The grade chart of a crag's or area's pin: a ring around the pin's big circle, cut in equal
 * slices, one for each band of grades of the scale, whatever the routes, so that a grade is
 * always at the same place. The pin gives every grade a band of its own; {@link #bands} makes
 * one of each whole grade with its minus and plus instead. A slice with no route stays
 * empty, and one with routes is filled, in the colour of its grades, from the big circle
 * outwards, as far as its count against the largest count of the pin, so every pin uses its
 * room, the total being the count the pin shows. The ring is open at the bottom, where the pin's
 * second circle is: the slices go clockwise from one side of it to the other, easiest first, so
 * the easier grades are on the left and the harder ones on the right.
 */
public final class GradePie {
	/**
	 * The slice of a band of grades, in the canvas' degrees: clockwise, from the right.
	 *
	 * @param grade the grade index in the middle of the band, whose colour the slice wears
	 * @param fill  how much of the slice is filled, from the big circle outwards: 0 with no
	 *              route, 1 for the largest count of the pin
	 */
	public record Slice(int grade, float startDegrees, float sweepDegrees, float fill) {
	}

	private GradePie() {
	}

	/**
	 * The band of each grade of a scale: the grades that share their whole number, such as 6-, 6
	 * and 6+, make one band.
	 *
	 * @param gradeNames the name of each grade index, easiest first, starting with its whole
	 *                   number, as the UIAA grades do
	 * @return the band of each grade index, from 0, never going down; a name with no number
	 * stays in the band before it
	 */
	public static int[] bands(String[] gradeNames) {
		int[] result = new int[gradeNames.length];
		int band = -1;
		String bandNumber = null;
		for (int grade = 0; grade < gradeNames.length; grade++) {
			String number = leadingNumber(gradeNames[grade]);
			if (band < 0 || (!number.isEmpty() && !number.equals(bandNumber))) {
				band++;
				bandNumber = number;
			}
			result[grade] = band;
		}
		return result;
	}

	private static String leadingNumber(String gradeName) {
		int end = 0;
		while (end < gradeName.length() && Character.isDigit(gradeName.charAt(end))) {
			end++;
		}
		return gradeName.substring(0, end);
	}

	/**
	 * @param gradeCounts  route count per grade index; unknown grades (negative) and grades past
	 *                     the scale are left out
	 * @param bands        the band of each grade index of the scale, see {@link #bands}
	 * @param startDegrees where the first slice starts
	 * @param sweepDegrees how much of the turn the slices share
	 * @param minFill      the least fill of a slice with routes, so that a lone route shows next
	 *                     to a large count
	 * @return the slice of every band of the scale, easiest first
	 */
	public static List<Slice> slices(Map<Integer, Integer> gradeCounts, int[] bands,
	                                 float startDegrees, float sweepDegrees, float minFill) {
		List<Slice> result = new ArrayList<>();
		if (bands.length == 0) {
			return result;
		}
		int bandCount = bands[bands.length - 1] + 1;
		int[] counts = new int[bandCount];
		int[] firstGrades = new int[bandCount];
		int[] lastGrades = new int[bandCount];
		int largest = 0;
		for (int grade = bands.length - 1; grade >= 0; grade--) {
			firstGrades[bands[grade]] = grade;
		}
		for (int grade = 0; grade < bands.length; grade++) {
			int band = bands[grade];
			lastGrades[band] = grade;
			Integer count = gradeCounts.get(grade);
			if (count != null && count > 0) {
				counts[band] += count;
				largest = Math.max(largest, counts[band]);
			}
		}
		float sweep = sweepDegrees / bandCount;
		for (int band = 0; band < bandCount; band++) {
			float fill = counts[band] <= 0 ? 0
					: Math.min(1, Math.max(minFill, (float) counts[band] / largest));
			result.add(new Slice((firstGrades[band] + lastGrades[band]) / 2,
					startDegrees + band * sweep, sweep, fill));
		}
		return result;
	}
}
