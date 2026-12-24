---
paths:
  - "app/src/main/java/hr/bertlab/fluteassistant/core/log/**"
  - "app/src/main/java/hr/bertlab/fluteassistant/**/*ViewModel.kt"
  - "app/src/main/java/hr/bertlab/fluteassistant/audio/**"
  - "app/src/main/java/hr/bertlab/fluteassistant/data/**"
  - "app/src/main/java/hr/bertlab/fluteassistant/playback/**"
  - "app/src/debug/**"
  - "app/src/androidTest/java/hr/bertlab/fluteassistant/fakes/**"
---

# Logging and observability

Moved word for word from the root CLAUDE.md on 2026-12-24, so it loads only when needed.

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
