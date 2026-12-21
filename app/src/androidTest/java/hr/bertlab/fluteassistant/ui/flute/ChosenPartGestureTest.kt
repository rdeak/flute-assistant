// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.bertlab.fluteassistant.domain.edit.HoldLength
import hr.bertlab.fluteassistant.domain.edit.Part
import hr.bertlab.fluteassistant.domain.flute.ChosenPart
import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.note
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.ui.common.LocaleProvider
import hr.bertlab.fluteassistant.ui.common.StagePadding
import hr.bertlab.fluteassistant.ui.common.bounds
import hr.bertlab.fluteassistant.ui.common.needsDevice
import hr.bertlab.fluteassistant.ui.metronome.MetronomeUiState
import hr.bertlab.fluteassistant.ui.theme.FluteAssistantTheme
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Choosing a part with a finger as a phone delivers it (since 2026-12-15, spec `2026-12-15-flute-play-a-part-design.md`,
 * "Choosing it"): the long press and its drag, the row scrolling under a finger held at its edge, a handle's drag, the ✕,
 * and the swipe and the tap that must stay as they were. Each needs a device: the press's time, the frames the edge scroll
 * runs on and the platform's touch slop are the phone's there ([ChosenPartScreenTest] holds the same rules on the JVM).
 */
@RunWith(AndroidJUnit4::class)
class ChosenPartGestureTest {

    @get:Rule
    val compose = createComposeRule()

    private lateinit var state: MutableState<FluteUiState>
    private var clears = 0
    private val opened = mutableListOf<Part>()
    private val moves = mutableListOf<Pair<Int, Int>>()
    private val settles = mutableListOf<PartHow>()

    /** The first screen on an A55's tab, as [ChosenPartScreenTest] shows it upright, its actions recorded and the part put. */
    private fun show(initial: FluteUiState) {
        state = mutableStateOf(initial)
        compose.setContent {
            LocaleProvider(Locale.ENGLISH) {
                DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(DpSize(412.dp, 651.dp))) {
                    FluteAssistantTheme(darkTheme = false) {
                        FluteContent(
                            state = state.value.ticked(),
                            metronome = MetronomeUiState(config = MetronomeConfig(bpm = 100)),
                            actions = FluteActions(
                                onWriteOpen = { opened += it },
                                onPartClear = {
                                    clears++
                                    state.value = state.value.copy(chosenPart = null)
                                },
                                onPartMove = { from, to ->
                                    moves += from to to
                                    ChosenPart.of(state.value.score.line.items, from, to)?.let { state.value = state.value.copy(chosenPart = it) }
                                },
                                onPartSettled = { settles += it },
                            ),
                        )
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    private fun px(dp: Dp): Float = dp.value * compose.density.density

    private fun DpRect.middle(): Offset = Offset(px((left + right) / 2), px((top + bottom) / 2))

    /** The step box of the quarter note [name] on the flute's row. */
    private fun step(name: String): DpRect = bounds(compose.onNodeWithContentDescription("$name, 1 beat", substring = true))

    private fun tagged(tag: String): DpRect = bounds(compose.onNodeWithTag(tag, useUnmergedTree = true))

    /** The flute's row's own scroll place: grows as the row scrolls on toward the tune's end. */
    private fun rowPlace(): Float = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange))
        .fetchSemanticsNodes()
        .single { node -> node.config.getOrNull(SemanticsProperties.ContentDescription)?.any { it.startsWith("Your tune") } == true }
        .config[SemanticsProperties.HorizontalScrollAxisRange].value()

    @Test
    fun a_long_press_and_a_drag_across_the_page_choose_a_part() {
        needsDevice()
        show(FluteUiState(score = eight))
        val notes = listOf("E4", "F4", "G4", "A4").associateWith { step(it).middle() }
        compose.onRoot().performTouchInput {
            down(notes.getValue("E4"))
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            var from = notes.getValue("E4")
            for (name in listOf("F4", "G4", "A4")) {
                // In small moves a finger makes, a frame's time apart.
                val to = notes.getValue(name)
                for (i in 1..5) moveTo(from + (to - from) * (i / 5f), delayMillis = 16)
                from = to
            }
            up()
        }
        compose.waitForIdle()
        assertEquals("the held note first", 2 to 2, moves.first())
        assertEquals("the far end at A4", 2 to 5, moves.last())
        assertEquals(listOf(PartHow.HOLD), settles)
        assertEquals(ChosenPart(2, 5), state.value.chosenPart)
        assertEquals("no writing opened", emptyList<Part>(), opened)
    }

    @Test
    fun held_at_the_rows_right_edge_the_row_scrolls_and_the_part_grows() {
        needsDevice()
        show(FluteUiState(score = longer))
        val page = tagged(FLUTE_PAGE_TAG)
        val edge = Offset(px(page.right - StagePadding - 6.dp), step("G4").middle().y)
        val start = rowPlace()
        // The clock by hand: left to itself, waiting for the screen to settle would run the scroll to the tune's end.
        compose.mainClock.autoAdvance = false
        compose.onRoot().performTouchInput {
            down(step("G4").middle())
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            moveTo(edge, delayMillis = 16)
        }
        compose.mainClock.advanceTimeByFrame()
        val before = rowPlace()
        val reached = moves.last().second
        // Held still at the edge for a second: the row scrolls under it, the far end with it.
        compose.mainClock.advanceTimeBy(1_000)
        assertTrue("the row scrolled on: ${rowPlace()} past $before (at the start $start)", rowPlace() > before + 100f)
        assertTrue("the far end went on past step $reached: $moves", moves.last().second > reached)
        compose.onRoot().performTouchInput { up() }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertEquals("the held note stays the part's start", 4, state.value.chosenPart?.first)
        assertEquals(listOf(PartHow.HOLD), settles)
        assertEquals("no writing opened", emptyList<Part>(), opened)
    }

    @Test
    fun the_first_handle_held_at_the_rows_left_edge_scrolls_the_row_back_and_its_end_goes_earlier() {
        needsDevice()
        // The page stands at the part's first step, its first handle over the clef, in the left edge's zone: dragged left over
        // the clef and held there, the row scrolls back under it and the part's first end goes to earlier steps.
        show(FluteUiState(score = longer, chosenPart = ChosenPart(20, 22)))
        val handle = tagged(PART_FIRST_HANDLE_TAG)
        val start = rowPlace()
        compose.mainClock.autoAdvance = false
        compose.onRoot().performTouchInput {
            down(handle.middle())
            // Past the touch slop (16 dp on the JVM, 8 on most phones) toward the edge.
            moveBy(Offset(-px(24.dp), 0f), delayMillis = 16)
        }
        compose.mainClock.advanceTimeByFrame()
        val before = rowPlace()
        // Held still over the clef for a second.
        compose.mainClock.advanceTimeBy(1_000)
        assertTrue("the row scrolled back: ${rowPlace()} from $before (at the start $start)", rowPlace() < before - 100f)
        assertTrue("the first end went to earlier steps: $moves", moves.isNotEmpty() && moves.all { (other, to) -> other == 22 && to < 20 })
        compose.onRoot().performTouchInput { up() }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertEquals("the last end stays", 22, state.value.chosenPart?.last)
        assertTrue("the part starts earlier: ${state.value.chosenPart}", state.value.chosenPart!!.first < 20)
        assertEquals(listOf(PartHow.HANDLE), settles)
        assertEquals("no writing opened", emptyList<Part>(), opened)
    }

    @Test
    fun a_swipe_still_scrolls_and_a_tap_still_opens_writing() {
        needsDevice()
        show(FluteUiState(score = longer))
        val before = rowPlace()
        val g4 = step("G4").middle()
        compose.onRoot().performTouchInput { swipe(g4, g4 - Offset(px(120.dp), 0f), durationMillis = 300) }
        compose.waitForIdle()
        assertTrue("the swipe scrolled the row", rowPlace() > before)
        assertEquals("a swipe chooses nothing", emptyList<Pair<Int, Int>>(), moves)
        assertEquals("a swipe opens nothing", emptyList<Part>(), opened)
        compose.onAllNodesWithContentDescription(", 1 beat", substring = true).fetchSemanticsNodes().first().let { node ->
            val box = node.boundsInRoot
            compose.onRoot().performTouchInput { click(Offset((box.left + box.right) / 2, (box.top + box.bottom) / 2)) }
        }
        compose.waitForIdle()
        assertEquals("a tap on a step opens writing", listOf(Part.FLUTE), opened)
        assertEquals("a tap chooses nothing", emptyList<Pair<Int, Int>>(), moves)
    }

    @Test
    fun a_drag_on_a_handle_moves_its_end_and_settles_as_a_handle() {
        needsDevice()
        show(FluteUiState(score = eight, chosenPart = ChosenPart(2, 4)))
        val width = step("A4").let { it.right - it.left }
        compose.onRoot().performTouchInput {
            val from = tagged(PART_LAST_HANDLE_TAG).middle()
            down(from)
            for (i in 1..10) moveTo(from + Offset(px(width) * 2 * i / 10f, 0f), delayMillis = 16)
            up()
        }
        compose.waitForIdle()
        assertEquals("the last end to A4, then B4; the first stays", listOf(2 to 5, 2 to 6), moves)
        assertEquals(listOf(PartHow.HANDLE), settles)
        assertEquals(ChosenPart(2, 6), state.value.chosenPart)
        assertEquals("no writing opened", emptyList<Part>(), opened)
    }

    @Test
    fun a_tap_on_the_clear_key_clears_and_opens_no_writing() {
        needsDevice()
        show(FluteUiState(score = eight, chosenPart = ChosenPart(2, 4)))
        compose.onRoot().performTouchInput { click(tagged(PART_CLEAR_TAG).middle()) }
        compose.waitForIdle()
        assertEquals("cleared", 1, clears)
        assertEquals("no writing opened", emptyList<Part>(), opened)
        assertEquals("nothing chosen", emptyList<Pair<Int, Int>>(), moves)
    }

    private companion object {
        /** Eight quarter notes from c¹, each its own name: two bars of 4/4, as [ChosenPartScreenTest]'s. */
        val eight: Score = score(listOf(60, 62, 64, 65, 67, 69, 71, 72).map { note(it, HoldLength.QUARTER) })

        /** Forty-eight quarter notes, twelve bars, long enough to scroll on every phone, as [ChosenPartScreenTest]'s. */
        val longer: Score = score((listOf(60, 62, 64, 65, 67, 71) + List(42) { 69 }).map { note(it, HoldLength.QUARTER) })
    }
}
