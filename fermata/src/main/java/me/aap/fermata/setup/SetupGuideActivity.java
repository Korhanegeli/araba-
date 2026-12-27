package me.aap.fermata.setup;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import me.aap.fermata.R;
import me.aap.fermata.ui.activity.MainActivityDelegate;
import me.aap.fermata.ui.fragment.StreamingServices;
import me.aap.fermata.ui.view.MediaHubStyle;

/**
 * Phone only guide, one step per screen, for installing Boreal so that Android Auto lists it.
 * First {@link RepairActivity}, because Android Auto hides apps that do not come from the Play Store;
 * then what the owner ticks in the Android Auto app itself; last the installation by hand. The
 * steps only open pages and system screens.
 */
public class SetupGuideActivity extends AppCompatActivity {
	private static final String PREFS = "boreal_setup";
	private static final String STEP = "step";
	private static final String KINGINSTALLER_URL =
			"https://github.com/fcaronte/KingInstaller/releases/download/2.3/KingInstaller-v2.3.apk";
	private static final String BOREAL_URL = "https://github.com/yazilimvar-design/araba-/releases";
	private static final String SHIZUKU_URL = "https://www.youtube.com/watch?v=CdU0OlLds2k";
	private static final String ANDROID_AUTO = VisibilityReport.ANDROID_AUTO;
	private static final String AUTO_SETTINGS =
			"com.google.android.projection.gearhead.companion.settings.DefaultSettingsActivity";
	private static final String CAR_OPENED = "car_opened";

	private enum Step {
		CHECK(R.string.setup_check_title, R.string.setup_check_body, R.string.setup_check_button, 0),
		DEVELOPER(R.string.setup_developer_title, R.string.setup_developer_body,
				R.string.setup_auto_button, 0),
		LAUNCHER(R.string.setup_launcher_title, R.string.setup_launcher_body,
				R.string.setup_auto_button, 0),
		CAR(R.string.setup_car_title, R.string.setup_car_body, R.string.setup_auto_info_button, 0),
		ACCOUNTS(R.string.setup_accounts_title, R.string.setup_accounts_body,
				R.string.setup_accounts_choose, R.string.setup_accounts_mic),
		DOWNLOAD(R.string.setup_download_title, R.string.setup_download_body,
				R.string.setup_download_kinginstaller, R.string.setup_download_boreal),
		PERMISSION(R.string.setup_permission_title, R.string.setup_permission_body,
				R.string.setup_permission_button, 0),
		INSTALL(R.string.setup_install_title, R.string.setup_install_body,
				R.string.setup_shizuku_button, 0);

		final int title;
		final int body;
		final int action;
		final int secondAction;

		Step(@StringRes int title, @StringRes int body, int action, int secondAction) {
			this.title = title;
			this.body = body;
			this.action = action;
			this.secondAction = secondAction;
		}
	}

	private int step;

	/** Boreal is on a car screen: the phone need not ask about it any more. */
	public static void rememberCarOpened(Context ctx) {
		if (!wasCarOpened(ctx)) ctx.getSharedPreferences(PREFS, MODE_PRIVATE).edit()
				.putBoolean(CAR_OPENED, true).apply();
	}

	public static boolean wasCarOpened(Context ctx) {
		return ctx.getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean(CAR_OPENED, false);
	}

	@Override
	protected void onCreate(@Nullable Bundle state) {
		MainActivityDelegate.setTheme(this, false);
		super.onCreate(state);
		setContentView(R.layout.boreal_setup);
		View root = findViewById(R.id.setup_root);
		int side = root.getPaddingLeft();
		ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
			Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() |
					WindowInsetsCompat.Type.displayCutout());
			v.setPadding(side + bars.left, bars.top, side + bars.right, bars.bottom);
			return insets;
		});
		// The picture ends softly in the colour of the page.
		int page = MediaHubStyle.color(this, android.R.attr.colorBackground, 0xFFFFFFFF);
		findViewById(R.id.setup_picture_fade).setBackground(new GradientDrawable(
				GradientDrawable.Orientation.TOP_BOTTOM, new int[]{page & 0xFFFFFF, page | 0xFF000000}));
		step = clamp((state != null) ? state.getInt(STEP) :
				getSharedPreferences(PREFS, MODE_PRIVATE).getInt(STEP, 0));
		findViewById(R.id.setup_close).setOnClickListener(v -> finish());
		findViewById(R.id.setup_back).setOnClickListener(v -> show(step - 1));
		findViewById(R.id.setup_next).setOnClickListener(v -> {
			if (step < Step.values().length - 1) {
				show(step + 1);
			} else {
				step = 0;
				save();
				finish();
			}
		});
		show(step);
	}

	@Override
	protected void onResume() {
		super.onResume();
		showStatus(Step.values()[step]);
	}

	private void showStatus(Step s) {
		TextView status = findViewById(R.id.setup_status);
		status.setVisibility(s == Step.CHECK ? View.VISIBLE : View.GONE);
		if (s == Step.CHECK) {
			status.setText(RepairActivity.verdictText(VisibilityReport.read(this).verdict));
		}
	}

	@Override
	protected void onSaveInstanceState(@NonNull Bundle state) {
		super.onSaveInstanceState(state);
		state.putInt(STEP, step);
	}

	private static int clamp(int step) {
		return Math.max(0, Math.min(Step.values().length - 1, step));
	}

	private void save() {
		getSharedPreferences(PREFS, MODE_PRIVATE).edit().putInt(STEP, step).apply();
	}

	private void show(int index) {
		step = clamp(index);
		save();
		Step s = Step.values()[step];
		int count = Step.values().length;
		((TextView) findViewById(R.id.setup_progress))
				.setText(getString(R.string.setup_progress, step + 1, count));
		((TextView) findViewById(R.id.setup_step_title)).setText(s.title);
		((TextView) findViewById(R.id.setup_body)).setText(s.body);
		// Text comes first where there is little height.
		boolean tall = getResources().getConfiguration().screenHeightDp >= 560;
		findViewById(R.id.setup_picture).setVisibility((step == 0) && tall ? View.VISIBLE : View.GONE);
		showStatus(s);
		bindAction(findViewById(R.id.setup_action), s, s.action, false);
		bindAction(findViewById(R.id.setup_action_second), s, s.secondAction, true);
		View back = findViewById(R.id.setup_back);
		back.setEnabled(step > 0);
		back.setAlpha(step > 0 ? 1F : .4F);
		((TextView) findViewById(R.id.setup_next))
				.setText(step == count - 1 ? R.string.setup_finish : R.string.setup_next);
		((ScrollView) findViewById(R.id.setup_scroll)).scrollTo(0, 0);
		bindSegments(count);
	}

	private void bindSegments(int count) {
		LinearLayout bar = findViewById(R.id.setup_segments);
		bar.removeAllViews();
		float density = getResources().getDisplayMetrics().density;
		int accent = MediaHubStyle.color(this, android.R.attr.colorAccent, 0xFF1F5C45);
		for (int i = 0; i < count; i++) {
			View segment = new View(this);
			GradientDrawable shape = new GradientDrawable();
			shape.setCornerRadius(4 * density);
			shape.setColor(i <= step ? accent : (accent & 0x00FFFFFF) | 0x38000000);
			segment.setBackground(shape);
			LinearLayout.LayoutParams params =
					new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1F);
			if (i > 0) params.setMarginStart(Math.round(6 * density));
			bar.addView(segment, params);
		}
	}

	private void bindAction(TextView button, Step s, int label, boolean second) {
		button.setVisibility(label == 0 ? View.GONE : View.VISIBLE);
		if (label == 0) return;
		button.setText(label);
		button.setOnClickListener(v -> run(s, second));
	}

	private void run(Step s, boolean second) {
		switch (s) {
			case CHECK -> startActivity(new Intent(this, RepairActivity.class));
			case DOWNLOAD -> open(view(second ? BOREAL_URL : KINGINSTALLER_URL));
			case PERMISSION -> open(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES),
					new Intent(Settings.ACTION_SETTINGS));
			case DEVELOPER, LAUNCHER -> open(new Intent().setClassName(ANDROID_AUTO, AUTO_SETTINGS),
					autoInfo(), new Intent(Settings.ACTION_SETTINGS));
			case CAR -> open(autoInfo(), new Intent(Settings.ACTION_SETTINGS));
			case ACCOUNTS -> {
				if (second) requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO}, 1);
				else chooseService();
			}
			case INSTALL -> open(view(SHIZUKU_URL));
		}
	}

	/** Every site that wants a sign in; it opens in Boreal, so that the car shares it. */
	private void chooseService() {
		new MaterialAlertDialogBuilder(this).setTitle(R.string.setup_accounts_choose)
				.setItems(StreamingServices.signInNames().toArray(new String[0]),
						(dialog, which) -> StreamingServices.signIn(this, which)).show();
	}

	private static Intent autoInfo() {
		return new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
				Uri.fromParts("package", ANDROID_AUTO, null));
	}

	private static Intent view(String url) {
		return new Intent(Intent.ACTION_VIEW, Uri.parse(url));
	}

	/** Opens the first of these screens that this phone has. */
	private void open(Intent... screens) {
		for (Intent screen : screens) {
			try {
				startActivity(screen);
				return;
			} catch (ActivityNotFoundException | SecurityException ignored) {
			}
		}
		Toast.makeText(this, R.string.setup_open_failed, Toast.LENGTH_LONG).show();
	}
}
