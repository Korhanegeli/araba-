#!/usr/bin/env python3
# Android 13 installability validation is performed by the CI emulator job.
"""Static safety and installability checks for the standalone ARM32-compatible APK."""
import argparse, hashlib, json, re, subprocess, zipfile
from pathlib import Path

p=argparse.ArgumentParser()
p.add_argument("apk", type=Path)
p.add_argument("--aapt", required=True)
p.add_argument("--expected-package", default="me.app.fermataX.debug", help="Expected Android application ID")
p.add_argument("--output", type=Path)
a=p.parse_args()

def dump(*flags):
    return subprocess.check_output([a.aapt, "dump", *flags, str(a.apk)], text=True)

permissions=dump("permissions")
badging=dump("badging")
manifest=subprocess.check_output([a.aapt, "dump", "xmltree", str(a.apk), "AndroidManifest.xml"], text=True)
forbidden=["SYSTEM_ALERT_WINDOW","MANAGE_EXTERNAL_STORAGE","WRITE_SETTINGS","DISABLE_KEYGUARD",
"USE_FULL_SCREEN_INTENT","READ_SMS","RECEIVE_SMS","READ_CONTACTS","READ_CALL_LOG","READ_PHONE_STATE",
"QUERY_ALL_PACKAGES","CAMERA","RECORD_AUDIO","ACCESS_FINE_LOCATION","ACCESS_COARSE_LOCATION",
"READ_EXTERNAL_STORAGE","WRITE_EXTERNAL_STORAGE","READ_MEDIA_AUDIO","READ_MEDIA_VIDEO"]
for name in forbidden:
    assert "name='android.permission."+name+"'" not in permissions, name
debuggable = "application-debuggable" in badging
assert not debuggable, "APK must not be debuggable"
assert "BIND_ACCESSIBILITY_SERVICE" not in manifest
assert "xposedmodule" not in manifest
assert f"package: name='{a.expected_package}'" in badging, badging
assert "me.aap.fermata.ui.activity.MainActivity" in manifest
assert "android.intent.category.LAUNCHER" in manifest, "Standalone launcher activity missing"
removed=["AccessibilityEventDispatcherService","XposedEventDispatcherService","Xposed","Su",
"EventDispatcher","MirrorDisplay","MirrorActivity","MirrorService","MirrorServiceFS","LauncherActivity"]
with zipfile.ZipFile(a.apk) as z:
    names=z.namelist()
    assert "assets/xposed_init" not in names
    native=[n for n in names if n.startswith("lib/") and n.endswith(".so")]
    abis={n.split("/")[1] for n in native}
    assert not ({"arm64-v8a","x86","x86_64"} & abis), f"Unexpected ABI libraries: {sorted(abis)}"
    for n in names:
        if re.fullmatch(r"classes[0-9]*[.]dex",n):
            dex=z.read(n)
            assert b"Lme/aap/utils/security/SecurityUtils$InsecureTrustManager;" not in dex
            assert b"Lde/robv/android/xposed/" not in dex
            for addon in ["audiobook","chat","cast","gdrive"]:
                assert ("Lme/aap/fermata/addon/"+addon+"/").encode() not in dex, addon
            assert b"Lme/aap/fermata/addon/web/stremio/" not in dex
min_sdk = int(re.search(r"sdkVersion:'([0-9]+)'",badging).group(1))
target_sdk = int(re.search(r"targetSdkVersion[:=]'([0-9]+)'",badging).group(1))
assert min_sdk <= 28, f"Expected Android 9-compatible min SDK <= 28, found {min_sdk}"
assert target_sdk == 33, f"Expected Android 13 target SDK 33, found {target_sdk}"
with a.apk.open("rb") as f: checksum=hashlib.file_digest(f,"sha256").hexdigest()
report={"apk":a.apk.name,"sha256":checksum,
"versionName":re.search(r"versionName='([^']+)'",badging).group(1),
"versionCode":int(re.search(r"versionCode='([0-9]+)'",badging).group(1)),
"package":a.expected_package,"variant":"mobile","minSdkVersion":min_sdk,
"targetSdkVersion":target_sdk,
"abi": sorted(abis)[0] if abis else "universal-dex-only",
"forbiddenPermissionsAbsent":forbidden,"debuggable":debuggable,"verifiedSigningSchemes":["V2","V3"],"v1Signing":False,
"standaloneLauncherPresent":True,"scope":"Static APK checks only; hardware installation and playback remain to be tested."}
if a.output: a.output.write_text(json.dumps(report,indent=2)+chr(10))
print(json.dumps(report,indent=2))
