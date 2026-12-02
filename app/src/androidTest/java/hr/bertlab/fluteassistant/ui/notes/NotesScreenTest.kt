// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsProperties.ContentDescription
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.then
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import hr.bertlab.fluteassistant.domain.notes.Flight
import hr.bertlab.fluteassistant.domain.notes.HoldLine
import hr.bertlab.fluteassistant.domain.notes.HoldPhase
import hr.bertlab.fluteassistant.domain.notes.HoldState
import hr.bertlab.fluteassistant.domain.notes.NoteProgress
import hr.bertlab.fluteassistant.domain.notes.NotesGame
import hr.bertlab.fluteassistant.domain.notes.NotesRound
import hr.bertlab.fluteassistant.domain.notes.StaffNotes
import hr.bertlab.fluteassistant.ui.common.BackKey
import hr.bertlab.fluteassistant.ui.common.BigActionHeight
import hr.bertlab.fluteassistant.ui.common.LocalReduceMotion
import hr.bertlab.fluteassistant.ui.common.LocaleProvider
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import hr.bertlab.fluteassistant.ui.common.assertAnnounced
import hr.bertlab.fluteassistant.ui.common.holdLineRes
import hr.bertlab.fluteassistant.ui.common.isNear
import hr.bertlab.fluteassistant.ui.common.needsDevice
import hr.bertlab.fluteassistant.ui.common.noteColor
import hr.bertlab.fluteassistant.ui.theme.DarkFluteColors
import hr.bertlab.fluteassistant.ui.theme.FluteAssistantTheme
import hr.bertlab.fluteassistant.ui.theme.InkOnFill
import hr.bertlab.fluteassistant.ui.theme.LightFluteColors
import hr.bertlab.fluteassistant.ui.theme.NoteLetterColors
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NotesScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private lateinit var state: MutableState<NotesRound>
    private lateinit var window: MutableState<DpSize>
    private val tapped = mutableListOf<Int>()
    private val toggled = mutableListOf<Int>()
    private val games = mutableListOf<NotesGame>()
    private var playAgainRequests = 0
    private var hearAgainRequests = 0
    private var phraseShownRequests = 0
    private var soundToggles = 0
    private val back = BackKey()

    private fun show(initial: NotesRound, locale: Locale = Locale.ENGLISH, dark: Boolean = false) {
        state = mutableStateOf(initial)
        compose.setContent {
            LocaleProvider(locale) {
                back.Watch()
                val content = @Composable {
                    NotesContent(
                        state = state.value,
                        actions = NotesActions(
                            onNoteTapped = { tapped += it },
                            onPlayAgain = { playAgainRequests++ },
                            onTogglePracticeNote = { toggled += it },
                            onToggleSound = { soundToggles++ },
                            onSetGame = { games += it },
                            onHearAgain = { hearAgainRequests++ },
                            onPhraseShown = { phraseShownRequests++ },
                        ),
                    )
                }
                // The theme `LocaleProvider` gives follows the phone; a test of night pins it.
                if (dark) FluteAssistantTheme(darkTheme = true, content = content) else content()
            }
        }
    }

    /** A round in progress asking [midi], with the default notes chosen. */
    private fun asking(midi: Int = 60) = NotesRound(practiceNotes = StaffNotes.DEFAULT_PRACTICE, currentMidi = midi)

    /** A Hear round whose phrase is C4 then D4, with the first on the staff and the second asked. */
    private fun hearing() = asking(62).copy(game = NotesGame.HEAR, phrase = listOf(60, 62), placed = 1)

    /** A finished round with [score] notes found first time. */
    private fun over(score: Int) = asking(60).copy(
        roundOver = true,
        results = List(score) { true } + List(NotesRound.ROUND_LENGTH - score) { false },
        bestStreak = 5,
        roundMillis = 83_000L,
    )

    private val staffDescription = "Staff, press where the note goes and let go"
    private val hearStaffDescription = "Staff, press where the next note goes and let go"

    /**
     * Flames are pictures and not words: a larger text size would run five of them out of their pill,
     * which is only 92 dp wide inside, so they keep their size.
     */
    @Test
    fun the_flames_do_not_grow_with_the_text_size() {
        var fontScale by mutableFloatStateOf(1f)
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(fontScale)) {
                LocaleProvider(Locale.ENGLISH) { StreakFlames(3) }
            }
        }
        val pill = compose.onNodeWithContentDescription("Streak of 3")
        val normal = pill.getBoundsInRoot().width
        listOf(1.5f, 2f).forEach { scale ->
            compose.runOnIdle { fontScale = scale }
            compose.waitForIdle()
            val grown = pill.getBoundsInRoot().width
            assertTrue("at $scale x the pill is $grown wide, at normal text $normal", (grown - normal).value <= 1f)
        }
    }

    /** The screen at this [fontScale], as `show` has it but for the text size; the question unless [initial] says otherwise. */
    private fun showAtTextSize(fontScale: Float, locale: Locale, initial: NotesRound = asking()) {
        state = mutableStateOf(initial)
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(fontScale)) {
                LocaleProvider(locale) {
                    NotesContent(state = state.value, actions = NotesActions())
                }
            }
        }
    }

    /**
     * The screen in a window of exactly [size] (changed later through [window]), as `show` has it but for the
     * room: the test's own window is the whole emulator, with none of the bars a phone's tab has to share its
     * height with. At [fontScale] and in [locale] when a test asks.
     */
    private fun showInWindow(
        size: DpSize,
        initial: NotesRound,
        fontScale: Float = 1f,
        locale: Locale = Locale.ENGLISH,
        actions: NotesActions = NotesActions(),
    ) {
        state = mutableStateOf(initial)
        window = mutableStateOf(size)
        compose.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(window.value) then DeviceConfigurationOverride.FontScale(fontScale),
            ) {
                LocaleProvider(locale) {
                    NotesContent(state = state.value, actions = actions)
                }
            }
        }
    }

    /**
     * The staff's places follow its size (a split screen, a window dragged, a foldable): after the window changes
     * height a touch still answers the place under it. The touch's block lives on through the change, so it must
     * not keep the height it began with (the review of 2026-11-24: a touch then answered another place, a miss).
     */
    @Test
    fun a_touch_answers_the_place_under_it_after_the_staff_changes_height() {
        showInWindow(DpSize(411.dp, 800.dp), asking(62), actions = NotesActions(onNoteTapped = { tapped += it }))
        val staff = compose.onNodeWithContentDescription(staffDescription)
        fun touch(place: Int) {
            val top = staff.fetchSemanticsNode().boundsInRoot.top
            val middle = compose.onNodeWithContentDescription("Staff position $place").fetchSemanticsNode().boundsInRoot.center.y
            staff.performTouchInput {
                down(Offset(width / 4f, middle - top))
                up()
            }
        }
        touch(2) // d4, and the touch's block has begun
        val tall = staff.fetchSemanticsNode().boundsInRoot.height
        compose.runOnIdle { window.value = DpSize(411.dp, 640.dp) }
        compose.waitForIdle()
        val short = staff.fetchSemanticsNode().boundsInRoot.height
        assertTrue("the staff should be far shorter now: $tall then $short", short < tall * 0.8f)
        touch(5) // g4
        assertEquals(listOf(62, 67), tapped)
    }

    private fun layoutOf(word: String): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(word, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        return layouts.single()
    }

    private fun tagged(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true).getBoundsInRoot()

    /**
     * Everything stays on the button at this [fontScale], as on the sideways one: the word one whole line
     * 6 dp from the outline, less a pixel for rounding, and the backpack and dots inside it. "Odaberi" used
     * to break inside the word, then, only shrunk, lost its last letter under the outline, and the backpack
     * grew over the edge and pushed the dots out.
     */
    private fun assertThePickButtonHolds(fontScale: Float, locale: Locale, word: String, name: String) {
        showAtTextSize(fontScale, locale)
        val layout = layoutOf(word)
        val says = "at $fontScale x: \"$word\" is ${layout.lineCount} lines"
        assertEquals("$says, it broke", 1, layout.lineCount)
        assertTrue("$says, wider than its ${layout.size.width} px", layout.multiParagraph.maxIntrinsicWidth <= layout.size.width + 1)
        val pick = compose.onNodeWithContentDescription(name).getBoundsInRoot()
        val box = compose.onNodeWithText(word, useUnmergedTree = true).getBoundsInRoot()
        val backpack = tagged("pick_backpack")
        val dots = tagged("pick_dots")
        val least = 6f - 1f / compose.density.density
        assertTrue("$says, it ends ${pick.right - box.right} inside Pick", (pick.right - box.right).value >= least)
        assertTrue("$says, the backpack starts ${backpack.left - pick.left} inside Pick", (backpack.left - pick.left).value >= least)
        assertTrue("$says, the dots end ${pick.bottom - dots.bottom} inside Pick", pick.bottom - dots.bottom >= OutlineWidth)
    }

    /**
     * All seven letters (all fifteen notes): the end beads stay inside Pick's rounded ends, inside the outline, at this
     * [fontScale] (the final review of 2026-12-01: seven 12 dp beads ran 3 dp into the outline at twice the text, as the
     * word grows and pushes the row down into the curve). The face is the button's whole 116 x 60; its ends are half
     * circles of 30, the outline drawn inside them.
     */
    private fun assertTheEndBeadsClearTheOutline(fontScale: Float, notes: Set<Int> = StaffNotes.ALL.toSet()) {
        showAtTextSize(fontScale, Locale.ENGLISH, asking().copy(practiceNotes = notes))
        val pick = compose.onNodeWithContentDescription("Choose notes").getBoundsInRoot()
        val row = tagged("pick_dots")
        val bead = row.height.value
        val radius = pick.height.value / 2
        val inside = radius - OutlineWidth.value + 1f / compose.density.density // a pixel for rounding
        val cy = (row.top.value + row.bottom.value) / 2 - pick.top.value
        val first = row.left.value - pick.left.value + bead / 2
        val last = row.right.value - pick.left.value - bead / 2
        for ((cx, dx) in listOf(first to maxOf(0f, radius - first), last to maxOf(0f, last - (pick.width.value - radius)))) {
            val reach = hypot(dx, cy - radius) + bead / 2
            assertTrue("at $fontScale x the bead at $cx reaches $reach from its end's centre, the outline's inside is $inside", reach <= inside)
        }
    }

    @Test
    fun seven_beads_clear_picks_rounded_ends_at_normal_text() = assertTheEndBeadsClearTheOutline(1f)

    @Test
    fun seven_beads_clear_picks_rounded_ends_at_twice_the_text() = assertTheEndBeadsClearTheOutline(2f)

    @Test
    fun six_beads_clear_picks_rounded_ends_at_twice_the_text() = assertTheEndBeadsClearTheOutline(2f, setOf(60, 62, 64, 65, 67, 69))

    @Test
    fun the_pick_button_holds_at_normal_text() = assertThePickButtonHolds(1f, Locale("hr"), "Odaberi", "Odaberi note")

    @Test
    fun the_pick_button_holds_at_a_larger_text() = assertThePickButtonHolds(1.5f, Locale("hr"), "Odaberi", "Odaberi note")

    @Test
    fun the_pick_button_holds_at_the_largest_text() = assertThePickButtonHolds(2f, Locale("hr"), "Odaberi", "Odaberi note")

    @Test
    fun the_pick_button_holds_at_the_largest_text_in_english() = assertThePickButtonHolds(2f, Locale.ENGLISH, "Pick", "Choose notes")

    /**
     * The fit is for large text only: at the phone's normal text the word is as wide as the plain word in
     * the same style. By width, as `layoutInput.style` keeps the size it was given whatever `autoSize` chose.
     */
    @Test
    fun the_pick_word_keeps_its_size_at_normal_text() {
        compose.setContent {
            LocaleProvider(Locale("hr")) {
                Column {
                    Text("Odaberi", style = MaterialTheme.typography.titleMedium)
                    NotesContent(state = asking(), actions = NotesActions())
                }
            }
        }
        val (plain, onPick) = compose.onAllNodesWithText("Odaberi", useUnmergedTree = true).fetchSemanticsNodes().map { it.size.width }
        assertEquals(plain, onPick)
    }

    @Test
    fun the_two_games_are_pills_on_top_and_the_chosen_one_is_selected() {
        show(asking(60))
        val find = compose.onNodeWithText("🔎 Find")
        val hear = compose.onNodeWithText("👂 Hear")
        find.assertIsSelected()
        hear.assertIsNotSelected()
        val pills = hear.getBoundsInRoot()
        val note = compose.onNodeWithText("C4").getBoundsInRoot()
        assertTrue("the pills $pills should sit above the note $note", pills.bottom <= note.top)
        compose.onNodeWithContentDescription("Hear it again").assertDoesNotExist() // Find asks for the note itself
        hear.performClick()
        assertEquals(listOf(NotesGame.HEAR), games)

        compose.runOnIdle { state.value = hearing() }
        hear.assertIsSelected()
        find.assertIsNotSelected()
    }

    @Test
    fun hear_shows_the_speaker_bubble_in_place_of_the_note() {
        show(hearing())
        val bubble = compose.onNodeWithContentDescription("Hear it again")
        bubble.assertIsDisplayed()
        compose.onNodeWithText("D4").assertDoesNotExist() // the answer is not on screen
        bubble.performClick()
        assertEquals(1, hearAgainRequests)
    }

    @Test
    fun a_finger_on_the_staff_is_answering_and_not_asking_to_hear() {
        show(hearing())
        val staff = compose.onNodeWithContentDescription(hearStaffDescription)
        compose.onNodeWithContentDescription("Hear it again").assertIsEnabled()
        staff.performTouchInput { down(center) }
        compose.onNodeWithContentDescription("Hear it again").assertIsNotEnabled()
        staff.performTouchInput { up() }
        compose.onNodeWithContentDescription("Hear it again").assertIsEnabled()
    }

    /**
     * The place under a finger belongs to the question: when the question goes with the finger still down (the
     * round over here; a second finger on Pick would do the same), it goes too, so the next question does not
     * come back with the speaker bubble waiting and "Slide, let go" on it. Nor is the note under the finger
     * answered: the staff going away cancels the touch, and a cancelled touch answers nothing.
     */
    @Test
    fun a_finger_left_down_is_forgotten_when_the_question_goes() {
        show(hearing())
        compose.onNodeWithContentDescription(hearStaffDescription).performTouchInput { down(center) }
        compose.onNodeWithText("👆 Slide, let go").assertIsDisplayed()
        compose.runOnIdle { state.value = over(8) }
        compose.waitForIdle()
        compose.runOnIdle { state.value = hearing() }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Hear it again").assertIsEnabled()
        compose.onNodeWithText("👆 Slide, let go").assertDoesNotExist()
        assertTrue("the question went with the finger down, so nothing is answered: $tapped", tapped.isEmpty())
    }

    /**
     * A touch the system takes back (a cancel: the shade pulled down, the back gesture, the staff going away) is
     * not a lift: nothing is answered, and the place goes, so the speaker bubble is ready again.
     */
    @Test
    fun a_cancelled_touch_answers_nothing() {
        show(hearing())
        val staff = compose.onNodeWithContentDescription(hearStaffDescription)
        staff.performTouchInput { down(center) }
        compose.onNodeWithContentDescription("Hear it again").assertIsNotEnabled()
        staff.performTouchInput { cancel() }
        compose.waitForIdle()
        assertTrue("a cancelled touch answered $tapped", tapped.isEmpty())
        compose.onNodeWithContentDescription("Hear it again").assertIsEnabled()
        compose.onNodeWithText("👆 Slide, let go").assertDoesNotExist()
    }

    /** A plain touch, down and up on one place with no slide, answers that place. */
    @Test
    fun a_plain_down_and_up_answers_the_place() {
        show(asking(62))
        val staff = compose.onNodeWithContentDescription(staffDescription)
        val d4 = compose.onNodeWithContentDescription("Staff position 2").getBoundsInRoot()
        val top = staff.getBoundsInRoot().top
        val y = with(compose.density) { ((d4.top + d4.bottom) / 2 - top).toPx() }
        val x = with(compose.density) { 100.dp.toPx() }
        staff.performTouchInput {
            down(Offset(x, y))
            up()
        }
        assertEquals(listOf(62), tapped)
    }

    /**
     * The staff locks under a finger that is already down (the phrase starts playing mid-slide): the touch ends
     * there, and the place under it with it, so the speaker bubble does not wait for a lift that answers nothing
     * and "Slide, let go" does not come back when the phrase has played.
     */
    @Test
    fun a_lock_in_the_middle_of_a_slide_lets_go_of_the_place() {
        show(hearing())
        compose.onNodeWithContentDescription(hearStaffDescription).performTouchInput { down(center) }
        compose.onNodeWithContentDescription("Hear it again").assertIsNotEnabled()
        compose.runOnIdle { state.value = state.value.copy(phrasePlaying = true) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Hear it again").assertIsEnabled()
        compose.runOnIdle { state.value = state.value.copy(phrasePlaying = false) }
        compose.waitForIdle()
        compose.onNodeWithText("👆 Slide, let go").assertDoesNotExist()
        compose.onNodeWithContentDescription("Hear it again").assertIsEnabled()
    }

    /**
     * A phrase is asked for as it comes on screen and only then: the staff shown asks once; a new phrase drawn
     * while the picker covers the staff (a note toggled there, or the other game's pill) asks nothing, and the
     * picker closing on it asks, so it plays as the child sees it. The ViewModel plays each phrase once, so an
     * ask for one already heard (the picker closed on an unchanged phrase) plays nothing.
     */
    @Test
    fun a_phrase_is_asked_for_only_while_the_staff_is_on_screen() {
        show(hearing())
        compose.waitForIdle()
        assertEquals("the question shown", 1, phraseShownRequests)
        compose.onNodeWithContentDescription("Choose notes").performClick()
        compose.waitForIdle()
        assertEquals("the picker opened", 1, phraseShownRequests)
        compose.runOnIdle { state.value = state.value.copy(phraseId = state.value.phraseId + 1) }
        compose.waitForIdle()
        assertEquals("a new phrase under the picker", 1, phraseShownRequests)
        compose.onNodeWithText("OK").performClick()
        compose.waitForIdle()
        assertEquals("the picker closed on the new phrase", 2, phraseShownRequests)
    }

    /** The last note of a phrase is placed: "That's it!" while the phrase plays back as its feedback, not "Listen". */
    @Test
    fun the_last_note_of_a_phrase_says_thats_it_while_the_phrase_plays_back() {
        show(hearing().copy(solved = true, phrasePlaying = true, results = listOf(true), streak = 1))
        compose.onNodeWithText("🎉 That's it!").assertIsDisplayed()
        compose.onNodeWithText("👂 Listen").assertDoesNotExist()
    }

    /**
     * The given note and the ones placed so far sit on the staff in their letters' colours, side by side
     * and not on top of each other: E and F of E F G A with two placed, G (the note to place) not yet.
     * The centre of a head is its fill, whatever line or ledger line runs through it.
     */
    @Test
    fun hear_shows_the_given_and_placed_notes_on_the_staff() {
        needsDevice()
        show(asking(67).copy(game = NotesGame.HEAR, phrase = listOf(64, 65, 67, 69), placed = 2))
        val image = compose.onNodeWithContentDescription(hearStaffDescription).captureToImage().toPixelMap()
        val visible = StaffNotes.visiblePositions(StaffNotes.DEFAULT_PRACTICE)
        val pitch = image.height / (visible.count() + 2f)
        fun colourAt(column: Float, midi: Int): Int {
            val y = (visible.last - StaffNotes.positionOf(midi) + 1.5f) * pitch
            return image[(image.width * column).toInt(), y.toInt()].toArgb()
        }
        assertEquals("E, the given note, at the first column", NoteLetterColors[2].toArgb(), colourAt(0.26f, 64))
        assertEquals("F, placed, at the second column", NoteLetterColors[3].toArgb(), colourAt(0.42f, 65))
        assertTrue("G is still to place, so its column is bare", colourAt(0.58f, 67) != NoteLetterColors[4].toArgb())
        assertTrue("A is not asked yet, so its column is bare", colourAt(0.74f, 69) != NoteLetterColors[5].toArgb())
    }

    @Test
    fun the_staff_takes_no_answer_while_the_phrase_plays() {
        show(hearing().copy(phrasePlaying = true))
        val staff = compose.onNodeWithContentDescription(hearStaffDescription)
        val c4 = compose.onNodeWithContentDescription("Staff position 1").getBoundsInRoot()
        val d4 = compose.onNodeWithContentDescription("Staff position 2").getBoundsInRoot()
        val top = staff.getBoundsInRoot().top
        val x = with(compose.density) { 100.dp.toPx() }
        fun yOf(place: DpRect) = with(compose.density) { ((place.top + place.bottom) / 2 - top).toPx() }
        fun slide(whileDown: () -> Unit = {}) {
            staff.performTouchInput { down(Offset(x, yOf(d4))) }
            whileDown()
            staff.performTouchInput { moveTo(Offset(x, yOf(c4))) }
            staff.performTouchInput { up() }
        }

        slide {
            // With the finger down: a locked staff places nothing under it, so the bubble does not wait for it.
            compose.onNodeWithText("👆 Slide, let go").assertDoesNotExist()
            compose.onNodeWithContentDescription("Hear it again").assertIsEnabled()
        }
        assertTrue("the phrase is sounding, so nothing is answered: $tapped", tapped.isEmpty())

        compose.runOnIdle { state.value = state.value.copy(phrasePlaying = false) }
        slide()
        assertEquals(listOf(60), tapped)
    }

    @Test
    fun the_hear_staff_has_its_own_description() {
        show(hearing())
        compose.onNodeWithContentDescription(hearStaffDescription).assertExists()
        compose.onNodeWithContentDescription(staffDescription).assertDoesNotExist()

        compose.runOnIdle { state.value = asking(60) }
        compose.onNodeWithContentDescription(staffDescription).assertExists()
        compose.onNodeWithContentDescription(hearStaffDescription).assertDoesNotExist()
    }

    @Test
    fun the_pills_stay_while_choosing_notes_and_on_the_summary() {
        show(asking(60))
        compose.onNodeWithContentDescription("Choose notes").performClick()
        compose.onNodeWithText("Which notes?").assertIsDisplayed()
        compose.onNodeWithText("🔎 Find").assertIsDisplayed()
        compose.onNodeWithText("👂 Hear").assertIsDisplayed()

        compose.onNodeWithText("OK").performClick()
        compose.runOnIdle { state.value = over(8) }
        compose.onNodeWithText("🌟 Great job!").assertIsDisplayed()
        compose.onNodeWithText("🔎 Find").assertIsDisplayed()
        compose.onNodeWithText("👂 Hear").assertIsDisplayed()
    }

    /**
     * [word] stands whole on one line in the hero row at twice the text: not wider than its box, not taller
     * than the paragraph's own box, and the box no taller than the row, less a pixel for rounding. The
     * row's fixed height and `maxLines` would pass the last two by themselves.
     */
    private fun assertTheHeroWordFits(word: String) {
        val layout = layoutOf(word)
        val says = "at twice the text \"$word\" is ${layout.lineCount} lines"
        assertEquals("$says, it broke", 1, layout.lineCount)
        assertTrue(
            "$says, ${layout.multiParagraph.maxIntrinsicWidth} px wide, wider than its ${layout.size.width} px",
            layout.multiParagraph.maxIntrinsicWidth <= layout.size.width + 1,
        )
        assertTrue("$says, taller than its ${layout.size.height} px", layout.multiParagraph.height <= layout.size.height + 1)
        val box = compose.onNodeWithText(word, useUnmergedTree = true).getUnclippedBoundsInRoot()
        val row = 76.dp + (1f / compose.density.density).dp
        assertTrue("$says, its box $box is taller than the row", box.height <= row)
    }

    /**
     * Every headline the summary can have ([headlines], best first: scores 10, 8, 5 and 2, one per tier of
     * `headlineFor`) and then the picker's [title], opened with [pick], each whole in the hero row at twice the text:
     * on the emulator's 411 dp, or in a window [width] wide (360 for the narrowest phone).
     */
    private fun assertTheHeroWordsFit(locale: Locale, headlines: List<String>, title: String, pick: String, width: Dp? = null) {
        if (width == null) showAtTextSize(2f, locale, over(10)) else showInWindow(DpSize(width, 800.dp), over(10), fontScale = 2f, locale = locale)
        listOf(10, 8, 5, 2).zip(headlines).forEach { (score, headline) ->
            compose.runOnIdle { state.value = over(score) }
            compose.waitForIdle()
            assertTheHeroWordFits(headline)
        }
        compose.onNodeWithContentDescription(pick).performClick()
        assertTheHeroWordFits(title)
    }

    @Test
    fun the_picker_title_and_the_headline_fit_the_hero_row_at_twice_the_text() = assertTheHeroWordsFit(
        Locale.ENGLISH,
        listOf("🏆 Amazing!", "🌟 Great job!", "👍 Good work!", "💪 Keep practising!"),
        title = "Which notes?",
        pick = "Choose notes",
    )

    @Test
    fun the_picker_title_and_the_headline_fit_the_hero_row_at_twice_the_text_in_croatian() = assertTheHeroWordsFit(
        Locale("hr"),
        listOf("🏆 Nevjerojatno!", "🌟 Odlično!", "👍 Dobro!", "💪 Vježbaj dalje!"),
        title = "Koje note?",
        pick = "Odaberi note",
    )

    @Test
    fun the_picker_title_and_the_headline_fit_a_360_dp_phone_at_twice_the_text() = assertTheHeroWordsFit(
        Locale.ENGLISH,
        listOf("🏆 Amazing!", "🌟 Great job!", "👍 Good work!", "💪 Keep practising!"),
        title = "Which notes?",
        pick = "Choose notes",
        width = 360.dp,
    )

    @Test
    fun the_picker_title_and_the_headline_fit_a_360_dp_phone_at_twice_the_text_in_croatian() = assertTheHeroWordsFit(
        Locale("hr"),
        listOf("🏆 Nevjerojatno!", "🌟 Odlično!", "👍 Dobro!", "💪 Vježbaj dalje!"),
        title = "Koje note?",
        pick = "Odaberi note",
        width = 360.dp,
    )

    /**
     * The two game pills keep their words whole at twice the text, on a 360 dp phone and on a 411 dp one: one
     * line, not cut short with an ellipsis, not wider than the room they are given.
     */
    private fun assertThePillWordsHold(locale: Locale, words: List<String>) {
        showInWindow(DpSize(360.dp, 800.dp), asking(), fontScale = 2f, locale = locale)
        listOf(360, 411).forEach { width ->
            compose.runOnIdle { window.value = DpSize(width.dp, 800.dp) }
            compose.waitForIdle()
            words.forEach { word ->
                val layout = layoutOf(word)
                val says = "$width dp wide at twice the text, \"$word\""
                assertEquals("$says is ${layout.lineCount} lines", 1, layout.lineCount)
                assertFalse("$says is cut short", layout.isLineEllipsized(0))
                assertTrue("$says is wider than its ${layout.size.width} px", layout.multiParagraph.maxIntrinsicWidth <= layout.size.width + 1)
            }
        }
    }

    @Test
    fun the_game_pills_keep_their_words_whole_at_twice_the_text() =
        assertThePillWordsHold(Locale.ENGLISH, listOf("🔎 Find", "👂 Hear", "🎈 Hold"))

    @Test
    fun the_game_pills_keep_their_words_whole_at_twice_the_text_in_croatian() =
        assertThePillWordsHold(Locale("hr"), listOf("🔎 Nađi", "👂 Slušaj", "🎈 Drži"))

    @Test
    fun the_feedback_line_says_listen_while_the_phrase_plays() {
        show(hearing().copy(phrasePlaying = true))
        compose.onNodeWithText("👂 Listen").assertIsDisplayed()

        // The staff is locked then, so nothing else is said over it.
        compose.runOnIdle { state.value = state.value.copy(wrongTaps = setOf(60), lastWrongTap = 60) }
        compose.onNodeWithText("👂 Listen").assertIsDisplayed()
        compose.onNodeWithText("🙈 Try again").assertDoesNotExist()

        compose.runOnIdle { state.value = state.value.copy(phrasePlaying = false) }
        compose.onNodeWithText("🙈 Try again").assertIsDisplayed()
        compose.onNodeWithText("👂 Listen").assertDoesNotExist()
    }

    /**
     * Hear's line under the staff asks while nothing else is said: "Find the next note" at rest, "Listen" while
     * the phrase plays (the staff takes no answer then), nothing in Find. In Croatian "Slušaj" is also the Hear
     * pill's word, so the line is counted by what the pill alone already gives, not by there being one node.
     */
    private fun assertTheHearPromptAsksForTheNextNote(locale: Locale, prompt: String, listen: String) {
        show(hearing(), locale)
        compose.onNodeWithText(prompt).assertIsDisplayed()
        val pill = compose.onAllNodesWithText(listen).fetchSemanticsNodes().size

        compose.runOnIdle { state.value = state.value.copy(phrasePlaying = true) }
        compose.onAllNodesWithText(listen).assertCountEquals(pill + 1)
        compose.onNodeWithText(prompt).assertDoesNotExist()

        compose.runOnIdle { state.value = asking(60) }
        compose.onNodeWithText(prompt).assertDoesNotExist()
        compose.onAllNodesWithText(listen).assertCountEquals(pill)
    }

    @Test
    fun hear_asks_for_the_next_note_while_waiting() =
        assertTheHearPromptAsksForTheNextNote(Locale.ENGLISH, "❓ Find the next note", "👂 Listen")

    @Test
    fun hear_asks_for_the_next_note_while_waiting_in_croatian() =
        assertTheHearPromptAsksForTheNextNote(Locale("hr"), "❓ Nađi sljedeću notu", "👂 Slušaj")

    /**
     * The staff's pixels read by the staff's own formula (the same as `hear_shows_the_given_and_placed_notes_on_the_staff`):
     * a place is the height over the visible places plus two, and the middle of a place is
     * `(visible.last - position + 1.5)` pitches from the top. The default notes are chosen, so the places are 0 to 11,
     * the odd ones tinted and the even ones (the lines among them) bare. The light theme is assumed, as the rest of the file does.
     */
    private class StaffPixels(private val image: PixelMap, val pxPerDp: Float) {
        private val visible = StaffNotes.visiblePositions(StaffNotes.DEFAULT_PRACTICE)
        val pitch = image.height / (visible.count() + 2f)

        /** The staff's height in pitches: the visible places and the margin over and under them. */
        val totalPitches = visible.count() + 2f

        /** The pixel at ([x], [y]). */
        operator fun get(x: Int, y: Int): Color = image[x, y]

        /** The pixel [dy] pitches under the middle of [position]'s place, at [x] pixels from the left. */
        fun atX(x: Float, position: Int, dy: Float = 0f): Color = image[x.toInt(), middleOf(position, dy).toInt()]

        /** The row, in pixels, [dy] pitches under the middle of [position]'s place. */
        fun middleOf(position: Int, dy: Float = 0f): Float = (visible.last - position + 1.5f + dy) * pitch

        /** The bottom edge, in pixels, of a slot: the bottom of the lowest place. */
        val slotBottom = (visible.last - visible.first + 2f) * pitch

        /** The pixel [dx] pitches right of [column] of the width, [dy] pitches under the middle of [position]'s place. */
        fun at(column: Float, position: Int, dy: Float = 0f, dx: Float = 0f): Color =
            image[(image.width * column + dx * pitch).toInt(), ((visible.last - position + 1.5f + dy) * pitch).toInt()]

        val width = image.width

        /** The pixels at [column] of the width, from [near] to [far] pitches over the middle of [position]'s place. */
        fun columnAbove(column: Float, position: Int, near: Float, far: Float): List<Color> {
            val x = (image.width * column).toInt()
            return (middleOf(position, -far).toInt()..middleOf(position, -near).toInt()).map { image[x, it] }
        }

        /** Whether any pixel with x in [xs], from [top] to [bottom] pitches from the staff's top, is [match]. */
        fun anyIn(xs: IntRange, top: Float, bottom: Float, match: (Color) -> Boolean): Boolean =
            (((top * pitch).toInt())..((bottom * pitch).toInt())).any { y -> xs.any { x -> match(image[x, y]) } }

        /** Whether any pixel within half a pitch either side of [column], from [top] to [bottom] pitches from the staff's top, is [match]. */
        fun any(column: Float, top: Float, bottom: Float, match: (Color) -> Boolean): Boolean =
            anyIn((width * column - pitch / 2).toInt()..(width * column + pitch / 2).toInt(), top, bottom, match)

        /** A slot's half width in pixels, as `NoteStaff` has it: a pitch, or 0.42 of a column step where that is less. */
        val slotHalf = minOf(pitch, width * 0.16f * 0.42f)
    }

    private fun staffPixels(description: String = hearStaffDescription): StaffPixels {
        val staff = compose.onNodeWithContentDescription(description)
        val image = staff.captureToImage().toPixelMap()
        // The pixels per dp of the capture: a forced size may scale the density, so it is not the device's.
        return StaffPixels(image, image.width / staff.getBoundsInRoot().width.value)
    }

    /** Yellow over white or over the tint: the blue falls well under the red and the green. */
    private fun isYellowish(c: Color) = c.blue < c.red - 0.1f && c.blue < c.green - 0.1f

    /** The ❓'s own red, strong. */
    private fun isRed(c: Color) = c.red > 0.6f && c.green < 0.4f && c.blue < 0.4f

    /** The ❓ faded over white: pink, the red clear of the green and the blue. */
    private fun isReddish(c: Color) = c.red > c.green + 0.15f && c.red > c.blue + 0.15f

    /**
     * What a child sees of the note still to find (the first child test, 2026-11-09: "why first one is marked and
     * second is not"): E F G A with the E given is a pale yellow capsule in the second column, from the staff's top
     * place to its bottom one, with a ❓ in it, and fainter ones, no fill and a pale ❓, for the notes after it. The spot
     * sampled is the white half of the D line's place (8), clear of the line, the ❓ and every head; in the given note's
     * column it is the F line's place (10), over the clef, which lies under the first column (Hear's notes pass over it).
     */
    @Test
    fun the_note_to_find_has_a_slot_and_later_notes_fainter_ones() {
        needsDevice()
        show(asking(65).copy(game = NotesGame.HEAR, phrase = listOf(64, 65, 67, 69), placed = 1))
        val staff = staffPixels()
        val bare = staff.at(0.9f, 8, 0.3f)
        assertFalse("the staff there is plain: $bare", isYellowish(bare))

        assertTrue("inside the slot of the note to find: ${staff.at(0.42f, 8, 0.3f)}", isYellowish(staff.at(0.42f, 8, 0.3f)))
        assertEquals("the given note's column, away from its head and the clef, is the plain staff", bare, staff.at(0.26f, 10, 0.3f))
        assertEquals("inside a later slot there is no fill", bare, staff.at(0.74f, 8, 0.3f))

        // From the staff's top place to its bottom one, and no further: the margins above and below stay plain.
        assertTrue("the top place is inside the slot", isYellowish(staff.at(0.42f, 11)))
        assertTrue("the bottom place is inside the slot", isYellowish(staff.at(0.42f, 1)))
        assertFalse("the margin above the staff is plain", isYellowish(staff.at(0.42f, 11, -0.9f)))
        assertFalse("the margin below the staff is plain", isYellowish(staff.at(0.42f, 0, 0.9f)))

        // The ❓ in the middle: strong red in the slot of the note to find, faded in a later one.
        assertTrue("the slot of the note to find has a ❓", staff.any(0.42f, 6f, 8f, ::isRed))
        assertTrue("a later slot has a ❓", staff.any(0.74f, 6f, 8f, ::isReddish))
        assertFalse("a later slot's ❓ is faded, not red", staff.any(0.74f, 6f, 8f, ::isRed))
    }

    /**
     * A miss puts its cross, and the arrow, into the slot's place, so the ❓ steps aside: the current slot's ❓ and the later
     * ones' are not drawn while a wrong tap stands, and the capsules stay. The wrong place is a low one (D4) so the
     * cross and the arrow are nowhere near the ❓'s rows.
     */
    @Test
    fun a_miss_takes_the_question_marks_off_the_slots_and_keeps_the_capsules() {
        needsDevice()
        show(asking(65).copy(game = NotesGame.HEAR, phrase = listOf(64, 65, 67, 69), placed = 1))
        val rest = staffPixels()
        assertTrue("the slot of the note to find has its ❓ at rest", rest.any(0.42f, 6f, 8f, ::isRed))
        assertTrue("a later slot has its ❓ at rest", rest.any(0.58f, 6f, 8f, ::isReddish))
        assertTrue("the last slot has its ❓ at rest", rest.any(0.74f, 6f, 8f, ::isReddish))

        compose.runOnIdle { state.value = state.value.copy(wrongTaps = setOf(62), lastWrongTap = 62) }
        compose.waitForIdle()
        val missed = staffPixels()
        assertFalse("no ❓ in the slot of the note to find after a miss", missed.any(0.42f, 6f, 8f, ::isRed))
        assertFalse("no ❓ in a later slot after a miss", missed.any(0.58f, 6f, 8f, ::isReddish))
        assertFalse("no ❓ in the last slot after a miss", missed.any(0.74f, 6f, 8f, ::isReddish))
        assertTrue("the capsule of the note to find stays: ${missed.at(0.42f, 8, 0.3f)}", isYellowish(missed.at(0.42f, 8, 0.3f)))
    }

    /**
     * At night the slot of the note to find is outlined in the text colour (white), as the staff's lines are, and not in
     * the outline colour, which is almost the card's own navy there: its left edge has bright pixels in a stretch of rows
     * clear of the lines.
     */
    @Test
    fun the_slot_of_the_note_to_find_has_a_bright_outline_at_night() {
        needsDevice()
        show(hearing(), dark = true)
        val staff = staffPixels()
        val edge = staff.width * 0.58f - staff.slotHalf
        assertTrue(
            "the left edge of the slot stands out on the dark card",
            staff.anyIn((edge - 6).toInt()..(edge + 6).toInt(), 3.0f, 4.2f) { it.luminance() > 0.6f },
        )
    }

    /**
     * The dashed ledger stub of the far place (C4's, here) that stands in the column of the note to find stays inside the
     * slot: it used to poke out at the capsule's rounded end, where the capsule is narrower than its half width. The
     * window is wide and short enough for a slot as wide as a place (a pitch to each side), where the end is most rounded.
     * The stub's start is the sample: a dashed line always begins with a dash, so the left end is there whatever the
     * window, where the right end's dash phase depends on the length (it can end in a gap and show nothing). From the
     * stub's start to just clear of the capsule's outline, row by row over the stub's thickness, nothing dark may stand
     * (the outline's reach is worked out for each row: it leans out where the end curves). The given note is E4, whose
     * head has no ledger line, so nothing else is dark there. The stub itself must still be drawn, inside the slot.
     */
    @Test
    fun the_far_places_stub_stays_inside_the_slot() {
        needsDevice()
        showInWindow(DpSize(640.dp, 760.dp), asking(62).copy(game = NotesGame.HEAR, phrase = listOf(64, 62), placed = 1))
        compose.waitForIdle()
        val staff = staffPixels()
        val centre = staff.width * 0.58f
        val r = staff.slotHalf
        assertTrue("this window is too small for a slot as wide as a place: $r px against a pitch of ${staff.pitch}", r >= staff.pitch - 1f)
        val stroke = 1.5f * staff.pxPerDp
        val rows = (staff.middleOf(0) - stroke + 1f).toInt()..(staff.middleOf(0) + stroke - 1f).toInt()

        var examined = 0
        for (y in rows) {
            val d = staff.slotBottom - y
            // Where the outline's outer edge is on this row: the circle of the rounded end, a stroke wider.
            val outer = if (d < r) sqrt((r + stroke) * (r + stroke) - (r - d) * (r - d)) else r + stroke
            val poke = (centre - staff.pitch).toInt()..(centre - outer - 2f).toInt()
            examined += poke.count()
            assertFalse(
                "the stub pokes out of the slot at row $y, $d px over the capsule's bottom",
                poke.any { x -> staff[x, y].luminance() < 0.7f },
            )
        }
        assertTrue("this window is too small to show a stub poking out: $examined px looked at", examined >= 10)

        val middle = (centre - r / 2).toInt()..(centre + r / 2).toInt()
        assertTrue("the stub is still drawn inside the slot", rows.any { y -> middle.any { x -> staff[x, y].luminance() < 0.7f } })
    }

    /**
     * Hear's prompt in the one line of the upright screen at twice the text, on the narrowest phone and the one the
     * emulator is: whole, not cut at the end (the line is as wide as its words, not wider than the room it has).
     */
    private fun assertTheHearPromptHoldsAtTwiceTheText(locale: Locale, prompt: String) {
        showInWindow(DpSize(360.dp, 800.dp), hearing(), fontScale = 2f, locale = locale)
        listOf(360, 411).forEach { width ->
            compose.runOnIdle { window.value = DpSize(width.dp, 800.dp) }
            compose.waitForIdle()
            val layout = layoutOf(prompt)
            val says = "$width dp wide at twice the text, \"$prompt\""
            assertEquals("$says is ${layout.lineCount} lines", 1, layout.lineCount)
            assertFalse("$says is cut short", layout.isLineEllipsized(0))
            assertTrue(
                "$says is ${layout.multiParagraph.maxIntrinsicWidth} px wide, wider than its ${layout.size.width} px",
                layout.multiParagraph.maxIntrinsicWidth <= layout.size.width + 1,
            )
        }
    }

    @Test
    fun the_hear_prompt_holds_at_twice_the_text() = assertTheHearPromptHoldsAtTwiceTheText(Locale.ENGLISH, "❓ Find the next note")

    @Test
    fun the_hear_prompt_holds_at_twice_the_text_in_croatian() = assertTheHearPromptHoldsAtTwiceTheText(Locale("hr"), "❓ Nađi sljedeću notu")

    /**
     * The sound lights its note: the given head gets a halo while it sounds (0.6 of a pitch above its middle, outside
     * the head and inside the halo, is yellow, and only then), the slot of the note after it turns a stronger yellow
     * while that one sounds, and the halo moves on with the sound. This window is the whole emulator, taller than a
     * phone with its bars: a pitch is 42 dp and the next capsule's edge 31 dp from the head, so the halo is capped
     * there (`the_halo_stops_at_the_next_capsule`) and the spot is within the cap, not at 0.8 of a pitch as it was
     * while the halo overran the capsule.
     */
    @Test
    fun the_note_sounding_lights_up() {
        needsDevice()
        show(asking(64).copy(game = NotesGame.HEAR, phrase = listOf(62, 64), placed = 1))
        val rest = staffPixels()
        assertFalse("no halo at rest: ${rest.at(0.42f, 1, dy = -0.6f)}", isYellowish(rest.at(0.42f, 1, dy = -0.6f)))
        val restBlue = rest.at(0.58f, 8, 0.3f).blue
        assertTrue("the slot has its pale yellow at rest", isYellowish(rest.at(0.58f, 8, 0.3f)))

        compose.runOnIdle { state.value = state.value.copy(phrasePlaying = true, sounding = 0) }
        compose.waitForIdle()
        val first = staffPixels()
        assertTrue("the given note sounds, so its halo is yellow: ${first.at(0.42f, 1, dy = -0.6f)}", isYellowish(first.at(0.42f, 1, dy = -0.6f)))
        assertEquals("the slot is at rest while the first note sounds", restBlue, first.at(0.58f, 8, 0.3f).blue, 0.02f)

        compose.runOnIdle { state.value = state.value.copy(sounding = 1) }
        compose.waitForIdle()
        val second = staffPixels()
        assertFalse("the halo went on with the sound", isYellowish(second.at(0.42f, 1, dy = -0.6f)))
        val lit = second.at(0.58f, 8, 0.3f)
        assertTrue("the slot of the second note is a stronger yellow: blue $restBlue at rest, ${lit.blue} lit", lit.blue < restBlue - 0.1f)
    }

    /**
     * The halo is a pitch round its head, but never reaches the next capsule: on a narrow staff the next column is
     * nearer than a pitch plus the slot's half width, and it met the capsule's edge. F G A B with the F given and
     * sounding, the G's slot next to it: a pixel just inside that slot's near edge, in the F's row, is the slot's own
     * pale yellow, as its mirror just inside the far edge is (the row is clear of the ❓). The halo still shows round
     * the F, above its head.
     */
    @Test
    fun the_halo_stops_at_the_next_capsule() {
        needsDevice()
        showInWindow(
            DpSize(320.dp, 900.dp),
            asking(67).copy(game = NotesGame.HEAR, phrase = listOf(65, 67, 69, 71), placed = 1, sounding = 0, phrasePlaying = true),
        )
        compose.waitForIdle()
        val staff = staffPixels()
        val room = staff.width * 0.16f - staff.slotHalf // from the F's middle to the capsule's near edge
        assertTrue(
            "this window is too wide for a halo to reach the capsule: room $room px, pitch ${staff.pitch}",
            staff.pitch - room >= 0.25f * staff.pitch,
        )
        val capsule = staff.width * 0.42f
        val depth = 0.12f * staff.pitch
        val near = staff.atX(capsule - staff.slotHalf + depth, 3)
        val far = staff.atX(capsule + staff.slotHalf - depth, 3)
        assertEquals("red inside the near edge: $near, the far edge $far", far.red, near.red, 0.03f)
        assertEquals("green inside the near edge: $near, the far edge $far", far.green, near.green, 0.03f)
        assertEquals("blue inside the near edge: $near, the far edge $far", far.blue, near.blue, 0.03f)
        assertTrue("the slot has its pale yellow there: $far", isYellowish(far))

        assertTrue("the halo still shows round the F, over its head", staff.columnAbove(0.26f, 3, 0.5f, 0.7f).any(::isYellowish))
    }

    /**
     * Where there is room the halo is still a whole pitch: on a phone with its bars (a shorter staff, so a smaller
     * pitch) the next capsule is further than a pitch from the head, and 0.9 of a pitch to the side of the D, outside
     * the head and just inside a pitch, is yellow while it sounds.
     */
    @Test
    fun the_halo_is_a_whole_pitch_where_there_is_room() {
        needsDevice()
        showInWindow(
            DpSize(411.dp, 640.dp),
            asking(64).copy(game = NotesGame.HEAR, phrase = listOf(62, 64), placed = 1, sounding = 0, phrasePlaying = true),
        )
        compose.waitForIdle()
        val staff = staffPixels()
        val room = staff.width * 0.16f - staff.slotHalf
        assertTrue("this window is too tall for a halo with room: room $room px, pitch ${staff.pitch}", room >= 1.1f * staff.pitch)
        val side = staff.at(0.42f, 1, dx = -0.9f)
        assertTrue("0.9 of a pitch from the sounding head is inside its halo: $side", isYellowish(side))
        assertFalse("1.15 pitches from it is outside: ${staff.at(0.42f, 1, dx = -1.15f)}", isYellowish(staff.at(0.42f, 1, dx = -1.15f)))
    }

    /**
     * The playback after the last note is that note's feedback, and it lights the child's own notes as the others: with
     * the phrase solved the found note stands where its slot was, and while it sounds its halo shows (0.6 of a pitch
     * above its middle, outside the head and clear of the ✨, is yellow) and while the first note sounds, or nothing,
     * it does not.
     */
    @Test
    fun the_playback_after_the_last_note_lights_the_found_note() {
        needsDevice()
        val done = hearing().copy(solved = true, phrasePlaying = true) // C4 D4, the last index is 1
        show(done)
        val halo = { staffPixels().at(0.58f, 1, dy = -0.6f) }
        assertFalse("no halo while nothing sounds: ${halo()}", isYellowish(halo()))

        compose.runOnIdle { state.value = done.copy(sounding = 0) }
        compose.waitForIdle()
        assertFalse("no halo on the found note while the first one sounds: ${halo()}", isYellowish(halo()))

        compose.runOnIdle { state.value = done.copy(sounding = 1) }
        compose.waitForIdle()
        assertTrue("the found note sounds, so its halo is yellow: ${halo()}", isYellowish(halo()))

        compose.runOnIdle { state.value = done.copy(sounding = null) }
        compose.waitForIdle()
        assertFalse("the halo goes out with the sound: ${halo()}", isYellowish(halo()))
    }

    /**
     * A found note is the music font's filled head (since 2026-11-24, the user's pick B): its letter's colour with an ink
     * edge, which keeps an E in sight on the yellow bands and halo (E a yellow until 2026-12-01, a gold since), by day and
     * at night.
     */
    @Test
    fun a_found_note_is_its_letters_colour_with_an_ink_edge() = assertFoundNoteLook(dark = false)

    @Test
    fun a_found_note_is_its_letters_colour_with_an_ink_edge_at_night() = assertFoundNoteLook(dark = true)

    private fun assertFoundNoteLook(dark: Boolean) {
        needsDevice()
        show(asking(64).copy(solved = true), dark = dark)
        val outline = if (dark) DarkFluteColors.outline else LightFluteColors.outline
        val staff = staffPixels(staffDescription)
        assertTrue("dark $dark: the head is E's colour", staff.at(0.5f, 2).isNear(NoteLetterColors[2], 0.08f))
        assertTrue("dark $dark: an ink edge over the head", staff.columnAbove(0.5f, 2, 0.3f, 0.65f).any { it.isNear(outline, 0.08f) })
    }

    /**
     * An E sounding on its yellow halo (the plan's first review focus, when E was yellow; a gold since 2026-12-01): up the
     * column from its middle, E's colour,
     * then the ink edge, then the halo's yellow, so the head stays apart from the halo, by day and at night. Hear's
     * given E with the phrase playing and the E sounding.
     */
    @Test
    fun a_sounding_e_keeps_its_ink_edge_on_the_halo() = assertEOnHalo(dark = false)

    @Test
    fun a_sounding_e_keeps_its_ink_edge_on_the_halo_at_night() = assertEOnHalo(dark = true)

    private fun assertEOnHalo(dark: Boolean) {
        needsDevice()
        show(asking(65).copy(game = NotesGame.HEAR, phrase = listOf(64, 65), placed = 1, sounding = 0, phrasePlaying = true), dark = dark)
        val outline = if (dark) DarkFluteColors.outline else LightFluteColors.outline
        val staff = staffPixels()
        val column = phraseColumns(2)[0]
        assertTrue("dark $dark: the head is E's colour", staff.at(column, 2).isNear(NoteLetterColors[2], 0.08f))
        assertTrue("dark $dark: an ink edge over the head", staff.columnAbove(column, 2, 0.3f, 0.65f).any { it.isNear(outline, 0.08f) })
        assertTrue("dark $dark: the halo's yellow over the edge", staff.columnAbove(column, 2, 0.55f, 0.75f).any(::isYellowish))
    }

    /**
     * The clef is the music font's, faint (since 2026-11-24): somewhere left of the first column it is the muted ink at
     * 0.3 over the bare staff, and nowhere there, off the lines, is it the muted ink at full strength.
     */
    @Test
    fun the_clef_is_drawn_faint() {
        needsDevice()
        show(asking(67))
        val staff = staffPixels(staffDescription)
        val muted = LightFluteColors.mutedText
        val bare = staff.at(0.9f, 8, 0.3f)
        val faint = Color(
            bare.red * 0.7f + muted.red * 0.3f, bare.green * 0.7f + muted.green * 0.3f, bare.blue * 0.7f + muted.blue * 0.3f,
        )
        val lines = StaffNotes.LINE_POSITIONS.map { staff.middleOf(it) }
        val pixels = (0 until (staff.width * 0.25f).toInt()).flatMap { x ->
            (staff.middleOf(10).toInt()..staff.middleOf(0).toInt())
                .filter { y -> lines.none { abs(it - y) < 0.12f * staff.pitch } }
                .map { y -> staff[x, y] }
        }
        assertTrue("the clef's faint ink is there", pixels.count { it.isNear(faint, 0.03f) } > 20)
        assertTrue("nothing there is the muted ink at full strength", pixels.none { it.isNear(muted, 0.1f) })
    }

    /**
     * Find has one note and no phrase: its column holds the slot (the pale yellow capsule and its ❓) while the note
     * is asked, since 2026-11-10, and neither once it is found; it has no halo either way.
     */
    @Test
    fun find_draws_its_slot_until_its_note_is_found() {
        needsDevice()
        // The bare half of the D line's place, far from the G: inside the capsule, clear of the ❓ and the note.
        fun spot() = staffPixels(staffDescription).at(0.5f, 8, 0.3f)
        fun mark() = staffPixels(staffDescription).let { it.any(0.5f, 0f, it.totalPitches - 0.1f, ::isRed) }
        show(asking(67))
        assertTrue("asking: the column is the slot's pale yellow away from the note: ${spot()}", isYellowish(spot()))
        assertTrue("asking: a ❓ in the column", mark())

        compose.runOnIdle { state.value = state.value.copy(solved = true) }
        compose.waitForIdle()
        assertFalse("solved: nothing yellow in the column away from the note: ${spot()}", isYellowish(spot()))
        assertFalse("solved: no ❓ down the column", mark())
    }

    /** A finger down is answering: the line says how, not what, and the ❓ gives way to the see-through note. */
    @Test
    fun the_question_mark_gives_way_to_the_finger() {
        needsDevice()
        show(hearing())
        val prompt = "❓ Find the next note"
        compose.onNodeWithText(prompt).assertIsDisplayed()
        assertTrue("the slot of the note to find has a ❓ at rest", staffPixels().any(0.58f, 6f, 8f, ::isRed))

        val staff = compose.onNodeWithContentDescription(hearStaffDescription)
        staff.performTouchInput { down(center) }
        compose.onNodeWithText("👆 Slide, let go").assertIsDisplayed()
        compose.onNodeWithText(prompt).assertDoesNotExist()
        assertFalse("no ❓ in the slot while a finger is down", staffPixels().any(0.58f, 6f, 8f, ::isRed))

        staff.performTouchInput { up() }
        compose.onNodeWithText(prompt).assertIsDisplayed()
    }

    @Test
    fun shows_the_note_name_as_the_whole_question() {
        show(asking(60))
        compose.onNodeWithText("🔎 Find").assertIsDisplayed()
        compose.onNodeWithText("C4").assertIsDisplayed()
        compose.onNodeWithText("🎉 That's it!").assertDoesNotExist()
        compose.onNodeWithContentDescription(staffDescription).assertExists()
        compose.onNodeWithContentDescription("Round progress, 0 of 10 notes").assertExists()
    }

    @Test
    fun the_pick_button_sits_beside_the_note_name() {
        show(asking(60))
        val name = compose.onNodeWithText("C4").getBoundsInRoot()
        val button = compose.onNodeWithContentDescription("Choose notes").getBoundsInRoot()
        assertTrue("button $button should be right of the name $name", button.left >= name.right)
        val nameMiddle = (name.top + name.bottom) / 2
        assertTrue("button $button should share the name's row $name", button.top <= nameMiddle && button.bottom >= nameMiddle)
        compose.onNodeWithText("Pick").assertIsDisplayed()
    }

    /**
     * The feedback line stands right under the game pills and over the hero row's buttons since 2026-11-18 (the user: "move
     * ... below buttons find and hear"; "idea is to make all tabs and views with same structure or order of elements"):
     * the words, then the buttons, then the staff, and the round's stars last.
     */
    @Test
    fun the_feedback_stands_under_the_game_pills_and_over_the_buttons_and_the_staff() {
        show(asking(60).copy(wrongTaps = setOf(62), lastWrongTap = 62))
        val find = compose.onNodeWithText("🔎 Find").getBoundsInRoot()
        val pick = compose.onNodeWithContentDescription("Choose notes").getBoundsInRoot()
        val staff = compose.onNodeWithContentDescription(staffDescription).getBoundsInRoot()
        val feedback = compose.onNodeWithText("🙈 Try again").getBoundsInRoot()
        val stars = compose.onNodeWithContentDescription("Round progress, 0 of 10 notes").getBoundsInRoot()
        assertTrue("feedback $feedback should be under the Find pill $find", feedback.top >= find.bottom)
        assertTrue("the Pick button $pick should be under the feedback $feedback", pick.top >= feedback.bottom)
        assertTrue("the staff $staff should be under the Pick button $pick", staff.top >= pick.bottom)
        assertTrue("stars $stars should be under the staff $staff", stars.top >= staff.bottom)
    }

    /** Hear's line is in the same place: under the game pills and over the speaker bubble. */
    @Test
    fun hears_prompt_stands_under_the_game_pills_and_over_the_speaker() {
        show(hearing())
        val hear = compose.onNodeWithText("👂 Hear").getBoundsInRoot()
        val speaker = compose.onNodeWithContentDescription("Hear it again").getBoundsInRoot()
        val prompt = compose.onNodeWithText("❓ Find the next note").getBoundsInRoot()
        assertTrue("the prompt $prompt should be under the Hear pill $hear", prompt.top >= hear.bottom)
        assertTrue("the speaker $speaker should be under the prompt $prompt", speaker.top >= prompt.bottom)
    }

    /** The picker and the summary have no feedback line: it says what to do with a note asked for. */
    @Test
    fun the_summary_has_no_feedback_line() {
        show(over(10))
        compose.onNodeWithText("👆 Slide, let go").assertDoesNotExist()
    }

    @Test
    fun tapping_a_staff_position_reports_its_note() {
        show(asking(60).copy(practiceNotes = StaffNotes.DEFAULT_PRACTICE + 84))
        compose.onNodeWithContentDescription("Staff position 1").performClick()
        compose.onNodeWithContentDescription("Staff position 15").performClick()
        assertEquals(listOf(60, 84), tapped)
    }

    @Test
    fun a_finger_on_the_staff_places_the_note_and_letting_go_answers() {
        show(asking(60))
        val c4 = compose.onNodeWithContentDescription("Staff position 1").getBoundsInRoot()
        val d4 = compose.onNodeWithContentDescription("Staff position 2").getBoundsInRoot()
        val staff = compose.onNodeWithContentDescription(staffDescription)
        val top = staff.getBoundsInRoot().top
        val x = with(compose.density) { 100.dp.toPx() }
        fun yOf(place: DpRect) = with(compose.density) { ((place.top + place.bottom) / 2 - top).toPx() }

        staff.performTouchInput { down(Offset(x, yOf(d4))) }
        compose.onNodeWithText("👆 Slide, let go").assertIsDisplayed()
        assertTrue("nothing is answered while the finger is down", tapped.isEmpty())
        staff.performTouchInput { moveTo(Offset(x, yOf(c4))) }
        staff.performTouchInput { up() }
        assertEquals(listOf(60), tapped)
    }

    /**
     * Find says how to answer before the first touch, as Hear's line does: a staff that says nothing reads as
     * nothing to do (the first child test of Hear, 2026-11-09, and Find had the same blank line).
     */
    @Test
    fun find_says_how_to_answer_before_the_first_touch() {
        show(asking())
        compose.onNodeWithText("👆 Slide, let go").assertIsDisplayed()
    }

    @Test
    fun find_says_how_to_answer_in_croatian() {
        show(asking(), Locale("hr"))
        compose.onNodeWithText("👆 Povuci i pusti").assertIsDisplayed()
    }

    /** Find's one column has the slot Hear's columns have: the ❓ in the middle of the staff, until a finger is down. */
    @Test
    fun find_has_a_slot_for_the_note_to_find() {
        needsDevice()
        show(asking())
        assertTrue("Find's column has a ❓ at rest", staffPixels(staffDescription).any(0.5f, 6f, 8f, ::isRed))
        compose.onNodeWithContentDescription(staffDescription).performTouchInput { down(center) }
        assertFalse("no ❓ while a finger is down", staffPixels(staffDescription).any(0.5f, 6f, 8f, ::isRed))
    }

    // ---- The phone's Back ----

    @Test
    fun back_closes_the_picker_as_ok_does() {
        show(asking())
        assertFalse("with the staff on screen Back is the phone's", back.taken(compose))
        compose.onNodeWithContentDescription("Choose notes").performClick()
        compose.onNodeWithText("Which notes?").assertIsDisplayed()
        back.press(compose)
        compose.onNodeWithText("Which notes?").assertDoesNotExist()
        compose.onNodeWithContentDescription(staffDescription).assertIsDisplayed()
        assertFalse(back.taken(compose))
    }

    @Test
    fun sliding_off_the_staff_answers_nothing() {
        show(asking(60))
        val staff = compose.onNodeWithContentDescription(staffDescription)
        staff.performTouchInput { down(center) }
        staff.performTouchInput { moveTo(Offset(centerX, -200f)) }
        staff.performTouchInput { up() }
        assertTrue("a slide off the staff is a change of mind", tapped.isEmpty())
    }

    /** Every fifth flame sets off a small burst over the staff; the streak in between, or none, does not. */
    @Test
    fun five_flames_set_off_a_burst_and_four_do_not() {
        show(asking(60).copy(streak = 5))
        compose.onNodeWithTag("streak_burst", useUnmergedTree = true).assertExists()

        compose.runOnIdle { state.value = state.value.copy(streak = 4) }
        compose.onNodeWithTag("streak_burst", useUnmergedTree = true).assertDoesNotExist()

        compose.runOnIdle { state.value = state.value.copy(streak = 10) }
        compose.onNodeWithTag("streak_burst", useUnmergedTree = true).assertExists()
    }

    /** The burst is drawn over the staff but takes no touch: the slide that answers goes through to it. */
    @Test
    fun the_burst_does_not_take_the_slide() {
        show(asking(60).copy(streak = 5))
        compose.onNodeWithTag("streak_burst", useUnmergedTree = true).assertExists()
        val c4 = compose.onNodeWithContentDescription("Staff position 1").getBoundsInRoot()
        val d4 = compose.onNodeWithContentDescription("Staff position 2").getBoundsInRoot()
        val staff = compose.onNodeWithContentDescription(staffDescription)
        val top = staff.getBoundsInRoot().top
        val x = with(compose.density) { 100.dp.toPx() }
        fun yOf(place: DpRect) = with(compose.density) { ((place.top + place.bottom) / 2 - top).toPx() }

        staff.performTouchInput { down(Offset(x, yOf(d4))) }
        compose.onNodeWithText("👆 Slide, let go").assertIsDisplayed()
        staff.performTouchInput { moveTo(Offset(x, yOf(c4))) }
        staff.performTouchInput { up() }
        assertEquals(listOf(60), tapped)
    }

    @Test
    fun ledger_places_outside_the_staff_appear_only_for_chosen_notes() {
        show(asking(62).copy(practiceNotes = setOf(62, 64, 65))) // nothing below or above the staff
        compose.onNodeWithContentDescription("Staff position 1").assertDoesNotExist() // c1
        compose.onNodeWithContentDescription("Staff position 2").assertExists() // d1, the space under the staff
        compose.onNodeWithContentDescription("Staff position 12").assertExists() // g2, the space above it
        compose.onNodeWithContentDescription("Staff position 13").assertDoesNotExist() // a2

        compose.runOnIdle { state.value = state.value.copy(practiceNotes = setOf(62, 84)) } // c3 chosen
        compose.onNodeWithContentDescription("Staff position 13").assertExists()
        compose.onNodeWithContentDescription("Staff position 15").assertExists()
        compose.onNodeWithContentDescription("Staff position 1").assertDoesNotExist()
    }

    @Test
    fun the_staff_takes_the_height_left_on_the_screen() {
        show(asking(60))
        val staff = compose.onNodeWithContentDescription(staffDescription).getBoundsInRoot()
        val stars = compose.onNodeWithContentDescription("Round progress, 0 of 10 notes").getBoundsInRoot()
        assertTrue("staff $staff should be far taller than a fixed 390 dp", staff.height >= 450.dp)
        assertTrue("stars $stars should sit at the bottom, under the staff $staff", stars.top >= staff.bottom)
    }

    @Test
    fun places_stack_in_one_column_with_room_between_them() {
        show(asking(60))
        val c4 = compose.onNodeWithContentDescription("Staff position 1").getBoundsInRoot()
        val d4 = compose.onNodeWithContentDescription("Staff position 2").getBoundsInRoot()
        val g5 = compose.onNodeWithContentDescription("Staff position 12").getBoundsInRoot()
        // One column: every place spans the same width, the lower note below the higher one.
        assertEquals(c4.left, d4.left)
        assertEquals(c4.right, d4.right)
        assertTrue("d4 $d4 should sit above c4 $c4", d4.bottom <= c4.top)
        assertTrue("g5 $g5 should sit above d4 $d4", g5.bottom <= d4.top)
        // Each place is at least 30 dp tall and the full width, so a finger lands on one place.
        listOf(c4, d4, g5).forEach { assertTrue("target $it too small", it.height >= 30.dp && it.width >= 300.dp) }
    }

    @Test
    fun a_wrong_place_is_crossed_inside_its_own_place() {
        needsDevice()
        // D4 answered by mistake right under the asked E4: the cross may not reach into E4's
        // place, or the child has nothing clear to aim at next. Whatever the miss changed in
        // the note column is the cross (the arrow beside it is drawn further right), but for the
        // slot's ❓, which a miss takes away: it stood in the middle of the column, seven of the
        // staff's fourteen pitches down and 1.4 tall, far above D4, and those rows are left out.
        show(asking(64))
        val staff = compose.onNodeWithContentDescription(staffDescription)
        val staffBounds = staff.getBoundsInRoot()
        val before = staff.captureToImage().toPixelMap()
        compose.runOnIdle { state.value = state.value.copy(wrongTaps = setOf(62), lastWrongTap = 62) }
        val after = staff.captureToImage().toPixelMap()
        val columns = (after.width * 0.42f).toInt()..(after.width * 0.58f).toInt()
        val pitch = after.height / 14f
        val mark = (6 * pitch).toInt()..(8 * pitch).toInt()
        val changed = (0 until after.height).filter { y -> y !in mark && columns.any { x -> before[x, y] != after[x, y] } }
        assertTrue("no cross painted", changed.isNotEmpty())
        val d4 = compose.onNodeWithContentDescription("Staff position 2").getBoundsInRoot()
        val d4Rows = with(compose.density) { (d4.top - staffBounds.top).roundToPx()..(d4.bottom - staffBounds.top).roundToPx() }
        assertTrue(
            "cross rows ${changed.first()}..${changed.last()} should stay inside D4's place $d4Rows",
            changed.first() >= d4Rows.first && changed.last() <= d4Rows.last,
        )
    }

    @Test
    fun a_right_answer_says_so() {
        show(asking(60).copy(solved = true, results = listOf(true), streak = 1))
        compose.onNodeWithText("🎉 That's it!").assertIsDisplayed()
    }

    @Test
    fun a_wrong_answer_says_try_again() {
        show(asking(60).copy(wrongTaps = setOf(62), lastWrongTap = 62))
        compose.onNodeWithText("🙈 Try again").assertIsDisplayed()
        compose.onNodeWithText("C4").assertIsDisplayed() // the question stays
    }

    /**
     * The summary is one message since 2026-11-10 (the user's "4C"): the trophy, the keys of the notes asked and
     * Again. The three tiles (streak, aim, speed) and the card's own row of stars are gone: the stars under the card
     * are the score, and the trophy says it to a screen reader.
     */
    @Test
    fun the_summary_is_a_trophy_the_notes_and_again_with_no_numbers() {
        show(
            asking(60).copy(
                roundOver = true,
                results = List(8) { true } + List(2) { false },
                bestStreak = 5,
                roundMillis = 83_000L,
            ),
        )
        compose.onNodeWithText("🌟 Great job!").assertIsDisplayed()
        compose.onNodeWithContentDescription("Right first time: 8 of 10").assertIsDisplayed()
        compose.onNodeWithTag("trophy", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("Streak of 5").assertDoesNotExist()
        compose.onNodeWithContentDescription("Aim: 2 of 3 stars").assertDoesNotExist()
        compose.onNodeWithContentDescription("Speed: Turtle").assertDoesNotExist()
        listOf("Streak", "Aim", "Speed").forEach { compose.onNodeWithText(it).assertDoesNotExist() }
        compose.onNodeWithText("8 / 10").assertDoesNotExist()
        compose.onNodeWithContentDescription(staffDescription).assertDoesNotExist()
        compose.onNodeWithText("Again").performClick()
        assertEquals(1, playAgainRequests)
    }

    /** The notes of the default set and five more: ten, which the summary draws as seven keys and three. */
    private val tenNotes = StaffNotes.ALL.take(10).toSet()

    /**
     * Three notes asked, D4 moved up: the summary has the three keys and one accessible node over them,
     * which says "Your notes" and names the grown one and no other. The keys themselves are in the
     * unmerged tree; the merged one holds the block alone.
     */
    @Test
    fun the_summary_shows_the_keys_asked_this_round_with_the_grown_ones_named() {
        show(
            over(8).copy(
                askedThisRound = setOf(60, 62, 64),
                grewThisRound = setOf(62),
                progress = NoteProgress(mapOf(62 to 1)),
            ),
        )
        val block = compose.onNode(hasContentDescription("Your notes", substring = true))
        block.assertExists()
        val description = block.fetchSemanticsNode().config[SemanticsProperties.ContentDescription].joinToString()
        assertTrue("the block is called $description", description.startsWith("Your notes"))
        assertTrue("the block is called $description", "D4" in description)
        assertTrue("only the grown note is named: $description", "C4" !in description && "E4" !in description)
        compose.onNodeWithContentDescription("C4", useUnmergedTree = true).assertExists()
        compose.onNodeWithContentDescription("C4").assertDoesNotExist()
    }

    @Test
    fun the_summary_has_no_keys_when_nothing_was_asked() {
        show(over(8))
        compose.onNode(hasContentDescription("Your notes", substring = true)).assertDoesNotExist()
    }

    /** Again is a big button's height, no more and no less: a squeezed one is short, and a minimum that counts too much would let it grow. */
    private fun assertAgainIsWhole(height: Dp, where: String) =
        assertTrue("$where, Again is $height tall and not $BigActionHeight", abs((height - BigActionHeight).value) <= 0.5f)

    /**
     * The summary in the tab of the phone the spec drew it for, 411 x 713 dp: its 915 dp screen less the
     * bars, which leaves the stage 442 dp inside (713 less the column's 4 and 16, the pills' 69, the hero
     * row's 76, the places' 32, three gaps of 14 and the stage's own 32). Since 2026-11-10 the summary is the
     * trophy, the keys and Again: with five notes asked (one row of keys) and with ten (two rows of five) the
     * trophy keeps its 90 sp and there is room to spare. The test's own window is the whole emulator, and a
     * column short of height does not overflow: it squeezes the later children, so Again must keep its full
     * height ([BigActionHeight]) and end above the ten places. Nothing scrolls with five asked or with ten.
     */
    /**
     * The summary fits the stage as it is, with [asked] notes asked: Again whole and above the round's places,
     * the keys clear of the trophy by the 10 dp a star or a sparkle hangs over a key, and nothing scrolls.
     */
    private fun assertTheSummaryFits(asked: String) {
        val keys = compose.onNode(hasContentDescription("Your notes", substring = true)).getUnclippedBoundsInRoot()
        val trophy = compose.onNodeWithTag("trophy", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val again = compose.onNodeWithText("Again").getUnclippedBoundsInRoot()
        val places = compose.onNodeWithContentDescription("Round progress, 10 of 10 notes").getUnclippedBoundsInRoot()
        assertAgainIsWhole(again.height, "with $asked asked")
        // A learned key's star and a grown key's sparkle hang 10 dp over the key: the trophy must not be under them.
        assertTrue("with $asked asked, the keys $keys start less than 10 dp under the trophy $trophy", keys.top - trophy.bottom >= 10.dp - 0.5.dp)
        compose.onAllNodes(hasScrollAction()).assertCountEquals(0) // it fits as it is: nothing scrolls
        assertTrue("with $asked asked, the keys $keys run into Again $again", keys.bottom <= again.top)
        assertTrue("with $asked asked, Again $again should end above the places $places", again.bottom <= places.top)
    }

    @Test
    fun the_summary_fits_the_stage_with_ten_notes_asked_and_two_rows() {
        showInWindow(DpSize(411.dp, 713.dp), over(8).copy(askedThisRound = StaffNotes.DEFAULT_PRACTICE))
        assertTheSummaryFits("five")
        val trophyWithFive = tagged("trophy").height
        compose.runOnIdle { state.value = over(8).copy(askedThisRound = tenNotes) }
        compose.waitForIdle()
        assertTheSummaryFits("ten")
        val trophyWithTen = tagged("trophy").height
        assertTrue("the trophy is $trophyWithTen tall with ten notes asked and $trophyWithFive with five", trophyWithTen <= trophyWithFive + 0.5.dp)
    }

    /**
     * The notes are the reward, so their keys are large: five fill the stage's width (61 dp each of the 339 dp a
     * 411 dp phone's stage holds, where the picker's are 44), and ten stand in two rows of five, not seven and three.
     */
    @Test
    fun the_summarys_keys_are_large_and_stand_in_rows_of_five() {
        showInWindow(DpSize(411.dp, 713.dp), over(8).copy(askedThisRound = StaffNotes.DEFAULT_PRACTICE))
        fun block() = compose.onNode(hasContentDescription("Your notes", substring = true)).getUnclippedBoundsInRoot()
        val five = block()
        assertTrue("five keys are ${five.width} wide", five.width >= 330.dp && five.width <= 340.dp)
        // One row: the key (69.3) and its shadow (4); the 10 dp kept over it for a star is outside the block.
        assertTrue("one row is ${five.height} tall", abs((five.height - 73.3.dp).value) <= 1.5f)
        compose.runOnIdle { state.value = over(8).copy(askedThisRound = tenNotes) }
        compose.waitForIdle()
        val ten = block()
        assertTrue("ten keys are ${ten.width} wide, two rows of five", ten.width >= 330.dp && ten.width <= 340.dp)
        // Two rows and the 8 dp between them.
        assertTrue("two rows are ${ten.height} tall", abs((ten.height - 154.6.dp).value) <= 2f)
    }

    /**
     * The keys' colour rises as the summary opens: a key starts as full as its note was when the round began and
     * ends where the round took it. E4 here went from nothing to half: before the rise the key's lower part is its
     * pale tint, after it the letter's own colour. The spot is a quarter of the key up from its bottom, clear of the name.
     */
    @Test
    fun the_keys_colour_rises_from_where_the_round_began() {
        needsDevice()
        compose.mainClock.autoAdvance = false
        show(over(8).copy(askedThisRound = setOf(64), grewThisRound = setOf(64), startProgress = NoteProgress.EMPTY, progress = NoteProgress(mapOf(64 to 4))))
        compose.mainClock.advanceTimeByFrame()
        fun spot(): Color {
            val block = compose.onNode(hasContentDescription("Your notes", substring = true))
            val image = block.captureToImage().toPixelMap()
            // One key, centred in the block; its lower quarter, left of the middle (the name stands in the middle).
            return image[image.width / 2 - image.width / 12, image.height - image.height / 4]
        }
        val before = spot()
        compose.mainClock.advanceTimeBy(3_000)
        val after = spot()
        val letter = noteColor(64)
        fun near(a: Color, b: Color) = abs(a.red - b.red) < 0.06f && abs(a.green - b.green) < 0.06f && abs(a.blue - b.blue) < 0.06f
        assertFalse("before the rise the lower part of the key is not yet $letter: $before", near(before, letter))
        assertTrue("after the rise the lower part of the key is the letter's colour $letter: $after", near(after, letter))
    }

    /**
     * A tab of 650 dp, shorter than the design phone's 713 as most phones' are: the stage is about 379 dp inside,
     * short of the summary with the trophy at 90 sp. The trophy gives way to the room left (about 55 sp here), so
     * with the usual five notes asked nothing scrolls and Again stands whole.
     */
    @Test
    fun the_summary_fits_a_shorter_tab_with_five_notes_asked() {
        showInWindow(DpSize(411.dp, 650.dp), over(8).copy(askedThisRound = StaffNotes.DEFAULT_PRACTICE))
        assertTheSummaryFits("five")
    }

    /**
     * At the tab's minimum height, 411 x 623 dp (below it the tab itself scrolls), the stage is about 352 dp
     * inside. The trophy gives way and the summary fits, with five notes asked and with ten; were it ever short,
     * it scrolls and does not squeeze Again, which a child must always reach: it stays 84 dp tall (a squeezed
     * one was 13 dp with five notes asked and 6 dp with ten, when the summary still had its tiles) and scrolling
     * brings it into view. At 650 dp with ten asked the tab still fits its column, so the one thing that may scroll is the
     * summary's own column.
     */
    @Test
    fun the_summary_keeps_again_whole_at_the_tab_minimum() {
        showInWindow(DpSize(411.dp, 623.dp), over(8).copy(askedThisRound = StaffNotes.DEFAULT_PRACTICE))
        fun assertAgainWhole(height: Int, asked: String) {
            val again = compose.onNodeWithText("Again")
            assertAgainIsWhole(again.getUnclippedBoundsInRoot().height, "at $height dp with $asked asked")
            val scrolling = compose.onAllNodes(hasScrollAction()).fetchSemanticsNodes().size
            if (height > 623) assertTrue("at $height dp with $asked asked, $scrolling things scroll", scrolling <= 1)
            if (scrolling > 0) {
                again.performScrollTo().assertIsDisplayed()
            } else {
                val places = compose.onNodeWithContentDescription("Round progress, 10 of 10 notes").getUnclippedBoundsInRoot()
                assertTrue("at $height dp with $asked asked, Again should end above the places", again.getUnclippedBoundsInRoot().bottom <= places.top)
            }
        }
        compose.runOnIdle { state.value = over(8).copy(askedThisRound = StaffNotes.DEFAULT_PRACTICE) }
        compose.waitForIdle()
        assertAgainWhole(623, "five")
        listOf(623, 650).forEach { height ->
            compose.runOnIdle { window.value = DpSize(411.dp, height.dp) }
            compose.runOnIdle { state.value = over(8).copy(askedThisRound = tenNotes) }
            compose.waitForIdle()
            assertAgainWhole(height, "ten")
        }
    }

    /**
     * Ten notes stand in two rows of five, and every key of both rows is as wide as the others: five of the
     * largest keys and their gaps are 342 dp and the stage is 339 dp inside on a 411 dp phone, so they shrink
     * a little, together and not the last one alone. The labels sit in the middle of their keys, so their
     * centres are as far apart as a key and a gap are wide, the same all along both rows, give or take the
     * pixel each label is rounded to.
     */
    @Test
    fun the_keys_of_both_rows_are_as_wide_as_each_other() {
        show(over(8).copy(askedThisRound = tenNotes))
        fun centres(names: List<String>) = names.map {
            compose.onNodeWithContentDescription(it, useUnmergedTree = true).getUnclippedBoundsInRoot().let { b -> (b.left + b.right) / 2 }
        }
        val first = centres(listOf("C4", "D4", "E4", "F4", "G4"))
        val second = centres(listOf("A4", "B4", "C5", "D5", "E5"))
        val steps = first.zipWithNext { a, b -> (b - a).value } + second.zipWithNext { a, b -> (b - a).value }
        assertTrue("the keys are not as wide as each other: the centres are $steps dp apart", steps.max() - steps.min() < 1f)
        assertTrue("the second row starts under the first: $first $second", abs((first.first() - second.first()).value) < 1f)
    }

    /** Ten first-try notes put a sparkle on each side of the trophy; nine do not. */
    @Test
    fun a_perfect_round_gets_sparkles() {
        show(over(10))
        val sparkles = tagged("trophy_sparkles")
        val trophy = tagged("trophy")
        assertTrue("sparkles $sparkles should reach out on both sides of the trophy $trophy", sparkles.left < trophy.left && trophy.right < sparkles.right)

        compose.runOnIdle { state.value = over(9) }
        compose.waitForIdle()
        compose.onNodeWithTag("trophy_sparkles", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("trophy", useUnmergedTree = true).assertExists()
    }

    @Test
    fun choosing_notes_toggles_them() {
        show(asking(60))
        compose.onNodeWithContentDescription("Choose notes").performClick()
        compose.onNodeWithText("Which notes?").assertIsDisplayed()
        compose.onNodeWithText("C4").assertIsOn()
        compose.onNodeWithText("C6").assertIsOff()
        compose.onNodeWithText("C6").performClick()
        assertEquals(listOf(84), toggled)
        compose.onNodeWithContentDescription("Choose notes").assertDoesNotExist() // one way out: the OK button
        compose.onNodeWithText("OK").performClick()
        compose.onNodeWithContentDescription(staffDescription).assertExists()
        compose.onNodeWithContentDescription("Choose notes").assertExists()
    }

    @Test
    fun the_picker_rows_run_from_c6_on_top_to_c4_at_the_bottom() {
        show(asking(60))
        compose.onNodeWithContentDescription("Choose notes").performClick()
        val c6 = compose.onNodeWithText("C6").getBoundsInRoot()
        val c5 = compose.onNodeWithText("C5").getBoundsInRoot()
        val c4 = compose.onNodeWithText("C4").getBoundsInRoot()
        assertTrue("C6 $c6 should be above C5 $c5", c6.bottom <= c5.top)
        assertTrue("C5 $c5 should be above C4 $c4", c5.bottom <= c4.top)
        assertEquals(c6.left, c4.left)
    }

    @Test
    fun the_ok_button_is_big_and_sits_under_the_sound_switch() {
        show(asking(60))
        compose.onNodeWithContentDescription("Choose notes").performClick()
        val lastPill = compose.onNodeWithText("B4").getBoundsInRoot()
        val sound = compose.onNodeWithText("Sound").getBoundsInRoot()
        val ok = compose.onNodeWithText("OK").getBoundsInRoot()
        assertTrue("sound row $sound should sit under the pills $lastPill", sound.top >= lastPill.bottom)
        assertTrue("OK $ok should sit under the sound row $sound", ok.top >= sound.bottom)
        assertTrue("OK $ok should be a big full-width button", ok.width >= 300.dp && ok.height >= 56.dp)
    }

    @Test
    fun the_sound_toggle_lives_with_the_note_picker() {
        show(asking(60))
        compose.onNodeWithText("Sound").assertDoesNotExist() // not on the game screen itself
        compose.onNodeWithContentDescription("Choose notes").performClick()
        compose.onNodeWithText("Sound").assertIsOn()
        compose.onNodeWithText("Sound").performClick()
        assertEquals(1, soundToggles)

        compose.runOnIdle { state.value = state.value.copy(soundOn = false) }
        compose.onNodeWithText("Sound").assertIsOff()
    }

    @Test
    fun the_streak_shows_as_flames_from_one() {
        show(asking(60).copy(streak = 3, results = listOf(true, true, true)))
        compose.onNodeWithContentDescription("Streak of 3").assertIsDisplayed()
        compose.onNodeWithText("🔥 3").assertDoesNotExist()
        compose.runOnIdle { state.value = state.value.copy(streak = 0) }
        compose.onNodeWithContentDescription("Streak of 0").assertDoesNotExist()
    }

    /** The picker with [progress], over the default notes: C4 D4 E4 F4 G4. */
    private fun pickingWith(progress: NoteProgress) {
        show(asking(60).copy(progress = progress))
        compose.onNodeWithContentDescription("Choose notes").performClick()
    }

    @Test
    fun a_known_key_wears_a_star_and_says_so() {
        pickingWith(NoteProgress(mapOf(60 to 8, 62 to 3)))
        compose.onNodeWithContentDescription("C4, learned").assertExists()
        compose.onNodeWithContentDescription("D4").assertExists()
        compose.onNodeWithContentDescription("D4, learned").assertDoesNotExist()
    }

    /**
     * D4 at 3 of 8: the lower three eighths of the key are D's orange, the rest the pale tint of it.
     * Sampled mid-width, clear of the label (middle of the key) and of the outline. The tint has D's
     * full red as white does, so the two are told apart by green.
     */
    @Test
    fun a_key_fills_from_the_bottom_as_far_as_it_is_learned() {
        needsDevice()
        pickingWith(NoteProgress(mapOf(62 to 3)))
        val key = compose.onNodeWithContentDescription("D4").captureToImage().toPixelMap()
        val d = NoteLetterColors[1]
        val bottom = key[key.width / 2, (key.height * 0.9f).toInt()]
        val top = key[key.width / 2, (key.height * 0.15f).toInt()]
        assertEquals("near the bottom the key is D's colour", d.toArgb(), bottom.toArgb())
        assertTrue("near the top the key is only tinted: green ${top.green} against D's ${d.green}", top.green - d.green > 0.1f)
        assertTrue("its tint is D's candy tint (since 2026-12-01), is $top", top.isNear(LightFluteColors.noteTints[1], 0.02f))
    }

    /** At night a chosen pill is light (`FluteColors.chosen`), and its word is ink on it, as by day (since 2026-12-01). */
    @Test
    fun the_chosen_game_pills_word_is_ink_at_night() {
        show(asking(60), dark = true)
        assertEquals(InkOnFill, layoutOf("🔎 Find").layoutInput.style.color)
    }

    /**
     * D4 at 4 of 8 in the [dark] theme or the light one: the key is half filled and the fill's edge runs through
     * the middle of its name. Gives the luminance of every pixel of the name's box above the edge and below it,
     * 2 px clear of the edge, where the two colours of the name meet. The key has one name for a screen reader
     * and for a test, in either tree, however it is drawn.
     */
    private fun halfLearnedLabel(dark: Boolean): Pair<List<Float>, List<Float>> {
        compose.setContent {
            LocaleProvider(Locale.ENGLISH) {
                FluteAssistantTheme(darkTheme = dark) {
                    Box(Modifier.padding(16.dp)) {
                        NoteKey(midi = 62, progress = NoteProgress(mapOf(62 to 4)), modifier = Modifier.testTag("key"))
                    }
                }
            }
        }
        compose.onAllNodesWithContentDescription("D4", useUnmergedTree = true).assertCountEquals(1)
        compose.onAllNodesWithText("D4", useUnmergedTree = true).assertCountEquals(1)
        val keyNode = compose.onNodeWithTag("key", useUnmergedTree = true)
        val key = keyNode.getBoundsInRoot()
        val label = compose.onNodeWithContentDescription("D4", useUnmergedTree = true).getBoundsInRoot()
        val image = keyNode.captureToImage().toPixelMap()
        val px = image.height / key.height.value
        val edge = image.height / 2
        val left = ((label.left - key.left).value * px).roundToInt().coerceAtLeast(0)
        val right = ((label.right - key.left).value * px).roundToInt().coerceAtMost(image.width)
        val top = ((label.top - key.top).value * px).roundToInt().coerceAtLeast(0)
        val bottom = ((label.bottom - key.top).value * px).roundToInt().coerceAtMost(image.height)
        fun band(rows: IntRange) = rows.flatMap { y -> (left until right).map { x -> image[x, y].luminance() } }
        return band(top until edge - 2) to band(edge + 2 until bottom)
    }

    /**
     * Night: above the fill the name stands on the dark tint and is the theme's light text, on the fill it is ink.
     * One colour for the whole name lost half of it at 3 to 5 of 8 (ink on the dark tint is about 1.7:1).
     */
    @Test
    fun a_half_learned_key_keeps_its_whole_name_in_dark_mode() {
        needsDevice()
        val (above, below) = halfLearnedLabel(dark = true)
        assertTrue("above the fill the name is light on the dark tint: the brightest is ${above.max()}", above.max() > 0.6f)
        assertTrue("on the fill the name is ink: the darkest is ${below.min()}", below.min() < 0.05f)
    }

    /** Day: the tint is bright as well, so the name is ink on both and looks as it always has. */
    @Test
    fun a_half_learned_key_is_ink_all_over_in_light_mode() {
        needsDevice()
        val (above, below) = halfLearnedLabel(dark = false)
        assertTrue("above the fill the name is ink: the darkest is ${above.min()}", above.min() < 0.05f)
        assertTrue("on the fill the name is ink: the darkest is ${below.min()}", below.min() < 0.05f)
    }

    /**
     * Five dots for C D E F G, only C's chosen note learned: its dot is C's red and D's is the pale tint.
     * The dots are as wide apart as the row says; the first and second dot's centres are sampled.
     */
    @Test
    fun the_pick_dots_are_solid_only_for_known_letters() {
        needsDevice()
        show(asking(60).copy(progress = NoteProgress(mapOf(60 to 8))))
        val dots = compose.onNodeWithTag("pick_dots", useUnmergedTree = true).captureToImage().toPixelMap()
        val dot = dots.height // a dot is as tall as the row and as wide
        val pitch = (dots.width - dot) / 4f // five dots, four gaps
        // Its letter stands in a bead's middle since 2026-12-01: the bead's own colour is the commonest inside its outline.
        fun commonest(cx: Float): Color {
            val cy = dot / 2f
            val r = dot / 2f - 2 * compose.density.density
            val counts = mutableMapOf<Int, Int>()
            for (x in (cx - r).toInt()..(cx + r).toInt()) for (y in (cy - r).toInt()..(cy + r).toInt()) {
                if ((x - cx) * (x - cx) + (y - cy) * (y - cy) <= r * r) dots[x, y].toArgb().let { counts[it] = (counts[it] ?: 0) + 1 }
            }
            return Color(counts.maxBy { it.value }.key)
        }
        val first = commonest(dot / 2f)
        val second = commonest(pitch + dot / 2f)
        val c = NoteLetterColors[0]
        val d = NoteLetterColors[1]
        assertEquals("C is learned, so its dot is solid", c.toArgb(), first.toArgb())
        assertTrue("D is not, so its dot is paler: green ${second.green} against D's ${d.green}", second.green - d.green > 0.1f)
        assertEquals("and its pale bead is D's candy tint (since 2026-12-01)", LightFluteColors.noteTints[1].toArgb(), second.toArgb())
    }

    /** The chosen game's pill is the chosen colour, not yellow (since 2026-12-01, "b light, a dark": yellow means now). */
    @Test
    fun the_chosen_game_pill_is_the_chosen_colour() {
        needsDevice()
        show(asking(60))
        val pill = compose.onNodeWithText("🔎 Find").captureToImage().toPixelMap()
        val fill = pill[pill.width / 2, (pill.height * 0.15f).toInt()] // above the word, inside the outline
        assertTrue("Find's pill is the chosen colour, is $fill", fill.isNear(LightFluteColors.chosen, 0.03f))
    }

    @Test
    fun the_pick_beads_show_their_letters() {
        show(asking(60)) // c1 to g1: five letters
        assertEquals(listOf("C", "D", "E", "F", "G"), beadLetters())
    }

    /** The letters are a picture: a screen reader hears the button's name, "Choose notes", and no letter. */
    @Test
    fun the_pick_beads_letters_are_hidden_from_a_screen_reader() {
        show(asking(60))
        val letters = compose.onAllNodes(hasAnyAncestor(hasTestTag("pick_dots")) and hasText("", substring = true), useUnmergedTree = true)
            .fetchSemanticsNodes()
        assertEquals(5, letters.size)
        letters.forEach { node ->
            assertTrue("${node.config.getOrNull(SemanticsProperties.Text)} is hidden", SemanticsProperties.HideFromAccessibility in node.config)
        }
    }

    @Test
    fun the_pick_beads_show_their_letters_in_croatian() {
        show(asking(60).copy(practiceNotes = setOf(60, 62, 64, 65, 67, 69, 71)), Locale("hr"))
        assertEquals(listOf("C", "D", "E", "F", "G", "A", "H"), beadLetters())
    }

    /** The letters on Pick's beads, low to high (since 2026-12-01: a colour-blind child reads the letter, not the colour). */
    private fun beadLetters(): List<String> =
        compose.onAllNodes(hasAnyAncestor(hasTestTag("pick_dots")), useUnmergedTree = true).fetchSemanticsNodes()
            .mapNotNull { node -> node.config.getOrNull(SemanticsProperties.Text)?.joinToString("") }

    @Test
    fun croatian_names_and_copy() {
        show(asking(60), Locale("hr"))
        compose.onNodeWithText("c1").assertIsDisplayed()
        compose.onNodeWithText("🔎 Nađi").assertIsDisplayed()
        compose.onNodeWithText("👂 Slušaj").assertIsDisplayed()
        compose.onNodeWithContentDescription("Odaberi note").assertExists()
        compose.onNodeWithContentDescription("Mjesto 1 u crtovlju").assertExists()
        compose.onNodeWithContentDescription("Odaberi note").performClick()
        compose.onNodeWithText("Koje note?").assertIsDisplayed()
        compose.onNodeWithText("Zvuk").assertIsOn()
        compose.onNodeWithText("U redu").assertIsDisplayed()
    }

    // ---- Hold (2026-11-28): three pills, the line, the hero row, the microphone card ----

    private lateinit var hold: MutableState<HoldUiState>
    private val holdOnScreen = mutableListOf<Boolean>()
    private var microphoneRequests = 0
    private var settingsOpened = 0
    private var notNow = 0

    /** A balloon of [midi] asking two beats, waiting. */
    private fun balloon(midi: Int = 67) = HoldState(midi = midi, beats = 2, fullMs = 2000.0)

    /** Hold as the screen gets it, the microphone allowed unless [granted] says otherwise. */
    private fun holding(round: HoldState = balloon(), granted: Boolean = true, blocked: Boolean = false, failed: Boolean = false) =
        HoldUiState(round, permissionGranted = granted, micBlocked = blocked, micFailed = failed)

    /** The tab on Hold with [initial], in a window of [size] at [fontScale] in [locale]. */
    private fun showHold(
        initial: HoldUiState = holding(),
        locale: Locale = Locale.ENGLISH,
        size: DpSize = DpSize(411.dp, 800.dp),
        fontScale: Float = 1f,
        dark: Boolean = false,
    ) {
        state = mutableStateOf(asking().copy(game = NotesGame.HOLD))
        hold = mutableStateOf(initial)
        window = mutableStateOf(size)
        compose.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(window.value) then DeviceConfigurationOverride.FontScale(fontScale),
            ) {
                LocaleProvider(locale) {
                    back.Watch()
                    val content = @Composable {
                        NotesContent(
                            state = state.value,
                            actions = NotesActions(
                                onSetGame = { games += it },
                                onRequestMicrophone = { microphoneRequests++ },
                                onOpenSettings = { settingsOpened++ },
                                onMicrophoneNotNow = { notNow++ },
                                onHoldOnScreen = { holdOnScreen += it },
                            ),
                            hold = hold.value,
                        )
                    }
                    if (dark) FluteAssistantTheme(darkTheme = true, content = content) else content()
                }
            }
        }
    }

    private fun english(res: Int): String = InstrumentationRegistry.getInstrumentation().targetContext.getString(res)

    @Test
    fun the_three_game_pills_stand_in_one_row() {
        show(asking())
        val pills = listOf("🔎 Find", "👂 Hear", "🎈 Hold").map { compose.onNodeWithText(it).getBoundsInRoot() }
        pills.forEach { pill ->
            assertTrue("$pill is as wide as ${pills[0]}", abs((pill.width - pills[0].width).value) <= 1f)
            assertTrue("$pill stands level with ${pills[0]}", abs((pill.top - pills[0].top).value) <= 1f)
        }
        assertTrue(pills[0].right <= pills[1].left && pills[1].right <= pills[2].left)
    }

    @Test
    fun the_hold_pill_asks_for_hold() {
        show(asking())
        compose.onNodeWithText("🎈 Hold").performClick()
        assertEquals(listOf(NotesGame.HOLD), games)
    }

    @Test
    fun hold_shows_its_line_the_fingering_and_pick() {
        showHold()
        compose.onNodeWithText("🎈 Play and hold").assertIsDisplayed()
        compose.onNodeWithContentDescription("Fingering for G4").assertIsDisplayed()
        compose.onNodeWithContentDescription("Choose notes").assertIsDisplayed()
        compose.onNodeWithText("🎈 Hold").assertIsSelected()
    }

    @Test
    fun hold_has_no_flames_no_bubble_and_no_staff() {
        showHold()
        compose.onNodeWithContentDescription(staffDescription).assertDoesNotExist()
        compose.onNodeWithContentDescription("Hear it again").assertDoesNotExist()
        compose.onAllNodes(hasContentDescription("Streak", substring = true)).assertCountEquals(0)
    }

    @Test
    fun every_hold_line_has_its_words() {
        showHold()
        HoldLine.entries.forEach { line ->
            compose.runOnIdle { hold.value = holding(balloon().copy(line = line)) }
            compose.onNodeWithText(english(holdLineRes(line))).assertIsDisplayed()
        }
    }

    /** With a screen reader Hold's line speaks up by itself, in words without its emoji (2026-12-02). */
    @Test
    fun every_hold_line_is_said_to_a_screen_reader_without_its_emoji() {
        showHold()
        val said = mapOf(
            HoldLine.PLAY to "Play and hold",
            HoldLine.BREATHE to "Breathe in",
            HoldLine.STEADY to "Soft and steady",
            HoldLine.DONE to "That's it!",
            HoldLine.TOO_SHORT to "Too short, hold longer",
            HoldLine.OUT_OF_AIR to "Maybe out of air? Big breath first",
            HoldLine.GENTLER_AIR to "Gentler air",
            HoldLine.FASTER_AIR to "Faster air",
            HoldLine.CHECK_FINGERS to "Check your fingers",
            HoldLine.COME_CLOSER to "Come closer to the phone",
            HoldLine.CLEAR_NOTE to "Play one long, clear note",
        )
        assertEquals("every line has its words here", HoldLine.entries.toSet(), said.keys)
        HoldLine.entries.forEach { line ->
            compose.runOnIdle { hold.value = holding(balloon().copy(line = line)) }
            compose.assertAnnounced(english(holdLineRes(line)), said = said.getValue(line))
        }
    }

    /** With a screen reader the game's line speaks up by itself, in words without its emoji (2026-12-02). */
    @Test
    fun the_feedback_line_is_said_to_a_screen_reader_without_its_emoji() {
        show(asking())
        compose.assertAnnounced("👆 Slide, let go", said = "Slide, let go")
        compose.runOnIdle { state.value = state.value.copy(solved = true) }
        compose.assertAnnounced("🎉 That's it!", said = "That's it!")
    }

    /**
     * A screen reader answers by a double-tap, with no finger sliding, so a second miss leaves "Try again" on the line:
     * it goes quiet for a moment and is said again (the final review of 2026-12-02).
     */
    @Test
    fun a_second_miss_says_try_again_again() {
        show(asking())
        compose.runOnIdle { state.value = state.value.copy(wrongTaps = setOf(62)) }
        compose.assertAnnounced("🙈 Try again", said = "Try again")
        compose.runOnIdle { state.value = state.value.copy(wrongTaps = setOf(62, 64)) }
        compose.onNodeWithContentDescription("Try again", useUnmergedTree = true).assertDoesNotExist()
        compose.assertAnnounced("🙈 Try again", said = "Try again")
    }

    @Test
    fun the_longest_hold_line_stays_whole_at_twice_the_text_in_croatian_on_360_dp() {
        val words = "😮‍💨 Možda nema zraka? Udahni"
        showHold(holding(balloon().copy(line = HoldLine.OUT_OF_AIR)), Locale("hr"), DpSize(360.dp, 800.dp), fontScale = 2f)
        val layout = layoutOf(words)
        assertEquals("one line", 1, layout.lineCount)
        assertFalse("cut short", layout.isLineEllipsized(0))
        assertTrue("wider than its ${layout.size.width} px", layout.multiParagraph.maxIntrinsicWidth <= layout.size.width + 1)
    }

    @Test
    fun a_failed_microphone_says_so_on_the_line() {
        showHold(holding(failed = true))
        compose.onNodeWithText("I can't listen right now.").assertIsDisplayed()
        compose.onNodeWithText("🎈 Play and hold").assertDoesNotExist()
    }

    @Test
    fun without_the_microphone_the_card_takes_the_tab() {
        showHold(holding(granted = false))
        compose.onNodeWithText("Can I listen?").assertIsDisplayed()
        compose.onNodeWithText("🎈 Hold").assertDoesNotExist()
        compose.onNodeWithText("🎈 Play and hold").assertDoesNotExist()
        compose.onNodeWithText("Yes").performClick()
        assertEquals(1, microphoneRequests)
        compose.onNodeWithText("Not now").performClick()
        assertEquals(1, notNow)
        back.press(compose)
        assertEquals("the phone's Back is Not now", 2, notNow)
    }

    @Test
    fun the_card_shows_settings_only_when_blocked() {
        showHold(holding(granted = false))
        compose.onNodeWithText("Settings").assertDoesNotExist()
        compose.runOnIdle { hold.value = holding(granted = false, blocked = true) }
        compose.onNodeWithText("Settings").performClick()
        assertEquals(1, settingsOpened)
    }

    @Test
    fun the_fingering_is_lit_before_the_note_and_quiet_while_it_sounds() {
        needsDevice()
        showHold()
        fun lit(): Boolean {
            val image = compose.onNodeWithContentDescription("Fingering for G4").captureToImage().toPixelMap()
            val g = noteColor(67)
            return (0 until image.width).any { x -> (0 until image.height).any { y -> image[x, y].isNear(g, 0.08f) } }
        }
        assertTrue("lit in G's colour while it waits", lit())
        compose.runOnIdle { hold.value = holding(balloon().copy(phase = HoldPhase.GROWING, line = HoldLine.STEADY)) }
        compose.waitForIdle()
        assertFalse("quiet while G sounds", lit())
        compose.runOnIdle { hold.value = holding(balloon().copy(phase = HoldPhase.WAITING, heard = 69, line = HoldLine.CHECK_FINGERS)) }
        compose.waitForIdle()
        assertTrue("lit again on another note", lit())
    }

    @Test
    fun hold_is_on_screen_only_as_a_question() {
        showHold()
        compose.waitForIdle()
        assertEquals(true, holdOnScreen.last())
        compose.onNodeWithContentDescription("Choose notes").performClick()
        compose.waitForIdle()
        assertEquals("under the picker", false, holdOnScreen.last())
        back.press(compose)
        assertEquals(true, holdOnScreen.last())
        compose.runOnIdle { hold.value = holding(balloon().copy(roundOver = true)) }
        compose.waitForIdle()
        assertEquals("on the summary", false, holdOnScreen.last())
    }

    @Test
    fun find_is_never_holds_screen() {
        showHold()
        compose.runOnIdle { state.value = asking() }
        compose.waitForIdle()
        assertEquals(false, holdOnScreen.last())
        compose.onNodeWithContentDescription(staffDescription).assertIsDisplayed()
    }

    // ---- Hold (2026-11-28): the balloon and the round's row ----

    private fun drawn(): BalloonDrawn = compose.onNode(SemanticsMatcher.keyIsDefined(BalloonDrawnKey)).fetchSemanticsNode().config[BalloonDrawnKey]

    @Test
    fun the_balloon_stands_inside_its_card_at_the_tabs_least_height() {
        showHold(holding(balloon().copy(beats = 4, fullMs = 4000.0)), size = DpSize(411.dp, 623.dp))
        val stage = tagged("hold_stage")
        val (w, h) = stage.width.value to stage.height.value
        val scale = HoldGeometry.uprightScale(w, h)
        val ring = HoldGeometry.ring(w, h, scale, 4.0)
        assertTrue("the full ring $ring stands in the stage, $w x $h", ring.left >= 0f && ring.top >= 0f && ring.right <= w && ring.bottom <= h)
        assertTrue("and is not small: $scale", scale > 0.6f)
    }

    @Test
    fun the_stage_names_its_note_and_no_number() {
        showHold(holding(balloon().copy(phase = HoldPhase.GROWING, heldMs = 1500.0, line = HoldLine.STEADY)))
        compose.onNodeWithContentDescription("Balloon for G4").assertIsDisplayed()
        val said = compose.onAllNodes(SemanticsMatcher.keyIsDefined(ContentDescription), useUnmergedTree = true)
            .fetchSemanticsNodes().flatMap { it.config[ContentDescription] }
            .filterNot { it.startsWith("Round progress") } // the round's places, as the stars' are
        said.forEach { words -> assertFalse("\"$words\" says a number", words.replace("G4", "").any(Char::isDigit)) }
    }

    @Test
    fun the_heard_note_shows_beside_the_balloon() {
        showHold(holding(balloon().copy(heard = 69, line = HoldLine.CHECK_FINGERS)))
        val bubble = compose.onNodeWithContentDescription("A4").getBoundsInRoot()
        val stage = tagged("hold_stage")
        assertTrue("$bubble in $stage", bubble.left >= stage.left && bubble.right <= stage.right && bubble.top >= stage.top && bubble.bottom <= stage.bottom)
    }

    /**
     * A flown balloon carries its letter (since 2026-12-01: to a red-green colour-blind child C, D, E and F are like
     * mustard balloons). Five 28 dp places, 6 apart, centred in the row; the first balloon's body is centred 14 dp in and
     * 11 dp under the place's top, which stands 2 dp down the 32 dp row. Within 3 dp of that middle, clear of the
     * outline: the letter's ink.
     */
    @Test
    fun a_flown_balloon_carries_its_letter() {
        needsDevice()
        showHold(holding(balloon().copy(flights = listOf(Flight(64, 4, true)))))
        val row = compose.onNodeWithContentDescription("Round progress, 1 of 5 notes").captureToImage().toPixelMap()
        val d = compose.density.density
        val left = (row.width - (5 * 28 + 4 * 6) * d) / 2
        val cx = left + 14 * d
        val cy = (2 + 11) * d
        val ink = (-3..3).flatMap { dx -> (-3..3).map { dy -> row[(cx + dx * d).toInt(), (cy + dy * d).toInt()] } }
            .count { it.isNear(InkOnFill, 0.1f) }
        assertTrue("the E balloon's middle has its letter's ink ($ink pixels)", ink > 0)
    }

    @Test
    fun the_row_holds_five_places() {
        showHold(holding(balloon().copy(flights = listOf(Flight(60, 2, true), Flight(62, 3, false)))))
        compose.onNodeWithContentDescription("Round progress, 2 of 5 notes").assertIsDisplayed()
        compose.onNodeWithContentDescription("Round progress, 0 of 10 notes").assertDoesNotExist()
    }

    @Test
    fun a_second_try_s_place_is_pale() {
        needsDevice()
        showHold(holding(balloon().copy(flights = listOf(Flight(60, 4, true), Flight(60, 4, false)))))
        val row = compose.onNodeWithContentDescription("Round progress, 2 of 5 notes")
        val bounds = row.getBoundsInRoot()
        val image = row.captureToImage().toPixelMap()
        val density = image.width / bounds.width.value
        val first = bounds.width.value / 2 - (5 * 28f + 4 * 6f) / 2 + 14f
        // On the body's middle line 5.5 dp left of its middle: between the letter there since 2026-12-01 (about 3.6 dp of
        // ink either side) and the outline's inside (7.5 dp).
        fun at(place: Int) = image[((first + place * 34f - 5.5f) * density).roundToInt(), ((bounds.height.value / 2 - 3f) * density).roundToInt()]
        assertTrue("the first try in C's colour: ${at(0)}", at(0).isNear(noteColor(60), 0.08f))
        assertTrue("the second try paler: ${at(1)}", at(1).luminance() > at(0).luminance() + 0.1f)
    }

    @Test
    fun a_growing_balloon_is_larger_than_a_waiting_one() {
        needsDevice()
        showHold()
        fun width(): Int {
            val stage = compose.onNodeWithTag("hold_stage")
            val image = stage.captureToImage().toPixelMap()
            val density = image.width / stage.getBoundsInRoot().width.value
            val y = image.height - ((HoldGeometry.KNOT_RISE + 40f) * density).roundToInt()
            return (0 until image.width).count { image[it, y].isNear(noteColor(67), 0.08f) }
        }
        val waiting = width()
        compose.runOnIdle { hold.value = holding(balloon().copy(phase = HoldPhase.GROWING, heldMs = 1500.0, line = HoldLine.STEADY)) }
        compose.waitForIdle()
        assertTrue("growing ${width()} px, waiting $waiting", width() > waiting + 40)
    }

    @Test
    fun the_balloon_eases_toward_its_size() {
        showHold()
        compose.mainClock.autoAdvance = false
        compose.runOnIdle { hold.value = holding(balloon().copy(phase = HoldPhase.GROWING, heldMs = 1500.0, line = HoldLine.STEADY)) }
        // With the clock held, a change reaches the composition once it is applied (`waitForIdle`) and frames pass.
        compose.waitForIdle()
        // The effect starts on one frame and the easing on the next: five frames are under a tenth of a second.
        repeat(5) { compose.mainClock.advanceTimeByFrame() }
        assertTrue("on its way: ${drawn().beats}", drawn().beats > 0f && drawn().beats < 1.5f)
        compose.mainClock.advanceTimeBy(1000)
        assertEquals(1.5f, drawn().beats, 0.01f)
    }

    @Test
    fun remove_animations_keeps_the_size_and_drops_the_rest() {
        state = mutableStateOf(asking().copy(game = NotesGame.HOLD))
        hold = mutableStateOf(holding(balloon().copy(phase = HoldPhase.GROWING, heldMs = 1500.0, line = HoldLine.STEADY, pushed = true)))
        compose.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                LocaleProvider(Locale.ENGLISH) { NotesContent(state = state.value, actions = NotesActions(), hold = hold.value) }
            }
        }
        compose.mainClock.autoAdvance = false
        compose.mainClock.advanceTimeByFrame()
        assertEquals("the size follows the state at once", 1.5f, drawn().beats, 0f)
        assertEquals("no tremble", 0f, drawn().shake, 0f)
        compose.runOnIdle { hold.value = holding(balloon().copy(phase = HoldPhase.FLOWN, heldMs = 2000.0, line = HoldLine.DONE)) }
        compose.waitForIdle()
        repeat(2) { compose.mainClock.advanceTimeByFrame() }
        assertEquals("popped at once", 1f, drawn().pop, 0f)
        assertFalse("the balloon is gone", drawn().whole)
        assertFalse("no confetti", drawn().confetti)
        compose.runOnIdle { hold.value = holding(balloon().copy(phase = HoldPhase.DROPPED, heldMs = 1500.0, line = HoldLine.TOO_SHORT, retry = true)) }
        compose.waitForIdle()
        repeat(2) { compose.mainClock.advanceTimeByFrame() }
        assertEquals("small at once", 0f, drawn().beats, 0f)
        assertEquals("no wobble", 0f, drawn().turn, 0f)
    }

    /** The child's idea at her first test (2026-11-28): a full balloon pops, into confetti in its colour. */
    @Test
    fun a_full_balloon_swells_and_pops_into_confetti() {
        showHold(holding(balloon().copy(phase = HoldPhase.GROWING, heldMs = 1900.0, line = HoldLine.STEADY)))
        compose.mainClock.autoAdvance = false
        compose.runOnIdle { hold.value = holding(balloon().copy(phase = HoldPhase.FLOWN, heldMs = 2000.0, line = HoldLine.DONE)) }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(48)
        assertTrue("it swells first: ${drawn()}", drawn().whole && drawn().pop > 0f)
        compose.mainClock.advanceTimeBy(450)
        assertFalse("popped: ${drawn()}", drawn().whole)
        assertTrue(drawn().confetti)
    }

    @Test
    fun a_dropped_balloon_never_pops() {
        showHold(holding(balloon().copy(phase = HoldPhase.GROWING, heldMs = 1500.0, line = HoldLine.STEADY)))
        compose.mainClock.autoAdvance = false
        compose.runOnIdle { hold.value = holding(balloon().copy(phase = HoldPhase.DROPPED, heldMs = 1500.0, line = HoldLine.TOO_SHORT, retry = true)) }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(500)
        assertTrue("whole: ${drawn()}", drawn().whole)
        assertEquals(0f, drawn().pop, 0f)
        assertFalse(drawn().confetti)
    }

    @Test
    fun after_a_drop_the_rings_she_filled_stay_lit_and_the_outline_shows() {
        // Two and a half beats of three, then the retry asks two: the ring of one beat is lit, the goal's outline stays ink.
        showHold(holding(balloon().copy(phase = HoldPhase.DROPPED, heldMs = 2500.0, line = HoldLine.TOO_SHORT, retry = true)))
        assertEquals(1, drawn().lit)
    }

    // ---- Hold (2026-11-28): the summary and the key's balloon ----

    /** A Hold round over: five balloons over C4 D4 E4 F4 G4, the first [score] at the first try. */
    private fun holdOver(score: Int = 4, flown: Set<Int> = emptySet(), flew: Set<Int> = emptySet()) = balloon().copy(
        phase = HoldPhase.FLOWN,
        heldMs = 2000.0,
        line = HoldLine.DONE,
        roundOver = true,
        flights = listOf(60, 62, 64, 65, 67).mapIndexed { i, midi -> Flight(midi, 2 + i % 3, firstTry = i < score) },
        flown = flown,
        flewThisRound = flew,
    )

    @Test
    fun holds_summary_is_the_trophy_the_keys_asked_and_again() {
        showHold(holding(holdOver()))
        compose.onNodeWithTag("trophy", useUnmergedTree = true).assertExists()
        compose.onNode(hasContentDescription("Your notes", substring = true)).assertIsDisplayed()
        compose.onNodeWithText("Again").assertIsDisplayed()
        compose.onNodeWithContentDescription("Balloon for G4").assertDoesNotExist()
        compose.onNodeWithContentDescription("Round progress, 5 of 5 notes").assertIsDisplayed()
        compose.onNodeWithText("🎈 Hold").assertIsSelected()
    }

    @Test
    fun holds_trophy_says_the_first_tries_of_five() {
        showHold(holding(holdOver(score = 4)))
        compose.onNodeWithContentDescription("Right first time: 4 of 5").assertExists()
        compose.onNodeWithText("🌟 Great job!", substring = true, useUnmergedTree = true).assertExists()
    }

    @Test
    fun a_key_that_flew_wears_a_balloon_and_says_so() {
        showHold(holding(balloon().copy(flown = setOf(67))))
        compose.onNodeWithContentDescription("Choose notes").performClick()
        compose.onNodeWithContentDescription("G4, balloon popped").assertExists()
        compose.onNodeWithContentDescription("C4").assertExists()
        back.press(compose)
        compose.runOnIdle { hold.value = holding(holdOver(flown = setOf(67), flew = setOf(67))) }
        compose.onNode(hasContentDescription("G4, balloon popped", substring = true)).assertExists()
    }

    @Test
    fun the_keys_balloon_is_not_clipped() {
        showHold(holding(balloon().copy(flown = setOf(60))))
        compose.onNodeWithContentDescription("Choose notes").performClick()
        val key = compose.onNodeWithContentDescription("C4, balloon popped").getBoundsInRoot()
        val balloon = compose.onNodeWithTag("key_balloon", useUnmergedTree = true)
        val drawn = balloon.getUnclippedBoundsInRoot()
        val shown = balloon.getBoundsInRoot()
        assertTrue("it hangs over the key's top-left corner: $drawn, the key $key", drawn.left < key.left && drawn.top < key.top)
        assertTrue("nothing clips it: shown $shown, drawn $drawn", abs((shown.height - drawn.height).value) < 0.5f && abs((shown.width - drawn.width).value) < 0.5f)
    }

    @Test
    fun the_star_and_the_balloon_stand_on_different_corners() {
        showHold(holding(balloon().copy(flown = setOf(60))))
        compose.runOnIdle { state.value = state.value.copy(progress = NoteProgress(mapOf(60 to 8))) }
        compose.onNodeWithContentDescription("Choose notes").performClick()
        val key = compose.onNodeWithContentDescription("C4, learned, balloon popped").getBoundsInRoot()
        val star = compose.onNodeWithTag("key_star", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val balloon = compose.onNodeWithTag("key_balloon", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue("the balloon on the left: $balloon, the key $key", balloon.right < (key.left + key.right) / 2)
        assertTrue("the star on the right: $star, the key $key", star.left > (key.left + key.right) / 2)
    }

    @Test
    fun a_key_wearing_its_balloon_hops_without_the_sparkle() {
        showHold(holding(holdOver(flown = setOf(67), flew = setOf(67))))
        compose.onNodeWithTag("key_balloon", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("key_sparkle", useUnmergedTree = true).assertDoesNotExist()
    }

    /** At night the outline to fill is drawn in the night's words colour: ink on the night card would all but vanish (Gate 1's render). */
    @Test
    fun the_outline_to_fill_shows_at_night() {
        needsDevice()
        showHold(holding(balloon().copy(beats = 4, fullMs = 4000.0)), dark = true)
        val stage = compose.onNodeWithTag("hold_stage")
        val bounds = stage.getBoundsInRoot()
        val image = stage.captureToImage().toPixelMap()
        val density = image.width / bounds.width.value
        val (w, h) = bounds.width.value to bounds.height.value
        val ring = HoldGeometry.ring(w, h, HoldGeometry.uprightScale(w, h), 4.0)
        val y = (ring.top * density).roundToInt()
        val light = (((w / 2 - 40f) * density).roundToInt()..((w / 2 + 40f) * density).roundToInt()).any { x ->
            (y - 4..y + 4).any { image[x, it].luminance() > 0.6f }
        }
        assertTrue("the full ring's top is light at night", light)
    }

    /** The review's (2026-11-28): the longest English line and Croatian "clear note" whole at twice the text on 360 dp too. */
    @Test
    fun the_other_long_hold_lines_stay_whole_at_twice_the_text_on_360_dp() {
        showHold(holding(balloon().copy(line = HoldLine.OUT_OF_AIR)), Locale.ENGLISH, DpSize(360.dp, 800.dp), fontScale = 2f)
        listOf("😮‍💨 Maybe out of air? Big breath first").forEach { words ->
            val layout = layoutOf(words)
            assertEquals("$words: one line", 1, layout.lineCount)
            assertFalse("$words: cut short", layout.isLineEllipsized(0))
            assertTrue("$words: wider than its room", layout.multiParagraph.maxIntrinsicWidth <= layout.size.width + 1)
        }
    }

    @Test
    fun croatians_clear_note_line_stays_whole_at_twice_the_text_on_360_dp() {
        showHold(holding(balloon().copy(line = HoldLine.CLEAR_NOTE)), Locale("hr"), DpSize(360.dp, 800.dp), fontScale = 2f)
        val words = "🎵 Odsviraj jedan dug, čist ton"
        val layout = layoutOf(words)
        assertEquals("$words: one line", 1, layout.lineCount)
        assertFalse("$words: cut short", layout.isLineEllipsized(0))
        assertTrue("$words: wider than its room", layout.multiParagraph.maxIntrinsicWidth <= layout.size.width + 1)
    }
}
