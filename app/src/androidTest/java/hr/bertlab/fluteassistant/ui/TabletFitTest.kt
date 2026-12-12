// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui

import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.edit.HoldLength
import hr.bertlab.fluteassistant.domain.fingers.FingerPick
import hr.bertlab.fluteassistant.domain.listen.MicAccess
import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import hr.bertlab.fluteassistant.domain.notes.NotesGame
import hr.bertlab.fluteassistant.domain.notes.NotesRound
import hr.bertlab.fluteassistant.domain.notes.ScaleChoice
import hr.bertlab.fluteassistant.domain.notes.ScaleItems
import hr.bertlab.fluteassistant.domain.notes.ScaleKey
import hr.bertlab.fluteassistant.domain.notes.ScaleProgress
import hr.bertlab.fluteassistant.domain.scales.Mode
import hr.bertlab.fluteassistant.domain.scales.Span
import hr.bertlab.fluteassistant.domain.score.note
import hr.bertlab.fluteassistant.domain.score.rest
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.domain.tuner.TunerMode
import hr.bertlab.fluteassistant.ui.common.LocaleProvider
import hr.bertlab.fluteassistant.ui.common.TabletHost
import hr.bertlab.fluteassistant.ui.common.TabletSize
import hr.bertlab.fluteassistant.ui.common.assertWhole
import hr.bertlab.fluteassistant.ui.fingers.FingersContent
import hr.bertlab.fluteassistant.ui.flute.FluteActions
import hr.bertlab.fluteassistant.ui.flute.FluteContent
import hr.bertlab.fluteassistant.ui.flute.FluteDrawer
import hr.bertlab.fluteassistant.ui.flute.FluteUiState
import hr.bertlab.fluteassistant.ui.flute.FluteView
import hr.bertlab.fluteassistant.ui.flute.Playing
import hr.bertlab.fluteassistant.ui.metronome.MetronomeContent
import hr.bertlab.fluteassistant.ui.metronome.MetronomeUiState
import hr.bertlab.fluteassistant.ui.notes.NotesActions
import hr.bertlab.fluteassistant.ui.notes.NotesContent
import hr.bertlab.fluteassistant.ui.notes.ScaleUiState
import hr.bertlab.fluteassistant.ui.notes.asking
import hr.bertlab.fluteassistant.ui.notes.grid
import hr.bertlab.fluteassistant.ui.notes.scalesUiState
import hr.bertlab.fluteassistant.ui.tuner.GuideCard
import hr.bertlab.fluteassistant.ui.tuner.TunerActions
import hr.bertlab.fluteassistant.ui.tuner.TunerContent
import hr.bertlab.fluteassistant.ui.tuner.TunerUiState
import hr.bertlab.fluteassistant.ui.tuner.listening
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

/**
 * Every tab and panel inside the logical areas a tablet lays them out in, which are sizes no phone
 * test has seen, at text scales 1 and 2 and in both languages (spec `2026-11-06-tablet-design.md`).
 * `assertIsDisplayed` does not prove a fit, so every node's unclipped bounds are compared with the
 * room and every text is asked for its own layout.
 */
@RunWith(AndroidJUnit4::class)
class TabletFitTest {

    @get:Rule
    val compose = createComposeRule()

    private var size by mutableStateOf(TabletSize.TEN_UPRIGHT)
    private var textScale by mutableStateOf(1f)
    private var locale by mutableStateOf(Locale.ENGLISH)

    private val tune = listOf(60, 60, 67, 67, 69, 69, 67).map { note(it, HoldLength.QUARTER) }

    /**
     * Shows [screen], [opens] what it needs open once, and holds it to every size, text scale and
     * language. A panel's own words, [stays], must still be there each time, or the rest of the run
     * would be testing the screen under it.
     */
    private fun assertFitsEverywhere(opens: () -> Unit = {}, @StringRes stays: Int? = null, staysArgs: Array<Any> = emptyArray(), screen: @Composable () -> Unit) {
        compose.setContent {
            LocaleProvider(locale) {
                TabletHost(size, textScale) {
                    Box(Modifier.fillMaxSize().testTag(ROOM)) { screen() }
                }
            }
        }
        opens()
        for (each in TabletSize.entries) {
            for (scale in listOf(1f, 2f)) {
                for (language in listOf(Locale.ENGLISH, Locale.forLanguageTag("hr"))) {
                    compose.runOnIdle {
                        size = each
                        textScale = scale
                        locale = language
                    }
                    compose.waitForIdle()
                    val case = "$each, text $scale, ${language.language}"
                    if (stays != null) assertStillOpen(case, localized(language, stays, *staysArgs))
                    assertFits(case)
                }
            }
        }
    }

    private fun localized(language: Locale, @StringRes id: Int, vararg args: Any): String {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val configuration = Configuration(context.resources.configuration).apply { setLocale(language) }
        return context.createConfigurationContext(configuration).getString(id, *args)
    }

    private fun assertStillOpen(case: String, words: String) {
        val found = compose.onAllNodes(hasText(words, substring = true) or hasContentDescription(words, substring = true), useUnmergedTree = true)
        assertTrue("$case: \"$words\" has gone, so the panel has closed", found.fetchSemanticsNodes().isNotEmpty())
    }

    private fun assertFits(case: String) {
        val nodes = compose.onAllNodes(hasAnyAncestor(hasTestTag(ROOM)), useUnmergedTree = true)
        val count = nodes.fetchSemanticsNodes().size
        assertTrue("$case: nothing on screen", count > 0)
        for (index in 0 until count) {
            val node = nodes[index]
            assertInside(case, node)
            if (SemanticsActions.GetTextLayoutResult in node.fetchSemanticsNode().config) assertWhole(case, node, textScale)
        }
    }

    private fun assertInside(case: String, node: SemanticsNodeInteraction) {
        val bounds = node.getUnclippedBoundsInRoot()
        val right = size.logicalWidth.dp + SLACK
        val bottom = size.logicalHeight.dp + SLACK
        val what = describe(node)
        assertTrue("$case: $what starts at ${bounds.left} x ${bounds.top}", bounds.left >= -SLACK && bounds.top >= -SLACK)
        assertTrue("$case: $what ends at ${bounds.right} x ${bounds.bottom}, the room is $right x $bottom", bounds.right <= right && bounds.bottom <= bottom)
    }

    private fun describe(node: SemanticsNodeInteraction) = node.fetchSemanticsNode().config.toString().take(120)

    @Composable
    private fun Flute(state: FluteUiState) {
        FluteContent(
            state = state,
            metronome = MetronomeUiState(config = MetronomeConfig(bpm = 120)),
            actions = FluteActions(),
        )
    }

    @Composable
    private fun Metronome(state: MetronomeUiState) {
        MetronomeContent(state = state, onTogglePlayback = {}, onBpmChange = {}, onTimeSignatureChange = {})
    }

    @Composable
    private fun Tuner(state: TunerUiState) {
        TunerContent(state, TunerActions())
    }

    @Composable
    private fun Notes(state: NotesRound) {
        NotesContent(state = state, actions = NotesActions())
    }

    /** The scales game open on the notes tab ([state] is the game's own, the tab's round only says which game). */
    @Composable
    private fun Scales(state: ScaleUiState) {
        NotesContent(
            state = asking().copy(game = NotesGame.SCALES),
            actions = NotesActions(),
            scales = state,
        )
    }

    @Composable
    private fun Fingers(state: FingerPick) {
        FingersContent(state, onLetter = {}, onSign = {}, onTune = {})
    }

    private val asking = asking()

    @Test
    fun the_flute_first_screen_fits() = assertFitsEverywhere { Flute(FluteUiState(score = score(tune))) }

    @Test
    fun flute_writing_fits() = assertFitsEverywhere { Flute(FluteUiState(score = score(tune), view = FluteView.WRITING)) } // its own screen since 2026-12-10

    @Test
    fun a_running_tune_fits() = assertFitsEverywhere { Flute(FluteUiState(score = score(tune), playing = Playing(0))) }

    @Test
    fun the_speed_panel_fits() = assertFitsEverywhere(
        stays = R.string.fewer_beats,
    ) { Flute(FluteUiState(score = score(tune), view = FluteView.SPEED)) } // the knob's panel, a screen of the view model's since 2026-12-10

    @Test
    fun the_slot_drawer_fits() = assertFitsEverywhere(
        stays = R.string.flute_slot_name,
        staysArgs = arrayOf(2), // a tile's "Book 2": the tab says the open book 1's
    ) { Flute(FluteUiState(score = score(tune), drawer = FluteDrawer.SLOTS)) } // the view model's since 2026-12-10, the shelf's place

    @Test
    fun the_metronome_at_rest_fits() = assertFitsEverywhere { Metronome(MetronomeUiState()) }

    @Test
    fun the_metronome_playing_fits() = assertFitsEverywhere { Metronome(MetronomeUiState(isPlaying = true)) }

    @Test
    fun the_tuner_in_which_fits() = assertFitsEverywhere {
        Tuner(listening(null, mode = TunerMode.IDENTIFY))
    }

    @Test
    fun the_tuner_in_tune_fits() = assertFitsEverywhere {
        Tuner(listening(null))
    }

    @Test
    fun the_tuning_guide_fits() = assertFitsEverywhere(stays = R.string.tune_guide_warm_up_title) {
        // The card's title, as only the upright guide has the "How to tune" heading.
        Tuner(listening(null).copy(guideCard = GuideCard.WARM_UP))
    }

    @Test
    fun the_microphone_card_fits() = assertFitsEverywhere { Tuner(TunerUiState(mic = MicAccess(blocked = true))) }

    @Test
    fun the_notes_grid_fits() = assertFitsEverywhere { Notes(grid()) }

    @Test
    fun the_notes_question_fits() = assertFitsEverywhere { Notes(asking) }

    @Test
    fun the_fingers_tab_fits() = assertFitsEverywhere { Fingers(FingerPick()) }

    @Test
    fun the_fingers_tab_with_the_sign_waiting_fits() = assertFitsEverywhere { Fingers(FingerPick(8, signWaiting = true)) }

    @Test
    fun the_picker_fits() = assertFitsEverywhere(
        opens = { compose.onNodeWithContentDescription("Choose notes").performClick() },
        stays = R.string.choose_notes_title,
    ) { Notes(asking) }

    @Test
    fun the_round_summary_fits() = assertFitsEverywhere {
        Notes(
            asking.copy(
                roundOver = true,
                results = List(NotesRound.ROUND_LENGTH) { true },
                bestStreak = 5,
                roundMillis = 83_000L,
            ),
        )
    }

    /** The longest title and line, and the key with the most notes of the three screens' fullest: F-sharp minor, harmonic, over two octaves. */
    private val scalesRound = scalesUiState(key = ScaleKey.F_SHARP_MINOR, mode = Mode.HARMONIC_MINOR, span = Span.TWO_OCTAVES, played = 9)

    @Test
    fun the_scales_question_fits() = assertFitsEverywhere { Scales(scalesRound) }

    /** Every thing chosen and learned: the fullest Pick, its tiles' beads and its pages' stars. */
    private val scalesPicking = scalesUiState(
        key = ScaleKey.F_SHARP_MINOR, mode = Mode.HARMONIC_MINOR, span = Span.TWO_OCTAVES, played = 9,
        choice = ScaleChoice(ScaleItems.ALL.toSet(), ScaleChoice.FORMS.toSet()),
        progress = ScaleProgress(ScaleItems.ALL.associateWith { ScaleProgress.LEARNED_AT }),
    )

    /**
     * Pick's four pictures (since 2026-12-04): two by two upright, one row of four on its side. OK is the level's own word on every size,
     * at the foot of the card upright and low in the column on its side.
     */
    @Test
    fun the_scales_picker_fits() = assertFitsEverywhere(
        opens = { compose.onNodeWithContentDescription("Choose scales").performClick() },
        stays = R.string.choose_notes_done,
    ) { Scales(scalesPicking) }

    /** The scales' page of Pick, the fullest: seventeen stickers and the row Minor as. */
    @Test
    fun the_scales_picker_page_fits() = assertFitsEverywhere(
        opens = {
            compose.onNodeWithContentDescription("Choose scales").performClick()
            // The four pictures take no touch for a double tap's time after they come up.
            compose.mainClock.advanceTimeBy(1_000)
            compose.onNodeWithTag("scale_tile_SCALE").performClick()
        },
        stays = R.string.scale_row_forms,
    ) { Scales(scalesPicking) }

    /** The Sevenths' page of Pick, the taller of the two short pages: a line of three under its label and one under the other. */
    @Test
    fun the_scales_picker_sevenths_page_fits() = assertFitsEverywhere(
        opens = {
            compose.onNodeWithContentDescription("Choose scales").performClick()
            compose.mainClock.advanceTimeBy(1_000)
            compose.onNodeWithTag("scale_tile_SEVENTH").performClick()
        },
        stays = R.string.scale_row_diminished_on,
    ) { Scales(scalesPicking) }

    @Test
    fun the_scales_summary_fits() = assertFitsEverywhere {
        Scales(scalesUiState(key = ScaleKey.F_SHARP_MINOR, mode = Mode.HARMONIC_MINOR, span = Span.TWO_OCTAVES, over = true, summaryUp = true, firstTries = 12))
    }

    /**
     * The fullest tray (2026-12-08, spec `2026-12-08-scales-bigger-staff-and-pick-tray-design.md`, "The tray"): every thing chosen and
     * learned, under the question and the summary. Upright a tablet's tab is 560 dp wide, where the forty-two take three rows of 16 dp
     * beads, the tray 13 dp taller than its own height, inside the room without a scroll.
     */
    @Test
    fun the_scales_question_with_everything_chosen_fits() = assertFitsEverywhere { Scales(scalesPicking) }

    @Test
    fun the_scales_summary_with_everything_chosen_fits() = assertFitsEverywhere {
        Scales(
            scalesUiState(
                key = ScaleKey.F_SHARP_MINOR, mode = Mode.HARMONIC_MINOR, span = Span.TWO_OCTAVES, over = true, summaryUp = true, firstTries = 12,
                choice = scalesPicking.choice, progress = scalesPicking.progress,
            ),
        )
    }

    private companion object {
        const val ROOM = "the_tab_area"

        val SLACK = 2.dp
    }
}
