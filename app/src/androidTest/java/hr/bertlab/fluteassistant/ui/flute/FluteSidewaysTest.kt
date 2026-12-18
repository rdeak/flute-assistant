// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import android.content.res.Configuration
import android.content.res.Resources
import android.os.LocaleList
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasParent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.Hand
import hr.bertlab.fluteassistant.domain.score.PianoNote
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Pitch as NotePitch
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.domain.score.Letter
import hr.bertlab.fluteassistant.ui.common.BIG_ACTION_DEPTH
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import hr.bertlab.fluteassistant.ui.common.StageCorner
import hr.bertlab.fluteassistant.ui.common.WordFloor
import hr.bertlab.fluteassistant.ui.common.isInside
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.edit.HoldLength
import hr.bertlab.fluteassistant.domain.edit.Part
import hr.bertlab.fluteassistant.domain.flute.Listening
import hr.bertlab.fluteassistant.domain.flute.Often
import hr.bertlab.fluteassistant.domain.flute.Pitch
import hr.bertlab.fluteassistant.domain.flute.Refusal
import hr.bertlab.fluteassistant.domain.flute.StepMark
import hr.bertlab.fluteassistant.domain.flute.WrongNote
import hr.bertlab.fluteassistant.domain.listen.Hearing
import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.perform.Place
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.KeySignature
import hr.bertlab.fluteassistant.domain.score.note
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.ui.APP_LOCALES
import hr.bertlab.fluteassistant.ui.common.KEY_HEIGHT
import hr.bertlab.fluteassistant.ui.common.KEY_DEPTH
import hr.bertlab.fluteassistant.ui.common.LocaleProvider
import hr.bertlab.fluteassistant.ui.common.Phone
import hr.bertlab.fluteassistant.ui.common.SidewaysGeometry
import hr.bertlab.fluteassistant.ui.common.SidewaysHost
import hr.bertlab.fluteassistant.ui.common.assertAnnounced
import hr.bertlab.fluteassistant.ui.common.assertInside
import hr.bertlab.fluteassistant.ui.common.assertNear
import hr.bertlab.fluteassistant.ui.common.assertNearBySize
import hr.bertlab.fluteassistant.ui.common.assertWhole
import hr.bertlab.fluteassistant.ui.common.assertWholeShadowUnder
import hr.bertlab.fluteassistant.ui.common.assertWholeWords
import hr.bertlab.fluteassistant.ui.common.bounds
import hr.bertlab.fluteassistant.ui.common.height
import hr.bertlab.fluteassistant.ui.common.labelRes
import hr.bertlab.fluteassistant.ui.common.layoutOf
import hr.bertlab.fluteassistant.ui.common.needsDevice
import hr.bertlab.fluteassistant.ui.common.noteLabel
import hr.bertlab.fluteassistant.ui.common.width
import hr.bertlab.fluteassistant.ui.metronome.MetronomeUiState
import java.util.Locale
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The flute on a phone on its side: writing with the keys beside the staff, a tune running with the
 * staff at stand size and Stop low on the right, and the speed panel. Upright is `FluteScreenTest`'s.
 * The sizes are compared with the room rather than asked of `assertIsDisplayed`, as `SidewaysHost`
 * forces its size through the density and what spills past it is still on the emulator's screen.
 */
@RunWith(AndroidJUnit4::class)
class FluteSidewaysTest {

    @get:Rule
    val compose = createComposeRule()

    private lateinit var state: MutableState<FluteUiState>
    private lateinit var metronome: MutableState<MetronomeUiState>
    private var phone by mutableStateOf(Phone(915, 411))
    private var sideways by mutableStateOf(true)
    private var language by mutableStateOf(Locale.ENGLISH)
    private val pressed = mutableListOf<Int>()
    private val released = mutableListOf<Int>()
    private val restEvents = mutableListOf<String>()
    private var playToggles = 0
    private var yourTurns = 0
    private var stops = 0
    private var micDismissals = 0
    private var speedOpens = 0
    private var speedDones = 0
    private lateinit var shown: ShownView
    private var chosenSignature: TimeSignature? = null
    private var slotOpens = 0
    private var loadOpens = 0
    private var refusedSeen = 0

    private val Phone.keysWidth: Float get() = SidewaysGeometry.keysWidth(contentWidth)
    private val Phone.keyGap: Float get() = SidewaysGeometry.keyGap(contentWidth)
    /** Writing's card and its keys' column on its side (stage 5): under the row, down to the margin. */
    private val Phone.writingCard: Float get() = height - 2 * SidewaysGeometry.MARGIN - PageGeometry.ROW
    /** The letter keys take what the pills (48) and the tools (58) leave in the column, as upright. */
    private val Phone.letterHeight: Float get() = writingCard - (WritingKeysGeometry.leastHeight - KEY_HEIGHT)
    private val Phone.keyWidth: Float get() = (keysWidth - 6 * keyGap) / 7
    private val Phone.toolWidth: Float get() = WritingKeysGeometry.toolWidth(keysWidth, keyGap, WritingKeysGeometry.TOOL_MAX_WIDTH)

    /** [FluteScreenTest]'s `show`, inside a phone on its side. */
    private fun show(initial: FluteUiState, locale: Locale = Locale.ENGLISH, fontScale: Float = 1f, view: FluteView = FluteView.WRITING) {
        state = mutableStateOf(initial)
        // The writing screen by default, where these tests hold their keys through a turn (since 2026-12-10); on its side the
        // first screen since stage 5 (2026-12-11) for the tests of Play, Listen to me and a run.
        shown = ShownView(view)
        metronome = mutableStateOf(MetronomeUiState(config = MetronomeConfig(bpm = 120)))
        language = locale
        compose.setContent {
            LocaleProvider(language) {
                SidewaysHost(width = phone.width, height = phone.height, fontScale = fontScale, sideways = sideways) {
                    FluteContent(
                        state = shown.of(state.value.ticked()).pianoOpened(),
                        metronome = metronome.value,
                        actions = FluteActions(
                            onKeyPressed = { pressed += it },
                            onKeyReleased = { released += it },
                            onRestPressed = { restEvents += "press" },
                            onRestReleased = { restEvents += "release" },
                            onTogglePlayback = { playToggles++ },
                            onBpmChange = { bpm -> metronome.value = metronome.value.copy(config = metronome.value.config.withBpm(bpm)) },
                            onTimeSignatureChange = { chosenSignature = it },
                            // As the view model: the speed panel is a screen of its own (since 2026-12-10).
                            onSpeedOpen = {
                                speedOpens++
                                shown.view = FluteView.SPEED
                            },
                            onSpeedDone = {
                                speedDones++
                                shown.view = FluteView.FIRST
                            },
                            onSlotsOpen = { slotOpens++ },
                            onLoadOpen = { loadOpens++ },
                            // ✓ OK and Back on writing go to the first screen, as the view model does (stage 5 on its side).
                            onWriteDone = { shown.view = FluteView.FIRST },
                            onRefusedSeen = {
                                refusedSeen++
                                state.value = state.value.copy(refused = null)
                            },
                            onYourTurn = { yourTurns++ },
                            onStop = { stops++ },
                            onMicDismiss = { micDismissals++ },
                        ),
                    )
                }
            }
        }
    }

    private fun on(each: Phone) {
        compose.runOnIdle { phone = each }
        compose.waitForIdle()
    }

    /** The phone's language changes under the one composition, as a loop over the app's languages needs (`setContent` runs once a test). */
    private fun inLanguage(each: Locale) {
        compose.runOnIdle { language = each }
        compose.waitForIdle()
    }

    /** The words of [locale]'s own resources: what the screen shows when the phone speaks it. */
    private fun resources(locale: Locale): Resources {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        return base.createConfigurationContext(Configuration(base.resources.configuration).apply { setLocales(LocaleList(locale)) }).resources
    }

    /** What [locale] says of [id], a string with one `%1$s`, before and after the gap: the part a node's description holds whatever goes in it. */
    private fun around(locale: Locale, id: Int): Pair<String, String> =
        resources(locale).getString(id).split("%1\$s", limit = 2).let { it[0] to it[1] }

    /** The misses of a loop over languages and phones, all at once. */
    private fun assertNoMisses(misses: List<String>) = assertTrue("${misses.size} misses:\n${misses.joinToString("\n")}", misses.isEmpty())

    /** The whole turn, the shape with the flag, as `MainScreen` provides them from the window. */
    private fun turnUpright() {
        compose.runOnIdle {
            phone = UPRIGHT
            sideways = false
        }
        compose.waitForIdle()
    }

    private fun turnSideways() {
        compose.runOnIdle {
            phone = Phone(915, 411)
            sideways = true
        }
        compose.waitForIdle()
    }

    /** `LocalSideways` alone, at the same size, as a test of what leaves the screen needs. */
    private fun flip() {
        compose.runOnIdle { sideways = !sideways }
        compose.waitForIdle()
    }

    private fun key(name: String) = compose.onNodeWithContentDescription(name)
    private fun word(text: String) = compose.onNodeWithText(text)
    private fun knob() = compose.onNodeWithContentDescription("Speed: Rabbit, tap to change")
    private fun book() = compose.onNodeWithContentDescription("Book 1, tap to choose another")
    private fun ring() = compose.onNodeWithContentDescription(RING)
    private fun staff() = compose.onNodeWithContentDescription("Your tune, 2 notes")
    private fun page() = compose.onNodeWithTag(FLUTE_PAGE_TAG)

    /** The words' size as laid out: a shared size is the same number for each. */
    private fun fontOf(text: String) = compose.layoutOf(text).layoutInput.style.fontSize

    /** On its side the card stands under the row, from the margin to the margin (stage 5). */
    private fun assertTheCard(each: Phone) {
        val card = bounds(page())
        assertNear("$each: the card under the row", (SidewaysGeometry.MARGIN + PageGeometry.ROW).dp, card.top)
        assertNear("$each: the card down to the margin", each.height.dp - SidewaysGeometry.MARGIN.dp, card.bottom)
        assertNear("$each: the card from the margin", SidewaysGeometry.MARGIN.dp, card.left)
        assertNear("$each: the card's width", each.cardWidth.dp, card.right - card.left)
    }

    /** [text]'s words stand in the row over the card, in its width (stage 5: one place for words, as upright). */
    private fun assertInTheRow(each: Any, text: String) {
        val at = bounds(word(text).assertIsDisplayed())
        val card = bounds(page())
        assertTrue("$each: \"$text\" $at over the card ${card.top}", at.bottom <= card.top + SLACK)
        assertTrue("$each: \"$text\" $at under the margin", at.top >= SidewaysGeometry.MARGIN.dp - SLACK)
        assertTrue("$each: \"$text\" $at in the card's width ${card.left}..${card.right}", at.left >= card.left - SLACK && at.right <= card.right + SLACK)
    }

    /** [node] and the [shadow] under it are within the window of the phone on the screen now, which is the phone less the rail. */
    private fun assertInside(what: String, node: SemanticsNodeInteraction, shadow: Dp = 0.dp) = assertInside(phone, what, node, shadow)

    /**
     * Text cut short still reads as displayed, so this asks the text's own layout: `WholeText`'s check (a short word
     * centred in a plain `Text` reads as overflowing to `hasVisualOverflow`).
     */
    private fun assertWhole(text: String) = assertWhole("$phone", compose.onNodeWithText(text, useUnmergedTree = true))

    /** Whole, and broken only between words: a word too wide for the line would be split inside it. */
    private fun assertWholeWords(text: String) = compose.assertWholeWords(phone, text)

    /**
     * Writing on its side (stage 5, drawing 4): every key, the instrument tabs and ✓ OK, the keys by upright's rule on the
     * column's height (pills 48, tools 58, the letters the rest); no Play row, no knob and no book.
     */
    @Test
    fun writing_shows_every_key_the_tabs_and_ok_on_every_phone() {
        show(FluteUiState(score = score(twoNotes)))
        PHONES.forEach { each ->
            on(each)
            listOf("C4", "B4", "Sharp or flat for the next note", "Join to the next note", "Rest", "Breathe", "Erase the last note").forEach { name ->
                assertInside(name, key(name).assertIsDisplayed(), shadow = 5.dp)
                // The letters one seventh of the row; the tools a sixth of what their groups' gaps leave (since stage 4).
                val letter = name == "C4" || name == "B4"
                assertNearBySize("$each: $name's width", (if (letter) each.keyWidth else each.toolWidth).dp, width(key(name)))
                assertNear("$each: $name's height", (if (letter) each.letterHeight else KEY_HEIGHT).dp, height(key(name)))
            }
            assertNear("$each: a pill's touch area", (WritingKeysGeometry.PILL + 3 + 8).dp, height(key("Octave 4")))
            assertInside("the tabs", compose.onNodeWithTag(INSTRUMENT_TABS_TAG))
            assertInside("OK", compose.onNodeWithTag(OK_PILL_TAG).assertIsDisplayed(), shadow = 4.dp)
            word("Play").assertDoesNotExist()
            word("Listen to me").assertDoesNotExist()
            knob().assertDoesNotExist()
            book().assertDoesNotExist()
        }
    }

    /** Writing's row is the first screen's: the tabs stand on the card's top at its start, ✓ OK at the row's end (drawing 4). */
    @Test
    fun writings_tabs_stand_on_the_cards_top_at_its_start_and_ok_at_the_rows_end() {
        show(FluteUiState(score = score(twoNotes)))
        PHONES.forEach { each ->
            on(each)
            val card = bounds(compose.onNodeWithTag(FLUTE_STAGE_TAG))
            val tabs = bounds(compose.onNodeWithTag(INSTRUMENT_TABS_TAG))
            val ok = bounds(compose.onNodeWithTag(OK_PILL_TAG))
            assertNear("$each: the card under the row", (SidewaysGeometry.MARGIN + PageGeometry.ROW).dp, card.top)
            assertNear("$each: the tabs' foot on the card's top", card.top + OutlineWidth, tabs.bottom)
            assertNear("$each: the tabs at the card's start", card.left + StageCorner, tabs.left)
            assertNear("$each: OK at the margin", SidewaysGeometry.MARGIN.dp, ok.top)
            assertNear("$each: OK at the row's end", each.contentWidth.dp - SidewaysGeometry.MARGIN.dp, ok.right)
            assertTrue("$each: the tabs $tabs and OK $ok apart", tabs.right + 12.dp <= ok.left + SLACK)
        }
        compose.onNodeWithTag(OK_PILL_TAG).performClick()
        assertEquals(FluteView.FIRST, shown.view)
    }

    /** The octave pills over two key rows on its side too (2026-11-18): the letters, then the tools, as tall as the height allows. */
    @Test
    fun the_pills_and_two_key_rows_stand_in_the_keys_column() {
        show(FluteUiState(score = score(twoNotes)))
        PHONES.forEach { each ->
            on(each)
            val pill = bounds(key("Octave 4"))
            val last = bounds(key("Octave 7"))
            val c = bounds(key("C4"))
            val b = bounds(key("B4"))
            val sign = bounds(key("Sharp or flat for the next note"))
            assertInside("$each: the first pill", key("Octave 4"))
            assertTrue("$each: the pills ($pill) over the letters ($c)", pill.bottom <= c.top + 1.dp)
            assertNear("$each: the pills start with the keys", c.left, pill.left, tolerance = 1f)
            assertNear("$each: the pills end with the keys", b.right, last.right, tolerance = 1f)
            assertTrue("$each: the tools ($sign) under the letters ($c)", sign.top >= c.bottom)
            assertNear("$each: ♯♭ under C", c.left, sign.left, tolerance = 1f)
            assertTrue("$each: a key is at least 58 dp tall, was ${c.bottom - c.top}", c.bottom - c.top >= 58.dp - SLACK)
            // The column as tall as the card, from its top: the pills at the card's top, the tools' shadow at its bottom.
            val card = bounds(compose.onNodeWithTag(FLUTE_STAGE_TAG))
            assertNear("$each: the pills at the card's top", card.top, pill.top)
            assertNear("$each: the tools' shadow at the card's bottom", card.bottom, bounds(key("Erase the last note")).bottom + KEY_DEPTH.dp)
        }
    }

    /**
     * The keys stand beside the card, and the card takes the width they leave, under the row (stage 5): the staff at rest's
     * size where the card's inside has it (at most 1), in its middle; no knob and no book in it.
     */
    @Test
    fun the_card_takes_the_width_the_keys_leave_under_the_row() {
        show(FluteUiState(score = score(twoNotes)))
        PHONES.forEach { each ->
            on(each)
            val card = bounds(compose.onNodeWithTag(FLUTE_STAGE_TAG))
            val staff = bounds(staff())
            val first = bounds(key("C4"))
            val last = bounds(key("B4"))
            assertNearBySize("$each: the keys' width", each.keysWidth.dp, last.right - first.left)
            assertNear("$each: the keys end at the margin", each.contentWidth.dp - 8.dp, last.right)
            assertNear("$each: the card from the margin", 8.dp, card.left)
            assertNear("$each: the card's margin to the keys", first.left - 8.dp, card.right)
            assertNear("$each: the card down to the margin", each.height.dp - 8.dp, card.bottom)
            // The card's inside ends the card's padding before the keys' margin.
            assertNear("$each: the staff ends at the card's padding", first.left - 8.dp - 16.dp, staff.right)
            val scale = minOf(1f, (each.writingCard - 32f) / StaffGeometry.TOTAL_HEIGHT)
            assertNear("$each: the staff's height", tuneStaffHeight(scale), staff.bottom - staff.top, tolerance = 1f)
            assertNear("$each: the staff's middle", (card.top + card.bottom) / 2, (staff.top + staff.bottom) / 2)
            knob().assertDoesNotExist()
            book().assertDoesNotExist()
        }
    }

    /**
     * On its side the tools stand in the three groups too (since stage 4, 2026-12-11; the letters' columns 1 2 3, 4 5 and 7
     * before): ♯♭ under C starts the row and 🧽 under B ends it, a key's gap inside a group, at least 16 between groups,
     * each tool at most 50 wide, on the narrow column (640 and 800 x 360: 304 wide, 4 dp gaps) and the wide one (915 x 411).
     */
    @Test
    fun on_its_side_the_tools_row_fits_the_keys_column_in_three_groups() {
        show(FluteUiState(score = score(twoNotes)))
        val toolNames = listOf("Sharp or flat for the next note", "Join to the next note", "Marks, loud and soft", "Rest", "Breathe", "Erase the last note")
        PHONES.forEach { each ->
            on(each)
            val tools = toolNames.map { bounds(key(it)) }
            assertNear("$each: ♯♭ under C", bounds(key("C4")).left, tools.first().left, tolerance = 1f)
            assertNear("$each: the sponge under B4", bounds(key("B4")).right, tools.last().right, tolerance = 1f)
            assertNear("$each: the letters' gap", each.keyGap.dp, bounds(key("D4")).left - bounds(key("C4")).right)
            for (tool in tools) assertTrue("$each: a tool at most 50 wide, was ${tool.right - tool.left}", tool.right - tool.left <= 50.5.dp)
            val gaps = tools.zipWithNext { a, b -> b.left - a.right }
            for (inside in listOf(0, 1, 3)) assertNear("$each: the gap inside a group ($inside)", each.keyGap.dp, gaps[inside], tolerance = 1f)
            assertTrue("$each: the groups at least 16 apart, were ${gaps[2]} and ${gaps[4]}", gaps[2] >= 15.5.dp && gaps[4] >= 15.5.dp)
            assertNear("$each: the two group gaps alike", gaps[2], gaps[4], tolerance = 1f)
        }
    }

    /**
     * On its side the first screen (stage 5, 2026-12-11; the user, of the first drawing: "maybe you can use same approach as
     * portrait has?"): the card at the left, and beside it a column with Play over Listen to me, 12 apart, each half of the
     * card less the gap and their shadows, their words one size on up to two lines.
     */
    @Test
    fun on_the_first_screen_play_stands_over_listen_to_me_beside_the_card_their_words_one_size() {
        show(FluteUiState(score = score(twoNotes)), view = FluteView.FIRST)
        PHONES.forEach { each ->
            on(each)
            assertTheCard(each)
            val card = bounds(page())
            val play = bounds(word("Play"))
            val listen = bounds(word("Listen to me"))
            val half = (card.bottom - card.top - 12.dp - BIG_ACTION_DEPTH.dp * 2) / 2
            assertNear("$each: Play at the card's top", card.top, play.top)
            assertNear("$each: Play the card's margin to its right", card.right + SidewaysGeometry.MARGIN.dp, play.left)
            assertNear("$each: the column's width", each.column.dp, play.right - play.left)
            assertNear("$each: the column at the margin", each.contentWidth.dp - SidewaysGeometry.MARGIN.dp, play.right)
            assertNear("$each: Play's height", half, play.bottom - play.top)
            assertNear("$each: Listen to me's height", half, listen.bottom - listen.top)
            assertNear("$each: Listen to me 12 under Play's shadow", play.bottom + BIG_ACTION_DEPTH.dp + 12.dp, listen.top)
            assertNear("$each: Listen to me's shadow ends with the card", card.bottom, listen.bottom + BIG_ACTION_DEPTH.dp)
            assertEquals("$each: one size for both words", fontOf("Play"), fontOf("Listen to me"))
            assertWholeWords("Listen to me")
            key("C4").assertDoesNotExist()
        }
        word("Play").performClick()
        word("Listen to me").performClick()
        assertEquals(1, playToggles)
        assertEquals(1, yourTurns)
    }

    @Test
    fun running_swaps_play_and_listen_to_me_for_one_stop_filling_the_column() {
        // Begun over writing, a run shows the first screen in motion, as upright.
        show(FluteUiState(score = score(twoNotes), listening = Listening(index = 0)))
        fun assertRunning() {
            key("C4").assertDoesNotExist()
            key("Erase the last note").assertDoesNotExist()
            word("Play").assertDoesNotExist()
            word("Listen to me").assertDoesNotExist()
            // The run's words stand in the row: the knob and the tab are gone.
            knob().assertDoesNotExist()
            book().assertDoesNotExist()
            assertTheCard(phone)
            val card = bounds(page())
            val stop = bounds(word("Stop").assertIsDisplayed())
            assertNear("Stop's width", phone.column.dp, stop.right - stop.left)
            assertNear("Stop the card's margin to its right", card.right + SidewaysGeometry.MARGIN.dp, stop.left)
            assertNear("Stop at the card's top", card.top, stop.top)
            assertNear("Stop's shadow ends with the card", card.bottom, stop.bottom + BIG_ACTION_DEPTH.dp)
        }
        assertRunning()
        compose.runOnIdle { state.value = FluteUiState(score = score(twoNotes), playing = Playing(0)) }
        compose.waitForIdle()
        assertRunning()
        word("Stop").performClick()
        assertEquals(1, stops)
        compose.runOnIdle { state.value = FluteUiState(score = score(twoNotes)) }
        compose.waitForIdle()
        word("Stop").assertDoesNotExist()
        // This host keeps writing open (the view model shows the first screen from a run's start): its keys come back, and
        // writing has no Play row on its side since stage 5.
        key("C4").assertIsDisplayed()
        word("Listen to me").assertDoesNotExist()
    }

    /** Stop takes Listen to me's corner, so after Your turn it is under the same thumb. */
    @Test
    fun stop_comes_up_in_listen_to_mes_corner() {
        show(FluteUiState(score = score(twoNotes)), view = FluteView.FIRST)
        val listen = bounds(word("Listen to me"))
        compose.runOnIdle { state.value = state.value.copy(listening = Listening(index = 0)) }
        compose.waitForIdle()
        val stop = bounds(word("Stop"))
        assertNear("the right edge", listen.right, stop.right)
        assertNear("the bottom", listen.bottom, stop.bottom)
    }

    /**
     * A tune up to c⁴ (2026-11-18) needs 320 dp of staff: on its side writing's card's inside sets its size, at most 1 (stage
     * 5: no toggle stands in the card any more, so nothing lowers it or draws it smaller for one).
     */
    @Test
    fun a_tune_up_to_c4_fits_its_card_on_every_phone() {
        show(FluteUiState(score = score(listOf(note(72, HoldLength.QUARTER), note(96, HoldLength.QUARTER)))))
        PHONES.forEach { each ->
            on(each)
            assertInside("$each: the staff", staff())
            val scale = minOf(1f, (each.writingCard - 32f) / (StaffGeometry.TOTAL_HEIGHT + StaffGeometry.HIGH_ROOM))
            assertNear("$each: the staff's height", tuneStaffHeight(scale, StaffGeometry.HIGH_ROOM), height(staff()), tolerance = 1f)
            val card = bounds(compose.onNodeWithTag(FLUTE_STAGE_TAG))
            assertTrue("$each: the staff inside the card", bounds(staff()).top >= card.top && bounds(staff()).bottom <= card.bottom)
        }
    }

    /** The page is drawn at one size at rest and in a run on its side (`PageGeometry`, sideways), so nothing resizes. */
    @Test
    fun the_page_is_drawn_at_the_same_size_at_rest_and_in_a_run() {
        show(FluteUiState(score = score(twoNotes)), view = FluteView.FIRST)
        PHONES.forEach { each ->
            on(each)
            val scale = PageGeometry.scale(PageGeometry.sidewaysInner(each.height.toFloat()), 0f, 0f, null, sideways = true)
            val rest = height(staff())
            assertNear("$each: the staff's height at rest", tuneStaffHeight(scale), rest, tolerance = 1f)
            compose.runOnIdle { state.value = FluteUiState(score = score(twoNotes), listening = Listening(index = 0)) }
            compose.waitForIdle()
            assertNear("$each: the staff's height in a run", rest, height(staff()), tolerance = 0.5f)
            assertInside("the staff", staff())
            compose.runOnIdle { state.value = FluteUiState(score = score(twoNotes)) }
            compose.waitForIdle()
        }
    }

    @Test
    fun on_its_side_the_advice_stands_in_the_row_over_the_card() {
        phone = Phone(640, 360)
        show(FluteUiState(score = score(twoNotes), listening = Listening(index = 0, hearing = Hearing.LOUD_UNCLEAR)))
        assertInTheRow(phone, CLEAR_NOTE)
        assertWholeWords(CLEAR_NOTE)
    }

    /** Every language's advice in the 100 dp column at large text: smaller, never cut. */
    private fun assertAdviceFits(fontScale: Float) {
        phone = Phone(640, 360)
        show(FluteUiState(score = score(twoNotes), listening = Listening(index = 0)), fontScale = fontScale)
        fun say(id: Int): (Resources) -> String = { it.getString(id) }
        val lines = listOf(
            Listening(index = 0, hearing = Hearing.LOUD_UNCLEAR) to say(R.string.advice_clear_note),
            Listening(index = 0, hearing = Hearing.QUIET_UNCLEAR) to say(R.string.advice_come_closer),
            Listening(index = 0, remark = StepMark.SHORT) to say(R.string.advice_hold_longer),
            Listening(index = 0, remark = StepMark.SHORT, faded = true) to say(R.string.advice_out_of_air),
            Listening(index = 0, pitch = Pitch.HIGH) to say(R.string.too_high),
            Listening(index = 0, pitch = Pitch.LOW) to say(R.string.too_low),
            Listening(index = 0, tongued = true) to say(R.string.advice_join),
            // The count-in's line, since 2026-11-28 "get ready" and longer than "Odsviraj c1" was.
            Listening(index = 0, countIn = true) to { own: Resources -> own.getString(R.string.flute_ready_prompt, noteLabel(own, 60)) },
            // The ended run's line, which took the old run's speed line's place (Task 12, 2026-11-27).
            Listening(index = 1, finishing = true, often = Often.LATE, ended = true) to say(R.string.flute_often_late),
            Listening(index = 1, finishing = true, often = Often.EARLY, ended = true) to say(R.string.flute_often_early),
        )
        val misses = mutableListOf<String>()
        for (locale in APP_LOCALES) {
            inLanguage(locale)
            val own = resources(locale)
            for ((listening, words) in lines) {
                val advice = words(own)
                compose.runOnIdle { state.value = state.value.copy(listening = listening) }
                compose.waitForIdle()
                runCatching {
                    assertInTheRow("${locale.language} $fontScale", advice)
                    assertWholeWords(advice)
                    // Stop keeps the card's height less its shadow, whatever the words.
                    assertNear("${locale.language} $fontScale, \"$advice\": Stop's height", height(page()) - BIG_ACTION_DEPTH.dp, height(compose.onNode(hasClickAction() and hasText(own.getString(R.string.stop)))))
                    assertInside("the advice", word(advice))
                }.onFailure { misses += it.message ?: it.toString() }
            }
        }
        assertNoMisses(misses)
    }

    @Test
    fun advice_fits_in_every_language_at_large_text() = assertAdviceFits(1.5f)

    /** The largest text size Android offers: the 12 sp floor is 24 dp tall there, as wide as the column's longest words allow. */
    @Test
    fun advice_fits_in_every_language_at_the_largest_text() = assertAdviceFits(2.0f)

    @Test
    fun stop_stays_on_screen_on_every_phone() {
        show(FluteUiState(score = score(twoNotes), listening = Listening(index = 0, hearing = Hearing.LOUD_UNCLEAR)))
        PHONES.forEach { each ->
            on(each)
            assertInside("Stop", word("Stop").assertIsDisplayed(), shadow = 8.dp)
            assertNear("$each: Stop's width", each.column.dp, width(word("Stop")))
            assertWhole("Stop")
            assertInside("the advice", word(CLEAR_NOTE).assertIsDisplayed())
        }
    }

    @Test
    fun the_speed_panel_shows_the_ring_and_ok() {
        // The knob is the first screen's on its side too since stage 5, and OK goes back to it (`closeSpeed`).
        show(FluteUiState(score = score(twoNotes)), view = FluteView.FIRST)
        knob().performClick()
        assertEquals(1, speedOpens)
        ring().assertIsDisplayed()
        val ok = bounds(word("OK").assertIsDisplayed())
        // OK in Play's place: the metronome tab's board, with the keys gone.
        assertTrue("the ring ends at ${bounds(ring()).right}, OK starts at ${ok.left}", bounds(ring()).right <= ok.left)
        assertNear("OK's width", phone.column.dp, ok.right - ok.left)
        assertNear("OK's height", 104.dp, ok.bottom - ok.top)
        assertNear("OK's bottom", phone.height.dp - 16.dp, ok.bottom)
        key("C4").assertDoesNotExist()
        word("Listen to me").assertDoesNotExist()
        key("Fewer beats").performClick()
        assertEquals(TimeSignature.THREE_FOUR, chosenSignature)
        word("OK").performClick()
        assertEquals(1, speedDones)
        ring().assertDoesNotExist()
        word("OK").assertDoesNotExist()
        word("Play").assertIsDisplayed()
    }

    @Test
    fun the_speed_panel_fits_every_phone() {
        show(FluteUiState(score = score(twoNotes)), view = FluteView.FIRST)
        knob().performClick()
        PHONES.forEach { each ->
            on(each)
            assertInside("OK", word("OK").assertIsDisplayed(), shadow = 8.dp)
            assertInside("the ring", ring().assertIsDisplayed())
            assertNearBySize("$each: the ring", SidewaysGeometry.ringSize(each.cardWidth, each.height.toFloat()).dp, width(ring()))
            assertInside("the minus", key("Fewer beats"), shadow = 4.dp)
            assertInside("the plus", key("More beats"), shadow = 4.dp)
        }
    }

    @Test
    fun on_its_side_the_bell_stands_above_ok() {
        show(FluteUiState(score = score(twoNotes)), view = FluteView.FIRST)
        knob().performClick()
        PHONES.forEach { each ->
            on(each)
            val bell = bounds(key("Tick while you play").assertIsDisplayed())
            val ok = bounds(word("OK"))
            assertTrue("$each: the bell (${bell}) above OK ($ok)", bell.bottom <= ok.top)
            assertNear("$each: the bell's size", 84.dp, bell.bottom - bell.top)
            assertNear("$each: the bell round", bell.bottom - bell.top, bell.right - bell.left)
            assertNear("$each: the bell over OK's middle", (ok.left + ok.right) / 2, (bell.left + bell.right) / 2)
            assertInside("the bell", key("Tick while you play"), shadow = 8.dp)
            assertTrue("$each: the ring clear of the bell", bounds(ring()).right <= bell.left)
            assertNear("$each: OK's bottom stays", phone.height.dp - 16.dp, ok.bottom)
        }
    }

    @Test
    fun sideways_the_ended_runs_line_and_the_arrows_fit_in_every_language() {
        val ended = Listening(index = 1, finishing = true, often = Often.LATE, ended = true)
        show(FluteUiState(score = score(twoNotes), listening = ended, marks = mapOf(0 to StepMark.EARLY, 1 to StepMark.LATE)), fontScale = 2f)
        val misses = mutableListOf<String>()
        for (locale in APP_LOCALES) {
            inLanguage(locale)
            val own = resources(locale)
            val line = own.getString(R.string.flute_often_late)
            // A step's words as a screen reader hears them: its name, how long, and what its mark says.
            fun step(midi: Int, mark: Int) = "${own.getQuantityString(R.plurals.flute_note_beats, 1, noteLabel(own, midi), 1)}, ${own.getString(mark)}"
            PHONES.forEach { each ->
                on(each)
                runCatching {
                    assertInside("the line", word(line).assertIsDisplayed())
                    assertWholeWords(line)
                    assertInTheRow(each, line)
                    assertInside("Stop", word(own.getString(R.string.stop)), shadow = 8.dp)
                    key(step(60, R.string.flute_mark_early)).assertExists()
                    key(step(67, R.string.flute_mark_late)).assertExists()
                }.onFailure { misses += "${locale.language} $each: ${it.message ?: it}" }
            }
        }
        assertNoMisses(misses)
    }

    @Test
    fun a_touch_elsewhere_closes_the_panels_wheel() {
        show(FluteUiState(score = score(twoNotes)), view = FluteView.FIRST)
        knob().performClick()
        word("120").performClick()
        word("119").assertIsDisplayed()
        key("More beats").performClick()
        word("119").assertDoesNotExist()
        assertEquals(TimeSignature.FIVE_FOUR, chosenSignature)
    }

    @Test
    fun a_panel_stays_open_when_the_phone_turns() {
        show(FluteUiState(score = score(twoNotes)), view = FluteView.FIRST)
        knob().performClick()
        ring().assertIsDisplayed()
        assertNear("OK stands in the column", 116.dp, width(word("OK")))

        turnUpright()
        ring().assertIsDisplayed()
        assertTrue("upright OK is the wide pill, it is ${width(word("OK"))}", width(word("OK")) > 200.dp)

        turnSideways()
        ring().assertIsDisplayed()
        assertNear("OK is back in the column", 116.dp, width(word("OK")))
        key("C4").assertDoesNotExist()
        assertEquals(1, speedOpens)
        assertEquals(0, speedDones)
    }

    @Test
    fun an_open_wheel_stays_open_when_the_phone_turns() {
        show(FluteUiState(score = score(twoNotes)), view = FluteView.FIRST)
        knob().performClick()
        word("120").performClick()
        word("119").assertIsDisplayed()
        assertNear("OK stands in the column", 116.dp, width(word("OK")))
        turnUpright()
        word("119").assertIsDisplayed()
        turnSideways()
        word("119").assertIsDisplayed()
    }

    /**
     * Review Focus 1: nothing else ends the note now that the Activity survives the turn. These four
     * say what must happen, not why: Compose sends a key leaving the screen a cancel first and then
     * cancels its gesture, and under this rule's dispatcher the cancel is handled at once, so they
     * pass with or without the `finally` in `FluteKey`. On a phone the cancel only queues and the
     * gesture dies first, which is what the two `..._gesture_is_cancelled_...` tests below stand for.
     */
    @Test
    fun a_key_held_during_a_turn_is_released() {
        show(FluteUiState(score = score(twoNotes)))
        key("G4").performTouchInput { down(center) }
        assertEquals(listOf(4), pressed)
        assertTrue(released.isEmpty())
        flip()
        assertEquals(listOf(4), released)
    }

    @Test
    fun a_rest_held_during_a_turn_is_released() {
        show(FluteUiState(score = score(twoNotes)))
        key("Rest").performTouchInput { down(center) }
        assertEquals(listOf("press"), restEvents)
        flip()
        assertEquals(listOf("press", "release"), restEvents)
    }

    @Test
    fun a_key_held_upright_during_a_turn_is_released() {
        phone = UPRIGHT
        sideways = false
        show(FluteUiState(score = score(twoNotes)))
        key("G4").performTouchInput { down(center) }
        assertEquals(listOf(4), pressed)
        assertTrue(released.isEmpty())
        flip()
        assertEquals(listOf(4), released)
    }

    @Test
    fun a_rest_held_upright_during_a_turn_is_released() {
        phone = UPRIGHT
        sideways = false
        show(FluteUiState(score = score(twoNotes)))
        key("Rest").performTouchInput { down(center) }
        assertEquals(listOf("press"), restEvents)
        flip()
        assertEquals(listOf("press", "release"), restEvents)
    }

    /**
     * What a turn does to a held key on a phone: the gesture is cancelled before any up or cancel
     * reaches it. A change of density does just that here, without the key leaving the screen.
     */
    private fun cancelTheGestures() = on(Phone(phone.width - 1, phone.height))

    @Test
    fun a_key_whose_gesture_is_cancelled_is_released() {
        needsDevice()
        show(FluteUiState(score = score(twoNotes)))
        key("G4").performTouchInput { down(center) }
        assertEquals(listOf(4), pressed)
        assertTrue(released.isEmpty())
        cancelTheGestures()
        assertEquals(listOf(4), released)
    }

    @Test
    fun a_rest_whose_gesture_is_cancelled_is_released() {
        needsDevice()
        show(FluteUiState(score = score(twoNotes)))
        key("Rest").performTouchInput { down(center) }
        assertEquals(listOf("press"), restEvents)
        cancelTheGestures()
        assertEquals(listOf("press", "release"), restEvents)
    }

    /** Review Focus 4. */
    @Test
    fun an_empty_tune_keeps_its_hint_on_the_narrowest_phone() {
        phone = Phone(640, 360)
        show(FluteUiState())
        val hint = bounds(word(HINT).assertIsDisplayed())
        assertWholeWords(HINT)
        // Inside writing's card, whose edge is the keys' margin away from the first key.
        assertTrue("the hint ends at ${hint.right}, the keys start at ${bounds(key("C4")).left}", hint.right <= bounds(key("C4")).left - 8.dp)
        assertTrue("the hint inside the card", bounds(word(HINT)).isInside(bounds(compose.onNodeWithTag(FLUTE_STAGE_TAG))))
        key("Erase the last note").assertIsNotEnabled()
        // Play and Listen to me are the first screen's, faded there with nothing to play.
        compose.runOnIdle { shown.view = FluteView.FIRST }
        word("Play").assertIsDisplayed().assertIsNotEnabled()
        word("Listen to me").assertIsDisplayed().assertIsNotEnabled()
        word("Play").performClick()
        word("Listen to me").performClick()
        assertEquals(0, playToggles)
        assertEquals(0, yourTurns)
    }

    @Test
    fun the_hint_stays_whole_at_large_text_in_every_language() {
        phone = Phone(640, 360)
        show(FluteUiState(), fontScale = 1.5f)
        val misses = mutableListOf<String>()
        for (locale in APP_LOCALES) {
            inLanguage(locale)
            val own = resources(locale)
            val hint = own.getString(R.string.flute_hint)
            runCatching {
                word(hint).assertIsDisplayed()
                assertWholeWords(hint)
                assertTrue("the hint runs into the keys", bounds(word(hint)).right <= bounds(key(noteLabel(own, 60))).left - 8.dp)
            }.onFailure { misses += "${locale.language}: ${it.message ?: it}" }
        }
        assertNoMisses(misses)
    }

    /**
     * The empty staff's hint says what to tap, a note, where a line holds it: shortened to "Tocca o tieni" / "Touche ou tiens" to fit
     * two lines here, the Italian and French read as "here, take it" (the final review, 2026-12-18). German's "halte eine Note" and
     * Spanish's "mantén una nota" are each wider than a line at the floor, so those two say "Tap or hold" alone, which reads as
     * nothing else (the comments in their files).
     */
    @Test
    fun the_hint_names_the_note_where_it_fits() {
        val note = mapOf("en" to "note", "hr" to "notu", "de" to null, "es" to null, "it" to "nota", "fr" to "note")
        val misses = APP_LOCALES.mapNotNull { locale ->
            val word = note.getValue(locale.language) ?: return@mapNotNull null
            val hint = resources(locale).getString(R.string.flute_hint)
            if (Regex("\\b$word\\b").containsMatchIn(hint)) null else "${locale.language}: \"$hint\""
        }
        assertTrue("no note in the hint: $misses", misses.isEmpty())
    }

    /** Review Focus 3: the words shrink in the narrow buttons rather than being cut; since stage 5 one size for both. */
    @Test
    fun the_buttons_fit_and_share_one_size_in_every_language_at_one_and_a_half_times_the_text() = assertButtonsFit(1.5f)

    @Test
    fun the_buttons_fit_and_share_one_size_in_every_language_at_twice_the_text() = assertButtonsFit(2f)

    private fun assertButtonsFit(fontScale: Float) {
        phone = Phone(640, 360)
        show(FluteUiState(score = score(twoNotes)), fontScale = fontScale, view = FluteView.FIRST)
        val misses = mutableListOf<String>()
        for (locale in APP_LOCALES) {
            inLanguage(locale)
            val own = resources(locale)
            val names = listOf(R.string.flute_play, R.string.flute_your_turn).map { own.getString(it) }
            runCatching {
                names.forEach { name ->
                    assertInside(name, word(name).assertIsDisplayed(), shadow = 8.dp)
                    // Whole and never split inside a word (`WholeText`: a short centred word reads as overflowing to the other check).
                    assertWhole(name)
                    assertNear("$fontScale: $name in the column", phone.column.dp, width(word(name)))
                }
                assertEquals("$fontScale: one size", fontOf(names[0]), fontOf(names[1]))
                names.forEach { name ->
                    val layout = compose.layoutOf(name)
                    val size = with(layout.layoutInput.density) { layout.layoutInput.style.fontSize.toDp() }
                    assertTrue("$fontScale: $name's $size never under the floor", size >= WordFloor - 0.01.dp)
                }
            }.onFailure { misses += "${locale.language}: ${it.message ?: it}" }
        }
        assertNoMisses(misses)
    }

    @Test
    fun stop_and_ok_fit_in_every_language_at_large_text() {
        phone = Phone(640, 360)
        show(FluteUiState(score = score(twoNotes)), fontScale = 1.5f, view = FluteView.FIRST)
        val misses = mutableListOf<String>()
        for (locale in APP_LOCALES) {
            inLanguage(locale)
            val own = resources(locale)
            val ok = own.getString(R.string.speed_done)
            val stop = own.getString(R.string.stop)
            runCatching {
                compose.onNodeWithContentDescription(around(locale, R.string.flute_speed_knob).first.trim(), substring = true).performClick()
                assertInside("OK", word(ok).assertIsDisplayed(), shadow = 8.dp)
                assertWhole(ok)
                word(ok).performClick()
                compose.runOnIdle { state.value = state.value.copy(listening = Listening(index = 0)) }
                compose.waitForIdle()
                assertInside("Stop", word(stop).assertIsDisplayed(), shadow = 8.dp)
                assertWhole(stop)
            }.onFailure { misses += "${locale.language}: ${it.message ?: it}" }
            compose.runOnIdle { state.value = state.value.copy(listening = null) }
            compose.waitForIdle()
        }
        assertNoMisses(misses)
    }

    // ---- Writing below the least height ----

    /** Writing's least card on its side: the keys' least (197) or the piano's block with its column and the card's padding (250). */
    private val leastCard = maxOf(WritingKeysGeometry.leastHeight, PianoWritingGeometry.LEAST_BOX + 32f)

    /**
     * Writing on its side needs its card at its least (stage 5): the keys' least, 197 (the letters a key's 58, as upright), or
     * the piano's block, 218 in a card's 16 of padding, 250, whichever is more, as the keys never move between 🪈 and 🎹. Under
     * the row and the margins that is 333 dp tall. Under it the row, the card and the keys scroll together (the card is the
     * keys' column's height, so they stay side by side), and the keys never run past the window's end unseen. Both phones
     * here are shorter than any the layout was drawn for.
     */
    @Test
    fun below_333_dp_tall_writing_scrolls_to_its_keys() {
        assertEquals(333f, leastCard + PageGeometry.ROW + 2 * SidewaysGeometry.MARGIN, 0f)
        phone = Phone(640, 320)
        show(FluteUiState(score = score(twoNotes)))
        listOf(Phone(640, 320), Phone(640, 290)).forEach { each ->
            on(each)
            key("Octave 4").performScrollTo()
            // The card is the keys' column's height at its least, and scrolls with the row and the keys.
            val card = bounds(compose.onNodeWithTag(FLUTE_STAGE_TAG))
            assertNear("$each: the card at its least", leastCard.dp, card.bottom - card.top)
            assertNear("$each: the letters the least card's rest", (leastCard - (WritingKeysGeometry.leastHeight - KEY_HEIGHT)).dp, height(key("C4")))
            assertNear("$each: the pills at the card's top", card.top, bounds(key("Octave 4")).top)
            assertNear("$each: the tabs over the card", card.top + OutlineWidth, bounds(compose.onNodeWithTag(INSTRUMENT_TABS_TAG)).bottom)
            // The tools and their shadow are past the window's end, so a child scrolls to them.
            key("Erase the last note").performScrollTo().assertIsDisplayed()
            assertTrue("$each: the tools inside the window after the scroll", bounds(key("Erase the last note")).bottom <= each.height.dp + SLACK)
        }
    }

    /** A little over the least height writing needs, nothing scrolls, with either part chosen. */
    @Test
    fun at_340_dp_tall_nothing_needs_to_scroll() {
        phone = Phone(640, 340)
        show(FluteUiState(score = score(twoNotes)))
        assertInside("the first pill", key("Octave 4"))
        assertInside("the last tool", key("Erase the last note"), shadow = 5.dp)
        assertInside("OK", compose.onNodeWithTag(OK_PILL_TAG), shadow = 4.dp)
        compose.onNode(hasScrollAction() and hasTestTag(WRITING_SCREEN_TAG)).assertDoesNotExist()
        compose.runOnIdle { state.value = state.value.copy(writing = Part.PIANO) }
        compose.onNode(hasScrollAction() and hasTestTag(WRITING_SCREEN_TAG)).assertDoesNotExist()
        // The piano's caret inside its card (the yellow column's place until 2026-12-15).
        val card = bounds(compose.onNodeWithTag(FLUTE_STAGE_TAG))
        val caret = bounds(compose.onNodeWithContentDescription("Next note goes here"))
        assertTrue("the caret $caret inside the card $card", caret.top >= card.top && caret.bottom <= card.bottom)
    }

    // ---- The staff keeps its place ----

    /** A tune of 40 notes, far longer than the staff shows; the first is the only D4, so its step can be asked for. */
    private val longTune = listOf(note(62, HoldLength.QUARTER)) + List(40) { note(60, HoldLength.QUARTER) }

    private fun firstStep() = compose.onAllNodesWithContentDescription("D4, 1 beat")

    /**
     * The staff scrolls to the step it follows when it enters the screen, so a staff that started
     * again would show its first step before it got there. Frames are advanced by hand to see it.
     */
    private fun assertTheStaffNeverGoesBackToItsStart(frames: Int = 90, change: () -> Unit) {
        compose.mainClock.autoAdvance = false
        firstStep().assertCountEquals(0)
        compose.runOnIdle { change() }
        repeat(frames) { frame ->
            compose.mainClock.advanceTimeByFrame()
            assertEquals("frame $frame: the staff shows its first step again", 0, firstStep().fetchSemanticsNodes().size)
        }
    }

    @Test
    fun the_staff_keeps_its_place_when_the_phone_turns() {
        show(FluteUiState(score = score(longTune)))
        compose.waitForIdle()
        assertTheStaffNeverGoesBackToItsStart { sideways = false }
        assertTheStaffNeverGoesBackToItsStart { sideways = true }
    }

    /** Every semitone from c¹ to c⁴, a quarter each: 37 steps, each named apart. */
    private val chromatic = score((60..96).map { note(it, HoldLength.QUARTER) })

    private fun row() = compose.onNode(hasContentDescription("Your tune,", substring = true))

    /** The name of the first step whole in the writing staff's row. */
    private fun firstWholeStep(): String {
        val row = row().getUnclippedBoundsInRoot()
        return compose.onAllNodes(hasContentDescription(" beat", substring = true)).fetchSemanticsNodes()
            .filter { node -> with(compose.density) { node.boundsInRoot.left.toDp() } >= row.left - 0.5.dp }
            .minBy { it.boundsInRoot.left }
            .config[SemanticsProperties.ContentDescription].first()
    }

    private fun assertWholeInRow(what: String, name: String) {
        val row = row().getUnclippedBoundsInRoot()
        val at = compose.onNodeWithContentDescription(name).getUnclippedBoundsInRoot()
        assertTrue("$what: $name ($at) in the row ($row)", at.left >= row.left - 0.5.dp && at.right <= row.right + 0.5.dp)
    }

    /**
     * A turn keeps the writing staff where the child put it (since 2026-12-12): a staff that comes after a writing staff is a
     * turn, not writing opened, which shows the caret at the end.
     */
    @Test
    fun a_turn_keeps_the_place_the_child_dragged_the_writing_staff_to() {
        show(FluteUiState(score = chromatic))
        compose.waitForIdle()
        row().performTouchInput { swipeRight() }
        compose.waitForIdle()
        val first = firstWholeStep()
        flip()
        assertWholeInRow("upright", first)
    }

    @Test
    fun a_turn_keeps_the_place_of_a_caret_the_child_tapped() {
        // The staff came with the caret after step 11, so step 10 stands first; a tap on step 14 puts the caret after it, and
        // nothing moves. Were the turn to go to the caret again, step 13 would stand first and step 10 would be gone.
        show(FluteUiState(score = chromatic, caret = 12))
        compose.waitForIdle()
        val first = firstWholeStep()
        compose.runOnIdle { state.value = state.value.copy(caret = 15) }
        compose.waitForIdle()
        assertEquals("a tap moves nothing", first, firstWholeStep())
        flip()
        assertWholeInRow("upright", first)
    }

    /**
     * A turn after a breath keyed mid-tune (the stage gate's review of 2026-12-13): the staff stands at the caret after the
     * breath, the note before it first, never at the tune's end, where a breath's anchor fell.
     */
    @Test
    fun a_turn_after_a_breath_keyed_mid_tune_keeps_the_caret_on_the_card() {
        show(FluteUiState(score = chromatic, caret = 12))
        compose.waitForIdle()
        val items = chromatic.line.items.toMutableList().apply { add(12, Breath) }
        compose.runOnIdle { state.value = state.value.copy(score = score(items), caret = 13) }
        compose.waitForIdle()
        flip()
        val row = row().getUnclippedBoundsInRoot()
        val at = compose.onNodeWithContentDescription("Next note goes here").getUnclippedBoundsInRoot()
        assertTrue("the caret ($at) in the row ($row)", at.left >= row.left - 0.5.dp && at.right <= row.right + 0.5.dp)
    }

    @Test
    fun the_staff_keeps_its_place_when_a_run_ends() {
        show(FluteUiState(score = score(longTune), listening = Listening(index = 38)))
        compose.waitForIdle()
        assertTheStaffNeverGoesBackToItsStart { state.value = FluteUiState(score = score(longTune)) }
    }

    @Test
    fun the_staff_keeps_its_place_when_a_run_starts() {
        show(FluteUiState(score = score(longTune)))
        compose.waitForIdle()
        assertTheStaffNeverGoesBackToItsStart { state.value = FluteUiState(score = score(longTune), playing = Playing(38)) }
    }

    // ---- The microphone card ----

    /**
     * Your turn when the phone has said no: the tuner's card with its quiet Not now, handed the whole tab,
     * so it has the margins of a sideways page and not upright's padding around it.
     */
    @Test
    fun the_microphone_card_shows_not_now_on_every_phone() {
        show(FluteUiState(score = score(twoNotes), micDenied = true, micBlocked = true))
        PHONES.forEach { each ->
            on(each)
            listOf("Can I listen?", "Settings", "Not now", "Yes").forEach { name ->
                assertInside(name, word(name).assertIsDisplayed(), shadow = 8.dp)
            }
            val settings = bounds(word("Settings"))
            val notNow = bounds(word("Not now"))
            val yes = bounds(word("Yes"))
            assertNear("$each: Settings is at the top of the column", 14.dp, settings.top)
            assertTrue("$each: Not now is under Settings", notNow.top >= settings.bottom)
            assertTrue("$each: Not now is over Yes", notNow.bottom <= yes.top)
            assertNear("$each: Yes's bottom", each.height.dp - 16.dp, yes.bottom)
            assertNear("$each: Yes's right edge", each.contentWidth.dp - 8.dp, yes.right)
            assertNear("$each: the column's width", each.column.dp, yes.right - yes.left)
            // The card has the page's 8 dp margin and its content 16 dp of padding more, not upright's 20 dp around the card.
            val title = bounds(word("Can I listen?")).left
            assertTrue("$each: the title starts at $title, inside the card's padding", title >= 8.dp + 16.dp - SLACK)
            assertTrue("$each: the title starts at $title, not past the card's middle", title < 8.dp + each.cardWidth.dp / 2)
            key("C4").assertDoesNotExist()
            word("Listen to me").assertDoesNotExist()
        }
    }

    @Test
    fun the_microphone_cards_way_back_is_whole_in_every_language_at_large_text() {
        phone = Phone(640, 360)
        show(FluteUiState(score = score(twoNotes), micDenied = true, micBlocked = true), fontScale = 1.5f)
        val misses = mutableListOf<String>()
        for ((turn, locale) in APP_LOCALES.withIndex()) {
            inLanguage(locale)
            val own = resources(locale)
            runCatching {
                listOf(R.string.open_settings, R.string.mic_not_now, R.string.allow_microphone).map { own.getString(it) }.forEach { name ->
                    assertInside(name, word(name).assertIsDisplayed(), shadow = 8.dp)
                    assertWhole(name)
                }
                word(own.getString(R.string.mic_not_now)).performClick()
                assertEquals("Not now dismisses the card", turn + 1, micDismissals)
            }.onFailure { misses += "${locale.language}: ${it.message ?: it}" }
        }
        assertNoMisses(misses)
    }

    // ---- The book button and a refused file (since 2026-12-10) ----

    @Test
    fun the_tunes_tab_opens_the_slot_drawer() {
        show(FluteUiState(score = score(twoNotes)), view = FluteView.FIRST)
        // On the card's top edge at its right, as upright.
        val tab = bounds(book())
        val card = bounds(page())
        assertTrue("the tab's foot $tab on the card's top ${card.top}", tab.bottom >= card.top && tab.bottom <= card.top + OutlineWidth + 0.5.dp)
        assertTrue("the tab at the card's right", tab.right <= card.right - StageCorner + 0.5.dp && tab.left > (card.left + card.right) / 2)
        book().performClick()
        assertEquals(1, slotOpens)
        // The drawer itself is the view model's ([FluteUiState.drawer]): `SlotDrawerTest`.
    }

    /**
     * Stage 6 (the last run of 2026-12-11): the tab with 📂 is the same row on its side (stage 5's ruling R4, the spec's call 13
     * "the slot and 📂 as one pill in the column"): on the least phone on its side it fits the row, clear of the knob, each
     * half 48 dp to the touch, and 📂 opens the Load drawer.
     */
    @Test
    fun on_its_side_the_tab_with_the_folder_fits_the_row_at_640_x_360() {
        phone = Phone(640, 360)
        show(FluteUiState(score = score(twoNotes)), view = FluteView.FIRST)
        val slot = bounds(book())
        val folder = bounds(compose.onNodeWithContentDescription("Bring in a tune"))
        val card = bounds(page())
        for ((name, half) in listOf("the slot" to slot, "the folder" to folder)) {
            assertTrue("$name 48 dp wide: $half", half.right - half.left >= 48.dp)
            assertTrue("$name 48 dp tall: $half", half.bottom - half.top >= 48.dp)
        }
        assertTrue("the folder ${folder.left} after the slot ${slot.right}", folder.left >= slot.right - 0.5.dp)
        assertTrue("the folder within the card's straight edge", folder.right <= card.right - StageCorner + 0.5.dp)
        assertTrue("the knob ${bounds(knob()).right} clear of the tab ${slot.left}", bounds(knob()).right < slot.left)
        compose.onNodeWithContentDescription("Bring in a tune").performClick()
        assertEquals(1, loadOpens)
    }

    @Test
    fun on_its_side_the_knob_has_8_dp_of_air_over_the_card() {
        show(FluteUiState(score = score(twoNotes)), view = FluteView.FIRST)
        PHONES.forEach { each ->
            on(each)
            val knob = bounds(knob())
            val card = bounds(page())
            assertNear("$each: the knob at the margin", SidewaysGeometry.MARGIN.dp, knob.top)
            assertNear("$each: the row over the card", PageGeometry.ROW.dp, card.top - knob.top)
        }
    }

    @Test
    fun a_refusals_line_stands_in_the_row_over_the_card() {
        // A file that comes closes writing: its words stand on the first screen, in the knob's and the tab's place.
        show(FluteUiState(score = score(twoNotes), refused = Refusal.OFF_THE_FLUTE), view = FluteView.FIRST)
        PHONES.forEach { each ->
            on(each)
            assertInTheRow(each, "🙈 This tune has notes the flute doesn't have")
            assertWholeWords("🙈 This tune has notes the flute doesn't have")
            knob().assertDoesNotExist()
            book().assertDoesNotExist()
            word("Play").assertIsDisplayed()
        }
        // The next tap anywhere dismisses it and still does what it does.
        word("Play").performClick()
        assertEquals(1, refusedSeen)
        assertEquals(1, playToggles)
        word("🙈 This tune has notes the flute doesn't have").assertDoesNotExist()
        knob().assertIsDisplayed()
    }

    /**
     * Every refusal's line is whole in the column, over Play and under the keys, at twice the text on the three phones
     * (the final review of stage 2, m7: the shelf's line tests went with the shelf), in every language.
     */
    @Test
    fun every_refusal_is_whole_in_the_row_in_every_language_at_twice_the_text() {
        show(FluteUiState(score = score(twoNotes), refused = Refusal.NOT_A_TUNE), fontScale = 2f, view = FluteView.FIRST)
        val misses = mutableListOf<String>()
        for (locale in APP_LOCALES) {
            inLanguage(locale)
            val own = resources(locale)
            PHONES.forEach { each ->
                on(each)
                for (refusal in Refusal.entries) {
                    val text = own.getString(refusal.labelRes())
                    compose.runOnIdle { state.value = state.value.copy(refused = refusal) }
                    runCatching {
                        assertInside("$refusal", word(text).assertIsDisplayed())
                        assertWholeWords(text)
                        assertInTheRow("${locale.language} $each $refusal", text)
                    }.onFailure { misses += "${locale.language} $each $refusal: ${it.message ?: it}" }
                }
            }
        }
        assertNoMisses(misses)
    }

    /**
     * The final review of stage 2 (m2): the line goes when the finger lifts, not as it goes down, so nothing moves under a
     * finger held down (on the first screen since stage 5: the knob and the tab come back only at the lift).
     */
    @Test
    fun the_refusals_line_goes_at_the_lift_so_nothing_moves_under_the_finger() {
        phone = Phone(800, 360)
        show(FluteUiState(score = score(twoNotes), refused = Refusal.OFF_THE_FLUTE), view = FluteView.FIRST)
        val before = bounds(page())
        page().performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(600)
        page().performTouchInput { moveBy(Offset(0f, 1f)) }
        compose.mainClock.advanceTimeBy(400)
        assertEquals("the page stands still while it is held", before, bounds(page()))
        word("🙈 This tune has notes the flute doesn't have").assertExists()
        knob().assertDoesNotExist()
        page().performTouchInput { up() }
        compose.waitForIdle()
        assertEquals(1, refusedSeen)
        word("🙈 This tune has notes the flute doesn't have").assertDoesNotExist()
        knob().assertIsDisplayed()
    }

    /** A refusal that comes while a finger is down stands past that finger's lift: the line was not there to be seen. */
    @Test
    fun a_refusal_that_comes_under_a_held_finger_stays_at_its_lift() {
        phone = Phone(800, 360)
        show(FluteUiState(score = score(twoNotes)), view = FluteView.FIRST)
        page().performTouchInput { down(center) }
        compose.runOnIdle { state.value = state.value.copy(refused = Refusal.TOO_LONG) }
        page().performTouchInput { up() }
        compose.waitForIdle()
        assertEquals(0, refusedSeen)
        word("🙈 This tune is too long").assertExists()
    }

    // ---- Both parts in view (stage 5, the user: "why on first screen there is no room to show both notes lines?") ----

    @Test
    fun on_its_side_both_parts_are_in_view_at_rest_and_in_play_on_every_phone() {
        show(FluteUiState(score = duetTune), view = FluteView.FIRST)
        fun assertBoth(case: String) {
            PHONES.forEach { each ->
                on(each)
                val card = bounds(page())
                val inside = DpRect(card.left + 16.dp, card.top + 16.dp, card.right - 16.dp, card.bottom - 16.dp)
                val flute = bounds(compose.onNodeWithTag(FIRST_FLUTE_TAG, useUnmergedTree = true))
                val piano = bounds(compose.onNodeWithTag(PIANO_STAFF_TAG, useUnmergedTree = true))
                assertTrue("$case $each: the flute $flute inside the card $inside", flute.isInside(inside))
                assertTrue("$case $each: the piano $piano inside the card $inside", piano.isInside(inside))
                assertTrue("$case $each: the piano under the flute", piano.top >= flute.bottom - SLACK)
                compose.onNode(hasScrollAction() and hasTestTag(FIRST_SCREEN_TAG)).assertDoesNotExist()
            }
        }
        assertBoth("at rest")
        compose.runOnIdle { state.value = FluteUiState(score = duetTune, playing = Playing(0), playScore = null, pianoStep = 0) }
        compose.waitForIdle()
        assertBoth("in Play")
    }

    /**
     * With a piano a phone on its side has no names row, in Play too (2026-12-11, the user's pick A; the stage 5 review: at
     * the sideways scale the names were cut), and no marks row either (the same day, the user: "give it to music": the marks
     * stand only on Listen to me's page, which has no piano): their room goes to the music, the flute drawn at the size the
     * page gives it with neither row.
     */
    @Test
    fun on_its_side_a_duet_has_no_names_row_and_no_marks_row() {
        show(FluteUiState(score = duetTune), view = FluteView.FIRST)
        val atRest = mutableMapOf<Phone, Pair<DpRect, DpRect>>()
        PHONES.forEach { each ->
            on(each)
            atRest[each] = bounds(compose.onNodeWithTag(FIRST_FLUTE_TAG, useUnmergedTree = true)) to
                bounds(compose.onNodeWithTag(PIANO_STAFF_TAG, useUnmergedTree = true))
            val inner = PageGeometry.sidewaysInner(each.height.toFloat())
            val scale = PageGeometry.scale(inner, 0f, 0f, PianoGeometry.sidewaysHeight(duetTune), sideways = true)
            val flute = bounds(compose.onNodeWithTag(FIRST_FLUTE_TAG, useUnmergedTree = true))
            assertNear("$each: the flute's part with neither row", tuneStaffHeight(scale, namesRow = false, marksRow = false), flute.bottom - flute.top, tolerance = 1f)
            compose.onAllNodesWithTag(MARK_ROW_TAG, useUnmergedTree = true).assertCountEquals(0)
        }
        compose.runOnIdle { state.value = FluteUiState(score = duetTune, playing = Playing(0), playScore = null, pianoStep = 0) }
        compose.waitForIdle()
        PHONES.forEach { each ->
            on(each)
            compose.onAllNodesWithTag(NAME_TAG, useUnmergedTree = true).assertCountEquals(0)
            compose.onAllNodesWithTag(MARK_ROW_TAG, useUnmergedTree = true).assertCountEquals(0)
            // The page is the same at rest and in Play: nothing moves or resizes when Play starts.
            val (flute, piano) = atRest.getValue(each)
            assertEquals("$each: the flute's part in Play", flute, bounds(compose.onNodeWithTag(FIRST_FLUTE_TAG, useUnmergedTree = true)))
            assertEquals("$each: the piano's lines in Play", piano, bounds(compose.onNodeWithTag(PIANO_STAFF_TAG, useUnmergedTree = true)))
        }
    }

    /**
     * A turn in a duet's Play takes the names row away and brings it back (the review of 2026-12-11): upright the names, on its
     * side none, upright again the names, the tune playing on.
     */
    @Test
    fun a_turn_in_a_duets_play_takes_the_names_row_away_and_brings_it_back() {
        turnUpright()
        show(FluteUiState(score = duetTune, playing = Playing(0), playScore = null, pianoStep = 0), view = FluteView.FIRST)
        fun names() = compose.onAllNodesWithTag(NAME_TAG, useUnmergedTree = true)
        names().assertCountEquals(2)
        turnSideways()
        names().assertCountEquals(0)
        turnUpright()
        names().assertCountEquals(2)
        assertEquals(0, stops)
    }

    /** The flute alone on its side keeps its names row, and in Play every name is whole (the stage 5 review). */
    @Test
    fun on_its_side_the_flute_alone_keeps_its_names_and_every_one_is_whole() {
        show(FluteUiState(score = score(twoNotes), playing = Playing(0)), view = FluteView.FIRST)
        PHONES.forEach { each ->
            on(each)
            val names = compose.onAllNodes(hasParent(hasTestTag(NAME_TAG)) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true)
            names.assertCountEquals(2)
            for (i in 0 until 2) assertWhole("$each: the name of step $i", names[i])
        }
    }

    /**
     * A step widens for its name (2026-12-17, the user's pick B; the longest are Spanish's): on its side, in Play, every name of a
     * D major tune keeps its figure, "Fa♯³" and "Do♯⁴" from the key signature, and the high one drawn small, on every phone, in every
     * language; and of an A and an E major tune, whose "Sol♯" and "Re♯" are the widest names (the final review, 2026-12-18).
     */
    @Test
    fun on_its_side_every_languages_names_are_whole_in_play() {
        show(FluteUiState(score = keyTunes.getValue("D"), playing = Playing(0)), view = FluteView.FIRST)
        val misses = mutableListOf<String>()
        for ((key, tune) in keyTunes) {
            compose.runOnIdle { state.value = state.value.copy(score = tune) }
            for (locale in APP_LOCALES) {
                inLanguage(locale)
                PHONES.forEach { each ->
                    on(each)
                    runCatching { compose.assertStaffNamesWhole("$key major, ${locale.language} $each") }
                        .onFailure { misses += it.message ?: it.toString() }
                }
            }
        }
        assertNoMisses(misses)
    }

    /**
     * A tune a key: every note of the scale, written as the key has it, the key's signed notes first (upright, Play shows the first
     * seven steps), an octave's leap and a high one drawn small.
     */
    private val keyTunes: Map<String, Score> = mapOf(
        "D" to score(listOf(62, 64, 66, 67, 69, 71, 73, 74, 86, 96).map { note(it, HoldLength.QUARTER) }, key = KeySignature(2)),
        "A" to score(listOf(68, 80, 73, 78, 69, 71, 74, 76, 81, 92).map { note(it, HoldLength.QUARTER) }, key = KeySignature(3)),
        // D♯ written as the key has it: a sound alone is the app's one spelling, E♭ (`Pitch.of`).
        "E" to score(
            listOf(dSharp(4), dSharp(5)) + listOf(68, 66, 73, 64, 69, 71).map { note(it, HoldLength.QUARTER) } + dSharp(6) + note(76, HoldLength.QUARTER),
            key = KeySignature(4),
        ),
    )

    private fun dSharp(octave: Int) = Sounding(NotePitch(Letter.D, 1, octave), HoldLength.QUARTER.duration)

    /**
     * Listen to me's heard bubble widens into a pill where its name is not whole in the circle (2026-12-17, four more
     * languages): "Sol♯³" heard on a page drawn small on its side is whole, the arrow stands at the pill's edge as at the
     * circle's, and the pill keeps clear of the marks either side. An English "G♯⁴" stays round where the circle holds it
     * whole (411 dp tall), and is a pill too where the circle cut it (360 dp tall): one rule.
     */
    @Test
    fun a_heard_sol_sharp_is_whole_in_spanish() = assertHeardBubble(Locale.forLanguageTag("es") to Int.MAX_VALUE)

    @Test
    fun a_heard_g_sharp_is_whole_in_english_and_round_where_it_fits() = assertHeardBubble(Locale.ENGLISH to 411)

    /** The other four languages' heard name is whole too, the arrow at its edge and clear of the marks: whether it stands in a circle or a pill is its own width's. */
    @Test
    fun a_heard_name_is_whole_in_every_other_language() =
        assertHeardBubble(*(APP_LOCALES - listOf(Locale.ENGLISH, Locale.forLanguageTag("es"))).map<Locale, Pair<Locale, Int?>> { it to null }.toTypedArray())

    /**
     * Two wrong notes on neighbouring quarters, on the ended run's screen: the written names are short, so the steps did not widen,
     * and each heard name is whole in its pill all the same (the final review, 2026-12-18: the tests below hear the written note,
     * whose step had widened for it already).
     */
    @Test
    fun two_wrong_notes_side_by_side_keep_their_names_whole_in_every_language() {
        val tune = score(listOf(67, 69, 71, 72).map { note(it, HoldLength.QUARTER) })
        val ended = FluteUiState(
            score = tune,
            listening = Listening(index = 3, ended = true),
            marks = mapOf(0 to StepMark.FIRST_TRY, 1 to StepMark.OTHER, 2 to StepMark.OTHER, 3 to StepMark.FIRST_TRY),
            heardInstead = mapOf(1 to 68, 2 to 70),
        )
        show(ended, view = FluteView.FIRST)
        val misses = mutableListOf<String>()
        for (locale in APP_LOCALES) {
            inLanguage(locale)
            PHONES.forEach { each ->
                on(each)
                val names = compose.onAllNodes(hasParent(hasTestTag(MARK_BUBBLE_TAG)) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true)
                runCatching {
                    names.assertCountEquals(2)
                    for (i in 0 until 2) assertWhole("$locale $each: heard name $i", names[i])
                }.onFailure { misses += it.message ?: it.toString() }
                // Their rounded ends may meet: by up to 2.7 dp in fixed do on the phones 360 dp tall, 1.3 in English (measured at
                // the final review, 2026-12-18, and kept at the user's yes), never into a name.
                val pills = compose.onAllNodesWithTag(MARK_BUBBLE_TAG, useUnmergedTree = true)
                val (first, second) = (0 until 2).map { bounds(pills[it]) }.sortedBy { it.left }
                runCatching { assertTrue("$locale $each: the pills overlap by ${first.right - second.left}", first.right - second.left <= 3.dp) }
                    .onFailure { misses += it.message ?: it.toString() }
            }
        }
        assertNoMisses(misses)
    }

    /** Each of [cases] a language with the height from which the heard bubble is a circle, or none (null) to leave the shape to the name's width. */
    private fun assertHeardBubble(vararg cases: Pair<Locale, Int?>) {
        val tune = score(listOf(67, 68, 69, 71).map { note(it, HoldLength.QUARTER) })
        val heard = Listening(index = 1, heardNow = 68, pitch = Pitch.HIGH)
        show(FluteUiState(score = tune, marks = mapOf(0 to StepMark.FIRST_TRY), listening = heard), locale = cases.first().first, view = FluteView.FIRST)
        for ((locale, roundFrom) in cases) {
            inLanguage(locale)
            assertHeardBubbleOnEveryPhone(locale, roundFrom)
        }
    }

    private fun assertHeardBubbleOnEveryPhone(locale: Locale, roundFrom: Int?) {
        PHONES.forEach { each ->
            on(each)
            val bubble = bounds(compose.onNodeWithTag(MARK_BUBBLE_TAG, useUnmergedTree = true))
            val name = compose.onNode(hasParent(hasTestTag(MARK_BUBBLE_TAG)) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true)
            assertWhole("$locale $each: the heard name", name)
            val across = bubble.right - bubble.left
            val down = bubble.bottom - bubble.top
            if (roundFrom != null && each.height >= roundFrom) {
                assertEquals("$locale $each: a circle", down.value, across.value, SLACK.value)
            } else if (roundFrom != null) {
                assertTrue("$locale $each: a pill ($across x $down)", across > down + SLACK)
            }
            val arrow = bounds(compose.onNodeWithTag(PITCH_ARROW_TAG, useUnmergedTree = true))
            // Its middle half an arrow less a dp past the bubble's edge, as beside the circle (PITCH_ARROW_X).
            val past = (StaffGeometry.PITCH_ARROW_SIZE / 2 - 1) * down.value / StaffGeometry.MARKS_HEIGHT
            assertEquals("$locale $each: the arrow at the bubble's edge", bubble.right.value + past, (arrow.left + arrow.right).value / 2, SLACK.value)
            // The marks either side: each row's mark stands in its middle, as wide as a bubble at most.
            val all = compose.onAllNodesWithTag(MARK_ROW_TAG, useUnmergedTree = true)
            val rows = all.fetchSemanticsNodes().indices.map { bounds(all[it]).let { r -> (r.left + r.right) / 2 } }.sorted()
            val mine = rows.indexOfFirst { abs((it - (bubble.left + bubble.right) / 2).value) < 1f }
            assertTrue("$locale $each: the bubble under its step", mine > 0)
            assertTrue("$locale $each: clear of the star before", bubble.left >= rows[mine - 1] + down / 2 - SLACK)
            assertTrue("$locale $each: clear of the next mark's room", bubble.right <= rows[mine + 1] - down / 2 + SLACK)
        }
    }

    /**
     * A page with no names row (a duet on its side) draws no name, so no step widens for one (2026-12-17): a quarter stays
     * half a half note's room, drawn as small as it is, in every language (Spanish's names the longest).
     */
    @Test
    fun with_no_names_row_no_step_widens_in_any_language() {
        val duet = score(listOf(note(67, HoldLength.QUARTER), note(69, HoldLength.HALF))).copy(piano = duetTune.piano)
        show(FluteUiState(score = duet, pianoOpen = true), view = FluteView.FIRST)
        for (locale in APP_LOCALES) {
            inLanguage(locale)
            val own = resources(locale)
            val g = noteLabel(own, 67) + ", "
            val a = noteLabel(own, 69) + ", "
            PHONES.forEach { each ->
                on(each)
                compose.onAllNodesWithTag(NAME_TAG, useUnmergedTree = true).assertCountEquals(0)
                val quarter = width(compose.onNode(hasContentDescription(g, substring = true)))
                val half = width(compose.onNode(hasContentDescription(a, substring = true)))
                assertEquals("$locale $each: the half note twice the quarter", (half / 2).value, quarter.value, SLACK.value)
            }
        }
    }

    /** Ruling R2 of stage 5: on its side the corner pictures and the nap keys stand in a gutter left of the parts. */
    @Test
    fun the_corner_pictures_and_the_nap_keys_stand_in_the_gutter_clear_of_each_clef_and_the_first_step() {
        show(FluteUiState(score = duetTune), view = FluteView.FIRST)
        fun assertInTheGutter(case: String) {
            PHONES.forEach { each ->
                on(each)
                val flute = bounds(compose.onNodeWithTag(FIRST_FLUTE_TAG, useUnmergedTree = true))
                val piano = bounds(compose.onNodeWithTag(PIANO_STAFF_TAG, useUnmergedTree = true))
                for ((tag, part) in listOf(FLUTE_CORNER_TAG to flute, PIANO_CORNER_TAG to piano)) {
                    val corner = bounds(compose.onNodeWithTag(tag, useUnmergedTree = true))
                    assertTrue("$case $each: $tag $corner left of its part ${part.left}", corner.right + PageGeometry.CORNER_AIR.dp <= part.left + SLACK)
                }
                assertNear("$case $each: the parts start past the gutter", bounds(page()).left + 16.dp + PageGeometry.GUTTER.dp, flute.left)
            }
        }
        assertInTheGutter("at rest")
        compose.runOnIdle { state.value = FluteUiState(score = duetTune, playing = Playing(0), pianoStep = 0) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Flute").assertExists()
        assertInTheGutter("in Play")
    }

    @Test
    fun listen_to_me_of_a_duet_runs_on_the_flutes_page() {
        show(FluteUiState(score = duetTune, listening = Listening(index = 0)))
        compose.onNodeWithTag(PIANO_STAFF_TAG, useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag(PIANO_CORNER_TAG, useUnmergedTree = true).assertDoesNotExist()
        val scale = PageGeometry.scale(PageGeometry.sidewaysInner(phone.height.toFloat()), 0f, 0f, null, sideways = true)
        assertNear("the flute alone's size", tuneStaffHeight(scale), height(compose.onNodeWithContentDescription("Your tune, 2 notes")), tolerance = 1f)
    }

    /**
     * Under the least the card's column scrolls, Play and Listen to me stay where they are (ruling R3), and the scroll
     * reaches the page's end: the card, past the window at first, comes up to the margin with the piano's lines whole
     * inside it (the stage 5 review: a scroll that exists proves nothing of what it reaches).
     */
    @Test
    fun under_the_least_the_cards_column_scrolls_and_the_buttons_stay() {
        phone = Phone(640, 360)
        assertEquals(PianoGeometry.CARD, PianoGeometry.sidewaysHeight(crowdedDuet), 0.01f)
        show(FluteUiState(score = crowdedDuet), view = FluteView.FIRST)
        compose.onNode(hasScrollAction() and hasTestTag(FIRST_SCREEN_TAG)).assertExists()
        val listen = bounds(word("Listen to me"))
        assertNear("Listen to me's shadow ends at the margin", phone.height.dp - SidewaysGeometry.MARGIN.dp, listen.bottom + BIG_ACTION_DEPTH.dp)
        val window = phone.height.dp - SidewaysGeometry.MARGIN.dp
        val before = bounds(page())
        assertTrue("the card $before reaches past the window's $window before the scroll", before.bottom > window + SLACK)
        // To the scroll's end, as a finger would take it.
        compose.onNode(hasScrollAction() and hasTestTag(FIRST_SCREEN_TAG)).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 10_000f) }
        val card = bounds(page())
        val inside = DpRect(card.left + 16.dp, card.top + 16.dp, card.right - 16.dp, card.bottom - 16.dp)
        val piano = bounds(compose.onNodeWithTag(PIANO_STAFF_TAG, useUnmergedTree = true))
        assertTrue("scrolled, the piano's lines $piano inside the card $inside", piano.isInside(inside))
        assertNear("scrolled, the card's bottom at the margin", window, card.bottom)
        assertEquals("Listen to me stays where it was", listen, bounds(word("Listen to me")))
    }

    private companion object {
        const val RING = "Tempo ring, drag around it to change the speed"
        const val HINT = "👆 Tap or hold a note"
        const val CLEAR_NOTE = "🎵 Play one long, clear note"

        val PHONES = listOf(Phone(915, 411), Phone(800, 360), Phone(640, 360))

        /** A 412 x 915 phone upright: `SidewaysHost` takes the rail off the width, so it is added here. */
        val UPRIGHT = Phone(504, 915)

        /** Rounding of the forced density, in dp. */
        val SLACK = 1.dp

        val twoNotes = listOf(note(60, HoldLength.QUARTER), note(67, HoldLength.QUARTER))

        private fun pianoNote(midi: Int, hand: Hand) = PianoNote(NotePitch.of(midi), PianoTime.ZERO, PianoTime(PianoTime.PER_QUARTER * 2), hand)

        /** The two notes with a piano under them: a C chord, inside its staves. */
        val duetTune = score(twoNotes).copy(piano = PianoPart.of(listOf(pianoNote(48, Hand.LOWER), pianoNote(64, Hand.UPPER))))

        /**
         * Up to c⁴ with a piano reaching far over, under and between its staves, its lines at their most (150): on a 360 dp
         * phone under the least, 0.3, with no names row (since 2026-12-11, when G1 and C7 alone, 133, came to fit).
         */
        val crowdedDuet = score(listOf(note(72, HoldLength.QUARTER), note(96, HoldLength.QUARTER))).copy(
            piano = PianoPart.of(
                listOf(pianoNote(33, Hand.LOWER), pianoNote(67, Hand.LOWER), pianoNote(52, Hand.UPPER), pianoNote(93, Hand.UPPER)),
            ),
        )
    }

    // ---- The listening room on a phone on its side (the user's "3C" of 2026-11-10) ----

    // ---- The count-in's stepping stones (2026-11-28) ----

    private fun stones() = compose.onAllNodesWithTag(LEAD_STONE_TAG, useUnmergedTree = true)

    /**
     * The last stone of four on every phone on its side: one is left, under the animal, which stands at the row's second
     * place (the row has slid two beats), the breath beside it inside the card; a turn keeps all of it. A staff made anew
     * by the turn learns its width a frame late, and must still scroll to its place (the final review of 2026-11-28).
     */
    @Test
    fun on_its_side_the_stones_left_are_the_same_and_a_turn_keeps_them() {
        show(
            FluteUiState(
                score = score(twoNotes), listening = Listening(index = 0, countIn = true),
                beatPlace = Place(0, Duration.ZERO, stone = 3), beatLead = 4,
            ),
        )
        fun assertTheAnimalIsOnItsStone(where: String) {
            stones().assertCountEquals(1)
            val animal = bounds(compose.onNodeWithTag(WALKING_ANIMAL_TAG))
            val stone = bounds(stones()[0])
            val middle = (animal.left + animal.right) / 2
            val off = (stone.left + stone.right) / 2 - middle
            assertTrue("$where: the stone left is ${off} off the animal's middle", abs(off.value) <= 1f)
            assertTrue("$where: the stone $stone is under the animal $animal", stone.top > (animal.top + animal.bottom) / 2)
            // The staff's scale, read off the stone, which is 17 dp wide at rest: the second place is 48.5 dp at rest in.
            val scale = (stone.right - stone.left).value / StaffGeometry.STONE_WIDTH
            val row = bounds(compose.onNodeWithContentDescription("Your tune, 2 notes"))
            val place = (middle - row.left).value / scale
            assertTrue("$where: the animal stands $place dp at rest into the row, the second place is 48.5", abs(place - 48.5f) <= 1.5f)
            val face = bounds(compose.onNodeWithTag(LEAD_BREATH_TAG, useUnmergedTree = true))
            assertTrue("$where: the breath's top ${face.top} against the staff's ${row.top}", face.top >= row.top - 3.dp)
        }
        PHONES.forEach { each ->
            on(each)
            assertTheAnimalIsOnItsStone("$each")
        }
        turnUpright()
        assertTheAnimalIsOnItsStone("turned upright")
        turnSideways()
        assertTheAnimalIsOnItsStone("turned back")
        // Play counts in too (since 2026-11-28): the same picture, in the place a phone on its side gives Play.
        compose.runOnIdle { state.value = FluteUiState(score = score(twoNotes), playing = Playing(0, stone = 3), beatLead = 4) }
        compose.waitForIdle()
        PHONES.forEach { each ->
            on(each)
            assertTheAnimalIsOnItsStone("Play, $each")
        }
    }

    /** On its side the running line, the wrapped block, is said to a screen reader as upright (2026-12-02). */
    @Test
    fun on_its_side_the_running_line_is_said_to_a_screen_reader() {
        show(FluteUiState(score = score(twoNotes), listening = Listening(index = 0, countIn = true)))
        compose.assertAnnounced("🪈 Get ready: C4", said = "Get ready: C4")
        compose.runOnIdle { state.value = FluteUiState(score = score(twoNotes), listening = Listening(index = 0, hearing = Hearing.QUIET_UNCLEAR)) }
        compose.assertAnnounced("📱 Come closer to the phone", said = "Come closer to the phone")
    }

    /**
     * On its side the line stands in the row over the card since stage 5, as upright (it stood at the top of the right
     * column before), on every phone; no fingering shows on a running screen (since 2026-12-11).
     */
    @Test
    fun on_its_side_the_line_stands_in_the_row_over_the_card_and_no_fingering() {
        show(FluteUiState(score = score(twoNotes), listening = Listening(index = 0, countIn = true)))
        PHONES.forEach { each ->
            on(each)
            assertInTheRow(each, "🪈 Get ready: C4")
        }
        compose.runOnIdle { state.value = FluteUiState(score = score(twoNotes), listening = Listening(index = 0, wrong = WrongNote(0, 64))) }
        PHONES.forEach { each ->
            on(each)
            assertInTheRow(each, "👀 Check your fingers")
            assertWholeWords("👀 Check your fingers")
            compose.onNodeWithContentDescription("Fingering for C4").assertDoesNotExist()
        }
    }
}
