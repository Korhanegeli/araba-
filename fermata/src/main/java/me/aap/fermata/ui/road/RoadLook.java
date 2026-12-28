package me.aap.fermata.ui.road;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import me.aap.fermata.R;
import me.aap.fermata.ui.activity.MainActivityPrefs;
import me.aap.fermata.ui.view.MediaHubStyle;
import me.aap.utils.function.IntSupplier;
import me.aap.utils.pref.PreferenceStore.Pref;

/** The choices for the road of the car screen: how the speed is shown, the colour of the car, its plate. */
public final class RoadLook extends LinearLayout {
	/** In the order of {@link RoadPolicy.Land}: by the place, avenue, bridge, coast, forest. */
	private static final int[] SCENE_PICTURES = {R.drawable.road_scene_auto, R.drawable.road_scene_street,
			R.drawable.road_scene_bridge, R.drawable.road_scene_coast, R.drawable.road_scene_forest};
	private static final int[] SCENE_NAMES = {R.string.boreal_tv_quality_auto, R.string.road_scenery_street,
			R.string.road_scenery_bridge, R.string.road_scenery_coast, R.string.road_scenery_forest};
	/** In the order of {@link RoadPolicy#GAUGES}. */
	private static final int[] GAUGE_PICTURES = {R.drawable.road_gauge_plain, R.drawable.road_gauge_ruler,
			R.drawable.road_gauge_dial, R.drawable.road_gauge_pair, R.drawable.road_gauge_wings,
			R.drawable.road_gauge_road};
	private static final int[] GAUGE_NAMES = {R.string.road_gauge_plain, R.string.road_gauge_ruler,
			R.string.road_gauge_dial, R.string.road_gauge_pair, R.string.road_gauge_wings, R.string.road_gauge_road};
	/** In the order of {@link RoadPolicy#PAINTS}. */
	private static final int[] PAINT_COLORS = {0xFF3F6B5E, 0xFFECEEEF, 0xFF1F5FB4, 0xFFB01A1E, 0xFF84888C,
			0xFF3C4047};
	private static final int[] PAINT_NAMES = {R.string.road_paint_green, R.string.road_paint_white,
			R.string.road_paint_blue, R.string.road_paint_red, R.string.road_paint_stone, R.string.road_paint_mineral};
	private static final int[] PLATE_NAMES = {R.string.road_plate_boreal, R.string.road_plate_own,
			R.string.road_plate_off};
	private final Context words;

	private RoadLook(Context ctx, Context words) {
		super(ctx);
		this.words = words;
		setOrientation(VERTICAL);
		setPadding(0, dp(2), 0, dp(4));
	}

	/** @param words a context in the language of the app */
	public static View scenes(Context ctx, Context words, TextView heading) {
		RoadLook v = new RoadLook(ctx, words);
		v.showPictures(heading, SCENE_PICTURES, SCENE_NAMES, 5, dp(ctx, 54), RoadView.SCENERY);
		return v;
	}

	public static View gauges(Context ctx, Context words, TextView heading) {
		RoadLook v = new RoadLook(ctx, words);
		v.showPictures(heading, GAUGE_PICTURES, GAUGE_NAMES, 3, dp(ctx, 62), RoadView.GAUGE);
		return v;
	}

	public static View paints(Context ctx, Context words, TextView heading) {
		RoadLook v = new RoadLook(ctx, words);
		v.showPaints(heading);
		return v;
	}

	public static View plate(Context ctx, Context words, TextView heading) {
		RoadLook v = new RoadLook(ctx, words);
		v.showPlate(heading);
		return v;
	}

	private void showPictures(TextView heading, int[] pictures, int[] names, int columns, int height,
													 Pref<IntSupplier> pref) {
		removeAllViews();
		addView(heading);
		int now = MainActivityPrefs.get().getIntPref(pref);
		LinearLayout row = null;
		for (int i = 0; i < names.length; i++) {
			if (i % columns == 0) row = row();
			boolean selected = i == now;
			ImageView picture = new ImageView(getContext());
			picture.setImageResource(pictures[i]);
			picture.setScaleType(ImageView.ScaleType.CENTER_CROP);
			picture.setClipToOutline(true);
			picture.setOutlineProvider(new ViewOutlineProvider() {
				@Override
				public void getOutline(View view, Outline outline) {
					outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(12));
				}
			});
			picture.setForeground(ring(12, selected));
			row.addView(item(picture, height, i, names[i], selected, pref,
					() -> showPictures(heading, pictures, names, columns, height, pref)), new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1F));
		}
	}

	private void showPaints(TextView heading) {
		removeAllViews();
		addView(heading);
		int now = MainActivityPrefs.get().getIntPref(RoadView.PAINT);
		LinearLayout row = null;
		for (int i = 0; i < PAINT_NAMES.length; i++) {
			if (i % 6 == 0) row = row();
			boolean selected = i == now;
			FrameLayout place = new FrameLayout(getContext());
			View dot = new View(getContext());
			GradientDrawable paint = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{
					androidx.core.graphics.ColorUtils.blendARGB(PAINT_COLORS[i], 0xFFFFFFFF, .28F), PAINT_COLORS[i],
					androidx.core.graphics.ColorUtils.blendARGB(PAINT_COLORS[i], 0xFF000000, .22F)});
			paint.setShape(GradientDrawable.OVAL);
			dot.setBackground(paint);
			dot.setForeground(ring(23, selected));
			place.addView(dot, new FrameLayout.LayoutParams(dp(42), dp(42), Gravity.CENTER));
			row.addView(item(place, dp(46), i, PAINT_NAMES[i], selected, RoadView.PAINT,
					() -> showPaints(heading)), new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1F));
		}
	}

	private void showPlate(TextView heading) {
		removeAllViews();
		addView(heading);
		MainActivityPrefs prefs = MainActivityPrefs.get();
		int now = prefs.getIntPref(RoadView.PLATE);
		LinearLayout row = row();
		for (int i = 0; i < PLATE_NAMES.length; i++) {
			int choice = i;
			TextView t = new TextView(getContext());
			t.setText(words.getText(PLATE_NAMES[i]));
			t.setTextSize(14);
			t.setTypeface(Typeface.DEFAULT_BOLD);
			t.setGravity(Gravity.CENTER);
			t.setMaxLines(1);
			t.setTextColor(MediaHubStyle.color(getContext(), android.R.attr.textColorPrimary, 0xFFFFFFFF));
			GradientDrawable shape = ring(12, i == now);
			if (i == now) shape.setColor(MediaHubStyle.color(getContext(),
					com.google.android.material.R.attr.colorPrimarySurface, 0));
			t.setBackground(ripple(shape));
			t.setSelected(i == now);
			t.setFocusable(true);
			t.setOnClickListener(v -> {
				prefs.applyIntPref(RoadView.PLATE, choice);
				showPlate(heading);
			});
			LayoutParams p = new LayoutParams(0, dp(46), 1F);
			p.setMargins(dp(4), dp(2), dp(4), dp(2));
			row.addView(t, p);
		}
		if (now != RoadPolicy.PLATE_OWN) return;
		EditText e = new EditText(getContext());
		e.setText(prefs.getStringPref(RoadView.PLATE_TEXT));
		e.setHint(words.getText(R.string.road_plate_hint));
		e.setSingleLine(true);
		e.setTextSize(20);
		e.setTypeface(Typeface.DEFAULT_BOLD);
		e.setGravity(Gravity.CENTER);
		e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS |
				InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
		e.setImeOptions(EditorInfo.IME_ACTION_DONE);
		e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(RoadPolicy.PLATE_LENGTH),
				new InputFilter.AllCaps()});
		e.setTextColor(0xFF14161A);
		e.setHintTextColor(0x8014161A);
		GradientDrawable plate = new GradientDrawable();
		plate.setColor(0xFFEDF0F2);
		plate.setCornerRadius(dp(8));
		plate.setStroke(dp(2), 0xFF0C0D0F);
		e.setBackground(plate);
		e.addTextChangedListener(new TextWatcher() {
			@Override
			public void beforeTextChanged(CharSequence s, int start, int count, int after) {
			}

			@Override
			public void onTextChanged(CharSequence s, int start, int before, int count) {
			}

			@Override
			public void afterTextChanged(Editable s) {
				prefs.applyStringPref(RoadView.PLATE_TEXT, RoadPolicy.plateText(s.toString()));
			}
		});
		LayoutParams p = new LayoutParams(LayoutParams.MATCH_PARENT, dp(50));
		p.setMargins(dp(4), dp(8), dp(4), dp(4));
		addView(e, p);
	}

	private LinearLayout row() {
		LinearLayout row = new LinearLayout(getContext());
		row.setBaselineAligned(false);
		addView(row, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
		return row;
	}

	/** A picture with its name; a touch keeps the choice. */
	private View item(View picture, int height, int index, int name, boolean selected,
										Pref<IntSupplier> pref, Runnable changed) {
		Context ctx = getContext();
		LinearLayout v = new LinearLayout(ctx);
		v.setOrientation(VERTICAL);
		v.setPadding(dp(4), dp(4), dp(4), dp(4));
		v.addView(picture, new LayoutParams(LayoutParams.MATCH_PARENT, height));
		TextView t = new TextView(ctx);
		t.setText(words.getText(name));
		t.setTextSize(11);
		t.setGravity(Gravity.CENTER_HORIZONTAL);
		t.setMaxLines(2);
		t.setPadding(0, dp(3), 0, 0);
		t.setTypeface(Typeface.create("sans-serif-medium", selected ? Typeface.BOLD : Typeface.NORMAL));
		t.setTextColor(selected ? accent() :
				MediaHubStyle.color(ctx, android.R.attr.textColorPrimary, 0xFFFFFFFF));
		v.addView(t, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
		GradientDrawable none = new GradientDrawable();
		none.setCornerRadius(dp(14));
		v.setBackground(ripple(none));
		v.setContentDescription(t.getText());
		v.setSelected(selected);
		v.setFocusable(true);
		v.setOnClickListener(x -> {
			MainActivityPrefs.get().applyIntPref(pref, index);
			changed.run();
		});
		return v;
	}

	private Drawable ripple(GradientDrawable shape) {
		GradientDrawable mask = new GradientDrawable();
		mask.setCornerRadius(dp(12));
		mask.setColor(0xFFFFFFFF);
		return new RippleDrawable(ColorStateList.valueOf(0x33808080), shape, mask);
	}

	private GradientDrawable ring(int radius, boolean selected) {
		GradientDrawable d = new GradientDrawable();
		d.setCornerRadius(dp(radius));
		d.setStroke(dp(selected ? 3 : 1), selected ? accent() :
				MediaHubStyle.color(getContext(), com.google.android.material.R.attr.boxStrokeColor, 0x40808080));
		return d;
	}

	private int accent() {
		return MediaHubStyle.color(getContext(), android.R.attr.colorAccent, 0xFF7FD3A9);
	}

	private int dp(int value) {
		return dp(getContext(), value);
	}

	private static int dp(Context ctx, int value) {
		return Math.round(value * ctx.getResources().getDisplayMetrics().density);
	}
}
