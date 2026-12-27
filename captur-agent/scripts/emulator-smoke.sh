#!/usr/bin/env bash
set -euo pipefail

APK="captur-agent/app/build/outputs/apk/debug/app-debug.apk"
APP_ID="com.korhanegeli.capturdiagnostic.screenreport"

test -s "$APK"
echo "Installing: $APK"
adb install -r "$APK"
adb shell pm grant "$APP_ID" android.permission.BLUETOOTH_CONNECT || true
adb shell am start -W -n "$APP_ID/com.korhanegeli.capturdiagnostic.MainActivity"
sleep 4
adb shell pidof "$APP_ID"
adb shell dumpsys activity activities | grep -F "$APP_ID"
adb exec-out screencap -p > captur-agent-smoke.png

python3 - <<'PY'
import re
import subprocess
import time
from pathlib import Path

APP_ID = "com.korhanegeli.capturdiagnostic.screenreport"

def adb(*args, check=True, timeout=45):
    return subprocess.run(
        ["adb", *args], check=check, text=True, capture_output=True, timeout=timeout
    )

# API 27 emulators can expose an empty UIAutomator tree and may show a
# System UI ANR dialog. Use stable screen-relative taps and app-private
# report-cache verification instead of UIAutomator text matching.
size = adb("shell", "wm", "size").stdout
match = re.search(r"(\\d+)x(\\d+)", size)
if not match:
    raise RuntimeError("Emülatör ekran boyutu okunamadı: " + size)
width, height = map(int, match.groups())

def tap(x_ratio, y_ratio):
    x, y = int(width * x_ratio), int(height * y_ratio)
    adb("shell", "input", "tap", str(x), str(y))

def wait_for_report(timeout=360):
    deadline = time.time() + timeout
    last = ""
    while time.time() < deadline:
        p = adb("shell", "run-as", APP_ID, "ls", "-l",
                "cache/captur_latest_report.txt", check=False)
        last = p.stdout + p.stderr
        if p.returncode == 0 and "captur_latest_report.txt" in p.stdout:
            size_result = adb("shell", "run-as", APP_ID, "wc", "-c",
                              "cache/captur_latest_report.txt", check=False)
            if size_result.returncode == 0:
                digits = re.search(r"(\\d+)", size_result.stdout)
                if digits and int(digits.group(1)) > 1000:
                    return int(digits.group(1))
        time.sleep(3)
    raise RuntimeError("Tarama raporu uygulama önbelleğine yazılmadı. Son çıktı: " + last)

# Main screen: the primary scan button is centered at roughly 20% screen height.
tap(0.515, 0.197)
report_size = wait_for_report()
print(f"PASS: full scan completed; report cache size={report_size} bytes.")

# Relaunch to verify that the report survives Activity recreation.
adb("shell", "am", "force-stop", APP_ID)
adb("shell", "am", "start", "-W", "-n",
    APP_ID + "/com.korhanegeli.capturdiagnostic.MainActivity")
time.sleep(5)
cached = adb("shell", "run-as", APP_ID, "wc", "-c",
             "cache/captur_latest_report.txt")
if int(re.search(r"(\\d+)", cached.stdout).group(1)) != report_size:
    raise RuntimeError("Önbelleğe alınan rapor yeniden açılışta doğrulanamadı.")
print("PASS: report cache persisted after Activity restart.")

# On the main screen, the export button sits below the report-view button.
tap(0.515, 0.435)
time.sleep(8)
activities = adb("shell", "dumpsys", "activity", "activities").stdout.lower()
if "documentsui" not in activities and "documents" not in activities:
    screenshot = adb("exec-out", "screencap", "-p", check=False).stdout
    Path("captur-saf-failure.png").write_bytes(screenshot)
    raise RuntimeError("SAF folder picker did not appear after export tap.")
print("PASS: Android SAF folder picker opened.")
adb("shell", "input", "keyevent", "BACK")
print("PASS: full scan, report persistence and SAF launch.")
PY
