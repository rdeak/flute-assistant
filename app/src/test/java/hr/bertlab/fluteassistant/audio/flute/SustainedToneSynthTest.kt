// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.flute

import hr.bertlab.fluteassistant.audio.SoftLimiter
import hr.bertlab.fluteassistant.audio.TONE_VOLUME
import hr.bertlab.fluteassistant.audio.toneAmplitude
import hr.bertlab.fluteassistant.domain.tuner.NoteMath
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The flute's voice ([appFluteSamples]: FluidSynth's playing of a soundfont's flute, since 2026-11-30), held, joined,
 * taken over, let go and hushed. What it is held to FluidSynth's own playing by is in [FluidSynthGoldenTest].
 */
class SustainedToneSynthTest {

    private val sampleRate = 48_000
    private val c2 = NoteMath.midiToFrequency(72)
    private val g2 = NoteMath.midiToFrequency(79)
    private val h1 = NoteMath.midiToFrequency(71)

    private fun synth() = SustainedToneSynth(sampleRate, appFluteSamples)

    private fun SustainedToneSynth.render(ms: Int) = renderMs(sampleRate, ms)

    private fun samplesOf(ms: Int) = sampleRate * ms / 1000

    @Test
    fun `silent until a note starts`() {
        val synth = synth()
        assertTrue(synth.isSilent)
        assertTrue(synth.render(100).all { it == 0f })
    }

    @Test
    fun `a note speaks from silence and is as loud as a sine of its amplitude`() {
        val synth = synth()
        synth.noteOn(c2, 0.5f)
        val s = synth.render(2000)
        assertTrue(abs(s[0]) < 1e-3f)
        assertTrue("speaks within 150 ms", s.rms(samplesOf(100), samplesOf(150)) > 0.5 / sqrt(2.0) / 2)
        val held = s.rms(samplesOf(500), s.size)
        assertEquals(0.5 / sqrt(2.0), held, 0.5 / sqrt(2.0) * 0.15)
        assertFalse(synth.isSilent)
    }

    /**
     * A key must sound when it is pressed, and a quick tap is a sixteenth (125 ms at 120 a minute): every note is
     * within 3 dB of its held level in [SPEAKS_MS]. The notes start as FluidSynth starts them, in 30 to 50 ms, but for
     * c1 to f1: the soundfont's two lowest recordings swell for 120 to 190 ms, and their files start later in the
     * swell (`tools/FluteSamples.java`). The Iowa flute's own starts, 100 ms and more, were "not crisp".
     */
    @Test
    fun `every note speaks at once`() {
        val slow = mutableListOf<String>()
        for (midi in FluteSamples.LOWEST..FluteSamples.HIGHEST) {
            val synth = synth()
            synth.noteOn(NoteMath.midiToFrequency(midi), 0.5f)
            val s = synth.render(1800)
            val held = s.rms(samplesOf(1000), s.size)
            val window = samplesOf(10)
            val speaks = (0 until s.size - window step samplesOf(1)).first { s.rms(it, it + window) >= held / sqrt(2.0) } + window
            if (speaks > samplesOf(SPEAKS_MS)) slow += "$midi: ${speaks * 1000 / sampleRate} ms"
        }
        assertTrue(slow.joinToString(), slow.isEmpty())
    }

    /**
     * But not all at once: a note at its level in 20 ms with nothing under it is a struck note, and the user heard
     * quick taps of such a cut (the Iowa flute's, 2026-11-28) as a piano. A tongued note comes over some tens of ms:
     * over its first 15 ms every note is more than [SOFT_DB] under its held level.
     */
    @Test
    fun `no note starts like a struck one`() {
        val struck = mutableListOf<String>()
        for (midi in FluteSamples.LOWEST..FluteSamples.HIGHEST) {
            val synth = synth()
            synth.noteOn(NoteMath.midiToFrequency(midi), 0.5f)
            val s = synth.render(1800)
            val under = 20 * log10(s.rms(samplesOf(1000), s.size) / s.rms(0, samplesOf(15)))
            if (under < SOFT_DB) struck += "$midi: %.1f dB under".format(Locale.ROOT, under)
        }
        assertTrue(struck.joinToString("; "), struck.isEmpty())
    }

    /**
     * A tongued note begins on a burst of breath: in a flutist's short note the noise between the partials stands 21
     * to 23 dB under the tone for its first 30 ms and some 30 dB under after, and a note with none is a key's. The
     * recordings keep the flutist's own: over the first 30 ms the noise stands nearer the tone than in the held
     * note, by [BREATH_DB] or more for the middle one of the 37 notes. Not every note by itself: how breathy a held
     * note is moves one note's figure by 10 dB.
     */
    @Test
    fun `the notes start on a breath`() {
        val nearer = (FluteSamples.LOWEST..FluteSamples.HIGHEST).map { midi ->
            val frequency = NoteMath.midiToFrequency(midi)
            val synth = synth()
            synth.noteOn(frequency, 0.5f)
            val s = synth.render(1800)
            s.noiseUnderToneDb(listOf(0), frequency) - s.noiseUnderToneDb((1000..1600 step 200).map(::samplesOf), frequency)
        }
        val middle = nearer.sorted()[nearer.size / 2]
        assertTrue(
            "the middle note's breath: %.1f dB; each note's: %s".format(Locale.ROOT, middle, nearer.joinToString { "%.1f".format(Locale.ROOT, it) }),
            middle >= BREATH_DB,
        )
    }

    /**
     * The noise against the tone, in dB, over the 30 ms windows that start at [starts]: the Hann-windowed stretch's
     * power from 150 Hz to 8 kHz, read every half bin, between the partials of [frequencyHz] (further than 2.5 bins
     * from each) against that within them, the noise counted as if it filled the partials' room too.
     */
    private fun FloatArray.noiseUnderToneDb(starts: List<Int>, frequencyHz: Double): Double {
        val n = samplesOf(30)
        val binHz = sampleRate.toDouble() / n
        val windowed = DoubleArray(n)
        var tone = 0.0
        var noise = 0.0
        var between = 0
        var all = 0
        for (start in starts) {
            for (i in 0 until n) windowed[i] = this[start + i] * (0.5 - 0.5 * cos(2 * PI * i / (n - 1)))
            var hz = 150.0
            while (hz < 8000.0) {
                val power = windowed.powerAt(2 * PI * hz / sampleRate)
                val partial = (hz / frequencyHz).roundToInt().coerceAtLeast(1) * frequencyHz
                all++
                if (abs(hz - partial) <= 2.5 * binHz) {
                    tone += power
                } else {
                    noise += power
                    between++
                }
                hz += binHz / 2
            }
        }
        return 10 * log10(noise * all / between / tone)
    }

    /** The power of a stretch at [omega] radians a sample: the stretch against a turning pointer, turned a step a sample. */
    private fun DoubleArray.powerAt(omega: Double): Double {
        val stepRe = cos(omega)
        val stepIm = sin(omega)
        var pointerRe = 1.0
        var pointerIm = 0.0
        var re = 0.0
        var im = 0.0
        for (x in this) {
            re += x * pointerRe
            im += x * pointerIm
            val turned = pointerRe * stepRe - pointerIm * stepIm
            pointerIm = pointerRe * stepIm + pointerIm * stepRe
            pointerRe = turned
        }
        return re * re + im * im
    }

    /** The recordings last about a second; a key is held for as long as the child likes, round the note's loop. */
    @Test
    fun `a held note sounds on at its level for as long as it is held`() {
        for (midi in listOf(60, 66, 71, 77, 84, 91, 96)) {
            val synth = synth()
            synth.noteOn(NoteMath.midiToFrequency(midi), 0.5f)
            val s = synth.render(6000)
            val mean = s.rms(samplesOf(500), s.size)
            for (start in samplesOf(500) until s.size - samplesOf(50) step samplesOf(50)) {
                val window = s.rms(start, start + samplesOf(50))
                assertTrue("$midi at ${start * 1000 / sampleRate} ms: $window against $mean", window > mean / 2 && window < mean * 2)
            }
        }
    }

    /** What a child hears and what the tuner shows must agree: every note at its exact pitch, the flutist's put right. */
    @Test
    fun `every note sounds at its exact pitch, as the tuner hears it`() {
        assertEveryNoteInTune { midi ->
            val synth = synth()
            synth.noteOn(NoteMath.midiToFrequency(midi), 0.5f)
            centsHeard(synth.render(3000), sampleRate, midi, fromMs = 600, untilMs = 3000)
        }
    }

    /** The loop's jump back is crossfaded in the recording: it is never a step the note does not make by itself. */
    @Test
    fun `no click where a note goes round its loop`() {
        for (midi in FluteSamples.LOWEST..FluteSamples.HIGHEST) {
            val note = appFluteSamples.note(midi)
            val voice = SampleVoice()
            voice.start(note, NoteMath.midiToFrequency(midi), sampleRate, atLoop = false)
            val step = NoteMath.midiToFrequency(midi) / note.pitchHz * note.sampleRate / sampleRate
            val out = FloatArray(((note.loopEnd + 3 * note.loopLength) / step).toInt()) { voice.next() }
            val jumps = (0..3).map { ((note.loopEnd + it * note.loopLength) / step).toInt() }.filter { it + 3 < out.size }
            val atJumps = jumps.maxOf { out.largestStep(it - 3, it + 3) }
            val inside = out.largestStep((note.loopStart / step).toInt(), jumps.first() - 3)
            assertTrue("$midi: $atJumps at the loop, $inside inside it", atJumps <= inside)
        }
    }

    /**
     * Let go, a note goes down the soundfont's own release (20 dB in a tenth of a second) and the room it was played
     * in rings on, some 20 dB under it, for a second and more: FluidSynth's ending, not a fade to silence.
     */
    @Test
    fun `a note let go goes down its release and leaves its room`() {
        val synth = synth()
        synth.noteOn(c2, 0.5f)
        val held = synth.render(1000)
        val level = held.rms(samplesOf(500), held.size)
        synth.noteOff()
        val after = synth.render(500)
        fun under(ms: Int) = 20 * log10(level / after.rms(samplesOf(ms), samplesOf(ms + 30)))
        assertTrue("100 ms on: %.1f dB under".format(Locale.ROOT, under(100)), under(100) in 14.0..26.0)
        assertTrue("400 ms on: %.1f dB under".format(Locale.ROOT, under(400)), under(400) in 18.0..40.0)
        assertFalse(synth.isSilent)
        val rest = synth.render(2000)
        assertEquals(0f, rest.last(), 0f)
        assertTrue(synth.isSilent)
        assertTrue(synth.render(50).all { it == 0f })
    }

    /**
     * The tuner's note and the notes game's know their length: such a note lets itself go when its length is over, to
     * the sample as a key let go then would, so its room rings on; and a note asked for before its end takes it over
     * as a key over a held key does, the first note's own end forgotten.
     */
    @Test
    fun `a note of a given length lets itself go`() {
        val timed = synth().apply { noteOn(c2, 0.5f, lengthMs = 900) }
        val byHand = synth().apply { noteOn(c2, 0.5f) }
        assertArrayEquals(byHand.render(900), timed.render(900), 0f)
        byHand.noteOff()
        val after = timed.render(400)
        assertArrayEquals(byHand.render(400), after, 0f)
        assertTrue("its room rings", after.rms(samplesOf(300), after.size) > 1e-3)
        assertFalse(timed.isSilent)
        timed.render(2500)
        assertTrue(timed.isSilent)

        val two = synth().apply { noteOn(h1, QUIET, lengthMs = 900) }
        val twoByHand = synth().apply { noteOn(h1, QUIET) }
        assertArrayEquals(twoByHand.render(500), two.render(500), 0f)
        two.noteOn(g2, QUIET, lengthMs = 900)
        twoByHand.noteOn(g2, QUIET)
        assertArrayEquals(twoByHand.render(900), two.render(900), 0f) // through where the first note's end would have been
        twoByHand.noteOff()
        assertArrayEquals(twoByHand.render(600), two.render(600), 0f)
    }

    /**
     * The tuner's note is what a child tunes to, two seconds of it, steady: the tuner must read it at 0 cents, every
     * note of the flute, and in every one of its windows (the flute's own note wavers by up to 16.5 cents in one).
     */
    @Test
    fun `the tuner's note is at its exact pitch, as the tuner hears it`() {
        assertEveryNoteInTune(windowCents = STEADY_CENTS) { midi ->
            val synth = synth()
            synth.noteOn(NoteMath.midiToFrequency(midi), toneAmplitude(TONE_VOLUME), lengthMs = 2000, steady = true)
            centsHeard(synth.render(2000), sampleRate, midi, fromMs = 500, untilMs = 1800)
        }
    }

    /**
     * The flute's own held note wavers, as its flutist played it: its loudness by 3 to 11 dB and its pitch by some 20
     * cents, four times a second, and each overtone by more, in its own time (the user at the tuner, 2026-12-01: "it
     * does not produce steady c1"). A steady note, the tuner's and the notes game's, holds its pitch, every note of the
     * flute, in every window of the tuner. It is not frozen: with every overtone held at its average a low note was "a
     * boat siren" on the phone, so each overtone comes and goes as in the flute's own note, by as much as moves the
     * whole note by 1 dB (the user's pick by ear, on the phone's speaker).
     */
    @Test
    fun `a steady note holds its pitch and moves gently`() {
        val wrong = mutableListOf<String>()
        var leastLevel = Double.MAX_VALUE
        var mostLevel = 0.0
        var worstOvertone = 0.0
        var worstCents = 0.0
        for (midi in FluteSamples.LOWEST..FluteSamples.HIGHEST) {
            val hz = NoteMath.midiToFrequency(midi)
            val s = synth().apply { noteOn(hz, toneAmplitude(TONE_VOLUME), lengthMs = 2000, steady = true) }.render(2000)
            val level = s.levelMovesDb(STEADY_BY_MS, 1950)
            val overtone = s.overtonesMoveDb(hz, STEADY_BY_MS, 1950)
            val cents = centsHeard(s, sampleRate, midi, STEADY_BY_MS, 1950).maxOf { abs(it) }
            if (!(level in STEADY_MOVES_DB && overtone <= STEADY_OVERTONE_DB && cents <= STEADY_CENTS)) {
                wrong += "$midi: level %.2f dB, an overtone %.2f dB, pitch %.2f c".format(Locale.ROOT, level, overtone, cents)
            }
            leastLevel = minOf(leastLevel, level)
            mostLevel = maxOf(mostLevel, level)
            worstOvertone = maxOf(worstOvertone, overtone)
            worstCents = maxOf(worstCents, cents)
        }
        println("worst: level moves %.2f to %.2f dB, an overtone %.2f dB, pitch %.2f c".format(Locale.ROOT, leastLevel, mostLevel, worstOvertone, worstCents))
        assertTrue(wrong.joinToString("; "), wrong.isEmpty())
    }

    private fun FloatArray.levelMovesDb(fromMs: Int, untilMs: Int): Double = levelMovesDb(sampleRate, fromMs, untilMs)

    /**
     * How far the overtone that moves most does from [fromMs] to [untilMs], in dB, of those of the first eight within
     * 20 dB of the strongest: each one's power over 40 ms, a Hann's weights, 20 ms apart.
     */
    private fun FloatArray.overtonesMoveDb(frequencyHz: Double, fromMs: Int, untilMs: Int): Double {
        val window = samplesOf(40)
        val starts = samplesOf(fromMs)..samplesOf(untilMs) - window step window / 2
        val powers = (1..8).filter { it * frequencyHz < sampleRate * 0.45 }.map { k ->
            starts.map { start ->
                DoubleArray(window) { this[start + it] * (0.5 - 0.5 * cos(2 * PI * it / (window - 1))) }.powerAt(2 * PI * k * frequencyHz / sampleRate)
            }
        }
        val strongest = powers.maxOf { it.max() }
        return powers.filter { it.max() > strongest / 100 }.maxOf { 10 * log10(it.max() / it.min()) }
    }

    /**
     * A steady note is the same flute: it begins as the flute's note does, to the sample (its own start, with its
     * breath), is as loud, and when it ends the room of its file rings on as after any note.
     */
    @Test
    fun `a steady note begins as the flute's does, is as loud and rings its room`() {
        for (midi in listOf(60, 64, 67, 72, 79, 88, 96)) {
            val hz = NoteMath.midiToFrequency(midi)
            val steady = synth().apply { noteOn(hz, 0.5f, lengthMs = 1500, steady = true) }
            val flute = synth().apply { noteOn(hz, 0.5f, lengthMs = 1500) }
            val s = steady.render(1500)
            val f = flute.render(1500)
            assertArrayEquals("$midi: its first 60 ms", f.copyOf(samplesOf(60)), s.copyOf(samplesOf(60)), 0f)
            val louder = 20 * log10(s.rms(samplesOf(STEADY_BY_MS), s.size) / f.rms(samplesOf(STEADY_BY_MS), f.size))
            assertTrue("$midi: %.2f dB louder than the flute's".format(Locale.ROOT, louder), abs(louder) < 1.0)
            val after = steady.render(500)
            val under = 20 * log10(s.rms(samplesOf(STEADY_BY_MS), s.size) / after.rms(samplesOf(400), samplesOf(430)))
            assertTrue("$midi: its room 400 ms on is %.1f dB under it".format(Locale.ROOT, under), under in 12.0..40.0)
            steady.render(2500)
            assertTrue("$midi: the room ends", steady.isSilent)
        }
    }

    /**
     * A steady note's loop is a whole number of its periods, with the breath's end crossfaded into what stands before
     * its start: going round it is never a step the note does not make by itself (a seam there would tick three times
     * a second for as long as the tuner's note sounds).
     */
    @Test
    fun `no click where a steady note goes round its loop`() {
        for (midi in FluteSamples.LOWEST..FluteSamples.HIGHEST) {
            val note = appFluteSamples.steadyNote(midi)
            val voice = SampleVoice()
            voice.start(note, NoteMath.midiToFrequency(midi), sampleRate, atLoop = false)
            val step = NoteMath.midiToFrequency(midi) / note.pitchHz * note.sampleRate / sampleRate
            val out = FloatArray(((note.loopEnd + 3 * note.loopLength) / step).toInt()) { voice.next() }
            val jumps = (0..3).map { ((note.loopEnd + it * note.loopLength) / step).toInt() }.filter { it + 3 < out.size }
            val atJumps = jumps.maxOf { out.largestStep(it - 3, it + 3) }
            val inside = out.largestStep((note.loopStart / step).toInt(), jumps.first() - 3)
            assertTrue("$midi: $atJumps at the loop, $inside inside it", atJumps <= inside)
        }
    }

    /**
     * Between a sixth and a quarter of a second in, a steady note crosses from the file's start into its steady part,
     * each overtone from the phase it has there: no step the note does not make elsewhere, and no dip (two copies of
     * a note out of step would drop by up to 9 dB). Crossing in step, its level is never under both the start's own
     * (the flute's note at that moment) and the steady part's.
     */
    @Test
    fun `no click and no dip where a steady note crosses into its steady part`() {
        var worstStep = 0.0
        var worstDip = 0.0
        for (midi in FluteSamples.LOWEST..FluteSamples.HIGHEST) {
            val hz = NoteMath.midiToFrequency(midi)
            val s = synth().apply { noteOn(hz, 0.5f, steady = true) }.render(700)
            val flute = synth().apply { noteOn(hz, 0.5f) }.render(700)
            val elsewhere = maxOf(s.largestStep(0, samplesOf(CROSSING_FROM_MS)), s.largestStep(samplesOf(CROSSING_UNTIL_MS), s.size))
            val step = s.largestStep(samplesOf(CROSSING_FROM_MS), samplesOf(CROSSING_UNTIL_MS)) / elsewhere.toDouble()
            assertTrue("$midi: a step %.2f times any elsewhere".format(Locale.ROOT, step), step <= CROSSING_STEP)
            val held = s.rms(samplesOf(STEADY_BY_MS), s.size)
            val dip = (CROSSING_FROM_MS until CROSSING_UNTIL_MS - 20 step 10).maxOf {
                val from = samplesOf(it)
                val until = samplesOf(it + 20)
                20 * log10(minOf(flute.rms(from, until), held) / s.rms(from, until))
            }
            assertTrue("$midi: a dip of %.2f dB".format(Locale.ROOT, dip), dip <= CROSSING_DIP_DB)
            worstStep = maxOf(worstStep, step)
            worstDip = maxOf(worstDip, dip)
        }
        println("worst crossing: a step %.2f times any elsewhere, a dip of %.2f dB".format(Locale.ROOT, worstStep, worstDip))
    }

    /** At the app's own volume a steady note too is under the limiter's knee. */
    @Test
    fun `a steady note at the app's volume is not touched by the limiter`() {
        val amplitude = toneAmplitude(TONE_VOLUME)
        for (midi in FluteSamples.LOWEST..FluteSamples.HIGHEST) {
            val held = synth().apply { noteOn(NoteMath.midiToFrequency(midi), amplitude, steady = true) }.render(1000)
            assertTrue("$midi peaks at ${held.maxOf { abs(it) }}", held.maxOf { abs(it) } <= SoftLimiter.KNEE)
        }
    }

    /**
     * Nothing in the app joins a note to a steady one (the tuner's notes and the notes game's are single notes). If
     * something ever does, the joined note is steady too, come in as after any note of another file: no click, and it
     * holds as a steady note does.
     */
    @Test
    fun `a note joined to a steady one is steady too, with no click`() {
        val synth = synth().apply { noteOn(c2, QUIET, steady = true) }
        val before = synth.render(600)
        synth.glide(g2, QUIET)
        val across = synth.render(GLIDE_CHECK_MS)
        val joined = synth.render(900)
        val alone = synth().apply { noteOn(g2, QUIET, steady = true) }.render(1500)
        assertTrue("a step of ${across.largestStep()} across the join", across.largestStep() <= 1.5f * maxOf(before.largestStep(), alone.largestStep()))
        assertEquals("as loud as the steady note alone", alone.rms(samplesOf(600), alone.size), joined.rms(), alone.rms(samplesOf(600), alone.size) * 0.1)
        // The room of the note left rings under it, 20 dB down and at another pitch: half a dB more movement in 30 ms
        // windows. The flute's own g2 moves by 5.8 dB.
        assertTrue("it moves ${joined.levelMovesDb(100, 900)} dB", joined.levelMovesDb(100, 900) <= STEADY_MOVES_DB.endInclusive + 0.5)
        // And a tie to the same note changes nothing: the same steady note plays on.
        synth.glide(g2, QUIET)
        val tied = synth.render(600)
        assertTrue("a step of ${tied.largestStep()} at the tie", tied.largestStep() <= 1.05f * joined.largestStep())
        assertTrue("it moves ${tied.levelMovesDb(0, 600)} dB after the tie", tied.levelMovesDb(0, 600) <= STEADY_MOVES_DB.endInclusive)
    }

    /**
     * A key pressed over a held key is not a joined note, and must not sound like one: the held note's first 12 dB
     * go in 15 ms, where a note that is only let go is 4 dB down by then (the soundfont's release) and a joined one
     * holds its level.
     */
    @Test
    fun `a key over a held key dips`() {
        // What the held note alone does after the takeover: the two together less the new note by itself (at a
        // level the limiter leaves alone, so the two add).
        fun downAfter(end: SustainedToneSynth.() -> Unit, alone: FloatArray): Double {
            val synth = synth().apply { noteOn(h1, QUIET) }
            val before = synth.render(500)
            synth.end()
            val together = synth.render(100)
            val old = FloatArray(together.size) { together[it] - alone[it] }
            return 20 * log10(before.rms(samplesOf(300), before.size) / old.rms(samplesOf(20), samplesOf(30)))
        }
        val takenOver = downAfter({ noteOn(g2, QUIET) }, synth().apply { noteOn(g2, QUIET) }.render(100))
        val letGo = downAfter({ noteOff() }, FloatArray(samplesOf(100)))
        assertTrue("taken over: %.1f dB down 20 ms on".format(Locale.ROOT, takenOver), takenOver >= 10.0)
        assertTrue("let go: %.1f dB down 20 ms on".format(Locale.ROOT, letGo), letGo < 8.0)
    }

    /** FluidSynth starts a note at once over the room of the one before, and so does a key: nothing waits, nothing is cut. */
    @Test
    fun `a new note starts at once over a room`() {
        fun ringing() = synth().apply {
            noteOn(c2, QUIET)
            render(300)
            noteOff()
            render(80)
        }
        val withNote = ringing().apply { noteOn(g2, QUIET) }.render(100)
        val roomAlone = ringing().render(100)
        val fresh = synth().apply { noteOn(g2, QUIET) }.render(100)
        for (i in withNote.indices) assertEquals("sample $i", fresh[i] + roomAlone[i], withNote[i], 1e-4f)
    }

    /** A tap let go while the note is still coming up leaves a room as quiet as the note was, never a full one. */
    @Test
    fun `a quick tap leaves a quiet room`() {
        fun roomAfter(heldMs: Int): Double {
            val synth = synth().apply { noteOn(c2, 0.5f) }
            synth.render(heldMs)
            synth.noteOff()
            val after = synth.render(600)
            return after.rms(samplesOf(300), samplesOf(500))
        }
        val tapped = roomAfter(10)
        val held = roomAfter(1000)
        assertTrue("a tap's room %.5f against a held note's %.5f".format(Locale.ROOT, tapped, held), 20 * log10(held / tapped) >= 12.0)
    }

    /** Where the app must be quiet at once (the microphone is about to listen, the tab is left): the note and every room, in 120 ms. */
    @Test
    fun `a hush silences the note and its rooms in 120 ms`() {
        val synth = synth()
        var own = 0f
        for (frequency in listOf(c2, g2, h1)) {
            synth.noteOn(frequency, 0.5f)
            own = maxOf(own, synth.render(200).largestStep(samplesOf(100)))
            synth.noteOff()
            synth.render(60)
        }
        synth.noteOn(c2, 0.5f)
        val sounding = synth.render(100)
        synth.hush()
        val fade = synth.render(SustainedToneSynth.HUSH_MS + 10)
        assertTrue("at the hush ${(sounding + fade).largestStep(sounding.size - 10)} over $own", (sounding + fade).largestStep(sounding.size - 10) <= own * 2)
        assertEquals(0f, fade.last(), 0f)
        assertTrue(synth.isSilent)
    }

    /** A hush is for what sounds now: a key pressed in the same moment (a tapped note hushed, then a key) plays whole. */
    @Test
    fun `a note after a hush sounds whole`() {
        fun sounding() = synth().apply {
            noteOn(c2, QUIET)
            render(300)
        }
        val hushed = sounding().apply { hush() }.render(150)
        val withNote = sounding().apply {
            hush()
            noteOn(g2, QUIET)
        }.render(150)
        val fresh = synth().apply { noteOn(g2, QUIET) }.render(150)
        for (i in withNote.indices) assertEquals("sample $i", fresh[i] + hushed[i], withNote[i], 1e-4f)
        // And a hush with nothing sounding does nothing.
        assertTrue(synth().apply { hush() }.isSilent)
    }

    /**
     * Twenty notes in a second, each let go after 30 ms: the rooms pile up under the keys, and no more than
     * [SustainedToneSynth.MAX_ROOMS] ring. Nothing clicks, nothing grows, and it all ends.
     */
    @Test
    fun `quick taps never click, grow or pile up`() {
        val amplitude = toneAmplitude(TONE_VOLUME)
        val synth = synth()
        val notes = listOf(60, 64, 67, 72, 76, 79, 84, 88, 91, 96)
        var all = FloatArray(0)
        repeat(20) { i ->
            synth.noteOn(NoteMath.midiToFrequency(notes[i % notes.size]), amplitude)
            all += synth.render(30)
            synth.noteOff()
            all += synth.render(20)
        }
        assertTrue("peaks at ${all.maxOf { abs(it) }}", all.maxOf { abs(it) } < 1f)
        val loudest = (0 until all.size - samplesOf(20) step samplesOf(10)).maxOf { all.rms(it, it + samplesOf(20)) }
        assertTrue("the loudest 20 ms: $loudest", loudest < amplitude / sqrt(2.0) * sqrt(2.0))
        // A step of a note's own size at this level is some 0.1; a line cut where it stands would be several times that.
        assertTrue("largest step ${all.largestStep()}", all.largestStep() < 0.3f)
        synth.render(2500)
        assertTrue(synth.isSilent)
    }

    /** At most [SustainedToneSynth.MAX_ROOMS] rooms ring under the held note: the fifth back has faded out 20 ms on. */
    @Test
    fun `no more than four rooms ring under a note`() {
        val synth = synth()
        var most = 0
        repeat(20) { i ->
            synth.noteOn(NoteMath.midiToFrequency(60 + i), QUIET)
            synth.render(30)
            most = maxOf(most, synth.sounding)
            synth.noteOff()
            synth.render(25) // a room beyond the fourth takes 20 ms to fade out
            assertTrue("tap $i: ${synth.sounding} rooms", synth.sounding <= SustainedToneSynth.MAX_ROOMS)
        }
        assertEquals("the held note and four rooms", SustainedToneSynth.MAX_ROOMS + 1, most)
        assertEquals("no line was cut where it stood", 0, synth.cuts)
    }

    /**
     * A palm across the keys: eight notes in one block over a held note and four rooms. Each takes the voice from the
     * one before, which fades out with the rooms beyond the fourth, all at once: there is a line for every one, and
     * none is cut where it stands (the review of 2026-12-01: with eight lines the fourth key cut one).
     */
    @Test
    fun `a palm across the keys cuts nothing where it stands`() {
        val synth = synth()
        repeat(5) { i ->
            synth.noteOn(NoteMath.midiToFrequency(60 + 3 * i), QUIET)
            synth.render(200)
        }
        for (key in 72..79) synth.noteOn(NoteMath.midiToFrequency(key), QUIET)
        synth.render(5)
        assertEquals(0, synth.cuts)
        synth.render(40) // the steals have faded
        assertEquals(SustainedToneSynth.MAX_ROOMS + 1, synth.sounding)
        synth.hush() // and a hush under way does not cost the next keys a line either
        for (key in 60..67) synth.noteOn(NoteMath.midiToFrequency(key), QUIET)
        synth.render(5)
        assertEquals(0, synth.cuts)
    }

    /**
     * A slur across four files in under a second, then let go. The note let go is the newest sound and ends as any
     * note does, down its release and in its own room, though its line began before the rooms of the files it left:
     * rooms are counted from when they began to ring. (The review of 2026-12-01: it was taken for the oldest room and
     * faded out in 20 ms, in a slurred scale of eighths at 126 or an F4 to G4 alternation.)
     */
    @Test
    fun `a slurred run let go ends down its own release`() {
        fun downAfterLetGo(play: SustainedToneSynth.() -> Unit): Double {
            val synth = synth()
            synth.play()
            val held = synth.render(300)
            synth.noteOff()
            val after = synth.render(60)
            return 20 * log10(held.rms(samplesOf(150), held.size) / after.rms(samplesOf(25), samplesOf(45)))
        }
        val slurred = downAfterLetGo {
            noteOn(NoteMath.midiToFrequency(60), QUIET)
            for (next in listOf(64, 67, 70, 72)) { // a file left at each, its room ringing on
                render(150)
                glide(NoteMath.midiToFrequency(next), QUIET)
            }
        }
        val alone = downAfterLetGo { noteOn(c2, QUIET) }
        assertTrue("35 ms on: %.1f dB down after the slur, %.1f alone".format(Locale.ROOT, slurred, alone), slurred <= alone + 3.0)
    }

    /**
     * A joined note asked for while the one before is still crossing over (30 ms) waits for that to end: the voice
     * left never vanishes mid-crossfade, which was a click. Play's shortest step is longer than a crossfade; this
     * holds it for whatever asks sooner.
     */
    @Test
    fun `a glide that comes while another crosses over does not click`() {
        val synth = synth().apply { noteOn(NoteMath.midiToFrequency(64), 0.5f) }
        val held = synth.render(800)
        synth.glide(NoteMath.midiToFrequency(67), 0.5f)
        val crossing = synth.render(10) // a third of the way over
        synth.glide(c2, 0.5f)
        val after = synth.render(1200)
        val own = maxOf(held.largestStep(samplesOf(500), held.size), after.largestStep(samplesOf(200), after.size))
        val joined = held + crossing + after
        val atGlides = joined.largestStep(held.size - 10, held.size + samplesOf(120))
        assertTrue("at the glides $atGlides over $own", atGlides <= own)
        assertEquals("it ends on the note asked for last", 0.0, centsHeard(after, sampleRate, 72, fromMs = 300, untilMs = 1200).average(), 1.5)
    }

    @Test
    fun `at another output rate every note is still at its pitch`() {
        for (midi in listOf(60, 71, 84, 96)) {
            val synth = SustainedToneSynth(44_100, appFluteSamples)
            synth.noteOn(NoteMath.midiToFrequency(midi), 0.5f)
            val cents = centsHeard(synth.renderMs(44_100, 3000), 44_100, midi, fromMs = 600, untilMs = 3000)
            assertEquals("$midi", 0.0, cents.average(), 1.5)
        }
    }

    @Test
    fun `a new note takes over at its own pitch`() {
        val synth = synth()
        synth.noteOn(c2, 0.5f)
        synth.render(300)
        synth.noteOn(g2, 0.5f)
        val u = synth.render(1500)
        val cents = centsHeard(u, sampleRate, 79, fromMs = 600, untilMs = 1500)
        assertEquals(0.0, cents.average(), 1.5)
    }

    /** Every playback note starts this way: 80 ms after the note before was let go, over its release and its room. */
    @Test
    fun `no step when a new note starts during the release`() {
        val synth = synth()
        synth.noteOn(h1, 0.5f)
        val a = synth.render(LOOPED_MS)
        synth.noteOff()
        val b = synth.render(80)
        synth.noteOn(g2, 0.5f)
        val c = synth.render(LOOPED_MS)
        val x = a + b + c
        val own = maxOf(a.largestStep(), c.largestStep())
        assertTrue("largest step ${x.largestStep(a.size - 10, a.size + b.size + 10)} over $own", x.largestStep(a.size - 10, a.size + b.size + 10) <= own)
    }

    @Test
    fun `no step at note on, note off or a new note while sounding`() {
        val synth = synth()
        synth.noteOn(h1, 0.5f)
        val a = synth.render(LOOPED_MS)
        synth.noteOn(g2, 0.5f)
        val b = synth.render(LOOPED_MS)
        synth.noteOff()
        val c = synth.render(2500)
        val x = a + b + c
        // Far steeper than the notes' own steepest would be a click. At the takeover the old note dips while the new
        // one speaks from silence, and the two sound together for a moment: their steps add, to twice one's at most.
        val own = maxOf(a.largestStep(1, a.size), b.largestStep(samplesOf(50), b.size))
        assertTrue("first sample ${x[0]}", abs(x[0]) < 1e-3f)
        assertTrue("at the takeover ${x.largestStep(a.size - 10, a.size + samplesOf(50))} over $own", x.largestStep(a.size - 10, a.size + samplesOf(50)) <= own * 2)
        assertTrue("at note off ${c.largestStep()} over $own", c.largestStep() <= own)
        assertEquals(0f, c.last(), 0f)
    }

    // ---- The glide (2026-11-16): a joined note in Play changes pitch with no new attack ----

    @Test
    fun `a glide moves the pitch with the level held`() {
        val synth = synth()
        synth.noteOn(c2, 0.5f)
        val before = synth.render(800)
        synth.glide(g2, 0.5f)
        val after = synth.render(1000)
        val level = before.rms(samplesOf(500), before.size)
        // No new attack: every 20 ms from the glide on is within 5 dB of the note before (a note taken over dips by 12
        // first, and a note of this flute moves by 3 to 5 dB by itself).
        for (start in 0 until samplesOf(200) step samplesOf(5)) {
            val window = after.rms(start, start + samplesOf(20))
            assertTrue("level held at ${start * 1000 / sampleRate} ms: $window against $level", window > level / 1.78 && window < level * 1.78)
        }
        val joined = before + after
        val own = maxOf(before.largestStep(samplesOf(500), before.size), after.largestStep(samplesOf(100), after.size))
        assertTrue("no jump at the glide", joined.largestStep(before.size - 10, before.size + samplesOf(GLIDE_CHECK_MS)) <= own)
        assertEquals(0.0, centsHeard(after, sampleRate, 79, fromMs = 100, untilMs = 1000).average(), 1.5)
        assertFalse(synth.isSilent)
    }

    /** The room does not change key with a joined note: the room of the file left rings on under the new one. */
    @Test
    fun `a glide to another file leaves the room of the note left`() {
        // How strong c2 stands in the 200 ms from 150 ms after a g2 began.
        fun c2In(s: FloatArray): Double {
            val n = samplesOf(200)
            val from = samplesOf(150)
            val windowed = DoubleArray(n) { s[from + it] * (0.5 - 0.5 * cos(2 * PI * it / (n - 1))) }
            return windowed.powerAt(2 * PI * c2 / sampleRate)
        }
        val glided = synth().apply {
            noteOn(c2, QUIET)
            render(800)
            glide(g2, QUIET)
        }.render(400)
        val fresh = synth().apply { noteOn(g2, QUIET) }
        fresh.render(1000) // into its loop, where a joined note comes in
        assertTrue(20 * log10(c2In(glided) / c2In(fresh.render(400))) / 2 >= 10.0)
    }

    /** A tie: one sound, the same recording playing on. */
    @Test
    fun `a glide to the same note changes nothing`() {
        val held = synth().apply { noteOn(h1, 0.5f) }.render(1000)
        val tied = synth().apply { noteOn(h1, 0.5f) }
        val first = tied.render(500)
        tied.glide(h1, 0.5f)
        assertArrayEquals(held, first + tied.render(500), 0f)
    }

    /**
     * Two notes sound together in a glide and their peaks may meet (the review of 2026-11-30: D4 to E4 reached 1.04 at
     * the app's own volume, which the output cuts flat): the voice never passes full scale. Every pair of notes up to
     * an octave apart, joined at six moments each.
     */
    @Test
    fun `a glide never passes full scale`() {
        val amplitude = toneAmplitude(TONE_VOLUME)
        val random = java.util.Random(1)
        var loudest = 0f
        var loudestPair = ""
        for (from in FluteSamples.LOWEST..FluteSamples.HIGHEST) {
            for (to in maxOf(FluteSamples.LOWEST, from - 12)..minOf(FluteSamples.HIGHEST, from + 12)) {
                if (to == from) continue
                repeat(6) {
                    val synth = synth()
                    synth.noteOn(NoteMath.midiToFrequency(from), amplitude)
                    synth.render(FloatArray(sampleRate / 2 + random.nextInt(4000)))
                    synth.glide(NoteMath.midiToFrequency(to), amplitude)
                    val glide = FloatArray(samplesOf(GLIDE_CHECK_MS)).also(synth::render)
                    val peak = glide.maxOf { abs(it) }
                    if (peak > loudest) {
                        loudest = peak
                        loudestPair = "$from to $to"
                    }
                }
            }
        }
        assertTrue("the loudest glide, $loudestPair, peaks at $loudest", loudest < 1f)
    }

    /** At the app's own volume a held note is under the limiter's knee: it sounds exactly as its recording does. */
    @Test
    fun `a held note at the app's volume is not touched by the limiter`() {
        val amplitude = toneAmplitude(TONE_VOLUME)
        for (midi in FluteSamples.LOWEST..FluteSamples.HIGHEST) {
            val held = synth().apply { noteOn(NoteMath.midiToFrequency(midi), amplitude) }.render(LOOPED_MS)
            assertTrue("$midi peaks at ${held.maxOf { abs(it) }}", held.maxOf { abs(it) } <= SoftLimiter.KNEE)
        }
    }

    @Test
    fun `a glide with nothing sounding starts the note`() {
        val synth = synth()
        synth.glide(c2, 0.5f)
        assertFalse(synth.isSilent)
        assertTrue(synth.render(200).any { abs(it) > 0.1f })
    }

    private companion object {
        const val GLIDE_CHECK_MS = SustainedToneSynth.GLIDE_MS + 20

        /** Past the end of every note's loop (at most 2.13 s into a file, and a semitone under it 2.26 s): a note's own steepest step is in what it played. */
        const val LOOPED_MS = 2400

        /** The slowest notes, c1 to f1, whose files start in their swell, are within 3 dB of their level some 75 ms in. */
        const val SPEAKS_MS = 80

        /** A level at which two notes together stay under the limiter's knee, so what one plays can be taken from what both do. */
        const val QUIET = 0.2f

        /** How far under its held level a note's first 15 ms are at the least: a 20 ms rise's are 5 to 9 dB under. */
        const val SOFT_DB = 12.0

        /** How much nearer the tone the noise stands in the first 30 ms than while a note is held, for the middle note of them all. */
        const val BREATH_DB = 6.0

        /** A steady note is the file's own start for its first 0.16 s and has crossed into its steady part 60 ms on: by here it is the steady part, a semitone under its file too. */
        const val STEADY_BY_MS = 300

        /**
         * How far a steady note's level moves while it is held, in dB: made to move by 1 (over 30 ms, a Hann's
         * weights; these windows are plain ones, which add up to a quarter of a dB on the lowest notes). Under it the
         * note is frozen, the "boat siren" (0.02 to 0.25 with every overtone at its average); over it, it wavers (the
         * flute's own: 3 to 11).
         */
        val STEADY_MOVES_DB = 0.5..1.5

        /** How far an overtone of a steady note may move, in dB (c1's seventh, which the flute's own takes from 35 dB under to 2: 4.2 by the tool; the flute's own note here: up to 35). */
        const val STEADY_OVERTONE_DB = 6.0

        /** How far the tuner may read a steady note from its pitch in any one window, in cents (the flute's own: 16.5). */
        const val STEADY_CENTS = 1.0

        /** A steady note crosses into its steady part 160 to 220 ms after its tone begins in its file: within these, a semitone above its file or under it. */
        const val CROSSING_FROM_MS = 130
        const val CROSSING_UNTIL_MS = 280

        /**
         * The largest step through the crossing, against the largest anywhere else in the note: a wave's own steepest
         * step is a tenth or so more there than elsewhere (c1: 1.11); a join out of step would be a step of its own,
         * several times any the wave makes.
         */
        const val CROSSING_STEP = 1.5

        /**
         * How far the level may be, anywhere in the crossing, under both the flute's own note there and the steady
         * part's, in dB (0.78 at the most: the steady part's own level moves by half a dB either way of its mean).
         */
        const val CROSSING_DIP_DB = 1.0
    }
}
