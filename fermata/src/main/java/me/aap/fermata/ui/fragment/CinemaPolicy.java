package me.aap.fermata.ui.fragment;

import android.support.v4.media.session.PlaybackStateCompat;

import androidx.annotation.Nullable;

import java.net.URI;
import java.net.URISyntaxException;

import me.aap.fermata.R;

/** Rules of the car screen: what is on it, and when the keys and the list may step aside. */
final class CinemaPolicy {
	static final int MENU_MAX_WIDTH_DP = 400;

	/** In the order of the keys. */
	enum Source {TV, RADIO, YOUTUBE, MUSIC, NETFLIX, PRIME, TVPLUS, BEIN, MAP;

		boolean isWeb() {
			return (this == MUSIC) || (this == NETFLIX) || (this == PRIME) || (this == TVPLUS) || (this == BEIN);
		}

		/** Has a list of its own over the picture, also while nothing plays. */
		boolean isLibrary() {
			return (this == TV) || (this == RADIO);
		}
	}

	enum Stage {
		/** No video: the moving road. With the radio on as well. */
		HOME,
		/** A page or list fills the screen; the keys are docked under it. */
		BROWSE,
		/** Full screen video. */
		WATCH,
		/** Music from a page: the moving road covers the page, which goes on playing under it. */
		LISTEN
	}

	private CinemaPolicy() {
	}

	/** @param pageFilm a film fills the open web page without the site's own full screen */
	static Stage stage(boolean videoMode, boolean pageFilm, int fragmentId) {
		return stage(videoMode, pageFilm, false, fragmentId);
	}

	/** @param listening the road was drawn over the open music page */
	static Stage stage(boolean videoMode, boolean pageFilm, boolean listening, int fragmentId) {
		if (fragmentId == R.id.dashboard_fragment) return Stage.HOME;
		if (listening && !videoMode && (fragmentId == R.id.web_browser_fragment)) return Stage.LISTEN;
		boolean film = pageFilm && (fragmentId == R.id.web_browser_fragment);
		return (videoMode || film) ? Stage.WATCH : Stage.BROWSE;
	}

	/** The app's own list pages; in the car they are only a step on the way to a video. */
	static boolean isLibraryPage(int fragmentId) {
		return (fragmentId == R.id.tv_fragment) || (fragmentId == R.id.radio_fragment) ||
				(fragmentId == R.id.folders_fragment) ||
				(fragmentId == R.id.favorites_fragment);
	}

	/** A list page without a picture, or a picture that ended: the channel list must come back. */
	static boolean isDeadEnd(Stage stage, int fragmentId, int playbackState) {
		if (!isLibraryPage(fragmentId)) return false;
		return switch (stage) {
			case HOME, LISTEN -> false;
			case BROWSE -> true;
			case WATCH -> (playbackState == PlaybackStateCompat.STATE_NONE) ||
					(playbackState == PlaybackStateCompat.STATE_STOPPED) ||
					(playbackState == PlaybackStateCompat.STATE_ERROR);
		};
	}

	/** A channel is being loaded; pages show their own sign. */
	static boolean isWaiting(Stage stage, boolean page, int playbackState) {
		return (stage == Stage.WATCH) && !page &&
				((playbackState == PlaybackStateCompat.STATE_CONNECTING) ||
						(playbackState == PlaybackStateCompat.STATE_BUFFERING));
	}

	/**
	 * Keys and list step aside for the full picture, a video or the road, and return on touch. While
	 * the driving cover is up the keys stay, so that the sound can be changed.
	 */
	static boolean mayHide(Stage stage, boolean covered) {
		return (stage != Stage.BROWSE) && !covered;
	}

	/** No list over the driving cover. */
	static boolean mayShowMenu(Stage stage, boolean covered, @Nullable Source source) {
		return !covered && (source != null) && (stage != Stage.BROWSE) && (stage != Stage.LISTEN) &&
				!source.isWeb();
	}

	/** A page of the web is on the screen or right under the road. */
	static boolean isPage(Stage stage) {
		return (stage == Stage.BROWSE) || (stage == Stage.LISTEN);
	}

	/**
	 * The road takes the place of the music page by itself.
	 *
	 * @param untouched how long nobody touched the page
	 * @param playing   how long the music has been playing
	 */
	static boolean coversMusic(Stage stage, boolean inputActive, long untouched, long playing) {
		return (stage == Stage.BROWSE) && !inputActive && (untouched >= MUSIC_UNTOUCHED) &&
				(playing >= MUSIC_PLAYING);
	}

	/** Long enough to look through the covers and choose. */
	static final long MUSIC_UNTOUCHED = 15_000L;
	/** After a choice the road comes sooner. */
	static final long MUSIC_CHOSEN = 4000L;
	static final long MUSIC_PLAYING = 3000L;

	/** The idle screen lists channels or stations, whichever was asked for last. */
	static Source homeSource(@Nullable Source wanted) {
		return ((wanted != null) && wanted.isLibrary()) ? wanted : Source.TV;
	}

	/** One or two letters for a station without a picture. */
	static String initials(CharSequence name) {
		StringBuilder b = new StringBuilder(2);
		for (String word : name.toString().trim().split("[\\s.]+")) {
			if (word.isEmpty() || !Character.isLetterOrDigit(word.codePointAt(0))) continue;
			b.appendCodePoint(word.codePointAt(0));
			if (b.length() >= 2) break;
		}
		return b.toString();
	}

	/** A calm colour that a station always has; white letters stay readable on it. */
	static int stationColor(CharSequence name) {
		int hue = Math.floorMod(name.toString().hashCode() * 37, 12) * 30;
		return HUES[hue / 30];
	}

	private static final int[] HUES = {0xFF9A3B3B, 0xFF9A5A2C, 0xFF7E661F, 0xFF56702B, 0xFF2F7440, 0xFF1F7560,
			0xFF1F6F85, 0xFF2D5F9C, 0xFF4A4FA6, 0xFF6C47A3, 0xFF8A3F92, 0xFF99396C};

	/** A site draws its own controls along the bottom edge: the picture is raised over the keys. */
	static boolean liftsPicture(Stage stage, int fragmentId, boolean keysShown) {
		return (stage == Stage.WATCH) && keysShown && (fragmentId == R.id.web_browser_fragment);
	}

	@Nullable
	static Source sourceOf(int fragmentId, @Nullable Source web) {
		if (fragmentId == R.id.tv_fragment) return Source.TV;
		if (fragmentId == R.id.youtube_fragment) return Source.YOUTUBE;
		if (fragmentId == R.id.web_browser_fragment) return web;
		return null;
	}

	static int menuWidthDp(int screenWidthDp) {
		return Math.min(MENU_MAX_WIDTH_DP, Math.round(screenWidthDp * 0.46F));
	}

	enum Labels {
		/** Every key has its word. */
		ALL,
		/** Words only where they are needed: the chosen key and keys without the icon of their app. */
		SOME,
		/** As above, and the keys move closer together. */
		TIGHT
	}

	/** @param all width of the row with every word, {@code some} with the needed ones only */
	static Labels labels(int room, int all, int some) {
		return (all <= room) ? Labels.ALL : (some <= room) ? Labels.SOME : Labels.TIGHT;
	}

	/** Black or white, whichever reads better on the colour. */
	static int textOn(int color) {
		return (brightness(color) > 120) ? 0xFF07130E : 0xFFFFFFFF;
	}

	/** The default Turkish radio playlist is not a channel list, even though TV also exposes it. */
	static boolean isDefaultRadioUrl(@Nullable String url) {
		if (url == null) return false;
		try {
			URI uri = new URI(url.trim());
			String path = uri.getPath();
			if (!"https".equalsIgnoreCase(uri.getScheme()) ||
					!"all.api.radio-browser.info".equalsIgnoreCase(uri.getHost()) || path == null) {
				return false;
			}
			while ((path.length() > 1) && path.endsWith("/")) {
				path = path.substring(0, path.length() - 1);
			}
			return "/m3u/stations/search".equals(path);
		} catch (URISyntaxException e) {
			return false;
		}
	}

	private static double brightness(int color) {
		return 0.299 * ((color >> 16) & 0xFF) + 0.587 * ((color >> 8) & 0xFF) + 0.114 * (color & 0xFF);
	}

	static String time(long millis) {
		long s = Math.max(0, millis / 1000);
		return (s >= 3600) ? String.format(java.util.Locale.ROOT, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) :
				String.format(java.util.Locale.ROOT, "%d:%02d", s / 60, s % 60);
	}
}
