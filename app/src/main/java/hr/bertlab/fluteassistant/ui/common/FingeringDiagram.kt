// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.tuner.FluteFingerings
import hr.bertlab.fluteassistant.ui.common.FingeringGeometry.Shape
import hr.bertlab.fluteassistant.ui.common.FingeringGeometry.Spot
import hr.bertlab.fluteassistant.ui.theme.FluteColors
import hr.bertlab.fluteassistant.ui.theme.FluteTheme
import kotlin.math.min

/**
 * The fingering chart as the child's teacher draws it on her sheet (since 2026-11-25, the user's pick "A, the teacher's
 * way"; spec `2026-11-25-fingering-chart-teachers-way-design.md`): the head end on the left, no tube, and the fifteen
 * keys a finger touches where and in the shapes the sheet draws them ([FingeringGeometry]). The keys [midi] presses
 * (`FluteFingerings`) are filled in [color], the note's letter colour unless the caller says otherwise, with an ink
 * outline, and the rest are open; the note is named for accessibility. With no [midi] every key is open and nothing is
 * said. No words: the Fingers tab writes the hands' names round it. It keeps its own shape ([FINGERING_ASPECT_RATIO],
 * 340 x 56), so a caller gives it a width or a height. The tuner, Listen to me and the Fingers tab all show this one
 * chart. From 2026-11-24 it was a strip on a tube line, and from 2026-11-17 the whole flute.
 */
@Composable
fun FingeringDiagram(
    midi: Int?,
    modifier: Modifier = Modifier,
    color: Color = if (midi != null) noteColor(midi) else Color.Unspecified,
    name: String? = midi?.let { noteLabel(it) },
) {
    val colors = FluteTheme.colors
    val keys = midi?.let(FluteFingerings::keysFor)
    val description = name?.let { stringResource(R.string.fingering_for, it) }

    Canvas(
        modifier = modifier
            .aspectRatio(FINGERING_ASPECT_RATIO)
            .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier),
    ) {
        val unit = min(size.width / FingeringGeometry.WIDTH, size.height / FingeringGeometry.HEIGHT)
        FingeringGeometry.KEYS.forEach { (key, place) ->
            val down = keys?.contains(key) == true
            spot(
                place, unit,
                fill = if (down) color else colors.raised,
                outline = if (down) colors.outline else colors.mutedText,
                line = if (down) PRESSED_LINE else OPEN_LINE,
            )
        }
    }
}

/**
 * [FingeringDiagram] for a written note (since 2026-12-02): the keys its sound presses, filled in its letter's colour and
 * named as written, so Listen to me's "Check your fingers" under a file's D♯ says "Fingering for D♯5", not E♭5.
 */
@Composable
fun FingeringDiagram(pitch: Pitch, modifier: Modifier = Modifier) =
    FingeringDiagram(pitch.midi, modifier, color = noteColor(pitch), name = noteLabel(pitch))

/** One key in its [Spot.shape], turned about its centre: filled, then outlined [line] wide. */
private fun DrawScope.spot(place: Spot, unit: Float, fill: Color, outline: Color, line: Float) {
    val centre = Offset(place.x * unit, place.y * unit)
    val size = Size(place.width * unit, place.height * unit)
    val topLeft = Offset(centre.x - size.width / 2, centre.y - size.height / 2)
    rotate(place.turn, pivot = centre) {
        when (place.shape) {
            Shape.OVAL -> {
                drawOval(fill, topLeft, size)
                drawOval(outline, topLeft, size, style = Stroke(line * unit))
            }
            Shape.ROUNDED -> {
                val corner = CornerRadius(min(size.width, size.height) * CORNER_SHARE)
                drawRoundRect(fill, topLeft, size, corner)
                drawRoundRect(outline, topLeft, size, corner, style = Stroke(line * unit))
            }
            Shape.LEFT_HALF, Shape.RIGHT_HALF -> {
                val half = halfOval(topLeft, size, left = place.shape == Shape.LEFT_HALF)
                drawPath(half, fill)
                drawPath(half, outline, style = Stroke(line * unit, join = StrokeJoin.Round))
            }
        }
    }
}

/**
 * Half an oval filling the box at [topLeft] of [size]: its straight edge is the box's right side for the [left] half
 * and its left side otherwise, and its curve is half the ellipse centred on the middle of that edge, as wide each way
 * as the box. The thumb key's two halves, side by side, make one oval cut in two.
 */
private fun halfOval(topLeft: Offset, size: Size, left: Boolean): Path = Path().apply {
    val edge = if (left) topLeft.x + size.width else topLeft.x
    val ellipse = Rect(edge - size.width, topLeft.y, edge + size.width, topLeft.y + size.height)
    arcTo(ellipse, startAngleDegrees = if (left) 90f else -90f, sweepAngleDegrees = 180f, forceMoveTo = true)
    close()
}

/** The outline of a pressed key and of an open one, in design units (as the strip before it drew them). */
private const val PRESSED_LINE = 3f
private const val OPEN_LINE = 2.5f

/** A tick's corners (the side B flat lever and the trill keys), as a share of its shorter side. */
private const val CORNER_SHARE = 0.42f

/**
 * The pressed keys' grey while the right note sounds: halfway from an open key's fill to the muted words, so the fingering
 * stays readable and quiet by day and at night (`border`, the first grey, was nearly an open key's fill at night: the
 * final review of 2026-11-18). The tuner's, and Hold's since 2026-11-28.
 */
internal fun quietKeys(colors: FluteColors): Color = lerp(colors.raised, colors.mutedText, 0.5f)
