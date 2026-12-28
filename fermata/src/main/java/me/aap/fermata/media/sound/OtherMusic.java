package me.aap.fermata.media.sound;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.SystemClock;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;
import android.util.Base64;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.ByteArrayOutputStream;
import java.util.List;

import me.aap.utils.app.App;
import me.aap.utils.log.Log;

/**
 * Music that another app plays, such as Spotify: the road screen names the song and the car dances to
 * it as well. Android tells title and cover only to an app that the owner has allowed to see the
 * notifications; {@link Listener} is that permission and nothing else, it reads none of them. Without
 * it only "something plays" is known. The sound itself is never handed out by other apps.
 * Main thread.
 */
public final class OtherMusic {
	/** The permission: Android wants a service of this kind, it has nothing to do. */
	public static final class Listener extends NotificationListenerService {
	}

	/** Something short like an announcement of the map is no music. */
	private static final long STEADY_MILLIS = 7000;
	private static final int COVER = 256;
	private final Context app;
	private final StringBuilder of = new StringBuilder();
	@Nullable private PageMusic.Song song;
	@Nullable private Bitmap picture;
	@NonNull private String cover = "";
	@Nullable private String[] tone;
	@NonNull private String from = "";
	private long since;
	private int turn;

	public OtherMusic(@NonNull Context ctx) {
		app = ctx.getApplicationContext();
	}

	public static boolean isAllowed(@NonNull Context ctx) {
		String all = Settings.Secure.getString(ctx.getContentResolver(), "enabled_notification_listeners");
		if (all == null) return false;
		ComponentName own = new ComponentName(ctx, Listener.class);
		for (String s : all.split(":")) if (own.equals(ComponentName.unflattenFromString(s))) return true;
		return false;
	}

	/** The page of the phone where the owner gives this permission. */
	@NonNull
	public static Intent settings() {
		return new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS);
	}

	/** Looks once; asked about twice a second while the road is on the screen. */
	public void look() {
		MediaController c = isAllowed(app) ? playing() : null;
		if (c == null) {
			song = null;
			cover = from = "";
			tone = null;
			picture = null;
			turn++;
			return;
		}
		MediaMetadata m = c.getMetadata();
		String title = text(m, MediaMetadata.METADATA_KEY_TITLE, MediaMetadata.METADATA_KEY_DISPLAY_TITLE);
		String by = text(m, MediaMetadata.METADATA_KEY_ARTIST, MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE);
		int seconds = (m == null) ? 0 : (int) Math.max(0, m.getLong(MediaMetadata.METADATA_KEY_DURATION) / 1000);
		PlaybackState s = c.getPlaybackState();
		long now = SystemClock.elapsedRealtime();
		int spot = (s == null) ? 0 : spot(s.getPosition(), s.getLastPositionUpdateTime(), s.getPlaybackSpeed(), now);
		if (title.isEmpty()) song = null;
		else if (!goesOn(song, title, by, seconds, spot, now)) song = new PageMusic.Song(title, by, seconds, spot, now);
		from = name(c.getPackageName());
		Bitmap b = picture(m);
		if (b != picture) paint(b);
	}

	/** @return the song that plays, null when none is known */
	@Nullable
	public PageMusic.Song song() {
		return song;
	}

	/** The name of the app that plays. */
	@NonNull
	public String from() {
		return from;
	}

	@NonNull
	public String cover() {
		return cover;
	}

	@Nullable
	public String[] tone() {
		return tone;
	}

	/** Something plays for a while, even if nobody says what. */
	public boolean isSteady() {
		AudioManager a = app.getSystemService(AudioManager.class);
		long now = SystemClock.elapsedRealtime();
		if ((a == null) || !a.isMusicActive()) since = 0;
		else if (since == 0) since = now;
		return (since != 0) && (now - since > STEADY_MILLIS);
	}

	public void forgetSteady() {
		since = 0;
	}

	@Nullable
	private MediaController playing() {
		try {
			MediaSessionManager m = app.getSystemService(MediaSessionManager.class);
			if (m == null) return null;
			List<MediaController> all = m.getActiveSessions(new ComponentName(app, Listener.class));
			for (MediaController c : all) {
				PlaybackState s = c.getPlaybackState();
				if ((s != null) && (s.getState() == PlaybackState.STATE_PLAYING) &&
						!app.getPackageName().equals(c.getPackageName())) return c;
			}
		} catch (RuntimeException ex) {
			Log.d("Other music can not be seen: ", ex.getClass().getSimpleName());
		}
		return null;
	}

	/** Where the song is now, in seconds; the player only tells it from time to time. */
	static int spot(long position, long toldAt, float speed, long now) {
		if (position < 0) return 0;
		long moved = (toldAt > 0) ? (long) ((now - toldAt) * speed) : 0;
		return (int) (Math.max(0, position + Math.max(0, moved)) / 1000);
	}

	static boolean goesOn(@Nullable PageMusic.Song old, String title, String by, int seconds, int spot, long now) {
		return (old != null) && old.title().equals(title) && old.by().equals(by) && (old.seconds() == seconds) &&
				(Math.abs(old.spot() + (now - old.at()) / 1000 - spot) <= 2);
	}

	private static String text(@Nullable MediaMetadata m, String key, String other) {
		if (m == null) return "";
		CharSequence s = m.getText(key);
		if ((s == null) || (s.length() == 0)) s = m.getText(other);
		return (s == null) ? "" : s.toString().trim();
	}

	private String name(String pkg) {
		if ((of.length() == 0) || !of.toString().startsWith(pkg + '\n')) {
			String label = "";
			try {
				label = String.valueOf(app.getPackageManager().getApplicationLabel(
						app.getPackageManager().getApplicationInfo(pkg, 0)));
			} catch (Exception ignored) {
				// Not visible to us: the song stands without the name of its app.
			}
			of.setLength(0);
			of.append(pkg).append('\n').append(label);
		}
		return of.substring(pkg.length() + 1);
	}

	@Nullable
	private static Bitmap picture(@Nullable MediaMetadata m) {
		if (m == null) return null;
		Bitmap b = m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
		if (b == null) b = m.getBitmap(MediaMetadata.METADATA_KEY_ART);
		if (b == null) b = m.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);
		return ((b == null) || b.isRecycled()) ? null : b;
	}

	/** The cover for the page, small, and two of its colours; made beside the main thread. */
	private void paint(@Nullable Bitmap b) {
		if ((b != null) && (picture != null) && b.sameAs(picture)) {
			picture = b;
			return;
		}
		picture = b;
		int me = ++turn;
		if (b == null) {
			cover = "";
			tone = null;
			return;
		}
		App.get().execute(() -> {
			int s = Math.min(b.getWidth(), b.getHeight());
			Rect middle = new Rect((b.getWidth() - s) / 2, (b.getHeight() - s) / 2, (b.getWidth() + s) / 2, (b.getHeight() + s) / 2);
			Bitmap small = Bitmap.createBitmap(COVER, COVER, Bitmap.Config.ARGB_8888);
			Bitmap soft = (b.getConfig() == Bitmap.Config.HARDWARE) ? b.copy(Bitmap.Config.ARGB_8888, false) : b;
			new Canvas(small).drawBitmap(soft, middle, new Rect(0, 0, COVER, COVER), new Paint(Paint.FILTER_BITMAP_FLAG));
			ByteArrayOutputStream out = new ByteArrayOutputStream(32 * 1024);
			small.compress(Bitmap.CompressFormat.JPEG, 84, out);
			int[] pixels = new int[24 * 24];
			Bitmap.createScaledBitmap(small, 24, 24, true).getPixels(pixels, 0, 24, 0, 0, 24, 24);
			return new Object[]{"data:image/jpeg;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP),
					CoverTones.of(pixels)};
		}).main().onSuccess(r -> {
			if (me != turn) return;
			cover = (String) r[0];
			tone = (String[]) r[1];
		});
	}
}
