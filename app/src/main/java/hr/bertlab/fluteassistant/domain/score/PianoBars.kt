// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.score

import hr.bertlab.fluteassistant.domain.metronome.TimeSignature

/**
 * The piano's bar lines, in ticks ([PianoTime]), for a tune in [time] that starts [startAt] into its first bar
 * ([Score.startAt]: a pickup's bar is that much shorter, a whole bar with none). The one grid the piano's page, its writing
 * row and its part in a book are cut by.
 */
class PianoBars(time: TimeSignature, startAt: Duration = Duration.ZERO) {
    constructor(score: Score) : this(score.time, score.startAt)

    /** A bar of the time. */
    val bar: Int = PianoTime.of(time.bar).ticks

    /** How far into its bar the tune starts. */
    val startAt: Int = PianoTime.of(startAt).ticks

    /** The first bar line: where the first bar ends. */
    private val first = bar - this.startAt

    /** Whether a bar line falls at [t]: at the first bar's end and each bar on from it; none at the start. */
    fun isLine(t: Int): Boolean = t >= first && (t - first) % bar == 0

    /** The first bar line after [t]: where the bar [t] stands in ends. */
    fun lineAfter(t: Int): Int = if (t < first) first else first + ((t - first) / bar + 1) * bar

    /** How far into its bar [t] stands. */
    fun into(t: Int): Int = (t + startAt).mod(bar)
}
