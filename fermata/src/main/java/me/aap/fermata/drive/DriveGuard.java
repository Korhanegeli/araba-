package me.aap.fermata.drive;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.constraintlayout.widget.ConstraintLayout;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import me.aap.fermata.R;
import me.aap.fermata.ui.activity.BorealTheme;
import me.aap.fermata.ui.activity.MainActivityDelegate;
import me.aap.fermata.ui.activity.MainActivityPrefs;
import me.aap.fermata.ui.fragment.CinemaOverlay;
import me.aap.fermata.ui.road.RoadView;
import me.aap.fermata.ui.view.BodyLayout;
import me.aap.utils.function.BooleanSupplier;
import me.aap.utils.pref.PreferenceStore.Pref;

/**
 * Watches each car screen: covers video, YouTube, web and the phone image while the car is driving
 * faster than the limit or location permission is missing, and shows the driving warning. Audio
 * keeps playing. All methods run on the main thread.
 */
public final class DriveGuard implements Runnable {
	public static final Pref<BooleanSupplier> SPEED_LOCK = Pref.b("DRIVE_SPEED_LOCK", true);
	public static final Pref<BooleanSupplier> WARNING = Pref.b("DRIVE_WARNING", true);
	private static final long TICK_MILLIS = 500L;
	private static final long BANNER_MILLIS = 5_000L;
	private static final Map<MainActivityDelegate, DriveGuard> hosts = new HashMap<>();
	/** Close actions of the phone screen images currently attached to a car screen. */
	private static final Set<Runnable> phoneImages = new LinkedHashSet<>();
	static final SpeedMonitor speed = new SpeedMonitor();
	/** Touch control and the road screen; they need the speed even when lock and warning are off. */
	private static final Set<Object> speedWatchers = new HashSet<>();
	private static volatile int coverEpoch;

	private final MainActivityDelegate activity;
	private final Handler handler = new Handler(Looper.getMainLooper());
	private final DriveWarningPolicy warnings = new DriveWarningPolicy();
	@Nullable private View cover;
	@Nullable private DriveSafetyPolicy.Verdict coverVerdict;
	@Nullable private View banner;
	private final Runnable hideBanner = () -> {
		remove(banner);
		banner = null;
	};

	private DriveGuard(MainActivityDelegate activity) {
		this.activity = activity;
	}

	public static void onHostResumed(MainActivityDelegate activity) {
		if (!activity.isCarActivity() || hosts.containsKey(activity)) return;
		DriveGuard guard = new DriveGuard(activity);
		hosts.put(activity, guard);
		guard.handler.post(guard);
	}

	public static void onHostPaused(MainActivityDelegate activity) {
		DriveGuard guard = hosts.remove(activity);
		if (guard == null) return;
		guard.handler.removeCallbacks(guard);
		guard.handler.removeCallbacks(guard.hideBanner);
		guard.hideBanner.run();
		guard.uncover();
		if (hosts.isEmpty() && !isSpeedNeededElsewhere()) {
			speed.stop(activity.getContext().getApplicationContext());
		}
	}

	/** A car screen is showing Boreal, or the phone screen image is on it. */
	static boolean isCarScreenActive() {
		return !hosts.isEmpty() || !phoneImages.isEmpty();
	}

	public static void phoneImageShown(Runnable close) {
		phoneImages.add(close);
	}

	public static void phoneImageHidden(Runnable close) {
		phoneImages.remove(close);
	}

	private static boolean isSpeedNeededElsewhere() {
		return ParkedGate.isWatching() || !speedWatchers.isEmpty();
	}

	public static void watchSpeed(Object owner, Context context) {
		speedWatchers.add(owner);
		speed.start(context.getApplicationContext());
	}

	public static void unwatchSpeed(Object owner, Context context) {
		if (speedWatchers.remove(owner) && hosts.isEmpty() && !isSpeedNeededElsewhere()) {
			speed.stop(context.getApplicationContext());
		}
	}

	/** The measured speed, NaN while it is not known. */
	public static float speedKmh() {
		return speed.kmh();
	}

	/** Where the car heads, in degrees from the north. */
	public static float bearing() {
		return speed.bearing();
	}

	/** Above the picture lock speed, as far as the last confident fixes tell. */
	public static boolean isDriving() {
		return speed.isDriving();
	}

	/** A picture on the car screen would be covered right now. */
	public static boolean isPictureLocked(Context context) {
		return DriveSafetyPolicy.evaluate(MainActivityPrefs.get().getBooleanPref(SPEED_LOCK),
				SpeedMonitor.hasPermission(context.getApplicationContext()), speed.isDriving()) !=
				DriveSafetyPolicy.Verdict.ALLOW;
	}

	/** About where the car is, for the weather and for places nearby: latitude and longitude, or null. */
	@Nullable
	public static double[] roughPosition() {
		return speed.roughPosition();
	}

	/** Whether a touch on the mirrored phone picture may reach the phone right now. */
	public static boolean allowsPhoneInput(Context context) {
		Context app = context.getApplicationContext();
		boolean covered = false;
		for (DriveGuard guard : hosts.values()) covered |= guard.cover != null;
		speed.start(app);
		return PhoneInputPolicy.allows(!hosts.isEmpty(), covered, SpeedMonitor.hasPermission(app),
				speed.isMoving() || speed.isDriving());
	}

	/** Changes whenever a picture gets covered; touches made before that are dropped. */
	public static int coverEpoch() {
		return coverEpoch;
	}

	@Override
	public void run() {
		if (hosts.get(activity) != this) return;
		handler.postDelayed(this, TICK_MILLIS);
		Context app = activity.getContext().getApplicationContext();
		boolean lock = MainActivityPrefs.get().getBooleanPref(SPEED_LOCK);
		boolean warn = MainActivityPrefs.get().getBooleanPref(WARNING);
		if (lock || warn) speed.start(app);
		else if (!isSpeedNeededElsewhere()) speed.stop(app);

		boolean fast = speed.isDriving();
		DriveSafetyPolicy.Verdict verdict =
				DriveSafetyPolicy.evaluate(lock, SpeedMonitor.hasPermission(app), fast);
		boolean picture = isPictureOnScreen();
		boolean blocked = picture && (verdict != DriveSafetyPolicy.Verdict.ALLOW);
		// A music page needs no cover when the road has taken its place completely.
		if (blocked && phoneImages.isEmpty() && (activity.getCinema() != null) &&
				activity.getCinema().hidePage()) picture = blocked = false;

		if (!blocked) uncover();
		else if ((cover == null) || (coverVerdict != verdict)) cover(verdict);

		switch (warnings.update(warn, picture && !blocked, fast)) {
			case OPENED -> showBanner(R.string.drive_warning_text);
			case SPEEDING -> showBanner(R.string.drive_warning_speed);
			default -> {
			}
		}
	}

	private boolean isPictureOnScreen() {
		if (!phoneImages.isEmpty()) return true;
		CinemaOverlay cinema = activity.getCinema();
		if ((cinema != null) && cinema.hidesPage()) return false;
		int fragment = activity.getActiveFragmentId();
		if ((fragment == R.id.youtube_fragment) || (fragment == R.id.web_browser_fragment)) return true;
		BodyLayout body = activity.getBody();
		return (body != null) && (body.isVideoMode() || body.isBothMode());
	}

	private void cover(DriveSafetyPolicy.Verdict reason) {
		uncover();
		coverEpoch++;
		Context ctx = activity.getContext();
		// Opaque from the first moment: the picture below must not be seen, whatever is drawn on top.
		FrameLayout screen = new FrameLayout(ctx);
		screen.setId(R.id.drive_cover);
		screen.setBackgroundColor(0xFF050F0C);
		screen.setClickable(true);
		screen.setFocusable(true);
		CinemaOverlay cinema = activity.getCinema();
		if (cinema != null) addRoad(ctx, screen, cinema.road());
		LinearLayout panel = new LinearLayout(ctx);
		panel.setOrientation(LinearLayout.VERTICAL);
		panel.setGravity(Gravity.CENTER);
		panel.addView(text(ctx, switch (reason) {
			case NO_PERMISSION -> R.string.drive_blocked_permission;
			default -> R.string.drive_blocked_fast;
		}));

		LinearLayout controls = new LinearLayout(ctx);
		controls.setGravity(Gravity.CENTER);
		var playback = activity.getMediaSessionCallback();
		controls.addView(icon(ctx, R.drawable.prev, playback::onSkipToPrevious));
		controls.addView(icon(ctx, R.drawable.play_pause, () -> {
			if (playback.isPlaying()) playback.onPause();
			else playback.onPlay();
		}));
		controls.addView(icon(ctx, R.drawable.next, playback::onSkipToNext));
		panel.addView(controls);

		if (reason == DriveSafetyPolicy.Verdict.NO_PERMISSION) {
			panel.addView(button(ctx, R.string.drive_location_allow,
					() -> DrivePermissionActivity.open(ctx)));
		}
		// The car screen's own keys stay above the cover and lead away from the picture.
		if (cinema == null) panel.addView(button(ctx, R.string.drive_go_home, this::goHome));

		FrameLayout.LayoutParams place = new FrameLayout.LayoutParams(
				ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
		if (cinema != null) {
			// The note stays above the road's car.
			place.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
			place.topMargin = dp(ctx, 12);
			GradientDrawable shade = new GradientDrawable();
			shade.setColor(BorealTheme.current(true).carPanel & 0xCCFFFFFF);
			shade.setCornerRadius(dp(ctx, 24));
			panel.setBackground(shade);
		}
		screen.addView(panel, place);

		if (attach(screen, false)) {
			cover = screen;
			coverVerdict = reason;
			screen.requestFocus();
			if (cinema != null) cinema.onCoverChanged(true);
		}
	}

	/** The same moving road as on the idle screen; a still picture until it is drawn. */
	private static void addRoad(Context ctx, FrameLayout screen, RoadView road) {
		ImageView still = new ImageView(ctx);
		still.setScaleType(ImageView.ScaleType.CENTER_CROP);
		still.setImageResource(R.drawable.cinema_backdrop);
		screen.addView(still, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
				ViewGroup.LayoutParams.MATCH_PARENT));
		road.moveTo(screen, 1, null);
	}

	private void goHome() {
		for (Runnable close : new ArrayList<>(phoneImages)) close.run();
		activity.setVideoMode(false, null);
		BodyLayout body = activity.getBody();
		if (body != null) body.setMode(BodyLayout.Mode.FRAME);
		activity.showFragment(R.id.dashboard_fragment);
	}

	private void uncover() {
		if (cover == null) return;
		remove(cover);
		cover = null;
		coverVerdict = null;
		if (activity.getCinema() != null) activity.getCinema().onCoverChanged(false);
	}

	private void showBanner(@StringRes int message) {
		handler.removeCallbacks(hideBanner);
		hideBanner.run();
		TextView view = text(activity.getContext(), message);
		view.setBackgroundColor(0xE6B3261E);
		if (!attach(view, true)) return;
		banner = view;
		handler.postDelayed(hideBanner, BANNER_MILLIS);
	}

	private boolean attach(View view, boolean topStrip) {
		View found = activity.findViewById(R.id.main_activity);
		if (!(found instanceof ViewGroup root)) return false;
		int height = topStrip ? ViewGroup.LayoutParams.WRAP_CONTENT : 0;

		if (root instanceof ConstraintLayout) {
			ConstraintLayout.LayoutParams p = new ConstraintLayout.LayoutParams(0, height);
			p.leftToLeft = p.rightToRight = p.topToTop = ConstraintLayout.LayoutParams.PARENT_ID;
			if (!topStrip) p.bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID;
			root.addView(view, p);
		} else {
			root.addView(view, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
					topStrip ? height : ViewGroup.LayoutParams.MATCH_PARENT));
		}

		// Above the phone screen image, which is raised by 100dp.
		view.setTranslationZ(dp(view.getContext(), topStrip ? 220 : 200));
		return true;
	}

	private static void remove(@Nullable View view) {
		if ((view != null) && (view.getParent() instanceof ViewGroup parent)) parent.removeView(view);
	}

	private static TextView text(Context ctx, @StringRes int message) {
		TextView view = new TextView(ctx);
		view.setText(message);
		view.setTextColor(Color.WHITE);
		view.setTextSize(20);
		view.setGravity(Gravity.CENTER);
		int pad = dp(ctx, 16);
		view.setPadding(pad, pad, pad, pad);
		return view;
	}

	private static View button(Context ctx, @StringRes int label, Runnable action) {
		TextView view = text(ctx, label);
		view.setTextColor(0xFF76DFC5);
		view.setFocusable(true);
		view.setOnClickListener(v -> action.run());
		return view;
	}

	private static View icon(Context ctx, @DrawableRes int drawable, Runnable action) {
		ImageView view = new ImageView(ctx);
		view.setImageResource(drawable);
		view.setColorFilter(Color.WHITE);
		view.setFocusable(true);
		view.setScaleType(ImageView.ScaleType.FIT_CENTER);
		int pad = dp(ctx, 12);
		view.setPadding(pad, pad, pad, pad);
		view.setLayoutParams(new LinearLayout.LayoutParams(dp(ctx, 80), dp(ctx, 80)));
		view.setOnClickListener(v -> action.run());
		return view;
	}

	private static int dp(Context ctx, int value) {
		return Math.round(value * ctx.getResources().getDisplayMetrics().density);
	}
}
