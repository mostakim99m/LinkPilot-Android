#!/bin/bash
set -x
mkdir -p diag
wait_anr() {  # tap "Wait" on any system "isn't responding" dialog
  for k in 1 2 3; do
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    xy=$(python3 -c "
import re
x=open('/tmp/ui.xml').read()
m=re.search(r'text=\"Wait\"[^>]*bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"',x)
print('' if not m else '%d %d'%((int(m[1])+int(m[3]))//2,(int(m[2])+int(m[4]))//2))")
    [ -z "$xy" ] && return; adb shell input tap $xy; sleep 3
  done
}
adb install -r app/build/outputs/apk/debug/app-debug.apk
for p in com.duckduckgo.mobile.android com.stoutner.privacybrowser.standard; do
  c=$(curl -sL "https://f-droid.org/api/v1/packages/$p" | python3 -c "import sys,json;print(json.load(sys.stdin)['suggestedVersionCode'])")
  curl -sL -o /tmp/$p.apk "https://f-droid.org/repo/${p}_$c.apk" && adb install -r /tmp/$p.apk
done
adb shell input keyevent KEYCODE_WAKEUP; adb shell wm dismiss-keyguard; sleep 60; wait_anr
# "DuckDuckGo" as the last used browser, written the way the app stores it
adb shell am start -W -n com.linkpilot.app/.MainActivity; sleep 3; adb shell am force-stop com.linkpilot.app
adb shell "run-as com.linkpilot.app sh -c 'mkdir -p shared_prefs && echo \"<?xml version=\\\"1.0\\\" encoding=\\\"utf-8\\\" standalone=\\\"yes\\\" ?><map><string name=\\\"recent\\\">com.duckduckgo.mobile.android</string></map>\" > shared_prefs/linkpilot.xml'"
for mode in no yes; do
  adb shell cmd uimode night $mode; sleep 3
  adb shell am start -W -a android.settings.SETTINGS; sleep 3
  adb shell am start -W -f 0x10000000 -a android.intent.action.VIEW -d "https://www.wikipedia.org/wiki/Bangladesh" -n com.linkpilot.app/.PickActivity
  sleep 4; wait_anr; sleep 2; adb exec-out screencap -p > diag/pick-$mode.png
  adb shell input keyevent KEYCODE_BACK; sleep 2
done
true
