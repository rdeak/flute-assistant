// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.bertlab.fluteassistant.domain.edit.HoldLength
import hr.bertlab.fluteassistant.domain.flute.Book
import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.Hand
import hr.bertlab.fluteassistant.domain.score.KeySignature
import hr.bertlab.fluteassistant.domain.score.Letter
import hr.bertlab.fluteassistant.domain.score.PianoNote
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Pitch as WrittenPitch
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.domain.score.note
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.ui.common.BackKey
import hr.bertlab.fluteassistant.ui.common.LocaleProvider
import hr.bertlab.fluteassistant.ui.common.Phone
import hr.bertlab.fluteassistant.ui.common.SidewaysHost
import hr.bertlab.fluteassistant.ui.common.UprightHost
import hr.bertlab.fluteassistant.ui.common.assertNear
import hr.bertlab.fluteassistant.ui.common.bounds
import hr.bertlab.fluteassistant.ui.common.needsDevice
import hr.bertlab.fluteassistant.ui.metronome.MetronomeUiState
import hr.bertlab.fluteassistant.ui.theme.DarkFluteColors
import hr.bertlab.fluteassistant.ui.theme.FluteAssistantTheme
import hr.bertlab.fluteassistant.ui.theme.InkOnFill
import hr.bertlab.fluteassistant.ui.theme.LightFluteColors
import java.util.Locale
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The slot drawer (since 2026-12-10, spec `2026-12-10-flute-tab-redesign-design.md`, "The slot drawer"; plan Task 7): the
 * six slots as tiles, each its number over its first notes (an empty one's label dashed, a piano-only one's the piano), the
 * open one in the chosen colour; three by two upright, six in a row on a phone on its side. A tile opens its book, and
 * Back, the scrim and a swipe down close the drawer with nothing changed. It replaced the shelf screen, whose tests of the
 * cover's face moved here.
 */
@RunWith(AndroidJUnit4::class)
class SlotDrawerTest {

    @get:Rule
    val compose = createComposeRule()

    private val back = BackKey()
    private val slots = mutableListOf<Int>()
    private var dismissals = 0

    /** Six books, all empty but book 2's, which holds three notes. */
    private val threeNotesInTwo = List(6) { Book() }.toMutableList().also {
        it[1] = Book(score(listOf(note(60, HoldLength.QUARTER), note(62, HoldLength.QUARTER), note(64, HoldLength.QUARTER)), tempo = 120))
    }

    /** Six books, all empty but book 2's, which holds a piano and no flute note. */
    private val pianoInTwo = List(6) { Book() }.toMutableList().also {
        val piano = PianoPart.of(listOf(48, 52, 55).mapIndexed { i, midi -> PianoNote(WrittenPitch.of(midi), PianoTime(i * 48), PianoTime(48), Hand.LOWER) })
        it[1] = Book(score(emptyList(), tempo = 120).copy(piano = piano))
    }

    private val englishTiles = listOf("Book 1, open now", "Book 2, 3 notes", "Book 3, empty", "Book 4, empty", "Book 5, empty", "Book 6, empty")

    /** The drawer alone over a tab of [size] upright, or a phone [phone] on its side. */
    private fun show(
        books: List<Book> = threeNotesInTwo,
        openBook: Int = 0,
        size: DpSize = DpSize(412.dp, 653.dp),
        phone: Phone? = null,
        locale: Locale = Locale.ENGLISH,
        fontScale: Float = 1f,
    ) {
        compose.setContent {
            back.Watch()
            LocaleProvider(locale) {
                val content = @androidx.compose.runtime.Composable {
                    Box(Modifier.fillMaxSize().testTag(ROOM)) {
                        SlotDrawer(books = books, openBook = openBook, onSlot = { slots += it }, onDismiss = { dismissals++ })
                    }
                }
                if (phone != null) SidewaysHost(phone.width, phone.height, fontScale) { content() } else UprightHost(size, fontScale) { content() }
            }
        }
        compose.waitForIdle()
    }

    private fun tile(description: String) = compose.onNodeWithContentDescription(description)

    @Test
    fun six_tiles_show_their_numbers_and_first_notes_the_open_one_chosen() {
        show()
        englishTiles.forEach { tile(it).assertExists() }
        tile("Book 1, open now").assertIsSelected()
        tile("Book 2, 3 notes").assertIsNotSelected()
        // Book 2's first notes stand on it as bubbles, named.
        listOf("C4", "D4", "E4").forEach { assertTrue("$it on book 2", compose.onAllNodesWithText(it, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()) }
    }

    /** The open tile is filled with the chosen colour and the others are not (a device's pixels: the JVM's captures in a batch are not to be trusted). */
    @Test
    fun the_open_tile_is_in_the_chosen_colour() {
        needsDevice()
        show()
        assertTrue("the open tile is filled with the chosen colour", share(tile("Book 1, open now").captureToImage().toPixelMap(), LightFluteColors.chosen) > 0.3f)
        assertTrue("another tile is not", share(tile("Book 2, 3 notes").captureToImage().toPixelMap(), LightFluteColors.chosen) < 0.05f)
    }

    /** The share of [pixels] within a little of [color]. */
    private fun share(pixels: PixelMap, color: Color): Float {
        var near = 0
        for (y in 0 until pixels.height) for (x in 0 until pixels.width) {
            val p = pixels[x, y]
            if (abs(p.red - color.red) < 0.03f && abs(p.green - color.green) < 0.03f && abs(p.blue - color.blue) < 0.03f) near++
        }
        return near.toFloat() / (pixels.width * pixels.height)
    }

    @Test
    fun a_tile_reports_its_slot() {
        show()
        tile("Book 2, 3 notes").performClick()
        tile("Book 1, open now").performClick()
        assertEquals(listOf(1, 0), slots)
        assertEquals("a tile closes nothing by itself: the view model does", 0, dismissals)
    }

    @Test
    fun back_and_the_scrim_dismiss_it() {
        show()
        back.press(compose)
        assertEquals(1, dismissals)
        // A tap high on the room is on the scrim, over the drawer.
        compose.onNodeWithTag(ROOM).performTouchInput { click(Offset(centerX, 20f)) }
        assertEquals(2, dismissals)
        assertTrue(slots.isEmpty())
    }

    @Test
    fun upright_the_six_stand_three_by_two_inside_the_tab() {
        show()
        val room = bounds(compose.onNodeWithTag(ROOM))
        val tiles = englishTiles.map { bounds(tile(it)) }
        assertNear("the first row", tiles[0].top, tiles[1].top)
        assertNear("the first row", tiles[0].top, tiles[2].top)
        assertNear("the second row", tiles[3].top, tiles[4].top)
        assertNear("the second row", tiles[3].top, tiles[5].top)
        assertTrue("two rows", tiles[3].top >= tiles[0].bottom)
        assertNear("three columns", tiles[0].left, tiles[3].left)
        tiles.forEach { assertTrue("$it inside $room", it.left >= room.left && it.right <= room.right && it.top >= room.top && it.bottom <= room.bottom) }
        assertNear("the tiles are as wide as each other", tiles[0].right - tiles[0].left, tiles[5].right - tiles[5].left)
    }

    @Test
    fun the_six_fit_a_short_phone() {
        // About what a 360 x 640 dp phone leaves the tab.
        show(size = DpSize(360.dp, 470.dp))
        val room = bounds(compose.onNodeWithTag(ROOM))
        englishTiles.forEach {
            val b = bounds(tile(it))
            assertTrue("$it at $b inside $room", b.left >= room.left && b.right <= room.right && b.top >= room.top && b.bottom <= room.bottom)
        }
    }

    @Test
    fun on_its_side_the_six_stand_in_one_row() {
        show(phone = Phone(915, 411))
        val tiles = englishTiles.map { bounds(tile(it)) }
        tiles.drop(1).forEach { assertNear("one row", tiles[0].top, it.top) }
        tiles.zipWithNext().forEach { (a, b) -> assertTrue("left to right: $a then $b", b.left >= a.right) }
        val room = bounds(compose.onNodeWithTag(ROOM))
        tiles.forEach { assertTrue("$it inside $room", it.left >= room.left && it.right <= room.right && it.bottom <= room.bottom && it.top >= room.top) }
    }

    @Test
    fun on_a_small_phone_on_its_side_the_six_fit() {
        show(phone = Phone(640, 360))
        val room = bounds(compose.onNodeWithTag(ROOM))
        englishTiles.forEach {
            val b = bounds(tile(it))
            assertTrue("$it at $b inside $room", b.left >= room.left && b.right <= room.right && b.top >= room.top && b.bottom <= room.bottom)
        }
    }

    /** Six books, all empty but book 2's, which holds five notes, C4 to G4. */
    private val fiveNotesInTwo = List(6) { Book() }.toMutableList().also {
        it[1] = Book(score(listOf(60, 62, 64, 65, 67).map { midi -> note(midi, HoldLength.QUARTER) }, tempo = 120))
    }

    /** The bubble a cover's note name stands in: the box its letters are centred in (`NoteBubble`), measured, not its letters. */
    private fun bubble(name: String): DpSize {
        val letters = compose.onAllNodesWithText(name, useUnmergedTree = true).onFirst().fetchSemanticsNode()
        val box = checkNotNull(letters.layoutInfo.parentInfo) { "$name stands in no bubble" }
        return with(compose.density) { DpSize(box.width.toDp(), box.height.toDp()) }
    }

    /**
     * The final review of stage 2 (I2): upright too a tile's notes stand at their full size, as many as fit (five squeezed
     * onto a third of the drawer's width were 9 to 13 dp across, their letters too small to read).
     */
    private fun assertNotesAtFullSize(size: DpSize, atLeast: Int) {
        show(books = fiveNotesInTwo, size = size)
        val shown = listOf("C4", "D4", "E4", "F4", "G4").filter { compose.onAllNodesWithText(it, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        assertTrue("$size: $shown on book 2", shown.size in atLeast..4)
        assertEquals("$size: the first notes, in order", listOf("C4", "D4", "E4", "F4", "G4").take(shown.size), shown)
        shown.forEach { name ->
            val b = bubble(name)
            assertEquals("$size: $name's bubble across", 22f, b.width.value, 0.5f)
            assertEquals("$size: $name's bubble tall", 22f, b.height.value, 0.5f)
        }
    }

    @Test
    fun upright_a_tiles_notes_stand_at_full_size_on_a_412_dp_phone() = assertNotesAtFullSize(DpSize(412.dp, 653.dp), atLeast = 3)

    @Test
    fun upright_a_tiles_notes_stand_at_full_size_on_a_360_dp_phone() = assertNotesAtFullSize(DpSize(360.dp, 560.dp), atLeast = 2)

    /** A label on a narrow tile shows the first notes that fit at their full size, as the sideways shelf's did. */
    @Test
    fun a_label_shows_the_notes_that_fit() {
        val five = List(6) { Book() }.toMutableList().also {
            it[1] = Book(score((0 until 5).map { i -> note(listOf(60, 62, 64, 65, 67)[i], HoldLength.QUARTER) }, tempo = 120))
        }
        show(books = five, phone = Phone(640, 360))
        val shown = listOf("C4", "D4", "E4", "F4", "G4").count { compose.onAllNodesWithText(it, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        assertTrue("at least one note and fewer than five on a 640 dp phone's tile: $shown", shown in 1..4)
    }

    /**
     * The drawer stays open through a turn, and the phone's Back still closes it first (the final review of stage 2, m1):
     * with writing under it, upright composes the writing screen after the drawer, and writing's Back must not be asked
     * first. One host whose shape turns in place, as `MainFrame` turns (a host for each shape made the content anew and hid it).
     */
    @Test
    fun the_drawer_stays_open_through_a_turn_and_back_still_closes_it_first() {
        val state = mutableStateOf(FluteUiState(books = threeNotesInTwo, drawer = FluteDrawer.SLOTS, view = FluteView.WRITING))
        val side = mutableStateOf(true)
        var dismissals = 0
        var writeDones = 0
        val back = BackKey()
        compose.setContent {
            back.Watch()
            LocaleProvider(Locale.ENGLISH) {
                SidewaysHost(width = if (side.value) 800 else 504, height = if (side.value) 360 else 915, sideways = side.value) {
                    FluteContent(
                        state = state.value,
                        metronome = MetronomeUiState(config = MetronomeConfig(bpm = 120)),
                        actions = FluteActions(
                            onDrawerDismiss = {
                                dismissals++
                                state.value = state.value.copy(drawer = null)
                            },
                            onWriteDone = {
                                writeDones++
                                state.value = state.value.copy(view = FluteView.FIRST)
                            },
                        ),
                    )
                }
            }
        }
        val row = englishTiles.map { bounds(tile(it)) }
        row.drop(1).forEach { assertNear("on its side: one row", row[0].top, it.top) }
        compose.runOnIdle { side.value = false }
        compose.waitForIdle()
        tile("Book 2, 3 notes").assertExists()
        back.press(compose)
        assertEquals("Back closes the drawer", 1, dismissals)
        assertEquals("and leaves writing as it was", 0, writeDones)
        tile("Book 2, 3 notes").assertDoesNotExist()
    }

    @Test
    fun croatian_descriptions() {
        show(locale = Locale.forLanguageTag("hr"))
        listOf("Pjesmica 1, otvorena", "Pjesmica 2, 3 note", "Pjesmica 3, prazna").forEach { tile(it).assertExists() }
    }

    @Test
    fun a_book_with_only_a_piano_is_said_to_be_a_pianos() {
        // Since 2026-12-10 (the user's pick A): not "Book 2, 0 notes", and in Croatian not "Pjesmica 2, 0 nota".
        show(books = pianoInTwo)
        tile("Book 2, piano").assertExists()
        tile("Book 2, 0 notes").assertDoesNotExist()
    }

    @Test
    fun in_croatian_a_book_with_only_a_piano_is_a_klavir() {
        show(books = pianoInTwo, locale = Locale.forLanguageTag("hr"))
        tile("Pjesmica 2, klavir").assertExists()
    }

    /** E minor's D♯5 and E5 as a file brings them: the tile names D♯ as written, never E♭ (since 2026-12-02). */
    @Test
    fun a_tile_names_a_written_note_as_written() {
        val dSharp = score(
            Sounding(WrittenPitch(Letter.D, 1, 5), Duration.QUARTER),
            Sounding(WrittenPitch(Letter.E, 0, 5), Duration.QUARTER),
            key = KeySignature(1),
        )
        show(books = List(6) { if (it == 1) Book(dSharp) else Book() })
        assertTrue(compose.onAllNodesWithText("D♯5", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
        assertTrue(compose.onAllNodesWithText("E♭5", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
    }

    /** The tiles' numbers and bubbles are sized in dp: twice the text leaves the drawer as it was. */
    @Test
    fun the_tiles_keep_their_size_at_twice_the_text() {
        show(size = DpSize(360.dp, 470.dp), fontScale = 2f)
        val room = bounds(compose.onNodeWithTag(ROOM))
        englishTiles.forEach {
            val b = bounds(tile(it))
            assertTrue("$it at $b inside $room", b.left >= room.left && b.right <= room.right && b.top >= room.top && b.bottom <= room.bottom)
        }
    }

    /** The tile a screen reader hears as [description], as it is drawn. */
    private fun tilePixels(description: String): PixelMap = tile(description).captureToImage().toPixelMap()

    /**
     * An empty slot is the one to tap for a new tune, and faded means "cannot be pressed" everywhere else in the app, so its
     * number is drawn whole: the same as when the slot holds notes, in the tile's upper half (a sweet until 2026-12-12).
     */
    @Test
    fun an_empty_tile_shows_its_number_whole() {
        needsDevice()
        val books = mutableStateOf<List<Book>>(List(6) { Book() })
        compose.setContent {
            LocaleProvider(Locale.ENGLISH) {
                UprightHost(DpSize(412.dp, 653.dp)) {
                    SlotDrawer(books = books.value, openBook = 0, onSlot = {}, onDismiss = {})
                }
            }
        }
        val empty = tilePixels("Book 2, empty")
        compose.runOnIdle { books.value = threeNotesInTwo }
        val full = tilePixels("Book 2, 3 notes")
        var differing = 0
        for (y in empty.height * 15 / 100 until empty.height * 50 / 100) {
            for (x in empty.width * 20 / 100 until empty.width * 80 / 100) if (empty[x, y] != full[x, y]) differing++
        }
        assertEquals("an empty slot's number should be drawn as a full one's, not faded", 0, differing)
    }

    /**
     * At night the chosen colour is as light as the text, so the open tile's number takes the ink every bright fill takes
     * ([InkOnFill]) and the others the text's colour (since 2026-12-12, when the numbers took the sweets' place). The night
     * theme inside [LocaleProvider], which brings its own (the pixel test traps).
     */
    @Test
    fun by_night_the_open_tiles_number_is_in_the_ink() {
        needsDevice()
        compose.setContent {
            UprightHost(DpSize(412.dp, 653.dp)) {
                LocaleProvider(Locale.ENGLISH) {
                    FluteAssistantTheme(darkTheme = true) {
                        SlotDrawer(books = threeNotesInTwo, openBook = 0, onSlot = {}, onDismiss = {})
                    }
                }
            }
        }
        val open = tilePixels("Book 1, open now")
        val other = tilePixels("Book 2, 3 notes")
        assertTrue("the open tile's number is in the ink: ${numberShare(open, InkOnFill)}", numberShare(open, InkOnFill) > 0.02f)
        assertTrue("another tile's number is in the text's colour: ${numberShare(other, DarkFluteColors.text)}", numberShare(other, DarkFluteColors.text) > 0.02f)
    }

    /** The share of a tile's number's room (its upper half, clear of the spine and the edge) within a little of [color]. */
    private fun numberShare(tile: PixelMap, color: Color): Float {
        var near = 0
        var all = 0
        for (y in tile.height * 15 / 100 until tile.height * 50 / 100) {
            for (x in tile.width * 20 / 100 until tile.width * 80 / 100) {
                val p = tile[x, y]
                if (abs(p.red - color.red) < 0.1f && abs(p.green - color.green) < 0.1f && abs(p.blue - color.blue) < 0.1f) near++
                all++
            }
        }
        return near.toFloat() / all
    }

    /** The longest unbroken stretch of dark ink along any row of a tile's label, in its lower half, inside its outline. */
    private fun longestInkRun(tile: PixelMap): Int {
        var longest = 0
        for (y in tile.height * 55 / 100 until tile.height * 85 / 100) {
            var run = 0
            for (x in tile.width * 8 / 100 until tile.width * 92 / 100) {
                run = if (tile[x, y].luminance() < 0.3f) run + 1 else 0
                longest = maxOf(longest, run)
            }
        }
        return longest
    }

    /** An empty slot's label is a dashed, pale outline, as every empty place in the app is; a full one's is solid ink. */
    @Test
    fun an_empty_tiles_label_is_dashed() {
        needsDevice()
        show()
        val full = tilePixels("Book 2, 3 notes")
        val empty = tilePixels("Book 3, empty")
        assertTrue("a full tile's label has a solid outline, ${longestInkRun(full)} of ${full.width} px", longestInkRun(full) > full.width / 3)
        assertTrue("an empty tile's label has no solid outline, ${longestInkRun(empty)} of ${empty.width} px", longestInkRun(empty) < empty.width / 10)
    }

    /** A slot with only a piano shows the piano's picture on its label where the bubbles go, in a solid outline. */
    @Test
    fun a_tile_with_only_a_piano_shows_the_piano_on_its_label() {
        needsDevice()
        show(books = pianoInTwo)
        val tile = tilePixels("Book 2, piano")
        assertTrue("a solid outline, ${longestInkRun(tile)} of ${tile.width} px", longestInkRun(tile) > tile.width / 3)
    }

    /** A screen reader hears the drawer's name as it opens (its pane title, never drawn; the user's yes, 2026-12-10). */
    @Test
    fun a_screen_reader_hears_saved_tunes_as_it_opens() {
        show()
        compose.onNode(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "Saved tunes")).assertExists()
    }

    /** "Saved tunes" / "Spremljene pjesmice" since 2026-12-17, the user's words, as the tab itself became "Tunes" / "Pjesmice". */
    @Test
    fun a_screen_reader_hears_spremljene_pjesmice_as_it_opens_in_croatian() {
        show(locale = Locale.forLanguageTag("hr"))
        compose.onNode(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "Spremljene pjesmice")).assertExists()
    }

    private companion object {
        const val ROOM = "room"
    }
}
