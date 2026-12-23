#!/usr/bin/env bash
set -Eeuo pipefail

APK_PATH="${1:-out/Mola-Mobile-ARM32.apk}"
PACKAGE_NAME="me.app.fermataX.debug"
OUTPUT_DIR="out"

mkdir -p "$OUTPUT_DIR"
test -s "$APK_PATH"
sha256sum "$APK_PATH" | tee "$OUTPUT_DIR/apk-sha256.txt"

adb wait-for-device
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0
adb logcat -c

adb install -r -g "$APK_PATH" | tee "$OUTPUT_DIR/install.txt"
adb shell dumpsys package "$PACKAGE_NAME" > "$OUTPUT_DIR/package-before-launch.txt"
adb shell monkey -p "$PACKAGE_NAME" -c android.intent.category.LAUNCHER 1 | tee "$OUTPUT_DIR/launch.txt"

FOUND_FOREGROUND=0
for attempt in $(seq 1 60); do
  adb shell dumpsys activity activities > "$OUTPUT_DIR/activities-current.txt"
  if grep -E 'mResumedActivity|topResumedActivity' "$OUTPUT_DIR/activities-current.txt" | grep -q "$PACKAGE_NAME"; then
    FOUND_FOREGROUND=1
    break
  fi
  sleep 2
done

sleep 8
adb exec-out screencap -p > "$OUTPUT_DIR/mola-screen-final.png"
adb shell uiautomator dump /sdcard/mola-window.xml > "$OUTPUT_DIR/uiautomator.txt" 2>&1
adb pull /sdcard/mola-window.xml "$OUTPUT_DIR/window.xml" > "$OUTPUT_DIR/window-pull.txt" 2>&1

# Android API 33 CI emulators can briefly raise a System UI ANR dialog during
# first-user initialization even while MOLA is already the resumed activity.
# Select Android's explicit "Wait" action, then re-check the app surface.
for attempt in 1 2 3; do
  if ! grep -Eiq "isn.t responding|is not responding|yan.t vermiyor|yanıt vermiyor" "$OUTPUT_DIR/window.xml"; then
    break
  fi
  wait_xy="$(python3 - "$OUTPUT_DIR/window.xml" <<'PY'
import re
import sys
import xml.etree.ElementTree as ET

try:
    root = ET.parse(sys.argv[1]).getroot()
except Exception:
    raise SystemExit(0)
for node in root.iter("node"):
    if node.attrib.get("text", "").strip().lower() in ("wait", "bekle"):
        match = re.fullmatch(r"\\[(\\d+),(\\d+)\\]\\[(\\d+),(\\d+)\\]", node.attrib.get("bounds", ""))
        if match:
            x1, y1, x2, y2 = map(int, match.groups())
            print((x1+x2)//2, (y1+y2)//2)
            break
PY
)"
  if [ -z "$wait_xy" ]; then
    break
  fi
  adb shell input tap $wait_xy
  sleep 12
  adb shell uiautomator dump /sdcard/mola-window.xml > "$OUTPUT_DIR/uiautomator.txt" 2>&1
  adb pull /sdcard/mola-window.xml "$OUTPUT_DIR/window.xml" > "$OUTPUT_DIR/window-pull.txt" 2>&1
done

adb exec-out screencap -p > "$OUTPUT_DIR/mola-screen-final.png"
adb shell dumpsys activity activities > "$OUTPUT_DIR/activities.txt"
adb shell dumpsys package "$PACKAGE_NAME" > "$OUTPUT_DIR/package-after-launch.txt"
adb shell dumpsys activity services "$PACKAGE_NAME" > "$OUTPUT_DIR/services.txt" 2>&1 || true
adb logcat -d -t 20000 > "$OUTPUT_DIR/logcat.txt"
grep -E 'mResumedActivity|topResumedActivity' "$OUTPUT_DIR/activities.txt" > "$OUTPUT_DIR/foreground.txt" || true
grep -E 'FATAL EXCEPTION|ANR in|me.app.fermataX.debug|FermataMediaService|service_connect|AndroidRuntime' "$OUTPUT_DIR/logcat.txt" > "$OUTPUT_DIR/mola-logcat-filtered.txt" || true
file "$OUTPUT_DIR/mola-screen-final.png" | tee "$OUTPUT_DIR/screenshot-info.txt"

if grep -Eiq "isn.t responding|is not responding|keeps stopping|has stopped" "$OUTPUT_DIR/window.xml"; then
  echo "::error::Android displayed a system/app not-responding dialog; emulator result is invalid."
  exit 1
fi
if [ "$FOUND_FOREGROUND" -ne 1 ] || ! grep -q "$PACKAGE_NAME" "$OUTPUT_DIR/foreground.txt"; then
  echo "::error::MOLA did not become the resumed foreground activity."
  exit 1
fi

if grep -q "ANR in $PACKAGE_NAME" "$OUTPUT_DIR/logcat.txt"; then
  echo "::error::MOLA reported an ANR."
  exit 1
fi
if grep -A 8 'FATAL EXCEPTION' "$OUTPUT_DIR/logcat.txt" | grep -q "Process: $PACKAGE_NAME"; then
  echo "::error::MOLA crashed during launch."
  exit 1
fi
if grep -q 'ANR in com.android.systemui' "$OUTPUT_DIR/logcat.txt"; then
  echo "::error::Android System UI became unresponsive; emulator result is invalid."
  exit 1
fi

if [[ "${MOLA_REQUIRE_ACCESSIBILITY:-true}" == "true" ]]; then
  python3 - "$OUTPUT_DIR/window.xml" "$PACKAGE_NAME" <<'PY'
import sys
import xml.etree.ElementTree as ET

path, package = sys.argv[1], sys.argv[2]
root = ET.parse(path).getroot()
matching = [
    node for node in root.iter("node")
    if node.attrib.get("package") == package
]
if not matching:
    raise SystemExit(f"No accessibility nodes owned by {package} were found.")
visible = [
    node for node in matching
    if node.attrib.get("text", "").strip()
    or node.attrib.get("content-desc", "").strip()
]
if not visible:
    raise SystemExit(f"No visible text/content description found in {package} UI.")
for node in visible[:12]:
    print(
        "UI:",
        node.attrib.get("class", ""),
        node.attrib.get("text", "") or node.attrib.get("content-desc", "")
    )
PY
else
  echo "Accessibility text assertion disabled for legacy reference APK; foreground launch and crash checks remain enforced."
fi

python3 scripts/ci/verify-mola-screenshot.py "$OUTPUT_DIR/mola-screen-final.png"\n\necho "MOLA emulator smoke test passed on API level ${ANDROID_API_LEVEL:-unknown}."
