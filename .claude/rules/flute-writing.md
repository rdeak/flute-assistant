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
  - "app/src/main/java/hr/bertlab/fluteassistant/ui/flute/FluteWriting.kt"
  - "app/src/main/java/hr/bertlab/fluteassistant/ui/flute/FluteKeys.kt"
  - "app/src/main/java/hr/bertlab/fluteassistant/ui/flute/WritingKeysGeometry.kt"
  - "app/src/main/java/hr/bertlab/fluteassistant/ui/flute/WritingSeen.kt"
  - "app/src/main/java/hr/bertlab/fluteassistant/ui/flute/StaffCaret.kt"
  - "app/src/main/java/hr/bertlab/fluteassistant/ui/flute/StaffSlurs.kt"
  - "app/src/main/java/hr/bertlab/fluteassistant/ui/flute/SlurPath.kt"
  - "app/src/main/java/hr/bertlab/fluteassistant/ui/flute/StickerKeys.kt"
  - "app/src/main/java/hr/bertlab/fluteassistant/ui/flute/StaffStickers.kt"
  - "app/src/main/java/hr/bertlab/fluteassistant/ui/flute/InstrumentTabs.kt"
  - "app/src/main/java/hr/bertlab/fluteassistant/ui/flute/PianoWriting.kt"
  - "app/src/main/java/hr/bertlab/fluteassistant/ui/flute/PianoWritingGeometry.kt"
---

# The flute: the keys, the caret and choosing a step

Moved word for word from `ui/flute/CLAUDE.md` on 2026-12-24, so it loads only with the code it is about. `DESIGN.md`,
`SONGBOOK.md` and `../CLAUDE.md` here are the ones seen from `ui/flute/`; what to read there first is that
file's "Read first" table. A rule named in quotes and not found below is in `ui/flute/CLAUDE.md`
or in one of the other `flute-*.md` files here.

In this file: "Legato", "Sharps and flats", "Octaves", "The caret and choosing a step" (with "The 🎹 stage"), "The sticker key".

- Legato (the user, 2026-11-16: "legato is next thing child has learned and has notes with it"; spec
  `docs/superpowers/specs/2026-11-16-flute-legato-design.md`, `DESIGN.md`, "Legato"): the ⌒ key, left of 💤, joins the
  next note pressed to the step before the caret, the last one at the end (`Sounding.slurred`, a slur or a tie in the file),
  one tap per pair; a tap while a
  key is held joins the held note and must not end it. A second tap, 💤, 😮‍💨, 🧽 (it cancels and erases nothing, and a hold of it goes no further:
  the next press erases, since 2026-12-10; `eraseLast` answers false), Play,
  Listen to me, the book, the speed panel, ✓ OK and Back on the writing screen (since 2026-12-10) and leaving the tab cancel a waiting join; it is never saved. Off (a gray key) with
  nothing to join from. A join to the same note is a tie: one sound in Play, one note to Listen to me, as is a slur to
  the same letter in another octave (`HeardAsOne`), and since 2026-11-25 one note on the staff (the user: "follow
  book approach for every note"): written as the one note a book writes for its whole length, split only at a bar line
  or by the beat, with one name, read out once. Since 2026-11-26 a tie is one step, one line item (`Line.order`): a tie
  press makes the note longer, 🧽 with nothing chosen erases it whole, Your turn judges it as one note, and a book's
  cover shows it once (the user at the gate of 2026-11-26: "Once"). Slurs to another note or octave are never merged;
  rests side by side are one silence with one 💤. Play has no gap before a joined note and glides into it.
  A note joined to another letter begun after a gap or a stop `slurStopDrop` deep gets ✂️ (`StepMark.TONGUED`) and "✂️
  Join them, no tongue"; notes not joined are not checked. The depth is measured under the quieter side of the stop
  (`NoteOnsetTracker`), so a softer joined note does not make a breath's dip a tongue's; change it only from recorded
  sessions (sweeps of `slurStopDrop`).
- Sharps and flats (the user, 2026-11-16, the notes; 2026-11-17, the key: "reduce notes to fundemental and add #
  button that allow to create all notes we have now"; spec `docs/superpowers/specs/2026-11-17-flute-calmer-design.md`,
  `DESIGN.md`, "Sharps and flats"): every semitone of the flute's range (`FluteNotes`: C4 to C7, 37, since 2026-11-18;
  C4 to C6 before); the notes game keeps `StaffNotes`, the white notes, on purpose. The ♯♭ key stands first in the
  tools' row, under C. A tap on it makes the next letter key write its black note in the app's one spelling
  (`NoteSpelling.blackOf`: C♯ E♭ F♯ G♯ B♭), in the chosen octave, one tap per note, as ⌒: while it waits the keys show
  those names (cis¹, C♯4), D and A are off (gray keys, `../CLAUDE.md`) and write nothing, and the key is down in its ring. A letter spends it; 💤
  and 😮‍💨 leave it; a second tap, 🧽 (with a waiting join, both, erasing nothing, and its hold goes no further), Play, Listen to me, the book, the
  speed panel, ✓ OK and Back on the writing screen (since 2026-12-10) and leaving the tab drop it; an octave pill leaves it; never saved. A key always reports its letter, and
  its gesture is keyed on that alone: the name changes under the finger when a press spends the sign and when a pill
  is tapped, and a finger already on D when ♯♭ is tapped holds its note on (`Held.key`; the writer goes on with a
  bounce by the key, signed or not). Do not key a key's gesture on its name, its note or its off state. The
  scrolling piano rows of 2026-11-16 and the three octave rows are gone (`DESIGN.md`, "Sharps and flats", "Octaves").
  The staff: a black note on its letter's place with its ♯ or ♭, and a ♮ on a
  white note whose place carried a ♯ or ♭ earlier in the bar (`Engraver`); a signed step is `ACCIDENTAL_ROOM` (10 dp)
  wider. Listen to me keeps exact semitones; a semitone slurred on a flute off its pitch is a step, read from the
  note heard sounding (`NoteOnsetTracker.Rules.stepFromSounding`); F fingered for F♯ on a flute 60 cents sharp reads
  as F♯ played low, ⬆️ (pitch alone cannot tell them apart): a known limit, pinned in `BeatRunTest` (in `ListenRunTest`
  until Task 12 of 2026-11-27) and left.
- Octaves (the user, 2026-11-18: "support all octave covered by fingers", and after two tests with a child and an
  adult "go with b approach (with numbers 1, 2, 3, 4) and show d1, d2, d3, d4 depending which octave is selected";
  spec `docs/superpowers/specs/2026-11-18-flute-every-octave-design.md`, Revision 3; `DESIGN.md`, "Octaves"): the
  flute writes c¹ to c⁴. The keys, top to bottom: four octave pills, each naming its notes, c¹–h¹ c²–h² c³–h³ c⁴
  (the user, the same night: "replace 1, 2, 3, 4 labels with c1-h1, c2-h2, c3-h3, and c4"; C4–B4 to C7 in English; a
  screen reader hears "Octave 1"), 48 dp tall since 2026-12-11 (upright the redesign's stage 4, on its side its stage 5; 40
  before, from 2026-11-19: the user, "very hard to read", the room taken from the staff's box) with the
  name at 22, the chosen one in the chosen color (`FluteColors.chosen`, yellow until 2026-12-01) and down; seven letter keys named for the note they write in that octave (c¹, d³;
  `FluteNotes.inOctave`, which `FluteKeys` asks for each letter), upright as tall as the writing screen leaves them
  (`WritingKeysGeometry.of`: 89 dp on the least tab, 122 on an A55 since stage 5, 94 and 127 at stage 4, never under 58, on a tablet never taller than twice
  their width), on its side, since stage 5, by the same rule as tall as the writing card beside them leaves them (138 at 360
  dp tall, 189 at 411; every key the height's, 85 and 88, before); the tools, a key's 58 tall upright (on an upright tablet their 72 and a letter key wide), in three groups by what they do since
  2026-12-11 (the redesign's layout 2, picked by the user; in the letters' columns 1 2 3, 4 5 and 7 before): ♯♭ ⌒ and the
  sticker key, 💤 😮‍💨, and 🧽 alone at the right end, a key's gap inside a group and at least 16 dp between groups, each
  tool at most 50 wide (but on an upright tablet), ♯♭ starting under C and 🧽 ending under B, the same upright and on its side; under 🎹 the flute's
  own tools leave spaces, so ♯♭, 💤 and 🧽 never move. A key
  writes exactly the note on it, and only a pill changes the octave (`ScoreWriter.chooseOctave`): it starts at 1, stays
  through Play, Listen to me and the books, and is not stored; the chosen pill again does nothing at all. In octave 4
  the keys read c⁴ to h⁴ and only c⁴ is live: the flute's range ends there. A pill acts as the finger goes down; tapped
  while a key is held it leaves that note sounding (a key is its letter), ends the rejoin window as ♯♭ does, and drops
  no waiting ♯♭ or ⌒. Play lights a letter key only while the pills show the playing note's octave
  (`FluteUiState.litLetter`). Do not hide the octave figure, work the octave out for the child (the "nearest note" and
  the ⬇ ⬆ of the first build), or split the notes over rows that move (the high-notes key of the second): both were
  tested and failed. The staff: every released number in `StaffGeometry` stands; a tune above c³ needs room over the
  box (`roomOver`, 9 dp a step, 63 at c⁴) and is drawn that much lower (`TuneStaff`'s `atStaff`). Upright, while the
  child writes, the box is the released 257 dp at every height since 2026-12-10 (`FluteWriting.kt`'s `WritingBox`; the
  redesign's call 6, the user's "go with recommendation": the letter keys take everything else, `WritingKeysGeometry`; until then the
  box took up to 63 of it, 292 on an A55, 320 from 681 dp); it never changes, so the keys never move, and a tune is drawn
  at full size unless its highest note needs more room than the box has (`restingScale`: a tune up to c⁴ at 0.80). While the tune runs it has only
  the room its highest note needs and is no taller than before (`runningScale`; upright since stage 3 the cap of the
  page's size, `PageGeometry.scale`, which the first screen draws at rest and in a run, so nothing resizes when a run
  starts, but Listen to me of a tune with a piano, a flute-only tune's page since 2026-12-11); where the running staff is drawn smaller the animal walks higher (`animalY`, the user's "b,
  higher"), never over more than 4 dp of the top note's head. On its side, while the child writes (since stage 5), the
  writing card's inside sets the scale, at most 1 or a tablet's cap (`StaffGeometry.fit`: a plain tune 0.95 at 360 dp tall
  and 1 at 411, c⁴ 0.77 and 0.93), the staff in the card's middle; the card is never under 250 dp (the piano's block,
  `PianoWritingGeometry.LEAST_BOX`, in its padding), so under 333 dp tall the screen scrolls, and the keys' column beside
  it has the pills and two rows of keys. A run on its side is the first screen's page (`PageGeometry`).
- **The caret and choosing a step** (since 2026-12-12, the user's pick C: "it's unclear where note will be added ... I think
  we should show caret similar like text editor does"; spec `docs/superpowers/specs/2026-12-12-flute-writing-caret-and-length-round-design.md`,
  `DESIGN.md`, "The caret (2026-12-12)"; choosing a step since 2026-11-24, spec `2026-11-24-flute-edit-a-note-design.md`,
  "Changing a note"). The caret is the writer's (`ScoreWriter.caret`, `domain/edit/CLAUDE.md`), a place between steps, never
  saved, at the end when writing opens, another book or a file comes and the line empties. What follows holds for the piano's
  stage with 🎹 too, on its own caret (`PianoWriter.caret`, since 2026-12-15, "The 🎹 stage" below). A tap on a step puts it
  right after that step; a tap on the step it already stands after chooses the step (it reads the caret, not a count of taps),
  lit as Play lights a step (the rectangle), the caret hidden; a tap on the chosen step lets it go. A bar line's tap is the tap
  on the step before it (since 2026-12-15, the user's yes: `onBarTapped` gives the writer's `tapStep` the step before it, one
  table): the caret right after that step, and, where it stands there already, the step chosen, so a quick second tap at the
  same spot chooses a step that ends a bar and is cut at the row's right edge, however the row has moved under the finger
  (the edge paragraph below); silent, as the bar line is not the step. The last bar line, drawn after a full last bar, is a bar
  line too, on the flute and on 🎹 alike: with the caret at the end a tap on it chooses the last step
  (`FluteViewModelTest`, `FlutePianoWritingTest`). The clef and the time figures
  put it before the first step (the row's few dp before its first step too, `beforeFirstStep`, and since 2026-12-15 before a
  first step under 48 dp wide, whose touch target reaches there: `StaffStep`'s `onTapBefore`), the card beside the notes at the
  end (`onClefTapped`, `onStageTapped`; a bar line's is `onBarTapped`). With nothing chosen every key adds a step of its own at the caret, 💤 and 😮‍💨 too (💤
  beside a silence makes it longer, and pressed again past the rejoin window is a hold of its own, since 2026-12-13), and the
  caret follows it; with a step chosen the key writes in its place, the length from the hold as always, and lets the choice
  go when it is let go, 😮‍💨 at once. 🧽 erases the chosen step once ("Erase the chosen note", never repeating on), else the
  step before the caret (a backspace, off at the start but while a ♯♭ waits, which it drops; repeating backwards when held,
  a press that erased nothing ending the hold). ⌒ joins from the step before the
  caret and is off and does nothing while a key is held on a chosen step; a sticker goes on the last step before the caret that
  is not a breath.
  **The staff**: the caret is a blinking bar in `FluteColors.caret` (Listen to me's blue, a light blue at night), never the
  ink, drawn over the row (`CaretLayer`), so nothing moves for it, and on a bar line over that bar line; the writing staff's
  end room is its 4 dp and the caret's 14, always (`CARET_END_ROOM`). Do not give the caret a room in the row that comes and
  goes with a tap (it slid the steps under the child's finger). **The staff moves as a text editor's** (the user, 2026-12-15:
  "user can scroll and leave caret outside of viewport, but if user tap caret should be there"): when a key or 🧽 writes, or
  a key is let go, and the caret, or the step before it, would leave the card (`StaffGeometry.writingMove`; a step held in the
  middle only for its head, never back; a breath before the caret is read through `markOf`, never `StaffLine.anchor`, which
  finds no breath), and when a tap leaves the caret off the card (`StaffGeometry.tapMove`: past the right edge by less than a
  row on only until the caret's right edge is 1 dp in, so a second tap at the same spot finds the same step (not for a step that
  ends a bar: its caret stands on the bar line, so the caret's right edge is 1 dp in and the bar line's middle 2.5, and the
  step's own edge half a bar slot further, 7.5 dp in at full size (6 at the 0.8 a c⁴ tune is drawn at: all of it scales), and a
  second tap within that distance of the edge lands on the bar line's slot, whose tap is the step's, so it chooses the step all
  the same, on both staves; no move can keep the spot on the step itself, as the bar slot's middle, where the caret stands, would
  have to leave the card); never further, as standing it 14 dp in put a second tap at a cut quarter's edge on the next step; else,
  and for a caret cut at the left edge too (since 2026-12-19: one under half its width inside that edge sent the row back by
  almost its width; `StaffGeometryTest` pins the rule), the
  clef's to the start, the card's to the end; at
  once, never animated, as a row still scrolling took a quick second tap's down on a device); a drag never brings it back. Writing opens with the caret at the end in view: the first screen's
  place is not carried in (a turn and back from 🎹 keep the child's place). Not drawn while a step is chosen, on the empty staff or on
  any screen but writing. No new key, word or mode for it. A screen reader: "Write after this note" on a step, "Change this
  note" on the one the caret stands after and the chosen one ("selected"), "Write before the first note" on the clef, "Next
  note goes here" on the caret, "Erase the note before where the
  next note goes" on 🧽 with the caret before the end ("Erase the last note" at the end); a bar line is no stop. A tapped note
  sounds for its written length at the knob's speed, a rest is silence (the user, 2026-11-24: "when user
  tap on note it should play that note also"); a note key takes the voice from it, and the rest key, 😮‍💨, 🧽, Play, Listen to
  me (whose microphone must not hear it) and leaving the stage silence it first (`hushTap`). Since 2026-11-30 a note that
  ends rings its room on for a second and more, so Listen to me also hushes the voice as it starts
  (`FluteTonePlayer.hush()` in `startListening`, before the run's tick is asked for: the microphone must not take a room
  for the child; keep it, and never hush at a note's own end, which is the flute she picked); a tap while a key is held
  sounds nothing. Play, Listen to me, the book, the speed panel, leaving the tab, ✓ OK and Back on the writing screen let a
  choice go (`FluteViewModel.dropWaiting`, the one change on the listening path); never saved; nothing while a key is held or
  the tune runs: a key held on the chosen step keeps the choice until it is let go (a tap on a step or on the stage does
  nothing). A tied note acts as one (since 2026-11-25, the user: "acts as one note"; one step since 2026-11-26): a tap
  anywhere on it reaches it, a key, 💤 or 😮‍💨 replaces all of it, 🧽 erases all of it, and a tap sounds its whole length. A
  breath takes the caret and the choice like a note (the rectangle behind its face). A note joined to a step removed or
  turned into a rest or a breath loses its join; two breaths never stand side by side; choosing another step drops a waiting
  ⌒ (its note changed). Replaced on 2026-12-12: "No adding a step in the middle" and the staff's "keep where it is until the
  next key writes at the end" (2026-11-24).
  **The 🎹 stage** (since 2026-12-15; the user: "piano or flute notes lines should behave exactly same and they should share
  components as much as possible", and, shown the app's own pictures, the picks A and height 1; spec
  `docs/superpowers/specs/2026-12-15-piano-caret-design.md`, `DESIGN.md`, "Writing the piano"): the piano's stage has the
  flute's caret, taps, words and key rules, and a child who has written the flute learns nothing new to write the piano. Each
  writer keeps its own caret: 🪈 and 🎹 on the tabs move neither, a tap on one staff never moves the other's, and opening writing
  puts both at the end. The taps' table is one rule for both (`CaretTaps.tap`): a piano step's cell (the stage's full height,
  so a tap on a flute name pill is a tap on the piano step under it) puts the caret after the step, a second tap chooses it, a
  tap on the chosen one lets it go; the clef, the time figures and the few dp before the first step put it before the first
  step (not on an empty piano, as on an empty staff); a bar line's room after a step, between two steps or at the piano's end
  after a full last bar, is the tap on the step before it (`onBarTapped`: the caret after it, drawn on the bar line, a second
  tap there chooses it; inside a step it is that step's); the stage beside the steps, and in the flute's time past the piano,
  puts it at the end (the view model routes the clef's, the bar line's and the stage's taps to the chosen part's writer). A tapped step still
  sounds, a chord whole. The keys are the flute's on timed notes, and **one rule says what moves**
  (`PianoWriter`'s `changed`, `domain/edit/CLAUDE.md`): every note struck at or after the place a change ends moves by the time
  it added or took, and the part's end with it; a note struck before keeps its start and its length, even one ringing across
  the caret (a file's bass note under the tune keeps its whole bar). So a longer or shorter note in the middle moves the piano
  after it, as the flute's does (the user's pick A over B, where only adding and erasing moved the later notes): an edit in the
  middle of one part slips the rest of it against the other, as the flute's has slipped against the piano since 2026-12-12. A
  key with nothing chosen writes at the caret and a step chosen is changed in its place (💤 beside a silence makes it longer, a
  note still sounding at a silence is cut there); 🧽 erases the chosen step, a silence too, once, or backspaces the step before
  the caret, repeating backwards when held. The caret is the flute's bar (`CaretLayer`, handed its top and foot: from just over
  the upper staff's top line, or over a higher head, to just under the piano's pills; never over the flute's pills, which are
  never lit) and a step chosen or held stands on the lit rectangle (`drawLitRect`, the step's whole room wide, as Play's card's
  piano step does), its heads in
  their letters' colors, with no ring. On an empty piano the caret stands at the row's start (the flute's empty staff has a
  hint there, and a hint on the piano's stage would be a new word). The row moves as the flute's staff does, one rule for both
  (`WritingRowPlace`): a text editor's, on a write and on a tap, and opens at the caret when writing opens; a switch from 🪈
  inside writing opens it at the time the child left the flute's writing staff at, if the child placed it, and a turn keeps the
  row's place, where the caret may be off the card until a tap or a key. The words are the flute's: "Write after this note",
  "Change this note" (and "selected"), "Write before the first note", "Next note goes here", and the sponge's three ("Erase the
  chosen note", "Erase the note before where the next note goes", "Erase the last note"); no new string. Replaced on
  2026-12-15, in the piano's: "the piano's stage has no caret", a tap that chooses a step at once and a second that lets it go,
  🧽 on a chosen step making it silent, "no other note moves", a note "added after everything has ended" and the yellow column
  where it went.
- **The sticker key** (since 2026-12-09, the plan of 2026-11-27 the user okayed; spec
  `2026-12-09-flute-marks-and-dynamics-design.md`, "The keys"; `DESIGN.md`, "Marks and loud and soft on the staff"). It
  ends the tools' first group, after ⌒ (since 2026-12-11; in the third column before), upright and on its side; not with
  🎹; off (a gray key) with no step to stick on. Its
  picture (the music font's fermata over a p, (a) of three) was built as the default and kept as built at the user's "go
  with recommendation" (2026-12-10): redraw it only on their pick (`StickerKeys.kt`'s `drawKeyFace`). Down it looks as ♯♭ waiting (its fill in the yellow ring), never the chosen color.
  Open, the first two pills are its groups and the letter keys its stickers, each exactly what it writes; **no key moves**
  and the tools stay; a sticker that writes nothing is a gray key. Its rules are `ScoreWriter`'s (`domain/edit/CLAUDE.md`):
  the view model only shows and logs (`flute.stickers`, `flute.mark`), reading `stickersOpen` before ⌒, ♯♭, 💤, 😮‍💨 or 🧽
  to log a close (and closes it, through `dropWaiting`, at Play, the book, the speed panel, 🎹, ✓ OK and Back on the
  writing screen and leaving the tab), which writes nothing (the rest key neither saves nor grows then; a held 🧽 goes no further, as after ⌒). The face is never stored; the group used
  last is kept until the app ends. A sticker goes through `save()`. Pictures are in dp: twice the text grows nothing.
