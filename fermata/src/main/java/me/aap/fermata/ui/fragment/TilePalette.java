package me.aap.fermata.ui.fragment;

/**
 * Gradient accents of the home tiles: {lighter, darker}. Titles are white and subtitles light
 * grey, so every lighter stop is dark enough for 4.5:1 text contrast (checked by a unit test,
 * including the faint circle drawn over the tile).
 */
final class TilePalette {
	static final String TV = "tv";
	static final String RADIO = "radio";
	static final String YOUTUBE = "youtube";
	static final String NETFLIX = "netflix";
	static final String PRIME = "prime";
	static final String TVPLUS = "tvplus";
	static final String BEIN = "bein";
	static final String YT_MUSIC = "ytmusic";
	static final String SPOTIFY = "spotify";
	static final String ROUTE = "route";
	static final String GAMES = "games";
	static final String KID = "kid";
	static final String SETTINGS = "settings";
	static final String BLUE = "blue";
	static final String CEDAR = "cedar";
	static final String PLACE = "place";

	static final String[] KEYS = {TV, RADIO, YOUTUBE, NETFLIX, PRIME, TVPLUS, BEIN, YT_MUSIC, SPOTIFY, ROUTE, GAMES,
			KID, SETTINGS, BLUE, CEDAR};
	/** Colour of the text on the tiles. */
	static final int TITLE = 0xFFFFFFFF;
	static final int SUBTITLE = 0xFFEDEDED;
	/** Opacity of the white circle decoration (percent); contrast is checked under it. */
	static final int BUBBLE_PERCENT = 10;

	private TilePalette() {
	}

	/** Icon colour of a small tile: light on the night surface, deep on the day surface. */
	static int accent(String key, boolean dark) {
		return switch (key) {
			case YT_MUSIC -> dark ? 0xFFF0B27E : 0xFF9A4A12;
			case SPOTIFY -> dark ? 0xFF86DDA6 : 0xFF0A6B32;
			case KID -> dark ? 0xFFE3A6D8 : 0xFF8B2F78;
			case ROUTE -> dark ? 0xFFBFB0F2 : 0xFF5B3FA8;
			case PLACE -> dark ? 0xFFF0C06A : 0xFF7A5200;
			default -> dark ? 0xFFC3D2CB : 0xFF3F544A;
		};
	}

	static int[] of(String key) {
		return switch (key) {
			case TV -> new int[]{0xFF186A4E, 0xFF0E4634};
			case RADIO -> new int[]{0xFF13606C, 0xFF0A3C46};
			case YOUTUBE -> new int[]{0xFF9C3E35, 0xFF6E2421};
			case NETFLIX -> new int[]{0xFF8E2648, 0xFF54152F};
			case PRIME -> new int[]{0xFF1F618B, 0xFF123A64};
			case TVPLUS -> new int[]{0xFF7A4A12, 0xFF33200C};
			case BEIN -> new int[]{0xFF5B2A86, 0xFF260E3A};
			case YT_MUSIC -> new int[]{0xFF874920, 0xFF9A3412};
			case SPOTIFY -> new int[]{0xFF126832, 0xFF0A5C2B};
			case ROUTE -> new int[]{0xFF5F4F8E, 0xFF4C1D95};
			case GAMES -> new int[]{0xFF71551E, 0xFF8A4B08};
			case KID -> new int[]{0xFF8B4168, 0xFF9D174D};
			case SETTINGS -> new int[]{0xFF4E5A6C, 0xFF1E293B};
			case BLUE -> new int[]{0xFF2858A7, 0xFF17306F};
			default -> new int[]{0xFF1A664A, 0xFF143D2E};
		};
	}
}
