package com.climbtheworld.app.map.marker;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public class GradeSpokesTest {
	private static final float DELTA = 0.001f;
	private static final float CENTER_X = 100;
	private static final float CENTER_Y = 200;
	private static final float INNER_RADIUS = 10;
	private static final float MAX_LENGTH = 8;
	private static final float MIN_LENGTH = 1;

	private static Map<Integer, Integer> counts(int... gradeAndCount) {
		Map<Integer, Integer> result = new TreeMap<>();
		for (int i = 0; i < gradeAndCount.length; i += 2) {
			result.put(gradeAndCount[i], gradeAndCount[i + 1]);
		}
		return result;
	}

	private static List<GradeSpokes.Spoke> spokes(Map<Integer, Integer> gradeCounts,
	                                              int gradeCount) {
		return GradeSpokes.spokes(gradeCounts, gradeCount, CENTER_X, CENTER_Y, INNER_RADIUS,
				MAX_LENGTH, MIN_LENGTH);
	}

	private static float length(GradeSpokes.Spoke spoke) {
		return (float) Math.hypot(spoke.endX() - spoke.startX(), spoke.endY() - spoke.startY());
	}

	private static float startRadius(GradeSpokes.Spoke spoke) {
		return (float) Math.hypot(spoke.startX() - CENTER_X, spoke.startY() - CENTER_Y);
	}

	@Test
	public void easierHalfIsOnTheLeftAndHarderHalfOnTheRight() {
		List<GradeSpokes.Spoke> spokes = spokes(counts(0, 1, 4, 1, 5, 1, 9, 1), 10);

		assertEquals(4, spokes.size());
		assertTrue(spokes.get(0).endX() < spokes.get(0).startX());
		assertTrue(spokes.get(1).endX() < spokes.get(1).startX());
		assertTrue(spokes.get(2).endX() > spokes.get(2).startX());
		assertTrue(spokes.get(3).endX() > spokes.get(3).startX());
	}

	@Test
	public void gradesGoClockwiseUpTheLeftSideAndDownTheRightSide() {
		List<GradeSpokes.Spoke> spokes = spokes(counts(0, 1, 2, 1, 4, 1, 5, 1, 7, 1, 9, 1), 10);

		// Up the left side, y growing downwards.
		assertTrue(spokes.get(0).endY() > spokes.get(1).endY());
		assertTrue(spokes.get(1).endY() > spokes.get(2).endY());
		// Down the right side.
		assertTrue(spokes.get(3).endY() < spokes.get(4).endY());
		assertTrue(spokes.get(4).endY() < spokes.get(5).endY());
		// The easiest and the hardest point down, clear of the stem, the middle ones up, clear
		// of the big circle.
		assertTrue(spokes.get(0).endY() > CENTER_Y);
		assertTrue(spokes.get(5).endY() > CENTER_Y);
		assertTrue(spokes.get(2).endY() < CENTER_Y);
		assertTrue(spokes.get(3).endY() < CENTER_Y);
	}

	@Test
	public void theTwoSidesMirrorEachOther() {
		List<GradeSpokes.Spoke> spokes = spokes(counts(1, 3, 8, 3), 10);

		assertEquals(CENTER_X - spokes.get(0).endX(), spokes.get(1).endX() - CENTER_X, DELTA);
		assertEquals(spokes.get(0).endY(), spokes.get(1).endY(), DELTA);
	}

	@Test
	public void spokesStayBetweenTheBigCircleAndTheStem() {
		for (int gradeCount : new int[]{1, 2, 7, 45}) {
			for (int grade = 0; grade < gradeCount; grade++) {
				double elevation = GradeSpokes.elevationDegrees(grade, gradeCount);
				assertTrue(elevation <= GradeSpokes.RISE_DEGREES);
				assertTrue(elevation >= -GradeSpokes.FALL_DEGREES);
			}
		}
	}

	@Test
	public void aGradeIsAlwaysAtTheSamePlace() {
		GradeSpokes.Spoke alone = spokes(counts(3, 2), 10).get(0);
		GradeSpokes.Spoke withOthers = spokes(counts(0, 2, 3, 2, 9, 2), 10).get(1);

		assertEquals(3, withOthers.grade());
		assertEquals(alone.startX(), withOthers.startX(), DELTA);
		assertEquals(alone.startY(), withOthers.startY(), DELTA);
		assertEquals(alone.endX(), withOthers.endX(), DELTA);
		assertEquals(alone.endY(), withOthers.endY(), DELTA);
	}

	@Test
	public void spokesStartOffTheCircleAndAreAsLongAsTheirShareOfTheLargestCount() {
		List<GradeSpokes.Spoke> spokes = spokes(counts(2, 4, 6, 8, 7, 2), 10);

		for (GradeSpokes.Spoke spoke : spokes) {
			assertEquals(INNER_RADIUS, startRadius(spoke), DELTA);
		}
		assertEquals(MAX_LENGTH / 2, length(spokes.get(0)), DELTA);
		assertEquals(MAX_LENGTH, length(spokes.get(1)), DELTA);
		assertEquals(MAX_LENGTH / 4, length(spokes.get(2)), DELTA);
	}

	@Test
	public void aLoneRouteShowsNextToALargeCount() {
		List<GradeSpokes.Spoke> spokes = spokes(counts(2, 1, 6, 100), 10);

		assertEquals(MIN_LENGTH, length(spokes.get(0)), DELTA);
		assertEquals(MAX_LENGTH, length(spokes.get(1)), DELTA);
	}

	@Test
	public void unknownGradesAndGradesPastTheScaleAreLeftOut() {
		List<GradeSpokes.Spoke> spokes = spokes(counts(-1, 50, 3, 2, 10, 50), 10);

		assertEquals(1, spokes.size());
		assertEquals(3, spokes.get(0).grade());
		// Against the largest count on the scale, not the ones left out.
		assertEquals(MAX_LENGTH, length(spokes.get(0)), DELTA);
	}

	@Test
	public void noRoutesNoSpokes() {
		assertTrue(spokes(Collections.emptyMap(), 10).isEmpty());
		assertTrue(spokes(counts(3, 0), 10).isEmpty());
	}
}
