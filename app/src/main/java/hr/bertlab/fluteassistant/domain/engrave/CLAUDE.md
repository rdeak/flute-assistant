# The engraver

How a line becomes bars, as the child's book prints them (spec `2026-11-26-musicxml-score-model-design.md`, "The book's
rules"; moved from `Bars` on 2026-11-26). `Engraver` writes; `StaffLine` reads what it wrote for the staff to draw. Plain
Kotlin, no Android import. The staff itself is `../../ui/flute/TuneStaff.kt`; read `../../ui/flute/DESIGN.md`'s second
paragraph before changing how a bar looks.

What must not be broken:

- **Every rule is in `Engraver`, and `StaffLine.of` applies none**: it walks the score's measures and gives each line
  item its pieces, signs, beams, slurs and bar lines exactly as written. A score read from a file is drawn as it was
  written; only `Engraver.regular` writes one again, when it is not one the app could have written.
  `LineMark.Step.nameRoom` (since 2026-12-17) is the screen's, not a rule: the room the flute's staff gives a name wider than
  its step (`ui/flute/NameRooms.kt`); `StaffLine.of` writes 0, and nothing here reads it.
- **A change rewrites only from its bar** (`Engraver.replace`): from the bar where the item before the first change
  begins, walked back over any tie or silence that runs across a bar line; every measure before it stays the same
  object. `EngraverReplaceTest` checks it against writing the whole line again, over random tunes.
- The book's three rules (R1a, R1b, R2, the user's "update rules as suggested", 2026-11-26) are for notes in x/4 only;
  rests keep the rules before them. Change a rule only at the user's word, and pin it with a bar of the book in
  `BookRulesTest`.
- A black note carries its sign every time; a white note after one on its place gets a natural (`EngraverTest`).
  Under a key signature (since stage 2) the same rule, counted from the key: a sign is written when the note's alter
  is not the key's for its letter, or when the last sign on its place in the bar was for another alter (`signFor`):
  more than a printed book, never wrong. A tune under no key is written as before. `signsInOneBar` (since 2026-12-03)
  is the same `signFor` over one fresh bar, for the notes tab's scales game, whose staff has no bar lines: a natural
  follows a sign on its place for the whole round, and a sign is the round's, never the visible window's.
- **A pickup is the first bar's length** (since stage 2): `write` keeps one only when it is more than nothing and less
  than a bar, and never longer than the line (a line ending inside it has as pickup what it holds), so a book reads
  back as saved; the bars after it are counted from its end (`measures(…, startAt)`), beams too. `replace` keeps the
  key and the pickup, and writes the whole tune again when a change leaves the line ending inside the pickup's bar.
- **`adopt` makes a file's score one the app writes** (`OpenedFile.check`, `domain/flute`): each bar's notes keep
  their values; a tie stays only onto the next note of its sound with no breath, and that note is written as the one it goes on
  from (a file's G♯ tied to A♭ is one G♯, since 2026-12-02); a note is slurred when a slur was open
  and the note before is another pitch with no breath (a rest ends a slur); the slur marks, signs and beams are then
  the app's; breath marks stay; a pickup stays only when it is the first bar's length and shorter than a bar.
  `rests` writes a silence as the app writes rests (a file's whole-bar rest, a `forward`), from where it stands in its
  bar, which the caller must know: a pickup's measure begins `Score.startAt` into the bar (`data/musicxml/CLAUDE.md`).
  A part ends within its bar: `piecesOf` refuses one that would not (`IllegalArgumentException`, the review of
  2026-11-28), where its walk never ended.
- **Marks go where a book prints them** (since 2026-12-09, `Marks.onPiece`): `measures` puts an item's articulations,
  loudness and hairpin on its first written piece and its fermata on its last, and no other piece any; `adopt` reads a
  file's marks into items as `Line.of` does and puts them back the same way, so the staff (which reads an item's marks at
  its first and last head) and the first `replace` agree. A line with none is written as before (`EngraverMarksTest`).
- **Whatever makes a new `Score` from an old one carries its `piano`** (since 2026-12-08; `PianoCarriedTest`). `write`
  makes a score with no piano, so its callers copy it over (`replace`, `regular`, `ScoreWriter`'s new beat); `adopt` and
  `ScoreWriter`'s wiped line hand it to the new `Score` themselves. A new caller of `write` must copy it too.
- **`PianoPage` is what Play's piano card draws** (since 2026-12-08, spec `2026-12-08-flute-piano-design.md`, "What
  fits"): the flute's line alone sets the spacing, and a piano moment stands under the flute's place for it. For each
  hand, the spec's three rules: (1) moments are taken strongest first (a bar's start, the beats, the half beats, then from
  the left), each drawn only `MIN_APART` (12 dp) or more from every one already drawn; (2) of more than three notes at a
  moment, the lowest and the highest are drawn; (3) a note more than three ledger lines off its staff is not drawn
  (`LOWEST_PLACE`, `HIGHEST_PLACE`). Rules 3 and 2 come first, so a moment with nothing left to draw takes no place. A
  note held over a bar line is a head in each bar it sounds in, the book's way (since 2026-12-09): a piece of its length
  in that bar, tied in (`PianoChord.tiedIn`). In rule 1 a moment of tied heads only comes after every other, so a held
  note never pushes a struck one out; a head tied in from a head not drawn is drawn as struck (its sign, lit), since a
  tie from nothing would read as another note. A
  hand silent for a bar has a whole-bar rest, always drawn; a shorter silence of both hands has its rests, written by
  `rests` on the sixteenths (one rest rule app-wide), each a moment of its hand in rule 1. The piano's writing stage (since
  stage 2, 2026-12-09) draws the same page with `minApart` 0, on its own spacing, so rule 1 leaves nothing out there; Play
  keeps `MIN_APART`, the default.
