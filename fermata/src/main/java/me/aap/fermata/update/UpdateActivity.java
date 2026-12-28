package me.aap.fermata.update;

import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Button;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import me.aap.fermata.BuildConfig;
import me.aap.fermata.R;

/** Phone-only update screen. Installation always goes through Android's confirmation UI. */
public final class UpdateActivity extends AppCompatActivity {
    private static final String WANTED = "install_wanted";
    private static final long WANTED_FOR = 10 * 60 * 1000L;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private TextView status;
    private Button install;
    private Button check;
    private UpdateManifest available;
    private File verifiedApk;
    private boolean waitingPermission;

    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(me.aap.fermata.ui.activity.MainActivityDelegate.attachBaseContext(base));
    }

    @Override public void onCreate(Bundle saved) {
        me.aap.fermata.ui.activity.MainActivityDelegate.setTheme(this, false);
        super.onCreate(saved);
        setTitle(R.string.boreal_update);
        setContentView(R.layout.boreal_update);
        android.view.View root = findViewById(R.id.update_root);
        int side = root.getPaddingLeft();
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            var bars = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars() |
                    androidx.core.view.WindowInsetsCompat.Type.displayCutout());
            v.setPadding(side + bars.left, bars.top, side + bars.right, side + bars.bottom);
            return insets;
        });
        ((TextView) findViewById(R.id.update_current)).setText(getString(R.string.github_update_version,
                BuildConfig.VERSION_NAME + " (" + BuildConfig.VERSION_CODE + ")"));
        status = findViewById(R.id.update_status);
        check = findViewById(R.id.update_check);
        check.setOnClickListener(v -> check());
        install = findViewById(R.id.update_install);
        install.setOnClickListener(v -> { if (verifiedApk != null) installVerified(); else download(); });
        findViewById(R.id.update_close).setOnClickListener(v -> finish());
        check();
    }

    private void check() {
        available = null;
        verifiedApk = null;
        show(false);
        check.setEnabled(false);
        status.setText(R.string.github_updates_checking);
        executor.submit(() -> {
            try {
                UpdateManifest update = GithubUpdater.check(getApplicationContext());
                ui(() -> {
                    available = update;
                    status.setText(update == null ? getString(R.string.github_updates_latest) :
                            getString(R.string.github_update_available) + "\n" + getString(
                                    R.string.github_update_version, update.versionName() + " (" + update.versionCode() + ")"));
                    show(update != null);
                    if (update != null && isWanted() && getPackageManager().canRequestPackageInstalls()) download();
                });
            } catch (Exception error) { failed(); }
        });
    }

    /** One button at a time: install what was found, or look again. */
    private void show(boolean found) {
        install.setVisibility(found ? android.view.View.VISIBLE : android.view.View.GONE);
        check.setVisibility(found ? android.view.View.GONE : android.view.View.VISIBLE);
        install.setEnabled(true);
        check.setEnabled(true);
    }

    private void download() {
        UpdateManifest update = available;
        if (update == null) return;
        if (!getPackageManager().canRequestPackageInstalls()) {
            askPermission();
            return;
        }
        GithubUpdater.prefs(this).edit().remove(WANTED).apply();
        check.setVisibility(android.view.View.GONE);
        install.setVisibility(android.view.View.GONE);
        status.setKeepScreenOn(true);
        progress(0);
        executor.submit(() -> {
            File directory = GithubUpdater.directory(this);
            File apk = null;
            try {
                GithubUpdater.deleteDownloads(this, 0);
                if (!directory.isDirectory() && !directory.mkdirs()) throw new IOException("Cache unavailable");
                apk = File.createTempFile("verified-", ".apk", directory);
                var connection = GithubUpdater.connect(update.apkUrl());
                MessageDigest digest = MessageDigest.getInstance("SHA-256");
                long total = 0;
                try (var input = connection.getInputStream(); var output = new FileOutputStream(apk)) {
                    byte[] buffer = new byte[64 * 1024];
                    int count;
                    int shown = 0;
                    while ((count = input.read(buffer)) != -1) {
                        if (Thread.currentThread().isInterrupted()) throw new IOException("Cancelled");
                        total += count;
                        if (total > update.size()) throw new IOException("Unexpected APK size");
                        output.write(buffer, 0, count);
                        digest.update(buffer, 0, count);
                        int percent = (int) (total * 100 / update.size());
                        if (percent != shown) {
                            shown = percent;
                            ui(() -> progress(percent));
                        }
                    }
                } finally { connection.disconnect(); }
                StringBuilder hash = new StringBuilder();
                for (byte b : digest.digest()) hash.append(String.format(java.util.Locale.ROOT, "%02x", b & 255));
                if (total != update.size() || !hash.toString().equalsIgnoreCase(update.sha256()))
                    throw new IOException("APK checksum mismatch");
                PackageManager manager = getPackageManager();
                PackageInfo archive = manager.getPackageArchiveInfo(apk.getAbsolutePath(), PackageManager.GET_SIGNING_CERTIFICATES);
                PackageInfo installed = manager.getPackageInfo(getPackageName(), PackageManager.GET_SIGNING_CERTIFICATES);
                if (archive == null || !getPackageName().equals(archive.packageName) ||
                        archive.getLongVersionCode() != update.versionCode() || archive.signingInfo == null ||
                        installed.signingInfo == null || !Arrays.equals(archive.signingInfo.getApkContentsSigners(),
                        installed.signingInfo.getApkContentsSigners())) throw new IOException("APK identity mismatch");
                File downloaded = apk;
                ui(() -> { status.setKeepScreenOn(false); show(true); verifiedApk = downloaded; installVerified(); });
            } catch (Exception error) { if (apk != null) apk.delete(); failed(); }
        });
    }

    private void progress(int percent) {
        status.setText(getString(R.string.github_updates_downloading) + "\n" +
                java.text.NumberFormat.getPercentInstance(getResources().getConfiguration().getLocales().get(0))
                        .format(percent / 100d));
    }

    /**
     * Asked before the download, never after it: Android ends the app as soon as this permission
     * changes, and everything downloaded so far would be fetched again. The wish is remembered, so
     * that the download starts by itself when this screen is opened again.
     */
    private void askPermission() {
        GithubUpdater.prefs(this).edit().putLong(WANTED, System.currentTimeMillis()).apply();
        waitingPermission = true;
        status.setText(R.string.github_updates_permission);
        try {
            startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + getPackageName())));
        } catch (RuntimeException noSuchPage) {
            waitingPermission = false;
        }
    }

    private boolean isWanted() {
        return Math.abs(System.currentTimeMillis() - GithubUpdater.prefs(this).getLong(WANTED, 0)) < WANTED_FOR;
    }

    private void installVerified() {
        if (verifiedApk == null || !verifiedApk.isFile()) return;
        try {
            Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".UpdateFileProvider", verifiedApk);
            startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
            status.setText(R.string.github_updates_confirm);
        } catch (Exception error) { failed(); }
    }

    @Override protected void onResume() {
        super.onResume();
        if (waitingPermission) {
            waitingPermission = false;
            if (getPackageManager().canRequestPackageInstalls()) download();
            else { status.setText(R.string.github_updates_permission); show(true); }
        }
    }
    private void failed() {
        ui(() -> {
            status.setKeepScreenOn(false);
            status.setText(R.string.github_updates_error);
            show(available != null);
        });
    }
    private void ui(Runnable action) {
        runOnUiThread(() -> { if (!isFinishing() && !isDestroyed()) action.run(); });
    }
    @Override protected void onDestroy() { executor.shutdownNow(); super.onDestroy(); }
}
