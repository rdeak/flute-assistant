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
