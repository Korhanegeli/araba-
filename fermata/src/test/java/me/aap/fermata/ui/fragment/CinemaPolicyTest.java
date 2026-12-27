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
	public void onlyAFullScreenPictureLetsTheKeysHide() {
		assertEquals(Stage.HOME, CinemaPolicy.stage(false, false, R.id.dashboard_fragment));
		assertEquals(Stage.WATCH, CinemaPolicy.stage(true, false, R.id.tv_fragment));
		assertEquals(Stage.BROWSE, CinemaPolicy.stage(false, false, R.id.youtube_fragment));
		assertTrue(CinemaPolicy.mayHide(Stage.WATCH, false));
		assertFalse(CinemaPolicy.mayHide(Stage.HOME, false));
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
		assertTrue(CinemaPolicy.showsLabel(800, false));
		assertFalse(CinemaPolicy.showsLabel(533, false));
		assertTrue(CinemaPolicy.showsLabel(533, true));
	}

	@Test
	public void coloursStayReadableOnTheDarkPanels() {
		assertEquals(0xFF7FD3A9, CinemaPolicy.accent(0xFF1F5C45));
		assertEquals(0xFF76DFC5, CinemaPolicy.accent(0xFF76DFC5));
		assertEquals(0xFF07130E, CinemaPolicy.textOn(0xFF7FD3A9));
		assertEquals(0xFFFFFFFF, CinemaPolicy.textOn(0xFFB3261E));
	}

	@Test
	public void timesReadLikeAClock() {
		assertEquals("0:00", CinemaPolicy.time(-5));
		assertEquals("4:07", CinemaPolicy.time(247_000));
		assertEquals("1:02:03", CinemaPolicy.time(3_723_000));
	}
}
