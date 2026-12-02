// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A tab's one line said to a screen reader (since 2026-12-02): a spoken layer over the visible line, a polite live
 * region with the words and no emoji, the visible text hidden so nothing is read twice. A held line ([rememberSteady])
 * changes only once it has held; a line can be said as it arrives, and the same words said again for a new answer.
 */
@RunWith(AndroidJUnit4::class)
class AnnouncedLineTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var line by mutableStateOf("⬆️ A little higher")
    private var answers by mutableIntStateOf(0)
    private var clicks = 0

    private fun show(steadyMillis: Long = 0, clickable: Boolean = false, onArrival: Boolean = false) {
        compose.setContent {
            AnnouncedLine(
                text = rememberSteady(line, steadyMillis),
                onClick = if (clickable) ({ clicks++ }) else null,
                onClickLabel = if (clickable) "How to tune" else null,
                sayOnArrival = onArrival,
                sayAgainFor = answers,
            ) { hidden -> Text(line, modifier = hidden) }
        }
    }

    /** With the clock held, a change reaches the composition once it is applied and a frame passes. */
    private fun change(to: String = line, answer: Int = answers) {
        line = to
        answers = answer
        compose.waitForIdle()
        compose.mainClock.advanceTimeByFrame()
    }

    private fun spoken(words: String) = compose.onNodeWithContentDescription(words, useUnmergedTree = true)

    /** The layer, found by its live region whatever it says. */
    private fun layer() = compose.onNode(
        SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite),
        useUnmergedTree = true,
    )

    private fun saysNothing() = layer().assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))

    @Test
    fun the_layer_says_the_words_politely_and_the_visible_text_is_hidden() {
        show()
        spoken("A little higher").assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        compose.onNodeWithText("⬆️ A little higher", useUnmergedTree = true)
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.HideFromAccessibility))
    }

    @Test
    fun a_new_line_is_said_at_once_without_a_steady_time() {
        show()
        line = "🎉 Perfect!"
        compose.waitForIdle()
        spoken("Perfect!").assertExists()
    }

    @Test
    fun with_a_steady_time_a_change_is_said_once_it_has_held() {
        compose.mainClock.autoAdvance = false
        show(steadyMillis = 1000)
        compose.mainClock.advanceTimeByFrame()
        change("🎉 Perfect!")
        compose.mainClock.advanceTimeBy(900)
        spoken("A little higher").assertExists()
        compose.mainClock.advanceTimeBy(200)
        spoken("Perfect!").assertExists()
    }

    @Test
    fun a_flicker_inside_the_steady_time_is_never_said() {
        compose.mainClock.autoAdvance = false
        show(steadyMillis = 1000)
        compose.mainClock.advanceTimeByFrame()
        change("🎉 Perfect!")
        neverSaid("Perfect!", forMillis = 400)
        change("⬆️ A little higher")
        neverSaid("Perfect!", forMillis = 2000)
        spoken("A little higher").assertExists()
    }

    /** Frame by frame for [forMillis], the layer never says [words]: a flicker is not said even for a frame. */
    private fun neverSaid(words: String, forMillis: Long) {
        val start = compose.mainClock.currentTime
        while (compose.mainClock.currentTime - start < forMillis) {
            spoken(words).assertDoesNotExist()
            compose.mainClock.advanceTimeByFrame()
        }
        spoken(words).assertDoesNotExist()
    }

    @Test
    fun a_clickable_line_is_a_button_the_layer_presses() {
        show(clickable = true)
        spoken("A little higher")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(1, clicks)
    }

    /**
     * A line said as it arrives has no words for a moment first: a screen reader is told only of a change to a line it
     * already knows, and Compose tells it at most every 100 ms, so the words come [SAY_ANEW_MS] after the line.
     */
    @Test
    fun a_line_said_on_arrival_is_quiet_first_then_says_its_words() {
        compose.mainClock.autoAdvance = false
        show(onArrival = true)
        compose.mainClock.advanceTimeByFrame()
        saysNothing()
        compose.mainClock.advanceTimeBy(SAY_ANEW_MS - 50)
        saysNothing()
        compose.mainClock.advanceTimeBy(100)
        spoken("A little higher").assertExists()
    }

    @Test
    fun a_line_not_said_on_arrival_has_its_words_from_the_start() {
        compose.mainClock.autoAdvance = false
        show()
        compose.mainClock.advanceTimeByFrame()
        spoken("A little higher").assertExists()
    }

    /** A new answer with the same words ("Try again" twice) goes quiet for a moment and says them again. */
    @Test
    fun the_same_words_for_a_new_answer_are_said_again() {
        compose.mainClock.autoAdvance = false
        show()
        compose.mainClock.advanceTimeByFrame()
        change(answer = 1)
        compose.mainClock.advanceTimeByFrame()
        saysNothing()
        compose.mainClock.advanceTimeBy(SAY_ANEW_MS + 50)
        spoken("A little higher").assertExists()
    }

    /** A new answer whose words changed says them at once and is never quiet: the change says itself. */
    @Test
    fun new_words_for_a_new_answer_are_said_at_once_and_never_go_quiet() {
        compose.mainClock.autoAdvance = false
        show()
        compose.mainClock.advanceTimeByFrame()
        change("🙈 Try again", answer = 1)
        val start = compose.mainClock.currentTime
        while (compose.mainClock.currentTime - start < SAY_ANEW_MS * 2) {
            spoken("Try again").assertExists()
            compose.mainClock.advanceTimeByFrame()
        }
        assertEquals(1, compose.onAllNodesWithContentDescription("Try again", useUnmergedTree = true).fetchSemanticsNodes().size)
    }
}
