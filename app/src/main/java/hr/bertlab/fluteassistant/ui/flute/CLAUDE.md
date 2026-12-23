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
- "Your turn" runs on the beat (since 2026-11-27; the child's teacher through the user: "tempo shouold be driver on
  listen to me feature on flute tab"; spec `2026-11-27-flute-listen-on-the-beat-design.md`, `DESIGN.md`, "Your turn on
  the beat"). Opt-in and score-free, no number, marks not saved. A bar's count-in (`Timetable.countIn`; with a pickup,
  a bar and then up to it), then the tune at the knob's speed, at Play's times (`Timetable`), never waiting for the
  child (at a fermata the tick waits through its hold, as Play does: below); rests are walked and not judged. It ends after the last note's sound, by itself after `silentBars` bars of nothing (a written
  rest is not the child's silence and never counts: the final review of 2026-11-27, where a rest of two bars ended the
  run), or at Stop, Back, the speed panel, a book, a file or the tab left. One `BeatRun.Setup` goes to the run and to
  the recorder. The run that waited at each note (`ListenRun`, until 2026-11-27) is history (`DESIGN.md`, "Your turn
  until 2026-11-27"): never started after that day, and its code removed in Task 12 (2026-11-27, the user's yes).
- One tick, the run's own (`MetronomePlayer.Owner.RUN`, from beat one): a metronome ticking on its tab is ended and does
  not come back; whatever ends the run stops its tick; the metronome tab and its notification never show a run's
  session. The run's session opens before its tick, so the tick's `metronome.start` is in it (the final review of
  2026-11-27). No tick, no run (`flute.listen_refused`, and the session closes empty), and the child is told so once in the metronome
  tab's own words, "Oops, the sound is busy right now" (`FluteUiState.soundBusy`, `MainScreen`'s snackbar; Gate 4, the user's pick); a tick that dies (a call,
  headphones out) ends the run, reason `tick`; with the bell off too, as a silent session still takes the audio focus
  (the user at the final review: "Keep it"). Play ticks for its count-in only (since 2026-11-28, the user: "add same
  count-in from listen in play view also"; `FluteViewModel.countIn`, `startPlayTick`): a `RUN` session of its own of
  which only the lead-in's clicks sound, with the bell on; it is stopped when its last tick has rung out, at Stop and
  when the model is cleared. Under the tune itself Play has no tick. Bell off, sound refused or a tick that dies: Play
  counts in silent, a stone a click by the clock, says nothing and never stops for it.
- The animal hops when a click is heard (`BeatEvent.msUntilAudible`, the wait the metronome's light has, with its cap:
  one owner below both tabs, never an import of `MetronomeViewModel`), to that click's place (`beatPlace`, `Timetable.placeAt`), never by the frames: from the
  run's start it stands on the first stone of the count-in (`placeAt(0)`, the next rule), and the run has no walk of its own (since
  2026-11-28, the user's "ok": do not bring back a place by the frames, not as a fallback either). The
  lit step follows it (`litIndex`; Gate 2, the user: "yes go with yours suggestions"), and nothing is lit while it is on a stone. The live bubble stands under
  the note whose time it is by the frames (`Listening.index`), which need not be the lit note; in silence nothing
  stands there. The old run's waiting step (the animal waiting at a head, "play this one", the dots under the step
  waited on, `Listening.waiting`) went with it (Task 12's follow-up, 2026-11-27): do not bring it back.
- **The count-in is stepping stones** (since 2026-11-28: the child could not tell when to start, and of four moving
  true-size mockups the user took A, "go with A", and said "looks great" to the app's own pictures; spec
  `2026-11-28-flute-count-in-stones-design.md`, `DESIGN.md`, "The count-in's stones"). A stone for each click before the
  tune's first note or rest (`Timetable.leadIn`: the count-in's bar and, with a pickup, the clicks up to it), a beat's
  room each in every time signature, before the row's first mark (`StaffGeometry.stoneX`, `LeadStones` in
  `StaffLeadIn.kt`). The animal steps a stone a click (`Place.stone`, `FluteUiState.animalStone`) and lands on the first
  step on beat one; a stone fades as it leaves it, so the stones ahead are the clicks left. The staff keeps the stone
  before the animal at its left, so the tune comes a beat closer a click: the running staff's one rule, which the
  stones had first and the whole tune has since the same evening (`StaffGeometry.runKept`, "the animal keeps the row's
  second place" below), so after a rest the tune opens with the animal never hops back. The staff follows a stone
  though nothing is lit: a step chosen and let go before the run must not hold it (`TuneMarks`' `following`). Nothing says "play"
  before beat one: no step is lit on a stone, and the line says "🪈 Get ready: B4" / "🪈 Pripremi se: h¹"
  (`flute_ready_prompt`). On the last stone 😮‍💨 stands beside the animal (`LeadBreath`; Claude's proposal, in the mockup
  and the design the user approved). The lead-in is the row's start padding, never an item: the slur, beam and animal
  layers go by the row's item indexes, and `staffPlace` is the writing staff's too. Its room stays while the run's
  screen stands (`FluteUiState.stones`), and a running row has the end room to scroll it out whole
  (`StaffGeometry.runEndRoom`), so after the count-in a tune stands where it does in Play. Play counts in over the
  same stones (since 2026-11-28, the rule above; a stone when its click is queued, `Playing.stone`), and their room
  stays while the tune plays; the writing staff draws none. With a part chosen (since 2026-12-16) Play's stones, and
  Listen to me's since the same day, are the part's own lead-in and stand before its first step, over the steps before it,
  veiled until beat one ("A part of the tune"). The stones are display only: `BeatRun`, its rules, the tick and the
  recorder know nothing of them. Do not bring back
  the lit step or "Play" before beat one, show a number, add a switch for it, or wait for the child's first note (her own
  first ask, "she wants be first and the app should follow", was left out: the beat leads).
- The run's time is its frames' hops added up, never a clock, so the app, the tests and a replay hear a run alike; the
  clicks come beside the frames (`BeatRun.onClick`, numbered by bar and beat) and a session keeps each. When a click is
  heard is measured (`BeatRun.Timing`), and the clocks outrank the sound (the final review of 2026-11-27, against the
  spec's order; the phone's numbers are in `DESIGN.md`): `CLOCK` whenever the clocks give a time (`audibleAtNanos`
  against the hop's `capturedAtNanos`, the median of the newest 8 measures, at every click); `SOUND` only while they
  give none (on Bluetooth with the tick sounding they never do: `OutputRoute`, the output the sound goes to and not
  any that is connected, hearing aids too), from the click found
  in the microphone (`PitchFrame.clickAtMs`, looked for only in the count-in and only with the tick heard); else
  `NONE`. Do not let a sound set the beat while the clocks have one. With the bell off the clocks stand on Bluetooth
  too, and no sound is taken for a click. With no measure (`NONE`) no note is ⬅️ or ➡️: a child is never told early or
  late by a guess. When the timing changes after the count-in it is told again (`flute.timing`, `session.timing`).
- Every frame is the child's as it came, a click in it too: none under a click is copied or set aside, and no start is
  moved onto a click. The build had such rules (`clickSpanMs`); the final review of 2026-11-27 measured them losing more
  note starts than they saved and hiding a tongued repeat's stop, and took them out (`DESIGN.md`, "The click under the
  microphone"). Bring nothing like them back without a measure on the recorded sessions and the phone's own tick.
- Every heard start is placed `onsetLagMs` (25 ms) earlier: the detector's own lag, measured, which is not the child's
  (`DESIGN.md`, "The detector's lag"). It moves only from a measure or a sweep of `onsetLagMs`; the on-time window was
  left as it was.
- **Where the tick is heard** (since 2026-12-02, the user's "fix the timing"; `DESIGN.md`, "Where the tick is heard").
  With the clocks, the beat is where the microphone hears the tick, not where the clocks say it sounds: on the tested
  phone 68 to 71 ms later, and a child on the tick was read that late. `BeatRun.tickLagMs` is that time, set in the
  count-in only: measured there from three clicks found the same time after the clocks' (`tickLagClicks`), or what an
  earlier run measured (`Setup.tickLagMs`, kept in `SettingsStore.loadTickLag`) once two of the count-in's clicks are
  found there. Every run measures by all the clicks it hears, for the next (`BeatRun.heardLagMs`, saved when the run
  ends). What must hold: nothing moves with the bell off, on Bluetooth (the sound sets the beat there), or with the
  tick on and not in the count-in's sound (the phone's volume at nothing, headphones: the player goes by the screen,
  which shows the clocks' beat; two such recorded runs, all stars, had half of them early when an earlier measure was
  taken unconfirmed); a time outside -30 to 150 ms after the clocks' is not the tick; and it is never a number the
  app ships or a setting: the tick says it, on any phone. The stones and the animal still go by the clocks.
- **Short notes are heard by the finer frames** (since 2026-12-02, the user's "fix ... short notes"; `DESIGN.md`,
  "Short notes: the finer frames"). The engine, asked (`pitchFrames(finer = true)`, Listen to me alone), reads each hop
  a second time, four frames to it (`audio/tuner/FinerFrames`, `PitchFrame.finer`), and a second `BeatRun` inside the
  first listens to those (`fineLock` 5 of them to agree, 64 ms). It speaks in two places only: a note the first
  listening would mark "nothing heard" takes the finer one's mark, when that is a note of the tune (never another note,
  never nothing); and a note is not too long when the finer one heard it end and the next begin (a short note between
  two of one pitch). Do not let it judge what the first listening hears: listening finer to everything was measured
  and finds twice the stray notes on a real flute, whose attacks begin a semitone sharp. Judge any change to it on both
  the all-tunes check and the recorded runs (either alone misleads): today 6,111 of 6,112 notes recognized (6,015
  before), wrong notes not credited 99.1% as before, and 4 of the 492 recorded marks changed, each from nothing heard.
  On the phone the same day (twelve tunes, a flawless player through its speaker; `DESIGN.md`, "Both on the phone"):
  764 of 775 notes heard where 656 were, and a note's start a median 13 to 17 ms after the beat where it was 81.
- The bell (the user's pick A at Gate 1): in the speed panel a round key left of a shorter OK, over OK on its side
  (`TickBell`, in the flute panel's own button slot, never in the shared `MetronomeStage`); 🔔 on, 🔕 off, no word; "Tick
  while you play", a switch, to a screen reader. On until switched off and kept (`loadListenTick`, `flute.tick`), taken
  as it stands when a run starts. Off, the run's session is silent (`audible = false`) and its clicks and the hops are
  as with sound. It is Listen to me's alone: no other setting, no volume of its own.
- What a note earns, one mark a step, the strongest: ⏳ or ✋, ⬅️ or ➡️, ✂️, ⬇️ or ⬆️, faint ⭐, ⭐. A heard note is the
  written note of its own pitch (`TuneCheck.isNote`) among the note in whose time it began, the notes either side and
  any within `neighbourBeats` of its start, the nearest start winning; only none of them is another note (right fingers
  in the wrong time are a matter of time). A note heard early for its written note waits for that note's own time (the
  user at the final review of 2026-11-27: "Wait for its own time"): no mark until the note's on-time window has closed,
  and a note begun nearer its time takes it over; the early one is then another note for the step it began in, and
  nothing in the count-in, so a first note tooted there is not the first note. ⏳ and ✋ read both the time's end and
  the note's own length from its start, so a note late or early that held its length is ➡️ or ⬅️, never ⏳ or ✋; ✋ is
  never the last note's nor one before a written repeat, and is the one mark that changes once given (`Step.given`).
  No ⬅️ ➡️ or ✂️ for a correction (another note, then the right one: faint ⭐); no ✂️ after another note or nothing. Another note shows the heard note's small bubble (`heardInstead`), nothing the
  gray dots, both on the ended run's screen too. A tie or an octave slur (`HeardAsOne`) is one time and one mark, under its first.
  Since 2026-12-09 the marks forgive (`domain/flute/CLAUDE.md`, "Rule 7, mark by mark"): a staccato note is never ⏳, a
  fermata's never ✋, the note after its hold (rests between aside) never ➡️, and the note after a staccato note never ✂️;
  nothing else changes, and the numbers stay. Since 2026-12-10 (plan Task 11, the spec's approach 1) **the tick waits at a
  fermata**: the run's timetable and its tick take the same holds (`Holds.of`; `FluteViewModel.beginBeatRun`), the tick is
  silent through each and comes back on the bar's own beat, the animal waits on the held note, and the next note's time is
  the hold's end. What the run must keep through a hold is in `domain/flute/CLAUDE.md`, "The tick waits". A tune with no
  fermata runs as before, to the bit; Play's count-in has no hold.
- The lines (`Listening.advice`): "🪈 Get ready: B4" through the count-in (since 2026-11-28; "🪈 Play B4" before,
  which said play while a note played then counted for nothing), then nothing while things go right. A remark's line
  ("⬅️ Wait for the tick", "➡️ A little sooner", ⏳'s, ✋'s, ✂️'s, the tuner's "A little lower" or "higher", "👀 Check your
  fingers") stays through stars until the next remark or `lineBeats` beats. A guess
  says "maybe" ("Maybe out of air?", `fadeRatio`); a guess stated as fact is a bug. A screen reader hears each line by
  itself, without its emoji, "Get ready" as the run's screen comes and every change after it (`AnnouncedLine`, since
  2026-12-02, `../CLAUDE.md`, "The one line speaks"): keep it one call whose words change (`FlutePage.kt`'s `runningLine`;
  `FirstScreen`'s `WordsRow`, upright and on its side), never one call for the prompt and another for the advice.
  A refused file's line is said as it comes. **One place for words** (since 2026-12-11; the user, after the drawn
  screens: "keep that line position across every screen", then "looks good, build it"): the run's words, the
  ended run's and a refused file's stand in the row over the page (upright since 2026-12-11, on its side since stage 5), in the knob's and the tab's place (`WordsRow`: the row's
  whole width, up to 28 sp on two balanced lines, in the text's color, "feedback message is the most important"); the
  knob and the tab are gone from a run's start to its end, and a refusal covers them until the next tap (a screen reader's
  double tap on its words, "OK", is that tap: its taps reach no watcher of fingers). Words that come on a screen scrolled down
  bring it back to its top. Never words in
  the page again: under the names they pushed and were pushed by the fingering, on a duet's band they read as the piano's
  ("get ready is oddly positioned"), over the staff they cut its top. On its side the right column's top held the line until stage 5 (`AdviceLine`, gone with it).
  That rule is the run's words': at rest, the words that say what a tap and a hold do stand at the page's top upright and
  in the knob's row on its side (since 2026-12-17; in the empty names room from 2026-12-15, the user's pick H1; "A part of
  the tune"), and go as a run starts.
  **No fingering on a running screen** (since 2026-12-11; the user: "fingering on these screen does not help player ...
  player during the play don't have enough time to process that image"): the run follows the beat and never waits for
  the right note, so the picture showed a note already past. "👀 Check your fingers" and the heard note's bubble stay;
  the fingering is the Fingers tab's and the tuner's. The page keeps no room for it: with the flute alone the music
  stands as near the middle as the strip at its foot allows, the dashed 🎹 ＋ or the folded piano, and upright never over
  the words row's foot (`PageGeometry.fluteTop`, the user's "distribute empty space").
  From 2026-11-18 until then the fingering stood under the names with the line under it ("reset to previous position").
- The ended run's one line (`Listening.often`): the first of missed (another note and nothing), late and early that
  reaches `oftenShare` of the notes and `oftenMin`: "🐢 Try a slower speed", "➡️ Often late. Try a slower speed", "⬅️
  Often early. Wait for the tick"; the running line's words, upright and on its side (since 2026-12-11; under the tab
  from stage 3 until then), in the row over the page. None after two silent bars or Stop. No other summary: it
  replaced the old run's "🐢 Slower than the 🐇" (`Pace`).
- **The marks are Listen to me's alone** (since 2026-12-11; the user, of the dots left on the first screen and in Play: "I
  think this belongs only on listen view", then "go with recommendation"). A run that ends by itself (its last note's
  sound, or two silent bars: `Listening.ended`) keeps its screen, its marks, the heard notes' bubbles and its one line if
  it has one, until Stop or anything else that ends a run; until then only a run with a line kept it, and the marks stayed
  on the first screen, in Play and in writing until a new run or a write. The ended screen has no note heard on it (no live
  bubble or arrow, so nothing keeps the screen awake) and no line of a note (`FluteUiState.advice`): only its own one line.
  Whatever closes a run's screen or ends a run early (Stop, a key, erase, the speed panel, a book, a file, a new beat, the
  tab left, the tick dying) takes the marks and `heardInstead` with it (`endListening`), so the first screen at rest, Play
  and writing never show a mark; a turn of the phone ends nothing and keeps them. Do not bring marks back at rest or in
  Play without the user's word.
- The room is not judged: a clear pitch under `NoteOnsetTracker.MIN_LEVEL` (0.45) is not a note
  (`FrameDecision.FAINT`) and can earn no mark; the child sees no heard bubble, the note's dots ("not heard") once its
  time is over, and, after a second of it, "Come closer". Change the number only from recorded sessions (a sweep of
  `minLevel`), never by feel: `DESIGN.md`, "The room is not judged".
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
- Feedback, not stars (the user, 2026-11-14: "it's about giving right feedback how far it's from correct tone and
  cadence"): a note up to `highCents` above the written one is that note blown high (its bubble shows the written
  letter, the arrow beside it); under it a semitone's 50 hold, so an F sharp fingered for G stays wrong.
- The numbers are one value, `BeatRun.Rules()` at its companion's defaults: `onTimeBeats` 0.25, `onTimeMinMs` 120,
  `lengthSlack` and `longSlack` 1.5 half beats, `maxNeedMs` 3000, `tuneCents` 25, `tuneFrames` 3, `highCents` 75,
  `slurStopDrop` 0.25, `fadeRatio` 0.85, `lineBeats` 4, `silentBars` 2, `oftenShare` 1/3, `oftenMin` 3, `finishFrames`
  35, `neighbourBeats` 1, `repeatHeldBeats` 0.25, `onsetLagMs` 25 (the detector's lag, taken off every heard start;
  `clickSpanMs` went with the click rules on 2026-11-27), and since 2026-12-02 `tickLagClicks` 3 and `fineLock` 5 (each
  turns its listening off at 0). Each changes only from recorded sessions
  (`BeatReplay.sweep`, the `sessions` skill), as a ruling; a new one is a parameter, a `session.rules` field and a sweep.
  One set (the user, 2026-11-17: "remove exam / practice, keep just rules from practice and remove exam logic
  completely"): do not bring a level, a badge or a view that explains one back. (The words that say how to choose a part,
  since 2026-12-15, explain a gesture, not a level: the one view on a main screen that only explains, at the user's ask;
  "A part of the tune".)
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
- **A part of the tune** (since 2026-12-15, Play plays it, and since 2026-12-16 Listen to me listens to it; the user: "on
  first flute view player needs to be able to select portion of notes and when user click on play it should play just
  selected section"; spec
  `docs/superpowers/specs/2026-12-15-flute-play-a-part-design.md`, its picks made on the app's own first screen; `DESIGN.md`,
  "A part of the tune (2026-12-15)", and "The first screen"). The part is a run of the flute line's steps (`ChosenPart`,
  `domain/flute/CLAUDE.md`: a rest counts, a breath is never an end), held by the view model (`FluteUiState.chosenPart`),
  never stored. It stays through Play, Stop, the tune's end, a nap, the speed panel and a new beat, a turn, writing and back,
  the background and a language switch (`leaveTab` alone), and writing moves it with its notes (`PartEdit`, the spec's call
  4). It goes with its ✕, another slot, a file that goes into the open slot (a refused file keeps it: `placeInOpenSlot`
  clears it, the refusal does not; ruled 2026-12-16), another tab and writing that takes all its notes or empties the line. Another tab
  (`leftTab`) stops what runs first and then clears it, so the part never goes while its Play runs; before 2026-12-15 leaving
  the tab stopped a run too, a frame later, through `leaveTab` on dispose, which now finds nothing running. What is marked
  "ruled 2026-12-16" below is the build's ruling, for the user to see at the hand-over of stage 1 and of stage 2 (`DESIGN.md`).
  Nothing chooses while a tune runs: no long press, no handles, no ✕, no screen reader's action.
  **The band** (`PartBandLayer`): the page's first child, so the lines, the notes, their names and the lit rectangles draw over
  it (yellow stays Play's "now"), at rest, in Play and in Listen to me. Across, from the part's first step's box left to its
  last step's right on the flute's row, placed in layout from the row's own place and cut at the row's clip and the page's
  right. Down, from the flute part's top: with the flute alone to just under its names, never lower than a handle over
  the strip's top, the 🎹 ＋ or the folded piano (`PartGeometry.soloFoot`); with a piano one band through the divider to a handle and 1 dp over the
  card's visible bottom (`duetFoot`, `SLACK`), the same at rest and in Play, so the handles hang whole in the card (both
  feet ruled 2026-12-16). Its fill is `FluteColors.partBand` (`#C1D8FF` by day, the `chosen` sky; `#344E86` at night),
  with a 3 dp `caret` edge at each of the part's own ends and none where the row cuts it. No note or line fades for it.
  Never on the writing staff (its blue would read as the caret).
  **The ✕** (`PartClose`, the user's pick K3): 28 dp drawn, the card's fill (white by day; at night the navy card, as the
  night caret on white is 2.05 to 1: ruled 2026-12-16), a 2.5 dp `caret` ring and a `caret` ✕, 48 dp to the touch; its middle
  on the band's top edge at the band's right end, or on its middle when the band is narrower than the ✕, never nearer the
  row's clip or the page's right than half a ✕, so it stays in view while any of the band is (`PartGeometry.closeX`, the
  spec's call 3), and not composed while none is. A tap clears the part (`flute.part_clear`, `x`), leaves the row where it
  stands and never opens writing. To a screen reader a button, "Clear the chosen part" (`flute_part_clear`).
  **The handles** (`PartHandle`): a phone's text handles, 24 dp drawn in `caret`, 48 to the touch, round but for the corner
  at the point, which stands on the band's foot at its end. The first hangs left of its end, the last right; the last turns
  to hang left, in the first one's shape, wherever hanging right would leave the card's visible shape less 1 dp, by its side or its
  round bottom corner (`PartGeometry.lastHangsLeft`, ruled 2026-12-16). A handle's touch box ends at the floor under it, the
  strip's top or the card's outline (`PartGeometry.touchFoot`), so the strip keeps its taps. Shown while its end is in the
  row's view, not composed otherwise. A drag on one moves its end step by step, the other end staying, and is logged
  (`handle`) at the lift only if it moved an end (dragged onto the page's rest past the flute's end, an end stays on the
  line's last step and moves nothing: `PartChoosing`'s `lastOf`, since 2026-12-16; a hold's far end dragged onto it stays on
  that step too); a tap on one does nothing; where both
  touch boxes hold the finger, the nearer handle takes it. A handle says nothing to a screen reader: the steps offer the same.
  **Choosing** (`PartChoosing.kt`'s `choosingParts`): the page's own watcher of fingers, first in its chain, reading the
  Initial pass before the row, the lines' taps and the swipe. Until the long press's time, the finger within the touch slop,
  nothing is taken: a swipe scrolls and a tap on the lines opens writing, as before. Held that long on a
  step of the flute's row right of its clip, or on the piano's lines (the flute step sounding there, the spec's call 8; in the
  empty room past the row's last step, where the piano ends with the flute, that step, its call 12; past an outro's rest,
  nothing), it is felt (`HapticFeedbackType.LongPress`) and that step
  alone is chosen (on a breath, the step after it); from then on the finger is the gesture's alone, the far end follows it
  step by step either way, and its lift is logged (`hold`) and opens nothing. Held within 24 dp of the row's left or right
  edge, the row scrolls on at 320 dp a second and the end under the finger follows; an edge counts only for a finger moving
  toward it, the spec's "until the finger moves back" (ruled 2026-12-16). Toward the end the row scrolls no further than
  the child's line's end (its last step and the bar line closing it) at the row's right edge (`PartChoosing`'s `lineEndRoom`,
  since 2026-12-17, the user's yes): on a long outro it scrolled on through the page's rest, and the part was chosen with its
  band and ✕ out of view. On a tune with a note a hold anywhere else on the
  page (the clef, the time figures, the page's rest to the piano's end on the flute's row or the piano's lines, a corner
  picture, the divider, the air round the staff, the padding) does nothing, its
  drag and its lift too (no scroll after the press's time); of what is under such a hold only the strip at a flute-alone page's foot keeps its own tap, the 🎹 ＋ (ruled 2026-12-16) or, since 2026-12-17, the folded piano (`PartTouch.ownTap`), and ▴'s whole touch box is its own (`PartTouch.fold`), as the two 🗑️ keys' are
  (`PartTouch.bin`, `pianoBin`, since 2026-12-17: "Clearing").
  The page's rest is no step of the child's line (since 2026-12-17, the user's yes; `PartChoosing`'s `heldStep`): until then
  a hold there chose the line's last step, which on a long outro stood out of view, so the child felt the buzz and saw no
  band and no ✕. A child chooses the ending by holding the last note, and a part on it plays on to the piano's end. On a tune of only rests
  and on the empty slot the page has no part gesture, and a hold's lift on the lines opens writing as a tap does (ruled 2026-12-16). An open
  drawer's scrim takes the finger before the page, and the microphone card stands in the page's place; since 2026-12-22 the
  view model takes no part under a drawer either (`canChoosePart`: a screen reader's action reaches the page under one, and a
  part chosen under the clear drawer stood over an empty line after Erase; `FluteClearTest`). Every choosing first
  marks the row the child's place (`LetGoPlace.placed`), and so does the ✕: choosing never scrolls the row. To a screen
  reader, on a tune with a note, every step and breath of the child's line at rest (not the page's rest past it, since
  2026-12-17: `TuneStaff`'s `placeLine`) offers "Choose a part from here" (`flute_part_from`, also its
  long click: TalkBack's double tap and hold) and, with a part, "End the part here" (`flute_part_to`), each logged at once
  (`reader`); a step in the part says "in the chosen part" (`flute_part_in`) after its name and length.
  **The words** (the user's pick H1): "👆 Tap to change, hold to pick a part" / "👆 Dodirneš i mijenjaš, držiš i biraš dio"
  (`flute_part_hint`; since 2026-12-17, the user: "it should tell how to edit a song", as nothing on the first screen said a
  tap opens writing, and the Croatian "should be more as an option than a command": it says what a tap and a hold do, and does not
  order; "👆 Hold a note to choose a part" / "👆 Drži notu i odaberi dio" until then), at
  rest while the flute's line has a note and no part is chosen (`FluteUiState.showsPartWords`, `hasNote`; not on the empty
  slot, which keeps "✏️ Tap the lines to write a tune"), one line, bold, in `mutedText`, up to 20 sp and shrinking to
  `HintFloor`. Since 2026-12-17 (spec `2026-12-17-flute-first-screen-focus-design.md`; the user: "put 'Dodirneš i mijenjaš,
  držiš i biraš dio' at top") upright at the page's top over the flute, the page's whole width less 12 dp a side, in the
  words row `PageGeometry.wordsRow` keeps there with the flute alone (the piano folded, or none); beside an open piano
  upright none (pick B: a words row there put a 360 x 618 phone's duet under the least scale); on its side, folded or open,
  in the knob's row between the knob and the tab (`SpeedRow`'s `words`; the plan's Q1: a row in the page would cost the
  flute a tenth of its size there). From 2026-12-15 until then they stood in the empty names room. They show only where
  they fit whole at `HintFloor`, across and down (`PartGeometry.wordsFit`), else not at all (ruled 2026-12-16; never cut):
  on a 640 x 360 phone on its side the words do not fit in any language and are not shown, the flute alone too since
  2026-12-17 (the Croatian did until 2026-12-17's longer words; the line is about 246 dp at the floor, a 360 dp phone
  upright has 264). Plain text, not a `TabLine`: they are not the tab's
  line, and nothing in them changes to be told. They are the one view on a main screen that only explains gestures, at the
  user's ask, over the 2026-11-17 rule (root CLAUDE.md).
  **Play of the part** (`togglePlayback`): once, the whole tune's `Performance` windowed to the part (`Performance.window`,
  `domain/perform/CLAUDE.md`: a loudness, a hairpin, a slur or a tie set before it sounds as in the whole tune, a piano key
  still sounding at its start is struck again there, and a part ending on the flute's last step plays on to the piano's end,
  `ChosenPart.throughEnd`), ending at the part's end (`ended`). Its count-in is the part's own lead-in (`Timetable.ofPart`: a
  bar, then the clicks up to the part's first step in its bar), its stones before the part's first step, over the steps
  before it (`StaffGeometry.leadMark`, the one place that says where the stones lead, and `stoneX`); the lead-in's room is
  only what the tune before the part lacks (`leadRoom`), and the staff never keeps less than the first stone's room before
  the part (`runKept`). A part's first stone is placed at once, wherever the page stood, as the whole tune's stones come at
  once (ruled 2026-12-16; the whole tune's Play from a dragged page keeps its spring). Until beat one the steps before the
  part are veiled (`PartVeil`: `FluteColors.card` at `PartGeometry.VEIL`, ruled 2026-12-16), on the flute's row and, with a piano, the piano's
  lines, from the row's clip to the part's first step, over the steps and under the stones and the animal, never over the
  band (the spec's call 5, the user's choice over no stones for a part). A part from the tune's first step counts in as the
  whole tune does, with no veil. "Get ready" names the part's first note; a part of rests alone (a hold on a rest
  chooses it) counts in with no words and plays its silence (ruled 2026-12-16). The running row keeps the tune's own end room
  (`runEndRoom`), so it scrolls past a part's end only as far as at a tune's end, and the animal walks where the row cannot
  scroll. `flute.play` gains `from` and `to`.
  **Listen to me with a part** (since 2026-12-16, the spec's stage 2): the run is over the part alone, on the child's whole
  line at its own indexes (`BeatRun.Setup.part`, `domain/flute/CLAUDE.md`). Its timetable is the part's own, Play's count-in
  (`Timetable.ofPart`: a bar, then the clicks up to the part's first step in its bar), now with the holds of the part's own
  fermatas, so the tick waits at them as the whole tune's does (`domain/perform/CLAUDE.md`). Its marks, the heard notes'
  bubbles and its one ended line are the part's steps' only: the line counts the part's notes (a third of them missed, late
  or early; ruled 2026-12-16), and the run ends after the part's last note (`Listening.ended`), or after two silent bars, as
  with a whole tune. A slot's marks stop at the part's last step, so a staccato or a fermata on a note joined on after the
  part never forgives the part's last note, and the part's first note is struck as Play of the part strikes it, so it is
  never ✂️ (both ruled 2026-12-16). Its page is Play's with a part: the band (the flute's alone, as Listen to me has no
  piano), the stones before the part's first step with the veil over the steps before it until beat one, and the page at the
  part's first step, kept when the run ends by itself, so nothing moves; "Get ready" names the part's first note. While it
  runs there is no ✕, no handle and no words, as in Play. The part stays when the run ends or is stopped. **Listen to me is
  off, the button gray as for a tune of rests alone, while the chosen part holds no note** (`FluteUiState.canListen`, ruled
  2026-12-16): it would have nothing to check; Play still counts in to such a part and plays its silence. `flute.listen`
  gains `from` and `to`.
  What must hold: no key, button, number or mode for choosing (the user: "I don't want new buttons for selection"); nothing
  in the music moves or resizes for the choice; no note fades at rest, in Play or in Listen to me but under the count-in's
  veil. A first screen with no part is the same to the pixel but for the words, and a tune with no part plays, and is
  listened to, to the ms as before: its session is written as before, and one recorded before replays alike.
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
