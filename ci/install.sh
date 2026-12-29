#!/bin/bash
P=com.sjhrimon.bountylist; mkdir -p out
adb(){ timeout ${T:-45} $(which adb) "$@"; }
find1(){ adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb pull -q /sdcard/u.xml /tmp/u.xml >/dev/null 2>&1
  python3 - "$1" "$2" <<'PY' > /tmp/xy
import re,sys,html
want,exact=sys.argv[1],sys.argv[2]=='x'
hits=[]
for n in re.findall(r'<node [^>]*>', open('/tmp/u.xml', encoding='utf8').read()):
    g=lambda k: html.unescape((re.search(k+r'="([^"]*)"',n) or [0,''])[1])
    t,c=g('text'),g('content-desc'); m=(lambda v: v==want) if exact else (lambda v: v.startswith(want))
    a=list(map(int,re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',n).groups()))
    if (m(t) or m(c)) and a[3]-a[1]>20: hits.append((not m(c),a))
if hits: a=sorted(hits)[0][1]; print((a[0]+a[2])//2,(a[1]+a[3])//2)
PY
  [ -s /tmp/xy ]; }
tap(){ # scrolls down a few times if needed
  for i in 1 2 3 4 5 6 7 8 9; do if find1 "$1" "$2"; then adb shell input tap $(cat /tmp/xy); echo "tapped $1"; sleep 1.3; return; fi
    [ $i = 9 ] || { adb shell input swipe 540 1250 540 600 300; sleep .8; }; done; echo "NOT FOUND: $1"; }
has(){ for i in 1 2 3 4; do find1 "$1" && { echo "PASS shows: $1"; return; }; adb shell input swipe 540 1250 540 600 300; sleep .8; done; echo "FAIL does not show: $1"; }
typ(){ tap "$1"; adb shell input text "$2"; sleep .8; adb shell dumpsys input_method | grep -q "mInputShown=true" && adb shell input keyevent 4; sleep .8; }
back(){ adb shell input keyevent 4; sleep 1.2; }

info(){ adb shell dumpsys package $P | grep -E "versionName|firstInstallTime|versionCode" | tr -s ' ' | tr '\n' ' '; echo; }
go(){ adb shell am start -W -n $P/.MainActivity | grep -E "Status|Activity"; sleep 3; }
pic(){ adb exec-out screencap -p > out/$1.png; }
{ adb shell settings put global hide_error_dialogs 1; adb shell getprop ro.build.version.release
put(){ adb push $1.apk /data/local/tmp/$1.apk >/dev/null; echo "== $1: $(adb shell pm install -r /data/local/tmp/$1.apk 2>&1)"; info; }
put v10; adb shell pm grant $P android.permission.POST_NOTIFICATIONS; go; pic 1-v10
tap "Add a bounty"; tap "Simple to-do"; typ "What do you need to do?" "Keep%sme"; tap "Add to the list"; has "Keep me"
put v11; go; tap "To-do" x; has "Keep me"; pic 2-v11
put v121; go; tap "To-do" x; has "Keep me"; pic 3-v121
echo "-- 1.2 then 1.2.1, and a fresh install"; adb uninstall $P; put v11; put v12; put v121; go
adb uninstall $P; put v121; go; pic 4-fresh
echo "-- the wrong order (older over newer)"; put v11
echo "-- opened by tapping the file, like on a phone"; adb uninstall $P; adb push v121.apk /sdcard/Download/Bounty-List-1.2.1.apk >/dev/null
adb shell appops set com.google.android.documentsui REQUEST_INSTALL_PACKAGES allow; adb shell am start -a android.intent.action.VIEW_DOWNLOADS; sleep 4; pic 5-downloads; tap "Bounty-List-1.2.1"; sleep 5; pic 6-installer; tap "Install" x; tap "INSTALL" x; sleep 6; pic 7-installed; info
adb logcat -d -b crash | tail -20; } 2>&1 | tee out/install.txt
