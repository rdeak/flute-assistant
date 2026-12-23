// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * [this] as a text size that stays what it is at every text size the phone is set to. A size in sp grows with that
 * setting, so a floor in sp is twice as big at the largest text and pushes a word out of its room; the smallest a
 * shrinking word gets is therefore a size in dp, turned into a text size here.
 */
@Composable
@ReadOnlyComposable
fun Dp.asTextSize(): TextUnit = with(LocalDensity.current) { toSp() }

/**
 * The smallest a shrinking word gets on a pill, a button and the advice line, whatever the text size: what 12 sp is at
 * the normal one. A place with less room names its own (the flute's signed key names, the notes tab's picker).
 */
val WordFloor = 12.dp

/**
 * How a word that must stay whole is sized: it shrinks from [max] before it is cut, down to [floor] and no further, a size
 * in dp, so the least it gets is the same at every text size the phone is set to ([asTextSize]). The one way to say so
 * since 2026-12-04; each place built its own `TextAutoSize.StepBased` until then, which takes a floor in sp as readily,
 * and that one doubles at the largest text. A word that fits at [max] is drawn at [max] ([WholeFirst]).
 */
@Composable
@ReadOnlyComposable
fun shrinkTo(floor: Dp, max: TextUnit): TextAutoSize = WholeFirst(floor = floor.asTextSize(), max = max)

/**
 * [TextAutoSize.StepBased] from [floor] to [max], with [max] tried first. The steps count up from the floor, and where [max]
 * less the floor is not a whole number of them in floating point, [max] itself is never tried: an English letter key's "G⁴",
 * which fits at 22 sp, was drawn at 21.75 (2026-12-17, four more languages). A word is drawn at [max] only where it
 * overflows in no way the steps look for.
 */
private data class WholeFirst(val floor: TextUnit, val max: TextUnit) : TextAutoSize {
    override fun TextAutoSizeLayoutScope.getFontSize(constraints: Constraints, text: AnnotatedString): TextUnit {
        val whole = performLayout(constraints, text, max)
        val ellipsized = whole.lineCount > 0 && whole.isLineEllipsized(whole.lineCount - 1)
        if (!whole.didOverflowWidth && !whole.didOverflowHeight && !ellipsized) return max
        return with(TextAutoSize.StepBased(minFontSize = floor, maxFontSize = max)) { getFontSize(constraints, text) }
    }
}

/**
 * [shrinkTo] for a line of several words in a narrow place (since 2026-12-23, the tour's column beside a part): it shrinks until no
 * word is broken in its middle too, which the steps alone take for a fit ("Dodi", "rni").
 */
@Composable
@ReadOnlyComposable
fun shrinkToWholeWords(floor: Dp, max: TextUnit): TextAutoSize = WholeWords(floor = floor.asTextSize(), max = max)

private data class WholeWords(val floor: TextUnit, val max: TextUnit) : TextAutoSize {
    override fun TextAutoSizeLayoutScope.getFontSize(constraints: Constraints, text: AnnotatedString): TextUnit {
        var size = with(WholeFirst(floor, max)) { getFontSize(constraints, text) }
        while (size > floor && breaksWord(performLayout(constraints, text, size))) size = maxOf(size.value - STEP, floor.value).sp
        return size
    }

    private fun breaksWord(layout: TextLayoutResult): Boolean =
        (0 until layout.lineCount - 1).any { !layout.layoutInput.text[layout.getLineEnd(it) - 1].isWhitespace() }

    private companion object {
        const val STEP = 0.5f
    }
}
