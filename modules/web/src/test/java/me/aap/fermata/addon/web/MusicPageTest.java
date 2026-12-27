package me.aap.fermata.addon.web;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import me.aap.fermata.media.sound.PageMusic;

public class MusicPageTest {
	@Test
	public void aSongThatGoesOnStaysTheSameSong() {
		PageMusic.Song a = MusicPage.next(null, "Kuzu Kuzu", "Tarkan", 240, 10, 1000, false);
		assertSame(a, MusicPage.next(a, "Kuzu Kuzu", "Tarkan", 240, 15, 6000, true));
		// Somebody moved to another place in the song.
		PageMusic.Song b = MusicPage.next(a, "Kuzu Kuzu", "Tarkan", 240, 90, 7000, true);
		assertNotSame(a, b);
		assertEquals(90, b.spot());
		assertNotSame(b, MusicPage.next(b, "Dudu", "Tarkan", 270, 0, 8000, true));
		// Paused: the place stands still.
		assertSame(b, MusicPage.next(b, "Kuzu Kuzu", "Tarkan", 240, 90, 90_000, false));
	}

	@Test
	public void thePageOnlyTalksAboutItsOwnSong() {
		String s = MusicPageScript.SOURCE;
		assertTrue(s.contains("window.top !== window"));
		for (String no : new String[]{"cookie", "localStorage", "XMLHttpRequest", "fetch(", "innerHTML"}) {
			assertTrue(no, !s.contains(no));
		}
		assertEquals("window.__borealMusic&&__borealMusic.play()", MusicPageScript.call("play()"));
	}
}
