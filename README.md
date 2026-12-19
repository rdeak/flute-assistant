# Flute Assistant

An Android app for primary-school children learning the flute. It has a digital flute, a
metronome, a chromatic tuner, note reading games and a fingering chart, in English, Croatian, German,
Spanish, Italian and French.

<p align="center">
  <img src="docs/release/play-listing/screenshots/en/1-listen.jpg" width="120" alt="Play your flute. It listens! (Listen to me)">
  <img src="docs/release/play-listing/screenshots/en/2-write.jpg" width="120" alt="Write a tune. Hear it back. (Flute tab)">
  <img src="docs/release/play-listing/screenshots/en/3-tuner.jpg" width="120" alt="Bring the note home (Tuner tab)">
  <img src="docs/release/play-listing/screenshots/en/4-hold.jpg" width="120" alt="Hold it long. Pop the balloon! (Hold game)">
  <img src="docs/release/play-listing/screenshots/en/5-metronome.jpg" width="120" alt="From snail to cheetah (Metronome tab)">
  <img src="docs/release/play-listing/screenshots/en/6-find.jpg" width="120" alt="Find the note on the staff (Find game)">
  <img src="docs/release/play-listing/screenshots/en/7-fingers.jpg" width="120" alt="Every note's fingering (Fingers tab)">
  <img src="docs/release/play-listing/screenshots/en/8-tunes.jpg" width="120" alt="More tunes to play (the tune books: the tune library and MusicXML files)">
</p>

## What it does

| Tab       | What the child does                                                                                                                                                                                                                                                                                                                                                         |
|-----------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Flute     | Holds any of fifteen keys, from middle C up two octaves, to sound a note: the longer the hold, the longer the note. A ♯♭ key makes the next key play its sharp or flat, and a ⌒ key joins two notes into a slur. The tune is written on a five-line staff with the note names under it and plays back at the metronome's speed; with "Listen to me" the phone hears the child's own flute and puts a star under each note played right, or a sign for what to change (held too short or too long, a little high or low, tongued where it should be slurred). Six little books keep six tunes. |
| Metronome | Drags an animal round the tempo ring (snail to cheetah) or taps one to jump to its speed, sets two to six beats in a bar and watches the animal hop on the beats. The click keeps going while the phone is in a pocket or another app is open, with a notification to stop it.                                                                                              |
| Tuner     | Plays a note and sees it float above or below its home ring, with one line saying what to change (roll the flute in a little, gentler air, push the head joint in), until it settles in the ring for "Perfect!". Or picks the note to play, taps it to hear it, sees the fingering on a drawing of the flute and tunes to it; a tap on a tip about the flute opens four picture cards on tuning it. |
| Notes     | Reads a note name, slides a finger to its place on the treble staff and lets go, or in Hear writes a short tune down by ear. Ten notes a round, flames for hits in a row, a star for each note found first time, and at the end a trophy over the notes asked, each filling with its colour as it is learned. The child chooses which notes to practise. |
| Fingers   | Picks a note with seven letter keys and a ♯♭ key and sees it in every octave the flute plays, from middle C up three octaves: the note on the staff, its name, and the flute as the player sees it, with the keys to press filled in. Every key a finger touches on a concert flute is drawn, the trill keys and the B♭ levers included. A tap on a flute opens that note in the tuner. |

The screens show no jargon and almost no numbers: no BPM, hertz or cents (the only figures are the
tempo in the middle of the ring, the time signature on the flute's staff and the small octave on note
names). Tempo is an animal on the ring,
tuning is a bubble floating up or down to its ring, and the game's score is stars, flames and an
animal, even in the round summary.

The app asks for no account and has no network permission, analytics or ads. The microphone is open
only while the tuner tab is on screen or the flute listens after "Listen to me" is pressed, and the
audio is analysed in memory and discarded. Settings and the child's tunes stay on the device. The
[privacy policy](docs/release/privacy-policy.md) says the same in full.

The app's website, [flute-assistant.bertlab.hr](https://flute-assistant.bertlab.hr), is in `site/`
(Astro, in the app's six languages, published to GitHub Pages by `.github/workflows/site.yml`); how it
is built and how to add a language is in `site/README.md`.

## At a glance

|                 |                                                                                                                    |
|-----------------|--------------------------------------------------------------------------------------------------------------------|
| Platform        | Android, minSdk 24, targetSdk 37                                                                                   |
| Language and UI | Kotlin, Jetpack Compose, Material 3                                                                                |
| Architecture    | MVVM with `StateFlow`, Hilt, coroutines and Flow                                                                   |
| Audio           | Own DSP on `AudioTrack` and `AudioRecord`: click synthesis, YIN pitch detection, a sustained-tone synth            |
| Dependencies    | AndroidX, plus Hilt and kotlinx.coroutines. No audio, networking or image libraries                                |
| Size            | About 21,000 lines of app code and 25,000 lines of tests (about 970 rule and view-model tests, about 560 screen tests) |
| Languages       | English, Croatian, German, Spanish, Italian and French, switchable in the app                                      |
| Status          | 2.0.0 is in production on Google Play and a GitHub Release, with the store listing in both languages               |

## Architecture

The code is layered by package under `app/src/main/java/hr/bertlab/fluteassistant/`:

```
domain/    the rules, pure Kotlin with no Android import, a package per feature: how a held key writes
           the tune, how "Your turn" judges playing, the notes game's round, the listening thresholds,
           note math and the flute's fingerings, the Fingers tab's notes and keys, the settings interface
data/      the SharedPreferences settings store
audio/     metronome, tuner and flute-tone engines
playback/  foreground service that keeps the metronome alive off screen
ui/        Compose screens, and one ViewModel per tab that gives the rules the clock, the sound,
           the storage and the log (StateFlow state, intent methods)
di/        the Hilt module binding each interface to its Android implementation
core/      fake-able monotonic clock, logger
```

Each screen is a stateful composable (ViewModel, permissions, lifecycle) wrapped around a stateless
`*Content` composable that takes state and callbacks. The UI tests render the `Content` composables
directly. All ViewModels are Activity-scoped, so state and playback survive tab switches, rotation
and the Activity re-creation that a language switch causes.

## Metronome timing

```
MetronomeConfig -> ClickScheduler -> MetronomeRenderer -> AudioTrackMetronomePlayer
```

`ClickScheduler` produces a sample-accurate click timeline. Positions accumulate as doubles, so
rounding does not drift, and a tempo change moves the click that is already scheduled instead of
restarting the bar. `MetronomeRenderer` mixes the active click voices into PCM blocks, caches the
synthesised samples and runs everything through a soft limiter. The player is a dedicated
`URGENT_AUDIO` thread doing blocking float-PCM writes to a low-latency streaming `AudioTrack`. It
stops on audio-focus loss and when headphones are unplugged.

The scheduler, renderer and synth have no Android dependencies and are tested on the JVM.

Every beat event carries a session id and the time the click will be heard, derived from
`AudioTrack.getTimestamp`. The UI holds the beat flash until that moment, so what the child sees
lines up with what they hear, and it drops events from sessions that have ended. Session end is an
event flow rather than state, because a session can start and fail within a single frame.

The player is an app-wide singleton. `MetronomeService` owns nothing: it shows a media-playback
notification mirroring the player's state, stops itself when playback ends, and returns
`START_NOT_STICKY` so the system never revives a metronome nobody started.

## Tuner

`AudioRecord` (the `UNPROCESSED` source when the device has it, 4096-sample windows advanced by
2048) feeds a pure-Kotlin YIN detector, and the ViewModel decides what the child gets to see:

- The detector searches only one semitone beyond the flute's range, so a voice or mains hum below
  middle C cannot register as a note, and a silence gate sits at about -60 dBFS.
- A reading is published once the last three frames (about 130 ms) agree within 30 cents. The shown
  value is the median of five frames, held for about 0.9 s through silence or an unsteady pitch
  before it clears.
- In target mode the reading is measured against the note the child chose. Within 70 cents of that
  note or its octaves it still counts as that note, so a note played sixty cents flat is that note
  played low and is not renamed as its neighbour.
- "In tune" is 10 cents wide, twice a professional tuner's window, because it is judging a beginner.
  The thresholds live in one place and the gauge draws its zones from them. There is no tolerance
  setting on purpose.

The confidence gate is an open question, and the code says so. Offline analysis against recordings
of a real flute with breath noise added showed that below roughly 9 dB signal-to-noise the detector
still finds the note, while the second of two stacked confidence gates discards the frame and the
screen shows nothing. The gate stays at 0.85 until a capture from a phone confirms it. The KDoc on
`MIN_PROBABILITY` names the log line to read and the change the evidence supports.

## Flute sound

Every note the app plays is the flute of a soundfont, MuseScore General (MIT, credited in `NOTICE` and in the
app's credits), as FluidSynth plays it, with the room FluidSynth's reverb puts it in: the flute a child picked
by ear over the app's earlier voices. The app has no FluidSynth in it. `tools/FluteSamples.java` runs
FluidSynth once on the laptop for thirteen notes, enough that every note of the flute is at most a semitone
from a file made from the soundfont's own recording of it (nine recordings: one file each, two for one that
serves four notes, four for the top one, which serves an octave), and cuts each into a start, a loop to hold
and the room's tail, in `app/src/main/assets/flute`; a note plays from the file that names it. The pitch is measured with the tuner's own detector
and corrected as the note plays, so the tuner reads every note at 0 cents.

`FluteSamples` reads the files and `SustainedToneSynth` plays them. A note goes round its loop for as long
as a key is held. Let go, it ends down the soundfont's own release while its room comes in and rings on for
a second and more, under the next notes too (four rooms at the most). A key pressed over a held key dips the
old note quickly, and a joined note crosses over in 30 ms with no new start. Where the app must be quiet at
once (the microphone is about to listen, the tab is left) everything fades in 120 ms. The tuner's note and
the notes game's notes are the same flute, played the same way, but steady: the flute's own held note wavers,
as its flutist played it, and a note a child tunes to must not, so the tool also writes each file's note with
every overtone at its exact pitch and its level moving only gently, the whole note by 1 dB (`<midi>-steady.wav`;
held quite still, a low note sounded like a boat's horn). A press, a release or a takeover never
clicks. `ToneStream` writes from an `URGENT_AUDIO` thread like the metronome, silence while nothing sounds
and every block in full.

On close, the thread hushes what sounds and plays out the buffer before it gives the track back. A new
`open()` meanwhile starts its own track, so after a rotation the first key press does not wait for the old
one. The render loop is plain Kotlin, and the stream takes its output as an interface, so the close path
and the stream that closes itself when idle are unit-tested. `FluidSynthGoldenTest` holds the app's playing
of every note to figures taken from FluidSynth's own.

## Testing

- Unit tests use hand-written fakes (`FakeMetronomePlayer`, `FakeTunerEngine`, `FakeSettingsStore`,
  `FakeClock`, `FakeFluteTonePlayer` and others) and no mocking library.
- The rules are tested where they live, in `domain`, as plain JVM tests with no dispatcher.
- ViewModel tests run under `StandardTestDispatcher` and drive time with `advanceTimeBy`.
- Screen tests render each `Content` composable with the locale pinned, and a resource test
  checks that labels and note names follow the locale. They run two ways: on the JVM under
  Robolectric with the unit tests (seconds), and on the emulator as instrumented tests, which is
  where the few that read the screen's pixels run.
- Audio output cannot be judged in CI. The emulator runs with `-no-audio` because with host audio on
  it crashed about 30 s after the metronome started, so sound is checked on a phone.

## Observability

`core/log/Logger` is the only way to log. Each line is a dotted event name plus `key=value` fields,
under one tag per subsystem (`FA.Tuner`, `FA.Metronome`, `FA.Playback`, `FA.Flute`, `FA.Notes`,
`FA.Fingers`), so lines can be
grepped and split on spaces. Event names are treated as an interface and kept stable. Per-frame
detail is off unless switched on per tag at runtime, in any build. The tuner writes one
`tuner.summary` line about every second with counts per frame decision, probability against the gate
and the input level, which is enough to tell from one logcat capture whether frames are being
rejected as silent, unclear or low-confidence.

```sh
adb logcat -v time -s FA.Tuner | grep tuner.summary
adb shell setprop log.tag.FA.Tuner VERBOSE
```

## Localisation

`AppCompatDelegate.setApplicationLocales` provides per-app language back to minSdk 24, with the
platform storing the choice on Android 13 and later. `localeFilters` strips every library locale
except the app's six languages. Domain enums stay language-free, and `ui/common/Labels.kt` maps them to
string resources. Note naming follows the locale: scientific notation (C4) in English, the
music-school convention (c1) with H and B in Croatian and German, and fixed do with Franco-Belgian
octaves (Do3 for middle C) in Spanish, Italian and French.

## Build and release

- Android Gradle Plugin 9 (the version is in `gradle/libs.versions.toml`) with its built-in Kotlin. The root build raises AGP's bundled Kotlin
  to the version in the catalog, and the Compose compiler plugin shares that version. Gradle 9.8.2
  is pinned by checksum and the configuration cache is on.
- Release builds use whole-app R8. A package-scoped optimisation was tried first and crashed at
  startup inside `androidx.startup`.
- Signing credentials come from environment variables or a gitignored `keystore.properties`. With
  neither, the release build is produced unsigned so the project compiles anywhere. The keystore
  backup procedure is in [`docs/release/`](docs/release/README.md).
- GitHub Actions (`.github/workflows/release.yml`) runs the unit tests and release lint on every push
  to `main`, builds a signed bundle and APK, and checks that both carry the upload certificate. When
  `fluteAssistant.versionName` in `gradle.properties` has no `v<name>` tag yet, the run is a
  release: the bundle goes to the Play internal testing track through Workload Identity Federation
  (no key file), then the commit is tagged and a GitHub Release gets the bundle, the APK and the R8
  mapping file. `tools/release.sh` derives the version code from the name (major * 10000 + minor *
  100 + patch). Build, Play upload and release are separate jobs, so "Re-run failed jobs" repeats
  only what failed.
- Launcher icons and store graphics are generated from source (`tools/IconGen.java`), and the store
  screenshots, one per tab in each language, come from `tools/play-screenshots.sh` driving an
  emulator.

```sh
./gradlew assembleDebug
./gradlew testDebugUnitTest
./gradlew :app:connectedDebugAndroidTest      # emulator or device attached
./gradlew testDebugUnitTest lintRelease bundleRelease
```

## How features are built

Each feature has a design spec and an implementation plan, written before the code and revised as
decisions changed, including the layouts that were tried and rejected. They are kept outside the
repository. Features are written and implemented with an AI coding agent. [`CLAUDE.md`](CLAUDE.md) holds the working rules for that agent and the most detailed
description of the internals, kept in step with the code.

## Known limits

- Instrumented tests do not run in CI. They are run by hand on an emulator or a phone.
- Moving a build from internal testing to a closed test or production is done by hand in Play
  Console.
- Sound quality and the -60 dBFS silence gate can only be confirmed on a phone, and the tuner's
  confidence gate is waiting for such a capture.

## Licence

Flute Assistant is free software under the [GNU General Public License, version 3 or later](LICENSE),
with the additional terms in [NOTICE](NOTICE). Anyone who distributes a modified version must share
its source under the same licence, keep the credit and the link to this repository, and mark it as
changed. The Nunito font stays under the [SIL Open Font License](docs/licenses/Nunito-OFL.txt), and so do the
staves' music symbols, cut from Steinberg's Bravura and renamed
([licence](docs/licenses/Bravura-OFL.txt), `tools/cut-music-font.py`).
Changes are welcome back here: see [CONTRIBUTING](CONTRIBUTING.md).
