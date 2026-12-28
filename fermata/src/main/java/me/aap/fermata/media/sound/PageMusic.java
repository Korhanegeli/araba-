package me.aap.fermata.media.sound;

import android.graphics.Bitmap;
import android.os.SystemClock;
import android.util.LruCache;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.List;

/**
 * The song that a music page plays on the car screen. The page belongs to the web module; the road
 * screen, the keys and the voice commands only see this. All of it lives on the main thread and is
 * forgotten with the page.
 */
public final class PageMusic {
	/** The open page. */
	public interface Page {
		void play();

		void pause();

		void next();

		void previous();

		/** Reads one of the page's lists; the answer comes to {@link #tiles}, its pictures later. */
		void loadTiles(@NonNull Shelf shelf);

		void openTile(@NonNull String id);

		/** @param on whether somebody looks at the levels of the sound */
		void watchLevels(boolean on);

		/** The road covers the page: it plays on, but need not be painted. */
		void setCovered(boolean on);
	}

	/**
	 * @param seconds length of the song, 0 when it is not known
	 * @param spot    how far it was at {@code at}, in seconds
	 */
	public record Song(@NonNull String title, @NonNull String by, int seconds, int spot, long at) {
	}

	/** The lists of the page that the car shows with large covers. */
	public enum Shelf {
		AGAIN("again"), YOU("you"), LISTS("lists"), NEXT("next");

		public final String key;

		Shelf(String key) {
			this.key = key;
		}

		@Nullable
		public static Shelf of(String key) {
			for (Shelf s : values()) if (s.key.equals(key)) return s;
			return null;
		}
	}

	/** @param picture the key of the cover, empty for none; {@code on}: it plays now */
	public record Tile(@NonNull String id, @NonNull String title, @NonNull String by, @NonNull String picture,
			boolean on) {
	}

	/** Whoever shows the lists. */
	public interface TileScreen {
		void onTiles(@NonNull Shelf shelf, @NonNull List<Tile> tiles, boolean signedIn);

		void onPicture(@NonNull String key);

		void onPageOpened();
	}

	/** Covers of about one hundred tiles, 280 by 280 with 16 bits. */
	private static final LruCache<String, Bitmap> pictures = new LruCache<>(20 * 1024 * 1024) {
		@Override
		protected int sizeOf(String key, Bitmap b) {
			return b.getByteCount();
		}
	};
	@Nullable private static TileScreen screen;

	/** Levels older than this are not the sound of now. */
	private static final long FRESH_MILLIS = 400;
	@Nullable private static Page page;
	@Nullable private static Song song;
	@NonNull private static String cover = "";
	@Nullable private static String[] tone;
	private static boolean playing;
	private static final float[] levels = new float[SoundBands.COUNT];
	private static long levelsAt;
	private static boolean watched;
	private static boolean covered;
	private static long firstWantedAt;

	private PageMusic() {
	}

	public static void open(@NonNull Page p) {
		if (page == p) return;
		clear();
		page = p;
		p.watchLevels(watched);
		p.setCovered(covered);
		if (screen != null) screen.onPageOpened();
	}

	public static void close(@NonNull Page p) {
		if (page != p) return;
		page = null;
		pictures.evictAll();
		clear();
	}

	private static void clear() {
		song = null;
		cover = "";
		tone = null;
		playing = false;
		levelsAt = 0;
	}

	public static void update(@NonNull Page p, @Nullable Song s, boolean isPlaying) {
		if (page != p) return;
		song = s;
		playing = isPlaying;
	}

	/** @param picture the cover as a data address, empty for none; {@code colors} two of its colours */
	public static void cover(@NonNull Page p, @NonNull String picture, @Nullable String[] colors) {
		if (page != p) return;
		cover = picture;
		tone = colors;
	}

	public static void levels(@NonNull Page p, @NonNull String hex) {
		if ((page != p) || (hex.length() < 2 * SoundBands.COUNT)) return;
		for (int i = 0; i < SoundBands.COUNT; i++) {
			int high = Character.digit(hex.charAt(2 * i), 16);
			int low = Character.digit(hex.charAt(2 * i + 1), 16);
			if ((high < 0) || (low < 0)) return;
			levels[i] = (16 * high + low) / 255F;
		}
		levelsAt = SystemClock.elapsedRealtime();
	}

	public static void setWatched(boolean on) {
		if (watched == on) return;
		watched = on;
		if (page != null) page.watchLevels(on);
	}

	public static void setScreen(@Nullable TileScreen s) {
		screen = s;
	}

	public static void loadTiles(@NonNull Shelf shelf) {
		if (page != null) page.loadTiles(shelf);
	}

	public static void openTile(@NonNull String id) {
		if (page != null) page.openTile(id);
	}

	public static void tiles(@NonNull Page p, @NonNull Shelf shelf, @NonNull List<Tile> tiles, boolean signedIn) {
		if ((page == p) && (screen != null)) screen.onTiles(shelf, tiles, signedIn);
	}

	public static void picture(@NonNull Page p, @NonNull String key, @NonNull Bitmap b) {
		if (page != p) return;
		pictures.put(key, b);
		if (screen != null) screen.onPicture(key);
	}

	@Nullable
	public static Bitmap picture(@NonNull String key) {
		return pictures.get(key);
	}

	public static void next() {
		if (page != null) page.next();
	}

	public static void previous() {
		if (page != null) page.previous();
	}

	public static void setCovered(boolean on) {
		if (covered == on) return;
		covered = on;
		if (page != null) page.setCovered(on);
	}

	public static boolean isCovered() {
		return covered;
	}

	public static boolean isWatched() {
		return watched;
	}

	/** @return false while the page does not tell what is heard */
	public static boolean read(float[] out) {
		if (!playing || (SystemClock.elapsedRealtime() - levelsAt > FRESH_MILLIS)) return false;
		System.arraycopy(levels, 0, out, 0, SoundBands.COUNT);
		return true;
	}

	/** The next page of answers plays its first song by itself: somebody asked for it by voice. */
	public static void playFirstAnswer() {
		firstWantedAt = SystemClock.elapsedRealtime();
	}

	/** True once for a page that opens soon after {@link #playFirstAnswer}. */
	public static boolean takeFirstAnswer() {
		boolean wanted = (firstWantedAt != 0) && (SystemClock.elapsedRealtime() - firstWantedAt < 40_000L);
		firstWantedAt = 0;
		return wanted;
	}

	/** A music page is open, whether or not it plays. */
	public static boolean isOpen() {
		return page != null;
	}

	public static boolean isPlaying() {
		return playing;
	}

	public static void play() {
		if (page != null) page.play();
	}

	public static void pause() {
		if (page != null) page.pause();
	}

	@Nullable
	public static Song song() {
		return song;
	}

	@NonNull
	public static String cover() {
		return cover;
	}

	@Nullable
	public static String[] tone() {
		return tone;
	}
}
