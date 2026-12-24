// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.ui.APP_LOCALES
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The drawn concert flute stands wherever a line has the flute's sign (since 2026-12-24), and shrinks with the line's words. */
@RunWith(AndroidJUnit4::class)
class FlutePictureTest {

    @get:Rule
    val compose = createComposeRule()

    private var words by mutableStateOf("")
    private var scale by mutableStateOf(1f)

    private fun show(width: Int = 320) = compose.setContent {
        LocaleProvider(Locale.ENGLISH) {
            UprightHost(DpSize(width.dp, 200.dp), scale) {
                Column {
                    val look = LineLook(28.sp, WordFloor, maxLines = 1, height = 60.dp, style = MaterialTheme.typography.bodyLarge)
                    LineText(AnnotatedString(words), look, Modifier.testTag("line"))
                }
            }
        }
    }

    private fun layout(): TextLayoutResult {
        val found = mutableListOf<TextLayoutResult>()
        val _ = compose.onNodeWithTag("line", useUnmergedTree = true).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(found)
        return found.single()
    }

    @Test
    fun every_line_with_a_flute_draws_the_concert_flute_in_every_language() {
        show()
        for (language in APP_LOCALES) for (size in listOf(1f, 2f)) for (line in listOf(R.string.flute_ready_prompt, R.string.scale_start)) {
            val text = resourcesIn(language).getString(line, "G4")
            val case = "${language.language}, text $size, $text"
            compose.change { words = text; scale = size }
            assertWhole(case, compose.onNodeWithText(text, useUnmergedTree = true))
            val picture = compose.onNodeWithTag(FLUTE_PICTURE_TAG, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val room = checkNotNull(layout().placeholderRects.single()) { "$case: no room for the flute" }
            assertEquals("$case: the picture fills its room", room.width, picture.width, 1.5f)
            assertEquals("$case: the picture keeps its shape", FLUTE_PICTURE_ASPECT, picture.width / picture.height, 0.12f)
            // The word after the sign starts past the picture.
            val next = layout().getBoundingBox(FLUTE_EMOJI.length + 1)
            assertTrue("$case: the flute ends at ${room.right}, the words start at ${next.left}", next.left >= room.right)
        }
    }

    @Test
    fun the_flute_shrinks_with_the_words() {
        words = "$FLUTE_EMOJI Get ready: G4"
        show(width = 120)
        val narrow = layout()
        val picture = compose.onNodeWithTag(FLUTE_PICTURE_TAG, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val room = checkNotNull(narrow.placeholderRects.single())
        val most = with(compose.density) { 28.sp.toPx() } * 1.7f
        assertTrue("the flute is ${picture.width} px wide, $most at the words' full size", picture.width < most * 0.8f)
        assertEquals("the flute fills the room the shrunk words leave it", room.width, picture.width, 1.5f)
        assertWhole("120 dp", compose.onNodeWithText(words, useUnmergedTree = true))
    }

    @Test
    fun a_line_with_no_flute_draws_none() {
        words = "👀 Check your fingers"
        show()
        compose.onAllNodes(hasTestTag(FLUTE_PICTURE_TAG), useUnmergedTree = true).fetchSemanticsNodes().let { assertEquals(0, it.size) }
    }

    @Test
    fun plain_words_stay_what_they_were() {
        val line = AnnotatedString("$FLUTE_EMOJI and 🎹, $FLUTE_EMOJI")
        assertEquals(line.text, line.withDrawnFlute().text)
        assertEquals(listOf("and 🎹, $FLUTE_EMOJI"), listOf(spokenWords(line.withDrawnFlute().text)))
    }

    /** A new string with the flute must be shown by [LineText] or the drawer's line, which draw it: a plain `Text` would show the emoji. */
    @Test
    fun only_the_lines_that_draw_it_have_the_flute() {
        val drawn = setOf("flute_ready_prompt", "scale_start", "flute_clear_all_note", "flute_clear_piano_note")
        for (language in APP_LOCALES) {
            val resources = resourcesIn(language)
            val found = R.string::class.java.fields.filter { it.type == Int::class.java && FLUTE_EMOJI in resources.getText(it.getInt(null)) }.map { it.name }.toSet()
            assertEquals(language.language, drawn, found)
        }
    }
}
