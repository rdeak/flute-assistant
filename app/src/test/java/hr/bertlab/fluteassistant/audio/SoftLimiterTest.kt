// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The limiter the metronome's clicks and the flute's voice go through (in `MetronomeRendererTest` until 2026-11-30). */
class SoftLimiterTest {

    @Test
    fun `soft limiter is transparent below the knee and monotonic above it`() {
        assertEquals(0.5f, SoftLimiter.limit(0.5f), 0f)
        assertEquals(-0.9f, SoftLimiter.limit(-0.9f), 0f)
        var previous = SoftLimiter.limit(0.9f)
        var x = 0.91f
        while (x < 4f) {
            val y = SoftLimiter.limit(x)
            assertTrue("not monotonic at $x", y >= previous)
            assertTrue("exceeds full scale at $x", y < 1f)
            previous = y
            x += 0.05f
        }
        assertEquals(-SoftLimiter.limit(2f), SoftLimiter.limit(-2f), 0f)
    }
}
