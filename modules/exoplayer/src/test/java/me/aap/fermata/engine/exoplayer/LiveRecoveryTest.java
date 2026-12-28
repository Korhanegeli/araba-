package me.aap.fermata.engine.exoplayer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import me.aap.fermata.engine.exoplayer.LiveRecovery.Failure;

public class LiveRecoveryTest {
	@Test
	public void fallingBehindIsRepairedAtOnce() {
		LiveRecovery recovery = new LiveRecovery();
		recovery.playing(0L);
		assertEquals(0L, recovery.next(Failure.BEHIND));
	}

	@Test
	public void lostConnectionIsTriedForMinutesWithShortPauses() {
		LiveRecovery recovery = new LiveRecovery();
		recovery.playing(0L);
		recovery.interrupted(1_000L);
		long total = 0L;
		int tries = 0;
		for (long delay; (delay = recovery.next(Failure.NETWORK)) >= 0L; tries++) {
			assertTrue(delay <= 5_000L);
			total += delay;
		}
		assertTrue(tries >= 30);
		assertTrue(total >= 120_000L);
	}

	@Test
	public void aStationThatSaysNothingIsAskedTwiceMore() {
		LiveRecovery recovery = new LiveRecovery();
		assertEquals(500L, recovery.next(Failure.SILENT));
		assertEquals(1_000L, recovery.next(Failure.SILENT));
		assertEquals(-1L, recovery.next(Failure.SILENT));
	}

	@Test
	public void smoothPlaybackForgetsOldFailures() {
		LiveRecovery recovery = new LiveRecovery();
		recovery.playing(0L);
		for (int i = 0; i < 10; i++) recovery.next(Failure.NETWORK);
		recovery.playing(100_000L);
		recovery.interrupted(100_000L + LiveRecovery.STABLE_MILLIS);
		assertEquals(500L, recovery.next(Failure.NETWORK));
	}

	@Test
	public void channelsStartWithAReserveWhenTheStationOffersIt() {
		assertEquals(2_610_000L, LiveRecovery.startPosition(2_660_000L, 2_630_000L));
		// One minute offered: most of it, but not the end that is about to disappear.
		assertEquals(20_000L, LiveRecovery.startPosition(60_000L, 30_000L));
		// Hardly anything offered: as the station wants it.
		assertEquals(0L, LiveRecovery.startPosition(28_000L, 0L));
		assertEquals(10_000L, LiveRecovery.startPosition(30_000L, 10_000L));
	}

	@Test
	public void aBusyServerIsAskedAgainAndARefusalIsNot() {
		assertTrue(LiveRecovery.isTemporary(502));
		assertTrue(LiveRecovery.isTemporary(429));
		assertFalse(LiveRecovery.isTemporary(403));
		// Some stations say this now and then although the channel is there.
		assertTrue(LiveRecovery.isTemporary(404));
	}

	@Test
	public void channelThatNeverStartedIsReportedSoon() {
		LiveRecovery recovery = new LiveRecovery();
		assertEquals(-1L, recovery.next(Failure.OTHER));
		for (int i = 0; i < 6; i++) {
			long delay = recovery.next(Failure.NETWORK);
			assertTrue((delay >= 0L) && (delay <= 1_500L));
		}
		assertEquals(-1L, recovery.next(Failure.NETWORK));
	}
}
