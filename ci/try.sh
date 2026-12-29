#!/bin/bash
# Installs the app on the emulator, fills in example data, and takes pictures of each screen.
P=com.sjhrimon.bountylist; O=out/shots; mkdir -p $O
shot(){ sleep "${2:-2}"; adb exec-out screencap -p > $O/$1.png; }
tap(){ # tap the first thing whose text or description contains $1
  adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb pull -q /sdcard/u.xml /tmp/u.xml >/dev/null
  python3 - "$1" <<'PY' > /tmp/xy
import re,sys
for n in sorted(re.findall(r'<node [^>]*>', open('/tmp/u.xml', encoding='utf8').read()), key=lambda n: 'EditText' not in n):
    if f'text="{sys.argv[1]}' in n or f'content-desc="{sys.argv[1]}' in n:
        a=list(map(int,re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',n).groups())); print((a[0]+a[2])//2,(a[1]+a[3])//2); break
PY
  if [ -s /tmp/xy ]; then adb shell input tap $(cat /tmp/xy); echo "tapped $1"; else echo "NOT FOUND: $1"; fi; sleep 1.5; }
{
adb logcat -c
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell pm grant $P android.permission.POST_NOTIFICATIONS
adb shell am start -W -n $P/.MainActivity; shot 01-empty 4
adb shell am force-stop $P
python3 ci/example.py > /tmp/data.json
adb push /tmp/data.json /data/local/tmp/data.json; adb shell chmod 644 /data/local/tmp/data.json
adb shell run-as $P cp /data/local/tmp/data.json files/data.json
adb shell am start -W -n $P/.MainActivity; shot 02-home 3
echo "--- real use"
typ(){ tap "$1"; adb shell input text "$2"; sleep 1; adb shell input keyevent 111; sleep 1; }
see(){ adb shell run-as $P cat files/data.json > /tmp/now.json; python3 ci/check.py "$1"; }
tap "Add a bounty"; adb shell uiautomator dump /sdcard/u.xml >/dev/null; adb shell cat /sdcard/u.xml | tr '>' '\n' | grep -E 'What do|Type here|EditText'
tap "What do you need to do?"; echo "at $(cat /tmp/xy)"; shot 21-a; adb shell dumpsys input_method | grep -E 'mInputShown|mServedView|mCurFocusedWindow=' | head; adb shell input text "Lab%sreport"; shot 21-b; adb shell input keyevent 111; shot 21-c
echo "--- release build"
adb uninstall $P; adb install /tmp/release-test.apk; adb shell pm grant $P android.permission.POST_NOTIFICATIONS
adb shell am start -W -n $P/.MainActivity; shot 20-release 4
echo "--- crashes"; adb logcat -d -b crash | tail -60
} 2>&1 | tee out/try.txt
