// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.tuner

import hr.bertlab.fluteassistant.domain.listen.PitchFrame

/**
 * A hop of the engine's window read a second time, finer: four frames a hop, each read every [STEP] samples (10.7 ms at
 * 48 kHz) over a window of [WINDOW] (43 ms, of which the detector reads the newest half, 21 ms, as it does of the
 * engine's 85). Listen to me's short notes are heard by these ([PitchFrame.finer], `BeatRun`, since 2026-12-02): the
 * engine's own frame reads 43 ms of sound, a note takes three of them alike, and a sixteenth at 120 a minute, 125 ms,
 * holds two whole ones; of these it holds eight or more. Pure Kotlin, shared by [AudioRecordTunerEngine] and the tests
 * that frame sound the engine's way. It costs about what the engine's own frames cost again (measured 2026-12-01: 6.5
 * ms of work a second of sound for those, 12 for these, on a laptop), so the engine reads them only when asked.
 *
 * A frame's level is its own window's and its quietest stretch its newest 21 ms (the engine's frame looks for the
 * quietest 21 ms of its hop; a finer hop is half a stretch). It finds no click: the engine's frame says where one is.
 */
class FinerFrames(private val sampleRate: Int) {
    private val detector = YinPitchDetector.forFlute(sampleRate, bufferSize = WINDOW)
    private val slice = FloatArray(WINDOW)

    /**
     * The finer frames of the newest [read] samples of [window] (the engine's, its newest sample last): one every [STEP]
     * samples, the last taking what is left of a short read, at least one; their hops add up to the read's.
     */
    fun of(window: FloatArray, read: Int): List<PitchFrame> {
        require(read in 1..window.size - WINDOW) { "a read of $read in a window of ${window.size}" }
        val count = maxOf(1, read / STEP)
        val frames = ArrayList<PitchFrame>(count)
        var from = 0
        for (i in 1..count) {
            val to = if (i == count) read else i * STEP
            System.arraycopy(window, window.size - read + to - WINDOW, slice, 0, WINDOW)
            val estimate = detector.detect(slice)
            frames += PitchFrame(
                frequency = estimate?.frequency,
                probability = estimate?.probability ?: 0.0,
                level = FrameLevels.level(slice),
                minLevel = FrameLevels.level(slice, WINDOW - FrameLevels.STRETCH, WINDOW),
                hopMs = PitchFrame.hopMsAt(sampleRate, to - from),
            )
            from = to
        }
        return frames
    }

    companion object {
        /** Samples a finer frame's detector sees: 43 ms at 48 kHz, half the engine's. */
        const val WINDOW = 2048

        /** Samples from one finer frame to the next: 10.7 ms at 48 kHz, a quarter of the engine's hop. */
        const val STEP = 512
    }
}
