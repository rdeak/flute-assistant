# The rules, a package each

Moved word for word from the root CLAUDE.md on 2026-12-24, so it loads only when needed. The layers are in its "Architecture".

  Since 2026-11-26 the flute's tune is a score, MusicXML's structure, with packages by ability: `domain/score` (the
  score, its line of what sounds and `Duration`), `domain/engrave` (the book's rules), `domain/perform` (Play's
  timing) and `domain/edit` (the keys); `domain/flute` keeps the flute's own rules (Your turn, the songbook). Since
  2026-12-02 `domain/scales` spells a scale or arpeggio by letters (the website's scale files are written from it, and since
  2026-12-03 the notes tab's scales game plays from it, every shape it writes since 2026-12-04: the chromatic scales and the
  sevenths too, which `domain/notes/ScaleItem` lists beside the keys). Since 2026-12-08 a score can carry a piano part,
  heard in Play only (spec `docs/superpowers/specs/2026-12-08-flute-piano-design.md`): `domain/score/PianoPart` (its own
  time, 48 ticks a quarter), `domain/perform/Performance` (one timetable for both parts) and `domain/engrave/PianoPage`
  (what its card draws); its sound is `audio/flute/PianoSynth`, in the flute's stream. Since 2026-12-09 (stage 2) the child
  writes it with the flute's keys under two instrument tabs, 🪈 and 🎹 (a 🪈 | 🎹 toggle until 2026-12-11): `domain/edit/PianoWriter` (beside `ScoreWriter`, which stays the
  tune's one owner) and the writing stage `ui/flute/PianoWriting`.
