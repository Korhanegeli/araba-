package me.aap.fermata.media.sound;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;

/**
 * How strong the deep to high tones of the playing sound are right now, for the lights of the road
 * screen. The player hands its samples over about a second before they are heard, so the values wait
 * here until their moment. Nothing is stored or sent. Costs nothing while nobody watches.
 */
public final class SoundBands {
	public static final int COUNT = 24;
	private static final int SIZE = 1024;
	/** About six seconds, more than the player's own reserve. */
	private static final int KEPT = 256;
	private static final double LOWEST = 45;
	private static final double HIGHEST = 11000;
	/** How far below the loudest moment a tone still moves its light, in decibel. */
	private static final float RANGE = 24;
	private static final float SILENCE = -62;
	private static final SoundBands instance = new SoundBands();

	private final float[] window = new float[SIZE];
	private final float[] samples = new float[SIZE];
	private final float[] re = new float[SIZE];
	private final float[] im = new float[SIZE];
	private final float[] peaks = new float[COUNT];
	private final float[][] kept = new float[KEPT][COUNT];
	private int filled;
	private int channels = 2;
	private boolean floats;
	private volatile boolean watched;

	// Shared between the player's thread and the screen's.
	private int rate;
	private long written;
	private double heard;
	private long heardAt;
	private boolean running = true;

	SoundBands() {
		for (int i = 0; i < SIZE; i++) {
			window[i] = (float) (0.5 - 0.5 * Math.cos(2 * Math.PI * i / SIZE));
		}
		Arrays.fill(peaks, SILENCE);
	}

	public static SoundBands get() {
		return instance;
	}

	public void setWatched(boolean watched) {
		this.watched = watched;
	}

	/** New sound: another station, or the same one after an interruption. */
	public void start(int rate, int channels, boolean floats) {
		this.channels = Math.max(1, channels);
		this.floats = floats;
		filled = 0;
		synchronized (this) {
			this.rate = rate;
			written = 0;
			heard = 0;
			heardAt = 0;
		}
	}

	/** Paused sound stops the lights and keeps the place. */
	public synchronized void setRunning(boolean running, long nanos) {
		if (this.running == running) return;
		advance(nanos);
		this.running = running;
		heardAt = nanos;
	}

	/** Samples on their way to the speaker; the buffer is left as it was. */
	public void write(ByteBuffer pcm, long nanos) {
		if (rate <= 0) return;
		ByteBuffer in = pcm.duplicate().order(ByteOrder.nativeOrder());
		int frame = channels * (floats ? 4 : 2);
		synchronized (this) {
			if (heardAt == 0) heardAt = nanos;
			else advance(nanos);
		}
		while (in.remaining() >= frame) {
			float sum = 0;
			for (int c = 0; c < channels; c++) sum += floats ? in.getFloat() : in.getShort() / 32768F;
			samples[filled++] = sum / channels;
			if (filled == SIZE) {
				filled = 0;
				float[] now = kept[(int) ((written / SIZE) % KEPT)];
				if (watched) analyse(now);
				else Arrays.fill(now, 0);
				synchronized (this) {
					written += SIZE;
				}
			}
		}
	}

	/** @return false while nothing is heard */
	public synchronized boolean read(long nanos, float[] out) {
		if ((rate <= 0) || !running || (heardAt == 0)) return false;
		advance(nanos);
		long frame = (long) (heard / SIZE) - 1;
		if ((frame < 0) || (frame <= written / SIZE - KEPT)) return false;
		System.arraycopy(kept[(int) (frame % KEPT)], 0, out, 0, COUNT);
		return true;
	}

	private void advance(long nanos) {
		if (running && (heardAt != 0) && (nanos > heardAt)) {
			heard = Math.min(written, heard + (nanos - heardAt) * 1e-9 * rate);
		}
		heardAt = nanos;
	}

	private void analyse(float[] out) {
		for (int i = 0; i < SIZE; i++) {
			re[i] = samples[i] * window[i];
			im[i] = 0;
		}
		transform(re, im);
		double step = (double) rate / SIZE;
		double ratio = Math.pow(HIGHEST / LOWEST, 1.0 / COUNT);
		double from = LOWEST;
		// Louder moments of the last seconds set the scale, so that a quiet station dances as well.
		float seconds = (float) SIZE / rate;
		float loudest = SILENCE;
		for (int b = 0; b < COUNT; b++, from *= ratio) {
			int first = Math.max(1, (int) Math.round(from / step));
			int last = Math.min(SIZE / 2 - 1, Math.max(first, (int) Math.round(from * ratio / step) - 1));
			float power = 0;
			for (int i = first; i <= last; i++) power = Math.max(power, re[i] * re[i] + im[i] * im[i]);
			float level = (float) (10 * Math.log10(power * 16.0 / SIZE / SIZE + 1e-12));
			out[b] = level;
			peaks[b] = Math.max(level, Math.max(SILENCE, peaks[b] - 2.5F * seconds));
			loudest = Math.max(loudest, peaks[b]);
		}
		for (int b = 0; b < COUNT; b++) {
			float top = Math.max(peaks[b], Math.max(SILENCE + RANGE / 2, loudest - 1.6F * RANGE));
			float v = Math.max(0, Math.min(1, 1 + (out[b] - top) / RANGE));
			out[b] = v * v;
		}
	}

	/** Fast Fourier transform in place; the length is a power of two. */
	private static void transform(float[] re, float[] im) {
		int n = re.length;
		for (int i = 1, j = 0; i < n; i++) {
			int bit = n >> 1;
			for (; (j & bit) != 0; bit >>= 1) j ^= bit;
			j ^= bit;
			if (i < j) {
				float t = re[i];
				re[i] = re[j];
				re[j] = t;
				t = im[i];
				im[i] = im[j];
				im[j] = t;
			}
		}
		for (int len = 2; len <= n; len <<= 1) {
			double angle = -2 * Math.PI / len;
			float stepRe = (float) Math.cos(angle);
			float stepIm = (float) Math.sin(angle);
			for (int i = 0; i < n; i += len) {
				float wr = 1;
				float wi = 0;
				for (int a = i, b = i + len / 2; a < i + len / 2; a++, b++) {
					float xr = re[b] * wr - im[b] * wi;
					float xi = re[b] * wi + im[b] * wr;
					re[b] = re[a] - xr;
					im[b] = im[a] - xi;
					re[a] += xr;
					im[a] += xi;
					float next = wr * stepRe - wi * stepIm;
					wi = wr * stepIm + wi * stepRe;
					wr = next;
				}
			}
		}
	}
}
