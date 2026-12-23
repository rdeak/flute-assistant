// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.bertlab.fluteassistant.domain.edit.Part
import hr.bertlab.fluteassistant.domain.score.Hand
import hr.bertlab.fluteassistant.domain.score.PianoNote
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.domain.tour.TourStop
import hr.bertlab.fluteassistant.ui.AppTab
import hr.bertlab.fluteassistant.ui.TourTestBase
import hr.bertlab.fluteassistant.ui.tour.TOUR_TAG
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The robot tapped in an open view of Tunes, the whole app touched by coordinates (spec `2026-12-23-robot-help-per-view-design.md`). */
@RunWith(AndroidJUnit4::class)
class FluteHelpScreenTest : TourTestBase() {

    private val piano = PianoPart.of((0..7).map { PianoNote(Pitch.of(48 + it % 3), PianoTime(48 * it), PianoTime(48), Hand.LOWER) })
    private val solo = score(n(72, 4), n(74, 4), n(76, 4), n(77, 4), n(76, 4), n(74, 4), n(72, 8))
    private val duet = solo.copy(piano = piano)

    private val state get() = flute.state.value

    /** The app on [tune] with Play past its count-in. */
    private fun playing(tune: Score, open: Boolean = false) {
        books.scores[0] = tune
        openApp(AppTab.FLUTE)
        if (open) does { flute.openPiano() }
        does { flute.togglePlayback() }
        while (state.playing?.stone != null) after(50)
    }

    private fun corner(part: Part) = placeOf(compose.onNodeWithTag(if (part == Part.FLUTE) FLUTE_CORNER_TAG else PIANO_CORNER_TAG))

    private fun back() = does { compose.activity.onBackPressedDispatcher.onBackPressed() }

    private fun assertOwnTunePlays(tune: Score) {
        assertTrue(state.isPlaying)
        assertEquals(tune.line.items, state.score.line.items)
        assertEquals(tune.piano, state.score.piano)
    }

    /** The four stops by the child's own finger. */
    private fun walksByFinger(open: Boolean) {
        playing(duet, open)
        val lines = placeOf(compose.onNodeWithTag(FIRST_FLUTE_TAG))
        val pianoKey = corner(Part.PIANO)
        val fluteKey = corner(Part.FLUTE)
        tapRobot()
        assertStop(TourStop.FOLLOW)
        assertOwnTunePlays(duet)
        assertOver(lines)
        tapLight()
        assertStop(TourStop.PIANO_NAP)
        assertLit(pianoKey)
        assertFalse(state.pianoAsleep)
        tapLight()
        assertTrue(state.pianoAsleep)
        assertStop(TourStop.PIANO_WAKE)
        assertLit(pianoKey)
        tapLight()
        assertFalse(state.pianoAsleep)
        assertStop(TourStop.FLUTE_NAP)
        assertLit(fluteKey)
        tapLight()
        assertStop(null)
        assertTrue(state.fluteAsleep)
        assertOwnTunePlays(duet)
    }

    @Test
    fun `a finger walks Play's help, the piano folded`() = walksByFinger(open = false)

    @Test
    fun `a finger walks Play's help, the piano open`() = walksByFinger(open = true)

    @Test
    @Config(qualifiers = "w800dp-h360dp-land-420dpi")
    fun `a finger walks Play's help on its side, the piano folded`() = walksByFinger(open = false)

    @Test
    @Config(qualifiers = "w800dp-h360dp-land-420dpi")
    fun `a finger walks Play's help on its side, the piano open`() = walksByFinger(open = true)

    @Test
    fun `at the piano's picture nothing else takes a tap, and a double tap goes on to the flute's`() {
        playing(duet)
        val fluteKey = corner(Part.FLUTE)
        val stop = placeOf(compose.onNodeWithTag(FIRST_FLUTE_TAG)).let { Offset(it.center.x, compose.activity.window.decorView.height - it.top) }
        tapRobot()
        tapLight()
        assertStop(TourStop.PIANO_NAP)
        for (at in listOf(fluteKey.center, stop)) {
            compose.onNodeWithTag(TOUR_TAG).performTouchInput { click(at) }
            after(100)
        }
        assertStop(TourStop.PIANO_NAP)
        assertTrue(state.isPlaying && !state.fluteAsleep)
        touch { doubleClick(it.center) }
        assertStop(TourStop.FLUTE_NAP)
        assertFalse(state.pianoAsleep)
    }

    @Test
    fun `a screen reader's press alone walks it`() {
        playing(duet)
        tapRobot()
        for (stop in listOf(TourStop.FOLLOW, TourStop.PIANO_NAP, TourStop.PIANO_WAKE, TourStop.FLUTE_NAP)) {
            assertStop(stop)
            pressLight()
        }
        assertStop(null)
        assertTrue(state.fluteAsleep && !state.pianoAsleep && state.isPlaying)
    }

    @Test
    fun `a tune with no piano has the lines alone`() {
        playing(solo)
        tapRobot()
        assertStop(TourStop.FOLLOW)
        tapLight()
        assertStop(null)
        assertOwnTunePlays(solo)
    }

    @Test
    fun `a piano alone has no flute to put to sleep`() {
        playing(Score().copy(piano = piano))
        tapRobot()
        tapLight()
        tapLight()
        assertStop(TourStop.PIANO_WAKE)
        tapLight()
        assertStop(null)
        assertFalse(state.pianoAsleep)
    }

    @Test
    fun `the cross and Back leave the tune playing at every stop`() {
        playing(duet)
        for (leave in listOf(::closeTour, ::back)) for (taps in 0..3) {
            tapRobot()
            repeat(taps) { tapLight() }
            assertStop(listOf(TourStop.FOLLOW, TourStop.PIANO_NAP, TourStop.PIANO_WAKE, TourStop.FLUTE_NAP)[taps])
            leave()
            assertStop(null)
            assertOwnTunePlays(duet)
        }
    }

    @Test
    fun `Play stopped from outside ends the help`() {
        playing(duet)
        tapRobot()
        tapLight()
        does { flute.leaveTab() }
        after(200)
        assertStop(null)
    }

    @Test
    fun `the first screen's robot and a clear drawer's play the tour of Tunes`() {
        books.scores[0] = duet
        openApp(AppTab.FLUTE)
        tapRobot()
        assertStop(TourStop.HEAR)
        closeTour()
        does { flute.askClear(ClearWhat.ALL) }
        tapRobot()
        assertStop(TourStop.HEAR)
        closeTour()
        assertEquals(duet.line.items, state.score.line.items)
    }
}
