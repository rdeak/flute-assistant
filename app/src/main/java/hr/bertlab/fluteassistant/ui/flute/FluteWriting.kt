// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.edit.Part
import hr.bertlab.fluteassistant.domain.engrave.StaffLine
import hr.bertlab.fluteassistant.ui.common.AppIcons
import hr.bertlab.fluteassistant.ui.common.ChunkyButton
import hr.bertlab.fluteassistant.ui.common.KeyGap
import hr.bertlab.fluteassistant.ui.common.LocalSideways
import hr.bertlab.fluteassistant.ui.common.LocalTabZoom
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import hr.bertlab.fluteassistant.ui.common.SidewaysGeometry
import hr.bertlab.fluteassistant.ui.common.Stage
import hr.bertlab.fluteassistant.ui.common.StageCorner
import hr.bertlab.fluteassistant.ui.common.StagePadding
import hr.bertlab.fluteassistant.ui.common.TabGap
import hr.bertlab.fluteassistant.ui.common.TabPadding
import hr.bertlab.fluteassistant.ui.common.TabletGeometry
import hr.bertlab.fluteassistant.ui.common.TourTarget
import hr.bertlab.fluteassistant.ui.common.WordFloor
import hr.bertlab.fluteassistant.ui.common.asTextSize
import hr.bertlab.fluteassistant.ui.common.shrinkTo
import hr.bertlab.fluteassistant.ui.common.tourTarget
import hr.bertlab.fluteassistant.ui.theme.ActionGo
import hr.bertlab.fluteassistant.ui.theme.OnAction

/** The writing screen, for the tests. */
internal const val WRITING_SCREEN_TAG = "flute_writing_screen"

/** ✓ OK, for the tests. */
internal const val OK_PILL_TAG = "flute_write_ok"

/** The top row: the instrument tabs on the card at its start, ✓ OK at its end; the first screen's row (since stage 5). */
private val WritingTopRow = PageGeometry.ROW.dp

/** The box the staff, or the piano's stage, is written in: the released 257 at every height (plan, call 6). */
private val WritingBox = TuneStaffHeight

/**
 * ✓ OK's pill: a finger's height, its shadow under it, its word [OkWord] at every text size (since stage 5, the user at its
 * fourth drawing: "uredu here looks very big"), shrinking to [WordFloor] only where the row is too narrow for it.
 */
private val OkHeight = 48.dp
private val OkDepth = 4.dp
private val OkIconSize = 24.dp
private val OkWord = 20.dp
private val OkSide = 20.dp

/** Least room between the instrument tabs and ✓ OK. */
private val TopRowAir = 12.dp

/**
 * The writing screen (since 2026-12-10, spec `2026-12-10-flute-tab-redesign-design.md`, "The writing screen (upright)"; plan,
 * Task 4; on its side since stage 5, 2026-12-11, Task 16), opened by a tap on the first screen's lines. Upright, top to
 * bottom: the top row, the first screen's ([PageGeometry.ROW], since stage 5), with the instrument tabs ([InstrumentTabs])
 * standing on the card at its start and ✓ OK at its end ([OkPill], [FluteActions.onWriteDone] with [WriteDone.OK]), so the
 * card stands where the first screen's page does; the box, [WritingBox] tall at every height, with the writing staff or,
 * under 🎹, the piano's writing stage, and the stage's tap as before; the keys, which take what is left (since stage 4,
 * 2026-12-11, [WritingKeysGeometry]: the pills 48, the tools 58 and the letters the rest, 89 dp on the least tab and 122 on
 * an A55 since stage 5; on a tablet never taller than twice their width; where the tab is shorter than the keys' least,
 * [WritingKeysGeometry.leastHeight], the screen scrolls to them). No Play row, no knob (writing counts at 130 whatever it
 * says) and no book. The phone's Back is OK's way back ([WriteDone.BACK]). [staffPlace] and [pianoPlace] are the rows'
 * places, kept above every screen.
 *
 * On a phone on its side ([LocalSideways]; drawing 4 of stage 5, the user: "on writing this section looks packed, should
 * follow same approach as first screen") the same row runs over the whole width, the tabs on the card at its start and ✓ OK
 * at the row's end, over the keys; under it the card, which takes the width the keys leave, and beside it the keys' column
 * ([SidewaysGeometry.keysWidth], or a tablet's [TabletGeometry.sidewaysKeys]), as tall as the card: upright's rule on its
 * height (the letters 138 dp at 360 tall, 189 at 411). The staff is as large as the card's inside lets it, at most 1 or a
 * tablet's cap ([StaffGeometry.fit]), in its middle; the piano's stage is centered in it. The card is never less than
 * [sidewaysLeastCard], 250 (the piano's block with its row's air, [PianoWritingGeometry.LEAST_BOX], in the card's padding; the
 * keys' least, 197, is less): under 333 dp tall the row, the card and the keys scroll together, so no key moves between 🪈
 * and 🎹.
 */
@Composable
internal fun WritingScreen(
    state: FluteUiState,
    actions: FluteActions,
    tabHeight: Dp,
    staffPlace: RowPlace,
    pianoPlace: LazyListState,
) {
    val done by rememberUpdatedState(actions.onWriteDone)
    // The flute's place as the piano's row last took it ([RowPlace.moves]; none yet on this visit), and whether the piano's
    // stage has stood on this visit (a turn, or back from 🪈, keeps the row's place).
    val pianoTook = remember { intArrayOf(-1) }
    val pianoStood = remember { booleanArrayOf(false) }
    // Off while a drawer stands over writing (the final review of stage 2): a turn upright composes this screen after the
    // drawer, and the last handler added is asked first, so writing would take the Back that closes the drawer.
    BackHandler(enabled = state.drawer == null) { done(WriteDone.BACK) }
    val zoom = LocalTabZoom.current
    val sideways = LocalSideways.current
    // The child's own score: this screen never stands while the tune runs (`FluteContent`), so Play's score, a run's marks, its
    // stones and its lit step are none of its business.
    val needed = remember(state.score) { StaffGeometry.roomOver(state.score) }
    val under = remember(state.score) { MarkGeometry.under(state.score.line.items) }
    // A tap on the stage beside the notes lets the chosen step go (since 2026-11-24); a note takes its own tap first, and a
    // drag scrolls the staff.
    val onStage by rememberUpdatedState(actions.onStageTapped)
    val stageTap = Modifier.pointerInput(Unit) { detectTapGestures(onTap = { onStage() }) }
    val topRow: @Composable () -> Unit = { WritingTopRow(state.writing, actions.onPart, onOk = { done(WriteDone.OK) }) }
    // The stage's content in a box [box] dp tall: the piano's writing stage under 🎹, else the writing staff.
    val content: @Composable (Float) -> Unit = { box ->
        if (state.writing == Part.PIANO) {
            // The piano's row opens at its caret when writing opens (since 2026-12-15, as the flute's writing staff: the first
            // screen's place is not carried in); after a switch from 🪈 inside writing, where the child left the flute's writing
            // staff, once for each time the child put it (since 2026-12-10); a turn, or back on 🎹 with the flute unmoved,
            // keeps the row where it was.
            PianoWriting(
                state, box, actions.onPianoStepTapped, actions.onClefTapped, actions.onBarTapped,
                Modifier.fillMaxWidth().height(box.dp), pianoPlace,
                opening = {
                    val tune = state.score.line.items
                    when {
                        staffPlace.letGo.writing && staffPlace.keeps(tune) && staffPlace.moves != pianoTook[0] -> {
                            pianoTook[0] = staffPlace.moves
                            PianoOpening.At(PianoGeometry.timeOf(tune, StaffLine.of(state.score).marks, staffPlace.list.firstVisibleItemIndex))
                        }
                        pianoStood[0] -> PianoOpening.Kept
                        else -> PianoOpening.Caret
                    }.also { pianoStood[0] = true }
                },
            )
        } else {
            val staff = StaffGeometry.fit(sideways, zoom, box, needed, under)
            TuneStaff(
                score = state.score,
                litIndex = state.heldIndex,
                heldIndex = state.heldIndex,
                scale = staff.scale,
                place = staffPlace,
                joinWaiting = state.joinWaiting,
                room = staff.room,
                selectedIndex = state.selected,
                onStepTap = actions.onStepTapped,
                // Where the next note goes (since 2026-12-12): none while a step is chosen or on the empty staff.
                caret = state.caretAt.takeIf { state.selected == null && !state.isEmpty },
                onClefTap = actions.onClefTapped,
                onBarTap = actions.onBarTapped,
                writing = true,
                under = staff.under,
            )
        }
    }
    if (sideways) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val contentWidth = maxWidth.value
            val margin = SidewaysGeometry.MARGIN.dp
            val column = tabHeight - margin * 2 - WritingTopRow
            val fits = column.value >= sidewaysLeastCard
            val card = if (fits) column else sidewaysLeastCard.dp
            val keysWidth = if (zoom > 1f) TabletGeometry.sidewaysKeys(zoom) else SidewaysGeometry.keysWidth(contentWidth)
            val keyGap = SidewaysGeometry.keyGap(contentWidth)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag(WRITING_SCREEN_TAG)
                    .then(if (fits) Modifier else Modifier.verticalScroll(rememberScrollState()))
                    .padding(margin),
            ) {
                topRow()
                Row(
                    horizontalArrangement = Arrangement.spacedBy(margin),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(card),
                ) {
                    Stage(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .tourTarget(TourTarget.LINES)
                            .testTag(FLUTE_STAGE_TAG)
                            .then(stageTap),
                    ) {
                        // The staff, or the piano's stage, in the card's middle.
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Box(Modifier.fillMaxWidth()) { content((card - StagePadding * 2).value) }
                        }
                    }
                    WritingKeys(
                        state = state,
                        actions = actions,
                        sizes = WritingKeysGeometry.of(card.value, keysWidth, zoom, keyGap),
                        keyGap = keyGap.dp,
                        modifier = Modifier
                            .width(keysWidth.dp)
                            .fillMaxHeight(),
                    )
                }
            }
        }
        return
    }
    // What the top row and the box leave goes to the keys; under their least the screen scrolls.
    val fits = WritingKeysGeometry.keysRoom(tabHeight.value) >= WritingKeysGeometry.leastHeight
    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag(WRITING_SCREEN_TAG)
            .then(if (fits) Modifier else Modifier.verticalScroll(rememberScrollState()))
            .padding(TabPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        topRow()
        Stage(
            modifier = Modifier
                .fillMaxWidth()
                .tourTarget(TourTarget.LINES)
                .testTag(FLUTE_STAGE_TAG)
                .then(stageTap),
        ) {
            content(WritingBox.value)
        }
        Spacer(Modifier.height(TabGap))
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .then(if (fits) Modifier.weight(1f) else Modifier.height(FluteKeysMinHeight)),
        ) {
            // Sized from the room the keys are given, so they fill it to the pixel.
            val sizes = WritingKeysGeometry.of(maxHeight.value, maxWidth.value, zoom)
            WritingKeys(state = state, actions = actions, sizes = sizes, keyGap = KeyGap, modifier = Modifier.fillMaxSize())
        }
    }
}

/**
 * Writing's least card on a phone on its side: the piano's block with its row's air ([PianoWritingGeometry.LEAST_BOX]) in the
 * card's padding, 250, or the keys' least ([WritingKeysGeometry.leastHeight], 197) were it more.
 */
private val sidewaysLeastCard = maxOf(WritingKeysGeometry.leastHeight, PianoWritingGeometry.LEAST_BOX + 2 * StagePadding.value)

/**
 * Writing's top row, the first screen's ([PageGeometry.ROW]): the instrument tabs standing on the card at its start, the
 * [chosen] part's joined to it, and ✓ OK ([onOk]) at its end, measured first, with what the tabs leave less the air.
 */
@Composable
private fun WritingTopRow(chosen: Part, onPart: (Part) -> Unit, onOk: () -> Unit) {
    // Drawn after the card, so the chosen tab's foot covers the card's outline.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(WritingTopRow)
            .zIndex(1f),
    ) {
        InstrumentTabs(
            chosen = chosen,
            onPart = onPart,
            modifier = Modifier
                .align(Alignment.Bottom)
                .padding(start = StageCorner)
                .offset(y = OutlineWidth),
        )
        // OK is measured first, with what the tabs leave less the air, and its word shrinks in that; the rest is air.
        Spacer(Modifier.weight(1f))
        OkPill(onClick = onOk, modifier = Modifier.align(Alignment.Top).padding(start = TopRowAir).tourTarget(TourTarget.WRITE_OK))
    }
}

/**
 * ✓ OK, the writing screen's way back to the first screen (since 2026-12-10): a green pill ([ActionGo]) with the tick and
 * "OK" ("U redu"), [OkHeight] tall, its word [OkWord] at every text size, shrinking to [WordFloor] where the row is narrow,
 * never cut.
 * A screen reader hears "Done writing", a button.
 */
@Composable
internal fun OkPill(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val spoken = stringResource(R.string.flute_write_ok_spoken)
    ChunkyButton(
        onClick = onClick,
        color = ActionGo,
        depth = OkDepth,
        modifier = modifier
            .height(OkHeight)
            .testTag(OK_PILL_TAG)
            .semantics { contentDescription = spoken },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = OkSide),
        ) {
            Icon(AppIcons.Done, contentDescription = null, tint = OnAction, modifier = Modifier.size(OkIconSize))
            Text(
                text = stringResource(R.string.flute_write_ok),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = OnAction,
                maxLines = 1,
                autoSize = shrinkTo(WordFloor, OkWord.asTextSize()),
            )
        }
    }
}
