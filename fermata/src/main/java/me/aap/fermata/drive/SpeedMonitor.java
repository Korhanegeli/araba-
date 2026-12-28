package me.aap.fermata.drive;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Looper;
import android.os.SystemClock;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import java.util.HashMap;
import java.util.Map;

import me.aap.fermata.diagnostics.DiagnosticPriority;
import me.aap.fermata.diagnostics.android.AndroidDiagnosticsRuntime;
import me.aap.utils.log.Log;

/**
 * Motion of the car from GPS. Positions are never stored; rounded to about ten kilometres one is used
 * for the weather of the road screen and for places nearby. {@link TripLog} adds up the way of the day.
 */
final class SpeedMonitor implements LocationListener {
	/** Outlives stop and start, so leaving the screen in a tunnel does not unlock. */
	private final MotionTracker motion = new MotionTracker();
	private final TripLog trip = new TripLog();
	@Nullable private Context app;
	private boolean running;
	/** The previous accurate fix. */
	@Nullable private Location last;
	private float bearing;

	static boolean hasPermission(Context ctx) {
		return ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) ==
				PackageManager.PERMISSION_GRANTED;
	}

	void start(Context ctx) {
		if (running || !hasPermission(ctx)) return;
		LocationManager lm = ctx.getSystemService(LocationManager.class);
		if (lm == null) return;
		try {
			lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, this,
					Looper.getMainLooper());
			running = true;
			app = ctx.getApplicationContext();
			motion.started(SystemClock.elapsedRealtime());
			DriveLocationService.start(ctx);
		} catch (SecurityException | IllegalArgumentException ex) {
			Log.e(ex, "Speed is not available");
		}
	}

	void stop(Context ctx) {
		if (!running) return;
		running = false;
		LocationManager lm = ctx.getSystemService(LocationManager.class);
		if (lm != null) lm.removeUpdates(this);
		DriveLocationService.stop(ctx);
		motion.stopped(SystemClock.elapsedRealtime());
		trip.stop(ctx);
		last = null;
	}

	/** Above the picture lock speed, as far as the last confident fixes tell. */
	boolean isDriving() {
		return motion.video.isMoving();
	}

	/** Not parked, as far as the last confident fixes tell. */
	boolean isMoving() {
		return motion.games.isMoving();
	}

	/** NaN while it is not known. */
	float kmh() {
		return motion.kmh(SystemClock.elapsedRealtime());
	}

	/** Where the car heads, in degrees from the north; the last one known while it stands. */
	float bearing() {
		return bearing;
	}

	/** Latitude and longitude rounded to a tenth of a degree, or null. */
	@Nullable
	double[] roughPosition() {
		Location l = last;
		return (l == null) ? null : new double[]{Math.round(l.getLatitude() * 10) / 10.0,
				Math.round(l.getLongitude() * 10) / 10.0};
	}

	@Override
	public void onLocationChanged(@NonNull Location location) {
		boolean speedError = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) &&
				location.hasSpeedAccuracy();
		boolean wasDriving = motion.video.isMoving();
		boolean wasMoving = motion.games.isMoving();
		long time = location.getElapsedRealtimeNanos() / 1_000_000L;
		float way = (last == null) ? Float.NaN : last.distanceTo(location);
		boolean accurate = motion.fix(time,
				location.hasAccuracy() ? location.getAccuracy() : Float.NaN,
				location.hasSpeed() ? location.getSpeed() : Float.NaN,
				speedError ? location.getSpeedAccuracyMetersPerSecond() : Float.NaN,
				way);
		if (accurate) last = location;
		// A standing receiver turns at random.
		if (accurate && location.hasBearing() && (location.getSpeed() > 2)) bearing = location.getBearing();
		// Only the car's own drive: the phone in a pocket or on a bus is nobody's trip.
		if (accurate && (app != null) && DriveGuard.isCarScreenActive()) {
			trip.fix(app, time, way, motion.kmh(SystemClock.elapsedRealtime()) >= ParkedPolicy.MOVING_KMH);
		}
		// Only the state is logged, never the position or the speed.
		if (wasDriving != motion.video.isMoving()) record("video", motion.video.isMoving());
		if (wasMoving != motion.games.isMoving()) record("games", motion.games.isMoving());
	}

	@Override
	public void onProviderDisabled(@NonNull String provider) {
		motion.signalLost();
		last = null;
		record("gps", "disabled");
	}

	@Override
	public void onProviderEnabled(@NonNull String provider) {
	}

	private static void record(String type, boolean moving) {
		record(type, moving ? "locked" : "open");
	}

	private static void record(String type, String state) {
		Map<String, Object> attributes = new HashMap<>(2);
		attributes.put("type", type);
		attributes.put("state", state);
		AndroidDiagnosticsRuntime.get().recordEssential("drive", "speed_lock_changed",
				DiagnosticPriority.STATE, null, attributes);
	}

	/** Still called by Android releases before API 30. */
	@Override
	@SuppressWarnings("deprecation")
	public void onStatusChanged(String provider, int status, Bundle extras) {
	}
}
