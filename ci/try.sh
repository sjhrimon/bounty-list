#!/bin/bash
# Installs the app on the emulator, fills in example data, and takes pictures of each screen.
P=com.sjhrimon.bountylist; O=out/shots; mkdir -p $O
shot(){ sleep "${2:-2}"; adb exec-out screencap -p > $O/$1.png; }
tap(){ # tap the first thing whose text or description contains $1
  adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb pull -q /sdcard/u.xml /tmp/u.xml >/dev/null
  python3 - "$1" <<'PY' > /tmp/xy
import re,sys
for n in re.findall(r'<node [^>]*>', open('/tmp/u.xml', encoding='utf8').read()):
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
tap "Add a bounty"; shot 03-add; adb shell input keyevent 4; sleep 1
tap "OS assignment"; shot 04-task; tap "Delay or remove"; shot 05-delay
adb shell input keyevent 4; adb shell input keyevent 4; sleep 1
tap "Marks"; shot 06-marks; tap "Operating Systems"; shot 07-course; tap "Presentation"; shot 08-mark; adb shell input keyevent 4; adb shell input keyevent 4; sleep 1; adb shell input keyevent 4; sleep 1
adb shell am start -n $P/.MainActivity; sleep 1; tap "Money"; shot 09-money; tap "Rahim"; shot 10-person; adb shell input keyevent 4; sleep 1
tap "More"; shot 11-more; tap "Semester setup"; shot 12-semester; adb shell input keyevent 4; sleep 1
tap "Missed a class today"; shot 13-evening; adb shell input keyevent 4; sleep 1
tap "Put the board"; shot 14-pin 3; tap "Add automatically"; tap "Add to home screen"; sleep 2
adb shell input keyevent 3; shot 15-board 4
tap "Mark done: Prepare"; shot 16-board-done 4
adb shell am start -n $P/.MainActivity; sleep 1; tap "More"; tap "Phone setup"; shot 17-setup; adb shell input swipe 500 1800 500 400; sleep 1
tap "Test the alarm"; adb shell input keyevent 26; echo "waiting for alarm"; shot 18-alarm 22
adb shell dumpsys alarm | grep -A4 $P | head -30
tap "Done"; shot 19-after
adb shell dumpsys activity processes | grep -i $P | head -5
echo "--- release build"
adb uninstall $P; adb install /tmp/release-test.apk; adb shell pm grant $P android.permission.POST_NOTIFICATIONS
adb shell am start -W -n $P/.MainActivity; shot 20-release 4
echo "--- crashes"; adb logcat -d -b crash | tail -60
} 2>&1 | tee out/try.txt
