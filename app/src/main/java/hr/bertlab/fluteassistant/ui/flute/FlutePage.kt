// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.foundation.Image
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.edit.Part
import hr.bertlab.fluteassistant.domain.flute.Often
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import hr.bertlab.fluteassistant.ui.common.StageCorner
import hr.bertlab.fluteassistant.ui.common.StagePadding
import hr.bertlab.fluteassistant.ui.common.TourTarget
import hr.bertlab.fluteassistant.ui.common.asTextSize
import hr.bertlab.fluteassistant.ui.common.labelRes
import hr.bertlab.fluteassistant.ui.common.noteInWords
import hr.bertlab.fluteassistant.ui.common.tourTarget
import hr.bertlab.fluteassistant.ui.theme.FluteTheme

/** The page on the first screen, the whole card, for the tests. */
internal const val FLUTE_PAGE_TAG = "flute_page"

/** The flute's part on the first screen's page, for the tests. */
internal const val FIRST_FLUTE_TAG = "flute_page_flute"

/** Between the lines as the tour lights them and the strip, in dp: the light's own air and a little more. */
private const val STRIP_CLEAR = 10f

/** The 🎹 ＋ strip at the foot of a flute-only page, for the tests. */
internal const val PIANO_STRIP_TAG = "flute_piano_strip"

/** The line between the flute's half and the piano's, for the tests. */
internal const val PAGE_DIVIDER_TAG = "flute_page_divider"

/** The divider starts this far right of the piano's corner picture (plan, call 4). */
private const val DIVIDER_AFTER_PICTURE = 8f

/** How far a nap key, [CORNER_KEY] wide, stands out round the flat picture's place on each side. */
private val KeyOut = ((CORNER_KEY - PageGeometry.CORNER_PICTURE) / 2).dp

/**
 * How far over the band's middle the piano's nap key has its middle: its 4 dp shadow and the corner's air stay clear of the
 * piano's clef under it (the band's half and the clef's reach over the lines leave the key's lower half 19 dp at 618 dp),
 * the crowded piano's too, whose clef stands highest (lines at `LEAST_GAP`, nothing over the upper staff: 4 left it 0.4 dp
 * short of its air on an A55, the final review of stage 3). Its top reaches into the flute's half there, left of the flute's
 * first step, where nothing is drawn.
 */
private const val PIANO_KEY_LIFT = 5f

/**
 * The page on the first screen (since 2026-12-10, spec `2026-12-10-flute-tab-redesign-design.md`, "The page"): the whole
 * card's inside, its [StagePadding] its own, and in it the tune at [scale] ([PageGeometry.scale]).
 *
 * With a piano each part takes its half ([PageGeometry.split]), centered in it: the flute's staff with its corner picture
 * over the clef, the band with the piano's corner picture at its left end and a thin divider, then the piano's lines, which
 * follow the flute's row ([staffPlace]). The page draws [page] ([FluteUiState.pageScore]; [needed] and [under] are its
 * room over and under the flute's lines, the caller's own where it has worked them out): at rest too, since 2026-12-16,
 * the line Play plays, the flute's with a rest to the piano's end where the piano goes on past it, so a tune of only a piano
 * shows its notes over the flute's rest, as in Play. With the flute alone the flute stands as near the page's middle as the
 * strip at its foot allows (the dashed 🎹 ＋, or the folded piano, [PianoFoldStrip]; [PageGeometry.fluteTop], since
 * 2026-12-11, the user's "distribute empty space"; at the top before), where it stands in a run. No names are drawn at rest;
 * their room stays, so the page does not change when Play brings them. An empty slot shows the empty staff with "✏️ Tap the
 * lines to write a tune". The page holds none of the run's words (since 2026-12-11): the run's and a refused file's stand
 * over it, in the speed row's place (`FirstScreen`'s `WordsRow`). At rest, upright with the flute alone, the page's top row
 * holds the words that say what a tap and a hold do ([PartWords]; since 2026-12-17, [wordsRow]; in the names room from
 * 2026-12-15), and the page draws a chosen part's band, ✕ and handles ([PartBandLayer]).
 *
 * A tap on the flute's lines opens writing with the flute ([FluteActions.onWriteOpen]): the band from just over the top line,
 * or a higher head, to just under the bottom line, or a lower head, the staff's whole width ([TuneStaff]'s `onLinesTap`); a
 * tap on the open piano's lines, or on the dashed 🎹 ＋ strip of a tune with no piano note, with the piano (both "Write the
 * piano" to a screen reader); a tap on the folded piano's strip opens the piano instead ([PianoFoldStrip]). Nothing else on the
 * page opens writing (since 2026-12-17, the user: "edit should be trigger just when user taps notes lines notihing else, now
 * it trigger edit even when user tap around notes lines"; until then the page's own tap opened it from anywhere on it): the
 * air round the lines, the words row, the names' room, the padding, the divider, the corner pictures and, on its side, the
 * piano's half's gutter. A swipe anywhere on the page scrolls the tune, both parts together, and opens nothing.
 *
 * While the tune runs (since stage 3, the spec's "Play (upright)" and "Listen to me (upright)") it is the same page in
 * motion, at the same [scale], each part where it stood: the names come into their room, the [animal] walks the flute's
 * staff and the lit steps stand on their yellow rectangle (the piano's too, since 2026-12-15), and nothing opens writing (a swipe
 * still scrolls). In Play the corner pictures are the nap
 * keys ([PartCorner]'s key, [CORNER_KEY] round the picture's middle). Listen to me has no piano and shows no fingering
 * (since 2026-12-11, the user: the run does not wait, and a child has no time to read it): a tune with a piano runs on a
 * flute-only tune's page, the part at its size and place ([FluteUiState.pageHasPiano]; the user: "listen to me does not have
 * piano, only flute is on that view"; that morning the flute kept its duet place over an empty half).
 *
 * The piano's lines are [pianoHeight] tall: Play's card upright, on a phone on its side what they need
 * ([PianoGeometry.sidewaysHeight], stage 5's ruling R1). With a piano both parts start [gutter] in (on its side
 * [PageGeometry.GUTTER], ruling R2: at the sideways scale the corner pictures and the nap keys would lie over the clefs and
 * the first step), the pictures and keys in that gutter; upright none, and the pictures stand over the clefs.
 *
 * A chosen part (since 2026-12-15, spec `2026-12-15-flute-play-a-part-design.md`) stands on its band ([PartBandLayer]), the page's
 * first child, under both parts, at rest, in Play and, since 2026-12-16 (the spec's stage 2), in Listen to me, whose page is
 * the flute's alone, so its band is too; its ✕ ([PartClose]) and its two handles ([PartHandle]) over the page at rest; the
 * page stands at its first step. With notes and no part the words that say what a tap and a hold do stand in the page's top
 * row upright with the flute alone ([wordsRow], since 2026-12-17), and on its side in the speed row; beside an open piano
 * upright there are none (the user's pick B). At rest a long press on a step, or on the piano's
 * lines, chooses one and a drag after it or on a handle moves its far end: the page's own watcher of fingers, first in its
 * chain, before the swipe and the taps ([choosingParts]); a screen reader chooses on the steps. Each choosing, and the ✕,
 * keeps the row where the child has it.
 *
 * [namesRow] false ([PageGeometry.namesRow]: on its side with a piano, since 2026-12-11, the user's pick A) the
 * flute's part has no names row, at rest or in Play: its room goes to the music, both parts in view, and the page is the
 * same at rest and in Play. [marksRow] false ([PageGeometry.marksRow]: beside the piano, upright or on its side, since the
 * same evening, the user: "give it to music") it has no marks row either: the marks stand on Listen to me's page alone.
 */
@Composable
internal fun FlutePage(
    state: FluteUiState,
    scale: Float,
    staffPlace: RowPlace,
    actions: FluteActions,
    wordsRow: Boolean,
    modifier: Modifier = Modifier,
    animal: StaffAnimal? = null,
    pianoHeight: Float = PianoGeometry.CARD,
    gutter: Dp = 0.dp,
    namesRow: Boolean = true,
    marksRow: Boolean = true,
    page: Score = rememberPageScore(state),
    needed: Float = remember(page) { StaffGeometry.roomOver(page) },
    under: Float = remember(page) { MarkGeometry.under(page.line.items) },
) {
    // The parts' start: the gutter is the corner pictures' with a piano alone. Whenever the tune has one (since 2026-12-17, the
    // spec's call 12): folded, open and in Listen to me alike, so nothing moves when the piano opens or a run starts.
    val partStart = if (state.hasPiano) gutter else 0.dp
    val running = state.isRunning
    // Play's parts: the piano's half and the nap keys. Listen to me has no piano: its page is a flute-only tune's
    // ([FluteUiState.pageHasPiano]: no strip either).
    val playing = state.isPlaying
    // The chosen part's band, at rest, in Play and in Listen to me (since 2026-12-16, the spec's stage 2). It stands on the
    // flute's row, which starts after its clip, where the piano's notes start too.
    // The row as the staff lays it out, worked out once a page: the staff draws it, and the band and the page's gesture stand
    // on the same marks and pixels.
    val row = rememberStaffRow(page, scale, namesRow)
    // Where the row's notes start in the flute's staff, after the clef and the time figures, in dp.
    val clip = StaffGeometry.notesClip(page.key) * scale
    val partPlace = rememberPartPlace(
        part = state.chosenPart,
        marks = row.marks,
        starts = row.starts,
        scale = scale,
        listState = staffPlace.list,
        rowLeft = partStart + clip.dp,
    )
    val fluteHeight = tuneStaffHeight(scale, needed, under, namesRow, marksRow).value
    // Play and Listen to me with a part count in before the part's first step, over the steps before it (since 2026-12-16, the
    // spec's call 5 and its stage 2): the step the stones lead to; 0 at rest and with no part, the tune's start. Listen to me's
    // ended screen keeps it, so nothing moves when its run ends.
    val leadStep = state.chosenPart?.first?.takeIf { running } ?: 0
    val onWrite by rememberUpdatedState(actions.onWriteOpen)
    // Choosing a part (since 2026-12-15), at rest: the page's long press and the handles ([choosingParts]), and a step's words
    // to a screen reader. Each choosing, and the ✕, first marks the row the child's place, so the page does not scroll to
    // the part's new first step.
    // The child's own line: the child's place is kept on it, and a part chosen within it, never on the page's rest to the
    // piano's end (since 2026-12-16, [FluteUiState.pageScore]).
    val line = state.score.line.items
    // A tune with no note has no part to choose ([FluteUiState.hasNote]): its steps offer none, and the page has no part
    // gesture there.
    val hasNote = state.hasNote
    val touch = remember { PartTouch() }
    val choosing = if (running) {
        null
    } else {
        Choosing(
            line = line,
            hasNote = hasNote,
            marks = row.marks,
            starts = row.starts,
            scale = scale,
            clip = clip,
            part = state.chosenPart,
            place = staffPlace,
            actions = actions,
            haptics = LocalHapticFeedback.current,
        )
    }
    val nowChoosing by rememberUpdatedState(choosing)
    // One pair of functions for the page's life: every step's screen reader actions hold them, and a new one at each
    // recomposition would hand every step changed actions.
    val nowTune by rememberUpdatedState(line)
    val nowActions by rememberUpdatedState(actions)
    val chooseFrom = remember(staffPlace) { { index: Int -> staffPlace.letGo.placed(nowTune); nowActions.onPartFrom(index) } }
    val chooseTo = remember(staffPlace) { { index: Int -> staffPlace.letGo.placed(nowTune); nowActions.onPartTo(index) } }
    val partFrom = chooseFrom.takeUnless { running || !hasNote }
    val partTo = chooseTo.takeUnless { running || !hasNote || state.chosenPart == null }
    val clearPart = remember(staffPlace) { { staffPlace.letGo.placed(nowTune); nowActions.onPartClear() } }
    val writeFlute = { onWrite(Part.FLUTE) }
    val writePiano = { onWrite(Part.PIANO) }
    val flute: @Composable (Modifier) -> Unit = { fluteModifier ->
        Box(fluteModifier.fillMaxWidth()) {
            TuneStaff(
                score = page,
                row = row,
                litIndex = if (running) state.litIndex else null,
                heldIndex = null,
                marks = state.marks,
                heardInstead = state.heardInstead,
                animal = animal,
                listening = state.listening,
                scale = scale,
                place = staffPlace,
                fromStart = true,
                room = needed,
                onStepTap = if (running) null else { _ -> writeFlute() },
                leadIn = state.stones,
                // Play and Listen to me with a part count in before its first step (since 2026-12-16), the steps before it
                // veiled.
                leadStep = leadStep,
                pageInset = partStart,
                // The row starts where a running staff's does, at rest too (since stage 3): the piano's notes start after
                // the same clip, and nothing moves when a run starts.
                writing = false,
                under = under,
                names = running,
                namesRow = namesRow,
                marksRow = marksRow,
                hint = R.string.flute_first_hint,
                onHintTap = writeFlute.takeUnless { running },
                // Only the lines open writing (since 2026-12-17): the steps' taps are then a screen reader's alone.
                onLinesTap = writeFlute.takeUnless { running },
                // The page stands where Play begins: the part's first step, with a part (since 2026-12-15).
                startStep = state.chosenPart?.first ?: 0,
                part = state.chosenPart,
                onPartFrom = partFrom,
                onPartTo = partTo,
                placeLine = line,
                modifier = Modifier.padding(start = partStart).testTag(FIRST_FLUTE_TAG).onPlaced { touch.flute = it },
            )
            // The row of stars and arrows, for the robot's help (since 2026-12-23): Listen to me's page is always the flute's alone.
            if (state.isListening) {
                Spacer(
                    Modifier
                        .padding(top = ((StaffGeometry.marksTop(namesRow) + needed + under) * scale).dp)
                        .fillMaxWidth()
                        .height((StaffGeometry.MARKS_HEIGHT * scale).dp)
                        .tourTarget(TourTarget.MARKS_ROW),
                )
            }
            // Play of a tune with a piano: the flute's nap key, the piano folded too (since 2026-12-17, the spec's call 5).
            // At rest the flat 🪈 stands beside an open piano only: a folded page is the flute's alone.
            if (playing && state.pageHasPiano) {
                PartCorner(
                    Part.FLUTE,
                    Modifier.align(Alignment.TopStart).offset(x = -KeyOut, y = -KeyOut),
                    awake = !state.fluteAsleep,
                    onNap = actions.onNap,
                )
            } else if (state.showsPiano) {
                PartCorner(Part.FLUTE, Modifier.align(Alignment.TopStart))
            }
            // The flute's 🗑️ (since 2026-12-17, the spec's F1): under the clef, its middle on the names row's, empty at rest,
            // its touch box clear of the first step's ([PageGeometry.binMiddle]); down, on the names row's middle, inside the
            // part and clear of the clef's foot ([PageGeometry.binDown]). Not where the flute has no names row, nor where the
            // room before the first step or under the clef cannot hold it.
            val least = (ClearAllFace / 2 - (StagePadding - OutlineWidth)).value + PageGeometry.BIN_AIR
            val middle = PageGeometry.binMiddle(partStart.value, clip, least).takeIf { state.showsClearAll && namesRow }
            val down = PageGeometry.binDown(scale, needed, under, fluteHeight)
            if (middle != null && down != null) {
                val half = PageGeometry.TOUCH / 2
                ClearKey(
                    ClearWhat.ALL,
                    actions.onClearAsk,
                    Modifier
                        .offset(x = (middle - half).dp, y = (down - half).dp)
                        .onPlaced { touch.bin = it },
                )
            }
        }
    }
    val direction = LocalLayoutDirection.current
    val runs by rememberUpdatedState(running)
    val swipe = remember(staffPlace) { PageSwipe(staffPlace.list) { runs } }
    BoxWithConstraints(
        modifier = modifier
            .testTag(FLUTE_PAGE_TAG)
            // First, so it sees every finger before the children and the swipe do: a long press or a handle's drag chooses a
            // part, and from then on no one else sees that finger ([choosingParts]).
            .choosingParts(touch) { nowChoosing }
            .onPlaced { touch.page = it }
            // A swipe anywhere on the page scrolls the tune: the flute's row takes the ones on it first. Through a hold of
            // its own on the row ([PageSwipe]), so in Play the nap keys on the page take their taps while the row slides.
            .scrollable(
                swipe, Orientation.Horizontal,
                reverseDirection = ScrollableDefaults.reverseDirection(direction, Orientation.Horizontal, false),
                interactionSource = staffPlace.drags,
            )
            .padding(StagePadding),
    ) {
        // The card's visible shape round the page: the outline's inner edge, its corners the card's less the outline. The last
        // handle hangs left of its end where hanging right it would leave it (since 2026-12-16, [PartHandle]).
        val card = CardShape(
            right = PartGeometry.shows(maxWidth.value, padding = StagePadding.value, outline = OutlineWidth.value).dp,
            bottom = PartGeometry.shows(maxHeight.value, padding = StagePadding.value, outline = OutlineWidth.value).dp,
            corner = StageCorner - OutlineWidth,
        )
        if (state.showsPiano) {
            val split = PageGeometry.split(maxHeight.value, scale, needed, under, pianoHeight, namesRow)
            // The flute's part stands in the middle of its half.
            val fluteTop = (split.flute - fluteHeight) / 2
            // The band first, under both halves: from the flute's top through the divider to a handle's height and
            // [PartGeometry.SLACK] over the card's outline, so the handles hanging under it stand whole in the card (since
            // 2026-12-16; the half's foot before, where the card cut them in half). The page's inside alone sets it, so the band
            // stands still when Play starts.
            val bandBottom = PartGeometry.duetFoot(maxHeight.value, padding = StagePadding.value, outline = OutlineWidth.value)
            partPlace?.let { PartBandLayer(it, top = fluteTop.dp, bottom = bandBottom.dp) }
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxWidth().height(split.flute.dp).tourTarget(TourTarget.LINES), contentAlignment = Alignment.Center) {
                    flute(Modifier)
                }
                DividerBand()
                PianoHalf(
                    state, page, row, scale, staffPlace, running, writePiano, pianoHeight, partStart, clip, leadStep,
                    Modifier.height(split.piano.dp).onPlaced { touch.piano = it },
                )
            }
            // The piano's corner, at the band's left end and drawn after the piano's half, so a tap on its key's lower
            // edge is the key's: the flat picture from the band's top, under the flute's part, or in Play its key,
            // [PIANO_KEY_LIFT] over the band's middle.
            if (playing) {
                val middle = split.flute + PageGeometry.BAND / 2 - PIANO_KEY_LIFT
                PartCorner(
                    Part.PIANO,
                    Modifier.offset(x = -KeyOut, y = (middle - CORNER_KEY / 2).dp),
                    awake = !state.pianoAsleep,
                    onNap = actions.onNap,
                )
            } else {
                PartCorner(Part.PIANO, Modifier.offset(y = split.flute.dp))
            }
            if (!running) {
                // ▴ at the band's right end, its middle on the divider (since 2026-12-17): it folds the piano again. Drawn
                // after the piano's half, as its corner is, so the lower edge of its touch box is its own; the page's
                // watcher of fingers leaves its whole box alone ([PartTouch.fold]), so a hold there is its tap at the lift,
                // never a part chosen.
                FoldKey(
                    onFold = actions.onPianoFold,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = FoldKeyOut, y = (split.flute + PageGeometry.BAND / 2).dp - FoldKeyTouch / 2)
                        .onPlaced { touch.fold = it },
                )
                // The piano's 🗑️ (since 2026-12-17, the spec's P2): on the divider before ▴, their touch boxes side by side,
                // drawn after the piano's half as ▴ is, and left alone by the watcher of fingers as ▴ is ([PartTouch.pianoBin]).
                if (state.showsClearPiano) {
                    ClearKey(
                        ClearWhat.PIANO,
                        actions.onClearAsk,
                        Modifier
                            .align(Alignment.TopEnd)
                            .offset(
                                x = FoldKeyOut - FoldKeyTouch,
                                y = (split.flute + PageGeometry.BAND / 2 - PageGeometry.TOUCH / 2).dp,
                            )
                            .onPlaced { touch.pianoBin = it },
                    )
                }
                partPlace?.let {
                    PartKeys(it, touch, top = fluteTop.dp, foot = bandBottom.dp, floor = card.bottom, viewRight = maxWidth, card = card, onClear = clearPart)
                }
            }
        } else {
            // As near the middle as the strip under it allows, at rest and in a run alike (the user, 2026-12-11).
            val fluteTop = PageGeometry.fluteTop(maxHeight.value, scale, needed, under, wordsRow)
            // The band first, under the flute: from its top to just under its names, the lit rectangle's foot (a flute-only
            // page always has its names row), but never lower than a handle over the strip's top (the 🎹 ＋ or the folded
            // piano), so the handles hang whole above the strip (since 2026-12-16, [PartGeometry.soloFoot]): on a short page
            // it ends a few dp over the names' foot. The strip's place sets it at rest and in Play alike, so the band stands
            // still when Play starts.
            val stripTop = maxHeight.value - PageGeometry.PIANO_STRIP
            val namesFoot = fluteTop + minOf(fluteHeight, (needed + StaffGeometry.litBottom(null, under, namesRow = true)) * scale)
            val bandBottom = PartGeometry.soloFoot(namesFoot, stripTop)
            partPlace?.let { PartBandLayer(it, top = fluteTop.dp, bottom = bandBottom.dp) }
            // What the tour lights (since 2026-12-23): the staff with the room a part's band takes, clear of the strip under it.
            Spacer(Modifier.padding(top = fluteTop.dp).fillMaxWidth().height((stripTop - fluteTop - STRIP_CLEAR).dp).tourTarget(TourTarget.LINES))
            // The page's top row (since 2026-12-17, [PageGeometry.wordsRow]): the words that say what a tap and a hold do, at
            // rest with a note and no part; blank otherwise, so nothing moves when they come or go.
            if (wordsRow && state.showsPartWords) {
                PartWords(R.string.flute_part_hint, Modifier.align(Alignment.TopCenter).fillMaxWidth().height(PageGeometry.WORDS_ROW.dp))
            }
            flute(Modifier.padding(top = fluteTop.dp))
            // At the foot, the strip: the piano folded (since 2026-12-17), at rest and in Play, or with no piano the dashed
            // 🎹 ＋ at rest. Either keeps its own tap under a hold ([PartTouch.ownTap]).
            if (state.pianoFolded) {
                PianoFoldStrip(
                    running, state.pianoAsleep, page, row, scale, staffPlace.list,
                    onOpen = actions.onPianoOpen,
                    onNap = actions.onNap,
                    modifier = Modifier.align(Alignment.BottomCenter).onPlaced { touch.strip = it },
                )
            }
            if (!running) {
                if (!state.pianoFolded) {
                    PianoStrip(onClick = writePiano, modifier = Modifier.align(Alignment.BottomCenter).onPlaced { touch.strip = it })
                }
                partPlace?.let {
                    PartKeys(it, touch, top = fluteTop.dp, foot = bandBottom.dp, floor = stripTop.dp, viewRight = maxWidth, card = card, onClear = clearPart)
                }
            }
        }
    }
}

/**
 * The chosen part's keys over the page at rest: its two handles under the band's [foot] ([PartHandle]), their touch targets
 * ending at [floor] and the last one turning where the [card] would cut it, and its ✕ on the band's [top] edge ([PartClose]),
 * each found by the page's gesture where it is placed ([touch]).
 */
@Composable
private fun PartKeys(
    place: PartPlace,
    touch: PartTouch,
    top: Dp,
    foot: Dp,
    floor: Dp,
    viewRight: Dp,
    card: CardShape,
    onClear: () -> Unit,
) {
    PartHandle(place, first = true, foot, floor, viewRight, card, Modifier.onPlaced { touch.first = it })
    PartHandle(place, first = false, foot, floor, viewRight, card, Modifier.onPlaced { touch.last = it })
    PartClose(place, top = top, viewRight = viewRight, onClear = onClear, modifier = Modifier.onPlaced { touch.close = it })
}

/**
 * The page's own hold on the flute's [row], for its swipe (since 2026-12-12): every scroll it asks for goes to the row, at the
 * asked priority, so a swipe on the page still takes the row from the animal's slide once it moves; but while the tune
 * [runs] it says the row is scrolling only while its own drag or fling moves it. Handed the row itself, the swipe stopped
 * the row at a finger's down whenever the row moved, the slide of every click in Play included (Compose takes that down
 * before a child sees it, to stop a fling), so a nap key on the page lost every tap made in a slide (the user: "button is
 * often unresponsive during the play"), and the tap was taken as a drag. At rest it says what the row says, so a finger on
 * the page stops a fling of the row, and that tap opens no writing, as before.
 */
@Stable
private class PageSwipe(private val row: ScrollableState, private val runs: () -> Boolean) : ScrollableState by row {
    private var moving by mutableIntStateOf(0)

    override val isScrollInProgress: Boolean get() = moving > 0 || (!runs() && row.isScrollInProgress)

    override suspend fun scroll(scrollPriority: MutatePriority, block: suspend ScrollScope.() -> Unit) {
        moving++
        try {
            row.scroll(scrollPriority, block)
        } finally {
            moving--
        }
    }
}

/** The ended run on the beat's one line: what went wrong [often], and what to try (2026-11-27). */
@Composable
private fun oftenWords(often: Often): String = stringResource(
    when (often) {
        Often.LATE -> R.string.flute_often_late
        Often.EARLY -> R.string.flute_often_early
        Often.MISSED -> R.string.flute_often_missed
    },
)

/**
 * The one line while the tune runs: "Get ready: B4" through the count-in of a "Your turn" and, since 2026-11-28, of Play (the
 * note carries its raised octave, as its pill does), then the advice; once the run ended with something often wrong, that
 * one line until Stop. Upright the first screen's words row shows it over the page (`FirstScreen`'s `WordsRow`, since
 * 2026-12-11; under the flute's names and, the ended run's, under the tab before), on its side too since stage 5.
 */
@Composable
internal fun runningLine(state: FluteUiState): AnnotatedString =
    state.promptPitch?.let { noteInWords(R.string.flute_ready_prompt, it) }
        ?: state.often?.let { AnnotatedString(oftenWords(it)) }
        ?: AnnotatedString(state.advice.labelRes()?.let { stringResource(it) }.orEmpty())

/** [FluteUiState.pageScore], worked out once a score: the page's, and its sizes' on the first screen. */
@Composable
internal fun rememberPageScore(state: FluteUiState): Score = remember(state.score, state.playScore, state.pageHasPiano) { state.pageScore() }

/**
 * The piano's half of a page with a piano: its two lines, [height] tall in its middle and [start] in, following the flute's
 * row ([staffPlace]) and laid along the page's own [row] (the review's second round), [page]'s piano ([FluteUiState.pageScore]).
 * At rest a tap on its lines opens writing with the piano ([writePiano]), and on its side the half's gutter left of them
 * nothing (since 2026-12-17; the whole half's tap until then; upright the lines fill the half), "Write the piano" to a screen
 * reader as the strip says (the review of stage 1); while the tune [running] it opens nothing, says nothing, and Play lights its step. Through the count-in of Play with a part whose first step
 * is [leadStep] (since 2026-12-16), its lines before that step are veiled as the flute's are ([PartVeil]), over the same x
 * (the row's notes start [clip] dp into the staff, the page's own).
 */
@Composable
private fun PianoHalf(
    state: FluteUiState,
    page: Score,
    row: StaffRow,
    scale: Float,
    staffPlace: RowPlace,
    running: Boolean,
    writePiano: () -> Unit,
    height: Float,
    start: Dp,
    clip: Float,
    leadStep: Int,
    modifier: Modifier = Modifier,
) {
    val pianoLabel = stringResource(R.string.flute_write_piano)
    val tap by rememberUpdatedState(writePiano)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (running) {
                    Modifier
                } else {
                    Modifier
                        .semantics {
                            contentDescription = pianoLabel
                            role = Role.Button
                            onClick { tap(); true }
                        }
                },
            ),
    ) {
        PianoStaff(
            score = page,
            row = row,
            lit = state.pianoStep?.takeIf { running }?.takeUnless { state.pianoAsleep }?.let { state.score.piano.steps.getOrNull(it) },
            awake = !(running && state.pianoAsleep),
            scale = scale,
            listState = staffPlace.list,
            height = height,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = start)
                .height(height.dp)
                // Its lines alone take a finger's tap (since 2026-12-17): on its side the half's gutter opens nothing.
                .then(if (running) Modifier else Modifier.pointerInput(Unit) { detectTapGestures(onTap = { tap() }) }),
        )
        // The flute's veil's twin, over the piano's lines from their clip to the part's first step (the flute's staff veils its own).
        val veiled = StaffGeometry.leadMark(row.marks, state.stones, leadStep)
        if (veiled > 0 && state.animalStone != null) {
            PartVeil(
                origin = row.starts[veiled],
                starts = row.starts,
                listState = staffPlace.list,
                scale = scale,
                modifier = Modifier.fillMaxWidth().padding(start = start).height(height.dp),
                insets = listOf(start),
                rowLeft = clip.dp,
            )
        }
    }
}

/**
 * The band between the flute's half and the piano's, [PageGeometry.BAND] tall, its left end the piano's corner (drawn over
 * it by the page): a thin line in the card's border color from [DIVIDER_AFTER_PICTURE] right of the corner picture to the
 * page's edge. It holds no words since 2026-12-11 (Play's line stood there from stage 3, and a refused file's that morning,
 * where the user found "Get ready" read as the piano's).
 */
@Composable
private fun DividerBand() {
    val colors = FluteTheme.colors
    val start = (PageGeometry.CORNER_PICTURE + DIVIDER_AFTER_PICTURE).dp
    Box(Modifier.fillMaxWidth().height(PageGeometry.BAND.dp)) {
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .padding(start = start)
                .fillMaxWidth()
                .height(1.dp)
                .background(colors.border)
                .testTag(PAGE_DIVIDER_TAG),
        )
    }
}

/**
 * The slim dashed strip at the foot of a flute-only page, where a piano would go (since 2026-12-10, Claude's addition in
 * the spec): 🎹 ＋, and to a screen reader "Write the piano", a button. A tap opens writing with the piano. Dashed like the
 * empty staff's hint: a place on the page, not one of the app's raised buttons.
 */
@Composable
private fun PianoStrip(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = FluteTheme.colors
    val label = stringResource(R.string.flute_write_piano)
    val tap by rememberUpdatedState(onClick)
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .height(PageGeometry.PIANO_STRIP.dp)
            .testTag(PIANO_STRIP_TAG)
            .clearAndSetSemantics {
                contentDescription = label
                role = Role.Button
                onClick { tap(); true }
            }
            .pointerInput(Unit) { detectTapGestures(onTap = { tap() }) }
            .drawBehind { drawPlaceOutline(colors.border, StripRadius.toPx()) },
    ) {
        Image(
            painter = painterResource(R.drawable.ic_part_piano),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(PageGeometry.CORNER_PICTURE.dp),
        )
        // In the text's color (since stage 5, the user: ""+" is still black on dark theme"), in dp as the picture is.
        val plus = StripPlusSize.asTextSize()
        Text(PLUS, color = colors.text, fontSize = plus, lineHeight = plus * 1.2f, maxLines = 1, modifier = Modifier.clearAndSetSemantics { })
    }
}

private const val PLUS = "＋" // fullwidth plus: a piano can be added here

internal val StripRadius = 16.dp
internal val StripStroke = 3.dp

/**
 * The outline of a place on the page that waits for a tap, [StripStroke] wide in [color] with its corners rounded by [radius]:
 * [dashed] where nothing is there yet (the empty staff's hint, the 🎹 ＋ strip), whole where something is folded away (the
 * folded piano's strip).
 */
internal fun DrawScope.drawPlaceOutline(color: Color, radius: Float, dashed: Boolean = true) {
    val dashes = if (dashed) PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx())) else null
    drawRoundRect(color, cornerRadius = CornerRadius(radius), style = Stroke(StripStroke.toPx(), pathEffect = dashes))
}
private val StripPlusSize = 22.dp
