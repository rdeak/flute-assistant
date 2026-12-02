How the tuner works, with the reasons behind it, is in `../../ui/tuner/CLAUDE.md`; read it before changing anything here.

Since 2026-11-27 (the flute's Listen to me on the beat, `../../ui/flute/DESIGN.md`, "Your turn on the beat") a
`PitchFrame` carries three more fields, all null by default, which the tuner ignores:

- `finer` (since 2026-12-02): the same hop read a second time, four frames to it (`FinerFrames`: one every 512 samples,
  each over a window of 2048, 43 ms at 48 kHz, of which the detector reads the newest 21), their hops adding up to the
  frame's. The engine reads them only when asked (`pitchFrames(finer = true)`, Listen to me alone: they cost about
  twice the frames themselves again); `BeatRun` hears a short note by them (`../../ui/flute/DESIGN.md`, "Short notes:
  the finer frames"). A finer frame carries no click and no finer frames of its own. `FinerFramesTest`,
  `AudioRecordTunerEngineFramesTest`.

- `clickAtMs`: where the metronome's click begins, in ms from the hop's first sample, from a `ClickFinder` at the
  recorder's rate; null for none. It can be negative, by up to the finder's look-ahead (about 10.7 ms at 48 kHz), for a
  click in the hop before whose fall only this window shows. The run reads it only in its count-in and only with the
  tick heard, and times the clicks by their sound only while the clocks give no time: since the final review of
  2026-11-27 the clocks outrank the sound, so in practice it times a run only on a Bluetooth speaker with the tick on
  (`../../ui/flute/DESIGN.md`, "The clocks outrank the sound"). Since 2026-12-02 the run also measures by it how long
  after the clocks' time the microphone hears the tick, in the count-in for the run and all run long for the next
  (the same file, "Where the tick is heard").
- `capturedAtNanos`: `System.nanoTime`'s clock at the hop's last sample, from `AudioRecord.getTimestamp`
  (`TIMEBASE_MONOTONIC`): the recorder stamps a frame of its own, and the hop's last sample is reached from it at the
  recorder's rate (`AudioTimestamp.nanosAt`, `../AudioClock.kt`: the one reading the metronome's player times a click's
  sound with too, since 2026-11-28; `AudioClockTest`). Null when the recorder cannot say. Against a click's `audibleAtNanos` it gives the clocks' time for
  the click. Robolectric's recorder has no timestamp, so `AudioRecordTunerEngineTest`'s "a hop says when it was taken"
  needs a device (the emulator stamps its hops after the first few, with `-no-audio` too).

`ClickFinder` listens for the click's 2 ms burst, not its tone: the power of the samples' second difference (the high
band, where a flute has little and a click much) over blocks of 32 samples (0.67 ms at 48 kHz). A click begins where
the mean of two blocks rises six times over the 16 blocks (10.7 ms) before them, and its excess has fallen under half
16 blocks later: a click dies away, a note (a g³ at the click's own pitch too) swells or holds. The 1600 and 2200 Hz
bands were tried first and cannot see a click under a g² at the click's level, whose second harmonic is 1568 Hz (the
build's ledger). Each call looks at the onsets in its own span, the hop moved back by the look-ahead, so a click is
found once however the hops fall, and the zeros a first window starts with are never a baseline. A burst is taken from
its first block that rises, in whichever call's span that is, and its other blocks with it (since 2026-12-02: a call
that met a burst at a later block gave a later first sample and so found again, inside its own span, a click the call
before had found, at 1530 to 1535 samples into a hop). Any sharp transient
(a key's clack, a tap on the table) is found too; the run sets its time only from finds a whole number of clicks apart,
and on the phone's runs of 2026-11-27 strays a click apart still set it 40 to 250 ms off, which is why the clocks now
come first. The finder is not used to set frames aside or move a note's start: the run's rules for the click went at
the final review.
The rise was 2.5 times until the review of 2026-12-02. Two blocks are 64 samples, and a steady hiss strays that far by
chance: ten minutes of white noise gave 35 clicks at any level, and the phone's own runs six finds a second with no
tick sounding, three in four of them under six times. Four times is past what a steady hiss does; the phone's tick,
heard by its own microphone 67 to 71 ms after the clocks' time, rises twenty times and more nine times in ten, up to a
thousand (the runs of 2026-11-27 to 2026-11-30: of 404 clicks told, 123 have a find over six times 60 to 80 ms after
the clock's time and 127 over four, the four between as many as chance puts in such a window; the other clicks are
under the flute's sound and found at no rise), and a click at a note's own level under it seventy.
What it costs: in a room's noise a click is found from about a seventieth of full scale, not a hundredth, which rose
three times, no more than the hiss. No mark of the 40 recorded runs changes (all were timed by the clocks); their
tables' click column does, in every one (`.claude/skills/sessions/SKILL.md`). A change to the rise or the blocks is
measured the same way: the finds near a told click's clock time against the finds elsewhere.
`ClickFinderTest` holds it: a click found within 1.5 ms, in silence from a hundredth of full scale to 0.9 and in the
room's noise from a fiftieth; under a sounding g², at the note's level and at ten times it, within 3 ms; none found in
the room, a g³ beginning, a tongued g³, a staccato scale or ten minutes of hiss; a click across two hops found once,
and once wherever in a hop it begins.
