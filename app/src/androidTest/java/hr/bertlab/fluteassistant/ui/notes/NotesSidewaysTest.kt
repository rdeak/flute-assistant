// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import android.view.ViewConfiguration
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import hr.bertlab.fluteassistant.domain.notes.Flight
import hr.bertlab.fluteassistant.domain.notes.HoldLine
import hr.bertlab.fluteassistant.domain.notes.HoldPhase
import hr.bertlab.fluteassistant.domain.notes.HoldState
import hr.bertlab.fluteassistant.domain.notes.NotesGame
import hr.bertlab.fluteassistant.domain.notes.NotesRound
import hr.bertlab.fluteassistant.domain.notes.ScaleChoice
import hr.bertlab.fluteassistant.domain.notes.ScaleKey
import hr.bertlab.fluteassistant.domain.notes.ScaleLine
import hr.bertlab.fluteassistant.domain.notes.ScaleProgress
import hr.bertlab.fluteassistant.domain.notes.StaffNotes
import hr.bertlab.fluteassistant.domain.scales.Mode
import hr.bertlab.fluteassistant.domain.scales.Shape
import hr.bertlab.fluteassistant.domain.scales.Span
import hr.bertlab.fluteassistant.ui.common.BackKey
import hr.bertlab.fluteassistant.ui.common.SidewaysGeometry
import hr.bertlab.fluteassistant.ui.common.LocaleProvider
import hr.bertlab.fluteassistant.ui.common.Phone
import hr.bertlab.fluteassistant.ui.common.SAY_ANEW_MS
import hr.bertlab.fluteassistant.ui.common.SidewaysHost
import hr.bertlab.fluteassistant.ui.common.assertAnnounced
import hr.bertlab.fluteassistant.ui.common.assertWhole
import hr.bertlab.fluteassistant.ui.common.needsDevice
import hr.bertlab.fluteassistant.ui.theme.NoteLetterColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The notes game on a phone on its side: the question with the panel, the staff and the column,
 * the note picker and the end of the round. Upright is `NotesScreenTest`'s. The sizes are compared
 * with the room rather than asked of `assertIsDisplayed`, as `SidewaysHost` forces its size through
 * the density and what spills past it is still on the emulator's screen.
 */
@RunWith(AndroidJUnit4::class)
class NotesSidewaysTest {

    @get:Rule
    val compose = createComposeRule()

    private lateinit var state: MutableState<NotesRound>
    private var phone by mutableStateOf(Phone(915, 411))
    private var sideways by mutableStateOf(true)
    private val tapped = mutableListOf<Int>()
    private val toggled = mutableListOf<Int>()
    private var playAgainRequests = 0
    private var soundToggles = 0
    private val games = mutableListOf<NotesGame>()
    private val closed = mutableListOf<String>()
    private val back = BackKey()
    private var notNows = 0

    /** Set by a test that wants the ⬅️ to do what the view model does: the grid replaces the game. */
    private var closeGoesToGrid = false
    private var hearAgainRequests = 0
    private var phraseShownRequests = 0

    /** The density `SidewaysHost` forces on the content now: what a dp comes to in pixels, and so how a dp length is rounded. */
    private var density = 1f

    private fun show(
        initial: NotesRound,
        at: Phone = Phone(915, 411),
        locale: Locale = Locale.ENGLISH,
        fontScale: Float = 1f,
    ) {
        phone = at
        state = mutableStateOf(initial)
        compose.setContent {
            LocaleProvider(locale) {
                back.Watch()
                SidewaysHost(width = phone.width, height = phone.height, fontScale = fontScale, sideways = sideways) {
                    val forced = LocalDensity.current.density
                    SideEffect { density = forced }
                    NotesContent(
                        state = state.value,
                        actions = NotesActions(
                            onNoteTapped = { tapped += it },
                            onPlayAgain = { playAgainRequests++ },
                            onTogglePracticeNote = { toggled += it },
                            onToggleSound = { soundToggles++ },
                            onOpenGame = { games += it },
                            onCloseGame = {
                                closed += it
                                if (closeGoesToGrid) state.value = grid()
                            },
                            onHearAgain = { hearAgainRequests++ },
                            onPhraseShown = { phraseShownRequests++ },
                        ),
                    )
                }
            }
        }
    }

    /** A round in progress asking [midi], with the default notes chosen. */
    private fun asking(midi: Int = 60) = NotesRound(practiceNotes = StaffNotes.DEFAULT_PRACTICE, currentMidi = midi, gameOpen = true)

    /** A finished round with [score] notes found first time. */
    private fun over(score: Int, bestStreak: Int = 5) = asking(60).copy(
        roundOver = true,
        results = List(score) { true } + List(NotesRound.ROUND_LENGTH - score) { false },
        bestStreak = bestStreak,
        roundMillis = 83_000L,
    )

    private fun on(each: Phone) {
        compose.runOnIdle { phone = each }
        compose.waitForIdle()
    }

    /** A Hear round whose phrase is C4 then D4, with the first on the staff and the second asked. */
    private fun hearing() = asking(62).copy(game = NotesGame.HEAR, phrase = listOf(60, 62), placed = 1)

    private val staffDescription = "Staff, press where the note goes and let go"
    private val hearStaffDescription = "Staff, press where the next note goes and let go"

    private fun staff() = compose.onNodeWithContentDescription(staffDescription)
    private fun hearStaff() = compose.onNodeWithContentDescription(hearStaffDescription)
    private fun places() = compose.onNodeWithContentDescription("Round progress, 0 of 10 notes")
    private fun pick() = compose.onNodeWithContentDescription("Choose notes")
    private fun word(text: String) = compose.onNodeWithText(text)

    /** The round ⬅️ at the head of the column: "Back to the games", and "Back to the game" on the picker, where it closes the picker. */
    private val backToGames = "Back to the games"
    private val backToGame = "Back to the game"
    private fun backKey(description: String = backToGames) = compose.onNodeWithContentDescription(description)

    /** The tiles' words in the order of [NotesGame.entries], which the pills said before the grid (and the scales game's, 2026-12-03). */
    private val tileWords = listOf("🔎 Find", "👂 Hear", "🎈 Hold", "🪜 Scales")

    /** The same words in Croatian. */
    private val tileWordsHr = listOf("🔎 Nađi", "👂 Slušaj", "🎈 Drži", "🪜 Ljestvice")

    /** The tab as a visit opens it: the grid of games, no game open. */
    private fun grid() = NotesRound(practiceNotes = StaffNotes.DEFAULT_PRACTICE, currentMidi = 60)
    private fun yourNotes() = compose.onNode(hasContentDescription("Your notes", substring = true))

    /** The dots under Pick's word, which Pick's own node swallows from the merged tree. */
    private fun dotsOfPick() = compose.onNodeWithTag("pick_dots", useUnmergedTree = true)

    private fun bounds(node: SemanticsNodeInteraction) = node.getUnclippedBoundsInRoot()

    private fun width(node: SemanticsNodeInteraction) = bounds(node).let { it.right - it.left }

    private fun height(node: SemanticsNodeInteraction) = bounds(node).let { it.bottom - it.top }

    private fun assertNear(what: String, expected: Dp, actual: Dp, tolerance: Float = TOLERANCE) =
        assertTrue("$what: expected about $expected, got $actual", abs((expected - actual).value) <= tolerance)

    /** [node] and the [shadow] under it are within the window, which is the phone less the rail. */
    private fun assertInside(phone: Phone, what: String, node: SemanticsNodeInteraction, shadow: Dp = 0.dp) {
        val b = bounds(node)
        val right = phone.contentWidth.dp + SLACK
        val bottom = phone.height.dp + SLACK
        assertTrue("$phone: $what starts at ${b.left} x ${b.top}", b.left >= -SLACK && b.top >= -SLACK)
        assertTrue("$phone: $what ends at ${b.right} x ${b.bottom + shadow}, the room is $right x $bottom", b.right <= right && b.bottom + shadow <= bottom)
    }

    /** What a card may use: it ends where the column begins, less the margin between them. */
    private fun assertInTheCard(phone: Phone, what: String, node: SemanticsNodeInteraction) {
        val cardRight = (8f + phone.cardWidth).dp + SLACK
        assertTrue("$phone: $what ends at ${bounds(node).right}, the card at $cardRight", bounds(node).right <= cardRight)
    }

    private fun layoutOf(text: String): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(text, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        return layouts.single()
    }

    /** Whole, and broken only between words: a word too wide for the line would be split inside it. */
    private fun assertWholeWords(phone: Phone, text: String) {
        val layout = layoutOf(text)
        assertFalse(
            "$phone: \"$text\" is cut short: ${layout.size} of ${layout.layoutInput.constraints}, ${layout.lineCount} lines, ${layout.layoutInput.style.fontSize}",
            layout.hasVisualOverflow,
        )
        (0 until layout.lineCount - 1).forEach { line ->
            val end = layout.getLineEnd(line)
            assertTrue("$phone: \"$text\" is split inside a word at $end", text[end - 1].isWhitespace())
        }
    }

    /**
     * All of [text] on its first line. A title with `maxLines = 1` counts one line however it breaks,
     * so the line's end is what shows a word pushed off it. [assertWholeWords] cannot say for a title
     * only as wide as its words, as `hasVisualOverflow` counts a box narrower than the room offered as cut.
     */
    private fun assertOneWholeLine(phone: Phone, text: String) =
        assertEquals("$phone: \"$text\" is broken", text.length, layoutOf(text).getLineEnd(0))

    private fun openPicker() {
        pick().performClick()
        compose.waitForIdle()
    }

    @Test
    fun the_question_shows_find_the_note_and_pick() {
        show(asking(65)) // F4
        backKey().assertIsDisplayed()
        word("F4").assertIsDisplayed()
        word("Pick").assertIsDisplayed()
        pick().assertIsDisplayed()
        staff().assertIsDisplayed()
        // The note stands left of the staff, where a right hand will not cover it, and is the big round
        // bubble of the mockup, 108 dp across; the round ⬅️ heads the column, right of the staff, where the game pills stood.
        assertTrue("the panel is left of the staff", bounds(word("F4")).right <= bounds(staff()).left)
        assertTrue("the back key is right of the staff", bounds(backKey()).left >= bounds(staff()).right)
        tileWords.forEach { word(it).assertDoesNotExist() }
        // The note's own word is 56 sp (a line 76 dp tall) where upright's is 36 sp (49).
        assertTrue("the note's word is ${height(word("F4"))} tall", height(word("F4")) > 70.dp)
        val note = bounds(word("F4"))
        assertNear("the note stands in the middle of the 124 dp panel", 8.dp + 62.dp, (note.left + note.right) / 2, tolerance = 3f)
    }

    /** Where the ⬅️ stood on the first screen looked at, per phone: it is the same on every other screen. */
    private val keyAt = mutableMapOf<String, DpRect>()

    /**
     * The round ⬅️ heads the right column on every screen, 48 dp round in the column's middle at its top (the page's 8 and
     * the column's 6), and stands in the same place on all of them; no game pills or tiles stand there.
     */
    private fun assertTheKeyHeads(screen: String, each: Phone, description: String = backToGames) {
        val key = bounds(backKey(description).assertIsDisplayed())
        val columnLeft = each.contentWidth - 8f - each.column
        assertNear("$each, $screen: the key's width", 48.dp, key.right - key.left)
        assertNear("$each, $screen: the key's height", 48.dp, key.bottom - key.top)
        assertNear("$each, $screen: the key's top", 14.dp, key.top)
        assertNear("$each, $screen: the key is in the column's middle", (columnLeft + each.column / 2).dp, (key.left + key.right) / 2)
        tileWords.forEach { word(it).assertDoesNotExist() }
        compose.onNodeWithContentDescription("Game").assertDoesNotExist()
        assertEquals("$each, $screen: the key moved from the first screen's", keyAt.getOrPut(each.toString()) { key }, key)
    }

    @Test
    fun the_back_key_heads_the_column_on_every_screen() {
        show(asking(60))
        val phones = listOf(Phone(915, 411), Phone(800, 360), Phone(640, 360))
        phones.forEach { each ->
            on(each)
            assertTheKeyHeads("Find", each)
        }
        compose.runOnIdle { state.value = hearing() }
        phones.forEach { each ->
            on(each)
            assertTheKeyHeads("Hear", each)
        }
        compose.runOnIdle { state.value = asking(60) }
        openPicker()
        phones.forEach { each ->
            on(each)
            assertTheKeyHeads("the picker", each, description = backToGame)
        }
        word("OK").performClick()
        compose.runOnIdle { state.value = over(8) }
        phones.forEach { each ->
            on(each)
            assertTheKeyHeads("the summary", each)
        }
    }

    @Test
    fun hold_has_the_back_key_at_the_head_of_its_column_too() {
        showHold()
        threePhones.forEach { each ->
            on(each)
            assertTheKeyHeads("Hold", each)
        }
    }

    /** The ⬅️ sends the game back to the grid, and the picker's closes the picker only, as OK does. */
    @Test
    fun the_back_key_goes_back_to_the_grid_and_on_the_picker_closes_the_picker() {
        show(asking(60))
        backKey().performClick()
        assertEquals(listOf("back_key"), closed)
        openPicker()
        backKey().assertDoesNotExist() // the picker's key has its own name
        backKey(backToGame).performClick()
        compose.waitForIdle()
        word("Which notes?").assertDoesNotExist()
        staff().assertIsDisplayed()
        assertEquals("the picker's key does not close the game", listOf("back_key"), closed)
    }

    /** The ⬅️ goes back to the grid from Hear and from the summary too, and Hold's from its question: `back_key`, the game kept. */
    @Test
    fun the_back_key_goes_back_to_the_grid_from_hear_the_summary_and_hold() {
        show(hearing())
        backKey().performClick()
        assertEquals("Hear", listOf("back_key"), closed)
        compose.runOnIdle { state.value = over(8) }
        compose.waitForIdle()
        backKey().performClick()
        assertEquals("the summary", listOf("back_key", "back_key"), closed)
    }

    @Test
    fun holds_back_key_goes_back_to_the_grid() {
        showHold()
        backKey().performClick()
        assertEquals("Hold's question", listOf("back_key"), closed)
        val over = balloon().copy(phase = HoldPhase.FLOWN, roundOver = true, line = HoldLine.DONE, flights = listOf(60, 62, 64, 65, 67).map { Flight(it, 3, true) })
        compose.runOnIdle { hold.value = hold.value.copy(round = over) }
        compose.waitForIdle()
        backKey().performClick()
        assertEquals("Hold's summary", listOf("back_key", "back_key"), closed)
        assertTrue("it went to the grid and did not touch the picker", games.isEmpty())
    }

    /** The phone's Back, on its side as upright: the picker first, then the game; on the grid it is the phone's. */
    @Test
    fun the_phones_back_works_on_its_side_as_upright() {
        show(asking(60))
        assertTrue("in a game Back is the game's", back.taken(compose))
        back.press(compose)
        assertEquals(listOf("back_button"), closed)
        openPicker()
        back.press(compose)
        word("Which notes?").assertDoesNotExist()
        assertEquals("the picker is what Back closes first", listOf("back_button"), closed)
        staff().assertIsDisplayed()
        back.press(compose)
        assertEquals(listOf("back_button", "back_button"), closed)
        compose.runOnIdle { state.value = grid() }
        compose.waitForIdle()
        assertFalse("on the grid Back is the phone's", back.taken(compose))
    }

    /** Hold's microphone card takes the whole tab: no ⬅️, and Back there is its Not now, not the game's. */
    @Test
    fun the_microphone_card_has_no_back_key_on_its_side() {
        showHold(permissionGranted = false)
        threePhones.forEach { each ->
            on(each)
            backKey().assertDoesNotExist()
            backKey(backToGame).assertDoesNotExist()
        }
        assertTrue("the card takes Back", back.taken(compose))
        back.press(compose)
        assertEquals(1, notNows)
        assertTrue("the game's own Back stayed off", closed.isEmpty())
    }

    /**
     * At 360 tall the column holds the ⬅️, the ten places and Pick at their full sizes, on every phone: the places are 28 dp and
     * 7 apart (they were until Hold's third pill, 2026-11-28, which shrank them to 23 and 4 under 400 dp tall). As the drawing has it the
     * places stand 14 dp under the key, and Pick low. A column short of room squeezes its last child rather than spill past the
     * window, so the sizes say whether it held.
     */
    @Test
    fun the_column_holds_the_back_key_the_places_and_pick_on_every_phone() {
        show(asking(60), at = Phone(640, 360))
        listOf(Phone(640, 360), Phone(800, 360), Phone(915, 411)).forEach { each ->
            on(each)
            assertInside(each, "the back key", backKey().assertIsDisplayed(), shadow = 4.dp)
            assertInside(each, "the places", places().assertIsDisplayed())
            assertInside(each, "Pick", pick().assertIsDisplayed(), shadow = 5.dp)
            assertNear("$each: the key's height", 48.dp, height(backKey()))
            assertNear("$each: the places' height", (5 * 28 + 4 * 7).dp, height(places()))
            assertNear("$each: the places' width", (2 * 28 + 12).dp, width(places()))
            assertNear("$each: Pick's height", 84.dp, height(pick()))
            assertNear("$each: the places stand 14 dp under the key", 14.dp, bounds(places()).top - bounds(backKey()).bottom)
            assertTrue("$each: the places run into Pick", bounds(places()).bottom <= bounds(pick()).top)
            assertNear("$each: Pick's bottom", each.height.dp - 16.dp, bounds(pick()).bottom)
        }
    }

    /** Hear asks with the speaker bubble in the panel, where Find shows the note: the answer is not on screen. */
    @Test
    fun hear_puts_the_speaker_in_the_panel() {
        show(hearing())
        listOf(Phone(915, 411), Phone(640, 360)).forEach { each ->
            on(each)
            val speaker = compose.onNodeWithContentDescription("Hear it again").assertIsDisplayed()
            val b = bounds(speaker)
            assertTrue("$each: the speaker starts at ${b.left}, the panel at 8", b.left >= 8.dp - SLACK)
            assertTrue("$each: the speaker ends at ${b.right}, the panel at 132", b.right <= 132.dp + SLACK)
            assertTrue("$each: the speaker is left of the staff", b.right <= bounds(hearStaff()).left)
            assertNear("$each: the speaker's width", 108.dp, width(speaker))
            assertInside(each, "the speaker", speaker, shadow = 6.dp)
            word("D4").assertDoesNotExist() // the note asked
            word("C4").assertDoesNotExist() // nor the one on the staff
        }
        compose.onNodeWithContentDescription("Hear it again").performClick()
        assertEquals(1, hearAgainRequests)
        // A finger on the staff is answering, not asking to hear.
        hearStaff().performTouchInput { down(center) }
        compose.onNodeWithContentDescription("Hear it again").assertIsNotEnabled()
        hearStaff().performTouchInput { up() }
        compose.onNodeWithContentDescription("Hear it again").assertIsEnabled()
    }

    /**
     * Hear's prompt in the panel, in each language on the phones that have the least room: its words whole (broken
     * only between words), inside the panel's 8 to 132 dp and left of the staff, at [fontScale] times the text.
     */
    private fun assertTheHearPromptIsWhole(locale: Locale, prompt: String, staffName: String, fontScale: Float = 1f) {
        show(hearing(), locale = locale, fontScale = fontScale)
        listOf(Phone(915, 411), Phone(640, 360)).forEach { each ->
            on(each)
            val node = word(prompt).assertIsDisplayed()
            assertWholeWords(each, prompt)
            assertInside(each, "\"$prompt\"", node)
            val b = bounds(node)
            assertTrue("$each: \"$prompt\" starts at ${b.left}, the panel at 8", b.left >= 8.dp - SLACK)
            assertTrue("$each: \"$prompt\" ends at ${b.right}, the panel at 132", b.right <= 132.dp + SLACK)
            val staffLeft = bounds(compose.onNodeWithContentDescription(staffName)).left
            assertTrue("$each: \"$prompt\" ends at ${b.right}, the staff starts at $staffLeft", b.right <= staffLeft)
        }
    }

    @Test
    fun the_hear_prompt_is_whole_in_the_panel() = assertTheHearPromptIsWhole(Locale.ENGLISH, "❓ Find the next note", hearStaffDescription)

    @Test
    fun the_hear_prompt_is_whole_in_the_panel_in_croatian() =
        assertTheHearPromptIsWhole(Locale("hr"), "❓ Nađi sljedeću notu", "Crtovlje, pritisni gdje ide sljedeća nota i pusti")

    @Test
    fun the_hear_prompt_is_whole_in_the_panel_at_twice_the_text() =
        assertTheHearPromptIsWhole(Locale.ENGLISH, "❓ Find the next note", hearStaffDescription, fontScale = 2f)

    @Test
    fun the_hear_prompt_is_whole_in_the_panel_in_croatian_at_twice_the_text() =
        assertTheHearPromptIsWhole(Locale("hr"), "❓ Nađi sljedeću notu", "Crtovlje, pritisni gdje ide sljedeća nota i pusti", fontScale = 2f)

    @Test
    fun the_hear_prompt_is_whole_in_the_panel_at_large_text() =
        assertTheHearPromptIsWhole(Locale.ENGLISH, "❓ Find the next note", hearStaffDescription, fontScale = 1.5f)

    @Test
    fun the_hear_prompt_is_whole_in_the_panel_in_croatian_at_large_text() =
        assertTheHearPromptIsWhole(Locale("hr"), "❓ Nađi sljedeću notu", "Crtovlje, pritisni gdje ide sljedeća nota i pusti", fontScale = 1.5f)

    /**
     * The sideways staff is upright's `NoteStaff` with the phrase: E F G with two placed and the phrase
     * sounding. It reads Hear's description, E sits in the first of the three columns in its letter's colour
     * (the centre of a head is its fill, whatever line runs through it), and a slide answers nothing until
     * the phrase stops.
     */
    @Test
    fun hear_draws_the_phrase_and_locks_sideways_too() {
        needsDevice()
        show(asking(67).copy(game = NotesGame.HEAR, phrase = listOf(64, 65, 67), placed = 2, phrasePlaying = true), at = Phone(915, 411))
        val staff = hearStaff().assertIsDisplayed()
        staff().assertDoesNotExist()
        word("👂 Listen").assertIsDisplayed()
        val image = staff.captureToImage().toPixelMap()
        val visible = StaffNotes.visiblePositions(StaffNotes.DEFAULT_PRACTICE)
        val pitch = image.height / (visible.count() + 2f)
        val y = (visible.last - StaffNotes.positionOf(64) + 1.5f) * pitch
        val x = image.width * phraseColumns(3).first()
        assertEquals("E, the given note, at the first column", NoteLetterColors[2].toArgb(), image[x.toInt(), y.toInt()].toArgb())
        fun slide() = staff.performTouchInput {
            down(Offset(width * 0.3f, height * 0.5f))
            moveBy(Offset(0f, 40f))
            up()
        }
        slide()
        assertTrue("the phrase is sounding, so nothing is answered: $tapped", tapped.isEmpty())
        compose.runOnIdle { state.value = state.value.copy(phrasePlaying = false) }
        slide()
        assertEquals(1, tapped.size)
    }

    /**
     * Ten notes asked are two rows of five keys under the headline, each as large as the column's width holds
     * (51 x 58 dp at 640 wide, 62 x 70 at 915). The card is 312 dp inside at 360 tall; the headline takes the
     * height the keys leave. A squeezed column cuts the second row, so its height says whether it held; the
     * 10 dp over the first row is a learned key's star.
     */
    @Test
    fun the_summary_keys_stay_in_the_card_with_ten_asked_at_360_tall() {
        val ten = StaffNotes.ALL.take(10).toSet()
        show(over(8).copy(askedThisRound = ten), at = Phone(640, 360))
        listOf(8 to "🌟 Great job!", 2 to "💪 Keep practising!").forEach { (score, headline) ->
            compose.runOnIdle { state.value = over(score).copy(askedThisRound = ten) }
            listOf(Phone(640, 360), Phone(800, 360), Phone(915, 411)).forEach { each ->
                on(each)
                val keys = yourNotes().assertIsDisplayed()
                assertInTheCard(each, "the keys", keys)
                assertInTheCardsHeight(each, "the keys", keys)
                // Two whole rows: two keys with their shadows and the 8 dp between (130 dp with the smallest keys,
                // 156 with the largest); the 10 dp kept over them for a star is outside the block.
                assertTrue("$each, \"$headline\": the keys are ${height(keys)} tall", height(keys) >= 128.dp && height(keys) <= 157.dp)
                val title = word(headline).assertIsDisplayed()
                assertTrue("$each, \"$headline\": the keys start under the headline", bounds(keys).top >= bounds(title).bottom - SLACK)
                assertWholeWords(each, headline)
                assertInTheCard(each, "\"$headline\"", title)
                assertInTheCardsHeight(each, "\"$headline\"", title)
                compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollBy)).assertCountEquals(0)
            }
        }
    }

    @Test
    fun the_ten_places_show_beside_the_staff() {
        show(asking(60))
        places().assertIsDisplayed()
        // Two columns of five, in the right column over Pick: taller than wide, not one row of ten.
        assertNear("the places' width", 68.dp, width(places()))
        assertNear("the places' height", 168.dp, height(places()))
        assertTrue("the places are right of the staff", bounds(places()).left >= bounds(staff()).right)
        assertTrue("Pick is under the places", bounds(pick()).top >= bounds(places()).bottom)
        assertTrue("Pick is right of the staff", bounds(pick()).left >= bounds(staff()).right)
    }

    @Test
    fun the_places_fill_as_the_round_goes() {
        show(asking(60).copy(results = listOf(true, false, true)))
        compose.onNodeWithContentDescription("Round progress, 3 of 10 notes").assertIsDisplayed()
        assertNear("the places' height", 168.dp, height(compose.onNodeWithContentDescription("Round progress, 3 of 10 notes")))
    }

    @Test
    fun a_slide_on_the_staff_answers() {
        show(asking(60))
        staff().performTouchInput {
            down(Offset(width * 0.3f, height * 0.5f))
            moveBy(Offset(0f, 40f))
            up()
        }
        assertEquals(1, tapped.size)
    }

    /** Sideways celebrates as upright: the fifth flame sets off the burst over the staff, and the slide still goes through it. */
    @Test
    fun five_flames_set_off_the_burst_over_the_staff_and_the_slide_goes_through() {
        show(asking(60).copy(streak = 5))
        val burst = compose.onNodeWithTag("streak_burst", useUnmergedTree = true).assertExists()
        assertEquals("the burst covers the staff", bounds(staff()), bounds(burst))
        staff().performTouchInput {
            down(Offset(width * 0.3f, height * 0.5f))
            moveBy(Offset(0f, 40f))
            up()
        }
        assertEquals(1, tapped.size)
        compose.runOnIdle { state.value = state.value.copy(streak = 4) }
        compose.onNodeWithTag("streak_burst", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun the_game_does_not_scroll_at_360_tall() {
        show(asking(60))
        val scrolls = SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollBy)
        listOf(Phone(640, 360), Phone(800, 360)).forEach { each ->
            on(each)
            compose.onAllNodes(scrolls).assertCountEquals(0)
        }
        openPicker()
        listOf(Phone(640, 360), Phone(800, 360)).forEach { each ->
            on(each)
            compose.onAllNodes(scrolls).assertCountEquals(0)
        }
        word("OK").performClick()
        compose.runOnIdle { state.value = over(8) }
        listOf(Phone(640, 360), Phone(800, 360)).forEach { each ->
            on(each)
            compose.onAllNodes(scrolls).assertCountEquals(0)
        }
    }

    /** The spec's table: a place is the staff's height over the visible places plus two. */
    @Test
    fun the_places_are_the_size_the_spec_gives() {
        show(asking(60))
        val ordinary = StaffNotes.visiblePositions(StaffNotes.DEFAULT_PRACTICE).count() + 2
        val all = StaffNotes.visiblePositions(StaffNotes.ALL.toSet()).count() + 2
        listOf(Phone(915, 411) to 26.8f, Phone(800, 360) to 23.1f).forEach { (each, expected) ->
            on(each)
            // The staff takes the card's full height: the window less the margins and the card's 10 dp.
            assertNear("$each: the staff's height", (each.height - 36).dp, height(staff()))
            assertNear("$each: a place", expected.dp, height(compose.onNodeWithContentDescription("Staff position 2")), tolerance = 1.5f)
            assertEquals((each.height - 36f) / ordinary, expected, 0.2f)
        }
        compose.runOnIdle { state.value = state.value.copy(practiceNotes = StaffNotes.ALL.toSet()) }
        listOf(Phone(915, 411) to 22.1f, Phone(800, 360) to 19.1f).forEach { (each, expected) ->
            on(each)
            assertNear("$each: a place with all fifteen", expected.dp, height(compose.onNodeWithContentDescription("Staff position 2")), tolerance = 1.5f)
            assertEquals((each.height - 36f) / all, expected, 0.2f)
        }
    }

    @Test
    fun the_staff_stays_clear_of_the_swipe_back_zones() {
        show(asking(60))
        listOf(Phone(915, 411), Phone(800, 360), Phone(640, 360)).forEach { each ->
            on(each)
            // The window's right edge is the screen's; the rail is on the left, so only the right matters.
            assertTrue("$each: the staff ends at ${bounds(staff()).right}", bounds(staff()).right <= each.contentWidth.dp - 30.dp)
            assertTrue("$each: the staff starts at ${bounds(staff()).left}", bounds(staff()).left >= 8.dp)
        }
    }

    @Test
    fun the_picker_hides_the_places_and_ok_closes_it() {
        show(asking(60))
        openPicker()
        word("Which notes?").assertIsDisplayed()
        places().assertDoesNotExist()
        pick().assertDoesNotExist() // one way out: the OK button
        staff().assertDoesNotExist()
        word("Sound").assertIsDisplayed()
        word("OK").assertIsDisplayed()
        word("C4").assertIsOn()
        word("C6").assertIsOff()
        word("C6").performClick()
        assertEquals(listOf(84), toggled)
        word("OK").performClick()
        compose.waitForIdle()
        staff().assertIsDisplayed()
        places().assertIsDisplayed()
        pick().assertIsDisplayed()
    }

    @Test
    fun the_picker_has_bigger_keys_and_the_sound_and_ok_in_the_column() {
        show(asking(60))
        openPicker()
        val c4 = bounds(word("C4"))
        val b4 = bounds(word("B4"))
        val c5 = bounds(word("C5"))
        val c6 = bounds(word("C6"))
        assertNear("a key's width", 78.dp, c4.right - c4.left)
        assertNear("a key's height", 62.dp, c4.bottom - c4.top)
        assertNear("the gap between keys", 10.dp, bounds(word("D4")).left - c4.right)
        assertTrue("C6 is over C5, C5 over C4", c6.bottom <= c5.top && c5.bottom <= c4.top)
        assertEquals("the rows line up on the left", c4.left, c5.left)
        assertTrue("the keys are in the card", b4.right <= (8f + Phone(915, 411).cardWidth).dp)
        // The ⬅️ at the top of the right column, Sound under it and OK low, Sound and OK as wide as the column.
        val sound = bounds(word("Sound"))
        val ok = bounds(word("OK"))
        assertNear("Sound's width", 116.dp, sound.right - sound.left)
        assertNear("OK's width", 116.dp, ok.right - ok.left)
        assertTrue("Sound is right of the keys", sound.left >= b4.right)
        assertTrue("OK is under Sound", ok.top >= sound.bottom)
        assertNear("the back key is at the top of the column", 14.dp, bounds(backKey(backToGame)).top)
        assertTrue("Sound is under the back key", sound.top >= bounds(backKey(backToGame)).bottom)
        assertNear("OK's bottom", 411.dp - 16.dp, ok.bottom)
        word("Sound").performClick()
        assertEquals(1, soundToggles)
        compose.runOnIdle { state.value = state.value.copy(soundOn = false) }
        word("Sound").assertIsOff()
    }

    @Test
    fun the_keys_shrink_to_fit_the_narrowest_phone() {
        show(asking(60))
        openPicker()
        listOf(Phone(915, 411), Phone(800, 360), Phone(640, 360)).forEach { each ->
            on(each)
            // The card's inside is its width less the 16 dp of padding either side, and the forced size rounds the density.
            val inner = each.cardWidth - 32f
            val key = bounds(word("C4"))
            val keyWidth = key.right - key.left
            assertTrue("$each: a key is $keyWidth wide, the room is $inner for seven", 7 * keyWidth.value + 6 * 10 <= inner + 4)
            assertTrue("$each: a key is only $keyWidth wide", keyWidth >= 44.dp)
            assertNear("$each: a key's height", 62.dp, key.bottom - key.top)
            assertInTheCard(each, "the last key", word("B4"))
            assertInTheCard(each, "the first key", word("C6"))
        }
    }

    @Test
    fun the_picker_stays_open_when_the_phone_turns() {
        show(asking(60))
        openPicker()
        word("Which notes?").assertIsDisplayed()
        compose.runOnIdle { sideways = false }
        compose.waitForIdle()
        // Upright draws the same picker with the title over it and OK under the keys (below the fold of a 411 tall window).
        word("Which notes?").assertIsDisplayed()
        word("OK").assertExists()
        staff().assertDoesNotExist()
        compose.runOnIdle { sideways = true }
        compose.waitForIdle()
        word("Which notes?").assertIsDisplayed()
        assertNear("a key's width", 78.dp, width(word("C4")))
        staff().assertDoesNotExist()
    }

    /**
     * The phrase is asked for as it comes on screen, sideways as upright, and a turn shows the same phrase:
     * the ask sits above the sideways branch, so a turn does not ask again (the ViewModel would ignore it,
     * but a turn is not a phrase coming on screen).
     */
    @Test
    fun a_turn_does_not_ask_for_the_phrase_again() {
        show(hearing())
        compose.waitForIdle()
        assertEquals("shown sideways", 1, phraseShownRequests)
        compose.runOnIdle { sideways = false }
        compose.waitForIdle()
        compose.runOnIdle { sideways = true }
        compose.waitForIdle()
        assertEquals("turned upright and back", 1, phraseShownRequests)
    }

    @Test
    fun the_question_stays_when_the_phone_turns() {
        show(asking(62))
        compose.runOnIdle { sideways = false }
        compose.waitForIdle()
        word("D4").assertIsDisplayed()
        compose.runOnIdle { sideways = true }
        compose.waitForIdle()
        word("D4").assertIsDisplayed()
        staff().assertIsDisplayed()
    }

    @Test
    fun the_summary_shows_again_and_pick_and_no_digits() {
        show(over(8))
        word("🌟 Great job!").assertIsDisplayed()
        // The trophy says the score to a screen reader; the tiles and the card's stars are gone (2026-11-10).
        compose.onNodeWithContentDescription("Right first time: 8 of 10").assertIsDisplayed()
        compose.onNodeWithContentDescription("Streak of 5").assertDoesNotExist()
        compose.onNodeWithContentDescription("Aim: 2 of 3 stars").assertDoesNotExist()
        compose.onNodeWithContentDescription("Speed: Turtle").assertDoesNotExist()
        pick().assertIsDisplayed()
        word("Pick").assertIsDisplayed()
        word("Again").assertIsDisplayed()
        places().assertDoesNotExist()
        staff().assertDoesNotExist()
        word("C4").assertDoesNotExist() // the question's bubble is gone
        // Pick over Again in the right column, as wide as it, Pick 84 tall and Again low.
        assertTrue("Pick is over Again", bounds(pick()).bottom <= bounds(word("Again")).top)
        assertNear("Pick's height", 84.dp, height(pick()))
        assertNear("Pick's width", 116.dp, width(pick()))
        assertNear("Again's width", 116.dp, width(word("Again")))
        assertNear("Again's bottom", 411.dp - 16.dp, bounds(word("Again")).bottom)
        assertTrue("the trophy's card is left of the column", bounds(word("🌟 Great job!")).right <= bounds(pick()).left)
        // Not one digit in any text, as upright; the descriptions keep "8 of 10" for a screen reader.
        val texts = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .flatMap { it.config[SemanticsProperties.Text] }
            .map { it.text }
        assertTrue("some text is there", texts.isNotEmpty())
        texts.forEach { text -> assertTrue("\"$text\" has a digit", text.none { it.isDigit() }) }
        word("Again").performClick()
        assertEquals(1, playAgainRequests)
        pick().performClick()
        compose.waitForIdle()
        word("Which notes?").assertIsDisplayed()
    }

    /** The trophy stands left of the headline, and the keys of the notes asked under the headline, in the card. */
    @Test
    fun the_summary_has_the_trophy_beside_the_headline_over_the_keys() {
        show(over(8).copy(askedThisRound = StaffNotes.DEFAULT_PRACTICE))
        val trophy = bounds(compose.onNodeWithContentDescription("Right first time: 8 of 10"))
        val headline = bounds(word("🌟 Great job!"))
        val keys = bounds(yourNotes().assertIsDisplayed())
        assertTrue("the trophy $trophy is left of the headline $headline", trophy.right <= headline.left + SLACK)
        assertTrue("the keys $keys are under the headline $headline", keys.top >= headline.bottom - SLACK)
        assertTrue("the keys $keys are right of the trophy $trophy", keys.left >= trophy.right - SLACK)
    }

    /**
     * Five keys are as large as the column beside the trophy holds: on the narrowest phone they fill it (51 dp
     * each), and they never run out of it.
     */
    @Test
    fun five_keys_fill_the_room_the_trophy_leaves_on_the_narrowest_phone() {
        show(over(8).copy(askedThisRound = StaffNotes.DEFAULT_PRACTICE))
        on(Phone(640, 360))
        val keys = bounds(yourNotes())
        val room = width(word("🌟 Great job!"))
        val row = keys.right - keys.left
        assertTrue("the keys are $row wide in a column of $room", row <= room + SLACK)
        assertTrue("the keys are $row wide in a column of $room, smaller than it holds", row >= room * 0.93f)
    }

    @Test
    fun fits_every_phone() {
        show(asking(60).copy(streak = 3, results = listOf(true, true, true)))
        listOf(Phone(915, 411), Phone(800, 360), Phone(640, 360)).forEach { each ->
            on(each)
            val question = "$each, the question"
            assertInside(each, "$question: the back key", backKey().assertIsDisplayed(), shadow = 4.dp)
            assertInside(each, "$question: the note", word("C4").assertIsDisplayed(), shadow = 6.dp)
            assertInside(each, "$question: the streak", compose.onNodeWithContentDescription("Streak of 3").assertIsDisplayed())
            assertInside(each, "$question: the staff", staff().assertIsDisplayed())
            assertInside(each, "$question: the places", compose.onNodeWithContentDescription("Round progress, 3 of 10 notes").assertIsDisplayed())
            assertInside(each, "$question: Pick", pick().assertIsDisplayed(), shadow = 5.dp)
            assertInTheCard(each, "the staff", staff())
            // Pick is low on the right, as wide as the column.
            assertNear("$each: Pick's width", each.column.dp, width(pick()))
            assertNear("$each: Pick's bottom", each.height.dp - 16.dp, bounds(pick()).bottom)
            assertNear("$each: Pick's right edge", each.contentWidth.dp - 8.dp, bounds(pick()).right)
        }
        openPicker()
        listOf(Phone(915, 411), Phone(800, 360), Phone(640, 360)).forEach { each ->
            on(each)
            val picker = "$each, the picker"
            assertInside(each, "$picker: the title", word("Which notes?").assertIsDisplayed())
            listOf("C6", "C5", "B5", "C4", "B4").forEach { assertInside(each, "$picker: $it", word(it).assertIsDisplayed(), shadow = 4.dp) }
            assertInside(each, "$picker: Sound", word("Sound").assertIsDisplayed())
            assertInside(each, "$picker: OK", word("OK").assertIsDisplayed(), shadow = 8.dp)
            assertNear("$each: OK's bottom", each.height.dp - 16.dp, bounds(word("OK")).bottom)
        }
        word("OK").performClick()
        compose.runOnIdle { state.value = over(8) }
        listOf(Phone(915, 411), Phone(800, 360), Phone(640, 360)).forEach { each ->
            on(each)
            val summary = "$each, the summary"
            assertInside(each, "$summary: the headline", word("🌟 Great job!").assertIsDisplayed())
            assertInTheCard(each, "the headline", word("🌟 Great job!"))
            listOf("Right first time: 8 of 10").forEach {
                val node = compose.onNodeWithContentDescription(it).assertIsDisplayed()
                assertInside(each, "$summary: $it", node)
                assertInTheCard(each, it, node)
            }
            assertInside(each, "$summary: Pick", pick().assertIsDisplayed(), shadow = 5.dp)
            assertInside(each, "$summary: Again", word("Again").assertIsDisplayed(), shadow = 8.dp)
            assertNear("$each: Again's bottom", each.height.dp - 16.dp, bounds(word("Again")).bottom)
        }
    }

    @Test
    fun the_panel_does_not_move_when_the_streak_starts_or_the_line_speaks() {
        show(asking(60))
        listOf(Phone(915, 411), Phone(640, 360)).forEach { each ->
            on(each)
            compose.runOnIdle { state.value = asking(60) }
            compose.waitForIdle()
            val bubble = bounds(word("C4"))
            compose.runOnIdle { state.value = asking(60).copy(streak = 3, results = listOf(true, true, true)) }
            compose.waitForIdle()
            assertEquals("$each: the bubble moved with the streak", bubble, bounds(word("C4")))
            compose.runOnIdle { state.value = state.value.copy(wrongTaps = setOf(62), lastWrongTap = 62) }
            compose.waitForIdle()
            word("🙈 Try again").assertIsDisplayed()
            assertEquals("$each: the bubble moved with the line", bubble, bounds(word("C4")))
        }
    }

    @Test
    fun the_pick_button_shows_a_dot_per_letter() {
        show(asking(60))
        val dots = dotsOfPick()
        // c1 to g1 are five letters: five 12 dp beads, 2 dp apart (11 and 3 until the letters, 2026-12-01).
        assertNear("the dots' width", rowOfDots(5, 12f).dp, width(dots), tolerance = 1f)
        assertNear("a dot's height", 12.dp, height(dots))
        compose.runOnIdle { state.value = state.value.copy(practiceNotes = setOf(60, 62)) }
        compose.waitForIdle()
        assertNear("two letters", rowOfDots(2, 12f).dp, width(dotsOfPick()), tolerance = 1f)
        assertTrue("the dots are inside Pick", bounds(dotsOfPick()).bottom <= bounds(pick()).bottom)
    }

    /** All fifteen notes chosen: seven letters, so seven dots. */
    private fun allFifteen(state: NotesRound) = state.copy(practiceNotes = StaffNotes.ALL.toSet())

    /**
     * What a row of [count] dots of [size] dp comes to on this screen: each dot and each gap is
     * rounded to whole pixels on its own, so the row is a dp or two off the plain sum (about 4 dp
     * more at the 800 wide phone's density).
     */
    private fun rowOfDots(count: Int, size: Float): Float =
        (count * (size * density).roundToInt() + (count - 1) * (SidewaysGeometry.PICK_DOT_GAP * density).roundToInt()) / density

    /**
     * Pick's dots on each phone, [count] of [size] dp. The Row's bounds are capped by its
     * constraints, so its width being the dots and their gaps (and not less) is what shows that no
     * dot was squeezed. And it keeps its distance from Pick's outline: 9 dp either side, less the
     * pixels the rounding above can add to a row, 3.25 either side for seven dots, and a half for
     * the edges themselves.
     */
    private fun assertTheDotsFit(what: String, size: Float, count: Int, each: Phone, button: SemanticsNodeInteraction = pick()) {
        val dots = bounds(dotsOfPick())
        val pick = bounds(button)
        assertNear("$each, $what: the dots' width", rowOfDots(count, size).dp, width(dotsOfPick()), tolerance = 1f)
        assertNear("$each, $what: a dot's height", size.dp, height(dotsOfPick()), tolerance = 1f)
        val least = 9f - 4f / density
        val left = (dots.left - pick.left).value
        val right = (pick.right - dots.right).value
        assertTrue("$each, $what: the dots start $left dp inside Pick, the least is $least", left >= least)
        assertTrue("$each, $what: the dots end $right dp inside Pick, the least is $least", right >= least)
    }

    /** All fifteen notes on [each] phone: seven dots of [size] dp on the question. */
    private fun assertSevenDotsOnTheQuestion(each: Phone, size: Float) {
        show(allFifteen(asking(60)), at = each)
        assertTheDotsFit("the question", size, 7, each)
    }

    @Test
    fun seven_dots_are_12_dp_and_not_squeezed_at_915_wide() = assertSevenDotsOnTheQuestion(Phone(915, 411), 12f)

    @Test
    fun seven_dots_are_10_dp_and_not_squeezed_at_800_wide() = assertSevenDotsOnTheQuestion(Phone(800, 360), 10f)

    @Test
    fun seven_dots_are_10_dp_and_not_squeezed_at_640_wide() = assertSevenDotsOnTheQuestion(Phone(640, 360), 10f)

    @Test
    fun five_dots_stay_12_dp_on_every_phone() {
        show(asking(60))
        listOf(Phone(915, 411), Phone(800, 360), Phone(640, 360)).forEach { each ->
            on(each)
            assertTheDotsFit("the question", 12f, 5, each)
        }
    }

    @Test
    fun seven_dots_are_not_squeezed_on_the_summary() {
        show(allFifteen(over(8)), at = Phone(640, 360))
        assertTheDotsFit("the summary", 10f, 7, phone)
    }

    /**
     * Pick's word keeps its distance from the outline: its box ends at least 6 dp inside Pick's right
     * edge, less a pixel for the rounding of the padding, and it is not cut short or split.
     */
    private fun assertTheWordClearsTheOutline(fontScale: Float) {
        show(asking(60), locale = Locale("hr"), fontScale = fontScale)
        listOf(Phone(640, 360), Phone(800, 360)).forEach { each ->
            on(each)
            val pick = bounds(compose.onNodeWithContentDescription("Odaberi note").assertIsDisplayed())
            val word = bounds(compose.onNodeWithText("Odaberi", useUnmergedTree = true))
            val room = (pick.right - word.right).value
            val least = 6f - 1f / density
            assertTrue("$each at $fontScale x: \"Odaberi\" ends $room dp inside Pick, the least is $least", room >= least)
            assertWholeWords(each, "Odaberi")
        }
    }

    @Test
    fun odaberi_clears_the_outline() = assertTheWordClearsTheOutline(1f)

    @Test
    fun odaberi_clears_the_outline_at_large_text() = assertTheWordClearsTheOutline(1.5f)

    /**
     * At the largest text the word used to wrap in the 100 dp column: its floor was 9 sp, which doubles
     * with the text and was wider than the room the backpack leaves. The floor is 9 dp now, so the
     * word is whole as well as clear of the outline.
     */
    @Test
    fun odaberi_clears_the_outline_at_the_largest_text() = assertTheWordClearsTheOutline(2f)

    /** The feedback line in each of its three states, whole and in the panel, on each phone. */
    private fun assertTheFeedbackFits(locale: Locale, fontScale: Float, correct: String, wrong: String, placing: String) {
        show(asking(60), locale = locale, fontScale = fontScale)
        val staffName = if (locale.language == "hr") "Crtovlje, pritisni gdje ide nota i pusti" else staffDescription
        listOf(Phone(915, 411), Phone(800, 360), Phone(640, 360)).forEach { each ->
            on(each)
            val staffNode = compose.onNodeWithContentDescription(staffName)
            val bubble = word(if (locale.language == "hr") "c1" else "C4")
            fun assertInThePanel(line: String) {
                val node = word(line).assertIsDisplayed()
                assertWholeWords(each, line)
                assertInside(each, "\"$line\"", node)
                assertTrue("$each: \"$line\" ends at ${bounds(node).right}, the staff starts at ${bounds(staffNode).left}", bounds(node).right <= bounds(staffNode).left)
                assertTrue("$each: \"$line\" is under the bubble", bounds(node).top >= bounds(bubble).bottom)
            }
            // Wrong and right are states; the line that speaks while a finger is down is reached by one.
            compose.runOnIdle { state.value = asking(60).copy(wrongTaps = setOf(62), lastWrongTap = 62) }
            compose.waitForIdle()
            assertInThePanel(wrong)
            compose.runOnIdle { state.value = asking(60).copy(solved = true, results = listOf(true), streak = 1) }
            compose.waitForIdle()
            assertInThePanel(correct)
            compose.runOnIdle { state.value = asking(60) }
            compose.waitForIdle()
            staffNode.performTouchInput { down(Offset(width * 0.5f, height * 0.5f)) }
            compose.waitForIdle()
            assertInThePanel(placing)
            staffNode.performTouchInput { up() }
            compose.waitForIdle()
        }
    }

    @Test
    fun the_feedback_lines_fit_the_panel_in_english() =
        assertTheFeedbackFits(Locale.ENGLISH, 1f, "🎉 That's it!", "🙈 Try again", "👆 Slide, let go")

    @Test
    fun the_feedback_lines_fit_the_panel_in_croatian() =
        assertTheFeedbackFits(Locale("hr"), 1f, "🎉 Tako je!", "🙈 Probaj opet", "👆 Povuci i pusti")

    @Test
    fun the_feedback_lines_fit_the_panel_in_croatian_at_large_text() =
        assertTheFeedbackFits(Locale("hr"), 1.5f, "🎉 Tako je!", "🙈 Probaj opet", "👆 Povuci i pusti")

    @Test
    fun the_feedback_lines_fit_the_panel_in_english_at_large_text() =
        assertTheFeedbackFits(Locale.ENGLISH, 1.5f, "🎉 That's it!", "🙈 Try again", "👆 Slide, let go")

    /** The four headlines, each by its score, whole and inside the card, on each phone. */
    private fun assertTheHeadlinesFit(locale: Locale, fontScale: Float, headlines: Map<Int, String>) {
        show(over(10), locale = locale, fontScale = fontScale)
        listOf(Phone(915, 411), Phone(800, 360), Phone(640, 360)).forEach { each ->
            on(each)
            headlines.forEach { (score, headline) ->
                compose.runOnIdle { state.value = over(score) }
                compose.waitForIdle()
                val node = word(headline).assertIsDisplayed()
                assertWholeWords(each, headline)
                assertInside(each, "\"$headline\"", node)
                assertInTheCard(each, "\"$headline\"", node)
                // The trophy, which says the score to a screen reader, stays in the card whatever the headline took.
                val label = if (locale.language == "hr") "Točno iz prve: $score od 10" else "Right first time: $score of 10"
                val trophy = compose.onNodeWithContentDescription(label).assertIsDisplayed()
                assertInside(each, "$each: the trophy", trophy)
                assertInTheCard(each, "the trophy", trophy)
            }
        }
    }

    @Test
    fun the_headlines_fit_in_english() = assertTheHeadlinesFit(
        Locale.ENGLISH,
        1f,
        mapOf(10 to "🏆 Amazing!", 7 to "🌟 Great job!", 4 to "👍 Good work!", 0 to "💪 Keep practising!"),
    )

    @Test
    fun the_headlines_fit_in_croatian() = assertTheHeadlinesFit(
        Locale("hr"),
        1f,
        mapOf(10 to "🏆 Nevjerojatno!", 7 to "🌟 Odlično!", 4 to "👍 Dobro!", 0 to "💪 Vježbaj dalje!"),
    )

    @Test
    fun the_headlines_fit_in_croatian_at_large_text() = assertTheHeadlinesFit(
        Locale("hr"),
        1.5f,
        mapOf(10 to "🏆 Nevjerojatno!", 7 to "🌟 Odlično!", 4 to "👍 Dobro!", 0 to "💪 Vježbaj dalje!"),
    )

    @Test
    fun the_headlines_fit_in_english_at_large_text() = assertTheHeadlinesFit(
        Locale.ENGLISH,
        1.5f,
        mapOf(10 to "🏆 Amazing!", 7 to "🌟 Great job!", 4 to "👍 Good work!", 0 to "💪 Keep practising!"),
    )

    @Test
    fun the_headlines_fit_in_croatian_at_the_largest_text() = assertTheHeadlinesFit(
        Locale("hr"),
        2f,
        mapOf(10 to "🏆 Nevjerojatno!", 7 to "🌟 Odlično!", 4 to "👍 Dobro!", 0 to "💪 Vježbaj dalje!"),
    )

    @Test
    fun the_headlines_fit_in_english_at_the_largest_text() = assertTheHeadlinesFit(
        Locale.ENGLISH,
        2f,
        mapOf(10 to "🏆 Amazing!", 7 to "🌟 Great job!", 4 to "👍 Good work!", 0 to "💪 Keep practising!"),
    )

    /** The words of the buttons and the picker's title in one language. */
    private class ButtonWords(
        val locale: Locale,
        val choose: String,
        val pick: String,
        val title: String,
        val sound: String,
        val ok: String,
        val again: String,
        val keys: List<String>,
    )

    private val croatianButtons = ButtonWords(Locale("hr"), "Odaberi note", "Odaberi", "Koje note?", "Zvuk", "U redu", "Opet", listOf("c3", "h1", "c1"))
    private val englishButtons = ButtonWords(Locale.ENGLISH, "Choose notes", "Pick", "Which notes?", "Sound", "OK", "Again", listOf("C6", "B4", "C4"))

    /**
     * What a card may use of the height: the page's 8 dp margin and the card's 16 dp padding either
     * side of it, a pixel of slack for the rounding. A node (and its [shadow]) past it is cut off by the
     * card, or runs onto its edge, which the window's own edge, 24 dp further out, would not show.
     */
    private fun assertInTheCardsHeight(phone: Phone, what: String, node: SemanticsNodeInteraction, shadow: Dp = 0.dp) {
        val b = bounds(node)
        val top = 8.dp + 16.dp - SLACK
        val bottom = phone.height.dp - 8.dp - 16.dp + SLACK
        assertTrue("$phone: $what starts at ${b.top}, the card's inside at $top", b.top >= top)
        assertTrue("$phone: $what ends at ${b.bottom + shadow}, the card's inside at $bottom", b.bottom + shadow <= bottom)
    }

    private fun assertTheButtonsFit(words: ButtonWords, fontScale: Float) {
        show(asking(60), locale = words.locale, fontScale = fontScale)
        listOf(Phone(915, 411), Phone(800, 360), Phone(640, 360)).forEach { each ->
            on(each)
            compose.runOnIdle { state.value = asking(60) }
            compose.waitForIdle()
            val pick = compose.onNodeWithContentDescription(words.choose).assertIsDisplayed()
            assertWholeWords(each, words.pick)
            assertInside(each, "Pick", pick, shadow = 5.dp)
            assertInside(each, "the dots", dotsOfPick().assertIsDisplayed())
            assertTrue("$each: the dots are inside Pick", bounds(dotsOfPick()).right <= bounds(pick).right)
        }
        compose.onNodeWithContentDescription(words.choose).performClick()
        compose.waitForIdle()
        listOf(Phone(915, 411), Phone(800, 360), Phone(640, 360)).forEach { each ->
            on(each)
            val title = word(words.title).assertIsDisplayed()
            assertInside(each, "the title", title)
            assertOneWholeLine(each, words.title)
            assertInTheCardsHeight(each, "the title", title)
            assertInside(each, "Sound", word(words.sound).assertIsDisplayed())
            assertWholeWords(each, words.sound)
            word(words.sound).assertIsOn()
            assertInside(each, "OK", word(words.ok).assertIsDisplayed(), shadow = 8.dp)
            assertWholeWords(each, words.ok)
            // The top row, the one the bottom row's default notes are in, and the bottom row: the title must not take the rows' height.
            words.keys.forEach {
                val key = word(it).assertIsDisplayed()
                assertInside(each, "the key $it", key, shadow = 4.dp)
                assertInTheCardsHeight(each, "the key $it", key, shadow = 4.dp)
            }
        }
        word(words.ok).performClick()
        compose.runOnIdle { state.value = over(8) }
        listOf(Phone(915, 411), Phone(800, 360), Phone(640, 360)).forEach { each ->
            on(each)
            assertInside(each, "Pick", compose.onNodeWithContentDescription(words.choose).assertIsDisplayed(), shadow = 5.dp)
            assertWholeWords(each, words.pick)
            assertInside(each, "Again", word(words.again).assertIsDisplayed(), shadow = 8.dp)
            assertWholeWords(each, words.again)
        }
    }

    @Test
    fun the_buttons_fit_in_croatian_at_large_text() = assertTheButtonsFit(croatianButtons, 1.5f)

    @Test
    fun the_buttons_fit_in_croatian_at_the_largest_text() = assertTheButtonsFit(croatianButtons, 2f)

    /** "Which notes?" fits on one line here even without its `autoSize`, which stays as a guard for a longer title or a wider font. */
    @Test
    fun the_buttons_fit_in_english_at_the_largest_text() = assertTheButtonsFit(englishButtons, 2f)

    @Test
    fun the_buttons_fit_in_english_at_large_text() = assertTheButtonsFit(englishButtons, 1.5f)

    // ---- Hold (2026-11-28): three games in the column, and Hold on its side ----

    private lateinit var hold: MutableState<HoldUiState>
    private var language by mutableStateOf(Locale.ENGLISH)
    private var textScale by mutableStateOf(1f)

    /** A balloon of G4 asking [beats], waiting. */
    private fun balloon(beats: Int = 4) = HoldState(midi = 67, beats = beats, fullMs = beats * 1000.0)

    /** The tab on [game] (Hold unless said), Hold's round [round], the microphone allowed; the phone, the language and the text size can change. */
    /** On its side the game's line, in the question's panel, is said to a screen reader as upright (2026-12-02). */
    @Test
    fun on_its_side_the_feedback_line_is_said_to_a_screen_reader() {
        show(asking())
        compose.assertAnnounced("👆 Slide, let go", said = "Slide, let go")
    }

    /** On its side Hold's line, over the fingering, is said to a screen reader as upright (2026-12-02). */
    @Test
    fun on_its_side_hold_s_line_is_said_to_a_screen_reader() {
        showHold()
        compose.assertAnnounced("🎈 Play and hold", said = "Play and hold")
    }

    private fun showHold(
        round: HoldState = balloon(),
        at: Phone = Phone(915, 411),
        game: NotesRound = asking(67).copy(game = NotesGame.HOLD),
        permissionGranted: Boolean = true,
    ) {
        phone = at
        state = mutableStateOf(game)
        hold = mutableStateOf(HoldUiState(round, permissionGranted = permissionGranted))
        compose.setContent {
            LocaleProvider(language) {
                back.Watch()
                SidewaysHost(width = phone.width, height = phone.height, fontScale = textScale, sideways = sideways) {
                    val forced = LocalDensity.current.density
                    SideEffect { density = forced }
                    NotesContent(
                        state = state.value,
                        actions = NotesActions(
                            onOpenGame = { games += it },
                            onCloseGame = { closed += it },
                            onMicrophoneNotNow = { notNows++ },
                        ),
                        hold = hold.value,
                    )
                }
            }
        }
    }

    private val threePhones = listOf(Phone(915, 411), Phone(800, 360), Phone(640, 360))
    private fun holdStage() = compose.onNodeWithTag("hold_stage")
    private fun holdCard() = compose.onNodeWithTag("hold_card")
    private fun chart() = compose.onNodeWithContentDescription("Fingering for G4")
    private fun balloons(flown: Int = 0) = compose.onNodeWithContentDescription("Round progress, $flown of 5 notes")

    /**
     * The grid, on its side: the games in ONE row beside the rail, each tile as wide as the others and as tall as the room
     * less the 8 dp margin above and below, 12 dp apart (the drawing's), the first at the margin and the last at the far one.
     * Four games since 2026-12-03 (the scales game's tile the fourth), so a quarter of the room less the gaps each.
     */
    @Test
    fun sideways_the_grid_is_one_row() {
        show(grid())
        threePhones.forEach { each ->
            on(each)
            val (find, hear, hold, scales) = tileWords.map { bounds(word(it).assertIsDisplayed()) }
            val wide = (each.contentWidth - 2 * 8f - 3 * 12f) / 4
            listOf(find, hear, hold, scales).forEach {
                assertNear("$each: a tile's width", wide.dp, it.right - it.left)
                assertNear("$each: a tile's top", 8.dp, it.top)
                assertNear("$each: a tile's height", (each.height - 16f).dp, it.bottom - it.top)
            }
            assertNear("$each: the first tile starts at the margin", 8.dp, find.left)
            assertNear("$each: 12 dp between Find and Hear", 12.dp, hear.left - find.right)
            assertNear("$each: 12 dp between Hear and Hold", 12.dp, hold.left - hear.right)
            assertNear("$each: 12 dp between Hold and Scales", 12.dp, scales.left - hold.right)
            assertNear("$each: the last tile ends at the margin", (each.contentWidth - 8f).dp, scales.right)
            compose.onNodeWithContentDescription("Game").assertExists()
            backKey().assertDoesNotExist()
            staff().assertDoesNotExist()
            pick().assertDoesNotExist()
        }
        assertFalse("on the grid Back is the phone's", back.taken(compose))
    }

    @Test
    fun sideways_the_grid_does_not_scroll_at_360_tall() {
        show(grid())
        listOf(Phone(640, 360), Phone(800, 360)).forEach { each ->
            on(each)
            compose.onAllNodes(hasScrollAction()).assertCountEquals(0)
        }
    }

    @Test
    fun sideways_a_tile_opens_its_game() {
        show(grid(), at = Phone(640, 360))
        compose.mainClock.advanceTimeBy(ViewConfiguration.getDoubleTapTimeout() + 100L) // the grid answers no tile at first
        tileWords.forEach { word(it).performClick() }
        assertEquals(NotesGame.entries, games)
    }

    /**
     * A double tap on the ⬅️, which heads the right column, closes the game with its first tap, and the grid comes up under its
     * second, where the last tile of the row is (the scales game's since 2026-12-03, Hold's before): that tap must open no game
     * the child did not choose (the spec's anti-goal). Once the grid has stood a double tap's time a tap at the same place
     * opens the tile that stands there.
     */
    @Test
    fun sideways_a_double_tap_on_the_back_key_opens_no_tile() {
        closeGoesToGrid = true
        show(asking())
        compose.mainClock.autoAdvance = false
        val key = backKey().fetchSemanticsNode().boundsInRoot.center
        fun tap() {
            compose.onRoot().performTouchInput { click(key) }
            // The clock is paused: let what the tap changed through and composed, about 50 ms of frames.
            compose.waitForIdle()
            repeat(3) { compose.mainClock.advanceTimeByFrame() }
        }
        tap()
        assertEquals(listOf("back_key"), closed)
        word("🎈 Hold").assertIsDisplayed() // the grid is up
        tap() // the second tap of the double
        assertTrue("the second tap opened $games, a game the child did not tap", games.isEmpty())
        compose.mainClock.advanceTimeBy(ViewConfiguration.getDoubleTapTimeout() + 100L)
        tap()
        assertEquals("a tap after the double tap's time opens the tile that stands there, the scales game's", listOf(NotesGame.SCALES), games)
    }

    /**
     * A turn of the phone inside the wait neither lifts it nor starts it again: the wait is the grid's, above the upright and
     * the sideways layouts (the tab is one call site). The ⬅️ is tapped upright, the grid comes up, the phone turns on its side
     * about 100 ms later: a tap at once opens nothing; some 150 ms on, more than a double tap's time since the grid came up but
     * less since the turn, the same tap opens Hold. (A wait started again by the turn would still be holding it.)
     */
    @Test
    fun sideways_a_turn_inside_the_wait_neither_lifts_it_nor_starts_it_again() {
        closeGoesToGrid = true
        sideways = false
        show(asking())
        compose.mainClock.autoAdvance = false
        fun frames() = repeat(3) { compose.mainClock.advanceTimeByFrame() }
        fun tapAt(point: Offset) {
            compose.onRoot().performTouchInput { click(point) }
            compose.waitForIdle()
            frames()
        }
        tapAt(backKey().fetchSemanticsNode().boundsInRoot.center) // upright: the game closes
        assertEquals(listOf("back_key"), closed)
        word("🎈 Hold").assertIsDisplayed() // the grid is up, upright
        compose.mainClock.advanceTimeBy(50)
        compose.runOnIdle { sideways = true } // the turn, inside the wait
        compose.waitForIdle()
        frames()
        val hold = word("🎈 Hold").fetchSemanticsNode().boundsInRoot.center // Hold's tile, sideways
        tapAt(hold)
        assertTrue("a tap just after the turn opened $games", games.isEmpty())
        compose.mainClock.advanceTimeBy(150) // over 300 ms since the grid came up, under 300 since the turn
        tapAt(hold)
        assertEquals("the turn did not start the wait again", listOf(NotesGame.HOLD), games)
    }

    /** A tile's width comes from the count of games: two are halves of the room, where four are quarters. */
    @Test
    fun sideways_the_tile_width_is_worked_out_from_the_count_of_games() {
        val each = Phone(800, 360)
        compose.setContent {
            LocaleProvider(Locale.ENGLISH) {
                SidewaysHost(width = each.width, height = each.height) {
                    GameGrid(games = listOf(NotesGame.FIND, NotesGame.HEAR), onOpen = { games += it })
                }
            }
        }
        val (find, hear) = tileWords.take(2).map { bounds(word(it).assertIsDisplayed()) }
        val half = (each.contentWidth - 2 * 8f - 12f) / 2
        listOf(find, hear).forEach { assertNear("a tile's width", half.dp, it.right - it.left) }
        assertNear("the tiles are 12 dp apart", 12.dp, hear.left - find.right)
        assertNear("the last tile ends at the margin", (each.contentWidth - 8f).dp, hear.right)
        word("🎈 Hold").assertDoesNotExist()
    }

    /**
     * A picture's bounds in the host's dp, worked out from its pixels: it is drawn under a raised density, in which both
     * `getUnclippedBoundsInRoot` and `getBoundsInRoot` count in the picture's own, larger, dp and would read 150 x 100
     * whatever its scale.
     */
    private fun pictureOf(game: String): DpRect {
        val px = compose.onNodeWithTag("tile_picture_$game", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        return DpRect((px.left / density).dp, (px.top / density).dp, (px.right / density).dp, (px.bottom / density).dp)
    }

    /**
     * A picture is the tile's width less 24 dp, over 150, times its upright size (150 x 100 dp), but never more than 1.5 times.
     * With four tiles (since 2026-12-03; three before, at 225 x 150, 201 x 134 and 148 x 99 as the drawing had them): about
     * 169 x 113 at 915 x 411 (tiles of about 193 dp), 142 x 95 at 800 x 360 (166 dp) and 102 x 68 at 640 x 360 (126 dp, a
     * scale of 0.68). It stands inside its tile, over the word.
     */
    @Test
    fun sideways_the_pictures_grow_with_the_tile_up_to_one_and_a_half() {
        show(grid())
        threePhones.forEach { each ->
            on(each)
            val scale = minOf(1.5f, ((each.contentWidth - 2 * 8f - 3 * 12f) / 4 - 24f) / 150f)
            NotesGame.entries.forEach { game ->
                val tile = bounds(word(tileWords[game.ordinal]))
                val picture = pictureOf(game.name.lowercase())
                assertNear("$each: ${game.name}'s picture width", (150f * scale).dp, picture.right - picture.left, tolerance = 1f)
                assertNear("$each: ${game.name}'s picture height", (100f * scale).dp, picture.bottom - picture.top, tolerance = 1f)
                assertTrue("$each: ${game.name}'s picture $picture is inside its tile $tile", picture.left >= tile.left && picture.right <= tile.right && picture.top >= tile.top)
                val word = bounds(compose.onNodeWithText(tileWords[game.ordinal], useUnmergedTree = true))
                assertTrue("$each: ${game.name}'s picture $picture is over its word $word", picture.bottom <= word.top)
                assertTrue("$each: ${game.name}'s word $word is inside its tile $tile", word.left >= tile.left && word.right <= tile.right && word.bottom <= tile.bottom)
            }
        }
        // The sizes as literals and not worked out from the formula above: with four tiles none is at the cap any more, the
        // user's phone turned has tiles of about 193 dp (1.125 times), the two short phones 166 and 126 dp.
        listOf(Phone(915, 411) to (169f to 113f), Phone(800, 360) to (142f to 95f), Phone(640, 360) to (102f to 68f)).forEach { (each, size) ->
            on(each)
            val find = pictureOf("find")
            assertNear("$each: Find's picture width", size.first.dp, find.right - find.left, tolerance = 1f)
            assertNear("$each: Find's picture height", size.second.dp, find.bottom - find.top, tolerance = 1f)
        }
    }

    /** Every tile's word, whole on one line and inside its tile, on the three phones, at [fontScale] times the text. */
    private fun assertTheTileWordsAreWhole(locale: Locale, words: List<String>, fontScale: Float) {
        show(grid(), locale = locale, fontScale = fontScale)
        threePhones.forEach { each ->
            on(each)
            words.forEach { text ->
                val layout = layoutOf(text)
                assertEquals("$each at $fontScale: \"$text\" is ${layout.lineCount} lines", 1, layout.lineCount)
                assertFalse("$each at $fontScale: \"$text\" is cut short", layout.isLineEllipsized(0))
                assertTrue("$each at $fontScale: \"$text\" is wider than its room", layout.multiParagraph.maxIntrinsicWidth <= layout.size.width + 1)
                val tile = bounds(word(text))
                val box = bounds(compose.onNodeWithText(text, useUnmergedTree = true))
                assertTrue("$each at $fontScale: \"$text\" ($box) is not inside its tile ($tile)", box.left >= tile.left && box.right <= tile.right && box.bottom <= tile.bottom)
            }
        }
    }

    @Test
    fun sideways_the_tile_words_keep_whole() = assertTheTileWordsAreWhole(Locale.ENGLISH, tileWords, 1f)

    @Test
    fun sideways_the_tile_words_keep_whole_at_large_text() = assertTheTileWordsAreWhole(Locale.ENGLISH, tileWords, 1.5f)

    @Test
    fun sideways_the_tile_words_keep_whole_at_twice_the_text() = assertTheTileWordsAreWhole(Locale.ENGLISH, tileWords, 2f)

    @Test
    fun sideways_the_tile_words_keep_whole_in_croatian() = assertTheTileWordsAreWhole(Locale("hr"), tileWordsHr, 1f)

    @Test
    fun sideways_the_tile_words_keep_whole_in_croatian_at_large_text() = assertTheTileWordsAreWhole(Locale("hr"), tileWordsHr, 1.5f)

    @Test
    fun sideways_the_tile_words_keep_whole_in_croatian_at_twice_the_text() = assertTheTileWordsAreWhole(Locale("hr"), tileWordsHr, 2f)

    /** For Find, Hear and Hold, at 360 and 411 tall: the ⬅️, the places and Pick, each clear of the next, the places 14 dp under the key. */
    @Test
    fun the_column_holds_the_key_the_places_and_pick_without_overlap() {
        showHold(game = asking(60))
        listOf(
            "Find" to { asking(60) } to { places() },
            "Hear" to { hearing() } to { compose.onNode(hasContentDescription("Round progress", substring = true)) },
            "Hold" to { asking(67).copy(game = NotesGame.HOLD) } to { balloons() },
        ).forEach { (named, placesOf) ->
            val (name, round) = named
            compose.runOnIdle { state.value = round() }
            listOf(Phone(640, 360), Phone(915, 411)).forEach { each ->
                on(each)
                val column = listOf(backKey(), placesOf(), pick())
                column.forEach { node -> assertInside(each, "$name: ${node.fetchSemanticsNode().config}", node, shadow = 5.dp) }
                column.zipWithNext().forEach { (upper, lower) ->
                    assertTrue("$each, $name: ${bounds(upper)} runs into ${bounds(lower)}", bounds(upper).bottom <= bounds(lower).top + SLACK)
                }
                assertNear("$each, $name: the places stand 14 dp under the key", 14.dp, bounds(placesOf()).top - bounds(backKey()).bottom)
            }
        }
    }

    /** Find's ten places and Hold's five are 28 dp and 7 apart on every phone, short ones too (23 and 4 while three pills stood over them). */
    @Test
    fun the_places_are_28_dp_and_7_apart_on_every_phone() {
        showHold(game = asking(60))
        threePhones.forEach { each ->
            on(each)
            compose.runOnIdle { state.value = asking(60) }
            compose.waitForIdle()
            assertNear("$each: Find's ten places", (5 * 28 + 4 * 7).dp, height(places()))
            compose.runOnIdle { state.value = asking(67).copy(game = NotesGame.HOLD) }
            compose.waitForIdle()
            assertNear("$each: Hold's five", (5 * 28 + 4 * 7).dp, height(balloons()))
            assertNear("$each: Hold's place", 28.dp, width(balloons()))
        }
    }

    @Test
    fun hold_takes_the_whole_middle() {
        showHold()
        threePhones.forEach { each ->
            on(each)
            compose.onNodeWithContentDescription("Hear it again").assertDoesNotExist()
            word("G4").assertDoesNotExist() // no bubble: the balloon names the note
            assertNear("$each: the card's left edge", 8.dp, bounds(holdCard()).left)
            assertNear("$each: the card's right edge", (8f + each.cardWidth).dp, bounds(holdCard()).right)
        }
    }

    @Test
    fun holds_fingering_is_never_narrower_than_205_dp() {
        showHold()
        on(Phone(640, 360))
        assertNear("640 x 360: the fingering", 205.dp, width(chart()), tolerance = 1f)
        on(Phone(915, 411))
        assertNear("915 x 411: the fingering", 340.dp, width(chart()), tolerance = 1f)
        threePhones.forEach { each ->
            on(each)
            assertTrue("$each: the fingering right of the balloon", bounds(chart()).left >= bounds(holdStage()).right)
            assertInTheCard(each, "the fingering", chart())
        }
    }

    @Test
    fun the_balloon_and_its_full_ring_stand_inside_the_card() {
        showHold(balloon(beats = 4))
        threePhones.forEach { each ->
            on(each)
            val stage = bounds(holdStage())
            val card = bounds(holdCard())
            val (w, h) = (stage.right - stage.left).value to (stage.bottom - stage.top).value
            val scale = (w - 16f) / (2 * HoldGeometry.RX_FULL)
            val ring = HoldGeometry.ring(w, h, scale, 4.0)
            assertTrue("$each: the full ring $ring in the stage $w x $h", ring.left >= 0f && ring.top >= 0f && ring.right <= w && ring.bottom <= h)
            assertTrue("$each: the stage $stage in the card $card", stage.left >= card.left && stage.right <= card.right && stage.top >= card.top && stage.bottom <= card.bottom)
        }
    }

    @Test
    fun the_balloon_is_as_large_as_the_mockups_drew_it() {
        showHold()
        listOf(Phone(915, 411) to 1.2f, Phone(800, 360) to 1.1f, Phone(640, 360) to 0.84f).forEach { (each, expected) ->
            on(each)
            val w = width(holdStage()).value
            assertEquals("$each: the balloon's scale", expected, (w - 16f) / (2 * HoldGeometry.RX_FULL), 0.04f)
        }
    }

    @Test
    fun holds_longest_line_stays_whole_beside_the_balloon() {
        language = Locale("hr")
        showHold(balloon().copy(line = HoldLine.OUT_OF_AIR), at = Phone(640, 360))
        val words = "😮‍💨 Možda nema zraka? Udahni"
        assertWholeWords(Phone(640, 360), words)
        assertInTheCard(Phone(640, 360), "the line", word(words))
        assertTrue("the line right of the balloon", bounds(word(words)).left >= bounds(holdStage()).right)
    }

    @Test
    fun nothing_scrolls_at_360_dp_tall() {
        showHold()
        val over = balloon().copy(
            phase = HoldPhase.FLOWN, roundOver = true, line = HoldLine.DONE,
            flights = listOf(60, 62, 64, 65, 67).map { Flight(it, 3, true) },
        )
        listOf(Phone(640, 360), Phone(800, 360)).forEach { each ->
            on(each)
            compose.onAllNodes(hasScrollAction()).assertCountEquals(0)
            openPicker()
            compose.onAllNodes(hasScrollAction()).assertCountEquals(0)
            word("OK").performClick()
            compose.runOnIdle { hold.value = hold.value.copy(round = over) }
            compose.waitForIdle()
            compose.onAllNodes(hasScrollAction()).assertCountEquals(0)
            compose.runOnIdle { hold.value = hold.value.copy(round = balloon()) }
        }
    }

    @Test
    fun holds_other_long_lines_stay_whole_beside_the_balloon() {
        showHold(balloon().copy(line = HoldLine.OUT_OF_AIR), at = Phone(640, 360))
        val english = "😮‍💨 Maybe out of air? Big breath first"
        assertWholeWords(Phone(640, 360), english)
        assertInTheCard(Phone(640, 360), "the line", word(english))
    }

    @Test
    fun croatians_clear_note_line_stays_whole_beside_the_balloon() {
        language = Locale("hr")
        showHold(balloon().copy(line = HoldLine.CLEAR_NOTE), at = Phone(640, 360))
        val clear = "🎵 Odsviraj jedan dug, čist ton"
        assertWholeWords(Phone(640, 360), clear)
        assertInTheCard(Phone(640, 360), "the line", word(clear))
    }

    // ---- The scales game (2026-12-03): the question, the picker and the summary on their side ----
    // The sizes were drawn at 915 x 411, 800 x 360 and 640 x 360 and settled at the gate: the staff beside the words where the
    // card is 567 dp or more inside (915, 800) and over them below (640), the dots across the card's foot.

    private lateinit var scalesUi: MutableState<ScaleUiState>
    private val scaleOnScreen = mutableListOf<Boolean>()
    private val scaleKeysToggled = mutableListOf<ScaleKey>()
    private val scalePlaysToggled = mutableListOf<Shape>()
    private val scaleSpansChosen = mutableListOf<Span>()

    /** D major over two octaves (29 notes) with [played] of them played: what the gate's pictures show. */
    private fun scalesQuestion(played: Int = 9) = scalesUiState(key = ScaleKey.D_MAJOR, span = Span.TWO_OCTAVES, played = played)

    private fun scalesSummary() = scalesUiState(key = ScaleKey.D_MAJOR, span = Span.TWO_OCTAVES, over = true, summaryUp = true, firstTries = 26)

    /** Every key chosen and learned: the fullest picker, and the most that hangs over a sticker. */
    private val everyScaleKey = scalesUiState(
        key = ScaleKey.D_MAJOR, span = Span.TWO_OCTAVES, played = 9,
        choice = ScaleChoice(ScaleKey.entries.toSet(), ScaleChoice.PLAYS.toSet(), ScaleChoice.FORMS.toSet(), Span.OCTAVE),
        progress = ScaleProgress(ScaleKey.entries.associateWith { ScaleProgress.LEARNED_AT }),
    )

    /** The tab on the scales game on its side, in [language] at [textScale] (both may change while it is up). */
    private fun showScales(initial: ScaleUiState = scalesQuestion(), at: Phone = Phone(915, 411)) {
        phone = at
        state = mutableStateOf(asking(60).copy(game = NotesGame.SCALES))
        scalesUi = mutableStateOf(initial)
        compose.setContent {
            LocaleProvider(language) {
                back.Watch()
                SidewaysHost(width = phone.width, height = phone.height, fontScale = textScale, sideways = sideways) {
                    val forced = LocalDensity.current.density
                    SideEffect { density = forced }
                    NotesContent(
                        state = state.value,
                        actions = NotesActions(
                            onPlayAgain = { playAgainRequests++ },
                            onTogglePracticeNote = { toggled += it },
                            onCloseGame = { closed += it },
                            onScaleOnScreen = { scaleOnScreen += it },
                            onToggleScaleKey = { scaleKeysToggled += it },
                            onToggleScalePlay = { scalePlaysToggled += it },
                            onChooseScaleSpan = { scaleSpansChosen += it },
                        ),
                        scales = scalesUi.value,
                    )
                }
            }
        }
    }

    private fun scalesPick() = compose.onNodeWithContentDescription("Choose scales")

    /**
     * The three phones the layout was drawn for and a 640 dp phone with a camera cutout. The window is called sideways at its full 640
     * dp and `MainFrame` takes the cutout off the tab's width afterwards (`EndCutout`, about 45 dp: the emulator's hole), so the app gives
     * the tab what a 595 x 360 dp window gives, a card of 387 dp and 381 inside, and the words and the picker are held to that too.
     */
    private val scalesPhones = threePhones + Phone(595, 360)

    private fun openScalesPicker() {
        scalesPick().performClick()
        compose.waitForIdle()
    }

    private fun scalesCard(tag: String = "scales_card") = compose.onNodeWithTag(tag)

    private fun scalesStaffDrawn() = compose.onNodeWithContentDescription("Your scale").fetchSemanticsNode().config[ScaleStaffDrawnKey]

    @Test
    fun scales_the_back_key_heads_the_column_on_all_three_screens() {
        showScales()
        threePhones.forEach { each ->
            on(each)
            assertTheKeyHeads("the scales question", each)
        }
        openScalesPicker()
        threePhones.forEach { each ->
            on(each)
            assertTheKeyHeads("the scales picker", each, description = backToGame)
        }
        word("OK").performClick()
        compose.runOnIdle { scalesUi.value = scalesSummary() }
        compose.waitForIdle()
        threePhones.forEach { each ->
            on(each)
            assertTheKeyHeads("the scales summary", each)
        }
        // And the key goes back to the grid from the question and the summary, as on every game.
        backKey().performClick()
        assertEquals(listOf("back_key"), closed)
    }

    @Test
    fun scales_nothing_scrolls_at_360_tall() {
        showScales(everyScaleKey)
        val small = listOf(Phone(640, 360), Phone(800, 360))
        fun assertNoScroll(screen: String) = small.forEach { each ->
            on(each)
            assertEquals("$each, $screen: something scrolls", 0, compose.onAllNodes(hasScrollAction()).fetchSemanticsNodes().size)
        }
        assertNoScroll("the question")
        openScalesPicker()
        assertNoScroll("the picker")
        word("OK").performClick()
        compose.runOnIdle { scalesUi.value = scalesSummary() }
        compose.waitForIdle()
        assertNoScroll("the summary")
    }

    /** The card is the page's: from the rail (8 dp margin) to the column (8 dp from it), the page's height less its margins, on all three screens. */
    @Test
    fun scales_the_staff_card_runs_from_the_rail_to_the_column() {
        showScales()
        fun assertTheCardRunsFromTheRailToTheColumn(each: Phone, screen: String, tag: String) {
            val card = bounds(scalesCard(tag).assertIsDisplayed())
            assertNear("$each, $screen: the card's left is the margin", 8.dp, card.left)
            assertNear("$each, $screen: the card's top is the margin", 8.dp, card.top)
            assertNear("$each, $screen: the card's right", (8f + each.cardWidth).dp, card.right)
            assertNear("$each, $screen: the card's bottom", (each.height - 8f).dp, card.bottom)
            val columnLeft = (each.contentWidth - 8f - each.column).dp
            assertNear("$each, $screen: 8 dp between the card and the column", columnLeft, card.right + 8.dp)
        }
        threePhones.forEach { each ->
            on(each)
            assertTheCardRunsFromTheRailToTheColumn(each, "the question", "scales_card")
        }
        openScalesPicker()
        threePhones.forEach { each ->
            on(each)
            assertTheCardRunsFromTheRailToTheColumn(each, "the picker", "scales_picker_card")
        }
        word("OK").performClick()
        compose.runOnIdle { scalesUi.value = scalesSummary() }
        compose.waitForIdle()
        threePhones.forEach { each ->
            on(each)
            assertTheCardRunsFromTheRailToTheColumn(each, "the summary", "scales_summary_card")
        }
    }

    /**
     * The staff is beside the line and the name on the two wider phones and over them on the 640 dp one, where beside it would
     * have one column of notes (the gate's pictures): upright shows 5 notes beside the slot at 411 dp and 4 at 360. The dots
     * stand across the card's foot, centred, under both.
     */
    @Test
    fun scales_the_staff_is_beside_the_words_on_the_wide_phones_and_over_them_on_the_narrow_one() {
        showScales()
        listOf(
            Triple(Phone(915, 411), false, 5), Triple(Phone(800, 360), false, 5), Triple(Phone(640, 360), true, 7), Triple(Phone(595, 360), true, 6),
        ).forEach { (each, over, columns) ->
            on(each)
            val card = bounds(scalesCard().assertIsDisplayed())
            val staff = bounds(compose.onNodeWithTag("scales_staff").assertIsDisplayed())
            val line = bounds(word("❓ Play the next note").assertIsDisplayed())
            val name = bounds(compose.onNodeWithTag("scale_hero_pill", useUnmergedTree = true).assertIsDisplayed())
            val dots = bounds(compose.onNodeWithContentDescription("Round progress, 9 of 29 notes").assertIsDisplayed())
            if (over) {
                assertTrue("$each: the staff $staff is over the line $line", staff.bottom <= line.top + SLACK)
                assertTrue("$each: the staff $staff is over the name $name", staff.bottom <= name.top + SLACK)
                assertTrue("$each: the staff runs the card's width: $staff in $card", staff.right - staff.left >= card.right - card.left - 8.dp)
                assertTrue("$each: the line $line is left of the name $name", line.right <= name.left + SLACK)
            } else {
                assertTrue("$each: the staff $staff is left of the line $line", staff.right <= line.left + SLACK)
                assertTrue("$each: the staff $staff is left of the name $name", staff.right <= name.left + SLACK)
                assertTrue("$each: the line $line is over the name $name", line.bottom <= name.top + SLACK)
                assertNear("$each: the staff's width", 340.dp, staff.right - staff.left)
            }
            assertEquals("$each: notes beside the slot", columns, scalesStaffDrawn().heads.size)
            assertInTheCard(each, "the name", compose.onNodeWithTag("scale_hero_pill", useUnmergedTree = true))
            // The dots across the foot: centred in the card, under the staff, inside the card.
            assertNear("$each: the dots are centred", (card.left + card.right) / 2, (dots.left + dots.right) / 2)
            assertTrue("$each: the dots $dots are under the staff $staff", staff.bottom <= dots.top + SLACK)
            assertTrue("$each: the dots $dots are inside the card $card", dots.bottom <= card.bottom && dots.left >= card.left && dots.right <= card.right)
        }
    }

    /** Whole, and inside the card, and clear of the staff and of each other: every screen's words at twice the text, in both languages, on the three phones and the cutout's 595 dp one. */
    @Test
    fun scales_line_and_name_whole_on_every_phone_in_both_languages_at_twice_the_text() {
        class Words(
            val locale: Locale, val lines: List<String>, val title: String, val range: String, val headlines: List<String>,
            val shortTitle: String, val shortRange: String,
        )
        val english = Words(
            Locale.ENGLISH, listOf("🪈 Start on F♯4", "❓ Play the next note", "👀 Try again", "👀 This one: B4", "🎉 That's it!"),
            "F♯ minor, harmonic", "two octaves", listOf("🏆 Amazing!", "🌟 Great job!", "👍 Good work!", "💪 Keep practising!"), "G major", "one octave",
        )
        val croatian = Words(
            Locale("hr"), listOf("🪈 Kreni od fis1", "❓ Odsviraj sljedeću notu", "👀 Pokušaj ponovno", "👀 Ova: h1", "🎉 To je to!"),
            "fis-mol, harmonijska", "dvije oktave", listOf("🏆 Nevjerojatno!", "🌟 Odlično!", "👍 Dobro!", "💪 Vježbaj dalje!"), "G-dur", "jedna oktava",
        )
        val key = ScaleKey.F_SHARP_MINOR
        fun round(played: Int = 3, misses: Int = 0, over: Boolean = false) = scalesUiState(
            key = key, mode = Mode.HARMONIC_MINOR, span = Span.TWO_OCTAVES, played = played, misses = misses, missCount = misses, over = over,
        )
        val states = listOf(round(0), round(3), round(3, 1), round(3, 2), round(3, over = true))
        textScale = 2f
        showScales(states.first())
        for (words in listOf(english, croatian)) {
            compose.runOnIdle { language = words.locale }
            for (each in scalesPhones) {
                on(each)
                val case = "$each, ${words.locale.language}, twice the text"
                states.zip(words.lines).forEachIndexed { index, (scales, line) ->
                    compose.runOnIdle { scalesUi.value = scales }
                    compose.waitForIdle()
                    val card = bounds(scalesCard().assertIsDisplayed())
                    val lineNode = compose.onNodeWithText(line, useUnmergedTree = true).assertIsDisplayed()
                    assertWhole("$case: line $index", lineNode, textScale = 2f)
                    // Shrunk to fit is whole too, so the size is looked at: no line is set smaller than 25 dp (a line is 1.2 of its font), the 12 dp floor
                    // a box too short for it would shrink it to (the smallest line here, on the 595 dp phone in Croatian, is set at about the bar).
                    val set = layoutOf(line).let { layout -> with(layout.layoutInput.density) { (layout.getLineBottom(0) - layout.getLineTop(0)).toDp() } }
                    assertTrue("$case: \"$line\" is set only $set a line", set >= 30.dp)
                    val box = bounds(lineNode)
                    assertTrue("$case: \"$line\" $box is inside the card $card", box.left >= card.left && box.right <= card.right && box.top >= card.top && box.bottom <= card.bottom)
                    val staff = bounds(compose.onNodeWithTag("scales_staff"))
                    assertTrue("$case: \"$line\" $box clears the staff $staff", box.left >= staff.right - SLACK || box.top >= staff.bottom - SLACK)
                    // The name's place: the pill, or after a second miss the fingering, never both, inside the card and clear of the line.
                    val pill = compose.onNodeWithTag("scale_hero_pill", useUnmergedTree = true)
                    val fingering = compose.onNodeWithTag("scale_fingering", useUnmergedTree = true)
                    val place = if (scales.round.revealed) {
                        pill.assertDoesNotExist()
                        bounds(fingering.assertIsDisplayed()).also { assertTrue("$case: the fingering $it is narrower than the tuner's 205 dp", it.right - it.left >= 204.dp) }
                    } else {
                        fingering.assertDoesNotExist()
                        bounds(pill.assertIsDisplayed())
                    }
                    assertTrue("$case: the name's place $place is inside the card $card", place.left >= card.left && place.right <= card.right && place.top >= card.top && place.bottom <= card.bottom)
                    assertTrue("$case: the line $box clears the name's place $place", box.right <= place.left + SLACK || box.bottom <= place.top + SLACK)
                    if (scales.round.line == ScaleLine.START) {
                        // Both words stand whole inside the pill, as upright's do.
                        listOf(words.title, words.range).forEach { word ->
                            val node = compose.onNodeWithText(word, useUnmergedTree = true)
                            assertWhole("$case: \"$word\"", node, textScale = 2f)
                            val wordBox = bounds(node)
                            assertTrue("$case: \"$word\" $wordBox stands inside the pill $place", wordBox.top >= place.top && wordBox.bottom <= place.bottom + 0.5.dp)
                        }
                    }
                }
                // The shortest title has the room to grow, so it is the pill's height that holds it.
                compose.runOnIdle { scalesUi.value = scalesUiState() }
                compose.waitForIdle()
                val pill = bounds(compose.onNodeWithTag("scale_hero_pill", useUnmergedTree = true))
                listOf(words.shortTitle, words.shortRange).forEach { word ->
                    val node = compose.onNodeWithText(word, useUnmergedTree = true)
                    assertWhole("$case: \"$word\"", node, textScale = 2f)
                    assertTrue("$case: \"$word\" ${bounds(node)} stands inside the pill $pill", bounds(node).top >= pill.top && bounds(node).bottom <= pill.bottom + 0.5.dp)
                }
                listOf(15, 11, 7, 2).zip(words.headlines).forEach { (score, headline) ->
                    compose.runOnIdle {
                        // One octave: 15 notes, so a score of 15 is a perfect round and 11, 7 and 2 are the other three headlines.
                        scalesUi.value = scalesUiState(key = key, mode = Mode.HARMONIC_MINOR, over = true, summaryUp = true, firstTries = score)
                    }
                    compose.waitForIdle()
                    val card = bounds(scalesCard("scales_summary_card").assertIsDisplayed())
                    val node = compose.onNodeWithText(headline, useUnmergedTree = true).assertIsDisplayed()
                    assertWhole("$case: headline", node, textScale = 2f)
                    val box = bounds(node)
                    assertTrue("$case: \"$headline\" $box is inside the card $card", box.left >= card.left && box.right <= card.right && box.top >= card.top && box.bottom <= card.bottom)
                }
                compose.runOnIdle { scalesUi.value = states.first() }
                compose.waitForIdle()
            }
        }
    }

    /**
     * The picker's card holds its title, the nine majors in one line and the eight minors in one, the five labels, the eight chips and
     * nothing scrolls, in both languages at the normal text and at twice it, on the three phones and the cutout's 595 dp one: the keys are
     * 56, 51, 34 and 29 dp wide and
     * 46 tall, a chip 32 tall, and the learned stars that hang over the keys stand inside.
     */
    @Test
    fun scales_pick_sideways_fits_the_card() {
        class PickerWords(val locale: Locale, val title: String, val chips: List<String>, val labels: List<String>, val ok: String)
        val english = PickerWords(
            Locale.ENGLISH, "Which scales?",
            listOf("🪜 Scale", "🔺 Arpeggio", "natural", "harmonic", "melodic", "one octave", "a twelfth", "two octaves"),
            listOf("Major", "Minor", "Play", "Minor as", "How far"), "OK",
        )
        val croatian = PickerWords(
            Locale("hr"), "Koje ljestvice?",
            listOf("🪜 Ljestvica", "🔺 Akord", "prirodna", "harmonijska", "melodijska", "jedna oktava", "duodecima", "dvije oktave"),
            listOf("Dur", "Mol", "Sviraj", "Mol kao", "Koliko daleko"), "U redu",
        )
        showScales(everyScaleKey)
        openScalesPicker()
        val keyWidths = mapOf(Phone(915, 411).toString() to 56.dp, Phone(800, 360).toString() to 51.dp, Phone(640, 360).toString() to 34.dp, Phone(595, 360).toString() to 29.dp)
        // The unclipped bounds are in the host's forced dp, which a conversion of pixels by the emulator's density would not be.
        fun boundsOf(matcher: SemanticsMatcher): List<DpRect> {
            val all = compose.onAllNodes(matcher, useUnmergedTree = true)
            return (0 until all.fetchSemanticsNodes().size).map { all[it].getUnclippedBoundsInRoot() }
        }
        for (words in listOf(english, croatian)) {
            for (scale in listOf(1f, 2f)) {
                compose.runOnIdle {
                    language = words.locale
                    textScale = scale
                }
                compose.waitForIdle()
                for (each in scalesPhones) {
                    on(each)
                    val case = "$each, ${words.locale.language}, text $scale"
                    val card = bounds(scalesCard("scales_picker_card").assertIsDisplayed())
                    val inner = DpRect(card.left + 3.dp, card.top + 3.dp, card.right - 3.dp, card.bottom - 3.dp)
                    fun assertInsideTheCard(what: String, box: DpRect, hang: Dp = 0.dp) = assertTrue(
                        "$case: $what $box (and $hang under it) is not inside the card's inner box $inner",
                        box.left >= inner.left - 0.5.dp && box.right <= inner.right + 0.5.dp && box.top >= inner.top - 0.5.dp && box.bottom + hang <= inner.bottom + 0.5.dp,
                    )
                    assertEquals("$case: something scrolls", 0, compose.onAllNodes(hasScrollAction()).fetchSemanticsNodes().size)
                    val title = compose.onNodeWithText(words.title).assertIsDisplayed()
                    assertWhole("$case: the title", title, textScale = scale)
                    assertInsideTheCard("the title", bounds(title))
                    // The seventeen stickers: two lines, the majors' nine over the minors' eight, each its size, all inside with their stars.
                    val stickers = boundsOf(SemanticsMatcher.keyIsDefined(ScaleStickerDrawnKey))
                    assertEquals("$case: the seventeen stickers", 17, stickers.size)
                    assertEquals("$case: two lines of stickers", 2, stickers.map { it.top.value.roundToInt() }.distinct().size)
                    stickers.forEach {
                        assertNear("$case: a sticker's width", keyWidths.getValue(each.toString()), it.right - it.left)
                        assertNear("$case: a sticker's height", 46.dp, it.bottom - it.top)
                        assertInsideTheCard("a sticker", it, hang = 4.dp)
                    }
                    val stars = boundsOf(hasTestTag("key_star"))
                    assertEquals("$case: a star on each key", 17, stars.size)
                    stars.forEach { assertInsideTheCard("a star", it) }
                    words.labels.forEach {
                        val label = compose.onNodeWithText(it, useUnmergedTree = true).assertIsDisplayed()
                        assertWhole("$case: the label \"$it\"", label, textScale = scale)
                        assertInsideTheCard("the label \"$it\"", bounds(label))
                    }
                    words.chips.forEach {
                        val chip = compose.onNodeWithText(it, useUnmergedTree = true).assertIsDisplayed()
                        assertWhole("$case: the chip \"$it\"", chip, textScale = scale)
                        assertInsideTheCard("the chip \"$it\"", bounds(chip), hang = 3.dp)
                        assertTrue("$case: the chip \"$it\" stands under the stickers", bounds(chip).top >= stickers.maxOf { sticker -> sticker.bottom })
                    }
                    // OK is the column's, low, as the notes picker's.
                    val ok = word(words.ok).assertIsDisplayed()
                    assertInside(each, "OK", ok, shadow = 8.dp)
                    assertNear("$case: OK's bottom", each.height.dp - 16.dp, bounds(ok).bottom)
                }
            }
        }
    }

    /**
     * By the bounds the screen draws, not the formula: the picker's sticker line (from its label to the last major's right edge) stands in the
     * middle of the card, and the rule and every row of chips end where the stickers end (within what the nineteen children of a line round
     * to whole pixels, half a pixel each: `rounding`, 6 dp at the 800 dp phone's 1.5 px a dp, less on a phone), on the three phones and the
     * 595 dp one, at the normal text in English and at twice it in Croatian; and the title keeps clear of the card's edge at twice the text.
     */
    @Test
    fun scales_the_pickers_line_is_centred_and_its_rule_and_chips_end_where_the_stickers_end() {
        showScales(everyScaleKey)
        openScalesPicker()
        fun sticker(): List<DpRect> {
            val all = compose.onAllNodes(SemanticsMatcher.keyIsDefined(ScaleStickerDrawnKey), useUnmergedTree = true)
            return (0 until all.fetchSemanticsNodes().size).map { all[it].getUnclippedBoundsInRoot() }
        }
        listOf(Triple(Locale.ENGLISH, 1f, listOf("🔺 Arpeggio", "melodic", "two octaves")), Triple(Locale("hr"), 2f, listOf("🔺 Akord", "melodijska", "dvije oktave"))).forEach { (locale, scale, lastChips) ->
            compose.runOnIdle {
                language = locale
                textScale = scale
            }
            compose.waitForIdle()
            for (each in scalesPhones) {
                on(each)
                val case = "$each, ${locale.language}, text $scale"
                val rounding = 10f / density
                val card = bounds(scalesCard("scales_picker_card").assertIsDisplayed())
                val majors = sticker().sortedBy { it.top.value }.take(9)
                val label = bounds(word(if (locale.language == "hr") "Dur" else "Major"))
                val left = label.left
                val right = majors.maxOf { it.right }
                assertNear("$case: the line's middle", (card.left + card.right) / 2, (left + right) / 2, rounding / 2)
                val rule = bounds(compose.onNodeWithTag("scales_picker_rule").assertIsDisplayed())
                assertNear("$case: the rule starts at the label", left, rule.left, 1.5f)
                assertNear("$case: the rule ends where the stickers do", right, rule.right, rounding)
                lastChips.forEach { chip ->
                    assertNear("$case: \"$chip\" ends where the stickers do", right, bounds(word(chip).assertIsDisplayed()).right, rounding)
                }
                // The title's row ends where the stickers do too (it is wider than the title, which shrinks into it), so the title keeps clear of the edge.
                val titleRow = bounds(compose.onNodeWithTag("scales_picker_title").assertIsDisplayed())
                assertNear("$case: the title's row ends where the stickers do", right, titleRow.right, rounding)
                val title = bounds(word(if (locale.language == "hr") "Koje ljestvice?" else "Which scales?"))
                assertTrue("$case: the title $title is inside its row $titleRow", title.right <= titleRow.right + 0.5.dp)
                assertTrue("$case: the title $title is 12 dp or more from the card's edge ${card.right}", card.right - title.right >= 12.dp)
            }
        }
    }

    /** The summary: the trophy beside the headline over the key's sticker, the dots across the foot, and the column's ⬅️, Pick and Again, in that order down it. */
    @Test
    fun scales_the_summary_sideways_has_the_trophy_the_sticker_and_again() {
        showScales(scalesSummary())
        threePhones.forEach { each ->
            on(each)
            val card = bounds(scalesCard("scales_summary_card").assertIsDisplayed())
            val trophy = bounds(compose.onNodeWithContentDescription("Right first time: 26 of 29").assertIsDisplayed())
            val headline = bounds(word("🌟 Great job!").assertIsDisplayed())
            val sticker = bounds(compose.onNodeWithTag("scale_sticker", useUnmergedTree = true).assertIsDisplayed())
            val dots = bounds(compose.onNodeWithContentDescription("Round progress, 29 of 29 notes").assertIsDisplayed())
            val key = bounds(backKey())
            val pick = bounds(scalesPick().assertIsDisplayed())
            val again = bounds(word("Again").assertIsDisplayed())
            compose.onNodeWithContentDescription("D major").assertExists()
            assertTrue("$each: the trophy $trophy is left of the headline $headline", trophy.right <= headline.left + SLACK)
            assertTrue("$each: the sticker $sticker is under the headline $headline", sticker.top >= headline.bottom - SLACK)
            assertTrue("$each: the sticker stands under the headline", abs(((sticker.left + sticker.right) / 2 - (headline.left + headline.right) / 2).value) <= 2f)
            listOf("the trophy" to trophy, "the headline" to headline, "the sticker" to sticker, "the dots" to dots).forEach { (what, box) ->
                assertTrue("$each: $what $box is inside the card $card", box.left >= card.left && box.right <= card.right && box.top >= card.top && box.bottom <= card.bottom)
            }
            assertTrue("$each: the dots $dots are under the sticker $sticker", dots.top >= sticker.bottom - SLACK)
            assertTrue("$each: the column is the key, Pick, Again", key.bottom <= pick.top && pick.bottom <= again.top)
            assertNear("$each: Again's bottom", (each.height - 16f).dp, again.bottom)
            assertInside(each, "Pick", scalesPick(), shadow = 5.dp)
            assertInside(each, "Again", word("Again"), shadow = 8.dp)
        }
        word("Again").performClick()
        assertEquals(1, playAgainRequests)
        scalesPick().performClick()
        compose.waitForIdle()
        word("Which scales?").assertIsDisplayed()
    }

    /**
     * A turn changes nothing of the game: the scales picker stays the scales one, open, and a key or a chip tapped in it goes to the
     * scales game and never to the notes' practice notes (the picker sideways was the notes' until 2026-12-03, which saved them); and the
     * staff's coming and going is told to the view model as it was, so the microphone opens once, not closed and opened on the turn.
     */
    @Test
    fun scales_a_turn_keeps_the_picker_open_and_the_microphone_as_it_was() {
        showScales()
        compose.waitForIdle()
        assertEquals("the staff is on screen as the question stands, sideways", listOf(true), scaleOnScreen)
        compose.runOnIdle { sideways = false }
        compose.waitForIdle()
        compose.runOnIdle { sideways = true }
        compose.waitForIdle()
        assertEquals("a turn and back: the microphone neither closes nor opens", listOf(true), scaleOnScreen)

        openScalesPicker()
        assertEquals("the picker takes the staff from the screen", listOf(true, false), scaleOnScreen)
        word("Which scales?").assertIsDisplayed()
        word("Which notes?").assertDoesNotExist()
        compose.onNodeWithContentDescription("C major").performClick()
        assertEquals(listOf(ScaleKey.C_MAJOR), scaleKeysToggled)

        compose.runOnIdle { sideways = false }
        compose.waitForIdle()
        word("Which scales?").assertIsDisplayed()
        word("Which notes?").assertDoesNotExist()
        compose.runOnIdle { sideways = true }
        compose.waitForIdle()
        word("Which scales?").assertIsDisplayed()
        word("Which notes?").assertDoesNotExist()
        assertEquals("under the picker the staff stays away over a turn", listOf(true, false), scaleOnScreen)

        compose.onNodeWithContentDescription("D major").performClick()
        compose.onNodeWithText("🔺 Arpeggio").performClick()
        compose.onNodeWithText("two octaves").performClick()
        assertEquals(listOf(ScaleKey.C_MAJOR, ScaleKey.D_MAJOR), scaleKeysToggled)
        assertEquals(listOf(Shape.ARPEGGIO), scalePlaysToggled)
        assertEquals(listOf(Span.TWO_OCTAVES), scaleSpansChosen)
        assertEquals("the notes' practice notes were never touched", emptyList<Int>(), toggled)

        // OK closes it, the staff is back, and a turn at that moment is still one microphone.
        word("OK").performClick()
        compose.waitForIdle()
        assertEquals(listOf(true, false, true), scaleOnScreen)
        compose.runOnIdle { sideways = false }
        compose.waitForIdle()
        assertEquals(listOf(true, false, true), scaleOnScreen)
    }

    /**
     * A turn leaves the summary as it was: the trophy, the key's sticker and Again stand on both pages, nothing was asked of the game (no
     * play again, no way back) and the staff, which the summary does not show, is not told it came on screen.
     */
    @Test
    fun scales_a_turn_keeps_the_summary() {
        showScales(scalesSummary())
        compose.waitForIdle()
        fun assertTheSummaryStands(page: String) {
            compose.onNodeWithContentDescription("Right first time: 26 of 29").assertExists("$page: the trophy")
            compose.onNodeWithTag("scale_sticker", useUnmergedTree = true).assertExists("$page: the sticker")
            word("Again").assertExists("$page: Again")
            compose.onNodeWithContentDescription("Your scale").assertDoesNotExist()
        }
        assertTheSummaryStands("sideways")
        compose.runOnIdle { sideways = false }
        compose.waitForIdle()
        assertTheSummaryStands("upright")
        compose.runOnIdle { sideways = true }
        compose.waitForIdle()
        assertTheSummaryStands("turned back")
        word("Again").assertIsDisplayed()
        assertEquals("a turn played nothing again", 0, playAgainRequests)
        assertEquals("a turn went nowhere", emptyList<String>(), closed)
        assertEquals("the staff was never on screen", listOf(false), scaleOnScreen)
    }

    /**
     * The line is a fresh composition in the other page after a turn (`AnnouncedLine`, `sayOnArrival`, as Hold's), so it goes quiet for a
     * moment and says its words again, each way: a screen reader is told where the phone's turn has put the game.
     */
    @Test
    fun scales_a_turn_says_the_line_again() {
        compose.mainClock.autoAdvance = false
        showScales()
        compose.mainClock.advanceTimeByFrame()
        val said = { compose.onNodeWithContentDescription("Play the next note", useUnmergedTree = true) }
        said().assertDoesNotExist()
        compose.mainClock.advanceTimeBy(SAY_ANEW_MS + 100)
        compose.assertAnnounced("❓ Play the next note", said = "Play the next note")
        listOf(false, true).forEach { turnedTo ->
            compose.runOnIdle { sideways = turnedTo }
            compose.waitForIdle()
            compose.mainClock.advanceTimeByFrame()
            compose.mainClock.advanceTimeByFrame()
            said().assertDoesNotExist()
            compose.assertAnnounced("❓ Play the next note", said = "Play the next note")
        }
    }

    /**
     * Six beads (the fifth key's, and the plain one that says more were chosen) are the most Pick shows, and at the 100 dp column of a
     * 360 dp tall phone they are still 12 dp and 9 dp clear of the outline either side, on the question and on the summary.
     */
    @Test
    fun scales_the_pick_button_with_six_beads_fits_the_column() {
        val six = ScaleChoice.DEFAULT.copy(keys = setOf(ScaleKey.C_MAJOR, ScaleKey.G_MAJOR, ScaleKey.D_MAJOR, ScaleKey.A_MAJOR, ScaleKey.E_MAJOR, ScaleKey.F_MAJOR))
        showScales(scalesQuestion().copy(choice = six))
        threePhones.forEach { each ->
            on(each)
            assertTheDotsFit("the scales question", 12f, 6, each, scalesPick())
        }
        compose.runOnIdle { scalesUi.value = scalesSummary().copy(choice = six) }
        compose.waitForIdle()
        threePhones.forEach { each ->
            on(each)
            assertTheDotsFit("the scales summary", 12f, 6, each, scalesPick())
        }
    }

    /**
     * The panel's feedback floor is a size in dp (`ui/CLAUDE.md`: a floor in sp doubles at the largest text and pushes the word out), and
     * Find's lines in the panel, in the narrow 124 dp the floor is for, are whole at twice the text on the three phones in Croatian.
     */
    @Test
    fun the_panels_feedback_floor_is_in_dp() {
        assertEquals(9.dp, PanelFeedbackFloor)
        assertTheFeedbackFits(Locale("hr"), 2f, "🎉 Tako je!", "🙈 Probaj opet", "👆 Povuci i pusti")
    }

    private companion object {
        const val TOLERANCE = 2f
        val SLACK = 1.dp
    }
}
