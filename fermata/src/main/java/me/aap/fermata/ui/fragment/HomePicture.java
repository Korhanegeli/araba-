package me.aap.fermata.ui.fragment;

import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.Nullable;

import me.aap.fermata.R;
import me.aap.fermata.ui.activity.MainActivityDelegate;
import me.aap.fermata.ui.view.MediaHubStyle;
import me.aap.utils.app.App;

/**
 * The picture of the theme at the top of the phone home. It is already faded into the page below and
 * into one plain colour above, which the area behind the clock takes while the home is shown.
 */
final class HomePicture {
	/** Everything on the home but the picture: name, button, two rows of tiles, bottom menu, bars. */
	private static final int CONTENT_DP = 640;
	private static final int MAX_SPACE_DP = 118;
	/** With less room than this the picture would be hidden behind the tiles. */
	private static final int MIN_SPACE_DP = 40;
	/** Decoded once, for the theme that is shown. */
	@Nullable private static Bitmap picture;
	private static int pictureId;

	private HomePicture() {
	}

	/** The free space between the name and the button, 0 when the picture has no room. */
	static int spaceDp(int widthDp, int heightDp) {
		if (widthDp >= 600) return 0;
		int space = Math.min(MAX_SPACE_DP, heightDp - CONTENT_DP);
		return (space < MIN_SPACE_DP) ? 0 : space;
	}

	private static int id(View view, MainActivityDelegate activity) {
		if (activity.getRuntimeHostMode().usesAutomotivePresentation()) return 0;
		Configuration c = view.getResources().getConfiguration();
		if (spaceDp(c.screenWidthDp, c.screenHeightDp) == 0) return 0;
		android.util.TypedValue value = new android.util.TypedValue();
		return view.getContext().getTheme().resolveAttribute(R.attr.borealHero, value, true) ?
				value.resourceId : 0;
	}

	static void bind(View view, MainActivityDelegate activity) {
		ImageView image = view.findViewById(R.id.boreal_picture);
		int id = id(view, activity);
		if ((image == null) || (id == 0)) return;
		Resources res = view.getResources();
		Configuration c = res.getConfiguration();
		View space = view.findViewById(R.id.boreal_picture_space);
		ViewGroup.LayoutParams p = space.getLayoutParams();
		p.height = Math.round(spaceDp(c.screenWidthDp, c.screenHeightDp) *
				res.getDisplayMetrics().density);
		space.setLayoutParams(p);
		TextView title = view.findViewById(R.id.boreal_title);
		float blur = 6 * res.getDisplayMetrics().density;
		title.setShadowLayer(blur, 0, blur / 6, BorealTiles.isDark(view.getContext()) ?
				0xA0000000 : 0xE0FFFFFF);
		image.setVisibility(View.VISIBLE);
		if ((picture != null) && (pictureId == id)) {
			image.setImageBitmap(picture);
			return;
		}
		Resources files = view.getContext().getApplicationContext().getResources();
		// Reads and decodes a file, so not on the main thread.
		App.get().execute(() -> BitmapFactory.decodeResource(files, id)).main().onSuccess(b -> {
			if (b == null) return;
			picture = b;
			pictureId = id;
			image.setImageBitmap(b);
		});
	}

	/** The area behind the clock continues the picture, and is the page's colour everywhere else. */
	static void showTop(View view, MainActivityDelegate activity, boolean shown) {
		Context ctx = view.getContext();
		if (!(activity.getAppActivity() instanceof Activity a) || a.isDestroyed() ||
				activity.getRuntimeHostMode().usesAutomotivePresentation()) return;
		int page = MediaHubStyle.color(ctx, androidx.appcompat.R.attr.colorPrimary, 0);
		int color = (shown && (id(view, activity) != 0)) ?
				MediaHubStyle.color(ctx, R.attr.borealTop, page) : page;
		View root = a.findViewById(R.id.main_activity);
		// Android 15 draws below the bars, older versions have a bar with a colour of its own.
		if (root != null) root.setBackgroundColor(color);
		Window window = a.getWindow();
		if (window != null) window.setStatusBarColor(color);
	}
}
