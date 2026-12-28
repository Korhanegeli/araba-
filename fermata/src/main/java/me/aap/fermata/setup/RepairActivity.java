package me.aap.fermata.setup;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.io.IOException;

import me.aap.fermata.R;
import me.aap.fermata.privileged.PairingService;
import me.aap.fermata.privileged.PhoneControl;
import me.aap.fermata.privileged.PrivilegedChannel;
import me.aap.fermata.privileged.SelfReinstall;
import me.aap.fermata.privileged.ShizukuChannel;
import me.aap.fermata.ui.activity.MainActivityDelegate;
import me.aap.fermata.update.StoreRecord;
import me.aap.utils.log.Log;

/**
 * Phone only: shows why Android Auto may not list Boreal, repairs the installer record through
 * wireless debugging or Shizuku, and holds the consent for touch control.
 */
public class RepairActivity extends AppCompatActivity {
	private static final String EASY = "boreal_store_record";
	private static final int NOTIFICATIONS = 71;
	private static final int SHIZUKU = 72;
	private static final String SHIZUKU_URL = "https://shizuku.rikka.app/download/";
	private static final long REFRESH_MILLIS = 1500L;
	/** Survives the activity, so a second tap cannot start a second install. */
	private static boolean repairing;

	private final Handler handler = new Handler(Looper.getMainLooper());
	private final Runnable refresh = new Runnable() {
		@Override
		public void run() {
			show();
			handler.postDelayed(this, REFRESH_MILLIS);
		}
	};

	@Override
	protected void onCreate(@Nullable Bundle state) {
		MainActivityDelegate.setTheme(this, false);
		super.onCreate(state);
		setContentView(R.layout.boreal_repair);
		View root = findViewById(R.id.repair_root);
		int side = root.getPaddingLeft();
		ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
			Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() |
					WindowInsetsCompat.Type.displayCutout());
			v.setPadding(side + bars.left, bars.top, side + bars.right, bars.bottom);
			return insets;
		});
		findViewById(R.id.repair_close).setOnClickListener(v -> finish());
		findViewById(R.id.repair_easy).setOnClickListener(v -> easy());
		findViewById(R.id.repair_developer).setOnClickListener(v -> open(
				new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)));
		findViewById(R.id.repair_pair).setOnClickListener(v -> pair());
		findViewById(R.id.repair_shizuku).setOnClickListener(v -> shizuku());
		findViewById(R.id.repair_run).setOnClickListener(v -> confirmRepair());
		SwitchCompat touch = findViewById(R.id.repair_touch);
		touch.setChecked(PhoneControl.isEnabled(this));
		touch.setOnCheckedChangeListener(this::onTouchSwitch);
	}

	@Override
	protected void onResume() {
		super.onResume();
		refresh.run();
	}

	@Override
	protected void onPause() {
		handler.removeCallbacks(refresh);
		super.onPause();
	}

	private void show() {
		VisibilityReport report = VisibilityReport.read(this);
		((TextView) findViewById(R.id.repair_status)).setText(verdictText(report.verdict));
		int easy = VisibilityReport.isHiddenInCar(this) ? View.VISIBLE : View.GONE;
		findViewById(R.id.repair_easy).setVisibility(easy);
		TextView easyNote = findViewById(R.id.repair_easy_note);
		easyNote.setVisibility(easy);
		// Newer Google installers drop the record on purpose; then only the ways below are left.
		if ((easy == View.VISIBLE) && getSharedPreferences(EASY, MODE_PRIVATE).getBoolean(EASY, false))
			easyNote.setText(R.string.repair_easy_refused);
		boolean shizuku = ShizukuChannel.isReady();
		boolean available = PrivilegedChannel.isAvailable(this);
		String none = getString(R.string.repair_unknown);
		((TextView) findViewById(R.id.repair_report)).setText(getString(R.string.repair_report,
				(report.androidAutoVersion == null) ? none : report.androidAutoVersion,
				(report.installer == null) ? none : report.installer,
				yesNo(report.carEntry), yesNo(report.developerOptions), yesNo(available)));
		((Button) findViewById(R.id.repair_shizuku)).setText(shizuku ? R.string.repair_shizuku_ready
				: ShizukuChannel.isRunning() ? R.string.repair_shizuku_allow
				: R.string.repair_shizuku_get);
		boolean pairing = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R;
		findViewById(R.id.repair_pair).setEnabled(pairing);
		((TextView) findViewById(R.id.repair_adb_steps)).setText(
				pairing ? R.string.repair_adb_steps : R.string.repair_adb_old);
		View run = findViewById(R.id.repair_run);
		run.setEnabled(available && !repairing);
		run.setAlpha(run.isEnabled() ? 1F : .4F);
	}

	/** Boreal is installed over itself with the store's record; nothing is lost and no computer is needed. */
	private void easy() {
		TextView note = findViewById(R.id.repair_easy_note);
		if (!getPackageManager().canRequestPackageInstalls()) {
			// Android closes the app when this changes: the button is touched once more afterwards.
			note.setText(R.string.repair_easy_permission);
			open(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName())));
			return;
		}
		View button = findViewById(R.id.repair_easy);
		button.setEnabled(false);
		note.setText(R.string.repair_working);
		Context app = getApplicationContext();
		new Thread(() -> {
			Intent request = null;
			try {
				request = StoreRecord.ownApp(app);
			} catch (IOException | RuntimeException e) {
				Log.e(e, "The app can not be copied");
			}
			Intent install = request;
			handler.post(() -> {
				if (isFinishing() || isDestroyed()) return;
				button.setEnabled(true);
				note.setText((install == null) ? R.string.setup_open_failed : R.string.repair_easy_confirm);
				if (install == null) return;
				// The app ends when it is replaced, so this has to be written before.
				getSharedPreferences(EASY, MODE_PRIVATE).edit().putBoolean(EASY, true).commit();
				open(install);
			});
		}, "boreal-store-record").start();
	}

	static int verdictText(VisibilityReport.Verdict verdict) {
		return switch (verdict) {
			case NO_ANDROID_AUTO -> R.string.repair_verdict_no_auto;
			case NO_CAR_ENTRY -> R.string.repair_verdict_no_entry;
			case WRONG_INSTALLER -> R.string.repair_verdict_installer;
			case OK -> R.string.repair_verdict_ok;
		};
	}

	private String yesNo(boolean value) {
		return getString(value ? R.string.repair_yes : R.string.repair_no);
	}

	private void pair() {
		if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return;
		if ((Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) &&
				(ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
						PackageManager.PERMISSION_GRANTED)) {
			requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, NOTIFICATIONS);
			return;
		}
		PairingService.start(this);
		open(new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS));
	}

	@Override
	public void onRequestPermissionsResult(int code, @NonNull String[] permissions,
			@NonNull int[] results) {
		super.onRequestPermissionsResult(code, permissions, results);
		if (code != NOTIFICATIONS) return;
		if ((results.length > 0) && (results[0] == PackageManager.PERMISSION_GRANTED)) pair();
		else Toast.makeText(this, R.string.repair_need_notifications, Toast.LENGTH_LONG).show();
	}

	private void shizuku() {
		if (ShizukuChannel.isReady()) return;
		if (ShizukuChannel.isRunning()) ShizukuChannel.requestPermission(SHIZUKU);
		else open(new Intent(Intent.ACTION_VIEW, Uri.parse(SHIZUKU_URL)));
	}

	private void confirmRepair() {
		new AlertDialog.Builder(this).setTitle(R.string.repair_run)
				.setMessage(R.string.repair_confirm)
				.setNegativeButton(android.R.string.cancel, null)
				.setPositiveButton(android.R.string.ok, (d, w) -> repair()).show();
	}

	private void repair() {
		if (repairing) return;
		repairing = true;
		Context app = getApplicationContext();
		TextView result = findViewById(R.id.repair_result);
		result.setText(R.string.repair_working);
		result.setVisibility(View.VISIBLE);
		new Thread(() -> {
			String failure = null;
			try (PrivilegedChannel channel = PrivilegedChannel.open(app)) {
				SelfReinstall.run(channel, SelfReinstall.apks(app.getApplicationInfo()));
			} catch (IOException | RuntimeException e) {
				Log.e(e, "Self reinstall failed");
				failure = String.valueOf(e.getMessage());
			}
			String error = failure;
			handler.post(() -> {
				repairing = false;
				// Usually Android has closed the app by now.
				result.setText((error == null) ? getString(R.string.repair_done)
						: getString(R.string.repair_failed, error));
			});
		}, "boreal-repair").start();
	}

	private void onTouchSwitch(CompoundButton button, boolean checked) {
		if (!checked) {
			PhoneControl.setEnabled(this, false);
			return;
		}
		if (PhoneControl.isEnabled(this)) return;
		new AlertDialog.Builder(this).setTitle(R.string.control_consent_title)
				.setMessage(R.string.control_consent)
				.setNegativeButton(android.R.string.cancel, null)
				.setPositiveButton(R.string.control_agree,
						(d, w) -> PhoneControl.setEnabled(this, true))
				.setOnDismissListener(d -> button.setChecked(PhoneControl.isEnabled(this))).show();
	}

	private void open(Intent intent) {
		try {
			startActivity(intent);
		} catch (ActivityNotFoundException | SecurityException e) {
			Toast.makeText(this, R.string.setup_open_failed, Toast.LENGTH_LONG).show();
		}
	}
}
