package me.aap.fermata.action;

import static android.view.KeyEvent.KEYCODE_CHANNEL_DOWN;
import static android.view.KeyEvent.KEYCODE_CHANNEL_UP;
import static android.view.KeyEvent.KEYCODE_HEADSETHOOK;
import static android.view.KeyEvent.KEYCODE_MEDIA_FAST_FORWARD;
import static android.view.KeyEvent.KEYCODE_MEDIA_NEXT;
import static android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE;
import static android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS;
import static android.view.KeyEvent.KEYCODE_MEDIA_REWIND;
import static android.view.KeyEvent.KEYCODE_MEDIA_STOP;
import static android.view.KeyEvent.KEYCODE_SEARCH;
import static android.view.KeyEvent.KEYCODE_UNKNOWN;

import java.util.function.IntPredicate;

import me.aap.fermata.R;
import me.aap.utils.function.BooleanSupplier;
import me.aap.utils.pref.PreferenceStore.Pref;

/** Steering-wheel keys the driver can pick in Settings to open the voice assistant. */
public final class VoiceTriggerKeys {
	/** When set, a single press keeps the key's own function and a double press opens voice. */
	public static final Pref<BooleanSupplier> DOUBLE_PRESS =
			Pref.b("VOICE_TRIGGER_DOUBLE_PRESS", true);

	private static final int[] CODES = {KEYCODE_MEDIA_NEXT, KEYCODE_MEDIA_PREVIOUS,
			KEYCODE_MEDIA_PLAY_PAUSE, KEYCODE_MEDIA_STOP, KEYCODE_MEDIA_FAST_FORWARD,
			KEYCODE_MEDIA_REWIND, KEYCODE_HEADSETHOOK, KEYCODE_SEARCH, KEYCODE_CHANNEL_UP,
			KEYCODE_CHANNEL_DOWN};

	private static final int[] TITLES = {R.string.voice_trigger_key_next,
			R.string.voice_trigger_key_previous, R.string.voice_trigger_key_play,
			R.string.voice_trigger_key_stop, R.string.voice_trigger_key_forward,
			R.string.voice_trigger_key_rewind, R.string.voice_trigger_key_headset,
			R.string.voice_trigger_key_search, R.string.voice_trigger_key_channel_up,
			R.string.voice_trigger_key_channel_down};

	private VoiceTriggerKeys() {
	}

	public static int count() {
		return CODES.length;
	}

	public static int code(int index) {
		return CODES[index];
	}

	public static int title(int index) {
		return TITLES[index];
	}

	/** "Next" is on every steering wheel; pressed twice it opens the microphone from the start. */
	public static Pref<BooleanSupplier> pref(int keyCode) {
		return Pref.b("VOICE_TRIGGER_KEY_" + keyCode, keyCode == KEYCODE_MEDIA_NEXT);
	}

	/** True for the captured key ({@code binding}) and for every selectable key that is ticked. */
	static boolean isTrigger(int keyCode, int binding, IntPredicate ticked) {
		if (keyCode == KEYCODE_UNKNOWN) return false;
		if (keyCode == binding) return true;
		for (int code : CODES) {
			if (code == keyCode) return ticked.test(keyCode);
		}
		return false;
	}
}
