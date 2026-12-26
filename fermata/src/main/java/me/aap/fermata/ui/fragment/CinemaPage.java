package me.aap.fermata.ui.fragment;

import android.graphics.Bitmap;

import androidx.annotation.Nullable;

import java.util.List;
import java.util.function.Consumer;

/** A page that can name its videos, so that the car list can offer them over a playing one. */
public interface CinemaPage {
	record Video(String id, String title) {
	}

	/** Main thread; the list may be empty. {@code pictureArrived} runs for each later thumbnail. */
	void loadCinemaVideos(Consumer<List<Video>> result, Consumer<String> pictureArrived);

	@Nullable
	Bitmap cinemaPicture(String id);

	void openCinemaVideo(String id);

	/** Leaves the full screen video for the page itself. */
	void browseCinemaPage();
}
