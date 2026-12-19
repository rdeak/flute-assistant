// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.score

/**
 * One item of a tune's [Line], what sounds: a [Sounding] note, a [Silence] or a [Breath]. The keys, Play and Your turn
 * act on these; the screens and the logs call an item's index a step.
 */
sealed interface LineItem {
    /** How long it lasts: none for a breath. */
    val duration: Duration

    /** Its marks (since 2026-12-09): a silence's have no articulations, a breath has none. */
    val marks: Marks
}

/**
 * One sound: a written note with every note tied on to it, [pitch] for [duration]. [slurred]: slurred to the note
 * before it, which is a sounding note of another pitch (a slur to the same pitch is a tie: one sounding note). [marks]:
 * the whole note's, wherever its written pieces carry them ([Line.of]).
 */
data class Sounding(
    val pitch: Pitch,
    override val duration: Duration,
    val slurred: Boolean = false,
    override val marks: Marks = Marks.NONE,
) : LineItem {
    /** The MIDI number it sounds. */
    val midi: Int get() = pitch.midi
}

/** A silence: rests side by side, [duration] long together, with their [marks] (never an articulation). */
data class Silence(override val duration: Duration, override val marks: Marks = Marks.NONE) : LineItem

/** A breath after the item before it: no time. It belongs to that item, so a line never opens with one. It has no marks. */
data object Breath : LineItem {
    override val duration: Duration get() = Duration.ZERO
    override val marks: Marks get() = Marks.NONE
}

/**
 * A score's line: its [items] in order ([order]'s rules hold for them), [startMeasure] the measure each item begins in
 * (a breath: its note's), and [cuts], per measure, the item that begins on its first note, or null when a tie or a
 * silence runs into it from the bar before. A change to the line rewrites the score from a bar with a cut
 * (`Engraver.replace`).
 */
class Line(val items: List<LineItem>, val startMeasure: List<Int>, val cuts: List<Int?>) {
    companion object {
        /**
         * Reads [score] into its line, leniently: a pitched note with a tie from the note before, or slurred to it, of the
         * same MIDI number goes on with that sounding note; a note is slurred when a slur was open as it began and the
         * item before it sounds; a rest goes on with a silence before it; a note's breath closes its item and gives a
         * [Breath] after it. A slur ends at a rest and at a breath, as the app writes slurs (since the final review of
         * 2026-11-26: a slur a file left open over a rest would otherwise join a note added after it). What it gives is
         * always in order.
         *
         * The marks (since 2026-12-09): an item's articulations are its written pieces' together and its fermata any
         * piece's; its loudness and hairpin are its first piece's, and one on a later piece goes to the next item that
         * begins, unless that item has its own (at the tune's end it is dropped).
         */
        fun of(score: Score): Line = walk(score).line

        /** [score]'s line ([of]), and for each written note, in reading order, the index of the line item it is a piece of. */
        internal fun withPieces(score: Score): Pair<Line, List<Int>> = walk(score).let { it.line to it.itemOf }

        private class Walk(val line: Line, val itemOf: List<Int>)

        private fun walk(score: Score): Walk {
            val items = mutableListOf<LineItem>()
            val starts = mutableListOf<Int>()
            val cuts = mutableListOf<Int?>()
            val itemOf = mutableListOf<Int>()
            var slurOpen = false
            // A loudness and a hairpin met on a later piece of an item, for the next item that begins.
            var loudness: Loudness? = null
            var hairpin: Hairpin? = null
            fun begins(marks: Marks): Marks {
                val given = if (marks.loudness == null && loudness != null || marks.hairpin == null && hairpin != null) {
                    marks.copy(loudness = marks.loudness ?: loudness, hairpin = marks.hairpin ?: hairpin)
                } else {
                    marks
                }
                loudness = null
                hairpin = null
                return given
            }
            fun goesOn(marks: Marks, piece: Marks): Marks {
                piece.loudness?.let { loudness = it }
                piece.hairpin?.let { hairpin = it }
                return if (piece.articulations.isEmpty() && !piece.fermata) {
                    marks
                } else {
                    marks.copy(articulations = marks.articulations + piece.articulations, fermata = marks.fermata || piece.fermata)
                }
            }
            score.measures.forEachIndexed { measure, bar ->
                var cut: Int? = null
                bar.notes.forEachIndexed { at, note ->
                    val before = items.lastOrNull()
                    val goesOn = when (note) {
                        is Pitched -> {
                            val goesOn = before is Sounding && before.midi == note.pitch.midi && (note.tieStop || slurOpen)
                            if (goesOn) {
                                items[items.lastIndex] = before.copy(duration = before.duration + note.value.duration, marks = goesOn(before.marks, note.marks))
                            } else {
                                items += Sounding(note.pitch, note.value.duration, slurred = slurOpen && before is Sounding, marks = begins(note.marks))
                                starts += measure
                            }
                            if (note.slurStop) slurOpen = false
                            if (note.slurStart) slurOpen = true
                            goesOn
                        }
                        is Rest -> {
                            slurOpen = false
                            val goesOn = before is Silence
                            if (goesOn) {
                                items[items.lastIndex] = before.copy(duration = before.duration + note.value.duration, marks = goesOn(before.marks, note.marks.onRest))
                            } else {
                                items += Silence(note.value.duration, begins(note.marks.onRest))
                                starts += measure
                            }
                            goesOn
                        }
                    }
                    itemOf += items.lastIndex
                    if (at == 0 && !goesOn) cut = items.lastIndex
                    if (note.breath) {
                        slurOpen = false
                        items += Breath
                        starts += measure
                    }
                }
                cuts += cut
            }
            return Walk(Line(items, starts, cuts), itemOf)
        }

        /**
         * [items] put in order, by these rules in turn: a [Breath] at the start or after a breath is dropped; a [Sounding]
         * after anything but a sounding note is not slurred; a slurred sounding note of the MIDI number of the one before it
         * is merged into that one (a tie: lengths added, the first's slur kept); a [Silence] after a silence is merged. Two
         * items merged keep the first's marks and take what it lacks from the second ([Marks.joinedWith]).
         */
        fun order(items: List<LineItem>): Ordered {
            val kept = mutableListOf<LineItem>()
            val at = items.map { item ->
                val last = kept.lastOrNull()
                when (item) {
                    Breath -> if (last == null || last == Breath) -1 else kept.add(item).let { kept.lastIndex }
                    is Silence -> if (last is Silence) {
                        kept[kept.lastIndex] = last.copy(duration = last.duration + item.duration, marks = last.marks.joinedWith(item.marks))
                        kept.lastIndex
                    } else {
                        kept.add(item).let { kept.lastIndex }
                    }
                    is Sounding -> if (last !is Sounding) {
                        kept.add(item.copy(slurred = false)).let { kept.lastIndex }
                    } else if (item.slurred && item.midi == last.midi) {
                        kept[kept.lastIndex] = last.copy(duration = last.duration + item.duration, marks = last.marks.joinedWith(item.marks))
                        kept.lastIndex
                    } else {
                        kept.add(item).let { kept.lastIndex }
                    }
                }
            }
            return Ordered(kept, at)
        }
    }
}

/** This written note or rest with [marks], as they are given. */
fun Note.withMarks(marks: Marks): Note = when (this) {
    is Pitched -> copy(marks = marks)
    is Rest -> copy(marks = marks)
}

/** This item with [marks] (a silence's without articulations); a breath has none. */
fun LineItem.withMarks(marks: Marks): LineItem = when (this) {
    is Sounding -> copy(marks = marks)
    is Silence -> copy(marks = marks.onRest)
    Breath -> Breath
}

/** A line put in order ([Line.order]): its [items], and for each item given, [at]: where it went, the item it was merged into, or -1 when it was dropped. */
class Ordered(val items: List<LineItem>, val at: List<Int>)
