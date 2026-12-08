# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this is

Flute Assistant: a single-module Android app (metronome, chromatic tuner, a note reading
game with two listening games beside it, Hold (a long note) and Scales (a scale from memory), a digital flute and a fingering chart) for primary-school children learning the flute. Package and applicationId are `hr.bertlab.fluteassistant`; the
project folder keeps the old name FluteTempo. Shipped languages: English (default resources) and
Croatian (`values-hr`).

## Git rules

Do not commit, push, or create git worktrees in this repository. Leave changes in the working
tree for the user to review and commit. A recorded session is a child's playing: never commit one
(the repository is public).

## Licence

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
  sevenths too, which `domain/notes/ScaleItem` lists beside the keys).
- `audio/`, `data/` and `playback/` implement the interfaces the rules and the screens use (`data/musicxml` the file,
  a book's and, since stage 2 of 2026-11-26, one opened with the app from elsewhere, checked by
  `domain/flute/OpenedFile` and waiting in the `TuneInbox` for the flute's shelf; spec
  `docs/superpowers/specs/2026-11-26-musicxml-tunes-in-design.md`; `data/books` the books on the phone); the logger and the session recorder differ by build type (`SessionModule`).
- `ui/` shows it: one ViewModel per tab, which gives the rules the clock, the sound, the storage
  and the log and holds no rule of its own, and stateless `*Content` composables that take the
  state and the callbacks.

A tab does not import another tab's `ui` package and is never handed another tab's ViewModel; what
two tabs share has one owner below them. The one import that stands is the flute showing the
metronome's own stage (a composable and its state) as its speed panel.

Each folder's CLAUDE.md loads when you work there and holds what must not be broken; a short one in
`audio/` or `domain/` points to its tab's. For `ui/`, `ui/flute/` and
`ui/notes/` the long text (how it works, the reasons, who decided what) is `DESIGN.md` beside the
CLAUDE.md, and the songbook's is `ui/flute/SONGBOOK.md`: these are not loaded by themselves, so
read the part the CLAUDE.md names before you change that part.

### Strings

Every user-visible string is a resource in both `values/strings.xml` and
`values-hr/strings.xml`. Domain enums stay language-free; `ui/common/Labels.kt` maps them to
string resources and builds note names from the `note_names_natural`/`_sharp`/`_flat` arrays, a name a letter (Croatian
uses the German H / B convention). One spelling for what the app makes since 2026-11-16 (`domain/tuner/NoteSpelling`: its keys, the
tuner, the games, the Fingers tab): C♯ E♭ F♯ G♯ B♭ (cis es fis gis b), a sharp on the letter below and a flat on the
letter above, in that letter's colour. A written note from a file keeps its own spelling (since 2026-12-02, the user's
yes to rewording this rule; spec `docs/superpowers/specs/2026-12-02-file-spelling-reading-design.md`): D♯ is "D♯" /
"dis" in D's colour, named from the same arrays (`Labels.kt`'s `Pitch` functions; a sound is named through them too, as its one spelling writes it). Croatian copy addresses the child in the informal singular.

### Kid-friendly UI constraint

The UI was deliberately reduced (spec: `docs/superpowers/specs/2026-10-22-kid-friendly-ui-design.md`,
follow-up: `docs/superpowers/specs/2026-10-22-metronome-controls-and-language-design.md`) and on
2026-10-24 redrawn from the user's Claude Design canvas. What each tab shows, and why, is in that
tab's CLAUDE.md; these rules hold on all of them:

- Do not reintroduce numbers or jargon (BPM, Hz, cents, Italian markings) or extra controls on the
  main screens; an "advanced mode" is the intended home for those features.
- Two numbers are meant to be there, keep them: the metronome's tempo figure (also in the flute's
  speed panel) and the time signature's figures on the flute's staff, the one number the user asked
  for on a main screen. The notes game's summary and Your turn show no number, and Your turn has no
  summary, but for the ended run's one line when a third of its notes were missed, late or early ("🐢 Try a
  slower speed", "➡️ Often late. Try a slower speed", "⬅️ Often early. Wait for the tick"; since 2026-11-27,
  when the beat began to lead Your turn, `ui/flute/CLAUDE.md`; it took the place of the line about speed,
  "🐢 Slower than the 🐇", of 2026-11-14).
- The user rejected a wider layout (−/+ beside the ring, a ten-button signature scroller, flags in
  the content area) as too packed: keep the screens this sparse. The one agreed exception is the
  sideways layout (a phone on its side, 2026-11-05; spec
  `docs/superpowers/specs/2026-11-05-landscape-design.md`, `ui/DESIGN.md`): its width goes to size and
  air, not to more things, and the turned-down list below holds there too. A tablet's room goes the
  same way (2026-11-06, `ui/DESIGN.md`, "Tablets"): the tab grows, and nothing is added.
- Added at the user's request, each told in full, with what must not change, in its file: the day/night switch
  (`ui/DESIGN.md`), the tuner's picture cards (`ui/tuner/CLAUDE.md`), the flute's ⌒ and ♯♭ keys, its octave pills
  and choosing a step to change (`ui/flute/CLAUDE.md`: never hide the octave figure, work the octave out for the
  child or move the notes over rows; both were withdrawn), the bell in the flute's speed panel that turns Listen to me's
  tick on and off (2026-11-27, `ui/flute/CLAUDE.md`: no word on it, no other setting, no volume of its own), the stepping stones of
  Listen to me's count-in (2026-11-28, `ui/flute/CLAUDE.md`: a stone a tick before the tune, a breath's face on the last
  one, no number, and nothing that says "play" before beat one), the
  Fingers tab (`ui/fingers/CLAUDE.md`), the notes tab's grid of games (the user's idea of 2026-12-03,
  `ui/notes/CLAUDE.md`: the tab opens on it every time, a tile a small picture of its game and its word; a game shows no
  pills, only a round ⬅️ and the phone's Back to return, and no game is remembered), and Hold, the notes tab's third game
  (2026-11-28, `ui/notes/CLAUDE.md`: a balloon that grows while the child holds one note on her flute for a full bar at 60
  and then pops, her own idea at her first test; it listens, only while its balloon is on screen, and its tile opens it
  with a fresh round like every other; a dropped balloon never pops, and loudness is never judged), and the scales
  game, the notes tab's fourth (2026-12-03, `ui/notes/CLAUDE.md`: the user's picks of 2026-12-03, in
  conversation and from true-size mockups: she plays a scale or an arpeggio from memory and the game waits for each note, the staff
  runs, the chosen things' letters stand on Pick's beads; it listens, only while its staff is on
  screen, and judges nothing but which note: no timing, no tick, no sound and no number, and a range is words). Since 2026-12-04
  (the user's "ok" on the drawing, in place of "keys, then three choices"; `ui/notes/CLAUDE.md`) it asks chromatic scales and sevenths
  too, Pick is four pictures and then a page of stickers, and how far is set on the scale's name, with no figure; the user turned down a
  "More" chip ("looks very packed"), and a fifth tile on the grid was dropped in the design the user approved. Since 2026-12-08
  (the user: "game itself has very small notes lines, I think it should be bigger, and it should show everyhting that has been
  selected", then "A, let's make this bigger also"; `ui/notes/CLAUDE.md`) the staff and the dots are larger and Pick shows every
  chosen thing: upright a tray under the name button that never ends in "…", on a phone's side the button in the column's corner, which
  ends in "…" only on the summary of a short phone with a very long list.
- Turned down, do not add: tempo −/+ buttons (again on 2026-10-24), a volume control (the phone's
  buttons set loudness), a visible About or credits entry (2026-11-05: the credits stay behind a long
  press on the logo; since stage 2 they hold the app's ways to the web, a button to the website's tunes page and, since
  2026-11-28, the address as a link, `ui/CLAUDE.md`), words in the language list and, on the flute, a record button, a clear-all, a tempo control other than
  the speed knob and the metronome stage it opens in place, and note lengths as a control (lengths
  come only from how long a key is held; the user drew this on 2026-10-24). On 2026-11-17, after a parent
  found the tab packed and could not tell the two levels apart, the user took out Listen to me's levels
  (Practice and Exam: one set of rules, Practice's) and the black keys' scrolling piano rows, and turned down
  any view, badge or switch that only explains a control: when a screen is too much, take things out.
- Tap tempo, subdivisions, the beep and bell click sounds, the volume setting, presets (with their
  Room database) and the A4 reference are gone from the code since 2026-11-09, at the user's
  decision: no screen could reach them. Git keeps the old code (the preset sheet is in commit `6a20374`).

## Logging and observability

`core/log/Logger` (Hilt-provided, `AndroidLogger` in production, `FakeLogger` in tests) is the
one way to log. Every line is a dotted event name plus `key=value` fields built by `LogLine`
(two decimals for floating point, `none` for null, quoted text), under one tag per subsystem
(`LogTags`: `FA.Tuner`, `FA.Metronome`, `FA.Playback`, `FA.Flute`, `FA.Notes`, `FA.Fingers`), so lines are greppable and a script
can split them on spaces. Levels: `v` per-frame detail, off unless switched on per tag at
runtime; `d` periodic summaries and state changes, on in debug builds; `i` lifecycle; `w`/`e`
failures with the exception. Guard costly `v` calls with `logger.isVerbose(tag)`. Never log
through `android.util.Log` directly, never log user-identifying data, and keep event names
stable: they are the interface a logcat session is read with.

Each subsystem's events are listed beside its code: `ui/tuner/CLAUDE.md` (`FA.Tuner`),
`audio/metronome/CLAUDE.md` (`FA.Metronome`, `FA.Playback`), `ui/flute/DESIGN.md` (`FA.Flute`),
`ui/notes/DESIGN.md` (`FA.Notes`) and `ui/fingers/CLAUDE.md` (`FA.Fingers`). A debug build also
keeps every "Your turn" run on the phone (the audio, a per-frame table and the run's log lines
aligned to it), and since 2026-11-28 every Hold round in a `-hold` folder of its own and since 2026-12-03 every scales
round in a `-scale` one, twenty of each kind, for replay on the laptop: the `sessions` skill.

```sh
adb logcat -s FA.Tuner FA.Metronome FA.Playback FA.Flute FA.Notes FA.Fingers   # everything structured, debug build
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
