// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import hr.bertlab.fluteassistant.domain.flute.Beam
import hr.bertlab.fluteassistant.domain.flute.FluteNotes
import hr.bertlab.fluteassistant.domain.flute.LineMark
import hr.bertlab.fluteassistant.domain.flute.TuneItem
import hr.bertlab.fluteassistant.domain.flute.TuneNote
import hr.bertlab.fluteassistant.ui.flute.StaffGeometry.yOf

// The beams over the staff's eighths (since 2026-11-25, the user's pick "3"; spec 2026-11-25-held-note-over-bar-design.md):
// where each stands, and the layer that draws them with the stems' growth up to them.

/**
 * The stems of [beam]'s pieces, left to right: each stem's x along the row (its head's, from [places], so after a sign's
 * room, and [StaffGeometry.STEM_X] on) and today's top, [StaffGeometry.STEM_REACH] over its head.
 */
internal fun beamStems(beam: Beam, tune: List<TuneItem>, places: Map<Int, StepPlace>): List<Pair<Float, Float>> =
    beam.pieces.map { piece ->
        val note = tune[piece.step] as TuneNote
        val x = places.getValue(piece.step).heads[piece.piece] + StaffGeometry.STEM_X
        x to yOf(FluteNotes.positionOf(note.midi)) - StaffGeometry.STEM_REACH
    }

/** What one beam draws, in dp: the beam itself, and each stem's growth from today's top up to it. */
private class BeamDrawing(val beam: Path, val stems: List<Rect>)

private fun beamDrawing(stems: List<Pair<Float, Float>>): BeamDrawing {
    val line = StaffGeometry.beamLine(stems)
    val half = StaffGeometry.STEM_WIDTH / 2
    val left = stems.first().first - half
    val right = stems.last().first + half
    val beam = Path().apply {
        moveTo(left, line.yAt(left))
        lineTo(right, line.yAt(right))
        lineTo(right, line.yAt(right) + StaffGeometry.BEAM_THICKNESS)
        lineTo(left, line.yAt(left) + StaffGeometry.BEAM_THICKNESS)
        close()
    }
    val growth = stems.mapNotNull { (x, top) ->
        val y = line.yAt(x)
        if (top - y > 0f) Rect(x - half, y, x + half, top) else null
    }
    return BeamDrawing(beam, growth)
}

/**
 * The beams of [beams] over the row, in the staff's ink, each stem of a beamed piece grown from today's top up to its beam
 * ([StaffGeometry.beamLine]); the steps draw no flag on those pieces. One layer over the row as the slurs are
 * ([RowLayer]), so a beam whose first note has scrolled away is still drawn.
 */
@Composable
internal fun BeamLayer(
    tune: List<TuneItem>,
    lineMarks: List<LineMark>,
    starts: List<Float>,
    listState: LazyListState,
    beams: List<Beam>,
    ink: StaffInk,
) {
    if (beams.isEmpty()) return
    // Built once per tune, not on every frame the row scrolls or the animal hops.
    val drawings = remember(tune, lineMarks, starts, beams) {
        val places = stepPlaces(lineMarks, starts)
        beams.map { beamDrawing(beamStems(it, tune, places)) }
    }
    val color = ink.line
    RowLayer(starts, listState) {
        for (drawing in drawings) {
            drawPath(drawing.beam, color)
            for (stem in drawing.stems) drawRect(color, stem.topLeft, stem.size)
        }
    }
}
