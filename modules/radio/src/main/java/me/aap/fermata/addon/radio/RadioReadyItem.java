package me.aap.fermata.addon.radio;

import static android.support.v4.media.MediaMetadataCompat.METADATA_KEY_ALBUM;
import static android.support.v4.media.MediaMetadataCompat.METADATA_KEY_TITLE;

import android.net.Uri;
import android.support.v4.media.MediaMetadataCompat;

import androidx.annotation.NonNull;

import me.aap.fermata.media.engine.MetadataBuilder;
import me.aap.fermata.media.lib.MediaLib.BrowsableItem;
import me.aap.utils.async.FutureSupplier;
import me.aap.utils.text.SharedTextBuilder;
import me.aap.utils.vfs.generic.GenericFileSystem;

/** A ready made station of {@link ReadyStations}. */
final class RadioReadyItem extends RadioPlayableItem {
	static final String ID_PREFIX = RadioRootItem.SCHEME + ":ready:";
	private final ReadyStations.Station station;

	RadioReadyItem(@NonNull BrowsableItem parent, @NonNull ReadyStations.Station station) {
		super(ID_PREFIX + Uri.encode(station.name()), parent,
				GenericFileSystem.getInstance().create(station.url()));
		this.station = station;
	}

	static String name(String id) {
		return Uri.decode(id.substring(ID_PREFIX.length()));
	}

	@NonNull
	@Override
	public String getName() {
		return station.name();
	}

	@Override
	public int getIcon() {
		return me.aap.fermata.R.drawable.radio;
	}

	@Override
	public boolean isStream() {
		return true;
	}

	@NonNull
	@Override
	public Uri getLocation() {
		return Uri.parse(station.url());
	}

	@Override
	public String getUserAgent() {
		return RadioBrowserApi.USER_AGENT;
	}

	@NonNull
	@Override
	protected FutureSupplier<MediaMetadataCompat> loadMeta() {
		MetadataBuilder meta = new MetadataBuilder();
		meta.putString(METADATA_KEY_TITLE, station.name());
		meta.putString(METADATA_KEY_ALBUM, station.group());
		return buildMeta(meta);
	}

	@Override
	protected String buildSubtitle(MediaMetadataCompat md, SharedTextBuilder tb) {
		return "";
	}
}
