# MOLA APK Validation

This file records the validation gates for the isolated MOLA ARM32 fix branch.

- Preserve the previously verified APK from commit 17d1559fca39ee3e8fa2a5e6895d465b54338374.
- Keep APK signing stable and fail the build if the persistent signing certificate changes.
- Run emulator scripts explicitly under Bash.
- Require foreground activity, visible MOLA-owned UI content, and no MOLA crash or ANR before marking emulator validation successful.
- Do not install an unverified artifact on the vehicle head unit.

The validation workflow is .github/workflows/build-mobile-arm32.yml.
