// The scene made of photographs: a far picture that stays, a road that runs, a sea that lives.
const PHOTO_SRC = `#version 300 es
precision highp float; precision highp sampler2D;
uniform vec2 res, shift; uniform float posw, line, t, pos, speed, snowy, yh, wet, rain, D, night, flash, music, calm, lamps, mist, gain, bolt, bass, zc, uc; uniform vec3 amb, tint, haze, wtint, ca, cb; uniform vec3 wave[5]; uniform vec2 sun; uniform vec4 at; uniform float band[24]; uniform sampler2D plate, ground, light, mask, curve, field, wall, sides;
out vec4 Out;
const float HZ0 = 318., F = 930., CAM = 2.05;
#if LAND == 3
const float HALF = 9.9, LANE = 1.63;
#else
const float HALF = 3.9, LANE = 1.9;
#endif
float hash(vec2 p){ p = fract(p * vec2(123.34, 456.21)); p += dot(p, p + 45.32); return fract(p.x * p.y); }
float noise(vec2 p){ vec2 i = floor(p), f = fract(p); f = f * f * (3. - 2. * f); return mix(mix(hash(i), hash(i + vec2(1, 0)), f.x), mix(hash(i + vec2(0, 1)), hash(i + vec2(1, 1)), f.x), f.y); }
float asinh1(float x){ return log(x + sqrt(x * x + 1.)); }
vec3 P(vec2 p, float l){ return textureLod(plate, p / vec2(1280., 720.), l).rgb; }
float level(float x){ x = clamp(x, 0., .999) * 23.; float v = 0.; for (int i = 0; i < 24; i++) v += band[i] * max(0., 1. - abs(float(i) - x)); return v; }
vec4 M(vec2 p){ return textureLod(mask, p / vec2(1280., 320.), 0.); }
vec3 sky(vec2 px){
	vec2 p = px - shift; vec4 m = M(p); float d = m.r, a = fract(t / 52.), b = fract(a + .5), w = abs(2. * a - 1.); w = w * w * (3. - 2. * w); vec2 v = vec2(46., -2.) * (.30 + .9 * (1. - clamp(p.y / 318., 0., 1.))) * d;
	vec3 c = d > .004 ? mix(P(p - v * (a - .5), 0.), P(p - v * (b - .5), 0.), w) : P(p, 0.);
	if (LAND == 0 && night > .5 && m.b > .01) { // northern light: curtains wander, with music they jump
		float X = p.x / 1280., lv = level(abs(fract(X * 1.8) * 2. - 1.)), ray = noise(vec2(X * 34. + t * .22, t * .35)) * .6 + noise(vec2(X * 90. - t * .3, t * .7)) * .4, wave = noise(vec2(X * 3. - t * .06, t * .08)), k = mix(.62 + .5 * ray + .35 * wave, .35 + .7 * ray + 2.1 * lv, music * (1. - calm * .5)); c *= 1. + m.b * (k - 1.) * .9; }
	else if (LAND == 2 && m.b > .01) { // windows of the towers: with music each tower fills up and falls again
		float id = floor(p.x / 31.), lv = level(fract(id * .381)), h = (HZ0 - p.y) / 190., on = smoothstep(lv * 1.15 + .10, lv * 1.15 + .02, h); c *= mix(1., mix(mix(.6, .26, night), 1.3, on), m.b * music); }
	c += m.g * vec3(.92, .97, 1.) * (.55 + .45 * sin(t * (1.2 + 3. * hash(floor(p / 6.))) + 40. * hash(floor(p / 6.) + 3.))) * (1. - d * .0) * .62;
	if (music > .01) {
		vec2 o = vec2(640., 330.) - p; float r = length(o), an = atan(o.x, max(o.y, .001)); vec3 li = vec3(0.);
		for (int i = 0; i < 7; i++) { float k = float(i) - 3., v = band[i * 3 + 1], w = .030 + .018 * v, a = an - k * .36 - .10 * sin(t * (.34 + .05 * k) + k * 2.1); li += mix(ca, cb, mod(float(i), 2.)) * exp(-a * a / (w * w)) * v * v; }
		c += li * music * smoothstep(10., 70., r) * exp(-r / mix(260., 420., bass)) * mix(.34, 1.05, max(night, lamps * .6)) * (1. - calm * .35);
		c += mix(ca, cb, .5) * exp(-r / 150.) * bass * music * mix(.10, .34, night) * (1. - calm * .5);
	}
	c += vec3(.5, .58, .72) * flash * (.10 + .30 * d); c *= tint; float up = clamp(p.y / 318., 0., 1.); return mix(c, haze, mist * mix(.72, 1., smoothstep(.2, 1., up)) * (mist > .5 ? 1. : smoothstep(.35, 1., up)));
}
// Water: the picture itself, carried towards the viewer in two turns that melt into each other, and moved by small waves.
vec3 far1(vec2 px, float high, float len, float own, float wob){
	float dy = max(px.y - yh, .7), z = (CAM + high) * F / dy, u = (px.x - shift.x - 640.) * z / F; vec2 W = vec2(u, z + pos); float foot = z * z / ((CAM + high) * F);
	vec2 n = vec2(0.); if (wob > 0.) { float a = 1., f = .55; for (int i = 0; i < 4; i++) { float k = smoothstep(.9 / f, .2 / f, foot); n += a * k * (vec2(noise(W * vec2(f, f * 1.6) + vec2(t * .55, t * .8) * (1. + float(i) * .4)), noise(W * vec2(f, f * 1.6) + vec2(17. - t * .5, t * .7))) - .5); f *= 2.1; a *= .62; } }
	float run = (pos + own * t) / len, a = fract(run), b = fract(run + .5), w = abs(2. * a - 1.); w = w * w * (3. - 2. * w);
	vec2 p0 = vec2(640. + u * F / z, 318. + (CAM + high) * F / z), dis = n * wob * vec2(5., 2.4) * clamp(dy / 60., .12, 1.);
	float z1 = z + a * len, z2 = z + b * len; vec2 p1 = vec2(640. + u * F / z1, 318. + (CAM + high) * F / z1) + dis, p2 = vec2(640. + u * F / z2, 318. + (CAM + high) * F / z2) + dis * vec2(-1., 1.);
	vec3 low = P(p0, 4.6), r1 = P(p1, 0.) / max(P(p1, 4.6), .02), r2 = P(p2, 0.) / max(P(p2, 4.6), .02), r = mix(r1, r2, w); float soft = 1. / sqrt(w * w + (1. - w) * (1. - w)); r = 1. + (r - 1.) * mix(1., soft, .75);
	vec3 still = P(p0 + dis, 0.); return mix(still, low * clamp(r, 0., 3.), smoothstep(3., 26., dy));
}
vec2 rings(vec2 p){ vec2 g = vec2(0.); for (int k = 0; k < 2; k++) { vec2 q = p * (k == 0 ? 3.1 : 5.3) + float(k) * 7.7, id = floor(q); float ph = t * 1.5 + hash(id) * 9., a = fract(ph); vec2 c = fract(q) - .5 - .5 * (vec2(hash(id + floor(ph)), hash(id + 5. + floor(ph))) - .5); float d = length(c), r = a * .42; g += c / (d + .01) * sin((d - r) * 42.) * smoothstep(.09, .0, abs(d - r)) * (1. - a); } return g; }
vec3 gl(float u, float z){
#if LAND == 3
	return amb;
#else
	 float yp = 318. + CAM * F / z; return textureLod(light, vec2((asinh1(u / 3.) / asinh1(20.) + 1.) * .5 * 63. / 64. + .5 / 64., sqrt(clamp((yp - 320.) / 400., 0., 1.)) * 63. / 64. + .5 / 64.), 0.).rgb * gain;
#endif
}
vec3 veil(vec3 c, float z){ return mix(c * tint, haze, (1. - exp(-pow(z / D, 1.25))) * .96) + vec3(.5, .58, .72) * flash * .07; }
#if LAND == 3
// The houses on both sides of the avenue: one long photograph of facades, every house in its own colour.
// Choices instead of tables: some graphics drivers fail on a table that is read with a computed index.
const float LONG = 47.4;
float edgeOf(int i){ return i == 0 ? 0. : i == 1 ? .2616 : i == 2 ? .4987 : i == 3 ? .7540 : 1.; }
float roofOf(int i){ return i == 2 ? 15.5 : 18.2; }
vec3 signOf(float k){ return k < 1. ? vec3(.16, .24, .46) : k < 2. ? vec3(.10, .33, .26) : k < 3. ? vec3(.55, .13, .14) : k < 4. ? vec3(.70, .46, .12) : k < 5. ? vec3(.20, .21, .23) : k < 6. ? vec3(.86, .85, .82) : k < 7. ? vec3(.08, .38, .46) : vec3(.62, .28, .10); }
int house(float f){ return f < .2616 ? 0 : f < .4987 ? 1 : f < .7540 ? 2 : 3; }
vec3 paintOf(float id){ return mix(vec3(.93, .98, 1.05), vec3(1.07, 1.00, .92), hash(vec2(id, 3.))) * mix(.88, 1.08, hash(vec2(id, 8.))); }
vec3 airOf(vec3 o, float z){ return mix(o * wtint, haze, (1. - exp(-pow(z / D, 1.25))) * .96) + vec3(.5, .58, .72) * flash * .10; }
vec4 houses(vec2 px, float blur, int many){
	float cx = clamp(px.x, 0., 1279.) / 4.; vec2 iz = mix(texelFetch(sides, ivec2(clamp(int(cx), 0, 319), 0), 0).rg, texelFetch(sides, ivec2(clamp(int(cx) + 1, 0, 319), 0), 0).rg, fract(cx)); int side = iz.r > iz.g ? 0 : 1; // in a bend the outer houses reach across the middle
	 float q = side == 0 ? iz.r : iz.g, dir = side == 0 ? 1. : -1.; if (q < .0034) return vec4(0.);
	float z = 1. / q, away = side == 0 ? 18.23 : 14.97, h = CAM - (px.y - yh) * z / F; if (h < -.03 || h > 25.) return vec4(0.); float run = (side == 0 ? posw + z + 17. : 11850. - posw - z) / LONG, rep = floor(run), f0 = run - rep, m = mod(rep, 2.) > .5 ? 1. : 0., f = m > .5 ? 1. - f0 : f0; int hs = house(f); float id = float(hs) + rep * 4. + float(side) * 977.;
	float px1 = 1280. / res.x, along = min(z * z / (F * away) * px1 + speed * .011, 14.) / LONG; vec2 T = vec2(max(h, .02) / 26., f), dx = vec2(z / F / 26. * px1 * .8 * blur, 0.), dy = vec2(0., along);
	vec4 c = vec4(0.); float nk = float(many); for (int k = 0; k < many; k++) c += textureGrad(wall, T + dy * ((float(k) + hash(gl_FragCoord.xy + float(k))) / nk - .5), dx, dy / (nk - 1.) * blur); c /= nk; vec3 o = c.rgb; float solid = smoothstep(.10, .42, c.a), lit = clamp((c.a - .52) * 2.2, 0., 1.);
	vec4 back = vec4(0.);
	if (solid < .98) { // above a low roof the bare side of the higher house behind it may show
		float d = 9.; for (int i = 0; i < 5; i++) { float e = m > .5 ? 1. - edgeOf(i) : edgeOf(i), g = (e - f0) * dir; if (g > 1e-4) d = min(d, g); }
		if (d < 2.) { float z2 = z + d * LONG, h2 = CAM - (px.y - yh) * z2 / F, u2 = away * (z2 / z - 1.), r2 = run + dir * (d + .004), p2 = floor(r2), f2 = r2 - p2; if (mod(p2, 2.) > .5) f2 = 1. - f2; int hb = house(f2); if (h2 < roofOf(hb) - .1 && u2 < 13.) { float id2 = float(hb) + p2 * 4. + float(side) * 977., gr = .9 + .2 * noise(vec2(u2 * .7, h2 * .5) + id2); vec3 b = mix(vec3(.60, .55, .48), vec3(.62, .57, .52), hash(vec2(id2, 5.))) * paintOf(id2) * gr * mix(1., .30, night) * mix(.7, .92, float(side)) * (lamps > .3 && night < .5 ? .62 : 1.); back = vec4(airOf(b * (wet > .1 ? .86 : 1.), z2), 1.); } }
		if (solid < .02) return back;
	}
	float h1 = hash(vec2(id, 3.)), h2 = hash(vec2(id, 8.)), g = dot(o, vec3(.33)), mx = max(o.r, max(o.g, o.b)), sat = (mx - min(o.r, min(o.g, o.b))) / max(mx, .02), shop = step(h, 2.75);
	float board = step(2.72, h) * step(h, 3.72) * smoothstep(.30, .16, abs(sat - mix(.0, .24, night)) + .02) * smoothstep(mix(.62, .40, max(night, lamps * .6)), mix(.74, .52, max(night, lamps * .6)), g) * step(.22, h2); if (board > 0.) { vec3 k = signOf(hash(vec2(id, 21.)) * 7.99); o = mix(o, k * g * 1.25, board); if (night > .5 || lamps > .3) o *= 1. + .7 * board; if (music > .01) o += board * mix(ca, cb, step(.5, h1)) * pow(band[int(mod(id * 5., 24.))], 1.5) * music * mix(.35, .95, max(night, lamps * .7)) * (1. - calm * .5); }
	o *= mix(paintOf(id), vec3(1.), max(lit, shop * .7));
	// lamps behind the windows: every house its own evening, with music the floors light up like a scale
	if (night > .5 || lamps > .3) { float lv = level(fract(id * .381)), on = smoothstep(lv * 21. + 3.2, lv * 21. + 1., h); o = mix(o, o * mix(vec3(1.), vec3(.86, 1.02, 1.45), step(.70, h2) * shop), lit); o *= mix(1., mix(1., .16, step(.84, h1)), shop * lit); float k = mix(mix(.16, 1.75, on), .72 + .7 * band[int(mod(id, 6.))], shop); o = mix(o, o * (.35 + 1.5 * mix(ca, cb, step(.5, h1))), on * lit * (1. - shop) * music * .45); o *= mix(1., k, lit * music * (1. - calm * .5)); o += o * lit * .30 * mix(.4, 1., night); }
	o *= mix(1., (side == 0 ? sun.x : sun.y), 1. - lit) * mix(.86, 1., smoothstep(0., 1.6, h)) * (1. + vec3(1., .78, .48) * lamps * mix(.10, .32, night) * exp(-pow((h - 4.) / 5., 2.)) * exp(-pow((fract((pos + z) / 36. + .5) - .5) * 36. / 9., 2.)) * (1. - lit)); if (wet > .1) o *= .88;
	return vec4(mix(back.rgb, airOf(o, z), mix(1., solid, back.a)), max(solid, back.a));
}
#endif
vec3 floor1(vec2 px){
	float q = clamp((px.y - yh) / (720. - yh), 2e-5, 1.), i = pow(q, .4545) * 127.; int a = int(i); vec2 A = mix(texelFetch(curve, ivec2(a, 0), 0).rg, texelFetch(curve, ivec2(min(a + 1, 127), 0), 0).rg, fract(i));
	float z = 1. / max(A.x, 1e-4), s = pos + z, u = (px.x - 640. - A.y) / (F * A.x), au = abs(u); vec2 W = vec2(u, s);
	float right = LAND == 1 ? HALF + 2.75 + .5 * noise(vec2(s * .7, 3.)) : LAND == 2 ? 4.9 : 1e5;
	if (u > right || (LAND == 2 && -u > right)) { vec3 w = far1(px, LAND == 2 ? 13. : 6., LAND == 2 ? 20. : 12., .5, 1.); if (rain > .1) w *= .92 + .16 * noise(px * vec2(.9, 2.2) + t * 9.); return veil(w, z * (LAND == 2 ? 2. : 1.8)); }
	// the running road
	float uu = u > at.y ? 2. * at.y - u : u; vec2 T = vec2((uu - at.x) / (at.y - at.x), s / at.z), dx = dFdx(T), dy = dFdy(T); float smear = speed * .011 / at.z; dy.y = sign(dy.y + 1e-9) * (abs(dy.y) + smear);
#if LAND == 3
	T = vec2(u / 6.52 + .5, s / at.z); dx = dFdx(T); dy = dFdy(T); dy.y = sign(dy.y + 1e-9) * (abs(dy.y) + smear);
#endif
	vec3 c = vec3(0.);
#if LAND == 3
	if (au < 9.45)
#endif
	{ for (int k = 0; k < 4; k++) c += textureGrad(ground, T + dy * ((float(k) + hash(gl_FragCoord.xy + float(k))) / 4. - .5), dx, dy / 4.).rgb; c *= .25; } if (wet > .01) { vec3 lo = textureLod(ground, T, 5.2).rgb, me = textureLod(ground, vec2(T.x, .5), 9.).rgb; float k = smoothstep(HALF - .2, HALF + .5, au) * wet; float gr = dot(c, vec3(.33)) / max(dot(lo, vec3(.33)), .02); c = mix(c, vec3(dot(textureLod(ground, vec2(T.x, .1), 7.).rgb, vec3(.33))) * vec3(1.05, 1., .92) * gr, k * .85); } c *= gl(u, z); float mid = noise(W * vec2(1.7, .8) + 9.);
#if LAND == 3
	vec2 a3 = vec2(dFdx(W).x / 8., 0.), b3 = vec2(dFdy(au) / 8., dy.y); if (au > 9.4) { vec2 T3 = vec2(clamp((au - 9.4) / 8., .001, .999), s / at.z); vec3 f3 = vec3(0.); for (int k = 0; k < 4; k++) f3 += textureGrad(field, T3 + vec2(0., dy.y) * ((float(k) + hash(gl_FragCoord.xy + float(k))) / 4. - .5), a3, vec2(b3.x, b3.y / 4.)).rgb; c = f3 * .25 * amb; }
#endif
 c *= .93 + .14 * noise(W * vec2(.35, .11)); 
	float fx = z / F, fz = z * z / (CAM * F) + smear * at.z; float ln = (LAND == 3 ? 0. : 1.) * snowy * clamp((.075 - au) / fx + .5, 0., 1.) * min(1., .165 / fx) * clamp((2. - abs(mod(s, 12.) - 2.)) / max(fz, .02) + .5, 0., 1.);
	if (ln > .003) { vec2 L = vec2((line + u * .75 - at.x) / (at.y - at.x), s / at.z); c = mix(c, textureGrad(ground, L, dx, dy).rgb * gl(3.2, z) * at.w, ln * .92); }
	// beside the road the field runs, further out the picture itself
	if (LAND < 2) { float out1 = max(smoothstep(at.x + 1.0, at.x + .12, u + .5 * (mid - .5)), smoothstep(at.y - .9, at.y - .05, u + .5 * (mid - .5))); if (out1 > 0.) { vec2 T2 = vec2(u < 0. ? clamp((u + 14.) / 9.5, 0., .995) * .5 : .5 + clamp((u - 4.5) / 9.5, .005, 1.) * .5, s / at.z), e = vec2(1. / 19., 1. / at.z), d1 = dFdx(W) * e, d2 = dFdy(W) * e; d2.y = sign(d2.y + 1e-9) * (abs(d2.y) + smear); vec3 f = vec3(0.); for (int k = 0; k < 4; k++) f += textureGrad(field, T2 + d2 * ((float(k) + hash(gl_FragCoord.xy + float(k))) / 4. - .5), d1, d2 / 4.).rgb; f *= .25 * gl(u, z); float o2 = smoothstep(11., 13.6, au); if (o2 > 0.) f = mix(f, far1(px, 0., 9., 0., 0.), o2); c = mix(c, f, out1); } }
	float road = clamp((HALF + .2 + .1 * (mid - .5) - au) / max(fx * 1.5, .07) + .5, 0., 1.);
	if (wet > .01) {
		float trk = exp(-pow((abs((LAND == 3 ? mod(au, 3.26) - 1.63 : au - LANE)) - .78) / .30, 2.)), pud = smoothstep(.47, .60, noise(W * vec2(.55, .13) + 20.) * .70 + .20 * trk + .16 * mid), side = 1. - road; pud = mix(pud, smoothstep(.60, .70, noise(W * vec2(.8, .5) + 40.) * .8 + .2 * mid), side);
		vec2 rg = rain > .1 && fz < .09 ? rings(W) * smoothstep(.09, .01, fz) * rain : vec2(0.); float g = dot(c, vec3(.33)), rough = (1. - pud) * (g - .25) * .10 + (mid - .5) * .03 * (1. - pud); c *= mix(1., mix(.80, .55, pud), wet * mix(.7, 1., road));
		float up = (px.y - yh), fr = .05 + .95 * pow(1. - CAM / sqrt(z * z + CAM * CAM), 3.6); vec2 m = vec2(px.x - shift.x + rg.x * 22. + rough * 200., 318. - up * (.85 + rg.y * 1.2) - 6. - abs(rough) * 260.); vec3 r = mix(P(clamp(m, vec2(4.), vec2(1276., 314.)), 3.4), P(clamp(m, vec2(4.), vec2(1276., 314.)), 1.8), pud); r = mix(r, haze / max(tint, vec3(.02)), mist * .6); 
#if LAND == 3
		if (fr * wet * mix(.42, 1.05, pud) * mix(.5, 1., road) > .05) { vec4 w = houses(vec2(px.x + rg.x * 22. + rough * 160., yh - up * (.92 + rg.y * 1.1) - 1. - abs(rough) * 120.), mix(9., 3., pud), 2); r = mix(r, w.rgb / max(tint, vec3(.02)), w.a * .8); }
#endif
		
		c = mix(c, r * vec3(.94, .97, 1.), clamp(fr * wet * mix(.42, 1.05, pud) * mix(.5, 1., road), 0., .9));
	}
	vec3 add = vec3(0.); float beam = lamps * smoothstep(7.4, 12.5, z) * exp(-z / 26.) * exp(-pow((u - uc) / (1.05 + z * .062), 2.)); add += vec3(1., .93, .80) * beam * mix(.5, 4.6, night);
	if (LAND >= 2 && lamps > .2) { float ds = (fract(s / 36. + .5) - .5) * 36., p2 = exp(-ds * ds / 46.) * (LAND == 3 ? exp(-pow((au - 7.6) / 4.6, 2.)) * 1.05 : exp(-pow((u - 2.7) / 2.6, 2.)) + exp(-pow((u + 2.7) / 2.6, 2.))); add += vec3(1., .78, .48) * p2 * lamps * mix(.25, 1.7, night); }
	vec3 neon = vec3(0.);
	if (music > .01) {
		float rd = smoothstep(HALF + .9, HALF - .3, au), dim = 1. - calm * .30, dk = mix(.42, 1., max(night, lamps * .75)), m = band[int(mod(floor(s / 8.), 24.))];
		neon += mix(ca, cb, mod(floor(s / 8.), 2.)) * exp(-pow((au - HALF - .8) / 1.2, 2.)) * m * m * mix(.42, .85, max(night, lamps * .75));
		vec2 q = vec2((u - uc) * .92, z - zc - 1.6); float far2 = length(q);
		for (int i = 0; i < 5; i++) { float w = .30 + wave[i].x * .055, e = far2 - wave[i].x; neon += mix(ca, cb, wave[i].z) * (exp(-e * e / (w * w)) + .35 * exp(-max(-e, 0.) / (w * 5.)) * step(e, 0.)) * wave[i].y * rd; }
		vec2 b = max(abs(vec2(u - uc, z - zc - 1.9)) - vec2(.78, 1.9), 0.); neon += mix(ca, cb, .25) * exp(-dot(b, b) / .32) * (.30 + 1.5 * bass * bass) * .9;
		neon *= music * dim * dk;
	}
	return veil(c * (1. + add) + neon * (.12 + 1.6 * dot(c, vec3(.33))) , z);
}
// The concrete wall on both sides of the bridge.
#if LAND == 2
vec4 wallOf(vec2 px){
	vec2 iz = texelFetch(sides, ivec2(clamp(int(px.x / 4.), 0, 319), 0), 0).rg; vec2 iz2 = texelFetch(sides, ivec2(clamp(int(px.x / 4.) + 1, 0, 319), 0), 0).rg; iz = mix(iz, iz2, fract(px.x / 4.)); int side = px.x < 640. + shift.x ? 0 : 1; float q = side == 0 ? iz.r : iz.g; if (q < .0045) return vec4(0.);
	float z = 1. / q, h = CAM - (px.y - yh) * z / F; if (h < -.01 || h > .915) return vec4(0.); float s = pos + z; vec2 T = vec2(1. - h / .915, s / at.z), dx = vec2(dFdx(T.x), 0.), dy = vec2(0., (abs(dFdx(s)) + speed * .011) / at.z); vec3 c = vec3(0.); for (int k = 0; k < 5; k++) c += textureGrad(wall, T + dy * ((float(k) + hash(gl_FragCoord.xy + float(k))) / 5. - .5), vec2(.6 / (F / z), 0.) / .915, dy / 5.).rgb; c *= .2;
	c *= textureLod(light, vec2(side == 0 ? .5 / 64. : 63.5 / 64., sqrt(clamp((CAM * F / z - 2.) / 400., 0., 1.)) * 63. / 64. + .5 / 64.), 0.).rgb * gain; float ds = (fract(s / 36. + .5) - .5) * 36.; c *= 1. + vec3(1., .78, .48) * exp(-ds * ds / 40.) * lamps * mix(.15, 1.3, night); if (wet > .1) c *= .80; float a = smoothstep(.915, .905, h); return vec4(veil(c, z), a);
}
#endif
void main(){ vec2 px = vec2(gl_FragCoord.x / res.x * 1280., (1. - gl_FragCoord.y / res.y) * 720.); vec3 c; 
#if LAND == 3
	// what stands behind a house is not drawn
	vec4 w = houses(px, 1., 4); if (w.a > .99) c = w.rgb; else { c = px.y > yh ? floor1(px) : sky(px); c = mix(c, w.rgb, w.a); }
#else
	c = px.y > yh ? floor1(px) : sky(px);
#endif
#if LAND == 2
	if (px.y > yh) { vec4 w = wallOf(px); c = mix(c, w.rgb, w.a); }
#endif
	 Out = vec4(c + (hash(gl_FragCoord.xy + fract(t)) - .5) / 90., 1.); }`;
const WAVES = new Float32Array(15);
const LANDS_NO = { forest: 0, coast: 1, city: 2, street: 3 };
class Photo {
	constructor(canvas) {
		const gl = this.gl = canvas.getContext('webgl2', { alpha: false, antialias: false, preserveDrawingBuffer: false, powerPreference: 'high-performance' }); this.cv = canvas; this.tex = {}; const sh = (type, src) => { const s = gl.createShader(type); gl.shaderSource(s, src); gl.compileShader(s); if (!gl.getShaderParameter(s, gl.COMPILE_STATUS)) throw new Error(gl.getShaderInfoLog(s)); return s; };
		// Every landscape has a program of its own: a small one is ready sooner and draws faster.
		this.programs = {}; this.program = (land) => {
			if (this.programs[land]) return this.programs[land];
			const p = gl.createProgram(); gl.attachShader(p, sh(gl.VERTEX_SHADER, '#version 300 es\nlayout(location=0) in vec2 a;void main(){gl_Position=vec4(a,0.,1.);}')); gl.attachShader(p, sh(gl.FRAGMENT_SHADER, PHOTO_SRC.replace('#version 300 es\n', '#version 300 es\n#define LAND ' + LANDS_NO[land] + '\n'))); gl.linkProgram(p); if (!gl.getProgramParameter(p, gl.LINK_STATUS)) throw new Error(gl.getProgramInfoLog(p)); gl.useProgram(p);
			const u = new Proxy({}, { get: (o, n) => n in o ? o[n] : (o[n] = gl.getUniformLocation(p, n)) }); ['curve', 'plate', 'ground', 'light', 'mask', 'field', 'wall', 'sides'].forEach((n, i) => gl.uniform1i(u[n], i)); return this.programs[land] = { p, u };
		};
		gl.bindBuffer(gl.ARRAY_BUFFER, gl.createBuffer()); gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([-1, -1, 3, -1, -1, 3]), gl.STATIC_DRAW); gl.enableVertexAttribArray(0); gl.vertexAttribPointer(0, 2, gl.FLOAT, false, 0, 0); this.an = gl.getExtension('EXT_texture_filter_anisotropic');
		this.own = [0, 7].map(i => { const x = gl.createTexture(); gl.activeTexture(gl.TEXTURE0 + i); gl.bindTexture(gl.TEXTURE_2D, x); for (const k of [gl.TEXTURE_MIN_FILTER, gl.TEXTURE_MAG_FILTER]) gl.texParameteri(gl.TEXTURE_2D, k, gl.NEAREST); return x; }); this.cur = new Float32Array(256); this.side = new Float32Array(640); this.none = gl.createTexture(); gl.activeTexture(gl.TEXTURE5); gl.bindTexture(gl.TEXTURE_2D, this.none); gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, 1, 1, 0, gl.RGBA, gl.UNSIGNED_BYTE, new Uint8Array(4));
	}
	// Pictures of scenes that are over leave the memory of the graphics chip.
	keep(keys) { for (const k in this.tex) if (!keys.includes(k)) { this.gl.deleteTexture(this.tex[k]); delete this.tex[k]; } }
	bind(unit, key, wrap) {
		const gl = this.gl; gl.activeTexture(gl.TEXTURE0 + unit); if (!key) return gl.bindTexture(gl.TEXTURE_2D, this.none); if (this.tex[key]) return gl.bindTexture(gl.TEXTURE_2D, this.tex[key]); const x = this.tex[key] = gl.createTexture(); gl.bindTexture(gl.TEXTURE_2D, x); gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, PICS[key]); const flat = unit === 3 || unit === 4; if (!flat) gl.generateMipmap(gl.TEXTURE_2D);
		gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, flat ? gl.LINEAR : gl.LINEAR_MIPMAP_LINEAR); gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_S, unit === 2 && key === 'street_ground' ? gl.REPEAT : unit === 1 || unit === 4 ? gl.MIRRORED_REPEAT : gl.CLAMP_TO_EDGE); gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_T, unit === 2 || unit > 4 ? gl.REPEAT : gl.CLAMP_TO_EDGE); if (this.an && (unit === 2 || unit > 4)) gl.texParameterf(gl.TEXTURE_2D, this.an.TEXTURE_MAX_ANISOTROPY_EXT, 4);
	}
	draw(V, s, x, y) {
		const gl = this.gl, { p, u } = this.program(V.land), E = V.E; gl.useProgram(p); gl.viewport(0, 0, this.cv.width, this.cv.height); const yh = HZ + y;
		for (let i = 0; i < 128; i++) { const q = Math.max(2e-5, (i / 127) ** 2.2), h = q * (H - yh); let z = CAM * F / h; for (let j = 0; j < 4; j++) z = Math.max(1.2, (CAM - high(Math.min(z, FAR))) * F / h); this.cur[i * 2] = 1 / z; const zc = Math.min(z, FAR); this.cur[i * 2 + 1] = (road(zc) * z / zc - LANE - s.cam) * F / z; }
		const put = (i, a, n) => { gl.activeTexture(gl.TEXTURE0 + (i ? 7 : 0)); gl.bindTexture(gl.TEXTURE_2D, this.own[i]); gl.texImage2D(gl.TEXTURE_2D, 0, gl.RG32F, n, 1, 0, gl.RG, gl.FLOAT, a); }; put(0, this.cur, 128);
		if (V.land === 'city' || V.land === 'street') { this.side.fill(0); for (const k of [0, 1]) { const U = (k ? 1 : -1) * (V.land === 'city' ? 4.65 : 16.6); let x0 = null, i0 = 0; for (let i = K; i >= 0; i--) { const z = Z[i], X = W / 2 + (PX[i] - LANE - s.cam + U) * F / z, iz = 1 / z; if (x0 !== null) { const a = Math.min(x0, X), b = Math.max(x0, X); for (let c = Math.max(0, Math.ceil(a / 4)); c <= Math.min(319, Math.floor(b / 4)); c++) this.side[c * 2 + k] = mix(i0, iz, (c * 4 - x0) / (X - x0 || 1)); } x0 = X; i0 = iz; } } put(1, this.side, 320); }
		this.bind(1, E.plate + '_plate'); this.bind(2, E.key + '_ground'); this.bind(3, E.plate + '_light'); this.bind(4, E.plate + '_mask'); this.bind(5, V.land === 'city' ? null : E.key + '_field'); this.bind(6, V.land === 'city' ? 'city_wall' : E.wall ? E.wall.pic : null);
		const G = GROUNDS[E.key], f = { posw: s.pos % 11850, line: G.line || 3.52, t: s.sky, pos: s.pos % 1260, speed: s.v / 3.6, yh, wet: E.wet, rain: E.rain, D: E.D, night: E.night, flash: s.flash, music: s.music, calm: s.calm, lamps: E.lamps, mist: E.mist, snowy: 1 - E.snow, gain: E.gain, bolt: E.bolt }; for (const i in f) gl.uniform1f(u[i], f[i]);
		gl.uniform2f(u.res, this.cv.width, this.cv.height); gl.uniform2f(u.shift, x, y); gl.uniform4f(u.at, G.u0, G.u1, G.L, 1); gl.uniform3f(u.tint, ...E.tint); gl.uniform3f(u.amb, ...(E.hour === 'night' ? [.50, .40, .31] : E.hour === 'dusk' ? [.80, .70, .68] : E.clear ? [1.30, 1.25, 1.17] : [1, 1, 1])); if (E.wall) { gl.uniform3f(u.wtint, ...E.wall.m); gl.uniform2f(u.sun, ...E.wall.sun); } gl.uniform3f(u.haze, ...E.haze.map(v => v / 255)); gl.uniform1fv(u.band, s.bands); gl.uniform1f(u.bass, s.bass); gl.uniform1f(u.zc, s.dist); gl.uniform1f(u.uc, LANE + s.slide); gl.uniform3f(u.ca, ...s.tone[0]); gl.uniform3f(u.cb, ...s.tone[1]); for (let i = 0; i < 5; i++) { const w = s.waves[i]; WAVES.set(w ? [w.d, w.a, w.c] : [-50, 0, 0], i * 3); } gl.uniform3fv(u.wave, WAVES); gl.drawArrays(gl.TRIANGLES, 0, 3);
	}
}
