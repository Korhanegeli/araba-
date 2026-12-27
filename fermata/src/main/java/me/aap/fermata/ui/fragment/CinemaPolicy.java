package me.aap.fermata.ui.fragment;

import android.support.v4.media.session.PlaybackStateCompat;

import androidx.annotation.Nullable;

import java.net.URI;
import java.net.URISyntaxException;

import me.aap.fermata.R;

/** Rules of the car screen: what is on it, and when the keys and the list may step aside. */
final class CinemaPolicy {
	/** Below this width the keys show their icons only, except the selected one. */
	static final int LABELS_MIN_WIDTH_DP = 740;
	static final int MENU_MAX_WIDTH_DP = 400;

	enum Source {TV, YOUTUBE, NETFLIX, PRIME;

		boolean isWeb() {
			return (this == NETFLIX) || (this == PRIME);
		}
	}

	enum Stage {
		/** Nothing plays: the idle picture with the list. */
		HOME,
		/** A page or list fills the screen; the keys are docked under it. */
		BROWSE,
		/** Full screen video: keys and list appear on touch only. */
		WATCH
	}

	private CinemaPolicy() {
	}

	/** @param pageFilm a film fills the open web page without the site's own full screen */
	static Stage stage(boolean videoMode, boolean pageFilm, int fragmentId) {
		if (fragmentId == R.id.dashboard_fragment) return Stage.HOME;
		boolean film = pageFilm && (fragmentId == R.id.web_browser_fragment);
		return (videoMode || film) ? Stage.WATCH : Stage.BROWSE;
	}

	/** The app's own list pages; in the car they are only a step on the way to a video. */
	static boolean isLibraryPage(int fragmentId) {
		return (fragmentId == R.id.tv_fragment) || (fragmentId == R.id.folders_fragment) ||
				(fragmentId == R.id.favorites_fragment);
	}

	/** A list page without a picture, or a picture that ended: the channel list must come back. */
	static boolean isDeadEnd(Stage stage, int fragmentId, int playbackState) {
		if (!isLibraryPage(fragmentId)) return false;
		return switch (stage) {
			case HOME -> false;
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

	/** While the driving cover is up the keys stay, so that the sound can be changed. */
	static boolean mayHide(Stage stage, boolean covered) {
		return (stage == Stage.WATCH) && !covered;
	}

	/** No list over the driving cover. */
	static boolean mayShowMenu(Stage stage, boolean covered, @Nullable Source source) {
		return !covered && (source != null) && (stage != Stage.BROWSE) && !source.isWeb();
	}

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

	static boolean showsLabel(int screenWidthDp, boolean selected) {
		return selected || (screenWidthDp >= LABELS_MIN_WIDTH_DP);
	}

	/** The theme's colour, or the Boreal mint where that is too dark for the dark panels. */
	static int accent(int themeAccent) {
		return (brightness(themeAccent) < 110) ? 0xFF7FD3A9 : themeAccent;
	}

	/** Black or white, whichever reads better on the colour. */
	static int textOn(int color) {
		return (brightness(color) > 140) ? 0xFF07130E : 0xFFFFFFFF;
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
