// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import android.Manifest
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.notes.KeyScale
import hr.bertlab.fluteassistant.domain.notes.NotesGame
import hr.bertlab.fluteassistant.domain.notes.NotesRound
import hr.bertlab.fluteassistant.domain.notes.ScaleKey
import hr.bertlab.fluteassistant.domain.notes.ScaleKind
import hr.bertlab.fluteassistant.domain.tour.TourStop
import hr.bertlab.fluteassistant.ui.AppTab
import hr.bertlab.fluteassistant.ui.TourTestBase
import hr.bertlab.fluteassistant.ui.common.assertWhole
import hr.bertlab.fluteassistant.ui.tour.TOUR_LINE_TAG
import hr.bertlab.fluteassistant.ui.tour.TOUR_LIT_TAG
import hr.bertlab.fluteassistant.ui.tour.TOUR_SAY_TAG
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The robot on the notes tab: what it shows on the grid, in a game, on the scales game's pages and on the microphone card. */
@RunWith(AndroidJUnit4::class)
class NotesTourTest : TourTestBase() {

    private fun openGame(game: NotesGame) = does { notes.openGame(game) }

    private fun tile(id: Int): Rect = placeOf(compose.onNodeWithText(word(id)))

    private fun around(a: Rect, b: Rect) = Rect(minOf(a.left, b.left), minOf(a.top, b.top), maxOf(a.right, b.right), maxOf(a.bottom, b.bottom))

    private fun checkGrid() {
        openApp(AppTab.NOTES)
        val byFinger = around(tile(R.string.find_note), tile(R.string.hear_game))
        val byFlute = around(tile(R.string.hold_game), tile(R.string.scales_game))
        tapRobot()
        assertStop(TourStop.BY_FINGER)
        assertLit(byFinger)
        tapLight(x = 0.25f)
        assertStop(TourStop.BY_FLUTE)
        assertLit(byFlute)
        tapLight(x = 0.25f)
        assertStop(null)
        assertFalse("no game opens", notes.state.value.gameOpen)
    }

    @Test
    fun `the grid's two pairs`() = checkGrid()

    @Test
    @Config(qualifiers = "w800dp-h360dp-land-420dpi")
    fun `the grid's two pairs on its side`() = checkGrid()

    @Test
    fun `in a game its line is lit and the round is as it was`() {
        allowMicrophone()
        openApp(AppTab.NOTES)
        for (game in NotesGame.entries) {
            openGame(game)
            if (game == NotesGame.SCALES) {
                does { notes.openScalePage(ScaleKind.SCALE) }
                does { notes.playScale(KeyScale(ScaleKey.G_MAJOR)) }
            }
            after(3000) // Hear's phrase
            val before = Triple(notes.state.value, notes.hold.value.round, notes.scales.value.round)
            tapRobot()
            assertStop(TourStop.GAME_LINE)
            tapLight()
            assertStop(null)
            assertEquals("$game", before, Triple(notes.state.value, notes.hold.value.round, notes.scales.value.round))
            does { notes.closeGame("test") }
        }
    }

    @Test
    fun `the note picker closes first`() {
        openApp(AppTab.NOTES)
        openGame(NotesGame.FIND)
        val line = placeOf(compose.onNodeWithText(word(R.string.notes_placing)))
        compose.onNodeWithContentDescription(word(R.string.choose_notes)).performTouchInput { click() }
        after(100)
        val title = compose.onNodeWithText(word(R.string.choose_notes_title))
        title.assertExists()
        tapRobot()
        assertStop(TourStop.GAME_LINE)
        assertLit(line)
        tapLight()
        assertStop(null)
        title.assertDoesNotExist()
    }

    private fun playOut() {
        var asked = 0
        while (!notes.state.value.roundOver) {
            check(++asked < 40) { "the round never ended" }
            does { notes.onNoteTapped(notes.state.value.currentMidi) }
            after(1500)
        }
    }

    @Test
    fun `a finished round goes to the grid and its tour`() {
        openApp(AppTab.NOTES)
        openGame(NotesGame.FIND)
        playOut()
        tapRobot()
        assertFalse(notes.state.value.gameOpen)
        assertStop(TourStop.BY_FINGER)
    }

    @Test
    fun `a round that ends under the robot ends its tour`() {
        openApp(AppTab.NOTES)
        openGame(NotesGame.FIND)
        repeat(NotesRound.ROUND_LENGTH) { answered ->
            if (answered > 0) after(1500)
            does { notes.onNoteTapped(notes.state.value.currentMidi) }
        }
        assertFalse(notes.state.value.roundOver)
        tapRobot()
        assertStop(TourStop.GAME_LINE)
        after(3000)
        assertTrue(notes.state.value.roundOver)
        assertStop(null)
    }

    @Test
    fun `the microphone card of both games`() {
        openApp(AppTab.NOTES)
        openGame(NotesGame.HOLD)
        val yes = placeOf(compose.onNodeWithText(word(R.string.allow_microphone)))
        tapRobot()
        assertStop(TourStop.LET_ME_HEAR)
        assertLit(yes)
        tapLight()
        assertStop(null)
        assertEquals(listOf<Any?>(Manifest.permission.RECORD_AUDIO), asked)
        openGame(NotesGame.SCALES)
        does { notes.openScalePage(ScaleKind.SCALE) }
        does { notes.playScale(KeyScale(ScaleKey.G_MAJOR)) }
        tapRobot()
        assertStop(TourStop.LET_ME_HEAR)
    }

    @Test
    fun `the microphone allowed meanwhile ends the card's tour`() {
        openApp(AppTab.NOTES)
        openGame(NotesGame.HOLD)
        tapRobot()
        assertStop(TourStop.LET_ME_HEAR)
        allowMicrophone()
        does { notes.onHoldPermission(true) }
        assertStop(null)
    }

    @Test
    fun `the scales game's pictures and stickers are shown and start nothing`() {
        openApp(AppTab.NOTES)
        openGame(NotesGame.SCALES)
        after(1000)
        for (page in listOf(null, ScaleKind.SCALE)) {
            if (page != null) does { notes.openScalePage(page) }
            after(1000)
            tapRobot()
            assertStop(TourStop.PICK_ONE)
            tapLight(x = 0.25f, y = 0.25f)
            assertStop(null)
            assertEquals(page, notes.scales.value.page)
            assertFalse(notes.scales.value.playing)
        }
    }

    /** The four pictures fill a small phone: the robot stands in the title's row then, and never squeezed to nothing (it was). */
    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun `the robot has its room on a small phone too`() {
        openApp(AppTab.NOTES)
        openGame(NotesGame.SCALES)
        after(1000)
        tapRobot()
        val say = placeOf(compose.onNodeWithTag(TOUR_SAY_TAG, useUnmergedTree = true))
        val lit = placeOf(compose.onNodeWithTag(TOUR_LIT_TAG))
        val dp = compose.density.density
        assertTrue("$say", say.width > 200 * dp && say.height >= 48 * dp)
        assertFalse("$say over $lit", say.overlaps(lit))
        assertFalse(say.overlaps(placeOf(compose.onNodeWithContentDescription(word(R.string.tour_close)))))
    }

    /** That row takes one line of words, so the long languages keep theirs short (German and French were cut, 2026-12-23). */
    @Test
    @Config(qualifiers = "de-w360dp-h640dp-xhdpi")
    fun `its line is whole there in German`() = assertPickOneWhole()

    @Test
    @Config(qualifiers = "fr-w360dp-h640dp-xhdpi")
    fun `its line is whole there in French`() = assertPickOneWhole()

    // On its side the words stand in a narrow column by the pictures, where a word was broken in its middle ("Dodi", "rni").
    @Test
    @Config(qualifiers = "w640dp-h360dp-land-xhdpi")
    fun `no word is broken beside the pictures in English`() = assertPickOneWhole()

    @Test
    @Config(qualifiers = "hr-w640dp-h360dp-land-xhdpi")
    fun `no word is broken beside the pictures in Croatian`() = assertPickOneWhole()

    @Test
    @Config(qualifiers = "de-w640dp-h360dp-land-xhdpi")
    fun `no word is broken beside the pictures in German`() = assertPickOneWhole()

    @Test
    @Config(qualifiers = "es-w640dp-h360dp-land-xhdpi")
    fun `no word is broken beside the pictures in Spanish`() = assertPickOneWhole()

    @Test
    @Config(qualifiers = "it-w640dp-h360dp-land-xhdpi")
    fun `no word is broken beside the pictures in Italian`() = assertPickOneWhole()

    @Test
    @Config(qualifiers = "fr-w640dp-h360dp-land-xhdpi")
    fun `no word is broken beside the pictures in French`() = assertPickOneWhole()

    private fun assertPickOneWhole() {
        openApp(AppTab.NOTES)
        openGame(NotesGame.SCALES)
        after(1000)
        tapRobot()
        assertStop(TourStop.PICK_ONE)
        assertWhole("${compose.activity.resources.configuration.locales}", compose.onNodeWithTag(TOUR_LINE_TAG, useUnmergedTree = true))
    }
}
