package me.aap.fermata.addon.tv.m3u;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import me.aap.utils.net.http.HttpFileDownloader;
import me.aap.utils.pref.BasicPreferenceStore;

public class BundledChannelsTest {
	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	@Test
	public void copyIsUsedAtOnceAndAskedForAgainSoon() throws Exception {
		BasicPreferenceStore prefs = new BasicPreferenceStore();
		prefs.applyIntPref(HttpFileDownloader.MAX_AGE, 24 * 60 * 60);
		prefs.applyStringPref(HttpFileDownloader.ETAG, "old");
		prefs.applyStringPref(HttpFileDownloader.ENCODING, "gzip");
		File cache = new File(folder.getRoot(), "tvm3u/1.m3u");
		byte[] list = "#EXTM3U\n".getBytes(StandardCharsets.UTF_8);
		long now = 1_800_000_000_000L;

		BundledChannels.install(new ByteArrayInputStream(list), cache, prefs, now);

		assertArrayEquals(list, Files.readAllBytes(cache.toPath()));
		assertEquals(1, cache.getParentFile().list().length);
		assertNull(prefs.getStringPref(HttpFileDownloader.ETAG));
		assertNull(prefs.getStringPref(HttpFileDownloader.ENCODING));
		long freshUntil = prefs.getLongPref(HttpFileDownloader.TIMESTAMP) +
				prefs.getIntPref(HttpFileDownloader.MAX_AGE) * 1000L;
		assertEquals(now + BundledChannels.FRESH_MS, freshUntil);
	}

	@Test
	public void theListOfTheRepositoryIsACompletePlaylist() throws Exception {
		Path dir = Path.of("").toAbsolutePath();
		while (!Files.isRegularFile(dir.resolve("settings.gradle"))) dir = dir.getParent();
		List<String> lines = Files.readAllLines(dir.resolve("tv/" + BundledChannels.ASSET));
		assertEquals("#EXTM3U", lines.get(0));
		long channels = lines.stream().filter(l -> l.startsWith("#EXTINF:")).count();
		long streams = lines.stream().filter(l -> l.startsWith("https://")).count();
		assertTrue(channels >= 40);
		assertEquals(channels, streams);
		String build = new String(
				Files.readAllBytes(dir.resolve("fermata/build.gradle")), StandardCharsets.UTF_8);
		assertTrue(build.contains("sourceSets.main.assets.srcDir \"${rootDir}/tv\""));
	}
}
