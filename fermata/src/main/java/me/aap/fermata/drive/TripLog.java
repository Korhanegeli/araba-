package me.aap.fermata.drive;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.Nullable;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import me.aap.fermata.R;

/**
 * How far and how long the car was driven today while Boreal was on its screen. Two numbers and the
 * day, on this phone only; no places are kept.
 */
public final class TripLog {
	private static final String PREFS = "boreal_trip";
	/** A tunnel or a pause of the receiver this long is still the same drive. */
	static final long MAX_GAP_MILLIS = 3 * 60_000L;
	/** Waiting at a light belongs to the drive, a parked car does not. */
	static final long MAX_STAND_MILLIS = 3 * 60_000L;
	private static final long SAVE_MILLIS = 20_000L;
	private static final double MIN_KM = 0.5;

	/** The running sums of one day. */
	static final class Day {
		String date = "";
		double meters;
		long millis;
		private long last = -1;
		private long movedAt = -1;

		/**
		 * @param now    time of an accurate fix
		 * @param meters way since the fix before
		 * @param moving faster than the noise of a standing receiver
		 */
		void fix(String today, long now, float meters, boolean moving) {
			if (!today.equals(date)) {
				date = today;
				this.meters = 0;
				millis = 0;
			}
			long gap = (last < 0) ? -1 : now - last;
			last = now;
			if (moving) {
				if ((gap > 0) && (gap <= MAX_GAP_MILLIS) && (meters > 0)) this.meters += meters;
				if ((movedAt >= 0) && (now - movedAt <= MAX_STAND_MILLIS)) millis += now - movedAt;
				movedAt = now;
			}
		}

		void pause() {
			last = movedAt = -1;
		}
	}

	private final Day day = new Day();
	private boolean loaded;
	private long savedAt;

	void fix(Context ctx, long now, float meters, boolean moving) {
		load(ctx);
		day.fix(today(), now, Float.isNaN(meters) ? 0 : meters, moving);
		if (now - savedAt > SAVE_MILLIS) save(ctx, now);
	}

	void stop(Context ctx) {
		if (loaded) save(ctx, savedAt);
		day.pause();
	}

	private void load(Context ctx) {
		if (loaded) return;
		loaded = true;
		SharedPreferences p = prefs(ctx);
		day.date = p.getString("day", "");
		day.meters = p.getInt("meters", 0);
		day.millis = p.getLong("millis", 0);
	}

	private void save(Context ctx, long now) {
		savedAt = now;
		prefs(ctx).edit().putString("day", day.date).putInt("meters", (int) Math.round(day.meters))
				.putLong("millis", day.millis).apply();
	}

	private static SharedPreferences prefs(Context ctx) {
		return ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
	}

	private static String today() {
		return new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(new Date());
	}

	/** "Bugün 34 km, 1 saat 10 dakika yoldaydın", or null on a day without a drive. */
	@Nullable
	public static String todayText(Context ctx, Context words) {
		SharedPreferences p = prefs(ctx);
		double km = p.getInt("meters", 0) / 1000.0;
		int minutes = (int) (p.getLong("millis", 0) / 60_000L);
		if (!today().equals(p.getString("day", "")) || (km < MIN_KM) || (minutes < 1)) return null;
		String way = words.getString(R.string.boreal_trip_km, km(km));
		String time = (minutes >= 60) ? words.getString(R.string.boreal_trip_hours, minutes / 60, minutes % 60) :
				words.getString(R.string.boreal_trip_minutes, minutes);
		return words.getString(R.string.boreal_trip_today, way, time);
	}

	/** One decimal below ten, with a comma. */
	static String km(double km) {
		return (km < 9.95) ? String.format(Locale.forLanguageTag("tr"), "%.1f", km) :
				String.valueOf(Math.round(km));
	}
}
