package com.climbtheworld.app.map.marker;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public class GradePieTest {
	private static final float DELTA = 0.001f;

	private static Map<Integer, Integer> counts(int... gradeAndCount) {
		Map<Integer, Integer> result = new TreeMap<>();
		for (int i = 0; i < gradeAndCount.length; i += 2) {
			result.put(gradeAndCount[i], gradeAndCount[i + 1]);
		}
		return result;
	}

	/** Every grade a band of its own. */
	private static int[] each(int gradeCount) {
		int[] bands = new int[gradeCount];
		for (int grade = 0; grade < gradeCount; grade++) {
			bands[grade] = grade;
		}
		return bands;
	}

	@Test
	public void gradesOfAWholeNumberMakeOneBand() {
		// As the UIAA column of the grade table: a blank row shows the grade above it.
		assertArrayEquals(new int[]{0, 0, 0, 1, 1, 1, 1, 2, 2, 3, 3, 3, 4},
				GradePie.bands(new String[]{"1-", "1", "1+", "2-", "2", "2+", "2+", "3-", "3",
						"10-", "10", "10+", "11-"}));
		assertArrayEquals(new int[]{0, 0, 1}, GradePie.bands(new String[]{"", "?", "1"}));
		assertEquals(0, GradePie.bands(new String[]{}).length);
	}

	@Test
	public void aSliceCountsTheRoutesOfItsWholeBand() {
		int[] bands = {0, 0, 0, 1, 1, 1, 2, 2, 2, 3, 3, 3};
		// 2 + 2 routes of the second band against the 8 of the last one.
		List<GradePie.Slice> slices =
				GradePie.slices(counts(3, 2, 5, 2, 10, 8), bands, 105, 330, 0);

		// One equal slice for each band, whatever the grades in it.
		assertEquals(4, slices.size());
		assertEquals(82.5f, slices.get(1).sweepDegrees(), DELTA);
		assertEquals(105 + 82.5f, slices.get(1).startDegrees(), DELTA);
		assertEquals(0, slices.get(0).fill(), DELTA);
		assertEquals(0.5f, slices.get(1).fill(), DELTA);
		assertEquals(0, slices.get(2).fill(), DELTA);
		assertEquals(1, slices.get(3).fill(), DELTA);
		// In the colour of the middle of its band.
		assertEquals(4, slices.get(1).grade());
		assertEquals(10, slices.get(3).grade());
	}

	@Test
	public void everyGradeHasAnEqualSliceWhateverTheRoutes() {
		// Open over 30 degrees at the bottom, as the pin's: from 105 degrees round to 75.
		List<GradePie.Slice> slices = GradePie.slices(counts(2, 1, 5, 2), each(10), 105, 330, 0);

		assertEquals(10, slices.size());
		for (int grade = 0; grade < 10; grade++) {
			assertEquals(grade, slices.get(grade).grade());
			assertEquals(33, slices.get(grade).sweepDegrees(), DELTA);
			assertEquals(105 + 33 * grade, slices.get(grade).startDegrees(), DELTA);
		}
		// The last one ends where the ring does.
		assertEquals(105 + 330, slices.get(9).startDegrees() + slices.get(9).sweepDegrees(),
				DELTA);
	}

	@Test
	public void aGradeIsAlwaysAtTheSamePlace() {
		GradePie.Slice alone = GradePie.slices(counts(3, 2), each(10), 105, 330, 0).get(3);
		GradePie.Slice withOthers =
				GradePie.slices(counts(0, 2, 3, 2, 9, 2), each(10), 105, 330, 0).get(3);

		assertEquals(alone.startDegrees(), withOthers.startDegrees(), DELTA);
		assertEquals(alone.sweepDegrees(), withOthers.sweepDegrees(), DELTA);
	}

	@Test
	public void slicesFillByTheirShareOfTheLargestCountAndTheOthersStayEmpty() {
		List<GradePie.Slice> slices = GradePie.slices(counts(2, 4, 6, 8, 7, 2), each(10), 105, 330, 0);

		assertEquals(0.5f, slices.get(2).fill(), DELTA);
		assertEquals(1, slices.get(6).fill(), DELTA);
		assertEquals(0.25f, slices.get(7).fill(), DELTA);
		for (int grade : new int[]{0, 1, 3, 4, 5, 8, 9}) {
			assertEquals(0, slices.get(grade).fill(), DELTA);
		}
	}

	@Test
	public void aLoneRouteShowsNextToALargeCount() {
		List<GradePie.Slice> slices = GradePie.slices(counts(2, 1, 6, 100), each(10), 105, 330, 0.3f);

		assertEquals(0.3f, slices.get(2).fill(), DELTA);
		assertEquals(1, slices.get(6).fill(), DELTA);
		// Not an empty slice.
		assertEquals(0, slices.get(3).fill(), DELTA);
	}

	@Test
	public void unknownGradesAndGradesPastTheScaleAreLeftOut() {
		List<GradePie.Slice> slices =
				GradePie.slices(counts(-1, 50, 3, 2, 10, 50), each(10), 105, 330, 0.3f);

		assertEquals(10, slices.size());
		// Against the largest count on the scale, not the ones left out.
		assertEquals(1, slices.get(3).fill(), DELTA);
	}

	@Test
	public void noRoutesEverySliceIsEmpty() {
		for (Map<Integer, Integer> none : List.of(Collections.<Integer, Integer>emptyMap(),
				counts(3, 0))) {
			List<GradePie.Slice> slices = GradePie.slices(none, each(10), 105, 330, 0.3f);
			assertEquals(10, slices.size());
			for (GradePie.Slice slice : slices) {
				assertEquals(0, slice.fill(), DELTA);
			}
		}
		assertTrue(GradePie.slices(Collections.emptyMap(), each(0), 105, 330, 0.3f).isEmpty());
	}
}
