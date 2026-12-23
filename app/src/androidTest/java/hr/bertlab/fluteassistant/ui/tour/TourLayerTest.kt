// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.tour

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.bertlab.fluteassistant.domain.tour.Tour
import hr.bertlab.fluteassistant.domain.tour.TourKind
import hr.bertlab.fluteassistant.domain.tour.TourStop
import hr.bertlab.fluteassistant.ui.APP_LOCALES
import hr.bertlab.fluteassistant.ui.common.BackKey
import hr.bertlab.fluteassistant.ui.common.LocaleProvider
import hr.bertlab.fluteassistant.ui.common.UprightHost
import hr.bertlab.fluteassistant.ui.common.assertWhole
import hr.bertlab.fluteassistant.ui.common.change
import hr.bertlab.fluteassistant.ui.common.tourTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

/** The tour's layer over a screen: what a tap reaches, the ways out and the robot's words. */
@RunWith(AndroidJUnit4::class)
class TourLayerTest {

    @get:Rule
    val compose = createComposeRule()

    private val back = BackKey()
    private val events = mutableListOf<String>()
    private var tour by mutableStateOf<Tour?>(null)
    private var locale by mutableStateOf(Locale.ENGLISH)
    private var size by mutableStateOf(DpSize(360.dp, 640.dp))
    private var text by mutableStateOf(1f)
    private var sideways by mutableStateOf(false)
    private var litPlaced by mutableStateOf(true)

    private fun at(stop: TourStop): Tour {
        val kind = TourKind.entries.firstOrNull { stop in it.stops } ?: TourKind.TUNES
        return generateSequence(Tour(kind, first = kind == TourKind.TUNES)) { it.done(it.stop) }.first { it.stop == stop }
    }

    /** A screen with one lit button, 160 x 90 dp at 40, 300 (on its side at 240, 100), and one that is never lit, over it. */
    private fun show(stop: TourStop) {
        tour = at(stop)
        compose.setContent {
            LocaleProvider(locale) {
                UprightHost(size, text) {
                    TourStage(
                        tour = tour,
                        sideways = sideways,
                        onTap = { events += "tap $it" },
                        onReader = { events += "reader $it" },
                        onQuickTap = { events += "quick" },
                        onClose = { events += "close $it" },
                    ) {
                        back.Watch()
                        Box(Modifier.fillMaxSize()) {
                            Box(Modifier.offset(40.dp, 20.dp).size(160.dp, 60.dp).clickable { events += "other" })
                            if (litPlaced) {
                                val place = if (sideways) Modifier.offset(240.dp, 100.dp) else Modifier.offset(40.dp, 300.dp)
                                Box(place.size(160.dp, 90.dp).tourTarget(tour?.stop?.target ?: TourStop.HEAR.target).clickable { events += "lit" })
                            }
                            BasicText("under it all")
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    /** The forced size scales the density, so a point in the host's dp is found on the layer. */
    private fun touchLayer(x: Int, y: Int) {
        val layer = compose.onNodeWithTag(TOUR_TAG)
        layer.performTouchInput {
            click(Offset(x / size.width.value * width, y / size.height.value * height))
        }
        compose.waitForIdle()
    }

    @Test
    fun a_tap_in_the_light_is_the_lit_buttons_own() {
        show(TourStop.HEAR)
        touchLayer(120, 340)
        assertEquals(listOf("lit"), events)
    }

    @Test
    fun a_tap_beside_the_light_reaches_nothing() {
        show(TourStop.HEAR)
        touchLayer(120, 50)
        touchLayer(300, 340)
        touchLayer(120, 600)
        assertEquals(emptyList<String>(), events)
    }

    @Test
    fun a_stop_that_only_shows_takes_the_tap_itself() {
        show(TourStop.YOUR_TURN)
        touchLayer(120, 340)
        assertEquals(listOf("tap YOUR_TURN"), events)
    }

    @Test
    fun a_quick_tap_where_a_hold_is_asked_for_is_told() {
        show(TourStop.CHOOSE)
        touchLayer(120, 340)
        assertEquals(listOf("quick"), events - "lit")
    }

    @Test
    fun the_cross_and_back_close_it() {
        show(TourStop.HEAR)
        compose.onNodeWithContentDescription("Close the tour").performClick()
        back.press(compose)
        assertEquals(listOf("close X", "close BACK"), events)
        compose.change { tour = null }
        assertTrue("no tour: Back is the phone's", !back.taken(compose))
    }

    @Test
    fun at_the_robot_a_tap_anywhere_ends_it() {
        show(TourStop.HELP)
        compose.onNodeWithContentDescription("Close the tour").assertDoesNotExist()
        compose.onNodeWithTag(TOUR_ROBOT_TAG, useUnmergedTree = true).assertDoesNotExist()
        touchLayer(120, 50)
        assertEquals("the bubble was just shown", emptyList<String>(), events)
        compose.mainClock.advanceTimeBy(700)
        touchLayer(120, 50)
        touchLayer(300, 600)
        back.press(compose)
        assertEquals(listOf("tap HELP", "tap HELP", "close BACK"), events)
    }

    @Test
    fun a_part_not_there_yet_leaves_the_words_and_the_way_out() {
        litPlaced = false
        show(TourStop.HEAR)
        compose.onNodeWithText("Tap and wake up the star!", useUnmergedTree = true).assertIsDisplayed()
        touchLayer(120, 340)
        assertEquals(emptyList<String>(), events)
        compose.onNodeWithContentDescription("Close the tour").performClick()
        assertEquals(listOf("close X"), events)
    }

    @Test
    fun a_screen_reader_has_the_lit_part_the_line_and_the_cross_alone() {
        show(TourStop.HEAR)
        compose.onNodeWithText("under it all").assertDoesNotExist()
        compose.onNodeWithTag(TOUR_LIT_TAG).assertHasClickAction().performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf("reader HEAR"), events)
        compose.change { tour = at(TourStop.LISTEN) }
        compose.onNodeWithTag(TOUR_LIT_TAG).assertDoesNotExist()
        compose.change { tour = null }
        compose.onNodeWithText("under it all").assertExists()
    }

    /** Every line whole, and clear of the lit part and the window's edge, in each language on each window at each text size. */
    @Test
    fun every_line_is_whole_and_clear_of_the_light() {
        show(TourStop.HEAR)
        val misses = mutableListOf<String>()
        val upright = listOf(DpSize(360.dp, 640.dp), DpSize(412.dp, 915.dp)).map { it to false }
        val turned = listOf(DpSize(640.dp, 360.dp), DpSize(915.dp, 411.dp)).map { it to true }
        for ((window, side) in upright + turned) for (scale in listOf(1f, 2f)) for (language in APP_LOCALES) for (stop in TourStop.entries) {
            compose.change {
                size = window
                sideways = side
                text = scale
                locale = language
                tour = at(stop)
            }
            val case = "$stop ${language.language} $window x$scale"
            runCatching {
                assertWhole(case, compose.onNodeWithTag(TOUR_LINE_TAG, useUnmergedTree = true))
                val say = compose.onNodeWithTag(TOUR_SAY_TAG, useUnmergedTree = true).getUnclippedBoundsInRoot()
                val root = compose.onNodeWithTag(TOUR_TAG).getUnclippedBoundsInRoot()
                val unit = root.width / window.width
                val left = root.left + (if (side) 240.dp else 40.dp) * unit
                val top = root.top + (if (side) 100.dp else 300.dp) * unit
                val apart = say.right <= left || say.left >= left + 160.dp * unit || say.bottom <= top || say.top >= top + 90.dp * unit
                assertTrue("over the light: $say", apart)
                assertTrue("off the window: $say in $root", say.left >= root.left && say.top >= root.top && say.right <= root.right && say.bottom <= root.bottom)
            }.onFailure { misses += "$case: ${it.message}" }
        }
        assertTrue("${misses.size} misses:\n${misses.take(12).joinToString("\n")}", misses.isEmpty())
    }
}
