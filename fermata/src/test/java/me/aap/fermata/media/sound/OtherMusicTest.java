package me.aap.fermata.media.sound;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;

public class OtherMusicTest {
	@Test
	public void theSongMovesOnBetweenTwoReports() {
		assertEquals(12, OtherMusic.spot(10_000, 1000, 1F, 3000));
		assertEquals(10, OtherMusic.spot(10_000, 0, 1F, 3000));
		assertEquals(0, OtherMusic.spot(-1, 1000, 1F, 3000));
	}

	@Test
	public void theSameSongIsToldOnlyOnceUntilItIsMoved() {
		PageMusic.Song s = new PageMusic.Song("A", "B", 200, 10, 1000);
		assertTrue(OtherMusic.goesOn(s, "A", "B", 200, 15, 6000));
		assertFalse(OtherMusic.goesOn(s, "A", "B", 200, 90, 6000));
		assertFalse(OtherMusic.goesOn(s, "C", "B", 200, 15, 6000));
		assertFalse(OtherMusic.goesOn(null, "A", "B", 200, 15, 6000));
	}

	@Test
	public void twoColoursOfTheCover() {
		int[] red = new int[576];
		Arrays.fill(red, 0xFFE00000);
		String[] one = CoverTones.of(red);
		assertEquals("#ff6161", one[0]);
		int[] both = red.clone();
		Arrays.fill(both, 0, 200, 0xFF0000E0);
		assertArrayEquals(new String[]{"#ff6161", "#6b6bff"}, CoverTones.of(both));
		int[] grey = new int[576];
		Arrays.fill(grey, 0xFF808080);
		assertNull(CoverTones.of(grey));
	}
}
