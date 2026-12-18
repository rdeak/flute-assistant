#!/bin/bash
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.
# Checks the guide run's words (tools/play-screenshots.sh, `guide_language_args`) without an emulator: each of the six
# languages gives twelve words, read from its own strings.xml as its screens show them, and the tune's seven notes; an
# unknown language gives nothing and fails. And the guide to tuning is drawn in all six (draw.sh, GuideShots.kt).
# Run: tools/guide-shots/test-guide-args.sh (exit 0 when every check holds).
set -u
cd "$(dirname "$0")/../.." || exit 2
S=tools/play-screenshots.sh
fails=0
check() { # $1 what, $2 got, $3 wanted
  if [ "$2" = "$3" ]; then echo "ok   $1"; else echo "FAIL $1: got [$2], wanted [$3]"; fails=$((fails + 1)); fi
}
fn() { awk -v name="$1" '$0 ~ "^" name "\\(\\) \\{" { on = 1 } on { print } on && /^}/ { exit }' "$S"; } # a function's lines
for f in res guide_language_args language_args; do
  body=$(fn "$f")
  [ -n "$body" ] || { echo "FAIL $f() is not in $S"; fails=$((fails + 1)); continue; }
  eval "$body"
done

for L in en hr es it de fr; do
  lines=()
  while IFS= read -r w; do lines+=("$w"); done < <(guide_language_args "$L" 2>/dev/null)
  check "$L: twelve words and seven notes" "${#lines[@]}" 19
  empty=0; for w in "${lines[@]+"${lines[@]}"}"; do [ -n "$w" ] || empty=1; done
  check "$L: no word is empty" "$empty" 0
done

got=$(guide_language_args en 2>/dev/null | paste -sd '|' -)
check "en: the words as its screens show them" "$got" \
  "Tunes|Tuner|Notes|Play|Stop|Listen to me|OK|Which?|Pick|Back to the games|Speed|Book 1, tap to choose another|C4|C4|G4|G4|A4|A4|G4"
got=$(guide_language_args fr 2>/dev/null | sed -n 8p)
check "fr: Which? keeps its narrow no-break space" "$got" "$(printf 'Laquelle\342\200\257?')"
got=$(guide_language_args fr 2>/dev/null | sed -n 11p)
check "fr: the speed knob's word, without its space and colon" "$got" "Vitesse"
got=$(guide_language_args it 2>/dev/null | sed -n 12p)
check "it: the slot button's apostrophe unescaped" "$got" "Canzone 1, tocca per sceglierne un'altra"
got=$(guide_language_args es 2>/dev/null | sed -n '13,19p' | paste -sd ' ' -)
check "es: the tune's notes in fixed do" "$got" "Do3 Do3 Sol3 Sol3 La3 La3 Sol3"
got=$(guide_language_args pt 2>/dev/null); status=$?
check "pt: an unknown language fails" "$status" 1
check "pt: and gives no word" "$got" ""

for L in en hr es it de fr; do
  got=$(grep -c "fun howtotune_$L()" tools/guide-shots/GuideShots.kt)
  check "GuideShots.kt draws the guide to tuning in $L" "$got" 1
done
got=$(grep -c 'howtotune-\*) continue' tools/guide-shots/draw.sh)
check "draw.sh skips the guide to tuning in no language" "$got" 0
bash -n "$S" && bash -n tools/guide-shots/draw.sh
check "both scripts parse" "$?" 0

[ "$fails" = 0 ] && echo "all checks hold" || { echo "$fails check(s) failed"; exit 1; }
