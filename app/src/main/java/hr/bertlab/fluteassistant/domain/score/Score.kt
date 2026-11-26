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
 * minute as the metronome counts them (a click is the time signature's beat), and its [measures]. Facts only: the rules
 * that write one are `engrave`'s, the ones that play it `perform`'s. An empty tune has no measure.
 */
data class Score(
    val time: TimeSignature = TimeSignature.FOUR_FOUR,
    val tempo: Int = MetronomeConfig.DEFAULT_BPM,
    val measures: List<Measure> = emptyList(),
) {
    /** True when it has no note at all. */
    val isEmpty: Boolean get() = measures.isEmpty()

    /** What sounds, in order ([Line.of]): read once per score, and not part of its equality. */
    val line: Line by lazy { Line.of(this) }
}
