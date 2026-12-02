// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.flute

import hr.bertlab.fluteassistant.domain.tuner.NoteMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * The app's flute against FluidSynth's own playing, which is what the child chose by ear (2026-11-30): the app has no
 * FluidSynth, so `tools/FluteSamples.java` wrote down what FluidSynth played for each of the flute's 37 notes, held a
 * second and let go, and for three notes in a row, as figures (`src/test/resources/flute-golden`), and the app's own
 * player ([SustainedToneSynth] over the app's files) is held to them here: a note's colour, how its level moves, how
 * it starts, how it ends and the room after it. The figures are computed here exactly as the tool computes them.
 *
 * This measures sameness to what was picked, not whether a measure likes the sound. The limits are the worst
 * difference found when the voice was built, and a margin: what differs is what a file made of a start, a loop and a
 * room's tail must differ by (the note a semitone from its file, the loop in place of the note going on, the room
 * scaled to the note). A voice changed by more than that is no longer the one that was picked: listen before moving
 * a limit.
 */
class FluidSynthGoldenTest {

    private val rate = 48_000
    private fun ms(ms: Int) = rate / 1000 * ms

    /** What one note sounds like, as figures: the tool's `goldenLine`, for FluidSynth's playing and for the app's. */
    private class Figures(val riseMs: Double, val swingDb: Double, val partials: List<Double>, val ends: List<Double>, val quarterEnds: List<Double>)

    private val fluidSynth: Map<Int, Figures> by lazy {
        lines("notes.txt").associate { line ->
            val f = line.split(' ').map { it.toDouble() }
            assertEquals(line, 15, f.size)
            f[0].toInt() to Figures(f[1], f[2], f.subList(3, 8), f.subList(8, 12), f.subList(12, 15))
        }
    }

    private fun lines(name: String): List<String> =
        checkNotNull(javaClass.getResource("/flute-golden/$name")) { "no flute-golden/$name: run tools/FluteSamples.java" }
            .readText().lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }

    private val app: Map<Int, Figures> by lazy { (FluteSamples.LOWEST..FluteSamples.HIGHEST).associateWith(::play) }

    /** The app's playing of [midi], held a second and let go, as the tool's figures. */
    private fun play(midi: Int): Figures {
        val synth = SustainedToneSynth(rate, appFluteSamples)
        val hz = NoteMath.midiToFrequency(midi)
        synth.noteOn(hz, AMPLITUDE)
        val held = synth.renderMs(rate, 1000)
        synth.noteOff()
        val after = synth.renderMs(rate, 1000)
        val level = held.rms(ms(500), ms(1000))
        var begins = 0
        while (held.rms(ms(begins), ms(begins + 1)) < level * 10.0.pow(-12.0 / 20)) begins++
        var speaks = 0
        while (held.rms(ms(speaks), ms(speaks + 10)) < level * sqrt(0.5)) speaks++
        val window = rate * 30 / 1000
        var loud = 0.0
        var quiet = Double.MAX_VALUE
        var start = ms(400)
        while (start + window <= ms(1000)) {
            val v = held.rms(start, start + window)
            loud = maxOf(loud, v)
            quiet = minOf(quiet, v)
            start += window / 2
        }
        val partial = partials(held, ms(500), ms(500), hz, 6)
        val quarter = SustainedToneSynth(rate, appFluteSamples)
        quarter.noteOn(hz, AMPLITUDE)
        quarter.renderMs(rate, 420)
        quarter.noteOff()
        val afterQuarter = quarter.renderMs(rate, 1000)
        return Figures(
            riseMs = (speaks + 10 - begins).toDouble(),
            swingDb = 20 * log10(loud / quiet),
            partials = (2..6).map { maxOf(-99.0, 10 * log10(partial[it - 1] / partial[0])) },
            ends = ENDS.map { (from, to) -> maxOf(-99.0, 20 * log10(after.rms(ms(from), ms(to)) / level)) },
            quarterEnds = ENDS.drop(1).map { (from, to) -> maxOf(-99.0, 20 * log10(afterQuarter.rms(ms(from), ms(to)) / level)) },
        )
    }

    /** The power of the first [count] partials of [hz] over [n] samples from [from]: the tool's `partials`. */
    private fun partials(x: FloatArray, from: Int, n: Int, hz: Double, count: Int): DoubleArray {
        val w = DoubleArray(n) { x[from + it] * (0.5 - 0.5 * cos(2 * PI * it / (n - 1))) }
        val step = rate / (4.0 * n)
        return DoubleArray(count) { index ->
            val k = index + 1
            var most = 0.0
            var f = k * hz * 0.985
            while (f <= k * hz * 1.015) {
                most = maxOf(most, power(w, 2 * PI * f / rate))
                f += step
            }
            most
        }
    }

    /** The power of [w] at [omega] radians a sample (Goertzel). */
    private fun power(w: DoubleArray, omega: Double): Double {
        val c = 2 * cos(omega)
        var s1 = 0.0
        var s2 = 0.0
        for (v in w) {
            val s = v + c * s1 - s2
            s2 = s1
            s1 = s
        }
        return s1 * s1 + s2 * s2 - c * s1 * s2
    }

    /** Every note is measured before any failure is told; [off] is how far the app is from FluidSynth, null where it is not compared. */
    private fun hold(what: String, limit: Double, off: (midi: Int, app: Figures, fluidSynth: Figures) -> Double?) {
        val wrong = mutableListOf<String>()
        var worst = 0.0
        var worstMidi = 0
        for (midi in FluteSamples.LOWEST..FluteSamples.HIGHEST) {
            val by = off(midi, app.getValue(midi), fluidSynth.getValue(midi)) ?: continue
            if (by > worst) {
                worst = by
                worstMidi = midi
            }
            if (by > limit) wrong += "$midi: %.1f".format(Locale.ROOT, by)
        }
        println("golden worst $what: %.1f (note $worstMidi), limit $limit".format(Locale.ROOT, worst))
        assertTrue("$what, over $limit: ${wrong.joinToString()}", wrong.isEmpty())
    }

    /**
     * One note's room against FluidSynth's is a coin's toss by several dB (a room flickers, and which moment of a
     * wavering note it was let go at shows in it): over the flute's 37 notes the app's are as loud as FluidSynth's,
     * each stretch after the note within [MEAN_ROOM_DB]. A room cut short, scaled wrong or not following its note
     * shows here.
     */
    private fun holdOnAverage(what: String, ends: (Figures) -> List<Double>) {
        val means = ends(fluidSynth.getValue(60)).indices.map { i ->
            (FluteSamples.LOWEST..FluteSamples.HIGHEST).map { ends(app.getValue(it))[i] - ends(fluidSynth.getValue(it))[i] }.average()
        }
        println("golden worst $what on average, dB: ${means.map { "%.1f".format(Locale.ROOT, it) }}, limit $MEAN_ROOM_DB")
        assertTrue("$what, the app's less FluidSynth's on average: $means", means.all { abs(it) <= MEAN_ROOM_DB })
    }

    @Test
    fun `every note's colour is FluidSynth's`() {
        hold("partial, dB", PARTIAL_DB) { _, app, fluid ->
            fluid.partials.indices.filter { fluid.partials[it] > COMPARED_OVER_DB }.maxOfOrNull { abs(app.partials[it] - fluid.partials[it]) }
        }
    }

    /** The soundfont's own movement is kept, not smoothed: its E4 recording (e flat1 to f1) pulses by 11 to 13 dB four times a second. */
    @Test
    fun `every note's level moves as FluidSynth's`() {
        hold("swing, dB", SWING_DB) { _, app, fluid -> abs(app.swingDb - fluid.swingDb) }
        for (midi in 63..65) assertTrue("$midi swings ${app.getValue(midi).swingDb} dB", app.getValue(midi).swingDb > 8.0)
    }

    /** The note down the soundfont's release, then the room alone, some 20 dB under the note and dying over a second. */
    @Test
    fun `every note ends as FluidSynth's`() {
        hold("end, dB", END_DB) { _, app, fluid ->
            fluid.ends.indices.filter { fluid.ends[it] > COMPARED_OVER_DB }.maxOfOrNull { abs(app.ends[it] - fluid.ends[it]) }
        }
        holdOnAverage("end") { it.ends }
    }

    /** A quarter note as Play plays it (420 ms): a room holds what its note gave it, and a flute's first half second is its loudest. */
    @Test
    fun `a quarter note's room is FluidSynth's`() {
        hold("quarter's room, dB", QUARTER_ROOM_DB) { _, app, fluid ->
            fluid.quarterEnds.indices.filter { fluid.quarterEnds[it] > COMPARED_OVER_DB }.maxOfOrNull { abs(app.quarterEnds[it] - fluid.quarterEnds[it]) }
        }
        holdOnAverage("quarter's room") { it.quarterEnds }
    }

    /**
     * A note comes up as FluidSynth's does, from 12 dB under its level to within 3 dB of it; but c1 to f1, whose two
     * recordings swell for 80 to 170 ms: their files start later in the swell, so a quick tap sounds
     * (`tools/FluteSamples.java`, `SPEAKS_MS`).
     */
    @Test
    fun `a note whose start is not cut comes up as FluidSynth's`() {
        hold("rise, ms", RISE_MS) { midi, app, fluid -> if (midi in STARTS_IN_ITS_SWELL) null else abs(app.riseMs - fluid.riseMs) }
        for (midi in STARTS_IN_ITS_SWELL) {
            val rise = app.getValue(midi).riseMs
            assertTrue("$midi comes up in $rise ms, FluidSynth's in ${fluidSynth.getValue(midi).riseMs}", rise < fluidSynth.getValue(midi).riseMs && rise <= 80)
        }
    }

    /** Three notes in a row, as Play plays them (a note every 500 ms, each let go after 420): a note over the room of the one before. */
    @Test
    fun `a phrase sounds as FluidSynth's`() {
        val fluid = lines("phrase.txt").single().split(' ').map { it.toDouble() }
        assertEquals(25, fluid.size)
        val synth = SustainedToneSynth(rate, appFluteSamples)
        var played = FloatArray(0)
        for (midi in listOf(67, 72, 74)) {
            synth.noteOn(NoteMath.midiToFrequency(midi), AMPLITUDE)
            played += synth.renderMs(rate, 420)
            synth.noteOff()
            played += synth.renderMs(rate, 80)
        }
        played += synth.renderMs(rate, 1000)
        val level = DoubleArray(25) { played.rms(ms(100 * it), ms(100 * it + 100)) }
        val loudest = level.max()
        var worst = 0.0
        var worstAt = 0
        val wrong = mutableListOf<String>()
        for (i in level.indices) {
            // A file starts 15 ms before its tone, where FluidSynth plays the recording's quiet lead too: the app's note
            // is up to 40 ms ahead while it comes up, so a note's first 100 ms are not compared.
            if (i % 5 == 0 && i < 15 || fluid[i] <= PHRASE_OVER_DB) continue
            val by = abs(maxOf(-99.0, 20 * log10(level[i] / loudest)) - fluid[i])
            if (by > worst) {
                worst = by
                worstAt = i
            }
            if (by > PHRASE_DB) wrong += "${100 * i} ms: %.1f".format(Locale.ROOT, by)
        }
        println("golden worst phrase, dB: %.1f (at ${100 * worstAt} ms), limit $PHRASE_DB".format(Locale.ROOT, worst))
        assertTrue("over $PHRASE_DB: ${wrong.joinToString()}", wrong.isEmpty())
    }

    private companion object {
        /** Under the limiter's knee, so a note is as its file has it. */
        const val AMPLITUDE = 0.25f

        /** A partial or an end quieter than this in FluidSynth's playing is not compared: it is noise and the room's last. */
        const val COMPARED_OVER_DB = -45.0
        const val PHRASE_OVER_DB = -35.0

        /** The stretches after a note is let go whose levels are compared, in ms (the tool's `GOLDEN_ENDS`). */
        val ENDS = listOf(0 to 100, 100 to 300, 300 to 600, 600 to 1000)

        /** c1 to f1: the files of the soundfont's two lowest recordings start in their swell. */
        val STARTS_IN_ITS_SWELL = 60..65

        // The limits: the worst found when the voice was built (2026-11-30), and a quarter more. Each test prints its worst.

        /** A partial against the first: 3.1 dB at the worst (g3, a semitone over its file). */
        const val PARTIAL_DB = 4.0

        /** How far a held note's level moves: 2.3 dB at the worst (c4). */
        const val SWING_DB = 3.0

        /** A stretch after one note: 8.4 dB at the worst (g3, 100 to 300 ms); the e1 recording's pulse makes 7 in the first 100 ms. */
        const val END_DB = 10.5

        /** The same after a quarter note: 8.9 dB at the worst (e3, 300 to 600 ms). */
        const val QUARTER_ROOM_DB = 11.0

        /** A stretch after a note, over all 37 notes: 0.7 dB at the worst. */
        const val MEAN_ROOM_DB = 1.5

        /** The rise: 6 ms at the worst (g sharp1, a semitone over its file). */
        const val RISE_MS = 8.0

        /** A tenth of a second of the phrase: 4.5 dB at the worst, in the room after its last note. */
        const val PHRASE_DB = 6.0
    }
}
