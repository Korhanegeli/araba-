package me.aap.fermata.ui.fragment;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import me.aap.fermata.ui.fragment.CinemaPolicy.Source;

/** Which channels and stations are opened most in the car, on this phone only. */
final class CinemaUsage {
	static final int SHOWN = 4;
	/** Opened once is not yet a habit. */
	static final int HABIT = 2;
	/** When one of them reaches this, all counts are halved: old habits fade. */
	static final int FULL = 60;
	private static final String PREFS = "boreal_cinema_usage";
	private static final String LAST = "last ";

	private CinemaUsage() {
	}

	private static SharedPreferences prefs(Context ctx) {
		return ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
	}

	private static Map<String, Integer> counts(Context ctx, Source list) {
		Map<String, Integer> counts = new HashMap<>();
		String start = list.name() + ' ';
		for (Map.Entry<String, ?> e : prefs(ctx).getAll().entrySet()) {
			if (e.getKey().startsWith(start) && (e.getValue() instanceof Integer n)) {
				counts.put(e.getKey().substring(start.length()), n);
			}
		}
		return counts;
	}

	static void opened(Context ctx, Source list, String id) {
		Map<String, Integer> counts = counts(ctx, list);
		SharedPreferences.Editor e = prefs(ctx).edit().putString(LAST + list.name(), id);
		int n = counts.getOrDefault(id, 0) + 1;
		if (n >= FULL) {
			for (Map.Entry<String, Integer> c : counts.entrySet()) {
				if (c.getValue() > 1) e.putInt(list.name() + ' ' + c.getKey(), c.getValue() / 2);
				else e.remove(list.name() + ' ' + c.getKey());
			}
			n /= 2;
		}
		e.putInt(list.name() + ' ' + id, n).apply();
	}

	/** The one that was opened last, or null. */
	@Nullable
	static String last(Context ctx, Source list) {
		return prefs(ctx).getString(LAST + list.name(), null);
	}

	static int count(Context ctx, Source list, String id) {
		return prefs(ctx).getInt(list.name() + ' ' + id, 0);
	}

	@NonNull
	static List<String> top(Context ctx, Source list) {
		return top(counts(ctx, list));
	}

	@NonNull
	static List<String> top(Map<String, Integer> counts) {
		List<Map.Entry<String, Integer>> all = new ArrayList<>(counts.entrySet());
		all.removeIf(e -> e.getValue() < HABIT);
		all.sort((a, b) -> (a.getValue().equals(b.getValue())) ? a.getKey().compareTo(b.getKey()) :
				b.getValue() - a.getValue());
		List<String> top = new ArrayList<>(SHOWN);
		for (Map.Entry<String, Integer> e : all) {
			if (top.size() == SHOWN) break;
			top.add(e.getKey());
		}
		return top;
	}
}
