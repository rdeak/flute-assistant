// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertTrue

/**
 * A note's name as a key writes it: in English or in fixed do ("G4", "Sol♯3", "Ré−1"), or in Croatian and German letters, whose
 * octaves under middle C have no figure ("c1", "fis2", "h", "C"; since 2026-12-17).
 */
private val KEY_NAME = Regex("(Do|Ré|Re|Mi|Fa|Sol|La|Si|[A-H])[♯♭]?−?\\d|[A-Ha-h](is|es|s)?\\d?")

/** What a box rounded to whole pixels may be off by. */
private val ROUNDING = 0.5.dp

/**
 * The size an auto-sized text is drawn at, which its layout's style does not say (it keeps the style's own, the largest): the
 * largest of the shrink's steps, a quarter of a sp apart from the style's size down, at which the text is as wide as drawn.
 */
fun TextLayoutResult.drawnFontSize(): TextUnit {
    val input = layoutInput
    val measurer = TextMeasurer(input.fontFamilyResolver, input.defaultLocaleList, input.density, input.layoutDirection)
    val drawn = multiParagraph.maxIntrinsicWidth
    var size = input.style.fontSize.value
    while (size > 1f) {
        val width = measurer.measure(input.text, input.style.copy(fontSize = size.sp), softWrap = false, maxLines = 1).multiParagraph.maxIntrinsicWidth
        if (width <= drawn + 0.5f) return size.sp
        size -= 0.25f
    }
    return size.sp
}

private fun SemanticsNode.text(): String? = config.getOrNull(SemanticsProperties.Text)?.joinToString("") { it.text }

/**
 * Asserts that every note's name on a key on screen ([KEY_NAME]) is whole ([assertWhole], at any text size) and stands inside its
 * key, [OutlineWidth] in from either side, as the outline is drawn over the key's edge (2026-12-17, four more languages: "Sol³"
 * ran under a letter key's outline and was cut at twice the text). A name's key is its nearest ancestor a tap acts on; at
 * least [atLeast] names are found.
 */
fun ComposeTestRule.assertKeyNamesInside(case: String, atLeast: Int) {
    val matcher = SemanticsMatcher("a note's name") { node -> node.text()?.let(KEY_NAME::matches) == true }
    val names = onAllNodes(matcher, useUnmergedTree = true)
    val found = names.fetchSemanticsNodes()
    assertTrue("$case: at least $atLeast names, found ${found.size}: ${found.map { it.text() }}", found.size >= atLeast)
    found.forEachIndexed { i, node ->
        val text = node.text()
        assertWhole("$case: $text", names[i])
        var key = node.parent
        while (key != null && key.config.getOrNull(SemanticsActions.OnClick) == null) key = key.parent
        checkNotNull(key) { "$case: $text stands on no key" }
        val keyId = key.id
        val box = bounds(onNode(SemanticsMatcher("$text's key") { it.id == keyId }, useUnmergedTree = true))
        val name = bounds(names[i])
        assertTrue(
            "$case: $text ($name) inside its key ($box), $OutlineWidth in",
            name.left >= box.left + OutlineWidth - ROUNDING && name.right <= box.right - OutlineWidth + ROUNDING,
        )
    }
}
