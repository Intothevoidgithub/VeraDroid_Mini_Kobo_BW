#!/bin/sh
# SPDX-License-Identifier: GPL-3.0-or-later
# Build this port's optional panel with API 25, JDK 17 and Android Build Tools.
set -eu
cd "$(dirname "$0")/../.."
SDK=${SDK:-"$PWD/build/sdk-panel"}
JDK=${JAVA_HOME:-"$SDK/java17/Contents/Home"}/bin
BT=${BUILD_TOOLS:-"$SDK/android-14"}
API=${ANDROID_JAR:-"$SDK/android-7.1.1/android.jar"}
KEY=${PANEL_KEYS:-"$PWD/build/quick-signing"}
APP=android/QuickPanel
OUT=ports/clara-bw/device/QuickPanel.apk
mkdir -p build
TMP=$(mktemp -d "$PWD/build/quick.XXXXXX")
trap 'rm -rf "$TMP"' EXIT
mkdir "$TMP/classes"
if [ ! -e "$KEY" ]; then
    (
        umask 077
        mkdir "$KEY"
        openssl req -new -newkey rsa:2048 -nodes -x509 -sha256 -days 7500 \
          -subj /CN=ClaraQuickPanel -keyout "$TMP/key.pem" -out "$KEY/panel.pem"
        openssl pkcs8 -in "$TMP/key.pem" -topk8 -nocrypt -outform DER -out "$KEY/panel.pk8"
    )
fi
"$BT/aapt2" compile --dir "$APP/res" -o "$TMP/res.zip"
"$BT/aapt2" link -I "$API" --manifest "$APP/AndroidManifest.xml" -o "$TMP/app.apk" "$TMP/res.zip"
"$JDK/javac" -encoding UTF-8 -source 8 -target 8 -bootclasspath "$API" -d "$TMP/classes" \
    "$APP"/src/com/veradroid/clarapanel/*.java
"$JDK/java" -cp "$BT/lib/d8.jar" com.android.tools.r8.D8 --min-api 25 --lib "$API" \
    --output "$TMP" "$TMP"/classes/com/veradroid/clarapanel/*.class
(cd "$TMP" && zip -q app.apk classes.dex)
"$JDK/java" -jar "$BT/lib/apksigner.jar" sign --min-sdk-version 25 --v1-signing-enabled true --v3-signing-enabled false --v4-signing-enabled false \
    --key "$KEY/panel.pk8" --cert "$KEY/panel.pem" --out "$TMP/signed.apk" "$TMP/app.apk"
"$JDK/java" -jar "$BT/lib/apksigner.jar" verify --verbose --print-certs "$TMP/signed.apk"
cp "$TMP/signed.apk" "$OUT"
shasum -a 256 "$OUT" | cut -d' ' -f1 > host/kobo/boot/QuickPanel.sha256

