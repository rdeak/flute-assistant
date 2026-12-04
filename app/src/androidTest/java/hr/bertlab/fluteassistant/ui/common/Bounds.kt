// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

/** Test helper: whether these bounds lie within [outer], give or take [slack]. A fit is shown by bounds, not by `assertIsDisplayed`. */
fun DpRect.isInside(outer: DpRect, slack: Dp = 1.dp): Boolean =
    left >= outer.left - slack && top >= outer.top - slack && right <= outer.right + slack && bottom <= outer.bottom + slack

/** Test helper: whether a pixel read off the screen is this colour, give or take [tolerance] a channel (a capture is not exact). */
fun Color.isNear(other: Color, tolerance: Float = 0.03f): Boolean =
    abs(red - other.red) < tolerance && abs(green - other.green) < tolerance && abs(blue - other.blue) < tolerance

/** Test helper: [node]'s box in the root, whether or not a window clips it (a fit is read off bounds, never `assertIsDisplayed`). */
fun bounds(node: SemanticsNodeInteraction): DpRect = node.getUnclippedBoundsInRoot()

fun width(node: SemanticsNodeInteraction): Dp = bounds(node).let { it.right - it.left }

fun height(node: SemanticsNodeInteraction): Dp = bounds(node).let { it.bottom - it.top }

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

/** Test helper: the layout of the one text that reads [text], as it is drawn. Text cut short still reads as displayed, so a test asks this. */
fun SemanticsNodeInteractionsProvider.layoutOf(text: String): TextLayoutResult {
    val layouts = mutableListOf<TextLayoutResult>()
    onNodeWithText(text, useUnmergedTree = true)
        .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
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
        assertTrue("$case: \"$text\" is split inside a word at $end", text[end - 1].isWhitespace())
    }
}
