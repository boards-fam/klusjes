#!/bin/bash
# Bouwt vakantieplanner.apk zonder Gradle.
# Nodig: BT (map build-tools), JAR (android.jar), KEY (keystore) en KEYPASS (wachtwoord); OUT is de doelmap.
set -euo pipefail
cd "$(dirname "$0")"
: "${BT:?}" "${JAR:?}" "${KEY:?}" "${KEYPASS:?}" "${OUT:?}"
W=$(mktemp -d)
"$BT/aapt2" compile --dir res -o "$W/res.zip"
"$BT/aapt2" link -I "$JAR" --manifest AndroidManifest.xml -A assets --java "$W/gen" -o "$W/a.apk" "$W/res.zip"
mkdir "$W/cls" "$W/dex"
find src "$W/gen" -name '*.java' -print0 | xargs -0 javac -nowarn -source 11 -target 11 -classpath "$JAR" -d "$W/cls"
find "$W/cls" -name '*.class' -print0 | xargs -0 "$BT/d8" --release --min-api 29 --lib "$JAR" --output "$W/dex"
(cd "$W/dex" && zip -q "$W/a.apk" classes.dex)
"$BT/zipalign" -f 4 "$W/a.apk" "$W/b.apk"
"$BT/apksigner" sign --ks "$KEY" --ks-pass env:KEYPASS --out "$OUT/vakantieplanner.apk" "$W/b.apk"
"$BT/apksigner" verify --verbose "$OUT/vakantieplanner.apk"
