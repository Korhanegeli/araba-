// What is playing: cover or moving bars, song, artist, and how far the song is. The app sends it, see RoadView.java.
{
	const el = document.getElementById('now'), $ = c => el.querySelector(c), bars = $('i'), cx = bars.querySelector('canvas'), g = cx.getContext('2d'), time = s => Math.floor(s / 60) + ':' + ('0' + Math.floor(s % 60)).slice(-2);
	let now = {}, at = 0;
	const put = (c, t) => { const n = $(c); if (n.textContent !== t) n.textContent = t; };
	window.card = {
		// title: song or station, by: artist, from: station or service, cover: picture address, long/spot: seconds, 0 for live
		set(o) { now = o || {}; at = S.t; el.classList.toggle('on', !!now.title); el.classList.toggle('pic', !!now.cover); el.classList.toggle('song', now.long > 0); if (!now.title) return; put('b', now.title); put('u', now.by || ''); put('s', now.from || ''); if (now.cover) $('img').src = now.cover; },
		move() {
			if (!now.title) return; const w = cx.width, h = cx.height, L = S.lights; g.clearRect(0, 0, w, h);
			for (let i = 0; i < 5; i++) { const v = clamp(.10 + .9 * Math.max(S.bands[i * 5], S.bands[i * 5 + 1])), k = Math.max(8, v * h); g.fillStyle = css(S.tone[i & 1].map(v => 255 * Math.min(1, .25 + v ** .67))); g.beginPath(); g.roundRect(i * w / 5 + 2, h - k, w / 5 - 5, k, 5); g.fill(); }
			if (now.long > 0) { const t = Math.min(now.long, now.spot + S.t - at); $('em').firstChild.style.transform = `scaleX(${(t / now.long).toFixed(4)})`; put('q', time(t)); put('p', time(now.long)); }
		}
	};
}
