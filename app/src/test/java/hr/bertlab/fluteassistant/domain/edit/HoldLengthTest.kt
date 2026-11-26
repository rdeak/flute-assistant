// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.edit

import hr.bertlab.fluteassistant.domain.edit.HoldLength.DOTTED_HALF
import hr.bertlab.fluteassistant.domain.edit.HoldLength.EIGHTH
import hr.bertlab.fluteassistant.domain.edit.HoldLength.HALF
import hr.bertlab.fluteassistant.domain.edit.HoldLength.QUARTER
import hr.bertlab.fluteassistant.domain.edit.HoldLength.SIXTEENTH
import hr.bertlab.fluteassistant.domain.edit.HoldLength.WHOLE
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.perform.Playback
import hr.bertlab.fluteassistant.domain.perform.Pulse
import org.junit.Assert.assertEquals
import org.junit.Test

/** The length a hold makes, at a pulse: `TuneTest`'s timing cases, moved here when the press list went (2026-11-26). */
class HoldLengthTest {

    @Test
    fun `a hold makes the nearest length, split halfway between two`() {
        assertEquals(SIXTEENTH, HoldLength.ofBeats(0.0))
        assertEquals(QUARTER, HoldLength.ofBeats(0.75))
        assertEquals(QUARTER, HoldLength.ofBeats(1.49))
        assertEquals(HALF, HoldLength.ofBeats(1.5))
        assertEquals(DOTTED_HALF, HoldLength.ofBeats(2.5))
        assertEquals(WHOLE, HoldLength.ofBeats(3.5))
        assertEquals(WHOLE, HoldLength.ofBeats(12.0))
    }

    @Test
    fun `a hold under 0_375 beats is a sixteenth`() {
        // 2026-11-25, the teacher's ask, the user's pick A: a quick tap writes a sixteenth, the line halfway to an eighth.
        assertEquals(SIXTEENTH, HoldLength.ofBeats(0.374))
        assertEquals(EIGHTH, HoldLength.ofBeats(0.375))
        assertEquals(EIGHTH, HoldLength.ofBeats(0.749))
        assertEquals(QUARTER, HoldLength.ofBeats(0.75))
    }

    @Test
    fun `lengths follow the tempo`() {
        val pulse = Pulse(120)
        assertEquals(500.0, pulse.quarterMs, 0.001)
        assertEquals(EIGHTH, HoldLength.of(374, pulse))
        assertEquals(QUARTER, HoldLength.of(375, pulse))
        assertEquals(QUARTER, HoldLength.of(749, pulse))
        assertEquals(HALF, HoldLength.of(750, pulse))
        assertEquals(EIGHTH, HoldLength.of(749, Pulse(60))) // the same hold is shorter at a slower tempo
        assertEquals(250L, Playback.durationMs(EIGHTH.duration, pulse))
        assertEquals(2000L, Playback.durationMs(WHOLE.duration, pulse))
        assertEquals(1500L, Playback.durationMs(QUARTER.duration, Pulse(40)))
    }

    @Test
    fun `in eighths time a click is an eighth note, as the metronome counts`() {
        val sixEight = Pulse(120, TimeSignature.SIX_EIGHT)
        assertEquals(500.0, sixEight.clickMs, 0.001)
        assertEquals(1000.0, sixEight.quarterMs, 0.001)
        assertEquals(500L, Playback.durationMs(EIGHTH.duration, sixEight)) // one click
        assertEquals(3000L, Playback.durationMs(DOTTED_HALF.duration, sixEight)) // a full bar: six clicks
        assertEquals(EIGHTH, HoldLength.of(500, sixEight)) // held for one click
        assertEquals(QUARTER, HoldLength.of(1000, sixEight)) // two clicks
        assertEquals(listOf(375L, 750L, 1500L, 2500L, 3500L), HoldLength.growAtMs(sixEight))
        assertEquals(1000L, Playback.durationMs(HALF.duration, Pulse(60, TimeSignature.TWO_TWO))) // 2/2 clicks half notes
    }

    @Test
    fun `a held note grows exactly when its release would make the longer length`() {
        for (bpm in listOf(40, 70, 97, 120, 133, 200)) {
            for (signature in listOf(TimeSignature.FOUR_FOUR, TimeSignature.SIX_EIGHT, TimeSignature.TWO_TWO)) {
                val pulse = Pulse(bpm, signature)
                for ((step, at) in HoldLength.growAtMs(pulse).withIndex()) {
                    assertEquals("$pulse, step $step", HoldLength.entries[step + 1], HoldLength.of(at, pulse))
                    assertEquals("$pulse, step $step", HoldLength.entries[step], HoldLength.of(at - 1, pulse))
                }
            }
        }
    }
}
