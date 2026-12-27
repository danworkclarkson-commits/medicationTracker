#!/usr/bin/env bash
# Installs the app on a running emulator, taps the real widget, and saves screenshots.
set -euo pipefail
PKG=io.github.danworkclarkson.medicationtracker
./gradlew installRelease installReleaseAndroidTest
adb shell appwidget grantbind --package $PKG --user 0
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS
adb shell am instrument -w $PKG.test/androidx.test.runner.AndroidJUnitRunner | tee result.txt
mkdir -p screenshots
adb pull /sdcard/Android/data/$PKG/files/. screenshots/ || true
grep -q '^OK (' result.txt
