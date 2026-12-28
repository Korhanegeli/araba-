package me.aap.fermata.setup;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.provider.Settings;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import me.aap.fermata.privileged.ShellCommand;

/**
 * What the phone itself can tell about whether Android Auto will list Boreal. Android Auto's own
 * "unknown sources" switch and launcher list cannot be read.
 */
public final class VisibilityReport {
	static final String ANDROID_AUTO = "com.google.android.projection.gearhead";

	/** Android Auto shows apps with such a service under "Customize launcher". */
	private static final String CAR_ENTRY =
			"com.google.android.gms.car.category.CATEGORY_PROJECTION";

	enum Verdict { NO_ANDROID_AUTO, NO_CAR_ENTRY, WRONG_INSTALLER, OK }

	@Nullable final String androidAutoVersion;
	@Nullable final String installer;
	final boolean carEntry;
	final boolean developerOptions;
	final Verdict verdict;

	private VisibilityReport(@Nullable String androidAutoVersion, @Nullable String installer,
			boolean carEntry, boolean developerOptions) {
		this.androidAutoVersion = androidAutoVersion;
		this.installer = installer;
		this.carEntry = carEntry;
		this.developerOptions = developerOptions;
		verdict = verdict(androidAutoVersion != null, carEntry, installer);
	}

	static Verdict verdict(boolean androidAuto, boolean carEntry, @Nullable String installer) {
		if (!androidAuto) return Verdict.NO_ANDROID_AUTO;
		if (!carEntry) return Verdict.NO_CAR_ENTRY;
		return ShellCommand.INSTALLER.equals(installer) ? Verdict.OK : Verdict.WRONG_INSTALLER;
	}

	@NonNull
	static VisibilityReport read(@NonNull Context context) {
		PackageManager packages = context.getPackageManager();
		String own = context.getPackageName();
		String version = null;
		try {
			var info = packages.getPackageInfo(ANDROID_AUTO, 0);
			version = (info.versionName == null) ? "?" : info.versionName;
		} catch (PackageManager.NameNotFoundException ignored) {
		}
		boolean entry = !packages.queryIntentServices(
				new Intent(Intent.ACTION_MAIN).addCategory(CAR_ENTRY).setPackage(own), 0).isEmpty();
		boolean developer = Settings.Global.getInt(context.getContentResolver(),
				Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) != 0;
		return new VisibilityReport(version, installer(packages, own), entry, developer);
	}

	/** The car hides "Boreal" and shows only its empty media entry. */
	public static boolean isHiddenInCar(@NonNull Context context) {
		return !ShellCommand.INSTALLER.equals(installer(context.getPackageManager(), context.getPackageName()));
	}

	@SuppressWarnings("deprecation")
	@Nullable
	private static String installer(PackageManager packages, String own) {
		try {
			return (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
					? packages.getInstallSourceInfo(own).getInstallingPackageName()
					: packages.getInstallerPackageName(own);
		} catch (PackageManager.NameNotFoundException | IllegalArgumentException e) {
			return null;
		}
	}
}
