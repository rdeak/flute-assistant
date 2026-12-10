// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.bertlab.fluteassistant.domain.edit.HoldLength
import hr.bertlab.fluteassistant.domain.edit.Part
import hr.bertlab.fluteassistant.domain.flute.Listening
import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import hr.bertlab.fluteassistant.domain.perform.Performance
import hr.bertlab.fluteassistant.domain.score.Hand
import hr.bertlab.fluteassistant.domain.score.PianoNote
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.note
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.ui.common.LocaleProvider
import hr.bertlab.fluteassistant.ui.common.SidewaysHost
import hr.bertlab.fluteassistant.ui.metronome.MetronomeUiState
import java.util.Locale
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The 🪈 | 🎹 toggle on the writing stage (spec `2026-12-08-flute-piano-design.md`, "Writing it (stage 2)"). */
@RunWith(AndroidJUnit4::class)
class PartToggleTest {

    @get:Rule
    val compose = createComposeRule()

    private val chosen = mutableListOf<Part>()

    private val tune = score(listOf(67, 69, 71, 72).map { note(it, HoldLength.QUARTER) })

    private fun content(state: FluteUiState): @Composable () -> Unit = {
        LocaleProvider(Locale.ENGLISH) {
            FluteContent(
                state = state.onWritingScreen().ticked(),
                metronome = MetronomeUiState(config = MetronomeConfig(bpm = 100, timeSignature = state.score.time)),
                actions = FluteActions(onPart = { chosen += it }),
            )
        }
    }

    private fun show(state: FluteUiState = FluteUiState(score = tune), width: Int = 412, height: Int = 653, fontScale: Float = 1f) {
        val screen = content(state)
        compose.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(DpSize(width.dp, 900.dp)) then DeviceConfigurationOverride.FontScale(fontScale),
            ) { Box(Modifier.wrapContentHeight(Alignment.Top).height(height.dp)) { screen() } }
        }
    }

    private fun bounds(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true).getUnclippedBoundsInRoot()

    private fun assertNear(what: String, expected: androidx.compose.ui.unit.Dp, actual: androidx.compose.ui.unit.Dp) =
        assertTrue("$what: expected $expected, was $actual", abs((expected - actual).value) <= 0.5f)

    /**
     * Upright, since 2026-12-10, the toggle stands at the start of the writing screen's top row, left of ✓ OK, over the
     * stage with its shadow.
     */
    private fun assertOnTopRow() {
        val stage = bounds(FLUTE_STAGE_TAG)
        val toggle = bounds(PART_TOGGLE_TAG)
        val ok = compose.onNodeWithContentDescription("Done writing").getUnclippedBoundsInRoot()
        assertNear("left", 20.dp, toggle.left)
        assertTrue("the toggle $toggle left of OK $ok", toggle.right <= ok.left)
        assertTrue("the toggle $toggle and its shadow over the stage $stage", toggle.bottom + 4.dp <= stage.top)
    }

    /** On its side the toggle stands 10 dp over the stage's content and 6 dp in from its right edge. */
    private fun assertInCorner() {
        val stage = bounds(FLUTE_STAGE_TAG)
        val toggle = bounds(PART_TOGGLE_TAG)
        assertNear("top", stage.top + 16.dp - 10.dp, toggle.top)
        assertNear("right", stage.right - 16.dp - 6.dp, toggle.right)
    }

    @Test
    fun the_toggle_stands_at_the_start_of_the_writing_screens_top_row_the_flute_chosen() {
        show()
        assertOnTopRow()
        compose.onNodeWithContentDescription("Write the flute").assertIsSelected()
        compose.onNodeWithContentDescription("Write the piano").assertIsNotSelected()
    }

    @Test
    fun a_tap_on_the_piano_calls_onPart_PIANO() {
        show()
        compose.onNodeWithContentDescription("Write the piano").performClick()
        assertEquals(listOf(Part.PIANO), chosen)
    }

    @Test
    fun with_the_piano_chosen_its_picture_is_the_selected_one() {
        show(FluteUiState(score = tune, writing = Part.PIANO))
        compose.onNodeWithContentDescription("Write the piano").assertIsSelected()
        compose.onNodeWithContentDescription("Write the flute").assertIsNotSelected()
    }

    @Test
    fun a_screen_reader_hears_two_buttons() {
        show()
        for (name in listOf("Write the flute", "Write the piano")) {
            val node = compose.onNodeWithContentDescription(name).fetchSemanticsNode()
            assertEquals(Role.Button, node.config.getOrNull(SemanticsProperties.Role))
        }
    }

    @Test
    fun each_picture_takes_48_dp_of_height_to_the_finger() {
        show()
        for (name in listOf("Write the flute", "Write the piano")) {
            val cell = compose.onNodeWithContentDescription(name).getUnclippedBoundsInRoot()
            assertTrue("$name: ${cell.bottom - cell.top}", cell.bottom - cell.top >= 48.dp - 0.5.dp)
            assertTrue("$name: ${cell.right - cell.left}", cell.right - cell.left >= 62.dp - 0.5.dp)
        }
    }

    @Test
    fun the_toggle_keeps_clear_of_ok_at_360_dp_wide_and_at_twice_the_text() {
        // The knob it kept clear of until 2026-12-10 is the first screen's now; OK stands beside it.
        show(width = 360, height = 602, fontScale = 2f)
        compose.onNodeWithContentDescription("Speed: Rabbit, tap to change").assertDoesNotExist()
        assertOnTopRow()
    }

    private fun assertNoToggle(state: FluteUiState) {
        show(state)
        compose.onNodeWithTag(PART_TOGGLE_TAG, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun no_toggle_while_Play_runs() = assertNoToggle(FluteUiState(score = tune, playing = Playing(1)))

    @Test
    fun no_toggle_while_Listen_to_me_runs() = assertNoToggle(FluteUiState(score = tune, listening = Listening(index = 1)))

    @Test
    fun no_toggle_in_a_duet() {
        val piano = PianoPart.of(listOf(PianoNote(Pitch.of(48), PianoTime.ZERO, PianoTime(PianoTime.PER_QUARTER * 4), Hand.LOWER)))
        val duet = tune.copy(piano = piano)
        assertNoToggle(FluteUiState(score = duet, playing = Playing(1), playScore = Performance.scoreToPlay(duet).takeIf { it != duet }, pianoStep = 0))
    }

    @Test
    fun on_its_side_the_toggle_stands_at_the_cards_top_right() {
        val screen = content(FluteUiState(score = tune))
        compose.setContent { SidewaysHost(width = 640, height = 360, content = screen) }
        assertInCorner()
        compose.onNodeWithContentDescription("Write the flute").assertIsSelected()
    }
}
