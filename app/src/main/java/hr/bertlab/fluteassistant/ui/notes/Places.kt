// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import hr.bertlab.fluteassistant.ui.common.dashedStroke
import hr.bertlab.fluteassistant.ui.theme.FluteTheme
import hr.bertlab.fluteassistant.ui.theme.Sun

/*
 * A place in a round's row, as the stars', the balloons' and the scale's dots' rows draw it: one drawing since 2026-12-19 (the
 * first two were boxes with a border until then, the dots circles on their canvas). Each row keeps its own measures: a star's
 * or a balloon's place the outline's 3 dp, a dot shares of its size (`ScaleDots`, the sizes of 2026-12-08).
 */

/**
 * A filled place [radius] large about [centre], the [ink] [edge] inside it: the one she is on in the sun's yellow, a played
 * dot in its letter's colour ([fill]).
 */
internal fun DrawScope.drawPlaceFilled(centre: Offset, radius: Float, edge: Float, ink: Color, fill: Color = Sun) {
    drawCircle(fill, radius, centre)
    drawCircle(ink, radius - edge / 2, centre, style = Stroke(edge))
}

/**
 * A place to come: a ring of dashes ([dashed]) in [color], its middle line [radius] from [centre]. A circle, whose dashes
 * begin at its right: a dot's few dashes stand where they stood (as a rounded box's outline, `dashedBorder`'s way, they
 * turned, and a dot's ring read as a C), and a star's place's fourteen go round evenly either way.
 */
internal fun DrawScope.drawPlaceToCome(centre: Offset, radius: Float, dashed: Stroke, color: Color) =
    drawCircle(color, radius, centre, style = dashed)

/**
 * A place of the stars' or the balloons' row that holds no mark yet, [size] large: the yellow dot of the one she is on
 * ([now]), or an empty dashed circle, its ring on the place's edge.
 */
@Composable
internal fun EmptyPlace(now: Boolean, size: Dp) {
    val colors = FluteTheme.colors
    Canvas(Modifier.size(size)) {
        val radius = this.size.minDimension / 2
        if (now) {
            drawPlaceFilled(center, radius, OutlineWidth.toPx(), colors.outline)
        } else {
            drawPlaceToCome(center, radius, dashedStroke((OutlineWidth / 2).toPx()), colors.border)
        }
    }
}
