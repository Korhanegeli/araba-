package me.aap.fermata.ui.road;

import android.content.Context;
import android.graphics.Matrix;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;

import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatImageView;

import me.aap.fermata.R;

/** The still picture of the road. On a wide, low screen it loses sky, not the wheels of the car. */
public final class RoadStill extends AppCompatImageView {
	/** This part of what does not fit is cut off at the bottom, the rest at the top. */
	private static final float BOTTOM = .08F;

	public RoadStill(Context ctx) {
		this(ctx, null);
	}

	public RoadStill(Context ctx, @Nullable AttributeSet attrs) {
		super(ctx, attrs);
		setScaleType(ScaleType.MATRIX);
		setImageResource(R.drawable.cinema_backdrop);
		setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
	}

	@Override
	protected boolean setFrame(int l, int t, int r, int b) {
		boolean changed = super.setFrame(l, t, r, b);
		Drawable d = getDrawable();
		if ((d == null) || (d.getIntrinsicWidth() <= 0) || (r <= l) || (b <= t)) return changed;
		float w = d.getIntrinsicWidth();
		float h = d.getIntrinsicHeight();
		float k = Math.max((r - l) / w, (b - t) / h);
		Matrix m = new Matrix();
		m.setScale(k, k);
		m.postTranslate((r - l - w * k) / 2, (b - t - h * k) * (1 - BOTTOM));
		setImageMatrix(m);
		return changed;
	}
}
