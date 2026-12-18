#!/bin/bash
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.
# The website guide's drawn pictures (site/README.md, "The guide's pictures"): the views that need a flute's sound,
# which the emulator has none of. Copies GuideShots.kt into the app's androidTest for the run, installs the app and
# its tests on the emulator, runs each test, waits for its "ready" line and takes the screenshot while the test holds
# the screen; then removes the class again. The pictures go to site/src/assets/guide/<lang>/, sized and padded as
# tools/play-screenshots.sh does its phone shots.
#
# `tools/guide-shots/draw.sh tablet` (since 2026-12-02) draws Listen to me and Hold instead at Play's 7-inch tablet size
# (1296x2304, density 320, as `tools/play-screenshots.sh tablet` fakes it, the status bar in demo mode), into
# docs/release/play-listing/screenshots-tablet/7-inch/<lang>/0a-listen.jpg and 0b-hold.jpg: they lead the 7-inch slot,
# before the tablet run's five tabs (1-flute … 5-fingers), and that run's clean-up (`[0-9]-*.jpg`) leaves them be.
# Run it after `tools/play-screenshots.sh tablet`; if it reports a sideways shot (the display still turned from that run's
# 10-inch pass), run it again.
#
# The listing's six languages (since 2026-12-18; `LANGS="de es"` draws some): the guide to tuning only in English and
# Croatian, the website's own picture.
#
# Needs the headless emulator (AVD Medium_Phone_API_37.0, started with -no-audio, see CLAUDE.md).
set -u
cd "$(dirname "$0")/../.." || exit 2
ADB=${ADB:-$HOME/Library/Android/sdk/platform-tools/adb}
export ANDROID_SERIAL=${ANDROID_SERIAL:-emulator-5554}
CLASS=app/src/androidTest/java/hr/bertlab/fluteassistant/ui/GuideShots.kt
RAW=$(mktemp -d)
BG=EAF4FF # ui/theme/Color.kt LightFluteColors.page
MODE=phone
LANGS=${LANGS:-en hr de es it fr}
[ "${1:-}" = tablet ] && MODE=tablet
demo() { $ADB shell am broadcast -a com.android.systemui.demo -e command "$@" >/dev/null; } # the status bar's demo mode
if [ "$MODE" = tablet ]; then
  OUT=docs/release/play-listing/screenshots-tablet/7-inch
  NAMES="listen hold"
  trap 'rm -f "$CLASS"; rm -rf "$RAW"; demo exit; $ADB shell settings put global sysui_demo_allowed 0;
    $ADB shell wm size reset; $ADB shell wm density reset' EXIT
else
  OUT=site/src/assets/guide
  NAMES="listen which howtotune hold"
  trap 'rm -f "$CLASS"; rm -rf "$RAW"; demo exit; $ADB shell settings put global sysui_demo_allowed 0' EXIT
fi
# The display upright before the first tablet shot. Once (2026-12-18) every lead shot came out sideways straight after
# the tablet run, and a run of English alone did not do it again: it waits ten seconds at most, says what the display
# reads, and stops rather than shoot it turned (the size check after each shot is the second guard).
rotation() { $ADB shell dumpsys window displays | grep -oE 'mRotation=ROTATION_[0-9]+' | head -1; }
wait_upright() {
  local i
  for i in $(seq 20); do [ "$(rotation)" = mRotation=ROTATION_0 ] && return 0; $ADB shell sleep 0.5; done
  echo "the display is still turned ($(rotation), user_rotation $($ADB shell settings get system user_rotation | tr -d '\r')): run again" >&2
  return 1
}
cp tools/guide-shots/GuideShots.kt "$CLASS"
./gradlew :app:installDebug :app:installDebugAndroidTest || exit 1
$ADB shell cmd uimode night no >/dev/null
$ADB shell settings put system accelerometer_rotation 0
$ADB shell settings put system user_rotation 0
if [ "$MODE" = tablet ]; then
  $ADB shell wm size 1296x2304
  $ADB shell wm density 320
  $ADB shell sleep 2 # the status bar is drawn anew at the new size, and demo mode must come after it
  wait_upright || exit 1
fi
# The status bar in demo mode, as tools/play-screenshots.sh takes its shots: every clock reads 10:00.
# Twice, a second apart: on a cold emulator the first commands come before SystemUI listens (2026-12-18).
$ADB shell settings put global sysui_demo_allowed 1
for round in 1 2; do
  demo enter
  demo clock -e hhmm 1000
  demo notifications -e visible false
  demo battery -e level 100 -e plugged false
  demo network -e wifi show -e level 4
  [ "$round" = 2 ] || $ADB shell sleep 1
done
STATUS=0 # 1 when a picture was never ready: the others are still drawn
for name in $NAMES; do
  for lang in $LANGS; do
    case "$name-$lang" in howtotune-en | howtotune-hr) ;; howtotune-*) continue ;; esac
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
      if [ "$MODE" = tablet ]; then # exactly Play's ratio already: nothing scaled or padded
        file="$OUT/$lang/0$([ "$name" = listen ] && echo a || echo b)-$name.jpg"
        sips -s format jpeg -s formatOptions 95 "$RAW/$lang-$name.png" --out "$file" >/dev/null
        # Straight after the tablet run's sideways pass the display can still be turned, and the shot comes out sideways
        # (2026-12-18): say so and fail, so it is taken again (site/test/store.test.ts checks every tablet picture's size too).
        size=$(sips -g pixelWidth -g pixelHeight "$file" | awk '/pixel/ { printf "%s ", $2 }')
        if [ "$size" != "1296 2304 " ]; then echo "sideways or wrong size, run again: $file is $size" >&2; STATUS=1; fi
      else
        file="$OUT/$lang/$name.jpg"
        sips -z 1920 864 "$RAW/$lang-$name.png" --out "$RAW/$lang-$name-scaled.png" >/dev/null &&
          sips -p 1920 1080 --padColor $BG "$RAW/$lang-$name-scaled.png" >/dev/null &&
          sips -s format jpeg -s formatOptions 95 "$RAW/$lang-$name-scaled.png" --out "$file" >/dev/null
      fi
      echo "shot $file"
    else
      echo "never ready: $lang-$name" >&2
      tail -15 "$RAW/$lang-$name.txt" >&2
      STATUS=1
    fi
    wait
  done
done
exit "$STATUS"
