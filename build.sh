#!/bin/sh
# Build and sign TV Inputs. Run from anywhere: sh build.sh
set -e

export LC_ALL=C
export JAVA_HOME=/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
P="$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)"
BT="$HOME/Library/Android/sdk/build-tools/34.0.0"
JAR="$HOME/Library/Android/sdk/platforms/android-34/android.jar"
KS="${TVINPUTS_KEYSTORE:-$HOME/.config/tvinputs/release.jks}"
if [ -n "${TVINPUTS_KS_PASS:-}" ]; then
    KS_PASS="$TVINPUTS_KS_PASS"
elif [ -r "$HOME/.config/tvinputs/keystore.pass" ]; then
    KS_PASS="$(cat "$HOME/.config/tvinputs/keystore.pass")"
else
    echo "Set TVINPUTS_KS_PASS or create ~/.config/tvinputs/keystore.pass" >&2
    exit 1
fi

rm -rf "$P/build"
mkdir -p "$P/build/flat" "$P/build/gen" "$P/build/classes" "$P/build/dex"

"$BT/aapt2" compile --dir "$P/res" -o "$P/build/compiled.zip"
unzip -q -o "$P/build/compiled.zip" -d "$P/build/flat"

"$BT/aapt2" link \
    -o "$P/build/app-unsigned.apk" \
    -I "$JAR" \
    --manifest "$P/AndroidManifest.xml" \
    --java "$P/build/gen" \
    --auto-add-overlay \
    $(find "$P/build/flat" -name '*.flat')

javac -encoding UTF-8 -source 8 -target 8 -bootclasspath "$JAR" \
    -d "$P/build/classes" \
    $(find "$P/src" "$P/build/gen" -name '*.java')

# The dalvik.system.VMRuntime / sun.misc.Unsafe sources are compile-time
# stand-ins for the boot-classpath classes used by HiddenApiBypass.
rm -f "$P/build/classes/dalvik/system/VMRuntime.class" \
      "$P/build/classes/sun/misc/Unsafe.class"

"$BT/d8" --min-api 26 --lib "$JAR" --output "$P/build/dex" \
    $(find "$P/build/classes" -name '*.class')

cp "$P/build/app-unsigned.apk" "$P/build/app.apk"
(cd "$P/build/dex" && zip -q "$P/build/app.apk" classes.dex)

"$BT/zipalign" -f 4 "$P/build/app.apk" "$P/build/app-aligned.apk"

if [ ! -f "$KS" ]; then
    mkdir -p "$(dirname "$KS")"
    keytool -genkeypair -keystore "$KS" -alias tvinputs \
        -keyalg RSA -keysize 2048 -validity 10000 \
        -storepass "$KS_PASS" -keypass "$KS_PASS" \
        -dname "CN=TV Inputs, O=TV Inputs, C=DE"
fi

"$BT/apksigner" sign --ks "$KS" --ks-key-alias tvinputs \
    --ks-pass "pass:$KS_PASS" --key-pass "pass:$KS_PASS" \
    --out "$P/build/app-signed.apk" "$P/build/app-aligned.apk"

echo "OK: $P/build/app-signed.apk"
