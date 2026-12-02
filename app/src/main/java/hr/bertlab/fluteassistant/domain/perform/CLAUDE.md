# Playing a line

Play's timing (spec `2026-11-26-musicxml-score-model-design.md`, "Play"): `Pulse` is the metronome's beat as the flute
counts it, and `Playback.steps` turns a line into a `PlayStep` per note and silence, with the clicks inside it and the
note's end. Since 2026-11-27 `Timetable` lays the same line on the beat for Listen to me (spec
`2026-11-27-flute-listen-on-the-beat-design.md`; the run is `domain/flute/BeatRun`). Plain Kotlin; the view model plays
the steps, and the run on the beat and the animal's hop in it go by the timetable (`ListenRun`, the old run, walked
Play's clicks until it was removed in Task 12 of 2026-11-27).

What must not be broken:

- **Play reads the line, in order**: a tie is one step, one sound with one end gap (`gapMs`, never more than a quarter
  of the note); a slurred note starts with no gap and glides. A breath takes no time.
- A bar lasts as long as the metronome's bar in every time signature (`PlaybackTest`); a click falls every
  `Pulse.click` from the start of the tune's first bar: `Playback.steps(items, pulse, startAt)` counts from
  `Score.startAt` (since stage 2), so after a pickup a click falls on the next bar's one, not on the tune's first note.
  `Timetable.of` takes the same `startAt` (as `ListenRun` took its `Setup`'s until Task 12). With no pickup it is zero and
  nothing moved.
- The move to the score changed no millisecond: `Pulse.ms` multiplies the same numbers `sixteenthMs` did, and the
  recorded sessions replayed the same (`sessions` skill; the old run's replay went in Task 12). Keep it so: a change to a timing is a change the child hears.
- **The timetable is Play's time.** `Timetable.of(items, pulse, startAt)` gives one slot (`Timed`) per note and rest, its
  `start` and `end` in clicks (`Pulse.click`: a quarter in x/4, an eighth in x/8) from the first click of the tune's
  first bar; a breath has none, and notes heard as one (a tie, a slur to the same letter in another octave,
  `HeardAsOne`) are one slot at the first's index, as long as all of them. Each slot lasts what Play's steps for its
  items last, to the ms (`TimetableTest`, "its times are Play's", which allows Play's rounding of each step to the ms).
- **The count-in is one bar** (`countIn`, the bar's clicks, in every time signature). A pickup puts the first slot
  `startAt` into its bar, so after the count-in's bar the clicks run on up to it. All the clicks before the first slot
  are the lead-in (`leadIn`, since 2026-11-28): the staff draws a stepping stone for each (`../../ui/flute/CLAUDE.md`).
- **Its three questions**, all in clicks from the tune's first bar but `placeAt`'s: `msAt(clicks)`, when a place is, in
  ms after the count-in's first click; `slotAt(clicks)`, the slot whose time it falls in (a slot's end is the next one's
  start; null before the first and after the last); `placeAt(click)`, where the animal stands on click n of a run (the
  count-in's first is 0): through the count-in and up to a pickup on that click's stone of the lead-in (`Place.stone`,
  the first 0, since 2026-11-28; `Place.index` is then the first slot's, a rest's when the tune opens with one: Play
  walks it, so nothing hops back; until that day it stood at that slot's head), then on the slot the click falls
  in, at the place Play puts that click in it (`Place.at`, an eighth in for a note begun off the beat), null after the
  last slot.
- **`placeAt` and `leadIn` count in written time**, `Duration` to the sixteenth, never in clicks added up as doubles, so a click's
  place in a slot is exactly Play's `Moment.at`.
