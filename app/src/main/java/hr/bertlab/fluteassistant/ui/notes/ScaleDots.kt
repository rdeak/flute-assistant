// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.notes.ScaleState
import hr.bertlab.fluteassistant.ui.common.RETRY_STAR_ALPHA
import hr.bertlab.fluteassistant.ui.common.noteColor
import hr.bertlab.fluteassistant.ui.notes.ScaleStaffGeometry.DOT_GAP
import hr.bertlab.fluteassistant.ui.notes.ScaleStaffGeometry.DOT_OUTLINE
import hr.bertlab.fluteassistant.ui.notes.ScaleStaffGeometry.DOT_SIZE
import hr.bertlab.fluteassistant.ui.notes.ScaleStaffGeometry.DotLook
import hr.bertlab.fluteassistant.ui.theme.FluteTheme
import hr.bertlab.fluteassistant.ui.theme.Sun

/** What [ScaleDots] draws, a [DotLook] for each note of the round, for a test to read. */
internal val ScaleDotsDrawnKey = SemanticsPropertyKey<List<DotLook>>("ScaleDots")
private var SemanticsPropertyReceiver.scaleDotsDrawn by ScaleDotsDrawnKey

/**
 * How far she is in the scales round, under the card (spec "What she sees"; the mockup's "hill"): a dot a note, rising to
 * the top note and falling back ([ScaleStaffGeometry.dotRise]), 7 dp wide and 3 apart. A played note's dot is filled in its
 * letter's colour with the ink edge, a faint one (a shown note, or one the phone did not hear) the same at a faint star's
 * strength ([RETRY_STAR_ALPHA]), the one she is on is the sun's yellow, and the rest are dashed rings. The row is as wide as
 * its dots (287 dp for two octaves, the most) and 32 dp tall, the height of the notes game's other rows of places; the screen
 * centres it. For a screen reader it is one node, "Round progress, 9 of 29 notes", as the stars' row says it.
 */
@Composable
internal fun ScaleDots(round: ScaleState, modifier: Modifier = Modifier) {
    val looks = remember(round.notes, round.played) { ScaleStaffGeometry.dots(round) }
    val total = looks.size
    val description = pluralStringResource(R.plurals.round_progress, total, round.played.size, total)
    val colors = FluteTheme.colors
    val letters = remember(round.notes) { round.notes.map(::noteColor) }
    // The layer paint of a faint dot: one, not one per dot per frame.
    val fadePaint = remember { Paint().apply { alpha = RETRY_STAR_ALPHA } }
    Canvas(
        modifier
            .size(ScaleStaffGeometry.dotsWidth(total).dp, ScaleStaffGeometry.DOTS_HEIGHT.dp)
            .clearAndSetSemantics {
                contentDescription = description
                scaleDotsDrawn = looks
            },
    ) {
        val d = density
        val radius = DOT_SIZE / 2 * d
        val edge = DOT_OUTLINE * d
        fun filled(centre: Offset, fill: Color) {
            drawCircle(fill, radius, centre)
            drawCircle(colors.outline, radius - edge / 2, centre, style = Stroke(edge))
        }
        // The ring of a note to come: one stroke for the picture, not one for each of up to twenty-eight dots.
        val dashed = Stroke(edge, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f * d, 2f * d)))
        looks.forEachIndexed { index, look ->
            val centre = Offset(
                (index * (DOT_SIZE + DOT_GAP) + DOT_SIZE / 2) * d,
                ScaleStaffGeometry.dotCentreY(index, total) * d,
            )
            when (look) {
                DotLook.PLAYED -> filled(centre, letters[index])
                DotLook.FAINT -> faint(fadePaint, centre, radius) { filled(centre, letters[index]) }
                DotLook.NEXT -> filled(centre, Sun)
                DotLook.TO_COME -> drawCircle(colors.border, radius - edge / 2, centre, style = dashed)
            }
        }
    }
}

/** Draws [dot] as one layer at [paint]'s alpha, so its fill and its edge fade together, not one over the other. */
private fun DrawScope.faint(paint: Paint, centre: Offset, radius: Float, dot: () -> Unit) {
    drawContext.canvas.saveLayer(Rect(centre, radius + 1f), paint)
    dot()
    drawContext.canvas.restore()
}
