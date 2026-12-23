# MOLA Mobile compatibility validation

Current target build: MOLA 2.2.4 (versionCode 325), package `me.app.fermataX.debug`.

The CI build validates the standalone APK manifest, package ID, APK signature and DEX inventory before device tests. The emulator matrix covers Android API 27 and API 33 to account for different UIS8141E firmware variants.

GitHub Linux runners do not expose hardware virtualization to the Android Emulator. The emulator job must set `ANDROID_I_WANT_MY_TCG=yes` so the emulator uses software CPU translation (TCG) instead of failing at startup with `Software CPU emulation (-accel off) is not supported`.

APK static checks are necessary but do not certify the user's head-unit firmware. Final validation still requires installation and launch on the Renault Captur unit itself.

The signature check runs twice: once at API 23 to exercise the legacy JAR/v1 verification path, and once using the APK's manifest minimum SDK (API 24) to verify the v2 scheme used by supported Android 7+ devices. A v1=false result when verifying only from API 24+ is not proof that the JAR signature is absent; the verifier chooses schemes based on the requested platform range.
