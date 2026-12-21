// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.bertlab.fluteassistant.domain.edit.HoldLength
import hr.bertlab.fluteassistant.domain.edit.Part
import hr.bertlab.fluteassistant.domain.flute.Listening
import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import hr.bertlab.fluteassistant.domain.score.note
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.ui.APP_LOCALES
import hr.bertlab.fluteassistant.ui.common.LocaleProvider
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import hr.bertlab.fluteassistant.ui.common.StageCorner
import hr.bertlab.fluteassistant.ui.common.UprightHost
import hr.bertlab.fluteassistant.ui.common.change
import hr.bertlab.fluteassistant.ui.common.needsDevice
import hr.bertlab.fluteassistant.ui.metronome.MetronomeUiState
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The instrument tabs on the writing screen's card (since stage 5 of the redesign, 2026-12-11; the user: "display instruments
 * as tabs"): 🪈 and 🎹, each the tune's tab's shape, on the card's top edge at its start, the chosen one joined to the card.
 * They took the 🪈 | 🎹 toggle's place and its words.
 */
@RunWith(AndroidJUnit4::class)
class InstrumentTabsTest {

    @get:Rule
    val compose = createComposeRule()

    private val chosen = mutableListOf<Part>()

    private val tune = score(listOf(67, 69, 71, 72).map { note(it, HoldLength.QUARTER) })

    private val a55 = DpSize(412.dp, 651.dp)
    private val least = DpSize(360.dp, 618.dp)

    /** The state, the tab's size, the language and the text's scale. */
    private data class Frame(val state: FluteUiState, val size: DpSize, val locale: Locale, val fontScale: Float)

    private var frame: MutableState<Frame>? = null

    /** Shows [state] on the writing screen; a second call in a test changes what the one content shows. */
    private fun show(state: FluteUiState = FluteUiState(score = tune), size: DpSize = a55, locale: Locale = Locale.ENGLISH, fontScale: Float = 1f) {
        val next = Frame(state, size, locale, fontScale)
        frame?.let {
            compose.change { it.value = next }
            return
        }
        val shown = mutableStateOf(next).also { frame = it }
        compose.setContent {
            val now = shown.value
            UprightHost(now.size, now.fontScale) {
                LocaleProvider(now.locale) {
                    Box(Modifier.fillMaxSize().testTag(TAB)) {
                        FluteContent(
                            state = now.state.onWritingScreen().ticked(),
                            metronome = MetronomeUiState(config = MetronomeConfig(bpm = 100, timeSignature = now.state.score.time)),
                            actions = FluteActions(onPart = { chosen += it }),
                        )
                    }
                }
            }
        }
    }

    private fun bounds(name: String) = compose.onNodeWithContentDescription(name).getUnclippedBoundsInRoot()

    private fun stage() = compose.onNodeWithTag(FLUTE_STAGE_TAG).getUnclippedBoundsInRoot()

    private fun assertNear(what: String, expected: Dp, actual: Dp) =
        assertTrue("$what: expected $expected, was $actual", abs((expected - actual).value) <= 0.5f)

    @Test
    fun the_tabs_stand_on_the_cards_top_at_its_start_the_flute_chosen() {
        for (size in listOf(a55, least)) {
            show(size = size)
            val stage = stage()
            val flute = bounds("Write the flute")
            val piano = bounds("Write the piano")
            // The tune's tab's size, the foot over the card's outline, clear of its round corner.
            for ((name, tab) in listOf("flute" to flute, "piano" to piano)) {
                assertNear("$size: the $name tab's width", TuneTabWidth, tab.right - tab.left)
                assertNear("$size: the $name tab's height", TuneTabHeight + OutlineWidth, tab.bottom - tab.top)
                assertNear("$size: the $name tab's foot on the card's top", stage.top + OutlineWidth, tab.bottom)
            }
            assertNear("$size: the flute's tab in from the card's start", stage.left + StageCorner, flute.left)
            assertNear("$size: 4 dp between the tabs", flute.right + 4.dp, piano.left)
            assertTrue("$size: the tabs left of OK", piano.right <= bounds("Done writing").left)
            compose.onNodeWithContentDescription("Write the flute").assertIsSelected()
            compose.onNodeWithContentDescription("Write the piano").assertIsNotSelected()
        }
    }

    @Test
    fun the_chosen_tab_is_one_shape_with_the_card_and_the_other_stands_behind_its_outline() {
        needsDevice()
        for (part in Part.entries) {
            show(FluteUiState(score = tune, writing = part))
            val screen = compose.onRoot().captureToImage().toPixelMap()
            val density = compose.onNodeWithTag(FLUTE_STAGE_TAG).fetchSemanticsNode().layoutInfo.density
            val px = { dp: Dp -> with(density) { dp.toPx() }.roundToInt() }
            val stage = stage()
            // Both away from the tabs, at the card's right.
            val inside = screen[px(stage.right - 60.dp), px(stage.top + 8.dp)]
            val outline = screen[px(stage.right - 60.dp), px(stage.top + OutlineWidth / 2)]
            assertNotEquals("the card's outline is not its inside", inside, outline)
            for (other in Part.entries) {
                val tab = bounds(if (other == Part.FLUTE) "Write the flute" else "Write the piano")
                // The foot's middle, left of the picture.
                val foot = screen[px(tab.left + 10.dp), px(tab.bottom - OutlineWidth / 2)]
                if (other == part) {
                    assertEquals("$part chosen: its tab's foot is the card's inside", inside, foot)
                } else {
                    assertEquals("$part chosen: the other tab's foot is the card's outline", outline, foot)
                }
            }
        }
    }

    @Test
    fun a_tap_on_the_pianos_tab_calls_onPart_PIANO_and_on_the_chosen_one_nothing() {
        show()
        compose.onNodeWithContentDescription("Write the flute").performClick()
        assertTrue("the chosen tab does nothing", chosen.isEmpty())
        compose.onNodeWithContentDescription("Write the piano").performClick()
        assertEquals(listOf(Part.PIANO), chosen)
    }

    @Test
    fun a_screen_reader_hears_two_buttons_the_chosen_one_selected() {
        show(FluteUiState(score = tune, writing = Part.PIANO))
        for (name in listOf("Write the flute", "Write the piano")) {
            compose.onNodeWithContentDescription(name).assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        }
        compose.onNodeWithContentDescription("Write the piano").assertIsSelected()
        compose.onNodeWithContentDescription("Write the flute").assertIsNotSelected()
    }

    @Test
    fun the_tabs_speak_croatian() {
        show(locale = Locale.forLanguageTag("hr"))
        compose.onNodeWithContentDescription("Piši za flautu").assertIsSelected()
        compose.onNodeWithContentDescription("Piši za klavir").assertIsNotSelected()
        compose.onNodeWithContentDescription("Write the flute").assertDoesNotExist()
    }

    @Test
    fun no_tabs_while_the_tune_runs() {
        for (running in listOf(FluteUiState(score = tune, playing = Playing(1)), FluteUiState(score = tune, listening = Listening(index = 1)))) {
            show(running)
            compose.onNodeWithTag(INSTRUMENT_TABS_TAG, useUnmergedTree = true).assertDoesNotExist()
            compose.onNodeWithContentDescription("Write the piano").assertDoesNotExist()
        }
    }

    @Test
    fun the_tabs_and_ok_stay_apart_and_inside_the_tab_at_360_dp_and_twice_the_text_in_every_language() {
        val misses = mutableListOf<String>()
        for (locale in APP_LOCALES) {
            show(size = DpSize(360.dp, 602.dp), locale = locale, fontScale = 2f)
            val tabs = compose.onNodeWithTag(INSTRUMENT_TABS_TAG, useUnmergedTree = true).getUnclippedBoundsInRoot()
            val ok = compose.onNodeWithTag(OK_PILL_TAG, useUnmergedTree = true).getUnclippedBoundsInRoot()
            val tab = compose.onNodeWithTag(TAB).getUnclippedBoundsInRoot()
            if (tabs.right > ok.left) misses += "${locale.language}: the tabs ${tabs.right} left of OK ${ok.left}"
            if (ok.right > tab.right - 20.dp + 0.5.dp) misses += "${locale.language}: OK inside the tab's side: ${ok.right} past ${tab.right - 20.dp}"
        }
        assertTrue("${misses.size} misses:\n${misses.joinToString("\n")}", misses.isEmpty())
    }

    private companion object {
        const val TAB = "tab"
    }
}
