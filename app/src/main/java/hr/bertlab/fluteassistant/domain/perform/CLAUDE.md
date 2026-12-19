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
- **The tick waits at a fermata** (since 2026-12-10, plan Task 11; spec `2026-12-09-flute-marks-and-dynamics-design.md`,
  "Your turn", approach 1). `Timetable.of(items, pulse, startAt, holds)` takes the fermatas' holds (`Holds.of`), **none
  unless given**: Your turn's run gives them (`ofPart` takes them too, for a run over a part: below); Play's count-in and the
  replay of a session whose tick did not wait do not.
  Each is a `TimedHold`, its place in clicks (where its item ends) and its ms (`Pulse.ms` of its length), time with no click:
  `msAt` counts it from its place on (a hold's place is after it, the next slot's start), `clicksAt` (the inverse) stands at
  its place through it, `holdAt` says which hold a time is in, and `clickBefore` is the run's click heard last by a time (in
  a hold the one before it; click n comes at `msAt(n - countIn)`). The slots, `slotAt`, `placeAt`, `leadIn` and
  `leadGapMs` stay in written time, as without holds, so the clicks keep their numbers and the animal its places. Each
  slot lasts what Play's steps and holds for it last, to the ms (`TimetableHoldsTest`). **With no hold every time is as
  before, to the bit** (the same arithmetic, `TimetableHoldsTest`): a recorded session with none replays as before.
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
  piano's end (rounded up to a sixteenth), for Play and, since 2026-12-16, the first screen's page at rest
  (`FluteUiState.pageScore`), never saved. Otherwise it returns the very score it was
  given: the view model tells the two apart by `!==` and keeps `playScore` null for a tune without a piano.
- **Play sounds the marks** (since 2026-12-09, spec `2026-12-09-flute-marks-and-dynamics-design.md`, "Play"). **A tune with
  no mark is Play of before**, to the ms and the ask (`PerformanceTest` untouched: `FluteOn(midi)` at level 1, no hold).
  `Levels.of` gives a level a note, a share of the part's volume (`Levels.OF`: pp 0.28 to ff 1, first values for the ear on
  the A55), or null when no item has a loudness, a hairpin or an accent; from mf, a loudness mark sets it, a hairpin moves
  it note by note (k / n to its end's mark, or k / (n - 1) to two steps on, which then holds), an accent is the next named
  level up, all within pp to ff. A level is where a note starts; a hairpin over one note swells within it (since 2026-12-10,
  the user's yes: `Levels.swells`, from the same walk, and `PlayAsk.Swell`, its target and the ms the note sounds: to its
  own end, through a fermata's hold, or to the next step when slurred on), on the last note too; a tune with none asks as
  before (`swell` null). Where a hairpin ends is `domain/score`'s `hairpins`, the one walk the staff draws too.
  `Holds.of` gives each fermata's hold, its item's length, at least a click and at most a bar; `Playback.steps` puts it in
  `PlayStep.holdMs` only when given holds (Play alone; `durationMs` stays the written time; `Timetable` has them only when
  given, below),
  and `Performance` adds it after the step, so both parts' later moments come that much later, no click falls in it and a
  piano key sounding at its end is held with it. A note ends by its marks: staccato at half (at least 60 ms, never later
  than without a mark), silent through a hold; tenuto at its end, no gap (that end is the next step's moment, which is the
  next step's: `Performance` sets its index); both at three quarters; a staccato note slurred on is let go and the next
  struck.
- **Play of a part is the whole tune's performance, windowed** (since 2026-12-15, spec
  `2026-12-15-flute-play-a-part-design.md`, "Play with a part"; plan Task 2). A tune with no part never calls it and plays
  as before, to the ms. `Performance.window(steps, throughEnd)` is the one way Play plays a part: the whole's own moments
  (`Performance.of` over the whole score, so a loudness, a hairpin, a slur, a fermata's hold and a piano key set before the
  part sound as in the whole) from the first moment of step `steps.first` to the first of a step after `steps.last`, shifted
  to begin at 0, the line's and the piano's indexes the whole's. Never a performance of a cut score. The first moment strikes
  a slurred note (`FluteGlide` becomes `FluteOn`, level and swell kept), strikes again every piano key sounding across the
  start (once, call 11), asks nothing the whole lets go there and shows the piano step begun before it; the last, at
  `lengthMs`, has the end moment's ends only and lets go every key and the flute still sounding, and takes the part's last
  moment's `index` and `at` so the animal never hops past the part. `throughEnd` is the caller's: **true when no
  note or rest follows `steps.last` in the child's line, a trailing `Breath` not counting** (`ChosenPart.throughEnd` in
  `domain/flute`, which holds the rule and why; never `last == lastIndex`, a breath's index when the line ends in one, and the
  part would then stop at `scoreToPlay`'s rest, the step after it). Play then goes on to the piano's end (call 12) and the window ends at
  `lengthMs`, so a part of the whole tune is the whole performance (`PerformanceWindowTest`). `steps` come from
  `ChosenPart`; a range past the line is cut to it, one wholly outside it or empty gives no moment and no slot.
  `Timetable.ofPart(items, steps, pulse, startAt, holds)` is the same part's count-in and staff: slots for its steps only,
  at the line's indexes, a run heard as one stopped at the part's last step, timed from the start of the bar the first step
  is in (`startAt` plus the lengths before it, less whole bars), so `leadIn` and `leadGapMs` are `of`'s rule for a pickup, up
  to nearly two bars of count-in (`TimetablePartTest`).
  **Its holds** (since 2026-12-16, Listen to me over a part: `ui/flute/CLAUDE.md`, "A part of the tune"): of the whole line's
  `holds` (`Holds.of`; none unless given, so Play's count-in has none and is unchanged) it keeps those of the part's own
  steps, each moved to the part's own time (`index` less the part's first, `at` less the lengths before it). The hold of the
  step just before the part ends where the part's first step begins, so it is not the part's, and the part's last step's is;
  a fermata in a tie or an octave slur is the part's by the step it stands on. The whole line as a part is `of` itself, holds
  and all (`TimetablePartTest`).
  **`Timetable.tuneStartOf(items, steps, part)` is `ofPart`'s inverse for the start**: the part's timetable starts at the
  part's place in its bar, so this works the tune's own start back out (it is less than a bar, `Score.startAt`), which a
  run over a part's session records as `session.pulse start=`, so its replay builds the same part with `ofPart` (`sessions`
  skill). `domain/flute/CLAUDE.md`, "A run over the chosen part", says what a run over a part judges.
