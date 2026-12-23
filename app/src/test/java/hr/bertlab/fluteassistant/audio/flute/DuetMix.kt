// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.flute

import hr.bertlab.fluteassistant.audio.SoftLimiter
import hr.bertlab.fluteassistant.audio.toneAmplitude
import hr.bertlab.fluteassistant.domain.perform.Performance
import hr.bertlab.fluteassistant.domain.perform.PlayAsk
import hr.bertlab.fluteassistant.domain.perform.Pulse
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.tuner.NoteMath
import kotlin.math.abs
import kotlin.math.log10

/** What a flute and a piano summed and limited came to: the [samples], how far under the sound the limiter's change is ([cleanDb]), how many samples it touched and the loudest before it. */
internal class DuetMix(val samples: FloatArray, val cleanDb: Double, val overKnee: Int, val loudest: Float)

/** After the last note the piano and the flute's room ring out. */
internal const val ROOM_MS = 2500L

/** What the limiter changes stays this far under the sound: under 40 dB a bent attack can be heard as a crackle. */
internal const val CLEAN_DB = 40.0

/** [events] (when, and what is asked of the two, in order) played out to [lengthMs] and the room after it, summed and limited as the flute's stream does. */
internal fun mixDuet(flute: SustainedToneSynth, piano: PianoSynth, events: List<Pair<Long, () -> Unit>>, lengthMs: Long, rate: Int): DuetMix {
    val out = FloatArray(((lengthMs + ROOM_MS) * (rate / 1000)).toInt())
    var at = 0
    var over = 0
    var loudest = 0f
    var signal = 0.0
    var changed = 0.0
    fun renderTo(ms: Long) {
        val until = (ms * (rate / 1000)).toInt().coerceAtMost(out.size)
        if (until <= at) return
        val block = FloatArray(until - at)
        flute.render(block)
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
    for ((ms, action) in events) {
        renderTo(ms)
        action()
    }
    renderTo(lengthMs + ROOM_MS)
    return DuetMix(out, if (changed == 0.0) Double.POSITIVE_INFINITY else 10 * log10(signal / changed), over, loudest)
}

/** [score] as Play plays it, both parts, at [bpm]: the flute at [volume] and the piano at [level] of it. */
internal fun mixDuet(score: Score, bpm: Int, volume: Float, level: Float, rate: Int = 48_000): DuetMix {
    val flute = SustainedToneSynth(rate, appFluteSamples)
    val piano = PianoSynth(rate, appPianoSamples, level)
    val amplitude = toneAmplitude(volume)
    val whole = Performance.of(score.line.items, score.piano, Pulse(bpm, score.time), score.startAt)
    val events = whole.moments.flatMap { moment ->
        moment.asks.map { ask ->
            moment.atMs to {
                when (ask) {
                    is PlayAsk.FluteOn -> flute.noteOn(NoteMath.midiToFrequency(ask.midi), amplitude)
                    is PlayAsk.FluteGlide -> flute.glide(NoteMath.midiToFrequency(ask.midi), amplitude)
                    PlayAsk.FluteOff -> flute.noteOff()
                    is PlayAsk.PianoOn -> piano.noteOn(ask.midi)
                    is PlayAsk.PianoOff -> piano.noteOff(ask.midi)
                }
            }
        }
    }
    return mixDuet(flute, piano, events, whole.lengthMs, rate)
}
