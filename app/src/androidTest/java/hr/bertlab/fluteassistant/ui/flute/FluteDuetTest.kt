// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.bertlab.fluteassistant.domain.edit.HoldLength
import hr.bertlab.fluteassistant.domain.edit.Part
import hr.bertlab.fluteassistant.domain.flute.Listening
import hr.bertlab.fluteassistant.domain.flute.StepMark
import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import hr.bertlab.fluteassistant.domain.perform.Performance
import hr.bertlab.fluteassistant.domain.score.Hand
import hr.bertlab.fluteassistant.domain.score.KeySignature
import hr.bertlab.fluteassistant.domain.score.Letter
import hr.bertlab.fluteassistant.domain.score.PianoNote
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.note
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.ui.common.LocaleProvider
import hr.bertlab.fluteassistant.ui.common.SidewaysHost
import hr.bertlab.fluteassistant.ui.common.change
import hr.bertlab.fluteassistant.ui.common.isNear
import hr.bertlab.fluteassistant.ui.common.needsDevice
import hr.bertlab.fluteassistant.ui.metronome.MetronomeUiState
import hr.bertlab.fluteassistant.ui.theme.DarkFluteColors
import hr.bertlab.fluteassistant.ui.theme.FluteAssistantTheme
import hr.bertlab.fluteassistant.ui.theme.FluteTheme
import hr.bertlab.fluteassistant.ui.theme.LightFluteColors
import hr.bertlab.fluteassistant.ui.theme.Sun
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Play of a tune with a piano (since 2026-12-08, spec `2026-12-08-flute-piano-design.md`, "Seeing it in Play"): two cards
 * until stage 3 of 2026-12-10, the first screen's page since, the flute's half over the piano's with the corner nap keys.
 */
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
            asleep = setOfNotNull(Part.FLUTE.takeIf { fluteAsleep }, Part.PIANO.takeIf { pianoAsleep }),
        )

    private fun content(): @Composable () -> Unit = {
        LocaleProvider(Locale.ENGLISH) {
            FluteContent(
                state = state.value.ticked().pianoOpened(),
                metronome = MetronomeUiState(config = MetronomeConfig(bpm = 100, timeSignature = state.value.score.time)),
                actions = FluteActions(onNap = { if (it == Part.FLUTE) fluteNaps++ else pianoNaps++ }, onStop = { stops++ }),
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
    fun a_tune_with_a_piano_plays_on_the_page_with_its_words_in_the_knobs_row() {
        // Since stage 3 (spec, "Play (upright)"): one page, its halves, the corner keys. Since 2026-12-11 the run's words
        // stand in the knob's and the tab's row, which are gone until Stop (they faded in their places from stage 3).
        show(playing(duet))
        compose.onNodeWithContentDescription("Flute").assertIsDisplayed()
        compose.onNodeWithContentDescription("Piano").assertIsDisplayed()
        compose.onNodeWithContentDescription("Speed", substring = true).assertDoesNotExist()
        compose.onNodeWithContentDescription(", tap to choose another", substring = true).assertDoesNotExist()
        // The piano's lines under the flute's part, and the piano's key on the band between them.
        val flute = bounds(FIRST_FLUTE_TAG)
        val lines = bounds(PIANO_STAFF_TAG)
        assertTrue("the piano's lines ${lines.top} are under the flute's part ${flute.bottom}", lines.top >= flute.bottom)
        val piano = compose.onNodeWithContentDescription("Piano").getUnclippedBoundsInRoot()
        val middle = (piano.top + piano.bottom) / 2
        assertTrue("the piano's key $piano has its middle between them", middle >= flute.bottom && middle <= lines.top)
        assertEquals("the piano's lines, a forced size's rounding aside", 150f, lines.height.value, 1f)
        // Through the count-in its words stand over the flute's part, in the knob's row; the band holds the divider alone.
        state.value = state.value.copy(playing = Playing(0, stone = 0), beatLead = 4)
        compose.waitForIdle()
        val words = compose.onNodeWithText("Get ready", substring = true).getUnclippedBoundsInRoot()
        assertTrue("the run's words $words stand over the flute's part ${bounds(FIRST_FLUTE_TAG)}", words.bottom <= bounds(FIRST_FLUTE_TAG).top)
        compose.onNodeWithTag(PAGE_DIVIDER_TAG, useUnmergedTree = true).assertExists()
    }

    @Test
    fun the_two_parts_lines_start_at_one_place() {
        show(playing(duet))
        val flute = bounds(FIRST_FLUTE_TAG)
        val piano = bounds(PIANO_STAFF_TAG)
        assertEquals(flute.left.value, piano.left.value, 0.5f)
        assertEquals(flute.right.value, piano.right.value, 0.5f)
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

    private lateinit var place: RowPlace
    private lateinit var scope: CoroutineScope

    private val writes = mutableListOf<Part>()

    /**
     * The page of [duet] alone in [shown] (Play by default), its parts [gutter] in, with its row's place and a scope kept here
     * to hold the row.
     */
    private fun showPage(gutter: Dp = 0.dp, shown: FluteUiState = playing(duet)) {
        compose.setContent {
            LocaleProvider(Locale.ENGLISH) {
                place = rememberRowPlace()
                scope = rememberCoroutineScope()
                FlutePage(
                    shown.ticked().pianoOpened(), 1f, place,
                    FluteActions(onNap = { if (it == Part.FLUTE) fluteNaps++ else pianoNaps++ }, onWriteOpen = { writes += it }),
                    wordsRow = false, // a duet's page keeps none
                    modifier = Modifier.requiredSize(400.dp, 500.dp),
                    gutter = gutter,
                )
            }
        }
    }

    /** The row held in a slide, as the walking animal holds it through each hop (`walkWithStaff`), until the job ends. */
    private fun slide(): Job {
        val job = scope.launch { place.list.scroll { awaitCancellation() } }
        compose.waitForIdle()
        assertTrue("the row slides", place.list.isScrollInProgress)
        return job
    }

    /**
     * 2026-12-12, the user: the key "is often unresponsive during the play". On each click the row slides under the animal
     * for the hop's time, and the page's swipe, handed the row itself, took a finger's down in that time to stop the slide,
     * before a key on the page saw one: the tap was lost, and taken as a drag of the row.
     */
    private fun assertTheKeysTakeTapsInASlide() {
        for (name in listOf("Flute", "Piano")) {
            val slide = slide()
            compose.onNodeWithContentDescription(name).performClick()
            compose.waitForIdle()
            assertTrue("a tap on the $name key leaves the row its slide", slide.isActive)
            slide.cancel()
        }
        assertEquals("the flute's key in a slide", 1, fluteNaps)
        assertEquals("the piano's key in a slide", 1, pianoNaps)
    }

    @Test
    fun a_nap_key_takes_a_tap_while_the_row_slides() {
        showPage(0.dp)
        assertTheKeysTakeTapsInASlide()
    }

    @Test
    fun a_nap_key_in_the_sideways_gutter_takes_a_tap_while_the_row_slides() {
        showPage(PageGeometry.GUTTER.dp)
        assertTheKeysTakeTapsInASlide()
    }

    @Test
    fun a_swipe_on_the_page_still_takes_the_row_from_a_slide() {
        // A finger on the page takes the row from the animal's slide as before, once it moves: on the piano's half, which
        // has no swipe of its own.
        showPage(0.dp)
        val slide = slide()
        compose.onNodeWithTag(PIANO_STAFF_TAG, useUnmergedTree = true).performTouchInput { swipeLeft() }
        compose.waitForIdle()
        assertTrue("the swipe took the row", slide.isCancelled)
    }

    @Test
    fun at_rest_a_tap_on_the_page_stops_the_rows_fling_and_opens_nothing() {
        // At rest a fling of the row (begun on it) is stopped by the next finger on the page, as Compose stops a moving
        // scrollable, and that tap opens no writing: the page's own hold on the row hides its moves in Play alone.
        showPage(shown = FluteUiState(score = duet))
        val fling = slide()
        compose.onNodeWithTag(PIANO_STAFF_TAG, useUnmergedTree = true).performClick()
        compose.waitForIdle()
        assertTrue("the tap stopped the row", fling.isCancelled)
        assertEquals("nothing opened", emptyList<Part>(), writes)
    }

    @Test
    fun a_nap_key_takes_a_tap_just_outside_its_drawn_edge() {
        // 40 dp drawn, 48 to the touch ([CORNER_KEY]): a tap 2 dp outside each drawn edge is the key's.
        show(playing(duet))
        for ((name, naps) in listOf<Pair<String, () -> Int>>("Flute" to { fluteNaps }, "Piano" to { pianoNaps })) {
            val key = compose.onNodeWithContentDescription(name).getUnclippedBoundsInRoot()
            val middleX = (key.left + key.right) / 2
            val middleY = (key.top + key.bottom) / 2
            val outside = mapOf(
                "left" to DpOffset(key.left - 2.dp, middleY),
                "right" to DpOffset(key.right + 2.dp, middleY),
                "top" to DpOffset(middleX, key.top - 2.dp),
                "bottom" to DpOffset(middleX, key.bottom + 2.dp),
            )
            for ((edge, at) in outside) {
                val before = naps()
                compose.onRoot().performTouchInput { click(Offset(at.x.toPx(), at.y.toPx())) }
                assertEquals("a tap 2 dp past the $name key's $edge edge", before + 1, naps())
            }
        }
    }

    /**
     * The two corner keys alone on the card, each with room round it (since stage 3 of 2026-12-10, plan Task 8): the flute's
     * awake as [fluteAwake] says and the piano's as [pianoAwake], by night while [night]; flat pictures if not [keys].
     */
    private fun showCorners(
        fluteAwake: MutableState<Boolean> = mutableStateOf(true),
        pianoAwake: MutableState<Boolean> = mutableStateOf(true),
        night: MutableState<Boolean> = mutableStateOf(false),
        keys: Boolean = true,
    ) {
        compose.setContent {
            LocaleProvider(Locale.ENGLISH) {
                val corners: @Composable () -> Unit = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(48.dp),
                        modifier = Modifier.background(FluteTheme.colors.card).padding(24.dp),
                    ) {
                        PartCorner(Part.FLUTE, awake = fluteAwake.value, onNap = if (keys) ({ fluteNaps++ }) else null)
                        PartCorner(Part.PIANO, awake = pianoAwake.value, onNap = if (keys) ({ pianoNaps++ }) else null)
                    }
                }
                // Inside the provider's own theme, which follows the phone (memory: pixel test traps).
                if (night.value) FluteAssistantTheme(darkTheme = true) { corners() } else corners()
            }
        }
    }

    @Test
    fun a_tap_on_a_corner_key_calls_its_nap_and_an_asleep_one_says_it_is_off() {
        showCorners(pianoAwake = mutableStateOf(false))
        compose.onNodeWithContentDescription("Flute").assertIsOn()
        compose.onNodeWithContentDescription("Piano").assertIsOff()
        for (name in listOf("Flute", "Piano")) {
            val role = compose.onNodeWithContentDescription(name).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Role)
            assertEquals("$name is a switch", androidx.compose.ui.semantics.Role.Switch, role)
        }
        compose.onNodeWithContentDescription("Flute").performClick()
        assertEquals(1, fluteNaps)
        compose.onNodeWithContentDescription("Piano").performClick()
        assertEquals(1, pianoNaps)
        // 40 dp drawn, 48 to the touch: a tap 3 dp left of the flute key's edge still reaches it.
        val key = bounds(FLUTE_CORNER_TAG)
        assertEquals(40f, key.width.value, 0.5f)
        assertEquals(40f, key.height.value, 0.5f)
        compose.onNodeWithContentDescription("Flute").performTouchInput {
            click(Offset(-3.dp.toPx(), height / 2f))
        }
        assertEquals("a tap just outside the drawn key", 2, fluteNaps)
    }

    @Test
    fun a_flat_corner_picture_says_nothing_and_never_sleeps() {
        // At rest the corners are pictures, not keys, and always awake (since 2026-12-12, the user: "first view can't show
        // disabled state"; a part napped in Play showed its 💤 there from stage 3 until then).
        showCorners(pianoAwake = mutableStateOf(false), fluteAwake = mutableStateOf(false), keys = false)
        compose.onNodeWithContentDescription("Flute").assertDoesNotExist()
        compose.onNodeWithContentDescription("Piano").assertDoesNotExist()
        compose.onAllNodesWithTag(CORNER_SLEEP_TAG, useUnmergedTree = true).assertCountEquals(0)
        assertEquals(32f, bounds(PIANO_CORNER_TAG).width.value, 0.5f)
    }

    /** What a key shows: its fill under its top edge, the 💤's pixels over its top right, its picture's darkest and brightest. */
    private class KeyLook(val fill: Color, val sleep: Int, val darkest: Float, val brightest: Float)

    /** The look of the key tagged [tag] on a card of color [card], read from the whole screen (memory: pixel test traps). */
    private fun keyLook(tag: String, card: Color): KeyLook {
        val key = bounds(tag)
        val screen = compose.onRoot().captureToImage().toPixelMap()
        val density = compose.density.density
        fun px(dp: Dp) = (dp.value * density).toInt()
        val fill = screen[px(key.left + key.width / 2), px(key.top + 6.dp)]
        var sleep = 0
        for (x in px(key.right - 16.dp) until px(key.right + 8.dp)) {
            for (y in px(key.top - 14.dp) until px(key.top - 1.dp)) {
                if (!screen[x, y].isNear(card, 0.06f)) sleep++
            }
        }
        var darkest = 1f
        var brightest = 0f
        for (x in px(key.left + 8.dp) until px(key.right - 8.dp)) {
            for (y in px(key.top + 12.dp) until px(key.bottom - 12.dp)) {
                val luminance = screen[x, y].luminance()
                darkest = minOf(darkest, luminance)
                brightest = maxOf(brightest, luminance)
            }
        }
        return KeyLook(fill, sleep, darkest, brightest)
    }

    @Test
    fun the_nap_keys_look_by_day_and_by_night_awake_and_asleep() {
        needsDevice()
        val awake = mutableStateOf(true)
        val night = mutableStateOf(false)
        showCorners(fluteAwake = awake, night = night)
        for (dark in listOf(false, true)) {
            for (on in listOf(true, false)) {
                compose.change {
                    night.value = dark
                    awake.value = on
                }
                val colors = if (dark) DarkFluteColors else LightFluteColors
                val look = keyLook(FLUTE_CORNER_TAG, colors.card)
                val what = "${if (dark) "night" else "day"}, ${if (on) "awake" else "asleep"}"
                // White in both themes awake, as Play's picture keys were; the track's gray asleep.
                assertTrue("$what: the fill ${look.fill}", look.fill.isNear(if (on) Color.White else colors.track, 0.04f))
                if (on) assertEquals("$what: no 💤", 0, look.sleep) else assertTrue("$what: a 💤 at the top right, ${look.sleep} px", look.sleep > 40)
                // The picture at full strength awake and at 0.45 asleep: its ink faded by day, its white dimmed by night.
                if (!dark) {
                    if (on) assertTrue("$what: ink ${look.darkest}", look.darkest < 0.1f) else assertTrue("$what: faded ink ${look.darkest}", look.darkest > 0.25f)
                } else if (!on) {
                    assertTrue("$what: dimmed white ${look.brightest}", look.brightest < 0.5f)
                }
            }
        }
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
        // Of the piano a screen reader finds its key and nothing else: its half opens no writing in Play (since stage 3).
        compose.onAllNodesWithContentDescription("Piano").assertCountEquals(1)
        compose.onNodeWithContentDescription("Write the piano").assertDoesNotExist()
    }

    @Test
    fun a_tune_with_no_piano_and_Listen_to_me_with_one_show_no_piano() {
        show(playing(flute))
        compose.onNodeWithTag(PIANO_STAFF_TAG).assertDoesNotExist()
        compose.onNodeWithContentDescription("Piano").assertDoesNotExist()
        compose.onNodeWithContentDescription("Speed", substring = true).assertDoesNotExist()
        state.value = FluteUiState(score = duet, listening = Listening(index = 0))
        compose.onNodeWithTag(PIANO_STAFF_TAG).assertDoesNotExist()
        compose.onNodeWithContentDescription("Flute").assertDoesNotExist()
        compose.onNodeWithContentDescription("Speed", substring = true).assertDoesNotExist()
    }

    /**
     * Upright a duet keeps its names in Play and has no marks row, at rest or in Play (since 2026-12-11, the user: "give it to
     * music"): the marks stand on Listen to me's page alone, which shows no piano. The flute's part is the page's, worked out
     * with no marks row.
     */
    @Test
    fun upright_a_duet_keeps_its_names_and_has_no_marks_row() {
        show(FluteUiState(score = duet))
        compose.onAllNodesWithTag(MARK_ROW_TAG, useUnmergedTree = true).assertCountEquals(0)
        val inner = PageGeometry.pageInner(653f)
        val s = PageGeometry.scale(inner, 0f, 0f, PianoGeometry.CARD)
        assertEquals(
            "the flute's part, a forced size's rounding aside",
            PageGeometry.flute(s, 0f, 0f, namesRow = true, marksRow = false),
            bounds(FIRST_FLUTE_TAG).height.value,
            1f,
        )
        assertEquals("tuneStaffHeight says the same", PageGeometry.flute(s, 0f, 0f, namesRow = true, marksRow = false), tuneStaffHeight(s, marksRow = false).value, 0.001f)
        state.value = playing(duet)
        compose.waitForIdle()
        assertTrue("the names are drawn in Play", compose.onAllNodesWithTag(NAME_TAG, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
        compose.onAllNodesWithTag(MARK_ROW_TAG, useUnmergedTree = true).assertCountEquals(0)
    }

    /**
     * Listen to me of a tune with a piano runs on a flute-only page (Review focus 5 of the last run), so it keeps its marks
     * row: in the run and on the ended run's screen, where its marks stand until Stop.
     */
    @Test
    fun listen_to_me_of_a_duet_tune_keeps_its_marks_row() {
        show(FluteUiState(score = duet, listening = Listening(index = 1), marks = mapOf(0 to StepMark.FIRST_TRY)))
        compose.onNodeWithTag(PIANO_STAFF_TAG).assertDoesNotExist()
        assertTrue("a marks row under the steps", compose.onAllNodesWithTag(MARK_ROW_TAG, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
        compose.onNodeWithContentDescription("G4, 1 beat, got it").assertExists()
        assertEquals(
            "the flute alone's part, with its marks row",
            tuneStaffHeight(PageGeometry.scale(PageGeometry.pageInner(653f), 0f, 0f, piano = null)).value,
            bounds(FIRST_FLUTE_TAG).height.value,
            1f,
        )
        state.value = FluteUiState(
            score = duet,
            listening = Listening(index = 5, finishing = true, ended = true),
            marks = (0..5).associateWith { StepMark.FIRST_TRY },
        )
        compose.waitForIdle()
        compose.onNodeWithTag(PIANO_STAFF_TAG).assertDoesNotExist()
        assertTrue("the ended screen's marks row", compose.onAllNodesWithTag(MARK_ROW_TAG, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
        compose.onAllNodesWithContentDescription("got it", substring = true).fetchSemanticsNodes().let { assertTrue("its marks: ${it.size}", it.isNotEmpty()) }
    }

    @Test
    fun on_its_side_play_shows_both_parts_on_the_page_with_their_nap_keys_on_it() {
        // Stage 5 (2026-12-11): the first screen on its side, the piano's lines in the card (the picture keys over Stop and
        // no piano before), each nap key at its part's left.
        state = mutableStateOf(playing(duet))
        val screen = content()
        compose.setContent { SidewaysHost(width = 915, height = 411, content = screen) }
        val page = compose.onNodeWithTag(FLUTE_PAGE_TAG).getUnclippedBoundsInRoot()
        val lines = compose.onNodeWithTag(PIANO_STAFF_TAG).getUnclippedBoundsInRoot()
        assertTrue("the piano's lines $lines in the page $page", lines.top >= page.top && lines.bottom <= page.bottom)
        val stop = compose.onNodeWithText("Stop").getUnclippedBoundsInRoot()
        for (name in listOf("Flute", "Piano")) {
            val key = compose.onNodeWithContentDescription(name).getUnclippedBoundsInRoot()
            assertTrue("$name's key $key in the page $page", key.left >= page.left && key.right <= page.right && key.bottom <= page.bottom)
            assertTrue("$name's key left of Stop $stop", key.right < stop.left)
        }
    }

    /**
     * At 412 x 653 everything fits; at 360 x 602 at twice the text a plain duet fits too since its marks row went to the music
     * (2026-12-11: drawn at 0.83, where it scrolled at 0.8 with the row), and a duet up to c⁴ scrolls to Stop.
     */
    @Test
    fun everything_fits_at_412_by_653_and_at_360_by_602_at_twice_the_text_where_a_duet_to_c4_scrolls_to_Stop() {
        show(playing(duet), Frame(412, 653))
        val lines = bounds(PIANO_STAFF_TAG)
        val stop = compose.onNodeWithText("Stop").getUnclippedBoundsInRoot()
        assertTrue("Stop ${stop.bottom} is on the tab", stop.bottom <= 653.dp)
        assertTrue("Stop is under the piano's lines", stop.top >= lines.bottom)
        // The flute's part is the page's (since stage 3): the size it has at rest, never under the page's least.
        val part = bounds(FIRST_FLUTE_TAG)
        assertTrue("the flute's part is ${part.height} tall", part.height.value >= StaffGeometry.totalHeight(namesRow = true, marksRow = false) * PageGeometry.LEAST_SCALE - 0.5f)
        frame.value = Frame(360, 602, fontScale = 2f)
        compose.waitForIdle()
        assertTrue("a plain duet's Stop is on the tab", compose.onNodeWithText("Stop").getUnclippedBoundsInRoot().bottom <= 602.dp + 0.5.dp)
        state.value = playing(score(listOf(note(67, HoldLength.QUARTER), note(96, HoldLength.QUARTER))).copy(piano = duet.piano))
        compose.onNodeWithText("Stop").performScrollTo().assertIsDisplayed()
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
        fun picture(score: Score): androidx.compose.ui.graphics.PixelMap {
            state.value = playing(score, pianoStep = null)
            compose.waitForIdle()
            return staff.captureToImage().toPixelMap()
        }
        val pictures = listOf(
            picture(inD.copy(piano = piano(66))), picture(duet.copy(piano = piano(66))),
            picture(duet.copy(piano = piano(65))), picture(inD.copy(piano = piano(65))),
        )
        // The first bar alone, the same columns in all four: the key's room on the flute's staff moves the piano's places with
        // the flute's, about 50 px, and each bar line then stands on another fraction of a pixel, whose edge changes the ink
        // by up to its height (stage 5's smaller page moved the fraction, and three bar lines made 503 pixels of it).
        val until = pictures.minOf { firstBarLine(it) } - 2
        val (sharpInD, sharpInC, naturalInC, naturalInD) = pictures.map { inkOf(it, until) }
        // One sign's ink, F♯ less F on the same place. A key signature of two sharps would add two of it; a move by a half
        // pixel (20 dp at 2.625 px a dp) changes the drawing's edges by about a fifth of a sign (75 of 370 pixels on the
        // emulator, stage 3), so the two keys are held within half a sign.
        val sign = sharpInC - naturalInC
        assertTrue("a sign is ink: F♯ $sharpInC pixels, F $naturalInC", sign > 60)
        assertTrue("under D as under C: $sharpInD pixels of ink, $sharpInC, a sign $sign", abs(sharpInD - sharpInC) < sign / 2)
        assertTrue("F♯ carries its sign in D: $sharpInD pixels of ink, F $naturalInD, a sign $sign", sharpInD > naturalInD + sign / 2)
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

    // ---- The piano's lit step in Play (since 2026-12-15, spec `2026-12-15-piano-caret-design.md`, "Play's piano step") ----

    /** The piano's lines as pixels, and how many pixels a dp is. */
    private fun pianoShot(): Pair<androidx.compose.ui.graphics.PixelMap, Float> {
        val pixels = compose.onNodeWithTag(PIANO_STAFF_TAG, useUnmergedTree = true).captureToImage().toPixelMap()
        return pixels to pixels.width / bounds(PIANO_STAFF_TAG).width.value
    }

    /** The middle rows of the ten lines, read down a column at the picture's right edge, where only the lines stand. */
    private fun lineRows(pixels: androidx.compose.ui.graphics.PixelMap): List<Float> {
        val x = pixels.width - 3
        val rows = mutableListOf<Float>()
        var from = -1
        for (y in 0..pixels.height) {
            val ink = y < pixels.height && pixels[x, y].isNear(LightFluteColors.text, 0.2f)
            if (ink && from < 0) from = y
            if (!ink && from >= 0) {
                rows += (from + y - 1) / 2f
                from = -1
            }
        }
        return rows
    }

    /** The box of the pixels near [color] (left, top, right, bottom, each pixel inclusive) and how many there are. */
    private class Found(val count: Int, val left: Int, val top: Int, val right: Int, val bottom: Int)

    private fun find(pixels: androidx.compose.ui.graphics.PixelMap, color: Color, tolerance: Float = 0.03f): Found {
        var count = 0
        var left = Int.MAX_VALUE
        var top = Int.MAX_VALUE
        var right = -1
        var bottom = -1
        for (x in 0 until pixels.width) {
            for (y in 0 until pixels.height) {
                if (!pixels[x, y].isNear(color, tolerance)) continue
                count++
                left = minOf(left, x)
                top = minOf(top, y)
                right = maxOf(right, x)
                bottom = maxOf(bottom, y)
            }
        }
        return Found(count, left, top, right, bottom)
    }

    private fun hex(color: Color) = "#%06X".format(color.toArgb() and 0xFFFFFF)

    /**
     * In Play, while the piano is awake, its lit step stands on the lit rectangle, as the flute's playing note does, and the
     * thin yellow ring round its heads is gone: from 1.5 line gaps over the upper staff's top line to 1.5 under the lower's
     * bottom line, a quarter's room wide under a quarter of the flute (centered on its head, as the flute's own), the
     * staves' lines and the heads drawn over it in their letters' colors.
     */
    @Test
    fun in_Play_the_pianos_step_stands_on_the_lit_rectangle_with_no_ring() {
        needsDevice()
        show(playing(duet))
        val (pixels, k) = pianoShot()
        val lines = lineRows(pixels)
        assertEquals("the ten lines of the two staves, read at the right edge", 10, lines.size)
        val g = (lines[4] - lines[0]) / 4
        val band = LightFluteColors.litBand
        val lit = find(pixels, band)
        assertTrue("the step stands on the lit rectangle (${hex(band)}): ${lit.count} pixels of it", lit.count > 500)
        assertEquals("its top, 1.5 line gaps over the upper staff's top line", lines[0] - 1.5f * g, lit.top.toFloat(), 2f)
        assertEquals("its foot, 1.5 line gaps under the lower staff's bottom line", lines[9] + 1.5f * g, lit.bottom.toFloat(), 2f)
        // E4's head, in its letter's color, on the upper staff's bottom line: the rectangle is centered on it, a quarter's room.
        val gold = LightFluteColors.litNote[Letter.E.ordinal]
        val head = find(pixels, gold, 0.05f)
        assertTrue("E4's head keeps its letter's color (${hex(gold)}): ${head.count} pixels", head.count > 50)
        val center = (head.left + head.right) / 2f
        assertEquals("centered on the head: ${center - lit.left} px to its left edge, ${lit.right - center} to its right", center - lit.left, lit.right - center, 2f * k)
        val scale = PageGeometry.scale(PageGeometry.pageInner(653f), 0f, 0f, PianoGeometry.CARD)
        assertEquals("a quarter's room wide, as the flute's note over it", StaffGeometry.BEAT_WIDTH * scale * k, (lit.right - lit.left + 1).toFloat(), 3f * k)
        // Between the staves, just left of the head (past it, the head's own stem is further right): lit, as the flute's room is.
        val between = ((lines[4] + lines[5]) / 2).toInt()
        val left = pixels[(center - 8 * k).toInt(), between]
        assertTrue("lit just left of the head: ${hex(left)}, the rectangle ${hex(band)}", left.isNear(band))
        // No ring: it ran a space (0.95) round the head's middle, 2 dp wide; its point 30 degrees up and right of the middle.
        val cy = (head.top + head.bottom) / 2f
        val ring = pixels[(center + 0.82f * g).toInt(), (cy - 0.475f * g).toInt()]
        assertTrue("the ring's place reads the rectangle: ${hex(ring)}, not ${hex(Sun)}", ring.isNear(band))
        val yellow = find(pixels, Sun, 0.06f)
        assertEquals("no pixel of the ring's yellow (${hex(Sun)}) on the lines", 0, yellow.count)
    }

    /**
     * A step that ends at a bar line stops where the flute's room does, as the flute's rectangle does: the bar line, a room of its
     * own between steps (10 dp, the line in its middle), is outside it, and so is the next step's, which begins after it.
     */
    @Test
    fun a_lit_step_that_ends_at_a_bar_line_stops_before_it() {
        needsDevice()
        show(playing(duet, pianoStep = 3))
        val (pixels, k) = pianoShot()
        val band = LightFluteColors.litBand
        val lit = find(pixels, band)
        assertTrue("the fourth step stands on the lit rectangle (${hex(band)}): ${lit.count} pixels", lit.count > 500)
        val bar = firstBarLine(pixels)
        val scale = PageGeometry.scale(PageGeometry.pageInner(653f), 0f, 0f, PianoGeometry.CARD)
        assertEquals(
            "the bar line (column $bar) stands half the bar's room past the rectangle's right edge ${lit.right}",
            StaffGeometry.BAR_SLOT / 2 * scale * k, bar - (lit.right + 1).toFloat(), 2f * k,
        )
        // The next step, lit, begins after the line by as much.
        state.value = playing(duet, pianoStep = 4)
        compose.waitForIdle()
        val next = find(pianoShot().first, band)
        assertTrue("the fifth step stands on the lit rectangle: ${next.count} pixels", next.count > 500)
        assertEquals(
            "the rectangle begins half the bar's room after the line (column $bar), at ${next.left}",
            StaffGeometry.BAR_SLOT / 2 * scale * k, next.left - bar.toFloat(), 2f * k,
        )
    }

    /**
     * A lit silence is lit across its room, as the flute's rest is. A step the page leaves out (its moment less than 12 dp
     * from another of its hand, the weaker one's heads not drawn) lights nothing, as it showed nothing before. A step whose
     * room is narrower than its heads is lit as wide as they are, centered on them.
     */
    @Test
    fun a_lit_piano_silence_is_lit_too_and_a_step_the_page_leaves_out_lights_nothing() {
        needsDevice()
        val q = PianoTime.PER_QUARTER
        fun note(midi: Int, start: Int, length: Int) =
            PianoNote(Pitch.of(midi), PianoTime(start), PianoTime(length), if (midi >= 60) Hand.UPPER else Hand.LOWER)
        // Beat 1 silent; a sixteenth's chord of C4 and E4 on beat 2 and D4 right after it (7 dp on: left out); E4, F4 on beats 3, 4.
        val tune = duet.copy(
            piano = PianoPart.of(listOf(note(60, q, 12), note(64, q, 12), note(62, q + 12, q - 12), note(64, 2 * q, q), note(65, 3 * q, q))),
        )
        val steps = tune.piano.steps
        assertEquals("a silence, the chord, D4, E4, F4", listOf(0, 2, 1, 1, 1), steps.map { it.notes.size })
        val band = LightFluteColors.litBand
        val scale = PageGeometry.scale(PageGeometry.pageInner(653f), 0f, 0f, PianoGeometry.CARD)
        show(playing(tune, pianoStep = 0))
        val (silence, k) = pianoShot()
        val lines = lineRows(silence)
        assertEquals(10, lines.size)
        val g = (lines[4] - lines[0]) / 4
        val room = find(silence, band)
        assertTrue("the silence stands on the lit rectangle (${hex(band)}): ${room.count} pixels of it", room.count > 500)
        assertEquals("a quarter's room wide, the flute's first note's", StaffGeometry.BEAT_WIDTH * scale * k, (room.right - room.left + 1).toFloat(), 3f * k)
        assertEquals("its top", lines[0] - 1.5f * g, room.top.toFloat(), 2f)
        assertEquals("its foot", lines[9] + 1.5f * g, room.bottom.toFloat(), 2f)
        // The step the page leaves out lights nothing: no pixel of the rectangle anywhere.
        state.value = playing(tune, pianoStep = 2)
        compose.waitForIdle()
        val none = find(pianoShot().first, band)
        assertEquals("D4 is left out of the page: nothing is lit, ${none.count} pixels of ${hex(band)}", 0, none.count)
        // The chord's room is a sixteenth of a quarter, 7 dp: narrower than its heads, so the rectangle is as wide as they are.
        state.value = playing(tune, pianoStep = 1)
        compose.waitForIdle()
        val (chord, _) = pianoShot()
        val lit = find(chord, band)
        assertTrue("the chord stands on the lit rectangle: ${lit.count} pixels of ${hex(band)}", lit.count > 300)
        val gold = LightFluteColors.litNote[Letter.E.ordinal]
        val head = find(chord, gold, 0.05f)
        assertTrue("E4's head in its letter's color: ${head.count} pixels", head.count > 50)
        assertTrue("the rectangle ${lit.left}..${lit.right} holds the head ${head.left}..${head.right}", lit.left <= head.left && lit.right >= head.right)
        val center = (head.left + head.right) / 2f
        assertEquals("centered on the head: ${center - lit.left} px to its left edge, ${lit.right - center} to its right", center - lit.left, lit.right - center, 2f * k)
        assertTrue("as wide as the head, not the room's 7 dp: ${lit.right - lit.left + 1} px", lit.right - lit.left + 1 >= head.right - head.left + 1)
    }

    /**
     * A piano that sleeps lights nothing, whatever step the run says it is on: its lines look as with no step lit at all. (Awake,
     * the same state lights its step: the control that tells the pixels are read.)
     */
    @Test
    fun a_sleeping_piano_lights_nothing() {
        val band = LightFluteColors.litBand
        show(playing(duet, pianoStep = 0))
        val awake = find(pianoShot().first, band)
        assertTrue("awake, its step stands on the lit rectangle (${hex(band)}): ${awake.count} pixels", awake.count > 500)
        state.value = playing(duet, pianoStep = 0, pianoAsleep = true)
        compose.waitForIdle()
        val asleep = pianoShot().first
        state.value = playing(duet, pianoStep = null, pianoAsleep = true)
        compose.waitForIdle()
        val unlit = pianoShot().first
        var different = 0
        for (x in 0 until asleep.width) for (y in 0 until asleep.height) if (asleep[x, y] != unlit[x, y]) different++
        assertEquals("asleep, the lines are the same with or without a step run on", 0, different)
    }

    /** How many of [pixels] are the staff's ink. */
    private fun inkOf(pixels: androidx.compose.ui.graphics.PixelMap, until: Int = pixels.width): Int {
        var count = 0
        for (x in 0 until until) for (y in 0 until pixels.height) if (pixels[x, y].isNear(LightFluteColors.text, 0.2f)) count++
        return count
    }

    /**
     * The piano's first bar line in [pixels]: the first column past the system's start line whose ink runs down most of the
     * picture (both staves; a clef or a stem is far shorter).
     */
    private fun firstBarLine(pixels: androidx.compose.ui.graphics.PixelMap): Int {
        val start = pixels.width / 50
        return (start until pixels.width).first { x ->
            (0 until pixels.height).count { y -> pixels[x, y].isNear(LightFluteColors.text, 0.2f) } > pixels.height * 3 / 5
        }
    }
}
