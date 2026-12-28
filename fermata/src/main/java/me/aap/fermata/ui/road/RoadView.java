package me.aap.fermata.ui.road;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.JavascriptInterface;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Locale;
import java.util.Objects;

import me.aap.fermata.BuildConfig;
import me.aap.fermata.R;
import me.aap.fermata.drive.DriveGuard;
import me.aap.fermata.media.lib.MediaLib.PlayableItem;
import me.aap.fermata.media.sound.OtherMusic;
import me.aap.fermata.media.sound.PageMusic;
import me.aap.fermata.media.sound.SongTitle;
import me.aap.fermata.media.sound.SoundBands;
import me.aap.fermata.ui.activity.MainActivityDelegate;
import me.aap.fermata.ui.activity.MainActivityPrefs;
import me.aap.utils.app.App;
import me.aap.utils.function.IntSupplier;
import me.aap.utils.function.Supplier;
import me.aap.utils.log.Log;
import me.aap.utils.pref.PreferenceStore.Pref;

/**
 * The moving road: the picture of the car screen while no video is shown. The car goes as fast as
 * the real one, sky and hour are those outside, and with the radio or a music page on the car dances,
 * the lights follow the sound and the song is named in the corner.
 * It is drawn by a page inside the app ({@code assets/yol}) that never loads anything from the
 * internet. Transparent until its first picture, so the host keeps a still picture under it.
 */
@SuppressLint("ViewConstructor")
public final class RoadView extends FrameLayout {
	/** Which road is shown, see {@link RoadPolicy.Land}: by the place, avenue, bridge, coast, forest. */
	public static final Pref<IntSupplier> SCENERY = Pref.i("BOREAL_ROAD_SCENERY", RoadPolicy.Land.AUTO);
	/** How the speed is shown, an index of {@link RoadPolicy#GAUGES}. */
	public static final Pref<IntSupplier> GAUGE = Pref.i("BOREAL_ROAD_GAUGE", 0);
	/** The colour of the car, an index of {@link RoadPolicy#PAINTS}. */
	public static final Pref<IntSupplier> PAINT = Pref.i("BOREAL_ROAD_PAINT", 0);
	/** What stands on the plate, see {@link RoadPolicy#plate}. */
	public static final Pref<IntSupplier> PLATE = Pref.i("BOREAL_ROAD_PLATE", RoadPolicy.PLATE_BOREAL);
	/** The owner's own words for the plate; they stay on his phone. */
	public static final Pref<Supplier<String>> PLATE_TEXT = Pref.s("BOREAL_ROAD_PLATE_TEXT", "");
	private static final String HOST = "appassets.androidplatform.net";
	private static final String ROOT = "/assets/yol/";
	/** The large microphone stands at the left of the speed, in dp. */
	private static final int SIDE = 84;
	private static final long TICK = 500L;
	private static final long SOUND_TICK = 40L;
	/** A hidden road is given up after this time; a page and its pictures need memory. */
	private static final long RELEASE_AFTER = 3 * 60_000L;
	private static final int MAX_FAILURES = 6;
	private static final long SLOW_REST = 30_000L;
	/** Without a new picture for this long the page hangs and is made anew. */
	private static final long STANDS_STILL = 8000L;
	/** Starts of this version of the app that were not yet drawn for this long. */
	private static final String STARTS = "starts";
	private static final String STARTED_BY = "started_by";
	private static final long PROVEN_AFTER = 10_000L;
	private static final String HEX = "0123456789abcdef";

	private final MainActivityDelegate activity;
	private final Handler handler = new Handler(Looper.getMainLooper());
	private final RoadPolicy.Speed speed = new RoadPolicy.Speed();
	private final RoadWeather weather;
	private final OtherMusic others;
	private final float[] bands = new float[SoundBands.COUNT];
	private final StringBuilder script = new StringBuilder(96);
	private final Runnable tick = this::tick;
	private final Runnable soundTick = this::soundTick;
	private final Runnable release = this::release;
	private final Runnable proven = () -> remember(0);
	@Nullable private WebView web;
	@Nullable private Runnable onDrawn;
	@Nullable private String sent;
	@Nullable private String sentSong;
	private boolean loaded;
	private boolean low;
	private String count = "";
	private long countedAt;
	private long movedAt;
	private boolean drawn;
	private boolean visible;
	private boolean sound;
	private boolean page;
	private int failures;
	private final RoadPolicy.Land land;
	private long lastTick;
	private int raised;

	public RoadView(MainActivityDelegate activity, Context ctx) {
		super(ctx);
		this.activity = activity;
		weather = new RoadWeather(activity.getContext().getApplicationContext());
		others = new OtherMusic(activity.getContext());
		SharedPreferences prefs = weather.prefs();
		// Every start shows the other landscape first, once the car leaves the town.
		land = new RoadPolicy.Land(prefs.getInt("land", -1) + 1);
		prefs.edit().putInt("land", land.turn()).apply();
		setId(R.id.cinema_road);
		setFocusable(false);
		setDescendantFocusability(FOCUS_BLOCK_DESCENDANTS);
		setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
	}

	/** There is one road; it moves to the place that shows it. */
	public void moveTo(ViewGroup host, int index, @Nullable Runnable onDrawn) {
		this.onDrawn = onDrawn;
		if (getParent() != host) {
			if (getParent() instanceof ViewGroup old) old.removeView(this);
			host.addView(this, index, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
					ViewGroup.LayoutParams.MATCH_PARENT));
		}
		if (drawn && (onDrawn != null)) onDrawn.run();
	}

	/** The keys along the bottom are shown: the speed steps above them. */
	public void setRaised(int pixels) {
		if (raised == pixels) return;
		raised = pixels;
		if (visible) send();
	}

	@Override
	public void onVisibilityAggregated(boolean isVisible) {
		super.onVisibilityAggregated(isVisible);
		if (visible == isVisible) return;
		visible = isVisible;
		Context app = activity.getContext().getApplicationContext();
		handler.removeCallbacks(release);
		if (isVisible) {
			DriveGuard.watchSpeed(this, app);
			lastTick = 0;
			if (web == null) create();
			else web.onResume();
			tick();
			run();
		} else {
			DriveGuard.unwatchSpeed(this, app);
			handler.removeCallbacks(tick);
			listen(false, false);
			run();
			if (web != null) web.onPause();
			handler.postDelayed(release, RELEASE_AFTER);
		}
	}

	/** The car screen is closed. */
	public void destroy() {
		if (visible) DriveGuard.unwatchSpeed(this, activity.getContext().getApplicationContext());
		visible = false;
		listen(false, false);
		handler.removeCallbacksAndMessages(null);
		release();
	}

	private void release() {
		WebView old = web;
		web = null;
		// Closed in the ordinary way, so nothing ended the app.
		if (old != null) remember(0);
		handler.removeCallbacks(proven);
		loaded = drawn = false;
		sent = sentSong = null;
		if (old == null) return;
		removeView(old);
		old.destroy();
	}

	@SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
	private void create() {
		if ((failures >= MAX_FAILURES) || "off".equals(testMode())) return;
		SharedPreferences prefs = weather.prefs();
		int starts = (prefs.getInt(STARTED_BY, 0) == BuildConfig.VERSION_CODE) ? prefs.getInt(STARTS, 0) : 0;
		if (RoadPolicy.endsTheApp(starts)) {
			failures = MAX_FAILURES;
			Log.e("The road ended the app before, the still picture stays");
			return;
		}
		remember(starts + 1);
		try {
			WebView w = new WebView(getContext());
			WebSettings s = w.getSettings();
			s.setJavaScriptEnabled(true);
			s.setAllowFileAccess(false);
			s.setAllowContentAccess(false);
			s.setTextZoom(100);
			w.setBackgroundColor(Color.TRANSPARENT);
			w.setVerticalScrollBarEnabled(false);
			w.setHorizontalScrollBarEnabled(false);
			w.setWebViewClient(new Client());
			w.addJavascriptInterface(new Page(w), "BorealHost");
			web = w;
			addView(w, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
			w.loadUrl("https://" + HOST + ROOT + ("slow".equals(testMode()) ? "index.html?slow" : low ? "index.html?low" : "index.html"));
		} catch (RuntimeException ex) {
			// No usable WebView on this phone: the still picture stays.
			failures = MAX_FAILURES;
			Log.e(ex, "The road can not be shown");
			release();
		}
	}

	/**
	 * How often the road was started without ever being drawn for a while. A graphics driver that fails
	 * takes the whole app with it, and that must not happen again at every start.
	 */
	private void remember(int starts) {
		SharedPreferences prefs = weather.prefs();
		// Written at once, but not on the main thread.
		App.get().execute(() -> prefs.edit().putInt(STARTED_BY, BuildConfig.VERSION_CODE)
				.putInt(STARTS, starts).commit());
	}

	/**
	 * The emulator has no graphics chip: there the car preview may ask for the still picture ("off") or
	 * for a few small pictures a second ("slow").
	 */
	@Nullable
	private String testMode() {
		Intent intent = activity.getAppActivity().getIntent();
		return (intent == null) ? null : intent.getStringExtra("boreal_road");
	}

	private void failed(@Nullable String why) {
		Log.e("The road stopped: ", why);
		// A phone in the sun gets slow and fast again: the road comes back later, with the smallest scenery.
		boolean slow = "too slow".equals(why);
		low |= slow;
		failures++;
		release();
		if (visible) handler.postDelayed(() -> {
			if (visible && (web == null)) create();
		}, slow ? SLOW_REST : 2000L * failures);
	}

	private void run() {
		if (loaded && (web != null)) web.evaluateJavascript("borealRoad.run(" + visible + ")", null);
	}

	private void tick() {
		handler.removeCallbacks(tick);
		if (!visible) return;
		handler.postDelayed(tick, TICK);
		send();
		watchPictures();
	}

	/** The picture must never just stand there. */
	private void watchPictures() {
		long now = SystemClock.elapsedRealtime();
		if (!drawn || (web == null) || "slow".equals(testMode())) {
			movedAt = now;
			return;
		}
		if (now - countedAt < 2000) return;
		// After a pause of the screen the clock starts again.
		if (now - countedAt > 5000) movedAt = now;
		countedAt = now;
		WebView asked = web;
		asked.evaluateJavascript("borealRoad.count()", n -> {
			if ((web != asked) || Objects.equals(n, count)) return;
			count = n;
			movedAt = SystemClock.elapsedRealtime();
		});
		if (now - movedAt > STANDS_STILL) {
			movedAt = now;
			failed("stands still");
		}
	}

	/** Speed, sky, hour and song; the page is only told what changed. */
	private void send() {
		long now = SystemClock.elapsedRealtime();
		long time = System.currentTimeMillis();
		float kmh = speed.update(DriveGuard.speedKmh(), DriveGuard.isDriving(), now);
		if (lastTick != 0) land.drive(kmh, now - lastTick);
		lastTick = now;

		double[] place = DriveGuard.roughPosition();
		if ((place != null) && weather.isOld(time)) weather.ask(place[0], place[1], time);
		double latitude = (place == null) ? RoadPolicy.HOME_LATITUDE : place[0];
		double longitude = (place == null) ? RoadPolicy.HOME_LONGITUDE : place[1];
		sendSong(now);
		if (!loaded || (web == null)) return;

		String air = weather.air(time);
		MainActivityPrefs prefs = MainActivityPrefs.get();
		int gauge = prefs.getIntPref(GAUGE);
		JSONObject o = new JSONObject();
		try {
			o.put("land", land.name(air, prefs.getIntPref(SCENERY)));
			o.put("dial", RoadPolicy.choice(RoadPolicy.GAUGES, gauge));
			// Only one of the ways to show the speed has a compass.
			o.put("bearing", (gauge == RoadPolicy.WITH_COMPASS) ? Math.round(DriveGuard.bearing()) : 0);
			o.put("paint", RoadPolicy.choice(RoadPolicy.PAINTS, prefs.getIntPref(PAINT)));
			o.put("plate", RoadPolicy.plate(prefs.getIntPref(PLATE), prefs.getStringPref(PLATE_TEXT)));
			o.put("hour", RoadPolicy.hour(latitude, longitude, time));
			o.put("air", air);
			o.put("speed", Math.round(kmh * 10) / 10.0);
			o.put("known", speed.isKnown());
			o.put("side", SIDE);
			o.put("up", Math.round(raised / getResources().getDisplayMetrics().density));
		} catch (JSONException ex) {
			return;
		}
		String text = o.toString();
		if (Objects.equals(sent, text)) return;
		sent = text;
		web.evaluateJavascript("borealRoad.set(" + text + ")", null);
	}

	/** The song in the corner of the road; nothing there while no music plays. */
	private void sendSong(long now) {
		PageMusic.Song p = PageMusic.isPlaying() ? PageMusic.song() : null;
		PlayableItem item = activity.getCurrentPlayable();
		boolean radio = (p == null) && (item != null) && !item.isVideo() &&
				activity.getMediaServiceBinder().isPlaying();
		listen((p != null) || radio, p != null);
		if (!loaded || (web == null)) return;
		// The page counts the seconds itself: it is told again only when song, place or cover changed.
		boolean own = (p != null) || radio || PageMusic.isPlaying() || activity.getMediaServiceBinder().isPlaying();
		PageMusic.Song other = null;
		boolean unnamed = false;
		if (own) {
			others.forgetSteady();
		} else {
			others.look();
			other = others.song();
			// Below the road a film or a page of Boreal itself may be heard: only the free road counts.
			unnamed = (other == null) && others.isSteady() && activity.getActiveFragmentId() == R.id.dashboard_fragment;
		}
		String key = (p != null) ? p + " " + PageMusic.cover().hashCode() :
				radio ? item.getName() + SongTitle.get() :
						(other != null) ? other + others.from() + others.cover().hashCode() : unnamed ? "?" : "";
		if (key.equals(sentSong)) return;
		sentSong = key;
		JSONObject o = null;
		try {
			if (p != null) {
				o = song(p.title(), p.by(), "YouTube Müzik").put("cover", PageMusic.cover()).put("long", p.seconds())
						.put("spot", p.spot() + Math.max(0, now - p.at()) / 1000);
				if (PageMusic.tone() != null) o.put("tone", new JSONArray(PageMusic.tone()));
			} else if (radio) {
				String live = item.isStream() ? activity.getContext().getString(R.string.cinema_live_radio) : "";
				SongTitle.Song s = SongTitle.get();
				o = (s == null) ? song(item.getName(), "", live) : song(s.title(), s.by(),
						live.isEmpty() ? item.getName() : item.getName() + " · " + live);
			} else if (other != null) {
				o = song(other.title(), other.by(), others.from()).put("cover", others.cover()).put("long", other.seconds())
						.put("spot", other.spot() + Math.max(0, now - other.at()) / 1000).put("guess", true);
				if (others.tone() != null) o.put("tone", new JSONArray(others.tone()));
			} else if (unnamed) {
				Context words = activity.getContext();
				o = song(words.getString(R.string.boreal_music_plays), OtherMusic.isAllowed(words) ? "" :
						words.getString(R.string.boreal_music_name_hint), "").put("guess", true);
			}
		} catch (JSONException ex) {
			return;
		}
		web.evaluateJavascript("borealRoad.now(" + o + ")", null);
	}

	private static JSONObject song(String title, String by, String from) throws JSONException {
		return new JSONObject().put("title", title).put("by", by).put("from", from).put("long", 0);
	}

	private void listen(boolean on, boolean toPage) {
		if ((sound == on) && (page == toPage)) return;
		sound = on;
		page = toPage;
		SoundBands.get().setWatched(on && !toPage);
		PageMusic.setWatched(on && toPage);
		handler.removeCallbacks(soundTick);
		if (on) soundTick();
	}

	private void soundTick() {
		handler.postDelayed(soundTick, SOUND_TICK);
		if (!loaded || (web == null)) return;
		if (!(page ? PageMusic.read(bands) : SoundBands.get().read(System.nanoTime(), bands))) return;
		script.setLength(0);
		script.append("borealRoad.bands('");
		for (float v : bands) {
			int b = Math.max(0, Math.min(255, Math.round(v * 255)));
			script.append(HEX.charAt(b >> 4)).append(HEX.charAt(b & 15));
		}
		web.evaluateJavascript(script.append("')").toString(), null);
	}

	/** Called by the page, on a thread of its own. */
	private final class Page {
		private final WebView owner;

		Page(WebView owner) {
			this.owner = owner;
		}

		@JavascriptInterface
		public void loaded() {
			post(() -> {
				loaded = true;
				sent = sentSong = null;
				send();
				RoadView.this.run();
			});
		}

		@JavascriptInterface
		public void ready() {
			post(() -> {
				drawn = true;
				failures = 0;
				handler.postDelayed(proven, PROVEN_AFTER);
				if (onDrawn != null) onDrawn.run();
			});
		}

		@JavascriptInterface
		public void failed(String why) {
			post(() -> RoadView.this.failed(why));
		}

		private void post(Runnable r) {
			handler.post(() -> {
				if (web == owner) r.run();
			});
		}
	}

	/** Serves the page's own files and nothing else. */
	private final class Client extends WebViewClient {
		@Override
		public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
			String path = request.getUrl().getPath();
			if (HOST.equals(request.getUrl().getHost()) && (path != null) && path.startsWith(ROOT) &&
					!path.contains("..")) {
				try {
					return new WebResourceResponse(type(path), "UTF-8",
							view.getContext().getApplicationContext().getAssets().open(path.substring("/assets/".length())));
				} catch (IOException ex) {
					Log.d("No such picture: ", path);
				}
			}
			return new WebResourceResponse("text/plain", "UTF-8", 404, "Not Found", null,
					new ByteArrayInputStream(new byte[0]));
		}

		@Override
		public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
			return true;
		}

		@Override
		public boolean onRenderProcessGone(WebView view, RenderProcessGoneDetail detail) {
			if (view == web) RoadView.this.failed("renderer");
			return true;
		}
	}

	static String type(@NonNull String path) {
		String end = path.substring(path.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
		return switch (end) {
			case "html" -> "text/html";
			case "js" -> "text/javascript";
			case "webp" -> "image/webp";
			case "png" -> "image/png";
			default -> "application/octet-stream";
		};
	}
}
