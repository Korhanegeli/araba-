package me.aap.fermata.media.sound;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Locale;

/**
 * The song a radio station says it plays right now. Many stations send it with their sound, some send
 * nothing or only their own name. It is shown on the road screen and never stored.
 */
public final class SongTitle {
	/** @param by the artist, empty when the station did not tell */
	public record Song(@NonNull String title, @NonNull String by) {
	}

	private static final int MAX = 120;
	private static volatile String station = "";
	@Nullable private static volatile Song song;

	private SongTitle() {
	}

	/** Another station or none: what was heard before is over. */
	public static void start(@Nullable String name) {
		station = (name == null) ? "" : name;
		song = null;
	}

	public static void heard(@Nullable String text) {
		song = parse(text, station);
	}

	@Nullable
	public static Song get() {
		return song;
	}

	/** "Artist - Song" in its parts; null for advertising, addresses and the station's own name. */
	@Nullable
	static Song parse(@Nullable String text, @NonNull String station) {
		if (text == null) return null;
		String t = turkish(text).replace("&amp;", "&").replace("&#39;", "'").replace('_', ' ')
				.replaceAll("[\\x00-\\x1F\"]", " ").replaceAll("\\s+", " ").trim();
		t = t.replaceAll("^[\\s\\-–|:*~]+|[\\s\\-–|:*~]+$", "");
		if ((t.length() < 3) || (t.length() > MAX)) return null;
		String low = t.toLowerCase(Locale.ROOT);
		if (low.contains("http") || low.contains("www.") || low.matches(".*\\.(?:com|net|org|tr|fm|mp3|wav)\\b.*"))
			return null;
		if (low.matches(".*\\b(?:reklam|reklamlar|jingle|unknown|advert\\w*|spot block|adw ?break)\\b.*")) return null;
		String[] parts = t.split("\\s+[-–|]\\s+", 2);
		String by = (parts.length == 2) ? parts[0].trim() : "";
		String title = (parts.length == 2) ? parts[1].trim() : t;
		if (isStation(by, station)) by = "";
		if (isStation(title, station)) {
			if (by.isEmpty()) return null;
			title = by;
			by = "";
		}
		return title.isEmpty() ? null : new Song(title, by);
	}

	private static boolean isStation(String text, String station) {
		String a = plain(text);
		String b = plain(station);
		// Nothing left: only words such as "live" or "FM".
		if (a.isEmpty()) return true;
		return !b.isEmpty() && (a.equals(b) || (b.length() > 3) && a.startsWith(b));
	}

	private static String plain(String s) {
		return s.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", "")
				.replaceAll("(?:fm|radyo|radio|canlı|live)", "");
	}

	/** Turkish letters that a server sent in the old Turkish code and that were read as the western one. */
	private static String turkish(String s) {
		return s.replace('ý', 'ı').replace('þ', 'ş').replace('ð', 'ğ').replace('Ý', 'İ')
				.replace('Þ', 'Ş').replace('Ð', 'Ğ');
	}
}
