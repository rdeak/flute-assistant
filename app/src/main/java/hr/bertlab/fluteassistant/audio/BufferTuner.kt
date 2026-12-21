// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio

/**
 * How much of its track's buffer an output uses ([LowLatencyStream]). A render thread that writes with blocking writes
 * keeps the buffer full, so what it renders is heard once the whole buffer before it has played: the smaller the
 * buffer, the sooner a key press or a tempo change is heard. Until 2026-12-02 an output used all its track gave it,
 * twice the system's minimum: 160 ms on the phone the app is tested on (7680 frames at 48 kHz), however small the
 * block.
 *
 * An output starts with [START_BLOCKS] blocks, or with what an output before it had to grow to, and whenever the track
 * says it ran dry (an underrun: a gap or a pop in the sound) it takes a block more, up to the track's whole buffer,
 * where it was before. It never shrinks. Pure Kotlin: the stream gives it the track's numbers.
 */
internal class BufferTuner(private val blockFrames: Int, private val capacityFrames: Int) {
    /** The track's underruns when the first block was written; -1 before that. */
    private var seen = -1

    /** The size to open with, [learnedFrames] being what an output before this one grew to (0 for none). */
    fun startFrames(learnedFrames: Int): Int = maxOf(START_BLOCKS * blockFrames, learnedFrames).coerceAtMost(capacityFrames)

    /**
     * The size the buffer should have after a block is written, the track having counted [underruns] so far and its
     * buffer being [nowFrames]: a block more when the track ran dry since the block before. The underruns counted when
     * the first block is written are the track's start, playing with nothing in it yet, and not the buffer's.
     */
    fun afterWrite(underruns: Int, nowFrames: Int): Int {
        val ranDry = seen in 0 until underruns
        seen = underruns
        return if (ranDry) (nowFrames + blockFrames).coerceAtMost(capacityFrames) else nowFrames
    }

    companion object {
        /**
         * Blocks an output starts with. The thread renders a block and then writes it, so the buffer stands between
         * full and a block less, and the mixer must find its own period there when it comes (a normal mixer's is
         * some 20 ms): a block and that period is the least, which two blocks, 43 ms on the tested phone, barely are.
         * Three leave a block's room: 64 ms there, and on that phone no stream ran dry with them (2026-12-02: the
         * keys, the metronome and the tuner's note, minutes of each; a key heard 93 ms sooner than with the whole
         * buffer, `ui/flute/DESIGN.md`). At 8, more than that phone's track holds, an output uses the whole
         * buffer as before.
         */
        const val START_BLOCKS = 3
    }
}
