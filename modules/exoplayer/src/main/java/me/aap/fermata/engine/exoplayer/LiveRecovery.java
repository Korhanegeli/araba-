package me.aap.fermata.engine.exoplayer;

/**
 * Keeps a live channel going through tunnels and weak reception: after a failure or a long stall
 * the same channel is loaded again at its newest picture, instead of ending or changing the player.
 */
final class LiveRecovery {
	/** Longer than any single segment takes on a working connection. */
	static final long STALL_MILLIS = 15_000L;
	/**
	 * A channel that was just chosen and of which nothing at all has come. One request in a while is
	 * never answered (seen on 28 Dec 2026: 30 s of waiting, then the weaker player); the next one is.
	 */
	static final long SILENT_START_MILLIS = 10_000L;
	/** This much smooth playback makes the next failure a new one. */
	static final long STABLE_MILLIS = 20_000L;
	private static final int MAX_AFTER_START = 40;
	private static final int MAX_BEFORE_START = 6;
	private static final int MAX_SILENT = 2;
	private static final long MAX_DELAY = 5_000L;
	private static final long MAX_DELAY_BEFORE_START = 1_500L;

	enum Failure {
		/** The player fell out of the part of the broadcast that is still offered. */
		BEHIND,
		/** No answer, connection lost. */
		NETWORK,
		/** Asked for a channel, and not a word came back. */
		SILENT,
		/** The station refuses or the stream cannot be played. */
		OTHER
	}

	/** The part of the broadcast that is loaded ahead when the station offers it. */
	static final long RESERVE_MILLIS = 50_000L;
	/** Kept from the old end of the offered part, which disappears while the channel starts. */
	private static final long OLD_END_MILLIS = 20_000L;

	private int attempts;
	private boolean started;
	private long playingSince = -1L;

	/** Where to start in the offered part: with a reserve if there is room, else as usual. */
	static long startPosition(long offered, long usual) {
		return Math.min(usual, Math.max(offered - RESERVE_MILLIS, OLD_END_MILLIS));
	}

	/**
	 * Kanal D, HT Spor and others answer "not found" to one or two of eight requests and play at the
	 * next one (measured on 28 Dec 2026): that is a busy server as well.
	 */
	static boolean isTemporary(int httpStatus) {
		return (httpStatus >= 500) || (httpStatus == 404) || (httpStatus == 408) || (httpStatus == 429);
	}

	void reset() {
		attempts = 0;
		started = false;
		playingSince = -1L;
	}

	void playing(long now) {
		started = true;
		if (playingSince < 0L) playingSince = now;
	}

	void interrupted(long now) {
		if ((playingSince >= 0L) && ((now - playingSince) >= STABLE_MILLIS)) attempts = 0;
		playingSince = -1L;
	}

	/** @return the pause before the next try, or -1 when the failure must be reported */
	long next(Failure failure) {
		int max = started ? MAX_AFTER_START : MAX_BEFORE_START;
		if (!started && (failure == Failure.OTHER)) return -1L;
		if (failure == Failure.OTHER) max = 3;
		if (failure == Failure.SILENT) max = MAX_SILENT;
		if (attempts >= max) return -1L;
		int attempt = attempts++;
		if ((attempt == 0) && (failure == Failure.BEHIND)) return 0L;
		return Math.min(started ? MAX_DELAY : MAX_DELAY_BEFORE_START, 500L << Math.min(attempt, 4));
	}
}
