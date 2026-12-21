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
import androidx.compose.ui.test.junit4.v2.createComposeRule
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
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The lit or chosen step stands on a yellow rectangle (`drawLitBand`, since 2026-12-12, the user's pick A from the app's
 * pictures: "I dont like yellow ring on notes name ... create yellow rectangle that will at same time higlight note in notes
 * lines and note name ... in background so it does not overlap adjundant note names"): its own room, from just over the
 * staff to just under its name, the staff's lines drawn again over it. Its name keeps the ink outline (yellow from
 * 2026-12-11 until then), and the names, the rooms and a bar line beside it keep their look.
 */
@RunWith(AndroidJUnit4::class)
class LitPillDrawTest {
    @get:Rule
    val compose = createComposeRule()

    /** The theme's colors, read inside the staff's theme. */
    private var outline = Color.Unspecified
    private var ink = Color.Unspecified
    private var band = Color.Unspecified
    private var card = Color.Unspecified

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
                    ink = FluteTheme.colors.text
                    band = FluteTheme.colors.litBand
                    card = FluteTheme.colors.card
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

    private fun PixelMap.near(x: Float, y: Float, color: Color): Boolean {
        val c = this[x.roundToInt(), y.roundToInt()]
        return abs(c.red - color.red) + abs(c.green - color.green) + abs(c.blue - color.blue) < 0.15f
    }

    private val px get() = compose.density.density

    /** The outline is [hr.bertlab.fluteassistant.ui.common.OutlineWidth] (3 dp) wide, drawn inside the pill: its middle is 1.5 dp in from the pill's edge. */
    private val inOutline get() = 1.5f * px

    /** [y] dp down a full-size staff with no room over it, in the picture's pixels, by this pill's top ([StaffGeometry.NAMES_TOP]). */
    private fun Rect.staffY(y: Float) = top - (StaffGeometry.NAMES_TOP - y) * px

    /** The bottom space of the staff, clear of the heads of c², d² and e² and of their stems. */
    private val bottomSpace = StaffGeometry.BOTTOM_LINE_Y - StaffGeometry.STEP

    @Test
    fun the_lit_step_stands_on_the_rectangle_and_its_name_keeps_its_ink_outline() {
        needsDevice()
        show(lit = 1)
        val (map, pills) = picture()
        val (left, lit, right) = pills
        val middle = lit.center.y
        assertTrue("over the lit name, the rectangle", map.near(lit.center.x, lit.top - 4f * px, band))
        assertTrue("under it, as far as 6 dp", map.near(lit.center.x, lit.bottom + 3f * px, band))
        assertTrue("in the staff", map.near(lit.center.x, lit.staffY(bottomSpace), band))
        assertTrue("the bottom line drawn over it in ink", map.near(lit.center.x, lit.staffY(StaffGeometry.BOTTOM_LINE_Y), ink))
        assertTrue("the lit pill's left edge is the outline's ink", map.near(lit.left + inOutline, middle, outline))
        assertTrue("the lit pill's right edge too", map.near(lit.right - inOutline, middle, outline))
        assertTrue("the left neighbor's edge facing it", map.near(left.right - inOutline, middle, outline))
        assertTrue("the right neighbor's edge facing it", map.near(right.left + inOutline, middle, outline))
    }

    @Test
    fun the_rectangle_stays_in_the_lit_steps_room_and_nothing_is_the_old_yellow() {
        needsDevice()
        show(lit = 1)
        val (map, pills) = picture()
        val (left, lit, right) = pills
        for (x in listOf(left.center.x, left.right - 4f * px, right.left + 4f * px, right.center.x)) {
            assertTrue("over a neighbor's name at $x, the card", map.near(x, lit.top - 4f * px, card))
            assertTrue("in a neighbor's staff space at $x, the card", map.near(x, lit.staffY(bottomSpace), card))
        }
        var sun = 0
        for (y in 0 until map.height) for (x in 0 until map.width) if (map.near(x.toFloat(), y.toFloat(), Sun)) sun++
        assertEquals("pixels of the ring's and the old outline's yellow", 0, sun)
    }

    @Test
    fun a_step_chosen_on_the_writing_staff_stands_on_the_rectangle() {
        needsDevice()
        show(lit = null, selected = 1)
        val (map, pills) = picture()
        val chosen = pills[1]
        assertTrue(map.near(chosen.center.x, chosen.top - 4f * px, band))
        assertTrue(map.near(chosen.center.x, chosen.staffY(bottomSpace), band))
        assertTrue("its outline is ink", map.near(chosen.left + inOutline, chosen.center.y, outline))
        assertTrue("the step beside it keeps the card", map.near(pills[0].center.x, chosen.top - 4f * px, card))
    }

    @Test
    fun next_to_a_bar_line_the_bar_line_keeps_its_ink() {
        needsDevice()
        // c d e f | g at 0.8, the least upright page: f is lit, the bar line after it.
        show(lit = 3, tune = score(n(72, 4), n(74, 4), n(76, 4), n(77, 4), n(79, 4)), scale = 0.8f)
        val (map, pills) = picture(pills = 5)
        val lit = pills[3]
        val bar = tagged(NAME_BAR_TAG).single()
        assertTrue("the bar line comes after the lit pill", bar.left > lit.right)
        assertTrue("the bar line's middle is ink", map.near(bar.center.x, lit.center.y, ink))
        // The bar line's own slot, a dp left of the line and over the names: the rectangle stops at the lit step's room.
        assertTrue("the bar line's slot keeps the card", map.near(bar.left - 1f * px, lit.top - 3f * px, card))
        assertTrue("the rectangle over the lit name", map.near(lit.center.x, lit.top - 3f * px, band))
        assertTrue("the lit pill's right edge is ink", map.near(lit.right - inOutline, lit.center.y, outline))
    }

    @Test
    fun a_lit_rest_stands_on_the_rectangle() {
        needsDevice()
        show(lit = 1, tune = score(n(72, 4), s(4), n(76, 4)))
        val (map, pills) = picture()
        val rest = pills[1]
        assertTrue(map.near(rest.center.x, rest.top - 4f * px, band))
        assertTrue("its outline is ink", map.near(rest.left + inOutline, rest.center.y, outline))
    }

    @Test
    fun at_night_the_rectangle_is_the_dark_gold_and_the_lines_stay_the_nights_ink() {
        needsDevice()
        show(lit = 1, night = true)
        val (map, pills) = picture()
        val lit = pills[1]
        assertTrue("over the lit name", map.near(lit.center.x, lit.top - 4f * px, band))
        assertTrue("in the staff", map.near(lit.center.x, lit.staffY(bottomSpace), band))
        assertTrue("the bottom line over it", map.near(lit.center.x, lit.staffY(StaffGeometry.BOTTOM_LINE_Y), ink))
        assertTrue("the lit name keeps the night's outline", map.near(lit.left + inOutline, lit.center.y, outline))
        assertTrue("the name beside it too", map.near(pills[0].right - inOutline, lit.center.y, outline))
    }

    private companion object {
        const val STAFF = "lit_pill_staff"
        const val SETTLE_MS = 1_000L
    }
}
