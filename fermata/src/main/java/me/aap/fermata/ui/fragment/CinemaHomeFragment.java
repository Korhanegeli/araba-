package me.aap.fermata.ui.fragment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import me.aap.fermata.R;

/** The car's home: the moving road. The keys and the lists belong to {@link CinemaOverlay}. */
public final class CinemaHomeFragment extends MainActivityFragment {
	@Override
	public int getFragmentId() {
		return R.id.dashboard_fragment;
	}

	@Override
	public CharSequence getTitle() {
		return getResources().getString(R.string.app_name);
	}

	@Nullable
	@Override
	public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
			@Nullable Bundle savedInstanceState) {
		View view = inflater.inflate(R.layout.cinema_home, container, false);
		// Android Auto may keep a round button of its own in this corner.
		View brand = view.findViewById(R.id.cinema_brand);
		brand.setPaddingRelative(brand.getPaddingStart(), brand.getPaddingTop(), brand.getPaddingEnd() +
				getActivityDelegate().getAppActivity().getCarHostEndInset(), brand.getPaddingBottom());
		view.post(this::showRoad);
		return view;
	}

	@Override
	public void onHiddenChanged(boolean hidden) {
		super.onHiddenChanged(hidden);
		if (!hidden) showRoad();
	}

	/** Takes the road back from the driving cover; the still picture stays behind it. */
	private void showRoad() {
		if (isHidden() || !(getView() instanceof ViewGroup view)) return;
		CinemaOverlay cinema = getActivityDelegate().getCinema();
		if (cinema == null) return;
		View brand = view.findViewById(R.id.cinema_brand);
		cinema.road().moveTo(view, view.indexOfChild(brand), () -> brand.setVisibility(View.GONE));
	}
}
