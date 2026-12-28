package me.aap.fermata.media.engine;

import me.aap.fermata.ui.activity.MainActivityPrefs;
import me.aap.utils.function.BooleanSupplier;
import me.aap.utils.function.IntSupplier;
import me.aap.utils.pref.PreferenceStore.Pref;

/**
 * How good the picture of a television channel is: by the speed of the internet, or the owner's own
 * choice ("480-720-1080", 28 Dec 2026). Some stations offer up to 11 Mbit/s: nothing a car screen
 * shows, but enough to choke 4.5G.
 */
public enum PictureLimit {
	FULL(Integer.MAX_VALUE, 0, 0, false),
	CAR(5_000_000, 1920, 1080, false),
	P480(1_200_000, 854, 480, true),
	P720(2_800_000, 1280, 720, true),
	P1080(5_000_000, 1920, 1080, true);

	/** 0 automatic, then 480, 720, 1080; -1 as long as nothing was chosen. */
	public static final Pref<IntSupplier> QUALITY = Pref.i("BOREAL_TV_QUALITY", -1);
	/** The switch of the version before, now 480. */
	private static final Pref<BooleanSupplier> LOW_DATA = Pref.b("BOREAL_LOW_DATA", false);
	public final int bitrate;
	/** 0 for any size. */
	public final int width;
	public final int height;
	/** The best picture within the limits, whatever the speed is. */
	public final boolean fixed;

	PictureLimit(int bitrate, int width, int height, boolean fixed) {
		this.bitrate = bitrate;
		this.width = width;
		this.height = height;
		this.fixed = fixed;
	}

	public static int quality() {
		int q = MainActivityPrefs.get().getIntPref(QUALITY);
		return (q >= 0) ? q : MainActivityPrefs.get().getBooleanPref(LOW_DATA) ? 1 : 0;
	}

	public static PictureLimit of(boolean car) {
		return of(car, quality());
	}

	static PictureLimit of(boolean car, int quality) {
		return switch (quality) {
			case 1 -> P480;
			case 2 -> P720;
			case 3 -> P1080;
			default -> car ? CAR : FULL;
		};
	}
}
