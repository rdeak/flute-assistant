// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onChildren
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import hr.bertlab.fluteassistant.ui.AppTab
import hr.bertlab.fluteassistant.ui.tabPillTag
import kotlin.math.abs
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

/** A box is rounded to whole pixels, and a layer's scale to less. */
private val ROUNDING = 1.dp

/**
 * A tab, on the bar or the rail, fits its cell (moved from `SideRailTest` on 2026-11-17 as `assertWholeWord`, when the
 * bar got five tabs; since 2026-11-25 it also holds the open tab's pill). A word cut short still reads as displayed, so
 * this asks the word's own layout. The word stands inside its cell and under the pill, the chosen color behind the open tab's
 * picture, which every tab lays out, open or not; the pill stands inside the cell and its picture inside it, as drawn
 * (`boundsInRoot`, which counts the layer a short cell draws them smaller with). Until 2026-11-25 the pill was the whole
 * cell, outlined, and the longest word ran into its rounded corners ("Metronom"); the user's pick B put the yellow
 * around the picture only.
 */
fun SemanticsNodeInteractionsProvider.assertTabFits(tab: AppTab, word: String, case: String = "") {
    val node = onNodeWithText(word, useUnmergedTree = true).assertIsDisplayed()
    val layouts = mutableListOf<TextLayoutResult>()
    node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { val _ = it(layouts) }
    assertFalse("$case$word is cut short", layouts.single().hasVisualOverflow)
    val cell = onNodeWithText(word).getUnclippedBoundsInRoot()
    val text = node.getUnclippedBoundsInRoot()
    val pillNode = onNodeWithTag(tabPillTag(tab), useUnmergedTree = true)
    val pill = drawn(pillNode.fetchSemanticsNode())
    assertInside("$case$word", text, "its cell", cell)
    assertInside("$case$word's pill", pill, "its cell", cell)
    // Both as drawn: the picture is measured at its own size and drawn to its pill's scale, unclipped (its hop rises
    // over the pill), so a pill too small for its picture shows here, where a pill that sized its picture never could.
    assertInside("$case$word's picture", drawn(pillNode.onChildren()[0].fetchSemanticsNode()), "its pill", pill)
    assertTrue("$case$word starts at ${text.top}, its pill ends at ${pill.bottom}", text.top >= pill.bottom - ROUNDING)
}

private fun assertInside(what: String, box: DpRect, where: String, room: DpRect) {
    assertTrue("$what starts at ${box.left}, $where at ${room.left}", box.left >= room.left - ROUNDING)
    assertTrue("$what ends at ${box.right}, $where at ${room.right}", box.right <= room.right + ROUNDING)
    assertTrue("$what's top is ${box.top}, $where's ${room.top}", box.top >= room.top - ROUNDING)
    assertTrue("$what's bottom is ${box.bottom}, $where's ${room.bottom}", box.bottom <= room.bottom + ROUNDING)
}

/** [node]'s box as it is drawn, in dp. */
private fun drawn(node: SemanticsNode): DpRect {
    val box: Rect = node.boundsInRoot
    return with(node.layoutInfo.density) { DpRect(box.left.toDp(), box.top.toDp(), box.right.toDp(), box.bottom.toDp()) }
}

/**
 * The five tabs, on the bar or the rail, stand alike in their cells (2026-11-28): each pill as tall and as far from its
 * cell's top as every other, and each word's baseline as far, whatever size each word is drawn at. A word that gave way
 * to its cell ("Metronome" on a 412 dp phone) made its tab shorter, and the cell centered it, so its picture stood lower
 * and its word higher than its neighbors' (the user: "position of all tabs labels and images in bottom toolbar are not
 * placed same"). In px, from where each node is laid out; a pixel either way is the rounding of a cell's share.
 */
fun SemanticsNodeInteractionsProvider.assertTabsStandAlike(words: List<String>, case: String = "") {
    val places = AppTab.entries.zip(words).map { (tab, word) ->
        val cell = onNodeWithText(word).fetchSemanticsNode().positionInRoot.y
        val pill = onNodeWithTag(tabPillTag(tab), useUnmergedTree = true).fetchSemanticsNode()
        val text = onNodeWithText(word, useUnmergedTree = true)
        val layouts = mutableListOf<TextLayoutResult>()
        text.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { val _ = it(layouts) }
        val baseline = text.fetchSemanticsNode().positionInRoot.y + layouts.single().firstBaseline
        TabPlace(word, pill.positionInRoot.y - cell, pill.size.height.toFloat(), baseline - cell)
    }
    val first = places.first()
    val misses = places.drop(1).mapNotNull { place ->
        listOfNotNull(
            "its pill's top ${place.pillTop} px into its cell, ${first.word}'s ${first.pillTop}".takeIf { abs(place.pillTop - first.pillTop) > PIXEL },
            "its pill ${place.pillHeight} px tall, ${first.word}'s ${first.pillHeight}".takeIf { abs(place.pillHeight - first.pillHeight) > PIXEL },
            "its baseline ${place.baseline} px into its cell, ${first.word}'s ${first.baseline}".takeIf { abs(place.baseline - first.baseline) > PIXEL },
        ).takeIf { it.isNotEmpty() }?.joinToString(prefix = "$case${place.word}: ")
    }
    assertTrue(misses.joinToString("\n"), misses.isEmpty())
}

private data class TabPlace(val word: String, val pillTop: Float, val pillHeight: Float, val baseline: Float)

/** A cell's share of a column or a row is rounded to whole pixels, and a word's baseline to one. */
private const val PIXEL = 1.01f
