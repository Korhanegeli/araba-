package me.aap.fermata.media.engine;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

import org.junit.Test;

public class PictureLimitTest {
	@Test
	public void theOwnersChoiceCountsOnThePhoneAndInTheCar() {
		assertSame(PictureLimit.CAR, PictureLimit.of(true, 0));
		assertSame(PictureLimit.FULL, PictureLimit.of(false, 0));
		for (boolean car : new boolean[]{true, false}) {
			assertEquals(480, PictureLimit.of(car, 1).height);
			assertEquals(720, PictureLimit.of(car, 2).height);
			assertEquals(1080, PictureLimit.of(car, 3).height);
		}
	}
}
