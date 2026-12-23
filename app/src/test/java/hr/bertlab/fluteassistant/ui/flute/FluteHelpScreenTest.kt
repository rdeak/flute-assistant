// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.edit.Part
import hr.bertlab.fluteassistant.domain.listen.PitchFrame
import hr.bertlab.fluteassistant.domain.listen.TestFrames.pitched
import hr.bertlab.fluteassistant.domain.listen.TestFrames.silent
import hr.bertlab.fluteassistant.domain.metronome.TempoBand
import hr.bertlab.fluteassistant.domain.metronome.tempoBand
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
import hr.bertlab.fluteassistant.ui.common.labelRes
import hr.bertlab.fluteassistant.ui.tour.TOUR_LIT_TAG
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

    /** Where [name] stands, under a tour too, which hides the screen from a screen reader. */
    private fun tag(name: String) = placeOf(compose.onNodeWithTag(name, useUnmergedTree = true))

    private fun writing(tune: Score = duet, part: Part = Part.FLUTE) {
        books.scores[0] = tune
        openApp(AppTab.FLUTE)
        does { flute.openWriting(part) }
        after(500)
    }

    /** The three stops of writing by a tap in the middle of each light: nothing is written, chosen or closed. */
    private fun walksWriting(part: Part) {
        writing(part = part)
        val before = state
        tapRobot()
        assertStop(TourStop.HOLD_KEY)
        val keys = placeOf(compose.onNodeWithTag(TOUR_LIT_TAG))
        assertTrue("the seven keys, not one", keys.width > tag(TOUR_TAG).width * 0.35f)
        tapLight()
        assertStop(TourStop.FIX_NOTE)
        assertOver(tag(FLUTE_STAGE_TAG))
        tapLight()
        assertStop(TourStop.WRITE_OK)
        tapLight()
        assertStop(null)
        assertEquals(before, state)
        assertEquals(FluteView.WRITING, state.view)
    }

    @Test
    fun `the robot in writing shows the keys, the lines and OK, and stays there`() = walksWriting(Part.FLUTE)

    @Test
    fun `the robot in the piano's writing shows the same three`() = walksWriting(Part.PIANO)

    @Test
    @Config(qualifiers = "w800dp-h360dp-land-420dpi")
    fun `the robot in writing on its side`() = walksWriting(Part.FLUTE)

    @Test
    @Config(qualifiers = "w320dp-h480dp-xhdpi")
    fun `the robot in writing where the screen scrolls`() = walksWriting(Part.FLUTE)

    @Test
    fun `an empty tune's writing goes from the keys to OK`() {
        writing(Score())
        tapRobot()
        assertStop(TourStop.HOLD_KEY)
        tapLight()
        assertStop(TourStop.WRITE_OK)
    }

    @Test
    fun `Back in writing's help closes the help and not writing`() {
        writing()
        tapRobot()
        back()
        assertStop(null)
        assertEquals(FluteView.WRITING, state.view)
        back()
        assertEquals(FluteView.FIRST, state.view)
    }

    /** Listen to me with a star under its first note. */
    private fun listening(marked: Boolean = true) {
        allowMicrophone()
        books.scores[0] = duet
        openApp(AppTab.FLUTE)
        does { flute.startListening() }
        if (marked) hears()
        assertEquals(marked, state.marks.isNotEmpty())
    }

    /** The count-in's silence, the first note on its beat, and the silence after it. */
    private fun hears() {
        val beat = 60_000.0 / metronome.state.value.config.bpm
        var ms = 0.0
        while (state.marks.isEmpty()) {
            val on = ms in 4 * beat..4 * beat + beat * 0.85
            compose.runOnUiThread { ear.frames.tryEmit(if (on) pitched(72) else silent) }
            ms += PitchFrame.DEFAULT_HOP_MS
            if ((ms / PitchFrame.DEFAULT_HOP_MS).toInt() % 20 == 0) after(1)
            check(ms < 20_000) { "no mark came" }
        }
    }

    @Test
    fun `the robot in Listen to me shows the lines and the stars, then the run counts in`() {
        listening()
        val starts = tick.started.size
        tapRobot()
        assertStop(TourStop.LAND)
        assertFalse("the tick is quiet", tick.playing)
        tapLight()
        assertStop(TourStop.MARKS)
        val row = placeOf(compose.onNodeWithTag(TOUR_LIT_TAG))
        val star = placeOf(compose.onAllNodesWithTag(MARK_ROW_TAG, useUnmergedTree = true).onFirst())
        assertTrue("$row is not round $star", row.top <= star.top && row.bottom >= star.bottom - 1)
        tapLight()
        assertStop(null)
        assertTrue(state.isListening && state.marks.isEmpty() && tick.playing)
        assertEquals(starts + 1, tick.started.size)
    }

    @Test
    fun `with no star yet the lines alone, and the cross and Back start the run again`() {
        listening(marked = false)
        for (leave in listOf(::closeTour, ::back, { tapLight() })) {
            val starts = tick.started.size
            tapRobot()
            assertStop(TourStop.LAND)
            leave()
            assertStop(null)
            assertTrue(state.isListening)
            assertEquals(starts + 1, tick.started.size)
        }
    }

    /** A drawer's one stop, lit round [tiles]; a tap in it opens nothing and the drawer stands. */
    private fun walksDrawer(drawer: FluteDrawer, stop: TourStop, tiles: () -> Rect) {
        books.scores[0] = duet
        openApp(AppTab.FLUTE)
        does { if (drawer == FluteDrawer.SLOTS) flute.openSlots() else flute.openLoad() }
        after(1000)
        val at = tiles()
        does { flute.dismissDrawer() }
        after(1000)
        compose.runOnUiThread { if (drawer == FluteDrawer.SLOTS) flute.openSlots() else flute.openLoad() }
        after(50)
        tapRobot() // while it still comes up
        assertStop(stop)
        after(1000)
        val lit = placeOf(compose.onNodeWithTag(TOUR_LIT_TAG))
        assertTrue("$lit is not over $at", lit.inflate(2f).let { it.top <= at.top && it.bottom >= at.bottom })
        val before = state
        val stored = books.scores.toList()
        tapLight(x = 0.25f)
        assertStop(null)
        assertEquals(before, state)
        assertEquals(drawer, state.drawer)
        assertEquals(stored, books.scores.toList())
        assertTrue("the phone is asked for nothing", asked.isEmpty())
        tapRobot()
        back()
        assertStop(null)
        assertEquals(drawer, state.drawer)
        back()
        assertEquals(null, state.drawer)
    }

    /** The six covers together. */
    private fun covers(): Rect {
        val all = compose.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
        val places = all.fetchSemanticsNodes().map { it.boundsInRoot }
        assertEquals(6, places.size)
        return Rect(places.minOf { it.left }, places.minOf { it.top }, places.maxOf { it.right }, places.maxOf { it.bottom })
    }

    private fun tiles() = placeOf(compose.onNodeWithText(word(R.string.flute_load_web)))

    @Test
    fun `the robot over the slot drawer`() = walksDrawer(FluteDrawer.SLOTS, TourStop.SIX_TUNES, ::covers)

    @Test
    fun `the robot over the Load drawer`() = walksDrawer(FluteDrawer.LOAD, TourStop.NEW_TUNES, ::tiles)

    @Test
    @Config(qualifiers = "w800dp-h360dp-land-420dpi")
    fun `the robot over the slot drawer on its side`() = walksDrawer(FluteDrawer.SLOTS, TourStop.SIX_TUNES, ::covers)

    @Test
    @Config(qualifiers = "w800dp-h360dp-land-420dpi")
    fun `the robot over the Load drawer on its side`() = walksDrawer(FluteDrawer.LOAD, TourStop.NEW_TUNES, ::tiles)

    private fun walksSpeed() {
        books.scores[0] = duet
        openApp(AppTab.FLUTE)
        does { flute.openSpeed() }
        after(500)
        val bpm = metronome.state.value.config.bpm
        tapRobot()
        assertStop(TourStop.RING)
        tapLight(y = 0.05f)
        assertStop(null)
        assertEquals(bpm, metronome.state.value.config.bpm)
        tapRobot()
        touch { swipe(it.centerLeft, it.centerRight, 300) } // a drag on the ring sets no speed
        assertStop(null)
        assertEquals(bpm, metronome.state.value.config.bpm)
        assertEquals(FluteView.SPEED, state.view)
    }

    @Test
    fun `the robot over the speed panel`() = walksSpeed()

    @Test
    @Config(qualifiers = "w800dp-h360dp-land-420dpi")
    fun `the robot over the speed panel on its side`() = walksSpeed()

    /** Two quick taps in the light: the second lands when the help is already gone. */
    private fun tapsTwice(at: Offset = placeOf(compose.onNodeWithTag(TOUR_LIT_TAG)).center) {
        repeat(2) {
            compose.onRoot().performTouchInput { click(at) }
            after(100)
        }
    }

    private fun nothingPressedUnder(stop: TourStop, open: () -> Unit, at: () -> Offset) {
        books.scores[0] = duet
        openApp(AppTab.FLUTE)
        does(open)
        after(1000)
        val before = state
        val bpm = metronome.state.value.config.bpm
        val control = at()
        tapRobot()
        assertStop(stop)
        tapsTwice(control)
        assertStop(null)
        after(1000)
        assertEquals(before, state)
        assertEquals(bpm, metronome.state.value.config.bpm)
        assertTrue(asked.isEmpty())
    }

    @Test
    fun `a double tap over the slots opens no other tune`() =
        nothingPressedUnder(TourStop.SIX_TUNES, { flute.openSlots() }) { covers().let { Offset(it.center.x, it.top + it.height / 4) } }

    @Test
    fun `a double tap over Load opens no picker`() =
        nothingPressedUnder(TourStop.NEW_TUNES, { flute.openLoad() }) { tiles().center }

    @Test
    fun `a double tap over the ring sets no speed`() =
        nothingPressedUnder(TourStop.RING, { flute.openSpeed() }) {
            placeOf(compose.onNodeWithContentDescription(word(TempoBand.entries.first().labelRes()))).center
        }

    @Test
    fun `a double tap on OK keeps writing open, and a tap a moment later closes it`() {
        writing()
        tapRobot()
        tapLight()
        tapLight()
        assertStop(TourStop.WRITE_OK)
        val ok = placeOf(compose.onNodeWithTag(TOUR_LIT_TAG)).center
        tapsTwice()
        assertEquals(FluteView.WRITING, state.view)
        after(500)
        compose.onRoot().performTouchInput { click(ok) }
        after(100)
        assertEquals(FluteView.FIRST, state.view)
    }

    @Test
    fun `a double tap on the flute's picture leaves it asleep`() {
        playing(duet)
        tapRobot()
        repeat(3) { tapLight() }
        assertStop(TourStop.FLUTE_NAP)
        tapsTwice()
        assertStop(null)
        assertTrue(state.fluteAsleep)
    }

    /** The tour of Tunes on to [SLOWER][TourStop.SLOWER], over a tune of the child's own. */
    private fun toSlowerFromHere() {
        tapRobot()
        tapLight(y = 0.8f)
        while (state.isPlaying) after(50)
        repeat(2) { tapLight(y = 0.3f) }
        assertStop(TourStop.HEAR_PART)
        tapLight(y = 0.8f)
        while (state.isPlaying) after(50)
        after(100)
        assertStop(TourStop.SLOWER)
    }

    /** The light is round the drum and its animal; a tap opens no speed panel and sets no speed. */
    private fun showsTheKnob() {
        books.scores[0] = duet
        openApp(AppTab.FLUTE)
        val name = compose.activity.getString(R.string.flute_speed_knob, word(tempoBand(metronome.state.value.config.bpm).labelRes()))
        val knob = placeOf(compose.onNodeWithContentDescription(name))
        toSlowerFromHere()
        val lit = placeOf(compose.onNodeWithTag(TOUR_LIT_TAG))
        val animal = StaffGeometry.KNOB_BADGE_OVERHANG * compose.density.density
        assertTrue("$lit is not round $knob", lit.left <= knob.left && lit.top <= knob.top && lit.right >= knob.right + animal && lit.bottom >= knob.bottom + animal)
        val bpm = metronome.state.value.config.bpm
        tapLight()
        assertStop(TourStop.CHANGE)
        assertEquals(FluteView.FIRST, state.view)
        assertEquals(bpm, metronome.state.value.config.bpm)
    }

    @Test
    fun `the tour shows where a tune is made slower`() = showsTheKnob()

    @Test
    @Config(qualifiers = "w800dp-h360dp-land-420dpi")
    fun `the tour shows it on its side`() = showsTheKnob()

    @Test
    @Config(qualifiers = "w320dp-h480dp-xhdpi")
    fun `the tour shows it where the screen scrolls`() = showsTheKnob()
}
