---
name: sessions
description: Use when a child's "Your turn" run on a debug phone did not do what was expected, when pulling, replaying, sweeping or pinning a recorded session (tools/pull-sessions.sh, SessionReplayTest, RecordedSessionsTest, session-report.py), or when changing the debug session recorder.
---

# "Your turn" sessions (debug builds only)

Since 2026-11-05 (spec `docs/superpowers/specs/2026-11-05-flute-listen-session-recorder-design.md`,
asked for after the first child test: when a child plays and the phone does not do what was
expected, the session must be inspectable afterwards with everything in it), the build installed
from Android Studio records every Your turn run, automatically and with nothing on the screen,
into `Android/data/hr.bertlab.fluteassistant/files/sessions/<yyyy-MM-dd_HH-mm-ss>/` on the phone,
the newest `FileSessionRecorder.KEEP` (20) kept: `audio.wav` (the samples the engine analysed,
mono 32-bit float at the microphone's rate, from the first hop after it opened, so hop `k` of the
file is the newest hop of frame `k`), `frames.csv` (one row per frame the view model processed:
frame, ms, f, p, level, minLevel, decision, sounding, onset `fresh`/`step`, verdict, the step
waited on before the judgement and its note, heardNow, advice, repeatHeld, finishing, hearing,
the tracker's floor, the walk (`walk,halfBeat,phase`, since 2026-11-11; `walk,sixteenth,phase`, in sixteenths, since 2026-11-25) and the arrow of a note
walked off its pitch (`pitch`: HIGH, LOW or empty, since 2026-11-14) and a mark already given that changed on the
frame (`changed`: `<index>:<MARK>` or empty, since 2026-11-16: ✋ held too long); what the
phone actually did) and `session.log` (the app's log format:
`session.start` with the app, device and the floor the tracker still held from the run before (sessions of
2026-11-16 also name the child's level, `listenLevel=practice|exam`, read and ignored since the levels went on
2026-11-17), `session.rules` with every threshold in force (the tracker's constants and the run's, `ListenRun.Rules`;
a `wholeNote` on a line of 2026-11-16 is read and ignored), `session.pulse` (with `start=` since stage 2 of
2026-11-26 when the tune has a pickup: how far into a bar it starts, in sixteenths, so a replay counts its clicks from
the bar as the run did; a session with no `start=` starts at the bar's one, as every one recorded before), one
`session.tune` per item (a line item since 2026-11-26: `note=` with `sixteenths=` and `joined=true` for a slur, `rest=`
in sixteenths, or `breath=true`, a tie one item; one per press before, the length by its hold's name, `length=QUARTER`
and `rest=QUARTER`, which `Session` still reads), `session.audio` when the microphone opened, then every log line the app
wrote while the run was open stamped `frame=<rows written before it> tag=<its tag> level=<d|i|w|e>`,
so a line logged while frame 25 is processed says `frame=24`, and `session.end` with the marks; `flute.listen_stop` is
logged before the run ends so it is in, `mic.close` comes after and is not). The audio may run a
few hops past the last row (frames the phone never processed: a Stop with frames still buffered,
or the run ending by `FINISH_FRAMES`); the replay says how many. Privacy: the audio is a child's
playing; it is written only by the debug build, only into that app-private folder (gone with the
app, excluded from Auto Backup and device transfer by `src/debug/res/xml`), leaves the phone only
over the cable, and never goes into git (the repository is public): `/sessions/` and the pinned
folder are ignored.

How it is wired: `AudioRecordTunerEngine` has an `AudioTap` (`opened`, `samples` per hop on its IO
thread, never for a hop read after the collector cancelled, since a run restarted within one hop
would otherwise begin with the last hop of the run before, `closed`; `AudioRecordTunerEngineTest`
checks that on the emulator's microphone) and `FluteViewModel` a `ListenRecorder` (`start` before `flute.listen` and the
microphone, a `ListenFrame` per frame after the judgement and before the run may end, `end` with
the marks); `src/debug` implements both, plus the `RecordingLogger`'s `LogSink`, in one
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
                                                         # writes <folder>/replay.txt: the real detector, tracker and check over audio.wav,
                                                         # the onsets and marks, and the diff against frames.csv (none: the rules did it,
                                                         # work on them here; some: timing on the phone, the first frame says where)
./gradlew :app:testDebugUnitTest --tests '*SessionReplayTest*' -Psession=sessions/<folder> -Psweep=stopDrop:0.08,0.12,0.2
                                                         # also <folder>/sweep.txt: what each value would have heard
./gradlew :app:testDebugUnitTest --tests '*SessionReplayTest*' -Psession=sessions/<folder> -Psweep=minLevel:0,0.3,0.4,0.45
                                                         # the loudness floor: did it leave a child's soft notes out, or let the room in?
./gradlew :app:testDebugUnitTest --tests '*SessionReplayTest*' -Psession=sessions/<folder> -Psweep=lengthSlack:1,1.5,2
                                                         # the length rule (half beats a note may stop short of its written
                                                         # length, 1.5 since 2026-11-13): did it catch long notes and keep the quarters?
                                                         # also -Psweep=restartCuts:0,1 (1: a restart with no gap cuts the
                                                         # note walked, the rule until 2026-11-13; a child's breath dips do that)
                                                         # also -Psweep=maxNeedMs:2000,3000,4000, the longest any note needs
                                                         # also -Psweep=tuneCents:15,25,40 (cents off the written pitch a note
                                                         # may sound and still be in tune, 25 since 2026-11-14: who gets an arrow)
                                                         # and -Psweep=highCents:0,70,75 (how far above the written note its
                                                         # semitone above is still that note blown high; 0 is the nearest semitone)
                                                         # also -Psweep=longSlack:1,1.5,2 (half beats past its length a note may
                                                         # run before ✋, 1.5 since 2026-11-16)
                                                         # (the run's own rules are ListenRun.Rules; a sweep names one of them
                                                         # or one of the tracker's, and detects the audio once for all values)
python3 tools/session-report.py sessions/<folder>        # <folder>/report.html: the run on a timeline, hover for a frame's row
```

The replay that is compared with the phone runs under the rules the session was recorded with (its
`session.rules` line; a rule younger than the recording takes what the builds before it did, from one
table for the tracker's rules and the run's, `Replay.BEFORE`: no `minLevel` before 2026-11-10, no length
rule (`lengthSlack`, `maxNeedMs`) before 2026-11-11, `restartCuts` on, `graceFrames` 2 and
`walkRests` off (rests passed over) before 2026-11-13, and before 2026-11-14 ("feedback, not stars") `highCents` 0
(the nearest semitone, no band above a written note), `tuneCents` infinite (no arrow) and `shortMovesOn` off (a note
let go too early was waited on), and before 2026-11-16 `longSlack` infinite (no note too long); a new rule gets a
line there; a rule the app no longer has, `wholeNote` of 2026-11-16, is read and ignored), so a rule added since does not show up as a difference. A
"wrong" logged before 2026-11-13 for a note heard while a note cut short waited is today's "ignored"
(only the word changed: `Replay.sameVerdict`). A session that recorded the walk (`walk,halfBeat,phase` in `frames.csv`, since 2026-11-11; `sixteenth` in place of `halfBeat` since 2026-11-25, read either way)
has it compared too: the frame a note was earned or cut short on; one that recorded the arrow (`pitch`, since
2026-11-14) has that compared too, and one that recorded `changed` (since 2026-11-16) the frame a mark changed on.
`report.html` draws those frames
(★ or ☆ long enough, ⬇ ⬆ long enough but too high or too low, ✂ cut short and waited on, ⏳ let go too early and moved
on, ✋ and a mark drawn higher: changed after it was given; ♪ is a right pitch beginning a note). Where
today's rules are others, `replay.txt` then says so (`today's rules differ: ...`) and lists what they
hear in the same sound; "today's" run rules are `ListenRun.Rules()` (one set since 2026-11-17, when the levels went),
and so are a sweep's and a pinned session's. A sweep changes one of today's rules. The detector is not part of the rules:
sessions from before its change of 2026-11-10 (it reads the newest half of the window) differ by a
frame or two whatever the rules, and sessions from before its fix of 2026-11-14 (a dip still falling
where the search ends gives no pitch) differ on the frames where a voice read as the lowest pitch
searched, 246.15 Hz: 40 of the 72 recorded until then, by 1 to 20 frames and no mark, and
`2026-11-14_20-24-41` by 73 frames and two marks (the talk that was taken for a B). A frame's decision can be `FAINT` since 2026-11-10: a clear pitch
under the loudness floor (`ui/flute/DESIGN.md`, "The room is not judged").

`ListenPath` (test source set) frames the audio as the engine does and feeds it to `ListenRun`
(`domain/flute`), the same class the app's view model feeds the microphone to, so the synthetic
`ListenPathTest`, the replay and the phone judge a run by one set of rules. A session can be pinned as a regression test: copy it into
`app/src/testDebug/resources/sessions/<name>/` with a `pin marks=0:FIRST_TRY,...` line added to
its log; `RecordedSessionsTest` replays every folder there and fails by the folder's name, for
other marks, a missing pin line, or a folder that cannot be replayed (`frames.csv` may be left
out of a pinned folder, the audio and the log may not; its README has the rules; the folder is
gitignored but for the README).
