package me.aap.fermata.ui.fragment;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.text.InputType;
import android.view.KeyEvent;
import android.view.inputmethod.EditorInfo;

import me.aap.fermata.media.sound.OtherMusic;
import me.aap.fermata.R;
import me.aap.fermata.action.VoiceTriggerKeys;
import me.aap.fermata.assistant.AssistantKeys;
import me.aap.fermata.assistant.AssistantPrefs;
import me.aap.fermata.assistant.CarBriefing;
import me.aap.fermata.assistant.CarMemory;
import me.aap.fermata.assistant.GeminiText;
import me.aap.fermata.assistant.VoskModelStore;
import me.aap.fermata.assistant.WakeWord;
import me.aap.fermata.auto.WelcomeGreeting;
import me.aap.fermata.ui.activity.MainActivityDelegate;
import me.aap.fermata.ui.activity.MainActivityPrefs;
import me.aap.utils.function.Supplier;
import me.aap.utils.pref.PreferenceSet;
import me.aap.utils.pref.PreferenceStore;
import me.aap.utils.ui.UiUtils;

final class AssistantPrefsBuilder {
	private AssistantPrefsBuilder() {
	}

	static final String GEMINI_KEYS = "https://aistudio.google.com/apikey";

	/** The few things the owner sets himself, on the interface page. */
	static void addShort(MainActivityDelegate activity, PreferenceSet parent) {
		PreferenceStore store = AssistantPrefs.store();
		PreferenceSet set = parent.subSet(o -> {
			o.title = R.string.boreal_assistant;
			o.subtitle = R.string.boreal_assistant_sub;
			o.icon = R.drawable.boreal_ic_mic;
		});
		toggle(set, MainActivityPrefs.get(), VoiceTriggerKeys.pref(KeyEvent.KEYCODE_MEDIA_NEXT),
				R.string.boreal_double_next, R.string.boreal_double_next_sub);
		toggle(set, store, AssistantPrefs.SPEAK, R.string.assistant_speak, 0);
		// The car screen offers no text fields.
		if (activity.isCarActivityNotMirror()) return;
		button(set, R.string.boreal_mic, R.string.boreal_mic_sub, () -> allowMicrophone(activity));
		button(set, R.string.boreal_other_music, R.string.boreal_other_music_sub, () -> {
			try {
				activity.getContext().startActivity(OtherMusic.settings().addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
			} catch (ActivityNotFoundException ex) {
				UiUtils.showInfo(activity.getContext(), activity.getString(R.string.setup_open_failed));
			}
		});
		text(set, store, CarMemory.HOME, R.string.boreal_home_address, 0);
		text(set, store, CarMemory.WORK, R.string.boreal_work_address, 0);
		button(set, R.string.boreal_ai_get, R.string.boreal_ai_get_sub, () -> {
			try {
				activity.getContext().startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(GEMINI_KEYS))
						.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
			} catch (ActivityNotFoundException ex) {
				UiUtils.showInfo(activity.getContext(), GEMINI_KEYS);
			}
		});
		button(set, R.string.boreal_ai_enter, R.string.boreal_ai_enter_sub, () -> enterKey(activity));
		button(set, R.string.boreal_ai_test, R.string.boreal_ai_test_sub,
				() -> activity.submitAssistantText("Merhaba, beni duyuyor musun?"));
	}

	private static void allowMicrophone(MainActivityDelegate activity) {
		activity.getAppActivity().checkPermissions(Manifest.permission.RECORD_AUDIO).main()
				.onCompletion((granted, err) -> {
					boolean ok = (granted != null) && (granted.length > 0) &&
							(granted[0] == PackageManager.PERMISSION_GRANTED);
					UiUtils.showInfo(activity.getContext(), activity.getString(ok ? R.string.boreal_mic_ok :
							R.string.err_no_audio_record_perm));
				});
	}

	/** The saved key is never shown again; an empty answer removes it. */
	private static void enterKey(MainActivityDelegate activity) {
		UiUtils.queryText(activity.getContext(), R.string.assistant_key, R.drawable.keyboard)
				.onSuccess(key -> {
					if (key == null) return;
					boolean saved = AssistantKeys.set(activity.getContext(), key);
					// Whoever enters a key wants to be answered by it.
					if (saved) AssistantPrefs.store().applyBooleanPref(AssistantPrefs.AI, !key.isBlank());
					UiUtils.showInfo(activity.getContext(), activity.getString(
							!saved ? R.string.assistant_key_failed : key.isBlank() ?
									R.string.assistant_key_removed : R.string.assistant_key_saved));
				});
	}

	static void add(MainActivityDelegate activity, PreferenceSet parent) {
		PreferenceStore store = AssistantPrefs.store();
		PreferenceSet set = parent.subSet(o -> o.title = R.string.assistant);
		toggle(set, store, AssistantPrefs.ENABLED, R.string.assistant_enabled,
				R.string.assistant_enabled_sub);
		button(set, R.string.assistant_type, R.string.assistant_type_sub,
				activity::promptAssistantText);
		toggle(set, store, AssistantPrefs.SPEAK, R.string.assistant_speak, 0);
		toggle(set, store, AssistantPrefs.FRIENDLY, R.string.assistant_friendly, 0);
		set.addListPref(o -> {
			o.store = store;
			o.pref = AssistantPrefs.TTS_TONE;
			o.title = R.string.assistant_tone;
			o.values = new int[]{R.string.assistant_tone_normal, R.string.assistant_tone_low,
					R.string.assistant_tone_high};
			o.subtitle = R.string.string_format;
			o.formatSubtitle = true;
		});
		// The car screen offers no text fields or downloads; set these up on the phone.
		if (activity.isCarActivityNotMirror()) return;

		text(set, store, AssistantPrefs.NAME, R.string.assistant_name, R.string.assistant_name_sub);
		text(set, store, WelcomeGreeting.NAME, R.string.assistant_user_name, 0);
		toggle(set, store, AssistantPrefs.WAKE, R.string.assistant_wake, R.string.assistant_wake_sub);
		set.addListPref(o -> {
			o.store = store;
			o.pref = AssistantPrefs.MIC_SENSITIVITY;
			o.title = R.string.assistant_mic;
			o.values = new int[]{R.string.assistant_mic_normal, R.string.assistant_mic_high,
					R.string.assistant_mic_very_high};
			o.subtitle = R.string.string_format;
			o.formatSubtitle = true;
		});
		button(set, R.string.assistant_model_delete, R.string.assistant_model_delete_sub, () -> {
			store.applyBooleanPref(AssistantPrefs.WAKE, false);
			VoskModelStore.delete(activity.getContext());
		});

		text(set, store, CarMemory.CITY, R.string.assistant_city, 0);
		text(set, store, CarMemory.HOME, R.string.assistant_home, 0);
		text(set, store, CarMemory.WORK, R.string.assistant_work, 0);
		toggle(set, store, CarBriefing.ENABLED, R.string.assistant_briefing,
				R.string.assistant_briefing_sub);

		toggle(set, store, AssistantPrefs.AI, R.string.assistant_ai, R.string.assistant_ai_sub);
		button(set, R.string.assistant_key, R.string.assistant_key_sub, () -> enterKey(activity));
		button(set, R.string.assistant_test, R.string.assistant_test_sub,
				() -> activity.submitAssistantText("Merhaba, beni duyuyor musun?"));
		button(set, R.string.assistant_live, R.string.assistant_live_sub, activity::startLiveAssistant);
		toggle(set, store, AssistantPrefs.SEARCH, R.string.assistant_search,
				R.string.assistant_search_sub);
		set.addListPref(o -> {
			o.store = store;
			o.pref = AssistantPrefs.LIVE_VOICE;
			o.title = R.string.assistant_voice;
			o.values = new int[]{R.string.assistant_voice_puck, R.string.assistant_voice_charon,
					R.string.assistant_voice_kore, R.string.assistant_voice_fenrir,
					R.string.assistant_voice_aoede, R.string.assistant_voice_zephyr};
			o.subtitle = R.string.string_format;
			o.formatSubtitle = true;
		});
		text(set, store, AssistantPrefs.TEXT_MODEL, R.string.assistant_text_model, 0);
		text(set, store, AssistantPrefs.LIVE_MODEL, R.string.assistant_live_model, 0);
	}

	private static void toggle(PreferenceSet set, PreferenceStore store,
			PreferenceStore.Pref<me.aap.utils.function.BooleanSupplier> pref, int title, int sub) {
		set.addBooleanPref(o -> {
			o.store = store;
			o.pref = pref;
			o.title = title;
			if (sub != 0) o.subtitle = sub;
		});
	}

	private static void text(PreferenceSet set, PreferenceStore store,
			PreferenceStore.Pref<Supplier<String>> pref, int title, int sub) {
		set.addStringPref(o -> {
			o.store = store;
			o.pref = pref;
			o.title = title;
			if (sub != 0) o.hint = sub;
			o.trim = true;
			o.storeOnSubmit = true;
			o.submitOnEnter = true;
			o.imeOptions = EditorInfo.IME_ACTION_DONE;
			o.inputType = InputType.TYPE_CLASS_TEXT;
		});
	}

	private static void button(PreferenceSet set, int title, int sub, Runnable click) {
		set.addButton(o -> {
			o.title = title;
			o.subtitle = sub;
			o.onClick = click::run;
		});
	}
}
