# Boreal (read this first)

- Goal: a personal build of Mola 3.0 (Android Auto media app, Fermata fork, GPL-3.0) named
  **Boreal**, for the owner's Renault Boreal. Podcast add-on removed. Keep license and
  attribution texts and Java namespaces (`me.aap.*`, `me.app.fermatax.*`).
- Branches: work only on `boreal`. Never push or change `main`. Do not push `v*` tags (they
  start the original Mola publish workflow). The repo is public: never commit keys or secrets.
- Package: `me.app.fermataX.auto.boreal.debug` (`APP_ID_SFX=.boreal` in `gradle.properties`),
  installs next to Mola.
- Build: `.github/workflows/boreal-apk.yml`: pushes to `boreal` / `boreal-*` build, test and run
  an emulator smoke test (`scripts/boreal_smoke.py`); artifacts live 3 days. Release only on
  intent: tag `boreal-final-*` (full release, used by the updater) or manual run with "publish"
  (prerelease). Never give the user intermediate APKs. A run is cancelled by a newer push
  to the same branch. `depends/utils` is committed; no submodules.
- Known flaky test: `DiagnosticRecorderTest.snapshotIsStableAndClearPreservesLaterEvents`
  (timing); the workflow retries the test step once.
- Signing: optional secret `BOREAL_DEBUG_KEYSTORE_BASE64`; without it every build gets a new
  throwaway key (uninstall before installing a newer build).
- Updater (from the 28 Dec 2026 version on): reads `yazilimvar-design/araba-` releases tagged `boreal-final-*` and
  `boreal-<version>-build<run>` (the manual "publish" run; pushing tags is refused in agent sessions), newest first
  (`Boreal-universal.apk` + `update-boreal.json`); CI sets versionCode = 1000 + run number.
  Updating over an installed build needs the stable signing secret.
  The permission to install is asked before the download, because Android ends the app the moment it changes
  (`UpdateActivity.WANTED`, the download then starts by itself). When GitHub's API refuses (60 requests an hour per
  address, shared on mobile networks) the releases feed is read (`UpdateManifest.newestInFeed`).
- Names: user-visible strings are in `fermata/src/{main,auto}/res/values*`. Boreal additions go in
  `values*/boreal_strings.xml` (every locale needs each key; only en and tr are translated). Left as
  "Mola" on purpose: attribution lines and the dashboard tile for the original Mola website
  (`mola_mark`). Icons: `boreal_icon`, `dem_mark_mono`, `notification` show the Boreal "B".
- **Car screen (`ui/fragment/Cinema*`, approved 26 and 27 Dec 2026; replaces the dashboard in the car,
  the phone keeps the dashboard):** full screen video or the moving road, and only small keys along the
  bottom (`CinemaKeys`): back (every stage but HOME), TV, Radyo, YouTube, Müzik, Netflix, Prime Video, TV+,
  beIN, Harita, microphone, play/pause; words only as far as they fit (`CinemaPolicy.Labels`).
  `CinemaPolicy` holds the rules (HOME road + channel or station list, BROWSE page with docked keys,
  WATCH video, LISTEN road over the music page; keys and list hide by themselves except on BROWSE and
  return on touch). `CinemaOverlay` is attached in `MainActivityDelegate.init` whenever
  `usesAutomotivePresentation()`; tool bar, player panel, floating and home buttons never show there.
  `CinemaMenu` lists channels (starts in the first group, remembers the last one) or, over a playing
  YouTube video, the page's videos (`CinemaPage`). Under the speed cover the keys stay, the list goes.
  Channels opened at least twice in the car come first in the lists (`CinemaUsage`, at most 4).
  The owner wants nothing else there: no drawn map, no split screen, no phone videos, no extra tiles, no gauge but the speed on
  the road (number 6 of his choices: big number and thin line, lower left, only while the car moves).
  Back key (`cinema_back_key`, his wish) left of the keys, on every stage but HOME: leaves the channel,
  video or film for the list it was chosen from. A playing YouTube video always takes the whole screen
  (`CinemaOverlay.fillScreen`, the app's own full screen, never the browser's); back leaves the video
  page. `CinemaPolicy.isDeadEnd`: a stopped channel returns to the list, never a black screen. A
  loading channel shows a spinner (`cinema_waiting`).
- **Added on 28 Dec 2026 (approved list, one version), none of it seen in the car yet:**
  - **Music look** (`assets/yol`: `ride.js` car body in layers, `card.js` song card, `borealRoad.now(...)`): while the
    radio or a music page plays, the car dances on its springs (never sheared or rotated as a whole: "yamuluyor
    resmen"), lights and shop windows follow the sound, song, artist and cover stand top left. Titles of stations come from ICY/ID3
    (`SongTitle`, fed by `ExoPlayerEngine.onMetadata`); many stations send none, then the station's name stays.
  - **YouTube Music** (key "Müzik"): official site in its computer version. `MusicPage` + `MusicPageScript` (web module, car
    only, origin music.youtube.com) read song, cover and levels (`captureStream`, the sound path is not touched) into
    `PageMusic`, and give the steering keys to the page (`ControlOnlyDelegate`, needs `engine == null`, so a station is
    stopped first). 15 s after the last touch (4 s after a choice) the road covers the page (LISTEN). `DriveGuard` puts up no cover
    while the road hides the page completely (`CinemaOverlay.hidesPage`), and the page cannot be brought
    back while the lock is closed. Never loosen this.
  - **Voice** (microphone key, or the steering "next" key pressed twice): `ui/voice/CarSpeech` (pure, Turkish, with
    tests) turns a sentence into an order, `CinemaVoice` does it; then assistant, volume, Gemini. The plain lists of the
    phone never open in the car. What is heard and the answers stand in `cinema_note` (a toast would appear on the phone).
    Recognition is Google's, with the phone's microphone and internet.
  - **Routes** (`route/`, `auto/CarRouteStarter`): "Kızılay'a git" looks the place up (Geocoder), asks Android Auto's own map
    app to start (`CarFirstPartyManager.startCarActivity` with `google.navigation:`), and returns to Boreal; words that were not
    found for sure go to the map's own search, which may stay open to choose. Second way: the car activity,
    third: the phone's map. Key "Harita" lists speak, home, work, recent places, open map. No map is drawn by us.
  - **Gemini** (owner's own key, entered on the phone, never in chat or in the repo): questions that are no command.
    `TripLog` (today's km and time, only while a car screen is active),
    updates: `UpdateActivity`, a line on the home when a newer version was seen.
  - **Tests**: car preview takes `--es boreal_say "<sentence>"` (12 s after the start); `scripts/boreal_music_page.py` puts a stand-in
    page in the place of YouTube Music over DevTools, because the real one does not play for CI's addresses. The
    sandbox emulator cannot do this (its WebView is too old or crashes); use CI.
- **Seen in the owner's car (27 Dec 2026, build 94):** Boreal is listed, TV plays with picture, Google
  Maps stays on the second screen. TV went black after another app was open, because Android Auto
  pauses and resumes `MainCarActivity` and every pause raised the registration generation in
  `AutomotiveNavigationController`, so all later engine callbacks were rejected. It is raised only for
  a different navigator now; do not tie admissions to pause/resume again. A car screen that is made
  anew takes over what plays in the car (`VideoOutputCoordinator.refresh`), never what the phone plays.
- **Road screen (`ui/road/`, page and pictures in `assets/yol`, approved 27 Dec 2026):** what the car
  shows without a video, and behind the speed cover instead of black (`DriveGuard.cover`; the video
  below stays closed, the lock is unchanged, never loosen it). `RoadView` is a WebView that only serves
  its own files (`BorealHost`, `borealRoad.set/bands/run` in `app.js`); one per car screen, owned by
  `CinemaOverlay.road()` and moved between `CinemaHomeFragment` and the cover; paused when hidden, given
  up after 3 minutes; still picture `cinema_backdrop` until its first picture or if WebGL 2 is missing.
  The car stands when the real one stands and drives at GPS speed (`DriveGuard.speedKmh`, unknown speed:
  no number, a tunnel keeps the car going); above 20 km/h the page itself gets calmer. Hour from the
  sun's height, weather from Open-Meteo (free, no key, position rounded to 0.1 degree, never stored, credit
  on the About page). Landscapes coast, forest, city change every 6 minutes of driving; snow always shows
  the forest. Plate "06 BOREAL", no Renault logo, never his real plate. The pictures are the owner's own
  from Gemini. Not seen in the car yet: smoothness, heat.
- **Avenue and scenery (approved 27 Dec 2026):** he drives mostly in town, so the automatic scenery is the
  avenue (`street`, his Gemini pictures) in town and coast / forest in turn outside (`RoadPolicy.Land`: over
  90 km/h for 90 s = outside, under 70 km/h for 2 min = town again; snow always forest). Choice "Yol manzarası"
  = `RoadView.SCENERY`. A phone too slow for the road keeps the still picture (`measure()`). Test start
  `--es boreal_road off|slow` (preview only). Two starts in a row that end the app leave the still picture for
  this version (`RoadPolicy.endsTheApp`). No tables with a computed index in the drawing program (`photo.js`,
  one program per landscape): they end the emulator's older graphics; the smoke test uses `swangle_indirect`. New landscapes: he makes pictures in Gemini from a sheet, they
  are taken apart outside the repo.
- **Settings = one page "Arayüz" (27 Dec 2026, "geri kalan ayarları gizle"):** the bottom button opens it
  directly; it holds the themes, "Yol manzarası", low data, "Asistan ve yol" (`AssistantPrefsBuilder.addShort`: microphone,
  addresses, Gemini key), the driving safety and the update. Everything after the comment
  `// Hidden from here on.` in `SettingsFragment` stays in the code but is not reachable. Do not show it again.
- **Themes (his choice "hepsini koy", 27 Dec 2026):** `BorealTheme` lists eight (Boreal follows day/night,
  Kutup Işığı, Gün Batımı, Ay Işığı, Ankara Gecesi, Kış, Karbon, Bozkır): styles in `values/theme_boreal.xml`
  (`borealButton`, `borealButtonLine`, `borealPrimary`, `borealHero`, `borealTop`), car colours in the enum.
  One choice (`ThemePicker`) sets phone and car; the car screen stays dark in every theme and only changes
  its colours in place (`CinemaOverlay.onThemeChanged`). `HomePicture` shows the theme's picture above the
  tiles when the phone has room; the pictures are already faded into the page colour, so a changed colour
  needs a new picture. `BorealThemeTest` checks that all words are readable.
- **Boulevard, new car, choices (28 Dec 2026, approved by him; he wants ONE version with everything, never several):**
  the avenue (`street`, LAND 3) is a six lane boulevard from his Gemini pictures: `street_ground` (two lanes, repeated),
  `street_field` (kerb and pavement, computed), `street_wall*` (four houses, 47.4 m by 26 m, alpha 0 = sky, 128 = wall, 255 = lit window).
  `roadOf` in `core.js` gives the avenue its own width and lane. One car for all roads: `car_b_day/night`, `tail_b` (lamps),
  `roof_b` (open glass roof), `paint_mask`; `dress` paints colour, plate and the word BOREAL (no Renault logo). The roof is open
  by day under a clear sky and closes by itself otherwise (`V.sunny`, `S.open`). Six gauges in `gauges.js` (his own drawing).
  Chosen on the phone under Arayüz, "Yol, araba ve gösterge" (`RoadLook`, pictures to touch, no drop-down lists: he dislikes them; `RoadView.GAUGE/PAINT/PLATE/PLATE_TEXT`, names in `RoadPolicy`).
  His own plate text stays on the phone, never in the repo. Compass: `DriveGuard.bearing`.
- **The car reacts like the real one (his wish, 28 Dec 2026, all from GPS, about 1 s late):** `launch` in `scene.js`: hard start (over 2.6 m/s²
  below 26 km/h) spins the wheels with smoke and tyre marks, a full braking dives and flashes the lamps.
  Bending the road with the real bends was built and taken out at once ("çok abartı, saçma"): do not build it again. Stations are grouped by kind of music in `tv/radyo.m3u`.
- **Before a release open EVERY phone page and every list in his size** (560x1244 at 240 dpi, dark and light theme): he found a cut
  bottom menu and an ugly drop-down list himself and was angry ("Tasarım ajanı uyuyor mu").
- **After his first drive with build 133 (28 Dec 2026; the work is on `boreal-sinema`, not released: "sürüme girme"):** the road was
  blurred, stuttered and froze. Causes: `measure()` counted the way to the graphics chip as drawing (now two sizes are compared);
  600 images a picture with music (now about 240, `S.lite` fewer); the covered music page was painted (`PageMusic.setCovered`);
  "too slow" was final (now `?low` after 30 s, and `watchPictures` restarts a road that stands still). Steps in `app.js` (`STEPS`,
  `judge`): only the scenery gets smaller, the canvas with car and plate stays sharp; a step that does not help is taken back.
  His car window is about 2.9:1: `S.low` keeps the wheels on the screen, test pictures at 1280x450.
  Music of other apps: `OtherMusic` (notification access, row in "Asistan ve yol"; no notifications are read), rhythm invented (`guess`).
  Routes: `CarRouteStarter.endOldGuidance` takes the guidance for a moment so that the map drops its old route instead of adding a stop;
  `RETURN_AGAIN` brings Boreal back when the map comes up late. Both untested in the car. TV: 404 is a busy server
  (`LiveRecovery.isTemporary`). A chosen channel of which nothing comes for 10 s is asked again,
  each time over the other HTTP library (`ExoPlayerEngine.otherWay`; seen in CI: 30 s of silence, then VLC played it at once). TRT 2, Spor, Spor Yıldız, Belgesel answer 403 outside Turkey: not checkable from here.
- **Approved with "Olur" (28 Dec 2026, 17:06) and built:** large microphone at the lower left (`CinemaOverlay.SIDE/MIC`, always there, no longer
  among the keys; the road moves its gauge by `side`). YouTube Music on large covers (`CinemaMusic` over the official page): Sürekli çaldıkların
  (the site's "Tekrar dinleyin" shelf), Senin için, Listelerim, Sıradaki; `MusicPageScript.lists/open` read the elements' own `data` and press them,
  `PageMusic.Tile/Shelf` carry them. Tried against the real site signed out; "Tekrar dinleyin" and own lists need his account and are untested.
- **Routes by voice, his words "herşeyi anlasın":** `CarSpeech` takes "gideceğim, uğrayalım, bırak, yönlendir, rotayı ... çevir"; "şuraya / bir yere"
  opens the list of places (`WHERE`); a place that is not sure, or "yanlış burası", "önerileri getir", "konumları getir", "başka yer" (`SUGGEST`)
  brings what the Geocoder found with its distance (`CarRoutes.suggest`, `CinemaVoice.offer`), last row: search on the map.
- Next job, only when he says "başla": one touch on the update loads it in the background, no page in between; the car entry must stay.
- **Radio:** key "Radyo" lists `tv/radyo.m3u` (packed in the APK, refreshed once a day from `boreal`,
  `ReadyStations`; a station is known by its name) over the road, a station plays over the road with its
  name, lights follow its sound (`SoundBands`, fed by `SoundTap` in `ExoPlayerEngine`; the sink is about a
  second ahead, so values wait until they are heard). Keep `tv/radyo.m3u` equal on `boreal` and the release
  branch too.
- Live TV (`modules/exoplayer`, `LiveRecovery`): stations keep 1 to 45 minutes, so a channel starts
  about 50 s behind the newest picture and loads that reserve (short losses are not seen); after an
  error, a busy server (5xx) or 15 s without any new data the same channel is loaded again for minutes
  instead of ending. In the car at most 1920x1080 and 5 Mbit/s. NOW's own server often hangs.
- Videos go on where they were left (`WebResumePolicy/Tracker`, owner's wish): saved every 5 s and
  when a video is left, put back about 1 s after it is opened again; the YouTube key returns to a
  video left for the TV and plays it. Netflix and Prime Video keep the place in the account.
- "Boreal Medya" stays in the APK (listing, steering keys, player card) although the owner has no use
  for it: he can hide it in Android Auto's launcher settings. Do no work on it.
- Installing (owner's phone runs Xiaomi HyperOS): "Paket geçersiz göründüğünden uygulama yüklenemedi" on
  27 Dec 2026 was most likely a damaged download (weak Wi-Fi in the car): the same build 100, downloaded
  again, installed at once. A damaged APK still shows its name and icon, only the signature check fails.
  So first have him delete the file and download it again on a good connection; for that error do not send him through
  KingInstaller or let him delete the installed app. Whether updates over the old version work on his
  phone is not known yet (he had deleted the old one); they do on Android 14, 15 and 16 emulators.
  After deleting the app the sign-ins and the exact location permission are gone (no picture without it).
- Channels: `tv/turkiye.m3u` on branch `boreal` (read by the app once a day, so fix dead addresses
  there, no new APK needed): only the broadcasters' own free streams. Seeded as the first TV list.
  The same file is packed into the APK (`sourceSets.main.assets`, `BundledChannels`) and used at once
  when nothing was downloaded yet; keep `tv/turkiye.m3u` equal on `boreal` and the release branch.
  The TV key never opens or remembers the radio list (`CinemaPolicy.isDefaultRadioUrl`); an empty root
  drops its cached children so that "try again" loads again.
- Netflix, Prime Video, TV+, beIN CONNECT and YouTube Music always open in their computer version
  (`StreamingServices.usesComputerVersion`, owner's decision: the phone version only offers the app); no DRM
  tricks. The setup guide has a step that opens the sites on the phone so that the car shares the sign in. A page film hides the keys
  (`WebCinemaWatch`). Mirroring the real apps gives a black picture; do not try it again.
- Android Auto entries: `CarService` ("Boreal", the picture) and the media service ("Boreal Medya",
  sound only). NO navigation entry: the owner's car shows Google Maps on its second screen and Boreal
  must not take it. The `FullScreenApp*` classes stay unregistered in the source.
- Car preview on a phone or emulator: `am start -n <package>/me.aap.fermata.ui.activity.MainActivity
  --ez boreal_car_preview true` (used by `scripts/boreal_smoke.py`). CI builds and
  signs; for a quick look without CI, Gradle also works in the agent sandbox with a Maven mirror and
  the emulator with `ANDROID_I_WANT_MY_TCG=yes` (slow, and its ATD image never shows video).
  `frames()` in the smoke test counts the pictures of a channel that reach the screen. Until 27 Dec 2026
  the preview showed every channel black: its `VideoView` was registered as the car's own screen
  (it must use `getRuntimeHostMode()`). YouTube asks CI's addresses to sign in or to solve a captcha: its
  playback cannot be checked there; do not work around that. On a fresh emulator Play services update
  themselves once and Android then closes every app that uses them: not a crash of Boreal.
- Look (phone): theme "Boreal" is `values/theme_{dark,light}.xml` and follows the system day/night setting. Icon (his choice "koyu", 27 Dec 2026): pale "B" with a cut-out cedar on dark green, a picture
  (`boreal_icon`, `boreal_badge` with round corners; `dem_mark_mono` and `notification` are vectors).
- **Phone look of 28 Dec 2026 (his own drawings, approved "Olur"; he wants to see and approve every design before it goes in):**
  home without scrolling: picture, setup button, seven photo tiles with a sign and a coloured line (TV, Radyo, YouTube, Netflix,
  Prime Video, TV+, wide beIN CONNECT), pill shaped bottom menu (`boreal_menu_bg/item`). `HomePicture.spaceDp` and
  `DashboardGridPolicy.tileHeight` make it fit. Radio has a tile of its own and is no longer listed inside TV (`TvRootItem.isRadioSource`).
  "Arayüz": name of the page at its top (`boreal_settings`, no tool bar), eight themes at once (`ThemePicker`, never scrolling),
  "TV kalitesi" (`QualityPicker`, `PictureLimit`: automatic, 480, 720, 1080), rows with signs. Theme "Boreal" is dark by day too.
  Gemini: `GeminiText` goes on to spare models when Google is busy (503 on his phone), "Düşünüyorum…" stays until the answer.
- **Phone home (owner's decision, 26 Dec 2026, about the old tiles: "Bunları isteyen oldu mu?"):** the name, one setup
  button (`boreal_setup`), one quiet line (`boreal_trip`: update ready, else today's drive, else nothing), seven tiles TV, Radyo,
  YouTube, Netflix, Prime Video, TV+, beIN CONNECT (`DashboardModelBuilder`, pictures drawn by us in Blender,
  `dashboard_featured_item`, full photos `tile_*` without icons, gradient of `TilePalette` until they are
  decoded, height from `DashboardGridPolicy.tileHeight`) and the bottom menu (home, settings). Do not add anything to it and
  tell the owner about every visible screen that a change leaves as it was. Not shown any more, code and
  strings kept: the top strip (`PhonePlaybackCarHeaderController`, "Araçta aç"), the tool bar on the home
  (`TopBarPolicy`), voice button, speed limit chip (the lock itself is unchanged), YouTube Music,
  Spotify, radio, Harita, Eve git, İşe git, favourites and recent shelves, movies/places/quiz/trip cost
  groups (`HomeGroups`), web shortcuts, mirroring, media, equalizer, games, child mode.
  Colours must be read from a view's context: `getLocalizedContext` has no theme (dark text on dark).
- Official app icons (Netflix, Prime, YouTube, YouTube Music, Spotify) are read from the installed app at run time (`AppIcons`, `PackageIconCache`, `<queries>` only); none shipped, generic icon if missing. A "Harita + TV" tile was built and removed again (black screen in the car, phone mirror never started; Android Auto only gives apps the centre screen, never the instrument cluster): do not rebuild it; phone-only setup guide in
  `setup/SetupGuideActivity` (`setup_status` is reserved for self-repair). No Mola artwork.
- Features: steering keys + double press (`action/VoiceTriggerKeys`), ExoPlayer-first live
  streams (`FastStartPolicy`), TV hide/delete/restore (`media/lib/HiddenItems`), favourite
  categories (`ui/fragment/FavoriteCategory*`), speed lock and warning (`drive/`).
- Android Auto repair and touch control (`privileged/`, `setup/RepairActivity`, first step of the
  setup guide): shell rights lent by the user through wireless debugging (libadb-android from
  JitPack, Android 11+) or Shizuku; self reinstall with installer `com.android.vending`. Only
  `privileged/ShellCommand` (fixed allowlist) may produce commands. Touch control on the mirrored
  picture is off until the phone consent, and `drive/PhoneInputPolicy` blocks it unless a car
  screen is watched, uncovered and parked; never loosen this. This deliberately replaces the
  "no installer spoofing / no touch injection" rule in `MASTER_CONTEXT.md` for Boreal.
- Android Auto listing (Android 14+ lists only apps installed by "com.android.vending", so the setup
  guide starts with the repair): `AutoFermataMediaService` carries the MediaBrowserService filter like the published
  Mola (3.0 had removed it; on the owner's phone Android Auto knew Boreal but did not list it).
  Unverified on the car whether this is enough.
- **"Boreal" gone from the car, only the empty "Boreal Medya" left (28 Dec 2026, after his update to build 125):** an update over the
  installed app loses the store's record. `update/StoreRecord` asks the installer for the record (updates and the button "Boreal'i
  arabada göster" on the home and the repair page, which installs the app over itself). Tried: works on Android 11; Android 14 with
  Google's installer drops it on purpose ("The given installer package name ... is invalid"), then the page says so and wireless
  debugging / Shizuku is left. Seen on his own phone (28 Dec 2026): build 133 installed with KingInstaller
  brought "Boreal" back at once, it was missing before. So KingInstaller is the known good way for him until our own update is seen to keep the entry
  (not tried on his phone yet). The media entry is drawn by Android Auto and can never be full screen.
- Games (`games/`, `values*/games_strings.xml`): native offline games. In a car they and video are
  blocked while `drive/MotionTracker` is confident the car moves (video above 20 km/h, games above
  3; weak or no GPS keeps the last confident state, initially standing; reopens after 15 s
  standstill; missing location permission locks).
- YouTube screen (`modules/web/.../yt/BorealYt*`): button rail (home, search with voice/recent/
  topics, Videos list with thumbnails, play-next queue with thumbnails, playback: autoplay, speed,
  quality, captions) around the mobile site; same entries in the full screen video menu. Autoplay
  off and the queue work by pausing just before the end. Media and steering "next"/"previous" go
  through `YoutubeWebView.prevNext` -> `BorealYtController.advance`: next plays the Boreal queue,
  previous the `BorealYtHistory` (videos of this session); with nothing of ours the page's own
  button is used. Quality (`BorealYtQuality`): remembered choice auto / best / a level, applied
  to every video from the levels the player itself reports (page event `JS_BOREAL_QUALITY`, Java
  picks, falls back to the highest lower level); speed is remembered too. Thumbnails are read by
  the page (canvas, `JS_BOREAL_THUMB`; DOM address or the standard ytimg one), Java makes no
  network call; pictures the page may not read just stay blank. Self check (`BorealYtHealth`,
  `SELF_CHECK`, 5 s after a page, at most every 5 min per kind) logs `web_page/yt_selfcheck`
  (state, reason, count, type) and, when the player API is gone, hides quality and subtitle
  controls with one message. Page CSS is cosmetic only; no extraction library, no ad blocking.
  Third renderer crash in 2 minutes reopens YouTube home (`BorealCrashLoopGuard`). Strings:
  `modules/web/src/main/res/values*/boreal_youtube_strings.xml`. Unverified against live YouTube
  (quality picking, thumbnails, self check, keys in the car).
- Movies and series (`ui/fragment/StreamingServices`): official services
  only, by name, no logos; phone opens the installed official app, car screen and fallback use the
  browser (speed lock covers the whole browser). No DRM tricks, no unlicensed sites; Netflix and
  Prime Video use the ordinary desktop site switch.
  Browser: `WebSchemePolicy` ignores "open in app" links. Playback in WebView/car is unverified.
- Music group (`ui/fragment/HomeGroups`, `StreamingServices.MUSIC`): YouTube Music always opens
  music.youtube.com in the Boreal browser (user signs in on the site; no resume of single songs,
  the tile reopens the last page); Spotify opens the installed official app on the phone, else
  open.spotify.com in the browser with a plain note (Premium/Widevine are Spotify's). A tile
  explains that Android Auto lists Spotify itself. Browser pages are under the speed lock like
  all web pages; the Spotify phone app is outside Boreal. Screen-off audio, sign-in and playback
  are unverified.
- Continue watching: local files use Fermata's own saved positions (written on pause/stop);
  web and YouTube videos as above (not live, not under 2 min);
  movie tiles reopen the last page; YouTube no longer returns to Home from a video page.
- Home groups (`ui/fragment/HomeGroups`): movies, places (`assistant/CarPlaces`, handed to the
  maps app), family and trip (child mode with offline tales / own media / radio search, voice
  quiz `assistant/Quiz`, `assistant/TripCost` from user entered values only).
- Optional audio resume on car connection: `auto/CarAutoResume` (off by default).
- Assistant (`assistant/`, `ui/activity/AssistantController`): offline wake word "Kankam" (Vosk;
  model fetched on first use, checksums in `assets/assistant/`, checked by CI), spoken replies,
  typed input, car phrases (`CarCommand`), optional Gemini text/live chat with the user's own key.
  The grammar ignores a leading "Kankam", "Boreal" or "Mola". Strings are Turkish only
  (`values/assistant.xml`). It shows no picture of its own; what it opens is under the speed lock.
- Error log: "Hata kayıtlarını paylaş" (settings, and once after a crash) shares the existing
  diagnostics ZIP. Never record free text, positions or URLs; new categories/events must be listed
  in `diagnostics/DiagnosticSchema`, attribute keys in `DiagnosticSanitizer`.
- Unverified on real hardware: installation on the owner's phone, Android Auto visibility
  (sideloaded builds may need KingInstaller, see `MASTER_CONTEXT.md`), everything in the car
  (steering keys, GPS speed, speed cover, games gate), microphone, wake word, AI chat, TV menus,
  self-update, pairing, Shizuku, self reinstall, whether Android Auto then lists Boreal, touch control
  and its mapping, YouTube controls against the live site. The emulator smoke test covers only install,
  home, setup guide, repair screen, games, the Netflix tile, the YouTube rail with its search and
  playback pages and the error-log offer with share sheet after a forced crash, on a phone.
- The other documents in the repo describe Mola / FermataX history; their release rules
  (`distribution/`, docs page) are for Mola releases, not Boreal test builds.
- Speed rules (boreal-akici review): no disk or network work on the main thread; periodic main
  thread work (tiles, shelves, `WebResumeTracker`, games gate) must skip unchanged state;
  `VoskWakeListener.stop()` must not wait while the model is still loading. Unmeasured on hardware.
