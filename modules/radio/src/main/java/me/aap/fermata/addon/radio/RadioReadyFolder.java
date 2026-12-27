package me.aap.fermata.addon.radio;

import android.net.Uri;

import java.util.ArrayList;
import java.util.List;

import me.aap.fermata.media.lib.MediaLib.Item;
import me.aap.utils.async.FutureSupplier;

/** One group of the ready made stations. */
final class RadioReadyFolder extends RadioFolder {
	static final String ID_PREFIX = RadioRootItem.SCHEME + ":group:";
	private final String group;

	RadioReadyFolder(RadioRootItem root, String group) {
		super(ID_PREFIX + Uri.encode(group), root, group, me.aap.fermata.R.drawable.radio);
		this.group = group;
	}

	static String group(String id) {
		return Uri.decode(id.substring(ID_PREFIX.length()));
	}

	@Override
	protected FutureSupplier<List<Item>> listChildren() {
		return ReadyStations.get().map(all -> {
			List<Item> items = new ArrayList<>();
			for (ReadyStations.Station s : all) {
				if (s.group().equals(group)) items.add(new RadioReadyItem(this, s));
			}
			return items;
		});
	}
}
