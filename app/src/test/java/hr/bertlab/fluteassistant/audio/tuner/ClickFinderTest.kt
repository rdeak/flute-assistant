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
import kotlin.math.sin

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

    // In silence from a hundredth of full scale; in the room's noise from a fiftieth, since a hundredth there rises three
    // times over the room, which is what a hiss does by chance (`no click in a hiss, however long`).
    @Test
    fun `a click in silence is found to the millisecond`() {
        for (background in listOf(FloatArray(rate), room)) {
            val faintest = if (background === room) 0.02f else 0.01f
            for (variant in ClickVariant.entries) for (into in listOf(5, 30)) for (peak in listOf(faintest, 0.1f, 0.9f)) {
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

    // A rise of two and a half times over two blocks is within what a steady hiss does by chance: ten minutes of it
    // gave 35 clicks (the review of 2026-12-02), and on the phone's own runs three finds in four rose under six times,
    // where the phone's tick rises a hundred times and more. White noise is the worst a room can do here: the finder
    // listens to the high band, where white noise has the most.
    @Test
    fun `no click in a hiss, however long`() {
        for (sigma in listOf(0.0003, 0.003, 0.03)) {
            val random = java.util.Random(7)
            val finder = ClickFinder(rate)
            val window = FloatArray(AudioRecordTunerEngine.WINDOW_SIZE)
            var finds = 0
            repeat(10 * 60 * rate / hop) { // ten minutes
                System.arraycopy(window, hop, window, 0, window.size - hop)
                for (i in window.size - hop until window.size) window[i] = (sigma * random.nextGaussian()).toFloat()
                if (finder.find(window, hop) != null) finds++
            }
            assertEquals("clicks found in ten minutes of hiss at $sigma", 0, finds)
        }
    }

    // A click's burst lasts some blocks, and each of them rises over the quiet before it. The first that rises gives
    // the click's first sample; one further on looks for it in later samples and gives a later one. A call that began
    // with a block further on, the first being the call before's, so found the click again a few samples late, inside
    // its own span (the review of 2026-12-02: a click beginning 1530 to 1535 samples into a hop, under a g²).
    @Test
    fun `a click is found once wherever in a hop it begins`() {
        val random = java.util.Random(1234)
        val note = FloatArray(12 * hop) { i ->
            val t = 2 * Math.PI * i / rate
            (0.05 * sin(784 * t) + 0.02 * sin(1568 * t) + 0.01 * sin(2352 * t) + 0.0003 * random.nextGaussian()).toFloat()
        }
        for (variant in ClickVariant.entries) for (into in 0 until hop) {
            val at = 5 * hop + into
            val finds = found(withClick(note, at, variant, 0.1f))
            val case = "$variant $into samples into a hop: $finds"
            assertEquals(case, 1, finds.size)
            assertTrue(case, abs(finds.single() - at) <= 3.0 * rate / 1000)
        }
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
