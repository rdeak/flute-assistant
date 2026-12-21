// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.bertlab.fluteassistant.domain.edit.CaretTaps
import hr.bertlab.fluteassistant.domain.edit.HoldLength
import hr.bertlab.fluteassistant.domain.edit.Part
import hr.bertlab.fluteassistant.domain.edit.PianoHeld
import hr.bertlab.fluteassistant.domain.engrave.PianoPage
import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import hr.bertlab.fluteassistant.domain.score.Hand
import hr.bertlab.fluteassistant.domain.score.PianoNote
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.note
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.ui.common.LocaleProvider
import hr.bertlab.fluteassistant.ui.common.StagePadding
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import hr.bertlab.fluteassistant.ui.common.SidewaysHost
import hr.bertlab.fluteassistant.ui.common.assertNear
import hr.bertlab.fluteassistant.ui.common.bounds
import hr.bertlab.fluteassistant.ui.common.change
import hr.bertlab.fluteassistant.ui.common.isInside
import hr.bertlab.fluteassistant.ui.common.isNear
import hr.bertlab.fluteassistant.ui.common.needsDevice
import hr.bertlab.fluteassistant.ui.common.noteColor
import hr.bertlab.fluteassistant.ui.metronome.MetronomeUiState
import hr.bertlab.fluteassistant.ui.theme.LightFluteColors
import hr.bertlab.fluteassistant.ui.theme.Sun
import java.util.Locale
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The stage while 🎹 is chosen (spec `2026-12-08-flute-piano-design.md`, "The stage while 🎹 is chosen"): the flute's names
 * as small pills, the piano's two lines, a pill a step under them, in the same box, so no key moves; since 2026-12-15 (spec
 * `2026-12-15-piano-caret-design.md`, "The stage") the caret where the next note goes, the lit rectangle behind the chosen or
 * held step and the row's place as a text editor's (the yellow column, its rings and its follow until then).
 */
@RunWith(AndroidJUnit4::class)
class PianoWritingTest {

    @get:Rule
    val compose = createComposeRule()

    private lateinit var state: MutableState<FluteUiState>
    private val tapped = mutableListOf<Int>()
    private var stageTaps = 0
    private var clefTaps = 0
    private val barTaps = mutableListOf<Int>()

    /** What a tap on a bar line does beside being counted: nothing by default, the writer's table where a test says ([tapTable]). */
    private var onBar: (Int) -> Unit = {}

    /** The screen shown, writing by default; a test of writing opened starts on the first screen. */
    private var shown = ShownView(FluteView.WRITING)

    /** What a tap on a piano step does beside being counted: nothing by default, the writer's table where a test says ([tapTable]). */
    private var onStep: (Int) -> Unit = {}

    /** Whether the turnable host ([showTurnable]) stands the phone on its side. */
    private var sideways by mutableStateOf(true)

    private val tune = score(listOf(67, 69, 71, 72, 71, 69, 67, 65).map { note(it, HoldLength.QUARTER) })

    private fun pn(midi: Int, start: Int, length: Int = PianoTime.PER_QUARTER) =
        PianoNote(Pitch.of(midi), PianoTime(start), PianoTime(length), if (midi >= 60) Hand.UPPER else Hand.LOWER)

    /** C3, then a chord of C3 E3 G3 a half long, a quarter's silence, then G3. */
    private val piano = PianoPart.of(listOf(pn(48, 0), pn(48, 48, 96), pn(52, 48, 96), pn(55, 48, 96), pn(55, 192)))

    private fun pianoChosen(score: Score = tune.copy(piano = piano)) = FluteUiState(score = score, writing = Part.PIANO)

    /** The language the content is shown in: a second [show] may change it, as a language chosen in the app re-creates the screen. */
    private var language by mutableStateOf(Locale.ENGLISH)

    private fun content(locale: Locale): @Composable () -> Unit {
        language = locale
        return { Content() }
    }

    @Composable
    private fun Content() {
        LocaleProvider(language) {
            FluteContent(
                state = shown.of(state.value).ticked().pianoOpened(),
                metronome = MetronomeUiState(config = MetronomeConfig(bpm = 100, timeSignature = state.value.score.time)),
                actions = FluteActions(
                    onPianoStepTapped = {
                        tapped += it
                        onStep(it)
                    },
                    onStageTapped = { stageTaps++ },
                    onClefTapped = { clefTaps++ },
                    onBarTapped = {
                        barTaps += it
                        onBar(it)
                    },
                ),
            )
        }
    }

    /** The size and text scale the first [show] of a test hosted the content at. */
    private var shownAt: List<Any>? = null

    /**
     * Hosts the content at [width] by [height] dp, the text at [fontScale], in [locale], showing [initial]. A second call in a test
     * changes only what the one content shows and its language (a test may set its content once), so it must ask for the first
     * call's size and text, which it cannot change.
     */
    private fun show(initial: FluteUiState, width: Int = 412, height: Int = 653, fontScale: Float = 1f, locale: Locale = Locale.ENGLISH) {
        val at = listOf(width, height, fontScale)
        if (::state.isInitialized) {
            assertEquals("a second show() keeps the first one's size and text", shownAt, at)
            compose.change {
                state.value = initial
                language = locale
            }
            return
        }
        state = mutableStateOf(initial)
        shownAt = at
        val screen = content(locale)
        compose.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.FontScale(fontScale) then DeviceConfigurationOverride.ForcedSize(DpSize(width.dp, 900.dp)),
            ) {
                Box(Modifier.wrapContentHeight(Alignment.Top).height(height.dp)) { screen() }
            }
        }
    }

    private fun bounds(tag: String): DpRect = bounds(compose.onNodeWithTag(tag, useUnmergedTree = true))

    /** The piano step a screen reader hears as [name] (a letter key has its name too). */
    private fun step(name: String) = compose.onNode(heardAs(name) and hasAnyAncestor(hasTestTag(PIANO_ROW_TAG)))

    private fun steps(name: String) = compose.onAllNodes(heardAs(name) and hasAnyAncestor(hasTestTag(PIANO_ROW_TAG)))

    /** A step heard as [name], with or without its length after it ("C3", "C3, 1 beat"; never "C3, E3, G3, 2 beats" for "C3"). */
    private fun heardAs(name: String) = SemanticsMatcher("heard as $name") { node ->
        node.config.getOrElseNullable(SemanticsProperties.ContentDescription) { null }.orEmpty().any { said ->
            said == name || (said.startsWith("$name, ") && said.removePrefix("$name, ").let { ',' !in it && "beat" in it })
        }
    }

    /** Where the block stands in the stage's box: its top, from the box's top. */
    private fun blockTop(): Float {
        val box = bounds(PIANO_WRITING_TAG)
        return PianoWritingGeometry.blockTop((box.bottom - box.top).value)
    }

    @Test
    fun with_the_piano_chosen_the_stage_shows_the_flutes_names_the_pianos_two_lines_and_a_pill_a_step() {
        show(pianoChosen())
        compose.onNodeWithTag(PIANO_WRITING_TAG, useUnmergedTree = true).assertExists()
        // The flute's staff is not there: its line is not read out.
        compose.onNode(hasContentDescription("Your tune", substring = true)).assertDoesNotExist()
        for (name in listOf("C3", "C3, E3, G3", "Rest, 1 beat", "G3")) step(name).assertExists()
        // Each step stands where its room is: one after the other, the chord twice the C3's room.
        val c3 = bounds(step("C3"))
        val chord = bounds(step("C3, E3, G3"))
        assertEquals(c3.right.value, chord.left.value, 0.5f)
        assertEquals(2 * StaffGeometry.BEAT_WIDTH, (chord.right - chord.left).value, 0.5f)
        // The stage is the flute's, to the dp: its card does not change size with the toggle.
        val piano = bounds(FLUTE_STAGE_TAG)
        compose.runOnIdle { state.value = state.value.copy(writing = Part.FLUTE) }
        compose.onNodeWithTag(PIANO_WRITING_TAG, useUnmergedTree = true).assertDoesNotExist()
        val flute = bounds(FLUTE_STAGE_TAG)
        assertEquals(flute.top.value, piano.top.value, 0.01f)
        assertEquals(flute.bottom.value, piano.bottom.value, 0.01f)
    }

    @Test
    fun on_its_side_writing_has_no_knob_and_no_book_and_the_tabs_stand_on_the_card() {
        // Since stage 5 writing on its side is the writing screen upright's, side by side: no knob, no book (drawing 4).
        showSideways(640, 360)
        compose.onNode(hasContentDescription("Speed:", substring = true)).assertDoesNotExist()
        compose.onNode(hasContentDescription(", tap to choose another", substring = true)).assertDoesNotExist()
        val stage = bounds(FLUTE_STAGE_TAG)
        assertEquals("the tabs' foot on the card's top", (stage.top + OutlineWidth).value, bounds(INSTRUMENT_TABS_TAG).bottom.value, 0.5f)
    }

    @Test
    fun a_chords_pill_is_cut_in_two_the_highest_letter_over_the_lowest() {
        show(pianoChosen())
        step("C3, E3, G3").assertExists()
        needsDevice()
        val box = bounds(PIANO_WRITING_TAG)
        val chord = bounds(step("C3, E3, G3"))
        val image = compose.onNodeWithTag(PIANO_WRITING_TAG, useUnmergedTree = true).captureToImage().toPixelMap()
        val px = image.width / (box.right - box.left).value
        val top = blockTop() + PianoWritingGeometry.BLOCK - PianoWritingGeometry.PIANO_PILL
        // Past the name, in its first beat's room: the upper half G's color, the lower C's.
        val x = ((chord.left - box.left).value + StaffGeometry.BEAT_WIDTH + 12f) * px
        val high = image[x.toInt(), ((top + 9f) * px).toInt()]
        val low = image[x.toInt(), ((top + PianoWritingGeometry.PIANO_PILL - 9f) * px).toInt()]
        assertTrue("the upper half G's: $high", high.isNear(noteColor(Pitch.of(55))))
        assertTrue("the lower half C's: $low", low.isNear(noteColor(Pitch.of(48))))
    }

    @Test
    fun a_screen_reader_hears_a_piano_step_with_its_length_and_the_row_as_your_piano() {
        // The review of stage 2: a step said its names only, and the row nothing. As the flute's staff, no new word but the
        // row's: the names, then the length in beats ("Rest, 1 beat" already did); the row the sounding steps.
        show(pianoChosen())
        compose.onNode(hasContentDescription("C3, E3, G3, 2 beats") and hasAnyAncestor(hasTestTag(PIANO_ROW_TAG))).assertExists()
        compose.onNode(hasContentDescription("C3, 1 beat") and hasAnyAncestor(hasTestTag(PIANO_ROW_TAG))).assertExists()
        compose.onNodeWithTag(PIANO_ROW_TAG).assertContentDescriptionEquals("Your piano, 3 notes")
    }

    @Test
    fun a_bar_line_through_a_steps_pill_leaves_its_name_whole() {
        // A quarter begun an eighth before the bar: its first piece is half a beat's room, and the bar line, 5 dp past it,
        // falls where its name stands (the review of stage 2). The bar line is left out of that pill, whole: a line broken
        // round the name left stubs over and under it (a dot between a chord's two names, the final review's pictures);
        // the staves above still show the bar line.
        val q = PianoTime.PER_QUARTER
        show(pianoChosen(tune.copy(piano = PianoPart.of(listOf(pn(55, 0, 3 * q + q / 2), pn(48, 3 * q + q / 2, q))))))
        step("C3").assertExists()
        needsDevice()
        val box = bounds(PIANO_WRITING_TAG)
        val c3 = bounds(step("C3"))
        val image = compose.onNodeWithTag(PIANO_WRITING_TAG, useUnmergedTree = true).captureToImage().toPixelMap()
        val px = image.width / (box.right - box.left).value
        val top = blockTop() + PianoWritingGeometry.BLOCK - PianoWritingGeometry.PIANO_PILL
        val bar = (((c3.right - box.left).value + StaffGeometry.BAR_SLOT / 2) * px).toInt()
        val middle = top + PianoWritingGeometry.PIANO_PILL / 2
        val down = ((middle - 5f) * px).toInt()..((middle + 5f) * px).toInt()
        val red = down.count { image[bar, it].isNear(noteColor(Pitch.of(48))) }
        assertTrue("no bar line through the name: $red of ${down.count()} pixels down it are C's color", red >= 3)
        for (y in listOf(top + 5f, top + PianoWritingGeometry.PIANO_PILL - 5f)) {
            val at = image[bar, (y * px).toInt()]
            assertTrue("no stub of the bar line over or under the name at $y dp: $at", at.isNear(noteColor(Pitch.of(48))))
        }
    }

    @Test
    fun a_tap_on_the_bar_line_inside_a_steps_pill_is_a_tap_on_that_step() {
        // C3 a whole note from the bar's middle: its pill runs on over the bar line unbroken, and the bar line's room in it
        // is the step's, as the child sees it (the review of stage 2), never the stage's.
        val q = PianoTime.PER_QUARTER
        show(pianoChosen(tune.copy(piano = PianoPart.of(listOf(pn(55, 0, 2 * q), pn(48, 2 * q, 4 * q))))))
        val box = bounds(PIANO_WRITING_TAG)
        val c3 = bounds(step("C3"))
        compose.onNodeWithTag(PIANO_WRITING_TAG, useUnmergedTree = true).performTouchInput {
            click(Offset((c3.right - box.left + (StaffGeometry.BAR_SLOT / 2).dp).toPx(), ((c3.top + c3.bottom) / 2 - box.top).toPx()))
        }
        assertEquals(listOf(1), tapped)
        assertEquals(0, stageTaps)
    }

    @Test
    fun a_tap_on_a_piano_step_calls_its_index_and_a_tap_beside_them_lets_the_choice_go() {
        show(pianoChosen().copy(pianoSelected = 1))
        step("G3").performClick()
        assertEquals(listOf(3), tapped)
        step("C3, E3, G3").performClick()
        assertEquals(listOf(3, 1), tapped)
        assertEquals(0, stageTaps)
        // Near the box's right edge, past the piano's end: beside every step.
        compose.onNodeWithTag(PIANO_WRITING_TAG, useUnmergedTree = true).performTouchInput { click(Offset(right - 10.dp.toPx(), centerY)) }
        assertEquals(1, stageTaps)
        assertEquals(listOf(3, 1), tapped)
    }

    @Test
    fun a_screen_reader_hears_a_steps_names_a_chords_all_the_chosen_one_selected_and_nothing_of_the_flutes_names() {
        show(pianoChosen().copy(pianoSelected = 1))
        step("C3, E3, G3").assertIsSelected()
        step("C3").assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Selected))
        step("Rest, 1 beat").assertExists()
        // The flute's G4 and A4 are drawn as names, and said by nothing.
        for (name in listOf("G4", "A4", "B4", "C5")) compose.onNode(hasContentDescription(name, substring = true)).assertDoesNotExist()
    }

    /** Every piece of the stage inside its box and the box inside its card, the block centered in the box under the tabs. */
    private fun assertFits(case: String) {
        val stage = bounds(FLUTE_STAGE_TAG)
        val box = bounds(PIANO_WRITING_TAG)
        assertTrue("$case: the stage's box inside the card", box.top >= stage.top && box.bottom <= stage.bottom)
        // The steps in view (the row stands at the caret, at the end): each inside the box.
        step("G3").assertExists()
        for (name in listOf("C3", "C3, E3, G3", "G3")) {
            for (i in steps(name).fetchSemanticsNodes().indices) {
                val cell = bounds(steps(name)[i])
                assertTrue("$case: $name inside the box", cell.top >= box.top && cell.bottom <= box.bottom + 0.5.dp)
            }
        }
        // The writing screen has no book and no knob, upright since 2026-12-10 and on its side since stage 5: the stage is the box alone.
        compose.onNode(hasContentDescription(", tap to choose another", substring = true)).assertDoesNotExist()
        compose.onNode(hasContentDescription("Speed:", substring = true)).assertDoesNotExist()
        // The caret from over the upper staff to under the piano's pills (the yellow column's place until 2026-12-15).
        val caret = bounds(caret())
        assertEquals(box.top.value + blockTop() + PianoWritingGeometry.BLOCK + PianoWritingGeometry.COLUMN_AIR, caret.bottom.value, 0.5f)
        // The tabs stand on the card, over the box (upright since 2026-12-10, on its side since stage 5): the block is centered in all of it.
        assertTrue("$case: the caret inside the box", caret.top >= box.top - 0.5.dp && caret.bottom <= box.bottom + 0.5.dp)
        assertEquals("$case: the block centered in the box", blockTop(), (box.bottom - box.top).value - blockTop() - PianoWritingGeometry.BLOCK, 0.5f)
        assertTrue("$case: the tabs over the caret", bounds(INSTRUMENT_TABS_TAG).top < caret.top)
    }

    @Test
    fun everything_fits_at_412_by_653() {
        show(pianoChosen())
        assertFits("412 by 653")
    }

    @Test
    fun everything_fits_at_360_by_602_at_twice_the_text() {
        show(pianoChosen(), width = 360, height = 602, fontScale = 2f)
        assertFits("360 by 602 at twice the text")
    }

    private fun showSideways(width: Int, height: Int) {
        state = mutableStateOf(pianoChosen())
        val screen = content(Locale.ENGLISH)
        compose.setContent { SidewaysHost(width = width, height = height, content = screen) }
        val box = bounds(PIANO_WRITING_TAG)
        val stage = bounds(FLUTE_STAGE_TAG)
        // The card's whole inside: its padding all round.
        assertEquals("$width: the box's top", (stage.top + StagePadding).value, box.top.value, 0.5f)
        assertEquals("$width: the box's bottom", (stage.bottom - StagePadding).value, box.bottom.value, 0.5f)
        assertFits("$width by $height on its side")
    }

    /** At 640 by 360 the card's inside is 245 dp, under upright's 257: the block (206) still stands whole, centered in it. */
    @Test
    fun on_its_side_the_stage_fits_its_card_under_the_tabs_at_915_by_411() = showSideways(915, 411)

    @Test
    fun on_its_side_the_stage_fits_its_card_under_the_tabs_at_640_by_360() = showSideways(640, 360)

    @Test
    fun after_a_step_of_three_bars_the_caret_is_in_view_at_360() {
        // The row stands the step before the caret's last piece at its start, never a whole long note (the yellow column was
        // what stood in view until 2026-12-15).
        show(pianoChosen(tune.copy(piano = PianoPart.of(listOf(pn(48, 0, 3 * 4 * PianoTime.PER_QUARTER))))), width = 360, height = 602)
        val row = bounds(PIANO_ROW_TAG)
        assertTrue("the caret ${bounds(caret())} in the row $row", bounds(caret()).isInside(row))
    }

    @Test
    fun a_note_growing_under_a_key_keeps_its_head_in_view_on_the_narrowest_row_on_its_side() {
        // A bar's C3, then a G3 a key holds, a half by now: on the 640 by 360 phone on its side the row is narrow, and the
        // note's head stays in view with half the knob's box after it, as the flute's held head does
        // (`StaffGeometry.followScroll`; its room's end, the yellow column's, until 2026-12-15); let go, the caret after it.
        val score = tune.copy(piano = PianoPart.of(listOf(pn(48, 0, 4 * PianoTime.PER_QUARTER), pn(55, 4 * PianoTime.PER_QUARTER, 2 * PianoTime.PER_QUARTER))))
        val held = PianoHeld(55, PianoTime(4 * PianoTime.PER_QUARTER), key = 4)
        state = mutableStateOf(pianoChosen(score).copy(pianoHeld = held))
        val screen = content(Locale.ENGLISH)
        compose.setContent { SidewaysHost(width = 640, height = 360, content = screen) }
        val row = bounds(PIANO_ROW_TAG)
        val note = bounds(step("G3"))
        val head = note.left + StaffGeometry.HEAD_X.dp
        assertTrue("the held note's start ${note.left} in the row from ${row.left}", note.left >= row.left - 0.5.dp)
        assertTrue("the held note's head $head and air after it in the row to ${row.right}", head + (StaffGeometry.CORNER_BUTTON / 2).dp <= row.right + 0.5.dp)
        compose.change { state.value = state.value.copy(pianoHeld = null) }
        assertTrue("let go, the caret in the row", bounds(caret()).isInside(bounds(PIANO_ROW_TAG)))
    }

    @Test
    fun a_chosen_step_erased_after_scrolling_back_leaves_the_row_where_it_is_until_a_key_writes_at_the_end() {
        // D3 first, then C3 and G3 by turns over eight bars, the third quarter silent: erasing the second takes it and its
        // time (a step fewer, everything after it a quarter sooner, since 2026-12-15), and the row moves nothing.
        val notes = List(32) { q -> q }.filter { it != 2 }.map { q -> pn(if (q == 0) 50 else if (q % 2 == 1) 48 else 55, q * PianoTime.PER_QUARTER) }
        val erased = notes.filter { it.start.ticks != PianoTime.PER_QUARTER }
            .map { if (it.start.ticks > PianoTime.PER_QUARTER) it.copy(start = it.start - PianoTime(PianoTime.PER_QUARTER)) else it }
        show(pianoChosen(tune.copy(piano = PianoPart.of(notes))))
        compose.onNodeWithTag(PIANO_ROW_TAG, useUnmergedTree = true).performScrollToIndex(0)
        compose.waitForIdle()
        val before = bounds(step("D3"))
        // Chosen as the writer chooses (since 2026-12-15): a tap puts the caret after it, a second chooses it; erased, the caret
        // stands where it was, after D3, on the card.
        state.value = state.value.copy(pianoCaret = 2)
        compose.waitForIdle()
        state.value = state.value.copy(pianoSelected = 1)
        compose.waitForIdle()
        state.value = state.value.copy(score = state.value.score.copy(piano = PianoPart.of(erased)), pianoSelected = null, pianoCaret = 1)
        compose.waitForIdle()
        assertEquals("the row stays where the child has it", before.left.value, bounds(step("D3")).left.value, 0.5f)
        // The caret put at the end (a tap on the stage) and the next key writing there, an E3 under the finger: the row goes to it.
        val end = 31 * PianoTime.PER_QUARTER
        state.value = state.value.copy(
            score = state.value.score.copy(piano = PianoPart.of(erased + pn(52, end))),
            pianoHeld = PianoHeld(52, PianoTime(end), key = 2),
            pianoCaret = null,
        )
        compose.waitForIdle()
        step("D3").assertDoesNotExist()
        val row = bounds(PIANO_ROW_TAG)
        val held = bounds(step("E3"))
        assertTrue("the held E3 in view", held.left >= row.left - 0.5.dp && held.right <= row.right + 0.5.dp)
    }

    @Test
    fun a_piano_of_1200_quarters_of_sixteenths_is_drawn_at_density_4() {
        val sixteenth = PianoTime.PER_QUARTER / 4
        val inStaff = listOf(43, 45, 47, 48, 50, 52, 53, 55, 57)
        val notes = List(4_800) { PianoNote(Pitch.of(inStaff[it % inStaff.size]), PianoTime(it * sixteenth), PianoTime(sixteenth), Hand.LOWER) }
        state = mutableStateOf(pianoChosen(tune.copy(piano = PianoPart.of(notes))))
        val screen = content(Locale.ENGLISH)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(4f)) {
                Box(Modifier.requiredSize(412.dp, 653.dp)) { screen() }
            }
        }
        // The row stands at its end, the caret in view (the yellow column until 2026-12-15): the last step, B2 (4,799 % 9 = 2),
        // is a beat wide just before the 300th bar's line and the caret after it, and a tap on it is its own.
        val lastB2 = steps("B2").fetchSemanticsNodes().indices.map { steps("B2")[it] }.maxBy { bounds(it).left }
        val last = bounds(lastB2)
        assertEquals(StaffGeometry.BEAT_WIDTH, (last.right - last.left).value, 0.5f)
        val caret = bounds(caret())
        assertEquals(last.right.value + StaffGeometry.BAR_SLOT + StaffGeometry.CARET_END_X_AFTER_BAR, ((caret.left + caret.right) / 2).value, 0.5f)
        lastB2.performClick()
        assertEquals(listOf(4_799), tapped)
        compose.onNodeWithTag(PIANO_WRITING_TAG, useUnmergedTree = true).captureToImage()
        // And at its start, the first, G2.
        compose.onNodeWithTag(PIANO_ROW_TAG, useUnmergedTree = true).performScrollToIndex(0)
        val firstG2 = steps("G2").fetchSemanticsNodes().indices.map { steps("G2")[it] }.minBy { bounds(it).left }
        firstG2.performClick()
        assertEquals(listOf(4_799, 0), tapped)
        compose.onNodeWithTag(PIANO_WRITING_TAG, useUnmergedTree = true).captureToImage()
    }

    // ---- The caret and the lit rectangle (since 2026-12-15, spec `2026-12-15-piano-caret-design.md`, "The stage") ----

    private val q = PianoTime.PER_QUARTER

    private fun caret() = compose.onNodeWithContentDescription("Next note goes here")

    private fun middleX(rect: DpRect) = (rect.left + rect.right) / 2

    private fun row() = bounds(PIANO_ROW_TAG)

    private fun rowNode() = compose.onNodeWithTag(PIANO_ROW_TAG, useUnmergedTree = true)

    /** The piano's lines as the stage spaces them for [score] (they go by the notes' places alone, not by their spacing). */
    private fun linesOf(score: Score) = PianoWritingGeometry.lines(PianoPage.of(score, { it.ticks.toFloat() }, minApart = 0f))

    /** Every white key from C3 to B5 with the name a screen reader says, each named apart. */
    private val whites = listOf(
        48 to "C3", 50 to "D3", 52 to "E3", 53 to "F3", 55 to "G3", 57 to "A3", 59 to "B3",
        60 to "C4", 62 to "D4", 64 to "E4", 65 to "F4", 67 to "G4", 69 to "A4", 71 to "B4",
        72 to "C5", 74 to "D5", 76 to "E5", 77 to "F5", 79 to "G5", 81 to "A5", 83 to "B5",
    )

    /** [whites] a quarter each, from [from] ticks: 21 steps over five bars and more. */
    private fun whiteQuarters(from: Int = 0) = whites.mapIndexed { i, (midi, _) -> pn(midi, from + i * q) }

    /** A step heard as [name] with a quarter's length. */
    private fun quarter(name: String) = "$name, 1 beat"

    /**
     * Taps on steps through the writer's table (`CaretTaps`): the caret after the step, a second tap there chooses it. A bar
     * line's tap is the tap on the step before it, by the same table.
     */
    private fun tapTable(): MutableList<Int> {
        val taps = mutableListOf<Int>()
        val table = { index: Int ->
            val now = state.value
            val after = CaretTaps.tap(index, now.pianoSelected, now.pianoCaretAt)
            state.value = now.copy(pianoSelected = after.selected, pianoCaret = after.caret)
        }
        onStep = { index ->
            taps += index
            table(index)
        }
        onBar = table
        return taps
    }

    /**
     * [whites] after a few notes of five sixteenths that move them along by a quarter of a beat each, shown from the start (the
     * caret before the first step, as the clef's tap leaves it) until a quarter stands across the row's right edge with 5 to 25
     * dp of it on the card: its index in the part, and a spot on it 3 dp inside the row's edge, from the row's left.
     */
    private fun quarterCutAtTheEdge(show: (FluteUiState) -> Unit): Pair<Int, Dp> {
        for (lead in 0..3) {
            val leading = List(lead) { pn(38 + 2 * it, it * 60, 60) }
            show(pianoChosen(tune.copy(piano = PianoPart.of(leading + whiteQuarters(from = lead * 60)))).copy(pianoCaret = 0))
            val row = row()
            // Not the last quarter of a bar: the caret after it stands on the bar line, 5 dp past it, and the move for it would
            // bring that bar line under the spot (the flute's staff has the same few dp at its edge, `StaffGeometry.TAP_EDGE_AIR`);
            // a bar line's tap is the step's since 2026-12-15, and `barEndingQuarterCutAtTheEdge` is where that quarter is tapped.
            val cut = whites.indices.firstOrNull { i ->
                val name = quarter(whites[i].second)
                (lead * 60 + (i + 1) * q) % (4 * q) != 0 && steps(name).fetchSemanticsNodes().size == 1 &&
                    bounds(step(name)).let { it.right > row.right + 2.dp && it.left in (row.right - 25.dp)..(row.right - 5.dp) }
            }
            if (cut != null) return (lead + cut) to (row.right - row.left - 3.dp)
        }
        error("no quarter stands across the right edge")
    }

    /** The pitches of the steps before the quarters of [barEndingQuarterCutAtTheEdge], white keys under C3, so every name stands apart. */
    private val leadPitches = listOf(24, 26, 28, 29, 31, 33, 35, 36, 38, 40, 41, 43, 45, 47)

    /**
     * [whites] after a few quarters and pairs of eighths (a quarter is 29 dp wide, a pair 58, so they move the steps along by
     * 29 dp at a time while the bars stay where the ticks put them), shown from the start until a quarter that ends a bar stands
     * across the row's right edge with 5 to 25 dp of it on the card: its index in the part, and a spot on it 3 dp inside the row's
     * edge, from the row's left.
     */
    private fun barEndingQuarterCutAtTheEdge(show: (FluteUiState) -> Unit): Pair<Int, Dp> {
        for (quarters in 0..4) {
            for (pairs in 0..4) {
                val lead = List(quarters) { pn(leadPitches[it], it * q) } +
                    List(pairs * 2) { pn(leadPitches[quarters + it], quarters * q + it * q / 2, q / 2) }
                val before = quarters + pairs
                show(pianoChosen(tune.copy(piano = PianoPart.of(lead + whiteQuarters(from = before * q)))).copy(pianoCaret = 0))
                val row = row()
                val cut = whites.indices.firstOrNull { i ->
                    val name = quarter(whites[i].second)
                    (before + i + 1) % 4 == 0 && steps(name).fetchSemanticsNodes().size == 1 &&
                        bounds(step(name)).let { it.right > row.right + 2.dp && it.left in (row.right - 25.dp)..(row.right - 5.dp) }
                }
                if (cut != null) return (quarters + 2 * pairs + cut) to (row.right - row.left - 3.dp)
            }
        }
        error("no quarter that ends a bar stands across the right edge")
    }

    /**
     * A quarter that ends a bar, cut at the row's right edge, tapped twice a child's quick 150 ms apart 3 dp inside the edge: the
     * caret after it stands on the bar line, and the quarter's own edge is then 7.5 dp in (the bar line's slot is the piano's
     * step before it, `stepBeforeBar`), so a second tap that finds the row moved lands on that slot and not on the quarter. A bar
     * line's tap is the tap on the step before it (since 2026-12-15), so the quarter is chosen whichever the second tap lands on.
     */
    @Test
    fun a_quarter_that_ends_a_bar_cut_at_the_right_edge_is_chosen_by_a_quick_second_tap_at_the_same_spot() {
        val taps = tapTable()
        val (at, x) = barEndingQuarterCutAtTheEdge { show(it, width = 360, height = 602) }
        compose.mainClock.autoAdvance = false
        rowNode().performTouchInput { click(Offset(x.toPx(), height / 2f)) }
        // What the tap changed is let through before the clock moves, as in the flute's same test (Compose 1.13 under
        // Robolectric, 2026-12-21).
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(150)
        rowNode().performTouchInput { click(Offset(x.toPx(), height / 2f)) }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertEquals("both taps on the quarter or on the bar line after it", listOf(at, at), taps + barTaps)
        assertEquals("the second tap chose it", at, state.value.pianoSelected)
    }

    /**
     * The same two taps with the row's move for the first over before the second comes: the second tap lands on the bar line's
     * slot after the quarter (`onBarTapped` with the quarter's index), and that chooses it, a third lets it go.
     */
    @Test
    fun a_quarter_that_ends_a_bar_cut_at_the_right_edge_is_chosen_by_a_second_tap_on_the_bar_line_after_it() {
        val taps = tapTable()
        val (at, x) = barEndingQuarterCutAtTheEdge { show(it, width = 360, height = 602) }
        rowNode().performTouchInput { click(Offset(x.toPx(), height / 2f)) }
        compose.waitForIdle()
        assertEquals("the first tap is the quarter's", listOf(at), taps)
        assertTrue("the caret, on the bar line after it, on the card", bounds(caret()).isInside(row()))
        assertNull("nothing chosen yet", state.value.pianoSelected)
        rowNode().performTouchInput { click(Offset(x.toPx(), height / 2f)) }
        compose.waitForIdle()
        assertEquals("the second tap landed on the bar line after the quarter", listOf(at), barTaps)
        assertEquals("not on the quarter", listOf(at), taps)
        assertEquals("a bar line's tap chose the step before it", at, state.value.pianoSelected)
        rowNode().performTouchInput { click(Offset(x.toPx(), height / 2f)) }
        compose.waitForIdle()
        assertNull("a third lets it go", state.value.pianoSelected)
        assertEquals(listOf(at, at), barTaps)
    }

    @Test
    fun the_caret_stands_at_the_pianos_end() {
        show(pianoChosen())
        val at = bounds(caret())
        assertNear("CARET_END_X after the last step", bounds(step("G3")).right + StaffGeometry.CARET_END_X.dp, middleX(at), tolerance = 0.5f)
        assertTrue("inside the row: $at", at.isInside(row()))
        // From 1.5 line gaps over the upper staff's top line to 6 dp under the piano's pills (the user's height 1).
        val box = bounds(PIANO_WRITING_TAG)
        val lines = linesOf(state.value.score)
        val staves = blockTop() + PianoWritingGeometry.FLUTE_PILL
        assertNear("its top over the upper staff", box.top + (staves + lines.upper - 1.5f * lines.gap).dp, at.top, tolerance = 0.5f)
        assertNear(
            "its foot under the piano's pills",
            box.top + (blockTop() + PianoWritingGeometry.BLOCK + PianoWritingGeometry.COLUMN_AIR).dp, at.bottom, tolerance = 0.5f,
        )
    }

    @Test
    fun the_caret_stands_after_a_step_on_a_bar_line_between_two_and_before_the_first() {
        show(pianoChosen().copy(pianoCaret = 1))
        assertNear("after C3, on its boundary with the chord", bounds(step("C3")).right, middleX(bounds(caret())), tolerance = 0.5f)
        compose.runOnIdle { state.value = state.value.copy(pianoCaret = 3) }
        val bar = (bounds(step("Rest, 1 beat")).right + bounds(step("G3")).left) / 2
        assertNear("on the bar line between the rest and G3", bar, middleX(bounds(caret())), tolerance = 0.5f)
        compose.runOnIdle { state.value = state.value.copy(pianoCaret = 0) }
        assertNear("before the first step, at its start", bounds(step("C3")).left, middleX(bounds(caret())), tolerance = 0.5f)
    }

    @Test
    fun an_empty_piano_shows_the_caret_at_its_start() {
        // Where the yellow column's room began: the row's first room, CARET_END_X in, under the flute's names.
        show(pianoChosen(tune))
        val start = { row().left + (StaffGeometry.NOTES_START - StaffGeometry.NOTES_CLIP + StaffGeometry.CARET_END_X).dp }
        assertNear("at the row's start", start(), middleX(bounds(caret())), tolerance = 0.5f)
        // The flute empty too (writing opened on an empty slot, then 🎹).
        show(FluteUiState(writing = Part.PIANO))
        assertNear("at the row's start with nothing written", start(), middleX(bounds(caret())), tolerance = 0.5f)
    }

    @Test
    fun a_chosen_step_hides_the_caret() {
        show(pianoChosen().copy(pianoCaret = 2))
        caret().assertExists()
        compose.runOnIdle { state.value = state.value.copy(pianoSelected = 1) }
        caret().assertDoesNotExist()
    }

    /**
     * A whole note keyed in the middle near the right edge, as the flute's long note (`FluteWritingScreenTest`): while it is
     * held the row follows only its head, so its tail and the caret run past the edge; let go, the caret comes back on the card.
     */
    @Test
    fun a_key_written_in_the_middle_that_pushes_the_caret_off_the_card_brings_it_back() {
        val notes = whiteQuarters()
        show(pianoChosen(tune.copy(piano = PianoPart.of(notes))).copy(pianoCaret = 0), width = 360, height = 602)
        val row = row()
        // A bar's first step whose step before ends 40 to 110 dp before the row's edge: a whole note there fills the bar, its
        // head on the card, its tail and the caret after it past the edge.
        val at = (4 until whites.size step 4).first { i ->
            val before = quarter(whites[i - 1].second)
            steps(before).fetchSemanticsNodes().size == 1 &&
                bounds(step(before)).right.let { it <= row.right - 40.dp && it >= row.right - 110.dp }
        }
        compose.change { state.value = state.value.copy(pianoCaret = at) }
        val inserted = notes.take(at) + pn(49, at * q, 4 * q) + notes.drop(at).map { it.copy(start = it.start + PianoTime(4 * q)) }
        compose.change {
            state.value = state.value.copy(
                score = state.value.score.copy(piano = PianoPart.of(inserted)),
                pianoHeld = PianoHeld(49, PianoTime(at * q), key = 0),
                pianoCaret = at + 1,
            )
        }
        assertFalse("while held, the caret past the edge", bounds(caret()).isInside(row()))
        compose.change { state.value = state.value.copy(pianoHeld = null) }
        assertTrue("let go, the caret on the card", bounds(caret()).isInside(row()))
    }

    /**
     * A quarter cut at the row's right edge, tapped twice a child's quick 150 ms apart 3 dp inside the edge: the row moves on
     * at once, only until the caret after it is on the card, so the second tap still lands on that quarter and chooses it (the
     * flute's rule, `StaffGeometry.tapMove`; a row still scrolling took the second tap's down on a device).
     */
    @Test
    fun a_tap_on_a_step_cut_at_the_right_edge_brings_the_caret_into_view_and_a_quick_second_tap_there_chooses_it() {
        val taps = tapTable()
        val (at, x) = quarterCutAtTheEdge { show(it, width = 360, height = 602) }
        compose.mainClock.autoAdvance = false
        rowNode().performTouchInput { click(Offset(x.toPx(), height / 2f)) }
        // What the tap changed is let through before the clock moves: on the JVM (Compose 1.13 under Robolectric) the second
        // tap reached nothing without it; on the emulator the test passes either way (2026-12-21).
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(150)
        assertTrue("the caret after it on the card", bounds(caret()).isInside(row()))
        rowNode().performTouchInput { click(Offset(x.toPx(), height / 2f)) }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertEquals("both taps on the quarter", listOf(at, at), taps)
        assertEquals("the second tap chose it", at, state.value.pianoSelected)
    }

    /**
     * A key held on a chosen step and let go is a write, as the flute's (`WritingPlace`: its held step is set for a key on a
     * chosen step too): a quarter at the right edge chosen and made a half pushes the caret after it off the card, and let
     * go the row goes to the step before the caret (`writingMove`'s anchor), not on by a tap's sliver (`tapMove`).
     */
    @Test
    fun a_key_let_go_on_a_chosen_step_that_pushed_the_caret_off_the_card_brings_it_back_as_a_write_does() {
        val taps = tapTable()
        val (at, _) = quarterCutAtTheEdge { show(it, width = 360, height = 602) }
        // Tapped twice: the caret after it on the card, then the step chosen.
        compose.change { onStep(at) }
        compose.change { onStep(at) }
        assertEquals(listOf(at, at), taps)
        assertEquals(at, state.value.pianoSelected)
        // A key held on it a half long: everything after it a quarter later, the caret after it past the edge.
        val notes = state.value.score.piano.notes
        val start = state.value.score.piano.steps[at].start
        val replaced = notes.map { note ->
            when {
                note.start == start -> note.copy(length = PianoTime(2 * q))
                note.start > start -> note.copy(start = note.start + PianoTime(q))
                else -> note
            }
        }
        compose.change {
            state.value = state.value.copy(
                score = state.value.score.copy(piano = PianoPart.of(replaced)),
                pianoHeld = PianoHeld(replaced.first { it.start == start }.pitch.midi, start, key = 0, replaces = true),
            )
        }
        // Let go: the choice goes with it.
        compose.change { state.value = state.value.copy(pianoHeld = null, pianoSelected = null) }
        val row = row()
        val caret = middleX(bounds(caret()))
        assertTrue("the caret on the card: $caret in $row", caret in row.left..row.right)
        assertTrue("the step before it at the row's start, the caret in the left half: $caret", caret < (row.left + row.right) / 2)
    }

    @Test
    fun a_drag_leaves_the_caret_off_the_card() {
        show(pianoChosen(tune.copy(piano = PianoPart.of(whiteQuarters()))), width = 360, height = 602)
        assertTrue("writing opens with the caret at the end on the card", bounds(caret()).isInside(row()))
        rowNode().performTouchInput { swipeRight() }
        compose.waitForIdle()
        assertFalse("the caret off the card", bounds(caret()).isInside(row()))
    }

    /**
     * Writing opened with 🎹 shows the piano's caret, at the end (the spec's "Where the row opens", as the flute's writing since
     * 2026-12-12): the place the child dragged the first screen to is no longer carried in.
     */
    @Test
    fun writing_opened_with_the_piano_chosen_after_the_first_screen_was_dragged_shows_the_caret() {
        shown = ShownView(FluteView.FIRST)
        val long = score(List(40) { note(listOf(60, 62, 64, 65, 67, 69, 71)[it % 7], HoldLength.QUARTER) })
        show(FluteUiState(score = long.copy(piano = PianoPart.of(whiteQuarters()))), width = 360, height = 602)
        compose.onNodeWithTag(PIANO_STAFF_TAG, useUnmergedTree = true).performTouchInput {
            swipe(center, center - Offset(120.dp.toPx(), 0f), durationMillis = 600)
        }
        compose.waitForIdle()
        compose.change { shown.openWriting(Part.PIANO) }
        assertTrue("the caret at the piano's end on the card", bounds(caret()).isInside(row()))
        step(quarter("B5")).assertExists()
    }

    /**
     * A switch from 🪈 to 🎹 inside writing opens the piano's row at the time the child left the flute's writing staff at
     * (`from`, since 2026-12-10): the flute's quarters and the piano's stand at the same times, so the first of each in view is
     * the same quarter, give or take the one the row's start shows a sliver of.
     */
    @Test
    fun a_switch_from_the_flute_keeps_the_flutes_place_on_the_pianos_row() {
        val flute = listOf(60, 62, 64, 65, 67, 69, 71, 72, 74, 76, 77, 79, 81, 83, 84, 86, 88, 89, 91, 93, 95)
        val names = listOf("C4", "D4", "E4", "F4", "G4", "A4", "B4", "C5", "D5", "E5", "F5", "G5", "A5", "B5", "C6", "D6", "E6", "F6", "G6", "A6", "B6")
        // Writing opened with 🪈: the flute's writing staff opens at its end, and the child drags it back toward the middle.
        show(FluteUiState(score = score(flute.map { note(it, HoldLength.QUARTER) }).copy(piano = PianoPart.of(whiteQuarters()))), width = 360, height = 602)
        val tuneRow = compose.onNode(hasContentDescription("Your tune,", substring = true))
        tuneRow.performTouchInput { swipe(center, center + Offset(250.dp.toPx(), 0f), durationMillis = 600) }
        compose.waitForIdle()
        val left = bounds(tuneRow).left
        val fluteFirst = names.indices.filter { compose.onAllNodesWithContentDescription(quarter(names[it])).fetchSemanticsNodes().size == 1 }
            .first { bounds(compose.onNodeWithContentDescription(quarter(names[it]))).right > left }
        assertTrue("the flute's staff left mid-tune, far from the piano's end: $fluteFirst", fluteFirst in 1..15)
        compose.change { state.value = state.value.copy(writing = Part.PIANO) }
        val pianoLeft = row().left
        val pianoFirst = whites.indices.filter { steps(quarter(whites[it].second)).fetchSemanticsNodes().size == 1 }
            .first { bounds(step(quarter(whites[it].second))).right > pianoLeft + 1.dp }
        assertTrue("the piano's row at the flute's place: $pianoFirst against $fluteFirst", abs(pianoFirst - fluteFirst) <= 1)
    }

    @Test
    fun on_its_side_the_caret_stands_at_the_end_and_a_tap_at_the_right_edge_brings_it_into_view() {
        val taps = tapTable()
        state = mutableStateOf(pianoChosen(tune.copy(piano = PianoPart.of(whiteQuarters()))))
        val screen = content(Locale.ENGLISH)
        compose.setContent { SidewaysHost(width = 800, height = 360, content = screen) }
        assertTrue("the caret at the end on the card", bounds(caret()).isInside(row()))
        val (at, x) = quarterCutAtTheEdge { initial ->
            compose.change { state.value = initial }
        }
        rowNode().performTouchInput { click(Offset(x.toPx(), height / 2f)) }
        compose.waitForIdle()
        assertEquals("the quarter was tapped", listOf(at), taps)
        assertTrue("the caret after it on the card", bounds(caret()).isInside(row()))
    }

    /**
     * A turn of the phone keeps the piano's row where the child left it (the spec's "Where the row opens"): the same step at
     * the start of its content ([stepAtTheRowsStart]).
     */
    @Test
    fun a_turn_keeps_the_pianos_row_where_it_was() {
        showTurnable(pianoChosen(tune.copy(piano = PianoPart.of(whiteQuarters()))))
        rowNode().performTouchInput { swipe(center, center + Offset(150.dp.toPx(), 0f), durationMillis = 600) }
        compose.waitForIdle()
        val first = stepAtTheRowsStart()
        compose.change { sideways = !sideways }
        assertEquals("the same step at the row's start after the turn", first, stepAtTheRowsStart())
    }

    /** [initial] on the writing screen in a phone that can turn ([sideways]): 915 by 411 on its side, 411 by 915 upright. */
    private fun showTurnable(initial: FluteUiState) {
        state = mutableStateOf(initial)
        val screen = content(Locale.ENGLISH)
        compose.setContent {
            SidewaysHost(width = if (sideways) 915 else 411, height = if (sideways) 411 else 915, sideways = sideways, content = screen)
        }
    }

    /**
     * The piano step at the start of the row's content, [StaffGeometry.NOTES_START] − [StaffGeometry.NOTES_CLIP] in from its
     * left edge (or the first after a bar line's room there), by what a screen reader hears of it: the row's first item in view,
     * which a turn keeps with how far into it the row stands. Not whether a step at the edge is whole: on the emulator the
     * turnable host's two windows have two densities (its side's 915 dp fit into the phone's 411 at 1.31, upright 2.62), and the
     * row keeps how far into its first item it stands in px, as any `LazyRow` does, so a step a few px past the edge came whole
     * after the turn (B3 cut by 4 px of the 5 dp start's 7 px before, 2 px in of its 13 after). A phone's turn keeps its density.
     * Only placed steps: a phone's row composes the one ahead of a scroll before placing it.
     */
    private fun stepAtTheRowsStart(): String {
        val at = row().left + (StaffGeometry.NOTES_START - StaffGeometry.NOTES_CLIP).dp
        return whites.map { quarter(it.second) }
            .filter { name -> steps(name).fetchSemanticsNodes().singleOrNull()?.layoutInfo?.isPlaced == true }
            .filter { bounds(step(it)).right > at }
            .minBy { bounds(step(it)).left.value }
    }

    /**
     * A key held in the middle grows its step where it stands (the column stood on it, and the end's beat went missing, until
     * 2026-12-15): the caret right after it, the steps after it on, and the row's end room the writing staff's.
     */
    @Test
    fun a_key_held_in_the_middle_stands_its_step_before_the_caret_and_keeps_the_rows_end_room() {
        // C♯3 keyed after C3 and D3, a quarter so far: everything after it a quarter later. The flute is shorter than the piano.
        val short = score(listOf(note(67, HoldLength.QUARTER)))
        val notes = whiteQuarters()
        val grown = PianoPart.of(notes.take(2) + pn(49, 2 * q) + notes.drop(2).map { it.copy(start = it.start + PianoTime(q)) })
        show(pianoChosen(short.copy(piano = grown)).copy(pianoHeld = PianoHeld(49, PianoTime(2 * q), key = 0), pianoCaret = 3))
        val held = bounds(step("C♯3"))
        assertNear("the caret right after the held step", held.right, middleX(bounds(caret())), tolerance = 0.5f)
        assertNear("E3 right after it", held.right, bounds(step("E3")).left, tolerance = 0.5f)
        // The row's end: the writing staff's end room after the last step, the row's 4 dp and the caret's 14.
        compose.onNodeWithContentDescription("Your piano, 22 notes").performScrollToNode(hasContentDescription(quarter("B5")))
        rowNode().performTouchInput { swipeLeft() }
        compose.waitForIdle()
        assertNear(
            "the row's end room after the last step",
            (StaffGeometry.NOTES_END_PADDING + StaffGeometry.CARET_END_ROOM).dp, row().right - bounds(step("B5")).right, tolerance = 0.5f,
        )
    }

    /**
     * The chosen step, and a step a key holds in the middle, stand on the lit rectangle as the flute's (`FluteColors.litBand`,
     * the step's whole room wide, from over the upper staff to under the piano's pills, never over the flute's names): no yellow
     * ring round the pill or the heads. With nothing chosen and no key held nothing is lit, the end room either (where the
     * yellow column stood until 2026-12-15).
     */
    @Test
    fun the_chosen_step_stands_on_the_lit_rectangle_with_no_ring() {
        show(pianoChosen().copy(pianoSelected = 3, pianoCaret = 4))
        step("G3").assertIsSelected()
        needsDevice()
        val box = bounds(PIANO_WRITING_TAG)
        val lines = linesOf(state.value.score)
        val staves = box.top.value + blockTop() + PianoWritingGeometry.FLUTE_PILL
        val pillTop = box.top.value + blockTop() + PianoWritingGeometry.BLOCK - PianoWritingGeometry.PIANO_PILL
        fun at(x: Float, y: Float): Color {
            val image = compose.onNodeWithTag(PIANO_WRITING_TAG, useUnmergedTree = true).captureToImage().toPixelMap()
            val k = image.width / (box.right - box.left).value
            return image[((x - box.left.value) * k).toInt(), ((y - box.top.value) * k).toInt()]
        }
        val g3 = bounds(step("G3"))
        val middle = (g3.left.value + g3.right.value) / 2
        // Between the two staves, past the head, and over the pill where the ring stood.
        val between = staves + (lines.upper + 4 * lines.gap + lines.lower) / 2
        assertTrue("the chosen step lit between the staves", at(middle + 6f, between).isNear(LightFluteColors.litBand))
        // Its whole room wide, as the flute's band: lit half a dp inside the room's edges (G3's room is its one piece, after
        // the bar line before it, the piano's last step).
        assertTrue("lit at the room's left edge", at(g3.left.value + 0.5f, between).isNear(LightFluteColors.litBand))
        assertTrue("lit at the room's right edge", at(g3.right.value - 0.5f, between).isNear(LightFluteColors.litBand))
        assertTrue("no ring over its pill", at(middle, pillTop - 4f).isNear(LightFluteColors.litBand))
        // The head's ring: G3 half a space under the lower staff's top line, the ring 0.95 spaces round it.
        val head = g3.left.value + StaffGeometry.HEAD_X
        val ringTop = staves + lines.lower + 0.5f * lines.gap - 0.95f * lines.gap
        assertTrue("no ring round its head", !at(head, ringTop).isNear(Sun))
        // A key held in the middle: D4 after C3, the steps after it a quarter on; its step lit, the flute's names over it not.
        val grown = PianoPart.of(listOf(pn(48, 0), pn(62, q), pn(48, 2 * q, 2 * q), pn(52, 2 * q, 2 * q), pn(55, 2 * q, 2 * q), pn(55, 5 * q)))
        compose.change {
            state.value = state.value.copy(
                score = state.value.score.copy(piano = grown), pianoSelected = null, pianoCaret = 2,
                pianoHeld = PianoHeld(62, PianoTime(q), key = 1),
            )
        }
        val d4 = bounds(step("D4"))
        val held = (d4.left.value + d4.right.value) / 2
        assertTrue("the held step lit between the staves", at(held + 6f, between).isNear(LightFluteColors.litBand))
        assertTrue("no ring over the held step's pill", at(held, pillTop - 4f).isNear(LightFluteColors.litBand))
        assertTrue("nothing lit over the flute's names", !at(held, box.top.value + blockTop() - 3f).isNear(LightFluteColors.litBand))
        // The key let go, nothing chosen, the caret at the end: nothing lit, over D4 or in the end room past the caret.
        compose.change { state.value = state.value.copy(pianoHeld = null, pianoCaret = grown.steps.size) }
        val d4Now = bounds(step("D4"))
        assertTrue("D4 not lit", !at((d4Now.left.value + d4Now.right.value) / 2 + 6f, between).isNear(LightFluteColors.litBand))
        val end = bounds(step("G3")).right.value + StaffGeometry.CARET_END_X + 5f
        assertTrue("the end room not lit", !at(end, between).isNear(LightFluteColors.litBand))
    }

    // ---- The stage's taps and words (since 2026-12-15, spec `2026-12-15-piano-caret-design.md`, "Taps on the 🎹 stage" and
    // "Words and speech"): the flute's clef, strip, bar lines and words on the piano's steps ----

    /** What a screen reader hears [node] offers to do on a tap: the label of its click action. */
    private fun clickLabel(node: SemanticsNodeInteraction): String? = node.fetchSemanticsNode().config.getOrNull(SemanticsActions.OnClick)?.label

    private fun stage() = compose.onNodeWithTag(PIANO_WRITING_TAG, useUnmergedTree = true)

    /** A tap [x] dp from the stage's left edge and [y] dp from its top. */
    private fun tapStage(x: Dp, y: Dp) = stage().performTouchInput { click(Offset(x.toPx(), y.toPx())) }

    @Test
    fun a_step_says_write_after_it_and_change_it_when_the_caret_stands_after_it() {
        // C3, a chord, a rest, G3: with the caret after C3, only C3 says change it.
        show(pianoChosen().copy(pianoCaret = 1))
        assertEquals("Change this note", clickLabel(step("C3")))
        assertEquals("Write after this note", clickLabel(step("C3, E3, G3")))
        assertEquals("Write after this note", clickLabel(step("Rest, 1 beat")))
        assertEquals("Write after this note", clickLabel(step("G3")))
        // At the end, after G3.
        show(pianoChosen())
        assertEquals("Change this note", clickLabel(step("G3")))
        assertEquals("Write after this note", clickLabel(step("C3")))
        // A chosen step says change it, and selected. The caret is hidden while a step is chosen, so the step it stood after
        // says write after it, as the flute's does: a tap on it moves the caret there.
        show(pianoChosen().copy(pianoSelected = 1, pianoCaret = 1))
        assertEquals("Change this note", clickLabel(step("C3, E3, G3")))
        step("C3, E3, G3").assertIsSelected()
        assertEquals("Write after this note", clickLabel(step("C3")))
    }

    @Test
    fun a_tap_on_the_clef_puts_the_caret_before_the_first_step() {
        show(pianoChosen())
        val clef = compose.onNodeWithContentDescription("Write before the first note")
        assertEquals("Write before the first note", clickLabel(clef))
        // The clef itself and the time figures after it.
        clef.performTouchInput { click(Offset(width / 4f, height / 2f)) }
        clef.performTouchInput { click(Offset(StaffGeometry.SIGNATURE_X.dp.toPx(), height / 2f)) }
        assertEquals("both the clef's", 2, clefTaps)
        assertEquals("not the card's", 0, stageTaps)
        assertTrue("not a step's or a bar's", tapped.isEmpty() && barTaps.isEmpty())
        // None on the empty piano, where there is no first note (as on the empty staff).
        show(pianoChosen(tune))
        compose.onNodeWithContentDescription("Write before the first note").assertDoesNotExist()
    }

    /**
     * The few dp before the first step, at the row's start, are the clef's too, as the flute's (`TuneStaff`'s strip): a first
     * step no touch target widens (a half note, 58 dp) leaves it to the row.
     */
    @Test
    fun a_tap_just_before_a_first_step_wider_than_a_touch_target_is_the_clefs() {
        show(pianoChosen(tune.copy(piano = PianoPart.of(listOf(pn(48, 0, 2 * q), pn(55, 2 * q))))))
        val first = bounds(step("C3"))
        assertTrue("a step no touch target widens: $first", first.right - first.left >= 48.dp)
        assertTrue("room before the first step", first.left - row().left >= 3.dp)
        rowNode().performTouchInput { click(Offset(1.dp.toPx(), height / 2f)) }
        assertEquals("the clef's", 1, clefTaps)
        assertEquals("not the card's", 0, stageTaps)
        assertTrue("not the step's", tapped.isEmpty())
    }

    /**
     * The same before a first step narrower than 48 dp (a quarter, 29): its touch target reaches over that room, and a tap there
     * is still the clef's, as the flute's (`StaffStep`'s `onTapBefore`); a tap on the step itself is the step's.
     */
    @Test
    fun a_tap_just_before_a_short_first_step_is_the_clefs() {
        show(pianoChosen())
        val first = bounds(step("C3"))
        val width = first.right - first.left
        assertTrue("a step a touch target widens: $first", width < 48.dp)
        assertTrue("its touch target reaches over the room before it", first.left - row().left - 1.dp < (48.dp - width) / 2)
        rowNode().performTouchInput { click(Offset(1.dp.toPx(), height / 2f)) }
        assertEquals("the clef's", 1, clefTaps)
        assertTrue("not the step's", tapped.isEmpty())
        assertEquals("not the card's", 0, stageTaps)
        step("C3").performTouchInput { click(center) }
        assertEquals("on the step, the step's", listOf(0), tapped)
        assertEquals("on the step, not the clef's", 1, clefTaps)
    }

    @Test
    fun a_tap_on_a_bar_line_between_two_steps_is_the_bars_and_inside_a_step_the_steps() {
        // The bar line between the rest and G3 (the fourth quarter's end): the bar's, with the step before it.
        show(pianoChosen())
        val box = bounds(PIANO_WRITING_TAG)
        val rest = bounds(step("Rest, 1 beat"))
        val bar = (rest.right + bounds(step("G3")).left) / 2
        tapStage(bar - box.left, (rest.top + rest.bottom) / 2 - box.top)
        assertEquals("the bar's, with the step before it", listOf(2), barTaps)
        assertEquals("not the card's", 0, stageTaps)
        assertTrue("not a step's", tapped.isEmpty())
        // A bar line inside a step's pill (C3 held from the bar's middle): the step's, as ever.
        show(pianoChosen(tune.copy(piano = PianoPart.of(listOf(pn(55, 0, 2 * q), pn(48, 2 * q, 4 * q))))))
        val c3 = bounds(step("C3"))
        tapStage(c3.right - box.left + (StaffGeometry.BAR_SLOT / 2).dp, (c3.top + c3.bottom) / 2 - box.top)
        assertEquals("the step's", listOf(1), tapped)
        assertEquals("not the bar's", listOf(2), barTaps)
        assertEquals("not the card's", 0, stageTaps)
    }

    @Test
    fun a_tap_past_the_pianos_end_under_the_flutes_names_is_the_stages() {
        // The piano's five quarters under the flute's eight: its last step, G3, then the flute's three quarters alone.
        show(pianoChosen())
        val box = bounds(PIANO_WRITING_TAG)
        val g3 = bounds(step("G3"))
        val middle = (g3.top + g3.bottom) / 2 - box.top
        tapStage(g3.right - box.left + 40.dp, middle)
        assertEquals("the stage's", 1, stageTaps)
        assertTrue("never a step's, the bar's or the clef's", tapped.isEmpty() && barTaps.isEmpty() && clefTaps == 0)
    }

    /**
     * The bar line a full last bar ends the piano with is a bar line as the flute's last one is (since 2026-12-15): a tap on it is
     * the tap on the piano's last step. The flute's own bar lines past the piano have no piano step before them: the stage's.
     */
    @Test
    fun a_tap_on_the_bar_line_at_the_pianos_end_is_the_bars_with_the_last_step_and_one_past_it_the_stages() {
        // C3 a whole bar under the flute's eight quarters: its bar line, then the flute's second bar and its last bar line.
        val score = tune.copy(piano = PianoPart.of(listOf(pn(48, 0, 4 * q))))
        show(pianoChosen(score))
        val box = bounds(PIANO_WRITING_TAG)
        val c3 = bounds(step("C3"))
        val middle = (c3.top + c3.bottom) / 2 - box.top
        tapStage(c3.right - box.left + (StaffGeometry.BAR_SLOT / 2).dp, middle)
        assertEquals("the bar's, with the last step", listOf(0), barTaps)
        assertEquals("not the card's", 0, stageTaps)
        assertTrue("not a step's or the clef's", tapped.isEmpty() && clefTaps == 0)
        // The flute's last bar line, the row's last room: no piano step before it, so the stage's, never the bar's.
        val cells = PianoWritingGeometry.of(score).cells
        val past = cells.last()
        assertTrue("a bar line's room past the piano: $past", past.slot && past.step == null && cells[cells.size - 2].step == null)
        tapStage(c3.right - box.left + (past.x + past.width / 2 - (cells.first().x + cells.first().width)).dp, middle)
        assertEquals("the stage's", 1, stageTaps)
        assertEquals("the bar's only the first", listOf(0), barTaps)
        assertTrue("not a step's or the clef's", tapped.isEmpty() && clefTaps == 0)
    }

    @Test
    fun a_tap_on_a_flute_name_pill_over_the_stage_is_the_piano_steps_under_it() {
        show(pianoChosen())
        val box = bounds(PIANO_WRITING_TAG)
        val g3 = bounds(step("G3"))
        // The flute's names stand in the block's first 23 dp, over the staves: the piano's step runs the block's height.
        tapStage((g3.left + g3.right) / 2 - box.left, (blockTop() + PianoWritingGeometry.FLUTE_PILL / 2).dp)
        assertEquals("the step's", listOf(3), tapped)
        assertEquals("not the card's", 0, stageTaps)
    }

    @Test
    fun the_sponge_says_what_it_erases_with_the_piano_chosen() {
        // The caret before the end: the step before it, not "the last note".
        show(pianoChosen().copy(pianoCaret = 2))
        compose.onNodeWithContentDescription("Erase the note before where the next note goes").assertExists()
        compose.onNodeWithContentDescription("Erase the last note").assertDoesNotExist()
        // At the end, whatever the flute's own caret and choice say.
        show(pianoChosen().copy(caret = 1, selected = 0))
        compose.onNodeWithContentDescription("Erase the last note").assertExists()
        compose.onNodeWithContentDescription("Erase the chosen note").assertDoesNotExist()
        // A piano step chosen: that step.
        show(pianoChosen().copy(pianoSelected = 1, pianoCaret = 2))
        compose.onNodeWithContentDescription("Erase the chosen note").assertExists()
        compose.onNodeWithContentDescription("Erase the note before where the next note goes").assertDoesNotExist()
    }

    // ---- Names that do not fit (2026-12-17, four more languages: B on the stage, a pill widens for its names) ----

    /** What the stage's pills draw ([PianoPillsKey]). */
    private fun pills(): PianoPills = compose.onNodeWithTag(PIANO_WRITING_TAG, useUnmergedTree = true).fetchSemanticsNode().config[PianoPillsKey]

    /** Every piano step's names drawn whole in [what], none left out. */
    private fun assertAllDrawn(what: String, drawn: List<PillDrawn>) {
        val left = drawn.withIndex().filter { (_, pill) -> null in pill.names }.map { it.index }
        assertTrue("$what: names left out at $left of ${drawn.size}", left.isEmpty())
    }

    /** G♯4, C♯5 and a chord of G4 and D5, a quarter each, under three C♯5 quarters. */
    private val sharps = score(List(3) { note(73, HoldLength.QUARTER) })
        .copy(piano = PianoPart.of(listOf(pn(68, 0), pn(73, q), pn(67, 2 * q), pn(74, 2 * q))))

    @Test
    fun spanish_piano_names_are_all_drawn() {
        show(pianoChosen(sharps))
        val english = pills()
        assertEquals(listOf(listOf("G♯4"), listOf("C♯5"), listOf("D5", "G4")), english.piano.map { it.names })
        assertEquals(List(3) { listOf("C♯5") }, english.flute.map { it.names })
        show(pianoChosen(sharps), locale = Locale.forLanguageTag("es"))
        val spanish = pills()
        assertEquals(listOf(listOf("Sol♯3"), listOf("Do♯4"), listOf("Re4", "Sol3")), spanish.piano.map { it.names })
        assertEquals(List(3) { listOf("Do♯4") }, spanish.flute.map { it.names })
        // Sol♯'s step is wider than G♯'s, and the flute's pill over it as wide.
        assertTrue("Sol♯3's step (${spanish.piano[0].width}) wider than G♯4's (${english.piano[0].width})", spanish.piano[0].width > english.piano[0].width + 1f)
        assertEquals(spanish.piano.map { it.width }, spanish.flute.map { it.width })
        // Back in English, the rooms are English again.
        show(pianoChosen(sharps))
        assertEquals(english, pills())
    }

    /** The 88 keys, A0 to C8, a quarter each, under the flute's quarters, eighths and sixteenths. */
    private val keys = score(List(4) { note(72, HoldLength.QUARTER) } + List(8) { n(74, 2) } + List(8) { n(76, 1) })
        .copy(piano = PianoPart.of((21..108).mapIndexed { i, midi -> pn(midi, i * q) }))

    @Test
    fun every_one_of_the_88_keys_has_its_name_drawn_in_fixed_do_and_in_german() {
        // At the JVM's 420 dpi (2.625), where a room made for a name in dp is a pixel count that is not whole.
        show(pianoChosen(keys), locale = Locale.forLanguageTag("es"))
        for (language in listOf("es", "fr", "it", "de")) {
            show(pianoChosen(keys), locale = Locale.forLanguageTag(language))
            assertAllDrawn(language, pills().piano)
        }
    }

    /**
     * A room made for a name is the name's own width in dp, and the stage's fit check holds the name's pixels against it: on a
     * phone of any density the way to dp and back must not cost a widened pill its name (2026-12-19, when the room stopped
     * asking a pixel more than the staff's steps ask; `ROUNDING_HAIR`). Three rounds of the 88 keys, so the last pills stand
     * far along the row.
     */
    @Test
    fun a_widened_pill_keeps_its_name_at_every_density() {
        val far = score(List(4) { note(72, HoldLength.QUARTER) }).copy(piano = PianoPart.of(List(264) { i -> pn(21 + i % 88, i * q) }))
        var density by mutableStateOf(1f)
        state = mutableStateOf(pianoChosen(far))
        val screen = content(Locale.forLanguageTag("es"))
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density)) {
                Box(Modifier.requiredSize(412.dp, 653.dp)) { screen() }
            }
        }
        for (d in listOf(1f, 1.5f, 2f, 2.625f, 2.75f, 2.8125f, 3f, 3.5f, 4f)) for (tag in listOf("es", "de")) {
            compose.change {
                density = d
                language = Locale.forLanguageTag(tag)
            }
            assertAllDrawn("$tag at density $d", pills().piano)
        }
    }

    @Test
    fun english_and_croatian_keep_their_rooms_and_their_names() {
        // The flute's quarters a beat each, its eighths half, its sixteenths a quarter of one: as before B (2026-12-17).
        val flute = List(4) { 29f } + List(8) { 14.5f } + List(8) { 7.25f }
        show(pianoChosen(keys))
        for (language in listOf("en", "hr")) {
            show(pianoChosen(keys), locale = Locale.forLanguageTag(language))
            val drawn = pills()
            assertAllDrawn(language, drawn.piano)
            drawn.piano.forEachIndexed { i, pill -> assertEquals("$language: key ${21 + i}'s step", 29f, pill.width, 0.01f) }
            assertEquals(language, flute, drawn.flute.map { it.width })
        }
    }
}
