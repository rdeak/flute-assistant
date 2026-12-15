// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import hr.bertlab.fluteassistant.R

/*
 * What the writing staff (`TuneStaff.kt`) and the piano's writing stage (`PianoWriting.kt`) share of their taps and words (since
 * 2026-12-15, spec `2026-12-15-piano-caret-design.md`, "What is shared": "the clef's tap and the strip before the first step,
 * and the step cells' words"): the clef's tap ([ClefTap]) and the strip before the first step ([beforeFirstStep]), each handed
 * the width its own row starts at, and a piece's own tap ([stepTap]: a step's, with its hand-off to the clef, a breath's and a
 * bar line's) and a step's words ([stepActionLabel], [stepAction]), which the flute's steps and breaths and the piano's step
 * cells all say alike.
 */

/**
 * The writing row's start, the clef, the key signature and the time figures, as one place to tap (since 2026-12-12): the
 * caret before the first step ([onTap]). The row's whole height, [width] wide from its left edge to where the row of steps
 * starts (the staff's `StaffGeometry.writingClip`, the stage's `StaffGeometry.NOTES_CLIP`); with the step's own tap style, so a
 * drag on the row beside it still scrolls it. To a screen reader, "Write before the first note".
 */
@Composable
internal fun ClefTap(width: Dp, onTap: () -> Unit) {
    val label = stringResource(R.string.flute_clef_write_before)
    val currentOnTap by rememberUpdatedState(onTap)
    Spacer(
        modifier = Modifier
            .width(width)
            .fillMaxHeight()
            .semantics {
                contentDescription = label
                onClick(label = label) { currentOnTap(); true }
            }
            .pointerInput(Unit) { detectTapGestures(onTap = { currentOnTap() }) },
    )
}

/**
 * The row's room before its first step, at its start, as the clef's (the stage gate's review of 2026-12-13): a tap there is
 * [onTap], the caret before the first step, where the card beside the notes would put it at the end. It takes only such a
 * tap's up, so the card's tap gives way and a drag from there still scrolls the row; a step's own tap is never its. A first
 * step narrower than 48 dp reaches over this room with its touch target and sees the tap first: it hands a tap before its
 * left edge to the clef itself (`StaffStep`'s and `StepCell`'s `onTapBefore`, since 2026-12-15, the user's "yes put caret in
 * front of first note"). The gesture is keyed on the row alone, so [onTap] reads the latest callback itself. The strip is as
 * wide as the row's own start padding, so it follows each row's.
 */
internal fun Modifier.beforeFirstStep(listState: LazyListState, onTap: () -> Unit): Modifier = pointerInput(listState) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = true)
        val info = listState.layoutInfo
        val first = info.visibleItemsInfo.firstOrNull()?.takeIf { it.index == 0 } ?: return@awaitEachGesture
        if (down.position.x >= info.beforeContentPadding + first.offset) return@awaitEachGesture
        val up = waitForUpOrCancellation() ?: return@awaitEachGesture
        up.consume()
        onTap()
    }
}

/**
 * The tap on a writing step, a breath, a bar line's room or a piano step's cell (null [onTap]: none; the caller then leaves the
 * modifier off): [onTap], or, with [onTapBefore] (the row's first step, since 2026-12-15), a tap before its left edge, where its
 * touch target (never under 48 dp) reaches over the room the clef's, is that instead. Both are read when the tap comes, so the
 * gesture is keyed on nothing.
 */
@Composable
internal fun Modifier.stepTap(onTap: (() -> Unit)?, onTapBefore: (() -> Unit)? = null): Modifier {
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnTapBefore by rememberUpdatedState(onTapBefore)
    return pointerInput(Unit) {
        detectTapGestures(onTap = { where -> (currentOnTapBefore?.takeIf { where.x < 0f } ?: currentOnTap)?.invoke() })
    }
}

/**
 * What a screen reader is offered on a writing step (since 2026-12-12, spec "Speech and words"): "Write after this note", or,
 * when the caret stands after it or the step is chosen ([writeAfter] false), "Change this note".
 */
@Composable
internal fun stepActionLabel(writeAfter: Boolean): String =
    stringResource(if (writeAfter) R.string.flute_step_write_after else R.string.flute_step_change)

/**
 * A writing step's actions to a screen reader, in a `clearAndSetSemantics` after its words: selected while it is [chosen], and
 * the tap ([onTap]) under [label], [stepActionLabel]'s words.
 */
internal fun SemanticsPropertyReceiver.stepAction(label: String, chosen: Boolean, onTap: () -> Unit) {
    if (chosen) selected = true // unchosen steps say nothing: no "not selected" on every one
    onClick(label = label) { onTap(); true }
}
