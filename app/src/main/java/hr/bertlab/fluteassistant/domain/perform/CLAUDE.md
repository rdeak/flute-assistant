# Playing a line

Play's timing (spec `2026-11-26-musicxml-score-model-design.md`, "Play"): `Pulse` is the metronome's beat as the flute
counts it, and `Playback.steps` turns a line into a `PlayStep` per note and silence, with the clicks inside it and the
note's end. Since 2026-11-27 `Timetable` lays the same line on the beat for Listen to me (spec
`2026-11-27-flute-listen-on-the-beat-design.md`; the run is `domain/flute/BeatRun`). Plain Kotlin; the view model plays
the steps (since 2026-12-08 as `Performance`'s moments, below), and the run on the beat and the animal's hop in it go by the timetable (`ListenRun`, the old run, walked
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
- **Play is one timetable for the flute and the piano** (since 2026-12-08, spec `2026-12-08-flute-piano-design.md`,
  "Hearing it"): `Performance.of(items, piano, pulse, startAt)` gives a `PlayMoment` for each time something happens, at
  its ms from the tune's first step: the flute's step and the place in it, whether a click falls, the piano's step that
  begins, and its `asks` (`PlayAsk`: what ends first, then what starts), which go to the sound together. The flute's
  times are `Playback.steps`' to the ms, the running sum of its rounded steps; a piano time is the start of the flute
  step it falls in plus its own distance into it, so the two never drift apart. With no piano the moments are
  `Playback`'s, to the ms (`PerformanceTest`): a tune without a piano plays as before. A key struck twice in one moment
  is asked once; a key the other hand holds is struck again and let go at the later end. Play lasts until both parts
  have ended.
- **`scoreToPlay` adds only Play's rest**: when the piano goes on past the flute's line, the line gets a rest up to the
  piano's end (rounded up to a sixteenth), for Play alone and never saved. Otherwise it returns the very score it was
  given: the view model tells the two apart by `!==` and keeps `playScore` null for a tune without a piano.
