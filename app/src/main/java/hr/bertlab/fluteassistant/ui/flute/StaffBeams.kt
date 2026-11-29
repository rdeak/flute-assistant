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
import hr.bertlab.fluteassistant.domain.tuner.NoteSpelling
import hr.bertlab.fluteassistant.ui.flute.StaffGeometry.yOf

// The beams over the staff's eighths and sixteenths (since 2026-11-25, the user's pick "3"; specs
// 2026-11-25-held-note-over-bar-design.md and 2026-11-25-flute-sixteenths-design.md): where each stands, the stems' tops
// the steps draw up to, how each is cut into its notes' colours (since 2026-11-28,
// 2026-11-28-flute-notes-own-colour-design.md), and the layer that draws the beams, the second beams and the hooks.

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
 * For the colours ([beamBands], since 2026-11-28): [stems], each piece's stem x, left to right; [letters], each piece's
 * written letter (`NoteSpelling.letterOf`, C = 0); and [hooks], for each of [seconds] the index among the beam's pieces
 * of the note whose hook that span is, null for a run from `BEGIN` to `END`.
 */
internal class BeamPlace(
    val line: StaffGeometry.BeamLine,
    val left: Float,
    val right: Float,
    val tops: Map<BeamedPiece, Float>,
    val seconds: List<Pair<Float, Float>>,
    val stems: List<Float>,
    val letters: List<Int>,
    val hooks: List<Int?>,
)

/** Lays out [beams] over [tune] written where [places] puts its steps ([StaffGeometry.beamLine]). */
internal fun beamPlaces(beams: List<Beam>, tune: List<LineItem>, places: Map<Int, StepPlace>): List<BeamPlace> = beams.map { beam ->
    val stems = beamStems(beam, tune, places)
    val line = StaffGeometry.beamLine(stems)
    val half = StaffGeometry.STEM_WIDTH / 2
    val tops = beam.pieces.zip(stems) { piece, (x, _) -> piece to line.yAt(x) }.toMap()
    val xs = stems.map { it.first }
    val seconds = secondSpans(beam.second, xs)
    BeamPlace(
        line,
        left = xs.first() - half,
        right = xs.last() + half,
        tops = tops,
        seconds = seconds.map { (span, _) -> span },
        stems = xs,
        letters = beam.pieces.map { NoteSpelling.letterOf((tune[it.step] as Sounding).midi) },
        hooks = seconds.map { (_, hook) -> hook },
    )
}

/**
 * The second beam's spans over stems at [xs], from each piece's [values] ([BeamValue], MusicXML's), outer stem edges
 * included, each with the index of the piece whose hook it is, null for a run from `BEGIN` to `END`.
 */
private fun secondSpans(values: List<BeamValue?>, xs: List<Float>): List<Pair<Pair<Float, Float>, Int?>> {
    val half = StaffGeometry.STEM_WIDTH / 2
    val spans = mutableListOf<Pair<Pair<Float, Float>, Int?>>()
    var from = 0f
    values.forEachIndexed { k, value ->
        val x = xs[k]
        when (value) {
            BeamValue.BEGIN -> from = x - half
            BeamValue.END -> spans += (from to x + half) to null
            BeamValue.FORWARD_HOOK -> spans += (x - half to x + StaffGeometry.BEAM_HOOK) to k
            BeamValue.BACKWARD_HOOK -> spans += (x - StaffGeometry.BEAM_HOOK to x + half) to k
            BeamValue.CONTINUE, null -> Unit
        }
    }
    return spans
}

/** For each step with beamed pieces, each such piece's stem top ([BeamPlace.tops]): what the step draws its stems up to. */
internal fun stemTops(beams: List<BeamPlace>): Map<Int, Map<Int, Float>> =
    beams.flatMap { it.tops.entries }.groupBy({ it.key.step }, { it.key.piece to it.value }).mapValues { (_, tops) -> tops.toMap() }

/**
 * One filled piece of a beam along the row, in dp at rest, from [left] to [right], in the colour of the note written on
 * [letter] (C = 0); [second] for a piece of the second beam.
 */
internal data class BeamBand(val letter: Int, val left: Float, val right: Float, val second: Boolean)

/**
 * [beam] cut into its notes' bands (since 2026-11-28, a note's colour all over it): each note owns the beam from midway
 * to the stem before it to midway to the stem after it, the end notes out to the beam's ends; the second beam's runs are
 * cut at the same places, and a hook is its one note's, however far it reaches. Neighbouring bands of one beam and one
 * letter that touch are one band, so no hairline shows between two shapes of one colour. From the row's layout alone,
 * so a beam whose first note has scrolled away keeps each note's colour in what is left.
 */
internal fun beamBands(beam: BeamPlace): List<BeamBand> {
    val cuts = listOf(beam.left) + beam.stems.zipWithNext { a, b -> (a + b) / 2 } + beam.right
    fun run(from: Float, to: Float, second: Boolean) = beam.letters.indices.mapNotNull { k ->
        val left = maxOf(cuts[k], from)
        val right = minOf(cuts[k + 1], to)
        if (left < right) BeamBand(beam.letters[k], left, right, second) else null
    }
    val under = beam.seconds.zip(beam.hooks).flatMap { (span, hook) ->
        val (from, to) = span
        if (hook == null) run(from, to, second = true) else listOf(BeamBand(beam.letters[hook], from, to, second = true))
    }
    return (run(beam.left, beam.right, second = false) + under).fold(mutableListOf()) { done, band ->
        val last = done.lastOrNull()
        if (last != null && last.second == band.second && last.letter == band.letter && band.left <= last.right) {
            done[done.lastIndex] = last.copy(right = maxOf(last.right, band.right))
        } else {
            done += band
        }
        done
    }
}

/**
 * How far a band runs on under the next one of its beam, in the staff's dp: at least a pixel at any staff's size. The
 * next band is drawn over it. Two smoothed shapes meeting edge to edge each half covered the pixel they shared, and the
 * card showed through as a hairline at every change of colour (the final review of 2026-11-28).
 */
private const val BAND_UNDERLAP = 1f

/**
 * [beam]'s bands ([beamBands]) in the order they are drawn, left to right on each of its two beams, each with its letter
 * and its shape: [StaffGeometry.BEAM_THICKNESS] deep along the beam's slant, and where another band begins at its right
 * end, on under that one by [BAND_UNDERLAP].
 */
private fun bandShapes(beam: BeamPlace): List<Pair<Int, Path>> {
    val bands = beamBands(beam)
    return bands.map { band ->
        val followed = bands.any { it.second == band.second && it.left == band.right }
        val right = if (followed) band.right + BAND_UNDERLAP else band.right
        fun top(x: Float) = if (band.second) StaffGeometry.secondBeamTop(beam.line, x) else beam.line.yAt(x)
        band.letter to Path().apply {
            moveTo(band.left, top(band.left))
            lineTo(right, top(right))
            lineTo(right, top(right) + StaffGeometry.BEAM_THICKNESS)
            lineTo(band.left, top(band.left) + StaffGeometry.BEAM_THICKNESS)
            close()
        }
    }
}

/**
 * The [beams] over the row, each cut into its notes' bands ([beamBands]) and each band in its note's colour (since
 * 2026-11-28; the staff's ink before); the steps draw their beamed pieces' stems up to them and no flag on those pieces.
 * One layer over the row as the slurs are ([RowLayer]), so a beam whose first note has scrolled away is still drawn;
 * [starts] are the row's item starts ([StaffGeometry.itemStarts]), so the beams stand on the stems at any scale.
 */
@Composable
internal fun BeamLayer(beams: List<BeamPlace>, starts: List<Float>, listState: LazyListState, ink: StaffInk) {
    if (beams.isEmpty()) return
    // Built once per layout, not on every frame the row scrolls or the animal hops; a band's colour is read as it is drawn.
    val bands = remember(beams) { beams.flatMap(::bandShapes) }
    RowLayer(starts, listState) {
        for ((letter, path) in bands) drawPath(path, ink.notes[letter])
    }
}
