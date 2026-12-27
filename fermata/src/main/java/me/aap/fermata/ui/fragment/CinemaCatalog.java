package me.aap.fermata.ui.fragment;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import me.aap.fermata.addon.AddonInfo;
import me.aap.fermata.addon.AddonManager;
import me.aap.fermata.addon.AddonState;
import me.aap.fermata.addon.FermataAddon;
import me.aap.fermata.addon.MediaLibAddon;
import me.aap.fermata.media.lib.DefaultMediaLib;
import me.aap.fermata.media.lib.MediaLib.BrowsableItem;
import me.aap.fermata.media.lib.MediaLib.Favorites;
import me.aap.fermata.media.lib.MediaLib.Item;
import me.aap.fermata.media.lib.MediaLib.PlayableItem;
import me.aap.fermata.R;
import me.aap.fermata.ui.activity.MainActivityDelegate;
import me.aap.fermata.ui.fragment.CinemaPolicy.Source;
import me.aap.utils.async.FutureSupplier;

/** All channels or stations of all lists, so that one can be opened by its spoken name. */
final class CinemaCatalog {
	private static final long KEEP_MILLIS = 10 * 60_000L;
	/** A driver does not wait longer for an answer; what is there by then has to do. */
	private static final long WAIT_MILLIS = 5000L;
	private static final int MAX_FOLDERS = 80;
	private static final int MAX_ITEMS = 4000;

	private final MainActivityDelegate activity;
	private final Handler handler = new Handler(Looper.getMainLooper());
	private final Map<Source, List<PlayableItem>> known = new EnumMap<>(Source.class);
	private final Map<Source, Long> knownAt = new EnumMap<>(Source.class);

	CinemaCatalog(MainActivityDelegate activity) {
		this.activity = activity;
	}

	/** Main thread; the result may be empty and comes once. */
	void load(Source list, Consumer<List<PlayableItem>> result) {
		List<PlayableItem> all = known.get(list);
		Long at = knownAt.get(list);
		if ((all != null) && (at != null) && (SystemClock.elapsedRealtime() - at < KEEP_MILLIS)) {
			result.accept(all);
			return;
		}
		List<PlayableItem> found = new ArrayList<>();
		boolean[] answered = new boolean[1];
		Consumer<Boolean> done = complete -> {
			if (complete && !found.isEmpty()) {
				known.put(list, found);
				knownAt.put(list, SystemClock.elapsedRealtime());
			}
			if (answered[0]) return;
			answered[0] = true;
			result.accept(new ArrayList<>(found));
		};
		handler.postDelayed(() -> done.accept(false), WAIT_MILLIS);
		root(activity, list, top -> {
			Deque<BrowsableItem> open = new ArrayDeque<>();
			if (top != null) open.add(top);
			walk(open, found, 0, () -> done.accept(true));
		});
	}

	private void walk(Deque<BrowsableItem> open, List<PlayableItem> found, int seen, Runnable done) {
		BrowsableItem folder = open.poll();
		if ((folder == null) || (seen >= MAX_FOLDERS) || (found.size() >= MAX_ITEMS)) {
			done.run();
			return;
		}
		folder.getChildren().main().onCompletion((items, err) -> {
			if (items != null) {
				for (Item i : items) {
					if (i instanceof PlayableItem p) found.add(p);
					else if ((i instanceof BrowsableItem b) && !(i instanceof Favorites) &&
							!CinemaMenu.isDefaultRadioSource(i)) open.add(b);
				}
			}
			handler.post(() -> walk(open, found, seen + 1, done));
		});
	}

	/** The top of the television or radio lists; null when that part of the app is off or fails. */
	static void root(MainActivityDelegate activity, Source list, Consumer<BrowsableItem> result) {
		AddonManager mgr = AddonManager.get();
		AddonInfo info = mgr.getAddonInfo((list == Source.RADIO) ? R.id.radio_fragment : R.id.tv_fragment);
		if ((info == null) || (mgr.getAddonState(info) == AddonState.DISABLED)) {
			result.accept(null);
			return;
		}
		FutureSupplier<FermataAddon> addon = mgr.getOrInstallAddon(info.className);
		addon.main().onCompletion((a, err) -> {
			Item item = (a instanceof MediaLibAddon library) ?
					library.getRootItem((DefaultMediaLib) activity.getLib()) : null;
			result.accept((item instanceof BrowsableItem b) ? b : null);
		});
	}
}
