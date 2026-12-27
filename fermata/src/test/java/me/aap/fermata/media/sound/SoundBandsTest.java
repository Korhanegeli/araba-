package me.aap.fermata.media.sound;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

public class SoundBandsTest {
	private static final int RATE = 44100;
	private static final long SECOND = 1_000_000_000L;
	private final float[] out = new float[SoundBands.COUNT];

	@Test
	public void deepAndHighTonesMoveTheirOwnLights() {
		assertTrue(strongest(60) < 4);
		int middle = strongest(1000);
		assertTrue("1 kHz: " + middle, (middle > 11) && (middle < 16));
		assertTrue(strongest(8000) > 20);
	}

	@Test
	public void silenceIsDark() {
		SoundBands s = started();
		s.write(tone(0, 1, 0), SECOND);
		assertTrue(s.read(SECOND + SECOND / 2, out));
		for (float v : out) assertEquals(0, v, 0);
	}

	@Test
	public void valuesWaitUntilTheyAreHeard() {
		SoundBands s = started();
		// Half a second of silence and half a second of a tone arrive at once.
		s.write(tone(0, 0.5, 0), SECOND);
		s.write(tone(1000, 0.5, 0.5), SECOND);
		assertTrue(s.read(SECOND + SECOND / 5, out));
		assertEquals(0, max(), 0.01);
		assertTrue(s.read(SECOND + SECOND * 8 / 10, out));
		assertTrue(max() > 0.9);
	}

	@Test
	public void aPauseKeepsThePlace() {
		SoundBands s = started();
		s.write(tone(0, 0.5, 0), SECOND);
		s.write(tone(1000, 0.5, 0.5), SECOND);
		s.setRunning(false, SECOND + SECOND / 5);
		assertFalse(s.read(3 * SECOND, out));
		s.setRunning(true, 9 * SECOND);
		assertTrue(s.read(9 * SECOND + SECOND / 10, out));
		assertEquals(0, max(), 0.01);
	}

	@Test
	public void nothingIsSaidBeforeTheFirstSound() {
		assertFalse(new SoundBands().read(SECOND, out));
		assertFalse(started().read(SECOND, out));
	}

	@Test
	public void theBufferOfThePlayerIsNotTouched() {
		ByteBuffer b = tone(440, 0.1, 0.5);
		started().write(b, SECOND);
		assertEquals(0, b.position());
		assertEquals(b.capacity(), b.limit());
	}

	private int strongest(double hz) {
		SoundBands s = started();
		s.write(tone(hz, 1, 0.4), SECOND);
		assertTrue(s.read(SECOND + SECOND / 2, out));
		int best = 0;
		for (int i = 1; i < out.length; i++) if (out[i] > out[best]) best = i;
		assertTrue(out[best] > 0.9);
		assertTrue(out[(best + 12) % 24] < 0.1);
		return best;
	}

	private float max() {
		float m = 0;
		for (float v : out) m = Math.max(m, v);
		return m;
	}

	private static SoundBands started() {
		SoundBands s = new SoundBands();
		s.setWatched(true);
		s.start(RATE, 2, false);
		return s;
	}

	private static ByteBuffer tone(double hz, double seconds, double loud) {
		int n = (int) (seconds * RATE);
		ByteBuffer b = ByteBuffer.allocate(n * 4).order(ByteOrder.nativeOrder());
		for (int i = 0; i < n; i++) {
			short v = (short) (32767 * loud * Math.sin(2 * Math.PI * hz * i / RATE));
			b.putShort(v).putShort(v);
		}
		b.flip();
		return b;
	}
}
