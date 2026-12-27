package me.aap.fermata.drive;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class MotionTrackerTest {
	private static final float NONE = Float.NaN;
	private final MotionTracker motion = new MotionTracker();
	private long time = 1_000;

	/** One accurate fix per second. */
	private void drive(float kmh, int seconds) {
		for (int i = 0; i < seconds; i++) {
			motion.fix(time += 1_000, 5f, kmh / 3.6f, 0.5f, kmh / 3.6f);
		}
	}

	@Test
	public void garageColdStartWithNoOrWeakSignalStaysOpen() {
		assertFalse(motion.games.isMoving());
		for (int i = 0; i < 60; i++) motion.fix(time += 1_000, 80f, 12f, 6f, 40f);
		motion.fix(time += 1_000, NONE, 12f, NONE, NONE);
		assertFalse(motion.games.isMoving());
		assertFalse(motion.video.isMoving());
	}

	@Test
	public void locksPromptlyOnConsecutiveConfidentSpeed() {
		drive(30, 1);
		assertFalse(motion.video.isMoving());
		drive(30, 1);
		assertTrue(motion.video.isMoving());
		assertTrue(motion.games.isMoving());
	}

	@Test
	public void thresholdsDifferForVideoAndGames() {
		drive(10, 5);
		assertTrue(motion.games.isMoving());
		assertFalse(motion.video.isMoving());
		drive(20, 5);
		assertFalse(motion.video.isMoving());
	}

	@Test
	public void tunnelEnteredWhileMovingStaysLocked() {
		drive(60, 5);
		for (int i = 0; i < 30; i++) motion.fix(time += 1_000, 200f, 0f, 9f, 0f);
		time += 600_000;
		assertTrue(motion.video.isMoving());
		assertTrue(motion.games.isMoving());
		// Leaving the screen for a moment changes nothing.
		motion.stopped(time);
		motion.started(time + 60_000);
		assertTrue(motion.video.isMoving());
	}

	@Test
	public void reopensAfterFifteenSecondsOfConfidentStandstill() {
		drive(60, 5);
		drive(30, 1);
		drive(0, 15);
		assertTrue(motion.video.isMoving());
		drive(0, 1);
		assertFalse(motion.video.isMoving());
		assertFalse(motion.games.isMoving());
	}

	@Test
	public void movementOrSilenceRestartsTheStandstill() {
		drive(60, 5);
		drive(0, 10);
		drive(10, 3);
		drive(0, 10);
		assertTrue(motion.games.isMoving());
		time += 60_000;
		drive(0, 10);
		assertTrue(motion.games.isMoving());
		drive(0, 6);
		assertFalse(motion.games.isMoving());
	}

	@Test
	public void noiseWhileParkedDoesNotLock() {
		drive(0, 5);
		// A single spike, with and without a believable change rate.
		drive(90, 1);
		drive(0, 3);
		drive(25, 1);
		drive(0, 3);
		// Imprecise speed, and a speed smaller than its own error.
		for (int i = 0; i < 5; i++) motion.fix(time += 1_000, 10f, 8f, 5f, 3f);
		for (int i = 0; i < 5; i++) motion.fix(time += 1_000, 10f, 1.2f, 1.4f, 3f);
		// Position jumping far away.
		for (int i = 0; i < 5; i++) motion.fix(time += 1_000, 10f, 10f, 1f, 900f);
		// Without a speed, small hops inside the position error.
		for (int i = 0; i < 5; i++) motion.fix(time += 1_000, 20f, NONE, NONE, 12f);
		assertFalse(motion.games.isMoving());
		assertFalse(motion.video.isMoving());
	}

	@Test
	public void speedDerivedFromPositionsLocksWhenClearlyMoving() {
		for (int i = 0; i < 4; i++) motion.fix(time += 1_000, 5f, NONE, NONE, 10f);
		assertTrue(motion.video.isMoving());
		for (int i = 0; i < 20; i++) motion.fix(time += 1_000, 5f, NONE, NONE, 0f);
		assertFalse(motion.video.isMoving());
	}

	@Test
	public void anOldMovingStateIsForgottenAfterALongBreak() {
		drive(60, 5);
		motion.stopped(time);
		motion.started(time + MotionTracker.FORGET_MILLIS + 1);
		assertFalse(motion.video.isMoving());
	}

	@Test
	public void theShownSpeedIsFreshAndConfident() {
		MotionTracker m = new MotionTracker();
		assertTrue(Float.isNaN(m.kmh(0)));
		m.fix(1000, 5, 10, 0.5f, Float.NaN);
		assertEquals(36, m.kmh(1500), 0.1);
		// A weak signal is not shown, and an old speed neither.
		m.fix(2000, 80, 20, 0.5f, 20);
		assertEquals(36, m.kmh(2500), 0.1);
		assertTrue(Float.isNaN(m.kmh(7000)));
		m.fix(8000, 5, 10, 0.5f, Float.NaN);
		m.signalLost();
		assertTrue(Float.isNaN(m.kmh(8000)));
	}
}
