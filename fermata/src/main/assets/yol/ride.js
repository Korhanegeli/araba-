// The car on its springs: the wheels stay on the road, the body rises, sinks, leans and nods above them.
// Outlines in the pictures: where the body ends and the wheels begin, the mirrors, the front edge of the roof.
const SHAPES = {
	b: { w: 920, base: 755, m: 424.6, cut: 146, roof: 106, tyre: [[73, 201], [719, 847]], fold: 688, band: 30, dark: [190, 730], axle: 708, spring: [216, 704],
		edge: [[48, 560], [60, 600], [72, 636], [84, 658], [106, 674], [150, 688], [200, 692], [225, 691], [695, 691], [720, 692], [770, 688], [814, 674], [836, 658], [848, 636], [860, 600], [872, 560]],
		mirror: [[[72, 142], [164, 142], [150, 214], [72, 214]], [[848, 142], [756, 142], [770, 214], [848, 214]]] }
};
// The same picture in three layers. Put on top of each other they are the picture again.
const partsOf = (im, kind) => {
	const Q = SHAPES[kind], W = im.width, H = im.height, k = W / Q.w, way = (g, P) => { g.beginPath(); P.forEach(([x, y], i) => i ? g.lineTo(x * k, y * k) : g.moveTo(x * k, y * k)); g.closePath(); };
	const body = layer(W, H, g => { g.save(); way(g, [[-9, -9], [-9, Q.edge[0][1]], ...Q.edge, [Q.w + 9, Q.edge[Q.edge.length - 1][1]], [Q.w + 9, -9]]); g.clip(); g.drawImage(im, 0, 0); g.restore(); g.globalCompositeOperation = 'destination-out'; for (const m of Q.mirror) { way(g, m); g.fill(); } });
	const mirrors = layer(W, H, g => { g.beginPath(); for (const m of Q.mirror) { const c = m[0][0] < Q.w / 2 ? 1 : -1; m.forEach(([x, y], i) => { x += i === 1 || i === 2 ? c * 2 : 0; i ? g.lineTo(x * k, y * k) : g.moveTo(x * k, y * k); }); g.closePath(); } g.clip(); g.drawImage(im, 0, 0); });
	const wheels = layer(W, H, g => {
		// what the body hides: the upper part of the tyres, darker towards the arch
		for (const [a, b] of Q.tyre) for (let i = 0; i < 4; i++) { const y1 = (Q.fold - i * Q.band) * k, h = Q.band * k; g.save(); if (i % 2) g.drawImage(im, a * k, Q.fold * k, (b - a) * k, h, a * k, y1 - h, (b - a) * k, h + .6); else { g.translate(0, y1); g.scale(1, -1); g.drawImage(im, a * k, Q.fold * k, (b - a) * k, h, a * k, 0, (b - a) * k, h + .6); } g.restore(); }
		g.globalCompositeOperation = 'source-atop'; g.fillStyle = grad(g, 0, (Q.fold - Q.m * .32) * k, 0, (Q.fold - Q.m * .06) * k, [[0, 'rgba(3,4,5,.95)'], [1, 'rgba(3,4,5,0)']]); g.fillRect(0, 0, W, Q.fold * k); g.globalCompositeOperation = 'source-over';
		g.save(); way(g, [[-9, Q.edge[0][1]], ...Q.edge, [Q.w + 9, Q.edge[Q.edge.length - 1][1]], [Q.w + 9, Q.w], [-9, Q.w]]); g.clip(); g.drawImage(im, 0, 0); g.clearRect(0, 0, Q.tyre[0][0] * k, (Q.edge[2][1] + 14) * k); g.clearRect((Q.tyre[1][1] + 1) * k, 0, W, (Q.edge[2][1] + 14) * k); g.restore();
	});
	// the dark room under the car with the axle, only seen when the body rises
	const floor = layer(W, H, g => { const [a, b] = Q.dark, y0 = Q.fold - Q.m * .34, y1 = Q.base - Q.m * .075; g.fillStyle = grad(g, 0, y0 * k, 0, y1 * k, [[0, 'rgba(8,10,12,1)'], [.88, 'rgba(10,12,14,1)'], [1, 'rgba(10,12,14,0)']]); g.fillRect(a * k, y0 * k, (b - a) * k, (y1 - y0) * k); const h = Q.m * .05, y = Q.axle; g.fillStyle = grad(g, 0, (y - h / 2) * k, 0, (y + h / 2) * k, [[0, '#3a4147'], [.35, '#5b646b'], [1, '#14181b']]); g.beginPath(); g.roundRect((a + 6) * k, (y - h / 2) * k, (b - a - 12) * k, h * k, h * k / 2); g.fill(); });
	return { Q, k, body, mirrors, wheels, floor };
};
// Coloured light from below on bumper and tyres, painted with the car's own texture.
const rimOf = (im, Q, tones, soft1) => { const c0 = layer(im.width, im.height, (g, w, h) => { const k = w / Q.w; g.filter = `brightness(${soft1 ? 2.2 : 2.6}) contrast(${soft1 ? 1.5 : 1.1}) saturate(.3)`; g.drawImage(im, 0, 0); g.filter = 'none'; g.globalCompositeOperation = 'source-atop'; g.globalAlpha = soft1 ? .10 : .22; g.fillStyle = '#fff'; g.fillRect(0, 0, w, h); g.globalAlpha = 1; g.globalCompositeOperation = 'multiply'; g.fillStyle = grad(g, 0, 0, w, 0, [[0, tones[0]], [.35, tones[0]], [.65, tones[1]], [1, tones[1]]]); g.fillRect(0, 0, w, h); g.globalCompositeOperation = 'destination-in'; g.drawImage(im, 0, 0); g.fillStyle = grad(g, 0, (Q.base - Q.m * .62) * k, 0, Q.base * k, [[0, 'rgba(0,0,0,0)'], [.45, 'rgba(0,0,0,.35)'], [1, 'rgba(0,0,0,1)']]); g.fillRect(0, 0, w, h); }); return c0; };

// h: how high the body stands (m), r: lean to the side, p: nose up (rad); s: place inside the lane (m)
const RIDE = { h: 0, vh: 0, r: 0, vr: 0, p: 0, vp: 0, s: 0, vs: 0, th: 0, tr: 0, tp: 0, side: 0, n: 0, late: 9, hold: 0, after: 0, amp: 0, wide: 0 };
// One step of the dance for every beat. The figures are those of cars that really do it (hydraulic and active suspension).
const danceBeat = (go, force) => {
	const R = RIDE, f = clamp(.55 + force * .55), n = R.n++, i = n % 4, d = (n >> 2) % 4; R.late = 0; R.side = (go > .4 ? R.s : R.side) > 0 ? -1 : 1; R.after = 0; R.tr = R.tp = 0;
	if (go > .4) { R.th = .050 * f; R.after = .16; }                                                     // driving: weaves in its lane and springs with the beat
	else if (d === 0) { R.th = .022; R.tr = R.side * .056 * f; }                                         // side to side
	else if (d === 1) { R.th = .088 * f; R.after = .17; R.tp = i % 2 ? .012 : -.012; }                   // hops: up with the beat, down behind it
	else if (d === 2) { R.th = .012; R.tr = (i === 0 || i === 3 ? 1 : -1) * .042 * f; R.tp = (i < 2 ? 1 : -1) * .024 * f; } // one corner after the other
	else { R.th = [-.066, -.060, .082, .100][i] * f; R.tp = [.020, -.022, 0, 0][i]; if (i === 3) R.after = .17; } // down to the ground, nodding, and up again
};
const ride = dt => {
	const R = RIDE, go = soft(3, 20, S.v), on = S.music; R.late += dt; R.hold -= dt; if (go > .4 && on > .5 && R.late > 1.05 && S.bass + S.bands[9] > .25) danceBeat(go, .3); if (R.late > 1.7 || on < .3) { R.th = R.tr = R.tp = R.side = 0; R.after = 0; }
	if (R.after > 0) { R.after -= dt; if (R.after <= 0) R.th = go > .4 ? -.018 : -.040; }
	const less = mix(1, .7, S.calm), bump = S.v > 1 ? (noise(S.pos * .55, 6) - .5) * .020 * clamp(S.v / 40) : 0;
	for (let m = Math.ceil(dt * 90), e = dt / m; m > 0; m--) {
		const before = R.vs, ks = 9.5; R.vs += ((R.side * .40 * go * less - R.s) * ks - R.vs * 1.25 * Math.sqrt(ks)) * e; R.s += R.vs * e; const side = (R.vs - before) / e; // pushes the body outwards
		R.vh += ((R.th * on * less + bump - S.bass * on * .006 - R.h) * 235 - R.vh * 11.5) * e; R.h += R.vh * e;
		R.vr += ((R.tr * on * (1 - go) - side * .0085 - R.r) * 150 - R.vr * 10.5) * e; R.r += R.vr * e;
		R.vp += ((R.tp * on * (1 - go) + S.acc * .0042 - R.p) * 150 - R.vp * 10.5) * e; R.p += R.vp * e;
	}
	R.h = clamp(R.h, -.085, .135); R.r = clamp(R.r, -.075, .075); R.p = clamp(R.p, -.045, .045);
};
// A coil spring around its damper, drawn once; between axle and body it is only made longer or shorter.
const COIL = layer(96, 256, (g, w, h) => {
	g.fillStyle = grad(g, 34, 0, 62, 0, [[0, '#0b0d0f'], [.35, '#474f56'], [1, '#08090b']]); g.fillRect(34, 110, 28, h - 110); g.fillStyle = grad(g, 41, 0, 55, 0, [[0, '#59626a'], [.4, '#e4eaee'], [1, '#4a5259']]); g.fillRect(41, 0, 14, 112);
	const n = 6, H = h / n; g.lineCap = 'round'; for (let i = -1; i < n; i++) { const y = i * H; g.strokeStyle = '#3b2805'; g.lineWidth = 11; g.beginPath(); g.moveTo(84, y + H * .5); g.quadraticCurveTo(48, y + H * .62, 12, y + H); g.stroke(); }
	for (let i = -1; i <= n; i++) { const y = i * H; for (const [c, l, o] of [['rgba(0,0,0,.75)', 17, 3], ['#8a5a0c', 14, 0], ['#d9971f', 9, -1.5], ['#ffdf94', 2.6, -3.5]]) { g.strokeStyle = c; g.lineWidth = l; g.beginPath(); g.moveTo(12, y + o); g.quadraticCurveTo(48, y + H * .36 + o, 84, y + H * .5 + o); g.stroke(); } }
	g.globalCompositeOperation = 'source-atop'; g.fillStyle = grad(g, 0, 0, w, 0, [[0, 'rgba(0,0,0,.55)'], [.4, 'rgba(0,0,0,0)'], [1, 'rgba(0,0,0,.6)']]); g.fillRect(0, 0, w, h); g.fillStyle = grad(g, 0, 0, 0, h, [[0, 'rgba(0,0,0,.8)'], [.75, 'rgba(0,0,0,.28)'], [1, 'rgba(0,0,0,.45)']]); g.fillRect(0, 0, w, h);
});
