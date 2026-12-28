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

/** Small pictures of the phone home, one per theme; a touch chooses it for the phone and the car. */
final class ThemePicker extends LinearLayout {
	private static final int[] TILES = {0xFF17563F, 0xFF7A2623, 0xFF6E1A3A, 0xFF1C4A7A, 0xFF5C3A12,
			0xFF45206A};
	private static final Map<BorealTheme, Bitmap> pictures = new EnumMap<>(BorealTheme.class);

	/** @param words a context in the language of the app */
	ThemePicker(Context ctx, Context words) {
		super(ctx);
		setOrientation(VERTICAL);
		setPadding(dp(12), dp(8), dp(12), dp(8));
		TextView title = new TextView(ctx);
		title.setText(words.getText(R.string.boreal_theme));
		title.setTextColor(MediaHubStyle.color(ctx, android.R.attr.textColorPrimary, 0xFFFFFFFF));
		title.setTextSize(18);
		title.setPadding(dp(4), dp(4), dp(4), dp(8));
		title.setAccessibilityHeading(true);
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

	static int columns(int widthDp, int themes) {
		return (widthDp >= 700) ? themes : 4;
	}

	private View card(Context ctx, Context words, BorealTheme theme, boolean selected) {
		int accent = MediaHubStyle.color(ctx, android.R.attr.colorAccent, 0xFF7FD3A9);
		LinearLayout card = new LinearLayout(ctx);
		card.setOrientation(VERTICAL);
		card.setGravity(Gravity.CENTER_HORIZONTAL);
		card.setPadding(dp(6), dp(6), dp(6), dp(6));
		card.setBackground(background(selected ? accent : 0));
		View phone = new View(ctx);
		phone.setBackground(new Phone(ctx, theme));
		card.addView(phone, new LayoutParams(LayoutParams.MATCH_PARENT, dp(132)));
		TextView name = new TextView(ctx);
		name.setText(words.getText(theme.title));
		name.setTextSize(14);
		name.setGravity(Gravity.CENTER);
		name.setMinLines(2);
		name.setMaxLines(2);
		name.setPadding(0, dp(6), 0, 0);
		name.setTypeface(Typeface.create("sans-serif-medium", selected ? Typeface.BOLD : Typeface.NORMAL));
		name.setTextColor(selected ? accent :
				MediaHubStyle.color(ctx, android.R.attr.textColorPrimary, 0xFFFFFFFF));
		card.addView(name, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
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
		d.setCornerRadius(dp(18));
		if (color != 0) d.setStroke(dp(2), color);
		return d;
	}

	private int dp(int value) {
		return Math.round(value * getResources().getDisplayMetrics().density);
	}

	/** The phone home in small: picture, button, six tiles. */
	private static final class Phone extends Drawable {
		private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
		private final Paint photo = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
		private final RectF rect = new RectF();
		private final BorealTheme theme;
		private final float density;
		private final int page;
		private final int line;
		private final int button;
		private final int accent;
		@Nullable private Bitmap picture;

		Phone(Context ctx, BorealTheme theme) {
			this.theme = theme;
			density = ctx.getResources().getDisplayMetrics().density;
			Context c = new ContextThemeWrapper(ctx, theme.style(ctx));
			page = MediaHubStyle.color(c, android.R.attr.colorBackground, 0xFF000000);
			line = MediaHubStyle.color(c, R.attr.borealButtonLine, 0xFF808080);
			button = MediaHubStyle.color(c, R.attr.borealButton, 0xFF202020);
			accent = MediaHubStyle.color(c, android.R.attr.colorAccent, 0xFFFFFFFF);
			picture = pictures.get(theme);
			if ((picture != null) || (theme.picture == 0)) return;
			Resources res = ctx.getApplicationContext().getResources();
			BitmapFactory.Options small = new BitmapFactory.Options();
			small.inSampleSize = 4;
			// Reads and decodes a file, so not on the main thread.
			App.get().execute(() -> BitmapFactory.decodeResource(res, theme.picture, small)).main()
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
			float radius = 12 * density;
			float w = b.width();
			float h = b.height();
			boolean top = theme.picture != 0;
			fill(canvas, b.left, b.top, w, h, radius, page);
			if (picture != null) {
				// The lower edge of the picture is the page's colour, so only the top needs corners.
				float scale = Math.max(w / picture.getWidth(), h * .6F / picture.getHeight());
				Matrix m = new Matrix();
				m.setScale(scale, scale);
				m.postTranslate(b.left + (w - picture.getWidth() * scale) / 2, b.top);
				BitmapShader shader = new BitmapShader(picture, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
				shader.setLocalMatrix(m);
				photo.setShader(shader);
				rect.set(b.left, b.top, b.right, b.top + Math.min(h, picture.getHeight() * scale));
				canvas.drawRoundRect(rect, radius, radius, photo);
			}
			float gap = w * .07F;
			float y = b.top + h * (top ? .40F : .14F);
			fill(canvas, b.left + gap, y, w - 2 * gap, h * .085F, h * .043F, button);
			stroke(canvas, line, density, h * .043F);
			fill(canvas, b.right - gap - h * .07F, y + h * .03F, h * .025F, h * .025F, h * .0125F, accent);
			y += h * .115F;
			float tw = (w - 3 * gap) / 2;
			int rows = TILES.length / 2;
			float th = (b.bottom - h * .10F - y - (rows - 1) * gap * .7F) / rows;
			for (int i = 0; i < TILES.length; i++) {
				fill(canvas, b.left + gap + (i % 2) * (tw + gap), y + (i / 2) * (th + gap * .7F), tw, th,
						5 * density, TILES[i]);
			}
			fill(canvas, b.left + w * .38F, b.bottom - h * .058F, w * .24F, h * .022F, h * .011F, accent);
			rect.set(b);
			rect.inset(density / 2, density / 2);
			stroke(canvas, 0x40808080, density, radius);
		}

		private void fill(Canvas canvas, float x, float y, float w, float h, float r, int color) {
			paint.setStyle(Paint.Style.FILL);
			paint.setColor(color);
			rect.set(x, y, x + w, y + h);
			canvas.drawRoundRect(rect, r, r, paint);
		}

		private void stroke(Canvas canvas, int color, float width, float r) {
			paint.setStyle(Paint.Style.STROKE);
			paint.setStrokeWidth(width);
			paint.setColor(color);
			canvas.drawRoundRect(rect, r, r, paint);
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
