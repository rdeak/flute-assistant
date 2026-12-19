// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.score

import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature

/** One bar of the page, MusicXML's `measure`: its written [notes] in order. Its number is its place in the score. */
data class Measure(val notes: List<Note>) {
    /** How long its notes last together. */
    val duration: Duration get() = notes.map { it.value.duration }.sum()
}

/**
 * A tune as the page prints it, MusicXML's `score-partwise` with one part: its [time] signature, its [tempo] in clicks a
 * minute as the metronome counts them (a click is the time signature's beat), and its [measures]. Since stage 2
 * (2026-11-26) also its [key] signature and its [pickup]: how long its first bar is when that bar is short (an upbeat,
 * MusicXML's `implicit` measure), [Duration.ZERO] for none; both are facts of the whole tune. Facts only: the rules
 * that write one are `engrave`'s, the ones that play it `perform`'s. Since 2026-12-08 also its [piano] part, empty by
 * default (spec `2026-12-08-flute-piano-design.md`): every change to the flute's line carries it over. An empty tune
 * has no measure and no piano.
 */
data class Score(
    val time: TimeSignature = TimeSignature.FOUR_FOUR,
    val tempo: Int = MetronomeConfig.DEFAULT_BPM,
    val measures: List<Measure> = emptyList(),
    val key: KeySignature = KeySignature.NONE,
    val pickup: Duration = Duration.ZERO,
    val piano: PianoPart = PianoPart.EMPTY,
) {
    /** True when it has no note at all: neither the flute nor the piano. The flute's own line is [line]. */
    val isEmpty: Boolean get() = measures.isEmpty() && piano.isEmpty

    /**
     * Where the tune's first note stands in its bar: the bar less the [pickup], zero with none. The engraver writes the
     * first bar from here, and Play and Your turn count the clicks from here.
     */
    val startAt: Duration get() = if (pickup > Duration.ZERO) time.bar - pickup else Duration.ZERO

    /** How long measure [index] is when full: the [pickup] for the first one under a pickup, else a bar. */
    fun fullAt(index: Int): Duration = if (index == 0 && pickup > Duration.ZERO) pickup else time.bar

    /** What sounds, in order ([Line.of]): read once per score, and not part of its equality. */
    val line: Line by lazy { Line.of(this) }
}
