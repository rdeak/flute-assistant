// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasParent
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.util.Locale
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A note's bubble ([NoteBubble]) at each place's size and text size (Find upright and on its side, Hold's heard note, a slot's
 * cover and a narrow phone's smaller cover): its name shrinks to stand whole inside the outline, its corners at its capitals'
 * height inside the circle (2026-12-17, four more languages: Find's Sol ran under the outline at 1× and showed "So" at 2×, a
 * cover's C♯⁴ ran under it). The sizes are each screen's own (`NotesScreen`, `NotesSideways`, `HoldStage`, `Shelf`; 18 dp is a
 * cover's bubble where its label has under 32 dp of room, on no phone tested). A cover's 22 dp circle holds no fixed-do "Sol³" or
 * "Do♯⁴" at any size down to the 8 dp floor: the bubble alone draws such a name at the floor across it, and a cover widens it into
 * a pill or shows its colour alone (`coverMarks`, the user's yes of 2026-12-17; `SlotDrawerTest`). Here a cover holds the letter
 * languages' names inside at the normal text size and at twice it (the octave gap is 2 dp at any size), all of them at 22 dp and
 * the white notes' at 18, and every other name at no less than the floor.
 */
@RunWith(AndroidJUnit4::class)
class NoteBubbleTest {

    @get:Rule
    val compose = createComposeRule()

    private class Place(
        val what: String,
        val size: Dp,
        val notes: List<Int>,
        /** Whether a name in this language, at this text size, of this note must stand inside; else only at the floor or more. */
        val inside: (tag: String, fontScale: Float, midi: Int) -> Boolean = { _, _, _ -> true },
        val font: @Composable () -> TextUnit,
    )

    private val everyLanguage = listOf("es", "fr", "it", "de", "en", "hr")
    private val letterLanguages = listOf("de", "en", "hr")

    /** G4, G5, G♯5, C♯5, C♯4, B♭4: Sol³, Sol⁴, Sol♯⁴, Do♯⁴, Do♯³, Si♭³ in fixed do. */
    private val worst = listOf(67, 79, 80, 73, 61, 70)

    /** C4, G4, C5, G5: a letter and its figure. */
    private val letters = listOf(60, 67, 72, 79)

    private val places = listOf(
        Place("Find", 68.dp, worst) { 36.sp },
        Place("Find on its side", 108.dp, worst) { 56.sp },
        Place("Hold", 56.dp, worst) { 22.dp.asTextSize() },
        Place("a cover", 22.dp, worst + letters, { tag, _, _ -> tag in letterLanguages }) { 11.dp.asTextSize() },
        Place("a narrow cover", 18.dp, worst + letters, { tag, _, midi -> tag in letterLanguages && midi in letters }) {
            9.dp.asTextSize()
        },
    )

    private class Frame(val place: Place, val locale: Locale, val fontScale: Float, val midi: Int)

    private var frame by mutableStateOf<Frame?>(null)

    private fun host() = compose.setContent {
        val now = frame ?: return@setContent
        DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(now.fontScale)) {
            LocaleProvider(now.locale) {
                Box(Modifier.size(160.dp), contentAlignment = Alignment.Center) {
                    NoteBubble(midi = now.midi, size = now.place.size, fontSize = now.place.font(), modifier = Modifier.testTag(BUBBLE))
                }
            }
        }
    }

    private fun show(now: Frame) {
        compose.runOnIdle { frame = now }
        compose.waitForIdle()
    }

    private val name = compose.onNode(hasParent(hasTestTag(BUBBLE)) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true)

    private fun layout(): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        name.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        return layouts.single()
    }

    @Test
    fun a_name_stands_whole_inside_its_bubble() {
        host()
        for (place in places) for (tag in everyLanguage) for (fontScale in listOf(1f, 2f)) for (midi in place.notes) {
            show(Frame(place, Locale.forLanguageTag(tag), fontScale, midi))
            val case = "${place.what} $tag ×$fontScale $midi"
            // In the text's own density, which holds the text size the phone is set to (the rule's does not).
            val font = layout().let { with(it.layoutInput.density) { it.drawnFontSize().toDp() } }
            if (!place.inside(tag, fontScale, midi)) {
                assertTrue("$case: drawn at $font, the floor or more", font >= FLOOR - 0.01.dp)
                continue
            }
            assertWhole(case, name)
            val bubble = bounds(compose.onNodeWithTag(BUBBLE, useUnmergedTree = true))
            val text = bounds(name)
            // The name's corners at its capitals' height inside the outline's inner edge: the circle's chord there.
            val radius = (bubble.right - bubble.left) / 2 - OutlineWidth
            val up = font * CAP_HEIGHT / 2
            val chord = sqrt(maxOf(0f, radius.value * radius.value - up.value * up.value)).dp
            val middle = (bubble.left + bubble.right) / 2
            assertTrue(
                "$case: the name ($text, at $font) inside the outline, its chord $chord either side of $middle",
                text.left >= middle - chord - SLACK && text.right <= middle + chord + SLACK,
            )
        }
    }

    @Test
    fun an_english_name_that_fits_keeps_its_size() {
        host()
        show(Frame(places[0], Locale.ENGLISH, 1f, 60))
        assertEquals("C4 in Find", 36f, layout().drawnFontSize().value, 0.05f)
        show(Frame(places[2], Locale.ENGLISH, 1f, 67))
        assertEquals("G4 in Hold", 22f, layout().let { with(it.layoutInput.density) { it.drawnFontSize().toDp().value } }, 0.05f)
    }

    private companion object {
        const val BUBBLE = "bubble"

        /** Nunito's capitals' height, in ems. */
        const val CAP_HEIGHT = 0.7f

        /** `NoteBubble`'s floor. */
        val FLOOR = 8.dp

        /** What a box rounded to whole pixels may be off by. */
        val SLACK = 0.5.dp
    }
}
