---
paths:
  - "app/src/main/res/values*/**"
  - "app/src/main/java/hr/bertlab/fluteassistant/ui/common/Labels.kt"
  - "app/src/main/java/hr/bertlab/fluteassistant/domain/tuner/NoteSpelling.kt"
  - "app/src/*/java/hr/bertlab/fluteassistant/ui/common/Labels*Test.kt"
---

# Strings and note names

Moved word for word from the root CLAUDE.md on 2026-12-24, so it loads only when needed.

Every user-visible string is a resource in `values/strings.xml` and in each of the five other languages' files
(`values-hr`, `-de`, `-es`, `-it`, `-fr`; since 2026-12-17 the four new ones, spec
`docs/superpowers/specs/2026-12-17-four-more-languages-design.md`, their okayed words in the `-glossaries.md` beside it). A
new string goes into all six. Domain enums stay language-free; `ui/common/Labels.kt` maps them to
string resources and builds note names from the `note_names_natural`/`_sharp`/`_flat` arrays, a name per letter, as long as
the language makes it: Croatian and German the letters with the H / B convention (cis, es), Spanish, Italian and French fixed
do (Do Re Mi Fa Sol La Si, French Ré). The octave figure follows one of three systems (`note_octave_system`): scientific in
English (middle C is C4), Helmholtz in Croatian and German (c¹), Franco-Belgian in the fixed-do three (Do³). A step, bubble or
bead too narrow for a long name widens for it (the user's pick B, 2026-12-17; `ui/flute/CLAUDE.md`). One spelling for what the app makes since 2026-11-16 (`domain/tuner/NoteSpelling`: its keys, the
tuner, the games, the Fingers tab): C♯ E♭ F♯ G♯ B♭ (cis es fis gis b), a sharp on the letter below and a flat on the
letter above, in that letter's color. A written note from a file keeps its own spelling (since 2026-12-02, the user's
yes to rewording this rule; spec `docs/superpowers/specs/2026-12-02-file-spelling-reading-design.md`): D♯ is "D♯" /
"dis" in D's color, named from the same arrays (`Labels.kt`'s `Pitch` functions; a sound is named through them too, as its one spelling writes it). Every language addresses the child in the informal singular (ti, du, tú, tu).
