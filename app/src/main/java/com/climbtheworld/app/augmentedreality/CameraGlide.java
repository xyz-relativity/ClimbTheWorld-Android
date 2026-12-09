package com.climbtheworld.app.augmentedreality;

import com.climbtheworld.app.utils.GeoUtils;

/**
 * Takes the A.R. camera from one position fix to the next at a steady pace, in about the time
 * the fixes are apart, a second or so: moving fast, as when driving, the camera is still on its
 * way to a fix when the next one comes, so what it shows glides along, where going to each fix at
 * once has it hop and then stand still until the next. The camera is that much behind the fixes.
 * The user's pick, over half a second to each fix, which had it stand still half of the time.
 * <p>
 * Only where the camera is to be at a time is worked out here: whoever draws moves it there on
 * every frame, see {@link #advance}, while {@link #isMoving}.
 */
public class CameraGlide {
	// The camera takes this much longer to a fix than the fixes are apart, so that it is still on
	// its way when the next one comes a little late, and does not stop for it.
	private static final double DURATION_SHARE = 1.1;
	// Fixes closer together than this are still gone to this slowly, and the first one, as it
	// always was.
	static final long MIN_DURATION_MS = 250;
	// Fixes further apart, as when the phone stood still for a while, are gone to this fast.
	static final long MAX_DURATION_MS = 2000;
	// Further than this is not somewhere the observer went since the last fix: the camera is put
	// there at once, as on the first fix far from where it was left.
	static final double MAX_DISTANCE_METERS = 500;
	private static final double METERS_PER_DEGREE = GeoUtils.EARTH_RADIUS_M * Math.PI / 180;

	private boolean hasTarget;
	private double fromLatitude;
	private double fromLongitude;
	private double toLatitude;
	private double toLongitude;
	// When the fix the camera is going to was told, and how long it takes to it from then.
	private long startedAtMillis;
	private long durationMillis;
	private boolean moving;
	// Where the camera is as of the last advance.
	private double latitude;
	private double longitude;

	/**
	 * Has the camera go to a position fix, from where it is now. A fix told again, as the
	 * location provider tells the one in use on every report, changes nothing: the camera is on
	 * its way there, or there.
	 *
	 * @param fromLatitude  where the camera is, as of when it was last moved
	 * @param fromLongitude where the camera is, as of when it was last moved
	 */
	public void moveTo(double fromLatitude, double fromLongitude, double latitude,
	                   double longitude, long nowMillis) {
		if (hasTarget && latitude == toLatitude && longitude == toLongitude) {
			return;
		}
		if (moving) {
			// From where the camera is by now on its way to the fix before, which is further
			// than where the last frame moved it to: it would lose that much of its way on
			// every fix, and stutter.
			advance(nowMillis);
			fromLatitude = this.latitude;
			fromLongitude = this.longitude;
		}
		long sinceLastFix = nowMillis - startedAtMillis;
		durationMillis = !hasTarget ? MIN_DURATION_MS : Math.max(MIN_DURATION_MS,
				Math.min(MAX_DURATION_MS, Math.round(DURATION_SHARE * sinceLastFix)));
		double north = (latitude - fromLatitude) * METERS_PER_DEGREE;
		double east = (longitude - fromLongitude) * METERS_PER_DEGREE
				* Math.cos(Math.toRadians(latitude));
		if (Math.hypot(east, north) > MAX_DISTANCE_METERS) {
			durationMillis = 0;
		}

		hasTarget = true;
		this.fromLatitude = fromLatitude;
		this.fromLongitude = fromLongitude;
		toLatitude = latitude;
		toLongitude = longitude;
		startedAtMillis = nowMillis;
		moving = true;
		this.latitude = fromLatitude;
		this.longitude = fromLongitude;
	}

	/**
	 * Forgets where the camera was going, as when something else moves it from now on: the next
	 * fix is gone to as the first one, even the same one told again.
	 */
	public void reset() {
		hasTarget = false;
		moving = false;
	}

	/**
	 * Works out where the camera is at the time, see {@link #getLatitude} and
	 * {@link #getLongitude}.
	 */
	public void advance(long nowMillis) {
		if (!hasTarget) {
			return;
		}
		long elapsed = nowMillis - startedAtMillis;
		if (elapsed >= durationMillis) {
			latitude = toLatitude;
			longitude = toLongitude;
			moving = false;
			return;
		}
		double share = Math.max(0, (double) elapsed / durationMillis);
		latitude = fromLatitude + share * (toLatitude - fromLatitude);
		longitude = fromLongitude + share * (toLongitude - fromLongitude);
	}

	/**
	 * @return whether the camera is still to be advanced: a fix was told since the last advance,
	 * or the camera was not there yet as of it
	 */
	public boolean isMoving() {
		return moving;
	}

	public double getLatitude() {
		return latitude;
	}

	public double getLongitude() {
		return longitude;
	}
}
