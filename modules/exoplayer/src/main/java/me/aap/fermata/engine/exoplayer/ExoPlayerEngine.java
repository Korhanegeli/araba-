package me.aap.fermata.engine.exoplayer;

import static me.aap.utils.async.Completed.completed;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.SurfaceView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.Metadata;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.PlaybackParameters;
import androidx.media3.common.Player;
import androidx.media3.common.Timeline;
import androidx.media3.common.VideoSize;
import androidx.media3.common.audio.AudioProcessor;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.common.util.Util;
import androidx.media3.datasource.DataSource;
import androidx.media3.datasource.DefaultDataSource;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.datasource.HttpDataSource;
import androidx.media3.datasource.ResolvingDataSource;
import androidx.media3.datasource.cronet.CronetDataSource;
import androidx.media3.datasource.cronet.CronetUtil;
import androidx.media3.exoplayer.DefaultLoadControl;
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.audio.AudioSink;
import androidx.media3.exoplayer.audio.DefaultAudioSink;
import androidx.media3.exoplayer.audio.DefaultAudioTrackBufferSizeProvider;
import androidx.media3.exoplayer.audio.TeeAudioProcessor;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.exoplayer.source.MediaSource;
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy;
import androidx.media3.extractor.metadata.icy.IcyInfo;
import androidx.media3.extractor.metadata.id3.TextInformationFrame;

import org.chromium.net.CronetEngine;

import java.net.CookieHandler;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;

import me.aap.fermata.BuildConfig;
import me.aap.fermata.FermataApplication;
import me.aap.fermata.diagnostics.DiagnosticEvent;
import me.aap.fermata.diagnostics.DiagnosticPriority;
import me.aap.fermata.diagnostics.DiagnosticScope;
import me.aap.fermata.media.engine.AudioStreamInfo;
import me.aap.fermata.media.engine.EnginePrepareWatchdog;
import me.aap.fermata.media.engine.MediaEngine;
import me.aap.fermata.media.engine.MediaEngineBase;
import me.aap.fermata.media.engine.MediaEngineException;
import me.aap.fermata.media.engine.PictureLimit;
import me.aap.fermata.media.lib.MediaLib.PlayableItem;
import me.aap.fermata.media.net.PlaybackRequestProfile;
import me.aap.fermata.media.net.ResolvedRemotePlaybackRequest;
import me.aap.fermata.media.net.RemotePlaybackItem;
import me.aap.fermata.media.net.RemotePlaybackRequest;
import me.aap.fermata.media.sound.SongTitle;
import me.aap.fermata.media.sound.SoundBands;
import me.aap.fermata.media.pref.MediaPrefs;
import me.aap.fermata.ui.view.VideoView;
import me.aap.fermata.ui.policy.VideoFormatSnapshot;
import me.aap.utils.async.FutureSupplier;
import me.aap.utils.log.Log;

/**
 * @author Andrey Pavlenko
 */
@UnstableApi
public class ExoPlayerEngine extends MediaEngineBase implements Player.Listener {
	static final long EXO_PREPARE_TIMEOUT_MS = 30_000L;
	private static final DataSource.Factory httpDsFactory;
	private static final DataSource.Factory plainHttpDsFactory = new DefaultHttpDataSource.Factory();

	static {
		httpDsFactory = createHttpDataSourceFactory();
	}

	private static DataSource.Factory createHttpDataSourceFactory() {
		try {
			CronetEngine cre = CronetUtil.buildCronetEngine(FermataApplication.get(),
					"Fermata/" + BuildConfig.VERSION_NAME, true);
			if (cre != null) {
				// A station's server that hangs is asked again soon instead of waited for.
				return new CronetDataSource.Factory(cre, Executors.newSingleThreadExecutor())
						.setConnectionTimeoutMs(6_000);
			}
		} catch (Throwable err) {
			Log.w(err, "Cronet is unavailable. Falling back to the default HTTP data source.");
		}

		CookieManager cookieManager = new CookieManager();
		cookieManager.setCookiePolicy(CookiePolicy.ACCEPT_ORIGINAL_SERVER);
		CookieHandler.setDefault(cookieManager);
		return plainHttpDsFactory;
	}

	private final Context context;
	private final Timeline.Period period = new Timeline.Period();
	private final ExoPlayer player;
	private final EnginePrepareWatchdog prepareWatchdog;
	private final EnginePrepareWatchdog stallWatchdog;
	private final LiveRecovery recovery = new LiveRecovery();
	/** Read by the loading threads. */
	private volatile boolean otherWay;
	private final Handler handler = new Handler(Looper.getMainLooper());
	private final Runnable reload = this::reloadLive;
	private volatile PlayableItem source;
	private FutureSupplier<RemotePlaybackRequest> remotePrepare;
	private RemotePlaybackRequest remoteRequest;
	private long prepareGeneration;
	private long errorGeneration = -1L;
	private boolean preparing;
	private boolean buffering;
	private boolean reservePending;
	private long stalledWith;
	private boolean isHls;

	private void recordDiagnostic(String name, DiagnosticScope scope, DiagnosticPriority priority,
			@Nullable PlayableItem item, long generation, @Nullable String reason,
			@Nullable String errorClass) {
		try {
			DiagnosticEvent.Builder event = DiagnosticEvent.builder("engine_exoplayer", name)
					.scope(scope).priority(priority)
					.put("engine_id", MediaPrefs.MEDIA_ENG_EXO)
					.put("engine_class", getClass().getSimpleName())
					.put("generation", generation)
					.put("item_class", (item == null) ? "none" : item.getClass().getSimpleName())
					.put("item_fingerprint", (item == null) ? 0 : System.identityHashCode(item))
					.put("remote", item instanceof RemotePlaybackItem);
			if (reason != null) event.put("reason", reason);
			if (errorClass != null) event.put("error_class", errorClass);
			FermataApplication.get().getDiagnostics().record(event.build());
		} catch (Throwable ignored) {
			// Diagnostics must never affect ExoPlayer callbacks or playback.
		}
	}

	public ExoPlayerEngine(Context ctx, Listener listener) {
		super(listener);
		context = ctx;
		DefaultDataSource.Factory dsFactory = new DefaultDataSource.Factory(ctx, this::openHttp);
		MediaSource.Factory msFactory =
				new DefaultMediaSourceFactory(ctx).setDataSourceFactory(dsFactory);
		player = new ExoPlayer.Builder(ctx, new DefaultRenderersFactory(ctx) {
			{
				setEnableDecoderFallback(true);
				setExtensionRendererMode(EXTENSION_RENDERER_MODE_ON);
			}

			@Override
			protected AudioSink buildAudioSink(@NonNull Context context,
					boolean enableFloatOutput, boolean enableAudioTrackPlaybackParams) {
				return new DefaultAudioSink.Builder(ctx)
						.setAudioProcessors(new AudioProcessor[]{new TeeAudioProcessor(new SoundTap())})
						.setAudioTrackBufferSizeProvider(
								new DefaultAudioTrackBufferSizeProvider.Builder()
										.setMaxPcmBufferDurationUs(5_000_000)
										.setPcmBufferMultiplicationFactor(16)
										.setOffloadBufferDurationUs(120_000_000).build())
						.build();
			}
		}).setMediaSourceFactory(msFactory).setLoadControl(new DefaultLoadControl.Builder()
				.setBufferDurationsMsForStreaming(60_000, 60_000, 1_000, 3_000).build()).build();
		player.addListener(this);
		// The phone's screen is usually off in the car; loading must go on all the same.
		if (ctx.checkSelfPermission(Manifest.permission.WAKE_LOCK) ==
				PackageManager.PERMISSION_GRANTED) player.setWakeMode(C.WAKE_MODE_NETWORK);
		prepareWatchdog = new EnginePrepareWatchdog(handler::postDelayed,
				this::onPrepareTimeout);
		stallWatchdog = new EnginePrepareWatchdog(handler::postDelayed, this::onStalled);
	}

	@Override
	public int getId() {
		return MediaPrefs.MEDIA_ENG_EXO;
	}

	@SuppressLint("SwitchIntDef")
	@Override
	public void prepare(PlayableItem source) {
		prepareWatchdog.cancel();
		if (this.source == null) stopped(false);
		else stop();
		this.source = source;
		SongTitle.start(source.isVideo() ? null : source.getName());
		recovery.reset();
		otherWay = false;
		reservePending = true;
		preparing = true;
		buffering = false;
		long generation = ++prepareGeneration;
		recordDiagnostic("prepare_started", DiagnosticScope.ESSENTIAL, DiagnosticPriority.STATE,
				source, generation, null, null);

		if (source instanceof RemotePlaybackItem remote) {
			if (!ExoPlayerEngineProvider.playbackCapabilities().containsAll(
					remote.getPlaybackRequestProfile().getRequiredEngineCapabilities())) {
				recordDiagnostic("prepare_rejected", DiagnosticScope.ESSENTIAL,
						DiagnosticPriority.WARN, source, generation, "unsupported_profile", null);
				playbackRequestFailed(source, generation,
						new IllegalArgumentException("Unsupported playback request profile"));
				return;
			}
			try {
				remotePrepare = remote.prepareRemotePlayback(
						progress -> listener.onEnginePreparing(this, progress))
						.main().onCompletion((request, error) -> {
					if ((generation != prepareGeneration) || (this.source != source)) {
						recordDiagnostic("prepare_callback_rejected", DiagnosticScope.DETAILED,
								DiagnosticPriority.DETAIL, source, generation, "stale_generation", null);
						if (request != null) request.close();
						return;
					}
					remotePrepare = null;
					if (error != null) playbackRequestFailed(source, generation, error);
					else prepareSource(source, request);
				});
			} catch (Throwable ex) {
				playbackRequestFailed(source, generation, ex);
			}
			return;
		}

		prepareSource(source, null);
	}

	private void prepareSource(PlayableItem source, @Nullable RemotePlaybackRequest request) {
		remoteRequest = request;
		Uri uri = (request == null) ? source.getLocation()
				: Uri.parse(request.getLocation().toString());
		MediaItem m = MediaItem.fromUri(uri);
		isHls = Util.inferContentType(uri) == C.CONTENT_TYPE_HLS;
		if (request != null) {
			ResolvedRemotePlaybackRequest resolved;
			try {
				resolved = request.resolve(System.currentTimeMillis(),
						ExoPlayerEngineProvider.playbackCapabilities());
			} catch (Throwable ex) {
				playbackRequestFailed(source, prepareGeneration, ex);
				return;
			}
			DataSource.Factory profileHttp = () -> new ProfileHttpDataSource(resolved);
			DefaultDataSource.Factory dataSource = new DefaultDataSource.Factory(context, profileHttp);
			DefaultMediaSourceFactory mediaSources = new DefaultMediaSourceFactory(context)
					.setDataSourceFactory(dataSource);
			if (resolved.getProfile().getRequiredEngineCapabilities().contains(
					PlaybackRequestProfile.EngineCapability.SINGLE_ATTEMPT_LOADING)) {
				mediaSources.setLoadErrorHandlingPolicy(new DefaultLoadErrorHandlingPolicy(0));
			}
			MediaSource mediaSource = mediaSources.createMediaSource(m);
			player.setMediaSource(mediaSource);
			player.prepare();
			return;
		}
		Map<String, String> headers = source.getRequestHeaders();
		if (headers.isEmpty()) {
			player.setMediaItem(m);
		} else {
			DataSource.Factory resolving = new ResolvingDataSource.Factory(this::openHttp,
					dataSpec -> dataSpec.withAdditionalHeaders(headers));
			DefaultDataSource.Factory dataSource = new DefaultDataSource.Factory(context, resolving);
			MediaSource mediaSource = new DefaultMediaSourceFactory(context)
					.setDataSourceFactory(dataSource).createMediaSource(m);
			player.setMediaSource(mediaSource);
		}
		player.prepare();
		prepareWatchdog.arm(EXO_PREPARE_TIMEOUT_MS);
	}

	private void playbackRequestFailed(PlayableItem source, long generation, Throwable error) {
		if ((generation != prepareGeneration) || (this.source != source)) {
			recordDiagnostic("prepare_callback_rejected", DiagnosticScope.DETAILED,
					DiagnosticPriority.DETAIL, source, generation, "stale_generation", null);
			return;
		}
		if (!claimEngineError(generation)) return;
		releaseRemoteRequest();
		prepareWatchdog.cancel();
		preparing = false;
		recordDiagnostic("engine_error", DiagnosticScope.ESSENTIAL, DiagnosticPriority.ERROR, source,
				generation, null, (error == null) ? "unknown" : error.getClass().getSimpleName());
		listener.onEngineError(this, error);
	}

	@Override
	public void start() {
		player.setPlayWhenReady(true);
		recordDiagnostic("started", DiagnosticScope.ESSENTIAL, DiagnosticPriority.STATE, source,
				prepareGeneration, null, null);
		listener.onEngineStarted(this);
		started();
	}

	@Override
	public void stop() {
		prepareWatchdog.cancel();
		cancelReload();
		preparing = false;
		buffering = false;
		PlayableItem previous = source;
		prepareGeneration++;
		releaseRemoteRequest();
		FutureSupplier<RemotePlaybackRequest> pending = remotePrepare;
		remotePrepare = null;
		if (pending != null) pending.cancel();
		stopped(false);
		player.stop();
		source = null;
		recordDiagnostic("stopped", DiagnosticScope.ESSENTIAL, DiagnosticPriority.STATE, previous,
				prepareGeneration, null, null);
	}

	private void releaseRemoteRequest() {
		RemotePlaybackRequest request = remoteRequest;
		remoteRequest = null;
		if (request != null) request.close();
	}

	@Override
	public void pause() {
		cancelReload();
		stopped(true);
		player.setPlayWhenReady(false);
	}

	@Override
	public PlayableItem getSource() {
		return source;
	}

	@Override
	public FutureSupplier<Long> getDuration() {
		return completed(!isHls && (source != null) ? player.getDuration() : 0);
	}

	@Override
	public FutureSupplier<Long> getPosition() {
		syncSub(false);
		return completed(pos());
	}

	@Override
	protected FutureSupplier<Long> getSubtitlePosition() {
		return completed(pos());
	}

	private long pos() {
		if (source == null) return 0L;
		var pos = player.getCurrentPosition();
		if (isHls) {
			var tl = player.getCurrentTimeline();
			if (!tl.isEmpty()) {
				pos -= tl.getPeriod(player.getCurrentPeriodIndex(), period).getPositionInWindowMs();
			}
		}
		return pos - source.getOffset();
	}

	protected long subSchedulerClock() {
		return pos();
	}

	void syncSub(boolean restart) {
		syncSub(subSchedulerClock(), speed(), restart);
	}

	@Override
	public void setPosition(long position) {
		if (source == null) return;
		if (isLive()) {
			// The counter of a live channel names no place in the part that is still offered.
			seekToLive();
			return;
		}
		var pos = source.getOffset() + position;
		player.seekTo(pos);
		syncSub(true);
	}

	@Override
	public FutureSupplier<Float> getSpeed() {
		return completed(speed());
	}

	private float speed() {
		return player.getPlaybackParameters().speed;
	}

	@Override
	public void setSpeed(float speed) {
		player.setPlaybackParameters(new PlaybackParameters(speed));
		syncSub(true);
	}

	@Override
	public void setVideoView(VideoView view) {
		super.setVideoView(view);
		SurfaceView surface = (view == null) ? null : view.getVideoSurface();
		player.setVideoSurfaceHolder((surface == null) ? null : surface.getHolder());
		if (view != null) limitPicture(view.isOnCarScreen());
	}

	private void limitPicture(boolean car) {
		PictureLimit limit = PictureLimit.of(car);
		var now = player.getTrackSelectionParameters();
		if ((now.maxVideoBitrate == limit.bitrate) &&
				(now.forceHighestSupportedBitrate == limit.fixed)) return;
		var next = now.buildUpon().setMaxVideoBitrate(limit.bitrate)
				.setForceHighestSupportedBitrate(limit.fixed);
		if (limit.width > 0) next.setMaxVideoSize(limit.width, limit.height);
		else next.clearVideoSizeConstraints();
		player.setTrackSelectionParameters(next.build());
	}

	@Override
	public float getVideoWidth() {
		return player.getVideoSize().width;
	}

	@Override
	public float getVideoHeight() {
		return player.getVideoSize().height;
	}

	@Override
	public float getVideoPixelWidthHeightRatio() {
		VideoSize size = player.getVideoSize();
		return (size == null) ? 1f : size.pixelWidthHeightRatio;
	}

	@Override
	public VideoFormatSnapshot getVideoFormatSnapshot() {
		VideoSize size = player.getVideoSize();
		return videoFormatSnapshot(size, size.unappliedRotationDegrees);
	}

	static VideoFormatSnapshot videoFormatSnapshot(@Nullable VideoSize size) {
		return videoFormatSnapshot(size, 0);
	}

	static VideoFormatSnapshot videoFormatSnapshot(@Nullable VideoSize size, int rotationDegrees) {
		if (size == null) return VideoFormatSnapshot.unknown();
		int width = size.width;
		int height = size.height;
		float pixelWidthHeightRatio = size.pixelWidthHeightRatio;
		if (isQuarterTurn(rotationDegrees)) {
			int value = width;
			width = height;
			height = value;
			if (Float.isFinite(pixelWidthHeightRatio) && (pixelWidthHeightRatio > 0f)) {
				pixelWidthHeightRatio = 1f / pixelWidthHeightRatio;
			}
		}
		return new VideoFormatSnapshot(width, height, width, height, pixelWidthHeightRatio);
	}

	static boolean isQuarterTurn(int rotationDegrees) {
		return (Math.abs(rotationDegrees) % 180) != 0;
	}

	@Override
	public int getAudioSessionId() {
		return player.getAudioSessionId();
	}

	@Override
	public void onAudioSessionIdChanged(int audioSessionId) {
		listener.onEngineAudioSessionIdChanged(this, audioSessionId);
	}

	@Override
	public List<AudioStreamInfo> getAudioStreamInfo() {
		var groups = player.getCurrentTracks().getGroups();
		var streams = new ArrayList<AudioStreamInfo>();
		for (int i = 0, n = groups.size(); i < n; i++) {
			var group = groups.get(i);
			if (group.getType() != C.TRACK_TYPE_AUDIO) continue;
			for (int j = 0; j < group.length; j++) {
				var fmt = group.getTrackFormat(j);
				streams.add(new AudioStreamInfo(i * 1000L + j, fmt.language, fmt.label));
			}
		}
		return streams;
	}

	@Nullable
	@Override
	public AudioStreamInfo getCurrentAudioStreamInfo() {
		var groups = player.getCurrentTracks().getGroups();
		for (int i = 0, n = groups.size(); i < n; i++) {
			var group = groups.get(i);
			if (group.getType() != C.TRACK_TYPE_AUDIO) continue;
			for (int j = 0; j < group.length; j++) {
				if (group.isTrackSelected(j)) {
					var fmt = group.getTrackFormat(j);
					return new AudioStreamInfo(i * 1000L + j, fmt.language, fmt.label);
				}
			}
		}
		return null;
	}

	@Override
	public void setCurrentAudioStream(@Nullable AudioStreamInfo info) {
		if (info == null) return;

		var groups = player.getCurrentTracks().getGroups();
		for (int i = 0, n = groups.size(); i < n; i++) {
			var group = groups.get(i);
			if (group.getType() != C.TRACK_TYPE_AUDIO) continue;
			for (int j = 0; j < group.length; j++) {
				if (info.getId() != (i * 1000L + j)) continue;
				player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon()
						.setOverrideForType(new androidx.media3.common.TrackSelectionOverride(
								group.getMediaTrackGroup(), j)).build());
				return;
			}
		}
	}

	@Override
	public void close() {
		prepareWatchdog.cancel();
		cancelReload();
		stop();
		super.close();
		player.removeListener(this);
		player.release();
		source = null;
	}

	@Override
	public void mute(Context ctx) {
		player.setVolume(0f);
	}

	@Override
	public void unmute(Context ctx) {
		player.setVolume(1f);
	}

	@Override
	public void onPlaybackStateChanged(int playbackState) {
		if (playbackState == Player.STATE_BUFFERING) {
			buffering = true;
			recovery.interrupted(SystemClock.elapsedRealtime());
			if (isLive()) armStallWatchdog();
			listener.onEngineBuffering(this, player.getBufferedPercentage());
		} else if (playbackState == Player.STATE_READY) {
			prepareWatchdog.cancel();
			stallWatchdog.cancel();
			recovery.playing(SystemClock.elapsedRealtime());
			if (buffering) {
				buffering = false;
				listener.onEngineBufferingCompleted(this);
			}
			if (preparing) {
				preparing = false;
				long off = source.getOffset();
				if (off > 0) player.seekTo(off);
				recordDiagnostic("prepared", DiagnosticScope.ESSENTIAL, DiagnosticPriority.STATE, source,
						prepareGeneration, "ready", null);
				listener.onEnginePrepared(this);
				var prefs = source.getPrefs();
				MediaEngine.selectMediaStream(prefs::getAudioIdPref, prefs::getAudioLangPref,
						prefs::getAudioKeyPref, () -> completed(getAudioStreamInfo()),
						this::setCurrentAudioStream);
			}
		} else if (playbackState == Player.STATE_ENDED) {
			stopped(false);
			listener.onEngineEnded(this);
		}
	}

	@Override
	public void onVideoSizeChanged(VideoSize videoSize) {
		listener.onVideoSizeChanged(this, videoSize.width, videoSize.height);
	}

	@Override
	public void onRenderedFirstFrame() {
		recordDiagnostic("first_frame", DiagnosticScope.ESSENTIAL, DiagnosticPriority.STATE, source,
				prepareGeneration, "rendered", null);
		listener.onVideoFirstFrame(this);
	}

	@Override
	public void onPlayerError(@NonNull PlaybackException error) {
		prepareWatchdog.cancel();
		PlayableItem item = source;
		if ((item != null) && isLive() && recover(failureOf(error))) return;
		if ((item == null) || !claimEngineError(prepareGeneration)) return;
		preparing = false;
		buffering = false;
		recordDiagnostic("engine_error", DiagnosticScope.ESSENTIAL, DiagnosticPriority.ERROR, source,
				prepareGeneration, null, error.getClass().getSimpleName());
		listener.onEngineError(this, error);
	}

	private void onPrepareTimeout() {
		PlayableItem item = source;
		long generation = prepareGeneration;
		if (!preparing || (item == null) || !claimEngineError(generation)) return;
		preparing = false;
		buffering = false;
		cancelReload();
		player.stop();
		MediaEngineException error = new MediaEngineException("EXO_PREPARE_TIMEOUT");
		recordDiagnostic("prepare_timeout", DiagnosticScope.ESSENTIAL, DiagnosticPriority.ERROR,
				item, generation, "deadline_exceeded", error.getClass().getSimpleName());
		listener.onEngineError(this, error);
	}

	private boolean isLive() {
		PlayableItem item = source;
		return (item != null) && item.isLiveStream() && !item.isSeekable();
	}

	static LiveRecovery.Failure failureOf(PlaybackException error) {
		int code = error.errorCode;
		if (code == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) return LiveRecovery.Failure.BEHIND;
		return switch (code) {
			case PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
					PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
					PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
					PlaybackException.ERROR_CODE_TIMEOUT -> LiveRecovery.Failure.NETWORK;
			default -> isServerBusy(error) ? LiveRecovery.Failure.NETWORK : LiveRecovery.Failure.OTHER;
		};
	}

	/** The station exists but its server cannot answer at the moment. */
	private static boolean isServerBusy(PlaybackException error) {
		return (error.getCause() instanceof HttpDataSource.InvalidResponseCodeException http) &&
				LiveRecovery.isTemporary(http.responseCode);
	}

	/** Plays a little behind the newest picture, so that weak reception is not seen at once. */
	private void seekToLive() {
		player.seekToDefaultPosition();
		reservePending = true;
		keepReserve();
	}

	private void keepReserve() {
		if (!reservePending || !isLive()) return;
		Timeline timeline = player.getCurrentTimeline();
		if (timeline.isEmpty()) return;
		Timeline.Window window = timeline.getWindow(player.getCurrentMediaItemIndex(),
				new Timeline.Window());
		if (window.isPlaceholder || (window.durationUs == C.TIME_UNSET)) return;
		reservePending = false;
		long normal = window.getDefaultPositionMs();
		long start = LiveRecovery.startPosition(window.getDurationMs(), normal);
		if (window.isLive() && (start < normal)) player.seekTo(start);
	}

	@Override
	public void onTimelineChanged(@NonNull Timeline timeline, int reason) {
		keepReserve();
	}

	private DataSource openHttp() {
		return (otherWay ? plainHttpDsFactory : httpDsFactory).createDataSource();
	}

	private void armStallWatchdog() {
		stalledWith = loaded();
		stallWatchdog.arm(preparing ? LiveRecovery.SILENT_START_MILLIS : LiveRecovery.STALL_MILLIS);
	}

	/** Grows with everything that comes from the station, its list of pieces included. */
	private long loaded() {
		Timeline timeline = player.getCurrentTimeline();
		boolean known = !timeline.isEmpty() &&
				!timeline.getWindow(player.getCurrentMediaItemIndex(), new Timeline.Window()).isPlaceholder;
		return player.getTotalBufferedDuration() + (known ? 1L : 0L);
	}

	private boolean recover(LiveRecovery.Failure failure) {
		stallWatchdog.cancel();
		recovery.interrupted(SystemClock.elapsedRealtime());
		long delay = recovery.next(failure);
		if (delay < 0L) return false;
		recordDiagnostic("live_reload", DiagnosticScope.ESSENTIAL, DiagnosticPriority.WARN, source,
				prepareGeneration, failure.name().toLowerCase(java.util.Locale.ROOT), null);
		handler.removeCallbacks(reload);
		handler.postDelayed(reload, delay);
		return true;
	}

	/** Loads the same channel again; the sound or picture shown before stays until it is there. */
	private void reloadLive() {
		if (!isLive()) return;
		player.stop();
		// A connection that died is kept and used again by its own library: ask on a new one.
		otherWay = !otherWay;
		player.seekToDefaultPosition();
		reservePending = true;
		player.prepare();
		if (preparing) prepareWatchdog.arm(EXO_PREPARE_TIMEOUT_MS);
		armStallWatchdog();
	}

	private void onStalled() {
		if (!isLive() || (player.getPlaybackState() == Player.STATE_READY)) return;
		if (loaded() > stalledWith) {
			// Slow, but it comes: starting over would only throw that away.
			armStallWatchdog();
			return;
		}
		if (preparing) {
			// Asked again a few times; after that the wait for the first picture ends as before.
			recover(LiveRecovery.Failure.SILENT);
		} else if (!recover(LiveRecovery.Failure.NETWORK)) {
			onPlayerError(new PlaybackException("Live stream stalled", null,
					PlaybackException.ERROR_CODE_TIMEOUT));
		}
	}

	private void cancelReload() {
		stallWatchdog.cancel();
		handler.removeCallbacks(reload);
	}

	private boolean claimEngineError(long generation) {
		if (errorGeneration == generation) return false;
		errorGeneration = generation;
		return true;
	}

	/** Radio stations tell the song with their sound. */
	@Override
	public void onMetadata(@NonNull Metadata metadata) {
		PlayableItem item = source;
		if ((item == null) || item.isVideo()) return;
		String title = null;
		String artist = null;
		for (int i = 0; i < metadata.length(); i++) {
			Metadata.Entry e = metadata.get(i);
			if (e instanceof IcyInfo icy) title = icy.title;
			else if ((e instanceof TextInformationFrame t) && !t.values.isEmpty()) {
				if ("TIT2".equals(t.id)) title = t.values.get(0);
				else if ("TPE1".equals(t.id)) artist = t.values.get(0);
			}
		}
		if (title != null) SongTitle.heard((artist == null) ? title : artist + " - " + title);
	}

	@Override
	public void onIsPlayingChanged(boolean isPlaying) {
		SoundBands.get().setRunning(isPlaying, System.nanoTime());
	}

	/** Lets the lights of the car's road screen follow the sound; the sound itself is not changed. */
	private static final class SoundTap implements TeeAudioProcessor.AudioBufferSink {
		private boolean usable;

		@Override
		public void flush(int sampleRateHz, int channelCount, int encoding) {
			usable = (encoding == C.ENCODING_PCM_16BIT) || (encoding == C.ENCODING_PCM_FLOAT);
			if (usable) SoundBands.get().start(sampleRateHz, channelCount, encoding == C.ENCODING_PCM_FLOAT);
		}

		@Override
		public void handleBuffer(ByteBuffer buffer) {
			if (usable) SoundBands.get().write(buffer, System.nanoTime());
		}
	}
}
