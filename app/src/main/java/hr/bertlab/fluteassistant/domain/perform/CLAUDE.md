# Playing a line

Play's timing (spec `2026-11-26-musicxml-score-model-design.md`, "Play"): `Pulse` is the metronome's beat as the flute
counts it, and `Playback.steps` turns a line into a `PlayStep` per note and silence, with the clicks inside it and the
note's end. Plain Kotlin; the view model plays the steps and `ListenRun` walks the same clicks.

What must not be broken:

- **Play reads the line, in order**: a tie is one step, one sound with one end gap (`gapMs`, never more than a quarter
  of the note); a slurred note starts with no gap and glides. A breath takes no time.
- A bar lasts as long as the metronome's bar in every time signature (`PlaybackTest`); a click falls every
  `Pulse.click` from the tune's start.
- The move to the score changed no millisecond: `Pulse.ms` multiplies the same numbers `sixteenthMs` did, and the
  recorded sessions replay the same (`sessions` skill). Keep it so: a change to a timing is a change the child hears.
