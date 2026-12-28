package me.aap.fermata.ui.road;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.File;
import java.time.Instant;

public class RoadPolicyTest {
	private static final float NONE = Float.NaN;

	@Test
	public void aRoadThatEndsTheAppIsNotStartedAgainAndAgain() {
		assertFalse(RoadPolicy.endsTheApp(0));
		assertFalse("the phone may have closed the app once by itself", RoadPolicy.endsTheApp(1));
		assertTrue(RoadPolicy.endsTheApp(2));
	}

	@Test
	public void theDrawingProgramHasNoTables() throws Exception {
		java.io.File f = new java.io.File("src/main/assets/yol/photo.js");
		if (!f.exists()) f = new java.io.File("fermata/src/main/assets/yol/photo.js");
		String page = new String(java.nio.file.Files.readAllBytes(f.toPath()), java.nio.charset.StandardCharsets.UTF_8);
		// Some graphics drivers fail on them.
		assertFalse(java.util.regex.Pattern.compile("const (float|vec3) \\w+\\[").matcher(page).find());
	}

	@Test
	public void theSkyFollowsTheWeather() {
		assertEquals("clear", RoadPolicy.air(0));
		assertEquals("clear", RoadPolicy.air(2));
		assertEquals("cloudy", RoadPolicy.air(3));
		assertEquals("fog", RoadPolicy.air(48));
		assertEquals("rain", RoadPolicy.air(51));
		assertEquals("rain", RoadPolicy.air(67));
		assertEquals("snow", RoadPolicy.air(71));
		assertEquals("rain", RoadPolicy.air(81));
		assertEquals("snow", RoadPolicy.air(86));
		assertEquals("storm", RoadPolicy.air(95));
	}

	@Test
	public void theHourFollowsTheSunInAnkara() {
		// 27 December 2026: sunrise 08:05, sunset 17:28 in Turkey (UTC+3).
		assertEquals("night", hour("2026-12-27T04:20:00Z"));
		assertEquals("dusk", hour("2026-12-27T05:05:00Z"));
		assertEquals("day", hour("2026-12-27T09:00:00Z"));
		assertEquals("dusk", hour("2026-12-27T14:28:00Z"));
		assertEquals("night", hour("2026-12-27T15:15:00Z"));
		// In June the sun is still up at eight in the evening.
		assertEquals("day", hour("2026-06-21T16:30:00Z"));
		assertEquals(0, RoadPolicy.sunHeight(39.9, 32.9, millis("2026-12-27T14:28:00Z")), 1.5);
	}

	@Test
	public void inTownItIsAlwaysTheTown() {
		RoadPolicy.Land land = new RoadPolicy.Land(0);
		assertEquals("street", land.name("clear", 0));
		// An hour of stop and go, with a short sprint on the ring road.
		for (int i = 0; i < 60; i++) {
			drive(land, 45, 40);
			drive(land, 0, 20);
			if (i % 10 == 0) drive(land, 98, 30);
			assertEquals("street", land.name("rain", 0));
		}
		assertEquals("forest", land.name("snow", 0));
	}

	@Test
	public void outsideCoastAndForestTakeTurns() {
		RoadPolicy.Land land = new RoadPolicy.Land(0);
		drive(land, 115, 95);
		assertEquals("coast", land.name("clear", 0));
		drive(land, 0, 600); // a rest beside the road changes nothing
		assertEquals("coast", land.name("clear", 0));
		drive(land, 115, 360);
		assertEquals("forest", land.name("clear", 0));
		drive(land, 50, 60); // a village
		assertEquals("forest", land.name("clear", 0));
		drive(land, 50, 90);
		assertEquals("street", land.name("clear", 0));
	}

	@Test
	public void aChosenRoadStays() {
		RoadPolicy.Land land = new RoadPolicy.Land(0);
		String[] roads = {"street", "city", "coast", "forest"};
		for (int i = 0; i < roads.length; i++) assertEquals(roads[i], land.name("clear", i + 1));
		drive(land, 120, 200);
		assertEquals("street", land.name("rain", 1));
		// There is only one winter road.
		assertEquals("forest", land.name("snow", 1));
		// An unknown choice of a newer version falls back to the place.
		assertEquals("coast", land.name("clear", 9));
	}

	private static void drive(RoadPolicy.Land land, float kmh, int seconds) {
		for (int i = 0; i < 2 * seconds; i++) land.drive(kmh, 500);
	}

	@Test
	public void theCarStandsWhenTheRealOneStands() {
		RoadPolicy.Speed s = new RoadPolicy.Speed();
		assertEquals(0, s.update(NONE, false, 0), 0);
		assertFalse(s.isKnown());
		assertEquals(0, s.update(1.8F, false, 1000), 0);
		assertTrue(s.isKnown());
		assertEquals(42, s.update(42, true, 2000), 0);
	}

	@Test
	public void aTunnelDoesNotStopTheCarButHidesTheNumber() {
		RoadPolicy.Speed s = new RoadPolicy.Speed();
		s.update(80, true, 0);
		assertEquals(80, s.update(NONE, true, 120_000), 0);
		assertFalse(s.isKnown());
		assertEquals(80, s.update(NONE, false, 10_000), 0);
		assertEquals(0, s.update(NONE, false, 20_000), 0);
	}

	@Test
	public void thePageIsInsideTheApp() {
		File dir = new File("src/main/assets/yol");
		for (String f : new String[]{"index.html", "app.js", "lands.js", "core.js", "photo.js", "scene.js",
				"gauges.js"}) assertTrue(f, new File(dir, f).isFile());
		String[] pictures = new File(dir, "img").list();
		assertTrue((pictures != null) && (pictures.length == 103));
	}

	private static String hour(String time) {
		return RoadPolicy.hour(39.9, 32.9, millis(time));
	}

	private static long millis(String time) {
		return Instant.parse(time).toEpochMilli();
	}

	@Test
	public void thePlateSaysWhatTheOwnerChose() {
		assertEquals("06 BOREAL", RoadPolicy.plate(RoadPolicy.PLATE_BOREAL, "34 abc"));
		assertEquals("BERAAT 06", RoadPolicy.plate(RoadPolicy.PLATE_OWN, " beraat-06 "));
		assertEquals("DENİZ", RoadPolicy.plate(RoadPolicy.PLATE_OWN, "deniz"));
		assertEquals("06 BOREAL", RoadPolicy.plate(RoadPolicy.PLATE_OWN, " '); "));
		assertEquals("", RoadPolicy.plate(RoadPolicy.PLATE_OFF, "34 abc"));
		assertEquals("ABCDEFGHIJKL", RoadPolicy.plateText("abcdefghijklmnop".replace("i", "I")));
	}

	@Test
	public void everyChoiceIsKnownToThePage() throws Exception {
		java.nio.file.Path yol = java.nio.file.Paths.get("src/main/assets/yol");
		String gauges = new String(java.nio.file.Files.readAllBytes(yol.resolve("gauges.js")),
				java.nio.charset.StandardCharsets.UTF_8);
		String core = new String(java.nio.file.Files.readAllBytes(yol.resolve("core.js")),
				java.nio.charset.StandardCharsets.UTF_8);
		for (String g : RoadPolicy.GAUGES) assertTrue(g, gauges.contains("\t" + g + ": (g, V, v, a) =>"));
		for (String p : RoadPolicy.PAINTS) assertTrue(p, p.equals("green") || core.contains(p + ": ["));
		assertEquals("pair", RoadPolicy.GAUGES[RoadPolicy.WITH_COMPASS]);
		assertEquals("plain", RoadPolicy.choice(RoadPolicy.GAUGES, 99));
	}
}
