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
  back with no rule of its own), `domain/perform` (`Pulse`, Play's steps), `domain/edit` (`ScoreWriter`, every key's
  rule: growth at the writing pace, the rejoin window, the cap, breath, the join, the sign, erase, the step chosen on
  the staff; which key drops a waiting join or sign is its rule too, it says what it dropped, `ScoreWriter.Dropped`, and
  the view model only shows and logs that; `HoldLength`), `data/musicxml` (the file) and `data/books` (the six book
  files and the one-time conversion). It replaced `Tune`, `TuneWriter`, `Bars` and `Joins`, which kept a press list.
- `domain/flute/`: the flute's own rules, pure Kotlin with no clock and no coroutine. `FluteNotes` (the flute's 37 notes,
  C4 to C7 since 2026-11-18, and the note a letter key writes in the chosen octave, `inOctave`), `HeardAsOne` (a tie or a
  slur to the same letter in another octave, heard as one note by Listen to me), `TuneCheck` and `ListenRun` ("Your
  turn"; what the screen shows of one is `Listening`, in `Listening.kt`), `Songbook` and `BookStore`.
- `domain/listen/`: what the microphone's frames become (`NoteOnsetTracker`, `HearingTracker`,
  `ListenRules`), shared with the tuner (`../tuner/CLAUDE.md`).
- `FluteViewModel`: gives the rules the clock, the sound, the microphone, the storage and the log.
  `FluteUiState` has one part per way the tab can be: `held`, `playing`, `listening`.
- `FluteContent(state, metronome, actions)` builds the tune, the keys and the Play row once, and
  `FluteSideways.kt` only says where they stand. `TuneStaff` draws from `StaffGeometry` (plain dp; where a
  step's heads, pills and bar lines stand is `StaffGeometry.layout`, the one place that knows a sign's room). Since
  2026-11-24 every symbol on it (clef, heads, flag, dot, rests, ♯ ♭ ♮, the breath comma) is the music font's
  (`ui/common/MusicSymbols`, the Fingers tab's too; spec `2026-11-24-flute-staff-music-symbols-design.md`): ink as a book
  prints it, the letter's colour only in the heads (the user's pick A2), each at a share of the em in `StaffGeometry`
  (`HEAD_SHARE` and the rest) that keeps today's room, so the animal, slurs, rings, knob and book keep their numbers;
  the ♯♭ key keeps `ui/common/StaffSigns.kt`'s drawn signs. `FluteKeys` builds its keys from `ui/common/KeyLook.kt`'s `ChunkyKey` (shared with the
  Fingers tab since 2026-11-17); the ♯♭ key is that file's `SharpFlatKey`, drawn with `StaffSigns.kt`'s signs
  (`SharpFlatPicture`; the staff's own were these until 2026-11-24), and the ⌒ key its `TapKey`. Which black note a letter writes is `NoteSpelling.blackOf`, in
  the chosen octave (`FluteNotes.inOctave`).
- `audio/flute/`: the tone (`SustainedToneSynth`, `AudioTrackFluteTonePlayer`).

## Rules

- Every write to the tune goes through `FluteViewModel.save()`: it stores the open book and clears
  the marks of the last "Your turn". The one other store is a new beat from the metronome (`onBeat`, since
  2026-11-26): the bars are written again and the book stored, while the line, the marks and the chosen step stay.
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
  `heldMs`). A written length is a `Duration` (since 2026-11-26; MusicXML's duration at four divisions to the quarter,
  a sixteenth one; sixteenths since 2026-11-25), never a bare number (`domain/score/CLAUDE.md`). The time between
  presses is never recorded. No record button, clear-all or length control (root CLAUDE.md, "Turned down").
- "Your turn" is opt-in and score-free, no number, marks not saved. The child decides when each
  note starts; the metronome decides how long it lasts: a note counts once it has sounded its
  written length less three quarters of a beat (`ListenRun.LENGTH_SLACK`, the user's pick of
  2026-11-13) and at most 3 s (`MAX_NEED_MS`), both changed only from recorded sessions (sweeps of
  `lengthSlack`, `maxNeedMs`). One let go too early gets ⏳ and the run moves on (since 2026-11-14,
  `ListenRun.Rules.shortMovesOn`; it was played again before): the animal stands where it got to for the
  rest of its written time, and the note that cut it is judged for the next step. Only a gap cuts a note: its own
  letter started again with no gap is the note going on (`ListenRun.Rules.restartCuts`: a child's
  breath dips like a tongued stop). The animal walks a note only while the child plays it and never hops twice in one
  place; it moves in silence only on from a note that was long enough or let go too early (⏳, where it stands
  still), through the rest of that note's
  written time and any rests after it (ringed and walked as in Play, `Walk.Phase.REST`,
  `ListenRun.Rules.walkRests`), to the head of the next note, where it waits; a note started during
  a rest counts at once. `ListenRun`'s own rules are
  one value (`ListenRun.Rules`: a session records it, a replay moves it): add a rule there, as a constructor parameter
  and a line in its table. What a run runs under (the tune, the pulse, both sets of rules, the room's floor) is
  `ListenRun.Setup`: the view model gives the same value to the run and to the recorder, so a session writes down what ran.
  `DESIGN.md`, "Each note held for its length". A miss never shows
  silence: the heard note, or the listening dots, stands under the step waited on.
- The room under the stage while it listens adds nothing while things go right: "Play B4" until the
  first note is judged, then silence; after a wrong note the wanted note's fingering over "Check
  your fingers" until the right one (the user's pick of 2026-11-10). Not the fingering under every
  note, and no fingering on a phone on its side: `DESIGN.md`, "The room under the stage". The line stays in the
  middle of the room, under the fingering: on 2026-11-18 it moved to the top of the room and the user put it back
  the same day ("reset to previous position"), the one place that keeps out of the other tabs' words-first order.
- The line says why, in a few words with an emoji, and a guess says "maybe" (the user's ask of
  2026-11-13): "⏳ Too short, hold longer" (⏳, the note's own mark; "Hold it until the ⭐" until the run moved
  on, the user's wording of 2026-11-15) for a note let go too early, "Maybe out
  of air?" for one that faded (`ListenRun.FADE_RATIO`). Only what the phone detects; a guess stated as
  fact is a bug. Since 2026-11-14 a note off its pitch has the tuner's own words, "A little lower" or
  "A little higher", while it sounds and after it is marked, until the next note is judged; never the
  fingering (the fingers were right). "Maybe too high? Gentler air" is gone.
- The room is not judged: a clear pitch under `NoteOnsetTracker.MIN_LEVEL` (0.45) is not a note
  (`FrameDecision.FAINT`) and can earn no mark; the child sees the dots and, after a second of it,
  "Come closer". Change the number only from recorded sessions (a sweep of `minLevel`), never by
  feel: `DESIGN.md`, "The room is not judged".
- The engine's frames are buffered, never conflated: `NoteOnsetTracker` counts frames.
- A turn of the phone stops nothing (`../CLAUDE.md`, "Rules"). `FluteKey` and `RestKey` release in a
  `finally`, so a key held through a turn ends its note. `staffPlace` is created in `TuneAndKeys` (`FluteContent`'s tab itself, beside its three panels), above its writing and
  running branch, so the staff keeps its scroll through a turn, Play and Stop.
- Text and emoji on the staff are sized in dp, so they stay in the staff at any text size.
- The running staff keeps the note before the lit one at its left (`StaffLine.anchor`) and scrolls on only
  as far as the walking animal needs to stay in view (`StaffGeometry.followScroll`).
- Feedback, not stars (the user, 2026-11-14: "it's about giving right feedback how far it's from
  correct tone and cadence"; spec `docs/superpowers/specs/2026-11-14-flute-your-turn-feedback-design.md`,
  `DESIGN.md`, "Feedback, not stars"). The right fingering played off gets a remark and the run moves on;
  a wrong fingering still waits. A note up to 75 cents above the written one is the written note blown
  high (`TuneCheck.HIGH_CENTS`, rule `highCents`); under it the semitone's 50 hold, so an F sharp
  fingered for G stays wrong. Off pitch is beyond 25 cents (`ListenRun.TUNE_CENTS`, rule `tuneCents`):
  an arrow beside the note's live bubble, which shows the written letter, and its mark is ⬇️ or ⬆️ in
  the star's place, the arrow at the moment it is long enough. Marks: ⭐, faint ⭐ (after a wrong note,
  or a repeat the phone could not hear), ⬇️, ⬆️, ⏳, ✋ (held too long, since 2026-11-16); a sign says more
  than the faint star, and a length sign more than an arrow. Change the numbers only from recorded
  sessions (sweeps of `tuneCents`, `highCents`). This overturned exact semitones (2026-11-13) and "a note
  cut short is played again" (2026-11-11).
- One set of rules, `ListenRun.Rules()` at its defaults, and no choice to make (the user, 2026-11-17, after a parent
  could not tell the levels apart: "remove exam / practice, keep just rules from practice and remove exam logic
  completely"; spec `docs/superpowers/specs/2026-11-17-flute-calmer-design.md`). Practice and Exam stood in the
  listening room from 2026-11-16 (`DESIGN.md`, "Practice and Exam", now history); do not bring a level, a badge or
  a view that explains one back. A note whose sound runs more than `longSlack` (1.5) half beats past its written
  length gets ✋ and "✋ Too long, let go sooner" at that moment, but never the tune's last note; a mark that changes
  after it was given is `ListenRun.Step.changed` / `ListenFrame.changed`. Change the numbers only from recorded
  sessions (sweeps of `tuneCents`, `lengthSlack`, `longSlack`). A session of 2026-11-16 names its level and
  `wholeNote`; the replay reads both and ignores them.
- Legato (the user, 2026-11-16: "legato is next thing child has learned and has notes with it"; spec
  `docs/superpowers/specs/2026-11-16-flute-legato-design.md`, `DESIGN.md`, "Legato"): the ⌒ key, left of 💤, joins the
  next note pressed to the last one (`Sounding.slurred`, a slur or a tie in the file), one tap per pair; a tap while a
  key is held joins the held note and must not end it. A second tap, 💤, 😮‍💨, 🧽 (it cancels and erases nothing), Play,
  Listen to me, the book, the speed panel and leaving the tab cancel a waiting join; it is never saved. Faded with
  nothing to join from. A join to the same note is a tie: one sound in Play, one note to Listen to me, as is a slur to
  the same letter in another octave (`HeardAsOne`), and since 2026-11-25 one note on the staff (the user: "follow
  book approach for every note"): written as the one note a book writes for its whole length, split only at a bar line
  or by the beat, with one name, read out once. Since 2026-11-26 a tie is one step, one line item (`Line.order`): a tie
  press makes the note longer, 🧽 with nothing chosen erases it whole, Your turn judges it as one note, and a book's
  cover shows it once (the user at the gate of 2026-11-26: "Once"). Slurs to another note or octave are never merged;
  rests side by side are one silence with one 💤. Play has no gap before a joined note and glides into it.
  A note joined to another letter that starts after a gap or a stop at least `ListenRun.SLUR_STOP_DROP`
  deep gets ✂️ (`StepMark.TONGUED`) and "✂️ Join them, no tongue"; never after a wrong note; notes not joined are not
  checked for tonguing. The depth is measured under the quieter side of the stop (a softer joined note must not make a
  breath's dip a tongue's). An octave slur broken by a gap after its first note's own length: that note's own mark and
  ✂️ on the other, never ⏳ on both. Marks in order: ⏳/✋, ✂️, ⬇️/⬆️, faint ⭐, ⭐. Change the depth only from recorded sessions
  (sweeps of `slurStopDrop`; `slurCheck` turns it off).
- Sharps and flats (the user, 2026-11-16, the notes; 2026-11-17, the key: "reduce notes to fundemental and add #
  button that allow to create all notes we have now"; spec `docs/superpowers/specs/2026-11-17-flute-calmer-design.md`,
  `DESIGN.md`, "Sharps and flats"): every semitone of the flute's range (`FluteNotes`: C4 to C7, 37, since 2026-11-18;
  C4 to C6 before); the notes game keeps `StaffNotes`, the white notes, on purpose. The ♯♭ key stands first in the
  tools' row, under C. A tap on it makes the next letter key write its black note in the app's one spelling
  (`NoteSpelling.blackOf`: C♯ E♭ F♯ G♯ B♭), in the chosen octave, one tap per note, as ⌒: while it waits the keys show
  those names (cis¹, C♯4), D and A are faded and write nothing, and the key is down in its ring. A letter spends it; 💤
  and 😮‍💨 leave it; a second tap, 🧽 (with a waiting join, both, erasing nothing), Play, Listen to me, the book, the
  speed panel and leaving the tab drop it; an octave pill leaves it; never saved. A key always reports its letter, and
  its gesture is keyed on that alone: the name changes under the finger when a press spends the sign and when a pill
  is tapped, and a finger already on D when ♯♭ is tapped holds its note on (`Held.key`; the writer goes on with a
  bounce by the key, signed or not). Do not key a key's gesture on its name, its note or its faded state. The
  scrolling piano rows of 2026-11-16 and the three octave rows are gone (`DESIGN.md`, "Sharps and flats", "Octaves").
  The staff: a black note on its letter's place with its ♯ or ♭, and a ♮ on a
  white note whose place carried a ♯ or ♭ earlier in the bar (`Engraver`); a signed step is `ACCIDENTAL_ROOM` (10 dp)
  wider. Listen to me keeps exact semitones; a semitone slurred on a flute off its pitch is a step, read from the
  note heard sounding (`NoteOnsetTracker.Rules.stepFromSounding`); F fingered for F♯ on a flute 60 cents sharp reads
  as F♯ played low, ⬆️ (pitch alone cannot tell them apart): a known limit, pinned in `ListenRunTest` and left.
- Octaves (the user, 2026-11-18: "support all octave covered by fingers", and after two tests with a child and an
  adult "go with b approach (with numbers 1, 2, 3, 4) and show d1, d2, d3, d4 depending which octave is selected";
  spec `docs/superpowers/specs/2026-11-18-flute-every-octave-design.md`, Revision 3; `DESIGN.md`, "Octaves"): the
  flute writes c¹ to c⁴. The keys, top to bottom: four octave pills, each naming its notes, c¹–h¹ c²–h² c³–h³ c⁴
  (the user, the same night: "replace 1, 2, 3, 4 labels with c1-h1, c2-h2, c3-h3, and c4"; C4–B4 to C7 in English; a
  screen reader hears "Octave 1"), 40 dp tall with the name at 22 (the user, 2026-11-19: "very hard to read", the
  room taken from the staff's box), the chosen one yellow and down; seven letter keys named for the note they write in that octave (c¹, d³;
  `FluteNotes.inOctave`, which `FluteKeys` asks for each letter); the tools in columns 1 2, 4 5 and 7 (♯♭ ⌒, 💤 😮‍💨, 🧽). A key
  writes exactly the note on it, and only a pill changes the octave (`ScoreWriter.chooseOctave`): it starts at 1, stays
  through Play, Listen to me and the books, and is not stored; the chosen pill again does nothing at all. In octave 4
  the keys read c⁴ to h⁴ and only c⁴ is live: the flute's range ends there. A pill acts as the finger goes down; tapped
  while a key is held it leaves that note sounding (a key is its letter), ends the rejoin window as ♯♭ does, and drops
  no waiting ♯♭ or ⌒. Play lights a letter key only while the pills show the playing note's octave
  (`FluteUiState.litLetter`). Do not hide the octave figure, work the octave out for the child (the "nearest note" and
  the ⬇ ⬆ of the first build), or split the notes over rows that move (the high-notes key of the second): both were
  tested and failed. The staff: every released number in `StaffGeometry` stands; a tune above c³ needs room over the
  box (`roomOver`, 9 dp a step, 63 at c⁴) and is drawn that much lower (`TuneStaff`'s `atStaff`). Upright, while the
  child writes, the box is the released 257 dp and what the tab's height has over its least (618), up to 63
  (`FluteScreen`: 292 on an A55, 320 from 681 dp); it never changes, so the keys never move, and a tune is drawn at
  full size unless its highest note needs more room than the box has (`restingScale`). While the tune runs it has only
  the room its highest note needs and is no taller than before (`runningScale`), so a tune up to c³ runs exactly as
  before, upright; where the running staff is drawn smaller the animal walks higher (`animalY`, the user's "b,
  higher"), never over more than 4 dp of the top note's head. On its side the card's height sets the scale
  (`SidewaysGeometry.restingStaffScale`), and the keys' column has the pills and two rows of keys.
- Changing a note (the user, 2026-11-24: "tap on note, mark note as selected and change with note user tap, to unselect
  tap again and selection is gone, if note is selected and sponge is tapped remove selected note"; spec
  `docs/superpowers/specs/2026-11-24-flute-edit-a-note-design.md`, `DESIGN.md`, "Changing a note"): a tap on a step of
  the writing staff chooses it (`ScoreWriter.select`), lit with Play's yellow ring; the next key writes in its place, the
  length from the hold as always, and lets the choice go when it is let go (the user, the same day: "if user tap on
  notes it should also deselect currently selected note"), 😮‍💨 at once; the same tap lets it go, a tap on another moves it,
  and a tap on the stage beside the notes lets it go (the user: "when user tap on white section with metronom and notes,
  but does not select any note it should deselct currently selected note"; `onStageTapped`, the stage of the writing
  tab only). A tapped note sounds for its written length at the knob's speed, a rest is silence (the user: "when user tap
  on note it should play that note also"); a note key takes the voice from it, and the rest key, 😮‍💨, 🧽, Play, Listen
  to me (whose microphone must not hear it) and leaving the stage silence it first (`hushTap`); a tap while a key is held
  sounds nothing; 🧽 removes it
  once ("Erase the chosen note"), never repeating on into the end. Play, Listen to me, the book, the speed panel and
  leaving the tab let it go, through `FluteViewModel.dropWaiting`, the one change on the listening path; never saved;
  nothing while a key is held or the tune runs: a key held on the chosen step keeps the choice until it is let go (a tap
  on a step or on the stage does nothing), and ⌒ is faded and does nothing then, the next note being written at the end
  (`ScoreWriter.unselect`, `canJoin`). A tied note acts as one (since 2026-11-25, the user: "acts as one note"; one step
  since 2026-11-26): a tap anywhere on it chooses it, a key, 💤 or 😮‍💨 replaces all of it, 🧽 erases all of it, and a tap
  sounds its whole length. A breath is chosen like a note (a yellow disc behind its face). A note
  joined to a step removed or turned into a rest or a breath loses its join; two breaths never stand side by side;
  choosing another step drops a waiting ⌒ (its note changed); 💤 pressed again later does not go on with the rest it
  wrote in the middle. While a
  step is chosen, and after it is let go or erased until the next key writes at the end, the staff does not follow on
  by itself (the user: "keep where it is until the next key writes at the end"). No adding a step in the middle (the user:
  "not in this feature"), and no new key, word or mode for it.
- A finished run played at another animal's speed than the knob's says so in one line, "🐢 Slower
  than the 🐇", the child's animal first (`Pace`, rules `paceMinPairs` 6 and `paceOff` 15%); its
  screen stays as the run ended, the microphone closed, until Stop. No other summary.
- **A key signature and a pickup** (since stage 2, the user's word at its first gate, 2026-11-26): the signs stand
  after the clef, each a note's sign's size and room (`StaffGeometry.KEY_SIGN_ROOM`, 10 dp; `keySigns` places them as a
  book does), and the time figures and the notes move right by that room; the speed knob, the book, the names row
  and the marks row stay where they were. A tune with no key signature is drawn to the pixel as before. A pickup is a
  short first bar, its bar line where it ends; Play and Your turn count their clicks from the bar (`Score.startAt`).
  A screen reader hears the key first, "Key signature: 2 sharps" (`flute_key_sharps` / `flute_key_flats`).
- **A tune from a file waits on the shelf** (since stage 2; `SONGBOOK.md`, "A tune that waits"): one line over the
  books, a tap on a book places it over what the book held, and Back, the tab left or a language switch let it go.
  Nothing from a file is ever shown as words or logged. Nothing starts under the shelf: the phone's yes to the
  microphone can come after a slow file was read, and `startListening` does nothing while one waits (2026-11-27).
- Log event names under `FA.Flute` are stable. They are listed in `FluteViewModel`'s comment (the book files' three,
  `flute.books_converted`, `flute.book_unreadable` and `flute.book_save_failed`, in `FileBookStore`; a file's
  `flute.file_open` and `flute.file_refused` in `data/musicxml/FileOpener`), and with what each means in `DESIGN.md`
  ("Log events").

## Read first (`DESIGN.md`)

| Before changing | Read |
|---|---|
| The score, the line, lengths, bars and ties | the spec `2026-11-26-musicxml-score-model-design.md`, then the first paragraph (read its names as the note at its top says) |
| The staff's drawing, the names row, its sizes | the second paragraph ("The stage") |
| Key presses, the rejoin window, the rest key, Play | the same paragraph, from "`FluteViewModel` (Activity-scoped" |
| The keys; the speed knob and its panel | "The keys", "The speed knob and its panel" |
| Sharps and flats: the ♯♭ key, the signs on the staff | "Sharps and flats" |
| The octave pills, the letter keys, the range to c⁴, the staff's box and room, the running animal's line | "Octaves" |
| Your turn: the listening rules, the length rule and the walk, the loudness floor, the heard-note bubble, the advice, the room under the stage | "Your turn" |
| The ⌒ key, slurs and ties on the staff and in Play, ✂️ | "Legato" |
| The running staff, the walking animal, the marks row | "While the tune runs" |
| A phone on its side; a tablet | "Sideways", "Tablets" |
| Choosing a step on the staff, changing or removing it | "Changing a note" |
| Books and the shelf; a tune from a file waiting on it | `SONGBOOK.md` |
| The key signature and the pickup on the staff | "Key signatures and pickups" |

## Sessions (debug builds only)

A debug build records every "Your turn" run on the phone: the audio, a per-frame table and the
run's log lines. How to pull, replay, sweep and pin one is in the `sessions` skill
(`.claude/skills/sessions/SKILL.md`). The audio is a child's playing: it leaves the phone only over
the cable and never goes into git (the repository is public).

## Tests

- Rules, on the JVM with no dispatcher: `ScoreWriterTest` and `HoldLengthTest` (`domain/edit`), `EngraverTest`,
  `BookRulesTest`, `EngraverReplaceTest` and `StaffLineTest` (`domain/engrave`), `LineTest`, `PitchTest` and
  `DurationTest` (`domain/score`), `PlaybackTest` (`domain/perform`), `ListenRunTest`, `HeardAsOneTest`,
  `TuneCheckTest`, `SongbookTest`, `FluteNotesTest`, `StaffGeometryTest`, and `NoteSpellingTest` in `domain/tuner`;
  the file and the books: `MusicXmlTest` (the schema, a golden file, random scores read back) and `LegacyBooksTest`;
  since stage 2 `KeySignatureTest`, `RepeatsTest`, `MusicXmlFileTest` (the spec's table, fixture by fixture, and the
  limits), `OpenedFileTest`, `TuneInboxTest` and `LibraryTunesTest` (the website's tunes open here).
- `ListenPathTest`: synthetic flute sound through the real detector and `ListenRun` (the emulator
  has no microphone). `SixteenthsHearingTest` (since 2026-11-25): how well sixteenths are heard at each animal's speed,
  a table in `build/reports/sixteenths-hearing.txt` and the cases heard in full pinned.
- `FluteViewModelTest`: the wiring, the saving and the log lines.
- On the emulator: `FluteScreenTest`, `FluteSidewaysTest`, `FluteTabletTest`, and for the files
  `MusicXmlOnDeviceTest` (the same bytes on a phone), `FileBookStoreTest` (the books and the conversion),
  `MusicXmlFileOnDeviceTest`, `FileOpenerTest` and `OpenWithTest` (which files Android offers the app).
