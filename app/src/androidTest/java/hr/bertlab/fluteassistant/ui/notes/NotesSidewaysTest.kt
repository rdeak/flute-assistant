// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import android.content.res.Resources
import android.view.ViewConfiguration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.compose.ui.test.hasScrollAction
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.listen.MicAccess
import hr.bertlab.fluteassistant.domain.notes.ChromaticScale
import hr.bertlab.fluteassistant.domain.notes.Flight
import hr.bertlab.fluteassistant.domain.notes.HoldLine
import hr.bertlab.fluteassistant.domain.notes.HoldPhase
import hr.bertlab.fluteassistant.domain.notes.HoldState
import hr.bertlab.fluteassistant.domain.notes.NotesGame
import hr.bertlab.fluteassistant.domain.notes.NoteProgress
import hr.bertlab.fluteassistant.domain.notes.NotesRound
import hr.bertlab.fluteassistant.domain.notes.KeyArpeggio
import hr.bertlab.fluteassistant.domain.notes.KeyScale
import hr.bertlab.fluteassistant.domain.notes.ScaleChoice
import hr.bertlab.fluteassistant.domain.notes.ScaleItems
import hr.bertlab.fluteassistant.domain.notes.ScaleKey
import hr.bertlab.fluteassistant.domain.notes.ScaleKind
import hr.bertlab.fluteassistant.domain.notes.ScaleLine
import hr.bertlab.fluteassistant.domain.notes.ScaleProgress
import hr.bertlab.fluteassistant.domain.notes.StaffNotes
import hr.bertlab.fluteassistant.domain.scales.Mode
import hr.bertlab.fluteassistant.domain.scales.Span
import hr.bertlab.fluteassistant.ui.common.BackKey
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import hr.bertlab.fluteassistant.ui.common.SidewaysGeometry
import hr.bertlab.fluteassistant.ui.common.LocaleProvider
import hr.bertlab.fluteassistant.ui.common.Phone
import hr.bertlab.fluteassistant.ui.common.SAY_ANEW_MS
import hr.bertlab.fluteassistant.ui.common.SidewaysHost
import hr.bertlab.fluteassistant.ui.common.assertAnnounced
import hr.bertlab.fluteassistant.ui.common.assertInside
import hr.bertlab.fluteassistant.ui.common.assertNear
import hr.bertlab.fluteassistant.ui.common.assertSameBounds
import hr.bertlab.fluteassistant.ui.common.assertWhole
import hr.bertlab.fluteassistant.ui.common.assertWholeWords
import hr.bertlab.fluteassistant.ui.common.bounds
import hr.bertlab.fluteassistant.ui.common.change
import hr.bertlab.fluteassistant.ui.common.height
import hr.bertlab.fluteassistant.ui.common.holdLineRes
import hr.bertlab.fluteassistant.ui.common.isNear
import hr.bertlab.fluteassistant.ui.common.layoutOf
import hr.bertlab.fluteassistant.ui.common.needsDevice
import hr.bertlab.fluteassistant.ui.common.noteLabel
import hr.bertlab.fluteassistant.ui.common.resourcesIn
import hr.bertlab.fluteassistant.ui.common.width
import hr.bertlab.fluteassistant.ui.theme.LightFluteColors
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
import androidx.compose.ui.text.TextLayoutResult
import hr.bertlab.fluteassistant.ui.APP_LOCALES
import hr.bertlab.fluteassistant.ui.common.drawnFontSize
import android.graphics.Paint
import android.graphics.Rect
import androidx.core.content.res.ResourcesCompat
import androidx.test.platform.app.InstrumentationRegistry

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

    /**
     * The tab on [initial] on [at], in [locale] at [fontScale] to begin with: the language and the text size are state ([language],
     * [textScale]), so a test goes through every language on the one composition ([speak]).
     */
    private fun show(
        initial: NotesRound,
        at: Phone = Phone(915, 411),
        locale: Locale = Locale.ENGLISH,
        fontScale: Float = 1f,
    ) {
        phone = at
        language = locale
        textScale = fontScale
        state = mutableStateOf(initial)
        compose.setContent {
            LocaleProvider(language) {
                back.Watch()
                SidewaysHost(width = phone.width, height = phone.height, fontScale = textScale, sideways = sideways) {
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

    /** A finished round with [score] notes found first time. */
    private fun over(score: Int, bestStreak: Int = 5) = asking(60).copy(
        roundOver = true,
        results = List(score) { true } + List(NotesRound.ROUND_LENGTH - score) { false },
        bestStreak = bestStreak,
        roundMillis = 83_000L,
    )

    private fun on(each: Phone) = compose.change { phone = each }

    /** The tab is shown in [locale] from now on, as a phone set to it shows it: the language is state, so the one composition changes it. */
    private fun speak(locale: Locale) = compose.change { language = locale }

    /** The scales game's tab ([scales]) is shown in [locale] from now on. */
    private fun speakScales(locale: Locale) = compose.change { scales.language = locale }

    /** A Hear round whose phrase is C4 then D4, with the first on the staff and the second asked. */
    private fun hearing() = asking(62).copy(game = NotesGame.HEAR, phrase = listOf(60, 62), placed = 1)

    private val staffDescription = "Staff, press where the note goes and let go"
    private val hearStaffDescription = "Staff, press where the next note goes and let go"

    private fun staff() = compose.onNodeWithContentDescription(staffDescription)
    private fun hearStaff() = compose.onNodeWithContentDescription(hearStaffDescription)
    private fun places() = compose.onNodeWithContentDescription("Round progress, 0 of 10 notes")
    private fun pick(name: String = "Choose notes") = compose.onNodeWithContentDescription(name)
    private fun word(text: String) = compose.onNodeWithText(text)

    /** The round ⬅️ at the head of the column: "Back to the games", and "Back to the game" on the picker, where it closes the picker. */
    private val backToGames = "Back to the games"
    private val backToGame = "Back to the game"
    private fun backKey(description: String = backToGames) = compose.onNodeWithContentDescription(description)

    /** The tiles' words in the order of [NotesGame.entries], which the pills said before the grid (and the scales game's, 2026-12-03). */
    private val tileWords = listOf("🔎 Find", "👂 Hear", "🎈 Hold", "🪜 Scales")

    private fun yourNotes() = compose.onNode(hasContentDescription("Your notes", substring = true))

    /** The dots under Pick's word, which Pick's own node swallows from the merged tree. */
    private fun dotsOfPick() = compose.onNodeWithTag("pick_dots", useUnmergedTree = true)

    /** What a card may use: it ends where the column begins, less the margin between them. */
    private fun assertInTheCard(phone: Phone, what: String, node: SemanticsNodeInteraction) {
        val cardRight = (8f + phone.cardWidth).dp + SLACK
        assertTrue("$phone: $what ends at ${bounds(node).right}, the card at $cardRight", bounds(node).right <= cardRight)
    }

    /**
     * All of [text] on its first line. A title with `maxLines = 1` counts one line however it breaks,
     * so the line's end is what shows a word pushed off it. [assertWholeWords] cannot say for a title
     * only as wide as its words, as `hasVisualOverflow` counts a box narrower than the room offered as cut.
     */
    private fun assertOneWholeLine(phone: Phone, text: String) =
        assertEquals("$phone: \"$text\" is broken", text.length, compose.layoutOf(text).getLineEnd(0))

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
     * Hear's prompt in the panel, in every language of the app, on the phones that have the least room: its words whole (broken
     * only between words), inside the panel's 8 to 132 dp and left of the staff, at [fontScale] times the text.
     */
    private fun assertTheHearPromptIsWhole(fontScale: Float = 1f) {
        show(hearing(), fontScale = fontScale)
        inEveryLanguage(this::speak) { _, resources ->
            val prompt = resources.getString(R.string.hear_prompt)
            val staffName = resources.getString(R.string.staff_description_hear)
            listOf(Phone(915, 411), Phone(640, 360)).forEach { each ->
                on(each)
                val node = word(prompt).assertIsDisplayed()
                compose.assertWholeWords(each, prompt)
                assertInside(each, "\"$prompt\"", node)
                val b = bounds(node)
                assertTrue("$each: \"$prompt\" starts at ${b.left}, the panel at 8", b.left >= 8.dp - SLACK)
                assertTrue("$each: \"$prompt\" ends at ${b.right}, the panel at 132", b.right <= 132.dp + SLACK)
                val staffLeft = bounds(compose.onNodeWithContentDescription(staffName)).left
                assertTrue("$each: \"$prompt\" ends at ${b.right}, the staff starts at $staffLeft", b.right <= staffLeft)
            }
        }
    }

    @Test
    fun the_hear_prompt_is_whole_in_the_panel_in_every_language() = assertTheHearPromptIsWhole()

    @Test
    fun the_hear_prompt_is_whole_in_the_panel_in_every_language_at_twice_the_text() = assertTheHearPromptIsWhole(fontScale = 2f)

    @Test
    fun the_hear_prompt_is_whole_in_the_panel_in_every_language_at_large_text() = assertTheHearPromptIsWhole(fontScale = 1.5f)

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
                compose.assertWholeWords(each, headline)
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
     * more at the 800 wide phone's density, [density]).
     */
    private fun rowOfDots(count: Int, size: Float, density: Float = this.density): Float =
        (count * (size * density).roundToInt() + (count - 1) * (SidewaysGeometry.PICK_DOT_GAP * density).roundToInt()) / density

    /**
     * Pick's dots on each phone, [count] of [size] dp. The Row's bounds are capped by its
     * constraints, so its width being the dots and their gaps (and not less) is what shows that no
     * dot was squeezed. And it keeps its distance from Pick's outline: 9 dp either side, less the
     * pixels the rounding above can add to a row, 3.25 either side for seven dots, and a half for
     * the edges themselves.
     */
    private fun assertTheDotsFit(what: String, size: Float, count: Int, each: Phone) {
        val dots = bounds(dotsOfPick())
        val pick = bounds(pick())
        assertNear("$each, $what: the dots' width", rowOfDots(count, size, density).dp, width(dotsOfPick()), tolerance = 1f)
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

    /**
     * All fifteen notes in fixed do on the 100 dp column: seven beads of 10 dp, "Sol" among them, stand 9 dp inside Pick either side
     * (2026-12-17, four more languages: at a 6 dp label floor "Sol" widened its bead and the row ran about a dp over).
     */
    private fun assertSevenSpanishDotsInsidePick(fontScale: Float) {
        show(allFifteen(asking(60)), at = Phone(640, 360), locale = Locale.forLanguageTag("es"), fontScale = fontScale)
        for (each in listOf(Phone(640, 360), Phone(800, 360))) {
            on(each)
            val dots = bounds(dotsOfPick())
            val pick = bounds(pick("Elegir notas"))
            val least = 9f - 4f / density
            assertNear("$each: a dot's height", 10.dp, height(dotsOfPick()), tolerance = 1f)
            assertTrue("$each: the dots start ${(dots.left - pick.left).value} dp inside Pick", (dots.left - pick.left).value >= least)
            assertTrue("$each: the dots end ${(pick.right - dots.right).value} dp inside Pick", (pick.right - dots.right).value >= least)
        }
    }

    @Test
    fun seven_spanish_dots_stay_inside_pick_on_the_100_dp_column() = assertSevenSpanishDotsInsidePick(1f)

    @Test
    fun seven_spanish_dots_stay_inside_pick_on_the_100_dp_column_at_twice_the_text() = assertSevenSpanishDotsInsidePick(2f)

    /** Hold's balloon on its side holds its name inside it in fixed do, on the least phone too. */
    @Test
    fun on_its_side_a_balloons_name_stands_inside_it() {
        language = Locale.forLanguageTag("es")
        showHold(balloon(), at = Phone(640, 360))
        for (scale in listOf(1f, 2f)) for (each in listOf(Phone(640, 360), Phone(915, 411))) for (midi in listOf(67, 79)) {
            on(each)
            compose.runOnIdle {
                textScale = scale
                hold.value = HoldUiState(balloon().copy(midi = midi))
            }
            compose.waitForIdle()
            val name = compose.onNode(SemanticsMatcher.keyIsDefined(BalloonNameKey)).fetchSemanticsNode().config[BalloonNameKey]
            assertBalloonNameInside("$each ${scale}x $midi", name)
        }
    }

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
     * Pick's word keeps its distance from the outline in every language of the app: its box ends at least 6 dp inside Pick's right
     * edge, less a pixel for the rounding of the padding, and it is not cut short or split. Croatian's "Odaberi" was the word that crowded it, before the other four languages.
     */
    private fun assertTheWordClearsTheOutline(fontScale: Float) {
        show(asking(60), fontScale = fontScale)
        inEveryLanguage(this::speak) { _, resources ->
            val choose = resources.getString(R.string.choose_notes)
            val pickWord = resources.getString(R.string.pick_notes)
            listOf(Phone(640, 360), Phone(800, 360)).forEach { each ->
                on(each)
                val pick = bounds(compose.onNodeWithContentDescription(choose).assertIsDisplayed())
                val word = bounds(compose.onNodeWithText(pickWord, useUnmergedTree = true))
                val room = (pick.right - word.right).value
                val least = 6f - 1f / density
                assertTrue("$each at $fontScale x: \"$pickWord\" ends $room dp inside Pick, the least is $least", room >= least)
                compose.assertWholeWords(each, pickWord)
            }
        }
    }

    @Test
    fun picks_word_clears_the_outline_in_every_language() = assertTheWordClearsTheOutline(1f)

    @Test
    fun picks_word_clears_the_outline_in_every_language_at_large_text() = assertTheWordClearsTheOutline(1.5f)

    /**
     * At the largest text the word used to wrap in the 100 dp column: its floor was 9 sp, which doubles
     * with the text and was wider than the room the backpack leaves. The floor is 9 dp now, so the
     * word is whole as well as clear of the outline.
     */
    @Test
    fun picks_word_clears_the_outline_in_every_language_at_the_largest_text() = assertTheWordClearsTheOutline(2f)

    /** The feedback line in each of its three states, whole and in the panel, on each phone, in every language of the app. */
    private fun assertTheFeedbackFits(fontScale: Float) {
        show(asking(60), fontScale = fontScale)
        inEveryLanguage(this::speak) { _, resources ->
            val correct = resources.getString(R.string.notes_correct)
            val wrong = resources.getString(R.string.notes_wrong)
            val placing = resources.getString(R.string.notes_placing)
            val staffName = resources.getString(R.string.staff_description)
            listOf(Phone(915, 411), Phone(800, 360), Phone(640, 360)).forEach { each ->
                on(each)
                val staffNode = compose.onNodeWithContentDescription(staffName)
                val bubble = word(noteLabel(resources, 60))
                fun assertInThePanel(line: String) {
                    val node = word(line).assertIsDisplayed()
                    compose.assertWholeWords(each, line)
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
    }

    @Test
    fun the_feedback_lines_fit_the_panel_in_every_language() = assertTheFeedbackFits(1f)

    @Test
    fun the_feedback_lines_fit_the_panel_in_every_language_at_large_text() = assertTheFeedbackFits(1.5f)

    /** The four headlines, each by its score, whole and inside the card, on each phone, in every language of the app. */
    private fun assertTheHeadlinesFit(fontScale: Float) {
        show(over(10), fontScale = fontScale)
        val headlines = mapOf(10 to R.string.round_amazing, 7 to R.string.round_great, 4 to R.string.round_good, 0 to R.string.round_keep_going)
        inEveryLanguage(this::speak) { _, resources ->
            listOf(Phone(915, 411), Phone(800, 360), Phone(640, 360)).forEach { each ->
                on(each)
                headlines.forEach { (score, res) ->
                    val headline = resources.getString(res)
                    compose.runOnIdle { state.value = over(score) }
                    compose.waitForIdle()
                    val node = word(headline).assertIsDisplayed()
                    compose.assertWholeWords(each, headline)
                    assertInside(each, "\"$headline\"", node)
                    assertInTheCard(each, "\"$headline\"", node)
                    // The trophy, which says the score to a screen reader, stays in the card whatever the headline took.
                    val label = resources.getString(R.string.summary_stars, score, 10)
                    val trophy = compose.onNodeWithContentDescription(label).assertIsDisplayed()
                    assertInside(each, "$each: the trophy", trophy)
                    assertInTheCard(each, "the trophy", trophy)
                }
            }
        }
    }

    @Test
    fun the_headlines_fit_in_every_language() = assertTheHeadlinesFit(1f)

    @Test
    fun the_headlines_fit_in_every_language_at_large_text() = assertTheHeadlinesFit(1.5f)

    @Test
    fun the_headlines_fit_in_every_language_at_the_largest_text() = assertTheHeadlinesFit(2f)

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

    /** The buttons and the picker's title whole, inside Pick and the card, on each phone, at [fontScale] times the text, in every language of the app. */
    private fun assertTheButtonsFit(fontScale: Float) {
        show(asking(60), fontScale = fontScale)
        // A language that missed with the picker open leaves it open: OK closes it, so the next language starts on the closed tab.
        val closePick: (Resources) -> Unit = { resources -> word(resources.getString(R.string.choose_notes_done)).performClick() }
        inEveryLanguage(this::speak, recover = closePick) { _, resources ->
            val choose = resources.getString(R.string.choose_notes)
            val pickWord = resources.getString(R.string.pick_notes)
            val title = resources.getString(R.string.choose_notes_title)
            val sound = resources.getString(R.string.note_sound)
            val ok = resources.getString(R.string.choose_notes_done)
            val again = resources.getString(R.string.play_again)
            // C6, B4 and C4 as English writes them, in the language's own names.
            val keys = listOf(84, 71, 60).map { noteLabel(resources, it) }
            listOf(Phone(915, 411), Phone(800, 360), Phone(640, 360)).forEach { each ->
                on(each)
                compose.runOnIdle { state.value = asking(60) }
                compose.waitForIdle()
                val pick = compose.onNodeWithContentDescription(choose).assertIsDisplayed()
                compose.assertWholeWords(each, pickWord)
                assertInside(each, "Pick", pick, shadow = 5.dp)
                assertInside(each, "the dots", dotsOfPick().assertIsDisplayed())
                assertTrue("$each: the dots are inside Pick", bounds(dotsOfPick()).right <= bounds(pick).right)
            }
            compose.onNodeWithContentDescription(choose).performClick()
            compose.waitForIdle()
            listOf(Phone(915, 411), Phone(800, 360), Phone(640, 360)).forEach { each ->
                on(each)
                val titleNode = word(title).assertIsDisplayed()
                assertInside(each, "the title", titleNode)
                assertOneWholeLine(each, title)
                assertInTheCardsHeight(each, "the title", titleNode)
                assertInside(each, "Sound", word(sound).assertIsDisplayed())
                compose.assertWholeWords(each, sound)
                word(sound).assertIsOn()
                assertInside(each, "OK", word(ok).assertIsDisplayed(), shadow = 8.dp)
                compose.assertWholeWords(each, ok)
                // The top row, the one the bottom row's default notes are in, and the bottom row: the title must not take the rows' height.
                keys.forEach {
                    val key = word(it).assertIsDisplayed()
                    assertInside(each, "the key $it", key, shadow = 4.dp)
                    assertInTheCardsHeight(each, "the key $it", key, shadow = 4.dp)
                }
            }
            word(ok).performClick()
            compose.runOnIdle { state.value = over(8) }
            listOf(Phone(915, 411), Phone(800, 360), Phone(640, 360)).forEach { each ->
                on(each)
                assertInside(each, "Pick", compose.onNodeWithContentDescription(choose).assertIsDisplayed(), shadow = 5.dp)
                compose.assertWholeWords(each, pickWord)
                assertInside(each, "Again", word(again).assertIsDisplayed(), shadow = 8.dp)
                compose.assertWholeWords(each, again)
            }
        }
    }

    @Test
    fun the_buttons_fit_in_every_language_at_large_text() = assertTheButtonsFit(1.5f)

    /** "Which notes?" fits on one line here even without its `autoSize`, which stays as a guard for a longer title or a wider font. */
    @Test
    fun the_buttons_fit_in_every_language_at_the_largest_text() = assertTheButtonsFit(2f)

    /**
     * The picker's backpack is a picture, in dp (`SidewaysPickerTitle`, one title for both pickers since 2026-12-19: this one was
     * 32 sp until then and doubled at the largest text): as large at twice the text as at the normal one.
     */
    @Test
    fun the_pickers_backpack_does_not_grow_with_the_text() {
        show(asking(60))
        openPicker()
        val backpack = { bounds(compose.onNodeWithTag(PICKER_TITLE_EMOJI_TAG, useUnmergedTree = true)) }
        val normal = backpack()
        compose.change { textScale = 2f }
        val largest = backpack()
        assertNear("the backpack's height at twice the text", normal.bottom - normal.top, largest.bottom - largest.top)
        assertNear("the backpack's width at twice the text", normal.right - normal.left, largest.right - largest.left)
    }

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
        hold = mutableStateOf(HoldUiState(round))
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
                        microphone = MicAccess(granted = permissionGranted),
                    )
                }
            }
        }
    }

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

    /** Every tile's word, whole on one line and inside its tile, on the three phones, at [fontScale] times the text, in every language of the app. */
    private fun assertTheTileWordsAreWhole(fontScale: Float) {
        show(grid(), fontScale = fontScale)
        inEveryLanguage(this::speak) { _, resources ->
            val words = listOf(R.string.find_note, R.string.hear_game, R.string.hold_game, R.string.scales_game).map { resources.getString(it) }
            threePhones.forEach { each ->
                on(each)
                words.forEach { text ->
                    val layout = compose.layoutOf(text)
                    assertEquals("$each at $fontScale: \"$text\" is ${layout.lineCount} lines", 1, layout.lineCount)
                    assertFalse("$each at $fontScale: \"$text\" is cut short", layout.isLineEllipsized(0))
                    assertTrue("$each at $fontScale: \"$text\" is wider than its room", layout.multiParagraph.maxIntrinsicWidth <= layout.size.width + 1)
                    val tile = bounds(word(text))
                    val box = bounds(compose.onNodeWithText(text, useUnmergedTree = true))
                    assertTrue("$each at $fontScale: \"$text\" ($box) is not inside its tile ($tile)", box.left >= tile.left && box.right <= tile.right && box.bottom <= tile.bottom)
                }
            }
        }
    }

    @Test
    fun sideways_the_tile_words_keep_whole_in_every_language() = assertTheTileWordsAreWhole(1f)

    @Test
    fun sideways_the_tile_words_keep_whole_in_every_language_at_large_text() = assertTheTileWordsAreWhole(1.5f)

    @Test
    fun sideways_the_tile_words_keep_whole_in_every_language_at_twice_the_text() = assertTheTileWordsAreWhole(2f)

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

    /**
     * Every line Hold can say stays whole beside the balloon on the least phone, in every language of the app (which line is the longest
     * differs by language: English "Maybe out of air? Big breath first", Croatian "Možda nema zraka? Udahni" and "Odsviraj jedan dug, čist
     * ton"): inside the card, and right of the balloon.
     */
    @Test
    fun holds_every_line_stays_whole_beside_the_balloon_in_every_language() {
        showHold(balloon(), at = Phone(640, 360))
        inEveryLanguage(this::speak) { _, resources ->
            HoldLine.entries.forEach { line ->
                compose.runOnIdle { hold.value = hold.value.copy(round = balloon().copy(line = line)) }
                compose.waitForIdle()
                val words = resources.getString(holdLineRes(line))
                compose.assertWholeWords(Phone(640, 360), words)
                assertInTheCard(Phone(640, 360), "the line \"$words\"", word(words))
                assertTrue("the line \"$words\" right of the balloon", bounds(word(words)).left >= bounds(holdStage()).right)
            }
        }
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

    // ---- The scales game (2026-12-03): the question, Pick and the summary on their side; Pick's own levels are
    // `ScalesPickSidewaysTest`'s (2026-12-04) ----
    // The sizes were drawn at 915 x 411, 800 x 360 and 640 x 360 and settled at the gate: the staff beside the words where the
    // card is 567 dp or more inside (915, 800) and over them below (640), the dots across the card's foot.

    /** The tab on the scales game on its side, and the steps the scales tests take there (shared with `ScalesPickSidewaysTest`). */
    private val scales = ScalesOnItsSide(compose)

    @Test
    fun scales_the_back_key_heads_the_column_on_all_three_screens() {
        scales.show()
        threePhones.forEach { each ->
            scales.on(each)
            assertTheKeyHeads("the scales question", each)
        }
        scales.openPicker()
        threePhones.forEach { each ->
            scales.on(each)
            assertTheKeyHeads("the scales picker's four pictures", each, description = backToGame)
        }
        compose.onNodeWithTag(scales.tileTag(ScaleKind.SEVENTH)).performClick()
        scales.letPickSettle()
        threePhones.forEach { each ->
            scales.on(each)
            assertTheKeyHeads("the scales picker's page", each, description = "Back to the pictures")
        }
        scales.pressOk()
        scales.pressOk()
        compose.runOnIdle { scales.ui.value = scales.summary() }
        compose.waitForIdle()
        threePhones.forEach { each ->
            scales.on(each)
            assertTheKeyHeads("the scales summary", each)
        }
        // And the key goes back to the grid from the question and the summary, as on every game.
        backKey().performClick()
        assertEquals(listOf("back_key"), scales.closed)
    }

    @Test
    fun scales_nothing_scrolls_at_360_tall() {
        scales.show(scales.everyScaleKey)
        val small = listOf(Phone(640, 360), Phone(800, 360))
        fun assertNoScroll(screen: String) = small.forEach { each ->
            scales.on(each)
            assertEquals("$each, $screen: something scrolls", 0, compose.onAllNodes(hasScrollAction()).fetchSemanticsNodes().size)
        }
        assertNoScroll("the question")
        scales.openPicker()
        assertNoScroll("the four pictures")
        for (kind in ScaleKind.entries) {
            compose.onNodeWithTag(scales.tileTag(kind)).performClick()
            scales.letPickSettle()
            assertNoScroll("the page $kind")
            scales.pressOk()
        }
        scales.pressOk()
        compose.runOnIdle { scales.ui.value = scales.summary() }
        compose.waitForIdle()
        assertNoScroll("the summary")
    }

    /** The card is the page's: from the rail (8 dp margin) to the column (8 dp from it), the page's height less its margins, on all three screens. */
    @Test
    fun scales_the_staff_card_runs_from_the_rail_to_the_column() {
        scales.show()
        fun assertTheCardRunsFromTheRailToTheColumn(each: Phone, screen: String, tag: String) {
            val card = bounds(scales.card(tag).assertIsDisplayed())
            assertNear("$each, $screen: the card's left is the margin", 8.dp, card.left)
            assertNear("$each, $screen: the card's top is the margin", 8.dp, card.top)
            assertNear("$each, $screen: the card's right", (8f + each.cardWidth).dp, card.right)
            assertNear("$each, $screen: the card's bottom", (each.height - 8f).dp, card.bottom)
            val columnLeft = (each.contentWidth - 8f - each.column).dp
            assertNear("$each, $screen: 8 dp between the card and the column", columnLeft, card.right + 8.dp)
        }
        threePhones.forEach { each ->
            scales.on(each)
            assertTheCardRunsFromTheRailToTheColumn(each, "the question", "scales_card")
        }
        scales.openPicker()
        threePhones.forEach { each ->
            scales.on(each)
            assertTheCardRunsFromTheRailToTheColumn(each, "the picker", "scales_picker_card")
        }
        word("OK").performClick()
        compose.runOnIdle { scales.ui.value = scales.summary() }
        compose.waitForIdle()
        threePhones.forEach { each ->
            scales.on(each)
            assertTheCardRunsFromTheRailToTheColumn(each, "the summary", "scales_summary_card")
        }
    }

    /**
     * The staff is beside the line and the name on the two wider phones and over them on the 640 dp one, where beside it would
     * have one column of notes (the gate's pictures): upright shows 4 notes beside the slot under two signs at 411 dp and 3 at 360
     * (since 2026-12-08, the staff at 16 dp; 5 and 4 at 10 dp). The dots stand across the card's foot, centred, under both.
     */
    @Test
    fun scales_the_staff_is_beside_the_words_on_the_wide_phones_and_over_them_on_the_narrow_one() {
        scales.show()
        listOf(
            Triple(Phone(915, 411), false, 4), Triple(Phone(800, 360), false, 4), Triple(Phone(640, 360), true, 5), Triple(Phone(595, 360), true, 4),
        ).forEach { (each, over, columns) ->
            scales.on(each)
            val card = bounds(scales.card().assertIsDisplayed())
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
                assertNear("$each: the staff's width", 346.dp, staff.right - staff.left)
            }
            assertEquals("$each: notes beside the slot", columns, scales.staffDrawn().heads.size)
            assertInTheCard(each, "the name", compose.onNodeWithTag("scale_hero_pill", useUnmergedTree = true))
            // The dots across the foot: centred in the card, under the staff, inside the card.
            assertNear("$each: the dots are centred", (card.left + card.right) / 2, (dots.left + dots.right) / 2)
            assertTrue("$each: the dots $dots are under the staff $staff", staff.bottom <= dots.top + SLACK)
            assertTrue("$each: the dots $dots are inside the card $card", dots.bottom <= card.bottom && dots.left >= card.left && dots.right <= card.right)
        }
    }

    /** The name is the button on its side too (2026-12-04): beside the line or under it, a tap takes the thing one step further. */
    @Test
    fun scales_the_name_button_goes_further_on_every_phone() {
        scales.show()
        scales.phones.forEachIndexed { index, each ->
            scales.on(each)
            val button = compose.onNodeWithTag("scale_hero_pill").assertIsDisplayed()
            button.assert(SemanticsMatcher("its click is named Go further") { it.config[SemanticsActions.OnClick].label == "Go further" })
            button.performClick()
            assertEquals("$each", index + 1, scales.furthers)
        }
    }

    /**
     * Every line of [nameButtonLines] (every second line a seventh can have, since 2026-12-07, and the other kinds' longest titles) whole on
     * every phone on its side, the stacked 640 and 595 dp ones the tightest (the button 205 dp wide there), in every language of the app
     * at the text's size and at twice it, inside the button and clear of its bars, and the bars and words clear of the rounded ends' outline.
     *
     * The words are held 2 dp from the outline at their box's middle height, not 1 dp at their letters' top and foot as upright
     * (2026-12-08): that middle height cannot see the letters' foot, where the curve is nearer. A line that shrinks to its room ends at the
     * button's end room whatever the button's width. Measured at the letters' foot (where each line ends, its advance), with the end room
     * of 13 dp the fullest lines here keep "dominantni, jedna oktava" 0.83 dp clear of the outline's inner edge at 595 x 360, "dominantni,
     * dvije oktave" 3.24 at 640 x 360, and every other line 4.5 dp or more (the ink about 0.6 dp more); with the end room of 11 they stood
     * past it at 640 x 360 ("dominantni, dvije oktave" by 1.39 dp), and the stacked name made 4 dp wider did not help, so it kept its width.
     */
    @Test
    fun scales_the_name_buttons_longest_lines_are_whole_on_every_phone() {
        scales.show(nameButtonLinesIn(Locale.ENGLISH).first().first)
        inEveryLanguage(this::speakScales) { locale, _ ->
            val cases = nameButtonLinesIn(locale)
            for (scale in listOf(1f, 2f)) {
                compose.runOnIdle { scales.textScale = scale }
                for (each in scales.phones) {
                    scales.on(each)
                    for ((shown, title, second) in cases) {
                        compose.runOnIdle { scales.ui.value = shown }
                        compose.waitForIdle()
                        val case = "$each, ${locale.language}, $scale times the text, \"$second\""
                        val face = bounds(compose.onNodeWithTag("scale_hero_pill").assertIsDisplayed())
                        val bars = bounds(compose.onNode(SemanticsMatcher.keyIsDefined(RangeBarsDrawnKey), useUnmergedTree = true))
                        assertClearOfTheRoundEnds(case, face, bars, listOf(title, second).map { compose.onNodeWithText(it, useUnmergedTree = true) }, atTheLetters = false)
                        listOf(title, second).forEach { word ->
                            val node = compose.onNodeWithText(word, useUnmergedTree = true)
                            assertWhole("$case: \"$word\"", node, textScale = scale)
                            val box = bounds(node)
                            assertTrue("$case: \"$word\" $box stands inside the button $face", box.top >= face.top && box.bottom <= face.bottom + 0.5.dp && box.right <= face.right)
                        }
                        val words = bounds(compose.onNodeWithText(second, useUnmergedTree = true))
                        assertTrue("$case: the bars $bars clear \"$second\" $words", bars.right <= words.left)
                    }
                }
            }
        }
    }

    /**
     * A chromatic round over two octaves has 49 dots (2026-12-04, spec `2026-12-04-scales-lighter-pick-design.md`, "The new kinds in a
     * round"): across the card's foot they stand [ScalesSidewaysGeometry.FOOT_SIDE] clear of the card's inside either side, so the first
     * and the last stand clear of its round corners, and as the 780 dp they would be at 12 dp a dot and 4 apart (since 2026-12-08, spec
     * `2026-12-08-scales-bigger-staff-and-pick-tray-design.md`, "The dots") is more than the room of any of the four phones, the row is
     * as wide as the room on each, closer and smaller (7 dp at 640 x 360, a little less at the cutout's 595 dp). The node is as wide as
     * the row is drawn (a layout cuts a row that is too wide short and leaves the dots where they were drawn), and the row stays centred.
     */
    @Test
    fun scales_the_dots_of_a_chromatic_round_fill_the_foot_clear_of_the_corners() {
        scales.show(scalesUiState(item = ChromaticScale.FROM_G, span = Span.TWO_OCTAVES, played = 24))
        val widest = ScaleStaffGeometry.fullWidth(49)
        scales.phones.forEach { each ->
            scales.on(each)
            val card = bounds(scales.card().assertIsDisplayed())
            val row = compose.onNodeWithContentDescription("Round progress, 24 of 49 notes").assertIsDisplayed()
            val dots = bounds(row)
            val look = compose.onNode(SemanticsMatcher.keyIsDefined(ScaleDotsLookKey)).fetchSemanticsNode().config[ScaleDotsLookKey]
            val drawn = ScaleStaffGeometry.dotsWidth(49, look)
            assertNear("$each: the row drawn is the node's width", drawn.dp, dots.right - dots.left, 1f)
            // The card's inside as the screen measures it: the card less its outline, which a layout rounds to whole pixels. It is not
            // the geometry's (426 dp at 640 x 360, a room of 394): the host fits the tab to the window by scaling the density (1.9375 px
            // a dp there), and the layout rounds each 8 dp margin (15.5 px), the 100 dp column (193.75) and the 3 dp outline (5.81) to
            // whole pixels, so the card is 835 px, 430.97 dp and not 432, its inside 424.77 dp and the room 392.77. The geometry's numbers
            // are right where a dp is a whole number of pixels.
            val outline = with(Density(scales.density)) { OutlineWidth.roundToPx().toDp() }
            val room = ScalesSidewaysGeometry.dotsRoom((card.right - card.left - outline * 2).value)
            assertTrue("$each: the 49 dots at their most, $widest dp, are over the room $room", widest > room)
            assertEquals("$each: the row drawn is as wide as the room", room, drawn, 0.01f)
            assertTrue("$each: a dot of ${look.size} dp is not under 4", look.size >= 4f)
            assertNear("$each: the dots are centred", (card.left + card.right) / 2, (dots.left + dots.right) / 2)
            val clear = ScalesSidewaysGeometry.FOOT_SIDE.dp + OutlineWidth
            assertTrue("$each: the dots $dots stand ${ScalesSidewaysGeometry.FOOT_SIDE} dp in from the card's inside $card", dots.left >= card.left + clear - SLACK && dots.right <= card.right - clear + SLACK)
            assertTrue("$each: the dots $dots are inside the card's height $card", dots.top >= card.top && dots.bottom <= card.bottom)
        }
    }

    /** Whole, and inside the card, and clear of the staff and of each other: every screen's words at twice the text, in every language of the app, on the three phones and the cutout's 595 dp one. */
    @Test
    fun scales_line_and_name_whole_on_every_phone_in_every_language_at_twice_the_text() {
        class Words(
            val locale: Locale, val lines: List<String>, val title: String, val range: String, val headlines: List<String>,
            val shortTitle: String, val shortRange: String,
        )
        val key = ScaleKey.F_SHARP_MINOR
        fun round(played: Int = 3, misses: Int = 0, over: Boolean = false) = scalesUiState(
            key = key, mode = Mode.HARMONIC_MINOR, span = Span.TWO_OCTAVES, played = played, misses = misses, missCount = misses, over = over,
        )
        val states = listOf(round(0), round(3), round(3, 1), round(3, 2), round(3, over = true))
        // F♯ minor, harmonic, over two octaves: the line of each state, the longest title and range, the four headlines, and G major's short ones.
        fun wordsOf(locale: Locale): Words {
            val resources = resourcesIn(locale)
            val tonic = KeyScale(key)
            val g = KeyScale(ScaleKey.G_MAJOR)
            return Words(
                locale, states.map { scaleLineIn(resources, it) },
                scaleTitle(resources, tonic, Mode.HARMONIC_MINOR), scaleRangeWords(resources, tonic, Span.TWO_OCTAVES),
                listOf(R.string.round_amazing, R.string.round_great, R.string.round_good, R.string.round_keep_going).map { resources.getString(it) },
                scaleTitle(resources, g), scaleRangeWords(resources, g, Span.OCTAVE),
            )
        }
        scales.textScale = 2f
        scales.show(states.first())
        inEveryLanguage(this::speakScales) { locale, _ ->
            val words = wordsOf(locale)
            for (each in scales.phones) {
                scales.on(each)
                val case = "$each, ${words.locale.language}, twice the text"
                states.zip(words.lines).forEachIndexed { index, (shown, line) ->
                    compose.runOnIdle { scales.ui.value = shown }
                    compose.waitForIdle()
                    val card = bounds(scales.card().assertIsDisplayed())
                    val lineNode = compose.onNodeWithText(line, useUnmergedTree = true).assertIsDisplayed()
                    assertWhole("$case: line $index", lineNode, textScale = 2f)
                    // Shrunk to fit is whole too, so the size is looked at: no line is set smaller than 25 dp (a line is 1.2 of its font), the 12 dp floor
                    // a box too short for it would shrink it to (the smallest line here, on the 595 dp phone in Croatian, is set at about the bar).
                    val set = compose.layoutOf(line).let { layout -> with(layout.layoutInput.density) { (layout.getLineBottom(0) - layout.getLineTop(0)).toDp() } }
                    assertTrue("$case: \"$line\" is set only $set a line", set >= 30.dp)
                    val box = bounds(lineNode)
                    assertTrue("$case: \"$line\" $box is inside the card $card", box.left >= card.left && box.right <= card.right && box.top >= card.top && box.bottom <= card.bottom)
                    val staff = bounds(compose.onNodeWithTag("scales_staff"))
                    assertTrue("$case: \"$line\" $box clears the staff $staff", box.left >= staff.right - SLACK || box.top >= staff.bottom - SLACK)
                    // The name's place: its button, or after a second miss the fingering, never both, inside the card and clear of the line.
                    val pill = compose.onNodeWithTag("scale_hero_pill", useUnmergedTree = true)
                    val fingering = compose.onNodeWithTag("scale_fingering", useUnmergedTree = true)
                    val place = if (shown.round.revealed) {
                        pill.assertDoesNotExist()
                        bounds(fingering.assertIsDisplayed()).also { assertTrue("$case: the fingering $it is narrower than the tuner's 205 dp", it.right - it.left >= 204.dp) }
                    } else {
                        fingering.assertDoesNotExist()
                        bounds(pill.assertIsDisplayed())
                    }
                    assertTrue("$case: the name's place $place is inside the card $card", place.left >= card.left && place.right <= card.right && place.top >= card.top && place.bottom <= card.bottom)
                    assertTrue("$case: the line $box clears the name's place $place", box.right <= place.left + SLACK || box.bottom <= place.top + SLACK)
                    if (shown.round.line == ScaleLine.START) {
                        // Both words stand whole inside the button, as upright's do.
                        listOf(words.title, words.range).forEach { word ->
                            val node = compose.onNodeWithText(word, useUnmergedTree = true)
                            assertWhole("$case: \"$word\"", node, textScale = 2f)
                            val wordBox = bounds(node)
                            assertTrue("$case: \"$word\" $wordBox stands inside the button $place", wordBox.top >= place.top && wordBox.bottom <= place.bottom + 0.5.dp)
                        }
                    }
                }
                // The shortest title has the room to grow, so it is the button's height that holds it.
                compose.runOnIdle { scales.ui.value = scalesUiState() }
                compose.waitForIdle()
                val pill = bounds(compose.onNodeWithTag("scale_hero_pill", useUnmergedTree = true))
                listOf(words.shortTitle, words.shortRange).forEach { word ->
                    val node = compose.onNodeWithText(word, useUnmergedTree = true)
                    assertWhole("$case: \"$word\"", node, textScale = 2f)
                    assertTrue("$case: \"$word\" ${bounds(node)} stands inside the button $pill", bounds(node).top >= pill.top && bounds(node).bottom <= pill.bottom + 0.5.dp)
                }
                listOf(15, 11, 7, 2).zip(words.headlines).forEach { (score, headline) ->
                    compose.runOnIdle {
                        // One octave: 15 notes, so a score of 15 is a perfect round and 11, 7 and 2 are the other three headlines.
                        scales.ui.value = scalesUiState(key = key, mode = Mode.HARMONIC_MINOR, over = true, summaryUp = true, firstTries = score)
                    }
                    compose.waitForIdle()
                    val card = bounds(scales.card("scales_summary_card").assertIsDisplayed())
                    val node = compose.onNodeWithText(headline, useUnmergedTree = true).assertIsDisplayed()
                    assertWhole("$case: headline", node, textScale = 2f)
                    val box = bounds(node)
                    assertTrue("$case: \"$headline\" $box is inside the card $card", box.left >= card.left && box.right <= card.right && box.top >= card.top && box.bottom <= card.bottom)
                }
                compose.runOnIdle { scales.ui.value = states.first() }
                compose.waitForIdle()
            }
        }
    }

    /** The summary: the trophy beside the headline over the key's sticker, the dots across the foot, and the column's ⬅️, Pick and Again, in that order down it. */
    @Test
    fun scales_the_summary_sideways_has_the_trophy_the_sticker_and_again() {
        scales.show(scales.summary())
        threePhones.forEach { each ->
            scales.on(each)
            val card = bounds(scales.card("scales_summary_card").assertIsDisplayed())
            val trophy = bounds(compose.onNodeWithContentDescription("Right first time: 26 of 29").assertIsDisplayed())
            val headline = bounds(word("🌟 Great job!").assertIsDisplayed())
            val sticker = bounds(compose.onNodeWithTag("scale_sticker", useUnmergedTree = true).assertIsDisplayed())
            val dots = bounds(compose.onNodeWithContentDescription("Round progress, 29 of 29 notes").assertIsDisplayed())
            val key = bounds(backKey())
            val pick = bounds(scales.pick().assertIsDisplayed())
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
            assertInside(each, "Pick", scales.pick(), shadow = 5.dp)
            assertInside(each, "Again", word("Again"), shadow = 8.dp)
        }
        word("Again").performClick()
        assertEquals(1, scales.playAgainRequests)
        scales.pick().performClick()
        compose.waitForIdle()
        word(scales.picturesTitle).assertIsDisplayed()
    }

    /**
     * A turn changes nothing of the game: the scales picker stays the scales one, open, and a key or a chip tapped in it goes to the
     * scales game and never to the notes' practice notes (the picker sideways was the notes' until 2026-12-03, which saved them); and the
     * staff's coming and going is told to the view model as it was, so the microphone opens once, not closed and opened on the turn.
     */
    @Test
    fun scales_a_turn_keeps_the_picker_open_and_the_microphone_as_it_was() {
        scales.show()
        compose.waitForIdle()
        assertEquals("the staff is on screen as the question stands, sideways", listOf(true), scales.onScreen)
        compose.runOnIdle { scales.sideways = false }
        compose.waitForIdle()
        compose.runOnIdle { scales.sideways = true }
        compose.waitForIdle()
        assertEquals("a turn and back: the microphone neither closes nor opens", listOf(true), scales.onScreen)

        scales.openPicker()
        assertEquals("the picker takes the staff from the screen", listOf(true, false), scales.onScreen)
        word(scales.picturesTitle).assertIsDisplayed()
        word("Which notes?").assertDoesNotExist()
        compose.onNodeWithTag(scales.tileTag(ScaleKind.SCALE)).performClick()
        scales.letPickSettle()
        compose.onNodeWithContentDescription("C major").performClick()
        assertEquals(listOf(KeyScale(ScaleKey.C_MAJOR)), scales.itemsToggled)

        // A turn keeps the page open (2026-12-04): upright it is the same page, and on its side again too.
        compose.runOnIdle { scales.sideways = false }
        compose.waitForIdle()
        compose.onNodeWithTag(scales.stickerTag(KeyScale(ScaleKey.D_MAJOR))).assertExists()
        word(scales.picturesTitle).assertDoesNotExist()
        word("Which notes?").assertDoesNotExist()
        compose.runOnIdle { scales.sideways = true }
        compose.waitForIdle()
        compose.onNodeWithTag(scales.stickerTag(KeyScale(ScaleKey.D_MAJOR))).assertIsDisplayed()
        word(scales.picturesTitle).assertDoesNotExist()
        word("Which notes?").assertDoesNotExist()
        assertEquals("under the picker the staff stays away over a turn", listOf(true, false), scales.onScreen)

        // The page came up anew in this layout, so it takes no touch for a double tap's time first.
        scales.letPickSettle()
        compose.onNodeWithContentDescription("D major").performClick()
        compose.onNodeWithText("harmonic").performClick()
        assertEquals(listOf(KeyScale(ScaleKey.C_MAJOR), KeyScale(ScaleKey.D_MAJOR)), scales.itemsToggled)
        assertEquals(listOf(Mode.HARMONIC_MINOR), scales.formsToggled)
        assertEquals("the notes' practice notes were never touched", emptyList<Int>(), scales.toggled)

        // OK goes back to the four pictures and OK there closes Pick: the staff is back, and a turn at that moment is still one microphone.
        scales.pressOk()
        word(scales.picturesTitle).assertIsDisplayed()
        assertEquals("the four pictures keep the staff away", listOf(true, false), scales.onScreen)
        scales.pressOk()
        assertEquals(listOf(true, false, true), scales.onScreen)
        compose.runOnIdle { scales.sideways = false }
        compose.waitForIdle()
        assertEquals(listOf(true, false, true), scales.onScreen)
    }

    /**
     * A turn leaves the summary as it was: the trophy, the key's sticker and Again stand on both pages, nothing was asked of the game (no
     * play again, no way back) and the staff, which the summary does not show, is not told it came on screen.
     */
    @Test
    fun scales_a_turn_keeps_the_summary() {
        scales.show(scales.summary())
        compose.waitForIdle()
        fun assertTheSummaryStands(page: String) {
            compose.onNodeWithContentDescription("Right first time: 26 of 29").assertExists("$page: the trophy")
            compose.onNodeWithTag("scale_sticker", useUnmergedTree = true).assertExists("$page: the sticker")
            word("Again").assertExists("$page: Again")
            compose.onNodeWithContentDescription("Your scale").assertDoesNotExist()
        }
        assertTheSummaryStands("sideways")
        compose.runOnIdle { scales.sideways = false }
        compose.waitForIdle()
        assertTheSummaryStands("upright")
        compose.runOnIdle { scales.sideways = true }
        compose.waitForIdle()
        assertTheSummaryStands("turned back")
        word("Again").assertIsDisplayed()
        assertEquals("a turn played nothing again", 0, scales.playAgainRequests)
        assertEquals("a turn went nowhere", emptyList<String>(), scales.closed)
        assertEquals("the staff was never on screen", listOf(false), scales.onScreen)
    }

    /**
     * The line is a fresh composition in the other page after a turn (`AnnouncedLine`, `sayOnArrival`, as Hold's), so it goes quiet for a
     * moment and says its words again, each way: a screen reader is told where the phone's turn has put the game.
     */
    @Test
    fun scales_a_turn_says_the_line_again() {
        compose.mainClock.autoAdvance = false
        scales.show()
        compose.mainClock.advanceTimeByFrame()
        val said = { compose.onNodeWithContentDescription("Play the next note", useUnmergedTree = true) }
        said().assertDoesNotExist()
        compose.mainClock.advanceTimeBy(SAY_ANEW_MS + 100)
        compose.assertAnnounced("❓ Play the next note", said = "Play the next note")
        listOf(false, true).forEach { turnedTo ->
            compose.runOnIdle { scales.sideways = turnedTo }
            compose.waitForIdle()
            compose.mainClock.advanceTimeByFrame()
            compose.mainClock.advanceTimeByFrame()
            said().assertDoesNotExist()
            compose.assertAnnounced("❓ Play the next note", said = "Play the next note")
        }
    }

    // ---- Pick in the column's corner (2026-12-08, spec `2026-12-08-scales-bigger-staff-and-pick-tray-design.md`, "A phone on its side"):
    // the button of the column's width, at least 84 dp tall, a row for each kind of what is chosen, grown upward from where it stands ----

    private fun corner() = compose.onNodeWithTag("scale_pick_corner")

    private val croatian = Locale.forLanguageTag("hr")

    /**
     * What layout rounding costs a length on the screen: [count] pixels of the density the host forces ([ScalesOnItsSide.density]), in dp,
     * and a hair for the floats. One by default, as the 8 dp gap checks, "84 dp tall" and the centring checks of the corner have it at all
     * four phones: a length is rounded to a pixel. A sum of several rounded lengths (the card's edge is the window less the column and the
     * margins, each rounded) takes [SUM_PIXELS], and a width measured from the card three ([assertTheCardStandsWhereTheSumsPutIt]'s `rounding`).
     */
    private fun pixels(count: Int = 1) = (count / scales.density + 0.01f).dp

    private fun assertWithin(what: String, expected: Dp, actual: Dp, count: Int = 1) = assertNear(what, expected, actual, tolerance = pixels(count).value)

    /** [choice] chosen, on the question or on the summary: the shared fixtures' states (D major's round) with their choice replaced. */
    private fun scalesWith(choice: ScaleChoice, summary: Boolean = false) = (if (summary) scales.summary() else scales.question()).copy(choice = choice)

    private fun chooseOnTheScalesScreen(choice: ScaleChoice, summary: Boolean = false) = compose.change { scales.ui.value = scalesWith(choice, summary) }

    /** The column's inside foot, where Pick's foot stood before it grew: the window less the page's margin and the column's padding under it. */
    private fun columnFoot(each: Phone) = (each.height - 16f).dp

    /** The corner holds exactly [choice], as drawn: its kinds one after another, each its emoji and then its things, no plain bead. */
    private fun assertTheCornerHoldsEverything(case: String, choice: ScaleChoice, bead: Float? = null) {
        val drawn = compose.scalePickDrawn()
        assertEquals("$case: every thing, a kind after a kind, in Pick's order", drawnFor(choice), drawn.rows.flatten())
        assertFalse("$case: a plain bead stands where nothing is left out", drawn.rows.flatten().contains("…"))
        assertEquals("$case: a kind a row: its emoji begins its row, and no emoji stands anywhere else", drawn.rows.map { it.first() }.filter { it in kindMarks.values }, drawn.rows.flatten().filter { it in kindMarks.values })
        assertEquals("$case: one emoji for each kind chosen", ScaleKind.entries.count { choice.of(it).isNotEmpty() }, drawn.rows.count { it.first() in kindMarks.values })
        assertTrue("$case: beads of ${drawn.bead} dp, 12 at the least", drawn.bead >= 12f)
        if (bead != null) assertEquals("$case: the beads' size", bead, drawn.bead, 0f)
    }

    /**
     * The corner's cells stand inside its outline and clear of its rounded corners, 9 dp in from the column's sides and the rows as wide as
     * they are laid out (no cell squeezed), and its shadow stands inside the window.
     */
    private fun assertTheCornerHoldsItsCells(case: String, each: Phone) {
        val face = compose.cornerFace()
        val cells = compose.trayCells()
        assertEquals("$case: a cell drawn for each", compose.scalePickDrawn().rows.flatten().size, cells.size)
        assertCellsClearOfTheEnds(case, face, cells)
        assertTrue("$case: the rows start at ${cells.minOf { it.left } - face.left} dp from the button's side, 9 at the least", cells.minOf { it.left } - face.left >= 9.dp - pixels())
        assertTrue("$case: the rows end at ${face.right - cells.maxOf { it.right }} dp from the button's side, 9 at the least", face.right - cells.maxOf { it.right } >= 9.dp - pixels())
        assertWithin("$case: the button is as wide as the column", each.column.dp, face.right - face.left)
        assertInside(each, "$case: the corner", corner(), shadow = 5.dp)
    }

    /**
     * Seven things and then all forty-two on the question on every phone, the 595 dp one with its camera cutout too: every chosen thing in
     * the corner, in Pick's order, each kind a row led by its emoji, beads of 20 dp for seven and at least 12 for forty-two (16 at 915 x 411,
     * 12 at the 360 dp tall ones, by the room under the ⬅️: 325 and 274 dp, less 64 the button spends besides its rows); the button
     * keeps 8 dp from the ⬅️ and stands on the column's foot, where Pick stood.
     */
    @Test
    fun scales_the_corner_shows_everything_on_every_phone() {
        scales.show(scalesWith(sevenThings))
        scales.phones.forEach { each ->
            listOf(sevenThings to 20f, everyThing to if (each.height > 400) 16f else 12f).forEach { (choice, bead) ->
                chooseOnTheScalesScreen(choice)
                scales.on(each)
                val case = "$each, ${choice.items.size} things"
                assertTheCornerHoldsEverything(case, choice, bead)
                assertTheCornerHoldsItsCells(case, each)
                val face = compose.cornerFace()
                val key = bounds(backKey())
                assertTrue("$case: the button's top ${face.top} is under the ⬅️'s bottom ${key.bottom} by at least 8 dp", face.top >= key.bottom + 8.dp - pixels())
                assertWithin("$case: the button's foot stands on the column's", columnFoot(each), face.bottom, SUM_PIXELS)
                assertWithin("$case: the ⬅️ has not moved", 14.dp, key.top)
                // The room under the ⬅️ is the column's inside less the ⬅️'s 48 dp: 333 dp at 915 x 411, 282 at the 360 dp tall phones.
                assertWithin("$case: the room under the ⬅️", (each.height - 78f).dp, columnFoot(each) - key.bottom, SUM_PIXELS)
            }
        }
    }

    /**
     * In fixed do a 12 or 16 dp bead's label can widen it into a pill ("Sol", "Si♭"): the corner counts the pill's width in its rows
     * (2026-12-17, four more languages), so they keep 9 dp inside the button on every phone, everything chosen.
     */
    @Test
    fun scales_the_corners_rows_of_spanish_beads_keep_inside_it() {
        scales.show(scalesWith(sevenThings))
        compose.runOnIdle { scales.language = Locale.forLanguageTag("es") }
        scales.phones.forEach { each ->
            listOf(sevenThings, everyThing).forEach { choice ->
                chooseOnTheScalesScreen(choice)
                scales.on(each)
                assertTheCornerHoldsItsCells("es, $each, ${choice.items.size} things", each)
            }
        }
    }

    /** The corner's beads' boxes, each with its label. */
    private fun cornerBeads(): List<Pair<String, DpRect>> {
        val texts = compose.onAllNodes(hasAnyAncestor(hasTestTag("scale_pick_bead")) and hasText("", substring = true), useUnmergedTree = true)
        val beads = compose.onAllNodesWithTag("scale_pick_bead", useUnmergedTree = true)
        val boxes = beads.fetchSemanticsNodes().indices.map { beads[it].getBoundsInRoot() }
        return texts.fetchSemanticsNodes().indices.map { index ->
            val label = texts[index]
            val box = label.getBoundsInRoot()
            val bead = boxes.first {
                box.left >= it.left - 0.5.dp && box.right <= it.right + 0.5.dp && box.top >= it.top - 0.5.dp && box.bottom <= it.bottom + 0.5.dp
            }
            label.fetchSemanticsNode().config[SemanticsProperties.Text].joinToString("") to bead
        }
    }

    /**
     * In English no bead widens into a pill in the corner, at 12 dp either (everything chosen on the 360 dp tall phones), so its rows are as
     * they were before a bead's width counted (2026-12-17, four more languages); Croatian's rows break where English's do, though its "Cis"
     * at 12 dp is a pill 0.7 dp wider than its bead: the corner as it was in both.
     */
    @Test
    fun scales_the_corners_rows_are_as_before_in_english_and_croatian() {
        scales.show(scalesWith(everyThing))
        val english = mutableMapOf<Phone, List<Int>>()
        for (language in listOf(Locale.ENGLISH, croatian)) {
            compose.runOnIdle { scales.language = language }
            scales.phones.forEach { each ->
                chooseOnTheScalesScreen(everyThing)
                scales.on(each)
                val rows = compose.scalePickDrawn().rows.map { it.size }
                val wide = cornerBeads().filter { (_, it) -> (it.right - it.left) - (it.bottom - it.top) > 0.5.dp }
                if (language == Locale.ENGLISH) {
                    assertTrue("en, $each: beads widened: $wide", wide.isEmpty())
                    english[each] = rows
                } else {
                    assertEquals("hr, $each: the rows break where English's do", english[each], rows)
                }
            }
        }
    }

    /** With little chosen the button is Pick's 84 dp, as wide as the column, standing where it stood: on the question and on the summary. */
    @Test
    fun scales_the_corner_is_as_small_as_today_with_little_chosen() {
        scales.show()
        scales.phones.forEach { each ->
            scales.on(each)
            val face = compose.cornerFace()
            assertWithin("$each: the button is 84 dp tall", SidewaysGeometry.PICK_FACE.dp, face.bottom - face.top)
            assertWithin("$each: the button is as wide as the column", each.column.dp, face.right - face.left)
            assertWithin("$each: the button's foot stands on the column's", columnFoot(each), face.bottom, SUM_PIXELS)
            assertEquals("$each: the one thing and its kind's emoji", listOf(listOf("🪜", "G")), compose.scalePickDrawn().rows)
        }
        compose.runOnIdle { scales.ui.value = scales.summary() }
        compose.waitForIdle()
        scales.phones.forEach { each ->
            scales.on(each)
            val face = compose.cornerFace()
            assertWithin("$each, the summary: the button is 84 dp tall", SidewaysGeometry.PICK_FACE.dp, face.bottom - face.top)
            val between = (bounds(backKey()).bottom + bounds(word("Again")).top) / 2
            assertWithin("$each, the summary: the button is centred between the ⬅️ and Again", between, (face.top + face.bottom) / 2)
        }
    }

    /**
     * The summary has Again in the column: Pick stands centred between the ⬅️ and Again, 8 dp from the ⬅️ and its shadow 8 dp from Again
     * whatever is chosen, and the ⬅️ and Again stand where they stood with one thing chosen. Three things are 20 dp beads, shown whole;
     * thirteen are whole; forty-two are whole at 915 x 411 (12 dp, eight rows) and at 640 x 360 end in one plain bead, a cut of Pick's
     * order from its start.
     */
    @Test
    fun scales_the_corner_on_the_summary_stands_between_back_and_again() {
        val three = choiceOfThings(ScaleItems.of(ScaleKind.SCALE).take(3))
        // Rows are whole, so most choices leave the face short of its room. This one, six scales, three arpeggios and the four chromatic
        // scales, would be five rows of 16 dp, 160 dp tall with the word, in the 178 dp between the ⬅️ and Again at 640 x 360: its shadow
        // would stand 4 dp from Again. The face keeps 13 dp either side (8 and the shadow's 5), so it is 12 dp beads there.
        val atTheEdge = choiceOfThings(ScaleItems.of(ScaleKind.SCALE).take(6) + ScaleItems.of(ScaleKind.ARPEGGIO).take(3) + ScaleItems.of(ScaleKind.CHROMATIC))
        scales.show(scales.summary())
        listOf(Phone(640, 360), Phone(915, 411)).forEach { each ->
            scales.on(each)
            chooseOnTheScalesScreen(ScaleChoice.DEFAULT, summary = true)
            val key = bounds(backKey())
            val again = bounds(word("Again"))
            listOf(three, atTheEdge, thirteenThings, everyThing).forEach { choice ->
                chooseOnTheScalesScreen(choice, summary = true)
                val case = "$each, the summary with ${choice.items.size} things"
                assertSameBounds("$case: the ⬅️", key, bounds(backKey()))
                assertSameBounds("$case: Again", again, bounds(word("Again")))
                assertWithin("$case: Again's foot", columnFoot(each), bounds(word("Again")).bottom, SUM_PIXELS)
                // The room between them is what is left of the column's inside less the ⬅️'s 48 dp and Again's 104: 229 dp at 915 x 411, 178 at 360 tall.
                assertWithin("$case: the room between the ⬅️ and Again", (each.height - 182f).dp, again.top - key.bottom, SUM_PIXELS)
                val face = compose.cornerFace()
                assertTrue("$case: ${face.top - key.bottom} dp from the ⬅️, 8 at the least", face.top >= key.bottom + 8.dp - pixels())
                assertTrue("$case: ${again.top - face.bottom} dp from Again, its 5 dp shadow and 8 more at the least", face.bottom + 5.dp + 8.dp <= again.top + pixels())
                assertWithin("$case: centred between them", face.top - key.bottom, again.top - face.bottom)
                assertTheCornerHoldsItsCells(case, each)
                val drawn = compose.scalePickDrawn()
                val cut = choice == everyThing && each.height < 400
                if (cut) {
                    assertEquals("$case: the last cell is the plain bead", "…", drawn.rows.last().last())
                    assertEquals("$case: one plain bead", 1, drawn.rows.flatten().count { it == "…" })
                    val shown = drawn.rows.flatten().filter { it !in kindMarks.values && it != "…" }
                    assertEquals("$case: what is shown is the first of Pick's order", drawnFor(choice).filter { it !in kindMarks.values }.take(shown.size), shown)
                    assertEquals("$case: 12 dp beads", 12f, drawn.bead, 0f)
                } else {
                    assertTheCornerHoldsEverything(case, choice, if (choice == three) 20f else null)
                }
            }
        }
    }

    /** The thing being played wears the ring in the corner, on the question and on the summary: it is the turn's thing, D major. */
    @Test
    fun scales_the_corner_rings_the_thing_being_played() {
        scales.show(scalesWith(sevenThings))
        /** Where "D" stands in the rows as drawn: the only D of the seven things, whichever row the phone's room puts it in. */
        fun placeOfD(): ScalePickCell = compose.scalePickDrawn().rows.let { rows ->
            rows.indexOfFirst { "D" in it }.let { row -> ScalePickCell(row, rows[row].indexOf("D")) }
        }
        scales.phones.forEach { each ->
            scales.on(each)
            assertEquals("$each, the question", "D", compose.scalePickDrawn().now)
            assertEquals("$each, the question: the ring's place", placeOfD(), compose.scalePickDrawn().nowAt)
        }
        compose.runOnIdle { scales.ui.value = scalesWith(sevenThings, summary = true) }
        compose.waitForIdle()
        scales.phones.forEach { each ->
            scales.on(each)
            assertEquals("$each, the summary", "D", compose.scalePickDrawn().now)
            assertEquals("$each, the summary: the ring's place", placeOfD(), compose.scalePickDrawn().nowAt)
        }
        chooseOnTheScalesScreen(choiceOfThings(listOf(KeyScale(ScaleKey.C_MAJOR))), summary = true)
        assertEquals("a thing the corner does not hold is not ringed", null, compose.scalePickDrawn().now)
        assertEquals("and has no place", null, compose.scalePickDrawn().nowAt)
    }

    /**
     * A label is not a place: with a scale, an arpeggio and a chromatic scale of G chosen, "G" is three beads, a kind a row in the corner, and the
     * ring's place says which wears it, on each in turn.
     */
    @Test
    fun scales_the_corner_rings_the_right_g_of_three() {
        val chosen = choiceOfThings(listOf(KeyScale(ScaleKey.G_MAJOR), KeyArpeggio(ScaleKey.G_MAJOR), ChromaticScale.FROM_G))
        scales.show(scalesUiState(item = KeyArpeggio(ScaleKey.G_MAJOR), choice = chosen))
        scales.phones.forEach { each ->
            scales.on(each)
            assertEquals("$each: a kind a row", listOf(listOf("🪜", "G"), listOf("🔺", "G"), listOf("🌈", "G")), compose.scalePickDrawn().rows)
            listOf(KeyScale(ScaleKey.G_MAJOR) to 0, KeyArpeggio(ScaleKey.G_MAJOR) to 1, ChromaticScale.FROM_G to 2).forEach { (item, row) ->
                compose.runOnIdle { scales.ui.value = scalesUiState(item = item, choice = chosen) }
                compose.waitForIdle()
                val drawn = compose.scalePickDrawn()
                assertEquals("$each, $item rings a G", "G", drawn.now)
                assertEquals("$each, $item's place", ScalePickCell(row = row, index = 1), drawn.nowAt)
            }
        }
    }

    /** A tap anywhere on the corner opens Pick on its four pictures, with little chosen and with much. */
    @Test
    fun scales_a_tap_on_the_corner_opens_pick() {
        scales.show(scalesWith(everyThing), at = Phone(640, 360))
        scales.openPicker()
        scales.assertOnTheFourPictures("everything chosen")
        scales.pressOk()
        chooseOnTheScalesScreen(ScaleChoice.DEFAULT)
        corner().performClick()
        compose.waitForIdle()
        scales.assertOnTheFourPictures("one thing chosen")
    }

    /**
     * A screen reader hears one button, "Choose scales": the word and the beads' labels (and the emoji) are hidden from it and nothing
     * inside names itself, as the tray's are.
     */
    @Test
    fun scales_the_corner_is_one_button_named_choose_scales() {
        scales.show(scalesWith(sevenThings), at = Phone(640, 360))
        val button = corner()
        button.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        assertEquals(listOf("Choose scales"), button.fetchSemanticsNode().config.getOrNull(SemanticsProperties.ContentDescription))
        compose.onAllNodesWithContentDescription("Choose scales").assertCountEquals(1)
        val inside = hasAnyAncestor(hasTestTag("scale_pick_corner"))
        val texts = compose.onAllNodes(inside and hasText("", substring = true), useUnmergedTree = true).fetchSemanticsNodes()
        assertEquals("the word and the seven labels", 8, texts.size)
        texts.forEach { assertTrue("${it.config[SemanticsProperties.Text]} is hidden", SemanticsProperties.HideFromAccessibility in it.config) }
        assertEquals(
            emptyList<SemanticsNode>(),
            compose.onAllNodes(inside and SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription), useUnmergedTree = true).fetchSemanticsNodes(),
        )
    }

    /**
     * The card on the question stands where the layout's own sums put it, and the same whatever is chosen: the page's card and column
     * ([Phone]'s sums from `SidewaysGeometry`), the staff, the words and the dots as `ScalesSidewaysGeometry` works them out for the card's
     * inside (the card less its outline), and the ⬅️ where it stands on every game's screen ([assertTheKeyHeads]).
     */
    private fun assertTheCardStandsWhereTheSumsPutIt(case: String, each: Phone) {
        val card = bounds(scales.card())
        assertWithin("$case: the card's left is the page's margin", SidewaysGeometry.MARGIN.dp, card.left)
        assertWithin("$case: the card's top is the page's margin", SidewaysGeometry.MARGIN.dp, card.top)
        assertWithin("$case: the card's right", (SidewaysGeometry.MARGIN + each.cardWidth).dp, card.right, SUM_PIXELS)
        assertWithin("$case: the card's bottom", (each.height - SidewaysGeometry.MARGIN).dp, card.bottom, SUM_PIXELS)
        // The column is what the corner button spans, its width: the sum's own (`Phone.column` is that call) against the button as drawn.
        assertWithin("$case: the column's width, the corner button's", each.column.dp, bounds(corner()).let { it.right - it.left })
        val inner = each.cardWidth - 2 * OutlineWidth.value
        // The card is what the window leaves after the column and the margins, each rounded to a pixel (up to 1.5 pixels off the sum), and
        // what stands in it is measured from it with its outline's rounding too: three pixels for those.
        val rounding = 3
        val inside = Pair(card.left + OutlineWidth, card.right - OutlineWidth)
        val staff = bounds(compose.onNodeWithTag("scales_staff"))
        val line = bounds(word("❓ Play the next note"))
        val name = bounds(compose.onNodeWithTag("scale_hero_pill", useUnmergedTree = true))
        if (ScalesSidewaysGeometry.stacked(inner)) {
            assertWithin("$case: the staff runs the card's inside", inner.dp, staff.right - staff.left, rounding)
            assertWithin("$case: the name's width", ScalesSidewaysGeometry.nameWidth(inner).dp, name.right - name.left, rounding)
            assertWithin("$case: the name's right is the row's side room in", inside.second - ScalesSidewaysGeometry.ROW_SIDE.dp, name.right, rounding)
            assertTrue("$case: the line $line starts the row's side room in from ${inside.first}", line.left >= inside.first + ScalesSidewaysGeometry.ROW_SIDE.dp - pixels(rounding))
            assertTrue("$case: the line $line ends ${ScalesSidewaysGeometry.ROW_GAP} dp before the name $name", line.right <= name.left - ScalesSidewaysGeometry.ROW_GAP.dp + pixels(rounding))
        } else {
            val text = ScalesSidewaysGeometry.textWidth(inner)
            val column = (inside.second - ScalesSidewaysGeometry.SIDE.dp - text.dp) to (inside.second - ScalesSidewaysGeometry.SIDE.dp)
            assertWithin("$case: the staff's width", ScalesSidewaysGeometry.staffWidth(inner).dp, staff.right - staff.left, rounding)
            assertWithin("$case: the staff stands at the card's inside", inside.first, staff.left, rounding)
            assertWithin("$case: the name stands in the words' column, in its middle", (column.first + column.second) / 2, (name.left + name.right) / 2, rounding)
            assertTrue("$case: the line $line is in the words' column $column", line.left >= column.first - pixels(rounding) && line.right <= column.second + pixels(rounding))
        }
        val dots = bounds(compose.onNodeWithContentDescription("Round progress, 9 of 29 notes"))
        assertWithin("$case: the dots are centred in the card", (card.left + card.right) / 2, (dots.left + dots.right) / 2)
        assertTrue("$case: the dots $dots stand in the card's foot strip", dots.top >= card.bottom - OutlineWidth - ScalesSidewaysGeometry.FOOT.dp - pixels() && dots.bottom <= card.bottom - OutlineWidth + pixels())
        assertTrue("$case: the dots $dots keep ${ScalesSidewaysGeometry.FOOT_SIDE} dp of the card's inside free", dots.right - dots.left <= ScalesSidewaysGeometry.dotsRoom(inner).dp + pixels())
        assertTheKeyHeads(case, each)
    }

    /**
     * Nothing in the card moved for the corner: the card, its staff, its words, its dots and the ⬅️ stand where the layout's sums put them, and
     * where they stood with one thing chosen, with seven and with all forty-two things chosen, on the question at the four phones.
     */
    @Test
    fun scales_the_card_on_its_side_is_as_it_was() {
        scales.show()
        scales.phones.forEach { each ->
            scales.on(each)
            fun placed() = mapOf(
                "the card" to bounds(scales.card()),
                "the staff" to bounds(compose.onNodeWithTag("scales_staff")),
                "the line" to bounds(word("❓ Play the next note")),
                "the name button" to bounds(compose.onNodeWithTag("scale_hero_pill", useUnmergedTree = true)),
                "the dots" to bounds(compose.onNodeWithContentDescription("Round progress, 9 of 29 notes")),
                "the ⬅️" to bounds(backKey()),
            )
            assertTheCardStandsWhereTheSumsPutIt("$each, one thing chosen", each)
            val before = placed()
            listOf(sevenThings, everyThing).forEach { choice ->
                chooseOnTheScalesScreen(choice)
                assertTheCardStandsWhereTheSumsPutIt("$each, ${choice.items.size} things chosen", each)
                placed().forEach { (what, now) -> assertSameBounds("$each, ${choice.items.size} things chosen: $what", before.getValue(what), now) }
            }
            chooseOnTheScalesScreen(ScaleChoice.DEFAULT)
        }
    }

    /**
     * At larger text, in every language of the app, the word stands whole inside the button and clear of its rounded corners and every cell stays
     * inside its outline, on the question and on the summary at a short and a tall phone: the word's row is held to its own height, so
     * larger text takes none of the rows' room. The word's ink clears the 30 dp curve by 1 dp more than the pixel grid's half dp
     * (`ScalePickTrayGeometry.CORNER_EDGE` was set by its box); the backpack's box stands inside the curve as a bead does. Its ink, not
     * its box (the final review, 2026-12-18): a word that fills the row near its full size, Spanish "Elegir", has a text box taller than
     * its letters, whose top corners cross the curve where the letters stand clear of it.
     */
    @Test
    fun scales_the_corner_holds_its_word_and_its_rows_at_larger_text_in_every_language() {
        scales.show(scalesWith(sevenThings), at = Phone(640, 360))
        inEveryLanguage(this::speakScales) { language, resources ->
            val word = resources.getString(R.string.pick_notes)
            val backTo = resources.getString(R.string.back_to_games)
            for (size in listOf(1f, 1.5f, 2f)) {
                compose.runOnIdle { scales.textScale = size }
                for (each in scales.phones) for (summary in listOf(false, true)) for (choice in listOf(sevenThings, everyThing)) {
                    scales.on(each)
                    chooseOnTheScalesScreen(choice, summary)
                    val case = "$each, ${language.language}, ${size}x the text, ${if (summary) "summary" else "question"}, ${choice.items.size} things"
                    val face = compose.cornerFace()
                    val text = compose.onNodeWithText(word, useUnmergedTree = true)
                    assertWhole(case, text, textScale = size)
                    val box = bounds(text)
                    assertBoxClearOfTheCorners("$case, \"$word\"'s ink", face, inkOf(text, word), clearBy = 1.dp)
                    // The word's row is the backpack's text box, 33 dp, with 13.5 dp over it (2026-12-08): the backpack stays inside the curve too.
                    val backpack = bounds(compose.onNode(hasTestTag("pick_word_backpack") and hasAnyAncestor(hasTestTag("scale_pick_corner")), useUnmergedTree = true))
                    assertCellsClearOfTheEnds(case, face, compose.trayCells() + backpack)
                    assertTrue("$case: the word $box stands above the rows, which begin at ${compose.trayCells().minOf { it.top }}", box.bottom <= compose.trayCells().minOf { it.top } + pixels())
                    assertTrue("$case: the button ${face.top} stands 8 dp under the ⬅️'s bottom ${bounds(backKey(backTo)).bottom}", face.top >= bounds(backKey(backTo)).bottom + 8.dp - pixels())
                }
            }
        }
    }

    /**
     * Where [word]'s letters stand, the box round its ink in dp in the root, as the app's bold Nunito draws it at the size [text] is drawn
     * at: its text box is taller than its letters, and wider by the font's side bearings.
     */
    private fun inkOf(text: SemanticsNodeInteraction, word: String): DpRect {
        val box = bounds(text)
        val layouts = mutableListOf<TextLayoutResult>()
        text.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        val layout = layouts.single()
        val density = layout.layoutInput.density
        val paint = Paint().apply {
            typeface = ResourcesCompat.getFont(InstrumentationRegistry.getInstrumentation().targetContext, R.font.nunito_bold)
            textSize = with(density) { layout.drawnFontSize().toPx() }
        }
        val ink = Rect().also { paint.getTextBounds(word, 0, word.length, it) }
        val left = layout.multiParagraph.getLineLeft(0)
        val baseline = layout.multiParagraph.firstBaseline
        fun dp(px: Float) = (px / density.density).dp
        return DpRect(box.left + dp(left + ink.left), box.top + dp(baseline + ink.top), box.left + dp(left + ink.right), box.top + dp(baseline + ink.bottom))
    }

    /**
     * What a Pick button's word row draws: the backpack's box and the word's, and by pixels the rows of ink of the backpack (the columns of the box
     * and of the word, from 12.5 dp, under the face's curve there, down to [regionEnd], 3 dp over where the beads begin) and of the word, counted from the button's top.
     */
    private class WordRow(val backpack: DpRect, val word: DpRect, val backpackInk: IntRange, val wordInk: IntRange, val regionEnd: Int, val pixel: Float) {
        /** How far the backpack's ink begins over the word's, in pixels. */
        val rise: Int get() = wordInk.first - backpackInk.first

        /** How far the backpack's box middle stands under the word's, in dp. */
        val level: Dp get() = (backpack.top + backpack.bottom) / 2 - (word.top + word.bottom) / 2

        /** The backpack's ink ends clear of the beads' room: it is not cut off by where this reads, and does not stand over the beads. */
        val endsClear: Boolean get() = backpackInk.last < regionEnd
        override fun toString() = "backpack box ${backpack.bottom - backpack.top} tall, ink rows $backpackInk; word box ${word.bottom - word.top} tall, ink rows $wordInk; " +
            "the backpack's box middle ${level} under the word's, its ink begins $rise px over the word's, the ink read to row $regionEnd (a pixel is ${1 / pixel} dp)"
    }

    private fun wordRow(button: SemanticsNodeInteraction, backpack: SemanticsNodeInteraction, word: SemanticsNodeInteraction, beadsTop: Dp): WordRow {
        val face = bounds(button)
        val image = button.captureToImage().toPixelMap()
        val pixel = image.width / (face.right - face.left).value
        fun at(dp: Dp) = (dp.value * pixel).roundToInt()
        val rows = at(12.5.dp)..at(beadsTop - face.top - 3.dp)
        fun ink(across: IntRange): IntRange {
            val inked = rows.filter { y -> across.any { x -> !image[x.coerceIn(0, image.width - 1), y.coerceIn(0, image.height - 1)].isNear(LightFluteColors.raised, 0.12f) } }
            assertTrue("no ink at all over $across, rows $rows", inked.isNotEmpty())
            return inked.first()..inked.last()
        }
        val box = bounds(backpack)
        val words = bounds(word)
        return WordRow(
            backpack = box,
            word = words,
            backpackInk = ink(at(box.left - face.left)..at(box.right - face.left)),
            wordInk = ink(at(words.left - face.left)..at(words.right - face.left)),
            regionEnd = rows.last,
            pixel = pixel,
        )
    }

    /**
     * The corner's backpack is whole and level with its word, as the notes games' sideways Pick has them (the corner's word row is that button's
     * ([SidewaysPickWord]) held to [ScalePickTrayGeometry.CORNER_WORD] dp, 2026-12-08): on a phone an emoji's text box is about 1.37 times its
     * size, 32.9 dp for the 24 dp backpack, where the JVM's is 1.2, so a row counted as 1.2 backpacks held the box to 29 dp, cut the picture's foot
     * and stood it 2 dp low against its word. Both buttons stand side by side in one host, the column's width each, and their word rows are
     * read, on the question with little chosen (the least button) and with seven things (a grown one), at 915 x 411 and 640 x 360: the
     * backpack's box is as tall in the corner (not cut by its row) and its middle as far from the word's middle, a dp either way (this host
     * forces no density of its own, so the box is read in dp), and by pixels its ink begins as far over the word's and is as tall, a pixel
     * either way, and ends clear of the beads' room. A device's: the JVM draws no such emoji.
     */
    @Test
    fun scales_the_corners_backpack_is_whole_and_level_with_its_word_as_the_notes_games_button_has_them() {
        needsDevice()
        var each by mutableStateOf(Phone(915, 411))
        var chosen by mutableStateOf(ScaleChoice.DEFAULT)
        val letters = StaffNotes.DEFAULT_PRACTICE
        compose.setContent {
            LocaleProvider(Locale.ENGLISH) {
                SidewaysHost(width = each.width, height = each.height) {
                    Row {
                        val column = each.column.dp
                        Box(Modifier.width(column).fillMaxHeight()) {
                            SidewaysPickShell(R.string.choose_notes, letterDotColors(letters, NoteProgress()).size, {}) { dot, labelFloor ->
                                LetterDots(letters, NoteProgress(), size = dot, gap = SidewaysGeometry.PICK_DOT_GAP.dp, labelFloor = labelFloor)
                            }
                        }
                        Box(Modifier.width(column).fillMaxHeight()) {
                            SidewaysScaleCorner(chosen, ScaleProgress.EMPTY, null, {}, Modifier.fillMaxSize())
                        }
                    }
                }
            }
        }
        fun inside(button: String) = hasAnyAncestor(if (button == "corner") hasTestTag("scale_pick_corner") else hasContentDescription("Choose notes"))
        listOf(Phone(915, 411), Phone(640, 360)).forEach { phone ->
            listOf(ScaleChoice.DEFAULT, sevenThings).forEach { choice ->
                compose.runOnIdle { each = phone; chosen = choice }
                compose.waitForIdle()
                val case = "$phone, ${choice.items.size} things chosen"
                val notes = wordRow(
                    compose.onNodeWithContentDescription("Choose notes"),
                    compose.onNode(hasTestTag("pick_word_backpack") and inside("notes"), useUnmergedTree = true),
                    compose.onNode(hasText("Pick") and inside("notes"), useUnmergedTree = true),
                    bounds(dotsOfPick()).top,
                )
                val corner = wordRow(
                    corner(),
                    compose.onNode(hasTestTag("pick_word_backpack") and inside("corner"), useUnmergedTree = true),
                    compose.onNode(hasText("Pick") and inside("corner"), useUnmergedTree = true),
                    compose.trayCells().minOf { it.top },
                )
                val picture = "the notes games' button has $notes; the corner $corner"
                assertTrue("$case: a backpack's ink is a picture (16 dp at the least): $picture", notes.backpackInk.count() >= 16 * notes.pixel)
                assertTrue("$case: the notes games' backpack ends clear of its beads: $picture", notes.endsClear)
                assertNear("$case: the backpack's box is as tall as in the notes games' button, not cut by its row: $picture", notes.backpack.bottom - notes.backpack.top, corner.backpack.bottom - corner.backpack.top, tolerance = 1f)
                assertNear("$case: the backpack's middle is as far from the word's as in the notes games' button: $picture", notes.level, corner.level, tolerance = 1f)
                assertTrue("$case: the corner's backpack ends clear of its beads' room: $picture", corner.endsClear)
                assertTrue("$case: the backpack's ink begins as far over the word's as in the notes games' button, a pixel either way: $picture", abs(corner.rise - notes.rise) <= 1)
                assertTrue("$case: the backpack's ink is as tall as in the notes games' button, a pixel either way: $picture", abs(corner.backpackInk.count() - notes.backpackInk.count()) <= 1)
            }
        }
    }

    /**
     * The corner's word is the notes games' sideways Pick's, at its size, in every language and on every phone (the final review,
     * 2026-12-18): a side room of the corner's own, 9.5 dp, drew Croatian "Odaberi" and German "Wählen" a tenth smaller than the notes
     * games' button and than they shipped. The word row is that button's, 6 dp from the sides ([SidewaysGeometry.PICK_WORD_SIDE]).
     */
    @Test
    fun scales_the_corners_word_is_the_notes_games_size_in_every_language() {
        var each by mutableStateOf(Phone(915, 411))
        var speaking by mutableStateOf(Locale.ENGLISH)
        val letters = StaffNotes.DEFAULT_PRACTICE
        compose.setContent {
            LocaleProvider(speaking) {
                SidewaysHost(width = each.width, height = each.height) {
                    Row {
                        val column = each.column.dp
                        Box(Modifier.width(column).fillMaxHeight()) {
                            SidewaysPickShell(R.string.choose_notes, letterDotColors(letters, NoteProgress()).size, {}) { dot, labelFloor ->
                                LetterDots(letters, NoteProgress(), size = dot, gap = SidewaysGeometry.PICK_DOT_GAP.dp, labelFloor = labelFloor)
                            }
                        }
                        Box(Modifier.width(column).fillMaxHeight()) {
                            SidewaysScaleCorner(sevenThings, ScaleProgress.EMPTY, null, {}, Modifier.fillMaxSize())
                        }
                    }
                }
            }
        }
        val misses = mutableListOf<String>()
        for (locale in APP_LOCALES) {
            val resources = resourcesIn(locale)
            val word = resources.getString(R.string.pick_notes)
            fun inside(button: String) = hasAnyAncestor(
                if (button == "corner") hasTestTag("scale_pick_corner") else hasContentDescription(resources.getString(R.string.choose_notes)),
            )
            for (phone in listOf(Phone(915, 411), Phone(800, 360), Phone(640, 360))) {
                compose.runOnIdle { each = phone; speaking = locale }
                compose.waitForIdle()
                val (notes, corner) = listOf("notes", "corner").map { button ->
                    val layouts = mutableListOf<TextLayoutResult>()
                    compose.onNode(hasText(word) and inside(button), useUnmergedTree = true).fetchSemanticsNode()
                        .config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
                    layouts.single().drawnFontSize().value
                }
                if (abs(notes - corner) > 0.01f) misses += "${locale.language} $phone: \"$word\" at $corner sp in the corner, $notes sp in the notes games' button"
            }
        }
        assertTrue("the corner's word is drawn smaller:\n${misses.joinToString("\n")}", misses.isEmpty())
    }

    /**
     * A solid bead for a thing she has learned and its pale tint for one she has not yet, in the corner on its side, by pixels (a device's:
     * the JVM draws no such picture): G major learned, D major not, on D major's question, so the ring is on the unlearned one.
     */
    @Test
    fun scales_the_corners_beads_are_solid_only_for_learned_things() {
        needsDevice()
        scales.show(
            scalesUiState(
                key = ScaleKey.D_MAJOR,
                choice = choiceOfThings(listOf(KeyScale(ScaleKey.G_MAJOR), KeyScale(ScaleKey.D_MAJOR))),
                progress = ScaleProgress(mapOf(KeyScale(ScaleKey.G_MAJOR) to 5, KeyScale(ScaleKey.D_MAJOR) to 2)),
            ),
        )
        compose.assertGMajorIsSolidAndDMajorItsTint("the corner", scales.density)
    }

    /**
     * The panel's feedback floor is a size in dp (`ui/CLAUDE.md`: a floor in sp doubles at the largest text and pushes the word out), and
     * Find's lines in the panel, in the narrow 124 dp the floor is for, are whole at twice the text on the three phones in every language.
     */
    @Test
    fun the_panels_feedback_floor_is_in_dp() {
        assertEquals(9.dp, PanelFeedbackFloor)
        assertTheFeedbackFits(2f)
    }

    private companion object {
        val SLACK = 1.dp

        /**
         * Pixels a position that is a sum of rounded lengths may be out by: the column's foot is the window less the page's margin and the
         * column's padding, the card's right edge the window less the column and the margins, the room between the ⬅️ and Again the column
         * less the ⬅️'s and Again's heights, each length rounded to a pixel. The worst seen is 1.9 pixels (that room at 640 x 360), 1.5 (the
         * card's right edge there) and 1.03 (the foot at 915 x 411).
         */
        const val SUM_PIXELS = 2
    }
}
