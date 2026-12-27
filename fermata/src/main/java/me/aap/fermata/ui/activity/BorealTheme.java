package me.aap.fermata.ui.activity;

import static me.aap.fermata.BuildConfig.AUTO;

import android.content.Context;
import android.content.res.Configuration;

import androidx.annotation.ColorInt;
import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.annotation.StyleRes;

import me.aap.fermata.R;

/**
 * The themes of the "Arayüz" page (approved 27 Dec 2026), in the order they are shown. One choice
 * colours the phone and the keys and lists of the car screen, which stay dark in every theme.
 */
public enum BorealTheme {
	/** The cedar green of the app; day and night follow the phone. */
	BOREAL(MainActivityPrefs.THEME_SYSTEM, 0, R.string.app_name, 0, 0xFF0A1712, 0xFF7FD3A9, 0xFF1F5C45),
	AURORA(8, R.style.AppTheme_Aurora, R.string.boreal_theme_aurora, R.drawable.theme_aurora,
			0xFF0A2226, 0xFF79F0BE, 0xFF1A6E5C),
	SUNSET(9, R.style.AppTheme_Sunset, R.string.boreal_theme_sunset, R.drawable.theme_sunset,
			0xFF2B171C, 0xFFFFB068, 0xFFA34A1E),
	MOON(10, R.style.AppTheme_Moon, R.string.boreal_theme_moon, R.drawable.theme_moon,
			0xFF0C1D33, 0xFF9CCBFF, 0xFF2A5FA5),
	ANKARA(11, R.style.AppTheme_Ankara, R.string.boreal_theme_ankara, R.drawable.theme_ankara,
			0xFF241A10, 0xFFFFC66E, 0xFF875412),
	WINTER(12, R.style.AppTheme_Winter, R.string.boreal_theme_winter, R.drawable.theme_winter,
			0xFF122430, 0xFFBFE3F7, 0xFF1D5F8C),
	CARBON(13, R.style.AppTheme_Carbon, R.string.boreal_theme_carbon, 0, 0xFF101113, 0xFFFF5A4F, 0xFFB92A21),
	STEPPE(14, R.style.AppTheme_Steppe, R.string.boreal_theme_steppe, R.drawable.theme_steppe,
			0xFF2A1F15, 0xFFF0B27A, 0xFF9A4A22);

	public final int id;
	@StyleRes private final int style;
	@StringRes public final int title;
	/** The picture at the top of the phone home, 0 for none. */
	@DrawableRes public final int picture;
	/** The colour behind the keys and lists of the car screen. */
	@ColorInt public final int carPanel;
	/** The chosen key or row of the car screen. */
	@ColorInt public final int carAccent;
	/** Filled buttons with white words; equals borealPrimary of the style. */
	@ColorInt public final int button;

	BorealTheme(int id, int style, int title, int picture, int carPanel, int carAccent, int button) {
		this.id = id;
		this.style = style;
		this.title = title;
		this.picture = picture;
		this.carPanel = carPanel;
		this.carAccent = carAccent;
		this.button = button;
	}

	/** Boreal for every value that is not one of these. */
	@NonNull
	public static BorealTheme of(int id) {
		for (BorealTheme t : values()) if (t.id == id) return t;
		return BOREAL;
	}

	@NonNull
	public static BorealTheme current(boolean car) {
		return of(MainActivityPrefs.get().getThemePref(car));
	}

	@StyleRes
	public int style(Context ctx) {
		if (style != 0) return style;
		return ((ctx.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) ==
				Configuration.UI_MODE_NIGHT_YES) ? R.style.AppTheme_Dark : R.style.AppTheme_Light;
	}

	/** The car shows only dark panels, so nothing behind them may flash up white. */
	@StyleRes
	int carStyle() {
		return ((this == WINTER) || (this == STEPPE)) ? R.style.AppTheme_Dark : style;
	}

	/** Chooses the theme for the phone and for the car. */
	public void apply() {
		try (var e = MainActivityPrefs.get().editPreferenceStore()) {
			if (AUTO) e.setIntPref(MainActivityPrefs.THEME_AA, id);
			e.setIntPref(MainActivityPrefs.THEME_MAIN, id);
		}
	}
}
