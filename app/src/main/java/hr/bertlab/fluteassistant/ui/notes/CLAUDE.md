# Note reading game

This file holds only what must not be broken. How the tab works, why, and who decided what is in
`DESIGN.md` beside it (not loaded by itself: read the section named under "Read first" before you
change that part).

## Where things are

- `domain/notes/`: pure Kotlin. `StaffNotes` (the fifteen notes and their places on the staff; the
  game keeps these white notes on purpose, while the flute's keys have every semitone since 2026-11-16,
  `domain/flute/FluteNotes`, so do not point the game at the flute's notes),
  `NotesRound` (one round of Find or Hear and its rules, `open`, `tapped` and `next`; it is also the
  tab's state, and keeps the notes, the book and the game for Hold too), `Phrases` (Hear's phrases and their staircase),
  `NoteProgress` (the sticker book), `NotesGame`; since 2026-11-28 Hold's rules: `HoldGame` (frames in, `HoldState` out),
  `HoldRules` (every number), `HoldRecorder` (what a debug build keeps of a round).
- `NotesViewModel`: keeps the current round, and Hold's beside it, and does what a round cannot: the sound, the
  waits, the storage and the log, and for Hold the microphone, the tick and the recording.
- `NotesContent(state, actions, hold = ...)`; `NotesSideways.kt` arranges the same pieces for a phone on its
  side. `NoteStaff(state, ...)` is the one staff both draw. `PracticeNotePicker`, `RoundSummary`,
  `RoundProgress`, `Celebrations`; Hold's `HoldScreen.kt` (its line, hero row, microphone card), `HoldStage`,
  `HoldGeometry`, `HoldSideways`, `BalloonRow`, `HoldUiState`. How Hold works and why: `DESIGN.md`, "Hold".

## Rules

- No numbers on screen: the summary is a trophy, the keys of the notes asked and Again, a sticker
  shows no count, and a screen reader hears none either but the round's score, on the trophy.
- The summary is one message (the user's pick of 2026-11-10): no tiles and no second row of stars in
  the card. The keys are the reward: large, in rows of up to five, their colour rising from where
  the round began. Do not add a tile, a streak, an aim or a speed back without the user.
- For a screen reader the staff's places are named by position ("Staff position N"), never by
  note, so it does not give the answer away. The feedback line and Hold's line speak by themselves, without their emoji
  (`AnnouncedLine`, since 2026-12-02, `../CLAUDE.md`, "The one line speaks"): the feedback line when it changes and
  "Try again" again for each new miss (`sayAgainFor`, the wrong taps), Hold's also as it comes.
- The three game pills (Find, Hear, Hold) stay on all three screens (asking, choosing notes, the summary). Do not move
  them off the other two to win back height. The one screen without them is Hold's microphone card (2026-11-28).
- Tapping the chosen pill does nothing. Choosing the other game or switching a note in the picker
  starts a fresh round; opening Pick starts nothing; leaving the tab resets the round and keeps the
  game.
- A cancelled touch answers nothing (`change.isConsumed`, the gesture's `finally`).
- A Hear phrase is asked for only while the staff is on screen: `NotesContent` calls
  `onPhraseShown` above the sideways branch, and the view model plays each `phraseId` once.
  `stopSound()` means "the screen went away".
- The sticker book: a first-try find adds one, only the first miss for an answered note takes one,
  and a known note (8) loses nothing. Nothing resets the book.
- Stored by name, never rename: the `NotesGame` entries and the keys `notes_game`, `note_progress`,
  `practice_notes` and `hold_flown` (`hold_beats`, Hold's climb until 2026-11-28, is read by nothing now: do not reuse
  the name).
- **Hold** (2026-11-28, `DESIGN.md`, "Hold"): every balloon asks a full bar, four beats at 60 (the user after the child's
  first test); a balloon pops only when full, as the prize (the child's idea), and a dropped one shrinks and never pops;
  no sound with the pop; loudness, tuning and time held past full are never
  judged (pushed is measured against the note's own start, and is a remark only); 💨 never stands on the line while she
  holds; Hold is remembered as the game only once the microphone is allowed; the microphone is open only while Hold's
  balloon is on screen (not under the picker, on the summary or with the tab left), and the tick is a run's
  (`Owner.RUN`), ended at once on a drop; Hold adds nothing to the sticker book; a recording of a round is a child's
  playing and is never committed.
- Sideways the tab never scrolls at 360 dp tall or more: scrolling would fight the slide.
- Whatever holds a `NoteKey` must not clip it: a known note's star hangs outside the outline.
- Turned down, do not add: a letter bubble for Hear's given note, numbers under the slots, dropping
  the given note, a tutorial overlay (2026-11-09); a sticker album screen, a path across rounds,
  auto-unlocking notes, daily streaks, mixing Find and Hear in one round (2026-11-07); a two-column
  split of Find's staff.
- "As built and not ruled" and "Known limitations" in `DESIGN.md` were seen and left: do not fix
  them without asking.
- Log event names under `FA.Notes` are stable: `notes.phrase`, `notes.round`, `notes.known`, and Hold's `notes.hold`,
  `notes.balloon`, `notes.hold_round`, `notes.hold_error` (`DESIGN.md`, "Logging").

## Read first (`DESIGN.md`)

| Before changing | Read |
|---|---|
| Find: the staff, the touch and slide, the round | the first section |
| What the tab shows, the hero row, text sizes | "The tab on screen" |
| The pills, switching games | "The two games" |
| Hear: phrases, the staircase, the slots, the pace, who starts a phrase | "Hear" |
| Hold: its rules and numbers, the balloon, the microphone, the tick, the summary's 🎈 | "Hold" |
| Progress per note, the picker's keys, the summary's keys and its fit | "The sticker book" |
| The burst, the perfect round | "Celebrations" |
| A phone on its side; a tablet | "Sideways", "Tablets" |
| Strings | "Strings" |

## Tests

- Rules, on the JVM with no dispatcher: `NotesRoundTest`, `PhrasesTest`, `NoteProgressTest`,
  `StaffNotesTest`, `NoteStaffColumnsTest`, `NoteStaffSymbolsTest`, `LetterDotsTest`, `RoundSummaryFitTest`, and Hold's
  `HoldGameTest`, `HoldGeometryTest`, `HoldPathTest` (real detector, synthetic flute).
- `NotesViewModelTest`: the sound, the waits, the saving and the log lines.
- On the emulator: `NotesScreenTest`, `NotesSidewaysTest` (what each pins is listed in
  `DESIGN.md`, "Tests").
