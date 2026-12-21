# CapturAI / Tarmac Hardware Compatibility Assessment

Date: 2026-12-21

## Device facts supplied by the owner

- Android version reported by the head unit: Android 13
- SoC string shown by the head unit: UIS8141E, quad-core 1.3 GHz
- Memory shown: 4 GB RAM + 64 GB storage
- Display: 1280 x 720
- MCU: XC_815_F15_GD15P32F32, version 1.0, dated 2024-05-08
- Bluetooth: 8.1.0-27_Built-in
- CAN protocol string: RN V1.04.102BYPS
- Baseband strings: FM_BASE_17C_W18.39.6_P15 and MARLIN3E_TRUNK_W23.31.3

These are values transcribed from the owner's photos; they are not independently verified by ADB.

## Tarmac status and compatibility

- Tarmac 0.5.0 is an early test release. Its README says 0.4.0 had been tested with an iPhone on an Android phone, but not yet on DUDU or FYT head units; 0.5.0's new screens were checked in an emulator and screenshots, not in a car.
- Tarmac supports Android 7.0+ and offers wireless CarPlay over the built-in head-unit hotspot, Wi-Fi Direct, or an existing shared Wi-Fi network, plus USB where the head unit exposes a USB data port.
- Tarmac documents adapters for FYT/DUDU and TEYES, but this is not proof that this particular UIS8141E/MCU/firmware combination works.
- Public UIS8141E/SC7731 hardware references commonly describe a 32-bit ARMv7-A Cortex-A7 quad-core at 1.3 GHz. The Tarmac 0.5.0 release is catalogued as containing arm64-v8a, armeabi-v7a, x86 and x86_64 variants, so the known 32-bit ARM ABI should not by itself block installation. The actual ABI on this specific unit remains unverified.
- The owner's reported Android 13 / 4 GB / 64 GB combination differs from common published UIS8141E reference configurations (often Android 8.1 and lower memory/storage). Treat the displayed specifications as unverified until checked from Android build properties / ADB; do not flash firmware or infer compatibility from the SoC label alone.

## What the owner's Tarmac screenshots establish

- Tarmac installed and launched far enough to show its setup wizard and Home / Settings screens on the head unit.
- The pairing flow did not yet select an iPhone ("No iPhone chosen yet"). The iPhone's Bluetooth settings showed the head unit as visible, but the pairing/selection handshake was not completed.
- In Tarmac's connection setup, Wi-Fi Direct was selected. The optional "Pause the car's Wi-Fi search during CarPlay · needs ADB" switch was on.
- The car's built-in hotspot status was shown as off on Home. No successful CarPlay session has been demonstrated.
- USB debugging appeared off in the Android developer settings. The optional ADB-dependent Wi-Fi-scan pause therefore should not be relied upon. Core Wi-Fi Direct connection does not inherently require ADB according to Tarmac's connection documentation.

## Safe next test plan (no MOLA changes)

1. Keep MOLA installed and unchanged. Test only Tarmac; close the factory projection app (ZLink/TLink or similar) only for the duration of a Tarmac test, if present.
2. First try the Tarmac-supported built-in car hotspot path if the head unit actually exposes a usable hotspot: enable the car hotspot in Android settings, prefer 5 GHz if offered, enter the exact SSID/password in Tarmac, keep iPhone Bluetooth and Wi-Fi on, pair the phone with the car, then use Connect phone / Choose iPhone.
3. If no usable car hotspot exists, try Wi-Fi Direct with its optional ADB-dependent pause switch turned off. Keep the preferred channel at Auto initially.
4. Do not select the experimental "import car hotspot details" / ADB route; it is not needed for the first basic connection test.
5. Do not change MCU, CAN profile, firmware, developer GPU settings, USB configuration, or MOLA source code.
6. If pairing or projection fails, capture Tarmac's Diagnostics report from the app; redact Wi-Fi passwords and personal identifiers before sharing.

## Conclusion

The device meets Tarmac's stated Android version requirement, and the likely ARMv7 ABI has a matching Tarmac release variant. However, there is no confirmed in-car Tarmac validation for this exact UIS8141E/MCU configuration. Treat it as a cautious test candidate, not a confirmed compatible device. The safest path is a separate Tarmac test, beginning with built-in hotspot if available and otherwise Wi-Fi Direct with ADB-only extras disabled.

## Sources

- Tarmac README: https://github.com/Altair571/tarmac/blob/main/README.md
- Tarmac install guide: https://github.com/Altair571/tarmac/blob/main/docs/INSTALL.md
- Tarmac connection setup: https://github.com/Altair571/tarmac/blob/main/docs/CONNECTION_SETUP.md
- UIS8141E / SC7731 device reference: https://4pda.to/forum/index.php?showtopic=1053063
- Tarmac 0.5.0 architecture/release catalogue: https://diplay.org/community/?lang=en


## Additional research update (2026-12-21)

A further search found community reports specifically about UIS8141E / SC7731:
- A community compatibility table says UIS8141E / SC7731E units using Android's own Bluetooth stack have worked with some other DiPlay builds (referencing upstream issues #274 and #315), but this does not prove Tarmac 0.5.0 works on this particular unit.
- A separate ARMv7 UIS8141E DiPlay port is described as source-only, with no public installable release APK and no confirmed genuine CarPlay session. It changes legacy system interfaces and hotspot handling; it is not a safe drop-in APK for this vehicle.
- Therefore do not replace Tarmac with that experimental fork and do not flash or patch the head unit.

Updated assessment:
- Tarmac remains the least invasive test because it is an ordinary APK and the user's photos already show it launching.
- The likely ARMv7 architecture is not a blocker if the installed Tarmac APK includes armeabi-v7a, but Bluetooth/Wi-Fi Direct vendor implementation and accessory authentication remain the real unknowns.
- The next useful evidence is a Tarmac diagnostic report from this unit after one controlled connection attempt. The owner should not change developer GPU options, MCU/CAN settings, firmware, or MOLA.
- If the installed Tarmac 0.5.0 app's connection screen still says no iPhone chosen, the immediate task is to complete the app's Bluetooth pairing / Choose iPhone step first; repeatedly changing Wi-Fi settings before this is premature.

References:
- Tarmac README and release status: https://github.com/Altair571/tarmac
- UIS8141E community compatibility discussion: https://github.com/Boring206/DiPlay-T8
- UIS8141E source-only ARMv7 port discussion: https://bydtalk.com/d/100-uis8141eandroid-81-diplay-armv7
- UIS8141E hardware reference: https://4pda.to/forum/index.php?showtopic=1053063
