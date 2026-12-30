#!/usr/bin/env bash
# Build the ARM64 test APK without fetching the Gradle dependency graph.
set -euo pipefail
root="$(cd "$(dirname "$0")/../.." && pwd)"
: "${ANDROID_HOME:?Set ANDROID_HOME to the SDK root}"
: "${P7_KEYSTORE:?Supply an absolute path to your own signing keystore}"
: "${P7_PASSWORD:?Set a keystore password in the environment}"
out="${1:-$PWD/mpvP7-arm64.apk}"
[[ "$out" == /* ]] || out="$PWD/$out"
export PATH="$ANDROID_HOME/build-tools/37.0.0:$PATH"
jar="$ANDROID_HOME/platforms/android-37/android.jar"
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
cd "$tmp"
fetch() {
  local name="${1##*/}"
  if [[ -n "${PAD7_INPUTS:-}" ]]; then cp "$PAD7_INPUTS/$name" "$name"; else curl -fLsS "$1" -o "$name"; fi
  echo "$2  $name" | sha256sum --check
}
fetch https://github.com/marlboro-advance/mpvEx/releases/download/v1.3.1/mpvEx-arm64-v8a-v1.3.1.apk 499117d52d6a7695f5e41386fa60ca087d80963c1e2a12b13bb09f9bfff427f6
fetch https://github.com/iBotPeaches/Apktool/releases/download/v2.12.1/apktool_2.12.1.jar 66cf4524a4a45a7f56567d08b2c9b6ec237bcdd78cee69fd4a59c8a0243aeafa
fetch https://repo.maven.apache.org/maven2/io/github/marlboro-advance/mpv-android/1.0.0/mpv-android-1.0.0.aar 692df325a70946be7a4c7bf210154c8d16e6ce72b69a9568b1a641d303403324
apksigner verify mpvEx-arm64-v8a-v1.3.1.apk
unzip -p mpv-android-1.0.0.aar classes.jar > mpv.jar
mkdir classes dex
javac -source 8 -target 8 -cp "$jar:mpv.jar" -d classes "$root"/app/src/main/java/pad7/*.java
d8 --min-api 26 --lib "$jar" --classpath mpv.jar --output dex classes/pad7/*.class
java -Xmx1400m -jar apktool_2.12.1.jar d -r -o base mpvEx-arm64-v8a-v1.3.1.apk
python3 "$root/pad7/tools/overlay.py"
java -Xmx1400m -jar apktool_2.12.1.jar b -j 4 base -o patched.apk
python3 "$root/pad7/tools/package.py"
zipalign -f -P 16 4 unsigned.apk aligned.apk
apksigner sign --ks "$P7_KEYSTORE" --ks-pass env:P7_PASSWORD --out "$out" aligned.apk
apksigner verify --verbose "$out"
zipalign -c -P 16 4 "$out"
python3 "$root/pad7/tests/check_link_button.py" "$out"
aapt dump badging "$out" | grep -E '^package:|^application-label:'
sha256sum "$out"
