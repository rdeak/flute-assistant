// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.engrave

import hr.bertlab.fluteassistant.domain.score.BeamValue
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.NoteValue
import hr.bertlab.fluteassistant.domain.score.Pitched
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.domain.tuner.Accidental

/** Where the mark that draws step [index] stands among these; -1 when none does (a breath's index, one off the line, null). */
fun List<LineMark>.indexOfStep(index: Int?): Int = indexOfFirst { it is LineMark.Step && it.index == index }

/** What the tune line draws, left to right ([StaffLine.of]). */
sealed interface LineMark {
    /**
     * Step [index] of the tune, a note or a rest, written as [parts]: the lengths it is drawn in
     * (tied, for a note) with a [BarLine] between two of them where it runs into the next bar. [sign]:
     * what is drawn before its first piece (since 2026-11-16): a black note's own sharp or flat, or a
     * natural on a white note whose place had a sharp or a flat earlier in the bar; null for none. A tied note is one
     * step (since 2026-11-26), its pieces the score's written notes. [nameRoom]: the extra room, in staff units, the screen
     * gives the step's name before its first head where the name is wider than the step's own room (since 2026-12-17, four
     * more languages: "Sol⁴", "cis³"); the engraver writes 0, and no rule reads it.
     */
    data class Step(val index: Int, val parts: List<StepPart>, val sign: Accidental? = null, val nameRoom: Float = 0f) : LineMark

    /** Step [index] of the tune, a breath: no time, so it never moves a bar line. */
    data class Breath(val index: Int) : LineMark

    /** The line after a full bar, between steps or inside one that crosses it. */
    data object BarLine : LineMark, StepPart
}

/** One piece of a written [LineMark.Step]: a drawn length, or the [LineMark.BarLine] it crosses. */
sealed interface StepPart {
    data class Length(val length: NoteValue) : StepPart
}

/** A piece of the written line: step [step] of the tune, its [piece]th length ([StepPart.Length], bar lines not counted). */
data class BeamedPiece(val step: Int, val piece: Int)

/**
 * Pieces of notes shorter than a quarter joined by one beam ([Engraver]): two or more, left to right. The first beam
 * runs over all of them (MusicXML's `BEGIN`, `CONTINUE` … `END` in order); [second] lines up with [pieces], each piece's
 * second beam, null for none (since 2026-11-25: sixteenths).
 */
data class Beam(val pieces: List<BeamedPiece>, val second: List<BeamValue?>)

/** A slur the staff draws over the line items [from] to [to], the first and the last note under it. */
data class SlurArc(val from: Int, val to: Int)

/**
 * What the staff draws for a score, read off it with no rule applied (the rules wrote it: [Engraver]): the [marks] left
 * to right, each line item a [LineMark.Step] of its written notes (with the bar lines inside it) or a [LineMark.Breath],
 * a [LineMark.BarLine] after a full bar; the [beams] as the notes store them; the [slurs] over the line's slurred runs.
 * A mark's index is the line item's, the step the screens and the logs speak of.
 */
class StaffLine(val marks: List<LineMark>, val beams: List<Beam>, val slurs: List<SlurArc>) {
    companion object {
        fun of(score: Score): StaffLine {
            val items = score.line.items
            val marks = mutableListOf<LineMark>()
            val beams = mutableListOf<Beam>()
            var beam: MutableList<BeamedPiece>? = null
            var second = mutableListOf<BeamValue?>()
            var index = 0 // the line item the next written note begins or goes on with
            var filled = Duration.ZERO // how much of that item is written so far
            var parts = mutableListOf<StepPart>()
            var sign: Accidental? = null
            var piece = 0
            for ((m, measure) in score.measures.withIndex()) {
                for ((k, note) in measure.notes.withIndex()) {
                    if (filled == Duration.ZERO) {
                        parts = mutableListOf()
                        sign = (note as? Pitched)?.accidental
                        piece = 0
                    } else if (k == 0) {
                        parts += LineMark.BarLine // the item runs on over the bar line
                    }
                    parts += StepPart.Length(note.value)
                    val levels = (note as? Pitched)?.beams.orEmpty()
                    // Only a begin opens a beam and an end closes it; a beam is two pieces or more (marks from elsewhere
                    // that make none draw none, since the final review of 2026-11-26).
                    when (levels.firstOrNull()) {
                        BeamValue.BEGIN -> {
                            beam = mutableListOf(BeamedPiece(index, piece))
                            second = mutableListOf(levels.getOrNull(1))
                        }
                        BeamValue.CONTINUE, BeamValue.END -> beam?.let { open ->
                            open += BeamedPiece(index, piece)
                            second += levels.getOrNull(1)
                            if (levels.first() == BeamValue.END) {
                                if (open.size >= 2) beams += Beam(open.toList(), second.toList())
                                beam = null
                            }
                        }
                        BeamValue.FORWARD_HOOK, BeamValue.BACKWARD_HOOK, null -> Unit
                    }
                    piece++
                    filled += note.value.duration
                    val closes = filled >= items[index].duration
                    if (closes) {
                        marks += LineMark.Step(index, parts, sign)
                        index++
                        filled = Duration.ZERO
                    }
                    // A pickup's bar is full at the pickup's length (since stage 2), so it has its bar line too.
                    val barEnds = k == measure.notes.lastIndex && (m < score.measures.lastIndex || measure.duration >= score.fullAt(m))
                    if (closes && barEnds) marks += LineMark.BarLine
                    if (note.breath) marks += LineMark.Breath(index++)
                }
            }
            return StaffLine(marks, beams, slursOf(items))
        }

        /** A slur over each run of sounding notes slurred one to the next. */
        private fun slursOf(items: List<LineItem>): List<SlurArc> {
            val slurs = mutableListOf<SlurArc>()
            var from = 0
            while (from < items.size) {
                var to = from
                while ((items.getOrNull(to + 1) as? Sounding)?.slurred == true) to++
                if (to > from) slurs += SlurArc(from, to)
                from = to + 1
            }
            return slurs
        }

        /**
         * Which of [marks] (a score's, its line [items]) the writing staff scrolls to its left edge while step [litIndex]
         * is held or sounds under a key: the last note before it, so that note stays on the staff and the lit step is
         * the second thing in view (the user, 2026-11-04, then of a run: the note just played with what it earned); the
         * lit step itself when no note comes before it; the line's end when nothing is lit. Rests, breaths and bar lines
         * between the two stay in view with them. Until 2026-11-28 it was the running staff's rule too: since then the
         * animal keeps the row's second place and the staff comes to it by the beat (`StaffGeometry.runKept`, in `ui/flute`).
         */
        fun anchor(marks: List<LineMark>, items: List<LineItem>, litIndex: Int?): Int {
            val lit = marks.indexOfStep(litIndex)
            if (lit < 0) return marks.lastIndex
            for (i in lit - 1 downTo 0) {
                val mark = marks[i]
                if (mark is LineMark.Step && items[mark.index] is Sounding) return i
            }
            return lit
        }
    }
}
