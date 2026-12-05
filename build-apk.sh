#!/bin/bash
# Local build helper for Nova Player APK
# Requires: JDK 17+, Android SDK, Gradle

set -e

echo "=== Nova Player APK Build Script ==="
echo ""

# Check for ANDROID_HOME
if [ -z "$ANDROID_HOME" ]; then
    echo "ERROR: ANDROID_HOME not set. Please set it to your Android SDK location."
    exit 1
fi

# Check for JDK
JAVA_VERSION=$(java -version 2>&1 | head -1 | cut -d'"' -f2 | cut -d'.' -f1)
if [ "$JAVA_VERSION" -lt 17 ]; then
    echo "WARNING: JDK $JAVA_VERSION detected. JDK 17+ recommended."
fi

# Install SDK components if needed
echo "Installing required SDK components..."
$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager \
    "platform-tools" \
    "platforms;android-35" \
    "build-tools;34.0.0" \
    "ndk-bundle" || true

# Build the APK
echo ""
echo "Building Debug APK..."
./gradlew assembleDebug

if [ $? -eq 0 ]; then
    echo ""
    echo "=== Build Successful! ==="
    echo "APK location: app/build/outputs/apk/debug/app-debug.apk"
else
    echo ""
    echo "=== Build Failed ==="
    exit 1
fi
