// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.flute

import hr.bertlab.fluteassistant.audio.tuner.YinPitchDetector
import hr.bertlab.fluteassistant.domain.tuner.NoteMath
import java.io.File

/** The app's own flute, read from `src/main/assets/flute` (Gradle runs a unit test in the module's folder); read once. */
val appFluteSamples: FluteSamples by lazy {
    FluteSamples { name -> File("src/main/assets/${FluteSamples.FOLDER}", name).inputStream() }
}

/** Renders [ms] of audio in 256-sample blocks, the way a player would: block boundaries are where bugs hide. */
fun SustainedToneSynth.renderMs(sampleRate: Int, ms: Int): FloatArray {
    val out = FloatArray(sampleRate * ms / 1000)
    var offset = 0
    while (offset < out.size) {
        val block = FloatArray(minOf(256, out.size - offset))
        render(block)
        block.copyInto(out, offset)
        offset += block.size
    }
    return out
}

/**
 * How far from [midi] the tuner hears [samples] from [fromMs] to [untilMs]: the cents of each of the tuner's own
 * windows (85 ms at 48 kHz), half a window apart.
 */
fun centsHeard(samples: FloatArray, sampleRate: Int, midi: Int, fromMs: Int, untilMs: Int): List<Double> {
    val detector = YinPitchDetector.forFlute(sampleRate)
    val size = YinPitchDetector.DEFAULT_BUFFER_SIZE
    val cents = mutableListOf<Double>()
    var start = sampleRate * fromMs / 1000
    while (start + size <= sampleRate * untilMs / 1000) {
        val estimate = detector.detect(samples.copyOfRange(start, start + size))
        cents += estimate?.let { NoteMath.centsBetween(it.frequency, midi) } ?: Double.NaN
        start += size / 2
    }
    return cents
}

/**
 * Every note of the flute, c1 to c4, as the tuner hears it ([cents], from [centsHeard]): on average within
 * [MEAN_CENTS] of its exact pitch, and no window further off than [windowCents] ([WINDOW_CENTS] for the flute's own
 * notes; a steady note, the tuner's, is held to less). The flute the child chose
 * (FluidSynth's playing of a soundfont's, since 2026-11-30) wavers as a flutist's held note does, by up to 16.5 cents
 * in one of the tuner's windows (measured; the limit here is 18, and Ixox Flute's moved by 7.8): the waver is the voice's own and is kept, and the mean is
 * what the tool tunes (`tools/FluteSamples.java` measures it with the tuner's own detector and takes the slow drift
 * out). Every note is measured before any failure is told, all of them.
 */
fun assertEveryNoteInTune(windowCents: Double = WINDOW_CENTS, cents: (midi: Int) -> List<Double>) {
    val wrong = mutableListOf<String>()
    var worstMean = 0.0
    var worstWindow = 0.0
    for (midi in FluteSamples.LOWEST..FluteSamples.HIGHEST) {
        val heard = cents(midi)
        val mean = heard.average()
        val furthest = heard.maxOf { kotlin.math.abs(it) }
        if (heard.any { it.isNaN() } || kotlin.math.abs(mean) > MEAN_CENTS || furthest > windowCents) {
            wrong += "$midi: mean %.2f, furthest %.2f".format(java.util.Locale.ROOT, mean, furthest)
        }
        worstMean = maxOf(worstMean, kotlin.math.abs(mean))
        worstWindow = maxOf(worstWindow, furthest)
    }
    println("worst mean %.2f c, worst window %.2f c".format(java.util.Locale.ROOT, worstMean, worstWindow))
    org.junit.Assert.assertTrue(wrong.joinToString("; "), wrong.isEmpty())
}

private const val MEAN_CENTS = 1.5
private const val WINDOW_CENTS = 18.0

/** How far the level moves from [fromMs] to [untilMs], in dB: the loudest 30 ms against the quietest, 15 ms apart. */
fun FloatArray.levelMovesDb(sampleRate: Int, fromMs: Int, untilMs: Int): Double {
    val window = sampleRate * 30 / 1000
    val levels = (sampleRate * fromMs / 1000..sampleRate * untilMs / 1000 - window step window / 2).map { rms(it, it + window) }
    return 20 * kotlin.math.log10(levels.max() / levels.min())
}

/** The largest step from one sample to the next in [from, until). */
fun FloatArray.largestStep(from: Int = 0, until: Int = size): Float {
    var largest = 0f
    for (i in maxOf(1, from) until until) largest = maxOf(largest, kotlin.math.abs(this[i] - this[i - 1]))
    return largest
}

/** The root mean square of [from, until). */
fun FloatArray.rms(from: Int = 0, until: Int = size): Double {
    var sum = 0.0
    for (i in from until until) sum += this[i].toDouble() * this[i]
    return kotlin.math.sqrt(sum / (until - from))
}

/** The app's own piano, read from `src/main/assets/piano`; read once. */
val appPianoSamples: PianoSamples by lazy {
    PianoSamples { name -> File("src/main/assets/${PianoSamples.FOLDER}", name).inputStream() }.also { it.load() }
}

/** Renders [ms] of the piano in 256-sample blocks, each added to silence, the way the flute's stream adds it. */
fun PianoSynth.renderMs(sampleRate: Int, ms: Int): FloatArray {
    val out = FloatArray(sampleRate * ms / 1000)
    var offset = 0
    while (offset < out.size) {
        val block = FloatArray(minOf(256, out.size - offset))
        addTo(block)
        block.copyInto(out, offset)
        offset += block.size
    }
    return out
}
