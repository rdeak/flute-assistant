// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import android.view.ViewConfiguration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsProperties.ContentDescription
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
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
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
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
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.times
import androidx.compose.ui.unit.width
import android.content.res.Resources
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.listen.MicAccess
import hr.bertlab.fluteassistant.domain.notes.ChromaticScale
import hr.bertlab.fluteassistant.domain.notes.Flight
import hr.bertlab.fluteassistant.domain.notes.HoldLine
import hr.bertlab.fluteassistant.domain.notes.HoldPhase
import hr.bertlab.fluteassistant.domain.notes.HoldState
import hr.bertlab.fluteassistant.domain.notes.KeyArpeggio
import hr.bertlab.fluteassistant.domain.notes.KeyScale
import hr.bertlab.fluteassistant.domain.notes.NoteProgress
import hr.bertlab.fluteassistant.domain.notes.NotesGame
import hr.bertlab.fluteassistant.domain.notes.NotesRound
import hr.bertlab.fluteassistant.domain.notes.PlayedNote
import hr.bertlab.fluteassistant.domain.notes.ScaleChoice
import hr.bertlab.fluteassistant.domain.notes.ScaleItem
import hr.bertlab.fluteassistant.domain.notes.ScaleItems
import hr.bertlab.fluteassistant.domain.notes.ScaleKey
import hr.bertlab.fluteassistant.domain.notes.ScaleKind
import hr.bertlab.fluteassistant.domain.notes.ScaleLine
import hr.bertlab.fluteassistant.domain.notes.ScaleMark
import hr.bertlab.fluteassistant.domain.notes.ScaleProgress
import hr.bertlab.fluteassistant.domain.notes.ScaleState
import hr.bertlab.fluteassistant.domain.notes.SeventhChord
import hr.bertlab.fluteassistant.domain.notes.StaffNotes
import hr.bertlab.fluteassistant.domain.scales.Mode
import hr.bertlab.fluteassistant.domain.scales.Scale
import hr.bertlab.fluteassistant.domain.scales.ScaleNotes
import hr.bertlab.fluteassistant.domain.scales.Shape
import hr.bertlab.fluteassistant.domain.scales.Span
import hr.bertlab.fluteassistant.domain.score.KeySignature
import hr.bertlab.fluteassistant.domain.score.Letter
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.tuner.Accidental
import hr.bertlab.fluteassistant.ui.APP_LOCALES
import hr.bertlab.fluteassistant.ui.common.BackKey
import hr.bertlab.fluteassistant.ui.common.BigActionHeight
import hr.bertlab.fluteassistant.ui.common.FINGERING_ASPECT_RATIO
import hr.bertlab.fluteassistant.ui.common.KeySignaturePlaces
import hr.bertlab.fluteassistant.ui.common.LocalReduceMotion
import hr.bertlab.fluteassistant.ui.common.LocaleProvider
import hr.bertlab.fluteassistant.ui.common.MusicSymbols
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import hr.bertlab.fluteassistant.ui.common.SAY_ANEW_MS
import hr.bertlab.fluteassistant.ui.common.StagePadding
import hr.bertlab.fluteassistant.ui.common.TabGap
import hr.bertlab.fluteassistant.ui.common.TabPaddingHeight
import hr.bertlab.fluteassistant.ui.common.TabSide
import hr.bertlab.fluteassistant.ui.common.assertAnnounced
import hr.bertlab.fluteassistant.ui.common.assertKeyNamesInside
import hr.bertlab.fluteassistant.ui.common.assertSameBounds
import hr.bertlab.fluteassistant.ui.common.assertTapAreasApart
import hr.bertlab.fluteassistant.ui.common.assertWhole
import hr.bertlab.fluteassistant.ui.common.change
import hr.bertlab.fluteassistant.ui.common.holdLineRes
import hr.bertlab.fluteassistant.ui.common.isNear
import hr.bertlab.fluteassistant.ui.common.needsDevice
import hr.bertlab.fluteassistant.ui.common.noteName
import hr.bertlab.fluteassistant.ui.common.noteColor
import hr.bertlab.fluteassistant.ui.common.resourcesIn
import hr.bertlab.fluteassistant.ui.common.tapArea
import hr.bertlab.fluteassistant.ui.theme.DarkFluteColors
import hr.bertlab.fluteassistant.ui.theme.FluteTheme
import hr.bertlab.fluteassistant.ui.theme.FluteAssistantTheme
import hr.bertlab.fluteassistant.ui.theme.InkOnFill
import hr.bertlab.fluteassistant.ui.theme.LightFluteColors
import hr.bertlab.fluteassistant.ui.theme.NoteLetterColors
import hr.bertlab.fluteassistant.ui.theme.Sun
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
    private val closed = mutableListOf<String>()
    private var playAgainRequests = 0
    private var hearAgainRequests = 0
    private var phraseShownRequests = 0
    private var soundToggles = 0
    private val back = BackKey()

    /**
     * The language the screen is shown in (since 2026-12-17, four more languages): state, so a test that holds a fit in every language of
     * the app puts the screen up once and changes the language on that one composition ([speak]); `show` and the other helpers set it
     * from the locale they are given.
     */
    private var language by mutableStateOf(Locale.ENGLISH)

    /** The screen is shown in [locale] from now on, as a phone set to it shows it. */
    private fun speak(locale: Locale) = compose.change { language = locale }

    /**
     * After a language missed with Pick (the notes picker's, or the scales game's two levels of it) left open: OK closes it, twice for a
     * page and the four pictures under it, so the next language starts on the closed tab (a failure to find OK is ignored).
     */
    private fun closePickAfterAMiss(resources: Resources) {
        val ok = resources.getString(R.string.choose_notes_done)
        repeat(2) { val _ = runCatching { pressPickOk(ok) } }
    }

    private fun show(initial: NotesRound, locale: Locale = Locale.ENGLISH, dark: Boolean = false) {
        state = mutableStateOf(initial)
        language = locale
        compose.setContent {
            LocaleProvider(language) {
                back.Watch()
                val content = @Composable {
                    NotesContent(
                        state = state.value,
                        actions = NotesActions(
                            onNoteTapped = { tapped += it },
                            onPlayAgain = { playAgainRequests++ },
                            onTogglePracticeNote = { toggled += it },
                            onToggleSound = { soundToggles++ },
                            onOpenGame = { games += it },
                            onCloseGame = { closed += it },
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
            compose.change { fontScale = scale }
            val grown = pill.getBoundsInRoot().width
            assertTrue("at $scale x the pill is $grown wide, at normal text $normal", (grown - normal).value <= 1f)
        }
    }

    /**
     * A round's stars are pictures too, each in its 28 dp place: the largest text leaves them their size (the review of
     * 2026-12-22: sized in sp, a star was drawn twice as large as its place).
     */
    @Test
    fun a_rounds_stars_do_not_grow_with_the_text_size() {
        var fontScale by mutableFloatStateOf(1f)
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(fontScale)) {
                LocaleProvider(Locale.ENGLISH) { NotesContent(state = asking().copy(results = listOf(true, false)), actions = NotesActions()) }
            }
        }
        fun star() = compose.onAllNodesWithTag(ROUND_STAR_TAG, useUnmergedTree = true)[0].getUnclippedBoundsInRoot()
        val normal = star()
        compose.change { fontScale = 2f }
        val large = star()
        assertEquals("its width", normal.width.value, large.width.value, 0.5f)
        assertEquals("its height", normal.height.value, large.height.value, 0.5f)
    }

    /** The screen in English at this [fontScale], as `show` has it but for the text size; the question unless [initial] says otherwise. */
    private fun showAtTextSize(fontScale: Float, initial: NotesRound = asking()) {
        state = mutableStateOf(initial)
        language = Locale.ENGLISH
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(fontScale)) {
                LocaleProvider(language) {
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
        language = locale
        compose.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(window.value) then DeviceConfigurationOverride.FontScale(fontScale),
            ) {
                LocaleProvider(language) {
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
        letTheStaffSettle()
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
        compose.change { window.value = DpSize(411.dp, 640.dp) }
        val short = staff.fetchSemanticsNode().boundsInRoot.height
        assertTrue("the staff should be far shorter now: $tall then $short", short < tall * 0.8f)
        touch(5) // g4
        assertEquals(listOf(62, 67), tapped)
    }

    private fun layoutOf(word: String): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(word, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { val _ = it(layouts) }
        return layouts.single()
    }

    private fun tagged(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true).getBoundsInRoot()

    /**
     * Everything stays on the button at this [fontScale], as on the sideways one: the word one whole line
     * 6 dp from the outline, less a pixel for rounding, and the backpack and dots inside it. "Odaberi" used
     * to break inside the word, then, only shrunk, lost its last letter under the outline, and the backpack
     * grew over the edge and pushed the dots out. In every language of the app.
     */
    private fun assertThePickButtonHolds(fontScale: Float) {
        showAtTextSize(fontScale)
        inEveryLanguage(this::speak) { _, resources ->
            val word = resources.getString(R.string.pick_notes)
            val name = resources.getString(R.string.choose_notes)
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
    }

    /**
     * All seven letters (all fifteen notes): the end beads stay inside Pick's rounded ends, inside the outline, at this
     * [fontScale] (the final review of 2026-12-01: seven 12 dp beads ran 3 dp into the outline at twice the text, as the
     * word grows and pushes the row down into the curve). The face is the button's whole 116 x 60; its ends are half
     * circles of 30, the outline drawn inside them.
     */
    private fun assertTheEndBeadsClearTheOutline(fontScale: Float, notes: Set<Int> = StaffNotes.ALL.toSet()) {
        showAtTextSize(fontScale, asking().copy(practiceNotes = notes))
        assertThePickBeadsClearTheEnds(fontScale)
    }

    /** The beads of the Pick button ("Choose notes") clear its rounded ends at [fontScale] (what is on screen is looked at). */
    private fun assertThePickBeadsClearTheEnds(fontScale: Float) {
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
            assertTrue("at $fontScale x the bead at $cx reaches $reach from its end's center, the outline's inside is $inside", reach <= inside)
        }
    }

    @Test
    fun seven_beads_clear_picks_rounded_ends_at_normal_text() = assertTheEndBeadsClearTheOutline(1f)

    @Test
    fun seven_beads_clear_picks_rounded_ends_at_twice_the_text() = assertTheEndBeadsClearTheOutline(2f)

    @Test
    fun six_beads_clear_picks_rounded_ends_at_twice_the_text() = assertTheEndBeadsClearTheOutline(2f, setOf(60, 62, 64, 65, 67, 69))

    @Test
    fun the_pick_button_holds_at_normal_text_in_every_language() = assertThePickButtonHolds(1f)

    @Test
    fun the_pick_button_holds_at_a_larger_text_in_every_language() = assertThePickButtonHolds(1.5f)

    @Test
    fun the_pick_button_holds_at_the_largest_text_in_every_language() = assertThePickButtonHolds(2f)

    /**
     * The fit is for large text only: at the phone's normal text the word is as wide as the plain word in
     * the same style. By width, as `layoutInput.style` keeps the size it was given whatever `autoSize` chose.
     */
    @Test
    fun the_pick_word_keeps_its_size_at_normal_text_in_every_language() {
        compose.setContent {
            LocaleProvider(language) {
                Column {
                    Text(resourcesIn(language).getString(R.string.pick_notes), style = MaterialTheme.typography.titleMedium)
                    NotesContent(state = asking(), actions = NotesActions())
                }
            }
        }
        inEveryLanguage(this::speak) { _, resources ->
            val (plain, onPick) = compose.onAllNodesWithText(resources.getString(R.string.pick_notes), useUnmergedTree = true).fetchSemanticsNodes().map { it.size.width }
            assertEquals(plain, onPick)
        }
    }

    // ---- The grid of games (2026-12-03): the tab opens on it every time, and a game has a round ⬅️ and no pills ----

    private val backToGames = "Back to the games"

    /** On the picker the ⬅️ closes the picker, and a screen reader hears that: the game, not the games. */
    private val backToGame = "Back to the game"

    /** The tiles' words as the pills said them (and the scales game's, 2026-12-03), in the order of [NotesGame.entries]. */
    private val tileWords = listOf("🔎 Find", "👂 Hear", "🎈 Hold", "🪜 Scales")

    @Test
    fun the_tab_opens_on_the_grid_with_a_tile_a_game() {
        show(grid())
        tileWords.forEach { word ->
            // A screen reader hears each tile as a button with its word, and nothing else: the picture is silent.
            val tile = compose.onNodeWithText(word)
            tile.assertIsDisplayed()
            tile.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            assertEquals("the tile of \"$word\" says its word and no more", listOf(word), tile.fetchSemanticsNode().config[SemanticsProperties.Text].map { it.text })
            assertFalse("the tile of \"$word\" carries no description of its picture", ContentDescription in tile.fetchSemanticsNode().config)
        }
        // The group is named as the pills' was.
        compose.onNodeWithContentDescription("Game").assertExists()
        // It is not a game: no staff, no Pick, no back key, and on it Back is the phone's.
        compose.onNodeWithContentDescription(staffDescription).assertDoesNotExist()
        compose.onNodeWithContentDescription("Choose notes").assertDoesNotExist()
        compose.onNodeWithContentDescription(backToGames).assertDoesNotExist()
        assertFalse("on the grid Back is the phone's", back.taken(compose))
        assertTrue("nothing opened by itself", games.isEmpty())
    }

    /**
     * Two tiles by two (since 2026-12-03, the scales game's tile the fourth): Find and Hear on top, Hold and Scales under
     * them, every tile as wide as the others, 16 dp apart across and down, the rows filling the tab's room to its foot.
     */
    @Test
    fun the_grid_stands_two_tiles_by_two() {
        showInWindow(DpSize(411.dp, 700.dp), grid())
        val (find, hear, hold, scales) = tileWords.map { compose.onNodeWithText(it).getBoundsInRoot() }
        val wide = (411.dp - 2 * TabSide - 16.dp) / 2
        listOf(find, hear, hold, scales).forEach { assertTrue("a tile is $wide wide, is ${it.width}", abs((it.width - wide).value) <= 1f) }
        assertTrue("Find and Hear stand level: $find $hear", abs((find.top - hear.top).value) <= 1f)
        assertTrue("16 dp between them: $find $hear", abs((hear.left - find.right - 16.dp).value) <= 1f)
        assertTrue("Hold and Scales stand level: $hold $scales", abs((hold.top - scales.top).value) <= 1f)
        assertTrue("16 dp between them: $hold $scales", abs((scales.left - hold.right - 16.dp).value) <= 1f)
        assertTrue("Hold stands under Find: $find $hold", abs((hold.left - find.left).value) <= 1f)
        assertTrue("Scales stands under Hear: $hear $scales", abs((scales.left - hear.left).value) <= 1f)
        assertTrue("16 dp between the rows: $find $hold", abs((hold.top - find.bottom - 16.dp).value) <= 1f)
        assertTrue("the rows are as tall: $find $hold", abs((hold.height - find.height).value) <= 1f)
        assertTrue("the rows fill the room down to the tab's foot: $scales", abs((scales.bottom - (700.dp - 16.dp)).value) <= 1f)
    }

    @Test
    fun a_tile_opens_its_game() {
        show(grid())
        letTheGridSettle()
        tileWords.forEach { compose.onNodeWithText(it).performClick() }
        assertEquals(NotesGame.entries, games)
    }

    /** The grid answers no tile for a double tap's time after it comes up (`GameGrid`): a test that taps one lets it pass first. */
    private fun letTheGridSettle() = compose.mainClock.advanceTimeBy(doubleTapMillis + 100)

    /** The staff answers no touch for a double tap's time after it comes up (`NoteStaff`): a test that touches it lets it pass first. */
    private fun letTheStaffSettle() = compose.mainClock.advanceTimeBy(doubleTapMillis + 100)

    /**
     * A tap at [point] of the window, the second of a double tap or the first: a finger on that place whatever stands there.
     * The clock is paused in these tests, so what the tap changed is let through (`waitForIdle` applies the state it wrote) and
     * then [tapFrames] frames go by for it to be composed, about 50 ms, well inside a double tap.
     */
    private fun tapAt(point: Offset) {
        compose.onRoot().performTouchInput { click(point) }
        compose.waitForIdle()
        repeat(tapFrames) { compose.mainClock.advanceTimeByFrame() }
    }

    private val tapFrames = 3

    /** What a double tap lasts: the longest between its two taps, which the grid waits out before a tile answers. */
    private val doubleTapMillis = ViewConfiguration.getDoubleTapTimeout().toLong()

    /**
     * A double tap on the ⬅️ closes the game with its first tap and the grid comes up under its second, where the first
     * tile's corner is: that tap must open no game the child did not choose (the spec's anti-goal). Once the grid has stood
     * a double tap's time, a tap at the very same place opens the tile that stands there, Find.
     */
    @Test
    fun a_double_tap_on_the_back_key_opens_no_tile() {
        showInWindow(
            DpSize(411.dp, 800.dp), asking(),
            actions = NotesActions(onCloseGame = { closed += it; state.value = grid() }, onOpenGame = { games += it }),
        )
        compose.mainClock.autoAdvance = false
        val key = compose.onNodeWithContentDescription(backToGames).fetchSemanticsNode().boundsInRoot.center
        tapAt(key)
        assertEquals(listOf("back_key"), closed)
        compose.onNodeWithText("🔎 Find").assertIsDisplayed() // the grid is up
        tapAt(key) // the second tap of the double
        assertTrue("the second tap opened $games, a game the child did not tap", games.isEmpty())
        compose.mainClock.advanceTimeBy(doubleTapMillis + 100)
        tapAt(key)
        assertEquals("a tap after the double tap's time opens the tile that stands there", listOf(NotesGame.FIND), games)
    }

    /**
     * A double tap on a tile opens its game with the first tap and the staff comes up under the second (the review of
     * 2026-12-22): that tap must answer nothing, as the grid's tiles answer none after a double tap on the ⬅️. It answered the
     * place under it, a miss that took a sticker. Once the staff has stood a double tap's time, a tap at the same place answers.
     */
    @Test
    fun a_double_tap_on_a_tile_answers_no_note() {
        showInWindow(
            DpSize(411.dp, 800.dp), asking(),
            actions = NotesActions(onOpenGame = { games += it; state.value = asking() }, onNoteTapped = { tapped += it }),
        )
        val staff = compose.onNodeWithContentDescription(staffDescription).fetchSemanticsNode().boundsInRoot
        compose.change { state.value = grid() }
        val tile = compose.onNodeWithText("🔎 Find").fetchSemanticsNode().boundsInRoot
        val both = tile.intersect(staff)
        assertTrue("Find's tile $tile and the staff $staff share no place to tap", both.width > 0f && both.height > 0f)
        compose.mainClock.autoAdvance = false
        letTheGridSettle()
        tapAt(both.center)
        assertEquals(listOf(NotesGame.FIND), games)
        compose.onNodeWithContentDescription(staffDescription).assertIsDisplayed() // the staff is up
        tapAt(both.center) // the second tap of the double
        assertTrue("the second tap answered $tapped, a place the child did not choose", tapped.isEmpty())
        compose.mainClock.advanceTimeBy(doubleTapMillis + 100)
        tapAt(both.center)
        assertEquals("a tap after the double tap's time answers the place under it", 1, tapped.size)
    }

    /** The staff's wait is the game coming up, not each question: an answer the moment the next note is asked counts. */
    @Test
    fun a_quick_answer_to_the_next_question_counts() {
        showInWindow(DpSize(411.dp, 800.dp), asking(60), actions = NotesActions(onNoteTapped = { tapped += it }))
        compose.mainClock.autoAdvance = false
        compose.mainClock.advanceTimeBy(doubleTapMillis + 100)
        val staff = compose.onNodeWithContentDescription(staffDescription).fetchSemanticsNode().boundsInRoot.center
        /** The round moves on, and the one frame that draws it goes by: the clock is paused. */
        fun becomes(round: NotesRound) {
            compose.change { state.value = round }
            compose.mainClock.advanceTimeByFrame()
        }
        tapAt(staff)
        assertEquals(1, tapped.size)
        becomes(asking(60).copy(solved = true)) // the answer shows: the staff takes no touch
        tapAt(staff)
        assertEquals(1, tapped.size)
        becomes(asking(64)) // and the next note is asked
        tapAt(staff)
        assertEquals("the tap on the next question, as soon as it is drawn", 2, tapped.size)
    }

    /**
     * A slow double tap: the second press comes inside the double tap's time but is let go after it, which counts as a tap on the
     * tile that stands there unless the grid took the press itself. It is held back whole: the tile does not sink under the
     * press (no press look), and the release after the wait opens nothing. A press after the wait does sink, and opens.
     */
    @Test
    fun a_press_that_begins_inside_the_wait_shows_no_press_and_opens_nothing_when_let_go_after_it() {
        showInWindow(
            DpSize(411.dp, 800.dp), asking(),
            actions = NotesActions(onCloseGame = { closed += it; state.value = grid() }, onOpenGame = { games += it }),
        )
        compose.mainClock.autoAdvance = false
        val key = compose.onNodeWithContentDescription(backToGames).fetchSemanticsNode().boundsInRoot.center
        tapAt(key) // the first tap: the game closes, the grid is up
        val find = compose.onNodeWithText("🔎 Find")
        val resting = find.getBoundsInRoot().top
        fun pressAt(point: Offset) {
            compose.onRoot().performTouchInput { down(point) }
            repeat(tapFrames) { compose.mainClock.advanceTimeByFrame() }
        }
        fun letGo() {
            compose.onRoot().performTouchInput { up() }
            repeat(tapFrames) { compose.mainClock.advanceTimeByFrame() }
        }
        pressAt(key) // the second press of the double, inside the wait
        assertTrue("the tile sank under a press inside the wait: ${find.getBoundsInRoot().top} from $resting", abs((find.getBoundsInRoot().top - resting).value) <= 0.5f)
        compose.mainClock.advanceTimeBy(doubleTapMillis + 100) // held past the wait
        letGo()
        assertTrue("a press begun inside the wait opened $games when it was let go after it", games.isEmpty())

        pressAt(key) // a press after the wait: the tile sinks, and it opens when let go
        assertTrue("a press after the wait should sink the tile: ${find.getBoundsInRoot().top} from $resting", (find.getBoundsInRoot().top - resting).value >= 1f)
        letGo()
        assertEquals("a press after the wait opens the tile that stands there", listOf(NotesGame.FIND), games)
    }

    /**
     * The same on Hold's microphone card: Not now, low in the middle, and the Hold tile that comes up where it was. Its left
     * part is tapped: since the grid stands two by two (2026-12-03) the pill's middle falls in the gap between Hold and Scales.
     */
    @Test
    fun a_double_tap_on_not_now_opens_no_tile() {
        notNowGoesToGrid = true
        showHold(mic = MicAccess())
        compose.mainClock.autoAdvance = false
        val pill = compose.onNodeWithText("Not now").fetchSemanticsNode().boundsInRoot
        val notNowAt = Offset(pill.left + pill.width * 0.15f, pill.center.y)
        tapAt(notNowAt)
        assertEquals(1, notNow)
        compose.onNodeWithText("🎈 Hold").assertIsDisplayed() // the grid is up
        val hold = compose.onNodeWithText("🎈 Hold").fetchSemanticsNode().boundsInRoot
        assertTrue("the tap lands on Hold's tile: $notNowAt in $hold", hold.contains(notNowAt))
        tapAt(notNowAt)
        assertTrue("the second tap opened $games, a game the child did not tap", games.isEmpty())
        compose.mainClock.advanceTimeBy(doubleTapMillis + 100)
        tapAt(notNowAt)
        assertEquals("a tap after the double tap's time opens the tile that stands there, Hold", listOf(NotesGame.HOLD), games)
    }

    @Test
    fun the_game_shows_no_pills_and_a_back_key() {
        show(asking(60))
        fun assertNoPillsAndTheKey(where: String, key: String = backToGames) {
            tileWords.forEach { word -> assertTrue("$where: no \"$word\" tile or pill", compose.onAllNodesWithText(word).fetchSemanticsNodes().isEmpty()) }
            compose.onNodeWithContentDescription("Game").assertDoesNotExist()
            compose.onNodeWithContentDescription(key).assertIsDisplayed()
        }
        assertNoPillsAndTheKey("Find")
        compose.runOnIdle { state.value = hearing() }
        assertNoPillsAndTheKey("Hear")
        compose.onNodeWithContentDescription("Choose notes").performClick()
        assertNoPillsAndTheKey("the picker", key = backToGame)
        compose.onNodeWithText("OK").performClick()
        compose.runOnIdle { state.value = over(8) }
        assertNoPillsAndTheKey("the summary")
    }

    @Test
    fun the_back_key_and_the_phones_back_go_to_the_grid() {
        show(asking())
        assertTrue("in a game Back is the game's", back.taken(compose))
        compose.onNodeWithContentDescription(backToGames).performClick()
        assertEquals(listOf("back_key"), closed)
        back.press(compose)
        assertEquals(listOf("back_key", "back_button"), closed)
    }

    @Test
    fun back_closes_the_picker_first() {
        show(asking())
        compose.onNodeWithContentDescription("Choose notes").performClick()
        compose.onNodeWithText("Which notes?").assertIsDisplayed()
        back.press(compose)
        compose.onNodeWithText("Which notes?").assertDoesNotExist()
        assertTrue("the picker is what Back closes first", closed.isEmpty())
        compose.onNodeWithContentDescription(staffDescription).assertIsDisplayed()
        assertTrue("and then the game is Back's", back.taken(compose))
        back.press(compose)
        assertEquals(listOf("back_button"), closed)
    }

    /**
     * The picker's being open is saved with the screen, and the game's being open is the view model's, which a process the
     * phone ended does not bring back: the app comes up on the grid (the review of 2026-12-22). The saved "open" waited there
     * unread, and the next tile opened its game on the picker.
     */
    @Test
    fun a_game_opened_on_the_grid_the_app_came_back_to_shows_its_question_and_not_the_picker() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            LocaleProvider(Locale.ENGLISH) {
                // The view model's round, which only this process holds: a restored screen builds it anew, on the grid.
                var round by remember { mutableStateOf(asking().copy(gameOpen = false)) }
                NotesContent(state = round, actions = NotesActions(onOpenGame = { round = asking() }))
            }
        }
        letTheGridSettle()
        compose.onNodeWithText("🔎 Find").performClick()
        compose.onNodeWithContentDescription("Choose notes").performClick()
        compose.onNodeWithText("Which notes?").assertIsDisplayed()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("🔎 Find").assertIsDisplayed()
        letTheGridSettle()
        compose.onNodeWithText("🔎 Find").performClick()
        compose.onNodeWithContentDescription(staffDescription).assertIsDisplayed()
        compose.onNodeWithText("Which notes?").assertDoesNotExist()
    }

    /** On the picker the ⬅️ is its way out as OK is: the notes as chosen, the game still open. */
    @Test
    fun the_back_key_on_the_picker_closes_the_picker_as_ok_does() {
        show(asking())
        compose.onNodeWithContentDescription("Choose notes").performClick()
        compose.onNodeWithText("Which notes?").assertIsDisplayed()
        compose.onNodeWithContentDescription(backToGame).performClick()
        compose.onNodeWithText("Which notes?").assertDoesNotExist()
        compose.onNodeWithContentDescription(staffDescription).assertIsDisplayed()
        assertTrue("it closed the picker and not the game", closed.isEmpty())
    }

    /**
     * What the ⬅️ does is what a screen reader hears: "Back to the games" while it goes to the grid, "Back to the game" on
     * the picker, where it closes the picker (in both languages), and the other name is not there at the same time.
     */
    @Test
    fun the_back_key_is_named_for_what_it_does() {
        show(asking())
        compose.onNodeWithContentDescription(backToGames).assertIsDisplayed()
        compose.onNodeWithContentDescription(backToGame).assertDoesNotExist()
        compose.onNodeWithContentDescription("Choose notes").performClick()
        compose.onNodeWithContentDescription(backToGame).assertIsDisplayed()
        compose.onNodeWithContentDescription(backToGames).assertDoesNotExist()
        compose.onNodeWithText("OK").performClick()
        compose.onNodeWithContentDescription(backToGames).assertIsDisplayed()
        compose.onNodeWithContentDescription(backToGame).assertDoesNotExist()
    }

    @Test
    fun the_back_key_is_named_for_what_it_does_in_croatian() {
        show(asking(), Locale.forLanguageTag("hr"))
        compose.onNodeWithContentDescription("Natrag na igre").assertIsDisplayed()
        compose.onNodeWithContentDescription("Odaberi note").performClick()
        compose.onNodeWithContentDescription("Natrag na igru").assertIsDisplayed()
        compose.onNodeWithContentDescription("Natrag na igre").assertDoesNotExist()
    }

    /**
     * The line stands level with the ⬅️'s middle, in Find, in Hear and in Hold: a 40 dp line in the 48 dp row is centered on the
     * key and not hung from the row's top (a line is as tall as its font makes it, and a short one must not ride high).
     */
    @Test
    fun the_line_is_centered_on_the_back_key() {
        showHold()
        fun assertLevel(where: String, words: String) {
            val key = compose.onNodeWithContentDescription(backToGames).getBoundsInRoot()
            val line = compose.onNodeWithText(words).getBoundsInRoot()
            val gap = ((key.top + key.bottom) / 2 - (line.top + line.bottom) / 2).value
            assertTrue("$where: the line $line is $gap dp off the key's middle $key", abs(gap) <= 1f)
        }
        assertLevel("Hold", "🎈 Play and hold")
        compose.change { state.value = asking() }
        assertLevel("Find", "👆 Slide, let go")
        compose.change { state.value = hearing() }
        assertLevel("Hear", "❓ Find the next note")
    }

    /** A picker left open when the game closed (the tab was left) is not there on the grid, nor under the next game. */
    @Test
    fun a_picker_left_open_does_not_outlive_its_game() {
        show(asking())
        compose.onNodeWithContentDescription("Choose notes").performClick()
        compose.change { state.value = grid() }
        assertFalse("on the grid Back is the phone's, whatever was open", back.taken(compose))
        compose.change { state.value = asking() }
        compose.onNodeWithText("Which notes?").assertDoesNotExist()
        compose.onNodeWithContentDescription(staffDescription).assertIsDisplayed()
    }

    @Test
    fun the_back_key_stands_in_the_same_place_on_the_question_the_picker_and_the_summary() {
        showInWindow(DpSize(411.dp, 800.dp), asking())
        fun key(description: String = backToGames) = compose.onNodeWithContentDescription(description).getBoundsInRoot()
        val question = key()
        assertTrue("the key is 48 dp round: $question", abs((question.width - 48.dp).value) <= 0.5f && abs((question.height - 48.dp).value) <= 0.5f)
        assertTrue("it heads the column at its start: $question", abs((question.left - TabSide).value) <= 0.5f)
        compose.runOnIdle { state.value = hearing() }
        assertEquals("Hear", question, key())
        compose.onNodeWithContentDescription("Choose notes").performClick()
        assertEquals("the picker", question, key(backToGame))
        compose.onNodeWithText("OK").performClick()
        compose.runOnIdle { state.value = over(8) }
        assertEquals("the summary", question, key())
    }

    /**
     * Every tile's word stays whole at twice the text on a 360 dp phone and on a 411 dp one: one line, not cut short
     * with an ellipsis, not wider than its room, and each picture inside its tile, in every language of the app.
     */
    private fun assertTheTileWordsHold() {
        showInWindow(DpSize(360.dp, 800.dp), grid(), fontScale = 2f)
        inEveryLanguage(this::speak) { _, resources ->
            val words = listOf(R.string.find_note, R.string.hear_game, R.string.hold_game, R.string.scales_game).map { resources.getString(it) }
            assertTheTileWordsHoldIn(words)
        }
    }

    private fun assertTheTileWordsHoldIn(words: List<String>) {
        listOf(360, 411).forEach { width ->
            compose.change { window.value = DpSize(width.dp, 800.dp) }
            words.forEach { word ->
                val layout = layoutOf(word)
                val says = "$width dp wide at twice the text, \"$word\""
                assertEquals("$says is ${layout.lineCount} lines", 1, layout.lineCount)
                assertFalse("$says is cut short", layout.isLineEllipsized(0))
                assertTrue("$says is wider than its ${layout.size.width} px", layout.multiParagraph.maxIntrinsicWidth <= layout.size.width + 1)
                val tile = compose.onNodeWithText(word).getBoundsInRoot()
                val box = compose.onNodeWithText(word, useUnmergedTree = true).getUnclippedBoundsInRoot()
                assertTrue("$says: its box $box is not inside its tile $tile", box.left >= tile.left && box.right <= tile.right && box.bottom <= tile.bottom)
            }
            NotesGame.entries.forEach { game ->
                val tile = compose.onNodeWithText(words[game.ordinal]).getBoundsInRoot()
                val picture = tagged("tile_picture_${game.name.lowercase()}")
                val inside = tile.left + OutlineWidth
                assertTrue("$width dp: ${game.name}'s picture $picture is not inside its tile $tile", picture.left >= inside && picture.right <= tile.right - OutlineWidth && picture.top >= tile.top + OutlineWidth)
                assertTrue("$width dp: ${game.name}'s picture is $picture, about 100 dp tall", abs((picture.height - 100.dp).value) <= 0.5f)
                assertTrue("$width dp: ${game.name}'s picture is $picture, not wider than 150 dp", picture.width <= 150.dp + 0.5.dp)
            }
        }
    }

    @Test
    fun the_tile_words_keep_whole_at_twice_the_text_in_every_language() = assertTheTileWordsHold()

    /**
     * The pictures are drawn in the theme's own colors, by day and by night: Find's staff in the text color with its
     * slot's yellow, Hear's two heads in their letters' colors (G and B), Hold's balloon in G's, and the scales game's
     * rising run of four (E F G A) in their letters' colors on its staff.
     */
    private fun assertTheTilePicturesAreDrawn(dark: Boolean) {
        needsDevice()
        show(grid(), dark = dark)
        val ink = (if (dark) DarkFluteColors else LightFluteColors).text
        fun pixels(game: NotesGame): PixelMap = compose.onNodeWithTag("tile_picture_${game.name.lowercase()}", useUnmergedTree = true).captureToImage().toPixelMap()
        fun PixelMap.has(color: Color) = (0 until width).any { x -> (0 until height).any { y -> this[x, y].isNear(color, 0.06f) } }
        val find = pixels(NotesGame.FIND)
        assertTrue("Find's staff lines are the theme's text color $ink", find.has(ink))
        val hear = pixels(NotesGame.HEAR)
        assertTrue("Hear's staff lines are the theme's text color $ink", hear.has(ink))
        assertTrue("Hear's first head is G's color", hear.has(noteColor(67)))
        assertTrue("Hear's second head is B's color", hear.has(noteColor(71)))
        assertTrue("Hold's balloon is G's color", pixels(NotesGame.HOLD).has(noteColor(67)))
        val scales = pixels(NotesGame.SCALES)
        assertTrue("the scales game's staff lines are the theme's text color $ink", scales.has(ink))
        listOf(64 to "E", 65 to "F", 67 to "G", 69 to "A").forEach { (midi, letter) ->
            assertTrue("the scales game's run has a head in $letter's color", scales.has(noteColor(midi)))
        }
    }

    @Test
    fun the_tile_pictures_are_drawn_by_day() = assertTheTilePicturesAreDrawn(dark = false)

    @Test
    fun the_tile_pictures_are_drawn_by_night() = assertTheTilePicturesAreDrawn(dark = true)

    /**
     * A tab too short for the tiles at twice the text scrolls, and no tile is squeezed: at 411 x 420 dp (the grid wants 436
     * for two rows of at least 200 dp) every tile is 200 dp tall or more with its word whole, and the last tile, the scales
     * game's, is reached by scrolling.
     */
    @Test
    fun a_short_tab_scrolls_the_grid_and_squeezes_no_tile() {
        showInWindow(DpSize(411.dp, 420.dp), grid(), fontScale = 2f, actions = NotesActions(onOpenGame = { games += it }))
        assertTrue("the grid scrolls", compose.onAllNodes(hasScrollAction()).fetchSemanticsNodes().isNotEmpty())
        tileWords.forEach { word ->
            val tile = compose.onNodeWithText(word).getUnclippedBoundsInRoot()
            assertTrue("\"$word\"'s tile is ${tile.height} tall, not 200 dp", tile.height >= 200.dp - 0.5.dp)
            assertWhole("at twice the text on a short tab", compose.onNodeWithText(word, useUnmergedTree = true), textScale = 2f)
        }
        compose.onNodeWithText("🪜 Scales").performScrollTo().assertIsDisplayed()
        letTheGridSettle()
        compose.onNodeWithText("🪜 Scales").performClick()
        assertEquals(listOf(NotesGame.SCALES), games)
    }

    @Test
    fun the_back_key_is_named_in_croatian() {
        show(asking(), Locale.forLanguageTag("hr"))
        compose.onNodeWithContentDescription("Natrag na igre").assertIsDisplayed()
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
        letTheStaffSettle()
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
     * answered: the staff going away cancels the touch, and a canceled touch answers nothing.
     */
    @Test
    fun a_finger_left_down_is_forgotten_when_the_question_goes() {
        show(hearing())
        letTheStaffSettle()
        compose.onNodeWithContentDescription(hearStaffDescription).performTouchInput { down(center) }
        compose.onNodeWithText("👆 Slide, let go").assertIsDisplayed()
        compose.change { state.value = over(8) }
        compose.change { state.value = hearing() }
        compose.onNodeWithContentDescription("Hear it again").assertIsEnabled()
        compose.onNodeWithText("👆 Slide, let go").assertDoesNotExist()
        assertTrue("the question went with the finger down, so nothing is answered: $tapped", tapped.isEmpty())
    }

    /**
     * A touch the system takes back (a cancel: the shade pulled down, the back gesture, the staff going away) is
     * not a lift: nothing is answered, and the place goes, so the speaker bubble is ready again.
     */
    @Test
    fun a_canceled_touch_answers_nothing() {
        show(hearing())
        letTheStaffSettle()
        val staff = compose.onNodeWithContentDescription(hearStaffDescription)
        staff.performTouchInput { down(center) }
        compose.onNodeWithContentDescription("Hear it again").assertIsNotEnabled()
        staff.performTouchInput { cancel() }
        compose.waitForIdle()
        assertTrue("a canceled touch answered $tapped", tapped.isEmpty())
        compose.onNodeWithContentDescription("Hear it again").assertIsEnabled()
        compose.onNodeWithText("👆 Slide, let go").assertDoesNotExist()
    }

    /** A plain touch, down and up on one place with no slide, answers that place. */
    @Test
    fun a_plain_down_and_up_answers_the_place() {
        show(asking(62))
        letTheStaffSettle()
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
        letTheStaffSettle()
        compose.onNodeWithContentDescription(hearStaffDescription).performTouchInput { down(center) }
        compose.onNodeWithContentDescription("Hear it again").assertIsNotEnabled()
        compose.change { state.value = state.value.copy(phrasePlaying = true) }
        compose.onNodeWithContentDescription("Hear it again").assertIsEnabled()
        compose.change { state.value = state.value.copy(phrasePlaying = false) }
        compose.onNodeWithText("👆 Slide, let go").assertDoesNotExist()
        compose.onNodeWithContentDescription("Hear it again").assertIsEnabled()
    }

    /**
     * A phrase is asked for as it comes on screen and only then: the staff shown asks once; a new phrase drawn
     * while the picker covers the staff (a note toggled there) asks nothing, and the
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
        compose.change { state.value = state.value.copy(phraseId = state.value.phraseId + 1) }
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
     * The given note and the ones placed so far sit on the staff in their letters' colors, side by side
     * and not on top of each other: E and F of E F G A with two placed, G (the note to place) not yet.
     * The center of a head is its fill, whatever line or ledger line runs through it.
     */
    @Test
    fun hear_shows_the_given_and_placed_notes_on_the_staff() {
        needsDevice()
        show(asking(67).copy(game = NotesGame.HEAR, phrase = listOf(64, 65, 67, 69), placed = 2))
        val image = compose.onNodeWithContentDescription(hearStaffDescription).captureToImage().toPixelMap()
        val visible = StaffNotes.visiblePositions(StaffNotes.DEFAULT_PRACTICE)
        val pitch = image.height / (visible.count() + 2f)
        fun colorAt(column: Float, midi: Int): Int {
            val y = (visible.last - StaffNotes.positionOf(midi) + 1.5f) * pitch
            return image[(image.width * column).toInt(), y.toInt()].toArgb()
        }
        assertEquals("E, the given note, at the first column", NoteLetterColors[2].toArgb(), colorAt(0.26f, 64))
        assertEquals("F, placed, at the second column", NoteLetterColors[3].toArgb(), colorAt(0.42f, 65))
        assertTrue("G is still to place, so its column is bare", colorAt(0.58f, 67) != NoteLetterColors[4].toArgb())
        assertTrue("A is not asked yet, so its column is bare", colorAt(0.74f, 69) != NoteLetterColors[5].toArgb())
    }

    @Test
    fun the_staff_takes_no_answer_while_the_phrase_plays() {
        show(hearing().copy(phrasePlaying = true))
        letTheStaffSettle()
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
     * Every headline the summary can have (best first: scores 10, 8, 5 and 2, one per tier of
     * `headlineFor`) and then the picker's title, opened with Pick, each whole in the hero row at twice the text, in every
     * language of the app: on the emulator's 411 dp, or in a window [width] wide (360 for the narrowest phone).
     */
    private fun assertTheHeroWordsFit(width: Dp? = null) {
        if (width == null) showAtTextSize(2f, over(10)) else showInWindow(DpSize(width, 800.dp), over(10), fontScale = 2f)
        val headlines = listOf(R.string.round_amazing, R.string.round_great, R.string.round_good, R.string.round_keep_going)
        inEveryLanguage(this::speak, recover = this::closePickAfterAMiss) { _, resources ->
            listOf(10, 8, 5, 2).zip(headlines).forEach { (score, headline) ->
                compose.change { state.value = over(score) }
                assertTheHeroWordFits(resources.getString(headline))
            }
            compose.onNodeWithContentDescription(resources.getString(R.string.choose_notes)).performClick()
            assertTheHeroWordFits(resources.getString(R.string.choose_notes_title))
            // OK closes the picker, so the next language starts on the summary.
            compose.onNodeWithText(resources.getString(R.string.choose_notes_done)).performClick()
            compose.waitForIdle()
        }
    }

    @Test
    fun the_picker_title_and_the_headline_fit_the_hero_row_at_twice_the_text_in_every_language() = assertTheHeroWordsFit()

    @Test
    fun the_picker_title_and_the_headline_fit_a_360_dp_phone_at_twice_the_text_in_every_language() = assertTheHeroWordsFit(width = 360.dp)

    /**
     * The summary's headline, Find's, Hear's, Hold's and the scales game's, shrinks to [HeadlineFloor] before it is cut: a size in
     * dp (`ui/CLAUDE.md`: a floor in sp doubles at the largest text). The fit tests above fail when the floor rises past what the
     * longest headline needs at twice the text on a 360 dp phone (about 22.7 dp; the mutation run of 2026-12-03 at 24 dp and at 40
     * dp, with the scales words' tests); one between 11 and 22 dp passes them, so this pins the value too.
     */
    @Test
    fun the_headline_floor_is_11_dp() {
        assertEquals(11.dp, HeadlineFloor)
    }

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
     * Hear's line beside the back key asks while nothing else is said: "Find the next note" at rest, "Listen" while
     * the phrase plays (the staff takes no answer then), nothing in Find. In Croatian "Slušaj" is also the Hear
     * tile's word, so the line is counted by what is on screen without it, not by there being one node. English and Croatian as typed
     * (their words are asserted as they are), the app's four newer languages with their words read from their own strings.
     */
    private fun assertTheHearPromptAsksForTheNextNote(locale: Locale, prompt: String, listen: String) {
        show(hearing(), locale)
        compose.onNodeWithText(prompt).assertIsDisplayed()
        val others = compose.onAllNodesWithText(listen).fetchSemanticsNodes().size

        compose.runOnIdle { state.value = state.value.copy(phrasePlaying = true) }
        compose.onAllNodesWithText(listen).assertCountEquals(others + 1)
        compose.onNodeWithText(prompt).assertDoesNotExist()

        compose.runOnIdle { state.value = asking(60) }
        compose.onNodeWithText(prompt).assertDoesNotExist()
        compose.onAllNodesWithText(listen).assertCountEquals(others)
    }

    @Test
    fun hear_asks_for_the_next_note_while_waiting() =
        assertTheHearPromptAsksForTheNextNote(Locale.ENGLISH, "❓ Find the next note", "👂 Listen")

    @Test
    fun hear_asks_for_the_next_note_while_waiting_in_croatian() =
        assertTheHearPromptAsksForTheNextNote(Locale.forLanguageTag("hr"), "❓ Nađi sljedeću notu", "👂 Slušaj")

    @Test
    fun hear_asks_for_the_next_note_while_waiting_in_the_newer_languages() {
        show(hearing())
        inEveryLanguage(this::speak, NEWER_LOCALES) { _, resources ->
            val prompt = resources.getString(R.string.hear_prompt)
            val listen = resources.getString(R.string.notes_listening)
            compose.change { state.value = hearing() }
            compose.onNodeWithText(prompt).assertIsDisplayed()
            val others = compose.onAllNodesWithText(listen).fetchSemanticsNodes().size

            compose.runOnIdle { state.value = state.value.copy(phrasePlaying = true) }
            compose.onAllNodesWithText(listen).assertCountEquals(others + 1)
            compose.onNodeWithText(prompt).assertDoesNotExist()

            compose.runOnIdle { state.value = asking(60) }
            compose.onNodeWithText(prompt).assertDoesNotExist()
            compose.onAllNodesWithText(listen).assertCountEquals(others)
        }
    }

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

        /** The pixel on the middle of position 3's place, at [x] pixels from the left. */
        fun atXOnPlace3(x: Float): Color = image[x.toInt(), middleOf(3).toInt()]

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

        compose.change { state.value = state.value.copy(wrongTaps = setOf(62), lastWrongTap = 62) }
        val missed = staffPixels()
        assertFalse("no ❓ in the slot of the note to find after a miss", missed.any(0.42f, 6f, 8f, ::isRed))
        assertFalse("no ❓ in a later slot after a miss", missed.any(0.58f, 6f, 8f, ::isReddish))
        assertFalse("no ❓ in the last slot after a miss", missed.any(0.74f, 6f, 8f, ::isReddish))
        assertTrue("the capsule of the note to find stays: ${missed.at(0.42f, 8, 0.3f)}", isYellowish(missed.at(0.42f, 8, 0.3f)))
    }

    /**
     * At night the slot of the note to find is outlined in the text color (white), as the staff's lines are, and not in
     * the outline color, which is almost the card's own navy there: its left edge has bright pixels in a stretch of rows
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
        val center = staff.width * 0.58f
        val r = staff.slotHalf
        assertTrue("this window is too small for a slot as wide as a place: $r px against a pitch of ${staff.pitch}", r >= staff.pitch - 1f)
        val stroke = 1.5f * staff.pxPerDp
        val rows = (staff.middleOf(0) - stroke + 1f).toInt()..(staff.middleOf(0) + stroke - 1f).toInt()

        var examined = 0
        for (y in rows) {
            val d = staff.slotBottom - y
            // Where the outline's outer edge is on this row: the circle of the rounded end, a stroke wider.
            val outer = if (d < r) sqrt((r + stroke) * (r + stroke) - (r - d) * (r - d)) else r + stroke
            val poke = (center - staff.pitch).toInt()..(center - outer - 2f).toInt()
            examined += poke.count()
            assertFalse(
                "the stub pokes out of the slot at row $y, $d px over the capsule's bottom",
                poke.any { x -> staff[x, y].luminance() < 0.7f },
            )
        }
        assertTrue("this window is too small to show a stub poking out: $examined px looked at", examined >= 10)

        val middle = (center - r / 2).toInt()..(center + r / 2).toInt()
        assertTrue("the stub is still drawn inside the slot", rows.any { y -> middle.any { x -> staff[x, y].luminance() < 0.7f } })
    }

    /**
     * Hear's prompt in the one line of the upright screen at twice the text, on the narrowest phone and the one the
     * emulator is: whole, not cut at the end (the line is as wide as its words, not wider than the room it has), in every
     * language of the app.
     */
    @Test
    fun the_hear_prompt_holds_at_twice_the_text_in_every_language() {
        showInWindow(DpSize(360.dp, 800.dp), hearing(), fontScale = 2f)
        inEveryLanguage(this::speak) { _, resources ->
            val prompt = resources.getString(R.string.hear_prompt)
            listOf(360, 411).forEach { width ->
                compose.change { window.value = DpSize(width.dp, 800.dp) }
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
    }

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

        compose.change { state.value = state.value.copy(phrasePlaying = true, sounding = 0) }
        val first = staffPixels()
        assertTrue("the given note sounds, so its halo is yellow: ${first.at(0.42f, 1, dy = -0.6f)}", isYellowish(first.at(0.42f, 1, dy = -0.6f)))
        assertEquals("the slot is at rest while the first note sounds", restBlue, first.at(0.58f, 8, 0.3f).blue, 0.02f)

        compose.change { state.value = state.value.copy(sounding = 1) }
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
        val near = staff.atXOnPlace3(capsule - staff.slotHalf + depth)
        val far = staff.atXOnPlace3(capsule + staff.slotHalf - depth)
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

        compose.change { state.value = done.copy(sounding = 0) }
        assertFalse("no halo on the found note while the first one sounds: ${halo()}", isYellowish(halo()))

        compose.change { state.value = done.copy(sounding = 1) }
        assertTrue("the found note sounds, so its halo is yellow: ${halo()}", isYellowish(halo()))

        compose.change { state.value = done.copy(sounding = null) }
        assertFalse("the halo goes out with the sound: ${halo()}", isYellowish(halo()))
    }

    /**
     * A found note is the music font's filled head (since 2026-11-24, the user's pick B): its letter's color with an ink
     * edge, which keeps an E in sight on the yellow bands and halo (E a yellow until 2026-12-01, a gold since), by day and
     * at night.
     */
    @Test
    fun a_found_note_is_its_letters_color_with_an_ink_edge() = assertFoundNoteLook(dark = false)

    @Test
    fun a_found_note_is_its_letters_color_with_an_ink_edge_at_night() = assertFoundNoteLook(dark = true)

    private fun assertFoundNoteLook(dark: Boolean) {
        needsDevice()
        show(asking(64).copy(solved = true), dark = dark)
        val outline = if (dark) DarkFluteColors.outline else LightFluteColors.outline
        val staff = staffPixels(staffDescription)
        assertTrue("dark $dark: the head is E's color", staff.at(0.5f, 2).isNear(NoteLetterColors[2], 0.08f))
        assertTrue("dark $dark: an ink edge over the head", staff.columnAbove(0.5f, 2, 0.3f, 0.65f).any { it.isNear(outline, 0.08f) })
    }

    /**
     * An E sounding on its yellow halo (the plan's first review focus, when E was yellow; a gold since 2026-12-01): up the
     * column from its middle, E's color,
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
        assertTrue("dark $dark: the head is E's color", staff.at(column, 2).isNear(NoteLetterColors[2], 0.08f))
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

        compose.change { state.value = state.value.copy(solved = true) }
        assertFalse("solved: nothing yellow in the column away from the note: ${spot()}", isYellowish(spot()))
        assertFalse("solved: no ❓ down the column", mark())
    }

    /** A finger down is answering: the line says how, not what, and the ❓ gives way to the see-through note. */
    @Test
    fun the_question_mark_gives_way_to_the_finger() {
        needsDevice()
        show(hearing())
        letTheStaffSettle()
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
        compose.onNodeWithContentDescription(backToGames).assertIsDisplayed()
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
     * The feedback line stands in the row of the back key, beside it (the grid's build of 2026-12-03: the pills' 64 dp and
     * the line's own 40 became one 48 dp row), over the hero row's buttons and the staff, which keep the order of
     * 2026-11-18 (the user: "idea is to make all tabs and views with same structure or order of elements"): the words, then
     * the buttons, then the staff, and the round's stars last.
     */
    @Test
    fun the_feedback_stands_beside_the_back_key_and_over_the_buttons_and_the_staff() {
        show(asking(60).copy(wrongTaps = setOf(62), lastWrongTap = 62))
        val key = compose.onNodeWithContentDescription(backToGames).getBoundsInRoot()
        val pick = compose.onNodeWithContentDescription("Choose notes").getBoundsInRoot()
        val staff = compose.onNodeWithContentDescription(staffDescription).getBoundsInRoot()
        val feedback = compose.onNodeWithText("🙈 Try again").getBoundsInRoot()
        val stars = compose.onNodeWithContentDescription("Round progress, 0 of 10 notes").getBoundsInRoot()
        assertTrue("feedback $feedback should be right of the back key $key", feedback.left >= key.right)
        assertTrue("feedback $feedback should be level with the key $key", feedback.top >= key.top && feedback.bottom <= key.bottom)
        assertTrue("the Pick button $pick should be under the feedback $feedback", pick.top >= feedback.bottom)
        assertTrue("the staff $staff should be under the Pick button $pick", staff.top >= pick.bottom)
        assertTrue("stars $stars should be under the staff $staff", stars.top >= staff.bottom)
    }

    /** Hear's line is in the same place: beside the back key and over the speaker bubble. */
    @Test
    fun hears_prompt_stands_beside_the_back_key_and_over_the_speaker() {
        show(hearing())
        val key = compose.onNodeWithContentDescription(backToGames).getBoundsInRoot()
        val speaker = compose.onNodeWithContentDescription("Hear it again").getBoundsInRoot()
        val prompt = compose.onNodeWithText("❓ Find the next note").getBoundsInRoot()
        assertTrue("the prompt $prompt should be right of the back key $key", prompt.left >= key.right)
        assertTrue("the prompt $prompt should be level with the key $key", prompt.top >= key.top && prompt.bottom <= key.bottom)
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
        letTheStaffSettle()
        compose.onNodeWithContentDescription("Staff position 1").performClick()
        compose.onNodeWithContentDescription("Staff position 15").performClick()
        assertEquals(listOf(60, 84), tapped)
    }

    @Test
    fun a_finger_on_the_staff_places_the_note_and_letting_go_answers() {
        show(asking(60))
        letTheStaffSettle()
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
        show(asking(), Locale.forLanguageTag("hr"))
        compose.onNodeWithText("👆 Povuci i pusti").assertIsDisplayed()
    }

    /** Find's one column has the slot Hear's columns have: the ❓ in the middle of the staff, until a finger is down. */
    @Test
    fun find_has_a_slot_for_the_note_to_find() {
        needsDevice()
        show(asking())
        letTheStaffSettle()
        assertTrue("Find's column has a ❓ at rest", staffPixels(staffDescription).any(0.5f, 6f, 8f, ::isRed))
        compose.onNodeWithContentDescription(staffDescription).performTouchInput { down(center) }
        assertFalse("no ❓ while a finger is down", staffPixels(staffDescription).any(0.5f, 6f, 8f, ::isRed))
    }

    // ---- The phone's Back ----

    @Test
    fun back_closes_the_picker_as_ok_does() {
        show(asking())
        assertTrue("in a game with the staff on screen Back is the game's", back.taken(compose))
        compose.onNodeWithContentDescription("Choose notes").performClick()
        compose.onNodeWithText("Which notes?").assertIsDisplayed()
        back.press(compose)
        compose.onNodeWithText("Which notes?").assertDoesNotExist()
        compose.onNodeWithContentDescription(staffDescription).assertIsDisplayed()
        assertTrue("the game is still open: the picker took that Back", closed.isEmpty())
    }

    @Test
    fun sliding_off_the_staff_answers_nothing() {
        show(asking(60))
        letTheStaffSettle()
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
        letTheStaffSettle()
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
        val description = block.fetchSemanticsNode().config[ContentDescription].joinToString()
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
     * bars, which leaves the stage 463 dp inside (713 less the column's 4 and 16, the back row's 48, the hero
     * row's 76, the places' 32, three gaps of 14 and the stage's own 32; 442 while the pills' 69 stood where the
     * back row's 48 does). Since 2026-11-10 the summary is the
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
        compose.change { state.value = over(8).copy(askedThisRound = tenNotes) }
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
        compose.change { state.value = over(8).copy(askedThisRound = tenNotes) }
        val ten = block()
        assertTrue("ten keys are ${ten.width} wide, two rows of five", ten.width >= 330.dp && ten.width <= 340.dp)
        // Two rows and the 8 dp between them.
        assertTrue("two rows are ${ten.height} tall", abs((ten.height - 154.6.dp).value) <= 2f)
    }

    /**
     * The keys' color rises as the summary opens: a key starts as full as its note was when the round began and
     * ends where the round took it. E4 here went from nothing to half: before the rise the key's lower part is its
     * pale tint, after it the letter's own color. The spot is a quarter of the key up from its bottom, clear of the name.
     */
    @Test
    fun the_keys_color_rises_from_where_the_round_began() {
        needsDevice()
        compose.mainClock.autoAdvance = false
        show(over(8).copy(askedThisRound = setOf(64), grewThisRound = setOf(64), startProgress = NoteProgress.EMPTY, progress = NoteProgress(mapOf(64 to 4))))
        compose.mainClock.advanceTimeByFrame()
        fun spot(): Color {
            val block = compose.onNode(hasContentDescription("Your notes", substring = true))
            val image = block.captureToImage().toPixelMap()
            // One key, centered in the block; its lower quarter, left of the middle (the name stands in the middle).
            return image[image.width / 2 - image.width / 12, image.height - image.height / 4]
        }
        val before = spot()
        compose.mainClock.advanceTimeBy(3_000)
        val after = spot()
        val letter = noteColor(64)
        fun near(a: Color, b: Color) = abs(a.red - b.red) < 0.06f && abs(a.green - b.green) < 0.06f && abs(a.blue - b.blue) < 0.06f
        assertFalse("before the rise the lower part of the key is not yet $letter: $before", near(before, letter))
        assertTrue("after the rise the lower part of the key is the letter's color $letter: $after", near(after, letter))
    }

    /**
     * A tab of 629 dp, shorter than the design phone's 713 as most phones' are: the stage is about 379 dp inside,
     * short of the summary with the trophy at 90 sp. The trophy gives way to the room left (about 55 sp here), so
     * with the usual five notes asked nothing scrolls and Again stands whole.
     */
    @Test
    fun the_summary_fits_a_shorter_tab_with_five_notes_asked() {
        showInWindow(DpSize(411.dp, 629.dp), over(8).copy(askedThisRound = StaffNotes.DEFAULT_PRACTICE))
        assertTheSummaryFits("five")
    }

    /**
     * At the tab's minimum height, 411 x 602 dp (below it the tab itself scrolls; 623 while the pills stood over the
     * hero row, the 21 dp the back row gave back), the stage is about 352 dp
     * inside. The trophy gives way and the summary fits, with five notes asked and with ten; were it ever short,
     * it scrolls and does not squeeze Again, which a child must always reach: it stays 84 dp tall (a squeezed
     * one was 13 dp with five notes asked and 6 dp with ten, when the summary still had its tiles) and scrolling
     * brings it into view. At 629 dp with ten asked the tab still fits its column, so the one thing that may scroll is the
     * summary's own column.
     */
    @Test
    fun the_summary_keeps_again_whole_at_the_tab_minimum() {
        showInWindow(DpSize(411.dp, 602.dp), over(8).copy(askedThisRound = StaffNotes.DEFAULT_PRACTICE))
        fun assertAgainWhole(height: Int, asked: String) {
            val again = compose.onNodeWithText("Again")
            assertAgainIsWhole(again.getUnclippedBoundsInRoot().height, "at $height dp with $asked asked")
            val scrolling = compose.onAllNodes(hasScrollAction()).fetchSemanticsNodes().size
            if (height > 602) assertTrue("at $height dp with $asked asked, $scrolling things scroll", scrolling <= 1)
            if (scrolling > 0) {
                again.performScrollTo().assertIsDisplayed()
            } else {
                val places = compose.onNodeWithContentDescription("Round progress, 10 of 10 notes").getUnclippedBoundsInRoot()
                assertTrue("at $height dp with $asked asked, Again should end above the places", again.getUnclippedBoundsInRoot().bottom <= places.top)
            }
        }
        compose.change { state.value = over(8).copy(askedThisRound = StaffNotes.DEFAULT_PRACTICE) }
        assertAgainWhole(602, "five")
        listOf(602, 629).forEach { height ->
            compose.runOnIdle { window.value = DpSize(411.dp, height.dp) }
            compose.change { state.value = over(8).copy(askedThisRound = tenNotes) }
            assertAgainWhole(height, "ten")
        }
    }

    /**
     * The tab's minimum is what the summary needs, the tightest of the three screens: with the back row where the pills and
     * the line were, the card is 352 dp inside at 602 dp, as it was at 623 dp, and it is that tall on the question, the
     * picker and the summary alike (the question's was 54 dp shorter than the summary's while the line had a row of its own).
     */
    @Test
    fun the_card_at_the_tabs_minimum_is_as_tall_as_the_summarys_was() {
        showInWindow(DpSize(411.dp, 602.dp), over(8).copy(askedThisRound = StaffNotes.DEFAULT_PRACTICE))
        fun inside() = compose.onNodeWithTag("notes_stage").getBoundsInRoot().height - 2 * StagePadding
        fun assertInside(where: String) =
            assertTrue("$where: the card is ${inside()} inside at 602 dp, 352 as the summary's was at 623 with the pills", abs((inside() - 352.dp).value) <= 1.5f)
        assertInside("the summary")
        compose.onNodeWithContentDescription("Choose notes").performClick()
        assertInside("the picker")
        compose.onNodeWithText("OK").performClick()
        compose.change { state.value = asking() }
        assertInside("the question")
    }

    /**
     * While a note is asked the card is 75 dp taller than before the grid: the pills' 64 dp and the 5 under them, the line's
     * 40 and the gap between them (14), less the back row's 48 that stands in their place. The old height is worked out from
     * the old column (pills 69, line 40, hero row 76, the card, the stars; five parts, four gaps).
     */
    @Test
    fun the_card_is_75_dp_taller_while_asking_than_before() {
        showInWindow(DpSize(411.dp, 800.dp), asking(60))
        val staff = compose.onNodeWithContentDescription(staffDescription).getBoundsInRoot().height
        val stars = compose.onNodeWithContentDescription("Round progress, 0 of 10 notes").getBoundsInRoot().height
        val before = 800.dp - TabPaddingHeight - (69.dp + 40.dp + HeroRowHeight + stars) - 4 * TabGap - 2 * StagePadding
        assertTrue("the staff is $staff tall, $before before the grid: 75 dp more", abs((staff - before - 75.dp).value) <= 1.5f)
    }

    /**
     * Ten notes stand in two rows of five, and every key of both rows is as wide as the others: five of the
     * largest keys and their gaps are 342 dp and the stage is 339 dp inside on a 411 dp phone, so they shrink
     * a little, together and not the last one alone. The labels sit in the middle of their keys, so their
     * centers are as far apart as a key and a gap are wide, the same all along both rows, give or take the
     * pixel each label is rounded to.
     */
    @Test
    fun the_keys_of_both_rows_are_as_wide_as_each_other() {
        show(over(8).copy(askedThisRound = tenNotes))
        fun centers(names: List<String>) = names.map {
            compose.onNodeWithContentDescription(it, useUnmergedTree = true).getUnclippedBoundsInRoot().let { b -> (b.left + b.right) / 2 }
        }
        val first = centers(listOf("C4", "D4", "E4", "F4", "G4"))
        val second = centers(listOf("A4", "B4", "C5", "D5", "E5"))
        val steps = first.zipWithNext { a, b -> (b - a).value } + second.zipWithNext { a, b -> (b - a).value }
        assertTrue("the keys are not as wide as each other: the centers are $steps dp apart", steps.max() - steps.min() < 1f)
        assertTrue("the second row starts under the first: $first $second", abs((first.first() - second.first()).value) < 1f)
    }

    /** Ten first-try notes put a sparkle on each side of the trophy; nine do not. */
    @Test
    fun a_perfect_round_gets_sparkles() {
        show(over(10))
        val sparkles = tagged("trophy_sparkles")
        val trophy = tagged("trophy")
        assertTrue("sparkles $sparkles should reach out on both sides of the trophy $trophy", sparkles.left < trophy.left && trophy.right < sparkles.right)

        compose.change { state.value = over(9) }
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

    /** The tab's size, its text's scale and its language, which [showFramed] changes in one composition. */
    private data class Frame(val size: DpSize, val fontScale: Float, val locale: Locale)

    private lateinit var frame: MutableState<Frame>

    /** The tab with [initial] in [now]'s frame; a second call changes what the one content shows and its frame. */
    private fun showFramed(initial: NotesRound, now: Frame) {
        if (::frame.isInitialized) {
            compose.change {
                state.value = initial
                frame.value = now
            }
            return
        }
        state = mutableStateOf(initial)
        frame = mutableStateOf(now)
        compose.setContent {
            val (size, fontScale, locale) = frame.value
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(size) then DeviceConfigurationOverride.FontScale(fontScale)) {
                LocaleProvider(locale) { NotesContent(state = state.value, actions = NotesActions()) }
            }
        }
    }

    /**
     * The picker's keys' names shrink to stand whole inside their outline (2026-12-17, four more languages: the outline covered
     * Sol's ends at 1×, and it was cut at 2×), on the A55 and a 360 dp phone, at 1× and 2×. The round summary's keys are the
     * picker's, larger ([NoteKey] at a scale), and the summary says them as one block, so a test reads their names here. In every
     * language: `assertKeyNamesInside` finds a name by `KEY_NAME`, which reads fixed do's syllables, English's capitals and Croatian's and
     * German's small letters ("c1", "h1").
     */
    @Test
    fun the_pickers_names_stand_whole_inside_their_keys_in_every_language() {
        val frames = APP_LOCALES.map { it.toLanguageTag() }.flatMap { tag ->
            listOf(DpSize(412.dp, 651.dp), DpSize(360.dp, 618.dp)).flatMap { size -> listOf(1f, 2f).map { Frame(size, it, Locale.forLanguageTag(tag)) } }
        }
        showFramed(asking(60), frames.first())
        compose.onNodeWithContentDescription("Choose notes").performClick()
        for (now in frames) {
            showFramed(asking(60), now)
            compose.assertKeyNamesInside("the picker ${now.locale} ${now.size} ×${now.fontScale}", atLeast = 13)
        }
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
        assertEquals("near the bottom the key is D's color", d.toArgb(), bottom.toArgb())
        assertTrue("near the top the key is only tinted: green ${top.green} against D's ${d.green}", top.green - d.green > 0.1f)
        assertTrue("its tint is D's candy tint (since 2026-12-01), is $top", top.isNear(LightFluteColors.noteTints[1], 0.02f))
    }

    /**
     * D4 at 4 of 8 in the [dark] theme or the light one: the key is half filled and the fill's edge runs through
     * the middle of its name. Gives the luminance of every pixel of the name's box above the edge and below it,
     * 2 px clear of the edge, where the two colors of the name meet. The key has one name for a screen reader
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
     * One color for the whole name lost half of it at 3 to 5 of 8 (ink on the dark tint is about 1.7:1).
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
     * The dots are as wide apart as the row says; the first and second dot's centers are sampled.
     */
    @Test
    fun the_pick_dots_are_solid_only_for_known_letters() {
        needsDevice()
        show(asking(60).copy(progress = NoteProgress(mapOf(60 to 8))))
        val dots = compose.onNodeWithTag("pick_dots", useUnmergedTree = true).captureToImage().toPixelMap()
        val dot = dots.height // a dot is as tall as the row and as wide
        val pitch = (dots.width - dot) / 4f // five dots, four gaps
        // Its letter stands in a bead's middle since 2026-12-01: the bead's own color is the commonest inside its outline.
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
        show(asking(60).copy(practiceNotes = setOf(60, 62, 64, 65, 67, 69, 71)), Locale.forLanguageTag("hr"))
        assertEquals(listOf("C", "D", "E", "F", "G", "A", "H"), beadLetters())
    }

    /** The letters on Pick's beads, low to high (since 2026-12-01: a color-blind child reads the letter, not the color). */
    private fun beadLetters(): List<String> =
        compose.onAllNodes(hasAnyAncestor(hasTestTag("pick_dots")), useUnmergedTree = true).fetchSemanticsNodes()
            .mapNotNull { node -> node.config.getOrNull(SemanticsProperties.Text)?.joinToString("") }

    @Test
    fun croatian_names_and_copy() {
        show(asking(60), Locale.forLanguageTag("hr"))
        compose.onNodeWithText("c1").assertIsDisplayed()
        compose.onNodeWithContentDescription("Natrag na igre").assertIsDisplayed()
        compose.onNodeWithContentDescription("Odaberi note").assertExists()
        compose.onNodeWithContentDescription("Mjesto 1 u crtovlju").assertExists()
        compose.onNodeWithContentDescription("Odaberi note").performClick()
        compose.onNodeWithText("Koje note?").assertIsDisplayed()
        compose.onNodeWithText("Zvuk").assertIsOn()
        compose.onNodeWithText("U redu").assertIsDisplayed()
    }

    // ---- Hold (2026-11-28): the line, the hero row, the microphone card ----

    private lateinit var hold: MutableState<HoldUiState>

    /** What the phone says of the microphone, for Hold and the scales game: allowed, unless a test shows the card. */
    private val microphone = mutableStateOf(MicAccess(granted = true))
    private val holdOnScreen = mutableListOf<Boolean>()
    private var microphoneRequests = 0
    private var settingsOpened = 0
    private var notNow = 0

    /** Set by a test that wants Not now to do what the view model does: the grid replaces Hold's card. */
    private var notNowGoesToGrid = false

    /** A balloon of [midi] asking two beats, waiting. */
    private fun balloon(midi: Int = 67) = HoldState(midi = midi, beats = 2, fullMs = 2000.0)

    /** Hold as the screen gets it. */
    private fun holding(round: HoldState = balloon(), failed: Boolean = false) = HoldUiState(round, micFailed = failed)

    /** The tab on Hold with [initial], in a window of [size] at [fontScale] in [locale], the microphone allowed unless [mic] says otherwise. */
    private fun showHold(
        initial: HoldUiState = holding(),
        locale: Locale = Locale.ENGLISH,
        size: DpSize = DpSize(411.dp, 800.dp),
        fontScale: Float = 1f,
        dark: Boolean = false,
        mic: MicAccess = MicAccess(granted = true),
    ) {
        state = mutableStateOf(asking().copy(game = NotesGame.HOLD))
        hold = mutableStateOf(initial)
        microphone.value = mic
        window = mutableStateOf(size)
        language = locale
        compose.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(window.value) then DeviceConfigurationOverride.FontScale(fontScale),
            ) {
                LocaleProvider(language) {
                    back.Watch()
                    val content = @Composable {
                        NotesContent(
                            state = state.value,
                            actions = NotesActions(
                                onOpenGame = { games += it },
                                onCloseGame = { closed += it },
                                onRequestMicrophone = { microphoneRequests++ },
                                onOpenSettings = { settingsOpened++ },
                                onMicrophoneNotNow = {
                                    notNow++
                                    if (notNowGoesToGrid) state.value = grid()
                                },
                                onHoldOnScreen = { holdOnScreen += it },
                            ),
                            hold = hold.value,
                            microphone = microphone.value,
                        )
                    }
                    if (dark) FluteAssistantTheme(darkTheme = true, content = content) else content()
                }
            }
        }
    }

    private fun english(res: Int): String = InstrumentationRegistry.getInstrumentation().targetContext.getString(res)

    /**
     * The languages whose natural notes' names fit their balloons and pills before fixed do came, and keep their sizes (the plan's
     * "Untouched"); their sharps' names that ran over a balloon's outline ("G♯" and "C♯" in a flown one, "G♯⁵" on its side, "gis²") shrink
     * inside it, as every other language's (2026-12-17).
     */
    private val kept = setOf("en", "hr")

    /** A white key's note: its name is a letter, with no sign. */
    private fun natural(midi: Int) = midi % 12 in setOf(0, 2, 4, 5, 7, 9, 11)

    private fun balloonName(): BalloonName = compose.onNode(SemanticsMatcher.keyIsDefined(BalloonNameKey)).fetchSemanticsNode().config[BalloonNameKey]

    /**
     * Hold's balloon before a breath, its smallest, holds its name inside its outline in [tag] on a 411 and a 360 dp phone (2026-12-17,
     * four more languages: "Sol⁴" ran over it, and English "G♯⁵" and Croatian "gis²" touched it), and an English or Croatian letter's
     * name keeps the size the balloon's growth gives it.
     */
    private fun assertBalloonNamesInside(tag: String, fontScale: Float = 1f) {
        showHold(holding(balloon(67)), locale = Locale.forLanguageTag(tag), fontScale = fontScale)
        for (size in listOf(DpSize(411.dp, 800.dp), DpSize(360.dp, 640.dp))) for (midi in listOf(67, 79, 72, 80)) {
            compose.change {
                window.value = size
                hold.value = holding(balloon(midi))
            }
            val case = "$size $tag ${fontScale}x $midi"
            assertBalloonNameInside(case, balloonName())
            if (tag in kept && natural(midi)) assertEquals("$case: an English or Croatian letter's name keeps its size", balloonName().full, balloonName().font, 0.001f)
        }
    }

    @Test
    fun a_balloons_name_stands_inside_it_in_spanish() = assertBalloonNamesInside("es")

    @Test
    fun a_balloons_name_stands_inside_it_in_spanish_at_twice_the_text() = assertBalloonNamesInside("es", fontScale = 2f)

    @Test
    fun a_balloons_name_stands_inside_it_in_french() = assertBalloonNamesInside("fr")

    @Test
    fun a_balloons_name_keeps_its_size_in_english() = assertBalloonNamesInside("en")

    @Test
    fun a_balloons_name_keeps_its_size_in_croatian() = assertBalloonNamesInside("hr")

    /** A flown balloon's letter stands inside its small body in [tag] ("Sol", and "G♯" and "Cis", which ran over it), and a letter keeps 12 units in English and Croatian. */
    private fun assertFlownLettersInside(tag: String, fontScale: Float = 1f) {
        val flights = listOf(67, 80, 72, 61, 65).mapIndexed { i, midi -> Flight(midi, beats = 1 + i, firstTry = i % 2 == 0) }
        showHold(holding(balloon().copy(flights = flights)), locale = Locale.forLanguageTag(tag), fontScale = fontScale)
        val letters = compose.onNode(SemanticsMatcher.keyIsDefined(MiniLettersKey)).fetchSemanticsNode().config[MiniLettersKey]
        assertEquals(flights.size, letters.size)
        letters.forEachIndexed { i, letter ->
            // The body is 8.6 by 10 units each way, its outline 2.2: the chord at the capitals' height inside the outline.
            val tall = 10f - 1.1f
            val up = letter.size * 0.7f / 2
            val room = 2 * (8.6f - 1.1f) * sqrt(1 - (up / tall) * (up / tall))
            assertTrue("$tag ${flights[i].midi}: the letter ${letter.width} units in $room", letter.width <= room + 0.05f)
            if (tag in kept && natural(flights[i].midi)) assertEquals("$tag ${flights[i].midi}: an English or Croatian letter keeps 12 units", 12f, letter.size, 0.001f)
        }
    }

    @Test
    fun a_flown_balloons_letter_stands_inside_it_in_spanish() = assertFlownLettersInside("es")

    @Test
    fun a_flown_balloons_letter_stands_inside_it_in_spanish_at_twice_the_text() = assertFlownLettersInside("es", fontScale = 2f)

    @Test
    fun a_flown_balloons_letter_keeps_its_size_in_english() = assertFlownLettersInside("en")

    @Test
    fun a_flown_balloons_letter_keeps_its_size_in_croatian() = assertFlownLettersInside("hr")

    /** A scales staff's name pill holds its name inside its outline in [tag] ("Sol♯⁴"), and an English name keeps its 15 dp. */
    private fun assertPillNamesInside(tag: String, fontScale: Float = 1f) {
        showScaleStaff(
            scaleRound(scaleA4, Mode.MAJOR, Span.OCTAVE, played = 8), KeySignature(3), locale = Locale.forLanguageTag(tag), fontScale = fontScale,
        )
        val names = compose.onNode(SemanticsMatcher.keyIsDefined(ScalePillNamesKey)).fetchSemanticsNode().config[ScalePillNamesKey]
        assertTrue("$tag: names drawn", names.isNotEmpty())
        names.forEach { name ->
            // The pill is 38 dp, its dashed outline 2.5 either side: 31 dp inside it with a dp of air either side.
            assertTrue("$tag: a name ${name.width} dp in 31", name.width <= 31f + 0.5f)
            assertTrue("$tag: a name at ${name.font} dp, 11 or more", name.font >= 11f - 0.001f)
            if (tag in kept) assertEquals("$tag: an English or Croatian name keeps 15 dp", 15f, name.font, 0.001f)
        }
    }

    @Test
    fun a_scale_pills_name_stands_inside_it_in_spanish() = assertPillNamesInside("es")

    @Test
    fun a_scale_pills_name_stands_inside_it_in_spanish_at_twice_the_text() = assertPillNamesInside("es", fontScale = 2f)

    @Test
    fun a_scale_pills_name_keeps_its_size_in_english() = assertPillNamesInside("en")

    @Test
    fun a_scale_pills_name_keeps_its_size_in_croatian() = assertPillNamesInside("hr")

    @Test
    fun hold_shows_its_line_the_fingering_and_pick() {
        showHold()
        compose.onNodeWithText("🎈 Play and hold").assertIsDisplayed()
        compose.onNodeWithContentDescription("Fingering for G4").assertIsDisplayed()
        compose.onNodeWithContentDescription("Choose notes").assertIsDisplayed()
        // Its line is in the back key's row, beside the key, and no pill names the game.
        val key = compose.onNodeWithContentDescription(backToGames).getBoundsInRoot()
        val line = compose.onNodeWithText("🎈 Play and hold").getBoundsInRoot()
        assertTrue("the line $line is right of the back key $key", line.left >= key.right)
        assertTrue("and level with it", line.top >= key.top && line.bottom <= key.bottom)
        compose.onAllNodesWithText("🎈 Hold").assertCountEquals(0)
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

    /**
     * Every line Hold can say stays whole at twice the text on a 360 dp phone, in every language of the app: one line, not cut short, not
     * wider than its room (the review of 2026-11-28 held the longest English line, "Maybe out of air? Big breath first", and Croatian's
     * "Možda nema zraka? Udahni" and "Odsviraj jedan dug, čist ton"; which line is the longest differs by language).
     */
    @Test
    fun every_hold_line_stays_whole_at_twice_the_text_on_360_dp_in_every_language() {
        showHold(holding(), Locale.ENGLISH, DpSize(360.dp, 800.dp), fontScale = 2f)
        inEveryLanguage(this::speak) { _, resources ->
            HoldLine.entries.forEach { line ->
                compose.change { hold.value = holding(balloon().copy(line = line)) }
                val words = resources.getString(holdLineRes(line))
                val layout = layoutOf(words)
                assertEquals("$words: one line", 1, layout.lineCount)
                assertFalse("$words: cut short", layout.isLineEllipsized(0))
                assertTrue("$words: wider than its ${layout.size.width} px", layout.multiParagraph.maxIntrinsicWidth <= layout.size.width + 1)
            }
        }
    }

    @Test
    fun a_failed_microphone_says_so_on_the_line() {
        showHold(holding(failed = true))
        compose.onNodeWithText("I can't listen right now.").assertIsDisplayed()
        compose.onNodeWithText("🎈 Play and hold").assertDoesNotExist()
    }

    @Test
    fun without_the_microphone_the_card_takes_the_tab() {
        showHold(mic = MicAccess())
        compose.onNodeWithText("Can I listen?").assertIsDisplayed()
        compose.onNodeWithText("🎈 Hold").assertDoesNotExist()
        compose.onNodeWithText("🎈 Play and hold").assertDoesNotExist()
        compose.onNodeWithText("Yes").performClick()
        assertEquals(1, microphoneRequests)
        compose.onNodeWithText("Not now").performClick()
        assertEquals(1, notNow)
        back.press(compose)
        assertEquals("the phone's Back is Not now", 2, notNow)
        assertTrue("the game's own Back did not take it", closed.isEmpty())
        compose.onNodeWithContentDescription(backToGames).assertDoesNotExist()
    }

    /** The card is Hold's alone: the grid never shows it, nor opens the microphone behind it, whatever game the round still names. */
    @Test
    fun the_grid_never_shows_holds_card_or_opens_its_microphone() {
        showHold(mic = MicAccess())
        compose.change { state.value = grid().copy(game = NotesGame.HOLD) }
        compose.onNodeWithText("Can I listen?").assertDoesNotExist()
        compose.onNodeWithText("🎈 Hold").assertIsDisplayed()
        assertFalse("no microphone for the grid", holdOnScreen.lastOrNull() == true)
        assertFalse("Back on the grid is the phone's", back.taken(compose))
    }

    /** Closing Hold to the grid ends the balloon's time on screen, so its microphone closes. */
    @Test
    fun closing_hold_to_the_grid_closes_its_microphone() {
        showHold()
        compose.waitForIdle()
        assertEquals(true, holdOnScreen.last())
        compose.change { state.value = grid() }
        assertEquals("the grid replaced the balloon", false, holdOnScreen.last())
        compose.onNodeWithText("🎈 Hold").assertIsDisplayed()
    }

    @Test
    fun the_card_shows_settings_only_when_blocked() {
        showHold(mic = MicAccess())
        compose.onNodeWithText("Settings").assertDoesNotExist()
        compose.runOnIdle { microphone.value = MicAccess(blocked = true) }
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
        assertTrue("lit in G's color while it waits", lit())
        compose.change { hold.value = holding(balloon().copy(phase = HoldPhase.GROWING, line = HoldLine.STEADY)) }
        assertFalse("quiet while G sounds", lit())
        compose.change { hold.value = holding(balloon().copy(phase = HoldPhase.WAITING, heard = 69, line = HoldLine.CHECK_FINGERS)) }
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
        compose.change { hold.value = holding(balloon().copy(roundOver = true)) }
        assertEquals("on the summary", false, holdOnScreen.last())
    }

    /**
     * Under the microphone card no balloon is on screen (since 2026-12-03, as the scales staff): the phone's yes and the
     * balloon then come one after the other, and the microphone opens once, where a balloon counted as on screen under the
     * card had it opened, closed and opened again when both came in one pass.
     */
    @Test
    fun hold_the_balloon_is_not_on_screen_under_the_microphone_card() {
        showHold(mic = MicAccess())
        compose.waitForIdle()
        assertEquals(false, holdOnScreen.last())
        compose.change { microphone.value = MicAccess(granted = true) }
        assertEquals("the phone said yes: the balloon is on screen", true, holdOnScreen.last())
    }

    @Test
    fun find_is_never_holds_screen() {
        showHold()
        compose.change { state.value = asking() }
        assertEquals(false, holdOnScreen.last())
        compose.onNodeWithContentDescription(staffDescription).assertIsDisplayed()
    }

    // ---- Hold (2026-11-28): the balloon and the round's row ----

    private fun drawn(): BalloonDrawn = compose.onNode(SemanticsMatcher.keyIsDefined(BalloonDrawnKey)).fetchSemanticsNode().config[BalloonDrawnKey]

    @Test
    fun the_balloon_stands_inside_its_card_at_the_tabs_least_height() {
        showHold(holding(balloon().copy(beats = 4, fullMs = 4000.0)), size = DpSize(411.dp, 602.dp))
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
     * A flown balloon carries its letter (since 2026-12-01: to a red-green color-blind child C, D, E and F are like
     * mustard balloons). Five 28 dp places, 6 apart, centered in the row; the first balloon's body is centered 14 dp in and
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
        assertTrue("the first try in C's color: ${at(0)}", at(0).isNear(noteColor(60), 0.08f))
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
        compose.change { hold.value = holding(balloon().copy(phase = HoldPhase.GROWING, heldMs = 1500.0, line = HoldLine.STEADY)) }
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
        compose.change { hold.value = holding(balloon().copy(phase = HoldPhase.FLOWN, heldMs = 2000.0, line = HoldLine.DONE)) }
        repeat(2) { compose.mainClock.advanceTimeByFrame() }
        assertEquals("popped at once", 1f, drawn().pop, 0f)
        assertFalse("the balloon is gone", drawn().whole)
        assertFalse("no confetti", drawn().confetti)
        compose.change { hold.value = holding(balloon().copy(phase = HoldPhase.DROPPED, heldMs = 1500.0, line = HoldLine.TOO_SHORT, retry = true)) }
        repeat(2) { compose.mainClock.advanceTimeByFrame() }
        assertEquals("small at once", 0f, drawn().beats, 0f)
        assertEquals("no wobble", 0f, drawn().turn, 0f)
    }

    /** The child's idea at her first test (2026-11-28): a full balloon pops, into confetti in its color. */
    @Test
    fun a_full_balloon_swells_and_pops_into_confetti() {
        showHold(holding(balloon().copy(phase = HoldPhase.GROWING, heldMs = 1900.0, line = HoldLine.STEADY)))
        compose.mainClock.autoAdvance = false
        compose.change { hold.value = holding(balloon().copy(phase = HoldPhase.FLOWN, heldMs = 2000.0, line = HoldLine.DONE)) }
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
        compose.change { hold.value = holding(balloon().copy(phase = HoldPhase.DROPPED, heldMs = 1500.0, line = HoldLine.TOO_SHORT, retry = true)) }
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
        compose.onNodeWithContentDescription(backToGames).assertIsDisplayed()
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

    /** At night the outline to fill is drawn in the night's words color: ink on the night card would all but vanish (Gate 1's render). */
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

    // ---- Scales (2026-12-03): the running staff and the dots under it (`ScaleStaff`, `ScaleDots`) ----

    private lateinit var scale: MutableState<ScaleState>

    private val scaleG4 = Pitch(Letter.G, 0, 4)
    private val scaleD4 = Pitch(Letter.D, 0, 4)
    private val scaleA4 = Pitch(Letter.A, 0, 4)

    /** A scales round of [tonic]'s scale with the first [played] notes played at the first try. */
    private fun scaleRound(
        tonic: Pitch,
        mode: Mode,
        span: Span,
        played: Int,
        misses: Int = 0,
        missCount: Int = misses,
        shape: Shape = Shape.SCALE,
    ): ScaleState {
        val notes = ScaleNotes.of(Scale(tonic, mode, span, shape))
        return ScaleState(
            notes = notes,
            played = notes.take(played).map { PlayedNote(it, it.midi, ScaleMark.FIRST) },
            misses = misses,
            missCount = missCount,
        )
    }

    /**
     * The staff alone in a card [width] x [height] dp. The staff is as wide as the card, 371 dp on a 411 dp phone and 320 on a 360 dp one
     * (the outline does not inset it); 365 and 314 are the widths the promise of notes in sight is counted at, a few dp spare, and these
     * are the sizes a test of it stands in. [reduce]: the phone's "remove animations", when a test pins it.
     */
    private fun showScaleStaff(
        round: ScaleState,
        key: KeySignature,
        width: Dp = 365.dp,
        height: Dp = 360.dp,
        dark: Boolean = false,
        reduce: Boolean? = null,
        locale: Locale = Locale.ENGLISH,
        fontScale: Float = 1f,
    ) {
        scale = mutableStateOf(round)
        language = locale
        compose.setContent {
            LocaleProvider(language) {
                CompositionLocalProvider(LocalReduceMotion provides reduce) {
                    val card = @Composable {
                        DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(fontScale)) {
                            Box(Modifier.size(width, height).background(FluteTheme.colors.card).testTag("scale_card")) {
                                ScaleStaff(scale.value, key, Modifier.fillMaxSize())
                            }
                        }
                    }
                    if (dark) FluteAssistantTheme(darkTheme = true, content = card) else card()
                }
            }
        }
    }

    private fun scaleDrawn(): ScaleStaffDrawn =
        compose.onNode(SemanticsMatcher.keyIsDefined(ScaleStaffDrawnKey)).fetchSemanticsNode().config[ScaleStaffDrawnKey]

    private fun scaleMotion(): ScaleStaffMotion =
        compose.onNode(SemanticsMatcher.keyIsDefined(ScaleStaffMotionKey)).fetchSemanticsNode().config[ScaleStaffMotionKey]

    @Test
    fun scales_the_tonic_is_given_on_the_staff_before_the_first_note() {
        showScaleStaff(scaleRound(scaleG4, Mode.MAJOR, Span.OCTAVE, played = 0), KeySignature(1))
        val drawn = scaleDrawn()
        assertEquals(listOf(DrawnHead(scaleG4, null, shown = true)), drawn.heads)
        assertFalse("no question where the note is given", drawn.slotAsks)
    }

    @Test
    fun scales_a_played_note_stands_with_its_name_and_the_slot_asks_for_the_next() {
        showScaleStaff(scaleRound(scaleG4, Mode.MAJOR, Span.OCTAVE, played = 2), KeySignature(1))
        compose.onNodeWithContentDescription("Your scale").assertExists()
        val drawn = scaleDrawn()
        assertEquals(listOf(scaleG4, scaleA4), drawn.heads.map { it.pitch })
        assertEquals(listOf(false, false), drawn.heads.map { it.shown })
        assertTrue("the slot asks for the next note", drawn.slotAsks)
    }

    /**
     * A name pill's corners are every name pill's, nearly square (`NamePill`, since 2026-12-12; round ends before): a little in from
     * the corner of G4's pill, along the diagonal, is G's color, where a round end left the card showing. On a device, as the staff's
     * other pictures: on the JVM the staff came out blank when the class ran together (alone it drew, and failed with round ends).
     */
    @Test
    fun scales_a_name_pill_has_the_square_corners_of_every_name_pill() {
        needsDevice()
        showScaleStaff(scaleRound(scaleG4, Mode.MAJOR, Span.OCTAVE, played = 2), KeySignature(1))
        val image = compose.onNodeWithTag("scale_card").captureToImage().toPixelMap()
        val g = noteColor(scaleG4)
        val ys = ArrayList<Int>()
        val xs = ArrayList<Int>()
        for (y in 0 until image.height) for (x in 0 until image.width) if (image[x, y].isNear(g, 0.01f)) {
            ys += y
            xs += x
        }
        // The pill is the lowest of G's color (its head stands higher, on the staff): the stretch a pill's height over its foot.
        val pillHeight = ScaleStaffGeometry.PILL_HEIGHT * compose.density.density
        val foot = ys.max()
        val inPill = ys.indices.filter { ys[it] > foot - pillHeight }
        val left = inPill.minOf { xs[it] }
        val top = inPill.minOf { ys[it] }
        val inset = pillHeight * 2.5f / ScaleStaffGeometry.PILL_HEIGHT
        val corner = image[(left + inset).roundToInt(), (top + inset).roundToInt()]
        assertTrue("in from the corner is G's color, not the card: $corner", corner.isNear(g, 0.05f))
    }

    /** D major over two octaves, nine played, on the user's phone: four heads beside the slot (at 16 dp), then one more and the row goes a note. */
    @Test
    fun scales_older_notes_slide_off_to_the_left_a_note_at_a_time() {
        val notes = scaleRound(scaleD4, Mode.MAJOR, Span.TWO_OCTAVES, played = 9).notes
        val columns = ScaleStaffGeometry.columns(365f, KeySignature(2))
        showScaleStaff(scaleRound(scaleD4, Mode.MAJOR, Span.TWO_OCTAVES, played = 9), KeySignature(2), width = 365.dp)
        assertEquals(4, columns)
        assertEquals(notes.subList(9 - columns, 9), scaleDrawn().heads.map { it.pitch })
        compose.change { scale.value = scaleRound(scaleD4, Mode.MAJOR, Span.TWO_OCTAVES, played = 10) }
        assertEquals(notes.subList(10 - columns, 10), scaleDrawn().heads.map { it.pitch })
        compose.change { scale.value = scaleRound(scaleD4, Mode.MAJOR, Span.TWO_OCTAVES, played = 3) }
        assertEquals("a new round starts at the left", notes.subList(0, 3), scaleDrawn().heads.map { it.pitch })
    }

    /** At 16 dp (2026-12-08) a 360 dp phone's card, 314 dp inside with a few dp to spare, keeps two notes beside the slot under four signs. */
    @Test
    fun scales_two_notes_stand_beside_the_slot_on_a_360_dp_phone_under_four_flats() {
        showScaleStaff(scaleRound(Pitch(Letter.A, -1, 4), Mode.MAJOR, Span.TWO_OCTAVES, played = 9), KeySignature(-4), width = 314.dp)
        assertEquals("two of nine", 2, scaleDrawn().heads.size)
        assertEquals(4, scaleDrawn().keySigns.size)
    }

    @Test
    fun scales_two_notes_stand_beside_the_slot_on_a_360_dp_phone_under_four_sharps() {
        val scale = Scale(Pitch(Letter.E, 0, 4), Mode.MAJOR, Span.TWO_OCTAVES, Shape.SCALE)
        showScaleStaff(scaleRound(scale.tonic, scale.mode, scale.span, played = 9), ScaleNotes.keyFor(scale), width = 314.dp)
        assertEquals("two of nine", 2, scaleDrawn().heads.size)
        assertEquals(4, scaleDrawn().keySigns.size)
    }

    @Test
    fun scales_the_key_signature_stands_after_the_clef() {
        showScaleStaff(scaleRound(scaleD4, Mode.MAJOR, Span.TWO_OCTAVES, played = 2), KeySignature(2))
        assertEquals(listOf(KeySignaturePlaces.Placed(10, Accidental.SHARP), KeySignaturePlaces.Placed(7, Accidental.SHARP)), scaleDrawn().keySigns)
    }

    /** A melodic minor from A, key none: F sharp is the sixth note; shown after a second miss it carries its sign in the slot. */
    @Test
    fun scales_a_shown_note_stands_in_the_slot_with_its_sign() {
        val round = scaleRound(scaleA4, Mode.MELODIC_MINOR, Span.OCTAVE, played = 5, misses = 2)
        showScaleStaff(round, KeySignature.NONE)
        val drawn = scaleDrawn()
        assertEquals(DrawnHead(Pitch(Letter.F, 1, 5), Accidental.SHARP, shown = true), drawn.heads.last())
        assertEquals(5, drawn.heads.count { !it.shown })
        assertFalse(drawn.slotAsks)
    }

    /** G major, the round's own key: F sharp5 is the key's, so shown in the slot it carries no sign of its own. */
    @Test
    fun scales_a_shown_note_the_key_signs_stands_in_the_slot_without_a_sign() {
        val scale = Scale(scaleG4, Mode.MAJOR, Span.OCTAVE, Shape.SCALE)
        showScaleStaff(scaleRound(scaleG4, Mode.MAJOR, Span.OCTAVE, played = 6, misses = 2), ScaleNotes.keyFor(scale))
        val drawn = scaleDrawn()
        assertEquals(listOf(KeySignaturePlaces.Placed(10, Accidental.SHARP)), drawn.keySigns)
        assertEquals(DrawnHead(Pitch(Letter.F, 1, 5), null, shown = true), drawn.heads.last())
        assertFalse(drawn.slotAsks)
    }

    /** The sign is the round's own, not the window's: G natural coming down keeps its natural after the G sharp has slid off. */
    @Test
    fun scales_a_note_after_its_sharp_gets_a_natural_though_the_sharp_is_off_the_staff() {
        // A melodic minor over an octave, key none, five columns at 365 dp: with 13 played the heads are G5 (index 8) to C5 (12).
        val columns = ScaleStaffGeometry.columns(365f, KeySignature.NONE)
        assertEquals(5, columns)
        showScaleStaff(scaleRound(scaleA4, Mode.MELODIC_MINOR, Span.OCTAVE, played = 8 + columns), KeySignature.NONE)
        val heads = scaleDrawn().heads
        assertEquals("G sharp (index 6) is off the staff", Pitch(Letter.G, 0, 5), heads.first().pitch)
        assertEquals(Accidental.NATURAL, heads.first().sign)
    }

    @Test
    fun scales_the_card_is_named_for_a_screen_reader() {
        showScaleStaff(scaleRound(scaleG4, Mode.MAJOR, Span.OCTAVE, played = 1), KeySignature(1), locale = Locale.forLanguageTag("hr"))
        compose.onNodeWithContentDescription("Tvoja ljestvica").assertExists()
    }

    // The motion: a miss shakes the slot, a note slides the row a column, and "remove animations" leaves both out.

    @Test
    fun scales_a_miss_shakes_the_slot_for_a_third_of_a_second() {
        showScaleStaff(scaleRound(scaleG4, Mode.MAJOR, Span.OCTAVE, played = 2), KeySignature(1))
        compose.mainClock.autoAdvance = false
        assertEquals("still before a miss", 0f, scaleMotion().shake, 0f)
        compose.change { scale.value = scaleRound(scaleG4, Mode.MAJOR, Span.OCTAVE, played = 2, misses = 1) }
        var most = 0f
        repeat(10) {
            compose.mainClock.advanceTimeBy(30)
            most = maxOf(most, abs(scaleMotion().shake))
        }
        assertTrue("it shook, by $most dp", most > 3f && most <= 6f)
        compose.mainClock.advanceTimeBy(500)
        assertEquals("and it is still again", 0f, scaleMotion().shake, 0f)
        compose.change { scale.value = scaleRound(scaleG4, Mode.MAJOR, Span.OCTAVE, played = 2, misses = 2, missCount = 2) }
        compose.mainClock.advanceTimeBy(90)
        assertTrue("a second miss shakes again", abs(scaleMotion().shake) > 0f)
    }

    /**
     * A tap on the scale's name inside a miss's shake begins the round again with no miss: the shake is cut where it stood,
     * and the slot stood there, up to 6 dp off its place, until the next miss (the review of 2026-12-22).
     */
    @Test
    fun scales_a_round_begun_again_inside_a_shake_leaves_the_slot_in_its_place() {
        showScaleStaff(scaleRound(scaleG4, Mode.MAJOR, Span.OCTAVE, played = 2), KeySignature(1))
        compose.mainClock.autoAdvance = false
        compose.change { scale.value = scaleRound(scaleG4, Mode.MAJOR, Span.OCTAVE, played = 2, misses = 1) }
        var steps = 0
        while (abs(scaleMotion().shake) < 3f && steps++ < 8) compose.mainClock.advanceTimeBy(16)
        assertTrue("it is shaking, by ${scaleMotion().shake} dp", abs(scaleMotion().shake) >= 3f)
        compose.change { scale.value = scaleRound(scaleG4, Mode.MAJOR, Span.OCTAVE, played = 0) }
        compose.mainClock.advanceTimeBy(500)
        assertEquals("the slot stayed where the shake was cut", 0f, scaleMotion().shake, 0f)
    }

    @Test
    fun scales_a_round_that_comes_up_with_misses_does_not_shake() {
        showScaleStaff(scaleRound(scaleG4, Mode.MAJOR, Span.OCTAVE, played = 2, misses = 1, missCount = 3), KeySignature(1))
        compose.mainClock.autoAdvance = false
        repeat(5) { compose.mainClock.advanceTimeBy(30) }
        assertEquals(0f, scaleMotion().shake, 0f)
    }

    @Test
    fun scales_a_new_note_slides_the_row_a_column_in_a_quarter_of_a_second() {
        showScaleStaff(scaleRound(scaleD4, Mode.MAJOR, Span.TWO_OCTAVES, played = 9), KeySignature(2))
        compose.mainClock.autoAdvance = false
        assertEquals("still before a note", 0f, scaleMotion().slide, 0f)
        compose.change { scale.value = scaleRound(scaleD4, Mode.MAJOR, Span.TWO_OCTAVES, played = 10) }
        compose.mainClock.advanceTimeBy(100)
        val partway = scaleMotion().slide
        assertTrue("on its way: $partway", partway > 0f && partway < 1f)
        compose.mainClock.advanceTimeBy(400)
        assertEquals(0f, scaleMotion().slide, 0f)
    }

    /**
     * A second note inside the first one's quarter second goes on from where the row stands: the row does not jump back to
     * a slide just begun (it did, when each note began a slide of its own), and it still arrives.
     */
    @Test
    fun scales_a_second_note_inside_a_slide_goes_on_from_where_the_row_is() {
        showScaleStaff(scaleRound(scaleD4, Mode.MAJOR, Span.TWO_OCTAVES, played = 9), KeySignature(2))
        compose.mainClock.autoAdvance = false
        assertEquals(9f, scaleMotion().count, 0f)
        compose.change { scale.value = scaleRound(scaleD4, Mode.MAJOR, Span.TWO_OCTAVES, played = 10) }
        compose.mainClock.advanceTimeBy(100)
        val partway = scaleMotion().count
        assertTrue("on its way from 9 to 10: $partway", partway > 9.05f && partway < 9.95f)
        compose.change { scale.value = scaleRound(scaleD4, Mode.MAJOR, Span.TWO_OCTAVES, played = 11) }
        compose.mainClock.advanceTimeByFrame() // the clock is held: the second note reaches the composition on a frame
        val after = scaleMotion()
        assertEquals("the row has not jumped by the second note: $partway, then ${after.count}", partway, after.count, 0.25f)
        assertTrue("it has not gone back", after.count >= partway)
        assertEquals("and has more than a column to go: ${after.slide}", 11f - after.count, after.slide, 0.001f)
        assertTrue("more than a column, the first slide's rest and the second note: ${after.slide}", after.slide > 1f)
        compose.mainClock.advanceTimeBy(60)
        assertTrue("it goes on forward, ${scaleMotion().count} after $partway", scaleMotion().count > after.count)
        compose.mainClock.advanceTimeBy(600)
        assertEquals(11f, scaleMotion().count, 0f)
        assertEquals(0f, scaleMotion().slide, 0f)
    }

    /**
     * While the row fills, the slot stands on the newest column at once, and a second note inside the first one's quarter
     * second leaves it there, not behind the new head over the older columns; once the row is full it stands at the last column.
     */
    @Test
    fun scales_while_the_row_fills_the_slot_stands_on_the_newest_column_at_once() {
        val key = KeySignature(2) // four columns at 365 dp, at 16 dp
        val columns = ScaleStaffGeometry.columns(365f, key)
        assertEquals(4, columns)
        val first = ScaleStaffGeometry.firstColumnX(365f, key)
        val step = ScaleStaffGeometry.COLUMN_STEP
        showScaleStaff(scaleRound(scaleD4, Mode.MAJOR, Span.TWO_OCTAVES, played = 1), key)
        compose.mainClock.autoAdvance = false
        assertEquals(first + 1 * step, scaleMotion().slotX, 0.1f)
        compose.change { scale.value = scaleRound(scaleD4, Mode.MAJOR, Span.TWO_OCTAVES, played = 2) }
        compose.mainClock.advanceTimeByFrame()
        assertEquals("the slot on the second column at once", first + 2 * step, scaleMotion().slotX, 0.1f)
        compose.mainClock.advanceTimeBy(100)
        compose.change { scale.value = scaleRound(scaleD4, Mode.MAJOR, Span.TWO_OCTAVES, played = 3) }
        compose.mainClock.advanceTimeByFrame()
        assertEquals("and on the third, 100 ms later", first + 3 * step, scaleMotion().slotX, 0.1f)
        assertTrue("with the row's count still on its way, ${scaleMotion().count}", scaleMotion().count < 3f)
        compose.mainClock.advanceTimeBy(600)
        assertEquals(first + 3 * step, scaleMotion().slotX, 0.1f)
        // Full: the slot stands at the last column from the fourth note on, while the heads go left.
        compose.change { scale.value = scaleRound(scaleD4, Mode.MAJOR, Span.TWO_OCTAVES, played = columns) }
        compose.mainClock.advanceTimeByFrame()
        assertEquals(first + columns * step, scaleMotion().slotX, 0.1f)
        compose.change { scale.value = scaleRound(scaleD4, Mode.MAJOR, Span.TWO_OCTAVES, played = columns + 1) }
        compose.mainClock.advanceTimeByFrame()
        assertEquals("a full row's slot stands while the heads go left", first + columns * step, scaleMotion().slotX, 0.1f)
    }

    @Test
    fun scales_two_notes_at_once_jump_the_row() {
        showScaleStaff(scaleRound(scaleD4, Mode.MAJOR, Span.TWO_OCTAVES, played = 9), KeySignature(2))
        compose.mainClock.autoAdvance = false
        compose.change { scale.value = scaleRound(scaleD4, Mode.MAJOR, Span.TWO_OCTAVES, played = 11) }
        compose.mainClock.advanceTimeBy(16)
        assertEquals("no slide for two at once", 11f, scaleMotion().count, 0f)
        assertEquals(0f, scaleMotion().slide, 0f)
    }

    @Test
    fun scales_remove_animations_leaves_out_the_shake_and_the_slide() {
        showScaleStaff(scaleRound(scaleD4, Mode.MAJOR, Span.TWO_OCTAVES, played = 9), KeySignature(2), reduce = true)
        compose.mainClock.autoAdvance = false
        compose.change { scale.value = scaleRound(scaleD4, Mode.MAJOR, Span.TWO_OCTAVES, played = 10, misses = 0, missCount = 1) }
        repeat(3) { compose.mainClock.advanceTimeBy(30) }
        assertEquals("no slide", 0f, scaleMotion().slide, 0f)
        assertEquals("no shake", 0f, scaleMotion().shake, 0f)
        assertEquals("the heads are the new ones at once", ScaleStaffGeometry.columns(365f, KeySignature(2)), scaleDrawn().heads.size)
    }

    // The dots under the card.

    private fun showScaleDots(round: ScaleState) {
        scale = mutableStateOf(round)
        compose.setContent { LocaleProvider(Locale.ENGLISH) { Box(Modifier.testTag("scale_dots_host")) { ScaleDots(scale.value, room = 320.dp) } } }
    }

    private fun scaleDots(): List<ScaleStaffGeometry.DotLook> =
        compose.onNode(SemanticsMatcher.keyIsDefined(ScaleDotsDrawnKey)).fetchSemanticsNode().config[ScaleDotsDrawnKey]

    @Test
    fun scales_the_dots_row_stands_under_the_card_with_a_dot_a_note() {
        showScaleDots(scaleRound(scaleD4, Mode.MAJOR, Span.TWO_OCTAVES, played = 9))
        val row = compose.onNodeWithContentDescription("Round progress, 9 of 29 notes")
        row.assertExists()
        assertEquals(29, scaleDots().size)
        val bounds = row.getUnclippedBoundsInRoot()
        assertTrue("29 dots stand in ${bounds.width}, inside 320 dp", bounds.width <= 320.dp)
        assertEquals("and fill it, at 9.1 dp a dot and 2 apart: ${scaleDotsLook()}", 320f, bounds.width.value, 0.5f)
        assertTrue("and are 40 dp high at most: ${bounds.height}", bounds.height <= 40.dp)
        assertEquals(
            List(9) { ScaleStaffGeometry.DotLook.PLAYED } + ScaleStaffGeometry.DotLook.NEXT + List(19) { ScaleStaffGeometry.DotLook.TO_COME },
            scaleDots(),
        )
        compose.runOnIdle { scale.value = scaleRound(scaleD4, Mode.MAJOR, Span.TWO_OCTAVES, played = 10) }
        compose.onNodeWithContentDescription("Round progress, 10 of 29 notes").assertExists()
    }

    private fun scaleDotsLook(): ScaleStaffGeometry.DotsLook =
        compose.onNode(SemanticsMatcher.keyIsDefined(ScaleDotsLookKey)).fetchSemanticsNode().config[ScaleDotsLookKey]

    /**
     * A two-octave chromatic round has 49 dots, where the row held 29 (2026-12-04, spec `2026-12-04-scales-lighter-pick-design.md`, "The
     * new kinds in a round"): at their most, 12 dp dots 4 apart (2026-12-08), 780 dp, wider than a phone. On a 360 dp wide screen the row is what the page's 320 dp
     * holds, and what the row is drawn at is its own: the layout would cut a row that is too wide short without moving the dots, so the
     * node is compared with the width the dots are drawn at, not with the screen alone.
     */
    @Test
    fun scales_the_dots_of_a_two_octave_chromatic_round_stand_inside_a_360_dp_wide_screen() {
        showScales(scalesUiState(item = ChromaticScale.FROM_G, span = Span.TWO_OCTAVES, played = 24), size = DpSize(360.dp, 640.dp))
        assertEquals(49, scaleDots().size)
        val row = compose.onNodeWithContentDescription("Round progress, 24 of 49 notes")
        row.assertExists()
        val look = scaleDotsLook()
        val drawn = ScaleStaffGeometry.dotsWidth(49, look)
        val bounds = row.getUnclippedBoundsInRoot()
        assertEquals("the row drawn $drawn dp wide stands in a node ${bounds.width} wide", drawn, bounds.width.value, 1f)
        assertTrue("the dots ${bounds.left} to ${bounds.right} stand inside the 360 dp screen", bounds.left >= 0.dp && bounds.right <= 360.dp)
        assertTrue("and inside the page's 20 dp either side: $bounds", bounds.left >= 20.dp - 0.5.dp && bounds.right <= 340.dp + 0.5.dp)
        assertTrue("a dot of ${look.size} dp is not under 4", look.size >= 4f)
        assertTrue("and the row is 40 dp high at most: ${bounds.height}", bounds.height <= 40.dp)
    }

    /**
     * The room the row is given is the column's, whatever the phone's width: a 412 dp wide screen leaves it a little under 372 dp (the
     * column's 976 pixels of the 1082, at 420 dpi), where 49 dots of 7 dp stand 0.6 dp apart or a little more (487 dp at the 3 dp gap
     * the 7 dp dot had until 2026-12-08, 343 dp of dots), so the dots keep their size to within a tenth of a dp and only the gap gives.
     * A room fixed at the 360 dp phone's 320 dp would shrink them to 5.9.
     */
    @Test
    fun scales_the_dots_of_a_two_octave_chromatic_round_keep_their_size_in_a_412_dp_wide_screen() {
        showScales(scalesUiState(item = ChromaticScale.FROM_G, span = Span.TWO_OCTAVES, played = 24), size = DpSize(412.dp, 640.dp))
        assertEquals(49, scaleDots().size)
        val row = compose.onNodeWithContentDescription("Round progress, 24 of 49 notes")
        row.assertExists()
        val look = scaleDotsLook()
        assertTrue("a dot stays 7 dp, within a tenth: ${look.size}", look.size in 6.9f..7f)
        assertTrue("with 0.6 dp between two or a little more: ${look.gap}", look.gap >= 0.6f)
        assertTrue("and no more than the 372 dp leaves: ${look.gap}", look.gap <= 29f / 48 + 0.05f)
        val drawn = ScaleStaffGeometry.dotsWidth(49, look)
        val bounds = row.getUnclippedBoundsInRoot()
        assertEquals("the row drawn $drawn dp wide stands in a node ${bounds.width} wide", drawn, bounds.width.value, 1f)
        assertTrue(
            "the dots ${bounds.left} to ${bounds.right} stand inside the page's 20 dp either side: $bounds",
            bounds.left >= 20.dp - 0.5.dp && bounds.right <= 392.dp + 0.5.dp,
        )
    }

    /**
     * The row is never wider than its node, counted in pixels: a round of 49 dots fills the room it is given, so a room wider than the
     * node's would leave the last dots past the node the layout cut the row to. The column's width is the screen's pixels less its two
     * sides, each rounded to a whole pixel (20 dp is 52.5 px at 420 dpi), which is not the width in dp less 40.
     */
    @Test
    fun scales_the_dots_of_a_two_octave_chromatic_round_are_no_wider_than_their_node_at_412_and_360_dp() {
        showScales(scalesUiState(item = ChromaticScale.FROM_G, span = Span.TWO_OCTAVES, played = 24), size = DpSize(412.dp, 640.dp))
        listOf(412, 360).forEach { width ->
            compose.change { window.value = DpSize(width.dp, 640.dp) }
            val row = compose.onNodeWithContentDescription("Round progress, 24 of 49 notes")
            row.assertExists()
            val density = compose.density.density
            val drawn = ScaleStaffGeometry.dotsWidth(49, scaleDotsLook()) * density
            val node = row.getUnclippedBoundsInRoot().width.value * density
            assertTrue("$width dp: the row is $drawn px wide, its node $node", drawn <= node + 0.01f)
        }
    }

    @Test
    fun scales_the_dots_say_no_number_but_the_round_s_progress() {
        showScaleDots(scaleRound(scaleG4, Mode.MAJOR, Span.OCTAVE, played = 3))
        val said = compose.onAllNodes(SemanticsMatcher.keyIsDefined(ContentDescription), useUnmergedTree = true)
            .fetchSemanticsNodes().flatMap { it.config[ContentDescription] }
        assertEquals(listOf("Round progress, 3 of 15 notes"), said)
    }

    // The picture, on a device: a head is its letter's color with an ink edge, and the slot is pale yellow with a dashed outline.

    private val scaleCard = 365f to 360f

    private fun scaleCardPixels(): Triple<PixelMap, Float, Float> {
        val card = compose.onNodeWithTag("scale_card")
        val image = card.captureToImage().toPixelMap()
        val density = image.width / scaleCard.first
        return Triple(image, density, density)
    }

    /**
     * The second head, A4 in the space over the G line: its middle is its letter's color, an ink edge stands round it (read
     * along the head's own middle, across its left and right: the head fills its space, so the lines above and under it
     * touch it, and their ink is the same color by day), and its name stands under it in a pill of the same color (read
     * left of the letters, which are ink).
     */
    private fun assertAHeadIsItsLettersColorWithAnInkEdge(dark: Boolean) {
        needsDevice()
        val key = KeySignature(1)
        val round = scaleRound(scaleG4, Mode.MAJOR, Span.OCTAVE, played = 3)
        showScaleStaff(round, key, dark = dark)
        val (image, d, _) = scaleCardPixels()
        val frame = ScaleStaffGeometry.frame(scaleCard.second, ScaleStaffGeometry.places(round.notes))
        val x = ScaleStaffGeometry.firstColumnX(scaleCard.first, key) + ScaleStaffGeometry.COLUMN_STEP
        val y = frame.yOf(scaleA4.place)
        val ink = (if (dark) DarkFluteColors else LightFluteColors).outline
        val middle = image[(x * d).roundToInt(), (y * d).roundToInt()]
        assertTrue("A4's head is A's color: $middle", middle.isNear(noteColor(scaleA4), 0.08f))
        // A strip 3 dp tall across the head's middle, a head and its edge wide: no line is in it (the nearest is half a gap off).
        val reach = ScaleStaffGeometry.headHalfWidth(frame.lineGap) + 2f
        val window = (-12..12).flatMap { dx -> (-4..4).map { dy -> image[((x + dx * reach / 12) * d).roundToInt(), ((y + dy * 0.4f) * d).roundToInt()] } }
        assertTrue("an ink edge round the head", window.any { it.isNear(ink, 0.08f) })
        val pill = image[((x - ScaleStaffGeometry.PILL_WIDTH / 2 + 4f) * d).roundToInt(), ((frame.pillsTop + ScaleStaffGeometry.PILL_HEIGHT / 2) * d).roundToInt()]
        assertTrue("A4's name pill is A's color: $pill", pill.isNear(noteColor(scaleA4), 0.08f))
    }

    @Test
    fun scales_a_head_is_its_letters_color_with_an_ink_edge() = assertAHeadIsItsLettersColorWithAnInkEdge(dark = false)

    @Test
    fun scales_a_head_is_its_letters_color_with_an_ink_edge_at_night() = assertAHeadIsItsLettersColorWithAnInkEdge(dark = true)

    /**
     * The clef is solid ink, as the mockup drew it (the gate ruling of 2026-12-03: no note passes over it on this staff, so
     * Hear's reason for a faint one does not hold): read at its highest point, over the top line, where no line, sign or
     * head stands, the ink is the text color itself and not a fainter one.
     */
    private fun assertTheClefIsSolidInk(dark: Boolean) {
        needsDevice()
        val key = KeySignature(1)
        val round = scaleRound(scaleG4, Mode.MAJOR, Span.OCTAVE, played = 0)
        showScaleStaff(round, key, dark = dark)
        val (image, d, _) = scaleCardPixels()
        val frame = ScaleStaffGeometry.frame(scaleCard.second, ScaleStaffGeometry.places(round.notes))
        val tipX = ScaleStaffGeometry.clefX(frame.lineGap) + MusicSymbols.CLEF_TOP_X * frame.lineGap
        val topLine = frame.yOf(StaffNotes.LINE_POSITIONS.last())
        val ink = (if (dark) DarkFluteColors else LightFluteColors).text
        val region = (-3..3).flatMap { dx -> (3..13).map { up -> image[((tipX + dx * 0.5f) * d).roundToInt(), ((topLine - up) * d).roundToInt()] } }
        assertTrue("the clef's tip is the text color: the darkest of ${region.size} is ${region.minByOrNull { abs(it.luminance() - ink.luminance()) }}", region.any { it.isNear(ink, 0.08f) })
    }

    @Test
    fun scales_the_clef_is_solid_ink() = assertTheClefIsSolidInk(dark = false)

    @Test
    fun scales_the_clef_is_solid_ink_at_night() = assertTheClefIsSolidInk(dark = true)

    @Test
    fun scales_the_slot_is_pale_yellow_with_a_dashed_outline() {
        needsDevice()
        // Two octaves: the slot is 120 dp tall, its straight sides 64 dp long, room for dashes and gaps.
        val scale = Scale(scaleD4, Mode.MAJOR, Span.TWO_OCTAVES, Shape.SCALE)
        val key = ScaleNotes.keyFor(scale)
        val round = scaleRound(scaleD4, Mode.MAJOR, Span.TWO_OCTAVES, played = 3)
        showScaleStaff(round, key)
        val (image, d, _) = scaleCardPixels()
        val frame = ScaleStaffGeometry.frame(scaleCard.second, ScaleStaffGeometry.places(round.notes))
        val slotX = ScaleStaffGeometry.firstColumnX(scaleCard.first, key) + 3 * ScaleStaffGeometry.COLUMN_STEP
        val colors = LightFluteColors
        // Pale yellow inside, near the slot's top where nothing else stands: the sun at the slot's share over the card.
        val inside = image[(slotX * d).roundToInt(), ((frame.slotTop + 10f) * d).roundToInt()]
        val expected = androidx.compose.ui.graphics.lerp(colors.card, Sun, SLOT_FILL_ALPHA)
        assertTrue("the slot is pale yellow: $inside, expected $expected", inside.isNear(expected, 0.05f))
        // Dashed: down the slot's straight left side the outline is ink for a stretch and the fill for another.
        val half = ScaleStaffGeometry.slotHalfWidth(frame.lineGap)
        val left = ((slotX - half) * d).roundToInt()
        val straight = (frame.slotTop + half).toInt()..(frame.slotBottom - half).toInt()
        val side = straight.map { y -> image[left, (y * d).roundToInt()] }
        assertTrue("some of the outline is ink", side.any { it.isNear(colors.text, 0.1f) })
        assertTrue("and some of it is the gaps between", side.any { it.isNear(expected, 0.06f) })
    }

    /** A chromatic scale over two octaves from C sharp (no key signature): [played] of its notes played at the first try. */
    private fun chromaticRound(played: Int) = scaleRound(Pitch(Letter.C, 1, 4), Mode.MAJOR, Span.TWO_OCTAVES, played = played, shape = Shape.CHROMATIC)

    /** The longest run of ink-colored pixels down the pixels of column [x] dp, from [top] to [bottom] dp, in dp. */
    private fun longestInkRun(image: PixelMap, d: Float, x: Float, top: Float, bottom: Float, ink: Color): Float {
        var longest = 0
        var run = 0
        for (py in (top * d).roundToInt()..(bottom * d).roundToInt()) {
            if (image[(x * d).roundToInt(), py].isNear(ink, 0.1f)) longest = maxOf(longest, ++run) else run = 0
        }
        return longest / d
    }

    /**
     * The sign of the first column stands whole (2026-12-08): the row has gone on a note, so the first column's head, D sharp, stands with
     * its sharp at rest, and the sharp's left stroke and the bars' tips stand left of half a column step from the head's middle, where the
     * played notes were clipped until the staff grew to 16 dp. Ink runs down one column of pixels there for far longer than a staff line is
     * thick (a staff line is 1.6 dp; the sharp's stroke is about 40).
     */
    @Test
    fun scales_the_sign_of_the_first_column_stands_whole_left_of_half_a_step() {
        needsDevice()
        val key = KeySignature.NONE
        val columns = ScaleStaffGeometry.columns(scaleCard.first, key)
        val round = chromaticRound(played = columns + 2)
        showScaleStaff(round, key)
        assertEquals("the first column's head is D sharp", round.notes[2], scaleDrawn().heads.first().pitch)
        assertEquals("and carries a sharp", Accidental.SHARP, scaleDrawn().heads.first().sign)
        val (image, d, _) = scaleCardPixels()
        val frame = ScaleStaffGeometry.frame(scaleCard.second, ScaleStaffGeometry.places(round.notes))
        val first = ScaleStaffGeometry.firstColumnX(scaleCard.first, key)
        val y = frame.yOf(round.notes[2].place)
        val ink = LightFluteColors.text
        val oldClip = first - ScaleStaffGeometry.COLUMN_STEP / 2
        val stroke = generateSequence(first + ScaleStaffGeometry.signOffset(Accidental.SHARP, frame.lineGap) - 8f) { it + 0.25f }
            .takeWhile { it <= oldClip - 0.4f }
            .maxOf { x -> longestInkRun(image, d, x, y - MusicSymbols.SHARP_RISE * frame.lineGap, y + MusicSymbols.SHARP_DROP * frame.lineGap, ink) }
        assertTrue("ink runs $stroke dp down a column left of the old clip $oldClip", stroke >= 8f)
    }

    /**
     * The column that has gone off is not seen (2026-12-08): the row has gone on a note, so C sharp, on its own ledger line below the
     * staff, stands a step left of the first column, and at rest nothing of it shows left of the clips: no ink of its ledger line from
     * the clef's right end to the line's own end (a clip on that end, or left of it, shows a sliver or a pixel of it), and nothing of its
     * pill left of the names' clip, where its pill's right end would stand (between the two clips). The first column's own pill
     * is whole beside it.
     */
    @Test
    fun scales_a_column_gone_off_shows_no_ledger_line_and_no_pill_left_of_the_clips() {
        needsDevice()
        val key = KeySignature.NONE
        val columns = ScaleStaffGeometry.columns(scaleCard.first, key)
        val round = chromaticRound(played = columns + 1)
        showScaleStaff(round, key)
        val goneOff = round.notes[0]
        assertTrue("the column that has gone off stands on a ledger line", StaffNotes.ledgerLinesFor(goneOff.place).isNotEmpty())
        assertEquals("and the row has gone one note", round.notes.subList(1, columns + 1), scaleDrawn().heads.map { it.pitch })
        val (image, d, _) = scaleCardPixels()
        val frame = ScaleStaffGeometry.frame(scaleCard.second, ScaleStaffGeometry.places(round.notes))
        val first = ScaleStaffGeometry.firstColumnX(scaleCard.first, key)
        val headsClip = ScaleStaffGeometry.clipLeft(first, frame.lineGap)
        val namesClip = ScaleStaffGeometry.pillsClipLeft(first)
        // Anything on the card there: a pixel that is not the card's own color, a half-covered one too (a sliver or a pixel's worth of a line).
        val card = LightFluteColors.card
        fun PixelMap.anyDrawn(left: Float, right: Float, top: Float, bottom: Float) =
            ((left * d).roundToInt()..(right * d).roundToInt()).any { x -> ((top * d).roundToInt()..(bottom * d).roundToInt()).any { y -> !this[x, y].isNear(card, 0.1f) } }
        // The ledger line, between the clef's right end and its own end, a step left of the first column and a staff space to the right.
        val ledgerY = frame.yOf(StaffNotes.ledgerLinesFor(goneOff.place).first())
        val ledgerEnd = first - ScaleStaffGeometry.COLUMN_STEP + ScaleStaffGeometry.ledgerHalf(frame.lineGap)
        val clefRight = ScaleStaffGeometry.clefX(frame.lineGap) + ScaleStaffGeometry.clefWidth(frame.lineGap)
        assertFalse(
            "ink of the gone-off ledger line up to its end $ledgerEnd, left of the heads' clip $headsClip",
            image.anyDrawn(clefRight + 1f, ledgerEnd, ledgerY - 0.5f, ledgerY + 0.5f),
        )
        // The pill, between the heads' clip and the names' clip, over the pills' row.
        val pillMiddle = frame.pillsTop + ScaleStaffGeometry.PILL_HEIGHT / 2
        assertFalse(
            "a pixel of the gone-off pill ${noteColor(goneOff)} left of the names' clip $namesClip",
            image.anyDrawn(headsClip + 0.5f, namesClip - 0.5f, pillMiddle - 8f, pillMiddle + 8f),
        )
        val firstPill = image[((first - ScaleStaffGeometry.PILL_WIDTH / 2 + 4f) * d).roundToInt(), (pillMiddle * d).roundToInt()]
        assertTrue("the first column's pill stands whole beside it: $firstPill", firstPill.isNear(noteColor(round.notes[1]), 0.08f))
    }

    // ---- Scales (2026-12-03): the screen upright (`ScalesScreen.kt`): the line, the hero row, the card, the microphone card, the summary ----

    private lateinit var scalesUi: MutableState<ScaleUiState>
    private val scaleOnScreen = mutableListOf<Boolean>()

    /** The text size of the scales screen `showScales` shows, which a test may change while it is up. */
    private val scalesFontScale = mutableFloatStateOf(1f)
    private val scaleItemsToggled = mutableListOf<ScaleItem>()
    private val scaleFormsToggled = mutableListOf<Mode>()

    /** The name button's taps (2026-12-04). */
    private var scaleFurthers = 0

    /**
     * The tab on the scales game with [initial], in a window of [size] at [fontScale] in [locale]; through [restoration] when a test
     * saves and restores the screen's state, as a turn of the phone does.
     */
    private fun showScales(
        initial: ScaleUiState = scalesUiState(),
        locale: Locale = Locale.ENGLISH,
        size: DpSize = DpSize(411.dp, 800.dp),
        fontScale: Float = 1f,
        dark: Boolean = false,
        mic: MicAccess = MicAccess(granted = true),
        restoration: StateRestorationTester? = null,
    ) {
        state = mutableStateOf(asking().copy(game = NotesGame.SCALES))
        scalesUi = mutableStateOf(initial)
        microphone.value = mic
        window = mutableStateOf(size)
        scalesFontScale.floatValue = fontScale
        language = locale
        val setContent: (@Composable () -> Unit) -> Unit = restoration?.let { it::setContent } ?: compose::setContent
        setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(window.value) then DeviceConfigurationOverride.FontScale(scalesFontScale.floatValue),
            ) {
                LocaleProvider(language) {
                    back.Watch()
                    val content = @Composable {
                        NotesContent(
                            state = state.value,
                            actions = NotesActions(
                                onPlayAgain = { playAgainRequests++ },
                                onOpenGame = { games += it },
                                onCloseGame = { closed += it },
                                onRequestMicrophone = { microphoneRequests++ },
                                onOpenSettings = { settingsOpened++ },
                                onMicrophoneNotNow = {
                                    notNow++
                                    if (notNowGoesToGrid) state.value = grid()
                                },
                                onScaleOnScreen = { scaleOnScreen += it },
                                onToggleScaleItem = { scaleItemsToggled += it },
                                onToggleScaleForm = { scaleFormsToggled += it },
                                onScaleFurther = { scaleFurthers++ },
                            ),
                            scales = scalesUi.value,
                            microphone = microphone.value,
                        )
                    }
                    if (dark) FluteAssistantTheme(darkTheme = true, content = content) else content()
                }
            }
        }
    }

    /** True when some span of [text] is raised, as a note's octave figure is ([hr.bertlab.fluteassistant.ui.common.noteText]). */
    private fun hasRaisedFigure(text: String): Boolean =
        layoutOf(text).layoutInput.text.spanStyles.any { it.item.baselineShift != null }

    @Test
    fun scales_line_says_start_on_the_tonic_before_the_first_note() {
        showScales()
        compose.onNodeWithText("🪈 Start on G4").assertIsDisplayed()
        assertTrue("the octave figure is raised", hasRaisedFigure("🪈 Start on G4"))
        // The line is in the back key's row, beside the key, and no pill names the game.
        val key = compose.onNodeWithContentDescription(backToGames).getBoundsInRoot()
        val line = compose.onNodeWithText("🪈 Start on G4").getBoundsInRoot()
        assertTrue("the line $line is right of the back key $key", line.left >= key.right)
        assertTrue("and level with it", line.top >= key.top && line.bottom <= key.bottom)
    }

    @Test
    fun scales_line_says_start_on_the_tonic_in_croatian_with_the_figure_raised() {
        showScales(locale = Locale.forLanguageTag("hr"))
        compose.onNodeWithText("🪈 Kreni od g1").assertIsDisplayed()
        assertTrue("the octave figure is raised", hasRaisedFigure("🪈 Kreni od g1"))
    }

    @Test
    fun scales_line_after_a_right_note_asks_for_the_next() {
        showScales(scalesUiState(played = 1))
        compose.onNodeWithText("❓ Play the next note").assertIsDisplayed()
        compose.onNodeWithText("🪈 Start on G4").assertDoesNotExist()
    }

    @Test
    fun scales_a_first_miss_says_try_again_and_a_second_names_the_note() {
        showScales(scalesUiState(played = 6, misses = 1))
        compose.onNodeWithText("👀 Try again").assertIsDisplayed()
        compose.runOnIdle { scalesUi.value = scalesUiState(played = 6, misses = 2, missCount = 2) }
        compose.onNodeWithText("👀 This one: F♯5").assertIsDisplayed()
        assertTrue("the octave figure is raised", hasRaisedFigure("👀 This one: F♯5"))
        compose.onNodeWithText("👀 Try again").assertDoesNotExist()
    }

    @Test
    fun scales_a_second_miss_names_the_note_in_croatian() {
        showScales(scalesUiState(played = 6, misses = 2, missCount = 2), locale = Locale.forLanguageTag("hr"))
        compose.onNodeWithText("👀 Ova: fis2").assertIsDisplayed()
    }

    /** The line speaks up by itself, in words without its emoji, with the note named as it is on screen (2026-12-02's rule). */
    @Test
    fun scales_the_line_is_said_to_a_screen_reader_without_its_emoji() {
        showScales()
        compose.assertAnnounced("🪈 Start on G4", said = "Start on G4")
        compose.runOnIdle { scalesUi.value = scalesUiState(played = 1) }
        compose.assertAnnounced("❓ Play the next note", said = "Play the next note")
        compose.runOnIdle { scalesUi.value = scalesUiState(played = 6, misses = 2, missCount = 2) }
        compose.assertAnnounced("👀 This one: F♯5", said = "This one: F♯5")
        compose.runOnIdle { scalesUi.value = scalesUiState(over = true) }
        compose.assertAnnounced("🎉 That's it!", said = "That's it!")
    }

    /**
     * The line is said as it comes (as Hold's is): the staff's spoken name names no note, so "Start on G4" is how a screen
     * reader's user hears the tonic, on the tile, on Yes at the card and on Again. It is quiet at first and says its words after
     * [SAY_ANEW_MS], so they are a change to a line the screen reader knows: `assertAnnounced` cannot tell, so the clock is held.
     */
    @Test
    fun scales_the_line_is_said_on_arrival_after_a_quiet_moment() {
        compose.mainClock.autoAdvance = false
        showScales()
        compose.mainClock.advanceTimeByFrame()
        val layer = compose.onNode(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite), useUnmergedTree = true)
        layer.assert(SemanticsMatcher.keyNotDefined(ContentDescription))
        compose.mainClock.advanceTimeBy(SAY_ANEW_MS - 50)
        layer.assert(SemanticsMatcher.keyNotDefined(ContentDescription))
        compose.mainClock.advanceTimeBy(100)
        compose.onNodeWithContentDescription("Start on G4", useUnmergedTree = true).assertExists()
        // A new round on Again is a line that comes again: the screen is rebuilt for it, so the words are quiet and then said.
        compose.change { scalesUi.value = scalesUiState(over = true, summaryUp = true) }
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithText("Again").assertExists()
        compose.onNodeWithContentDescription("Start on G4", useUnmergedTree = true).assertDoesNotExist()
        compose.change { scalesUi.value = scalesUiState() }
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithText("Again").assertDoesNotExist()
        layer.assert(SemanticsMatcher.keyNotDefined(ContentDescription))
        compose.mainClock.advanceTimeBy(SAY_ANEW_MS + 50)
        compose.onNodeWithContentDescription("Start on G4", useUnmergedTree = true).assertExists()
    }

    /**
     * Yes at the microphone card (the phone says yes, the card goes, the staff and its line come): the line is new to the screen,
     * so it says "Start on G4" after [SAY_ANEW_MS] and says it once, never before and never again, and nothing is said under the
     * card. The clock is held, and the spoken layer's words are read a frame at a time from the moment the card goes.
     */
    @Test
    fun scales_yes_at_the_card_says_start_on_the_tonic_once_after_the_card_goes() {
        compose.mainClock.autoAdvance = false
        showScales(mic = MicAccess())
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithText("Can I listen?").assertIsDisplayed()
        compose.onAllNodesWithContentDescription("Start on G4", useUnmergedTree = true).assertCountEquals(0)
        compose.onNodeWithText("Yes").performClick()
        assertEquals(1, microphoneRequests)
        compose.change { microphone.value = MicAccess(granted = true) }
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithText("Can I listen?").assertDoesNotExist()
        compose.onNodeWithText("🪈 Start on G4").assertIsDisplayed()
        val layer = compose.onNode(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite), useUnmergedTree = true)
        val frames = (SAY_ANEW_MS * 4 / 16).toInt()
        val said = List(frames) {
            compose.mainClock.advanceTimeByFrame()
            layer.fetchSemanticsNode().config.getOrNull(ContentDescription)
        }
        assertEquals("quiet when the line comes", null, said.first())
        assertEquals("then the words", listOf("Start on G4"), said.last())
        assertEquals("said once: quiet, then the words, and no quiet again", 1, said.zipWithNext().count { (before, after) -> before != after })
    }

    /** A miss on a later note leaves the same words on the line, so it goes quiet a moment and says them again. */
    @Test
    fun scales_a_new_miss_says_try_again_again() {
        // The clock is held: a miss shakes the slot for 300 ms, and with the clock running that is as long as the line's quiet.
        compose.mainClock.autoAdvance = false
        showScales(scalesUiState(played = 3, misses = 1, missCount = 1))
        compose.mainClock.advanceTimeByFrame()
        compose.assertAnnounced("👀 Try again", said = "Try again")
        compose.change { scalesUi.value = scalesUiState(played = 4, misses = 1, missCount = 2) }
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithContentDescription("Try again", useUnmergedTree = true).assertDoesNotExist()
        compose.assertAnnounced("👀 Try again", said = "Try again")
    }

    @Test
    fun scales_a_failed_microphone_says_so_on_the_line() {
        showScales(scalesUiState(failed = true))
        compose.onNodeWithText("I can't listen right now.").assertIsDisplayed()
        compose.onNodeWithText("🪈 Start on G4").assertDoesNotExist()
    }

    @Test
    fun scales_the_last_note_says_thats_it_and_then_the_summary() {
        showScales(scalesUiState(over = true))
        compose.onNodeWithText("🎉 That's it!").assertIsDisplayed()
        // The staff is still the screen, a green second, and no summary is up yet.
        compose.onNodeWithContentDescription("Your scale").assertIsDisplayed()
        compose.onNodeWithTag("trophy", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText("Again").assertDoesNotExist()
        compose.runOnIdle { scalesUi.value = scalesUiState(over = true, summaryUp = true) }
        compose.onNodeWithTag("trophy", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithTag("scale_sticker", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("G major").assertIsDisplayed()
        compose.onNodeWithText("Again").assertIsDisplayed()
        compose.onNodeWithText("🎉 That's it!").assertDoesNotExist()
        compose.onNodeWithContentDescription("Your scale").assertDoesNotExist()
        compose.onNodeWithText("Again").performClick()
        assertEquals(1, playAgainRequests)
    }

    /** The trophy says the round's score, the one number a screen reader hears; the sticker is the key's, named by its title. */
    @Test
    fun scales_the_summary_trophy_says_the_score_and_the_sticker_the_key() {
        showScales(scalesUiState(key = ScaleKey.F_SHARP_MINOR, mode = Mode.HARMONIC_MINOR, over = true, summaryUp = true, firstTries = 12))
        compose.onNodeWithContentDescription("Right first time: 12 of 15").assertExists()
        compose.onNodeWithContentDescription("F♯ minor").assertExists()
        compose.onNodeWithText("f♯").assertExists()
        compose.onAllNodes(hasText("F♯ minor", substring = true)).assertCountEquals(0)
    }

    /**
     * A key's scale and its arpeggio have stickers of their own (2026-12-04), so a screen reader tells them apart (with the title alone both
     * were "G major"): an arpeggio's sticker is read "G major arpeggio", a scale's "G major". The label on it stays the key's.
     */
    @Test
    fun scales_the_summary_sticker_of_an_arpeggio_is_read_as_one() {
        showScales(scalesUiState(shape = Shape.ARPEGGIO, over = true, summaryUp = true))
        compose.onNodeWithTag("scale_sticker", useUnmergedTree = true).assertExists()
        compose.onNodeWithContentDescription("G major arpeggio").assertExists()
        compose.onNodeWithContentDescription("G major").assertDoesNotExist()
        compose.runOnIdle { scalesUi.value = scalesUiState(over = true, summaryUp = true) }
        compose.onNodeWithContentDescription("G major").assertExists()
        compose.onNodeWithContentDescription("G major arpeggio").assertDoesNotExist()
        // Nothing shows the word: it is heard only.
        compose.onAllNodes(hasText("arpeggio", substring = true), useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun scales_the_summary_sticker_of_an_arpeggio_is_read_as_one_in_croatian() {
        showScales(scalesUiState(key = ScaleKey.E_MINOR, shape = Shape.ARPEGGIO, over = true, summaryUp = true), locale = Locale.forLanguageTag("hr"))
        compose.onNodeWithContentDescription("e-mol, akord").assertExists()
        compose.runOnIdle { scalesUi.value = scalesUiState(key = ScaleKey.E_MINOR, over = true, summaryUp = true) }
        compose.onNodeWithContentDescription("e-mol").assertExists()
        compose.onNodeWithContentDescription("e-mol, akord").assertDoesNotExist()
    }

    /** The summary's headline has the hero row, Pick the tray under it (2026-12-08; it stood beside the headline before). */
    @Test
    fun scales_the_summary_headline_stands_over_the_tray_and_the_back_key_goes_to_the_grid() {
        showScales(scalesUiState(over = true, summaryUp = true))
        val headline = compose.onNodeWithText("🏆 Amazing!").assertIsDisplayed().getBoundsInRoot()
        val tray = compose.onNodeWithContentDescription("Choose scales").assertIsDisplayed().getBoundsInRoot()
        assertTrue("the tray $tray stands under the headline $headline", tray.top >= headline.bottom)
        compose.onNodeWithContentDescription(backToGames).performClick()
        assertEquals(listOf("back_key"), closed)
        back.press(compose)
        assertEquals(listOf("back_key", "back_button"), closed)
    }

    @Test
    fun scales_the_hero_row_names_the_scale_and_its_range() {
        showScales(scalesUiState(key = ScaleKey.D_MAJOR, span = Span.TWO_OCTAVES, played = 9))
        compose.onNodeWithText("D major").assertIsDisplayed()
        compose.onNodeWithText("two octaves").assertIsDisplayed()
        compose.onNodeWithTag("scale_hero_scale", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("scale_hero_arpeggio", useUnmergedTree = true).assertDoesNotExist()
        // Pick is the tray, under the name's button (2026-12-08; it stood at the end of the row before).
        val title = compose.onNodeWithText("D major").getBoundsInRoot()
        val pick = compose.onNodeWithContentDescription("Choose scales").getBoundsInRoot()
        assertTrue("the title $title is over Pick $pick", title.bottom <= pick.top)
    }

    @Test
    fun scales_the_hero_row_names_a_minor_scale_with_its_form_in_croatian() {
        showScales(scalesUiState(key = ScaleKey.E_MINOR, mode = Mode.HARMONIC_MINOR, span = Span.TWELFTH), locale = Locale.forLanguageTag("hr"))
        compose.onNodeWithText("e-mol, harmonijska").assertIsDisplayed()
        compose.onNodeWithText("duodecima").assertIsDisplayed()
    }

    @Test
    fun scales_the_hero_row_of_an_arpeggio_carries_the_triangle_and_a_minor_one_no_form() {
        showScales(scalesUiState(key = ScaleKey.E_MINOR, mode = Mode.NATURAL_MINOR, shape = Shape.ARPEGGIO))
        compose.onNodeWithText("E minor").assertIsDisplayed()
        compose.onNodeWithText("one octave").assertIsDisplayed()
        compose.onNodeWithTag("scale_hero_arpeggio", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("scale_hero_scale", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun scales_the_hero_row_of_a_minor_scale_names_its_form() {
        showScales(scalesUiState(key = ScaleKey.A_MINOR, mode = Mode.MELODIC_MINOR, span = Span.TWO_OCTAVES))
        compose.onNodeWithText("A minor, melodic").assertIsDisplayed()
    }

    /**
     * A chromatic scale and a seventh (2026-12-04) are named in the hero row by their own titles, the range under them as a scale's,
     * a seventh's with its kind before it (the name button, spec `2026-12-04-scales-lighter-pick-design.md`, "How far").
     */
    @Test
    fun scales_the_hero_row_names_a_chromatic_scale_and_a_seventh() {
        showScales(scalesUiState(item = ChromaticScale.FROM_C_SHARP))
        compose.onNodeWithText("Chromatic from C♯").assertIsDisplayed()
        compose.onNodeWithText("one octave").assertIsDisplayed()
        compose.runOnIdle { scalesUi.value = scalesUiState(item = SeventhChord.DIMINISHED_FROM_E_FLAT, span = Span.TWO_OCTAVES) }
        compose.onNodeWithText("Seventh from E♭").assertIsDisplayed()
        compose.onNodeWithText("diminished, two octaves").assertIsDisplayed()
        compose.runOnIdle { scalesUi.value = scalesUiState(item = SeventhChord.DOMINANT_IN_B_FLAT) }
        compose.onNodeWithText("Seventh in B♭").assertIsDisplayed()
        compose.onNodeWithText("🪈 Start on F4").assertIsDisplayed()
    }

    @Test
    fun scales_after_a_second_miss_the_hero_row_shows_the_fingering() {
        showScales(scalesUiState(key = ScaleKey.D_MAJOR, span = Span.TWO_OCTAVES, played = 9, misses = 2, missCount = 2))
        compose.onNodeWithContentDescription("Fingering for F♯5").assertIsDisplayed()
        compose.onNodeWithText("D major").assertDoesNotExist()
        compose.onNodeWithText("two octaves").assertDoesNotExist()
        compose.onNodeWithTag("scale_hero_scale", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithContentDescription("Choose scales").assertIsDisplayed()
        // She plays it and the name is back where the fingering stood.
        compose.runOnIdle { scalesUi.value = scalesUiState(key = ScaleKey.D_MAJOR, span = Span.TWO_OCTAVES, played = 10) }
        compose.onNodeWithContentDescription("Fingering for F♯5").assertDoesNotExist()
        compose.onNodeWithText("D major").assertIsDisplayed()
    }

    // ---- The name button (2026-12-04, spec `2026-12-04-scales-lighter-pick-design.md`, "How far"): the hero row's name is a button
    // that takes the thing one step further; under the title, the bars of how far before the range's words ----

    /** How many of the name button's three bars are filled ([RangeBarsDrawnKey]). */
    private fun barsFilled(): Int =
        compose.onNode(SemanticsMatcher.keyIsDefined(RangeBarsDrawnKey), useUnmergedTree = true).fetchSemanticsNode().config[RangeBarsDrawnKey]

    private fun rangeBars() = compose.onNode(SemanticsMatcher.keyIsDefined(RangeBarsDrawnKey), useUnmergedTree = true)

    @Test
    fun scales_the_name_is_a_button_whose_click_goes_further() {
        showScales(scalesUiState(key = ScaleKey.D_MAJOR, span = Span.TWO_OCTAVES, played = 9))
        val button = compose.onNodeWithTag("scale_hero_pill")
        button.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        button.assert(SemanticsMatcher("its click is named Go further") { it.config[SemanticsActions.OnClick].label == "Go further" })
        button.assert(SemanticsMatcher("named by its title and its second line") { it.config.getOrNull(ContentDescription) == listOf("D major, two octaves") })
        button.performClick()
        assertEquals(1, scaleFurthers)
        button.performSemanticsAction(SemanticsActions.OnClick)
        assertEquals("a screen reader's click goes further too", 2, scaleFurthers)
        // It has the hero row to itself (2026-12-08; Pick stood 8 dp after it before, and is the tray under it now), its face 60 dp
        // tall as the tray's, the tray's face 8 dp under its shadow.
        val face = button.getBoundsInRoot()
        val card = compose.onNodeWithTag("notes_stage").getBoundsInRoot()
        val pick = compose.onNodeWithContentDescription("Choose scales").getBoundsInRoot()
        assertEquals("the face is the tray's height", pick.height.value, face.height.value, 0.5f)
        assertEquals("the face is 60 dp tall", 60f, face.height.value, 0.5f)
        assertEquals("as wide as the card", card.width.value, face.width.value, 1f)
        assertEquals("the tray under its shadow", 8f, (pick.top - face.bottom - nameShadow).value, 1f)
    }

    @Test
    fun scales_the_name_buttons_click_is_named_in_croatian() {
        showScales(scalesUiState(key = ScaleKey.E_MINOR, mode = Mode.HARMONIC_MINOR, span = Span.TWELFTH), locale = Locale.forLanguageTag("hr"))
        val button = compose.onNodeWithTag("scale_hero_pill")
        button.assert(SemanticsMatcher("its click is named Idi dalje") { it.config[SemanticsActions.OnClick].label == "Idi dalje" })
        button.assert(SemanticsMatcher("named e-mol, harmonijska, duodecima") { it.config.getOrNull(ContentDescription) == listOf("e-mol, harmonijska, duodecima") })
        compose.onNodeWithText("e-mol, harmonijska", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("duodecima", useUnmergedTree = true).assertIsDisplayed()
    }

    /** The name button's one name, as a screen reader hears it: the merged node's description. */
    private fun nameButtonsName(): List<String>? = compose.onNodeWithTag("scale_hero_pill").fetchSemanticsNode().config.getOrNull(ContentDescription)

    /**
     * The name button is named by its thing's spoken name and the second line (2026-12-04, [scaleSpokenName], as a sticker and a tile
     * are): a key's arpeggio with its word, so it is not heard as its key's scale, whose button reads the same title and range; a scale
     * by its title; a seventh with its kind's word in the second line.
     */
    @Test
    fun scales_the_name_button_is_named_by_its_things_spoken_name() {
        showScales(scalesUiState(shape = Shape.ARPEGGIO))
        assertEquals("an arpeggio", listOf("G major arpeggio, one octave"), nameButtonsName())
        val cases = listOf(
            scalesUiState() to "G major, one octave",
            scalesUiState(key = ScaleKey.E_MINOR, shape = Shape.ARPEGGIO, span = Span.TWELFTH) to "E minor arpeggio, a twelfth",
            scalesUiState(key = ScaleKey.E_MINOR, mode = Mode.HARMONIC_MINOR, span = Span.TWELFTH) to "E minor, harmonic, a twelfth",
            scalesUiState(item = ChromaticScale.FROM_G, span = Span.TWO_OCTAVES) to "Chromatic from G, two octaves",
            scalesUiState(item = SeventhChord.DOMINANT_IN_G, span = Span.TWO_OCTAVES) to "Seventh in G, dominant, two octaves",
            scalesUiState(item = SeventhChord.DIMINISHED_FROM_E_FLAT) to "Seventh from E♭, diminished, one octave",
        )
        for ((scales, name) in cases) {
            compose.runOnIdle { scalesUi.value = scales }
            assertEquals(listOf(name), nameButtonsName())
        }
    }

    @Test
    fun scales_the_name_button_is_named_by_its_things_spoken_name_in_croatian() {
        showScales(scalesUiState(shape = Shape.ARPEGGIO), locale = Locale.forLanguageTag("hr"))
        assertEquals("an arpeggio", listOf("G-dur, akord, jedna oktava"), nameButtonsName())
        val button = compose.onNodeWithTag("scale_hero_pill")
        button.assert(SemanticsMatcher("its click is named Idi dalje") { it.config[SemanticsActions.OnClick].label == "Idi dalje" })
        val cases = listOf(
            scalesUiState() to "G-dur, jedna oktava",
            scalesUiState(key = ScaleKey.F_SHARP_MINOR, shape = Shape.ARPEGGIO, span = Span.TWO_OCTAVES) to "fis-mol, akord, dvije oktave",
            scalesUiState(item = SeventhChord.DOMINANT_IN_G, span = Span.TWO_OCTAVES) to "Septakord u G-duru, dominantni, dvije oktave",
            scalesUiState(item = SeventhChord.DIMINISHED_FROM_E_FLAT) to "Septakord od es, smanjeni, jedna oktava",
        )
        for ((scales, name) in cases) {
            compose.runOnIdle { scalesUi.value = scales }
            assertEquals(listOf(name), nameButtonsName())
        }
    }

    /**
     * The button is one node with one name: its two lines' words are hidden from a screen reader (as a tile hides its word), so the
     * button does not carry them beside its description, and its pictures say nothing. Compose's own merged tree still lists a hidden
     * child's text, so the words are read where they stand: each carries [SemanticsProperties.HideFromAccessibility], which the phone's
     * accessibility layer reads as not shown to the user.
     */
    @Test
    fun scales_the_name_buttons_words_are_hidden_from_a_screen_reader() {
        showScales(scalesUiState(item = SeventhChord.DOMINANT_IN_G, span = Span.TWO_OCTAVES))
        val inside = hasAnyAncestor(hasTestTag("scale_hero_pill"))
        val texts = compose.onAllNodes(inside and hasText("", substring = true), useUnmergedTree = true).fetchSemanticsNodes()
        assertEquals("the title and the second line", listOf(listOf("Seventh in G"), listOf("dominant, two octaves")), texts.map { node -> node.config[SemanticsProperties.Text].map { it.text } })
        texts.forEach { assertTrue("${it.config[SemanticsProperties.Text]} is hidden", SemanticsProperties.HideFromAccessibility in it.config) }
        // Nothing inside names itself: the button's one description is its name.
        assertEquals(emptyList<SemanticsNode>(), compose.onAllNodes(inside and SemanticsMatcher.keyIsDefined(ContentDescription), useUnmergedTree = true).fetchSemanticsNodes())
        assertEquals(listOf("Seventh in G, dominant, two octaves"), nameButtonsName())
    }

    /** One bar filled for an octave, two for a twelfth, three for two octaves; a seventh's two looks are one and three. No figure anywhere. */
    @Test
    fun scales_the_bars_show_how_far() {
        showScales(scalesUiState(span = Span.OCTAVE))
        assertEquals(1, barsFilled())
        val cases = listOf(
            scalesUiState(span = Span.TWELFTH) to 2,
            scalesUiState(span = Span.TWO_OCTAVES) to 3,
            scalesUiState(key = ScaleKey.E_MINOR, shape = Shape.ARPEGGIO, span = Span.TWELFTH) to 2,
            scalesUiState(item = ChromaticScale.FROM_D, span = Span.TWO_OCTAVES) to 3,
            scalesUiState(item = SeventhChord.DOMINANT_IN_A, span = Span.OCTAVE) to 1,
            scalesUiState(item = SeventhChord.DOMINANT_IN_A, span = Span.TWO_OCTAVES) to 3,
            scalesUiState(item = SeventhChord.DIMINISHED_FROM_E_FLAT, span = Span.TWO_OCTAVES) to 3,
        )
        for ((scales, filled) in cases) {
            compose.runOnIdle { scalesUi.value = scales }
            assertEquals("${scales.turn.item} over ${scales.turn.scale.span}", filled, barsFilled())
        }
        // The bars are a picture: a screen reader hears nothing from them, no number.
        rangeBars().assert(
            SemanticsMatcher("says nothing") { it.config.getOrNull(SemanticsProperties.Text) == null && it.config.getOrNull(ContentDescription) == null },
        )
    }

    /** The kind's emoji at the button's start: 🪜 a scale, 🔺 an arpeggio, 🌈 a chromatic scale, 🔻 a seventh (both looks). */
    @Test
    fun scales_the_name_button_carries_its_kinds_emoji() {
        val tags = listOf("scale_hero_scale", "scale_hero_arpeggio", "scale_hero_chromatic", "scale_hero_seventh")
        val cases = listOf(
            scalesUiState() to "scale_hero_scale",
            scalesUiState(key = ScaleKey.E_MINOR, mode = Mode.HARMONIC_MINOR) to "scale_hero_scale",
            scalesUiState(shape = Shape.ARPEGGIO) to "scale_hero_arpeggio",
            scalesUiState(item = ChromaticScale.FROM_C_SHARP) to "scale_hero_chromatic",
            scalesUiState(item = SeventhChord.DOMINANT_IN_B_FLAT) to "scale_hero_seventh",
            scalesUiState(item = SeventhChord.DIMINISHED_FROM_E_FLAT) to "scale_hero_seventh",
        )
        showScales(cases.first().first)
        for ((scales, tag) in cases) {
            compose.runOnIdle { scalesUi.value = scales }
            compose.onNodeWithTag(tag, useUnmergedTree = true).assertIsDisplayed()
            (tags - tag).forEach { compose.onNodeWithTag(it, useUnmergedTree = true).assertDoesNotExist() }
        }
    }

    /** A seventh's second line says its kind before the range: "dominant, two octaves", "diminished, one octave". */
    @Test
    fun scales_a_sevenths_second_line_names_its_kind_before_the_range() {
        showScales(scalesUiState(item = SeventhChord.DOMINANT_IN_G, span = Span.TWO_OCTAVES))
        compose.onNodeWithText("Seventh in G", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("dominant, two octaves", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithTag("scale_hero_pill")
            .assert(SemanticsMatcher("named Seventh in G, dominant, two octaves") { it.config.getOrNull(ContentDescription) == listOf("Seventh in G, dominant, two octaves") })
        compose.runOnIdle { scalesUi.value = scalesUiState(item = SeventhChord.DIMINISHED_FROM_E_FLAT, span = Span.OCTAVE) }
        compose.onNodeWithText("Seventh from E♭", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("diminished, one octave", useUnmergedTree = true).assertIsDisplayed()
        // A chromatic scale's is the range alone, as a scale's.
        compose.runOnIdle { scalesUi.value = scalesUiState(item = ChromaticScale.FROM_G, span = Span.TWELFTH) }
        compose.onNodeWithText("a twelfth", useUnmergedTree = true).assertIsDisplayed()
    }

    /**
     * The button's inside is two lines, each a picture and its words (2026-12-04, in place of the drawing's emoji centered over both, since a
     * seventh's second line could not be whole at 360 dp beside the bars and the emoji both): the emoji over the bars in one narrow column, the title over the
     * words in the other, the words lined up under the title and the bars before them.
     */
    @Test
    fun scales_the_name_button_stands_the_emoji_over_the_bars_and_the_title_over_the_words() {
        showScales(scalesUiState(item = SeventhChord.DOMINANT_IN_G, span = Span.TWO_OCTAVES), size = DpSize(360.dp, 640.dp))
        val face = compose.onNodeWithTag("scale_hero_pill").getBoundsInRoot()
        val emoji = compose.onNodeWithTag("scale_hero_seventh", useUnmergedTree = true).getBoundsInRoot()
        val bars = rangeBars().getBoundsInRoot()
        val title = compose.onNodeWithText("Seventh in G", useUnmergedTree = true).getBoundsInRoot()
        val words = compose.onNodeWithText("dominant, two octaves", useUnmergedTree = true).getBoundsInRoot()
        assertTrue("the bars $bars are under the emoji $emoji", bars.top >= emoji.bottom - 1.dp)
        assertTrue("the bars $bars stand in the emoji's column $emoji", bars.left >= emoji.left - 1.dp && bars.right <= emoji.right + 1.dp)
        assertTrue("the words $words are under the title $title", words.top >= title.bottom - 1.dp)
        assertEquals("the words start where the title does", title.left.value, words.left.value, 1f)
        assertTrue("the bars $bars stand before the words $words", bars.right <= words.left)
        assertTrue("the emoji $emoji stands before the title $title", emoji.right <= title.left)
        listOf(emoji, bars, title, words).forEach { assertTrue("$it is inside the face $face", it.top >= face.top && it.bottom <= face.bottom && it.left >= face.left && it.right <= face.right) }
    }

    /**
     * The kind's picture keeps 2 dp of air over the bars, box to box, for every kind (2026-12-07): on the emulator the 🌈 at 26 dp stood
     * 1.9 dp over the tallest bar, its text box cut to its line with the picture's foot on the line's, so the picture is drawn smaller in
     * its column, its box whole in the line. The picture's foot stands inside its box on a phone, so the box's air is the least of it.
     */
    @Test
    fun scales_the_name_buttons_picture_keeps_air_over_the_bars() {
        val cases = listOf(
            scalesUiState(span = Span.TWO_OCTAVES) to "scale_hero_scale",
            scalesUiState(shape = Shape.ARPEGGIO, span = Span.TWO_OCTAVES) to "scale_hero_arpeggio",
            scalesUiState(item = ChromaticScale.FROM_G, span = Span.TWO_OCTAVES) to "scale_hero_chromatic",
            scalesUiState(item = SeventhChord.DOMINANT_IN_G, span = Span.TWO_OCTAVES) to "scale_hero_seventh",
        )
        showScales(cases.first().first, size = DpSize(360.dp, 640.dp))
        for ((scales, tag) in cases) {
            compose.runOnIdle { scalesUi.value = scales }
            val emoji = compose.onNodeWithTag(tag, useUnmergedTree = true).getUnclippedBoundsInRoot()
            val bars = rangeBars().getUnclippedBoundsInRoot()
            assertTrue("$tag: the picture $emoji keeps 2 dp over the bars $bars (${bars.top - emoji.bottom})", bars.top - emoji.bottom >= 2.dp)
        }
    }

    @Test
    fun scales_while_the_fingering_shows_there_is_no_name_button() {
        showScales(scalesUiState(key = ScaleKey.D_MAJOR, span = Span.TWO_OCTAVES, played = 9, misses = 2, missCount = 2))
        compose.onNodeWithContentDescription("Fingering for F♯5").assertIsDisplayed()
        compose.onNodeWithTag("scale_hero_pill").assertDoesNotExist()
        compose.onAllNodes(SemanticsMatcher("a click named Go further") { it.config.getOrNull(SemanticsActions.OnClick)?.label == "Go further" })
            .assertCountEquals(0)
        rangeBars().assertDoesNotExist()
    }

    /**
     * Every line of [nameButtonLines] whole at 360 dp, at the text's size and at twice it (the spec's gate: "e-mol, harmonijska" with
     * "duodecima", "Septakord u G-duru" with "dominantni, dvije oktave"; since 2026-12-07 every second line a seventh can have), in every
     * language of the app (English and Croatian typed, the others worked out from their own strings: [nameButtonLinesIn]), each
     * inside the button's face and clear of the bars, and the bars and the words clear of the rounded ends' outline (checked first, so
     * a line that is cut does not hide a bar that runs into the outline).
     */
    private fun assertTheNameButtonsLinesAreWhole() {
        showScales(nameButtonLinesIn(Locale.ENGLISH).first().first, Locale.ENGLISH, DpSize(360.dp, 640.dp))
        inEveryLanguage(this::speak) { locale, _ ->
            assertTheNameButtonsLinesAreWholeIn(locale, nameButtonLinesIn(locale))
        }
    }

    private fun assertTheNameButtonsLinesAreWholeIn(locale: Locale, names: List<Triple<ScaleUiState, String, String>>) {
        for (scale in listOf(1f, 2f)) {
            compose.runOnIdle { scalesFontScale.floatValue = scale }
            for ((scales, title, second) in names) {
                compose.change { scalesUi.value = scales }
                val case = "${locale.language} at $scale times the text, \"$second\""
                val face = compose.onNodeWithTag("scale_hero_pill").getBoundsInRoot()
                val bars = rangeBars().getBoundsInRoot()
                assertClearOfTheRoundEnds(case, face, bars, listOf(title, second).map { compose.onNodeWithText(it, useUnmergedTree = true) })
                listOf(title, second).forEach { word ->
                    val node = compose.onNodeWithText(word, useUnmergedTree = true)
                    assertWhole("$case: \"$word\"", node, textScale = scale)
                    val box = node.getUnclippedBoundsInRoot()
                    assertTrue("$case: \"$word\" $box stands inside the face $face", box.top >= face.top && box.bottom <= face.bottom + 0.5.dp && box.right <= face.right)
                }
                val words = compose.onNodeWithText(second, useUnmergedTree = true).getUnclippedBoundsInRoot()
                assertTrue("$case: the bars $bars clear \"$second\" $words", bars.right <= words.left)
            }
        }
    }

    @Test
    fun scales_the_name_buttons_longest_lines_are_whole_at_360_in_every_language() = assertTheNameButtonsLinesAreWhole()

    @Test
    fun scales_the_card_the_dots_and_the_row_stand_in_the_tabs_order() {
        showScales(scalesUiState(key = ScaleKey.D_MAJOR, span = Span.TWO_OCTAVES, played = 9))
        val backKey = compose.onNodeWithContentDescription(backToGames).getBoundsInRoot()
        val hero = compose.onNodeWithText("D major").getBoundsInRoot()
        val stage = compose.onNodeWithTag("notes_stage").getBoundsInRoot()
        val staff = compose.onNodeWithContentDescription("Your scale").getBoundsInRoot()
        val dots = compose.onNodeWithContentDescription("Round progress, 9 of 29 notes").getBoundsInRoot()
        assertTrue("the back row $backKey is over the hero row $hero", backKey.bottom <= hero.top)
        assertTrue("the hero row $hero is over the card $stage", hero.bottom <= stage.top)
        assertTrue("the dots $dots are under the card $stage", dots.top >= stage.bottom)
        assertTrue("the dots stand in the card's middle", abs(((dots.left + dots.right) / 2 - (stage.left + stage.right) / 2).value) <= 1f)
        // The staff keeps its own margins, so it fills the card to the outline.
        assertTrue("the staff $staff fills the card $stage", staff.width >= stage.width - 2 * OutlineWidth - 1.dp)
    }

    @Test
    fun scales_without_the_microphone_the_card_takes_the_tab_and_not_now_goes_to_the_grid() {
        showScales(mic = MicAccess())
        compose.onNodeWithText("Can I listen?").assertIsDisplayed()
        compose.onNodeWithText("🪈 Start on G4").assertDoesNotExist()
        compose.onNodeWithContentDescription("Your scale").assertDoesNotExist()
        compose.onNodeWithText("Yes").performClick()
        assertEquals(1, microphoneRequests)
        compose.onNodeWithText("Not now").performClick()
        assertEquals(1, notNow)
        back.press(compose)
        assertEquals("the phone's Back is Not now", 2, notNow)
        assertTrue("the game's own Back did not take it", closed.isEmpty())
        compose.onNodeWithContentDescription(backToGames).assertDoesNotExist()
    }

    @Test
    fun scales_the_card_shows_settings_only_when_the_phone_will_not_ask_again() {
        showScales(mic = MicAccess())
        compose.onNodeWithText("Settings").assertDoesNotExist()
        compose.runOnIdle { microphone.value = MicAccess(blocked = true) }
        compose.onNodeWithText("Settings").performClick()
        assertEquals(1, settingsOpened)
    }

    @Test
    fun scales_the_phones_yes_brings_the_staff_in_place_of_the_card() {
        showScales(mic = MicAccess())
        compose.change { microphone.value = MicAccess(granted = true) }
        compose.onNodeWithText("Can I listen?").assertDoesNotExist()
        compose.onNodeWithText("🪈 Start on G4").assertIsDisplayed()
        assertEquals(true, scaleOnScreen.last())
    }

    @Test
    fun scales_the_staff_is_on_screen_only_as_the_question() {
        showScales()
        compose.waitForIdle()
        assertEquals("on the question", true, scaleOnScreen.last())
        compose.change { scalesUi.value = scalesUiState(over = true) }
        assertEquals("the last note's green second shows the staff still", true, scaleOnScreen.last())
        compose.change { scalesUi.value = scalesUiState(over = true, summaryUp = true) }
        assertEquals("on the summary", false, scaleOnScreen.last())
        compose.change { scalesUi.value = scalesUiState() }
        assertEquals("a fresh round", true, scaleOnScreen.last())
        compose.change { state.value = grid() }
        assertEquals("on the grid", false, scaleOnScreen.last())
        compose.onNodeWithText("🪜 Scales").assertIsDisplayed()
    }

    @Test
    fun scales_the_staff_is_not_on_screen_under_the_microphone_card() {
        showScales(mic = MicAccess())
        compose.waitForIdle()
        assertEquals(false, scaleOnScreen.last())
    }

    @Test
    fun scales_the_staff_leaves_the_screen_when_the_tab_does() {
        var visible by mutableStateOf(true)
        state = mutableStateOf(asking().copy(game = NotesGame.SCALES))
        compose.setContent {
            LocaleProvider(Locale.ENGLISH) {
                if (visible) NotesContent(state.value, NotesActions(onScaleOnScreen = { scaleOnScreen += it }), scales = scalesUiState())
            }
        }
        compose.waitForIdle()
        assertEquals(true, scaleOnScreen.last())
        compose.change { visible = false }
        assertEquals("the tab was left", false, scaleOnScreen.last())
    }

    /** The scales game is no Find: the grid's hidden Find round is not asked here, and no staff of places stands. */
    @Test
    fun scales_is_never_finds_screen() {
        showScales()
        compose.onNodeWithContentDescription(staffDescription).assertDoesNotExist()
        compose.onNodeWithContentDescription("Hear it again").assertDoesNotExist()
        compose.onAllNodes(hasContentDescription("Streak", substring = true)).assertCountEquals(0)
        compose.onNodeWithContentDescription("Your scale").assertIsDisplayed()
    }

    /**
     * Every word whole at twice the text in a window of [width]: the line in each of its words, the scale's title and its
     * range (the longest of each) and the summary's headline, in every language of the app.
     */
    private fun assertTheScaleWordsAreWhole(width: Dp) {
        val key = ScaleKey.F_SHARP_MINOR
        val states = listOf(
            scalesUiState(key = key, mode = Mode.HARMONIC_MINOR, span = Span.TWO_OCTAVES),
            scalesUiState(key = key, mode = Mode.HARMONIC_MINOR, span = Span.TWO_OCTAVES, played = 3),
            scalesUiState(key = key, mode = Mode.HARMONIC_MINOR, span = Span.TWO_OCTAVES, played = 3, misses = 1),
            scalesUiState(key = key, mode = Mode.HARMONIC_MINOR, span = Span.TWO_OCTAVES, played = 3, misses = 2),
            scalesUiState(key = key, mode = Mode.HARMONIC_MINOR, span = Span.TWO_OCTAVES, over = true),
        )
        showScales(states.first(), Locale.ENGLISH, DpSize(width, 800.dp), fontScale = 2f)
        inEveryLanguage(this::speak) { _, resources ->
            // The words as the language says them: the line of each state (the note named as the language writes it), the longest title and
            // range, the four headlines, and G major's shorter pair.
            val lines = states.map { scaleLineIn(resources, it) }
            val tonic = KeyScale(key)
            val title = scaleTitle(resources, tonic, Mode.HARMONIC_MINOR)
            val range = scaleRangeWords(resources, tonic, Span.TWO_OCTAVES)
            val headlines = listOf(R.string.round_amazing, R.string.round_great, R.string.round_good, R.string.round_keep_going).map { resources.getString(it) }
            val shortTitle = scaleTitle(resources, KeyScale(ScaleKey.G_MAJOR))
            val shortRange = scaleRangeWords(resources, KeyScale(ScaleKey.G_MAJOR), Span.OCTAVE)
            states.zip(lines).forEachIndexed { index, (state, line) ->
                compose.change { scalesUi.value = state }
                assertWhole("the line $index at $width dp", compose.onNodeWithText(line, useUnmergedTree = true), textScale = 2f)
                if (state.round.revealed) return@forEachIndexed // the title is the fingering's place then
                if (state.round.line == ScaleLine.START) {
                    assertWhole("the title at $width dp", compose.onNodeWithText(title, useUnmergedTree = true), textScale = 2f)
                    assertWhole("the range at $width dp", compose.onNodeWithText(range, useUnmergedTree = true), textScale = 2f)
                }
            }
            // The shortest title has the width to grow, so it is the height that keeps it in the name's button: both words stand inside it.
            compose.change { scalesUi.value = scalesUiState() }
            val pill = compose.onNodeWithTag("scale_hero_pill", useUnmergedTree = true).getUnclippedBoundsInRoot()
            listOf(shortTitle, shortRange).forEach { word ->
                assertWhole("\"$word\" at $width dp", compose.onNodeWithText(word, useUnmergedTree = true), textScale = 2f)
                val box = compose.onNodeWithText(word, useUnmergedTree = true).getUnclippedBoundsInRoot()
                assertTrue("\"$word\" $box stands inside the name's button $pill", box.top >= pill.top && box.bottom <= pill.bottom + 0.5.dp)
            }
            listOf(15, 11, 7, 2).zip(headlines).forEach { (score, headline) ->
                compose.change { scalesUi.value = scalesUiState(key = key, over = true, summaryUp = true, firstTries = score) }
                assertWhole("the headline at $width dp", compose.onNodeWithText(headline, useUnmergedTree = true), textScale = 2f)
            }
            // The first state again, for the next language.
            compose.change { scalesUi.value = states.first() }
        }
    }

    @Test
    fun scales_every_word_whole_at_twice_the_text_at_360_in_every_language() = assertTheScaleWordsAreWhole(360.dp)

    @Test
    fun scales_every_word_whole_at_twice_the_text_on_a_411_dp_phone_in_every_language() = assertTheScaleWordsAreWhole(411.dp)

    /**
     * At the tab's minimum height, 411 x 602 dp, the card is 272 dp inside (352 until 2026-12-08, when the dots' row grew from 32 dp to 40
     * and the tray took a row of 72 dp under the headline, spec `2026-12-08-scales-bigger-staff-and-pick-tray-design.md`, "The dots" and
     * "The hero row upright"): the summary fits as it is, the trophy giving way, Again whole above the dots, the sticker clear of the
     * trophy by the 10 dp a star hangs over its corner, and nothing scrolls.
     */
    @Test
    fun scales_the_summary_fits_at_the_tab_minimum() {
        showScales(
            scalesUiState(over = true, summaryUp = true, firstTries = 12, progress = ScaleProgress(mapOf(KeyScale(ScaleKey.G_MAJOR) to 5))),
            size = DpSize(411.dp, 602.dp),
        )
        val sticker = tagged("scale_sticker")
        val trophy = tagged("trophy")
        val again = compose.onNodeWithText("Again").getUnclippedBoundsInRoot()
        val dots = compose.onNodeWithContentDescription("Round progress, 15 of 15 notes").getUnclippedBoundsInRoot()
        assertAgainIsWhole(again.height, "at 602 dp")
        assertTrue("the sticker $sticker is less than 10 dp under the trophy $trophy", sticker.top - trophy.bottom >= 10.dp - 0.5.dp)
        // Nothing can scroll: at exactly 602 dp the tab's own column may still hold its scroll, which has nowhere to go.
        compose.onAllNodes(hasScrollAction()).fetchSemanticsNodes().forEach { node ->
            val range = node.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange)
            assertEquals("a scroll that has room to go: $node", 0f, range?.maxValue?.invoke() ?: 0f, 0f)
        }
        assertTrue("the sticker $sticker runs into Again $again", sticker.bottom <= again.top)
        assertTrue("Again $again should end above the dots $dots", again.bottom <= dots.top)
        val inside = compose.onNodeWithTag("notes_stage").getBoundsInRoot().height - 2 * StagePadding
        assertTrue("the card is $inside inside at 602 dp, the 352 the others have less the dots' 8 dp and the tray's 72", abs((inside - 272.dp).value) <= 1.5f)
    }

    @Test
    fun scales_the_summary_fits_at_the_tab_minimum_in_every_language_at_twice_the_text() {
        showScales(
            scalesUiState(key = ScaleKey.F_SHARP_MINOR, mode = Mode.HARMONIC_MINOR, over = true, summaryUp = true, firstTries = 3),
            size = DpSize(360.dp, 602.dp), fontScale = 2f,
        )
        inEveryLanguage(this::speak) { _, resources ->
            val sticker = tagged("scale_sticker")
            val again = compose.onNodeWithText(resources.getString(R.string.play_again)).getUnclippedBoundsInRoot()
            assertAgainIsWhole(again.height, "at 602 dp and twice the text")
            assertTrue("the sticker $sticker runs into Again $again", sticker.bottom <= again.top)
            val label = scaleItemLabel(resources, KeyScale(ScaleKey.F_SHARP_MINOR))
            assertWhole("the sticker's key at twice the text", compose.onNodeWithText(label, useUnmergedTree = true), textScale = 2f)
        }
    }

    /**
     * The card is 314 dp inside on a 360 dp phone with no padding of its own (20 a side, a 3 dp outline), and the staff 320 dp wide
     * as its card: the keys of the game with four signs, two octaves, nine played, still show two notes beside the slot at 16 dp
     * (2026-12-08; four at 10 dp), 26.9 dp of the 314 to spare.
     */
    @Test
    fun scales_two_notes_still_show_in_the_card_of_a_360_dp_phone_under_four_signs() {
        val keys = listOf(ScaleKey.E_MAJOR, ScaleKey.A_FLAT_MAJOR, ScaleKey.F_MINOR)
        fun round(key: ScaleKey) = scalesUiState(key = key, mode = if (key.minor) Mode.NATURAL_MINOR else Mode.MAJOR, span = Span.TWO_OCTAVES, played = 9)
        showScales(round(keys.first()), size = DpSize(360.dp, 800.dp))
        keys.forEach { key ->
            compose.change { scalesUi.value = round(key) }
            assertEquals("$key: two of nine", 2, scaleDrawn().heads.size)
            assertEquals("$key: four signs", 4, scaleDrawn().keySigns.size)
        }
    }

    private fun showSticker(item: ScaleItem, progress: ScaleProgress) {
        compose.setContent {
            LocaleProvider(Locale.ENGLISH) {
                Box(Modifier.size(120.dp).background(FluteTheme.colors.card)) {
                    ScaleSticker(item, progress, 62.dp, 70.dp, modifier = Modifier.testTag("sticker"))
                }
            }
        }
    }

    private fun stickerDrawn(): ScaleStickerDrawn =
        compose.onNode(SemanticsMatcher.keyIsDefined(ScaleStickerDrawnKey)).fetchSemanticsNode().config[ScaleStickerDrawnKey]

    /**
     * A-flat is MIDI 68, which the app's own spelling writes as G-sharp: a key's sticker is the color of the letter the key is
     * named by, so A-flat major's is A's and F-sharp minor's F's, and its tint the pale one of that letter.
     */
    @Test
    fun scales_a_sticker_is_its_keys_letter_in_color_not_its_midis() {
        showSticker(KeyScale(ScaleKey.A_FLAT_MAJOR), ScaleProgress(mapOf(KeyScale(ScaleKey.A_FLAT_MAJOR) to 5)))
        val drawn = stickerDrawn()
        assertEquals(noteColor(Pitch(Letter.A, 0, 4)), drawn.letter)
        assertFalse("not G's", drawn.letter == noteColor(Pitch(Letter.G, 0, 4)))
        assertEquals(LightFluteColors.noteTints[Letter.A.ordinal], drawn.tint)
        assertEquals(1f, drawn.share, 0f)
        assertTrue(drawn.learned)
        compose.onNodeWithContentDescription("A♭ major, learned").assertExists()
        compose.onNodeWithText("A♭").assertExists()
    }

    @Test
    fun scales_a_sticker_is_filled_by_fifths_and_learned_at_five() {
        showSticker(KeyScale(ScaleKey.F_SHARP_MINOR), ScaleProgress(mapOf(KeyScale(ScaleKey.F_SHARP_MINOR) to 2)))
        val drawn = stickerDrawn()
        assertEquals(noteColor(Pitch(Letter.F, 1, 4)), drawn.letter)
        assertEquals(0.4f, drawn.share, 0.001f)
        assertFalse(drawn.learned)
    }

    /**
     * A chromatic scale's and a seventh's sticker (2026-12-04) is the color of the note on it, as written: C♯ is C's, B♭ is B's,
     * and its label is that note, named by its title.
     */
    @Test
    fun scales_a_chromatic_scales_and_a_sevenths_sticker_is_its_notes_letter_in_color() {
        var item by mutableStateOf<ScaleItem>(ChromaticScale.FROM_C_SHARP)
        val progress = ScaleProgress(mapOf(ChromaticScale.FROM_C_SHARP to 2, SeventhChord.DOMINANT_IN_B_FLAT to 5))
        compose.setContent { LocaleProvider(Locale.ENGLISH) { ScaleSticker(item, progress, 62.dp, 70.dp) } }
        assertEquals(noteColor(Pitch(Letter.C, 0, 4)), stickerDrawn().letter)
        assertEquals(0.4f, stickerDrawn().share, 0.001f)
        compose.onNodeWithText("C♯").assertExists()
        compose.onNodeWithContentDescription("Chromatic from C♯").assertExists()
        compose.runOnIdle { item = SeventhChord.DOMINANT_IN_B_FLAT }
        assertEquals(noteColor(Pitch(Letter.B, 0, 4)), stickerDrawn().letter)
        assertTrue(stickerDrawn().learned)
        compose.onNodeWithText("B♭").assertExists()
        compose.onNodeWithContentDescription("Seventh in B♭, learned").assertExists()
    }

    @Test
    fun scales_a_sticker_is_its_keys_letter_in_color_on_a_device() {
        needsDevice()
        showSticker(KeyScale(ScaleKey.A_FLAT_MAJOR), ScaleProgress(mapOf(KeyScale(ScaleKey.A_FLAT_MAJOR) to 5)))
        val image = compose.onNodeWithTag("sticker").captureToImage().toPixelMap()
        // Under the label, in the lower part of a full key: clear of the name, of the outline and of the shadow under it.
        val spot = image[image.width / 2, image.height * 4 / 5]
        assertTrue("A-flat major's sticker is A's color ${noteColor(Pitch(Letter.A, 0, 4))}: $spot", spot.isNear(noteColor(Pitch(Letter.A, 0, 4)), 0.08f))
    }

    @Test
    fun scales_a_sticker_is_named_by_its_title_and_learned_once_full() {
        val fSharpMinor = KeyScale(ScaleKey.F_SHARP_MINOR)
        var progress by mutableStateOf(ScaleProgress(mapOf(fSharpMinor to 4)))
        compose.setContent {
            LocaleProvider(Locale.ENGLISH) {
                ScaleSticker(fSharpMinor, progress, 62.dp, 70.dp)
            }
        }
        compose.onNodeWithContentDescription("F♯ minor").assertExists()
        compose.onNodeWithText("f♯").assertExists()
        compose.onNodeWithTag("key_star", useUnmergedTree = true).assertDoesNotExist()
        compose.runOnIdle { progress = ScaleProgress(mapOf(fSharpMinor to 5)) }
        compose.onNodeWithContentDescription("F♯ minor, learned").assertExists()
        compose.onNodeWithTag("key_star", useUnmergedTree = true).assertExists()
    }

    @Test
    fun scales_a_sticker_is_named_in_croatian() {
        compose.setContent {
            LocaleProvider(Locale.forLanguageTag("hr")) { ScaleSticker(KeyScale(ScaleKey.F_SHARP_MINOR), ScaleProgress.EMPTY, 62.dp, 70.dp) }
        }
        compose.onNodeWithContentDescription("fis-mol").assertExists()
        compose.onNodeWithText("fis").assertExists()
    }

    /** A key's label on its sticker, its name in a title in English, and its name in Croatian (the same in both places). */
    private data class KeyWords(val key: ScaleKey, val label: String, val titled: String, val croatian: String)

    private val keyWords = listOf(
        KeyWords(ScaleKey.C_MAJOR, "C", "C", "C"),
        KeyWords(ScaleKey.G_MAJOR, "G", "G", "G"),
        KeyWords(ScaleKey.D_MAJOR, "D", "D", "D"),
        KeyWords(ScaleKey.A_MAJOR, "A", "A", "A"),
        KeyWords(ScaleKey.E_MAJOR, "E", "E", "E"),
        KeyWords(ScaleKey.F_MAJOR, "F", "F", "F"),
        KeyWords(ScaleKey.B_FLAT_MAJOR, "B♭", "B♭", "B"),
        KeyWords(ScaleKey.E_FLAT_MAJOR, "E♭", "E♭", "Es"),
        KeyWords(ScaleKey.A_FLAT_MAJOR, "A♭", "A♭", "As"),
        KeyWords(ScaleKey.A_MINOR, "a", "A", "a"),
        KeyWords(ScaleKey.E_MINOR, "e", "E", "e"),
        KeyWords(ScaleKey.B_MINOR, "b", "B", "h"),
        KeyWords(ScaleKey.F_SHARP_MINOR, "f♯", "F♯", "fis"),
        KeyWords(ScaleKey.D_MINOR, "d", "D", "d"),
        KeyWords(ScaleKey.G_MINOR, "g", "G", "g"),
        KeyWords(ScaleKey.C_MINOR, "c", "C", "c"),
        KeyWords(ScaleKey.F_MINOR, "f", "F", "f"),
    )

    /**
     * Each of the seventeen keys by its name, its label (`scaleKeyLabel`) and its spoken title (`scaleKeyInTitle`, in `scaleTitle`)
     * in [locale]: both are worked out from the key's tonic, so a wrong name fails here, not in front of a child.
     */
    private fun assertEveryKeyIsNamed(locale: Locale) {
        assertEquals("a row for every key, in the keys' order", ScaleKey.entries, keyWords.map { it.key })
        var key by mutableStateOf(ScaleKey.C_MAJOR)
        compose.setContent { LocaleProvider(locale) { ScaleSticker(KeyScale(key), ScaleProgress.EMPTY, 62.dp, 70.dp) } }
        val croatian = locale.language == "hr"
        keyWords.forEach { words ->
            compose.change { key = words.key }
            val label = if (croatian) words.croatian else words.label
            val title = when {
                croatian -> words.croatian + if (words.key.minor) "-mol" else "-dur"
                else -> words.titled + if (words.key.minor) " minor" else " major"
            }
            compose.onNodeWithText(label).assertExists("${words.key}: its label is \"$label\"")
            compose.onNodeWithContentDescription(title).assertExists("${words.key}: it is named \"$title\"")
        }
    }

    @Test
    fun scales_every_key_has_its_label_and_its_title_in_english() = assertEveryKeyIsNamed(Locale.ENGLISH)

    @Test
    fun scales_every_key_has_its_label_and_its_title_in_croatian() = assertEveryKeyIsNamed(Locale.forLanguageTag("hr"))

    /**
     * The other languages' keys: each of the seventeen by the name of its tonic, which the language writes (`noteName`), a minor key's in
     * small letters, and its spoken title from the language's own title strings ("Sol major" / "Sol-Dur" by what the language says): the
     * words are worked out from the resources, not typed.
     */
    @Test
    fun scales_every_key_has_its_label_and_its_title_in_the_newer_languages() {
        var key by mutableStateOf(ScaleKey.C_MAJOR)
        compose.setContent { LocaleProvider(language) { ScaleSticker(KeyScale(key), ScaleProgress.EMPTY, 62.dp, 70.dp) } }
        inEveryLanguage(this::speak, NEWER_LOCALES) { _, resources ->
            ScaleKey.entries.forEach { each ->
                compose.change { key = each }
                val tonic = noteName(resources, each.tonic)
                val label = if (each.minor) tonic.lowercase(Locale.ROOT) else tonic
                val named = if (each.minor && resources.getBoolean(R.bool.scale_minor_small_in_title)) label else tonic
                val title = resources.getString(if (each.minor) R.string.scale_title_minor else R.string.scale_title_major, named)
                compose.onNodeWithText(label).assertExists("$each: its label is \"$label\"")
                compose.onNodeWithContentDescription(title).assertExists("$each: it is named \"$title\"")
            }
        }
    }

    /**
     * A sticker's color moves to where the progress now is, from where the round began: [start] fifths to [end]. The clock is
     * held, so the first frame is the start, the rise has not begun for 400 ms and takes 900, and after it the sticker stands at
     * the end. A shown note takes a fifth back, so the color also goes DOWN (`ScaleStickerDrawn.share`).
     */
    private fun assertTheStickersShareMoves(start: Int, end: Int) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            LocaleProvider(Locale.ENGLISH) {
                val gScale = KeyScale(ScaleKey.G_MAJOR)
                ScaleSticker(
                    gScale, ScaleProgress(mapOf(gScale to end)), 62.dp, 70.dp,
                    from = ScaleProgress(mapOf(gScale to start)),
                )
            }
        }
        compose.mainClock.advanceTimeByFrame()
        assertEquals("the first frame is where the round began", start / 5f, stickerDrawn().share, 0.001f)
        compose.mainClock.advanceTimeBy(800)
        val between = stickerDrawn().share
        assertTrue("at 800 ms it is on its way from ${start / 5f} to ${end / 5f}: $between", between > minOf(start, end) / 5f + 0.01f && between < maxOf(start, end) / 5f - 0.01f)
        compose.mainClock.advanceTimeBy(2_200)
        assertEquals("and it ends where the round took it", end / 5f, stickerDrawn().share, 0.001f)
    }

    @Test
    fun scales_the_stickers_fill_sinks_after_a_shown_note() = assertTheStickersShareMoves(start = 3, end = 2)

    @Test
    fun scales_the_stickers_fill_rises_after_a_round_with_no_shown_note() = assertTheStickersShareMoves(start = 2, end = 3)

    /**
     * The sticker's color rises as the summary opens, as a note's key does: it starts as full as the key was when the round
     * began and ends where the round took it. G major went from nothing to three fifths here: before the rise the key's lower
     * part is its pale tint, after it the letter's own color.
     */
    @Test
    fun scales_the_stickers_color_rises_from_where_the_round_began() {
        needsDevice()
        compose.mainClock.autoAdvance = false
        showScales(
            scalesUiState(over = true, summaryUp = true, progress = ScaleProgress(mapOf(KeyScale(ScaleKey.G_MAJOR) to 3)), startProgress = ScaleProgress.EMPTY),
        )
        compose.mainClock.advanceTimeByFrame()
        fun spot(): Color {
            val image = compose.onNodeWithTag("scale_sticker", useUnmergedTree = true).captureToImage().toPixelMap()
            // The lower quarter, left of the middle (the name stands in the middle).
            return image[image.width / 2 - image.width / 12, image.height - image.height / 4]
        }
        val before = spot()
        compose.mainClock.advanceTimeBy(3_000)
        val after = spot()
        val letter = noteColor(Pitch(Letter.G, 0, 4))
        assertFalse("before the rise the lower part of the sticker is not yet $letter: $before", before.isNear(letter, 0.06f))
        assertTrue("after the rise the lower part of the sticker is the letter's color $letter: $after", after.isNear(letter, 0.06f))
    }

    // ---- Scales (2026-12-03): Pick, the keys and Minor as (`ScalesPicker.kt`; the rows Play and How far went on 2026-12-04), and the
    // Pick button's beads ----

    private val englishKeyLabels get() = keyWords.map { it.label }
    private val croatianKeyLabels get() = keyWords.map { it.croatian }

    /** The row labels (Major, Minor, Minor as), then the chips and OK, as the picker words them. */
    private val englishRowWords = listOf("Major", "Minor", "Minor as")
    private val englishChipWords = listOf("natural", "harmonic", "melodic")
    private val croatianRowWords = listOf("Dur", "Mol", "Mol kao")
    private val croatianChipWords = listOf("prirodna", "harmonijska", "melodijska")

    /**
     * The picker's words in the language of [resources] (since 2026-12-17, four more languages), read from its own strings where a test
     * holds a fit in every language and so types none: the seventeen stickers' labels in Pick's order, the three row labels, the three chips,
     * the four tiles' words (emoji and word) and the same without the emoji, which a page's title and a sideways tile say, and the four
     * pictures' title.
     */
    private fun keyLabelsIn(resources: Resources) = ScaleKey.entries.map { scaleKeyLabel(resources, it) }
    private fun rowWordsIn(resources: Resources) = listOf(R.string.scale_row_major, R.string.scale_row_minor, R.string.scale_row_forms).map { resources.getString(it) }
    private fun chipWordsIn(resources: Resources) = listOf(R.string.scale_form_natural, R.string.scale_form_harmonic, R.string.scale_form_melodic).map { resources.getString(it) }
    private fun kindWordsIn(resources: Resources) = ScaleKind.entries.map { resources.getString(scaleKindRes(it)) }
    private fun pageTitlesIn(resources: Resources) = kindWordsIn(resources).map { emojiAndWords(it).second }
    private fun picturesTitleIn(resources: Resources) = emojiAndWords(resources.getString(R.string.scales_pick_title)).second

    /** Every key's scale chosen, each form, and the learned fifths of all: the fullest picker and the most that hangs over a key. */
    private val everyKey = ScaleChoice(ScaleItems.of(ScaleKind.SCALE).toSet(), ScaleChoice.FORMS.toSet())
    private val everyKeyLearned = ScaleProgress(ScaleItems.of(ScaleKind.SCALE).associateWith { ScaleProgress.LEARNED_AT })

    /**
     * Opens Pick, on its four pictures since 2026-12-04, by the Pick button named [name], and lets a double tap's time pass: a level of
     * Pick takes no touch for that long after it comes up.
     */
    private fun openScalesPicker(name: String = "Choose scales") {
        compose.onNodeWithContentDescription(name).performClick()
        letPickSettle()
    }

    /** Opens Pick and then the page of [kind] from its tile, and lets the page stand a double tap's time. */
    private fun openScalesPage(kind: ScaleKind, name: String = "Choose scales") {
        openScalesPicker(name)
        compose.onNodeWithTag(tileTag(kind)).performClick()
        letPickSettle()
    }

    /** A level of Pick that came up (a page, or the four pictures) takes no touch for a double tap's time: a test that taps it lets that pass. */
    private fun letPickSettle() = compose.mainClock.advanceTimeBy(doubleTapMillis + 100)

    /** OK on a level of Pick, [ok] in the screen's language, and the double tap's time after it, for the level that comes up. */
    private fun pressPickOk(ok: String = "OK") {
        compose.onNodeWithText(ok).performClick()
        letPickSettle()
    }

    private fun tileTag(kind: ScaleKind) = "scale_tile_${kind.name}"

    private fun stickerTag(item: ScaleItem) = "scale_sticker_${item.kind.name}_${item.storedName}"

    /** What `scalesUiState` makes of a choice of [keys]' scales alone: the default's form. */
    private fun choiceOf(vararg keys: ScaleKey) = ScaleChoice.DEFAULT.copy(items = keys.mapTo(mutableSetOf(), ::KeyScale))

    private fun wordBounds(word: String): DpRect = compose.onNodeWithText(word).getBoundsInRoot()

    /**
     * The picker as the drawing has it: the nine majors and the eight minors in two labeled rows (the label beside the stickers,
     * the stickers wrapping under each other), then the labeled row of chips Minor as, then OK, in this order down the card; every
     * word of [locale] there. [rows] are the three labels, [chips] the three chip words, [labels] the seventeen stickers' names.
     */
    private fun assertThePickerHasItsRows(locale: Locale, pick: String, title: String, ok: String, rows: List<String>, chips: List<String>, labels: List<String>) {
        showScales(locale = locale)
        thePickerHasItsRows(locale, pick, title, ok, rows, chips, labels)
    }

    private fun thePickerHasItsRows(locale: Locale, pick: String, title: String, ok: String, rows: List<String>, chips: List<String>, labels: List<String>) {
        openScalesPage(ScaleKind.SCALE, pick)
        compose.onNodeWithText(title).assertIsDisplayed()
        (rows + chips + labels + ok).forEach { compose.onNodeWithText(it).assertIsDisplayed() }
        val major = wordBounds(rows[0])
        val minor = wordBounds(rows[1])
        val majors = labels.take(9).map(::wordBounds)
        val minors = labels.drop(9).map(::wordBounds)
        val forms = chips.map(::wordBounds)
        val label = rows.map(::wordBounds)
        val column = label.map { it.left }
        assertTrue("the labels stand in one column: $column", column.max() - column.min() <= 0.5.dp)
        fun beside(what: String, label: DpRect, items: List<DpRect>) {
            items.forEach { assertTrue("$what: $it starts at or after the label's end ${label.right}", it.left >= label.right) }
            val top = items.minOf { it.top }
            val bottom = items.maxOf { it.bottom }
            val middle = (label.top + label.bottom) / 2
            assertTrue("$what: the label's middle $middle is level with its row, ${top}..$bottom", middle in top..bottom)
        }
        beside("Major", major, majors)
        beside("Minor", minor, minors)
        beside(rows[2], label[2], forms)
        // The stickers wrap in rows under one another, never one long line.
        assertTrue("the majors wrap into more than one line: ${majors.map { it.top }.distinct()}", majors.map { it.top }.distinct().size >= 2)
        assertTrue("the minors wrap too", minors.map { it.top }.distinct().size >= 2)
        val blocks = listOf(majors, minors, forms)
        blocks.zipWithNext().forEachIndexed { index, (above, under) ->
            assertTrue("block $index ends at ${above.maxOf { it.bottom }}, over the next, which starts at ${under.minOf { it.top }}", above.maxOf { it.bottom } <= under.minOf { it.top })
        }
        assertTrue("OK stands last", forms.maxOf { it.bottom } <= wordBounds(ok).top)
        // The rows Play and How far are gone (2026-12-04), with their words.
        val gone = when (locale.language) {
            "hr" -> listOf("Sviraj", "Koliko daleko", "🪜 Ljestvica", "🔺 Akord", "jedna oktava", "duodecima", "dvije oktave")
            "en" -> listOf("Play", "How far", "🪜 Scale", "🔺 Arpeggio", "one octave", "a twelfth", "two octaves")
            else -> emptyList() // the rows' old words were never written in the newer languages
        }
        // The spans' words are the rows' that went, in any language.
        val spans = Span.entries.map { resourcesIn(locale).getString(spanRes(it)) }
        (gone + spans).forEach { compose.onNodeWithText(it).assertDoesNotExist() }
        // Pick is closed again for the next language: OK on the page goes to the four pictures, and OK there closes Pick.
        pressPickOk(ok)
        pressPickOk(ok)
    }

    @Test
    fun scales_pick_shows_nine_majors_eight_minors_and_the_forms() = assertThePickerHasItsRows(
        Locale.ENGLISH, "Choose scales", "Scales", "OK", englishRowWords, englishChipWords, englishKeyLabels,
    )

    @Test
    fun scales_pick_shows_nine_majors_eight_minors_and_the_forms_in_croatian() = assertThePickerHasItsRows(
        Locale.forLanguageTag("hr"), "Odaberi ljestvice", "Ljestvice", "U redu", croatianRowWords, croatianChipWords, croatianKeyLabels,
    )

    /** The newer languages' picker, every word read from the language's own strings. */
    @Test
    fun scales_pick_shows_nine_majors_eight_minors_and_the_forms_in_the_newer_languages() {
        showScales()
        inEveryLanguage(this::speak, NEWER_LOCALES, this::closePickAfterAMiss) { locale, resources ->
            thePickerHasItsRows(
                locale, resources.getString(R.string.choose_scales), pageTitlesIn(resources)[0],
                resources.getString(R.string.choose_notes_done), rowWordsIn(resources), chipWordsIn(resources), keyLabelsIn(resources),
            )
        }
    }

    /** The picker names the keys as the child's book does: B for B-flat, Es, As, h for B minor, fis; no flat or sharp sign. */
    @Test
    fun scales_pick_names_the_keys_the_croatian_way() {
        showScales(locale = Locale.forLanguageTag("hr"))
        openScalesPage(ScaleKind.SCALE, "Odaberi ljestvice")
        listOf("B", "Es", "As", "h", "fis").forEach { compose.onNodeWithText(it).assertIsDisplayed() }
        compose.onNodeWithText("B♭").assertDoesNotExist()
        compose.onNodeWithText("f♯").assertDoesNotExist()
    }

    // ---- Pick's four pictures and their pages (2026-12-04, spec `2026-12-04-scales-lighter-pick-design.md`, "Pick"): Pick opens on
    // four tiles, each with the beads of what is chosen in it; a tile opens a page of that kind's stickers and nothing else ----

    private val kindWords = listOf("🪜 Scales", "🔺 Arpeggios", "🌈 Chromatic", "🔻 Sevenths")
    private val croatianKindWords = listOf("🪜 Ljestvice", "🔺 Akordi", "🌈 Kromatske", "🔻 Septakordi")

    /** A page's title in the hero row: its tile's word, the emoji drawn as a picture before it. */
    private val pageTitles = listOf("Scales", "Arpeggios", "Chromatic", "Sevenths")
    private val croatianPageTitles = listOf("Ljestvice", "Akordi", "Kromatske", "Septakordi")

    /** The four pictures' title in the hero row, its 🎒 drawn as a picture before it. */
    private val picturesTitle = "What shall we play?"

    /** Every thing chosen and learned: the fullest page and the most that hangs over a sticker. */
    private val everything = ScaleChoice(ScaleItems.ALL.toSet(), ScaleChoice.FORMS.toSet())
    private val everythingLearned = ScaleProgress(ScaleItems.ALL.associateWith { ScaleProgress.LEARNED_AT })

    /** The labels on [kind]'s tile's beads ([ScaleTileBeadsKey]). */
    private fun tileBeads(kind: ScaleKind): List<String> =
        compose.onNodeWithTag(tileTag(kind)).fetchSemanticsNode().config[ScaleTileBeadsKey]

    private fun stickerCount(): Int = compose.onAllNodes(SemanticsMatcher.keyIsDefined(ScaleStickerDrawnKey)).fetchSemanticsNodes().size

    @Test
    fun scales_pick_opens_on_the_four_pictures() {
        showScales()
        openScalesPicker()
        compose.onNodeWithText(picturesTitle).assertIsDisplayed()
        compose.onNodeWithText("Which notes?").assertDoesNotExist()
        ScaleKind.entries.zip(kindWords).forEach { (kind, word) ->
            compose.onNodeWithTag(tileTag(kind)).assertIsDisplayed().assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            compose.onNodeWithText(word, useUnmergedTree = true).assertIsDisplayed()
        }
        // No sticker and no row of a page: a tile opens those.
        assertEquals("no sticker on the four pictures", 0, stickerCount())
        ScaleItems.ALL.forEach { compose.onNodeWithTag(stickerTag(it)).assertDoesNotExist() }
        listOf("Major", "Minor", "Minor as", "natural").forEach { compose.onNodeWithText(it).assertDoesNotExist() }
        // The row is the title alone, as the notes picker's is: Pick hides, and no dots stand under the card (the drawing has none).
        compose.onNodeWithContentDescription("Choose scales").assertDoesNotExist()
        compose.onAllNodes(hasContentDescription("Round progress", substring = true)).assertCountEquals(0)
        compose.onNodeWithContentDescription("Your scale").assertDoesNotExist()
        compose.onNodeWithContentDescription(backToGame).assertIsDisplayed()
        compose.onNodeWithText("OK").assertIsDisplayed()
    }

    @Test
    fun scales_pick_opens_on_the_four_pictures_in_croatian() {
        showScales(locale = Locale.forLanguageTag("hr"))
        openScalesPicker("Odaberi ljestvice")
        compose.onNodeWithText("Što sviramo?").assertIsDisplayed()
        croatianKindWords.forEach { compose.onNodeWithText(it, useUnmergedTree = true).assertIsDisplayed() }
        compose.onNodeWithText("Koje note?").assertDoesNotExist()
    }

    @Test
    fun scales_pick_opens_on_the_four_pictures_in_the_newer_languages() {
        showScales()
        inEveryLanguage(this::speak, NEWER_LOCALES, this::closePickAfterAMiss) { _, resources ->
            openScalesPicker(resources.getString(R.string.choose_scales))
            compose.onNodeWithText(picturesTitleIn(resources)).assertIsDisplayed()
            kindWordsIn(resources).forEach { compose.onNodeWithText(it, useUnmergedTree = true).assertIsDisplayed() }
            compose.onNodeWithText(resources.getString(R.string.choose_notes_title)).assertDoesNotExist()
            pressPickOk(resources.getString(R.string.choose_notes_done))
        }
    }

    /**
     * A tile shows what is chosen in it as beads, its things' labels in its page's order, as many as the tile holds, the last of them the
     * plain "…" bead when more are chosen; one empty dashed bead when nothing is. For a screen reader it is a button named by its word and the spoken names of
     * what is chosen in it, no count ("Arpeggios: G major arpeggio"), its word alone when nothing is.
     */
    @Test
    fun scales_a_tile_shows_what_is_chosen_in_it() {
        val scales = listOf(ScaleKey.G_MAJOR, ScaleKey.D_MAJOR, ScaleKey.A_MAJOR, ScaleKey.E_MAJOR, ScaleKey.F_MAJOR, ScaleKey.A_MINOR, ScaleKey.E_MINOR)
        val choice = ScaleChoice(
            scales.map(::KeyScale).toSet() + KeyArpeggio(ScaleKey.G_MAJOR) + KeyArpeggio(ScaleKey.E_MINOR) + ChromaticScale.FROM_C_SHARP,
            setOf(Mode.NATURAL_MINOR),
        )
        showScales(scalesUiState(choice = choice))
        openScalesPicker()
        val inOrder = listOf("G", "D", "A", "E", "F", "a", "e")
        val shown = tileBeads(ScaleKind.SCALE)
        assertEquals("more than the tile holds end in the plain bead: $shown", "…", shown.last())
        assertTrue("a few beads before it: $shown", shown.size >= 3)
        assertEquals("the first in the page's order", inOrder.take(shown.size - 1), shown.dropLast(1))
        assertEquals(listOf("G", "e"), tileBeads(ScaleKind.ARPEGGIO))
        assertEquals(listOf("C♯"), tileBeads(ScaleKind.CHROMATIC))
        assertEquals("nothing chosen: no label", emptyList<String>(), tileBeads(ScaleKind.SEVENTH))
        compose.onNode(hasAnyAncestor(hasTestTag(tileTag(ScaleKind.SEVENTH))) and hasTestTag("scale_tile_empty_bead"), useUnmergedTree = true).assertExists()
        compose.onNode(hasAnyAncestor(hasTestTag(tileTag(ScaleKind.ARPEGGIO))) and hasTestTag("scale_tile_empty_bead"), useUnmergedTree = true).assertDoesNotExist()
        // The word and the beads' letters are hidden from a screen reader, which hears the tile's name.
        val texts = compose.onAllNodes(hasAnyAncestor(hasTestTag(tileTag(ScaleKind.SCALE))) and hasText("", substring = true), useUnmergedTree = true).fetchSemanticsNodes()
        assertTrue("the word and the beads: ${texts.size}", texts.size >= 4)
        texts.forEach { assertTrue("${it.config.getOrNull(SemanticsProperties.Text)} is hidden", SemanticsProperties.HideFromAccessibility in it.config) }
        fun named(kind: ScaleKind) = compose.onNodeWithTag(tileTag(kind)).fetchSemanticsNode().config.getOrNull(ContentDescription)
        assertEquals(listOf("Arpeggios: G major arpeggio, E minor arpeggio"), named(ScaleKind.ARPEGGIO))
        assertEquals(listOf("Chromatic: Chromatic from C♯"), named(ScaleKind.CHROMATIC))
        assertEquals(listOf("Sevenths"), named(ScaleKind.SEVENTH))
        assertEquals(listOf("Scales: G major, D major, A major, E major, F major, A minor, E minor"), named(ScaleKind.SCALE))
    }

    @Test
    fun scales_a_tile_is_named_in_croatian() {
        val choice = ScaleChoice(setOf(KeyArpeggio(ScaleKey.F_SHARP_MINOR), SeventhChord.DIMINISHED_FROM_E_FLAT), setOf(Mode.NATURAL_MINOR))
        showScales(scalesUiState(choice = choice), Locale.forLanguageTag("hr"))
        openScalesPicker("Odaberi ljestvice")
        fun named(kind: ScaleKind) = compose.onNodeWithTag(tileTag(kind)).fetchSemanticsNode().config.getOrNull(ContentDescription)
        assertEquals(listOf("Akordi: fis-mol, akord"), named(ScaleKind.ARPEGGIO))
        assertEquals(listOf("Septakordi: Septakord od es"), named(ScaleKind.SEVENTH))
        assertEquals(listOf("Ljestvice"), named(ScaleKind.SCALE))
        assertEquals(listOf("fis"), tileBeads(ScaleKind.ARPEGGIO))
        assertEquals(listOf("Es"), tileBeads(ScaleKind.SEVENTH))
    }

    /** A tile with exactly as many things as it holds shows them all and no plain bead. */
    @Test
    fun scales_a_tile_that_holds_all_its_things_shows_no_plain_bead() {
        showScales(scalesUiState(choice = ScaleChoice(ChromaticScale.entries.toSet(), setOf(Mode.NATURAL_MINOR))), size = DpSize(411.dp, 800.dp))
        openScalesPicker()
        assertEquals(listOf("G", "D", "C♯", "F"), tileBeads(ScaleKind.CHROMATIC))
    }

    /** A tile opens its page: the title is its word, its stickers and nothing else, and the row Minor as only on the scales' page. */
    private fun assertATileOpensItsPage(locale: Locale, pick: String, titles: List<String>, formsRow: String) {
        showScales(scalesUiState(choice = everything), locale)
        aTileOpensItsPage(pick, titles, formsRow, if (locale.language == "hr") "U redu" else "OK", if (locale.language == "hr") "Natrag na igru" else backToGame)
    }

    private fun aTileOpensItsPage(pick: String, titles: List<String>, formsRow: String, ok: String, backToTheGame: String) {
        ScaleKind.entries.forEachIndexed { index, kind ->
            openScalesPage(kind, pick)
            compose.onNodeWithText(titles[index]).assertIsDisplayed()
            ScaleItems.of(kind).forEach { compose.onNodeWithTag(stickerTag(it)).assertIsDisplayed() }
            (ScaleItems.ALL - ScaleItems.of(kind).toSet()).forEach { compose.onNodeWithTag(stickerTag(it)).assertDoesNotExist() }
            assertEquals("$kind: a sticker for each of its things", ScaleItems.of(kind).size, stickerCount())
            ScaleKind.entries.forEach { compose.onNodeWithTag(tileTag(it)).assertDoesNotExist() }
            if (kind == ScaleKind.SCALE) compose.onNodeWithText(formsRow).assertIsDisplayed() else compose.onNodeWithText(formsRow).assertDoesNotExist()
            // Back to the four pictures for the next tile.
            pressPickOk(ok)
            compose.onNodeWithText(titles[index]).assertDoesNotExist()
            compose.onNodeWithContentDescription(backToTheGame).performClick()
            compose.waitForIdle()
        }
    }

    @Test
    fun scales_a_tile_opens_its_page() = assertATileOpensItsPage(Locale.ENGLISH, "Choose scales", pageTitles, "Minor as")

    @Test
    fun scales_a_tile_opens_its_page_in_croatian() = assertATileOpensItsPage(Locale.forLanguageTag("hr"), "Odaberi ljestvice", croatianPageTitles, "Mol kao")

    @Test
    fun scales_a_tile_opens_its_page_in_the_newer_languages() {
        showScales(scalesUiState(choice = everything))
        inEveryLanguage(this::speak, NEWER_LOCALES, this::closePickAfterAMiss) { locale, resources ->
            aTileOpensItsPage(
                resources.getString(R.string.choose_scales), pageTitlesIn(resources), resources.getString(R.string.scale_row_forms),
                resources.getString(R.string.choose_notes_done), resources.getString(R.string.back_to_game),
            )
        }
    }

    /** The short pages' lines stand under their labels: the chromatic scales under "Start on", the sevenths under their two. */
    @Test
    fun scales_the_short_pages_labels_stand_over_their_lines() {
        showScales(scalesUiState(choice = everything))
        openScalesPage(ScaleKind.CHROMATIC)
        val startOn = wordBounds("Start on")
        ChromaticScale.entries.map { compose.onNodeWithTag(stickerTag(it)).getBoundsInRoot() }.forEach {
            assertTrue("$it stands under \"Start on\" $startOn", it.top >= startOn.bottom)
        }
        compose.onNodeWithText("Start on").assert(SemanticsMatcher("a label, not a button") { SemanticsProperties.Role !in it.config && SemanticsActions.OnClick !in it.config })
        pressPickOk()
        compose.onNodeWithTag(tileTag(ScaleKind.SEVENTH)).performClick()
        letPickSettle()
        val dominant = wordBounds("Dominant, in")
        val diminished = wordBounds("Diminished, start on")
        val dominants = SeventhChord.entries.filter { it.shape == Shape.DOMINANT_SEVENTH }.map { compose.onNodeWithTag(stickerTag(it)).getBoundsInRoot() }
        val diminishedOne = compose.onNodeWithTag(stickerTag(SeventhChord.DIMINISHED_FROM_E_FLAT)).getBoundsInRoot()
        assertEquals("one line of three", 1, dominants.map { it.top }.distinct().size)
        dominants.forEach { assertTrue("$it stands between its label and the next", it.top >= dominant.bottom && it.bottom <= diminished.top) }
        assertTrue("E♭ stands under its label", diminishedOne.top >= diminished.bottom)
        assertTrue("the labels start where their lines do", abs((dominant.left - dominants.minOf { it.left }).value) <= 1f)
    }

    @Test
    fun scales_a_sticker_switches_a_thing() {
        showScales()
        openScalesPage(ScaleKind.ARPEGGIO)
        compose.onNodeWithTag(stickerTag(KeyArpeggio(ScaleKey.G_MAJOR))).performClick()
        pressPickOk()
        compose.onNodeWithTag(tileTag(ScaleKind.CHROMATIC)).performClick()
        letPickSettle()
        compose.onNodeWithTag(stickerTag(ChromaticScale.FROM_C_SHARP)).performClick()
        pressPickOk()
        compose.onNodeWithTag(tileTag(ScaleKind.SEVENTH)).performClick()
        letPickSettle()
        compose.onNodeWithTag(stickerTag(SeventhChord.DIMINISHED_FROM_E_FLAT)).performClick()
        assertEquals(listOf(KeyArpeggio(ScaleKey.G_MAJOR), ChromaticScale.FROM_C_SHARP, SeventhChord.DIMINISHED_FROM_E_FLAT), scaleItemsToggled)
        assertTrue("a tap in Pick closes nothing", closed.isEmpty())
    }

    /** A sticker of a page is read by its thing's spoken name: an arpeggio's says so, on or off, and "learned" once full. */
    @Test
    fun scales_a_pages_stickers_are_named_by_their_spoken_names() {
        val choice = ScaleChoice(setOf(KeyArpeggio(ScaleKey.D_MAJOR), KeyScale(ScaleKey.G_MAJOR)), setOf(Mode.NATURAL_MINOR))
        showScales(scalesUiState(choice = choice, progress = ScaleProgress(mapOf(KeyArpeggio(ScaleKey.D_MAJOR) to ScaleProgress.LEARNED_AT))))
        openScalesPage(ScaleKind.ARPEGGIO)
        compose.onNodeWithContentDescription("D major arpeggio, learned").assertIsOn()
        compose.onNodeWithContentDescription("G major arpeggio").assertIsOff()
        compose.onNodeWithContentDescription("G major").assertDoesNotExist()
        compose.onNodeWithTag(stickerTag(KeyArpeggio(ScaleKey.D_MAJOR))).assertIsOn()
        compose.onNodeWithTag(stickerTag(KeyArpeggio(ScaleKey.G_MAJOR))).assertIsOff()
    }

    /** The last thing chosen does not switch off (the domain's rule): here, a page whose kind has nothing chosen shows every sticker off. */
    @Test
    fun scales_a_page_with_nothing_chosen_shows_every_sticker_off() {
        showScales(scalesUiState(choice = ScaleChoice.DEFAULT))
        listOf(ScaleKind.ARPEGGIO, ScaleKind.CHROMATIC, ScaleKind.SEVENTH).forEach { kind ->
            openScalesPage(kind)
            ScaleItems.of(kind).forEach { compose.onNodeWithTag(stickerTag(it)).assertIsOff() }
            assertEquals("$kind: no sticker is on", 0, stickerCount())
            pressPickOk()
            pressPickOk()
        }
        openScalesPage(ScaleKind.SCALE)
        compose.onNodeWithTag(stickerTag(KeyScale(ScaleKey.G_MAJOR))).assertIsOn()
        assertEquals(1, stickerCount())
    }

    @Test
    fun scales_ok_on_a_page_goes_back_to_the_four_pictures() {
        showScales()
        openScalesPage(ScaleKind.CHROMATIC)
        compose.onNodeWithText("Chromatic").assertIsDisplayed()
        compose.onNodeWithText("OK").performClick()
        compose.waitForIdle()
        compose.onNodeWithText(picturesTitle).assertIsDisplayed()
        compose.onNodeWithTag(tileTag(ScaleKind.CHROMATIC)).assertIsDisplayed()
        compose.onNodeWithText("Chromatic").assertDoesNotExist()
        compose.onNodeWithContentDescription("Your scale").assertDoesNotExist()
        assertTrue(closed.isEmpty())
    }

    @Test
    fun scales_the_back_key_on_a_page_goes_back_to_the_four_pictures_too() {
        showScales()
        openScalesPage(ScaleKind.SEVENTH)
        compose.onNodeWithContentDescription("Back to the pictures").performClick()
        compose.waitForIdle()
        compose.onNodeWithText(picturesTitle).assertIsDisplayed()
        compose.onNodeWithText("Sevenths").assertDoesNotExist()
        assertEquals("the key goes to the four pictures, not to the grid", emptyList<String>(), closed)
        // And on the four pictures it closes Pick.
        compose.onNodeWithContentDescription(backToGame).performClick()
        compose.waitForIdle()
        compose.onNodeWithText(picturesTitle).assertDoesNotExist()
        compose.onNodeWithContentDescription("Your scale").assertIsDisplayed()
        assertEquals(emptyList<String>(), closed)
    }

    @Test
    fun scales_the_phones_back_on_a_page_goes_back_to_the_four_pictures_too() {
        showScales()
        openScalesPage(ScaleKind.ARPEGGIO)
        back.press(compose)
        compose.onNodeWithText(picturesTitle).assertIsDisplayed()
        compose.onNodeWithText("Arpeggios").assertDoesNotExist()
        assertEquals(emptyList<String>(), closed)
        back.press(compose)
        compose.onNodeWithText(picturesTitle).assertDoesNotExist()
        compose.onNodeWithContentDescription("Your scale").assertIsDisplayed()
        assertEquals("the phone's Back closed Pick, not the game", emptyList<String>(), closed)
        back.press(compose)
        assertEquals("and then it is the game's", listOf("back_button"), closed)
    }

    @Test
    fun scales_ok_on_the_four_pictures_closes_pick() {
        showScales()
        openScalesPicker()
        compose.onNodeWithText("OK").performClick()
        compose.waitForIdle()
        compose.onNodeWithText(picturesTitle).assertDoesNotExist()
        compose.onNodeWithContentDescription("Your scale").assertIsDisplayed()
        compose.onNodeWithContentDescription("Choose scales").assertIsDisplayed()
        assertTrue(closed.isEmpty())
    }

    @Test
    fun scales_pick_opens_on_the_four_pictures_again_after_a_page_was_open() {
        showScales(scalesUiState(over = true, summaryUp = true))
        openScalesPage(ScaleKind.SEVENTH)
        pressPickOk()
        pressPickOk()
        compose.onNodeWithText("🏆 Amazing!").assertIsDisplayed()
        openScalesPicker()
        compose.onNodeWithText(picturesTitle).assertIsDisplayed()
        compose.onNodeWithText("Sevenths").assertDoesNotExist()
        ScaleKind.entries.forEach { compose.onNodeWithTag(tileTag(it)).assertIsDisplayed() }
    }

    @Test
    fun scales_a_turn_of_the_phone_keeps_the_page() {
        val restoration = StateRestorationTester(compose)
        showScales(scalesUiState(choice = everything), restoration = restoration)
        openScalesPage(ScaleKind.SEVENTH)
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Sevenths").assertIsDisplayed()
        SeventhChord.entries.forEach { compose.onNodeWithTag(stickerTag(it)).assertIsDisplayed() }
        // The test's restoring builds the screen anew, which a turn of the phone does not (the app keeps its activity), so the page
        // has just come up again: its double tap's time passes first.
        letPickSettle()
        compose.onNodeWithText("OK").performClick()
        compose.onNodeWithText(picturesTitle).assertIsDisplayed()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText(picturesTitle).assertIsDisplayed()
    }

    // ---- A level of Pick takes no touch for a double tap's time after it comes up (2026-12-04, as the grid of games): the second tap of
    // a double tap on a tile, or on a page's OK, must switch nothing the child did not tap ----

    private fun centerOf(node: SemanticsNodeInteraction): Offset = node.fetchSemanticsNode().boundsInRoot.center

    /**
     * A double tap on the Scales tile: its first tap opens the page and its second lands where a sticker now stands, which switches
     * nothing; nor does a tap on another sticker, a chip or OK while the page is that new. Once the page has stood a double tap's time,
     * the same sticker switches.
     */
    @Test
    fun scales_a_page_takes_no_touch_for_a_double_tap_after_its_tile_opened_it() {
        showScales(scalesUiState(), size = DpSize(360.dp, 602.dp))
        compose.mainClock.autoAdvance = false
        openScalesPicker()
        val tile = centerOf(compose.onNodeWithTag(tileTag(ScaleKind.SCALE)))
        tapAt(tile) // the page comes up
        compose.onNodeWithText("Scales").assertIsDisplayed()
        val under = ScaleItems.of(ScaleKind.SCALE).firstOrNull { compose.onNodeWithTag(stickerTag(it)).fetchSemanticsNode().boundsInRoot.contains(tile) }
        assertTrue("a sticker stands where the tile was: the double tap would reach it", under != null)
        tapAt(tile) // the second tap of the double
        val c = centerOf(compose.onNodeWithTag(stickerTag(KeyScale(ScaleKey.C_MAJOR))))
        tapAt(c)
        tapAt(centerOf(compose.onNodeWithText("harmonic")))
        tapAt(centerOf(compose.onNodeWithText("OK")))
        assertEquals("nothing switched while the page was new", emptyList<ScaleItem>(), scaleItemsToggled)
        assertEquals(emptyList<Mode>(), scaleFormsToggled)
        compose.onNodeWithText("Scales").assertIsDisplayed()
        compose.mainClock.advanceTimeBy(doubleTapMillis + 100)
        tapAt(c)
        assertEquals("after the wait the sticker switches its thing", listOf(KeyScale(ScaleKey.C_MAJOR)), scaleItemsToggled)
    }

    /**
     * Tap, tap on a page's OK: the first goes back to the four pictures and the second, on the pictures' OK at the same place, closes
     * nothing; a tile opens nothing either while the pictures are that new. After a double tap's time the tile opens its page.
     */
    @Test
    fun scales_the_four_pictures_take_no_touch_for_a_double_tap_after_a_page() {
        showScales()
        compose.mainClock.autoAdvance = false
        openScalesPage(ScaleKind.ARPEGGIO)
        val ok = centerOf(compose.onNodeWithText("OK"))
        tapAt(ok) // back to the four pictures
        compose.onNodeWithText(picturesTitle).assertIsDisplayed()
        tapAt(ok) // the second tap of the double, on the pictures' OK
        compose.onNodeWithText(picturesTitle).assertIsDisplayed()
        compose.onNodeWithContentDescription("Your scale").assertDoesNotExist()
        val chromatic = centerOf(compose.onNodeWithTag(tileTag(ScaleKind.CHROMATIC)))
        tapAt(chromatic)
        compose.onNodeWithText("Chromatic").assertDoesNotExist()
        compose.mainClock.advanceTimeBy(doubleTapMillis + 100)
        tapAt(chromatic)
        compose.onNodeWithText("Chromatic").assertIsDisplayed()
    }

    /** The four pictures take no touch either as Pick opens; and once they have stood the wait, OK closes Pick. */
    @Test
    fun scales_the_four_pictures_take_no_touch_for_a_double_tap_as_pick_opens() {
        showScales()
        compose.mainClock.autoAdvance = false
        tapAt(centerOf(compose.onNodeWithContentDescription("Choose scales")))
        compose.onNodeWithText(picturesTitle).assertIsDisplayed()
        tapAt(centerOf(compose.onNodeWithTag(tileTag(ScaleKind.SEVENTH))))
        compose.onNodeWithText("Sevenths").assertDoesNotExist()
        tapAt(centerOf(compose.onNodeWithText("OK")))
        compose.onNodeWithText(picturesTitle).assertIsDisplayed()
        compose.mainClock.advanceTimeBy(doubleTapMillis + 100)
        tapAt(centerOf(compose.onNodeWithText("OK")))
        compose.onNodeWithText(picturesTitle).assertDoesNotExist()
        compose.onNodeWithContentDescription("Your scale").assertIsDisplayed()
    }

    /** The ⬅️ and the phone's Back are not held back: they stand outside the card, and a way back is never a tap the child did not mean. */
    @Test
    fun scales_the_back_key_and_the_phones_back_are_not_held_back_on_a_new_level() {
        showScales()
        compose.mainClock.autoAdvance = false
        openScalesPicker()
        tapAt(centerOf(compose.onNodeWithTag(tileTag(ScaleKind.SCALE)))) // the page comes up
        tapAt(centerOf(compose.onNodeWithContentDescription("Back to the pictures"))) // at once
        compose.onNodeWithText(picturesTitle).assertIsDisplayed()
        back.press(compose) // at once, on the pictures just come back
        repeat(tapFrames) { compose.mainClock.advanceTimeByFrame() }
        compose.onNodeWithText(picturesTitle).assertDoesNotExist()
        compose.onNodeWithContentDescription("Your scale").assertIsDisplayed()
    }

    /**
     * On a page the ⬅️ goes back to the four pictures, and a screen reader hears so (2026-12-04): "Back to the pictures" / "Natrag na
     * slike"; on the four pictures it closes Pick and stays "Back to the game" / "Natrag na igru".
     */
    private fun assertTheBackKeyIsNamedForWhereItGoes(locale: Locale, pick: String, game: String, pictures: String) {
        showScales(locale = locale)
        theBackKeyIsNamedForWhereItGoes(pick, game, pictures)
    }

    private fun theBackKeyIsNamedForWhereItGoes(pick: String, game: String, pictures: String) {
        openScalesPicker(pick)
        compose.onNodeWithContentDescription(game).assertIsDisplayed()
        compose.onNodeWithContentDescription(pictures).assertDoesNotExist()
        compose.onNodeWithTag(tileTag(ScaleKind.CHROMATIC)).performClick()
        letPickSettle()
        compose.onNodeWithContentDescription(pictures).assertIsDisplayed()
        compose.onNodeWithContentDescription(game).assertDoesNotExist()
        compose.onNodeWithContentDescription(pictures).performClick()
        compose.onNodeWithContentDescription(game).assertIsDisplayed()
    }

    @Test
    fun scales_the_back_key_on_a_page_is_named_back_to_the_pictures_in_the_newer_languages() {
        showScales()
        inEveryLanguage(this::speak, NEWER_LOCALES, this::closePickAfterAMiss) { _, resources ->
            theBackKeyIsNamedForWhereItGoes(
                resources.getString(R.string.choose_scales), resources.getString(R.string.back_to_game), resources.getString(R.string.back_to_pictures),
            )
            // Back on the four pictures, OK closes Pick for the next language: after the double tap's time, as the four pictures see no
            // touch for that long once they come back.
            letPickSettle()
            pressPickOk(resources.getString(R.string.choose_notes_done))
        }
    }

    @Test
    fun scales_the_back_key_on_a_page_is_named_back_to_the_pictures() =
        assertTheBackKeyIsNamedForWhereItGoes(Locale.ENGLISH, "Choose scales", backToGame, "Back to the pictures")

    @Test
    fun scales_the_back_key_on_a_page_is_named_back_to_the_pictures_in_croatian() =
        assertTheBackKeyIsNamedForWhereItGoes(Locale.forLanguageTag("hr"), "Odaberi ljestvice", "Natrag na igru", "Natrag na slike")

    /**
     * Each tile's picture, word and beads (or its empty bead) stand inside its outline on a 360 dp phone at twice the text, in every
     * language of the app: nothing of a tile runs into its edge.
     */
    @Test
    fun scales_a_tiles_picture_word_and_beads_stand_inside_it_at_twice_the_text_at_360_in_every_language() {
        val allButSevenths = ScaleChoice((ScaleItems.ALL - SeventhChord.entries.toSet()).toSet(), ScaleChoice.FORMS.toSet())
        showScales(scalesUiState(choice = allButSevenths), Locale.ENGLISH, DpSize(360.dp, 602.dp), fontScale = 2f)
        inEveryLanguage(this::speak, recover = this::closePickAfterAMiss) { _, resources ->
            openScalesPicker(resources.getString(R.string.choose_scales))
            assertTheTilesStandInside(kindWordsIn(resources))
            // OK on the four pictures closes Pick, for the next language.
            pressPickOk(resources.getString(R.string.choose_notes_done))
        }
    }

    private fun assertTheTilesStandInside(kindWords: List<String>) {
        ScaleKind.entries.zip(kindWords).forEach { (kind, word) ->
            val tile = compose.onNodeWithTag(tileTag(kind)).getUnclippedBoundsInRoot()
            val inner = DpRect(tile.left + OutlineWidth, tile.top + OutlineWidth, tile.right - OutlineWidth, tile.bottom - OutlineWidth)
            fun assertInside(what: String, box: DpRect) = assertTrue(
                "$kind: $what $box is not inside the tile's inner box $inner",
                box.left >= inner.left - 0.5.dp && box.right <= inner.right + 0.5.dp && box.top >= inner.top - 0.5.dp && box.bottom <= inner.bottom + 0.5.dp,
            )
            val inTile = hasAnyAncestor(hasTestTag(tileTag(kind)))
            val wordNode = compose.onNode(inTile and hasText(word), useUnmergedTree = true)
            assertWhole("$kind: \"$word\"", wordNode, textScale = 2f)
            assertInside("the word", wordNode.getUnclippedBoundsInRoot())
            assertInside("the picture", compose.onNode(inTile and hasTestTag("scale_tile_picture_${kind.name}"), useUnmergedTree = true).getUnclippedBoundsInRoot())
            val beads = if (kind == ScaleKind.SEVENTH) "scale_tile_empty_bead" else "pick_dots"
            assertInside("the beads", compose.onNode(inTile and hasTestTag(beads), useUnmergedTree = true).getUnclippedBoundsInRoot())
        }
    }

    /**
     * A tile shows all its things when it holds exactly as many as it has room for, with no "…"; one more and the last place is the
     * plain bead, after the ones that still fit. On a 360 and a 411 dp phone, where the room differs.
     */
    @Test
    fun scales_a_tile_shows_all_it_holds_and_one_more_turns_the_last_into_the_plain_bead() {
        showScales(size = DpSize(360.dp, 800.dp))
        openScalesPicker()
        for (width in listOf(360.dp, 411.dp)) {
            compose.change { window.value = DpSize(width, 800.dp) }
            val holds = ScalesPickerGeometry.tileBeads(compose.onNodeWithTag(tileTag(ScaleKind.SCALE)).getBoundsInRoot().width)
            fun chooseFirst(count: Int) = compose.runOnIdle {
                scalesUi.value = scalesUiState(choice = ScaleChoice(ScaleKey.entries.take(count).map(::KeyScale).toSet(), setOf(Mode.NATURAL_MINOR)))
            }
            chooseFirst(holds)
            assertEquals("$width: as many as it holds, all shown", englishKeyLabels.take(holds), tileBeads(ScaleKind.SCALE))
            chooseFirst(holds + 1)
            assertEquals("$width: one more, the plain bead last", englishKeyLabels.take(holds - 1) + "…", tileBeads(ScaleKind.SCALE))
        }
    }

    /** The staff leaves the screen as Pick opens and comes back only when it closes: no microphone under the four pictures or a page. */
    @Test
    fun scales_the_microphone_stays_closed_under_the_four_pictures_and_under_a_page() {
        showScales()
        compose.waitForIdle()
        assertEquals(listOf(true), scaleOnScreen)
        openScalesPicker()
        compose.waitForIdle()
        assertEquals("Pick takes the staff away", listOf(true, false), scaleOnScreen)
        for (kind in ScaleKind.entries) {
            compose.onNodeWithTag(tileTag(kind)).performClick()
            letPickSettle()
            compose.onNodeWithTag(stickerTag(ScaleItems.of(kind).last())).performClick()
            pressPickOk()
        }
        back.press(compose)
        compose.onNodeWithTag(tileTag(ScaleKind.SCALE)).assertDoesNotExist()
        assertEquals("nothing opened it until Pick closed", listOf(true, false, true), scaleOnScreen)
    }

    /** The words of every level of Pick (the four pictures, null, and each kind's page) in the language of [resources], each whole at twice the text on a 360 dp phone. */
    private fun levelWordsIn(resources: Resources): List<Pair<ScaleKind?, List<String>>> {
        val kinds = kindWordsIn(resources)
        val titles = pageTitlesIn(resources)
        val keys = keyLabelsIn(resources)
        val rows = rowWordsIn(resources)
        return listOf(
            null to listOf(picturesTitleIn(resources)) + kinds,
            ScaleKind.SCALE to listOf(titles[ScaleKind.SCALE.ordinal]) + rows + chipWordsIn(resources) + keys,
            ScaleKind.ARPEGGIO to listOf(titles[ScaleKind.ARPEGGIO.ordinal], rows[0], rows[1]) + keys,
            ScaleKind.CHROMATIC to listOf(titles[ScaleKind.CHROMATIC.ordinal], resources.getString(R.string.scale_row_start_on)) +
                ChromaticScale.entries.map { scaleItemLabel(resources, it) },
            ScaleKind.SEVENTH to listOf(titles[ScaleKind.SEVENTH.ordinal], resources.getString(R.string.scale_row_dominant_in), resources.getString(R.string.scale_row_diminished_on)) +
                SeventhChord.entries.map { scaleItemLabel(resources, it) },
        )
    }

    /** Every word of every level of Pick, whole at twice the text on a 360 dp phone, in every language of the app. */
    @Test
    fun scales_every_word_of_pick_whole_at_twice_the_text_at_360_in_every_language() {
        showScales(scalesUiState(choice = everything, progress = everythingLearned), Locale.ENGLISH, DpSize(360.dp, 800.dp), fontScale = 2f)
        inEveryLanguage(this::speak, recover = this::closePickAfterAMiss) { _, resources ->
            val pick = resources.getString(R.string.choose_scales)
            val ok = resources.getString(R.string.choose_notes_done)
            for ((kind, words) in levelWordsIn(resources)) {
                if (kind == null) openScalesPicker(pick) else openScalesPage(kind, pick)
                (words + ok).forEach { word ->
                    assertWhole("$kind: \"$word\" at twice the text on 360 dp", compose.onNodeWithText(word, useUnmergedTree = true), textScale = 2f)
                }
                if (kind != null) pressPickOk(ok)
                pressPickOk(ok)
            }
        }
    }

    /**
     * Nothing of Pick scrolls at the tab's minimum on a 360 dp phone, 360 x 602 (430 dp of card), at the text's size and at twice it, in
     * every language of the app: the four pictures and each page. Its parts stand inside the card's outline, OK with its shadow, the tiles with theirs and
     * every sticker with its star, and nothing is squeezed (OK is the big button's 84 dp, a sticker at least its least).
     */
    private fun assertNoLevelScrolls() {
        showScales(scalesUiState(choice = everything, progress = everythingLearned), Locale.ENGLISH, DpSize(360.dp, 602.dp))
        inEveryLanguage(this::speak, recover = this::closePickAfterAMiss) { locale, resources ->
            noLevelScrolls(locale, resources.getString(R.string.choose_scales), resources.getString(R.string.choose_notes_done))
        }
    }

    private fun noLevelScrolls(locale: Locale, pick: String, ok: String) {
        for (scale in listOf(1f, 2f)) {
            compose.runOnIdle { scalesFontScale.floatValue = scale }
            for (kind in listOf<ScaleKind?>(null) + ScaleKind.entries) {
                if (kind == null) openScalesPicker(pick) else openScalesPage(kind, pick)
                val where = "${kind ?: "the four pictures"}, ${locale.language}, $scale x"
                compose.onAllNodes(hasScrollAction()).fetchSemanticsNodes().forEach { node ->
                    val range = node.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange)
                    assertEquals("$where: a scroll that has room to go: $node", 0f, range?.maxValue?.invoke() ?: 0f, 0f)
                }
                val stage = compose.onNodeWithTag("notes_stage").getUnclippedBoundsInRoot()
                val inner = DpRect(stage.left + OutlineWidth, stage.top + OutlineWidth, stage.right - OutlineWidth, stage.bottom - OutlineWidth)
                fun assertInside(what: String, box: DpRect, hang: Dp = 0.dp) = assertTrue(
                    "$where: $what $box (and $hang under it) is not inside the card's inner box $inner",
                    box.left >= inner.left - 0.5.dp && box.right <= inner.right + 0.5.dp && box.top >= inner.top - 0.5.dp && box.bottom + hang <= inner.bottom + 0.5.dp,
                )
                val okBox = compose.onNodeWithText(ok).getUnclippedBoundsInRoot()
                assertInside("OK", okBox, hang = 8.dp)
                assertTrue("$where: OK is ${okBox.height} tall", abs((okBox.height - BigActionHeight).value) <= 0.5f)
                if (kind == null) {
                    ScaleKind.entries.forEach { assertInside("the tile $it", compose.onNodeWithTag(tileTag(it)).getUnclippedBoundsInRoot(), hang = 5.dp) }
                } else {
                    with(compose.density) {
                        compose.onAllNodes(SemanticsMatcher.keyIsDefined(ScaleStickerDrawnKey)).fetchSemanticsNodes().forEach { node ->
                            val box = node.boundsInRoot.let { DpRect(it.left.toDp(), it.top.toDp(), it.right.toDp(), it.bottom.toDp()) }
                            assertInside("a sticker", box, hang = NoteKeyDepth)
                            assertTrue("$where: a sticker $box is narrower than its least", box.width >= ScalesPickerGeometry.MIN_KEY_WIDTH - 0.5.dp)
                            assertTrue("$where: a sticker $box is shorter than its least", box.height >= ScalesPickerGeometry.MIN_KEY_HEIGHT - 0.5.dp)
                        }
                        compose.onAllNodesWithTag("key_star", useUnmergedTree = true).fetchSemanticsNodes().forEach { node ->
                            assertInside("a star", node.boundsInRoot.let { DpRect(it.left.toDp(), it.top.toDp(), it.right.toDp(), it.bottom.toDp()) })
                        }
                    }
                }
                if (kind != null) pressPickOk(ok)
                pressPickOk(ok)
            }
        }
    }

    @Test
    fun scales_no_level_of_pick_scrolls_at_360_x_602_in_every_language() = assertNoLevelScrolls()

    /** The titles stand whole in the hero row at twice the text on a 360 dp phone, in every language of the app: the four pictures' and each page's. */
    @Test
    fun scales_pick_titles_fit_the_hero_row_at_twice_the_text_on_a_360_dp_phone_in_every_language() {
        showScales(size = DpSize(360.dp, 800.dp), fontScale = 2f)
        inEveryLanguage(this::speak, recover = this::closePickAfterAMiss) { _, resources ->
            openScalesPicker(resources.getString(R.string.choose_scales))
            assertTheHeroWordFits(picturesTitleIn(resources))
            val pages = pageTitlesIn(resources)
            ScaleKind.entries.forEachIndexed { index, kind ->
                compose.onNodeWithTag(tileTag(kind)).performClick()
                assertTheHeroWordFits(pages[index])
                back.press(compose)
                letPickSettle()
            }
            // Back on the four pictures: OK closes Pick for the next language.
            pressPickOk(resources.getString(R.string.choose_notes_done))
        }
    }

    /** The stickers drawn, in the picker's order: their keys' fills and stars. */
    private fun drawnStickers(): List<ScaleStickerDrawn> =
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(ScaleStickerDrawnKey)).fetchSemanticsNodes().map { it.config[ScaleStickerDrawnKey] }

    @Test
    fun scales_a_chosen_key_fills_as_it_is_learned_and_a_learned_one_has_its_star() {
        val progress = ScaleProgress(
            mapOf(ScaleKey.G_MAJOR to 3, ScaleKey.D_MAJOR to 5, ScaleKey.E_MINOR to 1, ScaleKey.A_MAJOR to 4).mapKeys { (key, _) -> KeyScale(key) },
        )
        showScales(scalesUiState(choice = choiceOf(ScaleKey.G_MAJOR, ScaleKey.D_MAJOR, ScaleKey.E_MINOR), progress = progress))
        openScalesPage(ScaleKind.SCALE)
        val drawn = drawnStickers()
        assertEquals("a sticker for each chosen key, in the picker's order (the A major is not chosen: dashed, no fill)", 3, drawn.size)
        assertEquals(listOf(0.6f, 1f, 0.2f), drawn.map { it.share })
        assertEquals(listOf(false, true, false), drawn.map { it.learned })
        assertEquals(listOf(noteColor(Pitch(Letter.G, 0, 4)), noteColor(Pitch(Letter.D, 0, 4)), noteColor(Pitch(Letter.E, 0, 4))), drawn.map { it.letter })
        compose.onAllNodesWithTag("key_star", useUnmergedTree = true).assertCountEquals(1)
        compose.onNodeWithContentDescription("D major, learned").assertExists()
        compose.onNodeWithContentDescription("G major").assertExists()
        // The key that is off is named by its title too, and says it is off.
        compose.onNodeWithContentDescription("A major").assertIsOff()
    }

    @Test
    fun scales_a_tap_on_a_key_or_a_form_calls_its_action() {
        showScales()
        openScalesPage(ScaleKind.SCALE)
        compose.onNodeWithText("G").performClick()
        compose.onNodeWithText("A").performClick()
        compose.onNodeWithText("a").performClick()
        compose.onNodeWithText("f♯").performClick()
        assertEquals(
            "a key's sticker is its scale",
            listOf(ScaleKey.G_MAJOR, ScaleKey.A_MAJOR, ScaleKey.A_MINOR, ScaleKey.F_SHARP_MINOR).map(::KeyScale),
            scaleItemsToggled,
        )
        compose.onNodeWithText("harmonic").performClick()
        compose.onNodeWithText("natural").performClick()
        assertEquals(listOf(Mode.HARMONIC_MINOR, Mode.NATURAL_MINOR), scaleFormsToggled)
        assertTrue("a tap in Pick closes nothing", closed.isEmpty())
    }

    /** A tap at [x], [y] in the window, where no node need be. */
    private fun tapAt(x: Dp, y: Dp) = compose.onRoot().performTouchInput { click(Offset(x.toPx(), y.toPx())) }

    /**
     * Every sticker and chip takes a tap in at least 48 x 48 dp, with its drawing unchanged (the final review of 2026-12-03: the chips
     * are drawn 32 dp tall and the stickers down to 34): a tap 6 dp outside a chip's word, above or below, where nothing else is,
     * switches that chip, and a tap on the gap between two stickers switches exactly one of them.
     */
    @Test
    fun scales_a_tap_just_outside_a_chip_takes_it_and_one_between_two_stickers_takes_one() {
        showScales(scalesUiState(choice = choiceOf(ScaleKey.G_MAJOR)), size = DpSize(411.dp, 602.dp))
        openScalesPage(ScaleKind.SCALE)
        val melodic = compose.onNodeWithText("melodic").getBoundsInRoot()
        tapAt((melodic.left + melodic.right) / 2, melodic.bottom + 6.dp)
        assertEquals("6 dp under Minor as' last chip", listOf(Mode.MELODIC_MINOR), scaleFormsToggled)
        val natural = compose.onNodeWithText("natural").getBoundsInRoot()
        tapAt((natural.left + natural.right) / 2, natural.top - 6.dp)
        assertEquals("6 dp over its first", listOf(Mode.MELODIC_MINOR, Mode.NATURAL_MINOR), scaleFormsToggled)
        val c = compose.onNodeWithText("C").getBoundsInRoot()
        val g = compose.onNodeWithText("G").getBoundsInRoot()
        tapAt((c.right + g.left) / 2, (c.top + c.bottom) / 2)
        assertEquals("a tap between C and G switches exactly one: $scaleItemsToggled", 1, scaleItemsToggled.size)
    }

    /**
     * The row of chips Minor as stands right under the minors' last line of stickers (since the rows Play and How far went, 2026-12-04),
     * and no chip's tap area meets a sticker's ([ScalesPickerGeometry.FORMS_GAP]): a tap just over a chip takes the chip and one just
     * under a sticker the sticker, whatever a pixel rounds to. Read from the areas Compose gives them, on a 411 and a 360 dp phone at the
     * tab's least height. Found on the emulator on 2026-12-07: 6 dp apart, the two areas met by 2.5 dp, and a tap 6 dp over "natural"
     * took the C minor sticker 3.9 dp over it.
     */
    @Test
    fun scales_no_chips_tap_area_meets_a_stickers() {
        showScales(size = DpSize(411.dp, 602.dp))
        openScalesPage(ScaleKind.SCALE)
        listOf(411.dp, 360.dp).forEach { width ->
            compose.change { window.value = DpSize(width, 602.dp) }
            val chips = listOf("natural", "harmonic", "melodic").associateWith { tapArea(compose.onNodeWithText(it)) }
            val stickers = ScaleItems.of(ScaleKind.SCALE).associate { it.storedName to tapArea(compose.onNodeWithTag(stickerTag(it))) }
            assertTapAreasApart("${width.value.toInt()} x 602 dp", chips, stickers)
        }
    }

    /**
     * The staff's name for a screen reader follows the shape: an arpeggio is "Your arpeggio", "Tvoj akord", a scale "Your scale"; since
     * 2026-12-04 a seventh is an arpeggio's and a chromatic scale a scale's.
     */
    @Test
    fun scales_the_staff_is_named_by_the_shape() {
        showScales(scalesUiState(shape = Shape.ARPEGGIO, played = 2))
        compose.onNodeWithContentDescription("Your arpeggio").assertIsDisplayed()
        compose.onNodeWithContentDescription("Your scale").assertDoesNotExist()
        compose.runOnIdle { scalesUi.value = scalesUiState(played = 2) }
        compose.onNodeWithContentDescription("Your scale").assertIsDisplayed()
        compose.runOnIdle { scalesUi.value = scalesUiState(item = SeventhChord.DOMINANT_IN_G, played = 2) }
        compose.onNodeWithContentDescription("Your arpeggio").assertIsDisplayed()
        compose.onNodeWithContentDescription("Your scale").assertDoesNotExist()
        compose.runOnIdle { scalesUi.value = scalesUiState(item = SeventhChord.DIMINISHED_FROM_E_FLAT, played = 2) }
        compose.onNodeWithContentDescription("Your arpeggio").assertIsDisplayed()
        compose.runOnIdle { scalesUi.value = scalesUiState(item = ChromaticScale.FROM_G, played = 2) }
        compose.onNodeWithContentDescription("Your scale").assertIsDisplayed()
        compose.onNodeWithContentDescription("Your arpeggio").assertDoesNotExist()
    }

    @Test
    fun scales_the_staff_is_named_by_the_shape_in_croatian() {
        showScales(scalesUiState(shape = Shape.ARPEGGIO, played = 2), Locale.forLanguageTag("hr"))
        compose.onNodeWithContentDescription("Tvoj akord").assertIsDisplayed()
        compose.onNodeWithContentDescription("Tvoja ljestvica").assertDoesNotExist()
    }

    /** What each chip says it is: a box to tick for Minor as; and which are on. */
    @Test
    fun scales_the_chips_say_what_they_are_and_which_are_on() {
        val choice = ScaleChoice(setOf(KeyScale(ScaleKey.G_MAJOR)), setOf(Mode.NATURAL_MINOR, Mode.MELODIC_MINOR))
        showScales(scalesUiState(choice = choice))
        openScalesPage(ScaleKind.SCALE)
        listOf("natural", "harmonic", "melodic").forEach {
            compose.onNodeWithText(it).assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox)) { "$it is a box to tick" }
        }
        listOf("natural", "melodic").forEach { compose.onNodeWithText(it).assertIsOn() }
        compose.onNodeWithText("harmonic").assertIsOff()
        compose.onNodeWithText("G").assertIsOn()
        compose.onNodeWithContentDescription("D major").assertIsOff()
    }

    @Test
    fun scales_ok_the_back_key_and_the_phones_back_close_the_picker() {
        showScales()
        compose.waitForIdle()
        assertEquals("the staff is on screen", true, scaleOnScreen.last())
        openScalesPicker()
        compose.waitForIdle()
        compose.onNodeWithText(picturesTitle).assertIsDisplayed()
        assertEquals("the microphone is shut under the picker", false, scaleOnScreen.last())
        compose.onNodeWithText("OK").performClick()
        compose.waitForIdle()
        compose.onNodeWithText(picturesTitle).assertDoesNotExist()
        compose.onNodeWithContentDescription("Your scale").assertIsDisplayed()
        assertEquals("OK brings the staff and the microphone back", true, scaleOnScreen.last())
        openScalesPicker()
        compose.onNodeWithContentDescription(backToGame).performClick()
        compose.waitForIdle()
        compose.onNodeWithText(picturesTitle).assertDoesNotExist()
        assertEquals("the key closes the picker and not the game", emptyList<String>(), closed)
        assertEquals(true, scaleOnScreen.last())
        openScalesPicker()
        back.press(compose)
        compose.onNodeWithText(picturesTitle).assertDoesNotExist()
        assertEquals("the phone's Back closes the picker first", emptyList<String>(), closed)
        assertEquals(true, scaleOnScreen.last())
        back.press(compose)
        assertEquals("and then it is the game's", listOf("back_button"), closed)
    }

    @Test
    fun scales_pick_opens_from_the_summary_too_and_brings_the_summary_back() {
        showScales(scalesUiState(over = true, summaryUp = true))
        openScalesPicker()
        compose.onNodeWithText(picturesTitle).assertIsDisplayed()
        compose.onNodeWithText("OK").performClick()
        compose.onNodeWithText(picturesTitle).assertDoesNotExist()
        compose.onNodeWithText("🏆 Amazing!").assertIsDisplayed()
    }

    // ---- Scales: Pick as the tray (2026-12-08, spec `2026-12-08-scales-bigger-staff-and-pick-tray-design.md`, "The hero row upright" and
    // "The tray"): the name's row has the whole width, and under it Pick, as wide, shows everything chosen, a kind after a kind ----

    /** The name button's shadow under its face: its node's bounds are the face, and the tray stands 8 dp under the shadow. */
    private val nameShadow = 4.dp

    /** Nothing on screen can scroll: at exactly the least height the tab's column may still hold a scroll, with nowhere to go. */
    private fun assertNothingScrolls(where: String) =
        compose.onAllNodes(hasScrollAction()).fetchSemanticsNodes().forEach { node ->
            val range = node.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange)
            assertEquals("$where: a scroll that has room to go: $node", 0f, range?.maxValue?.invoke() ?: 0f, 0f)
        }

    @Test
    fun scales_the_tray_shows_everything_chosen_by_kind() {
        showScales(scalesUiState(choice = sevenThings), size = DpSize(411.dp, 800.dp))
        val drawn = compose.scalePickDrawn()
        assertEquals(
            "one row: each kind's emoji before its things, in Pick's order",
            listOf(listOf("🪜", "C", "G", "D", "A", "🔺", "C", "G", "🌈", "G")),
            drawn.rows,
        )
        assertEquals("beads of 20 dp", 20f, drawn.bead, 0f)
        assertFalse("no plain bead: everything is shown", MORE_BEAD in drawn.rows.flatten())
        assertFalse("no seventh is chosen, so no seventh's emoji", kindMarks.getValue(ScaleKind.SEVENTH) in drawn.rows.flatten())
        assertEquals("a cell drawn for each", drawn.rows.flatten().size, compose.trayCells().size)
        compose.assertRowsEndInsideTheTray("seven things at 411 dp")
        compose.onNodeWithContentDescription("Choose scales").assertIsDisplayed()
    }

    /** The ring is on the round's thing, through a tap on the name button and on the summary; each label stands once here, so its label says which bead. */
    @Test
    fun scales_the_tray_rings_the_thing_being_played() {
        val second = KeyArpeggio(ScaleKey.E_FLAT_MAJOR)
        val chosen = choiceOfThings(listOf(KeyScale(ScaleKey.G_MAJOR), KeyScale(ScaleKey.D_MAJOR), KeyArpeggio(ScaleKey.A_MAJOR), second))
        showScales(scalesUiState(item = second, played = 3, choice = chosen))
        assertEquals(listOf(listOf("🪜", "G", "D", "🔺", "A", "E♭")), compose.scalePickDrawn().rows)
        assertEquals("the second arpeggio", "E♭", compose.scalePickDrawn().now)
        assertEquals("the second arpeggio's place: the row's sixth cell", ScalePickCell(row = 0, index = 5), compose.scalePickDrawn().nowAt)
        compose.onNodeWithTag("scale_hero_pill").performClick()
        assertEquals(1, scaleFurthers)
        // The round afresh on the same thing a range further, as the view model starts it.
        compose.runOnIdle { scalesUi.value = scalesUiState(item = second, span = Span.TWELFTH, choice = chosen) }
        assertEquals("after the name button", "E♭", compose.scalePickDrawn().now)
        compose.runOnIdle { scalesUi.value = scalesUiState(item = second, span = Span.TWELFTH, over = true, summaryUp = true, choice = chosen) }
        compose.onNodeWithText("Again").assertIsDisplayed()
        assertEquals("on the summary, the thing just played", "E♭", compose.scalePickDrawn().now)
        compose.runOnIdle { scalesUi.value = scalesUiState(choice = chosen) }
        assertEquals("a round of the G major scale", "G", compose.scalePickDrawn().now)
        compose.runOnIdle { scalesUi.value = scalesUiState(item = ChromaticScale.FROM_D, choice = chosen) }
        assertEquals("a thing not in the tray rings nothing", null, compose.scalePickDrawn().now)
        assertEquals("and has no place", null, compose.scalePickDrawn().nowAt)
    }

    /**
     * A label is not a place: "G" is three beads where a scale, an arpeggio and a chromatic scale of G are chosen, and the ring's place says
     * which of them wears it, on each in turn.
     */
    @Test
    fun scales_the_tray_rings_the_right_g_of_three() {
        val chosen = choiceOfThings(listOf(KeyScale(ScaleKey.G_MAJOR), KeyArpeggio(ScaleKey.G_MAJOR), ChromaticScale.FROM_G))
        showScales(scalesUiState(item = KeyArpeggio(ScaleKey.G_MAJOR), choice = chosen))
        assertEquals(listOf(listOf("🪜", "G", "🔺", "G", "🌈", "G")), compose.scalePickDrawn().rows)
        listOf(KeyScale(ScaleKey.G_MAJOR) to 1, KeyArpeggio(ScaleKey.G_MAJOR) to 3, ChromaticScale.FROM_G to 5).forEach { (item, index) ->
            compose.runOnIdle { scalesUi.value = scalesUiState(item = item, choice = chosen) }
            val drawn = compose.scalePickDrawn()
            assertEquals("$item rings a G", "G", drawn.now)
            assertEquals("$item's place in the one row", ScalePickCell(row = 0, index = index), drawn.nowAt)
        }
    }

    /**
     * The ring is drawn round the thing being played: the sun's yellow a dp outside its bead, and not outside another bead; and it moves
     * nothing, the ringed bead standing a bead and a gap from its neighbors as the others do. By pixels (a device's).
     */
    @Test
    fun scales_the_ring_is_yellow_round_the_thing_being_played() {
        needsDevice()
        showScales(scalesUiState(key = ScaleKey.D_MAJOR, choice = sevenThings))
        val image = compose.onRoot().captureToImage().toPixelMap()
        // The scales' beads, left to right: C, G, D, A; D's is the round's.
        val beads = compose.onAllNodesWithTag("scale_pick_bead", useUnmergedTree = true).fetchSemanticsNodes().map { it.boundsInRoot }.sortedBy { it.left }.take(4)
        fun outside(bead: Rect): Color = image[(bead.right + bead.width / 20f).roundToInt(), bead.center.y.roundToInt()]
        beads.forEachIndexed { index, bead ->
            val ringed = index == 2
            assertEquals("bead $index: the sun's yellow a dp outside it is ${outside(bead)}", ringed, outside(bead).isNear(Sun, 0.1f))
        }
        val steps = beads.zipWithNext { a, b -> b.left - a.left }
        assertTrue("the beads stand evenly, the ringed one too: $steps px", steps.max() - steps.min() <= 1f)
    }

    @Test
    fun scales_a_tap_on_the_tray_opens_pick() {
        showScales(scalesUiState(choice = sevenThings))
        compose.onNodeWithTag("scale_pick_tray").performClick()
        letPickSettle()
        compose.onNodeWithText(picturesTitle).assertIsDisplayed()
        ScaleKind.entries.forEach { compose.onNodeWithTag(tileTag(it)).assertIsDisplayed() }
        pressPickOk()
        compose.onNodeWithText(picturesTitle).assertDoesNotExist()
        // A bead takes no tap of its own: one on the last bead's place is a tap on the tray.
        val last = compose.onAllNodesWithTag("scale_pick_bead", useUnmergedTree = true).fetchSemanticsNodes().maxBy { it.boundsInRoot.right }
        compose.onRoot().performTouchInput { click(last.boundsInRoot.center) }
        letPickSettle()
        compose.onNodeWithText(picturesTitle).assertIsDisplayed()
        ScaleKind.entries.forEach { compose.onNodeWithTag(tileTag(it)).assertIsDisplayed() }
    }

    /**
     * The name button and the tray are as wide as the card under them, on a 360 and a 411 dp phone; the tray's face stands 8 dp under the
     * name button's shadow, and the card as far under the tray as it stands under the notes game's Pick (read on Find in the same test).
     */
    @Test
    fun scales_the_names_row_is_the_whole_width() {
        showScales(scalesUiState(choice = sevenThings))
        for (width in listOf(360.dp, 411.dp)) {
            compose.change {
                window.value = DpSize(width, 800.dp)
                state.value = asking()
            }
            val findPick = compose.onNodeWithContentDescription("Choose notes").getBoundsInRoot()
            val findCard = compose.onNodeWithTag("notes_stage").getBoundsInRoot()
            compose.change { state.value = asking().copy(game = NotesGame.SCALES) }
            val card = compose.onNodeWithTag("notes_stage").getBoundsInRoot()
            val name = compose.onNodeWithTag("scale_hero_pill").getBoundsInRoot()
            val tray = compose.trayFace()
            listOf("the name button" to name, "the tray" to tray).forEach { (what, box) ->
                assertEquals("$width: $what starts where the card does", card.left.value, box.left.value, 1f)
                assertEquals("$width: $what ends where the card does", card.right.value, box.right.value, 1f)
            }
            assertEquals("$width: the tray's face 8 dp under the name button's shadow", 8f, (tray.top - (name.bottom + nameShadow)).value, 1f)
            assertEquals("$width: the card as far under the tray as under Find's Pick", (findCard.top - findPick.bottom).value, (card.top - tray.bottom).value, 1f)
        }
    }

    /**
     * On a 360 x 640 dp phone, in every language of the app, at twice the text and at its size, with seven things (two rows of 20 dp) and thirteen (three rows of
     * 16): every bead and every kind's emoji, and the backpack, inside the tray's face and clear of its rounded corners' outline; the word whole;
     * the tray and its shadow inside the screen. The beads' size (20 dp for the seven, 16 for the thirteen) was measured in Croatian, whose
     * word is the widest of the first two: it is asserted there, and in the other languages (where the word's room and the labels' widths
     * differ, so the rows may break differently) the size is one of the tray's two.
     */
    @Test
    fun scales_the_tray_is_whole_at_360_dp_in_every_language_at_twice_the_text() {
        showScales(scalesUiState(choice = sevenThings), Locale.ENGLISH, DpSize(360.dp, 640.dp), fontScale = 2f)
        inEveryLanguage(this::speak) { locale, resources -> assertTheTrayIsWhole(locale, resources.getString(R.string.pick_notes)) }
    }

    private fun assertTheTrayIsWhole(locale: Locale, pickWord: String) {
        for (scale in listOf(2f, 1f)) for ((count, choice, bead) in listOf(Triple(7, sevenThings, 20f), Triple(13, thirteenThings, 16f))) {
            compose.change {
                scalesFontScale.floatValue = scale
                scalesUi.value = scalesUiState(choice = choice)
            }
            val case = "$count things at $scale times the text"
            val drawn = compose.scalePickDrawn()
            assertEquals("$case: every thing", count, drawn.rows.flatten().count { it !in kindMarks.values })
            if (locale.language == "hr") {
                assertEquals("$case: the beads' size", bead, drawn.bead, 0f)
            } else {
                assertTrue("$case: the beads' size ${drawn.bead} is 20 or 16 dp", drawn.bead == 20f || drawn.bead == 16f)
            }
            assertEquals("$case: a cell drawn for each", drawn.rows.flatten().size, compose.trayCells().size)
            val face = compose.trayFace()
            val backpack = compose.onNodeWithTag("scale_pick_backpack", useUnmergedTree = true).getUnclippedBoundsInRoot()
            assertCellsClearOfTheEnds(case, face, compose.trayCells() + backpack)
            compose.assertRowsEndInsideTheTray(case)
            assertWhole("$case: the word", compose.onNodeWithText(pickWord, useUnmergedTree = true), textScale = scale)
            val word = compose.onNodeWithText(pickWord, useUnmergedTree = true).getBoundsInRoot()
            assertTrue("$case: the word $word stands inside the face $face", word.top >= face.top && word.bottom <= face.bottom)
            // Its room is its width at the text's size, whatever the text's size: the rule and its 11 dp either side, then the beads.
            val beads = compose.trayCells().minOf { it.left }
            assertEquals("$case: the beads start the rule's room after the word", 23.5f, (beads - word.right).value, 1f)
            assertTrue("$case: the tray $face stands inside the screen", face.left >= 0.dp && face.right <= 360.dp && face.bottom + nameShadow <= 640.dp)
        }
    }

    /** After a second miss the fingering stands in the name's place, in the middle of the row, and the tray does not move. */
    @Test
    fun scales_the_fingering_takes_the_names_row_and_the_tray_stays() {
        fun round(misses: Int) = scalesUiState(key = ScaleKey.D_MAJOR, span = Span.TWO_OCTAVES, played = 9, misses = misses, missCount = misses, choice = sevenThings)
        showScales(round(0))
        val tray = compose.trayFace()
        val name = compose.onNodeWithTag("scale_hero_pill").getBoundsInRoot()
        compose.change { scalesUi.value = round(2) }
        compose.onNodeWithTag("scale_hero_pill").assertDoesNotExist()
        val fingering = compose.onNodeWithTag("scale_fingering").getBoundsInRoot()
        val card = compose.onNodeWithTag("notes_stage").getBoundsInRoot()
        assertEquals("the fingering is in the middle of the row", ((card.left + card.right) / 2).value, ((fingering.left + fingering.right) / 2).value, 1f)
        assertTrue("the fingering $fingering stands in the name's row, over the tray $tray", fingering.top >= name.top - 6.dp && fingering.bottom <= tray.top)
        assertSameBounds("the tray after the miss", tray, compose.trayFace(), tolerance = 0.5f)
        // A row wider than the fingering's shape allows at the row's height (a tablet's): it keeps that width, in the row's middle.
        compose.change { window.value = DpSize(600.dp, 900.dp) }
        val wide = compose.onNodeWithTag("scale_fingering").getBoundsInRoot()
        val wideCard = compose.onNodeWithTag("notes_stage").getBoundsInRoot()
        assertEquals("as wide as its shape at the row's height", (HeroRowHeight * FINGERING_ASPECT_RATIO).value, wide.width.value, 1f)
        assertEquals("in the middle of the wide row", ((wideCard.left + wideCard.right) / 2).value, ((wide.left + wide.right) / 2).value, 1f)
    }

    /** The summary: the headline has the row to itself, the tray stands under it where it stood on the question, and the dots under the card. */
    @Test
    fun scales_the_summary_has_the_headline_and_the_tray() {
        showScales(scalesUiState(played = 3, choice = sevenThings))
        val question = compose.trayFace()
        compose.change { scalesUi.value = scalesUiState(over = true, summaryUp = true, choice = sevenThings) }
        val headline = compose.onNodeWithText("🏆 Amazing!").getBoundsInRoot()
        val card = compose.onNodeWithTag("notes_stage").getBoundsInRoot()
        val tray = compose.trayFace()
        compose.onAllNodesWithContentDescription("Choose scales").assertCountEquals(1)
        assertEquals("the headline has the row: it ends where the card does", card.right.value, headline.right.value, 1f)
        // With no Pick beside it, the headline's words stand in the middle of the row (2026-12-08).
        val words = drawnAmazing()
        assertEquals("the headline's words $words in the middle of the row", ((card.left + card.right) / 2).value, ((words.first + words.second) / 2).value, 1f)
        assertTrue("the tray $tray stands under the headline $headline", tray.top >= headline.bottom)
        assertSameBounds("the tray on the summary", question, tray, tolerance = 0.5f)
        val dots = compose.onNodeWithContentDescription("Round progress, 15 of 15 notes").getBoundsInRoot()
        assertTrue("the card $card stands under the tray $tray", card.top >= tray.bottom)
        assertTrue("the dots $dots stand under the card $card", dots.top >= card.bottom)
    }

    /**
     * All forty-two chosen, on a 411 dp phone at the tab's least height: beads of 16 dp, every thing in Pick's order after its kind's emoji,
     * the tray taller by its rows past two, the least height as much taller, so the card keeps its room and the tab scrolls by that much.
     */
    @Test
    fun scales_everything_chosen_grows_the_tray_and_the_least_height() {
        showScales(scalesUiState(choice = everyThing), size = DpSize(411.dp, 602.dp))
        val drawn = compose.scalePickDrawn()
        assertEquals("beads of 16 dp", 16f, drawn.bead, 0f)
        assertEquals("every thing, a kind after a kind, in Pick's order", drawnFor(everyThing), drawn.rows.flatten())
        assertTrue("no emoji ends a row: ${drawn.rows}", drawn.rows.none { it.last() in kindMarks.values })
        val growth = (drawn.rows.size * 16f + (drawn.rows.size - 1) * 5f - 45f).dp
        assertTrue("more than two rows: ${drawn.rows.size}", growth > 0.dp)
        assertEquals("the tray's face is 60 dp and its growth", (60.dp + growth).value, compose.trayFace().height.value, 1f)
        val card = compose.onNodeWithTag("notes_stage").getBoundsInRoot().height
        assertTrue("the staff's card is $card, at least what it has at 602 dp with a tray of its own height", card >= 303.dp)
        val scrolls = compose.onAllNodes(hasScrollAction()).fetchSemanticsNodes().mapNotNull { it.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange)?.maxValue?.invoke() }
        val reach = with(compose.density) { growth.toPx() }
        assertTrue("the tab scrolls by the tray's growth, $reach px: $scrolls", scrolls.any { abs(it - reach) <= compose.density.density })
    }

    /** Seven things at the tab's least height: the staff's card is 304 dp, 72 less than without the tray's row, and nothing scrolls. */
    @Test
    fun scales_the_card_keeps_its_room_at_the_least_height() {
        showScales(scalesUiState(choice = sevenThings), size = DpSize(411.dp, 602.dp))
        assertEquals("one row of beads", 1, compose.scalePickDrawn().rows.size)
        val card = compose.onNodeWithTag("notes_stage").getBoundsInRoot().height
        assertEquals("the staff's card at 602 dp", 304f, card.value, 1.5f)
        assertNothingScrolls("at 602 dp")
    }

    /**
     * Thirteen things at the tab's least height on a 411 dp phone: two rows of 20 dp beads, which the tray's own height holds (60 dp, no
     * growth), so the card is as it is with one row, 304 dp, and nothing scrolls (2026-12-08: a tray of one or two rows scrolls nothing new).
     */
    @Test
    fun scales_the_card_keeps_its_room_with_two_rows_at_the_least_height() {
        showScales(scalesUiState(choice = thirteenThings), size = DpSize(411.dp, 602.dp))
        val drawn = compose.scalePickDrawn()
        assertEquals("two rows of beads", 2, drawn.rows.size)
        assertEquals("of 20 dp", 20f, drawn.bead, 0f)
        assertEquals("the tray is its own 60 dp, grown by nothing", 60f, compose.trayFace().height.value, 0.5f)
        val card = compose.onNodeWithTag("notes_stage").getBoundsInRoot().height
        assertEquals("the staff's card at 602 dp", 304f, card.value, 1.5f)
        assertNothingScrolls("at 602 dp")
    }

    /**
     * While Pick is open, on its four pictures and on a page, the tray's row is not there: the title row and the card's top stand where the
     * notes game's picker has them (read in the same test), and the card reaches the tab's foot, as no dots stand under it.
     */
    @Test
    fun scales_the_picker_is_as_it_was() {
        showScales(scalesUiState(choice = sevenThings), size = DpSize(411.dp, 602.dp))
        compose.runOnIdle { state.value = asking() }
        compose.onNodeWithContentDescription("Choose notes").performClick()
        compose.waitForIdle()
        val notesTitle = compose.onNodeWithTag("picker_title_row").getBoundsInRoot()
        val notesCard = compose.onNodeWithTag("notes_stage").getBoundsInRoot()
        compose.onNodeWithText("OK").performClick()
        compose.runOnIdle { state.value = asking().copy(game = NotesGame.SCALES) }
        openScalesPicker()
        for (level in listOf("the four pictures", "the scales' page")) {
            if (level == "the scales' page") {
                compose.onNodeWithTag(tileTag(ScaleKind.SCALE)).performClick()
                letPickSettle()
            }
            compose.onNodeWithTag("scale_pick_tray").assertDoesNotExist()
            assertSameBounds("$level: the title row", notesTitle, compose.onNodeWithTag("picker_title_row").getBoundsInRoot(), tolerance = 0.5f)
            val card = compose.onNodeWithTag("notes_stage").getBoundsInRoot()
            listOf(notesCard.left to card.left, notesCard.top to card.top, notesCard.right to card.right).forEach { (a, b) ->
                assertEquals("$level: the card $card, the notes picker's $notesCard", a.value, b.value, 0.5f)
            }
            assertEquals("$level: the card reaches the tab's foot", (602.dp - 16.dp).value, card.bottom.value, 0.5f)
            assertNothingScrolls(level)
        }
    }

    /**
     * Where the words of the one text that reads "🏆 Amazing!" are drawn across the root, in dp, as its layout has them (not its
     * box, which a fixed width or a weight sets whatever the words take).
     */
    private fun drawnAmazing(): Pair<Dp, Dp> {
        val node = compose.onNodeWithText("🏆 Amazing!", useUnmergedTree = true)
        val layouts = mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { val _ = it(layouts) }
        val layout = layouts.single()
        val box = node.getUnclippedBoundsInRoot()
        return with(node.fetchSemanticsNode().layoutInfo.density) { (box.left + layout.getLineLeft(0).toDp()) to (box.left + layout.getLineRight(0).toDp()) }
    }

    /**
     * The tray's word is drawn at 16 sp at the phone's normal text: its line as wide as the plain word's at 16 sp in the same style, read off
     * the drawn layouts (its box is its room's width whatever size the word takes). At twice the text the plain word grows and the tray's
     * shrinks into its room, whole: drawn as wide as at the normal text, give or take a step of the shrinking.
     */
    @Test
    fun scales_the_trays_word_keeps_its_size_at_normal_text_and_shrinks_whole_at_twice_it_in_every_language() {
        var scale by mutableFloatStateOf(1f)
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(scale)) {
                LocaleProvider(language) {
                    Column {
                        Text(resourcesIn(language).getString(R.string.pick_notes), style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp, lineHeight = 20.sp))
                        NotesContent(state = asking().copy(game = NotesGame.SCALES), actions = NotesActions(), scales = scalesUiState(choice = sevenThings))
                    }
                }
            }
        }
        inEveryLanguage(this::speak) { _, resources ->
            val pickWord = resources.getString(R.string.pick_notes)
            fun drawnWidths(): List<Float> = compose.onAllNodesWithText(pickWord, useUnmergedTree = true).fetchSemanticsNodes().map { node ->
                val layouts = mutableListOf<TextLayoutResult>()
                val _ = node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
                layouts.single().let { it.getLineRight(0) - it.getLineLeft(0) }
            }
            compose.change { scale = 1f }
            val (plain, onTray) = drawnWidths()
            assertEquals("at the normal text the word is drawn as the plain 16 sp word: $onTray px against $plain", plain, onTray, 1f)
            compose.change { scale = 2f }
            val (plainTwice, onTrayTwice) = drawnWidths()
            // The phone scales large text less than in proportion (1.75 times here for 16 sp at twice the text), so "grows" is a half at least.
            assertTrue("the plain word grows: $plain then $plainTwice px", plainTwice >= plain * 1.5f)
            assertTrue("the tray's word keeps to its room: $onTray then $onTrayTwice px", onTrayTwice <= onTray + 1f && onTrayTwice >= onTray * 0.9f)
            assertWhole("the tray's word at twice the text", compose.onAllNodesWithText(pickWord, useUnmergedTree = true)[1], textScale = 2f)
        }
    }

    /** The tray's rows stand in the middle of its face, up and down: one row, two, and four of 16 dp beads in a grown tray. */
    @Test
    fun scales_the_trays_rows_stand_in_the_middle_of_its_face() {
        showScales(scalesUiState(choice = sevenThings))
        val pixel = (1f / compose.onNodeWithTag("scale_pick_tray").fetchSemanticsNode().layoutInfo.density.density).dp
        for ((rows, choice) in listOf(1 to sevenThings, 2 to thirteenThings, 4 to everyThing)) {
            compose.change { scalesUi.value = scalesUiState(choice = choice) }
            assertEquals("$rows rows at 411 dp", rows, compose.scalePickDrawn().rows.size)
            compose.assertRowsInTheMiddleOfTheTray("$rows rows", pixel)
        }
    }

    /**
     * The summary's least height grows with the tray as the question's does: everything chosen at a tab 602 dp tall, the summary's column
     * scrolls by the tray's growth and its card keeps the height it has with seven things, a tray of its own height.
     */
    @Test
    fun scales_the_summarys_least_height_grows_with_the_tray() {
        showScales(scalesUiState(over = true, summaryUp = true, choice = sevenThings), size = DpSize(411.dp, 602.dp))
        val card = compose.onNodeWithTag("notes_stage").getBoundsInRoot().height
        assertNothingScrolls("seven things on the summary at 602 dp")
        compose.change { scalesUi.value = scalesUiState(over = true, summaryUp = true, choice = everyThing) }
        compose.onNodeWithText("Again").assertExists()
        val rows = compose.scalePickDrawn().rows.size
        val growth = (rows * 16f + (rows - 1) * 5f - 45f).dp
        assertTrue("the tray is taller than its own height: $rows rows", growth > 0.dp)
        assertEquals("the card keeps its height", card.value, compose.onNodeWithTag("notes_stage").getBoundsInRoot().height.value, 1f)
        val scrolls = compose.onAllNodes(hasScrollAction()).fetchSemanticsNodes().mapNotNull { it.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange)?.maxValue?.invoke() }
        val reach = with(compose.onNodeWithTag("notes_stage").fetchSemanticsNode().layoutInfo.density) { growth.toPx() }
        assertTrue("the summary's column scrolls by the tray's growth, $reach px: $scrolls", scrolls.any { abs(it - reach) <= 1.5f })
    }

    /**
     * A screen reader hears one button, "Choose scales", as before: the word, the beads' labels and the emoji are hidden from it, and nothing
     * inside names itself.
     */
    @Test
    fun scales_the_tray_is_one_button_named_choose_scales() {
        showScales(scalesUiState(choice = thirteenThings))
        val tray = compose.onNodeWithTag("scale_pick_tray")
        tray.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        assertEquals(listOf("Choose scales"), tray.fetchSemanticsNode().config.getOrNull(ContentDescription))
        val inside = hasAnyAncestor(hasTestTag("scale_pick_tray"))
        val texts = compose.onAllNodes(inside and hasText("", substring = true), useUnmergedTree = true).fetchSemanticsNodes()
        assertEquals("the word and the thirteen labels", 14, texts.size)
        texts.forEach { assertTrue("${it.config[SemanticsProperties.Text]} is hidden", SemanticsProperties.HideFromAccessibility in it.config) }
        assertEquals(emptyList<SemanticsNode>(), compose.onAllNodes(inside and SemanticsMatcher.keyIsDefined(ContentDescription), useUnmergedTree = true).fetchSemanticsNodes())
    }

    /** The tray's cells for a scales game with [choice], row after row: each kind's emoji, then its things' labels. */
    private fun trayCellsFor(choice: ScaleChoice, locale: Locale = Locale.ENGLISH): List<String> {
        showScales(scalesUiState(choice = choice), locale)
        return compose.scalePickDrawn().rows.flatten()
    }

    /**
     * A bead a thing with its label, every one of them, after its kind's emoji (since 2026-12-08: the Pick button showed five and a plain
     * "…" bead): majors capital, minors small, the picker's order (majors first); each bead the key's whole label, its sign too (the final
     * review of 2026-12-03: a first letter alone made F and f♯ minor one bead, and B♭ read "B").
     */
    @Test
    fun scales_the_tray_has_a_bead_a_thing_with_its_label_and_no_plain_bead() {
        assertEquals(listOf("🪜", "G"), trayCellsFor(ScaleChoice.DEFAULT))
        compose.onNodeWithContentDescription("Choose scales").assertIsDisplayed()
        compose.runOnIdle { scalesUi.value = scalesUiState(choice = choiceOf(ScaleKey.E_MINOR)) }
        assertEquals(listOf("🪜", "e"), compose.scalePickDrawn().rows.flatten())
        compose.runOnIdle { scalesUi.value = scalesUiState(choice = choiceOf(ScaleKey.F_SHARP_MINOR, ScaleKey.A_MINOR, ScaleKey.B_FLAT_MAJOR)) }
        assertEquals(listOf("🪜", "B♭", "a", "f♯"), compose.scalePickDrawn().rows.flatten())
        val seven = choiceOf(ScaleKey.C_MAJOR, ScaleKey.G_MAJOR, ScaleKey.D_MAJOR, ScaleKey.A_MAJOR, ScaleKey.E_MAJOR, ScaleKey.F_MAJOR, ScaleKey.A_MINOR)
        compose.runOnIdle { scalesUi.value = scalesUiState(choice = seven) }
        assertEquals("seven keys, seven beads", listOf("🪜", "C", "G", "D", "A", "E", "F", "a"), compose.scalePickDrawn().rows.flatten())
        compose.runOnIdle { scalesUi.value = scalesUiState(choice = everyKey) }
        val all = compose.scalePickDrawn()
        assertEquals("all seventeen", listOf("🪜") + englishKeyLabels, all.rows.flatten())
        assertEquals("in two rows", 2, all.rows.size)
        assertEquals("of 20 dp beads", 20f, all.bead, 0f)
    }

    /**
     * The kinds go in Pick's order, scales, arpeggios, chromatic scales, sevenths (2026-12-04), each after its emoji (2026-12-08): a key's
     * scale and its arpeggio are two beads of the same label under two emoji, a chromatic scale's and a seventh's the note on its sticker.
     */
    @Test
    fun scales_the_trays_beads_of_every_kind_say_their_things_labels() {
        val choice = ScaleChoice(
            setOf(SeventhChord.DOMINANT_IN_B_FLAT, ChromaticScale.FROM_C_SHARP, KeyArpeggio(ScaleKey.E_MINOR), KeyScale(ScaleKey.E_MINOR)),
            setOf(Mode.NATURAL_MINOR),
        )
        assertEquals(listOf("🪜", "e", "🔺", "e", "🌈", "C♯", "🔻", "B♭"), trayCellsFor(choice))
        compose.runOnIdle { scalesUi.value = scalesUiState(choice = choice.toggled(SeventhChord.DIMINISHED_FROM_E_FLAT)) }
        assertEquals(listOf("🪜", "e", "🔺", "e", "🌈", "C♯", "🔻", "B♭", "E♭"), compose.scalePickDrawn().rows.flatten())
    }

    @Test
    fun scales_the_trays_beads_of_every_kind_say_the_croatian_letters() {
        val choice = ScaleChoice(setOf(ChromaticScale.FROM_C_SHARP, SeventhChord.DOMINANT_IN_B_FLAT, SeventhChord.DIMINISHED_FROM_E_FLAT), setOf(Mode.NATURAL_MINOR))
        assertEquals(listOf("🌈", "Cis", "🔻", "B", "Es"), trayCellsFor(choice, Locale.forLanguageTag("hr")))
    }

    @Test
    fun scales_the_trays_beads_say_the_croatian_letters() {
        assertEquals(listOf("🪜", "h"), trayCellsFor(choiceOf(ScaleKey.B_MINOR), Locale.forLanguageTag("hr")))
        compose.onNodeWithContentDescription("Odaberi ljestvice").assertIsDisplayed()
        compose.runOnIdle { scalesUi.value = scalesUiState(choice = choiceOf(ScaleKey.F_SHARP_MINOR, ScaleKey.A_FLAT_MAJOR, ScaleKey.E_FLAT_MAJOR, ScaleKey.B_FLAT_MAJOR)) }
        assertEquals("each bead the key's whole Croatian label", listOf("🪜", "B", "Es", "As", "fis"), compose.scalePickDrawn().rows.flatten())
    }

    /** Seven keys whose labels are the widest: B♭ E♭ A♭ f♯ d g c (B Es As fis d g c). */
    private val widestBeads = choiceOf(
        ScaleKey.B_FLAT_MAJOR, ScaleKey.E_FLAT_MAJOR, ScaleKey.A_FLAT_MAJOR, ScaleKey.F_SHARP_MINOR, ScaleKey.D_MINOR, ScaleKey.G_MINOR, ScaleKey.C_MINOR,
    )

    /**
     * Every bead's label whole in its bead (it shrinks to fit, to a floor in dp, and only a label that cannot fit at the floor widens its
     * bead into a pill: none does on the tray in English and Croatian; in fixed do ("Sol", "Si♭") a label too long at its floor widens its
     * bead into a pill, which the tray counts in its rows), at 20 dp (the widest seven keys) and at 16 (everything chosen), in every
     * language of the app on a 411 and a 360 dp phone at the normal text and at twice it; and every bead and emoji clear of the tray's
     * rounded corners, the tallest tray too (everything chosen in Croatian on a 360 dp phone: six rows).
     */
    private fun assertTheTraysBeadsFit() {
        showScales(scalesUiState(choice = widestBeads), Locale.ENGLISH)
        inEveryLanguage(this::speak) { locale, resources ->
            // English and Croatian as typed, any other language's labels from its own note names, in Pick's order.
            val labels = trayLabels[locale.language]
                ?: ScaleKey.entries.filter { KeyScale(it) in widestBeads.items }.map { scaleKeyLabel(resources, it) }
            assertTheTraysBeadsFitIn(locale, labels)
        }
    }

    private val trayLabels = mapOf(
        "en" to listOf("B♭", "E♭", "A♭", "f♯", "d", "g", "c"),
        "hr" to listOf("B", "Es", "As", "fis", "d", "g", "c"),
    )

    private fun assertTheTraysBeadsFitIn(locale: Locale, labels: List<String>) {
        for (choice in listOf(widestBeads, everyThing)) for (width in listOf(411.dp, 360.dp)) for (scale in listOf(1f, 2f)) {
            compose.change {
                window.value = DpSize(width, 800.dp)
                scalesFontScale.floatValue = scale
                scalesUi.value = scalesUiState(choice = choice)
            }
            val case = "${locale.language}, ${choice.items.size} things at $scale x, $width"
            if (choice == widestBeads) assertEquals(case, listOf("🪜") + labels, compose.scalePickDrawn().rows.flatten())
            val beads = compose.onAllNodesWithTag("scale_pick_bead", useUnmergedTree = true)
            val boxes = beads.fetchSemanticsNodes().indices.map { beads[it].getBoundsInRoot() }
            // Only English and Croatian keep every bead round; a fixed-do label that cannot fit its floor widens its bead into a pill.
            if (locale.language in kept) boxes.forEach { assertEquals("$case: a bead is round, not widened into a pill: $it", it.height.value, it.width.value, 0.5f) }
            val texts = compose.onAllNodes(hasAnyAncestor(hasTestTag("scale_pick_bead")) and hasText("", substring = true), useUnmergedTree = true)
            assertEquals("$case: a label a bead", boxes.size, texts.fetchSemanticsNodes().size)
            texts.fetchSemanticsNodes().indices.forEach { index ->
                val label = texts[index]
                assertWhole("$case: a label on its bead", label)
                val box = label.getBoundsInRoot()
                assertTrue(
                    "$case: the label $box stands inside its bead",
                    boxes.any { box.left >= it.left - 0.5.dp && box.right <= it.right + 0.5.dp && box.top >= it.top - 0.5.dp && box.bottom <= it.bottom + 0.5.dp },
                )
            }
            assertCellsClearOfTheEnds(case, compose.trayFace(), compose.trayCells())
        }
    }

    @Test
    fun scales_the_trays_beads_fit_and_clear_its_corners_in_every_language() = assertTheTraysBeadsFit()

    /**
     * In fixed do a label can be too long for a small bead at its floor and widens it into a pill ("Sol", "Si♭"): the tray counts the pill's
     * width in its rows (2026-12-17, four more languages), so every row still ends inside the tray and clear of its corners, at 20 and 16 dp
     * on a 411 and a 360 dp phone, at the normal text and at twice it.
     */
    @Test
    fun scales_the_trays_rows_of_spanish_beads_stay_inside_it() {
        showScales(scalesUiState(choice = widestBeads), Locale.forLanguageTag("es"))
        for (choice in listOf(widestBeads, everyThing)) for (width in listOf(411.dp, 360.dp)) for (scale in listOf(1f, 2f)) {
            compose.change {
                window.value = DpSize(width, 800.dp)
                scalesFontScale.floatValue = scale
                scalesUi.value = scalesUiState(choice = choice)
            }
            val case = "es, ${choice.items.size} things at $scale x, $width"
            compose.assertRowsEndInsideTheTray(case)
            assertCellsClearOfTheEnds(case, compose.trayFace(), compose.trayCells())
        }
    }

    /**
     * A solid bead for a learned key and its pale tint for one that is not yet, by pixels (a device's: the JVM draws no such picture). The
     * round's own thing, G major here, is ringed, and the ring is drawn over its neighbors (`zIndex`), so its bead stands last among the
     * tray's beads in the semantics tree: the beads are taken left to right, as the tray lays them out.
     */
    @Test
    fun scales_the_trays_beads_are_solid_only_for_learned_keys() {
        needsDevice()
        showScales(
            scalesUiState(
                choice = choiceOf(ScaleKey.G_MAJOR, ScaleKey.D_MAJOR),
                progress = ScaleProgress(mapOf(KeyScale(ScaleKey.G_MAJOR) to 5, KeyScale(ScaleKey.D_MAJOR) to 2)),
            ),
        )
        compose.assertGMajorIsSolidAndDMajorItsTint("the tray", compose.density.density)
    }

    /**
     * The plain bead's dots rest on the baseline of a line centered in the bead, so they sit low: its label is lifted, a letter's is not. The
     * tray never shows one (2026-12-08): Pick's Scales tile does, its beads ending in the plain one when more are chosen than it holds.
     */
    @Test
    fun scales_the_plain_beads_dots_are_lifted_to_the_beads_middle() {
        showScales(scalesUiState(choice = everyKey))
        openScalesPicker()
        val row = compose.onNodeWithTag("pick_dots", useUnmergedTree = true).getBoundsInRoot()
        val middle = (row.top + row.bottom) / 2
        fun centerOf(text: String): Dp = compose.onNodeWithText(text, useUnmergedTree = true).getBoundsInRoot().let { (it.top + it.bottom) / 2 }
        val lift = middle - centerOf("…")
        assertTrue("the dots' box is $lift above the bead's middle, an eighth of the bead (${row.height / 8}) and not less", abs((lift - row.height / 8).value) <= 0.5f)
        assertTrue("a letter stands on the bead's middle: ${centerOf("C")} against $middle", abs((centerOf("C") - middle).value) <= 0.5f)
    }

    /**
     * Every row's label is one size at any text size ("Dur" and "Mol" had once grown to twice the size of "Mol kao" and "Koliko
     * daleko"), and since the final review of 2026-12-03 that size grows with the phone's text from 13 sp and the five shrink
     * together to the size the longest needs (a floor in dp under it), where a size fixed in dp never grew for a child who reads
     * large text. At twice the text no label is smaller than at the normal one, `grows` says whether these words have room to
     * grow (English's short ones do), and every label stays whole, in every language of the app. The labels that stand on one line are as tall as one another,
     * as the two that stand on two (a line's height differs a little between a paragraph of one line and of two).
     */
    private fun assertTheRowLabelsAreOneSize() {
        showScales(scalesUiState(choice = everyKey), Locale.ENGLISH, DpSize(360.dp, 800.dp))
        inEveryLanguage(this::speak, recover = this::closePickAfterAMiss) { locale, resources ->
            compose.change { scalesFontScale.floatValue = 1f }
            val ok = resources.getString(R.string.choose_notes_done)
            // Only English's short words have the room to grow with the text.
            theRowLabelsAreOneSize(resources.getString(R.string.choose_scales), rowWordsIn(resources), grows = locale.language == "en")
            // Pick is closed again for the next language: OK on the page goes to the four pictures, and OK there closes Pick.
            pressPickOk(ok)
            pressPickOk(ok)
        }
    }

    private fun theRowLabelsAreOneSize(pick: String, rows: List<String>, grows: Boolean) {
        openScalesPage(ScaleKind.SCALE, pick)
        fun heights(): List<Pair<Int, Dp>> = rows.map { word ->
            val layout = layoutOf(word)
            layout.lineCount to with(layout.layoutInput.density) { layout.multiParagraph.height.toDp() / layout.lineCount }
        }
        fun assertOneSize(at: String, sizes: List<Pair<Int, Dp>>) = sizes.groupBy { it.first }.forEach { (lines, labels) ->
            assertTrue("$at: the labels of $lines lines are one size, a line of each is ${labels.map { it.second }}", labels.all { abs((it.second - labels.first().second).value) <= 0.2f })
        }
        val normal = heights()
        assertOneSize("normal text", normal)
        compose.change { scalesFontScale.floatValue = 2f }
        val twice = heights()
        assertOneSize("twice the text", twice)
        rows.indices.forEach { i ->
            assertTrue("\"${rows[i]}\" is ${normal[i]} a line at the normal text and ${twice[i]} at twice: no smaller", twice[i].second >= normal[i].second - 0.2.dp)
        }
        if (grows) assertTrue("the labels grow with the text: ${rows.zip(normal)} then ${rows.zip(twice)}", twice.maxOf { it.second } >= normal.maxOf { it.second } + 1.dp)
        rows.forEach { assertWhole("\"$it\" at twice the text", compose.onNodeWithText(it, useUnmergedTree = true), textScale = 2f) }
    }

    @Test
    fun scales_the_row_labels_are_one_size_at_any_text_size_in_every_language() = assertTheRowLabelsAreOneSize()

    @Test
    fun scales_pick_words_whole_at_twice_the_text_on_a_411_dp_phone_in_every_language() {
        showScales(scalesUiState(choice = everyKey, progress = everyKeyLearned), Locale.ENGLISH, DpSize(411.dp, 800.dp), fontScale = 2f)
        inEveryLanguage(this::speak, recover = this::closePickAfterAMiss) { _, resources ->
            val ok = resources.getString(R.string.choose_notes_done)
            openScalesPage(ScaleKind.SCALE, resources.getString(R.string.choose_scales))
            (rowWordsIn(resources) + chipWordsIn(resources) + keyLabelsIn(resources) + ok).forEach { word ->
                assertWhole("\"$word\" at twice the text on 411 dp", compose.onNodeWithText(word, useUnmergedTree = true), textScale = 2f)
            }
            pressPickOk(ok)
            pressPickOk(ok)
        }
    }

    /**
     * The picker at the tab's minimum, [size] with the card 430 dp tall when the dots stand aside: nothing scrolls, nothing is
     * squeezed (OK is the big button's 84 dp, a chip is 32, a sticker 36 dp and more and 40 wide: a column that overflows a
     * card squeezes the last of its parts to what is left, so the sizes are looked at, not only the places), and the chip row,
     * OK with its shadow and the stars that hang 10 dp over the top row's keys and 9 beside the last column's all stand
     * inside the card, its 3 dp outline clear. `chips` are the three chip words of `locale`.
     */
    private fun assertThePickerFitsTheTab(size: DpSize, fontScale: Float = 1f) {
        showScales(scalesUiState(choice = everyKey, progress = everyKeyLearned), Locale.ENGLISH, size, fontScale)
        inEveryLanguage(this::speak, recover = this::closePickAfterAMiss) { locale, resources ->
            val ok = resources.getString(R.string.choose_notes_done)
            thePickerFitsTheTab(locale, size, resources.getString(R.string.choose_scales), ok, chipWordsIn(resources), fontScale)
            pressPickOk(ok)
            pressPickOk(ok)
        }
    }

    private fun thePickerFitsTheTab(locale: Locale, size: DpSize, pick: String, ok: String, chips: List<String>, fontScale: Float) {
        openScalesPage(ScaleKind.SCALE, pick)
        val where = "at $size, ${locale.language}, $fontScale x"
        compose.onAllNodes(hasScrollAction()).fetchSemanticsNodes().forEach { node ->
            val range = node.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange)
            assertEquals("$where: a scroll that has room to go: $node", 0f, range?.maxValue?.invoke() ?: 0f, 0f)
        }
        val stage = compose.onNodeWithTag("notes_stage").getUnclippedBoundsInRoot()
        val inner = DpRect(stage.left + OutlineWidth, stage.top + OutlineWidth, stage.right - OutlineWidth, stage.bottom - OutlineWidth)
        fun assertInside(what: String, box: DpRect, hang: Dp = 0.dp) {
            assertTrue(
                "$where: $what $box (and $hang under it) is not inside the card's inner box $inner",
                box.left >= inner.left - 0.5.dp && box.right <= inner.right + 0.5.dp && box.top >= inner.top - 0.5.dp && box.bottom + hang <= inner.bottom + 0.5.dp,
            )
        }
        fun assertSize(what: String, box: DpRect, height: Dp) =
            assertTrue("$where: $what is ${box.height} tall, it is $height when nothing is squeezed", abs((box.height - height).value) <= 0.5f)
        val okBox = compose.onNodeWithText(ok).getUnclippedBoundsInRoot()
        assertInside("OK", okBox, hang = 8.dp)
        assertSize("OK", okBox, BigActionHeight)
        chips.forEach { assertSize("the chip \"$it\"", compose.onNodeWithText(it).getUnclippedBoundsInRoot(), 32.dp) }
        assertInside("the last chip", compose.onNodeWithText(chips.last()).getUnclippedBoundsInRoot(), hang = 3.dp)
        val stars = compose.onAllNodesWithTag("key_star", useUnmergedTree = true).fetchSemanticsNodes()
        assertEquals("$where: a star on each of the seventeen keys", 17, stars.size)
        fun dp(node: SemanticsNode): DpRect = with(compose.density) {
            node.boundsInRoot.let { DpRect(it.left.toDp(), it.top.toDp(), it.right.toDp(), it.bottom.toDp()) }
        }
        stars.forEach { assertInside("a star", dp(it)) }
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(ScaleStickerDrawnKey)).fetchSemanticsNodes().forEach { node ->
            val box = dp(node)
            assertTrue("$where: a sticker $box is narrower than 40 dp", box.width >= 40.dp - 0.5.dp)
            assertTrue("$where: a sticker $box is shorter than 36 dp", box.height >= 36.dp - 0.5.dp)
        }
    }

    @Test
    fun scales_pick_fits_the_tab_at_its_minimum_in_every_language() = assertThePickerFitsTheTab(DpSize(411.dp, 602.dp))

    @Test
    fun scales_pick_fits_the_tab_at_its_minimum_in_every_language_on_a_360_dp_phone() = assertThePickerFitsTheTab(DpSize(360.dp, 602.dp))

    @Test
    fun scales_pick_still_fits_at_twice_the_text_at_the_minimum_in_every_language() = assertThePickerFitsTheTab(DpSize(360.dp, 602.dp), fontScale = 2f)

    /**
     * A sticker is as tall as the room allows, up to the drawing's size: 36 dp and more at the minimum (the most, 46, since the rows Play
     * and How far went on 2026-12-04), the most where there is room to spare.
     */
    @Test
    fun scales_pick_stickers_grow_with_the_room_up_to_the_drawings_size() {
        showScales(scalesUiState(choice = everyKey), size = DpSize(411.dp, 602.dp))
        openScalesPage(ScaleKind.SCALE)
        fun stickerHeight(): Dp = with(compose.density) { compose.onAllNodes(SemanticsMatcher.keyIsDefined(ScaleStickerDrawnKey)).fetchSemanticsNodes().first().boundsInRoot.height.toDp() }
        val heights = listOf(602.dp, 692.dp, 800.dp, 855.dp).map { height ->
            compose.change { window.value = DpSize(411.dp, height) }
            stickerHeight()
        }
        assertTrue("a sticker is at least 36 dp tall at the minimum: $heights", heights.first() >= 36.dp - 0.5.dp)
        assertTrue("a sticker never shrinks as the room grows: $heights", heights.zipWithNext().all { (low, high) -> high >= low - 0.5.dp })
        assertTrue("a sticker is no taller than 46 dp: $heights", heights.all { it <= 46.dp + 0.5.dp })
        assertTrue("there is room for the most at 855 dp: $heights", abs((heights[3] - 46.dp).value) <= 0.5f)
    }

    /** By night the staff's lines are the text color on the dark card, and a head's ink edge stands against it (the real screen, not the staff alone). */
    @Test
    fun scales_the_screen_by_night() {
        needsDevice()
        val scales = scalesUiState(key = ScaleKey.G_MAJOR, played = 3)
        showScales(scales, dark = true)
        val staffNode = compose.onNodeWithContentDescription("Your scale")
        val image = staffNode.captureToImage().toPixelMap()
        val bounds = staffNode.getBoundsInRoot()
        val d = image.width / bounds.width.value
        val frame = ScaleStaffGeometry.frame(bounds.height.value, ScaleStaffGeometry.places(scales.round.notes))
        val colors = DarkFluteColors
        // Between the lines, clear of every part: the card's own dark.
        val room = image[((bounds.width.value - 12f) * d).roundToInt(), (frame.yOf(StaffNotes.LINE_POSITIONS[1] + 1) * d).roundToInt()]
        assertTrue("the card is dark: $room", room.isNear(colors.card, 0.05f))
        // A line, at the same x: the text color.
        val line = (-1..1).map { dy -> image[((bounds.width.value - 12f) * d).roundToInt(), ((frame.yOf(StaffNotes.LINE_POSITIONS[1]) + dy * 0.5f) * d).roundToInt()] }
        assertTrue("the staff's lines are the text color ${colors.text}: $line", line.any { it.isNear(colors.text, 0.08f) })
        // The second head's ink edge, read along its middle across its left and right.
        val key = ScaleNotes.keyFor(scales.turn.scale)
        val x = ScaleStaffGeometry.firstColumnX(bounds.width.value, key) + ScaleStaffGeometry.COLUMN_STEP
        val y = frame.yOf(scaleA4.place)
        val reach = ScaleStaffGeometry.headHalfWidth(frame.lineGap) + 2f
        val window = (-12..12).flatMap { dx -> (-4..4).map { dy -> image[((x + dx * reach / 12) * d).roundToInt(), ((y + dy * 0.4f) * d).roundToInt()] } }
        assertTrue("an ink edge round the head, on the dark card", window.any { it.isNear(colors.outline, 0.08f) })
    }
}
