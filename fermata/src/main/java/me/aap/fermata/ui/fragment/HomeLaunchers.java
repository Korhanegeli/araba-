package me.aap.fermata.ui.fragment;

import android.content.Context;

import androidx.annotation.DrawableRes;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;

import me.aap.fermata.R;
import me.aap.fermata.assistant.CarPlaces;

/**
 * The fixed home tiles that are not add-ons: official services by name (their own app icon is
 * read from the phone at run time, see {@link AppIcons}), directions and child mode.
 */
final class HomeLaunchers {
	static final String YOUTUBE_PACKAGE = "com.google.android.youtube";

	enum Kind {SERVICE, ROUTES, CHILD, MAP, PLACE}

	static final class Launcher {
		final Kind kind;
		final String palette;
		final CharSequence title;
		final CharSequence subtitle;
		@DrawableRes final int icon;
		@Nullable final StreamingServices.Service service;
		/** The {@link CarPlaces} name of a PLACE tile. */
		@Nullable String place;

		private Launcher(Kind kind, String palette, CharSequence title, CharSequence subtitle,
				int icon, @Nullable StreamingServices.Service service) {
			this.kind = kind;
			this.palette = palette;
			this.title = title;
			this.subtitle = subtitle;
			this.icon = icon;
			this.service = service;
		}

		@Nullable
		String packageName() {
			return (service == null) ? null : service.packageName;
		}
	}

	private HomeLaunchers() {
	}

	/** Netflix, Prime Video, TV+, beIN CONNECT, then YouTube Music and Spotify, in home order. */
	static List<Launcher> services(Context ctx) {
		List<Launcher> list = new ArrayList<>(6);
		String movies = ctx.getString(R.string.boreal_tile_movies);
		String music = ctx.getString(R.string.boreal_tile_music);
		StreamingServices.Service netflix = StreamingServices.ALL.get(0);
		StreamingServices.Service prime = StreamingServices.ALL.get(1);
		StreamingServices.Service ytMusic = StreamingServices.MUSIC.get(0);
		StreamingServices.Service spotify = StreamingServices.MUSIC.get(1);
		list.add(new Launcher(Kind.SERVICE, TilePalette.NETFLIX, netflix.name, movies,
				R.drawable.boreal_ic_film, netflix));
		list.add(new Launcher(Kind.SERVICE, TilePalette.PRIME, prime.name, movies,
				R.drawable.boreal_ic_reel, prime));
		StreamingServices.Service tvPlus = StreamingServices.of(CinemaPolicy.Source.TVPLUS);
		StreamingServices.Service bein = StreamingServices.of(CinemaPolicy.Source.BEIN);
		list.add(new Launcher(Kind.SERVICE, TilePalette.TVPLUS, tvPlus.name,
				ctx.getString(R.string.boreal_tile_tvplus), R.drawable.boreal_ic_remote, tvPlus));
		list.add(new Launcher(Kind.SERVICE, TilePalette.BEIN, bein.name,
				ctx.getString(R.string.boreal_tile_bein), R.drawable.boreal_ic_ball, bein));
		list.add(new Launcher(Kind.SERVICE, TilePalette.YT_MUSIC, ytMusic.name, music,
				R.drawable.boreal_ic_music, ytMusic));
		list.add(new Launcher(Kind.SERVICE, TilePalette.SPOTIFY, spotify.name, music,
				R.drawable.boreal_ic_music, spotify));
		return list;
	}

	/** The Harita tile: opens the maps app (Android Auto's map in the car) through CarIntents. */
	static Launcher map(Context ctx) {
		return new Launcher(Kind.MAP, TilePalette.ROUTE, ctx.getString(R.string.boreal_tile_map),
				ctx.getString(R.string.boreal_tile_map_sub), R.drawable.boreal_ic_route, null);
	}

	/** One touch to the saved home address. */
	static Launcher home(Context ctx) {
		return place(ctx, CarPlaces.HOME, R.string.boreal_tile_home_go, R.drawable.boreal_ic_home);
	}

	/** One touch to the saved work address. */
	static Launcher work(Context ctx) {
		return place(ctx, CarPlaces.WORK, R.string.boreal_tile_work_go, R.drawable.boreal_ic_work);
	}

	private static Launcher place(Context ctx, String name, int title, int icon) {
		String address = CarPlaces.all().get(name);
		boolean unset = (address == null) || address.isEmpty();
		Launcher launcher = new Launcher(Kind.PLACE, TilePalette.PLACE, ctx.getString(title),
				ctx.getString(unset ? R.string.boreal_tile_place_add : R.string.boreal_tile_routes),
				icon, null);
		launcher.place = name;
		return launcher;
	}

	/** Not on the home screen any more (Android Auto's own maps shows in the car); kept to restore. */
	static Launcher routes(Context ctx) {
		return new Launcher(Kind.ROUTES, TilePalette.ROUTE, ctx.getString(R.string.boreal_tile_routes),
				ctx.getString(R.string.boreal_tile_routes_sub), R.drawable.boreal_ic_route, null);
	}

	static Launcher child(Context ctx) {
		return new Launcher(Kind.CHILD, TilePalette.KID, ctx.getString(R.string.child_mode),
				ctx.getString(R.string.boreal_tile_child_sub), R.drawable.boreal_ic_kid, null);
	}
}
