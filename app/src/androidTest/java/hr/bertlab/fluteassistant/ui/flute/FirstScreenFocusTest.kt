// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import android.content.res.Configuration
import android.os.LocaleList
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.edit.HoldLength
import hr.bertlab.fluteassistant.domain.edit.Part
import hr.bertlab.fluteassistant.domain.flute.ChosenPart
import hr.bertlab.fluteassistant.domain.flute.Listening
import hr.bertlab.fluteassistant.domain.perform.Performance
import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import hr.bertlab.fluteassistant.domain.score.Hand
import hr.bertlab.fluteassistant.domain.score.PianoNote
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.note
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.ui.APP_LOCALES
import hr.bertlab.fluteassistant.ui.common.LocaleProvider
import hr.bertlab.fluteassistant.ui.common.Phone
import hr.bertlab.fluteassistant.ui.common.SidewaysHost
import hr.bertlab.fluteassistant.ui.common.StagePadding
import hr.bertlab.fluteassistant.ui.common.UprightHost
import hr.bertlab.fluteassistant.ui.common.assertNear
import hr.bertlab.fluteassistant.ui.common.assertSameBounds
import hr.bertlab.fluteassistant.ui.common.assertWhole
import hr.bertlab.fluteassistant.ui.common.isInside
import hr.bertlab.fluteassistant.ui.common.needsDevice
import hr.bertlab.fluteassistant.ui.common.bounds
import hr.bertlab.fluteassistant.ui.metronome.MetronomeUiState
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The first screen as the redesign of 2026-12-17 has it (spec `2026-12-17-flute-first-screen-focus-design.md`; the user:
 * "flute notes lines should be focal point of first screen"): the words that say what a tap and a hold do at the page's top,
 * the flute the page's own, and the piano folded under it until a tap opens it. The duet open is the other classes'
 * (`pianoOpened`); this one shows the state as the view model hands it.
 */
@RunWith(AndroidJUnit4::class)
class FirstScreenFocusTest {

    @get:Rule
    val compose = createComposeRule()

    /** What the screen is shown in: upright at a size, or on its side on a phone, in a language. */
    private data class Frame(val size: DpSize, val sideways: Boolean, val locale: Locale)

    private lateinit var state: MutableState<FluteUiState>
    private lateinit var frame: MutableState<Frame>

    /** What the screen asked of the view model, in order. */
    private val calls = mutableListOf<String>()

    /** The A55's tab upright, and a 915 x 411 phone on its side (FluteSidewaysTest's). */
    private val a55 = DpSize(412.dp, 651.dp)
    private val sideways = Phone(915, 411)

    private val fluteTune: Score = score(listOf(note(67, HoldLength.QUARTER), note(69, HoldLength.HALF), note(71, HoldLength.QUARTER)))

    /** [fluteTune] with a chord a beat under it in both hands. */
    private val duet: Score = fluteTune.copy(
        piano = PianoPart.of(
            (0 until 4).flatMap { beat ->
                val at = PianoTime(beat * PianoTime.PER_QUARTER)
                val quarter = PianoTime(PianoTime.PER_QUARTER)
                listOf(PianoNote(Pitch.of(60), at, quarter, Hand.UPPER), PianoNote(Pitch.of(48), at, quarter, Hand.LOWER))
            },
        ),
    )

    private fun show(initial: FluteUiState, size: DpSize = a55, locale: Locale = Locale.ENGLISH, onItsSide: Boolean = false) {
        calls.clear()
        val wanted = Frame(size, onItsSide, locale)
        if (::state.isInitialized) {
            compose.runOnIdle {
                state.value = initial
                frame.value = wanted
            }
            compose.waitForIdle()
            return
        }
        state = mutableStateOf(initial)
        frame = mutableStateOf(wanted)
        compose.setContent {
            val now = frame.value
            LocaleProvider(now.locale) {
                if (now.sideways) {
                    SidewaysHost(width = sideways.width, height = sideways.height) { Content() }
                } else {
                    UprightHost(now.size) { Content() }
                }
            }
        }
        compose.waitForIdle()
    }

    @androidx.compose.runtime.Composable
    private fun Content() {
        Box(Modifier.fillMaxSize()) {
            FluteContent(
                state = state.value,
                metronome = MetronomeUiState(config = MetronomeConfig(bpm = 120, timeSignature = state.value.score.time)),
                actions = FluteActions(
                    onWriteOpen = { calls += "write ${it.name.lowercase()}" },
                    // Recorded only: a test that wants the other fold shows it.
                    onPianoOpen = { reader -> calls += if (reader) "open by reader" else "open" },
                    onPianoFold = { reader -> calls += if (reader) "fold by reader" else "fold" },
                    onFluteNap = { calls += "nap ${Part.FLUTE.name.lowercase()}" },
                    onPianoNap = { calls += "nap ${Part.PIANO.name.lowercase()}" },
                    onPartMove = { from, to -> calls += "choose $from-$to" },
                    onPartSettled = { calls += "settle ${it.name.lowercase()}" },
                ),
            )
        }
    }

    private fun node(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true)

    /** Play of [rest] on its first step, as the view model runs it ([FluteFirstScreenTest]'s). */
    private fun playing(rest: FluteUiState) = rest.copy(
        playing = Playing(0),
        playScore = Performance.scoreToPlay(rest.score).takeIf { it != rest.score },
        pianoStep = 0.takeIf { rest.hasPiano },
        beatLead = rest.score.time.beatsPerBar,
    )

    /** A run of Listen to me on the first note. */
    private fun listening(score: Score) = FluteUiState(score = score, listening = Listening(index = 0), beatLead = score.time.beatsPerBar)

    /** [duet] with the chords on other keys: E4 over G2. */
    private val otherDuet: Score = fluteTune.copy(
        piano = PianoPart.of(
            (0 until 4).flatMap { beat ->
                val at = PianoTime(beat * PianoTime.PER_QUARTER)
                val quarter = PianoTime(PianoTime.PER_QUARTER)
                listOf(PianoNote(Pitch.of(64), at, quarter, Hand.UPPER), PianoNote(Pitch.of(43), at, quarter, Hand.LOWER))
            },
        ),
    )

    /** [fluteTune] with the longest piano a file can bring: a quarter key on every beat up to [PianoPart.MAX_QUARTERS]. */
    private val longPianoTune: Score = fluteTune.copy(
        piano = PianoPart.of(
            (0 until PianoPart.MAX_QUARTERS).map { beat ->
                PianoNote(Pitch.of(48 + beat % 24), PianoTime(beat * PianoTime.PER_QUARTER), PianoTime(PianoTime.PER_QUARTER), Hand.LOWER)
            },
        ),
    )

    /** How far a nap key stands out of the flat picture's place on each side (`FlutePage`'s `KeyOut`). */
    private val keyOut = ((CORNER_KEY - PageGeometry.CORNER_PICTURE) / 2).dp

    /** The page's inside: its node less its own padding. */
    private fun pageInside(): DpRect = bounds(node(FLUTE_PAGE_TAG)).let {
        DpRect(it.left + StagePadding, it.top + StagePadding, it.right - StagePadding, it.bottom - StagePadding)
    }

    /** A finger held on [tag]'s node at [at] (its own place, in px) past the long press's time, then lifted. */
    private fun holdOn(tag: String, at: TouchInjectionScope.() -> Offset) {
        node(tag).performTouchInput {
            down(at())
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            up()
        }
        compose.waitForIdle()
    }

    private fun wordsCount() = compose.onAllNodesWithTag(PART_WORDS_TAG, useUnmergedTree = true).fetchSemanticsNodes().size

    @Test
    fun the_words_stand_at_the_pages_top_over_the_flute() {
        show(FluteUiState(score = fluteTune))
        assertEquals("one line of words", 1, wordsCount())
        val words = bounds(node(PART_WORDS_TAG))
        val staff = bounds(node(FIRST_FLUTE_TAG))
        val page = bounds(node(FLUTE_PAGE_TAG))
        assertTrue("the words $words over the flute $staff", words.bottom <= staff.top + 1.dp)
        assertTrue("the words $words in the page's top row ($page)", words.top - page.top <= StagePadding + PageGeometry.WORDS_ROW.dp)
        assertTrue("the words $words in the page", words.top >= page.top + StagePadding - 1.dp)
        assertWhole("the words", node(PART_WORDS_TAG))
    }

    @Test
    fun folded_the_words_stand_at_the_top_too() {
        show(FluteUiState(score = duet))
        assertEquals(1, wordsCount())
        val words = bounds(node(PART_WORDS_TAG))
        assertTrue("over the flute", words.bottom <= bounds(node(FIRST_FLUTE_TAG)).top + 1.dp)
    }

    @Test
    fun with_the_piano_open_upright_there_are_no_words() {
        show(FluteUiState(score = duet, pianoOpen = true))
        assertEquals(0, wordsCount())
    }

    /**
     * The words stand whole in each of the app's languages on the least phone (360 dp), and say what that language's resources
     * say; Croatian's are also the exact words the user okayed ([ChosenPartScreenTest.HINT_HR]).
     */
    @Test
    fun the_words_are_shown_whole_in_every_language_on_the_least_phone() {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        val misses = mutableListOf<String>()
        for (language in APP_LOCALES) {
            val said = base.createConfigurationContext(Configuration(base.resources.configuration).apply { setLocales(LocaleList(language)) })
                .resources.getString(R.string.flute_part_hint)
            show(FluteUiState(score = fluteTune), size = DpSize(360.dp, 618.dp), locale = language)
            assertEquals("${language.language}: one line of words", 1, wordsCount())
            runCatching { assertWhole("${language.language} at 360", node(PART_WORDS_TAG)) }.onFailure { misses += it.message ?: it.toString() }
            val shown = node(PART_WORDS_TAG).fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].joinToString { it.text }
            assertEquals("the words in ${language.language}", said, shown)
            if (language.language == "hr") assertEquals("the Croatian words", ChosenPartScreenTest.HINT_HR, shown)
        }
        assertTrue("${misses.size} misses:\n${misses.joinToString("\n")}", misses.isEmpty())
    }

    @Test
    fun on_its_side_the_words_stand_in_the_knobs_row_folded_and_open() {
        for ((name, shown) in listOf(
            "the flute alone" to FluteUiState(score = fluteTune),
            "the piano folded" to FluteUiState(score = duet),
            "the piano open" to FluteUiState(score = duet, pianoOpen = true),
        )) {
            show(shown, onItsSide = true)
            assertEquals("$name: one line of words", 1, wordsCount())
            val words = bounds(node(PART_WORDS_TAG))
            val screen = bounds(node(FIRST_SCREEN_TAG))
            val page = bounds(node(FLUTE_PAGE_TAG))
            assertTrue("$name: the words $words in the knob's row from $screen", words.top >= screen.top - 1.dp && words.bottom <= screen.top + PageGeometry.ROW.dp + 1.dp)
            assertTrue("$name: the words $words not in the page $page", words.bottom <= page.top + 1.dp)
            assertWhole(name, node(PART_WORDS_TAG))
        }
    }

    // ---- The folded piano (Task 4) ----

    @Test
    fun a_tune_with_a_piano_opens_folded_with_one_staff_and_the_strip() {
        show(FluteUiState(score = duet))
        node(PIANO_STAFF_TAG).assertDoesNotExist()
        node(PIANO_FOLD_TAG).assertExists()
        node(PIANO_GLIMPSE_TAG).assertExists()
        node(PIANO_STRIP_TAG).assertDoesNotExist()
        node(PAGE_DIVIDER_TAG).assertDoesNotExist()
        compose.onNodeWithContentDescription("Show the piano").assertHasClickAction()
    }

    @Test
    fun a_tap_on_the_folded_strip_opens_the_piano_and_never_writing() {
        show(FluteUiState(score = duet))
        node(PIANO_FOLD_TAG).performTouchInput { click(center) }
        node(PIANO_FOLD_TAG).performTouchInput { click(centerRight - Offset(20f * density, 0f)) }
        assertEquals(listOf("open", "open"), calls)
        compose.onNodeWithContentDescription("Show the piano").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf("open", "open", "open by reader"), calls)
    }

    @Test
    fun the_open_piano_folds_with_the_chip_on_the_bands_right_end() {
        show(FluteUiState(score = duet, pianoOpen = true))
        val chip = bounds(node(FOLD_CHIP_TAG))
        val divider = bounds(node(PAGE_DIVIDER_TAG))
        assertNear("the chip's middle on the divider", (divider.top + divider.bottom) / 2, (chip.top + chip.bottom) / 2, 1f)
        assertTrue("the chip $chip at the band's right end ($divider)", chip.right >= divider.right - 1.dp)
        assertTrue("the chip $chip is a finger wide", chip.right - chip.left >= 48.dp - 0.5.dp)
        node(FOLD_CHIP_TAG).performClick()
        assertEquals(listOf("fold"), calls)
        compose.onNodeWithContentDescription("Fold the piano").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf("fold", "fold by reader"), calls)
    }

    /**
     * The final review of stage 1: ▴'s touch box reaches 10 dp past the band into both parts, where a hold chooses a part. A
     * hold anywhere on it is its tap at the lift, as on the folded strip and the ✕: it folds the piano and chooses nothing.
     */
    @Test
    fun a_hold_on_the_fold_chip_folds_the_piano_and_chooses_no_part_at_its_edges_too() {
        show(FluteUiState(score = duet, pianoOpen = true))
        for ((name, y) in listOf("over the band" to 4f, "its middle" to 24f, "under the band" to 44f)) {
            calls.clear()
            holdOn(FOLD_CHIP_TAG) { Offset(center.x, y * density) }
            assertEquals("a hold on ▴, $name", listOf("fold"), calls)
        }
    }

    @Test
    fun a_hold_on_the_folded_strip_opens_the_piano_and_chooses_no_part() {
        show(FluteUiState(score = duet))
        holdOn(PIANO_FOLD_TAG) { center }
        holdOn(PIANO_FOLD_TAG) { centerRight - Offset(24f * density, 0f) } // on ▾
        assertEquals(listOf("open", "open"), calls)
    }

    @Test
    fun in_play_the_folded_strip_takes_no_tap_but_its_nap_keys() {
        show(playing(FluteUiState(score = duet)))
        node(PIANO_FOLD_TAG).performTouchInput { click(center) } // the glimpse
        node(PIANO_FOLD_TAG).performTouchInput { click(centerRight - Offset(24f * density, 0f)) } // ▾'s blank room
        assertEquals(emptyList<String>(), calls)
    }

    @Test
    fun the_folded_flute_is_as_large_as_a_flute_only_tunes() {
        show(FluteUiState(score = duet))
        val folded = bounds(node(FIRST_FLUTE_TAG))
        show(FluteUiState(score = fluteTune))
        assertSameBounds("the folded flute", bounds(node(FIRST_FLUTE_TAG)), folded, 0.5f)
    }

    @Test
    fun in_play_folded_the_strips_picture_is_the_pianos_nap_key_and_the_flute_has_its_own() {
        show(playing(FluteUiState(score = duet)))
        val key = bounds(node(PIANO_CORNER_TAG))
        val strip = bounds(node(PIANO_FOLD_TAG))
        assertTrue("the piano's nap key $key in the strip $strip", key.isInside(strip))
        node(PIANO_CORNER_TAG).performClick()
        assertEquals(listOf("nap piano"), calls)
        val flute = bounds(node(FLUTE_CORNER_TAG))
        val staff = bounds(node(FIRST_FLUTE_TAG))
        assertNear("the flute's key at the part's top left", staff.left, flute.left + keyOut, 1f)
        assertNear("the flute's key at the part's top", staff.top, flute.top + keyOut, 1f)
        node(FLUTE_CORNER_TAG).performClick()
        assertEquals(listOf("nap piano", "nap flute"), calls)
        compose.onNodeWithContentDescription("Show the piano").assertDoesNotExist()
        node(PIANO_STAFF_TAG).assertDoesNotExist()
    }

    @Test
    fun at_rest_folded_there_is_no_flute_corner_picture() {
        show(FluteUiState(score = duet))
        node(FLUTE_CORNER_TAG).assertDoesNotExist()
        show(FluteUiState(score = duet, pianoOpen = true))
        node(FLUTE_CORNER_TAG).assertExists()
    }

    @Test
    fun nothing_moves_when_play_starts_folded_or_open() {
        for (onItsSide in listOf(false, true)) for (open in listOf(false, true)) {
            val case = "on its side=$onItsSide, open=$open"
            val rest = FluteUiState(score = duet, pianoOpen = open)
            show(rest, onItsSide = onItsSide)
            val atRest = bounds(node(FIRST_FLUTE_TAG))
            val strip = if (open) null else bounds(node(PIANO_FOLD_TAG))
            show(playing(rest), onItsSide = onItsSide)
            assertSameBounds("$case: the flute", atRest, bounds(node(FIRST_FLUTE_TAG)), 0.5f)
            if (strip != null) assertSameBounds("$case: the strip", strip, bounds(node(PIANO_FOLD_TAG)), 0.5f)
        }
    }

    @Test
    fun the_chips_hide_in_a_run() {
        show(playing(FluteUiState(score = duet, pianoOpen = true)))
        node(FOLD_CHIP_TAG).assertDoesNotExist()
        compose.onNodeWithContentDescription("Fold the piano").assertDoesNotExist()
    }

    @Test
    fun listen_to_me_of_a_folded_tune_shows_the_flute_alone_and_no_strip() {
        show(listening(duet))
        for (tag in listOf(PIANO_FOLD_TAG, PIANO_STRIP_TAG, PIANO_STAFF_TAG, PIANO_GLIMPSE_TAG, FOLD_CHIP_TAG)) node(tag).assertDoesNotExist()
    }

    @Test
    fun an_empty_piano_keeps_the_dashed_strip_which_opens_writing() {
        show(FluteUiState(score = fluteTune))
        node(PIANO_FOLD_TAG).assertDoesNotExist()
        node(PIANO_STRIP_TAG).performClick()
        assertEquals(listOf("write piano"), calls)
    }

    /** Review Focus 1: a tune of only a piano folds, the flute's rest on the page, and no words (no note to choose). */
    @Test
    fun a_tune_of_only_a_piano_folds_and_shows_the_flutes_rest() {
        show(FluteUiState(score = Score(piano = duet.piano)))
        compose.onNodeWithText("Tap the lines", substring = true).assertDoesNotExist()
        node(PIANO_FOLD_TAG).assertExists()
        assertEquals(0, wordsCount())
        node(PIANO_FOLD_TAG).performClick()
        assertEquals(listOf("open"), calls)
    }

    /** Review Focus 2: the longest piano a file brings folds into the strip's height, no wider than the page. */
    @Test
    fun a_long_files_piano_folds_into_the_strips_height() {
        show(FluteUiState(score = longPianoTune))
        val strip = bounds(node(PIANO_FOLD_TAG))
        val page = pageInside()
        assertNear("the strip's height", PageGeometry.PIANO_STRIP.dp, strip.bottom - strip.top, 0.5f)
        assertTrue("the strip $strip in the page $page", strip.isInside(page))
    }

    @Test
    fun a_chosen_part_on_the_folded_page_ends_over_the_strip_and_the_strip_keeps_its_tap() {
        show(FluteUiState(score = duet, chosenPart = ChosenPart(0, 1)))
        val band = bounds(node(PART_BAND_TAG))
        val strip = bounds(node(PIANO_FOLD_TAG))
        assertTrue("the band's foot ${band.bottom} over the strip's top ${strip.top}", band.bottom <= strip.top + 0.5.dp)
        node(PIANO_FOLD_TAG).performTouchInput { click(center) }
        assertEquals(listOf("open"), calls)
    }

    @Test
    fun on_its_side_a_tune_with_a_piano_keeps_the_gutter_folded_and_in_listen_to_me() {
        for ((name, shown) in listOf(
            "folded" to FluteUiState(score = duet),
            "open" to FluteUiState(score = duet, pianoOpen = true),
            "Listen to me" to listening(duet),
        )) {
            show(shown, onItsSide = true)
            val gutter = bounds(node(FIRST_FLUTE_TAG)).left - pageInside().left
            assertNear("$name: the flute starts after the gutter", PageGeometry.GUTTER.dp, gutter, 0.5f)
        }
        show(FluteUiState(score = fluteTune), onItsSide = true)
        assertNear("a tune with no piano has no gutter", 0.dp, bounds(node(FIRST_FLUTE_TAG)).left - pageInside().left, 0.5f)
    }

    /**
     * The glimpse draws the piano's own notes, not only its lines and clefs: two pianos that differ only in their notes give
     * two pictures (the plan's call P2; a list of its own, laid out nowhere, draws the lines and no note, the final review's
     * finding).
     */
    @Test
    fun the_glimpse_draws_the_pianos_own_notes() {
        needsDevice()
        show(FluteUiState(score = duet))
        val first = node(PIANO_GLIMPSE_TAG).captureToImage().toPixelMap()
        show(FluteUiState(score = otherDuet))
        val second = node(PIANO_GLIMPSE_TAG).captureToImage().toPixelMap()
        assertEquals("the same glimpse's size", first.width to first.height, second.width to second.height)
        var differ = 0
        for (x in 0 until first.width) for (y in 0 until first.height) if (first[x, y] != second[x, y]) differ++
        assertTrue("the two pianos' glimpses differ ($differ pixels)", differ > 20)
    }
}
