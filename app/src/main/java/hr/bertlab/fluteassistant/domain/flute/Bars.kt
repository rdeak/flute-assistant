// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.flute

import hr.bertlab.fluteassistant.domain.metronome.BeatStrength
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.tuner.Accidental
import hr.bertlab.fluteassistant.domain.tuner.NoteSpelling

/** What the tune line draws, left to right ([Bars.write]). */
sealed interface LineMark {
    /**
     * Step [index] of the tune, a note or a rest, written as [parts]: the lengths it is drawn in
     * (tied, for a note) with a [BarLine] between two of them where it runs into the next bar. [sign]:
     * what is drawn before its first piece (since 2026-11-16): a black note's own sharp or flat, or a
     * natural on a white note whose place had a sharp or a flat earlier in the bar; null for none.
     */
    data class Step(val index: Int, val parts: List<StepPart>, val sign: Accidental? = null) : LineMark

    /** Step [index] of the tune, a breath: no time, so it never moves a bar line. */
    data class Breath(val index: Int) : LineMark

    /** The line after a full bar, between steps or inside one that crosses it. */
    data object BarLine : LineMark, StepPart
}

/** One piece of a written [LineMark.Step]: a drawn length, or the [LineMark.BarLine] it crosses. */
sealed interface StepPart {
    data class Length(val length: DrawnLength) : StepPart
}

/**
 * The values a piece of a step is drawn in, in [halfBeats] of the flute's quarter-note beat: the five lengths a hold
 * makes ([NoteLength]) and the dotted quarter, which only a split draws (since 2026-11-25, spec
 * `2026-11-25-held-note-over-bar-design.md`): a hold never writes one, and the stored string never holds one. [dotted]:
 * drawn with a dot after its head.
 */
enum class DrawnLength(val halfBeats: Int, val dotted: Boolean = false) {
    EIGHTH(1),
    QUARTER(2),
    DOTTED_QUARTER(3, dotted = true),
    HALF(4),
    DOTTED_HALF(6, dotted = true),
    WHOLE(8),
}

/** A piece of the written line: step [step] of the tune, its [piece]th length ([StepPart.Length], bar lines not counted). */
data class BeamedPiece(val step: Int, val piece: Int)

/** Eighth pieces of notes joined by one beam ([Bars.beams]): two or more, left to right. */
data class Beam(val pieces: List<BeamedPiece>)

/**
 * Writes the child's tune in bars of the metronome's time signature, as the tune line shows it:
 * a bar line after every full bar (the last one too, so the child sees a bar fill up), and a note
 * or a rest that runs past a bar line split there into pieces, the way written music does it. Inside
 * a bar the pieces follow the beat as a book writes them (since 2026-11-25, the user's pick "3"; spec
 * `2026-11-25-held-note-over-bar-design.md`): a piece that starts off the beat fills up to the next
 * beat group ([beatStarts]), and one that starts on it is the longest drawn value that fits, a dotted
 * quarter among them ([DrawnLength]); in x/8 it also ends inside its group or on a later group's
 * start, so a half on the beat in 6/8 is a dotted quarter tied to an eighth. The tune itself never
 * changes: this is only how it is drawn.
 */
object Bars {
    /** How many half beats of the flute's beat (a quarter note) fill a bar of [signature]: 8 for 4/4, 6 for 6/8. */
    fun halfBeatsPerBar(signature: TimeSignature): Int = signature.beatsPerBar * signature.halfBeatsPerClick

    /**
     * Where each beat group of a bar of [signature] starts, in half beats into the bar: every click in x/4 and 2/2 (a
     * quarter, a half), and in x/8 every strong or medium click ([TimeSignature.accents]): 6/8 3 + 3, 7/8 2 + 2 + 3, 3/8
     * one group. The book's split and the beams follow them (since 2026-11-25).
     */
    fun beatStarts(signature: TimeSignature): List<Int> =
        signature.accents.indices
            .filter { signature.noteValue < 8 || signature.accents[it] != BeatStrength.WEAK }
            .map { it * signature.halfBeatsPerClick }

    fun write(tune: List<TuneItem>, signature: TimeSignature): List<LineMark> {
        val bar = halfBeatsPerBar(signature)
        val starts = beatStarts(signature)
        val compound = signature.noteValue == 8
        val marks = mutableListOf<LineMark>()
        var position = 0 // half beats into the current bar
        // The last sign on each staff place in the bar so far (sheet music's rule: a sharp holds to the bar's end).
        val placeSigns = mutableMapOf<Int, Accidental>()
        for ((index, item) in tune.withIndex()) {
            val length = when (item) {
                is TuneNote -> item.length
                is TuneRest -> item.length
                TuneBreath -> {
                    marks += LineMark.Breath(index)
                    continue
                }
            }
            val sign = (item as? TuneNote)?.let { signFor(it.midi, placeSigns) }
            val parts = mutableListOf<StepPart>()
            var left = length.halfBeats
            var barFull = false
            while (left > 0) {
                if (barFull) parts += LineMark.BarLine
                val taken = minOf(left, bar - position)
                piecesOf(position, taken, starts, bar, compound).mapTo(parts) { StepPart.Length(it) }
                left -= taken
                position += taken
                barFull = position == bar
                if (barFull) {
                    position = 0
                    placeSigns.clear()
                }
            }
            marks += LineMark.Step(index, parts, sign)
            if (barFull) marks += LineMark.BarLine
        }
        return marks
    }

    /**
     * Which eighth pieces of [marks] (written from [tune] in [signature]'s bars) are joined by a beam, as a book beams them
     * (since 2026-11-25, the user's pick "3"): the eighths of notes standing one after another in one beat group
     * ([beatStarts]): a pair a beat in x/4, up to four a beat in 2/2, a group in x/8. A note's own pieces count like any
     * other. A rest, a breath, a bar line, a longer piece or the group's end ends a beam; an eighth left alone keeps its
     * flag, so it is in none.
     */
    fun beams(tune: List<TuneItem>, marks: List<LineMark>, signature: TimeSignature): List<Beam> {
        val bar = halfBeatsPerBar(signature)
        val starts = beatStarts(signature)
        val beams = mutableListOf<Beam>()
        val run = mutableListOf<BeamedPiece>()
        var runGroup = -1
        fun end() {
            if (run.size >= 2) beams += Beam(run.toList())
            run.clear()
        }
        var position = 0 // half beats into the current bar
        for (mark in marks) {
            if (mark !is LineMark.Step) {
                end()
                continue
            }
            val note = tune[mark.index] is TuneNote
            var piece = 0
            for (part in mark.parts) {
                if (part !is StepPart.Length) {
                    end()
                    continue
                }
                val group = starts.last { it <= position }
                if (note && part.length == DrawnLength.EIGHTH) {
                    if (group != runGroup) end()
                    run += BeamedPiece(mark.index, piece)
                    runGroup = group
                } else {
                    end()
                }
                piece++
                position = (position + part.length.halfBeats) % bar
            }
        }
        end()
        return beams
    }

    /**
     * Which of [marks] the staff scrolls to its left edge while step [litIndex] of [tune] sounds,
     * is waited on or is held: the last note before it, so the note the child just played stays
     * on the staff with what it earned (its star, or the note heard for it) and the lit step is the
     * second thing in view (the user, 2026-11-04); the lit step itself when no note comes before it;
     * the line's end when nothing is lit. Rests, breaths and bar lines between the two stay in view
     * with them, as a rest between them would otherwise hide the star of the note before it.
     */
    fun anchor(marks: List<LineMark>, tune: List<TuneItem>, litIndex: Int?): Int {
        val lit = marks.indexOfFirst { it is LineMark.Step && it.index == litIndex }
        if (lit < 0) return marks.lastIndex
        for (i in lit - 1 downTo 0) {
            val mark = marks[i]
            if (mark is LineMark.Step && tune[mark.index] is TuneNote) return i
        }
        return lit
    }

    /**
     * The sign of a note of [midi] written now in a bar whose places last carried [placeSigns], which it updates: a black
     * note's own sharp or flat, always; a natural on a white note whose place last carried a sharp or a flat; else none.
     */
    private fun signFor(midi: Int, placeSigns: MutableMap<Int, Accidental>): Accidental? {
        val place = FluteNotes.positionOf(midi)
        val sign = NoteSpelling.signOf(midi)
            ?: Accidental.NATURAL.takeIf { placeSigns[place] == Accidental.SHARP || placeSigns[place] == Accidental.FLAT }
        if (sign != null) placeSigns[place] = sign
        return sign
    }

    /**
     * The pieces of a part [length] half beats long starting [from] half beats into a bar [bar] long whose beat groups
     * start at [starts]. Off a group's start: the longest values that fill up to the next one, or to the part's end if
     * that comes first. On one: the longest value that fits, and in a [compound] (x/8) bar only one that ends inside its
     * group or on a later group's start, the bar's end counting as one.
     */
    private fun piecesOf(from: Int, length: Int, starts: List<Int>, bar: Int, compound: Boolean): List<DrawnLength> {
        val pieces = mutableListOf<DrawnLength>()
        val end = from + length
        var position = from
        while (position < end) {
            val next = starts.firstOrNull { it > position } ?: bar
            if (position !in starts) {
                val to = minOf(next, end)
                pieces += longestFirst(to - position)
                position = to
            } else {
                val value = DrawnLength.entries.last {
                    val ends = position + it.halfBeats
                    it.halfBeats <= end - position && (!compound || ends <= next || ends in starts || ends == bar)
                }
                pieces += value
                position += value.halfBeats
            }
        }
        return pieces
    }

    /** [halfBeats] as the longest drawn values that fill it, longest first: 3 is a dotted quarter, 2 a quarter. */
    private fun longestFirst(halfBeats: Int): List<DrawnLength> {
        val pieces = mutableListOf<DrawnLength>()
        var left = halfBeats
        while (left > 0) {
            val next = DrawnLength.entries.last { it.halfBeats <= left }
            pieces += next
            left -= next.halfBeats
        }
        return pieces
    }
}
