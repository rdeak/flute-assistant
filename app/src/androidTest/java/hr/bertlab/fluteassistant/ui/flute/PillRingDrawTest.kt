// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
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
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.ui.common.LocaleProvider
import hr.bertlab.fluteassistant.ui.common.needsDevice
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
 * The yellow ring round the lit note's name stands in front of the names beside it (since 2026-12-11, the user: "keep
 * yellow border in front of adjacent note names"), while the lit step itself stays drawn under its neighbours, so its
 * head's ring never covers the head beside it; a bar line through the names beside it stays over the ring (the review of
 * 2026-12-11).
 */
@RunWith(AndroidJUnit4::class)
class PillRingDrawTest {
    @get:Rule
    val compose = createComposeRule()

    private fun show(
        lit: Int?,
        tune: Score = score(n(72, 4), n(74, 4), n(76, 4)),
        selected: Int? = null,
        scale: Float = 1f,
    ) {
        compose.setContent {
            LocaleProvider(Locale.ENGLISH) {
                Box(Modifier.requiredSize(412.dp, 300.dp).testTag(STAFF)) {
                    TuneStaff(score = tune, litIndex = lit, heldIndex = null, selectedIndex = selected, scale = scale)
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

    private fun PixelMap.isSun(x: Float, y: Float): Boolean {
        val c = this[x.roundToInt(), y.roundToInt()]
        return abs(c.red - Sun.red) + abs(c.green - Sun.green) + abs(c.blue - Sun.blue) < 0.15f
    }

    @Test
    fun the_lit_names_ring_stands_over_the_names_beside_it() {
        needsDevice()
        show(lit = 1)
        val (map, pills) = picture()
        val px = compose.density.density
        val (left, lit, right) = pills
        val middle = lit.center.y
        // The ring's stroke runs 2 to 6 dp outside the lit pill; the pills beside it end 3 dp from it, so its middle is
        // on their edges.
        assertTrue("the left pill ends inside the ring's stroke", left.right > lit.left - 6 * px)
        assertTrue("the right pill starts inside the ring's stroke", right.left < lit.right + 6 * px)
        assertTrue("over the pill at the left", map.isSun(lit.left - 4.5f * px, middle))
        assertTrue("over the pill at the right", map.isSun(lit.right + 4.5f * px, middle))
    }

    @Test
    fun a_step_chosen_on_the_writing_staff_has_its_ring_over_the_names_beside_it() {
        needsDevice()
        show(lit = null, selected = 1)
        val (map, pills) = picture()
        val px = compose.density.density
        val chosen = pills[1]
        assertTrue(map.isSun(chosen.left - 4.5f * px, chosen.center.y))
        assertTrue(map.isSun(chosen.right + 4.5f * px, chosen.center.y))
    }

    @Test
    fun the_bar_line_through_the_names_beside_the_lit_name_stays_over_its_ring() {
        needsDevice()
        // c d e f | g at 0.8, the least upright page: f is lit, the bar line after it.
        show(lit = 3, tune = score(n(72, 4), n(74, 4), n(76, 4), n(77, 4), n(79, 4)), scale = 0.8f)
        val (map, pills) = picture(pills = 5)
        val px = compose.density.density
        val lit = pills[3]
        val bar = tagged(NAME_BAR_TAG).single()
        // The ring's stroke ends about 5.5 dp past the pill (measured on the emulator), the bar line starts 3.8 dp past it:
        // a quarter into the bar line is well inside the ring's reach.
        val inBar = bar.left + bar.width / 4
        assertTrue("the bar line starts inside the ring's reach", inBar < lit.right + 5 * px)
        assertTrue("the bar line, not the ring", !map.isSun(inBar, lit.center.y))
        assertTrue("the ring still stands over the name at the left", map.isSun(lit.left - 4.5f * px, lit.center.y))
    }

    @Test
    fun with_nothing_lit_the_names_beside_each_other_have_no_yellow() {
        needsDevice()
        show(lit = null)
        val (map, pills) = picture()
        val px = compose.density.density
        val lit = pills[1]
        assertTrue(!map.isSun(lit.left - 4.5f * px, lit.center.y))
        assertTrue(!map.isSun(lit.right + 4.5f * px, lit.center.y))
    }

    private companion object {
        const val STAFF = "ring_staff"
        const val SETTLE_MS = 1_000L
    }
}
