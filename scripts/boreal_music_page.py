"""Test only: a small page in the place of YouTube Music, handed to the WebView of the debug build over
its DevTools port. The real site does not play for the addresses of test servers. The page offers a
song, a cover, a search result and keys the way the real one does, with a beat made in the page.
"""
import base64
import json
import subprocess
import threading
import time
import urllib.request

COVER = ('data:image/svg+xml,<svg xmlns="http://www.w3.org/2000/svg" width="544" height="544">'
         '<rect width="544" height="544" fill="%23101840"/><circle cx="272" cy="230" r="170" fill="%23eb5c3c"/>'
         '<rect y="400" width="544" height="144" fill="%232878dc"/></svg>')
PAGE = '''<!DOCTYPE html><html><head><meta charset="utf-8"><title>Test</title></head>
<body style="background:#111;color:#fff;font:28px sans-serif"><h2>Test page</h2>
<ytmusic-card-shelf-renderer><div class="title"><a href="channel/UC1">Tarkan</a></div></ytmusic-card-shelf-renderer>
<ytmusic-responsive-list-item-renderer><a href="watch?v=AAA">Tarkan reaction</a> <a href="channel/x">Ali</a></ytmusic-responsive-list-item-renderer><br>
<ytmusic-responsive-list-item-renderer><a href="watch?v=BBB">Kuzu Kuzu</a> <a href="channel/UC1">Tarkan</a></ytmusic-responsive-list-item-renderer>
<ytmusic-carousel-shelf-renderer><div class="title">Tekrar dinleyin</div>TILES</ytmusic-carousel-shelf-renderer>
<p id="s"></p><video id="v" loop></video>
<script>
var n = 0, songs = ['Kuzu Kuzu', 'Dudu', '\\u015e\\u0131mar\\u0131k'], v = document.getElementById('v');
(function(){ var r = 22050, l = r * 24, b = new DataView(new ArrayBuffer(44 + l * 2)), i, w = function(o, t){ for (var k = 0; k < t.length; k++) b.setUint8(o + k, t.charCodeAt(k)); };
w(0, 'RIFF'); b.setUint32(4, 36 + l * 2, true); w(8, 'WAVEfmt '); b.setUint32(16, 16, true); b.setUint16(20, 1, true); b.setUint16(22, 1, true); b.setUint32(24, r, true); b.setUint32(28, r * 2, true); b.setUint16(32, 2, true); b.setUint16(34, 16, true); w(36, 'data'); b.setUint32(40, l * 2, true);
for (i = 0; i < l; i++) { var t = i / r, k = (t * 2) % 1; b.setInt16(44 + i * 2, 26000 * (.6 * Math.sin(439 * t) * Math.exp(-k * 6) + .15 * Math.sin(2764 * t * (1 + Math.floor(t) % 4 / 4)) + .08 * (Math.random() - .5) * Math.exp(-(t * 4 % 1) * 9)), true); }
v.src = URL.createObjectURL(new Blob([b.buffer], {type: 'audio/wav'})); })();
function set(){ navigator.mediaSession.metadata = new MediaMetadata({title: songs[n % 3], artist: 'Tarkan', artwork: [{src: COVER}]}); s.textContent = 'plays: ' + songs[n % 3]; }
document.addEventListener('click', function(e){ var a = e.target.closest('a'); if (a && /watch/.test(a.href)) { e.preventDefault(); var k = songs.indexOf(a.textContent); if (k >= 0) n = k; history.pushState({}, '', a.href); set(); v.play(); } });
navigator.mediaSession.setActionHandler('nexttrack', function(){ n++; v.currentTime = 0; set(); });
navigator.mediaSession.setActionHandler('previoustrack', function(){ n += 2; v.currentTime = 0; set(); });
</script></body></html>'''.replace('COVER', json.dumps(COVER)).replace('TILES', ''.join(
    f'<ytmusic-two-row-item-renderer><img width="90" src=\'{COVER}\'><div class="title"><a href="watch?v=T{i}">{t}</a></div>'
    '<div class="subtitle">Tarkan</div></ytmusic-two-row-item-renderer>'
    for i, t in enumerate(('Kuzu Kuzu', 'Dudu', '\u015e\u0131mar\u0131k', 'Yolla', 'Beni \u00c7ok Sev', '\u00d6l\u00fcr\u00fcm Sana'))))


class MusicPage(threading.Thread):
    PORT = 9333

    def __init__(self, package):
        super().__init__(daemon=True)
        self.package, self.on, self.ws, self.count = package, True, None, 0

    def targets(self):
        pid = subprocess.run(['adb', 'shell', 'pidof', self.package], capture_output=True, text=True,
                             timeout=30).stdout.split()
        if not pid:
            return []
        subprocess.run(['adb', 'forward', f'tcp:{self.PORT}', f'localabstract:webview_devtools_remote_{pid[0]}'],
                       capture_output=True, timeout=30)
        try:
            with urllib.request.build_opener(urllib.request.ProxyHandler({})).open(
                    f'http://localhost:{self.PORT}/json', timeout=10) as r:
                return json.load(r)
        except (OSError, ValueError):
            return []

    def attach(self, seconds):
        """Waits until the app opens the site and puts the page there; False if it never does."""
        import websocket
        deadline = time.time() + seconds
        while time.time() < deadline:
            for t in self.targets():
                if 'music.youtube.com' in t.get('url', '') + t.get('title', ''):
                    self.ws = websocket.create_connection(
                        f'ws://localhost:{self.PORT}/devtools/page/{t["id"]}', suppress_origin=True,
                        timeout=2, http_no_proxy=['localhost'])
                    self.send('Fetch.enable', patterns=[{'urlPattern': 'https://music.youtube.com/*'}])
                    self.start()
                    self.send('Page.navigate', url='https://music.youtube.com/search?q=tarkan')
                    return True
            time.sleep(1)
        print('pages seen:', [(t.get('url'), t.get('title')) for t in self.targets()])
        return False

    def ask(self, part, expression):
        """The value of an expression in one of the app's pages, found by a part of its address."""
        import websocket
        for t in self.targets():
            if part in t.get('url', ''):
                ws = websocket.create_connection(f'ws://localhost:{self.PORT}/devtools/page/{t["id"]}',
                                                 suppress_origin=True, timeout=20, http_no_proxy=['localhost'])
                try:
                    ws.send(json.dumps({'id': 1, 'method': 'Runtime.evaluate',
                                        'params': {'expression': expression, 'returnByValue': True}}))
                    while True:
                        m = json.loads(ws.recv())
                        if m.get('id') == 1:
                            return m.get('result', {}).get('result', {}).get('value')
                finally:
                    ws.close()
        return None

    def send(self, method, **params):
        self.count += 1
        self.ws.send(json.dumps({'id': self.count, 'method': method, 'params': params}))

    def run(self):
        import websocket
        while self.on:
            try:
                m = json.loads(self.ws.recv())
            except websocket.WebSocketTimeoutException:
                continue
            except (OSError, ValueError, websocket.WebSocketException):
                return
            if m.get('method') == 'Fetch.requestPaused':
                self.send('Fetch.fulfillRequest', requestId=m['params']['requestId'], responseCode=200,
                          responseHeaders=[{'name': 'content-type', 'value': 'text/html; charset=utf-8'}],
                          body=base64.b64encode(PAGE.encode()).decode())

    def close(self):
        self.on = False
        try:
            self.ws.close()
        except Exception:
            pass
