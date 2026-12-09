package com.climbtheworld.app.map.marker;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The head of a route top's pin is drawn in code, over the drawable of what hangs under it, so
 * the two have to fit: the head where the route pin has its own, and the chains of the drawable
 * starting at the bolts of the head.
 */
public class RouteTopPinTest {
	private static final String ANDROID_NS = "http://schemas.android.com/apk/res/android";
	private static final Pattern MOVE = Pattern.compile("M(-?[\\d.]+),(-?[\\d.]+)");

	@Test
	public void headIsCentredOnTheDrawables() throws Exception {
		assertHeadIsCentredOn("ic_poi_route_top.xml");
		assertHeadIsCentredOn("ic_poi_pitch_anchor.xml");
	}

	private static void assertHeadIsCentredOn(String drawable) throws Exception {
		Element vector = SlimPinShapeTest.loadVector(drawable);
		float width = Float.parseFloat(vector.getAttributeNS(ANDROID_NS, "viewportWidth"));
		assertEquals(width / 2, RouteTopPin.HEAD_CENTER_X, 0.001f);
		// The outline of the head, half inside and half outside, fits the drawable.
		assertTrue(RouteTopPin.HEAD_RADIUS + RouteTopPin.LINE_WIDTH / 2 <= width / 2);
		assertTrue(RouteTopPin.HEAD_CENTER_Y - RouteTopPin.HEAD_RADIUS
				- RouteTopPin.LINE_WIDTH / 2 >= 0);
		// As the viewport of the route pin, the drawable's is in dp.
		assertEquals(vector.getAttributeNS(ANDROID_NS, "viewportWidth") + "dp",
				vector.getAttributeNS(ANDROID_NS, "width"));
		assertEquals(vector.getAttributeNS(ANDROID_NS, "viewportHeight") + "dp",
				vector.getAttributeNS(ANDROID_NS, "height"));
	}

	@Test
	public void stemOfThePitchAnchorStartsUnderTheHead() throws Exception {
		// The stem is the first path, and starts with a move.
		NodeList paths = SlimPinShapeTest.loadVector("ic_poi_pitch_anchor.xml")
				.getElementsByTagName("path");
		Matcher start = MOVE.matcher(
				((Element) paths.item(0)).getAttributeNS(ANDROID_NS, "pathData"));
		assertTrue(start.find());
		double fromCentre = Math.hypot(
				Float.parseFloat(start.group(1)) - RouteTopPin.HEAD_CENTER_X,
				Float.parseFloat(start.group(2)) - RouteTopPin.HEAD_CENTER_Y);
		assertTrue(fromCentre < RouteTopPin.HEAD_RADIUS);
	}

	@Test
	public void boltsAreOnTheOutlineOfTheHeadOneOnEachSide() {
		float fromCentre = (float) Math.hypot(RouteTopPin.BOLT_OFFSET_X,
				RouteTopPin.BOLT_Y - RouteTopPin.HEAD_CENTER_Y);
		assertEquals(RouteTopPin.HEAD_RADIUS, fromCentre, 0.001f);
		assertTrue(RouteTopPin.BOLT_Y > RouteTopPin.HEAD_CENTER_Y);
		assertTrue(RouteTopPin.BOLT_OFFSET_X > RouteTopPin.BOLT_RADIUS);
	}

	@Test
	public void chainsOfTheDrawableStartUnderTheBolts() throws Exception {
		// The chains are the second path: two lines, each starting with a move.
		NodeList paths = SlimPinShapeTest.loadVector("ic_poi_route_top.xml")
				.getElementsByTagName("path");
		String chains = ((Element) paths.item(1)).getAttributeNS(ANDROID_NS, "pathData");
		List<float[]> starts = new ArrayList<>();
		Matcher matcher = MOVE.matcher(chains);
		while (matcher.find()) {
			starts.add(new float[]{Float.parseFloat(matcher.group(1)),
					Float.parseFloat(matcher.group(2))});
		}
		assertEquals(2, starts.size());
		float[] boltsX = {RouteTopPin.HEAD_CENTER_X - RouteTopPin.BOLT_OFFSET_X,
				RouteTopPin.HEAD_CENTER_X + RouteTopPin.BOLT_OFFSET_X};
		for (int index = 0; index < 2; index++) {
			double fromBolt = Math.hypot(starts.get(index)[0] - boltsX[index],
					starts.get(index)[1] - RouteTopPin.BOLT_Y);
			assertTrue("chain " + index + " starts " + fromBolt + " dp from its bolt",
					fromBolt < RouteTopPin.BOLT_RADIUS);
		}
	}

	@Test
	public void slicesAreEqualFromTheTopClockwise() {
		assertEquals(360f, RouteTopPin.sweepDegrees(1), 0.001f);
		assertEquals(120f, RouteTopPin.sweepDegrees(3), 0.001f);
		// Canvas.drawArc counts from 3 o'clock, clockwise.
		assertEquals(-90f, RouteTopPin.startDegrees(0, 3), 0.001f);
		assertEquals(30f, RouteTopPin.startDegrees(1, 3), 0.001f);
		assertEquals(150f, RouteTopPin.startDegrees(2, 3), 0.001f);
		assertEquals(90f, RouteTopPin.startDegrees(1, 2), 0.001f);
	}

	@Test
	public void countShowsOnceTheRoutesAreKnown() {
		assertEquals("", RouteTopPin.count(0));
		assertEquals("1", RouteTopPin.count(1));
		assertEquals("2", RouteTopPin.count(2));
		assertEquals("12", RouteTopPin.count(12));
	}
}
