package me.aap.fermata.privileged;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import androidx.annotation.MainThread;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import me.aap.fermata.drive.DriveGuard;
import me.aap.utils.log.Log;

/**
 * Operating the phone from its mirrored picture. Off until the user agrees on the phone. Every
 * command passes {@link DriveGuard#allowsPhoneInput} when it is made, and is thrown away if the
 * picture gets covered or it gets old before it can be sent. Touch positions are never logged.
 */
public final class PhoneControl {
	private static final String PREFS = "boreal_control";
	private static final String ENABLED = "touch_enabled";
	private static final long MAX_AGE_MILLIS = 1_500L;
	private static final int MAX_WAITING = 2;

	public enum Result { READY, BLOCKED, NO_CHANNEL }

	private PhoneControl() {
	}

	public static boolean isEnabled(@NonNull Context context) {
		return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(ENABLED, false);
	}

	/** Only the consent dialog on the phone turns this on. */
	public static void setEnabled(@NonNull Context context, boolean enabled) {
		context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(ENABLED, enabled)
				.apply();
	}

	/** Lives as long as one mirrored picture on a car screen. Main thread only. */
	public static final class Session {
		private final Context app;
		private final Listener listener;
		private final Handler handler = new Handler(Looper.getMainLooper());
		private final ExecutorService worker = Executors.newSingleThreadExecutor();
		private final AtomicInteger waiting = new AtomicInteger();
		/** Touched on the worker only. */
		@Nullable private PrivilegedChannel channel;
		private volatile boolean closed;

		public interface Listener {
			@MainThread
			void onPhoneControl(Result result);
		}

		@MainThread
		public Session(@NonNull Context context, @NonNull Listener listener) {
			app = context.getApplicationContext();
			this.listener = listener;
			DriveGuard.watchSpeed(this, app);
			// Connect early, so the first touch is not the one that waits.
			worker.execute(() -> {
				try {
					channel();
					report(Result.READY);
				} catch (IOException e) {
					Log.i("Touch control has no channel: ", e.getMessage());
					report(Result.NO_CHANNEL);
				}
			});
		}

		@MainThread
		public void send(@NonNull ShellCommand command) {
			if (closed || !isEnabled(app)) return;
			if (!DriveGuard.allowsPhoneInput(app)) {
				listener.onPhoneControl(Result.BLOCKED);
				return;
			}
			if (waiting.get() >= MAX_WAITING) return;
			waiting.incrementAndGet();
			long made = SystemClock.elapsedRealtime();
			int epoch = DriveGuard.coverEpoch();
			worker.execute(() -> {
				try {
					PrivilegedChannel open = channel();
					if (closed || (epoch != DriveGuard.coverEpoch()) ||
							(SystemClock.elapsedRealtime() - made > MAX_AGE_MILLIS)) return;
					open.run(command);
				} catch (IOException e) {
					Log.i("Touch was not delivered: ", e.getMessage());
					drop();
					report(Result.NO_CHANNEL);
				} finally {
					waiting.decrementAndGet();
				}
			});
		}

		@MainThread
		public void close() {
			if (closed) return;
			closed = true;
			DriveGuard.unwatchSpeed(this, app);
			worker.execute(this::drop);
			worker.shutdown();
		}

		private PrivilegedChannel channel() throws IOException {
			if (closed) throw new IOException("Closed");
			if (channel == null) channel = PrivilegedChannel.open(app);
			return channel;
		}

		private void drop() {
			PrivilegedChannel old = channel;
			channel = null;
			if (old != null) old.close();
		}

		private void report(Result result) {
			handler.post(() -> {
				if (!closed) listener.onPhoneControl(result);
			});
		}
	}
}
