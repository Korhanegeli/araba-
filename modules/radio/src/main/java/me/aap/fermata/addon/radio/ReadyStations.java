package me.aap.fermata.addon.radio;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import me.aap.utils.app.App;
import me.aap.utils.async.FutureSupplier;
import me.aap.utils.log.Log;

/**
 * The ready made stations ({@code tv/radyo.m3u} of this repository). The list travels inside the app,
 * so it is there at once; the copy on the internet replaces it once a day.
 */
final class ReadyStations {
	private static final String ADDRESS = "https://raw.githubusercontent.com/" +
			"yazilimvar-design/araba-/boreal/tv/radyo.m3u";
	private static final String ASSET = "radyo.m3u";
	private static final long MAX_AGE = 24 * 60 * 60 * 1000L;
	private static final int TIMEOUT = 8000;
	private static final int MAX_CHARS = 256 * 1024;
	private static volatile List<Station> stations = Collections.emptyList();
	private static volatile long askedAt;

	private ReadyStations() {
	}

	/** Known by its name, so that a changed address does not lose a favourite. */
	record Station(String group, String name, String url) {
	}

	static FutureSupplier<List<Station>> get() {
		List<Station> known = stations;
		if (!known.isEmpty()) {
			refresh();
			return me.aap.utils.async.Completed.completed(known);
		}
		return App.get().execute(ReadyStations::load).onSuccess(s -> refresh());
	}

	@Nullable
	static Station find(List<Station> all, String name) {
		for (Station s : all) if (s.name.equals(name)) return s;
		return null;
	}

	/** The groups in the order of the list. */
	static Map<String, List<Station>> groups(List<Station> all) {
		Map<String, List<Station>> groups = new LinkedHashMap<>();
		for (Station s : all) groups.computeIfAbsent(s.group, k -> new ArrayList<>()).add(s);
		return groups;
	}

	/** Lines that do not make sense are skipped; a page that is not a list gives nothing. */
	@NonNull
	static List<Station> parse(Reader in) throws IOException {
		List<Station> list = new ArrayList<>();
		BufferedReader r = new BufferedReader(in);
		String line = r.readLine();
		if ((line == null) || !line.replace("\uFEFF", "").startsWith("#EXTM3U")) return list;
		String group = "";
		String name = null;
		int chars = 0;
		while (((line = r.readLine()) != null) && ((chars += line.length()) < MAX_CHARS)) {
			line = line.trim();
			if (line.startsWith("#EXTINF")) {
				int comma = line.lastIndexOf("\",");
				name = (comma < 0) ? null : line.substring(comma + 2).trim();
				int start = line.indexOf("group-title=\"");
				group = ((start < 0) || (comma < start + 13)) ? "" :
						line.substring(start + 13, line.indexOf('"', start + 13));
			} else if (!line.isEmpty() && (line.charAt(0) != '#')) {
				if ((name != null) && !name.isEmpty() && RadioSource.restore("x", name, line).isValid() &&
						(find(list, name) == null)) list.add(new Station(group, name, line));
				name = null;
			}
		}
		return list;
	}

	private static File copy() {
		return new File(App.get().getFilesDir(), ASSET);
	}

	private static List<Station> load() throws IOException {
		List<Station> list = Collections.emptyList();
		File copy = copy();
		if (copy.isFile()) {
			try (Reader in = Files.newBufferedReader(copy.toPath())) {
				list = parse(in);
			} catch (IOException ex) {
				Log.e(ex, "The saved station list can not be read");
			}
		}
		if (list.isEmpty()) {
			try (Reader in = new InputStreamReader(App.get().getAssets().open(ASSET), StandardCharsets.UTF_8)) {
				list = parse(in);
			}
		}
		return stations = Collections.unmodifiableList(list);
	}

	/** Asks for a newer list, at most once an hour while that fails. */
	private static void refresh() {
		long now = System.currentTimeMillis();
		if ((askedAt != 0) && (now >= askedAt) && (now - askedAt < MAX_AGE / 24)) return;
		askedAt = now;
		App.get().execute(() -> {
			File copy = copy();
			long age = now - copy.lastModified();
			if (copy.isFile() && (age >= 0) && (age < MAX_AGE)) return null;
			download(copy);
			return null;
		}).onFailure(err -> Log.d(err, "No newer station list"));
	}

	private static void download(File copy) throws IOException {
		HttpURLConnection c = (HttpURLConnection) new URL(ADDRESS).openConnection();
		File tmp = new File(copy.getPath() + ".new");
		try {
			c.setConnectTimeout(TIMEOUT);
			c.setReadTimeout(TIMEOUT);
			if (c.getResponseCode() != HttpURLConnection.HTTP_OK) return;
			try (InputStream in = c.getInputStream()) {
				Files.copy(in, tmp.toPath(), StandardCopyOption.REPLACE_EXISTING);
			}
			List<Station> list;
			try (Reader in = Files.newBufferedReader(tmp.toPath())) {
				list = parse(in);
			}
			if (list.isEmpty()) return;
			Files.move(tmp.toPath(), copy.toPath(), StandardCopyOption.REPLACE_EXISTING);
			stations = Collections.unmodifiableList(list);
		} finally {
			c.disconnect();
			Files.deleteIfExists(tmp.toPath());
		}
	}
}
