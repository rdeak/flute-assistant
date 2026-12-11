// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.bertlab.fluteassistant.domain.edit.HoldLength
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
import hr.bertlab.fluteassistant.domain.score.note
import hr.bertlab.fluteassistant.domain.score.score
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
import hr.bertlab.fluteassistant.ui.common.layoutOf
import hr.bertlab.fluteassistant.ui.common.needsDevice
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
    private var refusedSeen = 0

    private val Phone.keysWidth: Float get() = SidewaysGeometry.keysWidth(contentWidth)
    private val Phone.keyGap: Float get() = SidewaysGeometry.keyGap(contentWidth)
    private val Phone.keyHeight: Float get() = SidewaysGeometry.keyHeight(height.toFloat())
    private val Phone.keyWidth: Float get() = (keysWidth - 6 * keyGap) / 7
    private val Phone.toolWidth: Float get() = WritingKeysGeometry.toolWidth(keysWidth, keyGap, WritingKeysGeometry.TOOL_MAX_WIDTH)

    /** [FluteScreenTest]'s `show`, inside a phone on its side. */
    private fun show(initial: FluteUiState, locale: Locale = Locale.ENGLISH, fontScale: Float = 1f) {
        state = mutableStateOf(initial)
        // Upright the writing screen, where these tests hold their keys through a turn (since 2026-12-10).
        shown = ShownView(FluteView.WRITING)
        metronome = mutableStateOf(MetronomeUiState(config = MetronomeConfig(bpm = 120)))
        compose.setContent {
            LocaleProvider(locale) {
                SidewaysHost(width = phone.width, height = phone.height, fontScale = fontScale, sideways = sideways) {
                    FluteContent(
                        state = shown.of(state.value.ticked()),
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
    private fun book() = compose.onNodeWithContentDescription("Book: Lollipop, tap to choose another")
    private fun ring() = compose.onNodeWithContentDescription(RING)
    private fun staff() = compose.onNodeWithContentDescription("Your tune, 2 notes")

    /** [node] and the [shadow] under it are within the window of the phone on the screen now, which is the phone less the rail. */
    private fun assertInside(what: String, node: SemanticsNodeInteraction, shadow: Dp = 0.dp) = assertInside(phone, what, node, shadow)

    /** Text cut short still reads as displayed, so this asks the text's own layout. */
    private fun assertWhole(text: String) = assertFalse("$phone: \"$text\" is cut short", compose.layoutOf(text).hasVisualOverflow)

    /** Whole, and broken only between words: a word too wide for the line would be split inside it. */
    private fun assertWholeWords(text: String) = compose.assertWholeWords(phone, text)

    @Test
    fun writing_shows_every_key_and_both_buttons_on_every_phone() {
        show(FluteUiState(score = score(twoNotes)))
        PHONES.forEach { each ->
            on(each)
            listOf("C4", "B4", "Sharp or flat for the next note", "Join to the next note", "Rest", "Breathe", "Erase the last note").forEach { name ->
                assertInside(name, key(name).assertIsDisplayed(), shadow = 5.dp)
                // The letters one seventh of the row; the tools a sixth of what their groups' gaps leave (since stage 4).
                val wide = if (name == "C4" || name == "B4") each.keyWidth else each.toolWidth
                assertNearBySize("$each: $name's width", wide.dp, width(key(name)))
                assertNear("$each: $name's height", each.keyHeight.dp, height(key(name)))
            }
            listOf("Play", "Listen to me").forEach { name ->
                assertInside(name, word(name).assertIsDisplayed(), shadow = 8.dp)
                assertNear("$each: $name's height", 84.dp, height(word(name)))
                assertWhole(name)
            }
            assertInside("the knob", knob().assertIsDisplayed())
            assertInside("the book", book().assertIsDisplayed())
        }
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
            assertTrue("$each: Play under the keys", bounds(word("Play")).top >= bounds(key("Erase the last note")).bottom)
        }
    }

    /** The keys stand beside the staff with the two buttons under them, the board the user picked. */
    @Test
    fun the_staff_takes_the_room_the_keys_leave() {
        show(FluteUiState(score = score(twoNotes)))
        PHONES.forEach { each ->
            on(each)
            val staff = bounds(staff())
            val first = bounds(key("C4"))
            val last = bounds(key("B4"))
            assertNearBySize("$each: the keys' width", each.keysWidth.dp, last.right - first.left)
            assertNear("$each: the keys end at the margin", each.contentWidth.dp - 8.dp, last.right)
            // The card's inside ends the card's padding before the keys' margin.
            assertNear("$each: the staff ends at the card's padding", first.left - 8.dp - 16.dp, staff.right)
            assertNear("$each: the staff's height", TuneStaffHeight, staff.bottom - staff.top, tolerance = 3f)
            assertNear("$each: the staff's middle", (each.height / 2).dp, (staff.top + staff.bottom) / 2)
            assertNear("$each: the knob keeps its corner", 24.dp, bounds(knob()).left)
            assertNear("$each: the book keeps its corner", 24.dp, bounds(book()).left)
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

    @Test
    fun play_stays_left_of_listen_to_me() {
        show(FluteUiState(score = score(twoNotes)))
        PHONES.forEach { each ->
            on(each)
            val play = bounds(word("Play"))
            val listen = bounds(word("Listen to me"))
            val keys = bounds(key("C4"))
            assertTrue("$each: Play ends at ${play.right}, Listen to me starts at ${listen.left}", play.right < listen.left)
            // Under the keys, sharing their width, not under the staff.
            assertTrue("$each: Play starts at ${play.top}, the keys end at ${keys.bottom}", play.top >= keys.bottom)
            assertNear("$each: Play starts where the keys do", keys.left, play.left)
            assertNear("$each: Listen to me ends where the keys do", bounds(key("B4")).right, listen.right)
            assertNear("$each: they end 16 dp up, with the shadow's 8 under them", each.height.dp - 16.dp, play.bottom)
        }
        word("Play").performClick()
        word("Listen to me").performClick()
        assertEquals(1, playToggles)
        assertEquals(1, yourTurns)
    }

    @Test
    fun running_swaps_the_keys_for_stop() {
        show(FluteUiState(score = score(twoNotes), listening = Listening(index = 0)))
        fun assertRunning() {
            key("C4").assertDoesNotExist()
            key("Erase the last note").assertDoesNotExist()
            word("Play").assertDoesNotExist()
            word("Listen to me").assertDoesNotExist()
            val stop = bounds(word("Stop").assertIsDisplayed())
            assertTrue("Stop ends at ${stop.right}", phone.contentWidth.dp - stop.right <= 16.dp)
            assertNear("Stop's width", phone.column.dp, stop.right - stop.left)
            assertNear("Stop's height", 104.dp, stop.bottom - stop.top)
            assertNear("Stop's bottom", phone.height.dp - 16.dp, stop.bottom)
            assertTrue("the card ends at ${bounds(staff()).right}, Stop starts at ${stop.left}", bounds(staff()).right < stop.left)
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
        key("C4").assertIsDisplayed()
        word("Listen to me").assertIsDisplayed()
    }

    /** Stop takes Listen to me's corner, so after Your turn it is under the same thumb. */
    @Test
    fun stop_comes_up_in_listen_to_mes_corner() {
        show(FluteUiState(score = score(twoNotes)))
        val listen = bounds(word("Listen to me"))
        compose.runOnIdle { state.value = state.value.copy(listening = Listening(index = 0)) }
        compose.waitForIdle()
        val stop = bounds(word("Stop"))
        assertNear("the right edge", listen.right, stop.right)
        assertNear("the bottom", listen.bottom, stop.bottom)
    }

    /**
     * A tune up to c⁴ (2026-11-18) needs 320 dp of staff: on a phone 360 dp tall it is drawn a little smaller and fits its card.
     * Since stage 2 of the piano its c⁴ also keeps clear of the toggle (spec `2026-12-08-flute-piano-design.md`, "No flute note
     * goes under the toggle"), which draws it smaller on every phone: the card's content as the box.
     */
    @Test
    fun a_tune_up_to_c4_fits_its_card_on_every_phone() {
        val c4Place = 21 // c⁴'s place on the staff, c¹ = 0
        show(FluteUiState(score = score(listOf(note(72, HoldLength.QUARTER), note(96, HoldLength.QUARTER)))))
        PHONES.forEach { each ->
            on(each)
            assertInside("$each: the staff", staff())
            val height = each.height.toFloat()
            val scale = minOf(
                SidewaysGeometry.restingStaffScale(height, StaffGeometry.TOTAL_HEIGHT + StaffGeometry.HIGH_ROOM),
                StaffGeometry.belowToggle(SidewaysGeometry.innerHeight(height), c4Place),
            )
            assertNear("$each: the staff's height", tuneStaffHeight(scale, StaffGeometry.HIGH_ROOM), height(staff()), tolerance = 3f)
        }
    }

    @Test
    fun the_running_staff_is_as_big_as_the_height_lets_it() {
        show(FluteUiState(score = score(twoNotes), listening = Listening(index = 0)))
        PHONES.forEach { each ->
            on(each)
            val scale = SidewaysGeometry.runningStaffScale(each.height.toFloat(), StaffGeometry.TOTAL_HEIGHT)
            assertNear("$each: the staff's height", tuneStaffHeight(scale), height(staff()), tolerance = 4f)
            val staff = bounds(staff())
            assertInside("the staff", staff())
            assertNear("$each: the staff's middle", (each.height / 2).dp, (staff.top + staff.bottom) / 2)
            // The card keeps the room the column leaves: the card's right edge is the column's margin away.
            assertNear("$each: the staff ends at the card's padding", (each.cardWidth + 8f - 16f).dp, staff.right)
            assertInside("the knob", knob().assertIsDisplayed())
            assertInside("the book", book().assertIsDisplayed())
        }
    }

    @Test
    fun advice_wraps_in_the_column() {
        phone = Phone(640, 360)
        show(FluteUiState(score = score(twoNotes), listening = Listening(index = 0, hearing = Hearing.LOUD_UNCLEAR)))
        val advice = word(CLEAR_NOTE).assertIsDisplayed()
        assertWholeWords(CLEAR_NOTE)
        assertTrue("the advice is one line, it should wrap in the column", compose.layoutOf(CLEAR_NOTE).lineCount > 1)
        val box = bounds(advice)
        val stop = bounds(word("Stop"))
        assertTrue("the advice starts at ${box.left}, the column at ${stop.left}", box.left >= stop.left - SLACK)
        assertTrue("the advice ends at ${box.right}, the column at ${stop.right}", box.right <= stop.right + SLACK)
        assertTrue("the advice ends at ${box.bottom}, Stop starts at ${stop.top}", box.bottom <= stop.top)
        assertNear("the advice sits at the top of the column", 14.dp, box.top)
    }

    /** The Croatian advice's long words in the 100 dp column at large text: smaller, never cut. */
    private fun assertCroatianAdviceFits(fontScale: Float) {
        phone = Phone(640, 360)
        show(FluteUiState(score = score(twoNotes), listening = Listening(index = 0)), Locale.forLanguageTag("hr"), fontScale = fontScale)
        listOf(
            state.value.copy(listening = Listening(index = 0, hearing = Hearing.LOUD_UNCLEAR)) to "🎵 Odsviraj jedan dug, čist ton",
            state.value.copy(listening = Listening(index = 0, hearing = Hearing.QUIET_UNCLEAR)) to "📱 Dođi bliže mobitelu",
            state.value.copy(listening = Listening(index = 0, remark = StepMark.SHORT)) to "⏳ Prekratko, drži dulje",
            state.value.copy(listening = Listening(index = 0, remark = StepMark.SHORT, faded = true)) to "😮‍💨 Možda nema zraka? Udahni",
            state.value.copy(listening = Listening(index = 0, pitch = Pitch.HIGH)) to "⬇️ Malo niže",
            state.value.copy(listening = Listening(index = 0, pitch = Pitch.LOW)) to "⬆️ Malo više",
            state.value.copy(listening = Listening(index = 0, tongued = true)) to "✂️ Poveži ih, bez jezika",
            // The count-in's line, since 2026-11-28 "get ready" and longer than "Odsviraj c1" was.
            state.value.copy(listening = Listening(index = 0, countIn = true)) to "🪈 Pripremi se: c1",
            // The ended run's line, which took the old run's speed line's place (Task 12, 2026-11-27).
            state.value.copy(listening = Listening(index = 1, finishing = true, often = Often.LATE)) to "➡️ Često kasniš. Probaj sporije",
            state.value.copy(listening = Listening(index = 1, finishing = true, often = Often.EARLY)) to "⬅️ Često žuriš. Pričekaj otkucaj",
        ).forEach { (next, advice) ->
            compose.runOnIdle { state.value = next }
            compose.waitForIdle()
            word(advice).assertIsDisplayed()
            assertWholeWords(advice)
            assertTrue("the advice runs into Stop", bounds(word(advice)).bottom <= bounds(word("Stani")).top)
            // Stop keeps its own height: a column squeezes its last child.
            assertNear("$fontScale, \"$advice\": Stop's height", 104.dp, height(compose.onNode(hasClickAction() and hasText("Stani"))))
            assertInside("the advice", word(advice))
        }
    }

    @Test
    fun croatian_advice_fits_at_large_text() = assertCroatianAdviceFits(1.5f)

    /** The largest text size Android offers: the 12 sp floor is 24 dp tall there, as wide as the column's longest words allow. */
    @Test
    fun croatian_advice_fits_at_the_largest_text() = assertCroatianAdviceFits(2.0f)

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
        show(FluteUiState(score = score(twoNotes)))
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
        key("C4").assertIsDisplayed()
    }

    @Test
    fun the_speed_panel_fits_every_phone() {
        show(FluteUiState(score = score(twoNotes)))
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
        show(FluteUiState(score = score(twoNotes)))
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
    fun sideways_the_ended_runs_line_and_the_arrows_fit() {
        val ended = Listening(index = 1, finishing = true, often = Often.LATE)
        show(FluteUiState(score = score(twoNotes), listening = ended, marks = mapOf(0 to StepMark.EARLY, 1 to StepMark.LATE)), Locale.forLanguageTag("hr"), fontScale = 2f)
        val line = "➡️ Često kasniš. Probaj sporije"
        PHONES.forEach { each ->
            on(each)
            assertInside("the line", word(line).assertIsDisplayed())
            assertWholeWords(line)
            assertTrue("$each: the line runs into Stop", bounds(word(line)).bottom <= bounds(word("Stani")).top)
            assertInside("Stop", word("Stani"), shadow = 8.dp)
            key("c1, 1 doba, prerano").assertExists()
            key("g1, 1 doba, prekasno").assertExists()
        }
    }

    @Test
    fun a_touch_elsewhere_closes_the_panels_wheel() {
        show(FluteUiState(score = score(twoNotes)))
        knob().performClick()
        word("120").performClick()
        word("119").assertIsDisplayed()
        key("More beats").performClick()
        word("119").assertDoesNotExist()
        assertEquals(TimeSignature.FIVE_FOUR, chosenSignature)
    }

    @Test
    fun a_panel_stays_open_when_the_phone_turns() {
        show(FluteUiState(score = score(twoNotes)))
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
        show(FluteUiState(score = score(twoNotes)))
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
        // Inside the card, whose edge is the keys' margin away from the first key.
        assertTrue("the hint ends at ${hint.right}, the keys start at ${bounds(key("C4")).left}", hint.right <= bounds(key("C4")).left - 8.dp)
        assertNear("the card", 228.dp, bounds(key("C4")).left - 16.dp)
        word("Play").assertIsDisplayed().assertIsNotEnabled()
        word("Listen to me").assertIsDisplayed().assertIsNotEnabled()
        key("Erase the last note").assertIsNotEnabled()
        word("Play").performClick()
        word("Listen to me").performClick()
        assertEquals(0, playToggles)
        assertEquals(0, yourTurns)
    }

    @Test
    fun the_croatian_hint_stays_whole_at_large_text() {
        phone = Phone(640, 360)
        show(FluteUiState(), Locale.forLanguageTag("hr"), fontScale = 1.5f)
        word(HINT_HR).assertIsDisplayed()
        assertWholeWords(HINT_HR)
        assertTrue("the hint runs into the keys", bounds(word(HINT_HR)).right <= bounds(key("c1")).left - 8.dp)
    }

    @Test
    fun the_hint_stays_whole_at_large_text() {
        phone = Phone(640, 360)
        show(FluteUiState(), fontScale = 1.5f)
        word(HINT).assertIsDisplayed()
        assertWholeWords(HINT)
        assertTrue("the hint runs into the keys", bounds(word(HINT)).right <= bounds(key("C4")).left - 8.dp)
    }

    /** Review Focus 3: the words shrink in the narrow buttons rather than being cut. */
    @Test
    fun croatian_buttons_fit_at_large_text() {
        phone = Phone(640, 360)
        show(FluteUiState(score = score(twoNotes)), Locale.forLanguageTag("hr"), fontScale = 1.5f)
        listOf("Odsviraj", "Poslušaj me").forEach { name ->
            assertInside(name, word(name).assertIsDisplayed(), shadow = 8.dp)
            assertWhole(name)
            assertTrue("$name is under the keys", bounds(word(name)).top >= bounds(key("c1")).bottom)
        }
    }

    @Test
    fun croatian_stop_and_ok_fit_at_large_text() {
        phone = Phone(640, 360)
        show(FluteUiState(score = score(twoNotes)), Locale.forLanguageTag("hr"), fontScale = 1.5f)
        compose.onNodeWithContentDescription("Brzina: Zec, dodirni za promjenu").performClick()
        assertInside("OK", word("U redu").assertIsDisplayed(), shadow = 8.dp)
        assertWhole("U redu")
        word("U redu").performClick()
        compose.runOnIdle { state.value = state.value.copy(listening = Listening(index = 0)) }
        compose.waitForIdle()
        assertInside("Stop", word("Stani").assertIsDisplayed(), shadow = 8.dp)
        assertWhole("Stani")
    }

    // ---- Writing below the least height ----

    /**
     * Under 305 dp (329 with three rows, until 2026-11-18: the margins, the pills and the keys at their least, a gap and Play) the keys' column scrolls
     * rather than let the key rows run past it onto Play: the top row would stand above the page's
     * margin and the bottom one on Play. Both phones here are shorter than any the layout was drawn for.
     */
    @Test
    fun below_305_dp_tall_the_keys_scroll_and_stay_clear_of_play() {
        phone = Phone(640, 287)
        show(FluteUiState(score = score(twoNotes)))
        listOf(Phone(640, 287), Phone(640, 270)).forEach { each ->
            on(each)
            key("Octave 4").performScrollTo() // the column back at its top: the phone before scrolled it to Play
            val top = bounds(key("Octave 4"))
            val bottom = bounds(key("Sharp or flat for the next note"))
            val play = bounds(word("Play"))
            assertTrue("$each: the top key starts at ${top.top}, inside the page's 8 dp margin", top.top >= 8.dp - SLACK)
            assertTrue("$each: the lowest keys and their shadow end at ${bottom.bottom + 5.dp}, Play starts at ${play.top}", bottom.bottom + 5.dp <= play.top + SLACK)
            // Play and its shadow are past the window's end, so a child scrolls to them.
            word("Play").performScrollTo().assertIsDisplayed()
            word("Listen to me").assertIsDisplayed()
        }
    }

    /** A little over the least height the keys and Play need, the column fits and does not scroll. */
    @Test
    fun just_over_305_dp_tall_nothing_needs_to_scroll() {
        phone = Phone(640, 307)
        show(FluteUiState(score = score(twoNotes)))
        assertInside("Play", word("Play").assertIsDisplayed(), shadow = 8.dp)
        assertInside("the first pill", key("Octave 4"))
        assertInside("the last tool", key("Erase the last note"), shadow = 5.dp)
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
    fun the_microphone_cards_way_back_is_whole_in_croatian_at_large_text() {
        phone = Phone(640, 360)
        show(FluteUiState(score = score(twoNotes), micDenied = true, micBlocked = true), Locale.forLanguageTag("hr"), fontScale = 1.5f)
        listOf("Postavke", "Ne sad", "Da").forEach { name ->
            assertInside(name, word(name).assertIsDisplayed(), shadow = 8.dp)
            assertWhole(name)
        }
        word("Ne sad").performClick()
        assertEquals(1, micDismissals)
    }

    // ---- The book button and a refused file (since 2026-12-10) ----

    /** FluteScreenTest's until stage 3, when upright running became the first screen's, with its tab: on its side alone now. */
    @Test
    fun the_book_button_sits_under_the_clef_left_of_the_notes_while_the_tune_runs() {
        show(FluteUiState(score = score(listOf(note(60, HoldLength.QUARTER))), playing = Playing(0)))
        // The node is the book's cover, the pressable part; its page edges stand 6 dp further right.
        val cover = compose.onNodeWithContentDescription("Book: Lollipop, tap to choose another").getBoundsInRoot()
        val bookRight = cover.right + 6.dp
        val tuneRow = compose.onNodeWithContentDescription("Your tune, 1 note").getBoundsInRoot()
        val signature = compose.onNodeWithContentDescription("Time signature 4/4").getBoundsInRoot()
        assertTrue("the book $cover should sit below the time signature $signature", cover.top >= signature.bottom - 1.dp)
        assertTrue("the book, page edges and all, ending at $bookRight, should end before the notes start $tuneRow", bookRight <= tuneRow.left + 1.dp)
        assertNear("the cover's width", 48.dp, cover.right - cover.left, 0.5f)
        assertNear("the cover's height", 64.dp, cover.bottom - cover.top, 0.5f)
    }

    /** FluteScreenTest's until stage 3, when upright running became the first screen's, whose tab has no shadow. */
    @Test
    fun the_faded_knob_and_book_keep_their_whole_shadow_while_the_tune_runs() {
        needsDevice()
        show(FluteUiState(score = score(twoNotes), listening = Listening(index = 0)))
        compose.assertWholeShadowUnder(compose.onNodeWithContentDescription("Speed: Rabbit, tap to change"), 5.dp)
        compose.assertWholeShadowUnder(compose.onNodeWithContentDescription("Book: Lollipop, tap to choose another"), 5.dp)
    }

    /**
     * FluteScreenTest's until 2026-12-11, when upright the run's words took the knob's row: on its side the knob stays while
     * the tune runs, its drum kept and its badge's animal away on the staff, so a change of speed changes nothing on it.
     */
    @Test
    fun the_knob_keeps_its_drum_and_loses_its_animal_while_the_tune_runs() {
        needsDevice()
        show(FluteUiState(score = score(twoNotes), listening = Listening(index = 0)))
        val rabbit = compose.onNodeWithContentDescription("Speed: Rabbit, tap to change").captureToImage().toPixelMap()
        compose.runOnIdle { metronome.value = MetronomeUiState(config = MetronomeConfig(bpm = 60)) }
        val turtle = compose.onNodeWithContentDescription("Speed: Turtle, tap to change").captureToImage().toPixelMap()
        for (x in 0 until rabbit.width) {
            for (y in 0 until rabbit.height) assertEquals("($x, $y) should not follow the speed", rabbit[x, y], turtle[x, y])
        }
        // An empty disc is one colour inside its ring; the drum is not.
        val middle = rabbit.width / 3 until rabbit.width * 2 / 3
        val colours = middle.flatMap { x -> middle.map { y -> rabbit[x, y] } }.toSet()
        assertTrue("the drum should stay on the knob, found ${colours.size} colour(s)", colours.size > 1)
    }

    @Test
    fun the_book_button_opens_the_slot_drawer() {
        show(FluteUiState(score = score(twoNotes)))
        book().performClick()
        assertEquals(1, slotOpens)
        // The drawer itself is the view model's ([FluteUiState.drawer]): `SlotDrawerTest`.
        key("C4").assertIsDisplayed()
    }

    @Test
    fun a_refusals_line_stands_in_the_column() {
        show(FluteUiState(score = score(twoNotes), refused = Refusal.OFF_THE_FLUTE))
        PHONES.forEach { each ->
            on(each)
            val line = word("🙈 This tune has notes the flute doesn't have")
            assertInside("the refusal's line", line.assertIsDisplayed())
            assertWholeWords("🙈 This tune has notes the flute doesn't have")
            // In the column of keys and buttons, over Play, clear of the staff's card.
            val at = bounds(line)
            val play = bounds(word("Play"))
            val c4 = bounds(key("C4"))
            val card = bounds(compose.onNodeWithTag(FLUTE_STAGE_TAG))
            assertTrue("$each: the line $at over Play $play", at.bottom <= play.top + SLACK)
            assertTrue("$each: the line $at under the keys $c4", at.top >= c4.bottom - SLACK)
            assertTrue("$each: the line $at right of the card $card", at.left >= card.right)
            key("C4").assertIsDisplayed()
        }
        // The next tap anywhere dismisses it and still does what it does.
        key("C4").performClick()
        assertEquals(1, refusedSeen)
        word("🙈 This tune has notes the flute doesn't have").assertDoesNotExist()
    }

    /**
     * Every refusal's line is whole in the column, over Play and under the keys, at twice the text on the three phones
     * (the final review of stage 2, m7: the shelf's line tests went with the shelf). English and Croatian below.
     */
    @Test
    fun every_refusal_is_whole_in_the_column_at_twice_the_text() = everyRefusalFits(Locale.ENGLISH, REFUSALS_EN, "C4")

    @Test
    fun every_refusal_is_whole_in_the_column_in_croatian_at_twice_the_text() = everyRefusalFits(Locale.forLanguageTag("hr"), REFUSALS_HR, "c1")

    private fun everyRefusalFits(locale: Locale, lines: Map<Refusal, String>, lowest: String) {
        show(FluteUiState(score = score(twoNotes), refused = Refusal.NOT_A_TUNE), locale = locale, fontScale = 2f)
        PHONES.forEach { each ->
            on(each)
            lines.forEach { (refusal, text) ->
                compose.runOnIdle { state.value = state.value.copy(refused = refusal) }
                val line = word(text)
                assertInside("$refusal", line.assertIsDisplayed())
                assertWholeWords(text)
                val at = bounds(line)
                val play = bounds(compose.onNodeWithText(if (locale.language == "hr") "Odsviraj" else "Play"))
                assertTrue("$each $refusal: the line $at over Play $play", at.bottom <= play.top + SLACK)
                assertTrue("$each $refusal: the line $at under the keys", at.top >= bounds(key(lowest)).bottom - SLACK)
            }
        }
    }

    /**
     * The final review of stage 2 (m2): the line goes when the finger lifts, not as it goes down, so the keys that take its
     * room back do not move under a finger that holds one (a held 💤 whose finger left its moved bounds would end early).
     */
    @Test
    fun the_refusals_line_goes_at_the_lift_so_no_key_moves_under_the_finger() {
        phone = Phone(800, 360)
        show(FluteUiState(score = score(twoNotes), refused = Refusal.OFF_THE_FLUTE))
        val before = bounds(key("Rest"))
        key("Rest").performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(600)
        key("Rest").performTouchInput { moveBy(Offset(0f, 1f)) }
        compose.mainClock.advanceTimeBy(400)
        assertEquals("the rest key stands still while it is held", before, bounds(key("Rest")))
        word("🙈 This tune has notes the flute doesn't have").assertExists()
        assertEquals(listOf("press"), restEvents)
        key("Rest").performTouchInput { up() }
        compose.waitForIdle()
        assertEquals(listOf("press", "release"), restEvents)
        assertEquals(1, refusedSeen)
        word("🙈 This tune has notes the flute doesn't have").assertDoesNotExist()
    }

    /** A refusal that comes while a finger is down stands past that finger's lift: the line was not there to be seen. */
    @Test
    fun a_refusal_that_comes_under_a_held_finger_stays_at_its_lift() {
        phone = Phone(800, 360)
        show(FluteUiState(score = score(twoNotes)))
        key("G4").performTouchInput { down(center) }
        compose.runOnIdle { state.value = state.value.copy(refused = Refusal.TOO_LONG) }
        key("G4").performTouchInput { up() }
        compose.waitForIdle()
        assertEquals(0, refusedSeen)
        word("🙈 This tune is too long").assertExists()
    }

    private companion object {
        const val RING = "Tempo ring, drag around it to change the speed"
        const val HINT = "👆 Tap or hold a note"
        const val HINT_HR = "👆 Dodirni ili drži notu"
        const val CLEAR_NOTE = "🎵 Play one long, clear note"

        val PHONES = listOf(Phone(915, 411), Phone(800, 360), Phone(640, 360))

        /** A 412 x 915 phone upright: `SidewaysHost` takes the rail off the width, so it is added here. */
        val UPRIGHT = Phone(504, 915)

        /** Rounding of the forced density, in dp. */
        val SLACK = 1.dp

        val twoNotes = listOf(note(60, HoldLength.QUARTER), note(67, HoldLength.QUARTER))

        val REFUSALS_EN = mapOf(
            Refusal.NOT_A_TUNE to "🙈 The app can't read this file",
            Refusal.NOT_WRITTEN_YET to "🙈 The app can't write this tune yet",
            Refusal.OFF_THE_FLUTE to "🙈 This tune has notes the flute doesn't have",
            Refusal.TOO_LONG to "🙈 This tune is too long",
        )
        val REFUSALS_HR = mapOf(
            Refusal.NOT_A_TUNE to "🙈 Aplikacija ne može pročitati ovu datoteku",
            Refusal.NOT_WRITTEN_YET to "🙈 Aplikacija još ne zna zapisati ovu pjesmu",
            Refusal.OFF_THE_FLUTE to "🙈 Ova pjesma ima note koje flauta nema",
            Refusal.TOO_LONG to "🙈 Ova je pjesma preduga",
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
     * On its side the line stands at the top of the right column, as the advice does, on every phone; the fingering
     * does not show there: the column is 116 dp wide and the diagram would be about 23 dp tall.
     */
    @Test
    fun on_its_side_the_room_is_the_line_in_the_column_and_no_fingering() {
        show(FluteUiState(score = score(twoNotes), listening = Listening(index = 0, countIn = true)))
        PHONES.forEach { each ->
            on(each)
            val stop = bounds(word("Stop"))
            val prompt = bounds(word("🪈 Get ready: C4").assertIsDisplayed())
            assertTrue("$each: the prompt $prompt is in the column of Stop $stop", prompt.left >= stop.left - SLACK && prompt.right <= stop.right + SLACK && prompt.bottom <= stop.top)
        }
        compose.runOnIdle { state.value = FluteUiState(score = score(twoNotes), listening = Listening(index = 0, wrong = WrongNote(0, 64))) }
        PHONES.forEach { each ->
            on(each)
            val stop = bounds(word("Stop"))
            val check = bounds(word("👀 Check your fingers").assertIsDisplayed())
            assertTrue("$each: the line $check is in the column of Stop $stop", check.left >= stop.left - SLACK && check.right <= stop.right + SLACK && check.bottom <= stop.top)
            assertWholeWords("👀 Check your fingers")
            compose.onNodeWithContentDescription("Fingering for C4").assertDoesNotExist()
        }
    }
}
