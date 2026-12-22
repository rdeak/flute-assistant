// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Path
import hr.bertlab.fluteassistant.domain.engrave.Beam
import hr.bertlab.fluteassistant.domain.engrave.BeamedPiece
import hr.bertlab.fluteassistant.domain.score.BeamValue
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.ui.flute.StaffGeometry.yOf

// The beams over the staff's eighths and sixteenths (since 2026-11-25, the user's pick "3"; specs
// 2026-11-25-held-note-over-bar-design.md and 2026-11-25-flute-sixteenths-design.md): where each stands, the stems' tops
// the steps draw up to, and the layer that draws the beams, the second beams and the hooks, each beam one shape in the
// staff's ink (since 2026-11-30, 2026-11-30-flute-notes-like-paper-design.md; cut into its notes' colors for two days before).

/**
 * The stems of [beam]'s pieces, left to right: each stem's x along the row (its head's, from [places], so after a sign's
 * room, and [StaffGeometry.STEM_X] on) and today's top, [StaffGeometry.STEM_REACH] over its head.
 */
internal fun beamStems(beam: Beam, tune: List<LineItem>, places: Map<Int, StepPlace>): List<Pair<Float, Float>> =
    beam.pieces.map { piece ->
        val note = tune[piece.step] as Sounding
        val x = places.getValue(piece.step).heads[piece.piece] + StaffGeometry.STEM_X
        x to yOf(note.pitch.place) - StaffGeometry.STEM_REACH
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
    val seconds: List<Pair<Float, Float>>,
)

/** Lays out [beams] over [tune] written where [places] puts its steps ([StaffGeometry.beamLine]). */
internal fun beamPlaces(beams: List<Beam>, tune: List<LineItem>, places: Map<Int, StepPlace>): List<BeamPlace> = beams.map { beam ->
    val stems = beamStems(beam, tune, places)
    val line = StaffGeometry.beamLine(stems)
    val half = StaffGeometry.STEM_WIDTH / 2
    val tops = beam.pieces.zip(stems) { piece, (x, _) -> piece to line.yAt(x) }.toMap()
    val xs = stems.map { it.first }
    BeamPlace(line, left = xs.first() - half, right = xs.last() + half, tops = tops, seconds = secondSpans(beam.second, xs))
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

/**
 * For each step of [tune] with a fermata whose last piece is under one of [beams], how high that beam stands over the
 * fermata ([MarkGeometry.fermataTop]'s `beam`, since 2026-12-22): the beam's top edge at its highest under the fermata's
 * width, which is centered on the step's last head ([places]) and takes in its stem. Never higher than the group's highest
 * own stem, which is what the room over the staff counted before the row was laid out ([MarkGeometry.highestFermata]).
 */
internal fun fermataBeams(beams: List<BeamPlace>, tune: List<LineItem>, places: Map<Int, StepPlace>): Map<Int, Float> {
    val over = HashMap<Int, Float>()
    val half = MarkGeometry.fermataWidth() / 2
    for (beam in beams) {
        for (piece in beam.tops.keys) {
            val heads = places.getValue(piece.step).heads
            if (piece.piece != heads.lastIndex || !tune[piece.step].marks.fermata) continue
            val head = heads.last()
            val stem = head + StaffGeometry.STEM_X
            val from = minOf(head - half, stem).coerceAtLeast(beam.left)
            val to = maxOf(head + half, stem).coerceAtMost(beam.right)
            over[piece.step] = maxOf(minOf(beam.line.yAt(from), beam.line.yAt(to)), MarkGeometry.highestStemTop(beam.tops.keys, tune))
        }
    }
    return over
}

/** For each step with beamed pieces, each such piece's stem top ([BeamPlace.tops]): what the step draws its stems up to. */
internal fun stemTops(beams: List<BeamPlace>): Map<Int, Map<Int, Float>> =
    beams.flatMap { it.tops.entries }.groupBy({ it.key.step }, { it.key.piece to it.value }).mapValues { (_, tops) -> tops.toMap() }

/**
 * [beam]'s shape: the beam from end to end and each span of its second beam under it, each
 * [StaffGeometry.BEAM_THICKNESS] deep along the beam's slant. One path in one color (since 2026-11-30, as before
 * 2026-11-28; a band a note, in the note's color, between).
 */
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
 * The [beams] over the row, each one shape ([beamPath]) in the staff's ink (since 2026-11-30, as before 2026-11-28); the
 * steps draw their beamed pieces' stems up to them and no flag on those pieces. One layer over the row as the slurs are
 * ([RowLayer]), so a beam whose first note has scrolled away is still drawn; [starts] are the row's item starts
 * ([StaffGeometry.itemStarts]), so the beams stand on the stems at any scale.
 */
@Composable
internal fun BeamLayer(beams: List<BeamPlace>, starts: List<Float>, listState: LazyListState, ink: StaffInk) {
    if (beams.isEmpty()) return
    // Built once per layout, not on every frame the row scrolls or the animal hops; the ink is read as it is drawn.
    val paths = remember(beams) { beams.map(::beamPath) }
    RowLayer(starts, listState) {
        for (path in paths) drawPath(path, ink.line)
    }
}
