#!/usr/bin/env bash
# Local build. Needs: JDK 17, Android SDK (platform 35 + build-tools 35.0.0), Gradle 8.9+.
set -e
[ -f gradlew ] || gradle wrapper --gradle-version 8.9
./gradlew testDebugUnitTest
./gradlew assembleDebug
echo
echo "APKs:"; ls app/build/outputs/apk/debug/*.apk
echo "Install: adb install -r app/build/outputs/apk/debug/app-universal-debug.apk"
