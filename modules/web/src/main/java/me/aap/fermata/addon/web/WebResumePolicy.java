package me.aap.fermata.addon.web;

import androidx.annotation.Nullable;

import java.net.URI;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Remembers where web and YouTube videos were left. Pure logic; the newest entries are kept. */
final class WebResumePolicy {
	static final int MAX_ENTRIES = 100;
	/** Shorter clips (ads, trailers, shorts) are not resumed. */
	static final double MIN_DURATION = 120;
	static final double MIN_POSITION = 15;
	private static final double DONE_RATIO = .95;
	/** A video that already plays further than this was positioned by the user or the site. */
	private static final double FRESH_LIMIT = 30;

	private final Map<String, Long> positions = new LinkedHashMap<>();
	@Nullable private String key;
	private double duration;
	private boolean restored;
	private boolean live;
	private boolean changed;
	private int looks;

	WebResumePolicy(String stored) {
		for (String line : stored.split("\n")) {
			int tab = line.lastIndexOf('\t');
			if (tab <= 0) continue;
			try {
				positions.put(line.substring(0, tab), Long.parseLong(line.substring(tab + 1)));
			} catch (NumberFormatException ignore) {
			}
		}
	}

	String encode() {
		StringBuilder b = new StringBuilder();
		positions.forEach((k, v) -> b.append(k).append('\t').append(v).append('\n'));
		return b.toString();
	}

	/** True once after the stored positions changed. */
	boolean takeChanged() {
		boolean c = changed;
		changed = false;
		return c;
	}

	/**
	 * Takes one observation of the page video, made every few seconds.
	 *
	 * @param duration seconds, negative when unknown or endless (live)
	 * @return the position to seek to, or a negative number to leave the video alone
	 */
	double observe(String url, double position, double duration) {
		String k = key(url);
		if (k == null) {
			leave(url);
			return -1;
		}
		if (!k.equals(key)) {
			// Wait for a second look: a single page app changes the address before the video.
			key = k;
			this.duration = duration;
			restored = false;
			live = false;
			looks = 0;
			return -1;
		}
		looks++;
		// A length that keeps growing is a live stream.
		if ((this.duration > 0) && (duration > this.duration + 2) && restored) live = true;
		this.duration = duration;
		if (live || !(duration >= MIN_DURATION)) {
			if (live) remove(k);
			return -1;
		}
		if (!restored) {
			restored = true;
			Long saved = positions.get(k);
			if ((saved != null) && (position < FRESH_LIMIT) && !hasStartTime(url) &&
					(saved < duration * DONE_RATIO)) return saved;
		}
		if (position >= duration * DONE_RATIO) remove(k);
		else if (position > MIN_POSITION) put(k, (long) position);
		return -1;
	}

	/** On a list page the last video is over: the same one chosen again is a new visit. */
	void leave(@Nullable String url) {
		if (key(url) == null) key = null;
	}

	/** Whether the current video may still get its stored position; short and live ones never do. */
	boolean isWaiting() {
		return (key != null) && !restored && (looks < 12);
	}

	/** A single page app changes the address before its player: the old video may still be there. */
	static boolean isSameVideo(String url, @Nullable String playerVideo) {
		String k = key(url);
		return (playerVideo == null) || playerVideo.isEmpty() || (k == null) || !k.startsWith("yt:") ||
				k.equals("yt:" + playerVideo);
	}

	private void put(String k, long position) {
		Long old = positions.remove(k);
		positions.put(k, position);
		if ((old == null) || (old != position)) changed = true;
		Iterator<String> oldest = positions.keySet().iterator();
		while (positions.size() > MAX_ENTRIES) {
			oldest.next();
			oldest.remove();
		}
	}

	private void remove(String k) {
		if (positions.remove(k) != null) changed = true;
	}

	/** One key per video; null for pages whose video must not be touched. */
	@Nullable
	static String key(@Nullable String url) {
		if (url == null) return null;
		URI uri;
		try {
			uri = URI.create(url);
		} catch (IllegalArgumentException ex) {
			return null;
		}
		String host = uri.getHost();
		if ((host == null) || (!"https".equals(uri.getScheme()) && !"http".equals(uri.getScheme())))
			return null;
		host = host.toLowerCase(java.util.Locale.ROOT);
		// Subscription players keep progress in the account and fail when seeked from outside.
		if (me.aap.fermata.ui.fragment.StreamingServices.isServiceHost(host)) return null;
		if (host.equals("youtube.com") || host.endsWith(".youtube.com")) {
			String v = parameter(uri, "v");
			return (v == null) ? null : "yt:" + v;
		}
		int hash = url.indexOf('#');
		return ((hash < 0) ? url : url.substring(0, hash)).replace("\t", "").replace("\n", "");
	}

	private static boolean hasStartTime(String url) {
		try {
			URI uri = URI.create(url);
			return (parameter(uri, "t") != null) || (parameter(uri, "start") != null);
		} catch (IllegalArgumentException ex) {
			return false;
		}
	}

	@Nullable
	private static String parameter(URI uri, String name) {
		String query = uri.getRawQuery();
		if (query == null) return null;
		for (String p : query.split("&")) {
			if (p.startsWith(name + '=') && (p.length() > name.length() + 1))
				return p.substring(name.length() + 1);
		}
		return null;
	}
}
