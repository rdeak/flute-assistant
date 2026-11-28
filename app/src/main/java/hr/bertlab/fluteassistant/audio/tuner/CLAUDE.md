How the tuner works, with the reasons behind it, is in `../../ui/tuner/CLAUDE.md`; read it before changing anything here.

Since 2026-11-27 (the flute's Listen to me on the beat, `../../ui/flute/DESIGN.md`, "Your turn on the beat") a
`PitchFrame` carries two more fields, both null by default, which the tuner and the old run ignore:

- `clickAtMs`: where the metronome's click begins, in ms from the hop's first sample, from a `ClickFinder` at the
  recorder's rate; null for none. It can be negative, by up to the finder's look-ahead (about 10.7 ms at 48 kHz), for a
  click in the hop before whose fall only this window shows. The run reads it only in its count-in and only with the
  tick heard, and times the clicks by their sound only while the clocks give no time: since the final review of
  2026-11-27 the clocks outrank the sound, so in practice it times a run only on a Bluetooth speaker with the tick on
  (`../../ui/flute/DESIGN.md`, "The clocks outrank the sound").
- `capturedAtNanos`: `System.nanoTime`'s clock at the hop's last sample, from `AudioRecord.getTimestamp`
  (`TIMEBASE_MONOTONIC`): the recorder stamps a frame of its own, and the hop's last sample is reached from it at the
  recorder's rate (`AudioTimestamp.nanosAt`, `../AudioClock.kt`: the one reading the metronome's player times a click's
  sound with too, since 2026-11-28; `AudioClockTest`). Null when the recorder cannot say. Against a click's `audibleAtNanos` it gives the clocks' time for
  the click. Robolectric's recorder has no timestamp, so `AudioRecordTunerEngineTest`'s "a hop says when it was taken"
  needs a device (the emulator stamps its hops after the first few, with `-no-audio` too).

`ClickFinder` listens for the click's 2 ms burst, not its tone: the power of the samples' second difference (the high
band, where a flute has little and a click much) over blocks of 32 samples (0.67 ms at 48 kHz). A click begins where
the mean of two blocks rises 2.5 times over the 16 blocks (10.7 ms) before them, and its excess has fallen under half
16 blocks later: a click dies away, a note (a g³ at the click's own pitch too) swells or holds. The 1600 and 2200 Hz
bands were tried first and cannot see a click under a g² at the click's level, whose second harmonic is 1568 Hz (the
build's ledger). Each call looks at the onsets in its own span, the hop moved back by the look-ahead, so a click is
found once however the hops fall, and the zeros a first window starts with are never a baseline. Any sharp transient
(a key's clack, a tap on the table) is found too; the run sets its time only from finds a whole number of clicks apart,
and on the phone's runs of 2026-11-27 strays a click apart still set it 40 to 250 ms off, which is why the clocks now
come first. The finder is not used to set frames aside or move a note's start: the run's rules for the click went at
the final review.
`ClickFinderTest` holds it: a click in silence or in the room's noise, its peak a hundredth to 0.9 of full scale, found
within 1.5 ms; under a sounding g², at the note's level and at ten times it, within 3 ms; none found in the room, a g³ beginning,
a tongued g³ or a staccato scale; a click across two hops found once.
