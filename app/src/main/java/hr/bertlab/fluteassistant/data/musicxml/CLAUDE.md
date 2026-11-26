# MusicXML

A score as MusicXML 4.0 text and back (spec `2026-11-26-musicxml-score-model-design.md`, "The file"): `MusicXmlWriter`,
`MusicXmlReader` (Android's own pull parser; on the JVM tests kxml2, the same parser), `MusicXmlNames` for the words of
both. A book on the phone is one of these files (`../books/CLAUDE.md`), and the next stages open files from elsewhere.

What must not be broken:

- **The writer's bytes are the same everywhere**: written by hand, two-space indents, `\n`, a last newline, no date, no
  DOCTYPE (a reader may try to fetch it). The same score gives the same file on the JVM and on a phone
  (`MusicXmlOnDeviceTest`; `MusicXmlTest` pins a golden file), so a book's file changes only when the tune does.
- Every file the writer makes is valid against the MusicXML 4.0 schema: `MusicXmlTest` checks it with the schema
  files in `app/src/test/resources/musicxml/schema/` (test resources only, never in the app; their licence: the
  `README.md` there).
- Every score the writer makes reads back as it was (`MusicXmlTest`, random scores). The reader is lenient: it skips
  what the app has no use for (chords, grace notes, values it has no `NoteValue` for), never fetches anything, and
  sends what it read through `Engraver.regular`, so a file from elsewhere is always a score the app could have
  written; text that is not XML or holds no part, and whatever else the parser trips on, is a `MusicXmlException`. A
  number that is not finite (`NaN`) is read as none, and a speed is brought onto the knob's ring (40 to 200).
- `<duration>` is the only place a `Duration`'s divisions are written; `<divisions>` is always 4.
