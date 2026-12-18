// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import android.content.res.Configuration
import android.content.res.Resources
import android.os.LocaleList
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasNoClickAction
import androidx.compose.ui.test.hasParent
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.edit.HoldLength
import hr.bertlab.fluteassistant.domain.edit.Part
import hr.bertlab.fluteassistant.domain.flute.ChosenPart
import hr.bertlab.fluteassistant.domain.flute.Listening
import hr.bertlab.fluteassistant.domain.flute.Often
import hr.bertlab.fluteassistant.domain.flute.Refusal
import hr.bertlab.fluteassistant.domain.flute.StepMark
import hr.bertlab.fluteassistant.domain.flute.WrongNote
import hr.bertlab.fluteassistant.domain.listen.Hearing
import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import hr.bertlab.fluteassistant.domain.perform.Performance
import hr.bertlab.fluteassistant.domain.score.Articulation
import hr.bertlab.fluteassistant.domain.score.Hairpin
import hr.bertlab.fluteassistant.domain.score.Hand
import hr.bertlab.fluteassistant.domain.score.Loudness
import hr.bertlab.fluteassistant.domain.score.Marks
import hr.bertlab.fluteassistant.domain.score.PianoNote
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.note
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.ui.APP_LOCALES
import hr.bertlab.fluteassistant.ui.common.BackKey
import hr.bertlab.fluteassistant.ui.common.LocaleProvider
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import hr.bertlab.fluteassistant.ui.common.SAY_ANEW_MS
import hr.bertlab.fluteassistant.ui.common.StageCorner
import hr.bertlab.fluteassistant.ui.common.StagePadding
import hr.bertlab.fluteassistant.ui.common.UprightHost
import hr.bertlab.fluteassistant.ui.common.assertNear
import hr.bertlab.fluteassistant.ui.common.assertNearBySize
import hr.bertlab.fluteassistant.ui.common.assertSameBounds
import hr.bertlab.fluteassistant.ui.common.assertWhole
import hr.bertlab.fluteassistant.ui.common.assertWholeWords
import hr.bertlab.fluteassistant.ui.common.bounds
import hr.bertlab.fluteassistant.ui.common.isInside
import hr.bertlab.fluteassistant.ui.common.labelRes
import hr.bertlab.fluteassistant.ui.common.needsDevice
import hr.bertlab.fluteassistant.ui.common.noteLabel
import hr.bertlab.fluteassistant.ui.metronome.MetronomeUiState
import hr.bertlab.fluteassistant.ui.theme.FluteAssistantTheme
import hr.bertlab.fluteassistant.ui.theme.FluteTheme
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The first screen (since 2026-12-10, spec `2026-12-10-flute-tab-redesign-design.md`, "The first screen (upright)"; plan,
 * Task 3): the knob alone on the speed row, the page with the tune (no names at rest), the piano's half or the 🎹 ＋ strip,
 * the tune's tab on the page's top edge (since stage 2), and Play and Listen to me. A tap on the lines opens writing.
 */
@RunWith(AndroidJUnit4::class)
class FluteFirstScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private lateinit var state: MutableState<FluteUiState>
    private lateinit var shown: ShownView
    private val writeOpens = mutableListOf<Part>()
    private var speedOpens = 0
    private var slotOpens = 0
    private var loadOpens = 0
    private var refusedSeen = 0
    private var stops = 0
    private var fluteNaps = 0
    private var pianoNaps = 0
    private val back = BackKey()

    /** The A55's tab as the plan's table counts it, and the least tab on a 360 dp phone. */
    private val a55 = DpSize(412.dp, 651.dp)
    private val least = DpSize(360.dp, 618.dp)

    /** Fourteen quarter notes from c¹, each its own name: long enough to scroll on any phone. */
    private val long: Score = score((0 until 14).map { note(listOf(60, 62, 64, 65, 67, 69, 71)[it % 7] + 12 * (it / 7), HoldLength.QUARTER) })

    private val twoNotes: Score = score(listOf(note(67, HoldLength.QUARTER), note(69, HoldLength.HALF)))

    /** A piano under [long]: a beat each, its upper hand [long]'s own note and its lower C3, so only its first has a C4. */
    private val longPiano: PianoPart = PianoPart.of(
        (0 until 14).flatMap { beat ->
            val at = PianoTime(beat * PianoTime.PER_QUARTER)
            val quarter = PianoTime(PianoTime.PER_QUARTER)
            val upper = listOf(60, 62, 64, 65, 67, 69, 71)[beat % 7] + 12 * (beat / 7)
            listOf(PianoNote(Pitch.of(upper), at, quarter, Hand.UPPER), PianoNote(Pitch.of(48), at, quarter, Hand.LOWER))
        },
    )

    /** A piano under [twoNotes]: a chord a beat in both hands, three beats. */
    private val piano: PianoPart = PianoPart.of(
        (0 until 3).flatMap { beat ->
            val at = PianoTime(beat * PianoTime.PER_QUARTER)
            val quarter = PianoTime(PianoTime.PER_QUARTER)
            listOf(PianoNote(Pitch.of(60), at, quarter, Hand.UPPER), PianoNote(Pitch.of(48), at, quarter, Hand.LOWER))
        },
    )

    /** The tab's size, the language and the text's scale. */
    private data class Frame(val size: DpSize, val locale: Locale, val fontScale: Float)

    private lateinit var frame: MutableState<Frame>

    /** Shows [initial] on the first screen; a second call in a test changes what the one content shows. */
    private fun show(initial: FluteUiState, size: DpSize = a55, locale: Locale = Locale.ENGLISH, fontScale: Float = 1f) {
        writeOpens.clear()
        if (::state.isInitialized) {
            compose.runOnIdle {
                state.value = initial
                frame.value = Frame(size, locale, fontScale)
                shown.view = FluteView.FIRST
            }
            compose.waitForIdle()
            return
        }
        state = mutableStateOf(initial)
        frame = mutableStateOf(Frame(size, locale, fontScale))
        shown = ShownView(FluteView.FIRST)
        compose.setContent {
            back.Watch()
            val now = frame.value
            UprightHost(now.size, now.fontScale) {
                LocaleProvider(now.locale) {
                    Box(Modifier.fillMaxSize().testTag(TAB)) {
                        FluteContent(
                            state = shown.of(state.value).ticked().pianoOpened(),
                            metronome = MetronomeUiState(config = MetronomeConfig(bpm = 120, timeSignature = state.value.score.time)),
                            actions = FluteActions(
                                onWriteOpen = {
                                    writeOpens += it
                                    shown.openWriting(it)
                                },
                                onWriteDone = { shown.view = FluteView.FIRST },
                                onPart = { shown.part = it },
                                onSpeedOpen = {
                                    speedOpens++
                                    shown.view = FluteView.SPEED
                                },
                                onSpeedDone = { shown.view = FluteView.FIRST },
                                onSlotsOpen = { slotOpens++ },
                                onLoadOpen = { loadOpens++ },
                                onRefusedSeen = {
                                    refusedSeen++
                                    state.value = state.value.copy(refused = null)
                                },
                                onStop = { stops++ },
                                onFluteNap = { fluteNaps++ },
                                onPianoNap = { pianoNaps++ },
                            ),
                        )
                    }
                }
            }
        }
    }

    /** The words of [locale]'s own resources: what the screen shows when the phone speaks it. */
    private fun resources(locale: Locale): Resources {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        return base.createConfigurationContext(Configuration(base.resources.configuration).apply { setLocales(LocaleList(locale)) }).resources
    }

    /** What [locale] says of [id], a string with one `%1$s`, before and after it: the part a node's description holds whatever goes in the gap. */
    private fun around(locale: Locale, id: Int): Pair<String, String> =
        resources(locale).getString(id).split("%1\$s", limit = 2).let { it[0] to it[1] }

    /** The misses of a loop over languages and cases, or all at once: the test asserts it empty at its end. */
    private fun assertNoMisses(misses: List<String>) = assertTrue("${misses.size} misses:\n${misses.joinToString("\n")}", misses.isEmpty())

    private fun knob() = compose.onNodeWithContentDescription("Speed: Rabbit, tap to change")
    private fun page() = compose.onNodeWithTag(FLUTE_PAGE_TAG)

    /**
     * [words] stand in the row over the page, the knob's and the tab's place at rest (since 2026-12-11): under the tab's top,
     * over the page's top edge, within the page's width.
     */
    private fun assertInTheTopRow(case: String, words: DpRect) {
        val screen = bounds(compose.onNodeWithTag(FIRST_SCREEN_TAG))
        val page = bounds(page())
        assertTrue("$case: $words under the tab's top ${screen.top}", words.top >= screen.top - 0.5.dp)
        assertTrue("$case: $words over the page's top ${page.top}", words.bottom <= page.top + 0.5.dp)
        assertTrue("$case: $words within the page's width $page", words.left >= page.left - 0.5.dp && words.right <= page.right + 0.5.dp)
    }
    private fun play() = compose.onNodeWithText("Play")
    private fun fluteRow(notes: Int) = compose.onNodeWithContentDescription(if (notes == 1) "Your tune, 1 note" else "Your tune, $notes notes")

    /**
     * The steps of the flute's row now laid out, left to right, by what a screen reader hears of each. Only placed ones: on a
     * device the row composes the next step ahead of a scroll (prefetch) and leaves it unplaced at the row's left edge.
     */
    private fun steps(notes: Int): List<Pair<Dp, String>> =
        compose.onAllNodes(hasParent(hasContentDescription(if (notes == 1) "Your tune, 1 note" else "Your tune, $notes notes")))
            .fetchSemanticsNodes()
            .filter { it.layoutInfo.isPlaced }
            .mapNotNull { node ->
                val key = androidx.compose.ui.semantics.SemanticsProperties.ContentDescription
                val said = if (key in node.config) node.config[key].firstOrNull() else null
                if (said == null) return@mapNotNull null
                with(compose.density) { node.boundsInRoot.left.toDp() } to said
            }
            .sortedBy { it.first.value }

    /** The piano writing row's steps now laid out, left to right, by what a screen reader hears of each. */
    private fun pianoSteps(steps: Int): List<String> = pianoStepsAt(steps).map { it.second }

    /** The same, each with its left edge; placed ones only, as [steps]. */
    private fun pianoStepsAt(steps: Int): List<Pair<Dp, String>> =
        compose.onAllNodes(hasParent(hasContentDescription("Your piano, $steps notes")))
            .fetchSemanticsNodes()
            .filter { it.layoutInfo.isPlaced }
            .mapNotNull { node ->
                val key = androidx.compose.ui.semantics.SemanticsProperties.ContentDescription
                val said = if (key in node.config) node.config[key].firstOrNull() else null
                said?.takeIf { it.isNotEmpty() }?.let { with(node.layoutInfo.density) { node.boundsInRoot.left.toDp() } to it }
            }
            .sortedBy { it.first }

    /** The step the row shows first: the leftmost it has laid out. */
    private fun firstStep(notes: Int): String = steps(notes).first().second

    @Test
    fun the_first_screen_shows_the_knob_the_page_and_play_and_no_key() {
        show(FluteUiState(score = twoNotes))
        compose.onNodeWithTag(FIRST_SCREEN_TAG).assertExists()
        knob().assertIsDisplayed()
        page().assertIsDisplayed()
        play().assertIsDisplayed()
        compose.onNodeWithText("Listen to me").assertIsDisplayed()
        compose.onNodeWithContentDescription("Flute keys").assertDoesNotExist()
        compose.onNodeWithContentDescription("Erase the last note").assertDoesNotExist()
        compose.onNodeWithContentDescription("Write the flute").assertDoesNotExist() // the toggle is writing's
        // The knob stands on the speed row over the page, not in it.
        assertTrue(bounds(knob()).bottom <= bounds(page()).top + 0.5.dp)
    }

    @Test
    fun no_note_name_is_drawn_at_rest() {
        show(FluteUiState(score = twoNotes))
        fluteRow(2).assertExists()
        compose.onAllNodesWithTag(NAME_PILL_TAG, useUnmergedTree = true).assertCountEquals(0)
        // The names' room stays: the flute's part is as tall as the running one's at this scale.
        val s = PageGeometry.scale(PageGeometry.pageInner(651f), 0f, 0f, piano = null)
        assertNear("the flute's part", tuneStaffHeight(s), bounds(compose.onNodeWithTag(FIRST_FLUTE_TAG)).let { it.bottom - it.top })
    }

    @Test
    fun no_bar_tick_stands_in_the_names_room_at_rest() {
        // The bar lines' ticks through the names go with the names: the room stays blank (the stage 1 gate's screenshots
        // showed a tick under each bar line on the first screen). Writing draws them, with its names.
        show(FluteUiState(score = long), least)
        compose.onAllNodesWithTag(NAME_BAR_TAG, useUnmergedTree = true).assertCountEquals(0)
        compose.runOnIdle { shown.view = FluteView.WRITING }
        compose.waitForIdle()
        assertTrue("writing draws them", compose.onAllNodesWithTag(NAME_BAR_TAG, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    fun a_tap_on_the_flutes_lines_opens_writing_with_the_flute() {
        show(FluteUiState(score = twoNotes))
        compose.onNodeWithContentDescription("G4, 1 beat").performClick()
        assertEquals(listOf(Part.FLUTE), writeOpens)
    }

    /**
     * Only the lines open writing (since 2026-12-17, the user: "edit should be trigger just when user taps notes lines notihing
     * else, now it trigger edit even when user tap around notes lines"): the band from just over the top line, or a higher head,
     * to just under the bottom line, or a lower head ([StaffGeometry.tapBand]), the staff's whole width, the clef and the lines
     * past the last note too. The air over and under it, the names' room with its words, the marks row and the page's padding
     * open nothing; with a piano its lines write the piano and the divider nothing.
     */
    @Test
    fun only_a_tap_on_the_lines_opens_writing() {
        val wrong = mutableListOf<String>()
        fun tapAt(what: String, state: FluteUiState, x: Dp, y: Dp, part: Part?) {
            show(state)
            val at = bounds(page())
            page().performTouchInput { click(Offset((x - at.left).toPx(), (y - at.top).toPx())) }
            compose.waitForIdle()
            if (writeOpens != listOfNotNull(part)) wrong += "$what: opened $writeOpens, not ${listOfNotNull(part)}"
        }
        val alone = FluteUiState(score = twoNotes)
        show(alone)
        val flute = bounds(compose.onNodeWithTag(FIRST_FLUTE_TAG))
        val card = bounds(page())
        // Drawn at the page's scale, read off the flute's height: a plain tune has no room over it or under it.
        val s = (flute.bottom - flute.top) / tuneStaffHeight(1f)
        val band = StaffGeometry.tapBand(twoNotes.line.items, under = 0f)
        val top = flute.top + (band.start * s).dp
        val foot = flute.top + (band.endInclusive * s).dp
        val note = bounds(compose.onNodeWithContentDescription("G4, 1 beat")).let { (it.left + it.right) / 2 }
        val middle = flute.top + (StaffGeometry.MIDDLE_LINE_Y * s).dp
        tapAt("a note, just under the band's top", alone, note, top + 3.dp, Part.FLUTE)
        tapAt("a note, just over the band's foot", alone, note, foot - 3.dp, Part.FLUTE)
        tapAt("the clef", alone, flute.left + (StaffGeometry.CLEF_X * s).dp, middle, Part.FLUTE)
        tapAt("the lines past the last note", alone, flute.right - 20.dp, middle, Part.FLUTE)
        tapAt("over a note, just over the band", alone, note, top - 3.dp, null)
        tapAt("under a note, just under the band", alone, note, foot + 3.dp, null)
        tapAt("the names' room and its words", alone, note, flute.top + ((StaffGeometry.NAMES_TOP + StaffGeometry.PILL_HEIGHT / 2) * s).dp, null)
        tapAt("the air over the staff", alone, note, (card.top + StagePadding + flute.top) / 2, null)
        // The staff's box ends where the 🎹 ＋ strip starts: under its names, its empty marks row is the air under the lines.
        tapAt("the marks row under the names", alone, note, flute.bottom - 4.dp, null)
        tapAt("the page's padding beside the lines", alone, card.left + StagePadding / 2, middle, null)
        // A tune over c³ is drawn lower by the room its high notes need: the band goes down with the lines.
        val high = FluteUiState(score = score(listOf(note(67, HoldLength.QUARTER), note(91, HoldLength.HALF))))
        show(high)
        val room = StaffGeometry.roomOver(high.score.line.items)
        assertTrue("room over g³: $room", room > 0f)
        val highFlute = bounds(compose.onNodeWithTag(FIRST_FLUTE_TAG))
        val hs = (highFlute.bottom - highFlute.top) / tuneStaffHeight(1f, room)
        val highBand = StaffGeometry.tapBand(high.score.line.items, under = 0f)
        val highNote = bounds(compose.onNodeWithContentDescription("G4, 1 beat")).let { (it.left + it.right) / 2 }
        val g6 = bounds(compose.onNodeWithContentDescription("G6", substring = true)).let { (it.left + it.right) / 2 }
        tapAt("a high tune's bottom line", high, highNote, highFlute.top + ((StaffGeometry.BOTTOM_LINE_Y + room) * hs).dp, Part.FLUTE)
        tapAt("a high tune's g³", high, g6, highFlute.top + ((StaffGeometry.yOf(Pitch.of(91).place) + room) * hs).dp, Part.FLUTE)
        tapAt("just under a high tune's band", high, highNote, highFlute.top + ((highBand.endInclusive + room) * hs).dp + 3.dp, null)
        tapAt("just over a high tune's band", high, g6, highFlute.top + ((highBand.start + room) * hs).dp - 3.dp, null)
        // With a piano: its lines write the piano, the divider between the parts nothing. Upright the piano's lines fill their
        // half; on its side the half's gutter is a corner picture's (`ChosenPartScreenTest`).
        val duet = FluteUiState(score = twoNotes.copy(piano = piano))
        show(duet)
        val lines = bounds(compose.onNodeWithTag(PIANO_STAFF_TAG))
        val divider = bounds(compose.onNodeWithTag(PAGE_DIVIDER_TAG))
        tapAt("the piano's lines", duet, (lines.left + lines.right) / 2, (lines.top + lines.bottom) / 2, Part.PIANO)
        tapAt("the divider", duet, (divider.left + divider.right) / 2, divider.top, null)
        assertEquals(emptyList<String>(), wrong)
    }

    @Test
    fun a_tap_on_the_pianos_lines_opens_writing_with_the_piano() {
        show(FluteUiState(score = twoNotes.copy(piano = piano)))
        compose.onNodeWithTag(PIANO_STAFF_TAG).performClick()
        assertEquals(listOf(Part.PIANO), writeOpens)
    }

    @Test
    fun the_corner_pictures_add_no_height() {
        for (size in listOf(least, a55)) {
            show(FluteUiState(score = twoNotes.copy(piano = piano)), size)
            val flute = bounds(compose.onNodeWithTag(FIRST_FLUTE_TAG))
            val corner = bounds(compose.onNodeWithTag(FLUTE_CORNER_TAG, useUnmergedTree = true))
            val s = (flute.bottom - flute.top) / tuneStaffHeight(1f, marksRow = false)
            val clefTip = flute.top + (StaffGeometry.CLEF_TIP_Y * s).dp
            assertTrue("$size: the flute's picture (${corner.bottom}) is clear of its clef's tip ($clefTip)", corner.bottom + PageGeometry.CORNER_AIR.dp <= clefTip + 0.5.dp)
            assertTrue("$size: the flute's picture stands in the part", corner.top >= flute.top - 0.5.dp)
            // The piano's picture in the line's band: clear of the piano's lines and clef, and of the flute's part.
            val pianoCorner = bounds(compose.onNodeWithTag(PIANO_CORNER_TAG, useUnmergedTree = true))
            val pianoLines = bounds(compose.onNodeWithTag(PIANO_STAFF_TAG))
            val lines = PianoGeometry.fit(hr.bertlab.fluteassistant.domain.engrave.PianoPage.of(state.value.score, xOf = { 0f }))
            val clefTop = pianoLines.top + (lines.upper - PIANO_CLEF_RISE * lines.gap).dp
            assertTrue("$size: the piano's picture (${pianoCorner.bottom}) is clear of its clef ($clefTop)", pianoCorner.bottom + PageGeometry.CORNER_AIR.dp <= clefTop + 0.5.dp)
            assertTrue("$size: the piano's picture is under the flute's part", pianoCorner.top >= flute.bottom - 0.5.dp)
        }
    }

    @Test
    fun the_first_screen_shows_both_parts_awake_whatever_play_napped() {
        // 2026-12-12, the user: "first view can't show disabled state". A nap shows on Play's keys alone: at rest no 💤 on a
        // corner and no faded piano, the screen to the pixel as with no nap (a nap showed there from stage 3 until then).
        val duet = twoNotes.copy(piano = piano)
        show(FluteUiState(score = duet))
        val awake = compose.onRoot().captureToImage().toPixelMap()
        for (napped in listOf(FluteUiState(score = duet, pianoAsleep = true), FluteUiState(score = duet, fluteAsleep = true))) {
            show(napped)
            compose.onAllNodesWithTag(CORNER_SLEEP_TAG, useUnmergedTree = true).assertCountEquals(0)
            val now = compose.onRoot().captureToImage().toPixelMap()
            assertEquals(awake.width to awake.height, now.width to now.height)
            var differ = 0
            for (x in 0 until now.width) for (y in 0 until now.height) if (now[x, y] != awake[x, y]) differ++
            assertEquals("pixels that differ from the screen with no nap (flute asleep: ${napped.fluteAsleep})", 0, differ)
        }
    }

    @Test
    fun the_first_screen_shows_the_tunes_start_and_writing_its_end() {
        // Nothing lit and no place of the child's: the first screen stands at the tune's start, where Play begins (spec:
        // "Play and Listen to me read as the first screen in motion: the same page, the same places"), and writing at
        // its end, where the next key writes.
        show(FluteUiState(score = long), least)
        compose.waitForIdle()
        assertEquals("the first screen", "C4, 1 beat", firstStep(14))
        // Writing comes at its place at once: no sweep across the tune from the first screen's start.
        compose.mainClock.autoAdvance = false
        compose.runOnIdle { shown.view = FluteView.WRITING }
        compose.waitForIdle()
        repeat(2) { compose.mainClock.advanceTimeByFrame() }
        compose.onNodeWithTag(WRITING_SCREEN_TAG).assertExists()
        assertTrue("writing, two frames on: the tune's end is in view", steps(14).any { it.second == "B5, 1 beat" })
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Done writing").performClick()
        compose.waitForIdle()
        assertEquals("the first screen again", "C4, 1 beat", firstStep(14))
    }

    /**
     * Lets the row come to rest after a swipe: on a phone a swipe that reaches the row's end stretches it, and the platform
     * relaxes the stretch in real time, off the test's clock (the JVM draws none); a tap while it moves only stops it, as
     * anywhere on Android (the stage 1 gate: the place test's tap opened nothing on the emulator).
     */
    private fun settle() {
        compose.waitForIdle()
        if (android.os.Build.FINGERPRINT != "robolectric") Thread.sleep(1000)
        compose.waitForIdle()
    }

    /** Swipes [where] right until the flute's row of [notes] shows its first step first, and lets it settle. */
    private fun scrollToTheStart(notes: Int, where: () -> androidx.compose.ui.test.SemanticsNodeInteraction) {
        repeat(8) {
            if (firstStep(notes) == "C4, 1 beat") return settle()
            where().performTouchInput { swipeRight() }
            compose.waitForIdle()
        }
        assertEquals("the row's start", "C4, 1 beat", firstStep(notes))
        settle()
    }

    /** Swipes [where] left until the flute's row of [notes] shows [last], and lets it settle. */
    private fun scrollToTheEnd(notes: Int, last: String, where: () -> androidx.compose.ui.test.SemanticsNodeInteraction) {
        repeat(8) {
            if (steps(notes).any { it.second == last }) return settle()
            where().performTouchInput { swipeLeft() }
            compose.waitForIdle()
        }
        assertTrue("the row's end", steps(notes).any { it.second == last })
        settle()
    }

    /**
     * Writing opens with the caret at the tune's end in view (since 2026-12-12, spec `2026-12-12-flute-writing-caret-and-length-round-design.md`,
     * "When writing opens"): the place the child left on the first screen is no longer carried in, as a caret off the card is what
     * that change fixed (call 14 of 2026-12-10 carried it). The first screen still keeps a place the child put the staff at in
     * writing, and follows its own start after a writing staff that only followed its caret.
     */
    @Test
    fun writing_opens_at_its_caret_and_the_first_screen_keeps_a_place_the_child_scrolled_to_in_writing() {
        show(FluteUiState(score = long), least)
        compose.waitForIdle()
        scrollToTheEnd(14, "B5, 1 beat") { fluteRow(14) }
        scrollToTheStart(14) { fluteRow(14) }
        page().performTouchInput { click(center) }
        compose.waitForIdle()
        compose.onNodeWithTag(WRITING_SCREEN_TAG).assertExists()
        assertTrue("writing shows the tune's end, where the caret is", steps(14).any { it.second == "B5, 1 beat" })
        // In writing the child drags back to bar 1: OK brings the first screen back there.
        scrollToTheStart(14) { fluteRow(14) }
        compose.onNodeWithContentDescription("Done writing").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag(FIRST_SCREEN_TAG).assertExists()
        assertEquals("the first screen keeps the child's place", "C4, 1 beat", firstStep(14))
        // The child drags the first screen on, opens writing, which goes to its caret, and comes back: the first screen
        // follows its own start, as writing's place was the caret's, not the child's.
        fluteRow(14).performTouchInput { swipeLeft() }
        settle()
        assertNotEquals("dragged on", "C4, 1 beat", firstStep(14))
        page().performTouchInput { click(center) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Done writing").performClick()
        compose.waitForIdle()
        assertEquals("the first screen's own start", "C4, 1 beat", firstStep(14))
        // Another tune is followed again: the first screen shows its start.
        val longer = score((0 until 15).map { note(listOf(60, 62, 64, 65, 67, 69, 71)[it % 7] + 12 * (it / 7), HoldLength.QUARTER) })
        show(FluteUiState(score = longer), least)
        assertEquals("the new tune's start", "C4, 1 beat", firstStep(15))
    }

    @Test
    fun a_swipe_on_the_pianos_lines_moves_the_flutes_row_and_writing_the_flute_opens_at_its_caret() {
        show(FluteUiState(score = long.copy(piano = piano)), least)
        compose.waitForIdle()
        // A swipe on the piano's lines moves the flute's row too: on, and back to bar 1. Writing the flute opens at the
        // caret, the tune's end (since 2026-12-12; until then it kept bar 1), and the first screen then follows its start.
        scrollToTheEnd(14, "B5, 1 beat") { compose.onNodeWithTag(PIANO_STAFF_TAG) }
        scrollToTheStart(14) { compose.onNodeWithTag(PIANO_STAFF_TAG) }
        compose.runOnIdle { shown.view = FluteView.WRITING }
        compose.waitForIdle()
        assertTrue("writing shows the tune's end", steps(14).any { it.second == "B5, 1 beat" })
        compose.runOnIdle { shown.view = FluteView.FIRST }
        compose.waitForIdle()
        assertEquals("the first screen again", "C4, 1 beat", firstStep(14))
    }

    /** That the piano's writing row shows its caret, at the part's end, its last step in view. */
    private fun assertPianoAtItsCaret(notes: Int, last: String) {
        assertTrue("the piano's last step in view", pianoSteps(notes).contains(last))
        val row = bounds(compose.onNodeWithContentDescription("Your piano, $notes notes"))
        assertTrue("the caret on the card", bounds(compose.onNodeWithContentDescription("Next note goes here")).isInside(row))
    }

    /**
     * Writing opened from the piano's lines shows the piano's caret, at the part's end (since 2026-12-15, spec
     * `2026-12-15-piano-caret-design.md`, "Where the row opens", as the flute's writing since 2026-12-12): the page's place is
     * not carried in (it was from the review of stage 1 until then, the row opening on the bar the page showed).
     */
    @Test
    fun a_tap_on_the_pianos_lines_opens_writing_with_the_piano_at_its_caret() {
        show(FluteUiState(score = long.copy(piano = longPiano)), least)
        compose.waitForIdle()
        // The child looks on and comes back to bar 1, then taps the piano's lines there.
        scrollToTheEnd(14, "B5, 1 beat") { compose.onNodeWithTag(PIANO_STAFF_TAG) }
        scrollToTheStart(14) { compose.onNodeWithTag(PIANO_STAFF_TAG) }
        compose.onNodeWithTag(PIANO_STAFF_TAG).performTouchInput { click(center) }
        compose.waitForIdle()
        assertEquals(listOf(Part.PIANO), writeOpens)
        compose.onNodeWithTag(PIANO_WRITING_TAG).assertExists()
        assertPianoAtItsCaret(14, "C3, B5, 1 beat")
        assertFalse("not on bar 1", pianoSteps(14).first().contains("C4"))
    }

    @Test
    fun the_piano_strip_under_a_flute_only_tune_opens_writing_with_the_piano() {
        show(FluteUiState(score = twoNotes))
        val strip = compose.onNodeWithTag(PIANO_STRIP_TAG)
        strip.assertIsDisplayed()
        compose.onNodeWithContentDescription("Write the piano").assertExists()
        // At the page's foot.
        assertNear("the strip's bottom", bounds(page()).bottom - 16.dp, bounds(strip).bottom, 1f)
        strip.performClick()
        assertEquals(listOf(Part.PIANO), writeOpens)
    }

    /**
     * The page left mid-tune: writing with 🎹 still opens at the piano's caret (since 2026-12-15; until then the row opened on
     * the note the page's flute row showed first, which the piano's upper hand doubles).
     */
    @Test
    fun the_pianos_row_opens_at_its_caret_from_a_page_left_mid_tune() {
        show(FluteUiState(score = long.copy(piano = longPiano)), least)
        compose.waitForIdle()
        scrollToTheEnd(14, "B5, 1 beat") { compose.onNodeWithTag(PIANO_STAFF_TAG) }
        // The flute's first step at the notes' start too, as the piano's below: since stage 5's smaller duet the row's end shows
        // the step before it as a sliver of 4 dp under the start padding, on both rows alike.
        val fluteStart = { bounds(fluteRow(14)).left }
        val atTheEnd = steps(14).first { it.first > fluteStart() + 0.5.dp }.second
        // Back a little, mid-tune: neither the end nor the start.
        compose.onNodeWithTag(PIANO_STAFF_TAG).performTouchInput { swipe(center, center + Offset(100.dp.toPx(), 0f), durationMillis = 600) }
        settle()
        val shown = steps(14).first { it.first > fluteStart() + 0.5.dp }.second
        assertNotEquals("the page moved back", atTheEnd, shown)
        assertNotEquals("the page mid-tune", "C4, 1 beat", shown)
        compose.onNodeWithTag(PIANO_STAFF_TAG).performTouchInput { click(center) }
        compose.waitForIdle()
        assertPianoAtItsCaret(14, "C3, B5, 1 beat")
    }

    @Test
    fun back_on_the_piano_after_the_flute_it_stands_where_it_was_written() {
        show(FluteUiState(score = long.copy(piano = longPiano)), least)
        compose.waitForIdle()
        scrollToTheEnd(14, "B5, 1 beat") { compose.onNodeWithTag(PIANO_STAFF_TAG) }
        scrollToTheStart(14) { compose.onNodeWithTag(PIANO_STAFF_TAG) }
        compose.onNodeWithTag(PIANO_STAFF_TAG).performTouchInput { click(center) }
        compose.waitForIdle()
        // At its caret, the part's end (since 2026-12-15; on the page's bar 1 until then).
        assertPianoAtItsCaret(14, "C3, B5, 1 beat")
        // The child writes a chord at the piano's end, looks at the flute and comes back: the piano's row stands at its
        // end, where it was written, not at the flute's bar 1 (the page's place is not carried in, and the flute's writing
        // staff, unmoved, gives no place either).
        val chord = listOf(
            PianoNote(Pitch.of(74), PianoTime(14 * PianoTime.PER_QUARTER), PianoTime(PianoTime.PER_QUARTER), Hand.UPPER),
            PianoNote(Pitch.of(48), PianoTime(14 * PianoTime.PER_QUARTER), PianoTime(PianoTime.PER_QUARTER), Hand.LOWER),
        )
        compose.runOnIdle { state.value = state.value.copy(score = state.value.score.copy(piano = PianoPart.of(longPiano.notes + chord))) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Write the flute").performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Write the piano").performClick()
        compose.waitForIdle()
        val first = pianoSteps(15).first()
        assertFalse("the piano's row at its end, where it was written: $first", first.contains("C4"))
    }

    @Test
    fun a_screen_reader_opens_writing_with_the_piano_from_the_pianos_lines() {
        // The piano's lines on the first screen say what their tap does, as the strip does (the review of stage 1: they
        // were silent, so a screen reader reached the piano only through writing's toggle).
        show(FluteUiState(score = twoNotes.copy(piano = piano)))
        compose.onNodeWithContentDescription("Write the piano").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf(Part.PIANO), writeOpens)
    }

    @Test
    fun a_tune_with_a_piano_has_no_strip() {
        show(FluteUiState(score = twoNotes.copy(piano = piano)))
        compose.onNodeWithTag(PIANO_STRIP_TAG).assertDoesNotExist()
    }

    @Test
    fun an_empty_slot_shows_the_hint_and_its_tap_opens_writing() {
        show(FluteUiState())
        val hint = compose.onNodeWithText("✏️ Tap the lines to write a tune")
        hint.assertIsDisplayed()
        hint.performClick()
        assertEquals(listOf(Part.FLUTE), writeOpens)
        compose.onNodeWithTag(WRITING_SCREEN_TAG).assertExists()
    }

    @Test
    fun a_swipe_on_the_lines_scrolls_them_and_opens_nothing() {
        show(FluteUiState(score = long), least)
        compose.waitForIdle()
        val before = firstStep(14)
        // The row stands at the tune's start: a swipe left brings the rest in.
        fluteRow(14).performTouchInput { swipeLeft() }
        compose.waitForIdle()
        assertNotEquals("the row scrolled", before, firstStep(14))
        assertTrue("a swipe opens nothing: $writeOpens", writeOpens.isEmpty())
    }

    @Test
    fun the_knob_opens_the_speed_panel() {
        show(FluteUiState(score = twoNotes))
        knob().performClick()
        assertEquals(1, speedOpens)
        compose.onNodeWithContentDescription("Tempo ring, drag around it to change the speed").assertIsDisplayed()
        compose.onNodeWithTag(FIRST_SCREEN_TAG).assertDoesNotExist()
    }

    private fun tab(number: Int = 1) = compose.onNodeWithContentDescription("Book $number, tap to choose another")

    @Test
    fun the_tab_shows_the_open_slots_number_with_its_arrow_and_is_48_dp_to_the_touch() {
        show(FluteUiState(score = twoNotes, openBook = 1))
        val tab = bounds(tab(2).assertHasClickAction())
        assertTrue("48 dp wide to the touch: $tab", tab.right - tab.left >= 48.dp)
        assertTrue("48 dp tall to the touch: $tab", tab.bottom - tab.top >= 48.dp)
        // The open slot by its number; the arrow and the number are drawn (the gate's screenshots), and silent.
        show(FluteUiState(score = twoNotes, openBook = 3))
        tab(4).assertExists()
        tab(2).assertDoesNotExist()
    }

    @Test
    fun the_knob_has_8_dp_of_air_over_the_card() {
        // Stage 5 (2026-12-11), the user: "metronome is maybe to close to border of white section?"
        for (size in listOf(a55, least)) {
            show(FluteUiState(score = twoNotes), size = size)
            val knob = bounds(knob())
            val page = bounds(page())
            assertNear("$size: the row over the page", PageGeometry.ROW.dp, page.top - knob.top)
            assertTrue("$size: the knob's shadow ${knob.top + PageGeometry.SPEED_ROW.dp} 8 dp over the page ${page.top}", knob.top + PageGeometry.SPEED_ROW.dp + 8.dp <= page.top + 0.5.dp)
        }
    }

    @Test
    fun by_night_the_strips_plus_is_the_texts_colour() {
        needsDevice()
        // Stage 5 (2026-12-11), the user: ""+" is still black on dark theme". The night theme inside LocaleProvider, which
        // brings its own (the pixel test traps).
        var text = Color.Unspecified
        compose.setContent {
            UprightHost(a55) {
                LocaleProvider(Locale.ENGLISH) {
                    FluteAssistantTheme(darkTheme = true) {
                        text = FluteTheme.colors.text
                        FluteContent(
                            state = FluteUiState(score = twoNotes),
                            metronome = MetronomeUiState(config = MetronomeConfig(bpm = 120, timeSignature = twoNotes.time)),
                            actions = FluteActions(),
                        )
                    }
                }
            }
        }
        val strip = bounds(compose.onNodeWithTag(PIANO_STRIP_TAG))
        val screen = compose.onRoot().captureToImage().toPixelMap()
        val density = compose.onNodeWithTag(PIANO_STRIP_TAG).fetchSemanticsNode().layoutInfo.density
        val px = { dp: Dp -> with(density) { dp.toPx() }.roundToInt() }
        // The ＋ stands right of the strip's middle (the 🎹 left of it), inside its dashed edge.
        val middle = (strip.left + strip.right) / 2
        var lit = 0
        for (x in px(middle + 6.dp) until px(middle + 40.dp)) {
            for (y in px(strip.top + 8.dp) until px(strip.bottom - 8.dp)) {
                val c = screen[x, y]
                if (abs(c.red - text.red) < 0.1f && abs(c.green - text.green) < 0.1f && abs(c.blue - text.blue) < 0.1f) lit++
            }
        }
        assertTrue("the ＋'s pixels in the text's colour: $lit", lit >= 20)
    }

    @Test
    fun a_tap_on_the_tab_opens_the_slot_drawer() {
        show(FluteUiState(score = twoNotes))
        tab().performClick()
        assertEquals(1, slotOpens)
        assertTrue("the tab does not open writing", writeOpens.isEmpty())
        assertEquals("nor the speed panel", 0, speedOpens)
    }

    @Test
    fun the_tab_stands_on_the_pages_top_edge_at_the_right_and_the_knob_at_the_left() {
        for (size in listOf(a55, least)) {
            show(FluteUiState(score = twoNotes), size = size)
            val tab = bounds(tab())
            val page = bounds(page())
            val knob = bounds(knob())
            // Joined to the card: its foot lies on the card's top edge, over the card's outline.
            assertTrue("$size: the tab's foot ${tab.bottom} on the page's top ${page.top}", tab.bottom >= page.top && tab.bottom <= page.top + OutlineWidth + 0.5.dp)
            assertTrue("$size: the tab stands over the page", tab.top < page.top)
            // At the right, clear of the card's rounded corner; the knob at the left, clear of the tab.
            assertTrue("$size: the tab ${tab.right} within the page's straight edge ${page.right}", tab.right <= page.right - StageCorner + 0.5.dp)
            // Its middle in the right half: since stage 6 the tab is the mockup's 160 dp, the slot's half and 📂's, and starts
            // left of the page's middle on a phone, as the mockup draws it (80 dp, the slot's half alone, until then).
            val whole = tab.left..bounds(compose.onNodeWithContentDescription("Bring in a tune")).right
            assertTrue("$size: the tab at the right", (whole.start + whole.endInclusive) / 2 > (page.left + page.right) / 2)
            assertTrue("$size: the knob at the left, ${knob.left} at ${page.left}", knob.left <= page.left + 1.dp)
            assertTrue("$size: the knob ${knob.right} clear of the tab ${tab.left}", knob.right < tab.left)
        }
    }

    @Test
    fun the_tab_stays_one_shape_with_the_page() {
        needsDevice()
        // Its foot covers the card's outline: else the outline runs across the tab's foot (stage 3's gate, on the emulator,
        // when the tab faded in a run; since 2026-12-11 a run hides it).
        show(FluteUiState(score = twoNotes))
        val at = bounds(tab())
        val screen = compose.onRoot().captureToImage().toPixelMap()
        val density = tab().fetchSemanticsNode().layoutInfo.density
        val px = { dp: Dp -> with(density) { dp.toPx() }.roundToInt() }
        val x = px((at.left + at.right) / 2)
        val foot = screen[x, px(at.bottom - OutlineWidth / 2)]
        val inside = screen[x, px(at.bottom + 8.dp)]
        assertEquals("the tab's foot is the page's white", inside, foot)
    }

    @Test
    fun the_tab_speaks_croatian() {
        show(FluteUiState(score = twoNotes, openBook = 2), locale = Locale.forLanguageTag("hr"))
        compose.onNodeWithContentDescription("Pjesmica 3, dodirni za drugu").assertExists()
    }

    // ---- 📂 on the tune's tab (stage 6, the last run of 2026-12-11) ----

    private fun folder(words: String = "Bring in a tune") = compose.onNodeWithContentDescription(words)

    /** The spec, "The first screen (upright)": two halves split by a thin line, the slot's and 📂, each 48 dp to the touch. */
    @Test
    fun the_tab_holds_the_slot_and_the_folder_each_48_dp_to_the_touch_the_folder_at_its_end() {
        for (size in listOf(a55, least)) {
            show(FluteUiState(score = twoNotes), size = size)
            val slot = bounds(tab())
            val folder = bounds(folder())
            for ((name, half) in listOf("the slot" to slot, "the folder" to folder)) {
                assertTrue("$size: $name 48 dp wide to the touch: $half", half.width >= 48.dp)
                assertTrue("$size: $name 48 dp tall to the touch: $half", half.height >= 48.dp)
            }
            assertTrue("$size: the folder ${folder.left} after the slot ${slot.right}", folder.left >= slot.right - 0.5.dp)
            assertNear("$size: the two halves are the tab's 160 dp", 160.dp, folder.right - slot.left)
            assertTrue("$size: the folder ends within the page's straight edge", folder.right <= bounds(page()).right - StageCorner + 0.5.dp)
        }
    }

    @Test
    fun a_tap_on_the_folder_opens_the_load_drawer() {
        show(FluteUiState(score = twoNotes))
        folder().performClick()
        assertEquals(1, loadOpens)
        assertEquals("not the slot drawer", 0, slotOpens)
        assertTrue("nor writing", writeOpens.isEmpty())
        tab().performClick()
        assertEquals(1, slotOpens)
        assertEquals("the slot's half is the slot's", 1, loadOpens)
    }

    @Test
    fun the_tab_is_two_buttons_to_a_screen_reader() {
        show(FluteUiState(score = twoNotes, openBook = 2))
        for (half in listOf(tab(3), folder())) {
            half.assertHasClickAction()
            half.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        }
        show(FluteUiState(score = twoNotes, openBook = 2), locale = Locale.forLanguageTag("hr"))
        compose.onNodeWithContentDescription("Pjesmica 3, dodirni za drugu").assertHasClickAction()
        folder("Učitaj pjesmicu").assertHasClickAction()
        // The other four languages, from their own resources.
        for (language in APP_LOCALES.filter { it.language !in listOf("en", "hr") }) {
            val words = resources(language)
            show(FluteUiState(score = twoNotes, openBook = 2), locale = language)
            compose.onNodeWithContentDescription(words.getString(R.string.flute_slot_button, words.getString(R.string.flute_slot_name, 3))).assertHasClickAction()
            folder(words.getString(R.string.flute_load_button)).assertHasClickAction()
        }
    }

    /** Review focus 4 of the last run: at 360 dp wide and twice the text, in every language, the knob and the tab do not meet. */
    @Test
    fun the_knob_and_the_tab_do_not_meet_at_360_dp_wide_and_twice_the_text_in_every_language() {
        val misses = mutableListOf<String>()
        for (language in APP_LOCALES) {
            show(FluteUiState(score = twoNotes), size = least, locale = language, fontScale = 2f)
            // The knob's and the tab's descriptions each hold their language's own words around a gap (the speed, the slot's name).
            val knob = bounds(compose.onNodeWithContentDescription(around(language, R.string.flute_speed_knob).first.trim(), substring = true))
            val slot = bounds(compose.onNodeWithContentDescription(around(language, R.string.flute_slot_button).second, substring = true))
            val folder = bounds(folder(resources(language).getString(R.string.flute_load_button)))
            val case = language.language
            if (knob.right >= slot.left) misses += "$case: the knob ${knob.right} clear of the tab ${slot.left}"
            if (folder.right > bounds(page()).right) misses += "$case: the folder ${folder.right} within the page ${bounds(page()).right}"
            if (folder.right > least.width || slot.left < 0.dp) misses += "$case: the tab within the window: ${slot.left} to ${folder.right}"
        }
        assertNoMisses(misses)
    }

    /**
     * A refused file's words stand in the row over the page, where the run's words do, over the knob and the tab (since
     * 2026-12-11, the user's pick of the drawn top row: "keep that line position across every screen"; under the flute's part
     * that morning, under the tab over the staff's top before). The next tap anywhere takes them away and brings the knob and
     * the tab back.
     */
    @Test
    fun a_refusals_words_stand_in_the_top_row_where_the_runs_words_do_until_the_next_tap() {
        for (tune in listOf(twoNotes, duetTune)) {
            val case = if (tune == duetTune) "with a piano" else "flute alone"
            show(playing(FluteUiState(score = tune), stone = 0))
            val ready = bounds(compose.onNodeWithText("Get ready", substring = true))
            show(FluteUiState(score = tune, refused = Refusal.TOO_LONG))
            val at = bounds(compose.onNodeWithText("🙈 This tune is too long"))
            assertNear("$case: where Play's words stand", (ready.top + ready.bottom) / 2, (at.top + at.bottom) / 2, 1f)
            assertInTheTopRow(case, at)
            compose.assertWholeWords(case, "🙈 This tune is too long")
            knob().assertDoesNotExist()
            tab().assertDoesNotExist()
            if (tune == duetTune) compose.onNodeWithTag(PAGE_DIVIDER_TAG, useUnmergedTree = true).assertExists()
        }
        compose.onNodeWithText("🙈 This tune is too long").performClick()
        assertEquals(1, refusedSeen)
        compose.onNodeWithText("🙈 This tune is too long").assertDoesNotExist()
        knob().assertIsDisplayed()
        tab().assertIsDisplayed()
    }

    /**
     * The flute alone stands as near the middle of the page as the 🎹 ＋ strip under it allows (since 2026-12-11, the user's
     * "distribute empty space", once the page held only the music), at rest and in a run alike, on the least tab and the
     * A55, up to c³ and under the tallest part there is, a tune up to c⁴ with marks under its staff.
     */
    @Test
    fun the_flute_alone_stands_as_near_the_middle_as_the_strip_allows_at_rest_and_in_a_run() {
        val tallest = score(
            listOf(
                note(96, HoldLength.QUARTER).copy(marks = Marks(setOf(Articulation.STACCATO), loudness = Loudness.F, hairpin = Hairpin.CRESCENDO)),
                note(60, HoldLength.HALF),
            ),
        )
        for (size in listOf(least, a55)) for ((name, tune) in listOf("up to c3" to twoNotes, "up to c4 with marks" to tallest)) {
            val case = "$size $name"
            show(FluteUiState(score = tune), size)
            val page = bounds(page())
            val flute = bounds(compose.onNodeWithTag(FIRST_FLUTE_TAG))
            val strip = bounds(compose.onNodeWithTag(PIANO_STRIP_TAG))
            assertTrue("$case: the strip $strip under the part $flute", strip.top >= flute.bottom - 0.5.dp)
            val above = flute.top - (page.top + StagePadding)
            val spare = above + (page.bottom - StagePadding - flute.bottom)
            assertNear("$case: over the part", minOf(spare / 2, spare - PageGeometry.PIANO_STRIP.dp).coerceAtLeast(0.dp), above, 1f)
            show(playing(FluteUiState(score = tune), stone = 0), size)
            assertSameBounds("$case: the part does not move when Play starts", flute, bounds(compose.onNodeWithTag(FIRST_FLUTE_TAG)), 0.5f)
        }
    }

    /**
     * A screen reader's user clears a refused file's words with a double tap on them, "OK", and finds the knob and the tab again
     * (the review of 2026-12-11: the words take the knob's and the tab's row, and a screen reader's taps reach no root watcher,
     * which sees only a finger going down). The run's words are no button.
     */
    @Test
    fun a_screen_reader_clears_a_refusals_words_with_a_double_tap_and_finds_the_knob_and_the_tab() {
        show(FluteUiState(score = twoNotes, refused = Refusal.TOO_LONG))
        compose.mainClock.advanceTimeBy(SAY_ANEW_MS + 50)
        val words = compose.onNode(hasContentDescription("This tune is too long"), useUnmergedTree = true)
        words.assert(hasClickAction())
        assertEquals("the double tap's words", "OK", words.fetchSemanticsNode().config[SemanticsActions.OnClick].label)
        words.performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(1, refusedSeen)
        knob().assertIsDisplayed()
        tab().assertIsDisplayed()
        show(playing(FluteUiState(score = twoNotes), stone = 0))
        compose.mainClock.advanceTimeBy(SAY_ANEW_MS + 50)
        compose.onNode(hasContentDescription("Get ready", substring = true), useUnmergedTree = true).assert(hasNoClickAction())
    }

    /**
     * On a screen that scrolls, words that come stand in view: the screen goes back to its top as a run starts or a refused
     * file's words come (the review of 2026-12-11: scrolled down to reach Play, the run's words were above the tab's top).
     */
    @Test
    fun words_that_come_on_a_scrolled_screen_stand_in_view() {
        val tune = FluteUiState(score = twoNotes.copy(piano = piano))
        val short = DpSize(412.dp, 560.dp)
        for ((case, next) in listOf("Play" to playing(tune, stone = 0), "a refusal" to tune.copy(refused = Refusal.TOO_LONG))) {
            show(tune, short)
            play().performScrollTo()
            assertTrue("$case: the knob scrolled out of the tab", bounds(knob()).top < bounds(compose.onNodeWithTag(TAB)).top)
            show(next, short)
            val words = bounds(compose.onNodeWithText(if (next.isRunning) "Get ready" else "This tune is too long", substring = true))
            assertTrue("$case: the words $words stand in the tab", words.top >= bounds(compose.onNodeWithTag(TAB)).top - 0.5.dp)
        }
    }

    @Test
    fun a_tap_on_the_lines_under_a_refusal_dismisses_it_and_opens_writing() {
        show(FluteUiState(score = twoNotes, refused = Refusal.OFF_THE_FLUTE))
        fluteRow(2).performTouchInput { click(Offset(right - 20f, centerY)) }
        assertEquals(1, refusedSeen)
        assertEquals(listOf(Part.FLUTE), writeOpens)
    }

    @Test
    fun every_refusal_has_its_line_whole_in_every_language_at_360_dp_and_twice_the_text() {
        val misses = mutableListOf<String>()
        for (tune in listOf(twoNotes, duetTune)) for (locale in APP_LOCALES) {
            val words = resources(locale)
            for (refusal in Refusal.entries) {
                val line = words.getString(refusal.labelRes())
                val case = "${if (tune == duetTune) "with a piano" else "flute alone"} ${locale.language} $refusal"
                show(FluteUiState(score = tune, refused = refusal), size = least, locale = locale, fontScale = 2f)
                runCatching {
                    compose.assertWholeWords(case, line)
                    assertInTheTopRow(case, bounds(compose.onNodeWithText(line)))
                }.onFailure { misses += it.message ?: it.toString() }
            }
        }
        assertNoMisses(misses)
    }

    @Test
    fun back_on_the_first_screen_is_the_phones() {
        show(FluteUiState(score = twoNotes))
        assertFalse("nothing is open, so Back leaves the app", back.taken(compose))
    }

    @Test
    fun flute_and_piano_each_have_their_part_and_the_divider_between_the_piano_following_the_flutes_scroll() {
        show(FluteUiState(score = long.copy(piano = piano)), least)
        val flute = bounds(compose.onNodeWithTag(FIRST_FLUTE_TAG))
        val divider = bounds(compose.onNodeWithTag(PAGE_DIVIDER_TAG, useUnmergedTree = true))
        val pianoLines = bounds(compose.onNodeWithTag(PIANO_STAFF_TAG))
        assertTrue("the divider (${divider.top}) is under the flute (${flute.bottom})", divider.top >= flute.bottom)
        assertTrue("the piano (${pianoLines.top}) is under the divider (${divider.bottom})", pianoLines.top >= divider.bottom)
        assertNear("the piano's lines' height", PianoGeometry.CARD.dp, pianoLines.bottom - pianoLines.top)
        // The divider starts 8 dp right of the piano's picture.
        val pianoCorner = bounds(compose.onNodeWithTag(PIANO_CORNER_TAG, useUnmergedTree = true))
        assertNear("the divider's start", pianoCorner.right + 8.dp, divider.left)
        // A swipe on the flute's lines moves the piano's too (the page stands at the tune's start: a swipe left).
        val before = pixels(compose.onNodeWithTag(PIANO_STAFF_TAG))
        fluteRow(14).performTouchInput { swipeLeft() }
        compose.waitForIdle()
        assertFalse("the piano's lines moved with the flute's", before.contentEquals(pixels(compose.onNodeWithTag(PIANO_STAFF_TAG))))
    }

    @Test
    fun the_page_ends_16_dp_over_play() {
        for (initial in listOf(FluteUiState(score = twoNotes), FluteUiState(score = twoNotes.copy(piano = piano)), FluteUiState())) {
            show(initial)
            assertNear("${initial.hasPiano}: the page's bottom", bounds(play()).top - 16.dp, bounds(page()).bottom)
        }
    }

    @Test
    fun the_first_screen_fits_at_618_x_360_and_at_651_x_412_without_scrolling() {
        for (size in listOf(least, a55)) for (initial in listOf(FluteUiState(score = twoNotes), FluteUiState(score = twoNotes.copy(piano = piano)))) {
            show(initial, size)
            val tab = bounds(compose.onNodeWithTag(TAB))
            compose.onNodeWithTag(FIRST_SCREEN_TAG).assertExists()
            assertFalse("$size ${initial.hasPiano}: the first screen does not scroll", compose.onNodeWithTag(FIRST_SCREEN_TAG).fetchSemanticsNode().config.contains(androidx.compose.ui.semantics.SemanticsActions.ScrollBy))
            assertTrue("$size ${initial.hasPiano}: Play is in the tab", bounds(play()).bottom <= tab.bottom - 16.dp + 0.5.dp)
            assertTrue("$size ${initial.hasPiano}: the knob is in the tab", bounds(knob()).top >= tab.top)
        }
    }

    @Test
    fun below_its_least_the_first_screen_scrolls_and_play_is_reached() {
        // A 560 dp tab: the page at its least size (call 4's floor) does not fit, and what gives way is the scroll.
        show(FluteUiState(score = twoNotes.copy(piano = piano)), DpSize(412.dp, 560.dp))
        val tab = bounds(compose.onNodeWithTag(TAB))
        assertTrue("the first screen scrolls", compose.onNodeWithTag(FIRST_SCREEN_TAG).fetchSemanticsNode().config.contains(androidx.compose.ui.semantics.SemanticsActions.ScrollBy))
        assertTrue("Play starts out of the tab", bounds(play()).bottom > tab.bottom)
        play().performScrollTo()
        assertTrue("Play is reached in the tab", bounds(play()).bottom <= tab.bottom + 0.5.dp)
        assertTrue("the knob scrolled away with the page, not over it", bounds(knob()).bottom <= bounds(page()).top + 0.5.dp)
    }

    @Test
    fun the_hint_is_whole_in_every_language_at_360_dp_and_twice_the_text() {
        val misses = mutableListOf<String>()
        for (locale in APP_LOCALES) {
            val hint = resources(locale).getString(R.string.flute_first_hint)
            show(FluteUiState(), least, locale, fontScale = 2f)
            runCatching {
                assertWhole("${locale.language}: the empty slot's hint", compose.onNodeWithText(hint), textScale = 2f)
                assertTrue("${locale.language}: the hint ends past the page", bounds(compose.onNodeWithText(hint)).right <= bounds(page()).right)
            }.onFailure { misses += it.message ?: it.toString() }
        }
        assertNoMisses(misses)
    }

    @Test
    fun the_scores_marks_and_loud_and_soft_are_drawn_on_the_first_screen() {
        val marked = score(
            listOf(
                note(60, HoldLength.QUARTER).copy(marks = Marks(setOf(Articulation.STACCATO), loudness = Loudness.F, hairpin = Hairpin.CRESCENDO)),
                note(62, HoldLength.HALF),
            ),
        )
        show(FluteUiState(score = marked))
        val under = MarkGeometry.under(marked.line.items)
        assertTrue("the marks need room under the staff: $under", under > 0f)
        compose.onNodeWithContentDescription("C4, 1 beat, staccato, forte, crescendo begins").assertExists()
        // The room under the staff for them is in the flute's part.
        val s = PageGeometry.scale(PageGeometry.pageInner(651f), 0f, under, piano = null)
        assertNear("the flute's part with its marks' room", tuneStaffHeight(s, under = under), bounds(compose.onNodeWithTag(FIRST_FLUTE_TAG)).let { it.bottom - it.top })
    }

    // ---- Play and Listen to me on the page (stage 3: the first screen in motion) ----

    private val duetTune: Score = twoNotes.copy(piano = piano)

    /** Play of [rest]'s tune on its [index]th step (on the count-in's [stone], if given), as the view model starts it. */
    private fun playing(rest: FluteUiState, index: Int = 0, stone: Int? = null) = rest.copy(
        playing = Playing(index, stone = stone),
        playScore = Performance.scoreToPlay(rest.score).takeIf { it != rest.score },
        pianoStep = 0.takeIf { rest.hasPiano },
        beatLead = rest.score.time.beatsPerBar,
    )

    /** A run of Listen to me on the first note, played wrong ("Check your fingers"), or not. */
    private fun listening(score: Score, wrong: Boolean = true) =
        FluteUiState(score = score, listening = Listening(index = 0, wrong = WrongNote(0, 64).takeIf { wrong }), beatLead = score.time.beatsPerBar)

    private fun stop() = compose.onNodeWithText("Stop")
    private fun listen() = compose.onNodeWithText("Listen to me")
    private fun tab() = compose.onNodeWithContentDescription(", tap to choose another", substring = true)
    private fun nodeBounds(node: androidx.compose.ui.semantics.SemanticsNode): DpRect = with(compose.density) {
        DpRect(node.boundsInRoot.left.toDp(), node.boundsInRoot.top.toDp(), node.boundsInRoot.right.toDp(), node.boundsInRoot.bottom.toDp())
    }

    @Test
    fun the_staves_do_not_resize_when_play_starts() {
        // 0.86 at 618 x 360 with a piano: the row's start is the same at rest and in Play where the two clips differ.
        for (size in listOf(least, a55)) for (rest in listOf(FluteUiState(score = twoNotes), FluteUiState(score = duetTune))) {
            val case = "$size ${rest.hasPiano}"
            show(rest, size)
            val flute = bounds(compose.onNodeWithTag(FIRST_FLUTE_TAG))
            val row = bounds(fluteRow(2))
            val pianoLines = if (rest.hasPiano) bounds(compose.onNodeWithTag(PIANO_STAFF_TAG)) else null
            show(playing(rest), size)
            assertSameBounds("$case: the flute's part", flute, bounds(compose.onNodeWithTag(FIRST_FLUTE_TAG)), 0.5f)
            assertSameBounds("$case: the flute's row", row, bounds(fluteRow(2)), 0.5f)
            pianoLines?.let { assertSameBounds("$case: the piano's lines", it, bounds(compose.onNodeWithTag(PIANO_STAFF_TAG)), 0.5f) }
        }
    }

    @Test
    fun play_draws_the_names_in_their_room_and_the_page_does_not_grow() {
        show(FluteUiState(score = twoNotes))
        val page = bounds(page())
        compose.onAllNodesWithTag(NAME_PILL_TAG, useUnmergedTree = true).assertCountEquals(0)
        show(playing(FluteUiState(score = twoNotes)))
        val pills = compose.onAllNodesWithTag(NAME_PILL_TAG, useUnmergedTree = true).fetchSemanticsNodes()
        assertEquals("a name under each note", 2, pills.size)
        val part = bounds(compose.onNodeWithTag(FIRST_FLUTE_TAG))
        pills.map(::nodeBounds).forEach { assertTrue("the name $it is in the flute's part $part", it.isInside(part)) }
        assertSameBounds("the page", page, bounds(page()), 0.5f)
    }

    /**
     * While the tune runs its words stand in the row over the page, the knob's and the tab's, which are gone until the run
     * ends (since 2026-12-11, the user's pick of the drawn top row; faded in their places from stage 3): one place for the
     * words on every running screen, with the flute alone or with a piano. With nothing to say the row stays empty.
     */
    @Test
    fun while_the_tune_runs_its_words_stand_in_the_knobs_row_and_the_knob_and_the_tab_are_gone() {
        show(FluteUiState(score = twoNotes))
        val knobAtRest = bounds(knob())
        val runs = listOf(
            "Play" to playing(FluteUiState(score = twoNotes), stone = 0),
            "Play with a piano" to playing(FluteUiState(score = duetTune), stone = 0),
            "Listen to me" to listening(twoNotes),
            "Listen to me with a piano" to listening(duetTune),
        )
        for ((case, run) in runs) {
            show(run)
            knob().assertDoesNotExist()
            tab().assertDoesNotExist()
            val at = bounds(compose.onNodeWithText(if (run.isListening) "👀 Check your fingers" else "🪈 Get ready: G4"))
            assertInTheTopRow(case, at)
            assertTrue("$case: $at in the knob's row $knobAtRest", at.top <= knobAtRest.bottom && at.bottom >= knobAtRest.top)
        }
        show(playing(FluteUiState(score = twoNotes), index = 1))
        knob().assertDoesNotExist()
        tab().assertDoesNotExist()
    }

    @Test
    fun in_a_duet_the_band_between_the_parts_is_the_divider_alone() {
        // No words on the band since 2026-12-11 (the user: "get ready is oddly positioned", beside the piano's key).
        show(playing(FluteUiState(score = duetTune), stone = 0))
        compose.onNodeWithTag(PAGE_DIVIDER_TAG, useUnmergedTree = true).assertExists()
        assertInTheTopRow("Play with a piano", bounds(compose.onNodeWithText("🪈 Get ready: G4")))
        compose.onNodeWithTag(PIANO_STRIP_TAG).assertDoesNotExist()
    }

    @Test
    fun plays_words_are_whole_in_the_top_row_in_every_language_at_360_and_twice_the_text() {
        val misses = mutableListOf<String>()
        for (tune in listOf(twoNotes, duetTune)) for (locale in APP_LOCALES) {
            val words = resources(locale).let { it.getString(R.string.flute_ready_prompt, noteLabel(it, 67)) }
            show(playing(FluteUiState(score = tune), stone = 0), least, locale, fontScale = 2f)
            val case = "${if (tune == duetTune) "with a piano" else "flute alone"} ${locale.language}"
            runCatching {
                assertWhole("$case: Play's words", compose.onNodeWithText(words), textScale = 2f)
                assertInTheTopRow(case, bounds(compose.onNodeWithText(words)))
            }.onFailure { misses += it.message ?: it.toString() }
        }
        assertNoMisses(misses)
    }

    @Test
    fun listen_to_me_shows_no_fingering_and_a_tune_with_a_piano_as_the_flute_alone() {
        // No fingering since 2026-12-11 (the user: the run does not wait, and a child has no time to read it; under the
        // names from 2026-11-18): the tip in the top row, the heard note's bubble under its step.
        show(listening(twoNotes))
        compose.onNodeWithContentDescription("Fingering for", substring = true).assertDoesNotExist()
        assertInTheTopRow("Listen to me", bounds(compose.onNodeWithText("👀 Check your fingers")))
        val alone = bounds(compose.onNodeWithTag(FIRST_FLUTE_TAG))
        // A tune with a piano: Listen to me plays the flute alone (the user, 2026-12-11: "listen to me does not have piano,
        // only flute is on that view"; the microphone must not hear one), so its screen is a flute-only tune's, the part at
        // the same size and place; no piano, no divider, no corner picture, no fingering.
        show(listening(duetTune))
        assertSameBounds("the flute's part, as with no piano", alone, bounds(compose.onNodeWithTag(FIRST_FLUTE_TAG)), 0.5f)
        compose.onNodeWithTag(PIANO_STAFF_TAG).assertDoesNotExist()
        compose.onNodeWithTag(PAGE_DIVIDER_TAG, useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag(FLUTE_CORNER_TAG, useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithContentDescription("Piano").assertDoesNotExist()
        compose.onNodeWithContentDescription("Flute").assertDoesNotExist()
        compose.onNodeWithContentDescription("Fingering for", substring = true).assertDoesNotExist()
        assertInTheTopRow("Listen to me with a piano", bounds(compose.onNodeWithText("👀 Check your fingers")))
    }

    /**
     * The ended run's words stand where "Get ready" stood, in the row over the page, until Stop (since 2026-12-11: the user's
     * pick of the drawn top row; from stage 3 a line of their own under the tab, over the staff's top).
     */
    @Test
    fun the_ended_runs_words_stand_where_get_ready_stood_until_stop() {
        show(FluteUiState(score = twoNotes, listening = Listening(index = 0, countIn = true), beatLead = twoNotes.time.beatsPerBar))
        val ready = bounds(compose.onNodeWithText("Get ready", substring = true))
        val ended = Listening(index = 1).copy(finishing = true, often = Often.LATE, ended = true)
        show(FluteUiState(score = twoNotes, listening = ended, marks = mapOf(0 to StepMark.LATE, 1 to StepMark.LATE), beatLead = twoNotes.time.beatsPerBar))
        val words = "➡️ Often late. Try a slower speed"
        val line = bounds(compose.onNodeWithText(words))
        assertNear("where Get ready stood", (ready.top + ready.bottom) / 2, (line.top + line.bottom) / 2, 1f)
        assertInTheTopRow("the ended run", line)
        stop().assertIsDisplayed()
        show(FluteUiState(score = twoNotes)) // Stop takes the marks with the screen (since 2026-12-11)
        compose.onNodeWithText(words).assertDoesNotExist()
    }

    /** Every ended run's words are whole in the top row at 360 dp and twice the text, in every language. */
    @Test
    fun every_ended_runs_words_are_whole_in_the_top_row_in_every_language_at_360_dp_and_twice_the_text() {
        val lines = mapOf(
            Often.LATE to R.string.flute_often_late,
            Often.EARLY to R.string.flute_often_early,
            Often.MISSED to R.string.flute_often_missed,
        )
        val misses = mutableListOf<String>()
        for (locale in APP_LOCALES) {
            val own = resources(locale)
            for ((often, id) in lines) {
                val words = own.getString(id)
                val ended = Listening(index = 1).copy(finishing = true, often = often, ended = true)
                show(FluteUiState(score = twoNotes, listening = ended, beatLead = twoNotes.time.beatsPerBar), size = least, locale = locale, fontScale = 2f)
                runCatching {
                    compose.assertWholeWords("${locale.language} $often", words)
                    assertInTheTopRow("${locale.language} $often", bounds(compose.onNodeWithText(words)))
                }.onFailure { misses += it.message ?: it.toString() }
            }
        }
        assertNoMisses(misses)
    }

    /**
     * The marks are Listen to me's alone (since 2026-12-11; the user: "I think this belongs only on listen view"): the ended
     * run's screen shows them, the bubbles and the names, and after Stop the first screen shows none.
     */
    @Test
    fun the_ended_runs_screen_shows_its_marks_and_bubbles_and_after_stop_the_first_screen_shows_none() {
        show(FluteUiState(score = twoNotes, listening = Listening(index = 1, ended = true), marks = mapOf(0 to StepMark.LATE, 1 to StepMark.OTHER), heardInstead = mapOf(1 to 65), beatLead = twoNotes.time.beatsPerBar))
        compose.onNodeWithTag(FIRST_SCREEN_TAG).assertExists()
        compose.onNodeWithContentDescription("G4, 1 beat, too late").assertExists()
        compose.onNodeWithContentDescription("A4, 2 beats, another note").assertExists()
        val bubble = bounds(compose.onNodeWithText("F4", useUnmergedTree = true))
        assertTrue("the note heard instead in the flute's part", bubble.isInside(bounds(compose.onNodeWithTag(FIRST_FLUTE_TAG))))
        compose.onAllNodesWithTag(NAME_PILL_TAG, useUnmergedTree = true).assertCountEquals(2)
        stop().assertIsDisplayed()
        show(FluteUiState(score = twoNotes))
        compose.onNodeWithContentDescription("G4, 1 beat").assertExists()
        compose.onNodeWithContentDescription("G4, 1 beat, too late").assertDoesNotExist()
        compose.onNodeWithText("F4", useUnmergedTree = true).assertDoesNotExist()
        compose.onAllNodesWithTag(NAME_PILL_TAG, useUnmergedTree = true).assertCountEquals(0)
    }

    /**
     * A run that ended by itself with no line of its own keeps its screen too (since 2026-12-11): its marks and Stop, and no
     * words of its last note, which would stand stale until Stop.
     */
    @Test
    fun an_ended_run_with_no_line_keeps_its_marks_and_stop_and_says_nothing_of_its_last_note() {
        val ended = Listening(index = 1, remark = StepMark.LONG, ended = true)
        show(FluteUiState(score = twoNotes, listening = ended, marks = mapOf(0 to StepMark.FIRST_TRY, 1 to StepMark.LONG), beatLead = twoNotes.time.beatsPerBar))
        stop().assertIsDisplayed()
        compose.onNodeWithContentDescription("A4, 2 beats, held too long").assertExists()
        compose.onNodeWithText("✋ Too long, let go sooner").assertDoesNotExist()
        show(FluteUiState(score = twoNotes, listening = ended.copy(ended = false), marks = mapOf(0 to StepMark.FIRST_TRY, 1 to StepMark.LONG), beatLead = twoNotes.time.beatsPerBar))
        compose.onNodeWithText("✋ Too long, let go sooner").assertIsDisplayed()
    }

    @Test
    fun stop_stands_where_play_was_and_back_is_stop() {
        show(FluteUiState(score = twoNotes))
        val play = bounds(play())
        val listen = bounds(listen())
        show(playing(FluteUiState(score = twoNotes)))
        val stop = bounds(stop())
        assertNear("Stop's top", play.top, stop.top, 0.5f)
        assertNear("Stop's bottom", play.bottom, stop.bottom, 0.5f)
        assertNear("Stop's left", play.left, stop.left, 0.5f)
        assertNear("Stop's right", listen.right, stop.right, 0.5f)
        play().assertDoesNotExist()
        listen().assertDoesNotExist()
        back.press(compose)
        assertEquals("Back is Stop", 1, stops)
        stop().performClick()
        assertEquals(2, stops)
    }

    @Test
    fun a_run_shows_the_first_screen_in_motion_even_with_writing_open() {
        // Upright a run is the first screen whatever screen was open (a run started on its side over writing, then turned).
        show(FluteUiState(score = twoNotes))
        compose.runOnIdle { shown.view = FluteView.WRITING }
        state.value = playing(FluteUiState(score = twoNotes))
        compose.waitForIdle()
        compose.onNodeWithTag(FIRST_SCREEN_TAG).assertExists()
        compose.onNodeWithTag(WRITING_SCREEN_TAG).assertDoesNotExist()
        stop().assertIsDisplayed()
        back.press(compose)
        assertEquals("Back is Stop", 1, stops)
    }

    @Test
    fun nothing_on_the_page_opens_writing_while_the_tune_runs() {
        show(playing(FluteUiState(score = duetTune)))
        page().performTouchInput { click(center) }
        compose.onNodeWithTag(PIANO_STAFF_TAG).performTouchInput { click(center) }
        fluteRow(2).performTouchInput { click(center) }
        assertTrue("a tap in Play opens nothing: $writeOpens", writeOpens.isEmpty())
        compose.onNodeWithContentDescription("Write the piano").assertDoesNotExist()
        show(listening(twoNotes))
        page().performTouchInput { click(center) }
        assertTrue("a tap in Listen to me opens nothing: $writeOpens", writeOpens.isEmpty())
        compose.onNodeWithContentDescription("Write the piano").assertDoesNotExist()
    }

    @Test
    fun the_corner_keys_are_whole_in_play_clear_of_the_clefs_and_take_a_tap_at_their_edges() {
        // And a crowded piano (the final review of stage 3): nothing over the upper staff, so its clef stands as high as it
        // goes, and the lines at their closest, LEAST_GAP: each hand three ledger lines off its staff, the most a drawn note
        // goes (PianoPage's rule 3), the lower hand's A1 under the bass staff and G4 over it, the upper hand's F3 under the treble.
        // One chord a hand, at the start: the lines below are worked out with every moment at one place, where rule 1 keeps
        // one moment a hand.
        val quarter = PianoTime(PianoTime.PER_QUARTER)
        val crowded = twoNotes.copy(
            piano = PianoPart.of(listOf(33 to Hand.LOWER, 67 to Hand.LOWER, 53 to Hand.UPPER).map { (midi, hand) -> PianoNote(Pitch.of(midi), PianoTime.ZERO, quarter, hand) }),
        )
        for (size in listOf(least, a55)) for (tune in listOf(duetTune, crowded)) {
            show(playing(FluteUiState(score = tune)), size)
            val fluteKey = bounds(compose.onNodeWithTag(FLUTE_CORNER_TAG, useUnmergedTree = true))
            val pianoKey = bounds(compose.onNodeWithTag(PIANO_CORNER_TAG, useUnmergedTree = true))
            for ((name, key) in listOf("flute" to fluteKey, "piano" to pianoKey)) {
                assertNear("$size: the $name key's width", CORNER_KEY.dp, key.width, 0.5f)
                assertNear("$size: the $name key's height", CORNER_KEY.dp, key.height, 0.5f)
                assertTrue("$size: the $name key $key is in the page", key.isInside(bounds(page())))
            }
            // Clear of the flute's clef tip and of the piano's clef, its shadow and the air included.
            val shadow = 4.dp
            val flute = bounds(compose.onNodeWithTag(FIRST_FLUTE_TAG))
            val s = (flute.bottom - flute.top) / tuneStaffHeight(1f, marksRow = false)
            val clefTip = flute.top + (StaffGeometry.CLEF_TIP_Y * s).dp
            assertTrue("$size: the flute's key (${fluteKey.bottom}) clear of its clef's tip ($clefTip)", fluteKey.bottom + shadow + PageGeometry.CORNER_AIR.dp <= clefTip + 0.5.dp)
            val pianoLines = bounds(compose.onNodeWithTag(PIANO_STAFF_TAG))
            val lines = PianoGeometry.fit(hr.bertlab.fluteassistant.domain.engrave.PianoPage.of(state.value.score, xOf = { 0f }))
            if (tune == crowded) assertEquals("$size: the crowded piano's lines at their closest", PianoGeometry.LEAST_GAP, lines.gap, 0.001f)
            val clefTop = pianoLines.top + (lines.upper - PIANO_CLEF_RISE * lines.gap).dp
            assertTrue("$size: the piano's key (${pianoKey.bottom}) clear of its clef ($clefTop)", pianoKey.bottom + shadow + PageGeometry.CORNER_AIR.dp <= clefTop + 0.5.dp)
            // A tap at each key's top and bottom edge reaches it, not the lines around it.
            val naps = fluteNaps + pianoNaps
            for (tag in listOf(FLUTE_CORNER_TAG, PIANO_CORNER_TAG)) {
                compose.onNodeWithTag(tag, useUnmergedTree = true).performTouchInput { click(Offset(width / 2f, 2.dp.toPx())) }
                compose.onNodeWithTag(tag, useUnmergedTree = true).performTouchInput { click(Offset(width / 2f, height - 2.dp.toPx())) }
            }
            assertEquals("$size: two taps on each key", naps + 4, fluteNaps + pianoNaps)
            assertTrue("$size: no tap opened writing", writeOpens.isEmpty())
        }
    }

    @Test
    fun everything_fits_at_618_x_360_and_at_651_x_412_while_the_tune_runs() {
        val runs = listOf(
            "Play" to playing(FluteUiState(score = twoNotes), stone = 0),
            "Play with a piano" to playing(FluteUiState(score = duetTune), stone = 0),
            "Listen to me" to listening(twoNotes),
            "Listen to me with a piano" to listening(duetTune),
        )
        for (size in listOf(least, a55)) for ((name, run) in runs) {
            show(run, size)
            val case = "$size $name"
            val tab = bounds(compose.onNodeWithTag(TAB))
            assertFalse("$case: no scroll", compose.onNodeWithTag(FIRST_SCREEN_TAG).fetchSemanticsNode().config.contains(SemanticsActions.ScrollBy))
            assertTrue("$case: Stop is in the tab", bounds(stop()).bottom <= tab.bottom - 16.dp + 0.5.dp)
            val page = bounds(page())
            assertTrue("$case: the page ends over Stop", page.bottom <= bounds(stop()).top)
            assertInTheTopRow(case, bounds(compose.onNodeWithText(if (run.isListening) "👀 Check your fingers" else "🪈 Get ready: G4")))
        }
    }

    @Test
    fun at_602_x_360_and_twice_the_text_the_screen_scrolls_to_stop() {
        // FluteDuetTest's fit test until stage 3, on the page: below its least the run's screen scrolls, and Stop is reached.
        // A duet up to c⁴: a plain one fits here since its marks row went to the music (2026-12-11).
        val highDuet = score(listOf(note(67, HoldLength.QUARTER), note(96, HoldLength.QUARTER))).copy(piano = piano)
        show(playing(FluteUiState(score = highDuet)), DpSize(360.dp, 602.dp), fontScale = 2f)
        assertTrue("the screen scrolls", compose.onNodeWithTag(FIRST_SCREEN_TAG).fetchSemanticsNode().config.contains(SemanticsActions.ScrollBy))
        stop().performScrollTo().assertIsDisplayed()
        assertTrue("Stop is reached in the tab", bounds(stop()).bottom <= bounds(compose.onNodeWithTag(TAB)).bottom + 0.5.dp)
    }

    /** Forty-one quarter notes, the first the only D4, so its step can be asked for (as on its side). */
    private val longTune: Score = score(listOf(note(62, HoldLength.QUARTER)) + List(40) { note(60, HoldLength.QUARTER) })

    private fun theFirstStep() = compose.onAllNodesWithContentDescription("D4, 1 beat")

    /** No frame of [frames] after [change] ([what]) shows the row's first step: the staff never goes back to its start. */
    private fun assertTheStaffNeverGoesBackToItsStart(what: String, frames: Int = 90, change: () -> Unit) {
        compose.mainClock.autoAdvance = false
        theFirstStep().assertCountEquals(0)
        compose.runOnIdle { change() }
        repeat(frames) { frame ->
            compose.mainClock.advanceTimeByFrame()
            assertEquals("$what, frame $frame: the staff shows its first step again", 0, theFirstStep().fetchSemanticsNodes().size)
        }
        compose.mainClock.autoAdvance = true
    }

    @Test
    fun the_staff_keeps_its_place_when_play_starts_and_when_it_stops() {
        // Call 14: the page is one staff at rest and in a run, so a run neither scrolls it in from bar 1 nor sends it back
        // there when it ends; what the run earned stays in view.
        show(FluteUiState(score = longTune), least)
        repeat(4) {
            fluteRow(41).performTouchInput { swipeLeft() }
            compose.waitForIdle()
        }
        settle()
        assertTheStaffNeverGoesBackToItsStart("Play starts") { state.value = playing(FluteUiState(score = longTune), index = 38) }
        assertTheStaffNeverGoesBackToItsStart("Play stops") { state.value = FluteUiState(score = longTune) }
        // Listen to me's ended screen, then Stop.
        show(FluteUiState(score = longTune, listening = Listening(index = 38), beatLead = 4), least)
        compose.waitForIdle()
        assertTheStaffNeverGoesBackToItsStart("the run ends") { state.value = state.value.copy(listening = Listening(index = 38).copy(finishing = true, often = Often.LATE, ended = true)) }
        assertTheStaffNeverGoesBackToItsStart("Stop after the run") { state.value = FluteUiState(score = longTune) }
    }

    @Test
    fun every_line_of_listen_to_me_is_whole_in_every_language_at_360_and_twice_the_text() {
        val lines = listOf(
            Listening(index = 0, hearing = Hearing.QUIET_UNCLEAR) to R.string.advice_come_closer,
            Listening(index = 0, hearing = Hearing.LOUD_UNCLEAR) to R.string.advice_clear_note,
            Listening(index = 0, remark = StepMark.LONG) to R.string.advice_too_long,
            Listening(index = 0, remark = StepMark.EARLY) to R.string.advice_wait_for_tick,
            Listening(index = 0, remark = StepMark.LATE) to R.string.advice_sooner,
            Listening(index = 0, remark = StepMark.HIGH) to R.string.too_high,
            Listening(index = 0, tongued = true) to R.string.advice_join,
            Listening(index = 0, remark = StepMark.SHORT) to R.string.advice_hold_longer,
            Listening(index = 0, remark = StepMark.SHORT, faded = true) to R.string.advice_out_of_air,
            Listening(index = 0, wrong = WrongNote(0, 64)) to R.string.advice_check_fingers,
        )
        val misses = mutableListOf<String>()
        for (locale in APP_LOCALES) {
            val own = resources(locale)
            show(FluteUiState(score = twoNotes), least, locale, fontScale = 2f)
            for ((listening, id) in lines) {
                val words = own.getString(id)
                compose.runOnIdle { state.value = FluteUiState(score = twoNotes, listening = listening) }
                runCatching {
                    assertWhole("${locale.language}: $words", compose.onNodeWithText(words), textScale = 2f)
                    assertInTheTopRow("${locale.language}: $words", bounds(compose.onNodeWithText(words)))
                }.onFailure { misses += it.message ?: it.toString() }
            }
        }
        assertNoMisses(misses)
    }

    @Test
    fun listen_to_me_shows_no_corner_and_a_nap_of_plays_shows_nowhere() {
        // Listen to me is the flute alone (since 2026-12-11), with no corner picture, so no 💤 says the flute sleeps while the
        // child plays it (the final review of stage 3, m3, when the corner stood there awake). Since 2026-12-12 a nap ends with
        // its Play, and neither screen shows one even if handed it (the user: "first view can't show disabled state").
        show(listening(duetTune, wrong = false).copy(fluteAsleep = true))
        compose.onNodeWithTag(FLUTE_CORNER_TAG, useUnmergedTree = true).assertDoesNotExist()
        compose.onAllNodesWithTag(CORNER_SLEEP_TAG, useUnmergedTree = true).assertCountEquals(0)
        compose.runOnIdle { state.value = FluteUiState(score = duetTune, fluteAsleep = true) }
        compose.onNodeWithTag(FLUTE_CORNER_TAG, useUnmergedTree = true).assertExists()
        compose.onAllNodesWithTag(CORNER_SLEEP_TAG, useUnmergedTree = true).assertCountEquals(0)
    }

    /** Forty-one quarter notes up and up the semitones from C4, so the steps in view are told apart by what each says. */
    private val climbing: Score = score(List(41) { note(60 + it % 12, HoldLength.QUARTER) })

    @Test
    fun stop_leaves_the_steps_where_the_run_had_them() {
        // The run's place is kept (call 14) and the count-in's room goes at Stop (the stones are the run's): the steps must
        // stay where they stood, not slide left by that room (the final review of stage 3, I2).
        show(FluteUiState(score = climbing), least)
        compose.runOnIdle { state.value = playing(FluteUiState(score = climbing), index = 20) }
        settle()
        val ran = steps(41).associate { (left, said) -> said to left }
        compose.runOnIdle { state.value = FluteUiState(score = climbing) }
        settle()
        val after = steps(41).filter { (_, said) -> said in ran }
        assertTrue("some steps of the run's place are still in view: ${steps(41)} against $ran", after.size >= 3)
        after.forEach { (left, said) -> assertNear("$said after Stop", ran.getValue(said), left, 1f) }
    }

    @Test
    fun stop_on_a_stone_of_the_count_in_shows_the_tune_from_its_start() {
        show(FluteUiState(score = longTune), least)
        val atRest = bounds(theFirstStep()[0])
        compose.runOnIdle { state.value = playing(FluteUiState(score = longTune), index = 0, stone = 3) }
        settle()
        compose.runOnIdle { state.value = FluteUiState(score = longTune) }
        settle()
        theFirstStep().assertCountEquals(1)
        assertNear("the first step where it stands at rest", atRest.left, bounds(theFirstStep()[0]).left, 1f)
    }

    @Test
    fun a_file_that_comes_while_the_tune_runs_shows_its_tune_from_its_start() {
        // A file ends the run and changes the tune in one step (the view model's onIncoming): the run's place is the old
        // tune's, and the first screen shows a tune from its start (the final review of stage 3, I1).
        show(FluteUiState(score = longTune), least)
        val atRest = bounds(theFirstStep()[0])
        compose.runOnIdle { state.value = playing(FluteUiState(score = longTune), index = 38) }
        settle()
        theFirstStep().assertCountEquals(0)
        val another = score(listOf(note(62, HoldLength.QUARTER)) + List(39) { note(64, HoldLength.QUARTER) })
        compose.runOnIdle { state.value = FluteUiState(score = another) }
        settle()
        theFirstStep().assertCountEquals(1)
        assertNear("the new tune's first step where a first step stands at rest", atRest.left, bounds(theFirstStep()[0]).left, 1f)
    }

    @Test
    fun play_of_a_tune_whose_piano_goes_on_keeps_its_place_when_it_ends() {
        // Play's line goes on with a rest to the piano's end (Performance.scoreToPlay) and goes back to the child's at the end:
        // the same tune, so the place stays.
        val longer = longTune.copy(piano = PianoPart.of(listOf(PianoNote(Pitch.of(48), PianoTime.ZERO, PianoTime(PianoTime.PER_QUARTER * 44), Hand.LOWER))))
        show(FluteUiState(score = longer), least)
        repeat(4) {
            fluteRow(41).performTouchInput { swipeLeft() }
            compose.waitForIdle()
        }
        settle()
        val play = playing(FluteUiState(score = longer), index = 38)
        assertTrue("Play's line is the child's and a rest", play.playScore != null && play.tune.size == longer.line.items.size + 1)
        assertTheStaffNeverGoesBackToItsStart("Play starts") { state.value = play }
        assertTheStaffNeverGoesBackToItsStart("Play ends") { state.value = FluteUiState(score = longer) }
    }

    /** Three bars of a chord a beat, C4 over C3: a piano that goes on past [twoNotes] and is the whole of [pianoOnly]. */
    private val threeBars: PianoPart = PianoPart.of(
        (0 until 12).flatMap { beat ->
            val at = PianoTime(beat * PianoTime.PER_QUARTER)
            val quarter = PianoTime(PianoTime.PER_QUARTER)
            listOf(PianoNote(Pitch.of(60), at, quarter, Hand.UPPER), PianoNote(Pitch.of(48), at, quarter, Hand.LOWER))
        },
    )

    /** A tune of only a piano. */
    private val pianoOnly: Score = Score(piano = threeBars)

    /**
     * The page lays the piano's lines along the flute's row, and since 2026-12-16 draws at rest the line Play draws: the
     * child's line with a rest to the piano's end where the piano goes on past the flute (`FluteUiState.pageScore`). Until then
     * the rest was Play's alone, and at rest an outro's notes stood at the flute's end, one in view and the rest left out.
     */
    @Test
    fun a_tune_whose_piano_goes_on_past_the_flute_shows_at_rest_the_line_play_shows() {
        val outro = twoNotes.copy(piano = threeBars)
        show(FluteUiState(score = outro))
        val atRest = steps(2)
        assertEquals("the child's notes and the page's rest to the piano's end", listOf("G4, 1 beat", "A4, 2 beats", "Rest, 9 beats"), atRest.map { it.second })
        show(playing(FluteUiState(score = outro)))
        val inPlay = steps(2)
        assertEquals("Play's line", atRest.map { it.second }, inPlay.map { it.second })
        // The same row: every step as far from the first as at rest (Play's count-in moves the row, not its steps' spacing).
        atRest.zip(inPlay).forEach { (rest, play) ->
            assertNear("${rest.second} from the first step", rest.first - atRest[0].first, play.first - inPlay[0].first, 0.5f)
        }
    }

    /**
     * A tune of only a piano draws its piano's notes at rest (since 2026-12-16): the flute's lines hold the rest to the
     * piano's end, as in Play, and not the empty slot's "Tap the lines to write a tune" (a book with only a piano is not empty,
     * `SONGBOOK.md`). A tap on the flute's lines still opens the flute's writing.
     */
    @Test
    fun a_tune_of_only_a_piano_shows_its_notes_at_rest_on_the_flutes_rest() {
        show(FluteUiState(score = pianoOnly))
        compose.onNodeWithText("✏️ Tap the lines to write a tune").assertDoesNotExist()
        assertEquals(listOf("Rest, 12 beats"), steps(0).map { it.second })
        show(playing(FluteUiState(score = pianoOnly)))
        assertEquals("Play's line", listOf("Rest, 12 beats"), steps(0).map { it.second })
        show(FluteUiState(score = pianoOnly))
        compose.onNodeWithContentDescription("Rest, 12 beats").performClick()
        compose.waitForIdle()
        assertEquals(listOf(Part.FLUTE), writeOpens)
    }

    /**
     * Writing draws the child's line and the page that line with a rest to the piano's end (since 2026-12-16): a place the
     * child put the writing staff at is still the first screen's. A chosen part's first step is where the first screen
     * stands by itself, so the child's place at bar 1 is told apart from it.
     */
    @Test
    fun the_first_screen_keeps_a_place_the_child_scrolled_to_in_writing_where_the_piano_goes_on_past_the_flute() {
        val outro = long.copy(piano = PianoPart.of(listOf(PianoNote(Pitch.of(48), PianoTime.ZERO, PianoTime(PianoTime.PER_QUARTER * 24), Hand.LOWER))))
        show(FluteUiState(score = outro, chosenPart = ChosenPart(10, 12)), least)
        settle()
        assertNotEquals("the page stands at the part, not at bar 1", "C4, 1 beat", firstStep(14))
        compose.runOnIdle { shown.view = FluteView.WRITING }
        compose.waitForIdle()
        scrollToTheStart(14) { fluteRow(14) }
        compose.onNodeWithContentDescription("Done writing").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag(FIRST_SCREEN_TAG).assertExists()
        assertEquals("the first screen keeps the child's place", "C4, 1 beat", firstStep(14))
    }

    /** The node's pixels, row by row. */
    private fun pixels(node: SemanticsNodeInteraction): IntArray {
        val map = node.captureToImage().toPixelMap()
        return IntArray(map.width * map.height) { map[it % map.width, it / map.width].hashCode() }
    }

    private companion object {
        const val TAB = "tab"

        /** How far the G clef reaches over the top line of the piano's upper staff, in spaces: its tip, at the clef's share. */
        val PIANO_CLEF_RISE = hr.bertlab.fluteassistant.ui.common.MusicSymbols.CLEF_RISE * 0.875f - 3f
    }
}
