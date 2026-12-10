// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.bertlab.fluteassistant.domain.edit.HoldLength
import hr.bertlab.fluteassistant.domain.edit.Part
import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.note
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.ui.common.BackKey
import hr.bertlab.fluteassistant.ui.common.LocaleProvider
import hr.bertlab.fluteassistant.ui.common.UprightHost
import hr.bertlab.fluteassistant.ui.common.assertNear
import hr.bertlab.fluteassistant.ui.common.assertWhole
import hr.bertlab.fluteassistant.ui.common.bounds
import hr.bertlab.fluteassistant.ui.metronome.MetronomeUiState
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The writing screen (since 2026-12-10, spec `2026-12-10-flute-tab-redesign-design.md`, "The writing screen (upright)"; plan,
 * Task 4): the 🪈 | 🎹 toggle and ✓ OK on the top row, the box (257 dp at every height, call 6), and the keys. No Play row,
 * no knob, no book.
 */
@RunWith(AndroidJUnit4::class)
class FluteWritingScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private lateinit var state: MutableState<FluteUiState>
    private lateinit var shown: ShownView
    private lateinit var frame: MutableState<Frame>
    private val writeDones = mutableListOf<WriteDone>()
    private val parts = mutableListOf<Part>()
    private val back = BackKey()

    private val a55 = DpSize(412.dp, 651.dp)
    private val least = DpSize(360.dp, 618.dp)

    private val twoNotes: Score = score(listOf(note(67, HoldLength.QUARTER), note(69, HoldLength.HALF)))

    /** Up to c³: no room over the staff, drawn at full size in the box. */
    private val toC3: Score = score(listOf(note(72, HoldLength.QUARTER), note(84, HoldLength.QUARTER)))

    /** Up to c⁴: the room over the staff is its 63. */
    private val toC4: Score = score(listOf(note(72, HoldLength.QUARTER), note(96, HoldLength.QUARTER)))

    /** The tab's size, the language and the text's scale. */
    private data class Frame(val size: DpSize, val locale: Locale, val fontScale: Float)

    /** Shows [initial] on the writing screen; a second call in a test changes what the one content shows. */
    private fun show(initial: FluteUiState, size: DpSize = a55, locale: Locale = Locale.ENGLISH, fontScale: Float = 1f) {
        if (::state.isInitialized) {
            compose.runOnIdle {
                state.value = initial
                frame.value = Frame(size, locale, fontScale)
                shown.view = FluteView.WRITING
            }
            compose.waitForIdle()
            return
        }
        state = mutableStateOf(initial)
        frame = mutableStateOf(Frame(size, locale, fontScale))
        shown = ShownView(FluteView.WRITING)
        compose.setContent {
            back.Watch()
            val now = frame.value
            UprightHost(now.size, now.fontScale) {
                LocaleProvider(now.locale) {
                    Box(Modifier.fillMaxSize().testTag(TAB)) {
                        FluteContent(
                            state = shown.of(state.value),
                            metronome = MetronomeUiState(config = MetronomeConfig(bpm = 120, timeSignature = state.value.score.time)),
                            actions = FluteActions(
                                onWriteDone = {
                                    writeDones += it
                                    shown.view = FluteView.FIRST
                                },
                                onPart = { parts += it },
                            ),
                        )
                    }
                }
            }
        }
    }

    private fun ok() = compose.onNodeWithContentDescription("Done writing")
    private fun stage() = compose.onNodeWithTag(FLUTE_STAGE_TAG)
    private fun toggle() = compose.onNodeWithTag(PART_TOGGLE_TAG)

    @Test
    fun writing_shows_the_toggle_ok_the_staff_and_the_keys_and_no_play_row_knob_or_book() {
        show(FluteUiState(score = twoNotes))
        compose.onNodeWithTag(WRITING_SCREEN_TAG).assertExists()
        compose.onNodeWithContentDescription("Write the flute").assertIsDisplayed()
        compose.onNodeWithContentDescription("Write the piano").assertIsDisplayed()
        ok().assertIsDisplayed()
        compose.onNodeWithText("OK", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("Your tune, 2 notes").assertExists()
        compose.onNodeWithContentDescription("Flute keys").assertIsDisplayed()
        compose.onNodeWithText("Play").assertDoesNotExist()
        compose.onNodeWithText("Listen to me").assertDoesNotExist()
        compose.onNodeWithContentDescription("Speed: Rabbit, tap to change").assertDoesNotExist()
        compose.onNodeWithContentDescription("Book: Lollipop, tap to choose another").assertDoesNotExist()
    }

    @Test
    fun with_the_piano_chosen_the_box_holds_the_pianos_stage_and_no_knob_or_book() {
        show(FluteUiState(score = twoNotes, writing = Part.PIANO))
        compose.onNodeWithTag(PIANO_WRITING_TAG).assertExists()
        compose.onNodeWithContentDescription("Speed: Rabbit, tap to change").assertDoesNotExist()
        compose.onNodeWithContentDescription("Book: Lollipop, tap to choose another").assertDoesNotExist()
        assertNear("the box", (StaffGeometry.TOTAL_HEIGHT + 2 * 16).dp, bounds(stage()).let { it.bottom - it.top })
    }

    @Test
    fun ok_and_back_each_report_how_writing_was_left() {
        show(FluteUiState(score = twoNotes))
        assertTrue("writing takes Back", back.taken(compose))
        ok().performClick()
        assertEquals(listOf(WriteDone.OK), writeDones)
        compose.onNodeWithTag(FIRST_SCREEN_TAG).assertExists()
        compose.runOnIdle { shown.view = FluteView.WRITING }
        back.press(compose)
        assertEquals(listOf(WriteDone.OK, WriteDone.BACK), writeDones)
        assertFalse("on the first screen Back is the phone's", back.taken(compose))
    }

    @Test
    fun the_box_is_257_at_every_height() {
        for (height in listOf(618, 651, 700)) {
            for (tune in listOf(twoNotes, toC4)) {
                show(FluteUiState(score = tune), DpSize(412.dp, height.dp))
                assertNear("$height: the box", (StaffGeometry.TOTAL_HEIGHT + 2 * 16).dp, bounds(stage()).let { it.bottom - it.top })
            }
        }
    }

    @Test
    fun the_toggle_stands_left_of_ok_over_the_box_and_no_flute_note_comes_under_it() {
        for (size in listOf(least, a55)) {
            show(FluteUiState(score = toC4), size)
            val toggle = bounds(toggle())
            val ok = bounds(ok())
            val stage = bounds(stage())
            assertTrue("$size: the toggle (${toggle.right}) is left of OK (${ok.left})", toggle.right <= ok.left)
            assertNear("$size: the toggle at the row's start", 20.dp, toggle.left)
            assertNear("$size: OK at the row's end", size.width - 20.dp, ok.right)
            // Over the box, its shadow too: nothing the staff draws can come under it.
            assertTrue("$size: the toggle (${toggle.bottom}) over the box (${stage.top})", toggle.bottom + 4.dp <= stage.top)
            assertTrue("$size: OK (${ok.bottom}) over the box (${stage.top})", ok.bottom + 4.dp <= stage.top)
        }
    }

    @Test
    fun writing_fits_at_618_x_360_without_scrolling() {
        show(FluteUiState(score = twoNotes), least)
        val screen = compose.onNodeWithTag(WRITING_SCREEN_TAG).fetchSemanticsNode()
        assertFalse("the writing screen does not scroll", SemanticsActions.ScrollBy in screen.config)
        val tab = bounds(compose.onNodeWithTag(TAB))
        val keys = bounds(compose.onNodeWithContentDescription("Flute keys"))
        assertTrue("the keys (${keys.bottom}) end in the tab (${tab.bottom})", keys.bottom <= tab.bottom - 16.dp + 0.5.dp)
        assertTrue("the top row is in the tab", bounds(toggle()).top >= tab.top)
    }

    @Test
    fun ok_is_whole_in_croatian_at_360_dp_and_twice_the_text() {
        show(FluteUiState(score = twoNotes), least, Locale.forLanguageTag("hr"), fontScale = 2f)
        assertWhole("OK in Croatian", compose.onNodeWithText("U redu", useUnmergedTree = true), textScale = 2f)
        compose.onNodeWithContentDescription("Gotovo s pisanjem").assertExists()
        assertTrue("OK stays clear of the toggle", bounds(toggle()).right <= bounds(compose.onNodeWithContentDescription("Gotovo s pisanjem")).left)
        // Nothing passes the edge: OK and the toggle stay inside the tab's 20 dp sides (Review focus 5).
        val tab = bounds(compose.onNodeWithTag(TAB))
        assertTrue("OK inside the tab's side", bounds(compose.onNodeWithContentDescription("Gotovo s pisanjem")).right <= tab.right - 20.dp + 0.5.dp)
        assertTrue("the toggle inside the tab's side", bounds(toggle()).left >= tab.left + 20.dp - 0.5.dp)
    }

    @Test
    fun a_tune_up_to_c4_keeps_the_box_and_is_drawn_smaller_in_it() {
        // Call 6's cost: the box stays 257 on a tall phone too, so a tune up to c⁴ is drawn at 0.80 there: its first step is
        // 0.80 as wide as the same step in a tune up to c³, which is drawn at full size, both read off the screen.
        val tall = DpSize(412.dp, 700.dp)
        show(FluteUiState(score = toC3), tall)
        val full = bounds(compose.onNodeWithContentDescription("C5, 1 beat")).let { it.right - it.left }
        show(FluteUiState(score = toC4), tall)
        assertNear("the box", (StaffGeometry.TOTAL_HEIGHT + 2 * 16).dp, bounds(stage()).let { it.bottom - it.top })
        val smaller = bounds(compose.onNodeWithContentDescription("C5, 1 beat")).let { it.right - it.left }
        assertEquals("the step's width at c⁴ over at c³", 0.80f, smaller / full, 0.01f)
    }

    private companion object {
        const val TAB = "tab"
    }
}
