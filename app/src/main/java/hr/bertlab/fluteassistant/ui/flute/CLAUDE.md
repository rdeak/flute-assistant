# Digital flute

This file holds only what must not be broken. How the tab works, why, and who decided what is in
`DESIGN.md` beside it (not loaded by itself: read the part named under "Read first" before you
change that part). The songbook is in `SONGBOOK.md`.

## Where things are

- The tune is a score since 2026-11-26 (spec `docs/superpowers/specs/2026-11-26-musicxml-score-model-design.md`; the
  user: "full refactor", the page as printed, MusicXML's structure), its code in packages by what it does, each with a
  short CLAUDE.md of what must not be broken: `domain/score` (the `Score` of measures and written notes, its `Line` of
  what sounds, one item a step, and `Duration`, every written length), `domain/engrave` (the book's rules, `Engraver`:
  bars, ties, signs, the split by the beat and the three book rules, beams; `StaffLine`, what the staff draws, read
  back with no rule of its own), `domain/perform` (`Pulse`, Play's steps, and since 2026-11-27 `Timetable`, the tune
  on the beat for Your turn), `domain/edit` (`ScoreWriter`, every key's
  rule: growth at the writing pace, the rejoin window, the cap, breath, the join, the sign, erase, the caret and the step
  chosen on the staff; which key drops a waiting join or sign is its rule too, it says what it dropped, `ScoreWriter.Dropped`, and
  the view model only shows and logs that; `HoldLength`), `data/musicxml` (the file) and `data/books` (the six book
  files and the one-time conversion). It replaced `Tune`, `TuneWriter`, `Bars` and `Joins`, which kept a press list.
- Two screens upright since 2026-12-10 (spec `docs/superpowers/specs/2026-12-10-flute-tab-redesign-design.md`, plan
  `docs/superpowers/plans/2026-12-10-flute-tab-redesign.md`): the **first screen** (`FluteFirstScreen.kt`'s `FirstScreen`:
  the knob on the speed row with the tune's tab at its right, `TuneTab.kt` (a `PageTab`, the instrument tabs' shape too), since stage 2, whose number's half (the open slot's number, 1 to 6, `Shelf.kt`'s `SlotNumber`; its sweet until
  2026-12-12, `SONGBOOK.md`, "The slots' numbers") opens the slot drawer, `SlotDrawer.kt`, a `BottomDrawer` over every screen, and since stage 6 its 📂 half the Load drawer, `LoadDrawer.kt`; the page, `FlutePage.kt`; and the Play row) to read and start, and **writing**, opened
  by a tap on the page's lines (since stage 5 its top row is the first screen's, `PageGeometry.ROW`, with the instrument tabs,
  `InstrumentTabs.kt`, on the card at its start, so the card stands where the page does). **Only the lines open writing**
  (since 2026-12-17, the user: "edit should be trigger just when user taps notes lines notihing else"; `DESIGN.md`, "The
  first screen"): the flute's band from just over the top line, or a higher head, to just under the bottom line, or a lower
  head, the staff's whole width (`StaffGeometry.tapBand`, `TuneStaff`'s `onLinesTap`), and the piano's lines' box; the air
  round them, the words row, the names' room, the padding, the divider and the corner pictures open nothing. Do not give the
  page a tap of its own again, or a step's finger tap there (its screen reader's action stays). Since 2026-12-15 a hold on a
  note of the page chooses a part of the tune instead, the app's second long press after the logo's ("A part of the tune"
  below). Which one shows is the view model's (`FluteUiState.view`: `FIRST`, `WRITING` or `SPEED`,
  the speed panel), so it outlives a turn and a re-creation; another tab chosen brings `FIRST` back (`leftTab`; since
  2026-12-15 it stops what runs, then clears a chosen part), the background keeps it. The page draws the tune at the size
  every running screen fits (`PageGeometry`, call 4), no names at rest (`TuneStaff`'s `names`; their room held the words that
  say how to choose a part from 2026-12-15 until 2026-12-17, and is empty at rest again) and the tune from its start, where Play begins (`fromStart`), or from a
  chosen part's first step, where Play of the part begins (`startStep`, since 2026-12-15; that step whole at the row's clip,
  nothing of the one before it in view, ruled 2026-12-16); writing stands at its end.
  **The flute is the page's** (since 2026-12-17; spec `docs/superpowers/specs/2026-12-17-flute-first-screen-focus-design.md`,
  the user: "user is always actually interested on flute notes"; Rules, "The piano folded"): a tune with a piano opens with
  the piano folded into a strip at the page's foot (`PianoFold.kt`), the flute alone at the flute-alone size; a tap on the
  strip opens today's two staves and ▴ on their band folds them again. Upright with the flute alone (the piano folded, or
  none) the page keeps a row at its top for the words that say what a tap and a hold do (`PageGeometry.WORDS_ROW`, 28 dp,
  blank when there are none); beside an open piano upright there are none (the user's pick B), and on its side they stand in
  the knob's row whatever the fold (the plan's Q1, the user's "go with your recommendation").
  A run is the first screen in motion, upright since stage 3 and on its side since stage 5 (the run's words in the
  knob's and the tab's row since 2026-12-11, the page running the tune, Stop where Play was; `DESIGN.md`, "The first screen
  in motion"). On its side (since stage 5, 2026-12-11; `DESIGN.md`, "Sideways", "The first screen on its side") the first
  screen is the same `FirstScreen`: the row and the page at the left, Play over Listen to me in a column at the right, their
  words one size (`rememberSharedWordSize`), one Stop filling it in a run; the piano's lines what they need
  (`PianoGeometry.sidewaysHeight`, asked through `PageGeometry.sidewaysPiano`: since 2026-12-22 what the row of the page those lines leave draws, so they hold every
  note drawn and the page is not smaller for a note the row leaves out; the every-note height where the two do not agree.
  Counted at a dp a tick before, a high note under a sixteenth after another was drawn out of its lines' room) and the
  parts 40 dp in (`PageGeometry.GUTTER`), the corner pictures in that gutter
  (since 2026-12-17 whenever the tune has a piano: folded, open and in Listen to me, so nothing moves when it opens or a run
  starts).
  With a piano the flute has no names row on its side, at rest or in Play, on every page, a tablet's too (since 2026-12-11,
  the user's pick A after the stage 5 review found them cut; `PageGeometry.namesRow`; `DESIGN.md`, "No names row in a duet
  on its side"): its room is the music's, and no marks row either (since 2026-12-11, the user: "give it to music"): a page
  with the piano has none, upright or on its side (`PageGeometry.marksRow`; `DESIGN.md`, "No marks row beside the piano"),
  as the marks are Listen to me's alone and Listen to me shows no piano; Listen to me's flute-only page keeps its. Do not weigh the row against the
  page (it came and went with the tune on a tablet), bring the names back there blank, or push the piano out of view for
  them (B and C, not picked); the staff drawn smaller for names at 0.8 (D, the user's own idea) was drawn and not picked:
  ask before building it. The flute alone on its side keeps its names on every page (the user's pick A, 2026-12-11, from
  the app's pictures): on a phone 360 dp tall a tune reaching c⁴ is drawn at 0.62 and its pills lose the octave figure
  ("C" for "C⁷"; an A55's 411 keeps them whole). Hiding the names there only when they would be cut (B) or always on its
  side (C) were not picked: both took the names out of Listen to me, where a beginner reads them, and B made them come and
  go with the tune. Writing on its side is the same `WritingScreen` (since stage 5's Task 16, the same day; `DESIGN.md`, "Writing on its
  side"): its row over the whole width, the tabs on the card at its start and ✓ OK at its end, the card under it beside the
  keys' column, as tall as the card, the keys by upright's rule on that height (`WritingKeysGeometry.of`); no Play row, no
  knob, no book. The old sideways writing (`TuneAndKeys`, `FluteWritingSideways`: the knob and the book button in the
  staff's corner, the 🪈 | 🎹 toggle in the card, Play and Listen to me under the keys) went with it.
- `FluteContent(state, metronome, actions)` chooses the screen: `FirstScreen` (`FluteFirstScreen.kt`), at rest and, since
  stage 3 (on its side since stage 5), while the tune runs, whatever screen was open, or at rest `WritingScreen`
  (`FluteWriting.kt`, since 2026-12-10), each laying out its own, upright and on its side (since stage 5); `FluteSideways.kt`
  holds the speed panel on its side alone. `TuneStaff` draws from `StaffGeometry` (plain dp; where a
  step's heads, pills and bar lines stand is `StaffGeometry.layout`, the one place that knows a sign's room and, since
  2026-12-17, a name's: `headRoom`, a sign's room and the step's `nameRoom`). **A step widens for its name** (four more
  languages, the user's pick B, in every language): where a name is not whole at `NAME_FLOOR` in its step, `nameRooms`
  (`NameRooms.kt`, through `rememberStaffRow`) gives the step the room it lacks before its first head, as a drawn sign's, so the
  slurs, beams, the caret, the taps and the running staff all stand on the widened row; a page with no names row (a duet on
  its side) widens nothing. The piano's writing stage widens its steps the same way (`PianoWritingGeometry.of`'s `nameNeed`; by the same measure
  since 2026-12-19: it asked a pixel more until then, against the rounding its fit check now allows for),
  and Listen to me's heard bubble widens into a pill (`StaffMarks`). Do not shrink such a name below its floor or cut it
  again: "Sol⁴", and in English, Croatian and German a key signature's "cis³" on a staff drawn small, were cut until then
  (`DESIGN.md`, "Names that widen their step"). Since
  2026-11-24 every symbol on it (clef, heads, flag, dot, rests, ♯ ♭ ♮, the breath comma) is the music font's
  (`ui/common/MusicSymbols`, the Fingers tab's too; spec `2026-11-24-flute-staff-music-symbols-design.md`). Every part of a
  note is the staff's ink, the font's own shape with no letter's color and no edge (since 2026-11-30, the user's "like
  paper"; spec `2026-11-30-flute-notes-like-paper-design.md`): a letter's color is its name's (the pills, the bubbles, the
  keys). The one exception is the current note, the one on the yellow rectangle (playing, the animal's, held or chosen): its
  head, stem, flag, dot, own sign and ties are its letter's color, the name's (`FluteColors.litNote`, `NoteLetterColors` in
  both themes since 2026-12-01: the user asked for version 2.0.2's colors, the notes kept black and white, and the same day
  picked Rainbow for every note color, spec `2026-12-01-note-colors-rainbow-design.md`; a stronger shade from the evening
  of 2026-11-30, spec `2026-11-30-flute-current-note-color-design.md`), and the color goes with the rectangle; its
  beam stays ink. Do not color any other note, change these colors or add a switch for it without the user's word: the look changed five times in November (`DESIGN.md`, "The stage").
  **The lit rectangle** (since 2026-12-12, the user's pick A from the app's pictures: "I dont like yellow ring on notes
  name ... create yellow rectangle that will at same time higlight note in notes lines and note name ... in background so
  it does not overlap adjundant note names"; `DESIGN.md`, "The stage"): the step at `litIndex`, the chosen one and the held
  one stand on one rectangle (`drawLitBand`), the step's own room wide, from just over the top line (or over a higher
  head) to just under its name (with no names row, just under the staff, a lower head or the step's own staccato, accent
  or tenuto: `StaffGeometry.litTop`, `litBottom`), corners 7 dp, solid `FluteColors.litBand` (`#FFF2BB` by day, the dark gold `#504200` at night: a lighter
  yellow drops the playing note under 3 to 1, `ThemeContrastTest`), the staff's five lines drawn again over it. The lit
  step is drawn under its neighbors, so the rectangle never covers a name, a head or a bar line beside it; its name
  pill keeps its ink outline. A chosen breath's is its slot wide, from over its face to just under the staff, and the breath is then drawn under its
  neighbors too. Playing,
  chosen and held look the same. Do not bring back a ring round the heads or the pill, a yellow pill outline, or a
  translucent yellow (at night it turns gray on the navy card). The name pills' corners are 7 dp (`PILL_RADIUS`, 13
  before), the piano writing stage's too: every name pill's share of its height, `ui/common/NamePill`, which Fingers' and the
  scales game's pills take too since the same day. Each symbol stands at a share of the em in `StaffGeometry`
  (`HEAD_SHARE` and the rest) that keeps today's room, so the animal, slurs, knob and book keep their numbers;
  the ♯♭ key keeps `ui/common/StaffSigns.kt`'s drawn signs. `FluteKeys` builds its keys from `ui/common/KeyLook.kt`'s `ChunkyKey` (shared with the
  Fingers tab since 2026-11-17); the ♯♭ key is that file's `SharpFlatKey`, drawn with `StaffSigns.kt`'s signs
  (`SharpFlatPicture`; the staff's own were these until 2026-11-24), and the ⌒ key its `TapKey`. Which black note a letter writes is `NoteSpelling.blackOf`, in
  the chosen octave (`FluteNotes.inOctave`).
- `audio/flute/`: the tone (`FluteSamples`, a soundfont's flute as FluidSynth plays it, in files, since 2026-11-30; `SustainedToneSynth`; `ToneStream`, the output thread, under `AudioTrackFluteTonePlayer` and the tuner's `AudioTrackReferenceTonePlayer`).

## Rules

- Every write to the tune goes through `FluteViewModel.save()`: it stores the open book and clears any marks of a "Your
  turn" (and `heardInstead` with them); since 2026-12-11 every write ends the run first and the marks go with its screen,
  so this is the safety net that keeps a write which did not from leaving marks on the wrong steps. The one other store is a new beat from the metronome (`onBeat`, since
  2026-11-26): the bars are written again and the book stored, while the line and the chosen step stay (it stops a running
  tune, as a tune runs at one beat, so a run's screen goes, and its marks with it).
- The metronome's tempo and beat have one owner, `MetronomeSettings` (`domain/settings`): read its
  `config`, change it through `update`, and never keep a copy or go to `SettingsStore` for them.
  `FluteViewModel` and `MetronomeViewModel` never reference each other and no screen is handed
  another tab's ViewModel: `openBook()` saves the book being left with the tempo as it is and then
  gives the owner the opened book's, and the metronome follows by itself.
- The old single tune is migrated by the `open_book` key being missing, never by the books being
  empty: a child who wipes all six must not get the old tune back (`SONGBOOK.md`). Since 2026-11-26 the books are
  MusicXML files and the strings of older builds are read once (`data/books`): the conversion never writes over a file.
- A note's length comes only from how long its key is held, counted at `ScoreWriter.WRITING_PULSE`
  (`WRITING_BPM`): 130 quarter notes a minute whatever the speed knob and the time signature say (the user,
  2026-11-17: "set max tempo 200 just when child type notes and want to set duration, is just for note duration, do
  not make changes on tempo in metronom or flute view during the play / listen"; 2026-11-23: "reduce speed of adding
  notes to 130, just adding notes, not metronome"). A quarter is about 460 ms of holding, a whole note 1.6 s. It is
  shown nowhere and never written to `MetronomeSettings`; the knob sets Play and Listen to me only. Six lengths since
  2026-11-25 (the teacher's ask, the user's pick A: a quick tap writes a sixteenth; spec
  `docs/superpowers/specs/2026-11-25-flute-sixteenths-design.md`): the sixteenth/eighth line is at 174 ms (⅜ of a
  beat), the eighth/quarter line at 347 ms: change either only at the user's word or from a phone test (`flute.note`'s
  `heldMs`). Since 2026-12-12 the length goes round (`HoldLength`; `DESIGN.md`, "The length goes round"): up to the
  longest of the six that fits a bar of the tune's time, which stays two beats, then from a sixteenth again, each length
  one beat and the top two, for as long as the key is held. A written length is a `Duration` (since 2026-11-26;
  MusicXML's duration at four divisions to the quarter, a sixteenth one; sixteenths since 2026-11-25), never a bare
  number (`domain/score/CLAUDE.md`). The time between
  presses is never recorded. No record button or length control (root CLAUDE.md, "Turned down"); the clear-all turned
  down there gave way on 2026-12-17 to the first screen's two 🗑️ keys ("Clearing", below).
- **Four topics have files of their own** in `.claude/rules/` (since 2026-12-24, moved word for word). Each loads with the
  code it is about; read the one your change touches before you plan or draw it, as it holds what must not be broken there
  and what the user turned down:
  - `flute-listen.md`: Listen to me ("Your turn"), its tick and bell, the count-in's stones, the marks, "One place for words",
    the numbers. The beat leads and never waits for the child; feedback, not stars; no number, level or summary; a rule's
    number changes only from recorded sessions.
  - `flute-writing.md`: "Legato", "Sharps and flats", "Octaves", "The caret and choosing a step", "The sticker key". Never
    hide the octave figure, work the octave out for the child or move the notes over rows; no key moves.
  - `flute-piano.md`: "A piano beside the flute, heard in Play only", "The piano folded", "Writing the piano". Listen to me
    never has a piano; no picture chords, no piano the app makes up, no ring or hop on the picture keys.
  - `flute-part.md`: "A part of the tune". Nothing chooses while a tune runs, and a part is never stored.
- The engine's frames are buffered, never conflated: `NoteOnsetTracker` counts frames.
- A turn of the phone stops nothing (`../CLAUDE.md`, "Rules"). `FluteKey` and `RestKey` release in a
  `finally`, so a key held through a turn ends its note. `staffPlace` (a `RowPlace`) and `pianoPlace` are created in `FluteContent`, above every screen and the turn (since
  2026-12-10, plan call 14; in `TuneAndKeys`, the old screen on its side, before), so the staff keeps its scroll through a turn, Play and Stop, and from
  writing back to the first screen: a staff that comes keeps the child's place (a drag, a step let go, since 2026-12-12 a tap
  on the writing staff, since 2026-12-15 choosing a part or its ✕) until the tune changes or something is lit, and otherwise
  stands at its own place, the first screen at the tune's start, or at a chosen part's first step (since 2026-12-15)
  (`DESIGN.md`, "The staff keeps its place"). Writing opens at its caret, the end, and takes no place from
  the first screen (since 2026-12-12; the piano's row too since 2026-12-15, "The caret and choosing a step"). Since stage 3 the
  place a run ended at is kept the same way (`LetGoPlace`'s `ended`, a `RunPlace`: the step the animal kept at the row's start
  and how far into it): the ended
  run's screen shows the marks just earned where they were, and after Stop the page keeps the steps where they were and
  never scrolls back to bar 1; only for the tune the run went
  over (a file that came shows its own start), and a Stop on a stone of the count-in shows the page where the run began:
  the tune's start, or a chosen part's first step (since 2026-12-16, ruled that day: on a stone the run keeps the step the
  stones lead to, `TuneMarks`' `runPlace`; Listen to me's too, since the same day).
- Text and emoji on the staff are sized in dp, so they stay in the staff at any text size.
- **While the tune runs the animal keeps the row's second place** (since 2026-11-28; the child: "hard to follow
  animal, it moves erratic notes in mid tune", and the user's rule: "smooth scroll keeping on screen previous tone and
  current tone on 2nd place, if previous tone is very long, it should show end with notes number"; `DESIGN.md`, "The
  animal keeps its place"). In a run and in Play, from the count-in's second stone on, the staff keeps a beat's room
  before the animal's own place at its left (`StaffGeometry.runKept`) and slides to it on every click, whatever the
  notes' lengths; the animal and the staff move by one tween in the hop's own time (`walkWithStaff`), so the animal
  stands still on screen. Where the row cannot scroll the animal walks: the first two stones, and the last notes (a
  short tune from where its first step stands at its usual place). The beat just played is whole at the first place:
  past a bar line, a breath or the note's own sign the staff keeps as much more, and the animal stands 5 dp further on
  for that click (`roomBefore`). A long note sliding out keeps its name, in its pill, and its mark or live bubble in
  the part of it still in view, up to its last beat's room (`StaffGeometry.stuck`, `RowSlide`; Claude's reading of
  "show end with notes number"), clear of a bar line through the pill; a note a beat long slides out as it is. A lit
  head goes out at the row's edge (`StaffGeometry.litShare`), or a sliver of it stands there; its rectangle is cut at
  the edge with its name, and nothing fades. A staff
  the child drags back comes back on the next click. Do not bring back, for the running staff: the note before the lit
  one as what is kept (`StaffLine.anchor` is the writing staff's alone: it stood the staff still along a long note and
  then slid a whole note at once while the animal leapt back), a second animation beside the slide (the row's own
  `animateScrollToItem` spring swayed the animal at every click), or a scroll by the frames between clicks (the beat
  leads; a steady glide was shown and not picked on 2026-11-04). The writing staff has its own rules since 2026-12-12
  (`StaffGeometry.writingMove`, "The caret and choosing a step").
- **A key signature and a pickup** (since stage 2, the user's word at its first gate, 2026-11-26): the signs stand
  after the clef, each a note's sign's size and room (`StaffGeometry.KEY_SIGN_ROOM`, 10 dp; `keySigns` places them as a
  book does, on the places of `ui/common/KeySignaturePlaces`, shared with the notes tab's scales game since
  2026-12-03), and the time figures and the notes move right by that room; the names row and the marks row stay where
  they were (so did the speed knob and the book button, while they stood in the staff's corner). A tune with no key signature is drawn to the pixel as before. A pickup is a
  short first bar, its bar line where it ends; Play and Your turn count their clicks from the bar (`Score.startAt`).
  A screen reader hears the key first, "Key signature: 2 sharps" (`flute_key_sharps` / `flute_key_flats`).
- **A written note keeps its own spelling** (since 2026-12-02, the user's yes; spec
  `docs/superpowers/specs/2026-12-02-file-spelling-reading-design.md`): a file may bring D♯, A♭, E♯ and the like, and
  keys to seven signs (70 dp of signs). What names a **written** note goes by its `Pitch`: the names row's pills, the
  current note's color (`litNote`), a step's description, "Get ready", the covers, and the live bubble under a step
  when it hears that note (`Pitch.spelledLike`: "D♯5" under a written D♯, never "E♭5"). What names a **sound** stays on
  MIDI and the app's spelling: another note's bubble, the keys and the key Play lights. (The fingering over "Check your
  fingers" was named and colored as written, `fingeringPitch`, from the final review of 2026-12-02 until no running
  screen showed it, 2026-12-11.) The keys still write the
  app's spelling, so a file's D♯ chosen and pressed again becomes E♭ (accepted until the keys' own design,
  `OpenedFileTest`). Known: seven signs on a 360 dp phone leave the running staff less than a beat ahead of the animal
  (`StaffGeometryTest`); four, the most up to Grade 5, about two.
- **A tune from a file goes into the open slot** (since 2026-12-10, the redesign's stage 2; `SONGBOOK.md`, "A tune from
  a file"), a file opened with the app or, since 2026-12-11, picked through the tab's 📂: at once, over what the slot held, with no question and nothing waiting; a refusal leaves the slot as it was
  and its words stand in the row over the page, over the knob and the tab, until the next tap (`FluteUiState.refused`). It ends a run, a held key (with
  its length), a waiting ♯♭ or ⌒ and the sticker face, closes writing, the speed panel, a drawer and the microphone card,
  and the frame shows the flute tab (`fileCame`, `MainScreen`). Nothing from a file is ever shown as words or logged.
  The phone's yes to the microphone can come after a slow file was read: only a yes to an ask no file has come after
  starts Listen to me (`askingMic`, plan call 13; until 2026-12-10 `startListening` did nothing while a tune waited).
- **The robot tapped in an open view** (since 2026-12-23; spec `2026-12-23-robot-help-per-view-design.md`, `ui/tour/CLAUDE.md`)
  leaves the child's tune on the stage (`beginHelp`, `endHelp`). In writing it ends a held key with its length and nothing else: a
  chosen step, a waiting ♯♭ or ⌒ and the sticker face stay. Listen to me stops, its screen and marks standing with the microphone
  closed, and starts again from its count-in over the same part, but not after a file, the app put away or the tab left
  (`runWaits`); a run that had ended by itself stays ended. Play goes on, and starts again at the tune's end.
- **Load** (since 2026-12-11, the redesign's stage 6; the user: "build stage 6 load by spec description and with web,
  review is less important than this feature"; spec "Load: the drawer, the website, the file", `DESIGN.md`, "Load"). The
  tune's tab is two halves, each a button with its own words: the slot's number with ▾ (the slot drawer) and 📂, "Bring in a tune"
  (`openLoad`), which opens the Load drawer (`LoadDrawer`): one line, "🎵 The new tune goes into" and the open slot's number,
  and two tiles, 🌍 "Tunes on the website" and 📂 "A file on the phone". A tile closes the drawer (`pickLoad`,
  `flute.load_pick`), then 🌍 opens the website's tunes page in the app's language (`credits_library_url`) in the phone's
  default browser, not a Custom Tab (`openInBrowser`), logged `flute.library_open` with `opened`, and 📂 opens Android's own
  file picker (`pickAnyFile`, `MainActivity`'s, handed down as `onOpenFile`); the wiring is `LoadWays.kt`, where a test can
  compose it. Back, a swipe down and the scrim close it with nothing changed (`flute.load_close`). A file that comes back goes
  the way every file goes, into the open slot (the rule before); a picker backed out of changes nothing. The app asks for no
  internet or storage permission. No word on the tab, no other tile, no file list or download of the app's own. The
  credits lost their two buttons for it (`../CLAUDE.md`).
- **Clearing** (since 2026-12-17, stage 2 of the same spec; the user: "I want to clear everything - clear on flute lines",
  "I want to remove piano - clear on piano", picks F1, P2 and G1; `DESIGN.md`, "Clearing (2026-12-17)"). Two 🗑️ keys on the
  first screen at rest, each on the lines it clears, each the app's round key with no word (`ClearDrawer.kt`'s `ClearKey`:
  `Modifier.chunky`, the raised face, the ink outline and its shadow, 🗑️ in dp) in a 48 dp touch box that takes the whole
  tap and that the page's watcher of fingers leaves alone (`PartTouch.bin`, `pianoBin`), so a hold on one is its tap at the
  lift, never a part chosen. **The flute's** (40 dp, "Erase the whole tune"): under the clef in the names row, empty at rest,
  its middle on the row's (`StaffGeometry.namesMiddle`, which places the pills too) and across in the room before the first
  step, its touch box never past the row's clip, where a hold chooses a part (`PageGeometry.binMiddle`: nearer the page's
  edge on a page drawn small; none where it would cross the card's outline, a window under about 0.58 on its side: every
  upright page and the least phone on its side, 640 x 360, keep it); down the part (`PageGeometry.binDown`, the final
  review's), never so low that its touch box passes the part's foot (beside an open piano at 0.8 it stands 0.8 dp higher),
  and none where its face would come within 2 dp of the clef's foot (`StaffGeometry.CLEF_FOOT_Y`), under about 0.55. Shown while the slot holds a flute step or a piano
  note, at rest, with no part chosen (`FluteUiState.showsClearAll`; the part's ✕ is the clear key then) and where the flute
  has a names row (not on its side with the piano open: fold it and it is there). It erases everything
  (`ScoreWriter.clearAll`: the line, the piano, the key signature, the pickup, the marks; the beat and the speed are the
  metronome's and stay; refused while a key is held). **The piano's** (28 dp, "Erase the piano"): on the divider before ▴,
  their touch boxes side by side, its face the band's height and ▴'s size (`PageGeometry.PIANO_BIN_FACE`, since 2026-12-22;
  the spec's 36 dp before: taller than the band, its shadow stood over the top of a high piano note under it, and lifted
  clear of that note its top stood over a loudness letter under a low flute note on a phone on its side; the face stays on
  the band, `ClearKeysTest`), only while the piano is open at rest with no part chosen (`showsClearPiano`); it erases
  the piano alone (`ScoreWriter.removePiano`), the flute as it was, and `save()` folds the page, as no piano note is left.
  **Each asks first** (G1): `askClear` opens its drawer over the screen (`FluteDrawer.CLEAR_ALL`, `CLEAR_PIANO`;
  `ClearDrawer`): the Load drawer's shape, one line ("🗑️ Erase the whole tune?" / "🗑️ Erase the piano?"), 🗑️ Erase in the
  Stop button's red with white words and ↩️ Keep, white (`DrawerTile`, the Load drawer's tile), and under them what goes
  ("🪈 and 🎹" / "🪈 stays"); its pane title is the key's words, and its lines say words to a screen reader, the ask
  without its 🗑️ and the note its own ("The flute and the piano" / "The flute stays", as an older phone has no name for 🪈).
  Erase (`clear`) closes it, ends a key held, erases, stores through `save()`, the carets at the end (the writers' too),
  nothing chosen, the piano folded; Keep (`keepTune`), Back, a swipe down and the scrim
  close it with nothing changed. A file that comes while it asks closes it, so a late Erase does nothing, and a second
  Erase in the same frame finds it closed. No undo. Never in a run, in writing, on the empty slot or under another drawer.
  No key clears the flute alone (not one of the user's stories), and writing keeps its 🧽. Logged: `flute.clear_ask`
  (what: all or piano), `flute.clear` (what; flute and piano: the steps and notes there were) and `flute.clear_keep`
  (what; how: keep or dismiss, the plan's call P1: the drawer cannot tell Back, a swipe and the scrim apart).
- **Marks and loud and soft on the staff** (since 2026-12-09; spec `docs/superpowers/specs/2026-12-09-flute-marks-and-dynamics-design.md`,
  `DESIGN.md`, "Marks and loud and soft on the staff"). Where each stands is `MarkGeometry`, the drawing `StaffStickers.kt`.
  A tune with no mark is drawn to the pixel as before: no room under the staff, no hairpin layer, the slurs' floor as it was.
  Every mark is the staff's ink, the current note's too (`markInk`): never give a mark the lit color. Under a slur the marks
  stand inside it and the slur goes round them (`slurFor`). The room under the staff (`MarkGeometry.under`, at most 24 dp)
  moves the names, the marks row, the lit rectangle's foot, the pill arcs and the book down with it; the writing box never grows for it
  (the staff stands higher and may be drawn smaller), the running card does. A step draws its own marks, so they scroll with
  it; hairpins are a `RowLayer` (never one node as wide as the row) and end at the next loudness mark or hairpin, else the end:
  the end of the child's own last note or rest, never of the rest the first screen's page adds up to the piano's end (since
  2026-12-22, the user's pick; `hairpinShapes`' `owned`: a hairpin never ended ran on under all of that rest).
  A fermata over a beamed note stands over its beam (since 2026-12-22: `MarkGeometry.fermataTop`'s `beam`, `fermataBeams`;
  it stood over the note's own stem's top, through the stem grown up to the beam), and the room over the staff counts it
  over its group's highest stem (`StaffGeometry.roomOver(score)`: ask with the score, not its items, so the beams are read).
  A join waiting for its note starts where a slur's end at that note does, under the marks under its head (`waitingArcStart`,
  the same day: it ran through a staccato dot).
  A step says its marks after its name and length (`markWords`), in both languages. Text on the staff stays in dp.
- Log event names under `FA.Flute` are stable. They are listed in `FluteViewModel`'s comment (the book files' three,
  `flute.books_converted`, `flute.book_unreadable` and `flute.book_save_failed`, in `FileBookStore`; a file's
  `flute.file_open` and `flute.file_refused` in `data/musicxml/FileOpener`), and with what each means in `DESIGN.md`
  ("Log events").

## Read first (`DESIGN.md`)

| Before changing | Read |
|---|---|
| The score, the line, lengths, bars and ties | the spec `2026-11-26-musicxml-score-model-design.md`, then the first paragraph (read its names as the note at its top says) |
| The first screen: its page, the tune's size there, the corner pictures, the 🎹 ＋ strip, the empty slot's hint | "The first screen", the paragraph before "The stage" |
| The piano folded: its strip, the glimpse, ▾ and ▴; the words row at the page's top | "The flute the focus (2026-12-17)", after "The first screen"; the spec `docs/superpowers/specs/2026-12-17-flute-first-screen-focus-design.md` |
| The two 🗑️ keys, their places and their drawer; `ScoreWriter.clearAll` and `removePiano` | "Clearing (2026-12-17)", after "The flute the focus"; the same spec, "The two clear keys" |
| Play and Listen to me upright: the page in motion, the nap keys, the line, the ended line, Stop | "The first screen in motion", the paragraph after "The first screen" |
| The writing screen: its top row, ✓ OK, the box, what OK and Back drop | "The writing screen, upright", the paragraph after "The first screen" |
| The staff's drawing, the names row, its sizes | the second paragraph ("The stage") |
| Key presses, the rejoin window, the rest key, Play | the same paragraph, from "`FluteViewModel` (Activity-scoped" |
| The keys; the speed knob and its panel | "The keys", "The speed knob and its panel" |
| Sharps and flats: the ♯♭ key, the signs on the staff | "Sharps and flats" |
| The octave pills, the letter keys, the range to c⁴, the staff's box and room, the running animal's line | "Octaves" |
| Your turn: the count-in and its stepping stones, the timetable, which note was heard, the marks, the lines, the ended line, the click under the microphone, the timing, the detector's lag, the tick and its bell, the hop | "Your turn on the beat" (the stones: "The count-in's stones" in it) |
| The loudness floor, the room under the stage, the advice's words | "The room is not judged", "The room under the stage" |
| The run that waited (history until 2026-11-27, `ListenRun`): the walk, the length rule, the speed line | "Your turn until 2026-11-27", then the paragraphs it names |
| The ⌒ key, slurs and ties on the staff and in Play, ✂️ | "Legato" |
| The running staff, the walking animal, the marks row | "While the tune runs"; where the animal stands and how the staff slides to it: "The animal keeps its place" (in "Your turn on the beat") |
| A phone on its side (the first screen and writing on its side); a tablet | "Sideways" ("The first screen on its side", "Writing on its side"), "Tablets" |
| The caret, choosing a step on the staff, changing, adding or removing one, the writing staff's place (the piano's stage has them too since 2026-12-15) | "The caret (2026-12-12)", then "Changing a note" |
| Books, the tune's tab and the slot drawer; a tune from a file going into the open slot | `SONGBOOK.md` |
| The tab's 📂, the Load drawer, its website and file ways | "Load", the paragraph after "The first screen in motion" |
| The key signature and the pickup on the staff | "Key signatures and pickups" |
| The piano in Play: its part, the one timetable, its sound and level, the page's halves (two cards until stage 3), the picture keys and naps, a file's or a book's piano | "The piano in Play"; the spec `2026-12-08-flute-piano-design.md` |
| The marks and loud and soft on the staff: where each stands, the hairpins, the ink, slurs round them, the room under the staff | "Marks and loud and soft on the staff" |
| The sticker key, its second face, what closes it | the same section, "The sticker key", "The second face" and "A sticker" |
| Writing the piano: the instrument tabs (upright and on its side) and the staff under them, the piano's keys and writer, its caret and changing a step, its writing stage and row | "Writing the piano"; the spec's "Writing it (stage 2)"; `docs/superpowers/specs/2026-12-15-piano-caret-design.md` |
| A name wider than its step (four more languages): `nameRooms`, `headRoom`, the piano stage's widening, the heard bubble's pill | "Names that widen their step (2026-12-17)"; the spec `docs/superpowers/specs/2026-12-17-four-more-languages-design.md`, "Names that do not fit" |
| A part of the tune: the band, its ✕ and handles, the words that say how to choose, the long press, the drag and the edge scroll, Play of a part, Listen to me over a part, its count-in and veil, `flute.part_choose` and `flute.part_clear` | "A part of the tune (2026-12-15)", then "The first screen", "The count-in's stones" and, for Listen to me, "Your turn on the beat"; the spec `docs/superpowers/specs/2026-12-15-flute-play-a-part-design.md` |

## Sessions (debug builds only)

A debug build records every "Your turn" run on the phone: the audio, a per-frame table and the
run's log lines. How to pull, replay, sweep and pin one is in the `sessions` skill
(`.claude/skills/sessions/SKILL.md`). The audio is a child's playing: it leaves the phone only over
the cable and never goes into git (the repository is public). Whatever ends a run closes its session,
the model being cleared too (`onCleared` ends the listening, since the review of 2026-11-28): a
session left open took the next sound heard on another tab.
