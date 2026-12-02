// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.listen

/**
 * One analysis window of microphone input.
 * @property frequency detected fundamental in Hz, or null when nothing pitched was found.
 * @property probability confidence in [0, 1] (0 when [frequency] is null).
 * @property level input level in [0, 1] for a simple meter (`FrameLevels.level`).
 * @property minLevel the quietest short stretch inside the newest hop (`FrameLevels.minLevel`),
 * which a tongued stop between two notes of one pitch drops where [level] barely moves; the
 * window's [level] when nothing finer is known.
 * @property hopMs how far the window advanced to this frame, in ms ([hopMsAt]): the engine's hop at
 * the rate the microphone opened at (42.7 ms at 48 kHz, 46.4 ms at 44.1 kHz), less after a short read. "Your turn" times a
 * note's length by adding these up, so a replay of the same frames times it the same way.
 * @property clickAtMs where the metronome's click begins (since 2026-11-27, `audio/tuner/ClickFinder`), in ms from the
 * hop's first sample: negative, by up to the finder's look-ahead, for a click in the hop before, whose fall only this
 * frame's window shows; null for none. Listen to me's count-in times the clicks by it.
 * @property capturedAtNanos `System.nanoTime`'s clock at the hop's last sample (since 2026-11-27); null when the
 * recorder cannot say.
 * @property finer the same hop read a second time, four frames to it, each over a shorter window (since 2026-12-02,
 * `audio/tuner/FinerFrames`), their hops adding up to [hopMs]; null when the engine was not asked for them. Listen to
 * me hears a short note by them (`BeatRun`).
 */
data class PitchFrame(
    val frequency: Double?,
    val probability: Double,
    val level: Float,
    val minLevel: Float = level,
    val hopMs: Double = DEFAULT_HOP_MS,
    val clickAtMs: Double? = null,
    val capturedAtNanos: Long? = null,
    val finer: List<PitchFrame>? = null,
) {
    companion object {
        /** Samples the engine reads, and advances its window by, per frame (`AudioRecordTunerEngine.HOP_SIZE`). */
        const val HOP_SAMPLES = 2048

        /** How long a hop of [samples] lasts at [rate] Hz, in ms: the one place that says so. */
        fun hopMsAt(rate: Int, samples: Int = HOP_SAMPLES): Double = samples * 1000.0 / rate

        /** A whole hop at 48 kHz, the rate the engine asks for first: what a hand-made frame is timed as. */
        val DEFAULT_HOP_MS = hopMsAt(48_000)
    }
}
