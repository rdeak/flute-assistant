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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.bertlab.fluteassistant.domain.edit.HoldLength
import hr.bertlab.fluteassistant.domain.edit.Part
import hr.bertlab.fluteassistant.domain.edit.PianoHeld
import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import hr.bertlab.fluteassistant.domain.score.Hand
import hr.bertlab.fluteassistant.domain.score.PianoNote
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.note
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.ui.common.LocaleProvider
import hr.bertlab.fluteassistant.ui.common.StagePadding
import hr.bertlab.fluteassistant.ui.common.SidewaysHost
import hr.bertlab.fluteassistant.ui.common.bounds
import hr.bertlab.fluteassistant.ui.common.isNear
import hr.bertlab.fluteassistant.ui.common.needsDevice
import hr.bertlab.fluteassistant.ui.common.noteColor
import hr.bertlab.fluteassistant.ui.metronome.MetronomeUiState
import hr.bertlab.fluteassistant.ui.theme.Sun
import java.util.Locale
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The stage while 🎹 is chosen (spec `2026-12-08-flute-piano-design.md`, "The stage while 🎹 is chosen"): the flute's names
 * as small pills, the piano's two lines, a pill a step under them, the yellow column where the next note goes, in the same
 * box, so no key moves. The knob and the book stay.
 */
@RunWith(AndroidJUnit4::class)
class PianoWritingTest {

    @get:Rule
    val compose = createComposeRule()

    private lateinit var state: MutableState<FluteUiState>
    private val tapped = mutableListOf<Int>()
    private var stageTaps = 0

    private val tune = score(listOf(67, 69, 71, 72, 71, 69, 67, 65).map { note(it, HoldLength.QUARTER) })

    private fun pn(midi: Int, start: Int, length: Int = PianoTime.PER_QUARTER) =
        PianoNote(Pitch.of(midi), PianoTime(start), PianoTime(length), if (midi >= 60) Hand.UPPER else Hand.LOWER)

    /** C3, then a chord of C3 E3 G3 a half long, a quarter's silence, then G3. */
    private val piano = PianoPart.of(listOf(pn(48, 0), pn(48, 48, 96), pn(52, 48, 96), pn(55, 48, 96), pn(55, 192)))

    private fun pianoChosen(score: Score = tune.copy(piano = piano)) = FluteUiState(score = score, writing = Part.PIANO)

    private fun content(locale: Locale): @Composable () -> Unit = {
        LocaleProvider(locale) {
            FluteContent(
                state = state.value.onWritingScreen().ticked(),
                metronome = MetronomeUiState(config = MetronomeConfig(bpm = 100, timeSignature = state.value.score.time)),
                actions = FluteActions(onPianoStepTapped = { tapped += it }, onStageTapped = { stageTaps++ }),
            )
        }
    }

    private fun show(initial: FluteUiState, width: Int = 412, height: Int = 653, fontScale: Float = 1f, locale: Locale = Locale.ENGLISH) {
        state = mutableStateOf(initial)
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

    /** Whether the stage is shown on its side, where the toggle stands in the box (upright it stands over it). */
    private var sideways = false

    /** Where the block stands in the stage's box: its top, from the box's top. */
    private fun blockTop(): Float {
        val box = bounds(PIANO_WRITING_TAG)
        return PianoWritingGeometry.blockTop((box.bottom - box.top).value, toggle = sideways)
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
    fun on_its_side_the_knob_and_the_book_stay_and_the_book_stands_beside_the_pianos_pills() {
        // Upright the writing screen draws neither since 2026-12-10 (assertFits); on its side they stay, as before.
        showSideways(640, 360)
        compose.onNode(hasContentDescription("Speed:", substring = true)).assertExists()
        val book = bounds(compose.onNode(hasContentDescription("Tune:", substring = true)))
        val box = bounds(PIANO_WRITING_TAG)
        val pills = box.top.value + blockTop() + PianoWritingGeometry.BLOCK - PianoWritingGeometry.PIANO_PILL / 2
        assertEquals("the book's middle on the piano's names' middle", pills, ((book.top + book.bottom) / 2).value, 0.5f)
        assertTrue("the book left of the notes' row", book.right.value <= box.left.value + StaffGeometry.NOTES_CLIP + 0.5f)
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
        // Past the name, in its first beat's room: the upper half G's colour, the lower C's.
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
        assertTrue("no bar line through the name: $red of ${down.count()} pixels down it are C's colour", red >= 3)
        for (y in listOf(top + 5f, top + PianoWritingGeometry.PIANO_PILL - 5f)) {
            val at = image[bar, (y * px).toInt()]
            assertTrue("no stub of the bar line over or under the name at $y dp: $at", at.isNear(noteColor(Pitch.of(48))))
        }
    }

    @Test
    fun a_tap_on_the_bar_line_inside_a_steps_pill_chooses_that_step() {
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
    fun the_chosen_and_the_held_step_are_ringed_and_the_column_stands_where_the_next_note_goes() {
        show(pianoChosen())
        // The column follows the last step: the piano's end, a beat wide, from 6 dp over the flute's names to 6 under the piano's.
        val column = bounds(PIANO_COLUMN_TAG)
        val last = bounds(step("G3"))
        assertEquals(last.right.value, column.left.value, 0.5f)
        assertEquals(StaffGeometry.BEAT_WIDTH, (column.right - column.left).value, 0.5f)
        val box = bounds(PIANO_WRITING_TAG)
        assertEquals(box.top.value + blockTop() - PianoWritingGeometry.COLUMN_AIR, column.top.value, 0.5f)
        assertEquals(
            box.top.value + blockTop() + PianoWritingGeometry.BLOCK + PianoWritingGeometry.COLUMN_AIR,
            column.bottom.value,
            0.5f,
        )
        step("G3").assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Selected))
        compose.runOnIdle { state.value = state.value.copy(pianoSelected = 3) }
        step("G3").assertIsSelected()
        needsDevice()
        val px = { image: androidx.compose.ui.graphics.PixelMap -> image.width / (box.right - box.left).value }
        fun at(x: Float, y: Float): Color {
            val image = compose.onNodeWithTag(PIANO_WRITING_TAG, useUnmergedTree = true).captureToImage().toPixelMap()
            val k = px(image)
            return image[((x - box.left.value) * k).toInt(), ((y - box.top.value) * k).toInt()]
        }
        val pillTop = box.top.value + blockTop() + PianoWritingGeometry.BLOCK - PianoWritingGeometry.PIANO_PILL
        val middle = (last.left.value + last.right.value) / 2
        assertTrue("the chosen step ringed", at(middle, pillTop - 4f).isNear(Sun))
        val columnAir = box.top.value + blockTop() - PianoWritingGeometry.COLUMN_AIR / 2
        val columnMiddle = (column.left.value + column.right.value) / 2
        assertTrue("no column while a step is chosen", at(columnMiddle, columnAir).isNear(Color.White))
        // A held note growing at the end: ringed, the column its room.
        compose.runOnIdle { state.value = state.value.copy(pianoSelected = null, pianoHeld = PianoHeld(55, PianoTime(192), key = 4)) }
        assertTrue("the held step ringed", at(middle, pillTop - 4f).isNear(Sun))
        val band = Sun.copy(alpha = 0.35f).compositeOver(Color.White) // the day's held band
        assertTrue("the column over the held step", at(middle, columnAir).isNear(band))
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

    /** Every piece of the stage inside its box and the box inside its card, the column under the toggle. */
    private fun assertFits(case: String, sideways: Boolean = false) {
        val stage = bounds(FLUTE_STAGE_TAG)
        val box = bounds(PIANO_WRITING_TAG)
        assertTrue("$case: the stage's box inside the card", box.top >= stage.top && box.bottom <= stage.bottom)
        // The steps in view (the row stands at the column, the step before it first): each inside the box.
        step("G3").assertExists()
        for (name in listOf("C3", "C3, E3, G3", "G3")) {
            for (i in steps(name).fetchSemanticsNodes().indices) {
                val cell = bounds(steps(name)[i])
                assertTrue("$case: $name inside the box", cell.top >= box.top && cell.bottom <= box.bottom + 0.5.dp)
            }
        }
        if (sideways) {
            val book = bounds(compose.onNode(hasContentDescription("Tune:", substring = true)))
            assertTrue("$case: the book inside the card", book.top >= stage.top && book.bottom <= stage.bottom)
        } else {
            // Upright the writing screen has no book and no knob (since 2026-12-10): the stage is the box alone.
            compose.onNode(hasContentDescription("Tune:", substring = true)).assertDoesNotExist()
            compose.onNode(hasContentDescription("Speed:", substring = true)).assertDoesNotExist()
        }
        val column = bounds(PIANO_COLUMN_TAG)
        assertEquals(box.top.value + blockTop() - PianoWritingGeometry.COLUMN_AIR, column.top.value, 0.5f)
        if (sideways) {
            assertTrue("$case: the column under the toggle's shadow", column.top.value >= box.top.value + StaffGeometry.TOGGLE_SHADOW_END - 0.5f)
        } else {
            // Upright the toggle stands over the box (since 2026-12-10): the block is centred in all of it.
            assertTrue("$case: the column inside the box", column.top >= box.top - 0.5.dp)
            assertEquals("$case: the block centred in the box", blockTop(), (box.bottom - box.top).value - blockTop() - PianoWritingGeometry.BLOCK, 0.5f)
        }
        assertTrue("$case: the toggle over the column", bounds(PART_TOGGLE_TAG).top < column.top)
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
        sideways = true
        state = mutableStateOf(pianoChosen())
        val screen = content(Locale.ENGLISH)
        compose.setContent { SidewaysHost(width = width, height = height, content = screen) }
        val box = bounds(PIANO_WRITING_TAG)
        val stage = bounds(FLUTE_STAGE_TAG)
        // The card's whole inside: its padding all round.
        assertEquals("$width: the box's top", (stage.top + StagePadding).value, box.top.value, 0.5f)
        assertEquals("$width: the box's bottom", (stage.bottom - StagePadding).value, box.bottom.value, 0.5f)
        assertFits("$width by $height on its side", sideways = true)
        compose.onNode(hasContentDescription("Speed:", substring = true)).assertExists()
    }

    @Test
    fun on_its_side_the_stage_is_the_same_under_the_toggle_at_915_by_411() = showSideways(915, 411)

    @Test
    fun on_its_side_the_stage_is_the_same_under_the_toggle_at_640_by_360() = showSideways(640, 360)

    /** That the column stands whole in the row's view. */
    private fun assertColumnInView(case: String) {
        val row = bounds(PIANO_ROW_TAG)
        val column = bounds(PIANO_COLUMN_TAG)
        assertTrue("$case: the column's left ${column.left} in the row from ${row.left}", column.left >= row.left - 0.5.dp)
        assertTrue("$case: the column's right ${column.right} in the row to ${row.right}", column.right <= row.right + 0.5.dp)
    }

    @Test
    fun after_a_step_of_three_bars_the_column_is_in_view_at_360() {
        // The flute's staff keeps its line's last mark at the row's start, never a whole long note: so does the piano's.
        show(pianoChosen(tune.copy(piano = PianoPart.of(listOf(pn(48, 0, 3 * 4 * PianoTime.PER_QUARTER))))), width = 360, height = 602)
        assertColumnInView("360")
    }

    @Test
    fun a_note_growing_under_a_key_stays_in_view_on_the_narrowest_row_on_its_side() {
        // A bar's C3, then a G3 a key holds, a half by now: on the 640 by 360 phone on its side the row is narrow, and the
        // note's growing end must stay in view, as the flute's held head does (`StaffGeometry.followScroll`).
        val score = tune.copy(piano = PianoPart.of(listOf(pn(48, 0, 4 * PianoTime.PER_QUARTER), pn(55, 4 * PianoTime.PER_QUARTER, 2 * PianoTime.PER_QUARTER))))
        val held = PianoHeld(55, PianoTime(4 * PianoTime.PER_QUARTER), key = 4)
        state = mutableStateOf(pianoChosen(score).copy(pianoHeld = held))
        val screen = content(Locale.ENGLISH)
        compose.setContent { SidewaysHost(width = 640, height = 360, content = screen) }
        val row = bounds(PIANO_ROW_TAG)
        val note = bounds(step("G3"))
        val end = note.left + PianoWritingGeometry.of(score, held).next.width.dp
        assertTrue("the held note's start ${note.left} in the row from ${row.left}", note.left >= row.left - 0.5.dp)
        assertTrue("the held note's end $end in the row to ${row.right}", end <= row.right + 0.5.dp)
    }

    @Test
    fun a_chosen_step_erased_after_scrolling_back_leaves_the_row_where_it_is_until_a_key_writes_at_the_end() {
        // D3 first, then C3 and G3 by turns over eight bars, the third quarter silent: erasing the second makes one silence
        // of two quarters (a step fewer), and the end moves nothing.
        val notes = List(32) { q -> q }.filter { it != 2 }.map { q -> pn(if (q == 0) 50 else if (q % 2 == 1) 48 else 55, q * PianoTime.PER_QUARTER) }
        val erased = notes.filter { it.start.ticks != PianoTime.PER_QUARTER }
        show(pianoChosen(tune.copy(piano = PianoPart.of(notes))))
        compose.onNodeWithTag(PIANO_ROW_TAG, useUnmergedTree = true).performScrollToIndex(0)
        compose.waitForIdle()
        val before = bounds(step("D3"))
        state.value = state.value.copy(pianoSelected = 1)
        compose.waitForIdle()
        state.value = state.value.copy(score = state.value.score.copy(piano = PianoPart.of(erased)), pianoSelected = null)
        compose.waitForIdle()
        assertEquals("the row stays where the child has it", before.left.value, bounds(step("D3")).left.value, 0.5f)
        // The next key writes at the end, an E3 under the finger: the row goes to it.
        val end = 32 * PianoTime.PER_QUARTER
        state.value = state.value.copy(
            score = state.value.score.copy(piano = PianoPart.of(erased + pn(52, end))),
            pianoHeld = PianoHeld(52, PianoTime(end), key = 2),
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
        // The row stands at its end, the column in view: the last step, B2 (4,799 % 9 = 2), is a beat wide just before it
        // and the 300th bar's line, and a tap on it is its own.
        val column = bounds(PIANO_COLUMN_TAG)
        val lastB2 = steps("B2").fetchSemanticsNodes().indices.map { steps("B2")[it] }.maxBy { bounds(it).left }
        val last = bounds(lastB2)
        assertEquals(StaffGeometry.BEAT_WIDTH, (last.right - last.left).value, 0.5f)
        assertEquals(last.right.value + StaffGeometry.BAR_SLOT, column.left.value, 0.5f)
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
}
