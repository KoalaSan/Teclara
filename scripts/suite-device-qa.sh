#!/usr/bin/env bash
set -euo pipefail
mkdir -p device-qa
./gradlew --no-daemon :app:assembleDebug :app:assembleDebugAndroidTest
adb -s emulator-5554 shell input keyevent 82
adb -s emulator-5554 shell wm dismiss-keyguard || true
adb -s emulator-5554 install app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5554 install app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
status=0
adb -s emulator-5554 shell cmd uimode night no
adb -s emulator-5554 shell settings put system font_scale 1.0
for test in 'net.matasar.keyboard.SuiteSettingsTest' 'net.matasar.keyboard.KeyboardSmokeTest#typesHello' 'net.matasar.keyboard.KeyboardSmokeTest#foldedGearOpensFullSettingsOnEitherSide'; do
  name="${test##*.}"; name="${name//\#/-}"
  adb -s emulator-5554 shell am instrument -w -e class "$test" es.koalasan.teclara.debug.test/androidx.test.runner.AndroidJUnitRunner | tee "device-qa/$name.txt"
  if ! grep -Eq '^OK \([1-9][0-9]* tests?\)' "device-qa/$name.txt"; then
    status=1
    adb -s emulator-5554 shell uiautomator dump /data/local/tmp/test-ui.xml || true
    adb -s emulator-5554 pull /data/local/tmp/test-ui.xml "device-qa/$name.xml" || true
    adb -s emulator-5554 exec-out screencap -p > "device-qa/$name.png" || true
    adb -s emulator-5554 logcat -d -b crash > "device-qa/$name-crash.txt" || true
  fi
done
# The same actual Settings entry and labelled UI fixtures at 130% text and dark theme.
adb -s emulator-5554 shell cmd uimode night yes
adb -s emulator-5554 shell settings put system font_scale 1.3
adb -s emulator-5554 shell am force-stop es.koalasan.teclara.debug
adb -s emulator-5554 shell am instrument -w -e class net.matasar.keyboard.SuiteSettingsTest es.koalasan.teclara.debug.test/androidx.test.runner.AndroidJUnitRunner | tee device-qa/SuiteSettingsTest-night-130.txt
if ! grep -Eq '^OK \([1-9][0-9]* tests?\)' device-qa/SuiteSettingsTest-night-130.txt; then
  status=1
fi
adb -s emulator-5554 pull /sdcard/Android/data/es.koalasan.teclara.debug/files/suite-settings-evidence device-qa/ || {
  echo "Missing screenshot evidence" >&2
  status=1
}
adb -s emulator-5554 shell settings put system font_scale 1.0
adb -s emulator-5554 shell cmd uimode night no
exit "$status"
