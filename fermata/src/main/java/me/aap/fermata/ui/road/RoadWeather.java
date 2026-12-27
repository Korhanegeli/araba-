package me.aap.fermata.ui.road;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;

import me.aap.utils.app.App;
import me.aap.utils.log.Log;

/**
 * The weather outside for the sky of the road screen: one number from Open-Meteo.com (CC BY 4.0, no
 * key). Asked only while the road is shown, with the position rounded to about ten kilometres.
 * The position is not stored.
 */
final class RoadWeather {
	private static final String KEY_CODE = "weather_code";
	private static final String KEY_TIME = "weather_time";
	private static final long FRESH = 20 * 60_000L;
	private static final long USABLE = 3 * 60 * 60_000L;
	private static final long RETRY = 3 * 60_000L;
	private static final int TIMEOUT = 8000;
	private final SharedPreferences prefs;
	private long askedAt = Long.MIN_VALUE / 2;

	RoadWeather(Context ctx) {
		prefs = ctx.getSharedPreferences("boreal_road", Context.MODE_PRIVATE);
	}

	SharedPreferences prefs() {
		return prefs;
	}

	/** The last known weather, clear when it is too old. */
	String air(long now) {
		long age = now - prefs.getLong(KEY_TIME, 0);
		return ((age < 0) || (age > USABLE)) ? RoadPolicy.CLEAR : RoadPolicy.air(prefs.getInt(KEY_CODE, 0));
	}

	boolean isOld(long now) {
		long age = now - prefs.getLong(KEY_TIME, 0);
		return ((age < 0) || (age > FRESH)) && (Math.abs(now - askedAt) > RETRY);
	}

	void ask(double latitude, double longitude, long now) {
		askedAt = now;
		String address = String.format(Locale.ROOT, "https://api.open-meteo.com/v1/forecast?" +
				"latitude=%.1f&longitude=%.1f&current=weather_code", latitude, longitude);
		App.get().execute(() -> {
			prefs.edit().putInt(KEY_CODE, code(read(address)))
					.putLong(KEY_TIME, System.currentTimeMillis()).apply();
			return null;
		}).onFailure(err -> Log.d(err, "No weather"));
	}

	static int code(String json) throws JSONException {
		return new JSONObject(json).getJSONObject("current").getInt("weather_code");
	}

	private static String read(String address) throws IOException {
		HttpURLConnection c = (HttpURLConnection) new URL(address).openConnection();
		try {
			c.setConnectTimeout(TIMEOUT);
			c.setReadTimeout(TIMEOUT);
			if (c.getResponseCode() != HttpURLConnection.HTTP_OK) {
				throw new IOException("Weather answered " + c.getResponseCode());
			}
			try (InputStream in = c.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
				byte[] buf = new byte[2048];
				for (int n; ((n = in.read(buf)) > 0) && (out.size() < 65536); ) out.write(buf, 0, n);
				return out.toString("UTF-8");
			}
		} finally {
			c.disconnect();
		}
	}
}
