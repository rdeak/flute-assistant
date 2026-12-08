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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.notes.ScaleState
import hr.bertlab.fluteassistant.ui.common.RETRY_STAR_ALPHA
import hr.bertlab.fluteassistant.ui.common.noteColor
import hr.bertlab.fluteassistant.ui.notes.ScaleStaffGeometry.DOT_DASH_OFF
import hr.bertlab.fluteassistant.ui.notes.ScaleStaffGeometry.DOT_DASH_ON
import hr.bertlab.fluteassistant.ui.notes.ScaleStaffGeometry.DOT_OUTLINE
import hr.bertlab.fluteassistant.ui.notes.ScaleStaffGeometry.DOT_SIZE
import hr.bertlab.fluteassistant.ui.notes.ScaleStaffGeometry.DotLook
import hr.bertlab.fluteassistant.ui.notes.ScaleStaffGeometry.DotsLook
import hr.bertlab.fluteassistant.ui.theme.FluteTheme
import hr.bertlab.fluteassistant.ui.theme.Sun

/** What [ScaleDots] draws, a [DotLook] for each note of the round, for a test to read. */
internal val ScaleDotsDrawnKey = SemanticsPropertyKey<List<DotLook>>("ScaleDots")
private var SemanticsPropertyReceiver.scaleDotsDrawn by ScaleDotsDrawnKey

/** What size, gap and rise [ScaleDots] draws its row at, for a test to read ([ScaleStaffGeometry.dotsLook]). */
internal val ScaleDotsLookKey = SemanticsPropertyKey<DotsLook>("ScaleDotsLook")
private var SemanticsPropertyReceiver.scaleDotsLook by ScaleDotsLookKey

/**
 * How far she is in the scales round, under the card (spec "What she sees"; the mockup's "hill"): a dot a note, rising a step to a
 * higher note and falling a step to a lower one ([ScaleStaffGeometry.dotRises]), 12 dp wide and 4 apart where the row fits [room], the
 * width the screen gives it (7 and 3 until 2026-12-08, when the user asked for them larger; spec
 * `2026-12-08-scales-bigger-staff-and-pick-tray-design.md`, "The dots"). A longer round's stand closer, then smaller, and rise gentler
 * ([ScaleStaffGeometry.dotsLook]: closer to 2 dp, smaller down to 7 dp, then the rule of 2026-12-04, spec
 * `2026-12-04-scales-lighter-pick-design.md`, where a chromatic scale over two octaves has 49), so the row fits every phone. A played
 * note's dot is filled in its letter's colour with the ink edge, a faint one (a shown note, or one the phone did not hear) the same at a
 * faint star's strength ([RETRY_STAR_ALPHA]), the one she is on is the sun's yellow, and the rest are dashed rings. A dot keeps its
 * proportions at every size: its edge ([DOT_OUTLINE] at [DOT_SIZE]) and a ring's dashes ([DOT_DASH_ON], [DOT_DASH_OFF]) are the same share
 * of it. The row is [ScaleStaffGeometry.DOTS_HEIGHT] tall (40 dp; 32, the height of the notes game's other rows of places, until
 * 2026-12-08) and as wide as its dots; the screen centres it. For a screen reader it is one node, "Round progress, 9 of 29 notes", as
 * the stars' row says it.
 */
@Composable
internal fun ScaleDots(round: ScaleState, modifier: Modifier = Modifier, room: Dp) {
    val looks = remember(round.notes, round.played) { ScaleStaffGeometry.dots(round) }
    val total = looks.size
    val rises = remember(round.notes) { ScaleStaffGeometry.dotRises(round.notes) }
    val look = remember(total, room) { ScaleStaffGeometry.dotsLook(total, room.value) }
    val description = pluralStringResource(R.plurals.round_progress, total, round.played.size, total)
    val colors = FluteTheme.colors
    val letters = remember(round.notes) { round.notes.map(::noteColor) }
    // The layer paint of a faint dot: one, not one per dot per frame.
    val fadePaint = remember { Paint().apply { alpha = RETRY_STAR_ALPHA } }
    Canvas(
        modifier
            .size(ScaleStaffGeometry.dotsWidth(total, look).dp, ScaleStaffGeometry.DOTS_HEIGHT.dp)
            .clearAndSetSemantics {
                contentDescription = description
                scaleDotsDrawn = looks
                scaleDotsLook = look
            },
    ) {
        val d = density
        val radius = look.size / 2 * d
        // A smaller dot keeps its proportions: its edge and the dashes of a ring to come are the same share of it.
        val edge = DOT_OUTLINE * look.size / DOT_SIZE * d
        fun filled(centre: Offset, fill: Color) {
            drawCircle(fill, radius, centre)
            drawCircle(colors.outline, radius - edge / 2, centre, style = Stroke(edge))
        }
        // The ring of a note to come: one stroke for the picture, not one for each of up to forty-eight dots.
        val dashed = Stroke(edge, pathEffect = PathEffect.dashPathEffect(floatArrayOf(DOT_DASH_ON * look.size * d, DOT_DASH_OFF * look.size * d)))
        looks.forEachIndexed { index, dot ->
            val centre = Offset(
                (index * (look.size + look.gap) + look.size / 2) * d,
                ScaleStaffGeometry.dotCentreY(rises[index], look) * d,
            )
            when (dot) {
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
