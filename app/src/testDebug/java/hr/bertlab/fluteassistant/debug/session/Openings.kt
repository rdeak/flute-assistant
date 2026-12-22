// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.debug.session

import hr.bertlab.fluteassistant.audio.tuner.AudioRecordTunerEngine
import hr.bertlab.fluteassistant.domain.listen.PitchFrame
import hr.bertlab.fluteassistant.ui.flute.ListenPath

/**
 * The microphone opened again inside one kept round (a Hold round or a scales round with Pick opened in the middle, since
 * 2026-11-28): after [frame] rows, its audio from sample [sample] on (null in a round recorded before the final review of
 * 2026-11-28, whose line did not say).
 */
data class Reopened(val frame: Int, val sample: Long?)

/** The frames a kept round heard, for the replays of Hold's rounds ([HoldReplay]) and the scales game's ([ScaleReplay]). */
object Openings {

    /**
     * The frames the round heard: each opening of the microphone framed apart from an empty window (the engine starts
     * each one so), and only as many as the round processed before the next opening and before its end ([frames], the
     * rows its end line counts; null for a round cut short: all of its audio). Hops tapped and never heard are not the
     * round's. A round recorded before its reopened lines said where in the audio is cut where its frames would put it,
     * which is where the engine's hops were unless some were tapped and never heard.
     */
    fun frames(audio: WavFile.Audio, reopened: List<Reopened>, frames: Int?): List<PitchFrame> = each(audio, reopened, frames).flatten()

    /** [frames], each opening of the microphone its own list: what a game told of the microphone's closing replays by. */
    fun each(audio: WavFile.Audio, reopened: List<Reopened>, frames: Int?): List<List<PitchFrame>> {
        val hop = AudioRecordTunerEngine.HOP_SIZE.toLong()
        val starts = listOf(Reopened(0, 0L)) + reopened.map { it.copy(sample = it.sample ?: (it.frame * hop)) }
        val ends = starts.drop(1).map { it.frame } + (frames ?: Int.MAX_VALUE)
        // By place, not by value: two openings at the same row and sample (opened and closed at once) are two.
        return starts.indices.map { i ->
            val start = starts[i]
            val from = checkNotNull(start.sample).toInt().coerceAtMost(audio.samples.size)
            val next = starts.getOrNull(i + 1)?.sample ?: audio.samples.size.toLong()
            val samples = audio.samples.copyOfRange(from, next.toInt().coerceIn(from, audio.samples.size))
            ListenPath.frames(samples, audio.sampleRate).frames.take((ends[i] - start.frame).coerceAtLeast(0))
        }
    }
}
