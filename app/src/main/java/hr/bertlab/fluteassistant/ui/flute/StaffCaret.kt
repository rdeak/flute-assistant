// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.ui.theme.FluteTheme

/** How long the caret is shown, and then hidden, in each blink: a text field's half second. */
internal const val CARET_BLINK_MS = 530

/**
 * The writing staff's caret (since 2026-12-12, the user's pick C; spec `2026-12-12-flute-writing-caret-and-length-round-design.md`,
 * "The staff"): a blue bar where the next note goes, at [x] along the row (dp at rest from its first mark, as [starts] are,
 * `StaffGeometry.caretX`), from [top] to [foot], dp at rest from the layer's top, which the layer is handed by its staff: the
 * flute's stands from just over the top line to just under the names (with no names row, just under the staff), lower by the
 * room over the staff; the piano's stage (since 2026-12-15) from over its upper staff to under its pills. [scale] is how
 * much bigger than dp at rest the staff is drawn (the flute's `LocalStaffScale`); the layer reads no staff local of its own.
 *
 * A layer over the row, as the beams are, placed from the row's own layout at every frame and clipped at the row's sides, so
 * nothing in the row changes size for it and a tap moves no step. It blinks, [CARET_BLINK_MS] shown and as long hidden,
 * starting shown and again on every move ([at], the caret's place), and stays shown while a key is [held]. The blink's frames
 * are an infinite transition's, which a screen test's clock leaves at its start, shown; it is read where the bar is drawn, so
 * a blink draws the bar again and recomposes nothing. To a screen reader it is "Next note goes here", with no action: the
 * steps and the card are what a tap moves it with.
 */
@Composable
internal fun CaretLayer(
    x: Float,
    at: Int,
    held: Boolean,
    starts: List<Float>,
    listState: LazyListState,
    top: Float,
    foot: Float,
    scale: Float,
) {
    val color = FluteTheme.colors.caret
    val description = stringResource(R.string.flute_caret)
    key(at) {
        val blink = rememberInfiniteTransition(label = "caret")
        // 1 shown, 0 hidden, with hard steps: the value stands still between them, so the bar is drawn again twice a blink.
        val shown by blink.animateFloat(
            initialValue = 1f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(
                keyframes {
                    durationMillis = 2 * CARET_BLINK_MS
                    1f at 0
                    1f at CARET_BLINK_MS - 1
                    0f at CARET_BLINK_MS
                    0f at 2 * CARET_BLINK_MS - 1
                },
            ),
            label = "caret blink",
        )
        Box(Modifier.fillMaxSize().clippedAtRowSides()) {
            Box(
                Modifier
                    .fillMaxSize()
                    // As `RowLayer`: the row's place is read here, so a scroll moves this layer and draws nothing again.
                    .graphicsLayer {
                        val info = listState.layoutInfo
                        val first = info.visibleItemsInfo.firstOrNull()
                        val firstStart = first?.let { starts.getOrNull(it.index) }
                        alpha = if (firstStart == null) 0f else 1f
                        if (first != null && firstStart != null) translationX = info.beforeContentPadding + first.offset - firstStart * scale * density
                    },
            ) {
                Spacer(
                    Modifier
                        .offset(x = ((x - StaffGeometry.CARET_WIDTH / 2) * scale).dp, y = (top * scale).dp)
                        .size((StaffGeometry.CARET_WIDTH * scale).dp, ((foot - top) * scale).dp)
                        .semantics { contentDescription = description }
                        .drawBehind {
                            if (held || shown > 0.5f) {
                                val width = size.width
                                drawLine(
                                    color, Offset(width / 2, width / 2), Offset(width / 2, size.height - width / 2),
                                    strokeWidth = width, cap = StrokeCap.Round,
                                )
                            }
                        },
                )
            }
        }
    }
}
