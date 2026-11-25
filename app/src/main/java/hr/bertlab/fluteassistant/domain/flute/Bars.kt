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
     * [last]: the last step it draws, since 2026-11-25 ("follow book approach for every note"): a note
     * the next presses of the same note are tied to by the ⌒ key ([Joins.tieRun]) is written with them
     * as the one note a book writes for their whole length; [index] itself for any other step. For MusicXML (the next
     * change): each length piece is a `<note>` of its type, with a dot when dotted; successive pieces of a note are tied
     * (`<tie type="stop">` on each after the first, `start` on each before the last); a [Beam]'s first level runs `begin`,
     * `continue` … `end` over its pieces in order.
     */
    data class Step(val index: Int, val parts: List<StepPart>, val sign: Accidental? = null, val last: Int = index) : LineMark {
        /** Whether this mark draws step [step] of the tune. */
        fun covers(step: Int?): Boolean = step != null && step in index..last
    }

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
 * The values a piece of a step is drawn in, in [sixteenths] (since 2026-11-25; half beats before), shortest first: the six
 * lengths a hold makes ([NoteLength]) and the dotted eighth and dotted quarter, which only a split draws (the dotted quarter
 * since 2026-11-25, spec `2026-11-25-held-note-over-bar-design.md`; the dotted eighth with the sixteenths the same day,
 * spec `2026-11-25-flute-sixteenths-design.md`): a hold never writes one, and the stored string never holds one. Each is a
 * MusicXML note type, with a dot when [dotted].
 */
enum class DrawnLength(val sixteenths: Int, val dotted: Boolean = false) {
    SIXTEENTH(1),
    EIGHTH(2),
    DOTTED_EIGHTH(3, dotted = true),
    QUARTER(4),
    DOTTED_QUARTER(6, dotted = true),
    HALF(8),
    DOTTED_HALF(12, dotted = true),
    WHOLE(16),
}

/** A piece of the written line: step [step] of the tune, its [piece]th length ([StepPart.Length], bar lines not counted). */
data class BeamedPiece(val step: Int, val piece: Int)

/** A beam's value on one piece at one level, as MusicXML writes it (`<beam number="2">`; since 2026-11-25). */
enum class BeamValue { BEGIN, CONTINUE, END, FORWARD_HOOK, BACKWARD_HOOK }

/**
 * Pieces of notes shorter than a quarter joined by one beam ([Bars.beams]): two or more, left to right. The first beam
 * runs over all of them (MusicXML's `BEGIN`, `CONTINUE` … `END` in order); [second] lines up with [pieces], each piece's
 * second beam, null for none (since 2026-11-25: sixteenths).
 */
data class Beam(val pieces: List<BeamedPiece>, val second: List<BeamValue?>)

/**
 * Writes the child's tune in bars of the metronome's time signature, as the tune line shows it:
 * a bar line after every full bar (the last one too, so the child sees a bar fill up), and a note
 * or a rest that runs past a bar line split there into pieces, the way written music does it. Inside
 * a bar the pieces follow the beat as a book writes them (since 2026-11-25, the user's pick "3"; spec
 * `2026-11-25-held-note-over-bar-design.md`): a piece that starts off the beat fills up to the next
 * beat group ([beatStarts]), and one that starts on it is the longest drawn value that fits, a dotted
 * quarter among them ([DrawnLength]); in x/8 it also ends inside its group or on a later group's
 * start, so a half on the beat in 6/8 is a dotted quarter tied to an eighth. A piece that starts off the
 * eighths (since the sixteenths of 2026-11-25) first fills to the next quarter beat in x/4 and 2/2, or to
 * the next eighth in x/8, keeping the book's inner pulse. The tune itself never
 * changes: this is only how it is drawn.
 */
object Bars {
    /** How many sixteenths fill a bar of [signature]: 16 for 4/4, 12 for 6/8. */
    fun sixteenthsPerBar(signature: TimeSignature): Int = signature.beatsPerBar * signature.sixteenthsPerClick

    /**
     * Where each beat group of a bar of [signature] starts, in sixteenths into the bar: every click in x/4 and 2/2 (a
     * quarter, a half), and in x/8 every strong or medium click ([TimeSignature.accents]): 6/8 3 + 3, 7/8 2 + 2 + 3, 3/8
     * one group. The book's split and the beams follow them (since 2026-11-25).
     */
    fun beatStarts(signature: TimeSignature): List<Int> =
        signature.accents.indices
            .filter { signature.noteValue < 8 || signature.accents[it] != BeatStrength.WEAK }
            .map { it * signature.sixteenthsPerClick }

    fun write(tune: List<TuneItem>, signature: TimeSignature): List<LineMark> {
        val bar = sixteenthsPerBar(signature)
        val starts = beatStarts(signature)
        val compound = signature.noteValue == 8
        val marks = mutableListOf<LineMark>()
        var position = 0 // sixteenths into the current bar
        // The last sign on each staff place in the bar so far (sheet music's rule: a sharp holds to the bar's end).
        val placeSigns = mutableMapOf<Int, Accidental>()
        var index = 0
        while (index < tune.size) {
            val item = tune[index]
            if (item == TuneBreath) {
                marks += LineMark.Breath(index)
                index++
                continue
            }
            // A tie run (the same note joined by ⌒) is one note, its length all of theirs, split as one hold is.
            val run = Joins.tieRun(tune, index)
            val sign = (item as? TuneNote)?.let { signFor(it.midi, placeSigns) }
            val parts = mutableListOf<StepPart>()
            var left = run.sumOf { tune[it].sixteenths }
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
            marks += LineMark.Step(index, parts, sign, last = run.last)
            if (barFull) marks += LineMark.BarLine
            index = run.last + 1
        }
        return marks
    }

    /**
     * Which pieces of [marks] (written from [tune] in [signature]'s bars) are joined by a beam, as a book beams them
     * (since 2026-11-25, the user's pick "3"): the pieces of notes shorter than a quarter (eighths, and since the same
     * day sixteenths and dotted eighths) standing one after another in one beat group ([beatStarts]): a beat in x/4, a
     * half in 2/2, a group in x/8. A note's own pieces count like any other. A rest, a breath, a bar line, a longer piece
     * or the group's end ends a beam; a piece left alone keeps its flag, so it is in none. Sixteenths get a second beam
     * ([secondBeam]). It walks the bar's position again from [marks], piece by piece, as [write] did: a change to
     * how [write] counts the position must be made here too (`BarsTest` checks the two agree).
     */
    fun beams(tune: List<TuneItem>, marks: List<LineMark>, signature: TimeSignature): List<Beam> {
        val bar = sixteenthsPerBar(signature)
        val starts = beatStarts(signature)
        val beams = mutableListOf<Beam>()
        val run = mutableListOf<BeamedPiece>()
        val runLengths = mutableListOf<DrawnLength>()
        val runAt = mutableListOf<Int>() // each piece's sixteenths into its bar
        var runGroup = -1
        fun end() {
            if (run.size >= 2) beams += Beam(run.toList(), secondBeam(runLengths, runAt, signature))
            run.clear()
            runLengths.clear()
            runAt.clear()
        }
        var position = 0 // sixteenths into the current bar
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
                if (note && part.length.sixteenths < DrawnLength.QUARTER.sixteenths) {
                    if (group != runGroup) end()
                    run += BeamedPiece(mark.index, piece)
                    runLengths += part.length
                    runAt += position
                    runGroup = group
                } else {
                    end()
                }
                piece++
                position = (position + part.length.sixteenths) % bar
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
        val lit = marks.indexOfFirst { it is LineMark.Step && it.covers(litIndex) }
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
     * The second beam over one beam's pieces of [lengths], standing [at] sixteenths into their bar, as MusicXML writes it
     * ([BeamValue]; since 2026-11-25): sixteenths side by side inside one span (a quarter beat in x/4 and 2/2, the beat
     * group in x/8) are joined; a sixteenth with no sixteenth beside it in its span gets a hook one head wide, forward at
     * the beam's start, backward at its end, and between them forward when it starts on an eighth and backward off one
     * (a dotted eighth and a sixteenth: backward; a sixteenth and a dotted eighth: forward); any other piece has none.
     */
    private fun secondBeam(lengths: List<DrawnLength>, at: List<Int>, signature: TimeSignature): List<BeamValue?> {
        val starts = beatStarts(signature)
        fun span(k: Int) = if (signature.noteValue == 8) starts.last { it <= at[k] } else at[k] / DrawnLength.QUARTER.sixteenths
        fun sixteenth(k: Int) = lengths.getOrNull(k) == DrawnLength.SIXTEENTH
        return lengths.indices.map { k ->
            val before = sixteenth(k - 1) && span(k - 1) == span(k)
            val after = sixteenth(k + 1) && span(k + 1) == span(k)
            when {
                !sixteenth(k) -> null
                before && after -> BeamValue.CONTINUE
                before -> BeamValue.END
                after -> BeamValue.BEGIN
                k == 0 -> BeamValue.FORWARD_HOOK
                k == lengths.lastIndex -> BeamValue.BACKWARD_HOOK
                at[k] % 2 == 0 -> BeamValue.FORWARD_HOOK
                else -> BeamValue.BACKWARD_HOOK
            }
        }
    }

    /**
     * The pieces of a part [length] sixteenths long starting [from] sixteenths into a bar [bar] long whose beat groups
     * start at [starts]. Off the eighths (an odd sixteenth, since 2026-11-25): the longest values that fill up to the next
     * quarter beat in x/4 and 2/2, or the next eighth in a [compound] (x/8) bar, so the book's inner pulse shows; then as
     * below. Off a group's start: the longest values that fill up to the next one, or to the part's end if that comes
     * first. On one: the longest value that fits, and in a [compound] bar only one that ends inside its group or on a
     * later group's start, the bar's end counting as one.
     */
    private fun piecesOf(from: Int, length: Int, starts: List<Int>, bar: Int, compound: Boolean): List<DrawnLength> {
        val pieces = mutableListOf<DrawnLength>()
        val end = from + length
        var position = from
        while (position < end) {
            if (position % 2 == 1) {
                val pulse = if (compound) DrawnLength.EIGHTH.sixteenths else DrawnLength.QUARTER.sixteenths
                val to = minOf((position / pulse + 1) * pulse, end)
                pieces += longestFirst(to - position)
                position = to
                continue
            }
            val next = starts.firstOrNull { it > position } ?: bar
            if (position !in starts) {
                val to = minOf(next, end)
                pieces += longestFirst(to - position)
                position = to
            } else {
                val value = DrawnLength.entries.last {
                    val ends = position + it.sixteenths
                    it.sixteenths <= end - position && (!compound || ends <= next || ends in starts || ends == bar)
                }
                pieces += value
                position += value.sixteenths
            }
        }
        return pieces
    }

    /** [sixteenths] as the longest drawn values that fill it, longest first: 6 is a dotted quarter, 3 a dotted eighth. */
    private fun longestFirst(sixteenths: Int): List<DrawnLength> {
        val pieces = mutableListOf<DrawnLength>()
        var left = sixteenths
        while (left > 0) {
            val next = DrawnLength.entries.last { it.sixteenths <= left }
            pieces += next
            left -= next.sixteenths
        }
        return pieces
    }
}
