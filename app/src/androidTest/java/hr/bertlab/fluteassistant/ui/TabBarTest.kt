// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onChildren
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.bertlab.fluteassistant.ui.common.LocaleProvider
import hr.bertlab.fluteassistant.ui.common.UprightHost
import hr.bertlab.fluteassistant.ui.common.assertTabFits
import hr.bertlab.fluteassistant.ui.common.assertTabsStandAlike
import hr.bertlab.fluteassistant.ui.common.needsDevice
import hr.bertlab.fluteassistant.ui.theme.DarkFluteColors
import hr.bertlab.fluteassistant.ui.theme.FluteAssistantTheme
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The upright tab bar with five tabs (since 2026-11-17): every word whole at every phone width and text size. */
@RunWith(AndroidJUnit4::class)
class TabBarTest {

    @get:Rule
    val compose = createComposeRule()

    private var selected by mutableStateOf(AppTab.FLUTE)
    private var width by mutableStateOf(412)
    private var scale by mutableStateOf(1f)
    private var locale by mutableStateOf(Locale.ENGLISH)

    private fun show() {
        compose.setContent {
            LocaleProvider(locale) {
                UprightHost(DpSize(width.dp, 120.dp), scale) {
                    // At its own height, as the Scaffold's bottom bar lays it out: the host alone would stretch it, its cells
                    // 78 dp tall instead of 66, where a tab has room it does not have on a phone.
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                        TabBar(selected = selected, onSelect = { selected = it }, drumBeating = false, beatPulse = 0L)
                    }
                }
            }
        }
    }

    @Test
    fun shows_the_five_tabs_in_order() {
        show()
        val words = TAB_WORDS
        val tabs = words.map { compose.onNodeWithText(it).assertIsDisplayed().getUnclippedBoundsInRoot() }
        tabs.zipWithNext().forEach { (left, right) -> assertTrue("$left before $right", right.left >= left.right) }
    }

    @Test
    fun tapping_fingers_selects_it() {
        show()
        compose.onNodeWithText("Fingers").performClick()
        assertEquals(AppTab.FINGERS, selected)
        compose.onNodeWithText("Fingers").assertIsSelected()
    }

    /**
     * Every tab fits its cell: its word whole, under its pill, its picture in the pill (`assertTabFits`). It reports
     * every miss in the grid at once, not only the first, so a change to one size shows all it moves (2026-11-25).
     */
    @Test
    fun every_word_is_whole_at_every_width_and_text_size() {
        show()
        val words = mapOf(
            Locale.ENGLISH to TAB_WORDS,
            Locale.forLanguageTag("hr") to TAB_WORDS_HR,
        )
        val misses = mutableListOf<String>()
        for (w in listOf(320, 360, 412)) for (s in listOf(1f, 1.5f, 2f)) for ((language, list) in words) {
            compose.runOnIdle {
                width = w
                scale = s
                locale = language
            }
            compose.waitForIdle()
            AppTab.entries.zip(list).forEach { (tab, word) ->
                runCatching { compose.assertTabFits(tab, word, case = "$w dp, text $s, ${language.language}: ") }
                    .onFailure { misses += it.message ?: it.toString() }
            }
        }
        assertTrue("${misses.size} misses:\n${misses.joinToString("\n")}", misses.isEmpty())
    }

    /**
     * Every tab stands on the same lines, its picture at one height and its word on one baseline, at every width and
     * text size (2026-11-28, `assertTabsStandAlike`): a word drawn smaller than its neighbours stands on their baseline
     * and keeps its picture where theirs are. Until then a cell centred its own picture and word, so English
     * "Metronome", a tenth smaller on a 412 dp phone, stood higher and its drum lower, and more so at large text.
     */
    @Test
    fun every_tab_stands_on_the_same_lines_at_every_width_and_text_size() {
        show()
        val misses = mutableListOf<String>()
        for (w in listOf(320, 360, 412)) for (s in listOf(1f, 1.5f, 2f)) for (language in listOf(Locale.ENGLISH, Locale.forLanguageTag("hr"))) {
            compose.runOnIdle {
                width = w
                scale = s
                locale = language
            }
            compose.waitForIdle()
            runCatching { compose.assertTabsStandAlike(tabWords(language), case = "$w dp, text $s, ${language.language}: ") }
                .onFailure { misses += it.message ?: it.toString() }
        }
        assertTrue("${misses.size} misses:\n${misses.joinToString("\n")}", misses.isEmpty())
    }

    /**
     * The pill is laid out for every tab and filled only for the open one (the user's pick B, 2026-11-25), so opening
     * another tab moves no picture and no word.
     */
    @Test
    fun nothing_moves_when_another_tab_opens() {
        show()
        fun places() = AppTab.entries.zip(TAB_WORDS).map { (tab, word) ->
            compose.onNodeWithTag(tabPillTag(tab), useUnmergedTree = true).getUnclippedBoundsInRoot() to
                compose.onNodeWithText(word, useUnmergedTree = true).getUnclippedBoundsInRoot()
        }
        val flute = places()
        compose.runOnIdle { selected = AppTab.METRONOME }
        compose.waitForIdle()
        assertEquals(flute, places())
    }

    /**
     * At the top of its hop the drum stands 8 dp higher than at rest (`hopOnBeat`), above its pill's top: it is drawn
     * whole there, as the pill only fills and outlines and does not clip it (2026-11-25, the first renders cut its sticks).
     */
    @Test
    fun the_drum_hops_whole_out_of_its_pill() {
        compose.setContent {
            UprightHost(DpSize(412.dp, 120.dp)) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                    TabItem(AppTab.METRONOME, selected = true, onSelect = {}, drumBeating = true, drumFlash = { 1f }, look = BarLook, modifier = Modifier.height(66.dp))
                }
            }
        }
        val drum = compose.onNodeWithTag(tabPillTag(AppTab.METRONOME), useUnmergedTree = true).onChildren()[0].fetchSemanticsNode()
        val drawn = drum.boundsInRoot
        assertEquals("the drum at the top of its hop is drawn ${drawn.height} px of its ${drum.size.height}", drum.size.height.toFloat(), drawn.height, 1f)
    }

    /**
     * On the user's phone (412 dp, normal text), in Croatian, the five words are one size: "Metronom" was drawn smaller
     * to keep it off the old pill's corners, which the user turned down ("I don't like how metronom look now",
     * 2026-11-25). English "Metronome" is a tenth smaller there, as it was in the render the user picked; a 360 dp phone
     * shrinks both long words. The line height (1.25 em) says the size each word is drawn at.
     */
    @Test
    fun the_croatian_words_are_one_size_on_the_users_phone() {
        show()
        compose.runOnIdle { locale = Locale.forLanguageTag("hr") }
        compose.waitForIdle()
        val heights = TAB_WORDS_HR.associateWith { word ->
            val layouts = mutableListOf<TextLayoutResult>()
            compose.onNodeWithText(word, useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            layouts.single().let { it.getLineBottom(0) - it.getLineTop(0) }
        }
        val pjesmice = heights.getValue("Pjesmice")
        heights.forEach { (word, height) -> assertEquals("$word's line is $height px, Pjesmice's $pjesmice", pjesmice, height, 0.05f) }
    }

    /**
     * The notes tab's 🎼, which the phone draws black, is white at night where its tab is not open, as the black stood
     * unseen on the night's bar; on the open tab's light pill, and by day, it stays black (2026-12-04, the user: "on dark
     * notes tab unselected is not visible, instead of black make it white when it's not selected, but when it's selected
     * keep today styles"). Counted in the middle of the pill, where the emoji is and the outline is not.
     */
    @Test
    fun the_notes_picture_is_white_at_night_off_the_pill_and_black_on_it() {
        needsDevice()
        var dark by mutableStateOf(true)
        compose.setContent {
            LocaleProvider(Locale.ENGLISH) {
                // Inside: the theme `LocaleProvider` gives follows the phone.
                FluteAssistantTheme(darkTheme = dark) {
                    UprightHost(DpSize(412.dp, 120.dp)) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                            TabBar(selected = selected, onSelect = { selected = it }, drumBeating = false, beatPulse = 0L)
                        }
                    }
                }
            }
        }
        // The middle of the notes pill, where the emoji is and the outline is not, cut from the whole window: a capture of
        // the pill alone draws it on white, without the bar's card under it.
        fun middle(): List<Color> {
            val pill = compose.onNodeWithTag(tabPillTag(AppTab.NOTES), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val pixels = compose.onRoot().captureToImage().toPixelMap()
            val xs = (pill.left + pill.width * 0.3f).roundToInt() until (pill.left + pill.width * 0.7f).roundToInt()
            val ys = (pill.top + pill.height * 0.2f).roundToInt() until (pill.top + pill.height * 0.8f).roundToInt()
            return xs.flatMap { x -> ys.map { y -> pixels[x, y] } }
        }
        // At night the closed tab stands on the bar's navy card: its 🎼 is drawn white, and nothing of it is darker than
        // the card. Google's untinted 🎼 is a slate grey (about 0.14), lighter than the navy but nowhere near white.
        val card = DarkFluteColors.card
        fun Color.isCard() = abs(red - card.red) < 0.02f && abs(green - card.green) < 0.02f && abs(blue - card.blue) < 0.02f
        val night = middle()
        assertTrue("the card under the closed tab's 🎼 at night: ${night.count { it.isCard() }} pixels", night.count { it.isCard() } > 100)
        val white = night.count { it.luminance() > 0.7f }
        assertTrue("white ink in the closed tab's 🎼 at night: $white pixels", white > 100)
        assertTrue("the closed tab's 🎼 at night is lighter than the card", night.filterNot { it.isCard() }.all { it.luminance() > card.luminance() })
        // On the light pill, and by day on the white card, black is what is dark.
        fun black() = middle().count { it.luminance() < 0.2f }

        compose.runOnIdle { selected = AppTab.NOTES }
        compose.waitForIdle()
        assertTrue("black ink in the open tab's 🎼 at night: ${black()} pixels", black() > 100)

        compose.runOnIdle { dark = false; selected = AppTab.FLUTE }
        compose.waitForIdle()
        assertTrue("black ink in the closed tab's 🎼 by day: ${black()} pixels", black() > 100)
    }
}
