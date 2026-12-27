package me.aap.fermata.ui.policy;

import static me.aap.fermata.ui.policy.BackNavigationPolicy.ActivityBackAction.FINISH;
import static me.aap.fermata.ui.policy.BackNavigationPolicy.ActivityBackAction.SHOW_NAV_FRAGMENT;
import static me.aap.fermata.ui.policy.BackNavigationPolicy.BackTarget.ACTIVITY_BACK;
import static me.aap.fermata.ui.policy.BackNavigationPolicy.BackTarget.NONE;
import static me.aap.fermata.ui.view.BodyLayout.Mode.BOTH;
import static me.aap.fermata.ui.view.BodyLayout.Mode.FRAME;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import me.aap.fermata.R;

public class BackNavigationPolicyTest {
	@Test
	public void topBarBackTargetFollowsRouteOnly() {
		assertEquals(NONE, BackNavigationPolicy.resolveTopBarBackTarget(false, false));
		assertEquals(NONE, BackNavigationPolicy.resolveTopBarBackTarget(true, true));
		assertEquals(ACTIVITY_BACK, BackNavigationPolicy.resolveTopBarBackTarget(true, false));
	}

	@Test
	public void fullscreenExitHonorsFragmentSplitCapability() {
		assertEquals(BOTH, BackNavigationPolicy.resolveVideoExitMode(true));
		assertEquals(FRAME, BackNavigationPolicy.resolveVideoExitMode(false));
	}

	@Test
	public void activityBackReturnsThroughNavThenPrimaryRootThenExit() {
		assertEquals(BackNavigationPolicy.ActivityBackAction.HANDLED,
				BackNavigationPolicy.resolveActivityBack(true, true, true, false, false));
		assertEquals(SHOW_NAV_FRAGMENT,
				BackNavigationPolicy.resolveActivityBack(true, false, true, false, false));
		assertEquals(BackNavigationPolicy.ActivityBackAction.SHOW_PRIMARY_ROOT,
				BackNavigationPolicy.resolveActivityBack(true, false, true, true, false));
		assertEquals(FINISH,
				BackNavigationPolicy.resolveActivityBack(true, false, true, true, true));
		assertEquals(FINISH,
				BackNavigationPolicy.resolveActivityBack(false, false, false, false, false));
	}

	@Test
	public void theInterfacePageIsLeftForTheHome() {
		assertTrue(PhoneRootPolicy.leavesForHome(RuntimeHostMode.PHONE, R.id.settings_fragment));
		assertFalse(PhoneRootPolicy.leavesForHome(RuntimeHostMode.PHONE, R.id.dashboard_fragment));
	}

	@Test
	public void phoneRootsReturnToControlWhileAutomotiveDashboardStillExits() {
		assertEquals(FINISH,
				BackNavigationPolicy.resolveActivityBack(true, false, true, true, true));
		assertEquals(BackNavigationPolicy.ActivityBackAction.SHOW_PRIMARY_ROOT,
				BackNavigationPolicy.resolveActivityBack(true, false, true, true, false));
		assertEquals(FINISH,
				BackNavigationPolicy.resolveActivityBack(true, false, true, true, true));
	}
}
