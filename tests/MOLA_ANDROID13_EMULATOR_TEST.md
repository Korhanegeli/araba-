# MOLA Android 13 emulator validation

This marker records the request to validate the Mobile ARM32 APK on an Android 13 emulator. The `emulator-test` job in `.github/workflows/build-mobile-arm32.yml` installs the APK, launches `me.app.fermataX.debug`, and captures foreground activity and logcat diagnostics.
