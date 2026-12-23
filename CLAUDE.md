# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this is

Flute Assistant: a single-module Android app (metronome, chromatic tuner, a note reading
game with two listening games beside it, Hold (a long note) and Scales (a scale from memory), a digital flute and a fingering chart) for primary-school children learning the flute. Package and applicationId are `hr.bertlab.fluteassistant`; the
project folder keeps the old name FluteTempo. Shipped languages: English (default resources), Croatian
(`values-hr`) and, since 2026-12-17, German, Spanish, Italian and French (`values-de`, `-es`, `-it`, `-fr`).

## Git rules

Do not commit, push, or create git worktrees in this repository. Leave changes in the working
tree for the user to review and commit. A recorded session is a child's playing: never commit one
(the repository is public).

## License

GPL-3.0-or-later with the section 7 terms in `NOTICE`; the copyright holder is Bertlab d.o.o. (the
name on the Play listing). `LICENSE` stays the exact GPL text, so GitHub detects it. Every new
Kotlin, Java, Python or shell source file starts with the two-line header (after any shebang):

```kotlin
// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.
```

Section 7 is why the header is there: the terms, or a pointer to them, must be in the source files.
The source address is written in `NOTICE` only: the app does not show it (the user dropped it on
2026-11-05, users do not need it); what the credits show is in `ui/CLAUDE.md`. The privacy policy's
address is the Play Console field, which only changes after a review.

## Commands

Everything goes through the wrapper. The configuration cache is on.

```sh
./gradlew testDebugUnitTest                               # every JVM test: the rules, the view models and the screens (about 25 s)
./gradlew :app:testDebugUnitTest --tests '*NoteMathTest*' # one test class
./gradlew :app:testDebugUnitTest --tests '*MetronomeViewModelTest.tempo feel follows the bpm'  # one test
./gradlew :app:testDebugUnitTest --tests '*FluteScreenTest*'  # one screen's tests, on the JVM
./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=hr.bertlab.fluteassistant.ui.tuner.TunerScreenTest  # the same class on the emulator
./gradlew testDebugUnitTest lintRelease bundleRelease     # pre-upload check (docs/release/README.md)
ANDROID_SERIAL=emulator-5554 ./gradlew :app:installDebug -PleakCanary   # debug build with LeakCanary, emulator only
```

The screen tests (`app/src/androidTest`) run two ways since 2026-11-10. `testDebugUnitTest` compiles
them a second time and runs them on the JVM under Robolectric, all of them in seconds: that is the
check after a change. The emulator runs the same classes as instrumented tests, many minutes for all
of them: that is the check before a release, and after a change to drawing, sizes or a gesture, since
a test whose first line is `needsDevice()` (it reads the screen's pixels or needs a real gesture's
cancel) is skipped on the JVM, and fonts and emoji there are not a phone's.

Recorded "Your turn" sessions (pull, replay, sweep, report): the `sessions` skill
(`.claude/skills/sessions/SKILL.md`).

### Emulator

Running on the emulator and instrumented tests: the `emulator` skill (`.claude/skills/emulator/SKILL.md`).
In short: a phone is often attached, so pin `ANDROID_SERIAL=emulator-5554`; start the AVD with
`-no-audio`; pass one test class at a time; the test run uninstalls the app when it finishes.

### Release

The release process (version bump in `gradle.properties`, the release workflow,
signing, Play upload, store graphics and screenshots) is in the `release` skill
(`.claude/skills/release/SKILL.md`) and `docs/release/`. Never read or print the keystore password.

## Website

`site/` is the app's website, flute-assistant.bertlab.hr; what to know before changing it is in `site/CLAUDE.md`.

## Build wiring

AGP 9 with built-in Kotlin, the version constraints, the debug and release source sets and the
AppCompat language switch: `.claude/rules/build-wiring.md`, which loads with the gradle, manifest,
theme and debug/release files.

## Architecture

Three layers, each a top-level package under `hr.bertlab.fluteassistant` (since 2026-11-10, when the
rules moved out of the ViewModels):

- `domain/` holds the rules as plain Kotlin with no Android import, a package per feature.
  `settings/SettingsStore` is the one storage interface for settings (and `flute/BookStore` the books', since
  2026-11-26), and `settings/MetronomeSettings` the one
  owner of the metronome's tempo and beat, which the metronome tab and the flute both read and change
  there and nowhere else. A rule goes here and is tested here, on the JVM, with no dispatcher.
  Since 2026-11-26 the flute's tune is a score, MusicXML's structure, with packages by ability: `domain/score` (the
  score, its line of what sounds and `Duration`), `domain/engrave` (the book's rules), `domain/perform` (Play's
  timing) and `domain/edit` (the keys); `domain/flute` keeps the flute's own rules (Your turn, the songbook). Since
  2026-12-02 `domain/scales` spells a scale or arpeggio by letters (the website's scale files are written from it, and since
  2026-12-03 the notes tab's scales game plays from it, every shape it writes since 2026-12-04: the chromatic scales and the
  sevenths too, which `domain/notes/ScaleItem` lists beside the keys). Since 2026-12-08 a score can carry a piano part,
  heard in Play only (spec `docs/superpowers/specs/2026-12-08-flute-piano-design.md`): `domain/score/PianoPart` (its own
  time, 48 ticks a quarter), `domain/perform/Performance` (one timetable for both parts) and `domain/engrave/PianoPage`
  (what its card draws); its sound is `audio/flute/PianoSynth`, in the flute's stream. Since 2026-12-09 (stage 2) the child
  writes it with the flute's keys under two instrument tabs, 🪈 and 🎹 (a 🪈 | 🎹 toggle until 2026-12-11): `domain/edit/PianoWriter` (beside `ScoreWriter`, which stays the
  tune's one owner) and the writing stage `ui/flute/PianoWriting`.
- `audio/`, `data/` and `playback/` implement the interfaces the rules and the screens use (`data/musicxml` the file,
  a book's and, since stage 2 of 2026-11-26, one opened with the app from elsewhere, checked by
  `domain/flute/OpenedFile` and handed by the `TuneInbox` to the flute, which puts it into the open slot (since 2026-12-10); spec
  `docs/superpowers/specs/2026-11-26-musicxml-tunes-in-design.md`; `data/books` the books on the phone); the logger and the session recorder differ by build type (`SessionModule`).
- `ui/` shows it: one ViewModel per tab, which gives the rules the clock, the sound, the storage
  and the log and holds no rule of its own, and stateless `*Content` composables that take the
  state and the callbacks.

A tab does not import another tab's `ui` package and is never handed another tab's ViewModel; what
two tabs share has one owner below them. The one import that stands is the flute showing the
metronome's own stage (a composable and its state) as its speed panel.

Each folder's CLAUDE.md loads when you work there and holds what must not be broken; a short one in
`audio/` or `domain/` points to its tab's. For `ui/`, `ui/flute/`,
`ui/notes/` and, in part, `ui/tuner/` the long text (how it works, the reasons, who decided what) is `DESIGN.md` beside the
CLAUDE.md, and the songbook's is `ui/flute/SONGBOOK.md`: these are not loaded by themselves, so
read the part the CLAUDE.md names before you change that part.

### Strings

Every user-visible string is a resource in `values/strings.xml` and in each of the five other languages' files
(`values-hr`, `-de`, `-es`, `-it`, `-fr`; since 2026-12-17 the four new ones, spec
`docs/superpowers/specs/2026-12-17-four-more-languages-design.md`, their okayed words in the `-glossaries.md` beside it). A
new string goes into all six. Domain enums stay language-free; `ui/common/Labels.kt` maps them to
string resources and builds note names from the `note_names_natural`/`_sharp`/`_flat` arrays, a name per letter, as long as
the language makes it: Croatian and German the letters with the H / B convention (cis, es), Spanish, Italian and French fixed
do (Do Re Mi Fa Sol La Si, French Ré). The octave figure follows one of three systems (`note_octave_system`): scientific in
English (middle C is C4), Helmholtz in Croatian and German (c¹), Franco-Belgian in the fixed-do three (Do³). A step, bubble or
bead too narrow for a long name widens for it (the user's pick B, 2026-12-17; `ui/flute/CLAUDE.md`). One spelling for what the app makes since 2026-11-16 (`domain/tuner/NoteSpelling`: its keys, the
tuner, the games, the Fingers tab): C♯ E♭ F♯ G♯ B♭ (cis es fis gis b), a sharp on the letter below and a flat on the
letter above, in that letter's color. A written note from a file keeps its own spelling (since 2026-12-02, the user's
yes to rewording this rule; spec `docs/superpowers/specs/2026-12-02-file-spelling-reading-design.md`): D♯ is "D♯" /
"dis" in D's color, named from the same arrays (`Labels.kt`'s `Pitch` functions; a sound is named through them too, as its one spelling writes it). Every language addresses the child in the informal singular (ti, du, tú, tu).

### Kid-friendly UI constraint

The UI was deliberately reduced (spec: `docs/superpowers/specs/2026-10-22-kid-friendly-ui-design.md`,
follow-up: `docs/superpowers/specs/2026-10-22-metronome-controls-and-language-design.md`) and on
2026-10-24 redrawn from the user's Claude Design canvas. What each tab shows, and why, is in that
tab's CLAUDE.md; these rules hold on all of them:

- Do not reintroduce numbers or jargon (BPM, Hz, cents, Italian markings) or extra controls on the
  main screens; an "advanced mode" is the intended home for those features.
- Three numbers are meant to be there, keep them: the metronome's tempo figure (also in the flute's
  speed panel), the time signature's figures on the flute's staff, the first number the user asked
  for on a main screen (and on the piano's lines, under it in Play since 2026-12-08 and on its writing stage since
  2026-12-09, the same figures: the piano spec, "The stage while 🎹 is chosen"), and since 2026-12-12 the flute's slots'
  numbers, 1 to 6, on the tune's tab, the slot drawer's covers and the Load drawer's line, where a sweet each stood (the
  user: "I don't like sweets as marks of save slots, convert them to numbers"; of #1 to #6 and 1 to 6 drawn on the app, the
  user's pick B: a bare figure, as a # beside the key signature's ♯ reads as a sharp; `ui/flute/SONGBOOK.md`). The notes game's summary and Your turn show no number, and Your turn has no
  summary, but for the ended run's one line when a third of its notes were missed, late or early ("🐢 Try a
  slower speed", "➡️ Often late. Try a slower speed", "⬅️ Often early. Wait for the tick"; since 2026-11-27,
  when the beat began to lead Your turn, `ui/flute/CLAUDE.md`; it took the place of the line about speed,
  "🐢 Slower than the 🐇", of 2026-11-14).
- The score's own marks are not jargon (since 2026-12-09; spec `docs/superpowers/specs/2026-12-09-flute-marks-and-dynamics-design.md`,
  okayed by the user): the loudness letters pp to ff, the hairpins, staccato, accent, tenuto and the fermata stand on the
  flute's staff and its sticker key as a printed page draws them, in the music font. They are the okayed letters, as the
  time signature's figures are the okayed number: no word or other marking comes with them (a screen reader says their names).
- The user rejected a wider layout (−/+ beside the ring, a ten-button signature scroller, flags in
  the content area) as too packed: keep the screens this sparse. The one agreed exception is the
  sideways layout (a phone on its side, 2026-11-05; spec
  `docs/superpowers/specs/2026-11-05-landscape-design.md`, `ui/DESIGN.md`): its width goes to size and
  air, not to more things, and the turned-down list below holds there too. A tablet's room goes the
  same way (2026-11-06, `ui/DESIGN.md`, "Tablets"): the tab grows, and nothing is added.
- Added at the user's request, so they stay. Each is told in full, with what must not change, in its file; read that
  before proposing a change to it: the day/night switch (`ui/DESIGN.md`), the tuner's picture cards
  (`ui/tuner/CLAUDE.md`), the Fingers tab (`ui/fingers/CLAUDE.md`); on the flute (`ui/flute/CLAUDE.md`) the ⌒ and ♯♭
  keys, the caret and choosing a step to change, the octave pills (never hide the octave figure, work the octave out for the child or
  move the notes over rows), the speed panel's bell (no word, no other setting, no volume), the count-in's stepping
  stones (no number, nothing that says "play" before beat one), the first screen's two 🗑️ keys (since 2026-12-17: the
  whole tune and the piano, each asking first; no word, no undo), the instrument tabs 🪈 🎹 on the writing card (two
  pictures, no word; the 🪈 | 🎹 toggle until 2026-12-11; the piano's writing stage under them) and the sticker key (since 2026-12-09: pictures only, its second face on the pills and the letter keys,
  no key moving); on the notes tab (`ui/notes/CLAUDE.md`) the grid of games
  (no pills in a game, no game remembered), Hold (a dropped balloon never pops, loudness is never judged) and the scales
  game (since 2026-12-22 a tap on a scale's sticker plays it: no list, no OK, no draw; judges only which note: no timing, tick, sound or
  number; a range is words; no "More" chip, no fifth tile); both
  listen only while their balloon or staff is on screen; and, since 2026-12-23, the robot's tour (`ui/tour/CLAUDE.md`, spec
  `docs/superpowers/specs/2026-12-22-onboarding-tour-design.md`): a new install opens with it, on Twinkle in slot 1, and a tap on the
  robot (the logo, with a small ?) plays the open tab's own again, or, with a view of Tunes open (writing, Play, Listen to me, the
  slots, Load, the speed panel), that view's own help (spec `docs/superpowers/specs/2026-12-23-robot-help-per-view-design.md`). The user: "user is overwhelmed with options and many tabs and
  buttons"; it is for the child, one lit part and a few words at a time, and each stop is something the child does.
- Turned down, do not add: tempo −/+ buttons (again on 2026-10-24), a volume control (the phone's
  buttons set loudness), a visible About or credits entry (2026-11-05: the credits stay behind a long
  press on the logo; they hold the address as a link, since 2026-11-28; the website's tunes page and the file picker are the
  flute's Load drawer since 2026-12-11, `ui/CLAUDE.md`), words in the language list and, on the flute, a record button, a tempo control other than
  the speed knob and the metronome stage it opens in place, and note lengths as a control (lengths
  come only from how long a key is held; the user drew this on 2026-10-24). A clear-all stood in this list until
  2026-12-17, when the user asked for the first screen's two 🗑️ keys ("I want to clear everything - clear on flute lines",
  "I want to remove piano - clear on piano"; each asks first in a drawer, and no key clears the flute alone:
  `ui/flute/CLAUDE.md`, "Clearing"). On 2026-11-17, after a parent
  found the tab packed and could not tell the two levels apart, the user took out Listen to me's levels
  (Practice and Exam: one set of rules, Practice's) and the black keys' scrolling piano rows, and turned down
  any view, badge or switch that only explains a control: when a screen is too much, take things out. The tour (2026-12-23, above)
  is the user's own exception and stays outside the screens: it leaves nothing on them but the robot's ?.
  One such view stands at the user's ask since 2026-12-15: the flute's "👆 Tap to change, hold to pick a part" (since
  2026-12-17; "👆 Hold a note to choose a part" before; at the page's top since the same day, in the knob's row on its side,
  none beside an open piano upright), the one view on a main screen that only explains gestures (spec `2026-12-15-flute-play-a-part-design.md`, "The words"; `ui/flute/CLAUDE.md`,
  "A part of the tune").
- Tap tempo, subdivisions, the beep and bell click sounds, the volume setting, presets (with their
  Room database) and the A4 reference are gone from the code since 2026-11-09, at the user's
  decision: no screen could reach them. Git keeps the old code (the preset sheet is in commit `6a20374`).

## Logging and observability

`core/log/Logger` (Hilt-provided, `AndroidLogger` in production, `FakeLogger` in tests) is the
one way to log. Every line is a dotted event name plus `key=value` fields built by `LogLine`
(two decimals for floating point, `none` for null, quoted text), under one tag per subsystem
(`LogTags`: `FA.Tuner`, `FA.Metronome`, `FA.Playback`, `FA.Flute`, `FA.Notes`, `FA.Fingers`, `FA.Tour`), so lines are greppable and a script
can split them on spaces. Levels: `v` per-frame detail, off unless switched on per tag at
runtime; `d` periodic summaries and state changes, on in debug builds; `i` lifecycle; `w`/`e`
failures with the exception. Guard costly `v` calls with `logger.isVerbose(tag)`. Never log
through `android.util.Log` directly, never log user-identifying data, and keep event names
stable: they are the interface a logcat session is read with.

Each subsystem's events are listed beside its code: `ui/tuner/CLAUDE.md` (`FA.Tuner`),
`audio/metronome/CLAUDE.md` (`FA.Metronome`, `FA.Playback`), `ui/flute/DESIGN.md` (`FA.Flute`),
`ui/notes/DESIGN.md` (`FA.Notes`), `ui/fingers/CLAUDE.md` (`FA.Fingers`) and `ui/tour/CLAUDE.md` (`FA.Tour`). A debug build also
keeps every "Your turn" run on the phone (the audio, a per-frame table and the run's log lines
aligned to it), and since 2026-11-28 every Hold round in a `-hold` folder of its own and since 2026-12-03 every scales
round in a `-scale` one, twenty of each kind, for replay on the laptop: the `sessions` skill.

```sh
adb logcat -s FA.Tuner FA.Metronome FA.Playback FA.Flute FA.Notes FA.Fingers FA.Tour   # everything structured, debug build
adb shell setprop log.tag.FA.Tuner VERBOSE               # per-frame tuner lines (any build)
adb logcat -v time -s FA.Tuner | grep tuner.summary     # one line a second: did frames pass the gate?
```

## Testing conventions

A rule is tested where it lives, in `domain`, as a plain JVM test with no dispatcher and no fake
(`ScoreWriterTest`, `EngraverTest`, `BeatRunTest`, `NotesRoundTest`). Other unit tests use hand-written fakes from
`app/src/test/.../fakes/Fakes.kt` (`FakeLogger` from `app/src/androidTest/.../fakes`, where the emulator's tests see it
too); there is no mocking library. ViewModel tests cover the wiring (the
sound, the waits, the saving, the log lines): they run under `StandardTestDispatcher` with
`Dispatchers.setMain` and drive time with `advanceTimeBy` / `advanceUntilIdle`. The screen tests (`app/src/androidTest`,
run on the JVM and on the emulator, "Commands") cover the `*Content` composables, the
settings store (over a throwaway preferences file so the app's own settings are never touched), the
microphone engine's tap and locale-dependent resources; one that only a device can judge starts
with `needsDevice()` (`ui/common/NeedsDevice.kt`). Unit tests that touch the debug-only session
recorder live in `app/src/testDebug` (shared `app/src/test` is also compiled for the release
variant's unit tests). The `config_summary` string is on no screen: the playback notification shows
it and `LabelsTest` checks it.
