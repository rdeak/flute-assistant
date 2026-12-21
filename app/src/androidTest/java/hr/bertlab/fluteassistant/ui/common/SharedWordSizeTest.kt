// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.bertlab.fluteassistant.ui.theme.ActionGo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The size stacked big buttons share on a phone on its side (stage 5 of the flute's redesign): the largest, at most the
 * most, at which every word stands whole on up to two balanced lines in the room the button gives it, and never under the
 * words' floor.
 */
@RunWith(AndroidJUnit4::class)
class SharedWordSizeTest {
    @get:Rule
    val compose = createComposeRule()

    private val words = listOf("Play", "Listen to me")

    /** The shared size for buttons [width] by [height], at [fontScale]; each word on a button at it, then at half a sp more. */
    private fun show(width: Dp, height: Dp, fontScale: Float = 1f): TextUnit {
        var size: TextUnit = TextUnit.Unspecified
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                size = rememberSharedWordSize(words, width, height, 26.sp)
                Column {
                    for (more in listOf(0f, 0.5f)) {
                        for (word in words) {
                            BigActionButton(
                                icon = AppIcons.Play, text = word, color = ActionGo, onClick = {}, stacked = true,
                                height = height, wordSize = (size.value + more).sp, modifier = Modifier.width(width),
                            )
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
        return size
    }

    /** [word]'s layouts: on the button at the shared size, then at half a sp more. */
    private fun layouts(word: String): List<TextLayoutResult> = compose.onAllNodesWithText(word, useUnmergedTree = true)
        .fetchSemanticsNodes()
        .map { node -> mutableListOf<TextLayoutResult>().also { val _ = node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(it) }.single() }

    /** Whole, never split inside a word, on at most two lines, and no taller than the word's room in a button [height] tall. */
    private fun fits(layout: TextLayoutResult, height: Dp): Boolean {
        val text = layout.layoutInput.text.text
        val whole = (0 until layout.lineCount - 1).all { text[layout.getLineEnd(it) - 1].isWhitespace() }
        val room = (height.value - 34f - 2f - 16f) * compose.density.density
        return whole && !layout.multiParagraph.didExceedMaxLines && layout.size.height <= room + 0.5f
    }

    @Test
    fun on_a_big_button_the_words_take_the_most() {
        assertEquals(26f, show(300.dp, 200.dp).value, 0.001f)
    }

    @Test
    fun the_words_take_the_largest_size_at_which_both_fit_their_buttons() {
        val size = show(100.dp, 110.dp)
        assertTrue("$size is under the most", size.value < 26f)
        val (at, over) = words.map { layouts(it) }.let { both -> both.map { it[0] } to both.map { it[1] } }
        at.forEach { assertTrue("${it.layoutInput.text} at $size fits", fits(it, 110.dp)) }
        assertFalse("half a sp more fits both too", over.all { fits(it, 110.dp) })
    }

    @Test
    fun the_words_never_go_under_the_floor_at_twice_the_text() {
        assertEquals("the floor, 12 dp at twice the text", WordFloor.value / 2f, show(40.dp, 90.dp, fontScale = 2f).value, 0.01f)
    }
}
