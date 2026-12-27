package me.aap.fermata.addon.web.yt;

import static android.view.View.GONE;
import static android.view.View.VISIBLE;
import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.ColorUtils;
import androidx.annotation.StringRes;
import androidx.appcompat.content.res.AppCompatResources;

import org.json.JSONArray;
import org.json.JSONException;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import me.aap.fermata.addon.web.FermataChromeClient;
import me.aap.fermata.addon.web.R;
import me.aap.fermata.ui.activity.BorealTheme;
import me.aap.fermata.ui.activity.MainActivityDelegate;
import me.aap.utils.log.Log;

/**
 * The car friendly controls around the YouTube page: a rail of large buttons and full size pages
 * for search, the videos of the page, the queue and playback settings. It lives inside the YouTube
 * fragment, so the driving speed cover hides it together with the page.
 */
final class BorealYtScreen implements ViewTreeObserver.OnGlobalLayoutListener {
	private static final int GOLD = 0xFFF0C06A;

	private final YoutubeFragment fragment;
	private final MainActivityDelegate activity;
	private final Context ctx;
	/** Buttons, the rail and fields, and the page behind them, in the colours of the theme. */
	private final int key;
	private final int deep;
	private final int surface;
	private final LinearLayout root;
	private final LinearLayout rail;
	private final View stage;
	private final View videoView;
	private final ScrollView panel;
	private final LinearLayout content;
	private final Map<String, ImageView> thumbViews = new HashMap<>();
	private int orientation = -1;
	/** Grows with every page, so that late page script answers are ignored. */
	private int page;

	@Nullable
	static BorealYtScreen attach(YoutubeFragment fragment, MainActivityDelegate activity) {
		View view = fragment.getView();
		if (view == null) return null;
		LinearLayout root = view.findViewById(R.id.borealYtRoot);
		if (root == null) return null;
		BorealYtScreen screen = new BorealYtScreen(fragment, activity, root);
		root.getViewTreeObserver().addOnGlobalLayoutListener(screen);
		return screen;
	}

	private BorealYtScreen(YoutubeFragment fragment, MainActivityDelegate activity,
			LinearLayout root) {
		this.fragment = fragment;
		this.activity = activity;
		this.root = root;
		ctx = root.getContext();
		BorealTheme theme = BorealTheme.current(activity.getRuntimeHostMode().usesAutomotivePresentation());
		key = theme.button;
		surface = theme.carPanel;
		deep = ColorUtils.blendARGB(surface, key, .5F);
		rail = root.findViewById(R.id.borealYtBar);
		stage = root.findViewById(R.id.borealYtStage);
		videoView = root.findViewById(R.id.ytVideoView);
		panel = root.findViewById(R.id.borealYtPanel);
		panel.setBackgroundColor(surface);
		content = new LinearLayout(ctx);
		content.setOrientation(LinearLayout.VERTICAL);
		content.setPadding(dp(16), dp(12), dp(16), dp(24));
		panel.addView(content, new ScrollView.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
		rail.setBackgroundColor(deep);
		railButton(me.aap.fermata.R.drawable.home, R.string.boreal_yt_home,
				() -> open(BorealYtText.HOME_URL));
		railButton(me.aap.fermata.R.drawable.search, R.string.boreal_yt_search, this::showSearch);
		railButton(me.aap.fermata.R.drawable.view_list, R.string.boreal_yt_videos, this::showVideos);
		railButton(me.aap.fermata.R.drawable.playlist, R.string.boreal_yt_queue, this::showQueue);
		railButton(me.aap.fermata.R.drawable.playback_settings, R.string.boreal_yt_playback,
				this::showPlayback);
	}

	void detach() {
		close();
		root.getViewTreeObserver().removeOnGlobalLayoutListener(this);
	}

	boolean isOpen() {
		return panel.getVisibility() == VISIBLE;
	}

	/** @return true when a page was open */
	boolean close() {
		if (panel.getVisibility() != VISIBLE) return false;
		page++;
		panel.setVisibility(GONE);
		content.removeAllViews();
		forgetThumbnails();
		return true;
	}

	@Override
	public void onGlobalLayout() {
		int width = root.getWidth();
		int height = root.getHeight();
		if ((width == 0) || (height == 0)) return;
		int wanted = (width >= height) ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL;
		if (wanted != orientation) {
			orientation = wanted;
			root.post(() -> arrange(wanted));
		}
		YoutubeWebView web = fragment.getWebView();
		FermataChromeClient chrome = (web == null) ? null : web.getWebChromeClient();
		boolean video = (videoView.getVisibility() == VISIBLE) || activity.isVideoMode() ||
				((chrome != null) && chrome.isFullScreen());
		int visibility = video ? GONE : VISIBLE;
		if (rail.getVisibility() != visibility) rail.setVisibility(visibility);
		if (video) close();
	}

	private void arrange(int wanted) {
		boolean side = wanted == LinearLayout.HORIZONTAL;
		root.setOrientation(wanted);
		stage.setLayoutParams(side ? new LinearLayout.LayoutParams(0, MATCH_PARENT, 1f) :
				new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f));
		rail.setOrientation(side ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
		rail.setLayoutParams(side ? new LinearLayout.LayoutParams(dp(104), MATCH_PARENT) :
				new LinearLayout.LayoutParams(MATCH_PARENT, dp(76)));
		for (int i = 0; i < rail.getChildCount(); i++) {
			LinearLayout.LayoutParams p = side ? new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f) :
					new LinearLayout.LayoutParams(0, MATCH_PARENT, 1f);
			p.setMargins(dp(3), dp(3), dp(3), dp(3));
			rail.getChildAt(i).setLayoutParams(p);
		}
	}

	private void showSearch() {
		begin(R.string.boreal_yt_search);
		EditText input = activity.createEditText(ctx);
		input.setSingleLine(true);
		input.setInputType(InputType.TYPE_CLASS_TEXT);
		input.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
		input.setHint(R.string.boreal_yt_search_hint);
		input.setTextColor(0xFFFFFFFF);
		input.setHintTextColor(0xFFB9CFC4);
		input.setTextSize(22);
		input.setPadding(dp(16), 0, dp(16), 0);
		input.setBackground(background(deep));
		input.setOnEditorActionListener((v, action, event) -> {
			search(input.getText().toString());
			return true;
		});
		add(input);
		button(R.string.boreal_yt_search_go, () -> search(input.getText().toString()));
		button(R.string.boreal_yt_search_voice, () -> activity.startSpeechRecognizer(null, true)
				.main().onSuccess(q -> {
					if ((q != null) && !q.isEmpty()) search(q.get(0));
				}));
		List<String> recent = BorealYtText.searches(controller().searches());
		if (!recent.isEmpty()) heading(R.string.boreal_yt_recent);
		for (String q : recent) button(q, () -> search(q));
		heading(R.string.boreal_yt_browse);
		button(R.string.boreal_yt_subscriptions,
				() -> open(BorealYtText.HOME_URL + "feed/subscriptions"));
		button(R.string.boreal_yt_library, () -> open(BorealYtText.HOME_URL + "feed/library"));
		button(R.string.boreal_yt_history, () -> open(BorealYtText.HOME_URL + "feed/history"));
		topic(R.string.boreal_yt_music);
		topic(R.string.boreal_yt_news);
		topic(R.string.boreal_yt_podcasts);
		topic(R.string.boreal_yt_kids);
	}

	private void topic(@StringRes int name) {
		button(name, () -> open(BorealYtText.searchUrl(ctx.getString(name))));
	}

	private void search(@Nullable String query) {
		if ((query == null) || query.isBlank() || (fragment.getWebView() == null)) return;
		controller().rememberSearch(query);
		open(BorealYtText.searchUrl(query));
	}

	private void open(String url) {
		close();
		fragment.loadUrl(url);
	}

	/** The videos linked on the open page as large rows, each playable or queueable. */
	private void showVideos() {
		YoutubeWebView web = fragment.getWebView();
		if (web == null) return;
		begin(R.string.boreal_yt_videos);
		int shown = page;
		web.evaluateJavascript(BorealYtScripts.PAGE_VIDEOS, result -> {
			if (shown != page) return;
			int count = 0;
			JSONArray wanted = new JSONArray();
			try {
				JSONArray videos = new JSONArray(result);
				for (int i = 0; i < videos.length(); i++) {
					JSONArray video = videos.getJSONArray(i);
					String id = video.getString(0);
					if (!BorealYtText.isVideoId(id)) continue;
					String title = BorealYtText.cleanTitle(video.getString(1), id);
					row(id, title, () -> open(BorealYtText.watchUrl(id)),
							ctx.getString(R.string.boreal_yt_add), () -> controller().enqueue(id, title));
					wanted.put(new JSONArray().put(id).put(video.optString(2, "")));
					count++;
				}
			} catch (JSONException | RuntimeException ex) {
				Log.d(ex, "Unexpected video list result");
			}
			if (count == 0) note(R.string.boreal_yt_no_videos);
			else listenForThumbnails(shown, wanted);
		});
	}

	/** Shows thumbnails the page reads for the rows on this page, as they arrive. */
	private void listenForThumbnails(int shown, JSONArray wanted) {
		BorealYtController c = controller();
		c.setThumbListener(id -> {
			ImageView view = thumbViews.get(id);
			Bitmap bitmap = c.thumbnail(id);
			if ((shown == page) && (view != null) && (bitmap != null)) view.setImageBitmap(bitmap);
		});
		for (Map.Entry<String, ImageView> e : thumbViews.entrySet()) {
			Bitmap known = c.thumbnail(e.getKey());
			if (known != null) e.getValue().setImageBitmap(known);
		}
		c.requestThumbnails(wanted);
	}

	private void forgetThumbnails() {
		thumbViews.clear();
		YoutubeWebView web = fragment.getWebView();
		if (web != null) web.getBoreal().setThumbListener(null);
	}

	private void showQueue() {
		begin(R.string.boreal_yt_queue);
		BorealYtQueue queue = controller().queue();
		button(R.string.boreal_yt_add_current, () -> {
			controller().enqueueCurrent();
			int shown = page;
			root.postDelayed(() -> {
				if (shown == page) showQueue();
			}, 600L);
		});
		if (queue.isEmpty()) {
			note(R.string.boreal_yt_queue_empty);
			return;
		}
		int number = 0;
		JSONArray wanted = new JSONArray();
		for (BorealYtQueue.Entry e : queue.entries()) {
			row(e.videoId(), (++number) + ".  " + e.title(), () -> {
				close();
				controller().playQueued(e);
			}, ctx.getString(R.string.boreal_yt_remove), () -> {
				controller().remove(e.videoId());
				showQueue();
			});
			wanted.put(new JSONArray().put(e.videoId()).put(""));
		}
		listenForThumbnails(page, wanted);
		button(R.string.boreal_yt_clear_queue, () -> {
			controller().clearQueue();
			showQueue();
		});
	}

	private void showPlayback() {
		begin(R.string.boreal_yt_playback);
		BorealYtController c = controller();
		button(ctx.getString(c.autoNext() ? R.string.boreal_yt_auto_next_on :
				R.string.boreal_yt_auto_next_off), () -> {
			c.setAutoNext(!c.autoNext());
			showPlayback();
		});
		heading(R.string.boreal_yt_speed);
		LinearLayout speeds = new LinearLayout(ctx);
		for (float speed : BorealYtText.SPEEDS) {
			TextView b = text(BorealYtText.speedLabel(speed), speed == c.speed(), () -> {
				c.setSpeed(speed);
				showPlayback();
			});
			b.setGravity(Gravity.CENTER);
			b.setPadding(0, 0, 0, 0);
			LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(68), 1f);
			p.setMargins(dp(2), 0, dp(2), 0);
			speeds.addView(b, p);
		}
		add(speeds);
		if (c.playerApiUsable()) {
			button(R.string.boreal_yt_quality, this::showQuality);
			button(R.string.boreal_yt_subtitles, this::showCaptions);
		} else {
			note(R.string.boreal_yt_degraded);
		}
		button(R.string.boreal_yt_fullscreen, () -> {
			close();
			YoutubeWebView web = fragment.getWebView();
			if ((web == null) || !web.enterManualFullScreen()) c.toast(R.string.boreal_yt_no_video);
		});
		button(R.string.boreal_yt_reload, () -> {
			close();
			YoutubeWebView web = fragment.getWebView();
			if (web != null) web.reload();
		});
	}

	private void showQuality() {
		YoutubeWebView web = fragment.getWebView();
		if (web == null) return;
		begin(R.string.boreal_yt_quality);
		BorealYtController c = controller();
		if (c.currentVideo() == null) {
			note(R.string.boreal_yt_no_video);
			return;
		}
		String choice = c.qualityPreference();
		qualityChoice(R.string.boreal_yt_quality_auto, BorealYtQuality.AUTO, choice);
		qualityChoice(R.string.boreal_yt_quality_best, BorealYtQuality.BEST, choice);
		int shown = page;
		web.evaluateJavascript(BorealYtScripts.QUALITY_OFFER, result -> {
			if (shown != page) return;
			BorealYtQuality.Offer offer = BorealYtQuality.offer(result);
			if (offer.levels().isEmpty()) {
				note(R.string.boreal_yt_no_quality);
				return;
			}
			for (String level : offer.levels()) {
				add(text(BorealYtQuality.label(level), level.equals(choice), () -> {
					c.setQualityPreference(level);
					close();
				}));
			}
		});
	}

	private void qualityChoice(@StringRes int title, String value, String current) {
		add(text(ctx.getString(title), value.equals(current), () -> {
			controller().setQualityPreference(value);
			close();
		}));
	}

	private void showCaptions() {
		begin(R.string.boreal_yt_subtitles);
		BorealYtController c = controller();
		if (c.currentVideo() == null) {
			note(R.string.boreal_yt_no_video);
			return;
		}
		button(R.string.boreal_yt_subtitles_off, () -> {
			c.setCaption(null, null);
			close();
		});
		int shown = page;
		c.captions(result -> {
			if (shown != page) return;
			try {
				JSONArray tracks = new JSONArray(result);
				if (tracks.length() == 0) {
					note(R.string.boreal_yt_no_subtitles);
					return;
				}
				String own = ctx.getResources().getConfiguration().getLocales().get(0).getLanguage();
				boolean hasOwn = false;
				String first = null;
				for (int i = 0; i < tracks.length(); i++) {
					JSONArray t = tracks.getJSONArray(i);
					String code = t.getString(0);
					if (!BorealYtText.isLanguageCode(code)) continue;
					if (first == null) first = code;
					hasOwn |= code.equals(own);
					add(text(t.getString(1), "1".equals(t.getString(2)), () -> {
						c.setCaption(code, null);
						close();
					}));
				}
				if (!hasOwn && (first != null)) {
					String source = first;
					button(R.string.boreal_yt_subtitles_translate, () -> {
						c.setCaption(source, own);
						close();
					});
				}
			} catch (JSONException ex) {
				Log.d(ex, "Unexpected caption list result");
				note(R.string.boreal_yt_no_subtitles);
			}
		});
	}

	private BorealYtController controller() {
		YoutubeWebView web = fragment.getWebView();
		if (web == null) throw new IllegalStateException("No YouTube view");
		return web.getBoreal();
	}

	private void begin(@StringRes int title) {
		if (fragment.getWebView() == null) return;
		page++;
		content.removeAllViews();
		forgetThumbnails();
		panel.setVisibility(VISIBLE);
		panel.scrollTo(0, 0);
		TextView back = button(ctx.getString(R.string.boreal_yt_close, ctx.getString(title)),
				this::close);
		back.requestFocus();
	}

	private void heading(@StringRes int title) {
		TextView t = label(ctx.getString(title), 18);
		t.setTextColor(GOLD);
		t.setPadding(0, dp(12), 0, dp(4));
		add(t);
	}

	private void note(@StringRes int message) {
		TextView t = label(ctx.getString(message), 20);
		t.setPadding(dp(8), dp(16), dp(8), dp(16));
		add(t);
	}

	private TextView label(CharSequence value, int size) {
		TextView t = new TextView(ctx);
		t.setText(value);
		t.setTextSize(size);
		t.setTextColor(0xFFFFFFFF);
		return t;
	}

	private TextView button(@StringRes int title, Runnable action) {
		return button(ctx.getString(title), action);
	}

	private TextView button(CharSequence title, Runnable action) {
		TextView t = text(title, false, action);
		add(t);
		return t;
	}

	private TextView text(CharSequence title, boolean selected, Runnable action) {
		TextView t = label(selected ? "✓  " + title : title, 20);
		t.setGravity(Gravity.CENTER_VERTICAL);
		t.setMinHeight(dp(68));
		t.setMaxLines(2);
		t.setPadding(dp(18), dp(8), dp(18), dp(8));
		t.setSelected(selected);
		clickable(t, selected ? ColorUtils.blendARGB(key, 0xFFFFFFFF, .1F) : key, action);
		return t;
	}

	private void row(@Nullable String videoId, CharSequence title, Runnable play, CharSequence side,
			Runnable sideAction) {
		LinearLayout row = new LinearLayout(ctx);
		row.setGravity(Gravity.CENTER_VERTICAL);
		if (videoId != null) {
			ImageView thumb = new ImageView(ctx);
			thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
			thumb.setBackground(shape(deep));
			thumb.setClipToOutline(true);
			Bitmap known = controller().thumbnail(videoId);
			if (known != null) thumb.setImageBitmap(known);
			thumbViews.put(videoId, thumb);
			LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(dp(128), dp(72));
			tp.setMarginEnd(dp(8));
			row.addView(thumb, tp);
		}
		row.addView(text(title, false, play), new LinearLayout.LayoutParams(0, dp(72), 1f));
		TextView button = text(side, false, sideAction);
		button.setGravity(Gravity.CENTER);
		LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(120), dp(72));
		p.setMarginStart(dp(8));
		row.addView(button, p);
		add(row);
	}

	private void add(View view) {
		LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MATCH_PARENT,
				(view instanceof EditText) ? dp(68) : WRAP_CONTENT);
		p.setMargins(0, dp(4), 0, dp(4));
		content.addView(view, p);
	}

	private void railButton(@DrawableRes int icon, @StringRes int title, Runnable action) {
		TextView t = label(ctx.getString(title), 14);
		t.setGravity(Gravity.CENTER);
		t.setMaxLines(1);
		t.setMinHeight(dp(56));
		Drawable d = AppCompatResources.getDrawable(ctx, icon);
		if (d != null) {
			d = d.mutate();
			d.setTint(0xFFFFFFFF);
			d.setBounds(0, 0, dp(28), dp(28));
			t.setCompoundDrawables(null, d, null, null);
		}
		t.setPadding(dp(2), dp(6), dp(2), dp(2));
		clickable(t, key, action);
		rail.addView(t, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f));
	}

	private void clickable(View view, int color, Runnable action) {
		view.setClickable(true);
		view.setFocusable(true);
		view.setBackground(new RippleDrawable(ColorStateList.valueOf(0x55FFFFFF),
				background(color), null));
		view.setOnClickListener(v -> {
			if (fragment.getWebView() != null) action.run();
		});
	}

	/** Gold ring on focus, so that a rotary controller shows where it is. */
	@NonNull
	private Drawable background(int color) {
		StateListDrawable states = new StateListDrawable();
		GradientDrawable focused = shape(color);
		focused.setStroke(dp(3), GOLD);
		states.addState(new int[]{android.R.attr.state_focused}, focused);
		states.addState(new int[0], shape(color));
		return states;
	}

	private GradientDrawable shape(int color) {
		GradientDrawable d = new GradientDrawable();
		d.setColor(color);
		d.setCornerRadius(dp(14));
		return d;
	}

	private int dp(int value) {
		return Math.round(value * ctx.getResources().getDisplayMetrics().density);
	}
}
