#!/bin/bash
set -x
mkdir -p diag
A=app/build/outputs/apk/debug/app-debug.apk
adb install -r "$A"
adb shell cmd package query-activities --brief -a android.intent.action.VIEW -c android.intent.category.BROWSABLE -d https://example.com > diag/browsers.txt 2>&1
shot() { sleep "$2"; adb exec-out screencap -p > "diag/$1.png"; }
adb shell input keyevent KEYCODE_WAKEUP; adb shell wm dismiss-keyguard; sleep 2
adb shell am start -n com.linkpilot.app/.MainActivity; shot main-light 4
adb shell am start -a android.intent.action.VIEW -d "https://github.com/mostakim99m/LinkPilot" -n com.linkpilot.app/.PickActivity
shot pick-light 3
# choose the first browser, then reopen: it must be marked "Last used"
adb shell uiautomator dump /sdcard/ui.xml >/dev/null; adb pull /sdcard/ui.xml diag/pick.xml
adb shell input keyevent KEYCODE_BACK; sleep 2
adb shell am start -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT "look at www.example.org/page please" -n com.linkpilot.app/.PickActivity
shot share 3
adb shell input keyevent KEYCODE_BACK; sleep 1
adb shell cmd uimode night yes; sleep 2
adb shell am start -W -n com.linkpilot.app/.MainActivity
shot main-dark 4
adb shell am start -W -a android.intent.action.VIEW -d "https://www.wikipedia.org/wiki/Bangladesh" -n com.linkpilot.app/.PickActivity | tee diag/start-time.txt
shot pick-dark 3
adb logcat -d -s AndroidRuntime:E > diag/crash.txt
true
