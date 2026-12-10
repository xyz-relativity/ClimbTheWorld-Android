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
 * The pin of an anchor is drawn in code, in the shape of the route pin with a body as long as
 * its routes are many, so its numbers have to be those of the route pin's drawable, and the
 * icons of its head have to fit in the head.
 */
public class RouteTopPinTest {
	private static final String ANDROID_NS = "http://schemas.android.com/apk/res/android";
	private static final Pattern NUMBER = Pattern.compile("-?(?:\\d+\\.?\\d*|\\.\\d+)");
	private static final String[] ICONS = {"ic_route_top.xml", "ic_pitch_anchor.xml"};

	@Test
	public void shapeIsThatOfTheRoutePin() throws Exception {
		Element vector = SlimPinShapeTest.loadVector("ic_poi_route.xml");
		Element outline = (Element) vector.getElementsByTagName("path").item(0);
		// From the left of the body, under the head, down round its end to the tip, up its
		// right side, and over the head.
		float bottom = RouteTopPin.ROUTE_BODY_BOTTOM;
		float[] expected = {
				RouteTopPin.BODY_LEFT, RouteTopPin.BODY_TOP,
				RouteTopPin.BODY_LEFT, bottom,
				RouteTopPin.END_RADIUS, RouteTopPin.END_RADIUS, 0, 0, 0,
				RouteTopPin.TIP_LEFT, bottom + RouteTopPin.TIP_START,
				RouteTopPin.TIP_LEFT, bottom + RouteTopPin.TIP_SHOULDER,
				RouteTopPin.HEAD_CENTER_X, bottom + RouteTopPin.TIP_POINT,
				RouteTopPin.TIP_RIGHT, bottom + RouteTopPin.TIP_SHOULDER,
				RouteTopPin.TIP_RIGHT, bottom + RouteTopPin.TIP_START,
				RouteTopPin.END_RADIUS, RouteTopPin.END_RADIUS, 0, 0, 0,
				RouteTopPin.BODY_RIGHT, bottom,
				RouteTopPin.BODY_RIGHT, RouteTopPin.BODY_TOP,
				RouteTopPin.HEAD_RADIUS, RouteTopPin.HEAD_RADIUS, 0, 1, 0,
				RouteTopPin.BODY_LEFT, RouteTopPin.BODY_TOP};
		List<Float> numbers = numbers(outline.getAttributeNS(ANDROID_NS, "pathData"));
		assertEquals(expected.length, numbers.size());
		for (int index = 0; index < expected.length; index++) {
			assertEquals("number " + index + " of the outline of ic_poi_route.xml",
					expected[index], numbers.get(index), 0.001f);
		}

		assertEquals(Float.parseFloat(vector.getAttributeNS(ANDROID_NS, "viewportWidth")),
				RouteTopPin.WIDTH, 0.001f);
		assertEquals(RouteTopPin.WIDTH / 2, RouteTopPin.HEAD_CENTER_X, 0.001f);
		assertEquals(Float.parseFloat(outline.getAttributeNS(ANDROID_NS, "strokeWidth")),
				RouteTopPin.LINE_WIDTH, 0.001f);
	}

	@Test
	public void outlineMeetsTheBodyAndTheTip() {
		// The head ends where the body starts, on each side.
		double start = Math.toRadians(RouteTopPin.headStartDegrees());
		assertEquals(RouteTopPin.BODY_RIGHT,
				RouteTopPin.HEAD_CENTER_X + RouteTopPin.HEAD_RADIUS * Math.cos(start), 0.01);
		assertEquals(RouteTopPin.BODY_TOP,
				RouteTopPin.HEAD_CENTER_Y + RouteTopPin.HEAD_RADIUS * Math.sin(start), 0.01);
		double end = Math.toRadians(
				RouteTopPin.headStartDegrees() + RouteTopPin.headSweepDegrees());
		assertEquals(RouteTopPin.BODY_LEFT,
				RouteTopPin.HEAD_CENTER_X + RouteTopPin.HEAD_RADIUS * Math.cos(end), 0.01);
		assertEquals(RouteTopPin.BODY_TOP,
				RouteTopPin.HEAD_CENTER_Y + RouteTopPin.HEAD_RADIUS * Math.sin(end), 0.01);
		// Over the top of the head, the long way round.
		assertTrue(RouteTopPin.headSweepDegrees() < -180);

		// The rounded end, from the side of the body, ends where the tip starts.
		double tip = Math.toRadians(RouteTopPin.endSweepDegrees());
		assertEquals(RouteTopPin.TIP_RIGHT,
				RouteTopPin.HEAD_CENTER_X + RouteTopPin.END_RADIUS * Math.cos(tip), 0.01);
		assertEquals(RouteTopPin.TIP_START, RouteTopPin.END_RADIUS * Math.sin(tip), 0.01);
	}

	@Test
	public void bodyHasACellForEachRoute() {
		assertEquals(1, RouteTopPin.cells(1));
		assertEquals(3, RouteTopPin.cells(3));
		assertEquals(RouteTopPin.CELL_HEIGHT, RouteTopPin.bodyLength(1), 0.001f);
		assertEquals(3 * RouteTopPin.CELL_HEIGHT, RouteTopPin.bodyLength(3), 0.001f);
		assertEquals(RouteTopPin.CELL_HEIGHT, RouteTopPin.cellHeight(3), 0.001f);
		// One under the other, from the head down to the end of the body.
		assertEquals(RouteTopPin.BODY_TOP, RouteTopPin.cellTop(0, 3), 0.001f);
		assertEquals(RouteTopPin.BODY_TOP + RouteTopPin.CELL_HEIGHT, RouteTopPin.cellTop(1, 3),
				0.001f);
		assertEquals(RouteTopPin.bodyBottom(3), RouteTopPin.cellTop(3, 3), 0.001f);
		assertTrue(RouteTopPin.height(3) > RouteTopPin.height(2));
		assertTrue(RouteTopPin.height(2) > RouteTopPin.height(1));
	}

	@Test
	public void topOfUnknownRoutesKeepsOneCell() {
		assertEquals(1, RouteTopPin.cells(0));
		assertEquals(RouteTopPin.height(1), RouteTopPin.height(0), 0.001f);
		assertEquals(RouteTopPin.bodyBottom(0), RouteTopPin.cellTop(1, 0), 0.001f);
	}

	@Test
	public void pinIsNeverTallerThanTheRoutePin() throws Exception {
		float routePinHeight = Float.parseFloat(SlimPinShapeTest.loadVector("ic_poi_route.xml")
				.getAttributeNS(ANDROID_NS, "viewportHeight"));
		float tallest = 0;
		for (int routes = 0; routes <= 60; routes++) {
			tallest = Math.max(tallest, RouteTopPin.height(routes));
			assertTrue(routes + " routes", RouteTopPin.height(routes) <= routePinHeight + 0.001f);
			// The cells of a body that would be too long share what it has.
			assertEquals(RouteTopPin.bodyLength(routes),
					RouteTopPin.cells(routes) * RouteTopPin.cellHeight(routes), 0.001f);
			assertEquals(RouteTopPin.bodyBottom(routes),
					RouteTopPin.cellTop(RouteTopPin.cells(routes), routes), 0.001f);
		}
		// With enough routes, it is the route pin.
		assertEquals(routePinHeight, tallest, 0.001f);
		assertTrue(RouteTopPin.cellHeight(60) < RouteTopPin.CELL_HEIGHT);
	}

	@Test
	public void iconsAreOnTheSquareOfTheHeadInDp() throws Exception {
		for (String icon : ICONS) {
			Element vector = SlimPinShapeTest.loadVector(icon);
			assertEquals(icon, RouteTopPin.WIDTH,
					Float.parseFloat(vector.getAttributeNS(ANDROID_NS, "viewportWidth")), 0.001f);
			assertEquals(icon, 2 * RouteTopPin.HEAD_CENTER_Y,
					Float.parseFloat(vector.getAttributeNS(ANDROID_NS, "viewportHeight")), 0.001f);
			assertEquals(icon, vector.getAttributeNS(ANDROID_NS, "viewportWidth") + "dp",
					vector.getAttributeNS(ANDROID_NS, "width"));
			assertEquals(icon, vector.getAttributeNS(ANDROID_NS, "viewportHeight") + "dp",
					vector.getAttributeNS(ANDROID_NS, "height"));
		}
	}

	@Test
	public void iconsStayInsideTheHeadAndOffTheBody() throws Exception {
		for (String icon : ICONS) {
			NodeList paths = SlimPinShapeTest.loadVector(icon).getElementsByTagName("path");
			assertTrue(icon + " has nothing drawn", paths.getLength() > 0);
			for (int index = 0; index < paths.getLength(); index++) {
				Element path = (Element) paths.item(index);
				String stroke = path.getAttributeNS(ANDROID_NS, "strokeWidth");
				float halfStroke = stroke.isEmpty() ? 0 : Float.parseFloat(stroke) / 2;
				for (float[] point : SlimPinShapeTest.pathPoints(
						path.getAttributeNS(ANDROID_NS, "pathData"))) {
					double fromCentre = Math.hypot(point[0] - RouteTopPin.HEAD_CENTER_X,
							point[1] - RouteTopPin.HEAD_CENTER_Y);
					assertTrue(icon + " leaves the head at " + point[0] + "," + point[1],
							fromCentre + halfStroke
									< RouteTopPin.HEAD_RADIUS - RouteTopPin.LINE_WIDTH / 2);
					assertTrue(icon + " reaches the body at " + point[0] + "," + point[1],
							point[1] + halfStroke < RouteTopPin.BODY_TOP);
				}
			}
		}
	}

	private static List<Float> numbers(String pathData) {
		List<Float> numbers = new ArrayList<>();
		Matcher matcher = NUMBER.matcher(pathData);
		while (matcher.find()) {
			numbers.add(Float.parseFloat(matcher.group()));
		}
		return numbers;
	}
}
