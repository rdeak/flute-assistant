# Metronome audio path

Loaded when working in this folder; moved here from the root CLAUDE.md on 2026-11-02 so it is read only when needed.

`MetronomeConfig` -> `ClickScheduler` (sample-accurate click timeline; positions accumulate as
doubles so there is no drift, and `retime` moves the already-scheduled click when only the tempo
changes) -> `MetronomeRenderer` (mixes active click "voices" into PCM blocks from the two samples
`ClickSynth` makes, a woodblock and its accent for the bar's first beat, at the fixed `OUTPUT_GAIN`,
and passes everything through `SoftLimiter`, `audio/SoftLimiter.kt`, the flute's voice's too since 2026-11-30) ->
`AudioTrackMetronomePlayer` (a dedicated URGENT_AUDIO thread doing blocking float-PCM writes to a
low-latency streaming `AudioTrack`, which it opens through `audio/OutputTracks.kt`'s `LowLatencyStream`, as the
flute's tone player does; stops on audio-focus loss and ACTION_AUDIO_BECOMING_NOISY).
Scheduler, renderer, synth and the thread's loop (`renderWhile` in `MetronomeRenderLoop.kt`) have no
Android dependencies and are unit-tested on the JVM.

Every rendered block reaches the track in full (since 2026-11-23): `renderWhile` writes through
`writeFully` (`audio/WriteFully.kt`, shared with the flute's tone), which finishes a short write and
waits through an empty one while the route is rebuilt. The renderer counts the frames it has rendered
and a click's audible time is that count against the track's own, so a block rendered and not written
loses its clicks and leaves every later beat flash late by its length. That is what the loop did
before on an empty write, a block for every millisecond of the wait. `metronome.track_closed` counts
the writes the track took less than all of as `shortWrites`, so a logcat session tells whether a
phone does this at all.
There is one click on every beat and one sound: subdivisions, the beep and bell sounds and the
volume setting went on 2026-11-09 (root CLAUDE.md), and `metronome.start` lost their three fields.

The player is an app-wide singleton that outlives any screen. Its contract (`MetronomePlayer`):
`start()` returns a session id (or `NO_SESSION` when focus is refused); every `BeatEvent` carries
that id plus `audibleAtNanos` derived from `AudioTrack.getTimestamp`, so the UI delays the beat
flash until the click is actually heard and ignores events from stale sessions; `playback` is a
StateFlow that a newly created ViewModel or the service adopts; `sessionEnded` is an event flow
rather than state because a session can start and fail within the same frame.

Since 2026-11-27 a session has an owner, `MetronomePlayer.Owner`: `METRONOME`, the metronome tab's, or `RUN`, a run of
the flute's Listen to me on the beat, whose tick it is (`ui/flute/CLAUDE.md`), and since 2026-11-28 the count-in of
the flute's Play, a `RUN` session of which only the first `sounding` clicks are heard. What must not be broken:

- `start(config, owner, audible)`: the tab's start while the tab's session ticks applies the settings and keeps that
  session, as before; any other start ends the running session first (`metronome.stop`, and `sessionEnded` says so)
  and starts from beat one. So a run's tick is its own from its count-in's first click, and a metronome that was
  ticking does not come back after it.
- `PlaybackState.owner` says whose a session is. `MetronomeViewModel` does not adopt a `RUN` session and flashes for no
  session it did not start; the service shows none for it (`MetronomeService`'s `shownConfig()`, `MetronomeServiceTest`),
  so one taking over the tab's ends the notification. A run's tick never lights the tab or raises the notification.
- `holds` (since 2026-12-10, plan Task 11): a run's tick waits at its tune's fermatas. Each `ClickHold` is a place in
  clicks from the session's first (the count-in's included) and a length in ms; `ClickScheduler` makes the click after
  each place wait for it, so the tick is silent through the hold and comes back on the bar's own beat, every click
  numbered and accented as without it (`ClickSchedulerHoldsTest`). A tempo change (`retime`) keeps a hold that is due.
  With none, every click is where it was, to the frame. Only Your turn gives them (`FluteViewModel.beginBeatRun`, from
  the same `Timetable` the run judges by); Play's count-in gives none, as Play holds by itself.
- `audible` false (the flute's bell off): `MetronomeRenderer(sampleRate, audible = false)` schedules and reports its
  clicks as any other session (the same `ClickEvent`s, so the same `audibleAtNanos`) and writes silence
  (`MetronomeRendererTest`). The tab's own playback is always heard. A silent session still asks for the audio focus
  and listens for the output becoming noisy, so a refused focus refuses it (`NO_SESSION`) and a call or headphones
  pulled out end it, as any other: Listen to me has no run without its tick, with the bell off too.

Log events (tag `FA.Metronome`, `FA.Playback`): Metronome: `metronome.start` (session, bpm, signature, and since
2026-11-27 owner, METRONOME or RUN, and audible, true or false; since 2026-12-10 `holds`, how many, only when the tick
waits at any) / `stop` / `ended` / `focus_lost` / `noisy` /
`track_open` (session, rate, block, buffer and, since 2026-12-02, capacity frames) / `track_closed` (underruns,
shortWrites, and since then the buffer frames it ended with) / `error`; playback: `playback.error`.

Since 2026-12-02 the track's buffer is not all in use (`audio/BufferTuner`, `LowLatencyStream.write`, which the loop
writes through): three blocks at first, a block more whenever the track ran dry, up to the whole, and what one stream
grew to the next starts with. A blocking write keeps the buffer full, so a tempo change, a start and a stop were heard
the whole buffer late, 160 ms on the phone the app is tested on, and are heard 64 ms late with three blocks. The
clicks' own times do not move: they are counted in frames and their `audibleAtNanos` comes from the track's timestamp;
only the guess before the first timestamp (half the buffer in use) is shorter. On that phone, the same day: no
underrun in 50 s of a rig's ticking nor in 47 s of the app's own (`metronome.track_closed underruns=0 shortWrites=0
bufferFrames=3072`), and the keys' sound 93 ms sooner; `ui/flute/DESIGN.md` has the measure and the way back.
