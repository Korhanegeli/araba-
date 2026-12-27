#!/usr/bin/env bash
set -euo pipefail

APK="captur-agent/app/build/outputs/apk/debug/app-debug.apk"
APP_ID="com.korhanegeli.capturdiagnostic.screenreport"
ACTIVITY="$APP_ID/com.korhanegeli.capturdiagnostic.MainActivity"

test -s "$APK"
echo "Installing: $APK"
adb install -r "$APK"

# The API 27 test image predates BLUETOOTH_CONNECT; granting that permission
# is invalid there and is not required for the storage/report workflow.
SDK="$(adb shell getprop ro.build.version.sdk | tr -d '\r')"
echo "Emulator API level: $SDK"

# Ensure this run cannot pass because of a report left by an earlier attempt.
adb shell am force-stop "$APP_ID" || true
adb shell run-as "$APP_ID" rm -f cache/captur_latest_report.txt cache/captur_latest_report.tmp

adb shell am start -W -n "$ACTIVITY"
sleep 5
adb shell pidof "$APP_ID"
adb shell dumpsys activity activities | grep -F "$APP_ID"
adb exec-out screencap -p > captur-agent-smoke.png

python3 - <<'PY'
import re
import subprocess
import time
from pathlib import Path

APP_ID = "com.korhanegeli.capturdiagnostic.screenreport"
ACTIVITY = APP_ID + "/com.korhanegeli.capturdiagnostic.MainActivity"

def adb(*args, check=True, timeout=60):
    return subprocess.run(
        ["adb", *args], check=check, text=True, capture_output=True, timeout=timeout
    )

# wm size returns lines such as "Physical size: 1080x1920".
# Use a single escaped digit expression; the former double-escaped pattern
# searched for a literal backslash and could never match.
size_output = adb("shell", "wm", "size").stdout
match = re.search(r"(\d+)\s*x\s*(\d+)", size_output)
if not match:
    raise RuntimeError("Ekran boyutu çözümlenemedi: " + repr(size_output))
width, height = map(int, match.groups())
print(f"Emulator display: {width}x{height}")

def tap(x_ratio, y_ratio):
    x = max(1, min(width - 1, int(width * x_ratio)))
    y = max(1, min(height - 1, int(height * y_ratio)))
    adb("shell", "input", "tap", str(x), str(y))
    time.sleep(2)

def screenshot(path):
    result = subprocess.run(
        ["adb", "exec-out", "screencap", "-p"],
        check=True, capture_output=True, timeout=30
    )
    Path(path).write_bytes(result.stdout)

def wait_for_report(timeout=480):
    deadline = time.time() + timeout
    last_output = ""
    while time.time() < deadline:
        file_check = adb(
            "shell", "run-as", APP_ID, "ls", "-l",
            "cache/captur_latest_report.txt", check=False
        )
        last_output = file_check.stdout + file_check.stderr
        if file_check.returncode == 0 and "captur_latest_report.txt" in file_check.stdout:
            byte_check = adb(
                "shell", "run-as", APP_ID, "wc", "-c",
                "cache/captur_latest_report.txt", check=False
            )
            digits = re.search(r"(\d+)", byte_check.stdout)
            if byte_check.returncode == 0 and digits:
                byte_count = int(digits.group(1))
                if byte_count > 1000:
                    return byte_count
        time.sleep(3)
    raise RuntimeError(
        "Tam tarama raporu uygulama önbelleğine yazılmadı. Son çıktı: " +
        repr(last_output)
    )

def wait_for_main_activity(timeout=45):
    deadline = time.time() + timeout
    last = ""
    while time.time() < deadline:
        last = adb("shell", "dumpsys", "activity", "activities").stdout
        if APP_ID in last and ("mResumedActivity" in last or "ResumedActivity" in last):
            return
        time.sleep(2)
    raise RuntimeError("Uygulama ön planda doğrulanamadı: " + last[-1500:])

# API 27's emulator occasionally raises a System UI ANR dialog on the
# initial boot. Its UIAutomator accessibility tree is empty, so use the
# observed dialog's stable 'Wait' location before touching the app controls.
# If the dialog is absent, this harmlessly taps the app's report area.
tap(0.52, 0.56)
tap(0.52, 0.56)
wait_for_main_activity()
screenshot("captur-after-systemui-recovery.png")

# Main screen's primary scan button, centered near 20% of display height.
tap(0.515, 0.197)
report_size = wait_for_report()
print(f"PASS: full scan completed; report cache size={report_size} bytes.")
screenshot("captur-scan-completed.png")

# Verify the app's own persisted report survives Activity/process restart.
adb("shell", "am", "force-stop", APP_ID)
adb("shell", "am", "start", "-W", "-n", ACTIVITY)
time.sleep(5)
wait_for_main_activity()
cached = adb(
    "shell", "run-as", APP_ID, "wc", "-c",
    "cache/captur_latest_report.txt"
).stdout
cached_match = re.search(r"(\d+)", cached)
if not cached_match or int(cached_match.group(1)) != report_size:
    raise RuntimeError(
        "Rapor yeniden açılışta doğrulanamadı. Beklenen byte=" +
        str(report_size) + ", alınan=" + repr(cached)
    )
print("PASS: report cache persisted after Activity restart.")

# Dismiss a possible System UI ANR overlay again before exporting.
tap(0.52, 0.56)
# Export button lies below the report-view control on the main screen.
tap(0.515, 0.435)
time.sleep(8)
activities = adb("shell", "dumpsys", "activity", "activities").stdout.lower()
if "documentsui" not in activities and "documents" not in activities:
    screenshot("captur-saf-failure.png")
    raise RuntimeError(
        "SAF folder picker did not appear after export tap. Activity dump: " +
        activities[-2500:]
    )
print("PASS: Android SAF folder picker opened.")
adb("shell", "input", "keyevent", "BACK")
print("PASS: full scan, report persistence and SAF launch.")
PY
