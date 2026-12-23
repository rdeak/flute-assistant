// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.metronome

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.audio.metronome.BeatEvent
import hr.bertlab.fluteassistant.audio.metronome.ClickEvent
import hr.bertlab.fluteassistant.domain.flute.Opened
import hr.bertlab.fluteassistant.domain.metronome.BeatStrength
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.domain.tour.TourStop
import hr.bertlab.fluteassistant.ui.AppTab
import hr.bertlab.fluteassistant.ui.TourTestBase
import hr.bertlab.fluteassistant.ui.tour.TOUR_LIT_TAG
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** The robot's tour of the metronome: the ring, then one bar of the beat, and nothing of it kept. */
@RunWith(AndroidJUnit4::class)
class MetronomeTourTest : TourTestBase() {

    private val bpm get() = metronome.state.value.config.bpm

    private fun openOnMetronome() {
        settings.config = settings.config.withBpm(90)
        openApp(AppTab.METRONOME)
    }

    /** A finger along the ring's right edge, down: faster. */
    private fun slide(steps: Int = 4) = touch { lit ->
        down(Offset(lit.right - lit.width * 0.12f, lit.center.y))
        repeat(steps) { moveBy(Offset(0f, lit.height * 0.05f)) }
        up()
    }

    private fun toBeat() {
        tapRobot()
        slide()
        after(800)
        assertStop(TourStop.BEAT)
    }

    private fun clicks(count: Int) = repeat(count) {
        player.events.tryEmit(BeatEvent(ClickEvent(frame = 0, strength = BeatStrength.WEAK, beatIndex = it % 4, barIndex = 0), System.nanoTime(), player.lastSession))
        after(50)
    }

    @Test
    fun `the ring is lit, and the speed moved is what goes on`() {
        openOnMetronome()
        val ring = placeOf(compose.onNodeWithContentDescription(word(R.string.tempo_dial)))
        tapRobot()
        assertStop(TourStop.SPEED)
        assertLit(ring)
        after(3000)
        assertStop(TourStop.SPEED)
        slide()
        assertNotEquals(90, bpm)
        after(400)
        assertStop(TourStop.SPEED)
        after(400)
        assertStop(TourStop.BEAT)
    }

    @Test
    fun `Play plays one bar, and the speed is as it was`() {
        openOnMetronome()
        val play = placeOf(compose.onNodeWithText(word(R.string.play)))
        toBeat()
        assertTrue(placeOf(compose.onNodeWithTag(TOUR_LIT_TAG)).contains(play.center))
        tapLight(x = 0.8f)
        assertTrue(player.playing)
        clicks(4)
        assertStop(TourStop.BEAT)
        tapLight(x = 0.8f)
        assertTrue("a second tap does not stop it", player.playing)
        assertEquals("nor start it again", 1, player.attempts)
        clicks(1)
        assertStop(null)
        assertFalse(player.playing)
        assertEquals(90, bpm)
        assertEquals("never stored", 90, settings.config.bpm)
        assertEquals("the phone's question waits for the child's own Play", emptyList<Any?>(), asked)
        does(metronome::togglePlayback)
        assertEquals(1, asked.size)
    }

    @Test
    fun `nothing of it is stored while it stands`() {
        openOnMetronome()
        toBeat()
        assertNotEquals(90, bpm)
        assertEquals(90, settings.config.bpm)
    }

    @Test
    fun `the cross stops the beat and puts the speed back`() {
        openOnMetronome()
        toBeat()
        tapLight(x = 0.8f)
        closeTour()
        assertStop(null)
        assertFalse(player.playing)
        assertEquals(90, bpm)
        does { metronome.setBpm(70) }
        assertEquals("the child's own change is kept again", 70, settings.config.bpm)
    }

    @Test
    fun `a metronome that ticks is stopped first`() {
        openOnMetronome()
        does(metronome::togglePlayback)
        tapRobot()
        assertStop(TourStop.SPEED)
        assertFalse(player.playing)
    }

    @Test
    fun `a sound the phone refuses ends it`() {
        openOnMetronome()
        toBeat()
        player.refuseStart = true
        tapLight(x = 0.8f)
        assertStop(null)
        assertEquals(90, bpm)
        val told = compose.onNodeWithText(word(R.string.msg_audio_unavailable))
        told.assertIsDisplayed()
        after(6000) // gone before the test ends: a message still up kept the next class's system bars hidden (SystemBarsTest)
        told.assertDoesNotExist()
    }

    @Test
    fun `a beat the phone cuts short ends it`() {
        openOnMetronome()
        toBeat()
        tapLight(x = 0.8f)
        clicks(2)
        does(player::simulateEngineStop)
        assertStop(null)
    }

    @Test
    fun `an open tempo wheel is closed first`() {
        openOnMetronome()
        compose.onNodeWithContentDescription(word(R.string.tempo_dial)).performTouchInput { click() }
        after(100)
        val wheel = compose.onNodeWithContentDescription(word(R.string.tempo_wheel))
        wheel.assertExists()
        tapRobot()
        closeTour()
        wheel.assertDoesNotExist()
    }

    @Test
    fun `a tempo wheel opened in the light closes with the tour`() {
        openOnMetronome()
        tapRobot()
        tapLight() // the number
        closeTour()
        compose.onNodeWithContentDescription(word(R.string.tempo_wheel)).assertDoesNotExist()
    }

    @Test
    fun `a file ends it and its own speed stands`() {
        openOnMetronome()
        toBeat()
        val file = score(n(67, 4), n(69, 4), tempo = 60)
        does { inbox.offer(Opened.Tune(file)) }
        after(200)
        assertStop(null)
        assertEquals(60, bpm)
        assertEquals(60, settings.config.bpm)
        assertEquals(file, books.scores[0])
    }

    @Test
    fun `a screen reader can play it`() {
        openOnMetronome()
        tapRobot()
        pressLight()
        after(800)
        assertStop(TourStop.BEAT)
        pressLight()
        clicks(5)
        assertStop(null)
        assertEquals(90, bpm)
    }
}
