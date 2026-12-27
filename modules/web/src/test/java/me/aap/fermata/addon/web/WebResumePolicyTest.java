package me.aap.fermata.addon.web;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class WebResumePolicyTest {
	private static final String URL = "https://m.youtube.com/watch?v=abc&pp=1";

	@Test
	public void savesAndRestoresAfterReopening() {
		WebResumePolicy p = new WebResumePolicy("");
		p.observe(URL, 0, 600);
		p.observe(URL, 0, 600);
		p.observe(URL, 200, 600);
		WebResumePolicy again = new WebResumePolicy(p.encode());
		assertEquals(-1, again.observe(URL, 0, 600), 0);
		assertEquals(200, again.observe(URL, 1, 600), 0);
		assertEquals(-1, again.observe(URL, 201, 600), 0);
	}

	@Test
	public void theSameVideoChosenAgainFromTheListGoesOn() {
		WebResumePolicy p = new WebResumePolicy("");
		p.observe(URL, 0, 600);
		p.observe(URL, 0, 600);
		p.observe(URL, 200, 600);
		assertEquals(-1, p.observe("https://m.youtube.com/", 0, 600), 0);
		assertEquals(-1, p.observe(URL, 0, 600), 0);
		assertTrue(p.isWaiting());
		assertEquals(200, p.observe(URL, 1, 600), 0);
		assertFalse(p.isWaiting());
	}

	@Test
	public void aListPageWithoutAnyVideoAlsoEndsTheVisit() {
		WebResumePolicy p = new WebResumePolicy("");
		p.observe(URL, 0, 600);
		p.observe(URL, 0, 600);
		p.observe(URL, 200, 600);
		p.leave(URL);
		assertEquals(-1, p.observe(URL, 3, 600), 0);
		p.observe(URL, 200, 600);
		p.leave("https://m.youtube.com/results?search_query=a");
		p.observe(URL, 0, 600);
		assertEquals(200, p.observe(URL, 1, 600), 0);
	}

	@Test
	public void theOldVideoIsNotTakenForTheNewAddress() {
		assertTrue(WebResumePolicy.isSameVideo(URL, "abc"));
		assertTrue(WebResumePolicy.isSameVideo(URL, null));
		assertFalse(WebResumePolicy.isSameVideo(URL, "xyz"));
		assertTrue(WebResumePolicy.isSameVideo("https://a.example/v", "xyz"));
	}

	@Test
	public void aShortVideoIsNotWaitedForForever() {
		WebResumePolicy p = new WebResumePolicy("");
		for (int i = 0; i < 20; i++) p.observe(URL, i, 60);
		assertFalse(p.isWaiting());
	}

	@Test
	public void leavesLiveShortAndPositionedVideosAlone() {
		WebResumePolicy p = new WebResumePolicy("yt:abc\t200\n");
		p.observe(URL, 0, -1);
		assertEquals(-1, p.observe(URL, 0, -1), 0);
		p = new WebResumePolicy("yt:abc\t200\n");
		p.observe(URL, 300, 600);
		assertEquals(-1, p.observe(URL, 300, 600), 0);
		p = new WebResumePolicy("");
		p.observe(URL, 40, 60);
		p.observe(URL, 40, 60);
		assertEquals("", p.encode());
	}

	@Test
	public void growingLengthIsLiveAndFinishedIsForgotten() {
		WebResumePolicy p = new WebResumePolicy("");
		p.observe(URL, 100, 600);
		p.observe(URL, 100, 600);
		p.observe(URL, 105, 605);
		assertEquals("", p.encode());
		p = new WebResumePolicy("yt:abc\t200\n");
		p.observe(URL, 590, 600);
		p.observe(URL, 590, 600);
		assertEquals("", p.encode());
	}

	@Test
	public void keysIgnoreServicesAndKeepVideoIdentity() {
		assertEquals("yt:abc", WebResumePolicy.key(URL));
		assertNull(WebResumePolicy.key("https://www.netflix.com/watch/1"));
		assertNull(WebResumePolicy.key("https://m.youtube.com/"));
		assertEquals("https://a.example/v?id=1", WebResumePolicy.key("https://a.example/v?id=1#t"));
	}
}
