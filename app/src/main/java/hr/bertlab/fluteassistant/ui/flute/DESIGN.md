# Digital flute: design and history

The long text: how the flute tab works, why, and who decided what. It was this folder's CLAUDE.md
until 2026-11-10 (and part of the root one until 2026-11-02); `CLAUDE.md` beside it now holds only
the rules that must not be broken and says which part of this file to read before changing what.
It is not loaded by itself: open it when you change the flute.

Since 2026-11-26 the tune is a score (spec `docs/superpowers/specs/2026-11-26-musicxml-score-model-design.md`, the
MusicXML stage; the user's "full refactor"), and what this file says of the press list reads this way. The behavior
below did not change, but for the spec's list "What the child sees change": the book's three rules (R1a, R1b, R2); a
tie is one step (🧽 erases it whole, Play ends it with one note's gap, Your turn judges it as one note before an
octave slur, a book's cover shows it once); rests side by side are one silence with one 💤; 😮‍💨 on an empty staff,
or with the first step chosen, does nothing; the cap counts line items.

- `Tune` and its `TuneItem`s (`TuneNote`, `TuneRest`, `TuneBreath`) are a `Score` (`domain/score`) and the line it
  sounds, `Score.line`: `Sounding(pitch, duration, slurred)`, `Silence(duration)` and `Breath`, always in order
  (`Line.order`), so a tie run is one `Sounding` and rests side by side one `Silence`. A step is one line item: where
  this text says the tune keeps a step per press, a tie is one step. `MAX_NOTES` is `ScoreWriter.MAX_ITEMS`.
- `TuneWriter` is `ScoreWriter` (`domain/edit`), the same rules writing the score; a tie press, or the rest key
  beside a silence, makes that item longer (`Held.base`).
- `Bars` is `Engraver` (writing the bars, `domain/engrave`) and `StaffLine` (reading them back for the staff, with
  `LineMark`, `StepPart`, `Beam`, `SlurArc` and `anchor`); `LineMark.Step.last` and `covers` are gone, a mark is one
  step. `Joins` is `HeardAsOne` (`domain/flute`), and its arcs are `StaffLine.slurs`.
- `Tune.playSteps` is `Playback.steps` (`domain/perform`, with `Pulse`); `PlayStep.tied` is gone.
- A length in half beats, then in sixteenths (`HoldLength.sixteenths`), is a `Duration` (MusicXML's duration, four
  divisions to the quarter): `.duration` on a `NoteValue`, a `HoldLength`, a line item and a measure;
  `playingHalfBeat`, `Playing.sixteenth` and `Walk.sixteenth` are `Playing.at` and `Walk.at`.
- The stored string (`Tune.encode`, `Songbook.encode`, the keys `book_0` to `book_5` and `tune`) is read once, by
  `LegacyBooks` (`data/books`); a book is a MusicXML file (`SONGBOOK.md`).

Read with these names in mind too (the refactor of 2026-11-10 moved the rules into `domain/flute` and
grouped the state; the behavior described below did not change):

- The writing rules (a key held makes a note, the rejoin window `HOLD_REJOIN_MS`, the cap, breath and
  erase) are `TuneWriter`; `FluteViewModel`'s `onKeyPressed` and the rest call it and add the sound,
  the growing over time, the saving and the log.
- "Your turn" is `ListenRun` (with `REPEAT_ADVICE_FRAMES` and `FINISH_FRAMES`), fed by
  `FluteViewModel`; the playback's timeline is `Tune.playSteps`. (`ListenRun` was removed in Task 12 of 2026-11-27:
  Your turn is `BeatRun` since that day, "Your turn on the beat".)
- `FluteUiState` has one part per way the tab can be. Where this text says `heldMidi`, `restHeld` or
  `heldIndex`, that is `held` (a `Held`); `playingIndex` and `playingHalfBeat` are `playing` (a
  `Playing`); `isListening`, `listenIndex`, `wrong`, `hearing`, `heardNow`, `repeatHeld` and
  `finishing` are `listening` (a `Listening`, null when not listening). `litIndex`, `litLetter`,
  `restLit`, `animalIndex`, `waiting`, `advice` and the like are still derived on `FluteUiState`.
  (`repeatHeld` went with the old run in Task 12 of 2026-11-27, and `waiting`, on `Listening` and on `FluteUiState`,
  in that task's follow-up the same day: on the beat nothing is waited on.)
- `FluteContent` takes the state, the metronome's state and one `FluteActions` object.
- The metronome's tempo and beat have one owner, `MetronomeSettings` (`domain/settings`). Where
  this text says the flute reads them from `SettingsStore.loadMetronomeConfig`, it reads the
  owner's `config`; where it says `FluteScreen` calls the metronome's `setBpm` and
  `setTimeSignature` (the speed panel, a book switch), `FluteViewModel` updates the owner
  (`setBpm`, `setTimeSignature`, `openBook`) and `MetronomeViewModel` follows it, a running
  metronome included. `FluteScreen` no longer holds the metronome's ViewModel and `openBook`
  returns nothing.

`Tune` (`domain/flute/`) is the child's tune, a list of `TuneItem`s: `TuneNote(midi, length)`,
`TuneRest(length)` and `TuneBreath` (both since 2026-11-02: a rest is a silence the child holds
the rest key for, a breath only a sign for the player, no sound and no time), at most `MAX_NOTES`
(200, rests and breaths included). Since the canvas of 2026-10-24 a note's `HoldLength` (and a rest's) is how long its key was held,
snapped to the writing pace (below; the metronome tab's tempo until 2026-11-17): the nearest of a sixteenth (since
2026-11-25, "Sixteenths and ties drawn as one note" below), an eighth, a quarter, a half, a dotted half and a whole
note (`HoldLength.ofBeats`, split halfway: ⅜, ¾, 1½, 2½, 3½ beats; longer stayed a whole note until 2026-12-12,
when the length began to go round: "The length goes round" below).
Lengths are kept in beats, so the tempo applies only at playback and changing it later keeps
the rhythm. A hold is counted at the writing pace, `TuneWriter.WRITING_PULSE` (`WRITING_BPM`): 130 quarter notes a
minute whatever the speed knob and the time signature say, so a quarter is about 460 ms of holding and a whole note
1.6 s (since 2026-11-17, the user: "set max tempo 200 just when child type notes and want to set duration, is just for
note duration, do not make changes on tempo in metronom or flute view during the play / listen"; before, a hold was
counted in the metronome's tempo, so a whole note took 3.5 s with the knob on 60; on 2026-11-23 the user slowed it
from 200 to 130: "reduce speed of adding notes to 130, just adding notes, not metronome"). It is shown nowhere and
never reaches the metronome; the eighth/quarter line is at 347 ms (225 ms at 200), and `flute.note`'s `heldMs` from
a phone test with the child shows where taps fall. Play counts in the metronome's `Pulse` (`domain/flute/Tune.kt`: its bpm and time
signature, read at Play): one click is one beat of the signature's note value,
so in 6/8 a click is an eighth note and a quarter lasts two clicks (since 2026-11-02, at the
user's request, so a flute bar lasts as long as the metronome's; the hold dots that counted those
clicks under the bubble went with the bubble in the canvas of 2026-11-02, see below). `Tune.durationMs` turns a length into time, with `gapMs` (80 ms, at most a quarter
of the note) taken out of its end so a repeated note is heard twice and the tempo stays exact.
The time between presses is not recorded (a child hunting for the next key would make the tune
halting): a silence is only ever a rest the child put there. The stored string
(`"60:2,r:2,b,67:4,69:2:s"`: a note's MIDI or `r` for a rest, then half beats, and `b` for a breath; a third field `s`
on a note joined to the one before since 2026-11-16, "Legato";
`decode` is lenient and ignores a third field, `sanitize` keeps only the flute's notes (`FluteRange.midiRange`, every semitone
from C4 to C7 since 2026-11-18, C4 to C6 from 2026-11-16; the white notes of `StaffNotes.ALL` before) and
never two breaths in a row, older builds drop `r` and `b`) reads a note value above 8 as a held time in ms from before lengths were
snapped (never under 300), converted at the stored tempo; since 2026-11-04 the tune is one of the
songbook's six books (`SONGBOOK.md`), each stored as `"<bpm>;<time signature name>;<that string>"` under
`book_0` to `book_5`, and `SettingsStore.saveBook` keeps the open one across restarts (before that
the single tune lived under the key `tune`, which the migration there moves into the first book).
`Bars.write` (`domain/flute/Bars.kt`, since 2026-11-02) is how the
staff writes the tune in bars of the metronome tab's time signature (`FluteContent` hands `TuneStaff`
the metronome state's own, since 2026-11-10: the flute's state keeps no copy, and a book with a tune
in it sets the metronome's through `openBook()`'s pulse; a bar is `beatsPerBar * 8 / noteValue` half beats of the
flute's quarter-note beat, so 6/8 holds three quarters): `LineMark.Step` / `Breath` / `BarLine`, a
bar line after every full bar (the last too), a note or rest that runs past one split there into
`StepPart`s that the staff ties (a note) or just splits (a rest); the tune itself is never changed.
Since 2026-11-25 the pieces inside a bar follow the beat as a book writes them (spec
`2026-11-25-held-note-over-bar-design.md`). The user had written f¹ g¹ a¹ as quick taps (eighths) and h¹ held three
beats in 4/4, saw "three h1 with legato", and first asked for one long note over the bar line ("when user enter three
eights and tap one long it should be reflect that one long not split in many small once it don't fit in bar"). Asked to
judge it as a teacher, Claude answered that a bar line never runs through a note, so a note over one stays tied pieces,
as every method book writes it, but that what the child did, one key held once, must read as one note. From true-size
renders the user picked "3": one name per step, the book's split and beams. The rules:
- A bar's beat groups (`Bars.beatStarts`): every click in x/4 and 2/2; in x/8 every strong or medium click
  (`TimeSignature.accents`): 6/8 3 + 3, 7/8 2 + 2 + 3, 3/8 one group.
- The drawn values are `NoteValue`: the five a hold makes and the dotted quarter, which only a split draws. A hold
  never writes one, the stored string never holds one, and `HoldLength` keeps its five entries (`ofBeats` indexes them).
- A part off a group's start fills up to the next start with the longest values. A part on a group's start is the
  longest value that fits, and in x/8 only one that ends inside its group or on a later start, the bar's end counting
  as one. So the user's h¹ is eighth ⌒ half | eighth (beat 3 shows), a half on beat 2 of 4/4 stays a half, and a half
  on the beat in 6/8 is a dotted quarter ⌒ eighth.
- `Bars.beams` joins the eighth pieces of notes that stand one after another in one beat group: a pair a beat in x/4,
  up to four in 2/2, a group in x/8, a tied note's pieces counted like any other. A rest, a breath, a bar line, a longer
  piece or the group's end ends a beam, and a lone eighth keeps its flag.
- Two 4/4 rows of the spec's table (1½ and 2½ beats from a bar's start) cannot be held as one step. They are tested as
  what reaches a bar's start after a bar line (`BarsTest`).

Sixteenths and ties drawn as one note (2026-11-25; spec `docs/superpowers/specs/2026-11-25-flute-sixteenths-design.md`,
plan `docs/superpowers/plans/2026-11-25-flute-sixteenths.md`, both local; ledger and renders in
`.superpowers/sdd/2026-11-25-flute-sixteenths/`). The child's teacher asked for sixteenths. Of a quick tap writing one (A)
and sixteenths only from an imported page (B), the user picked A: the one rule stays, a length is how long the key was
held, and the sixteenth/eighth line is ⅜ of a beat at the writing pace, 174 ms (a plain phone tap, about 100 ms, is now a
sixteenth; an eighth needs a short press; move the line only from a phone test). On approving, the user added that the
next change converts note writing to MusicXML ("don't reinvent wheel with writings"), meaning standards ("aligning with
standards so it can produce and consumes music xml files"), and that "all drawing should follow official book approach":
so the model counts in sixteenths (MusicXML's divisions of four to the quarter), the drawn values are MusicXML's note
types with a dot, and the beams are written per level as MusicXML's `BeamValue`s; the staff stays the app's own drawing.
- The stored string keeps half beats; a sixteenth is an eighth's value with a last field `16` (`60:1:16`, `60:1:s:16`,
  `r:1:16`): every string written before reads and saves byte for byte, an older build reads a sixteenth as an eighth,
  and a held time in ms from before lengths were snapped never becomes a sixteenth.
- The split by the beat keeps the book's inner pulse: a piece starting on an odd sixteenth first fills to the next
  quarter beat in x/4 and 2/2 (a sixteenth then a quarter: dotted eighth ⌒ sixteenth), or to the next eighth in x/8;
  pieces on the eighth grid split as before, so a tune without sixteenths draws exactly as on 2026-11-25 morning.
- The first beam joins every note piece shorter than a quarter in a beat group; the second joins neighboring sixteenths
  inside a quarter beat (x/4, 2/2) or a group (x/8); a lone sixteenth in a beam gets a hook one head wide, forward at the
  beam's start, backward at its end, and in between forward on an eighth and backward off it. It hangs a quarter staff
  space under the first (Bravura's beam spacing). A lone sixteenth has two flags; its rest is its own sign.
- Your turn's rules are unchanged; a measurement on the synthesized flute (`SixteenthsHearingTest`, table in the ledger)
  hears eight sixteenths in full at the snail's, the turtle's and the duck's slowest speeds (40, 60, 80), and tongued on
  changing notes at the rabbit's (100), which a test pins; the table also shows each band's fastest speed; slurred or
  repeated at the rabbit's and anything at the cheetah's are not: that is the user's to decide on.
- After the builder check showed that a dotted eighth on the beat could only be written as eighth ⌒ sixteenth, the user
  said "follow book approach for every note": a tie run, the same note joined by ⌒ one press after another
  (`Joins.tieRun`), is written as one `LineMark.Step` covering its steps (`last`), its length all of theirs, split as one
  hold is: eighth ⌒ sixteenth a dotted eighth, quarter ⌒ eighth a dotted quarter, quarter ⌒ quarter on the beat a half,
  half ⌒ half a whole, a run over a bar line tied pieces with the bar line through its one pill; its sign once. It is
  lit, held, waited on, marked and read out as one ("C4, 1 and a half beats"). Then "acts as one note": a tap chooses
  it by its first step, a key, 💤 or 😮‍💨 replaces it whole, 🧽 erases it whole, a tap sounds its whole length. This
  replaced the rule of the morning that a tie between two presses keeps its two pills.

The first screen (since 2026-12-10; spec `docs/superpowers/specs/2026-12-10-flute-tab-redesign-design.md`, the user's pick
A, "The first screen (upright)"; plan `docs/superpowers/plans/2026-12-10-flute-tab-redesign.md`, Task 3). The tab opens on
what reading and starting a tune need, top to bottom: the speed row with the knob alone at its start (`SpeedRow`,
`PageGeometry.ROW`, 67 dp: the knob's 59 with its shadow, no lift, and since stage 5 8 dp of air over the card,
`ROW_AIR`, the user at its third drawing: "metronome is maybe to close to border of white section?"), the page (`FlutePage`, a `Stage` card from under the row to
`PAGE_TO_PLAY`, 16 dp, over Play), and the Play row (`PlayRow`, Play and Listen to me). No key, no toggle: a tap on the
flute's lines opens writing with the flute (`flute.write_open`), a swipe scrolls the tune and opens nothing; since 2026-12-15
a hold on a note chooses a part of the tune (below, and "A part of the tune (2026-12-15)"). The lines, and nothing else
(since 2026-12-17, the user: "edit should be trigger just when user taps notes lines notihing else, now it trigger edit even
when user tap around notes lines"): the flute's are one band the staff's whole width, the clef and the lines past the last
note with it, from the lit rectangle's top over the tune's highest head (just over the top line) to its foot under its lowest
with no names row (just under the bottom line), `StaffGeometry.tapBand` and `TuneStaff`'s `onLinesTap`; the piano's are its
lines' box (`PianoStaff`). Until then the page had a tap of its own, and a tap anywhere on it opened writing with the flute:
the air over and under the staff, the names' room, the padding, the divider and the corner pictures, and the piano's whole
half, on its side its gutter too, the piano. Now these open nothing, the 🎹 ＋ strip keeps its tap (and since 2026-12-17 the folded piano's strip, which opens the piano), and the steps keep "Change this note" for a screen
reader, their finger's tap the band's (`LocalStaffStepTaps`). The band is the lit rectangle's without its names: a stem's
tip over the top line is out of it, as the rectangle leaves it out. A hold still reaches the flute's whole staff and the
piano's whole half (below).
The page stands at the tune's start, where Play begins (`TuneStaff`'s `fromStart`; Claude's call at the
stage 1 gate, the user's yes on 2026-12-10: at the end, as the writing staff stands, the page's bigger size hid a two-bar tune's first note and cut its
second, and the spec has Play read as "the first screen in motion: the same places"), or, since 2026-12-15, at a chosen
part's first step, where Play of the part begins (`startStep`; choosing it is the child's place, so it never scrolls the
row by itself). That step stands whole at the row's clip: the row scrolls on by its start room (the notes' start less the clip), so
the start room goes behind the clip and nothing of the step before it shows (at the notes' start, the step before's stem stood a sliver inside the clip: the
stage 1 gate, ruled 2026-12-16); upright the steps before it are then not laid out until the row scrolls, and a Stop on a
stone of a part's count-in comes back to the same place; writing stands at the end, where the
next key writes, and the child's own place is kept between them ("The staff keeps its place"). The tune is drawn at the size every running screen fits (`PageGeometry.scale`: the room the strip leaves, the 🎹 ＋ or the folded piano, with upright the words row since 2026-12-17, or
with a piano the band's and the piano's lines', capped by the running and the duet staff's own sizes; the room of Listen to
me's fingering and line until 2026-12-11, when both left the page), so nothing resizes when a run starts (but Listen to me
of a tune with a piano, a flute-only tune's page since 2026-12-11, "The first screen in motion"); under `LEAST_SCALE` (0.8) the screen scrolls. No names are drawn at rest (`TuneStaff`'s `names`
false), nor a bar line's tick through them (since the stage 1 gate): their room stays, so the page does not change when Play brings them. Since
2026-12-15 the room holds, at rest, the words that say how to choose a part, while the tune has a note and no part is
chosen (below). With a piano each part takes its half
(`PageGeometry.split`), centered in it, the flute's part with no marks row (since 2026-12-11, the user's "give it to music":
the marks stand on Listen to me's page alone, which shows no piano, so the row under the names was always empty there;
`PageGeometry.marksRow`, "No marks row beside the piano" in "Sideways"): the flute's corner picture (`PartCorner`, 32 dp, flat, silent, always awake: a part napped in Play showed it there, its
picture at 0.45 with a 💤 at its top right, from stage 3, the user's yes of 2026-12-10 to waiting for it, until 2026-12-12,
the user: "first view can't show disabled state") over its clef, the
line's band (28 dp) with the piano's at its left end, from the band's top (since stage 3, when it moved over the band:
the band squeezed it to 28 dp tall until then), and a 1 dp divider in the card's border color from 8 dp right of it,
then the piano's lines (Play's card's drawing, 150 dp), which follow the flute's row and whose tap opens writing with the
piano (to a screen reader "Write the piano", as the strip, since the review of stage 1). With the flute alone the flute stands
as near the page's middle as the strip under it allows, at rest and in a run alike (`PageGeometry.fluteTop`: half the room
the part leaves over it, never so much that it reaches the strip; since 2026-12-11, the user's "distribute empty space"
after the drawn screens, at the top before), and a slim dashed strip at the page's foot shows 🎹 ＋, the ＋ in the text's
color since stage 5 (the user: ""+" is still black on dark theme"; it took no color and was black at night)
("Write the piano" to a screen reader; Claude's addition in the spec): its tap opens writing with the piano. An empty slot
shows the empty staff with "✏️ Tap the lines to write a tune" (`flute_first_hint`, two lines where one is too few), which a
screen reader can tap too. Over the page's top edge, at the right of the knob's row, stands the tune's tab (`TuneTab`,
since stage 2: the open slot's number and ▾, a sweet until 2026-12-12, a tap opening the slot drawer; `SONGBOOK.md`; since stage 6, 2026-12-11, a
second half with 📂, a tap opening the Load drawer, "Load" below). A refused file's words stand in
the knob's and the tab's row, as the run's do, until the next tap ("The first screen in motion"; since 2026-12-11, after a
morning on which they stood under the flute's part or on the band between the parts, the user's "keep that line position
across every screen"; under the tab on the card's white over the staff before); the book button that stood at the page's left over the names'
room in stage 1 is gone from the page. Its row starts where a running staff's does (`writing = false`, since stage 3: until
then where the writing staff's starts, `writingClip`, so no note moved when the book button went), so the piano's notes start
after the same clip and nothing moves when a run starts. The marks and loud and soft are drawn there as on the writing staff.

A chosen part on the page (since 2026-12-15; why, and who picked what, in "A part of the tune (2026-12-15)"). The band
(`PartBandLayer`, `PartBand.kt`) is the page's first child, so all the page draws stands over it, the lit rectangles too:
across from the part's first step's box left to its last step's right, read from the row's layout (`PartPlace`, on the
page's one `StaffRow`, which the staff, the piano's lines and the page's gesture share, so all stand on the same pixels),
placed in layout so a swipe or Play's slide moves it with no recomposition, and cut at the row's clip and the page's right.
Down, from the flute part's top, its stems' room: with the flute alone to the lit rectangle's foot under the names, but
never lower than a handle over the strip's top, the 🎹 ＋ or the folded piano (`PartGeometry.soloFoot`; only short pages move, a few dp); with a piano
through the divider and the piano's lines, one band, to a handle and 1 dp over the card's visible bottom (`duetFoot`, from
the page and the card alone, so it stands still when Play starts; the 1 dp, `PartGeometry.SLACK`, since the emulator of
2026-12-16, where a turned last handle at the row's very end stood 0.71 dp past the card's round corner). With a piano it ended at the piano half's foot at first, where
the card cut the handles to half their size, then at the piano's lit rectangle's foot, which still cut them (both ruled
2026-12-16, the user to see the duet pictures at the stage's hand-over); a bass head on ledger lines under the lower staff
stands out under it. Its fill is `FluteColors.partBand`: by day `#C1D8FF`, the `chosen` sky the open tab wears, the ink
10.5 to 1 on it; at night `#344E86`, the page's `#3A5A9A` at 0.75 over the card's `#23284A` made solid, as the lit
rectangle's is, the white ink 7.5 to 1 (`ThemeContrastTest`). A 3 dp edge of `caret` (`#1F5FBF` by day, `#8DB6FF` at
night) marks each of the part's own ends; where the row cuts the band there is none.

The ✕ (`PartClose`): 28 dp drawn, a 2.5 dp `caret` ring and a `caret` ✕ on the card's fill (the page's chip, `drawPageChip` in
`PageChip.kt`, one drawing with the piano's ▴▾ since 2026-12-19, each in its own ring's color), 48 dp to the touch, its middle
on the band's top edge. The spec drew the fill white; it is `card`, white by day and the navy card at night, where the
night caret on white is 2.05 to 1 (ruled 2026-12-16: the spec's own reason for the white is "keeps the ✕ readable"). It
stands at the band's right end, on the band's middle where the band is narrower than the ✕, and never nearer the row's clip
or the page's right than half a ✕ (`PartGeometry.closeX`), as a long note's name stays in view while it slides out; so it
never stands over the clef. It is not composed while none of the band is in view, so no screen reader finds it and no
finger takes it there. It draws over what is under it, a high note's stem.

The handles (`PartHandle`): a phone's text handles, 24 dp in `caret`, round but for one square corner, the point, on the
band's foot at its end; the first hangs left of the first step's box, the last right of the last step's. The last turns to
hang left, in the first one's shape, as a phone's does at the screen's edge, wherever hanging right would leave the card's
visible shape: past its side, or, standing within the corner's height (the duet's foot), past the arc of its bottom right
corner (`PartGeometry.leavesCard`, from `StagePadding`, `OutlineWidth` and `StageCorner`, with no literal; ruled
2026-12-16). A one-step part at the right edge then has both hanging left, and a finger on both touch boxes goes to the
nearer. Each is 48 dp to the touch, the box cut at the floor under the band (`touchFoot`: the strip's top, or the card's
outline), and composed only while its end is in the row's view; a swipe brings an end back.

The words that say how to choose (`PartWords`): "👆 Tap to change, hold to pick a part" / "👆 Dodirneš i mijenjaš, držiš i
biraš dio" since 2026-12-17 (they say what a tap does too, as nothing on the first screen told that a tap opens writing, and
the Croatian says what happens instead of giving an order, both the user's ask; "👆 Hold a note to choose a part" / "👆 Drži
notu i odaberi dio" until then), bold, in
`mutedText`, up to 20 sp and shrinking to `HintFloor` (14 dp), one line, centered; since 2026-12-17 at the page's top,
upright with the flute alone, the page's whole width less 12 dp each side, none beside an open piano upright, and on a
phone on its side in the knob's row between the knob (its badge included) and the tab, with no padding of their own ("The
flute the focus (2026-12-17)", below); from 2026-12-15 until then in the flute's names room, the staff's whole width less 12
dp each side, and in the knob's row only on its side with a piano. They are
measured at the floor in composition and drawn only where they fit whole, across and down (`PartGeometry.wordsFit`): a 640 x 360 phone on its
side has room there for neither language (182 dp; the line is about 236 dp English and 246 dp Croatian at the floor, measured
on the JVM; the Croatian fitted there until 2026-12-17; ruled 2026-12-16, never cut text). A first screen with no part
was compared before and after, picture by picture: the empty slot, a tune of only a piano and Play, to the byte, and a tune
with notes at rest equal outside the words' box.

The flute the focus (2026-12-17; spec `docs/superpowers/specs/2026-12-17-flute-first-screen-focus-design.md`, plan
`docs/superpowers/plans/2026-12-17-flute-first-screen-focus.md`). The user: "put 'Dodirneš i mijenjaš, držiš i biraš dio' at
top, flute notes lines should be focal point of first screen, at the moment there are two notes lines piano and flute and that
increase cognitive load", and "user is always actually interested on flute notes". Of three drawn ways (A the piano folded
into a strip at the foot, B instrument tabs on the page, C both staves kept, the piano smaller and faded) the user took A.
The words moved to a row of their own at the page's top, upright with the flute alone (`PageGeometry.WORDS_ROW`, 28 dp: the
20 sp line measured 27.3 dp on the A55, 28.0 at twice the text, where it shrinks), kept blank when there are none so nothing
moves when they come or go or a run starts; the row comes out of the air over the flute (`fluteTop`), so a plain tune on
the A55 stands where it stood, and on the least tab (360 x 618) a plain tune is drawn at 1.23 where it was at the cap,
1.33. With the piano open upright there are no words (the user's pick B, after the builder check found a words row there
put the 360 x 618 duet under the least scale, 0.78). On its side they stand in the knob's row, folded or open (the plan's
Q1, the user's "go with your recommendation": a row in the page cost the flute alone 0.77 → 0.66 on a 360 dp tall phone,
0.97 → 0.86 on the A55); a 640 x 360 phone's row holds neither language, so the words are not shown there. The piano
opens folded every time (never stored, folded again by another slot, a file or another tab, kept through Play, writing and
the speed panel): its strip (`PianoFold.kt`) has the piano's picture, a glimpse of its lines, the open piano's own drawing
shrunk to 36 dp at 0.7 under the flute's own place (the page's row and list: a list of its own lays nothing out and draws no
notes; plan call P2), and ▾; a tap shows today's two staves, and ▴ at the band's right end folds them. The strip's outline
is solid in the card's border color, as dashed means "add" (the 🎹 ＋ strip of a tune with no piano keeps its dashes and
its tap to writing). The page keeps the 40 dp gutter on its side whenever the tune has a piano, folded, open or in Listen
to me, so nothing moves (the spec's call 12).

Clearing (2026-12-17; the same spec's stage 2, "The two clear keys"). The user first asked for "clear instrument notes eg.
just piano or just flute", then, shown three places (writing, with ▾ on the chosen instrument tab; the slot drawer; the
first screen), turned the offered ways down and told two stories: "I want to clear everything - clear on flute lines" and
"I want to remove piano - clear on piano". So there are two keys, each on the lines it clears, and none that clears the
flute alone, as neither story asks for it. The flute's 🗑️ is F1, picked of two: in the names row under the clef, empty at
rest since the words went to the page's top; F2 (beside the knob) was not picked. The piano's is P2: on the open piano's
band at its right end, before ▴ (P1, on the strip while folded, was not picked: a key on a strip whose tap opens the piano
would be two taps in one place). Its face is the band's height, 28 dp, ▴'s size (`PageGeometry.PIANO_BIN_FACE`, since
2026-12-22; the spec's 36 dp until then, a size the spec left to the builder). The 36 dp face was taller than the band: with
its middle on the divider's line the key and its 4 dp shadow reached 8 dp under the band, where the piano draws what stands
over its upper staff from 6 dp (`PianoGeometry.EDGE`, kept by `fit`), so the shadow stood over the top of a high note
under it (the app's pictures of that day, a c³ under the key). The same face lifted 3 dp was built first and drawn: it
cleared that note, and on a phone on its side, where the flute beside a piano has no names row, its top then stood over a
loudness letter under a low flute note. At the band's height the face stays on the band and the shadow ends 4 dp under it,
clear of both in the app's pictures (upright 412 and 360 dp wide, on its side 640 x 360 and 915 x 411); its touch box is
the 48 dp it was. The three looks were shown to the user in the companion that day, the 28 dp one built as the
recommendation: change the size on their word. Both ask first (G1, a drawer, the Load drawer's shape; G2, a second tap on the key, was not
picked). The drawer's red tile is the Stop button's red with white words, and its note under the tiles says what goes. The
flute's key stands where the room before the first step holds its 48 dp touch box (`PageGeometry.binMiddle`): in the room's
middle when it is 48 dp or more, else with its box ending at the row's clip, as a hold right of the clip chooses a part
and the page's watcher of fingers leaves the key's box alone (the build's ruling; the plan had the middle at max(24, half
the room), which reached 2.4 dp past the clip at 0.8). Where it would cross the card's outline there is none (a window under
about 0.58 on its side; the least phone on its side, 640 x 360, draws a tune up to c⁴ at 0.62 and keeps it), as the words
where they do not fit. The piano's touch box ends where ▴'s begins, so the drawn keys stand 16 dp apart (8 in the drawing)
and a finger is never in both. "Everything" leaves an empty slot: the beat and the speed are the metronome's
(`MetronomeSettings`) and stay, as a new slot has them (the spec's call 8). No undo, at the spec's word: the drawer is the
guard. The final review of stage 2 added three things. Down the part, the key keeps its box in the part and clear of the
clef's foot (`PageGeometry.binDown`): a window on its side under about 0.55, where it touched the clef and the strip, has
none. The drawer's lines speak words, as TalkBack on a phone before Android 14 may have no name for 🪈. And Erase ends a key
held and puts the writers' carets at the end, so no path closes the drawer with the tune as it was.

The first screen in motion (since stage 3 of 2026-12-10; spec "Play (upright)", "Listen to me (upright)", "After a run";
plan, Task 9). Upright a run is the first screen: `FluteContent` shows it whatever screen was open (a run begun on its side
over writing comes upright on the page), and `FirstScreen` and `FlutePage` draw the same page at the same size, each part
where it stood, from `state.isRunning`. The run's words stand in the knob's and the tab's row, which are gone until the
run ends (`WordsRow`, below; they faded and did nothing in their places from stage 3 until 2026-12-11), and one wide red Stop stands where Play and Listen to me
were (`StopRow`, the Play row's height and shadow), the phone's Back with it. On the page the names come into their room,
the speed's animal walks the flute's staff (`FirstScreen` builds it, as `TuneAndKeys` did), the lit step stands on its rectangle, the count-in's
stones stand, and nothing opens writing: no tap on the page, the lines, a step or the hint, and the piano's half says
nothing (a swipe still scrolls). In Play of a tune with a piano the corner pictures are the nap keys (`PartCorner`'s key,
40 dp, 48 to the touch, white, gray with 💤 asleep): the flute's round its picture's middle, the piano's 5 dp over the band's
middle (`PIANO_KEY_LIFT`; 4 until the final review of stage 3, which left a crowded piano's clef 0.4 dp short of its air on
an A55), so its shadow and the corner's air stay clear of the piano's clef, its top in the flute's half
left of the first step, where nothing is drawn; it is drawn after the piano's half, so its lower edge takes its own taps.
With the piano folded (since 2026-12-17) the piano's key is the strip's picture, round the picture's middle, and the flute's
stands at its part's top left as beside an open piano (the spec's calls 5 and 12); the glimpse fades with a sleeping piano,
and ▾ and ▴ are not shown while a tune runs, ▾'s room kept, so a run keeps the fold it started with and nothing moves.
The page's swipe moves the flute's row through a hold of its own (`PageSwipe`, since 2026-12-12, the user: "button is often
unresponsive during the play"): every scroll goes to the row at the asked priority, so a swipe still takes the row from a
slide once it moves, but while the tune runs it says the row scrolls only while the swipe itself moves it. Handed the row's
own state, it took a finger's down whenever the row moved, to stop it, before a key on the page saw the down (Compose does
so for a moving scrollable): the animal's slide of every click, 220 ms a beat, left the keys dead for that long, and the
lost tap was taken as a drag of the row. At rest it says what the row says, so a finger on the page still stops a fling of
the row and that tap opens no writing. Moving the keys out from under the swipe was weighed and not taken: by Compose's hit
test, read in its source and not measured, a key's 48 dp to the touch, a 40 dp key stretched, would go to a sibling under it
that is hit outright.
The band between the parts holds the divider alone. Listen to me has no piano (the microphone must not hear one; the user:
"piano would make listen checks very hard"): a tune with one runs on a flute-only tune's page, the flute's part at that size
and place, with no corner picture, no divider and no key (`FluteUiState.showsPiano`, which `FirstScreen`'s sizes and
`FlutePage` read, and since 2026-12-17 `pageHasPiano`, which is false in Listen to me and leaves out the folded strip too; since 2026-12-11, the user, shown it: "listen to me does not have piano, only flute is on that view").
So the part grows a little and moves to the middle as Listen to me starts on such a tune, and goes back at Stop; from stage
3 until then it kept its duet place over an empty half, and its corner stood awake, a nap of Play's hidden there.

The words (since 2026-12-11; the user, shown the screens of that morning: "distribute empty space here, maybe text can be
bigger so player can read it easier", "'get ready' is oddly positioned, player will not see it or will be confused", then
"on listen view feedback message is the most important, all attention should be on that and next note"; true-size drawings
of the top row, then "looks good, build it"). Play's "🪈 Get ready: B4", Listen to me's lines, the ended run's words ("🐢 Try a
slower speed" and the others, until Stop) and a refused file's stand in one place, the row over the page where the knob and
the tab stand at rest (`FirstScreen`'s `WordsRow`, `PageGeometry.ROW` tall since stage 5, `SPEED_ROW` before): the row's whole width, up to 28 sp,
shrinking to the words' floor, on at most two lines broken evenly (`LineBreak.Heading`), centered, in the text's color. The
eye reads them and drops to the next note, and nothing covers the hops of the count-in. The knob and the tab are gone from
a run's start to its end, so no faded control sits beside the words; a refused file's words cover them until the next tap,
which still does what it does. It is one call whose words change (`runningLine`, `AnnouncedLine` with `sayOnArrival`): a
screen reader is told "Get ready" as the run comes, each change after it, and a refusal as it comes. Turned down on the way:
the words under the flute's names (they shrank the music on the A55 and the least tab, where the page has no spare room) and
over the page as an overlay (it covers the animal's hops). Until that day the line stood under the flute's names, in a duet
on the band right of the piano's key where the divider stepped aside, and the ended run's words from stage 3 were a line of
their own under the tab (`EndedLine`, on a white band over the staff's top that cut a high tune's stems and hid the animal).
Listen to me draws no fingering since the same day (the user: "fingering on these screen does not help player, first it's
very close to note names and current record what has been heard, second player during the play don't have enough time to
process that image"): the run follows the beat and does not wait for the right note. From 2026-11-18 the wanted note's
fingering stood under the names after a wrong note, the line under it (`ListenUnder`, the room under the stage before stage 3).

After a run its marks
and the bubbles of the notes heard instead stay in their row, with no names, and the staff stays where the run left it
until the tune changes ("The staff keeps its place"; `LetGoPlace`'s `ended`). On its side the run is the first screen in
motion too since stage 5 ("Sideways", "The first screen on its side"); until then it was its own screen, with the picture
keys over Stop.

Load (since 2026-12-11, stage 6 of the redesign; spec "Load: the drawer, the website, the file"; plan Tasks 19 to 21; the
user: "build stage 6 load by spec description and with web, review is less important than this feature"). The tune's tab
has two halves since then, each `TuneTabWidth` (80 dp) wide, 160 dp in all, the mockup's: the open slot's number with ▾
(the slot drawer; a sweet until 2026-12-12, `SONGBOOK.md`, "The slots' numbers") and 📂 at 26 dp, two smaller than the sweet was, split by a 2 dp line in the card's border color, 10 dp short
of the tab's top and foot (the mockup's `.div6`). Each half takes the tab's whole height to the touch, its foot too, and is
a button of its own to a screen reader: "Book 3, tap to choose another" and "Bring in a tune" / "Učitaj pjesmicu"
(`flute_load_button`). On its side the tab is the same row's, in the page's column (stage 5's ruling R4: the spec's "the
slot and 📂 as one pill in the column" is the tab itself there). A tap on 📂 is `openLoad` (as `openSlots`: a run, a held
key, a waiting ♯♭ or ⌒ and the sticker face end first) and the Load drawer (`LoadDrawer.kt`, the app's `BottomDrawer`, as
the slot drawer) rises over the screen: one line, "🎵 The new tune goes into" and the open slot's number after it (`SlotNumber`
at 24 dp, the sweet's size until 2026-12-12)
(Claude's addition in the spec: she knows before she chooses where the tune will land; 19 dp semibold in the muted color,
the mockup's, one line shrinking to `WordFloor`; a screen reader hears one sentence, "The new tune goes into Book 3",
`flute_load_line_spoken`), and two tiles side by side, 132 dp tall (less where the room under the scrim's 48 dp would not
hold them, two apps side by side on a phone on its side: they take what the line leaves, the line measured as the phone
draws it; the final review of 2026-12-11 found it counted at 1.2 times the sweet's size, an emoji's line being about 1.37),
12 dp apart upright and `SidewaysGeometry.MARGIN` on its side, each a raised button (`ChunkyButton`: the plain raised fill,
the ink outline and its 4 dp shadow, as the slot drawer's covers, with the mockup's `.tile2` corners, 26 dp; the build's
first tiles, in the card's colors with its pale border and no shadow, looked like places that cannot be pressed, and the
final review of 2026-12-11 found the mockup draws them raised), its emoji at 44 dp over its words (`titleMedium`'s size in
dp, up to two lines, shrinking to `WordFloor`), a button named by its words: 🌍 "Tunes on the website" / "Pjesmice na webu" and 📂 "A file on the phone" /
"Datoteka s mobitela" (the Croatian Claude's, at the hand-over for the user's yes; a colon in the line's "ide ovdje:" so the
mark after it needs no case; the spoken line has its own words since 2026-12-12, "Nova pjesmica ide u pjesmicu 3"). Its name, said as it opens and never drawn, is the 📂's words. A tile is `pickLoad`,
which closes the drawer and logs `flute.load_pick` and answers that it acted; then the screen does what it picked, only then, so a second tap in the same
frame opens nothing (`LoadWays.kt`, `rememberLoadWays`): 🌍 opens the website's tunes page in the app's language (`credits_library_url`, `/tunes/` in English,
each other language's own, `/hr/tunes/` and, since 2026-12-18, `/es/`, `/it/`, `/de/` and `/fr/tunes/`) in the phone's default browser, not a Custom Tab (`openInBrowser`), and logs `flute.library_open` with
`opened`, false on a phone with no browser, where nothing more happens; 📂 opens Android's own file picker
(`MainActivity`'s `OpenDocument`, every type, through `pickAnyFile`, handed down as `onOpenFile`). Back, a swipe down and the
scrim close it with nothing changed (`flute.load_close`, never `shelf_close`). Whatever comes back, a file picked or a
download opened with the app, goes the way every file goes, into the open slot (`SONGBOOK.md`, "A tune from a file"): into
the slot open when 📂 was tapped, even after the app went to the background for the picker; a picker backed out of changes
nothing. The app has no internet permission and gains none; once the browser is open the app controls nothing. The credits
lost their two buttons the same day (`ui/CLAUDE.md`): this drawer is a child's screen that leads to the web, which stage 2's
rule forbade while the Teacher Approved review is open; the user put the feature first, and the outward texts that say
otherwise (the privacy policy, Play's declarations' notes, the website's FAQ and guide) change at the release that carries
it (`docs/release/next-release.md`).

The writing screen, upright (since 2026-12-10; spec "The writing screen (upright)"; plan, Task 4; `FluteWriting.kt`'s
`WritingScreen`): a top row, the first screen's since stage 5 (`PageGeometry.ROW`, 67 dp; a finger tall, 48, with a 14 dp gap
under it before), with the instrument tabs (`InstrumentTabs`, "Writing the piano") standing on the card at its start, so the
card stands where the first screen's page does and nothing moves as writing opens, and ✓ OK at its end (`OkPill`: "OK" /
"U redu", to a screen reader "Done writing" / "Gotovo s pisanjem", green, 48 tall, its word 20 dp at every text size since
stage 5, the user at its fourth drawing: "uredu here looks very big" (20 sp before, 40 dp at twice the text), shrinking to
`WordFloor` only where the row is too narrow, both 20 dp inside the tab's sides); the box (`WritingBox`, the released 257 dp at every height, call 6,
"Octaves"), with the writing staff or, under 🎹, the piano's stage, its block centered in all the box ("The stage" of the
piano); and the keys under it, which take what the box leaves (since stage 4, 2026-12-11, "Octaves": the pills 48, the
tools 58 and the letters the rest, 89 dp on the least tab and 122 on an A55 since stage 5, 94 and 127 at stage 4). No Play row, no knob (writing counts at 130
whatever it says) and no book. ✓ OK and the phone's Back go back to the first screen (`closeWriting`, `flute.write_ok`
how ok or back), and drop what waits as leaving the tab does (`dropWaiting`, reasons `ok` and `back`). Below its least,
587 dp (`WritingKeysGeometry`: the 390 the screen spends and the keys' least, 197; 582 at stage 4; `WritingFitsHeight`, 574
with 40 dp pills, until stage 4), the screen scrolls; on a tablet the letters are never taller than twice their width ("Tablets").

The writing staff, the stage (the user's canvas of 2026-11-02, boards `Flute*.dc.html`, then changed by the user the
same evening) holds `TuneStaff`, with the speed knob over its top left (described after this
paragraph) and the book button under its clef (`SONGBOOK.md`): the staff and, under each note in the place the canvas gave
the fingering, its name (`NameRow` / `StepPill`, `StaffGeometry.NAMES_TOP`): a pill in its letter's
color as wide as the note's room on the staff less a 3 dp gap, the name in the first beat's room
under the head, a gray 💤 pill for a rest, no pill for a breath, the bar line drawn through the
names too. Since 2026-11-25 (the user's pick "3", above) a step has one pill across all its pieces, the bar lines it
crosses drawn through it and the name once at its start, so one key held once reads as one note. Until then it had a
pill per piece, tied under them. A ⌒ tie between two presses kept its two pills and the muted arc between them until
the evening of the same day; since then it is the one note its run is written as, one pill ("Sixteenths and ties drawn
as one note" above).
Eighths in one beat group are beamed (`BeamLayer`, `StaffBeams.kt`, a layer over the row like the slurs, sharing
`RowLayer`), and a beamed piece draws no flag. The beam is 8 dp thick and hangs from the stems' tops
(`StaffGeometry.beamLine`). It runs through the higher end's top and slants with its notes by at most a staff space,
and lies flat at the highest top where a note between would stand above that line. So the group's highest note keeps
its 50 dp stem, the others grow up to the beam (drawn with it), and nothing reaches higher than today's stems. Each step is one `LazyRow` item holding its notes and
its names, so they line up and scroll as one (the user: "align note names with the notes, left to
right"), and the held step's band covers both ("a yellow rectangle covering notes and names at the
same time"). That replaced, the same evening, a 96 dp single-name bubble and then a separate line
of pills (`TuneLine`, deleted); the hold dots and, on this tab, the fingering are gone, and
the state's `shown` field, drawn by nothing since, went on 2026-11-10. A screen reader reads the row ("Your tune, N notes") and
each step once ("G4, 2 beats", "Breathe here"). `TuneStaff` draws a real five-line staff from `StaffGeometry` (pure
Kotlin, in dp: lines 18 apart, three quarters of the canvas's 24, to leave room for the bubble and
for the stems, a note step 9, `StaffNotes.positionOf` for the height, every stem up on the right
of the head as the user asked, ledger lines from `StaffNotes.ledgerLinesFor`): the treble clef (since 2026-11-24 the
music font's, in full ink at x 0, `ui/common/MusicSymbols`; until then a faint hand-drawn clef, gone from the code since the notes game took the font's the same day)
and the time signature fixed at the left (its figures centered at x 47.8, halfway between the clef and the notes' row, since the evening of 2026-11-24: at
x 50 that day a note scrolled to the row's left edge sat 0.2 dp from the 4; 48 before),
then a `LazyRow` of the `Bars.write` marks, each a `Spacer` that draws itself in a dp-scaled
`drawBehind` (a step's width is its pieces' `slotWidth`, 29 dp a beat; a bar line 10, a breath 18). Each note is drawn as printed music draws it, since
2026-11-24 in the music font's symbols (`ui/common/MusicSymbols`; spec `2026-11-24-flute-staff-music-symbols-design.md`),
and since 2026-11-30 wholly in the staff's ink, like paper (spec `2026-11-30-flute-notes-like-paper-design.md`): a filled head
(sixteenth, eighth, dotted eighth, quarter, dotted quarter), an open head (half, dotted half, whole) with the card in its
hollow, a stem, an eighth's flag, the dotted eighth's, the dotted quarter's and the dotted half's dot (moved up off a line), the beams, the ties, a
note's own ♯ ♭ ♮ and the rests are all the theme's text color, the font's own shapes with no letter's color and no edge; no
letter in a head (the line under it names the note); no stem for a whole note; a rest over its gray 💤 pill. A letter's color
is its name's: the pill under the note, the heard bubbles, the keys. The look changed five times in a month, each time at the
user's word. On 2026-11-02: "same color as the note name, shape by the rules" (tilted ovals, the stem, flag, dot and tie in
the note's color, the rests in `mutedText`). On 2026-11-24, the user's pick A2: ink as a book prints it with the letter's
color only in the heads, inside a thin ink edge so a yellow e¹ stayed visible. On 2026-11-28, "drop black color completly":
every part of a note in a stronger shade of its letter's color, one set by day and one at night (the values are in
`2026-11-28-flute-notes-own-color-design.md` and in commit `470ea64`), a beam cut into its notes' colors, and the yellow
ring below in place of a yellow disc. On 2026-11-30, "like paper", after the user weighed both looks on the app's own
pictures: the staff is the picture the child's book and her solfeggio lessons show, a colored head names the letter without
the line or space being read, and ink reads about 15 to 1 on the card where the shades reached 3.5. The same evening the
user asked for the current note "with same color as note name and buttons are, keep yellow ring on note number as-is":
of four drawn at true size (the pill's own color with or without the staff's ring, a stronger shade with the ring, the
pill's color inside an ink edge) the user picked the stronger shade with the ring ("go with c"; spec
`2026-11-30-flute-current-note-color-design.md`). So the note in the yellow ring (playing, the animal's, held or chosen)
had its head, stem, flag, dot, own sign and ties in 28 November's shade of its letter's color (`FluteColors.litNote`;
the pill's own yellow E cannot be read on white), the color going with the ring; its beam, which its neighbors share,
stayed ink, and a current rest or breath was ink in its ring. On 2026-12-01 the user asked for version 2.0.2's colors,
the notes kept black and white: the current note took its letter's own color, the pill's (`NoteLetterColors`,
in both themes, as 2.0.2 drew every note), and the stronger shades left the code (git `6a2e839f` has them). The same day
the user asked for colors "plaful and enaging with good contrast on black and white" and, from the app's own pictures,
picked Rainbow for every note color in the app, the pills' and this note's alike (spec
`2026-12-01-note-colors-rainbow-design.md`): a held or ringed E was gold from then and stood out from its yellow, as it
does on the lit rectangle since 2026-12-12 (the color goes with the rectangle; the beam stays ink, a current rest or breath
is ink on it). Do not color
any other note, change these colors or add a switch for it without the user's word. A breath is the comma with 😮‍💨 over the staff; ties go under the heads.

**The lit rectangle** (since 2026-12-12; the user: "I dont like yellow ring on notes name, I whould like rather to create
yellow rectangle that will at same time higlight note in notes lines and note name ... it should be in background so it
does not overlap adjundant note names"). The step at `litIndex` (playing, the animal's, held), at `selectedIndex` and at
`heldIndex` stands on one yellow rectangle (`drawLitBand`): the step's own room in width, from 6 dp over the top line (or
16 dp over a head higher than that, `StaffGeometry.litTop`) down to 6 dp under its name pill, so the marks under the staff
and the loudness line stand inside it (with no names row, a duet on its side, 6 dp under the bottom line, 16 under a lower
head or 6 under the step's own staccato, accent or tenuto, `litBottom`, and not lower for the loudness line, which is a line
of its own there: the review of the same day found a loudness mark anywhere in the tune hanging every lit step's yellow
22 dp into the empty room under the staff), its corners 7 dp. The step is drawn under its neighbors (`zIndex(-1)`, its name pill with it), so the rectangle stops at
their room and never covers a name, a head or a bar line beside it. It is solid, `FluteColors.litBand`: by day `#FFF2BB`,
the held band's `Sun` at 0.35 on the white card made solid; at night `#504200`, a dark gold at `Sun`'s hue, where the held
band's `Sun` at 0.15 on the navy card was a gray (`#444348`, chroma 0.008). The night's was weighed on the app's pictures
against that gray and a brighter gold `#5F4D00`: every Rainbow letter is as light as the others (luminance 0.27), so a
yellow light enough to look bright drops the playing note to 2.5 to 1 and under; the dark gold keeps 3.0, 1.44 to the card,
and the lines 9.2 on it (`ThemeContrastTest`). The staff's five lines are drawn under the steps, so the rectangle draws its
own five again over itself, in the ink; a ledger line, the heads and the marks are the step's and come after it. A chosen
breath, which has no name, has a rectangle its slot wide from over its face to just under the staff, and is drawn under
its neighbors too when chosen (the review: a flag reaching 1.6 dp past the step before was cut by it). A long note sliding
out at the row's left is cut at the edge with its name (`StaffGeometry.litShare` hides a lit head that would stand there
as a sliver); nothing fades. The name pills, flute and piano writing alike, have corners of 7 dp since the same day
(`PILL_RADIUS`; 13 before: the square pills a throwaway build showed on 2026-12-11, which the user liked). Picked from the
emulator's pictures of four looks (A this one, B a stronger yellow, C A with the ring kept) and of three night colors
(`.superpowers/brainstorm/lit-rect-2026-12-12/`): the user's "go with your recommendation A" and "looks good, go". Not
changed: which step is lit, the note colors. (The piano's yellow went on 2026-12-15, the ring round a chosen piano pill with
the piano's writing stage taking the rectangle, "Writing the piano", and Play's thin ring on the sounding heads with Play's
piano taking it too, "The piano in Play".) The notes and
Fingers tabs' pills followed the same evening (the user's pick A of three drawn on the emulator,
`.superpowers/brainstorm/25437-1797077635/`): the corner is one share of the pill's height, `ui/common/NamePill` (7 on the
flute's 36), which `PILL_RADIUS` reads; a flat 7 dp on their shorter pills (B) and keeping them round (C) were not picked.

What it took the place of. The step at `litIndex` had a yellow ring per head (2026-11-28 to 2026-12-12, a disc before), the
one at `heldIndex` also a yellow band across its room (the theme's `heldBand`: `Sun` at 0.35 by day and at night 0.2 from
the evening of 2026-11-30, 0.15 from 2026-12-01), drawn under its neighbors so the ring never covered the head beside it.
Its name pill had a yellow ring round it, a little outside, which the names beside it covered; on 2026-12-11
the user asked for it in front of them ("keep yellow border in front of adjencentant note names"), and a layer drew the
ring's parts past the step's room again over the row, kept off a bar line beside it (the review of the same day found it
covering half of one at 0.8 and all of one at 0.62). The same day, shown the pictures, the user asked for another way
("maybe change black border to yellow") and picked it (`flute-lit-name.html`, B), in the yellow (`Sun`) over lime, white
and blue (`flute-lit-color.html`: every note color has the luminance 0.27, so an outline's contrast is one number against
all of them, and yellow is the app's "now" and the head's ring): the lit or chosen pill's outline is `Sun` in place of
the ink, the same 3 dp, and nothing yellow stands outside the pill, so the names and a bar line beside it keep their look
(`StepPill`, `LitPillDrawTest`), until the rectangle took its place the next day. A ring round the pill is not to come
back, nor a ring round the heads. The held step grows in place because its length in `tune` is updated as it
grows. Text on the staff (the time signature, the emoji) is measured at a fixed dp size, so it
stays in the staff at any font scale. The staff with its names is `TuneStaffHeight` (241 dp, the staff 175) at every tune, so
the keys never move; c³'s stem (87 dp above the top line) may reach 12 dp into the stage's padding
and c¹'s tie and its yellow (with no names row; its ring until 2026-12-12) 8 dp into the gap above the names, which `StaffGeometryTest` checks for
every height; with the names the stage fits a 412 x 915 phone without scrolling. The tab needs 618 dp
upright since 2026-11-19 (610 for a day, with smaller pills) (`FitsHeight` in `FluteScreen.kt`, `RunningFitsHeight` since 2026-12-10: the stage, the pills and two key rows, the Play row, their
gaps and the column's padding; until 2026-12-10 what a phone had over it went to the staff's box first, up to 63 dp; the writing
screen's least is 582 since stage 4 of 2026-12-11, `WritingKeysGeometry`, 574 from 2026-12-10, its box 257 at every height, "Octaves"), 642
before (three key rows; 628 while the black keys scrolled in rows of their own, 2026-11-16 to 17, "Sharps and flats"),
and whatever a phone has over that goes over and under the keys, so that Stop
stands where Play was; under it the keys keep their least height and the tab scrolls. Until 2026-11-10
`FitsHeight` counted 664, so the user's Galaxy A55, whose three navigation buttons leave the tab 653 dp
(the emulator's Medium Phone leaves 709), was laid out as a phone too short: the blocks at their least
gaps, the spare height under the Play row and Stop 100 dp over Play's place. Where the
drawing differs from the canvas: `.superpowers/design/flute-assistant-screens/README.md`. Sound:
the flute a child picked by ear (since 2026-11-30, built to 2026-12-01): FluidSynth's playing of the flute of a
soundfont, MuseScore General (MIT; credited in `NOTICE` and in the app's credits, its notice in the app as
`assets/flute/LICENSE.txt`), with the room FluidSynth's reverb puts it in. How it came to this: the first voice was a
sine with a soft second and third harmonic (`FluteTimbre`, to 2.0.2). A child heard h1 as wrong in it (its pitch was
right) and the user asked for flute tones wherever a note plays, so from 2026-11-28 the voice was a recorded flute,
the University of Iowa's and then Ixox Flute (2026-11-30), each cut and tuned by measure through a dozen listening
files, and each short of a flute to the ear: on 2026-11-30 the user: "child confirmed play sounds are horrible,
version 2.0.2 tones were way better than all these attempts". He proposed a soundfont played by FluidSynth. Of one
pair of files, Twinkle in 2.0.2's tone (A) and in the soundfont's flute (B), the child chose B ("go with B child likes
it"), heard it over the whole range in Ode to Joy ("she likes ode-B"), and at the gate before the rest was built heard
the app's own playing of both tunes beside FluidSynth's ("she says it's the same flute"). What to keep from it: the
voice is judged by the child's ear, on one pair of files, never by a measure (every voice a measure picked lost), and
a change to the files or the player is held to FluidSynth's own playing (`FluidSynthGoldenTest`) so it cannot drift
from what she picked without a test saying so. Design and reasons in full:
`docs/superpowers/specs/2026-11-30-flute-soundfont-voice-design.md` (local); the listening files:
`.superpowers/listen/flute-soundfont-2026-11-30/` (`-B` FluidSynth's, `-app` the app's).

The app has no FluidSynth in it (the user's "option 1"). `tools/FluteSamples.java` runs FluidSynth 2.6.3 once, on the
laptop, over the pinned soundfont (its SHA-256 is checked; 40 MB, never committed) with every setting that shapes the
sound given: thirteen notes (61, 64, 67, 70, 72, 74, 77, 80, 83, 86, 89, 92, 95): a file for each of the soundfont's nine
recordings, two for the one that serves C5 to E♭5 and four for the top one, which serves C♯6 to C7, so that no note
is more than a semitone from its file; each rendered with the reverb and without it, at 48 kHz, velocity 100, summed to mono. `notes.txt`
names the notes each file plays (a semitone up or down at the most), and a note plays from the file that names it,
never from the nearest, which may be of another recording (`FluteSamples.note`; a note no file names is an
`IOException`). The tool cuts each render into three parts, in one WAV (16-bit; 4.2 MB in all, and 1.5 MB of steady
notes beside them, below):

- The start, from 15 ms before the tone. The files of C♯4 and E4 (C4 to F4) take 190 ms and more to come up, and a
  quick tap is a sixteenth, 125 ms: they start later in their swell, over a 30 ms fade, so every note is within 3 dB
  of its level in 80 ms (`every note speaks at once`). The child heard this at the gate and found no difference.
- The held loop, 0.4 to 1.5 s, the earliest whose ends match as well as the best does and whose pitch is the note's,
  its last 50 ms crossfaded into the 50 ms before it.
- The room's tail: the room alone after the key is let go (the render with the reverb less the one without), to its
  last moment 50 dB under the note, 1.3 to 1.9 s. It holds none of the note itself.

The pitch is what the tuner hears: the tool measures with a step-for-step copy of `YinPitchDetector.forFlute` and
writes the mean, and it takes the slow drift out of each render first (the soundfont's D5 recording sits 10 cents
lower from its second second on; the 5 Hz waver, which is the flute's, stays, up to 16.5 cents in one of the tuner's
windows, where the tests allow 18). `SampleVoice` reads a file at the rate that lands it on the pitch asked for at the output's rate, with a
four-point Hermite interpolation, so a file is resampled once and never corrected: the tuner reads every note within
1.5 cents on average (`assertEveryNoteInTune`; worst 1.24). `notes.txt` also holds the gain to the loudness of a sine,
the release's rate (measured on the render without the reverb, about 200 dB a second), the tail's gain, and how loud
each note's room is against its file's (FluidSynth's reverb answers each note differently: E5's room is 8 dB over
F5's, from whose file it plays). The level is the app's own, and no voice changed it: a held note at -9.4 dBFS, every
note as loud as the next.

The steady note (2026-12-01). The soundfont's flutist plays with vibrato, and the soundfont repeats a quarter second
of it for as long as a note is held: held, a note's loudness moves by 3 dB (c1) to 11 dB (e1) and its pitch by some 20
cents, four times a second, from half a second in. In a tune it is the flute, and the child chose it so ("tunes sounds
good now", the user's phone test); the tuner's note lasts two seconds and is what a child tunes to, and there the user
heard it at once: "it does not produce steady c1 ... it's like have amplitudes". Leveling the note's loudness and
pitch as it plays was measured and dropped: every overtone swells and fades in its own time (e1's first and second
against each other), so with the whole level and the pitch flat the overtones still moved by 7 to 13 dB, a tone that
pulses. So the tool builds the held part anew, into `<midi>-steady.wav` beside each file (`steady` in the tool): the
file's own start, sample for sample for just under 80 ms after its tone begins, its pitch then brought to the note's;
from 160 ms a crossing of 60 ms into a held part in which every overtone up to 16 kHz is at exactly its own pitch,
from the phase it has in the start at that moment (so the two cross with no dip), with the flute's breath (what is
left of the loop when its overtones are taken out, 29 to 46 dB under the note) at one level. The pitch does not move
at all. An overtone's level does, gently: it is its mean over the loop and, on that, a part of its own coming and
going round the loop, the part that moves the whole note by 1 dB (c1 keeps 0.28 of the movement, e1 0.11; its
seventh overtone, which the flute's own takes from 35 dB under to 2, moves by 4). That is the second thing by ear.
The first build held every overtone at its mean, quite still (the user's pick on the Mac against 2.0.2's tone: "go
with B"), and on the phone it was "better, though it sound as boat siren, color of tones is still not spot on":
nothing was wrong with the color, which was the loop's own on average, but a low note's overtones held all at once
at their means are as rich as a horn's, where the flute's come and go; and the Mac's speakers carry c1's lowest tone,
which the phone's do not, so there the overtones are the note. Of two more, on the phone's own speaker (1: still, and
softer in color, 3 dB an overtone; 2: the flute's color, alive, as above), the user picked 2. Its loop is as long
as the file's (one round of the overtones' coming and going) to a whole number of periods. It is as loud as the
file's loop, plays at the file's pitch and gain, and rings the file's room; `notes.txt` gives its loop. Measured in
the app: its level moves by 0.9 to 1.2 dB on every note, an overtone by 4.2 dB at the most, and the tuner reads
every window of every note within 0.04 cents (the flute's own: 3 to 11 dB, up to 35 dB, and 16.5 cents); its c1
matches the file the user picked, each overtone's level within 0.2 dB and its movement within 0.1
(`.superpowers/listen/tuner-steady-2026-12-01/`, `tuner-2.wav`). `ToneCommand.On(steady = true)` asks for it: the tuner's note and the notes game's
(`AudioTrackReferenceTonePlayer`, whose test listens to what it plays). The keys and Play never do, and their stream
does not even read the steady notes, so one that cannot be read never silences a key. A note joined to a steady one
would be steady too (nothing joins one). The tool stops, with nothing written, if a steady note's level does not
move by its 1 dB, if its pitch is off, if it steps at its crossing or at its loop's seam, or if it stands over the
ceiling; `a steady note holds its pitch and moves gently` holds the pitch and the 1 dB in the app (frozen, or wavering
as the flute's own, it fails); `no click and no dip where a steady note crosses into its steady part` and `no click where a steady note goes
round its loop` hold the two joins in the app (both fail on a steady note built out of step: tried).

`SustainedToneSynth` plays it as FluidSynth does. A note goes round its loop while its key is held. Let go, it plays on
down the soundfont's own release while its room comes in (by one less the release, so the room neither doubles nor
dips), as loud as the note has lately been (its power over some 150 ms, up to twice the held level: a quick tap leaves
a quiet room, a note let go in its first, louder half second a fuller one), and the room rings out by itself. Two
copies of a note are never crossfaded into one another (the first draft did, and where they met out of step the level
fell by 9 dB). A new note starts at once over the rooms that ring, four at the most, the one that has rung longest beyond that
fading in 20 ms (rooms are counted from when they began to ring: the note at the end of a slur, whose line is older
than the rooms of the files it left, is the newest of them, where the review of 2026-12-01 found it faded out first;
and there are sixteen lines, so a line that is fading is never cut where it stands for a key, a palm across every key
included). A key pressed over a held key lets the held note go with its first 12 dB taken in 15 ms: the short dip that
tells it from a join ("Legato"), which the soundfont's own release would not make. A glide (a joined note) plays the
same file on at the new pitch, or brings the next file in from its loop over 30 ms, equal-power, while the old one
goes, and the room of the file left rings on; a glide asked for while one still crosses over waits for it to end, so
the file going is never dropped mid-crossfade (Play's shortest step is longer than that; the same review). `hush()` fades everything that sounds in 120 ms (`HUSH_MS`), for where
the app must be quiet at once: Listen to me's start (`FluteTonePlayer.hush()`: the microphone must not take a room
for the child) and the player closing; a note's own end never hushes. A note may be given its length
(`noteOn(…, lengthMs)`): it then lets itself go, to the sample as a key let go would, which is how the tuner's note
and the notes game's are played. What it renders goes through the metronome's limiter (`audio/SoftLimiter.kt`): a held
note stays under its knee, 0.9, and is as its file has it; a note over rooms and a glide's two notes never pass full
scale. Pure Kotlin, nothing allocated while it renders.

`ToneStream` puts it on an output: an URGENT_AUDIO thread like the metronome's (float PCM, low latency, media
attributes, no audio focus) reads every file before its track opens, takes what is asked of the voice from a
lock-free queue before each block (`ToneCommand`; the thread's own queue, made as the stream opens, since 2026-12-02:
with one for the stream a thread that was closing could take the note sent to the stream opened after it, the tab left
and come back to with a key pressed, and play a blip of it), writes silence while nothing sounds and every block in full
(`writeFully` in `audio/WriteFully.kt`, which the metronome's loop uses too, retried through a route rebuild so a
sustained tone never skips samples). `AudioTrackFluteTonePlayer` (`FluteTonePlayer`) keeps one open while the tab
shows; `AudioTrackReferenceTonePlayer` (the tuner's note and the notes game's) has one that the first note opens and
that closes itself when it has had nothing to play for two seconds; it reads the files when it is made, off the
caller's thread (`ToneStream.preload`), so its first note waits only for its track. It logs `tone.track_open`, `tone.track_closed`
and `tone.error` (`reason=load_failed` when the notes cannot be read; since 2026-12-08 `reason=piano_load_failed` when the
piano's cannot, "The piano in Play"), the other stream the same under `reference.`.
How soon a key is heard is the part of the track's buffer in use: the thread's blocking writes keep it full, so a
block is heard once all of it has played. Since 2026-12-02 (the review of that day, the user's "ok") a stream uses
three blocks of it and takes a block more whenever the track ran dry, up to the whole (`audio/BufferTuner`,
`LowLatencyStream`, the metronome's track the same; `tone.track_open`'s `bufferFrames` against its `capacityFrames`).
It used the whole before, twice the system's minimum: 7680 frames on the phone the app is tested on, where three blocks
are 3072. Measured on that phone the same day, with nobody to listen (a rig: the keys' own player, a press timed by the
clock and its sound by the microphone's, `.superpowers/dsp-phone-check-2026-12-02/`): a key is heard 155 ms after it
is asked for with three blocks (146 to 164, sixteen presses) and 249 ms with the whole buffer (240 to 261), 93 ms
sooner. No track ran dry: the keys for 92 s, the metronome for 50 s alone and under the keys and the tuner's note, the
microphone's engine working beside them, and in the app itself the metronome for 47 s and the flute tab's stream three
times, every `track_closed` with `underruns=0` and `bufferFrames=3072`. A track that runs dry pops, and no ear has
listened for one yet: `tone.track_closed` says how often it did (`underruns`) and what the buffer grew to, and
`BufferTuner.START_BLOCKS` at 8, more than that phone's track holds, is the old delay again.
On `close()` the thread (`ToneRenderLoop`, the loop body kept pure Kotlin so the close path is unit-tested) hushes
what sounds and plays the track buffer out before it gives the track back, never
touches the command queue once retired (when the child leaves the tab and comes straight back the
successor thread is already serving the keys), and a new `open()` meanwhile starts its own track at
once, so two tracks overlap for the fade rather than the first press after coming back waiting for it.

Turned down, do not try again without a new reason. By the child's ear: every recorded flute cut by measure (Iowa's
soft set, a slow "hoo"; Ixox Flute, tongued, "horrible" in a tune). By measurement or license: Iowa's ff set (d2 to e2
crack to the upper octave) and its vibrato sets, VSCO 2 CE (12 pitches, slow sustains, noisy low notes), Philharmonia's
samples (not to be made available as samples). FluidSynth inside the app: the packaged library (`fluidsynth-kmp`
1.1.1: no pitch bend or controllers, so no ⌒ join; an output of its own; 9.4 MB of native code a phone; one library
not 16 KB aligned, which Play requires; nothing for the JVM tests) and a build of our own with the NDK (native code in
the build, 5 to 9 MB). Making the room in the app (FluidSynth's reverb is some 300 lines to port and would have to be
proven the same; the room cut from FluidSynth's own render cannot differ from it). A file for every note (10 MB, for a
semitone a soundfont shifts itself).

Turning the phone no longer closes the player: the Activity is not re-created (`configChanges`, see
"Sideways" below), so only leaving the tab, Home and what still re-creates the Activity do (the language change, and
a dark mode, text size or display size change in the phone's settings). `FluteViewModel` (Activity-scoped; specs:
`docs/superpowers/specs/2026-10-23-digital-flute-design.md`, rests and breaths
`docs/superpowers/specs/2026-11-02-flute-rest-and-breath-design.md`) opens the player in `enterTab()`
and closes it in `leaveTab()` (`FluteScreen`'s `LifecycleStartEffect`, so the first press is
never late and nothing plays off screen; a turn of the phone does neither, and Home or another tab
still logs `flute.stop reason=leave` for a tune that was running); `onKeyPressed(midi)` sounds the key at once
and appends it as a sixteenth (an eighth until 2026-11-25; not at the cap, where it only sounds), then grows
it while the key stays down at `Tune.growAtMs` (`HoldLength.nextChangeMs` since 2026-12-12, going round; the step's
length in `tune`, which the staff shows); `onKeyReleased(midi)` silences it and records the length the hold made from
`MonotonicClock` (`Tune.lengthOf`, the same rule, so the note never changes at lift-off), ignored
unless that key is the one held (the newest press wins; sliding off a key releases it); a key the
finger let go of and pressed again within `HOLD_REJOIN_MS` (60 ms), nothing else having happened
since (a new hold, a hold ended by another key, a breath, Play, the speed panel or leaving the tab,
or an erase all forget it), goes on with the same note from its first press, at the length the
whole hold has made and growing from there (`TuneWriter.press`, logged as `flute.rejoin`): since
2026-11-03, because a touch screen can report one hold as several pieces (its palm rejection
canceling a flat finger and starting it over, or a bounce), and each piece became an eighth note
of its own, the user's "bunch of short notes" when holding a key; a deliberate repeat of a note is
far slower than the window, and Android itself takes an up and a down under 40 ms for jitter
(Compose turns a system cancel into a release too, `FluteScreenTest` checks); the rest key went on
with its rest however long the pause from 2026-11-04 until 2026-12-13: on the user's phone a long
hold of the rest key still came out as many rests, the pieces further apart than the window, and more of the
rest key is only more of the same silence (two eighth rests are a quarter rest), so a press of it
while its rest is still the last thing done never starts a rest of its own: within the window the
gap counts as held, as for a note, past it the rest goes on from the length it has, the pause not
counted, and grows from there (a whole rest no further: a second rest takes a note or a breath
before it); since 2026-12-13 it keeps the window too, and past it adds a hold of its own to the
silence ("The length goes round"); a note past the window is a repeat, a new note;
`onKeyActivated(midi)` is the screen-reader path (one beat: a quarter note);
`onRestPressed` / `onRestReleased` / `onRestActivated` are the same for the rest key without a
sound (`restHeld`; a rest that takes over a held note silences it, since a note taking over a
note deliberately skips the note off), and `onBreath` ends a held key and appends a breath unless
the last step is one (a breath at the cap or after a breath adds nothing); `togglePlayback()`
plays the tune from the start at the metronome's tempo, each note for its length, lighting it
on the staff, on its name and on its key, silent for each rest's whole length (its symbol and
its pill's outline yellow, the rest key sunk: `restLit`) and straight past each breath, and
stops at once on the pill, on a key press, on `openSpeed()`, on `openSlots()` (`openShelf()` until 2026-12-10) or `openBook()` or on `eraseLast()`, which drops the
last step (the erase key repeats while held). The erase key (🧽, `EraseKey` in `FluteKeys.kt`) sinks while held and
repeats like a keyboard's backspace, but for a press that only drops what waits (a ⌒, a ♯♭ or the sticker face, since
2026-12-10): `eraseLast` answers false, and the hold stops there, at its first press or at a repeat, so the next press
erases; it came to the top row on 2026-11-04, at the user's "move erase
button to right of rest button and extend play / listen buttons" (it was a round 84 dp button at the
end of the Play row), and Play and Your turn share the Play row's width. It is faded and inert while the
tune is empty, and its gesture is attached only while it is enabled, so a hold that empties the tune
stops repeating and lets the key up.

The keys (`FluteKeys.kt`; since 2026-11-18 the octave pills, one row of letter keys and one of tools, "Octaves" below;
what follows is how they stood until then): the fifteen keys in three octave rows, highest on top, each in its
letter's color, a key sounding for as long as it is held (from 2026-11-16 to 17 the black keys stood in scrolling
rows of their own; since then the ♯♭ key beside c³ writes them, "Sharps and flats" below). At the end of the top
row, a clear gap
after c³, stand a 💤 rest key, a 😮‍💨 breath key and a 🧽 erase key, icon only (in that order since
2026-11-05, the user's "swap order of rest and breath button", the breath first before; the same day
each became one note key wide, standing over g², a² and h² with the row empty between c³ and them,
so a tool is never bigger than a note, the three read as one group apart from the notes and a slip
off c³ landed on nothing; before that they were two keys wide each and filled the row). The breath
and rest keys were asked for on 2026-11-02 in a brainstorm, not on the canvas. Since 2026-11-16 the ⌒ key stands
before them, over f², and since 2026-11-17 the ♯♭ key beside c³, over d², with one empty column left, so a slip
off c³ now lands on ♯♭ ("Sharps and flats").

The speed knob and its panel (the user's pick of 2026-11-03 from three mockups, spec
`docs/superpowers/specs/2026-11-03-flute-speed-knob-design.md`; since 2026-12-10 upright, and since stage 5 of the redesign
(2026-12-11) on its side, the knob stands alone at the start of the first screen's speed row over the page, at rest only,
with no lift, plan call 9; what follows of its place over the staff is history, its numbers `KNOB_LIFT`, `knobTop` and
`knobClefAir` gone with the old screens on its side at stage 5): the tune plays at the metronome
tab's tempo and in its time signature, and the flute now shows and sets both. `SpeedKnob` is the
ring's knob moved to the staff, where printed music writes the tempo: a `ChunkyButton` in `Sun`,
`CircleShape`, `SpeedKnobSize` (54 dp) across with a 5 dp shadow, laid by `FluteContent` over `TuneStaff`'s
box at its top left, `KNOB_LIFT` (8 dp) above the box's top, in the stage's padding
(`StaffGeometry.knobTop`), clear of the clef (its tip is 65.8 dp down since the music font's clef of
2026-11-24; the drawn clef's stood a space over the top line, 57 dp,
the signature stands lower still, and `NOTES_CLIP`, also 57 dp, keeps every note, stem, ring and band
from running under the knob); nothing on the staff moved for it, and it shows on an empty tune too.
The lift is of 2026-11-10: until then the knob's top was the box's, the rule was that the badge may
touch the clef's tip, and the knob's own shadow, which nobody had counted, lay 2.8 dp over the tip,
which the user saw on their phone ("G clef overlaps with metronome button"). Now the shadow and the
badge end 5 dp short of the clef's line at every size the staff is drawn
(`StaffGeometry.knobClefAir`, `StaffGeometryTest`): where the staff is drawn smaller than at rest (a
tablet on its side, 0.91) the clef's tip comes up and the knob, which keeps its size, goes up as far,
the staff being centered in a taller card there. Since the evening of 2026-11-04 it carries two pictures: the tab bar's drum
(`AppTab.METRONOME.emoji`, `StaffGeometry.KNOB_DRUM`, 26 dp, `KNOB_DRUM_SHIFT` up and left of the
middle), which says what it opens, and in `AnimalBadge` at its lower right the animal of the speed
(`tempoBand(bpm).emoji`, `KNOB_BADGE_ANIMAL`, 19 dp, `facingRight`), which says how fast. Before that it
carried the animal alone at 26 sp, and with the flute now the first tab a child met that animal before
ever seeing the metronome. The user asked for a drum; a drum alone would hide the speed while the child
writes, though a held key was counted at it then (since 2026-11-17 at the writing pace) and each book has its own, so true-size mockups
(`.superpowers/brainstorm/*/content/knob-drum.html`, `knob-drum-v2.html`) went from the animal with a drum
badge, which the user liked with the two swapped, to this: "E" of the second page, because on the first
swap's white 24 dp badge the near-white rabbit disappeared, so the badge is `Sun` and `KNOB_BADGE` (29 dp)
across with a `KNOB_BADGE_EDGE` outline. Both emoji are sized in dp (`Emoji(size = …)`), so a large font
scale cannot push them out. The badge is the button's sibling, not its content, because `ChunkyButton`
clips to its disc and the badge reaches `KNOB_BADGE_OVERHANG` (3 dp) past the knob's box, to `NOTES_CLIP`
and no further (`StaffGeometryTest`); it has no gesture, so a tap on it goes through to
the knob, and it sinks with the knob through a shared `MutableInteractionSource` and `PressDepth`. The
emoji have no semantics, so `FluteScreenTest` checks them through the knob's pixels. Its bpm is `MetronomeUiState.config.bpm`, hoisted from `MainScreen`
through `FluteScreen` into `FluteContent`, so a change made on the metronome tab shows the
moment the child comes back; a screen reader hears "Speed: Rabbit, tap to change"
(`flute_speed_knob`), never a number. While the tune plays back the walking animal (below) hops once per click:
the playback loop itself adds one to `FluteUiState.beatPulse` on every click that falls inside the
step playing (the half beats `h` into it where `(start + h) % Pulse.halfBeatsPerClick == 0`: 2 in
x/4, 1 in x/8, 4 in x/2), timed from that step's own start, so a hop always lands with its note
(the first with the first note; in 6/8 a click is an eighth) and never drifts from the sound
(since the evening of 2026-11-04; before that a separate coroutine counted clicks on its own clock
and nothing said which beat of a long note a click fell on). Each click also sets
`FluteUiState.playingHalfBeat` (0 at every step's start), the beat the walking animal stands over
(below). An eighth starting off the click moves the animal on without a hop. A note's end, the
gap before the next step, is in the same timeline and always after its last click. `FluteContent`
turns the counter into the hop with `rememberBeatFlash(beatPulse, isPlaying)` and `hopOnBeat`
(`ui/common/BeatFlash.kt`, `HopDistance` 8 dp, `FLASH_DURATION_MS` 220, the ring's own hop). The
knob itself never hops: the walking animal does for the tune's own playback and the tab bar's drum for a
running metronome (`MainScreen`). `beatPulse` is not reset when playback ends, only the hopping stops.

A tap on the knob opens the panel. Since 2026-12-10 the panel is a screen of the view model's (`FluteUiState.view` is
`SPEED`; it was `choosingSpeed` in `FluteContent`'s `rememberSaveable` before): the Activity-scoped model outlives a turn
and the language switch, so they keep it open. It shows, in place of the stage, the keys and the Play row, the metronome tab's own
`MetronomeStage` (`ui/metronome/`: the beat bubbles with − / + over the ring and its in-place
wheel, one composable shared with `MetronomeContent`, so the flute never redraws it) fed the live
metronome state and `MetronomeViewModel`'s `setBpm` / `setTimeSignature` (every change is saved
by the metronome as before and passed on to a running one), and one
`BigActionButton` OK (`speed_done`, `AppIcons.Done`, `ActionGo`) alone where Play was: no keys,
no sponge, no sound (Play on the tune is the preview), and OK the way back (the phone's Back does the
same since 2026-11-10, closing an open wheel first: `ui/DESIGN.md`, "The phone's Back"). The panel's column is `fitOrScroll` at
the metronome's own least height (`MetronomeStageColumn`, which both tabs use) rather than `FitsHeight`, which describes the keys, so the ring shrinks on a
short screen as on the metronome tab, and it carries `closesTempoWheel` with its own
`rememberTempoWheelState()`. The knob's `onClick` calls `FluteViewModel.openSpeed()`, which shows the panel: it stops a
tune playing back (`flute.stop`, reason `speed`) and ends a held key as `leaveTab()` does, and leaves the tone player open.
OK calls `closeSpeed()`, which shows the first screen again and logs (the staff reads the metronome's time signature, so it is already
rewritten in the one chosen in the panel); a tempo change needs nothing more,
since lengths are kept in beats and the next press and Play read the new pulse. Another tab chosen with the panel open
drops it (`MainScreen`'s `onLeaveTab` calls `leftTab()`, since 2026-12-10, plan call 2): the child comes back to the first
screen, and no `flute.speed_done` is logged for it. The app going to the background keeps it open.

History since 2026-11-27: this paragraph and the ones after it, up to "Practice and Exam", tell the run that waited
for each note (`ListenRun`), which no tap starts since then. How Your turn works now is "Your turn on the beat", the
section after "Log events" below, and what of these paragraphs still holds is listed under "Your turn until
2026-11-27 (history)" after it. Among what no longer holds: the wait at the head of each note, "a wrong fingering
still waits", the walk and its phases, "Stop, then play it again", the forgiven repeat, the speed line, and a metronome
left ticking on its own tab beside the run (a run now ends it).

"Your turn" (since 2026-11-04, spec `docs/superpowers/specs/2026-11-04-flute-your-turn-design.md`,
the first right-or-wrong outside the notes game, kept the child's by being opt-in, child-paced and
score-free; child-paced it still is in when a note starts, but since 2026-11-11 a note must also last its
length, "Each note held for its length" below): the second big button beside Play (`flute_your_turn`, labeled "Listen to me" / "Poslušaj me" and
Play "Odsviraj" in Croatian since 2026-11-04: the child speaking to the phone, not "Sviraj" / "Ti
sviraj", the app telling the child; not "Prati me", which in music also means to accompany; a drawn `AppIcons.Microphone`
on `ActionListen` blue; the two buttons stack their icon over their word, `BigActionButton(stacked
= true)`, because two icon-beside-word pills do not fit a phone's width; faded while the tune
holds no note, `FluteUiState.canListen`). A tap (`FluteScreen` asks for RECORD_AUDIO first if
need be; a no shows `MicrophonePermissionCard` in place of everything, with its quiet "Not now"
(`mic_not_now`) the way back, `FluteUiState.micDenied`, and "Settings" on it only once the phone will not ask
again, `FluteUiState.micBlocked`, which `onMicResult` is told by `FluteScreen`: `ui/tuner/CLAUDE.md`, "Asking for the microphone") calls `FluteViewModel.startListening()`:
it opens the tuner's `TunerEngine`, builds a `TuneCheck` (`domain/flute/TuneCheck.kt`) over the
tune and waits on its first `TuneNote` (`listenIndex`; rests and breaths are passed over). Frames
go through `NoteOnsetTracker` (`domain/listen/`, the tuner's own rules plus "a new note began", an
`Onset` with its MIDI and whether it was `fresh`: after a gap, or the same note started again
after a tongued stop, as against a step to another note without a gap, a slur, a fingered
change or an octave pop; a slow sag past the halfway point moves the sounding note but is no new
note; the same note merely going on is not new). The rules were rewritten on the night of
2026-11-04 after the first child test with a repeated-note tune ("h1 h1 long h1": the tongued
second h1 was never heard, the long h1 was counted as the second, and the run sat waiting for a
third the child had already played; the child read it as "it does not hear my long note"), and
`ListenPathTest` (synthetic flute sound in a synthetic room through the real detector, tracker and
check, since the emulator has no microphone) now pins every case below: a note ends by a gap of
`ONSET_GAP_FRAMES` = 2 uncounted frames that also fell under half its loudness (`GAP_LEVEL_RATIO`;
the gate blinking on a breathy tone keeps the loudness and is not a gap) *or* back to the room's
own level (the tracker's `floor`, the quietest uncounted frame heard between notes, within
`FLOOR_MARGIN`, rising `FLOOR_RISE` a frame: for a note at -36 dBFS over a -46 dBFS room half the
level lies under the floor, so by the ratio alone such a note never ended and its repeat never
counted, even after two seconds), or by `HOLD_FRAMES` uncounted frames at any level (a pause, not
a blink); and a tongued repeat, 40 to 80 ms of stop that the window's level barely shows and the
pitch gate often misses (the smallest gap the two-frame rule could see was about 160 ms in a dry
room, 250 ms and more with the room ringing), is heard in `PitchFrame.minLevel`, the quietest 21 ms
stretch of the newest hop (`FrameLevels`): a stretch `STOP_DROP` (7 dB) under the note's last
`RECENT_FRAMES` levels, not in the note's first `ATTACK_FRAMES`, is a stop, and the tone back
`RESTART_RISE` (6 dB) over the stop's floor within `RESTART_FRAMES` is the note started again, a
fresh onset of whatever pitch locks. Each new note is judged by
`TuneCheck.judge(heard, fresh)`: **right** is the same letter in any octave (beginners overblow, and the detector
speaks the lower octave at an onset), earning `StepMark.FIRST_TRY` or `RETRY` after a stumble and
moving on; **ignored** is the letter of the step just judged, in any octave, unless that letter is
also the one waited on (a written repeat) *and* the onset was fresh: a repeat can only be played by
stopping and starting again, so an octave pop (a step) never counts it, however long after
(`REPEAT_GUARD_MS` is gone: it also ignored a real repeat that came within 300 ms, and an ignored
sustained note was never judged again); **wrong** is anything else, with one forgiveness
(`TuneCheck.forgiven`, logged `flute.repeat_forgiven`): when the step waited on repeats the note just
judged and the heard note is the one written after it (or after a run of such repeats), the repeat
was slurred on to or skipped, which the phone cannot tell apart, so it gets `RETRY` and the heard
note is judged for the step after, rather than the run dead-ending on a note the phone may not be
able to hear. A wrong note sets `FluteUiState.wrong` (a
`WrongNote`: the step and the MIDI heard), the note heard as a round bubble in its own letter
color in the marks row under the step until the next note is judged (a right note clears it, another wrong
note replaces it, an ignored one leaves it; no timer, so the child has time to read "written G,
heard A" off the pill and the bubble; since the evening of 2026-11-04, in place of a ❌ for 700 ms,
which said nothing about what came out; the user had asked for note names in the stars' place,
green when right, and agreed to this instead: the right name already stands in the pill above,
green is F's color in the letter code, and color alone must not carry right and wrong), and the
step is remembered as stumbled. Since the night of 2026-11-04 the same bubble is also live: the
note the phone hears right now (`FluteUiState.heardNow`, the tracker's sounding note; null in
silence, and null while the note just counted goes on and something else is waited on, since that
tail is not what the next step hears, but shown when the next step is its written repeat, just
when the child must see it) stands under the step waited on, and in silence the gray listening
dots (`ListeningBubble`, the tuner's "…") do, so the child always sees the phone listening and
what it makes of their sound; the sticky wrong note shows only when nothing sounds. The marks row
of the waited step is live bubble, else wrong note, else dots; a screen reader hears none of the
live part. (The waited step went with the old run, in the follow-up to Task 12 of 2026-11-27: its dots, its "play
this one" and `waiting`. On the beat the live bubble stands under the note whose time it is, and the dots only under
a step marked "not heard".) When the step waited on is a written repeat and the note just counted goes on for
`REPEAT_ADVICE_FRAMES` (about a second) with nothing new (`FluteUiState.repeatHeld`), the advice
line says "Stop, then play it again" (`advice_play_again`, `TunerAdvice.PLAY_AGAIN`, the flute's
only advice of its own, over the hearing ones), the one case the phone cannot hear turned into a
tonguing lesson; it goes when the sound stops or a note begins. (`repeatHeld`, `advice_play_again` and
`TunerAdvice.PLAY_AGAIN` went with the old run in Task 12 of 2026-11-27; `BeatRun.Rules.repeatHeldBeats` is the beat
run's own rule, not this.) The check waits for the right
note, which is what keeps every mark under its own note. All of this is the pitch, judged at a note's
onset; a right one is then walked and earned once long enough (the next paragraph). The last note
earned logs `flute.listen_done` at once but does not end the run at once: `FluteUiState.finishing`
keeps the microphone open and the animal over the last note with its star (`litIndex` and
`waiting` drop it, so nothing is ringed or "play this one") until that note's sound ends or
`FINISH_FRAMES` (about 1.5 s) pass, so the keys do not snap back while the child is still blowing
the last note (a rest after the last note is walked instead, ringed, and its end ends the run, sound or not, since
2026-11-13); Stop (`stopRun`, one wide red pill where the Play row was), a key, erase,
the speed knob, the book button and leaving the tab end it early (`flute.listen_stop`); the marks are in
`FluteUiState.marks` while the run's screen stands (an ended run's too) and go with it, at Stop or whatever else ends the
run (since 2026-12-11, "The marks are Listen to me's alone" below; until then they stayed until a new run, a switch to
another book or any write to the tune, which `save()` still clears), are not saved, and show no number anywhere. `HearingTracker` feeds `FluteUiState.hearing` for the
tuner's `AdviceLine` under the stage ("Come closer" / "Play one long, clear note", only while the
sound stays unclear). Play is refused while listening; the keys are off screen anyway. The engine's
frames are buffered, never conflated (`ui/tuner/CLAUDE.md`): the tracker counts frames, and the
main thread is busiest right after a judged note, when the staff scrolls and the animal hops, which
is just when the next note's gap frames arrive.

Each note held for its length (since 2026-11-11, spec
`docs/superpowers/specs/2026-11-11-flute-your-turn-note-length-design.md`; the user, after watching a run: "app just
check if the tone is correct but does not check is it long enough played, on listen turtle should follow candence of
metronom, in case player stop playing stop the turtle"). Until then a half note played as a tap earned a full star, and
the recordings of 2026-11-05 showed it was the rule, not a slip: every half note was played for 0.8 to 1.0 s of its
2 s, the whole tune 1.6 to 1.8 times faster than the knob's 60. Now the child decides when each note starts and the
metronome how long it lasts: `ListenRun` takes the `Pulse` the knob had when the run started (the knob ends a run) and
walks each right note (`Walk`, on `Listening.walk`): from the moment its sound began, inside the first frame that
heard it, whose hop counts in full, with the frames that locked it before the onset (`NoteOnsetTracker.Result.leadFrames`:
the frames in a row before the onset that sounded within `NEAR_CENTS` of the pitch that locked, two as a rule, after
silence and after another note alike; none for a tongued restart of the same note; an attack that scoops into the note
is the note's, as in the session `17-04-38`, whose g begins 55 cents sharp, and a wobble of other notes or a slide
before it is not, which the second review of 2026-11-11 found counted: eleven frames of other notes had earned a
quarter on its onset frame; nor is a frame the tracker showed as the note before going on, however near, as a b held
35 cents sharp and slurred to c lies inside `NEAR_CENTS` of it and gave the c every one of its frames, the review of
2026-11-14), the animal steps to each click inside the note at the half beats Play puts them on
(`Tune.playSteps`), with a hop, and only to another place: a note beginning where the animal already stands is no hop
(the user's rule of 2026-11-04 for Play, never two hops in one place; the first build hopped at the onset too, on
the spot, 128 ms after landing there). What counts as the note sounding is every frame the tracker shows it and at
most two more after the last such (`ListenRun.Rules.graceFrames`, the frames a gap takes to be seen and a rule of its own
since 2026-11-13, so a sweep of the tracker's `onsetGapFrames` no longer moves note lengths; so a note's thinning end still
counts, as the recorded quarters need); the tracker holds a note on through loud frames with no pitch for most of a
second (`HOLD_FRAMES`: a pause is not a blink), and that is not the note's time (the same review: air noise after
128 ms of tone had earned a quarter), while a breathy stretch inside a note counts in full once the tone is back. The
note is earned once it has sounded its written length less
`ListenRun.LENGTH_SLACK` (three quarters of a beat since 2026-11-13, half a beat before: a quarter needs a quarter of a
beat, a half note a beat and a quarter, a whole note three and a quarter; an eighth needs nothing past being heard), and never more than `ListenRun.MAX_NEED_MS`, 3 s: a whole note
at 40 a minute would need 5.25 s in 4/4 and 10.5 s in 6/8, beyond a child's breath, and the run would wait on it until
Stop (the final review found it; the user's "ok" to a recommended 3 s; swept as `maxNeedMs`). The animal still walks
such a note's written time, and the next note takes it there at once. Time is the frames' own lengths added up (`PitchFrame.hopMs`,
42.7 ms at 48 kHz and 46.4 at 44.1), never a clock, so the replay of a session hears it the same. The slack is the
user's "ok" to a recommendation, checked on the three children's runs of 2026-11-05: replayed, the two that reached a
half note earn every quarter before it and stop on it (played about 1 s of its 1.5 needed), and a slack of a whole
beat earns the same; the final review's two measuring fixes (the lead after another note, the first frame in full)
are what made the quarters pass, each a frame or two from the line. Those children followed no beat, so the number is
to be swept again (`-Psweep=lengthSlack:...`) on the first sessions recorded with the walk, and changed only from them.
That sweep moved it (below, "The first runs with the walk").
A note stops (silence, or an onset of another letter; an octave pop by a step, a slow sag into the next letter, the
tracker's drift, and since 2026-11-13 its own letter started again with no gap, `ListenRun.Rules.restartCuts`, are the
same note going on, so a child blowing a long note out is never told it stopped) before it is long enough: it is cut short (`Walk.Phase.SHORT`, `flute.short`), the
animal stays on the click it reached, so the child sees how far the note got, the line says "🌬️ Hold it until the ⭐" /
"🌬️ Drži notu do ⭐" (`advice_hold_longer`, `TunerAdvice.HOLD_LONGER`, under the microphone's advices and a held
repeat, over "Check your fingers"; no fingering, the fingers were right; "drži notu" is the keys' own hint; the star
is what shows the moment the note is long enough, so the line says how long, since 2026-11-13: it said "Hold it
longer" before), or, when the note faded away before it stopped, "😮‍💨 Maybe out of air? Big breath first" / "😮‍💨 Možda
nema zraka? Udahni" (`TunerAdvice.OUT_OF_AIR`, `Listening.faded`: its last frames before the gap had
fallen under `Fade.RATIO` (`domain/listen/Fade`, shared with the notes tab's Hold since 2026-11-28), 85%, of its own level; fewer than eight frames walked is no guess, nor is a note that went on into another one, still blown; a guess, so
"maybe"; the Croatian is "Udahni" alone, to fit one line upright on a 360 dp phone at 1.3 times the text size: "Your turn: say why", spec `2026-11-13-flute-your-turn-why-lines-design.md`, the user's ask after the child
"played it right" and was held back; the recordings of 2026-11-12 and 13 had 42 cuts stopped while strong and 3
faded), and the
run waits on that note until it is played again, from its head, and long enough, when it earns the faint star (until
2026-11-14, `ListenRun.Rules.shortMovesOn` off; since then the note is marked ⏳ and the run moves on, "Feedback, not
stars" below, at the user's own new pick). The user chose this, "wait", over "mark and move on" (the short note gets the faint star and the next note moves the run
on) after seeing what the recordings would have done: every child there went on through the tune after a short note,
so the run will often stop at the first long note until the child slows to the animal's pace, which is the lesson.
Any other note heard while a note cut short waits shows in the live bubble but is no wrong note: the child went on,
and "Check your fingers" would be false. `TuneCheck` judges it ignored (since 2026-11-13; before, it was logged "wrong"
while the screen showed nothing, which misled the reading of sessions, and the replay takes that old "wrong" as the
ignored of today: `Replay.sameVerdict`); nor does the note written after a repeat that was heard and cut short forgive
that repeat (`TuneCheck.forgiven` is for a repeat the phone never heard; forgiving this one would be "mark and move
on"), and that repeat's own letter coming back by a step walks again: the run tells the check the step was begun
(`TuneCheck.judge`'s `begun`, the walk standing there cut short; the one owner of that fact), since the note before
it ended when the repeat began (before, such a note was ignored as that note's tail, and the run sat on "Hold it
longer" while the child held the right note). While a note is walked its step is still the one waited on (`waiting`), so the live bubble under it shows the
note being played, the phone saying it hears it, and a screen reader still hears "play this one": keep playing it. An earned note's written time is finished on the clicks, sound or not
(`Walk.Phase.DONE`; its star shows, the ring stays with the animal, `waiting` is false), and then the animal hops to
the next note and stands still there; a note begun in that last half beat is judged for the next step and takes the
animal there at once. The animal moves in silence only there and on the rests after it (below) (Claude's call in the spec, which the user let stand): a child lets go a little early to
breathe or to tongue the next note, and a still animal must keep meaning one of two things, "hold it longer" or "your
turn to start the next note". A written repeat's "Stop, then play it again" counts its second from the end of the
note's written length, when holding it stops being right (with a rest between the two, from the end of the rest: the
animal walks the rest first, and nothing is asked while it does). Rests behave as in Play since 2026-11-13 (the user, after
the phone tests: the child follows the animal above the notes, and it skipped them; spec
`2026-11-13-flute-your-turn-rests-design.md`): when an earned note's written time is over and a rest follows (breaths
passed over), the rest is ringed and the animal walks it on its clicks (`Walk.Phase.REST`), from the beat the note's
written time ended on, then the next rest after it, then the next note's head, where it waits; a rest opening the tune
is walked from the start, and one ending it after the last note's time, the run then over (the keys come back when it
ends, and a note heard during it is not judged). Nothing stands under a rest (`waiting` is false) and it earns no
mark. A note the child starts during a rest is judged at once for the next note and the animal jumps to it (the user's
pick "A" over "wait until the rest is over": a rest punished for being short is harder for a child to understand than
a note held too briefly; the three runs through the 80 a minute quarter rest left 0.85 to 0.98 s of its 0.75). A run
rule, `walkRests`, is 0 for the sessions recorded before it (`Replay.BEFORE`), which passed rests over. Breaths take
no time, as in Play; holding a note too long is fine, and the time between notes is not judged. A metronome left running on its own tab keeps clicking, and its
clicks will not line up with the animal's hops, which are timed from the child's note; the two tabs' view models never
reference each other, so that stays (until 2026-11-27: a run on the beat ends a ticking metronome and ticks its own). The pinned sessions of 2026-11-05 and 2026-11-10 earn other marks under the walk and
were pinned again at the user's "ok" the same day: `17-01-39` and `17-04-38` steps 0 to 5 (they stop on the first half
note), `19-02-37` (the laptop's speaker) step 0, `17-03-03` unchanged. Tests: `ListenRunTest` (the walk, from "Each note held for its length"), `TuneCheckTest`
(`earn`, `stumble`), `NoteOnsetTrackerTest` (the lead), `ListenPathTest` (on sound, at 120 and at 40 a minute),
`FluteViewModelTest` (the hops, `flute.held`, `flute.short`, the tempo read at the start), `FluteUiStateTest`,
`FluteScreenTest` and `FluteSidewaysTest` (the line in both languages); `ReplayTest` (a session recorded before the
walk replays pitch only, and the sweeps). The run's own rules are one value, `ListenRun.Rules` (`lengthSlack`,
`maxNeedMs`, `repeatAdviceFrames`, `finishFrames`, `restartCuts`, `graceFrames`), made like the tracker's: a session writes it
down beside them, `Replay.recordedRunRules` reads it back (a rule a session does not name did not act on the phone, and
takes what the builds before it did from one table for both sets, `Replay.BEFORE`), and a sweep moves one by its name, the audio
detected once (`Session.frames`) for every value. A session that recorded the walk (`walk,halfBeat,phase` in
`frames.csv`) has it compared in the replay's diff, so "diff: none" also says the notes were earned and cut short on
the phone's frames; `tools/session-report.py` draws ♪ where a right pitch began a note, ★ or ☆ where it was long
enough (the mark the run logged in `flute.held`, read and not worked out again since 2026-11-17; inferred only for a
session from before that line had a mark) and ✂ where it was cut short (an older table keeps the star at the onset, where it was earned then).

The first runs with the walk (2026-11-12, issue #4's phone test: one child, twenty runs over a cable, a scale of whole
notes and two tunes of quarters and half notes at 60, 80 and 100 a minute; the user: the notes took "much more time than
when played back", the animal went off the screen on a long note, and the child is learning and was tired by the later
runs). Every run replayed with no diff, so the rules did all of it, and three things changed on 2026-11-13. A child's
breath dips about 10 dB for a moment inside a held note (the quietest 21 ms fell from 0.69 to 0.49 to 0.52, where a
tongued stop in the runs of 2026-11-05 fell to 0.16 or under), which the tracker's `STOP_DROP` hears as a tongued stop:
a whole note was cut and walked again from its head while the child never stopped, so an F needed 5.3 s of blowing for
its 3 s and an E held 2.8 s was told "Hold it longer". Now a restart of the note walked with no gap goes on
(`restartCuts` 0; only a gap, sound that ends, cuts a note), which also lets a half note tongued as two quarters
count, a learner's slip the user asked to allow ("count in that the child is learning"). `STOP_DROP` itself stays: at
0.2 the synthetic 40 ms tongue in a lively room (`ListenPathTest`) is no longer heard, so the tracker's repeats are
untouched. The child played every length in proportion but at their own pace, about 85 a minute whatever the knob
said: quarters 0.7 s and half notes 1.2 to 1.7 s at 60, where half a beat's slack needed 1.5 s and cut 5 of 12 half
notes by 50 to 300 ms, just after the animal's second hop; the user picked three quarters of a beat (1.25 s, about one in twelve
cut), and the four pinned sessions keep their marks. And the animal on a whole note's last beat after a whole note was
past the phone's edge: the staff now follows it ("While the tune runs"). Not changed, at the user's word: 17 of the 52
wrong notes were the right fingering played 50 to 70 cents sharp (the child's flute read +15 to +60 cents on every
note, a headjoint pushed in or a hard blow), judged as the next semitone; the user kept exact semitones, so the fix
is tuning the flute (the headjoint out a few millimeters, checked on the tuner tab), not a wider net. The other 35
wrong notes were real. The flute was tuned on 2026-11-13, and it was not enough: the tuner's log shows steady A's at
about +5 cents (15:14:30, 15:15:56 to 15:16:15) and, minutes apart on the same flute, at +25 to +40 (15:16:26 to 37,
15:17:14 to 18), and the 18 runs after it (old build, every one "diff: none") played A at +31, G +24 and B +38, so 24
of their 57 wrong notes were a B 46 to 66 cents sharp heard as C. The 12 runs on the new build after more tuning
(15:47 to 15:57) still played G +31, A +34, B +42, the same shift on every note as a headjoint about 7 mm too far in
would give, and louder was sharper still. They also showed why a wider net is wrong on such a flute: a G fingered as
F# came out 52 to 72 cents under the G, so accepting 70 cents either way would have starred real wrong notes. The
flute's tuning is the fix. `14-59-04` and `14-59-30` are pinned locally (whole notes with the breath dips).

The room under the stage (since 2026-11-10, the user's "3C" of four drawn options: A as it was, B a line to start,
C this, D the fingering under every note; the page is https://claude.ai/artifact/PbsKoRyeJvf17VzucDwKDz). While the tune
runs the keys are gone and their room held only the advice line, so a "Your turn" began with a ringed note, the gray
dots and no word of what to do, and a wrong note showed what came out but not what to do about it (the review of that
day; the lesson of the Hear game's child test, a waiting screen says what it waits for, had not reached this screen).
Now (`ListenRoom` in `FluteScreen.kt` until stage 3 of 2026-12-10; since then the page's `ListenUnder`, "The first screen
in motion"): from the start of a run until its first note is judged, right or wrong, the
line says "🪈 Play B4" / "🪈 Odsviraj h¹" (`flute_play_prompt`; since 2026-11-28 "🪈 Get ready: B4" / "🪈 Pripremi se:
h¹", `flute_ready_prompt`, "The count-in's stones" below; the note with its raised octave as its pill has it;
`FluteUiState.promptMidi`; the flute and not the tuner's ear, because the picture shows what the child does), and once
a note was judged it says nothing, as before: the ring and the dots do, and a line changing under every note would
pull the eye off the staff. (On the beat, since 2026-11-27, it names the first note through the count-in only: "Your
turn on the beat", "The lines".) After a wrong note the advice is "👀 Check your fingers" (`Listening.advice` gives
`CHECK_FINGERS` while a wrong note stands, after the microphone's own advices and a held repeat, which keep their
place), or, from 2026-11-13 until 2026-11-14 (when such a note became the right note blown high, with the tuner's
"⬇️ A little lower" and no fingering: "Feedback, not stars" below), for a wrong note one semitone above the written one
that locked within `NEAR_CENTS` (70) of it, "🍃 Maybe too high? Gentler air" / "🍃 Možda previsoko? Nježniji zrak"
(`WrongNote.tooHigh`, gone since, and `TunerAdvice.TOO_HIGH`: the right fingers blown high sound like that, as the sharp flute of 2026-11-13 did on all 30
of its b's heard as c; a guess, so "maybe"; "gentler air" is the tuner's own phrase; no "too low", since on that
flute an f-sharp fingered for g came out just under the g and would have blamed the air), and over either stands the fingering of the note that was wanted (`FluteUiState.fingeringMidi`, the tuner's
`FingeringDiagram`, which moved to `ui/common` for this, as wide as the stage; since 2026-11-24 the book-style chart and since 2026-11-25 the teacher's way (`ui/fingers/CLAUDE.md`), both
61 dp tall at the stage's 372, where the flute of 2026-11-17 was 72 and the strip before it 54), until the right note is played: the
heard note says what came out, this says how to get the other. Nothing is added while things go right, which is why
the user chose it over the fingering under every note (the child would read the picture and not the notes). Playing
the tune back shows nothing there. (On 2026-11-18 the line moved to the top of the room, over the fingering, and the
user put it back under it the same day.) On a short screen, where the room is not spread by weight, it grows to hold the
fingering and the tab scrolls (from 2026-12-10 the page's size counted the fingering's room, `PageGeometry.listenRoom`).
Since 2026-12-11 no running screen draws the fingering (the user: the child has no time to read it while the run goes on,
and it stood close to the names and the heard note's bubble; "The first screen in motion"): "👀 Check your fingers" and the
heard note's bubble are what a wrong note shows, and the words stand over the page. A phone on its side had the line alone,
at the top of its column where the advice stood (`FluteRunningSideways`'s `prompt`), until stage 5 of the redesign put its
words in the row over the card: the column was 116 dp wide and the chart would be about 19 dp tall (23 with the flute of 2026-11-17, 17 with the strip before it), and
from a music stand's distance its keys could not be read anyway. (From 2026-11-16 to 17 the room also held the
levels' pair under the prompt, "Practice and Exam".) Tests: `ListenRunTest` (the advice and its order),
`FluteUiStateTest` (the two values), `FluteScreenTest` ("The room under the stage") and `FluteSidewaysTest` (the line
in the column, no fingering).

Feedback, not stars (2026-11-14; spec `docs/superpowers/specs/2026-11-14-flute-your-turn-feedback-design.md`, plan
`docs/superpowers/plans/2026-11-14-flute-your-turn-feedback.md`, both local). After the evening's 20 runs (`sessions/
2026-11-14_*`) the user turned down counting sharp notes as right with: "child still learns how to play, it's not about
making stars correct it's about giving right feedback how far it's from correct tone and cadence." What those runs
showed: 25 of the 66 wrong marks were the right fingering blown 48 to 71 cents high and named the next note up (a B as
C 19 times), and 12 more followed from them, the run waiting while the child played on (one run sat on note 15 for ten
notes); a B 40 cents high earned a full star and one 52 cents high was "wrong", nothing between; whole runs sat in tune
(B +1 to +9) and whole runs sharp (+40 to +53) on the same flute, one second apart, so the head joint could not fix
it and only the child, told, can; and the child kept about 65 a minute with the knob on 60 and on 100. The user's
picks, from questions and true-size mockups (`.superpowers/brainstorm/57720-1794689123/`): when the fingering is right
and the playing is off, remark and move on (a wrong fingering still waits); for timing, the lengths as before plus one
line about speed when the run ends; the sign instead of the star under the note ("2C": ⬇️ ⬆️ ⏳, a faint ⭐ only after a
wrong note or for a repeat the phone could not hear); the hourglass for a note let go too early (the 🌬️ of the "Hold
it" line is too pale at mark size, so the line took ⏳ too; on 2026-11-15 the user took the wording "⏳ Too short, hold
longer" / "⏳ Prekratko, drži dulje": "Hold it until the ⭐" was untrue once the note is marked and the run has moved on,
and a child who held the note again got nothing); and the speed line standing until Stop ("3A"). This
overturns exact semitones (2026-11-13) and "a note cut short is played again" (2026-11-11). The rules, each a named
rule a session records and a replay moves: a note the semitone above the written one, locked within 75 cents of it,
is the written note blown high (`TuneCheck.HIGH_CENTS`, `highCents`; the 25 locked 48 to 71, one at 71.04, and no wrong
mark lay between 75 and 100), in the nearest octave like the letter in any octave, and under the written note the
semitone's 50 hold (an F sharp fingered for G sounded 52 to 72 under the G on 2026-11-13); a note walked is off its
pitch beyond 25 cents (`ListenRun.TUNE_CENTS`, `tuneCents`: 46% of the evening's 265 right fingerings, 79 to 95% in the
sharp runs and 0 to 4% in the in-tune ones; 70% at 15, 17% at 40), read from the median of its last five shown frames,
the arrow starting where the note locked and moving after three readings in a row on another side (`TUNE_FRAMES`;
without it 22 of the 265 flickered), and its mark is the arrow at the moment it is long enough (90% the same as the
whole note's own reading); a note let go too early is marked ⏳ and the run moves on (`shortMovesOn`), the animal
standing where it got to for the rest of its written time (`Walk.Phase.CUT`) and the note that cut it judged for the
next step; the child's speed is the median time between the starts of two notes in a row, the second begun with no
wrong note, per click of the knob written between them (rests included; a click is a quarter in x/4, an eighth in x/8,
a half in x/2, so it compares with the knob's own number: the final review caught it counted in quarters, which made
6/8 played in time "slower"), said only with 6 such pairs (`paceMinPairs`), another animal than the
knob's and more than 15% off (`paceOff`). On the screen: the live bubble shows the written letter, never its
neighbor's, with the arrow just right of it while the note sounds off (`PitchArrow`, `PITCH_ARROW_SIZE`); the line
says the tuner's "⬇️ A little lower" / "⬆️ A little higher", and keeps saying it after the note is marked, until the next
note is judged (`Listening.remark`); no fingering (the fingers were right). The tail of a note just earned that sounds
as another letter (a B blown high is C to the tracker) is still that note's tail (`ListenRun`'s `open`): no C
bubble under the next step, and a sharp B held into its written repeat asks to stop and play it again. When the run
ends at another animal's speed its screen stays, the microphone closed and the session ended, with "🐢 Slower than the
🐇" (the child's animal first; no past tense, which Croatian would give a gender) until Stop or anything else that ends
a run (`flute.listen_stop` over=true). What the 20 runs make of it under today's rules: wrong marks 66 to 28, the
semitone-above wrong notes 29 to 5 (each a B flat 113 to 135 cents over an A, a real wrong fingering), and the run
that sat on note 15 earns 21 ⬇️. Under the rules they were recorded with all 72 sessions until then replay as before
(`Replay.BEFORE`: `highCents` 0, `tuneCents` infinite, `shortMovesOn` 0; the eight of 5 and 7 November too). Whether
a note in the band is the note going on or the next one is decided by its pitch (the final review of 2026-11-14): an
onset that locked within `LOCK_CENTS` of where the walked note sounds (an octave pop, a breath dip of a b blown high)
is the note going on, whatever is written next, and one that moved is the next note if that is its letter; and once a
note is earned, the same note started again at its own pitch while its sound goes on is its tail (`TuneCheck.judge`'s
`sameAsLast`), unless its written repeat is waited on, so a sharp b dipping before a written c never marks the c. Five
minutes after a run ends with no touch the phone may sleep (`ui/common/KeepScreenAwake`), which leaves the tab and
closes its speed line, and a running row's end keeps room
for the arrow beside the last note's bubble (`StaffGeometry.endPadding`). Tests: `TuneCheckTest`, `ListenRunTest` ("Feedback,
not stars", "A note let go too early", "The speed of a finished run"), `ListenPathTest` (b's blown 60 high, a note 60
under), `FluteUiStateTest`, `FluteViewModelTest`, `FluteScreenTest`, `FluteSidewaysTest`, `LabelsTest`, `ReplayTest`.

Practice and Exam, history (2026-11-16 to 17; specs `docs/superpowers/specs/2026-11-16-flute-listen-levels-design.md`
and `2026-11-17-flute-calmer-design.md`, both local). The child found the rules loose (a tone she heard as wrong got a
star, a note held too long was never told), and the user asked for levels ("at first users probably want to have loose
rules but once user learn one expect more strict rule"). There were two, chosen in the listening room under "Play B4"
until the first note was judged, as the app's pair of pills: 🎵 Practice, the rules as they were, and 🎓 Exam, 15 cents
against 25, half a beat of room either way and a mark read over the whole note when its sound ended. A day later a
parent found the tab "very packed and very complicated, especially practice / exam buttons, user doesn't know what's
the difference"; shown a view that would explain the two, the user answered "remove exam / practice, keep just rules
from practice and remove exam logic completely". What stayed is the part both levels had: a note held too long. The
note just earned stays open while its tail sounds (`ListenRun`'s `OpenNote`, with its own start and the last frame the
tracker showed it, as the walk's time is replaced by a rest or the next note), and the moment its sure time runs more
than `longSlack` (1.5 half beats, the room the short rule gives the other way; the user's "on practice also check when
held is too long") past its written length it becomes ✋ with "✋ Too long, let go sooner" / "✋ Predugo, pusti ranije",
never for the tune's last note; the frame says so (`Step.changed`, the row's `changed`), and the line stands until the
next note is judged. On the 70 runs of 12 to 14 November that gave ✋ to 20 of 818 marks and moved no other. A session
of 2026-11-16 names its level and `wholeNote`; the replay reads and ignores both, and all 100 recorded sessions replay
as they did before the levels went. Tests: `ListenRunTest` ("A note held too long"), `ListenPathTest` (the hand on
sound), `FluteViewModelTest`, `FluteScreenTest`, `ReplayTest` (an old session's level and rule ignored).

The room is not judged (since 2026-11-10; `NoteOnsetTracker.MIN_LEVEL`, the rule `minLevel`). In the review of that
day, on the user's phone, a run waited about twenty seconds before the first test note, and in that time the room
(a voice or a television would fit the pitches) earned the first note its star and the second five wrong marks: a
clear pitch passes the probability gate however quiet it is. The recorded session (`2026-11-10_19-02-37`, pinned
locally) replayed with no diff, so the rules did it. Its room's counted frames were never louder than 0.36; every
note of the real flute sessions of 2026-11-05 was judged at 0.67 or over (median 0.79); the test notes from the
laptop's speaker were 0.47 to 0.66. A sweep of `minLevel` over that run hears exactly the eleven test notes and
nothing of the room at every value from 0.30 to 0.45, and starts losing the test notes at 0.50; the three real
sessions earn the same marks at every value up to 0.60. So the floor is 0.45: a frame with a clear pitch under it
does not count (`FrameDecision.FAINT`), as one under the gate does not, which means a note goes on through such
frames and ends by the gap rules, and a note whose swell passes through the floor is heard a frame later. What the
child sees for sound left out is what the screen already had: no heard bubble, the listening dots, and after about a
second of sound from `HearingTracker.SOUND_LEVEL` up, "Come closer to the phone" (0.45 is where `HearingTracker`
stops calling a sound close: `CLOSE_LEVEL` less its margin). So a miss still never shows silence, and a sound nobody
played at the phone can earn no mark. What it costs: a child playing very softly or far from the phone is asked to
come closer instead of being judged; one room and one sitting of real playing stand behind the number, so a session
where that happened is the thing to sweep (`-Psweep=minLevel:0,0.3,0.4,0.45`). A voice right at the phone is as loud
as a flute and is still judged; no level can tell them apart. The 20 runs of 2026-11-14 had such talk in most of
them (somebody speaking before, between and after the notes, at 0.4 to 0.7), and showed one thing that was the
detector's and not the room's: a voice a little under the flute's range came out as exactly the lowest pitch the
detector searches (246.15 Hz, a low B; 73 frames that evening, 22 past the gate), because a dip still falling where
the search ended was reported as a period. `TuneCheck` takes a note in any octave, so in `2026-11-14_20-24-41` talk
was taken for the tune's B, two written repeats before it were passed over and the B's walk began with nobody
playing. Such a dip gives no pitch since that evening (`YinPitchDetector.detect`, step 4; `YinPitchDetectorTest`):
replayed, that run gives the two notes their full stars back, and no other mark changes in the 72 sessions recorded
until then. In a noisy room it still slipped through, and since 2026-12-02 the dip is followed to its lowest point,
past the search's end (`ui/tuner/CLAUDE.md`, the detector's step 4). A voice inside the range (twice that evening a low C at about 260 Hz between two notes, each costing a
right note its full star) is still a pitch and still judged. The tuner does not apply the floor. Tests:
`NoteOnsetTrackerTest` ("too faint to be the flute at the phone"), `ListenRunTest` (the advice), `ListenPathTest`
(synthetic room sound before the child plays, with the floor and without). The synthetic tests' notes moved from
0.4 to 0.7 with it: 0.4 was a guess from before sessions were recorded, and is the room's side of the floor now.

While the tune runs, in Play as in Your turn (`FluteUiState.isRunning`; upright since stage 3 of 2026-12-10 this is the first
screen in motion, at the page's size, "The first screen in motion" above: what follows is the running staff itself, which the
page draws, and the running screen on its side), the keys and the sponge
go away and `TuneStaff` is drawn at `RunningStaffScale` (4/3 upright until stage 3, when the page's size took its place: lines
24 dp apart, the canvas's original size, for a phone on a music stand at arm's length; sideways see "Sideways" below; the
geometry stays one table in dp and a private `LocalStaffScale` multiplies every size and every `scale(density * s)`), with the
advice line in the keys' room and the wide Stop at the bottom (upright until stage 3; then the line under the names, and
since 2026-12-11 the words over the page in the knob's row, and Stop where Play was); on its side the knob stays, its drum
faded and inert and its badge gone (`SpeedKnob(running = true)`; upright it did so on the speed row from stage 3 until
2026-12-11, when the run's words took its row), because its animal is on the staff, walking
it at the knob's height (`WalkingAnimal` in `TuneStaff.kt`; since the evening of 2026-11-04, the
user's "move metronome animal to top so it moves on top line where it stands during notes entering
phase; when a note has longer duration the animal should not jump more than once in one place", and
their pick "A" of three moving true-size mockups, `.superpowers/brainstorm/*/content/animal-walk.html`:
B glided steadily with the music, C also let the staff stand still and turn a page at the right
edge; before, it bounced in place in the marks row under the names; from 2026-12-08 until stage 3, upright in Play of a
tune with a piano, the knob and the book were not shown and the flute's picture key stood there, "The piano in Play"). `StaffAnimal` carries
`FluteUiState.animalIndex`, `animalHalfBeat` (the last click's `playingHalfBeat` in Play, the walk's
`halfBeat` in Your turn, 0 while it waits at a head), the speed's emoji, the one `rememberBeatFlash` of the tab and `waiting` in Your turn
(gone with the old run, 2026-11-27: on the beat the animal never waits, and `StaffAnimal` carries no `waiting`). The
animal stands over its step's head when the step begins and, on each click inside it, over that
beat's place (`StaffGeometry.beatX`: the head plus half a beat's room, 14.5 dp, per half beat,
past a bar line inside a tied note), like the metronome's beat bubbles: a half note is two places
29 dp apart in 4/4, a whole note four, a quarter in 6/8 two places 14.5 apart, an eighth only its
head; it slides to each new place in `FLASH_DURATION_MS` with `FastOutSlowInEasing` while it hops,
so it lands as the hop ends, across bar lines and breaths too. In Your turn it walks the note the child
plays the same way and then goes on to the next, and `ListenRun` says when it hops (`ListenRun.Step.hop`: a click
inside the note or rest walked, a rest's head, the move to the next note, back to the head of a note played again, never a note beginning
where it stands; `beatPulse` goes up on each and at the start; "Each note held for its length" above); since
2026-11-27 the run's tick moves it instead, a hop on each click as it is heard, as in Play ("Your turn on the
beat"). It is one layer over the `LazyRow`, the size of the knob (`CORNER_BUTTON`), its middle
`StaffGeometry.ANIMAL_Y` (27 dp, unscaled like the knob: the knob's middle until the knob was lifted
8 dp on 2026-11-10, the animal's line staying where its hop keeps inside the box) from the box's top,
`ANIMAL_SIZE` (24 dp) times the scale tall, placed in `Modifier.offset {}` from the row's
`layoutInfo` (the first item shown, plus the dp from its start, which `StaffGeometry.markWidth`
sums), so it follows the row's scrolling with no recomposition, and clipped at the row's sides
only, so a staff the child drags back hides it rather than sliding it over the knob. Over the
stems of the notes from f² up it stands on the stems' tops, and over c³ it touches the top edge of
the head (`StaffGeometryTest` checks every other head stays under it). The staff still scrolls on
at every new note (`Bars.anchor`, below), so in a long tune the staff moves under the animal at
each note and the animal steps on along a long note; and since 2026-11-13 on from there by just enough to keep the
animal's box in the row (`StaffGeometry.followScroll`, keyed on that amount, so hops inside the row scroll nothing):
on a whole note after a whole note its last beat lay past a phone's edge (the child's report of 2026-11-12), in Play and
Your turn alike, and the note before then slides partly out. Since 2026-11-28 none of that is the running staff's:
the animal keeps the row's second place and the staff slides to it on every click ("The animal keeps its place", under
"Your turn on the beat"); the note before the lit one and the follow are the writing staff's alone. Under the names a marks row
(`StaffGeometry.MARKS_TOP`, 26 dp, in the first beat's room so it stands under the head and the
name; the staff grew 16 dp for it) holds, per step, the ⭐ it earned (`STAR_EMOJI`, faint at
`RETRY_STAR_ALPHA` after a retry, both the notes game's) or the heard note's bubble (`HeardBubble`:
a round bubble as tall as the row, `noteColor` fill, the ink outline, the name in `noteText` at up
to 14 sp times the scale, the tuner's way of showing another note). Emoji on the staff are sized in
dp (`Emoji(size = …)`) like the staff's other text. A screen
reader hears a step's mark after its length ("G4, 1 beat, got it" / "got it after a retry" /
"play this one" / "heard A4"; `flute_mark_*`, `flute_mark_heard` taking the heard note's
`noteLabel`, `flute_listen_here`; "play this one" and its string went with the old run's waiting step, 2026-11-27). The staff scrolls (`animateScrollToItem` in `TuneMarks`, keyed
on the marks so a growing note stays in view) to `Bars.anchor` (`domain/flute/Bars.kt`): since
2026-11-04 the last note before the lit step, so the note the child just played stays on the
staff with its star or heard bubble and the lit step is the second thing in view (the user: "last
played tone (success or fail) should be visible, that makes current tone as 2nd item"); before
that the lit step itself stood at the left edge and the mark just earned scrolled straight out.
Rests, breaths and bar lines between the two stay in view with them (a rest between them would
otherwise hide the star again), the lit step itself is the anchor when no note comes before it,
and the end of the line when nothing is lit; the same rule held in Play and holds under a held key,
where the list's end clamps the scroll as before. In a run's count-in (since 2026-11-28) the stones before the tune
count as notes, and a running row has the end room to scroll them out ("The count-in's stones"); since that evening
the running staff keeps a beat's room before the animal instead, which for a quarter note is the note just played
("The animal keeps its place"). `FluteScreenTest` checks a mid-tune lit note
with the note before it wholly on screen and the one before that not.

The songbook (since 2026-11-04: six tunes, each with its own speed and beat, and the book button and
shelf that switched between them, the tune's tab and the slot drawer since 2026-12-10) is in `SONGBOOK.md` in this folder; read it before changing books,
`Shelf.kt`, `FluteViewModel.openBook` or their storage. Three rules hold everywhere: every change to
the tune goes through `save()`, which writes the open book, and `FluteViewModel` and
`MetronomeViewModel` never reference each other, so `openBook` saves the book being left before
`FluteScreen` calls the metronome's setters. The migration of the old single tune is decided by the
`open_book` key being missing, never by the books being empty: a child who wipes all six must not
get the old tune back.

Legato (2026-11-16; spec `docs/superpowers/specs/2026-11-16-flute-legato-design.md`, plan
`docs/superpowers/plans/2026-11-16-flute-legato.md`, both local). The child learned slurs and has sheet music with them
(the user: "legato is next thing child has learned and has notes with it", and not to wait for recordings: "this is new
feature"). Of three ways the user picked a join key, one tap per pair (A); a slur switch (B) stays on and joins the wrong
notes when tapped a note late, and pressing the next key before letting go (C) is invisible and needs two fingers;
sliding across the keys was out, each row being an octave. The ⌒ key stands left of 💤 (the top row had three empty
columns; the user's offer to shrink and scroll the keys is kept for the next feature, more notes). From true-size
mockups (`.superpowers/brainstorm/9597-1794833435/`) the user took 1C, the key's picture the slur it draws (the staff's
own crescent, `slurPath`); 2A, the slur under the heads in ink, where the sheet music has it with every stem up, and one
muted arc under the pills, as ties are drawn; 3A, ✂️ in the star's place (a cut arc sat half hidden at the running
staff's left edge, where the note before the lit one stands). Writing: a tap after a note, or while its key is held
(which goes on sounding: `onJoin` never ends a held key), waits, the key down in its ring, read as selected, and a
dashed arc running on from the note; the next note pressed is `TuneNote.joined`. A second tap, 💤, 😮‍💨, 🧽 (which
cancels and erases nothing, and a hold of it goes no further: the next press erases; until 2026-12-10 the hold's first
repeat erased, as the legato spec had it, Claude's call, turned at the user's yes to the review of that day), Play, Listen to me, the book, the speed panel, ✓ OK and Back on the writing screen (since 2026-12-10) and leaving the tab cancel it
(`flute.join_cancel`); with nothing to join from (an empty tune, after a rest or a breath, the cap) the key is off (a gray key since 2026-12-01, `ui/CLAUDE.md`; faded before). A
join to the same note is a tie, drawn as a tie at a bar line is and played as one sound, so a dotted quarter can be
written as a quarter tied to an eighth (since 2026-11-25 drawn as the dotted quarter itself: "Sixteenths and ties drawn
as one note"). Play drops the gap before a joined note and glides into it
(`FluteTonePlayer.glide`: the pitch moves phase-continuous, the level held); a key pressed over a held key keeps its
short dip, since a smooth change there would sound joined without being written joined. The staff draws every arc in
one layer over the row (`SlurLayer`), placed from the row's layout as the walking animal is; a slur passes under the
heads and ties between its ends (`StaffGeometry.slurCurve`) but never comes within `SLUR_PILL_AIR` of the pills, which
win under the lowest notes. Listen to me, in both levels: a note joined to another letter that starts after a gap, or
after a stop at least `ListenRun.SLUR_STOP_DROP` (0.25, 15 dB) deep, is ✂️ (`StepMark.TONGUED`) with "✂️ Join them, no
tongue" until the next note is judged; never after a wrong note, which already broke the join. The depth lies between a
child's breath dip (about 10 dB) and a tongue in a dry room; the tracker's own `STOP_DROP` (7 dB) hears breath dips too,
which is why `Onset.fresh` alone is not a tongue (`NoteOnsetTracker.Result.stopDrop`), and a tongue in a ringing room
may keep its star, the safe side. The depth is measured under the quieter side of the stop, the note before or the note
now sounding (the final review: against the note before alone, a joined note 9 dB softer turned a breath's 10 dB dip
into 0.28 and ✂️; `ListenPathTest`, "a softer joined note after a breath-sized dip is no tongue"), and `flute.heard`
logs it (`stopDrop`). A length sign wins the mark over ✂️ and ✂️ over an arrow. The line ranks under ✋ and under the live pitch line while the note sounds, over the marked arrow,
"Too short" and "Check your fingers". A tie, or a slur to the same letter in another octave (Listen to me hears a letter
in any octave, so not that step), is one note (`Joins.lastHeardWith`): walked across all its notes on their clicks, the
animal stepping onto the second (`Joins.placeOf`, which `animalX` draws), its length theirs together, its steps the same mark (since 2026-11-25 a tie is one note on the staff, with one pill and the mark once), no ✂️ inside it (a
breath dips like a tongue), never ✋ when it ends the tune. An octave slur broken by a real gap after its first note
sounded its own length is not "too short" on two notes held their length (the final review): its first note earns its
own mark and the later one ✂️ with the join line (`ListenRun.breakSlur`, `TuneCheck.earnBroken`), a gap being a tongue;
let go before that, or a tie broken so (one written sound), it is ⏳ as any note let go too early. Notes not joined are not checked for tonguing. Rules
`slurCheck` and `slurStopDrop`; `Replay.BEFORE` has `slurCheck` 0, and all 80 recordings replayed exactly as before.
The Croatian line is to be checked with a flute teacher. Tests: `JoinsTest`, `TuneWriterTest`, `PlayStepsTest`,
`SustainedToneSynthTest`, `NoteOnsetTrackerTest` (the stop's depth), `TuneCheckTest` and `ListenRunTest` (ties, ✂️),
`ListenPathTest` (legato on sound), `StaffGeometryTest` (the slur, the animal on a tie), `FluteViewModelTest` (the key,
the cancels, the glide), `FluteScreenTest` (the key, the words, the arcs' pixels on the emulator).

Sharps and flats (2026-11-16; spec `docs/superpowers/specs/2026-11-16-flute-more-notes-design.md`, plan
`docs/superpowers/plans/2026-11-16-flute-more-notes.md`, both local). While legato was designed the user offered: "if legato
requires additional button reduce space with notes make them scrollable in that area that way we can also add even more
notes to the app"; the child's music has F♯ and B♭ (The Fife Book), on a concert flute (the user: "concert flute"). Of
the note sets the user picked A, every semitone from C4 to C6 (25, `FluteNotes`); of three layouts from true-size
mockups (`.superpowers/brainstorm/32231-1794842274/content/keys.html`) A, piano rows that scroll; of three ways to tell a
press from a scroll A ("let's try with A"). One spelling for the whole app (`NoteSpelling`, Claude's call): C♯ E♭ F♯ G♯
B♭, as beginners' flute music writes them (cis es fis gis b), a sharp on the letter below and a flat on the letter above,
in that letter's color, so the tuner and the notes game now say E♭ and B♭ where they said D♯ and A♯; the notes game
keeps its fifteen white notes. The keys of that day: the top row stayed (C6, ⌒ 💤 😮‍💨 🧽) and four piano rows scrolled under it, each octave's black
keys over its white keys, opening at the bottom, with a rule that took back a press the rows turned into a scroll
within 150 ms. They went on 2026-11-17 (spec `docs/superpowers/specs/2026-11-17-flute-calmer-design.md`), with Practice
and Exam: a parent found the tab "very packed and very complicated", and of two answers, a switch to show and hide the
rows or no rows, the user chose "reduce notes to fundemental and add # button that allow to create all notes we have
now". The fifteen white keys are back in their three rows, sized as before 2026-11-16, nothing scrolls, and the ♯♭ key
stands in the top row's second column, over D5 (C6, ♯♭, one empty column, ⌒ 💤 😮‍💨 🧽; a finger slipping off C6 now
lands on it, which shows on every key and a second tap undoes). Of two ♯♭ keys drawn at true size the user picked A
(`.superpowers/brainstorm/64466-1794901977/content/sign-key.html`): one tap and the next note key writes its letter's
black note in the app's one spelling (`FluteNotes.signed`, from `NoteSpelling`: C♯ E♭ F♯ G♯ B♭), so the child presses
♯♭ then B for the B♭ in the music; B, a literal ♯ that raised the next note, would have made B♭ "♯ then A". While it
waits the five keys show the names they will write, D, A and C6 are faded and write nothing (a press of one changes
nothing, not even a held key), and the key is down in its ring, selected for a screen reader, as ⌒ is while a join
waits. One tap per note: a note key spends it, at the cap too; 💤 and 😮‍💨 leave it (a rest or a breath before a signed
note contradicts nothing); a second tap, 🧽 (with a waiting join, both at once, nothing erased, and a hold of it goes no further), Play, Listen to me, the
book, the speed panel, ✓ OK and Back on the writing screen (since 2026-12-10) and leaving the tab drop it (`flute.sign_cancel`), and it is never saved. A tap on it while a key
is held waits for the next press and ends the window in which a key let go of goes on (as ⌒ does). The writer knows a
key held by its white key (`Held.key`): the face of E's key goes back from E♭ to E the moment a press spends the sign,
and a 60 ms bounce goes on with the E♭ it wrote; the key's gesture is keyed on the white key alone, so neither that nor
D fading under a finger when ♯♭ is tapped restarts it (its `finally` would let the key go: two screen tests caught that
when the gesture was keyed on the face). A signed name is drawn at 18 sp (22 for a white one), whole at 1.3 times the
text in Croatian on a 360 dp phone. On the staff (Claude's calls, from `staff.html`): a black note sits on its letter's
place (`Pitch.place`) with its own ♯ or ♭, and a white note whose place carried a ♯ or ♭ earlier in the bar
gets a ♮ (`Bars`, the bar is the one the note's first piece starts in; a rest or a breath changes nothing; the next bar
starts clean); a signed step is `ACCIDENTAL_ROOM` (10 dp) wider, the sign centered `SIGN_X` (17 dp) left of the head
(the music font's since 2026-11-24, `StaffSigns.kt`'s drawn signs before), and the pill under it as much wider, so the name with its sign fits. After the final review: the slur
layer counts the room once (a split signed note's later heads stood 10 dp right of where they are drawn, and a slur or tie
from them hung past the head; since 2026-11-17 the step's drawing, the slur layer and the pills' ties all read one
`StaffGeometry.layout`, so they cannot part again); a ledger line beside a sign starts a dp right of it (`StaffGeometry.ledgerLeft`; it ran 3 dp
into C♯4's sharp); and a slur passes under the foot of a sign it reaches (`SIGN_BELOW`, 12 then, 15.5 for the font's signs since 2026-11-24, with `SIGN_SLUR_AIR` 1.5 rather
than a head's 4, so it dips under and does not sag), as one coming down onto F♯ ran through its sharp at every pitch. A
sign right after the time signature has about 3.4 dp of air before its figure, left as it is. The tracker (the review's first
finding): a semitone slurred on a flute off its pitch read as drift, G⌒F♯ on a flute 40 cents sharp leaving F♯ unheard
and G ✋, because a step was measured from the written note's pitch only; now it is measured from the note heard
sounding as well (`NoteOnsetTracker.Rules.stepFromSounding`, `Replay.BEFORE` 0), and all 80 recordings replay exactly as
before with it off and on. A known limit, pinned and left: F fingered for F♯ on a flute 60 cents sharp sounds nearer F♯
and reads as F♯ played low, ⬆️ (in tune and at +40 it is a wrong note); pitch alone cannot tell them apart. Tests:
`NoteSpellingTest`, `FluteNotesTest` (`signed`), `BarsTest` (the signs), `TuneWriterTest` (the sign), `NoteOnsetTrackerTest`,
`ListenRunTest` and `ListenPathTest` (semitone slurs, the limit), `StaffGeometryTest`, `FluteViewModelTest` (the sign's
wiring and cancels), `FluteScreenTest` (the ♯♭ key, the faces, a key held through a change of face, the signs' pixels on
the emulator), `FluteSidewaysTest` (the ♯♭ key on its side). Since 2026-11-18 the keys are letters, the ♯♭ key stands
first in the tools' row, and `FluteNotes.signed` and `written` are gone (`NoteSpelling.blackOf` in `FluteNotes.inOctave`).

Octaves (2026-11-18; spec `docs/superpowers/specs/2026-11-18-flute-every-octave-design.md`, Revision 3; plan
`docs/superpowers/plans/2026-11-18-flute-octave-pills.md`, both local; mockups and `gen.py` in
`.superpowers/brainstorm/41363-1795014466/`). The user: "analyze how to set notes on flute tab to support all octave
covered by fingers, I like how notes are defined in fingers but it should supports 1, 2, 3... and have enough space to
draw notes in notes lines". Three builds in one day, the first two shown by the user to a child and an adult.
(1) Letters with no octave on them (the Fingers tab's names, my pick), each writing the note nearest the last one, and
⬇ ⬆ that moved the note just written (the user's "after", also my pick): "they were not able to find how to change
octave, also notes button should be lowercase eg h1 in croatian (should follow formal way of marking notes)". Nothing
on that screen said octaves exist. Kept as `.superpowers/sdd/2026-11-18-flute-high-notes-key/letters-build.patch`.
(2) Of three layouts drawn at true size (`content/redo-v5.html`: A arrows that stay, B octave pills, C the released
rows and one key) the user took B, then C on my word (beginner tunes cross h¹ and c² all the time, and two octaves in
sight need no switching): the released three rows and a key in the top row that moved them an octave up. "it's not
logical, they had hard time to find eg d3". Kept as `c-build.patch` beside the first. (3) B, the user's own first idea
("it should supports 1, 2, 3"): "go with b approach (with numbers 1, 2, 3, 4) and show d1, d2, d3, d4 depending which
octave is selected". What the two tests teach: a key must say what it writes, and where a note is must not depend on
a rule or a mode the screen does not show; one tap more at an octave crossing is cheaper than either.
The keys (`FluteKeys`): four pills over the letters (`OctavePills`: 48 dp upright since stage 4 of the redesign,
2026-12-11, Android's least touch height, the spec's "bigger by Android's standards" that the user said yes to, and on its
side since stage 5; with a 3 dp shadow and their name at 22, round at both ends; 40 since 2026-11-19: they were 32 and 17 for a
day, and the user found them "very hard to read" and offered the room
from the staff ("maybe if we can reduce size of notes lines section little bit"), so the box gave 8 dp; the 8 dp under
them in their touch area; each names the notes its octave holds, c¹–h¹ c²–h² c³–h³ and c⁴ alone, C4–B4 to C7 in English: they
showed 1 2 3 4 for an hour, until the user's "replace 1, 2, 3, 4 labels with c1-h1, c2-h2, c3-h3, and c4"; the name
shrinks to fit a narrow column), the chosen one in the chosen color (`FluteColors.chosen`, yellow until 2026-12-01) and down, a button heard as "Octave 1" (the note names' own
figure, `noteLabelParts`: 4 to 7 in English; not the range, or the pill of c⁴ and the key c⁴ would be one name) and
selected; seven letter keys, each named for the note
it writes (`FluteNotes.inOctave(letter, signed, octave)`, which `FluteKeys` asks for each letter), off (a gray key, its name in the muted text, since 2026-12-01; faded before) where it writes none (D and A
while ♯♭ waits; in octave 4 all but c⁴, which show d⁴ to h⁴ off, as the flute's range ends at c⁴; with ♯♭ waiting
there, all seven), upright as tall as the writing screen leaves them since stage 4 (call 6, the user's "go with
recommendation" of 2026-12-10: the box stays 257 and the letters take the rest, 89 dp on the least tab, 122 on an
A55 since stage 5 (94 and 127 at stage 4), never under 58, no cap on a phone; on a tablet at most twice their width, "Tablets"; 58 at every height before), on its
side by the same rule as tall as the writing card beside them since stage 5 (138 at 360 dp tall, 189 at 411; every key
`SidewaysGeometry.keyHeight` before, 85 and 88); 12 dp; the tools, a key's 58 tall upright (on a tablet their 72, "Tablets"), in three
groups by what they do since stage 4 (the spec's "The writing screen (upright)", the user's pick of layout 2 of Claude's three
on 2026-12-10, whose drawing said "in three groups the gaps show"): ♯♭ ⌒ and the sticker key, which change a note; 💤 😮‍💨, a
pause; and 🧽, which takes away, alone at the right end. The tools' row is the letters' row, ♯♭ starting under C and 🧽 ending under B; a key's gap inside a group,
the groups spread to the ends at least 16 dp apart, each tool a sixth of what the gaps leave and at most 50, on an upright
tablet a letter key's width (`WritingKeysGeometry.toolWidth`, call 7: 45 dp and the groups 16 apart on a 360 dp phone, 50 and 27 on an A55), floored to
whole pixels so the gaps only grow; the same on its side (50 wide at 372, about 43 at 304). Under 🎹 the places of ⌒, the
sticker key and 😮‍💨 stay empty, so ♯♭, 💤 and 🧽 do not move. Until stage 4 the tools stood in the letters' columns 1 2, 4 5
and 7, one key wide (since 2026-12-09 1 2 3: the sticker key in the third, "Marks and loud and soft on the staff"). A pill acts as the finger goes down
(`FluteViewModel.onOctave`, `TuneWriter.chooseOctave`, `flute.octave`); the chosen one again does nothing at all (no
log, the rejoin window stands). The octave starts at 1, is kept while the app is open (another book, Play and Listen
to me leave it) and is not stored (my calls). A key is its letter: the gesture is keyed on it, `Held.key` holds it and
`FluteUiState.litLetter` names it, so a name changing under a finger (a pill tapped while the key is held, a press
that spends the sign) never restarts the gesture, and the held note goes on sounding and growing; a pill ends the
window in which a key let go of goes on with its note, as ♯♭ does, and drops no waiting ♯♭ or ⌒. Play lights a letter
key only while the pills show the playing note's octave. The tests name a key by the note it writes through a helper
that taps that note's pill first (`key(midi)`), so the older tests keep their meaning.
The staff (a model that leaves every released number alone): a tune above c³ needs room over the box
(`StaffGeometry.roomOver`: 9 dp for each staff step its highest note stands over c³, `HIGH_ROOM` 63 at c⁴, so with its
room the highest note stands where c³ does with none); `TuneStaff` draws everything that much lower (`atStaff`, and the
names, marks, signature and hint offset by it) in a box that much taller. Upright, while the child writes, the box is
the released 257 dp at every height (since 2026-12-10, the redesign's call 6, `WritingBox` in `FluteWriting.kt`; from
2026-11-19 it took what the tab had over its least too, up to 63, so an A55's 653 gave a box of 292 and a tab of 681
the full 320), and it never changes, so the keys never move; the staff is drawn with all the room the box has, and a
tune at full size unless its highest note needs more than that (`restingScale(room, box)`: up to c³ at full size, a
tune above it smaller, 0.80 up to c⁴, the call's cost; on the A55's 292 it was full size up to g³ and 9% smaller up to
c⁴; my call, where the mock drew the whole staff 5% smaller). On a phone on its side writing's card's inside sets the scale
since stage 5, at most 1 (a tablet's cap), the staff in the card's middle (`StaffGeometry.fit`: 0.77 at 360 dp tall for a
tune up to c⁴, 0.93 at 411; the card's height did before, `SidewaysGeometry.restingStaffScale`, 0.96). While the tune runs the staff has only the room its highest note needs and
is no taller than before (`runningScale`, 1.07 up to c⁴; upright since stage 3 of 2026-12-10 the cap of the page's size,
`PageGeometry.scale`, which the first screen draws at rest and in a run; on its side the page too since stage 5, and
`StaffGeometry.fit` is the writing staff's alone), so the listening room keeps its height and a tune up to c³
runs exactly as before; the animal, whose line does not scale, walks higher where 27 dp would put it over more than
4 dp of the top note's head (`animalY`; the builder check of the first design found c⁴ losing half its head, and from
`content/rabbit-v2.html` the user picked "b, higher"; on a phone on its side this holds for tunes up to c³ too, where
the animal at 27 already covered 5.7 dp). The knob and the book button stood in the staff's corner, the knob where it
was and the book centered on the names, until they left the staff (upright 2026-12-10, on its side stage 5).
The tuner and the Fingers tab already covered c¹ to c⁴; the notes game keeps c¹ to c³ (the user: "go with a, your
recommendation"). Tests: `FluteNotesTest`, `TuneWriterTest`, `FluteUiStateTest`, `FluteViewModelTest`,
`StaffGeometryTest`, `SidewaysGeometryTest`, `TabletGeometryTest`, `FluteScreenTest`, `FluteSidewaysTest`, and
`ListenPathTest` (three h³ heard as the same notes two octaves down).

Changing a note (2026-11-24; since 2026-12-12 a step is chosen by a second tap, the caret's, and what of this paragraph
that changed is named in "The caret (2026-12-12)" below; since 2026-11-25 a tie run drawn as one note is chosen, changed
and erased whole, and a tap sounds its whole length: "Sixteenths and ties drawn as one note" above; spec
`docs/superpowers/specs/2026-11-24-flute-edit-a-note-design.md`, plan
`docs/superpowers/plans/2026-11-24-flute-edit-a-note.md`, both local; the look from
`.superpowers/brainstorm/63487-1795518129/content/selection-look.html`). It came out of a brainstorm about reading a
photo of a page into a book (feedback: songs are long and typing them note by note is tedious); the camera is parked,
and this came first because a tune read from a photo will have a few wrong notes, and the sponge only erased from the
end. Of a check step after a scan, a fix on the flute tab and no fixing, the user picked the flute tab, in their
words: "tap on note, mark note as selected and change with note user tap, to unselect tap again and selection is gone,
if note is selected and sponge is tapped remove selected note"; inserting a step in the middle: "not in this feature".
The rule is `TuneWriter.selected`: `select(index)` chooses a step (the same one again lets it go, another moves the
choice, nothing while a key is held or off the tune); while one is chosen a key writes in its place instead of at the
end, at the cap too, its length from the hold at the writing pace as always (so a quick tap makes an eighth, and one
press fixes a wrong pitch or a wrong length), and the choice ends when that key is let go (the user, the same day: "if
user tap on notes it should also deselect currently selected note"; the build had kept it for another try): the next
key writes at the end again, and a wrong hold is fixed by tapping the step again. A bounce of the key, the touch screen
splitting one hold within `HOLD_REJOIN_MS`, goes on with the step it changed, chosen again while it lasts (`goOn`);
💤 pressed again later does not go on with the rest it wrote in the middle, as it would with a rest at the end
(`rejoinable` and `Held.replaces`). 💤 writes a rest there and 😮‍💨 a breath, which ends the choice at once, unless a breath stands beside it (two breaths never stand side by side: `Tune.sanitize` would
drop the second on the next start, and an erase between two breaths takes the second with it); ♯♭, the octave pills
and ⌒ apply to the replacement, ⌒ joining it to the step before it (`TuneWriter.canJoin`, which the ⌒ key's off state
follows, and `joinFrom`, where the dashed waiting arc is drawn from: a slur's end at that note, so under the marks under
its head, `waitingArcStart`, since 2026-12-22; from the head's own foot before, through a staccato dot), and a replacement made without ⌒ is not joined.
While a key is held on the chosen step ⌒ is off and does nothing (`canJoin`'s `held`): the next note is written at
the end, not after the held one, and a join set then outlived the choice and joined that note to the last step, even
a rest (the review of 2026-11-24). A key held at the end joins its note to the next, as before.
Choosing another step, or letting the chosen one go, drops a waiting ⌒ (`flute.join_cancel`, reason select): the note
it would join from changed. A breath is chosen like a note, the lit rectangle behind its face (a yellow disc, then a ring, until 2026-12-12; the final review of the
build found a breath could not be chosen, and a step turned into a breath stayed chosen with nothing showing it). A note joined
to a step that is removed, or that becomes a rest or a breath, loses its join (`replaceAt`, `unjoin`); a note in its
place keeps it. 🧽 removes the chosen step and ends the choice, after a waiting ⌒ or ♯♭ goes first as always; with a
step chosen it reads "Erase the chosen note" and a press that starts then erases once, never repeating on into the end
of the tune (`EraseKey`'s `chosen`, decided as the finger goes down). A screen reader hears "selected" on the chosen
step only, never "not selected" on the others. Play, Listen to me, the book, the speed panel and
leaving the tab let it go, and ✓ OK and Back on the writing screen (since 2026-12-10) (`FluteViewModel.dropWaiting`, the call that drops a waiting ⌒ and ♯♭; on the listening path
this is the one change, and nothing in `ListenRun`, `TuneCheck`, `Listening`, `Joins` or `domain/listen` changed);
it is never saved. The look (the user's pick, A, of three drawn at true size): the step lit as Play and Your turn light
"this note", kept on: the yellow ring on its heads and its pill's yellow outline then (a ring round the pill until 2026-12-11), the lit rectangle since 2026-12-12 ("The stage"); a key held on it added the soft band of writing. Not taken
then: the band kept on as well (selected and held would look the same), which is what the rectangle has done since, at the user's own ask, and an ink frame round the column. Each step of the
writing staff takes a tap in its whole box, the staff's height and the step's width (`StaffStep`'s `onTap`); the
running staff takes none (the knob and the book button kept theirs while they stood in the staff's corner). While a step is chosen the staff does not
follow on by itself (`TuneMarks`' scroll effect is skipped): the chosen step, and a key held on it, would otherwise be
the lit step it follows, and the staff would jump on every tap. Once the step is let go or erased it stays there still,
until the next key writes at the end (the tune changes again) or something is lit (a key held, Play, Listen to me):
the plan had it follow the end again at once, the final review noted that a child fixing several notes of a long tune
would scroll back each time, and the user chose, the same day, "keep where it is until the next key writes at the
end" (`TuneMarks`' `LetGoPlace`). A screen reader hears each step as before, "selected" on the chosen one, and can tap it ("Change this
note", `flute_step_change`). Two more of the user's asks the same day, after trying the build: a tap on the stage
beside the notes lets the chosen step go ("when user tap on white section with metronom and notes, but does not select
any note it should deselct currently selected note": the writing stage's own tap, `onStageTapped`, which a note, the
knob, the book and a drag take before it, and which drops a waiting ⌒ as letting go always does; nothing while a key
is held, as a tap on a step, since the review of 2026-11-24, `TuneWriter.unselect`: a second finger on the stage ended
the choice under the held key, and the staff scrolled to that step and then to the end), and a tapped note
sounds ("when user tap on note it should play that note also": for its written length at the knob's speed, as Play
would play it; a rest is silence; `soundStep`). A note key takes the voice from a tapped note with no note off, and the
rest key, the breath key, the sponge, Play, Listen to me and leaving the stage let it go first, so its end never cuts
what sounds next (`hushTap`; on the listening path this is one call before the run
starts, nothing in the run, and since 2026-11-30, when a note let go began to ring its room on, `startListening`
hushes the voice after it, so the microphone hears neither the note nor its room; the breath key and the sponge since the review of 2026-11-24: a note taken out of the tune
sounded on, a whole note at the knob's slowest for six seconds). A tap while a key is held sounds nothing. Tests: `TuneWriterTest`, `FluteUiStateTest`, `FluteViewModelTest`,
`FluteScreenTest`.

Log events (tag `FA.Flute`): `tone.track_open` (rate, block,
buffer and, since 2026-12-02, capacity frames: the buffer is the part of the track's in use) / `tone.track_closed`
(underruns, and since then the buffer frames it ended with) / `tone.error` (reason; `load_failed` since 2026-11-28, when the
flute's notes cannot be read; `piano_load_failed` since 2026-12-08, the piano's, once), `flute.note` (midi, heldMs,
length, added: false at the cap, joined: joined to the note before, since 2026-11-16; replaced: it took the place of the
step chosen on the staff, since 2026-11-24; inserted: added before the end, at the caret, since 2026-12-12; per note
ended), `flute.caret` (at: the caret's place, `end` at the end; reason: tap, clef, bar, stage, open or erase: the caret
moved by a tap on a step, the clef, a bar line or the card, writing opened, or 🧽; logged only when its place changed, and
not for a key's own move, which its `flute.note`, `flute.rest` or `flute.breath` tells; since 2026-12-12),
`flute.select` (index: the step chosen on the staff, `none` when it is let go; reason: tap (since 2026-12-12 the second
tap on a step, the one the caret stands after, or the tap that lets it go; since 2026-12-15 a bar line's tap is the tap on the step
before it, so the second tap on a bar line chooses that step: `flute.select` has reason `tap`, and the caret's own line, when
the caret moved, is `flute.caret` with reason `bar`); key or breath, the key that changed it (key with an index, after a `flute.rejoin`: the
touch screen split that key's hold, which goes on with its step chosen again); or play, listen, book, speed or leave
when that let it go; since 2026-11-24; and part, since stage 2 of the piano; and ok or back, writing left, since 2026-12-10;
and sticker, a sticker put on the chosen step, since 2026-12-09), `flute.join`
(waiting: true when the ⌒ key set a join, false when its second tap canceled one or there was nothing to join from;
since 2026-11-16), `flute.join_cancel` (reason: rest, breath, erase, select (since 2026-11-24), play, listen, book, speed,
leave or part (since stage 2 of the piano), ok or back (writing left, since 2026-12-10), or stickers (the sticker key opened, since 2026-12-09): a waiting join dropped; since 2026-11-16), `flute.sign` (waiting: true when the ♯♭ key set a sign, false when its second tap
dropped it; since 2026-11-17), `flute.sign_cancel` (reason: erase, play, listen, book, speed, leave, part, ok, back or
stickers: a waiting sign dropped; since 2026-11-17), `flute.stickers` (open; group: note or loud; reason: key, the sticker key itself; group, a group
pill; sticker, a sticker put on; or what closed the face: join, sign, rest, breath, erase, select, play, listen, book, speed,
leave, part, file, ok or back; since 2026-12-09), `flute.mark` (step; kind: staccato, accent, tenuto, fermata, pp, p, mp, mf, f, ff,
crescendo or diminuendo; on: put on or taken off; a sticker placed, since 2026-12-09), `flute.octave` (octave: 1 to 4, when an octave pill changed the octave the keys write in;
since 2026-11-18), `flute.rest` (heldMs, length, added, replaced, inserted (since 2026-12-12), per rest
ended), `flute.rejoin` (midi: the note gone on with, E♭ for E's key when the ♯♭ key wrote it; `none` for the rest; gapMs: a key let go of and pressed again within
`HOLD_REJOIN_MS` (the rest key at any time until 2026-12-13) went on with its note or rest, so the `flute.note`
or `flute.rest` before it was not the end of that step), `flute.breath` (added: false at the cap, at the line's start or beside a breath; replaced: it took the chosen step's place;
inserted: added before the end, since 2026-12-12), `flute.play` (notes,
rests, bpm, time, and since 2026-11-28 leadIn, the count-in's clicks, and tick, whether they sound; since 2026-12-08 piano,
the piano's notes, only when it has any, while notes and rests stay the child's line, never Play's added rest; since
2026-12-09 holds, the line's fermatas, only when it has any; since 2026-12-15 from and to, the chosen part's first and last
step, last and only with a part, which Play then plays alone, while notes and rests still count the whole line and leadIn
is the part's own count-in),
`flute.play_done`, `flute.nap` (part: flute or piano, asleep: true when its picture in Play was tapped asleep, false when
it woke; since 2026-12-08, "The piano in Play"), `flute.part` (part: flute or piano, when the instrument tabs (the 🪈 | 🎹 toggle until stage 5) chose whose
notes the keys write; since stage 2, "Writing the piano"), and with 🎹 chosen the piano's own, each with the flute's
fields where it has one: `flute.piano_note` (midi, heldMs, length, added, replaced, inserted: written before the end, at the
caret, since 2026-12-15) and `flute.piano_rest` (the same without midi) per key ended, `flute.piano_rejoin` (midi, gapMs),
`flute.piano_caret` (at: the caret's place, `end` at the end; reason: tap, clef, bar, stage, open or erase; since 2026-12-15,
as `flute.caret`, logged only when the place changed), `flute.piano_select` (index, `none` when let go; reason: tap, for the
second tap that chooses a step (a bar line's too, since 2026-12-15) and the one that lets it go, and since 2026-12-15 a clef, bar or stage tap that let a choice go;
key, the key that changed the chosen step, logged when the key is let go, a letter's and the rest key's alike, and with the
step's index again when a bounce goes on with it; erase; or part, play, listen, book, speed, leave, file, ok or back when that
let it go; `rest` is gone), `flute.piano_erase` (left: the piano's steps; selected: the chosen step was the one erased, a
silence too; otherwise the step before the caret), `flute.piano_octave` (octave: 2 to 5), `flute.piano_sign`
(waiting) and `flute.piano_sign_cancel` (reason, as `flute.sign_cancel`'s and file), `flute.stop`
(reason: pill, key, erase, leave, speed, book or file, the last since stage 2: a tune from a file came in or was
placed; so every `flute.play` has a closing line), `flute.erase`
(left; selected: the step chosen on the staff was the one erased, since 2026-11-24), `flute.speed_open` (bpm, time: the metronome's, when the knob opens the panel) and
`flute.speed_done` (bpm, time, when OK closes it; leaving the tab with the panel open logs none);
`flute.piano_open` and `flute.piano_fold` (by: tap, or reader for a screen reader's double tap; when the folded strip
opened the piano or ▴ folded it, since 2026-12-17; the silent fold at another slot, a file or another tab logs none);
`flute.clear_ask` (what: all or piano, when a 🗑️ opened its drawer), `flute.clear` (what; flute and piano: the flute's steps
and the piano's notes there were, when Erase erased) and `flute.clear_keep` (what; how: keep, ↩️ Keep tapped, or dismiss,
Back, a swipe down or the scrim; the plan's call P1), since 2026-12-17;
`flute.write_open` (part: flute or piano, when a tap on the first screen's lines opened writing with that part chosen) and
`flute.write_ok` (how: ok or back, when ✓ OK or the phone's Back left writing; since 2026-12-10, spec
`2026-12-10-flute-tab-redesign-design.md`);
for the chosen part (since 2026-12-15, "A part of the tune (2026-12-15)"), `flute.part_choose` (from, to: the part's
first and last step, line indexes; how: hold, a long press and its drag, at the finger's lift; handle, a drag on one of the
band's two handles, at the lift and only when it moved an end; or reader, a screen reader's "Choose a part from here" or "End
the part here", at once; once for each choice that settles, none for a lift with no part) and `flute.part_clear` (reason:
x, the band's ✕; slot, another slot opened; file, a file came into the open slot; tab, another tab chosen, after what ran
was stopped; erased, writing took all the part's notes or left the line with no note; or empty, writing left the line with
no step at all; one line for each part that ends, none when no part stood; Play, Stop, a turn, writing and back, and the
app going to the background log none, as they keep the part);
for the songbook, `flute.shelf_open` (book: the index of the open one, when the tune's tab (or, on its side until stage 5,
the book button) opens the slot drawer; the shelf until 2026-12-10, the name kept as the stable-names rule asks: plan call 3),
`flute.book_open` (from, to, notes, bpm, time: `to` is the book opened and `notes` its steps,
rests and breaths counted, `bpm` and `time` what the metronome was set to, `none` when an empty
book left it alone) and `flute.shelf_close` (book, when the drawer closed with nothing changed: Back, a swipe down, the
scrim, or the open slot tapped), so every `flute.shelf_open` has a closing line but for a drawer closed by a file that
came in or another tab chosen;
for the Load drawer (since 2026-12-11, stage 6 of the redesign), `flute.load_open` (book: the open slot, where a tune
brought in goes, when the tune's tab's 📂 opens the drawer), `flute.load_pick` (which: web or file, a tile picked and the
drawer closed; the browser or the file picker opens after it) and `flute.load_close` (book, when the drawer closed with
nothing picked: Back, a swipe down, the scrim; never `flute.shelf_close`, which is the slot drawer's), so every
`flute.load_open` has a closing line but for a drawer closed by a file that came in or another tab chosen;
for the book files (since 2026-11-26, `data/books`), `flute.books_converted` (books: how many books an older build
kept in the settings were written as files, failed: how many could not be; logged when there were old books to
convert, which is once unless a write failed), `flute.book_unreadable` (book, with the exception: a file that cannot be
read, taken as an empty book and left in place) and `flute.book_save_failed` (book, with the exception: a write that
did not land, the old file kept);
for a file opened with the app (since stage 2, 2026-11-26), `flute.file_open` (type: how the sender labeled it, `none`
for no type; bytes: how many were read; from `data/musicxml/FileOpener`, never the file's name or address),
`flute.file_refused` (reason: not_a_tune, not_written_yet, off_the_flute or too_long; since 2026-12-02 its cause too: gaps, key,
doubles, below, uneven, steps), `flute.file_placed` (book: the open
slot it went into, since 2026-12-10, when a tune goes there as it comes; a tapped book before,
replaced: whether a tune was written over, notes: its steps, key: the key signature's fifths, pickup: in sixteenths);
`flute.file_dropped` (a waiting tune let go) was written until 2026-12-10, when nothing waits any more; and for
the Load drawer's 🌍 (since 2026-12-11; the credits' Tune library button from 2026-11-27 until then, logged here as the
frame has no tag of its own), `flute.library_open` (opened: whether a browser took the page, false on a phone with none);
for Your turn, `flute.listen` (notes: how many notes the child's whole line holds, with a part too, as `flute.play`'s;
from 2026-11-16 to 17 also listenLevel, and a `flute.level` line; since 2026-11-27 countIn: the count-in's clicks, run:
beat, and tick: whether the run's tick sounds; since 2026-12-16 from and to, the chosen part's first and last step, last
and only with a part, which the run is then over alone, while countIn is still the bar's clicks, the clicks up to the
part's first step being the lead-in), and since 2026-11-27, on the beat ("Your turn on the beat" below):
`flute.listen_refused` (reason: tick, the
player would not start the run's tick, so there is no run; at `w`; since the final review of 2026-11-27 the session is
already open and closes empty with this line in it), `flute.timing` (source: sound, clock or none, where the clicks'
time came from; anchorMs: where the count-in's first click is heard on the run's timeline, none when nothing measured
it; lagMs, since 2026-12-02: how long after the clocks' time the count-in heard the tick, which anchorMs then holds,
none when it measured nothing; on the first frame after the count-in, and since the final review again whenever the
source changes, as when the clocks first give a time after the count-in), `flute.given` (index; mark:
what the step earned, first_try, retry, high, low, short, long, tongued, early, late, other or nothing, or long when
its mark changed; heard: the note heard for it, for another note the one heard instead; offMs: how far its start was
from its time's start, the detector's lag taken off (`onsetLagMs`, since the final review), none when the clicks' time
is not measured; soundedMs: how long it sounded; cents: its pitch off
the written note; each none when not known; one per mark given or changed) and `flute.tick` (on: the bell in the speed
panel turned). The old run's, which `ListenRun` wrote until 2026-11-27 (its code was removed in Task 12, 2026-11-27):
`flute.changed` (index, mark: long; soundedMs,
writtenMs, cents: a note's mark changed after it was given; since 2026-11-16), `flute.heard` (index, expected,
heard, fresh: whether the note began after a gap or a stop rather than by a step, verdict: right,
retry, ignored or wrong, per new note the tracker reports: the pitch, at the onset), `flute.held` (index, heldMs:
the note sounded long enough and earned its mark; since 2026-11-11; mark: first_try, retry, high or low (or tongued,
since 2026-11-16), and cents: the
median of its readings off the written pitch, since 2026-11-14), `flute.short` (index, heldMs, needMs: it
stopped before that, "⏳ Too short, hold longer"; faded: it had faded away first, "Maybe out of air?"; since 2026-11-13;
mark: short when the run moved on, none when it waited, since 2026-11-14),
`flute.heard` also carries cents (where the note locked, from expected; since 2026-11-13), `flute.repeat_forgiven` (index: a
written repeat of the note just judged passed over with a faint star because the note after it
was heard, once per such step); and for both,
`flute.listen_summary` every `ListenRules.SUMMARY_FRAMES` frames and once more at the end (the
tuner's summary fields plus gate, expected and hearing: the line that says whether a child's tone
passed the gate at all, and since 2026-11-10, in `faint`, how many frames had a clear pitch but were under the
level of a flute at the phone), `flute.hearing` (hearing, levelMean, when it changes), `flute.listen_done`
(stars, retries, when the last note is earned; since 2026-11-14 also high, low and short, the marks of each kind (and
long and tongued, since 2026-11-16), and
bpm, pairs, knob and speed: the child's speed, the note pairs it rests on, the knob's, and whether the line about it
shows; since 2026-11-27, on the beat, when the run ends by itself after its last note, also early, late, other and
nothing, and often: missed, late or early, the ended screen's line, none for none, while bpm, pairs, knob and speed
went with the old run), `flute.listen_stop` (reason: pill, key, erase, leave, speed, book, file or help (the robot, 2026-12-23), and since 2026-11-27
tick, the run's tick ended by itself, or silent, the run ended by itself after two bars of nothing, with no
`flute.listen_done` then; so every `flute.listen` has a closing line;
over: the run had ended and only its screen stood, since 2026-11-14, with its one line until 2026-12-11; since then every
run that ends by itself keeps its screen, so after its `flute.listen_done` or its `silent` line a second
`flute.listen_stop` with over=true, outside the closed session, says what closed the screen), `flute.listen_error` (message, when
the microphone fails: listening ends cleanly) and `flute.mic` (granted, the phone's answer about the
microphone on this tab). The engine's `mic.open` / `mic.close` stay under `FA.Tuner`, and the run's tick's
`metronome.start` (owner=RUN, audible: whether it sounds) under `FA.Metronome` (`audio/metronome/CLAUDE.md`). A debug
build adds `session.open` (path: where this run's session folder is) and `session.error`
(message: a write failed, the session was dropped, the run went on), from the recorder (the `sessions` skill),
and inside the session log alone `session.reopened` (frame, samples, rate, source: the microphone opened
again inside one session, which no run does and a Hold round does when Pick is opened in the middle; the audio keeps
the first opening's rate so the rows still line up with it, and `samples` says where in it the opening begins).

## The length goes round (2026-12-12)

The user, 2026-12-12: "if duration is longer than wanted only way to fix it is to remove note and start over, duration
should cycle, when full bar reached it should start from shortest duration" (spec
`docs/superpowers/specs/2026-12-12-flute-writing-caret-and-length-round-design.md`, "The length goes round"; stage 1 of
that change, the caret is stage 2). A held key's note grows as before up to the top, then comes round to a sixteenth and
grows again for as long as the key is held, and takes the length shown when it is let go; the flute sounds all the while,
whatever the picture shows. Counted at the writing pace, as every hold.

- **The top** (the user's pick i, of i and ii) is the longest of the six that fits one bar of the tune's time
  (`HoldLength.top`, `ScoreWriter.holdTop`): a whole in 4/4, 2/2, 5/4, 9/8 and 12/8, a dotted half in 3/4, 6/8 and 7/8, a
  half in 2/4, a quarter in 3/8. Turned down: what is left of the bar, since the same hold would give different notes by
  where it starts, and a held note over a bar line (2026-11-25) would need ⌒.
- **The rounds** (pick b, of a and b): the first is the old timing up to the top (174, 347, 693, 1154, 1616 ms in 4/4),
  and the top stays two beats (to 2538 ms); in later rounds each length below the top stays one beat and the top two
  (in 4/4 a sixteenth at 2539, an eighth at 3000, a quarter at 3462, a half at 3924, a dotted half at 4385, a whole from
  4847 to 5769, then round). Turned down: every round like the first, whose sixteenth and eighth show for 173 ms each,
  too quick to catch a second time; and one beat per length from the press, which would undo the quick-tap sixteenth.
- **Why two beats at the top**: a long note let go a little late stays long. Before, any hold over 1.6 s was a whole
  note for sure; now the two beats are the cushion.
- **What it costs** (named to the user): a note longer than a bar cannot be made in one hold (a whole in 3/4, a dotted
  half or a whole in 2/4, a half or longer in 3/8); it takes ⌒ and the same note again. A rest needs no ⌒: the rest key
  pressed again adds to its silence (below).
- The same round for the rest key, for ⌒ then the same note (the added part goes round, `Held.base` plus the round's
  length), a bounce of the key (counted from the first press, so it goes on in the same round) and the piano's keys
  (`PianoWriter` reads `ScoreWriter.holdTop`, so its top is the score's bar too). `flute.note`'s `length` is the length
  written, after the round; its `heldMs` says how long the key was held.
- **The rest key pressed again after a pause adds to its silence** (since 2026-12-13; the stage gate's review found it,
  the user's yes to (b)). As the round was first built, the rest key went on with its silence however long the pause
  (the rule of 2026-11-04, above), from the length it had: past the top that came round, so a whole rest pressed again
  for 0.7 s became a sixteenth, a rest longer than a bar could not be made, and the same key added or replaced by state
  the child cannot see (an octave pill in between ended the window). Now the rest key goes on only inside
  `HOLD_REJOIN_MS`, as every key does; past it the press is a hold of its own, which `Line.order` adds to the silence
  beside it at the caret (the one the line ends in, with the caret at the end): a silence never comes out shorter, and two bars' rest in 2/4 is two holds. What it costs: a quick
  second tap adds a sixteenth where it added nothing. The reason of 2026-11-04 still holds: a long flat-finger hold that
  a phone reports in pieces further apart than the window is still one silence (rests side by side are one since
  2026-11-26), now as long as its pieces added up, each at least a sixteenth, where it was one hold going on. Not looked
  at on a phone yet: a long flat-finger 💤 hold on the A55, read from `flute.rest`. A screen reader's second activation
  of 💤 adds another quarter, where it added nothing.
- **The view model's timer** (`growing`) has no end: it waits for `HoldLength.nextChangeMs` again and again until the
  release cancels it. Each change is counted from the larger of the waits added up and the time the clock says the key
  has been held, so a wait that ends late on a phone never adds up lap after lap until the length shown is not the one
  the release writes. With no end to it, a coroutine test's last drain of the scheduler would run it forever whenever a
  test ends, or fails, with a key down: the flute's view model tests take a `runTest` of their own
  (`runTestStoppingModels`, `FluteVmTestBase.kt`) that stops every model they made when the body ends. It does not
  help inside the body: `advanceUntilIdle()` with a key held never returns either, so a test with a key down advances by
  a time. And the work a model still had pending when the body ended no longer runs in the last drain, which used to
  surface a crash there.

## The caret (2026-12-12)

The user, 2026-12-12: "editor is confusing, it's unclear where note will be added, also if duration is longer than wanted
only way to fix it is to remove note and start over, duration should cycle, when full bar reached it should start from
shortest duration, I think we should show caret similar like text editor does" (spec
`docs/superpowers/specs/2026-12-12-flute-writing-caret-and-length-round-design.md`, plan
`docs/superpowers/plans/2026-12-12-flute-writing-caret-and-length-round.md`, both local; stage 2 of that change, the length's
round is stage 1, "The length goes round" above). Picked from the app's own pictures (the probe in
`.superpowers/brainstorm/caret-2026-12-12/`): **C**, a caret and a second tap that chooses, of A (a caret at the end only)
and B (a text editor's caret, no chosen step); **the thin blue bar**, of it and an empty dashed slot a beat wide (which
pushed the notes after it right); and for the round **b** and **i** (above).

- **The rule is the writer's** (`ScoreWriter.caret`, `domain/edit/CLAUDE.md`): a place between steps, 0 to the line's
  length, never saved, at the end when writing opens (`caretToEnd`), another book or a file comes, and the line empties. The
  taps (`tapStep`, `placeCaret`): a tap on a step puts the caret right after it; a tap on the step it already stands after
  chooses that step (the old choice, the lit rectangle, the caret hidden); a tap on the chosen step lets it go, the caret
  after it; the clef and the time figures put it before the first step, and so do the row's few dp before its first step
  at the row's start (`beforeFirstStep`, the stage gate's review of 2026-12-13: they reached the card and sent the caret to
  the end), before a first step under 48 dp wide too, whose touch target, never less, reaches over that room and sees the tap
  first: it hands one before its left edge to the clef (`StaffStep`'s `onTapBefore`; since 2026-12-15, the user's "yes put
  caret in front of first note in that case", asked at stage 2's hand-over), the card beside the notes at the end. A bar line's
  tap is the tap on the step or breath before it (`onBarTapped` gives `tapStep` its index, since 2026-12-15, the user's yes): the
  caret right after it, and where the caret stands there already, the step chosen; it is silent, as the bar line is not the
  step. The last bar line, drawn after a full last bar, is a bar line too, on the flute and on 🎹 alike, so with the caret at
  the end a tap on it chooses the last step (`FluteViewModelTest`, `FlutePianoWritingTest`; the piano's
  slot at its end gives its last step in `PianoWritingGeometry.stepBeforeBar` as one between two steps gives the step before
  it, `PianoWritingTest`). A tap on a step still sounds its step. Why after the tapped step and not on its nearer side, as
  a text editor does: half a step is under 15 dp wide upright, about 9 on its side, so a child's tap would often land a
  place off.
- **The spec's six calls.** (1) The second tap reads the caret, not a count of taps, so the note just written (the caret
  follows it) is chosen by one tap and fixed by one key, as before. (2) A key with nothing chosen always adds a step of its
  own: in this model a slur between two notes of one pitch is a tie, and `Line.order` merged a forgotten note into its
  neighbor; the one merge kept is a waiting ⌒ and the step before's pitch, a tie, and 💤 beside a silence lengthens it.
  (3) A note added inside a slur joins it on both sides, but on a side whose note has its pitch, where the slur breaks. (4)
  The staff's place, below. (5) Writing opens at the caret, the end: the place the first screen left (since 2026-12-10,
  `RowPlace`, call 14) is not carried in, as a caret off the card is the problem this fixed. (6) Nothing moves for the
  caret (changed while planning and okayed by the user before the build): the drawing's 9 dp of air after a bar line came
  and went with each tap and slid the steps after it under the finger, and one that went away left of a tapped step moved
  that step 9 dp, so a quick second tap of C landed on its neighbor. The caret is a layer over the row, as the beams are
  (`StaffCaret.kt`'s `CaretLayer`): between two steps on their boundary, on a bar line inside the tune over it (3 dp wide
  and down into the names row, so while it blinks off the bar line shows), at the end 4 dp past the last step or 6 past a
  last bar line, in an end room the writing staff always has (`CARET_END_ROOM`, 14 dp after the row's own 4: the brief's
  reading of the spec's "14 dp always", as the probe the user saw drew a 14 dp caret after the 4). Whether the bar is read
  as a bar line is judged on the emulator's pictures for the user; the fallback, air given to every bar line of the writing
  staff (still nothing moving on a tap), is to be shown to the user before it is built.
- **The look**: 3 dp, round ends, from 2 dp over the band's top to under the names (with no names row, just under the staff),
  in `FluteColors.caret`, Listen to me's blue by day and #8DB6FF at night, never the ink (`ThemeContrastTest`: 3 to 1 on the
  card at least, 6.1 and 7.0 as built). It blinks 530 ms on and 530 off, starting shown and again on every move, and stays
  shown while a key is held; an infinite transition's frames, which a screen test's clock leaves shown, read in the draw
  phase with hard steps, so nothing recomposes for it. Not drawn while a step is chosen, on the empty staff or on any screen
  but writing; the piano's writing stage draws the same bar since 2026-12-15 (below).
- **The staff's place** (`TuneStaff.kt`'s `WritingPlace`, `StaffGeometry.writingMove` and `writingAnchor`; since 2026-12-15 the
  rule is `WritingRowPlace`'s, one composable that the flute's `WritingPlace` and the piano's `PianoPlace` call, with
  `WritingSeen` saying when a row looks at where it stands; the first screen's and a run's rules are untouched). It moves only
  when a key or 🧽 writes: a step held in the line's middle and on the row
  moves it on only as far as its head needs, with half the knob's box after it, never back as its length goes round, and
  never to the anchor, which would move the steps before it on every key; a step held at the line's end goes to the anchor
  as before, where the row's end stops it; else it goes to the anchor (the note before the step before the caret, so that
  step and the caret stand second; the line's start at caret 0; with a breath before the caret the note before the breath,
  found by `markOf`, as `StaffLine.anchor` finds no breath and sent the staff to the tune's end: the stage gate's review)
  only when the caret, or the start of the step before it, has left the row, so a held 🧽 walking back keeps the step it
  takes next in view. A key let go is a write too (the stage gate's review): while it was held only its head was
  followed, so its tail and the caret may stand past the edge, and its release brings the caret back by the same rule,
  the tune changed or not. The caret, the anchor and the scroll are read as they are when it moves, and that effect is not
  keyed on them. A chosen step holds it, as before. **A tap brings the caret into view** (since 2026-12-15, the user's
  answer at stage 2's hand-over: "it should behave exactly same as text editors, user can scroll and leave caret outside of
  viewport, but if user tap caret should be there"; `StaffGeometry.tapMove`): a tap that leaves the caret off the card moves
  the staff, and nothing else does but a write; a drag leaves the caret where it is. Past the right edge by less than a row
  (a step cut at the edge) the staff moves on only until the caret is on the card, its right edge 1 dp in (`TAP_EDGE_AIR`;
  its middle 2.5, the caret being 3 dp wide), as a text editor scrolls, so the step moves by little more than its hidden part and a second tap at the same spot lands on it
  again, but within about 2.5 dp of the edge (the spec's reason for a tap that never moved the staff; standing the caret
  14 dp in, where the caret at the end stands, put a second tap at the edge of a cut quarter on the next step, which a check
  before the hand-over showed); a step that ends a bar is the exception, on both staves: its caret stands on the bar line, 5 dp
  past the step's end (half the bar slot's 10), and the staff moves until the caret's right edge is 1 dp in, so the bar line's
  middle is 2.5 dp in and the step's edge 5 + 1.5 + 1 = 7.5 dp in at full size (6 at the 0.8 a c⁴ tune is drawn at: the slot,
  the caret and the air all scale; 7.5 on the piano stage); a second tap within that distance of the edge lands on the bar
  line's slot, whose tap is the step's too (since 2026-12-15, the user's yes: a bar line's tap is the tap on the step before it, so
  the second tap there chooses the step; until then it put the caret after the step again, and a child who tapped the same spot
  twice never chose the step; no move could stand the step itself under the spot, as the bar slot's middle, where the caret
  stands, would have to leave the card); further, or past the left edge, it goes to the anchor: the clef's tap
  to the tune's start, the card's to its end, a chosen step let go by the card's tap included (where the user kept the staff
  still on 2026-11-24: their rule of 2026-12-15 is the later). A chosen step hides the caret, so the tap that chooses one
  moves nothing. A tap's move is made at once, never animated as a write's is: a row still scrolling takes a finger's down
  for itself, and on the emulator a second tap 150 ms after the first, to choose the step, was lost (the JVM's row gave it to
  the step, so only the emulator's run shows it). A staff that comes after the first screen's is writing opened: it goes to the caret and
  the carried place is let go (`LetGoPlace.release`), so OK brings the first screen back at its own start; after another
  writing staff (a turn of the phone, or back from 🎹) the child's place stays, as before. A drag and a tap (the caret moved,
  a step chosen or let go, no key held) are the child's place (`LetGoPlace.placed`), kept by the first screen, a turn and the
  piano's row after a switch to 🎹 inside writing (`PianoOpening.At`) until the tune changes, as a step let go was. Seen on the
  emulator on 2026-12-13, until a tap brought the caret into view: a tap on the clef or on the card with the tune's start or
  end off the card put the caret where
  nothing showed it until a key wrote.
- **What of 2026-11-24 it replaced**: "No adding a step in the middle" (the user then: "not in this feature"), the one tap
  that chose a step (now the second), the next key "written at the end" after a choice was let go, and the staff's "keep
  where it is until the next key writes at the end", which held only because every key wrote at the end; it holds now
  where the caret stays on the card. 🧽 with nothing chosen is a backspace from the caret (it erased the last step), off at
  the line's start but while a ♯♭ waits, which it drops there as anywhere (the stage gate's review), and a press that
  erased nothing answers false, so a hold ends there (`eraseLast`); ⌒ joins from the step before the caret and a sticker
  goes on the last step before it that is not a breath (both took the last step).
- **Speech** (spec "Speech and words"): each step says what it said, with the action "Write after this note"
  (`flute_step_write_after`), or "Change this note" on the step the caret stands after and on the chosen one ("selected"
  too); the clef area "Write before the first note" (`flute_clef_write_before`), as its name and its action, under the key
  signature and the time figures, which keep their own; the caret "Next note goes here" (`flute_caret`), no action. A bar line
  takes a tap but is no stop for a screen reader: the step before it offers the same. The first screen's steps, whose tap
  opens writing, keep "Change this note". 🧽 says "Erase the note before where the next note goes"
  (`flute_erase_before_caret`, the stage gate's review: "Erase the last note" was false mid-tune) with the caret before the
  end, "Erase the last note" at the end (the piano's keys too since 2026-12-15, one rule over both parts, `FluteUiState`),
  "Erase the chosen note" with a step chosen. Croatian (informal): "Piši iza ove note", "Piši ispred prve note", "Ovdje ide
  sljedeća nota", "Obriši notu ispred mjesta za
  sljedeću notu".
- **Logs**: `flute.caret` (at, reason: tap, clef, bar, stage, open, erase), logged only when the place changed; `inserted`
  on `flute.note`, `flute.rest` and `flute.breath`; `flute.select` reason tap for the second and third taps ("Log events"); the
  piano's are the same under `flute.piano_` names since 2026-12-15 (`flute.piano_caret`, `inserted` on `flute.piano_note` and
  `flute.piano_rest`, `flute.piano_select`).
- **The 🎹 stage has it too** (since 2026-12-15, spec `2026-12-15-piano-caret-design.md`; "Writing the piano" for the stage's
  own rules). What the two staves share is one piece of code each, so they cannot disagree: the taps' table (`CaretTaps.tap`,
  in `domain/edit`), the caret's layer (`CaretLayer`, handed its top, foot and scale by the staff that draws it), the lit
  rectangle's fill and corners (`drawLitRect`, a radius parameter, each staff saying where it stands), the place's rule
  (`WritingRowPlace` and `WritingSeen`; each row hands only where its caret, the step before it and a held step stand, and its
  opening), the tap targets and words (`StaffTaps.kt`: `ClefTap`, `beforeFirstStep`, `stepTap`, `stepActionLabel`,
  `stepAction`) and the sponge's words and on/off (`FluteUiState`, read through the chosen part). The two writers and the two
  drawings stay apart: a line of items against timed notes that overlap, and one line of single notes with slurs, beams, marks
  and the animal against two staves with chords and two hands. The flute's writing staff is unchanged to the pixel by the move
  (its writing screens compared picture by picture before and after, byte for byte).
- Tests: `ScoreWriterTest` (the caret's table, insert, slurs, erase, a random walk over every key), `FluteViewModelTest`,
  `FluteUiStateTest`, `StaffGeometryTest` (`caretCut`, `caretX`, `writingAnchor`, `writingMove`), `ThemeContrastTest`,
  `FluteWritingScreenTest` (where the caret stands, a tap moving no step, a key at a caret, a backspace walk, the end room,
  the clef's and the bar lines' taps and words, the strip before the first step, before a short one too, 😮‍💨 and a long
  note let go near the right edge, the sponge's words and a held sponge down to the start, and since 2026-12-15 a tap
  bringing the caret into view: the clef's, the card's, a whole note's and a quarter's cut at the right edge, each tapped
  twice, the quarter's also 150 ms apart), `FluteSidewaysTest` (a turn keeps a drag's and a tap's
  place, and the caret after a breath),
  `FluteScreenTest`, `FluteFirstScreenTest`.

## Marks and loud and soft on the staff

Since 2026-12-09 (spec `docs/superpowers/specs/2026-12-09-flute-marks-and-dynamics-design.md`, "The staff"; plan
`docs/superpowers/plans/2026-12-09-flute-marks-and-dynamics.md`, Tasks 5 and 6). Where each mark stands is `MarkGeometry`, in
the staff's dp at scale 1; the drawing is `StaffStickers.kt`. Every number is a first value for the A55 gate.

- **Where each stands.** Stems are always up. Staccato and tenuto stand under the first head, staccato nearest, each moved
  into the space under a staff or ledger line it would sit on (`LINE_DODGE`); the accent under the staff
  (`ACCENT_UNDER_STAFF`), or under the head and its marks when that is lower; the fermata over the last head's stem or over
  the staff, whichever is higher (a rest's over the staff; a whole note's as high as a stem would reach, `fermataTop` not
  knowing the written value), and over the beam where its note is under one (since the review of 2026-12-22: a beam runs
  through the higher end's stem top, so a lower note's stem grows up to it and the fermata stood through that stem and the
  beam; `fermataBeams` hands each such step the beam's top edge at its highest under the fermata's
  width, and `StaffGeometry.roomOver(score)` counts the room by the group's highest stem, `MarkGeometry.highestFermata`). pp to ff are centered under the first head, by their ink's middle (`MusicSymbols.LoudInk`: the
  italic letters lean past their advance), on one line `LOUD_OVER_NAMES` (12) over the names. The marks are at the heads' em
  (`MARK_SHARE`), the loudness marks at three quarters of the staff's (`LOUD_SHARE`), drawing 2's sizes.
- **Hairpins** have no end of their own (`hairpins`): each runs to the next item with a loudness mark or a hairpin, else to
  the end, so erasing the mark it ended at carries it on. Two lines, `HAIRPIN_OPEN` (12) open, `HAIRPIN_WIDTH` thick, their
  middle `HAIRPIN_OVER_BASE` over the loudness line's baseline, from `HAIRPIN_END_AIR` after their item's loudness mark (or
  `HAIRPIN_LEAD` before its head) to `HAIRPIN_END_AIR` before the next mark (or the end of the last item's room). One with
  less than `HAIRPIN_LEAST` (8) of room (under short notes side by side the two marks leave none) is drawn that long, its
  middle midway between the marks, touching their air: a hairpin the child stuck on is always seen (the final review of
  2026-12-09; until then it was not drawn). "The end" is the end of her own last item: the first screen's page adds a rest
  up to the piano's end (`owned`, the items that are the tune's), and a hairpin never ended ran on under all of it (252 dp
  past her last note in its test; since the review of 2026-12-22, the user's pick; `hairpinShapes`' `owned`). Known: the steps are not widened for loudness marks, so two of them on short
  notes side by side (mp and ff on two sixteenths) touch, and a hairpin between them is lost in them: left so at the
  user's word (2026-12-10, "go with recommendation").
- **The ink.** Every mark is the staff's ink (`markInk`), the current note's too: its letter's color goes to its head, stem,
  flag, dot and sign only (the spec's call).
- **Under a slur** the marks stand inside it: the slur passes under them (`slurFor` clears their foot), and an end head with
  marks starts or ends it `SLUR_UNDER_MARKS` under their foot. The room under the staff counts `SLUR_ROOM` (10) for a slur
  under a marked note or a loudness mark, so a loudness mark stands under the slur and the slur keeps `SLUR_PILL_AIR` over
  the names, whose floor moves down with the room (`slurCurve`'s `floor`). Marks under a tie are not moved for it.
- **The room under the staff** (`MarkGeometry.under`, at most `UNDER_MOST`, 24): what the marks and the loudness line need
  under the notes, with `NAMES_AIR` (3) over the names; none for a tune with nothing under the staff, which draws as before
  to the pixel (the probe of Task 5 and 6: 35 pictures byte for byte). The writing staff stands that much higher in its box
  (`restingScale` counts it, and on its side `StaffGeometry.fit`; `belowToggle` did too, with a fermata over the top note,
  until stage 5), so a tune with low marks may be drawn a
  little smaller (the user, 2026-12-09: "yes, that's fine"); the running card and the duet's card grow by it at the bottom
  (`duetScale` until stage 3 of 2026-12-10, when the page's size took its place, `PageGeometry`; `tuneStaffHeight`), the names, Your turn's marks row, the lit rectangle's foot, the arcs under the pills and the book
  going down with it. The names keep their 11 dp floor below scale 0.647 (`nameMost`). Known: at the cap, c¹ with a staccato
  or an accent and f, ff or mf under it needs more than 24 dp, and the loudness mark stands over the foot of its marks
  (`MarkGeometryTest` pins it); a loudness mark under the writing staff's last note may stand past the row's right edge.
- **What scrolls.** A step draws its own marks and loudness (`drawStickers`, from `drawStep`), so they leave with it; the
  hairpins are a `RowLayer` over the row, as the slurs, clipped at the row's sides only, so one whose start has slid out is
  drawn from the row's edge, and no node is ever as wide as the row.
- **The sticker key** (Task 7, `StickerKeys.kt`, the rules `ScoreWriter`'s): the last of the tools' first group, after ⌒
  (since stage 4 of the redesign, 2026-12-11; in the tools' third column, between ⌒ and 💤, before), upright and on its side; not there with 🎹, as ⌒ and 😮‍💨 are not; off (a gray key) with no step to put a sticker on
  (`FluteUiState.stickerKeyOn`, read from the score through `ScoreWriter.stickerTarget`, so a book, a placed file or a new
  beat never leaves it stale). Its picture is the music font's fermata over a p, (a) of the side drawing's three: built as
  the default, and kept as built at the user's "go with recommendation" (2026-12-10; no pick among the three was asked
  for then); one drawing (`drawKeyFace`) to redraw should they pick another.
  Down (the face open) it is ♯♭ waiting's look: its own fill sunk in the yellow ring (`TapKey`), not the chosen color.
  A tap stops a running tune (reason `key`, as every tool key), silences a tapped note, ends a held key and opens the face
  on the group used last ("On a note" at the app's start; kept, never stored), dropping a waiting ⌒ or ♯♭; a second tap
  closes it.
- **The second face.** The first two pills are the groups, the picture each: "On a note" (accent, dot, line, fermata) and
  "Loud and soft" (p, a small crescendo, f), the shown one chosen and down as an octave pill (`KeyPill`, the octave pills'
  own); the other two places are empty. The letter keys show the group's stickers from C, each what it writes (`StickerFaceKey`):
  a black head with its mark under it (the fermata over it); pp to ff; a crescendo's wedge for the hairpin; "On a note" leaves
  keys 5 to 7 empty. A sticker that would write nothing (staccato, accent and tenuto on a rest) is a gray key
  (`FluteUiState.stickersOff`). Every picture is drawn in dp at a fixed size, and only smaller where its key or pill is
  narrower (`StickerPicture`): at twice the text nothing grows. No key moves: the tools stay, and the face's keys stand in
  the pills' and letters' own places (`StickerKeysTest`).
- **A sticker** goes on the chosen step, else the last step before the caret that is not a breath (the line's last, with the
  caret at the end; since 2026-12-12), through `save()` (so Your turn's marks go);
  the face closes and the choice is let go (`flute.select` reason `sticker`). Closing the face writes nothing: ⌒, ♯♭, 💤,
  😮‍💨 and 🧽 only close it (a held 🧽 goes no further, as after a waiting ⌒: the next press erases; since 2026-12-10, the
  review's finding that a hold erased from its first repeat, each erase saved with no undo), a step tapped closes it and
  takes the caret or the choice as every tap does (it was chosen at once until 2026-12-12), as does a bar line's, the tap
  on the step before it, and the clef and the card beside the notes close it as they move the caret and let a chosen step go (`flute.stickers` reason `select`;
  the final review of 2026-12-09: the face never outlives the step it writes on), and Play, Listen to me, a file, the book,
  the speed panel, 🎹, ✓ OK and Back on the writing screen (since 2026-12-10, reasons `ok` and `back`) and leaving the tab
  close it through `dropWaiting`.
- **Play sounds them** (Task 8; `domain/perform/CLAUDE.md`): a tune with no mark plays as before to the ms; in one with a
  loudness mark, a hairpin or an accent each note has a level (`Levels`, ff today's level and mf 0.7 of it, so an unmarked
  note there plays softer than before: the spec's call, there is no room above), a glide moving it too, and a hairpin over
  one note swelling within it (since 2026-12-10, the user's yes: the long-note exercise, p < on one long note); staccato sounds half
  its note, tenuto all of it, a fermata holds its note (both parts wait, and the animal on it) and `flute.play` says `holds`.
  The levels are first values, for the ear on the A55's own speaker.
- **Your turn forgives them** (Task 9, the test build's approach 3; `domain/flute/CLAUDE.md`, "Rule 7, mark by mark"):
  in the test build the written time stayed and the tick ran on (it waits since Task 11, the next item); a staccato note is never ⏳, a fermata's never ✋, the note after its hold (rests
  between aside: the hold eats them) never ➡️, and the note after a staccato note never ✂️, as Play strikes it fresh (the
  final review of 2026-12-09). A session keeps `staccato` and `fermata` on its tune lines.
- **The tick waits at a fermata** (Task 11, 2026-12-10, at the user's "go with task 11" after the test build; the spec's
  approach 1). Your turn's timetable has the holds Play has (`Holds.of`: the held item's length, at least a click, at most
  a bar), and its tick the same (`MetronomePlayer.start(…, holds)`, counted from the session's first click). Through a hold
  no click falls and written time stands still: the animal waits on the held note, the live bubble stays under it, and
  the next note's time is the hold's end, when the tick comes back on the bar's own beat. A start in the hold counts as
  far before the next note as it began, so one just before the tick comes back is on time and a breath and the held note
  again early in it are the held note's. A child who does not wait (a hold cut short, or played straight through) is
  heard on their own time and told so: every note after the hold ⬅️ until they are back on the tick (one on time for its
  note there ends it, so a child who came in early and then followed the tick is ⬅️ once), and at the end "⬅️ Often
  early. Wait for the tick"
  (the final review of Task 11, where the first build gave them another note, nothing heard and "🐢 Try a slower
  speed"). A hold never makes a note too short (rule 1 reads the written end) and is not the
  child's silence, and a repeat's quarter beat is as long as unmarked. The clocks and the tick's lag are measured
  by the waited times, so the beat after a hold is where it was. `metronome.start` and the session's `session.pulse` say `holds`, only when there are any, and a replay waits only
  then: the sessions of the test build of 2026-12-09, whose tick ran on, replay on written time. A tune with no fermata is
  the run of before to the bit (`BeatRunHoldsTest`, `TimetableHoldsTest`, `ClickSchedulerHoldsTest`).
- **The screen reader.** A step says its marks after its name and length and before what it earned (`markWords`): the
  articulations, the fermata ("pause" / "korona"), the loudness, then "crescendo begins" / "počinje crescendo". The words are
  the stickers' own names (`articulationWord`, `loudnessWord`).

## Your turn on the beat

(At a fermata the tick waits through its hold since 2026-12-10: "Marks and loud and soft on the staff", "The tick waits
at a fermata", and `domain/flute/CLAUDE.md`, "The tick waits". Everything below holds between the holds.)

(Over a chosen part since 2026-12-16 the run's timetable, its marks and its end are the part's: "A part of the tune
(2026-12-15)", "Listen to me with a part". Everything below holds for the whole tune and, over a part, for the part's steps.)

Since 2026-11-27 (spec `docs/superpowers/specs/2026-11-27-flute-listen-on-the-beat-design.md`, plan
`docs/superpowers/plans/2026-11-27-flute-listen-on-the-beat.md`, the build's ledger
`.superpowers/sdd/2026-11-27-flute-listen-on-the-beat/progress.md`, all local). The child's flute teacher, through the
user: "tempo shouold be driver on listen to me feature on flute tab, so during each section of bar app shoiuld listen
for a note is it correct or not". Until then the child decided when each note started and the animal waited at its
head (the user's rules of 2026-11-04 and 2026-11-11, "Your turn until 2026-11-27" below): a wrong fingering held the
run, and nothing asked the child to keep time. The user said "yes" to the beat leading, in place of the waiting run and
not beside it, and "go" to how a run goes, and asked at approval whether it was the right call. The answer in the spec,
as a teacher would give it, is yes: a steady pulse and not stopping at a mistake are the two habits a beginner lacks
most, and a run that waits trains the opposite (of the 14 runs stopped early on 2026-11-14, six were stopped within
about three seconds of a wrong mark, and the child played at about 85 a minute whatever the knob said); the school's
program sets scales at a quarter = 60 in all six years. What it gives up, the patient first reading of a new tune,
is answered by a slower speed (the knob goes down to 40) and the app's other ways to find a note: Play, a tap on a
note, the Fingers tab.

**A run.** A tap on Listen to me (`FluteViewModel.startListening`, its guards as before) lays the tune on the beat
(`Timetable.of(tune, pulse, startAt)`, `domain/perform/CLAUDE.md`), opens the session with the run's `BeatRun.Setup`,
and then starts the run's own tick (`MetronomePlayer.start(config, Owner.RUN, audible = tick)`, at the knob's speed and
beat). The session first since the final review of 2026-11-27, so the tick's `metronome.start` line is in it: the
build had the player first, so that a refused tick left no empty session, and then no run's session held its tick's
start. When the player will not start the tick (it is refused the sound, as during a call) there is no run and no
microphone, and the session closes empty with its `flute.listen_refused reason=tick` line. Else a `BeatRun` is made
over the same `Setup`, `flute.listen` is logged and the microphone opens. The tick counts the child in for one bar
(`Timetable.countIn`), the bar's first beat the higher click as on the metronome
tab; a tune with a pickup is counted in for a bar and then up to the pickup. Through the count-in the animal steps
over the stones of the lead-in to the tune's first slot (a rest, when the tune opens with one: Play walks it, so nothing
hops back) and the room says "🪈 Get ready: B4" (since 2026-11-28, "The count-in's stones" below; until then it hopped on
the spot at that slot and the room said "🪈 Play B4"). Then the tune runs at the knob's speed with the tick going on through it, and the animal walks
the notes as in Play and never waits. Nothing new is drawn for the metronome (the user: "metronome will behave visual
same, it will just tick beside existing animation"; overtaken for the count-in on 2026-11-28 by the stones, the user's
own pick). Rests are walked and not judged, as before. The run ends when the
last note's sound has ended after the tune's time (`finishing`, at most `finishFrames`, 35, about 1.5 s on; a child a
whole note behind begins the last note after the tune's time, so the run waits until that note has been heard), by
itself after `silentBars` (2) bars with no note shown (`flute.listen_stop reason=silent`, with no `flute.listen_done`
and no line: a child who played nothing has nothing to count; a written rest is not the child's silence and is not
counted, since the final review of 2026-11-27, where a rest of two bars ended the run and a tune that opens with two
bars of rest ended before its first note), or at Stop, Back, the speed panel, a book, a tune from
a file and leaving the tab; each of them stops its tick. A tick that ends by itself (a call takes the sound, headphones
are pulled out: the player's `sessionEnded`) ends the run as Stop does, reason `tick`; a silent session asks for the
sound too, so all of this holds with the bell off (the final review put it to the user that a silent session still
takes the audio focus; the user: "Keep it"). When it has ended the staff is the writing staff again with the
marks under its notes, and only when the ended run's line speaks does its screen stand, the microphone closed, until
Stop.

**One tick, the run's own** (`audio/metronome/CLAUDE.md`). It is the metronome's own sound through the metronome's own
engine, so the app has one tick. The user, at approval: "yes tick metronome, idea is to cover all player needs for
practice, no additional tools required rather than app, if user gets anoyed by ticks one can turn phone volume". A
metronome ticking on its tab when a run starts is ended (the player ends any session before a `RUN` one and starts the
run's from beat one) and does not come back when the run ends. The run's tick never lights the metronome tab
(`MetronomeViewModel` does not adopt a `RUN` session, and flashes for no session it did not start) and raises no
notification (`MetronomeService`'s `shownConfig()` shows a `RUN` session as none, so one taking over the tab's ends the
notification). Its loudness is the phone's, with no volume of its own. Play had no tick until 2026-11-28; since then
it ticks for its count-in only (the user: "add same count-in from listen in play view also"): a `RUN` session of its
own of which only the lead-in's clicks sound (`MetronomePlayer.start`'s `sounding`), started with the bell on and
stopped when its last tick has rung out (`FluteViewModel.countIn`, `TICK_OUT_MS`), at Stop, and when the model is
cleared. With the bell off, the sound refused or a tick that dies, Play counts in silent by the clock and never stops
for it. Under the tune itself Play has no tick, as before.

**The bell.** After the plan was written the user asked for a switch: "user may want to play first the tune, than
listen and if one don't want ticks player needs to reduce volume, than when play again player must increase volume, if
we add toggle in metronome it will be easier". The phone's volume is Play's too, so it cannot be the tick's switch.
Where: in the flute's speed panel, the metronome the 🥁 knob opens on the flute tab, where a run's speed and beat are
set (Claude's call; the user: "your call makes sense"); on the metronome tab it would either silence the metronome
itself or change another tab from afar. Of three places drawn at true size from the emulator's own captures (A beside
OK; B the card's top-left corner; C in the ring's opening, which did not fit a 360 × 640 phone without shrinking the
ring) the user took A at Gate 1 ("go with A"): a round chunky key at OK's height, with OK's depth, left of a shorter OK
upright, the tab's gap between, and over OK in its column on a phone on its side (`TickBell` in `FluteScreen.kt`;
`FluteSpeedSideways`, where the bell and OK are one child of the column so it keeps them at its foot). It lives in the
flute panel's own button slot, so `MetronomeStage`, which the metronome tab shares, is as it was. 🔔 on, 🔕 off, no
word; a screen reader hears "Tick while you play" / "Otkucaji dok sviraš", a switch, on or off (the two pictures are
judged by eye, at Gate 2: `Emoji` hides itself from a screen reader, so no test reads them). It is on until switched
off and kept across starts (`SettingsStore.loadListenTick` / `saveListenTick`, as the notes game's sound switch is;
`flute.tick`), and it switches Listen to me's tick and nothing else. A run takes it as it stands when it starts; the
panel cannot be open while a run is on, since opening it ends the run. Off, the engine still runs, silent
(`audible = false`: `MetronomeRenderer` keeps its clicks' times and writes zeros), so the clicks and the animal's hops
are those of a run that ticks: the count-in is seen and not heard, the animal is the beat, and everything is judged as
always. Nothing in the microphone is then taken for a click (`Setup.tickHeard` false: no tick is played, so a sharp
sound is the room's; the final review of 2026-11-27 found two such sounds a click apart setting the beat), and the
clocks time the clicks even on Bluetooth.

**The animal hops when the click is heard.** For each click of its session the view model waits until the click is
heard (`BeatEvent.msUntilAudible`, as the metronome tab holds its flash, and no longer than its `MAX_WAIT_MS`, 1000 ms:
the wait is the event's own since 2026-11-28, below both tabs, so neither imports the other's), then sets
`FluteUiState.beatPlace` to `Timetable.placeAt(click)` and adds one to `beatPulse`. So the hop and the tick are one
moment, as in Play, whatever the microphone's frames are doing: the frames come a hop at a time, 43 ms, and a moment
after the sound, so an animal moved by them would hop unevenly and behind its tick (the spec's "Settled by the plan").
A click is numbered from its own bar and beat (`barIndex × beatsPerBar + beatIndex`), not by counting events, so a
dropped event shifts nothing; a click of a session that has ended moves nothing; past the tune's end the animal stays
where it is. `animalIndex` and `animalAt` read `beatPlace` while listening (while `listening.onBeat` until the
follow-up to Task 12 of 2026-11-27, when the field went: every run is on the beat), and since 2026-11-28 nothing
else: the run began with `beatPlace` empty and its own walk by the frames (`Listening.walk`) standing in until the
first click was heard, so a click heard more than a bar after the start (a Bluetooth speaker at a quick two in a
bar; the wait is capped at a second) let the frames walk the animal on and the click then hopped it back. Now the
view model sets `beatPlace` to `placeAt(0)` as the run begins and the run keeps no walk (the user's "ok" to the
recommendation; `FluteViewModelTest`, "before a click is heard the animal waits at the first note"). At Gate 2 the pictures showed the
yellow ring (then the run's own place, by its frames) on D while the animal (the tick's place) still stood over C; the
user took the recommendation ("yes go with yours suggestions"): on the beat the lit step (the ring then, the rectangle since
2026-12-12) follows the animal, as in Play (`FluteUiState.litIndex`). The live bubble of the note heard now still stands
under the note whose time it is by the frames (`Listening.index`), so it can stand a step from the lit one for a moment.

**The count-in's stones.** Since 2026-11-28 (spec `docs/superpowers/specs/2026-11-28-flute-count-in-stones-design.md`,
plan `docs/superpowers/plans/2026-11-28-flute-count-in-stones.md`, ledger
`.superpowers/sdd/2026-11-28-flute-count-in-stones/progress.md`, all local). The day after the beat began to lead, the
user: "child has complained she have had hard time to catch (understand) when she should start to play, she wants be
first and the app should follow [...] now animal jumps on spot without clue what is going on". Through the count-in the
animal hopped on the first note, the ring was on that note and the line said "🪈 Play B4": three things saying "play
now" while a note played then counts for nothing, and nothing showing how many ticks were left (with the bell off,
no sound either). Asked for more ways to show the count-in, the user watched four at true size, moving and ticking
(`.superpowers/brainstorm/69723-1795856397/content/count-in-ways.html`: today's, A the tune rolls in, B the animal runs
up from its drum, C a ring closing round the first note) and took A ("go with A"), approved the design ("approved, go")
and said "looks great" to thirty pictures of the built screen. Left out before the mockups: a traffic light (it trains
reacting late, and is color only), another sound for the count-in (none with the bell off), and the child's own first
ask, that she starts and the app follows, which is the wait that went on 2026-11-27 at her teacher's word.

What it is. Before the tune's first mark the row has a lead-in: a stone for each click before the first note or rest
begins (`Timetable.leadIn`: the count-in's bar and, with a pickup, the clicks up to it, counted in written time), each
with a beat's room (`BEAT_WIDTH`, in 6/8 too, so six stones a beat apart) and standing where a quarter's head would
(`StaffGeometry.stoneX`). A stone is a flat oval, 17 by 6 dp at rest in the theme's `border`, 1.5 dp under the animal's
box (`stoneTop`), over the staff's lines. `Timetable.placeAt` answers a stone for those clicks (`Place.stone`), so the
view model does what it did, and from the run's start the animal stands on the first stone: the first click hops it on
the spot, each later one a stone on, and beat one onto the first step. A stone fades in the hop's own time as the
animal leaves it and stays gone (every stone behind the animal, so a dropped click leaves none), so the stones ahead
are the clicks left. The staff follows with the stones standing in for notes: nothing scrolls on the first two
stones, then the stone before the animal is kept at the left, and on the tune's first step the last stone's room still
is, so the row slides one beat a click and the animal stays at the second place while the tune comes to it. (As built
that morning this was a rule of the lead-in alone, `StaffGeometry.leadKept`, and once a note had come before the
animal's step the staff went back to `StaffLine.anchor`; the same evening the whole run took the stones' rule,
`StaffGeometry.runKept`, "The animal keeps its place" below.) Nothing is
lit on a stone (`FluteUiState.litIndex`), the line says "🪈 Get ready: B4" / "🪈 Pripremi se: h¹"
(`flute_ready_prompt`, in `flute_play_prompt`'s place), and on the last stone the breath's face, the breath key's own
😮‍💨, stands up and to the right of the animal (`LeadBreath`: 16 dp at rest, its middle 20.5 right of and 12 above the
animal's, moving along with it and not hopping, so its top stays within 3 dp of the box). The breath was Claude's
proposal, as a wind teacher counts "three, four, breathe, play"; it was on in the mockup and in the design the user
approved. A screen reader hears nothing for a stone or the breath.

How it is built. The lead-in is the row's start padding and not an item: the slur, beam and animal layers find their
place by the row's item indexes, and `staffPlace` is shared with the writing staff, so an item before the tune would
move every index when a run starts and ends. The row therefore scrolls the padding away: `TuneMarks` asks for its
target item at the lead-in's room, less what is kept of it, plus the follow, which with no lead-in is the follow alone.
A `LazyRow` stops at its end, and the builder check of the design found that a tune shorter than the row could then
never scroll its lead-in out; a running row gets as much end room as the tune leaves of the row
(`StaffGeometry.runEndRoom`), so a tune that fitted the row ends with its first step at its usual place and a longer
one scrolls as before. The room stays in the row while the run's screen stands (`FluteUiState.stones`), empty after
the count-in; Play has the same stones and room since it counts in too (2026-11-28, `FluteUiState.stones`), and the
writing staff has none. The stones are one layer over the row (`LeadStones` in
`StaffLeadIn.kt`), each placed from the row's own layout by the formula the walking animal uses (`rowPx`, shared since)
and cut at the row's sides. With a lead-in longer than the row (six stones at 360 dp, a pickup's seven) no step is in
view at the start, and the layers still have their place because a `LazyRow` lays out its first item even then
(`FluteScreenTest`, on the emulator too): the first note then comes into view after a tick or two, and the line names
it from the start. Two things the pictures and the tests taught: the breath's emoji was cut at its foot, since a text
laid out in a box of its own size clips itself, so it lays out unbounded in its box; and the name pill is 3 dp narrower
than its step, so a test measures the tune against the animal as differences. Unchanged: `BeatRun`, its rules, the
tick, the recorder and every time (a recorded session replays the same); the live bubble still stands under the first
note through the count-in; with a pickup off the beat (an eighth before the bar) the animal goes from the last stone
to the note on the next bar's one, as it went from the first head before, so that pickup is never stood on or ringed,
the breath still shows for the half beat in which it is played, and the line goes at the pickup's own time while the
animal is still on its stone (left so, within the design; nothing the child's tunes have yet).

The final review (a fresh reviewer, 2026-11-28) found three things the tests had not, each then pinned by a failing
test first. A note tapped to hear it before Listen to me (chosen, then let go) held the staff where it was through the
whole count-in, the animal and its stones out of the row: the rule that keeps the staff still after a choice read
"nothing is lit", and on a stone nothing is; it now reads `following`, lit or on a stone. A tune that opens with a rest
hopped the animal back a place on its first note, just as the child began to play: the last stone was kept only on the
line's first step; it is kept until a note has come before the animal's step, as a note before a rest is kept in the
middle of a tune. And a staff made anew by a turn of the phone learns its width a frame late, so a short tune's row
could not yet scroll to its place and was not asked again: the scroll is asked for again when the row's end room
changes (`leadEnd`). Not checked by ear or in motion on the emulator, which has no
sound: the child's own phone is the test.

A part's count-in (since 2026-12-16; spec `2026-12-15-flute-play-a-part-design.md`, "Play with a part" and call 5, which
the user chose on 2026-12-15 over no stones for a part: "keep the stepping stones, go with your recommendation"; "A part of
the tune (2026-12-15)"). Play of a chosen part counts in by the part's own place in its bar (`Timetable.ofPart`: a bar, then
the clicks up to the part's first step, `leadIn`'s rule for a pickup, so up to nearly two bars for a part that starts late
in its bar), and since 2026-12-16 so does Listen to me over it, on the same timetable and the same stones. Its stones stand
before the part's first step, where the steps before it are. `StaffGeometry.leadMark` says which mark the stones lead to,
the part's first step in Play and in Listen to me and else 0, the row's first mark: it is the one place that
works this out, for the flute's staff and the piano's lines alike. `stoneX`, `LeadStones` and `animalX` take that mark's
start as their origin. The row's start padding is only what the steps before the part lack (`leadRoom`: none for a part
well into the tune), and the staff never keeps less than the first stone's room before the part (`runKept`'s floor), so on
the first stone the animal stands at the first place, as at the tune's start; at the origin 0 every one of them gives what
it gave before (`StaffGeometryTest`). At beat one the row slides on by the one rule and never back, after a bar line, a
breath or a signed step too (an interim build with no stones for a part slid it a little back there). The running
row keeps the tune's own end room (`runEndRoom`, unchanged), so it scrolls past a part's end only as far as at a tune's
end: where it cannot bring a part near the tune's end to the first place the animal walks, and after Play or a Stop the
steps stand where Play left them, as after the whole tune's Play (the review of 2026-12-16 turned down an end room counted
from the part's first step: the steps jumped when such a part ended). A part's first stone is placed at once, as the whole
tune's stones come, wherever the page stood (`TuneMarks`' `land`, when the walk begins on stone 0 and the lead mark is above
0); built first with the row's spring, which slid the page right by the lead-in's width as every Play of a part began
(ruled 2026-12-16, a motion to see on the phone, the spring the other way). The whole tune's Play from a dragged page keeps
its spring. A Stop on a stone shows the page where Play began: on a stone the run keeps the mark the stones lead to
(`RunPlace`), the tune's start with no part, as before, and the part's first step with one (in Listen to me too, since
2026-12-16).

The veil (`PartVeil`, `StaffLeadIn.kt`). While the animal is on a stone of a part that does not start the tune, the steps
before the part fade under `FluteColors.card` at `PartGeometry.VEIL` (0.82): white by day, as the spec's page drew it, and
the navy card at night (ruled 2026-12-16). It covers the flute's row and, with a piano, the piano's lines over the same x
(`PianoHalf` draws that one), from the row's clip to the part's first step's left, and with the steps their beams, slurs
and hairpins, a slur running into the part up to its first step. It is drawn over the steps and under the stones and the
animal, placed in layout from the row's place so it moves with the slide and recomposes nothing, and its edges are rounded
on the page as the band's are (`insets`, `pageInset`), so it ends on the pixel where the band begins and never covers it. It
goes at once on beat one, as the animal lands on the part's first step. A part from the tune's first step counts in as the
whole tune does, with no veil. "Get ready" names the part's first note (`FluteUiState.promptPitch`), never one before it. A part of rests alone can be
chosen (a hold on a rest chooses that step, as on a note) and Play plays it: its count-in has no words, as `promptPitch`
names no note, and then its silence, to the part's end (ruled 2026-12-16, at stage 1's gate; the build's earlier ruling
that such a part could not be reached was wrong on the facts: `FluteChosenPartTest` chooses one).
Listen to me counts in over a part as Play does, since 2026-12-16 ("A part of the tune (2026-12-15)", "Listen to me with a
part"), and its page has the same veil, flute only as it has no piano. The count-in with no part was compared before and
after, picture by picture, to the byte.

Tests: `TimetableTest` (`leadIn` in each time signature and with a pickup on and off the beat, a stone a click);
`StaffGeometryTest` (a stone's place, what the staff keeps, the end room, the stone over the top line at every scale);
`FluteUiStateTest` and `FluteViewModelTest` (no ring on a stone, a click a stone, no stones off a run);
`FluteScreenTest` (the tune coming to the animal, a lead-in longer than the row, Stop in the count-in, a step let go or
still chosen before the run, a tune that opens with a rest, the stones left and the breath, their sizes and places, the
breath whole, the staff dragged back and brought back by the next note, the words whole in Croatian at twice the text)
and `FluteSidewaysTest` (the last stone on every phone on its side, the animal at the row's second place and the
breath inside the card, through a turn and back). A screen test's count-in state with no place of its own is drawn on
the first stone (`Ticked.kt`).

**The animal keeps its place.** Since the evening of 2026-11-28. The day the stones went in, the user: "child has
complained that after latest changes it is hard to follow animal, it moves erratic notes in mid tune and she can't
follow, it should have smooth scroll keeping on screen previous tone and current tone on 2nd place, if previous tone is
very long, it should show end with notes number". Through the count-in the animal stood at the row's second place and
the tune came to it a beat a click; from the tune's second note the staff went back to the rule of 2026-11-04, the note
before the lit one at its left. That rule was made for a run that waited for the child, where the staff moved when she
played. On the beat it moves by the clock, and measured on a tune of quarters, a half, a whole, two eighths and halves
(the running staff, a 272 dp row): along a long note the staff stood and the animal walked on 39 dp a click, then the
staff slid a whole note at once (0, 39, 52, 77, 91 and 168 dp on one click or another) while the animal leapt back (39
dp, and 129 dp after a whole note), so its place on screen ran from 65 to 245 dp. Besides, the animal slid to its place
by a tween while the row scrolled by `animateScrollToItem`'s own spring, so even where both went the same way the
animal swayed against the staff at every click.

What it is. One rule for the running staff, in a run and in Play, from the first stone to the last note: the staff
keeps a beat's room before the animal's own place at the start of its first place (`StaffGeometry.runKept`: the
animal's place less `RUN_PLACE`, 43.5 dp at rest, never before the row's start). The animal therefore stands at the
second place on every click and the staff slides to it: a beat's room a click, and what lies between two beats' places
(a bar line's 10 dp, a sign's, two eighths' two rooms). The stones' rule of the morning is this rule before the tune's
first mark, and `leadKept` went. Where the row cannot scroll the animal walks: from the first stone to the second, and
over the last notes, where the row stops at its end with the tune's end in view as before (a tune that fits the row
from where its first step stands at its usual place). The staff never follows by the frames: a click moves it, as it
moves the animal.

One motion (`walkWithStaff`). On a click the animal's place along the row and the row's scroll go by one tween, in the
hop's own time (`FLASH_DURATION_MS`, `FastOutSlowInEasing`, the animal's slide of before), driven from one frame
callback inside the row's own `scroll {}`: while the row can scroll the two are the same distance, and the animal does
not move on screen. Then the row is put where it was asked to stand (`scrollToItem`), which moves nothing when the
slide was whole and mends a slide begun from a stale layout (a staff made anew by a turn). The distance is counted on
the pixels the row lays its marks on (`itemStarts`; the animal and the stones stand on them too since, so nothing
drifts a pixel a step). A click that comes before the last slide ended (Play's sixteenths) goes on from where that
got to. A slide of more than two rows' widths (a run begun on a staff scrolled far along a long tune) is left to
`animateScrollToItem`, and the animal stands on its place at once, as it does when it first comes. A finger on the
row takes the row from the slide: the animal still walks to its place, and the next click brings the staff back (a
dragged staff stayed until the next note before).

The beat before, whole. The user's rule of 2026-11-04 stands ("last played tone (success or fail) should be visible"),
and the first build of this cut it: a bar line between the note just played and the animal's note put that note 10 dp
further left, 5 of them under the row's edge (`FluteScreenTest`'s test of 2026-11-04 caught it, on the first beat of
a bar). The row shows 5 dp before its first place (`NOTES_START` less `NOTES_CLIP`); past a bar line, a breath or the
note's own sign the staff keeps as much more as that does not cover (`roomBefore`, `runKept`'s `between`), and the
animal stands that little further on for the one click: 5 dp past a bar line. Weighed and left: the animal exactly
still with the note before cut at every bar line; the animal a whole bar line's room further on (twice the nudge, and
in 2/4 on every other click); the animal 5 dp further right always, which shows a sliver of the pill and the star of
the note before the last on every other beat.

A long note's end. Of a note longer than a beat only the last beat's room is left at the first place, and its head,
its name and its mark are under its first beat, out of the row: on the third beat of a whole note the child would see
no name and no live bubble for the note she is holding, and after it not what it earned. The name in the pill and the
marks row's cell go along with the part of the step still in view (`StaffGeometry.stuck`, read from the row's layout
where the step is drawn, `RowSlide`, so a scroll recomposes nothing): they stand at the row's first place while the
step slides out under them, reach the step's last beat's room and go out with it. Where the name would stand on a bar
line through its pill (a tied note, on the click past the line) it stands in the beat's room after it. A step a beat
long has nowhere to go and slides out as it is. The head does not go along: a head is where the note begins. This is
Claude's reading of "it should show end with notes number" (the name in the pill, c², with what the note earned); the
user had not seen it when this was written. Only on a running staff: the writing staff's names stay under their heads.
A lit head goes out at the row's edge (`StaffGeometry.litShare`, read by the lit step alone where it is drawn): from half
a beat's room out it is not drawn, as a dp of a whole note's wider head stood at the row's edge beside the time figures on
the third beat of every long note. Until 2026-12-12 its ring faded out by the same share (the first pictures showed 5 dp
of the ring standing there); the lit rectangle is cut at the row's edge with the step and its name, and nothing fades.

Not done, by choice: a steady glide between clicks. It needs a place by the frames or a timer between the clicks, which
went on 2026-11-28 ("do not bring back a place by the frames"), and a glide was one of the three moving mockups of
2026-11-04 (B) that the user did not pick; a slide a click is what the count-in already did, and what the child could
follow there.

Tests: `StaffGeometryTest` (the tune above click by click: the animal's place, the beat before at the row's edge, the
staff never back and never more than two beats and a bar line a click; `roomBefore`; `markAt`; a name that goes along,
to the note's end, clear of a bar line) and `FluteScreenTest` (the same tune on the screen, the last notes walked to
the row's end with the animal whole in the row, a whole note's name and star at the first place and then at its end,
a tune that opens with a rest; and frame by frame with the test clock held, the animal still on screen while the staff
slides a beat's room over many frames, and going its 5 dp on past a bar line without a step back). Run on the JVM and
on the emulator, where the pictures of 25 moments were looked at (a whole note beat by beat, the note after it, a tie
over a bar line, eighths, a black note, Croatian at night, a phone on its side, the row's end; a throwaway `RunShots`
class, as the count-in's gate pictures were made). The emulator's first run taught the tests one thing: a row composes
the next step ahead of time on a phone without placing it, so a test that picks a step's name by where it stands must
ask for placed nodes. In real motion and with sound it was not judged when this was written: that is the child's phone.

**The run's time, and when a click is heard** (the spec's "The clock"). The run's time is its frames' lengths added up
(`PitchFrame.hopMs`), never a clock, as the old run's was, so the app, the synthetic tests and a replayed session hear a
run alike. The child plays to the tick they hear and the microphone hears the child a moment later still, so a note is
judged against when its click was heard on the frames' own timeline, not when it was asked for. The clicks come to the
run as events beside the frames (`BeatRun.onClick(click, clockMs)`), and a session writes each down with the rows
before it (`session.click`), so a replay tells it before the same row. Where the count-in's first click is heard (the
anchor, `BeatRun.anchorMs`) is measured in this order (`BeatRun.Timing`, logged as `flute.timing` and kept as
`session.timing` on the first frame after the count-in, and again whenever the source changes):

1. `CLOCK`, from the clocks: the click's `audibleAtNanos` (`AudioTrack.getTimestamp`) against the newest frame's
   `capturedAtNanos` (`AudioRecord.getTimestamp`), so `clockMs` is that frame's end on the run's timeline plus the
   difference. Every click told with a clock time is a measure of the anchor, through the whole run and not only the
   count-in, and the anchor is the median of the newest 8 (`CLOCK_MEASURES`), so one wild measure moves nothing. None
   when the frame has no time of its own, before the run's first frame, and on a Bluetooth output while the tick sounds
   (`audio/OutputRoute`: A2DP, SCO, LE audio and, since the final review, hearing aids), whose clocks are not to be
   trusted for when the child hears it. It is the output the app's sound goes to (since the review of 2026-11-30:
   Android 13 and later say where media is routed; before that, or when the phone does not say, the connected outputs
   decide, a headset for calls counting only while its link carries sound): asked of every connected output, a watch
   or a car kit paired for calls set the clocks aside for every click though the tick came from the phone's speaker.
   Not checked on a phone with a watch paired. With the bell off nothing is played and the beat is the hop on the screen,
   which the clocks time well, Bluetooth or not. When the clocks first give a time after the count-in (hops with no
   time of their own until then), the run's timing becomes `CLOCK` there and is told again.
2. `SOUND`, from the click itself in the microphone's own samples (`PitchFrame.clickAtMs`, `audio/tuner/ClickFinder`),
   only while the clocks give none: in practice a Bluetooth speaker with the tick sounding. It is looked for only with
   the tick heard (the bell on) and only in the count-in: during the tune the child's own attacks a click apart would
   pass for clicks. A frame with `clickAtMs` gives a click heard at the frame's start plus that; two finds a whole
   number of clicks apart (within a frame) set the anchor, the most of them winning, and a lone stray find (a key's
   clack, a tap on the table) sets nothing. The same click found twice (its burst over two hops, or the attack beside
   it in the next frame, which the recorded sessions showed: two finds 20 ms apart set the time from one event) is one
   click, each counted by its find nearest the others' grid. A found click is numbered by the click told last before
   it (a click is told as it is queued, before it is heard), else by the whole clicks it follows from the run's start
   (the final review: the microphone may open after click 0 was heard, and counting from the run's start then
   numbered a click one low).
3. `NONE`, with neither (no clock time, as on Bluetooth with the tick sounding or from a recorder that stamps no hop,
   and no click found in the count-in, as with the volume at nothing): the count-in's first click is taken as heard at
   the run's start, the animal still walks, everything else is judged as always, and no note is marked early or late.
   A child is not told they are late by a phone that cannot know.

**The clocks outrank the sound** since the final review of 2026-11-27. The spec put the sound first, as "the only
measure that is true for every phone, every speaker and every room", and the build did so. The four runs of that
afternoon on the user's phone (the Mac's synthesized flute, the tick at the phone's own volume; "The old run stays
until the child's test" below) showed the opposite: the clocks put click 0 at -41, -61, -43 and -47 ms, steady,
while the anchors the sound took were -81, +76, +51 and +202 ms. In each count-in the finder heard 12 to 20 sharp
sounds, the real clicks among them only to within about 40 ms, so pairs and triples a click apart came by chance. Measured from the clocks, the Mac flute's
offsets fit the leads that were used (one beat late, then about -30, -30 and +120 ms), so most of the afternoon's
"misalignment" was the app trusting strays. Replayed under the fixed rules, all four are timed by the clocks: the run a
beat late is 31 ➡️ as on the phone, and the three where the phone gave 21, 17 and 15 ⬅️ of 37 give none (35 ⭐; 37 ⭐;
23 ⭐ and 13 ➡️ where the lead was about 150 ms late). A `soundNearClockMs` rule (the sound kept where it agreed with the clocks)
was tried and dropped for this. What it costs: a phone whose output and microphone timestamps lie would time a child by
them (none is known; the A55's agree within 20 ms run to run). The sound is still the one way to time a Bluetooth
speaker, and there it can still be fooled the same way: the finds a click apart may be room sounds. And a Bluetooth
run whose count-in clicks go unfound has no time marks at all (the review's ruling, its cost if wrong).

**Where the tick is heard** (since 2026-12-02, the user's "fix the timing and short notes too"). The paragraph above
took the A55's clocks to be right because they agreed run to run; they are steady and not right. The all-tunes check
of 2026-12-01 found the phone's own tick in its microphone 68 to 71 ms after the clocks' time, and a flawless player
read a median 80 ms late against a window of 125; the rig of 2026-12-02 found the same through the app's own click
finder (69 to 71 ms), and 47 to 48 through the VOICE_RECOGNITION source, so 23 ms of it are MIC's own processing
(`ui/tuner/DESIGN.md`, "The microphone's source"). Which clock owes the rest is not known, and does not matter while
the tick sounds: the child plays on the tick as it is heard, and the microphone says when that is. So the run measures
it (`BeatRun.tickLagMs`, `lagOf`): in the count-in, the time after the clocks' at which the finds of the most clicks
agree to within 6 ms, when those are three clicks (`tickLagClicks`); the beat is the clocks' place and that long after.
The clocks still give the beat (`Timing.CLOCK`), run long; only the sound's place on them is measured, once, before
the first note.

A count-in alone seldom can. Its first click sounds while the microphone opens and is in no recording, so four clicks
give three, a bar of three gives two, and one sharp sound of the room in the same hop hides a click (the finder gives
one find a hop): of the 14 recorded runs with the tick on, the count-in measured in four. So the measure is kept
(`SettingsStore.loadTickLag`), the phone's own: every run measures by all the clicks it hears, the count-in's and
those between the child's notes (`heardLagMs`: 10 of the 14 runs, 67.3 to 70.8 ms), the view model saves that when the
run ends, and the next run is told it (`Setup.tickLagMs`, `session.start`'s `tickLag`).

A remembered measure is not taken blind. Two recorded runs (2026-11-27, 15:56 and 15:57) had the tick on and none of
it in their sound, 35 and 37 stars by the clocks' beat; with the remembered 69 ms 17 of each became early. A tick that
is on and not heard (the volume at nothing, headphones) leaves the player the screen, and the stones and the animal
show the clocks' beat. So a run takes an earlier run's measure only once two of its own count-in's clicks are found
there, within 6 ms (`confirmed`): of the 10 recorded runs whose count-in held the tick 9 had two (four of them bars of
three), and of the 4 whose count-in did not, none had a find within 30 ms of it. With that the 14 runs change 3 of
their 209 marks (a late to a star, a star to early, a nothing to another note): on these runs, mostly not on the beat
by a beat or more, 70 ms decide little; the gain is a player who is on the tick, as `BeatPathTest`'s "on a phone whose
clocks say the tick 70 ms early" holds through the real finder.

What it does not do: with the bell off there is no tick to measure and no sound to play to, and the run is as before
(by the clocks; how much of the 70 ms is the microphone's is the open part: at least MIC's 23). On Bluetooth the sound
already sets the beat. A time outside -30 to 150 ms after the clocks' is no phone's lateness and not the tick (the
room's sounds a click apart elsewhere stay strays). Logged: `flute.timing`'s `lagMs`, `session.timing`'s `lag`.

**The click under the microphone.** The spike of 2026-11-27 (`.superpowers/brainstorm/2026-11-27-listen-on-the-beat/`:
the app's own click mixed into 97 recorded sessions at a quarter to sixteen times the flute's level, heard under the old
rules) found it never read as a note; with a click on each note's start, which is what playing on the beat means, up
to 3% of starts were lost, about 7% of marks changed, half of them only the pitch arrow, and a note was known one frame,
43 ms, later. So the spec asked the run to expect the click, and the build gave it two rules, with the tick heard and
the clicks' time known. A frame that overlapped a click's first `clickSpanMs` (70 ms, `ClickSynth`'s longer click;
swept on the recorded sessions with `TickTargetTest`: 45 and 70 lost 15 starts alike, 100 lost 25, 130 lost 41) was
the click's (`BeatFrame.underClick`) and neither ended a note nor began one: while a note sounded the tracker heard the
last frame it counted as sound again, and after a frame it did not count it heard nothing (copying the frame before,
the plan's way and tried first, drew a tongue's stop out into a gap: a tongued slur on the beat lost its ✂️, a restart
of the same note became ⏳, a child a whole note behind lost the last note; skipping the frames, tried next, lost every
other frame of a short note). And a note first heard just after a click's frames was taken to have begun with the
click, which hid its start (`BeatPathTest` without it put the first note 80 ms off).

The final review of 2026-11-27 took both rules out, with `clickSpanMs`, `BeatFrame.underClick` and the session's
`underClick` column; `ClickFinder` stays, for the sound's time on Bluetooth (above). Every frame is now the child's as it
came. Measured with the rules off against on: `TickTargetTest` over 114 sessions and 1,420 note starts lost 20 with
them off (1.41%) and 29 with them on (2.04%); off, 1,382 starts were placed a frame later by the click on them, on,
1,352 were not moved (the snap). On the afternoon's four phone runs with the real tick (below) the rules lost three or
four real notes a run to "not heard" (steps 21, 24, 31 and 41 of `2026-11-27_15-57-29`) that the run without them
hears. A written repeat tongued 40 ms after a tick at the flute's level was the faint ⭐ with the rules, its stop hidden
under the click, and a ⭐ each without (the reviewer's probe, now `BeatPathTest`'s "a repeat tongued just after the tick
earns a star each"). And the morning's phone test (the old run, which never had the rules) lost nothing at the user's
volume. What it costs: a click on a note's start places it a frame later; that is in the detector's lag below, measured
with and without a tick, so a child exactly on the tick reads at worst a frame late, inside the on-time window.

The spec's target for the tick (`TickTargetTest`: clicks mixed on the note starts of the recorded sessions at four times
the flute's level, no more than one start in a hundred lost and none moved by more than a frame) was not met: over 97
sessions, of 1,184 note starts the beat run hears, 15 lost (1.27%), 1,137 moved by no frame, 6 by one and 32 by two to
seven (the spike with no rules for the click lost 24). The misses are short notes: a note's lock needs three steady
frames, and the click's echo in the detector's 85 ms window takes the frame after the click's own two, which is the
detector's limit, and the spec keeps the detector out of this work. So the phone's own tick was the judge (2026-11-27,
the user: "I don't have player near by, can I plug the phone and you test it for me?"): the user's phone, on the old
run's debug build, beside the Mac's speaker playing a synthesized flute (book 5, 37 notes at 120 in 4/4), six runs. With
no tick it heard 36 and 37 of the 37 note starts; with the metronome ticking on its tab at the phone's own volume (3 of
15, the click barely over the flute) 37 and 37; at 10 of 15 (the click about four times the flute, the microphone
clipping) 36 and 35. No run showed a frame at the click's pitch: the tick is never read as a note. The user: "go on".
Its limits: a synthesized flute and not the child, the old run, and the tick not on the notes' starts. At the final
review the target was not met either way (above), and it was nearer without the rules on both counts.

**The detector's lag** (since the final review of 2026-11-27). The detector places a note's start late: somewhere in
its first frame, half a frame on average, and its attack. The review found that lag read as the child's: a child 100 ms
behind was "Often late" at 132 to 160 a minute. Measured through the real path (a throwaway probe, its numbers in
`lag-probe.txt` in the build's ledger folder: notes on the tick at 80 to 200 a minute, with no tick, with one at the
flute's level and at four times it), a start on the tick was placed 0 to 56 ms late; the mean of eight was 23 to 28 ms
at 80 to 160 a minute with no tick (35 at 200), 17 to 26 with the tick at the flute's level, 28 to 36 at four times it
(a loud tick on a start adds a frame now and then). So `onsetLagMs` (25 ms,
`BeatRun.ONSET_LAG_MS`) is taken off every heard start, and the on-time window (`onTimeBeats`, `onTimeMinMs`) was left
as it was. It is one number with the tick heard or not: the loud tick's extra frame stays in the measure, whose means
differ by under half a frame (if wrong, under a very loud tick some starts on time read about 30 ms late, inside the
window). `BeatPlay`'s ideal frames have no lag, so `BeatRunTest` runs at `onsetLagMs` 0; `BeatPathTest` checks it on the
real detector at 80, 132 and 160 a minute, with no tick, at 1x and at 4x ("on the tick the detector's own lag is not
the child's": every offset within a frame, the mean within half), and that 100 ms behind at 132 earns stars and 200 ms
behind ➡️. It moves only from a measure, or a sweep of `onsetLagMs` over beat sessions (the `sessions` skill).

**Short notes: the finer frames** (since 2026-12-02, the user's "fix the timing and short notes too"; the measures are
the all-tunes check's, `.superpowers/listen-check-2026-12-01/findings-2026-12-02.md`). The tracker names a note after
three frames in a row agree, and a frame reads 43 ms of sound on its own, its first and last shared with the notes
either side: a sixteenth at 120 a minute, 125 ms, holds two whole frames. Of all tunes' notes under 175 ms two in three
went unheard (0.8% of those with three whole frames), and a short note between two of one pitch took its neighbors
with it: the tracker never heard it, kept the first note sounding through it, and the second was "nothing heard" and
the first too long (Bolero, Mehki snežek).

Listening finer to everything was measured and turned down. A 21 ms stretch read every 10.7 ms with five to agree
(64 ms of agreeing sound, the median over nine so a note just locked has the majority: with the old median a quicker
lock named the note before and credited wrong notes) leaves 0.8% of the short notes unheard, wrong notes as before.
But on the 121 older recorded sessions, a real flute, it finds no more of the tune's notes and twice the stray ones
(129 to 266), most a semitone above the note they run into: a flute's attack begins sharp and settles, and the rig's
player has no attacks. So today's listening stays for everything it hears, and the finer one only speaks where it has
nothing. The engine reads each hop a second time when asked (`TunerEngine.pitchFrames(finer = true)`, Listen to me
alone; `audio/tuner/FinerFrames`: four frames a hop, each over 43 ms of which the detector reads the newest 21;
`PitchFrame.finer`), and `BeatRun` holds a second run of itself over the same tune on those frames, its tracker's
counts of frames times four, five to agree (`NoteOnsetTracker.Rules.finer`, `BeatRun.Rules.fineLock`), on the first
run's beat (it is told no click). The first run asks it in two places: `decide`, where a note with no heard note, no
held repeat and no other note in its time takes the finer run's mark and record when that is a note of the tune; and
`endedByFiner`, where a note is not too long when the finer run heard it end and the note after it begin. Nothing else
of the finer run is used, so no "another note" comes from it and no note the first listening hears changes.

Measured the same day, the code before and after. All 125 tunes, a flawless player in the app's voice with the tick:
6,015 of 6,112 notes recognized before and 6,111 after, 5,938 full stars and 6,041, no tune losing a note or a star;
every fifth note a semitone or a tone off, 4,840 wrong notes: 99.1% not credited before and after (4,798, 4,797). The
42 recorded beat runs, 492 marks: 4 change, each from nothing heard (two stars, a late, a too short). `BeatRunTest`
holds the rule on made frames (`BeatPlay(finer = true)`), `SixteenthsHearingTest`'s table shows changing sixteenths
heard in full up to 130 a minute, tongued or slurred (to 100 tongued before), and what is still lost: a sixteenth of
45 ms of sound (200 a minute, tongued) and some of one note repeated at 130 (five or six of eight heard). It costs the microphone's thread about
twice the engine's own frames again (a laptop: 6.2 ms of work a second of sound, and 11.5 more; the tested phone: 17
to 23, and 33 to 45 more, five to seven hundredths of one core in all). Judge a change to it on both checks; either alone misleads.

**Both on the phone** (2026-12-02, the user's "go, run the phone check"; a rig, with nobody to play:
`.superpowers/dsp-phone-check-2026-12-02/`, `phone-judged-summary.txt`). Twelve tunes, 775 notes, a flawless player on
the tick in the app's voice with the tick mixed in, rendered on the laptop, played through the phone's speaker by the
app's own output stream and taken by the app's engine as Listen to me has it; each tick told with the clocks' time as
the app tells it; the recordings judged on the laptop by the run as it was that morning and as it is.

| | notes heard | full stars | late | a note's start after the beat (median) | within 60 ms |
|---|---|---|---|---|---|
| before | 656 | 574 | 38 | 81.5 ms | 12 in 100 |
| both, the count-in's own measure | 764 | 695 | 27 | 17.0 ms | 78 in 100 |
| both, with a measure kept from an earlier run | 764 | 695 | 27 | 12.8 ms | 92 in 100 |

By length: under 175 ms, 26 of 115 heard before and 105 after; 175 to 299 ms, 192 and 215 of 216; longer, 438 and all
444 (Bolero 39 to 98 of 100, La Mourisque 77 to 100 of 102, Spring 47 to 66 of 71). The tick was found 67.7 to 72.3
ms after the clocks' time by ten of the twelve count-ins (the rig's microphone was open before the first click, so its
count-ins had every click; the app's have one fewer) and by all twelve with a measure kept. The late marks that stay
are E4's and F4's, 24 of the 27: those two notes are named late through the phone's speaker whatever the beat (their
starts a median 28 ms after it now, 101 before, the slow ones well over 100), which is the open point of 2026-12-01
and not the clocks'; the other notes' lates went from 12 to 3. The output never ran dry in the seven and a half
minutes (`underruns=0`, the buffer at three blocks throughout).

**Which note was heard** (the spec's "What a note earns"). The timetable gives each note and rest its time, a slot
(`Timed`, in clicks from the first click of the tune's first bar; a tie, and notes heard as one, `HeardAsOne`, are one
slot as long as all of them). A heard note is an onset of the tracker, fresh or by a step, begun its `leadFrames`
before the onset's frame, as in the old run, and since the final review `onsetLagMs` before that ("The detector's
lag"). Which written note it is goes first by what note it is: among the note in
whose time it began, the notes before and after that, and every note whose start lies within `neighbourBeats` (1) of
where it began (so sixteenths played a little late are late, not another note), it is the written note it is
(`TuneCheck.isNote`: the letter in any octave, or up to `highCents`, 75, above, the written note blown high) not yet
taken nor marked, the nearest start winning; a written note takes one heard note, the first, unless a later one begun
nearer its time takes it from a note heard early (since the final review: "When a step is marked"). Only a note that
is none of them is another note, for the time it began in: the slot whose start lies within the on-time window of where it
began, else the one it falls in (a frame's 43 ms had put a wrong note played on d's beat 8 ms into c's time; a right
note there would be on time for d, so a wrong one is d's too), never a rest's and never in the count-in. So a child
half a beat or a whole note behind gets ➡️ on each note and not "Check your fingers": the fingers were right, the time
was not (Claude's call in the spec, the call a teacher would make). In the count-in a heard note can only be a written
note whose start lies within a beat of where it began, as a rule the first note come early; a note held from deep in
the count-in, or noodling, earns and costs nothing, and since the final review so does a first note tooted there when
the first note then comes on its time. A note begun with no gap while another sounds is that note going on when it is
like it (its letter in any octave, or its written note blown high), unless it is the right letter for a written note
not yet taken whose time has come, no earlier than the on-time window before it: a written repeat tongued on its time,
or the next note when it did not lock where the note sounded (a note blown high popping). A child's breath dips like a
tongued stop, so the same note started again with no gap is that note going on, as before.

**When a step is marked.** When its heard note's sound has ended (in silence, at another note's onset, or at a stop the
tracker reports), or, with none, at its deadline: the sooner of a beat after its time ends and the end of the next
slot's time, plus the frames the detector takes to name a note (`lockFrames` + 1; at 200 a minute a note begun 200 ms
late is named after the plain deadline). So a mark can stand under a note the animal has left, by up to a beat. A note
heard early for its written note (begun before that note's on-time window opened) waits for the note's own time: it
is marked only once that window has closed, and a note begun nearer the note's time in between takes it over
(`BeatRun.takesOver`). The early one is then no written note: another note for the step in whose time it began, and
nothing in the count-in. With no better one in its time it stays ⬅️. This is the user's word at the final review of
2026-11-27, "Wait for its own time": the review had found the first note tooted in the count-in taken as the first
note and marked there, and a wrong note that is the next note's pitch flipping between the two with 50 ms. With
no note heard for it, a step is another note (`StepMark.OTHER`, with the note begun in its time, `BeatRun.heardInstead`)
or nothing (`NOTHING`); a written repeat of the note before with no onset of its own, that note sounding on through
`repeatHeldBeats` (a quarter of a beat) of its time, is the faint ⭐: the phone heard one note. A note still sounding
when it becomes too long is marked there and then, ✋. The run's end marks every note whose time has begun.

**What a note earns**, one mark a step, the strongest (the spec's order, the two new ones after the lengths): ⏳ or ✋,
then ⬅️ or ➡️, then ✂️, then ⬆️ or ⬇️, then the faint ⭐, then ⭐. A mark says where the child was; its line says what to do.

- ⏳ (`SHORT`): it ended more than `lengthSlack` (1.5 half beats, three quarters of a beat, the old run's number) before
  its time ends, and sounded less than its need, its written length less that slack and never more than `maxNeedMs`
  (3 s).
- ✋ (`LONG`): it sounded `longSlack` (1.5 half beats) past both its time's end and its own written length from where it
  began; never the tune's last note, nor a note whose next is a written repeat it may stand for. Reading both ends is
  the build's (the plan's rules read only the time's end, and then a child a whole beat behind got ✋ on every note and a
  note a beat early held its full length got ⏳); with both, lateness and earliness are never also told as length, so a
  note that came late and was held to its time's end is ➡️ and not also ⏳. The one mark that changes once given: to ✋,
  on the frame the note becomes too long (`Step.given` carries it; `flute.given mark=long`).
- ⬅️ / ➡️ (`EARLY`, `LATE`, "too early" / "too late"): it began before or after its time by more than `onTimeBeats` (a
  quarter of a beat), and never by less than `onTimeMinMs` (120 ms; a frame is 43 ms). Never for a correction, and
  never when the clicks' time is not measured. The arrows are a pair of pairs: up and down for the pitch, left and
  right for the time, the way the staff runs (the user's okay at approval and at Gate 2).
- ✂️ (`TONGUED`): written joined to another letter and begun fresh, or after a stop at least `slurStopDrop` (0.25)
  deep, as before; never after another note or nothing, nor for a correction.
- ⬆️ / ⬇️ (`HIGH`, `LOW`): the median of its shown frames' cents off the written note, once it has `tuneFrames` (3) of
  them, beyond `tuneCents` (25). While it sounds the live arrow says so (`Listening.pitch`), moving to another side only
  after three readings in a row, as before.
- The faint ⭐ (`RETRY`): another note and then the right one in the same time (a correction: the spec's "as today" wins
  over the order, so a correction that came late is the faint star, not ➡️), or a written repeat held through.
- Another note (`OTHER`, "another note"): the heard note's own small bubble in its color (`HeardBubble`,
  `state.heardInstead`), the one the row already drew for a wrong note, now kept with the mark after the run. Nothing
  (`NOTHING`, "not heard"): the gray listening dots the row already drew. The user's pick, as the spec recommended, so
  no new picture is learned.

Notes heard as one (an octave slur) are one slot and one mark, at the first note's index; the old run marked each of
them. Sixteenths at 200 a minute (75 ms, under two frames) are below what the tracker hears: it locks on three agreeing
frames, 128 ms, and `SixteenthsHearingTest` hears none of eight at 200. The plan's two tests of them became eighths at
200 (150 ms), where 80 ms behind earns stars and 200 ms behind ➡️, and none earns another note; real sixteenths that
fast earn nothing heard, which the ended run's line answers with "🐢 Try a slower speed".

**The lines.** The line under the staff keeps the old run's words and adds two: "⬅️ Wait for the tick" / "⬅️ Pričekaj
otkucaj" (`advice_wait_for_tick`, `TunerAdvice.WAIT_FOR_TICK`) for ⬅️ and "➡️ A little sooner" / "➡️ Malo ranije"
(`advice_sooner`, `SOONER`) for ➡️, after the microphone's own lines and ✋'s and before the live pitch line
(`Listening.advice`; a step has one remark, so the order matters only against the lines that are not a mark's).
The old run's line stood until the next note was judged; on the beat that is one beat, too soon to read, so a line now
stays until the next remark or `lineBeats` (4) beats, whichever comes first, and a ⭐ does not clear it
(`Listening.remark`). The line after another note ("👀 Check your fingers", `Listening.wrong`;
over the wanted note's fingering until 2026-12-11) goes by the same rule: it stood "until the right one", and the run no longer waits for the right
one. "Maybe out of air?" stays for a ⏳ note that faded as it stopped (`fadeRatio`, 0.85). Through the count-in "🪈 Get
ready: B4" ("🪈 Play B4" until 2026-11-28) names the first note while nothing else has the line, and it goes when the tune begins (`FluteUiState.promptMidi`;
the old rule, until a note is judged, would never have shown it on the beat, and went in the follow-up to Task 12 of
2026-11-27). The live bubble of the note heard now stands under the note whose time it is (`Listening.index`), not
only where an animal waits; since that follow-up nothing waits, and nothing stands there in silence.

**The ended run's line.** "🐢 Slower than the 🐇", the old run's line about the child's own speed, cannot be said on a
beat that leads. When the run is over by itself after its last note (not by silence, not by Stop), `Listening.often` is
the first of missed (`OTHER` and `NOTHING` together), late and early whose marks are at least `oftenMin` (3) and at
least `oftenShare` (a third) of the tune's notes (a chosen part's, over a part), missed first, since a child who lost the
tune needs the slower speed
most: "🐢 Try a slower speed" / "🐢 Probaj sporije", "➡️ Often late. Try a slower speed" / "➡️ Često kasniš. Probaj
sporije", "⬅️ Often early. Wait for the tick" / "⬅️ Često žuriš. Pričekaj otkucaj" (`flute_often_*`), in the place the
speed line had. It is the spec's second safeguard: the line speaks when many notes were missed too, and points at the
knob. The ended screen stands, the microphone closed and the session ended, until Stop or anything else that ends a run
(`flute.listen_stop over=true`): only with the line until 2026-12-11, when the run closed by itself without one and the
marks stayed on the first screen; since then with or without it (`Listening.ended`, a run over by itself), and the marks
go when it closes.

**The marks are Listen to me's alone** (since 2026-12-11). The user, of the emulator's pictures of the first screen and of
Play with the dots of an earlier run under the names: "why first screen in flute view needs this ... I think this belongs
only on listen view". Claude proposed the marks on Listen to me's screen only, its ended screen standing until Stop with or
without a line (else a run with no line would close at once and leave no time to look), Stop bringing back a clean first
screen, Play never showing marks; the cost one tap, Stop, before Play or another run. A lighter way, the marks kept at rest
and cleared by Play, writing, a book or the speed panel, was offered and not picked ("go with recommendation"). Built:
`BeatRun` sets `Listening.ended` when the run is over by itself (after its last note's sound, or `silentBars` of nothing),
the view model keeps the screen for every such end (`endListening(keepScreen = true)`), and `endListening` without it clears
`marks` and `heardInstead` with the screen; a run ended early (Stop, a key, erase, the speed panel, a book, a file, a new
beat, the tab left, the tick dying) clears them at once. `FluteUiState.advice` says nothing on an ended screen: its last
note's words (a remark, "Come closer") would stand there stale until Stop; its one line (`often`) is what it says. A turn
of the phone keeps the run and its marks. The recorder, `flute.listen_done` and the replays read the run's own marks, which
did not change. The ended screen shows no note heard: an ended run clears the live bubble and its arrow (`heardNow`, `pitch`),
which until the final review of 2026-11-27 stood there stale and kept the screen awake. At Gate 2 the emulator's run with nothing played (five quarters, over before two bars of silence) ended with the dots under
every note and "🐢 Try a slower speed", and the user kept that ("yes go with yours suggestions"). The Croatian is the
user's and the teacher's to correct. The longest line, "➡️ Često kasniš. Probaj sporije", stays whole at twice the text
on a 360 dp phone (`FluteScreenTest`).

**The old run stayed until the user's yes, and went in Task 12 (2026-11-27).** Until then `ListenRun`, its tests and the
recorded sessions of the old run were as they had been, and those sessions replayed as before (the ledger's replay
baseline, unchanged through the build). The user said yes at Gate 3 on 2026-11-27, after committing the beat run, ahead of
the child's runs (Task 11 waits for them), and the old run was removed that day. The spec's first safeguard was that the
waiting run is not taken out until the beat run has passed its test with the child on the phone
(the plan's Task 11: a tune the child knows at a speed they can keep, on the tick, behind it on purpose and with the
volume at nothing; then Gate 3, the user's word on whether the beat-led run stays). On a no, one function in
`FluteViewModel` would have chosen the run (gone with the old run). On 2026-11-27 four runs on the new build with the Mac's synthesized flute timed their
clicks from their sound every time (set by strays, the final review found: "The clocks outrank the sound" above) and judged
all 37 notes, but the rig could not put the flute on the tick (adb's tap
lands 100 to 200 ms differently each time), so whether notes played on the tick come out on time waits for the child
(the user: "if it is hard to reliable test, let's wait for player, move to next task").

Tests: `TimetableTest`; `BeatRunTest` over `BeatPlay`'s frames (frame k covers [k·hop, (k+1)·hop) from the count-in's
first click, sounding what holds its midpoint, so a measured start is within half a hop of the true one, and every
test's value sits more than a frame inside its window, at `onsetLagMs` 0); `ListeningTest`; `ClickFinderTest`;
`BeatPathTest` (the real detector, `FluteSound`'s notes and `ClickSynth`'s clicks at four times their level, the clicks
found by `ClickFinder`; since the final review the detector's lag and a repeat tongued just after the tick);
`MetronomeRendererTest`, `MetronomeViewModelTest` and `MetronomeServiceTest` (the run's tick dark on the tab and in the
notification, a silent session); `FluteViewModelTest` (the tick for the run, no tick no run, the clocks, Bluetooth, the
bell, the hop on the heard click, every way a run ends stops its tick, the ended screen only with its line, until 2026-12-11);
`FluteUiStateTest`; `FluteScreenTest` and `FluteSidewaysTest` (the marks, the lines, the ended line, the bell and its
fit; the arrows, the bubble heard instead, the dots and the live bubble on the beat are drawing checks of their own that
start with `needsDevice()`, since an emoji and a bubble have no semantics of their own, their words a JVM test beside
each); `LabelsTest`; `FileSessionRecorderTest` and `BeatReplayTest` (a beat run recorded and replayed: diff none); and
by hand `TickTargetTest` (the `sessions` skill).

## Your turn until 2026-11-27 (history)

From 2026-11-04 until 2026-11-27 Your turn was `ListenRun`: the child decided when each note started and the metronome
how long it lasted (the user's rules of 2026-11-04 and 2026-11-11). The run waited at the head of every note for the
right one, and a wrong fingering held it; a right note was walked on its clicks while the child played it (`Walk` and
its five phases, `SOUNDING`, `SHORT`, `CUT`, `DONE` and `REST`) and earned once long enough; a written repeat held on
asked "Stop, then play it again"; a repeat the phone could not hear was forgiven when the note after it came
(`flute.repeat_forgiven`); and a finished run at another animal's speed than the knob's said so in one line, "🐢 Slower
than the 🐇" (`Pace`, `paceMinPairs` 6, `paceOff` 15%), its screen standing until Stop. A metronome left ticking on its
own tab clicked on beside the run, out of step with the animal. All of it is told, with the child tests each rule came
from, in the paragraphs from "Your turn" to "Practice and Exam" above.

Since 2026-11-27 nothing starts it: a tap on Listen to me starts the run on the beat, and the old run's events
(`flute.heard`, `flute.held`, `flute.short`, `flute.changed`, `flute.repeat_forgiven`) are no longer written. Its code
and its tests stayed, and its recorded sessions replayed as before, until the user's yes (Gate 3, 2026-11-27); in Task 12
(2026-11-27) `ListenRun`, `Pace`, `Listening.pace` and `repeatHeld`, `TunerAdvice.PLAY_AGAIN`, the walk's `SOUNDING`,
`SHORT` and `CUT`, the strings `flute_speed_slower`, `flute_speed_faster` and `advice_play_again`, and the old session
reader's frame table, its replay and the pinned sessions went. In the follow-up the same day, what the old run alone
reached went too: `Listening.waiting` and `onBeat`, `FluteUiState.waiting` and `promptMidi`'s branch for a run not on
the beat, `StaffAnimal.waiting`, and the waiting step's look on the staff ("play this one", `flute_listen_here`, the
dots under a waited step; the dots under a step marked "not heard" stay). What both runs held is pinned on the beat now
(`BeatRunTest`, `BeatPathTest`, `TuneCheckTest`, `ListeningTest`). The old recordings stay in `sessions/` as sound:
nothing replays them; `TickTargetTest` still reads their sound and tune, and `tools/session-report.py` draws them.

What of those paragraphs holds on the beat: the onset rules (`NoteOnsetTracker`: the gap, the tongued stop and restart,
the lead frames), the loudness floor and "Come closer" ("The room is not judged"), the pitch band and the arrows
(`highCents` 75, `tuneCents` 25, the live arrow's three readings: "Feedback, not stars"), the length numbers
(`lengthSlack`, `maxNeedMs`, `longSlack`, now read against the note's time as well as its own length), ✂️ and the
stop's depth ("Legato"), a tie as one note, rests walked and not judged, the fingering and "Check your fingers" after
another note (now for as long as its line), the room under the stage ("The room under the stage"), the staff that
follows the animal, Stop and Back, and what cancels on the way in (`dropWaiting`). What went: the wait and with it "a
wrong fingering waits", the walk and its phases, "Stop, then play it again", the forgiven repeat, the two marks of a
broken octave slur (`breakSlur`, `earnBroken`), and the line about the child's own speed.

## Key signatures and pickups

Since stage 2 (2026-11-26, spec `docs/superpowers/specs/2026-11-26-musicxml-tunes-in-design.md`, sections 3 and 4) a
tune can have a key signature and a pickup, as a file from elsewhere may; the keys never write either, so a child's
own tune has neither and looks and sounds exactly as before (Task 0's renders, pixel for pixel, and the recorded
sessions, step for step).

The signature is drawn with the music font's ♯ and ♭ after the clef (`drawKeySignature`, `StaffDrawing.kt`), each sign
centered in its own `KEY_SIGN_ROOM` (10 dp, a note's sign's room), in the order and on the lines and spaces a book
prints them (`keySigns`: sharps F C G D A E B, flats B E A D G C F; the places are `ui/common/KeySignaturePlaces`,
shared with the notes tab's scales game since 2026-12-03, `keySigns` adding each sign's x), so three sharps
take 30 dp; `keyRoom`, `notesStart` and `notesClip` move the time figures and the notes right by that room, and nothing
else on the card moves (the user's word at Gate 1: "go on" on the size and the room). A screen reader hears the key as
its own node before the time figures (`KeySignatureMark`, "Key signature: 2 sharps").
Under a key the notes carry their signs by the app's rule counted from the key (`domain/engrave/CLAUDE.md`).

A pickup is a short first bar: its bar line stands where it ends, and the bars after it are full. Play's clicks and
Your turn's are counted from the bar's start (`Score.startAt`), so the first click after a pickup falls on the next
bar's one, as a band counts in. A file's repeats are written out before the staff sees them (`domain/score/Repeats`):
the staff never draws a repeat sign, an ending or a D.C.; stage 3 may.

## The piano in Play

Since 2026-12-08 (spec `docs/superpowers/specs/2026-12-08-flute-piano-design.md`, approved by the user the same day;
plan `docs/superpowers/plans/2026-12-08-flute-piano-hear-it.md`; the rulings taken while building are in its ledger,
`.superpowers/sdd/2026-12-08-flute-piano-hear-it/progress.md`) a tune can have a piano part beside its flute part, and
Play plays both. The user: "add piano accompaniment ... it should be playful, engaging and require low cognitive
effort, it is going to be used by primary school child", and "it should be only on play view on flute tab": Listen to me
has no piano. A child who learns the flute plays alone at home; a piano makes a short tune into music, and with the
app's flute asleep the child can play their own flute with it. This is stage 1, "Hear it": the sound, the part in a
tune, in a file and in a book, and Play's screen. Stage 2, "Write it" (since 2026-12-09: the child writes the piano with
the keys they know, through a 🪈 | 🎹 toggle), is the next section, "Writing the piano"; the two are released together.

**What the user chose.** Two piano lines under the flute's (the user: "soluition 1 and 3 are more how I have imagine
it"). Picture chords, a picture a bar, were turned down; a piano the app makes by itself was set aside (the user wanted
the player to enter the notes, and some chords would be wrong). Solution 1's friends, a robot and a bear, were drawn four
ways and went ("on play I don't like how is communicated what is flute and piano"): each part is its instrument's
picture, two drawn for this in one style (the user: "and use concert flute for flute icon", "change piano icon to match
style of flute"), a silver concert flute and a short keyboard (`ic_part_flute`, `ic_part_piano`). The 🪈 emoji stayed
where the app showed it (the tab, the lines) until 2026-12-24, when the user saw it in the videos ("everytime use just concert flute
everywhere"): the strings keep 🪈 as the sign, and the drawn concert flute stands in its place (`ui/common/FlutePicture`), at night
in light lines on the page and the card (`ic_part_flute_night`, the user's pick of two; the ink outline could not be seen there). Of a file's piano the user said "yes" to hearing all of it, showing what
fits and writing simple notes. The drawing, a true-size phone that works:
`.superpowers/brainstorm/90046-1796743228/content/piano-matching-icons.html`.

**The part** (`domain/score`). `Score.piano` is a `PianoPart`: timed notes (`PianoNote`: a `Pitch`, its `start` and
`length`, its `Hand`, `UPPER` or `LOWER`) and where the part ends, so a silence at its end is kept. Its time is its own,
`PianoTime`, 48 ticks to the quarter (a sixteenth 12, a triplet eighth 16), counted from where the flute's line starts
(`Score.startAt`); a `Duration` turns into it exactly, and `Duration` did not change (the user was promised that
triplets touch nothing of the flute's). It is a list beside the flute's measures, not a second `Score` (Claude's call in
the spec): as a `Score`, chords, voices and triplets would reach the flute's `Duration`, engraver, keys and Listen to me;
the price is a piano drawn more simply than a book prints it. A step (`PianoStep`, what stage 2 lets the child tap) is
all the notes struck at one moment, or a silence, worked out from the notes and never stored. Every change to the
flute's line carries the piano over. Wiping the flute's line keeps it: the flute is a plain tune again (its key and
pickup go with its last step, as before), and the piano's notes stay where they are; only its bar lines move (ledger,
Task 2). A tune is empty only when both parts are, so Play is live for a tune with only a piano (`canPlay`), while
Listen to me still needs a flute note (`canListen`).

**One timetable** (`domain/perform/Performance`). Play's clicks, flute notes and piano notes are one list of moments
(`PlayMoment`), each at its ms from the tune's first step, walked by one loop and sent to one output. The flute's times
are `Playback.steps`' to the ms (the running sum of its rounded steps), so a tune without a piano keeps its times; a
piano time is the start of the flute step it falls in plus its own distance into it, so the two never drift apart (the
plan's call). A moment's asks (`PlayAsk`: what ends first, then what starts) go to the sound as one command
(`FluteTonePlayer.play`, `ToneCommand.Together`), so notes written together start in one block of sound. The loop waits
for each moment by `playClock` from the tune's start (`TimeSource.Monotonic` in the app, the test scheduler's in the
tests), not by adding waits up, so a late main thread catches up. Play ends when both parts have: when the piano goes on
alone, `Performance.scoreToPlay` gives the flute's line a rest to the piano's end, and the animal walks it. That rest is
never saved (`FluteUiState.playScore` in Play): the staff, the count-in and `Playing`'s indices read it, and the writer,
the saving and `flute.play`'s notes read the child's score. Since 2026-12-16 the first screen's page draws it at rest
too (`FluteUiState.pageScore`; the fix offered at play-a-part's stage 1 hand-over, the user's "go with recommendation").
The page lays the piano's lines along the flute's row (`PianoGeometry.RowTimes`), which ended at the flute's last step:
at rest a tune of only a piano drew its piano's lines empty, and an outro's notes stood at the flute's end, one in view
and the others left out. The page at rest is now Play's, so nothing moves when Play starts, and a tune of only a piano
shows the flute's rest over its piano, not the empty slot's "Tap the lines to write a tune" (a book with only a piano is
not empty, `SONGBOOK.md`; Claude's ruling at the build, kept at the user's yes of 2026-12-17). The rest is the page's
alone: writing, the keys and the state's flags read the child's line, the child's place is kept on the child's line
(`TuneStaff`'s `placeLine`), so a place left on the writing staff is still the first screen's and a rest written at the end
still lets it go, and a handle or a hold's far end dragged onto the rest stays on the line's last step (`PartChoosing`'s
`lastOf`). The rest takes no hold, on the flute's row or the piano's lines over it, and offers a screen reader no part
(since 2026-12-17, the user's yes; `PartChoosing`'s `heldStep`, `TuneStaff`'s `placeLine`): built first as a hold on the
line's last step, the spec's call 12, it was found at the review to choose a step out of view on a long outro scrolled to
its end, the rest filling the row, so the child felt the buzz, the words went, and no band or ✕ showed. A child chooses the
ending by holding the last note; a part on it plays on to the piano's end. A hold in the empty room past the row's last
step, where the piano ends with the flute and nothing is drawn, still chooses that step, in view beside it. A child's own
rest at the line's end is drawn to the piano's end (`scoreToPlay` lengthens it) and stays a step of the line, chosen as any
rest. The count-in is as before.

**The sound** (`audio/flute`). The Grand Piano of MuseScore General, the soundfont of the app's flute, as FluidSynth
2.6.3 plays it (velocity 80, no reverb or chorus), in eighteen files made once on the laptop by `tools/PianoSamples.java`:
every fifth key, each playing the two keys either side of its own, 16-bit mono at 24 kHz, 4.75 MB in all (`PianoSamples`,
`assets/piano`; the spec allowed 5). `PianoSynth` plays them in the flute's own stream: 24 keys at once, one more fading
another out over the hush's time; a key let go dies away in 250 ms, with no pedal; the tuning is FluidSynth's,
stretched at the ends as a real piano's. Its keys are added after the flute's block, and the sum goes through
`SoftLimiter` only in a block where the piano sounds; elsewhere the block is the flute's, bit for bit. The files are read
once, by `preparePiano()`, on a thread of their own, when a tune with a piano is on the stage of the shown tab (the tab
shown, the shelf loaded, a book opened, a file placed). Until then the piano is silent and the flute plays on; a read
that fails is logged once (`tone.error reason=piano_load_failed`) and not tried again until the app starts anew.
`hush()` silences the piano too, so Listen to me opens on silence. The license is in the flute's three places
(`assets/piano/LICENSE.txt`, `NOTICE`, and the credits' line `credits_flute_sound`, which names both sounds).

**How loud.** In a tune with a piano the flute plays at `DUET_VOLUME`, half of `TONE_VOLUME`, and the piano at
`PIANO_LEVEL` of that. At the flute's own volume the two together went past the limiter's knee so often that it bent
them 15 to 25 dB under the sound, a crackle on the strikes; at half, 40 dB under or more (`PianoToFileTest`,
`CLEAN_DB`). So a tune with a piano is about 6 dB quieter than one without. The volume is fixed for the whole Play by
whether the tune has a piano, never by a nap, so waking a part never makes the flute jump (ledger, Task 4). The level:
on 2026-12-09 the user heard four files on the A55's own speaker (`PianoToFileTest`: a piano alone, and the flute with
a left hand at 0.35, 0.5 and 0.7), said the piano sounds good and the level "between 2 and 3", and asked for a
recommendation. It was 0.5, the second file: with both hands under the flute (the tune doubled) only 0.5 stays clean
(44.2 dB; 34.0 at 0.6, 27.8 at 0.7), and a right hand sounds louder on that speaker than the left hand they heard.
Change either only by ear, on the phone's own speaker, and keep the duet clean.

**Upright, the page's halves** since stage 3 of 2026-12-10 ("The first screen in motion", the paragraph after "The first
screen"): Play stands on the first screen's page, the flute's half over the piano's at the page's size, the corner pictures
the nap keys, the divider on the band between (the line stood there, and the knob and the tab faded, until 2026-12-11, when
the words went over the page in their row); `PianoCard`, the picture keys' column, `duetScale`
and `DuetRestHeight` went. The piano's lines are as below, at the page's size, their notes after the flute's clip. Until
then, **two cards** (`TuneAndKeys` in `FluteScreen.kt`, while `isDuet`, a flag of the state gone since: Play, and a piano with a note). The flute's
card, then the piano's (`PianoCard`, 150 dp), the line and Stop. Each card has its part's picture key in front of its
lines (`InstrumentKey`, 56 by 70 dp, 3 dp left of the card's inner edge, `InstrumentKeyShift`; the flute's centered on its
staff's middle line), and both cards' lines start at the same place right of it (`PianoGeometry.PICTURE_ROOM`). The speed
knob and the book, faded in Play before, are not shown, so nothing else stands by the pictures. The flute's staff is
drawn at `StaffGeometry.duetScale`: `DUET_SCALE`, 1.2 times the writing size (4/3 before), to make up most of the room
the picture takes, between five and six beats in sight on the user's phone where there were nearly seven; a tune above
c³ smaller in the same card (c⁴ at 0.96); on a short tab smaller again, never under the writing size, and below that the
tab scrolls (`DuetRestHeight` is all the tab holds besides the staff; a hundredth of a dp is allowed for float sums).
The piano's lines (`PianoStaff`) are one canvas with no row of its own: it reads the flute row's place and stands each
piano moment under the flute's place for it (`PianoGeometry.RowTimes`), so it scrolls with the flute's. Its lines are 10
dp apart while what is drawn fits with 6 dp of air to the card's edge (`PianoGeometry.fit`, `EDGE`; the first render had
a low C's ledger line and a lit ring touching the border), closer when notes reach far off the lines, never under 7.5
(`LEAST_GAP`; the plan's call: three ledger lines both ways do not fit at 10). A treble and a bass clef, the time's
figures and the bar lines stand at the flute's places, all in the staff's ink; no key signature (the spec's "nothing to
remember", one drawing for Play and the writing stage). A head
is hollow for a half or longer and black for less, with one flag under a quarter; stems as a book's, down from the
middle line up; no beams, triplet figures or slurs. A note held over a bar line is drawn as a book prints it (the final
review of 2026-12-09, after the user's "follow book approach for every note" of 2026-11-25; drawn once at its start until
then): a head in each bar it sounds in, each piece the length it has in its bar, those after the first at their bar's
start (`PianoPage`, `PianoChord.tiedIn`), each tied to the head before by an arc under the heads, over them when the stem
goes down (`drawTie`), shown from its first head before the next comes into view, and kept inside the card with its air as
a head is (`PianoGeometry.reach` counts it). In rule 1 a moment of tied heads only comes last, so a note struck just before
or after a bar line is never pushed out by a held one; a head tied in from a head rule 1 or 2 left out is drawn as struck,
with its sign. A head tied in is no note struck: it carries no sign
and is never lit; the bars it is held through show no rest (it sounds, so it is no silence). A black note carries its own
sign (♯ or ♭), whatever the key, with no memory through the bar; a white note has none. In a chord the heads and signs
stand in columns as a book sets them (`ChordShape`, since the review of 2026-12-22): a head takes the stem's own side
unless the head before it there is under two places off, and then the nearest column further out; two heads on one
place (C and C♯ struck together, one head drawn twice until then) stand the second right of the first whatever the stem
(below); a sign takes the column nearest the heads whose last sign is clear of it by both
signs' ink, the highest sign first (signs under a sixth apart were drawn through each other), and the chord's reach
counts its farthest column. The flute's line alone sets the spacing, so a chord has the room it is given: its columns of
signs stand as far apart as the room before it lets them (`PianoDrawing.signRoom`, to the heads of the chord before it in
its hand or to the row's start, and no further than a fifth of a head short of the bar line before it, as a sign belongs
to its bar: on the writing stage a bar's first chord had its second column's sharp left of the bar line; `columnStep`),
down to the one column of before where there is none. The row's first chord has about 3 dp to spare, so its signs stand
almost as they did; without the rule the notes' clip cut a second column's sign there to a sliver (the before and after
pictures of that review). Where the room is short the signs still meet as they did, or less (a row's first chord; a
bar's first chord; chords close together): widening the flute's step for the piano's signs would end that, and the spec's
"the flute's line alone sets the spacing" rules it out today. **Two heads on one place with the stem down** stand both
right of the stem, the one nearer the stem's foot at the stem and the other right of it (the user's pick B, 2026-12-22,
"go with B", from the app's own pictures of both looks in the companion: the pair right after a chord, with room, and
right before a chord with a sign, five times their size and at the phone's). Built first was A, a printed page's way and a
second's: a head on each side of the stem. It put the pair's sign a head further left, and wherever chords stand a flute
step apart, which is most rows, the sign was drawn over the chord before it. B's cost, shown to the user beside it: right
before a chord with a sign, that sign can meet the pair's second head, and a printed page does not set the pair so. With
the stem up the two looks are one, and a second keeps the book's way, its lower head left of a stem down. Do not move the
pair's second head left of a stem down again without the user's word. The sounding step (`pianoStep`, the last step
begun, until Play ends) stands on the lit rectangle with its heads in their letters' colors, only while the piano is awake (a thin
yellow ring round each head until 2026-12-15, below, "The lit step"). For the piano the music font gained two symbols on
2026-12-09, the bass clef and an eighth's flag on a stem down (`MusicSymbols.F_CLEF`, `FLAG_EIGHTH_DOWN`):
`tools/cut-music-font.py` keeps eighteen.

**What fits** (`domain/engrave/PianoPage`, the spec's three rules). In Play the flute's line alone sets the spacing. For
each hand: (1) its moments are taken strongest first, a bar's start, then the beats, then the half beats, then the rest
from the left, and a moment is drawn only 12 dp or more from every one already drawn; (2) of more than three notes at one
moment, the lowest and the highest are drawn; (3) a note more than three ledger lines off its staff is not drawn. Rules
3 and 2 come first, so a moment with nothing left to draw takes no place from one that has (ledger, Task 7). A hand
silent for a bar has a whole-bar rest, always drawn; a shorter silence of both hands has its rests, as the app writes
rests (`Engraver.rests`, on the sixteenths), each a moment of its hand in rule 1. The same drawing is meant to serve
stage 2's writing stage, where rule 1 leaves nothing out.

**The lit step** (since 2026-12-15, stage 2 of the piano caret; spec `docs/superpowers/specs/2026-12-15-piano-caret-design.md`,
"Play's piano step"). The step `Performance` is on (`pianoStep`, a silence too) stands on the lit rectangle as the flute's
playing note does (`drawLitRect`, `FluteColors.litBand`, `StaffGeometry.BAND_RADIUS` corners, under everything, the staves' lines
drawn again over it, its heads still in their letters' colors). Who decided what: **said to the user** on 2026-12-15 "unless
you say no": the thin yellow ring round each sounding head, which was there until then, is gone, so "now" looks the same on both
parts (`PianoStaff`'s `ring` parameter, its drawing and `RING_WIDTH` went with it). **The spec's own calls**, "after the builder
check": the rectangle runs from the step's start to its end on the page's spacing (`PianoGeometry.RowTimes`), never narrower
than its heads, from over the upper staff (or a higher head) to under the lower; a silence is lit as the flute's rest is, every
step of the piano, silences too; a step whose heads the page leaves out (rule 1's 12 dp, rule 3's ledger lines) lights nothing,
as it showed nothing before; only while the piano is awake. **Settled at the stage gate's review** (2026-12-15; all in
`PianoLit`, worked out once a step, and `PianoGeometry.litAcross`, `litDown`, `headsAt`): **across**, the rectangle is the flute
step's room at a piece's edge, as the flute's own rectangle is there. `RowTimes.x` gives a head's place and not a room's edge,
so the edges have their own functions: `roomStart(start)` is the room left of the flute piece the step starts at (the step's
first piece with its sign's room in, so a bar line or a breath before it stays outside; one after a bar line inside a flute
note, the room after the line), and inside a piece the head's place less `StaffGeometry.HEAD_X`; `roomEnd(end)` is the room end
of the piece the step ends in, before the bar line, breath or sign room that comes after it. So a step that ends at a bar line
stops before the line's 10 dp slot and the next begins after it, its room never lies over a bar line or a breath between
steps (a head flush right at a bar line widens the rectangle to its own reach, which can touch the line), and a bar line
inside the step's own flute note stays inside the rectangle of a step that crosses it. Inside a piece the rectangle is
shifted `HEAD_X` back from the head's place, so a piano step under a flute note has the rectangle the flute's own note has there, edge to edge; and in a step shorter than its flute piece (the piano's eighths under
a flute half note) the head stands flush right, the rectangle running from where the step's share of the piece begins to
the head's right edge (only the piece's last step reaches the piece's end). A drawn rest counts as
heads do: the rests drawn while the step lasts (not a whole bar's, which stands in its bar's middle) are held in the
rectangle, their glyphs centered on their place (a dotted rest's dot too), so an eighth silence under a flute quarter, whose
rest stands on the room's end, is not half outside it, nor is the last of a silence's several rests, which stands on the
next flute note's head, the rectangle's right edge (`PianoLit.across`, which also keeps a place, scaled with the row, apart
from a glyph's reach, which is in drawn dp). Where the page's spacing gives a step less room than what it holds (a
sixteenth's, 7 dp) the rectangle is as wide as its heads (and a black note's sign, a second's head beside the stem and the rests
drawn there; not ledger lines, stems or flags), centered on them, and a room wide enough that still leaves some out is stretched
to hold them. A silence is lit whether or not its rest glyph survived rule 1, and has no
minimum width of its own. **Up and down**: 1.5 line gaps (`PianoGeometry.LIT_ROOM`) over the upper staff's top
line to 1.5 under the lower's bottom line, or `StaffGeometry.LIT_AIR` (in dp, unscaled, as the writing stage's) over the highest
head and under the lowest where a head reaches further, the span clamped to the card (a high head at the top of the card keeps
its corners round); the card's least room is more than the 1.5 over and under, so the rectangle is whole. The numbers are the
writing stage's (`PianoWritingGeometry.litSpan` reads the same `LIT_ROOM`; `highestHead` is `headsAt`), but the foot is the
staves' and not the piano's pills', as Play's card has none. **Not lit**: a step with notes of which the page
draws no struck head (a chord there that is only heads tied in from the bar before is no step's), and every step while the piano
sleeps (`PianoStaff` is given `awake` and lights nothing when it is false, whatever step the run says; `PianoHalf` also hands it
none). Tests: `FluteDuetTest` (pixels, on a device), `PianoLitTest`.

**The pictures, and sleep.** A picture key (the corner's nap key, `PartCorner`: upright since stage 3, on its side since
stage 5; on its side `InstrumentKey` before) is white in both themes, and stands still: no ring, no hop (the user,
2026-12-09, after Play on the phone: "maybe animation of instruments is distracting", and yes to still pictures; until then
a yellow ring stood round the sounding part's picture, which hopped on the beat, and `fluteSounds` and `pianoSounds` said
when; `FluteDuetTest` holds it still, on the page since stage 3). A tap puts its part to sleep
(`onNap(part)`; `asleep`, the parts asleep, in `FluteUiState`): the key turns gray, the picture at 0.45, with a 💤 at its top right, and its part is silent
from that moment (the flute's note ends at once; the piano's keys are let go, `pianoOff()`). A second tap wakes it, and
it plays from its next note. With 🪈 asleep the child plays their own flute with the piano. A sleeping piano's lines
fade in Play; the flute's never do, as the child reads them, but for a chosen part's count-in, whose veil fades the steps
before the part on both parts until beat one (since 2026-12-15, "The count-in's stones", "The veil"). A nap is Play's alone and lasts while its Play runs: Stop or
the tune's end wakes both parts, a tap with no Play naps nothing, and it is never stored (since 2026-12-12, the user's ok
"so the first screen tells the truth about the next Play"; it stayed through Stop until then, and ended with another book
or a placed file). Listen to me, which has no piano, draws no corner picture (the final review of stage 3: the 💤 stood over
the flute the child was playing), and the first screen at rest shows both parts awake, its corner pictures with no 💤 and
the piano's lines unfaded (since 2026-12-12, the user: "first view can't show disabled state"; the nap showed there after
Stop from stage 3 until then), as every Play now starts. To a screen reader each key is a switch, "Flute" / "Flauta" and "Piano" / "Klavir"
(`flute_part_flute`, `flute_part_piano`), on while awake; the piano's lines say nothing. No word or number is added on
the screen.

**On its side** Play stands on the first screen's page too since stage 5 of the redesign (2026-12-11; the user, of its
fourth drawing: "why on first screen there is no room to show both notes lines?"; "Sideways", "The first screen on its
side"): both parts always in view and never scrolled, the piano's lines what they need (`PianoGeometry.sidewaysHeight`,
112.5 to 150 dp), the flute as large as the rest lets it with no names row (0.49 at 360 dp tall, 0.72 on the A55; "No names
row in a duet on its side"), the nap keys in a 40 dp
gutter left of both parts (`PageGeometry.GUTTER`), Stop filling the column. Until then there was no height for a second
card (Claude's call in the spec): the piano was heard and not drawn, the flute's card kept the knob and the book, and two
picture keys (`InstrumentKey`) stood side by side, 8 dp apart, over Stop (`FluteRunningSideways`' `pictures`). A tablet
grows as it does.

**From a file, in a book.** A file opens as any file does, with no new screen, word or line: its piano is a part with
two staves or one that calls itself a keyboard, its flute the first other part, and a piano never makes a file refused
(`data/musicxml/CLAUDE.md`, "A piano in the file"). A book's file holds the piano as a second part, and placing a file's
tune in a book replaces both parts (`SONGBOOK.md`, "A book with a piano").

**Known, and open.** A note made longer in the middle of either part moves that part's later notes, and the other does not
follow: the flute's has slipped against the piano since 2026-12-12, and the piano's against the flute since 2026-12-15 (the
user's pick A, "Writing the piano"). After the flute's line of a tune with a pickup is wiped, the piano's bars are counted from
its first note (ledger, Task 2). The stage's gate is open: the user plays their own flute and piano file on the phone's speaker
and reads the Croatian; that file goes through the limiter's measure first, and if it is under 40 dB, `DUET_VOLUME`
comes down to fit (ledger, "Open"). The rulings taken while building (ledger, Tasks 2 to 7) are Claude's and have not
been put to the user.

Tests: `PianoPartTest`, `PianoCarriedTest` (every change keeps the piano), `PerformanceTest` (with no piano, Playback's
moments to the ms), `PianoPageTest`, `PianoSynthTest`, `PianoToFileTest` (the listening files and the limiter's
measure), `ToneRenderLoopTest`, `PianoFileTest`, `PianoBookTest` (a book with no piano is the bytes of before),
`FlutePianoTest` (a tune without a piano plays as before; naps; Listen to me never asks for a piano note),
`PianoGeometryTest`, and `FluteDuetTest` (the page's halves and the nap keys, their taps while the row slides and 2 dp past their drawn edge since
2026-12-12, the fit at 412 by 653 dp, upright and on its side; the two cards until stage 3; on the JVM and the emulator).

## Writing the piano

Since 2026-12-09, stage 2 of the piano, "Write it" (spec `2026-12-08-flute-piano-design.md`, "Writing it (stage 2)";
plan `docs/superpowers/plans/2026-12-09-flute-piano-write-it.md`; the rulings taken while building are in its ledger,
`.superpowers/sdd/2026-12-09-flute-piano-write-it/progress.md`, and are Claude's, not put to the user). The first build of
stage 1 had no way to see there was a piano while writing, and the user: "implemented flute tab is different from what I
have approved, user don't see toggle in top right corner". The drawing is the one of stage 1
(`piano-matching-icons.html`), whose numbers the stage keeps.

**The instrument tabs** (`InstrumentTabs`, since stage 5 of the redesign, 2026-12-11, upright and, since its Task 16 the same
day, on its side, where the writing screen's row is the same; the user at its third drawing:
"I was thinking you are goin to use same approach in writing and display instruments as tabs"). 🪈 and 🎹, each a `PageTab`,
the tune's tab's shape and look (80 by 52 over the card's edge, round at the top, the card's pale outline, no shadow), 4 dp
apart, `StageCorner` in from the card's start, their feet on its top edge on the writing screen's top row. The chosen one is in
the card's fill with its foot over the card's outline, so it is one shape with the card; the other is in the screen's
background (`FluteColors.page`) and its foot is the card's outline, so it stands behind it, as a folder's tabs. Their gesture,
their words and what a change does are the toggle's, below.

**The toggle** (`PartToggle`, gone with stage 5 of the redesign: upright at its start, on its side at its Task 16; the user:
"on enter put it as togle same as was on very first design so user can see there is piano section also"). Two pictures in
one outline (3 dp, radius 24, a 4 dp shadow), `ic_part_flute` and `ic_part_piano` at 50 dp wide in cells 62 by 34, each 48
tall to the finger; white, the chosen cell in `FluteColors.chosen` (at night the other cell `raised`). On its side its right
edge stood 6 dp inside the staff box's, its top 10 dp over the box, its shadow's end 35 dp under the box's top; upright,
from 2026-12-10 (the redesign, spec `2026-12-10-flute-tab-redesign-design.md`, "The writing screen (upright)"), it stood
at the start of the writing screen's top row, left of ✓ OK (`OkPill`), over the box. What follows holds for the tabs in
its place: they are shown while the child writes, upright and on its side, never while the tune runs. A tap on the other picture (`FluteViewModel.onPart`) silences a tapped note, ends a held key, lets a
chosen step go and drops a waiting ♯♭ or ⌒ (reason `part`), and asks for the piano's files (`preparePiano`), so the first
piano key sounds; on the chosen one it does nothing. 🪈 is chosen when the app starts; the choice stays through Play,
Listen to me and the books, and is never stored. To a screen reader: two buttons, "Write the flute" / "Piši za flautu" and
"Write the piano" / "Piši za klavir" (`flute_write_flute`, `flute_write_piano`), the chosen one selected, as the octave
pills. With 🪈 chosen the stage was the one before plus the toggle: Play, Listen to me and the writing staff of a tune
up to d² were the same pixels outside the toggle's box (the plan's probe pictures).

**No flute note under the toggle** (the user: "confirm this will not have issues with high notes for flute?"), while it
stood in the box. On its side the staff was first lowered in its card (`Fit.drop`) and drawn smaller only where the card
had no room for that, to `belowToggle` at most (its stem's top 2 dp under the toggle's shadow; (box - 37) / (143 + 9p) for
the highest place p). Upright the writing scale was at most `belowToggle` too, until 2026-12-10, and on its side until
stage 5: the tabs stand over the box in both since, and the box's room alone sets the scale (`StaffGeometry.fit`). A
smaller staff's row starts no further left than at full size (`writingClip`, kept so that no note moved when the book
button went; the book stood no higher than the clef's foot then, `writingBookTop`). A c⁴ tune in the box (257, 0.80 since
2026-12-10; 0.66 while the toggle stood in it) keeps its names' letters at 13.7 dp.

**The keys while 🎹 is chosen** (`domain/edit/PianoKeys`, `PianoWriter`). Four octave pills, C2–B2 to C5–B5 (C–H, c–h,
c¹–h¹, c²–h² in Croatian), C3–B3 first, the flute's octave kept apart; a screen reader hears "Octave 2" to "Octave 5", in
Croatian "Velika oktava", "Mala oktava", "Oktava 1", "Oktava 2" (`flute_octave_great`, `flute_octave_small`). ⌒ and 😮‍💨 are
not there (a piano has no breath, and a slur would change nothing one hears). The letters, ♯♭, 💤 and 🧽 keep the flute's
rules: the lengths by the hold at the writing pace, the newest key winning, the rejoin window, the rest key going on with
its silence, the cap of 200 steps (a key at the cap sounds and adds nothing). The piano has a cap in time too (since
2026-12-10, the review of the piano's keys): nothing begins past 1,200 quarters of the tune (`PianoPart.MAX_QUARTERS`, the
book's reader keeps no note that does), so there a key sounds and adds nothing, as at 200 steps. A letter's note is struck at
the caret's time, the part's end at the end ("The caret, the taps and the keys" below); from c¹ up it is the upper hand's,
lower the lower's. A press goes to the chosen part's writer, a release to the writer that holds the key, so a finger on a key
when the other tab is tapped is ended and its lift reaches
nothing. A held 🧽 repeats in the part its hold began under (`onEraseLast(part)`; `eraseLast(part)` does nothing
for the other part): the other tab tapped under a held sponge ends its repeat and erases nothing more (the final review: a
tick in the frame before the key was drawn anew took one more step of the other part). A piano key let go of rings the
rejoin window out (`HOLD_REJOIN_MS`, 60 ms) before it stops, so a press the touch screen splits in two is one sound,
struck once; a press of another key in that window stops it first, and whatever takes the sound (a tap's sound, a key of
the flute, Play, the other tab, a book) stops it at once (`pianoRinging`; the final review: a bounce struck the note again).

**One owner of the tune.** `PianoWriter` reads the part from `ScoreWriter.score` and writes it through
`ScoreWriter.piano(part)`, the one method `ScoreWriter` gained, and keeps no copy: a book opened under it is never written
over. When the part it finds is not the one it last saw (by identity: another book, a placed file) it drops its held key, its
chosen step, its waiting sign and its rejoin window first, and puts its caret at the end. Every piano change goes through
`save()`, so it clears Your turn's marks as every write does. The flute's 🧽 never wipes the piano, even with the flute's last
note (the child cannot see it there); with 🎹 chosen, 🧽 held wipes it step by step, and a book whose piano is wiped is the
bytes of a book with none.

**The caret, the taps and the keys** (since 2026-12-15; the user, at the hand-over of the flute's caret: "piano or flute notes
lines should behave exactly same and they should share components as much as possible"; spec
`docs/superpowers/specs/2026-12-15-piano-caret-design.md`, plan `docs/superpowers/plans/2026-12-15-piano-caret.md`, both local;
stage 1 of two, the second being Play's piano on the lit rectangle). Picked by the user from the app's own pictures
(`.superpowers/brainstorm/piano-caret-2026-12-15/`): **A**, the flute's rule exactly, adding, erasing and a changed length all
moving the later piano notes (B kept a changed note in its place and was not picked: a key held on a chosen note would have
done one thing on the flute and another on the piano), and **height 1**, the caret and the lit rectangle over the piano's own
lines and names (2, the whole stage like the old column, crosses the flute's name pills and lights a flute name that is not
chosen). The cost, named to the user: an edit in the middle of the piano slips the rest of it against the flute, as an edit in
the middle of the flute has slipped the flute against the piano since 2026-12-12. The spec's calls marked *my call* were okayed
with it; what is told below as the build's own was taken while building and has not been put to the user.

*The caret* (`PianoWriter.caret`; `domain/edit/CLAUDE.md`): a place between the part's steps, 0 before the first to their
number at the end, never saved, kept by the start of the step before it, so that it stays right after that step while the steps
after it move, and a caret at the end is always the end. It is put at the end when writing opens, when another book or a file
comes and when the part changes under the writer by anything else. Each writer keeps its own (*my call*): 🪈 and 🎹 on the tabs
move neither, a tap on one staff never moves the other's, and opening writing puts both at the end. A chord is one step: it
takes the caret and the choice whole.

*The taps* are the flute's table, one rule for both writers (`CaretTaps.tap`, which `ScoreWriter` and `PianoWriter` both call;
`CaretTapsTest` holds the table, `PianoWriterTest` feeds both writers the same taps): a tap on a step puts the caret right
after it; with the caret already there and nothing chosen, a tap chooses the step (the lit rectangle, the caret hidden); a tap
on the chosen step lets it go, the caret after it. A tapped step sounds, a chord whole, each note its own length at the knob's
speed as Play times it. The clef and the time figures (`ClefTap`) and the few dp before the first step (`beforeFirstStep`, and
the first step's own hand-off when its touch target reaches there) put the caret before the first step, none of them on an
empty piano; a bar line's room after a step, between two steps or at the piano's end after a full last bar, is the tap on the
step before it (`onBarTapped`: the caret after it, drawn on the bar line, and a second tap there chooses it, as the flute's
bar line, the last one too; `PianoWritingGeometry.stepBeforeBar`; inside a step that room is the step's); the stage beside the
steps, and in the flute's time past the piano, puts it at the end (`onStageTapped`); the view model routes the clef's, the bar line's and the stage's taps
(`onClefTapped`, `onBarTapped`, `onStageTapped`) to the chosen part's writer, a piano step's is `onPianoStepTapped`
(`PianoWriter.tapStep`; the old `PianoWriter.select` is gone), and the state carries the piano's caret beside the flute's
(`FluteUiState.pianoCaret`, `pianoCaretAt`). A step's cell runs the block's height, so a tap on a flute name pill is a tap on the
piano step under it (the user's yes at the final review of stage 2). The text editor's tap move and its one exception are the
flute's ("The caret (2026-12-12)").

*The keys* are the flute's, on timed notes that may overlap (a file's bass note under a tune, a chord whose notes end apart),
and **one rule says what moves** (`PianoWriter`'s `changed`; *my call*, shown to the user in the pictures): every note struck
at or after the place a change ends moves by the time it added or took away, and the part's end with it; a note struck before
keeps its start and its length, even one ringing across the caret (the long C3 under the tune keeps its whole bar); the one
exception is the part's own rule, that a piano cannot strike one key in one hand twice: `PianoPart.of` cuts a note where its
key is struck again. With nothing chosen a letter's note is struck at the caret's time, the start of the step after it, and
grows as the key is held: the caret stands right after it from the press, and every later note moves on by its length at each
step of its growth and back when the length comes round to a sixteenth (*my call*: every length is worked out from the part as
it was at the press, never from the last length, and a bounce of the key goes on with the same step and the same part). 💤 adds
a silence there and grows it the same way; it cuts a note still sounding at the caret, so the silence is a real one, drawn and
tappable, and beside a silence it makes that silence longer (silences side by side are one step), as on the flute. On a chosen
step a letter or 💤 makes the step that one note, or a silence, as long as the hold, in the step's time (its start to the next
step's start, the part's end for the last step): the notes struck there go, a chord whole, later notes move by the new length
less that time, a note struck earlier that still sounds goes on under a new note and is cut at a silence; when the key is let
go the choice ends and the caret stands right after the step it wrote. 🧽 with a step chosen erases it, a silence too, once,
never repeating on, and the choice with it, the later notes moving back by its time and the caret staying where it was ("Erase
the chosen note"); with nothing chosen it is a backspace, the step before the caret erased whole and the caret one step back,
repeating backwards when held, off at the start but while a ♯♭ waits, which it drops. A note struck earlier that rings into
erased time keeps its length. The cap and the limit: a key that would add a step past 200 sounds and adds nothing, wherever the
caret stands (decided at the press, as the flute's, so a growth over a file's long note may reach 201; the build's own), 💤
beside a silence adds no step and is taken, and nothing is struck at `PianoPart.LIMIT` (1,200 quarters) or later: at the end
that is the rule of 2026-12-10, and in the middle or on a chosen step a key sounds and adds nothing when the part's last strike
plus a bar of the tune's time (the hold's top) would reach the limit (*my call*: a rule that can never push a note past it; it
matters only to a file's piano near 300 bars of 4/4), or when the part's end plus that bar would pass `PianoPart.LATEST_END`,
where the book's reader ends a part (the build's own, so that what the keys write reads back from a book as written:
`PianoBookTest`, near the limit too). Unchanged: the lengths and their round, the pace, the newest key, the rejoin window, ♯♭,
the octave pills, the hand by pitch, the ring-out after a key is let go, no ⌒, 😮‍💨 or sticker key with 🎹, the flute's 🧽 never
touching the piano.

*What it replaced* (the spec of 2026-12-08, "Changing a piano step"): a tap chose a step at once and a second let it go; a
letter made the chosen step that one note, and 💤 or 🧽 made it silent, its time kept, and let it go; the step stayed in its
place and no other note moved, a longer new note ringing on under the next ones; 🧽 with nothing chosen erased the last step,
and a note or 💤 was added after everything had ended, in a yellow column at the end that the row followed
(`PianoWritingGeometry.follow`, `PianoLetGo`). `flute.piano_select` reason `rest` was logged at the rest key's press.

**The stage** (`PianoWriting`, `PianoWritingGeometry`), in the flute's box, so no key moves. A block 206 dp tall stands
centered in the box, upright and on its side (`blockTop`: from 25.5 in the 257 box; 19.5 in the 245 of a phone 360 dp tall on
its side), as the tabs stand over the box in both (upright since 2026-12-10, the review of stage 1 of the redesign; on its
side since stage 5, until when the block stood between the toggle's shadow and the box's bottom, as it did upright before,
from 60 in the A55's 292). On its side the writing card is never under 250 dp, so its inside holds the block and its
row's air, the 6 dp the row reaches over and under it (`PianoWritingGeometry.LEAST_BOX`, 218; under 333 dp tall the screen
scrolls, "Sideways"): the flute's names as small pills (23 dp, its rests 💤, its breaths not drawn; said by nothing; a tap on
one is a tap on the piano step under it, whose cell runs the block's height: the user's yes at the final review), the piano's
two lines, and a pill a step (36 dp) under them, at 170. The lines are 10 dp apart, closer (never under 7.5) where notes reach
far, with the writing stage's own rooms (`PianoGeometry.fit` with 1.5, 2.6 and 2.6 spaces: Play's least rooms give 9.8 in
147 dp).
They are drawn by Play's card's own code (`drawPianoLines`, `drawPianoNotes`, `PianoDrawing`), from `PianoPage` with
`minApart` 0, so rule 1 leaves nothing out. A pill shows the note's name in its letter's color (15.5 dp), a chord's cut
in two, its highest letter over its lowest (11.5 dp each), a silence 💤; a name too wide shrinks to 9 dp and otherwise is
not drawn. Bar lines run through the piano's pills, the full pill height as through the flute's names, but not through a
pill whose name they would meet (1.5 dp of air round its letters): a step's first piece can be narrower than a beat, and
its name then stands where the bar line falls. The staves above show the bar line there (the final review: a line broken
round the name left stubs over and under it and a dot between a chord's two names; the name moved past the bar line, as
the flute's names are, `StaffGeometry.stuck`, has no more room there, a quarter over the bar having 14.5 dp a side). Where the
next note goes stands the flute's caret (since 2026-12-15; `CaretLayer`, `FluteColors.caret`, 3 dp with round ends, blinking,
handed its top and foot by the stage): from 1.5 line gaps over the upper staff's top line, or `StaffGeometry.LIT_AIR` over a
higher head of the lit step as the flute's `litTop` does, to 6 dp (`COLUMN_AIR`) under the piano's pills
(`PianoWritingGeometry.litSpan`); never over the flute's name pills, which are never lit (the build's own: the keys' F5 to B5
would reach 1 to 5.3 dp over their foot). It stands on the boundary of two steps, on the bar line between them over it, before
the first step at its start, and at the end in the row's end room, `StaffGeometry.CARET_END_X` past the last step or
`CARET_END_X_AFTER_BAR` past a last bar line (`PianoWritingGeometry.caretX`, the flute's places), on an empty piano at the
row's start, `CARET_END_X` in (*my call*: the flute's empty staff has its hint there, and a hint on this stage would be a new
word; tapping onto 🎹 with no piano is the commonest way in); it is not drawn while a step is chosen or the tune runs. The
chosen step, or the one a key holds (a step a key grows, or the chosen one it writes over), stands on the lit rectangle
(`drawLitRect`, `litBand`, 7 dp corners, the step's whole room wide, over a bar line inside it too, under everything, the staff
lines drawn again over it) from the same top to the same foot, its heads in their letters' colors, with no ring round them or
the pill (Play's card the same since stage 2 of the same day, "The piano in Play"). The row's end room is the flute writing
staff's (`StaffGeometry.endPadding(writing = true)`: its 4 dp and the caret's 14). The yellow column that stood at the end
until 2026-12-15, with its cell (`PIANO_COLUMN_TAG`), is gone. On its side the knob stays and the book's middle stands on the
piano's pills' middle; upright the writing screen draws neither since 2026-12-10 (the knob and the tune's tab are the first
screen's), so the stage is the box alone.

**The spacing is the piano's.** Each step has the room a flute step of its length has (a beat's 29 dp a quarter), never
under 29; a bar line takes its 10 dp where it falls, inside a step too; inside a step a time stands by its share of the
step's room. Past the piano's end, and where it is empty, time runs at a beat a quarter, to the flute's end: the row is as
long as the longer part. The flute's pills stretch from their start's place to their end's.

**One row, never one wide node** (a file's 1,200 quarters of sixteenths is about 140,000 dp, and Compose stops at 262,143
px). A `LazyRow` of cells (`RowCell`): each step's pieces cut at its bar lines (its first piece is its screen reader's
button: its names low to high, or "Rest", then its length as a flute step says it, "C3, E3, G3, 2 beats", "Rest, 1
beat", the names alone for a length no `Duration` writes; selected while chosen), the bar lines' slots (a slot inside a
step is that step's, as its pill runs on over it, and a tap there is a tap on the step; one after a step, between two steps or
at the piano's end after a full last bar, is the bar's since 2026-12-15, the tap on the step before it, and a second tap there
chooses it; one among the flute's bars past the piano has no piano step before it and is no one's, and a tap there goes to the
stage, as on the flute's staff: the final review) and the flute's bars past the piano. A step says
"Write after this note", or "Change this note" when the caret stands after it or it is chosen, as the flute's steps do, and the
clef area "Write before the first note" (`StaffTaps.kt`, shared). To a screen reader
the row is "Your piano, 3 notes" / "Tvoj klavir, 3 note" (`flute_piano_line`: its sounding steps, a chord one), as the
flute's staff is "Your tune, 3 notes". It takes the taps, the scroll and the screen reader; the canvas under it draws only what
is in view, from the row's place (`rowPx`), as Play's card reads the flute's row (the writing rows' own moves read it too
since 2026-12-19, `TuneStaff.kt`'s `onRow`: they had a reading of their own, up to half a dp from this one). The row's place lives in `FluteContent`
(`pianoPlace`, beside `staffPlace`, above every screen since 2026-12-10).

**The row's place is the flute's writing staff's, a text editor's** (since 2026-12-15; the user's rule for the flute that day,
"user can scroll and leave caret outside of viewport, but if user tap caret should be there"): one rule for both rows,
`WritingRowPlace` (`TuneStaff.kt`) with `WritingSeen`, which the flute's `WritingPlace` and the piano's `PianoPlace` call, each
handing only where its caret, the step before it and a held step stand. When a key or 🧽 writes, or a key is let go, and the
caret or the step before it would leave the card, the row moves by `StaffGeometry.writingMove`, animated: a note held in the
middle only as far as its head needs, never back as its length goes round (`PianoWritingGeometry.heldTarget`, `headX`);
otherwise to the anchor, the last piece of the step before the caret, so that step's end and the caret stand in view and a long
step is never kept whole (`PianoWritingGeometry.anchor`; at the end too, the last piece of the piano's last step, not the row's
last cell, which with a longer flute would leave the caret off the card: the build's own). When a tap leaves the caret off the
card the row moves at once by `StaffGeometry.tapMove`, never animated; a drag never brings it back, and a chosen step holds the
row. Where it stands when the stage comes (`PianoWriting`'s `opening`, a `PianoOpening`): at the caret when writing opens, as
the flute's writing staff (the first screen's dragged place is no longer carried in; *my call*); where the child left the
flute's writing staff, after a switch from 🪈 to 🎹 inside writing, if the child placed it there (`PianoOpening.At`, once for
each time the child put it); where it stood after a turn of the phone or back on 🎹 with the flute's row unmoved
(`PianoOpening.Kept`), where the caret may be off the card until a tap or a key. On the narrowest row (640 by 360 on its side)
the whole note kept before a step a key grows can be cut at the clip, a sliver of its head beside the bass's time figure, as
Play's card and the flute's staff cut heads.

Turned down while drawing it, not to come back: a bear among the tools' keys ("it put bear on same level as regular
note") and one picture before the lines that turned into the other (it hid that there is a piano).

Tests: `PianoKeysTest` and `PianoWriterTest` (the flute's rules, one test feeding both writers the same presses and one the
same taps; the caret, a letter or 💤 in the middle, a changed length both ways, the sponge, the round from the press, the cap
and the limits), `CaretTapsTest` (the table), `PianoStepChangeTest` (over random parts, a change moves exactly the notes struck
after it, by the time it added or took away, and the notes before keep their start and length), `PianoBookTest` (what the keys
write reads back from a book as written, near the limit too), `WritingSeenTest` (when a row looks at where it stands),
`WritingFitTest` (`ToggleGeometryTest` until stage 5), `FlutePartTest`, `FlutePianoWritingTest`, `FluteViewModelTest` and
`FluteUiStateTest` (the taps and keys by part, the logs, the sponge's rule), `PianoWritingGeometryTest`, and on the JVM and the
emulator `InstrumentTabsTest` (`PartToggleTest` until stage 5), `PianoKeysTest` (androidTest) and `PianoWritingTest` (the
stage, its fit at 412 by 653 and 360 by 602 at twice the text, on its side, a 4,800-step piano at density 4, the caret's place,
the taps on a step, the clef, a bar line, the stage and a flute pill, the words, the rectangle with no ring, the row's place on
a write, on a tap, on opening and on a turn).

## A part of the tune (2026-12-15)

The user, 2026-12-15: "on first flute view player needs to be able to select portion of notes and when user click on play
it should play just selected section". A child stuck on a few notes wants to hear just those, again, without the whole tune
before them; with stage 2, to play just those and be heard. Spec `docs/superpowers/specs/2026-12-15-flute-play-a-part-design.md`
(the user's yes the same day), plan `docs/superpowers/plans/2026-12-15-flute-play-a-part.md`, ledger
`.superpowers/sdd/2026-12-15-flute-play-a-part/` (local). Two stages: stage 1, the part chosen on the first screen, its words
and its ✕, and Play playing only it; stage 2 (2026-12-16), Listen to me listening to only it, built once stage 1 was
committed ("Listen to me with a part" below). What
must not be broken is in `CLAUDE.md`, "A part of the tune"; how it is drawn, "The first screen" (its "A chosen part on the
page"); the count-in, "The count-in's stones" (its "A part's count-in" and "The veil").

What the user picked, on the app's own first screen rendered on the JVM with the proposals drawn over it at 1 px = 1 dp (the
brainstorm pages `play-a-part-2.html` and `play-a-part-3.html`, named in the spec):
- How to choose: **A, hold a note, then drag** (a long press puts the band on a note with two text-selection handles, and a
  drag takes in more), over **B**, a 🚩 key and a tap on the first and last bar: "I don't want new buttons for selection".
  A's cost, named on the page: nothing on the screen says it exists (the 2026-11-18 octave test; the app's one other long
  press hides the credits from children). The words answer it.
- Play plays the part **once**, no loop; its ends are **any note** (the user clicked "whole bars", then "any note"; the last
  click stands); the part **stays through Play, Stop and writing** and goes with another slot, a file or another tab;
  Listen to me uses it too, **as a second stage**.
- The words: **in the names room under the flute (H1)**, over two cramped lines between the knob and the tab; shown
  **whenever the tune has notes and no part is chosen**, over only until the first part is chosen on the phone. They override,
  for these words alone, 2026-11-17's "turned down any view that only explains a control".
- The clear key: **a ✕ on the band's corner (K3)**, over one in the cell under the clef and one between the knob and the
  tab. Its costs, named on the page: small, it scrolls with the band, and high notes' stems reach there; so it stays in view
  while any of the band is (call 3), and its fill keeps it readable over a stem.
- **Call 5, the fade**: the steps before a part fade through its count-in, so the stones can stand there. The user, after the
  builder check, 2026-12-15: "keep the stepping stones, go with your recommendation". The other way, named and not taken: no
  stones for a part, the tick and "Get ready" alone. It was built last in stage 1, as the largest piece (`leadRoom`, `stoneX`,
  `runKept`, `RowSlide`, `LetGoPlace.ended` and `runEndRoom` all counted from the row's start), so dropping it would have
  touched nothing else.

Dropped before the pages: a strip of little bars (a second copy of the notes), flags dragged along the staff (a drag is
harder for a child than a tap), a key in the page's top corner (high notes' stems, the 2026-11-04 lesson).

Claude's calls in the spec, approved with it: the part is step indexes, held by the view model and never stored (call 1);
Play windows the whole tune's performance rather than cutting the score, so marks, slurs, ties and ringing piano keys stay
right (2); writing moves the part with its notes (4); held at the row's edge, the row scrolls on at a steady speed (6); a
short haptic tick (7); a long press on the piano's lines chooses the flute step sounding there (8), and past the flute's end
its last step (12; since 2026-12-17 the page's rest to the piano's end takes no hold, the user's yes, "The piano in Play"); a tune with no flute note has no part and no words (9); a piano key sounding across the part's start is
struck again there (11); a part ending on the flute's last step plays on to the piano's end (12).

Ruled while building, on 2026-12-16, for the user to see at stage 1's hand-over (the user had not seen them when this was
written):
- the ✕'s fill is the card's, navy at night, where the night caret on the spec's white is 2.05 to 1;
- the words show only where they fit whole at their floor, never cut, so an English child on a 640 x 360 phone on its side
  with a piano sees none;
- the band's two feet (`duetFoot`, `soloFoot`), so the handles hang whole, and the last handle turning inward at the card's
  side or its round corner;
- an edge scrolls the row only for a finger moving toward it (the spec's "until the finger moves back"): with the zone
  alone, a drag inwards from the clef's side scrolled the row back under the finger;
- on a tune with a note a hold off a step does nothing, its drag no scroll and its lift no writing (the spec's "does nothing"), while a tune of only rests
  and the empty slot have no part gesture and keep their writing at the lift; of what is under a hold only the 🎹 ＋ strip
  keeps its own tap (the corner pictures and the divider take no finger at rest: a tap there is whatever lies under them);
- the veil in the card's color, navy at night;
- a part's first stone placed at once. Not taken: the row's spring at a part's Play start, which slid the page right by the
  lead-in's width as every Play of a part began; it stays for the whole tune's Play from a dragged page;
- the running row keeps the tune's own end room: one counted from the part's first step made the steps jump when a part near
  the tune's end ended, against the spec's "only as far as it does at a tune's end"; and a Stop on a stone shows the page
  where Play began.

How choosing is built. One watcher of fingers on the page (`choosingParts`, `PartChoosing.kt`), first in the page's modifier
chain, reads every event in the Initial pass, before the row's scroll, the lines' taps (the flute's band and the piano's
lines, since 2026-12-17; the steps', the piano half's and the page's own tap until then) and the page's swipe. It takes
nothing until the long press's time (`viewConfiguration.longPressTimeoutMillis`) with the
finger within the touch slop, so a swipe and a tap are as before; from then on it consumes that finger's every change, the
lift too, so no child sees the drag or the lift and nothing opens writing. A down on a handle's touch box is the handle's at
once; a down on the ✕ is left to the ✕'s own tap. `PartTouch` keeps where each of these was last laid out (`onPlaced`) and
finds a finger by it. While a tune runs the page has no `Choosing` and the watcher takes nothing, so the nap keys keep every
tap. The edge scroll is a job on the row's own `scroll` (`MutatePriority.UserInput`): each frame a frame's share of 320 dp
a second, the end under the finger reached after it, until the finger leaves the zone or lifts. Toward the end it stops
where the child's line ends at the row's right edge, its last step and the bar line closing it whole (`lineEndRoom`, since
2026-12-17, the user's yes): since the page drew Play's rest to the piano's end at rest (2026-12-16), a hold held at the right
edge of a long outro scrolled on through the whole rest, about 5,800 px for six bars on an upright phone, and the part ended
on the last note with its band and ✕ out of view. A tune with no outro stops 4 dp at rest sooner than at the row's end, its end
padding (`NOTES_END_PADDING`). The view model only checks
that a part can be chosen (the books read, nothing running, the first screen shown), puts it and logs.

Listen to me with a part (since 2026-12-16, stage 2; spec, "Listen to me with a part (stage 2)"; built once stage 1 was
committed). `FluteViewModel.beginBeatRun` reads the part once. With one, the run's timetable is `Timetable.ofPart(tune,
part.steps, pulse, startAt, holds)`, the part's own as Play's count-in is, and the tick's `ClickHold`s are its holds. Of the
whole line's holds (`Holds.of`) `ofPart` keeps those whose step is in the part, each moved to the part's time: the hold of
the step just before the part ends where the part's first step begins, so it is not the part's, and the part's last
step's is. `BeatRun.Setup.tune` stays the whole line, at its own indexes, and `Setup.part` names the steps. The part's
timetable alone says which steps are judged, so the marks, the heard notes' bubbles, the ended line (`Listening.often`, over
the timetable's notes, ruled 2026-12-16) and the end (`Listening.ended`, after the part's last note, or two silent bars) are
the part's with no other change; `flute.listen_done` counts the part's marks. Two rules read `part` themselves (ruled
2026-12-16): `marked()` stops a slot at the part's last step, as the part's slots stop there, so a staccato or a fermata on
a note joined on after the part cannot forgive the part's last note; and `isTongued()` is false when no slot comes before
the note, so the part's first note, which Play of the part strikes (`Performance.window`), is never ✂️. For a whole tune
neither changes anything: its first slot is step 0 or comes after breaths alone. The page is Play's with a part while the
run runs: the band, the stones before the part's first step, the veil over the steps before it until beat one, and the page
at the part's first step ("The count-in's stones", "A part's count-in"); a run that ends by itself keeps the band and the
page's place, the stones and the veil having gone. It has no ✕, no handles and no words, as in Play,
and no piano (`showsPiano` is false in Listen to me), so a duet gets the flute-only foot and one veil. `FlutePage` no
longer hides the band while Listen to me runs, and `leadStep` is the part's first step while any run runs (`isRunning`),
so the ended screen keeps the part's lead room and nothing moves when a run ends by itself. The part stays when the run
ends or is stopped. A part of rests alone (a hold on a rest chooses it) gives Listen to me nothing to check: its button
is gray, as for a tune of rests alone (`FluteUiState.canListen`, ruled 2026-12-16 at the review of Task 9; no control is
added; Play keeps its ruling, which plays such a part's silence). The domain still walks such a part and ends after it
(`BeatRunTest`), which the screen never starts. The recorder writes `session.part from= to=` after `session.pulse`, with a
part only. `start=` stays the tune's own pickup, as `tools/session-report.py` reads it: the part's timetable starts at the
part's place in its bar, so the recorder works the tune's start back out with `Timetable.tuneStartOf`, `ofPart`'s
inverse. `holds=` counts the part's own holds, and the replay builds the timetable with `ofPart` when the line is there;
a session without it replays as before (the `sessions` skill). `flute.listen` gains `from` and `to` ("Log events"). The
user had not seen these rulings when this was written.

Tests: `ChosenPartTest` and `PartEditTest` (`domain/flute`), `PerformanceWindowTest` and `TimetablePartTest`
(`domain/perform`: also a part's own holds, at its places, a fermata at a part's edge in a tie or a slur, and
`tuneStartOf` as `ofPart`'s inverse); `BeatRunTest` (a run over a part: its steps only, its end, its ended line, a
fermata's wait, the first note struck, the last note's own marks, a part of rests alone); `FluteChosenPartTest` (what
keeps and clears the part and its log lines; Play of a part: its asks, its end, its count-in, "Get ready"; Listen to me
with a part: its setup and tick, `from` and `to`, the part kept, the button off for rests alone); `FileSessionRecorderTest`
and `BeatReplayTest` (`src/testDebug`: a run over a part written and read back to the same timetable, in several shapes, and
replayed to `diff: none`; a session with no part replays as before); `PartGeometryTest`, `StaffGeometryTest` (`stepAt`,
`leadMark`, the lead-in at the tune's start as before, a part's end room) and `ThemeContrastTest`; `ChosenPartScreenTest`,
on the JVM and the emulator (the band's bounds upright, on its side, with a piano and at night, the ✕ in view at the edges,
the handles whole in the card, the words shown and gone, every hold, tap and swipe, the screen reader's actions, the row
left where it stands, the stones and the veil, and Listen to me's page with a part: band, stones and veil as Play's, and
where a run that ends by itself leaves them); and `ChosenPartGestureTest`, on a device only (`needsDevice()`: the long
press and drag, the edge scroll at both edges, a swipe and a tap, a handle's drag, the ✕'s tap). The first screen with no
part, and Play's count-in with no part, were compared before and after, picture by picture (the ledger). In real motion,
by ear and under a child's finger it was not judged when this was written: that is the phone.

## Names that widen their step (2026-12-17)

Four more languages came on 2026-12-17 (spec `docs/superpowers/specs/2026-12-17-four-more-languages-design.md`, "Names that do
not fit"). Spanish, Italian and French name notes in fixed do, and "Sol⁴", "Do♯⁴" and "Fa♯⁴" are wider than a step's room at
the names' floor (`NAME_FLOOR`, 11 dp): in writing at scale 1 every Sol lost its figure. The user weighed three ways and picked
B, a step widens for its name, and then "go with b" for every language, after the Croatian before and after pictures (the
companion's `letters-too.html`, `letters_*_today.png` and `letters_*_b.png`): a key signature's sharp or flat was cut in English,
Croatian and German too wherever the staff is drawn under about 0.9 to 1.0 (a tune in D or A major on the duet page, writing
above e³, on its side), and B makes "cis" "cis³" there.

How: `StaffLine.of` writes each step's `nameRoom` as 0; `nameRooms` (`NameRooms.kt`) measures each sounding step's name at the
floor (once per name, in `rememberStaffRow`, where the language, the density and the text size are known) and gives a step what it
lacks, in staff units, so a staff drawn smaller asks for more of them. `StaffGeometry.headRoom` is a sign's room plus that, before
the first head; the pill is as much wider and everything after it moves right. A rest and a breath ask for nothing, and a line
where nothing asks is the one `StaffLine.of` gave. The piano's writing stage does the same in its own measure (9 dp floor,
`PianoWritingGeometry.of`): a piano step as wide as its names need, and a flute item short of room widens the piano step it
sounds in the most by its share, so the two parts stay together (the one it starts in until the final review of 2026-12-18, which
stretched a whole note sixteen times the lack of a quarter struck in its last sixteenth); a flute item narrower than a beat keeps its
room and leaves its name out, as English did before. Listen to me's heard bubble keeps its circle where the name fits at 9 dp and
widens into a pill where it does not, as Pick's beads do. The pill takes no room in the row (a mark comes during a run, and the notes
must not move for it), so two wrong notes heard on neighboring short steps touch at their rounded ends: by up to 2.7 dp in fixed do
on a phone 360 dp tall on its side, 1.3 in English, their names whole (the user's yes to keeping it, 2026-12-18;
`FluteSidewaysTest`'s `two_wrong_notes_side_by_side_keep_their_names_whole_in_every_language` holds it to 3). Tests: `StaffGeometryTest`, `PianoWritingGeometryTest`, and the screen tests that read every
name whole in the six languages (`NamesWhole.kt`).

## Sideways

Since 2026-11-05 (spec `docs/superpowers/specs/2026-11-05-landscape-design.md`, "Flute" and "Turning the
phone"; what every tab shares sideways, and why the tab has one call site in `MainScreen`, is in
`../DESIGN.md`). Since stage 5 of the redesign (2026-12-11; plan `2026-12-10-flute-tab-redesign.md`, "Stage 5 addendum",
rulings R1 to R5) the first screen is one `FirstScreen` that arranges its pieces for `LocalSideways` itself, at rest and
running, and writing is one `WritingScreen` that does the same (since the addendum's Task 16, the same day; `TuneAndKeys`
built the tune, the keys and the Play row as local lambdas before, and `FluteSideways.kt`, which holds the speed panel
alone now, said where they stood). The screen shown (`FluteUiState.view`, the view
model's since 2026-12-10), the slot drawer (`FluteUiState.drawer`, since 2026-12-10; `choosingBook` before) and the speed
panel's `TempoWheelState` live above the branch, so an open panel or drawer survives a turn.

- **The first screen on its side** (since stage 5, 2026-12-11; the five drawings of that day, the user's "go" on the fifth).
  The tab's margin is 8 dp all round (`SidewaysGeometry.MARGIN`). At the left, upright's row (`PageGeometry.ROW`, 67 dp:
  the knob and the tune's tab, or the words row while a tune runs or a refused file's words stand; since 2026-12-15, with
  a piano, where the flute has no names row, the words that say how to choose a part between the knob and the tab, where
  they fit: "The first screen", "The words that say how to choose") and under it the page,
  the card, down to the margin: 432 dp wide at 640 by 360, 592 at 800 by 360, 683 at 915 by 411 (`SidewaysGeometry.cardWidth`).
  At the right a column (`columnWidth`, 100 dp under 400 tall, else 116) from the card's top: at rest Play over Listen to
  me (the user, of the first drawing: "maybe you can use same approach as portrait has?"), 12 dp apart with their 8 dp
  shadows under them, each half of the card less those (124.5 dp at 360 tall, 150 at 411), in upright's colors, with 34
  dp corners as the other tabs' sideways buttons; their words one size, at most 26 sp, on up to two balanced lines and
  never under the words' floor (`rememberSharedWordSize`; the user: "this can be probably in two lines so ite has same
  font size?"), measured in the room the button really gives its word, its width and the word's paddings each rounded to
  whole pixels as the layout rounds them (measured in the unrounded width, "Poslušaj me" at one and a half times the text
  took a size its button then split). While the tune runs one Stop fills the column, the card's height less its shadow,
  so the thumb finds it where Listen to me was; the knob and the tab are gone, as upright. The page is drawn at
  `PageGeometry.scale(sidewaysInner(tab), …, sideways = true)`, at rest and in a run alike, so nothing resizes when a run
  starts: a tune to c³ with the flute alone 0.77 at 360 tall and 0.97 at 411, with a piano 0.49 and 0.72 (0.41 and 0.61 until
  the names row went from a duet, the same evening: below). The piano's lines
  are what they need at their least gap (`PianoGeometry.sidewaysHeight`, 112.5 to 150 dp, ruling R1: at Play's 150 a duet
  left the flute too small to read, the user's "why on first screen there is no room to show both notes lines?"). What they
  need is what the row draws, and the row's spacing goes by the page's scale, which goes by this height: so the height is
  asked with the scale and the row (since the review of 2026-12-22; `PageGeometry.sidewaysPiano`, the first screen's one
  call, which `PageGeometryTest` asks too, over random tunes). It is the height of what the row draws on the page the
  every-note height leaves, where the larger page that lower height leaves draws nothing more; else the every-note height,
  which holds any row. Until then it was counted on a row of a dp a tick: a high note under a sixteenth after another (a
  triplet, a file's thirty-second) was left out there by rule 1 and then drawn by a wider row, 16.5 dp out of its lines'
  room in its test; counting every note alone made the page smaller for a note no row drew, which the review's
  before and after pictures showed. On a small page the piano's clefs and time figures are drawn smaller too
  (`PianoGeometry.signGap`: the figures stand at the flute's place for them, `signatureX`, which shrinks with the page,
  while the lines' gap stops at 7.5, so clefs sized by the lines ran 5.6 dp under the figures at 0.38); and with a
  piano both parts start `PageGeometry.GUTTER` (40 dp) in, the corner pictures and the nap keys in that gutter (R2: at
  0.41 the clef's tip was about 27 dp down and the first step about 23 dp in, under a 32 dp picture). Below
  `SIDEWAYS_LEAST` (0.3) the left column scrolls, the page as tall as what it holds, and the right column stays (R3).
  Listen to me of a duet runs on a flute-only page, as upright (`showsPiano`). The words of a run and of a refused file
  stand in the row over the card, as upright ("One place for words"; in the column's top until then, `AdviceLine`, 19 sp
  on up to four lines), and no fingering shows. A tablet on its side is this layout zoomed (R5). Until then a run on its
  side was its own screen (`FluteRunningSideways`, `frame.html` option A): the card widened to the column, the staff at
  `runningStaffScale` (4/3 where the height allowed), the advice line at the column's top and Stop low in it, and in Play
  of a duet the two parts' picture keys (`InstrumentKey`) over Stop with no piano drawn.
- **No names row in a duet on its side** (2026-12-11, after stage 5; its review found the names cut: at 0.41 a pill is 15 dp
  tall and a name's room under 10 dp, so "C♯5" lost its figure). Four drawings: A no names row, B blank pills, C the names
  whole and the piano pushed out of view, D the staff smaller with the names at 0.8 (the user's own idea, drawn: the notes
  23 dp apart); the user took A ("ok go with A"), as the child watches the notes, and the names are the writing screen's and
  upright's. `PageGeometry.namesRow`: on its side with a piano the flute's part has no names row, at rest or in Play
  (`TuneStaff`'s `namesRow`), and its room, the pills and the 6 dp under them (`StaffGeometry.NAMES_ROW`, 42 dp at scale 1),
  goes to the music. The marks row stood where the names stood (`marksTop`; empty since the marks became Listen to me's
  alone later the same day, as Listen to me's page shows no piano) until that evening, when it went too (the next
  paragraph); the slurs' floor and the loud and soft letters keep the 14 dp under the staff they had; the arcs under the pills and the lit rectangle's foot go with the pills (since 2026-12-12 it ends 6 dp under the bottom line, or 16 under a lower head). One
  rule on every page: the build first kept the row where the page drew the names at 0.8 or more, and the review found that
  on a tablet (a page about 385 to 413 dp inside) it came and went with the tune, a staccato under the staff taking every
  name away; so a tablet loses the row too, and its music grows. The yellow ring round the lit head (the lit rectangle since 2026-12-12), the animal, the marks
  and the bubbles are as before (the pill's yellow outline went with the pill), the page the same at rest and in Play, and a
  screen reader still hears each step's name (its description). Upright, the flute alone on its side, Listen to me (a
  flute-only page) and writing keep their names. The drawings showed 0.50 and 0.75, leaving out the 14 dp over the names and
  keeping the 6 under them; the build keeps the 14 for what stands under the staff, 0.49 and 0.72 (0.55 and 0.82 since the
  marks row went, the next paragraph). The same review found the
  arcs under the pills drawn at rest under the blank names room (since the first screen's first stage, 2026-12-10): they go
  with the pills there too (`SlurLayer`'s `names`).
- **No marks row beside the piano** (2026-12-11, the evening; the user, shown the empty strip on a duet's page on its side:
  "give it to music"; upright offered in the same question, and the reply went on to Load without objecting). Since that
  day the marks stand on Listen to me's screen alone, and that screen never shows the piano (`showsPiano`), so a page with
  the piano had an empty row under the flute's names. `PageGeometry.marksRow(piano)`: a page with the piano has none,
  upright or on its side (`TuneStaff`'s `marksRow`, `LocalStaffMarksRow`: no step lays out a marks row), and the flute's
  part ends under what its names row draws, the muted arcs under joined steps and the lit rectangle's foot
  (`StaffGeometry.PILL_ARC_ROOM`, 11 dp under the pills: the arcs' 4 dp gap and 5 dp dip and half the waiting arc's stroke,
  rounded up), or on its side, with no names row, at the names' top (`NAMES_TOP`: the slurs' floor and the band's foot are
  over it). Upright that gives a duet 21 dp of its part at scale 1 (the 6 dp gap and the 26 dp row, less the arcs' 11), on
  its side 26 (the row): a plain duet is drawn at 0.90 on the least tab and 1.04 on an A55 (0.83 and 0.96 with the row), one
  up to c⁴ still at the floor of 0.8 on the least tab but scrolling 26 dp where it scrolled 43, and on its side 0.55 at 360
  dp tall and 0.82 on an A55 (0.49 and 0.72). Listen to me of a tune with a piano runs on a flute-only page and keeps its
  marks row, its ended screen too (`FluteDuetTest`). The flute alone and writing keep theirs.
- **The flute alone on its side keeps its names** (2026-12-11, the user's pick A). The same review's probe found the flute
  alone's names cut on a phone 360 dp tall: a tune reaching c⁴ (or c¹ with a staccato under it) is drawn at 0.62 at 640
  and 800 dp wide, and a pill's name room (14 px for 17.5 px of "C4") drops the octave figure, on the JVM and the
  emulator alike; an A55 (914 x 411) draws the same tune with every name whole. The user asked for the question drawn;
  from the app's own pictures of A (leave it), B (no names row only where they would be cut, the music a little bigger)
  and C (no names row on its side on every page, as a duet) they took A: B and C took the names out of Listen to me too,
  where a beginner reads them, and B made them come and go as the child writes (one high note taking every name away, the
  tablet's trouble above). Claude had first recommended a fix, then A once the A55 and Listen to me were checked.
- **Writing on its side** (since stage 5's Task 16, 2026-12-11; the user, of the second drawing: "on writing this section
  looks packed, should follow same approach as first screen"; drawing 4). `WritingScreen` arranges itself: upright's row
  (`PageGeometry.ROW`, 67 dp) over the whole width, the instrument tabs standing on the card at its start and ✓ OK at the
  row's end, over the keys; under it the card, from the margin to the keys' margin and down to the tab's margin, 277 dp
  tall at 360 (245 inside); beside it the keys' column (`SidewaysGeometry.keysWidth`: 372 dp, 304 under 630 dp of content
  with 4 dp gaps; a tablet's `TabletGeometry.sidewaysKeys`), as tall as the card, the keys by upright's rule on that height
  (`WritingKeysGeometry.of`: the pills 48, the tools 58, the letters the rest, 138 dp at 360 tall and 189 at 411; on a
  tablet never taller than twice their width, the tools their 72 where the cap leaves room). The tools stand in upright's
  three groups ("Octaves"). No Play row, no knob and no book: Play and Listen to me are the first screen's, as upright, and
  the knob and the tune's tab stand on its row. The staff is as large as the card's inside lets it, at most 1 (a tablet's
  cap, 0.91), in the card's middle (`StaffGeometry.fit`: a plain tune 0.95 at 360 tall, 1 at 411; c⁴ 0.77 and 0.93), and
  the piano's stage is centered in the same inside. The card is never under 250 dp (the piano's block with its row's air,
  `PianoWritingGeometry.LEAST_BOX`, 218, in the card's padding; the keys' least is 197), one least for both parts, so no
  key moves between 🪈 and 🎹: under 333 dp tall (the plan said 280, from the keys alone) the row, the card and the keys
  scroll together. Until then writing on its side was the old screen (`FluteWritingSideways`, mockup `fit-v2.html`): the
  rail, the staff's card with the knob and the book button in its corners and the 🪈 | 🎹 toggle at its top right, then the
  keys, every key `SidewaysGeometry.keyHeight` tall (85 at 360, 88 from 365) under 40 dp pills, with Play and Listen to me
  under them, scrolling under `WRITING_MIN_HEIGHT` (305 dp); and a refused file's line (`RefusalLine`) over Play.
- **Speed panel** (`FluteSpeedSideways`): the metronome's `MetronomeStageSideways` with OK in Play's place.
- **The slot drawer** (since 2026-12-10; the shelf before): one row of six tiles, `SONGBOOK.md`. On its side the first
  screen's tune tab opens it, as upright (since stage 5; writing's book button did until its Task 16). A file that comes,
  taken or refused, closes writing, so a refused file's words stand in the first screen's row over the card (writing's
  line over Play in the keys' column, `FluteWritingSideways`' `notice`, which a refusal reached only through a turn of
  the phone, went with Task 16).
- **The microphone card** is the shared one (`ui/tuner/CLAUDE.md`); Your turn adds "Not now" to its column.
- **Nothing stops when the phone turns.** Before this, a turn re-created the Activity and `FluteScreen`'s
  `LifecycleStartEffect` called `leaveTab()`: pressing Play and then setting the phone on the stand logged
  `flute.stop reason=leave`, which would lose the run of a child on a music stand. `MainActivity` now handles
  orientation and size changes itself, so a tune and Your turn (the microphone keeps listening, the marks stay) run on
  across a turn while the layout changes under them. The language change still
  re-creates the Activity, and Home still stops the flute.
- **A key held through a turn must stop its note.** When the layout changes (upright to sideways and
  back) the keys move, so the finger's gesture is canceled with a `CancellationException` and nothing else
  would end the note. `FluteKey` and `RestKey` therefore call the release in a `finally` (logged once as
  `flute.note`, at the turn, with the finger still down; nothing more when it lifts). A half turn between
  the two sideways directions keeps the keys composed, so by the code only a move off the key or the lift should end
  the note there. On the emulator the injected press stays on the same key (the two layouts are identical), so what a real
  finger does, after the glass has turned under it, has not been seen. No automated test can drive this exactly:
  the Compose test dispatcher handles a cancel at once, so the release runs by the ordinary road with or
  without the `finally`. `FluteSidewaysTest` cancels the gesture by a density change instead (that fails without
  the `finally`), and the real rotation with a finger down is checked by hand (`adb shell input swipe X Y X Y
  4000` in the background, then turn).
- **The staff keeps its place.** `staffPlace`, a `RowPlace` (`TuneStaff.kt`), is created in `FluteContent` above every
  screen (since 2026-12-10, the redesign's plan, call 14; until then in its writing and running branch) and passed to
  each `TuneStaff`, so a turn, the first screen and writing, Play and Stop keep the child's place. It holds the row's `LazyListState` and whether the place is the child's: a drag on the row or on the first
  screen's page (`RowPlace.drags`, the page's own scrollable), or a step chosen and let go (`LetGoPlace`, which lived in
  the staff until then), and since 2026-12-15 a part chosen or cleared on the first screen (`LetGoPlace.placed`). A staff that comes keeps the child's place until the tune changes or something is lit, so a
  child who scrolls back to bar 1 and taps the lines writes on bar 1. A run's place is kept the same way (since stage 3 of
  2026-12-10, `LetGoPlace`'s `ended`): when the animal stops being followed (Stop, Play's end, the ended screen) the staff
  stays where the run left it until the tune changes, so the ended run's screen shows the marks just earned where they
  were (since 2026-12-11 only there: Stop takes them) and the page never scrolls back to bar 1; it is no move of the child's (`moves`). What is kept is where the animal kept the row (`RunPlace`: the step at the
  row's start and how far into it, at rest's sizes and without the count-in's room), and the row is stood there with the
  room it has once the run is over, so the steps stay where they were and do not slide left by the stones' room. Only for
  the tune the run went over (`sameTune`: the same steps, or Play's line, which runs on with a rest to the piano's end): a
  file that comes in the frame the run ends shows its own tune from its start. A Stop on a stone of the count-in shows the
  page where Play began, the tune's start (the final review of stage 3: the run's place kept as the row's own index slid
  the steps left by the stones and hid the first notes after a Stop in the count-in); since 2026-12-16 a run on a stone keeps
  the mark the stones lead to (`RunPlace(leadMark, …)`), so with a chosen part a Stop there shows the part's first step,
  in Listen to me too ("The count-in's stones", "A part's count-in"). Otherwise each staff follows its own place: the
  first screen the tune's start, or a chosen part's first step since 2026-12-15, writing its end (where the next key writes). A staff that comes is put at its place at
  once (`scrollToItem`; scrolled, it swept the tune across on every screen change). A new book's
  tune is another tune, so each staff goes to its own place for it. The piano's writing row opens (`PianoWriting`'s `opening`,
  "Writing the piano") at its caret when writing opens, since 2026-12-15 as the flute's writing staff; after a switch to 🎹
  inside writing where the child left the flute's (the time of the flute row's first step in view, `PianoGeometry.timeOf`, held
  as a step let go, since the review of stage 1), once for each time the child put the flute's row (`RowPlace.moves`); back on
  🎹 with the flute unmoved, and after a turn, where it was. A drag lasted only while its staff stood until 2026-12-10:
  a turn then brought the staff back to its anchor (`FluteFirstScreenTest`, the two place tests).

## Tablets

The one tab that adjusts anything on top of a tablet's zoom (`ui/DESIGN.md`, "Tablets"; spec
`2026-11-06-tablet-design.md`), and only while `LocalTabZoom` is over 1. Upright, since stage 4 of the redesign
(2026-12-11; that spec's "Tablets": "a cap the builder sets so a key is not taller than about twice its width"), the letter
keys take what the writing screen leaves, as on a phone, but never more than twice their width
(`WritingKeysGeometry.TALLEST_SHARE`): both test tablets, a logical tab 560 wide, reach it, about 138 dp before the zoom
(197 on a 10-inch tablet, 158 on an 8-inch). The pills are 48, and the tools keep the 72 they had and a letter key's width
(the spec's "The tools: at least today's height"; the stage's review, after it was built with a phone's 58 and 50 wide, a
smaller target than before), taken from what the letters' cap leaves (`WritingKeysGeometry.TABLET_TOOL`): about 103 dp on a
10-inch tablet, the groups about 44 apart before the zoom. What is still left stands over and under the keys alike, about
35 dp before the zoom on the 10-inch tablet and 16 on the 8-inch. Until then both rows took half of what the height spared over the writing
screen's least (`WritingFitsHeight` from 2026-12-10; `FitsHeight` and the staff's 63 dp before; a third, with three rows,
until 2026-11-18), from 58 up to 72 (`TabletGeometry.uprightKeyHeight`), about 104 dp on a 10-inch tablet: the phone's 58
left a band of nothing either side of them (from 2026-11-16 to 17 the black keys' rows kept them 58 and scrolled).
Sideways, writing, the keys'
column is 336 rather than 372 and the writing staff at most 0.91 rather than 1 (`TabletGeometry.sidewaysKeys`,
`sidewaysStaffScale`, the cap `StaffGeometry.fit` keeps), so that about 13 quarter notes show with their bar lines, against about 10; the staff
is still 1.3 times a phone's at 10 inches and 1.02 at 8, and a barely zoomed window keeps a phone's real sizes. Since stage
5 the keys there take upright's rule on the card's height too, a letter key never taller than twice its width, the tools
their 72 where the cap leaves room (`sideways_a_letter_key_is_never_taller_than_twice_its_width`). A run is the first
screen's page at the page's size, upright since stage 3 of 2026-12-10 and on its side since stage 5 (`runningStaffScale`
before). A tune longer than that scrolls as it does on a phone. `FluteTabletTest` holds these.

## Sessions (debug builds only)

A debug build records every "Your turn" run on the phone: the audio, a per-frame table and the run's
log lines. How that works and how to pull, replay, sweep and pin a session is in the `sessions`
skill (`.claude/skills/sessions/SKILL.md`). The audio is a child's playing: it leaves the phone only
