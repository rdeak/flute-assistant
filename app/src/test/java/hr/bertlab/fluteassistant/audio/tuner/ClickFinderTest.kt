// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.tuner

import hr.bertlab.fluteassistant.audio.metronome.ClickSynth
import hr.bertlab.fluteassistant.audio.metronome.ClickVariant
import hr.bertlab.fluteassistant.ui.flute.FluteSound
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * [ClickFinder]: the metronome's click (`ClickSynth`'s two) found in the microphone's samples, framed as the engine frames
 * them (a 4096-sample window advanced 2048 at a time). At 48 kHz; "level" is the 99th percentile of |sample|.
 */
class ClickFinderTest {
    private val rate = 48_000
    private val hop = AudioRecordTunerEngine.HOP_SIZE

    /** Where in [samples] the finder found clicks, in samples from the start, every hop of it in turn. */
    private fun found(samples: FloatArray): List<Double> {
        val finder = ClickFinder(rate)
        val window = FloatArray(AudioRecordTunerEngine.WINDOW_SIZE)
        val finds = mutableListOf<Double>()
        var pos = 0
        while (pos + hop <= samples.size) {
            System.arraycopy(window, hop, window, 0, window.size - hop)
            System.arraycopy(samples, pos, window, window.size - hop, hop)
            finder.find(window, hop)?.let { ms -> finds += pos + ms * rate / 1000.0 }
            pos += hop
        }
        return finds
    }

    private fun withClick(background: FloatArray, at: Int, variant: ClickVariant, peak: Float): FloatArray {
        val out = background.copyOf()
        val click = ClickSynth.render(variant, rate)
        for (i in click.indices) if (at + i < out.size) out[at + i] += click[i] * peak / 0.9f
        return out
    }

    private fun level(samples: FloatArray): Float = samples.map { abs(it) }.sorted()[((samples.size - 1) * 0.99).toInt()]

    /** The room alone: a second of FluteSound's breath-like floor at -50 dB, with no note in it. */
    private val room: FloatArray = FluteSound.render(FluteSound.line(listOf(71 to 1), toneDb = -200.0)).copyOf(rate)

    @Test
    fun `a click in silence is found to the millisecond`() {
        for (background in listOf(FloatArray(rate), room)) {
            for (variant in ClickVariant.entries) for (into in listOf(5, 30)) for (peak in listOf(0.01f, 0.1f, 0.9f)) {
                val at = 4 * hop + into * rate / 1000
                val finds = found(withClick(background, at, variant, peak))
                val case = "$variant ${into}ms into a hop, peak $peak${if (background === room) ", in the room" else ""}: $finds"
                assertEquals(case, 1, finds.size)
                assertTrue(case, abs(finds.single() - at) <= 1.5 * rate / 1000)
            }
        }
    }

    @Test
    fun `a click under a note of its own level and louder`() {
        // g² (784 Hz), whose second harmonic is the BEAT click's own pitch.
        val note = FluteSound.render(FluteSound.line(listOf(79 to 1500)))
        val noteLevel = level(note.copyOfRange(rate, rate + rate / 2))
        for (variant in ClickVariant.entries) for (gain in listOf(1f, 10f)) {
            val at = rate + 7 * hop + 900
            val finds = found(withClick(note, at, variant, noteLevel * gain))
            val case = "$variant at ${gain}x the note: $finds"
            assertEquals(case, 1, finds.size)
            assertTrue(case, abs(finds.single() - at) <= 3.0 * rate / 1000)
        }
    }

    @Test
    fun `no click, none found`() {
        val cases = mapOf(
            "silence" to FloatArray(rate),
            "the room" to room,
            "a g3 beginning" to FluteSound.render(FluteSound.line(listOf(91 to 800))),
            "a tongued g3" to FluteSound.render(FluteSound.line(listOf(91 to 300, 91 to 300, 91 to 300), changeStopMs = 40)),
            "a staccato scale" to FluteSound.render(
                FluteSound.line(listOf(72, 74, 76, 77, 79, 81, 83, 84, 86, 88, 89, 91).map { it to 150 }, changeStopMs = 60),
            ),
        )
        for ((name, samples) in cases) assertEquals(name, emptyList<Double>(), found(samples))
    }

    @Test
    fun `a click across two hops is found once`() {
        // It begins 2 ms before a hop's end: one of the two hops finds it, at its own moment.
        val at = 5 * hop - 2 * rate / 1000
        val finds = found(withClick(room, at, ClickVariant.BEAT, 0.1f))
        assertEquals("$finds", 1, finds.size)
        assertTrue("$finds", abs(finds.single() - at) <= 1.5 * rate / 1000)
    }
}
