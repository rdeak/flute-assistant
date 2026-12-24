---
paths:
  - "app/src/test/**"
  - "app/src/testDebug/**"
  - "app/src/androidTest/**"
---

# Testing conventions

Moved word for word from the root CLAUDE.md on 2026-12-24, so it loads only when needed.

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
