// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.tuner

import hr.bertlab.fluteassistant.audio.flute.FluteSamples
import hr.bertlab.fluteassistant.audio.flute.ToneCommand
import hr.bertlab.fluteassistant.audio.flute.ToneStream
import hr.bertlab.fluteassistant.audio.toneAmplitude
import hr.bertlab.fluteassistant.core.log.LogTags
import hr.bertlab.fluteassistant.core.log.Logger
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [ReferenceTonePlayer] in the flute's voice, played as the flute tab's keys are (since 2026-12-01): a note of its
 * length on a [ToneStream] of its own, which lets itself go when the length is over, so the room it was played in rings
 * on after it and under the next note, as after a key. Nothing is ever cut where it stands: [stop] is a hush, a tenth
 * of a second's fade of the note and the rooms. (Until then the whole note was rendered into a static track, which a
 * stop cut: silent only because the note ended in silence, which a room ringing a second and more does not.)
 *
 * Nobody opens or closes it: the first note opens the stream, and it closes itself when it has had nothing to play for
 * [IDLE_CLOSE_MS]. The flute's notes are read when the player is made, off the caller's thread, so the first note
 * waits only for its track to open: a caller that counts a note's time from its own call (the tuner's pause) is then
 * some tens of ms ahead of the sound, no more. Media attributes route it like the metronome (speaker, wired or
 * Bluetooth headphones).
 *
 * Logs under [LogTags.TUNER]: `reference.track_open`, `reference.track_closed` and every failure as `reference.error`.
 */
@Singleton
class AudioTrackReferenceTonePlayer @Inject constructor(logger: Logger, samples: FluteSamples) : ReferenceTonePlayer {

    private val stream = ToneStream(
        logger, samples, LogTags.TUNER, event = "reference", threadName = "NoteAudio", idleCloseMs = IDLE_CLOSE_MS,
    )

    init {
        stream.preload()
    }

    override fun play(frequencyHz: Double, durationMs: Int, volume: Float) {
        require(frequencyHz > 0.0) { "frequency must be positive" }
        if (durationMs <= 0) return
        stream.send(ToneCommand.On(frequencyHz, toneAmplitude(volume), durationMs))
    }

    override fun stop() = stream.send(ToneCommand.Hush)

    private companion object {
        /** Silent this long, the stream closes itself: past the gap between two notes of a game, short of holding the output for nothing. */
        const val IDLE_CLOSE_MS = 2000
    }
}
