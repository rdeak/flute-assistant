// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.flute

/**
 * One flute voice for the flute tab: a note sounds from [noteOn] until [noteOff], and a new
 * [noteOn] takes the voice over; the room of a note rings on after it, under the next ones, until it dies away or a
 * [hush]. [open] is called when the tab appears, so the output is
 * already running (silent) and the first press is not late; [close] when the tab is no longer
 * visible, so nothing plays or drains the battery in the background. [noteOn] on a closed
 * player opens it first, so a late [open] is never fatal. Every call returns at once.
 */
interface FluteTonePlayer {
    /** Starts the output, silent; idempotent. */
    fun open()

    /** Sounds [frequencyHz] at [volume] (0..1) until [noteOff]; while a note sounds, the new one takes over. */
    fun noteOn(frequencyHz: Double, volume: Float)

    /**
     * Moves the sounding note to [frequencyHz] with no fade and no new attack (a note joined to the one before, since
     * 2026-11-16); with nothing sounding it starts it at [volume], as [noteOn].
     */
    fun glide(frequencyHz: Double, volume: Float)

    /** Lets the sounding note go: it ends as a flute's does, and its room rings on after it. Safe when nothing sounds. */
    fun noteOff()

    /**
     * Quiet at once: the note and every room that still rings fade to nothing in a tenth of a second. For where the
     * app must not be heard (the microphone is about to listen); a note's own end is [noteOff]. On a closed player it
     * does nothing.
     */
    fun hush()

    /** Silences the voice and releases the output; idempotent. */
    fun close()
}
