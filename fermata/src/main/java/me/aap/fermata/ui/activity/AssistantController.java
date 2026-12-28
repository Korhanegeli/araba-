package me.aap.fermata.ui.activity;

import static android.Manifest.permission.RECORD_AUDIO;
import static android.content.pm.PackageManager.PERMISSION_GRANTED;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.core.content.ContextCompat;

import com.google.android.material.textview.MaterialTextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

import me.aap.fermata.R;
import me.aap.fermata.assistant.AssistantKeys;
import me.aap.fermata.assistant.AssistantPrefs;
import me.aap.fermata.assistant.AssistantReplies;
import me.aap.fermata.assistant.AssistantSpeaker;
import me.aap.fermata.assistant.CarBriefing;
import me.aap.fermata.assistant.CarCommand;
import me.aap.fermata.assistant.CarIntents;
import me.aap.fermata.assistant.CarMemory;
import me.aap.fermata.assistant.CarPlaces;
import me.aap.fermata.assistant.Quiz;
import me.aap.fermata.assistant.Tales;
import me.aap.fermata.assistant.TripCost;
import me.aap.fermata.assistant.ConversationPolicy;
import me.aap.fermata.assistant.GeminiLive;
import me.aap.fermata.assistant.GeminiText;
import me.aap.fermata.assistant.VoskModelStore;
import me.aap.fermata.assistant.VoskWakeListener;
import me.aap.fermata.assistant.WakeWord;
import me.aap.fermata.assistant.Weather;
import me.aap.fermata.route.CarRoutes;
import me.aap.fermata.ui.fragment.CinemaOverlay;
import me.aap.fermata.ui.voice.VoiceCommandOutcome;
import me.aap.fermata.ui.voice.VoiceIntent;
import me.aap.utils.log.Log;
import me.aap.utils.pref.PreferenceStore;
import me.aap.utils.ui.UiUtils;

/**
 * The assistant around the existing voice commands: wake word, spoken replies, follow-up
 * listening, typed input and the optional AI. Commands themselves stay with
 * {@link VoiceCommandHandler} and work without a network or key. The wake word listens only
 * while this host is in the foreground. Main thread only.
 */
final class AssistantController {
	private static final ExecutorService NETWORK = Executors.newCachedThreadPool();
	private final Handler main = new Handler(Looper.getMainLooper());
	private final MainActivityDelegate activity;
	private final Runnable listen;
	private final Predicate<String> command;
	private final GeminiText chat = new GeminiText();
	private final Runnable updateWake = this::updateWake;
	private final PreferenceStore.Listener prefsListener;
	private AssistantSpeaker speaker;
	private VoskWakeListener wake;
	private GeminiLive live;
	private boolean resumed;
	private boolean recognizing;
	private boolean wakeFailed;
	private boolean permissionAsked;
	private boolean unknownNameReported;
	private int followUps;
	private int request;
	/** The question Google is thinking about; asked again, it goes on instead of starting anew. */
	@Nullable private String asking;
	private int askingRequest;
	@Nullable private Toast thinking;
	private final Runnable remind = this::showThinking;
	@Nullable private Quiz quiz;
	/** Child mode asked what to play; the next words answer that. */
	private long childUntil;
	/** The question the next utterance answers: a note's text or the weather city. */
	private CarCommand.Type pending;
	private long pendingUntil;

	/**
	 * @param listen  starts one voice recognition without resetting the conversation
	 * @param command runs an app command and tells whether it was understood
	 */
	AssistantController(MainActivityDelegate activity, Runnable listen, Predicate<String> command) {
		this.activity = activity;
		this.listen = listen;
		this.command = command;
		prefsListener = (store, prefs) -> {
			if (prefs.contains(AssistantPrefs.WAKE) || prefs.contains(AssistantPrefs.NAME) ||
					prefs.contains(AssistantPrefs.MIC_SENSITIVITY) ||
					prefs.contains(AssistantPrefs.ENABLED)) {
				wakeFailed = false;
				permissionAsked = false;
				unknownNameReported = false;
				stopWake();
				main.post(updateWake);
			}
		};
	}

	/** Replies and follow-ups are Turkish, so they are used only for Turkish voice control. */
	boolean isActive() {
		return AssistantPrefs.store().getBooleanPref(AssistantPrefs.ENABLED) &&
				activity.getPrefs().getVoiceControlLang(activity).startsWith("tr");
	}

	void onHostResumed() {
		if (resumed) return;
		resumed = true;
		AssistantPrefs.store().addBroadcastListener(prefsListener);
		main.postDelayed(updateWake, 1000);
	}

	void onHostPaused() {
		if (resumed) AssistantPrefs.store().removeBroadcastListener(prefsListener);
		resumed = false;
		recognizing = false;
		request++;
		main.removeCallbacks(updateWake);
		asking = null;
		hideThinking();
		stopWake();
		stopLive();
		if (speaker != null) speaker.close();
	}

	/** The user started a new interaction: forget the previous follow-up chain. */
	void reset() {
		followUps = 0;
		request++;
		stopLive();
	}

	void onRecognitionStarting() {
		recognizing = true;
		main.removeCallbacks(updateWake);
		stopWake();
		if (speaker != null) speaker.stop();
	}

	void onRecognitionEnded() {
		recognizing = false;
		scheduleWake();
	}

	/** Removes the wake phrase from what the recognizer heard. */
	List<String> prepare(List<String> results) {
		if (!isActive()) return results;
		List<String> out = new ArrayList<>(results.size());
		for (String r : results) {
			if (r == null) continue;
			String s = WakeWord.strip(r, name());
			if (!s.isEmpty()) out.add(s);
		}
		return out;
	}

	/** The next words belong to a question of the assistant, not to the car screen. */
	boolean expectsAnswer() {
		long now = System.currentTimeMillis();
		return isActive() && (((quiz != null) && quiz.isActive(now)) || (now < childUntil) ||
				((pending != null) && (now < pendingUntil)));
	}

	/** Handles conversation phrases that are not app commands. Returns true when consumed. */
	boolean intercept(List<String> results, boolean typed) {
		if (!isActive()) return false;
		if (results.isEmpty()) {
			// Only the name was said.
			reply(replies().wake(), typed, ConversationPolicy.MAX_OFFLINE_FOLLOW_UPS);
			return true;
		}
		String first = results.get(0);
		if ((quiz != null) && quiz.isActive(System.currentTimeMillis())) {
			say(quiz.answer(results, System.currentTimeMillis()), typed);
			return true;
		}
		if (System.currentTimeMillis() < childUntil) {
			childUntil = 0;
			String choice = WakeWord.normalize(first);
			if (choice.startsWith("masal")) {
				tellTale();
				return true;
			}
			if (choice.startsWith("ninni")) return childPlay("ninni çal", typed);
			if (choice.contains("radyo")) return childPlay("radyo çocuk", typed);
		}
		if (ConversationPolicy.isEndOfConversation(first)) {
			followUps = 0;
			chat.reset();
			reply(replies().goodbye(), typed, 0);
			return true;
		}
		if (ConversationPolicy.isLiveRequest(first)) {
			// The recognition panel closes itself after a second; open ours after that.
			main.postDelayed(() -> {
				if (resumed) startLive();
			}, 1200);
			return true;
		}
		CarCommand.Type asked = takePending();
		if (asked == CarCommand.Type.NOTE_ADD) {
			CarMemory.addNote(first);
			reply("Not aldım: " + first, typed, 0);
			return true;
		}
		if (asked == CarCommand.Type.WEATHER) {
			String city = WakeWord.normalize(first);
			CarMemory.set(CarMemory.CITY, city);
			weather(city, false, typed);
			return true;
		}
		for (String r : results) {
			String place = CarPlaces.match(r, CarPlaces.all().keySet());
			if (place != null) {
				goTo(CarPlaces.all().get(place), place, typed);
				return true;
			}
			CarCommand c = CarCommand.parse(r);
			if ((c != null) && run(c, typed)) return true;
		}
		return false;
	}

	/** Runs an action asked for by the live model, without speaking over it. */
	boolean runSilently(String text) {
		CarCommand c = CarCommand.parse(text);
		if (c == null) return false;
		switch (c.type) {
			case NAVIGATE:
				return drive(c.text, false) || CarIntents.navigate(c.text);
			case NAVIGATE_HOME:
				return navigateSaved(CarMemory.get(CarMemory.HOME));
			case NAVIGATE_WORK:
				return navigateSaved(CarMemory.get(CarMemory.WORK));
			case NEARBY:
				return CarIntents.search(c.text);
			case DIAL_NUMBER:
				return CarIntents.dial(c.phone);
			case DIAL_NAME: {
				String phone = CarMemory.phone(c.text);
				return (phone != null) && CarIntents.dial(phone);
			}
			case TIMER:
				return CarIntents.timer(c.value, c.text);
			case ALARM:
				return !laterToday(c) && CarIntents.alarm(c.value, c.text);
			case PARK_SAVE:
				saveParking(c.text);
				return true;
			case NOTE_ADD:
				if (c.text.isEmpty()) return false;
				CarMemory.addNote(c.text);
				return true;
			default:
				return false;
		}
	}

	void startQuiz(boolean typed) {
		if (!isActive()) {
			UiUtils.showInfo(activity.getContext(), "Sesli yarışma için ayarlardan asistan " +
					"cevaplarını açın ve ses dilini Türkçe yapın.");
			return;
		}
		pauseMedia();
		quiz = new Quiz(new Random(), System.currentTimeMillis());
		say("Yarışma başlıyor. Bitirmek için bitir de. " + quiz.question(), typed);
	}

	/** Speaks and, after a question, listens again however long the quiz has run. */
	private void say(String text, boolean typed) {
		followUps = 0;
		if (typed) UiUtils.showInfo(activity.getContext(), text);
		reply(text, false, 1);
	}

	/** Audio first: any picture stops, then a tale, own lullaby files or children's radio. */
	void startChildMode(boolean typed) {
		pauseMedia();
		childUntil = System.currentTimeMillis() + 60_000L;
		say("Çocuk modu. Masal, ninni, yoksa çocuk radyosu mu?", typed);
	}

	void tellTale() {
		pauseMedia();
		followUps = 0;
		reply(Tales.any(new Random()), false, 0);
	}

	private boolean childPlay(String phrase, boolean typed) {
		if (!command.test(phrase)) reply("Bunu bulamadım.", typed, 0);
		return true;
	}

	private void pauseMedia() {
		if (activity.getMediaSessionCallback().isPlaying()) activity.getMediaSessionCallback().onPause();
	}

	private boolean navigateSaved(String address) {
		return !address.isEmpty() && (drive(address, true) || CarIntents.navigate(address));
	}

	/** On the car screen the route starts in the map of Android Auto, not on the phone. */
	private boolean drive(String place, boolean exact) {
		CinemaOverlay cinema = activity.getCinema();
		if ((cinema == null) || place.isEmpty() || !CarRoutes.isPossible()) return false;
		cinema.drive(place, exact);
		return true;
	}

	private boolean run(CarCommand c, boolean typed) {
		switch (c.type) {
			case SAVE_PLACE -> {
				CarPlaces.save(c.text, c.phone);
				reply(c.text + " adresini kaydettim.", typed, 0);
			}
			case TRIP_COST -> {
				String answer = TripCost.estimate(c.value, TripCost.number(c.text));
				reply((answer != null) ? answer : "Önce ana ekrandaki Yol masrafı düğmesinden " +
						"yakıt tüketimini ve yakıt fiyatını kaydet.", typed, 0);
			}
			case CHILD_MODE -> startChildMode(typed);
			case QUIZ -> startQuiz(typed);
			case CAR_CONTROL -> reply("Kusura bakma, klima, cam, kapı gibi araç donanımlarını " +
					"kontrol edemiyorum.", typed, 0);
			case NAVIGATE -> {
				if (!drive(c.text, false)) launch(c.text.isEmpty() ? "Haritayı açıyorum." :
						c.text + " için yol tarifi açıyorum.", () -> CarIntents.navigate(c.text), typed);
			}
			case NAVIGATE_HOME -> goTo(CarMemory.get(CarMemory.HOME), "ev", typed);
			case NAVIGATE_WORK -> goTo(CarMemory.get(CarMemory.WORK), "iş", typed);
			case NEARBY -> launch("Yakındaki " + c.text + " için haritada arıyorum.",
					() -> CarIntents.search(c.text), typed);
			case SET_HOME -> {
				CarMemory.set(CarMemory.HOME, c.text);
				reply("Ev adresini kaydettim.", typed, 0);
			}
			case SET_WORK -> {
				CarMemory.set(CarMemory.WORK, c.text);
				reply("İş adresini kaydettim.", typed, 0);
			}
			case SET_CITY -> {
				CarMemory.set(CarMemory.CITY, c.text);
				reply("Hava durumu için şehrini " + c.text + " olarak kaydettim.", typed, 0);
			}
			case WEATHER -> {
				String city = c.text.isEmpty() ? CarMemory.get(CarMemory.CITY) : c.text;
				if (city.isEmpty()) ask(CarCommand.Type.WEATHER, "Hangi şehrin havasına bakayım?", typed);
				else weather(city, c.flag, typed);
			}
			case DIAL_NUMBER -> launch("Numarayı arama ekranına yazıyorum. Aramayı sen başlat.",
					() -> CarIntents.dial(c.phone), typed);
			case OPEN_DIALER -> launch("Arama ekranını açıyorum.", () -> CarIntents.dial(""), typed);
			case DIAL_NAME -> {
				String phone = CarMemory.phone(c.text);
				if (phone != null) {
					launch("Numarayı arama ekranına yazıyorum. Aramayı sen başlat.",
							() -> CarIntents.dial(phone), typed);
				} else if (c.flag) {
					reply("Bu isim için kayıtlı numara yok. \"Annemin numarası, ardından numara, " +
							"kaydet\" diyebilirsin.", typed, 0);
				} else {
					return false; // A media search such as "tarkan ara".
				}
			}
			case SAVE_CONTACT -> {
				CarMemory.saveContact(c.text, c.phone);
				reply(c.text + " için numarayı kaydettim.", typed, 0);
			}
			case PARK_SAVE -> {
				saveParking(c.text);
				reply("Park yerini kaydettim. \"Arabam nerede\" diye sorabilirsin.", typed, 0);
			}
			case PARK_ASK -> {
				String p = CarMemory.get(CarMemory.PARKING);
				reply(p.isEmpty() ? "Kayıtlı bir park yeri yok." : p, typed, 0);
			}
			case PARK_CLEAR -> {
				CarMemory.set(CarMemory.PARKING, "");
				reply("Park yerini sildim.", typed, 0);
			}
			case NOTE_ADD -> {
				if (c.text.isEmpty()) {
					ask(CarCommand.Type.NOTE_ADD, "Ne not alayım?", typed);
				} else {
					CarMemory.addNote(c.text);
					reply("Not aldım: " + c.text, typed, 0);
				}
			}
			case NOTE_READ -> {
				List<String> notes = CarMemory.notes();
				reply(notes.isEmpty() ? "Hiç notun yok." :
						notes.size() + " notun var. " + String.join(". ", notes) + ".", typed, 0);
			}
			case NOTE_CLEAR -> {
				CarMemory.clearNotes();
				reply("Notlarını sildim.", typed, 0);
			}
			case TIMER -> launch("Zamanlayıcıyı saat uygulamasında kuruyorum.",
					() -> CarIntents.timer(c.value, c.text), typed);
			case ALARM -> {
				if (laterToday(c)) {
					reply("Alarmı yalnızca bir sonraki o saate kurabiliyorum; bu, bugüne denk " +
							"geliyor. Daha sonra tekrar söyler misin", typed, 0);
				} else {
					launch(String.format(Locale.ROOT, "Saat %d:%02d için alarm kuruyorum.",
							c.value / 60, c.value % 60), () -> CarIntents.alarm(c.value, c.text), typed);
				}
			}
			case BRIEFING -> fetch(CarBriefing::text, typed);
			case TIME -> reply("Saat " + format("HH:mm") + ".", typed, 0);
			case DATE -> reply("Bugün " + format("d MMMM yyyy, EEEE") + ".", typed, 0);
		}
		return true;
	}

	private static String format(String pattern) {
		return new SimpleDateFormat(pattern, Locale.forLanguageTag("tr-TR")).format(new Date());
	}

	/** "tomorrow" at a time that has not passed yet today cannot be set through the clock app. */
	private static boolean laterToday(CarCommand c) {
		Calendar now = Calendar.getInstance();
		return c.flag &&
				(c.value > now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE));
	}

	private static void saveParking(String where) {
		CarMemory.set(CarMemory.PARKING, "Arabanı " + format("d MMMM HH:mm") + " tarihinde park " +
				"ettin" + (where.isEmpty() ? "." : ". Notun: " + where + "."));
	}

	private void goTo(String address, String what, boolean typed) {
		if (address.isEmpty()) {
			reply("Önce adresi kaydetmeliyim. \"" + what + " adresim, ardından adres, kaydet\" " +
					"diyebilirsin.", typed, 0);
		} else if (!drive(address, true)) {
			launch("Yol tarifini açıyorum.", () -> CarIntents.navigate(address), typed);
		}
	}

	/** Speaks first, because opening another app may pause this screen and cut the voice. */
	private void launch(String text, BooleanSupplier action, boolean typed) {
		boolean car = activity.isCarActivityNotMirror();
		String said = car ? text + " Telefonda açılıyor." : text;
		Runnable open = () -> {
			if (!action.getAsBoolean()) reply("Bunu açacak bir uygulama bulamadım.", typed, 0);
			else scheduleWake();
		};
		toast(said);
		if (AssistantPrefs.store().getBooleanPref(AssistantPrefs.SPEAK)) {
			stopWake();
			speaker().speak(said, open);
		} else {
			open.run();
		}
	}

	private void ask(CarCommand.Type what, String question, boolean typed) {
		pending = what;
		pendingUntil = System.currentTimeMillis() + 60_000L;
		followUps = 0;
		reply(question, typed, 1);
	}

	@Nullable
	private CarCommand.Type takePending() {
		CarCommand.Type p = (System.currentTimeMillis() < pendingUntil) ? pending : null;
		pending = null;
		return p;
	}

	private void weather(String city, boolean tomorrow, boolean typed) {
		fetch(() -> Weather.report(city, tomorrow), typed);
	}

	private void fetch(Supplier<String> source, boolean typed) {
		int id = ++request;
		toast("Bakıyorum…");
		NETWORK.execute(() -> {
			String text = source.get();
			main.post(() -> {
				if ((id != request) || !resumed) return;
				if (typed) UiUtils.showInfo(activity.getContext(), text);
				reply(text, typed, 0);
			});
		});
	}

	void onOutcome(List<String> results, @Nullable VoiceIntent intent, VoiceCommandOutcome outcome,
			boolean typed) {
		if (!isActive() || results.isEmpty() ||
				(outcome.getStatus() == VoiceCommandOutcome.Status.AWAITING_SELECTION) ||
				((intent != null) && (intent.getKind() == VoiceIntent.Kind.SELECTION))) return;
		if (outcome.isHandled()) {
			followUps = 0;
			String text = replies().done(intent);
			if (text != null) reply(text, typed, 0);
			return;
		}
		String key = aiKey();
		if (key.isEmpty()) {
			boolean question = results.get(0).trim().split("\\s+").length > 2;
			if (question && (activity.getCinema() != null)) {
				reply("Bunu cevaplamam için telefonda, Arayüz sayfasından Gemini anahtarını eklemen gerekiyor.",
						typed, 0);
			} else {
				reply(replies().notUnderstood(), typed, ConversationPolicy.MAX_OFFLINE_FOLLOW_UPS);
			}
		} else {
			ask(key, results.get(0), typed);
		}
	}

	private String aiKey() {
		return AssistantPrefs.store().getBooleanPref(AssistantPrefs.AI) ?
				AssistantKeys.get(activity.getContext()) : "";
	}

	private void ask(String key, String question, boolean typed) {
		askingRequest = ++request;
		boolean same = question.equals(asking);
		asking = question;
		showThinking();
		if (same) return;
		String model = AssistantPrefs.model(AssistantPrefs.TEXT_MODEL, GeminiText.DEFAULT_MODEL);
		String system = AssistantPrefs.systemPrompt(displayName(), AssistantPrefs.userName());
		boolean search = AssistantPrefs.store().getBooleanPref(AssistantPrefs.SEARCH);
		NETWORK.execute(() -> {
			String answer;
			boolean failed = false;
			try {
				answer = chat.ask(key, model, system, question, search);
			} catch (Exception ex) {
				Log.e("AI request failed: ", ex.getClass().getSimpleName());
				recordFailure("chat", ex);
				answer = (ex instanceof GeminiText.AiException) ? ex.getMessage() :
						"Yapay zekâ cevap veremedi.";
				failed = true;
			}
			String text = answer;
			int max = failed ? 0 : ConversationPolicy.MAX_AI_FOLLOW_UPS;
			main.post(() -> {
				if (!question.equals(asking)) return;
				asking = null;
				hideThinking();
				if ((askingRequest != request) || !resumed) return;
				if (typed) UiUtils.showInfo(activity.getContext(), text);
				reply(text, typed, max);
			});
		});
	}

	/** Stands until the answer is there: a busy Google can take half a minute. */
	private void showThinking() {
		hideThinking();
		if ((asking == null) || (askingRequest != request) || !resumed) return;
		String text = replies().thinking();
		if (activity.getCinema() != null) {
			activity.getCinema().say(text);
		} else {
			thinking = Toast.makeText(activity.getContext(), text, Toast.LENGTH_LONG);
			thinking.show();
		}
		main.postDelayed(remind, 3400);
	}

	private void hideThinking() {
		main.removeCallbacks(remind);
		if (thinking != null) thinking.cancel();
		thinking = null;
	}

	/** Says (or shows) a reply and listens again when it asked something. */
	private void reply(String text, boolean typed, int maxFollowUps) {
		boolean again = !typed && resumed &&
				ConversationPolicy.shouldListenAgain(text, followUps, maxFollowUps);
		if (again) followUps++;
		else followUps = 0;
		Runnable next = again ? this::listenNow : this::scheduleWake;
		if (!typed) toast(text);
		if (AssistantPrefs.store().getBooleanPref(AssistantPrefs.SPEAK)) {
			stopWake();
			speaker().speak(text, next);
		} else {
			if (typed) toast(text);
			// Leave time to read a question before the microphone opens.
			main.postDelayed(next, again ? 2000 : 0);
		}
	}

	private void listenNow() {
		if (!resumed) return;
		// Cancelled when recognition starts; resumes the wake word if it cannot start.
		scheduleWake();
		listen.run();
	}

	void promptTextInput(Predicate<String> submit) {
		UiUtils.queryText(activity.getContext(), R.string.assistant_type, R.drawable.keyboard)
				.onSuccess(text -> {
					if ((text != null) && !text.isBlank()) submit.test(text.trim());
				});
	}

	void startLive() {
		stopLive();
		String key = AssistantKeys.get(activity.getContext());
		if (key.isEmpty()) {
			reply("Canlı sohbet için ayarlardan kendi Gemini anahtarını eklemen gerekiyor.", false, 0);
			return;
		}
		if (!hasMicrophone()) {
			if (activity.getCinema() != null) toast(activity.getContext().getString(R.string.cinema_no_microphone));
			else UiUtils.showAlert(activity.getContext(), R.string.err_no_audio_record_perm);
			return;
		}
		stopWake();
		if (speaker != null) speaker.stop();
		boolean wasPlaying = activity.getMediaSessionCallback().isPlaying();
		if (wasPlaying) activity.getMediaSessionCallback().onPause();
		boolean[] commandRun = new boolean[1];
		MaterialTextView view = new MaterialTextView(activity.getContext());
		CinemaOverlay cinema = activity.getCinema();
		view.setText(R.string.assistant_live_connecting);
		view.setGravity(Gravity.CENTER);
		int pad = UiUtils.toIntPx(activity.getContext(), 24);
		view.setPadding(pad, pad, pad, pad);
		view.setLayoutParams(new ConstraintLayout.LayoutParams(
				activity.getResources().getDisplayMetrics().widthPixels / 2,
				ConstraintLayout.LayoutParams.WRAP_CONTENT));
		Runnable resume = () -> {
			if (wasPlaying && !commandRun[0]) activity.getMediaSessionCallback().onPlay();
			scheduleWake();
		};
		try {
			GeminiLive[] session = new GeminiLive[1];
			session[0] = new GeminiLive(key,
					AssistantPrefs.model(AssistantPrefs.LIVE_MODEL, GeminiLive.DEFAULT_MODEL),
					AssistantPrefs.liveVoice(),
					AssistantPrefs.systemPrompt(displayName(), AssistantPrefs.userName()) +
							" Kullanıcı medya ile ilgili bir şey isterse uygulama_komutu aracını kullan.",
					new GeminiLive.Listener() {
						@Override
						public void onLiveReady() {
							showLive(cinema, view, activity.getContext().getString(R.string.assistant_live_listening));
						}

						@Override
						public void onLiveTranscript(String text) {
							if (!text.isEmpty()) showLive(cinema, view, text);
						}

						@Override
						public boolean onLiveCommand(String text) {
							boolean ok = command.test(text);
							commandRun[0] |= ok;
							return ok;
						}

						@Override
						public void onLiveEnded(@Nullable String error) {
							if (live != session[0]) return;
							live = null;
							if (cinema != null) {
								cinema.say(error);
							} else {
								activity.hideActiveMenu();
								if (error != null) UiUtils.showInfo(activity.getContext(), error);
							}
							resume.run();
						}
					});
			live = session[0];
			if (cinema != null) {
				// The strip of the car screen ends the talk when it is touched.
				endLive = () -> {
					if (live != session[0]) return;
					stopLive();
					resume.run();
				};
				showLive(cinema, view, activity.getContext().getString(R.string.assistant_live_connecting));
				return;
			}
			activity.getContextMenu().show(builder -> {
				builder.setView(view);
				view.setOnClickListener(v -> activity.hideActiveMenu());
				builder.setCloseHandlerHandler(menu -> {
					if (live != session[0]) return;
					stopLive();
					resume.run();
				});
			});
		} catch (Exception ex) {
			Log.e("Failed to start the live session: ", ex.getClass().getSimpleName());
			recordFailure("live", ex);
			stopLive();
			if (cinema != null) cinema.say("Canlı sohbet başlatılamadı.");
			else UiUtils.showInfo(activity.getContext(), "Canlı sohbet başlatılamadı.");
			resume.run();
		}
	}

	@Nullable private Runnable endLive;

	private void showLive(@Nullable CinemaOverlay cinema, MaterialTextView view, String text) {
		if (cinema != null) cinema.showListening(text, endLive);
		else view.setText(text);
	}

	private void stopLive() {
		GeminiLive l = live;
		if (l == null) return;
		live = null;
		l.close();
	}

	private void scheduleWake() {
		main.removeCallbacks(updateWake);
		main.postDelayed(updateWake, 1500);
	}

	private void updateWake() {
		PreferenceStore store = AssistantPrefs.store();
		boolean wanted = resumed && !recognizing && (live == null) && !wakeFailed &&
				((speaker == null) || !speaker.isSpeaking()) &&
				store.getBooleanPref(AssistantPrefs.ENABLED) &&
				store.getBooleanPref(AssistantPrefs.WAKE) &&
				activity.getPrefs().getVoiceControlEnabledPref();
		if (!wanted) {
			stopWake();
			return;
		}
		if (wake != null) return;
		Context ctx = activity.getContext();
		if (!hasMicrophone()) {
			if (!permissionAsked && !activity.isCarActivityNotMirror()) {
				permissionAsked = true;
				activity.getAppActivity().checkPermissions(RECORD_AUDIO)
						.onCompletion((r, err) -> scheduleWake());
			}
			return;
		}
		if (!VoskModelStore.isReady(ctx)) {
			// Turning the wake word on is the consent for this one-time download.
			if (!VoskModelStore.isDownloading()) {
				toast(ctx.getString(R.string.assistant_model_downloading));
				VoskModelStore.download(ctx, error -> {
					if (error != null) wakeFailed = true;
					toast((error != null) ? error : ctx.getString(R.string.assistant_model_ready));
					scheduleWake();
				});
			} else {
				scheduleWake();
			}
			return;
		}
		String name = name();
		if (!unknownNameReported && !WakeWord.name(WakeWord.DEFAULT_NAME).equals(name) &&
				!VoskModelStore.knows(ctx, name)) {
			unknownNameReported = true;
			wakeFailed = true;
			UiUtils.showInfo(ctx, ctx.getString(R.string.assistant_name_unknown));
			return;
		}
		wake = new VoskWakeListener(VoskModelStore.dir(ctx), name,
				store.getIntPref(AssistantPrefs.MIC_SENSITIVITY), () -> {
			stopWake();
			if (!resumed || recognizing) return;
			followUps = 0;
			request++;
			String hello = replies().wake();
			toast(hello);
			if (store.getBooleanPref(AssistantPrefs.SPEAK)) speaker().speak(hello, this::listenNow);
			else listenNow();
		}, () -> {
			wake = null;
			wakeFailed = true;
			toast(ctx.getString(R.string.assistant_wake_failed));
		});
	}

	private void stopWake() {
		VoskWakeListener w = wake;
		if (w == null) return;
		wake = null;
		w.stop();
	}

	private boolean hasMicrophone() {
		return ContextCompat.checkSelfPermission(activity.getContext(), RECORD_AUDIO) ==
				PERMISSION_GRANTED;
	}

	private AssistantSpeaker speaker() {
		if (speaker == null) speaker = new AssistantSpeaker(activity.getContext());
		return speaker;
	}

	private static AssistantReplies replies() {
		return new AssistantReplies(AssistantPrefs.store().getBooleanPref(AssistantPrefs.FRIENDLY),
				AssistantPrefs.userName());
	}

	private static String name() {
		return WakeWord.name(AssistantPrefs.store().getStringPref(AssistantPrefs.NAME));
	}

	private static String displayName() {
		String n = AssistantPrefs.store().getStringPref(AssistantPrefs.NAME).trim();
		return n.isEmpty() ? WakeWord.DEFAULT_NAME : n;
	}

	private void toast(String text) {
		// A toast of the car screen would appear on the phone.
		if (activity.getCinema() != null) {
			activity.getCinema().say(text);
			return;
		}
		Toast.makeText(activity.getContext(), text, Toast.LENGTH_LONG).show();
	}

	/** Only the kind of failure is logged, never what was said or answered. */
	private static void recordFailure(String type, Throwable failure) {
		java.util.Map<String, Object> attributes = new java.util.HashMap<>(2);
		attributes.put("type", type);
		attributes.put("failure", failure.getClass().getSimpleName());
		me.aap.fermata.diagnostics.android.AndroidDiagnosticsRuntime.get().recordEssential(
				"assistant", "assistant_failed", me.aap.fermata.diagnostics.DiagnosticPriority.ERROR,
				null, attributes);
	}
}
