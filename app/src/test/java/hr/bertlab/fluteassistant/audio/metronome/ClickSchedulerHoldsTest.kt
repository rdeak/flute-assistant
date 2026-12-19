// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.metronome

import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.roundToLong

/**
 * A run's tick that waits at a fermata (spec `2026-12-09-flute-marks-and-dynamics-design.md`, "Your turn"; plan Task 11):
 * silent through each hold, and back on the bar's own beat, numbered and accented as without it.
 */
class ClickSchedulerHoldsTest {

    private val sampleRate = 48_000

    /** 120 a minute: a click every 24,000 frames. */
    private val config = MetronomeConfig(bpm = 120, timeSignature = TimeSignature.FOUR_FOUR)

    private fun clicks(holds: List<ClickHold>, count: Int, config: MetronomeConfig = this.config): List<ClickEvent> {
        val scheduler = ClickScheduler(sampleRate, holds)
        return List(count) { scheduler.next(config) }
    }

    @Test
    fun `a hold delays every later click by its length`() {
        // Half a second (24,000 frames) at click 5: click 5 is the first after it.
        assertEquals(
            listOf(0L, 24_000L, 48_000L, 72_000L, 96_000L, 144_000L, 168_000L, 192_000L),
            clicks(listOf(ClickHold(5.0, 500.0)), 8).map { it.frame },
        )
        assertEquals(
            "two holds add up",
            listOf(0L, 24_000L, 96_000L, 120_000L, 156_000L, 180_000L),
            clicks(listOf(ClickHold(2.0, 1000.0), ClickHold(4.0, 250.0)), 6).map { it.frame },
        )
    }

    @Test
    fun `a hold between two clicks stretches that interval`() {
        // A quarter of a second (12,000 frames) halfway between clicks 5 and 6.
        assertEquals(
            listOf(0L, 24_000L, 48_000L, 72_000L, 96_000L, 120_000L, 156_000L, 180_000L),
            clicks(listOf(ClickHold(5.5, 250.0)), 8).map { it.frame },
        )
    }

    @Test
    fun `bar and beat numbers and the accent are as without holds`() {
        for (time in TimeSignature.entries) {
            val config = config.copy(timeSignature = time)
            val plain = clicks(emptyList(), 30, config)
            val held = clicks(listOf(ClickHold(3.0, 700.0), ClickHold(9.5, 1300.0), ClickHold(17.0, 400.0)), 30, config)
            assertEquals("$time", plain.map { Triple(it.strength, it.beatIndex, it.barIndex) }, held.map { Triple(it.strength, it.beatIndex, it.barIndex) })
        }
    }

    @Test
    fun `no holds is the scheduler of before`() {
        // The scheduler before holds, in closed form: a beat's frames added up as doubles and each click rounded.
        for (bpm in listOf(37, 60, 97, 133, 200)) {
            val config = config.copy(bpm = bpm, timeSignature = TimeSignature.SIX_EIGHT)
            val beats = config.timeSignature.beatsPerBar
            var position = 0.0
            val before = List(50) { k ->
                ClickEvent(position.roundToLong(), config.timeSignature.accents[k % beats], k % beats, (k / beats).toLong())
                    .also { position += sampleRate * 60.0 / bpm }
            }
            assertEquals("$bpm", before, clicks(emptyList(), 50, config))
        }
    }

    @Test
    fun `a tempo change keeps a hold that is due`() {
        val scheduler = ClickScheduler(sampleRate, listOf(ClickHold(5.0, 500.0)))
        repeat(5) { scheduler.next(config) } // clicks 0 to 4; click 4 at 96,000
        // 60 a minute from here: click 5 a click (48,000 frames) and the hold (24,000) after click 4.
        assertEquals(168_000L, scheduler.retime(config.copy(bpm = 60), notBefore = 100_000L))
    }

    @Test
    fun `the renderer's clicks wait for the hold`() {
        val renderer = MetronomeRenderer(sampleRate, holds = listOf(ClickHold(3.0, 250.0)))
        val block = FloatArray(4_800)
        val frames = mutableListOf<Long>()
        repeat(40) { frames += renderer.render(block, config).map { it.frame } }
        assertEquals(listOf(0L, 24_000L, 48_000L, 84_000L, 108_000L, 132_000L, 156_000L, 180_000L), frames.take(8))
    }
}
