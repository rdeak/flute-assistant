// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.tuner

import hr.bertlab.fluteassistant.audio.flute.FluteSamples
import hr.bertlab.fluteassistant.audio.flute.ToneCommand
import hr.bertlab.fluteassistant.audio.flute.ToneOutput
import hr.bertlab.fluteassistant.audio.flute.ToneStream
import hr.bertlab.fluteassistant.audio.flute.TrackToneOutput
import hr.bertlab.fluteassistant.audio.toneAmplitude
import hr.bertlab.fluteassistant.core.log.LogTags
import hr.bertlab.fluteassistant.core.log.Logger
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [ReferenceTonePlayer] in the flute's voice, played as the flute tab's keys are (since 2026-12-01): a steady note (the
 * flute's own held note wavers, and this one is tuned to and told by ear: [ToneCommand.On]) of its
 * length on a [ToneStream] of its own, which lets itself go when the length is over, so the room it was played in rings
 * on after it and under the next note, as after a key. Nothing is ever cut where it stands: [stop] is a hush, a tenth
 * of a second's fade of the note and the rooms. (Until then the whole note was rendered into a static track, which a
 * stop cut: silent only because the note ended in silence, which a room ringing a second and more does not.)
 *
 * Nobody opens or closes it: the first note opens the stream, and it closes itself when it has had nothing to play for
 * [IDLE_CLOSE_MS]. The flute's notes and their steady notes are read when the player is made, off the caller's thread, so the first note
 * waits only for its track to open: a caller that counts a note's time from its own call (the tuner's pause) is then
 * some tens of ms ahead of the sound, no more. Media attributes route it like the metronome (speaker, wired or
 * Bluetooth headphones).
 *
 * Logs under [LogTags.TUNER]: `reference.track_open`, `reference.track_closed` and every failure as `reference.error`.
 *
 * `openOutput` is where it plays: a track on a phone, and in its test an output that keeps what it is given, so that
 * what the tuner is given can be listened to there (`AudioTrackReferenceTonePlayerTest`).
 */
@Singleton
class AudioTrackReferenceTonePlayer internal constructor(
    logger: Logger,
    samples: FluteSamples,
    openOutput: () -> ToneOutput,
) : ReferenceTonePlayer {

    @Inject
    constructor(logger: Logger, samples: FluteSamples) : this(logger, samples, TrackToneOutput::open)

    private val stream = ToneStream(
        logger, samples, LogTags.TUNER, event = "reference", threadName = "NoteAudio", idleCloseMs = IDLE_CLOSE_MS,
        steadyNotes = true, openOutput = openOutput,
    )

    init {
        stream.preload()
    }

    override fun play(frequencyHz: Double, durationMs: Int, volume: Float) {
        require(frequencyHz > 0.0) { "frequency must be positive" }
        if (durationMs <= 0) return
        stream.send(ToneCommand.On(frequencyHz, toneAmplitude(volume), durationMs, steady = true))
    }

    override fun stop() = stream.send(ToneCommand.Hush)

    private companion object {
        /** Silent this long, the stream closes itself: past the gap between two notes of a game, short of holding the output for nothing. */
        const val IDLE_CLOSE_MS = 2000
    }
}
