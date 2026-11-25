// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Path
import hr.bertlab.fluteassistant.domain.flute.Beam
import hr.bertlab.fluteassistant.domain.flute.BeamValue
import hr.bertlab.fluteassistant.domain.flute.BeamedPiece
import hr.bertlab.fluteassistant.domain.flute.FluteNotes
import hr.bertlab.fluteassistant.domain.flute.TuneItem
import hr.bertlab.fluteassistant.domain.flute.TuneNote
import hr.bertlab.fluteassistant.ui.flute.StaffGeometry.yOf

// The beams over the staff's eighths and sixteenths (since 2026-11-25, the user's pick "3"; specs
// 2026-11-25-held-note-over-bar-design.md and 2026-11-25-flute-sixteenths-design.md): where each stands, the stems' tops
// the steps draw up to, and the layer that draws the beams, the second beams and the hooks.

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

/**
 * One beam laid out along the row, in dp at rest: its top edge [line], its ends [left] and [right] (half a stem past the end
 * stems), and for each of its pieces the y its stem reaches, the beam's top edge at the stem ([tops]). The step draws the
 * stem up to it ([StaffStep], since the final review of 2026-11-25: a stem grown in the layer over the row met the step's
 * own stem with a kink where the row's whole pixels and the layer's float starts parted), and [BeamLayer] the beam over it.
 * [seconds]: where the second beam runs (sixteenths, since the same day), each a span from left to right along the row,
 * drawn under the first ([StaffGeometry.secondBeamTop]); a hook is a span one head wide ([StaffGeometry.BEAM_HOOK]).
 */
internal class BeamPlace(
    val line: StaffGeometry.BeamLine,
    val left: Float,
    val right: Float,
    val tops: Map<BeamedPiece, Float>,
    val seconds: List<Pair<Float, Float>> = emptyList(),
)

/** Lays out [beams] over [tune] written where [places] puts its steps ([StaffGeometry.beamLine]). */
internal fun beamPlaces(beams: List<Beam>, tune: List<TuneItem>, places: Map<Int, StepPlace>): List<BeamPlace> = beams.map { beam ->
    val stems = beamStems(beam, tune, places)
    val line = StaffGeometry.beamLine(stems)
    val half = StaffGeometry.STEM_WIDTH / 2
    val tops = beam.pieces.zip(stems) { piece, (x, _) -> piece to line.yAt(x) }.toMap()
    BeamPlace(line, stems.first().first - half, stems.last().first + half, tops, secondSpans(beam.second, stems.map { it.first }))
}

/** The second beam's spans over stems at [xs], from each piece's [values] ([BeamValue], MusicXML's), outer stem edges included. */
private fun secondSpans(values: List<BeamValue?>, xs: List<Float>): List<Pair<Float, Float>> {
    val half = StaffGeometry.STEM_WIDTH / 2
    val spans = mutableListOf<Pair<Float, Float>>()
    var from = 0f
    values.forEachIndexed { k, value ->
        val x = xs[k]
        when (value) {
            BeamValue.BEGIN -> from = x - half
            BeamValue.END -> spans += from to x + half
            BeamValue.FORWARD_HOOK -> spans += x - half to x + StaffGeometry.BEAM_HOOK
            BeamValue.BACKWARD_HOOK -> spans += x - StaffGeometry.BEAM_HOOK to x + half
            BeamValue.CONTINUE, null -> Unit
        }
    }
    return spans
}

/** For each step with beamed pieces, each such piece's stem top ([BeamPlace.tops]): what the step draws its stems up to. */
internal fun stemTops(beams: List<BeamPlace>): Map<Int, Map<Int, Float>> =
    beams.flatMap { it.tops.entries }.groupBy({ it.key.step }, { it.key.piece to it.value }).mapValues { (_, tops) -> tops.toMap() }

/** The beam and its second beam's spans, each a band [StaffGeometry.BEAM_THICKNESS] deep along the beam's slant. */
private fun beamPath(beam: BeamPlace): Path = Path().apply {
    fun band(left: Float, right: Float, top: (Float) -> Float) {
        moveTo(left, top(left))
        lineTo(right, top(right))
        lineTo(right, top(right) + StaffGeometry.BEAM_THICKNESS)
        lineTo(left, top(left) + StaffGeometry.BEAM_THICKNESS)
        close()
    }
    band(beam.left, beam.right, beam.line::yAt)
    for ((left, right) in beam.seconds) band(left, right) { StaffGeometry.secondBeamTop(beam.line, it) }
}

/**
 * The [beams] over the row, in the staff's ink; the steps draw their beamed pieces' stems up to them and no flag on those
 * pieces. One layer over the row as the slurs are ([RowLayer]), so a beam whose first note has scrolled away is still
 * drawn; [starts] are the row's item starts ([StaffGeometry.itemStarts]), so the beams stand on the stems at any scale.
 */
@Composable
internal fun BeamLayer(beams: List<BeamPlace>, starts: List<Float>, listState: LazyListState, ink: StaffInk) {
    if (beams.isEmpty()) return
    // Built once per layout, not on every frame the row scrolls or the animal hops.
    val paths = remember(beams) { beams.map(::beamPath) }
    val color = ink.line
    RowLayer(starts, listState) {
        for (path in paths) drawPath(path, color)
    }
}
