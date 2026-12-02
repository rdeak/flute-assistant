// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.score

/**
 * A bar's signs that send the player elsewhere (since stage 2, spec `2026-11-26-musicxml-tunes-in-design.md`, "Reading
 * and the check"; stage 3 draws them): a [repeatStart] at its start; a [repeatEnd] at its end, how often the passage is
 * played (2 for a plain sign), 0 for none; the [endings] it belongs to (1 for a first ending), none for a bar in no
 * ending; [fine] and [daCapo] (D.C.) at its end; a [jump] the walk cannot take (D.S., a segno, a coda).
 */
data class BarSigns(
    val repeatStart: Boolean = false,
    val repeatEnd: Int = 0,
    val endings: Set<Int> = emptySet(),
    val fine: Boolean = false,
    val daCapo: Boolean = false,
    val jump: Boolean = false,
)

/**
 * The order a tune's bars are played in, its repeats written out in full, as players read them: a repeat sign goes back
 * to the last bar with a start sign, else to the bar after the last passage repeated, else to the first bar, and plays the
 * passage as often as it says, and at least as often as the endings around it are numbered (three endings, each under a
 * plain sign, are three passes); a bar of an ending is played only on the passes its numbers name; a D.C. at a bar's end
 * goes back to the first bar once and plays to the bar marked Fine (to the end with none), taking no repeat again and of
 * each group of endings only the bars of its highest number. A Fine met before the D.C. is passed.
 */
object Repeats {
    /** The most bars a tune is played through: far past what 200 steps fill. */
    const val MAX_BARS = 1_000

    /** [bars]' indexes in the order they are played, cut at [MAX_BARS] + 1; null when a bar has a [BarSigns.jump]. */
    fun order(bars: List<BarSigns>): List<Int>? {
        if (bars.any { it.jump }) return null
        val highest = runHighest(bars)
        val lastEndings = bars.indices.filterTo(mutableSetOf()) { bars[it].endings.isNotEmpty() && highest[it] in bars[it].endings }
        val order = mutableListOf<Int>()
        var at = 0
        var back = 0 // where a repeat sign goes back to
        var pass = 1 // which time through the passage this is
        var settled = false // the passage behind is done: the next bar in no ending starts a new one
        var daCapo = false // the D.C. was taken
        while (at < bars.size && order.size <= MAX_BARS) {
            val bar = bars[at]
            if (bar.endings.isEmpty() && settled) {
                back = at
                pass = 1
                settled = false
            }
            if (bar.repeatStart && back != at) {
                back = at
                pass = 1
            }
            if (bar.endings.isNotEmpty() && !(if (daCapo) at in lastEndings else pass in bar.endings)) {
                settled = true // an ending not played this time: the walk goes on past it
                at++
                continue
            }
            order += at
            if (daCapo && bar.fine) break
            if (!daCapo && bar.repeatEnd > 0) {
                // As often as the sign says, and at least as often as the endings around it are numbered: three
                // endings each under a plain sign are three passes (the final review of stage 2).
                if (pass < maxOf(bar.repeatEnd, highest[at])) {
                    pass++
                    at = back
                    settled = false // back into the passage: an ending's first bar behind does not end it
                    continue
                }
                settled = true
            }
            if (bar.endings.isNotEmpty()) settled = true
            if (bar.daCapo && !daCapo) {
                daCapo = true
                at = 0
                continue
            }
            at++
        }
        return order
    }

    /**
     * For each bar in a run of bars in endings, the highest ending number of its run (how many passes the run's endings
     * ask for; its bars holding it are the ones played after a D.C.); 0 for a bar in no ending.
     */
    private fun runHighest(bars: List<BarSigns>): IntArray {
        val highest = IntArray(bars.size)
        var at = 0
        while (at < bars.size) {
            if (bars[at].endings.isEmpty()) {
                at++
                continue
            }
            val run = (at until bars.size).takeWhile { bars[it].endings.isNotEmpty() }
            val most = run.maxOf { bars[it].endings.max() }
            run.forEach { highest[it] = most }
            at = run.last() + 1
        }
        return highest
    }

    /**
     * [measures] laid end to end in the order they are played, as one tune: where two side by side are both shorter than
     * a [bar] and together make exactly one (the bar before a repeat sign and the pickup it goes back to) they become one
     * measure. The first is never joined to the one after it: the pickup the first time through stays the pickup. A
     * measure joined to the one before it begins where that one ends, and [joined] gives it as it is written from there
     * (a reader's own rests are split by where they stand in the bar); by default it is as it was.
     */
    fun laidOut(measures: List<Measure>, bar: Duration, joined: (Measure, Duration) -> Measure = { measure, _ -> measure }): List<Measure> {
        val laid = mutableListOf<Measure>()
        for (measure in measures) {
            val last = laid.lastOrNull()
            if (laid.size > 1 && last != null && last.duration < bar && measure.duration < bar && last.duration + measure.duration == bar) {
                laid[laid.lastIndex] = Measure(last.notes + joined(measure, last.duration).notes)
            } else {
                laid += measure
            }
        }
        return laid
    }
}
