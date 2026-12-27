package me.aap.fermata.ui.fragment;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.support.v4.media.session.PlaybackStateCompat;

import org.junit.Test;

import me.aap.fermata.R;
import me.aap.fermata.ui.fragment.CinemaPolicy.Source;
import me.aap.fermata.ui.fragment.CinemaPolicy.Stage;

public class CinemaPolicyTest {
	@Test
	public void aFullScreenPictureLetsTheKeysHide() {
		assertEquals(Stage.HOME, CinemaPolicy.stage(false, false, R.id.dashboard_fragment));
		assertEquals(Stage.WATCH, CinemaPolicy.stage(true, false, R.id.tv_fragment));
		assertEquals(Stage.BROWSE, CinemaPolicy.stage(false, false, R.id.youtube_fragment));
		assertTrue(CinemaPolicy.mayHide(Stage.WATCH, false));
		assertTrue(CinemaPolicy.mayHide(Stage.HOME, false));
		assertFalse(CinemaPolicy.mayHide(Stage.HOME, true));
		assertFalse(CinemaPolicy.mayHide(Stage.BROWSE, false));
	}

	@Test
	public void aStoppedChannelNeverLeavesABlackScreen() {
		assertTrue(CinemaPolicy.isDeadEnd(Stage.WATCH, R.id.tv_fragment, PlaybackStateCompat.STATE_STOPPED));
		assertTrue(CinemaPolicy.isDeadEnd(Stage.WATCH, R.id.tv_fragment, PlaybackStateCompat.STATE_ERROR));
		assertFalse(CinemaPolicy.isDeadEnd(Stage.WATCH, R.id.tv_fragment, PlaybackStateCompat.STATE_PLAYING));
		assertFalse(CinemaPolicy.isDeadEnd(Stage.WATCH, R.id.tv_fragment, PlaybackStateCompat.STATE_PAUSED));
		assertTrue(CinemaPolicy.isDeadEnd(Stage.BROWSE, R.id.tv_fragment, PlaybackStateCompat.STATE_PLAYING));
		assertFalse(CinemaPolicy.isDeadEnd(Stage.HOME, R.id.dashboard_fragment, PlaybackStateCompat.STATE_STOPPED));
		assertFalse(CinemaPolicy.isDeadEnd(Stage.WATCH, R.id.youtube_fragment, PlaybackStateCompat.STATE_STOPPED));
	}

	@Test
	public void aLoadingChannelShowsThatItIsLoading() {
		assertTrue(CinemaPolicy.isWaiting(Stage.WATCH, false, PlaybackStateCompat.STATE_BUFFERING));
		assertTrue(CinemaPolicy.isWaiting(Stage.WATCH, false, PlaybackStateCompat.STATE_CONNECTING));
		assertFalse(CinemaPolicy.isWaiting(Stage.WATCH, false, PlaybackStateCompat.STATE_PLAYING));
		assertFalse(CinemaPolicy.isWaiting(Stage.WATCH, true, PlaybackStateCompat.STATE_BUFFERING));
		assertFalse(CinemaPolicy.isWaiting(Stage.HOME, false, PlaybackStateCompat.STATE_BUFFERING));
	}

	@Test
	public void aFilmInThePageCountsOnlyInTheBrowser() {
		assertEquals(Stage.WATCH, CinemaPolicy.stage(false, true, R.id.web_browser_fragment));
		assertEquals(Stage.BROWSE, CinemaPolicy.stage(false, true, R.id.tv_fragment));
		assertEquals(Stage.HOME, CinemaPolicy.stage(false, true, R.id.dashboard_fragment));
	}

	@Test
	public void theDrivingCoverKeepsTheKeysAndHidesTheList() {
		assertFalse(CinemaPolicy.mayHide(Stage.WATCH, true));
		assertFalse(CinemaPolicy.mayShowMenu(Stage.WATCH, true, Source.TV));
		assertTrue(CinemaPolicy.mayShowMenu(Stage.WATCH, false, Source.TV));
	}

	@Test
	public void pagesHaveNoListOfOurs() {
		assertFalse(CinemaPolicy.mayShowMenu(Stage.BROWSE, false, Source.TV));
		assertFalse(CinemaPolicy.mayShowMenu(Stage.WATCH, false, Source.NETFLIX));
		assertFalse(CinemaPolicy.mayShowMenu(Stage.WATCH, false, null));
		assertTrue(CinemaPolicy.mayShowMenu(Stage.WATCH, false, Source.YOUTUBE));
	}

	@Test
	public void onlyASitesOwnControlsAreLiftedOverTheKeys() {
		assertTrue(CinemaPolicy.liftsPicture(Stage.WATCH, R.id.web_browser_fragment, true));
		assertFalse(CinemaPolicy.liftsPicture(Stage.WATCH, R.id.web_browser_fragment, false));
		assertFalse(CinemaPolicy.liftsPicture(Stage.WATCH, R.id.tv_fragment, true));
		assertFalse(CinemaPolicy.liftsPicture(Stage.BROWSE, R.id.web_browser_fragment, true));
	}

	@Test
	public void theOpenPageMarksItsKey() {
		assertEquals(Source.TV, CinemaPolicy.sourceOf(R.id.tv_fragment, Source.PRIME));
		assertEquals(Source.PRIME, CinemaPolicy.sourceOf(R.id.web_browser_fragment, Source.PRIME));
		assertNull(CinemaPolicy.sourceOf(R.id.web_browser_fragment, null));
		assertNull(CinemaPolicy.sourceOf(R.id.settings_fragment, Source.PRIME));
	}

	@Test
	public void recognizesTheDefaultRadioUrlAcrossQueryHostCaseAndTrailingSlashDifferences() {
		assertTrue(CinemaPolicy.isDefaultRadioUrl(
				"https://all.api.radio-browser.info/m3u/stations/search"));
		assertTrue(CinemaPolicy.isDefaultRadioUrl(
				"https://all.api.radio-browser.info/m3u/stations/search?countrycode=TR&limit=150"));
		assertTrue(CinemaPolicy.isDefaultRadioUrl(
				"https://ALL.API.RADIO-BROWSER.INFO/m3u/stations/search/"));
		assertTrue(CinemaPolicy.isDefaultRadioUrl(
				"https://ALL.api.radio-browser.info/m3u/stations/search/?countrycode=TR"));
		assertFalse(CinemaPolicy.isDefaultRadioUrl(
				"https://radio-browser.info/m3u/stations/search"));
		assertFalse(CinemaPolicy.isDefaultRadioUrl(
				"https://all.api.radio-browser.info/m3u/stations"));
		assertFalse(CinemaPolicy.isDefaultRadioUrl(null));
	}

	@Test
	public void sizesFitSmallAndWideCarScreens() {
		assertEquals(368, CinemaPolicy.menuWidthDp(800));
		assertEquals(400, CinemaPolicy.menuWidthDp(1920));
		assertEquals(CinemaPolicy.Labels.ALL, CinemaPolicy.labels(1200, 1100, 700));
		assertEquals(CinemaPolicy.Labels.SOME, CinemaPolicy.labels(800, 1100, 700));
		assertEquals(CinemaPolicy.Labels.TIGHT, CinemaPolicy.labels(600, 1100, 700));
	}

	@Test
	public void theRoadCoversTheMusicPage() {
		assertEquals(Stage.LISTEN, CinemaPolicy.stage(false, false, true, R.id.web_browser_fragment));
		assertEquals(Stage.HOME, CinemaPolicy.stage(false, false, true, R.id.dashboard_fragment));
		assertEquals(Stage.BROWSE, CinemaPolicy.stage(false, false, true, R.id.youtube_fragment));
		assertEquals(Stage.WATCH, CinemaPolicy.stage(true, false, true, R.id.web_browser_fragment));
		assertTrue(CinemaPolicy.mayHide(Stage.LISTEN, false));
		assertFalse(CinemaPolicy.mayShowMenu(Stage.LISTEN, false, Source.TV));
		assertTrue(CinemaPolicy.isPage(Stage.LISTEN));
		assertFalse(CinemaPolicy.isDeadEnd(Stage.LISTEN, R.id.web_browser_fragment, PlaybackStateCompat.STATE_STOPPED));
	}

	@Test
	public void theMusicPageIsLeftAloneWhileItIsUsed() {
		long rest = CinemaPolicy.MUSIC_UNTOUCHED;
		assertTrue(CinemaPolicy.coversMusic(Stage.BROWSE, false, rest, 5000));
		assertFalse(CinemaPolicy.coversMusic(Stage.BROWSE, false, rest - 1, 5000));
		assertFalse(CinemaPolicy.coversMusic(Stage.BROWSE, false, rest, 500));
		assertFalse(CinemaPolicy.coversMusic(Stage.BROWSE, true, rest, 5000));
		assertFalse(CinemaPolicy.coversMusic(Stage.HOME, false, rest, 5000));
	}

	@Test
	public void theMostOpenedChannelsComeFirst() {
		java.util.Map<String, Integer> n = java.util.Map.of("a", 1, "b", 5, "c", 9, "d", 2, "e", 3, "f", 4);
		assertEquals(java.util.List.of("c", "b", "f", "e"), CinemaUsage.top(n));
		assertTrue(CinemaUsage.top(java.util.Map.of("a", 1)).isEmpty());
	}

	@Test
	public void coloursStayReadableOnTheDarkPanels() {
		assertEquals(0xFF07130E, CinemaPolicy.textOn(0xFF7FD3A9));
		assertEquals(0xFFFFFFFF, CinemaPolicy.textOn(0xFFB3261E));
	}

	@Test
	public void theChosenKeyReadsInEveryTheme() {
		for (me.aap.fermata.ui.activity.BorealTheme t : me.aap.fermata.ui.activity.BorealTheme.values()) {
			// White on these would be too weak: all car accents are bright.
			assertEquals(t.name(), 0xFF07130E, CinemaPolicy.textOn(t.carAccent));
		}
	}

	@Test
	public void theHomePictureOnlyTakesFreeRoom() {
		assertEquals(118, HomePicture.spaceDp(384, 800));
		assertEquals(60, HomePicture.spaceDp(384, 700));
		assertEquals(0, HomePicture.spaceDp(360, 640));
		assertEquals(0, HomePicture.spaceDp(800, 1280));
	}

	@Test
	public void timesReadLikeAClock() {
		assertEquals("0:00", CinemaPolicy.time(-5));
		assertEquals("4:07", CinemaPolicy.time(247_000));
		assertEquals("1:02:03", CinemaPolicy.time(3_723_000));
	}

	@Test
	public void theIdleScreenListsWhatWasAskedForLast() {
		assertEquals(Source.TV, CinemaPolicy.homeSource(null));
		assertEquals(Source.TV, CinemaPolicy.homeSource(Source.YOUTUBE));
		assertEquals(Source.RADIO, CinemaPolicy.homeSource(Source.RADIO));
		assertTrue(CinemaPolicy.mayShowMenu(Stage.HOME, false, Source.RADIO));
		assertTrue(CinemaPolicy.mayShowMenu(Stage.WATCH, false, Source.RADIO));
		assertFalse(CinemaPolicy.mayShowMenu(Stage.HOME, true, Source.RADIO));
		// The plain station page is never left on the screen.
		assertTrue(CinemaPolicy.isDeadEnd(Stage.BROWSE, R.id.radio_fragment, PlaybackStateCompat.STATE_PLAYING));
	}

	@Test
	public void everyStationHasReadableLetters() {
		assertEquals("KF", CinemaPolicy.initials("Kral FM"));
		assertEquals("F9", CinemaPolicy.initials("FG 93.8"));
		assertEquals("DK", CinemaPolicy.initials("Diyanet Kur'an Radyo"));
		assertEquals("S", CinemaPolicy.initials("SlowTürk"));
		assertEquals("", CinemaPolicy.initials("  "));
		for (int i = 0; i < 200; i++) {
			int c = CinemaPolicy.stationColor("Radyo " + i);
			assertTrue(contrastWithWhite(c) >= 4.5);
		}
	}

	private static double contrastWithWhite(int color) {
		double l = 0.2126 * linear(color >> 16) + 0.7152 * linear(color >> 8) + 0.0722 * linear(color);
		return 1.05 / (l + 0.05);
	}

	private static double linear(int channel) {
		double c = (channel & 0xFF) / 255.0;
		return (c <= 0.03928) ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
	}
}
