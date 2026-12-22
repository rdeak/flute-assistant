# Note reading game

This file holds only what must not be broken. How the tab works, why, and who decided what is in
`DESIGN.md` beside it (not loaded by itself: read the section named under "Read first" before you
change that part).

## Where things are

- `domain/notes/`: pure Kotlin. `StaffNotes` (the fifteen notes and their places on the staff; the
  game keeps these white notes on purpose, while the flute's keys have every semitone since 2026-11-16,
  `domain/flute/FluteNotes`, so do not point the game at the flute's notes),
  `NotesRound` (one round of Find or Hear and its rules, `open`, `tapped` and `next`; it is also the
  tab's state, and keeps the notes, the book and the game for Hold and the scales game too), `Phrases` (Hear's phrases and their staircase),
  `NoteProgress` (the sticker book), `NotesGame`; since 2026-11-28 Hold's rules: `HoldGame` (frames in, `HoldState` out),
  `HoldRules` (every number), `HoldRecorder` (what a debug build keeps of a round); since 2026-12-03 the scales game's, beside
  them: `ScaleGame` (frames in, `ScaleState` out), `ScaleRules`, `ScaleRecorder`, what she picked and how well she knows it
  (`ScaleKey`; since 2026-12-04 `ScaleItem.kt`, the forty-two things of four kinds, `ScaleKind`; `ScaleChoice`, `ScaleProgress`) and
  `OwnNote` (the right-note rule Hold shares), told in `domain/notes/CLAUDE.md`.
- `NotesViewModel`: keeps the current round, and Hold's and the scales game's beside it, and does what a round cannot: the sound, the
  waits, the storage and the log, and for Hold and the scales game the microphone and the recording (for Hold also the tick).
- `NotesContent(state, actions, hold = ..., scales = ...)` shows the grid of games (`GameGrid.kt`, since 2026-12-03) while no game is open
  (`NotesRound.gameOpen`, false in every new tab) and the open game otherwise (`OpenGame`: the ⬅️ row, `GameBackKey`);
  `NotesSideways.kt` arranges the game's pieces for a phone on its side, and `GameGrid` has its own sideways row.
  `NoteStaff(state, ...)` is the one staff both draw. `PracticeNotePicker`, `RoundSummary`,
  `RoundProgress`, `Celebrations`; Hold's `HoldScreen.kt` (its line, hero row, microphone card), `HoldStage`,
  `HoldGeometry`, `HoldSideways`, `BalloonRow`, `HoldUiState`. How Hold works and why: `DESIGN.md`, "Hold".
- The scales game's pieces (since 2026-12-03): `ScalesScreen.kt` (its line `ScalesLine`, hero row with the name button
  `ScaleNameButton` and its `RangeBars`, summary and the thing's `ScaleSticker`), `ScaleStaff` and `ScaleStaffGeometry` (the running
  staff, the dots and every number of both), `ScaleDots`, Pick (since 2026-12-04 two levels: `ScalePictures.kt`, the four pictures,
  and `ScalesPage` in `ScalesPicker.kt`, a kind's page; `ScalesPickerGeometry`), Pick's button on the game screen (since 2026-12-08:
  `ScalePickTray.kt` upright, with `ScaleRowAndTray`, `ScalePickTray` and `ScalePickRows`; `SidewaysScaleCorner` on its side; and
  `ScalePickTrayGeometry`, which works out the rows of both), `ScalesSideways` and `ScalesSidewaysGeometry`, `ScaleUiState`.
  `SidewaysPickWord` (`NotesSideways.kt`) and `SidewaysGeometry.PICK_*` (`ui/common`) are the backpack and word, and the frame, of both
  the corner and the notes games' sideways Pick: a change to them changes theirs, the word's 6 dp side room too (the corner kept 9.5 of
  its own from 2026-12-17 until the final review of 2026-12-18, which found Croatian "Odaberi" drawn a tenth smaller for it: the curve is
  judged on the word's ink, not its box). Pick's tiles are the grid's (`PictureTile` and
  `MiniStaff`, `GameGrid.kt`), and a level of Pick and the grid share one double-tap guard (`DoubleTapWait.kt`): a change to them
  changes the grid too (it stayed the same to the byte when they were shared).
  The shared microphone card (`ui/common`'s `MicrophonePage`, the flute's too since 2026-12-03) is Hold's. How it works and
  why: `DESIGN.md`, "Scales".

## Rules

- No numbers on screen: the summary is a trophy, the keys of the notes asked and Again, a sticker
  shows no count. A screen reader hears four numbers and no other: the round's score, on the trophy; how far the round is,
  the `round_progress` plural ("9 of 29 notes"), on `RoundProgress` (the stars' row) and the scales game's `ScaleDots`; a
  staff place's position, `staff_position` ("Staff position %1$d", the next rule: a place, never a note); and the streak,
  `streak_description` ("Streak of %1$d"), on the flames' pill, which shows it as up to five flames (the words are from
  2026-10-22; this list, written 2026-12-03, left them out until 2026-12-22).
- The summary is one message (the user's pick of 2026-11-10): no tiles and no second row of stars in
  the card. The keys are the reward: large, in rows of up to five, their color rising from where
  the round began. Do not add a tile, a streak, an aim or a speed back without the user.
- For a screen reader the staff's places are named by position ("Staff position N"), never by
  note, so it does not give the answer away. The feedback line and Hold's line speak by themselves, without their emoji
  (`AnnouncedLine`, since 2026-12-02, `../CLAUDE.md`, "The one line speaks"): the feedback line when it changes and
  "Try again" again for each new miss (`sayAgainFor`, the wrong taps), Hold's also as it comes.
- **The grid** (the user's decision of 2026-12-03, `DESIGN.md`, "The two games"; spec
  `docs/superpowers/specs/2026-12-03-notes-game-grid-design.md`): the tab opens on a grid of the games every time, a tile
  for each, a small picture of the game over its emoji and word. A tap on a tile opens that game with a fresh round, also
  the game that was open last (`openGame`). No game is remembered and no tile opens a game the child did not tap:
  `notes_game` is neither read nor written, and the key stays unused, never renamed or reused. Leaving the tab closes the
  game and throws the round away, so the next visit opens on the grid (`leaveTab`).
- **No game screen shows a choice of games** (the pills, which stood on all three screens from 2026-11-07, went on
  2026-12-03: the room they took is the game's). The way back is the round ⬅️ (`GameBackKey`, 48 dp, "Back to the games") and
  the phone's Back, which close the game and show the grid. The ⬅️ stands in one place on the question, the picker and the
  summary (at the start of the line's row upright, heading the right column sideways) and never moves. On the picker both it
  and the phone's Back close the picker first, as OK does, and the key is named "Back to the game" there; on a page of the scales
  game's Pick (since 2026-12-04) they go back to its four pictures, as the page's OK does, and the key is "Back to the pictures"
  (`pickerBack`, one rule for the three, upright and on its side). Hold's microphone
  card has no ⬅️: its Not now, which is the phone's Back too, goes to the grid. On the grid Back is the phone's and leaves
  the app. Do not put a choice of games back on a game screen, nor a word or badge that explains the ⬅️.
- The grid keeps every tile's word whole at twice the text on a 360 dp phone (the word shrinks to `WordFloor`, in dp; the
  picture keeps its size in dp), and sideways stands in one row that never scrolls. Upright it scrolls only below 200 dp a
  row. A closed game leaves a Find round, so Hear's phrase and Hold's microphone cannot start under the grid: the
  grid's branch stands above everything of a game in `NotesContent`.
- **The next game avoids the game the child left, not the grid's hidden Find round** (`NotesViewModel.lastSeen`, kept by
  `closeGame` and `leaveTab`, which `startRound` hands `NotesRound.open` as `avoid` while the grid stands in for the game; the
  round it replaces is `open`'s `previous`, what carries over; Hold's balloon is the note it holds, not its round's hidden one). **After the scales game the next round avoids nothing** (2026-12-03: `lastSeen` is null
  there and `NotesRound.open` takes `avoid = null`): a scales staff shows a whole scale and no one note is "the" note the
  child saw, so a Find, Hear or Hold round may open on any of the chosen notes, one that was in the scale too. And **a tile sees no
  touch for a double tap's time after the grid comes up** (`Modifier.seesNoTouchForADoubleTap`, `DoubleTapWait.kt`:
  `doubleTapTimeoutMillis`, a pointer filter that consumes the touch, so no press look and no click, also for a press let go
  after the wait; nothing shows it): the ⬅️ and Hold card's Not now lie where a tile stands, and the second tap of a double
  tap must open no game the child did not tap. Since 2026-12-04 each level of the scales game's Pick wears the same guard (a tile
  opens a page where a sticker then stands under the finger, and a page's OK stands where the four pictures' OK does); the ⬅️ and the
  phone's Back are never held back. Since 2026-12-22 the notes game's staff wears it too (`NoteStaff`: the second tap of a double
  tap on a tile answered the place under it, a miss): it waits as the staff comes up, at the game's start, after the picker and
  after Again, and never between two questions (`a_quick_answer_to_the_next_question_counts`).
- Another note switched in the picker, or Again, starts a fresh round in the game that is open, and so does a tap on the scales
  game's name button; opening Pick starts nothing.
- A canceled touch answers nothing (`change.isConsumed`, the gesture's `finally`).
- A Hear phrase is asked for only while the staff is on screen: `OpenGame` (the open game, in `NotesContent`) calls
  `onPhraseShown` above the sideways branch, and the view model plays each `phraseId` once.
  `stopSound()` means "the screen went away": the tab left, and since 2026-12-22 the app put away too (Home; the phrase
  played on over the phone's home screen). The ask is a started screen's (`LifecycleStartEffect`), so the app coming back
  asks again and the phrase that was cut plays from its start (`NotesScreenListeningTest`).
- The sticker book: a first-try find adds one, only the first miss for an answered note takes one,
  and a known note (8) loses nothing. Nothing resets the book.
- Never rename a `NotesGame` entry: nothing stores the game since 2026-12-03, but its name is what the log writes
  (`notes.round game=HEAR` in capitals, `notes.game game=hear` in lower case; the scales game writes only `notes.game game=scales`, never a `notes.round`), and those lines are read by scripts, the
  sessions skill and old pulled sessions, so a name keeps its meaning. Stored by name, never rename: the keys
  `note_progress`, `practice_notes` and `hold_flown`, and the scales game's (since 2026-12-03; since 2026-12-04 a set of chosen things
  and one of stickers for each kind) `scale_keys`, `scale_arpeggios`, `scale_chromatic`, `scale_sevenths`, `scale_forms`, `scale_ranges`,
  `scale_progress`, `scale_arpeggio_progress`, `scale_chromatic_progress` and `scale_seventh_progress`, with the names they hold: the
  `ScaleKey` entries, the `ChromaticScale` and `SeventhChord` entries and, in `scale_ranges`, the `ScaleKind` entries (append at the end
  only, never reorder or rename; `ScaleChoiceTest` pins the keys' names, `ScaleItemTest` the others'; a name is looked up in its list,
  never with `valueOf`). `NotesGame.SCALES` was appended last. `notes_game` (the remembered game, until 2026-12-03), `hold_beats`
  (Hold's climb, until 2026-11-28), and `scale_play` and `scale_span` (the scales game's scale and/or arpeggio and its one range for all,
  until 2026-12-04) are read and written by nothing now (`SettingsStore` no longer has methods for `notes_game` and `hold_beats`,
  and its scales methods pass `scale_play` and `scale_span` by): a phone keeps the old values, so do not reuse any of these names.
- **Hold** (2026-11-28, `DESIGN.md`, "Hold"): every balloon asks a full bar, four beats at 60 (the user after the child's
  first test); a balloon pops only when full, as the prize (the child's idea), and a dropped one shrinks and never pops;
  no sound with the pop; loudness, tuning and time held past full are never
  judged (pushed is measured against the note's own start, and is a remark only); 💨 never stands on the line while she
  holds; Hold's tile shows its microphone card at once when the phone has not allowed the microphone, and Not now goes to
  the grid; the microphone is open only while Hold's
  balloon is on screen (not under the picker, on the summary, on the grid or with the tab left), and the tick is a run's
  (`Owner.RUN`), ended at once on a drop; Hold adds nothing to the sticker book; a recording of a round is a child's
  playing and is never committed.
- **Scales** (2026-12-03, `DESIGN.md`, "Scales"; spec `docs/superpowers/specs/2026-12-03-notes-scales-game-design.md`, and for Pick and
  how far `2026-12-04-scales-lighter-pick-design.md`): she plays a scale or an arpeggio from memory, since 2026-12-04 a chromatic scale
  or a seventh too, and the game waits for each note. Nothing is judged but which note: not timing, speed, breaths,
  tongued or slurred, loudness or tuning within the semitone, and the app plays no sound in a round. A right note is the wanted one in
  its own octave or the semitone above it locked within 75 cents (`isOwnNote`, one rule with Hold's). A wrong note is another note's
  start that holds `ScaleRules.strayMs` (120 ms) and is judged only on a frame the tracker shows (never while the next note locks, nor
  on a frame that heard nothing: a window that ran out on any frame judged a stray slurred on to the right note a miss). 120 and the
  game's own tracker (a three-frame median, `ScaleGame.TRACKER_RULES`; Hold and Listen to me keep the shared five) were kept by
  ruling after the sweep of 2026-12-03 over the recorded runs, whose numbers are in `ScaleRules`' KDoc: move either only from a new
  sweep (`sessions` skill). Nothing before the tonic is a miss but the tonic's letter in another octave (a scale an octave off is
  another scale: "Try again", then shown); an onset outside the flute's range, or more than `lowestSlip` (2 semitones) under the
  round's lowest note, is no note, and its start ends a stray waiting on its window but not the wrong note held on (an octave
  flicker inside a held wrong note is one miss; silence ends it); a note the phone did not hear (the note after
  it holds the window) is taken as played, `second`, and its dot is faint. The first miss shakes the slot ("Try again"), the second shows the note and its fingering
  (a faint dot): no note is shown but the tonic and a note after its second miss. The microphone is open only while the staff is on
  screen (not under the picker, on the summary, on the grid or with the tab left), the screen awake only while a note sounds, and
  without the permission the card is Hold's, Not now to the grid. A round with every note heard and none shown fills a fifth of its
  thing's sticker (a key's scale and its arpeggio are two stickers since 2026-12-04), one with a shown note takes one back (never
  below empty), one with a note the phone did not hear but none shown leaves it as it was (the user's ruling of 2026-12-03: a skipped
  note earns nothing in a memory game, and the phone's miss costs nothing), and five fifths is learned for good; a scales round adds
  nothing to the notes' sticker book. No number on the screen: Pick's button on the game screen shows every chosen thing but for the one "…"
  of the sideways summary (2026-12-08, below), a Pick tile's beads end in a "…" that is itself one of the beads it holds (five things
  and "…" in six at 411 dp, `tileBeads`), and a range is words and a picture of three bars. A bead says its thing's whole label (B♭,
  f♯; Es, fis: never the first letter alone, which made E and E♭, A and A♭, f and f♯ one bead), fitted to the bead (`PickBead`). Pick's
  row labels grow with the text (13 sp) and stay one size; every sticker and chip takes a tap in 48 x 48 dp at least, its drawing unchanged
  (`HitAreas`), and no chip's tap area meets a sticker's (`FORMS_GAP`, 2026-12-07: where they met, a tap just over a chip went to the
  nearer sticker). The staff's spoken name follows the shape: "Your scale" (a chromatic scale too), "Your arpeggio" (a seventh too).
  Turned down by the spec, do not add: a note shown before she plays it, a tick, a speed control, a level or a badge, a view that only
  explains. A recording of a round is a child's playing and is never committed.
- **Scales: Pick and how far** (2026-12-04, `DESIGN.md`, "Scales": "Pick" and "The hero row"; the user's "ok" on the drawing, in place
  of "keys, then three choices", whose Play and How far rows are gone): Pick opens on its four pictures every time, and no way out of it
  leaves a page open (`ScalesPickSidewaysTest`'s `scales_pick_always_opens_on_the_four_pictures`); a page holds its kind's stickers and
  nothing else; OK, the ⬅️ and the phone's Back go one level back. At least one thing stays chosen over the four pages together, and a
  page may be empty. No level scrolls at 360 x 602 dp, or at 640 x 360 on its side. How far is each thing's own and is set only by a tap
  on the scale's name (`ScaleNameButton`): no figure, and no button on the summary or while the fingering shows. Do not add a third chip
  "More" (turned down by the user, "looks very packed") or a fifth tile on the grid (dropped in the design the user approved).
- **Scales: the bigger staff, the tray and the dots** (2026-12-08, `DESIGN.md`, "Scales": "The card and the staff", "Pick's button, the
  tray", "The dots", and sideways "Pick in the column's corner"; spec
  `docs/superpowers/specs/2026-12-08-scales-bigger-staff-and-pick-tray-design.md`; the user: "game itself has very small notes lines, I
  think it should be bigger, and it should show everyhting that has been selected so user knows what is picked", then "A, let's make this
  bigger also"):
  - The staff's line gap is 16 dp at most (`ScaleStaffGeometry.MAX_LINE_GAP`; 10 until then) and no card draws it smaller than it was.
    Two promises hold at 16: at least three played notes in sight on a 411 dp phone in every key, at least two on a 360 dp one. The row
    has two clip lines, the heads and signs at `clipLeft` and the name pills at `pillsClipLeft`: one clip for both cut a first column's sharp.
  - Pick on the game screen shows everything chosen. Upright it is a tray, a full-width button under the full-width name button (the
    fingering, or the summary's headline), and it never ends in "…" there. It is one button: no bead takes a tap of its own, and a screen
    reader hears "Choose scales". Its word has a room of its own, so large text never takes the beads'. On a phone on its side Pick stays
    in the column: on the question its foot stands on the column's foot and it grows upward, on the summary it stands centered between the
    ⬅️ and Again. It never reaches the ⬅️ or Again. It shows everything chosen but for one plain "…" on the summary, where even 12 dp
    beads do not hold the choice. Do not put Pick back beside the name, nor bring back a cap of five beads.
  - The tab's least height for the question and the summary is 602 dp plus the tray's growth (`ScalePickTrayGeometry.growth`), so the
    card under a taller tray is never less than at 602; the picker, Find, Hear and Hold keep 602.
  - The dots are 12 dp at most in a row 40 dp tall, and never smaller than the rule of 2026-12-04 made them (`dotsLook`).
  - The notes games' and Hold's Pick (`PickButton`, `PickShell`, `SidewaysPickButton`) and Pick's two levels are as they were, to the pixel.
- Sideways the tab never scrolls at 360 dp tall or more: scrolling would fight the slide. The round's places are 28 dp and
  7 apart on every phone there (since 2026-12-03, when the ⬅️'s 48 dp took the place of the three pills' 102: they were
  23 and 4 under 400 dp tall from Hold's third pill, 2026-11-28, and 28 and 7 before it).
- Whatever holds a `NoteKey` must not clip it: a known note's star hangs outside the outline.
- Turned down, do not add: a letter bubble for Hear's given note, numbers under the slots, dropping
  the given note, a tutorial overlay (2026-11-09); a sticker album screen, a path across rounds,
  auto-unlocking notes, daily streaks, mixing Find and Hear in one round (2026-11-07); a two-column
  split of Find's staff.
- **A name fits its place in every language** (since 2026-12-17, four more languages: fixed do's "Sol⁴" and "Do♯⁴" are the
  widest names; spec `docs/superpowers/specs/2026-12-17-four-more-languages-design.md`, "Names that do not fit"). The place keeps
  its size and the name shrinks to a floor in dp, or a round thing widens into a pill; nothing else moves. Hold's balloon lowers
  its name where it is wider than the body's inside at its height (`HoldGeometry.nameFont`; English and Croatian keep their
  size; laid out once a frame since 2026-12-19, a lowered name being the full-size layout drawn smaller, `fitBalloonName`), a flown balloon's letter likewise (`RoundProgress`); the picker's keys are narrower where a row is wider than the card
  (each row's B had 0 dp on a 360 dp phone); the tray counts a bead that widened into a pill (`ScalePickTrayGeometry.widthOf`
  reads each bead's width); Pick's beads on the 100 dp column on its side shrink their labels to 5 dp
  (`SidewaysGeometry.pickLabelFloor`) so seven fit. The flown balloons' small fixed-do letters (4 to 5.6 dp, "Sol♯" the smallest, about German's size) were judged on the emulator
  and kept as they are (the user's yes, 2026-12-18).
- "As built and not ruled" and "Known limitations" in `DESIGN.md` were seen and left: do not fix
  them without asking.
- Log event names under `FA.Notes` are stable: `notes.phrase`, `notes.round`, `notes.known`, `notes.game` and `notes.grid`
  (a tile opened a game; the grid came back and by what), Hold's `notes.hold`, `notes.balloon`, `notes.hold_round`,
  `notes.hold_error`, and the scales game's `notes.scale`, `notes.scale_note`, `notes.scale_round`, `notes.scale_error` and, since
  2026-12-04, `notes.scale_far` (the name button; `notes.scale`'s `key` is the thing's stored name since that day; `DESIGN.md`,
  "Logging").

## Read first (`DESIGN.md`)

| Before changing | Read |
|---|---|
| Find: the staff, the touch and slide, the round | the first section |
| What the tab shows, the hero row, text sizes | "The tab on screen" |
| The grid, opening a game, the ⬅️ and the way back | "The two games" |
| Hear: phrases, the staircase, the slots, the pace, who starts a phrase | "Hear" |
| Hold: its rules and numbers, the balloon, the microphone, the tick, the summary's 🎈 | "Hold" |
| Scales: rules, stray window and sweep, staff and dots, name button, Pick (pictures, pages, the tray), sticker, stored names, recordings | "Scales"; the corner on its side: "Sideways" |
| Progress per note, the picker's keys, the summary's keys and its fit | "The sticker book" |
| The burst, the perfect round | "Celebrations" |
| A phone on its side; a tablet | "Sideways", "Tablets" |
| Strings | "Strings" |

## Tests

`ScalesGatePictures` is a picture tool, not a check: it writes the scales screens' pictures to `build/reports/scales-gate/`
only with `-Pgate=1`. What each screen test pins is listed in `DESIGN.md`, "Tests".
