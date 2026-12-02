// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.flute

import hr.bertlab.fluteassistant.domain.listen.PitchFrame
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.perform.Pulse
import hr.bertlab.fluteassistant.domain.perform.Timetable
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.LineItem
import kotlin.math.ceil
import kotlin.math.pow

/**
 * A beat run over [tune] at [bpm] in [time] (4/4 unless given; after a pickup [startAt]), fed frames a hop long ([PitchFrame.DEFAULT_HOP_MS],
 * 42.67 ms), the metronome's clicks told to the run as heard exactly on time (by the clocks; none when ![measured]).
 *
 * The frames, on the run's timeline (0 is the count-in's first click): frame k covers [k·hop, (k+1)·hop) and sounds the
 * sound whose [from, to) holds its middle, a clear pitch at [LEVEL]; a sound [tongued] silences the frame before its
 * first one, as a tongue cuts the note before. A start the run measures is then within half a hop of the true one.
 *
 * The microphone and the clicks (Task 5): with [found], every click is heard [found] ms after it is due and the frame
 * that holds that moment carries it ([PitchFrame.clickAtMs]); [finds] are such moments given one by one instead (ms on
 * the timeline). [clickFrames]: the frames a click heard so sounds over ([CLICK_MS]) are blank, the detector lost
 * under it. [clockMs] is what the clocks say of click k (default: on time, or nothing when ![measured]); [toldMs] when click k
 * is told to the run (default: when it is due; the app tells a click as it queues it, before it is heard).
 *
 * With [finer], each frame carries its hop read a second time, four frames to it ([PitchFrame.finer]), each sounding the
 * sound that holds its own middle (and silent before a tongued sound's first): what a note of two frames is heard by.
 */
class BeatPlay(
    vararg tune: LineItem,
    bpm: Int = 60,
    private val measured: Boolean = true,
    startAt: Duration = Duration.ZERO,
    private val found: Double? = null,
    private val finds: List<Double>? = null,
    private val clickFrames: Boolean = false,
    private val clockMs: ((Int) -> Double?)? = null,
    private val toldMs: ((Int) -> Double)? = null,
    time: TimeSignature = TimeSignature.FOUR_FOUR,
    private val finer: Boolean = false,
) {
    private val items = tune.toList()
    val timetable = Timetable.of(items, Pulse(bpm, time), startAt)
    private val sounds = mutableListOf<Sound>()
    private val played = mutableListOf<BeatRun.Step>()

    /** One frame's step each, in order, after [play]. */
    val steps: List<BeatRun.Step> get() = played

    private class Sound(
        val midi: Int, val fromMs: Double, val toMs: Double, val cents: Double, val tongued: Boolean, val fade: Boolean, val level: Float,
    )

    /**
     * [midi] sounds from [from] to [to], in clicks from the tune's first; [cents] off; [tongued]: a frame of silence before
     * it; [fade]: its last three frames at [FADED], the air running out; [level]: how loud it is at the phone.
     */
    fun sound(
        midi: Int, from: Double, to: Double, cents: Double = 0.0, tongued: Boolean = true, fade: Boolean = false, level: Float = LEVEL,
    ): BeatPlay = apply {
        sounds += Sound(midi, timetable.msAt(from), timetable.msAt(to), cents, tongued, fade, level)
    }

    /**
     * Feeds the count-in and the frames up to [until] clicks into the tune (default: its end and a bar), silence where
     * nothing sounds, each click told before the frame it falls in; stops early when the run is over.
     */
    fun play(until: Double? = null, setup: (BeatRun.Setup) -> BeatRun.Setup = { it }): BeatRun {
        // The run is told the tick is heard where it shows: frames it blanks ([clickFrames]), or clicks found in them.
        // Its frames place a start within half a hop of the true one, with no lag of their own: the run is told so.
        val run = BeatRun(setup(BeatRun.Setup(items, timetable, run = BeatRun.Rules(onsetLagMs = 0.0), tickHeard = clickFrames || found != null || finds != null)))
        val end = timetable.msAt(until ?: ((timetable.slots.lastOrNull()?.end ?: 0.0) + timetable.countIn))
        val frames = ceil(end / HOP).toInt()
        var click = 0
        for (k in 0 until frames) {
            while ((toldMs?.invoke(click) ?: (click * timetable.pulse.clickMs)) < (k + 1) * HOP) {
                run.onClick(click, clockMs?.invoke(click) ?: if (measured) click * timetable.pulse.clickMs else null)
                click++
            }
            played += run.onFrame(frame(k))
            if (run.isOver) break
        }
        return run
    }

    /** The time on the run's timeline, in clicks into the tune, at the end of the frame of [step]. */
    fun clicksAt(step: BeatRun.Step): Double = ((played.indexOf(step) + 1) * HOP) / timetable.pulse.clickMs - timetable.countIn

    /** The moments clicks are heard in the frames, on the timeline. */
    private fun heard(): List<Double> =
        finds ?: found?.let { late -> (0 until 400).map { it * timetable.pulse.clickMs + late } }.orEmpty()

    private fun frame(k: Int): PitchFrame {
        val from = k * HOP
        val clickAt = heard().firstOrNull { it >= from && it < from + HOP }?.let { it - from }
        val clicked = clickFrames && heard().ifEmpty { (0 until 400).map { it * timetable.pulse.clickMs } }
            .any { it < from + HOP && it + CLICK_MS > from }
        val fine = if (finer) (0 until FINER).map { finerFrame(k * FINER + it) } else null
        val middle = (k + 0.5) * HOP
        val sound = sounds.lastOrNull { middle >= it.fromMs && middle < it.toMs }
        val cut = sounds.any { it.tongued && firstFrameOf(it) == k + 1 }
        if (sound == null || cut || clicked) {
            return PitchFrame(frequency = null, probability = 0.0, level = ROOM, minLevel = ROOM, hopMs = HOP, clickAtMs = clickAt, finer = fine)
        }
        val hz = 440.0 * 2.0.pow((sound.midi + sound.cents / 100.0 - 69) / 12.0)
        val level = if (sound.fade && k > lastFrameOf(sound) - 3) FADED else sound.level
        return PitchFrame(frequency = hz, probability = 0.95, level = level, minLevel = level, hopMs = HOP, clickAtMs = clickAt, finer = fine)
    }

    /** Finer frame [j] of the run (a quarter of a hop each): the sound that holds its middle, silence in the one before a tongued sound's first. */
    private fun finerFrame(j: Int): PitchFrame {
        val hop = HOP / FINER
        val middle = (j + 0.5) * hop
        val sound = sounds.lastOrNull { middle >= it.fromMs && middle < it.toMs }
        val cut = sounds.any { it.tongued && ceil(it.fromMs / hop - 0.5).toInt() == j + 1 }
        if (sound == null || cut) return PitchFrame(frequency = null, probability = 0.0, level = ROOM, minLevel = ROOM, hopMs = hop)
        val hz = 440.0 * 2.0.pow((sound.midi + sound.cents / 100.0 - 69) / 12.0)
        return PitchFrame(frequency = hz, probability = 0.95, level = sound.level, minLevel = sound.level, hopMs = hop)
    }

    /** The first frame whose middle falls in [sound]. */
    private fun firstFrameOf(sound: Sound): Int = ceil(sound.fromMs / HOP - 0.5).toInt()

    /** The last frame whose middle falls in [sound]. */
    private fun lastFrameOf(sound: Sound): Int = ceil(sound.toMs / HOP - 0.5).toInt() - 1

    companion object {
        val HOP = PitchFrame.DEFAULT_HOP_MS

        /** Finer frames to a hop, as the engine reads them (`FinerFrames`). */
        const val FINER = 4
        /** A flute at the phone, clear over the room. */
        const val LEVEL = 0.6f
        /** The room. */
        const val ROOM = 0.02f

        /** How long a click sounds, in ms: `ClickSynth`'s longer one, over which [clickFrames] blanks the frames. */
        const val CLICK_MS = 70.0

        /** A note fading away: about 0.82 of [LEVEL], under `Fade.RATIO`, over the tracker's least level (0.45) and short of a stop. */
        const val FADED = 0.49f
    }
}
