package me.aap.fermata.ui.fragment;

import android.content.Context;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.RelativeSizeSpan;

import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;

import me.aap.utils.pref.PreferenceStore;

final class DashboardModelBuilder {
	private static final float AUTOMOTIVE_ADDON_TITLE_SCALE = 1.15F;
	private final Context ctx;
	private final PreferenceStore store;
	private final boolean automotive;
	private final boolean smartTopVisible;

	DashboardModelBuilder(Context ctx, PreferenceStore store, boolean automotive) {
		this.ctx = ctx;
		this.store = store;
		this.automotive = automotive;
		smartTopVisible = shouldShowSmartTop(automotive);
	}

	/**
	 * The home is TV, radio, YouTube, Netflix, Prime Video, TV+ and beIN CONNECT, nothing else
	 * (owner's decision, 26 and 28 Dec 2026).
	 * The other tiles and shelves stay in the code but are not listed here, see CLAUDE.md.
	 */
	void rebuild(List<DashboardCard> cards, @Nullable DashboardCard smartTopCard) {
		cards.clear();
		DashboardCard radio = null;
		for (DashboardItems.Item item : DashboardItems.getDashboardItems(ctx, store)) {
			if (!isLeading(item)) continue;
			DashboardCard card = DashboardCard.item(item);
			if (automotive) card = card.withTitle(emphasizeAddonTitle(card.title));
			AddonUiMetadata.Role role = AddonUiMetadata.role(item.addonInfo);
			if (role == AddonUiMetadata.Role.TV) cards.add(0, card);
			else if (role == AddonUiMetadata.Role.YOUTUBE) cards.add(card);
			else radio = card;
		}
		if (radio != null) cards.add(Math.min(1, cards.size()), radio);
		for (HomeLaunchers.Launcher launcher : HomeLaunchers.services(ctx).subList(0, 4)) {
			cards.add(DashboardCard.launcher(launcher));
		}
		if (smartTopVisible && (smartTopCard != null)) cards.add(smartTopCard);
	}

	private static boolean isLeading(DashboardItems.Item item) {
		if (item.addonInfo == null) return false;
		AddonUiMetadata.Role role = AddonUiMetadata.role(item.addonInfo);
		return (role == AddonUiMetadata.Role.TV) || (role == AddonUiMetadata.Role.RADIO) ||
				(role == AddonUiMetadata.Role.YOUTUBE);
	}

	List<DashboardItems.Item> getDashboardItems(List<DashboardCard> cards) {
		List<DashboardItems.Item> items = new ArrayList<>(cards.size());
		for (DashboardCard card : cards) {
			if (card.item != null) items.add(card.item);
		}
		return items;
	}

	static boolean shouldShowSmartTop(boolean automotive) {
		return automotive;
	}

	static float addonTitleScale(boolean automotive, boolean addon) {
		return automotive && addon ? AUTOMOTIVE_ADDON_TITLE_SCALE : 1F;
	}

	private static CharSequence emphasizeAddonTitle(CharSequence title) {
		SpannableString text = new SpannableString(title);
		text.setSpan(new RelativeSizeSpan(AUTOMOTIVE_ADDON_TITLE_SCALE), 0, text.length(),
				Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
		return text;
	}
}
