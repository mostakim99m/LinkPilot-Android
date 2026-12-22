#!/bin/bash
set -x
mkdir -p diag
adb install -r app/build/outputs/apk/debug/app-debug.apk
# two more browsers from F-Droid, so the list and the recent order can be seen
for p in com.duckduckgo.mobile.android com.stoutner.privacybrowser.standard; do
  c=$(curl -sL "https://f-droid.org/api/v1/packages/$p" | python3 -c "import sys,json;print(json.load(sys.stdin)['suggestedVersionCode'])")
  curl -sL -o /tmp/$p.apk "https://f-droid.org/repo/${p}_$c.apk" && adb install -r /tmp/$p.apk
done
adb shell cmd package query-activities --brief -a android.intent.action.VIEW -c android.intent.category.BROWSABLE -d https://example.com > diag/browsers.txt 2>&1
shot() { sleep "$2"; adb exec-out screencap -p > "diag/$1.png"; }
tap_text() {  # tap the centre of the node whose text is $1
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null; adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null
  xy=$(python3 - "$1" <<'PY'
import re,sys
x=open('/tmp/ui.xml').read()
m=re.search(r'text="%s"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"'%re.escape(sys.argv[1]),x)
print("" if not m else "%d %d"%((int(m[1])+int(m[3]))//2,(int(m[2])+int(m[4]))//2))
PY
)
  echo "tap $1 at $xy"; [ -n "$xy" ] && adb shell input tap $xy
}
adb shell input keyevent KEYCODE_WAKEUP; adb shell wm dismiss-keyguard; sleep 2
sleep 20; tap_text "Wait"; sleep 2; tap_text "Wait"; sleep 2
adb shell am start -W -n com.linkpilot.app/.MainActivity; shot main-light 6
adb shell am start -W -a android.intent.action.VIEW -d "https://github.com/mostakim99m/LinkPilot" -n com.linkpilot.app/.PickActivity | tee diag/start-time.txt
shot pick-first 2
tap_text "Wait"; sleep 1
tap_text "DuckDuckGo"; sleep 6
adb shell dumpsys activity activities | grep -m3 -E "topResumedActivity|mResumedActivity" > diag/after-tap.txt
adb shell input keyevent KEYCODE_HOME; sleep 2
# from another app (Settings): it must stay visible behind the sheet
adb shell am start -W -a android.settings.SETTINGS; sleep 3
adb shell am start -W -f 0x10000000 -a android.intent.action.VIEW -d "https://www.wikipedia.org/wiki/Bangladesh" -n com.linkpilot.app/.PickActivity
shot pick-recent 3
adb shell input keyevent KEYCODE_BACK; sleep 2
adb shell "am start -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT 'look at www.example.org/page please' -n com.linkpilot.app/.PickActivity"
shot share 3
adb shell input keyevent KEYCODE_BACK; sleep 1
adb shell cmd uimode night yes; sleep 2
adb shell am start -W -n com.linkpilot.app/.MainActivity; shot main-dark 4
adb shell am start -W -a android.intent.action.VIEW -d "https://www.wikipedia.org/wiki/Bangladesh" -n com.linkpilot.app/.PickActivity
shot pick-dark 2
adb logcat -d -s AndroidRuntime:E > diag/crash.txt
true
