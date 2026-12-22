#!/bin/bash
set -x
mkdir -p diag
ui() { adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1; }
xy_of() { python3 - "$1" <<'PY'
import re,sys
x=open('/tmp/ui.xml').read()
m=re.search(r'text="%s"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"'%re.escape(sys.argv[1]),x)
print("" if not m else "%d %d"%((int(m[1])+int(m[3]))//2,(int(m[2])+int(m[4]))//2))
PY
}
tap() { ui; xy=$(xy_of "$1"); echo "tap $1 at $xy"; [ -n "$xy" ] && adb shell input tap $xy; }
hold() { ui; xy=$(xy_of "$1"); echo "hold $1 at $xy"; [ -n "$xy" ] && adb shell input swipe $xy $xy 900; }
wait_anr() { for k in 1 2 3; do ui; xy=$(xy_of "Wait"); [ -z "$xy" ] && return; adb shell input tap $xy; sleep 3; done; }
shot() { sleep "$2"; wait_anr; adb exec-out screencap -p > "diag/$1.png"; }
top() { adb shell dumpsys activity activities | grep -m1 -E "topResumedActivity" ; }
open_link() { adb shell am start -W -f 0x10000000 -a android.intent.action.VIEW -d "'$1'" -n com.linkpilot.app/.PickActivity; }

adb install -r app/build/outputs/apk/debug/app-debug.apk
for p in com.duckduckgo.mobile.android com.stoutner.privacybrowser.standard; do
  c=$(curl -sL "https://f-droid.org/api/v1/packages/$p" | python3 -c "import sys,json;print(json.load(sys.stdin)['suggestedVersionCode'])")
  curl -sL -o /tmp/$p.apk "https://f-droid.org/repo/${p}_$c.apk" && adb install -r /tmp/$p.apk
done
adb shell input keyevent KEYCODE_WAKEUP; adb shell wm dismiss-keyguard; sleep 60; wait_anr
adb shell am start -W -a android.settings.SETTINGS; sleep 3

# 1. tracking removed, settings icon present
open_link "https://www.wikipedia.org/wiki/Dhaka?utm_source=fb&utm_medium=x&fbclid=ABC&lang=en"
shot clean 3; ui; cp /tmp/ui.xml diag/clean.xml
# 2. apps for a link (Maps / YouTube if the image has them)
adb shell input keyevent KEYCODE_BACK; sleep 2
open_link "https://maps.google.com/?q=Dhaka"; shot apps 3
adb shell input keyevent KEYCODE_BACK; sleep 2
# 3. long-press menu, then "Always open ... here"
open_link "https://news.ycombinator.com/item?id=1"; sleep 3; wait_anr
hold "DuckDuckGo"; shot menu 2
tap "Always open news.ycombinator.com here"; sleep 6; top > diag/rule-first.txt
adb shell input keyevent KEYCODE_HOME; sleep 2
adb shell am start -W -a android.settings.SETTINGS; sleep 3
open_link "https://news.ycombinator.com/news"; sleep 6; top > diag/rule-second.txt
adb shell input keyevent KEYCODE_HOME; sleep 2
# 4. settings screen with the rule; scroll down
adb shell am start -W -n com.linkpilot.app/.MainActivity; shot main-top 4
adb shell input swipe 540 1900 540 500 400; shot main-bottom 2
ui; cp /tmp/ui.xml diag/main.xml
# 5. settings icon on the sheet opens LinkPilot
adb shell input keyevent KEYCODE_HOME; sleep 2
open_link "https://example.com/"; sleep 3; wait_anr
ui; xy=$(python3 -c "
import re
x=open('/tmp/ui.xml').read()
m=re.search(r'content-desc=\"LinkPilot settings\"[^>]*bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"',x)
print('' if not m else '%d %d'%((int(m[1])+int(m[3]))//2,(int(m[2])+int(m[4]))//2))"); adb shell input tap $xy; sleep 4; top > diag/settings-icon.txt
adb logcat -d -s AndroidRuntime:E > diag/crash.txt
true
