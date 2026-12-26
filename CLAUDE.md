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
- Updater: reads `yazilimvar-design/araba-` releases tagged `boreal-final-*`
  (`Boreal-universal.apk` + `update-boreal.json`); CI sets versionCode = 1000 + run number.
  Updating over an installed build needs the stable signing secret.
- Names: user-visible strings are in `fermata/src/{main,auto}/res/values*`. Boreal additions go in
  `values*/boreal_strings.xml` (every locale needs each key; only en and tr are translated). Left as
  "Mola" on purpose: attribution lines and the dashboard tile for the original Mola website
  (`mola_mark`). Icons: `dem_mark*`, `dem_icon_bg`, `notification` draw the Boreal "B".
- **Car screen (`ui/fragment/Cinema*`, approved 26 Dec 2026; replaces the dashboard in the car, the
  phone keeps the dashboard):** full screen video, and only small keys along the bottom: TV, YouTube,
  Netflix, Prime Video, play/pause (back key on web pages). `CinemaPolicy` holds the rules (HOME idle
  picture + channel list, BROWSE page with docked keys, WATCH keys and list hide by themselves and
  return on touch). `CinemaOverlay` is attached in `MainActivityDelegate.init` whenever
  `usesAutomotivePresentation()`; tool bar, player panel, floating and home buttons never show there.
  `CinemaMenu` lists channels (starts in the first group, remembers the last one) or, over a playing
  YouTube video, the page's videos (`CinemaPage`). Under the speed cover the keys stay, the list goes.
  The owner wants nothing else there: no map, no gauges, no phone videos, no extra tiles.
- **OPEN FAULT (26 Dec 2026, run 90, commit 6ac45c3, not released):** the car's TV list opened on the
  radio list ("Türk radyoları"). `TvRootItem.loadAvailableSources` skips a source that fails to load, so
  when the channel list cannot be downloaded only the radio list is left; `CinemaMenu.open(descend)`
  then walks into the first folder it finds and `bind` remembers it for the next start. To fix: never
  walk into or remember the radio list from the TV key, show the retry note instead, and ship a copy of
  `tv/turkiye.m3u` in the APK for when the download fails; add a test for it. Last released build: 88
  (commit 23af2e3, old phone home, same fault possible).
- Channels: `tv/turkiye.m3u` on branch `boreal` (read by the app once a day, so fix dead addresses
  there, no new APK needed): only the broadcasters' own free streams. Seeded as the first TV list.
- Netflix and Prime Video always open in their computer version (`StreamingServices.usesComputerVersion`,
  owner's decision: the phone version only offers the app); no DRM tricks. The setup guide has a step
  that opens both sites on the phone so that the car shares the sign in. A page film hides the keys
  (`WebCinemaWatch`). Mirroring the real apps gives a black picture; do not try it again.
- Android Auto entries: `CarService` ("Boreal", the picture) and the media service ("Boreal Medya",
  sound only). NO navigation entry: the owner's car shows Google Maps on its second screen and Boreal
  must not take it. The `FullScreenApp*` classes stay unregistered in the source.
- Car preview on a phone or emulator: `am start -n <package>/me.aap.fermata.ui.activity.MainActivity
  --ez boreal_car_preview true` (used by `scripts/boreal_smoke.py`). CI builds and
  signs; for a quick look without CI, Gradle also works in the agent sandbox with a Maven mirror and
  the emulator with `ANDROID_I_WANT_MY_TCG=yes` (slow, and its ATD image never shows video).
- Look (phone): dark green themes in `values/theme_{dark,light}.xml`, default follows the system day/night
  setting. Emblem: dark green "B" with a cut-out cedar on a pale mist plate (`boreal_emblem`,
  `dem_mark*`, `dem_icon_bg`, `notification`).
- **Phone home (owner's decision, 26 Dec 2026, about the old tiles: "Bunları isteyen oldu mu?"):** the name, one setup
  button (`boreal_setup`), four tiles TV, YouTube, Netflix, Prime Video (`DashboardModelBuilder`,
  `dashboard_featured_item`, gradients in `TilePalette`, 4.5:1 checked, height from
  `DashboardGridPolicy.tileHeight`) and the bottom menu (home, settings). Do not add anything to it and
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
  web and YouTube videos use `WebResumeTracker`/`WebResumePolicy` (not live, not under 2 min);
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
