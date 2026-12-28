package me.aap.fermata.ui.road;

/** What the road screen shows: the weather, the hour, the landscape and how fast the car goes. */
final class RoadPolicy {
	static final String CLEAR = "clear";
	static final String SNOW = "snow";
	/** Used for the sun until the first position is known: Ankara. */
	static final double HOME_LATITUDE = 39.9;
	static final double HOME_LONGITUDE = 32.9;
	/** Slower than this is the noise of a standing receiver. */
	static final float STANDING_KMH = 2.5F;
	/** A short gap in the reception does not stop the car. */
	static final long HOLD_MILLIS = 15_000L;

	/** Names of the page for the ways to show the speed and for the colours of the car. */
	static final String[] GAUGES = {"plain", "ruler", "dial", "pair", "wings", "road"};
	static final int WITH_COMPASS = 3;
	static final String[] PAINTS = {"green", "white", "blue", "red", "stone", "mineral"};
	static final int PLATE_BOREAL = 0;
	static final int PLATE_OWN = 1;
	static final int PLATE_OFF = 2;
	static final int PLATE_LENGTH = 12;

	private RoadPolicy() {
	}

	static String choice(String[] names, int index) {
		return names[((index < 0) || (index >= names.length)) ? 0 : index];
	}

	/** The words on the plate, empty for a car without one. */
	static String plate(int mode, String own) {
		if (mode == PLATE_OFF) return "";
		String text = (mode == PLATE_OWN) ? plateText(own) : "";
		return text.isEmpty() ? "06 BOREAL" : text;
	}

	/** Capital letters, digits and single spaces, no longer than a plate. */
	static String plateText(String own) {
		if (own == null) return "";
		String s = own.toUpperCase(new java.util.Locale("tr")).replaceAll("[^\\p{L}\\p{Nd}]+", " ").trim();
		return (s.length() > PLATE_LENGTH) ? s.substring(0, PLATE_LENGTH).trim() : s;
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

	/**
	 * In town the avenue, outside the coast and the forest in turn (owner's wish, 27 Dec 2026). Told
	 * from the speed alone: nobody drives through a town at more than ninety for long.
	 */
	static final class Land {
		static final float OUTSIDE_KMH = 90;
		static final float TOWN_KMH = 70;
		static final long OUTSIDE_MILLIS = 90_000L;
		static final long TOWN_MILLIS = 2 * 60_000L;
		/** The landscape outside changes after this much driving. */
		static final long TURN_MILLIS = 6 * 60_000L;
		/** The choices of the setting: by the place, or always the same road. */
		static final int AUTO = 0;
		private static final String[] FIXED = {"street", "city", "coast", "forest"};
		private static final String[] OUTSIDE = {"coast", "forest"};
		private boolean outside;
		private long hint;
		private long driven;
		private int turn;

		Land(int turn) {
			this.turn = Math.floorMod(turn, OUTSIDE.length);
		}

		/** @param kmh the speed during the last {@code millis}; standing changes nothing */
		void drive(float kmh, long millis) {
			if (!(kmh > 0) || (millis <= 0)) return;
			boolean other = outside ? (kmh < TOWN_KMH) : (kmh > OUTSIDE_KMH);
			// Overtaking or one slow lorry is not yet another place.
			hint = other ? hint + millis : Math.max(0, hint - 2 * millis);
			if (hint >= (outside ? TOWN_MILLIS : OUTSIDE_MILLIS)) {
				outside = !outside;
				hint = driven = 0;
				if (!outside) turn = (turn + 1) % OUTSIDE.length;
			} else if (outside && ((driven += millis) >= TURN_MILLIS)) {
				driven = 0;
				turn = (turn + 1) % OUTSIDE.length;
			}
		}

		int turn() {
			return turn;
		}

		/** Snow has its own road through the forest. */
		String name(String air, int choice) {
			if (SNOW.equals(air)) return "forest";
			if ((choice > AUTO) && (choice <= FIXED.length)) return FIXED[choice - 1];
			return outside ? OUTSIDE[turn] : "street";
		}
	}

	/** Twice in a row the app ended while the road was started: from then on the still picture. */
	static boolean endsTheApp(int unfinishedStarts) {
		return unfinishedStarts >= 2;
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
