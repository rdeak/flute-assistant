#!/bin/bash
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.
# The website guide's drawn pictures (site/README.md, "The guide's pictures"): the views that need a flute's sound,
# which the emulator has none of. Copies GuideShots.kt into the app's androidTest for the run, installs the app and
# its tests on the emulator, runs each test, waits for its "ready" line and takes the screenshot while the test holds
# the screen; then removes the class again. The pictures go to site/src/assets/guide/<lang>/, sized and padded as
# tools/play-screenshots.sh does its phone shots.
#
# Needs the headless emulator (AVD Medium_Phone_API_37.0, started with -no-audio, see CLAUDE.md).
set -u
cd "$(dirname "$0")/../.." || exit 2
ADB=${ADB:-$HOME/Library/Android/sdk/platform-tools/adb}
export ANDROID_SERIAL=${ANDROID_SERIAL:-emulator-5554}
CLASS=app/src/androidTest/java/hr/bertlab/fluteassistant/ui/GuideShots.kt
RAW=$(mktemp -d)
BG=EAF4FF # ui/theme/Color.kt LightFluteColors.page
OUT=site/src/assets/guide
trap 'rm -f "$CLASS"; rm -rf "$RAW"' EXIT
cp tools/guide-shots/GuideShots.kt "$CLASS"
./gradlew :app:installDebug :app:installDebugAndroidTest || exit 1
$ADB shell cmd uimode night no >/dev/null
for name in listen which howtotune hold; do
  for lang in en hr; do
    $ADB logcat -c
    $ADB shell am instrument -w -e class "hr.bertlab.fluteassistant.ui.GuideShots#${name}_${lang}" \
      hr.bertlab.fluteassistant.test/androidx.test.runner.AndroidJUnitRunner > "$RAW/$lang-$name.txt" 2>&1 &
    ready=0
    for _ in $(seq 60); do
      if $ADB logcat -d -s GuideShots 2>/dev/null | grep -q "ready $lang-$name"; then ready=1; break; fi
      $ADB shell sleep 0.5
    done
    if [ "$ready" = 1 ]; then
      $ADB shell sleep 1.2
      mkdir -p "$OUT/$lang"
      $ADB exec-out screencap -p > "$RAW/$lang-$name.png"
      sips -z 1920 864 "$RAW/$lang-$name.png" --out "$RAW/$lang-$name-scaled.png" >/dev/null &&
        sips -p 1920 1080 --padColor $BG "$RAW/$lang-$name-scaled.png" >/dev/null &&
        sips -s format jpeg -s formatOptions 95 "$RAW/$lang-$name-scaled.png" --out "$OUT/$lang/$name.jpg" >/dev/null
      echo "shot $OUT/$lang/$name.jpg"
    else
      echo "never ready: $lang-$name" >&2
      tail -15 "$RAW/$lang-$name.txt" >&2
    fi
    wait
  done
done
