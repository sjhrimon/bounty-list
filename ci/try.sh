#!/bin/bash
# Installs the app on the emulator, fills in example data, uses it like a person would, and takes pictures.
P=com.sjhrimon.bountylist; O=out/shots; mkdir -p $O
adb(){ timeout ${T:-45} $(which adb) "$@"; }
( while sleep 60; do bash ci/send.sh test-output; done ) >/dev/null 2>&1 & BG=$!; trap "kill $BG" EXIT
shot(){ sleep "${2:-2}"; adb exec-out screencap -p > $O/$1.png; }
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
see(){ adb shell run-as $P cat files/data.json > /tmp/now.json; python3 ci/check.py "$1"; }
start(){ adb shell am start -W -n $P/.MainActivity | grep Activity; sleep 2; }
{
adb shell settings put global hide_error_dialogs 1; adb logcat -c
adb install -r app/build/outputs/apk/debug/app-debug.apk
echo "--- first start: asks for permission once"
start; shot 01-permission 1; tap "Allow" x; shot 02-first
adb shell am force-stop $P; start; echo "(above must be MainActivity, not the permission screen)"
tap "Academic" x; shot 03-academic-start; typ "Semester name" "Fall%s2026"; tap "Next: add courses"; tap "Add a course"; typ "Course code" "CSE323"; typ "Course name" "Operating%sSystems"; tap "Save course"; tap "See my marks"; shot 04-academic-one; see semester
echo "--- reminder after a phone restart"
adb shell am force-stop $P; python3 ci/example.py > /tmp/now.json; python3 ci/check.py soon; adb push /tmp/soon.json /data/local/tmp/data.json; adb shell chmod 644 /data/local/tmp/data.json; adb shell run-as $P cp /data/local/tmp/data.json files/data.json
start; adb shell input keyevent 3; adb reboot; sleep 5; T=180 adb wait-for-device
for i in $(seq 1 60); do [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ] && break; sleep 3; done
echo "phone is back at $(adb shell date)"; sleep 20; adb shell dumpsys alarm | grep -m1 -A3 "walarm.*$P"
adb shell cmd statusbar expand-notifications
for i in $(seq 1 16); do find1 "Reminder after restart" && break; sleep 8; done; 
echo "looked at $(adb shell date)"; has "Reminder after restart"; shot 05-after-reboot 1; adb shell cmd statusbar collapse
echo "--- example data, saved in the format of version 1.0"
adb shell am force-stop $P; python3 ci/example.py > /tmp/data.json; adb push /tmp/data.json /data/local/tmp/data.json; adb shell chmod 644 /data/local/tmp/data.json
adb shell run-as $P cp /data/local/tmp/data.json files/data.json; start; shot 10-bounties
adb shell input swipe 540 1700 540 500 300; shot 11-bounties-more 1
adb shell am force-stop $P; start
D2=$(date -d '+2 days' '+%a %-d %b'); D1=$(date -d '+1 day' '+%a %-d %b'); MO=$(date '+%B')
[ "$(date -d '+2 days' +%m)" = "$(date +%m)" ] && { tap "$D2,"; has "$D2, 3 bounties"; has "Thesis draft"; has "OS lab report"; has "AI quiz"; shot 12-picked-day 1; has "Add a bounty on this day"; }
adb shell am force-stop $P; start; tap "Next month"; shot 13-next-month 1; tap "Previous month"; has "$MO"; has "$(date '+%a %-d %b'), 2 bounties"
tap "Refresh"; shot 13-refreshed 0; has "Updated"; tap "What do the icons"; shot 13-icons 1; tap "Hide icon"
adb shell settings put system font_scale 1.3; sleep 3; adb shell am force-stop $P; start; shot 14-big-text; adb shell settings put system font_scale 1.0; sleep 2; adb shell am force-stop $P; start
tap "Add a bounty" x; shot 14-new
typ "What do you need to do?" "Lab%sreport"; tap "Report" x; tap "CSE324" x; tap "Add to the list"; shot 15-added; see added
tap "OS assignment"; shot 16-task; tap "Delay or remove"; tap "Delay to"; see note-needed; typ "Note (needed)" "Was%ssick"; shot 17-delay 1; tap "Delay to"; see delayed
tap "OS quiz 3"; tap "Done" x; see quiz-done
tap "To-do" x; shot 18-todo; tap "Add a to-do"; typ "What do you need to do?" "Call%shome"; tap "Add" x; tap "Print project report"; shot 19-todo-added; see todo
tap "Academic" x; shot 20-academic; has "OS quiz 3 is done"; tap "Add mark"; shot 21-course; tap "Final" x; typ "Out of 40" "20"; tap "Save" x; see mark; back
tap "Routine" x; shot 22-routine; tap "Add a class"; tap "CSE324" x; tap "Mon" x; tap "Thu" x; shot 23-add-class 1; tap "Add" x; shot 24-routine-added; see routine; back
tap "Semester and courses"; shot 25-semester; back
tap "Money" x; shot 26-money; tap "Add money entry"; typ "Who?" "rahim"; tap "They paid me back"; typ "Amount in taka" "150.50"; typ "Note (needed)" "Cash"; shot 27-money-entry 1; tap "Save" x; see money
tap "Rahim"; shot 28-person; back
tap "More" x; shot 29-more; tap "Missed a class"; shot 30-evening; tap "Operating Systems"; tap "Save" x; see missed
tap "Background"; shot 31-background 1; back
echo "--- backup and restore"
tap "Backup"; tap "Save a backup"; sleep 3; tap "SAVE"; sleep 3; shot 32-backup 1; has "Saved."; back
adb shell run-as $P cat files/data.json > /tmp/before.json
tap "To-do" x; tap "Delete: Buy a gift"; tap "Delete" x; tap "More" x; tap "Backup"; tap "Restore from a backup"; sleep 3; shot 33-pick 1; tap "bounty-list-backup"; sleep 2; tap "Restore" x; sleep 1; shot 34-restored; see restored; back
echo "--- delete, always with a popup"
adb shell am force-stop $P; start; [ "$(date -d '+2 days' +%m)" = "$(date +%m)" ] || tap "Next month"
tap "$D2,"; tap "Delete: Thesis draft"; shot 35-ask-delete 1; tap "Cancel" x; see delete-cancelled; tap "Delete: Thesis draft"; tap "Delete" x; see one-deleted
tap "Clear this day"; shot 36-ask-day 1; tap "Cancel" x; see day-kept; tap "Clear this day"; tap "Delete all" x; shot 36-day-cleared 1; see day-cleared
tap "To-do" x; tap "Refresh"; shot 37-todo 1; tap "Clear finished"; tap "Delete" x; see finished-cleared; tap "Clear all"; shot 37-ask-all 1; tap "Cancel" x; see todos-kept; tap "Clear all"; tap "Delete all" x; see todos-cleared
tap "Money" x; tap "Refresh"; shot 38-money 1; tap "Delete: Karim"; shot 38-ask-person 1; tap "Delete" x; see person-deleted; tap "Rahim"; tap "Delete: Cash"; tap "Delete" x; shot 38-person 1; see entry-deleted; back
tap "More" x; tap "History"; shot 39-history 1; tap "Thesis draft"; tap "Put it back"; see put-back; tap "Delete: OS lab report"; tap "Delete" x; see erased; tap "Clear history"; tap "Delete all" x; see history-cleared; back
echo "--- home screen board"
adb shell am force-stop $P; start; tap "More" x; tap "Board" x; sleep 5; tap "Add automatically"; find1 "Add to home screen" && tap "Add to home screen"; sleep 2; adb shell input keyevent 3; shot 40-board 5
tap "Refresh"; sleep 2; tap "Mark done: Prepare"; shot 41-board-done 4; see board-done
echo "--- alarm on a locked phone"
start; tap "More" x; tap "Phone setup"; shot 42-setup; tap "Test the alarm"; adb shell input keyevent 26; sleep 20; shot 43-alarm; tap "Done" x; see test-gone
echo "--- release build"
adb uninstall $P; adb install /tmp/release-test.apk; adb shell pm grant $P android.permission.POST_NOTIFICATIONS
start; shot 50-release 3; for t in To-do Academic Money More; do tap "$t" x; done; tap "Phone setup"; tap "Test the alarm"; adb shell input keyevent 26; sleep 20; shot 51-release-alarm
echo "--- crashes"; adb logcat -d -b crash | tail -60
} 2>&1 | tee out/try.txt
