// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.tuner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

class YinPitchDetectorTest {

    private val sampleRate = 48_000
    private val detector = YinPitchDetector(sampleRate = sampleRate, bufferSize = 4096)

    private fun sine(freq: Double, amplitude: Double = 0.5, harmonics: List<Double> = emptyList()): FloatArray =
        FloatArray(4096) { i ->
            val t = i.toDouble() / sampleRate
            var v = sin(2 * PI * freq * t)
            harmonics.forEachIndexed { index, h -> v += h * sin(2 * PI * freq * (index + 2) * t) }
            (amplitude * v).toFloat()
        }

    private fun assertPitch(expected: Double, buffer: FloatArray, toleranceCents: Double = 2.0) {
        val estimate = detector.detect(buffer)
        assertNotNull("no pitch detected for $expected Hz", estimate)
        val cents = 1200.0 * kotlin.math.log2(estimate!!.frequency / expected)
        assertTrue(
            "expected $expected Hz, got ${estimate.frequency} Hz (${"%.2f".format(cents)} cents)",
            kotlin.math.abs(cents) <= toleranceCents,
        )
        assertTrue("probability too low: ${estimate.probability}", estimate.probability > 0.8)
    }

    @Test
    fun `detects concert A`() = assertPitch(440.0, sine(440.0))

    @Test
    fun `detects low A2`() = assertPitch(110.0, sine(110.0))

    @Test
    fun `detects middle C`() = assertPitch(261.6256, sine(261.6256))

    @Test
    fun `detects high flute register`() {
        assertPitch(1760.0, sine(1760.0))
        assertPitch(2093.0, sine(2093.0), toleranceCents = 3.0)
    }

    @Test
    fun `detects a note rich in harmonics`() =
        assertPitch(523.25, sine(523.25, harmonics = listOf(0.6, 0.4, 0.25)))

    @Test
    fun `tolerates noise`() {
        val random = Random(42)
        val buffer = sine(392.0).also { b -> for (i in b.indices) b[i] += (random.nextFloat() - 0.5f) * 0.1f }
        assertPitch(392.0, buffer, toleranceCents = 3.0)
    }

    @Test
    fun `silence yields no pitch`() {
        assertNull(detector.detect(FloatArray(4096)))
    }

    @Test
    fun `white noise yields no pitch`() {
        val random = Random(7)
        val buffer = FloatArray(4096) { (random.nextFloat() - 0.5f) * 0.8f }
        assertNull(detector.detect(buffer))
    }

    @Test
    fun `buffer size must match`() {
        val result = runCatching { detector.detect(FloatArray(100)) }
        assertTrue(result.isFailure)
        assertEquals(IllegalArgumentException::class, result.exceptionOrNull()!!::class)
    }

    // The flute-tuned detector (what the engine uses): searches only the flute's range and
    // treats microphone hiss and a quiet room as silence.

    @Test
    fun `flute detector ignores voices and hum below the flute`() {
        val flute = YinPitchDetector.forFlute(sampleRate)
        assertNull("50 Hz mains hum", flute.detect(sine(50.0, harmonics = listOf(0.5, 0.3))))
        assertNull("an adult voice", flute.detect(sine(150.0, harmonics = listOf(0.6, 0.4))))
    }

    // A voice a little under the range is periodic enough to pass the threshold before the search
    // ends, on the way down to a period the search never reaches. The end of the search is not
    // that period: on the phone's sessions of 2026-11-14 it was reported as one (246.15 Hz at
    // 48 kHz, a low B) and "Your turn", which takes a note in any octave, took talk for the tune's B.
    @Test
    fun `flute detector gives no pitch for a voice just under its range`() {
        val flute = YinPitchDetector.forFlute(sampleRate)
        val heard = listOf(225.0, 230.0, 235.0, 240.0, 245.0).mapNotNull { voice ->
            flute.detect(sine(voice, harmonics = listOf(0.6, 0.4)))?.let { "$voice Hz read as ${it.frequency} Hz" }
        }
        assertEquals(emptyList<String>(), heard)
    }

    @Test
    fun `flute detector still hears the lowest flute note played flat`() {
        val flute = YinPitchDetector.forFlute(sampleRate)
        val c4HalfFlat = 254.18 // C4 fifty cents low
        val estimate = flute.detect(sine(c4HalfFlat))
        assertNotNull(estimate)
        assertEquals(c4HalfFlat, estimate!!.frequency, 1.0)
    }

    @Test
    fun `flute detector treats a very quiet signal as silence`() {
        val flute = YinPitchDetector.forFlute(sampleRate)
        assertNull(flute.detect(sine(440.0, amplitude = 0.0005))) // about -69 dBFS: hiss, a quiet room
        assertNotNull(flute.detect(sine(440.0, amplitude = 0.01))) // about -43 dBFS: a soft note
    }

    /**
     * A window of [freq] with the overtones [shares] give it (each the amplitude of one, the first first), a new phase
     * and new noise every time. [noise] is the noise's sigma: breath-like, heavier at the top (the first difference of
     * white noise), or [white], a room's hiss.
     */
    private fun noisy(
        freq: Double,
        noise: Double,
        random: java.util.Random,
        shares: DoubleArray = LOW_FLUTE,
        white: Boolean = false,
    ): FloatArray {
        val phase = random.nextDouble() * 2 * PI
        var before = random.nextGaussian()
        return FloatArray(4096) { i ->
            val angle = 2 * PI * freq * i / sampleRate + phase
            var v = 0.0
            for (k in 1..shares.size) v += shares[k - 1] * sin(k * angle + k)
            val now = random.nextGaussian()
            val heard = if (white) now else (now - before) * 0.7071
            before = now
            (v + noise * heard).toFloat()
        }
    }

    // On a low note the dip of the difference is some twenty lags wide, and breath puts small rises on its near side.
    // A walk that stops at the first rise stops short of the bottom: a period too short, the note read sharp, and the
    // probability read there, under the tuner's gate (the review of 2026-12-02: c1 exactly in tune read 8 to 18 cents
    // sharp through the tuner's rules, all of it on the sharp side). The whole dip's lowest point is the period.
    @Test
    fun `a breathy low note is not read sharp`() {
        val flute = YinPitchDetector.forFlute(sampleRate)
        for (midi in listOf(60, 62, 64)) {
            val note = 440.0 * 2.0.pow((midi - 69) / 12.0)
            val random = java.util.Random(midi * 7L)
            val cents = (1..400).mapNotNull { flute.detect(noisy(note, noise = 0.06, random)) }
                .filter { it.probability >= 0.85 } // the tuner's gate
                .map { 1200.0 * kotlin.math.log2(it.frequency / note) }
            assertTrue("midi $midi: only ${cents.size} of 400 frames over the gate", cents.size >= 100)
            assertEquals("midi $midi: the mean of ${cents.size} frames, in cents", 0.0, cents.average(), 2.0)
        }
    }

    // The low end's guard of 2026-11-14 looked one lag past the search and only at the lag the walk stopped on, so in
    // noise, where the walk stops short, a voice a little under the range was the range's lowest note again (the review
    // of 2026-12-02: 244 Hz in a room's hiss, a low B on one frame in nine). The dip is followed to its end now, past
    // the search, and its lowest point there is no pitch. What is left is the hiss itself at the very edge: 244 Hz is
    // 15 cents under the search's end, and a frame in fifty reads that far off; the tuner wants three in a row.
    @Test
    fun `flute detector gives no pitch for a voice just under its range in a noisy room`() {
        val flute = YinPitchDetector.forFlute(sampleRate)
        for ((voice, most) in listOf(236.0 to 0, 240.0 to 0, 243.0 to 0, 244.0 to 10)) {
            val random = java.util.Random((voice * 10).toLong())
            val heard = (1..400).mapNotNull { flute.detect(noisy(voice, noise = 0.04, random, shares = VOICE, white = true)) }
                .count { it.probability >= 0.85 }
            assertTrue("$voice Hz: $heard of 400 frames read as a note, $most at the most", heard <= most)
        }
    }

    // A period shorter than the range was never looked at: the search began at the range's shortest lag, found the
    // second multiple of the period there and gave it as the pitch, an octave low and sure of it (the review of
    // 2026-12-02: every tone from 2510 to 4780 Hz at 48 kHz, a whistle or an alarm, shown as a flute note).
    @Test
    fun `flute detector gives no pitch for a sound above its range`() {
        for (rate in listOf(48_000, 44_100)) {
            val flute = YinPitchDetector.forFlute(rate)
            val heard = listOf(2400.0, 2600.0, 3000.0, 3520.0, 4000.0, 4500.0, 5000.0, 6000.0, 7000.0).mapNotNull { tone ->
                val buffer = FloatArray(4096) { i -> (0.5 * sin(2 * PI * tone * i / rate)).toFloat() }
                flute.detect(buffer)?.let { "$tone Hz at $rate read as ${it.frequency} Hz" }
            }
            assertEquals(emptyList<String>(), heard)
        }
    }

    @Test
    fun `flute detector still hears the highest flute note played sharp`() {
        for (rate in listOf(48_000, 44_100)) {
            val flute = YinPitchDetector.forFlute(rate)
            val c7HalfSharp = 2154.3 // C7 fifty cents high
            val estimate = flute.detect(FloatArray(4096) { i -> (0.5 * sin(2 * PI * c7HalfSharp * i / rate)).toFloat() })
            assertNotNull("at $rate", estimate)
            assertEquals(c7HalfSharp, estimate!!.frequency, 3.0)
        }
    }

    // The engine appends every hop at the end of the window, so the newest sound has the highest
    // indices. The detector follows that end: the listening rules count frames, and a pitch read
    // from the oldest samples shows every note one frame (43 ms) late.

    /** A 440 Hz tone in [from, to) of the window and silence around it; index 0 is the oldest sample. */
    private fun toneIn(from: Int, to: Int): FloatArray =
        FloatArray(4096) { i -> if (i in from until to) (0.5 * sin(2 * PI * 440.0 * i / sampleRate)).toFloat() else 0f }

    @Test
    fun `hears a note that began inside the newest hop`() {
        val flute = YinPitchDetector.forFlute(sampleRate)
        val estimate = flute.detect(toneIn(from = 2300, to = 4096)) // began 37 ms ago
        assertNotNull("no pitch for a note 37 ms old", estimate)
        val cents = 1200.0 * kotlin.math.log2(estimate!!.frequency / 440.0)
        // Ten cents, the tuner's in-tune band, not two: the silence before the note is in what is read.
        assertTrue("got ${estimate.frequency} Hz", kotlin.math.abs(cents) <= 10.0)
    }

    @Test
    fun `a frame whose newest hop is silent has no pitch`() {
        val flute = YinPitchDetector.forFlute(sampleRate)
        assertNull(flute.detect(toneIn(from = 0, to = 2000))) // stopped 44 ms ago
    }

    private companion object {
        /** A low flute note: the amplitude of its first three overtones. */
        val LOW_FLUTE = doubleArrayOf(0.2, 0.1, 0.04)

        /** A held vowel: eight overtones, each the first's amplitude over its number. */
        val VOICE = DoubleArray(8) { 0.12 / (it + 1) }
    }
}
