package me.aap.fermata.ui.fragment;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.HashMap;
import java.util.Map;

import me.aap.fermata.R;
import me.aap.fermata.ui.view.MediaHubStyle;
import me.aap.utils.app.App;

/**
 * The Boreal home screen look: cedar green hero tiles with an original spruce ridge, quiet
 * tiles with a colour coded icon chip, and one gold focus ring for rotary control.
 */
final class BorealTiles {
	static final int CEDAR = 0xFF1F5C45;
	static final int CEDAR_LIGHT = 0xFF2A7155;
	static final int CEDAR_DEEP = 0xFF143D2E;
	static final int GOLD = 0xFFF0C06A;

	private BorealTiles() {
	}

	/** Icon chip colour; white glyphs keep at least 4.5:1 contrast on every value. */
	static int chip(int destination, @Nullable AddonUiMetadata.Role role) {
		if (role == AddonUiMetadata.Role.RADIO) return 0xFF8E4585;
		if (role == AddonUiMetadata.Role.WEB) return 0xFF2C6AA8;
		if ((destination == R.id.dashboard_custom_web_action) ||
				(destination == R.id.dashboard_dem_tv_action) ||
				(destination == R.id.dashboard_windasist_action)) return 0xFF1D6B73;
		if (destination == R.id.folders_fragment) return 0xFF855F0E;
		if (destination == R.id.favorites_fragment) return 0xFFA8482C;
		if ((destination == R.id.settings_fragment) ||
				(destination == R.id.dashboard_equalizer_action)) return 0xFF4C625A;
		return CEDAR;
	}

	/** One icon family for the home screen; unknown destinations keep their own icon. */
	static int icon(int destination, @Nullable AddonUiMetadata.Role role, int fallback) {
		if (role == AddonUiMetadata.Role.TV) return R.drawable.boreal_ic_tv;
		if (role == AddonUiMetadata.Role.YOUTUBE) return R.drawable.boreal_ic_youtube;
		if (role == AddonUiMetadata.Role.RADIO) return R.drawable.boreal_ic_radio;
		if (role == AddonUiMetadata.Role.WEB) return R.drawable.boreal_ic_web;
		if (destination == R.id.dashboard_custom_web_action) return R.drawable.boreal_ic_web;
		if (destination == R.id.dashboard_mirror_action) return R.drawable.boreal_ic_mirror;
		if (destination == R.id.folders_fragment) return R.drawable.boreal_ic_folder;
		if (destination == R.id.favorites_fragment) return R.drawable.boreal_ic_star;
		if (destination == R.id.settings_fragment) return R.drawable.boreal_ic_settings;
		if (destination == R.id.dashboard_equalizer_action) return R.drawable.boreal_ic_equalizer;
		if (destination == R.id.dashboard_add_web_shortcut_action) return R.drawable.boreal_ic_add;
		return fallback;
	}

	/** The palette key of a home card, by destination and add-on role. */
	static String paletteKey(int destination, @Nullable AddonUiMetadata.Role role) {
		if (role == AddonUiMetadata.Role.TV) return TilePalette.TV;
		if (role == AddonUiMetadata.Role.YOUTUBE) return TilePalette.YOUTUBE;
		if (role == AddonUiMetadata.Role.RADIO) return TilePalette.RADIO;
		if (role == AddonUiMetadata.Role.WEB) return TilePalette.BLUE;
		if (destination == R.id.games_fragment) return TilePalette.GAMES;
		if (destination == R.id.settings_fragment) return TilePalette.SETTINGS;
		if (destination == R.id.dashboard_equalizer_action) return TilePalette.SETTINGS;
		if (destination == R.id.dashboard_mirror_action) return TilePalette.BLUE;
		if (destination == R.id.dashboard_custom_web_action) return TilePalette.ROUTE;
		if (destination == R.id.folders_fragment) return TilePalette.GAMES;
		return TilePalette.CEDAR;
	}

	/** A photo (or a vivid gradient) with a gold ring for focus and a ripple. */
	static Drawable accentTile(Context context, String key) {
		int[] colors = TilePalette.of(key);
		float radius = dp(context, 17);
		StateListDrawable states = new StateListDrawable();
		states.addState(new int[]{android.R.attr.state_focused},
				new TileArt(context, key, colors, radius, dp(context, 4)));
		states.addState(new int[]{android.R.attr.state_selected},
				new TileArt(context, key, colors, radius, dp(context, 4)));
		states.addState(new int[0], new TileArt(context, key, colors, radius, 0));
		GradientDrawable mask = new GradientDrawable();
		mask.setColor(0xFFFFFFFF);
		mask.setCornerRadius(radius);
		return new RippleDrawable(ColorStateList.valueOf(0x44FFFFFF), states, mask);
	}

	/** The photo of a large tile, 0 for tiles that have an icon instead. */
	@DrawableRes
	static int photo(String key) {
		return switch (key) {
			case TilePalette.TV -> R.drawable.tile_tv;
			case TilePalette.RADIO -> R.drawable.tile_radio;
			case TilePalette.YOUTUBE -> R.drawable.tile_youtube;
			case TilePalette.NETFLIX -> R.drawable.tile_netflix;
			case TilePalette.PRIME -> R.drawable.tile_prime;
			case TilePalette.TVPLUS -> R.drawable.tile_tvplus;
			case TilePalette.BEIN -> R.drawable.tile_bein;
			default -> 0;
		};
	}

	/** The small dark square with a line on a photo. */
	static Drawable photoChip(Context context) {
		GradientDrawable shape = new GradientDrawable();
		shape.setColor(0x8C10181A);
		shape.setStroke(Math.round(dp(context, 1)), 0x33FFFFFF);
		shape.setCornerRadius(dp(context, 9));
		return shape;
	}

	/** The translucent square behind a tile icon. */
	static Drawable iconChip(Context context) {
		GradientDrawable shape = new GradientDrawable();
		shape.setColor(0x33FFFFFF);
		shape.setCornerRadius(dp(context, 16));
		return shape;
	}

	/** Whether the current theme is the night one (light primary text). */
	static boolean isDark(Context context) {
		int text = MediaHubStyle.color(context, android.R.attr.textColorPrimary, 0xFFEDF5EF);
		return ((text >> 16 & 0xFF) + (text >> 8 & 0xFF) + (text & 0xFF)) > 3 * 128;
	}

	/** Text of the setup button. */
	static int statusText(Context context) {
		return MediaHubStyle.color(context, android.R.attr.textColorPrimary, 0xFFEDF5EF);
	}

	private static final class TileArt extends Drawable {
		/** Decoded once, for as long as the home needs them. */
		private static final Map<String, Bitmap> photos = new HashMap<>();
		@Nullable private Bitmap photo;
		/** How far down the photo the thing is. */
		private final float low;
		private final int[] colors;
		private final float radius;
		private final float ring;
		private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
		private final Paint bubble = new Paint(Paint.ANTI_ALIAS_FLAG);
		private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
		private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
		private final Paint shade = new Paint(Paint.ANTI_ALIAS_FLAG);
		private final Paint picture = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
		private final Path clip = new Path();
		private final RectF rect = new RectF();

		TileArt(Context context, String key, int[] colors, float radius, float ring) {
			low = TilePalette.RADIO.equals(key) ? .52F : .3F;
			this.colors = colors;
			this.radius = radius;
			this.ring = ring;
			bubble.setColor((TilePalette.BUBBLE_PERCENT * 255 / 100) << 24 | 0xFFFFFF);
			edge.setStyle(Paint.Style.STROKE);
			edge.setStrokeWidth(dp(context, 1) * 1.2F);
			edge.setColor(androidx.core.graphics.ColorUtils.blendARGB(colors[0], 0xFFFFFFFF, .18F));
			stroke.setStyle(Paint.Style.STROKE);
			stroke.setColor(GOLD);
			stroke.setStrokeWidth(ring);
			photo = photos.get(key);
			int id = photo(key);
			if ((photo != null) || (id == 0)) return;
			Resources res = context.getApplicationContext().getResources();
			// Reads and decodes a file, so not on the main thread; the gradient is there until then.
			App.get().execute(() -> BitmapFactory.decodeResource(res, id)).main().onSuccess(b -> {
				if (b == null) return;
				photos.put(key, b);
				photo = b;
				if (!getBounds().isEmpty()) onBoundsChange(getBounds());
				invalidateSelf();
			});
		}

		/** Fills the tile; a wide tile shows the upper part, where the things are. */
		private void fit(Bitmap b, Rect to) {
			float scale = Math.max((float) to.width() / b.getWidth(), (float) to.height() / b.getHeight());
			Matrix m = new Matrix();
			m.setScale(scale, scale);
			m.postTranslate(to.left + (to.width() - b.getWidth() * scale) / 2,
					to.top + (to.height() - b.getHeight() * scale) * low);
			BitmapShader shader = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
			shader.setLocalMatrix(m);
			picture.setShader(shader);
			int dark = colors[1] & 0xFFFFFF;
			// Dark behind the name, whatever part of the photo is there.
			shade.setShader(new LinearGradient(0, to.top + to.height() * .25F, 0, to.bottom,
					new int[]{dark, 0xB3000000 | dark, 0xE6000000 | dark}, new float[]{0, .6F, 1},
					Shader.TileMode.CLAMP));
		}

		@Override
		protected void onBoundsChange(@NonNull Rect b) {
			fill.setShader(new LinearGradient(b.left, b.top, b.right, b.bottom, colors[0],
					colors[1], Shader.TileMode.CLAMP));
			rect.set(b);
			clip.rewind();
			clip.addRoundRect(rect, radius, radius, Path.Direction.CW);
			if (photo != null) fit(photo, b);
		}

		@Override
		public void draw(@NonNull Canvas canvas) {
			Rect b = getBounds();
			if (photo != null) {
				canvas.drawRoundRect(rect, radius, radius, picture);
				canvas.drawRoundRect(rect, radius, radius, shade);
			} else {
				canvas.drawRoundRect(rect, radius, radius, fill);
				int save = canvas.save();
				canvas.clipPath(clip);
				canvas.drawCircle(b.left + b.width() * .85F, b.bottom, b.width() * .36F, bubble);
				canvas.restoreToCount(save);
			}
			if (ring == 0) {
				float half = edge.getStrokeWidth() / 2;
				canvas.drawRoundRect(rect.left + half, rect.top + half, rect.right - half,
						rect.bottom - half, radius - half, radius - half, edge);
			} else {
				float half = ring / 2;
				canvas.drawRoundRect(rect.left + half, rect.top + half, rect.right - half,
						rect.bottom - half, radius - half, radius - half, stroke);
			}
		}

		@Override
		public void setAlpha(int alpha) {
			fill.setAlpha(alpha);
		}

		@Override
		public void setColorFilter(@Nullable ColorFilter filter) {
			fill.setColorFilter(filter);
		}

		@Override
		public int getOpacity() {
			return PixelFormat.TRANSLUCENT;
		}
	}

	static Drawable hero(Context context) {
		return states(context, new int[]{CEDAR_LIGHT, CEDAR_DEEP}, 0);
	}

	static Drawable tile(Context context) {
		int surface = MediaHubStyle.color(context,
				com.google.android.material.R.attr.colorSecondary, 0xFF14261D);
		int accent = MediaHubStyle.color(context, android.R.attr.colorAccent, CEDAR);
		return states(context, new int[]{surface, surface}, (accent & 0x00FFFFFF) | 0x40000000);
	}

	static Drawable chipBackground(Context context, int color) {
		GradientDrawable shape = new GradientDrawable();
		shape.setColor(color);
		shape.setCornerRadius(dp(context, 14));
		return shape;
	}

	private static Drawable states(Context context, int[] fill, int stroke) {
		StateListDrawable states = new StateListDrawable();
		states.addState(new int[]{android.R.attr.state_focused}, surface(context, fill, GOLD, 4));
		states.addState(new int[]{android.R.attr.state_selected}, surface(context, fill, GOLD, 4));
		states.addState(new int[0], surface(context, fill, stroke, stroke == 0 ? 0 : 1));
		GradientDrawable mask = new GradientDrawable();
		mask.setColor(0xFFFFFFFF);
		mask.setCornerRadius(dp(context, 20));
		return new RippleDrawable(ColorStateList.valueOf(0x44F0C06A), states, mask);
	}

	private static Drawable surface(Context context, int[] fill, int stroke, int width) {
		GradientDrawable shape = new GradientDrawable(GradientDrawable.Orientation.TL_BR, fill);
		shape.setCornerRadius(dp(context, 20));
		if (width > 0) shape.setStroke(Math.round(dp(context, width)), stroke);
		return shape;
	}

	private static float dp(Context context, int value) {
		return value * context.getResources().getDisplayMetrics().density;
	}

	static Drawable ridge() {
		return new Ridge();
	}

	/** A spruce treeline along the lower right of a hero tile, fading out under the title. */
	private static final class Ridge extends Drawable {
		// x and height of each tree, as fractions of the tile width and height.
		private static final float[][] FAR = {{.50F, .22F}, {.60F, .34F}, {.69F, .27F},
				{.77F, .44F}, {.87F, .36F}, {.95F, .50F}};
		private static final float[][] NEAR = {{.64F, .18F}, {.73F, .27F}, {.83F, .21F},
				{.91F, .32F}, {1.0F, .25F}};
		private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
		private final Path path = new Path();

		@Override
		public void draw(@NonNull Canvas canvas) {
			Rect b = getBounds();
			int save = canvas.save();
			path.rewind();
			float r = Math.min(b.width(), b.height()) * .12F;
			path.addRoundRect(b.left, b.top, b.right, b.bottom, r, r, Path.Direction.CW);
			canvas.clipPath(path);
			trees(canvas, b, FAR, 0x17BFEBD5);
			trees(canvas, b, NEAR, 0x66081F16);
			canvas.restoreToCount(save);
		}

		private void trees(Canvas canvas, Rect b, float[][] trees, int color) {
			paint.setColor(color);
			path.rewind();
			for (float[] t : trees) {
				float x = b.left + t[0] * b.width();
				float h = t[1] * b.height() * 1.35F;
				float half = h * .30F;
				float top = b.bottom - h;
				// Three stacked boughs, each wider and lower than the one above.
				for (int i = 0; i < 3; i++) {
					float apex = top + h * .22F * i;
					float base = top + h * (.46F + .27F * i);
					float w = half * (.55F + .225F * i);
					path.moveTo(x, apex);
					path.lineTo(x + w, base);
					path.lineTo(x - w, base);
					path.close();
				}
			}
			canvas.drawPath(path, paint);
		}

		@Override
		public void setAlpha(int alpha) {
			paint.setAlpha(alpha);
		}

		@Override
		public void setColorFilter(@Nullable ColorFilter filter) {
			paint.setColorFilter(filter);
		}

		@Override
		public int getOpacity() {
			return PixelFormat.TRANSLUCENT;
		}
	}
}
