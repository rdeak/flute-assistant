// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import android.view.ViewConfiguration
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import hr.bertlab.fluteassistant.domain.notes.NotesGame
import hr.bertlab.fluteassistant.domain.notes.ScaleChoice
import hr.bertlab.fluteassistant.domain.notes.ScaleItem
import hr.bertlab.fluteassistant.domain.notes.ScaleItems
import hr.bertlab.fluteassistant.domain.notes.ScaleKey
import hr.bertlab.fluteassistant.domain.notes.ScaleKind
import hr.bertlab.fluteassistant.domain.notes.ScaleProgress
import hr.bertlab.fluteassistant.domain.scales.Mode
import hr.bertlab.fluteassistant.domain.scales.Span
import hr.bertlab.fluteassistant.ui.common.BackKey
import hr.bertlab.fluteassistant.ui.common.LocaleProvider
import hr.bertlab.fluteassistant.ui.common.Phone
import hr.bertlab.fluteassistant.ui.common.SidewaysHost
import hr.bertlab.fluteassistant.ui.common.change
import org.junit.Assert.assertEquals
import java.util.Locale

/** The three phones the sideways layouts are drawn for: 915 x 411, 800 x 360 and 640 x 360 dp. */
internal val threePhones = listOf(Phone(915, 411), Phone(800, 360), Phone(640, 360))

/**
 * Test helper: the notes tab on the scales game on a phone on its side, for the sideways screen tests (`NotesSidewaysTest`'s scales cases
 * and `ScalesPickSidewaysTest`, Pick on its side): what a test changes while the tab is up ([phone], a turn through [sideways], [language],
 * [textScale], the game's state [ui]), what the tab asked for, and the steps and lookups those tests share.
 */
internal class ScalesOnItsSide(private val rule: ComposeContentTestRule) {

    var phone by mutableStateOf(Phone(915, 411))
    var sideways by mutableStateOf(true)
    var language: Locale by mutableStateOf(Locale.ENGLISH)
    var textScale by mutableStateOf(1f)

    /** The phone's Back, as the tests press it. */
    val back = BackKey()

    /** The density `SidewaysHost` forces on the content now: what a dp comes to in pixels, and so how a dp length is rounded. */
    var density = 1f
        private set

    /** The scales game's state while the tab is up; a test sets its value to change it. */
    lateinit var ui: MutableState<ScaleUiState>
        private set

    /** What the tab asked for: Again, a practice note, a way back to the grid, the staff on screen or not, a thing or a form switched, the name button. */
    var playAgainRequests = 0
        private set
    val toggled = mutableListOf<Int>()
    val closed = mutableListOf<String>()
    val onScreen = mutableListOf<Boolean>()
    val itemsToggled = mutableListOf<ScaleItem>()
    val formsToggled = mutableListOf<Mode>()
    var furthers = 0
        private set

    /** D major over two octaves (29 notes) with [played] of them played: what the gate's pictures show. */
    fun question(played: Int = 9) = scalesUiState(key = ScaleKey.D_MAJOR, span = Span.TWO_OCTAVES, played = played)

    fun summary() = scalesUiState(key = ScaleKey.D_MAJOR, span = Span.TWO_OCTAVES, over = true, summaryUp = true, firstTries = 26)

    /** Every key's scale chosen and learned: the fullest Scales page, and the most that hangs over a sticker. */
    val everyScaleKey = scalesUiState(
        key = ScaleKey.D_MAJOR, span = Span.TWO_OCTAVES, played = 9,
        choice = ScaleChoice(ScaleItems.of(ScaleKind.SCALE).toSet(), ScaleChoice.FORMS.toSet()),
        progress = ScaleProgress(ScaleItems.of(ScaleKind.SCALE).associateWith { ScaleProgress.LEARNED_AT }),
    )

    /** Something chosen of every kind, every thing learned: every tile has beads, every page its stickers with their stars. */
    val everything = scalesUiState(
        key = ScaleKey.D_MAJOR, span = Span.TWO_OCTAVES, played = 9,
        choice = ScaleChoice(ScaleItems.ALL.toSet(), ScaleChoice.FORMS.toSet()),
        progress = ScaleProgress(ScaleItems.ALL.associateWith { ScaleProgress.LEARNED_AT }),
    )

    /**
     * The three phones the layout was drawn for and a 640 dp phone with a camera cutout. The window is called sideways at its full 640
     * dp and `MainFrame` takes the cutout off the tab's width afterwards (`EndCutout`, about 45 dp: the emulator's hole), so the app gives
     * the tab what a 595 x 360 dp window gives, a card of 387 dp and 381 inside, and the words and Pick are held to that too.
     */
    val phones = threePhones + Phone(595, 360)

    /** The tab's round: it only says which game is open (the scales game's own state is [ui]). */
    private val round = asking(60).copy(game = NotesGame.SCALES)

    /** The tab on the scales game on its side, [initial] its state, in [language] at [textScale] (both may change while it is up). */
    fun show(initial: ScaleUiState = question(), at: Phone = Phone(915, 411)) {
        phone = at
        ui = mutableStateOf(initial)
        rule.setContent {
            LocaleProvider(language) {
                back.Watch()
                SidewaysHost(width = phone.width, height = phone.height, fontScale = textScale, sideways = sideways) {
                    val forced = LocalDensity.current.density
                    SideEffect { density = forced }
                    NotesContent(
                        state = round,
                        actions = NotesActions(
                            onPlayAgain = { playAgainRequests++ },
                            onTogglePracticeNote = { toggled += it },
                            onCloseGame = { closed += it },
                            onScaleOnScreen = { onScreen += it },
                            onToggleScaleItem = { itemsToggled += it },
                            onToggleScaleForm = { formsToggled += it },
                            onScaleFurther = { furthers++ },
                        ),
                        scales = ui.value,
                    )
                }
            }
        }
    }

    /** The phone becomes [each], the tab staying up. */
    fun on(each: Phone) {
        rule.change { phone = each }
    }

    fun pick(): SemanticsNodeInteraction = rule.onNodeWithContentDescription("Choose scales")

    fun word(text: String): SemanticsNodeInteraction = rule.onNodeWithText(text)

    fun backKey(description: String): SemanticsNodeInteraction = rule.onNodeWithContentDescription(description)

    fun card(tag: String = "scales_card"): SemanticsNodeInteraction = rule.onNodeWithTag(tag)

    fun staffDrawn() = rule.onNodeWithContentDescription("Your scale").fetchSemanticsNode().config[ScaleStaffDrawnKey]

    /** The ⬅️ on Pick's four pictures, which closes Pick. */
    val backToGame = "Back to the game"

    /** What a double tap lasts: a level of Pick takes no touch for that long after it comes up, on its side as upright. */
    val doubleTapMillis = ViewConfiguration.getDoubleTapTimeout().toLong()

    /** A level of Pick that came up (the four pictures, a page) takes no touch for a double tap's time: a test that taps it lets that pass. */
    fun letPickSettle() = rule.mainClock.advanceTimeBy(doubleTapMillis + 100)

    /** Opens Pick, on its four pictures, and lets a double tap's time pass. */
    fun openPicker() {
        pick().performClick()
        rule.waitForIdle()
        letPickSettle()
    }

    /** Opens Pick and then the page of [kind] from its tile, and lets the page stand a double tap's time. */
    fun openPage(kind: ScaleKind) {
        openPicker()
        rule.onNodeWithTag(tileTag(kind)).performClick()
        rule.waitForIdle()
        letPickSettle()
    }

    /** OK in the column, [ok] in the screen's language, and the double tap's time after it, for the level that comes up. */
    fun pressOk(ok: String = "OK") {
        word(ok).performClick()
        rule.waitForIdle()
        letPickSettle()
    }

    fun tileTag(kind: ScaleKind) = "scale_tile_${kind.name}"

    fun stickerTag(item: ScaleItem) = "scale_sticker_${item.kind.name}_${item.storedName}"

    fun stickerCount(): Int = rule.onAllNodes(SemanticsMatcher.keyIsDefined(ScaleStickerDrawnKey)).fetchSemanticsNodes().size

    /** The four pictures' title in the card, its 🎒 drawn as a picture before it. */
    val picturesTitle = "What shall we play?"

    /** On its side a tile's word stands under its emoji (2026-12-04), so it is the bare word: the page's title. */
    val tileWords = listOf("Scales", "Arpeggios", "Chromatic", "Sevenths")
    val tileWordsHr = listOf("Ljestvice", "Akordi", "Kromatske", "Septakordi")

    /** Pick stands on its four pictures: its title, the four tiles and no sticker of any page. */
    fun assertOnTheFourPictures(case: String) {
        word(picturesTitle).assertIsDisplayed()
        ScaleKind.entries.forEach { rule.onNodeWithTag(tileTag(it)).assertIsDisplayed() }
        assertEquals("$case: a sticker shows, so a page is open", 0, stickerCount())
        ScaleItems.ALL.forEach { rule.onNodeWithTag(stickerTag(it)).assertDoesNotExist() }
    }

    /**
     * The box of a node drawn under a density of its own (a tile's staff, drawn at a scale), in the host's dp: worked out from its pixels,
     * as both `getUnclippedBoundsInRoot` and `getBoundsInRoot` count in the node's own dp there.
     */
    fun boundsInHostDp(tag: String): DpRect {
        val px = rule.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        return DpRect((px.left / density).dp, (px.top / density).dp, (px.right / density).dp, (px.bottom / density).dp)
    }
}
