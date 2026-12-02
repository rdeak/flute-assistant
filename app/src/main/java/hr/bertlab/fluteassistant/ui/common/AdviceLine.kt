// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import hr.bertlab.fluteassistant.domain.listen.TunerAdvice
import hr.bertlab.fluteassistant.ui.theme.FluteTheme

/**
 * The quieter line saying what to change: the air, the fingers, hold longer, come closer, or play a clear note.
 * Under the flute's staff while it listens (the tuner says its advice on its own one line since 2026-11-18).
 * Empty text for [TunerAdvice.NONE] keeps the line's height, so nothing around it moves when
 * advice comes and goes.
 *
 * With [wrap] it is a small block for the narrow column of a phone on its side: up to four lines at
 * [WrapMaxFont], with no height of its own. A large text size shrinks it, as a fifth line
 * would lose the end of the advice; a caller that gives it a height of its own makes it shrink to
 * that too. It never shrinks below [WordFloor], a size in dp and not sp: at the largest text size
 * a floor in sp is twice as big, and Croatian's longest word would not fit the 100 dp column at it.
 * Nor does it grow to a size where a word is wider than the line and would be split inside it, as
 * four lines are room enough to split one: the longest word is measured and caps the size.
 */
@Composable
fun AdviceLine(
    advice: TunerAdvice,
    modifier: Modifier = Modifier,
    wrap: Boolean = false,
) = AdviceLine(AnnotatedString(advice.labelRes()?.let { stringResource(it) } ?: ""), modifier, wrap)

/**
 * The same line for words that are not one of the advices: the flute's "Get ready: B4" through the count-in of
 * a "Your turn", whose note carries its raised octave. Same place, same look, same wrapping. A screen reader hears it
 * by itself as it comes with a run ("Get ready") and whenever it changes, in words without the emoji ([AnnouncedLine],
 * since 2026-12-02): a caller keeps it one line through the run, one call whose words change, as two calls are two lines
 * and the second would come silently.
 */
@Composable
fun AdviceLine(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    wrap: Boolean = false,
) {
    val style = MaterialTheme.typography.bodyLarge
    // A screen reader hears each new line by itself, without its emoji (since 2026-12-02).
    AnnouncedLine(text = text.text, modifier = modifier, sayOnArrival = true) { hidden ->
        if (wrap) {
            WrappedAdvice(text, style.copy(lineHeight = 1.3.em), WrapMaxFont, hidden)
            return@AnnouncedLine
        }
        // The line height follows the size autoSize picks (the style's 28 over 22 at the normal size, so that
        // size looks as before); in sp it stayed 28 sp, 42 dp at 1.5x, and no advice fitted the 28 dp box
        // at a large text size. The floor is in dp for the same reason as the wrapped block's.
        val floor = WordFloor.asTextSize() // the one line was 14 sp once, which is 21 dp at 1.5x
        Text(
            text = text,
            style = style.copy(lineHeight = OneLineHeight),
            color = FluteTheme.colors.mutedText,
            textAlign = TextAlign.Center,
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = floor, maxFontSize = 22.sp),
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                // A line that shrank is shorter than its 28 dp: in the middle of it, as the full-size line is.
                .wrapContentHeight()
                .then(hidden),
        )
    }
}

/** The wrapped block's text at the most. */
private val WrapMaxFont = 19.sp

/**
 * [AdviceLine]'s block of up to four lines, no bigger than the biggest size at which every word of it fits a line.
 * [textModifier] goes on the text itself ([AnnouncedLine]'s, which hides it from a screen reader).
 */
@Composable
private fun WrappedAdvice(text: AnnotatedString, style: TextStyle, maxFont: TextUnit, textModifier: Modifier) {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val referenceFont = with(density) { REFERENCE_PX.toSp() }
        val widestWord = remember(text, style, measurer, density) {
            text.text.split(' ')
                .filter { it.isNotEmpty() }
                .maxOfOrNull { measurer.measure(it, style.copy(fontSize = referenceFont)).size.width } ?: 0
        }
        // A word's width grows with the size, so the size it fills the line at follows from the one measured.
        val wordFits = if (widestWord == 0) maxFont else with(density) { (constraints.maxWidth * REFERENCE_PX / widestWord * WORD_ROOM).toSp() }
        val largest = smaller(maxFont, wordFits)
        val smallest = smaller(WordFloor.asTextSize(), largest)
        Text(
            text = text,
            style = style,
            color = FluteTheme.colors.mutedText,
            textAlign = TextAlign.Center,
            maxLines = 4,
            autoSize = TextAutoSize.StepBased(minFontSize = smallest, maxFontSize = largest),
            modifier = Modifier.fillMaxWidth().then(textModifier),
        )
    }
}

/** The lesser of two sizes, which are not [Comparable] but compare. */
private fun smaller(a: TextUnit, b: TextUnit): TextUnit = if (a < b) a else b

/** The one-line advice's line height relative to its size: bodyLarge's 28 sp over its 22 sp. */
private val OneLineHeight = (28f / 22f).em

/** The size, in px, a word is measured at. */
private const val REFERENCE_PX = 100f

/** The share of a line the longest word may fill, as a width is not quite proportional to the size once it is rounded to pixels. */
private const val WORD_ROOM = 0.97f
