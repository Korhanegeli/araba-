package me.aap.fermata.addon.web;

import android.webkit.WebView;

import me.aap.fermata.R;
import me.aap.fermata.ui.activity.MainActivityDelegate;
import me.aap.fermata.ui.fragment.CinemaOverlay;

/**
 * Car screen only: tells the keys when a film fills the open page, because some sites play without
 * asking for full screen. It only looks at the page's video; previews and small players do not
 * count, so the keys stay while browsing.
 */
final class WebCinemaWatch implements Runnable {
	private static final long INTERVAL_MILLIS = 2_000L;
	static final int MIN_FILM_SECONDS = 240;
	static final String PROBE = "(function(){var w=innerWidth,h=innerHeight;" +
			"return [].some.call(document.querySelectorAll('video'),function(v){" +
			"var r=v.getBoundingClientRect();" +
			"return v.readyState>0&&(v.duration>=" + MIN_FILM_SECONDS + ")&&" +
			"r.width>=w*0.9&&r.height>=h*0.5&&r.top<h*0.3&&r.bottom>h*0.7;});})()";

	private final WebView web;
	private boolean running;

	WebCinemaWatch(WebView web) {
		this.web = web;
	}

	void start() {
		if (running || (cinema() == null)) return;
		running = true;
		web.postDelayed(this, INTERVAL_MILLIS);
	}

	void stop() {
		running = false;
		web.removeCallbacks(this);
	}

	@Override
	public void run() {
		if (!running) return;
		web.postDelayed(this, INTERVAL_MILLIS);
		if (!web.isShown() || !isWebPage()) return;
		web.evaluateJavascript(PROBE, result -> {
			CinemaOverlay cinema = cinema();
			if (running && (cinema != null) && isWebPage()) cinema.onPageFilm("true".equals(result));
		});
	}

	private boolean isWebPage() {
		MainActivityDelegate a = activity();
		return (a != null) && (a.getActiveFragmentId() == R.id.web_browser_fragment);
	}

	private CinemaOverlay cinema() {
		MainActivityDelegate a = activity();
		return (a == null) ? null : a.getCinema();
	}

	private MainActivityDelegate activity() {
		try {
			return MainActivityDelegate.get(web.getContext());
		} catch (RuntimeException ignored) {
			return null;
		}
	}
}
