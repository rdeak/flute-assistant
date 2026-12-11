// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.bertlab.fluteassistant.domain.edit.HoldLength
import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import hr.bertlab.fluteassistant.domain.score.note
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.ui.common.LocaleProvider
import hr.bertlab.fluteassistant.ui.common.TabletGeometry
import hr.bertlab.fluteassistant.ui.common.TabletHost
import hr.bertlab.fluteassistant.ui.common.TabletSize
import hr.bertlab.fluteassistant.ui.common.assertNear
import hr.bertlab.fluteassistant.ui.common.bounds
import hr.bertlab.fluteassistant.ui.metronome.MetronomeUiState
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

/**
 * The two things the flute adjusts on top of a tablet's zoom (spec `2026-11-06-tablet-design.md`):
 * taller keys upright, and sideways a narrower column of keys beside a smaller resting staff. Sizes
 * are logical, as the layout has them; `TabletHost` forces the area.
 */
@RunWith(AndroidJUnit4::class)
class FluteTabletTest {

    @get:Rule
    val compose = createComposeRule()

    private var size by mutableStateOf(TabletSize.TEN_UPRIGHT)
    private var state by mutableStateOf(FluteUiState())

    private val twoNotes = listOf(note(60, HoldLength.QUARTER), note(67, HoldLength.QUARTER))

    /** Shows [initial] on [view]: the writing screen by default, where the keys are (since 2026-12-10). */
    private fun show(first: TabletSize, initial: FluteUiState = FluteUiState(score = score(twoNotes)), view: FluteView = FluteView.WRITING) {
        size = first
        state = initial.copy(view = view)
        val metronome = MetronomeUiState(config = MetronomeConfig(bpm = 120))
        compose.setContent {
            LocaleProvider(Locale.ENGLISH) {
                TabletHost(size) {
                    FluteContent(
                        state = state,
                        metronome = metronome,
                        actions = FluteActions(),
                    )
                }
            }
        }
    }

    private fun on(each: TabletSize) {
        compose.runOnIdle { size = each }
        compose.waitForIdle()
    }

    private fun key(name: String) = compose.onNodeWithContentDescription(name)
    private fun book() = compose.onNodeWithContentDescription("Book: Lollipop, tap to choose another")
    private fun staff() = compose.onNodeWithContentDescription("Your tune, 2 notes")
    /** `TabletHost`'s forced size rounds the density down, which leaves sizes a dp or two off the ones asked for. */
    private fun assertNear(what: String, expected: Dp, actual: Dp, tolerance: Float = TOLERANCE): Unit =
        hr.bertlab.fluteassistant.ui.common.assertNear("$size: $what", expected, actual, tolerance)

    /**
     * Since stage 4 of the redesign (2026-12-11; spec "Tablets"): the letter keys take what the writing screen leaves, as on a
     * phone, but are never taller than twice their width; the pills are 48, and the tools keep their 72 and a letter key's
     * width (spec "The tools: at least today's height"; the stage's review). Both tablets reach the cap. Until then both rows
     * grew together to 72 (`TabletGeometry.uprightKeyHeight`).
     */
    @Test
    fun on_a_tablet_a_letter_key_is_never_taller_than_twice_its_width() {
        show(TabletSize.TEN_UPRIGHT)
        for (each in listOf(TabletSize.TEN_UPRIGHT, TabletSize.EIGHT_UPRIGHT)) {
            on(each)
            val c4 = bounds(key("C4"))
            assertNear("C4 twice its width tall", (c4.right - c4.left) * 2, c4.bottom - c4.top)
            val rest = bounds(key("Rest"))
            assertNear("the tools keep their 72", 72.dp, rest.bottom - rest.top)
            assertNear("a tool a letter key's width", c4.right - c4.left, rest.right - rest.left)
            val pill = bounds(key("Octave 4"))
            assertNear("a pill's touch area", (48 + 3 + 8).dp, pill.bottom - pill.top)
        }
    }

    @Test
    fun upright_nothing_scrolls_and_play_ends_inside_the_room() {
        show(TabletSize.TEN_UPRIGHT, view = FluteView.FIRST)
        for (each in listOf(TabletSize.TEN_UPRIGHT, TabletSize.EIGHT_UPRIGHT)) {
            on(each)
            val play = bounds(compose.onNodeWithText("Play"))
            assertTrue("$each: Play ends at ${play.bottom}", play.bottom <= each.logicalHeight.dp)
        }
    }

    @Test
    fun sideways_the_keys_are_336_wide() {
        show(TabletSize.TEN_SIDEWAYS)
        for (each in listOf(TabletSize.TEN_SIDEWAYS, TabletSize.EIGHT_SIDEWAYS)) {
            on(each)
            assertNear("the keys' width", TabletGeometry.sidewaysKeys(each.zoom).dp, bounds(key("B4")).right - bounds(key("C4")).left)
        }
    }

    /**
     * On its side the tablet's 336 dp column (6 dp gaps) is the tightest the tools' rule meets: exactly 16 between the groups
     * in plain dp. ♯♭ under C and 🧽 under B, each tool at most 50, the groups at least 16 apart (the stage's review).
     */
    @Test
    fun sideways_the_tools_row_fits_the_keys_column_in_three_groups() {
        show(TabletSize.TEN_SIDEWAYS)
        val toolNames = listOf("Sharp or flat for the next note", "Join to the next note", "Marks, loud and soft", "Rest", "Breathe", "Erase the last note")
        for (each in listOf(TabletSize.TEN_SIDEWAYS, TabletSize.EIGHT_SIDEWAYS)) {
            on(each)
            val tools = toolNames.map { bounds(key(it)) }
            assertNear("♯♭ under C", bounds(key("C4")).left, tools.first().left, tolerance = 0.5f)
            assertNear("the sponge under B4", bounds(key("B4")).right, tools.last().right, tolerance = 0.5f)
            for (tool in tools) assertTrue("$each: a tool at most 50 wide, was ${tool.right - tool.left}", tool.right - tool.left <= 50.5.dp)
            val gaps = tools.zipWithNext { a, b -> b.left - a.right }
            assertTrue("$each: the groups at least 16 apart, were ${gaps[2]} and ${gaps[4]}", gaps[2] >= 15.5.dp && gaps[4] >= 15.5.dp)
            assertNear("the two group gaps alike", gaps[2], gaps[4], tolerance = 1f)
        }
    }

    @Test
    fun sideways_the_staff_rests_at_0_91() {
        show(TabletSize.TEN_SIDEWAYS)
        val below = bounds(book()).top - bounds(staff()).top
        assertNear("the book under the staff's top", StaffGeometry.bookButtonTop(TabletGeometry.sidewaysStaffScale(size.zoom)).dp, below)
    }

    @Test
    fun a_running_staff_keeps_its_scale() {
        show(TabletSize.TEN_SIDEWAYS, FluteUiState(score = score(twoNotes), playing = Playing(0)))
        val below = bounds(book()).top - bounds(staff()).top
        assertNear("the book under the staff's top", StaffGeometry.bookButtonTop(4f / 3f).dp, below)
    }

    private companion object {
        const val TOLERANCE = 3f
    }
}
