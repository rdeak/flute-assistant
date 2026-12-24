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
  - "app/src/main/java/hr/bertlab/fluteassistant/ui/flute/StaffLeadIn.kt"
  - "app/src/main/java/hr/bertlab/fluteassistant/ui/flute/StaffMarks.kt"
  - "app/src/main/java/hr/bertlab/fluteassistant/ui/flute/SpeedKnob.kt"
---

# The flute: Listen to me ("Your turn"), the count-in and the running staff

Moved word for word from `ui/flute/CLAUDE.md` on 2026-12-24, so it loads only with the code it is about. `DESIGN.md`,
`SONGBOOK.md` and `../CLAUDE.md` here are the ones seen from `ui/flute/`; what to read there first is that
file's "Read first" table. A rule named in quotes and not found below is in `ui/flute/CLAUDE.md`
or in one of the other `flute-*.md` files here.

In this file: the run on the beat, its tick and bell, the stepping stones, the timing, the finer frames, the marks, "One place for words", the room, the numbers.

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
