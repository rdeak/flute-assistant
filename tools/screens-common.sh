# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.
# What the screenshot scripts share (tools/play-screenshots.sh and tools/guide-shots/draw.sh source it, from the repository
# root): the emulator's adb, the six languages, the page colour a shot is padded with, the status bar's demo mode, and the
# app's own words in a language. tools/guide-shots/test-guide-args.sh sources it too, and checks the words with no emulator.
ADB=${ADB:-$HOME/Library/Android/sdk/platform-tools/adb}
export ANDROID_SERIAL=${ANDROID_SERIAL:-emulator-5554}
ALL_LANGS="en hr de es it fr"
LANGS=${LANGS:-$ALL_LANGS} # `LANGS="de es"` runs some
BG=EAF4FF # ui/theme/Color.kt LightFluteColors.page

demo() { $ADB shell am broadcast -a com.android.systemui.demo -e command "$@" >/dev/null; } # the status bar's demo mode
demo_status() { # the same tidy status bar on every shot: 10:00, full battery, wifi, no notifications
  local round
  # Twice, a second apart: the first run after a cold boot kept the real clock on every shot (2026-12-18), the commands
  # sent before SystemUI listened; they change nothing the second time.
  for round in 1 2; do
    demo enter
    demo clock -e hhmm 1000
    demo notifications -e visible false
    demo battery -e level 100 -e plugged false
    demo network -e wifi show -e level 4
    [ "$round" = 2 ] || $ADB shell sleep 1
  done
}

# A string as the app shows it in a language: values-<lang>/strings.xml (English: values/), entities and Android's \' and
# \" undone; of a plural, its "other" text. Every run reads its words here, so a French narrow no-break space or a renamed
# button is never copied.
res() { # language, string or plural name
  local dir=values
  [ "$1" = en ] || dir=values-$1
  python3 -I -c '
import html, re, sys
text = open(sys.argv[1], encoding="utf-8").read()
name = re.escape(sys.argv[2])
m = re.search(r"<string name=\"" + name + r"\"[^>]*>([^<]*)</string>", text)
m = m or re.search(r"<plurals name=\"" + name + r"\">.*?<item quantity=\"other\">([^<]*)</item>", text, re.S)
if not m:
    sys.exit("no string " + sys.argv[2] + " in " + sys.argv[1])
print(html.unescape(m.group(1)).replace(chr(92) + chr(39), chr(39)).replace(chr(92) + chr(34), chr(34)))
' "app/src/main/res/$dir/strings.xml" "$2"
}
# A string's text in each of the six languages as one pattern, "(a|b|…)", for a tap or a wait that holds whichever language
# is on screen. Its number (%1$d) is the second word; with none given, a text that has a number stops before it.
in_every_language() { # string or plural name, then what its %1$d is
  local L text out=
  for L in $ALL_LANGS; do
    text=$(res "$L" "$1") || return 1
    if [ $# -ge 2 ]; then text=${text//'%1$d'/$2}; else text=${text%%'%1$'*}; fi
    out="$out|$text"
  done
  echo "(${out#|})"
}
# A language's words as its screens show them (the five tabs, Play, Stop and the tuner's Tune pill), then its name for the
# Fingers tab's G and the tune's seven notes as its keys read them: those come from the note names' arrays and the octave
# system, so they are written here. A language with no notes here gives nothing and fails.
language_args() { # lang: its eight words and eight note names, on one line
  local n notes words=
  case $1 in
    en) notes="G C4 C4 G4 G4 A4 A4 G4" ;;
    hr|de) notes="G c1 c1 g1 g1 a1 a1 g1" ;;
    es|it|fr) notes="Sol Do3 Do3 Sol3 Sol3 La3 La3 Sol3" ;;
    *) return 1 ;;
  esac
  for n in tab_flute tab_metronome tab_tuner tab_notes tab_fingers play stop mode_target; do
    words="$words$(res "$1" "$n") " || return 1
  done
  echo "$words$notes"
}
guide_language_args() { # lang: one a line, the guide run's twelve words as its screens show them, then the tune's seven notes
  local L=$1 n args slot button
  args=$(language_args "$L") || return 1
  for n in tab_flute tab_tuner tab_notes flute_play stop flute_your_turn speed_done mode_identify pick_notes back_to_games; do
    res "$L" "$n" || return 1
  done
  # The speed knob's word: "Speed: %1$s, tap to change" up to its colon, French "Vitesse : …" without its space.
  res "$L" flute_speed_knob | python3 -I -c 'import sys; print(sys.stdin.read().split(":")[0].strip())' || return 1
  slot=$(res "$L" flute_slot_name) || return 1
  button=$(res "$L" flute_slot_button) || return 1
  slot=${slot/'%1$d'/1}
  printf '%s\n' "${button/'%1$s'/$slot}"
  # shellcheck disable=SC2046 # the notes are single words, split on purpose
  printf '%s\n' $(echo "$args" | cut -d' ' -f10-)
}
