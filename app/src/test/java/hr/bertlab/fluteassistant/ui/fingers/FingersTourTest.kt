// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.fingers

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.bertlab.fluteassistant.domain.tour.TourStop
import hr.bertlab.fluteassistant.domain.tuner.FluteRange
import hr.bertlab.fluteassistant.ui.AppTab
import hr.bertlab.fluteassistant.ui.TourTestBase
import hr.bertlab.fluteassistant.ui.tour.TOUR_LIT_TAG
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The robot's tour of the Fingers tab: a letter is tapped, then the first chart is shown. */
@RunWith(AndroidJUnit4::class)
class FingersTourTest : TourTestBase() {

    @Test
    fun `a letter tapped moves on to the first chart, and the note stays`() {
        openApp(AppTab.FINGERS)
        val keys = placeOf(compose.onNodeWithTag("fingers_keys"))
        tapRobot()
        assertStop(TourStop.LETTERS)
        val lit = placeOf(compose.onNodeWithTag(TOUR_LIT_TAG))
        assertTrue(lit.contains(Offset(keys.left + keys.width * 0.5f, keys.center.y)))
        assertFalse("not ♯♭", lit.contains(Offset(keys.right - keys.width / 16, keys.center.y)))
        tapLight(x = 0.93f)
        assertEquals("B", 11, fingers.state.value.pitchClass)
        assertStop(TourStop.CHART)
        val row = placeOf(compose.onNodeWithTag(TOUR_LIT_TAG))
        tapLight()
        assertStop(null)
        assertTrue("the first row's", placeOf(compose.onAllNodesWithTag("fingers_row")[0]).contains(row.center))
        assertEquals(11, fingers.state.value.pitchClass)
        assertEquals("no tuner", FluteRange.DEFAULT_TARGET, tuner.state.value.targetMidi)
    }

    @Test
    fun `the letter already chosen will do`() {
        openApp(AppTab.FINGERS)
        tapRobot()
        tapLight(x = 0.07f)
        assertEquals(0, fingers.state.value.pitchClass)
        assertStop(TourStop.CHART)
    }

    @Test
    fun `a waiting sign is dropped first`() {
        openApp(AppTab.FINGERS)
        does(fingers::tapSign)
        tapRobot()
        assertFalse(fingers.state.value.signWaiting)
        assertStop(TourStop.LETTERS)
    }

    @Test
    fun `a screen reader can play it`() {
        openApp(AppTab.FINGERS)
        tapRobot()
        pressLight()
        assertStop(TourStop.CHART)
        pressLight()
        assertStop(null)
    }

    /** Two by two on its side, so ♯♭ stands in the light beside B. */
    @Test
    @Config(qualifiers = "w800dp-h360dp-land-420dpi")
    fun `on its side the sharp-flat key in the light does nothing`() {
        openApp(AppTab.FINGERS)
        tapRobot()
        touch { click(Offset(it.right - it.width * 0.25f, it.bottom - it.height * 0.12f)) }
        assertStop(TourStop.LETTERS)
        assertFalse(fingers.state.value.signWaiting)
        tapLight(x = 0.25f, y = 0.85f)
        assertEquals(11, fingers.state.value.pitchClass)
        assertStop(TourStop.CHART)
    }
}
