// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.perform

import hr.bertlab.fluteassistant.domain.flute.HeardAsOne
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.bar
import hr.bertlab.fluteassistant.domain.score.sum
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/** One note or rest on the beat: from [start] to [end], in clicks from the first click of the tune's first bar. */
data class Timed(val index: Int, val item: LineItem, val start: Double, val end: Double)

/**
 * Where the animal stands: on the step at [index], [at] into it (where Play puts a click inside it). Before the tune
 * begins (since 2026-11-28) it stands on a stone of the lead-in, [stone] (the first is 0), and then [index] is the first
 * slot's and [at] nothing; null once it is on the tune.
 */
data class Place(val index: Int, val at: Duration, val stone: Int? = null)

/**
 * A fermata's hold on the beat (since 2026-12-10, plan Task 11): written time stops [at] clicks from the start of the
 * tune's first bar, where its item ends, for [ms]; no click falls in it.
 */
data class TimedHold(val at: Double, val ms: Double)

/**
 * A line laid on the beat for Listen to me (since 2026-11-27, spec `2026-11-27-flute-listen-on-the-beat-design.md`), the
 * times Play plays it by. [slots]: its notes and rests in order (a breath has none; notes heard as one, [HeardAsOne], are
 * one slot at the first's index, as long as all of them). [countIn]: the clicks before the tune's first bar begins, one
 * bar's. [pulse]: the knob's. A tune with a pickup starts that far into its first bar, so after the count-in's bar the
 * clicks run on up to the pickup: all the clicks before the first slot are the [leadIn], a stone each on the staff.
 *
 * [holds] (since 2026-12-10, spec `2026-12-09-flute-marks-and-dynamics-design.md`, "Your turn": the tick waits; plan
 * Task 11): its fermatas' holds, in order, when it was given them ([of]), as Your turn's run is. Each is time with no
 * click: [msAt] counts it from its place on and [clicksAt] stands still through it, while the slots, [placeAt] and
 * [leadIn] stay in written time, as without it (the clicks keep their numbers). With none, every time is as before, to the bit.
 */
data class Timetable(val slots: List<Timed>, val countIn: Int, val pulse: Pulse, val holds: List<TimedHold> = emptyList()) {

    /** Each slot's start and end as written time from the start of the tune's first bar: a click's place in it is exact, as in Play. */
    private val written: List<Pair<Duration, Duration>> = slots.map { pulse.click.scaledBy(it.start) to pulse.click.scaledBy(it.end) }

    /** Where the tune starts in its first bar: a pickup's place, nothing for a tune that starts on the bar. */
    val startAt: Duration get() = written.firstOrNull()?.first ?: Duration.ZERO

    /**
     * The clicks before the first slot begins (since 2026-11-28): the [countIn] and, with a pickup, the clicks up to it;
     * a click at the pickup's own start is the tune's. Counted in written time, as [placeAt] counts.
     */
    val leadIn: Int get() = countIn + startAt / pulse.click + if (startAt % pulse.click > Duration.ZERO) 1 else 0

    /**
     * How long after the lead-in's last click the first slot begins, in ms (since 2026-11-28, for Play's count-in, whose
     * first note is asked for that long after its last tick): a click's, or with a pickup off the beat what the pickup
     * leaves of one (an eighth before the bar begins half a click after the last click); a click's with no slot.
     */
    val leadGapMs: Double
        get() = slots.firstOrNull()?.let { msAt(it.start) - msAt((leadIn - 1 - countIn).toDouble()) } ?: pulse.clickMs

    /**
     * When the place [clicks] into the tune's first bar is, in ms after the count-in's first click: every hold at it or
     * before it waited through (a hold's own place is where it ends, the next slot's start).
     */
    fun msAt(clicks: Double): Double {
        val written = (countIn + clicks) * pulse.clickMs
        return if (holds.isEmpty()) written else written + holds.sumOf { if (it.at <= clicks) it.ms else 0.0 }
    }

    /** [msAt]'s inverse: where in the tune [ms] after the count-in's first click is, in clicks; inside a hold, the hold's place. */
    fun clicksAt(ms: Double): Double = locate(ms) { hold, passed -> hold?.at ?: ((ms - passed) / pulse.clickMs - countIn) }

    /** The hold [ms] after the count-in's first click falls in; null outside every hold. */
    fun holdAt(ms: Double): TimedHold? = locate(ms) { hold, _ -> hold }

    /**
     * The click of a run heard last by [ms] after the count-in's first (that click is 0, and click n comes at
     * `msAt(n - countIn)`): in a hold, the one before it, as the next waits for its end.
     */
    fun clickBefore(ms: Double): Int = locate(ms) { hold, passed ->
        if (hold != null) ceil(countIn + hold.at).toInt() - 1 else floor((ms - passed) / pulse.clickMs).toInt()
    }

    /**
     * The hold [ms] falls in, if any, and the ms of the holds wholly before it, handed to [use]: Listen to me asks every frame
     * of the microphone, so nothing is made to carry the two.
     */
    private inline fun <T> locate(ms: Double, use: (hold: TimedHold?, passed: Double) -> T): T {
        var passed = 0.0
        for (hold in holds) {
            val from = (countIn + hold.at) * pulse.clickMs + passed
            if (ms < from) break
            if (ms < from + hold.ms) return use(hold, passed)
            passed += hold.ms
        }
        return use(null, passed)
    }

    /** The slot whose time [clicks] falls in; null before the first and after the last. */
    fun slotAt(clicks: Double): Timed? = slots.firstOrNull { clicks >= it.start && clicks < it.end }

    /**
     * Where the animal stands on click [click] of a run (the count-in's first is 0): through the count-in and up to a
     * pickup, on that click's stone of the lead-in ([Place.stone]: a stone a click, [leadIn] of them, before the first
     * slot, which is a rest when the tune opens with one: Play walks it, so nothing hops back; until 2026-11-28 it hopped
     * on the spot at the first slot's head); then on the slot the click falls in, where Play puts that click in it (an
     * eighth in, in a note that began off the beat); null after the last slot.
     */
    fun placeAt(click: Int): Place? {
        val first = slots.firstOrNull() ?: return null
        val atClick = pulse.click * (click - countIn) // from the start of the tune's first bar
        if (atClick < startAt) return Place(first.index, Duration.ZERO, stone = click)
        val at = written.indexOfFirst { (start, end) -> atClick >= start && atClick < end }
        if (at < 0) return null
        return Place(slots[at].index, atClick - written[at].first)
    }

    companion object {
        /**
         * [items], a line in order (`Line.order`), on the beat at [pulse], the tune starting [startAt] into its first bar,
         * waiting through [holds] (its fermatas', [Holds.of]; none unless given: Your turn's run gives them, Play's
         * count-in and a replay of a run whose tick did not wait do not).
         */
        fun of(items: List<LineItem>, pulse: Pulse, startAt: Duration = Duration.ZERO, holds: List<FermataHold> = emptyList()): Timetable {
            val click = pulse.click
            val slots = mutableListOf<Timed>()
            var at = startAt
            var index = 0
            while (index < items.size) {
                val item = items[index]
                if (item == Breath) {
                    index++
                    continue
                }
                val last = HeardAsOne.last(items, index)
                val length = (index..last).fold(Duration.ZERO) { sum, step -> sum + items[step].duration }
                slots += Timed(index, item, at.inClicks(click), (at + length).inClicks(click))
                at += length
                index = last + 1
            }
            val timed = holds.map { TimedHold((startAt + it.at).inClicks(click), pulse.ms(it.length)) }
            return Timetable(slots, countIn = pulse.timeSignature.beatsPerBar, pulse = pulse, holds = timed)
        }

        /**
         * [items] (a line in order) cut to the part [steps] (since 2026-12-15, spec `2026-12-15-flute-play-a-part-design.md`,
         * "Play with a part", the count-in): a slot for each note and rest of the part only, at the whole line's own
         * indexes, and notes heard as one stop at the part's last step (one that starts before the part is its own first
         * note). Timed from the start of the bar the part's first step starts in, so [Timetable.startAt] is the part's place
         * in that bar (the tune's [startAt] and the lengths before the part, less whole bars) and [Timetable.leadIn] and
         * [Timetable.leadGapMs] follow the rule for a pickup: a bar's count-in, then the clicks up to the part's first
         * step. Of [holds] (the whole line's, [Holds.of]; none for Play's count-in) it waits through those of the part's
         * own steps alone, at their places in the part's time (since 2026-12-16, plan Task 9: Listen to me's run of a part,
         * whose tick waits at them as the whole tune's does): the hold of the step just before the part, where the part's
         * first step begins, is not the part's, and the part's last step's is. The whole line as a part is [of] itself,
         * holds and all. [steps] come from `ChosenPart` (`first in 0..last`); a range that reaches past the line is cut to
         * it, and one wholly past it or before it, or an empty one, gives no slot (as `Performance.window` gives no moment).
         * The tune's [startAt] is not in what it gives: [tuneStartOf] works it back out (a run's session records it).
         */
        fun ofPart(items: List<LineItem>, steps: IntRange, pulse: Pulse, startAt: Duration, holds: List<FermataHold> = emptyList()): Timetable {
            val first = steps.first.coerceAtLeast(0)
            val last = steps.last.coerceAtMost(items.lastIndex)
            if (first > last) return of(emptyList(), pulse)
            val before = lengthBefore(items, first)
            // A hold's place is from the line's start: the part's own are from the part's first step.
            val own = holds.filter { it.index in first..last }.map { it.copy(index = it.index - first, at = it.at - before) }
            val part = of(items.subList(first, last + 1), pulse, (startAt + before) % pulse.timeSignature.bar, own)
            return part.copy(slots = part.slots.map { it.copy(index = it.index + first) })
        }

        /**
         * The whole line's timetable ([of]) with no [steps], a part's ([ofPart]) with them: what Play and a run count in by,
         * a part chosen or not.
         */
        fun of(items: List<LineItem>, steps: IntRange?, pulse: Pulse, startAt: Duration, holds: List<FermataHold> = emptyList()): Timetable =
            if (steps == null) of(items, pulse, startAt, holds) else ofPart(items, steps, pulse, startAt, holds)

        /**
         * [ofPart]'s inverse for the start (since 2026-12-16, the review of Task 9): the tune's own start in its first bar,
         * given [part], the timetable [ofPart] made of [items] for [steps]. [part] starts at the part's place in its bar, the
         * tune's start and the lengths before the part less whole bars, so those lengths are taken off again, less whole
         * bars; that is the tune's start itself, as a tune starts less than a bar into its first bar (`Score.startAt`). A
         * run over a part's session writes it (`session.pulse start=`), so its replay builds the same part with [ofPart].
         * Only for a part with a slot: [ofPart]'s timetable of a part wholly past the line or empty starts at zero and
         * says nothing of the tune's start (no run starts over such a part).
         */
        fun tuneStartOf(items: List<LineItem>, steps: IntRange, part: Timetable): Duration {
            val bar = part.pulse.timeSignature.bar
            val before = lengthBefore(items, steps.first.coerceIn(0, items.size))
            return (part.startAt + bar - before % bar) % bar
        }

        /** How long [items] before step [first] last, in written time. */
        private fun lengthBefore(items: List<LineItem>, first: Int): Duration = items.subList(0, first).map { it.duration }.sum()

        /** This written time in clicks of [click] (a quarter in x/4). */
        private fun Duration.inClicks(click: Duration): Double = (this / Duration.SIXTEENTH).toDouble() / (click / Duration.SIXTEENTH)

        /** [clicks] of this click as written time, to the nearest sixteenth (clicks read back from [inClicks] are exact). */
        private fun Duration.scaledBy(clicks: Double): Duration = Duration.SIXTEENTH * (clicks * (this / Duration.SIXTEENTH)).roundToInt()
    }
}
