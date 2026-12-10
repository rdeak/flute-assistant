// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.unit.sp
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.edit.Part
import hr.bertlab.fluteassistant.domain.engrave.StaffLine
import hr.bertlab.fluteassistant.ui.common.AppIcons
import hr.bertlab.fluteassistant.ui.common.ChunkyButton
import hr.bertlab.fluteassistant.ui.common.KeyGap
import hr.bertlab.fluteassistant.ui.common.KeyHeight
import hr.bertlab.fluteassistant.ui.common.LocalTabZoom
import hr.bertlab.fluteassistant.ui.common.Stage
import hr.bertlab.fluteassistant.ui.common.StagePadding
import hr.bertlab.fluteassistant.ui.common.TabGap
import hr.bertlab.fluteassistant.ui.common.TabPadding
import hr.bertlab.fluteassistant.ui.common.TabPaddingHeight
import hr.bertlab.fluteassistant.ui.common.TabletGeometry
import hr.bertlab.fluteassistant.ui.common.WordFloor
import hr.bertlab.fluteassistant.ui.common.shrinkTo
import hr.bertlab.fluteassistant.ui.theme.ActionGo
import hr.bertlab.fluteassistant.ui.theme.OnAction

/** The writing screen, for the tests. */
internal const val WRITING_SCREEN_TAG = "flute_writing_screen"

/** The top row: the toggle at its start, ✓ OK at its end, a finger's height. */
private val WritingTopRow = 48.dp

/** The box the staff, or the piano's stage, is written in: the released 257 at every height (plan, call 6). */
private val WritingBox = TuneStaffHeight

/** ✓ OK's pill: as tall as the row, its shadow under it, its word in a size that shrinks to [WordFloor] where it must. */
private val OkHeight = 48.dp
private val OkDepth = 4.dp
private val OkIconSize = 24.dp
private val OkWordMost = 20.sp
private val OkSide = 20.dp

/** Least room between the toggle and ✓ OK. */
private val TopRowAir = 12.dp

/**
 * The tab's least height for the writing screen upright: the top row, the box with its stage's padding and the keys at their
 * least, with the gaps between them. What a tab has over it goes to the keys (stage 4 sizes them; until then a zoomed tab's
 * keys grow as before, a phone's stand round in it).
 */
private val WritingFitsHeight = TabPaddingHeight + WritingTopRow + TabGap + StagePadding * 2 + WritingBox + TabGap + FluteKeysMinHeight

/**
 * The writing screen, upright (since 2026-12-10, spec `2026-12-10-flute-tab-redesign-design.md`, "The writing screen
 * (upright)"; plan, Task 4): opened by a tap on the first screen's lines. Top to bottom: the 🪈 | 🎹 toggle at the start of
 * the top row and ✓ OK at its end ([OkPill], [FluteActions.onWriteDone] with [WriteDone.OK]); the box, [WritingBox] tall at
 * every height, with the writing staff or, under 🎹, the piano's writing stage, and the stage's tap as before; the keys,
 * which take what is left. No Play row, no knob (writing counts at 130 whatever it says) and no book. The phone's Back is
 * OK's way back ([WriteDone.BACK]). [staffPlace] and [pianoPlace] are the rows' places, kept above every screen.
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
    // The flute's place as the piano's row last took it ([RowPlace.moves]; none yet on this visit).
    val pianoTook = remember { intArrayOf(-1) }
    // Off while a drawer stands over writing (the final review of stage 2): a turn upright composes this screen after the
    // drawer, and the last handler added is asked first, so writing would take the Back that closes the drawer.
    BackHandler(enabled = state.drawer == null) { done(WriteDone.BACK) }
    val zoom = LocalTabZoom.current
    val fits = tabHeight >= WritingFitsHeight
    // On a zoomed tab what the height has over the least goes into the keys' height, as before; a phone's keys stand round
    // in theirs until stage 4.
    val keyHeight = if (zoom > 1f) TabletGeometry.uprightKeyHeight((tabHeight - WritingFitsHeight).value).dp else KeyHeight
    val needed = remember(state.shownScore) { StaffGeometry.roomOver(state.tune) }
    val top = remember(state.shownScore) { StaffGeometry.highestPlace(state.tune) }
    val under = remember(state.shownScore) { MarkGeometry.under(state.tune) }
    val fermataTop = remember(state.shownScore) { MarkGeometry.highestFermata(state.tune) }
    val staff = StaffGeometry.fit(false, false, zoom, tabHeight.value, needed, WritingBox.value, top, under, fermataTop)
    // A tap on the stage beside the notes lets the chosen step go (since 2026-11-24); a note takes its own tap first, and a
    // drag scrolls the staff.
    val onStage by rememberUpdatedState(actions.onStageTapped)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag(WRITING_SCREEN_TAG)
            .then(if (fits) Modifier else Modifier.verticalScroll(rememberScrollState()))
            .padding(TabPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(TabGap),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(WritingTopRow),
        ) {
            PartToggle(chosen = state.writing, onPart = actions.onPart)
            // OK is measured first, with what the toggle leaves less the air, and its word shrinks in that; the rest is air.
            Spacer(Modifier.weight(1f))
            OkPill(onClick = { done(WriteDone.OK) }, modifier = Modifier.padding(start = TopRowAir))
        }
        Stage(
            modifier = Modifier
                .fillMaxWidth()
                .testTag(FLUTE_STAGE_TAG)
                .pointerInput(Unit) { detectTapGestures(onTap = { onStage() }) },
        ) {
            if (state.writing == Part.PIANO) {
                // The piano's row opens where the child left the flute's (the first screen's page, or the flute's writing
                // staff before the toggle), else at its column (the review of stage 1). It takes that place once for each
                // time the child put it: back on 🎹 with the flute unmoved, it stands at its column, where it was written.
                PianoWriting(
                    state, WritingBox.value, actions.onPianoStepTapped, Modifier.fillMaxWidth().height(WritingBox), pianoPlace,
                    toggle = false,
                    from = {
                        val tune = state.score.line.items
                        if (staffPlace.keeps(tune) && staffPlace.moves != pianoTook[0]) {
                            pianoTook[0] = staffPlace.moves
                            PianoGeometry.timeOf(tune, StaffLine.of(state.score).marks, staffPlace.list.firstVisibleItemIndex)
                        } else {
                            null
                        }
                    },
                )
            } else {
                TuneStaff(
                    score = state.shownScore,
                    litIndex = state.litIndex,
                    heldIndex = state.heldIndex,
                    marks = state.marks,
                    heardInstead = state.heardInstead,
                    listening = state.listening,
                    scale = staff.scale,
                    place = staffPlace,
                    joinWaiting = state.joinWaiting,
                    room = staff.room,
                    selectedIndex = state.selected,
                    onStepTap = actions.onStepTapped,
                    leadIn = state.stones,
                    writing = true,
                    under = staff.under,
                )
            }
        }
        WritingKeys(
            state = state,
            actions = actions,
            keyHeight = keyHeight,
            keyGap = KeyGap,
            modifier = Modifier
                .fillMaxWidth()
                .then(if (fits) Modifier.weight(1f) else Modifier.height(FluteKeysMinHeight)),
        )
    }
}

/**
 * ✓ OK, the writing screen's way back to the first screen (since 2026-12-10): a green pill ([ActionGo]) with the tick and
 * "OK" ("U redu"), [OkHeight] tall, its word shrinking to [WordFloor] where the row is narrow or the text large, never cut.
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
                autoSize = shrinkTo(WordFloor, OkWordMost),
            )
        }
    }
}
