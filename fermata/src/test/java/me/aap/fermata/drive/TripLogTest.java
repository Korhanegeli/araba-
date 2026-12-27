package me.aap.fermata.drive;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class TripLogTest {
	@Test
	public void addsWayAndTimeOfOneDay() {
		TripLog.Day d = new TripLog.Day();
		for (int s = 0; s <= 600; s++) d.fix("a", s * 1000L, 10, true);
		assertEquals(6000, d.meters, 0.1);
		assertEquals(600_000L, d.millis);
	}

	@Test
	public void aRedLightCountsAParkedCarDoesNot() {
		TripLog.Day d = new TripLog.Day();
		d.fix("a", 0, 0, true);
		d.fix("a", 1000, 10, true);
		for (int s = 2; s < 60; s++) d.fix("a", s * 1000L, 0.4F, false);
		d.fix("a", 60_000, 10, true);
		assertEquals(60_000L, d.millis);
		assertEquals(20, d.meters, 0.1);
		for (int s = 61; s < 3600; s++) d.fix("a", s * 1000L, 0.4F, false);
		d.fix("a", 3_600_000, 10, true);
		assertEquals(60_000L, d.millis);
	}

	@Test
	public void aTunnelIsPartOfTheWayAndALostSignalIsNot() {
		TripLog.Day d = new TripLog.Day();
		d.fix("a", 0, 0, true);
		d.fix("a", 90_000, 1800, true);
		assertEquals(1800, d.meters, 0.1);
		d.fix("a", 90_000 + TripLog.MAX_GAP_MILLIS + 1, 9000, true);
		assertEquals(1800, d.meters, 0.1);
		d.pause();
		d.fix("a", 900_000, 9000, true);
		assertEquals(1800, d.meters, 0.1);
	}

	@Test
	public void everyDayStartsAtZero() {
		TripLog.Day d = new TripLog.Day();
		d.fix("a", 0, 0, true);
		d.fix("a", 1000, 15, true);
		d.fix("b", 2000, 15, true);
		assertEquals(15, d.meters, 0.1);
		assertEquals("b", d.date);
	}

	@Test
	public void kilometresReadWell() {
		assertEquals("0,8", TripLog.km(0.82));
		assertEquals("34", TripLog.km(34.4));
		assertEquals("10", TripLog.km(9.97));
	}
}
