// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.tuner

/**
 * Plays a note of a known length in the flute's voice, so the child can hear what to aim for: the tuner's note and the
 * notes game's. The note holds its pitch (the flute's own held note wavers, as its flutist played it; here it would be
 * tuned to). Left to itself a note ends as the flute's do, its room ringing on for two seconds after its length is
 * over (the notes game's); a caller whose microphone is to listen then hushes it at its end instead ([stop]: the
 * tuner, whose microphone would read the room as a note).
 */
interface ReferenceTonePlayer {
    /**
     * Starts a [durationMs] long note at [frequencyHz]; [volume] is 0..1. It takes over from a note still sounding,
     * and plays over the room of one that has ended. Nothing need be called when it is over.
     */
    fun play(frequencyHz: Double, durationMs: Int, volume: Float)

    /**
     * Quiet at once: the note and the rooms that ring fade to nothing in a tenth of a second. For where silence is
     * wanted (a microphone is about to listen, as the tuner's is when its note ends; the screen is left; the sound is
     * switched off). Safe to call when nothing is playing.
     */
    fun stop()
}
