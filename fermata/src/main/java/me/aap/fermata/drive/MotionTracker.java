package me.aap.fermata.drive;

/**
 * Decides from GPS fixes whether the car is moving. Only confident fixes change the answer: a
 * weak, missing or implausible signal keeps the last confident state, which starts as standing.
 * So a garage does not lock anything, while a tunnel entered at speed stays locked.
 */
final class MotionTracker {
	static final float MAX_ACCURACY_METERS = 25f;
	/** Confident samples further apart than this do not count as consecutive. */
	static final long MAX_GAP_MILLIS = 5_000L;
	static final long REOPEN_MILLIS = 15_000L;
	/** After this long without watching, an old "moving" state is forgotten. */
	static final long FORGET_MILLIS = 5 * 60_000L;
	private static final float MAX_KMH = 250f;
	private static final float MAX_KMH_CHANGE_PER_SECOND = 36f;
	private static final float MAX_METERS_PER_SECOND = MAX_KMH / 3.6f;

	/** Picture lock. */
	final Latch video = new Latch(DriveSafetyPolicy.LIMIT_KMH, DriveSafetyPolicy.RELEASE_KMH);
	/** Parked-only content. */
	final Latch games = new Latch(ParkedPolicy.MOVING_KMH, ParkedPolicy.PARKED_KMH);

	private long lastTime = -1;
	private float lastAccuracy;
	private float lastKmh = Float.NaN;
	private long stoppedAt = -1;
	/** The last confident speed, for the road screen only; the locks have their own samples. */
	private float shownKmh = Float.NaN;
	private long shownAt;

	void started(long now) {
		if ((stoppedAt >= 0) && (now - stoppedAt > FORGET_MILLIS)) {
			video.reset();
			games.reset();
		}
		stoppedAt = -1;
	}

	void stopped(long now) {
		stoppedAt = now;
		signalLost();
	}

	/** Forgets the previous fix, but not whether the car was moving. */
	void signalLost() {
		lastTime = -1;
		lastKmh = Float.NaN;
		shownKmh = Float.NaN;
	}

	/** NaN unless a confident speed was measured in the last seconds. */
	float kmh(long now) {
		return (now - shownAt <= MAX_GAP_MILLIS) ? shownKmh : Float.NaN;
	}

	/**
	 * One GPS fix; unknown values are NaN.
	 *
	 * @param meters distance from the previous fix for which this method returned true
	 * @return true if the position is accurate enough to measure the next distance from
	 */
	boolean fix(long timeMillis, float accuracy, float speed, float speedAccuracy, float meters) {
		if (!(accuracy >= 0 && accuracy <= MAX_ACCURACY_METERS)) return false;
		long interval = (lastTime < 0) ? -1 : timeMillis - lastTime;
		if ((lastTime >= 0) && (interval <= 0)) return false;
		boolean close = (interval > 0) && (interval <= MAX_GAP_MILLIS);
		float seconds = interval / 1000f;
		boolean jumped = close && (meters - accuracy - lastAccuracy > MAX_METERS_PER_SECOND * seconds);
		float kmh;

		if (!Float.isNaN(speed)) {
			kmh = speed * 3.6f;
		} else if (close && (meters >= 0)) {
			kmh = meters * 3.6f / seconds;
			// A short hop inside the position error says nothing about movement.
			if ((kmh > ParkedPolicy.PARKED_KMH) && (meters <= Math.max(accuracy, lastAccuracy))) {
				kmh = Float.NaN;
			}
		} else {
			kmh = Float.NaN;
		}

		boolean plausible = !jumped && (kmh >= 0) && (kmh <= MAX_KMH);
		boolean consistent = !close || Float.isNaN(lastKmh) ||
				(Math.abs(kmh - lastKmh) <= MAX_KMH_CHANGE_PER_SECOND * seconds);
		// A moving speed must be larger than its own error, and the error reasonably small.
		boolean precise = Float.isNaN(speed) || Float.isNaN(speedAccuracy) ||
				((speedAccuracy <= Math.max(1.5f, speed / 4f)) &&
						((kmh <= ParkedPolicy.PARKED_KMH) || (speedAccuracy < speed)));

		lastTime = timeMillis;
		lastAccuracy = accuracy;
		// Kept even if inconsistent, so that a real change is accepted from the next fix on.
		lastKmh = plausible ? kmh : Float.NaN;

		if (plausible && consistent && precise) {
			video.sample(kmh, timeMillis);
			games.sample(kmh, timeMillis);
			shownKmh = kmh;
			shownAt = timeMillis;
		}

		return true;
	}

	/**
	 * Locks on two consecutive samples above the limit, and opens again after
	 * {@link #REOPEN_MILLIS} of samples at or below the release speed.
	 */
	static final class Latch {
		private final float limit;
		private final float release;
		private boolean moving;
		private long fastAt = -1;
		private long stillSince = -1;
		private long stillAt;

		Latch(float limit, float release) {
			this.limit = limit;
			this.release = release;
		}

		boolean isMoving() {
			return moving;
		}

		void reset() {
			moving = false;
			fastAt = stillSince = -1;
		}

		void sample(float kmh, long time) {
			if (!moving) {
				if (kmh <= limit) {
					fastAt = -1;
				} else if ((fastAt >= 0) && (time - fastAt <= MAX_GAP_MILLIS)) {
					moving = true;
					fastAt = stillSince = -1;
				} else {
					fastAt = time;
				}
				return;
			}

			if (kmh > release) {
				stillSince = -1;
				return;
			}

			// A silent stretch does not count as standing still.
			if ((stillSince < 0) || (time - stillAt > MAX_GAP_MILLIS)) stillSince = time;
			stillAt = time;
			if (time - stillSince >= REOPEN_MILLIS) reset();
		}
	}
}
