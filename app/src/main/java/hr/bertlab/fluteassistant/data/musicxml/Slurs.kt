// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.data.musicxml

import hr.bertlab.fluteassistant.domain.score.Measure
import hr.bertlab.fluteassistant.domain.score.Note
import hr.bertlab.fluteassistant.domain.score.Pitched
import hr.bertlab.fluteassistant.domain.score.Rest

/**
 * The line's slurs open now, by the numbers a file gives them (a `slur` with no number is the first). A file numbers its
 * slurs, and one may lie inside another or run over another's end (the review of 2026-11-30: with one flag for all of
 * them the inner slur's stop ended the outer one, whose last note was then tongued); the line holds one at a time, so
 * they come out as the one slur from the first start to the last stop. A rest and a breath end them all ([clear]), as the
 * line reads slurs.
 */
internal class OpenSlurs {
    private val open = mutableSetOf<Int>()

    /** The numbers open now. */
    val numbers: Set<Int> get() = open

    /**
     * One written note's slurs, its [stops] before its [starts]: whether the last open slur stops on it, and whether one
     * starts with none open.
     */
    fun on(stops: Set<Int>, starts: Set<Int>): Pair<Boolean, Boolean> {
        val wasOpen = open.isNotEmpty()
        open -= stops
        val stop = wasOpen && open.isEmpty()
        val start = open.isEmpty() && starts.isNotEmpty()
        open += starts
        return stop to start
    }

    /** These slurs are open no more, with no note that stops them. */
    fun drop(gone: Set<Int>) {
        open -= gone
    }

    fun clear() = open.clear()
}

/**
 * What the parser gave [OpenSlurs] for one written note with a slur on it: the line [note] it stands on, its index in its
 * measure (a chord's later notes stand on the note the line keeps), and the numbers it [stops] and [starts]. A measure's
 * steps in the file's order are what [Slurs.asPlayed] reads its slurs from again.
 */
internal class SlurStep(val note: Int, val stops: Set<Int>, val starts: Set<Int>)

/** A file's slurs in the order its bars are played (since 2026-12-22). */
internal object Slurs {
    /**
     * [measures] with their slurs as they sound in the order played: the measure at [fileIndex] of the same place is
     * `steps[fileIndex]`'s. The parser reads slurs in the file's order, which is the order played only where no repeat,
     * ending or D.C. sends the player elsewhere (the review of 2026-12-22: a slur from the bar before two endings into
     * the first was open again the second time, where the second ending follows with no stop, and ran on to the next
     * rest, breath or slur's end; the page drew it, Play glided through it and the book kept it). Here the same count
     * ([OpenSlurs]) is made once more over the measures as they follow each other. Where a measure does not follow the
     * one before it in the file, a slur open there goes on only when the bars played from there stop it, before one of
     * its number starts, a rest, a breath or the next such place; else it ends with the bar: on its last note, or, begun
     * on that very note, it is none. A file played straight through is given back as it came, and so is a measure
     * whose slurs come out as the parser wrote them.
     */
    fun asPlayed(fileIndex: List<Int>, measures: List<Measure>, steps: List<List<SlurStep>>): List<Measure> {
        val straight = fileIndex.zipWithNext().all { (before, next) -> next == before + 1 }
        if (straight || fileIndex.none { steps.getOrNull(it).orEmpty().isNotEmpty() }) return measures
        val open = OpenSlurs()
        val played = measures.map { it.notes.toMutableList() }
        var last: Pair<Int, Int>? = null // the last pitched note read: its measure here and its index there
        var begun: Pair<Int, Int>? = null // the note the slur open now began on

        /** Whether slur [number], open as the player comes to measure [at] from elsewhere, is stopped by what is played from there. */
        fun stoppedAhead(number: Int, at: Int): Boolean {
            for (k in at..measures.lastIndex) {
                if (k > at && fileIndex[k] != fileIndex[k - 1] + 1) return false
                val its = steps.getOrNull(fileIndex[k]).orEmpty()
                for ((i, note) in measures[k].notes.withIndex()) {
                    for (step in its) {
                        if (step.note != i) continue
                        if (number in step.stops) return true
                        if (number in step.starts) return false
                    }
                    if (note is Rest || note.breath) return false
                }
            }
            return false
        }

        for (k in measures.indices) {
            if (k > 0 && fileIndex[k] != fileIndex[k - 1] + 1 && open.numbers.isNotEmpty()) {
                open.drop(open.numbers.filterNot { stoppedAhead(it, k) }.toSet())
                val end = last
                if (open.numbers.isEmpty() && end != null) {
                    val note = played[end.first][end.second] as Pitched
                    played[end.first][end.second] = if (end == begun) note.copy(slurStart = false) else note.copy(slurStop = true)
                }
            }
            val its = steps.getOrNull(fileIndex[k]).orEmpty()
            for ((i, note) in measures[k].notes.withIndex()) {
                var stops = false
                var starts = false
                for (step in its) {
                    if (step.note != i) continue
                    val (stop, start) = open.on(step.stops, step.starts)
                    stops = stops || stop
                    starts = starts || start
                }
                if (note is Pitched) {
                    if (note.slurStop != stops || note.slurStart != starts) played[k][i] = note.copy(slurStop = stops, slurStart = starts)
                    last = k to i
                    if (starts) begun = last
                }
                if (note is Rest || note.breath) open.clear()
            }
        }
        return measures.mapIndexed { k, measure -> if (same(measure.notes, played[k])) measure else Measure(played[k]) }
    }

    /** Whether [now] holds the very notes of [before]: none was written again. */
    private fun same(before: List<Note>, now: List<Note>): Boolean = before.indices.all { before[it] === now[it] }
}
