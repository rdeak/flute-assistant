# The score

The child's tune as the page prints it, MusicXML's structure (since 2026-11-26, spec
`docs/superpowers/specs/2026-11-26-musicxml-score-model-design.md`, "The model" and "The line"): a `Score` is its time
signature, its tempo and its `Measure`s of written `Note`s (`Pitched` or `Rest`, each one `NoteValue` long, with its
ties, slur marks, beams, sign and breath), and `Score.line` is what sounds, read from them once per score. Plain Kotlin,
no Android import. What the flute tab does with it is in `../../ui/flute/CLAUDE.md`.

What must not be broken:

- **The line is always in order** (`Line.order`): a note tied on is one `Sounding` for its whole length, rests side by
  side are one `Silence`, a breath never opens a tune and never stands beside another. Reading a score, a slur ends at
  a rest and at a breath, as the app writes slurs (the final review of 2026-11-26), so a change written from its bar
  gives back the line it was given, a file's score too (`EngraverReplaceTest`). The keys, Play, Your turn, the
  staff's steps and the covers all count a step as one line item; nothing reads the written notes for that.
- **A written length is a `Duration`, never a bare number** (MusicXML's `<duration>`, four divisions to the quarter, a
  sixteenth one). `.divisions` is read only in `Duration.kt`, `data/musicxml` and tests; anything else that needs a
  number asks in a named unit (`length / Duration.SIXTEENTH`, `.quarters`, `.halfBeats`). Milliseconds come only from
  a pulse (`Pulse.ms`).
- A `Score` is a value: a change makes a new one (`Engraver.replace`, `../engrave/CLAUDE.md`), and the measures before
  the change are the same objects.
- **A key signature and a pickup** (since stage 2, spec `2026-11-26-musicxml-tunes-in-design.md`, section 3): a
  `Score` has a `key` (`KeySignature`, fifths: −7 to 7 since 2026-12-02, −2 to 3 before, `KeySignature.WRITTEN`; only a file brings one) and a `pickup`, the
  length of a short first bar (`Duration.ZERO` for none, else more than nothing and less than a bar). `Score.startAt` is
  how far into a bar the tune starts: Play and Your turn count their clicks from there, so the first click after a
  pickup falls on the next bar's one. A score with neither is the score of before, to the byte and the millisecond.
- **Repeats are written out, never kept** (`Repeats`, since stage 2): `Repeats.order` walks a file's bars as a player
  reads them (repeat signs, numbered endings, D.C. al Fine; null for D.S., segno or coda), and `laidOut` joins the bar
  before a repeat and the pickup it goes back to into one bar (its `joined` hands the second of the two over with
  where it now begins in the bar, so the file reader can split its own rests from there). A walk is cut at `MAX_BARS` + 1, so no file loops it;
  an ending of several bars is one passage until its repeat sign (`RepeatsTest`, the Fife Book's Birdie Song).
- **A piano part beside the flute's** (since 2026-12-08, spec `2026-12-08-flute-piano-design.md`, "The piano part"):
  `Score.piano`, a `PianoPart` (`PianoPart.EMPTY` by default). It is what sounds, timed notes (`PianoNote`: a `Pitch`,
  its `start` and `length`, its `Hand`, `UPPER` or `LOWER`) and the part's `end`, in its own time, `PianoTime`, 48 ticks
  to the quarter (`PER_QUARTER`), from where the flute's line starts (`Score.startAt`). A `Duration` turns into it
  exactly (`PianoTime.of`); `Duration` did not change for it. It is a list beside the flute's measures, never a second
  `Score` (the spec's choice: chords, voices and triplets would reach the flute's score, engraver, keys and Listen to
  me). Only `PianoPart.of` makes one: A0 to C8, and one hand never holds one key twice (the earlier note is cut where the
  later begins). Its limits in time are `PianoPart`'s since 2026-12-10, kept by the reader and the keys alike: nothing begins
  at `LIMIT` (1,200 quarters) or past it, and nothing ends past `LATEST_END` (64 quarters on), so Play's rest after the
  flute stays one item Compose can lay out (`PianoTailWidthTest`). Its steps (`PianoStep`) are worked out from the notes, never stored. A part with no note but an end is
  a silence, not empty. **Every change to the flute's line carries it over** (`PianoCarriedTest`: every key, a new beat,
  a file's check, a book's reading, the flute's line wiped). `Score.isEmpty` (and `Book.isEmpty`) is true only when both
  parts are: code that asks whether the flute has notes reads `measures` or `line` (`MusicXmlWriter`'s pickup). A score
  with no piano is the score of before, to the byte and the millisecond.
- **Marks** (since 2026-12-09, spec `2026-12-09-flute-marks-and-dynamics-design.md`): a written note and a rest carry
  `Marks` (`Marks.kt`: articulations, a fermata, the loudness and the hairpin that start there; a rest's never have
  articulations, a breath has none), and so does the line item they make (`Sounding`, `Silence`), because the keys change
  the line and the engraver writes the score from it. `Line.of`: an item's articulations are its pieces' together, its
  fermata any piece's, its loudness and hairpin its first piece's; one on a later piece goes to the next item that
  begins unless it has its own, and at the tune's end is dropped. `Line.order`: two items joined keep the first's marks and
  take what it lacks from the second (`Marks.joinedWith`: the first's articulations, either's fermata). A hairpin has no
  end of its own: it runs to the next item with a loudness or a hairpin, else to the end. `Marks.NONE` is the default
  everywhere, so a tune with no mark is every type, equality and engraved measure of before (`EngraverMarksTest`).
- Tests write tunes with `TestLines.kt` (`androidTest/.../domain/score`, compiled into the JVM tests too): `n(midi,
  sixteenths)`, `s(sixteenths)`, `score(...)` (with a `key` and a `pickup` since stage 2), `randomScore`, and `Duration.sixteenths` for an expected number.
