// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.ui.theme.FluteTheme
import hr.bertlab.fluteassistant.ui.theme.InkOnFill
import kotlin.math.ceil
import kotlin.math.sqrt

/**
 * A note in its letter's colour ([noteColor]): a round [chunky] bubble with the name and its
 * raised octave figure ([noteText]).
 */
@Composable
fun NoteBubble(
    midi: Int,
    size: Dp,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
    depth: Dp = 6.dp,
) = Bubble(noteText(midi), noteColor(midi), size, fontSize, modifier, depth)

/**
 * [NoteBubble] for a written note, named and coloured as written (a book's cover: D♯ for a file's D♯, since 2026-12-02). [width] more
 * than [size] widens it into a pill [size] tall ([rememberNoteMarkWidths]), and a bubble not [named] shows its colour alone (since
 * 2026-12-17, four more languages: a cover's "Sol³").
 */
@Composable
fun NoteBubble(
    pitch: Pitch,
    size: Dp,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
    depth: Dp = 6.dp,
    width: Dp = size,
    named: Boolean = true,
) = Bubble(noteText(pitch), noteColor(pitch), size, fontSize, modifier, depth, width, named)

/**
 * How wide each of [pitches]' bubbles [size] tall must be for its name at [fontSize]: [size] where the name stands inside the circle
 * at [fontSize] or smaller, down to the floor ([bubbleFit]); else a pill's width, the name at [fontSize] with the circle's insets at
 * either end, in whole pixels (since 2026-12-17, four more languages: a cover's 22 dp circle holds no "Sol³" at the floor).
 */
@Composable
fun rememberNoteMarkWidths(pitches: List<Pitch>, size: Dp, fontSize: TextUnit): List<Dp> {
    val style = bubbleStyle(fontSize)
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val names = pitches.map { noteText(it) }
    return remember(names, style, size, density) {
        names.map { name ->
            if (bubbleFit(measurer, name, style, size, size, density).fits) {
                size
            } else {
                with(density) {
                    val text = measurer.measure(name, style, softWrap = false, maxLines = 1).size.width
                    maxOf(size, (text + 2 * bubbleInset(size, style.fontSize.toDp()).roundToPx()).toDp())
                }
            }
        }
    }
}

/** A bubble's name's style at [fontSize]. */
@Composable
private fun bubbleStyle(fontSize: TextUnit) =
    MaterialTheme.typography.displayLarge.copy(fontSize = fontSize, lineHeight = fontSize, letterSpacing = 0.sp)

/**
 * The bubble: [text] at [fontSize], or smaller where it is too wide to stand inside the outline ([bubbleFit]), down to
 * [BUBBLE_NAME_FLOOR] (since 2026-12-17, four more languages: Find's Sol ran under the outline and a cover's Do♯⁴ showed "Do").
 */
@Composable
private fun Bubble(
    text: AnnotatedString,
    color: Color,
    size: Dp,
    fontSize: TextUnit,
    modifier: Modifier,
    depth: Dp,
    width: Dp = size,
    named: Boolean = true,
) {
    val style = bubbleStyle(fontSize)
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(width, size)
            .chunky(if (width > size) PillShape else CircleShape, color, FluteTheme.colors.outline, depth),
    ) {
        if (named) {
            val fit = remember(text, style, size, width, density) { bubbleFit(measurer, text, style, size, width, density) }
            Text(
                text,
                style = style.copy(fontSize = fit.font),
                color = InkOnFill,
                textAlign = TextAlign.Center,
                softWrap = false,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = fit.inset),
            )
        }
    }
}

/** A bubble widened into a pill: round at both ends. */
private val PillShape = RoundedCornerShape(percent = 50)

/** The smallest a bubble's name shrinks to. */
private val BUBBLE_NAME_FLOOR = 8.dp

/** Nunito's capitals' height, in ems. */
private const val CAP_HEIGHT = 0.7f

/** What a name's size steps down by. */
private const val STEP_SP = 0.25f

/** The size a bubble's name is drawn at, how far it stands in from either side ([bubbleInset]) and whether it [fits] inside the outline. */
private class BubbleFit(val font: TextUnit, val inset: Dp, val fits: Boolean = true)

/**
 * The largest size from the style's down to [BUBBLE_NAME_FLOOR], a quarter of a sp a step, at which [text] stands inside a
 * bubble [size] tall and [width] across, in from either side by [bubbleInset] at that size (a smaller name's corners are lower
 * on the circle, so it may come nearer the edge); measured in whole pixels, as it is laid out. Where even the floor does not
 * stand inside, the floor across the whole bubble, whole and under the outline at its ends, and not [BubbleFit.fits]: a cover
 * widens such a bubble into a pill, or names it not ([rememberNoteMarkWidths]).
 */
private fun bubbleFit(measurer: TextMeasurer, text: AnnotatedString, style: TextStyle, size: Dp, width: Dp, density: Density): BubbleFit =
    with(density) {
        val box = width.roundToPx()
        fun insetAt(font: Float) = bubbleInset(size, font.sp.toDp())
        fun fits(font: Float): Boolean {
            val width = measurer.measure(text, style.copy(fontSize = font.sp), softWrap = false, maxLines = 1).size.width
            return width <= box - 2 * insetAt(font).roundToPx()
        }
        val full = style.fontSize.value
        val fullWidth = measurer.measure(text, style, softWrap = false, maxLines = 1).size.width
        val fullRoom = box - 2 * insetAt(full).roundToPx()
        if (fullWidth <= fullRoom) return BubbleFit(full.sp, insetAt(full))
        val floor = BUBBLE_NAME_FLOOR.toSp().value
        // A name's width goes with its size: start on the step that says it fits at the full size's room, then find the largest.
        var font = maxOf(floor, full - ceil((full - full * fullRoom / fullWidth) / STEP_SP) * STEP_SP)
        while (font + STEP_SP < full && fits(font + STEP_SP)) font += STEP_SP
        while (font > floor && !fits(font)) font = maxOf(floor, font - STEP_SP)
        if (fits(font)) BubbleFit(font.sp, insetAt(font)) else BubbleFit(floor.sp, 0.dp, fits = false)
    }

/**
 * How far a name in a bubble [size] across stands in from either side: inside the outline, and further in by as much as the
 * circle's edge curves in at the capitals' height of the name at [font].
 */
private fun bubbleInset(size: Dp, font: Dp): Dp {
    val radius = size / 2 - OutlineWidth
    val up = minOf(font * CAP_HEIGHT / 2, radius)
    val chord = sqrt(radius.value * radius.value - up.value * up.value).dp
    return OutlineWidth + radius - chord
}

/** A dashed outline in [shape], for places that are empty or not chosen. */
fun Modifier.dashedBorder(width: Dp, color: Color, shape: Shape): Modifier = drawBehind {
    val stroke = width.toPx()
    val outline = shape.createOutline(size, layoutDirection, this)
    drawOutline(
        outline = outline,
        color = color,
        style = dashedStroke(stroke),
    )
}

/** [dashedBorder]'s stroke for a width of [stroke] px: twice it wide, its dashes 2.4 of it long and 1.8 apart. */
fun dashedStroke(stroke: Float): Stroke =
    Stroke(width = stroke * 2, pathEffect = PathEffect.dashPathEffect(floatArrayOf(stroke * 2.4f, stroke * 1.8f)))
