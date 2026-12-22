# Scales

`ScaleNotes` turns a `Scale` (tonic, major or a minor's form, span, shape) into its written notes, up and back with the
top note once (since 2026-12-02; Grades 3-5 since 2026-12-03, specs `docs/superpowers/specs/2026-12-02-library-scales-design.md`
and `2026-12-02-library-scales-grades-3-5-design.md`). The shapes: a scale, an arpeggio, a chromatic scale, a dominant
seventh (from the key's dominant, resolving to its tonic) and a diminished seventh (E♭ G♭ A C on E♭). `keyFor` is the
key a file is written under (none for a chromatic scale or a diminished seventh). Plain Kotlin, tested in `ScaleNotesTest`.

What must not be broken:

- A scale, an arpeggio and a seventh are spelled by letters, every step the next letter, so E minor's harmonic form has
  D♯, E♭ major A♭ and F♯ minor E♯; never build their notes with `Pitch.of`, the app's one spelling for a sound.
- A chromatic scale goes up in sharps and down in flats, its tonic keeping its own name at every octave (C♯, never D♭, on
  C♯). Its `sharp` and `flat` ask `Pitch.of` only for a black note's white neighbor, which has one spelling.
- A diminished seventh whose letters would need a double sign (on C♯: F𝄪) is refused, as is a seventh over a twelfth:
  nothing is written wrong. Grades 6 to 8 will need the strict spellings first.

The website's scale files are written from it (`LibraryScales` in the JVM tests), and the notes tab's scales game uses it since
2026-12-03: `domain/notes/ScaleGame` waits for each note of `ScaleNotes.of` for the `Scale` of the sticker she tapped, and the staff's key
signature is `ScaleNotes.keyFor`. Since 2026-12-04 the game asks every shape (spec
`docs/superpowers/specs/2026-12-04-scales-lighter-pick-design.md`): a key's scale and arpeggio (`ScaleKey.tonicFor(span)` the tonic),
the chromatic scales from G4, D4, C♯4 and F4, the dominant sevenths in G4, A4 and B♭4 and the diminished seventh on E♭4, each a
`ScaleItem` (`domain/notes/ScaleItem.kt`) whose `scale(span, form)` names the `Scale`, its range the choice's (`ScaleChoice.rangeOf`).
A seventh there goes one octave or two, never over a twelfth, so the game never asks a seventh this refuses; a chromatic scale and a
seventh are asked in `Mode.MAJOR`, as the website's files write them. So a change here changes what a round asks of the child, and a
round recorded before it replays today's notes (`ScaleSession.NOTES` says so; `domain/notes/CLAUDE.md`).
Name no exam board here or in the code: the repository is public.
