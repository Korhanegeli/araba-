package me.app.fermatax.auto;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.content.pm.ServiceInfo;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.support.car.Car;
import android.support.car.CarAppFocusManager;
import android.support.car.CarConnectionCallback;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.apps.auto.sdk.service.CarFirstPartyManager;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import me.aap.fermata.route.CarRoutes;
import me.aap.utils.log.Log;

/**
 * Asks Android Auto to open the map app with a route and to come back to Boreal once the guidance
 * runs. Android Auto itself decides whether the map shares the screen or takes it for the moment.
 */
final class CarRouteStarter implements CarRoutes.Starter {
	private static final String PROJECTION = "com.google.android.gms.car.category.CATEGORY_PROJECTION";
	private static final String MAPS = "com.google.android.apps.maps";
	private static final long CONNECT_MILLIS = 6000;
	/** A point needs no search: the map only has to take it over. */
	private static final long POINT_MILLIS = 2200;
	/** The map app looks for the words, over the mobile network. */
	private static final long SEARCH_MILLIS = 8000;
	/** From the first sign of guidance to a route that goes on without its screen. */
	private static final long SETTLE_MILLIS = 900;
	/** The map needs this long to come up; asked to come back earlier, it would open over Boreal afterwards. */
	private static final long OPEN_MILLIS = 2000;
	/** An old guidance has to end before the new one is asked for, or the map only adds a stop to it. */
	private static final long END_MILLIS = 700;
	private static final long FREE_MILLIS = 400;
	/** Looks again whether Boreal really is back; the map sometimes comes up late. */
	private static final long[] RETURN_AGAIN = {1500, 3500, 5500};

	@Override
	public void start(@NonNull Context app, @NonNull String uri, boolean certain,
			@NonNull Consumer<CarRoutes.Result> done) {
		Intent view = new Intent(Intent.ACTION_VIEW, Uri.parse(uri)).addCategory(PROJECTION);
		new Attempt(app, services(app, view), true, certain, done).begin();
	}

	@Override
	public void show(@NonNull Context app, @NonNull Consumer<CarRoutes.Result> done) {
		Intent main = new Intent(Intent.ACTION_MAIN).addCategory(PROJECTION).setPackage(MAPS);
		new Attempt(app, services(app, main), false, true, done).begin();
	}

	/** The car side of the installed map apps, Google Maps first. */
	private static List<Intent> services(Context app, Intent request) {
		List<Intent> list = new ArrayList<>(2);
		try {
			for (ResolveInfo r : app.getPackageManager().queryIntentServices(request, 0)) {
				ServiceInfo s = r.serviceInfo;
				if ((s == null) || app.getPackageName().equals(s.packageName)) continue;
				Intent i = new Intent(request).setClassName(s.packageName, s.name);
				if (MAPS.equals(s.packageName)) list.add(0, i);
				else list.add(i);
			}
		} catch (RuntimeException ex) {
			Log.e("Map apps can not be listed: ", ex.getClass().getSimpleName());
		}
		return list;
	}

	private static final class Attempt extends CarConnectionCallback
			implements CarAppFocusManager.OnAppFocusChangedListener {
		private final Handler handler = new Handler(Looper.getMainLooper());
		private final Context app;
		private final List<Intent> maps;
		private final boolean comeBack;
		private final boolean certain;
		private final Consumer<CarRoutes.Result> done;
		private final Runnable tooLate = this::fromScreen;
		private final Runnable settled = () -> back(CarRoutes.Result.STARTED);
		@Nullable private Car car;
		@Nullable private CarFirstPartyManager manager;
		@Nullable private CarAppFocusManager focus;
		private boolean asked;
		private boolean finished;
		/** Guidance was already running: its start can not be seen again. */
		private boolean guided;
		/** The old guidance was ended by us: the next one that starts is the new route. */
		private boolean ended;
		private long openedAt;

		Attempt(Context app, List<Intent> maps, boolean comeBack, boolean certain,
				Consumer<CarRoutes.Result> done) {
			this.app = app;
			this.maps = maps;
			this.comeBack = comeBack;
			this.certain = certain;
			this.done = done;
		}

		void begin() {
			if (maps.isEmpty()) {
				Log.w("No map app takes a route on the car screen");
				finish(CarRoutes.Result.REFUSED);
				return;
			}
			handler.postDelayed(tooLate, CONNECT_MILLIS);
			try {
				car = Car.createCar(app, this);
				car.connect();
			} catch (RuntimeException | LinkageError ex) {
				Log.e("No connection to the car: ", ex.getClass().getSimpleName());
				fromScreen();
			}
		}

		@Override
		public void onConnected(Car connected) {
			handler.post(() -> {
				if (asked || finished) return;
				try {
					manager = (CarFirstPartyManager) connected.getCarManager(CarFirstPartyManager.SERVICE_NAME);
				} catch (Exception | LinkageError ex) {
					Log.e("The car gives no way to open the map: ", ex.getClass().getSimpleName());
				}
				watch(connected);
				if (comeBack) endOldGuidance();
				else open();
			});
		}

		@Override
		public void onDisconnected(Car connected) {
			handler.post(() -> {
				if (!asked) fromScreen();
			});
		}

		private void open() {
			if (asked || finished) return;
			if (manager == null) fromScreen();
			else ask(manager::startCarActivity);
		}

		/**
		 * Only one app guides at a time: when Boreal takes the guidance for a moment, the map ends its old
		 * route. Boreal gives it back at once, it is never a navigation app itself.
		 */
		private void endOldGuidance() {
			handler.removeCallbacks(tooLate);
			handler.postDelayed(tooLate, CONNECT_MILLIS);
			CarAppFocusManager f = focus;
			if (f == null) {
				open();
				return;
			}
			CarAppFocusManager.OnAppFocusOwnershipCallback owner = new CarAppFocusManager.OnAppFocusOwnershipCallback() {
				@Override
				public void onAppFocusOwnershipGranted(CarAppFocusManager m, int type) {
				}

				@Override
				public void onAppFocusOwnershipLost(CarAppFocusManager m, int type) {
				}
			};
			try {
				ended = f.requestAppFocus(CarAppFocusManager.APP_FOCUS_TYPE_NAVIGATION, owner) ==
						CarAppFocusManager.APP_FOCUS_REQUEST_SUCCEEDED;
			} catch (Exception | LinkageError ex) {
				Log.w("The old route can not be ended: ", ex.getClass().getSimpleName());
			}
			if (!ended) {
				open();
				return;
			}
			handler.postDelayed(() -> {
				try {
					f.abandonAppFocus(owner, CarAppFocusManager.APP_FOCUS_TYPE_NAVIGATION);
				} catch (RuntimeException | LinkageError ex) {
					Log.w("The guidance was not given back: ", ex.getClass().getSimpleName());
				}
				handler.postDelayed(this::open, FREE_MILLIS);
			}, END_MILLIS);
		}

		/** The second way: Boreal's own car window opens the map. */
		private void fromScreen() {
			if (asked || finished) return;
			MainCarActivity screen = MainCarActivity.current();
			if (screen == null) finish(CarRoutes.Result.REFUSED);
			else ask(screen::startCarActivity);
		}

		private void ask(Opener opener) {
			asked = true;
			handler.removeCallbacks(tooLate);
			for (Intent i : maps) {
				try {
					opener.open(i);
					opened();
					return;
				} catch (Exception | LinkageError ex) {
					Log.e("The car refused the map: ", ex.getClass().getSimpleName());
				}
			}
			finish(CarRoutes.Result.REFUSED);
		}

		private void opened() {
			openedAt = SystemClock.elapsedRealtime();
			if (!comeBack) {
				finish(CarRoutes.Result.STARTED);
			} else if (certain) {
				handler.postDelayed(settled, POINT_MILLIS);
			} else {
				handler.postDelayed(() -> {
					// Without a sign of guidance the map probably asks which place is meant.
					if (guided && !ended) back(CarRoutes.Result.STARTED);
					else finish(CarRoutes.Result.CHOOSE);
				}, SEARCH_MILLIS);
			}
		}

		private void watch(Car connected) {
			try {
				focus = (CarAppFocusManager) connected.getCarManager(Car.APP_FOCUS_SERVICE);
				if (focus != null) focus.addFocusListener(this, CarAppFocusManager.APP_FOCUS_TYPE_NAVIGATION);
			} catch (Exception | LinkageError ex) {
				Log.d("Guidance can not be seen: ", ex.getClass().getSimpleName());
				focus = null;
			}
		}

		@Override
		public void onAppFocusChanged(CarAppFocusManager m, int type, boolean active) {
			handler.post(() -> {
				if (finished || !active || (type != CarAppFocusManager.APP_FOCUS_TYPE_NAVIGATION)) return;
				if (!asked) {
					guided = true;
				} else if ((ended || !guided) && comeBack && (openedAt != 0)) {
					long open = SystemClock.elapsedRealtime() - openedAt;
					handler.removeCallbacks(settled);
					handler.postDelayed(settled, Math.max(SETTLE_MILLIS, OPEN_MILLIS - open));
				}
			});
		}

		private void back(CarRoutes.Result result) {
			if (finished) return;
			showBoreal();
			Handler later = new Handler(Looper.getMainLooper());
			for (long t : RETURN_AGAIN) {
				later.postDelayed(() -> {
					if (!MainCarActivity.isInFront()) showBoreal();
				}, t);
			}
			finish(result);
		}

		private void showBoreal() {
			Intent own = new Intent(Intent.ACTION_MAIN).addCategory(PROJECTION)
					.setClassName(app, CarService.class.getName());
			try {
				if (manager != null) {
					manager.startCarActivity(own);
					return;
				}
			} catch (Exception | LinkageError ex) {
				Log.e("The car did not bring Boreal back: ", ex.getClass().getSimpleName());
			}
			try {
				if (MainCarActivity.current() != null) MainCarActivity.current().startCarActivity(own);
			} catch (Exception | LinkageError ex) {
				Log.e("Boreal could not come back by itself: ", ex.getClass().getSimpleName());
			}
		}

		private void finish(CarRoutes.Result result) {
			if (finished) return;
			finished = true;
			handler.removeCallbacksAndMessages(null);
			if (focus != null) {
				try {
					focus.removeFocusListener(this);
				} catch (RuntimeException | LinkageError ignored) {
				}
			}
			Car c = car;
			// What was asked last still has to reach the car.
			if (c != null) handler.postDelayed(() -> {
				try {
					c.disconnect();
				} catch (RuntimeException | LinkageError ignored) {
				}
			}, 8000);
			done.accept(result);
		}
	}

	private interface Opener {
		void open(Intent intent) throws Exception;
	}
}
