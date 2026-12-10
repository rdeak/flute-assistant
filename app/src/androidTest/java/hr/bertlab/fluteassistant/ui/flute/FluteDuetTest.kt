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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onChildren
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.bertlab.fluteassistant.domain.edit.HoldLength
import hr.bertlab.fluteassistant.domain.flute.Listening
import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import hr.bertlab.fluteassistant.domain.perform.Performance
import hr.bertlab.fluteassistant.domain.score.Hand
import hr.bertlab.fluteassistant.domain.score.KeySignature
import hr.bertlab.fluteassistant.domain.score.PianoNote
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.note
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.ui.common.LocaleProvider
import hr.bertlab.fluteassistant.ui.common.SidewaysHost
import hr.bertlab.fluteassistant.ui.common.isNear
import hr.bertlab.fluteassistant.ui.metronome.MetronomeUiState
import hr.bertlab.fluteassistant.ui.theme.LightFluteColors
import hr.bertlab.fluteassistant.ui.theme.Sun
import java.util.Locale
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Play of a tune with a piano (since 2026-12-08, spec `2026-12-08-flute-piano-design.md`, "Seeing it in Play"): two cards. */
@RunWith(AndroidJUnit4::class)
class FluteDuetTest {

    @get:Rule
    val compose = createComposeRule()

    private lateinit var state: MutableState<FluteUiState>
    private var fluteNaps = 0
    private var pianoNaps = 0
    private var stops = 0

    /** Two bars of the flute, and the piano under them: chords in both hands. */
    private val duet: Score = score(
        listOf(
            note(67, HoldLength.QUARTER), note(69, HoldLength.QUARTER), note(71, HoldLength.HALF),
            note(72, HoldLength.QUARTER), note(71, HoldLength.QUARTER), note(69, HoldLength.HALF),
        ),
    ).copy(
        piano = PianoPart.of(
            (0 until 8).flatMap { beat ->
                val at = PianoTime(beat * PianoTime.PER_QUARTER)
                val quarter = PianoTime(PianoTime.PER_QUARTER)
                listOf(
                    PianoNote(Pitch.of(60 + beat % 3), at, quarter, Hand.UPPER),
                    PianoNote(Pitch.of(64 + beat % 3), at, quarter, Hand.UPPER),
                    PianoNote(Pitch.of(48 - beat % 3), at, quarter, Hand.LOWER),
                )
            },
        ),
    )

    private val flute: Score = duet.copy(piano = PianoPart.EMPTY)

    /** Play of [score] on its [index]th step and the piano's [pianoStep]th. */
    private fun playing(score: Score, index: Int = 0, pianoStep: Int? = 0, fluteAsleep: Boolean = false, pianoAsleep: Boolean = false) =
        FluteUiState(
            score = score,
            playing = Playing(index),
            playScore = Performance.scoreToPlay(score).takeIf { it != score },
            pianoStep = pianoStep.takeIf { score.piano.notes.isNotEmpty() },
            fluteAsleep = fluteAsleep,
            pianoAsleep = pianoAsleep,
        )

    private fun content(): @Composable () -> Unit = {
        LocaleProvider(Locale.ENGLISH) {
            FluteContent(
                state = state.value.ticked(),
                metronome = MetronomeUiState(config = MetronomeConfig(bpm = 100, timeSignature = state.value.score.time)),
                actions = FluteActions(onFluteNap = { fluteNaps++ }, onPianoNap = { pianoNaps++ }, onStop = { stops++ }),
            )
        }
    }

    /** The tab's width (null: the window's) and height, and the text's scale. */
    private class Frame(val width: Int?, val height: Int, val fontScale: Float = 1f)

    private lateinit var frame: MutableState<Frame>

    /** Shows [initial] upright in [initialFrame]: a later frame is set on [frame], as the content is set once. */
    private fun show(initial: FluteUiState, initialFrame: Frame = Frame(null, 653)) {
        state = mutableStateOf(initial)
        frame = mutableStateOf(initialFrame)
        val screen = content()
        compose.setContent {
            val now = frame.value
            // A forced size lays its content out at exactly that size: the tab's box is let be shorter, at the top.
            val sized: @Composable () -> Unit = { Box(Modifier.wrapContentHeight(Alignment.Top).height(now.height.dp)) { screen() } }
            val width = now.width
            if (width == null && now.fontScale == 1f) {
                sized()
            } else {
                DeviceConfigurationOverride(
                    DeviceConfigurationOverride.ForcedSize(DpSize((width ?: 400).dp, 900.dp)) then DeviceConfigurationOverride.FontScale(now.fontScale),
                    sized,
                )
            }
        }
    }

    private fun bounds(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true).getUnclippedBoundsInRoot()

    @Test
    fun a_tune_with_a_piano_plays_on_two_cards_with_no_knob_and_no_book() {
        show(playing(duet))
        compose.onNodeWithTag(PIANO_CARD_TAG).assertIsDisplayed()
        compose.onNodeWithContentDescription("Flute").assertIsDisplayed()
        compose.onNodeWithContentDescription("Piano").assertIsDisplayed()
        compose.onNodeWithContentDescription("Speed", substring = true).assertDoesNotExist()
        compose.onNodeWithContentDescription("Book:", substring = true).assertDoesNotExist() // neither the book nor the tab
        // The piano card is under the flute's, and the piano's key in it.
        val flute = bounds(FLUTE_LINES_TAG)
        val card = bounds(PIANO_CARD_TAG)
        assertTrue("the piano's card ${card.top} is under the flute's lines ${flute.bottom}", card.top >= flute.bottom)
        val piano = compose.onNodeWithContentDescription("Piano").getUnclippedBoundsInRoot()
        assertTrue("the piano's key is in its card", piano.top >= card.top && piano.bottom <= card.bottom)
        assertEquals(150f, card.height.value, 0.5f)
    }

    @Test
    fun the_two_cards_lines_start_at_one_place() {
        show(playing(duet))
        val flute = bounds(FLUTE_LINES_TAG)
        val piano = bounds(PIANO_STAFF_TAG)
        assertEquals(flute.left.value, piano.left.value, 0.5f)
        assertEquals(flute.right.value, piano.right.value, 0.5f)
        // Right of the pictures.
        val key = compose.onNodeWithContentDescription("Flute").getUnclippedBoundsInRoot()
        assertTrue("the lines ${flute.left} start right of the picture ${key.right}", flute.left >= key.right)
    }

    @Test
    fun a_tap_on_a_picture_calls_its_nap_and_an_asleep_one_says_it_is_off() {
        show(playing(duet, pianoAsleep = true))
        compose.onNodeWithContentDescription("Flute").assertIsOn()
        compose.onNodeWithContentDescription("Piano").assertIsOff()
        compose.onNodeWithContentDescription("Flute").performClick()
        assertEquals(1, fluteNaps)
        compose.onNodeWithContentDescription("Piano").performClick()
        assertEquals(1, pianoNaps)
        val role = compose.onNodeWithContentDescription("Piano").fetchSemanticsNode().config.getOrNull(SemanticsProperties.Role)
        assertEquals(androidx.compose.ui.semantics.Role.Switch, role)
    }

    /** Pixels of [Sun] within 8 dp around the picture called [name]. */
    private fun yellowAround(name: String): Int {
        val key = compose.onNodeWithContentDescription(name).getUnclippedBoundsInRoot()
        val screen = compose.onRoot().captureToImage().toPixelMap()
        val density = compose.density.density
        val around = Rect((key.left - 8.dp).value, (key.top - 8.dp).value, (key.right + 8.dp).value, (key.bottom + 8.dp).value)
        var count = 0
        for (x in (around.left * density).toInt() until (around.right * density).toInt()) {
            for (y in (around.top * density).toInt() until (around.bottom * density).toInt()) {
                if (x in 0 until screen.width && y in 0 until screen.height && screen[x, y].isNear(Sun, 0.06f)) count++
            }
        }
        return count
    }

    @Test
    fun the_parts_pictures_stand_still_with_no_ring_while_the_tune_plays() {
        // The user, 2026-12-09, after Play on the phone: "maybe animation of instruments is distracting", and yes to still
        // pictures (stage 1 ringed the sounding part's and hopped it on the beat): a picture changes only on a tap.
        show(playing(duet))
        compose.mainClock.autoAdvance = false
        compose.mainClock.advanceTimeBy(1_000)
        val before = compose.onNodeWithContentDescription("Flute").captureToImage().toPixelMap()
        state.value = state.value.copy(beatPulse = state.value.beatPulse + 1)
        compose.waitForIdle() // the beat reaches the screen (the paused clock does not recompose by itself)
        compose.mainClock.advanceTimeBy(64) // a hop would still stand high here
        val during = compose.onNodeWithContentDescription("Flute").captureToImage().toPixelMap()
        assertEquals("no ring round the flute's picture", 0, yellowAround("Flute"))
        assertEquals("no ring round the piano's picture", 0, yellowAround("Piano"))
        var moved = 0
        for (x in 0 until before.width) for (y in 0 until before.height) if (before[x, y] != during[x, y]) moved++
        assertEquals("the flute's picture does not hop on the beat", 0, moved)
        compose.mainClock.autoAdvance = true
    }

    @Test
    fun the_pianos_lines_say_nothing_to_a_screen_reader() {
        show(playing(duet))
        val staff = compose.onNodeWithTag(PIANO_STAFF_TAG, useUnmergedTree = true).fetchSemanticsNode()
        assertEquals(null, staff.config.getOrNull(SemanticsProperties.ContentDescription))
        assertEquals(null, staff.config.getOrNull(SemanticsProperties.Text))
        assertTrue(staff.children.isEmpty())
        // In the card a screen reader finds the piano's picture and nothing else.
        val said = compose.onNodeWithTag(PIANO_CARD_TAG).onChildren().fetchSemanticsNodes()
            .mapNotNull { it.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString() }
        assertEquals(listOf("Piano"), said)
    }

    @Test
    fun a_tune_with_no_piano_and_Listen_to_me_with_one_show_one_card() {
        show(playing(flute))
        compose.onNodeWithTag(PIANO_CARD_TAG).assertDoesNotExist()
        compose.onNodeWithContentDescription("Piano").assertDoesNotExist()
        compose.onNodeWithContentDescription("Speed", substring = true).assertExists()
        state.value = FluteUiState(score = duet, listening = Listening(index = 0))
        compose.onNodeWithTag(PIANO_CARD_TAG).assertDoesNotExist()
        compose.onNodeWithContentDescription("Flute").assertDoesNotExist()
        compose.onNodeWithContentDescription("Speed", substring = true).assertExists()
    }

    @Test
    fun on_its_side_the_pictures_stand_over_Stop_and_there_is_no_second_card() {
        state = mutableStateOf(playing(duet))
        val screen = content()
        compose.setContent { SidewaysHost(width = 915, height = 411, content = screen) }
        compose.onNodeWithTag(PIANO_CARD_TAG).assertDoesNotExist()
        val stop = compose.onNodeWithText("Stop").getUnclippedBoundsInRoot()
        val fluteKey = compose.onNodeWithContentDescription("Flute").getUnclippedBoundsInRoot()
        val pianoKey = compose.onNodeWithContentDescription("Piano").getUnclippedBoundsInRoot()
        for (key in listOf(fluteKey, pianoKey)) {
            assertTrue("$key stands over Stop $stop", key.bottom <= stop.top)
            assertTrue("$key is in Stop's column", key.left >= stop.left - 1.dp && key.right <= stop.right + 1.dp)
        }
        assertEquals("side by side", fluteKey.top.value, pianoKey.top.value, 0.5f)
        assertEquals(8f, (pianoKey.left - fluteKey.right).value, 0.5f)
    }

    @Test
    fun everything_fits_at_412_by_653_and_scrolls_to_Stop_at_360_by_602_at_twice_the_text() {
        show(playing(duet), Frame(412, 653))
        val card = bounds(PIANO_CARD_TAG)
        val stop = compose.onNodeWithText("Stop").getUnclippedBoundsInRoot()
        assertTrue("Stop ${stop.bottom} is on the tab", stop.bottom <= 653.dp)
        assertTrue("Stop is under the piano's card", stop.top >= card.bottom)
        // The flute's staff is smaller than 1.2 here, never under the writing size.
        val lines = bounds(FLUTE_LINES_TAG)
        assertTrue("the flute's lines are ${lines.height} tall", lines.height.value in 257f..308.5f)
        frame.value = Frame(360, 602, fontScale = 2f)
        compose.onNodeWithText("Stop").performScrollTo().assertIsDisplayed()
        assertTrue("at its writing size", abs(bounds(FLUTE_LINES_TAG).height.value - 257f) <= 1f)
    }

    @Test
    fun a_piano_alone_for_1200_quarters_is_drawn() {
        val quarter = PianoTime(PianoTime.PER_QUARTER)
        // White keys on the lower staff's lines and spaces, G2 to A3: its lines are spaced as with no note at all.
        val inStaff = listOf(43, 45, 47, 48, 50, 52, 53, 55, 57)
        val alone = Score(piano = PianoPart.of(List(1_200) { PianoNote(Pitch.of(inStaff[it % inStaff.size]), PianoTime(it * quarter.ticks), quarter, Hand.LOWER) }))
        state = mutableStateOf(playing(alone))
        val screen = content()
        // At 3.5 px a dp, the densest phones', on a page that fits the window.
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(3.5f)) {
                Box(Modifier.requiredSize(308.dp, 685.dp)) { screen() }
            }
        }
        val staff = compose.onNodeWithTag(PIANO_STAFF_TAG, useUnmergedTree = true)
        val drawn = inkOf(staff.captureToImage().toPixelMap())
        // The same piano higher than the lower staff draws: the same lines, bars and rests, and no note.
        state.value = playing(Score(piano = PianoPart.of(alone.piano.notes.map { it.copy(pitch = Pitch.of(84)) })))
        val none = inkOf(staff.captureToImage().toPixelMap())
        assertTrue("the notes are drawn: $drawn pixels of ink, $none with none", drawn > none + 500)
    }

    @Test
    fun the_pianos_lines_have_no_key_signature_and_a_black_note_carries_its_sign() {
        // The spec's "No key signature: each black note carries its own sign": the piano draws alike under any key.
        fun piano(midi: Int) = PianoPart.of(listOf(PianoNote(Pitch.of(midi), PianoTime.ZERO, PianoTime(PianoTime.PER_QUARTER), Hand.UPPER)))
        val inD = duet.copy(key = KeySignature(2))
        show(playing(inD.copy(piano = piano(66)), pianoStep = null))
        val staff = compose.onNodeWithTag(PIANO_STAFF_TAG, useUnmergedTree = true)
        fun ink(score: Score): Int {
            state.value = playing(score, pianoStep = null)
            compose.waitForIdle()
            return inkOf(staff.captureToImage().toPixelMap())
        }
        val sharpInD = ink(inD.copy(piano = piano(66)))
        val sharpInC = ink(duet.copy(piano = piano(66)))
        val naturalInD = ink(inD.copy(piano = piano(65)))
        assertTrue("under D as under C: $sharpInD pixels of ink, $sharpInC", abs(sharpInD - sharpInC) < 60)
        assertTrue("F♯ carries its sign in D: $sharpInD pixels of ink, F $naturalInD", sharpInD > naturalInD + 60)
    }

    @Test
    fun a_note_held_over_a_bar_line_is_tied_to_its_head_in_the_next_bar() {
        // The same C3 held over the bar line, or struck again on it: the same heads, and only the held one has a tie.
        fun bass(vararg notes: PianoNote) = duet.copy(piano = PianoPart.of(notes.toList()))
        val held = bass(PianoNote(Pitch.of(48), PianoTime(96), PianoTime(192), Hand.LOWER))
        val again = bass(PianoNote(Pitch.of(48), PianoTime(96), PianoTime(96), Hand.LOWER), PianoNote(Pitch.of(48), PianoTime(192), PianoTime(96), Hand.LOWER))
        show(playing(held, pianoStep = null))
        val staff = compose.onNodeWithTag(PIANO_STAFF_TAG, useUnmergedTree = true)
        val tied = inkOf(staff.captureToImage().toPixelMap())
        state.value = playing(again, pianoStep = null)
        compose.waitForIdle()
        val struck = inkOf(staff.captureToImage().toPixelMap())
        assertTrue("a tie: $tied pixels of ink held, $struck struck again", tied > struck + 30)
    }

    @Test
    fun a_tie_whose_next_head_is_past_the_view_shows_from_its_first() {
        // A bar of sixteen sixteenths on the flute, far wider than the card: the piano's whole note at its start, held
        // into the next bar or struck again there. Both next heads are out of view; only the held one's arc is in it.
        val wide = score(List(16) { note(72 + it % 5, HoldLength.SIXTEENTH) } + note(72, HoldLength.WHOLE))
        fun bass(vararg notes: PianoNote) = wide.copy(piano = PianoPart.of(notes.toList()))
        val held = bass(PianoNote(Pitch.of(48), PianoTime(0), PianoTime(240), Hand.LOWER))
        val again = bass(PianoNote(Pitch.of(48), PianoTime(0), PianoTime(192), Hand.LOWER), PianoNote(Pitch.of(48), PianoTime(192), PianoTime(48), Hand.LOWER))
        show(playing(held, pianoStep = null))
        val staff = compose.onNodeWithTag(PIANO_STAFF_TAG, useUnmergedTree = true)
        val tied = inkOf(staff.captureToImage().toPixelMap())
        state.value = playing(again, pianoStep = null)
        compose.waitForIdle()
        val struck = inkOf(staff.captureToImage().toPixelMap())
        assertTrue("the arc from the first head: $tied pixels of ink held, $struck struck again", tied > struck + 30)
    }

    /** How many of [pixels] are the staff's ink. */
    private fun inkOf(pixels: androidx.compose.ui.graphics.PixelMap): Int {
        var count = 0
        for (x in 0 until pixels.width) for (y in 0 until pixels.height) if (pixels[x, y].isNear(LightFluteColors.text, 0.2f)) count++
        return count
    }
}
