package me.aap.fermata.ui.fragment;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.TextUtils;
import android.util.LruCache;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import me.aap.fermata.R;
import me.aap.fermata.addon.AddonInfo;
import me.aap.fermata.addon.AddonManager;
import me.aap.fermata.addon.AddonState;
import me.aap.fermata.addon.FermataAddon;
import me.aap.fermata.addon.MediaLibAddon;
import me.aap.fermata.media.lib.DefaultMediaLib;
import me.aap.fermata.media.lib.BrowsableItemBase;
import me.aap.fermata.media.lib.MediaLib.BrowsableItem;
import me.aap.fermata.media.lib.MediaLib.Favorites;
import me.aap.fermata.media.lib.MediaLib.Item;
import me.aap.fermata.media.lib.MediaLib.PlayableItem;
import me.aap.fermata.ui.activity.MainActivityDelegate;
import me.aap.fermata.ui.fragment.CinemaPolicy.Source;
import me.aap.fermata.vfs.m3u.M3uFile;
import me.aap.utils.app.App;
import me.aap.utils.async.FutureSupplier;
import me.aap.utils.vfs.VirtualResource;

/**
 * The list that floats over the picture: the channels, or the videos of the open YouTube page. It only chooses; playing and hiding belong to {@link CinemaOverlay}.
 */
final class CinemaMenu extends LinearLayout {
	interface Host {
		void onItemChosen(PlayableItem item);

		void onVideoChosen(CinemaPage page, String id);

		void onPageChosen(CinemaPage page);
	}

	private static final String PREFS = "boreal_cinema";
	private final MainActivityDelegate activity;
	private final Host host;
	private final int accent;
	private final TextView title;
	private final ImageView up;
	private final View header;
	private final RecyclerView list;
	private final TextView note;
	private final ProgressBar progress;
	private final List<Row> rows = new ArrayList<>();
	private final Rows adapter = new Rows();
	private final LruCache<String, Bitmap> logos = new LruCache<>(80);
	@Nullable private Source source;
	@Nullable private BrowsableItem root;
	@Nullable private BrowsableItem folder;
	@Nullable private CinemaPage page;
	/** Grows with every load; answers of older loads are dropped. */
	private int request;

	CinemaMenu(MainActivityDelegate activity, Context ctx, int accent, Host host) {
		super(ctx);
		this.activity = activity;
		this.host = host;
		this.accent = accent;
		setId(R.id.cinema_menu);
		setOrientation(VERTICAL);
		setPadding(dp(10), dp(8), dp(10), dp(10));
		setBackground(panel(ctx, 24));
		setClickable(true);

		LinearLayout head = new LinearLayout(ctx);
		head.setGravity(Gravity.CENTER_VERTICAL);
		head.setPadding(dp(10), 0, dp(10), 0);
		up = new ImageView(ctx);
		up.setImageResource(R.drawable.boreal_ic_chevron);
		up.setImageTintList(ColorStateList.valueOf(0xFFFFFFFF));
		up.setRotation(180);
		head.addView(up, new LayoutParams(dp(24), dp(24)));
		title = text(ctx, 20, Typeface.BOLD);
		title.setId(R.id.cinema_menu_title);
		title.setPadding(dp(8), 0, 0, 0);
		head.addView(title, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1F));
		head.setBackground(rowBackground(false));
		head.setOnClickListener(v -> goUp());
		header = head;
		addView(head, new LayoutParams(LayoutParams.MATCH_PARENT, dp(52)));

		list = new RecyclerView(ctx);
		list.setId(R.id.cinema_menu_list);
		list.setLayoutManager(new LinearLayoutManager(ctx));
		list.setAdapter(adapter);
		list.setItemAnimator(null);
		list.setVerticalScrollBarEnabled(false);
		addView(list, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1F));

		note = text(ctx, 18, Typeface.NORMAL);
		note.setMaxLines(6);
		note.setPadding(dp(16), dp(16), dp(16), dp(16));
		note.setOnClickListener(v -> reload());
		addView(note, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
		progress = new ProgressBar(ctx);
		progress.setIndeterminateTintList(ColorStateList.valueOf(accent));
		LayoutParams p = new LayoutParams(dp(44), dp(44));
		p.gravity = Gravity.CENTER_HORIZONTAL;
		p.topMargin = dp(20);
		addView(progress, p);
		show(null, false);
	}

	@Nullable
	Source source() {
		return source;
	}

	/** The channels, starting in the group used last. */
	void showChannels() {
		if ((source == Source.TV) && (folder != null) && (note.getVisibility() != VISIBLE)) {
			refreshPlaying();
			scrollToPlaying();
			return;
		}
		source = Source.TV;
		page = null;
		root = folder = null;
		rows.clear();
		adapter.notifyDataSetChanged();
		header(false);
		int id = ++request;
		show(null, true);
		loadTv(id);
	}

	/** The other videos of the YouTube page, over the one that plays. */
	void showPage(CinemaPage p) {
		source = Source.YOUTUBE;
		page = p;
		root = folder = null;
		rows.clear();
		rows.add(new Row(activity.getContext().getString(R.string.cinema_browse_youtube), null, null));
		adapter.notifyDataSetChanged();
		header(false);
		int id = ++request;
		show(null, true);
		p.loadCinemaVideos(videos -> {
			if (id != request) return;
			for (CinemaPage.Video v : videos) rows.add(new Row(v.title(), null, v.id()));
			adapter.notifyDataSetChanged();
			show(null, false);
		}, video -> {
			if (id != request) return;
			for (int i = 0; i < rows.size(); i++) {
				if (video.equals(rows.get(i).video)) adapter.notifyItemChanged(i);
			}
		});
	}

	/** Forgets the list, so that the next opening loads it again. */
	void clear() {
		request++;
		source = null;
		page = null;
		root = folder = null;
		rows.clear();
		adapter.notifyDataSetChanged();
	}

	void refreshPlaying() {
		adapter.notifyItemRangeChanged(0, rows.size());
	}

	private void reload() {
		CinemaPage p = page;
		clear();
		if (p != null) showPage(p);
		else showChannels();
	}

	private void loadTv(int id) {
		AddonManager mgr = AddonManager.get();
		AddonInfo info = mgr.getAddonInfo(R.id.tv_fragment);
		if ((info == null) || (mgr.getAddonState(info) == AddonState.DISABLED)) {
			show(R.string.cinema_empty_tv, false);
			return;
		}
		FutureSupplier<FermataAddon> addon = mgr.getOrInstallAddon(info.className);
		addon.main().onCompletion((a, err) -> {
			if (id != request) return;
			Item item = (a instanceof MediaLibAddon tv) ?
					tv.getRootItem((DefaultMediaLib) activity.getLib()) : null;
			if (item instanceof BrowsableItem b) openLast(id, b);
			else show(R.string.cinema_failed, false);
		});
	}

	private void openLast(int id, BrowsableItem top) {
		root = top;
		String last = prefs().getString(source.name(), null);
		if (last == null) {
			open(id, top, true);
			return;
		}
		activity.getLib().getItem(last).main().onCompletion((item, err) -> {
			if (id != request) return;
			boolean usable = (item instanceof BrowsableItem) && !(item instanceof PlayableItem) &&
					top.getRoot().equals(((BrowsableItem) item).getRoot()) && !isDefaultRadioSource(item);
			open(id, usable ? (BrowsableItem) item : top, !usable);
		});
	}

	/** @param descend walk down to the first channels, so that nothing has to be opened by hand */
	private void open(int id, BrowsableItem f, boolean descend) {
		show(null, true);
		FutureSupplier<List<Item>> children = f.getChildren();
		children.main().onCompletion((items, err) -> {
			if (id != request) return;
			if ((err != null) || (items == null)) {
				show(R.string.cinema_failed, false);
				return;
			}
			List<Item> usable = new ArrayList<>(items.size());
			for (Item i : items) {
				if (isUsable(i) && ((f != root) || !isDefaultRadioSource(i))) usable.add(i);
			}
			if (descend && !usable.isEmpty() && isFolder(usable.get(0))) {
				open(id, (BrowsableItem) usable.get(0), true);
				return;
			}
			bind(id, f, usable);
		});
	}

	private void bind(int id, BrowsableItem f, List<Item> items) {
		folder = f;
		rows.clear();
		for (Item i : items) rows.add(new Row(i.getName(), i, null));
		adapter.notifyDataSetChanged();
		header(f != root);
		if (items.isEmpty()) {
			// The lists come from the internet, so nothing at all means that they did not load. The
			// folder would keep that result: drop it, so that the next touch really tries again.
			if ((f == root) && (f instanceof BrowsableItemBase b)) b.invalidateChildrenCache();
			show((f == root) ? R.string.cinema_failed : R.string.cinema_empty_tv, false);
		} else {
			show(null, false);
			if (!(f instanceof Favorites) && !isDefaultRadioSource(f)) {
				prefs().edit().putString(source.name(), f.getId()).apply();
			}
		}
		if (!(f instanceof Favorites)) addFavorites(id);
		else scrollToPlaying();
	}

	/** Favourite channels are one touch away from every channel list. */
	private void addFavorites(int id) {
		Favorites favorites = activity.getLib().getFavorites();
		FutureSupplier<List<Item>> children = favorites.getChildren();
		children.main().onCompletion((items, err) -> {
			if (id != request) return;
			boolean any = false;
			if (items != null) {
				for (Item i : items) any |= (i instanceof PlayableItem p) && p.isVideo();
			}
			if (any && (rows.isEmpty() || (rows.get(0).item != favorites))) {
				rows.add(0, new Row(activity.getContext().getString(R.string.favorites), favorites, null));
				adapter.notifyItemInserted(0);
				show(null, false);
				list.scrollToPosition(0);
			}
			scrollToPlaying();
		});
	}

	private void goUp() {
		BrowsableItem f = folder;
		if ((f == null) || (f == root) || (root == null)) return;
		BrowsableItem parent = (f instanceof Favorites) ? root : f.getParent();
		open(++request, (parent == null) ? root : parent, false);
	}

	private static boolean isUsable(Item i) {
		return (i instanceof PlayableItem) || (i instanceof BrowsableItem);
	}

	private static boolean isDefaultRadioSource(@Nullable Item item) {
		if (item == null) return false;
		VirtualResource resource = item.getResource();
		if (resource == null) return false;
		String url = (resource instanceof M3uFile m3u) ? m3u.getUrl() : resource.getRid().toString();
		return CinemaPolicy.isDefaultRadioUrl(url);
	}

	private static boolean isFolder(Item i) {
		return (i instanceof BrowsableItem) && !(i instanceof PlayableItem);
	}

	private void scrollToPlaying() {
		PlayableItem current = activity.getCurrentPlayable();
		if (current == null) return;
		for (int i = 0; i < rows.size(); i++) {
			if ((rows.get(i).item instanceof PlayableItem p) &&
					DashboardPlayableNavigator.isSamePlayable(p, current)) {
				if (list.getLayoutManager() instanceof LinearLayoutManager lm) {
					lm.scrollToPositionWithOffset(i, dp(64));
				}
				return;
			}
		}
	}

	private void header(boolean canGoUp) {
		up.setVisibility(canGoUp ? VISIBLE : GONE);
		header.setClickable(canGoUp);
		header.setFocusable(canGoUp);
		header.setContentDescription(canGoUp ?
				activity.getContext().getString(R.string.cinema_back) : null);
		if ((folder != null) && canGoUp) {
			title.setText((folder instanceof Favorites) ?
					activity.getContext().getString(R.string.favorites) : folder.getName());
		} else {
			title.setText((source == Source.YOUTUBE) ? R.string.cinema_page_videos :
					R.string.cinema_channels);
		}
	}

	private void show(@Nullable Integer message, boolean loading) {
		note.setVisibility(message == null ? GONE : VISIBLE);
		list.setVisibility(message == null ? VISIBLE : GONE);
		if (message != null) note.setText(message);
		progress.setVisibility(loading ? VISIBLE : GONE);
	}

	private void choose(Row row) {
		if (page != null) {
			if (row.video == null) host.onPageChosen(page);
			else host.onVideoChosen(page, row.video);
		} else if (row.item instanceof PlayableItem p) {
			host.onItemChosen(p);
		} else if (row.item instanceof BrowsableItem b) {
			open(++request, b, false);
		}
	}

	private SharedPreferences prefs() {
		return activity.getContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
	}

	static GradientDrawable panel(Context ctx, int radius) {
		GradientDrawable d = new GradientDrawable();
		d.setColor(0xF00A1712);
		d.setCornerRadius(radius * ctx.getResources().getDisplayMetrics().density);
		d.setStroke(Math.max(1, Math.round(ctx.getResources().getDisplayMetrics().density)), 0x26FFFFFF);
		return d;
	}

	private Drawable rowBackground(boolean selected) {
		return keyBackground(getContext(), selected ? accent : 0, 16);
	}

	/** A quiet key with a gold ring for focus. */
	static Drawable keyBackground(Context ctx, int fill, int radius) {
		float density = ctx.getResources().getDisplayMetrics().density;
		StateListDrawable states = new StateListDrawable();
		GradientDrawable focused = new GradientDrawable();
		focused.setColor(fill);
		focused.setCornerRadius(radius * density);
		focused.setStroke(Math.round(3 * density), BorealTiles.GOLD);
		GradientDrawable normal = new GradientDrawable();
		normal.setColor(fill);
		normal.setCornerRadius(radius * density);
		states.addState(new int[]{android.R.attr.state_focused}, focused);
		states.addState(new int[0], normal);
		GradientDrawable mask = new GradientDrawable();
		mask.setColor(0xFFFFFFFF);
		mask.setCornerRadius(radius * density);
		return new RippleDrawable(ColorStateList.valueOf(0x40FFFFFF), states, mask);
	}

	static TextView text(Context ctx, int size, int style) {
		TextView view = new TextView(ctx);
		view.setTextColor(0xFFF4F8F6);
		view.setTextSize(size);
		view.setTypeface(Typeface.create("sans-serif-medium", style));
		view.setMaxLines(1);
		view.setEllipsize(TextUtils.TruncateAt.END);
		return view;
	}

	private int dp(int value) {
		return Math.round(value * getResources().getDisplayMetrics().density);
	}

	private static final class Row {
		final CharSequence title;
		@Nullable final Item item;
		@Nullable final String video;

		Row(CharSequence title, @Nullable Item item, @Nullable String video) {
			this.title = title;
			this.item = item;
			this.video = video;
		}
	}

	private final class Rows extends RecyclerView.Adapter<Holder> {
		@NonNull
		@Override
		public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
			return new Holder(new LinearLayout(parent.getContext()));
		}

		@Override
		public void onBindViewHolder(@NonNull Holder h, int position) {
			h.bind(rows.get(position));
		}

		@Override
		public void onViewRecycled(@NonNull Holder h) {
			h.row = null;
			h.art.setImageDrawable(null);
		}

		@Override
		public int getItemCount() {
			return rows.size();
		}
	}

	private final class Holder extends RecyclerView.ViewHolder {
		final ImageView art;
		final TextView name;
		final TextView detail;
		@Nullable Row row;

		Holder(LinearLayout view) {
			super(view);
			Context ctx = view.getContext();
			view.setGravity(Gravity.CENTER_VERTICAL);
			view.setPadding(dp(10), 0, dp(14), 0);
			view.setFocusable(true);
			RecyclerView.LayoutParams p =
					new RecyclerView.LayoutParams(RecyclerView.LayoutParams.MATCH_PARENT, dp(64));
			p.bottomMargin = dp(2);
			view.setLayoutParams(p);
			art = new ImageView(ctx);
			art.setOutlineProvider(new ViewOutlineProvider() {
				@Override
				public void getOutline(View v, Outline outline) {
					outline.setRoundRect(0, 0, v.getWidth(), v.getHeight(), dp(8));
				}
			});
			art.setClipToOutline(true);
			view.addView(art, new LinearLayout.LayoutParams(dp(56), dp(44)));
			LinearLayout texts = new LinearLayout(ctx);
			texts.setOrientation(VERTICAL);
			texts.setPadding(dp(12), 0, 0, 0);
			name = text(ctx, 19, Typeface.NORMAL);
			detail = text(ctx, 14, Typeface.NORMAL);
			texts.addView(name);
			texts.addView(detail);
			view.addView(texts, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1F));
			view.setOnClickListener(v -> {
				if (row != null) choose(row);
			});
		}

		void bind(Row r) {
			row = r;
			PlayableItem current = activity.getCurrentPlayable();
			boolean playing = (r.item instanceof PlayableItem p) && (current != null) &&
					DashboardPlayableNavigator.isSamePlayable(p, current);
			int color = playing ? CinemaPolicy.textOn(accent) : 0xFFF4F8F6;
			itemView.setBackground(rowBackground(playing));
			name.setText(r.title);
			name.setTextColor(color);
			detail.setTextColor((color & 0xFFFFFF) | 0xD0000000);
			detail(playing ? activity.getContext().getString(R.string.cinema_playing) : null);
			art.setImageTintList(ColorStateList.valueOf(color));
			art.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
			art.setPadding(0, 0, 0, 0);
			art.setBackgroundColor(0);
			if (r.item == null) {
				Bitmap b = ((page == null) || (r.video == null)) ? null : page.cinemaPicture(r.video);
				if (b != null) picture(b, true);
				else art.setImageResource((r.video == null) ? R.drawable.search : R.drawable.boreal_ic_youtube);
				return;
			}
			art.setImageResource((r.item instanceof Favorites) ? R.drawable.boreal_ic_star :
					isFolder(r.item) ? R.drawable.boreal_ic_folder : R.drawable.boreal_ic_tv);
			if (r.item instanceof Favorites) return;
			r.item.getMediaDescription().main().onSuccess(d -> {
				if (row != r) return;
				if (!TextUtils.isEmpty(d.getTitle())) name.setText(d.getTitle());
				if (!playing && !isFolder(r.item)) detail(d.getSubtitle());
				if (d.getIconBitmap() != null) picture(d.getIconBitmap(), false);
				else if (d.getIconUri() != null) logo(r, r.item, d.getIconUri().toString());
			});
		}

		private void logo(Row r, Item item, String uri) {
			Bitmap known = logos.get(uri);
			if (known != null) {
				picture(known, false);
				return;
			}
			// Reads and decodes a file, so not on the main thread.
			App.get().execute(() -> item.getLib().getBitmap(uri, true, true)).then(f -> f).main()
					.onSuccess(b -> {
						if (b == null) return;
						logos.put(uri, b);
						if (row == r) picture(b, false);
					});
		}

		private void detail(@Nullable CharSequence value) {
			detail.setVisibility(TextUtils.isEmpty(value) ? GONE : VISIBLE);
			detail.setText(value);
		}

		private void picture(Bitmap b, boolean fill) {
			art.setImageTintList(null);
			art.setScaleType(fill ? ImageView.ScaleType.CENTER_CROP : ImageView.ScaleType.FIT_CENTER);
			// The station logos are drawn for dark backgrounds.
			int pad = fill ? 0 : dp(5);
			art.setPadding(pad, pad, pad, pad);
			art.setBackgroundColor(fill ? 0 : 0xFF263830);
			art.setImageBitmap(b);
		}
	}
}
