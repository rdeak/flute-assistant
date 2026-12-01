// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.flute

import hr.bertlab.fluteassistant.audio.TONE_VOLUME
import hr.bertlab.fluteassistant.audio.toneAmplitude
import hr.bertlab.fluteassistant.data.musicxml.MusicXmlFile
import hr.bertlab.fluteassistant.domain.flute.Opened
import hr.bertlab.fluteassistant.domain.flute.OpenedFile
import hr.bertlab.fluteassistant.domain.perform.Playback
import hr.bertlab.fluteassistant.domain.perform.Pulse
import hr.bertlab.fluteassistant.domain.tuner.NoteMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The app's voice into a file, for the ear: a tune of the website's library played as Play plays it (the app's own
 * reader, [Playback]'s steps at 120 a minute, the keys' volume) through [SustainedToneSynth], written to
 * `build/reports/flute-voice/` as a WAV. The voice is judged by listening (the user and the child chose it by ear, and
 * every voice picked by a measure lost): this is how to hear what the app plays without a phone, beside FluidSynth's
 * own playing of the same tune. It checks only that a tune comes out whole.
 */
class VoiceToFileTest {

    private val rate = 48_000

    @Test
    fun `Twinkle and Ode to Joy play out whole`() {
        File("build/reports/flute-voice").mkdirs()
        for ((tune, name) in listOf("Twinkle, Twinkle" to "twinkle", "Ode to Joy" to "ode")) {
            val (played, tuneMs) = play(File("../site/public/musicxml/$tune.musicxml"))
            assertEquals(tune, (tuneMs + ROOM_MS) * (rate / 1000), played.size.toLong())
            assertTrue("$tune is silent", played.any { abs(it) > 0.1f })
            assertTrue("$tune does not end in silence", played.takeLast(rate / 10).all { it == 0f })
            writeWav(File("build/reports/flute-voice/$name.wav"), played)
        }
    }

    /**
     * The tuner's note as the app plays it, c1, two seconds and its room: the steady note the user picked by ear on
     * 2026-12-01 (a prototype's; this is the app's own, to hear beside it).
     */
    @Test
    fun `the tuner's note plays out whole`() {
        File("build/reports/flute-voice").mkdirs()
        val synth = SustainedToneSynth(rate, appFluteSamples)
        synth.noteOn(NoteMath.midiToFrequency(60), toneAmplitude(TONE_VOLUME), lengthMs = 2000, steady = true)
        val played = FloatArray(((2000 + ROOM_MS) * (rate / 1000)).toInt()).also(synth::render)
        assertTrue("the note is silent", played.any { abs(it) > 0.1f })
        assertTrue("the note does not end in silence", played.takeLast(rate / 10).all { it == 0f })
        writeWav(File("build/reports/flute-voice/tuner-c1.wav"), played)
    }

    /** The tune in [file] as Play sounds it, and the room after its last note; and how long the tune is, in ms. */
    private fun play(file: File): Pair<FloatArray, Long> {
        val score = (OpenedFile.check(file.inputStream().use { MusicXmlFile.read(it) }) as Opened.Tune).score
        val synth = SustainedToneSynth(rate, appFluteSamples)
        val amplitude = toneAmplitude(TONE_VOLUME)
        val out = ArrayList<FloatArray>()
        var tuneMs = 0L
        fun render(ms: Long) {
            if (ms > 0) out += FloatArray((ms * (rate / 1000)).toInt()).also(synth::render)
        }
        for (step in Playback.steps(score.line.items, Pulse(120, score.time), score.startAt)) {
            when {
                step.midi == null -> Unit
                step.joined -> synth.glide(NoteMath.midiToFrequency(step.midi), amplitude)
                else -> synth.noteOn(NoteMath.midiToFrequency(step.midi), amplitude)
            }
            var waited = 0L
            for (moment in step.inside) {
                render(moment.atMs - waited)
                waited = moment.atMs
                if (moment.at == null) synth.noteOff()
            }
            render(step.durationMs - waited)
            tuneMs += step.durationMs
        }
        render(ROOM_MS)
        val all = FloatArray(out.sumOf { it.size })
        var at = 0
        for (part in out) {
            part.copyInto(all, at)
            at += part.size
        }
        return all to tuneMs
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
        /** After the last note its room rings out: 2.5 s is past the longest. */
        const val ROOM_MS = 2500L
    }
}
