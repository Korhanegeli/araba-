// The app says hour, weather, speed and sound; this page only draws. See RoadView.java.
{
	const $ = i => document.getElementById(i), cv = $('cv'), g = cv.getContext('2d'), sky = $('sky'), old = $('old'), og = old.getContext('2d'), host = window.BorealHost || { ready() {}, failed() {} };
	const want = { land: 'coast', hour: 'day', air: 'clear', speed: 0, known: false, up: 0, now: null, tone: null, dial: 'plain', bearing: 0, paint: '', plate: '06 BOREAL' };
	let wide = 0, high = 0, pw = 1, ph, V = null, scene = '', turn = 0, cross = 0, last = 0, heardAt = 0, running = false, slow = 0, lag = 34, good = 0, raised = 0, quality = 1, asked = 0, shown = false;
	// ?slow: for a test device without a graphics chip, a few small pictures a second and no giving up
	const patient = location.search === '?slow', PAUSE = patient ? 600 : 30, LEAST = .36;
	S.app = true;
	const fail = e => { running = false; host.failed(String(e && e.message || e).slice(0, 200)); };

	const change = async () => {
		const now = [want.land, want.hour, want.air], key = [...now, want.paint, want.plate].join('|'); if (key === scene) return; scene = key; const me = ++turn;
		try { await load(...now); if (me !== turn) return; CAR.paint = want.paint; CAR.plate = want.plate; const next = build(...now), keep = needs(...now);
			if (V) { old.width = cv.width; old.height = cv.height; og.drawImage(sky, 0, 0, old.width, old.height); og.drawImage(cv, 0, 0); old.style.opacity = 1; cross = 1; }
			const first = !V; V = next; ph.keep(keep); for (const k in PICS) if (!keep.includes(k)) delete PICS[k]; S.puffs = []; S.sprays = []; S.next = 1.6; if (first && !measure()) return fail('too slow'); if (running) tick();
		} catch (e) { if (V && me === turn) scene = ''; else if (!V) fail(e); }
	};
	const size = () => { const r = $('pic').getBoundingClientRect(); pw = r.width || 1; wide = Math.max(0, r.width - innerWidth) / 2; high = Math.max(0, r.height - innerHeight) / 2; const w = Math.round(clamp(r.width * Math.min(2, devicePixelRatio || 1), 640, 1280) * quality); if (cv.width !== w) { cv.width = w; cv.height = Math.round(w * 9 / 16); const s = Math.round(clamp(w * .85, 256, 1152)); sky.width = s; sky.height = Math.round(s * 9 / 16); } };
	const frame = now => {
		if (!running) return; asked = requestAnimationFrame(frame); if (!V || now - last < PAUSE) return; // thirty pictures a second are enough
		const real = now - last, dt = clamp(real / 1000, 0, .1); last = now;
		// A slow phone gets a smaller picture instead of a stuttering one; a very slow one keeps the still.
		if (!patient && real < 4000) { slow += ((real > 48 ? 1 : 0) - slow) * (real > 120 ? .15 : .04); lag += (real - lag) * .08; }
		if (patient) lag = 34; else if (slow > .6 && quality > .4) { quality = Math.max(LEAST, quality - .16); slow = 0; lag = 34; good = 0; size(); } else if (quality <= .4 && lag > 220) return fail('too slow');
		// A hitch at the start must not cost the sharp picture for good.
		else if (quality < 1 && raised < 3 && slow < .02 && ++good > 450) { quality = Math.min(1, quality + .16); good = 0; raised++; size(); }
		if (now - heardAt > 600) S.heard = null; S.known = want.known ? 1 : 0; S.left = wide / pw * W; S.up += ((want.up + high) / pw * W - S.up) * Math.min(1, dt * 7);
		if (want.bearing !== S.seen) { const d = ((want.bearing - S.seen) % 360 + 540) % 360 - 180; S.yaw = S.v > 7 && S.seen >= 0 ? d / clamp(S.t - S.seenAt, .5, 1.5) : 0; S.seen = want.bearing; S.seenAt = S.t; } else if (S.t - S.seenAt > 1.6) S.yaw = 0; S.own = want.tone; S.dial = want.dial; S.bearing += (((want.bearing - S.bearing) % 360 + 540) % 360 - 180) * Math.min(1, dt * 2.5); step(dt, want.speed, !!want.now, V); for (const c of TRAFFIC) { c.s -= c.v * dt; if (c.s - S.pos < -8 || c.s - S.pos > 420) c.s = S.pos + 250 + rnd(S.t, c.c) * 150; }
		g.setTransform(cv.width / W, 0, 0, cv.height / H, 0, 0); draw(g, V); ph.draw(V, S, ox, oy); card.move();
		if (cross > 0) { cross = Math.max(0, cross - dt * 1.2); old.style.opacity = soft(0, 1, cross); if (!cross) old.width = old.height = 1; }
		if (!shown) { shown = true; $('box').classList.add('on'); host.ready(); }
	};
	// How strong is the phone? Measured with a tiny picture, before a slow one is kept busy for seconds.
	const measure = () => {
		if (patient) { quality = LEAST; size(); return true; }
		const w = sky.width, h = sky.height, one = new Uint8Array(4), shoot = () => { ph.draw(V, S, 0, 0); ph.gl.readPixels(0, 0, 1, 1, ph.gl.RGBA, ph.gl.UNSIGNED_BYTE, one); };
		sky.width = 160; sky.height = 90; draw(g, V); shoot(); let best = 1e9; for (let i = 0; i < 3; i++) { const a = performance.now(); shoot(); best = Math.min(best, performance.now() - a); } sky.width = w; sky.height = h;
		const whole = best * w * h / 14400; if (whole * LEAST * LEAST > 80) return false; while (quality > .4 && whole * quality * quality > 40) quality = Math.max(LEAST, quality - .16); size(); return true;
	};
	const tick = () => { cancelAnimationFrame(asked); last = performance.now() - 34; asked = requestAnimationFrame(frame); };

	window.borealRoad = {
		set(o) { Object.assign(want, o); change(); },
		// what plays: { title, by, from, cover, long, spot, tone: [colour, colour] }, or null
		now(o) { want.now = o; want.tone = o && o.tone || null; card.set(o); },
		// 24 values as two hexadecimal digits each
		bands(s) { const h = S.heard || new Float32Array(24); for (let i = 0; i < 24; i++) h[i] = parseInt(s.substr(i * 2, 2), 16) / 255; S.heard = h; heardAt = performance.now(); },
		run(on) { if (running === on) return; running = on; if (on) tick(); else cancelAnimationFrame(asked); }
	};
	try { ph = new Photo(sky); if (!ph.gl) throw new Error('no WebGL 2'); sky.addEventListener('webglcontextlost', () => fail('context lost')); addEventListener('resize', size); size(); for (let i = 0; i < 40; i++) step(1 / 30, 0, false, { sunny: 0, E: lookOf('coast', 'day', 'clear') }); } catch (e) { fail(e); }
	host.loaded && host.loaded();
}
