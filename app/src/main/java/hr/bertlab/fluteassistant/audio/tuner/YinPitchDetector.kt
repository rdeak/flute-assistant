// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.tuner

import hr.bertlab.fluteassistant.domain.tuner.FluteRange
import hr.bertlab.fluteassistant.domain.tuner.NoteMath
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** A fundamental-frequency estimate. [probability] is 1 - (normalized YIN aperiodicity). */
data class PitchEstimate(val frequency: Double, val probability: Double)

/**
 * Monophonic pitch detector based on the YIN algorithm
 * (de Cheveigné & Kawahara, 2002), with three additions:
 *
 * 1. A silence gate on RMS so an idle microphone does not produce random notes.
 * 2. A period refinement step: after YIN finds the period `T`, the raw difference
 *    function is re-evaluated around `k·T` for increasing `k`. Dividing the interpolated
 *    minimum by `k` sharpens the estimate by roughly a factor of `k`, which matters for
 *    high notes where one period spans only ~20 samples.
 *
 * 3. The absolute threshold (step 4) takes the first stretch of lags under the threshold, looked for from the
 *    shortest lag there is, and the lowest point of the whole stretch, read on past the search's end while it runs
 *    (since 2026-12-02). YIN as written walks down from the first lag under the threshold and stops at the first
 *    rise: on a low note the dip is some twenty lags wide and breath puts small rises on its near side, so the walk
 *    stopped short of the bottom and c1 to e1 read sharp, 8 to 18 cents through the tuner's rules, with a probability
 *    read short of the bottom too. A stretch whose lowest point lies outside the search is no pitch: a tone above
 *    the range was its own second multiple before, an octave low and sure of it (2510 to 4780 Hz at 48 kHz), and a
 *    voice a little under the range the range's lowest note (2026-11-14, and again in noise until this).
 *
 * It reads the newest half of the buffer, where the caller appends each hop (`differenceAt`).
 * Until 2026-11-10 it read the oldest half, as YIN is usually written, and so heard every note
 * one frame (43 ms) late: on the phone's recorded "Your turn" sessions of 2026-11-05 the change
 * moved 60 of 66 notes one or two frames earlier and no mark. The listening rules count frames,
 * so check a change here on the recorded sessions (the `sessions` skill), not on tone alone.
 *
 * Pure Kotlin, no Android dependencies, so it is unit-tested on the JVM.
 *
 * [threshold] is the first of two confidence gates: a frame is returned only when the
 * normalized difference dips under it (0.2 means probability >= 0.8), and `TunerViewModel`
 * then applies `MIN_PROBABILITY` on top. Lower makes the detector stricter against breathy
 * input; higher risks the dip at half the period being accepted, an octave-up error on a low
 * note with a strong second harmonic. Change the two together and judge them on noisy real
 * recordings, not clean ones (see `MIN_PROBABILITY`).
 */
class YinPitchDetector(
    private val sampleRate: Int,
    private val bufferSize: Int = DEFAULT_BUFFER_SIZE,
    private val threshold: Double = 0.2,
    minFrequency: Double = 50.0,
    maxFrequency: Double = 3000.0,
    private val silenceRms: Double = 1e-4,
) {
    private val halfSize = bufferSize / 2
    private val tauMin = max(2, floor(sampleRate / maxFrequency).toInt())
    private val tauMax = min(halfSize - 2, ceil(sampleRate / minFrequency).toInt())

    // Scratch buffers reused between calls (not thread-safe; one detector per thread).
    private val difference = DoubleArray(halfSize)
    private val cmnd = DoubleArray(halfSize)
    private val refineLocal = DoubleArray(2 * REFINE_WINDOW + 3)

    // How far d and d' are read for the buffer in hand, and d's sum up to there (step 3's mean).
    private var read = 0
    private var runningSum = 0.0

    /**
     * @param buffer exactly [bufferSize] mono samples in [-1, 1], the oldest first.
     * @return the detected pitch, or null for silence / unpitched input.
     */
    fun detect(buffer: FloatArray): PitchEstimate? {
        require(buffer.size == bufferSize) { "expected $bufferSize samples, got ${buffer.size}" }
        if (FrameLevels.rms(buffer, 0, buffer.size) < silenceRms) return null

        // Steps 1 to 3: the difference function d(tau) and its cumulative mean normalized form d'(tau), over the
        // search range and one lag past it. Step 4 reads on from there only while a dip runs on ([readTo]).
        cmnd[0] = 1.0
        runningSum = 0.0
        read = 0
        readTo(buffer, tauMax + 1)

        // Step 4: absolute threshold - the first stretch under the threshold, looked for from the shortest lag there
        // is, and the lowest point of that whole stretch, however far it runs.
        var tau = FIRST_LAG
        while (tau <= tauMax && cmnd[tau] >= threshold) tau++
        if (tau > tauMax) return null
        var found = tau
        while (tau < halfSize - 1) {
            readTo(buffer, tau + 1)
            if (cmnd[tau + 1] >= threshold) break
            tau++
            if (cmnd[tau] < cmnd[found]) found = tau
        }
        // A dip whose lowest point lies outside the search is a period outside the range, not a pitch: shorter (a
        // whistle, an alarm), where the range's first dip would be its second multiple, an octave low; or longer (a
        // voice a little under the flute), where the end of the search would be the range's lowest note.
        if (found !in tauMin..tauMax) return null

        // Step 5: parabolic interpolation for sub-sample accuracy.
        val probability = (1.0 - cmnd[found]).coerceIn(0.0, 1.0)
        var period = parabolicMinimum(cmnd, found, tauMax)

        // Step 6: refine using multiples of the period.
        period = refinePeriod(buffer, period)

        return PitchEstimate(frequency = sampleRate / period, probability = probability)
    }

    /** Reads d(tau) and d'(tau) of [buffer] on, up to and including [lag]; what is already read stays. */
    private fun readTo(buffer: FloatArray, lag: Int) {
        while (read < lag) {
            read++
            difference[read] = differenceAt(buffer, read)
            runningSum += difference[read]
            cmnd[read] = if (runningSum == 0.0) 1.0 else difference[read] * read / runningSum
        }
    }

    /**
     * The squared difference between a stretch of [halfSize] samples and the same stretch [tau]
     * later, the later one ending on the buffer's last sample: the newest sound, which the
     * caller puts at the end.
     */
    private fun differenceAt(x: FloatArray, tau: Int): Double {
        var sum = 0.0
        val end = bufferSize - tau
        for (i in end - halfSize until end) {
            val delta = (x[i] - x[i + tau]).toDouble()
            sum += delta * delta
        }
        return sum
    }

    /**
     * Doubles `k` while `k·period` still fits in the lag range, each time re-centering the
     * estimate on the local minimum of the raw difference function near `k·period`.
     */
    private fun refinePeriod(buffer: FloatArray, initialPeriod: Double): Double {
        var estimate = initialPeriod
        var k = 2
        val maxLag = halfSize - 1
        val local = refineLocal
        while (k * estimate + REFINE_WINDOW + 1 <= maxLag) {
            val center = (k * estimate).roundToInt()
            val lo = center - REFINE_WINDOW - 1
            for (i in local.indices) local[i] = differenceAt(buffer, lo + i)

            var best = 1
            for (i in 2 until local.size - 1) if (local[i] < local[best]) best = i
            // A minimum on the window edge means the guess was off; stop refining.
            if (best == 1 || best == local.size - 2) break

            val refinedLag = (lo + best) + parabolicOffset(local[best - 1], local[best], local[best + 1])
            estimate = refinedLag / k
            k *= 2
        }
        return estimate
    }

    /** The minimum at [index] moved to its parabola's vertex; one on the search's ends (lag 1 or [hi]) stays where it is. */
    private fun parabolicMinimum(values: DoubleArray, index: Int, hi: Int): Double {
        if (index !in 2..<hi) return index.toDouble()
        return index + parabolicOffset(values[index - 1], values[index], values[index + 1])
    }

    /** Offset (-0.5..0.5) of the vertex of the parabola through three equally spaced samples. */
    private fun parabolicOffset(s0: Double, s1: Double, s2: Double): Double {
        val denominator = 2.0 * (2.0 * s1 - s2 - s0)
        if (denominator == 0.0) return 0.0
        return ((s2 - s0) / denominator).coerceIn(-0.5, 0.5)
    }

    companion object {
        /** Samples the detector reads at once: 85 ms at 48 kHz. */
        const val DEFAULT_BUFFER_SIZE = 4096

        /** Lags searched on either side of a multiple of the period when refining it. */
        private const val REFINE_WINDOW = 3

        /** The shortest lag a period can be: two samples, the highest tone a rate carries. */
        private const val FIRST_LAG = 2

        /**
         * RMS below which a frame is silence: about -60 dBFS, above microphone hiss and a
         * quiet room but well under a softly played note. Checked on a real phone; the
         * emulator has no audio.
         */
        const val QUIET_ROOM_RMS = 1e-3

        /**
         * The detector the tuner uses: it searches one semitone beyond [FluteRange] on either
         * side, so voices and mains hum below the flute cannot register as low notes (nor, since
         * 2026-11-14, as the lowest pitch searched: see step 4 of [detect]), a sound above it gives no pitch
         * (since 2026-12-02, the same step: it was a note an octave lower), and it gates on [QUIET_ROOM_RMS].
         */
        fun forFlute(sampleRate: Int, bufferSize: Int = DEFAULT_BUFFER_SIZE): YinPitchDetector = YinPitchDetector(
            sampleRate = sampleRate,
            bufferSize = bufferSize,
            minFrequency = NoteMath.midiToFrequency(FluteRange.LOWEST_MIDI - 1),
            maxFrequency = NoteMath.midiToFrequency(FluteRange.HIGHEST_MIDI + 1),
            silenceRms = QUIET_ROOM_RMS,
        )
    }
}
