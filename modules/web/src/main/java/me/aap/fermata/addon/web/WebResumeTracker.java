package me.aap.fermata.addon.web;

import android.content.Context;
import android.content.SharedPreferences;
import android.webkit.WebView;

import org.json.JSONArray;
import org.json.JSONException;

import java.util.Locale;

import me.aap.fermata.ui.fragment.StreamingServices;
import me.aap.utils.log.Log;

/**
 * Looks at the page video every few seconds while the browser is on screen, saves the position and
 * puts it back when the same video is opened again. It never starts playback.
 */
final class WebResumeTracker implements Runnable {
	private static final long INTERVAL_MILLIS = 5_000L;
	private static final long WAITING_MILLIS = 1_000L;
	private static final String PREFS = "web_resume";
	private static final String KEY = "positions";
	private static final String PROBE = "(function(){" +
			"if(document.querySelector('.ad-showing'))return null;var best=null;" +
			"document.querySelectorAll('video').forEach(function(v){" +
			"if(v.readyState>0&&(!best||v.duration>best.duration))best=v;});" +
			"var id=null;try{var p=document.querySelector('#movie_player');" +
			"if(p&&p.getVideoData)id=p.getVideoData().video_id||null;}catch(e){}" +
			"return best?[best.currentTime,isFinite(best.duration)?best.duration:-1," +
			"location.href,id]:null;})()";
	/** Shared so that a recreated view does not lose positions. Main thread only. */
	private static WebResumePolicy policy;

	private final WebView web;
	private final java.util.function.BooleanSupplier enabled;
	private boolean running;

	WebResumeTracker(WebView web, java.util.function.BooleanSupplier enabled) {
		this.web = web;
		this.enabled = enabled;
	}

	void start() {
		if (running) return;
		running = true;
		web.postDelayed(this, INTERVAL_MILLIS);
	}

	void stop() {
		running = false;
		web.removeCallbacks(this);
	}

	/** Something happened to the video: look now instead of at the next round. */
	void lookNow() {
		if (!running) return;
		web.removeCallbacks(this);
		run();
	}

	@Override
	public void run() {
		if (!running) return;
		web.postDelayed(this, ((policy != null) && policy.isWaiting()) ? WAITING_MILLIS : INTERVAL_MILLIS);
		if (!enabled.getAsBoolean()) return;
		StreamingServices.rememberPage(web.getContext(), web.getUrl());
		web.evaluateJavascript(PROBE, this::onProbe);
	}

	private void onProbe(String result) {
		if (!running || (result == null)) return;
		if (!result.startsWith("[")) {
			if (policy != null) policy.leave(web.getUrl());
			return;
		}
		try {
			JSONArray a = new JSONArray(result);
			String url = a.getString(2);
			if (!WebResumePolicy.isSameVideo(url, a.isNull(3) ? null : a.optString(3, null))) return;
			SharedPreferences prefs = web.getContext().getApplicationContext()
					.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
			if (policy == null) policy = new WebResumePolicy(prefs.getString(KEY, ""));
			double seek = policy.observe(url, a.getDouble(0), a.getDouble(1));
			if (seek > 0) {
				web.evaluateJavascript(String.format(Locale.ROOT, "(function(){" +
						"document.querySelectorAll('video').forEach(function(v){" +
						"if(v.duration>%1$f&&v.currentTime<30)v.currentTime=%1$f;});})()", seek), null);
			}
			if (policy.takeChanged()) prefs.edit().putString(KEY, policy.encode()).apply();
		} catch (JSONException ex) {
			Log.d(ex, "Unexpected video probe result");
		}
	}
}
