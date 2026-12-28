package me.aap.fermata.ui.fragment;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import me.aap.fermata.R;
import me.aap.fermata.media.sound.PageMusic;
import me.aap.fermata.media.sound.PageMusic.Shelf;
import me.aap.fermata.media.sound.PageMusic.Tile;
import me.aap.fermata.ui.activity.BorealTheme;

/**
 * YouTube Music on the car screen, the owner's own drawing of 28 Dec 2026: large covers in one row,
 * what he hears again and again first, and the song that plays along the bottom. The official page
 * goes on working under it; this only shows its lists and presses what was chosen.
 */
@SuppressLint("ViewConstructor")
final class CinemaMusic extends FrameLayout implements PageMusic.TileScreen {
	interface Host {
		/** Something was chosen: the road may come soon. */
		void onTileChosen();

		/** The site itself is wanted, to sign in. */
		void onSiteWanted();

		void onMusicBack();
	}

	private static final int HEAD = 60;
	private static final int BAR = 76;
	private static final int WORDS = 54;
	private static final long HOLD = 20_000L;
	private static final long NO_ANSWER = 20_000L;
	private final Host host;
	private final int side;
	private final Map<Shelf, TextView> tabs = new EnumMap<>(Shelf.class);
	private final LinearLayout head;
	private final RecyclerView row;
	private final Tiles adapter = new Tiles();
	private final TextView note;
	private final ProgressBar progress;
	private final LinearLayout bar;
	private final ImageView nowCover;
	private final TextView nowTitle;
	private final TextView nowBy;
	private final ImageView play;
	private int accent;
	private int cover;
	private Shelf shelf = Shelf.AGAIN;
	private List<Tile> tiles = List.of();
	/** The owner chose the list himself, so an empty one stays open. */
	private boolean chosen;
	private boolean asked;
	private boolean siteOnTouch;
	/** A spoken song is looked for on the page: the lists would lead the page away from it. */
	private long holdUntil;
	private final Runnable endHold = () -> {
		holdUntil = 0;
		if ((getVisibility() == VISIBLE) && !asked) load(shelf);
	};
	private String coverOf = "";

	/** @param side room at the left for the microphone and the back key */
	CinemaMusic(Context ctx, Context words, int accent, int side, Host host) {
		super(ctx);
		this.host = host;
		this.accent = accent;
		this.side = side;
		setId(R.id.cinema_music);
		setClickable(true);

		ImageView back = key(ctx, R.drawable.boreal_ic_chevron, words.getString(R.string.cinema_back), 13, host::onMusicBack);
		back.setId(R.id.cinema_music_back);
		back.setRotation(180);
		back.setBackground(CinemaMenu.keyBackground(ctx, 0x1FFFFFFF, 26));
		LayoutParams k = new LayoutParams(dp(52), dp(52), Gravity.TOP | Gravity.START);
		k.setMargins((side - dp(52)) / 2, dp(6), 0, 0);
		addView(back, k);

		head = new LinearLayout(ctx);
		head.setGravity(Gravity.CENTER_VERTICAL);
		tab(Shelf.AGAIN, words.getString(R.string.music_again));
		tab(Shelf.YOU, words.getString(R.string.music_you));
		tab(Shelf.LISTS, words.getString(R.string.music_lists));
		tab(Shelf.NEXT, words.getString(R.string.music_next));
		LayoutParams h = new LayoutParams(LayoutParams.WRAP_CONTENT, dp(HEAD), Gravity.TOP | Gravity.START);
		h.leftMargin = side;
		addView(head, h);

		row = new RecyclerView(ctx);
		row.setId(R.id.cinema_music_row);
		row.setLayoutManager(new LinearLayoutManager(ctx, LinearLayoutManager.HORIZONTAL, false));
		row.setAdapter(adapter);
		row.setItemAnimator(null);
		row.setClipToPadding(false);
		row.setPadding(0, 0, dp(16), 0);
		row.setHorizontalScrollBarEnabled(false);
		LayoutParams r = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT);
		r.setMargins(side, dp(HEAD + 4), 0, dp(BAR + 14));
		addView(row, r);

		note = CinemaMenu.text(ctx, 19, Typeface.NORMAL);
		note.setMaxLines(4);
		note.setGravity(Gravity.CENTER);
		note.setPadding(dp(24), dp(14), dp(24), dp(14));
		note.setBackground(CinemaMenu.keyBackground(ctx, 0x1FFFFFFF, 20));
		note.setVisibility(GONE);
		note.setOnClickListener(v -> {
			if (siteOnTouch) host.onSiteWanted();
			else load(shelf);
		});
		LayoutParams n = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER);
		n.setMargins(side, 0, dp(16), dp(14));
		addView(note, n);
		progress = new ProgressBar(ctx);
		LayoutParams p = new LayoutParams(dp(56), dp(56), Gravity.CENTER);
		p.setMargins(side, 0, 0, dp(14));
		addView(progress, p);

		bar = new LinearLayout(ctx);
		bar.setGravity(Gravity.CENTER_VERTICAL);
		bar.setPadding(dp(10), 0, dp(10), 0);
		bar.setBackground(CinemaMenu.keyBackground(ctx, 0x17FFFFFF, 20));
		nowCover = new ImageView(ctx);
		nowCover.setScaleType(ImageView.ScaleType.CENTER_CROP);
		round(nowCover, 10);
		bar.addView(nowCover, new LinearLayout.LayoutParams(dp(54), dp(54)));
		LinearLayout texts = new LinearLayout(ctx);
		texts.setOrientation(LinearLayout.VERTICAL);
		texts.setPadding(dp(14), 0, dp(10), 0);
		nowTitle = CinemaMenu.text(ctx, 20, Typeface.BOLD);
		nowBy = CinemaMenu.text(ctx, 15, Typeface.NORMAL);
		nowBy.setTextColor(0xFFB9CDC4);
		texts.addView(nowTitle);
		texts.addView(nowBy);
		bar.addView(texts, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1F));
		bar.addView(key(ctx, R.drawable.prev, words.getString(R.string.prev), 11, PageMusic::previous), size(56));
		play = key(ctx, R.drawable.play, words.getString(R.string.play), 14, () -> {
			if (PageMusic.isPlaying()) PageMusic.pause();
			else PageMusic.play();
		});
		play.setImageTintList(ColorStateList.valueOf(0xFF07130E));
		play.setBackground(CinemaMenu.keyBackground(ctx, 0xFFF4F8F6, 30));
		bar.addView(play, size(60));
		bar.addView(key(ctx, R.drawable.next, words.getString(R.string.next), 11, PageMusic::next), size(56));
		LayoutParams b = new LayoutParams(LayoutParams.MATCH_PARENT, dp(BAR), Gravity.BOTTOM);
		b.setMargins(side, 0, dp(16), dp(8));
		addView(bar, b);
		setAccent(accent);
	}

	private LinearLayout.LayoutParams size(int dp) {
		LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(dp), dp(dp));
		p.setMarginStart(dp(10));
		return p;
	}

	private ImageView key(Context ctx, int icon, CharSequence label, int pad, Runnable action) {
		ImageView v = new ImageView(ctx);
		v.setImageResource(icon);
		v.setImageTintList(ColorStateList.valueOf(0xFFF4F8F6));
		v.setBackground(CinemaMenu.keyBackground(ctx, 0, 28));
		v.setPadding(dp(pad), dp(pad), dp(pad), dp(pad));
		v.setFocusable(true);
		v.setContentDescription(label);
		v.setOnClickListener(x -> action.run());
		return v;
	}

	private void tab(Shelf s, CharSequence label) {
		TextView t = CinemaMenu.text(getContext(), 18, Typeface.NORMAL);
		t.setText(label);
		t.setGravity(Gravity.CENTER);
		t.setPadding(dp(18), 0, dp(18), 0);
		t.setFocusable(true);
		t.setOnClickListener(v -> {
			chosen = true;
			load(s);
		});
		LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, dp(46));
		p.setMarginEnd(dp(8));
		head.addView(t, p);
		tabs.put(s, t);
	}

	void setAccent(int accent) {
		this.accent = accent;
		int panel = BorealTheme.current(true).carPanel;
		GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
				new int[]{panel | 0xFF000000, 0xFF050F0C});
		setBackground(d);
		progress.setIndeterminateTintList(ColorStateList.valueOf(accent));
		paintTabs();
		adapter.notifyDataSetChanged();
	}

	private void paintTabs() {
		for (Map.Entry<Shelf, TextView> e : tabs.entrySet()) {
			boolean on = e.getKey() == shelf;
			TextView t = e.getValue();
			t.setSelected(on);
			t.setTextColor(on ? CinemaPolicy.textOn(accent) : 0xFFF4F8F6);
			t.setBackground(CinemaMenu.keyBackground(getContext(), on ? accent : 0x17FFFFFF, 23));
			t.setPadding(dp(18), 0, dp(18), 0);
		}
	}

	/** Comes to the screen, or goes. */
	void show(boolean on) {
		int wanted = on ? VISIBLE : GONE;
		if (getVisibility() == wanted) return;
		setVisibility(wanted);
		removeCallbacks(giveUp);
		if (!on) return;
		if (!PageMusic.isOpen()) postDelayed(giveUp, NO_ANSWER);
		refreshSong();
		// The next songs change by themselves, the other lists only with the page.
		if (!asked || (shelf == Shelf.NEXT)) load(shelf);
	}

	/** Another visit of the site starts with what is heard again and again. */
	void reset() {
		shelf = Shelf.AGAIN;
		chosen = asked = false;
		tiles = List.of();
		paintTabs();
		adapter.notifyDataSetChanged();
	}

	/** The page can not be read on this phone, or it is not there: its own face is better than a wheel. */
	private final Runnable giveUp = this::giveUp;

	private void giveUp() {
		if (!PageMusic.isOpen() && (getVisibility() == VISIBLE)) host.onSiteWanted();
	}

	void hold() {
		reset();
		holdUntil = SystemClock.elapsedRealtime() + HOLD;
		removeCallbacks(endHold);
		postDelayed(endHold, HOLD);
	}

	private void load(Shelf s) {
		if (s != shelf) {
			tiles = List.of();
			adapter.notifyDataSetChanged();
		}
		shelf = s;
		paintTabs();
		note.setVisibility(GONE);
		progress.setVisibility(tiles.isEmpty() ? VISIBLE : GONE);
		if (!PageMusic.isOpen() || (holdUntil != 0)) return;
		asked = true;
		PageMusic.loadTiles(s);
	}

	@Override
	public void onPageOpened() {
		// A new document knows none of the old tiles.
		asked = false;
		tiles = List.of();
		adapter.notifyDataSetChanged();
		if (getVisibility() == VISIBLE) load(shelf);
	}

	@Override
	public void onTiles(@NonNull Shelf s, @NonNull List<Tile> list, boolean signedIn) {
		if (s != shelf) return;
		if (list.isEmpty() && (s == Shelf.AGAIN) && signedIn && !chosen) {
			load(Shelf.YOU);
			return;
		}
		boolean first = tiles.isEmpty();
		tiles = list;
		adapter.notifyDataSetChanged();
		progress.setVisibility(GONE);
		boolean own = (s == Shelf.AGAIN) || (s == Shelf.LISTS);
		siteOnTouch = list.isEmpty() && own && !signedIn;
		note.setText(siteOnTouch ? R.string.music_sign_in :
				(s == Shelf.NEXT) ? R.string.music_nothing_next : R.string.music_empty);
		note.setVisibility(list.isEmpty() ? VISIBLE : GONE);
		if (s == Shelf.NEXT) {
			for (int i = 0; first && (i < list.size()); i++) if (list.get(i).on()) row.scrollToPosition(i);
		} else if (first) {
			row.scrollToPosition(0);
		}
	}

	@Override
	public void onPicture(@NonNull String key) {
		for (int i = 0; i < tiles.size(); i++) if (key.equals(tiles.get(i).picture())) adapter.notifyItemChanged(i);
	}

	/** The line along the bottom. */
	void refreshSong() {
		if ((holdUntil != 0) && PageMusic.isPlaying()) {
			removeCallbacks(endHold);
			endHold.run();
		}
		PageMusic.Song s = PageMusic.song();
		int wanted = (s == null) ? INVISIBLE : VISIBLE;
		if (bar.getVisibility() != wanted) bar.setVisibility(wanted);
		if (s == null) return;
		if (!s.title().contentEquals(nowTitle.getText())) nowTitle.setText(s.title());
		if (!s.by().contentEquals(nowBy.getText())) nowBy.setText(s.by());
		int icon = PageMusic.isPlaying() ? R.drawable.pause : R.drawable.play;
		if (!Integer.valueOf(icon).equals(play.getTag())) {
			play.setTag(icon);
			play.setImageResource(icon);
		}
		String c = PageMusic.cover();
		if (c.equals(coverOf)) return;
		coverOf = c;
		Bitmap b = null;
		int comma = c.indexOf(',');
		if (comma > 0) {
			byte[] data = Base64.decode(c.substring(comma + 1), Base64.DEFAULT);
			b = BitmapFactory.decodeByteArray(data, 0, data.length);
		}
		nowCover.setImageBitmap(b);
	}

	@Override
	protected void onSizeChanged(int w, int h, int oldw, int oldh) {
		super.onSizeChanged(w, h, oldw, oldh);
		int c = coverSize(Math.round(h / getResources().getDisplayMetrics().density));
		if (dp(c) == cover) return;
		cover = dp(c);
		post(adapter::notifyDataSetChanged);
	}

	/** As large as the height of the screen allows. */
	static int coverSize(int heightDp) {
		return Math.max(88, Math.min(240, heightDp - HEAD - BAR - WORDS - 22));
	}

	private static void round(View v, int radius) {
		v.setOutlineProvider(new ViewOutlineProvider() {
			@Override
			public void getOutline(View x, Outline o) {
				o.setRoundRect(0, 0, x.getWidth(), x.getHeight(), radius * x.getResources().getDisplayMetrics().density);
			}
		});
		v.setClipToOutline(true);
	}

	private int dp(int value) {
		return Math.round(value * getResources().getDisplayMetrics().density);
	}

	private final class Tiles extends RecyclerView.Adapter<Holder> {
		@NonNull
		@Override
		public Holder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
			return new Holder(new LinearLayout(parent.getContext()));
		}

		@Override
		public void onBindViewHolder(@NonNull Holder h, int position) {
			h.bind(tiles.get(position));
		}

		@Override
		public int getItemCount() {
			return tiles.size();
		}
	}

	private final class Holder extends RecyclerView.ViewHolder {
		private final FrameLayout frame;
		private final ImageView art;
		private final TextView title;
		private final TextView by;
		@Nullable private Tile tile;

		Holder(LinearLayout v) {
			super(v);
			Context ctx = v.getContext();
			v.setOrientation(LinearLayout.VERTICAL);
			v.setFocusable(true);
			v.setBackground(CinemaMenu.keyBackground(ctx, 0, 16));
			frame = new FrameLayout(ctx);
			frame.setPadding(dp(4), dp(4), dp(4), dp(4));
			art = new ImageView(ctx);
			art.setBackgroundColor(0x1FFFFFFF);
			round(art, 14);
			frame.addView(art, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
			v.addView(frame);
			title = CinemaMenu.text(ctx, 17, Typeface.BOLD);
			title.setPadding(dp(5), dp(3), dp(4), 0);
			by = CinemaMenu.text(ctx, 14, Typeface.NORMAL);
			by.setTextColor(0xFFB9CDC4);
			by.setPadding(dp(5), 0, dp(4), 0);
			v.addView(title);
			v.addView(by);
			v.setOnClickListener(x -> {
				Tile t = tile;
				if (t == null) return;
				PageMusic.openTile(t.id());
				host.onTileChosen();
			});
		}

		void bind(Tile t) {
			tile = t;
			int side = cover + dp(8);
			RecyclerView.LayoutParams p = new RecyclerView.LayoutParams(side, RecyclerView.LayoutParams.WRAP_CONTENT);
			p.setMarginEnd(dp(12));
			itemView.setLayoutParams(p);
			frame.setLayoutParams(new LinearLayout.LayoutParams(side, side));
			title.setText(t.title());
			by.setText(t.by());
			itemView.setContentDescription(t.title());
			if (t.on()) {
				GradientDrawable ring = new GradientDrawable();
				ring.setCornerRadius(dp(18));
				ring.setStroke(dp(3), accent);
				frame.setBackground(ring);
			} else {
				frame.setBackground(null);
			}
			Bitmap b = PageMusic.picture(t.picture());
			art.setImageTintList((b == null) ? ColorStateList.valueOf(0x66FFFFFF) : null);
			art.setScaleType((b == null) ? ImageView.ScaleType.CENTER : ImageView.ScaleType.CENTER_CROP);
			if (b == null) art.setImageResource(R.drawable.boreal_ic_music);
			else art.setImageBitmap(b);
		}
	}
}
