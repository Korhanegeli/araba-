// What moves: the car follows the speed, the music moves the lights, the weather falls.
const RED = glow('#ff3524', .4), HOT = glow('#ffd9c8', .3), WARM = glow('#ffdca2', .32), WHITE = glow('#f2f8ff', .28), GREEN = glow('#a6ffd0', .3), GOLD = glow('#ffc071', .34), AMBER = glow('#ff9a2e', .34);
const beamOf = c => layer(24, 256, g => { g.fillStyle = grad(g, 0, 0, 0, 256, [[0, css(c, 0)], [.35, css(c, .35)], [1, css(c, 1)]]); g.beginPath(); g.roundRect(6, 0, 12, 256, 6); g.fill(); g.fillStyle = grad(g, 0, 0, 0, 256, [[0, 'rgba(255,255,255,0)'], [1, 'rgba(255,255,255,.8)']]); g.fillRect(10, 40, 4, 216); });
const BEAMS = { forest: [beamOf('#7dffb8'), beamOf('#7de9ff')], coast: [beamOf('#ffc86e'), beamOf('#ff8f6a')], city: [beamOf('#ff9b70'), beamOf('#84ead6')] };
const S = { left: 0, up: 0, heard: null, known: 1, t: 0, sky: 40, pos: 0, v: 0, shown: 0, acc: 0, brake: 1, calm: 0, gauge: 0, go: 0, keys: 0, music: 0, flash: 0, hit: 0, bolt: null, next: 3, bands: new Float32Array(24).fill(.2), bass: .2, cam: 0, dist: 6.5, puffs: [], sprays: [], wipe: 0 };
const BEND = .34, bend = s => BEND * (.0010 * Math.sin(s * .0071) + .0008 * Math.sin(s * .0137 + 1.3)), heading = s => BEND * (-.0010 / .0071 * Math.cos(s * .0071) - .0008 / .0137 * Math.cos(s * .0137 + 1.3));
const hill = s => 1.15 * Math.sin(s * .0113) + .5 * Math.sin(s * .0231 + 2), slope = s => 1.15 * .0113 * Math.cos(s * .0113) + .5 * .0231 * Math.cos(s * .0231 + 2);

// The lights follow the sound that the app measures (S.heard, 24 values from deep to high).
const follow = (dt, on) => {
	S.music += ((on ? 1 : 0) - S.music) * Math.min(1, dt * 2.5); const quiet = 1 - S.calm * .45, h = S.heard;
	for (let i = 0; i < 24; i++) { const rest = .2 + .1 * Math.sin(S.t * .5 + i * .55) + .05 * Math.sin(S.t * .9 - i * .3), want = h ? mix(rest, .08 + quiet * h[i], S.music) : rest; S.bands[i] += (want - S.bands[i]) * Math.min(1, dt * (want > S.bands[i] ? mix(26, 6, S.calm) : mix(7, 3, S.calm))); }
	S.bass = (S.bands[0] + S.bands[1] + S.bands[2]) / 3;
};
// Example rhythm of the preview page.
const listen = (dt, on) => {
	if (S.heard !== null || S.app) return follow(dt, on);
	const beat = S.t * 104 / 60, kick = Math.exp(-5.5 * (beat % 1)), clap = Math.exp(-7 * ((beat + 1) % 2)), n = Math.floor(beat * 2), note = 5 + [0, 4, 7, 4, 9, 7, 4, 2, 0, 5, 9, 5, 11, 9, 7, 4][n % 16], hit = Math.exp(-3 * ((beat * 2) % 1));
	S.music += ((on ? 1 : 0) - S.music) * Math.min(1, dt * 2.5); const quiet = 1 - S.calm * .55;
	for (let i = 0; i < 24; i++) {
		const rest = .2 + .1 * Math.sin(S.t * .5 + i * .55) + .05 * Math.sin(S.t * .9 - i * .3), loud = .12 + quiet * (.75 * kick * Math.exp(-i * i / 14) + .72 * hit * Math.exp(-((i - note) ** 2) / 7) + .4 * clap * Math.exp(-((i - 15) ** 2) / 26) + .3 * noise(i * .8 + S.t * 5, 3) + (i > 17 ? .22 * Math.exp(-8 * ((beat * 4) % 1)) : 0));
		const want = mix(rest, Math.min(1, loud), S.music); S.bands[i] += (want - S.bands[i]) * Math.min(1, dt * (want > S.bands[i] ? mix(22, 5, S.calm) : mix(6, 2.5, S.calm)));
	}
	S.bass = (S.bands[0] + S.bands[1] + S.bands[2]) / 3;
};
// v is the speed of the GPS in km/h. It comes once a second; the picture glides between two values.
const step = (dt, v, radio, V) => {
	const E = V.E, before = S.v; S.t += dt; S.sky += dt * (E.bolt ? 2.6 : E.rain ? 1.8 : 1); S.v += (v - S.v) * Math.min(1, dt * 2.2); if (Math.abs(v - S.v) < .15) S.v = v; if (S.v < .4 && v < 1) S.v = 0;
	const a = (S.v - before) / Math.max(dt, .001) / 3.6; S.acc += (clamp(a, -6, 4) - S.acc) * Math.min(1, dt * 3); S.shown = S.v; S.pos += S.v / 3.6 * dt;
	S.brake += ((S.v < 1.5 || a < -.7 ? 1 : 0) - S.brake) * Math.min(1, dt * 9); S.calm += (soft(16, 34, S.v) - S.calm) * Math.min(1, dt * 2); S.gauge += ((radio ? 0 : 1) - S.gauge) * Math.min(1, dt * 3.5);
	const still = 1 - soft(0, 26, S.v); S.cam += (still * (.62 * Math.sin(S.t * .16) + .12 * Math.sin(S.t * .37)) - S.cam) * Math.min(1, dt * .8); S.dist += (6.45 + S.v * .0066 + S.acc * .13 + still * .12 * Math.sin(S.t * .21) - S.dist) * Math.min(1, dt * 1.6); S.wipe = (S.wipe + dt * (E.rain ? 1.1 * E.rain : E.snow ? .45 : 0)) % 6.283;
	listen(dt, radio);
	S.hit *= Math.exp(-dt * 5.5); S.flash += (S.hit * .62 * (1 - S.calm * .85) - S.flash) * Math.min(1, dt * 13); S.go += ((S.v > 1.5 && S.known ? 1 : 0) - S.go) * Math.min(1, dt * 3.2); if (E.bolt) { S.next -= dt; if (S.next < 0) { S.next = 2.6 + rnd(S.t, 3) * 5; S.hit = 1; const x0 = 120 + rnd(S.t, 4) * 1040, L = [[x0, 0]]; let x = x0, y = 20; while (y < 268) { y += 10 + rnd(y, S.t) * 16; x += (rnd(y, S.t + 1) - .5) * 38; L.push([x, y]); } const B = L[Math.floor(L.length * .4)], K = [B]; let bx = B[0], by = B[1]; for (let i = 0; i < 7; i++) { bx += 8 + rnd(i, S.t) * 20; by += 9 + rnd(i, S.t + 2) * 12; K.push([bx, by]); } S.bolt = { a: 1, L, K }; } } if (S.bolt) { S.bolt.a -= dt * 2.6; if (S.bolt.a < 0) S.bolt = null; }
	// breath of the exhaust while it is cold, spray of the tyres while it is wet
	if ((E.snow || E.night || E.fog) && S.v < 12 && rnd(S.t, 9) < dt * 16) S.puffs.push({ x: -.62, y: .3, z: 0, r: .1, a: .5, k: rnd(S.t, 8) }); const wet = E.wet || E.snow; if (wet && S.v > 14) for (const s of [-1, 1]) if (rnd(S.t, 11 + s) < dt * (10 + S.v * .34)) S.sprays.push({ x: s * .72, y: .16, z: 0, r: .18 + rnd(S.t, 5) * .14, a: clamp(S.v / 130, .1, .55) * (E.snow ? .8 : 1), k: rnd(S.t, 6 + s), s });
	for (const p of S.puffs) { p.x += (-.18 - p.k * .22) * dt; p.y += (.26 + p.k * .2) * dt; p.z -= (S.v / 3.6 * .5 + .15) * dt; p.r += .42 * dt; p.a -= .3 * dt; } for (const p of S.sprays) { p.x += p.s * (.35 + p.k * .5) * dt; p.y += (.5 + p.k * .7) * dt; p.z -= S.v / 3.6 * .2 * dt; p.r += (.9 + S.v * .008) * dt; p.a -= .72 * dt; } S.puffs = S.puffs.filter(p => p.a > 0 && p.z > -3.2); S.sprays = S.sprays.filter(p => p.a > 0 && p.z > -3.2);
};

const Z = [], PX = [], PY = [], K = 46; for (let i = 0; i <= K; i++) Z.push(NEAR * (FAR / NEAR) ** (i / K));
let ox = 0, oy = 0;
const road = z => { let i = clamp(Math.floor(Math.log(Math.max(z, NEAR) / NEAR) / Math.log(FAR / NEAR) * K), 0, K - 1); const f = (z - Z[i]) / (Z[i + 1] - Z[i]); return mix(PX[i], PX[i + 1], f); };
const high = z => { let i = clamp(Math.floor(Math.log(Math.max(z, NEAR) / NEAR) / Math.log(FAR / NEAR) * K), 0, K - 1); const f = clamp((z - Z[i]) / (Z[i + 1] - Z[i])); return mix(PY[i], PY[i + 1], f); };
const at = (z, u = 0, h = 0) => { const p = F / z, i = clamp(Math.floor(Math.log(z / NEAR) / Math.log(FAR / NEAR) * K), 0, K - 1), f = (z - Z[i]) / (Z[i + 1] - Z[i]); return [W / 2 + (mix(PX[i], PX[i + 1], f) - LANE - S.cam + u) * p, HZ + oy + (CAM - mix(PY[i], PY[i + 1], f) - h) * p, p]; };
const strip = (g, a, b, h0 = 0, h1 = 0) => { g.beginPath(); for (let i = 0; i <= K; i++) { const [x, y] = at(Z[i], a, h0); i ? g.lineTo(x, y) : g.moveTo(x, y); } for (let i = K; i >= 0; i--) { const [x, y] = at(Z[i], b, h1); g.lineTo(x, y); } g.closePath(); };
const add = (g, im, x, y, r, a, ry = r) => { if (a <= .004) return; g.globalAlpha = Math.min(1, a); g.drawImage(im, x - r, y - ry, r * 2, ry * 2); };
const TRAFFIC = [0, 1, 2].map(i => ({ s: 90 + i * 130, v: 15 + i * 2.6, c: i }));


const plant = (g, im, z, u, h, foot, bow) => { const [a, b, p] = at(z, u), q = h * p, w = q * im.width / im.height, x = a - w * foot; if (x > W || x + w < 0) return 0; g.save(); g.translate(x, b + q * .012); if (bow) g.transform(1, 0, -bow, 1, 0, 0); g.drawImage(im, 0, -q, w, q); g.restore(); return w; };
const railing = (g, V, pos) => {
	const E = V.E, u = HALF + 1.5, lit = (c, z) => css(blend(c, E.haze, E.far(z)));
	for (let s = Math.floor((pos + 170) / 4) * 4; s > pos + NEAR; s -= 4) { const z = s - pos, [a, b, p] = at(z, u + .06), w = .10 * p; g.fillStyle = lit(V.steel[0], z); g.fillRect(a - w / 2, b - .60 * p, w, .62 * p); g.fillStyle = lit(V.steel[1], z); g.fillRect(a - w / 2, b - .60 * p, w * .28, .62 * p); }
	const n = V.rail.length, y0 = HZ + oy + 4, stops = [FAR, 190, 120, 80, 52, 34, 22, 14, 9, 6, 4.8]; for (let i = 0; i < n; i++) { const l = g.createLinearGradient(0, y0, 0, H); for (const z of stops) l.addColorStop(clamp((HZ + oy + CAM * F / z - y0) / (H - y0)), lit(V.rail[i], z)); g.fillStyle = l; const h1 = .775 - i / n * .30, h0 = h1 - .30 / n - .004; strip(g, u, u, h0, h1); g.fill(); }
};
const draw = (g, V) => {
	const E = V.E, t = S.t, pos = S.pos, land = V.land, city = land === 'city', coast = land === 'coast', hk = city ? 0 : coast ? .12 : .3, lift = 1 - S.calm, G = GREEN_OF[E.key];
	ox = -heading(pos) * F * .9 - S.cam * 7; oy = slope(pos) * F * .85 * hk + S.acc * 1.6; const x = ox;
	const h0 = hill(pos) * hk, sl = slope(pos) * hk; { let a = 0, u = 0, z0 = 0; for (let i = 0; i <= K; i++) { const d = (Z[i] - z0) / 4; for (let j = 0; j < 4; j++) { a += bend(pos + z0 + d * (j + .5)) * d; u += a * d; } z0 = Z[i]; PX[i] = u; PY[i] = hill(pos + z0) * hk - h0 - sl * z0; } }
	g.globalAlpha = 1; g.globalCompositeOperation = 'source-over'; g.clearRect(0, 0, W, H); g.imageSmoothingQuality = 'high';
	if (S.bolt) { g.save(); g.globalAlpha = clamp(S.bolt.a) * mix(1, .35, S.calm); g.lineJoin = 'round'; for (const [w, c] of [[16, 'rgba(150,180,255,.16)'], [6, 'rgba(190,210,255,.4)'], [2.2, '#ffffff']]) for (const [L, m] of [[S.bolt.L, 1], [S.bolt.K, .55]]) { g.strokeStyle = c; g.lineWidth = w * m; g.beginPath(); L.forEach(([a, b], i) => i ? g.lineTo(a, b) : g.moveTo(a, b)); g.stroke(); } g.restore(); }
	// birds by day, a falling star at night
	if (E.clear && !E.night && lift > .3) { g.strokeStyle = css(E.lit.map(v => v * 34)); g.lineWidth = 1.5; g.lineCap = 'round'; g.globalAlpha = .7 * lift; for (let i = 0; i < 6; i++) { const bx = ((t * 16 + i * 34 + (i % 3) * 21) % 1700) - 180 + x, by = 74 + i * 7 + Math.sin(t * .6 + i) * 8 - (i % 2) * 18, f = Math.sin(t * (6 + i % 3) + i * 2) * 4, w = 7 - i * .5; g.beginPath(); g.moveTo(bx - w, by - f); g.quadraticCurveTo(bx - w * .4, by - 2.5, bx, by); g.quadraticCurveTo(bx + w * .4, by - 2.5, bx + w, by - f); g.stroke(); } g.globalAlpha = 1; }
	if (E.night && E.clear) { const k = (t % 11) / .9; if (k < 1) { const a = Math.floor(t / 11), sx = 200 + rnd(a, 5) * 700, sy = 24 + rnd(a, 6) * 50; g.strokeStyle = grad(g, sx + k * 230 - 110, sy + k * 74 - 35, sx + k * 230, sy + k * 74, [[0, 'rgba(255,255,255,0)'], [1, 'rgba(255,255,255,.9)']]); g.lineWidth = 1.6; g.globalAlpha = Math.sin(k * Math.PI) * lift; g.beginPath(); g.moveTo(sx + k * 230 - 110, sy + k * 74 - 35); g.lineTo(sx + k * 230, sy + k * 74); g.stroke(); g.globalAlpha = 1; } }
	const lights = E.lamps; if (coast) railing(g, V, pos);
	const fogBank = z => { if (!(E.fog || E.rain > 1)) return; for (let i = 0; i < 2; i++) { const n = Math.floor((pos + z) / 16) * 2 + i, u = (rnd(n, 61) - .5) * 60 + Math.sin(t * .1 + n) * 5, [a, b, p] = at(z, u), r = 11 * p; if (r > 1500) continue; g.globalAlpha = (E.fog ? .4 : .14) * soft(8, 26, z); g.drawImage(V.mist, a - r, b - r * .42, r * 2, r * .62); g.globalAlpha = 1; } };
	for (const c of TRAFFIC) c.z = c.s - pos; let last = 999;
	for (let n = Math.floor((pos + 300) / CELL); n * CELL > pos + 4.6; n--) {
		const z = n * CELL - pos, f = E.far(z), lv = level(f), sharp = 1 - f; if (f > .985) continue;
		for (const c of TRAFFIC) if (c.z >= z && c.z < last && c.z < 230) { const [a, b, p] = at(c.z, -LANE), im = V.cars[c.c][level(E.far(c.z))], k = p / 236, big = PICS.t0; g.drawImage(im, a - 344 * k, b - 375 * k, big.width * k, big.height * k);
			const on = Math.max(E.lamps, .10), fade1 = 1 - E.far(c.z) * .6; g.save(); g.globalCompositeOperation = 'lighter'; for (const q of [165, 464]) { const lx = a + (q - 344) * k, ly = b + (226 - 375) * k, r = (.09 + .44 * on) * p + 2.6 * on; add(g, WHITE, lx, ly, r, on * mix(1, .75, S.calm) * fade1); if (on > .4) { add(g, WHITE, lx, ly, r * 2.7, .15 * on * fade1, r * .5); add(g, WHITE, lx, b + .5 * p, .5 * p, .32 * on * mix(.4, 1.4, E.wet) * fade1, 1.1 * p); } } g.restore(); g.globalAlpha = 1; }
		last = z;
		if (n % 4 === 0) fogBank(z);
		if (V.trees.length) for (let k = 0; k < 4; k++) { const q = n * 4 + k; if (rnd(q, 5) < (coast ? .58 : .52)) continue; const side = coast ? -1 : k % 2 ? 1 : -1, i = Math.floor(rnd(q, 8) * V.trees.length), nm = V.names[i], cyp = nm[0] === 'c', off = HALF + (coast ? 5 : 5.4) + rnd(q, 6) ** 1.5 * (k > 1 ? 50 : 17), ht = coast ? (cyp ? mix(5.5, 8.5, rnd(q, 7)) : mix(6, 9, rnd(q, 7))) : mix(6.5, 14, rnd(q, 7)), im = V.trees[i][lv]; if (z < 6.5) continue;
			const foot = PLANTS[nm.replace('-', '')].foot, ft = nm.endsWith('-') ? 1 - foot : foot, [a, b, p] = at(z, side * off), w = ht * p * im.width / im.height; if (a + w < 0 || a - w > W) continue; const sw = (coast && !cyp ? .16 : .40) * w; g.fillStyle = `rgba(8,10,12,${.34 * sharp * mix(1, .5, E.night)})`; g.beginPath(); g.ellipse(a, b, sw, sw * .16, 0, 0, TAU); g.fill(); plant(g, im, z, side * off, ht, ft, Math.sin(t * (1.1 + rnd(q, 9) * .7) + q) * (E.bolt ? .016 : E.rain ? .008 : .003)); }
		if (V.small.length && z < 95) for (let k = 0; k < 6; k++) { const q = n * 6 + k; if (rnd(q, 15) < .42) continue; const side = coast ? -1 : k % 2 ? 1 : -1, i = Math.floor(rnd(q, 18) * V.small.length), nm = V.kinds[i], im = V.small[i][lv], grass = nm[0] === 'g', rock = nm[0] === 'r', off = HALF + (grass ? 1.5 : 2.6) + rnd(q, 16) ** 1.4 * 15, h = (grass ? mix(.35, .7, rnd(q, 17)) : rock ? mix(.35, 1.1, rnd(q, 17)) : mix(.5, 1.25, rnd(q, 17))), zz = z + rnd(q, 19) * 3, [a, b, p] = at(zz, side * off), w = h * p * im.width / im.height; if (a + w < 0 || a - w > W) continue; g.globalAlpha = soft(95, 70, z); if (!grass) { g.fillStyle = `rgba(8,10,12,${.36 * sharp * g.globalAlpha})`; g.beginPath(); g.ellipse(a, b, w * .5, w * .055, 0, 0, TAU); g.fill(); } plant(g, im, zz, side * off, h, .5, 0); g.globalAlpha = 1; }
		if (!city && n % 6 === 0) for (const s of coast ? [-1] : [-1, 1]) { const [a, b, p] = at(z, s * (HALF + .8)), im = V.post[lv], h = 1.02 * p, w = h * im.width / im.height; g.drawImage(im, a - w / 2, b - h, w, h); if (lights > .2) { g.save(); g.globalCompositeOperation = 'lighter'; add(g, s > 0 ? GOLD : WHITE, a, b - h * .74, .22 * p + 1.5, .75 * lights * sharp * soft(4, 14, z)); g.restore(); g.globalAlpha = 1; } }
		if (city && n % 9 === 0) for (const s of [-1, 1]) { const [a, b, p] = at(z, s * (HALF + 1.05)), h = 9.4 * p, w = h * 480 / 920; if (a < -w * 2 || a > W + w * 2) continue; const cut = b - .9 * p; g.save(); g.beginPath(); g.rect(0, 0, W, cut); g.clip(); g.drawImage(V.lamps[s > 0 ? 0 : 1][lv], a - w / 2, b - h, w, h); g.restore(); const lx = a - s * w * .27, ly = b - h * .95; if (lights > .1) { g.save(); g.globalCompositeOperation = 'lighter'; add(g, WARM, lx, ly, 2.0 * p + 4, .85 * lights * (1 - f * .4)); if (E.fog || E.wet || E.snow) { g.globalAlpha = .13 * lights * sharp * soft(13, 34, z); g.fillStyle = grad(g, 0, ly, 0, b, [[0, 'rgba(255,225,170,1)'], [1, 'rgba(255,225,170,0)']]); poly(g, [lx - .2 * p, ly, lx + .2 * p, ly, lx + 2.6 * p, b, lx - 2.6 * p, b]); g.fill(); } if (E.wet) add(g, WARM, lx, b + 1.1 * p, .32 * p, .5 * lights * sharp, 1.9 * p); g.restore(); g.globalAlpha = 1; } }
		// the lights beside the road rise with the music
		if (S.music > .02 && n % 2 === 0 && z > 5) for (const s of [-1, 1]) { const m = Math.abs((n / 2) % 24), bd = S.bands[s > 0 ? m : 23 - m], [a, b, p] = at(z, s * (HALF + (coast && s > 0 ? 1.5 : .78)), city ? .92 : coast && s > 0 ? .78 : 0), h = (.12 + bd * 2.5) * p, w = Math.max(2, .3 * p), im = BEAMS[land][n % 4 ? 0 : 1], dark = E.lamps > .3; g.save(); g.globalCompositeOperation = 'lighter'; g.globalAlpha = S.music * clamp(1 - f * .8) * mix(.95, .55, S.calm) * (dark ? .8 : .72); g.drawImage(im, a - w / 2, b - h, w, h); add(g, land === 'forest' ? GREEN : land === 'coast' ? GOLD : m % 2 ? GOLD : GREEN, a, b, .5 * p, .55 * S.music * bd * (dark ? 1 : .6), .16 * p); g.restore(); g.globalAlpha = 1; }
	}
	car(g, V); fall(g, V, lift);
	g.globalAlpha = .3; g.drawImage(VIGN, 0, 0, W, H); g.globalAlpha = 1; if (S.flash > .03) { g.fillStyle = `rgba(190,208,255,${S.flash * .10 * (1 - S.calm * .8)})`; g.fillRect(0, 0, W, H); }
	if (S.calm > .01) { g.fillStyle = `rgba(3,10,12,${S.calm * mix(.2, .1, E.night)})`; g.fillRect(0, 0, W, H); }
	if (S.go > .01) GAUGES.plain(g, V, S.v, S.go);
};
const VIGN = layer(320, 180, g => { const r = g.createRadialGradient(160, 96, 70, 160, 96, 200); r.addColorStop(0, 'rgba(2,8,10,0)'); r.addColorStop(1, 'rgba(2,8,10,.38)'); g.fillStyle = r; g.fillRect(0, 0, 320, 180); });
const UNDER = layer(536, 118, g => { g.filter = 'blur(9px)'; g.fillStyle = 'rgba(8,9,11,.95)'; g.beginPath(); g.ellipse(268, 52, 228, 26, 0, 0, TAU); g.fill(); g.fillStyle = 'rgba(8,9,11,.5)'; g.beginPath(); g.ellipse(268, 62, 236, 40, 0, 0, TAU); g.fill(); });

const car = (g, V) => {
	const E = V.E, t = S.t, C = V.carK, z = S.dist, k = bend(S.pos + 12), jolt = S.v > 1 ? Math.sin(t * 11) * .3 + (noise(S.pos * .6, 6) - .5) * 1.6 : Math.sin(t * 27) * .12, [cx0, cy, p] = at(z, LANE), cx = cx0 - k * 5200 * clamp(S.v / 60), q = p / C.s, im = V.car, w = im.width * q, h = im.height * q, dip = clamp(S.acc * .9, -3.5, 2.6) + jolt, X = cx - C.x * q, Y = cy - C.y * q, u = p / 100, stop = S.brake, tail = V.dark ? .25 + .6 * E.lamps : 0;
	if (V.shadow) { const s = V.shadowK; g.globalAlpha = s.a; g.drawImage(V.shadow, cx + s.x * p, cy + s.y * p, s.w * p, s.h * p); g.globalAlpha = 1; }
	g.globalAlpha = E.wet ? .72 : V.shadow ? .5 : .9; g.drawImage(UNDER, cx - 1.26 * p, cy - .27 * p, 2.52 * p, .555 * p); g.globalAlpha = 1;
	if (E.wet) { const b = Math.round(C.y * 1.06), m = V.mir || (V.mir = layer(im.width, Math.round(C.s * .95), (c, a, d) => { c.filter = 'blur(3px)'; c.scale(1, -1); c.drawImage(im, 0, -b); c.setTransform(1, 0, 0, 1, 0, 0); c.filter = 'none'; c.globalCompositeOperation = 'destination-in'; c.fillStyle = grad(c, 0, 0, 0, d, [[0, 'rgba(0,0,0,.50)'], [1, 'rgba(0,0,0,0)']]); c.fillRect(0, 0, a, d); })); g.drawImage(m, X, Y + b * q, w, m.height * q * 1.12); }
	for (const e of S.puffs) { const r = e.r * p; g.globalAlpha = e.a * .5; g.drawImage(V.spray, cx + e.x * p - r, cy - e.y * p - r - e.z * 34, r * 2, r * 2); } g.globalAlpha = 1;
	g.save(); g.translate(cx, cy); g.rotate(clamp(-k * 6 * clamp(S.v / 60), -.014, .014)); g.translate(-cx, -cy); const y = Y + dip * .5; g.drawImage(im, X, y, w, h);
	if (V.dark) { g.globalAlpha = Math.max(tail, stop); if (g.globalAlpha > .02) g.drawImage(V.glow, X, y, w, h); } g.globalCompositeOperation = 'lighter'; if (stop > .02) { g.globalAlpha = stop * (V.glow === PICS.tail ? .30 : .85); g.drawImage(V.glow, X, y, w, h); } g.globalAlpha = 1;
	const ly = y + C.ly * q, L = Math.max(E.lamps, .2); for (const s of [-1, 1]) { add(g, RED, cx + s * C.lx * q, ly, (28 + 24 * stop) * u, (.16 + .36 * stop) * mix(.5, 1, L)); if (stop > .1) add(g, HOT, cx + s * C.lx * .97 * q, ly, 12 * u, .22 * stop); } if (stop > .1) add(g, RED, cx, y + C.top * q, 34 * u, .32 * stop, 7 * u);
	add(g, RED, cx, cy + 22 * u, 150 * u, (.05 + .15 * stop) * (E.wet ? 1.4 : 1) * mix(.6, 1.3, L), 30 * u); if (E.wet) for (const s of [-1, 1]) for (let i = 0; i < 5; i++) { const n = noise(t * 2.2 + i * 3.1 + S.pos * .8, 21 + s) - .5; add(g, RED, cx + (s * 88 + n * 9) * u, cy + (16 + i * 19) * u, (17 + i * 3) * u, (.20 + .24 * stop) * (1 - i * .13) * (.7 + n), 15 * u); } g.restore(); g.globalAlpha = 1;
	for (const e of S.sprays) { const r = e.r * p; g.globalAlpha = e.a * .6; g.drawImage(V.spray, cx + e.x * p - r, cy - e.y * p - r * .8 - e.z * 26, r * 2, r * 1.6); } g.globalAlpha = 1;
};

// Rain and snow live in the space in front of the camera, so they rush towards it when the car drives.
const DROPS = Array.from({ length: 420 }, (_, i) => [rnd(i, 101), rnd(i, 102), rnd(i, 103), rnd(i, 104)]);
const fall = (g, V, lift) => {
	const E = V.E, t = S.t, v = S.v / 3.6; if (!E.rain && !E.snow && E.hour === 'night' && V.land === 'forest' && lift > .1) { g.save(); g.globalCompositeOperation = 'lighter'; for (let i = 0; i < 16; i++) { const z = 9 + rnd(i, 33) * 16, u = (rnd(i, 31) - .5) * 26, [a, b, p] = at(z, u + Math.sin(t * .5 + i) * .7, .5 + rnd(i, 32) * 1.7 + Math.sin(t * .8 + i * 2) * .25); if (Math.abs(u - LANE) < 2.4) continue; add(g, GREEN, a, b, .1 * p, clamp(Math.sin(t * (1 + rnd(i, 34)) + i * 3)) * .8 * lift); } g.restore(); g.globalAlpha = 1; }
	const spot = (a, y, z) => [W / 2 + a * F / z, HZ + oy + (CAM - y) * F / z];
	if (E.rain) {
		const n = Math.round(280 * E.rain), wind = E.bolt ? 3.4 : 1.1, dt = .032; g.lineCap = 'round'; const c = blend(E.haze, '#ffffff', .45);
		for (let pass = 0; pass < 3; pass++) { const [a0, a1, w, al] = [[2.2, 5, 1.7, .3], [5, 11, 1.2, .34], [11, 26, .8, .3]][pass]; g.strokeStyle = css(c, al * mix(1, .6, S.calm)); g.lineWidth = w; g.beginPath(); for (let i = pass; i < n; i += 3) { const [q, r, s, m] = DROPS[i], fy = 10.5 + m * 2, H0 = 5.5, y = H0 - ((r * 9 + t * fy) % 9), z = a0 + (((s * (a1 - a0) - S.pos) % (a1 - a0)) + (a1 - a0)) % (a1 - a0), x = (q - .5) * z * 1.6 - wind * (y - 2) * .1, A = spot(x, y, z), B = spot(x - wind * dt, y + fy * dt, z + v * dt * .8); if (y < 0) continue; g.moveTo(A[0], A[1]); g.lineTo(B[0], B[1]); } g.stroke(); }
		g.strokeStyle = css(c, .5); g.lineWidth = 1.1; for (let i = 0; i < 46 * E.rain; i++) { const life = (t * (2.2 + rnd(i, 51)) + rnd(i, 52)) % 1, e = Math.floor(t * (2.2 + rnd(i, 51)) + rnd(i, 52)), z = 5 + rnd(e, 53 + i) * 22, [a, b, p] = at(z, (rnd(e, 54 + i) - .5) * 8.4); g.globalAlpha = (1 - life) * .7; g.beginPath(); g.ellipse(a, b, life * .17 * p, life * .045 * p, 0, 0, TAU); g.stroke(); } g.globalAlpha = 1;
	}
	if (E.snow) { g.fillStyle = css(blend(E.haze, '#ffffff', E.night ? .35 : .9)); for (let i = 0; i < 400; i++) { const [q, r, s, m] = DROPS[i], fy = .8 + m * .7, y = 5.2 - ((r * 7 + t * fy) % 7), span = 24, z = 2.4 + (((s * span - S.pos * 1) % span) + span) % span, x = (q - .5) * z * 1.6 + Math.sin(t * (.6 + m) + i) * .35, [a, b] = spot(x, y, z), R = (.011 + m * .013) * F / z; if (y < 0 || a < -9 || a > W + 9) continue; g.globalAlpha = clamp(1.05 - z / 30) * .85 * mix(1, .6, S.calm); if (v > 6 && z < 12) { const B = spot(x, y + fy * .016, z + Math.min(v, 16) * .02); g.strokeStyle = g.fillStyle; g.lineWidth = R * 1.15; g.lineCap = 'round'; g.beginPath(); g.moveTo(a, b); g.lineTo(...B); g.stroke(); } else { g.beginPath(); g.arc(a, b, R, 0, TAU); g.fill(); } } g.globalAlpha = 1; }
	if (E.fog) for (let i = 0; i < 5; i++) { const a = ((i * 420 + t * 16) % 2100) - 420; g.globalAlpha = .2; g.drawImage(V.mist, a, 300 + (i % 3) * 46, 720, 250); } g.globalAlpha = 1;
};

