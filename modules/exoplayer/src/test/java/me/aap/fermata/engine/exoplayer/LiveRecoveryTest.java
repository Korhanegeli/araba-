package me.aap.fermata.engine.exoplayer;

import static org.junit.Assert.assertEquals;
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
	public void smoothPlaybackForgetsOldFailures() {
		LiveRecovery recovery = new LiveRecovery();
		recovery.playing(0L);
		for (int i = 0; i < 10; i++) recovery.next(Failure.NETWORK);
		recovery.playing(100_000L);
		recovery.interrupted(100_000L + LiveRecovery.STABLE_MILLIS);
		assertEquals(500L, recovery.next(Failure.NETWORK));
	}

	@Test
	public void channelThatNeverStartedIsReportedSoon() {
		LiveRecovery recovery = new LiveRecovery();
		assertEquals(-1L, recovery.next(Failure.OTHER));
		assertTrue(recovery.next(Failure.NETWORK) >= 0L);
		assertTrue(recovery.next(Failure.NETWORK) >= 0L);
		assertEquals(-1L, recovery.next(Failure.NETWORK));
	}
}
