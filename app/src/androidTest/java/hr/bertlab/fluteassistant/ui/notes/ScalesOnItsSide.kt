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
import hr.bertlab.fluteassistant.domain.listen.MicAccess
import hr.bertlab.fluteassistant.domain.notes.NotesGame
import hr.bertlab.fluteassistant.domain.notes.ScaleItem
import hr.bertlab.fluteassistant.domain.notes.ScaleItems
import hr.bertlab.fluteassistant.domain.notes.ScaleKey
import hr.bertlab.fluteassistant.domain.notes.ScaleKind
import hr.bertlab.fluteassistant.domain.notes.ScaleProgress
import hr.bertlab.fluteassistant.domain.scales.Span
import hr.bertlab.fluteassistant.ui.common.BackKey
import hr.bertlab.fluteassistant.ui.common.LocaleProvider
import hr.bertlab.fluteassistant.ui.common.Phone
import hr.bertlab.fluteassistant.ui.common.SidewaysGeometry
import hr.bertlab.fluteassistant.ui.common.SidewaysHost
import hr.bertlab.fluteassistant.ui.common.change
import org.junit.Assert.assertEquals
import java.util.Locale

/** The three phones the sideways layouts are drawn for: 915 x 411, 800 x 360 and 640 x 360 dp. */
internal val threePhones = listOf(Phone(915, 411), Phone(800, 360), Phone(640, 360))

/**
 * Test helper: the notes tab on the scales game on a phone on its side, or upright ([stand]), for `NotesSidewaysTest`'s scales cases and
 * `ScaleStepsTest`: what a test changes while the tab is up ([phone], a turn through [sideways], [language], [textScale], the game's state
 * [ui]), what the tab asked for, and the lookups those tests share. The game's steps work as the view model has them: a picture opens its
 * stickers, a sticker its round, a chip chooses, and a way back goes one step.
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

    /** What the phone says of the microphone. */
    var microphone by mutableStateOf(MicAccess(granted = true))

    /** What the tab asked for: Again, a practice note, a way back to the grid, the staff on screen or not, a sticker played, the name button. */
    var playAgainRequests = 0
        private set
    val toggled = mutableListOf<Int>()
    val closed = mutableListOf<String>()
    val onScreen = mutableListOf<Boolean>()
    val itemsPlayed = mutableListOf<ScaleItem>()
    var furthers = 0
        private set

    /** The microphone card's Yes. */
    var microphoneAsked = 0
        private set

    /** D major over two octaves (29 notes) with [played] of them played: what the gate's pictures show. */
    fun question(played: Int = 9) = scalesUiState(key = ScaleKey.D_MAJOR, span = Span.TWO_OCTAVES, played = played)

    fun summary() = scalesUiState(key = ScaleKey.D_MAJOR, span = Span.TWO_OCTAVES, over = true, summaryUp = true, firstTries = 26)

    /** Every thing learned: the stickers with all their stars, the most that hangs over one. */
    val allLearned = ScaleProgress(ScaleItems.ALL.associateWith { ScaleProgress.LEARNED_AT })

    /**
     * The three phones the layout was drawn for and a 640 dp phone with a camera cutout. The window is called sideways at its full 640
     * dp and `MainFrame` takes the cutout off the tab's width afterwards (`EndCutout`, about 45 dp: the emulator's hole), so the app gives
     * the tab what a 595 x 360 dp window gives, a card of 387 dp and 381 inside, and the words and the stickers are held to that too.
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
                            onOpenScalePage = { ui.value = ui.value.copy(page = it) },
                            onPlayScale = {
                                itemsPlayed += it
                                ui.value = scalesUiState(item = it, progress = ui.value.progress, choice = ui.value.choice)
                            },
                            onChooseScaleForm = { ui.value = ui.value.copy(choice = ui.value.choice.withForm(it)) },
                            onScaleBack = ::stepBack,
                            onMicrophoneNotNow = { stepBack("not_now") },
                            onRequestMicrophone = { microphoneAsked++ },
                            onScaleFurther = { furthers++ },
                        ),
                        scales = ui.value,
                        microphone = microphone,
                    )
                }
            }
        }
    }

    private fun stepBack(via: String) {
        val now = ui.value
        when {
            now.playing -> ui.value = now.copy(playing = false)
            now.page != null -> ui.value = now.copy(page = null)
            else -> closed += via
        }
    }

    /** The phone becomes [each], the tab staying up. */
    fun on(each: Phone) {
        rule.change { phone = each }
    }

    /** The phone stands upright from now on (or when the tab comes up), its content [width] x [height] dp: the host takes a rail off. */
    fun stand(width: Int, height: Int) {
        sideways = false
        phone = Phone(width + SidewaysGeometry.railWidth(height.toFloat()).toInt(), height)
    }

    fun word(text: String): SemanticsNodeInteraction = rule.onNodeWithText(text)

    fun backKey(description: String): SemanticsNodeInteraction = rule.onNodeWithContentDescription(description)

    fun card(tag: String = "scales_card"): SemanticsNodeInteraction = rule.onNodeWithTag(tag)

    fun staffDrawn() = rule.onNodeWithContentDescription("Your scale").fetchSemanticsNode().config[ScaleStaffDrawnKey]

    /** What a double tap lasts: the pictures, the stickers and a round from a sticker take no touch for that long after they come up. */
    val doubleTapMillis = ViewConfiguration.getDoubleTapTimeout().toLong()

    /** Lets a double tap's time pass, for a test that taps what has just come up. */
    fun letSettle() = rule.mainClock.advanceTimeBy(doubleTapMillis + 100)

    /** A tap on what [tag] names, once it takes touches. */
    fun tap(tag: String) {
        letSettle()
        rule.onNodeWithTag(tag).performClick()
        rule.waitForIdle()
    }

    fun tileTag(kind: ScaleKind) = "scale_tile_${kind.name}"

    fun stickerTag(item: ScaleItem) = "scale_sticker_${item.kind.name}_${item.storedName}"

    fun stickerCount(): Int = rule.onAllNodes(SemanticsMatcher.keyIsDefined(ScaleStickerDrawnKey)).fetchSemanticsNodes().size

    /** The four pictures' title, its 🎒 drawn as a picture before it. */
    val picturesTitle = "What shall we play?"

    /** The four pictures stand: their title, the four tiles and no sticker. */
    fun assertOnThePictures(case: String) {
        word(picturesTitle).assertIsDisplayed()
        ScaleKind.entries.forEach { rule.onNodeWithTag(tileTag(it)).assertIsDisplayed() }
        assertEquals("$case: a sticker shows", 0, stickerCount())
    }

    /** [kind]'s stickers stand, every one of them and no other, and no tile. */
    fun assertOnTheStickers(kind: ScaleKind, case: String) {
        assertEquals("$case: $kind's stickers (page ${ui.value.page}, playing ${ui.value.playing})", ScaleItems.of(kind).size, stickerCount())
        ScaleItems.of(kind).forEach { rule.onNodeWithTag(stickerTag(it)).assertIsDisplayed() }
        ScaleKind.entries.forEach { rule.onNodeWithTag(tileTag(it)).assertDoesNotExist() }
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
