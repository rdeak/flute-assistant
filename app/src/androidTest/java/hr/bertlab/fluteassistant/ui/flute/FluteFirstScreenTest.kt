// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsNotEnabled
import hr.bertlab.fluteassistant.domain.flute.Refusal
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import hr.bertlab.fluteassistant.ui.common.StageCorner
import hr.bertlab.fluteassistant.ui.common.assertWholeWords
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasParent
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.click
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.bertlab.fluteassistant.domain.edit.HoldLength
import hr.bertlab.fluteassistant.domain.edit.Part
import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import hr.bertlab.fluteassistant.domain.score.Articulation
import hr.bertlab.fluteassistant.domain.score.Loudness
import hr.bertlab.fluteassistant.domain.score.Hairpin
import hr.bertlab.fluteassistant.domain.score.Hand
import hr.bertlab.fluteassistant.domain.score.Marks
import hr.bertlab.fluteassistant.domain.score.PianoNote
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Pitch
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
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The first screen (since 2026-12-10, spec `2026-12-10-flute-tab-redesign-design.md`, "The first screen (upright)"; plan,
 * Task 3): the knob alone on the speed row, the page with the tune (no names at rest), the piano's half or the 🎹 ＋ strip,
 * the tune's tab on the page's top edge (since stage 2), and Play and Listen to me. A tap on the lines opens writing.
 */
@RunWith(AndroidJUnit4::class)
class FluteFirstScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private lateinit var state: MutableState<FluteUiState>
    private lateinit var shown: ShownView
    private val writeOpens = mutableListOf<Part>()
    private var speedOpens = 0
    private var slotOpens = 0
    private var refusedSeen = 0
    private val back = BackKey()

    /** The A55's tab as the plan's table counts it, and the least tab on a 360 dp phone. */
    private val a55 = DpSize(412.dp, 651.dp)
    private val least = DpSize(360.dp, 618.dp)

    /** Fourteen quarter notes from c¹, each its own name: long enough to scroll on any phone. */
    private val long: Score = score((0 until 14).map { note(listOf(60, 62, 64, 65, 67, 69, 71)[it % 7] + 12 * (it / 7), HoldLength.QUARTER) })

    private val twoNotes: Score = score(listOf(note(67, HoldLength.QUARTER), note(69, HoldLength.HALF)))

    /** A piano under [long]: a beat each, its upper hand [long]'s own note and its lower C3, so only its first has a C4. */
    private val longPiano: PianoPart = PianoPart.of(
        (0 until 14).flatMap { beat ->
            val at = PianoTime(beat * PianoTime.PER_QUARTER)
            val quarter = PianoTime(PianoTime.PER_QUARTER)
            val upper = listOf(60, 62, 64, 65, 67, 69, 71)[beat % 7] + 12 * (beat / 7)
            listOf(PianoNote(Pitch.of(upper), at, quarter, Hand.UPPER), PianoNote(Pitch.of(48), at, quarter, Hand.LOWER))
        },
    )

    /** A piano under [twoNotes]: a chord a beat in both hands, three beats. */
    private val piano: PianoPart = PianoPart.of(
        (0 until 3).flatMap { beat ->
            val at = PianoTime(beat * PianoTime.PER_QUARTER)
            val quarter = PianoTime(PianoTime.PER_QUARTER)
            listOf(PianoNote(Pitch.of(60), at, quarter, Hand.UPPER), PianoNote(Pitch.of(48), at, quarter, Hand.LOWER))
        },
    )

    /** The tab's size, the language and the text's scale. */
    private data class Frame(val size: DpSize, val locale: Locale, val fontScale: Float)

    private lateinit var frame: MutableState<Frame>

    /** Shows [initial] on the first screen; a second call in a test changes what the one content shows. */
    private fun show(initial: FluteUiState, size: DpSize = a55, locale: Locale = Locale.ENGLISH, fontScale: Float = 1f) {
        writeOpens.clear()
        if (::state.isInitialized) {
            compose.runOnIdle {
                state.value = initial
                frame.value = Frame(size, locale, fontScale)
                shown.view = FluteView.FIRST
            }
            compose.waitForIdle()
            return
        }
        state = mutableStateOf(initial)
        frame = mutableStateOf(Frame(size, locale, fontScale))
        shown = ShownView(FluteView.FIRST)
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
                                onWriteOpen = {
                                    writeOpens += it
                                    shown.openWriting(it)
                                },
                                onWriteDone = { shown.view = FluteView.FIRST },
                                onPart = { shown.part = it },
                                onSpeedOpen = {
                                    speedOpens++
                                    shown.view = FluteView.SPEED
                                },
                                onSpeedDone = { shown.view = FluteView.FIRST },
                                onSlotsOpen = { slotOpens++ },
                                onRefusedSeen = {
                                    refusedSeen++
                                    state.value = state.value.copy(refused = null)
                                },
                            ),
                        )
                    }
                }
            }
        }
    }

    private fun knob() = compose.onNodeWithContentDescription("Speed: Rabbit, tap to change")
    private fun page() = compose.onNodeWithTag(FLUTE_PAGE_TAG)
    private fun play() = compose.onNodeWithText("Play")
    private fun fluteRow(notes: Int) = compose.onNodeWithContentDescription(if (notes == 1) "Your tune, 1 note" else "Your tune, $notes notes")

    /** The steps of the flute's row now laid out, left to right, by what a screen reader hears of each. */
    private fun steps(notes: Int): List<Pair<Dp, String>> =
        compose.onAllNodes(hasParent(hasContentDescription(if (notes == 1) "Your tune, 1 note" else "Your tune, $notes notes")))
            .fetchSemanticsNodes()
            .mapNotNull { node ->
                val key = androidx.compose.ui.semantics.SemanticsProperties.ContentDescription
                val said = if (key in node.config) node.config[key].firstOrNull() else null
                if (said == null) return@mapNotNull null
                with(compose.density) { node.boundsInRoot.left.toDp() } to said
            }
            .sortedBy { it.first.value }

    /** The piano writing row's steps now laid out, left to right, by what a screen reader hears of each. */
    private fun pianoSteps(steps: Int): List<String> = pianoStepsAt(steps).map { it.second }

    /** The same, each with its left edge. */
    private fun pianoStepsAt(steps: Int): List<Pair<Dp, String>> =
        compose.onAllNodes(hasParent(hasContentDescription("Your piano, $steps notes")))
            .fetchSemanticsNodes()
            .mapNotNull { node ->
                val key = androidx.compose.ui.semantics.SemanticsProperties.ContentDescription
                val said = if (key in node.config) node.config[key].firstOrNull() else null
                said?.takeIf { it.isNotEmpty() }?.let { with(node.layoutInfo.density) { node.boundsInRoot.left.toDp() } to it }
            }
            .sortedBy { it.first }

    /** The step the row shows first: the leftmost it has laid out. */
    private fun firstStep(notes: Int): String = steps(notes).first().second

    @Test
    fun the_first_screen_shows_the_knob_the_page_and_play_and_no_key() {
        show(FluteUiState(score = twoNotes))
        compose.onNodeWithTag(FIRST_SCREEN_TAG).assertExists()
        knob().assertIsDisplayed()
        page().assertIsDisplayed()
        play().assertIsDisplayed()
        compose.onNodeWithText("Listen to me").assertIsDisplayed()
        compose.onNodeWithContentDescription("Flute keys").assertDoesNotExist()
        compose.onNodeWithContentDescription("Erase the last note").assertDoesNotExist()
        compose.onNodeWithContentDescription("Write the flute").assertDoesNotExist() // the toggle is writing's
        // The knob stands on the speed row over the page, not in it.
        assertTrue(bounds(knob()).bottom <= bounds(page()).top + 0.5.dp)
    }

    @Test
    fun no_note_name_is_drawn_at_rest() {
        show(FluteUiState(score = twoNotes))
        fluteRow(2).assertExists()
        compose.onAllNodesWithTag(NAME_PILL_TAG, useUnmergedTree = true).assertCountEquals(0)
        // The names' room stays: the flute's part is as tall as the running one's at this scale.
        val s = PageGeometry.scale(PageGeometry.pageInner(651f), 412f - 2 * 20f - 2 * 16f, 0f, 0f, piano = false)
        assertNear("the flute's part", tuneStaffHeight(s), bounds(compose.onNodeWithTag(FIRST_FLUTE_TAG)).let { it.bottom - it.top })
    }

    @Test
    fun no_bar_tick_stands_in_the_names_room_at_rest() {
        // The bar lines' ticks through the names go with the names: the room stays blank (the stage 1 gate's screenshots
        // showed a tick under each bar line on the first screen). Writing draws them, with its names.
        show(FluteUiState(score = long), least)
        compose.onAllNodesWithTag(NAME_BAR_TAG, useUnmergedTree = true).assertCountEquals(0)
        compose.runOnIdle { shown.view = FluteView.WRITING }
        compose.waitForIdle()
        assertTrue("writing draws them", compose.onAllNodesWithTag(NAME_BAR_TAG, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    fun a_tap_on_the_flutes_lines_opens_writing_with_the_flute() {
        show(FluteUiState(score = twoNotes))
        compose.onNodeWithContentDescription("G4, 1 beat").performClick()
        assertEquals(listOf(Part.FLUTE), writeOpens)
    }

    @Test
    fun a_tap_beside_the_notes_opens_writing_with_the_flute() {
        show(FluteUiState(score = twoNotes))
        // The page's foot under a flute-only tune's part, clear of the 🎹 ＋ strip: the stage beside the notes.
        val page = bounds(page())
        compose.onNodeWithTag(FLUTE_PAGE_TAG).performTouchInput { click(androidx.compose.ui.geometry.Offset(width / 2f, height * 0.62f)) }
        assertEquals("$page", listOf(Part.FLUTE), writeOpens)
    }

    @Test
    fun a_tap_on_the_pianos_lines_opens_writing_with_the_piano() {
        show(FluteUiState(score = twoNotes.copy(piano = piano)))
        compose.onNodeWithTag(PIANO_STAFF_TAG).performClick()
        assertEquals(listOf(Part.PIANO), writeOpens)
    }

    @Test
    fun the_corner_pictures_add_no_height() {
        for (size in listOf(least, a55)) {
            show(FluteUiState(score = twoNotes.copy(piano = piano)), size)
            val flute = bounds(compose.onNodeWithTag(FIRST_FLUTE_TAG))
            val corner = bounds(compose.onNodeWithTag(FLUTE_CORNER_TAG, useUnmergedTree = true))
            val s = (flute.bottom - flute.top) / tuneStaffHeight(1f)
            val clefTip = flute.top + (StaffGeometry.CLEF_TIP_Y * s).dp
            assertTrue("$size: the flute's picture (${corner.bottom}) is clear of its clef's tip ($clefTip)", corner.bottom + PageGeometry.CORNER_AIR.dp <= clefTip + 0.5.dp)
            assertTrue("$size: the flute's picture stands in the part", corner.top >= flute.top - 0.5.dp)
            // The piano's picture in the line's band: clear of the piano's lines and clef, and of the flute's part.
            val pianoCorner = bounds(compose.onNodeWithTag(PIANO_CORNER_TAG, useUnmergedTree = true))
            val pianoLines = bounds(compose.onNodeWithTag(PIANO_STAFF_TAG))
            val lines = PianoGeometry.fit(hr.bertlab.fluteassistant.domain.engrave.PianoPage.of(state.value.score, xOf = { 0f }))
            val clefTop = pianoLines.top + (lines.upper - PIANO_CLEF_RISE * lines.gap).dp
            assertTrue("$size: the piano's picture (${pianoCorner.bottom}) is clear of its clef ($clefTop)", pianoCorner.bottom + PageGeometry.CORNER_AIR.dp <= clefTop + 0.5.dp)
            assertTrue("$size: the piano's picture is under the flute's part", pianoCorner.top >= flute.bottom - 0.5.dp)
        }
    }

    @Test
    fun the_first_screen_shows_the_tunes_start_and_writing_its_end() {
        // Nothing lit and no place of the child's: the first screen stands at the tune's start, where Play begins (spec:
        // "Play and Listen to me read as the first screen in motion: the same page, the same places"), and writing at
        // its end, where the next key writes.
        show(FluteUiState(score = long), least)
        compose.waitForIdle()
        assertEquals("the first screen", "C4, 1 beat", firstStep(14))
        // Writing comes at its place at once: no sweep across the tune from the first screen's start.
        compose.mainClock.autoAdvance = false
        compose.runOnIdle { shown.view = FluteView.WRITING }
        compose.waitForIdle()
        repeat(2) { compose.mainClock.advanceTimeByFrame() }
        compose.onNodeWithTag(WRITING_SCREEN_TAG).assertExists()
        assertTrue("writing, two frames on: the tune's end is in view", steps(14).any { it.second == "B5, 1 beat" })
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Done writing").performClick()
        compose.waitForIdle()
        assertEquals("the first screen again", "C4, 1 beat", firstStep(14))
    }

    /**
     * Lets the row come to rest after a swipe: on a phone a swipe that reaches the row's end stretches it, and the platform
     * relaxes the stretch in real time, off the test's clock (the JVM draws none); a tap while it moves only stops it, as
     * anywhere on Android (the stage 1 gate: the place test's tap opened nothing on the emulator).
     */
    private fun settle() {
        compose.waitForIdle()
        if (android.os.Build.FINGERPRINT != "robolectric") Thread.sleep(1000)
        compose.waitForIdle()
    }

    /** Swipes [where] right until the flute's row of [notes] shows its first step first, and lets it settle. */
    private fun scrollToTheStart(notes: Int, where: () -> androidx.compose.ui.test.SemanticsNodeInteraction) {
        repeat(8) {
            if (firstStep(notes) == "C4, 1 beat") return settle()
            where().performTouchInput { swipeRight() }
            compose.waitForIdle()
        }
        assertEquals("the row's start", "C4, 1 beat", firstStep(notes))
        settle()
    }

    /** Swipes [where] left until the flute's row of [notes] shows [last], and lets it settle. */
    private fun scrollToTheEnd(notes: Int, last: String, where: () -> androidx.compose.ui.test.SemanticsNodeInteraction) {
        repeat(8) {
            if (steps(notes).any { it.second == last }) return settle()
            where().performTouchInput { swipeLeft() }
            compose.waitForIdle()
        }
        assertTrue("the row's end", steps(notes).any { it.second == last })
        settle()
    }

    @Test
    fun a_place_the_child_scrolled_to_stays_from_the_first_screen_into_writing_and_back() {
        show(FluteUiState(score = long), least)
        compose.waitForIdle()
        // The child looks on and comes back to bar 1, then taps the lines: writing opens on bar 1, not at the tune's end
        // where it would stand by itself (call 14).
        scrollToTheEnd(14, "B5, 1 beat") { fluteRow(14) }
        scrollToTheStart(14) { fluteRow(14) }
        page().performTouchInput { click(center) }
        compose.waitForIdle()
        compose.onNodeWithTag(WRITING_SCREEN_TAG).assertExists()
        assertEquals("writing keeps the child's place", "C4, 1 beat", firstStep(14))
        // In writing the child drags to the end: OK brings the first screen back there, not to the tune's start.
        scrollToTheEnd(14, "B5, 1 beat") { fluteRow(14) }
        compose.onNodeWithContentDescription("Done writing").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag(FIRST_SCREEN_TAG).assertExists()
        assertNotEquals("the first screen keeps the child's place", "C4, 1 beat", firstStep(14))
        // Another tune is followed again: the first screen shows its start.
        val longer = score((0 until 15).map { note(listOf(60, 62, 64, 65, 67, 69, 71)[it % 7] + 12 * (it / 7), HoldLength.QUARTER) })
        show(FluteUiState(score = longer), least)
        assertEquals("the new tune's start", "C4, 1 beat", firstStep(15))
    }

    @Test
    fun a_swipe_on_the_pianos_lines_moves_the_flutes_row_and_writing_the_flute_opens_where_it_stands() {
        show(FluteUiState(score = long.copy(piano = piano)), least)
        compose.waitForIdle()
        // A swipe on the piano's lines moves the flute's row too: on, and back to bar 1, which writing keeps.
        scrollToTheEnd(14, "B5, 1 beat") { compose.onNodeWithTag(PIANO_STAFF_TAG) }
        scrollToTheStart(14) { compose.onNodeWithTag(PIANO_STAFF_TAG) }
        compose.runOnIdle { shown.view = FluteView.WRITING }
        compose.waitForIdle()
        assertEquals("writing", "C4, 1 beat", firstStep(14))
        compose.runOnIdle { shown.view = FluteView.FIRST }
        compose.waitForIdle()
        assertEquals("the first screen again", "C4, 1 beat", firstStep(14))
    }

    @Test
    fun a_tap_on_the_pianos_lines_opens_writing_with_the_piano_where_the_page_stands() {
        show(FluteUiState(score = long.copy(piano = longPiano)), least)
        compose.waitForIdle()
        // The child looks on and comes back to bar 1, then taps the piano's lines there: the piano's row opens on bar 1,
        // not at the part's end, where it stands by itself (the review of stage 1).
        scrollToTheEnd(14, "B5, 1 beat") { compose.onNodeWithTag(PIANO_STAFF_TAG) }
        scrollToTheStart(14) { compose.onNodeWithTag(PIANO_STAFF_TAG) }
        compose.onNodeWithTag(PIANO_STAFF_TAG).performTouchInput { click(center) }
        compose.waitForIdle()
        assertEquals(listOf(Part.PIANO), writeOpens)
        compose.onNodeWithTag(PIANO_WRITING_TAG).assertExists()
        val first = pianoSteps(14).first()
        assertTrue("the piano's row opens on bar 1: $first", first.contains("C4"))
    }

    @Test
    fun the_piano_strip_under_a_flute_only_tune_opens_writing_with_the_piano() {
        show(FluteUiState(score = twoNotes))
        val strip = compose.onNodeWithTag(PIANO_STRIP_TAG)
        strip.assertIsDisplayed()
        compose.onNodeWithContentDescription("Write the piano").assertExists()
        // At the page's foot.
        assertNear("the strip's bottom", bounds(page()).bottom - 16.dp, bounds(strip).bottom, 1f)
        strip.performClick()
        assertEquals(listOf(Part.PIANO), writeOpens)
    }

    @Test
    fun the_pianos_row_opens_at_the_time_the_page_shows_mid_tune() {
        show(FluteUiState(score = long.copy(piano = longPiano)), least)
        compose.waitForIdle()
        // The page moved on to the tune's end: the piano's row opens on the note the flute's row shows first, which the
        // piano's upper hand doubles (not on bar 1, which a row that only went to its start would show too).
        scrollToTheEnd(14, "B5, 1 beat") { compose.onNodeWithTag(PIANO_STAFF_TAG) }
        val shown = firstStep(14)
        assertNotEquals("the page moved on", "C4, 1 beat", shown)
        val name = shown.substringBefore(",")
        compose.onNodeWithTag(PIANO_STAFF_TAG).performTouchInput { click(center) }
        compose.waitForIdle()
        // The first step at the notes' start: the one before may show its last few dp under the row's start padding.
        val row = bounds(compose.onNodeWithContentDescription("Your piano, 14 notes")).left
        val first = pianoStepsAt(14).first { it.first > row + 0.5.dp }.second
        assertTrue("the piano's row opens on the page's $name: $first", first.split(", ").contains(name))
    }

    @Test
    fun back_on_the_piano_after_the_flute_it_stands_where_it_was_written() {
        show(FluteUiState(score = long.copy(piano = longPiano)), least)
        compose.waitForIdle()
        scrollToTheEnd(14, "B5, 1 beat") { compose.onNodeWithTag(PIANO_STAFF_TAG) }
        scrollToTheStart(14) { compose.onNodeWithTag(PIANO_STAFF_TAG) }
        compose.onNodeWithTag(PIANO_STAFF_TAG).performTouchInput { click(center) }
        compose.waitForIdle()
        assertTrue("bar 1 first", pianoSteps(14).first().contains("C4"))
        // The child writes a chord at the piano's end, looks at the flute and comes back: the piano's row stands at its
        // end, where it was written, not at the flute's bar 1 again (the flute's place was taken once, as writing came).
        val chord = listOf(
            PianoNote(Pitch.of(74), PianoTime(14 * PianoTime.PER_QUARTER), PianoTime(PianoTime.PER_QUARTER), Hand.UPPER),
            PianoNote(Pitch.of(48), PianoTime(14 * PianoTime.PER_QUARTER), PianoTime(PianoTime.PER_QUARTER), Hand.LOWER),
        )
        compose.runOnIdle { state.value = state.value.copy(score = state.value.score.copy(piano = PianoPart.of(longPiano.notes + chord))) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Write the flute").performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Write the piano").performClick()
        compose.waitForIdle()
        val first = pianoSteps(15).first()
        assertFalse("the piano's row at its end, where it was written: $first", first.contains("C4"))
    }

    @Test
    fun a_screen_reader_opens_writing_with_the_piano_from_the_pianos_lines() {
        // The piano's lines on the first screen say what their tap does, as the strip does (the review of stage 1: they
        // were silent, so a screen reader reached the piano only through writing's toggle).
        show(FluteUiState(score = twoNotes.copy(piano = piano)))
        compose.onNodeWithContentDescription("Write the piano").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf(Part.PIANO), writeOpens)
    }

    @Test
    fun a_tune_with_a_piano_has_no_strip() {
        show(FluteUiState(score = twoNotes.copy(piano = piano)))
        compose.onNodeWithTag(PIANO_STRIP_TAG).assertDoesNotExist()
    }

    @Test
    fun an_empty_slot_shows_the_hint_and_its_tap_opens_writing() {
        show(FluteUiState())
        val hint = compose.onNodeWithText("✏️ Tap the lines to write a tune")
        hint.assertIsDisplayed()
        hint.performClick()
        assertEquals(listOf(Part.FLUTE), writeOpens)
        compose.onNodeWithTag(WRITING_SCREEN_TAG).assertExists()
    }

    @Test
    fun a_swipe_on_the_lines_scrolls_them_and_opens_nothing() {
        show(FluteUiState(score = long), least)
        compose.waitForIdle()
        val before = firstStep(14)
        // The row stands at the tune's start: a swipe left brings the rest in.
        fluteRow(14).performTouchInput { swipeLeft() }
        compose.waitForIdle()
        assertNotEquals("the row scrolled", before, firstStep(14))
        assertTrue("a swipe opens nothing: $writeOpens", writeOpens.isEmpty())
    }

    @Test
    fun the_knob_opens_the_speed_panel() {
        show(FluteUiState(score = twoNotes))
        knob().performClick()
        assertEquals(1, speedOpens)
        compose.onNodeWithContentDescription("Tempo ring, drag around it to change the speed").assertIsDisplayed()
        compose.onNodeWithTag(FIRST_SCREEN_TAG).assertDoesNotExist()
    }

    private fun tab(sweet: String = "Lollipop") = compose.onNodeWithContentDescription("Book: $sweet, tap to choose another")

    @Test
    fun the_tab_shows_the_open_slots_sweet_with_its_arrow_and_is_48_dp_to_the_touch() {
        show(FluteUiState(score = twoNotes, openBook = 1))
        val tab = bounds(tab("Cookie").assertHasClickAction())
        assertTrue("48 dp wide to the touch: $tab", tab.right - tab.left >= 48.dp)
        assertTrue("48 dp tall to the touch: $tab", tab.bottom - tab.top >= 48.dp)
        // The open slot's sweet, by its name; the arrow and the sweet are drawn (the gate's screenshots), and silent.
        show(FluteUiState(score = twoNotes, openBook = 3))
        tab("Donut").assertExists()
        tab("Cookie").assertDoesNotExist()
    }

    @Test
    fun a_tap_on_the_tab_opens_the_slot_drawer() {
        show(FluteUiState(score = twoNotes))
        tab().performClick()
        assertEquals(1, slotOpens)
        assertTrue("the tab does not open writing", writeOpens.isEmpty())
        assertEquals("nor the speed panel", 0, speedOpens)
    }

    @Test
    fun the_tab_stands_on_the_pages_top_edge_at_the_right_and_the_knob_at_the_left() {
        for (size in listOf(a55, least)) {
            show(FluteUiState(score = twoNotes), size = size)
            val tab = bounds(tab())
            val page = bounds(page())
            val knob = bounds(knob())
            // Joined to the card: its foot lies on the card's top edge, over the card's outline.
            assertTrue("$size: the tab's foot ${tab.bottom} on the page's top ${page.top}", tab.bottom >= page.top && tab.bottom <= page.top + OutlineWidth + 0.5.dp)
            assertTrue("$size: the tab stands over the page", tab.top < page.top)
            // At the right, clear of the card's rounded corner; the knob at the left, clear of the tab.
            assertTrue("$size: the tab ${tab.right} within the page's straight edge ${page.right}", tab.right <= page.right - StageCorner + 0.5.dp)
            assertTrue("$size: the tab at the right half", tab.left > (page.left + page.right) / 2)
            assertTrue("$size: the knob at the left, ${knob.left} at ${page.left}", knob.left <= page.left + 1.dp)
            assertTrue("$size: the knob ${knob.right} clear of the tab ${tab.left}", knob.right < tab.left)
        }
    }

    @Test
    fun the_tab_is_inert_and_faded_while_the_tune_runs() {
        // Upright a running tune shows today's running screen until stage 3; the first screen never shows running. The tab's
        // own [running] is for stage 3's: here it is tried alone.
        compose.setContent {
            LocaleProvider(Locale.ENGLISH) {
                UprightHost(a55) { TuneTab(sweet = Sweet.LOLLIPOP, running = true, onSlots = { slotOpens++ }) }
            }
        }
        tab().assertIsNotEnabled().performClick()
        assertEquals(0, slotOpens)
    }

    @Test
    fun the_tab_speaks_croatian() {
        show(FluteUiState(score = twoNotes, openBook = 2), locale = Locale.forLanguageTag("hr"))
        compose.onNodeWithContentDescription("Pjesmica: Muffin, dodirni za drugu").assertExists()
    }

    @Test
    fun a_refusals_line_stands_under_the_tab_and_the_next_tap_anywhere_dismisses_it_and_still_does_what_it_does() {
        show(FluteUiState(score = twoNotes, refused = Refusal.TOO_LONG))
        val line = compose.onNodeWithText("🙈 This tune is too long")
        val at = bounds(line)
        val tab = bounds(tab())
        val page = bounds(page())
        assertTrue("under the tab: $at under $tab", at.top >= tab.bottom - 0.5.dp)
        assertTrue("over the page: $at in $page", at.left >= page.left && at.right <= page.right && at.bottom <= page.bottom)
        compose.assertWholeWords("the refusal", "🙈 This tune is too long")
        // The knob's tap dismisses the line and still opens the speed panel.
        knob().performClick()
        assertEquals(1, refusedSeen)
        assertEquals(1, speedOpens)
        compose.onNodeWithText("🙈 This tune is too long").assertDoesNotExist()
    }

    @Test
    fun a_tap_on_the_lines_under_a_refusal_dismisses_it_and_opens_writing() {
        show(FluteUiState(score = twoNotes, refused = Refusal.OFF_THE_FLUTE))
        fluteRow(2).performTouchInput { click(Offset(right - 20f, centerY)) }
        assertEquals(1, refusedSeen)
        assertEquals(listOf(Part.FLUTE), writeOpens)
    }

    @Test
    fun every_refusal_has_its_line_whole_in_both_languages_at_360_dp_and_twice_the_text() {
        val english = mapOf(
            Refusal.NOT_A_TUNE to "🙈 The app can't read this file",
            Refusal.NOT_WRITTEN_YET to "🙈 The app can't write this tune yet",
            Refusal.OFF_THE_FLUTE to "🙈 This tune has notes the flute doesn't have",
            Refusal.TOO_LONG to "🙈 This tune is too long",
        )
        val croatian = mapOf(
            Refusal.NOT_A_TUNE to "🙈 Aplikacija ne može pročitati ovu datoteku",
            Refusal.NOT_WRITTEN_YET to "🙈 Aplikacija još ne zna zapisati ovu pjesmu",
            Refusal.OFF_THE_FLUTE to "🙈 Ova pjesma ima note koje flauta nema",
            Refusal.TOO_LONG to "🙈 Ova je pjesma preduga",
        )
        for ((locale, lines) in listOf(Locale.ENGLISH to english, Locale.forLanguageTag("hr") to croatian)) {
            for ((refusal, words) in lines) {
                show(FluteUiState(score = twoNotes, refused = refusal), size = least, locale = locale, fontScale = 2f)
                val line = compose.onNodeWithText(words)
                compose.assertWholeWords("$locale $refusal", words)
                val page = bounds(page())
                val at = bounds(line)
                assertTrue("$locale $refusal: $at inside $page", at.left >= page.left && at.right <= page.right && at.bottom <= page.bottom)
            }
        }
    }

    @Test
    fun back_on_the_first_screen_is_the_phones() {
        show(FluteUiState(score = twoNotes))
        assertFalse("nothing is open, so Back leaves the app", back.taken(compose))
    }

    @Test
    fun flute_and_piano_each_have_their_part_and_the_divider_between_the_piano_following_the_flutes_scroll() {
        show(FluteUiState(score = long.copy(piano = piano)), least)
        val flute = bounds(compose.onNodeWithTag(FIRST_FLUTE_TAG))
        val divider = bounds(compose.onNodeWithTag(PAGE_DIVIDER_TAG, useUnmergedTree = true))
        val pianoLines = bounds(compose.onNodeWithTag(PIANO_STAFF_TAG))
        assertTrue("the divider (${divider.top}) is under the flute (${flute.bottom})", divider.top >= flute.bottom)
        assertTrue("the piano (${pianoLines.top}) is under the divider (${divider.bottom})", pianoLines.top >= divider.bottom)
        assertNear("the piano's lines' height", PianoGeometry.CARD.dp, pianoLines.bottom - pianoLines.top)
        // The divider starts 8 dp right of the piano's picture.
        val pianoCorner = bounds(compose.onNodeWithTag(PIANO_CORNER_TAG, useUnmergedTree = true))
        assertNear("the divider's start", pianoCorner.right + 8.dp, divider.left)
        // A swipe on the flute's lines moves the piano's too (the page stands at the tune's start: a swipe left).
        val before = pixels(compose.onNodeWithTag(PIANO_STAFF_TAG))
        fluteRow(14).performTouchInput { swipeLeft() }
        compose.waitForIdle()
        assertFalse("the piano's lines moved with the flute's", before.contentEquals(pixels(compose.onNodeWithTag(PIANO_STAFF_TAG))))
    }

    @Test
    fun the_page_ends_16_dp_over_play() {
        for (initial in listOf(FluteUiState(score = twoNotes), FluteUiState(score = twoNotes.copy(piano = piano)), FluteUiState())) {
            show(initial)
            assertNear("${initial.hasPiano}: the page's bottom", bounds(play()).top - 16.dp, bounds(page()).bottom)
        }
    }

    @Test
    fun the_first_screen_fits_at_618_x_360_and_at_651_x_412_without_scrolling() {
        for (size in listOf(least, a55)) for (initial in listOf(FluteUiState(score = twoNotes), FluteUiState(score = twoNotes.copy(piano = piano)))) {
            show(initial, size)
            val tab = bounds(compose.onNodeWithTag(TAB))
            compose.onNodeWithTag(FIRST_SCREEN_TAG).assertExists()
            assertFalse("$size ${initial.hasPiano}: the first screen does not scroll", compose.onNodeWithTag(FIRST_SCREEN_TAG).fetchSemanticsNode().config.contains(androidx.compose.ui.semantics.SemanticsActions.ScrollBy))
            assertTrue("$size ${initial.hasPiano}: Play is in the tab", bounds(play()).bottom <= tab.bottom - 16.dp + 0.5.dp)
            assertTrue("$size ${initial.hasPiano}: the knob is in the tab", bounds(knob()).top >= tab.top)
        }
    }

    @Test
    fun below_its_least_the_first_screen_scrolls_and_play_is_reached() {
        // A 560 dp tab: the page at its least size (call 4's floor) does not fit, and what gives way is the scroll.
        show(FluteUiState(score = twoNotes.copy(piano = piano)), DpSize(412.dp, 560.dp))
        val tab = bounds(compose.onNodeWithTag(TAB))
        assertTrue("the first screen scrolls", compose.onNodeWithTag(FIRST_SCREEN_TAG).fetchSemanticsNode().config.contains(androidx.compose.ui.semantics.SemanticsActions.ScrollBy))
        assertTrue("Play starts out of the tab", bounds(play()).bottom > tab.bottom)
        play().performScrollTo()
        assertTrue("Play is reached in the tab", bounds(play()).bottom <= tab.bottom + 0.5.dp)
        assertTrue("the knob scrolled away with the page, not over it", bounds(knob()).bottom <= bounds(page()).top + 0.5.dp)
    }

    @Test
    fun the_hint_is_whole_in_croatian_at_360_dp_and_twice_the_text() {
        show(FluteUiState(), least, Locale.forLanguageTag("hr"), fontScale = 2f)
        assertWhole("the empty slot's hint", compose.onNodeWithText("✏️ Dodirni crte i napiši pjesmu"), textScale = 2f)
        assertTrue(bounds(compose.onNodeWithText("✏️ Dodirni crte i napiši pjesmu")).right <= bounds(page()).right)
    }

    @Test
    fun the_scores_marks_and_loud_and_soft_are_drawn_on_the_first_screen() {
        val marked = score(
            listOf(
                note(60, HoldLength.QUARTER).copy(marks = Marks(setOf(Articulation.STACCATO), loudness = Loudness.F, hairpin = Hairpin.CRESCENDO)),
                note(62, HoldLength.HALF),
            ),
        )
        show(FluteUiState(score = marked))
        val under = MarkGeometry.under(marked.line.items)
        assertTrue("the marks need room under the staff: $under", under > 0f)
        compose.onNodeWithContentDescription("C4, 1 beat, staccato, forte, crescendo begins").assertExists()
        // The room under the staff for them is in the flute's part.
        val s = PageGeometry.scale(PageGeometry.pageInner(651f), 412f - 2 * 20f - 2 * 16f, 0f, under, piano = false)
        assertNear("the flute's part with its marks' room", tuneStaffHeight(s, under = under), bounds(compose.onNodeWithTag(FIRST_FLUTE_TAG)).let { it.bottom - it.top })
    }

    /** The node's pixels, row by row. */
    private fun pixels(node: SemanticsNodeInteraction): IntArray {
        val map = node.captureToImage().toPixelMap()
        return IntArray(map.width * map.height) { map[it % map.width, it / map.width].hashCode() }
    }

    private companion object {
        const val TAB = "tab"

        /** How far the G clef reaches over the top line of the piano's upper staff, in spaces: its tip, at the clef's share. */
        val PIANO_CLEF_RISE = hr.bertlab.fluteassistant.ui.common.MusicSymbols.CLEF_RISE * 0.875f - 3f
    }
}
