# Note reading game: design and history

The long text: how the notes tab works, why, and who decided what. It was this folder's CLAUDE.md
until 2026-11-10 (and part of the root one until 2026-11-02); `CLAUDE.md` beside it now holds only
the rules that must not be broken and says which part of this file to read before changing what.
It is not loaded by itself: open it when you change the notes tab.

Read with these names in mind (the refactor of 2026-11-10 moved the round's rules into
`domain/notes`; the behavior described below did not change): the tab's state and the round's
rules are one class, `NotesRound` (it was `NotesUiState`): `NotesRound.open` starts a round,
`tapped` judges a tap and `next` puts up the next note or phrase, and `NotesViewModel.onNoteTapped`
and the rest call them and add the sound, the waits, the storage and the log. `NotesContent` takes
the round and one `NotesActions` object, and `NoteStaff` takes the round.

This first part is Find, the original game. Since 2026-11-07 the tab has a second game, Hear, and a sticker book of
progress per note ("The two games" onwards); both use the same state, staff and touch.

`StaffNotes` (`domain/notes/`) is the pool: the naturals c1 to c3 (MIDI 60 to 84), fifteen
notes whose index in `ALL` is their place on the treble staff (0 = the ledger line below,
`LINE_POSITIONS` 2, 4, 6, 8, 10 are the lines, 14 = the second ledger line above);
`ledgerLinesFor` and `sanitize` (unknown or empty stored sets fall back to `DEFAULT_PRACTICE`,
c1 to g1) live there too. `NotesViewModel` (Activity-scoped; spec:
`docs/superpowers/specs/2026-10-22-note-reading-game-design.md`) runs one round of
`NotesRound.ROUND_LENGTH` (10) notes: `onNoteTapped(midi)` judges an answer (ignored while
`solved`, `roundOver` or Hear's `phrasePlaying`), a right tap sets `solved`, appends to `results` (true = first tap),
plays the note through the tuner's `ReferenceTonePlayer` at `TONE_VOLUME` and after
`FEEDBACK_MS` (1200) draws the next note (never the same twice in a row unless only one is
chosen) or ends the round; a wrong tap joins `wrongTaps`, becomes `lastWrongTap` (the cross that
gets the arrow) and zeroes the streak. `roundMillis`
is the time from the round's first tap to the tenth note found (`MonotonicClock`, so tests use
`FakeClock`), shown in the summary only as one of the metronome's animals (`NotesRound.speed`,
the time per note: cheetah up to 2 s, rabbit 3.5 s, duck 6 s, turtle 10 s, then the snail), as the
accuracy is only one to three stars (`aimStars`: 90 % and 70 %). The chosen
notes persist through `SettingsStore.savePracticeNotes` (`practice_notes`, a string set), the last one cannot be switched off, and any change to them starts a fresh round; the sound of
a found note can be switched off (`toggleSound`, `SettingsStore.saveNoteSound`, a switch row
under the picker's rows); `resetRound()` (what Again on the summary calls) throws the round away, `leaveTab()` is what
the tab bar calls when the tab is left (it throws the round away and closes the game, "The two games"), and `stopSound()` when the screen is disposed (it means "the screen went away" now, see Hear), so
the tuner's microphone does not hear the tone. Since 2026-12-01 a note is played as the flute tab plays a key
(`ReferenceTonePlayer` on a stream, `ui/tuner/CLAUDE.md`; the flute's steady note, as the tuner's: 0.9 s reaches into the
flute's own waver, and a note to tell by ear should hold its pitch): it lets itself go when its length is over and its room rings
on for a second and more, under the next note too, so nothing is stopped at a note's or a phrase's own end, and
`tonePlayer.stop()` is a hush, a tenth of a second's fade of the note and the rooms, only where silence is wanted:
a fresh round (a game switch, which is how Hold's balloon comes up with its microphone, a note switched in the picker,
a reset), the sound switched off, the screen gone (`NotesViewModel.silence`). A fresh round and the sound switch hush
only behind `tonePending` (a note this game started and has not silenced), so they never hush the tuner's note on the
shared player; the screen going (`stopSound`) hushes whatever sounds, which then can only be this game's. A `Random` is passed through an internal
secondary constructor for deterministic tests. `NoteStaff` draws the staff on a Canvas
(it takes all the height left in the stage and sizes the places from it; it shows the staff
and its two neighboring spaces, d1 to g2, plus the ledger-line places c1, a2, h2, c3 only as
far as a chosen note needs them, `StaffNotes.visiblePositions`, their ledger lines dashed; every
place a full-width band, the spaces tinted, the lines thick; a faint clef whose curl sits on the G
line (since 2026-11-24 the music font's, `ui/common/MusicSymbols`, as tall as the hand-built one it replaced and drawn at
0.3 as it is solid, and smaller only on a staff so tall for its width that it would reach the four-note phrase's
second slot, and drawn as its outline path since Android 7 to 8.1 drop a glyph that tall from their glyph cache; each found or placed note is the font's filled head in its letter's color with an ink edge, about the
drawn oval's size, the user's pick B; spec `2026-11-24-notes-staff-music-symbols-design.md`, sizes in `NoteStaffSymbols`;
the see-through note under a finger stays a drawn dashed oval of the head's size); one note column in the middle of the width, clear of a right-handed
finger sliding on the right, after the user rejected a two-column split; Hear's phrase columns
are another thing, answered one after the other). The child answers by touch and slide: a finger down shows a see-through note
on the nearest place and turns its band yellow (`placing`, hoisted to `OpenGame` for the
"Slide, let go" line and for Hear's speaker bubble, which waits while a finger is down), it follows the finger with a haptic tick per place, lifting it answers,
sliding off the staff cancels. A canceled touch answers nothing (the system taking the touch back, or the staff going
away under the finger, as when a second finger opens Pick): Compose ends it with a lift already consumed, which the
gesture tells from a child letting go (`change.isConsumed`), and the place goes with it (the gesture's `finally`, which
also covers the staff locking under a finger). Until the fix wave of 2026-11-07 such a cancel answered the note under
the finger. Pinned by `a_canceled_touch_answers_nothing`, `a_plain_down_and_up_answers_the_place` and
`a_finger_left_down_is_forgotten_when_the_question_goes`. A miss is a cross inside its own place (`CROSS_RADIUS` 0.45 of the
pitch, so it never hides the place next to it), the latest with a ⬆️/⬇️ arrow toward the right
place; the found note is a head in its letter's color with sparkles. Over the canvas sits a
column of fifteen full-width places that take no touches but are buttons for accessibility,
named "Staff position N" counted from the bottom, never the note, so a screen reader does not
give the answer away; their semantic click answers at once.

## The tab on screen

Moved here from the root CLAUDE.md on 2026-11-05; the games and the sticker book came on 2026-11-07.

The notes tab opens on a grid of its games, every visit ("The two games"). An open game is, from the top, the back row
(the round ⬅️ and, while a note is asked for, one feedback line beside it), then one hero row (the
streak as up to five flames, sized in dp as pictures, since five at a larger text size would not fit their pill, the
note's bubble or, in Hear, the speaker bubble, and a "Pick" button with a dot per chosen letter) over a stage with the
staff, and ten round places at the bottom. The line stood under the staff, in the stage, until 2026-11-18, when the
user asked for it under the game pills ("move ... below buttons find and hear") so that every tab reads in one order,
the words, the buttons, the content (`../CLAUDE.md`, "One order"); up there the hand sliding on the staff, which comes
from below, does not cover it either. Since 2026-12-03 the pills are gone and the line stands in the back row, in the room
beside the ⬅️. The picker and the summary keep that row with the ⬅️ and no words, so the ⬅️ never moves and the hero
row stands at the same height on all three screens (until then the picker's and the summary's stood 54 dp higher: the
line had a row of its own, and an empty one there would have taken that room from the summary's keys). The round places hold a star for first time, a faint star for a retry
and yellow for the current note. "Pick" swaps the staff for the picker in place (no dialog): the fifteen notes in octave
rows, highest on top, each chosen key a sticker that fills as the note is learned ("The sticker book"), the "Sound"
switch row and a big OK, the way back (so are the ⬅️, since 2026-12-03, and the phone's Back, `ui/DESIGN.md`). The end-of-round summary has no numbers on screen either: a trophy, the
keys of the notes asked, large, and Again ("The summary is one message" under "The sticker book").

The hero row is 76 dp (it was 96 until the pills took their height) and the word "Find" that stood over the bubble is
gone: the pill named the game, and now the grid's tile does. `NotesMinHeight` is 602 dp since 2026-12-03 (623 from
2026-11-07 to then, 560 before the pills: the pills' 64 dp and the 5 under them and the column gap of 14, less the 20 the
hero row gave back). The back row's 48 dp took the place of the pills (64 and 5 under them), the line's 40 and the gap of
14 between, so the picker and the summary gain 21 dp at a given tab height, and the minimum is measured from the summary,
the tightest of the three screens: its stage at the minimum is the 352 dp inside it was at 623, and the question's and the
picker's are as tall (`the_card_at_the_tabs_minimum_is_as_tall_as_the_summarys_was`). While a note is asked for, the line no
longer has a row of its own, so a game's card is 75 dp taller than before the grid (83 less the 8 that the back row's 48
takes over the line's 40; `the_card_is_75_dp_taller_while_asking_than_before`). The scales game's question and summary add to the
602 what their Pick tray is taller than its own height (2026-12-08, `OpenGame`, "Scales": 34 dp with all forty-two things chosen on a 411 dp phone, more on a 360 dp one in Croatian, so
the card under the tray is never less than at 602 dp); Find, Hear and Hold keep 602.

At large text the upright Pick button holds together like the sideways one (2026-11-07, the user's call, on
phones and tablets alike): the backpack is in dp, the word keeps 6 dp from the outline, and it shrinks to fit
the width and `PickWordHeight` (`autoSize`, floor 8 dp). Before, "Odaberi" broke inside the word from 1.5 x text
and the dots were cut. At normal text nothing moved. Since 2026-12-04 the word's row keeps 9 dp from the sides, the
backpack's text box is held to its 20 dp picture and the word stands 4 dp after it (`PickShell`, the notes' Pick and, until
2026-12-08, the scales game's, whose Pick became the tray, "Scales"): the end of "Odaberi" touched the outline's rounded end on a 360 dp phone, at the text's size and at
twice it. The beads' row keeps 6. A test of the word's size must go by its width:
`layoutInput.style.fontSize` keeps the size the text was given, whatever `autoSize` chose. The picker's title in the
76 dp row does the same: it shrinks from 30 sp to 14 beside a backpack in dp (32), so the row holds it at large text.
The summary's headline beside Pick shrinks from 28 sp to 11 dp (`HeadlineFloor`; at twice the text "💪 Keep practicing!"
was cut at 18 on a 411 dp phone and at 16 on a 360 dp one, where it has 204 dp and needs a font of at most about 22.7
dp. The floor was 11 sp, 22 dp there, until 2026-12-03, when it became dp as a word's floor is: the headline still takes
the largest size that fits; the scales game's has its row to itself since 2026-12-08, centered, and shrinks the same). All four headlines and the title are pinned whole at twice the text in every language (both until
2026-12-17), on the 411 dp emulator and in a 360 dp window
(`the_picker_title_and_the_headline_fit_the_hero_row_at_twice_the_text_in_every_language`,
`..._fit_a_360_dp_phone_at_twice_the_text_in_every_language`).

## The two games

Since 2026-11-07; spec `docs/superpowers/specs/2026-11-07-notes-hear-and-sticker-book-design.md` (the calls and who
made them are listed at its end). The user said the tab "has room for improvement", asked for melodic dictation as a
new mode and for the note game to be gamified more, and from three drawn places for the switch chose two pills on top
of the tab, the tuner's own pattern. The mockups are `.superpowers/brainstorm/11082-1794036686/content/notes-modes-v2.html`
(local only, drawn at true size from `NoteStaff`'s formula). Hold made it three games on 2026-11-28 (the heading kept its
name), and on 2026-12-03 the pills gave way to a grid:

**The grid of games** (the user's decision of 2026-12-03, while the scales game was being designed: "consider putting all
games in grid layer as pre-view so user can pick a game and open a game without buttons, that would open much more space
for game UI"; spec `docs/superpowers/specs/2026-12-03-notes-game-grid-design.md`). From true-size mockups the user picked:
the tab opens on the grid **every time** (A), each tile **a small picture of its game** (B), and the way back **a round
⬅️ beside the line** (1), with the phone's Back as well. Each game gains what the pill row took (64 dp, its 5 dp shadow and
the 14 dp under it), which a child used once a visit, and the room goes to the staff and the balloon; a fourth game no
longer squeezes four pills into a row (at 360 dp "🪜 Ljestvice" only fitted at 11 sp). The rule it reverses, of 2026-11-07,
was that the pills stay on all three screens "so the frame never rearranges and a child can pick the other game straight
from the summary": from the summary she now goes back to the grid with ⬅️ and picks there, one tap more, the user's choice.

- **State.** `NotesRound.gameOpen` says whether a game is open: false in a new tab (and in the round `closeGame` and
  `leaveTab` leave), so `NotesContent` shows the grid, and `OpenGame` once a tile has opened a game. A round that replaces
  another (Again, a note switched in the picker) is told its openness by `NotesViewModel`, the one owner of it, and never
  takes it from the round it replaces. The closed tab holds a Find round (`game = FIND`), so "the grid is up" implies Find:
  Hear's phrase and Hold's microphone cannot start under it, and the grid's branch stands above the card, the balloon's effects
  and the sideways branch in `NotesContent`.
- **Upright** (`GameGrid.kt`): the tiles two to a row between the top bar and the tab bar, 16 dp apart, the rows sharing the
  room, an odd last tile centered under the others and as wide as they are (three games: two on top and one under; four, since the scales
  game on 2026-12-03, two by two). A tile is a `ChunkyButton` card (corner 32, depth 6, the `raised` color) with a picture 100 dp tall (at most 150
  wide) over the game's word (`find_note`, `hear_game`, `hold_game`: "🔎 Find", "👂 Hear", "🎈 Hold", the pills' words, the emoji
  inside the word; and since 2026-12-03 `scales_game`: "🪜 Scales" / "🪜 Ljestvice"), the word shrinking from 26 sp to `WordFloor` in dp as the pills' did, with 10 dp of air each side so the
  picture clears the outline on a 360 dp phone. Under 200 dp a row (`TileMinHeight`) the grid scrolls, so a tile never squeezes
  its picture and word at large text (`a_short_tab_scrolls_the_grid_and_squeezes_no_tile`).
- **The pictures** are drawn in Canvas, in the theme's colors (so by night too) and the notes' own (`noteColor`), from the
  game's own pieces, and say nothing in words: Find a staff with Find's slot and its ❓; Hear the same with G4 and B4 placed in
  their letters' colors and a slot for the next; Hold a still balloon in G's color with its letter (`BalloonStill`, beside
  `HoldStage`'s own drawing, which it calls); Scales (2026-12-03) a rising run of four heads, E F G A in their letters' colors, and the
  slot for the next note (the same `MiniStaff`). A screen reader does not hear a picture: it hears each tile as a button with its
  word, in a group named "Game" (`notes_game`, the name the pills' group had).
- **Sideways** (`GameGridSideways`; drawn at 915, 800 and 640 dp wide at the build's first gate): one row, `SidewaysGeometry.MARGIN`
  (8) from the room's edges and 12 dp between the tiles, each as tall as the room and as wide as the count of games shares it
  (a third for three, a quarter for four: the scales game's tile needed no new rule), corner 28, the picture growing with
  the tile up to one and a half times its upright size (225 x 150 at 915 dp wide with three tiles), the word 24, 20 or 18 sp by the tile's
  width and shrinking to `WordFloor`. It never scrolls. With four tiles (since 2026-12-03) "Ljestvice" stands in a quarter-width
  tile at 640 x 360: `NotesSidewaysTest`'s tile-word tests run the four words in every language (both until 2026-12-17) at three
  phones and at 1x, 1.5x and 2x text (`sideways_the_tile_words_keep_whole_in_every_language_at_twice_the_text` and its
  siblings), and upright `the_tile_words_keep_whole_at_twice_the_text_in_every_language` has the fourth.
- **A tap on a tile** opens that game with a fresh round over the chosen notes, also the game that was open last (`openGame`;
  `notes.game` in the log). Hold without the microphone shows its card first ("Hold", below); the phone's word about the
  microphone is told to the view model before Hold shows (`onHoldPermission`). Nothing is remembered: `notes_game` is neither
  read nor written, the key stays unused and is never renamed or reused (as `hold_beats`), and `SettingsStore` has no method
  for it. A tap on the open tab in the tab bar does nothing, as on every tab.
- **The way back.** No game screen shows pills. The round ⬅️ (`GameBackKey`, 48 dp, a `ChunkyButton`, "Back to the games" /
  "Natrag na igre" to a screen reader) starts the back row upright, the line's words centered on its middle in the room beside
  it, and heads the right column sideways ("Sideways"). It stands in the same place on the question, the picker and the
  summary. On the picker both it and the phone's Back close the picker, the notes as chosen, as OK does (Claude's call, so a
  child has one place to look), and there the key is "Back to the game" / "Natrag na igru" to a screen reader, named for what
  it does. On a page of the scales game's Pick (since 2026-12-04, "Scales") they go one level back, to its four pictures, as the page's
  OK does, and the key is "Back to the pictures" / "Natrag na slike" there (Claude's call: the key says where it goes); on the four
  pictures they close Pick. One rule says it for OK, the ⬅️ and the phone's Back, upright and on its side (`pickerBack` in `OpenGame`).
  In a game the ⬅️ and the phone's Back go to the grid (`closeGame`; `notes.grid` in the log, `via` `back_key` or
  `back_button`); on the grid Back is the phone's and leaves the app. The two `BackHandler`s stand in `OpenGame`, above the
  sideways branch, and are never both on (the picker's, then the game's, which is off while Hold's card shows), so the order
  they were added in decides nothing (`back_closes_the_picker_first`, `the_back_key_and_the_phones_back_go_to_the_grid`).
  Hold's microphone card has no ⬅️ and keeps its own Back, Not now, which goes to the grid too (`not_now`).
- **Leaving the tab** resets the round and closes the game, so the next visit opens the grid (`MainScreen`'s `onLeaveTab`,
  `leaveTab`; nothing is logged as `notes.grid`, as the child did not choose it).
- **The next game avoids what the child saw, not what the grid holds.** The grid's own round is a hidden Find round nobody
  saw, so a game opened from it must not avoid that round's note (Find, Hear's first note and Hold's first balloon could ask
  again the note just left, and the debug recording would name a hidden note as Hold's `previous`). `NotesViewModel` keeps
  the game the grid replaced (`lastSeen`: its round with the note on screen as its `currentMidi`, Hold's balloon where the
  round's own is a hidden Find note, or Find's note) when `closeGame` or `leaveTab` close it, and `startRound` gives it to
  `NotesRound.open` and `newHoldRound` as `previous` where the round replaced is the grid; the sound and the book still come from the grid's round. Leaving the tab over the grid
  (a switch to another tab and back) keeps it; a game opened forgets it (`a game opened from the grid never starts on the note just
  left` and its three companions in `NotesViewModelTest`). Before any game was left there is nothing kept, so the first game of a fresh tab
  avoids nothing: the grid's round is the only one there has been, and nobody saw it. **After the scales game the next round avoids nothing** (2026-12-03, found
  in the scales game's review and fixed there): a scales staff runs a whole scale and shows no one note, so `shown` gives the scales round
  as null (`lastSeen` is null) and `startRound` hands that null to `NotesRound.open` as `avoid`, which is a parameter of its own
  (`previous` unless told otherwise) so that the phrase counter still goes on from the round replaced. Otherwise the next Find would have avoided the hidden
  Find round under the scales game, a note nobody saw (`after the scales game the next round avoids nothing`, `NotesViewModelTest`).
- **A double tap does not reach a tile.** The ⬅️ that closes a game lies where a tile stands once the grid replaces the game
  (upright the top left, Find's corner; sideways it heads the right column, inside Hold's tile), and Hold card's Not now,
  low in the middle, where the centered Hold tile lands: the second tap of a double tap would open a game the child did not
  choose, the spec's anti-goal. For `doubleTapTimeoutMillis` after it comes up the grid takes every touch itself: a
  pointer filter on the grid (`pointerInput`, initial pass) consumes the pointer events while a flag that a `LaunchedEffect`
  sets is off, so a tile never sees the press (no press look, no click) and a slow double tap, whose second press begins
  inside the wait and is let go after it, opens nothing either (a check in `onClick` counted until the release and showed the
  press). The flag is the grid's, above the upright and sideways layouts, so a turn does not start the wait again. Nothing
  shows it: no faded tile. Since 2026-12-04 the guard is one modifier, `Modifier.seesNoTouchForADoubleTap` (`DoubleTapWait.kt`, the
  grid's code moved word for word), which each level of the scales game's Pick wears too ("Scales", "Pick"): what was the grid's alone
  is shared, so a change to it changes both. A screen reader's own activation of a tile is not a touch and is not held back. A test that
  taps a tile lets the clock pass that time first (`a_double_tap_on_the_back_key_opens_no_tile`,
  `a_double_tap_on_not_now_opens_no_tile`, `a_press_that_begins_inside_the_wait_shows_no_press_and_opens_nothing_when_let_go_after_it`,
  and sideways `sideways_a_double_tap_on_the_back_key_opens_no_tile`,
  `sideways_a_turn_inside_the_wait_neither_lifts_it_nor_starts_it_again`).
- **Not done, on purpose:** a remembered game, a tile that opens a game the child did not tap, words that only explain (the
  pictures show the game and do not tell how to play it), a number anywhere.
- **Afterwards, not in this build:** the Play store pictures and the website guide's notes pictures still show the pills; they
  are retaken at the next release (`tools/play-screenshots.sh`, `npm run store-shots`, the guide's shots). The scripts
  open a game from the grid now: `tools/play-screenshots.sh` taps the Find tile (Hear's and Hold's for the guide, with the
  ⬅️ between them) after the Notes tab, and `tools/guide-shots/GuideShots.kt` builds Hold's round with `gameOpen = true`.

What is true of the games however they are chosen:

- `NotesGame` (`domain/notes/`) is FIND, HEAR, since 2026-11-28 HOLD ("Hold", below) and, since 2026-12-03, SCALES ("Scales", below),
  appended last; never rename an entry (the log writes the names: `notes.round game=HEAR`, `notes.game game=hear`). Until
  2026-12-03 the game was stored by name (`notes_game`; an unknown name read as Find, and Hold was stored only once the
  microphone was allowed); a phone may still hold the key, which nothing reads. The pills were `ui/common/ModeChoice`, lifted
  from the tuner's `TunerModeChoice` so both tabs shared one: 64 dp tall, 12 apart, 5 under, the chosen one in
  `FluteColors.chosen`, a "Game" group for a screen reader, the emoji inside the word (`find_note`, `hear_game`). The word
  shrank to fit at large text (`autoSize`, floor 12 dp) rather than end in an ellipsis: "👂 Slušaj" was cut short at twice
  the text on a 360 dp phone (the fix wave of 2026-11-07, for the tuner's pills as well). The tiles' words do the same,
  pinned by `the_tile_words_keep_whole_at_twice_the_text_in_every_language` at 360 and 411 dp wide; `ModeChoice` is the
  tuner's alone now.
- The pills stood on all three screens (asking, choosing notes, the summary) until 2026-12-03. That is why the picker's title
  and the summary's headline sit in the 76 dp hero row, where they stay.
- Every tile starts a fresh round, as choosing other notes does: a score belongs to one game and one set of notes. Again
  starts one, and so does a note switched on or off in the picker, while opening Pick starts nothing. (A tap on the chosen
  pill did nothing, ruled 2026-11-07, so that a re-tap would not throw the round away; a tile is tapped from a grid, where
  there is no round to lose.)
- In Hear the bubble slot holds the speaker bubble, `HearAgainBubble` (68 dp, the speaker 34 dp, "Hear it again"),
  which plays the phrase again. The note's bubble would give the answer away. It is disabled while a finger is on the
  staff, since a touch there is an answer; `placing` is hoisted into `OpenGame` for it. Sideways the same bubble
  fills the panel's 108 dp. It is the only addition that Hear makes to Find's playing screen.

## Hear

A second way to play the same staff: the phone plays a short phrase, the staff shows its first note, and the child
writes the rest by ear with the same slide-and-let-go. Judging is per note exactly as in Find: a first-try placement is
a star in the places row and one more flame; a miss shows the cross and the arrow, "Try again", zeroes the flames, and
the note counts as not first try. The child tries until the note lands. The round is still ten answered notes; the
given notes do not count.

- **Phrases** (`Phrases`, `domain/notes/`): 2 to 4 notes (`MIN_LENGTH`, `MAX_LENGTH`) from the chosen notes, so Pick
  governs both games. `draw`: the first note at random, not the first note of the previous phrase when there is a
  choice; each next note within a third (`REACH` 2 staff places up or down), never the same note; when no chosen note
  is that close, any other chosen note; with one note chosen, that note again (a repetition game, harmless). Candidates
  are sorted before the `Random` picks, so a seed gives the same phrase. Steps and thirds because a beginner hears
  steps long before leaps.
- **The staircase** (`nextLength`, `lengthFor`): a round opens with two notes. After a phrase with no miss the next has
  one more, up to four; after a phrase with a miss, one fewer, down to two (`phraseClean`). The given note comes free,
  so the last phrase is one longer than the notes left (`lengthFor`) and may be shorter than the staircase says. Every
  round starts at two again; nothing about the length is stored. The user chose "start at two and grow"; the down-step
  and the fresh start are Claude's calls.
- **On the staff**: the first note is given, a head in its letter's color with no sparkles, and `currentMidi` is the
  note to place, `phrase[placed]`. The phrase stands left to right in columns `0.5 + (i - (n - 1) / 2) * 0.16` of the
  width (`phraseColumns` in `NoteStaff.kt`: two notes at 0.42 and 0.58, four at 0.26 to 0.74), clear of the clef and
  of the sliding finger. The column being answered carries what Find's single column carries: the see-through note, the
  dashed stubs of the far places, the crosses, the arrow and the last note's sparkles. Placed notes stay as heads in
  their colors, so the phrase builds up. Find is a phrase of one with nothing given, so one drawing path serves both.
  The user rejected a two-column split of Find's staff; that is a different thing from these columns, which the child
  answers one after the other.
- **The slots** (the first child test, 2026-11-09; spec: "Revision 2026-11-09" in the Hear spec above). The user watched
  a child play Hear and said: "note is too short in Hear mode, it should last longer, it has confused player what needs
  to be done, why first one is marked and second is not", and asked to "reduce cognitive load and update UI so it is
  more intuitive what needs to be done". The staff showed only the given note, nothing stood for the note to place, and
  the line under it was empty. Now every note still to find has a slot in its column (`slot` in `NoteStaff.kt`): a tall
  dashed capsule from the top edge of the top place to the bottom edge of the bottom one, round-ended, with a ❓
  (U+2753) in the middle, 1.4 pitches tall. Its half width is a pitch, or 0.42 of a column step where that is less, so
  neighbors keep a gap on a narrow staff. The note to place is pale yellow (`Sun` at 0.28) with a dashed outline
  (3 dp, 6 on and 4 off) in `colors.text`, ink by day and white by night, as the staff's lines are: `colors.outline` is
  almost the card's own navy at night and the dashes were lost (2026-11-09, from the first screenshots). The later ones
  have no fill, the light `colors.border` outline and a ❓ at 0.35, so the child sees how many are left. The slots are
  drawn after the bands, lines and clef and before every note, so a slot never hides one; none is drawn
  for the note just found (its head stands there). Find has the same slot in its one column until its note is found
  (`slotIndices`, since 2026-11-10: "Find says what to do" below). The ❓ steps aside for what stands in its place: while a finger is
  down the current slot loses its ❓ (the see-through note takes its place and slides inside the capsule, and the yellow
  band crosses it, so column and place make a crosshair), and while a wrong tap stands the current slot and the later
  ones all lose theirs, because the cross and the arrow are drawn over the middle of the column and landed on a ❓
  (the capsules stay, so the child still sees what is left). The ❓ comes back with the next note. The dashed ledger
  stub of a far place (c1) in the current column is cut to the slot's half width and clipped to the capsule (a
  `clipPath` of its rounded rect) while that slot is drawn, so it stays inside the capsule and does not poke out: cut
  to the half width alone it still poked about 2 dp out at the capsule's rounded end, where the capsule is narrower
  than that; the stubs of a head's own ledger lines are as before. The faded ❓ is drawn into a layer
  with alpha (one `Paint`, made once), as `drawText`'s alpha fades only the color, and an emoji brings its own. Pinned
  by `the_note_to_find_has_a_slot_and_later_notes_fainter_ones`,
  `the_question_mark_gives_way_to_the_finger`, `a_miss_takes_the_question_marks_off_the_slots_and_keeps_the_capsules`,
  `the_slot_of_the_note_to_find_has_a_bright_outline_at_night` and `the_far_places_stub_stays_inside_the_slot`.
- **Find says what to do** (2026-11-10, from the review of that day, which the user answered with "start"). Hear
  got its slot and its line after the first child test; Find, the game the tab opens on, still showed a name, an
  empty staff and an empty line until a finger was down: the same nothing. Now Find's column has the current slot
  (the pale yellow capsule with the ❓, which steps aside for the finger and for a miss's cross exactly as in Hear)
  until its note is found, and the feedback line says "👆 Slide, let go" at rest as well as while a finger is down,
  so no new words were needed. Whether "Povuci i pusti" at rest reads as "drag the bubble down" is for a child to
  show; "❓ Nađi notu", Hear's own shape, is the one-string swap if it does. Pinned by `NoteStaffColumnsTest`,
  `find_says_how_to_answer_before_the_first_touch` and, on the emulator, `find_has_a_slot_for_the_note_to_find`.
- **The sound lights its note.** `NotesRound.sounding` is the index in `phrase` of the note sounding during a
  playback (null in the breath before it, in the gaps and when nothing plays). `NoteStaff` lights that index: a head
  gets a halo behind it (`Sun` at 0.7, 1 pitch round it, or less where the next capsule's edge is nearer, a column step
  less the slot's half width: 1.15 touched the next capsule at true size, and a pitch still does on a tall narrow
  staff, as in the tests' whole-screen window), a slot is filled `Sun` at 0.75 and its ❓ grows to 1.6 pitches at full
  alpha. First sound, first note; second sound, the ❓. The playback after the last note lights the child's own notes
  the same way. Nothing animates: the state flips per note,
  which is the pulse. Pinned by `the_note_sounding_lights_up`, `the_playback_after_the_last_note_lights_the_found_note`,
  `the_halo_stops_at_the_next_capsule` and `the_halo_is_a_whole_pitch_where_there_is_room`.
- **The prompt.** In Hear, while the phrase is not playing and no finger is down, the feedback line says
  "❓ Find the next note" / "❓ Nađi sljedeću notu" (`hear_prompt`): the verb of the game the child already knows, and
  the slot's own symbol, so the words and the picture say the same. `FeedbackLine`'s order is now solved, playing,
  placing, wrong taps, hearing, then empty (Find's wait stays empty). **The floors:** the line is the longest of the
  feedback lines, and at twice the text it was cut (on a 360 dp phone) or broke inside a word (in the sideways panel).
  So its autoSize floors are low: upright `FeedbackFloor` is 11 dp (11 sp until 2026-12-03, when it became dp as a word's floor is; nothing it measured
  moved: at twice the text the line fits at a font of up to 16 sp, 32 dp), its own number (the headline's `HeadlineFloor` is 11 dp too and they are not
  tied; it was 18) and the sideways panel's `PanelFeedbackFloor` is 9 dp (it was 12 sp, then 9 sp until 2026-12-03, when it became dp as a word's floor is:
  `the_panels_feedback_floor_is_in_dp`), for every line the feedback shows. A floor only matters where the text
  would not fit, so the shorter lines never reach it, and a word cut short is worse than a small one. Measured at
  twice the text on the emulator (density 2.625): upright in 288 dp, "❓ Find the next note" fits from a floor of 16 sp
  down (763 px at 17, 739 at 16, in a 756 px line) and the Croatian too; sideways in the 124 dp panel's two lines, the
  English fits from 11 sp down and the Croatian from 10 sp down, so 9 keeps a margin for another phone's emoji font.
  Pinned by `hear_asks_for_the_next_note_while_waiting` (and `_in_croatian`, `_in_the_newer_languages`),
  `the_hear_prompt_holds_at_twice_the_text_in_every_language` (upright at 360 and 411 dp wide) and
  `the_hear_prompt_is_whole_in_the_panel_in_every_language` (the sideways panel's words at 915 x 411 and 640 x 360, 1x,
  1.5x and 2x text; both languages until 2026-12-17).
- **Turned down on 2026-11-09, do not add:** naming the given note with a letter bubble on the staff (a second
  vocabulary on the staff, and Hear is about the ear), a "1, 2, 3" under the slots (numbers), dropping the given note
  (a dictation needs a reference pitch) and a tutorial overlay (words, and seen once).
- **No pause between the notes.** Find locks the staff for 1.2 s after a right tap. Hear does not: a placed note
  settles as a head, sounds `NOTE_MS` (900 ms) under the Sound switch and the next column is live at once, so the
  phrase stays in the child's head (a lock per note would be over a second of waiting at every one).
- **The last note's feedback is the whole phrase played back**, then the next phrase appears and plays. It always
  sounds, Sound on or off: it is the question, and a silent reward is nothing. Tones are `NOTE_MS` 900 with `GAP_MS`
  200 of silence between, at `TONE_VOLUME`, through the tuner's `ReferenceTonePlayer`. While a phrase plays
  `phrasePlaying` locks the staff (`NoteStaff`'s `locked`) and the feedback line says "👂 Listen", over "Slide, let
  go" and "Try again", as the staff takes no answer then. Only "That's it!" goes before it (`solved` is checked
  first): the last note's playback is its feedback, so the line says "🎉 That's it!" with the sparkles while the
  phrase plays back, as the spec has it, and a fresh phrase's playback (`solved` false) says Listen. Pinned by
  `the_last_note_of_a_phrase_says_thats_it_while_the_phrase_plays_back` and
  `the_feedback_line_says_listen_while_the_phrase_plays`. (Until the fix wave of 2026-11-07 Listen went first, and
  "That's it!" never showed in Hear.)
- **Who starts a phrase.** A phrase plays when it comes on screen, never on another tab and never under the picker.
  `OpenGame` (the open game, in `NotesContent`) calls `onPhraseShown()` from `LaunchedEffect(phraseId, game, choosingNotes)`,
  only while the picker is closed, and the ViewModel plays each `phraseId` once (`heardId`). The ViewModel cannot decide
  this itself: the round is reset when the tab is left, and the new round's phrase must not sound on another tab (since
  2026-12-03 the closed game is Find's round and draws none, but the screen still asks only for what it shows); and in
  Hear every note switched in the picker draws a phrase the child cannot see. So the
  screen asks for the phrase only while the staff is on screen: a phrase drawn under the picker plays when OK closes
  it, and a screen that comes back to a phrase already heard (the picker closed on an unchanged phrase, a turn of the
  phone) plays nothing. The effect sits above the sideways branch, so a turn neither asks again nor loses the ask.
  `phraseId` counts on across rounds and games, so a fresh round's phrase is always new. Pinned by
  `a_phrase_is_asked_for_only_while_the_staff_is_on_screen` (`NotesScreenTest`) and
  `a_turn_does_not_ask_for_the_phrase_again` (`NotesSidewaysTest`).
- **`stopSound()` now means "the screen went away"** (ruled 2026-11-07). It cancels the playback and silences the player (a hush since 2026-12-01).
  If a playback was cut, it then either advances a phrase just answered (the playback was its feedback, so otherwise a
  disposed screen would leave `solved` stuck for good) or, for a phrase only being heard, forgets `heardId` so it
  plays again on return. Every other site that wants silence calls the private `silence()` (through `cutSound()`, or the sound switch). Guarded by the playback being active,
  so Find never advances twice.
  `toggleSound` does not cut a playing phrase, as the phrase sounds with Sound off. `hearAgain()` plays the phrase on
  screen from the start; a tap on the bubble mid-playback restarts it.
- The summary is Find's.
- **The pace** is 900 ms a note and 200 ms between (`NOTE_MS`, `GAP_MS`), about a note a second, a teacher's dictation
  pace. It was 450 and 100 until the first child test (2026-11-09: "note is too short"). A phrase that comes on screen
  waits `LEAD_MS`, 600 ms, before its first note ("👂 Listen" is already up), so two phrases never run into each other;
  "Hear it again" and the playback after the last note start at once. To watch at the next test: a four-note phrase is
  4.4 s, its playback after the last note another 4.4 s and then the next phrase, and 900 may be too slow for a child
  who has the idea. The pace and the staircase's feel are first guesses. Only a child can settle them: read the
  `notes.phrase` and `notes.round` lines of a run ("Logging").
- For a screen reader the staff in Hear is "Staff, press where the next note goes and let go"
  (`staff_description_hear`); the places stay "Staff position N", never the note.

## Hold

Since 2026-11-28; spec `docs/superpowers/specs/2026-11-27-notes-hold-balloon-design.md` (the user's picks, what was turned
down and why, the findings from the recorded sessions; its last section, "What the build ruled", lists every call made
while building), plan `docs/superpowers/plans/2026-11-28-notes-hold-balloon.md`. The user asked for a game that makes "playing
full bar single note" playful; a balloon in the note's color grows while the child holds one note on her real flute and
pops when full. Mockups at true size: `.superpowers/brainstorm/12662-1795816528/content/` (local only).

- **The rules** are one class, `domain/notes/HoldGame`, frames in and an immutable `HoldState` out, its numbers one
  `HoldRules` value (`fields()` for a session's log, `with` for a sweep), its time the frames' own. One beat is 1000 ms; every
  balloon asks a full bar, four beats (`HoldRules.beats`), a retry too; a round is five balloons; every balloon filled
  gives its note a 🎈 for good (`hold_flown`). Until the child's first test (2026-11-28) a balloon asked 2 to 4 beats, a
  staircase kept as `hold_beats`; she reached four in her third round and filled all five there, and the user: "full bar
  should be same as 60". The key `hold_beats` is no longer read or written; a phone keeps its old value, unused.
- **One unbroken stretch.** A stretch starts on the frame the tracker reports the balloon's note beginning, its own octave
  or the semitone above locked within 75 cents (`TuneCheck.HIGH_CENTS`), and grows while the note sounds; the tracker's
  same-note restart (a tongue, a breath's dip) goes on; a drift to the semitone above or below goes on (tuning is not
  judged; the final review). A note still sounding from before the balloon appeared never grows it, and is no wrong note
  for it either (no bubble, no hint, until it stops or changes: the final review); one begun while the last pops
  grows the next from the frame it appears.
  A balloon that grew and lost its note drops; a wrong note before anything grew is no drop.
- **The line** (`HoldLine`, words through `holdLineRes`): Play and hold, Soft and steady while she holds (never 💨, the
  sign for faster air), Breathe in for two seconds after a flight, That's it!; after a drop the cause for two seconds: too
  short, out of air (a fade into silence, `Fade` judged before the note's last `fadeTail` = 2 frames, the window's and the
  room's: a cut note in a lively room sank there too, `HoldPathTest`), gentler air (the octave above, or pushed), faster
  air (below), check your fingers (another note); a wrong note heard while nothing grows says the same and stays two
  seconds after it ends. The tuner's two lines for sound with no note replace Play and Breathe.
- **Pushed** (the user's idea, the numbers from the recordings): three counted frames in a row 0.075 of level (4.5 dB)
  louder and 5 cents sharper than the note began (the median of its counted frames 4 to 9); a remark only, the balloon
  trembles and keeps growing; it ends after three that fail either.
- **The view model** (`NotesViewModel`) keeps a `HoldGame` beside `NotesRound` (which keeps the notes, the book and the
  game for Hold too) and gives it: the microphone (`engine.pitchFrames()`, only while Hold is the game, the permission
  given and the balloon on screen: not under the picker, on the summary, on the grid or with the tab left; since 2026-12-03 the
  balloon coming on screen opens it in the view model, `onHoldOnScreen`, as the scales staff opens its own, and the screen's one
  lifecycle effect, keyed on the permission alone, covers the app leaving and coming back and a grant in the middle: until then that
  effect alone opened Hold's, keyed on the balloon too; a Hold round on the phone has not yet checked the change); the tick (a
  `MetronomePlayer` session for `Owner.RUN` at 60 from the note's start, stopped at once on a drop, and after a flight once
  the click after the last beat has sounded plus 150 ms, or when the let-go ends; a refused start is not asked again;
  starting it ends a drum left clicking on the metronome tab); the saving; the log; a seed for each round's own random,
  so a kept round replays its notes. Hold keeps the phone awake only while it hears a note (`HoldUiState.isBusy`, as the
  tuner), so a phone left on a stand sleeps and the microphone closes with it (the final review). Hold's tile tells
  the view model what the phone says about the microphone before Hold shows (`onHoldPermission`, then `openGame`); without
  it the microphone card is the first thing, and its Not now (the phone's Back too) goes to the grid (`closeGame` with
  `not_now`). Since 2026-12-03 Hold is not remembered as the tab's game (until then only once the microphone was allowed,
  and Not now, or leaving the tab with Hold not allowed, went back to the game remembered, to Find when Hold itself was
  remembered and the microphone had been taken away since); a permission taken away while Hold is open closes the
  microphone as `left`, and the way back to the grid closes it as `grid`. The microphone closed under a growing balloon
  (the picker opened, the app put away) sets it waiting again, empty and no retry (`HoldGame.stopped`, called by `closeHold`,
  since 2026-12-22: it stayed growing with its tick stopped and dropped as "too short" on the first frame heard after the
  microphone opened again, a retry she had not earned); a round thrown away is still recorded as it stood before the closing.
- **Upright**: the back row (the ⬅️ and the line beside it, in the feedback line's place); the hero row is the fingering of the balloon's note
  (`FingeringDiagram`, lit in the note's color, gray with `quietKeys` while the right note sounds) left of Pick; the
  card (padded 0: the picture keeps 30 dp over a full balloon and its knot 46 dp over the card's foot) holds `HoldStage`;
  under it `BalloonRow`, five places, a filled balloon at the whole of its place (0.62 or 0.8 for two or three beats, a
  length the game no longer asks, kept for a sweep of `beats`), pale (0.4) after a second try, with its note's letter in
  its middle since 2026-12-01 (ink, 12 of the place's 28 units, letter and no octave; spec
  `2026-12-01-letters-on-balloons-and-beads-design.md`: to a red-green color-blind child C, D, E and F were like
  mustard balloons). Without the permission the shared microphone card takes the whole tab, no back row, its Not
  now the phone's Back too and the way to the grid. `HoldGeometry` has every number.
- **The balloon** (`HoldStage`): the peg, a dashed ring a beat (the last in the words' color, ink by day and light at
  night: Gate 1's render), the rings she filled in the note's color (after a drop at most the retry's beats less one, so
  its outline shows), the balloon with its name growing with it, another note heard as the tuner's bubble beside it. It
  eases toward its size while growing; full, it swells a little for a tenth of a second (`POP_AT`) and pops: eight ink
  strokes flash out round it and twenty pieces of confetti, in its color, a paler tint and ink, burst from its skin,
  fall and fade over the rest of the let-go (the child's idea at her first test, 2026-11-28; it rose out of the card with
  two ✨ until then). A dropped balloon shrinks with a wobble and never pops, so a pop is always the prize; a pushed one
  trembles. With the phone's "remove animations" (`ui/common/Motion.kt`) the size follows the state and the rest jumps
  or is left out: a full balloon is gone at once, with no confetti. No sound: the app has no sound effects, and the
  microphone is open. A screen reader hears one node, "Balloon for G4". The stage exposes what it
  draws (`BalloonDrawn`) for the tests.
- **The summary** is the tab's own for either round (`SummaryOf`): the trophy says the first tries of five, the headline
  goes by the share (`headlineFor(score, of)`), the keys asked, Again. A key whose note has its balloon wears 🎈 over its
  top-left corner (the user's "a" at Gate 1, 2026-11-28: no ✨ under it, the key still hops), in every game's picker and
  summary, and says "G4, balloon popped". Hold adds nothing to the sticker book.

## Scales

Since 2026-12-03; spec `docs/superpowers/specs/2026-12-03-notes-scales-game-design.md`, plan `docs/superpowers/plans/2026-12-03-notes-scales-game.md`.
The fourth game, a scale or an arpeggio played from memory on her own flute (since 2026-12-04 a chromatic scale or a seventh too):
which notes, in what order, up and back. Evenness and the tick stay with Your turn, which already plays the site's scale files on the
beat. The user's picks, in conversation and from true-size drawings: the game **waits for each note**; what she sees is **the staff
runs**; Pick is **keys, then three choices** (until 2026-12-04, below), with the chosen keys' **letters on Pick's beads** ("so it's
color-blind friendly"); and it is **a small new game beside Hold**. The rest was Claude's call: the spec marks the calls it made, and the
build settled the others as it went; each is restated and dated below. On 2026-12-03 the user had not seen the built screens: they
were drawn as the user's pick A and checked against it that day ("What was checked, and what is open", last in this section).

On 2026-12-04 Pick was redone (spec `docs/superpowers/specs/2026-12-04-scales-lighter-pick-design.md`, plan
`docs/superpowers/plans/2026-12-04-scales-lighter-pick.md`; they amend the first spec's Pick, and the rest of it stands). The game
was to ask the chromatic scales and the sevenths too, and the user, shown a third chip for them added to the built Pick: "looks very
packed", asking for a flow with less to think about that stays playful. Shown the new flow as true-size drawings laid over pictures of
the built screens (`.superpowers/brainstorm/13522-1796376742/content/lighter-pick.html`, local only), the user said "ok": **four
pictures, then a page of stickers, and how far on the scale's name**. "Keys, then three choices" is gone with it: the Play row, the How
far row and the rule over them ("Pick" below; the name button under "The hero row"). The user has not seen the rebuilt Pick on a phone.

On 2026-12-08 the staff, the hero row, Pick's button and the dots were made larger (spec
`docs/superpowers/specs/2026-12-08-scales-bigger-staff-and-pick-tray-design.md`; it amends the first spec's staff, hero row and dots and the
second's Pick button, and the rest stands: the rules of a round, Pick's two levels, what is stored and what is logged). The user, on the
built game: "game itself has very small notes lines, I think it should be bigger, and it should show everyhting that has been selected so
user knows what is picked, what do you think?". Shown three staff sizes and two ways to show what is picked, drawn at true size on the
emulator's real picture (`.superpowers/brainstorm/47535-1796716926/content/bigger-staff.html`, local only), the user said "A, let's make
this bigger also", with a picture of the dots under the card, and "approve" on the design: **the staff at 16 dp** (Claude's recommendation,
not objected to), **Pick as a tray under the name button** (the drawing's A) and **larger dots**. The calls Claude made on the way, the corner
on a phone on its side among them (drawn on a second page, `bigger-staff-v2.html`), are told in the bullets below and listed under "As
built and not ruled"; the user has not seen the built screens on a phone.

- **The rules** are `domain/notes/ScaleGame`, one frame in and an immutable `ScaleState` out, its time the frames' own, its numbers
  one `ScaleRules` value (`fields()` for a session's log, `with` for a sweep). It waits for each note of `ScaleNotes.of` in order, up and
  back, the tonic first: its head stands in the slot from the start and it earns its dot like any other note. The game's tonic is the
  round's first note: a dominant seventh's is its key's dominant ("🪈 Start on D4" for the seventh in G, since 2026-12-04), and the rules
  below that name the tonic go by it. Not judged: how long
  a note lasts, the pauses, breaths, tongued or slurred, loud or soft, tuning within the semitone. The app plays nothing in a round.
- **A right note** is the wanted note in its own octave (a scale an octave too high is another scale), or the semitone above it locked
  within 75 cents, the right fingering blown high (`isOwnNote`, `OwnNote.kt`; Hold's `isOwn` was lifted into it so one rule serves
  both, `TuneCheck.HIGH_CENTS`). It is asked first, so coming down a semitone the wanted note blown high is the wanted note, not the
  note before.
- **A wrong note** is the start of another note that holds `strayMs` (120 ms: three frames of 42.7 ms) from the frame the tracker
  reports it beginning, **judged only on a frame the tracker shows** (`FrameDecision.SHOWN`): not while the next note locks (a
  slurred change gives two unsteady frames and the wanted note locks on the third, 128 ms after the stray's last), and not on a
  frame that heard nothing as the stray ends. This is why: the flute's attack begins a semitone sharp and the detector can speak
  the lower octave at an onset (`../flute/DESIGN.md`), so a stray often moves on to the wanted note within a few frames, and the
  first build let the window run out on any frame, which judged a stray of four or five hops slurred on to the right note a miss
  (the review of 2026-12-03; a stray of six hops or more, about 256 ms, is a wrong note that held, a real miss). The note before
  begun again (held on, a breath's dip, a tongued repeat) is no wrong note, nor is the wrong note going on through a dip or a
  re-tongue: one miss, until a silence or another note.
- **The first miss** shakes the slot and the line says "👀 Try again". **The second miss** shows the note: its head and name in the slot
  (a dashed pill), its fingering in the hero row in place of the scale's name, the line "👀 This one: F♯5"; when she plays it the scale
  goes on and the note's mark is `shown`, a faint dot. A note at the first try is `first` (a star in Find's vocabulary), one after a
  miss `second`.
- **A note the phone did not hear** (a quick or soft one, the child's first test of 2026-11-04 had read a game that waited for a note she
  had played as "it does not hear me"): when the note that holds the window is the one after the wanted note, the wanted note is taken
  as played, `PlayedNote(wanted, heard = null, SECOND)` (`SHOWN` if it was shown), logged `heard=none mark=second`, and the note she
  played is credited after it. Its dot is faint, as a shown note's, although its mark is `second` (the build's ruling of 2026-12-03: it
  was never shown, so it costs no first try and takes no fifth back, yet it was not a clean first try either, so the round earns no
  fifth: the user's ruling of 2026-12-03, "The sticker" below).
- **Warming up.** Until she first plays the tonic nothing is a miss (the build's ruling, 2026-12-03, after "the child is learning: be
  lenient", in place of the draft's literal reading), but the unheard rule comes before it: a tonic the phone missed is taken as played
  when she plays the note after it.
- **A voice and the like.** An onset outside `FluteRange.midiRange` (below C4 or above C7: a voice, the detector's low octave) begins no
  note, neither credited nor missed (ruling of 2026-12-03). Nor does an onset more than `lowestSlip` = 2 semitones (a whole tone)
  under the round's lowest note, which cannot be a slip of the scale (ruling of 2026-12-03, from the sweep: breath, humming or a
  voice named C4 to D4 in 13 places across 7 of 79 recordings whose music never went below E4, held 0.17 to 1.8 s, long enough to
  pass the window). A scale whose lowest note is C4 to E4 stays open to a voice at C4 or D4 (the rule keeps an onset up to a whole tone
  under the lowest note, so E major, E♭ major and e minor, lowest E4 and E♭4, still count a voice at D4, as C and D scales count one at
  their own pitch; the recorded table `stray-window-voice.txt` has two rows with lowest 64 and a voice at 62): a "Try again" while
  talking costs one miss and no sticker, and it is for the user to know.
- **The tracker.** The game's own `NoteOnsetTracker(Rules(smoothing = 3))`, `ScaleGame.TRACKER_RULES`, made by `newTracker()` and kept by the
  view model (its floor learned in the room goes from one round to the next, reset for each round); the shared default's five-frame
  median stays for Hold and Listen to me. On a slurred step the first steady median of five still holds the old note's last two frames,
  so it is the new note's transitional frame: on a flute 40 cents sharp the next note was only a drift from it, and 40 flat it named the
  semitone below, so a slurred D or F major stalled at the seventh note with seven or eight misses (`ScalePathTest`). Whether Hold and
  Your turn should take the three-frame median too is a question for the user, not asked yet: the sweep found no difference between
  three and five on the recorded runs (below).
- **`strayMs` and the sweep.** 120 ms was the spec's starting value, to be fixed from the recorded runs before it was final
  (`StrayWindowSweepTest`, the `sessions` skill). The sweep of 2026-12-03 ran over 34 recorded beat runs with marks and 37 Hold rounds,
  values 0 to 300, under the scales game's tracker and the shared default's. The attack strays are few and short: of the 37 Hold rounds
  2 onsets of another note were followed by the balloon's note within 300 ms, and neither had a steady frame after its onset (the
  strays' 99th percentile is 0 ms). The false misses the phone's clock could place on a step it marked as the right note, 2 of 233
  judged and 1 of 42 at the first try, are the same at every value, and are not strays (a held B♭4 where A4 was wanted, a G4 about 50
  cents flat read as F♯4). The ones it could not place fall with the window, 3 right-note steps up to 60 ms, 2 from 90 to 150, 1 from
  180, the first-try one (an F4 held four or five rows where G4 was wanted) the last to go. A wrong note caught: of 21 steps the game
  waited for, 6 up to 120, 5 from 150. Smoothing 3 and 5 credit the same 332 notes, 6 of them unheard; three has one more false miss
  (the G4). The sweep's rule (the smallest value at or above the strays' 99th percentile at which the false misses stop falling and no
  caught step is lost) gives 60, but 60 judges a stray of four or five hops, the window's whole reason, a wrong note: five of
  `ScaleGameTest`'s window tests pin that purpose and fail at 60, the sixth is the rules' own pin of 120. **The ruling of 2026-12-03:
  `strayMs` stays 120 and smoothing stays 3**, because the recordings hold no waiting child (her notes were played to a beat, not
  waited for) and are flat across the values, while the window's purpose is pinned by the synthetic tests; look again at the child's
  first `-scale` rounds. The whole table is in `ScaleRules`' KDoc.
- **The microphone** is Hold's: the shared card (`MicrophonePage`, `ui/common`, the flute's too since 2026-12-03; `GameMicrophoneCard` before) without the permission, whose Not now, and the phone's Back,
  go to the grid; open only while the staff is on screen (the view model's own word for it, from `onScaleOnScreen`: not under the picker, on
  the summary, on the grid or with the tab left), the screen awake only while a note sounds (`isBusy`, as the tuner and Hold, so a
  phone left on a stand sleeps). One phone, one word on the microphone for both games: it is kept once, `MicAccess` (`domain/listen`, the tuner's and the flute's rule too since 2026-12-03; `GameMic` before; `NotesViewModel.mic`,
  set by `onHoldPermission` and `onHoldPermissionAnswer`, whose names stay Hold's), beside the two games' states and not on them. The screen's lifecycle effect, one for both listening games since 2026-12-03, keys on the permission alone: the view model opens and closes the
  microphone as the staff (or Hold's balloon) comes on screen and leaves it, and the effect only covers the app leaving and coming back and a grant in the middle (an effect keyed on
  `onScreen` as well closed and reopened it each time the staff appeared, two `AudioRecord`s overlapping for a hop and a recording cut
  short, the review of 2026-12-03; `NotesScreenListeningTest`). A note held when the microphone opens for a new round is a fresh
  onset: it credits that round's tonic only if it is the tonic (any other note is warming up, or a miss if it is the tonic's letter in
  another octave). The opening and closing are not logged (the spec names four events).
- **The line** (`ScalesLine`, in `FeedbackLine`'s place and sizes, beside the ⬅️): "🪈 Start on G4" before the first note, "❓ Play the
  next note", "👀 Try again", "👀 This one: F♯5" and "🎉 That's it!", or `mic_failed` in the error color. The note is as written, its
  octave figure small and raised (`noteInWords`: "G4", "F♯5"; Croatian "g1", "fis2"). Through `AnnouncedLine`, `sayOnArrival` as Hold's (the
  staff's spoken name names no note, so "Start on G4" is how a screen reader's user is told the tonic, on the tile, on Yes at the card
  and on Again) and `sayAgainFor = missCount` ("Try again" again for a miss on another note). It shrinks to `WordFloor` in dp before it
  is cut, so the longest Croatian line stays whole at twice the text on a 360 dp phone.
- **The hero row** (`ScalesHeroRow`, 76 dp like the tab's other screens): the scale's name, a button since 2026-12-04
  (`ScaleNameButton`; a white pill, 64 dp tall, from 2026-12-03), the whole width of the row since 2026-12-08 (Pick, which stood at its end,
  is the tray under it, "Pick's button, the tray" below), in the app's button look as Pick has it (the ink outline, the shadow,
  the press), its face Pick's 60 dp with 4 dp of shadow under it. Inside are two lines, each a picture and its words: the kind's emoji
  at 22 dp in a column as wide (🪜 a scale, 🔺 an arpeggio, 🌈 a chromatic scale, 🔻 a seventh, the tiles' own; it tells a G major
  scale from a G major arpeggio; 26 dp until Claude's call of 2026-12-07: an emoji's text box is about 1.37 times its size, so at 26
  the box was cut to its 32 dp line with the picture's foot on the line's, and on the emulator the 🌈 stood 1.9 dp over the tallest
  bar; at 22 the box stands whole in its line, 2.6 dp over the bars' box, and the 🌈 5.7 dp over the bars) and the title ("D major" / "D-dur"; a minor with its form, "E minor, harmonic" / "e-mol, harmonijska"; a minor arpeggio has
  no form, it is the natural minor's; "Chromatic from G" / "Kromatska od g", "Seventh in G" / "Septakord u G-duru", "Seventh from E♭" /
  "Septakord od es"); under them three bars (`RangeBars`: one filled for an octave, two for a twelfth, three for two octaves, so a
  seventh shows one or three; filled in the text's color, the rest outlined in the border's) and how far in words ("one octave", "a
  twelfth", "two octaves"; a seventh's with "dominant" or "diminished" before them, `scaleRangeWords`), never a figure. The pictures
  stand in one narrow column and the words line up under the title: Claude's call of 2026-12-04, in place of the drawing's emoji centered
  over both lines, as beside the bars and the emoji both a seventh's second line could not be whole on a 360 dp phone ("dominantni,
  dvije oktave" needs 134 dp at `WordFloor`, and under 120 were left). The lines kept 11 dp from the button's ends from 2026-12-04 (the
  pill kept 8): the face's ends are half circles, and at 8 the end of that line touched the outline. Since 2026-12-08 the end keeps 13
  dp and the start 16.5, the column is the emoji's 22 with the bars at its end and 3 dp part it from the words. Until 2026-12-07 they
  were 11, 11, 26 with the bars in its middle, and 6:
  "dominantni, jedna oktava", wider than the "dvije oktave" line thought the longest, needed 138.3 dp at `WordFloor` where 137.2 were
  left and lost "oktava", and with the words filling their room the first bar's foot ran 0.7 dp into the outline, whose inner edge is
  15.1 dp in there (Claude's call that day: 15.5 at the start, 22, 3). On 2026-12-08 the fullest second lines still stood under a dp
  from the outline at their letters' foot at 360 dp, as a line that shrinks to fit ends at the end room whatever the button's width
  (Claude's call that day: the 13 dp end and the 16.5 start; an 8 dp gap to Pick, 12 before, gave the button 4 dp more until it took the
  row's whole width). Upright the words now have 265.5 dp on a 360 dp phone, and every line is whole and at least 1 dp clear of the
  outline's inner edge at its letters' top and foot. On its side the button keeps the words' column, 205 dp at the narrowest (the
  stacked 640 and 595 dp phones), and its lines are held 2 dp from the outline at their box's middle there, since the letters' foot is
  nearer the curve (measured there, "dominantni, jedna oktava" stands 0.83 dp clear of the inner edge at 595 x 360). The first
  bar's drawn foot stands nearly 3 dp clear upright and on its side, and the emoji about 3 dp from the title, its middle a dp left of
  the bars'. A screen reader hears one button named by the thing's spoken name and the second line ("Seventh in G, dominant, two octaves", joined by `scale_name_parts`; a key's arpeggio "G major
  arpeggio, one octave", `scaleSpokenName`, as its sticker: by the title alone a key's scale and its arpeggio were one name, and the 🔺
  that tells them apart is silent), its click "Go further" / "Idi dalje" (`scale_further`); the pictures are silent, and the two lines'
  words are hidden from it (`hideFromAccessibility`, as a Pick tile's word), so the button carries no words beside its name.
  **A tap goes further** (the spec's "How far"): the round's thing one range further, and round again after its furthest
  (`ScaleChoice.further`), saved, and the round started afresh on the same thing in the same form at the new range, never drawn
  (`ScaleChoice.again`: a minor's harmonic round goes on as the harmonic), with the microphone opened again for it, as the staff stays on
  screen and no screen change reports it (`NotesViewModel.scaleFurther`). The round before ends as any replaced round does (its
  recording, a summary still waiting). The tap works before the first note, in a round and in the green second after the last note
  (Claude's call in the spec: the phone stands on a music stand while she plays, and a control that is off for part of a round is one
  more rule to learn). The summary shows no name and has no button. After a second miss the button gives its place to
  `FingeringDiagram(pitch)`, lit in the note's color and named as written, until she plays it, and there is no button then. Since
  2026-12-08 the fingering fills the name's row, about 371 by 61 dp on a 411 dp phone (about one and a half times as large as beside Pick),
  and is no wider than the row's 76 dp height lets it be at its shape, so on a tablet's wider row it stands in the middle (Claude's call
  that day). The summary's headline has the row to itself and is centered in it, where at the row's start it left the row's end empty
  (Claude's call that day; the notes games' headline beside their Pick is as it was).
- **Pick's button, the tray** (since 2026-12-08, `ScalePickTray.kt` and `ScalePickTrayGeometry`; spec "The hero row upright" and "The
  tray"; until then "🎒 Pick" at the hero row's end over a bead for each of up to five things and a plain "…" bead, `MAX_KEY_BEADS`; the
  user, "it should show everyhting that has been selected so user knows what is picked": four kinds, and a bead "G" may be the scale, the
  arpeggio, the chromatic scale or the seventh). The question and the summary have two rows where the hero row stood (`ScaleRowAndTray`):
  the hero row, the whole width, and under it the tray, as wide, its face 8 dp under the name button's shadow and with as much room under
  its own shadow as the hero row keeps under the notes games' Pick, so the card stands as far under it. That is 72 dp more than before,
  which the card gives up. The tray is one button, a
  `ChunkyButton` with the name button's 60 dp face and 4 dp of shadow, and a tap anywhere on it opens Pick: no bead is tapped by itself.
  A screen reader hears one button, "Choose scales" (`choose_scales`, as Pick was named); the word and the beads' labels are hidden from it
  and the emoji and the ring say nothing. While Pick is open the tray's row is not there: the picker's title row and card stand as built.
  Inside, from the start: the backpack, the word ("🎒 Pick", "🎒 Odaberi") at 16 sp, the drawing's size (the notes' Pick button's word is
  20; Claude's call), a thin upright rule, then a bead for every chosen thing in Pick's order, scales, arpeggios, chromatic scales,
  sevenths, each kind led by its emoji (🪜 🔺 🌈 🔻, the name button's, a picture in dp the size of a bead; a kind with nothing chosen shows
  none), 12 dp of air before an emoji that does not begin a row and 4 dp between beads. There is no "…" and no figure: everything chosen is
  always shown. A bead is in the color of the letter of the note on its sticker (a key's tonic, a
  chromatic scale's first note, a seventh's key or root), solid once the thing is learned and pale before, with its label on it (a key's:
  a major's capital, a minor's small, the user's wish, as the notes Pick has; a chromatic scale's and a seventh's the note, capital with
  its sign, G, C♯, B♭, E♭; Croatian G, Cis, B, Es; "so it's color-blind friendly"). Beads of different kinds look alike, Claude's call in
  the spec, and the kind's emoji before them tells them apart. A key's label is its whole one, its sign too (B♭, E♭, A♭, f♯; Croatian B,
  Es, As, fis), since the final
  review of 2026-12-03: the first letter alone made E and E♭, A and A♭, f and f♯ one bead, one color and one letter, and B♭ read "B",
  which undid what the letters are for. A label wider than the room inside its bead's outline shrinks to fit, to 6 dp at the least, and
  only one that cannot fit at that floor widens its bead into a pill (`PickBead`'s `fitBeadLabel`).
  The thing being played wears a ring, the sun's yellow outside the bead's outline and an ink line round that, over its neighbors and
  outside the bead's box so that it moves nothing: on the question the round's thing, on the summary the thing just played (Claude's
  addition, shown in the drawing). The ring's two widths are the same share of every bead: 2 dp of yellow and 1.5 of ink round a 20 dp
  bead (`RING_SUN`, `RING_INK`), 1.6 and 1.2 round a 16 dp one and 1.2 and 0.9 round a 12 dp one (`ringSun`, `ringInk`; 2026-12-08, as the
  3.5 dp ring of the 20 dp bead lay 1.5 dp over each neighbor of a 12 dp bead across the corner's 2 dp gap, and now each ring reaches no
  more than a tenth of a dp past the gap it stands in).
  **The rows** (`ScalePickTrayGeometry.tray`, a plain function the JVM tests pin): 20 dp beads in one or two rows inside the face's own
  60 dp. A choice that needs more rows gets 16 dp beads, 3 apart, in as many rows as it needs, and the button grows by what they are
  taller than two rows of 20 (`growth`; all forty-two things make four rows on a 411 dp phone and the tray 34 dp taller). Beads of 16 dp
  can be two rows, and then the button does not grow. A kind that fits a row starts the next one whole where what is left of this one
  is too short; a kind longer than a row goes on in the next, which begins with a bead; a kind's emoji never ends a row. The beads' room
  is the row less the tray's insets and its word (`beadsRoom`): about 256 dp on a 411 dp phone in English, about 176 on a 360 dp one in
  Croatian. Since 2026-12-17 the insets, the beads and the gaps are counted in the screen's whole pixels, each rounded up
  (`ScalePickTrayGeometry`'s `pixel`, from `LocalDensity`), as each is a padding, a width or a spacer the screen rounds: in plain dp a
  French row of 186 dp was drawn 186.67 at 2.625 px a dp, its insets 0.71 dp wider, and ran 1.4 dp past its room at twice the text. The
  beads keep their sizes; only where a row breaks can change. The word has a room of its own, its width at the text's normal size, so larger text shrinks the word into it (`PickWordFloor`
  at the least, in dp) and never takes the beads' room; the beads and the emoji are sizes in dp. A grown tray keeps the corners of the 60 dp
  face, 30 dp, rather than half-circle ends (Claude's call that day: with half-circle ends a bead stood 5.1 dp into the outline with
  everything chosen at 360 dp in Croatian).
  **The tab's least height** for the scales game's question and summary is 602 dp plus the tray's growth (`OpenGame`; Find, Hear and Hold
  keep 602), so the staff's card is never less than at 602 dp with a tray of its own height: 304 dp, where the tallest round (B♭ major or b
  minor over two octaves) needs 222 for its 16 dp. A phone shorter than that scrolls the tab, as it does under 602 dp. The summary keeps
  its own fit rule, the trophy giving way first. The notes games' and Hold's Pick button (`PickButton`, `PickShell`) are as they were.
- **The card and the staff** (`ScaleStaff`, `ScaleStaffGeometry`). The card is padded 0, the staff keeps its own 10 dp margins and
  is as wide as the card: 371 dp on a 411 dp phone and 320 on a 360 dp one (the card's outline does not inset it). The staff is drawn at
  real proportions on its own space: a line gap of at most `MAX_LINE_GAP`, 16 dp since 2026-12-08 (10 until then), is the staff space,
  and the music font's clef, signs and heads are drawn at it (an em is four spaces), so a head is one space tall and fills its space
  (16 by 18.9 dp; 10 by 11.8 until 2026-12-08, the drawing's 9.2 by 12.4); the clef is solid ink, as drawn (no note
  passes over it here, which is why Hear's is faint). A column is 44 dp, a name pill 38 by 26, as before: 16 dp is the largest gap at
  which a head with a sharp before it still clears the head before it at that step (8.4 dp of air). The slot, Hear's capsule, is as wide
  as a head, its sign and 2 dp of air need (`slotHalfWidth`: half of it 28.2 dp at 16, worked out from the gap so a short card's smaller
  gap gets a narrower slot, never under the 19 it was), and the first column stands that far from the key signature. How many columns
  there are depends on the card's width and the key signature alone, counted with that slot: five, five, four, four and three played
  notes in sight for none to four signs on a 411 dp phone, and four, three, three, three and two on a 360 dp one (five and four under
  two signs at 10 dp). The promise the tests hold, counting at 365 and 314 dp for a few dp spare: at least three on a 411 dp phone in
  every key, at least two on a 360 dp one. The row has two clip lines since the larger signs (2026-12-08): the
  heads and their signs are clipped where a gone-off column's ledger line ends and 1 dp of air (`clipLeft`, 27 dp left of the first
  column's middle at 16 dp; half a column step, 22, cut the left stroke of a sharp standing there), and the name pills keep a clip of
  their own, the first column's edge (`pillsClipLeft`), so no sliver of an old pill shows. The places are fixed for the round (c¹ up to the round's highest note), so nothing jumps; ledger
  lines run from c¹ to c⁴; the key signature's signs stand where `KeySignaturePlaces` (`ui/common`, shared with the flute's staff, which
  is unchanged to the pixel) puts them; a note's own sign follows `Engraver`'s rule as if the round were one bar (a natural after a sharp
  on the same place, so the melodic minor coming down shows G♮ after G♯ though the sharp has gone off the staff). The key signature is
  `ScaleNotes.keyFor`'s: since 2026-12-04 none for a chromatic scale or the diminished seventh and the key's own for a dominant seventh, and
  the same one-bar rule gives a chromatic scale sharps going up, flats coming down and a natural where the way up had a sharp, as a book
  prints one (`ScaleStaffGeometryTest` pins the one from G). Played notes are heads
  in their letters' colors with the ink edge (no stems, no lengths: this game says nothing of rhythm), each with its name in a pill under
  it, its corners every name pill's (`ui/common/NamePill`, 7/36 of its height, about a fifth, since 2026-12-12; round ends before). The next place is Hear's ❓ slot, a pale yellow capsule with a dashed outline; the tonic, and a note after its second miss, stand in
  it with their head, sign and a dashed pill. Once the columns are full each note slides the row a column left (250 ms, the oldest
  going off under the clef); a miss shakes the slot (6 dp each way, 300 ms); a second note inside a slide goes on from where the row is
  and, while the row is still filling, the slot stands on the newest column at once; two credited at once (the unheard rule) jump the
  row. The phone's "remove animations" leaves out the shake and the slide. A screen reader hears one node, never a note, named by the
  round's shape: "Your scale" / "Tvoja ljestvica", or "Your arpeggio" / "Tvoj akord" (since the final review of 2026-12-03; since
  2026-12-04 a chromatic scale is "Your scale" and a seventh "Your arpeggio", with no string of their own).
  History: the first build put Hear's shares (0.45 of the line gap) on a gap of 20 and the heads floated small between widely spread
  lines; at the gate of 2026-12-03 Claude drew it at real proportions as the user's mockup did, and `MAX_LINE_GAP` became 10 dp, the
  largest gap that still showed five played notes at 411 dp and four at 360 with four signs. On 2026-12-08, the user's "very small notes
  lines", it became 16 dp (Claude's recommendation from the three sizes drawn, not objected to; 20 dp, twice as large, was not taken:
  wider columns, and a 360 dp phone kept one played note in a key with four signs): fewer notes stand in sight, and the two promises
  above are what is kept.
- **The dots** (`ScaleDots`), under the card in the places row's room: a dot a note, 12 dp wide and 4 apart where the row fits its room,
  rising to the top note and falling back (460 dp wide for two octaves, in a row 40 dp tall). Until 2026-12-08 they were 7 dp and 3
  apart in a row 32 dp tall; the user, with a picture of them under the card, asked for them larger ("A, let's make this bigger also").
  A step of the hill rises 2.4 dp at 12 dp (1.4 at 7), in proportion for a smaller dot and less where the hill is long, so the highest dot
  stays inside the row; the edge and a ring's dashes keep their share of the dot. A played note's dot is filled in its letter's color
  with the ink edge, a faint one (a shown note, or one the phone did not hear) at a faint star's strength, the one she is on the sun's yellow, the
  rest dashed rings (one drawing with the stars' and the balloons' rows' places since 2026-12-19, `Places.kt`; each row keeps
  its own measures, a dot's the shares above). A screen reader hears one node, "Round progress, 9 of 29 notes", the existing `round_progress` plural, as the
  stars' row says it. None under the picker; the summary keeps the full row.
  **A long round** (2026-12-04, Claude's call in the spec, drawn on the first page of its drawings, `more-scales.html`; its stages since
  2026-12-08, Claude's call in the spec): a chromatic scale over two octaves is 49 notes, a row of 780 dp at 12 dp. A round whose row
  fits its room is drawn at 12 and 4; a longer one first stands closer, to 2 dp; then its dots get smaller at that gap, down to 7 dp;
  from there the rule of 2026-12-04 goes on: closer, to 0.6 dp (`DOT_GAP_LEAST`), then smaller at that gap, until the row is as wide as
  its room (`ScaleStaffGeometry.dotsLook`; a smaller dot's ink edge and a ring's dashes shrink with it). So no row has dots smaller than
  that rule made them. On a 411 dp phone's 371 dp one octave (15 dots) is 12 dp, two octaves (29) about 10.9 and a chromatic scale over
  two octaves (49) 7 (6.98). The rise a step is 2.4 dp at 12 dp, in proportion to the dot, or what keeps the highest dot inside the 40 dp
  row if that is less (2.4 for 15 dots, about 1.9 for 29, 1.3 for 49 at 371 dp). The rise follows the notes (`dotRises`: a step up for a
  note higher than the one before, a step down for a lower one), which is the old hill for every round that goes up and back, and puts a
  dominant seventh's last note, the tonic it resolves to, a step up from the foot. Upright the room is the column's width, what the card
  above has: 320 dp on a 360 dp phone, where the 49 dots are 5.9 dp and 0.6 apart, and 372 on a 412 dp one, where they keep 7 dp, 0.6
  apart. On its side it is the card's foot less 16 dp a side (`ScalesSidewaysGeometry.FOOT_SIDE`), Claude's call of 2026-12-04: with the
  whole foot the 49 dots sat on the card's 32 dp round corners. 16 dp still holds with the larger dot (2026-12-08): a 12 dp dot clears
  the corner by 2.75 dp where the 7 dp dot cleared it by 1.99, and a long row still ends in 7 dp dots.
- **The end.** 1200 ms after the last note (`FEEDBACK_MS`, so "🎉 That's it!" is seen first) comes the summary: the trophy, which says the
  first tries over the notes to a screen reader (`headlineFor(score, of)` gives the headline, in the hero row, one shared `SummaryHeroRow` with the notes
  game's: beside Pick there, alone and centered here since 2026-12-08, with the tray under it), the thing's sticker large (88 by 100 dp, larger than the notes' largest key) with its color
  rising from where the round began, and Again.
  No number, no sound. A round that ends saves the thing's sticker, logs `notes.scale_round`, ends the recording and closes the microphone.
- **The sticker** (`ScaleProgress`, stored per thing, never reset): a round with no shown note fills a fifth of its thing's sticker; a
  round with a shown note takes a fifth back, never below empty; at five fifths the thing is learned and stays learned (a known note of
  the notes' book loses nothing either), with a star over its corner. Since 2026-12-04 a key's scale and its arpeggio are two stickers,
  each filled by its own rounds (a minor's scale by a round in any form), and the chromatic scales and the sevenths have theirs
  (Claude's call in the spec); on 2026-12-03 a key's one sticker filled from both. A screen reader hears an arpeggio's sticker as one
  ("G major arpeggio" / "G-dur, akord", `scaleSpokenName`, nothing on screen), so it is not taken for the key's scale. A round with a
  note the phone did not hear but no shown one leaves the sticker as it was, neither more nor less (the user's ruling of 2026-12-03, on
  the final review's point that skipping a note was credited as unheard, so an arpeggio played G–D–G–D–G still filled a fifth in a
  memory game; taking one back would make the phone's miss hers). Until then such a round filled a fifth. A scales round adds nothing to
  the notes' sticker book; its things have their own. The sticker is a picture: no count on it.
- **Pick** (since 2026-12-04, spec `2026-12-04-scales-lighter-pick-design.md`, "Pick"; on 2026-12-03 one card of key stickers, a rule
  and three labeled rows of chips, Play, Minor as and How far) swaps the staff for the picker in place, as the notes picker does, and has
  two levels: the user's "ok" on the drawing of 2026-12-04. Turned down the same day: a third chip, "More", in the Play row, opening a
  second page of the eight new things (the user: "looks very packed"), and a fifth tile on the grid for them (dropped in the design the
  user okayed: every child would see a tile most will not need for years, the tiles would be a third shorter, the grid would scroll on
  the smallest phones, and the games to come want that room). Gone from Pick: the Play row, the How far row and the rule over them.
  - **The four pictures** (`ScalePictures`): Pick opens on them every time. The hero row's title is "🎒 What shall we play?" / "🎒 Što
    sviramo?" alone (as the notes picker's, Pick is not beside it). Four tiles, two by two in the card over OK, one for each kind
    (`ScaleKind`): "🪜 Scales", "🔺 Arpeggios", "🌈 Chromatic", "🔻 Sevenths" / "🪜 Ljestvice", "🔺 Akordi", "🌈 Kromatske", "🔻 Septakordi".
    A tile is the grid's tile (`PictureTile`, which the grid's `GameTile` and Pick's tiles share; the grid stayed the same to the byte): a
    small staff with a few heads (the grid's `MiniStaff`, no slot; a fixed drawing, not her choice: G A B C D for scales, G B D G for
    arpeggios, G G♯ A A♯ with their sharps for chromatic, D F♯ A C for sevenths), its emoji and word, the word shrinking to `WordFloor`
    with the emoji in it as the grid's tiles have theirs, and under them the beads of what is chosen in it, 20 dp, as many as the tile
    holds, the last of them the plain "…" bead when more are chosen (five and "…" at 411 dp, four and "…" at 360; a tile with no more
    things than it holds shows them all), or one empty dashed bead when nothing is. A screen
    reader hears a tile as a button named by its word and the spoken names of what is chosen in it ("Arpeggios: G major arpeggio, E minor
    arpeggio", `scale_tile_spoken`, no count), or by its word alone. OK, the ⬅️ (named "Back to the game" there) and the phone's Back
    close Pick.
  - **A page** (`ScalesPage`, `ScalesPicker.kt`): a tile opens its kind's page, titled with the tile's emoji and word, which holds that
    kind's stickers and nothing else, each a `ScaleSticker` in its note's letter's color that fills as she learns it, an off one a dashed
    box as the notes picker's off keys are. Scales: the majors' line and the minors' (the nine majors C G D A E F B♭ E♭ A♭ and the eight
    minors a e b f♯ d g c f; Croatian C G D A E F B Es As and a e h fis d g c f), and right under them the one row of chips **Minor as**
    (natural, harmonic, melodic: any, at least one; one choice for every minor scale). Arpeggios: the same two lines of the keys'
    arpeggios, nothing else. Chromatic: one line of four under "Start on" / "Kreni od" (G D C♯ F; Croatian G D Cis F). Sevenths: three
    under "Dominant, in" / "Dominantni, u" (G A B♭; Croatian G A B) and one under "Diminished, start on" / "Smanjeni, kreni od" (E♭; Es).
    A short page's labels are too long for the rows' column and stand over their lines, one size a page (`overLabelSize`), 10 dp over
    them so a learned sticker's star stays off the words; the lines stand in the middle of the room over OK. OK, the ⬅️ (named "Back to
    the pictures" there) and the phone's Back go back to the four pictures. A screen reader hears an arpeggio's sticker as one ("G major
    arpeggio").
  - **Choosing.** A choice applies as it is tapped and is saved; a change starts a fresh round, and opening Pick or a page starts
    nothing. At least one thing stays chosen over the four pages together, so a tap on the last one does nothing (as on the notes
    picker's last note), and a page may be empty; the last form of the minor stays on. The microphone stays closed under both levels.
  - **Always the four pictures.** No way out of Pick leaves a page open: OK, the ⬅️ and the phone's Back go from a page to the four
    pictures and only from there out, and leaving the game for the grid takes the page with it. So nothing sets the page back when Pick
    opens (`ScalesPickSidewaysTest`'s `scales_pick_always_opens_on_the_four_pictures` pins it, every way out, upright and on its side).
    A turn of the phone keeps the page (`scalePage`, kept beside `choosingNotes` in `OpenGame`).
  - **A double tap.** Each level sees no touch for a double tap's time after it comes up (`Modifier.seesNoTouchForADoubleTap`, the grid's
    guard, "The two games"): a tile opens its page where a sticker then stands under the finger, and a page's OK stands where the four
    pictures' OK does, so the second tap of a double tap would switch a sticker or close Pick (Claude's call of 2026-12-04). The ⬅️ and
    the phone's Back are not held back.
  - **Sizes.** Every level counts its own height to the dp and fits the tab's minimum, 602 dp, where the card is 430 dp tall, with
    nothing scrolling and every word whole at twice the text, in both languages. A sticker is one size on every page: as wide as the key
    pages' lines give, six to a line on a 411 dp phone and five on a 360 one (the short pages show the same stickers, as the drawing has
    them, though their room would give wider ones: Claude's call), and as tall as its page leaves, in whole dp, from 34 to 46. Every page's
    stickers are 46 at the tab's minimum since the Play and How far rows went (36 there on 2026-12-03, when 46 needed a card of about 470
    dp, which the user's Galaxy A55 has). Claude's calls where the drawing differed: the app's 84 dp OK (the drawing's 54), chips 32 dp
    tall (34), and a tile's beads 20 dp (22), so a tile holds the drawing's count. Since the final review of 2026-12-03
    every sticker and chip takes a tap in 48 x 48 dp at least with its drawing and the layout unchanged (`HitAreas`): Compose gives a
    touch that lands on no target to the nearest one whose `ViewConfiguration.minimumTouchTargetSize` around it holds it, and the picker
    sets that size to a sticker and its gap (48 at least), and to 48 for the chips, so two stickers' areas meet halfway across the gap
    between them. A chip reaches 8 dp over its drawing and a sticker 4.5 dp under its own, so the chips stand `FORMS_GAP` (10 dp, room
    for what a layout rounds included) under the minors' last line and the two areas never meet at any density (2026-12-07, found on the
    emulator: with the 6 dp gap of 2026-12-04 they met by 2.5 dp, and a tap 6 dp over "natural" took the C minor sticker 3.9 dp over it,
    the nearer; `ScalesPickerGeometryTest` works the gap out at every density, `NotesScreenTest` reads the areas). The row labels are one size, 13 sp, growing with the phone's text, and the three (Major, Minor, Minor as) shrink
    together to the size the longest needs (two lines at most, whole words, 9 dp at the least). Until the final review of 2026-12-03 the
    size was 13 dp at every text size.
- **Where each round starts and what a fresh install has.** Each key's tonic at its lowest on the flute, C4 to B4 (`ScaleKey.tonic`), but
  C major over one octave from C5 (low C is hard for a beginner; the site's scale files start there too) and over a twelfth or two
  octaves from C4, scale and arpeggio alike. C minor starts on C4 over one octave (Claude's call: the spec's C5 exception is C major's
  alone, and a child choosing C minor is past the first year). Since 2026-12-04 a chromatic scale starts on its note, G4, D4, C♯4 or F4;
  a dominant seventh in G, A or B♭ (in the key of G4, A4 or B♭4) starts on the key's dominant, D4, E4 or F4, and ends on the key's tonic;
  the diminished seventh starts on E♭4. A fresh install has the G major scale, natural, one octave. A minor's arpeggio is one, the
  natural minor's, whatever forms are chosen. Every chosen thing is a turn, a minor scale one for each chosen form. The next round is
  drawn at random from the turns (`ScaleChoice.turns`, in Pick's order, `ScaleItems.ALL`, and the forms in theirs, never the order a set
  iterates), never the one just played (the same thing in the same form) when there is a choice, from a seed of its own so a kept round
  replays.
- **How far** (2026-12-04, the spec's "How far"): each thing keeps its own range, one octave until she changes it on the name button. A
  scale, an arpeggio and a chromatic scale go one octave, a twelfth or two octaves (the chromatic scale's twelfth is Claude's call in the
  spec, so its button behaves as a scale's), a seventh one octave or two (`ScaleNotes` refuses a seventh over a twelfth); a minor key's
  scale has one range for all its forms. A range is kept while its thing is switched off. On 2026-12-03 one range served every key, and
  she changed it back and forth by hand.
- **Stored by name, never renamed or reordered** (since 2026-12-04): the chosen things under `scale_keys` (the scales, as on 2026-12-03),
  `scale_arpeggios`, `scale_chromatic` and `scale_sevenths`; `scale_forms`; each thing's range when it is not its first under
  `scale_ranges` (`<KIND>/<name>:<SPAN>`, so `ScaleKind`'s names are stored too); the stickers under `scale_progress` (the scales', as
  before), `scale_arpeggio_progress`, `scale_chromatic_progress` and `scale_seventh_progress`. A thing is stored by its name within its
  kind: a key's scale and its arpeggio by the `ScaleKey`'s name, a chromatic scale and a seventh by their own (`ChromaticScale`,
  `SeventhChord`), each list append only (`ScaleChoiceTest` pins the keys' names, `ScaleItemTest` the others' and `ScaleKind`'s).
  `ScaleChoice.decode` and `ScaleProgress.decode` look names up in the lists, never `valueOf`, and drop a name this build does not know; a
  page's set never stored is its default (the G major scale for the scales, nothing for the others), one stored empty stays empty, and
  only when all four come out empty is the choice the fresh install's; a range that does not parse, or one its thing cannot take, is
  dropped, and the thing goes its first (`rangeOf`). `scale_play` and `scale_span` (scale and/or arpeggio, and one range for every key,
  2026-12-03) are read and written by nothing since 2026-12-04, and their names are never used again, as `notes_game`. No migration
  was needed (the build of 2026-12-03 is in no release): `scale_keys`, `scale_forms` and `scale_progress` keep their meaning and are read
  as before, and `scale_play` and `scale_span` are ignored (`SharedPreferencesSettingsStoreTest`,
  `a_choice_stored_by_the_build_of_2026_12_03_reads_as_those_keys_scales`).
- **Recordings** (debug builds only): every round is kept as Hold's are, in `sessions/<time>-scale/` (`FileSessionRecorder.SCALE_SUFFIX`),
  its audio, its frame table (`SCALE_HEADER`) and its log, twenty of each kind, for replay on the laptop (`ScaleReplay`) and for sweeping
  the stray window (`StrayWindowSweepTest`): the `sessions` skill, "A scale round". A recording of a round is a child's playing and is
  never committed (the repository is public).
- **What was checked, and what is open.** Two gates of the plan were Claude's checks against the user's picked drawings (the screen's
  staff, and the sideways pages at 915, 800 and 640 dp), made on 2026-12-03; they passed after the staff was redrawn at real proportions
  and after the ninth sticker's pixel squeeze at 640 was fixed (`ROW_SLACK`, "Sideways" below). The user had not seen the built
  screens then.
  **Open for the user, each with a recommendation:** (1) the staff's size: answered on 2026-12-08, the user wanting it bigger, and it is 16 dp
  now (above; the grid had freed 75 dp, so the card was tall around a staff of 40 dp, and width, not height, limits how many notes stand in
  sight); (2) the chips' 32 dp height (touch size): kept for the child's phone test; (3) whether the shared tracker should take the three-frame
  median (above); (4) the scales whose lowest note is C4 to E4, open to a voice at C4 or D4 (above); (5) the Croatian words below.
  The Pick of 2026-12-04, the name button and a long round's dots were Claude's checks against the drawing the user okayed, on the JVM's
  pictures (which draw no 🪜), at the gates of that build. The user approved that flow from true-size drawings laid over pictures of the
  built screens and has not seen the rebuilt Pick on a phone. The same holds for 2026-12-08: the 16 dp staff, the tray and the
  larger dots were built from the drawings the user answered "A" to and approved as a design, and the corner on its side is Claude's call
  ("As built and not ruled"); the user has not seen them on a phone.
  The child has not yet played the scales game at all: her first rounds are this Pick's test too. **Seen on the emulator on 2026-12-07:** the 49 dots at 360 dp (5.9 dp and 0.6 apart) read there as on the JVM's
  picture, the rings of the notes to come a fine chain; the 🌈 stood 1.9 dp over the bars in the name button and is drawn smaller since
  (above, "The hero row"). **Open, for the user:** the empty bars by night are there but faint (outlined in the border's color, about
  1.3 to 1 against the raised navy; 1.5 to 1 against the white face by day). The listening did not change for
  the new kinds: a throwaway test on 2026-12-04 played all eight through the real detector, tongued and slurred, at 350 and 200 ms a
  note, 45 cents flat to 45 sharp, 252 rounds with every note a first try, and `ScalePathTest` keeps thirty-two of them.

## The sticker book

The user's call (2026-11-07): "the notes themselves are the collection". It reverses the 2026-10-22 "no history"
call, which was Claude's, now revisited with the user. Dropped in a line each and not to re-propose: a sticker album
screen, a path across rounds, auto-unlocking notes, daily streaks, mixing Find and Hear in one round.

- `NoteProgress` (`domain/notes/`) is a count from 0 to `KNOWN_AT` (8) per note of `StaffNotes.ALL`; zero is never
  kept, so two progresses that mean the same are equal. `found` adds one, `missed` takes one and never goes below 0,
  and a note at 8 is known for good: **a miss on a known note costs nothing and the star stays.** The ViewModel adds one
  for a first-try find in either game, and takes one from the note asked on its first wrong tap, once per answered note
  however many crosses it takes (so a guessing child cannot hold a note at zero while its neighbors fill). Nothing
  resets the book and there are no profiles; a sibling shares it. 8 because a note comes about twice a round with five
  chosen, so four clean rounds fill it (Claude's call, for a child to check).
- Stored as `note_progress`, a string set of `midi:count` (`SettingsStore.loadNoteProgress`, `saveNoteProgress`), saved
  at once on each change, and read as leniently as `practice_notes`: an entry that is not `midi:count` or whose midi is
  not on the staff is dropped, a count is clamped to 0..8.
- **The picker's chosen keys** are `NoteKey` (44 x 50): the tint is the ground (`noteTint` in `ui/common/Labels.kt`,
  the letter's candy tint, `FluteColors.noteTints`, a light pastel of its hue by day and a deep one at night, since
  2026-12-01, the user's "tints B"; the letter color at 0.3 over the card color before, dusty with the Rainbow colors) and the letter color fills the key from the
  bottom to count / 8 of its height. At 8 the key is solid and wears a ⭐ (14 dp, sized in dp as a picture, so large
  text does not grow it past the room kept over a key) over its top-right corner, described
  "C4, learned" (`note_known`). The star hangs outside the outline, so whatever holds a `NoteKey` must not clip it. An
  unchosen key stays dashed and shows nothing of its count; it keeps it and shows it again when chosen. No number is on
  a key and a screen reader hears no "3 of 8" either: a count in the description was considered and not built.
  The name and the star are the sticker face's own since 2026-12-19 (`StickerFace` with `StickerLabel`, the user's yes to
  one look with the scales stickers; each caller built its own until then and the two had come apart): the name is a
  picture too, 22 dp on the 50 dp key, so large text no longer grows it (it grew and was shrunk back into the key), it
  shrinks to 8 dp at the least (10 before) inside 4 dp of air at each side (3), and a key that is off draws the same label.
- **The key's label color** is ink (`InkOnFill`) on a bright ground and the theme's text color on the dark tint of
  night (ground luminance under 0.2, `labelOn`). The dark tint is a surface like the card, not a bright fill, and ink
  on it is 1.7 to 2.3:1. The name sits across the fill's edge while a note is under way, so where the two grounds want
  different colors (night, 1 to 7 of 8) the name is drawn twice (`ClippedToGround`, two key-sized boxes): the text
  color clipped to the tint above the edge, ink clipped to the fill below it, so half a letter is never lost (before
  the fix wave of 2026-11-07 one color served the whole name, and at 3 to 5 of 8 half of it was unreadable). The
  second copy has no semantics in either tree (`clearAndSetSemantics` on the text itself), so the key keeps one name
  for a screen reader and a test. Where both grounds want ink (all of light mode) the name is drawn once, as before.
  Pinned by `a_half_learned_key_keeps_its_whole_name_in_dark_mode` and `a_half_learned_key_is_ink_all_over_in_light_mode`
  (pixels of the name above and below the edge).
- **Pick's dots** (`letterDotColors`, `LetterDots`): one per letter among the chosen notes, solid in the letter's color
  when every chosen note of that letter is known and the pale tint otherwise, so the row is the book's spine. Beads
  with their letter since 2026-12-01 (the user's pick A, spec `2026-12-01-letters-on-balloons-and-beads-design.md`):
  with the Rainbow colors every letter stands at one lightness, and a red-green color-blind child saw two grays, so
  each bead carries its letter (C to B, H in Croatian) at 2/3 of the bead in dp, ink on a solid bead and on a tint the
  picker's keys' color (`labelOn`), hidden from a screen reader. Upright 12 dp, 2 apart, in the same 60 x 116 dp
  button (10 and 3 before); 11 for six letters and 10 for seven (`uprightBeadSize`), as the final review found seven
  12 dp beads running 3 dp into the button's rounded ends at twice the text, where the word pushes the row down into
  the curve.
- **The summary is one message** (2026-11-10, the user's "4C" of three drawn options: A as it was, B without the
  duplicates, C this; the page is https://claude.ai/artifact/PbsKoRyeJvf17VzucDwKDz). The card holds the trophy, the
  keys of the notes asked and Again, and nothing else. Until then it also held its own row of ten stars and three
  tiles (the best streak in flames, the aim in one to three stars, the speed as one of the metronome's animals), which
  were the user's canvas of 2026-10-24: the review of 2026-11-10 counted the same ten stars twice on one screen in two
  orders (sorted in the card, in the round's order under it), the aim as a third way of saying them, and a slow animal
  under "Great job!", which also rewards hurrying. The score is the row of places under the card, where the child
  watched it fill; the trophy says it to a screen reader ("Right first time: 8 of 10", `summary_stars`, on the
  trophy's box). Gone with the tiles: `SummaryStars`, `SummaryTiles`, the rules `aimStars`, `speed` and
  `accuracyPercent` and the words `summary_streak`, `summary_aim`, `summary_speed`, `aim_description`,
  `speed_description` (git keeps them). `NotesRound.taps`, which nothing read, went on 2026-11-23; `bestStreak` and
  `roundMillis` still go to the `notes.round` log line. Do not bring a tile back without the user.
- **The summary's keys** (`SummaryKeys`, `RoundSummary.kt`) are the notes asked this round (`askedThisRound`), plain
  `NoteKey`s in staff order, and they are the reward, so they are large: up to 62 x 70 (1.4 times the picker's 44 x
  50, the size the user chose from the drawing), 8 apart, in rows of up to five evened out (`summaryKeyRows`: six are
  three and three, seven four and three, ten five and five; a round asks ten notes at most, so never more than two
  rows), every key as wide as the widest row has room for and its height following (`summaryKeySize`: five fill a
  411 dp phone's 339 dp stage at 61 dp each). A key's name, star and sparkle grow with it (`NoteKey`'s `scale`). The
  first draft showed every chosen note, and with fifteen chosen three rows do not fit under the pills at any trophy
  size; the notes asked are what the round earned anyway. A key that grew this round (`grewThisRound`) hops, the
  trophy's own hop, with ✨ over its top-left corner; one that became known gets its star the same way. The block is
  one accessible node: "Your notes", then the names of the notes that grew. It keeps `NoteKeyOverhang` (10 dp) of room
  above the first row for the star and sparkle, outside its own bounds.
- **The color rises.** A round remembers the progress it began with (`NotesRound.startProgress`, set by `open`), and
  each summary key starts as full as its note was then and moves to where the round took it, 400 ms after it appears
  and over 900 ms (`risingShare` in `PracticeNotePicker.kt`; down after a miss, though mostly up): the child sees the
  note grow instead of finding it grown. The picker's keys do not move. The phone's "remove animations" setting makes
  it a jump. Pinned on the emulator by `the_keys_color_rises_from_where_the_round_began`.
- **The trophy gives way** (`fitSummary`, `RoundSummary.kt`), to the room the stage has, and the keys keep their size.
  At most 90 dp (90 rather than 100 leaves a phone with another emoji font a margin: the user's Galaxy A55 draws emoji
  with Samsung's metrics), down to 36 dp (both in sp until 2026-12-22: a picture, so large text no longer grows it, and
  `fitSummary` measures it at the dp size), the largest that fits with 16 dp left for the parts to stand apart (the
  first render of ten notes asked on a 653 dp tab had the keys right on Again).
- **The summary fits or scrolls.** Its column is `fitOrScroll` at a minimum worked out from its parts at the sizes
  chosen (`summaryMinHeight`): the trophy measured with the phone's own emoji font (a line is 1.364 times the size
  here, not the 1.2 `Emoji` asks for), the key rows, Again (`BigActionHeight`, internal for this) and 8 dp under it,
  with gaps of at least 2 dp. Upright on a 411 dp phone nothing scrolls, with five notes asked or with ten, from the
  915 dp phone (a tab of 713 dp, the stage 463 inside; 442 until 2026-12-03, and a 442 stage is a 692 dp tab now) down to the tab's 602 dp minimum (the stage 352; 623 dp until 2026-12-03); were a stage
  shorter still, the summary scrolls rather than squeeze Again, since a child must always reach it. Pinned by
  `RoundSummaryFitTest` (the rules, with the emulator's emoji line), `the_summarys_keys_are_large_and_stand_in_rows_of_five`,
  `the_keys_of_both_rows_are_as_wide_as_each_other`, `the_summary_fits_the_stage_with_ten_notes_asked_and_two_rows` (713),
  `the_summary_fits_a_shorter_tab_with_five_notes_asked` (629; 650 until 2026-12-03) and `the_summary_keeps_again_whole_at_the_tab_minimum`
  (602, and 629 with ten asked; 623 and 650 until 2026-12-03).

## Celebrations

Drawn, not played: the app has one tone synth, and a fanfare would be new audio, for another day.

- **`StreakBurst`** (`Celebrations.kt`) at every multiple of five flames (5, 10, 15, and nothing for other streaks):
  six pieces, ✨ and 🎉, rise 120 dp from the middle of the staff and fade over 1 s (`BURST_MS`). It is drawn over the
  staff in the same box and handles no touch, so the slide goes through; it is sized in dp, hidden from accessibility
  (the tag is only for tests), and upright and sideways alike. It replays when the picker is closed at an unchanged
  streak of five (accepted: harmless, and fixing it means hoisting "shown" state above `Question`).
- **A perfect round** (ten first try): the summary's trophy hops 16 dp instead of 10, upright and sideways, with ✨
  either side (28 dp, in dp as pictures) under the "Amazing!" it already gets. The sparkles are upright only; sideways
  has no room planned for them in the card's row, and that was left for the user to ask for.

## Sideways

Since 2026-11-05 (spec `docs/superpowers/specs/2026-11-05-landscape-design.md`, "Notes game"; what every tab
shares sideways is in `../DESIGN.md`), and arranged for the two games on 2026-11-07 (the spec above, "Sideways"; the
true-size drawings and the emulator shots of the built screens are in
`.superpowers/sdd/2026-11-07-notes-hear-and-sticker-book/task-11-drawings/`, local only). `OpenGame` (the open game, which
`NotesContent` shows in place of the grid) keeps
`choosingNotes` above the branch, so the picker stays open when the phone turns (and the scales game's Pick its page, `scalePage`,
since 2026-12-04), and then, when `LocalSideways`, hands
over to `NotesSideways` (`NotesSideways.kt`). The phone is in the hand here, not on a stand. One layout, three screens,
and **the round ⬅️ heads the right column on all of them** (since 2026-12-03, `GameBackKey`, the upright key, 48 dp, in
the same place on the question, Hold's question, the picker and the summary; the grid took the choosing of games, and the
three word pills that stood there, `GamePillsSideways`, 30 dp tall and 6 apart since Hold and 44 and 8 at 400 dp tall
or more before, are gone). The round's places are 28 dp and 7 apart on every phone again (they were 23 and 4 under 400 dp tall from Hold's third
pill, 2026-11-28, and 28 and 7 before it), Find's and Hear's ten in two columns and Hold's five in one; `NotesSidewaysTest` pins the column
at 360 and 411 tall for all three games (`the_places_are_28_dp_and_7_apart_on_every_phone`). Hold's question sideways is
`HoldSideways` ("Hold"): no panel, the card from the rail to the column with the balloon on the left and the line over the
fingering (205 to 340 dp) on the right, the balloon at 1.2, 1.1 and 0.84 of its size at 915 x 411, 800 x 360 and 640 x 360.

- **Playing.** From the left: the rail; a 124 dp panel on the page with the bubble (108 dp: the note in Find, the
  speaker in Hear, which waits while a finger is `placing`), the streak and the feedback line (each in a fixed slot, so
  nothing moves when the first flame or a line comes; the word "Find" is gone); the staff's card (padding 10, not 16:
  the staff needs the height); and the right column: the ⬅️, the ten round places as two columns of five under it (14 dp apart), and Pick
  low. The staff gets the phrase and the lock as upright does, and `StreakBurst` over it. The note stays in the middle of
  the staff, leaving the right side for the sliding finger, and the card stays clear of the 30 dp swipe-back zones at
  both screen edges.
- **`NoteStaff` is the one upright draws**, `END_MARGIN_PLACES` included, and so is the touch, slide and accessibility
  behavior: it takes the card's full height and a place is the staff's height over the visible places plus
  two. That gives these places (the mockup in `hand.html` draws no margin places and leaves out c1, so its
  bands are taller; these are what is built, and `NotesSidewaysTest` pins them):

  | Window | Default notes | All fifteen |
  |---|---|---|
  | Sideways, 411 tall | 26 dp | 22 dp |
  | Sideways, 360 tall | 23 dp | 19 dp |
  | Upright, the 915 dp phone (framed), worked out | about 33 dp | about 27 dp |
  | Upright at its 602 dp minimum, worked out | about 25 dp | about 21 dp |

  The two upright rows are worked out, not measured: the places are larger since the grid (2026-12-03), as the back row
  replaced the pills and the line's own row, so the question's card is 75 dp taller at a given tab height, and at the 602 dp
  minimum its stage is the summary's 352 dp inside, 54 dp more than the question's 298 at 623, and the staff gains as much over
  the same slots. They come from the figures measured before the grid, 27.6 and 22.9 dp on the 915 dp phone and 21 and 18 at
  the then 623 dp minimum (about 387 dp of staff over 14 or 17 slots, and about 294 and 306 at the minimum), plus those gains
  (387 + 75 = 462 over 14 and 17; 294 + 54 and 306 + 54 over the same).
  The upright 915 dp row was measured in the app on the emulator (2026-11-07, a 411 x 914 dp window with the bars: the
  staff 387 dp tall, over 14 or 17 slots), the pills and the shorter hero row included; it was 31 and 26 before the
  pills (the spec expected 28 for the usual notes). The old minimum row was what the
  560 gave, as the minimum grew by exactly what the pills cost. The tab never scrolls sideways at 360 dp tall or
  more, because scrolling would fight the slide. Whether a finger can slide and let go at the 19 to 22 dp places is the
  one thing only a real phone can say; it is the worst case the spec names.
- **The ⬅️ and the places** (2026-12-03, the design's own call, drawn at 915, 800 and 640 dp wide; the user's sideways
  gate stood unanswered and the build went on as drawn, so the user can still object). The 48 dp ⬅️ stands where the three pills
  were. At 360 tall the column is 330 dp inside (the window less the page's 8 + 8 and the column's 6 + 8): the ⬅️ (48), the
  14 dp under it, the ten places (5 x 28 + 4 x 7 = 168) and Pick (84) come to 314 of it. On the question the ⬅️ and the
  places are one block at the top and Pick stands low (the page's spread); on the picker and the summary the column is the ⬅️
  and the screen's two buttons, spread by the page as before. The pills were under the 48 dp tap guideline at 30 dp (ruled
  2026-11-07, for the user to judge on a phone); the ⬅️ is not. `SidewaysPlainButton` (in `ui/common`, every tab's
  sideways buttons) floors its word at 12 dp since the fix wave of 2026-11-07: its old 12 sp floor doubled at twice the text
  and cut "👂 Slušaj" (135 wide in a 131 box on the 10-inch tablet sideways in Croatian), which failed `TabletFitTest`'s
  notes cases. The grid's tile words are pinned whole at 1x, 1.5x and 2x text in both languages by `NotesSidewaysTest`
  (three phones), and at 2x on every tablet size by `TabletFitTest` (`the_notes_grid_fits`).
- **Which notes?** The ⬅️ (which closes the picker and is named "Back to the game"), Sound, OK low in the column; the title
  and the same rows as upright in the card, with bigger keys (78 x 62, shrinking to fit: about 72 at 800 wide, 48 at 640),
  the same `NoteKey`s with their fill and star (the upright key's name and star: the bigger key does not grow them). The
  ten places hide here. The title is `SidewaysPickerTitle`, the scales Pick's too, one look since 2026-12-19 (the user's
  yes): the backpack a 30 dp picture (32 sp before, which doubled at the largest text) and the words shrinking to
  `PickerTitleFloor` (`WordFloor` before).
- **End of the round.** The trophy hopping on the left of the card beside the headline, and under the headline the
  keys of the notes asked, as large as the room beside the trophy holds (`summaryKeySize` of that room: 51 x 58 at 640
  wide, 62 x 70 at 915), with `SummaryKeys`' 10 dp of room on top; the ⬅️ at the head of the column, Pick and Again low. Still
  no numbers, and since 2026-11-10 no row of stars and no tiles, as upright. The trophy's size comes from the card's
  width, in dp.
- **Ten notes asked** are two rows of five (130 to 156 dp). The card is 312 dp inside at 360 tall (363 at 411): the
  gaps are 10 dp when the keys take two rows (16 otherwise), and the headline is the column's one weighted child,
  measured last, so its `autoSize` takes the height the keys leave and the keys keep theirs.
- Pick has its letter dots on both the question and the summary, so it is one button on both; the summary
  mockup drew it without. The dots are 12 dp, 2 apart (11 and 3 until the letters, 2026-12-01); seven of them (all
  fifteen notes) shrink to 10 on the 100 dp column, so that the row keeps 9 dp from the button's outline
  (`SidewaysGeometry.pickDotSize`).
- **Scales** (2026-12-03, `ScalesSideways.kt`, `ScalesSidewaysGeometry`; drawn at 915 x 411, 800 x 360 and 640 x 360 dp and checked by
  Claude against the spec's "as Hold's sideways page" and this section's rules; the staff's size is as upright's, settled on 2026-12-08).
  The same three screens in the shape of Hold's page (`SidewaysPage`): the card from the rail to the column, and in the column the ⬅️ at its head
  and Pick (question and summary) or OK (picker) low. Every number is counted from the card's inside, the page's card less its 3 dp
  outline: 677 x 389, 586 x 338 and 426 x 338 on the three phones.
  - **The question: the staff beside the words at a card of 573 dp or more inside, over them below it** (`stacked`: the staff's
    `STAFF_WANT`, 346, 10 and 12 dp of air and the words' least, 205, the chart's and Hold's). So 915 and 800 stand beside and 640 over.
    Beside: the staff on the left (four columns under a key of two signs at the 16 dp staff space, and 6 dp over; 340 for five at
    10 dp until 2026-12-08), the words in a column of 205 to 340 dp, the
    line over the scale's name, its button since 2026-12-04 (its fingering after a second miss), centered as one block as Hold's chart
    is: two lines at 40 sp where the words have 300 dp or more, three at 28 under. Over: the staff the full width, under it one row 76
    dp tall with the line (two lines of 28 sp) and the name or fingering (45 % of the card, 205 to 340 dp), 10 dp from the card's sides
    (the staff's own margin) and 8 between; a 640 dp phone with a camera cutout is called sideways at its full width and `MainFrame`
    takes the cutout off the tab afterwards (`EndCutout`, about 45 dp), so the app gives it what a 595 x 360 dp window gives, 381 dp
    inside, and the line 148 dp beside the name's 205: its longest Croatian line is still set at a 25 dp font (30 dp a line) and more at
    twice the text, the bar the test holds every line to, on that phone as on the three drawn ones. Under both, across the card's foot,
    the dots (40 dp tall and 4 under them, 32 until 2026-12-08), 460 dp wide for two octaves of a scale at 12 dp: the 915 and 800 dp
    phones' feet hold them, the 640's does not. A longer round's dots stand closer and smaller to fill the foot less `FOOT_SIDE` (16
    dp) either side, clear of the card's round corners ("Scales", "The dots"): at 640 x 360 two octaves are about 11.7 dp, 2 apart,
    and a chromatic scale's 49 keep 7 dp, about 1 apart, across 394 dp. On the phones with the words under the staff, 640 x 360 and the
    cutout's 595 dp, the card has 218 dp for the staff after the dots' taller strip, which gives the tallest rounds (B♭ major and b
    minor over two octaves) 15.6 dp, not 16; every other round and phone has its 16.
  - **Pick in the column's corner** (since 2026-12-08, `SidewaysScaleCorner`, `ScalePickTrayGeometry.corner`; spec "A phone on its side"): Pick
    stays in the column and grows with what is chosen, one rule on every phone (Claude's call: the first drawing put the tray under the
    name button, but a narrow phone on its side has no height for one more row, and its staff would be smaller than before). The button is
    the sideways Pick's own: its frame (`SidewaysGeometry.PICK_*`: 84 dp at the least, 30 dp corners, a 5 dp shadow) and its
    backpack-and-word row (`SidewaysPickWord`, in `NotesSideways.kt`) are the notes games' too, so a change to either changes theirs.
    Its face is as tall as its rows need, at least the 84 dp it had (with one thing chosen it is exactly that), and it spends 64 dp
    besides its rows: the word's row of 33, the 4 under it and 13.5 over the word and under the last row (`CORNER_EDGE`, the room the
    word's top corners need inside the 30 dp curve). The word's row stands 6 dp in from the face's sides, the notes games' Pick's
    (`SidewaysGeometry.PICK_WORD_SIDE`). A word that fills the row at nearly its full size (Spanish "Elegir", Italian "Scegli", French
    "Choisir") has a text box taller than its letters, whose top corners cross the curve by up to 1.2 dp; its letters stand 1.1 dp inside
    the outline at the least (the emulator, 2026-12-18), so the test reads the ink (`NotesSidewaysTest`'s `inkOf`). From 2026-12-17 the corner
    kept its word 9.5 dp in to clear the box, which drew Croatian "Odaberi" and German "Wählen" a tenth smaller than they shipped; the final
    review of 2026-12-18 put it back. The word's row is the backpack's text box, which on a phone is 1.37 times its 24 dp,
    32.9 (the JVM's is 1.2): counted as 29 until 2026-12-08, with a 15.5 dp edge, the row held the box to 29 on the emulator, cut the
    backpack's foot and stood it 2 dp low against its word, which the notes games' button, whose row is the box, does not do; so the row is
    33 and the edge 13.5, and the 64 dp and the table of bead sizes are as they were (`NotesSidewaysTest`'s backpack case reads both buttons
    side by side by pixels). Under the word a row for each kind: the kind's emoji, then its beads, further rows under its first
    bead. Three beads a row in the 116 dp column, two in the 100 dp one, at 20 dp (`ScalePickTrayGeometry.cornerRowsRoom`: the column less
    `SidewaysGeometry.PICK_DOT_INSET`, 9 dp, either side). The beads are the largest of 20, 16 and 12 dp at which every row fits the room the button is measured in, so it never
    reaches what stands over it or under it, the ⬅️ and Again.
    **On the question** its foot stands on the column's foot, where Pick stood, and it grows upward; its face keeps 8 dp from the ⬅️. Seven
    and thirteen things are 20 dp beads, and all forty-two are shown, at 16 dp on the 915 x 411 phone and 12 on the phones 360 dp tall.
    **On the summary** it stands centered between the ⬅️ and Again and grows both ways: the room it is measured in is cut 13 dp over and under
    (the 8 dp of air and the 5 dp shadow's room, `cornerAirOver`, `cornerAirUnder`), so the face keeps at least 13 dp from the ⬅️ and from
    Again and its shadow at least 8 dp from Again, and the ⬅️ and Again stand where they did. In a window 411 dp tall seven things are 20 dp beads,
    thirteen 16, and all forty-two are shown at 12 dp. In one 360 dp tall seven things are 16 dp beads, thirteen are 12 dp and shown whole,
    and forty-two keep five rows of 12 dp beads and end in one plain "…" bead, after the last thing kept where its row has room for one more
    cell and in the last cell's place where it has not, and never where nothing is left out. That is the one place the choice is not shown
    whole (Claude's call). A tap anywhere on the button opens Pick, and a screen reader hears "Choose scales".
  - **Pick** (since 2026-12-04, `ScalesPickerSideways`; one card of the scales' rows on 2026-12-03): upright's two levels in the card,
    the ⬅️ at the column's head and OK low in it; OK does what upright's does, from a page to the four pictures and from them out of
    Pick. A level's title stands in the card in one place on every level (`PickTitleOnItsSide`: its emoji a 30 dp picture, the words 40
    dp tall). **The four pictures** stand in one row (`ScalePicturesRow`), 8 dp in from the card's inside and 8 apart, each tile a
    quarter of that less the gaps, as tall as the room. On its side a tile's emoji stands over its word as a 24 dp picture, the bare word
    under it (Claude's call of 2026-12-04: beside the word, "🔻 Septakordi" needs 80 dp at the 12 dp floor, more than a tile has at 640 dp
    or on the cutout's 595; over it, the word has the tile's width less 6 dp of air a side and stays whole and larger, at 20 sp on the
    wide phones); its staff is drawn whole at the tile's scale (`tilePictureScale`: 1.36 times at 915 dp, 1.14 at 800, 0.75 at 640, 0.65
    at 595, as the grid's sideways pictures are, `PictureAtScale`), and its beads are as many as its width holds (six, five, three and
    two). **A page** has its title and upright's pieces under it: the scales' and the arpeggios' pages the nine majors in one line and the
    eight minors in one; the stickers as wide as the room beside the label gives, at most 56 dp (34 at 640, 51 at 800, 56 at 915), and
    as tall as the card's height leaves (34 to 46). The scales' page keeps Minor as at the card's foot, as the one card of 2026-12-03 had it
    (its pictures are that card's to the byte), where upright it stands right under the minors. A layout rounds each of the
    nineteen children of a sticker line to whole pixels, which at the 800 x 360 test window's 1.5 px a dp cost 5 dp and squeezed the ninth
    major (46 dp for 51, found while building): the column is `ROW_SLACK` (12 dp) wider than its line, the title and the chips leave
    that free at their end so that they end where the stickers do, and the column is moved half of it right so that the line stands in the
    middle (pinned by the bounds on screen). At 595 x 360 (the cutout's) the stickers are 29 dp wide. The short pages' lines stand in the
    middle of the room under the title, their stickers the key pages' size (one sticker on every page, as upright), which looks sparse on
    the wide phones: seen and left. Each level takes no touch for a double tap's time after it comes up, its card and OK both, since OK
    stands in one place on both levels (each level in `key(page)`, so the wait starts again on every change of level); the ⬅️ and the
    phone's Back are not held back, and the ⬅️ is "Back to the pictures" on a page. The name button stands where the name stood and goes
    further as upright. Nothing scrolls at 640 x 360 and every word is whole at twice the text, in both languages.
  - **The summary:** the trophy and the thing's sticker in the card, the ⬅️ at the head of the column, Pick (the corner above) and Again low.
  - Nothing scrolls at 360 dp tall or more; the width goes to size and air, not to more things (`ui/DESIGN.md`, "Sideways").
- For an adb or `uiautomator` driven check: the bounds of the "Staff position N" nodes are not the drawn
  bands (the lowest and the top one carry the staff's margins and are taller, upright too), so a tap at a node's center can land in the
  next place, and at 360 dp tall the e1 place sat on the line between two nodes and was never hit. Tap the
  drawn bands instead: the nodes' union, cut into the visible places plus two (the margins), one tap per band.

## Tablets

Simply the phone layouts, zoomed (`../DESIGN.md`, "Tablets"), with nothing of their own.

## Logging (`FA.Notes`)

Tag `LogTags.NOTES`, through `Logger` like the others (root CLAUDE.md, "Logging and observability"). Names are stable.

- `notes.phrase` (`length`, `notes`: the midi numbers, space-separated, `phraseId`: the id it goes on screen with)
  at `d`, every time a Hear phrase is drawn, a round's first one included. Every reset (Again, and Hear opened from its
  tile; the tab left draws none, the grid holds a Find round) and every note switched in the picker draws one, so not
  every line is a phrase the child heard: a line whose
  `phraseId` is followed at once by the next one, with no tap between, was replaced unseen. Nothing logs a phrase's
  playing, so the id tells phrases apart but does not by itself say which ones sounded.
- `notes.round` (`game`, `notes`: how many notes are chosen, `score`, `bestStreak`, `millis`) at `d`, when a round ends.
- `notes.known` (`midi`) at `i`, the one time a note reaches 8.
- `notes.game` (`game`: `find`, `hear`, `hold` or, since 2026-12-03, `scales`) at `i` when a tile opens a game; `notes.grid` (`via`: `back_key` for the
  on-screen ⬅️, `back_button` for the phone's Back, `not_now` for Hold's microphone card) at `i` when the grid comes back
  (since 2026-12-03). Leaving the tab closes the game and logs no `notes.grid`: the child did not choose it. Both sit beside
  `notes.round`, which keeps the game's name in capitals (`game=HEAR`). `notes.game` comes before the `notes.phrase` a Hear
  round draws as it opens (`openGame` logs it first), so the log reads in the order it happened.
- Hold (since 2026-11-28): `notes.hold` (`action` `open` or `close`, `reason` on close: `left`, `picker`, `summary`, `grid`
  since 2026-12-03, `error`) at `i`, the microphone opening and closing; `notes.balloon` (`midi`, `beats` asked, `heldMs`, `end`: `flown`,
  `short`, `out_of_air`, `octave_up`, `octave_down`, `other_note` (`BalloonEnd`), `retry`, `pushedMs`; `stair` too until
  the climb went, 2026-11-28) at `d`, a balloon popped (`flown`, the word kept) or dropped; `notes.hold_round` (`notes`:
  how many are chosen, `score`: first tries, `flown`: the notes that got their balloon this round) at `d`; `notes.hold_error` (`message`) at `w`, the microphone failing.
  A debug build also keeps each Hold round, audio and all (the `sessions` skill).
- The scales game (since 2026-12-03; the names and fields are stable, the spec names these four): `notes.scale` (`key`: the thing's
  stored name since 2026-12-04, a `ScaleKey`'s for a key's scale and for its arpeggio, which `shape` tells apart, `FROM_G` or
  `DOMINANT_IN_B_FLAT` for a chromatic scale or a seventh; `mode`, `MAJOR` for a chromatic scale or a seventh, which do not read it;
  `shape`, `span`, `notes`: the written notes as MIDI numbers, space-separated) at `d` when a round is drawn, one per
  round, whether or not she hears it (a round replaced unseen is as in Hear's `notes.phrase`); `notes.scale_note` (`index`, `wanted`: MIDI,
  `heard`: MIDI, or `none` when the phone did not hear it, `mark`: `first`, `second` or `shown`) at `d` for each note credited (one frame
  can credit two: a note not heard, then the one she played); `notes.scale_round` (`first`: first tries, `shown`, `notes`) at `i` when the
  last note is played; `notes.scale_error` (`message`, with the exception) at `w`, the microphone failing. Since 2026-12-04 one more,
  `notes.scale_far` (`key`, `shape`, `span`: the thing and its new range) at `d` when the name button is tapped, then the fresh round's
  `notes.scale`. The scales microphone's
  opening and closing are not logged, and the game writes no `notes.round`. A debug build also keeps each round, audio and all (the
  `sessions` skill, "A scale round").

To read a child's Hear run: `adb logcat -v time -s FA.Notes`, then put each `notes.phrase` beside what the child did.
That is how the pace and the staircase get settled.

## Strings

New in both languages, Croatian in the informal singular: `hear_game` (👂 Hear / 👂 Slušaj), `notes_game` (Game /
Igra, the group of the pills until 2026-12-03 and of the grid's tiles since), `hear_again` (Hear it again / Poslušaj opet, the speaker bubble), `notes_listening` (👂 Listen /
👂 Slušaj, the line while a phrase sounds), `staff_description_hear`, `note_known` (%1$s, learned / %1$s, naučena) and
`your_notes` (Your notes / Tvoje note, the summary's keys) and, since 2026-11-09, `hear_prompt` (❓ Find the next note /
❓ Nađi sljedeću notu, the line while a phrase waits for the child). `find_note` ("🔎 Find" / "🔎 Nađi") is the game's word: the pill's until 2026-12-03, the tile's since.
Since 2026-12-03 (the grid): `back_to_games` (Back to the games / Natrag na igre, the ⬅️ on a game) and `back_to_game`
(Back to the game / Natrag na igru, the same key on the picker, where it closes the picker), and since 2026-12-04
`back_to_pictures` (Back to the pictures / Natrag na slike, the same key on a page of the scales game's Pick, where it goes back to
the four pictures): names for a screen reader only.
Since 2026-11-28 (Hold): `hold_game` (🎈 Hold / 🎈 Drži), `hold_play` (🎈 Play and hold / 🎈 Sviraj i drži), `hold_steady`
(🍃 Soft and steady / 🍃 Nježno i mirno), `hold_breathe` (😮‍💨 Breathe in / 😮‍💨 Udahni), `hold_balloon` (Balloon for %1$s /
Balon za %1$s, the stage to a screen reader) and `note_flown` (%1$s, balloon flown / %1$s, balon je poletio, a key); Hold
reuses `notes_correct`, the advice lines, `mic_failed`, `summary_stars` and the headlines. The Croatian is Claude's,
for the user to correct.
Since 2026-12-03 (the scales game), all in both languages, the Croatian in the informal singular: `scales_game` (🪜 Scales / 🪜
Ljestvice, the tile), the line (`scale_start` 🪈 Start on %1$s / 🪈 Kreni od %1$s, `scale_next`, `scale_try_again`, `scale_this_one`
👀 This one: %1$s / 👀 Ova: %1$s, `scale_done`), `scale_staff` (Your scale / Tvoja ljestvica, the staff to a screen reader) and
`scale_staff_arpeggio` (Your arpeggio / Tvoj akord, since the final review of 2026-12-03, the Croatian under the user's check), the hero row's
title (`scale_title_major` %1$s major / %1$s-dur, `scale_title_minor`, `scale_title_minor_form` %1$s minor, %2$s / %1$s-mol, %2$s), the
forms (`scale_form_natural`, `_harmonic`, `_melodic`) and the ranges in words (`scale_span_octave`, `_twelfth`, `_two_octaves`), the
picker (the rows `scale_row_major`, `_minor`, `_forms` Minor as / Mol kao, `choose_scales`, Pick's name to a screen reader). Since
2026-12-04 (`2026-12-04-scales-lighter-pick-design.md`): Pick's four pictures and pages (`scales_pick_title` 🎒 What shall we play? / 🎒
Što sviramo?, `scale_kind_scales` 🪜 Scales / 🪜 Ljestvice, `scale_kind_arpeggios` 🔺 Arpeggios / 🔺 Akordi, `scale_kind_chromatic` 🌈
Chromatic / 🌈 Kromatske, `scale_kind_sevenths` 🔻 Sevenths / 🔻 Septakordi, the short pages' labels `scale_row_start_on` Start on / Kreni
od, `scale_row_dominant_in` Dominant, in / Dominantni, u, `scale_row_diminished_on` Diminished, start on / Smanjeni, kreni od, and
`scale_tile_spoken` "%1$s: %2$s", a tile to a screen reader); the new things' titles (`scale_title_chromatic` Chromatic from %1$s /
Kromatska od %1$s, `scale_title_dominant` Seventh in %1$s / Septakord u %1$s-duru, `scale_title_diminished` Seventh from %1$s /
Septakord od %1$s, the note small in Croatian but for a dominant seventh's key, as the bool `scale_note_small_in_title` says); the name
button's (`scale_seventh_dominant` dominant / dominantni, `scale_seventh_diminished` diminished / smanjeni, `scale_name_parts` "%1$s,
%2$s", which joins them to the range and the spoken name to the second line for a screen reader, and `scale_further` Go further / Idi
dalje, its click); and `scale_spoken_arpeggio` (%1$s arpeggio / %1$s, akord, an arpeggio's sticker, a tile and the name button to a
screen reader). Gone that
day with the Play and How far rows: `scales_title` (Which scales? / Koje ljestvice?), `scale_row_play`, `scale_row_span`,
`scale_play_scale` and `scale_play_arpeggio`. `scale_name_parts` and `scale_tile_spoken` have no word of their own, so
`every_scales_string_has_its_own_words_in_every_language` skips them. A key has no word of its own: its label on a sticker and a bead (`scaleKeyLabel`,
a minor in small letters) and its name in a title or a spoken name (`scaleKeyInTitle`: Croatian writes a minor small there too, English
does not, which the bool `scale_minor_small_in_title` says) are its tonic's note name, from `note_names_natural`, `_sharp` and `_flat`
(since the cleanup of 2026-12-03; two arrays of seventeen, `scale_keys` and `scale_keys_titled`, kept in `ScaleKey`'s order by hand,
before). So the keys take the app's one spelling (B♭ E♭ A♭ F♯, Croatian B Es As fis with H and h for B), and nothing on screen is a
figure. A chromatic scale's and a seventh's label is the note on its sticker, capital with its sign (`scaleItemLabel`: G, C♯, B♭, E♭;
Croatian G, Cis, B, Es). `LabelsTest` (`scales_words_are_the_spec_s_in_both_languages`,
`the_name_buttons_words_are_the_specs_in_both_languages`, `picks_pictures_and_pages_are_the_specs_words_in_both_languages`,
`every_scales_string_has_its_own_words_in_every_language`) pins them, `NoteInWordsTest` the note in a line.

**Croatian awaiting the user's check** (Claude's wording; the spec's own Croatian, the tile, the line, the rows and ranges, the
picker's title and the keys, was offered for the user's check as well and stands as the spec has it): "Akord" for an arpeggio (the Play
chips' "🔺 Akord" until 2026-12-04; now "🔺 Akordi" on the tile and page, "Tvoj akord", and "%1$s, akord" to a screen reader: Croatian
school lists say "ljestvice s akordima", so "Akord" stays, with "Arpeđo" as the alternative if the user prefers it);
"Odaberi ljestvice" (Pick's name to a screen reader); "Tvoja ljestvica" (the staff's spoken name); the title forms "D-dur" and "e-mol,
prirodna" (the hero row's name of a scale and, with the form, of a minor one: "e-mol, harmonijska" is the spec's, "prirodna" and
"melodijska" are Claude's). Since 2026-12-04, all Claude's: "Što sviramo?", "Akordi", "Kromatske", "Septakordi", "Kromatska od g",
"Septakord u G-duru", "Septakord od es", "Kreni od", "Dominantni, u", "Smanjeni, kreni od", "dominantni" and "smanjeni" before the range,
"Natrag na slike" and "Idi dalje". Until the user has read them they are the build's.
"Slušaj" is the tuner's own word for Hear, so the Croatian stays one vocabulary. A screen reader heard it twice while a
phrase played, the pill and the line (accepted), until the pills went on 2026-12-03: the tile is not on screen then.

## Where the build differs from the spec

Ruled on 2026-11-07, so the code is right where the two disagree:

- The sideways summary with ten notes asked takes 10 dp gaps and a shrinking headline (above).
- The summary's trophy is at most 90, not 120 dp, and on a shorter stage it shrinks to fit, down to 36 (sizes in sp until
  2026-12-22, in dp since); only
  below that does its column scroll (`fitOrScroll`). The spec had the trophy give way and forbade scrolling on the
  915 dp phone only. The spec's tiles and stars left the summary on 2026-11-10 ("The summary is one message").
- `stopSound()` advances an answered phrase or forgets a heard one, as above; the spec only said "cancel".
- The key's label is the theme's text color on the dark tint, ink on the fill, drawn in two clipped halves where they
  meet (spec: ink).
- The upright headline shrinks to 11 sp, not 18, so that "💪 Keep practicing!" stays whole beside Pick at twice the
  text on a 360 dp phone.

The scales game (2026-12-03; where it differs from its spec the code is right, each ruled that day):

- The staff's head is one staff space at a line gap of 10 dp (10 by 11.8 dp; 16 dp and 16 by 18.9 since 2026-12-08), the clef solid ink, not Hear's shares: the spec left "the
  head as Hear's" to the builder, the first build did that and the heads floated small, and the staff was redrawn at real proportions as
  the user's mockup had it.
- A note the phone did not hear is `second` with a faint dot (the spec: "a faint star"); the round earns no fifth and loses none
  (the user's ruling of 2026-12-03).
- Nothing before the tonic is a miss, but for the tonic's letter in another octave held past the window (the final review of
  2026-12-03: C major over a twelfth starts on C4, and one begun on C5 heard nothing; the spec's "a scale an octave too high is another
  scale"), and an onset outside the flute's range, or more than a whole tone under the round's lowest note, is no note (the spec has
  neither: the second came from the recorded runs). Such an onset ends a stray waiting on its window (the same review: the stray's
  window ran out on the low sound's frames, and a C5 attack then a hum took B4 as unheard and made her real B4 a miss), but not the
  wrong note held on (the residual ruling of the same day: the detector's octave flickering for a few frames inside a held wrong note
  must not cost a second miss and show the note; the wrong note again after a hum with no silence between is one miss, and silence
  still ends it).
- The stray window is 120 ms and the tracker a three-frame median, where the spec had the window "fixed from the recorded runs": the
  runs left it (see "Scales").
- The summary comes 1200 ms after the last note. Pick's hero row is the title alone, the stickers 36 dp and OK the app's 84 dp (the
  drawing's 44 and 54), the chips 32 dp (34). C minor over one octave starts on C4. Sideways, the staff goes over the words below a card
  of 567 dp inside (573 since 2026-12-08). (Since 2026-12-04 the stickers are 46 dp at the tab's minimum: "Pick".)

Pick and the name button (2026-12-04; where the build differs from `2026-12-04-scales-lighter-pick-design.md` and the drawing the user
okayed, the code is right, each Claude's call that day):

- The name button's inside is two lines, each a picture and its words, not the drawing's emoji centered over both lines, and its lines keep
  13 dp from its end and 16.5 from its start, where the bars' foot meets the curve (since 2026-12-08; "Scales", "The hero row").
- On its side a Pick tile's emoji stands over its word as a picture, not before it in one line ("Sideways").
- On its side the dots' room is the card's foot less 16 dp a side, not the whole foot.
- A tile's beads are 20 dp (the drawing's 22) and its "…" the Pick button's plain bead (the drawing's a bare "…"); its staff is the grid's
  `MiniStaff`, lines 7 dp apart (the drawing's 6) and its sharps the music font's; the titles' emoji are the hero row's 32 dp picture.

As built and not ruled, for the user to decide (do not "fix" it without asking):

- No sparkles beside the trophy on a perfect round sideways; the spec drew them upright only, and the user may ask
  for them. The big hop is there sideways too since the fix wave of 2026-11-07.
- The scales game's screen of 2026-12-08 has seven things Claude chose, which the user has not seen on a phone: the tray's word is 16 sp,
  where the notes games' Pick word is 20; a tray taller than two rows keeps the 30 dp corners of its 60 dp face; the fingering after a
  second miss fills the name's row, about one and a half times as large as before, where the design said "as today"; the summary's headline is centered in its row; on a phone on its side Pick stays in the column, its foot
  on the column's foot and growing upward on the question and centered between the ⬅️ and Again on the summary, where the first drawing
  had the tray under the name button; the dots are 12 dp at most, then closer, then smaller, in a row 40 dp tall; and the corner on the
  summary ends in one plain "…" where even 12 dp beads do not hold everything chosen, the one place the choice is not shown whole.

## Known limitations

Recorded so nobody "fixes" them blindly; each was seen and left.

- A placed head's solid ledger line and the next column's dashed stub can overlap by a few dp on the C4 line (about 4 dp
  at 31 dp places on a 360 dp staff). Since 2026-11-09 the stub is cut to the slot's half width, at most 0.42 of a
  column step (the cap this entry once proposed was 0.45), and clipped to the capsule, so it is smaller now; it may
  still touch on a narrow staff.
- A known key's star meets the next key's sparkle, or since 2026-11-28 its 🎈, in the gap between summary keys (both hang
  9 dp over the corner; seen at Gate 1 of Hold and left).
- The burst replays when the picker is closed at an unchanged streak of five.
- The picker's seven 44 dp keys (332 dp) overflow a 360 dp phone's 288 dp stage. That predates this work (the
  2026-10-24 redraw) and is not fixed here.
- The 19 to 22 dp sideways places of the staff need a real hand to judge.
- The scales game, seen and left (2026-12-03): a scale whose lowest note is C4 to E4 stays open to a voice or a hum at C4 or D4, which the low-onset rule
  keeps (it drops an onset only more than a whole tone under the lowest note) and cannot tell from her notes by pitch (a "Try again"
  while talking, one miss, no sticker). A quick note after the one she is on, then a
  breath (under about six hops, 256 ms), is neither credited nor a miss, and a wrong note cut short by a breath earns no miss: the game
  goes on waiting for the note it wants (lenient, by the window's design). The tracker names a note from the nearest
  semitone, so a note about 50 cents from the edge can be read as its neighbor (a G4 about 50 cents flat read as F♯4 in the recorded runs,
  one more false miss at the three-frame median than at five): the child's notes sit at the semitone's edge, where one frame decides the
  name. The chips' 32 dp height awaits the child's phone test.
- The scales game's Pick, seen and left (2026-12-04): on its side the Chromatic and Sevenths pages look sparse on the wide phones, a few
  stickers at the left of a wide card, because one sticker size serves every page (34 dp at 640, 56 at 915).

## Tests

JVM: `PhrasesTest`, `NoteProgressTest`, `NoteStaffColumnsTest`, `NoteStaffSymbolsTest` (the clef's and a head's size),
`LetterDotsTest`, `RoundSummaryFitTest` (the trophy
giving way, the keys' size and rows), and the Hear and progress cases in `NotesViewModelTest` (staircase, last phrase cut, game
switch, playback gate, progress and its saving, the phrase log's id) and, since 2026-12-03, the grid's (`the tab starts on the
grid`, `a tile opens its game with a fresh round`, `a tile logs the game it opens`, `closing goes back to the grid and logs
notes_grid with its via`, `leaving the tab closes the game`, `the grid plays no phrase`, `the grid closes Hold's microphone with
reason grid`, `again and a note switched in the picker keep the game open`, `not now on Hold's card goes to the grid`, `a game opened from the grid never starts on the note just left` with its Hear, recording and sound-and-book companions, `a tile logs the game before the phrase it draws`; and
`NotesRoundTest`'s `a round is opened with the openness it is told, and never takes it from the round it replaces`; there is no
test that `notes_game` is untouched, as `SettingsStore` has no method for it). Instrumented: `NotesScreenTest` (the grid: a tile
a game, two on top and one under, a tap opening the game, no pills and a ⬅️ in the game, the ⬅️ and the phone's Back going to
the grid and Back closing the picker first, the ⬅️ in one place on the question, the picker and the summary and named for what
it does in both languages, the tiles' words at twice the text at 360 and 411 dp wide in both languages, a short tab
scrolling the grid and squeezing no tile, the card 75 dp taller while asking and as tall as the summary's at the minimum, the
grid never showing Hold's card or opening its microphone, Hold's microphone closing as the grid replaces it, a double tap on the ⬅️ or on Not now opening no tile (and the same tap opening the tile there once the double tap's time has passed), a press begun inside the wait showing no press and opening nothing when let go after it, and, on a device,
the pictures by day and by night; the speaker bubble, when a phrase is asked for, the feedback line's order, the place let go when
the question goes or the staff locks, a canceled touch answering nothing, picker keys and their name in both themes,
summary keys and its fit at 713, 629 and 602 dp, the hero row's words at twice the text in both languages at 411 and
360 dp wide, the burst, Hear's slots, the lighting of the note sounding and the prompt, and Find's bare staff). The
slot, miss, outline, stub, halo, lighting, finger-and-❓ and Find tests read the staff's pixels by its own formula
(`StaffPixels`), in the light theme except the night-outline test and the found note's night twin, which are dark:
`the_note_to_find_has_a_slot_and_later_notes_fainter_ones`,
`a_miss_takes_the_question_marks_off_the_slots_and_keeps_the_capsules`,
`the_slot_of_the_note_to_find_has_a_bright_outline_at_night`, `the_far_places_stub_stays_inside_the_slot` (it looks at
the stub's start, where a dashed line always has a dash, since the other end can fall in a gap),
`the_note_sounding_lights_up`, `the_playback_after_the_last_note_lights_the_found_note`,
`the_halo_stops_at_the_next_capsule`, `the_halo_is_a_whole_pitch_where_there_is_room`,
`the_question_mark_gives_way_to_the_finger`, `a_found_note_is_its_letters_color_with_an_ink_edge` and its
`_at_night` twin (the music font's head, 2026-11-24) and `find_draws_its_slot_until_its_note_is_found` (it was `find_draws_no_slot_no_question_mark_and_no_halo` until Find got its slot on 2026-11-10). The prompt tests read
the text, not the pixels. Also instrumented: `NotesSidewaysTest` (the grid in one row at three phones, not scrolling at 360 tall, a double tap on the ⬅️ opening no tile, a turn inside the wait neither lifting it nor starting it again, its tile widths worked
out from the count of games, its pictures growing with the tile to one and a half, the tiles' words whole; the ⬅️ at the
head of the column on every screen and Hold's, the column at 360 and 411 tall, the places 28 dp and 7 apart, the phone's Back as
upright, the microphone card without a ⬅️, the keys in the card, a turn not asking for the phrase again, the Hear prompt whole in
the panel), `TabletFitTest` (`the_notes_grid_fits`, `the_notes_question_fits`, `the_picker_fits` and `the_round_summary_fits`: the grid
and the three screens, each at every tablet size, both text scales, both languages), `LabelsTest` (the games' words in both languages) and `SharedPreferencesSettingsStoreTest` (the book, read
leniently). Hold (2026-11-28): `FadeTest` (the shared fade), `HoldGameTest` (one stretch, a full bar every time and the round,
pushed, out of air, unclear sound: every rule from hand-made frames), `HoldPathTest` (the real detector over synthetic
flute: four beats with breath noise fly, the tick's click neither ends nor pushes a note, three beats of four drop, a
fade says out of air and a cut note in a lively room does not, a swell is pushed and a steady note never, a voice grows
nothing), `HoldGeometryTest`, `RoundSummaryFitTest`'s headline by share, the Hold cases of `NotesViewModelTest` (the
permission, the microphone only with the permission and the balloon on screen, the tick and its
stop, the saving, the log, the recording and its seed), `NotesScreenTest` (the line, the hero row, the card
without the microphone, the balloon inside its card at 602 dp, what the stage draws and its motion, the summary and the
key's 🎈, the beads' letters, hidden from a screen reader, and their room inside Pick's rounded ends at twice the text
since 2026-12-01; the fingering's light, the row's pale place, a flown balloon's letter, the balloon's size and the
outline at night need a device),
`NotesSidewaysTest` (the column for all three games, the places' sizes, Hold's card, balloon,
chart and line, nothing scrolling at 360 tall), and `FileSessionRecorderTest` / `HoldReplayTest` (testDebug: a kept round,
twenty of each kind, a round replaying to the same balloons, every pulled `-hold` round). A test of a fit compares `getUnclippedBoundsInRoot()` with the room: `assertIsDisplayed` does not prove
one (`../DESIGN.md`, "Tests").

The scales game (2026-12-03; Pick, the name button and the new kinds since 2026-12-04). JVM: `ScaleGameTest` (every rule from hand-made
frames: the right note and the semitone blown high,
the window running out only on a frame the tracker shows, a stray that moves on to the wanted note, the first and second miss, the
shown note, the note the phone did not hear, warming up, the voice and the low-onset rule, the order of the checks, the end),
`ScalePathTest` (the real detector over a synthetic flute, G major from G4: tongued, slurred, through a breath's dip, 40 cents sharp,
D and F major 40 flat, a voice before the tonic; and the eight new things, thirty-two rounds, each tongued and slurred in tune, and
slurred and quick at 45 cents flat and sharp, every note a first try), `ScaleItemTest` (the forty-two things in Pick's order, their
stored names, each thing's note, ranges and round), `ScaleChoiceTest` (the turns' order, the keys' names stored, the last thing staying
on over the four pages, a page left empty, each thing's range and its steps, `again`, a choice read back leniently), `ScaleProgressTest`
(the sticker's fifths, a scale's and an arpeggio's apart), `ScaleStaffGeometryTest` (the places, the gap at 16 dp and never smaller than before on any card, the slot's width from the gap, the
columns in sight at 320 and 371 dp for every key signature and the two promises, the row's two clips, containment from the drawn
positions, the slide and the slot, the dots' five stages and their edges, never smaller than the rule of 2026-12-04 at any count and
room, their rise, a dominant seventh's last dot a step up, and a chromatic scale's signs), `ScalePickTrayGeometryTest` (the tray's rows
as a plain function: a kind and its things, a kind that fits a row starting the next whole, a kind going on, no emoji ending a row, the
step to 16 dp and the growth, beads of 16 dp in two rows; the corner's row for each kind, the largest beads that fit (forty-two things at 16 dp
on the question at 411 dp tall and 12 at 360), the "…" only where a thing is left out, which is the 360 dp tall summary, and where it
stands, the face's 84 dp least and the 64 dp it spends besides its rows, the air over and under it on the question and where centered, the
beads' room in the row, the corner's rows' room (the column less 9 dp either side, the column being whole dp), and the ring's two widths
as a share of the bead), `ScalesPickerGeometryTest` (each page's
grid and least height, the four pictures', a tile's beads, the chips' gap under the stickers worked out at every density from one to
four pixels a dp), `ScalesSidewaysGeometryTest` (beside at 915 and 800, over at 640, four columns for the staff beside the words; the dots'
strip, 16 dp clear of the card's inside, and the 15.6 dp the tallest rounds have at 640 x 360; the picker's stickers 56, 51 and 34 dp;
the row of four tiles, their beads and their pictures' scale), `SidewaysGeometryTest`'s frame of the sideways Pick buttons
(`PICK_*`), `KeySignaturePlacesTest`
and `StaffGeometryKeySignsTest` (the placement the flute shares), the scales cases of `NotesViewModelTest` (the name button too: it
saves, starts the same thing afresh in the same form, logs, and opens the microphone again), `NotesScreenListeningTest`
(one microphone however the screen's effects and the view model open it) and `NoteInWordsTest`. Instrumented, JVM and device:
`NotesScreenTest`'s `scales_*` cases (the line and its words and its arrival, the staff and its heads, slot, slide and shake, the notes in
sight under four signs on a 360 dp phone and the first column's sign and a gone-off column's ledger line and pill left out of the clips,
the dots and a 49-note round's inside 360 dp, the hero row, the name's row the whole width and the fingering taking it, the tray (every
chosen thing in Pick's order after its kind's emoji and no "…", the ring on the thing being played, yellow, and on the right one of three G's (the ring's place, `ScalePickCell`), a tap opening Pick, one button
named "Choose scales", whole at 360 dp in Croatian at twice the text, its word's size at normal and at twice the text, its rows in the
middle of its face, all forty-two growing the tray and the least height, the card keeping its 304 dp at 602 dp with one row and with two, the summary's headline and
tray, the picker as it was, the beads' labels, solid only once learned, fitting and clear of the tray's corners), the name button's bars, emoji and its air over the bars, two lines (every line of `nameButtonLines`, in `ScalesTestStates.kt`, whole at 360 dp and a dp clear of the outline's inner edge at its letters' top and foot, `roundEndInset`; on its side 2 dp at the box's middle, as its KDoc says), tap and spoken name (its words hidden), the card
without the microphone, the staff on screen only as the question, the summary, the stickers, Pick's four pictures with their beads and spoken names, each page,
no chip's tap area meeting a sticker's at 360 and 411 dp (Compose's own areas, `tapArea`), the way back from a page and from the four pictures, the double-tap wait on both levels, the ⬅️'s name on a page, the microphone closed
under both, every word whole at twice the text at 360 and 411 dp in both languages, and on a device the pictures by day and by night),
`NotesSidewaysTest`'s `scales_*` cases (the ⬅️ heading the column, nothing scrolling at 360 tall, the staff beside or over the words,
the words whole at twice the text on the three phones and the cutout's 595 dp one, the name button going further, a chromatic round's
dots in the foot, the summary, the corner (everything chosen on every phone on the question at 16 and 12 dp, standing on the column's foot at least 8 dp under the ⬅️; as
small as before, 84 dp, with little chosen; on the summary centered between the ⬅️ and Again with the ⬅️ and Again unmoved, whole for three,
thirteen and all forty-two at 915 x 411 and ending in one plain "…" for all forty-two at 640 x 360; the ring, also the right one of three G's, a tap, one button, its word
and rows at larger text in both languages; on a device its backpack whole and level with its word as the notes games' button has it, and its beads solid only for what is learned), the card on its side as it was, a turn keeping the picker, the summary and the microphone as they were and saying the
line again), `ScalesPickSidewaysTest` (since 2026-12-04, Pick on its side: the four pictures in one row, each page and its fit, the
scales' page's centered line, no chip's tap area meeting a sticker's, the way back, the double-tap wait, the ⬅️'s name, a tile's beads, staff and spoken name, every level whole
at twice the text in both languages, and that Pick always opens on the four pictures; it shares its host and steps with
`NotesSidewaysTest`'s scales cases through `ScalesOnItsSide`), `TabletFitTest` (`the_scales_question_fits`, `the_scales_picker_fits`,
`the_scales_picker_page_fits`, `the_scales_picker_sevenths_page_fits`, `the_scales_summary_fits`, and since 2026-12-08
`the_scales_question_with_everything_chosen_fits` and `the_scales_summary_with_everything_chosen_fits`), `LabelsTest`
(`scales_words_are_the_spec_s_in_both_languages`, `the_name_buttons_words_are_the_specs_in_both_languages`,
`picks_pictures_and_pages_are_the_specs_words_in_both_languages`, `every_scales_string_has_its_own_words_in_every_language`),
`SharedPreferencesSettingsStoreTest` (the four kinds' choices, ranges and progress under their own keys, a page stored empty, a file of
the build of 2026-12-03 read leniently and `scale_play` and `scale_span` never written) and `FluteScreenTest` (the key signature
unchanged to the pixel). An emulator pass of the notes classes runs `ScalesPickSidewaysTest` too, beside `NotesScreenTest`,
`NotesSidewaysTest` and `TabletFitTest`. Debug (testDebug): `FileSessionRecorderTest`, `ScaleReplayTest` (a kept round replays to the
same notes) and `StrayWindowSweepTest` (the sweep's counting). `ScalesGatePictures` is a picture tool, not a check: it writes the
screens' pictures (Pick's levels, the name button, the long rounds, the tray with seven, thirteen and all forty-two things chosen and the corner
on its side too) to
`build/reports/scales-gate/` only with `-Pgate=1` (the task is never up to date then).
