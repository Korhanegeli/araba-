package me.aap.fermata.addon.tv.m3u;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

import me.aap.fermata.vfs.m3u.M3uFile;
import me.aap.utils.app.App;
import me.aap.utils.net.http.HttpFileDownloader;
import me.aap.utils.pref.PreferenceStore;

/**
 * The ready made channel list travels inside the app ({@code tv/turkiye.m3u} of this repository), so
 * that the channels are there at once, also without a connection. The list on the internet replaces
 * it soon after.
 */
public final class BundledChannels {
	/** The broadcasters' own free streams, kept in this repository: {@code tv/turkiye.m3u}. */
	public static final String URL = "https://raw.githubusercontent.com/" +
			"yazilimvar-design/araba-/boreal/tv/turkiye.m3u";
	static final String ASSET = "turkiye.m3u";
	/** How long the copy counts as fresh before the list on the internet is asked. */
	static final long FRESH_MS = 10 * 60 * 1000L;
	/** A slow connection must not keep the channels waiting: the saved list is used instead. */
	private static final int RESPONSE_TIMEOUT = 8;

	private BundledChannels() {
	}

	static boolean isDefaultList(M3uFile file) {
		return URL.equals(file.getUrl());
	}

	static boolean isNeeded(M3uFile file) {
		return isDefaultList(file) && !file.getLocalFile().isFile();
	}

	/** Reads and writes files, not for the main thread. */
	static void install(M3uFile file) throws IOException {
		try (InputStream in = App.get().getAssets().open(ASSET)) {
			install(in, file.getLocalFile(), file.getPrefs(), System.currentTimeMillis());
		}
	}

	static void install(InputStream in, File cache, PreferenceStore prefs, long now)
			throws IOException {
		File dir = cache.getAbsoluteFile().getParentFile();
		if (dir != null) Files.createDirectories(dir.toPath());
		File tmp = new File(dir, cache.getName() + ".bundled");
		try {
			Files.copy(in, tmp.toPath(), StandardCopyOption.REPLACE_EXISTING);
			Files.move(tmp.toPath(), cache.toPath(), StandardCopyOption.REPLACE_EXISTING);
		} finally {
			Files.deleteIfExists(tmp.toPath());
		}
		long maxAge = prefs.getIntPref(HttpFileDownloader.MAX_AGE) * 1000L;
		try (PreferenceStore.Edit e = prefs.editPreferenceStore()) {
			// What is known about an earlier download does not describe this copy.
			e.removePref(HttpFileDownloader.ETAG);
			e.removePref(HttpFileDownloader.ENCODING);
			e.removePref(HttpFileDownloader.CHARSET);
			e.setLongPref(HttpFileDownloader.TIMESTAMP, now - Math.max(0L, maxAge - FRESH_MS));
		}
	}

	static void limitWaiting(M3uFile file) {
		if (isDefaultList(file) && (file.getResponseTimeout() != RESPONSE_TIMEOUT)) {
			file.setResponseTimeout(RESPONSE_TIMEOUT);
		}
	}
}
