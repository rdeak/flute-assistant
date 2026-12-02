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
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onChildren
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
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
import java.util.Locale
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
            Locale("hr") to TAB_WORDS_HR,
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
        for (w in listOf(320, 360, 412)) for (s in listOf(1f, 1.5f, 2f)) for (language in listOf(Locale.ENGLISH, Locale("hr"))) {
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
        compose.runOnIdle { locale = Locale("hr") }
        compose.waitForIdle()
        val heights = TAB_WORDS_HR.associateWith { word ->
            val layouts = mutableListOf<TextLayoutResult>()
            compose.onNodeWithText(word, useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            layouts.single().let { it.getLineBottom(0) - it.getLineTop(0) }
        }
        val flauta = heights.getValue("Flauta")
        heights.forEach { (word, height) -> assertEquals("$word's line is $height px, Flauta's $flauta", flauta, height, 0.05f) }
    }
}
