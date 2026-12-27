import re, subprocess, time, xml.etree.ElementTree as ET
PKG='me.app.fermataX.auto.boreal.debug'
def adb(*a):
    p=subprocess.run(['adb',*a],capture_output=True,timeout=600); return (p.stdout+p.stderr).decode(errors='replace')
def sh(c): return adb('shell',c)
def nodes():
    for _ in range(8):
        sh('rm -f /sdcard/ui.xml; uiautomator dump /sdcard/ui.xml'); t=sh('cat /sdcard/ui.xml')
        if t.startswith('<?xml'):
            L=list(ET.fromstring(t.encode()).iter('node')); w=next((n for n in L if n.get('resource-id','').endswith('aerr_wait')),None)
            if w is None: return L
            x1,y1,x2,y2=map(int,re.findall(r'\d+',w.get('bounds'))); sh(f'input tap {(x1+x2)//2} {(y1+y2)//2}'); time.sleep(3)
        time.sleep(1)
    return []
def tap(n):
    x1,y1,x2,y2=map(int,re.findall(r'\d+',n.get('bounds'))); sh(f'input tap {(x1+x2)//2} {(y1+y2)//2}')
def texts(): return [n.get('text') for n in nodes() if n.get('text')]
def ver(): return re.findall(r'versionCode=\d+|installerPackageName=\S+|initiatingPackageName=\S+|installingPackageName=\S+|updateOwner\S*',sh(f'dumpsys package {PKG}'))[:6]
def gui(apk,tag):
    print(f'######## GUI {tag}  installed before: {ver()}',flush=True)
    name=f'{tag}.apk'; adb('push',apk,f'/sdcard/Download/{name}'); adb('logcat','-b','all','-c')
    for p in ('com.google.android.documentsui','com.android.documentsui','com.android.shell'): sh(f'appops set {p} REQUEST_INSTALL_PACKAGES allow')
    sh('am force-stop com.google.android.documentsui; am start -a android.intent.action.VIEW_DOWNLOADS'); time.sleep(6)
    f=next((n for n in nodes() if name in (n.get('text') or '')),None)
    if f is None: 
        for q in ('MATCH','x'):
            print('files view',texts()[:30])
            row=sh("content query --uri content://media/external/downloads --projection _id:_display_name"); m=re.search(r'_id=(\d+), _display_name='+re.escape(name),row); print(row.strip()[-200:])
            if m: print(sh(f"am start -a android.intent.action.VIEW -t application/vnd.android.package-archive -d content://media/external/downloads/{m.group(1)} --grant-read-uri-permission")[-300:]); time.sleep(6)
            break
    else: tap(f)
    done=False
    for i in range(50):
        time.sleep(3); t=nodes(); s=[n.get('text') for n in t if n.get('text')]
        b=next((n for n in t if (n.get('text') or '').strip().lower() in ('update','install','install anyway','update anyway','continue','settings')),None)
        if any(re.search('installed|invalid|conflict|not install|couldn',x,re.I) for x in s): print('RESULT',s); done=True; break
        if i%4==0 or b is not None: print(i,s[:8],flush=True)
        if b is not None: tap(b)
    if not done: print('no result',texts())
    out=adb('logcat','-d'); print('\n'.join(l[6:330] for l in out.splitlines() if re.search(r'PackageInstall|PackageManager|INSTALL_|InstallFail|installd|Finsky|Verif',l) and ('boreal' in l or 'INSTALL_' in l or 'ail' in l))[-5000:])
    print('after',ver(),flush=True); sh('input keyevent HOME')
print(sh('getprop ro.build.fingerprint'))
sh('settings put global verifier_verify_adb_installs 0'); sh('settings put global hide_error_dialogs 1'); time.sleep(60)
sh(f'pm uninstall {PKG}'); print('adb 94',adb('install','b94.apk')[-200:]); gui('b100.apk','b100-over-adb94')
sh(f'pm uninstall {PKG}'); print('adb 94 as play',adb('install','-i','com.android.vending','b94.apk')[-200:]); gui('b100.apk','b100-over-play94')
gui('b94.apk','b94-older-over-new')
sh(f'pm uninstall {PKG}'); gui('b100.apk','b100-fresh')
