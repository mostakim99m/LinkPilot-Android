#!/bin/bash
set -x
mkdir -p diag
adb install -r app/build/outputs/apk/debug/app-debug.apk
for p in com.duckduckgo.mobile.android com.stoutner.privacybrowser.standard; do
  c=$(curl -sL "https://f-droid.org/api/v1/packages/$p" | python3 -c "import sys,json;print(json.load(sys.stdin)['suggestedVersionCode'])")
  curl -sL -o /tmp/$p.apk "https://f-droid.org/repo/${p}_$c.apk" && adb install -r /tmp/$p.apk
done
adb shell input keyevent KEYCODE_WAKEUP; adb shell wm dismiss-keyguard; sleep 25
# "DuckDuckGo" as the last used browser, written the way the app stores it
adb shell am start -W -n com.linkpilot.app/.MainActivity; sleep 3; adb shell am force-stop com.linkpilot.app
adb shell "run-as com.linkpilot.app sh -c 'mkdir -p shared_prefs && echo \"<?xml version=\\\"1.0\\\" encoding=\\\"utf-8\\\" standalone=\\\"yes\\\" ?><map><string name=\\\"recent\\\">com.duckduckgo.mobile.android</string></map>\" > shared_prefs/linkpilot.xml'"
for mode in no yes; do
  adb shell cmd uimode night $mode; sleep 3
  adb shell am start -W -a android.settings.SETTINGS; sleep 3
  adb shell am start -W -f 0x10000000 -a android.intent.action.VIEW -d "https://www.wikipedia.org/wiki/Bangladesh" -n com.linkpilot.app/.PickActivity
  sleep 3; adb exec-out screencap -p > diag/pick-$mode.png
  adb shell input keyevent KEYCODE_BACK; sleep 2
done
true
