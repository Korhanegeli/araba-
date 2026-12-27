package me.aap.fermata.media.sound;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class SongTitleTest {
	private static void is(String raw, String title, String by) {
		assertEquals(raw, new SongTitle.Song(title, by), SongTitle.parse(raw, "Kral FM"));
	}

	@Test
	public void artistAndSong() {
		is("Tarkan - Kuzu Kuzu", "Kuzu Kuzu", "Tarkan");
		is("  Sezen Aksu – Gülümse ", "Gülümse", "Sezen Aksu");
		is("Barış Manço - Gülpembe - 1981", "Gülpembe - 1981", "Barış Manço");
		is("Gülpembe", "Gülpembe", "");
		is("Þebnem Ferah - Sil Baþtan", "Sil Baştan", "Şebnem Ferah");
		is("Zeki Müren &amp; Friends - Þarký", "Şarkı", "Zeki Müren & Friends");
	}

	@Test
	public void theStationItselfIsNoSong() {
		assertNull(SongTitle.parse("Kral FM", "Kral FM"));
		assertNull(SongTitle.parse("KRAL FM - Canlı", "Kral FM - Canlı"));
		is("Kral FM - Kuzu Kuzu", "Kuzu Kuzu", "");
		is("Kuzu Kuzu - Kral FM", "Kuzu Kuzu", "");
	}

	@Test
	public void addressesAndAdvertisingAreNoSongs() {
		for (String s : new String[]{"", " - ", "www.kralfm.com.tr", "http://x.y/z", "Reklam", "REKLAM KUSAGI Reklam",
				"unknown", "spot_1234.mp3"}) assertNull(s, SongTitle.parse(s, "Kral FM"));
		assertNull(SongTitle.parse(null, ""));
	}
}
