// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.annotation.StringRes
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.AbsoluteRoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.engrave.LineMark
import hr.bertlab.fluteassistant.domain.flute.ChosenPart
import hr.bertlab.fluteassistant.ui.common.asTextSize
import hr.bertlab.fluteassistant.ui.common.shrinkTo
import hr.bertlab.fluteassistant.ui.theme.FluteTheme
import kotlin.math.roundToInt

/** The chosen part's band on the first screen, for the tests. */
internal const val PART_BAND_TAG = "flute_part_band"

/** The chosen part's ✕, for the tests. */
internal const val PART_CLEAR_TAG = "flute_part_clear"

/** The words that say how to choose a part, for the tests. */
internal const val PART_WORDS_TAG = "flute_part_words"

/** The chosen part's two handles, each its touch target, for the tests: at its first step's end and at its last's. */
internal const val PART_FIRST_HANDLE_TAG = "flute_part_first_handle"
internal const val PART_LAST_HANDLE_TAG = "flute_part_last_handle"

/** The ✕'s arms reach this far from its middle, each way across and down. */
private const val CLOSE_ARM = 5.5f

/** The ✕'s arms' stroke, as its ring's. */
private const val CLOSE_STROKE = PartGeometry.CLOSE_RING

/** Where a part's ends stand on the row as it is laid out now, in px from the row's left (its `LazyRow`'s, [rowPx]). */
internal class PartEnds(val left: Float, val right: Float)

/**
 * Where a chosen part stands, for its band and its ✕ alike ([PartBandLayer], [PartClose]): [part] on the flute's row of
 * [marks], each starting at [starts] (dp at rest at [scale], one more than the marks: the row's own, [TuneMarks]'
 * `itemStarts`, so what stands on the part shares the steps' pixels), as [listState] lays the row out, the row's left at
 * [rowLeft] in the page. Built once a page ([rememberPartPlace]).
 */
@Immutable
internal class PartPlace(
    val part: ChosenPart,
    marks: List<LineMark>,
    private val starts: List<Float>,
    val scale: Float,
    val listState: LazyListState,
    val rowLeft: Dp,
) {
    /** Where the part's first and last steps stand in [marks], found once: [ends] is read many times a frame. -1: not on the row. */
    private val from = StaffGeometry.markOf(marks, part.first)
    private val to = StaffGeometry.markOf(marks, part.last)

    /**
     * The part's ends as the row is laid out now: its first step's box left and its last step's right. Null while the row has
     * laid nothing out, or for a part whose ends are not on the row.
     */
    fun ends(density: Density): PartEnds? {
        if (from < 0 || to < 0) return null
        val left = density.rowPx(listState, starts, starts[from], scale) ?: return null
        val right = density.rowPx(listState, starts, starts[to + 1], scale) ?: return null
        return PartEnds(left, right)
    }

    /**
     * The band's [first] end (its first step's box left) or its last end (its last step's right) across, in dp in the page, as
     * the row is laid out now, in view or not: a handle's point ([PartHandle]). Null while the row has laid nothing out.
     */
    fun tip(density: Density, first: Boolean): Float? = with(density) {
        val ends = ends(this) ?: return null
        // From the row's left in dp, with no trip through px: an end at the clip (a part's first step at rest) is the clip's own
        // value, in view ([tipInView]).
        rowLeft.value + (if (first) ends.left else ends.right).toDp().value
    }

    /** [tip], while it stands in the row's view, from [rowLeft] to [viewRight] ([PartGeometry.tipInView]); else null. */
    fun tipInView(density: Density, first: Boolean, viewRight: Dp): Float? =
        tip(density, first)?.takeIf { PartGeometry.tipInView(it, rowLeft.value, viewRight.value) }

    /**
     * Whether the [first] handle, or the last, hangs left of its end as the row is laid out now, on the band's [foot]: the first
     * always, the last where hanging right it would leave the [card]'s visible shape ([PartGeometry.lastHangsLeft]).
     */
    fun hangsLeft(density: Density, first: Boolean, foot: Dp, card: CardShape): Boolean =
        first || tip(density, first = false)?.let {
            PartGeometry.lastHangsLeft(it, foot.value, card.right.value, card.bottom.value, card.corner.value)
        } == true

    /**
     * The ✕'s middle across, in dp in the page, on the row shown from [rowLeft] (its clip, after the clef: never the page's
     * left) to [viewRight] ([PartGeometry.closeX]); null with none of the band in view, or while the row has laid nothing out.
     */
    fun closeX(density: Density, viewRight: Dp): Float? = with(density) {
        val ends = ends(this) ?: return null
        val start = rowLeft.toPx()
        PartGeometry.closeX(
            bandLeft = (start + ends.left).toDp().value,
            bandRight = (start + ends.right).toDp().value,
            viewLeft = rowLeft.value,
            viewRight = viewRight.value,
        )
    }
}

/**
 * [part] on the flute's row of [marks] starting at [starts] ([PartPlace]: the page's, which its gesture reads too) at [scale] as
 * [listState] lays it out, the row's left at [rowLeft] in the page; null with no part. Remembered on those, so both layers are
 * handed the same value until one of them changes (a click of Play or Listen to me changes none).
 */
@Composable
internal fun rememberPartPlace(
    part: ChosenPart?,
    marks: List<LineMark>,
    starts: List<Float>,
    scale: Float,
    listState: LazyListState,
    rowLeft: Dp,
): PartPlace? = remember(part, marks, starts, scale, listState, rowLeft) {
    if (part == null) null else PartPlace(part, marks, starts, scale, listState, rowLeft)
}

/**
 * The chosen part's band (since 2026-12-15, spec `2026-12-15-flute-play-a-part-design.md`, "The part and its band"): one node,
 * the page's first child, so the staff's lines, the notes, their names and the lit rectangles draw over it. Across, from the
 * part's first step's box left to its last step's right on the flute's row as it is laid out now ([place]), so the piano's
 * lines, which follow the same row, share its x; cut at the row's sides, the clef's end and the page's. Down, from [top] to
 * [bottom] in the page. A fill of `FluteColors.partBand` with a [PartGeometry.EDGE] edge of the caret's blue at each of the
 * part's own ends, never where the row cuts it. Placed in layout from the row's own place, so it moves with a swipe and a run's
 * slide and never recomposes for them.
 */
@Composable
internal fun PartBandLayer(place: PartPlace, top: Dp, bottom: Dp, modifier: Modifier = Modifier) {
    val colors = FluteTheme.colors
    Box(
        modifier
            .layout { measurable, constraints ->
                val start = place.rowLeft.toPx()
                val ends = place.ends(this)
                val x = ends?.let { maxOf(start, start + it.left).roundToInt() } ?: 0
                val end = ends?.let { minOf(constraints.maxWidth.toFloat(), start + it.right).roundToInt() } ?: x
                val y = top.roundToPx()
                val width = (end - x).coerceAtLeast(0)
                val placeable = measurable.measure(Constraints.fixed(width, (bottom.roundToPx() - y).coerceAtLeast(0)))
                layout(constraints.minWidth, constraints.minHeight) { placeable.place(x, y) }
            }
            .testTag(PART_BAND_TAG)
            .drawBehind {
                drawRect(colors.partBand)
                // The part's own ends, where they stand now from this node's left (the row's cut leaves this node's edge
                // short of them): the edges go with them and the node's bounds cut them, so a cut end shows none.
                val ends = place.ends(this) ?: return@drawBehind
                val start = place.rowLeft.toPx()
                val nodeLeft = maxOf(start, start + ends.left).roundToInt()
                val left = start + ends.left - nodeLeft
                val right = start + ends.right - nodeLeft
                val edge = PartGeometry.EDGE.dp.toPx()
                clipRect {
                    drawRect(colors.caret, topLeft = Offset(left, 0f), size = size.copy(width = edge))
                    drawRect(colors.caret, topLeft = Offset(right - edge, 0f), size = size.copy(width = edge))
                }
            },
    )
}

/**
 * The chosen part's ✕ (since 2026-12-15, spec "The ✕"): a round key [PartGeometry.CLOSE] dp across, the card's fill in a
 * [PartGeometry.CLOSE_RING] dp ring of the caret's blue with a ✕ of it, [PartGeometry.TOUCH] dp to the touch, its middle on the
 * band's [top] edge at [PartGeometry.closeX] (the band's right end, kept in view while any of the band is) on the page's
 * inside, [viewRight] wide. A tap, or a screen reader's double tap on "Clear the chosen part" (a button), clears the part
 * ([onClear]) and reaches no tap of the page's, which would open writing. [place] as [PartBandLayer]'s. Shown at rest only, and
 * only while some of the band is in view: out of view it is not composed, so no screen reader offers it and no finger takes it.
 * Its fill is the card's, white by day as the spec draws it, and the navy card at night, where the night caret's blue on white
 * is 2.05 to 1 and the white fill would lose the ✕ it is there to keep readable. [modifier] applies to its touch target, where
 * it is placed (the page finds it there, so a long press on it chooses nothing).
 */
@Composable
internal fun PartClose(place: PartPlace, top: Dp, viewRight: Dp, onClear: () -> Unit, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    // Read from the row's layout through a derived state, so a scroll recomposes this only when the band comes or goes.
    val inView by remember(place, viewRight, density) { derivedStateOf { place.closeX(density, viewRight) != null } }
    if (!inView) return
    val colors = FluteTheme.colors
    val label = stringResource(R.string.flute_part_clear)
    val clear by rememberUpdatedState(onClear)
    Box(
        Modifier
            .layout { measurable, constraints ->
                val touch = PartGeometry.TOUCH.dp.roundToPx()
                val placeable = measurable.measure(Constraints.fixed(touch, touch))
                val middle = place.closeX(this, viewRight)
                // Off the page, four touches left of it, in the one frame between a scroll that takes the band out of view
                // and the recomposition that takes the ✕ away: a child left unplaced would still be drawn and take touches
                // where it last stood.
                val x = middle?.let { (it.dp.toPx() - touch / 2f).roundToInt() } ?: (-touch * 4)
                layout(constraints.minWidth, constraints.minHeight) { placeable.place(x, top.roundToPx() - touch / 2) }
            }
            .then(modifier)
            .testTag(PART_CLEAR_TAG)
            .clearAndSetSemantics {
                contentDescription = label
                role = Role.Button
                onClick { clear(); true }
            }
            .pointerInput(Unit) { detectTapGestures(onTap = { clear() }) }
            .drawBehind {
                val radius = (PartGeometry.CLOSE / 2).dp.toPx()
                val ring = PartGeometry.CLOSE_RING.dp.toPx()
                drawCircle(colors.card, radius)
                drawCircle(colors.caret, radius - ring / 2, style = Stroke(ring))
                val arm = CLOSE_ARM.dp.toPx()
                val stroke = CLOSE_STROKE.dp.toPx()
                drawLine(colors.caret, center + Offset(-arm, -arm), center + Offset(arm, arm), stroke, StrokeCap.Round)
                drawLine(colors.caret, center + Offset(-arm, arm), center + Offset(arm, -arm), stroke, StrokeCap.Round)
            },
    )
}

/**
 * The card's visible shape round the page, in the page's dp: the outline's inner edge across ([right]) and down ([bottom],
 * [PartGeometry.shows]), its corners [corner] round (the card's own less its outline). What a handle must stand inside.
 */
@Immutable
internal data class CardShape(val right: Dp, val bottom: Dp, val corner: Dp)

/**
 * One of the chosen part's two handles (since 2026-12-15, spec `2026-12-15-flute-play-a-part-design.md`, "Choosing it"): a
 * phone's text handle, [PartGeometry.HANDLE] dp drawn in the caret's blue, round but for the corner at its point, which
 * stands on the band's [foot] at its [first] end (the first step's box left) or its last (the last step's right), the handle
 * hanging outward under it ([PartGeometry.handleX], [PartGeometry.handleY]); the last one hangs left of its end, in the
 * first one's shape, where hanging right the [card] would cut it, at its side or its round corner (since 2026-12-16,
 * [PartPlace.hangsLeft]), as a phone's text handle turns at the screen's edge. [PartGeometry.TOUCH] dp to the touch, with
 * the same middle across, but ending at [floor], what stands under the band ([PartGeometry.touchFoot]): the strip, the 🎹 ＋
 * or the folded piano, keeps its taps. Placed in layout from the row's own place, as the band is, so it moves with a swipe
 * and never recomposes for it, and drawn from it, so it turns as it moves. Shown at rest only, and only while its end is in
 * the row's view ([PartPlace.tipInView], to [viewRight]): out of view it is not composed. Its touches are the page's, which
 * finds it by where [modifier] (on its touch target) is placed; it says nothing to a screen reader, whose steps offer the
 * same choosing.
 */
@Composable
internal fun PartHandle(
    place: PartPlace,
    first: Boolean,
    foot: Dp,
    floor: Dp,
    viewRight: Dp,
    card: CardShape,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    // Read from the row's layout through a derived state, so a scroll recomposes this only when the end comes or goes.
    val inView by remember(place, first, viewRight, density) { derivedStateOf { place.tipInView(density, first, viewRight) != null } }
    if (!inView) return
    val colors = FluteTheme.colors
    Box(
        Modifier
            .layout { measurable, constraints ->
                val touch = PartGeometry.TOUCH.dp.roundToPx()
                val y = (PartGeometry.handleY(foot.value).dp.toPx() - touch / 2f).roundToInt()
                val bottom = PartGeometry.touchFoot(foot.value, floor.value).dp.toPx().roundToInt()
                val placeable = measurable.measure(Constraints.fixed(touch, (bottom - y).coerceIn(0, touch)))
                // Off the page in the frame between a scroll that takes the end out of view and the recomposition that takes
                // the handle away, as the ✕.
                val left = place.hangsLeft(this, first, foot, card)
                val x = place.tipInView(this, first, viewRight)?.let { (PartGeometry.handleX(it, left).dp.toPx() - touch / 2f).roundToInt() }
                    ?: (-touch * 4)
                layout(constraints.minWidth, constraints.minHeight) { placeable.place(x, y) }
            }
            .then(modifier)
            .testTag(if (first) PART_FIRST_HANDLE_TAG else PART_LAST_HANDLE_TAG)
            .drawBehind {
                val side = PartGeometry.HANDLE.dp.toPx()
                val shape = if (place.hangsLeft(this, first, foot, card)) FirstHandle else LastHandle
                val outline = shape.createOutline(Size(side, side), layoutDirection, this)
                // In the touch target's middle across, and as far down as its middle in a whole one: a target cut at the floor
                // keeps its top, so the handle keeps its place under the band's foot.
                val down = (PartGeometry.TOUCH - PartGeometry.HANDLE).dp.toPx() / 2
                translate((size.width - side) / 2, down) { drawOutline(outline, colors.caret) }
            },
    )
}

/** The first handle's shape, and the last one's hanging left: its point at its top right, on the band's foot at its end. */
private val FirstHandle = AbsoluteRoundedCornerShape(topLeftPercent = 50, topRightPercent = 0, bottomRightPercent = 50, bottomLeftPercent = 50)

/** The last handle's: its point at its top left, on the band's foot at its right end. */
private val LastHandle = AbsoluteRoundedCornerShape(topLeftPercent = 0, topRightPercent = 50, bottomRightPercent = 50, bottomLeftPercent = 50)

/**
 * The words that say how to choose a part (since 2026-12-15, spec `2026-12-15-flute-play-a-part-design.md`, "The words"): one
 * line centred in [modifier]'s box, [padding] in from each side, bold in the muted text's colour as the empty staff's hint is,
 * up to 20 sp and shrinking to [HintFloor]. Plain text a screen reader reads in its place, not a `TabLine`: they are not the
 * tab's line, and nothing in them changes to be told. Upright with the flute alone the page's top row holds them ([FlutePage],
 * [PageGeometry.WORDS_ROW], since 2026-12-17; the names room from 2026-12-15), and on a phone on its side the knob's row
 * (`SpeedRow`, with no padding), the piano folded or open; beside an open piano upright there are none. They
 * show only where they fit whole at [HintFloor], across and down ([PartGeometry.wordsFit]), and otherwise not at all, leaving
 * no node: never cut (since 2026-12-16; a 640 x 360 phone on its side has 182 dp between the knob and the tab, room for
 * neither language since 2026-12-17's words, which say what a tap does too; down since the stage 1 gate, the same day). Measured here, at the floor, as their size is the
 * font's, the language's and the phone's text size's, known only in composition; the rule is [PartGeometry.wordsFit]'s.
 */
@Composable
internal fun PartWords(@StringRes words: Int, modifier: Modifier = Modifier, padding: Dp = 12.dp) {
    val text = stringResource(words)
    val style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold)
    val floor = HintFloor.asTextSize()
    val measurer = rememberTextMeasurer()
    // The line at the floor, as the auto-size lays it out there: how wide and how tall it is.
    val atFloor = remember(text, style, floor, measurer) {
        measurer.measure(text, style.copy(fontSize = floor), maxLines = 1, softWrap = false).multiParagraph
    }
    val paddingPx = with(LocalDensity.current) { padding.toPx() }
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        if (PartGeometry.wordsFit(atFloor.maxIntrinsicWidth, atFloor.height, constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat(), paddingPx)) {
            Text(
                text = text,
                style = style,
                color = FluteTheme.colors.mutedText,
                textAlign = TextAlign.Center,
                maxLines = 1,
                autoSize = shrinkTo(HintFloor, 20.sp),
                modifier = Modifier.padding(horizontal = padding).testTag(PART_WORDS_TAG),
            )
        }
    }
}
