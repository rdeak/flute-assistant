# Writing with the keys

`ScoreWriter` is every key's rule (spec `2026-11-26-musicxml-score-model-design.md`, "The keys"; it was `TuneWriter`,
which kept a press list, until 2026-11-26): a key held makes a note, the rejoin window, the cap, the rest key, breath,
⌒ and ♯♭, the octave, erase and the step chosen on the staff. `HoldLength` is how long a hold was. Plain Kotlin; the
view model gives it the clock and the sound. What each key does, and what the user decided, is in
`../../ui/flute/CLAUDE.md`.

What must not be broken:

- **Every change goes through the writer and comes out as a score** (`ScoreWriter.score`, written again from the bar it
  reaches, `../engrave/CLAUDE.md`); the view model saves that score and nothing else.
- A length comes only from how long a key is held, at `WRITING_PULSE` (130 a minute), whatever the knob says: six
  lengths, the sixteenth/eighth line at 174 ms. A tie press or the rest key beside a silence makes that item longer
  (`Held.base` plus the hold); it never adds a second step.
- The cap counts line items (`MAX_ITEMS`, 200): a tie is one.
- **A hold is written under the pickup the tune had when its key went down** (`pickupAtPress`, the review of
  2026-11-27): a key pressed on a chosen step begins as a sixteenth, and in a tune hardly longer than its pickup that
  moment's line ends inside the pickup's bar. The pickup is as long as the line only while it is that short and is back
  as the hold grows; what the hold has made at the release decides (a quick tap does leave a shorter pickup,
  `../engrave/CLAUDE.md`). A bounce of the key is the same hold; a new beat (`retime`) sets it afresh.
- Which key drops a waiting ⌒ or ♯♭ is the writer's rule, and it says what it dropped (`Dropped`); the view model only
  shows and logs it.
