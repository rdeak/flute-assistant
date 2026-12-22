---
name: sessions
description: Use when a child's "Your turn" run, Hold round or scales round on a debug phone did not do what was expected, when pulling, replaying, sweeping or pinning a recorded session (tools/pull-sessions.sh, SessionReplayTest, BeatReplay, TickTargetTest, HoldReplay, HoldReplayTest, ScaleReplay, ScaleReplayTest, StrayWindowSweepTest, session-report.py), or when changing the debug session recorder.
---

# "Your turn" sessions (debug builds only)

Since 2026-11-05 (spec `docs/superpowers/specs/2026-11-05-flute-listen-session-recorder-design.md`,
asked for after the first child test: when a child plays and the phone does not do what was
expected, the session must be inspectable afterwards with everything in it), the build installed
from Android Studio records every Your turn run, automatically and with nothing on the screen,
into `Android/data/hr.bertlab.fluteassistant/files/sessions/<yyyy-MM-dd_HH-mm-ss>/` on the phone,
the newest `FileSessionRecorder.KEEP` (20) kept (what follows is the old run's session, `ListenRun`'s, recorded until
2026-11-27: that run, its recorder's start and frame table and its replay were removed in Task 12 of 2026-11-27, and its
folders in `sessions/` are sound and history now; a run on the beat, every run since 2026-11-27, writes its own kind
into the same three files: "A beat session" below):
`audio.wav` (the samples the engine analyzed,
mono 32-bit float at the microphone's rate, from the first hop after it opened, so hop `k` of the
file is the newest hop of frame `k`), `frames.csv` (one row per frame the view model processed:
frame, ms, f, p, level, minLevel, decision, sounding, onset `fresh`/`step`, verdict, the step
waited on before the judgment and its note, heardNow, advice, repeatHeld, finishing, hearing,
the tracker's floor, the walk (`walk,halfBeat,phase`, since 2026-11-11; `walk,sixteenth,phase`, in sixteenths, since 2026-11-25) and the arrow of a note
walked off its pitch (`pitch`: HIGH, LOW or empty, since 2026-11-14) and a mark already given that changed on the
frame (`changed`: `<index>:<MARK>` or empty, since 2026-11-16: ✋ held too long); what the
phone actually did) and `session.log` (the app's log format:
`session.start` with the app, device and the floor the tracker still held from the run before (sessions of
2026-11-16 also name the child's level, `listenLevel=practice|exam`, read and ignored since the levels went on
2026-11-17), `session.rules` with every threshold in force (the tracker's constants and the run's, `ListenRun.Rules`;
a `wholeNote` on a line of 2026-11-16 is read and ignored), `session.pulse` (with `start=` since stage 2 of
2026-11-26 when the tune has a pickup: how far into a bar it starts, in sixteenths, so a replay counts its clicks from
the bar as the run did; a session with no `start=` starts at the bar's one, as every one recorded before; since
2026-12-10 `holds=`, how many fermatas the run's tick waited at, only when it did: `BeatSession` then waits through the
tune's holds as the run did, and a session without it replays on written time, as the test build of 2026-12-09 ran; since
2026-12-16 a run over a chosen part writes a `session.part from= to=` line right after it, "A beat session" below), one
`session.tune` per item (a line item since 2026-11-26: `note=` with `sixteenths=` and `joined=true` for a slur, `rest=`
in sixteenths, or `breath=true`, a tie one item; since 2026-12-09 `staccato=true` on a note and `fermata=true` on a note
or a rest, each only when set, the two marks the run judges by, which `Session.tuneItem` reads back; one per press before, the length by its hold's name, `length=QUARTER`
and `rest=QUARTER`, which `Session` still reads), `session.audio` when the microphone opened, then every log line the app
wrote while the run was open stamped `frame=<rows written before it> tag=<its tag> level=<d|i|w|e>`,
so a line logged while frame 25 is processed says `frame=24`, and `session.end` with the marks; `flute.listen_stop` is
logged before the run ends so it is in, `mic.close` comes after and is not). The audio may run a
few hops past the last row (frames the phone never processed: a Stop with frames still buffered,
or the run ending by `FINISH_FRAMES`); the replay says how many. Privacy: the audio is a child's
playing; it is written only by the debug build, only into that folder, the app's own on the phone's
shared storage (gone with the app, excluded from Auto Backup and device transfer by `src/debug/res/xml`,
closed to other apps from Android 11 on; on Android 7 to 10 an app given the storage permission can
read it), leaves the phone only
over the cable, and never goes into git (the repository is public): `/sessions/` and the pinned
folder are ignored.

How it is wired: `AudioRecordTunerEngine` has an `AudioTap` (`opened`, `samples` per hop on its IO
thread, never for a hop read after the collector canceled, since a run restarted within one hop
would otherwise begin with the last hop of the run before, `closed`; `AudioRecordTunerEngineTest`
checks that on the emulator's microphone) and `FluteViewModel` a `ListenRecorder` (`start(BeatRun.Setup)` before
`flute.listen` and the microphone, `click` for every click told to the run, `frame(BeatFrame)` per frame, `timing` after
the count-in and again whenever it changes, `end` with the marks; the old run's `start` and `ListenFrame` went in Task
12; since the final review of 2026-11-27 the session opens
before the run's tick, so the tick's `metronome.start` is in it, and a refused tick closes it empty, with its
`flute.listen_refused` line and no marks); `src/debug`
implements both, plus the `RecordingLogger`'s `LogSink`, in one
`FileSessionRecorder` bound by `di/SessionModule` (`src/release` binds the plain logger and the
no-ops, and compiles none of the recorder); the recorder logs through the plain `AndroidLogger`,
never the recording one. `NoteOnsetTracker` takes its thresholds as `Rules` (defaults are the
constants) and a seeded floor, for the replay. Unit tests that touch the recorder live in
`src/testDebug`.

On the laptop (every command from the repository root; the replay is a test only because that
is what runs the app's classes on the JVM):

```sh
tools/pull-sessions.sh                                   # the phone's sessions into ./sessions (gitignored)
./gradlew :app:testDebugUnitTest --tests '*SessionReplayTest*' -Psession=sessions/<folder>
                                                         # a beat session: writes <folder>/replay.txt ("A beat session" below)
./gradlew :app:testDebugUnitTest --tests '*SessionReplayTest*' -Psession=sessions/<folder> -Psweep=onTimeBeats=0.2,0.25,0.3
                                                         # also <folder>/sweep.txt: what each value of a BeatRun rule would have heard
python3 tools/session-report.py sessions/<folder>        # <folder>/report.html: the run on a timeline, hover for a frame's row
```

Until Task 12 of 2026-11-27 `SessionReplayTest` also replayed the old run's sessions (`Replay`: the real detector,
tracker and `ListenRun` over `audio.wav` under the rules the session was recorded with, a table of the rules younger
than a recording, `Replay.BEFORE`, the diff against `frames.csv` with its walk, arrow and changed mark, and sweeps of the
tracker's and `ListenRun.Rules`' rules with `:`), and `RecordedSessionsTest` replayed old sessions pinned under
`app/src/testDebug/resources/sessions/` against their `pin marks=` line; all of it went with the old run. Given an old
session now, `SessionReplayTest` fails with a message saying so. What still reads the old recordings: `TickTargetTest`
(their sound and tune, `Session.load`, below) and `tools/session-report.py`, which draws them as before. The tracker's
own rules (`stopDrop`, `minLevel` and the rest) are no longer swept from a session: `BeatReplay.sweep` takes
`BeatRun.Rules` only. A frame's decision can be `FAINT` since 2026-11-10: a clear pitch under the loudness floor
(`ui/flute/DESIGN.md`, "The room is not judged").

`ListenPath` (test source set) frames the audio as the engine does (`frames`, and `framesWithClicks` with the click
found in each hop) and feeds it to `BeatRun` (`runBeat`), the same class the app's view model feeds the microphone to,
so the synthetic `BeatPathTest` and `SixteenthsHearingTest`, the replay and the phone judge a run by one set of rules.

## A beat session (since 2026-11-27)

Since 2026-11-27 "Your turn" runs on the beat (`BeatRun`, `ui/flute/CLAUDE.md`; `ui/flute/DESIGN.md`, "Your turn on
the beat"), and its session is of its own kind, in the same folder and the same three files:

- `session.log`: `session.start` ends with `run=beat`, `tick=<true|false>` (the bell: whether the run's tick
  sounded) and, since 2026-12-02, `tickLag=<ms|none>` (what the run was told of how late the phone hears its tick, an
  earlier run's measure; a session with none starts from nothing, as every one recorded before);
  `session.rules` holds the tracker's rules and then `BeatRun.Rules`'s (`onTimeBeats`, `onTimeMinMs`,
  `lengthSlack`, `maxNeedMs`, `longSlack`, `tuneCents`, `tuneFrames`, `highCents`, `slurStopDrop`, `fadeRatio`,
  `lineBeats`, `silentBars`, `oftenShare`, `oftenMin`, `finishFrames`, `neighbourBeats`, `repeatHeldBeats`,
  `onsetLagMs`, and since 2026-12-02 `tickLagClicks` and `fineLock`); `session.pulse` has `bpm`, `time`, `countIn` (the count-in's clicks) and `start=` (a pickup's place
  in sixteenths) only when not zero; `session.part from=<step> to=<step>` after it, only with a chosen part (below);
  `session.tune` as for the old run; `session.audio`; then
  `session.click click=<n> clock=<ms|none> frame=<rows written before it>` for every click told to the run, in order
  with the frames (`clock` is where the clocks put it on the run's timeline, `none` when they could not: the hop had no
  time, it came before the first frame, or the sound went to Bluetooth with the tick on); `session.timing
  source=sound|clock|none lag=<ms|none>` (`lag`, since 2026-12-02: how long after the clocks' time the count-in heard
  the tick) on the first frame after the count-in, and again whenever the source changes (since the
  final review: the clocks may first give a time later); the app's log lines as for the old run (`flute.given`,
  `flute.timing`, `flute.listen_done` and the rest); `session.end` with the marks.
- A run over a chosen part (since 2026-12-16, Listen to me with a part; `ui/flute/CLAUDE.md`, "A part of the tune") writes
  one more line, `session.part from=<step> to=<step>`, the part's first and last step as indexes into the `session.tune`
  lines, right after `session.pulse`, and only with a part: a whole tune's session has none and is written as before.
  `session.tune` still holds the child's whole line. In `session.pulse`, `start=` stays the tune's own pickup, as
  `tools/session-report.py` reads it ("N sixteenths into the bar"), though the run's timetable starts at the part's place
  in its bar: the recorder works the tune's start back out (`Timetable.tuneStartOf`). `holds=` counts the part's own holds,
  so it is absent when the part has no fermata of its own, even if the line has some outside it. The replay,
  `BeatSession.load`, builds the timetable with `Timetable.ofPart` over the whole line, its holds and the tune's start
  when `session.part` is there, and sets `BeatRun.Setup.part`, so the marks are the part's alone; a session with no `session.part` line takes the old path and
  replays as before, to the bit (`BeatReplayTest`). The report lists the new line under "Events".
- `frames.csv`: `frame,ms,f,p,level,minLevel,click,decision,sounding,onset,slot,heardNow,advice,hearing,floor,given`
  (`FileSessionRecorder.BEAT_HEADER`): `click` where the metronome's click begins in the hop (ms, empty for none,
  `PitchFrame.clickAtMs`), `slot` the step whose time the frame ends in, `given` the marks given or changed on the
  frame, `<index>:<MARK>` joined by `;`.
- Beat sessions recorded on 2026-11-27 before the final review's fixes (the four of 15:55 to 15:58 among them) have an
  `underClick` column after `slot` and `clickSpanMs` in `session.rules`, and no `onsetLagMs`: `BeatSession` reads the
  columns by name and past the one it no longer knows, and a rule it does not know is read and ignored, so they load.
  Their replay is today's run (the clocks first, no click rules, `onsetLagMs` at today's 25: there is no `Replay.BEFORE`
  for beat sessions): the rows of all four differ from the phone's, and the marks of three (the fourth, a beat late,
  is late as on the phone); the build's ledger (`final-replays.txt`) has the four under the fixed rules.
- Sessions recorded before the review of 2026-12-02 were heard by the detector and the click finder of their day, and
  a replay is today's: the click finder's rise went from 2.5 to six times that day (`audio/tuner/CLAUDE.md`), so the
  `click` cell differs on many rows of every one of them (the phone's table holds its chance finds, some six a second),
  and the detector's step 4 changed (`ui/tuner/CLAUDE.md`), a row or two in six of the 40 runs. `diff:` is no check
  of such a session; its marks are: none of the 40 runs' and no balloon of the 35 Hold rounds changed. A session
  recorded by a build from that day on replays to `diff: none` again.
- Since 2026-12-02 a replay also listens to the finer frames (it frames them from the audio as the engine does) and
  measures where the tick is heard, as today's run does: of the 42 beat runs recorded before, 4 of 492 marks differ
  for the first (each a nothing heard that is a credit now) and, for the second, the runs whose count-in holds three
  clicks alike (four of the 14 with the tick on) stand some 69 ms later. `-Psweep=fineLock=0,5` and
  `-Psweep=tickLagClicks=0,3` show a run with and without each.
- A session says which microphone source it was heard through: `session.audio source=`, `MIC` on the tested phone.
  `VOICE_RECOGNITION` was tried there on 2026-12-02 and not taken (`ui/tuner/DESIGN.md`, "The microphone's source": the
  same sound 6 to 11 dB quieter). Should a source ever change, the two are not one loudness: do not sweep a level rule
  over sessions of both.

`SessionReplayTest` (the same command) replays a folder whose start line says `run=beat` (`BeatSession.isBeat`) with
`BeatSession.load` and `BeatReplay`: the audio framed as the engine frames it, the clicks found in the sound again
(`ListenPath.framesWithClicks`, through `ClickFinder`), each recorded click told to the run before the row its
`frame=` names, under the rules the session names (each set on today's defaults, and `tickHeard` from `tick=`), up to
the phone's last row. `replay.txt` says `session: <folder> run=beat bpm= time= rows= clicks= tick=`, then `diff: none`
or `diff: first=<frame> count=<n>` with up to five rows, phone against replay (the decision, sounding, onset, slot,
the click to a hundredth of a ms, and given are compared), then `replay:` with `timing=`, `lag=` (where the replay's
beat stood after the clocks', `BeatRun.tickLagMs`), `heard=` (what its sound says of that for the next run) and `marks=`,
`phone:` with the marks it ended with, and a `pin:` when the log has one. A sweep on a beat session names one of
`BeatRun.Rules` with `=`, not `:` (`-Psweep=onTimeBeats=0.2,0.25,0.3`; the tracker's rules are refused there) and
writes `sweep.txt`, a line per value: `<rule>=<v> timing=<source> marks=...`. The detector's lag (`onsetLagMs`, 25 ms
since the final review of 2026-11-27, measured through the real path: `ui/flute/DESIGN.md`, "The detector's lag")
moves only from a measure or such a sweep over a child's beat sessions (`-Psweep=onsetLagMs=0,25,40`).
A beat session cannot be pinned yet:
`BeatSession` reads a `pin` line and the report prints it, but nothing replays pinned folders since `RecordedSessionsTest`
went with the old run (Task 12, 2026-11-27); the beat twin comes with the child's runs (the plan's Task 11, Step 4),
pinned under `app/src/testDebug/resources/sessions/` (gitignored but for its README and `.gitignore`).

`TickTargetTest`, run by hand like `SessionReplayTest` and skipped with no `-Psession=`, is the spec's target for the
tick, over the old run's recordings (`Session.load`, trimmed in Task 12 to their tune, floor, pickup and sound; a beat
session's folder is refused and counted as skipped, as it already holds the tick; the `-hold` and `-scale` folders are left out, since 2026-12-03,
as neither is a run) under the folder it names:

```sh
./gradlew :app:testDebugUnitTest --tests '*TickTargetTest*' -Psession=sessions                     # every session there
./gradlew :app:testDebugUnitTest --tests '*TickTargetTest*' -Psession=sessions -Psweep=20          # 20 spread over them
./gradlew :app:testDebugUnitTest --tests '*TickTargetTest*' -Psession=sessions -Psweep=<rule>=<v1>,<v2>
                                                                                                   # a beat run rule, swept
```

Each line of the result (the summary, and one per value swept) starts with the rules changed from `BeatRun.Rules()`'s
defaults, `<rule>=<v>` (`the rules as they are` for none). The rule it was made for, `clickSpanMs`, went with the
click rules at the final review, and `with` refuses a name it does not know.

In each session it hears where the beat run finds notes beginning, mixes `ClickSynth`'s click on each of those starts at four times the recording's level (its 99th percentile
of |sample|), hears it again with each click told to the run at its own moment (a pulse of one click a minute, so
each click told puts the run's click grid where it was mixed), and fails when more than one start in
a hundred is lost or any moves by more than a frame (a sweep does not fail). The numbers, and a few frames around the
first starts that moved, go to `build/reports/tick-target.txt`. On 2026-11-27, over 97 sessions: 1,184 starts, 15
lost (1.27%), 32 moved by two to seven frames; the target is not met (the build's ledger), and the user went on after
the phone's own tick lost no start. At the final review, over 114 sessions and 1,420 starts, with the click rules 29
were lost (2.04%) and without them 20 (1.41%), most starts then a frame later under their click; the rules went, and
the target is still not met.

`tools/session-report.py` draws a beat session too: each mark on the frame it was given or changed on (the `given`
cell: ⬅ ➡ early and late, ? another note, · nothing heard, the other marks as before) and the clicks as ticks over the
loudness lane, each on the frame it was told before (hover: the click and its clock time). Another note shows as ?,
not its name (no row carries the note heard; `flute.given` in the log does). An old session's report is unchanged.

## A Hold round (since 2026-11-28)

The notes tab's third game, Hold (`ui/notes/DESIGN.md`, "Hold"), is kept by the same `FileSessionRecorder` (its `hold`
is the view model's `HoldRecorder`, as the recorder itself is Listen to me's `ListenRecorder`): one round a session, from its first listening to
its end (the round over, a fresh round, the view model cleared), in `sessions/<yyyy-MM-dd_HH-mm-ss>-hold/`
(`FileSessionRecorder.HOLD_SUFFIX`). The newest `KEEP` (20) are kept of each kind, so rounds never push out runs waiting
to be pulled. The microphone closed for the picker and opened again goes on in the same session (`session.reopened`, with
the `frame` and the audio's `samples` where the new opening begins: the replay frames each opening apart from an empty
window, as the engine does, and only the frames the round heard of it; since 2026-12-22 it also tells the game of each
closing, `HoldGame.stopped`, as the view model does, so a balloon growing then waits again. A round recorded before that
day dropped that balloon as `short` on the next opening's first frames: its replay differs there, and is today's game).

- `session.log`: `session.start` with `kind=hold`, the round's `notes` (space-separated) (and `stair`, the length it
  started at, in rounds recorded before the climb went on 2026-11-28), the `seed` of the round's own random and the note on screen before it (`previous`), which draw its notes
  again, and the room's `floor`; `session.rules` with the tracker's rules and `HoldRules`; then every log line written
  while it was open (`notes.balloon`, `notes.hold`, ...); one `session.balloon` per balloon let go or dropped (`frame`,
  `midi`, `beats` asked, `heldMs`, `end`: `BalloonEnd.word`, `retry`, `pushedMs`); `session.end` with `frames` and `flights`
  (`<midi>:<beats>:first|retry`, comma-joined).
- `frames.csv`: `frame,ms,f,p,level,minLevel,decision,sounding,onset,midi,beats,phase,heldMs,heard,line,pushed,floor`
  (`FileSessionRecorder.HOLD_HEADER`): the tracker's answer, then the round after the frame (the balloon's note, the beats
  it asks, its phase, its clock, another note heard, the line, pushed 1 or 0) and the room's floor.
- `audio.wav` as for a run.

`tools/pull-sessions.sh` pulls them with the rest. `HoldReplay` (testDebug) reads a round (`HoldSession`), frames its
audio the engine's way through the real detector, seeds a tracker with the logged floor and runs a `HoldGame` under the
logged rules and seed, up to the round's last frame (`session.end`'s `frames`: audio after it is not the round's); `report`
puts the phone's balloons beside the replay's, each with how long it was pushed. By hand, as `SessionReplayTest`:

```sh
./gradlew :app:testDebugUnitTest --tests '*HoldReplayTest*' -Psession=sessions/<folder>-hold   # one round: <folder>/replay.txt
./gradlew :app:testDebugUnitTest --tests '*HoldReplayTest*' -Psession=sessions                 # every -hold folder in it
```

It never fails on a difference (a replay of an older round is today's game, and the report says which rules the round
had that this build has not: the climb's `minBeats` and `maxBeats` in the child's first rounds of 2026-11-28, which also
lack `pushedMs` and say no `samples` where the microphone reopened, so their seam is cut where their frames put it).
Until 2026-11-28 it ran over every pulled round in the default suite, which went red as soon as her rounds were pulled. To check the
pushing numbers on the child's long notes, replay her rounds with `HoldRules().with("pushLevel", ...)` /
`with("pushCents", ...)` (`HoldReplay.report(session, rules)`) and compare the balloons' `pushedMs`.

## A scale round (since 2026-12-03)

The notes tab's fourth game, scales (`ui/notes/DESIGN.md`, "Scales"), is kept by the same `FileSessionRecorder` (its `scales` is the view
model's `ScaleRecorder`): one round a session, from its first listening to its end (the round over, a fresh round, the view
model cleared), in `sessions/<yyyy-MM-dd_HH-mm-ss>-scale/` (`FileSessionRecorder.SCALE_SUFFIX`). The newest `KEEP` (20) are kept of each of
the three kinds, so rounds never push out runs waiting to be pulled. The microphone closed and opened again
in a round (the app put away and back) goes on in the same session (`session.reopened`, as Hold's: the replay frames each opening apart).
The ⬅️ to the stickers ends the round and its session as it stands (since 2026-12-22; until then a change in Pick did). A tap on the scale's name (since 2026-12-04) ends it as well and starts a fresh round: its `notes.scale_far` (`key`, `shape`, `span`: the thing
and its new range) is the last log line of the session it ends, before `session.end`, and the round it starts, the same thing further, is
a session of its own. A round that was never listened to is not recorded.
A recording of a round is a child's playing: it never goes into git (`/sessions/` is ignored), as every session.

- `session.log`: `session.start` with `kind=scale`, the scale (`tonic=<LETTER>,<alter>,<octave>`, `mode`, `shape`, `span`), its `notes` (MIDI,
  space-separated, as `ScaleNotes.of` wrote them then; since 2026-12-04 the game asks every shape, and the scale says it all with no new
  field: a chromatic scale's or a seventh's `mode` is `MAJOR`, which it does not read, and a dominant seventh's `tonic` is its key, G4 for
  the seventh that starts on D4; the thing's stored name, which `notes.scale key=` logs, is not recorded, as `notes.scale` comes before the
  file opens, and a key's scale and its arpeggio are told apart by `shape`), the `seed` of the round's own random and the scale before it
  (`previous`, spelled `G,0,4,MAJOR,SCALE,OCTAVE`), which drew the round until 2026-12-22 (both `none` since: a tapped sticker is the round, and
  nothing is drawn; the reader takes either), and the room's `floor`; `session.rules` with the tracker's
  rules and then `ScaleRules`' (`highCents`, `strayMs`, `lowestSlip`); then every log line written while it was open (`notes.scale_note`,
  `notes.scale_round` and, when a tap on the scale's name ends the round, `notes.scale_far`: `notes.scale` is logged before the recorder
  opens, so it is not in the file); one `session.note` for each note credited (`frame`: the row it was credited on, `index`, `wanted`: MIDI,
  `heard`: MIDI or `none` where the phone did not hear it, `mark`: `first`, `second` or `shown`; one frame can credit two); `session.end`
  with `frames` and `marks` (`first,second,shown,...`, a note each).
- `frames.csv`: `frame,ms,f,p,level,minLevel,decision,sounding,onset,index,wanted,misses,line,floor` (`FileSessionRecorder.SCALE_HEADER`):
  the tracker's answer, then the round after the frame: the place of the note wanted (`index`), that note (`wanted`, empty once the round
  is over), the misses on it, the line (`ScaleLine`) and the room's floor.
- `audio.wav` as for a run.

`tools/pull-sessions.sh` pulls them with the rest (it copies the whole `sessions` folder). `tools/session-report.py` does not draw a
Hold round or a scales round. `ScaleReplay` (testDebug) reads a round (`ScaleSession`), frames its audio the engine's way through the real
detector, each opening of the microphone apart and only as far as the round got with it (`Openings`), seeds a tracker with the logged
floor under the tracker rules the round ran with, and plays a `ScaleGame` over the round's scale under the logged `ScaleRules`, up to the
round's last frame. `report` puts the phone's `session.note` lines beside the replay's, one a note, a `*` on each that differs, and says so
when the round ran rules this build has not, or notes this build spells differently (`ScaleSession.NOTES`): that replay is today's game,
not the phone's. By hand, as `SessionReplayTest`:

```sh
./gradlew :app:testDebugUnitTest --tests '*ScaleReplayTest*' -Psession=sessions/<folder>-scale   # one round: <folder>/replay.txt
./gradlew :app:testDebugUnitTest --tests '*ScaleReplayTest*' -Psession=sessions                  # every -scale folder in it
```

It never fails on a difference. A replay can be run under other rules from a test (`ScaleReplay.report(session, ScaleRules().with("strayMs", 90.0))`),
as Hold's.

**The stray window's sweep.** `ScaleRules.strayMs`, how long another note must sound before it is a wrong note, was fixed from recordings,
not guessed. `StrayWindowSweepTest` is the tool, run by hand and skipped with no `-Psession=`; it never fails on a value:

```sh
./gradlew :app:testDebugUnitTest --tests '*StrayWindowSweepTest*' -Psession=sessions                                   # strayMs 60, 90, 120, 150, 180, 240
./gradlew :app:testDebugUnitTest --tests '*StrayWindowSweepTest*' -Psession=sessions -Psweep=strayMs=0,60,120,180,300  # the values named
```

It plays every beat run in the folder that has marks (the tune is the scale; the phone's own marks say which steps were right) and
every Hold round through a `ScaleGame` at each value, under the scales game's tracker (smoothing 3) and the shared default's (5), and
counts the game's misses against the steps the phone's clock says she was on: the misses on a step it marked as the right note (a false
miss, which a longer window should forgive), those it could not place (the game two steps or more from where the clock had her),
the wrong notes it caught (steps marked `OTHER`), the notes credited and, of them, those it took as unheard; for Hold it measures how long
the attack strays last. The table goes to `app/build/reports/stray-window.txt`, the misses it counts to `stray-window-detail.txt` and the
low onsets in sessions whose music never goes there (a voice, a hum) to `stray-window-voice.txt`. The recordings are read, never copied.

The result of 2026-12-03, over 34 beat runs with marks (8 more had none) and 37 Hold rounds: **`strayMs` stays 120 and smoothing stays 3**
(a ruling of the build: the synthetic tests pin the window's purpose and the recordings are flat across the values; the whole table and
the reasons are in `ScaleRules`' KDoc).
The sweep's own rule (the smallest value at or above the attack strays' 99th percentile, 0 ms, where the false misses stop falling and no
wrong note is lost) gives 60, which would judge a stray of four or five hops slurred on to the right note a wrong note. The same sweep found
the voices, breath and humming at C4 to D4 in 7 of 79 recordings that became `ScaleRules.lowestSlip`. The recordings hold no child who was
waited for, so look at her first `-scale` rounds, pulled and replayed, before moving either number.
