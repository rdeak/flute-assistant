// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.bertlab.fluteassistant.domain.edit.HoldLength
import hr.bertlab.fluteassistant.domain.edit.Part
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
import hr.bertlab.fluteassistant.ui.common.SidewaysHost
import hr.bertlab.fluteassistant.ui.metronome.MetronomeUiState
import java.util.Locale
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The keys while 🎹 is chosen (spec `2026-12-08-flute-piano-design.md`, "The keys while 🎹 is chosen"): the piano's four octave
 * pills, the letters named for the notes they write, and ♯♭, 💤 and 🧽 where they stand for the flute, with no ⌒ and no 😮‍💨.
 */
@RunWith(AndroidJUnit4::class)
class PianoKeysTest {

    @get:Rule
    val compose = createComposeRule()

    private lateinit var state: MutableState<FluteUiState>
    private var erases = 0

    private val tune = score(listOf(67, 69, 71, 72).map { note(it, HoldLength.QUARTER) })

    private fun content(locale: Locale): @Composable () -> Unit = {
        LocaleProvider(locale) {
            FluteContent(
                state = state.value.onWritingScreen().ticked(),
                metronome = MetronomeUiState(config = MetronomeConfig(bpm = 100, timeSignature = state.value.score.time)),
                actions = FluteActions(
                    // As the view model: the sponge on a chosen step makes it silent and lets the choice go; a hold begun
                    // under the other part erases nothing.
                    onEraseLast = { part ->
                        if (part != state.value.writing) return@FluteActions true
                        erases++
                        state.value = state.value.copy(pianoSelected = null)
                        true
                    },
                ),
            )
        }
    }

    private fun show(initial: FluteUiState, locale: Locale = Locale.ENGLISH) {
        state = mutableStateOf(initial)
        val screen = content(locale)
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(DpSize(412.dp, 900.dp))) {
                Box(Modifier.wrapContentHeight(Alignment.Top).height(653.dp)) { screen() }
            }
        }
    }

    private fun pianoChosen(score: Score = tune, pianoOctave: Int = 3) = FluteUiState(score = score, writing = Part.PIANO, pianoOctave = pianoOctave)

    private fun bounds(name: String): DpRect = compose.onNodeWithContentDescription(name).getBoundsInRoot()

    private fun assertSame(what: String, expected: DpRect, actual: DpRect) = assertTrue(
        "$what: $expected, was $actual",
        abs((expected.left - actual.left).value) <= 0.5f && abs((expected.top - actual.top).value) <= 0.5f &&
            abs((expected.right - actual.right).value) <= 0.5f && abs((expected.bottom - actual.bottom).value) <= 0.5f,
    )

    private val flutePills = listOf("Octave 4", "Octave 5", "Octave 6", "Octave 7")
    private val pianoPills = listOf("Octave 2", "Octave 3", "Octave 4", "Octave 5")
    private val fluteLetters = listOf("C4", "D4", "E4", "F4", "G4", "A4", "B4")
    private val pianoLetters = listOf("C3", "D3", "E3", "F3", "G3", "A3", "B3")
    private val tools = listOf("Sharp or flat for the next note", "Rest", "Erase the last note")

    @Test
    fun with_the_piano_chosen_the_pills_read_C2_B2_to_C5_B5() {
        show(pianoChosen())
        for (range in listOf("C2–B2", "C3–B3", "C4–B4", "C5–B5")) compose.onNodeWithText(range, useUnmergedTree = true).assertExists()
        compose.onNodeWithText("C7", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithContentDescription("Octave 3").assertIsSelected()
    }

    @Test
    fun in_croatian_the_piano_pills_read_C_H_c_h_c1_h1_c2_h2() {
        show(pianoChosen(), Locale.forLanguageTag("hr"))
        for (range in listOf("C–H", "c–h", "c1–h1", "c2–h2")) compose.onNodeWithText(range, useUnmergedTree = true).assertExists()
    }

    @Test
    fun a_screen_reader_hears_octave_2_to_5() {
        show(pianoChosen())
        for (name in pianoPills) compose.onNodeWithContentDescription(name).assertExists()
        compose.onNodeWithContentDescription("Octave 3").assertIsSelected()
    }

    @Test
    fun in_croatian_a_screen_reader_hears_velika_oktava_mala_oktava_oktava_1_oktava_2() {
        show(pianoChosen(), Locale.forLanguageTag("hr"))
        for (name in listOf("Velika oktava", "Mala oktava", "Oktava 1", "Oktava 2")) compose.onNodeWithContentDescription(name).assertExists()
        compose.onNodeWithContentDescription("Mala oktava").assertIsSelected()
    }

    @Test
    fun the_letters_name_the_notes_they_write_and_with_the_sign_d_and_a_are_off() {
        show(pianoChosen())
        for (name in pianoLetters) compose.onNodeWithContentDescription(name).assertIsEnabled()
        compose.onNodeWithText("G3", useUnmergedTree = true).assertExists()
        state.value = state.value.copy(pianoOctave = 5)
        for (name in listOf("C5", "D5", "E5", "F5", "G5", "A5", "B5")) compose.onNodeWithContentDescription(name).assertIsEnabled()
        state.value = state.value.copy(pianoOctave = 2, signWaiting = true)
        for (name in listOf("C♯2", "E♭2", "F♯2", "G♯2", "B♭2")) compose.onNodeWithContentDescription(name).assertIsEnabled()
        compose.onNodeWithContentDescription("D2").assertIsNotEnabled()
        compose.onNodeWithContentDescription("A2").assertIsNotEnabled()
    }

    @Test
    fun under_the_piano_sharp_flat_rest_and_sponge_keep_their_places_and_the_flutes_tools_leave_spaces() {
        // Since stage 4 of the redesign (2026-12-11) the tools stand in three groups, not in the letters' columns 1, 4 and 7:
        // ♯♭ starts the first group, 💤 the second, 🧽 is the third; ⌒, the sticker key and 😮‍💨 leave their places empty.
        show(pianoChosen())
        val letters = pianoLetters.map(::bounds)
        val (sign, rest, erase) = tools.map(::bounds)
        val tool = sign.right - sign.left
        assertTrue("♯♭ under C", abs((sign.left - letters[0].left).value) <= 0.5f)
        assertTrue("🧽 under B", abs((erase.right - letters[6].right).value) <= 0.5f)
        // The first group is three tools wide with two key gaps, the second two with one: 💤 after the first's two spaces.
        val firstGroupGap = rest.left - (sign.left + tool * 3 + 6.dp * 2)
        val secondGroupGap = erase.left - (rest.left + tool * 2 + 6.dp)
        assertTrue("the groups at least 16 apart: $firstGroupGap, $secondGroupGap", firstGroupGap >= 15.5.dp && secondGroupGap >= 15.5.dp)
        // The row's spare pixels are shared by whole pixels, and a key gap is 6 dp rounded to pixels: within a dp.
        assertTrue("the two group gaps alike: $firstGroupGap, $secondGroupGap", abs((firstGroupGap - secondGroupGap).value) <= 1f)
        compose.onNodeWithContentDescription("Join to the next note").assertDoesNotExist()
        compose.onNodeWithContentDescription("Breathe").assertDoesNotExist()
        compose.onNodeWithContentDescription("Marks, loud and soft").assertDoesNotExist()
    }

    @Test
    fun on_a_tune_with_only_a_piano_the_sponge_is_live_with_the_piano_chosen_and_off_with_the_flute_chosen() {
        val onlyPiano = Score(piano = PianoPart.of(listOf(PianoNote(Pitch.of(48), PianoTime.ZERO, PianoTime(48), Hand.LOWER))))
        show(pianoChosen(onlyPiano))
        compose.onNodeWithContentDescription("Erase the last note").assertIsEnabled()
        state.value = state.value.copy(writing = Part.FLUTE)
        compose.onNodeWithContentDescription("Erase the last note").assertIsNotEnabled()
        state.value = FluteUiState(score = tune, writing = Part.PIANO) // a flute and no piano: nothing for the piano's sponge
        compose.onNodeWithContentDescription("Erase the last note").assertIsNotEnabled()
    }

    @Test
    fun the_sponge_held_on_a_chosen_piano_step_makes_it_silent_once_and_does_not_repeat_into_the_end() {
        val piano = PianoPart.of(List(6) { PianoNote(Pitch.of(48 + it), PianoTime(it * 48), PianoTime(48), Hand.LOWER) })
        show(pianoChosen(tune.copy(piano = piano)).copy(pianoSelected = 2))
        compose.onNodeWithContentDescription("Erase the chosen note").assertExists()
        val sponge = compose.onNode(hasContentDescription("Erase the", substring = true))
        compose.mainClock.autoAdvance = false
        sponge.performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(1_500)
        sponge.performTouchInput { up() }
        assertEquals(1, erases)
    }

    /** Every key's bounds with 🪈 chosen and then with 🎹, each in its place: pills, letters and the three shared tools. */
    private fun assertNoKeyMoves() {
        val flute = (flutePills + fluteLetters + tools).map(::bounds)
        compose.runOnIdle { state.value = state.value.copy(writing = Part.PIANO) }
        val piano = (pianoPills + pianoLetters + tools).map(::bounds)
        for ((i, pair) in flute.zip(piano).withIndex()) assertSame("key $i", pair.first, pair.second)
    }

    @Test
    fun no_key_moves_when_the_toggle_changes() {
        show(FluteUiState(score = tune))
        assertNoKeyMoves()
    }

    @Test
    fun on_its_side_no_key_moves_when_the_toggle_changes() {
        state = mutableStateOf(FluteUiState(score = tune))
        val screen = content(Locale.ENGLISH)
        compose.setContent { SidewaysHost(width = 640, height = 360, content = screen) }
        assertNoKeyMoves()
    }

    @Test
    fun with_the_flute_chosen_the_keys_are_todays() {
        show(FluteUiState(score = tune))
        for (name in flutePills + fluteLetters) compose.onNodeWithContentDescription(name).assertExists()
        for (name in listOf("Sharp or flat for the next note", "Join to the next note", "Rest", "Breathe", "Erase the last note")) {
            compose.onNodeWithContentDescription(name).assertExists()
        }
        compose.onNodeWithContentDescription("Octave 4").assertIsSelected()
    }

    @Test
    fun a_sponge_held_while_the_toggle_changes_the_part_erases_no_more() {
        // A child holds 🧽 to wipe the piano and taps 🪈 with another finger: the sponge must not go on into the flute's
        // line, nor the other way round. Its repeat is the gesture's, and the gesture ends with the part.
        val piano = PianoPart.of(List(8) { PianoNote(Pitch.of(48 + it), PianoTime(it * PianoTime.PER_QUARTER), PianoTime(PianoTime.PER_QUARTER), Hand.LOWER) })
        show(pianoChosen(tune.copy(piano = piano)))
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription("Erase the last note").performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(400L + 2 * 120L + 60L)
        val held = erases
        assertTrue("the held sponge repeats ($held)", held >= 3)
        state.value = state.value.copy(writing = Part.FLUTE)
        compose.mainClock.advanceTimeBy(5 * 120L)
        assertEquals("nothing erased after the toggle", held, erases)
        compose.onNodeWithContentDescription("Erase the last note").performTouchInput { up() }
        compose.mainClock.autoAdvance = true
    }
}
