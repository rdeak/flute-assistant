// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.tuner

import kotlin.math.abs
import kotlin.math.max

/**
 * Finds the metronome's click (`ClickSynth`'s two: a 2 ms burst, then a 1600 or 2200 Hz tone dying within milliseconds)
 * in the microphone's samples, for Listen to me's count-in (since 2026-11-27, spec
 * `2026-11-27-flute-listen-on-the-beat-design.md`, "The clock": when a click is heard is measured from the click itself).
 *
 * It listens for the burst: the power of the samples' second difference (the high band, where a flute has little and
 * a click's burst much) over blocks of [BLOCK] samples. A click begins where that power over two blocks rises [RISE]
 * times over the [BASE] blocks before them, and its excess has fallen to under [DECAY] of itself [LOOK] blocks later (a
 * click dies away; a note, a g³ at the click's own pitch too, swells or holds). The tone's own band was tried first and
 * cannot see a click under a g² at the click's level (its second harmonic is 1568 Hz): the build's ledger, 2026-11-27.
 *
 * Call [find] for every window in turn: it remembers how much it has heard, so the zeros a first window starts with are
 * never a baseline, and each call looks at the onsets in its own span, [LOOK] blocks back from the window's end, so a
 * click is found once however the hops fall. A burst is taken from its first block that rises, whichever call's span
 * that block is in, and its other blocks with it (since 2026-12-02: a call that met the burst at a later block gave
 * a later first sample, and so found again, inside its own span, a click the call before had found).
 */
class ClickFinder(private val sampleRate: Int) {
    /** Samples heard so far, up to a window's length: all it is needed for (it never runs past, however long the flow). */
    private var heard = 0

    /**
     * [window] with its newest [hop] samples last: where a click begins, in ms from that hop's first sample; negative
     * (down to about [LOOK] blocks) for a click in the hop before, whose fall only this window shows; null for none.
     */
    fun find(window: FloatArray, hop: Int): Double? {
        heard = minOf(heard + hop, window.size)
        val end = window.size
        val blocks = end / BLOCK
        val first = end - blocks * BLOCK // blocks are counted from the window's end
        val power = DoubleArray(blocks) { burst(window, first + it * BLOCK) }
        val unheard = max(0, end - heard) // the zeros a window starts with
        // This call's span of onsets: the hop, moved back by the look-ahead its fall needs.
        val from = end - hop - LOOK * BLOCK
        val to = end - LOOK * BLOCK
        // Every burst the window holds, from its first block that rises: that block gives the click's first sample, and
        // the burst's other blocks (which rise too, and would give a later one) are passed over with it, in this span
        // or not. So a burst begun in the call before's span is not found again here from a block further on.
        var b = BASE
        while (b < blocks - LOOK) {
            val start = first + b * BLOCK
            if (start >= to) break
            if (start - BASE * BLOCK >= unheard && burstBegins(power, b)) {
                val onset = onset(window, start)
                if (onset in from until to) return (onset - (end - hop)) * 1000.0 / sampleRate
                b += LOOK // another call's to find
            } else {
                b++
            }
        }
        return null
    }

    /** Whether a burst begins at block [b] of [power]: it rises over the blocks before it and has died away [LOOK] on. */
    private fun burstBegins(power: DoubleArray, b: Int): Boolean {
        var base = 0.0
        for (i in b - BASE until b) base += power[i]
        base /= BASE
        if ((power[b] + power[b + 1]) / 2 < RISE * base + FLOOR) return false
        val peak = maxOf(power[b], power[b + 1])
        return power[b + LOOK] - base <= DECAY * (peak - base)
    }

    /** The mean power of the second difference over the [BLOCK] samples from [from]. */
    private fun burst(x: FloatArray, from: Int): Double {
        var sum = 0.0
        for (n in from until from + BLOCK) {
            val d = difference(x, n)
            sum += d * d
        }
        return sum / BLOCK
    }

    private fun difference(x: FloatArray, n: Int): Double = if (n < 2) 0.0 else (x[n] - 2 * x[n - 1] + x[n - 2]).toDouble()

    /** The click's first sample near the block at [start]: the first whose burst reaches half the strongest around it. */
    private fun onset(x: FloatArray, start: Int): Int {
        val range = max(2, start - BLOCK) until minOf(x.size, start + 2 * BLOCK)
        val strongest = range.maxOf { abs(difference(x, it)) }
        return range.first { abs(difference(x, it)) >= strongest / 2 }
    }

    companion object {
        /** Samples a block: 0.67 ms at 48 kHz. */
        const val BLOCK = 32

        /** Blocks before an onset its rise is measured against: 10.7 ms. */
        const val BASE = 16

        /** Blocks after an onset by which a click's burst has died away: 10.7 ms. */
        const val LOOK = 16

        /**
         * How many times its baseline the burst's power must rise, over two blocks. It was 2.5 until 2026-12-02, which
         * a steady hiss reaches by chance (35 clicks in ten minutes of white noise, at any level: two blocks are 64
         * samples, and their power strays that far) and the phone's own runs far more often: six finds a second with
         * no tick sounding, three in four of them under six times. Four is past what a steady hiss does; the phone's
         * tick, heard by its own microphone, rises twenty times and more nine times in ten, up to a thousand (the
         * runs of 2026-11-27 to 2026-11-30: of 404 clicks told, 123 have a find over six times where the tick is
         * heard and 127 over four, the four between as many as chance puts there), and a click at a note's own level
         * under it seventy. What it costs: in a room's noise a click is found from about a seventieth of full scale,
         * not a hundredth, which rose three times, no more than the hiss.
         */
        const val RISE = 6.0

        /** The share of its rise the burst may keep [LOOK] blocks on. */
        const val DECAY = 0.5

        /** Power no click is quieter than: digital silence is not a baseline. */
        const val FLOOR = 1e-9
    }
}
