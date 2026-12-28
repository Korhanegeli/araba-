package me.aap.fermata.ui.view;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.util.TypedValue;

import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;

import me.aap.fermata.ui.policy.PhoneRootPolicy;
import me.aap.fermata.R;
import me.aap.fermata.addon.AddonCapability;
import me.aap.fermata.addon.AddonInfo;
import me.aap.fermata.addon.AddonManager;
import me.aap.fermata.ui.activity.MainActivityDelegate;

/** Shared visual tokens. Navigation and playback remain owned by the UI shell. */
public final class MediaHubStyle {
	private MediaHubStyle() {
	}

	/** Mid tones: each stays above 3:1 on both the cedar night and the pale day background. */
	public static int destinationAccent(int destination) {
		if (destination == R.id.folders_fragment) return 0xFFA9791C;
		if (destination == R.id.favorites_fragment) return 0xFFCB653C;
		if (destination == R.id.recent_fragment) return 0xFF65897B;
		if (destination == R.id.playlists_fragment) return 0xFF878238;
		AddonInfo info = AddonManager.get().getAddonInfo(destination);
		if (info != null) {
			if (info.hasCapability(AddonCapability.TV)) return 0xFF35956C;
			if (info.hasCapability(AddonCapability.YOUTUBE)) return 0xFFE0454F;
			if (info.hasCapability(AddonCapability.RADIO)) return 0xFFB85BA9;
			if (info.hasCapability(AddonCapability.WEB)) return 0xFF3F86D0;
		}
		return 0xFF35956C;
	}

	public static int routeAccent(MainActivityDelegate activity) {
		// On the phone the lists wear the colour of the chosen theme.
		if (PhoneRootPolicy.usesPhoneRoots(activity.getRuntimeHostMode())) {
			return color(activity.getContext(), android.R.attr.colorAccent, 0xFF7FD3A9);
		}
		return destinationAccent(activity.getActiveNavItemId());
	}

	public static Drawable card(Context context, int accent, boolean featured) {
		StateListDrawable states = new StateListDrawable();
		states.addState(new int[]{android.R.attr.state_focused}, surface(context, accent, featured, true));
		states.addState(new int[]{android.R.attr.state_selected}, surface(context, accent, featured, true));
		states.addState(new int[]{android.R.attr.state_activated}, surface(context, accent, featured, true));
		states.addState(new int[0], surface(context, accent, featured, false));
		GradientDrawable mask = new GradientDrawable();
		mask.setColor(0xFFFFFFFF);
		mask.setCornerRadius(dp(context, featured ? 26 : 20));
		return new RippleDrawable(ColorStateList.valueOf(ColorUtils.setAlphaComponent(accent, 55)), states, mask);
	}

	/** Only seen while it is touched or focused. */
	static Drawable quiet(Context context) {
		int accent = color(context, android.R.attr.colorAccent, 0xFF7FD3A9);
		StateListDrawable states = new StateListDrawable();
		GradientDrawable ring = new GradientDrawable();
		ring.setCornerRadius(dp(context, 28));
		ring.setStroke(Math.round(dp(context, 2)), accent);
		states.addState(new int[]{android.R.attr.state_focused}, ring);
		states.addState(new int[0], new android.graphics.drawable.ColorDrawable(0));
		GradientDrawable mask = new GradientDrawable();
		mask.setColor(0xFFFFFFFF);
		mask.setCornerRadius(dp(context, 28));
		return new RippleDrawable(ColorStateList.valueOf(ColorUtils.setAlphaComponent(accent, 70)), states, mask);
	}

	public static Drawable badge(Context context, int accent) {
		GradientDrawable shape = new GradientDrawable();
		shape.setColor(ColorUtils.setAlphaComponent(accent, 28));
		shape.setCornerRadius(dp(context, 28));
		return shape;
	}

	private static Drawable surface(Context context, int accent, boolean featured, boolean focused) {
		int base = color(context, com.google.android.material.R.attr.colorSecondary, 0xFF14261D);
		int line = color(context, com.google.android.material.R.attr.boxStrokeColor, 0xFF2F4F3F);
		GradientDrawable shape = new GradientDrawable();
		shape.setColor(focused ? ColorUtils.blendARGB(base, accent, .22F) : base);
		shape.setCornerRadius(dp(context, featured ? 26 : 20));
		shape.setStroke(Math.max(1, Math.round(dp(context, focused ? 3 : 1))),
				focused ? accent : line);
		return shape;
	}

	public static int color(Context context, int attribute, int fallback) {
		TypedValue value = new TypedValue();
		if (!context.getTheme().resolveAttribute(attribute, value, true)) return fallback;
		if (value.resourceId != 0) return ContextCompat.getColor(context, value.resourceId);
		return value.data;
	}

	private static float dp(Context context, int value) {
		return value * context.getResources().getDisplayMetrics().density;
	}
}
