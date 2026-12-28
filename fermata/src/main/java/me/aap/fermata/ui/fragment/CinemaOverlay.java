package me.aap.fermata.ui.fragment;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.support.v4.media.session.PlaybackStateCompat;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.constraintlayout.widget.ConstraintLayout;

import java.util.List;
import java.util.function.Consumer;

import me.aap.fermata.R;
import me.aap.fermata.drive.DriveGuard;
import me.aap.fermata.media.lib.MediaLib.PlayableItem;
import me.aap.fermata.media.service.FermataServiceUiBinder;
import me.aap.fermata.media.service.PlaybackTimelineSnapshot;
import me.aap.fermata.media.sound.PageMusic;
import me.aap.fermata.setup.SetupGuideActivity;
import me.aap.fermata.ui.activity.BorealTheme;
import me.aap.fermata.ui.activity.MainActivityDelegate;
import me.aap.fermata.ui.activity.MainActivityListener;
import me.aap.fermata.ui.activity.VoiceCommand;
import me.aap.fermata.ui.fragment.CinemaPolicy.Source;
import me.aap.fermata.ui.fragment.CinemaPolicy.Stage;
import me.aap.fermata.ui.policy.PlaybackTimelinePolicy;
import me.aap.fermata.ui.road.RoadStill;
import me.aap.fermata.ui.road.RoadView;
import me.aap.fermata.ui.view.BodyLayout;
import me.aap.fermata.ui.voice.CarSpeech;

/**
 * The whole car interface: a full screen picture, a video or the moving road, with small keys along
 * the bottom and a list on the left. Both step aside and come back on touch. The road is the only
 * picture of its own; the driving cover in {@code drive/} keeps deciding whether a video may be seen.
 * While a music page plays, the road is drawn over the page. What was said to the microphone and the
 * answer to it stand in a small strip at the top right.
 */
@SuppressLint("ViewConstructor")
public final class CinemaOverlay extends FrameLayout
		implements MainActivityListener, FermataServiceUiBinder.Listener, CinemaMenu.Host {
	private static final long HIDE_AFTER_START = 1500L;
	private static final long HIDE_IDLE = 6000L;
	/** Time to read the list before the road has the whole screen. */
	private static final long HIDE_HOME = 15000L;
	/** A list that was called needs a moment longer than the keys alone. */
	private static final long HIDE_LIST = 10000L;
	/** A list that was asked for by voice has to be read first. */
	private static final long HIDE_CHOICE = 30_000L;
	private static final long TICK = 1000L;
	/** A list page without a player goes back to the picture, for example after a dead channel. */
	private static final long EMPTY_PAGE = 2500L;
	/** A YouTube video that plays inside its page takes the whole screen after this pause. */
	private static final long FILL_AFTER = 1200L;
	/** A wait shorter than this is not worth a sign. */
	private static final long WAIT_SIGN_AFTER = 700L;
	/** How long an answer can be read. */
	private static final long NOTE = 7000L;
	/** Above the page, below menus; above the driving cover only while that is up. */
	private static final int Z = 6;
	private static final int DARK = 0xFF050F0C;
	/** The strip at the left that belongs to the large microphone, in dp. */
	static final int SIDE = 92;
	private static final int MIC = 76;
	private static final int Z_COVERED = 210;

	private final MainActivityDelegate activity;
	private final Handler handler = new Handler(Looper.getMainLooper());
	private int accent;
	private final LinearLayout bar;
	private final View seekRow;
	private final TextView position;
	private final TextView length;
	private final SeekBar seek;
	private final CinemaKeys keys;
	private final CinemaMusic music;
	private final ImageView mic;
	private final CinemaMenu menu;
	private final FrameLayout roadLayer;
	private final TextView note;
	private final CinemaVoice voice;
	private final ProgressBar waiting;
	private final RoadView road;
	private final Runnable hide = this::hideControls;
	private final Runnable tick = this::tick;
	private final Runnable leaveEmptyPage = this::leaveEmptyPage;
	private final Runnable fillScreen = this::fillScreen;
	private final Runnable showWaiting = this::showWaiting;
	private final Runnable hideNote = () -> showNote(null, null, 0);
	private Stage stage = Stage.HOME;
	private boolean shown = true;
	private boolean covered;
	private boolean inputActive;
	private boolean seeking;
	private boolean pageFilm;
	private boolean menuWanted = true;
	private boolean fillPending;
	private boolean waitPending;
	@Nullable private Source web;
	/** The list of the idle screen. */
	private Source home = Source.TV;
	private boolean listAsked;
	private boolean soundChosen;
	/** The list of places is wanted, over whatever is on the screen. */
	private boolean places;
	/** The road covers the music page. */
	private boolean listening;
	/** The site of YouTube Music itself is wanted, to sign in. */
	private boolean musicSite;
	private long touchedAt;
	private long musicSince;
	private long firstVideo;
	private boolean noteListens;

	/** Adds the car interface to the activity's root view. */
	@Nullable
	public static CinemaOverlay attach(MainActivityDelegate activity) {
		ViewGroup root = activity.getAppActivity().findViewById(R.id.main_activity);
		if (!(root instanceof ConstraintLayout)) return null;
		CinemaOverlay overlay = new CinemaOverlay(activity, root.getContext());
		ConstraintLayout.LayoutParams p = new ConstraintLayout.LayoutParams(0, 0);
		p.leftToLeft = p.rightToRight = p.topToTop = p.bottomToBottom =
				ConstraintLayout.LayoutParams.PARENT_ID;
		// The picture is dark by day and by night, so is everything around it.
		root.setBackgroundColor(DARK);
		root.addView(overlay, p);
		if (activity.isCarActivityNotMirror()) {
			SetupGuideActivity.rememberCarOpened(activity.getContext());
		}
		// The test device has no microphone: the car preview on a phone takes a written sentence.
		Intent i = activity.getAppActivity().getIntent();
		String said = ((i != null) && i.getBooleanExtra("boreal_car_preview", false)) ?
				i.getStringExtra("boreal_say") : null;
		if (said != null) {
			new Handler(Looper.getMainLooper()).postDelayed(() -> activity.submitAssistantText(said), 12_000L);
		}
		return overlay;
	}

	private CinemaOverlay(MainActivityDelegate activity, Context ctx) {
		super(ctx);
		this.activity = activity;
		setId(R.id.cinema_overlay);
		setTranslationZ(dp(Z));
		accent = BorealTheme.current(true).carAccent;

		road = new RoadView(activity, ctx);
		voice = new CinemaVoice(activity, this);
		roadLayer = new FrameLayout(ctx);
		roadLayer.setId(R.id.cinema_road_layer);
		// Opaque: the page below must not be seen, whatever the road draws.
		roadLayer.setBackgroundColor(DARK);
		RoadStill still = new RoadStill(ctx);
		roadLayer.addView(still, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
		roadLayer.setVisibility(GONE);
		addView(roadLayer, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
		// A channel that is still loading must not look like a dead, black screen.
		waiting = new ProgressBar(ctx);
		waiting.setId(R.id.cinema_waiting);
		waiting.setIndeterminateTintList(ColorStateList.valueOf(0xFFF4F8F6));
		waiting.setVisibility(GONE);
		addView(waiting, new LayoutParams(dp(56), dp(56), Gravity.CENTER));

		menu = new CinemaMenu(activity, ctx, accent, this);
		addView(menu, new LayoutParams(0, LayoutParams.MATCH_PARENT));

		bar = new LinearLayout(ctx);
		bar.setId(R.id.cinema_bar);
		bar.setOrientation(LinearLayout.VERTICAL);
		bar.setBackground(CinemaMenu.panel(ctx, 24));
		bar.setPadding(dp(6), dp(6), dp(6), dp(6));
		bar.setClickable(true);

		LinearLayout seekLine = new LinearLayout(ctx);
		seekLine.setGravity(Gravity.CENTER_VERTICAL);
		seekLine.setPadding(dp(12), 0, dp(12), 0);
		position = CinemaMenu.text(ctx, 14, Typeface.NORMAL);
		length = CinemaMenu.text(ctx, 14, Typeface.NORMAL);
		seek = new SeekBar(ctx);
		seek.setContentDescription(activity.getContext().getString(R.string.cinema_seek));
		seek.setProgressTintList(ColorStateList.valueOf(accent));
		seek.setThumbTintList(ColorStateList.valueOf(accent));
		seek.setProgressBackgroundTintList(ColorStateList.valueOf(0x66FFFFFF));
		seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
			@Override
			public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
				if (fromUser) position.setText(CinemaPolicy.time(progress * 1000L));
			}

			@Override
			public void onStartTrackingTouch(SeekBar bar) {
				seeking = true;
				handler.removeCallbacks(hide);
			}

			@Override
			public void onStopTrackingTouch(SeekBar bar) {
				seeking = false;
				activity.getMediaServiceBinder().seekTo(bar.getProgress() * 1000L);
				hideLater(HIDE_IDLE);
			}
		});
		seekLine.addView(position);
		seekLine.addView(seek, new LinearLayout.LayoutParams(0, dp(40), 1F));
		seekLine.addView(length);
		seekLine.setVisibility(GONE);
		seekRow = seekLine;
		bar.addView(seekLine, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT,
				LayoutParams.WRAP_CONTENT));

		keys = new CinemaKeys(ctx, activity.getContext(), accent, this::select, activity::onBackPressed, () -> {
			activity.getMediaServiceBinder().onPlayPauseButtonClick();
			hideLater(HIDE_IDLE);
		});
		bar.addView(keys, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(52)));
		LayoutParams bp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT,
				Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
		// In the middle of what the microphone leaves; the layout counts the difference of the margins twice.
		bp.setMargins(dp((SIDE + 10) / 2), 0, dp(10), dp(10));
		addView(bar, bp);

		music = new CinemaMusic(ctx, activity.getContext(), accent, dp(SIDE), new CinemaMusic.Host() {
			@Override
			public void onTileChosen() {
				// The road with the dancing car comes a little sooner than after a touch.
				touchedAt = SystemClock.elapsedRealtime() - CinemaPolicy.MUSIC_UNTOUCHED + CinemaPolicy.MUSIC_CHOSEN;
			}

			@Override
			public void onSiteWanted() {
				musicSite = true;
				update();
			}

			@Override
			public void onMusicBack() {
				if (PageMusic.isPlaying()) {
					listening = true;
					showControls(HIDE_IDLE);
				} else {
					close();
				}
			}
		});
		music.setVisibility(GONE);
		// Under the list and the keys: places to drive to may be offered over the covers.
		addView(music, indexOfChild(menu), new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
		PageMusic.setScreen(music);

		// His wish: large, on the driver's side, and always there.
		mic = new ImageView(ctx);
		mic.setId(R.id.cinema_voice_key);
		mic.setImageResource(R.drawable.boreal_ic_mic);
		mic.setPadding(dp(18), dp(18), dp(18), dp(18));
		mic.setFocusable(true);
		mic.setContentDescription(activity.getContext().getString(R.string.cinema_speak));
		mic.setOnClickListener(v -> activity.startGlobalVoiceControl());
		LayoutParams mp = new LayoutParams(dp(MIC), dp(MIC), Gravity.BOTTOM | Gravity.START);
		mp.setMargins(dp((SIDE - MIC) / 2), 0, 0, dp(6));
		addView(mic, mp);
		paintMic();
		bar.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
			if ((b - t) != (ob - ot)) post(this::place);
		});

		note = CinemaMenu.text(ctx, 19, Typeface.NORMAL);
		note.setId(R.id.cinema_note);
		note.setMaxLines(6);
		note.setGravity(Gravity.CENTER_VERTICAL);
		note.setPadding(dp(22), dp(13), dp(24), dp(13));
		note.setCompoundDrawablePadding(dp(12));
		note.setBackground(CinemaMenu.panel(ctx, 26));
		note.setVisibility(GONE);
		LayoutParams np = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT,
				Gravity.TOP | Gravity.END);
		// Right of the song, and away from the round button that Android Auto may keep in this corner.
		np.setMargins(dp(24), dp(14), dp(20) + activity.getAppActivity().getCarHostEndInset(), 0);
		addView(note, np);

		activity.addBroadcastListener(this,
				ACTIVITY_DESTROY | FRAGMENT_CHANGED | FRAGMENT_CONTENT_CHANGED | MODE_CHANGED);
		activity.getMediaServiceBinder().addBroadcastListener(this);
		post(this::update);
		hideLater(HIDE_HOME);
	}

	private void paintMic() {
		mic.setBackground(CinemaMenu.keyBackground(getContext(), accent, MIC / 2));
		mic.setImageTintList(ColorStateList.valueOf(CinemaPolicy.textOn(accent)));
	}

	/** Large covers in the place of the page of YouTube Music; never while the picture lock is closed. */
	private boolean showsMusic() {
		return (stage == Stage.BROWSE) && (web == Source.MUSIC) && !musicSite && !covered && !inputActive &&
				(activity.getActiveFragmentId() == R.id.web_browser_fragment) &&
				!DriveGuard.isPictureLocked(activity.getContext());
	}

	/** Another theme was chosen on the phone: only the colours change, whatever plays goes on. */
	public void onThemeChanged() {
		accent = BorealTheme.current(true).carAccent;
		bar.setBackground(CinemaMenu.panel(getContext(), 24));
		bar.setPadding(dp(6), dp(6), dp(6), dp(6));
		seek.setProgressTintList(ColorStateList.valueOf(accent));
		seek.setThumbTintList(ColorStateList.valueOf(accent));
		menu.setAccent(accent);
		keys.setAccent(accent);
		music.setAccent(accent);
		paintMic();
		note.setBackground(CinemaMenu.panel(getContext(), 26));
		note.setPadding(dp(22), dp(13), dp(24), dp(13));
		update();
	}

	CinemaVoice voice() {
		return voice;
	}

	/**
	 * Hears a spoken sentence first. {@code effect} is told once whether it was meant for the car screen
	 * and whether the sound that was paused for listening goes on.
	 */
	public void onHeard(List<String> heard, Consumer<VoiceEffect> effect) {
		voice.run(heard, effect);
	}

	/** A command that the talking assistant was asked for; false when it is none of the car screen's. */
	public boolean obey(String command) {
		CarSpeech.Order o = CarSpeech.understand(command);
		if ((o == null) || !o.sure()) return false;
		voice.run(List.of(command), effect -> {
		});
		return true;
	}

	/** @param exact a written address, not a spoken sentence */
	public void drive(String place, boolean exact) {
		voice.drive(place, exact);
	}

	public enum VoiceEffect {
		/** Not for the car screen: the assistant is asked. */
		OTHER,
		/** Done, what played before goes on. */
		RESUME,
		/** Done, something else plays now or nothing at all. */
		REPLACE
	}

	/** The microphone listens; {@code cancel} runs when the strip is touched. */
	public void showListening(@Nullable String heard, Runnable cancel) {
		if (heard == null) voice.prepare();
		String text = ((heard == null) || heard.isEmpty()) ?
				activity.getContext().getString(R.string.cinema_listening) : heard;
		showNote(text, cancel, 60_000L);
		noteListens = true;
		Drawable mic = activity.getContext().getDrawable(R.drawable.boreal_ic_mic);
		if (mic == null) return;
		mic = mic.mutate();
		mic.setTint(accent);
		mic.setBounds(0, 0, dp(28), dp(28));
		note.setCompoundDrawablesRelative(mic, null, null, null);
	}

	/** The microphone is closed; an answer that came meanwhile stays. */
	public void endListening() {
		if (noteListens) showNote(null, null, 0);
	}

	/** An answer to the driver. */
	public void say(@Nullable CharSequence text) {
		showNote(text, null, NOTE);
	}

	private void showNote(@Nullable CharSequence text, @Nullable Runnable onTouch, long time) {
		handler.removeCallbacks(hideNote);
		noteListens = false;
		boolean show = (text != null) && (text.length() > 0);
		if (show) {
			note.setText(text);
			note.setCompoundDrawablesRelative(null, null, null, null);
			note.setMaxWidth(Math.max(dp(240), Math.round(getWidth() * 0.44F)));
			handler.postDelayed(hideNote, time);
		}
		note.setOnClickListener(v -> {
			showNote(null, null, 0);
			if (onTouch != null) onTouch.run();
		});
		fade(note, show);
	}

	/** The moving road, for whoever shows it. */
	public RoadView road() {
		return road;
	}

	/** A key was pressed: lists open over the picture, pages take the screen. */
	void select(Source s) {
		int fragment = activity.getActiveFragmentId();
		boolean hadPlaces = places;
		places = false;
		if (s == Source.MAP) {
			places = !(hadPlaces && menu.isShown());
			// Not over the driving cover: its picture is left, the sound goes on.
			if (places && covered) activity.showDashboard();
			if (places) menu.showPlaces(voice.places(), R.string.cinema_where);
		} else if (s.isLibrary()) {
			home = s;
			boolean same = menu.isShown() && (menu.source() == s);
			menuWanted = !same;
			listAsked = covered || CinemaPolicy.isPage(stage);
			if (listAsked) {
				// Away from the covered picture; what plays there goes on as sound.
				if (!covered) pause();
				activity.showDashboard();
			}
			if (menuWanted && !covered) menu.showLibrary(s);
		} else if (s == Source.YOUTUBE) {
			if (fragment != R.id.youtube_fragment) {
				open(() -> activity.showFragmentWhenReady(R.id.youtube_fragment));
			} else if ((stage == Stage.WATCH) && (page() != null)) {
				menuWanted = !(menu.isShown() && (menu.source() == s));
				if (menuWanted) menu.showPage(page());
			}
		} else if ((fragment == R.id.web_browser_fragment) && (web == s)) {
			if (stage == Stage.WATCH) {
				// The same key again leaves the full screen for the page.
				activity.onBackPressed();
			} else if (s == Source.MUSIC) {
				if (stage == Stage.LISTEN) showMusicPage();
				else if (musicSite) musicSite = false;
				else if (PageMusic.isPlaying()) listening = true;
			}
		} else {
			web = s;
			if (s == Source.MUSIC) music.reset();
			open(() -> StreamingServices.open(activity, StreamingServices.of(s)));
		}
		update();
		hideLater(idle());
	}

	/** Looks for a song on YouTube Music and plays the first answer. */
	void searchMusic(String words) {
		web = Source.MUSIC;
		PageMusic.playFirstAnswer();
		music.hold();
		open(() -> StreamingServices.searchMusic(activity, words));
		update();
	}

	/** Looks for a video on YouTube. */
	void searchVideo(String words, boolean play) {
		firstVideo = play ? SystemClock.elapsedRealtime() : 0;
		open(() -> activity.routeVoiceCommand("youtube", new VoiceCommand(words, VoiceCommand.ACTION_FIND)));
		update();
	}

	/** The answers of a search are there: the driver asked for the video, not for a list. */
	public boolean takesFirstVideo() {
		boolean first = (firstVideo != 0) && (SystemClock.elapsedRealtime() - firstVideo < 30_000L);
		firstVideo = 0;
		return first;
	}

	private void open(Runnable page) {
		pause();
		listening = places = musicSite = false;
		touchedAt = SystemClock.elapsedRealtime();
		menuWanted = false;
		activity.setActiveNavItemId(R.id.dashboard_fragment);
		page.run();
	}

	private void pause() {
		if (activity.getMediaServiceBinder().isPlaying()) activity.getMediaServiceBinder().pause();
		if (PageMusic.isPlaying()) PageMusic.pause();
	}

	@Nullable
	private CinemaPage page() {
		return (activity.getActiveFragment() instanceof CinemaPage p) ? p : null;
	}

	/** Nothing plays and no page is open any more. */
	void close() {
		pause();
		listening = false;
		activity.showDashboard();
		update();
	}

	/** Places to choose from, over whatever is on the screen. */
	void offer(List<CinemaMenu.Choice> rows, int heading) {
		// Not over the driving cover: its picture is left, the sound goes on.
		if (covered) activity.showDashboard();
		places = true;
		menu.showPlaces(rows, heading);
		showControls(HIDE_CHOICE);
	}

	void hidePlaces() {
		if (!places) return;
		places = false;
		update();
	}

	/** The page itself, for choosing another song; not while the picture lock is closed. */
	private void showMusicPage() {
		if (DriveGuard.isPictureLocked(activity.getContext())) {
			say(activity.getContext().getString(R.string.cinema_music_driving));
			return;
		}
		listening = false;
		touchedAt = SystemClock.elapsedRealtime();
		update();
	}

	/** The music page started, stopped or changed its song; also told about every second while it plays. */
	public void onPageMusic() {
		long now = SystemClock.elapsedRealtime();
		if (music.getVisibility() == VISIBLE) music.refreshSong();
		if (!PageMusic.isPlaying()) musicSince = 0;
		else if (musicSince == 0) musicSince = now;
		boolean cover = (musicSince != 0) && CinemaPolicy.coversMusic(stage, inputActive, now - touchedAt,
				now - musicSince) && (activity.getActiveFragmentId() == R.id.web_browser_fragment);
		if (cover) listening = true;
		if (cover || (listening && !PageMusic.isOpen())) {
			listening &= PageMusic.isOpen();
			update();
		} else if (bar.getVisibility() == VISIBLE) {
			tick();
		}
	}

	/**
	 * The car drives too fast for a page on the screen: with music on, the road takes its place.
	 *
	 * @return whether no part of the page can be seen any more
	 */
	public boolean hidePage() {
		if (activity.getActiveFragmentId() != R.id.web_browser_fragment) return false;
		if (!listening && PageMusic.isPlaying() && !activity.isVideoMode()) {
			listening = true;
			update();
		}
		return hidesPage();
	}

	/** The road covers the open page completely. */
	public boolean hidesPage() {
		return listening && (stage == Stage.LISTEN) && (roadLayer.getVisibility() == VISIBLE) &&
				(activity.getActiveFragmentId() == R.id.web_browser_fragment);
	}

	@Override
	public void onItemChosen(PlayableItem item) {
		play(item);
	}

	void play(PlayableItem item) {
		CinemaUsage.opened(activity.getContext(), item.isVideo() ? Source.TV : Source.RADIO, item.getId());
		places = false;
		// Music of a page gives the sound to the channel.
		if (PageMusic.isPlaying()) PageMusic.pause();
		if (!item.isVideo()) {
			listen(item);
			return;
		}
		PlayableItem current = activity.getCurrentPlayable();
		boolean same = (current != null) && DashboardPlayableNavigator.isSamePlayable(current, item) &&
				activity.getMediaServiceBinder().isPlaying();
		if ((stage == Stage.WATCH) && (activity.getActiveFragment() instanceof MediaLibFragment)) {
			if (!same) activity.getBody().playItem(item);
		} else {
			if (stage == Stage.WATCH) pause();
			DashboardPlayableNavigator.playFullScreen(activity, item);
		}
		hideLater(HIDE_AFTER_START);
	}

	/** A station has no picture: it plays over the road. */
	private void listen(PlayableItem item) {
		if (stage != Stage.HOME) {
			soundChosen = true;
			pause();
			activity.showDashboard();
		}
		PlayableItem current = activity.getCurrentPlayable();
		boolean same = (current != null) && DashboardPlayableNavigator.isSamePlayable(current, item) &&
				activity.getMediaServiceBinder().isPlaying();
		if (!same) activity.getMediaServiceBinder().playItem(item);
		hideLater(HIDE_AFTER_START);
	}

	@Override
	public void onVideoChosen(CinemaPage page, String id) {
		page.openCinemaVideo(id);
		hideLater(HIDE_AFTER_START);
	}

	@Override
	public void onPageChosen(CinemaPage page) {
		menuWanted = false;
		page.leaveCinemaVideo();
		update();
	}

	/** The driving cover went up or down. */
	public void onCoverChanged(boolean covered) {
		if (this.covered == covered) return;
		this.covered = covered;
		if (covered) menuWanted = false;
		setTranslationZ(dp(covered ? Z_COVERED : Z));
		showControls(HIDE_IDLE);
	}

	/** A film fills the open web page, or no longer does. */
	public void onPageFilm(boolean filling) {
		if (pageFilm == filling) return;
		pageFilm = filling;
		update();
	}

	/** The on-screen keyboard needs the whole screen. */
	public void onInputChanged(boolean active) {
		inputActive = active;
		update();
	}

	/** The car shows Boreal again after something else was open. */
	public void onHostForegrounded() {
		handler.removeCallbacks(updateSoon);
		handler.post(updateSoon);
		if (stage != Stage.BROWSE) showControls(HIDE_IDLE);
	}

	/** Back from a channel, video or film returns to the list it was chosen from. */
	public boolean onBack() {
		if (places && menu.isShown()) {
			places = false;
			update();
			return true;
		}
		if (stage == Stage.LISTEN) {
			showMusicPage();
			return true;
		}
		if (music.getVisibility() == VISIBLE) {
			close();
			return true;
		}
		if (stage != Stage.WATCH) return false;
		CinemaPage page = page();
		if (page != null) {
			onPageChosen(page);
			return true;
		}
		if (!(activity.getActiveFragment() instanceof MediaLibFragment)) return false;
		pause();
		home = Source.TV;
		menuWanted = true;
		activity.showDashboard();
		return true;
	}

	private void showControls(long hideAfter) {
		shown = true;
		update();
		hideLater(hideAfter);
	}

	private void hideLater(long delay) {
		handler.removeCallbacks(hide);
		handler.postDelayed(hide, delay);
	}

	private long idle() {
		return places || (menuWanted && (stage != Stage.BROWSE)) ? HIDE_LIST : HIDE_IDLE;
	}

	private void hideControls() {
		handler.removeCallbacks(hide);
		if (!CinemaPolicy.mayHide(stage, covered) || seeking) return;
		if (isPreparing()) {
			hideLater(HIDE_AFTER_START);
			return;
		}
		shown = false;
		menuWanted = places = false;
		update();
	}

	/** The keys stay until the first picture is there. */
	private boolean isPreparing() {
		int st = playbackState();
		return (st == PlaybackStateCompat.STATE_CONNECTING) || isWaiting();
	}

	private boolean isWaiting() {
		Stage s = ((stage == Stage.HOME) && isListening()) ? Stage.WATCH : stage;
		return !covered && CinemaPolicy.isWaiting(s, page() != null, playbackState());
	}

	private void showWaiting() {
		waitPending = false;
		if (isWaiting()) fade(waiting, true);
	}

	/** Brings the keys, the list and the room for them in line with what is on the screen. */
	private void update() {
		if (activity.getAppActivity().isDestroyed()) return;
		BodyLayout body = activity.getBody();
		if ((body != null) && body.isBothMode()) {
			// No split screen in the car: a list page with a video is the video.
			body.setMode(BodyLayout.Mode.VIDEO);
			return;
		}
		int fragment = activity.getActiveFragmentId();
		if (fragment != R.id.web_browser_fragment) pageFilm = listening = false;
		if (web != Source.MUSIC) listening = false;
		Stage now = CinemaPolicy.stage(activity.isVideoMode(), pageFilm, listening, fragment);
		if (now != stage) {
			Stage before = stage;
			stage = now;
			if (now == Stage.LISTEN) {
				road.moveTo(roadLayer, 1, null);
				hideLater(HIDE_AFTER_START);
			} else if (now == Stage.WATCH) {
				hideLater(HIDE_AFTER_START);
			} else {
				if (before == Stage.WATCH) handler.removeCallbacks(hide);
				shown = true;
				if (now == Stage.HOME) {
					menuWanted = listAsked || !(soundChosen || isListening());
					listAsked = soundChosen = false;
					hideLater(menuWanted ? HIDE_HOME : HIDE_AFTER_START);
				}
			}
		}
		// At once, never half transparent: the driving guard relies on it.
		setVisible(roadLayer, stage == Stage.LISTEN);
		boolean tiles = showsMusic();
		music.show(tiles);
		// The page under the covers plays on but need not be painted.
		PageMusic.setCovered(tiles || (stage == Stage.LISTEN));
		boolean keysShown = (shown || !CinemaPolicy.mayHide(stage, covered)) && !inputActive && !(tiles && !places);
		setVisible(mic, !inputActive);
		// Over a video it steps back, but never away.
		mic.setAlpha(((stage == Stage.WATCH) && !keysShown) ? 0.6F : 1F);
		Source open = (stage == Stage.HOME) || (menu.source() == null) || (menu.source() == Source.MAP) ?
				home : menu.source();
		boolean listShown = keysShown && !places && menuWanted &&
				CinemaPolicy.mayShowMenu(stage, covered, open);
		if (listShown && (menu.source() != open)) menu.showLibrary(open);
		boolean menuShown = listShown || (keysShown && places && !covered);
		fade(menu, menuShown);
		fade(bar, keysShown);
		keys.select(menuShown ? menu.source() : (stage == Stage.HOME) ? (isListening() ? Source.RADIO : null) :
				CinemaPolicy.sourceOf(fragment, web));
		setVisible(keys.back, stage != Stage.HOME);
		place();
		if (!isWaiting()) {
			handler.removeCallbacks(showWaiting);
			waitPending = false;
			fade(waiting, false);
		} else if ((waiting.getVisibility() != VISIBLE) && !waitPending) {
			waitPending = true;
			handler.postDelayed(showWaiting, WAIT_SIGN_AFTER);
		}
		handler.removeCallbacks(leaveEmptyPage);
		if (CinemaPolicy.isDeadEnd(stage, fragment, playbackState())) {
			handler.postDelayed(leaveEmptyPage, EMPTY_PAGE);
		}
		if (!fillPending && wantsFullScreen()) {
			fillPending = true;
			handler.postDelayed(fillScreen, FILL_AFTER);
		}
		handler.removeCallbacks(tick);
		if (keysShown) tick();
	}

	/** The radio plays, or it was paused and can go on. */
	private boolean isListening() {
		PlayableItem current = activity.getCurrentPlayable();
		return (current != null) && !current.isVideo();
	}

	/** On the car screen a playing video is always the full picture, never a part of its page. */
	private boolean wantsFullScreen() {
		return (stage == Stage.BROWSE) && !inputActive && (page() != null) &&
				activity.getMediaServiceBinder().isPlaying();
	}

	private void fillScreen() {
		fillPending = false;
		if (activity.getAppActivity().isDestroyed() || !wantsFullScreen()) return;
		if (page().fillCinemaScreen()) return;
		fillPending = true;
		handler.postDelayed(fillScreen, 2 * FILL_AFTER);
	}

	private int playbackState() {
		return activity.getMediaSessionCallback().getPlaybackState().getState();
	}

	private void leaveEmptyPage() {
		int st = playbackState();
		if (!CinemaPolicy.isDeadEnd(stage, activity.getActiveFragmentId(), st)) return;
		boolean idle = (st == PlaybackStateCompat.STATE_NONE) || (st == PlaybackStateCompat.STATE_ERROR) ||
				(st == PlaybackStateCompat.STATE_STOPPED) || (st == PlaybackStateCompat.STATE_PAUSED);
		// A radio station has no picture of its own: it goes on under the idle screen.
		PlayableItem current = activity.getCurrentPlayable();
		if (idle || ((current != null) && !current.isVideo())) activity.showDashboard();
		else handler.postDelayed(leaveEmptyPage, EMPTY_PAGE);
	}

	/** Room for the keys: docked under a page, raised picture over a site's own controls. */
	private void place() {
		if (activity.getAppActivity().isDestroyed()) return;
		int height = bar.getHeight() + 2 * dp(10);
		road.setRaised((bar.getVisibility() == VISIBLE) ? height : 0);
		LayoutParams p = (LayoutParams) menu.getLayoutParams();
		int width = dp(CinemaPolicy.menuWidthDp(Math.round(
				getWidth() / getResources().getDisplayMetrics().density)));
		if ((p.bottomMargin != height) || (p.width != width)) {
			p.setMargins(dp(SIDE), dp(12), 0, height);
			p.width = width;
			menu.setLayoutParams(p);
		}
		View frame = activity.getAppActivity().findViewById(R.id.frame_layout);
		int inset = (CinemaPolicy.isPage(stage) && !inputActive) ? height : 0;
		// Dark behind the docked keys, also by day.
		if ((frame != null) && !((frame.getBackground() instanceof ColorDrawable c) && (c.getColor() == DARK))) {
			frame.setBackgroundColor(DARK);
		}
		if ((frame != null) && (frame.getPaddingBottom() != inset)) {
			frame.setPadding(frame.getPaddingLeft(), frame.getPaddingTop(), frame.getPaddingRight(), inset);
		}
		View body = activity.getBody();
		boolean lift = CinemaPolicy.liftsPicture(stage, activity.getActiveFragmentId(),
				bar.getVisibility() == VISIBLE) && !covered;
		if (body != null) body.setTranslationY(lift ? -height : 0);
	}

	@Override
	protected void onSizeChanged(int w, int h, int oldw, int oldh) {
		super.onSizeChanged(w, h, oldw, oldh);
		post(this::update);
	}

	private static void fade(View view, boolean show) {
		int wanted = show ? VISIBLE : GONE;
		if (view.getVisibility() == wanted) return;
		view.setVisibility(wanted);
		if (show) {
			view.setAlpha(0F);
			view.animate().alpha(1F).setDuration(140L).start();
		}
	}

	/** Refreshes the position while the keys are visible. */
	private void tick() {
		handler.removeCallbacks(tick);
		FermataServiceUiBinder b = activity.getMediaServiceBinder();
		boolean known = (activity.getCurrentPlayable() != null) ||
				(activity.getMediaSessionCallback().getControlOnlyPresentation() != null);
		setVisible(keys.play, known && ((stage != Stage.HOME) || b.isPlaying() || isListening()));
		int icon = b.isPlaying() ? R.drawable.pause : R.drawable.play;
		if (!Integer.valueOf(icon).equals(keys.play.getTag())) {
			keys.play.setTag(icon);
			keys.play.setImageResource(icon);
			keys.play.setContentDescription(activity.getContext().getString(
					b.isPlaying() ? R.string.pause : R.string.play));
		}
		PlaybackTimelineSnapshot t = b.getPlaybackTimelineSnapshot();
		boolean seekable = (t != null) && (stage == Stage.WATCH) &&
				(t.mode() == PlaybackTimelinePolicy.Mode.SEEKABLE) && (t.durationMillis() > 0);
		setVisible(seekRow, seekable);
		if (seekable && !seeking) {
			seek.setMax((int) (t.durationMillis() / 1000));
			seek.setProgress((int) (t.positionMillis() / 1000));
			position.setText(CinemaPolicy.time(t.positionMillis()));
			length.setText(CinemaPolicy.time(t.durationMillis()));
		}
		if ((stage == Stage.WATCH) && (bar.getVisibility() == VISIBLE)) handler.postDelayed(tick, TICK);
	}

	private static void setVisible(View view, boolean visible) {
		int wanted = visible ? VISIBLE : GONE;
		if (view.getVisibility() != wanted) view.setVisibility(wanted);
	}

	/** Touches outside the keys and the list belong to the picture; they also call the keys. */
	@Override
	public boolean dispatchTouchEvent(MotionEvent e) {
		if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
			touchedAt = SystemClock.elapsedRealtime();
			if (hit(note, e) || hit(mic, e)) return super.dispatchTouchEvent(e);
			// The covers take their own touches; everything else here belongs to the picture below.
			if (!places && hit(music, e)) return super.dispatchTouchEvent(e);
			if (!hit(bar, e) && !hit(menu, e)) {
				if (places && (stage == Stage.BROWSE)) {
					places = false;
					update();
					return true;
				}
				if (CinemaPolicy.mayHide(stage, covered)) {
					if (shown) {
						hideControls();
					} else {
						// Nothing plays: the next thing is to choose something.
						if ((stage == Stage.HOME) && !isListening()) menuWanted = true;
						showControls(idle());
					}
				}
				// Neither the plain list behind the curtain nor the page under the road is pressed by accident.
				return isCurtainDown() || (stage == Stage.LISTEN);
			}
			hideLater(idle());
		}
		return super.dispatchTouchEvent(e);
	}

	/** The app's plain list pages are only passed on the way to a video: they stay dark. */
	private void drawCurtain() {
		View frame = activity.getAppActivity().findViewById(R.id.frame_layout);
		if (frame == null) return;
		float alpha = CinemaPolicy.isLibraryPage(activity.getActiveFragmentId()) ? 0F : 1F;
		if (frame.getAlpha() != alpha) frame.setAlpha(alpha);
	}

	private boolean isCurtainDown() {
		return (stage == Stage.BROWSE) &&
				CinemaPolicy.isLibraryPage(activity.getActiveFragmentId());
	}

	private static boolean hit(View view, MotionEvent e) {
		return (view.getVisibility() == VISIBLE) && (e.getX() >= view.getLeft()) &&
				(e.getX() < view.getRight()) && (e.getY() >= view.getTop()) &&
				(e.getY() < view.getBottom());
	}

	@Override
	public void onActivityEvent(MainActivityDelegate a, long e) {
		if (handleActivityDestroyEvent(a, e)) {
			handler.removeCallbacksAndMessages(null);
			menu.clear();
			PageMusic.setScreen(null);
			road.destroy();
			a.getMediaServiceBinder().removeBroadcastListener(this);
			return;
		}
		if (e == FRAGMENT_CHANGED) drawCurtain();
		// Events arrive in the middle of a change; look at the result of it.
		handler.removeCallbacks(updateSoon);
		handler.post(updateSoon);
	}

	private final Runnable updateSoon = this::update;

	@Override
	public void onPlayableChanged(PlayableItem oldItem, PlayableItem newItem) {
		menu.refreshPlaying();
		onPlaybackStateChanged(null);
	}

	@Override
	public void onPlaybackStateChanged(@Nullable PlaybackStateCompat state) {
		handler.removeCallbacks(updateSoon);
		handler.post(updateSoon);
	}

	@Override
	public void onPlaybackError(String message) {
		// Another channel is one touch away when this one does not answer.
		if (stage != Stage.BROWSE) {
			menuWanted = !covered;
			showControls(HIDE_IDLE * 2);
		}
	}

	private int dp(int value) {
		return Math.round(value * getResources().getDisplayMetrics().density);
	}
}
