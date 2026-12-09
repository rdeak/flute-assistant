// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.flute

import hr.bertlab.fluteassistant.audio.SoftLimiter
import hr.bertlab.fluteassistant.audio.DUET_VOLUME
import hr.bertlab.fluteassistant.audio.toneAmplitude
import hr.bertlab.fluteassistant.data.musicxml.MusicXmlFile
import hr.bertlab.fluteassistant.domain.flute.Opened
import hr.bertlab.fluteassistant.domain.flute.OpenedFile
import hr.bertlab.fluteassistant.domain.perform.Playback
import hr.bertlab.fluteassistant.domain.perform.Pulse
import hr.bertlab.fluteassistant.domain.tuner.NoteMath
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.roundToInt

/**
 * The piano into files, for the ear (`build/reports/piano/`): Twinkle, Twinkle from the website's library as Play plays it
 * (the app's own reader, [Playback]'s steps at 120 a minute), with a left hand under it, broken chords in eighths.
 * `piano-alone.wav` is the piano playing both, the tune in its right hand; `both-1.wav` to `both-3.wav` are the app's
 * flute playing the tune at [DUET_VOLUME] and the piano's left hand under it, at the three levels the user chose the
 * piano's loudness from ([LEVELS]); `duet.wav` is the flute with the piano's both hands, the tune doubled, at
 * [PIANO_LEVEL], the most a duet's piano plays here. Each is summed and limited as the flute's stream does;
 * `limiter.txt` says how much of each the limiter touched. It checks that each comes out whole, and that the two
 * together are not bent by the limiter where it would be heard ([CLEAN_DB]): a struck piano's peak is several times its
 * loudness, and at the flute's own volume the sum was bent 15 to 25 dB under the sound.
 */
class PianoToFileTest {

    private val rate = 48_000

    @Test
    fun `Twinkle with a left hand plays out whole and clean`() {
        val folder = File("build/reports/piano").apply { mkdirs() }
        val (tune, tuneMs) = tune(File("../site/public/musicxml/Twinkle, Twinkle.musicxml"))
        val leftHand = leftHand(tuneMs)
        val report = StringBuilder()
        val takes = listOf(Take("piano-alone", PIANO_LEVEL, flute = false, pianoTune = true)) +
            LEVELS.mapIndexed { i, level -> Take("both-${i + 1}", level, flute = true, pianoTune = false) } +
            Take("duet", PIANO_LEVEL, flute = true, pianoTune = true)
        for (take in takes) {
            val name = take.name
            val (played, cleanDb) = play(tune, leftHand, tuneMs, take, report)
            assertTrue("$name: the limiter bends the sound, only ${"%.1f".format(cleanDb)} dB under it", cleanDb >= CLEAN_DB)
            assertTrue("$name is silent", played.any { abs(it) > 0.1f })
            assertTrue("$name does not end in silence", played.takeLast(rate / 10).all { it == 0f })
            writeWav(File(folder, "$name.wav"), played)
        }
        File(folder, "limiter.txt").writeText(report.toString())
    }

    /** One file: who plays the tune (the flute, the piano's right hand or both) over the left hand, at [level]. */
    private data class Take(val name: String, val level: Float, val flute: Boolean, val pianoTune: Boolean)

    /** A note of the tune: its key and when it is struck and let go, in ms; [joined] when it carries on from the one before. */
    private data class Note(val midi: Int, val onMs: Long, val offMs: Long, val joined: Boolean)

    /** The tune in [file] as Play times it, and how long it is in ms. */
    private fun tune(file: File): Pair<List<Note>, Long> {
        val score = (OpenedFile.check(file.inputStream().use { MusicXmlFile.read(it) }) as Opened.Tune).score
        val notes = mutableListOf<Note>()
        var at = 0L
        for (step in Playback.steps(score.line.items, Pulse(120, score.time), score.startAt)) {
            if (step.midi != null) {
                val off = step.inside.firstOrNull { it.at == null }?.atMs ?: step.durationMs
                notes += Note(step.midi, at, at + off, step.joined)
            }
            at += step.durationMs
        }
        return notes to at
    }

    /**
     * A left hand for Twinkle in G: a chord each half bar (I, IV I, IV I, V I, then I V four times, then the first four
     * again), broken as root, fifth, third, fifth in eighths, each held to the half bar's end.
     */
    private fun leftHand(tuneMs: Long): List<Note> {
        val chords = mapOf('I' to listOf(43, 50, 47), 'D' to listOf(50, 57, 54), 'C' to listOf(48, 55, 52))
        val halves = "II CI CI DI ID ID ID ID II CI CI DI".replace(" ", "")
        val halfMs = 1000L
        val eighthMs = halfMs / 4
        val notes = mutableListOf<Note>()
        for ((i, chord) in halves.withIndex()) {
            val start = i * halfMs
            if (start >= tuneMs) break
            val (root, fifth, third) = chords.getValue(chord)
            listOf(root, fifth, third, fifth).forEachIndexed { k, midi ->
                notes += Note(midi, start + k * eighthMs, start + halfMs, joined = false)
            }
        }
        return notes
    }

    /** What the flute's stream would play: [tune] as [take] says, and [leftHand] on the piano. */
    private fun play(tune: List<Note>, leftHand: List<Note>, tuneMs: Long, take: Take, report: StringBuilder): Pair<FloatArray, Double> {
        val fluteSynth = SustainedToneSynth(rate, appFluteSamples)
        val piano = PianoSynth(rate, appPianoSamples, take.level)
        val amplitude = toneAmplitude(DUET_VOLUME)
        // Every strike and let-go, in time order; at one ms, let-goes first.
        val events = mutableListOf<Triple<Long, Int, () -> Unit>>()
        for (n in tune) {
            if (take.flute) {
                events += Triple(n.onMs, 1) {
                    if (n.joined) fluteSynth.glide(NoteMath.midiToFrequency(n.midi), amplitude)
                    else fluteSynth.noteOn(NoteMath.midiToFrequency(n.midi), amplitude)
                }
                events += Triple(n.offMs, 0) { if (tune.none { it.joined && it.onMs == n.offMs }) fluteSynth.noteOff() }
            }
            if (take.pianoTune) {
                events += Triple(n.onMs, 1) { piano.noteOn(n.midi) }
                events += Triple(n.offMs, 0) { piano.noteOff(n.midi) }
            }
        }
        for (n in leftHand) {
            events += Triple(n.onMs, 1) { piano.noteOn(n.midi) }
            events += Triple(n.offMs, 0) { piano.noteOff(n.midi) }
        }
        events.sortWith(compareBy({ it.first }, { it.second }))
        val out = FloatArray(((tuneMs + ROOM_MS) * (rate / 1000)).toInt())
        var at = 0
        var over = 0
        var loudest = 0f
        var signal = 0.0
        var changed = 0.0
        fun renderTo(ms: Long) {
            val until = (ms * (rate / 1000)).toInt().coerceAtMost(out.size)
            if (until <= at) return
            val block = FloatArray(until - at)
            fluteSynth.render(block)
            piano.addTo(block)
            for (i in block.indices) {
                val v = block[i]
                if (abs(v) > SoftLimiter.KNEE) over++
                loudest = maxOf(loudest, abs(v))
                out[at + i] = SoftLimiter.limit(v)
                signal += v.toDouble() * v
                changed += (out[at + i] - v).toDouble() * (out[at + i] - v)
            }
            at = until
        }
        for ((ms, _, action) in events) {
            renderTo(ms)
            action()
        }
        renderTo(tuneMs + ROOM_MS)
        val cleanDb = if (changed == 0.0) Double.POSITIVE_INFINITY else 10 * log10(signal / changed)
        report.append(String.format(Locale.ROOT, "%s (level %.2f): %.2f%% of samples over the knee, the loudest %.2f, what it changed %.1f dB under the sound%n", take.name, take.level, 100.0 * over / out.size, loudest, cleanDb))
        return out to cleanDb
    }

    private fun writeWav(file: File, samples: FloatArray) {
        val bytes = ByteBuffer.allocate(44 + 2 * samples.size).order(ByteOrder.LITTLE_ENDIAN)
        bytes.put("RIFF".toByteArray()).putInt(36 + 2 * samples.size).put("WAVE".toByteArray())
        bytes.put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(1).putInt(rate).putInt(rate * 2).putShort(2).putShort(16)
        bytes.put("data".toByteArray()).putInt(2 * samples.size)
        for (v in samples) bytes.putShort((v.coerceIn(-1f, 1f) * 32767).roundToInt().toShort())
        file.writeBytes(bytes.array())
    }

    private companion object {
        /** The piano's loudness against the flute, for the user to choose from by ear: [PIANO_LEVEL] is the one taken. */
        val LEVELS = listOf(0.35f, 0.5f, 0.7f)

        /** What the limiter changes stays this far under the sound: under 40 dB a bent attack can be heard as a crackle. */
        const val CLEAN_DB = 40.0

        /** After the last note the piano and the flute's room ring out. */
        const val ROOM_MS = 2500L
    }
}
