package me.aap.fermata.addon.radio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.File;
import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.nio.file.Files;
import java.util.List;

import me.aap.fermata.addon.radio.ReadyStations.Station;

public class ReadyStationsTest {
	@Test
	public void readsNameGroupAndAddress() throws IOException {
		List<Station> all = ReadyStations.parse(new StringReader("#EXTM3U\n# note\n" +
				"#EXTINF:-1 group-title=\"Türkü ve arabesk\",Radyo A, B\nhttps://a.example/a\n" +
				"#EXTINF:-1 group-title=\"X\",No address\n#EXTINF:-1 group-title=\"X\",Wrong\nfile:///etc\n" +
				"#EXTINF:-1 group-title=\"X\",Radyo A, B\nhttps://a.example/again\n"));
		assertEquals(1, all.size());
		assertEquals("Radyo A, B", all.get(0).name());
		assertEquals("Türkü ve arabesk", all.get(0).group());
		assertEquals("https://a.example/a", all.get(0).url());
		assertNull(ReadyStations.find(all, "Wrong"));
	}

	@Test
	public void aPageThatIsNoListGivesNothing() throws IOException {
		assertTrue(ReadyStations.parse(new StringReader("<html>\nhttps://a.example/a\n")).isEmpty());
		assertTrue(ReadyStations.parse(new StringReader("")).isEmpty());
	}

	@Test
	public void theListInsideTheAppIsUsable() throws IOException {
		File file = new File("../../tv/radyo.m3u");
		if (!file.isFile()) file = new File("tv/radyo.m3u");
		try (Reader in = Files.newBufferedReader(file.toPath())) {
			List<Station> all = ReadyStations.parse(in);
			assertTrue("stations: " + all.size(), all.size() >= 50);
			assertEquals("Türkçe pop", ReadyStations.groups(all).keySet().iterator().next());
			for (String name : new String[]{"Kral FM", "Power Türk", "TRT FM", "NTV Radyo", "TRT Türkü"}) {
				assertNotNull(name, ReadyStations.find(all, name));
			}
		}
	}
}
