// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.s
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.ui.common.LocaleProvider
import hr.bertlab.fluteassistant.ui.common.needsDevice
import hr.bertlab.fluteassistant.ui.theme.FluteAssistantTheme
import hr.bertlab.fluteassistant.ui.theme.FluteTheme
import hr.bertlab.fluteassistant.ui.theme.Sun
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The lit or chosen note's name pill has a yellow outline in place of its dark one (since 2026-12-11, the user's idea:
 * "maybe change black border to yellow", picked from the app's pictures over a ring outside the pill, which covered the
 * names beside it). Nothing yellow stands outside the pill, and the names beside it and a bar line beside it keep their look.
 */
@RunWith(AndroidJUnit4::class)
class LitPillDrawTest {
    @get:Rule
    val compose = createComposeRule()

    /** The theme's outline colour, read inside the staff's theme. */
    private var outline = Color.Unspecified

    private fun show(
        lit: Int?,
        tune: Score = score(n(72, 4), n(74, 4), n(76, 4)),
        selected: Int? = null,
        scale: Float = 1f,
        night: Boolean = false,
    ) {
        compose.setContent {
            LocaleProvider(Locale.ENGLISH) {
                // Inside LocaleProvider, whose own theme follows the phone (the memory "Pixel test traps").
                FluteAssistantTheme(darkTheme = night) {
                    outline = FluteTheme.colors.outline
                    Box(Modifier.requiredSize(412.dp, 300.dp).testTag(STAFF)) {
                        TuneStaff(score = tune, litIndex = lit, heldIndex = null, selectedIndex = selected, scale = scale)
                    }
                }
            }
        }
        compose.mainClock.advanceTimeBy(SETTLE_MS)
        compose.waitForIdle()
    }

    /** The staff's picture and its pills, in the picture's pixels. */
    private fun picture(pills: Int = 3): Pair<PixelMap, List<Rect>> {
        val found = tagged(NAME_PILL_TAG)
        assertEquals(pills, found.size)
        return compose.onNodeWithTag(STAFF).captureToImage().toPixelMap() to found
    }

    /** The bounds of every node tagged [tag], in the staff picture's pixels, left to right. */
    private fun tagged(tag: String): List<Rect> {
        val staff = compose.onNodeWithTag(STAFF).fetchSemanticsNode().boundsInRoot
        return compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes()
            .map { it.boundsInRoot.translate(-staff.left, -staff.top) }
            .sortedBy { it.left }
    }

    private fun PixelMap.near(x: Float, y: Float, colour: Color): Boolean {
        val c = this[x.roundToInt(), y.roundToInt()]
        return abs(c.red - colour.red) + abs(c.green - colour.green) + abs(c.blue - colour.blue) < 0.15f
    }

    private fun PixelMap.isSun(x: Float, y: Float) = near(x, y, Sun)

    /** The outline is [OutlineWidth] (3 dp) wide, drawn inside the pill: its middle is 1.5 dp in from the pill's edge. */
    private val inOutline get() = 1.5f * compose.density.density

    @Test
    fun the_lit_names_outline_is_yellow_and_the_names_beside_it_keep_theirs() {
        needsDevice()
        show(lit = 1)
        val (map, pills) = picture()
        val (left, lit, right) = pills
        val middle = lit.center.y
        assertTrue("the lit pill's left edge", map.isSun(lit.left + inOutline, middle))
        assertTrue("the lit pill's right edge", map.isSun(lit.right - inOutline, middle))
        assertTrue("the left neighbour's edge facing it is the outline's ink", map.near(left.right - inOutline, middle, outline))
        assertTrue("the right neighbour's edge facing it is the outline's ink", map.near(right.left + inOutline, middle, outline))
    }

    @Test
    fun nothing_yellow_stands_outside_the_lit_pill() {
        needsDevice()
        show(lit = 1)
        val (map, pills) = picture()
        val px = compose.density.density
        val lit = pills[1]
        val middle = lit.center
        var out = 0.5f * px
        while (out <= 3f * px) {
            assertFalse("left of the pill, ${out / px} dp out", map.isSun(lit.left - out, middle.y))
            assertFalse("right of the pill, ${out / px} dp out", map.isSun(lit.right + out, middle.y))
            assertFalse("over the pill, ${out / px} dp out", map.isSun(middle.x, lit.top - out))
            assertFalse("under the pill, ${out / px} dp out", map.isSun(middle.x, lit.bottom + out))
            out += 0.5f
        }
    }

    @Test
    fun a_step_chosen_on_the_writing_staff_has_the_yellow_outline() {
        needsDevice()
        show(lit = null, selected = 1)
        val (map, pills) = picture()
        val chosen = pills[1]
        assertTrue(map.isSun(chosen.left + inOutline, chosen.center.y))
        assertTrue(map.isSun(chosen.right - inOutline, chosen.center.y))
        assertTrue("the step beside it keeps its ink", map.near(pills[0].right - inOutline, chosen.center.y, outline))
    }

    @Test
    fun next_to_a_bar_line_the_bar_line_and_the_outline_both_show() {
        needsDevice()
        // c d e f | g at 0.8, the least upright page: f is lit, the bar line after it.
        show(lit = 3, tune = score(n(72, 4), n(74, 4), n(76, 4), n(77, 4), n(79, 4)), scale = 0.8f)
        val (map, pills) = picture(pills = 5)
        val lit = pills[3]
        val bar = tagged(NAME_BAR_TAG).single()
        assertTrue("the bar line comes after the lit pill", bar.left > lit.right)
        assertFalse("the bar line's middle", map.isSun(bar.center.x, lit.center.y))
        assertTrue("the lit pill's right edge", map.isSun(lit.right - inOutline, lit.center.y))
    }

    @Test
    fun a_lit_rest_has_the_yellow_outline() {
        needsDevice()
        show(lit = 1, tune = score(n(72, 4), s(4), n(76, 4)))
        val (map, pills) = picture()
        val rest = pills[1]
        assertTrue(map.isSun(rest.left + inOutline, rest.center.y))
        assertTrue(map.isSun(rest.right - inOutline, rest.center.y))
    }

    @Test
    fun at_night_the_lit_outline_is_yellow() {
        needsDevice()
        show(lit = 1, night = true)
        val (map, pills) = picture()
        val lit = pills[1]
        assertTrue(map.isSun(lit.left + inOutline, lit.center.y))
        assertTrue(map.isSun(lit.right - inOutline, lit.center.y))
        assertTrue("the name beside it keeps the night's outline", map.near(pills[0].right - inOutline, lit.center.y, outline))
    }

    private companion object {
        const val STAFF = "lit_pill_staff"
        const val SETTLE_MS = 1_000L
    }
}
