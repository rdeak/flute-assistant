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
- Tests write tunes with `TestLines.kt` (`androidTest/.../domain/score`, compiled into the JVM tests too): `n(midi,
  sixteenths)`, `s(sixteenths)`, `score(...)` (with a `key` and a `pickup` since stage 2), `randomScore`, and `Duration.sixteenths` for an expected number.
