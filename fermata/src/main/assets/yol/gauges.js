// The speed. It appears when the car moves and leaves the middle of the picture free.
const INKS = 'rgba(244,248,250,', pen = (g, size, weight = 700) => { g.font = `${weight} ${size}px Roboto, sans-serif`; };
const word = (g, t, x, y, size, o = {}) => { pen(g, size, o.w || 700); g.textAlign = o.al || 'center'; g.textBaseline = o.b || 'alphabetic'; g.fillStyle = o.c || '#ffffff'; if (o.sh !== 0) { g.shadowColor = 'rgba(0,12,14,.75)'; g.shadowBlur = o.sh || 10; } g.fillText(t, x, y); g.shadowBlur = 0; return g.measureText(t).width; };
const shadeCorner = (g, x, y, rx, ry, a) => { g.save(); g.translate(x, y); g.scale(rx, ry); const r = g.createRadialGradient(0, 0, 0, 0, 0, 1); r.addColorStop(0, `rgba(3,12,14,${a})`); r.addColorStop(.55, `rgba(3,12,14,${a * .55})`); r.addColorStop(1, 'rgba(3,12,14,0)'); g.fillStyle = r; g.fillRect(-1, -1, 2, 2); g.restore(); };
const GAUGES = {
	// a number and a thin line in the lower left corner (number 6, chosen on 27 Dec 2026)
	plain: (g, V, v, a) => {
		g.save(); g.translate(S.left, -S.up); g.globalAlpha = a; shadeCorner(g, 60, 690, 470, 250, .8); const t = String(Math.round(v)), x = 44, w = word(g, t, x, 652, 118, { al: 'left' }); word(g, 'km/s', x + w + 12, 652, 27, { al: 'left', w: 500, c: INKS + '.88)' }); g.lineCap = 'round'; g.lineWidth = 7; g.strokeStyle = 'rgba(255,255,255,.22)'; g.beginPath(); g.moveTo(x + 4, 682); g.lineTo(x + 304, 682); g.stroke(); const e = x + 4 + 300 * clamp(v / 180); g.strokeStyle = grad(g, x, 0, x + 304, 0, [[0, '#46c98a'], [.5, '#a4f5c6'], [1, '#ffdc92']]); g.beginPath(); g.moveTo(x + 4, 682); g.lineTo(e, 682); g.stroke(); g.save(); g.globalCompositeOperation = 'lighter'; add(g, GREEN, e, 682, 22, .8 * a); g.restore(); g.globalAlpha = a; g.fillStyle = '#fff'; g.beginPath(); g.arc(e, 682, 6, 0, TAU); g.fill(); g.restore();
	}
};
