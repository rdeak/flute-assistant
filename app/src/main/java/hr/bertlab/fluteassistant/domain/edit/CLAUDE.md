# Writing with the keys

`ScoreWriter` is every key's rule (spec `2026-11-26-musicxml-score-model-design.md`, "The keys"; it was `TuneWriter`,
which kept a press list, until 2026-11-26): a key held makes a note, the rejoin window, the cap, the rest key, breath,
⌒ and ♯♭, the octave, erase, the caret and the step chosen on the staff. `HoldLength` is how long a hold was. Plain Kotlin; the
view model gives it the clock and the sound. What each key does, and what the user decided, is in
`../../ui/flute/CLAUDE.md`.

What must not be broken:

- **Every change goes through the writer and comes out as a score** (`ScoreWriter.score`, written again from the bar it
  reaches, `../engrave/CLAUDE.md`); the view model saves that score and nothing else.
- A length comes only from how long a key is held, at `WRITING_PULSE` (130 a minute), whatever the knob says: six
  lengths, the sixteenth/eighth line at 174 ms. They go round (since 2026-12-12, `HoldLength`): up to the top, the longest
  that fits one bar of the tune's time (`ScoreWriter.holdTop`), which stays two beats, then from a sixteenth again, each
  length one beat and the top two, for as long as the key is held; the piano's keys take the same round. A tie press or
  the rest key beside a silence makes that item longer (`Held.base` plus the hold); it never adds a second step. Only a
  bounce goes on with a hold (`HOLD_REJOIN_MS`), the rest key's too since 2026-12-13 (the user's yes to (b)): past the
  window the rest key is a hold of its own added to the silence, so a silence never comes out shorter.
- The cap counts line items (`MAX_ITEMS`, 200): a tie is one.
- **The caret is the writer's** (since 2026-12-12, the user's pick C; spec
  `2026-12-12-flute-writing-caret-and-length-round-design.md`): `ScoreWriter.caret`, a place between steps, always in
  `0..tune.size` and right after the chosen step while one is chosen; never saved. A new writer, another book (`open`),
  writing opened (`caretToEnd`) and a line that becomes empty put it at the end. The taps' table is `tapStep` (a tap puts
  it after a step, a tap on the step it stands after chooses it; its rule is `CaretTaps.tap`, which the piano's writer calls
  too; a tap on a bar line is the tap on the step or breath before it, since 2026-12-15: the view model gives `tapStep` its
  index, so a second tap on the bar line the caret stands on chooses that step) and `placeCaret` (the clef, the card). A key
  with nothing chosen always adds a step of its own at the caret: a note added inside a slur is joined into it on both
  sides but never merges into a neighbour of its pitch (the slur breaks there); the one merge is a waiting ⌒ and the step
  before's pitch, a tie, and `Line.order` still makes the rest key beside a silence lengthen it. 🧽 with nothing chosen
  is a backspace, ⌒ joins from the step before the caret and a sticker goes on the last step before it that is not a
  breath (`canJoin`, `joinFrom`, `stickerTarget`, `canStick` take the caret).
- **A hold is written under the pickup the tune had when its key went down** (`pickupAtPress`, the review of
  2026-11-27): a key pressed on a chosen step begins as a sixteenth, and in a tune hardly longer than its pickup that
  moment's line ends inside the pickup's bar. The pickup is as long as the line only while it is that short and is back
  as the hold grows; what the hold has made at the release decides (a quick tap does leave a shorter pickup,
  `../engrave/CLAUDE.md`). A bounce of the key is the same hold; a new beat (`retime`) sets it afresh.
- Which key drops a waiting ⌒ or ♯♭ is the writer's rule, and it says what it dropped (`Dropped`); the view model only
  shows and logs it.
- **The sticker key's rules are the writer's** (since 2026-12-09, spec `2026-12-09-flute-marks-and-dynamics-design.md`,
  "The keys"; `Stickers`, `StickersTest`): the second face is writer state (`stickersOpen`, and `group`, the group used
  last, kept until the app ends and never stored), as a waiting ♯♭ is. Opening it drops a waiting ⌒ or ♯♭ (one waits at a
  time) and is refused while a key is held or with no step to stick on; what drops a waiting ♯♭ closes it (`dropWaiting`,
  another book: `Dropped.stickers`); ⌒, ♯♭, the rest key, the breath and 🧽 only close it, writing nothing (`join` and
  `sign` keep their `Boolean` and say false: the view model reads `stickersOpen` before the call to log the close); a step
  tapped closes it (and is chosen by a second tap since 2026-12-12), as does a bar line's (the tap on the step before it), and so do `placeCaret` (the clef and the card
  beside the notes, since 2026-12-12) and `unselect` (what lets a choice go: Play, the book, the part; a tap beside the notes
  until 2026-12-12), each with the choice it lets go, as the face never outlives the step it writes on (the final review of
  2026-12-09); no letter key is taken while it is open. A sticker goes on the chosen step, else the last
  step before the caret that is not a breath (`stickerTarget`), through `write(Line.order(...))` like every change, and closes the face, lets
  the choice go and ends the rejoin window. `Stickers.applied` is what a sticker does to a step's marks: on or off, a second
  loudness replaces the first, the hairpin crescendo, diminuendo, off; staccato, accent and tenuto write nothing on a
  silence.
- **`clearAll`** (since 2026-12-17, spec `2026-12-17-flute-first-screen-focus-design.md`, "Clearing"): the whole tune empties through
  `open` (the line, the piano, the key signature, the pickup, the marks; the beat and the speed stay), refused while a key is held.
- **`removePiano`** (the same day): the piano alone empties through `piano(part)`, all else kept; false when there was none.
- **The piano's keys** (since stage 2 of the piano, 2026-12-09; `../../ui/flute/CLAUDE.md`, "Writing the piano"): `PianoWriter`
  stands beside `ScoreWriter` with the flute's rules for a hold (its constants, `HoldLength` and its result types, never a
  second copy of the numbers; `PianoWriterTest` feeds both writers the same presses and finds the same lengths), and
  `PianoKeys` names what a key writes (octaves 2 to 5, a hand by pitch). **One owner of the tune**: it reads the part from
  `ScoreWriter.score` and writes it through `ScoreWriter.piano(part)`, the one method `ScoreWriter` gained for it (with `opened`, below), and keeps
  no copy, so a book opened under it is never written over; when the part it finds is not the one it last saw (by
  identity), or another book was opened (`ScoreWriter.opened`, since 2026-12-10: every empty piano is `PianoPart.EMPTY`, so
  two books with none look alike), it drops its held key, chosen step, sign and rejoin window first, and puts its caret at
  the end.
  **The flute's caret and keys** (since 2026-12-15, spec `2026-12-15-piano-caret-design.md`; the user: "piano or flute notes
  lines should behave exactly same"): `PianoWriter.caret`, a place between the part's steps, kept by the start of the step
  before it (a caret at the end is always the end), never saved; the taps' table is `CaretTaps.tap`, which both writers
  call (`tapStep`, which a bar line's tap is given the index of the step before it). A key writes at the caret's time (the start of the step after it, the part's end at the end) or in the chosen step's
  place, and the caret stands right after what it wrote from the press on (the choice ends when the key is let go, the
  caret staying after the step); the rest key beside a silence makes that silence longer (`PianoHeld.base`); 🧽 erases the
  chosen step, and the choice with it, or the step before the caret, and **one rule says what moves** (`PianoWriter`'s private
  `changed`, and no other code): every note struck where the change ends or later moves by the time it added or took, and
  the part's end with it; a note struck before keeps its start and its length (a note ringing across the caret too), but a
  silence cuts one still sounding where it begins, and `PianoPart.of` cuts a note where its key in its hand is struck again
  (`PianoStepChangeTest`'s random walk). Every length a hold grows to is worked out from the part as it was at the press
  (`Hold`), never from the last length, so a length that comes round puts every later note back, and a bounce goes on from
  that part. The cap counts the steps a press actually adds (a silence made longer adds none; a chosen step is changed at the
  cap). Nothing begins at `PianoPart.LIMIT` (1,200 quarters) or past it: there a key sounds and adds nothing, and in the
  middle (the caret before the end, or a step chosen) so does one when the last strike plus the hold's top reaches the limit
  or the end plus the top would pass `PianoPart.LATEST_END`, so everything the keys write reads back from the book as
  written (`PianoBookTest`, near the limit). `ScoreWriter`'s own rules did not change for it.
