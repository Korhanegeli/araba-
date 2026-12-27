package me.aap.fermata.ui.road;

/** What the road screen shows: the weather, the hour, the landscape and how fast the car goes. */
final class RoadPolicy {
	static final String CLEAR = "clear";
	static final String SNOW = "snow";
	/** Used for the sun until the first position is known: Ankara. */
	static final double HOME_LATITUDE = 39.9;
	static final double HOME_LONGITUDE = 32.9;
	static final String[] LANDS = {"coast", "forest", "city"};
	/** The landscape changes after this much driving. */
	static final long LAND_MILLIS = 6 * 60_000L;
	/** Slower than this is the noise of a standing receiver. */
	static final float STANDING_KMH = 2.5F;
	/** A short gap in the reception does not stop the car. */
	static final long HOLD_MILLIS = 15_000L;

	private RoadPolicy() {
	}

	/** @param code WMO weather code as sent by Open-Meteo */
	static String air(int code) {
		if ((code == 45) || (code == 48)) return "fog";
		if (code >= 95) return "storm";
		if (((code >= 71) && (code <= 77)) || (code == 85) || (code == 86)) return SNOW;
		if (code >= 51) return "rain";
		return (code == 3) ? "cloudy" : CLEAR;
	}

	/** Day, dusk (also the early morning) or night, from the height of the sun. */
	static String hour(double latitude, double longitude, long millis) {
		double height = sunHeight(latitude, longitude, millis);
		return (height > 5) ? "day" : (height > -6) ? "dusk" : "night";
	}

	/** Degrees above the horizon, good to about one degree. */
	static double sunHeight(double latitude, double longitude, long millis) {
		double days = millis / 86_400_000.0 - 10_957.5; // since noon on 1 January 2000
		double mean = Math.toRadians(357.529 + 0.98560028 * days);
		double ecliptic = Math.toRadians(280.459 + 0.98564736 * days + 1.915 * Math.sin(mean) +
				0.02 * Math.sin(2 * mean));
		double tilt = Math.toRadians(23.439);
		double right = Math.atan2(Math.cos(tilt) * Math.sin(ecliptic), Math.cos(ecliptic));
		double declination = Math.asin(Math.sin(tilt) * Math.sin(ecliptic));
		double local = Math.toRadians(280.46062 + 360.98564737 * days + longitude) - right;
		double lat = Math.toRadians(latitude);
		return Math.toDegrees(Math.asin(Math.sin(lat) * Math.sin(declination) +
				Math.cos(lat) * Math.cos(declination) * Math.cos(local)));
	}

	/** Snow has its own road through the forest. */
	static String land(int index, String air) {
		return SNOW.equals(air) ? "forest" : LANDS[Math.floorMod(index, LANDS.length)];
	}

	/** The car of the picture follows the real one, also through a tunnel. */
	static final class Speed {
		private float last;
		private long at = -1;
		private boolean known;

		/**
		 * @param kmh     NaN while the receiver does not know it
		 * @param driving the last confident state of the speed lock
		 */
		float update(float kmh, boolean driving, long now) {
			known = !Float.isNaN(kmh);
			if (known) {
				last = (kmh < STANDING_KMH) ? 0 : kmh;
				at = now;
			} else if (!driving && ((at < 0) || (now - at > HOLD_MILLIS))) {
				last = 0;
			}
			return last;
		}

		/** A number is only written for a speed that was measured. */
		boolean isKnown() {
			return known;
		}
	}
}
