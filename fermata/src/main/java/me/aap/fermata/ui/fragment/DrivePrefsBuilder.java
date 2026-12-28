package me.aap.fermata.ui.fragment;

import me.aap.fermata.R;
import me.aap.fermata.drive.DriveGuard;
import me.aap.fermata.drive.DrivePermissionActivity;
import me.aap.fermata.ui.activity.MainActivityDelegate;
import me.aap.fermata.ui.activity.MainActivityPrefs;
import me.aap.utils.pref.PreferenceSet;

final class DrivePrefsBuilder {
	private DrivePrefsBuilder() {
	}

	static void add(MainActivityDelegate activity, PreferenceSet parent) {
		PreferenceSet drive = parent.subSet(o -> {
			o.title = R.string.drive_settings;
			o.icon = R.drawable.boreal_ic_shield;
		});
		drive.addBooleanPref(o -> {
			o.title = R.string.drive_speed_lock_title;
			o.subtitle = R.string.drive_speed_lock_sub;
			o.pref = DriveGuard.SPEED_LOCK;
			o.store = MainActivityPrefs.get();
		});
		drive.addBooleanPref(o -> {
			o.title = R.string.drive_warning_title;
			o.subtitle = R.string.drive_warning_sub;
			o.pref = DriveGuard.WARNING;
			o.store = MainActivityPrefs.get();
		});
		drive.addButton(o -> {
			o.title = R.string.drive_location_allow;
			o.subtitle = R.string.drive_location_title;
			o.onClick = () -> DrivePermissionActivity.open(activity.getContext());
		});
	}
}
