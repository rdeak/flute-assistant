// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import hr.bertlab.fluteassistant.ui.common.Emoji
import hr.bertlab.fluteassistant.ui.common.FLASH_DURATION_MS
import hr.bertlab.fluteassistant.ui.theme.FluteTheme
import kotlin.math.roundToInt

/** A stone of the lead-in a run or Play counts in over, for the tests to count and measure. */
internal const val LEAD_STONE_TAG = "staff_lead_stone"

/** The breath's face beside the animal on the lead-in's last stone, for the tests. */
internal const val LEAD_BREATH_TAG = "staff_lead_breath"

/** The veil over the steps before a chosen part through the count-in of Play or Listen to me, for the tests. */
internal const val PART_VEIL_TAG = "staff_part_veil"

/**
 * Where [x], in dp at rest from the row's first mark ([starts]), stands in a layer over the row, in px from the layer's
 * left: read from the row's own layout, so what is placed by it moves with the staff's scrolling and never recomposes
 * for it. The first item shown is the reference, so a pixel rounded per item never adds up. Null while the row has laid
 * nothing out. [x] may be negative: a place in the lead-in of a run or of Play, which is the row's start padding. With a lead-in wider
 * than the row (six stones on a narrow phone, a pickup's seven) no step is in view at the start, and this still has
 * its reference because a `LazyRow` lays out its first item even when the padding fills the viewport: if a Compose
 * upgrade ends that, the animal and the stones vanish on such tunes, and
 * `FluteScreenTest.a_lead_in_longer_than_the_row_still_stands_the_animal_on_its_first_stone` fails on a device.
 */
internal fun Density.rowPx(listState: LazyListState, starts: List<Float>, x: Float, s: Float): Float? {
    val info = listState.layoutInfo
    val first = info.visibleItemsInfo.firstOrNull() ?: return null
    val firstStart = starts.getOrNull(first.index) ?: return null
    return info.beforeContentPadding + first.offset + ((x - firstStart) * s).dp.toPx()
}

/**
 * [rowPx] the other way (since 2026-12-15, for choosing a part): the place along the row, in dp at rest from its first mark
 * ([starts]), under [px], in px from the row's left, as the row is laid out now. Null while the row has laid nothing out.
 */
internal fun Density.rowAt(listState: LazyListState, starts: List<Float>, px: Float, s: Float): Float? {
    val info = listState.layoutInfo
    val first = info.visibleItemsInfo.firstOrNull() ?: return null
    val firstStart = starts.getOrNull(first.index) ?: return null
    return firstStart + (px - info.beforeContentPadding - first.offset).toDp().value / s
}

/**
 * The stones of the lead-in a run, and Play, count in over (since 2026-11-28, the user's pick A of four moving true-size mockups, after the child
 * could not tell when to start): [leadIn] flat ovals before the tune, one a click of the count-in and a beat's room
 * apart ([StaffGeometry.stoneX]), at the animal's feet ([StaffGeometry.stoneTop]), which the animal steps over until the
 * first note reaches it on beat one. [at] is the stone it stands on, or [leadIn] once it is on the tune: a stone is
 * shown while the animal has not left it and fades as it does, in the hop's own time, so the stones ahead are the
 * clicks still to come, and after a dropped click none stays behind. One layer over the row, each stone placed from the
 * row's layout as the walking animal is, cut at the row's sides, and silent to a screen reader. With a chosen part (since
 * 2026-12-16) they stand before its first step, [origin] dp at rest from the row's first mark, over the steps before it.
 */
@Composable
internal fun LeadStones(leadIn: Int, at: Int, starts: List<Float>, listState: LazyListState, origin: Float = 0f) {
    val s = LocalStaffScale.current
    val color = FluteTheme.colors.border
    val width = (StaffGeometry.STONE_WIDTH * s).dp
    val height = (StaffGeometry.STONE_HEIGHT * s).dp
    Box(Modifier.fillMaxSize().clippedAtRowSides()) {
        for (stone in 0 until leadIn) {
            AnimatedVisibility(
                visible = stone >= at,
                enter = EnterTransition.None,
                exit = fadeOut(tween(FLASH_DURATION_MS)),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset {
                        val middle = rowPx(listState, starts, StaffGeometry.stoneX(stone, leadIn, origin), s)
                            ?: return@offset IntOffset(-width.roundToPx() * 4, 0)
                        IntOffset((middle - width.toPx() / 2).roundToInt(), StaffGeometry.stoneTop(s).dp.roundToPx())
                    },
            ) {
                Box(Modifier.size(width, height).testTag(LEAD_STONE_TAG).drawBehind { drawOval(color) })
            }
        }
    }
}

/**
 * The breath's face beside the animal on the lead-in's last stone (a wind teacher's "three, four, breathe, play"): the
 * face of the breath key and the breath mark, [StaffGeometry.BREATH_SIZE] at the staff's scale [s]. It comes as the
 * animal lands on that stone, in half the hop's time, and is gone at once when the animal lands on the first note.
 */
@Composable
internal fun LeadBreath(shown: Boolean, s: Float, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = shown,
        enter = fadeIn(tween(FLASH_DURATION_MS / 2)),
        exit = ExitTransition.None,
        modifier = modifier,
    ) {
        Box(Modifier.size((StaffGeometry.BREATH_SIZE * s).dp).testTag(LEAD_BREATH_TAG), contentAlignment = Alignment.Center) {
            // Unbounded: an emoji's line is taller than its size, and a text held to a box of that size clips itself.
            Emoji(BREATH_EMOJI, size = (StaffGeometry.BREATH_SIZE * s).dp, modifier = Modifier.wrapContentSize(unbounded = true))
        }
    }
}

/**
 * The veil over the steps before a chosen part through Play's count-in (since 2026-12-16, spec
 * `2026-12-15-flute-play-a-part-design.md`, call 5) and, since the same day (the spec's stage 2), Listen to me's: the stones
 * stand over those steps, and the veil, the card's colour at [PartGeometry.VEIL], fades them so the stones and the part's
 * first step are what the eye finds. From [rowLeft], the row's left in this layer (its clip), to the part's first step's
 * left, [origin] dp at rest from the row's first mark, as the row is laid out now ([rowPx]): placed in layout, so it moves
 * with the row's slide and recomposes nothing. Its edges are rounded on the page, as the band's are (`PartBandLayer`, from
 * the row's left there), so it ends on the pixel where the band begins and never over it: [insets] are the start paddings,
 * outermost first, that stand this layer in from the page's inside (each padding rounds its own to a pixel, so a sum rounded
 * once can be a pixel off; on its side the gutter and the clip). The layer's whole height: the flute's staff, or the piano's
 * lines over the same x. The caller composes it only while the animal is on a stone of a part that does not start the tune,
 * over the steps and under the stones and the animal, and it is gone at once on beat one. Silent to a screen reader.
 */
@Composable
internal fun PartVeil(
    origin: Float,
    starts: List<Float>,
    listState: LazyListState,
    scale: Float,
    modifier: Modifier = Modifier,
    insets: List<Dp> = emptyList(),
    rowLeft: Dp = 0.dp,
) {
    val veil = FluteTheme.colors.card.copy(alpha = PartGeometry.VEIL)
    Box(
        modifier
            .layout { measurable, constraints ->
                // Where this layer stands on the page, as laid out, and where the row's left is there, unrounded.
                val at = insets.sumOf { it.roundToPx() }
                val left = insets.fold(rowLeft.toPx()) { x, inset -> x + inset.toPx() }
                val x = left.roundToInt() - at
                val right = rowPx(listState, starts, origin, scale)?.let { (left + it).roundToInt() - at } ?: x
                val width = (minOf(right, constraints.maxWidth) - x).coerceAtLeast(0)
                val placeable = measurable.measure(Constraints.fixed(width, constraints.maxHeight))
                layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(x, 0) }
            }
            .testTag(PART_VEIL_TAG)
            .drawBehind { drawRect(veil) },
    )
}
