#!/bin/bash
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.
# The app's raw phone captures: one per tab and the 📂 drawer, in the listing's six languages (English, Croatian, German,
# Spanish, Italian and French since 2026-12-18; `LANGS="de es"` runs some), light mode, padded to Play's ratio.
#
# Needs the headless emulator (AVD Medium_Phone_API_37.0, 1080x2400, started with -no-audio, see
# CLAUDE.md) and a debug APK (./gradlew assembleDebug). Installs the APK, clears the app's data,
# drives each tab through uiautomator and writes docs/release/play-listing/captures/<lang>/N-tab.jpg (and 6-load.jpg, the
# store's tunes picture, phone only):
# not for upload (since 2026-12-02), but what the store pictures (`cd site && npm run store-shots`, into
# screenshots/) and the website's guide are drawn from. Each 1080x2400 capture is scaled to 864x1920,
# padded to 1080x1920 (9:16) with the app's sky-blue page colour and saved as JPEG without alpha.
#
# `tools/play-screenshots.sh tablet` writes the tablet shots instead, for Play's two tablet slots, under
# docs/release/play-listing/screenshots-tablet/. There is no tablet AVD, so the phone AVD fakes one with
# `wm size` and `wm density`, at exactly Play's ratios, so nothing is padded or scaled: padding left the
# white rail floating between bars of the page colour. 7-inch: upright, 1296x2304 (9:16, 648 x 1152 dp).
# 10-inch: sideways, 2880x1620 (16:9, 1440 x 810 dp). Android's demo mode tidies the status bar. Upload
# them by hand in Play Console (docs/release/README.md).
#
# `tools/play-screenshots.sh guide` writes the website guide's own pictures instead (since 2026-11-30), the views the
# five shots do not show, into site/src/assets/guide/<lang>/, sized and padded as the phone shots are, the credits (the
# guide's grown-ups' corner) among them; `tools/play-screenshots.sh guide credits` takes that one picture alone. In the
# six languages too (since 2026-12-18, `LANGS` the same), each run's words read from that language's strings.xml
# (`guide_language_args`; tools/guide-shots/test-guide-args.sh checks them).
set -u
cd "$(dirname "$0")/.." || exit 2
ADB=${ADB:-$HOME/Library/Android/sdk/platform-tools/adb}
export ANDROID_SERIAL=${ANDROID_SERIAL:-emulator-5554}
export PYTHONUTF8=1
PKG=hr.bertlab.fluteassistant
MODE=phone
if [ "${1:-}" = tablet ]; then
  MODE=tablet
  shift
  [ $# -eq 0 ] || { echo "tablet mode writes to screenshots-tablet/ and takes no folder" >&2; exit 2; }
fi
GUIDE_ONLY=
if [ "${1:-}" = guide ]; then
  MODE=guide
  shift
  case "${1:-}" in
    '') ;;
    credits) GUIDE_ONLY=credits; shift ;;
    *) echo "guide mode writes to site/src/assets/guide/ and takes no folder; 'credits' takes that picture alone" >&2; exit 2 ;;
  esac
  set -- site/src/assets/guide
fi
OUT=${1:-docs/release/play-listing/captures}
LANGS=${LANGS:-en hr de es it fr}
MIC_WAIT=0 # seconds on the tuner before its shot, for the microphone chip to go
RAW=$(mktemp -d)
BG=EAF4FF # ui/theme/Color.kt LightFluteColors.page

PY='
import sys, re, html
mode, want = sys.argv[1], sys.argv[2]
nodes = re.findall(r"<node [^>]*>", sys.stdin.read())
def val(n, attr):
    m = re.search(" " + attr + "=\"([^\"]*)\"", n)
    return html.unescape(m.group(1)) if m else ""
if mode == "exact":  # keys and buttons carry a content description; the name row and pills only text
    hit = next((n for n in nodes if val(n, "content-desc") == want), None) or next((n for n in nodes if val(n, "text") == want), None)
elif mode == "desc":
    hit = next((n for n in nodes if re.fullmatch(want, val(n, "content-desc"))), None)
elif mode == "any":  # the text or the description
    hit = next((n for n in nodes if re.fullmatch(want, val(n, "text")) or re.fullmatch(want, val(n, "content-desc"))), None)
else:
    hit = next((n for n in nodes if re.fullmatch(want, val(n, "text"))), None)
if hit:
    x1, y1, x2, y2 = map(int, re.search(r"bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"", hit).groups())
    print((x1 + x2) // 2, (y1 + y2) // 2, val(hit, "text") or val(hit, "content-desc"))
'
find_node() { $ADB exec-out uiautomator dump /dev/tty 2>/dev/null | python3 -c "$PY" "$1" "$2"; } # prints "x y label"
tap() { # $1 exact label; or "text <regex>" / "desc <regex>" for a pattern on the text or the description
  local r x y mode=exact want=$1
  case $1 in text\ *|desc\ *) mode=${1%% *}; want=${1#* };; esac
  r=$(find_node "$mode" "$want"); [ -n "$r" ] || { echo "no node: $1" >&2; return 1; }
  read -r x y _ <<<"$r"; $ADB shell input tap "$x" "$y"; $ADB shell sleep 0.4
}
wait_node() { # $1 exact label: waits for it to appear (the first start after an install is slow)
  local i
  for i in $(seq 20); do [ -n "$(find_node exact "$1")" ] && { echo "$1 up after $i dump(s)"; return 0; }; $ADB shell sleep 0.5; done
  echo "never appeared: $1" >&2; return 1
}
wait_any() { # $1 a pattern on a node's text or description: waits for it to appear (a drawer still opening)
  local i
  for i in $(seq 20); do [ -n "$(find_node any "$1")" ] && return 0; $ADB shell sleep 0.25; done
  echo "never appeared: $1" >&2; return 1
}
hold() { # $1 exact label, $2 ms: keeps a finger on it that long without moving
  local r x y
  r=$(find_node exact "$1"); [ -n "$r" ] || { echo "no node: $1" >&2; return 1; }
  read -r x y _ <<<"$r"; $ADB shell input swipe "$x" "$y" "$x" "$y" "$2"; $ADB shell sleep 0.2
}
shot() { # $1 language, $2 file name
  local raw="$RAW/$1-$2.png" out="$OUT/$1/$2.jpg"
  mkdir -p "$OUT/$1"
  $ADB exec-out screencap -p > "$raw"
  if [ "$MODE" = tablet ]; then
    sips -s format jpeg -s formatOptions 95 "$raw" --out "$out" >/dev/null
  else
    sips -z 1920 864 "$raw" --out "$RAW/$1-$2-scaled.png" >/dev/null &&
      sips -p 1920 1080 --padColor $BG "$RAW/$1-$2-scaled.png" >/dev/null &&
      sips -s format jpeg -s formatOptions 95 "$RAW/$1-$2-scaled.png" --out "$out" >/dev/null
  fi
  echo "shot $out"
}
answer_note() { # taps the staff place of the note named on screen: C4..C6 in English, c1..c3 in Croatian and German, Do3..Do5 in fixed do
  local r x y name pos
  r=$(find_node text "([A-Ha-h]|Do|R[eé]|Mi|Fa|Sol|La|Si)[1-7]"); [ -n "$r" ] || { echo "no note name on screen" >&2; return 1; }
  name=${r##* }
  pos=$(python3 -c "
import sys, re
n = sys.argv[1]; head, octave = re.fullmatch(r'(\\D+)(\\d)', n).groups(); octave = int(octave)
do = ['Do', 'Re', 'Mi', 'Fa', 'Sol', 'La', 'Si']
if head.replace('é', 'e') in do:  # fixed do: Do3 is middle C, staff position 1
    index, lowest = do.index(head.replace('é', 'e')), 3
else:  # letters: c1 in Croatian and German (H for B), C4 in English
    index, lowest = 'CDEFGAB'.index(head.upper().replace('H', 'B')), 1 if head.islower() else 4
print(index + 7 * (octave - lowest) + 1)" "$name")
  # The place by its own name only: "Streak of 2" carries a number too.
  tap "desc (Staff position $pos|Mjesto $pos u crtovlju|Position $pos auf den Notenlinien|Posición $pos del pentagrama|Posizione $pos sul pentagramma|Position $pos sur la portée)" ||
    { echo "no staff position $pos" >&2; return 1; }
  echo "$name -> staff position $pos"
}

# The flute opens on its first screen (since 2026-12-10): a tap on the lines opens writing, the empty slot's dashed hint
# ("✏️ Tap the lines …") or, with a tune there, its row; ✓ OK ("Done writing" to a screen reader) goes back.
open_writing() {
  { tap "text ✏️ .*" || tap "desc (Your tune|Tvoja pjesmica|Dein Lied|Tu canción|La tua canzone|Ta chanson).*"; } || return 1
  $ADB shell sleep 1
}
close_writing() { tap "desc (Done writing|Gotovo s pisanjem|Fertig mit Schreiben|Terminar de escribir|Ho finito di scrivere|Fini d'écrire)" || return 1; $ADB shell sleep 1; }
# The tune's tab's 📂 half (since 2026-12-11): its drawer, "Tunes on the website" and "A file on the phone", the store's tunes picture.
# Its shot waits for the drawer's 🌍 tile, then for the slide to end.
open_load() {
  tap "desc (Bring in a tune|Učitaj pjesmicu|Ein Lied holen|Cargar una canción|Carica una canzone|Charger une chanson)" || return 1
  wait_any ".*(Tunes on the website|Pjesmice na webu|Lieder auf der Website|Canciones en la web|Canzoni sul sito|Chansons sur le site).*" || return 1
  $ADB shell sleep 1
}

run_language() { # lang, flute tab, metronome tab, tuner tab, notes tab, fingers tab, play, stop, target-mode pill, Fingers' G, tune notes...
  local L=$1 TAB_FLUTE=$2 TAB_METRONOME=$3 TAB_TUNER=$4 TAB_NOTES=$5 TAB_FINGERS=$6 PLAY=$7 STOP=$8 TARGET=$9 G=${10}; shift 10
  local TUNE=("$@") last i n r x y
  last=${TUNE[$((${#TUNE[@]} - 1))]}
  $ADB shell pm clear $PKG >/dev/null
  $ADB shell pm grant $PKG android.permission.RECORD_AUDIO
  $ADB shell pm grant $PKG android.permission.POST_NOTIFICATIONS
  $ADB shell cmd locale set-app-locales $PKG --user 0 --locales "$L"
  $ADB shell am start -n $PKG/.MainActivity >/dev/null
  # The shots follow the tab bar's order, so the listing leads with the tab the app opens on. Each
  # tab is tapped, never assumed open: in English the flute's Play and the metronome's share a label.
  # Flute: the first notes of a tune played, the last one held while the shot is taken. The keys
  # are held right after the start, so wait for the screen: a key held too early is lost.
  wait_node "$TAB_FLUTE" || return 1; $ADB shell sleep 1
  tap "$TAB_FLUTE" || return 1; $ADB shell sleep 1
  open_writing || return 1
  # A note is as long as its key is held, in beats of the metronome's tempo (120 after pm clear,
  # so 500 ms is a beat): each a quarter note, then the last held past two beats during the shot,
  # so the held step's yellow band has grown to a half note, as on the canvas board.
  for n in "${TUNE[@]:0:$((${#TUNE[@]} - 1))}"; do hold "$n" 500 || return 1; done
  r=$(find_node exact "$last"); [ -n "$r" ] || { echo "no node: $last" >&2; return 1; }; read -r x y _ <<<"$r"
  # Held 2000 ms, a whole note (1616 to 2538 ms): past 2538 the length comes round to a sixteenth (2026-12-12).
  $ADB shell input swipe "$x" "$y" "$x" "$y" 2000 & $ADB shell sleep 1.0; shot "$L" 1-flute; wait
  close_writing || return 1
  # The 📂 drawer over the first screen with the tune just written (phone only: the tablet slots keep their five tabs).
  if [ "$MODE" != tablet ]; then open_load || return 1; shot "$L" 6-load; $ADB shell input keyevent 4; $ADB shell sleep 1; fi
  # Metronome, running so a beat bubble is lit with the speed's animal on it.
  tap "$TAB_METRONOME" || return 1; $ADB shell sleep 1
  tap "$PLAY" || return 1; $ADB shell sleep 1.3; shot "$L" 2-metronome; tap "$STOP" || return 1
  # Tuner in "Tune" mode: the target note in its pitch window and its fingering show without a microphone.
  tap "$TAB_TUNER" || return 1; $ADB shell sleep 1; tap "text .*$TARGET" || return 1; $ADB shell sleep 1; $ADB shell sleep "$MIC_WAIT"; shot "$L" 3-tuner
  # Notes: three right answers, then the fourth caught during its feedback (the note in colour, flames). The tab opens
  # on its grid of games (since 2026-12-03), so Find's tile is tapped first, by its word's emoji in both languages.
  tap "$TAB_NOTES" || return 1; $ADB shell sleep 1
  tap "text 🔎 .*" || return 1; $ADB shell sleep 1
  for i in 1 2 3; do answer_note || return 1; $ADB shell sleep 1.6; done
  answer_note || return 1; $ADB shell sleep 0.3; shot "$L" 4-notes; $ADB shell sleep 1.5
  # Fingers (since 2026-11-17): G in every octave, a beginner's first left-hand note, with the keys to press.
  tap "$TAB_FINGERS" || return 1; $ADB shell sleep 1; tap "$G" || return 1; $ADB shell sleep 1; shot "$L" 5-fingers
}

# The website guide's own pictures (site/src/data/guide.ts, since 2026-11-30): the views its cards tell about that the
# listing's five shots do not show. Three of them (Listen to me, Hold, the tuner's Which?) could be taken here only as
# they stand with nothing heard, the emulator having no sound: the site's pictures of those, and of the guide to tuning,
# are drawn from the app's own screen in a state a child's playing gives (tools/guide-shots/draw.sh; site/README.md,
# "The guide's pictures"), and a run of this mode does not replace them unless GUIDE_RESTING=1.
run_guide_language() { # lang, then guide_language_args's twelve words, then the tune's notes
  local L=$1 TAB_FLUTE=$2 TAB_TUNER=$3 TAB_NOTES=$4 PLAY=$5 STOP=$6 LISTEN=$7 OK=$8 WHICH=$9 PICK=${10} BACK=${11}
  local SPEED=${12} SLOT=${13}; shift 13
  local TUNE=("$@") n resting=${GUIDE_RESTING:-0}
  $ADB shell pm clear $PKG >/dev/null
  $ADB shell pm grant $PKG android.permission.RECORD_AUDIO
  $ADB shell pm grant $PKG android.permission.POST_NOTIFICATIONS
  $ADB shell cmd locale set-app-locales $PKG --user 0 --locales "$L"
  $ADB shell am start -n $PKG/.MainActivity >/dev/null
  wait_node "$TAB_FLUTE" || return 1; $ADB shell sleep 1
  tap "$TAB_FLUTE" || return 1; $ADB shell sleep 1
  # The credits (the guide's grown-ups' corner): a long press on the robot, whose description is the app's name in every
  # language. A run stops when they do not open: Back on the tunes' tab would send the app away and spoil every later shot.
  hold "Flute Assistant" 1200 || return 1; $ADB shell sleep 1; shot "$L" credits; $ADB shell input keyevent 4; $ADB shell sleep 1
  [ "$GUIDE_ONLY" = credits ] && return 0
  open_writing || return 1
  for n in "${TUNE[@]}"; do hold "$n" 500 || return 1; done
  close_writing || return 1
  # Play: past the count-in's bar (four clicks at 120), the animal on the tune's third note.
  tap "$PLAY" || return 1; $ADB shell sleep 3.2; shot "$L" play; $ADB shell sleep 4.5
  # Listen to me, resting: the count-in's stones and "Get ready".
  if [ "$resting" = 1 ]; then
    tap "$LISTEN" || return 1; $ADB shell sleep 1.4; shot "$L" listen; tap "$STOP" || return 1; $ADB shell sleep 1
  fi
  # The speed panel: the ring, the beats and the bell. The knob is found by its spoken name's first word ("Speed: …").
  tap "desc $SPEED.*" || return 1; $ADB shell sleep 1; shot "$L" speed; tap "$OK" || return 1; $ADB shell sleep 1
  # The slot drawer ("Saved tunes", the six numbered books; the shelf before 2026-12-10) after a tune from the website's
  # library went into the open book: a "view" of the file, as a download opens it, then a tap on the tune's tab, found
  # by its spoken name ("Book 1, tap to choose another"). Back closes the drawer.
  $ADB shell mkdir -p /sdcard/Android/data/$PKG/files
  $ADB push "site/public/musicxml/Twinkle, Twinkle.musicxml" /sdcard/Android/data/$PKG/files/tune.musicxml >/dev/null
  $ADB shell am start -a android.intent.action.VIEW -t application/vnd.recordare.musicxml+xml \
    -d "file:///sdcard/Android/data/$PKG/files/tune.musicxml" -n $PKG/.MainActivity >/dev/null
  $ADB shell sleep 2; tap "$SLOT" || return 1; $ADB shell sleep 1
  shot "$L" books; $ADB shell input keyevent 4; $ADB shell sleep 1
  # Notes: Hear after its phrase has played, then the notes to choose from. The tab opens on its grid of games (since
  # 2026-12-03): a tile opens a game, and the round arrow (BACK, "Back to the games") goes back to the grid for the next.
  tap "$TAB_NOTES" || return 1; $ADB shell sleep 1
  tap "text 👂 .*" || return 1; $ADB shell sleep 3; shot "$L" hear
  tap "$PICK" || return 1; $ADB shell sleep 1; shot "$L" pick; tap "$OK" || return 1; $ADB shell sleep 1
  if [ "$resting" = 1 ]; then
    tap "$BACK" || return 1; $ADB shell sleep 1
    tap "text 🎈 .*" || return 1; $ADB shell sleep 2; shot "$L" hold
    tap "$TAB_TUNER" || return 1; $ADB shell sleep 1; tap "$WHICH" || return 1; $ADB shell sleep 1; shot "$L" which
  fi
}
# A string as the app shows it in a language: values-<lang>/strings.xml (English: values/), entities and Android's \' and
# \" undone. The guide run reads its words here, so a French narrow no-break space or a renamed button is never copied.
res() { # language, string name
  local dir=values
  [ "$1" = en ] || dir=values-$1
  python3 -I -c '
import html, re, sys
text = open(sys.argv[1], encoding="utf-8").read()
m = re.search(r"<string name=\"" + re.escape(sys.argv[2]) + r"\"[^>]*>([^<]*)</string>", text)
if not m:
    sys.exit("no string " + sys.argv[2] + " in " + sys.argv[1])
print(html.unescape(m.group(1)).replace(chr(92) + chr(39), chr(39)).replace(chr(92) + chr(34), chr(34)))
' "app/src/main/res/$dir/strings.xml" "$2"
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
guide_languages() { # every language in LANGS; one whose run stops is named at the end, and the run fails
  local L w words failed=
  for L in $LANGS; do
    words=()
    while IFS= read -r w; do words+=("$w"); done < <(guide_language_args "$L")
    [ ${#words[@]} -eq 19 ] || { echo "no guide words for $L" >&2; failed="$failed $L"; continue; }
    run_guide_language "$L" "${words[@]}" || failed="$failed $L"
  done
  [ -z "$failed" ] || { echo "FAILED:$failed (see the messages above)" >&2; return 1; }
}

$ADB install -r app/build/outputs/apk/debug/app-debug.apk >/dev/null || exit 1
$ADB shell cmd uimode night no >/dev/null
# Each language's words as its screens show them (values-<lang>/strings.xml: tab_*, play, stop, mode_target, and the keys'
# names), and the tune's notes as its keys read them. A language whose run misses a word stops there and is named at the end.
language_args() {
  case $1 in
    en) echo "Tunes Metronome Tuner Notes Fingers Play Stop Tune G C4 C4 G4 G4 A4 A4 G4" ;;
    hr) echo "Pjesmice Metronom Štimer Note Grifovi Sviraj Stani Ugodi G c1 c1 g1 g1 a1 a1 g1" ;;
    de) echo "Lieder Metronom Stimmgerät Noten Griffe Spielen Stopp Stimmen G c1 c1 g1 g1 a1 a1 g1" ;;
    es) echo "Canciones Metrónomo Afinador Notas Posiciones Tocar Parar Afinar Sol Do3 Do3 Sol3 Sol3 La3 La3 Sol3" ;;
    it) echo "Canzoni Metronomo Accordatore Note Posizioni Suona Ferma Accorda Sol Do3 Do3 Sol3 Sol3 La3 La3 Sol3" ;;
    fr) echo "Chansons Métronome Accordeur Notes Doigtés Jouer Arrêter Accorder Sol Do3 Do3 Sol3 Sol3 La3 La3 Sol3" ;;
    *) return 1 ;;
  esac
}
all_languages() {
  local L args failed=
  for L in $LANGS; do
    args=$(language_args "$L") || { echo "no words for $L in language_args" >&2; failed="$failed $L"; continue; }
    rm -f "$OUT/$L"/[0-9]-*.jpg # a renamed tab must not leave its old shot behind
    # shellcheck disable=SC2086 # the words are single words, split on purpose
    run_language "$L" $args || failed="$failed $L"
  done
  [ -z "$failed" ] || { echo "FAILED:$failed (see the messages above)" >&2; return 1; }
}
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
tablet_pass() { # slot, wm size, user_rotation
  OUT=docs/release/play-listing/screenshots-tablet/$1
  $ADB shell wm size "$2"
  $ADB shell wm density 320
  $ADB shell settings put system user_rotation "$3"
  $ADB shell sleep 2 # the status bar is drawn anew at the new size, and demo mode must come after it
  demo_status
  all_languages || STATUS=1
  demo exit
}
STATUS=0 # 1 when a language's run stopped: the other languages still run, the device is still put back
if [ "$MODE" = tablet ]; then
  MIC_WAIT=8
  $ADB shell settings put system accelerometer_rotation 0
  $ADB shell settings put global sysui_demo_allowed 1
  tablet_pass 7-inch 1296x2304 0
  tablet_pass 10-inch 1620x2880 1
  $ADB shell settings put global sysui_demo_allowed 0
  $ADB shell wm size reset
  $ADB shell wm density reset
  $ADB shell settings put system user_rotation 0
  OUT=docs/release/play-listing/screenshots-tablet
else # the phone shots and the guide's: the status bar in demo mode too (since 2026-12-02), so every clock reads 10:00
  $ADB shell settings put global sysui_demo_allowed 1
  demo_status
  if [ "$MODE" = guide ]; then guide_languages || STATUS=1; else all_languages || STATUS=1; fi
  demo exit
  $ADB shell settings put global sysui_demo_allowed 0
fi
$ADB shell pm clear $PKG >/dev/null
$ADB shell cmd locale set-app-locales $PKG --user 0 --locales en
rm -rf "$RAW"
ls -la "$OUT"/*
exit "$STATUS"
