package me.aap.fermata.ui.fragment;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.NumberFormat;

import me.aap.fermata.R;
import me.aap.fermata.media.engine.PictureLimit;
import me.aap.fermata.ui.activity.MainActivityPrefs;
import me.aap.fermata.ui.view.MediaHubStyle;

/** The picture of the television channels: automatic, 480, 720 or 1080 with its cost per hour. */
final class QualityPicker extends LinearLayout {
	private static final double[] GB = {0, .5, 1.2, 2.2};
	private final Context words;

	/** @param words a context in the language of the app */
	QualityPicker(Context ctx, Context words) {
		super(ctx);
		this.words = words;
		setOrientation(VERTICAL);
		setPadding(0, dp(2), 0, dp(4));
		show();
	}

	private void show() {
		removeAllViews();
		Context ctx = getContext();
		addView(ThemePicker.heading(ctx, words.getText(R.string.boreal_tv_quality), R.drawable.boreal_ic_tv));
		LinearLayout row = new LinearLayout(ctx);
		int now = PictureLimit.quality();
		for (int i = 0; i < GB.length; i++) {
			LayoutParams p = new LayoutParams(0, dp(50), 1F);
			p.setMargins(dp(4), dp(2), dp(4), dp(2));
			row.addView(choice(ctx, i, i == now), p);
		}
		addView(row, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
	}

	private LinearLayout choice(Context ctx, int quality, boolean selected) {
		int accent = MediaHubStyle.color(ctx, android.R.attr.colorAccent, 0xFF7FD3A9);
		LinearLayout v = new LinearLayout(ctx);
		v.setOrientation(VERTICAL);
		v.setGravity(Gravity.CENTER);
		GradientDrawable shape = new GradientDrawable();
		shape.setCornerRadius(dp(12));
		shape.setStroke(dp(selected ? 2 : 1), selected ? accent :
				MediaHubStyle.color(ctx, com.google.android.material.R.attr.boxStrokeColor, 0x40808080));
		shape.setColor(selected ? MediaHubStyle.color(ctx,
				com.google.android.material.R.attr.colorPrimarySurface, 0) : 0);
		GradientDrawable mask = new GradientDrawable();
		mask.setCornerRadius(dp(12));
		mask.setColor(0xFFFFFFFF);
		v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33808080), shape, mask));
		String name = switch (quality) {
			case 1 -> "480p";
			case 2 -> "720p";
			case 3 -> "1080p";
			default -> words.getString(R.string.boreal_tv_quality_auto);
		};
		String cost = (quality == 0) ? words.getString(R.string.boreal_tv_quality_auto_sub) :
				words.getString(R.string.boreal_gb_hour, NumberFormat.getInstance(
						words.getResources().getConfiguration().getLocales().get(0)).format(GB[quality]));
		v.addView(line(ctx, name, 14, android.R.attr.textColorPrimary, true));
		v.addView(line(ctx, cost, 11, android.R.attr.textColorSecondary, false));
		v.setContentDescription(name + ", " + cost);
		v.setSelected(selected);
		v.setFocusable(true);
		v.setOnClickListener(x -> {
			MainActivityPrefs.get().applyIntPref(PictureLimit.QUALITY, quality);
			show();
		});
		return v;
	}

	private static TextView line(Context ctx, String text, int size, int color, boolean bold) {
		TextView t = new TextView(ctx);
		t.setText(text);
		t.setTextSize(size);
		t.setMaxLines(1);
		t.setGravity(Gravity.CENTER);
		t.setTextColor(MediaHubStyle.color(ctx, color, 0xFFFFFFFF));
		if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
		return t;
	}

	private int dp(int value) {
		return Math.round(value * getResources().getDisplayMetrics().density);
	}
}
