package me.aap.fermata.ui.fragment;

import android.content.Context;
import android.content.Intent;

import androidx.annotation.Nullable;

import java.net.URI;
import java.util.List;
import java.util.Locale;

import me.aap.fermata.R;
import me.aap.fermata.ui.activity.MainActivity;
import me.aap.fermata.ui.activity.MainActivityDelegate;
import me.aap.utils.log.Log;
import me.aap.utils.ui.UiUtils;

/**
 * Official subscription services, by name only (no logos). The phone prefers the installed official
 * app; otherwise, and always on a car screen, the official site opens in the Boreal browser, where
 * the speed lock applies. Sign in, DRM and device limits are entirely the service's own.
 */
public final class StreamingServices {
	private static final String PREFS = "streaming_pages";
	static final List<Service> ALL = List.of(
			new Service("Netflix", "com.netflix.mediaclient", "https://www.netflix.com/", true, 0),
			new Service("Prime Video", "com.amazon.avod.thirdpartyclient",
					"https://www.primevideo.com/", true, 0),
			new Service("beIN CONNECT", "com.digiturk.iq.mobil", "https://www.beinconnect.com.tr/",
					true, 0),
			new Service("TV+", "com.turkcell.ott", "https://tvplus.com.tr/", true, 0));
	/**
	 * Music: YouTube Music always opens its official site in the Boreal browser (sign in there);
	 * Spotify prefers its official phone app and falls back to the web player with a plain note.
	 */
	static final List<Service> MUSIC = List.of(
			new Service("YouTube Music", "com.google.android.apps.youtube.music",
					"https://music.youtube.com/", false, 0),
			new Service("Spotify", "com.spotify.music", "https://open.spotify.com/", true,
					R.string.spotify_web_note));

	private StreamingServices() {
	}

	/** The service behind a key of the car screen. */
	static Service of(CinemaPolicy.Source s) {
		return switch (s) {
			case NETFLIX -> ALL.get(0);
			case PRIME -> ALL.get(1);
			case BEIN -> ALL.get(2);
			case TVPLUS -> ALL.get(3);
			case MUSIC -> MUSIC.get(0);
			default -> throw new IllegalArgumentException(s.name());
		};
	}

	/** YouTube Music with the answers to a search; {@link me.aap.fermata.media.sound.PageMusic} plays the first. */
	static void searchMusic(MainActivityDelegate activity, String words) {
		DemTvActions.openWeb(activity, MUSIC_SEARCH + android.net.Uri.encode(words));
	}

	public static final String MUSIC_SEARCH = "https://music.youtube.com/search?q=";

	static void open(MainActivityDelegate activity, Service service) {
		if (service.appFirst && !activity.isCarActivity() &&
				!activity.getRuntimeHostMode().usesAutomotivePresentation()) {
			Context ctx = activity.getContext();
			Intent app = ctx.getPackageManager().getLaunchIntentForPackage(service.packageName);
			if (app != null) {
				try {
					ctx.startActivity(app.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
					return;
				} catch (RuntimeException ex) {
					Log.e(ex, "Unable to open ", service.packageName);
				}
			}
		}
		if (service.webNote != 0) UiUtils.showInfo(activity.getContext(), service.webNote);
		DemTvActions.openWeb(activity, activity.getContext()
				.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
				.getString(service.packageName, service.url));
	}

	/** Extra of the phone activity: index of the service whose site opens inside Boreal. */
	private static final String EXTRA_SIGN_IN = "boreal_sign_in";

	/** The sites that need a sign in, in the order of {@link #signIn}. */
	public static List<String> signInNames() {
		return List.of(ALL.get(0).name, ALL.get(1).name, ALL.get(3).name, ALL.get(2).name,
				MUSIC.get(0).name);
	}

	private static Service signInService(int index) {
		return switch (index) {
			case 0, 1 -> ALL.get(index);
			case 2 -> ALL.get(3);
			case 3 -> ALL.get(2);
			default -> MUSIC.get(0);
		};
	}

	/** Phone: opens the site in Boreal itself, so that the car screen shares the sign in. */
	public static void signIn(Context ctx, int service) {
		ctx.startActivity(new Intent(ctx, MainActivity.class).putExtra(EXTRA_SIGN_IN, service)
				.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP |
						Intent.FLAG_ACTIVITY_CLEAR_TOP));
	}

	/** @return true if the intent came from {@link #signIn} and its page was opened */
	public static boolean handleSignIn(MainActivityDelegate activity, Intent intent) {
		int service = intent.getIntExtra(EXTRA_SIGN_IN, -1);
		if ((service < 0) || (service >= signInNames().size())) return false;
		DemTvActions.openWeb(activity, signInService(service).url);
		return true;
	}

	private static String lastRemembered;

	/** Keeps the last page of a service, so its tile continues there. */
	public static void rememberPage(Context ctx, @Nullable String url) {
		// Called every few seconds while a page is open: write only when the page changed.
		if ((url == null) || url.equals(lastRemembered)) return;
		Service service = serviceOf(url);
		if (service == null) return;
		lastRemembered = url;
		ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
				.putString(service.packageName, url).apply();
	}

	/**
	 * These sites show films and play songs in a browser only in their computer version; the phone
	 * version just offers the app. It is the "desktop site" switch of every phone browser.
	 */
	public static boolean usesComputerVersion(@Nullable String url) {
		if (url == null) return false;
		try {
			String host = URI.create(url).getHost();
			Service s = (host == null) ? null : serviceOfHost(host.toLowerCase(Locale.ROOT));
			return (s != null) && (ALL.contains(s) || (s == MUSIC.get(0)));
		} catch (IllegalArgumentException ex) {
			return false;
		}
	}

	public static boolean isServiceHost(String host) {
		return serviceOfHost(host) != null;
	}

	/** The service of an ordinary https page; sign in and sign out pages are not remembered. */
	@Nullable
	static Service serviceOf(@Nullable String url) {
		if (url == null) return null;
		try {
			URI uri = URI.create(url);
			if (!"https".equals(uri.getScheme()) || (uri.getHost() == null)) return null;
			String path = (uri.getPath() == null) ? "" : uri.getPath().toLowerCase(Locale.ROOT);
			if (path.matches(".*(?:log-?in|log-?out|sign-?in|sign-?out|auth|giris|cikis).*")) return null;
			return serviceOfHost(uri.getHost().toLowerCase(Locale.ROOT));
		} catch (IllegalArgumentException ex) {
			return null;
		}
	}

	@Nullable
	private static Service serviceOfHost(String host) {
		for (List<Service> list : List.of(ALL, MUSIC)) {
			for (Service s : list) {
				String domain = URI.create(s.url).getHost().replaceFirst("^www\\.", "");
				if (host.equals(domain) || host.endsWith('.' + domain)) return s;
			}
		}
		return null;
	}

	static final class Service {
		final String name;
		final String packageName;
		final String url;
		final boolean appFirst;
		final int webNote;

		private Service(String name, String packageName, String url, boolean appFirst,
				int webNote) {
			this.name = name;
			this.packageName = packageName;
			this.url = url;
			this.appFirst = appFirst;
			this.webNote = webNote;
		}
	}
}
