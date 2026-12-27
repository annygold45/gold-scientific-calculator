#!/bin/bash
# Build Gold Scientific Calculator without Gradle/AndroidX.
# Uses aapt2 + javac + d8 + zipalign + apksigner directly.
#
# Environment overrides:
#   JAVA_HOME     JDK 17 home        (default: ~/workspace/tools/jdk)
#   ANDROID_HOME  Android SDK home   (default: ~/workspace/tools/android-sdk)
#   OUTPUT_APK    Where to put the signed APK
#                 (default: ./build/AnnyGold-Scientific-Calculator.apk)
set -euo pipefail
cd "$(dirname "$0")"

# Respect CI-provided JAVA_HOME/ANDROID_HOME (GitHub Actions); fall back to
# the author's local toolchain, then to javac/java on PATH.
if [ -z "${JAVA_HOME:-}" ] && [ -x "$HOME/workspace/tools/jdk/bin/javac" ]; then
    JAVA_HOME="$HOME/workspace/tools/jdk"
fi
if [ -z "${ANDROID_HOME:-}" ]; then
    if [ -d "$HOME/workspace/tools/android-sdk" ]; then
        ANDROID_HOME="$HOME/workspace/tools/android-sdk"
    elif [ -n "${ANDROID_SDK_ROOT:-}" ]; then
        ANDROID_HOME="$ANDROID_SDK_ROOT"
    fi
fi
JAVA_HOME="${JAVA_HOME:-}"
ANDROID_HOME="${ANDROID_HOME:-}"
OUTPUT_APK="${OUTPUT_APK:-$PWD/build/AnnyGold-Scientific-Calculator.apk}"
export JAVA_HOME ANDROID_HOME
[ -n "$JAVA_HOME" ] && export PATH="$JAVA_HOME/bin:$PATH"

BUILD_TOOLS="$ANDROID_HOME/build-tools/34.0.0"
if [ ! -d "$BUILD_TOOLS" ]; then
    # Pick the newest installed 34.x (or any newest) build-tools.
    BUILD_TOOLS="$(ls -d "$ANDROID_HOME"/build-tools/34.* 2>/dev/null | sort -V | tail -n 1)"
    [ -n "$BUILD_TOOLS" ] || BUILD_TOOLS="$(ls -d "$ANDROID_HOME"/build-tools/* 2>/dev/null | sort -V | tail -n 1)"
fi
ANDROID_JAR="$ANDROID_HOME/platforms/android-34/android.jar"
AAPT2="$BUILD_TOOLS/aapt2"

JAVAC="${JAVA_HOME:+$JAVA_HOME/bin/}javac"
KEYTOOL="${JAVA_HOME:+$JAVA_HOME/bin/}keytool"
for tool in "$AAPT2" \
            "$BUILD_TOOLS/d8" "$BUILD_TOOLS/zipalign" "$BUILD_TOOLS/apksigner" \
            "$ANDROID_JAR"; do
    if [ ! -e "$tool" ]; then
        echo "Missing build tool: $tool" >&2
        echo "Install a JDK 17 and Android SDK platform 34 + build-tools 34.0.0," >&2
        echo "or point JAVA_HOME / ANDROID_HOME at your installs." >&2
        exit 1
    fi
done

echo "==> Cleaning build directory"
rm -rf build
mkdir -p build/gen build/classes build/dex "$(dirname "$OUTPUT_APK")"

echo "==> Compiling resources"
"$AAPT2" compile --dir res -o build/res.zip

echo "==> Linking APK (manifest + resources)"
"$AAPT2" link -o build/unsigned.apk \
    -I "$ANDROID_JAR" \
    --manifest AndroidManifest.xml \
    --java build/gen \
    build/res.zip

echo "==> Compiling Java sources"
find src build/gen -name '*.java' > build/sources.txt
"$JAVAC" -encoding UTF-8 -source 8 -target 8 \
    -bootclasspath "$ANDROID_JAR" \
    -classpath "$ANDROID_JAR" \
    -d build/classes @build/sources.txt

echo "==> Dexing (minSdk 21)"
find build/classes -name '*.class' > build/classes.txt
"$BUILD_TOOLS/d8" --release --min-api 21 --lib "$ANDROID_JAR" \
    --output build/dex @build/classes.txt

echo "==> Packaging classes.dex"
(cd build/dex && zip -q ../unsigned.apk classes.dex)

echo "==> Zipaligning"
"$BUILD_TOOLS/zipalign" -f -p 4 build/unsigned.apk build/aligned.apk

KEYSTORE="${KEYSTORE:-debug.keystore}"
if [ ! -f "$KEYSTORE" ]; then
    echo "==> Generating debug signing key"
    "$KEYTOOL" -genkeypair -v \
        -keystore "$KEYSTORE" \
        -storepass android -keypass android \
        -alias androiddebugkey \
        -keyalg RSA -keysize 2048 -validity 10000 \
        -dname "CN=Android Debug,O=Android,C=US"
fi

echo "==> Signing APK"
"$BUILD_TOOLS/apksigner" sign \
    --ks "$KEYSTORE" \
    --ks-pass pass:android \
    --key-pass pass:android \
    --out "$OUTPUT_APK" \
    build/aligned.apk

echo "==> Verifying signature"
"$BUILD_TOOLS/apksigner" verify --verbose --print-certs "$OUTPUT_APK"

echo "==> APK badging"
"$AAPT2" dump badging "$OUTPUT_APK" | head -20

echo
echo "Built: $OUTPUT_APK"
ls -lh "$OUTPUT_APK"
sha256sum "$OUTPUT_APK"
