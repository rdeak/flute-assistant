// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio

import android.media.AudioTrack
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowAudioTrack

/**
 * A track that behaves as a phone's does where Robolectric's own does not: it gives a buffer larger than the one asked
 * for, lets the part of it that is used be set, and counts the underruns the test tells it of.
 */
@Implements(AudioTrack::class)
class PhoneLikeTrack : ShadowAudioTrack() {
    /** What the track gave. */
    val capacity: Int get() = super.native_get_buffer_size_frames() + ROUNDED_UP
    private var used = -1
    var underruns = 0

    @Implementation
    public override fun native_get_buffer_size_frames(): Int = if (used < 0) capacity else used

    @Suppress("unused") // Robolectric calls it by name
    @Implementation
    fun native_set_buffer_size_frames(frames: Int): Int {
        used = frames.coerceIn(1, capacity)
        return used
    }

    @Suppress("unused") // Robolectric calls it by name
    @Implementation
    fun native_get_underrun_count(): Int = underruns

    companion object {
        const val ROUNDED_UP = 1_000
    }
}

/**
 * [LowLatencyStream] on a track with a buffer of its own mind. On the JVM only: Robolectric's track is told what to
 * say. The rule for the buffer's size is [BufferTuner]'s (`BufferTunerTest`); this is the stream keeping to it.
 */
@RunWith(AndroidJUnit4::class)
@Config(shadows = [PhoneLikeTrack::class])
class LowLatencyStreamTest {
    private val opened = mutableListOf<LowLatencyStream>()

    private fun open(): LowLatencyStream = LowLatencyStream.open().also(opened::add)

    private val LowLatencyStream.phone: PhoneLikeTrack get() = Shadow.extract(track)

    private fun LowLatencyStream.writeBlock() = write(FloatArray(blockFrames), 0, blockFrames)

    @After
    fun close() {
        opened.forEach { it.close() }
        LowLatencyStream.learnedFrames = 0
    }

    // Android may give a track more than was asked. A closing tone stream writes the buffer's length of silence so its
    // fade plays out before the flush: it needs the size the track has (the review of 2026-12-02; until then the size
    // asked for).
    @Test
    fun `the track's buffer is as large as the track says, not as was asked`() {
        val stream = open()
        assertEquals(stream.phone.capacity, stream.capacityFrames)
    }

    // What is rendered is heard once the buffer before it has played, so a stream uses three blocks of its track's
    // buffer and not all of it: a key press was 160 ms late on the phone the app is tested on, and is 64.
    @Test
    fun `a stream opens using three blocks of its track's buffer`() {
        val stream = open()
        assertEquals(3 * stream.blockFrames, stream.bufferFrames)
        assertEquals("the track was told", stream.bufferFrames, stream.track.bufferSizeInFrames)
    }

    @Test
    fun `an underrun makes the buffer a block larger`() {
        val stream = open()
        stream.track.play()
        stream.writeBlock()
        stream.phone.underruns = 1
        stream.writeBlock()

        assertEquals(4 * stream.blockFrames, stream.bufferFrames)
        assertEquals("the track was told", stream.bufferFrames, stream.track.bufferSizeInFrames)
    }

    // A phone that takes four blocks takes them for the metronome's next start and the flute's next opening too: it
    // is heard to run dry once, not once a stream.
    @Test
    fun `the next stream starts where this one got to`() {
        val first = open()
        first.track.play()
        first.writeBlock()
        first.phone.underruns = 1
        first.writeBlock()

        assertEquals(4 * first.blockFrames, open().bufferFrames)
    }
}
