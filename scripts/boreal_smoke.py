#!/usr/bin/env python3
"""Phone smoke test on an emulator: install, first run, home, setup guide, repair screen, a movie
tile, the YouTube controls, the car screen (previewed on the phone, not Android Auto) and the error
log offer after a forced crash; no other crash.

Usage: boreal_smoke.py APK OUTPUT_DIR. Needs one booted device on adb. Not a car test.
"""
import base64
import re
import subprocess
import sys
import threading
import time
import xml.etree.ElementTree as ET
from pathlib import Path

PKG = 'me.app.fermataX.auto.boreal.debug'
RES = Path(__file__).resolve().parent.parent / 'fermata/src/main/res'
WEB_RES = RES.parents[3] / 'modules/web/src/main/res'
apk, out = sys.argv[1], Path(sys.argv[2])
out.mkdir(parents=True, exist_ok=True)


def adb(*args, check=True, binary=False):
    p = subprocess.run(['adb', *args], capture_output=True, timeout=300)
    if check and p.returncode != 0:
        raise SystemExit(f'adb {" ".join(args)} failed: {p.stderr.decode(errors="replace")}')
    return p.stdout if binary else p.stdout.decode(errors='replace')


def labels(file, key, res=RES):
    """The English and Turkish text of a string resource."""
    found = set()
    for folder in ('values', 'values-tr'):
        for node in ET.parse(res / folder / file).getroot().iter('string'):
            if node.get('name') == key:
                found.add(''.join(node.itertext()).replace('\\', ''))
    assert found, key
    return found


def nodes():
    for _ in range(5):
        adb('shell', 'rm', '-f', '/sdcard/ui.xml', check=False)
        adb('shell', 'uiautomator', 'dump', '/sdcard/ui.xml', check=False)
        text = adb('shell', 'cat', '/sdcard/ui.xml', check=False)
        if text.startswith('<?xml'):
            return list(ET.fromstring(text.encode()).iter('node'))
        time.sleep(2)
    return []


def find(tree, ident=None, text=None):
    for n in tree:
        if ident and n.get('resource-id', '').split('/')[-1] == ident:
            return n
        # Keys without room for their word still have it as a description.
        if text and (n.get('text') in text or n.get('content-desc') in text):
            return n
    return None


def tap(node):
    x1, y1, x2, y2 = map(int, re.findall(r'\d+', node.get('bounds')))
    adb('shell', 'input', 'tap', str((x1 + x2) // 2), str((y1 + y2) // 2))
    time.sleep(2)


def shot(name):
    (out / f'{name}.png').write_bytes(adb('exec-out', 'screencap', '-p', binary=True))


def show(name):
    """A small copy of the picture for the job log; the artifacts are not reachable everywhere."""
    shot(name)
    try:
        from PIL import Image
    except ImportError:
        return
    small = out / f'{name}.jpg'
    image = Image.open(out / f'{name}.png').convert('RGB')
    image.thumbnail((960, 960))
    image.save(small, quality=60)
    print(f'--- picture {name} ---')
    print(base64.b64encode(small.read_bytes()).decode())
    print('--- end picture ---')


def is_shown(ident):
    """Visibility read from the view tree: works while a video or the clock keeps the screen busy."""
    tree = adb('shell', 'dumpsys', 'activity', PKG, check=False)
    states = re.findall(r'\{\w+ ([VIG])\S* [^}\n]*app:id/' + ident + r'\b', tree)
    return 'V' in states


def frames():
    """How many new pictures the channel's own surface showed in four seconds, 0 without a surface.

    Read from the system's compositor: the emulator draws the video itself black."""
    def last():
        names = set(re.findall(r'SurfaceView\[[^\]]*' + re.escape(PKG) + r'[^\]]*\]\S*',
                               adb('shell', 'dumpsys', 'SurfaceFlinger', '--list', check=False)))
        found = {}
        for name in names:
            text = adb('shell', f"dumpsys SurfaceFlinger --latency '{name}'", check=False)
            times = [int(line.split()[1]) for line in text.splitlines() if len(line.split()) == 3]
            found[name] = [t for t in times if 0 < t < 2 ** 62]
        return found

    before = last()
    time.sleep(4)
    now = last()
    return max([len([t for t in times if t > max(before.get(name) or [0])])
                for name, times in now.items()] or [0])


def moves(seconds):
    """Whether a channel really plays: new pictures keep arriving on the screen."""
    deadline = time.time() + seconds
    while time.time() < deadline:
        count = frames()
        if count > 20:
            print('new pictures in 4 s:', count)
            return True
    return False


def must_move(step, seconds):
    if moves(seconds):
        return
    show('failure-' + step)
    dump_log()
    raise SystemExit(f'{step}: the channel does not go on')


def wait_shown(step, ident, wanted, seconds=30):
    deadline = time.time() + seconds
    while time.time() < deadline:
        if is_shown(ident) == wanted:
            return
        time.sleep(1)
    show('failure-' + step)
    dump_log()
    raise SystemExit(f'{step}: {ident} should {"" if wanted else "not "}be shown')


def car_wait(step, ident=None, text=None, tries=14):
    """Keys and lists of the car screen step aside by themselves: a touch calls them again."""
    for _ in range(tries):
        # On the music screen that touch would choose a cover.
        if not is_shown('cinema_bar') and not is_shown('cinema_music'):
            adb('shell', 'input', 'tap', '900', '200')
            time.sleep(1)
        node = find(nodes(), ident, text)
        if node is not None:
            return node
        time.sleep(1)
    show('failure-' + step)
    dump_nodes('failure-' + step)
    dump_log()
    raise SystemExit(f'{step}: {ident or text} not found')


def car_tap(step, check, seconds=20, **what):
    """Taps a key or a row; again when the list stepped aside at the very same moment."""
    for _ in range(4):
        tap(car_wait(step, **what))
        deadline = time.time() + seconds
        while time.time() < deadline:
            if check():
                return
            time.sleep(1)
    show('failure-' + step)
    dump_nodes('failure-' + step)
    dump_log()
    raise SystemExit(f'{step}: tapping {what} had no effect')


def picture():
    from io import BytesIO
    from PIL import Image
    return Image.open(BytesIO(adb('exec-out', 'screencap', '-p', binary=True))).convert('L').resize((320, 180))


def changed(seconds):
    """How much of the screen looks different after a while, in percent."""
    a = picture()
    time.sleep(seconds)
    b = picture()
    pixels = list(zip(a.getdata(), b.getdata()))
    return round(100 * sum(abs(x - y) > 12 for x, y in pixels) / len(pixels), 1)


def colours():
    """A drawn road has many tones; a failed page is one flat colour."""
    return len(set(picture().getdata()))


def is_playing():
    state = adb('shell', 'dumpsys', 'media_session', check=False)
    part = state[state.find(PKG):]
    return re.search(r'state=PlaybackState \{state=(3|PLAYING)', part) is not None


def is_loud():
    """Whether the phone's sound output is really fed by the app."""
    return 'state:started' in ''.join(line for line in adb('shell', 'dumpsys', 'audio', check=False).splitlines()
                                      if 'AudioPlaybackConfiguration' in line and 'USAGE_MEDIA' in line)


class Drive(threading.Thread):
    """GPS of a car that drives straight on through Ankara."""

    def __init__(self, kmh):
        super().__init__(daemon=True)
        self.kmh, self.on, self.lat = kmh, True, 39.92

    def run(self):
        while self.on:
            self.lat += self.kmh / 3.6 / 111320
            subprocess.run(['adb', 'emu', 'geo', 'fix', '32.85', f'{self.lat:.7f}', '900', '9',
                            f'{self.kmh / 1.852:.2f}'], capture_output=True, timeout=30)
            time.sleep(1)


def road():
    """The moving road without a video, then with the radio on."""
    wait_shown('car-road', 'cinema_road', True)
    # The list steps aside and the road has the whole screen.
    wait_shown('car-road-alone', 'cinema_bar', False, 60)
    wait_shown('car-road-list', 'cinema_menu', False)
    print('tones of the road picture:', colours())
    assert colours() > 60, 'the road is not drawn'
    alive('road')
    radio = {'text': labels('strings.xml', 'addon_name_radio')}
    car_tap('car-radio-key', lambda: find(nodes(), text={'Power Türk'}) is not None, 1, **radio)
    playing = False
    for name in ('Power Türk', 'Süper FM', 'Kral Pop', 'Best FM'):
        tap(car_wait('car-station', text={name}))
        deadline = time.time() + 30
        while time.time() < deadline and not playing:
            playing = is_playing() and is_loud()
            time.sleep(1)
        if playing:
            break
        print('no sound, next station', name)
        if find(nodes(), text={name}) is None:
            car_tap('car-radio-key', lambda: is_shown('cinema_menu'), **radio)
    show('11-car-stations')
    if not playing:
        dump_log()
        raise SystemExit('no station plays')
    assert is_shown('cinema_road'), 'the radio must play over the road'
    wait_shown('car-radio-alone', 'cinema_bar', False, 40)
    time.sleep(4)
    show('11-car-radio')
    print('standing with the radio on, changed %:', changed(0.7))
    alive('radio')


def drive():
    """The car of the picture follows the GPS; a video is covered by the road."""
    car = Drive(74)
    car.start()
    time.sleep(12)
    moving = changed(0.7)
    print('driving, changed %:', moving)
    show('11-car-drive')
    alive('drive')
    return car


def start(*extra):
    """The car interface, previewed in a car sized phone window."""
    adb('shell', 'wm', 'size', '720x1280')
    adb('shell', 'wm', 'density', '160')
    adb('shell', 'am', 'force-stop', PKG)
    adb('shell', 'am', 'start', '-n', f'{PKG}/me.aap.fermata.ui.activity.MainActivity',
        '--ez', 'boreal_car_preview', 'true', *extra)
    time.sleep(8)
    # The keys give way to the music screen, the microphone stands on every one.
    car_wait('car-mic', ident='cinema_voice_key')


def phone_window():
    adb('shell', 'am', 'force-stop', PKG)
    adb('shell', 'wm', 'size', 'reset')
    adb('shell', 'wm', 'density', 'reset')
    adb('shell', 'cmd', 'uimode', 'night', 'auto', check=False)


def device_is_gone():
    """The emulator program itself ended; that says nothing about the app."""
    try:
        p = subprocess.run(['adb', 'get-state'], capture_output=True, timeout=20)
        return b'device' not in p.stdout
    except subprocess.TimeoutExpired:
        return True


def car_screen():
    # The still picture: drawing the road without a graphics chip takes all the time.
    start('--es', 'boreal_road', 'off')
    car_wait('car-menu', ident='cinema_menu_title')
    show('10-car-home')
    tree = nodes()
    wait_shown('car-first-road', 'cinema_bar', False, 60)
    show('10-car-road')
    for ident in ('persistent_home_button', 'control_panel', 'tool_bar', 'dashboard_list'):
        assert find(tree, ident) is None, f'{ident} is on the car screen'

    start('--es', 'boreal_road', 'off')
    road()

    # The ready made channel list.
    television = {'text': labels('strings.xml', 'addon_name_tv')}
    car_tap('car-tv-key', lambda: find(nodes(), text={'ATV'}) is not None, 1, **television)
    # No location permission yet: the picture must be covered, the keys stay usable.
    car_tap('car-cover', lambda: is_shown('drive_cover'), text={'ATV'})
    wait_shown('car-cover-keys', 'cinema_bar', True)
    wait_shown('car-cover-menu', 'cinema_menu', False)
    show('12-car-cover')
    adb('shell', 'pm', 'grant', PKG, 'android.permission.ACCESS_COARSE_LOCATION')
    adb('shell', 'pm', 'grant', PKG, 'android.permission.ACCESS_FINE_LOCATION')
    wait_shown('car-uncover', 'drive_cover', False)
    # Some stations do not always answer abroad: take the first one that does.
    playing = moves(40)
    for name in ('Kanal D', 'Kanal 7', 'TRT 1', 'TV8'):
        if playing:
            break
        print('no picture, next channel', name)
        if not is_shown('cinema_menu'):
            adb('shell', 'input', 'keyevent', 'BACK')
            wait_shown('car-next-channel', 'cinema_menu', True)
        tap(car_wait('car-channel', text={name}))
        playing = moves(40)
    if not playing:
        show('failure-car-channels')
        dump_log()
        raise SystemExit('no channel plays')
    # Full screen: keys and list hide by themselves and come back on touch.
    wait_shown('car-watch', 'cinema_bar', False)
    wait_shown('car-waiting', 'cinema_waiting', False)
    show('13-car-full-screen')
    adb('shell', 'input', 'tap', '900', '300')
    wait_shown('car-touch', 'cinema_bar', True, 5)
    wait_shown('car-back-key', 'cinema_back_key', True, 5)
    show('14-car-keys')
    alive('car video')
    wait_shown('car-hide-again', 'cinema_bar', False)
    # Something else is opened and Boreal comes back: the channel must still have its picture.
    adb('shell', 'input', 'keyevent', 'HOME')
    time.sleep(8)
    adb('shell', 'am', 'start', '-n', f'{PKG}/me.aap.fermata.ui.activity.MainActivity',
        '--ez', 'boreal_car_preview', 'true', '--es', 'boreal_road', 'off')
    must_move('car-return', 40)
    show('14-car-return')
    # Weak reception: the loaded reserve goes on without a connection.
    time.sleep(30)
    adb('shell', 'svc', 'wifi', 'disable')
    adb('shell', 'svc', 'data', 'disable')
    time.sleep(20)
    print('pictures after 20 s without a connection:', frames())
    # A tunnel: the reserve is used up, then the same channel goes on by itself.
    time.sleep(60)
    show('14-car-tunnel')
    adb('shell', 'svc', 'wifi', 'enable')
    adb('shell', 'svc', 'data', 'enable')
    must_move('car-after-tunnel', 90)
    show('14-car-after-tunnel')
    alive('car return and tunnel')
    # The car drives off: the picture is covered by the road, the sound and the keys stay.
    car = drive()
    wait_shown('car-speed-cover', 'drive_cover', True, 40)
    wait_shown('car-speed-road', 'cinema_road', True)
    wait_shown('car-speed-keys', 'cinema_bar', True)
    time.sleep(5)
    show('14-car-speed-cover')
    print('covered while driving, changed %:', changed(0.7))
    # The radio is one touch away while the car drives.
    car_tap('car-speed-radio', lambda: not is_shown('drive_cover') and is_shown('cinema_menu'),
            text=labels('strings.xml', 'addon_name_radio'))
    car_tap('car-speed-station', is_playing, 30, text={'Power Türk', 'Süper FM', 'Best FM'})
    wait_shown('car-speed-radio-alone', 'cinema_bar', False, 60)
    time.sleep(3)
    show('14-car-speed-radio')
    car.kmh = 0
    time.sleep(25)
    car.on = False
    show('14-car-standing')
    alive('driving')
    car_tap('car-tv-again', lambda: is_shown('cinema_menu'), **television)

    tap(car_wait('car-youtube', text={'YouTube'}))
    time.sleep(20)
    show('15-car-youtube')
    alive('car youtube')
    tap(car_wait('car-tv', text=labels('strings.xml', 'addon_name_tv')))
    wait_shown('car-tv-list', 'cinema_menu', True)
    time.sleep(5)
    show('17-car-tv-list')
    adb('shell', 'cmd', 'uimode', 'night', 'no')
    start('--es', 'boreal_road', 'off')
    show('18-car-home-day')
    alive('car screen')
    phone_window()


def spoken():
    """What the microphone would hear, written into the start of the preview."""
    adb('shell', 'pm', 'grant', PKG, 'android.permission.RECORD_AUDIO')

    def shown(text):
        return any(text in (n.get('text') or '') for n in nodes())

    start('--es', 'boreal_road', 'off', '--es', 'boreal_say', "'Kral FM aç'")
    deadline = time.time() + 60
    while time.time() < deadline and not is_playing():
        time.sleep(1)
    show('30-said-station')
    assert is_playing(), 'the spoken station does not play'
    start('--es', 'boreal_road', 'off', '--es', 'boreal_say', "'haberlere geç'")
    must_move('said-news', 60)
    car_wait('said-news-key', ident='cinema_back_key')
    show('31-said-news')
    # No Android Auto here, so the route has to end with a plain answer and not with a crash.
    start('--es', 'boreal_road', 'off', '--es', 'boreal_say', "'Kızılaya git'")
    wait_shown('said-route', 'cinema_note', True, 20)
    show('32-said-route')
    alive('spoken route')
    # The clock needs no internet, a real question needs the owner's own key.
    for said, wanted in (("'saat kaç'", 'Saat '), ("'Türkiyenin en yüksek dağı hangisi'", 'Gemini')):
        start('--es', 'boreal_road', 'off', '--es', 'boreal_say', said)
        deadline = time.time() + 25
        while time.time() < deadline and not shown(wanted):
            time.sleep(0.5)
        show('32-asked-' + wanted.strip().lower())
        assert shown(wanted) or 'gemini' in wanted.lower() and is_shown('cinema_note'), f'no answer to {said}'
    start('--es', 'boreal_road', 'off')
    car_tap('car-map-key', lambda: shown('Kızılay') or find(nodes(), text=labels(
        'cinema_strings.xml', 'cinema_where')) is not None, 3, ident='cinema_map_key')
    show('33-car-places')
    # Stations that were opened often come first.
    car_tap('car-habit', lambda: find(nodes(), text=labels('cinema_strings.xml', 'cinema_habit')) is not None, 5,
            ident='cinema_radio_key')
    show('33-car-habits')
    tap(car_wait('car-voice-key', ident='cinema_voice_key'))
    time.sleep(2)
    show('34-car-microphone')
    alive('microphone')
    tap(car_wait('car-music-key', ident='cinema_music_key'))
    time.sleep(30)
    show('35-car-music')
    alive('music page')
    start('--es', 'boreal_road', 'off', '--es', 'boreal_say', "'Tarkan çal'")
    time.sleep(35)
    show('36-said-music')
    alive('spoken music')
    phone_window()


def music():
    """YouTube Music: a spoken song plays, the road dances to it, the steering keys reach the page."""
    from boreal_music_page import MusicPage

    def session():
        text = adb('shell', 'dumpsys', 'media_session', check=False)
        part = text[text.find(PKG):][:4000]
        return ' '.join(re.findall(r'state=PlaybackState \{state=[^,]*|description=[^\n]*', part)[:2])

    def wait_session(step, *wanted):
        deadline = time.time() + 30
        while time.time() < deadline:
            if all(w in session() for w in wanted):
                return
            time.sleep(1)
        show('failure-' + step)
        dump_log()
        raise SystemExit(f'{step}: {wanted} expected, the session says {session()}')

    adb('shell', 'svc', 'wifi', 'enable')
    adb('shell', 'svc', 'data', 'enable')
    for name in ('ACCESS_COARSE_LOCATION', 'ACCESS_FINE_LOCATION', 'RECORD_AUDIO'):
        adb('shell', 'pm', 'grant', PKG, f'android.permission.{name}')
    start('--es', 'boreal_road', 'slow', '--es', 'boreal_say', "'Tarkan çal'")
    page = MusicPage(PKG)
    if not page.attach(90):
        show('failure-music-page')
        raise SystemExit('the music page did not open')
    try:
        # The first answer of the artist himself, not the video about him.
        wait_session('music-plays', 'Kuzu Kuzu', 'PLAYING')
        wait_shown('music-road', 'cinema_road_layer', True, 60)
        time.sleep(12)
        show('40-music-road')
        road = page.ask('appassets', "JSON.stringify([!!S.heard, document.getElementById('now').innerText, "
                                     "S.own, !!document.querySelector('#now.pic')])")
        print('the road shows', road)
        assert road and 'Kuzu Kuzu' in road and 'Tarkan' in road, 'the song is not named on the road'
        assert road.startswith('[true'), 'the lights do not hear the page'
        adb('shell', 'input', 'keyevent', '87')
        wait_session('music-next', 'Dudu', 'PLAYING')
        adb('shell', 'input', 'keyevent', '127')
        wait_session('music-pause', 'PAUSED')
        adb('shell', 'input', 'keyevent', '126')
        wait_session('music-play', 'PLAYING')
        # Back shows the page; while the car drives the road takes its place at once.
        wait_shown('music-road-again', 'cinema_road_layer', True, 60)
        adb('shell', 'input', 'keyevent', 'BACK')
        wait_shown('music-back', 'cinema_road_layer', False, 10)
        # Large covers in the place of the page; a touch plays.
        # Found first and touched at once: the road takes the place of the covers after a while.
        tile = car_wait('music-tile', text={'Şımarık'})
        time.sleep(2)
        show('41-music-page')
        tap(tile)
        wait_session('music-chosen', 'Şımarık', 'PLAYING')
        car = Drive(74)
        car.start()
        wait_shown('music-drive', 'cinema_road_layer', True, 40)
        assert not is_shown('drive_cover'), 'the road is there, no cover is needed'
        assert is_playing(), 'the music must go on'
        time.sleep(6)
        adb('shell', 'input', 'keyevent', 'BACK')
        time.sleep(2)
        assert is_shown('cinema_road_layer'), 'the page must stay hidden while driving'
        show('42-music-drive')
        car.on = False
        alive('music')
        # A station takes over from the page.
        car_tap('music-radio-key', lambda: find(nodes(), text={'Power Türk'}) is not None, 1,
                text=labels('strings.xml', 'addon_name_radio'))
        tap(car_wait('music-station', text={'Power Türk'}))
        wait_session('music-to-radio', 'Power Türk')
        alive('music to radio')
    finally:
        page.close()
    phone_window()


def netflix():
    """The official site (no app here: browser), on the phone and in the car."""
    adb('shell', 'svc', 'wifi', 'enable')
    adb('shell', 'svc', 'data', 'enable')
    phone_window()
    time.sleep(15)
    launch()
    tap(wait_for('movies-tile', text={'Netflix'}, scroll=True))
    time.sleep(15)
    show('06-netflix')
    alive('movies tile')
    start('--es', 'boreal_road', 'off')
    tap(car_wait('car-netflix', text={'Netflix'}))
    time.sleep(20)
    show('16-car-netflix')
    alive('car netflix')
    phone_window()


def moving_road():
    """The moving road itself. This device has no graphics chip, so a few small pictures a second."""
    # The check before this one took the connection and the permissions away.
    adb('shell', 'svc', 'wifi', 'enable')
    adb('shell', 'svc', 'data', 'enable')
    for name in ('ACCESS_COARSE_LOCATION', 'ACCESS_FINE_LOCATION'):
        adb('shell', 'pm', 'grant', PKG, f'android.permission.{name}')
    time.sleep(20)
    start('--es', 'boreal_road', 'slow')
    time.sleep(20)
    car_tap('road-radio-key', lambda: find(nodes(), text={'Power Türk'}) is not None, 1,
            text=labels('strings.xml', 'addon_name_radio'))
    car_tap('road-station', is_playing, 30, text={'Power Türk', 'Süper FM'})
    wait_shown('road-alone', 'cinema_bar', False, 60)
    time.sleep(10)
    show('20-road-radio')
    print('road with the radio on, changed %:', changed(2))
    car = Drive(46)
    car.start()
    time.sleep(25)
    show('21-road-drive')
    moving = changed(2)
    print('road at 46 km/h, changed %:', moving)
    car.kmh = 0
    time.sleep(12)
    show('22-road-stands')
    car.on = False
    print('the road said:', [line[-160:] for line in adb('logcat', '-d', check=False).splitlines()
                            if 'The road' in line][-6:])
    alive('moving road')
    assert moving > 5, 'the road does not move'
    phone_window()


def offline_channels():
    """First start ever without a connection: the channel list inside the app must be there."""
    adb('shell', 'svc', 'wifi', 'disable')
    adb('shell', 'svc', 'data', 'disable')
    time.sleep(5)
    ping = subprocess.run(['adb', 'shell', 'ping', '-c', '1', '-W', '3', '8.8.8.8'], capture_output=True)
    assert ping.returncode != 0, 'the emulator is still online'
    adb('shell', 'pm', 'clear', PKG)
    adb('logcat', '-b', 'all', '-c', check=False)
    adb('shell', 'wm', 'size', '720x1280')
    adb('shell', 'wm', 'density', '160')
    adb('shell', 'am', 'start', '-n', f'{PKG}/me.aap.fermata.ui.activity.MainActivity',
        '--ez', 'boreal_car_preview', 'true', '--es', 'boreal_road', 'off')
    time.sleep(8)
    car_wait('offline-channel', text={'ATV'})
    # Seen once on 28 Dec 2026: the task bar of the emulator itself stayed over the keys. A car has
    # no such bar; coming back to the window puts it away.
    adb('shell', 'input', 'keyevent', 'KEYCODE_HOME')
    time.sleep(2)
    adb('shell', 'am', 'start', '-n', f'{PKG}/me.aap.fermata.ui.activity.MainActivity',
        '--ez', 'boreal_car_preview', 'true', '--es', 'boreal_road', 'off')
    time.sleep(4)
    car_wait('offline-channel', text={'ATV'})
    show('19-car-offline')
    car_tap('offline-radio', lambda: find(nodes(), text={'Power Türk'}) is not None, 1,
            text=labels('strings.xml', 'addon_name_radio'))
    alive('offline channels')
    adb('shell', 'wm', 'size', 'reset')
    adb('shell', 'wm', 'density', 'reset')
    adb('shell', 'svc', 'wifi', 'enable')
    adb('shell', 'svc', 'data', 'enable')


def alive(step):
    log = adb('logcat', '-d', '-b', 'crash', check=False)
    assert PKG not in log, f'crash after {step}:\n{log[-6000:]}'
    main = adb('logcat', '-d', check=False)
    assert f'ANR in {PKG}' not in main, f'ANR after {step}'
    assert adb('shell', 'pidof', PKG, check=False).strip(), f'process gone after {step}'


def dismiss(tree):
    """First-run and system dialogs that may cover the app."""
    wait = find(tree, ident='aerr_wait')
    if wait is not None:
        tap(wait)
        return True
    for ident in ('permission_deny_button', 'permission_deny_and_dont_ask_again_button',
                  'initial_setup_continue'):
        node = find(tree, ident=ident)
        if node is not None:
            tap(node)
            return True
    # The location explanation shown once at start (a framework dialog): cancel it.
    if find(tree, text=labels('boreal_strings.xml', 'drive_location_title')) is not None:
        tap(find(tree, ident='button2'))
        return True
    return False


def wait_for(step, ident=None, text=None, scroll=False, tries=30):
    deadline = time.time() + tries * 8
    i = 0
    texts = {}
    while time.time() < deadline:
        i += 1
        tree = nodes()
        for n in tree:
            t = n.get('text')
            if t and t not in texts:
                texts[t] = n.get('bounds')
            if n.get('resource-id', '').endswith('dashboard_list'):
                texts['LIST'] = n.get('bounds')
        if dismiss(tree):
            continue
        node = find(tree, ident, text)
        if node is not None:
            return node
        if scroll and i > 2:
            # Down the list first, then back up (both swipes stay inside the list, below the header).
            ys = ('1900', '1150') if (i // 6) % 2 == 0 else ('1150', '1900')
            adb('shell', 'input', 'swipe', '500', ys[0], '500', ys[1], '400')
        time.sleep(2)
    shot('failure-' + step)
    dump_nodes('failure-' + step)
    seen = [n.get('text') or n.get('resource-id') for n in nodes()]
    # Artifacts are not always reachable, so the relevant log lines go to the job log too.
    dump_log()
    raise SystemExit(f'{step}: {ident or text} not found; on screen: {[s for s in seen if s]};'
                     f' texts seen while waiting: {texts}')


def dump_nodes(tag):
    """Every node with its class and bounds, for the job log."""
    print('--- nodes', tag, '---')
    for n in nodes():
        print(n.get('class', '').split('.')[-1], (n.get('resource-id') or '').split('/')[-1],
              repr(n.get('text')), n.get('bounds'), 'clickable' if n.get('clickable') == 'true' else '')


def dump_log():
    """Crash buffer, runtime errors, StrictMode, ANR and our own lines go to the job log."""
    pid = adb('shell', 'pidof', PKG, check=False).strip().split(' ')[0]
    if pid:
        # Thread dump of the app (SIGQUIT) shows what the main thread is doing; it lands in
        # the log of the app's process and, where readable, in /data/anr.
        adb('shell', 'kill', '-3', pid, check=False)
        time.sleep(4)
        print('--- app process log (pid %s) ---' % pid)
        print(adb('logcat', '-d', '--pid', pid, check=False)[-12000:])
    print('--- top activity and focus ---')
    for cmd in ('dumpsys activity activities', 'dumpsys window windows'):
        out = adb('shell', cmd, check=False)
        print('\n'.join(l.strip() for l in out.splitlines()
                         if any(k in l for k in ('topResumedActivity', 'mResumedActivity',
                                                 'mCurrentFocus', 'mFocusedApp')))[:1500])
    print('--- logcat crash buffer ---')
    print(adb('logcat', '-d', '-b', 'crash', check=False)[-6000:])
    log = adb('logcat', '-d', check=False).splitlines()
    keys = (PKG, 'ANR in', 'AndroidRuntime', 'StrictMode', 'ActivityTaskManager', 'FermataX',
            'Boreal', 'FATAL', 'Exception')
    print('--- logcat filtered ---')
    print('\n'.join([line for line in log if any(k in line for k in keys)][-200:]))
    print('--- logcat last 200 ---')
    print('\n'.join(log[-200:]))
    print('--- pid ---', adb('shell', 'pidof', PKG, check=False).strip())


def page_light(name):
    """Lightness of the page's own colour, read left of the bottom menu."""
    from PIL import Image
    image = Image.open(out / f'{name}.png').convert('L')
    return image.getpixel((4, int(image.height * 0.93)))


def themes():
    """Every theme once; the last one stays for the pages and the car screen that follow."""
    # Night mode of the phone: a light theme must stay light in it.
    adb('shell', 'cmd', 'uimode', 'night', 'yes')
    adb('shell', 'am', 'force-stop', PKG)
    launch()
    for name in ('aurora', 'moon', 'ankara', 'winter', 'carbon', 'steppe', 'sunset'):
        tap(wait_for('interface-button', text=labels('strings.xml', 'interface_prefs')))
        title = labels('cinema_strings.xml', f'boreal_theme_{name}')
        if name == 'aurora':
            time.sleep(3)
            show('05-theme-choice')
        tap(wait_for(f'theme-{name}', text=title))
        time.sleep(4)
        # The app starts its page again in the new colours and is still on the same page.
        wait_for(f'theme-{name}-page', text=title)
        if name == 'winter':
            show('05-theme-choice-winter')
        adb('shell', 'input', 'keyevent', 'BACK')
        wait_for(f'theme-{name}-home', ident='boreal_setup')
        time.sleep(2)
        show(f'05-theme-{name}')
        alive(f'theme {name}')
        page = page_light(f'05-theme-{name}')
        print('theme', name, 'lightness of the page', page)
        assert (page > 200) if name in ('winter', 'steppe') else (page < 60), f'{name} has the wrong colours'
    adb('shell', 'cmd', 'uimode', 'night', 'auto', check=False)


def launch():
    adb('shell', 'monkey', '-p', PKG, '-c', 'android.intent.category.LAUNCHER', '1')
    time.sleep(8)


def main():
    # A cold CI emulator shows "not responding" dialogs for its own launcher; hide them.
    # Crashes and ANRs of Boreal are still read from the log.
    adb('shell', 'settings', 'put', 'global', 'hide_error_dialogs', '1')
    # Android's own hint for full screen apps would cover the car preview.
    adb('shell', 'settings', 'put', 'secure', 'immersive_mode_confirmations', 'confirmed')
    time.sleep(30)
    adb('install', '-r', apk)
    adb('logcat', '-b', 'all', '-c', check=False)
    adb('shell', 'cmd', 'locale', 'set-app-locales', PKG, '--user', '0', '--locales', 'tr-TR',
        check=False)
    launch()
    shot('01-first-run')
    setup = wait_for('home', ident='boreal_setup')
    time.sleep(3)
    shot('02-home')
    dump_nodes('home')
    alive('launch')

    tap(setup)
    for step in range(1, 9):
        wait_for(f'setup-{step}', ident='setup_step_title')
        shot(f'03-setup-{step}')
        alive(f'setup step {step}')
        if step == 1:
            # Opens the repair screen (no wireless debugging or Shizuku here).
            tap(wait_for('repair-button', ident='setup_action'))
            wait_for('repair', ident='repair_report')
            shot('03-repair')
            alive('repair screen')
            tap(wait_for('repair-close', ident='repair_close'))
        if step < 8:
            tap(wait_for(f'setup-next-{step}', ident='setup_next'))
    tap(wait_for('setup-close', ident='setup_close'))

    wait_for('home-again', ident='boreal_setup')
    # The home is the setup button and seven tiles; the older tiles and buttons are not shown.
    for tile in ({'TV'}, {'Radyo', 'Radio'}, {'YouTube', 'Youtube'}, {'Netflix'}, {'Prime Video'}, {'TV+'}, {'beIN CONNECT'}):
        wait_for(f'tile-{min(tile)}', text=tile, scroll=True)
    tree = nodes()
    gone = {'Spotify', 'YouTube Music'} | labels('games_strings.xml', 'games_title')
    for key in ('child_mode', 'boreal_tile_map', 'boreal_tile_home_go', 'boreal_tile_work_go'):
        gone |= labels('boreal_strings.xml', key)
    assert find(tree, text=gone) is None, 'a removed home tile is shown'
    for ident in ('phone_header_aa_status', 'tool_bar', 'dashboard_edit', 'boreal_voice', 'boreal_lock_chip'):
        assert find(tree, ident=ident) is None, f'{ident} is shown on the home'
    show('04-phone-home')
    # The second button opens the few settings that are left.
    tap(wait_for('interface-button', text=labels('strings.xml', 'interface_prefs')))
    wait_for('interface-page', text=labels('cinema_strings.xml', 'road_look'))
    wait_for('interface-themes', text=labels('cinema_strings.xml', 'boreal_theme_steppe'))
    show('04-interface-top')
    tap(wait_for('interface-quality', text={'720p'}))
    time.sleep(2)
    show('04-interface-quality')
    tap(wait_for('interface-quality-auto', text=labels('cinema_strings.xml', 'boreal_tv_quality_auto')))
    wait_for('interface-assistant', text=labels('cinema_strings.xml', 'boreal_assistant'), scroll=True)
    wait_for('interface-drive', text=labels('boreal_strings.xml', 'drive_settings'), scroll=True)
    tree = nodes()
    hidden = set()
    for key in ('addons', 'theme', 'lang', 'playback_settings', 'diagnostics', 'text_icon_size', 'other'):
        hidden |= labels('strings.xml', key)
    assert find(tree, text=hidden) is None, 'a hidden setting is shown'
    show('04-interface')
    alive('interface page')
    # How the speed is shown, the colour of the car and its plate.
    tap(wait_for('interface-look', text=labels('cinema_strings.xml', 'road_look'), scroll=True))
    tap(wait_for('look-scene', text=labels('cinema_strings.xml', 'road_scenery_coast')))
    tap(wait_for('look-scene-auto', text=labels('cinema_strings.xml', 'boreal_tv_quality_auto')))
    tap(wait_for('look-gauge', text=labels('cinema_strings.xml', 'road_gauge_dial')))
    tap(wait_for('look-paint', text=labels('cinema_strings.xml', 'road_paint_red')))
    tap(wait_for('look-plate', text=labels('cinema_strings.xml', 'road_plate_own'), scroll=True))
    wait_for('look-plate-text', text=labels('cinema_strings.xml', 'road_plate_hint'), scroll=True)
    show('04-look')
    alive('car look')
    adb('shell', 'input', 'keyevent', 'BACK')
    tap(wait_for('interface-assistant-open', text=labels('cinema_strings.xml', 'boreal_assistant'), scroll=True))
    wait_for('assistant-key', text=labels('cinema_strings.xml', 'boreal_ai_get'))
    show('04-assistant')
    adb('shell', 'input', 'keyevent', 'BACK')
    tap(wait_for('interface-update', text=labels('cinema_strings.xml', 'boreal_update'), scroll=True))
    wait_for('update-page', ident='update_status')
    time.sleep(14)
    status = find(nodes(), ident='update_status')
    print('update page:', status.get('text') if status is not None else 'not readable')
    show('04-update')
    alive('update page')
    tap(wait_for('update-close', ident='update_close'))
    adb('shell', 'input', 'keyevent', 'BACK')
    wait_for('home-after-interface', ident='boreal_setup')
    shot('04-plain-home')
    alive('plain home')

    # A car sized landscape screen (still the phone app, not Android Auto), night and day.
    adb('shell', 'wm', 'size', '1280x720')
    adb('shell', 'wm', 'density', '160')
    for night in ('yes', 'no'):
        adb('shell', 'cmd', 'uimode', 'night', night)
        adb('shell', 'am', 'force-stop', PKG)
        launch()
        wait_for(f'wide-home-{night}', text={'Netflix'})
        time.sleep(3)
        shot(f'05-wide-home-night-{night}')
        dump_nodes(f'wide-home-night-{night}')
        alive('wide home')
    adb('shell', 'wm', 'size', 'reset')
    adb('shell', 'wm', 'density', 'reset')
    adb('shell', 'cmd', 'uimode', 'night', 'auto', check=False)

    themes()

    # The Boreal YouTube screen: button rail and the search page (the site itself is not checked).
    def yt(key):
        return labels('boreal_youtube_strings.xml', key, WEB_RES)

    adb('shell', 'am', 'force-stop', PKG)
    launch()
    tap(wait_for('youtube-tile', text={'YouTube', 'Youtube'}, scroll=True))
    search = wait_for('youtube-rail', text=yt('boreal_yt_search'))
    time.sleep(10)
    shot('07-youtube')
    alive('youtube')
    tap(search)
    wait_for('youtube-search', text=yt('boreal_yt_search_voice'))
    shot('07-youtube-search')
    adb('shell', 'input', 'keyevent', 'BACK')
    tap(wait_for('youtube-playback-button', text=yt('boreal_yt_playback')))
    wait_for('youtube-playback', text=yt('boreal_yt_quality'))
    shot('07-youtube-playback')
    alive('youtube pages')

    adb('shell', 'am', 'force-stop', PKG)
    launch()
    wait_for('relaunch', ident='boreal_setup', scroll=True)
    shot('07-relaunch')
    alive('relaunch')

    car_screen()
    spoken()

    launch()
    wait_for('phone-after-car', ident='boreal_setup', scroll=True)

    # A forced crash must be stored and offered for sharing at the next start.
    adb('shell', 'am', 'crash', PKG)
    time.sleep(5)
    adb('shell', 'am', 'force-stop', PKG)
    adb('logcat', '-b', 'all', '-c', check=False)
    launch()
    wait_for('crash-offer', text=labels('boreal_strings.xml', 'crash_offer_title'))
    shot('08-crash-offer')
    tap(wait_for('crash-share', ident='button1'))
    time.sleep(8)
    shot('09-share-sheet')
    alive('sharing the error log')
    assert any(n.get('package') in ('android', 'com.android.intentresolver') for n in nodes()), \
        'share sheet not shown'
    offline_channels()
    # Last, because the emulator's software graphics sometimes end the emulator itself here
    # (seen on 27 Dec 2026 with the Netflix site and with the avenue).
    for check in (music, moving_road, netflix):
        try:
            check()
        except (SystemExit, AssertionError, subprocess.TimeoutExpired):
            if not device_is_gone():
                raise
            print(f'::warning::The emulator itself ended during {check.__name__}; not checked to the end')
            break
    print('Smoke test passed')


try:
    main()
finally:
    if not device_is_gone():
        (out / 'logcat.txt').write_text(adb('logcat', '-d', check=False))
