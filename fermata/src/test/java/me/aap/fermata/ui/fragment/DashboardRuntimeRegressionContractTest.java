package me.aap.fermata.ui.fragment;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import org.junit.Test;

/** Source contracts for Dashboard regressions reproduced on the universal APK phone host. */
public class DashboardRuntimeRegressionContractTest {
	@Test
	public void localizedContextNeverOwnsRuntimeHostResolution() throws Exception {
		String builder = source(
				"fermata/src/main/java/me/aap/fermata/ui/fragment/DashboardModelBuilder.java");
		assertFalse(builder.contains("MainActivityDelegate.get(ctx)"));
		assertTrue(builder.contains("private final boolean automotive;"));
		assertTrue(builder.contains(
				"DashboardModelBuilder(Context ctx, PreferenceStore store, boolean automotive)"));

		String dashboard = source(
				"fermata/src/main/java/me/aap/fermata/ui/fragment/DashboardFragment.java");
		assertTrue(dashboard.contains("new DashboardModelBuilder(ctx, store,"));
		assertTrue(dashboard.contains(
				"activity.getRuntimeHostMode().usesAutomotivePresentation())"));
	}

	@Test
	public void smartTopWiresAllThreeQuickRecentRowsIntoBinder() throws Exception {
		String dashboard = source(
				"fermata/src/main/java/me/aap/fermata/ui/fragment/DashboardFragment.java");
		assertTrue(dashboard.contains(
				"List.of(recentItems[0], recentItems[1], recentItems[2])"));
		assertFalse(dashboard.contains("recentPanel, recentTitle, List.of(recentItems[0]));"));
	}

	/** Owner's decision: TV, YouTube, Netflix and Prime Video, one setup button, nothing else. */
	@Test
	public void homeListsTheFourTilesOnly() throws Exception {
		String builder = source(
				"fermata/src/main/java/me/aap/fermata/ui/fragment/DashboardModelBuilder.java");
		String rebuild = builder.substring(builder.indexOf("void rebuild("),
				builder.indexOf("private static boolean isLeading("));
		assertTrue(rebuild.contains("if (!isLeading(item)) continue;"));
		assertTrue(rebuild.contains("HomeLaunchers.services(ctx).subList(0, 2)"));
		for (String gone : new String[]{"HomeLaunchers.map", "HomeLaunchers.home", "HomeLaunchers.work",
				"HomeLaunchers.child", "favoritesShelf", "recentShelf", "DashboardCard.group",
				"getWebShortcutItems"}) {
			assertFalse(gone, builder.contains(gone));
		}
		for (String dir : new String[]{"layout", "layout-w600dp"}) {
			String layout = source("fermata/src/main/res/" + dir + "/dashboard_fragment.xml");
			assertTrue(layout.contains("@+id/boreal_setup"));
			assertFalse(layout.contains("boreal_voice"));
			assertFalse(layout.contains("boreal_lock_chip"));
		}
		assertFalse(source("fermata/src/main/java/me/aap/fermata/ui/activity/MainActivityDelegate.java")
				.contains("PhonePlaybackCarHeaderController"));
	}

	/** The localized context has no theme: colours read from it come out dark on dark. */
	@Test
	public void setupButtonTakesItsColourFromTheThemedView() throws Exception {
		String dash = source("fermata/src/main/java/me/aap/fermata/ui/fragment/DashboardFragment.java");
		assertTrue(dash.contains("BorealTiles.statusText(view.getContext())"));
		assertFalse(dash.contains("statusText(ctx)"));
	}

	private static String source(String relativePath) throws Exception {
		return new String(Files.readAllBytes(repositoryRoot().resolve(relativePath)),
				StandardCharsets.UTF_8);
	}

	private static Path repositoryRoot() {
		Path current = Paths.get(System.getProperty("user.dir")).toAbsolutePath();
		while (current != null) {
			if (Files.isRegularFile(current.resolve("settings.gradle")) &&
					Files.isDirectory(current.resolve("fermata"))) return current;
			current = current.getParent();
		}
		throw new AssertionError("Unable to locate repository root");
	}
}
