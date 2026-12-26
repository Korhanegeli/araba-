package me.aap.fermata.ui.fragment;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class DashboardGridPolicyTest {
	@Test
	public void phoneHasTwoColumnsOfEqualTiles() {
		int spans = DashboardGridPolicy.gridSpans(2);
		assertEquals(2, spans);
		assertEquals(1, DashboardGridPolicy.itemSpan(false, false, spans));
		assertEquals(1, DashboardGridPolicy.itemSpan(true, false, spans));
	}

	@Test
	public void wideScreenRowHoldsFourLargeOrSevenSmallTiles() {
		int spans = DashboardGridPolicy.gridSpans(4);
		assertEquals(spans, 4 * DashboardGridPolicy.itemSpan(false, false, spans));
		assertEquals(spans, 7 * DashboardGridPolicy.itemSpan(true, false, spans));
	}

	@Test
	public void fourTilesFillThePhoneScreenWithinLimits() {
		// Two rows share 600; a short screen keeps the minimum and scrolls, a tall one stops growing.
		assertEquals(288, DashboardGridPolicy.tileHeight(600, 4, 2, 12, 168, 300));
		assertEquals(168, DashboardGridPolicy.tileHeight(200, 4, 2, 12, 168, 300));
		assertEquals(300, DashboardGridPolicy.tileHeight(2000, 4, 2, 12, 168, 300));
		assertEquals(168, DashboardGridPolicy.tileHeight(0, 4, 2, 12, 168, 300));
		assertEquals(288, DashboardGridPolicy.tileHeight(300, 4, 4, 12, 168, 300));
	}

	@Test
	public void shelfAndPlaybackPanelsAlwaysSpanTheFullRow() {
		for (int columns = 1; columns <= 4; columns++) {
			int spans = DashboardGridPolicy.gridSpans(columns);
			assertEquals(spans, DashboardGridPolicy.itemSpan(false, true, spans));
		}
	}
}
