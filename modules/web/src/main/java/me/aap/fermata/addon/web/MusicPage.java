package me.aap.fermata.addon.web;

import static android.support.v4.media.MediaMetadataCompat.METADATA_KEY_ARTIST;
import static android.support.v4.media.MediaMetadataCompat.METADATA_KEY_DISPLAY_SUBTITLE;
import static android.support.v4.media.MediaMetadataCompat.METADATA_KEY_DISPLAY_TITLE;
import static android.support.v4.media.session.PlaybackStateCompat.ACTION_PAUSE;
import static android.support.v4.media.session.PlaybackStateCompat.ACTION_PLAY;
import static android.support.v4.media.session.PlaybackStateCompat.ACTION_SKIP_TO_NEXT;
import static android.support.v4.media.session.PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS;
import static android.support.v4.media.session.PlaybackStateCompat.STATE_PAUSED;
import static android.support.v4.media.session.PlaybackStateCompat.STATE_PLAYING;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.SystemClock;
import android.support.v4.media.MediaMetadataCompat;
import android.util.Base64;
import android.webkit.WebView;

import androidx.annotation.Nullable;
import androidx.webkit.JavaScriptReplyProxy;
import androidx.webkit.WebMessageCompat;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import me.aap.fermata.media.service.MediaSessionCallback;
import me.aap.fermata.media.sound.PageMusic;
import me.aap.fermata.ui.activity.MainActivityDelegate;
import me.aap.fermata.ui.fragment.CinemaOverlay;
import me.aap.utils.app.App;
import me.aap.utils.log.Log;

/**
 * YouTube Music in the car's browser: the song goes to the road screen, the keys of the steering wheel
 * go to the page. Only for pages of {@link MusicPageScript#ORIGIN}, only on the car screen.
 */
final class MusicPage implements PageMusic.Page, MediaSessionCallback.ControlOnlyDelegate {
	private static final Set<String> ORIGINS = Set.of(MusicPageScript.ORIGIN);
	private static final int MAX_MESSAGE = 400_000;
	private static final int MAX_TILES = 40;
	private static final String JPEG = "data:image/jpeg;base64,";
	/** What the page may call a tile or a picture; it is handed back into a script. */
	private static final String NAME = "[a-z]{1,8}[0-9]{1,9}";
	/** The page tells about every second; after this silence it is gone or its process hangs. */
	private static final long ALIVE_MILLIS = 6000;
	private final FermataWebView web;
	@Nullable private PageMusic.Song song;
	@Nullable private MediaSessionCallback claimed;
	private boolean added;
	private boolean installed;
	private boolean open;
	private boolean playing;
	private long heardAt;
	private long page;

	MusicPage(FermataWebView web) {
		this.web = web;
	}

	void install() {
		if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT) ||
				!WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
			Log.w("This WebView can not tell what the music page plays");
			return;
		}
		try {
			WebViewCompat.addWebMessageListener(web, MusicPageScript.PORT, ORIGINS, this::onMessage);
			WebViewCompat.addDocumentStartJavaScript(web, MusicPageScript.SOURCE, ORIGINS);
			added = installed = true;
		} catch (RuntimeException ex) {
			Log.e(ex, "The music page can not be heard");
		}
	}

	/** The car is connected again. */
	void reopen() {
		installed = added;
	}

	void close() {
		installed = false;
		gone();
	}

	private void onMessage(WebView source, WebMessageCompat message, Uri origin, boolean mainFrame,
			JavaScriptReplyProxy reply) {
		String data = message.getData();
		if (!installed || (source != web) || !mainFrame || (data == null) || data.isEmpty() ||
				(data.length() > MAX_MESSAGE) || !MusicPageScript.ORIGIN.equals(origin.toString())) return;
		if (data.charAt(0) == 'b') {
			PageMusic.levels(this, data.substring(1));
			return;
		}
		try {
			JSONObject o = new JSONObject(data);
			switch (o.optString("t")) {
				case "r" -> {
					page++;
					opened();
				}
				case "s" -> {
					heardAt = SystemClock.elapsedRealtime();
					if (!open) opened();
					onSong(o);
				}
				case "c" -> onCover(o);
				case "l" -> onTiles(o);
				case "p" -> onPicture(o);
				case "x" -> gone();
				default -> {
				}
			}
		} catch (JSONException ignored) {
		}
	}

	private void opened() {
		song = null;
		playing = false;
		heardAt = SystemClock.elapsedRealtime();
		open = true;
		PageMusic.open(this);
		// The new document knows nothing of the old one's watchers.
		run("watch(" + PageMusic.isWatched() + ")");
		run("cover(" + PageMusic.isCovered() + ")");
		if (PageMusic.takeFirstAnswer()) run("first()");
	}

	private void gone() {
		if (!open) return;
		open = playing = false;
		song = null;
		release();
		PageMusic.close(this);
		tellScreen();
	}

	private void onSong(JSONObject o) {
		String title = o.optString("title").trim();
		boolean on = o.optBoolean("on") && !title.isEmpty();
		int seconds = Math.max(0, o.optInt("long"));
		int spot = Math.max(0, o.optInt("spot"));
		song = title.isEmpty() ? null :
				next(song, title, o.optString("by").trim(), seconds, spot, SystemClock.elapsedRealtime(), playing && on);
		boolean started = on && !playing;
		playing = on;
		PageMusic.update(this, song, on);
		claim(started);
		tellScreen();
	}

	/** The same object while the song simply goes on, so that nobody has to be told again. */
	static PageMusic.Song next(@Nullable PageMusic.Song old, String title, String by, int seconds, int spot,
			long now, boolean goesOn) {
		if ((old != null) && old.title().equals(title) && old.by().equals(by) && (old.seconds() == seconds)) {
			long expected = goesOn ? old.spot() + (now - old.at()) / 1000 : old.spot();
			if (Math.abs(expected - spot) <= 2) return old;
		}
		return new PageMusic.Song(title, by, seconds, spot, now);
	}

	private void onCover(JSONObject o) {
		String data = o.optString("data");
		if (!data.isEmpty() && !data.matches("data:image/jpeg;base64,[A-Za-z0-9+/=]+")) return;
		JSONArray t = o.optJSONArray("tone");
		String[] tone = null;
		if ((t != null) && (t.length() == 2) && t.optString(0).matches("#[0-9a-f]{6}") &&
				t.optString(1).matches("#[0-9a-f]{6}")) tone = new String[]{t.optString(0), t.optString(1)};
		PageMusic.cover(this, data, tone);
	}

	private void onTiles(JSONObject o) {
		PageMusic.Shelf shelf = PageMusic.Shelf.of(o.optString("tab"));
		JSONArray a = o.optJSONArray("items");
		if ((shelf == null) || (a == null)) return;
		List<PageMusic.Tile> tiles = new ArrayList<>(a.length());
		for (int i = 0; i < Math.min(a.length(), MAX_TILES); i++) {
			JSONObject t = a.optJSONObject(i);
			if ((t == null) || !t.optString("id").matches(NAME)) continue;
			tiles.add(new PageMusic.Tile(t.optString("id"), t.optString("title"), t.optString("by"),
					t.optString("pic"), t.optBoolean("on")));
		}
		PageMusic.tiles(this, shelf, tiles, o.optBoolean("signed"));
	}

	private void onPicture(JSONObject o) {
		String key = o.optString("pic");
		String data = o.optString("data");
		if (!key.matches(NAME) || !data.startsWith(JPEG)) return;
		App.get().execute(() -> {
			byte[] b = Base64.decode(data.substring(JPEG.length()), Base64.DEFAULT);
			BitmapFactory.Options opts = new BitmapFactory.Options();
			opts.inPreferredConfig = Bitmap.Config.RGB_565;
			return BitmapFactory.decodeByteArray(b, 0, b.length, opts);
		}).main().onSuccess(b -> {
			if (b != null) PageMusic.picture(this, key, b);
		});
	}

	/** Play, pause, next and previous of the steering wheel reach the page. */
	private void claim(boolean started) {
		MainActivityDelegate a = activity();
		if ((a == null) || (song == null)) return;
		MediaSessionCallback c = a.getMediaSessionCallback();
		// A paused station would keep the keys: the page that starts now takes them over.
		if (started && (c.getEngine() != null)) c.onStop();
		if ((claimed != null) && (claimed != c)) release();
		MediaMetadataCompat meta = new MediaMetadataCompat.Builder()
				.putString(METADATA_KEY_DISPLAY_TITLE, song.title())
				.putString(METADATA_KEY_DISPLAY_SUBTITLE, song.by())
				.putString(METADATA_KEY_ARTIST, song.by()).build();
		if (c.claimControlOnly(this, playing ? STATE_PLAYING : STATE_PAUSED, controlOnlyActions(), meta)) claimed = c;
	}

	private void release() {
		MediaSessionCallback c = claimed;
		claimed = null;
		if (c != null) c.releaseControlOnly(this);
	}

	private void tellScreen() {
		MainActivityDelegate a = activity();
		CinemaOverlay cinema = (a == null) ? null : a.getCinema();
		if (cinema != null) cinema.onPageMusic();
	}

	private void run(String what) {
		web.evaluateJavascript(MusicPageScript.call(what), null);
	}

	@Override
	public void play() {
		run("play()");
	}

	@Override
	public void pause() {
		run("pause()");
	}

	@Override
	public void watchLevels(boolean on) {
		run("watch(" + on + ")");
	}

	@Override
	public void next() {
		run("next()");
	}

	@Override
	public void previous() {
		run("previous()");
	}

	@Override
	public void loadTiles(PageMusic.Shelf shelf) {
		run("lists('" + shelf.key + "')");
	}

	@Override
	public void openTile(String id) {
		if (id.matches(NAME)) run("open('" + id + "')");
	}

	@Override
	public void setCovered(boolean on) {
		run("cover(" + on + ")");
	}

	@Override
	public boolean isControlOnlyActive() {
		return installed && open && (song != null) && web.isAttachedToWindow() &&
				(SystemClock.elapsedRealtime() - heardAt < ALIVE_MILLIS);
	}

	@Override
	public String controlOnlyAddonClass() {
		return WebBrowserAddon.class.getName();
	}

	@Override
	public String controlOnlyContentKey() {
		return "music:" + page;
	}

	@Override
	public long controlOnlyActions() {
		return ACTION_PLAY | ACTION_PAUSE | ACTION_SKIP_TO_NEXT | ACTION_SKIP_TO_PREVIOUS;
	}

	/** Something else plays now. */
	@Override
	public void onControlOnlyRevoked() {
		claimed = null;
		if (playing) pause();
	}

	@Override
	public boolean dispatchControlOnlyAction(MediaSessionCallback.ControlOnlyAction action) {
		run(switch (action) {
			case PLAY -> "play()";
			case PAUSE -> "pause()";
			case NEXT_TRACK -> "next()";
			case PREVIOUS_TRACK -> "previous()";
		});
		return true;
	}

	@Nullable
	private MainActivityDelegate activity() {
		try {
			return MainActivityDelegate.get(web.getContext());
		} catch (RuntimeException ignored) {
			return null;
		}
	}
}
