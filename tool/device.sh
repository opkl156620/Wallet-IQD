#!/bin/bash
PKG=com.walletiqd.app
adb install -r build/app/outputs/flutter-apk/app-release.apk > out/install.txt 2>&1
adb logcat -c
sleep 5
adb shell screenrecord --time-limit 14 --bit-rate 12000000 /sdcard/run.mp4 &
sleep 1.5
adb shell am start -W -n $PKG/.MainActivity > out/start.txt 2>&1
sleep 14
adb pull /sdcard/run.mp4 out/run.mp4
adb exec-out screencap -p > out/home.png
adb shell input swipe 800 700 200 700 250; sleep 2
adb exec-out screencap -p > out/swiped.png
adb shell input swipe 540 1700 540 500 400; sleep 2
adb exec-out screencap -p > out/scrolled.png
adb shell input keyevent KEYCODE_HOME; sleep 2
adb exec-out screencap -p > out/launcher.png
adb shell dumpsys package $PKG | grep -E 'versionName|versionCode|targetSdk' > out/pkg.txt
adb logcat -d -s flutter AndroidRuntime DEBUG libc > out/logcat.txt
adb shell dumpsys gfxinfo $PKG | head -60 > out/gfx.txt
exit 0
