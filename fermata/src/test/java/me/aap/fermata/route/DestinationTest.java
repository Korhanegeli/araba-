package me.aap.fermata.route;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;

public class DestinationTest {
	@Test
	public void theTurkishEndingIsNotPartOfTheName() {
		assertEquals(List.of("kızılay"), Destination.names("kızılay'a"));
		assertEquals(List.of("esenboğa havalimanı"), Destination.names("esenboğa havalimanı'na"));
		assertEquals("mamak devlet hastanesi", Destination.names("mamak devlet hastanesine").get(0));
		assertEquals("ankara", Destination.names("ankaraya").get(0));
		assertTrue(Destination.names("kızılaya").contains("kızılay"));
		assertEquals("mamak", Destination.names("mamaka").get(0));
		assertEquals(List.of("ulus"), Destination.names("ulus"));
		assertEquals("kentpark", Destination.names("kentparka").get(0));
	}

	@Test
	public void addressesOfTheMapApp() {
		assertEquals("google.navigation:q=39.920800,32.854100&mode=d", Destination.uri(39.9208, 32.8541));
		assertEquals("google.navigation:q=K%C4%B1z%C4%B1lay+Ankara&mode=d", Destination.uri(" Kızılay Ankara "));
	}

	@Test
	public void onlyTheAskedPlaceIsTaken() {
		assertTrue(Destination.matches("kızılay", "Kızılay, Çankaya/Ankara, Türkiye"));
		assertTrue(Destination.matches("mamak devlet hastanesi", "Mamak Devlet Hastanesi Şahintepe Mamak Ankara"));
		assertFalse(Destination.matches("kentpark", "Eskişehir Yolu 7. km Çankaya Ankara"));
		assertFalse(Destination.matches("hastane", "Hastane Caddesi Ulus"));
		assertFalse(Destination.matches("mamak ptt", "Mamak Caddesi Ankara"));
	}

	@Test
	public void aSuggestionHasANameAndAnAddress() {
		assertEquals(List.of("Kentpark", "Eskişehir Yolu 7. Km, Çankaya/Ankara"),
				List.of(Destination.title("Kentpark", "Kentpark, Eskişehir Yolu 7. Km, Çankaya/Ankara, Türkiye")));
		assertEquals(List.of("Atatürk Blv. No:12", "Çankaya/Ankara"),
				List.of(Destination.title("12", "Atatürk Blv. No:12, Çankaya/Ankara, Türkiye")));
		assertEquals("Ulus", Destination.title(null, "Ulus")[0]);
	}

	@Test
	public void distance() {
		double km = Destination.km(39.92, 32.85, 41.01, 28.98);
		assertTrue(String.valueOf(km), (km > 340) && (km < 360));
	}

	@Test
	public void theNewestPlaceComesFirstAndOnlyOnce() {
		assertEquals(List.of("Kızılay", "Ulus"), CarRoutes.add(List.of("Ulus", "KIZILAY"), " Kızılay "));
	}
}
