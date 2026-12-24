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
  - "app/src/main/java/hr/bertlab/fluteassistant/ui/flute/Part*.kt"
---

# The flute: a part of the tune

Moved word for word from `ui/flute/CLAUDE.md` on 2026-12-24, so it loads only with the code it is about. `DESIGN.md`,
`SONGBOOK.md` and `../CLAUDE.md` here are the ones seen from `ui/flute/`; what to read there first is that
file's "Read first" table. A rule named in quotes and not found below is in `ui/flute/CLAUDE.md`
or in one of the other `flute-*.md` files here.

In this file: "A part of the tune": the band, the ✕, the handles, choosing, Play and Listen to me over it.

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
