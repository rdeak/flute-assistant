// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

/** Test helper: whether these bounds lie within [outer], give or take [slack]. A fit is shown by bounds, not by `assertIsDisplayed`. */
fun DpRect.isInside(outer: DpRect, slack: Dp = 1.dp): Boolean =
    left >= outer.left - slack && top >= outer.top - slack && right <= outer.right + slack && bottom <= outer.bottom + slack

/** Test helper: whether a pixel read off the screen is this color, give or take [tolerance] a channel (a capture is not exact). */
fun Color.isNear(other: Color, tolerance: Float = 0.03f): Boolean =
    abs(red - other.red) < tolerance && abs(green - other.green) < tolerance && abs(blue - other.blue) < tolerance

/** Test helper: [node]'s box in the root, whether or not a window clips it (a fit is read off bounds, never `assertIsDisplayed`). */
fun bounds(node: SemanticsNodeInteraction): DpRect = node.getUnclippedBoundsInRoot()

/** Test helper: these bounds less [padding] on every side: the inside of a node that pads what it holds. */
fun DpRect.deflate(padding: Dp): DpRect = DpRect(left + padding, top + padding, right - padding, bottom - padding)

fun width(node: SemanticsNodeInteraction): Dp = bounds(node).let { it.right - it.left }

fun height(node: SemanticsNodeInteraction): Dp = bounds(node).let { it.bottom - it.top }

/**
 * Test helper: how far in from its side the inside of a pill-shaped face's [outline] reaches at the height [y] (its ends half circles,
 * as `CircleShape` draws a button wider than tall, the outline drawn inside them): what stands nearer the side than this at that height
 * runs into the outline (the scales game's name button, 2026-12-04, whose second line ran into the curve at 360 dp). Measured to the
 * outline's inner edge, a circle [outline] smaller than the face's end, since 2026-12-07: the end's outer edge with the outline's width
 * added across reaches less far in near the curve's foot (13.2 dp against 15.1 at the name button's bars), so a bar that met the outline
 * there passed. A height in the outline's own band, top or bottom, reaches the end's center.
 */
fun DpRect.roundEndInset(y: Dp, outline: Dp = OutlineWidth): Dp {
    val radius = (bottom - top) / 2
    val inner = (radius - outline).value
    val off = (y - (top + radius)).value
    if (abs(off) >= inner) return radius
    return Dp(radius.value - kotlin.math.sqrt(inner * inner - off * off))
}

/**
 * Test helper: [actual] is [expected], edge for edge, give or take [tolerance] dp: a piece of a screen that did not move when something
 * elsewhere changed. [what] names them.
 */
fun assertSameBounds(what: String, expected: DpRect, actual: DpRect, tolerance: Float = 0.01f) =
    listOf(
        "left" to (expected.left to actual.left), "top" to (expected.top to actual.top),
        "right" to (expected.right to actual.right), "bottom" to (expected.bottom to actual.bottom),
    ).forEach { (edge, pair) ->
        assertTrue("$what: its $edge was ${pair.first}, it is ${pair.second} ($expected, then $actual)", abs((pair.first - pair.second).value) <= tolerance)
    }

/** A test host's forced size rounds the density down, which leaves sizes a dp or two off the ones asked for. */
const val NEAR_DP = 2f

/** Test helper: [actual] is [expected], give or take the rounding of a forced size ([tolerance], in dp). */
fun assertNear(what: String, expected: Dp, actual: Dp, tolerance: Float = NEAR_DP) =
    assertTrue("$what: expected about $expected, got $actual", abs((expected - actual).value) <= tolerance)

/**
 * [assertNear] for a size that follows the width: it grows or shrinks with the rounding of the forced density (one percent
 * was seen), so its tolerance is a share of the size, not a dp or two.
 */
fun assertNearBySize(what: String, expected: Dp, actual: Dp) =
    assertNear(what, expected, actual, tolerance = NEAR_DP + expected.value * NEAR_SHARE)

private const val NEAR_SHARE = 0.02f

/** Rounding of the forced density, in dp. */
private val INSIDE_SLACK = 1.dp

/** Test helper: [node] and the [shadow] under it are within the window of a [phone] on its side, which is the phone less the rail. */
fun assertInside(phone: Phone, what: String, node: SemanticsNodeInteraction, shadow: Dp = 0.dp) {
    val b = bounds(node)
    val right = phone.contentWidth.dp + INSIDE_SLACK
    val bottom = phone.height.dp + INSIDE_SLACK
    assertTrue("$phone: $what starts at ${b.left} x ${b.top}", b.left >= -INSIDE_SLACK && b.top >= -INSIDE_SLACK)
    assertTrue("$phone: $what ends at ${b.right} x ${b.bottom + shadow}, the room is $right x $bottom", b.right <= right && b.bottom + shadow <= bottom)
}

/**
 * Test helper: [button]'s shadow, [depth] deep, shows right down under the middle of its bottom edge, darker than what is under
 * it (a faded button's too: `fadedUnless` keeps the shadow its layer would cut off flat). A device's pixels: start the test with
 * `needsDevice()`.
 */
fun SemanticsNodeInteractionsProvider.assertWholeShadowUnder(button: SemanticsNodeInteraction, depth: Dp) {
    val bounds = button.getBoundsInRoot()
    val screen = onRoot().captureToImage().toPixelMap()
    // The button's own density: a host that forces a size (`SidewaysHost`) draws at another than the rule's.
    val density = button.fetchSemanticsNode().layoutInfo.density
    val pixels = { dp: Dp -> with(density) { dp.toPx() }.roundToInt() }
    val x = pixels((bounds.left + bounds.right) / 2)
    val shadow = screen[x, pixels(bounds.bottom + depth - 1.dp)]
    val under = screen[x, pixels(bounds.bottom + depth + 3.dp)]
    assertTrue(
        "the shadow's last row $shadow should be darker than what is under it $under",
        shadow.luminance() < under.luminance() - 0.1f,
    )
}

/**
 * Test helper: where [node] takes a tap, in pixels of the root: its bounds and, where it is smaller than the least tap target, the room
 * around it that Compose also gives it (`ViewConfiguration.minimumTouchTargetSize`, which the scales game's stickers and chips set). Where
 * two such areas meet, Compose gives a tap to the nearer target, so a tap just outside one may fall to the other.
 */
fun tapArea(node: SemanticsNodeInteraction): Rect = node.fetchSemanticsNode().touchBoundsInRoot

/**
 * Test helper: no tap area of [these] meets one of [those] (each named by its key, as [tapArea] reads them); touching at an edge is not
 * meeting. [case] names the phone.
 */
fun assertTapAreasApart(case: String, these: Map<String, Rect>, those: Map<String, Rect>) {
    these.forEach { (one, area) ->
        those.forEach { (other, otherArea) ->
            assertFalse("$case: the tap areas of $one $area and $other $otherArea meet", area.overlaps(otherArea))
        }
    }
}

/** Test helper: the layout of the one text that reads [text], as it is drawn. Text cut short still reads as displayed, so a test asks this. */
fun SemanticsNodeInteractionsProvider.layoutOf(text: String): TextLayoutResult {
    val layouts = mutableListOf<TextLayoutResult>()
    onNodeWithText(text, useUnmergedTree = true)
        .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { val _ = it(layouts) }
    return layouts.single()
}

/** Test helper: [text] is whole, and broken only between words (a word too wide for the line would be split inside it); [case] names the phone. */
fun SemanticsNodeInteractionsProvider.assertWholeWords(case: Any, text: String) {
    val layout = layoutOf(text)
    assertFalse(
        "$case: \"$text\" is cut short: ${layout.size} of ${layout.layoutInput.constraints}, ${layout.lineCount} lines, ${layout.layoutInput.style.fontSize}",
        layout.hasVisualOverflow,
    )
    (0 until layout.lineCount - 1).forEach { line ->
        val end = layout.getLineEnd(line)
        assertTrue(
            "$case: \"$text\" is split inside a word at $end, at ${layout.layoutInput.style.fontSize} in ${layout.layoutInput.constraints}",
            text[end - 1].isWhitespace(),
        )
    }
}
