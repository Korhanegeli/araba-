package me.aap.fermata.update;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.WorkerThread;
import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;

import me.aap.fermata.privileged.ShellCommand;

/**
 * Installs an APK of Boreal with the installer record that Android Auto asks for: it lists only apps
 * recorded as installed by the store. An ordinary update over the installed app lost that record and
 * with it the entry "Boreal" in the car (owner's phone, 28 Dec 2026). Some phones' installers
 * take the name from the request; current Google installers drop it on purpose (seen on Android 14), then
 * only {@code setup/RepairActivity} with the rights lent by the user is left. The user confirms himself.
 */
public final class StoreRecord {
	private StoreRecord() {
	}

	@SuppressLint("InlinedApi")
	@SuppressWarnings("deprecation")
	@NonNull
	static Intent request(@NonNull Uri apk) {
		return new Intent(Intent.ACTION_INSTALL_PACKAGE)
				.setDataAndType(apk, "application/vnd.android.package-archive")
				.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
				.putExtra(Intent.EXTRA_INSTALLER_PACKAGE_NAME, ShellCommand.INSTALLER);
	}

	@NonNull
	static Uri share(@NonNull Context ctx, @NonNull File apk) {
		return FileProvider.getUriForFile(ctx, ctx.getPackageName() + ".UpdateFileProvider", apk);
	}

	/** A copy of the installed app, to be installed over itself with the right record. */
	@WorkerThread
	@NonNull
	public static Intent ownApp(@NonNull Context ctx) throws IOException {
		File dir = GithubUpdater.directory(ctx);
		GithubUpdater.deleteDownloads(ctx, 0);
		if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Cache unavailable");
		File copy = File.createTempFile("own-", ".apk", dir);
		try (FileInputStream in = new FileInputStream(ctx.getApplicationInfo().sourceDir);
				 FileOutputStream out = new FileOutputStream(copy)) {
			byte[] buf = new byte[256 * 1024];
			for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
		} catch (IOException ex) {
			copy.delete();
			throw ex;
		}
		return request(share(ctx, copy));
	}
}
