---
paths:
  - "app/src/main/java/hr/bertlab/fluteassistant/ui/flute/FluteViewModel.kt"
  - "app/src/main/java/hr/bertlab/fluteassistant/ui/flute/FluteUiState.kt"
  - "app/src/main/java/hr/bertlab/fluteassistant/ui/flute/FluteScreen.kt"
  - "app/src/main/java/hr/bertlab/fluteassistant/ui/flute/FluteFirstScreen.kt"
  - "app/src/main/java/hr/bertlab/fluteassistant/ui/flute/FlutePage.kt"
  - "app/src/main/java/hr/bertlab/fluteassistant/ui/flute/FluteSideways.kt"
  - "app/src/main/java/hr/bertlab/fluteassistant/ui/flute/TuneStaff.kt"
  - "app/src/main/java/hr/bertlab/fluteassistant/ui/flute/StaffGeometry.kt"
  - "app/src/main/java/hr/bertlab/fluteassistant/ui/flute/PageGeometry.kt"
  - "app/src/main/java/hr/bertlab/fluteassistant/ui/flute/StaffDrawing.kt"
  - "app/src/main/java/hr/bertlab/fluteassistant/ui/flute/StaffTaps.kt"
  - "app/src/main/java/hr/bertlab/fluteassistant/ui/flute/Piano*.kt"
  - "app/src/main/java/hr/bertlab/fluteassistant/ui/flute/InstrumentTabs.kt"
  - "app/src/main/java/hr/bertlab/fluteassistant/ui/flute/PartCorner.kt"
  - "app/src/main/java/hr/bertlab/fluteassistant/ui/flute/PageChip.kt"
---

# The flute: the piano beside it

Moved word for word from `ui/flute/CLAUDE.md` on 2026-12-24, so it loads only with the code it is about. `DESIGN.md`,
`SONGBOOK.md` and `../CLAUDE.md` here are the ones seen from `ui/flute/`; what to read there first is that
file's "Read first" table. A rule named in quotes and not found below is in `ui/flute/CLAUDE.md`
or in one of the other `flute-*.md` files here.

In this file: "A piano beside the flute, heard in Play only", "The piano folded", "Writing the piano".

- **A piano beside the flute, heard in Play only** (since 2026-12-08, stage 1 "Hear it"; the user: "add piano
  accompaniment", "it should be only on play view on flute tab"; spec
  `docs/superpowers/specs/2026-12-08-flute-piano-design.md`, `DESIGN.md`, "The piano in Play"). A file brings one, and
  since stage 2 the child writes it (the next rule); the two stages are released together. A tune with no piano note is
  as before: Play's times to the ms and its book file to the byte (`playScore` stays null; `PerformanceTest`,
  `PianoBookTest`, `FlutePianoTest`); its Play and Listen to me screens changed with every tune's at stage 3 of the
  redesign of 2026-12-10, on purpose (that spec's "What changes in the docs"). Play has one line: the count-in, `Performance`, `Playing`'s
  indices and the staff read Play's score (`playScore`: with a piano that goes on past the flute, a rest to its end, never
  saved), and the writer, the saving and `flute.play`'s notes read the child's score; it waits for each moment by
  `playClock` from the tune's start and sends a moment's asks together (`FluteTonePlayer.play`). The first screen's page
  draws that line at rest too (`FluteUiState.pageScore`, since 2026-12-16; `DESIGN.md`, "The piano in Play"): the piano's
  lines are laid along the flute's row, and at rest a tune of only a piano drew them empty and an outro's notes stood at the
  flute's end. So a tune of only a piano shows the flute's rest at rest, not the empty slot's words (the user's yes,
  2026-12-17); the rest is the page's alone (writing, the keys and the flags read the child's line, and the child's place is
  kept on it: `TuneStaff`'s `placeLine`), and it chooses no part ("A part of the tune", **Choosing**). Listen to me has no
  piano: it never asks for a piano note, `hush()` silences the piano before the microphone opens, and a tune of only a
  piano cannot start it. Its screen is a flute-only tune's (`FluteUiState.pageHasPiano`, since 2026-12-11, on its side since stage 5; the user:
  "listen to me does not have piano, only flute is on that view", "piano would make listen checks very hard"): no piano
  lines, divider or corner picture, the flute's part at the flute-alone size and place. Upright, in Play with the piano open (`isPlaying` and `showsPiano`; folded, the next rule's strip) (since stage 3 of 2026-12-10; two cards, `PianoCard`, before): the first
  screen's page, the flute's half over the piano's at the page's size, the corner pictures the nap keys (`PartCorner`'s
  key, 40 dp), the divider on the band between, the run's words over the page in the knob's and the tab's place, Stop where
  Play was. On its side the same page since stage 5 (the piano's lines what they need, `PianoGeometry.sidewaysHeight`, and
  the corner pictures and nap keys in a 40 dp gutter left of both parts, `PageGeometry.GUTTER`), and Stop fills the column;
  the piano's clefs and time figures are drawn smaller there where the page is small (`PianoGeometry.signGap`, since
  2026-12-22: the figures stand at the flute's place for them, which shrinks with the page, while the piano's lines never
  stand under 7.5 dp apart, so clefs sized by the lines stood under the figures, by 5.6 dp at 0.38; upright and on the
  writing stage they keep their size, `the piano's clefs and figures keep their size wherever the page is upright`).
  Wherever the piano's lines are drawn, a chord's heads and signs stand in columns (`ChordShape`, since 2026-12-22: two
  heads on one place side by side, the second right of the first whatever the stem (the user's pick B from the app's
  pictures of both looks: never left of a stem down, where it pushed the chord's sign onto the chord before), signs whose
  ink would meet in columns as far apart as the room before the chord lets
  them, back to the chord before it in its hand, the row's start or the bar line before it, `PianoDrawing.signRoom`; one column, and one head drawn on another, before; `DESIGN.md`, "The piano in Play").
  On its side, until stage 5, no piano was drawn, the knob and the book stayed, and two picture keys (`InstrumentKey`) stood over Stop. The
  pictures stand still, no ring and no hop (the user, 2026-12-09: "maybe animation of instruments is distracting"); a tap on
  one puts its part to sleep (gray with 💤, silent from that moment), the one change it shows; a sleeping piano's lines fade
  in Play, the flute's never do (the child reads them; the one exception, since 2026-12-16, is a chosen part's count-in, whose
  veil fades the steps before the part on both parts until beat one: "A part of the tune"), and the piano's step is lit only
  while it is awake: since 2026-12-15 it
  stands on the lit rectangle as the flute's playing note does, a silence too, with its heads in their letters' colors and no ring
  (`PianoLit`, `DESIGN.md`, "The piano in Play"; its room is the flute step's, never over a bar line or a breath between steps (a head flush right there can touch the
  line with its own reach), and the
  rests drawn while it lasts are held in it; a step whose heads the page leaves out lights nothing). A nap lasts while its Play runs: Stop or
  the tune's end wakes both parts (`ended`), a tap with no Play naps nothing, and it is never stored (but under the robot's help the tune starts again
  at its end and what sleeps sleeps on, `helping`, since 2026-12-23) (since 2026-12-12, the user's
  ok, "so the first screen tells the truth about the next Play"; it stayed through Stop until then and ended with another book or
  a placed file). The first screen at rest shows both awake (the user, the same day: "first view can't show disabled state"):
  `PartCorner`'s flat picture has no asleep look, and the piano's lines fade in Play alone. The nap keys stand on the page, under its swipe, which moves the row through a hold of its own
  (`PageSwipe`, the same day; the user: "button is often unresponsive during the play"): while the tune runs it counts only its
  own moves as the row scrolling (at rest the row's too, so a finger still stops a fling and opens nothing). Handed the row's
  own state, the swipe took a finger's down whenever the row moved, the animal's slide of every click included, and a key
  lost the tap. Do not hand it the row's state again (`FluteDuetTest`, the taps in a slide). The flute's volume is fixed for the whole Play by whether the tune
  has a piano (`DUET_VOLUME`), never by a nap. No word or number on the screen: each picture is a switch to a screen
  reader ("Flute", "Piano"), and the piano's lines say nothing. Turned down, do not bring back: picture chords, a piano
  the app makes up, a ring or a hop on the picture keys, and the robot and bear friends (the user: "on play I don't like how is communicated what is flute
  and piano").
- **The piano folded** (since 2026-12-17; spec `docs/superpowers/specs/2026-12-17-flute-first-screen-focus-design.md`, picks
  A, B and Q1; plan `docs/superpowers/plans/2026-12-17-flute-first-screen-focus.md`; `DESIGN.md`, "The flute the focus (2026-12-17)"). The
  first screen opens with a tune's piano folded (`FluteUiState.pianoOpen` false), every time: another slot, a file put into
  the open slot, another tab and a write that leaves no piano note (`save()`, so a first piano written again comes back
  folded) fold it again, silently, and it is never stored; Play, Stop, writing and back, the speed
  panel, a new beat, a turn and a refused file keep it (`FluteViewModel.foldQuietly`, plan call P4). Three names, never one
  for another: `pageHasPiano` (the tune has a piano and Listen to me is not running: the page draws Play's line,
  `pageScore`), `showsPiano` (that and open: the piano's lines, the divider, the duet's branch and sizes) and `pianoFolded`
  (that and folded: the strip). **The strip** (`PianoFoldStrip`): where the dashed 🎹 ＋ stands on a flute-only tune's page,
  `PIANO_STRIP` tall, a solid outline in the card's border color (dashed means "add"); the piano's picture, a glimpse of its
  lines (`PianoGlimpse`: `PianoStaff` on the page's own row and list, shrunk to 36 dp at 0.7, so the piano under the flute's
  own place: plan call P2; it must not look asleep) and ▾. At rest one button, "Show the piano" / "Prikaži klavir": a tap
  opens the piano (`openPiano`, `flute.piano_open`) and never writing; a hold's lift opens it too (`PartTouch.ownTap`, as
  the 🎹 ＋ strip's). In Play its picture is the piano's nap key (spec's overturned rule 5) and ▾'s room stays blank; the
  flute's nap key stands at its part's top left, as in a duet; at rest a folded page shows no 🪈 picture. **▴** (`FoldKey`):
  a 28 dp chip at the open band's right end on the divider, 48 to the touch, "Fold the piano" / "Sakrij klavir"
  (`foldPiano`, `flute.piano_fold`); drawn after the piano's half, so its taps are its own, and the page's watcher of
  fingers leaves its whole touch box alone (`PartTouch.fold`, as the ✕'s): a hold on it, 10 dp into either part too, is its
  tap at the lift, never a part chosen (the final review of stage 1; the plan's call P3, a hold there doing nothing, gave
  way: it chose a part in the touch box's overhang, and ▾ in the strip already took a hold's lift). ▾ and ▴ hide while a tune
  runs: a run keeps the fold it started with. Listen to me shows neither. A tune of only a piano folds too, the flute's rest
  over the strip. The dashed 🎹 ＋ stays for a tune with no piano note and still opens writing on the piano. Overturned that
  day: the words' place in the names room (2026-12-15), the piano's lines on the first screen at rest (2026-12-10), the
  strip's tap opening writing for a piano with notes, and the piano's corner picture as its nap key while folded.
- **Writing the piano** (since stage 2, 2026-12-09; the user: "user don't see toggle in top right corner"; the spec's "Writing
  it (stage 2)", `DESIGN.md`, "Writing the piano"). The one new control is two pictures, no word: upright, since stage 5 of the
  redesign (2026-12-11; the user: "display instruments as tabs"), the instrument tabs (`InstrumentTabs`), each the tune's tab's
  shape (`PageTab`), on the writing card's top edge at its start, the chosen one joined to the card and the other behind its
  outline, on its side too since Task 16 of that stage (the 🪈 | 🎹 toggle, `PartToggle`, stood at the writing stage's top
  right until then); never while the tune runs; to a screen reader two buttons, "Write the flute" and "Write the piano", the
  chosen one selected. 🪈 at start, kept through Play, Listen to me and the books, never stored.
  A change (`onPart`) silences a tapped note, ends a held key, lets a chosen step go and drops a waiting ♯♭ or ⌒ (reason
  `part`). The tabs stand over the box, upright and on its side, so nothing in it keeps clear of them (on its side the
  staff stood lower, or smaller, under the toggle until stage 5: `Fit.drop`, `belowToggle`). With 🎹: octave pills C2–B2 to C5–B5 (C3–B3 first, the flute's octave kept apart), no
  ⌒ or 😮‍💨, and the letters, ♯♭, 💤 and 🧽 keep the flute's rules (lengths and their round, pace, newest key, rejoin,
  200 steps; and nothing begins past 1,200 quarters, `PianoPart.MAX_QUARTERS`, which the book's reader keeps no note
  past); a note is written at the caret (at the end while nothing was tapped), from c¹ up on the upper line. A press goes to
  the chosen part's writer, a release to the writer that holds the key. **One owner**: `PianoWriter` reads and writes the part
  through `ScoreWriter` (`piano(part)`)
  and keeps no copy; every piano change goes through `save()`. The piano has the flute's caret, taps and rules since 2026-12-15
  (the rule that moves the notes after a change, the sponge and the words: "The caret and choosing a step", "The 🎹 stage"); the
  flute's 🧽 never wipes the piano, and a held 🧽 erases only in the part its hold began under (`onEraseLast(part)`). A piano
  key let go of rings `HOLD_REJOIN_MS` out before it stops, so a bounce is one sound struck once; whatever takes the sound
  stops it at once (`pianoRinging`). The stage (`PianoWriting`) is in the flute's box, so no key moves; its lines are drawn
  by Play's card's code, nothing left out (`minApart` 0); the piano's steps set the spacing (never under 29 dp a step). It is
  one `LazyRow` of pieces at most a bar wide, never one wide node, and the canvas draws only what is in view (a file's
  piano can be 140,000 dp). The row's place is the flute's writing staff's rule (`WritingRowPlace`, `WritingSeen`: a text
  editor's, "The caret and choosing a step"); the stage takes the flute's caret layer and lit rectangle, never a column of its
  own. Turned down, do not bring back: a bear among the tools' keys, one picture before the lines that turns into the other.
