package me.aap.fermata.ui.fragment;

/**
 * Home tiles: two columns on a phone. On a car or tablet screen the row is cut into 28 parts, so
 * that it holds four large tiles or seven small ones.
 */
final class DashboardGridPolicy {
	static final int WIDE_SPANS = 28;

	private DashboardGridPolicy() {
	}

	static int gridSpans(int columns) {
		return (columns >= 4) ? WIDE_SPANS : Math.max(1, columns);
	}

	/** The height that lets all tiles fill the list without scrolling, within sensible limits. */
	static int tileHeight(int available, int tiles, int columns, int gap, int min, int max) {
		if ((available <= 0) || (tiles <= 0) || (columns <= 0)) return min;
		int rows = (tiles + columns - 1) / columns;
		return Math.max(min, Math.min(max, available / rows - gap));
	}

	/** Shelves and the playback panel take the whole row, tiles their share of it. */
	static int itemSpan(boolean small, boolean wide, int spans) {
		if (wide) return spans;
		if (spans != WIDE_SPANS) return 1;
		return small ? WIDE_SPANS / 7 : WIDE_SPANS / 4;
	}
}
