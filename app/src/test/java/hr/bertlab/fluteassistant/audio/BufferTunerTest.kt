// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * [BufferTuner]: how much of its track's buffer an output uses. The numbers are the phone's the app is tested on: a
 * block of 1024 frames and a track of 7680, 21 and 160 ms at 48 kHz.
 */
class BufferTunerTest {
    private val block = 1024
    private val track = 7680
    private val tuner = BufferTuner(blockFrames = block, capacityFrames = track)

    @Test
    fun `an output starts with three blocks of its track's buffer, not all of it`() {
        assertEquals(3 * block, tuner.startFrames(learnedFrames = 0))
    }

    @Test
    fun `a track smaller than three blocks is used whole`() {
        assertEquals(2000, BufferTuner(blockFrames = block, capacityFrames = 2000).startFrames(learnedFrames = 0))
    }

    @Test
    fun `an output starts where the one before it got to`() {
        assertEquals(5 * block, tuner.startFrames(learnedFrames = 5 * block))
        assertEquals("never under three blocks", 3 * block, tuner.startFrames(learnedFrames = block))
        assertEquals("never over the track's buffer", track, tuner.startFrames(learnedFrames = 10 * block))
    }

    @Test
    fun `an underrun makes the buffer a block larger`() {
        assertEquals(3 * block, tuner.afterWrite(underruns = 0, nowFrames = 3 * block))
        assertEquals(4 * block, tuner.afterWrite(underruns = 1, nowFrames = 3 * block))
        assertEquals("and it stays there while the track keeps up", 4 * block, tuner.afterWrite(underruns = 1, nowFrames = 4 * block))
    }

    // A track that has begun to play and has nothing yet counts that as underruns: nothing was heard to break.
    @Test
    fun `the underruns before the first block is written are not the buffer's`() {
        assertEquals(3 * block, tuner.afterWrite(underruns = 2, nowFrames = 3 * block))
        assertEquals(3 * block, tuner.afterWrite(underruns = 2, nowFrames = 3 * block))
        assertEquals(4 * block, tuner.afterWrite(underruns = 3, nowFrames = 3 * block))
    }

    @Test
    fun `several underruns between two blocks are one step`() {
        tuner.afterWrite(underruns = 0, nowFrames = 3 * block)
        assertEquals(4 * block, tuner.afterWrite(underruns = 5, nowFrames = 3 * block))
        assertEquals(4 * block, tuner.afterWrite(underruns = 5, nowFrames = 4 * block))
    }

    @Test
    fun `the buffer never passes its track's`() {
        tuner.afterWrite(underruns = 0, nowFrames = 3 * block)
        assertEquals(track, tuner.afterWrite(underruns = 1, nowFrames = 7 * block))
        assertEquals(track, tuner.afterWrite(underruns = 2, nowFrames = track))
    }
}
