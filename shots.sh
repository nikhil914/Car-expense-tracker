set -x
adb shell wm size 1080x1920; adb shell wm density 420
adb shell cmd overlay enable com.android.internal.systemui.navbar.gestural
adb shell settings put global sysui_demo_allowed 1
adb shell setprop persist.sys.timezone Asia/Dubai || true
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
D="adb shell am broadcast -a com.android.systemui.demo"
$D -e command enter; $D -e command clock -e hhmm 0930; $D -e command battery -e level 100 -e plugged false
$D -e command network -e wifi show -e level 4 -e mobile hide; $D -e command notifications -e visible false
adb shell am instrument -w ae.sayyara.app.test/androidx.test.runner.AndroidJUnitRunner > out/instrument.txt 2>&1
adb logcat -d | grep -E 'SHOTS|FATAL|AndroidRuntime|sayyara' | tail -300 > out/log.txt
adb pull /data/local/tmp/shots out/
exit 0
