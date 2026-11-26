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
}

/**
 * One sound: a written note with every note tied on to it, [pitch] for [duration]. [slurred]: slurred to the note
 * before it, which is a sounding note of another pitch (a slur to the same pitch is a tie: one sounding note).
 */
data class Sounding(val pitch: Pitch, override val duration: Duration, val slurred: Boolean = false) : LineItem {
    /** The MIDI number it sounds. */
    val midi: Int get() = pitch.midi
}

/** A silence: rests side by side, [duration] long together. */
data class Silence(override val duration: Duration) : LineItem

/** A breath after the item before it: no time. It belongs to that item, so a line never opens with one. */
data object Breath : LineItem {
    override val duration: Duration get() = Duration.ZERO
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
         */
        fun of(score: Score): Line {
            val items = mutableListOf<LineItem>()
            val starts = mutableListOf<Int>()
            val cuts = mutableListOf<Int?>()
            var slurOpen = false
            score.measures.forEachIndexed { measure, bar ->
                var cut: Int? = null
                bar.notes.forEachIndexed { at, note ->
                    val before = items.lastOrNull()
                    val goesOn = when (note) {
                        is Pitched -> {
                            val goesOn = before is Sounding && before.midi == note.pitch.midi && (note.tieStop || slurOpen)
                            if (goesOn) {
                                items[items.lastIndex] = (before as Sounding).copy(duration = before.duration + note.value.duration)
                            } else {
                                items += Sounding(note.pitch, note.value.duration, slurred = slurOpen && before is Sounding)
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
                                items[items.lastIndex] = Silence((before as Silence).duration + note.value.duration)
                            } else {
                                items += Silence(note.value.duration)
                                starts += measure
                            }
                            goesOn
                        }
                    }
                    if (at == 0 && !goesOn) cut = items.lastIndex
                    if (note.breath) {
                        slurOpen = false
                        items += Breath
                        starts += measure
                    }
                }
                cuts += cut
            }
            return Line(items, starts, cuts)
        }

        /**
         * [items] put in order, by these rules in turn: a [Breath] at the start or after a breath is dropped; a [Sounding]
         * after anything but a sounding note is not slurred; a slurred sounding note of the MIDI number of the one before it
         * is merged into that one (a tie: lengths added, the first's slur kept); a [Silence] after a silence is merged.
         */
        fun order(items: List<LineItem>): Ordered {
            val kept = mutableListOf<LineItem>()
            val at = items.map { item ->
                val last = kept.lastOrNull()
                when (item) {
                    Breath -> if (last == null || last == Breath) -1 else kept.add(item).let { kept.lastIndex }
                    is Silence -> if (last is Silence) {
                        kept[kept.lastIndex] = Silence(last.duration + item.duration)
                        kept.lastIndex
                    } else {
                        kept.add(item).let { kept.lastIndex }
                    }
                    is Sounding -> if (last !is Sounding) {
                        kept.add(item.copy(slurred = false)).let { kept.lastIndex }
                    } else if (item.slurred && item.midi == last.midi) {
                        kept[kept.lastIndex] = last.copy(duration = last.duration + item.duration)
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

/** A line put in order ([Line.order]): its [items], and for each item given, [at]: where it went, the item it was merged into, or -1 when it was dropped. */
class Ordered(val items: List<LineItem>, val at: List<Int>)
