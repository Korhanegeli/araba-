package me.aap.fermata.ui.fragment;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class DashboardSmartTopVisibilityTest {
	@Test
	public void phoneNeverShowsSmartTop() {
		assertFalse(DashboardModelBuilder.shouldShowSmartTop(false));
	}

	@Test
	public void everyAutomotiveHostShowsSmartTopRegardlessOfWidth() {
		assertTrue(DashboardModelBuilder.shouldShowSmartTop(true));
	}
}
