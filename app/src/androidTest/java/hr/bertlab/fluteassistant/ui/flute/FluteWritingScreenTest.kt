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
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import hr.bertlab.fluteassistant.ui.common.StageCorner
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
        for ((locale, word) in listOf(Locale.ENGLISH to "OK", Locale.forLanguageTag("hr") to "U redu")) {
            show(FluteUiState(score = twoNotes), a55, locale, fontScale = 1f)
            val once = bounds(compose.onNodeWithText(word, useUnmergedTree = true)).let { it.bottom - it.top }
            show(FluteUiState(score = twoNotes), a55, locale, fontScale = 2f)
            val twice = bounds(compose.onNodeWithText(word, useUnmergedTree = true)).let { it.bottom - it.top }
            assertNear("$locale: the word's height at twice the text", once, twice, tolerance = 1f)
            assertWhole("$locale: OK", compose.onNodeWithText(word, useUnmergedTree = true), textScale = 2f)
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
        assertTrue("the top row is in the tab", bounds(tabs()).top >= tab.top)
    }

    @Test
    fun ok_is_whole_in_croatian_at_360_dp_and_twice_the_text() {
        show(FluteUiState(score = twoNotes), least, Locale.forLanguageTag("hr"), fontScale = 2f)
        assertWhole("OK in Croatian", compose.onNodeWithText("U redu", useUnmergedTree = true), textScale = 2f)
        compose.onNodeWithContentDescription("Gotovo s pisanjem").assertExists()
        assertTrue("OK stays clear of the tabs", bounds(tabs()).right <= bounds(compose.onNodeWithContentDescription("Gotovo s pisanjem")).left)
        // Nothing passes the edge: OK and the tabs stay inside the tab's 20 dp sides (Review focus 5).
        val tab = bounds(compose.onNodeWithTag(TAB))
        assertTrue("OK inside the tab's side", bounds(compose.onNodeWithContentDescription("Gotovo s pisanjem")).right <= tab.right - 20.dp + 0.5.dp)
        assertTrue("the tabs inside the tab's side", bounds(tabs()).left >= tab.left + 20.dp - 0.5.dp)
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
    fun the_octave_pills_are_whole_in_croatian_at_360_dp_and_twice_the_text() {
        // Review focus 5: the pills' names keep their size in dp (22, shrinking to 10 where a pill is narrow) and nothing passes the edge.
        show(FluteUiState(score = twoNotes), least, Locale.forLanguageTag("hr"), fontScale = 2f)
        val tab = bounds(compose.onNodeWithTag(TAB))
        for ((label, name) in listOf("1" to "c1–h1", "2" to "c2–h2", "3" to "c3–h3", "4" to "c4")) {
            // Asked whole as any word (the default scale): a pill's name is sized in dp, so even c⁴ alone must not clip.
            assertWhole("the pill $name", compose.onNodeWithText(name, useUnmergedTree = true))
            val pill = key("Oktava $label")
            assertTrue("the pill $name ($pill) inside the tab's sides", pill.left >= tab.left + 20.dp - 0.5.dp && pill.right <= tab.right - 20.dp + 0.5.dp)
            assertNear("the pill $name's touch area at twice the text", (48 + 3 + 8).dp, pill.bottom - pill.top, tolerance = 0.5f)
        }
    }

    private companion object {
        const val TAB = "tab"
    }
}
