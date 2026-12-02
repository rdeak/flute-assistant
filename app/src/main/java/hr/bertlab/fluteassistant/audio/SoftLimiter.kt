// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio

import kotlin.math.abs

/**
 * Transparent below [KNEE]; above it the excess is compressed so the output approaches but
 * never reaches 1.0. Single clicks (peak 0.9) pass untouched; stacked clicks are tamed
 * smoothly instead of being flat-topped. The flute's voice goes through it too (since the review of
 * 2026-11-30): a held note stays under the knee, and the two notes of a glide, whose peaks may meet, never pass
 * full scale.
 */
object SoftLimiter {
    const val KNEE = 0.9f
    private const val SLOPE = 10f

    fun limit(sample: Float): Float {
        val magnitude = abs(sample)
        if (magnitude <= KNEE) return sample
        val excess = magnitude - KNEE
        val limited = KNEE + excess / (1f + excess * SLOPE)
        return if (sample < 0f) -limited else limited
    }
}
