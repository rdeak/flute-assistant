// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsNotEnabled
import hr.bertlab.fluteassistant.domain.flute.Listening
import hr.bertlab.fluteassistant.domain.flute.Often
import hr.bertlab.fluteassistant.domain.flute.Refusal
import hr.bertlab.fluteassistant.domain.flute.StepMark
import hr.bertlab.fluteassistant.domain.flute.WrongNote
import hr.bertlab.fluteassistant.domain.listen.Hearing
import hr.bertlab.fluteassistant.domain.perform.Performance
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import hr.bertlab.fluteassistant.ui.common.StageCorner
import hr.bertlab.fluteassistant.ui.common.assertNearBySize
import hr.bertlab.fluteassistant.ui.common.assertSameBounds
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
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.click
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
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
import hr.bertlab.fluteassistant.ui.common.isInside
import hr.bertlab.fluteassistant.ui.common.needsDevice
import hr.bertlab.fluteassistant.ui.metronome.MetronomeUiState
import java.util.Locale
import kotlin.math.roundToInt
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
    private var stops = 0
    private var fluteNaps = 0
    private var pianoNaps = 0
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
                            state = shown.of(state.value).ticked(),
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
                                onStop = { stops++ },
                                onFluteNap = { fluteNaps++ },
                                onPianoNap = { pianoNaps++ },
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
    fun a_part_napped_in_play_shows_its_sleep_on_its_corner_at_rest() {
        // Stage 1's ruling, the user's yes: the corner's asleep look came with the nap keys (stage 3).
        show(FluteUiState(score = twoNotes.copy(piano = piano), pianoAsleep = true))
        compose.onAllNodesWithTag(CORNER_SLEEP_TAG, useUnmergedTree = true).assertCountEquals(1)
        val sleep = bounds(compose.onNodeWithTag(CORNER_SLEEP_TAG, useUnmergedTree = true))
        val pianoCorner = bounds(compose.onNodeWithTag(PIANO_CORNER_TAG, useUnmergedTree = true))
        assertTrue("the 💤 $sleep is at the piano's corner $pianoCorner", sleep.left >= pianoCorner.left && sleep.top < pianoCorner.top)
        show(FluteUiState(score = twoNotes.copy(piano = piano), fluteAsleep = true))
        val fluteCorner = bounds(compose.onNodeWithTag(FLUTE_CORNER_TAG, useUnmergedTree = true))
        assertTrue("now at the flute's corner", bounds(compose.onNodeWithTag(CORNER_SLEEP_TAG, useUnmergedTree = true)).left >= fluteCorner.left)
        show(FluteUiState(score = twoNotes.copy(piano = piano)))
        compose.onAllNodesWithTag(CORNER_SLEEP_TAG, useUnmergedTree = true).assertCountEquals(0)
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
        // The tab alone; on the first screen in motion (since stage 3) `the_knob_and_the_tab_fade_and_do_nothing_while_the_tune_runs`.
        compose.setContent {
            LocaleProvider(Locale.ENGLISH) {
                UprightHost(a55) { TuneTab(sweet = Sweet.LOLLIPOP, running = true, onSlots = { slotOpens++ }) }
            }
        }
        tab().assertIsNotEnabled().performClick()
        assertEquals(0, slotOpens)
    }

    @Test
    fun the_faded_tab_stays_one_shape_with_the_page_while_the_tune_runs() {
        needsDevice()
        // Its foot covers the card's outline at full strength while the rest of it fades: else the outline runs across the
        // faded tab's foot (stage 3's gate, on the emulator).
        for (state in listOf(FluteUiState(score = twoNotes), playing(FluteUiState(score = twoNotes)))) {
            show(state)
            val at = bounds(tab())
            val screen = compose.onRoot().captureToImage().toPixelMap()
            val density = tab().fetchSemanticsNode().layoutInfo.density
            val px = { dp: Dp -> with(density) { dp.toPx() }.roundToInt() }
            val x = px((at.left + at.right) / 2)
            val foot = screen[x, px(at.bottom - OutlineWidth / 2)]
            val inside = screen[x, px(at.bottom + 8.dp)]
            assertEquals("${if (state.isRunning) "running" else "at rest"}: the tab's foot is the page's white", inside, foot)
        }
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

    // ---- Play and Listen to me on the page (stage 3: the first screen in motion) ----

    private val duetTune: Score = twoNotes.copy(piano = piano)

    /** Play of [rest]'s tune on its [index]th step (on the count-in's [stone], if given), as the view model starts it. */
    private fun playing(rest: FluteUiState, index: Int = 0, stone: Int? = null) = rest.copy(
        playing = Playing(index, stone = stone),
        playScore = Performance.scoreToPlay(rest.score).takeIf { it != rest.score },
        pianoStep = 0.takeIf { rest.hasPiano },
        beatLead = rest.score.time.beatsPerBar,
    )

    /** A run of Listen to me on the first note, played wrong: the wanted note's fingering shows. */
    private fun listening(score: Score, wrong: Boolean = true) =
        FluteUiState(score = score, listening = Listening(index = 0, wrong = WrongNote(0, 64).takeIf { wrong }), beatLead = score.time.beatsPerBar)

    private fun stop() = compose.onNodeWithText("Stop")
    private fun listen() = compose.onNodeWithText("Listen to me")
    private fun tab() = compose.onNodeWithContentDescription("Book:", substring = true)
    private fun nodeBounds(node: androidx.compose.ui.semantics.SemanticsNode): DpRect = with(compose.density) {
        DpRect(node.boundsInRoot.left.toDp(), node.boundsInRoot.top.toDp(), node.boundsInRoot.right.toDp(), node.boundsInRoot.bottom.toDp())
    }

    @Test
    fun the_staves_do_not_resize_when_play_starts() {
        // 0.86 at 618 x 360 with a piano: the row's start is the same at rest and in Play where the two clips differ.
        for (size in listOf(least, a55)) for (rest in listOf(FluteUiState(score = twoNotes), FluteUiState(score = duetTune))) {
            val case = "$size ${rest.hasPiano}"
            show(rest, size)
            val flute = bounds(compose.onNodeWithTag(FIRST_FLUTE_TAG))
            val row = bounds(fluteRow(2))
            val pianoLines = if (rest.hasPiano) bounds(compose.onNodeWithTag(PIANO_STAFF_TAG)) else null
            show(playing(rest), size)
            assertSameBounds("$case: the flute's part", flute, bounds(compose.onNodeWithTag(FIRST_FLUTE_TAG)), 0.5f)
            assertSameBounds("$case: the flute's row", row, bounds(fluteRow(2)), 0.5f)
            pianoLines?.let { assertSameBounds("$case: the piano's lines", it, bounds(compose.onNodeWithTag(PIANO_STAFF_TAG)), 0.5f) }
        }
    }

    @Test
    fun play_draws_the_names_in_their_room_and_the_page_does_not_grow() {
        show(FluteUiState(score = twoNotes))
        val page = bounds(page())
        compose.onAllNodesWithTag(NAME_PILL_TAG, useUnmergedTree = true).assertCountEquals(0)
        show(playing(FluteUiState(score = twoNotes)))
        val pills = compose.onAllNodesWithTag(NAME_PILL_TAG, useUnmergedTree = true).fetchSemanticsNodes()
        assertEquals("a name under each note", 2, pills.size)
        val part = bounds(compose.onNodeWithTag(FIRST_FLUTE_TAG))
        pills.map(::nodeBounds).forEach { assertTrue("the name $it is in the flute's part $part", it.isInside(part)) }
        assertSameBounds("the page", page, bounds(page()), 0.5f)
    }

    @Test
    fun the_knob_and_the_tab_fade_and_do_nothing_while_the_tune_runs() {
        show(FluteUiState(score = twoNotes))
        val knobAtRest = bounds(knob())
        val tabAtRest = bounds(tab())
        for (running in listOf(playing(FluteUiState(score = twoNotes)), listening(twoNotes))) {
            show(running)
            knob().assertIsNotEnabled()
            tab().assertIsNotEnabled()
            knob().performClick()
            tab().performClick()
            assertEquals("the knob opens nothing", 0, speedOpens)
            assertEquals("the tab opens nothing", 0, slotOpens)
            assertSameBounds("the knob stays in its place", knobAtRest, bounds(knob()), 0.5f)
            assertSameBounds("the tab stays in its place", tabAtRest, bounds(tab()), 0.5f)
        }
    }

    @Test
    fun plays_line_stands_under_the_flutes_names_and_on_the_divider_in_a_duet() {
        show(playing(FluteUiState(score = twoNotes), stone = 0))
        val solo = bounds(compose.onNodeWithText("🪈 Get ready: G4"))
        val part = bounds(compose.onNodeWithTag(FIRST_FLUTE_TAG))
        assertNear("the line under the flute's part", part.bottom, solo.top, 1f)
        compose.onNodeWithTag(PIANO_STRIP_TAG).assertDoesNotExist()
        show(playing(FluteUiState(score = duetTune), stone = 0))
        val duet = bounds(compose.onNodeWithText("🪈 Get ready: G4"))
        val flute = bounds(compose.onNodeWithTag(FIRST_FLUTE_TAG))
        val pianoLines = bounds(compose.onNodeWithTag(PIANO_STAFF_TAG))
        val key = bounds(compose.onNodeWithTag(PIANO_CORNER_TAG, useUnmergedTree = true))
        assertTrue("the line $duet between the flute $flute and the piano $pianoLines", duet.top >= flute.bottom - 0.5.dp && duet.bottom <= pianoLines.top + 0.5.dp)
        assertNear("on the band where the piano's key stands", key.top + key.height / 2, duet.top + duet.height / 2, 6f)
        assertTrue("the words $duet clear of the piano's key $key", duet.left >= key.right)
        // The words stand in the divider's place while they show; with none the divider is back.
        compose.onNodeWithTag(PAGE_DIVIDER_TAG).assertDoesNotExist()
        show(playing(FluteUiState(score = duetTune), index = 1))
        compose.onNodeWithTag(PAGE_DIVIDER_TAG).assertExists()
    }

    @Test
    fun the_bands_words_are_whole_and_clear_of_the_pianos_key_in_croatian_at_360_and_twice_the_text() {
        show(playing(FluteUiState(score = duetTune), stone = 0), least, Locale.forLanguageTag("hr"), fontScale = 2f)
        val words = "🪈 Pripremi se: g1"
        assertWhole("the band's words", compose.onNodeWithText(words), textScale = 2f)
        val line = bounds(compose.onNodeWithText(words))
        val key = bounds(compose.onNodeWithTag(PIANO_CORNER_TAG, useUnmergedTree = true))
        assertTrue("the words $line clear of the piano's key $key", line.left >= key.right)
        assertTrue("the words in the page", line.right <= bounds(page()).right)
    }

    @Test
    fun listen_to_me_shows_the_line_and_the_fingering_in_the_lower_part_and_a_tune_with_a_piano_runs_it_at_the_duet_size() {
        // The fingering under the flute's part and the line under the fingering (the user's order of 2026-11-18), in the page.
        show(listening(twoNotes))
        val part = bounds(compose.onNodeWithTag(FIRST_FLUTE_TAG))
        val fingering = bounds(compose.onNodeWithContentDescription("Fingering for G4"))
        val line = bounds(compose.onNodeWithText("👀 Check your fingers"))
        val page = bounds(page())
        assertTrue("the fingering $fingering under the flute's part $part", fingering.top >= part.bottom)
        assertTrue("the line $line under the fingering", line.top >= fingering.bottom)
        assertTrue("the line in the page $page", line.bottom <= page.bottom)
        assertNearBySize("the fingering as wide as the page's inside", page.width - 32.dp, fingering.width)
        // A tune with a piano: the flute at its duet size, where it stands at rest; no piano, no nap key.
        show(FluteUiState(score = duetTune))
        val atRest = bounds(compose.onNodeWithTag(FIRST_FLUTE_TAG))
        show(listening(duetTune))
        assertSameBounds("the flute's part", atRest, bounds(compose.onNodeWithTag(FIRST_FLUTE_TAG)), 0.5f)
        compose.onNodeWithTag(PIANO_STAFF_TAG).assertDoesNotExist()
        compose.onNodeWithContentDescription("Piano").assertDoesNotExist()
        compose.onNodeWithContentDescription("Flute").assertDoesNotExist()
        val duetFingering = bounds(compose.onNodeWithContentDescription("Fingering for G4"))
        val duetLine = bounds(compose.onNodeWithText("👀 Check your fingers"))
        assertTrue("the fingering under the flute", duetFingering.top >= atRest.bottom)
        assertTrue("the line under the fingering, in the page", duetLine.top >= duetFingering.bottom && duetLine.bottom <= bounds(page()).bottom)
    }

    @Test
    fun the_ended_line_stands_under_the_tab_until_stop() {
        val ended = Listening(index = 1).copy(finishing = true, often = Often.LATE)
        show(FluteUiState(score = twoNotes, listening = ended, marks = mapOf(0 to StepMark.LATE, 1 to StepMark.LATE)))
        val words = "➡️ Often late. Try a slower speed"
        val line = bounds(compose.onNodeWithText(words))
        val page = bounds(page())
        assertTrue("the ended line $line under the tab ${bounds(tab())}", line.top >= bounds(tab()).bottom - OutlineWidth - 0.5.dp)
        assertTrue("at the page's top $page", line.top >= page.top && line.bottom <= page.top + 16.dp + RefusalLineHeight + 0.5.dp)
        stop().assertIsDisplayed()
        show(FluteUiState(score = twoNotes, marks = mapOf(0 to StepMark.LATE, 1 to StepMark.LATE)))
        compose.onNodeWithText(words).assertDoesNotExist()
    }

    @Test
    fun after_stop_the_marks_and_bubbles_stay_on_the_first_screen_with_no_names() {
        show(FluteUiState(score = twoNotes, marks = mapOf(0 to StepMark.LATE, 1 to StepMark.OTHER), heardInstead = mapOf(1 to 65)))
        compose.onNodeWithTag(FIRST_SCREEN_TAG).assertExists()
        compose.onNodeWithContentDescription("G4, 1 beat, too late").assertExists()
        compose.onNodeWithContentDescription("A4, 2 beats, another note").assertExists()
        val bubble = bounds(compose.onNodeWithText("F4", useUnmergedTree = true))
        assertTrue("the note heard instead in the flute's part", bubble.isInside(bounds(compose.onNodeWithTag(FIRST_FLUTE_TAG))))
        compose.onAllNodesWithTag(NAME_PILL_TAG, useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun stop_stands_where_play_was_and_back_is_stop() {
        show(FluteUiState(score = twoNotes))
        val play = bounds(play())
        val listen = bounds(listen())
        show(playing(FluteUiState(score = twoNotes)))
        val stop = bounds(stop())
        assertNear("Stop's top", play.top, stop.top, 0.5f)
        assertNear("Stop's bottom", play.bottom, stop.bottom, 0.5f)
        assertNear("Stop's left", play.left, stop.left, 0.5f)
        assertNear("Stop's right", listen.right, stop.right, 0.5f)
        play().assertDoesNotExist()
        listen().assertDoesNotExist()
        back.press(compose)
        assertEquals("Back is Stop", 1, stops)
        stop().performClick()
        assertEquals(2, stops)
    }

    @Test
    fun a_run_shows_the_first_screen_in_motion_even_with_writing_open() {
        // Upright a run is the first screen whatever screen was open (a run started on its side over writing, then turned).
        show(FluteUiState(score = twoNotes))
        compose.runOnIdle { shown.view = FluteView.WRITING }
        state.value = playing(FluteUiState(score = twoNotes))
        compose.waitForIdle()
        compose.onNodeWithTag(FIRST_SCREEN_TAG).assertExists()
        compose.onNodeWithTag(WRITING_SCREEN_TAG).assertDoesNotExist()
        stop().assertIsDisplayed()
        back.press(compose)
        assertEquals("Back is Stop", 1, stops)
    }

    @Test
    fun nothing_on_the_page_opens_writing_while_the_tune_runs() {
        show(playing(FluteUiState(score = duetTune)))
        page().performTouchInput { click(center) }
        compose.onNodeWithTag(PIANO_STAFF_TAG).performTouchInput { click(center) }
        fluteRow(2).performTouchInput { click(center) }
        assertTrue("a tap in Play opens nothing: $writeOpens", writeOpens.isEmpty())
        compose.onNodeWithContentDescription("Write the piano").assertDoesNotExist()
        show(listening(twoNotes))
        page().performTouchInput { click(center) }
        assertTrue("a tap in Listen to me opens nothing: $writeOpens", writeOpens.isEmpty())
        compose.onNodeWithContentDescription("Write the piano").assertDoesNotExist()
    }

    @Test
    fun the_corner_keys_are_whole_in_play_clear_of_the_clefs_and_take_a_tap_at_their_edges() {
        // And a crowded piano (the final review of stage 3): nothing over the upper staff, so its clef stands as high as it
        // goes, and the lines at their closest, LEAST_GAP: each hand three ledger lines off its staff, the most a drawn note
        // goes (PianoPage's rule 3), the lower hand's A1 under the bass staff and G4 over it, the upper hand's F3 under the treble.
        // One chord a hand, at the start: the lines below are worked out with every moment at one place, where rule 1 keeps
        // one moment a hand.
        val quarter = PianoTime(PianoTime.PER_QUARTER)
        val crowded = twoNotes.copy(
            piano = PianoPart.of(listOf(33 to Hand.LOWER, 67 to Hand.LOWER, 53 to Hand.UPPER).map { (midi, hand) -> PianoNote(Pitch.of(midi), PianoTime.ZERO, quarter, hand) }),
        )
        for (size in listOf(least, a55)) for (tune in listOf(duetTune, crowded)) {
            show(playing(FluteUiState(score = tune)), size)
            val fluteKey = bounds(compose.onNodeWithTag(FLUTE_CORNER_TAG, useUnmergedTree = true))
            val pianoKey = bounds(compose.onNodeWithTag(PIANO_CORNER_TAG, useUnmergedTree = true))
            for ((name, key) in listOf("flute" to fluteKey, "piano" to pianoKey)) {
                assertNear("$size: the $name key's width", CORNER_KEY.dp, key.width, 0.5f)
                assertNear("$size: the $name key's height", CORNER_KEY.dp, key.height, 0.5f)
                assertTrue("$size: the $name key $key is in the page", key.isInside(bounds(page())))
            }
            // Clear of the flute's clef tip and of the piano's clef, its shadow and the air included.
            val shadow = 4.dp
            val flute = bounds(compose.onNodeWithTag(FIRST_FLUTE_TAG))
            val s = (flute.bottom - flute.top) / tuneStaffHeight(1f)
            val clefTip = flute.top + (StaffGeometry.CLEF_TIP_Y * s).dp
            assertTrue("$size: the flute's key (${fluteKey.bottom}) clear of its clef's tip ($clefTip)", fluteKey.bottom + shadow + PageGeometry.CORNER_AIR.dp <= clefTip + 0.5.dp)
            val pianoLines = bounds(compose.onNodeWithTag(PIANO_STAFF_TAG))
            val lines = PianoGeometry.fit(hr.bertlab.fluteassistant.domain.engrave.PianoPage.of(state.value.score, xOf = { 0f }))
            if (tune == crowded) assertEquals("$size: the crowded piano's lines at their closest", PianoGeometry.LEAST_GAP, lines.gap, 0.001f)
            val clefTop = pianoLines.top + (lines.upper - PIANO_CLEF_RISE * lines.gap).dp
            assertTrue("$size: the piano's key (${pianoKey.bottom}) clear of its clef ($clefTop)", pianoKey.bottom + shadow + PageGeometry.CORNER_AIR.dp <= clefTop + 0.5.dp)
            // A tap at each key's top and bottom edge reaches it, not the lines around it.
            val naps = fluteNaps + pianoNaps
            for (tag in listOf(FLUTE_CORNER_TAG, PIANO_CORNER_TAG)) {
                compose.onNodeWithTag(tag, useUnmergedTree = true).performTouchInput { click(Offset(width / 2f, 2.dp.toPx())) }
                compose.onNodeWithTag(tag, useUnmergedTree = true).performTouchInput { click(Offset(width / 2f, height - 2.dp.toPx())) }
            }
            assertEquals("$size: two taps on each key", naps + 4, fluteNaps + pianoNaps)
            assertTrue("$size: no tap opened writing", writeOpens.isEmpty())
        }
    }

    @Test
    fun everything_fits_at_618_x_360_and_at_651_x_412_while_the_tune_runs() {
        val runs = listOf(
            "Play" to playing(FluteUiState(score = twoNotes), stone = 0),
            "Play with a piano" to playing(FluteUiState(score = duetTune), stone = 0),
            "Listen to me" to listening(twoNotes),
            "Listen to me with a piano" to listening(duetTune),
        )
        for (size in listOf(least, a55)) for ((name, run) in runs) {
            show(run, size)
            val case = "$size $name"
            val tab = bounds(compose.onNodeWithTag(TAB))
            assertFalse("$case: no scroll", compose.onNodeWithTag(FIRST_SCREEN_TAG).fetchSemanticsNode().config.contains(SemanticsActions.ScrollBy))
            assertTrue("$case: Stop is in the tab", bounds(stop()).bottom <= tab.bottom - 16.dp + 0.5.dp)
            val page = bounds(page())
            assertTrue("$case: the page ends over Stop", page.bottom <= bounds(stop()).top)
            if (run.isListening) {
                assertTrue("$case: the fingering in the page", bounds(compose.onNodeWithContentDescription("Fingering for G4")).isInside(page))
                assertTrue("$case: the line in the page", bounds(compose.onNodeWithText("👀 Check your fingers")).isInside(page))
            } else {
                assertTrue("$case: the line in the page", bounds(compose.onNodeWithText("🪈 Get ready: G4")).isInside(page))
            }
        }
    }

    @Test
    fun at_602_x_360_and_twice_the_text_the_screen_scrolls_to_stop() {
        // FluteDuetTest's fit test until stage 3, on the page: below its least the run's screen scrolls, and Stop is reached.
        show(playing(FluteUiState(score = duetTune)), DpSize(360.dp, 602.dp), fontScale = 2f)
        assertTrue("the screen scrolls", compose.onNodeWithTag(FIRST_SCREEN_TAG).fetchSemanticsNode().config.contains(SemanticsActions.ScrollBy))
        stop().performScrollTo().assertIsDisplayed()
        assertTrue("Stop is reached in the tab", bounds(stop()).bottom <= bounds(compose.onNodeWithTag(TAB)).bottom + 0.5.dp)
    }

    /** Forty-one quarter notes, the first the only D4, so its step can be asked for (as on its side). */
    private val longTune: Score = score(listOf(note(62, HoldLength.QUARTER)) + List(40) { note(60, HoldLength.QUARTER) })

    private fun theFirstStep() = compose.onAllNodesWithContentDescription("D4, 1 beat")

    /** No frame of [frames] after [change] ([what]) shows the row's first step: the staff never goes back to its start. */
    private fun assertTheStaffNeverGoesBackToItsStart(what: String, frames: Int = 90, change: () -> Unit) {
        compose.mainClock.autoAdvance = false
        theFirstStep().assertCountEquals(0)
        compose.runOnIdle { change() }
        repeat(frames) { frame ->
            compose.mainClock.advanceTimeByFrame()
            assertEquals("$what, frame $frame: the staff shows its first step again", 0, theFirstStep().fetchSemanticsNodes().size)
        }
        compose.mainClock.autoAdvance = true
    }

    @Test
    fun the_staff_keeps_its_place_when_play_starts_and_when_it_stops() {
        // Call 14: the page is one staff at rest and in a run, so a run neither scrolls it in from bar 1 nor sends it back
        // there when it ends; what the run earned stays in view.
        show(FluteUiState(score = longTune), least)
        repeat(4) {
            fluteRow(41).performTouchInput { swipeLeft() }
            compose.waitForIdle()
        }
        settle()
        assertTheStaffNeverGoesBackToItsStart("Play starts") { state.value = playing(FluteUiState(score = longTune), index = 38) }
        assertTheStaffNeverGoesBackToItsStart("Play stops") { state.value = FluteUiState(score = longTune) }
        // Listen to me's ended screen, then Stop.
        show(FluteUiState(score = longTune, listening = Listening(index = 38), beatLead = 4), least)
        compose.waitForIdle()
        assertTheStaffNeverGoesBackToItsStart("the run ends") { state.value = state.value.copy(listening = Listening(index = 38).copy(finishing = true, often = Often.LATE)) }
        assertTheStaffNeverGoesBackToItsStart("Stop after the run") { state.value = FluteUiState(score = longTune) }
    }

    @Test
    fun every_line_of_listen_to_me_is_whole_in_croatian_at_360_and_twice_the_text() {
        // The page's inside is 32 dp narrower than the old running screen's room (Review focus 5, the final review of stage 3).
        val lines = listOf(
            Listening(index = 0, hearing = Hearing.QUIET_UNCLEAR) to "📱 Dođi bliže mobitelu",
            Listening(index = 0, hearing = Hearing.LOUD_UNCLEAR) to "🎵 Odsviraj jedan dug, čist ton",
            Listening(index = 0, remark = StepMark.LONG) to "✋ Predugo, pusti ranije",
            Listening(index = 0, remark = StepMark.EARLY) to "⬅️ Pričekaj otkucaj",
            Listening(index = 0, remark = StepMark.LATE) to "➡️ Malo ranije",
            Listening(index = 0, remark = StepMark.HIGH) to "⬇️ Malo niže",
            Listening(index = 0, tongued = true) to "✂️ Poveži ih, bez jezika",
            Listening(index = 0, remark = StepMark.SHORT) to "⏳ Prekratko, drži dulje",
            Listening(index = 0, remark = StepMark.SHORT, faded = true) to "😮‍💨 Možda nema zraka? Udahni",
            Listening(index = 0, wrong = WrongNote(0, 64)) to "👀 Provjeri prste",
        )
        show(FluteUiState(score = twoNotes), least, Locale.forLanguageTag("hr"), fontScale = 2f)
        for ((listening, words) in lines) {
            compose.runOnIdle { state.value = FluteUiState(score = twoNotes, listening = listening) }
            assertWhole(words, compose.onNodeWithText(words), textScale = 2f)
            val line = bounds(compose.onNodeWithText(words))
            val page = bounds(page())
            assertTrue("$words: $line in the page $page", line.left >= page.left && line.right <= page.right && line.bottom <= page.bottom)
        }
    }

    @Test
    fun listen_to_me_shows_the_flutes_corner_awake_though_it_was_napped_in_play() {
        // The child plays the flute to the microphone: a 💤 on it would say the flute sleeps (the final review of stage 3, m3).
        // The nap itself stays (it is Play's), and the corner shows it again after Stop.
        show(listening(duetTune, wrong = false).copy(fluteAsleep = true))
        compose.onNodeWithTag(FLUTE_CORNER_TAG, useUnmergedTree = true).assertExists()
        compose.onAllNodesWithTag(CORNER_SLEEP_TAG, useUnmergedTree = true).assertCountEquals(0)
        compose.runOnIdle { state.value = FluteUiState(score = duetTune, fluteAsleep = true) }
        compose.onAllNodesWithTag(CORNER_SLEEP_TAG, useUnmergedTree = true).assertCountEquals(1)
    }

    /** Forty-one quarter notes up and up the semitones from C4, so the steps in view are told apart by what each says. */
    private val climbing: Score = score(List(41) { note(60 + it % 12, HoldLength.QUARTER) })

    @Test
    fun stop_leaves_the_steps_where_the_run_had_them() {
        // The run's place is kept (call 14) and the count-in's room goes at Stop (the stones are the run's): the steps must
        // stay where they stood, not slide left by that room (the final review of stage 3, I2).
        show(FluteUiState(score = climbing), least)
        compose.runOnIdle { state.value = playing(FluteUiState(score = climbing), index = 20) }
        settle()
        val ran = steps(41).associate { (left, said) -> said to left }
        compose.runOnIdle { state.value = FluteUiState(score = climbing) }
        settle()
        val after = steps(41).filter { (_, said) -> said in ran }
        assertTrue("some steps of the run's place are still in view: ${steps(41)} against $ran", after.size >= 3)
        after.forEach { (left, said) -> assertNear("$said after Stop", ran.getValue(said), left, 1f) }
    }

    @Test
    fun stop_on_a_stone_of_the_count_in_shows_the_tune_from_its_start() {
        show(FluteUiState(score = longTune), least)
        val atRest = bounds(theFirstStep()[0])
        compose.runOnIdle { state.value = playing(FluteUiState(score = longTune), index = 0, stone = 3) }
        settle()
        compose.runOnIdle { state.value = FluteUiState(score = longTune) }
        settle()
        theFirstStep().assertCountEquals(1)
        assertNear("the first step where it stands at rest", atRest.left, bounds(theFirstStep()[0]).left, 1f)
    }

    @Test
    fun a_file_that_comes_while_the_tune_runs_shows_its_tune_from_its_start() {
        // A file ends the run and changes the tune in one step (the view model's onIncoming): the run's place is the old
        // tune's, and the first screen shows a tune from its start (the final review of stage 3, I1).
        show(FluteUiState(score = longTune), least)
        val atRest = bounds(theFirstStep()[0])
        compose.runOnIdle { state.value = playing(FluteUiState(score = longTune), index = 38) }
        settle()
        theFirstStep().assertCountEquals(0)
        val another = score(listOf(note(62, HoldLength.QUARTER)) + List(39) { note(64, HoldLength.QUARTER) })
        compose.runOnIdle { state.value = FluteUiState(score = another) }
        settle()
        theFirstStep().assertCountEquals(1)
        assertNear("the new tune's first step where a first step stands at rest", atRest.left, bounds(theFirstStep()[0]).left, 1f)
    }

    @Test
    fun play_of_a_tune_whose_piano_goes_on_keeps_its_place_when_it_ends() {
        // Play's line goes on with a rest to the piano's end (Performance.scoreToPlay) and goes back to the child's at the end:
        // the same tune, so the place stays.
        val longer = longTune.copy(piano = PianoPart.of(listOf(PianoNote(Pitch.of(48), PianoTime.ZERO, PianoTime(PianoTime.PER_QUARTER * 44), Hand.LOWER))))
        show(FluteUiState(score = longer), least)
        repeat(4) {
            fluteRow(41).performTouchInput { swipeLeft() }
            compose.waitForIdle()
        }
        settle()
        val play = playing(FluteUiState(score = longer), index = 38)
        assertTrue("Play's line is the child's and a rest", play.playScore != null && play.tune.size == longer.line.items.size + 1)
        assertTheStaffNeverGoesBackToItsStart("Play starts") { state.value = play }
        assertTheStaffNeverGoesBackToItsStart("Play ends") { state.value = FluteUiState(score = longer) }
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
