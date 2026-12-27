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
import xml.etree.ElementTree as ET
from pathlib import Path

def ui_tree():
    subprocess.run(
        ["adb", "shell", "uiautomator", "dump", "/sdcard/captur-window.xml"],
        check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL
    )
    raw = subprocess.check_output(
        ["adb", "shell", "cat", "/sdcard/captur-window.xml"], text=True
    )
    return ET.fromstring(raw)

def texts(root):
    return [node.attrib.get("text", "") for node in root.iter("node")]

def dismiss_launcher_anr(root):
    visible = " ".join(texts(root)).casefold()
    if "isn't responding" not in visible and "not responding" not in visible:
        return False
    for node in root.iter("node"):
        label = " ".join(node.attrib.get("text", "").split()).casefold()
        if label == "wait":
            match = re.fullmatch(
                r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]",
                node.attrib.get("bounds", "")
            )
            if match:
                x1, y1, x2, y2 = map(int, match.groups())
                subprocess.run(
                    ["adb", "shell", "input", "tap", str((x1+x2)//2), str((y1+y2)//2)],
                    check=True
                )
                time.sleep(3)
                return True
    return False

def wait_fragment(fragment, timeout):
    deadline = time.time() + timeout
    last = []
    while time.time() < deadline:
        root = ui_tree()
        if dismiss_launcher_anr(root):
            continue
        last = texts(root)
        if any(fragment in value for value in last):
            return root
        time.sleep(2)
    raise RuntimeError(
        "UI metni zaman aşımında bulunamadı: " + fragment +
        " | Son görülen metinler: " + repr(last[:30])
    )

def tap_exact(label, timeout=30):
    deadline = time.time() + timeout
    last_nodes = []
    while time.time() < deadline:
        root = ui_tree()
        if dismiss_launcher_anr(root):
            continue
        last_nodes = [
            (node.attrib.get("text", ""), node.attrib.get("content-desc", ""),
             node.attrib.get("bounds", ""), node.attrib.get("clickable", ""))
            for node in root.iter("node")
        ]
        wanted = " ".join(label.split()).casefold()
        for node in root.iter("node"):
            text = " ".join(node.attrib.get("text", "").split()).casefold()
            desc = " ".join(node.attrib.get("content-desc", "").split()).casefold()
            if wanted in text or wanted in desc:
                match = re.fullmatch(
                    r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]",
                    node.attrib.get("bounds", "")
                )
                if match:
                    x1, y1, x2, y2 = map(int, match.groups())
                    x, y = (x1 + x2) // 2, (y1 + y2) // 2
                    subprocess.run(
                        ["adb", "shell", "input", "tap", str(x), str(y)],
                        check=True
                    )
                    return
        time.sleep(2)
    raise RuntimeError(
        "Tıklanacak düğme bulunamadı: " + label +
        " | Son UI düğümleri: " + repr(last_nodes[:35])
    )

tap_exact("TAM TARAMA BAŞLAT")
wait_fragment("Tarama tamamlandı", 300)
tap_exact("RAPORU EKRANDA İNCELE")
wait_fragment("SAYFA 1 /", 30)
with Path("captur-report-page-1.png").open("wb") as f:
    subprocess.run(["adb", "exec-out", "screencap", "-p"], check=True, stdout=f)
tap_exact("SONRAKİ")
wait_fragment("SAYFA 2 /", 30)
with Path("captur-report-page-2.png").open("wb") as f:
    subprocess.run(["adb", "exec-out", "screencap", "-p"], check=True, stdout=f)
tap_exact("RAPORU USB / DOSYAYA KAYDET")

picker_open = False
for _ in range(25):
    activities = subprocess.check_output(
        ["adb", "shell", "dumpsys", "activity", "activities"], text=True
    )
    if "documentsui" in activities.lower():
        picker_open = True
        break
    time.sleep(1)
if not picker_open:
    raise RuntimeError("Android OpenDocumentTree klasör seçicisi emülatörde açılmadı.")

subprocess.run(["adb", "shell", "input", "keyevent", "BACK"], check=True)
print("PASS: full scan, report pager and Android SAF folder picker opened.")
PY
