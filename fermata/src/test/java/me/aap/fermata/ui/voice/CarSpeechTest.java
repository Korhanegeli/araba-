package me.aap.fermata.ui.voice;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import me.aap.fermata.ui.voice.CarSpeech.Kind;
import me.aap.fermata.ui.voice.CarSpeech.Order;

public class CarSpeechTest {
	private static void is(String said, Kind kind, String text) {
		Order o = CarSpeech.understand(said);
		assertNotNull(said, o);
		assertEquals(said, kind, o.kind());
		assertEquals(said, text, o.text());
	}

	private static void none(String said) {
		Order o = CarSpeech.understand(said);
		assertTrue(said + " -> " + o, (o == null) || !o.sure());
	}

	@Test
	public void theOwnersOwnSentences() {
		is("Netflix'e geç", Kind.APP, "netflix");
		is("YouTube'a geç", Kind.APP, "youtube");
		is("haberlere geç", Kind.NEWS, "");
		is("radyoyu aç", Kind.APP, "radio");
		is("sıradaki parça", Kind.NEXT, "");
		is("Show TV kanalını aç", Kind.CHANNEL, "show tv");
		is("Kral FM radyosunu aç", Kind.STATION, "kral fm");
	}

	@Test
	public void appsInEveryForm() {
		is("netflix", Kind.APP, "netflix");
		is("netflixi aç", Kind.APP, "netflix");
		is("Netflix'i açar mısın", Kind.APP, "netflix");
		is("Amazon Prime'a geç", Kind.APP, "prime");
		is("Prime Video'yu aç", Kind.APP, "prime");
		is("TV plus'ı aç", Kind.APP, "tvplus");
		is("TV+'ı aç", Kind.APP, "tvplus");
		is("beIN Connect'i aç", Kind.APP, "bein");
		is("bein'e geç", Kind.APP, "bein");
		is("YouTube müzik aç", Kind.APP, "music");
		is("müzik aç", Kind.APP, "music");
		is("televizyonu aç", Kind.APP, "tv");
		is("televizyona geç", Kind.APP, "tv");
		is("ana ekrana dön", Kind.APP, "home");
		is("haritayı aç", Kind.MAP, "");
	}

	@Test
	public void channelsAndStations() {
		is("TRT 1'i aç", Kind.NAME, "trt 1");
		is("trt bir aç", Kind.NAME, "trt 1");
		is("Show TV'yi aç", Kind.NAME, "show tv");
		is("Kanal D'yi aç", Kind.NAME, "kanal d");
		is("ATV'ye geç", Kind.NAME, "atv");
		is("Kral FM aç", Kind.STATION, "kral fm");
		is("radyo Viva aç", Kind.STATION, "radyo viva");
		is("TRT Haber'i açar mısın", Kind.NAME, "trt haber");
		Order bare = CarSpeech.understand("Kral FM");
		assertEquals(Kind.NAME, bare.kind());
		assertEquals("kral fm", bare.text());
	}

	@Test
	public void playback() {
		for (String s : new String[]{"sıradaki şarkı", "sonraki", "sonraki kanala geç", "şarkıyı değiştir", "geç",
				"bir sonraki parçaya geç", "sıradaki"}) is(s, Kind.NEXT, "");
		for (String s : new String[]{"önceki şarkı", "bir önceki kanala dön", "önceki"}) is(s, Kind.PREVIOUS, "");
		for (String s : new String[]{"durdur", "müziği durdur", "radyoyu kapat", "sus"}) is(s, Kind.PAUSE, "");
		for (String s : new String[]{"devam et", "oynat", "müziği devam ettir"}) is(s, Kind.PLAY, "");
		is("geri dön", Kind.BACK, "");
	}

	@Test
	public void routes() {
		is("Kızılay'a git", Kind.ROUTE, "kızılay'a");
		is("Kızılay'a gidelim", Kind.ROUTE, "kızılay'a");
		is("beni Esenboğa Havalimanı'na götür", Kind.ROUTE, "esenboğa havalimanı'na");
		is("mamak devlet hastanesine git", Kind.ROUTE, "mamak devlet hastanesine");
		is("Kentpark'a nasıl giderim", Kind.ROUTE, "kentpark'a");
		is("Ulus için yol tarifi ver", Kind.ROUTE, "ulus");
		is("haritada Anıtkabir'i ara", Kind.ROUTE, "anıtkabir'i");
		is("navigasyonu Batıkent'e aç", Kind.ROUTE, "batıkent'e");
		is("Eskişehir'e rota oluştur", Kind.ROUTE, "eskişehir'e");
		is("eve git", Kind.HOME, "");
		is("beni eve götür", Kind.HOME, "");
		is("işe gidelim", Kind.WORK, "");
		is("en yakın benzinliğe git", Kind.NEARBY, "benzin istasyonu");
		is("en yakın eczane nerede", Kind.NEARBY, "eczane");
	}

	@Test
	public void routesInEveryWay() {
		is("Kızılay'a gideceğim", Kind.ROUTE, "kızılay'a");
		is("ben Kızılay'a gideceğim", Kind.ROUTE, "kızılay'a");
		is("şimdi Batıkent'e gidiyoruz", Kind.ROUTE, "batıkent'e");
		is("Kızılay'a gitmem lazım", Kind.ROUTE, "kızılay'a");
		is("hadi Anıtkabir'e uğrayalım", Kind.ROUTE, "anıtkabir'e");
		is("beni Mamak'a bırak", Kind.ROUTE, "mamak'a");
		is("Çankaya'ya yönlendir", Kind.ROUTE, "çankaya'ya");
		is("rotayı Ulus'a çevir", Kind.ROUTE, "ulus'a");
		is("hedef Esenboğa olsun", Kind.ROUTE, "esenboğa");
		is("konum Kızılay", Kind.ROUTE, "kızılay");
		is("eve gideceğim", Kind.HOME, "");
		is("ben eve gidiyorum", Kind.HOME, "");
		is("şuraya gideceğim", Kind.WHERE, "");
		is("bir yere gideceğim", Kind.WHERE, "");
		is("yola çıkalım", Kind.WHERE, "");
	}

	@Test
	public void theWrongPlaceBringsSuggestions() {
		for (String s : new String[]{"yanlış burası", "burası yanlış", "yanlış yer", "burası değil", "önerileri getir",
				"yanlış burası önerileri getir", "konumları getir", "konumları göster", "başka yer", "diğer konumlar",
				"hayır yanlış yer", "adresleri göster", "öneriler", "seçenekleri aç"}) is(s, Kind.SUGGEST, "");
		is("kanalları aç", Kind.APP, "tv");
		none("yanlış anladın");
	}

	@Test
	public void appsAreNoPlaces() {
		is("Netflix'e git", Kind.APP, "netflix");
		is("youtube'a git", Kind.APP, "youtube");
		is("televizyona git", Kind.APP, "tv");
		is("haberlere git", Kind.NEWS, "");
	}

	@Test
	public void searches() {
		is("YouTube'da Barış Manço ara", Kind.YOUTUBE, "barış manço");
		is("Barış Manço videosu aç", Kind.YOUTUBE, "barış manço");
		is("Tarkan ara", Kind.YOUTUBE, "tarkan");
		is("Gülpembe şarkısını çal", Kind.MUSIC, "gülpembe");
		is("YouTube müzikte Sezen Aksu aç", Kind.MUSIC, "sezen aksu");
		is("Tarkan çal", Kind.NAME, "tarkan");
	}

	@Test
	public void everydaySpeech() {
		is("Netflix'i kapat", Kind.CLOSE, "netflix");
		is("navigasyonu kapat", Kind.CLOSE, "map");
		is("radyoyu kapat", Kind.PAUSE, "");
		is("bunu geç", Kind.NEXT, "");
		is("kaldığın yerden devam et", Kind.PLAY, "");
		is("YouTube'a Barış Manço yaz", Kind.YOUTUBE, "barış manço");
		is("TV sekiz aç", Kind.CHANNEL, "tv8");
		is("tv 8 aç", Kind.CHANNEL, "tv8");
		is("eczaneye git", Kind.NEARBY, "eczane");
		is("benzinliğe gidelim", Kind.NEARBY, "benzin istasyonu");
		is("hastaneye gidelim", Kind.NEARBY, "hastane");
		is("mamak devlet hastanesine gidelim", Kind.ROUTE, "mamak devlet hastanesine");
		is("navigasyonu aç Kızılay", Kind.ROUTE, "kızılay");
		is("Ulus'a gitmek istiyorum", Kind.ROUTE, "ulus'a");
		assertEquals(95, CarSpeech.fit("tv8", "TV 8"));
		for (String s : new String[]{"hava nasıl", "saat kaç", "bana bir hikaye anlat", "evet", "hayır",
				"en iyi kebapçı nerede", "sohbet edelim"}) assertNull(s, CarSpeech.understand(s));
	}

	@Test
	public void questionsStayWithTheAssistant() {
		none("Türkiye'nin en yüksek dağı hangisi");
		none("yarın Ankara'da hava nasıl");
		none("bana bir fıkra anlat");
		none("ev adresim Mamak Ankara kaydet");
		none("sesi aç");
		none("sohbet edelim");
		none("annemi ara");
		none("saat kaç");
		assertNull(CarSpeech.understand(""));
	}

	@Test
	public void namesFitTheRightChannel() {
		assertEquals(100, CarSpeech.fit("trt 1", "TRT 1"));
		assertTrue(CarSpeech.fit("show", "Show TV") >= 90);
		assertTrue(CarSpeech.fit("trt haber", "TRT Haber") > CarSpeech.fit("trt haber", "TRT 1"));
		assertEquals(0, CarSpeech.fit("trt haber", "TRT 1"));
		assertTrue(CarSpeech.fit("halk", "Halk TV") >= 90);
		assertTrue(CarSpeech.fit("sozcu tv", "Sözcü TV") >= 90);
		assertTrue(CarSpeech.fit("kral", "Kral FM") > CarSpeech.fit("kral", "Kral Pop"));
		assertEquals(0, CarSpeech.fit("tarkan", "TRT Müzik"));
		assertEquals(0, CarSpeech.fit("atv", "A2"));
	}
}
