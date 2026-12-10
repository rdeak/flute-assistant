// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.metronome

import hr.bertlab.fluteassistant.domain.metronome.BeatStrength
import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import kotlin.math.max
import kotlin.math.roundToLong

/** One click, positioned on the sample timeline. */
data class ClickEvent(
    /** Absolute audio frame at which the click starts. */
    val frame: Long,
    val strength: BeatStrength,
    /** 0-based index of the beat within the bar. */
    val beatIndex: Int,
    val barIndex: Long,
)

/**
 * A fermata's hold in a run's tick (since 2026-12-10, plan Task 11): the tick is silent for [ms] where written time reaches
 * [atClick], counted in clicks from the session's first (the count-in's included); every later click comes that much later.
 */
data class ClickHold(val atClick: Double, val ms: Double)

/**
 * Produces the sample-accurate timeline of clicks for a [MetronomeConfig]: one on every beat.
 *
 * Positions are accumulated as doubles and rounded per event, so there is no cumulative
 * drift even at tempos whose beat length is not a whole number of frames. The config is
 * re-read on every call, so tempo and meter changes take effect without restarting the
 * stream; [retime] additionally lets a tempo change move the click that is already scheduled.
 *
 * [holds] (a run's tick, since 2026-12-10): the click after each hold's place waits for it, so the beat stops for the
 * hold and comes back on the bar's own beat, its numbers and accent as without it. A hold at or before the first click is
 * not waited for. With none, every click is where it was, to the frame.
 */
class ClickScheduler(private val sampleRate: Int, holds: List<ClickHold> = emptyList()) {
    private var position = 0.0
    private var beatIndex = 0
    private var barIndex = 0L

    /** Each hold's place, in clicks from the session's first, and its length in frames, in order of place. */
    private val holds: List<Pair<Double, Double>> = holds.sortedBy { it.atClick }.map { it.atClick to it.ms * sampleRate / 1000.0 }

    /** The clicks emitted so far. */
    private var emitted = 0

    // Where the last emitted click sat: the next one is a beat after it.
    private var lastEventPosition = Double.NaN

    /** Frame at which the next click (the one [next] will return) is due. */
    val nextFrame: Long get() = position.roundToLong()

    /** Returns the next click and advances the timeline by the beat that follows it. */
    fun next(config: MetronomeConfig): ClickEvent {
        val beatsPerBar = config.timeSignature.beatsPerBar

        // The bar may have got shorter since the previous call: keep the index valid.
        if (beatIndex >= beatsPerBar) {
            beatIndex = 0
            barIndex++
        }

        val event = ClickEvent(position.roundToLong(), config.timeSignature.accents[beatIndex], beatIndex, barIndex)
        lastEventPosition = position

        beatIndex++
        if (beatIndex >= beatsPerBar) {
            beatIndex = 0
            barIndex++
        }
        position += beatFrames(config)
        heldAfter(emitted)?.let { position += it }
        emitted++
        return event
    }

    /**
     * Re-derives the position of the *next* click from the last emitted one using the tempo in
     * [config], so a tempo change is heard at the very next click instead of one interval later.
     * The result is never earlier than [notBefore] (frames already rendered cannot be revisited).
     * @return the new frame of the next click.
     */
    fun retime(config: MetronomeConfig, notBefore: Long): Long {
        if (!lastEventPosition.isNaN()) {
            // A hold due before the next click still delays it.
            val next = lastEventPosition + beatFrames(config)
            position = max(heldAfter(emitted - 1)?.let { next + it } ?: next, notBefore.toDouble())
        }
        return position.roundToLong()
    }

    /** The frames of the holds after click [click] and up to the next, which waits for them; null for none. */
    private fun heldAfter(click: Int): Double? {
        if (holds.isEmpty()) return null
        val due = holds.filter { it.first > click && it.first <= click + 1 }
        return if (due.isEmpty()) null else due.sumOf { it.second }
    }

    private fun beatFrames(config: MetronomeConfig): Double {
        // Defensive: a corrupt persisted value must never produce a zero or negative interval.
        val bpm = config.bpm.coerceIn(MetronomeConfig.MIN_BPM, MetronomeConfig.MAX_BPM)
        return sampleRate * 60.0 / bpm
    }
}
