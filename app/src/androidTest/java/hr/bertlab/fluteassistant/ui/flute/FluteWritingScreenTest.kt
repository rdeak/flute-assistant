// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import android.content.res.Configuration
import android.content.res.Resources
import android.os.LocaleList
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.edit.CaretTaps
import hr.bertlab.fluteassistant.domain.edit.Held
import hr.bertlab.fluteassistant.domain.edit.HoldLength
import hr.bertlab.fluteassistant.domain.edit.Part
import hr.bertlab.fluteassistant.domain.flute.FluteNotes
import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.KeySignature
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.note
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.ui.APP_LOCALES
import hr.bertlab.fluteassistant.ui.common.BackKey
import hr.bertlab.fluteassistant.ui.common.LocaleProvider
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import hr.bertlab.fluteassistant.ui.common.StageCorner
import hr.bertlab.fluteassistant.ui.common.UprightHost
import hr.bertlab.fluteassistant.ui.common.assertKeyNamesInside
import hr.bertlab.fluteassistant.ui.common.assertNear
import hr.bertlab.fluteassistant.ui.common.assertSameBounds
import hr.bertlab.fluteassistant.ui.common.assertWhole
import hr.bertlab.fluteassistant.ui.common.bounds
import hr.bertlab.fluteassistant.ui.common.drawnFontSize
import hr.bertlab.fluteassistant.ui.common.isInside
import hr.bertlab.fluteassistant.ui.common.noteLabel
import hr.bertlab.fluteassistant.ui.common.noteLabelParts
import hr.bertlab.fluteassistant.ui.metronome.MetronomeUiState
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

    /** What a tap on a step does: nothing by default, a test's own fake where it says (the writer's table, `tapStep`). */
    private var onStep: (Int) -> Unit = {}
    private val clefTaps = mutableListOf<Unit>()
    private val barTaps = mutableListOf<Int>()

    /** What a tap on a bar line does beside being counted: nothing by default, the writer's table where a test says ([tapTable]). */
    private var onBar: (Int) -> Unit = {}
    private var stageTaps = 0

    /** What the sponge does: answers true by default, a test's own fake where it says (the view model's `eraseLast`). */
    private var onErase: (Part) -> Boolean = { true }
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
                                onStepTapped = { onStep(it) },
                                onClefTapped = { clefTaps += Unit },
                                onBarTapped = {
                                    barTaps += it
                                    onBar(it)
                                },
                                onStageTapped = { stageTaps++ },
                                onEraseLast = { onErase(it) },
                            ),
                        )
                    }
                }
            }
        }
    }

    /** The words of [locale]'s own resources: what the screen shows when the phone speaks it. */
    private fun resources(locale: Locale): Resources {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        return base.createConfigurationContext(Configuration(base.resources.configuration).apply { setLocales(LocaleList(locale)) }).resources
    }

    /** The misses of a loop over languages and phones, all at once: the test asserts it empty at its end. */
    private fun assertNoMisses(misses: List<String>) = assertTrue("${misses.size} misses:\n${misses.joinToString("\n")}", misses.isEmpty())

    private fun ok() = compose.onNodeWithContentDescription("Done writing")
    private fun stage() = compose.onNodeWithTag(FLUTE_STAGE_TAG)
    private fun tabs() = compose.onNodeWithTag(INSTRUMENT_TABS_TAG, useUnmergedTree = true)

    @Test
    fun writing_shows_the_tabs_ok_the_staff_and_the_keys_and_no_play_row_knob_or_book() {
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
        compose.onNodeWithContentDescription("Book 1, tap to choose another").assertDoesNotExist()
    }

    @Test
    fun with_the_piano_chosen_the_box_holds_the_pianos_stage_and_no_knob_or_book() {
        show(FluteUiState(score = twoNotes, writing = Part.PIANO))
        compose.onNodeWithTag(PIANO_WRITING_TAG).assertExists()
        compose.onNodeWithContentDescription("Speed: Rabbit, tap to change").assertDoesNotExist()
        compose.onNodeWithContentDescription("Book 1, tap to choose another").assertDoesNotExist()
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
    fun the_tabs_stand_on_the_cards_top_left_of_ok_and_no_flute_note_comes_under_them() {
        for (size in listOf(least, a55)) {
            show(FluteUiState(score = toC4), size)
            val tabs = bounds(tabs())
            val ok = bounds(ok())
            val stage = bounds(stage())
            assertTrue("$size: the tabs (${tabs.right}) are left of OK (${ok.left})", tabs.right <= ok.left)
            assertNear("$size: the tabs in from the card's start", stage.left + StageCorner, tabs.left)
            assertNear("$size: OK at the row's end", size.width - 20.dp, ok.right)
            // On the card's top edge, over the box: nothing the staff draws can come under them; OK's shadow over it too.
            assertNear("$size: the tabs' foot on the card's top", stage.top + OutlineWidth, tabs.bottom)
            assertTrue("$size: OK (${ok.bottom}) over the box (${stage.top})", ok.bottom + 4.dp <= stage.top)
        }
    }

    @Test
    fun writings_card_stands_where_the_first_screens_page_does() {
        // Stage 5 (2026-12-11): writing's top row is the first screen's, 67 dp, and no gap under it, so the card does not
        // move when writing opens.
        for (size in listOf(least, a55)) {
            show(FluteUiState(score = twoNotes), size)
            val writing = bounds(stage()).top
            compose.runOnIdle { shown.view = FluteView.FIRST }
            compose.waitForIdle()
            val first = bounds(compose.onNodeWithTag(FLUTE_PAGE_TAG)).top
            assertNear("$size: the card's top", first, writing)
            assertNear("$size: under the tab's padding and the row", 4.dp + PageGeometry.ROW.dp, writing)
        }
    }

    @Test
    fun oks_word_is_the_same_size_at_twice_the_text() {
        // The user at the fourth drawing of stage 5: "uredu here looks very big"; its word is in dp since.
        val misses = mutableListOf<String>()
        for (locale in APP_LOCALES) {
            val word = resources(locale).getString(R.string.flute_write_ok)
            show(FluteUiState(score = twoNotes), a55, locale, fontScale = 1f)
            val once = bounds(compose.onNodeWithText(word, useUnmergedTree = true)).let { it.bottom - it.top }
            show(FluteUiState(score = twoNotes), a55, locale, fontScale = 2f)
            val twice = bounds(compose.onNodeWithText(word, useUnmergedTree = true)).let { it.bottom - it.top }
            runCatching {
                assertNear("$locale: the word's height at twice the text", once, twice, tolerance = 1f)
                assertWhole("$locale: OK", compose.onNodeWithText(word, useUnmergedTree = true), textScale = 2f)
            }.onFailure { misses += it.message ?: it.toString() }
        }
        assertNoMisses(misses)
    }

    @Test
    fun writing_fits_at_618_x_360_without_scrolling() {
        show(FluteUiState(score = twoNotes), least)
        val screen = compose.onNodeWithTag(WRITING_SCREEN_TAG).fetchSemanticsNode()
        assertFalse("the writing screen does not scroll", SemanticsActions.ScrollBy in screen.config)
        val tab = bounds(compose.onNodeWithTag(TAB))
        val keys = bounds(compose.onNodeWithContentDescription("Flute keys"))
        assertTrue("the keys (${keys.bottom}) end in the tab (${tab.bottom})", keys.bottom <= tab.bottom - 16.dp + 0.5.dp)
        assertTrue("the top row is in the tab", bounds(tabs()).top >= tab.top)
    }

    @Test
    fun ok_is_whole_in_every_language_at_360_dp_and_twice_the_text() {
        val misses = mutableListOf<String>()
        for (locale in APP_LOCALES) {
            val own = resources(locale)
            val spoken = own.getString(R.string.flute_write_ok_spoken)
            show(FluteUiState(score = twoNotes), least, locale, fontScale = 2f)
            runCatching {
                assertWhole("OK in ${locale.language}", compose.onNodeWithText(own.getString(R.string.flute_write_ok), useUnmergedTree = true), textScale = 2f)
                compose.onNodeWithContentDescription(spoken).assertExists()
                assertTrue("${locale.language}: OK stays clear of the tabs", bounds(tabs()).right <= bounds(compose.onNodeWithContentDescription(spoken)).left)
                // Nothing passes the edge: OK and the tabs stay inside the tab's 20 dp sides (Review focus 5).
                val tab = bounds(compose.onNodeWithTag(TAB))
                assertTrue("${locale.language}: OK inside the tab's side", bounds(compose.onNodeWithContentDescription(spoken)).right <= tab.right - 20.dp + 0.5.dp)
                assertTrue("${locale.language}: the tabs inside the tab's side", bounds(tabs()).left >= tab.left + 20.dp - 0.5.dp)
            }.onFailure { misses += it.message ?: it.toString() }
        }
        assertNoMisses(misses)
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

    // ---- The caret (since 2026-12-12, spec `2026-12-12-flute-writing-caret-and-length-round-design.md`, "The staff") ----

    /** C D E F | G A B C | D E F G | ... : 24 quarters, the first fourteen of them named apart (C4 to B5). */
    private val long: Score = score((0 until 24).map { note(listOf(60, 62, 64, 65, 67, 69, 71)[it % 7] + 12 * (it / 7 % 2), HoldLength.QUARTER) })

    private fun caret() = compose.onNodeWithContentDescription("Next note goes here")
    private fun middleX(rect: DpRect) = (rect.left + rect.right) / 2
    private fun step(name: String) = bounds(compose.onNodeWithContentDescription(name))

    @Test
    fun the_caret_stands_between_the_two_steps_it_is_between() {
        show(FluteUiState(score = score(listOf(60, 62, 64, 65, 67).map { note(it, HoldLength.QUARTER) }), caret = 2))
        val d = step("D4, 1 beat")
        val e = step("E4, 1 beat")
        assertNear("D ends where E starts", d.right, e.left, tolerance = 0.5f)
        assertNear("the caret's middle on the boundary", e.left, middleX(bounds(caret())), tolerance = 0.5f)
    }

    @Test
    fun the_caret_at_the_end_stands_after_the_last_step_inside_the_card() {
        show(FluteUiState(score = score(listOf(60, 62, 64).map { note(it, HoldLength.QUARTER) })))
        val last = step("E4, 1 beat")
        val at = bounds(caret())
        assertTrue("after the last step: ${at.left} against ${last.right}", at.left >= last.right)
        assertTrue("inside the row", at.isInside(bounds(compose.onNodeWithContentDescription("Your tune, 3 notes"))))
    }

    /**
     * No flute caret while a step is chosen or on the empty staff; with the piano's tab chosen the one caret is the piano's, on
     * its stage's row (since 2026-12-15, spec `2026-12-15-piano-caret-design.md`; the piano's stage had none until then), at
     * the start of an empty piano.
     */
    @Test
    fun no_caret_while_a_step_is_chosen_or_on_the_empty_staff_and_with_the_pianos_tab_only_the_pianos() {
        show(FluteUiState(score = twoNotes, caret = 1))
        caret().assertExists()
        show(FluteUiState(score = twoNotes, selected = 0, caret = 1))
        caret().assertDoesNotExist()
        show(FluteUiState(score = score(emptyList())))
        caret().assertDoesNotExist()
        show(FluteUiState(score = twoNotes, writing = Part.PIANO))
        compose.onAllNodesWithContentDescription("Next note goes here").assertCountEquals(1)
        assertTrue("the piano's", bounds(caret()).isInside(bounds(compose.onNodeWithTag(PIANO_ROW_TAG, useUnmergedTree = true))))
    }

    @Test
    fun the_first_screen_draws_no_caret() {
        show(FluteUiState(score = twoNotes))
        caret().assertExists()
        compose.runOnIdle { shown.view = FluteView.FIRST }
        compose.waitForIdle()
        compose.onNodeWithTag(FIRST_SCREEN_TAG).assertExists()
        caret().assertDoesNotExist()
    }

    /**
     * Nothing moves for the caret (the plan review): a room that came and went with each tap slid the steps under the
     * child's finger, and a second tap of C landed on its neighbour.
     */
    @Test
    fun a_tap_on_a_step_does_not_move_a_step() {
        // The caret after step 7 (C5): the staff came with B4 first, mid-tune, where a staff that went to a tapped caret
        // would move (at the tune's end the row's end would stop it).
        show(FluteUiState(score = long, caret = 8), least)
        val names = (0 until 24).map { "${noteName(it)}, 1 beat" }.distinct()
        fun visible(): Map<String, DpRect> = names.filter { compose.onAllNodesWithContentDescription(it).fetchSemanticsNodes().size == 1 }
            .associateWith { step(it) }
        val before = visible()
        assertTrue("some steps are in view: $before", before.size >= 4)
        // Bar 3 ends after G5 (step 11), bar 4 starts with A5 (step 12).
        assertTrue("F5, G5 and A5 in view: ${before.keys}", listOf("F5", "G5", "A5").all { "$it, 1 beat" in before })
        for ((what, change) in listOf(
            "the caret on the bar line after G5" to { s: FluteUiState -> s.copy(caret = 12) },
            "the caret after the bar line, after A5" to { s: FluteUiState -> s.copy(caret = 13) },
            "a step chosen" to { s: FluteUiState -> s.copy(caret = 13, selected = 12) },
        )) {
            compose.runOnIdle { state.value = change(state.value) }
            compose.waitForIdle()
            assertEquals(what, before.keys, visible().keys)
            for ((name, rect) in before) assertSameBounds("$what: $name", rect, step(name), tolerance = 0.5f)
        }
        // Two taps at the one spot reach the one step, through the writer's table: the first puts the caret after it, the second
        // chooses it.
        compose.runOnIdle { state.value = state.value.copy(caret = 8, selected = null) }
        compose.waitForIdle()
        val taps = tapTable()
        val spot = before.getValue("F5, 1 beat")
        val row = bounds(compose.onNodeWithContentDescription("Your tune, 24 notes"))
        repeat(2) {
            compose.onNodeWithContentDescription("Your tune, 24 notes").performTouchInput {
                click(Offset((middleX(spot) - row.left).toPx(), height / 2f))
            }
            compose.waitForIdle()
        }
        assertEquals("F5 was tapped", 10, taps[0])
        assertEquals("both taps on one step", 2, taps.size)
        assertEquals("both taps on one step", taps[0], taps[1])
        assertEquals("the second tap chose it", taps[0], state.value.selected)
    }

    /** A note added at a caret on the card moves no step before it: the staff stays, only the steps after it make room. */
    @Test
    fun a_key_pressed_at_a_caret_on_the_card_moves_no_step_before_it() {
        show(FluteUiState(score = long, caret = 3), least)
        val before = listOf("D4, 1 beat", "E4, 1 beat").associateWith { step(it) }
        // C♯4: a note under c³, so the staff keeps its size.
        val added = long.line.items.toMutableList().apply { add(3, note(61, HoldLength.SIXTEENTH)) }
        compose.runOnIdle { state.value = state.value.copy(score = score(added), held = Held(61, index = 3), caret = 4) }
        compose.waitForIdle()
        step("C♯4, a quarter of a beat") // the note added, on the card
        for ((name, rect) in before) assertSameBounds("$name stays", rect, step(name), tolerance = 0.5f)
    }

    @Test
    fun at_a_bar_line_the_caret_is_drawn_on_it() {
        show(FluteUiState(score = score(listOf(60, 62, 64, 65, 67).map { note(it, HoldLength.QUARTER) }), caret = 4))
        val bar = (step("F4, 1 beat").right + step("G4, 1 beat").left) / 2
        assertNear("on the bar line", bar, middleX(bounds(caret())), tolerance = 0.5f)
    }

    @Test
    fun writing_opens_with_the_caret_at_the_end_in_view() {
        show(FluteUiState(score = long), least)
        assertTrue("in the row", bounds(caret()).isInside(bounds(compose.onNodeWithContentDescription("Your tune, 24 notes"))))
        compose.onAllNodesWithContentDescription("C4, 1 beat").assertCountEquals(0)
    }

    /**
     * The writing staff's end room is the row's own 4 dp and the caret's 14 (the brief's reading of the spec's "14 dp always",
     * as the drawing the user saw had them: the caret's 14 after the row's 4), at full size on the A55.
     */
    @Test
    fun the_writing_staffs_end_room_is_the_rows_four_and_the_carets_fourteen() {
        val tune = score((0 until 21).map { note(listOf(60, 62, 64, 65, 67, 69, 71)[it % 7], HoldLength.QUARTER) } + note(76, HoldLength.QUARTER))
        show(FluteUiState(score = tune))
        val row = bounds(tuneRow())
        assertNear(
            "after the last step", (StaffGeometry.NOTES_END_PADDING + StaffGeometry.CARET_END_ROOM).dp,
            row.right - step("E5, 1 beat").right, tolerance = 0.5f,
        )
    }

    /**
     * A held 🧽 walking back from the middle: the step it takes next stays in view, and at the start the first step. Every
     * semitone from c¹ to h², each named apart, as the tune grows shorter and brings later steps into view.
     */
    @Test
    fun a_held_sponge_walking_back_to_the_start_keeps_the_step_it_takes_next_in_view() {
        var items = chromatic.line.items
        var at = 12
        show(FluteUiState(score = chromatic, caret = at), least)
        while (at > 0) {
            items = items.filterIndexed { index, _ -> index != at - 1 }
            at -= 1
            compose.runOnIdle { state.value = state.value.copy(score = score(items), caret = at) }
            compose.waitForIdle()
            val row = bounds(tuneRow())
            val next = if (at > 0) "${semitone(at - 1)}, 1 beat" else "${semitone(12)}, 1 beat"
            val shown = step(next)
            assertTrue("caret $at: $next in view, $shown in $row", shown.left >= row.left - 0.5.dp && shown.right <= row.right + 0.5.dp)
        }
    }

    /**
     * 😮‍💨 at a caret near the right edge (the stage gate's review of 2026-12-13): the caret leaves the card by the breath's
     * room, and the staff brings it back with the note before the breath first, mid-tune; a breath's anchor fell at the tune's
     * end, where neither stood.
     */
    @Test
    fun a_breath_keyed_near_the_right_edge_brings_the_caret_back_mid_tune() {
        show(FluteUiState(score = chromatic, caret = 8), least)
        val row = bounds(tuneRow())
        val names = (0 until 24).map { "${semitone(it)}, 1 beat" }
        fun laidOut(name: String) = compose.onAllNodesWithContentDescription(name).fetchSemanticsNodes().size == 1
        // The last step laid out, at the row's right edge: the caret after it (a tap, which moves nothing), and the breath
        // pushes the caret past the edge.
        val cut = names.indices.last { laidOut(names[it]) }
        assertTrue("${names[cut]} at the right edge", step(names[cut]).right > row.right - 30.dp)
        compose.runOnIdle { state.value = state.value.copy(caret = cut + 1) }
        compose.waitForIdle()
        val items = chromatic.line.items.toMutableList().apply { add(cut + 1, Breath) }
        compose.runOnIdle { state.value = state.value.copy(score = score(items), caret = cut + 2) }
        compose.waitForIdle()
        val now = bounds(tuneRow())
        assertTrue("the caret back on the card", bounds(caret()).isInside(now))
        // The staff went to the breath's anchor: the note before the breath stands first.
        val first = names.indices.filter { laidOut(names[it]) && step(names[it]).left >= now.left - 0.5.dp }.minBy { step(names[it]).left.value }
        assertEquals("the note before the breath first", names[cut], names[first])
    }

    /**
     * A long note added mid-tune near the right edge and let go (the stage gate's review of 2026-12-13): while it is held the
     * staff follows only its head, so its tail and the caret run past the edge; let go, the caret comes back on the card, as
     * after any key that leaves it off.
     */
    @Test
    fun a_long_note_let_go_mid_tune_brings_the_caret_back_on_the_card() {
        show(FluteUiState(score = chromatic, caret = 13), least)
        val row = bounds(tuneRow())
        val names = (0 until 24).map { "${semitone(it)}, 1 beat" }
        fun laidOut(name: String) = compose.onAllNodesWithContentDescription(name).fetchSemanticsNodes().size == 1
        // A bar's start whose step before ends 40 to 110 dp before the row's edge: a whole note there fills the bar and ties
        // nothing, its head stays on the card and its tail and the caret run past the edge.
        val at = (4 until 24 step 4).first {
            laidOut(names[it - 1]) && step(names[it - 1]).right.let { right -> right <= row.right - 40.dp && right >= row.right - 110.dp }
        }
        compose.runOnIdle { state.value = state.value.copy(caret = at) }
        compose.waitForIdle()
        val items = chromatic.line.items.toMutableList().apply { add(at, note(61, HoldLength.WHOLE)) }
        compose.runOnIdle { state.value = state.value.copy(score = score(items), held = Held(61, index = at), caret = at + 1) }
        compose.waitForIdle()
        assertFalse("while held, the caret past the edge", bounds(caret()).isInside(bounds(tuneRow())))
        compose.runOnIdle { state.value = state.value.copy(held = null) }
        compose.waitForIdle()
        assertTrue("let go, the caret on the card", bounds(caret()).isInside(bounds(tuneRow())))
    }

    /**
     * A key held on a chosen step that grows past the right edge (the stage gate's review of 2026-12-13): the chosen step
     * holds the staff while the key is down, and the choice ends when it is let go, so the caret after it comes back on the
     * card by the caret's rule.
     */
    @Test
    fun a_chosen_step_replaced_by_a_long_note_brings_the_caret_back_when_let_go() {
        show(FluteUiState(score = chromatic, caret = 13), least)
        val row = bounds(tuneRow())
        val names = (0 until 24).map { "${semitone(it)}, 1 beat" }
        fun laidOut(name: String) = compose.onAllNodesWithContentDescription(name).fetchSemanticsNodes().size == 1
        val at = (4 until 24 step 4).first {
            laidOut(names[it - 1]) && step(names[it - 1]).right.let { right -> right <= row.right - 40.dp && right >= row.right - 110.dp }
        }
        compose.runOnIdle { state.value = state.value.copy(caret = at + 1, selected = at) }
        compose.waitForIdle()
        val items = chromatic.line.items.toMutableList().apply { set(at, note(61, HoldLength.WHOLE)) }
        compose.runOnIdle { state.value = state.value.copy(score = score(items), held = Held(61, index = at)) }
        compose.waitForIdle()
        compose.runOnIdle { state.value = state.value.copy(held = null, selected = null) }
        compose.waitForIdle()
        assertTrue("let go, the caret on the card", bounds(caret()).isInside(bounds(tuneRow())))
    }

    /**
     * A key held on a chosen step whose head stands within half the knob's box of the right edge (the review of 2026-12-15, the
     * flute's twin of `PianoWritingTest`'s `a_key_let_go_on_a_chosen_step_…`): the chosen step holds the staff while the key
     * is down, where a key on a step not chosen moves it on for its head (`writingMove`'s held rule); let go, key and choice
     * together, the staff goes to the caret's anchor as after any write, the note before the step first, and the choice let go
     * is no tap, whose move would stop the caret just inside the right edge.
     */
    @Test
    fun a_key_held_on_a_chosen_step_at_the_right_edge_holds_the_staff_and_let_go_goes_to_the_anchor() {
        show(FluteUiState(score = chromatic, caret = 0), least)
        val names = (0 until 24).map { "${semitone(it)}, 1 beat" }
        // Placed, not only composed: a phone's row composes the next step ahead of the scroll, with no place yet.
        fun placed(name: String) = compose.onAllNodesWithContentDescription(name).fetchSemanticsNodes().singleOrNull()?.layoutInfo?.isPlaced == true
        val row = bounds(tuneRow())
        // The staff on a little, then back until a step's middle stands 13.5 dp inside the right edge: its head stands there or
        // 5 dp further on (a signed step), on the card and inside half the knob's box (27 dp) of its edge.
        val scroll = compose.onNode(hasScrollAction() and hasContentDescription("Your tune,", substring = true))
        scroll.performSemanticsAction(SemanticsActions.ScrollBy) { it(with(compose.density) { 100.dp.toPx() }, 0f) }
        compose.waitForIdle()
        val near = row.right - (StaffGeometry.CORNER_BUTTON / 4).dp
        val at = names.indices.last { placed(names[it]) && middleX(step(names[it])) <= near }
        val back = middleX(step(names[at])) - near
        scroll.performSemanticsAction(SemanticsActions.ScrollBy) { it(with(compose.density) { back.toPx() }, 0f) }
        compose.waitForIdle()
        assertNear("the step's middle 13.5 dp in", near, middleX(step(names[at])), tolerance = 0.5f)
        // Chosen, the caret after it (hidden while it is chosen).
        compose.runOnIdle { state.value = state.value.copy(caret = at + 1, selected = at) }
        compose.waitForIdle()
        val before = middleX(step(names[at - 1]))
        assertNear("the choice moves nothing", near, middleX(step(names[at])), tolerance = 0.5f)
        // A key held on it a half long: the steps after it a beat on, the caret after it past the edge; the staff stays.
        val items = chromatic.line.items.toMutableList().apply { set(at, note(61, HoldLength.HALF)) }
        compose.runOnIdle { state.value = state.value.copy(score = score(items), held = Held(61, index = at)) }
        compose.waitForIdle()
        assertNear("the chosen step holds the staff while its key is down", before, middleX(step(names[at - 1])), tolerance = 0.5f)
        // Let go: the choice goes with it, and the staff goes to the anchor, the note before the half at the row's start.
        compose.runOnIdle { state.value = state.value.copy(held = null, selected = null) }
        compose.waitForIdle()
        val now = bounds(tuneRow())
        assertTrue("the caret on the card", bounds(caret()).isInside(now))
        val first = names.indices.filter { placed(names[it]) && middleX(step(names[it])) >= now.left }.minBy { middleX(step(names[it])).value }
        assertEquals("the note before the half first", names[at - 1], names[first])
    }

    private fun tuneRow(name: String = "Your tune,") = compose.onNode(hasContentDescription(name, substring = true))

    // ---- The clef's and the bar lines' taps, and what a screen reader hears (since 2026-12-12, spec "Speech and words") ----

    private val cdefg: Score = score(listOf(60, 62, 64, 65, 67).map { note(it, HoldLength.QUARTER) }) // C D E F | G

    private fun clickLabel(name: String): String? =
        compose.onNodeWithContentDescription(name).fetchSemanticsNode().config.getOrNull(SemanticsActions.OnClick)?.label

    @Test
    fun a_tap_on_the_clef_calls_onClefTapped() {
        show(FluteUiState(score = cdefg))
        compose.onNodeWithContentDescription("Write before the first note").performTouchInput { click(Offset(width / 4f, height / 2f)) }
        assertEquals(1, clefTaps.size)
    }

    /**
     * The row's few dp before its first step, at its start, are the clef's (the stage gate's review of 2026-12-13): a tap
     * there puts the caret before the first step, never at the end, as the card beside the notes does. A first step under
     * 48 dp wide takes such a tap itself (a touch target is never less), so the step here is a whole note, wider.
     */
    @Test
    fun a_tap_just_before_the_first_step_is_the_clefs() {
        show(FluteUiState(score = score(listOf(note(60, HoldLength.WHOLE), note(62, HoldLength.QUARTER)))))
        val row = bounds(tuneRow())
        val first = step("C4, 4 beats")
        assertTrue("a step no touch target widens: $first", first.right - first.left >= 48.dp)
        assertTrue("room before the first step", first.left - row.left >= 3.dp)
        tuneRow().performTouchInput { click(Offset(1.dp.toPx(), height / 2f)) }
        assertEquals("the clef's", 1, clefTaps.size)
        assertEquals("not the card's", 0, stageTaps)
    }

    /**
     * The same before a first step narrower than 48 dp (the user's answer of 2026-12-15: "yes put caret in front of first note
     * in that case"): the step's touch target, never under 48 dp, reaches over that room, and a tap there is still the clef's.
     * A tap on the step itself is the step's.
     */
    @Test
    fun a_tap_just_before_a_short_first_step_is_the_clefs_and_one_on_it_the_steps() {
        val taps = mutableListOf<Int>()
        onStep = { taps += it }
        show(FluteUiState(score = cdefg))
        val row = bounds(tuneRow())
        val first = step("C4, 1 beat")
        val width = first.right - first.left
        assertTrue("a step a touch target widens: $first", width < 48.dp)
        assertTrue("its touch target reaches over the room before it: $first in $row", first.left - row.left - 1.dp < (48.dp - width) / 2)
        tuneRow().performTouchInput { click(Offset(1.dp.toPx(), height / 2f)) }
        assertEquals("the clef's", 1, clefTaps.size)
        assertEquals("not the step's", emptyList<Int>(), taps)
        assertEquals("not the card's", 0, stageTaps)
        compose.onNodeWithContentDescription("C4, 1 beat").performTouchInput { click(center) }
        assertEquals("on the step, the step's", listOf(0), taps)
        assertEquals("on the step, not the clef's", 1, clefTaps.size)
    }

    // ---- A tap brings the caret into view (the user's answer of 2026-12-15: "it should behave exactly same as text editors,
    // user can scroll and leave caret outside of viewport, but if user tap caret should be there") ----

    /** The clef's tap with the tune's start off the card: the staff goes to the start, the caret before the first step on it. */
    @Test
    fun a_tap_on_the_clef_brings_the_caret_before_the_first_step_into_view() {
        show(FluteUiState(score = chromatic), least) // writing opens at the end
        compose.onAllNodesWithContentDescription("${semitone(0)}, 1 beat").assertCountEquals(0)
        compose.runOnIdle { state.value = state.value.copy(caret = 0) } // what the clef's tap makes of it (`onClefTapped`)
        compose.waitForIdle()
        val row = bounds(tuneRow())
        assertTrue("the caret on the card", bounds(caret()).isInside(row))
        assertTrue("the first step on the card", step("${semitone(0)}, 1 beat").isInside(row))
    }

    /** The card's tap beside the notes with the tune's end off the card: the staff goes to the end, the caret on it. */
    @Test
    fun a_tap_on_the_card_brings_the_caret_at_the_end_into_view() {
        show(FluteUiState(score = chromatic, caret = 0), least) // opens at the caret, the start
        compose.onAllNodesWithContentDescription("${semitone(23)}, 1 beat").assertCountEquals(0)
        compose.runOnIdle { state.value = state.value.copy(caret = null) } // what the card's tap makes of it (`onStageTapped`)
        compose.waitForIdle()
        assertTrue("the caret at the end on the card", bounds(caret()).isInside(bounds(tuneRow())))
    }

    /**
     * A tap on a step cut at the row's right edge: the caret after it would be off the card, so the staff moves on only as far as
     * the caret needs, as a text editor does, and a second tap at the same spot still lands on that step and chooses it (why
     * the staff stood still for every tap until 2026-12-15). A whole note, with 40 to 100 dp of it on the card.
     */
    @Test
    fun a_tap_on_a_step_cut_at_the_right_edge_brings_the_caret_into_view_and_a_second_tap_there_chooses_it() {
        val taps = tapTable()
        var cut: Int? = null
        for (quarters in 0..3) {
            // A few quarters, then whole notes, every step named apart.
            val tune = score((0 until quarters).map { note(60 + it, HoldLength.QUARTER) } + (quarters until quarters + 6).map { note(60 + it, HoldLength.WHOLE) })
            show(FluteUiState(score = tune, caret = 0), least)
            val row = bounds(tuneRow())
            cut = (quarters until quarters + 6).firstOrNull { i ->
                val name = "${semitone(i)}, 4 beats"
                compose.onAllNodesWithContentDescription(name).fetchSemanticsNodes().size == 1 &&
                    step(name).let { it.right > row.right && it.left in (row.right - 100.dp)..(row.right - 40.dp) }
            }
            if (cut != null) break
        }
        val at = checkNotNull(cut) { "no whole note stands across the right edge" }
        val name = "${semitone(at)}, 4 beats"
        val row = bounds(tuneRow())
        val x = (step(name).left + row.right) / 2
        tuneRow().performTouchInput { click(Offset((x - row.left).toPx(), height / 2f)) }
        compose.waitForIdle()
        assertEquals("the whole note was tapped", listOf(at), taps)
        assertTrue("the caret after it on the card", bounds(caret()).isInside(bounds(tuneRow())))
        tuneRow().performTouchInput { click(Offset((x - row.left).toPx(), height / 2f)) }
        compose.waitForIdle()
        assertEquals("both taps on the whole note", listOf(at, at), taps)
        assertEquals("the second tap chose it", at, state.value.selected)
    }

    /**
     * A quarter cut at the right edge, tapped twice 3 dp inside the row's edge: the staff moves on only until the caret after
     * it is on the card, so the spot is still on that quarter for the second tap (seen on 2026-12-15: a move that stood the
     * caret 14 dp in put the same spot on the next step).
     */
    @Test
    fun a_quarter_cut_at_the_right_edge_tapped_twice_at_the_edge_is_chosen() {
        val taps = tapTable()
        val (at, x) = quarterCutAtTheEdge()
        repeat(2) {
            tuneRow().performTouchInput { click(Offset(x.toPx(), height / 2f)) }
            compose.waitForIdle()
        }
        assertEquals("both taps on the quarter", listOf(at, at), taps)
        assertEquals("the second tap chose it", at, state.value.selected)
    }

    /**
     * The same two taps a child's quick 150 ms apart: the staff's move for the first is over before the second comes, as a row
     * still scrolling takes a finger's down for itself (`PageSwipe`'s lesson, `CLAUDE.md`) and the second tap was lost.
     */
    @Test
    fun a_quick_second_tap_on_a_quarter_cut_at_the_right_edge_still_chooses_it() {
        val taps = tapTable()
        val (at, x) = quarterCutAtTheEdge()
        compose.mainClock.autoAdvance = false
        tuneRow().performTouchInput { click(Offset(x.toPx(), height / 2f)) }
        compose.mainClock.advanceTimeBy(150)
        tuneRow().performTouchInput { click(Offset(x.toPx(), height / 2f)) }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertEquals("both taps on the quarter", listOf(at, at), taps)
        assertEquals("the second tap chose it", at, state.value.selected)
    }

    /**
     * Taps on steps go through the writer's table (`CaretTaps`, which `tapStep` applies): the caret after the step, a second tap
     * there chooses it. Says the taps. A bar line's tap is the tap on the step before it, by the same table.
     */
    private fun tapTable(): MutableList<Int> {
        val taps = mutableListOf<Int>()
        val table = { index: Int ->
            val now = state.value
            val after = CaretTaps.tap(index, now.selected, now.caretAt)
            state.value = now.copy(selected = after.selected, caret = after.caret)
        }
        onStep = { index ->
            taps += index
            table(index)
        }
        onBar = table
        return taps
    }

    /**
     * [chromatic] shown from its start at 360 dp, after a few C♯4 quarters that move it along (a sign's room each beside a
     * beat's), until a quarter stands across the row's right edge with 5 to 25 dp of it on the card: its index in the tune
     * shown and a spot on it 3 dp inside the row's edge, from the row's left.
     */
    private fun quarterCutAtTheEdge(): Pair<Int, androidx.compose.ui.unit.Dp> {
        for (lead in (0..3).map { count -> List(count) { note(61, HoldLength.QUARTER) } }) {
            show(FluteUiState(score = score(lead + chromatic.line.items), caret = 0), least)
            val row = bounds(tuneRow())
            val cut = (0 until 24).firstOrNull { i ->
                val name = "${semitone(i)}, 1 beat"
                compose.onAllNodesWithContentDescription(name).fetchSemanticsNodes().size == 1 &&
                    step(name).let { it.right > row.right + 2.dp && it.left in (row.right - 25.dp)..(row.right - 5.dp) }
            }
            if (cut != null) return (lead.size + cut) to (row.right - row.left - 3.dp)
        }
        error("no quarter stands across the right edge")
    }

    /**
     * A quarter that ends a bar, cut at the row's right edge, tapped twice a child's quick 150 ms apart 3 dp inside the edge: the
     * first brings the caret, which stands on the bar line after the quarter, into view, and the quarter's own edge is then
     * 7.5 dp in, so a second tap that finds the row moved lands on the bar line's slot and not on the quarter. A bar line's tap is
     * the tap on the step before it (since 2026-12-15), so the quarter is chosen whichever the second tap lands on.
     */
    @Test
    fun a_quarter_that_ends_a_bar_cut_at_the_right_edge_is_chosen_by_a_quick_second_tap_at_the_same_spot() {
        val taps = tapTable()
        val (at, x) = barEndingQuarterCutAtTheEdge()
        compose.mainClock.autoAdvance = false
        tuneRow().performTouchInput { click(Offset(x.toPx(), height / 2f)) }
        compose.mainClock.advanceTimeBy(150)
        tuneRow().performTouchInput { click(Offset(x.toPx(), height / 2f)) }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertEquals("both taps on the quarter or on the bar line after it", listOf(at, at), taps + barTaps)
        assertEquals("the second tap chose it", at, state.value.selected)
    }

    /**
     * The same two taps with the staff's move for the first over before the second comes: the quarter's own edge is 7.5 dp in,
     * so the second tap lands on the bar line's slot after it (`onBarTapped` with the quarter's index), and that chooses it.
     */
    @Test
    fun a_quarter_that_ends_a_bar_cut_at_the_right_edge_is_chosen_by_a_second_tap_on_the_bar_line_after_it() {
        val taps = tapTable()
        val (at, x) = barEndingQuarterCutAtTheEdge()
        tuneRow().performTouchInput { click(Offset(x.toPx(), height / 2f)) }
        compose.waitForIdle()
        assertEquals("the first tap is the quarter's", listOf(at), taps)
        assertTrue("the caret, on the bar line after it, on the card", bounds(caret()).isInside(bounds(tuneRow())))
        assertNull("nothing chosen yet", state.value.selected)
        tuneRow().performTouchInput { click(Offset(x.toPx(), height / 2f)) }
        compose.waitForIdle()
        assertEquals("the second tap landed on the bar line after the quarter", listOf(at), barTaps)
        assertEquals("not on the quarter", listOf(at), taps)
        assertEquals("a bar line's tap chose the step before it", at, state.value.selected)
        tuneRow().performTouchInput { click(Offset(x.toPx(), height / 2f)) }
        compose.waitForIdle()
        assertNull("a third lets it go", state.value.selected)
        assertEquals(listOf(at, at), barTaps)
    }

    /**
     * Some tune shown from its start at 360 dp until a quarter that ends a bar stands across the row's right edge with 5 to 25 dp
     * of it on the card (the tune: C4 and C♯4 quarters, then [chromatic] from D4, so a sign's room moves the rest): its index in
     * the tune shown and a spot on it 3 dp inside the row's edge, from the row's left.
     */
    private fun barEndingQuarterCutAtTheEdge(): Pair<Int, androidx.compose.ui.unit.Dp> {
        for (lead in 0..7) {
            for (signed in 0..lead) {
                val before = List(lead - signed) { note(60, HoldLength.QUARTER) } + List(signed) { note(61, HoldLength.QUARTER) }
                show(FluteUiState(score = score(before + chromatic.line.items.drop(2)), caret = 0), least)
                val row = bounds(tuneRow())
                val cut = (2 until 24).firstOrNull { i ->
                    val name = "${semitone(i)}, 1 beat"
                    (lead + i - 2 + 1) % 4 == 0 && compose.onAllNodesWithContentDescription(name).fetchSemanticsNodes().size == 1 &&
                        step(name).let { it.right > row.right + 2.dp && it.left in (row.right - 25.dp)..(row.right - 5.dp) }
                }
                if (cut != null) return (lead + cut - 2) to (row.right - row.left - 3.dp)
            }
        }
        error("no quarter that ends a bar stands across the right edge")
    }

    @Test
    fun a_tap_on_a_bar_line_calls_onBarTapped_with_the_step_before_it() {
        show(FluteUiState(score = cdefg))
        val bar = (step("F4, 1 beat").right + step("G4, 1 beat").left) / 2
        val row = bounds(tuneRow())
        tuneRow().performTouchInput { click(Offset((bar - row.left).toPx(), height / 2f)) }
        assertEquals(listOf(3), barTaps)
    }

    // ---- Names that fit (2026-12-17, four more languages: a step widens for its name, the user's pick B) ----

    private val dMajor: Score = score(listOf(62, 64, 66, 67, 69, 71, 73, 74).map { note(it, HoldLength.QUARTER) }, key = KeySignature(2))
    private val aMajor: Score = score(listOf(69, 68, 73, 76, 73, 68, 69, 81).map { note(it, HoldLength.QUARTER) }, key = KeySignature(3))

    /** D major with D6 and C7 added: the staff is drawn smaller. */
    private val dHigh: Score = score(listOf(62, 64, 66, 67, 69, 71, 73, 74, 86, 96).map { note(it, HoldLength.QUARTER) }, key = KeySignature(2))

    @Test
    fun names_are_whole_at_every_staff_scale_in_every_language() {
        val misses = mutableListOf<String>()
        for (locale in APP_LOCALES) {
            for (size in listOf(a55, least)) {
                for (fontScale in listOf(1f, 2f)) {
                    for ((what, tune) in listOf("D major" to dMajor, "A major" to aMajor, "to c⁴" to dHigh)) {
                        show(FluteUiState(score = tune), size, locale, fontScale)
                        runCatching { compose.assertStaffNamesWhole("${locale.language} $size ×$fontScale $what") }.onFailure { misses += it.message ?: it.toString() }
                    }
                }
            }
        }
        assertNoMisses(misses)
    }

    /**
     * A letter key's name shrinks to stand whole inside its outline, as a signed key's does (2026-12-17, four more languages:
     * "Sol³" was cut on a 360 dp phone, and every letter key at twice the text), the flute's keys and the 🎹's; an English key
     * where its name fits keeps its 22 sp.
     */
    @Test
    fun a_letter_keys_name_stands_whole_inside_its_key() {
        val empty = FluteUiState(score = score(emptyList()))
        val misses = mutableListOf<String>()
        for (locale in APP_LOCALES) {
            for (size in listOf(a55, least)) {
                for (fontScale in listOf(1f, 2f)) {
                    for (part in listOf(Part.FLUTE, Part.PIANO)) {
                        show(empty.copy(writing = part), size, locale, fontScale)
                        runCatching { compose.assertKeyNamesInside("${locale.language} $size ×$fontScale $part", atLeast = 7) }.onFailure { misses += it.message ?: it.toString() }
                    }
                }
            }
        }
        assertNoMisses(misses)
        show(empty)
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText("G4", useUnmergedTree = true).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        assertEquals("G4 at 22 sp", 22f, layouts.single().drawnFontSize().value, 0.05f)
    }

    @Test
    fun a_tap_on_a_widened_step_chooses_it() {
        val es = Locale.forLanguageTag("es")
        show(FluteUiState(score = cdefg, caret = 2), locale = es)
        val taps = tapTable()
        val g = step("Sol3, 1 tiempo")
        val row = bounds(tuneRow("Tu canción,"))
        // At the widened step's left, in the room its name took: the step's, not F's before it.
        repeat(2) {
            tuneRow("Tu canción,").performTouchInput { click(Offset((g.left + 3.dp - row.left).toPx(), height / 2f)) }
            compose.waitForIdle()
        }
        assertEquals("both taps on Sol", listOf(4, 4), taps)
        assertEquals("the first put the caret after it", 5, state.value.caret)
        assertEquals("the second chose it", 4, state.value.selected)
    }

    @Test
    fun rooms_follow_the_language() {
        show(FluteUiState(score = cdefg))
        val english = step("G4, 1 beat")
        show(FluteUiState(score = cdefg), locale = Locale.forLanguageTag("es"))
        val spanish = step("Sol3, 1 tiempo")
        assertTrue("Sol's step (${spanish.right - spanish.left}) is wider than G's (${english.right - english.left})",
            spanish.right - spanish.left > english.right - english.left + 1.dp)
        show(FluteUiState(score = cdefg))
        assertSameBounds("back in English, G's step as it was", english, step("G4, 1 beat"), tolerance = 0.5f)
    }

    @Test
    fun a_tap_on_a_step_calls_onStepTapped() {
        val taps = mutableListOf<Int>()
        onStep = { taps += it }
        show(FluteUiState(score = cdefg))
        compose.onNodeWithContentDescription("D4, 1 beat").performTouchInput { click(center) }
        assertEquals(listOf(1), taps)
        assertTrue("a step's tap is the step's", clefTaps.isEmpty() && barTaps.isEmpty())
    }

    @Test
    fun a_step_says_write_after_it_or_change_it_when_the_caret_stands_after_it() {
        show(FluteUiState(score = score(listOf(60, 62, 64).map { note(it, HoldLength.QUARTER) }), caret = 1))
        assertEquals("Change this note", clickLabel("C4, 1 beat"))
        assertEquals("Write after this note", clickLabel("D4, 1 beat"))
        // A chosen step says change it, and selected.
        show(FluteUiState(score = score(listOf(60, 62, 64).map { note(it, HoldLength.QUARTER) }), selected = 2, caret = 3))
        assertEquals("Change this note", clickLabel("E4, 1 beat"))
        assertEquals("Write after this note", clickLabel("C4, 1 beat"))
    }

    /**
     * The sponge says what it erases (the stage gate's review of 2026-12-13): with the caret before the end, the note before
     * it, not "the last note"; at the end, and on the piano's keys, the last note; a step chosen, that step.
     */
    @Test
    fun the_sponge_says_what_it_erases() {
        val three = score(listOf(60, 62, 64).map { note(it, HoldLength.QUARTER) })
        show(FluteUiState(score = three, caret = 1))
        compose.onNodeWithContentDescription("Erase the note before where the next note goes").assertExists()
        compose.onNodeWithContentDescription("Erase the last note").assertDoesNotExist()
        show(FluteUiState(score = three))
        compose.onNodeWithContentDescription("Erase the last note").assertExists()
        show(FluteUiState(score = three, caret = 3))
        compose.onNodeWithContentDescription("Erase the last note").assertExists()
        show(FluteUiState(score = three, selected = 0, caret = 1))
        compose.onNodeWithContentDescription("Erase the chosen note").assertExists()
        show(FluteUiState(score = three, caret = 1, writing = Part.PIANO))
        compose.onNodeWithContentDescription("Erase the note before where the next note goes").assertDoesNotExist()
    }

    /**
     * A 🧽 held from mid-tune backspaces to the start and stops there (the stage gate's review of 2026-12-13): the notes after
     * the caret stay, the sponge is off, and the hold asks nothing more of it. The fake erases as the view model does, the
     * step before the caret, and answers false when nothing was erased.
     */
    @Test
    fun a_held_sponge_backspaces_to_the_start_and_stops_with_the_notes_after_it_left() {
        show(FluteUiState(score = cdefg, caret = 2))
        var erases = 0
        onErase = {
            erases++
            val now = state.value
            if (now.caretAt == 0) {
                false
            } else {
                val items = now.score.line.items.toMutableList().apply { removeAt(now.caretAt - 1) }
                state.value = now.copy(score = score(items), caret = now.caretAt - 1)
                true
            }
        }
        val sponge = compose.onNodeWithContentDescription("Erase the note before where the next note goes")
        compose.mainClock.autoAdvance = false
        sponge.performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(2_000)
        sponge.performTouchInput { up() }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertEquals("the notes after the caret are left", cdefg.line.items.drop(2), state.value.score.line.items)
        assertEquals(0, state.value.caret)
        assertEquals("the two before the caret, and nothing asked after", 2, erases)
        sponge.assertIsNotEnabled()
    }

    @Test
    fun the_clef_says_write_before_the_first_note() {
        show(FluteUiState(score = cdefg))
        assertEquals("Write before the first note", clickLabel("Write before the first note"))
        // Not on the empty staff, where there is no first note.
        show(FluteUiState(score = score(emptyList())))
        compose.onNodeWithContentDescription("Write before the first note").assertDoesNotExist()
    }

    /** c¹ to h², a quarter each. */
    private val chromatic: Score = score((60..83).map { note(it, HoldLength.QUARTER) })

    /** The name of [chromatic]'s step [index], in the app's one spelling. */
    private fun semitone(index: Int): String =
        listOf("C", "C♯", "D", "E♭", "E", "F", "F♯", "G", "G♯", "A", "B♭", "B")[index % 12] + (4 + index / 12)

    /** The name the long tune's step [index] has: C4 to B5, then C4 to B5 again. */
    private fun noteName(index: Int): String = listOf("C", "D", "E", "F", "G", "A", "B")[index % 7] + (4 + index / 7 % 2)

    // ---- The keys fill the room (stage 4, 2026-12-11; spec "The writing screen (upright)", plan calls 6 and 7) ----

    private val letterNames = listOf("C4", "D4", "E4", "F4", "G4", "A4", "B4")

    /** The six tools, left to right: ♯♭ ⌒ and the sticker key, 💤 😮‍💨, 🧽. */
    private val toolNames = listOf(
        "Sharp or flat for the next note", "Join to the next note", "Marks, loud and soft", "Rest", "Breathe", "Erase the last note",
    )

    private fun key(name: String) = bounds(compose.onNodeWithContentDescription(name))

    @Test
    fun the_pills_are_48_tall_and_the_letter_keys_take_the_rest_at_618_x_360_and_651_x_412() {
        // Call 6: 89 on the least tab, 122 on the A55 (94 and 127 until stage 5 gave the row its 8 dp of air and took the gap
        // under it); the pills 48 (40 until stage 4), the tools a key's 58.
        for ((size, letter) in listOf(least to 89f, a55 to 122f)) {
            show(FluteUiState(score = twoNotes), size)
            val pill = key("Octave 4")
            // A pill's node is its touch area: the pill, its 3 dp shadow and the 8 dp under it.
            assertNear("$size: a pill's touch area", (48 + 3 + 8).dp, pill.bottom - pill.top, tolerance = 0.5f)
            // A pixel or two of rounding (the five rows over the keys each round to whole pixels at 2.625: 232.4 dp at 618, not
            // 233), so a size is held within a dp; the fill below is held to half a dp.
            for (name in letterNames) assertNear("$size: $name's height", letter.dp, key(name).let { it.bottom - it.top }, tolerance = 1f)
            for (name in toolNames) assertNear("$size: $name's height", 58.dp, key(name).let { it.bottom - it.top }, tolerance = 1f)
            // The keys fill their room exactly: the pills start at its top, the tools' shadow ends at its foot.
            val keys = bounds(compose.onNodeWithContentDescription("Flute keys"))
            assertNear("$size: the pills start the keys' room", keys.top, pill.top, tolerance = 0.5f)
            assertNear("$size: the tools' shadow ends the keys' room", keys.bottom, key("Erase the last note").bottom + 5.dp, tolerance = 0.5f)
            val tab = bounds(compose.onNodeWithTag(TAB))
            assertNear("$size: the keys end at the tab's padding", tab.bottom - 16.dp, keys.bottom, tolerance = 0.5f)
        }
    }

    @Test
    fun at_the_least_587_the_keys_fill_the_tab_and_under_it_the_screen_scrolls() {
        // The screen's choice (`keysRoom` against the keys' least) and the room the keys are given agree at the line: at 587 (582 until stage 5) the
        // letters are 58, nothing scrolls and the keys end at the tab's padding; at 586 the screen scrolls to the keys' least.
        val writing = compose.onNodeWithTag(WRITING_SCREEN_TAG)
        show(FluteUiState(score = twoNotes), DpSize(360.dp, 587.dp))
        assertFalse("at 587 nothing scrolls", writing.fetchSemanticsNode().config.contains(SemanticsActions.ScrollBy))
        assertNear("at 587 the letters keep 58", 58.dp, key("C4").let { it.bottom - it.top }, tolerance = 1f)
        val keys = bounds(compose.onNodeWithContentDescription("Flute keys"))
        assertNear("at 587 the keys end at the tab's padding", bounds(compose.onNodeWithTag(TAB)).bottom - 16.dp, keys.bottom, tolerance = 0.5f)
        val sponge = key("Erase the last note")
        assertTrue("at 587 the tools' shadow inside the keys, ${sponge.bottom} + 5 against ${keys.bottom}", sponge.bottom + 5.dp <= keys.bottom + 0.5.dp)
        assertNear("at 587 the tools a key's height", 58.dp, sponge.bottom - sponge.top, tolerance = 1f)
        show(FluteUiState(score = twoNotes), DpSize(360.dp, 586.dp))
        assertTrue("at 586 the screen scrolls", writing.fetchSemanticsNode().config.contains(SemanticsActions.ScrollBy))
        assertNear("at 586 the letters keep 58", 58.dp, key("C4").let { it.bottom - it.top }, tolerance = 1f)
    }

    @Test
    fun the_tools_stand_in_three_groups_the_sponge_alone_at_the_right_end() {
        for (size in listOf(least, a55)) {
            show(FluteUiState(score = twoNotes), size)
            val letters = letterNames.map(::key)
            val tools = toolNames.map(::key)
            for (tool in tools) assertNear("$size: the tools stand in one row", tools[0].top, tool.top, tolerance = 0.5f)
            assertTrue("$size: the tools under the letters", tools[0].top >= letters[0].bottom)
            assertNear("$size: ♯♭ starts the row under C", letters[0].left, tools[0].left, tolerance = 0.5f)
            assertNear("$size: 🧽 ends the row under B", letters[6].right, tools[5].right, tolerance = 0.5f)
            val widths = tools.map { it.right - it.left }
            for (w in widths) {
                assertNear("$size: every tool one width", widths[0], w, tolerance = 0.5f)
                assertTrue("$size: a tool is at most 50 wide, was $w", w <= 50.5.dp)
            }
            val gaps = tools.zipWithNext { a, b -> b.left - a.right }
            // Inside a group a key's gap; between the groups, the same room either side of 💤 😮‍💨, at least 16.
            for (inside in listOf(0, 1, 3)) assertNear("$size: the gap inside a group ($inside)", 6.dp, gaps[inside], tolerance = 0.5f)
            assertTrue("$size: the groups at least 16 apart, were ${gaps[2]} and ${gaps[4]}", gaps[2] >= 15.5.dp && gaps[4] >= 15.5.dp)
            // The row's spare pixels are shared by whole pixels: one gap may be a pixel wider.
            assertNear("$size: the two group gaps alike", gaps[2], gaps[4], tolerance = 1f)
        }
        // On the A55 the tools are 50 wide and the groups 27 apart.
        assertNear("a tool on the A55", 50.dp, key("Rest").let { it.right - it.left }, tolerance = 0.5f)
    }

    @Test
    fun the_octave_pills_are_whole_in_every_language_at_360_dp_and_twice_the_text() {
        // Review focus 5: the pills' names keep their size in dp (22, shrinking to 10 where a pill is narrow) and nothing passes the edge.
        val misses = mutableListOf<String>()
        for (locale in APP_LOCALES) {
            val own = resources(locale)
            show(FluteUiState(score = twoNotes), least, locale, fontScale = 2f)
            val tab = bounds(compose.onNodeWithTag(TAB))
            for (octave in FluteNotes.OCTAVES) {
                // The pill reads its octave's lowest and highest white note, as the keys write them: "c1–h1", "C4–B4", "Do3–Si3", or one name alone.
                val low = FluteNotes.whiteIn(0, octave)
                val high = (6 downTo 0).firstNotNullOf { FluteNotes.inOctave(it, signed = false, octave = octave) }
                val name = if (high == low) noteLabel(own, low) else noteLabel(own, low) + "–" + noteLabel(own, high)
                runCatching {
                    // Asked whole as any word (the default scale): a pill's name is sized in dp, so even c⁴ alone must not clip.
                    assertWhole("${locale.language}: the pill $name", compose.onNodeWithText(name, useUnmergedTree = true))
                    val pill = key(own.getString(R.string.flute_octave, noteLabelParts(own, low).second))
                    assertTrue("${locale.language}: the pill $name ($pill) inside the tab's sides", pill.left >= tab.left + 20.dp - 0.5.dp && pill.right <= tab.right - 20.dp + 0.5.dp)
                    assertNear("${locale.language}: the pill $name's touch area at twice the text", (48 + 3 + 8).dp, pill.bottom - pill.top, tolerance = 0.5f)
                }.onFailure { misses += it.message ?: it.toString() }
            }
        }
        assertNoMisses(misses)
    }

    private companion object {
        const val TAB = "tab"
    }
}
