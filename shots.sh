set -x
mkdir -p out/ready
adb shell settings put global hide_error_dialogs 1; sleep 30
adb shell wm size 1080x1920; adb shell wm density 420
adb shell cmd overlay enable com.android.internal.systemui.navbar.gestural
adb shell settings put global sysui_demo_allowed 1
adb shell setprop persist.sys.timezone Asia/Dubai || true
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb logcat -G 8M
C=ae.sayyara.app.StoreScreenshots; R=ae.sayyara.app.test/androidx.test.runner.AndroidJUnitRunner
run() { timeout 420 adb shell am instrument -w -e tag "$2" -e class "$C#$1" $R >> out/ready/instrument.txt 2>&1; adb reconnect offline; sleep 2; timeout 60 adb wait-for-device; }
pull() { for i in 1 2 3; do timeout 90 adb pull /data/local/tmp/shots out/ready/ && break; sleep 5; timeout 60 adb wait-for-device; done; adb logcat -d | grep -E 'SHOTS|FATAL|AndroidRuntime' | tail -400 > out/ready/log.txt; }
run store s; pull
run checks c; pull
adb shell am broadcast -a com.android.systemui.demo -e command exit
adb shell wm size 720x1280; adb shell wm density 320; sleep 3; run layouts w360
adb shell wm size 480x800; adb shell wm density 240; sleep 3; run layouts w320
adb shell wm size 1080x1920; adb shell wm density 420; adb shell settings put system font_scale 1.3; sleep 3; run layouts f13
adb shell settings put system font_scale 2.0; sleep 3; run layouts f20; pull
exit 0
