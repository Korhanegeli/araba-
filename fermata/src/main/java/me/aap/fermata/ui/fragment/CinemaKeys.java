package me.aap.fermata.ui.fragment;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;

import me.aap.fermata.R;
import me.aap.fermata.ui.fragment.CinemaPolicy.Labels;
import me.aap.fermata.ui.fragment.CinemaPolicy.Source;

/** The row of keys along the bottom of the car screen: what can be opened, the microphone, playback. */
@SuppressLint("ViewConstructor")
final class CinemaKeys extends HorizontalScrollView {
	private static final int KEY = 52;
	private final LinearLayout row;
	private final Map<Source, LinearLayout> keys = new EnumMap<>(Source.class);
	final ImageView back;
	final ImageView play;
	private int accent;
	@Nullable private Source selected;
	private Labels labels = Labels.ALL;

	CinemaKeys(Context ctx, Context words, int accent, Consumer<Source> select, Runnable onBack,
			Runnable onVoice, Runnable onPlay) {
		super(ctx);
		this.accent = accent;
		setHorizontalScrollBarEnabled(false);
		setOverScrollMode(OVER_SCROLL_NEVER);
		setFillViewport(true);
		row = new LinearLayout(ctx);
		row.setGravity(Gravity.CENTER);
		addView(row, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT));
		back = round(R.drawable.boreal_ic_chevron, words.getString(R.string.cinema_back), 0, onBack);
		back.setId(R.id.cinema_back_key);
		back.setRotation(180);
		key(Source.TV, words.getString(R.string.addon_name_tv), R.drawable.boreal_ic_tv, null, select);
		key(Source.RADIO, words.getString(R.string.addon_name_radio), R.drawable.boreal_ic_radio, null,
				select).setId(R.id.cinema_radio_key);
		key(Source.YOUTUBE, "YouTube", R.drawable.boreal_ic_youtube, HomeLaunchers.YOUTUBE_PACKAGE, select);
		page(Source.MUSIC, words.getString(R.string.cinema_music), R.drawable.boreal_ic_music, select)
				.setId(R.id.cinema_music_key);
		page(Source.NETFLIX, null, R.drawable.boreal_ic_film, select);
		page(Source.PRIME, null, R.drawable.boreal_ic_film, select);
		page(Source.TVPLUS, null, R.drawable.boreal_ic_tv, select);
		page(Source.BEIN, "beIN", R.drawable.boreal_ic_film, select);
		key(Source.MAP, words.getString(R.string.cinema_map), R.drawable.boreal_ic_route, null, select)
				.setId(R.id.cinema_map_key);
		round(R.drawable.boreal_ic_mic, words.getString(R.string.cinema_speak), 0, onVoice)
				.setId(R.id.cinema_voice_key);
		play = round(R.drawable.play, words.getString(R.string.play), 0xFFF4F8F6, onPlay);
		play.setImageTintList(ColorStateList.valueOf(0xFF07130E));
		play.setVisibility(GONE);
	}

	private LinearLayout page(Source s, @Nullable String label, int icon, Consumer<Source> select) {
		StreamingServices.Service service = StreamingServices.of(s);
		return key(s, (label == null) ? service.name : label, icon, service.packageName, select);
	}

	private LinearLayout key(Source s, CharSequence label, int icon, @Nullable String brand,
			Consumer<Source> select) {
		Context ctx = getContext();
		LinearLayout key = new LinearLayout(ctx);
		key.setGravity(Gravity.CENTER);
		key.setFocusable(true);
		key.setContentDescription(label);
		ImageView image = new ImageView(ctx);
		image.setImageResource(icon);
		image.setImageTintList(ColorStateList.valueOf(0xFFF4F8F6));
		key.addView(image, new LinearLayout.LayoutParams(dp(24), dp(24)));
		TextView text = CinemaMenu.text(ctx, 16, Typeface.NORMAL);
		text.setText(label);
		text.setPadding(dp(8), 0, 0, 0);
		key.addView(text);
		key.setOnClickListener(v -> select.accept(s));
		LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT,
				LayoutParams.MATCH_PARENT);
		p.setMarginEnd(dp(2));
		row.addView(key, p);
		keys.put(s, key);
		// The official app's own icon, when the app is on the phone.
		AppIcons.show(image, brand, () -> {
			image.setImageTintList(null);
			post(this::fit);
		});
		return key;
	}

	private ImageView round(int icon, CharSequence label, int fill, Runnable action) {
		ImageView view = new ImageView(getContext());
		view.setImageResource(icon);
		view.setImageTintList(ColorStateList.valueOf(0xFFF4F8F6));
		view.setBackground(CinemaMenu.keyBackground(getContext(), fill, KEY / 2));
		view.setPadding(dp(13), dp(13), dp(13), dp(13));
		view.setFocusable(true);
		view.setContentDescription(label);
		view.setOnClickListener(v -> action.run());
		LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(KEY), dp(KEY));
		p.setMarginEnd(dp(2));
		row.addView(view, p);
		return view;
	}

	void setAccent(int accent) {
		this.accent = accent;
		fit();
	}

	void select(@Nullable Source s) {
		selected = s;
		fit();
	}

	/** Words as long as there is room for them; the keys themselves are always all there. */
	void fit() {
		int all = 0;
		int some = 0;
		for (int i = 0; i < row.getChildCount(); i++) {
			View v = row.getChildAt(i);
			if (v.getVisibility() == GONE) continue;
			int gap = dp(2);
			if (v instanceof LinearLayout key) {
				View text = key.getChildAt(1);
				text.measure(MeasureSpec.UNSPECIFIED, MeasureSpec.UNSPECIFIED);
				int icon = dp(24 + 2 * 13) + gap;
				all += icon + text.getMeasuredWidth();
				some += icon + (needsWord(key) ? text.getMeasuredWidth() : 0);
			} else {
				all += dp(KEY) + gap;
				some += dp(KEY) + gap;
			}
		}
		int room = (getParent() instanceof View p) && (p.getParent() instanceof View screen) &&
				(screen.getWidth() > 0) ? screen.getWidth() - dp(2 * 6 + 2 * 10) :
				getResources().getDisplayMetrics().widthPixels - dp(2 * 6 + 2 * 10);
		labels = CinemaPolicy.labels(room, all, some);
		for (LinearLayout key : keys.values()) paint(key);
	}

	private boolean needsWord(LinearLayout key) {
		if ((selected != null) && (keys.get(selected) == key)) return true;
		// Films, series and matches would all look alike without the icon of their app.
		ImageView icon = (ImageView) key.getChildAt(0);
		return (icon.getImageTintList() != null) && ((key == keys.get(Source.NETFLIX)) ||
				(key == keys.get(Source.PRIME)) || (key == keys.get(Source.TVPLUS)) ||
				(key == keys.get(Source.BEIN)));
	}

	private void paint(LinearLayout key) {
		boolean on = (selected != null) && (keys.get(selected) == key);
		int side = dp((labels == Labels.TIGHT) ? 8 : 13);
		if (key.getPaddingLeft() != side) key.setPadding(side, 0, side, 0);
		if ((key.getBackground() == null) || (key.isSelected() != on) || on) {
			key.setSelected(on);
			key.setBackground(CinemaMenu.keyBackground(getContext(), on ? accent : 0, 20));
			key.setPadding(side, 0, side, 0);
		}
		int color = on ? CinemaPolicy.textOn(accent) : 0xFFF4F8F6;
		ImageView icon = (ImageView) key.getChildAt(0);
		TextView text = (TextView) key.getChildAt(1);
		// A brand icon has no tint and keeps its colours; ours follow the key.
		if (icon.getImageTintList() != null) icon.setImageTintList(ColorStateList.valueOf(color));
		text.setTextColor(color);
		int wanted = (labels == Labels.ALL) || needsWord(key) ? VISIBLE : GONE;
		if (text.getVisibility() != wanted) text.setVisibility(wanted);
	}

	private int dp(int value) {
		return Math.round(value * getResources().getDisplayMetrics().density);
	}
}
