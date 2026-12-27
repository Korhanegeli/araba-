# Third Party Notices

This file records external references considered for planned Xtream Codes support.

No code from the projects below has been copied into this repository by this preparatory change. If future work ports or copies implementation code, update this file with the exact copied components, copyright notices, and license text required by the source project.

## Project License

Fermata is licensed under GPL-3.0. See `LICENSE`.

## Libraries of the Android Auto repair and touch control helper

- libadb-android 3.1.1, (c) Muntashir Al-Islam, GPL-3.0-or-later OR Apache-2.0 (used under
  GPL-3.0): https://github.com/MuntashirAkon/libadb-android
- spake2-java (spake2-android 2.2.1), LGPL-3.0: https://github.com/MuntashirAkon/spake2-java
- Bouncy Castle (bcprov), Bouncy Castle Licence (MIT style): https://www.bouncycastle.org
- Conscrypt 2.5.3, Apache-2.0: https://github.com/google/conscrypt
- Shizuku API 13.1.5, MIT: https://github.com/RikkaApps/Shizuku-API

## Weather of the road screen

- Open-Meteo.com, data under CC BY 4.0 (https://open-meteo.com/en/licence), named on the "About" page.

## Pictures of the road screen, the home tiles and the icon

Made for Boreal by its owner with Google Gemini and taken apart for the moving scene
(`fermata/src/main/assets/yol`, `drawable-nodpi`). No material of Mola+ or Renault is used.

## Xtream References

### zGrav/xtream-iptv-player

- URL: https://github.com/zGrav/xtream-iptv-player
- License observed on 2026-06-28: AGPL-3.0
- Planned use: high-level reference for Xtream Codes endpoint flow and response fields.
- Notice: do not copy implementation code from this project without a specific AGPL/GPL compatibility review.

### ahXN00/OwnTV

- URL: https://github.com/ahXN00/OwnTV
- License observed on 2026-06-28: MIT
- Planned use: reference for streaming, low-memory parsing techniques around large IPTV/Xtream datasets.
- Notice: if implementation code is ported from this project, preserve the MIT copyright and permission notice.

### zaclimon/xipl

- URL: https://github.com/zaclimon/xipl
- Wiki: https://github.com/zaclimon/xipl/wiki
- License observed on 2026-06-28: Apache-2.0
- Planned use: reference documentation for Xtream Codes API endpoints and stream output formats.
- Notice: if implementation code or documentation text is copied from this project, preserve the required Apache-2.0 notices.

## Upstream Discussions

- Fermata discussion #434: https://github.com/AndreyPavlenko/Fermata/discussions/434
- Fermata discussion #727: https://github.com/AndreyPavlenko/Fermata/discussions/727

These discussions were reviewed for prior Xtream work and potential upstream coordination. Discussion #727 mentions an external Fermata Xtream mod, but that discussion does not provide source code to reuse.


## Assistant libraries and model

- Vosk (`com.alphacephei:vosk-android`), Apache-2.0, https://github.com/alphacep/vosk-api
- Vosk Turkish model `vosk-model-small-tr-0.3`, Apache-2.0, https://alphacephei.com/vosk/models
  (not part of the repository or APK; downloaded by the app on first use of the wake word)
- Java Native Access (`net.java.dev.jna:jna`), used under Apache-2.0, https://github.com/java-native-access/jna
- Weather data by Open-Meteo.com (CC BY 4.0; the free API is for non-commercial use)
- OkHttp and Okio, Apache-2.0, https://square.github.io/okhttp/
