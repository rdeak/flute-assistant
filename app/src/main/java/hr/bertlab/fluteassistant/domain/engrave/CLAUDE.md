# The engraver

How a line becomes bars, as the child's book prints them (spec `2026-11-26-musicxml-score-model-design.md`, "The book's
rules"; moved from `Bars` on 2026-11-26). `Engraver` writes; `StaffLine` reads what it wrote for the staff to draw. Plain
Kotlin, no Android import. The staff itself is `../../ui/flute/TuneStaff.kt`; read `../../ui/flute/DESIGN.md`'s second
paragraph before changing how a bar looks.

What must not be broken:

- **Every rule is in `Engraver`, and `StaffLine.of` applies none**: it walks the score's measures and gives each line
  item its pieces, signs, beams, slurs and bar lines exactly as written. A score read from a file is drawn as it was
  written; only `Engraver.regular` writes one again, when it is not one the app could have written.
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
