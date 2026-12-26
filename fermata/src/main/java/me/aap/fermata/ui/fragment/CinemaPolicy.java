package me.aap.fermata.ui.fragment;

import androidx.annotation.Nullable;

import me.aap.fermata.R;

/** Rules of the car screen: what is on it, and when the keys and the list may step aside. */
final class CinemaPolicy {
	/** Below this width the keys show their icons only, except the selected one. */
	static final int LABELS_MIN_WIDTH_DP = 740;
	/** The computer version key needs room too. */
	static final int LABELS_MIN_WIDTH_WEB_DP = 900;
	static final int MENU_MAX_WIDTH_DP = 400;

	enum Source {TV, YOUTUBE, NETFLIX, PRIME, VIDEOS;

		/** The sources whose list is ours; the others are pages with their own. */
		boolean isLibrary() {
			return (this == TV) || (this == VIDEOS);
		}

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
		if (fragmentId == R.id.folders_fragment) return Source.VIDEOS;
		if (fragmentId == R.id.web_browser_fragment) return web;
		return null;
	}

	static int menuWidthDp(int screenWidthDp) {
		return Math.min(MENU_MAX_WIDTH_DP, Math.round(screenWidthDp * 0.46F));
	}

	static boolean showsLabel(int screenWidthDp, boolean selected, boolean webPage) {
		return selected ||
				(screenWidthDp >= (webPage ? LABELS_MIN_WIDTH_WEB_DP : LABELS_MIN_WIDTH_DP));
	}

	/** The theme's colour, or the Boreal mint where that is too dark for the dark panels. */
	static int accent(int themeAccent) {
		return (brightness(themeAccent) < 110) ? 0xFF7FD3A9 : themeAccent;
	}

	/** Black or white, whichever reads better on the colour. */
	static int textOn(int color) {
		return (brightness(color) > 140) ? 0xFF07130E : 0xFFFFFFFF;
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
