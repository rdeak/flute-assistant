// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.tuner

import hr.bertlab.fluteassistant.domain.listen.PitchFrame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * [FinerFrames]: a hop of the engine's window read as four frames, each its own 21 ms. At 48 kHz, framed as the engine
 * frames (a 4096-sample window advanced 2048 at a time).
 */
class FinerFramesTest {
    private val rate = 48_000
    private val window = AudioRecordTunerEngine.WINDOW_SIZE
    private val hop = AudioRecordTunerEngine.HOP_SIZE

    /** Every hop's finer frames of [samples], and the engine's own frame of that hop beside them. */
    private fun heard(samples: FloatArray): List<Pair<PitchFrame, List<PitchFrame>>> {
        val finer = FinerFrames(rate)
        val detector = YinPitchDetector.forFlute(rate, bufferSize = window)
        val w = FloatArray(window)
        return (0 until samples.size / hop).map { k ->
            System.arraycopy(w, hop, w, 0, window - hop)
            System.arraycopy(samples, k * hop, w, window - hop, hop)
            val estimate = detector.detect(w)
            PitchFrame(estimate?.frequency, estimate?.probability ?: 0.0, FrameLevels.level(w), FrameLevels.minLevel(w, hop)) to finer.of(w, hop)
        }
    }

    /** [ms] of an a1 from [fromMs], silence around it, in [totalMs] of sound. */
    private fun note(fromMs: Int, ms: Int, totalMs: Int = 600): FloatArray = FloatArray(totalMs * rate / 1000) { i ->
        val at = i * 1000.0 / rate
        if (at >= fromMs && at < fromMs + ms) (0.3 * sin(2 * PI * 440.0 * i / rate)).toFloat() else 0f
    }

    private fun PitchFrame.isA1() = frequency != null && probability >= 0.85 && abs(1200 * kotlin.math.log2(frequency!! / 440.0)) < 30

    @Test
    fun `a hop is four finer frames a quarter of it each`() {
        for ((_, fine) in heard(note(0, 600))) {
            assertEquals(4, fine.size)
            for (frame in fine) assertEquals(PitchFrame.hopMsAt(rate) / 4, frame.hopMs, 1e-9)
        }
    }

    // A sixteenth at 120 a minute is 125 ms: the engine's frames that read it are three or four (two of them wholly in
    // it), and a note takes three alike. Read every 10.7 ms, each frame its own 21 ms, the same note is eight frames or
    // more, twice as many at the least.
    @Test
    fun `a note of 125 ms is heard in a few of the engine's frames and in twice as many finer ones`() {
        for (fromMs in listOf(100, 110, 120, 130, 140)) {
            val frames = heard(note(fromMs, 125))
            val coarse = frames.count { it.first.isA1() }
            val fine = frames.sumOf { (_, fine) -> fine.count { it.isA1() } }
            assertTrue("from $fromMs ms: the engine's frames at a1: $coarse", coarse in 2..4)
            assertTrue("from $fromMs ms: finer frames at a1: $fine against $coarse", fine >= 8 && fine >= 2 * coarse)
        }
    }

    @Test
    fun `a finer frame's level is its own 43 ms and its quietest stretch its newest 21 ms`() {
        // The note stops 21 ms before a hop ends: that hop's last finer frame still holds sound, and its newest 21 ms none.
        val stopAt = 6 * hop - 1024
        val samples = FloatArray(8 * hop) { i -> if (i < stopAt) (0.3 * sin(2 * PI * 440.0 * i / rate)).toFloat() else 0f }
        val last = heard(samples)[5].second.last()
        assertTrue("level ${last.level}", last.level > 0.5f)
        assertEquals(0f, last.minLevel, 0f)
    }

    @Test
    fun `a short read is finer frames that add up to what was read`() {
        val finer = FinerFrames(rate)
        val w = FloatArray(window)
        for (read in listOf(2048, 1536, 1024, 700, 512, 100)) {
            val fine = finer.of(w, read)
            assertEquals("read $read", PitchFrame.hopMsAt(rate, read), fine.sumOf { it.hopMs }, 1e-9)
            assertEquals("read $read", maxOf(1, read / 512), fine.size)
        }
    }
}
