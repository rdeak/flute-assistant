The rules of the digital flute. What must not be broken is in `../../ui/flute/CLAUDE.md`; how it works, with the reasons behind it, is in `../../ui/flute/DESIGN.md`, and the songbook (`Songbook.kt`, the books and their storage) in `../../ui/flute/SONGBOOK.md`. Read the part that covers what you change before changing it. The tune itself, its bars, Play's timing and the keys' rule
are in `../score`, `../engrave`, `../perform` and `../edit` since 2026-11-26, each with a CLAUDE.md of its own; the
books' files in `../../data/books`.

"Your turn" is `BeatRun` since 2026-11-27, the run on the beat, fed the microphone's frames and the tick's clicks, its
time the frames' and its numbers one `BeatRun.Rules` (`../../ui/flute/CLAUDE.md`; `DESIGN.md`, "Your turn on the beat";
the tune on the beat is `../perform/Timetable`). `ListenRun`, the run that waited for each note, was never started after
that day and was removed in Task 12 (2026-11-27); `TuneCheck` keeps of it only `isNote`, the pitch band.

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
timetable has the tune's holds (`Timetable.of(…, Holds.of(…))`), and the run's tick waits through each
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
