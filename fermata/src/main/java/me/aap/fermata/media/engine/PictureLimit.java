package me.aap.fermata.media.engine;

import me.aap.fermata.ui.activity.MainActivityPrefs;
import me.aap.utils.function.BooleanSupplier;
import me.aap.utils.pref.PreferenceStore.Pref;

/**
 * How good the picture of a television channel may be. Some stations offer up to 11 Mbit/s: nothing a
 * car screen shows, but enough to choke 4.5G. The low data mode is the owner's switch for long trips.
 */
public enum PictureLimit {
	FULL(Integer.MAX_VALUE, 0, 0),
	CAR(5_000_000, 1920, 1080),
	/** About half a gigabyte an hour instead of two. */
	LOW(1_200_000, 854, 480);

	public static final Pref<BooleanSupplier> LOW_DATA = Pref.b("BOREAL_LOW_DATA", false);
	public final int bitrate;
	/** 0 for any size. */
	public final int width;
	public final int height;

	PictureLimit(int bitrate, int width, int height) {
		this.bitrate = bitrate;
		this.width = width;
		this.height = height;
	}

	public static PictureLimit of(boolean car) {
		return of(car, MainActivityPrefs.get().getBooleanPref(LOW_DATA));
	}

	static PictureLimit of(boolean car, boolean lowData) {
		return lowData ? LOW : car ? CAR : FULL;
	}
}
