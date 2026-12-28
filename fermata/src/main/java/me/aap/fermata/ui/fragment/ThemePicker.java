package me.aap.fermata.ui.fragment;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.view.ContextThemeWrapper;

import java.util.EnumMap;
import java.util.Map;

import me.aap.fermata.R;
import me.aap.fermata.ui.activity.BorealTheme;
import me.aap.fermata.ui.view.MediaHubStyle;
import me.aap.utils.app.App;

/** One picture per theme; a touch chooses it for the phone and the car. */
final class ThemePicker extends LinearLayout {
	private static final Map<BorealTheme, Bitmap> pictures = new EnumMap<>(BorealTheme.class);

	/** @param words a context in the language of the app */
	ThemePicker(Context ctx, Context words) {
		super(ctx);
		setOrientation(VERTICAL);
		setPadding(0, dp(2), 0, dp(2));
		TextView title = heading(ctx, words.getText(R.string.boreal_theme), R.drawable.boreal_ic_palette);
		addView(title);
		BorealTheme now = BorealTheme.current(false);
		BorealTheme[] all = BorealTheme.values();
		int columns = columns(getResources().getConfiguration().screenWidthDp, all.length);
		LinearLayout row = null;
		for (int i = 0; i < all.length; i++) {
			if (i % columns == 0) {
				row = new LinearLayout(ctx);
				row.setBaselineAligned(false);
				addView(row, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
			}
			row.addView(card(ctx, words, all[i], all[i] == now),
					new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1F));
		}
	}

	/** The name of a card with its sign, for the pickers of the page. */
	static TextView heading(Context ctx, CharSequence text, int icon) {
		float d = ctx.getResources().getDisplayMetrics().density;
		TextView title = new TextView(ctx);
		int color = MediaHubStyle.color(ctx, android.R.attr.textColorPrimary, 0xFFFFFFFF);
		title.setText(text);
		title.setTextColor(color);
		title.setTextSize(16);
		title.setTypeface(Typeface.DEFAULT_BOLD);
		title.setGravity(Gravity.CENTER_VERTICAL);
		title.setPadding(Math.round(5 * d), Math.round(2 * d), 0, Math.round(5 * d));
		Drawable sign = androidx.core.content.ContextCompat.getDrawable(ctx, icon).mutate();
		sign.setBounds(0, 0, Math.round(20 * d), Math.round(20 * d));
		sign.setTint(color);
		title.setCompoundDrawablesRelative(sign, null, null, null);
		title.setCompoundDrawablePadding(Math.round(9 * d));
		title.setAccessibilityHeading(true);
		return title;
	}

	static int columns(int widthDp, int themes) {
		return (widthDp >= 700) ? themes : 4;
	}

	private View card(Context ctx, Context words, BorealTheme theme, boolean selected) {
		int accent = MediaHubStyle.color(ctx, android.R.attr.colorAccent, 0xFF7FD3A9);
		LinearLayout card = new LinearLayout(ctx);
		card.setOrientation(VERTICAL);
		card.setGravity(Gravity.CENTER_HORIZONTAL);
		card.setPadding(dp(5), dp(4), dp(5), dp(4));
		card.setBackground(background(0));
		View phone = new View(ctx);
		phone.setBackground(new Swatch(ctx, theme, selected));
		card.addView(phone, new LayoutParams(LayoutParams.MATCH_PARENT, dp(56)));
		TextView name = new TextView(ctx);
		name.setText(words.getText(theme.title));
		name.setTextSize(11);
		name.setGravity(Gravity.CENTER);
		// Not setSingleLine: such a text is cut instead of made smaller.
		name.setMaxLines(1);
		androidx.core.widget.TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(name, 7, 11, 1,
				android.util.TypedValue.COMPLEX_UNIT_SP);
		name.setPadding(0, dp(3), 0, 0);
		name.setTypeface(Typeface.create("sans-serif-medium", selected ? Typeface.BOLD : Typeface.NORMAL));
		name.setTextColor(selected ? accent :
				MediaHubStyle.color(ctx, android.R.attr.textColorPrimary, 0xFFFFFFFF));
		card.addView(name, new LayoutParams(LayoutParams.MATCH_PARENT, dp(19)));
		card.setContentDescription(name.getText());
		card.setSelected(selected);
		card.setFocusable(true);
		card.setOnClickListener(v -> {
			if (theme != BorealTheme.current(false)) theme.apply();
		});
		return card;
	}

	private Drawable background(int ring) {
		StateListDrawable states = new StateListDrawable();
		states.addState(new int[]{android.R.attr.state_focused}, ring(BorealTiles.GOLD));
		states.addState(new int[0], ring(ring));
		GradientDrawable mask = ring(0);
		mask.setColor(0xFFFFFFFF);
		return new RippleDrawable(ColorStateList.valueOf(0x33808080), states, mask);
	}

	private GradientDrawable ring(int color) {
		GradientDrawable d = new GradientDrawable();
		d.setCornerRadius(dp(14));
		if (color != 0) d.setStroke(dp(2), color);
		return d;
	}

	private int dp(int value) {
		return Math.round(value * getResources().getDisplayMetrics().density);
	}

	/** The picture of the theme, or its colours. */
	private static final class Swatch extends Drawable {
		private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
		private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
		private final RectF rect = new RectF();
		private final float density;
		private final int page;
		private final int glow;
		private final int accent;
		private final boolean selected;
		@Nullable private Bitmap picture;

		Swatch(Context ctx, BorealTheme theme, boolean selected) {
			density = ctx.getResources().getDisplayMetrics().density;
			this.selected = selected;
			Context c = new ContextThemeWrapper(ctx, theme.style(ctx));
			page = MediaHubStyle.color(c, android.R.attr.colorBackground, 0xFF000000);
			glow = MediaHubStyle.color(c, (theme == BorealTheme.CARBON) ?
					com.google.android.material.R.attr.colorSecondary : R.attr.borealPrimary, page);
			accent = MediaHubStyle.color(ctx, android.R.attr.colorAccent, 0xFFFFFFFF);
			line.setStyle(Paint.Style.STROKE);
			// Boreal is known by its green, the others by their picture.
			int id = (theme == BorealTheme.BOREAL) ? 0 : theme.picture;
			picture = pictures.get(theme);
			if ((picture != null) || (id == 0)) return;
			Resources res = ctx.getApplicationContext().getResources();
			BitmapFactory.Options small = new BitmapFactory.Options();
			small.inSampleSize = 2;
			// Reads and decodes a file, so not on the main thread.
			App.get().execute(() -> BitmapFactory.decodeResource(res, id, small)).main()
					.onSuccess(b -> {
						if (b == null) return;
						pictures.put(theme, b);
						picture = b;
						invalidateSelf();
					});
		}

		@Override
		public void draw(@NonNull Canvas canvas) {
			Rect b = getBounds();
			float radius = 13 * density;
			rect.set(b);
			if (picture != null) {
				float scale = Math.max((float) b.width() / picture.getWidth(), (float) b.height() / picture.getHeight());
				Matrix m = new Matrix();
				m.setScale(scale, scale);
				m.postTranslate(b.left + (b.width() - picture.getWidth() * scale) / 2,
						b.top + (b.height() - picture.getHeight() * scale) * .45F);
				BitmapShader shader = new BitmapShader(picture, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
				shader.setLocalMatrix(m);
				paint.setShader(shader);
			} else {
				paint.setShader(new RadialGradient(b.left + b.width() * .25F, b.bottom, b.width() * .9F,
						glow, page, Shader.TileMode.CLAMP));
			}
			canvas.drawRoundRect(rect, radius, radius, paint);
			float width = (selected ? 2 : 1) * density;
			rect.inset(width / 2, width / 2);
			line.setStyle(Paint.Style.STROKE);
			line.setStrokeWidth(width);
			line.setColor(selected ? accent : 0x40808080);
			canvas.drawRoundRect(rect, radius, radius, line);
			if (!selected) return;
			float x = b.right - 13 * density, y = b.top + 13 * density, r = density;
			line.setStyle(Paint.Style.FILL);
			canvas.drawCircle(x, y, 8 * r, line);
			line.setStyle(Paint.Style.STROKE);
			line.setStrokeWidth(1.8F * r);
			line.setColor((androidx.core.graphics.ColorUtils.calculateLuminance(accent) > .4) ? 0xFF0C2A1D : 0xFFFFFFFF);
			canvas.drawLines(new float[]{x - 3.4F * r, y + .2F * r, x - .9F * r, y + 2.7F * r,
					x - .9F * r, y + 2.7F * r, x + 3.6F * r, y - 2.6F * r}, line);
		}

		@Override
		public void setAlpha(int alpha) {
		}

		@Override
		public void setColorFilter(@Nullable ColorFilter filter) {
		}

		@Override
		public int getOpacity() {
			return PixelFormat.TRANSLUCENT;
		}
	}
}
