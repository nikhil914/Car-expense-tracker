set -x
adb shell settings put global hide_error_dialogs 1; sleep 30
adb shell wm size 1080x1920; adb shell wm density 420
adb shell cmd overlay enable com.android.internal.systemui.navbar.gestural
adb shell settings put global sysui_demo_allowed 1
adb shell setprop persist.sys.timezone Asia/Dubai || true
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w ae.sayyara.app.test/androidx.test.runner.AndroidJUnitRunner > out/instrument.txt 2>&1
adb reconnect offline; sleep 3; adb wait-for-device
adb logcat -d | grep -E 'SHOTS|FATAL|AndroidRuntime|sayyara' | tail -300 > out/log.txt
for i in 1 2 3 4 5; do adb pull /data/local/tmp/shots out/ && break; sleep 5; adb wait-for-device; done
exit 0
