// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio

import android.media.AudioTimestamp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/**
 * [nanosAt]: when a frame of a stream goes by, reached from the stream's own timestamp at its rate. The metronome's
 * player times a click's sound with it and the microphone's engine a hop's last sample; Listen to me takes one from the
 * other, so both must read a timestamp one way.
 */
@RunWith(AndroidJUnit4::class)
class AudioClockTest {

    private val stamp = AudioTimestamp().apply {
        framePosition = 48_000
        nanoTime = 5_000_000_000
    }

    @Test
    fun the_timestamps_own_frame_is_at_the_timestamps_time() {
        assertEquals(5_000_000_000, stamp.nanosAt(48_000, sampleRate = 48_000))
    }

    @Test
    fun a_later_frame_is_later_by_the_frames_between_at_the_streams_rate() {
        assertEquals(6_000_000_000, stamp.nanosAt(96_000, sampleRate = 48_000))
        assertEquals(5_500_000_000, stamp.nanosAt(70_050, sampleRate = 44_100))
    }

    @Test
    fun a_frame_before_the_timestamps_is_earlier() {
        assertEquals(4_500_000_000, stamp.nanosAt(24_000, sampleRate = 48_000))
    }
}
