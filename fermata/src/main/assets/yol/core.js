// Helpers, hour and weather, and which photograph belongs to them.
const W = 1280, H = 720, HZ = 318, F = 930, CAM = 2.05, HALF = 3.9, LANE = 1.9, NEAR = 2.2, FAR = 340, CELL = 4, TAU = Math.PI * 2;
const mix = (a, b, f) => a + (b - a) * f, clamp = (v, a = 0, b = 1) => v < a ? a : v > b ? b : v, soft = (a, b, v) => { v = clamp((v - a) / (b - a)); return v * v * (3 - 2 * v); };
const rgb = h => typeof h === 'string' ? [1, 3, 5].map(i => parseInt(h.substr(i, 2), 16)) : h, css = (c, a = 1) => `rgba(${rgb(c).map(v => Math.round(clamp(v, 0, 255))).join()},${a})`, blend = (a, b, f) => { a = rgb(a); b = rgb(b); return a.map((v, i) => mix(v, b[i], f)); };
const rnd = (n, s = 0) => { const v = Math.sin(n * 127.1 + s * 311.7) * 43758.5453; return v - Math.floor(v); };
const TBL = Float32Array.from({ length: 65536 }, (_, i) => rnd(i, 77));
const noise2 = (x, y) => { const i = Math.floor(x), j = Math.floor(y), f = x - i, g = y - j, u = f * f * (3 - 2 * f), v = g * g * (3 - 2 * g), k = (a, b) => TBL[(a & 255) | ((b & 255) << 8)]; return mix(mix(k(i, j), k(i + 1, j), u), mix(k(i, j + 1), k(i + 1, j + 1), u), v); };
const noise = (x, s = 0) => noise2(x, s * 7.31 + .5), fbm = (x, y, o = 5) => { let v = 0, a = .5; while (o--) { v += a * noise2(x, y); x = x * 2.03 + 11; y = y * 2.03 + 5; a *= .5; } return v; };
const layer = (w, h, f) => { const c = document.createElement('canvas'); c.width = w; c.height = h; f(c.getContext('2d'), w, h); return c; };
const poly = (g, p) => { g.beginPath(); for (let i = 0; i < p.length; i += 2) i ? g.lineTo(p[i], p[i + 1]) : g.moveTo(p[i], p[i + 1]); g.closePath(); };
const grad = (g, x0, y0, x1, y1, stops) => { const l = g.createLinearGradient(x0, y0, x1, y1); stops.forEach(([p, c]) => l.addColorStop(p, c)); return l; };
const glow = (c, s = .35, hot = 1) => layer(128, 128, g => { const r = g.createRadialGradient(64, 64, 0, 64, 64, 64), k = rgb(c); r.addColorStop(0, css(k, hot)); r.addColorStop(s * .5, css(k, .55 * hot)); r.addColorStop(s, css(k, .22 * hot)); r.addColorStop(1, css(k, 0)); g.fillStyle = r; g.fillRect(0, 0, 128, 128); });
const puff = layer(160, 160, g => { const im = g.createImageData(160, 160); for (let y = 0, k = 3; y < 160; y++) for (let x = 0; x < 160; x++, k += 4) { const d = Math.hypot(x - 80, y - 80) / 80, a = clamp((1 - d) * 1.3) ** 1.5 * clamp(fbm(x * .035, y * .035, 4) * 2.1 - .35); im.data[k - 3] = im.data[k - 2] = im.data[k - 1] = 255; im.data[k] = a * 255; } g.putImageData(im, 0, 0); });
const tinted = (sprite, c) => layer(sprite.width, sprite.height, (g, w, h) => { g.drawImage(sprite, 0, 0); g.globalCompositeOperation = 'source-in'; g.fillStyle = css(c); g.fillRect(0, 0, w, h); });

/* Pictures are fetched when a scene needs them. */
const PICS = {}, WAITING = {}, SMALL = { mask: 'png', light: 'png' };
const nameOf = k => `${k}.${SMALL[k.split('_').pop()] || 'webp'}`;
let srcOf = async k => `img/${nameOf(k)}`;
const fetchPic = k => PICS[k] ? Promise.resolve() : WAITING[k] || (WAITING[k] = new Promise((ok, no) => { const i = new Image(); i.onload = () => { PICS[k] = i; delete WAITING[k]; ok(); }; i.onerror = () => { delete WAITING[k]; no(new Error(k)); }; srcOf(k).then(s => { i.src = s; }, no); }));

const HUES = { day: [1, 1, 1], dusk: [.80, .69, .68], night: [.19, .27, .38] };
const AIR = {
	clear: { D: 760 }, cloudy: { D: 480 }, rain: { D: 190, wet: 1, rain: 1, dim: .80, mist: .22 }, storm: { D: 160, wet: 1, rain: 1.5, bolt: 1, dim: .55, mist: .26 }, snow: { D: 250, snow: 1, mist: .20 }, fog: { D: 58, fog: 1, mist: .94 }
};
// Falling snow always shows the winter road through the forest.
const lookOf = (land, hour, air) => {
	const A = { wet: 0, rain: 0, bolt: 0, snow: 0, fog: 0, dim: 1, mist: 0, ...AIR[air] }, night = +(hour === 'night'); if (A.snow) land = 'forest';
	const own = air === 'clear' || (air === 'cloudy' && hour !== 'day'), town = land === 'city' || land === 'street', plate = A.snow ? 'forest_snow' : own ? `${land}_${hour}` : town && night ? land + '_wet' : `${land}_grey`, dim = night ? Math.sqrt(A.dim) : A.dim, tint = own ? (air === 'cloudy' ? [.84, .85, .88] : [1, 1, 1]) : (plate.endsWith('_wet') ? [1, 1, 1] : HUES[hour]).map(v => v * dim), L = LOOKS[plate];
	const haze = L.haze.map((v, i) => v * tint[i]), lit = L.lit.map((v, i) => v * tint[i]);
	const wall = land === 'street' ? { pic: 'street_wall' + hour, m: hour === 'day' ? (A.wet || A.fog ? [.72, .76, .80].map(v => v * mix(1, A.dim, .6)) : air === 'cloudy' ? [.84, .86, .88] : [1.04, 1.02, .98]) : hour === 'dusk' ? (own ? [1.12, 1, .92] : [.72, .74, .82]) : own ? [1, 1, 1.04] : [.82, .86, .95], sun: own && air === 'clear' && hour === 'day' ? [.86, 1.24] : [.94, 1] } : null;
	return { wall, land, hour, air, ...A, night, clear: +(air === 'clear'), plate, key: A.snow ? 'forest_snow' : land, tint, gain: L.light, haze, lit, lamps: Math.max(night, hour === 'dusk' ? .7 : 0, A.wet * .55, A.fog * .75, A.snow * .4), far: z => 1 - Math.exp(-((z / A.D) ** 1.25)) };
};
const FOGS = Array.from({ length: 13 }, (_, i) => i / 12 * .96), level = f => clamp(Math.round(f / .96 * 12), 0, 12);
// One plant or car in the light of the scene, at thirteen distances.
const inLight = (im, m, flip, w = im.width, h = im.height) => layer(w, h, g => { if (flip) { g.translate(w, 0); g.scale(-1, 1); } g.imageSmoothingQuality = 'high'; g.drawImage(im, 0, 0, w, h); g.setTransform(1, 0, 0, 1, 0, 0); const d = g.getImageData(0, 0, w, h), p = d.data; for (let i = 0; i < p.length; i += 4) if (p[i + 3]) { p[i] = Math.min(255, p[i] * m[0]); p[i + 1] = Math.min(255, p[i + 1] * m[1]); p[i + 2] = Math.min(255, p[i + 2] * m[2]); } g.putImageData(d, 0, 0); });
const far = (E, s) => FOGS.map((f, i) => { const d = s.width < 130 ? 0 : i > 5 ? 2 : i > 1 ? 1 : 0, w = s.width >> d, h = s.height >> d; return layer(w, h, g => { g.imageSmoothingQuality = 'high'; g.drawImage(s, 0, 0, w, h); g.globalCompositeOperation = 'source-atop'; g.fillStyle = css(E.haze, f); g.fillRect(0, 0, w, h); }); });
const lamp = (side, m) => layer(480, 920, g => { const c = h => css(rgb(h).map((v, i) => v * m[i])); g.translate(240, 0); g.scale(side * 1.5, 2); g.fillStyle = grad(g, -5, 0, 6, 0, [[0, c('#59626a')], [.35, c('#c3cbd0')], [.6, c('#8b959c')], [1, c('#474f56')]]); poly(g, [-5, 460, 6, 460, 3, 40, -2, 40]); g.fill(); g.strokeStyle = c('#99a4ab'); g.lineWidth = 4; g.lineCap = 'round'; g.beginPath(); g.moveTo(0, 48); g.quadraticCurveTo(-4, 22, -70, 20); g.stroke(); g.fillStyle = c('#6b767e'); g.beginPath(); g.roundRect(-110, 13, 48, 7, 3); g.fill(); g.fillStyle = '#fff1d2'; g.beginPath(); g.roundRect(-107, 19, 42, 3, 1.5); g.fill(); });

const GREEN_OF = { coast: { trees: ['pine1', 'pine2', 'cyp', 'pine1-', 'pine2-'], small: ['bush1', 'grass2', 'rock2', 'olean', 'grass1', 'bush2', 'rock1', 'grass2'] }, forest: { trees: ['fir1', 'fir2', 'fir3', 'fir1-', 'fir3-'], small: ['grass1', 'bush1', 'grass2', 'rock1', 'grass1', 'rock2'] }, forest_snow: { trees: ['fir1S', 'fir2S', 'fir1S-', 'fir2S-'], small: ['rock1S', 'bush1S'] }, city: { trees: [], small: [] }, street: { trees: ['plane1', 'plane2', 'plane1-', 'plane2-'], small: [] } };
// Which picture of the car, how much light of the scene it still needs, its shadow
const carOf = E => { const { hour, wet, snow, night, clear } = E; if (snow) return { pic: 'n_snow', m: HUES[hour], shadow: night ? '' : 'snow' }; if (night) return { pic: 'n_night', m: [1, 1, 1] }; if (wet) return { pic: 'o_rain', m: hour === 'dusk' ? [.92, .76, .72] : [1, 1, 1].map(v => v * mix(1, E.dim, .5)) }; if (hour === 'dusk') return { pic: 'o_dusk', m: [1, 1, 1], shadow: clear ? 'long' : 'snow' }; return { pic: 'n_day', m: clear ? [1, 1, 1] : [.82, .85, .87], shadow: clear ? 'day' : 'snow' }; };
// scale in pixels of a metre, middle, foot, lamps
const CARS = { n: { s: 424.6, x: 460, y: 755, ly: 373, lx: 377, top: 102 }, o: { s: 212.5, x: 270, y: 396, ly: 214, lx: 190, top: 85 } };
const needs = (land, hour, air) => { const E = lookOf(land, hour, air), c = carOf(E), G = GREEN_OF[E.key], o = [E.plate + '_plate', E.plate + '_mask', E.plate + '_light', E.key + '_ground', 'car_' + c.pic, c.pic[0] === 'n' ? 'tail' : 'brake_' + c.pic, 't0', 't1', 'post', ...[...G.trees, ...G.small].map(k => k.replace('-', ''))]; if (c.shadow && c.shadow !== 'long') o.push('shadow_' + c.shadow); o.push(E.land === 'city' ? 'city_wall' : E.key + '_field'); if (E.wall) o.push(E.wall.pic, 'slamp', 'red', 'green', 'stop'); return [...new Set(o)]; };
const load = (...a) => Promise.all(needs(...a).map(fetchPic));

const build = (land, hour, air) => {
	const E = lookOf(land, hour, air), G = GREEN_OF[E.key], V = { E, land: E.land, D: E.D }, take = (k, w, h) => { const im = PICS[k.replace('-', '')]; return inLight(im, E.lit, k.endsWith('-'), w, h); };
	V.trees = G.trees.map(k => far(E, take(k))); V.names = G.trees; V.small = G.small.map(k => far(E, take(k))); V.kinds = G.small; V.post = far(E, take('post'));
	const c = carOf(E), im = PICS['car_' + c.pic], big = c.pic[0] === 'n', k = big ? .5 : 1; V.carK = { ...CARS[c.pic[0]] }; for (const i in V.carK) V.carK[i] *= k; V.car = inLight(im, c.m, false, Math.round(im.width * k), Math.round(im.height * k)); V.kind = c.pic[0]; V.glow = PICS[big ? 'tail' : 'brake_' + c.pic]; V.dark = big && c.pic !== 'n_night'; V.shadow = c.shadow === 'long' ? longShadow() : c.shadow ? PICS['shadow_' + c.shadow] : null; V.shadowK = c.shadow === 'long' ? { x: -700 / 212.5, y: -60 / 212.5, w: 1200 / 212.5, h: 420 / 212.5, a: 1 } : { x: -680 / 424.6, y: -205.5 / 424.6, w: 1360 / 424.6, h: 460 / 424.6, a: c.shadow === 'day' ? .82 : .72 };
	V.cars = ['t0', 't1'].map((k, i) => far(E, take(k))); V.cars.push(far(E, inLight(PICS.t0, E.lit.map((v, i) => v * [1.8, 1.8, 1.83][i]))));
	if (V.land === 'city') V.lamps = [lamp(1, E.lit), lamp(-1, E.lit)].map(x => far(E, x));
	if (V.land === 'street') { V.pole = [far(E, take('slamp')), far(E, take('slamp-'))]; V.stop = far(E, take('stop')); const m = E.lit.map(v => mix(v, 1, .35)); V.signal = ['red', 'green'].map(k => far(E, inLight(PICS[k], m))); }
	V.mist = tinted(puff, blend(E.haze, '#ffffff', .12)); V.spray = tinted(puff, blend(E.haze, '#ffffff', .4)); V.rail = RAIL.map(c => c.map((v, i) => v * mix(1, E.lit[i], .9))); V.steel = [[58, 64, 69], [104, 112, 117]].map(c => c.map((v, i) => v * E.lit[i])); return V;
};
const longShadow = () => layer(1200, 420, g => { g.filter = 'blur(7px)'; g.fillStyle = 'rgba(28,27,34,.66)'; poly(g, [478, 40, 922, 40, 905, 420, 60, 420, 330, 130]); g.fill(); g.filter = 'none'; g.globalCompositeOperation = 'destination-in'; g.fillStyle = grad(g, 0, 40, 0, 420, [[0, '#000'], [.6, 'rgba(0,0,0,.92)'], [1, 'rgba(0,0,0,.72)']]); g.fillRect(0, 0, 1200, 420); });
