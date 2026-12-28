package me.aap.fermata.media.sound;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Locale;

/** Two colours of a cover for the lights beside the road, the same way the music page does it. */
final class CoverTones {
	private static final int BINS = 12;

	private CoverTones() {
	}

	/** @return two colours as "#rrggbb", null for a grey picture */
	@Nullable
	static String[] of(@NonNull int[] pixels) {
		double[] weight = new double[BINS];
		double[] sum = new double[BINS];
		for (int p : pixels) {
			double r = ((p >> 16) & 255) / 255d;
			double g = ((p >> 8) & 255) / 255d;
			double b = (p & 255) / 255d;
			double high = Math.max(r, Math.max(g, b));
			double c = high - Math.min(r, Math.min(g, b));
			if ((c < .12) || (high < .2)) continue;
			double h = (high == r) ? (g - b) / c + 6 : (high == g) ? (b - r) / c + 2 : (r - g) / c + 4;
			h = h % 6 / 6;
			int i = (int) (h * BINS) % BINS;
			weight[i] += c * high;
			sum[i] += h * c * high;
		}
		int a = best(weight, -1);
		if (a < 0) return null;
		int b = best(weight, a);
		double first = sum[a] / weight[a];
		double second = ((b < 0) || (weight[b] < weight[a] * .06)) ? (first + .1) % 1 : sum[b] / weight[b];
		return new String[]{hex(first, .62), hex(second, .58)};
	}

	private static int best(double[] weight, int not) {
		int best = -1;
		for (int i = 0; i < BINS; i++) {
			int far = (not < 0) ? 6 : Math.min(Math.abs(i - not), BINS - Math.abs(i - not));
			if ((far > 1) && (weight[i] > 0) && ((best < 0) || (weight[i] > weight[best]))) best = i;
		}
		return best;
	}

	private static String hex(double h, double s) {
		return String.format(Locale.ROOT, "#%02x%02x%02x", part(h, s, 5), part(h, s, 3), part(h, s, 1));
	}

	private static int part(double h, double s, int n) {
		double k = (n + h * 6) % 6;
		return (int) Math.round(255 * (1 - s * Math.max(0, Math.min(1, Math.min(k, 4 - k)))));
	}
}
