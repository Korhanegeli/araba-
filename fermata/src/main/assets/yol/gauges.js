// The speed. It appears when the car moves and leaves the middle of the picture free.
const INKS = 'rgba(244,248,250,', pen = (g, size, weight = 700) => { g.font = `${weight} ${size}px Roboto, sans-serif`; };
const word = (g, t, x, y, size, o = {}) => { pen(g, size, o.w || 700); g.textAlign = o.al || 'center'; g.textBaseline = o.b || 'alphabetic'; g.fillStyle = o.c || '#ffffff'; if (o.sh !== 0) { g.shadowColor = 'rgba(0,12,14,.75)'; g.shadowBlur = o.sh || 10; } g.fillText(t, x, y); g.shadowBlur = 0; return g.measureText(t).width; };
const shadeCorner = (g, x, y, rx, ry, a) => { g.save(); g.translate(x, y); g.scale(rx, ry); const r = g.createRadialGradient(0, 0, 0, 0, 0, 1); r.addColorStop(0, `rgba(3,12,14,${a})`); r.addColorStop(.55, `rgba(3,12,14,${a * .55})`); r.addColorStop(1, 'rgba(3,12,14,0)'); g.fillStyle = r; g.fillRect(-1, -1, 2, 2); g.restore(); };
// Six ways to show the speed, after the owner's own picture of 28 Dec 2026; he chooses one in the app.
const GAUGES = {};
(() => {
const MINT = '#55e6b3', M = a => `rgba(85,230,179,${a})`, DIRS = { 0: 'K', 90: 'D', 180: 'G', 270: 'B' };
const lum = (g, f, blur = 16, c = M(.85)) => { g.save(); g.shadowColor = c; g.shadowBlur = blur * (g.getTransform().a || 1); f(); g.restore(); };
const speedo = (g, x, y, R, v) => {
	const A = k => Math.PI * .76 + Math.PI * 1.48 * k / 180, r = R - 7;
	g.save(); g.shadowColor = 'rgba(0,0,0,.45)'; g.shadowBlur = 30; g.beginPath(); g.arc(x, y, R - 1, 0, TAU); const f = g.createRadialGradient(x, y, R * .2, x, y, R); f.addColorStop(0, 'rgba(24,28,32,.86)'); f.addColorStop(1, 'rgba(20,24,28,.70)'); g.fillStyle = f; g.fill(); g.restore();
	g.lineCap = 'butt'; g.lineWidth = 13; g.strokeStyle = 'rgba(255,255,255,.20)'; g.beginPath(); g.arc(x, y, r, A(0), A(180)); g.stroke();
	lum(g, () => { g.strokeStyle = MINT; g.beginPath(); g.arc(x, y, r, A(0), A(clamp(v, .5, 180))); g.stroke(); });
	for (let k = 20; k < 180; k += 20) { const c = Math.cos(A(k)), s = Math.sin(A(k)); g.strokeStyle = k <= v ? 'rgba(12,40,32,.75)' : 'rgba(255,255,255,.55)'; g.lineWidth = 1.6; g.beginPath(); g.moveTo(x + c * (r - 6.5), y + s * (r - 6.5)); g.lineTo(x + c * (r + 6.5), y + s * (r + 6.5)); g.stroke(); }
	const e = A(clamp(v, 0, 180)), c = Math.cos(e), s = Math.sin(e); g.strokeStyle = '#fff'; g.lineWidth = 2.4; g.beginPath(); g.moveTo(x + c * (r - 9), y + s * (r - 9)); g.lineTo(x + c * (r + 7), y + s * (r + 7)); g.stroke();
	for (const k of [0, 40, 80, 120, 160, 180]) word(g, k, x + Math.cos(A(k)) * R * .68, y + Math.sin(A(k)) * R * .68, R * .165, { w: 400, b: 'middle', sh: 0, c: INKS + '.88)' });
	word(g, Math.round(v), x, y + R * .15, R * .54, { sh: 0 }); word(g, 'km/s', x, y + R * .43, R * .175, { w: 400, sh: 0, c: INKS + '.8)' });
};
const compass = (g, x, y, R, b) => {
	g.save(); g.shadowColor = 'rgba(0,0,0,.45)'; g.shadowBlur = 30; g.beginPath(); g.arc(x, y, R, 0, TAU); g.fillStyle = 'rgba(34,38,43,.86)'; g.fill(); g.restore(); g.strokeStyle = 'rgba(255,255,255,.22)'; g.lineWidth = 1.5; g.stroke();
	for (let k = 0; k < 360; k += 6) { const a = (k - 90) * Math.PI / 180, m = k % 90 === 0, c = Math.cos(a), s = Math.sin(a), q = R - 9; g.lineWidth = m ? 2.6 : 1.3; g.strokeStyle = k ? INKS + (m ? '.95)' : '.5)') : '#ff5a4e'; g.beginPath(); g.moveTo(x + c * q, y + s * q); g.lineTo(x + c * (q - (m ? 13 : 7)), y + s * (q - (m ? 13 : 7))); g.stroke(); if (m) word(g, DIRS[k], x + c * R * .60, y + s * R * .60, R * .21, { w: 600, b: 'middle', sh: 0 }); }
	const L = R * .62, u = R * .125, h = (b - 90) * Math.PI / 180; g.save(); g.translate(x, y); g.rotate(h); g.shadowColor = 'rgba(0,0,0,.5)'; g.shadowBlur = 10; for (const [d, p, q] of [[1, '#ff6d62', '#e8433a'], [-1, '#d9dcdf', '#a9aeb3']]) { g.fillStyle = p; poly(g, [0, 0, 0, -u, d * L, 0]); g.fill(); g.fillStyle = q; poly(g, [0, 0, 0, u, d * L, 0]); g.fill(); } g.restore();
};
let paper = null;
Object.assign(GAUGES, {
	ruler: (g, V, v, a) => {
		// a ruler on a wide bow, open towards the top
		const cx = W / 2, R = 2300, y0 = 688, cy = y0 - R, P = (x, up = 0) => { const q = (x - cx) / R; return [cx + Math.sin(q) * (R - up), cy + Math.cos(q) * (R - up), -q]; };
		g.save(); g.translate(0, -S.up); g.globalAlpha = a; g.beginPath(); for (let x = -200; x <= W + 200; x += 40) { const p = P(x, 98); x > -200 ? g.lineTo(p[0], p[1]) : g.moveTo(p[0], p[1]); } g.lineTo(W + 200, H + 300); g.lineTo(-200, H + 300); g.closePath(); g.fillStyle = grad(g, 0, 560, 0, H, [[0, 'rgba(22,30,33,.30)'], [.5, 'rgba(18,24,27,.72)'], [1, 'rgba(14,18,20,.86)']]); g.fill();
		const f = g.createRadialGradient(cx, y0, 10, cx, y0, 330); f.addColorStop(0, M(.30)); f.addColorStop(1, M(0)); g.save(); g.clip(); g.fillStyle = f; g.fillRect(0, 540, W, 180); g.restore();
		lum(g, () => { g.strokeStyle = grad(g, 0, 0, W, 0, [[0, M(0)], [.3, M(.6)], [.5, MINT], [.7, M(.6)], [1, M(0)]]); g.lineWidth = 2.2; g.beginPath(); for (let x = -200; x <= W + 200; x += 20) { const p = P(x, 98); x > -200 ? g.lineTo(p[0], p[1]) : g.moveTo(p[0], p[1]); } g.stroke(); }, 12);
		for (let k = Math.max(0, Math.ceil(v - 46)); k <= Math.min(240, v + 46); k++) { const x = cx + (k - v) * 13.4, d = Math.abs(x - cx), t = clamp((640 - d) / 170), m = k % 10 === 0, near = d < 62, p = P(x), q = P(x, m ? 24 : k % 5 === 0 ? 20 : 11); g.globalAlpha = a * t; g.strokeStyle = near ? MINT : INKS + (m || k % 5 === 0 ? '.95)' : '.55)'); g.lineWidth = m || k % 5 === 0 ? 2.6 : 1.4; g.beginPath(); g.moveTo(p[0], p[1]); g.lineTo(q[0], q[1]); g.stroke(); if (m && d > 128) { const o = P(x, 48); g.save(); g.translate(o[0], o[1]); g.rotate(o[2]); word(g, k, 0, 0, 27, { w: 400, b: 'middle', sh: 0, c: INKS + '.88)' }); g.restore(); } }
		g.globalAlpha = a; lum(g, () => { g.fillStyle = M(.85); g.beginPath(); g.roundRect(cx - 58, y0 - 12, 116, 9, 2); g.fill(); }, 22); lum(g, () => { g.fillStyle = '#fff'; g.fillRect(cx - 1.8, y0 - 26, 3.6, 34); }, 12, 'rgba(255,255,255,.9)');
		g.beginPath(); g.roundRect(cx - 118, y0 - 112, 236, 74, 37); g.fillStyle = grad(g, 0, y0 - 112, 0, y0 - 38, [[0, 'rgba(38,52,54,.95)'], [1, 'rgba(24,36,37,.95)']]); g.fill(); g.strokeStyle = 'rgba(255,255,255,.28)'; g.lineWidth = 1.6; g.stroke(); const t = Math.round(v), w = (pen(g, 58), g.measureText(t).width), x0 = cx - (w + 64) / 2; word(g, t, x0, y0 - 54, 58, { al: 'left', sh: 0 }); word(g, 'km/s', x0 + w + 9, y0 - 54, 25, { al: 'left', w: 400, sh: 0, c: INKS + '.82)' }); g.restore();
	},
	dial: (g, V, v, a) => { g.save(); g.translate(S.left, -S.up); g.globalAlpha = a; speedo(g, 184, 540, 138, v); g.restore(); },
	pair: (g, V, v, a) => { g.save(); g.translate(0, -S.up); g.globalAlpha = a; speedo(g, 172 + S.left, 552, 134, v); compass(g, W - 172 - S.left, 552, 130, S.bearing || 0); g.restore(); },
	wings: (g, V, v, a) => {
		const cx = W / 2, cy = 372, R = 372, h = .455; g.save(); g.globalAlpha = a; shadeCorner(g, cx, 640, 260, 90, .5);
		for (const s of [-1, 1]) { const A = k => s < 0 ? Math.PI - h + 2 * h * k / 180 : h - 2 * h * k / 180, arc = (r, k0, k1) => { g.beginPath(); g.arc(cx, cy, r, A(k0), A(k1), s > 0); }; const B = [R - 36, R - 14];
			g.save(); g.beginPath(); g.arc(cx, cy, R - 8, A(-3), A(183), s > 0); g.arc(cx, cy, R - 100, A(183), A(-3), s < 0); g.closePath(); g.fillStyle = grad(g, cx + s * (R - 8), 0, cx + s * (R - 110), 0, [[0, 'rgba(10,16,18,.55)'], [1, 'rgba(10,16,18,0)']]); g.fill(); g.restore();
			g.lineCap = 'butt'; g.lineWidth = B[1] - B[0]; const r = (B[0] + B[1]) / 2; for (let k = 0; k < 180; k += 4.5) { const on = k < v; g.strokeStyle = on ? M(.95) : 'rgba(255,255,255,.20)'; arc(r, k, k + 3.1); g.stroke(); }
			g.save(); g.globalCompositeOperation = 'lighter'; g.globalAlpha = a * .22; g.strokeStyle = MINT; g.lineWidth = 40; arc(r, 0, clamp(v, 1, 180)); g.stroke(); g.restore(); g.globalAlpha = a;
			lum(g, () => { g.strokeStyle = MINT; g.lineWidth = 2.6; arc(R, -3, 183); g.stroke(); }, 12); const q = A(clamp(v, 0, 180)), c = Math.cos(q), z = Math.sin(q); g.strokeStyle = '#fff'; g.lineWidth = 2.6; g.beginPath(); g.moveTo(cx + c * (R - 38), cy + z * (R - 38)); g.lineTo(cx + c * (R + 13), cy + z * (R + 13)); g.stroke();
			for (let k = 0; k <= 180; k += 40) word(g, k, cx + Math.cos(A(k)) * (R - 66), cy + Math.sin(A(k)) * (R - 66), 21, { w: 500, b: 'middle', sh: 6 }); word(g, 180, cx + Math.cos(A(180)) * (R - 66), cy + Math.sin(A(180)) * (R - 66), 21, { w: 500, b: 'middle', sh: 6 }); }
		g.translate(0, -S.up); const t = Math.round(v), w = (pen(g, 62), g.measureText(t).width), x0 = cx - (w + 72) / 2; word(g, t, x0, 676, 62, { al: 'left', sh: 12 }); word(g, 'km/s', x0 + w + 11, 676, 27, { al: 'left', w: 400, c: INKS + '.88)' }); g.restore();
	},
	road: (g, V, v, a) => {
		// a lit lane beside the car: number, unit and arrows that run ahead
		paper = paper || layer(700, 900, () => {}); const q = paper.getContext('2d'), t = String(Math.round(v)); q.setTransform(1, 0, 0, 1, 0, 0); q.clearRect(0, 0, 700, 900); const f = q.createLinearGradient(0, 0, 0, 900); [[0, 0], [.25, .16], [.8, .26], [1, 0]].forEach(([k, o]) => f.addColorStop(k, M(o))); q.fillStyle = f; q.fillRect(20, 0, 660, 900); const e = q.createLinearGradient(0, 0, 0, 900); [[0, 0], [.15, 1], [.85, 1], [1, 0]].forEach(([k, o]) => e.addColorStop(k, M(o))); q.shadowColor = MINT; q.shadowBlur = 22; q.fillStyle = e; q.fillRect(22, 0, 11, 900); q.fillRect(667, 0, 11, 900);
		q.lineWidth = 13; q.lineJoin = 'miter'; for (let i = 0; i < 3; i++) { const y = 90 + i * 72, p = .35 + .65 * Math.max(0, Math.cos((S.pos * .35 + i * .9))); q.strokeStyle = M(p); q.beginPath(); q.moveTo(170, y + 62); q.lineTo(350, y); q.lineTo(530, y + 62); q.stroke(); }
		q.shadowColor = 'rgba(0,0,0,.4)'; q.shadowBlur = 12; q.textAlign = 'center'; q.textBaseline = 'alphabetic'; q.fillStyle = '#fff'; q.font = '700 330px Roboto, sans-serif'; q.fillText(t, 350, 610, 600); q.font = '400 116px Roboto, sans-serif'; q.fillStyle = 'rgba(255,255,255,.88)'; q.fillText('km/s', 350, 760); q.shadowBlur = 0;
		g.save(); g.globalAlpha = a; const n = 90, z0 = 17.5, z1 = 4.3, town = V.land === 'street', u = town ? -1.62 : -1.22, wide = town ? 2.9 : 2.75, sh = 900 / n; for (let i = 0; i < n; i++) { const A = at(z0 * (z1 / z0) ** (i / n), u), B = at(z0 * (z1 / z0) ** ((i + 1) / n), u), px = g.getTransform().d || 1; A[1] = Math.round(A[1] * px) / px; B[1] = Math.round(B[1] * px) / px; if (B[1] <= A[1]) continue; const m = wide * (A[2] + B[2]) / 2, h = B[1] - A[1]; g.save(); g.transform(m / 700, 0, (B[0] - A[0]) / sh, h / sh, A[0] - m / 2, A[1]); g.drawImage(paper, 0, i * sh, 700, sh, 0, 0, 700, sh); g.restore(); } g.restore();
	},
	plain: (g, V, v, a) => {
		g.save(); g.translate(S.left, -S.up); g.globalAlpha = a; shadeCorner(g, 90, 680, 520, 250, .72); const x = 58, t = Math.round(v), w = word(g, t, x, 640, 122, { al: 'left', sh: 14 }); word(g, 'km/s', x + w + 14, 640, 38, { al: 'left', w: 400, c: INKS + '.88)' });
		const L = S.left > 60 ? 330 : 400, k = L * clamp(v / 180, .01, 1); g.beginPath(); g.roundRect(x, 670, L, 9, 4.5); g.fillStyle = 'rgba(255,255,255,.26)'; g.fill(); g.strokeStyle = 'rgba(255,255,255,.5)'; g.lineWidth = 1; g.stroke(); lum(g, () => { g.fillStyle = grad(g, x, 0, x + k, 0, [[0, '#23b9a8'], [1, '#5ff0ad']]); g.beginPath(); g.roundRect(x, 670, k, 9, 4.5); g.fill(); }, 14); g.restore();
	}
});
})();
