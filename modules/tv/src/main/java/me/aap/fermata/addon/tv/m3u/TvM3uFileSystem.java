package me.aap.fermata.addon.tv.m3u;

import androidx.annotation.NonNull;

import me.aap.fermata.vfs.m3u.M3uFile;
import me.aap.fermata.vfs.m3u.M3uFileSystem;
import me.aap.utils.app.App;
import me.aap.utils.async.FutureSupplier;
import me.aap.utils.log.Log;
import me.aap.utils.resource.Rid;

/**
 * @author Andrey Pavlenko
 */
public class TvM3uFileSystem extends M3uFileSystem {
	public static final String SCHEME_TVM3U = "tvm3u";
	private static final TvM3uFileSystem instance = new TvM3uFileSystem();

	public static TvM3uFileSystem getInstance() {
		return instance;
	}

	/** Registers a normal, editable source without downloading on the UI thread. */
	public TvM3uFile newDefaultSource(String url, String name) {
		TvM3uFile file = (TvM3uFile) newFile();
		file.setName(name);
		file.setUrl(url);
		file.setVideo(true);
		file.setUserAgent("Fermata/" + me.aap.fermata.BuildConfig.VERSION_NAME);
		file.setMaxAge(me.aap.fermata.vfs.m3u.M3uFile.M3U_FILE_AGE);
		return file;
	}

	@Override
	public String getScheme() {
		return SCHEME_TVM3U;
	}

	@NonNull
	@Override
	public FutureSupplier<TvM3uFile> getResource(Rid rid) {
		return super.getResource(rid).cast();
	}

	protected TvM3uFile createM3uFile(Rid rid) {
		return new TvM3uFile(rid);
	}

	@Override
	protected FutureSupplier<M3uFile> load(M3uFile file) {
		BundledChannels.limitWaiting(file);
		if (!BundledChannels.isNeeded(file)) return super.load(file);
		return App.get().execute(() -> BundledChannels.install(file), file).ifFail(err -> {
			Log.e(err, "Failed to unpack the channel list of the app");
			return file;
		}).then(super::load);
	}
}
