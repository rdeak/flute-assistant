// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.
package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.hasParent
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.bertlab.fluteassistant.domain.edit.HoldLength
import hr.bertlab.fluteassistant.domain.flute.ChosenPart
import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.Hand
import hr.bertlab.fluteassistant.domain.score.KeySignature
import hr.bertlab.fluteassistant.domain.score.PianoNote
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.note
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.ui.common.ChunkyDepth
import hr.bertlab.fluteassistant.ui.common.LocaleProvider
import hr.bertlab.fluteassistant.ui.common.Phone
import hr.bertlab.fluteassistant.ui.common.SidewaysHost
import hr.bertlab.fluteassistant.ui.common.UprightHost
import hr.bertlab.fluteassistant.ui.common.assertNear
import hr.bertlab.fluteassistant.ui.common.bounds
import hr.bertlab.fluteassistant.ui.common.change
import hr.bertlab.fluteassistant.ui.common.isInside
import hr.bertlab.fluteassistant.ui.metronome.MetronomeUiState
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The first screen's two 🗑️ keys (since 2026-12-17, spec `2026-12-17-flute-first-screen-focus-design.md`, "The two clear
 * keys"): the flute's under the clef in the empty names row, which erases the whole tune, and the open piano's on its band
 * before ▴, which erases the piano. Each only asks ([FluteActions.onClearAsk]); its drawer is `ClearDrawerTest`'s.
 */
@RunWith(AndroidJUnit4::class)
class ClearKeysTest {

    @get:Rule
    val compose = createComposeRule()

    private data class Frame(val size: DpSize, val sideways: Boolean, val phone: Phone)

    private lateinit var state: MutableState<FluteUiState>
    private lateinit var frame: MutableState<Frame>

    /** What the keys asked, and every other call the page made, in order. */
    private val clearAsks = mutableListOf<ClearWhat>()
    private val calls = mutableListOf<String>()

    private val a55 = DpSize(412.dp, 651.dp)
    private val sideways = Phone(915, 411)

    private val fluteTune: Score = score(note(67, HoldLength.QUARTER), note(69, HoldLength.HALF), note(71, HoldLength.QUARTER))

    private val duet: Score = fluteTune.copy(
        piano = PianoPart.of(
            (0 until 4).flatMap { beat ->
                val at = PianoTime(beat * PianoTime.PER_QUARTER)
                val quarter = PianoTime(PianoTime.PER_QUARTER)
                listOf(PianoNote(Pitch.of(60), at, quarter, Hand.UPPER), PianoNote(Pitch.of(48), at, quarter, Hand.LOWER))
            },
        ),
    )

    /** Review Focus 4: a quarter's pickup in four sharps, up to c⁴ (MIDI 96, C7), the most room before and over the first step. */
    private val pickupToC4InFourSharps: Score =
        score(n(96, 4), n(72, 16), key = KeySignature(4), pickup = Duration.QUARTER)

    private fun show(initial: FluteUiState, size: DpSize = a55, onItsSide: Boolean = false, phone: Phone = sideways) {
        clearAsks.clear()
        calls.clear()
        val wanted = Frame(size, onItsSide, phone)
        if (::state.isInitialized) {
            compose.change {
                state.value = initial
                frame.value = wanted
            }
            return
        }
        state = mutableStateOf(initial)
        frame = mutableStateOf(wanted)
        compose.setContent {
            val now = frame.value
            LocaleProvider(Locale.ENGLISH) {
                if (now.sideways) {
                    SidewaysHost(width = now.phone.width, height = now.phone.height) { Content() }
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
                    onClearAsk = { clearAsks += it },
                    onWriteOpen = { calls += "write ${it.name.lowercase()}" },
                    onPianoFold = { calls += "fold" },
                    onPartMove = { from, to -> calls += "choose $from-$to" },
                    onPartSettled = { calls += "settle ${it.name.lowercase()}" },
                ),
            )
        }
    }

    private fun node(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true)

    /**
     * The flute's row's clip, where its notes start after the clef, the key and the time figures, and where a hold begins to
     * choose a part: `notesClip` at the scale the flute's part is drawn at, read off its height (as `ChosenPartScreenTest`).
     */
    private fun rowClip(score: Score): Dp = bounds(node(FIRST_FLUTE_TAG)).left + (StaffGeometry.notesClip(score.key) * fluteScale(score)).dp

    /** The scale the flute's part is drawn at, read off its height ([marksRow]: the flute alone; beside the piano none). */
    private fun fluteScale(score: Score, marksRow: Boolean = true): Float {
        val flute = bounds(node(FIRST_FLUTE_TAG))
        val items = score.line.items
        return (flute.bottom - flute.top).value /
            tuneStaffHeight(1f, StaffGeometry.roomOver(items), MarkGeometry.under(items), namesRow = true, marksRow = marksRow).value
    }

    @Test
    fun the_flutes_bin_stands_under_the_clef_at_rest_and_asks() {
        show(FluteUiState(score = fluteTune))
        val bin = bounds(node(CLEAR_ALL_TAG))
        val staff = bounds(node(FIRST_FLUTE_TAG))
        assertTrue("the bin $bin left of the row's clip ${rowClip(fluteTune)}", bin.right <= rowClip(fluteTune) + PIXEL)
        assertTrue("the bin $bin in the flute's part $staff", bin.isInside(staff))
        node(CLEAR_ALL_TAG).performClick()
        assertEquals(listOf(ClearWhat.ALL), clearAsks)
        assertEquals(emptyList<String>(), calls)
    }

    @Test
    fun no_bin_on_an_empty_slot_in_play_in_listen_to_me_or_with_a_part_chosen() {
        for ((name, shown) in listOf(
            "the empty slot" to FluteUiState(),
            "Play" to playing(FluteUiState(score = fluteTune)),
            "Listen to me" to listening(fluteTune),
            "a part chosen" to FluteUiState(score = fluteTune, chosenPart = ChosenPart(0, 1)),
            "a part chosen, the piano open" to FluteUiState(score = duet, pianoOpen = true, chosenPart = ChosenPart(0, 1)),
        )) {
            show(shown)
            assertEquals("$name: the flute's bin", 0, compose.onAllNodes(hasTestTag(CLEAR_ALL_TAG), useUnmergedTree = true).fetchSemanticsNodes().size)
            assertEquals("$name: the piano's bin", 0, compose.onAllNodes(hasTestTag(CLEAR_PIANO_TAG), useUnmergedTree = true).fetchSemanticsNodes().size)
        }
    }

    @Test
    fun the_pianos_bin_stands_on_the_band_before_the_fold_chip_only_while_the_piano_is_open() {
        show(FluteUiState(score = duet))
        node(CLEAR_PIANO_TAG).assertDoesNotExist()
        node(CLEAR_ALL_TAG).assertExists()
        show(FluteUiState(score = duet, pianoOpen = true))
        val bin = bounds(node(CLEAR_PIANO_TAG))
        val chip = bounds(node(FOLD_CHIP_TAG))
        assertNear("on the divider's line", (chip.top + chip.bottom) / 2, (bin.top + bin.bottom) / 2, 0.5f)
        assertTrue("the bin $bin before ▴ $chip, their touch boxes apart", bin.right <= chip.left + 0.5.dp)
        node(CLEAR_PIANO_TAG).performClick()
        assertEquals(listOf(ClearWhat.PIANO), clearAsks)
        node(CLEAR_ALL_TAG).assertExists()
    }

    /**
     * The piano's key stays on its band (since 2026-12-22): its face begins no higher than the band, and its shadow ends
     * over the room the piano's notes are drawn in, which begins [PianoGeometry.EDGE] under the band. At the spec's 36 dp,
     * taller than the band, its shadow stood over the top of a high piano note under it; lifted clear of that note, its
     * top stood over a loudness letter under a low flute note on a phone on its side (the app's pictures of that day).
     */
    @Test
    fun the_pianos_bin_and_its_shadow_stay_on_the_band() = assertThePianosBinStaysOnItsBand(onItsSide = false)

    @Test
    fun on_its_side_the_pianos_bin_and_its_shadow_stay_on_the_band() = assertThePianosBinStaysOnItsBand(onItsSide = true)

    private fun assertThePianosBinStaysOnItsBand(onItsSide: Boolean) {
        show(FluteUiState(score = duet, pianoOpen = true), onItsSide = onItsSide)
        val chip = bounds(node(FOLD_CHIP_TAG))
        val divider = (chip.top + chip.bottom) / 2
        // The key's picture stands in its face's middle.
        val picture = bounds(compose.onNode(hasParent(hasTestTag(CLEAR_PIANO_TAG)), useUnmergedTree = true))
        val middle = (picture.top + picture.bottom) / 2
        val top = middle - (PageGeometry.PIANO_BIN_FACE / 2).dp
        val foot = middle + (PageGeometry.PIANO_BIN_FACE / 2).dp + ChunkyDepth
        val band = divider - (PageGeometry.BAND / 2).dp
        val notes = divider + (PageGeometry.BAND / 2 + PianoGeometry.EDGE).dp
        assertTrue("the key and its shadow end at $foot, the piano's notes begin at $notes", foot < notes)
        assertTrue("the key's face begins at $top, the band at $band", top >= band - PIXEL)
    }

    @Test
    fun on_its_side_with_the_piano_open_the_flutes_bin_is_not_shown_and_folded_it_is() {
        show(FluteUiState(score = duet, pianoOpen = true), onItsSide = true)
        node(CLEAR_ALL_TAG).assertDoesNotExist()
        node(CLEAR_PIANO_TAG).assertExists()
        show(FluteUiState(score = duet), onItsSide = true)
        node(CLEAR_ALL_TAG).assertExists()
        show(FluteUiState(score = fluteTune), onItsSide = true)
        node(CLEAR_ALL_TAG).assertExists()
    }

    @Test
    fun the_bins_say_their_names() {
        show(FluteUiState(score = duet, pianoOpen = true))
        compose.onNodeWithContentDescription("Erase the whole tune").assertHasClickAction().performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithContentDescription("Erase the piano").assertHasClickAction().performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf(ClearWhat.ALL, ClearWhat.PIANO), clearAsks)
    }

    /**
     * Where the room before the first step cannot hold the key with its face inside the card's outline (a tune up to c⁴ in a
     * window 640 x 320 on its side, two apps side by side: the page under 0.58, and under 0.55, where the names row cannot hold
     * it under the clef either), it is not shown, never over a note or the outline, as the words that do not fit. On the least phone on its side, 640 x 360, the same tune is drawn at 0.62 and the
     * key stands (the test above); upright the page is never under 0.8, and it always does.
     */
    @Test
    fun where_the_room_before_the_first_step_cannot_hold_it_there_is_no_bin() {
        show(FluteUiState(score = score(n(96, 4), n(72, 16))), onItsSide = true, phone = Phone(640, 320))
        node(CLEAR_ALL_TAG).assertDoesNotExist()
        show(FluteUiState(score = score(n(96, 4), n(72, 16))), size = DpSize(360.dp, 618.dp))
        node(CLEAR_ALL_TAG).assertExists()
    }

    /** Review Focus 1. */
    @Test
    fun a_tune_of_only_a_piano_has_the_flutes_bin() {
        show(FluteUiState(score = Score(piano = duet.piano)))
        node(CLEAR_ALL_TAG).assertExists()
    }

    /**
     * Review Focus 4: the bin's touch box (a hold there asks, never chooses) never reaches the first step's, upright on the
     * least phone with no sign and with four sharps, and on a 640 x 360 phone on its side, where the room before the first
     * step is under the 48 dp box and the key stands nearer the page's edge; and it stays in the page. The clip is read off
     * the part's height, so the two may differ by a pixel's rounding ([PIXEL]).
     */
    @Test
    fun the_flutes_bin_stays_clear_of_the_first_step_on_the_least_phone() {
        val toC4 = score(n(96, 4), n(72, 16))
        for ((name, shown, onItsSide) in listOf(
            Triple("four sharps, 360 x 618", pickupToC4InFourSharps, false),
            Triple("no sign, 360 x 618", toC4, false),
            Triple("a plain tune, 640 x 360 on its side", fluteTune, true),
            Triple("no sign up to c⁴, 640 x 360 on its side", toC4, true),
        )) {
            if (onItsSide) {
                show(FluteUiState(score = shown), onItsSide = true, phone = Phone(640, 360))
            } else {
                show(FluteUiState(score = shown), size = DpSize(360.dp, 618.dp))
            }
            val bin = bounds(node(CLEAR_ALL_TAG))
            assertTrue("$name: the bin $bin left of the row's clip ${rowClip(shown)}", bin.right <= rowClip(shown) + PIXEL)
            assertTrue("$name: the bin $bin in the page ${bounds(node(FLUTE_PAGE_TAG))}", bin.isInside(bounds(node(FLUTE_PAGE_TAG))))
        }
    }

    /**
     * The final review of stage 2: down the page the bin's middle is the names row's, where the pills stand, and its touch box
     * (its face and its shadow) stays in the flute's part: beside an open piano at 0.8, where the names row has 29 dp under
     * its middle, it stands that little higher.
     */
    @Test
    fun the_flutes_bin_stands_on_the_names_row_inside_the_flutes_part() {
        show(FluteUiState(score = fluteTune))
        val items = fluteTune.line.items
        val middle = StaffGeometry.namesMiddle(StaffGeometry.roomOver(items), MarkGeometry.under(items)) * fluteScale(fluteTune)
        val bin = bounds(node(CLEAR_ALL_TAG))
        assertNear("on the names row's middle", bounds(node(FIRST_FLUTE_TAG)).top + middle.dp, (bin.top + bin.bottom) / 2, PIXEL.value)
        show(FluteUiState(score = pickupToC4InFourSharps.copy(piano = duet.piano), pianoOpen = true), size = DpSize(360.dp, 618.dp))
        val lifted = bounds(node(CLEAR_ALL_TAG))
        val flute = bounds(node(FIRST_FLUTE_TAG))
        assertTrue("beside the piano at 0.8: $lifted inside the flute's part $flute", lifted.bottom <= flute.bottom + PIXEL)
    }

    /**
     * The final review of stage 2: where the names row cannot hold the key under the clef (a page drawn under about 0.55, on
     * its side in a short window), there is none, though four sharps leave it the room across.
     */
    @Test
    fun where_the_names_row_cannot_hold_it_under_the_clef_there_is_no_bin() {
        show(FluteUiState(score = pickupToC4InFourSharps), onItsSide = true, phone = Phone(640, 320))
        node(CLEAR_ALL_TAG).assertDoesNotExist()
        show(FluteUiState(score = pickupToC4InFourSharps), onItsSide = true, phone = Phone(640, 360))
        node(CLEAR_ALL_TAG).assertExists()
    }

    /**
     * Plan call P3 as reworded at stage 1's final review: a hold on a 🗑️, at its touch box's edges too, which reach into the
     * parts, is its tap at the lift: it asks once and chooses no part.
     */
    @Test
    fun a_hold_on_either_bin_asks_once_and_chooses_no_part() {
        show(FluteUiState(score = duet, pianoOpen = true))
        for ((tag, what) in listOf(CLEAR_ALL_TAG to ClearWhat.ALL, CLEAR_PIANO_TAG to ClearWhat.PIANO)) {
            for ((name, y) in listOf("top" to 4f, "middle" to 24f, "foot" to 44f)) {
                clearAsks.clear()
                calls.clear()
                compose.holdOn(node(tag)) { Offset(center.x, y * density) }
                assertEquals("a hold on $what's bin, $name", listOf(what), clearAsks)
                assertEquals("$what's bin, $name: nothing else", emptyList<String>(), calls)
            }
        }
    }

    private companion object {
        /** A pixel at the test's density (2.625), for a place read off a height and one laid out: they round apart. */
        val PIXEL = 0.4.dp
    }
}
