// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio

import android.media.AudioTimestamp

/**
 * `System.nanoTime`'s clock at [frame] of the stream this timestamp is of, at [sampleRate]: the timestamp says when one
 * frame of its own went by, and [frame] is reached from it at the stream's rate (a frame before it too). The
 * metronome's player times a click's sound with it and the microphone's engine a hop's last sample, and Listen to me
 * takes one from the other (`FluteViewModel.clockMs`), so both read a timestamp one way.
 */
internal fun AudioTimestamp.nanosAt(frame: Long, sampleRate: Int): Long = nanoTime + (frame - framePosition) * NANOS_PER_SECOND / sampleRate

internal const val NANOS_PER_SECOND = 1_000_000_000L
