package me.aap.fermata.addon.web;

/**
 * Runs inside YouTube Music on the car screen, before the page's own scripts. It tells what plays, how
 * loud the deep to high tones are and what the cover looks like, and passes on the keys of the
 * steering wheel. While the road covers the page it is not painted (the phone gets hot and slow
 * otherwise). It reads the page's lists with their pictures for the large car screen, and presses what
 * was chosen there. It changes nothing else on the page, blocks nothing and reads nothing else.
 */
final class MusicPageScript {
	static final String ORIGIN = "https://music.youtube.com";
	static final String PORT = "borealMusicPort";
	static final String NAME = "__borealMusic";

	private MusicPageScript() {
	}

	static String call(String what) {
		return "window." + NAME + "&&" + NAME + "." + what;
	}

	static final String SOURCE = """
			(function(){
			'use strict';
			var port = window.borealMusicPort;
			if (window.top !== window || window.__borealMusic || !port || !port.postMessage) return;
			var send = function(o){ try { port.postMessage(typeof o === 'string' ? o : JSON.stringify(o)); } catch (e) {} };
			var handlers = Object.create(null), ms = navigator.mediaSession;
			if (ms && ms.setActionHandler) {
			  var native = ms.setActionHandler;
			  try { Object.defineProperty(ms, 'setActionHandler', {configurable:true, writable:true, value:function(a, f){
			    if (typeof f === 'function') handlers[a] = f; else delete handlers[a];
			    return native.call(ms, a, f); }}); } catch (e) {}
			} else {
			  // The WebView has no media session: the page only offers its song and keys to one that exists.
			  if (!window.MediaMetadata) window.MediaMetadata = function(o){ o = o || {}; this.title = String(o.title || '');
			    this.artist = String(o.artist || ''); this.album = String(o.album || ''); this.artwork = Array.isArray(o.artwork) ? o.artwork : []; };
			  ms = {metadata:null, playbackState:'none', setPositionState:function(){}, setActionHandler:function(a, f){
			    if (typeof f === 'function') handlers[a] = f; else delete handlers[a]; }};
			  try { Object.defineProperty(navigator, 'mediaSession', {value:ms, configurable:true}); } catch (e) {}
			}
			var one = function(s, r){ return (r || document).querySelector(s); };
			var text = function(n){ return n ? String(n.textContent || '').replace(/\\s+/g, ' ').trim() : ''; };
			var media = function(){ var l = document.querySelectorAll('video,audio'), b = null;
			  for (var i = 0; i < l.length; i++) { if (!l[i].paused) return l[i]; if (!b && l[i].readyState > 0) b = l[i]; }
			  return b; };
			var song = function(){
			  var m = ms.metadata, bar = one('ytmusic-player-bar'), t = m && m.title || text(one('.title', bar || document.createElement('i')));
			  var a = m && m.artist || (bar ? text(one('.byline', bar)).split(/\\s*[\\u2022\\u00b7]\\s*/)[0] : ''), art = '';
			  if (m && m.artwork && m.artwork.length) art = m.artwork[m.artwork.length - 1].src || '';
			  if (!art && bar) { var i = one('img', bar); art = i && i.src || ''; }
			  return {title:String(t).slice(0, 160), by:String(a).slice(0, 160), art:String(art)};
			};

			// ---- the cover, small, and two of its colours
			var artOf = '';
			var hex = function(c){ return '#' + c.map(function(v){ return ('0' + Math.round(Math.max(0, Math.min(255, v))).toString(16)).slice(-2); }).join(''); };
			var toRgb = function(h, s, v){ var f = function(n){ var k = (n + h * 6) % 6; return 255 * (v - v * s * Math.max(0, Math.min(k, 4 - k, 1))); }; return [f(5), f(3), f(1)]; };
			var tones = function(d){
			  var bins = [], i, j;
			  for (i = 0; i < 12; i++) bins.push([0, 0]);
			  for (i = 0; i < d.length; i += 4) {
			    var r = d[i] / 255, g = d[i + 1] / 255, b = d[i + 2] / 255, x = Math.max(r, g, b), n = Math.min(r, g, b), c = x - n;
			    if (c < .12 || x < .2) continue;
			    var h = (x === r ? (g - b) / c + 6 : x === g ? (b - r) / c + 2 : (r - g) / c + 4) % 6 / 6, w = c * x;
			    j = Math.floor(h * 12) % 12; bins[j][0] += w; bins[j][1] += h * w;
			  }
			  var best = function(not){ var k = -1; for (i = 0; i < 12; i++) { var far = not < 0 ? 6 : Math.min(Math.abs(i - not), 12 - Math.abs(i - not));
			    if (far > 1 && bins[i][0] > 0 && (k < 0 || bins[i][0] > bins[k][0])) k = i; } return k; };
			  var a = best(-1); if (a < 0) return null;
			  var b2 = best(a), ha = bins[a][1] / bins[a][0], hb = b2 < 0 || bins[b2][0] < bins[a][0] * .06 ? (ha + .1) % 1 : bins[b2][1] / bins[b2][0];
			  return [hex(toRgb(ha, .62, 1)), hex(toRgb(hb, .58, 1))];
			};
			var cover = function(address){
			  if (address === artOf) return; artOf = address;
			  if (!address) { send({t:'c', data:''}); return; }
			  var i = new Image(); i.crossOrigin = 'anonymous';
			  i.onload = function(){ if (artOf !== address) return; try {
			    var c = document.createElement('canvas'), g = c.getContext('2d'), s = Math.min(i.naturalWidth, i.naturalHeight); c.width = c.height = 256;
			    g.drawImage(i, (i.naturalWidth - s) / 2, (i.naturalHeight - s) / 2, s, s, 0, 0, 256, 256);
			    var data = c.toDataURL('image/jpeg', .84), k = document.createElement('canvas'), q = k.getContext('2d'); k.width = k.height = 24;
			    q.drawImage(c, 0, 0, 24, 24); send({t:'c', data:data, tone:tones(q.getImageData(0, 0, 24, 24).data)});
			  } catch (e) { send({t:'c', data:''}); } };
			  i.onerror = function(){ if (artOf === address) send({t:'c', data:''}); };
			  i.src = address;
			};

			// ---- how loud the tones are; the sound itself stays as it is
			var ctx = null, an = null, src = null, track = null, tapped = null, dead = false, watched = false, timer = 0, f = null, from = [], to = [], peaks = [], last = 0;
			var tap = function(v){
			  if (dead || (tapped === v && track && track.readyState === 'live')) return;
			  try {
			    var A = window.AudioContext; if (!A || !v.captureStream) { dead = true; return; }
			    ctx = ctx || new A(); var l = v.captureStream().getAudioTracks(); if (!l.length) return;
			    if (src) src.disconnect(); track = l[0]; tapped = v; src = ctx.createMediaStreamSource(new MediaStream([track]));
			    if (!an) { an = ctx.createAnalyser(); an.fftSize = 2048; an.smoothingTimeConstant = .5; f = new Float32Array(an.frequencyBinCount);
			      var step = ctx.sampleRate / 2048, k = Math.pow(11000 / 45, 1 / 24), x = 45;
			      for (var i = 0; i < 24; i++, x *= k) { from[i] = Math.max(1, Math.round(x / step)); to[i] = Math.max(from[i], Math.round(x * k / step) - 1); peaks[i] = -75; } }
			    src.connect(an);
			  } catch (e) { dead = true; }
			};
			var levels = function(){
			  var v = media(); if (!v || v.paused) return; tap(v); if (!an) return;
			  if (ctx.state === 'suspended') ctx.resume();
			  an.getFloatFrequencyData(f);
			  var now = performance.now(), dt = Math.min(1, (now - last) / 1000), top = -75, out = [], s = 'b', i, j; last = now;
			  for (i = 0; i < 24; i++) { var m = -200; for (j = from[i]; j <= to[i]; j++) if (f[j] > m) m = f[j];
			    out[i] = m; peaks[i] = Math.max(m, -75, peaks[i] - 2.5 * dt); if (peaks[i] > top) top = peaks[i]; }
			  if (top <= -74) return;
			  for (i = 0; i < 24; i++) { var p = Math.max(peaks[i], -63, top - 38), l = Math.max(0, Math.min(1, 1 + (out[i] - p) / 24));
			    s += ('0' + Math.round(255 * l * l).toString(16)).slice(-2); }
			  send(s);
			};

			// ---- the lists of the page: what is heard again and again, suggestions, own lists, what comes next
			var shown = Object.create(null), sentPics = Object.create(null), picKeys = Object.create(null), picCount = 0, round = 0, serial = 0;
			var keyOf = function(u){ return u ? picKeys[u] || (picKeys[u] = 'k' + (++picCount)) : ''; };
			var words = function(o){ return o ? String(o.simpleText || (o.runs || []).map(function(r){ return r.text; }).join('') || '').replace(/\\s+/g, ' ').trim() : ''; };
			var thumb = function(d){
			  var r = d && (d.thumbnailRenderer || d.thumbnail), t = r && (r.musicThumbnailRenderer ? r.musicThumbnailRenderer.thumbnail : r), l = t && t.thumbnails;
			  return l && l.length ? String(l[l.length - 1].url || '') : ''; };
			var square = function(u){ if (u.indexOf('//') === 0) u = 'https:' + u; return u.replace(/=w\\d+-h\\d+/, '=w320-h320').replace(/=s\\d+/, '=s320'); };
			var tile = function(el, tab){
			  var d = el.data || {}, col = (d.flexColumns || []).map(function(c){ var f = c.musicResponsiveListItemFlexColumnRenderer; return words(f && f.text); });
			  var title = words(d.title) || col[0] || text(one('.title, .song-title', el)), by = words(d.subtitle) || words(d.longBylineText) || col.slice(1).filter(Boolean).join(' \\u2022 ') || text(one('.subtitle, .byline', el));
			  var i = one('img', el), art = thumb(d) || (i && /^(https|data):/.test(i.src) ? i.src : '');
			  var link = one('a[href]', el), id = tab + (++serial); shown[id] = {el:el, href:link ? link.href : ''};
			  return title ? {id:id, title:title.slice(0, 120), by:by.slice(0, 120), art:square(art), on:!!d.selected || el.hasAttribute('selected')} : null;
			};
			var visible = function(q){ return [].slice.call(document.querySelectorAll(q)).filter(function(e){ return !e.closest('[hidden]'); }); };
			var again = /tekrar|yeniden|listen again|dinledi/i;
			var collect = function(tab){
			  var out = [], names = Object.create(null), add = function(els){ els.forEach(function(e){ if (out.length >= 40) return; var x = tile(e, tab); if (!x || names[x.title + x.by]) return; names[x.title + x.by] = 1; out.push(x); }); };
			  var inner = 'ytmusic-two-row-item-renderer,ytmusic-responsive-list-item-renderer', list = function(r){ return [].slice.call(r.querySelectorAll(inner)); };
			  if (tab === 'next') { add([].slice.call(document.querySelectorAll('ytmusic-player-queue-item')).filter(function(e){ return !e.closest('#counterpart-renderer') && !e.closest('[hidden]'); })); return out; }
			  if (tab === 'lists') { visible('ytmusic-grid-renderer').forEach(function(g){ add(list(g)); }); if (!out.length) visible('ytmusic-shelf-renderer').forEach(function(g){ add(list(g)); }); if (!out.length) add(visible('ytmusic-browse-response ytmusic-two-row-item-renderer')); return out; }
			  var shelves = visible('ytmusic-carousel-shelf-renderer'), mine = shelves.filter(function(x){ return again.test(text(one('.title', x))); });
			  (tab === 'again' ? mine : shelves.filter(function(x){ return mine.indexOf(x) < 0; })).forEach(function(x){ add(list(x)); });
			  return out;
			};
			var signed = function(){ try { return !!window.ytcfg.get('LOGGED_IN'); } catch (e) { return !one('a[href*="ServiceLogin"]'); } };
			var goTo = function(id){
			  var here = location.pathname, home = here === '/' || here === '/music'; if (id === 'FEmusic_home' ? home : /^\\/library/.test(here)) return true;
			  var l = document.querySelectorAll('ytmusic-guide-entry-renderer');
			  for (var i = 0; i < l.length; i++) { var n = l[i].data && l[i].data.navigationEndpoint, b = n && n.browseEndpoint; if (b && b.browseId === id) { (one('tp-yt-paper-item', l[i]) || l[i]).click(); return true; } }
			  return false;
			};
			// Pictures one after the other, so that the phone is not kept busy.
			var pictures = function(items, me){
			  var x = items.shift(); if (!x || me !== round) return; var go = function(){ pictures(items, me); };
			  if (!x.art) return go();
			  if (sentPics[x.art]) return go();
			  if (Object.keys(sentPics).length > 100) sentPics = Object.create(null);
			  var i = new Image(), done = false, end = function(){ if (!done) { done = true; go(); } }; i.crossOrigin = 'anonymous';
			  i.onload = function(){ try { var c = document.createElement('canvas'), s = Math.min(i.naturalWidth, i.naturalHeight); c.width = c.height = 280;
			    c.getContext('2d').drawImage(i, (i.naturalWidth - s) / 2, (i.naturalHeight - s) / 2, s, s, 0, 0, 280, 280); sentPics[x.art] = 1; send({t:'p', pic:keyOf(x.art), data:c.toDataURL('image/jpeg', .82)}); } catch (e) {} end(); };
			  i.onerror = end; setTimeout(end, 6000); i.src = x.art;
			};
			var lists = function(tab){
			  var me = ++round, n = 0, last = '', still = 0;
			  if (tab === 'lists') goTo('FEmusic_library_landing'); else if (tab !== 'next' && document.querySelector('ytmusic-guide-entry-renderer')) goTo('FEmusic_home');
			  var look = function(){
			    if (me !== round) return; var out = collect(tab), key = out.map(function(x){ return x.title + x.on; }).join('|');
			    // The page brings more shelves only when it is scrolled.
			    if (tab === 'you' && n < 6) { var b = document.scrollingElement; if (b) b.scrollTop = b.scrollHeight; }
			    if (key !== last) { last = key; still = 0; send({t:'l', tab:tab, signed:signed(), items:out.map(function(x){ return {id:x.id, title:x.title, by:x.by, on:x.on, pic:keyOf(x.art)}; })}); round = ++me; pictures(out.slice(), me); }
			    else if (!key && n === 9) send({t:'l', tab:tab, signed:signed(), items:[]});
			    if (++n < 24 && (!key || ++still < 10)) setTimeout(look, n < 8 ? 500 : 1000);
			  };
			  look();
			};
			var openTile = function(id){
			  var x = shown[id]; if (!x) return; var b = x.el.isConnected && one('ytmusic-play-button-renderer', x.el), a = x.el.isConnected && one('a[href*="watch"], a[href]', x.el);
			  if (b) b.click(); else if (a) a.click(); else if (x.href) location.href = x.href;
			};

			// ---- the first answer of a search that was asked for by voice
			var fold = function(s){ return String(s).toLocaleLowerCase('tr').replace(/\\u0131/g, 'i').normalize('NFD').replace(/[\\u0300-\\u036f]/g, '').replace(/[^a-z0-9]+/g, ' ').trim(); };
			var pick = function(){
			  var card = one('ytmusic-card-shelf-renderer'), rows = document.querySelectorAll('ytmusic-responsive-list-item-renderer'), first = null, i;
			  var link = function(n){ return n && one('a[href*="watch?v="]', n); };
			  var head = card && one('.title a, a.title, .main-card-content-container a', card), who = card ? fold(text(one('.title', card))) : '';
			  if (head && /watch\\?v=/.test(head.href)) return head;
			  for (i = 0; i < rows.length; i++) { var a = link(rows[i]); if (!a) continue; first = first || a;
			    var by = rows[i].querySelectorAll('a[href*="channel/"]'); for (var j = 0; j < by.length; j++) if (who && fold(text(by[j])) === who) return a; }
			  return first;
			};
			var tries = 0, search = function(){
			  if (location.pathname !== '/search') return; var a = pick();
			  if (a) a.click(); else if (++tries < 50) setTimeout(search, 300);
			};

			var tell = function(){
			  var v = media(), s = song(), on = !!v && !v.paused && !v.ended && v.readyState > 1;
			  if (on || s.title) cover(s.title ? s.art : '');
			  send({t:'s', on:on, title:s.title, by:s.by, long:v && isFinite(v.duration) ? Math.round(v.duration) : 0, spot:v ? Math.floor(v.currentTime) : 0});
			};
			var press = function(action, button){
			  if (handlers[action]) { try { handlers[action]({action:action}); return; } catch (e) {} }
			  var b = one('ytmusic-player-bar ' + button); if (b) b.click();
			};
			window.__borealMusic = Object.freeze({
			  play:function(){ var v = media(); if (v) v.play(); else press('play', '#play-pause-button'); },
			  pause:function(){ var v = media(); if (v) v.pause(); },
			  next:function(){ press('nexttrack', '.next-button'); },
			  previous:function(){ press('previoustrack', '.previous-button'); },
			  cover:function(on){ document.documentElement.style.opacity = on ? '0' : ''; },
			  lists:lists,
			  open:openTile,
			  first:function(){ tries = 0; search(); },
			  watch:function(on){ if (watched === on) return; watched = on; clearInterval(timer); if (on) timer = setInterval(levels, 40); }
			});
			['playing', 'pause', 'ended', 'seeked'].forEach(function(e){ document.addEventListener(e, function(){ setTimeout(tell, 60); }, true); });
			setInterval(tell, 1000);
			addEventListener('pagehide', function(){ send({t:'x'}); });
			send({t:'r'});
			})();
			""";
}
