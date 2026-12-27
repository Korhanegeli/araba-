package me.aap.fermata.ui.fragment;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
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

import java.util.EnumMap;
import java.util.Map;

import me.aap.fermata.R;
import me.aap.fermata.media.lib.MediaLib.PlayableItem;
import me.aap.fermata.media.service.FermataServiceUiBinder;
import me.aap.fermata.media.service.PlaybackTimelineSnapshot;
import me.aap.fermata.setup.SetupGuideActivity;
import me.aap.fermata.ui.activity.BorealTheme;
import me.aap.fermata.ui.activity.MainActivityDelegate;
import me.aap.fermata.ui.activity.MainActivityListener;
import me.aap.fermata.ui.fragment.CinemaPolicy.Source;
import me.aap.fermata.ui.fragment.CinemaPolicy.Stage;
import me.aap.fermata.ui.policy.PlaybackTimelinePolicy;
import me.aap.fermata.ui.road.RoadView;
import me.aap.fermata.ui.view.BodyLayout;

/**
 * The whole car interface: a full screen picture, a video or the moving road, with small keys along
 * the bottom and a list on the left. Both step aside and come back on touch. The road is the only
 * picture of its own; the driving cover in {@code drive/} keeps deciding whether a video may be seen.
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
	private static final long TICK = 1000L;
	/** A list page without a player goes back to the picture, for example after a dead channel. */
	private static final long EMPTY_PAGE = 2500L;
	/** A YouTube video that plays inside its page takes the whole screen after this pause. */
	private static final long FILL_AFTER = 1200L;
	/** A wait shorter than this is not worth a sign. */
	private static final long WAIT_SIGN_AFTER = 700L;
	/** Above the page, below menus; above the driving cover only while that is up. */
	private static final int Z = 6;
	private static final int Z_COVERED = 210;

	private final MainActivityDelegate activity;
	private final Handler handler = new Handler(Looper.getMainLooper());
	private int accent;
	private final LinearLayout bar;
	private final View seekRow;
	private final TextView position;
	private final TextView length;
	private final SeekBar seek;
	private final ImageView play;
	private final ImageView back;
	private final CinemaMenu menu;
	private final ProgressBar waiting;
	private final RoadView road;
	private final Map<Source, LinearLayout> keys = new EnumMap<>(Source.class);
	private final Runnable hide = this::hideControls;
	private final Runnable tick = this::tick;
	private final Runnable leaveEmptyPage = this::leaveEmptyPage;
	private final Runnable fillScreen = this::fillScreen;
	private final Runnable showWaiting = this::showWaiting;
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
		root.setBackgroundColor(0xFF050F0C);
		root.addView(overlay, p);
		if (activity.isCarActivityNotMirror()) {
			SetupGuideActivity.rememberCarOpened(activity.getContext());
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

		LinearLayout row = new LinearLayout(ctx);
		row.setGravity(Gravity.CENTER);
		back = new ImageView(ctx);
		back.setId(R.id.cinema_back_key);
		back.setImageResource(R.drawable.boreal_ic_chevron);
		back.setRotation(180);
		back.setImageTintList(ColorStateList.valueOf(0xFFF4F8F6));
		back.setContentDescription(activity.getContext().getString(R.string.cinema_back));
		back.setBackground(CinemaMenu.keyBackground(ctx, 0, 20));
		back.setPadding(dp(14), dp(14), dp(14), dp(14));
		back.setFocusable(true);
		back.setOnClickListener(v -> activity.onBackPressed());
		row.addView(back, new LinearLayout.LayoutParams(dp(52), dp(52)));
		key(row, Source.TV, activity.getContext().getString(R.string.addon_name_tv),
				R.drawable.boreal_ic_tv, null);
		key(row, Source.RADIO, activity.getContext().getString(R.string.addon_name_radio),
				R.drawable.boreal_ic_radio, null).setId(R.id.cinema_radio_key);
		key(row, Source.YOUTUBE, "YouTube", R.drawable.boreal_ic_youtube,
				HomeLaunchers.YOUTUBE_PACKAGE);
		key(row, Source.NETFLIX, service(Source.NETFLIX).name, R.drawable.boreal_ic_film,
				service(Source.NETFLIX).packageName);
		key(row, Source.PRIME, service(Source.PRIME).name, R.drawable.boreal_ic_film,
				service(Source.PRIME).packageName);
		play = new ImageView(ctx);
		play.setImageTintList(ColorStateList.valueOf(0xFF07130E));
		play.setBackground(CinemaMenu.keyBackground(ctx, 0xFFF4F8F6, 26));
		play.setPadding(dp(12), dp(12), dp(12), dp(12));
		play.setFocusable(true);
		play.setOnClickListener(v -> {
			activity.getMediaServiceBinder().onPlayPauseButtonClick();
			hideLater(HIDE_IDLE);
		});
		LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(dp(52), dp(52));
		pp.setMarginStart(dp(6));
		row.addView(play, pp);
		bar.addView(row, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(52)));
		LayoutParams bp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT,
				Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
		bp.bottomMargin = dp(10);
		addView(bar, bp);
		bar.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
			if ((b - t) != (ob - ot)) post(this::place);
		});

		activity.addBroadcastListener(this,
				ACTIVITY_DESTROY | FRAGMENT_CHANGED | FRAGMENT_CONTENT_CHANGED | MODE_CHANGED);
		activity.getMediaServiceBinder().addBroadcastListener(this);
		post(this::update);
		hideLater(HIDE_HOME);
	}

	/** Another theme was chosen on the phone: only the colours change, whatever plays goes on. */
	public void onThemeChanged() {
		accent = BorealTheme.current(true).carAccent;
		bar.setBackground(CinemaMenu.panel(getContext(), 24));
		bar.setPadding(dp(6), dp(6), dp(6), dp(6));
		seek.setProgressTintList(ColorStateList.valueOf(accent));
		seek.setThumbTintList(ColorStateList.valueOf(accent));
		menu.setAccent(accent);
		update();
	}

	/** The moving road, for whoever shows it. */
	public RoadView road() {
		return road;
	}

	private LinearLayout key(LinearLayout row, Source s, CharSequence label, int icon,
			@Nullable String brand) {
		LinearLayout key = button(row, label, icon, () -> select(s));
		keys.put(s, key);
		// The official app's own icon, when the app is on the phone.
		ImageView image = (ImageView) key.getChildAt(0);
		AppIcons.show(image, brand, () -> image.setImageTintList(null));
		return key;
	}

	private LinearLayout button(LinearLayout row, CharSequence label, int icon, Runnable action) {
		Context ctx = getContext();
		LinearLayout key = new LinearLayout(ctx);
		key.setGravity(Gravity.CENTER);
		key.setPadding(dp(14), 0, dp(14), 0);
		key.setFocusable(true);
		key.setContentDescription(label);
		ImageView image = new ImageView(ctx);
		image.setImageResource(icon);
		image.setImageTintList(ColorStateList.valueOf(0xFFF4F8F6));
		key.addView(image, new LinearLayout.LayoutParams(dp(24), dp(24)));
		TextView text = CinemaMenu.text(ctx, 16, Typeface.NORMAL);
		text.setText(label);
		text.setPadding(dp(9), 0, 0, 0);
		key.addView(text);
		key.setOnClickListener(v -> action.run());
		LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT,
				LayoutParams.MATCH_PARENT);
		p.setMarginEnd(dp(2));
		row.addView(key, p);
		return key;
	}

	private static StreamingServices.Service service(Source s) {
		return StreamingServices.ALL.get((s == Source.PRIME) ? 1 : 0);
	}

	/** A key was pressed: lists open over the picture, pages take the screen. */
	private void select(Source s) {
		int fragment = activity.getActiveFragmentId();
		if (s.isLibrary()) {
			home = s;
			boolean same = menu.isShown() && (menu.source() == s);
			menuWanted = !same;
			listAsked = covered || (stage == Stage.BROWSE);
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
			// The same key again leaves the full screen for the page.
			if (stage == Stage.WATCH) activity.onBackPressed();
		} else {
			web = s;
			open(() -> StreamingServices.open(activity, service(s)));
		}
		update();
		hideLater(idle());
	}

	private void open(Runnable page) {
		pause();
		menuWanted = false;
		activity.setActiveNavItemId(R.id.dashboard_fragment);
		page.run();
	}

	private void pause() {
		if (activity.getMediaServiceBinder().isPlaying()) activity.getMediaServiceBinder().pause();
	}

	@Nullable
	private CinemaPage page() {
		return (activity.getActiveFragment() instanceof CinemaPage p) ? p : null;
	}

	@Override
	public void onItemChosen(PlayableItem item) {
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
		return (menuWanted && (stage != Stage.BROWSE)) ? HIDE_LIST : HIDE_IDLE;
	}

	private void hideControls() {
		handler.removeCallbacks(hide);
		if (!CinemaPolicy.mayHide(stage, covered) || seeking) return;
		if (isPreparing()) {
			hideLater(HIDE_AFTER_START);
			return;
		}
		shown = false;
		menuWanted = false;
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
		if (fragment != R.id.web_browser_fragment) pageFilm = false;
		Stage now = CinemaPolicy.stage(activity.isVideoMode(), pageFilm, fragment);
		if (now != stage) {
			Stage before = stage;
			stage = now;
			if (now == Stage.WATCH) {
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
		boolean keysShown = (shown || !CinemaPolicy.mayHide(stage, covered)) && !inputActive;
		Source open = (stage == Stage.HOME) || (menu.source() == null) ? home : menu.source();
		boolean menuShown = keysShown && menuWanted &&
				CinemaPolicy.mayShowMenu(stage, covered, open);
		if (menuShown && (menu.source() != open)) menu.showLibrary(open);
		fade(menu, menuShown);
		fade(bar, keysShown);
		mark(menuShown ? menu.source() : (stage == Stage.HOME) ? (isListening() ? Source.RADIO : null) :
				CinemaPolicy.sourceOf(fragment, web));
		setVisible(back, stage != Stage.HOME);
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

	private void mark(@Nullable Source selected) {
		int width = Math.round(getWidth() / getResources().getDisplayMetrics().density);
		if (width == 0) width = getResources().getConfiguration().screenWidthDp;
		for (Map.Entry<Source, LinearLayout> e : keys.entrySet()) {
			boolean on = e.getKey() == selected;
			paint(e.getValue(), on, CinemaPolicy.showsLabel(width, on));
		}
	}

	private void paint(LinearLayout key, boolean on, boolean label) {
		key.setSelected(on);
		key.setBackground(CinemaMenu.keyBackground(getContext(), on ? accent : 0, 20));
		int color = on ? CinemaPolicy.textOn(accent) : 0xFFF4F8F6;
		ImageView icon = (ImageView) key.getChildAt(0);
		TextView text = (TextView) key.getChildAt(1);
		// A brand icon has no tint and keeps its colours; ours follow the key.
		if (icon.getImageTintList() != null) icon.setImageTintList(ColorStateList.valueOf(color));
		text.setTextColor(color);
		setVisible(text, label);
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
			p.setMargins(dp(12), dp(12), 0, height);
			p.width = width;
			menu.setLayoutParams(p);
		}
		View frame = activity.getAppActivity().findViewById(R.id.frame_layout);
		int inset = ((stage == Stage.BROWSE) && !inputActive) ? height : 0;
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
		setVisible(play, known && ((stage != Stage.HOME) || b.isPlaying() || isListening()));
		int icon = b.isPlaying() ? R.drawable.pause : R.drawable.play;
		if (!Integer.valueOf(icon).equals(play.getTag())) {
			play.setTag(icon);
			play.setImageResource(icon);
			play.setContentDescription(activity.getContext().getString(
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
			if (!hit(bar, e) && !hit(menu, e)) {
				if (CinemaPolicy.mayHide(stage, covered)) {
					if (shown) {
						hideControls();
					} else {
						// Nothing plays: the next thing is to choose something.
						if ((stage == Stage.HOME) && !isListening()) menuWanted = true;
						showControls(idle());
					}
				}
				// The plain list behind the curtain must not be pressed by accident.
				return isCurtainDown();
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
