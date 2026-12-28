package me.aap.fermata.ui.voice;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import me.aap.fermata.route.Destination;

/**
 * What the driver wants from the car screen, from one spoken Turkish sentence: another app, channel or
 * station, the next song, or a route. Sentences that are none of this give null and stay with the
 * assistant, which can also answer questions.
 */
public final class CarSpeech {
	public enum Kind {
		/** One of the keys of the car screen; the text is its name in {@link #APPS}. */
		APP,
		NEWS,
		/** A channel or a station, whichever carries the name. */
		NAME,
		CHANNEL, STATION, NEXT, PREVIOUS, PAUSE, PLAY, BACK,
		/** Leaves the open app; the text is its name in {@link #APPS}. */
		CLOSE,
		/** Words to look for on YouTube or YouTube Music. */
		YOUTUBE, MUSIC,
		ROUTE, HOME, WORK, NEARBY, MAP,
		/** Somewhere, without saying where: the list of places. */
		WHERE,
		/** The place was the wrong one, or the others are wanted. */
		SUGGEST
	}

	/**
	 * @param sure false for a bare name: only an exact channel or station answers to it
	 * @param verb what to do with it, empty when it was not said
	 */
	public record Order(@NonNull Kind kind, @NonNull String text, boolean sure, @NonNull String verb) {
		static Order of(Kind kind) {
			return new Order(kind, "", true, "");
		}

		static Order of(Kind kind, String text) {
			return new Order(kind, text.trim(), true, "");
		}

		/** To be looked for, not to be opened at once. */
		public boolean isSearch() {
			return verb.equals("ara") || verb.equals("arat") || verb.equals("bul");
		}

		public boolean isSong() {
			return verb.equals("çal") || verb.equals("dinle");
		}
	}

	private static final Locale TR = Locale.forLanguageTag("tr");
	/** Spoken names, written as {@link Destination#fold} writes them, to the key they mean. */
	private static final Map<String, String> APPS = new LinkedHashMap<>();

	static {
		app("tv", "tv", "televizyon", "tivi", "canli tv", "canli yayin", "kanallar", "kanal listesi");
		app("radio", "radyo", "radio", "radyolar", "radyo listesi", "istasyonlar");
		app("music", "youtube muzik", "youtube music", "yutup muzik", "yutub muzik", "yt music", "yt muzik",
				"muzik", "muzikler", "sarkilar");
		app("youtube", "youtube", "you tube", "yutup", "yutub", "yutube", "yt");
		app("netflix", "netflix", "netfiliks", "netfliks");
		app("prime", "prime video", "amazon prime video", "amazon prime", "prime", "amazon", "praym",
				"praym video", "amazon video");
		app("tvplus", "tv plus", "tvplus", "tv artı", "tv arti", "tivi plas", "tv plas", "turkcell tv",
				"turkcell tv plus");
		app("bein", "bein", "bein connect", "be in connect", "bein konnekt", "bin connect", "bi in connect",
				"bein sports", "digiturk");
		app("map", "harita", "haritalar", "google haritalar", "google maps", "maps", "navigasyon");
		app("home", "ana ekran", "ana sayfa", "ana menu", "yol", "yol ekrani", "araba ekrani");
	}

	private static void app(String key, String... names) {
		for (String n : names) APPS.put(Destination.fold(n), key);
	}

	private static final Pattern NEXT = Pattern.compile("^(?:(?:bir )?(?:sonraki|sıradaki|öteki|diğer|başka)" +
			"(?: (?:bir )?(?:parça|şarkı|müzik|kanal|istasyon|radyo|video|yayın|bölüm)\\S*)?" +
			"(?: (?:geç|aç|çal|oynat|gel|koy)\\S*(?: \\S+)?)?|" +
			"(?:bu )?(?:şarkıyı|parçayı|müziği|kanalı|istasyonu|radyoyu|videoyu) (?:değiştir|geç|atla)\\S*|" +
			"(?:bunu |şunu |onu )?(?:geç|atla|değiştir)|ileri|next)$");
	private static final Pattern PREVIOUS = Pattern.compile("^(?:(?:bir )?(?:önceki|evvelki)" +
			"(?: (?:parça|şarkı|müzik|kanal|istasyon|radyo|video|yayın|bölüm)\\S*)?" +
			"(?: (?:geç|aç|çal|oynat|dön|koy)\\S*(?: \\S+)?)?|(?:şarkıyı|parçayı) (?:geri al|başa al)\\S*)$");
	private static final String SOUND = "(?:müziği|şarkıyı|parçayı|radyoyu|televizyonu|tv'?y?i|videoyu|filmi|" +
			"diziyi|yayını|kanalı|bunu|onu)";
	private static final Pattern PAUSE = Pattern.compile("^(?:" + SOUND + " )?(?:durdur|duraklat|kapat|" +
			"sustur|beklet)\\S*(?: \\S+)?$|^(?:dur|sus|bekle|stop|pause|kapat)$");
	private static final Pattern PLAY = Pattern.compile("^(?:" + SOUND + " )?(?:devam(?: et\\S*)?|" +
			"kald[ıi]ğı\\S? yerden devam(?: et\\S*)?|yeniden başlat|sürdür)$|^(?:oynat|başlat|çal|play)$");
	private static final Pattern BACK = Pattern.compile("^(?:geri|geriye)(?: (?:dön|git|gel|çık)\\S*)?$|^çık$");
	private static final Pattern NEWS = Pattern.compile("^(?:son dakika )?haber(?:ler)?(?:i|e|leri|lere|lerini)?" +
			"(?: kanal(?:ı|ını|ına|lar\\S*)?)?$|^son dakika$");

	private static final String GO = "(?:git|gidel|gidiyo|gidece|gidi|gide|götür|sür|yola çık|yol al|yol aç|rota|yönlen|yönel|" +
			"ulaş|uğra|varmak|varal|varaca|bırak)";
	/** Said before the sentence itself. */
	private static final Pattern BEFORE = Pattern.compile("^(?:(?:ben|biz|şimdi|önce|sonra|hadi|haydi|hayır|yok|kanka|kankam|" +
			"tamam|lütfen|bir de|bi|artık|buradan|bugün|acaba|peki|e) )+");
	private static final Pattern TARGET = Pattern.compile("^(?:rotay[ıi]|rotamız[ıi]?|hedef(?:i|im|imiz)?|istikamet(?:im|imiz)?|" +
			"yönü?(?:müzü?|mü)?|yolu(?:muzu?)?|gideceğim(?:iz)? yer|varış(?: noktası| yeri)?|yeni (?:adres|konum|hedef|rota)|" +
			"adres(?:i|im|imiz)?|konum(?:u|um|umuz)?) (.+?)(?: (?:çevir|değiştir|yap|al|olsun|ayarla|gir|yaz|kur|seç)\\S*(?: \\S+)?)?$");
	/** Pointing at a place is no name of one. */
	private static final Pattern SOMEWHERE = Pattern.compile("^(?:(?:şu|bu|o)?ra(?:ya|sı|sına|dan)|(?:bir|başka(?: bir)?|şu|bu|o) " +
			"(?:yer|adres|konum)(?:e|i|a|u)?|yere?|nereye|yola|yol|konuma|adrese|bir yerlere)$");
	private static final Pattern START = Pattern.compile("^(?:yola çık\\S*|gidel\\S*|yolculuk başla\\S*|nereye gid\\S*)$");
	private static final String PLACES = "(?:öneri|seçenek|konum|adres|yer|sonuç|alternatif)";
	private static final String PICK = "(?:bana |diğer |başka |bütün |yakındaki )?" + PLACES + "(?:ler|lar)?(?:i|ı|ini|ını|u|im|imi)?" +
			" (?:getir|göster|aç|ver|listele|sırala|çıkar|bak|söyle)\\S*(?: \\S+)?";
	private static final Pattern SUGGEST = Pattern.compile("^(?:" +
			"(?:bu |burası |orası |şurası )?(?:yanlış|hatalı)(?: (?:bura|ora|şura|yer|adres|konum|yol|rota|oldu|buldun|gidiyo)\\S*)*(?: " + PICK + ")?|" +
			"(?:bu(?:rası)?|ora(?:sı)?|şurası|bu yer|bu adres|bu konum) (?:değil|yanlış|olmadı)(?: \\S+)?(?: " + PICK + ")?|" +
			"(?:yanlış \\S+ )?" + PICK + "|" +
			"(?:başka|diğer|öteki) " + PLACES + "\\S*(?: \\S+){0,2}|" + PLACES + "ler|öneriler|konumlar|adresler|seçenekler)$");


	private static final Pattern ROUTE = Pattern.compile("^(?:beni |bizi |hadi )?(.+?) " + GO + "\\S*(?: \\S+){0,2}$");
	private static final Pattern HOW = Pattern.compile(
			"^(.+?) nasıl (?:gider|gidil|gide)\\S*$|^(.+?)(?: için)? (?:yol tarifi|navigasyon|rota|yol)" +
					"(?: (?:ver|al|aç|göster|başlat|kur|oluştur|çiz|yap)\\S*(?: \\S+)?)$");
	private static final Pattern MAP_FIRST = Pattern.compile(
			"^(?:navigasyon(?:u|da|a|dan)?|yol tarifi|rota|harita(?:da|lar|larda|dan|ya)?|" +
					"google (?:haritalar|harita|maps)(?:'?da|'?dan|'?ta)?)(?: ile)? (.+?)" +
					"(?: (?:ver|aç|başlat|ara|bul|git|göster|kur|oluştur|gir)\\S*(?: \\S+)?)?$");
	private static final Pattern MAP_LAST = Pattern.compile(
			"^(.+?) (?:haritada|haritalarda|navigasyonda|navigasyona)(?: (?:ara|bul|aç|göster|başlat|yaz|gir)\\S*(?: \\S+)?)?$");
	private static final Pattern NEAR = Pattern.compile(
			"^(?:bana )?(?:en yakın(?:daki)?|yakındaki|yakınlardaki|yakınlarda|yakında|buralarda)(?: bir)? (.+?)" +
					"(?: (?:" + GO + "|bul|ara|aç|göster|nerede|var mı|lazım)\\S*(?: \\S+)?)?$");
	private static final Pattern IS_HOME = Pattern.compile("^(?:ev|eve|evim|evime|evimize|ev adresi(?:me|ne)?)$");
	private static final Pattern IS_WORK = Pattern.compile("^(?:iş|işe|işim|işime|iş ?yeri(?:me|ne)?|iş adresi(?:me|ne)?)$");

	private static final Pattern ON_YOUTUBE = Pattern.compile(
			"^(?:(.+?) )?(youtube müzik|youtube music|yutup müzik|youtube|yutup|yutub)'?(?:d[ae]n?|t[ae]n?|y?[ae])(?: (.+?))?$");
	private static final Pattern APP_FIRST = Pattern.compile(
			"^(youtube müzik|youtube music|yutup müzik|youtube|yutup|yutub) (.+)$");
	private static final Pattern SONG = Pattern.compile(
			"^(.+?) (?:şarkı|parça|albüm|türkü|müzik|çalma liste)(?:sı|sını|yı|ı|si|sini|ü|ünü|sü|sünü|leri|lerini|ları|larını|ler|lar)?$");
	private static final Pattern VIDEO = Pattern.compile("^(.+?) video(?:su|sunu|yu|ları|larını|lar)?$");
	private static final Pattern RADIO = Pattern.compile("^(?:radyo|radyoda|radyodan) (.+)$|^(.+?) radyo(?:su|sunu|suna|sunda)$");
	private static final Pattern FM = Pattern.compile("^(.+ fm)(?:'?\\S{0,3})?$");
	private static final Pattern TV = Pattern.compile(
			"^(?:tv|televizyon)'?(?:d[ae]|d[ae]n)? (.+)$|^(.+?) kanal(?:ı|ını|ına|ında)$");
	/** Typing and scanning are other words for looking something up. */
	private static final Pattern WRITE = Pattern.compile(" (?:yaz|tara|arat|search et)(?:sana|ar mısın|abilir misin|ın|)$");
	private static final Pattern STOPS = Pattern.compile("^(?:kapat|durdur|sustur|bitir|duraklat|beklet)$");
	/** Small talk and questions: never the name of a channel. */
	private static final Pattern QUESTION = Pattern.compile("(?:^|.* )(?:nasıl|nasılsın|nerede|nereye|nereden|kaç|kaçta|ne|neden|" +
			"niye|niçin|kim|kimdir|hangi|hangisi|nedir|mi|mı|mu|mü|misin|mısın|musun|müsün|anlat|söyle|oku|hesapla|çevir|" +
			"edelim|konuşalım|teşekkürler|teşekkür|sağol|evet|hayır|tamam|merhaba|selam|günaydın|zaman|sence)(?: .*|$)");
	/** Never a place, however they are said. */
	private static final Pattern NOT_A_PLACE = Pattern.compile(
			"^(?:hava|saat|hoşuma|ileri|geri|başa|sona|uyumaya|yemeğe|şarkı|müzik|video|kanal|sesi?).*");

	private CarSpeech() {
	}

	@Nullable
	public static Order understand(@Nullable String phrase) {
		String t = TurkishVoiceUnderstanding.clean(phrase);
		if (t.isEmpty() || t.contains("kaydet") || t.startsWith("altyazı") || t.startsWith("ses ") ||
				t.startsWith("sesi") || t.contains("masraf")) return null;
		t = WRITE.matcher(t).replaceFirst(" ara");
		if (NEXT.matcher(t).matches()) return Order.of(Kind.NEXT);
		if (PREVIOUS.matcher(t).matches()) return Order.of(Kind.PREVIOUS);
		if (PAUSE.matcher(t).matches()) return Order.of(Kind.PAUSE);
		if (PLAY.matcher(t).matches()) return Order.of(Kind.PLAY);
		if (BACK.matcher(t).matches()) return Order.of(Kind.BACK);
		if (SUGGEST.matcher(BEFORE.matcher(t).replaceFirst("")).matches()) return Order.of(Kind.SUGGEST);

		String[] said = TurkishVoiceUnderstanding.split(t);
		String content = (said == null) ? t : said[0];
		String verb = (said == null) ? "" : said[1];
		if (!verb.equals("ara") && !verb.equals("bul")) {
			String app = app(content);
			if (app != null) return STOPS.matcher(verb).matches() ? Order.of(Kind.CLOSE, app) :
					"map".equals(app) ? Order.of(Kind.MAP) : Order.of(Kind.APP, app);
		}
		if (NEWS.matcher(content).matches()) return Order.of(Kind.NEWS);

		Order route = route(t);
		if (route != null) return route;
		if (verb.isEmpty()) {
			// "Kral FM", "TRT 1": just the name; anything longer is a question or small talk.
			return (t.split(" ").length <= 4) && !QUESTION.matcher(t).matches() ? new Order(Kind.NAME, name(t), false, "") : null;
		}
		Order o = media(content, verb);
		return (o == null) ? null : new Order(o.kind, o.text, o.sure, verb);
	}

	@Nullable
	private static String app(String said) {
		String content = said.replace("+", " plus");
		String key = APPS.get(Destination.fold(content));
		if (key != null) return key;
		String plain = content.replaceAll("'\\S{1,4}$", "");
		key = APPS.get(Destination.fold(plain));
		if (key != null) return key;
		// "televizyonu", "radyoya", "netflixe": the ending without an apostrophe
		String f = Destination.fold(content);
		for (Map.Entry<String, String> e : APPS.entrySet()) {
			if (f.startsWith(e.getKey()) && f.substring(e.getKey().length())
					.matches("(?:y?[aeiu]|n[iu]|l?ar[ia]?|l?er[ie]?|d[ae]|yi|yu)")) return e.getValue();
		}
		return null;
	}

	@Nullable
	private static Order route(String said) {
		String t = BEFORE.matcher(said).replaceFirst("");
		if (START.matcher(t).matches()) return Order.of(Kind.WHERE);
		Matcher m = NEAR.matcher(t);
		if (m.matches()) {
			return Order.of(Kind.NEARBY, kind(m.group(1)));
		}
		String place = null;
		if ((m = HOW.matcher(t)).matches()) place = (m.group(1) != null) ? m.group(1) : m.group(2);
		else if ((m = MAP_LAST.matcher(t)).matches()) place = m.group(1);
		else if ((m = MAP_FIRST.matcher(t)).matches()) place = m.group(1);
		else if ((m = TARGET.matcher(t)).matches()) place = m.group(1);
		else if ((m = ROUTE.matcher(t)).matches()) place = m.group(1);
		if (place == null) return null;
		place = place.replaceAll("^(?:beni|bizi|bana) ", "").replaceAll(" (?:için|doğru|kadar)$", "").trim();
		place = BEFORE.matcher(place).replaceFirst("");
		if (SOMEWHERE.matcher(place).matches()) return Order.of(Kind.WHERE);
		if (IS_HOME.matcher(place).matches()) return Order.of(Kind.HOME);
		if (IS_WORK.matcher(place).matches()) return Order.of(Kind.WORK);
		String app = app(place);
		if (app != null) return "map".equals(app) ? Order.of(Kind.MAP) : Order.of(Kind.APP, app);
		if (NEWS.matcher(place).matches()) return Order.of(Kind.NEWS);
		place = place.replaceFirst("^(?:aç|başlat|ver) ", "");
		if ((place.length() < 2) || NOT_A_PLACE.matcher(place).matches()) return null;
		// "Eczaneye git" means the next one, not a place of that name.
		if (!place.contains(" ")) {
			String f = Destination.fold(place);
			for (String[] k : KINDS) if (f.startsWith(k[0]) && (f.length() <= k[0].length() + 6)) return Order.of(Kind.NEARBY, k[1]);
		}
		return Order.of(Kind.ROUTE, place);
	}

	/** The usual places in the words the map app knows best; others as they were said. */
	private static String kind(String said) {
		String f = Destination.fold(said);
		for (String[] k : KINDS) if (f.contains(k[0])) return k[1];
		return said.replaceAll("'[a-zçğıöşü]{1,5}$", "");
	}

	private static final String[][] KINDS = {{"nobetci", "nöbetçi eczane"}, {"eczane", "eczane"},
			{"sarj", "elektrikli araç şarj istasyonu"}, {"benzin", "benzin istasyonu"},
			{"petrol", "benzin istasyonu"}, {"akaryakit", "benzin istasyonu"}, {"mazot", "benzin istasyonu"},
			{"otopark", "otopark"}, {"park yeri", "otopark"}, {"acil", "acil servis"}, {"hastane", "hastane"},
			{"atm", "atm"}, {"bankamatik", "atm"}, {"market", "market"}, {"lokanta", "restoran"},
			{"restoran", "restoran"}, {"yemek", "restoran"}, {"kafe", "kafe"}, {"kahve", "kafe"},
			{"lastik", "lastikçi"}, {"servis", "oto servis"}, {"cami", "cami"}, {"mescit", "cami"},
			{"avm", "avm"}, {"tuvalet", "tuvalet"}, {"polis", "polis merkezi"}, {"otel", "otel"}};

	@Nullable
	private static Order media(String content, String verb) {
		if (content.isEmpty()) return null;
		boolean look = verb.equals("ara") || verb.equals("bul") || verb.equals("arat");
		Matcher m = ON_YOUTUBE.matcher(content);
		if (m.matches()) {
			String q = join(m.group(1), m.group(3));
			boolean music = m.group(2).contains(" ");
			if (q.isEmpty()) return Order.of(Kind.APP, music ? "music" : "youtube");
			return Order.of(music ? Kind.MUSIC : Kind.YOUTUBE, query(q));
		}
		if ((m = APP_FIRST.matcher(content)).matches()) {
			return Order.of(m.group(1).contains(" ") ? Kind.MUSIC : Kind.YOUTUBE, query(m.group(2)));
		}
		if ((m = VIDEO.matcher(content)).matches()) return Order.of(Kind.YOUTUBE, query(m.group(1)));
		if ((m = SONG.matcher(content)).matches()) return Order.of(Kind.MUSIC, query(m.group(1)));
		if ((m = RADIO.matcher(content)).matches()) {
			return Order.of(Kind.STATION, name((m.group(1) != null) ? "radyo " + m.group(1) : m.group(2)));
		}
		if ((m = FM.matcher(content)).matches()) return Order.of(Kind.STATION, m.group(1));
		if ((m = TV.matcher(content)).matches()) {
			String number = (m.group(1) == null) ? "" : name("kanal " + m.group(1)).replaceFirst("^kanal ", "");
			// "TV sekiz" is the channel TV8.
			if (number.matches("\\d{1,2}(?: buçuk|,5|\\.5)?")) return Order.of(Kind.CHANNEL, "tv" + number);
			return Order.of(Kind.CHANNEL, name((m.group(1) != null) ? m.group(1) : m.group(2)));
		}
		// "annemi ara" is a call and stays with the assistant.
		if (look) return content.matches("annem.*|babam.*|eşim.*|karım.*|kocam.*|[0-9 +]+.*") ? null :
				Order.of(Kind.YOUTUBE, query(content));
		return Order.of(Kind.NAME, name(content));
	}

	/** What a channel or station is called: "show tv'yi" is "show tv", "trt bir" is "trt 1". */
	static String name(String text) {
		return TurkishVoiceUnderstanding.digits(TurkishVoiceUnderstanding.stripCase(text.trim())).trim();
	}

	private static String query(String text) {
		return text.replaceAll("'[a-zçğıöşü]{1,5}$", "").trim();
	}

	private static String join(@Nullable String a, @Nullable String b) {
		return (((a == null) ? "" : a) + ' ' + ((b == null) ? "" : b)).trim();
	}

	/**
	 * How well a name fits a channel or station, 0 for not at all. An exact name wins over one that only
	 * begins alike, so that "trt haber" never plays "trt 1".
	 */
	public static int fit(@NonNull String asked, @NonNull String listed) {
		String a = plain(asked);
		String b = plain(listed);
		if (a.isEmpty() || b.isEmpty()) return 0;
		if (a.equals(b)) return 100;
		String as = a.replace(" ", "");
		String bs = b.replace(" ", "");
		if (as.equals(bs)) return 95;
		String al = light(a);
		String bl = light(b);
		if (!al.isEmpty() && al.equals(bl)) return 90;
		// Every word that was said is there.
		int hit = 0;
		String[] words = al.isEmpty() ? a.split(" ") : al.split(" ");
		String in = ' ' + b + ' ';
		for (String w : words) if (in.contains(' ' + w + ' ')) hit++;
		if (hit == words.length) return Math.max(60, 80 - 4 * (b.split(" ").length - words.length));
		if ((as.length() >= 5) && (distance(as, bs) <= Math.max(1, as.length() / 6))) return 55;
		return 0;
	}

	private static String plain(String name) {
		return Destination.fold(name.toLowerCase(TR).replace("a.ş", " "));
	}

	/** Without the words that people add or leave out. */
	private static String light(String name) {
		return (' ' + name + ' ').replaceAll(" (?:tv|televizyonu?|kanali?|radyo(?:su)?|fm|hd|canli|yayin) ", " ")
				.replaceAll(" (?:tv|televizyonu?|kanali?|radyo(?:su)?|fm|hd|canli|yayin) ", " ")
				.replaceAll("\\s+", " ").trim();
	}

	private static int distance(String a, String b) {
		int[] row = new int[b.length() + 1];
		for (int j = 0; j <= b.length(); j++) row[j] = j;
		for (int i = 1; i <= a.length(); i++) {
			int last = row[0];
			row[0] = i;
			for (int j = 1; j <= b.length(); j++) {
				int up = row[j];
				row[j] = Math.min(Math.min(row[j], row[j - 1]) + 1, last + ((a.charAt(i - 1) == b.charAt(j - 1)) ? 0 : 1));
				last = up;
			}
		}
		return row[b.length()];
	}
}
