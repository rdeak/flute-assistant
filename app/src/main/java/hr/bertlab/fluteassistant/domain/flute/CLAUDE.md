The rules of the digital flute. What must not be broken is in `../../ui/flute/CLAUDE.md`; how it works, with the reasons behind it, is in `../../ui/flute/DESIGN.md`, and the songbook (`Songbook.kt`, the books and their storage) in `../../ui/flute/SONGBOOK.md`. Read the part that covers what you change before changing it. The tune itself, its bars, Play's timing and the keys' rule
are in `../score`, `../engrave`, `../perform` and `../edit` since 2026-11-26, each with a CLAUDE.md of its own; the
books' files in `../../data/books`.

"Your turn" is `BeatRun` since 2026-11-27, the run on the beat, fed the microphone's frames and the tick's clicks, its
time the frames' and its numbers one `BeatRun.Rules` (`../../ui/flute/CLAUDE.md`; `DESIGN.md`, "Your turn on the beat";
the tune on the beat is `../perform/Timetable`). `ListenRun`, the run that waited for each note, was never started after
that day and was removed in Task 12 (2026-11-27); `TuneCheck` keeps of it only `isNote`, the pitch band.

**The chosen part** (since 2026-12-15; spec `2026-12-15-flute-play-a-part-design.md`, "The part and its band" and "What keeps
and what clears the part"): `ChosenPart(first, last)`, a run of the flute line's steps (indexes into `Line.items`; a rest is a
step), made only by `ChosenPart.of` (two touches, either order) and `PartEdit.after` (writing), and held by the view model, never
stored. What must not be broken:
- **An end is never a `Breath`.** `of` moves an end on a breath to the next step inward; a single breath chooses the step after
  it, else the one before; null for a line with no `Sounding`. `PartEdit` does the same after an edit, and the part is gone when
  nothing but a breath is left. A part with no note in it (a rest) is a part.
- **`throughEnd(items)` says whether Play of the part goes on to the tune's end**: no note or rest of the child's own line
  follows `last`, a trailing `Breath` not counting (a part never ends on a breath and the breath key can write one last, so
  `last == lastIndex` would miss that tune). Play reads the child's line, never Play's own, which has `scoreToPlay`'s rest to
  the piano's end after it; `Performance.window` takes the answer (`../perform/CLAUDE.md`).
- **Writing moves the part with its notes** (the spec's call 4): a step put before the part moves it on, one put after its first step,
  up to its last, joins it, one put right after its last stays out, a changed step (a sticker, a new length) stays in it, an
  erased one leaves it; the part is gone when all its steps go, or when it held a note and holds none now (a note erased between
  two rests, which the line joins into one rest).
- **A step's slur is not part of what differs.** The writer changes a neighbour's slur as well as the step it edits:
  `ScoreWriter.erase` unslurs the note after the erased step, `withAdded` the next note when the new one has its pitch, and
  `Line.order` a note that follows a rest. `PartEdit` finds the edit by comparing the two lines' steps with `slurred` cleared
  (the `held` and breath checks read the real steps), so that neighbour is no part of the edit and a part on it is not moved
  or lost by it; a slur put on a step or taken off one changes nothing. A line with no `Sounding` left has no part.
- **`near` says where the edit was, never the diff.** `PartEdit.after` takes the edit's place from the caller, which asks
  `PartEdit.near` (the chosen step; else the caret, null for the end, less one when the line got shorter: the flute's view
  model passes what its state held before the write) because a run of equal steps (`c c c` and one more `c`) is the same line
  wherever the new one went. `near` mirrors the step `ScoreWriter.erase` takes out (the chosen one, else the one before the
  caret): a change to erase's target is a change to `near`, and `PartEditTest` drives a real writer through 🧽 three ways to
  fail on it. `after` keeps `near` between the end of the steps the two lines share at their start and where the shared end
  begins, so a wrong `near` cannot move a step the edit did not touch. `PartEditTest` pins both.

**A run over the chosen part** (since 2026-12-16, Listen to me with a part; spec `2026-12-15-flute-play-a-part-design.md`,
"Listen to me with a part (stage 2)"; `../../ui/flute/CLAUDE.md`, "A part of the tune"). `BeatRun.Setup.part` is an `IntRange`
of the steps of `Setup.tune`, null for the whole tune. `Setup.tune` stays the child's whole line at its own indexes and
`Setup.timetable` is the part's own (`Timetable.ofPart`, with the holds of the part's own fermatas: `../perform/CLAUDE.md`),
and that timetable alone says which steps are judged: the run marks the part's steps only, counts its ended line (`often`, a
third missed, late or early) over the part's notes (ruled 2026-12-16), and ends after the part's last note
(`Listening.ended`) or two silent bars. Two rules read `part` themselves:
- **A slot's marks stop at the part's last step** (`BeatRun.marked`, rule 7 below; ruled 2026-12-16): notes heard as one
  are one slot, and a mark on any of them counts for it, up to the part's last step, so a staccato or a fermata on a note
  joined on after the part never forgives the part's last note.
- **The part's first note is struck and never ✂️** (`isTongued`; ruled 2026-12-16): with no slot before it there is nothing
  it was joined to, and Play of the part strikes that note (`Performance.window`), so a child who tongues it plays it as
  Play does. For a whole tune this changes nothing: no first slot of a tune is written joined to a note before it
  (`HeardAsOne.fromOtherLetter` is false there).

With `part` null every rule, mark and time is the whole tune's as before, to the bit, and a session recorded before replays
alike (`BeatReplayTest`). A run over a part writes `session.part from= to=` in its session, and its replay builds the
timetable with `ofPart` (the `sessions` skill).

**Rule 7, mark by mark** (since 2026-12-09; spec `2026-12-09-flute-marks-and-dynamics-design.md`, "Your turn"; the test
build's approach 3, plan Task 9). Your turn forgives, on the time the tick keeps (written time in the test build, and since
Task 11 the tick waits at a fermata, below): a staccato note is never ⏳, a fermata's
note never ✋, and the note after a fermata's hold (a note's or a rest's, with only rests and breaths between: the hold eats
the rest after it, the final review of 2026-12-09) never ➡️, still ⬅️ when early. A mark on any note of a slot heard as one
(`HeardAsOne`) counts for the slot (`BeatRun.marked`). The note after a staccato note is never ✂️, slurred to it or not:
Play lets the staccato note go and strikes the next fresh, so a child who plays the page so is not told to join them (the
same review; a staccato on the first note of an octave slur, played as Play plays it, earns its stars). Accent,
tenuto, loudness and hairpins change nothing, and `BeatRun.Rules` keep their numbers. A marked tune is never judged
harsher than the same tune unmarked (`BeatRunMarksTest`, over random tunes and playing: on written time, and since Task 11
on the tick that waits, the unmarked playing laid on the waited time; there only a playing whose every note begins in its
own time is compared, and a step whose mark a part of a frame's hop would change is left out, as a hold moves a sound
along the frames). A session writes `staccato=true`
and `fermata=true` on its `session.tune` lines, each only when set, and the replay reads them (`Session.tuneItem`), so a
marked run replays alike.

**The tick waits** (since 2026-12-10, plan Task 11, the spec's approach 1, at the user's "go with task 11"). Your turn's
timetable has the tune's holds (`Timetable.of(…, Holds.of(…))`; over a chosen part
`Timetable.ofPart` keeps those of the part's own steps), and the run's tick waits through each
(`MetronomePlayer.start(…, holds)`): written time stops for the hold, no click falls in it, the next note's time is its end,
and the clicks keep their numbers and the animal its places (`placeAt`). The run goes through the timetable's holds and
never reads `fermata` for them, so a timetable with no hold is the run of before to the bit (`BeatRunHoldsTest`'s digests
of random runs, unmarked and marked). What must hold:
- The clocks' measure of a click and the tick's lag go by the waited time (`clickMs`, `Timetable.clickBefore`), so the
  beat stays where it was after a hold.
- Through a hold the run's "now" stands at its place: the held slot's time goes on (the live bubble, the session's slot
  column, the note before a held rest), the slot after it has not begun, and the tune does not finish in its last note's hold.
- A heard start in a hold is placed as far before the hold's end as it began (`startedAt`), never before the held slot's
  start (a sixteenth's hold is a click: all of it is that note's time): near the end it is on time for the next note,
  earlier it is in the held note's time (a breath and the held note again is that note's, not another).
- A child who cuts a hold short, or plays straight on as if it were not there, is found on their own time (`cuts`,
  `heardAt`; the final review of Task 11): the note after the hold, begun from the hold's start (less the on-time window)
  and before its own window, tells how much of the hold the child skipped, and every later start is placed that much later
  to find its note, then marked on the tick's time. So each later note is ⬅️ and the ended line is "⬅️ Often early. Wait
  for the tick", never another note, nothing heard or "🐢 Try a slower speed" for notes that were played. The cut ends at
  the first start that is on time on the tick for an open note of its pitch (`backOnTick`): a child who came in early and
  then followed the tick is ⬅️ on that one note only. With no hold there is no cut (`BeatRunHoldsTest`, "plays straight
  through" and "then follows the tick").
- Rule 1 reads a slot's written end, its holds taken off (`heldIn`): a hold never makes a note too short. A note's hold is
  not the child's silence, as a written rest is not. Rule 6's quarter beat into a repeat is a quarter beat's ms
  after its start when a hold lies in it (`repeatHeardMs`): the tune waits there, so the sound need last no longer than
  unmarked. Every deadline is on the waited time, so a hold only ever moves one later.
- Rule 7's forgiveness stays: the note after a hold is never ➡️, as the child cannot hear when the hold ends; begun
  before the tick comes back it is ⬅️, and a child who does not wait hears "⬅️ Often early. Wait for the tick" (kept at
  the user's word, 2026-12-10).
A replay waits through holds only when its session's `session.pulse` says `holds=` (the test build of 2026-12-09 wrote
its fermatas with a tick that did not wait): `BeatSession`. Known, and left at the user's word (2026-12-10): as without
holds, a note begun off the beat that ends on the next click has no click of its own, so with a fermata the animal waits
through its hold on the note before it.
