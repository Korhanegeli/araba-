package me.aap.fermata.route;

import android.content.Context;
import android.content.SharedPreferences;
import android.location.Address;
import android.location.Geocoder;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import me.aap.fermata.drive.DriveGuard;
import me.aap.utils.app.App;
import me.aap.utils.log.Log;

/**
 * Starts a route by its spoken name in the map app of Android Auto. The place is looked up first, so
 * that the map only has to drive there; what can not be found for sure is left to the search of the
 * map app. Boreal draws no map and keeps no route: the guidance belongs to the map app, on the
 * screen behind the steering wheel and by voice.
 */
public final class CarRoutes {
	public enum Result {
		/** The guidance runs and Boreal is back. */
		STARTED,
		/** The map stays open: it found several places and one has to be chosen. */
		CHOOSE,
		/** The car did not take the route. */
		REFUSED
	}

	/** The part that needs Android Auto. */
	public interface Starter {
		/**
		 * @param uri     what the map app is asked for
		 * @param certain a point on the map, not words to search for
		 */
		void start(@NonNull Context app, @NonNull String uri, boolean certain, @NonNull Consumer<Result> done);

		/** Shows the map app on the car screen. */
		void show(@NonNull Context app, @NonNull Consumer<Result> done);
	}

	private static final String PREFS = "boreal_routes";
	private static final String RECENT = "recent";
	private static final int MAX_RECENT = 12;
	/** Looking up must never keep the driver waiting. */
	private static final long LOOKUP_MILLIS = 3500;
	@Nullable private static volatile Starter starter;
	private static final Handler main = new Handler(Looper.getMainLooper());
	private static int request;

	private CarRoutes() {
	}

	public static void setStarter(@Nullable Starter s) {
		starter = s;
	}

	public static boolean isPossible() {
		return starter != null;
	}

	/** Main thread; {@code done} is called there as well, once. */
	public static void go(@NonNull Context ctx, @NonNull String spoken, @NonNull Consumer<Result> done) {
		go(ctx, Destination.names(spoken), done);
	}

	/** A written address or a place that was driven to before. */
	public static void to(@NonNull Context ctx, @NonNull String address, @NonNull Consumer<Result> done) {
		go(ctx, List.of(address), done);
	}

	private static void go(Context ctx, List<String> names, Consumer<Result> done) {
		Starter s = starter;
		Context app = ctx.getApplicationContext();
		if (s == null) {
			done.accept(Result.REFUSED);
			return;
		}
		int id = ++request;
		double[] here = DriveGuard.roughPosition();
		boolean[] answered = new boolean[1];
		Consumer<double[]> found = point -> {
			if (answered[0] || (id != request)) return;
			answered[0] = true;
			String uri = (point != null) ? Destination.uri(point[0], point[1]) :
					Destination.uri(names.get(0));
			s.start(app, uri, point != null, done);
		};
		main.postDelayed(() -> found.accept(null), LOOKUP_MILLIS);
		App.get().execute(() -> lookUp(app, names, here)).main().onCompletion((point, err) -> {
			if (err != null) Log.d("The place was not looked up: ", err.getClass().getSimpleName());
			found.accept(point);
		});
	}

	/** The nearest of the best known kind of place, such as a petrol station. */
	public static void nearest(@NonNull Context ctx, @NonNull String kind, @NonNull Consumer<Result> done) {
		Starter s = starter;
		request++;
		if (s == null) done.accept(Result.REFUSED);
		else s.start(ctx.getApplicationContext(), Destination.uri(kind), false, done);
	}

	public static void show(@NonNull Context ctx, @NonNull Consumer<Result> done) {
		Starter s = starter;
		if (s == null) done.accept(Result.REFUSED);
		else s.show(ctx.getApplicationContext(), done);
	}

	/** Around the car first, then everywhere; null unless the found address carries the asked name. */
	@Nullable
	@SuppressWarnings("deprecation")
	private static double[] lookUp(Context app, List<String> names, @Nullable double[] here) throws Exception {
		if (!Geocoder.isPresent()) return null;
		Geocoder g = new Geocoder(app, Locale.forLanguageTag("tr-TR"));
		for (boolean near : (here == null) ? new boolean[]{false} : new boolean[]{true, false}) {
			for (String name : names) {
				List<Address> list = near ? g.getFromLocationName(name, 5, here[0] - 0.8, here[1] - 1,
						here[0] + 0.8, here[1] + 1) : g.getFromLocationName(name, 5);
				double[] best = nearest(name, list, here);
				if (best != null) return best;
			}
		}
		return null;
	}

	@Nullable
	private static double[] nearest(String name, @Nullable List<Address> list, @Nullable double[] here) {
		if (list == null) return null;
		double[] best = null;
		double way = Destination.FAR_KM;
		for (Address a : list) {
			if (!a.hasLatitude() || !a.hasLongitude() || !Destination.matches(name, words(a))) continue;
			double[] p = {a.getLatitude(), a.getLongitude()};
			if (here == null) return p;
			double km = Destination.km(here[0], here[1], p[0], p[1]);
			if (km < way) {
				way = km;
				best = p;
			}
		}
		return best;
	}

	private static String words(Address a) {
		StringBuilder b = new StringBuilder(128);
		for (int i = 0; i <= a.getMaxAddressLineIndex(); i++) b.append(a.getAddressLine(i)).append(' ');
		return b.append(a.getFeatureName()).append(' ').append(a.getThoroughfare()).append(' ')
				.append(a.getSubLocality()).append(' ').append(a.getLocality()).append(' ')
				.append(a.getSubAdminArea()).append(' ').append(a.getAdminArea()).toString();
	}

	/** Places that were driven to, newest first. They never leave the phone and its map app. */
	@NonNull
	public static List<String> recent(@NonNull Context ctx) {
		String all = prefs(ctx).getString(RECENT, "");
		List<String> list = new ArrayList<>();
		for (String s : all.split("\n")) if (!s.isBlank()) list.add(s);
		return list;
	}

	public static void remember(@NonNull Context ctx, @NonNull String name) {
		prefs(ctx).edit().putString(RECENT, String.join("\n", add(recent(ctx), name))).apply();
	}

	@NonNull
	static List<String> add(@NonNull List<String> recent, @NonNull String name) {
		String n = name.replaceAll("\\s+", " ").trim();
		List<String> list = new ArrayList<>(recent.size() + 1);
		if (!n.isEmpty()) list.add(n);
		for (String r : recent) {
			if ((list.size() < MAX_RECENT) && !Destination.fold(r).equals(Destination.fold(n))) list.add(r);
		}
		return list;
	}

	private static SharedPreferences prefs(Context ctx) {
		return ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
	}
}
