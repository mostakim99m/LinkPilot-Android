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
tap() { wait_anr; ui; xy=$(xy_of "$1"); echo "tap $1 at $xy"; [ -n "$xy" ] && adb shell input tap $xy; }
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

desc_tap() { wait_anr; ui; xy=$(python3 -c "
import re
x=open('/tmp/ui.xml').read()
m=re.search(r'content-desc=\"$1\"[^>]*bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"',x)
print('' if not m else '%d %d'%((int(m[1])+int(m[3]))//2,(int(m[2])+int(m[4]))//2))"); echo "desc_tap $1 at $xy"; [ -n "$xy" ] && adb shell input tap $xy; }
curl -sL -o /tmp/kutir.apk https://github.com/mostakim99m/Kutir/releases/download/v2.4.1/Kutir-2.4.1.apk && adb install -r /tmp/kutir.apk
adb shell am start -W -n com.linkpilot.app/.MainActivity; sleep 4
desc_tap "Settings"; sleep 3; adb shell input swipe 540 1900 540 400 400; sleep 2
tap "Grid layout"; shot grid-setting 2
desc_tap "Back"; sleep 3; tap "Kutir"; shot main-grid 3
adb shell cmd uimode night yes; sleep 3
adb shell am start -W -n com.linkpilot.app/.MainActivity; shot main-grid-dark 3
adb shell am start -W -a android.settings.SETTINGS; sleep 3
open_link "https://www.wikipedia.org/wiki/Dhaka"; shot sheet-grid-dark 3
adb logcat -d -s AndroidRuntime:E > diag/crash.txt
true
