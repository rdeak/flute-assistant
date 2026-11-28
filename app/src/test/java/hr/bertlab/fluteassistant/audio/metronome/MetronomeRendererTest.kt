// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.metronome

import hr.bertlab.fluteassistant.domain.metronome.BeatStrength
import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class MetronomeRendererTest {

    private val sampleRate = 48_000
    private val block = 480 // divides one second of audio evenly

    /** Renders [totalFrames] in fixed blocks, returning all events and the concatenated audio. */
    private fun renderSeconds(config: MetronomeConfig, totalFrames: Int): Pair<List<ClickEvent>, FloatArray> {
        val renderer = MetronomeRenderer(sampleRate)
        val audio = FloatArray(totalFrames)
        val events = mutableListOf<ClickEvent>()
        val buffer = FloatArray(block)
        var pos = 0
        while (pos < totalFrames) {
            events += renderer.render(buffer, config)
            buffer.copyInto(audio, pos, 0, minOf(block, totalFrames - pos))
            pos += block
        }
        return events to audio
    }

    @Test
    fun `one second at 120 bpm contains two clicks`() {
        val (events, audio) = renderSeconds(MetronomeConfig(bpm = 120), sampleRate)
        assertEquals(listOf(0L, 24_000L), events.map { it.frame })
        assertEquals(listOf(BeatStrength.STRONG, BeatStrength.WEAK), events.map { it.strength })

        fun energy(from: Int, to: Int) = (from until to).sumOf { abs(audio[it]).toDouble() }
        assertTrue("accent should be audible", energy(0, 2_000) > 1.0)
        assertTrue("second beat should be audible", energy(24_000, 26_000) > 1.0)
        assertTrue("gap before second beat should be silent", energy(20_000, 23_900) == 0.0)
    }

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

    @Test
    fun `a tempo change moves the already scheduled click`() {
        val renderer = MetronomeRenderer(sampleRate)
        val buffer = FloatArray(block)
        val slow = MetronomeConfig(bpm = 60)   // beat every 48000 frames
        val fast = MetronomeConfig(bpm = 120)  // beat every 24000 frames
        val events = mutableListOf<ClickEvent>()
        events += renderer.render(buffer, slow)                 // click at 0; next pending at 48000
        repeat(sampleRate / block) { events += renderer.render(buffer, fast) }
        assertEquals(listOf(0L, 24_000L, 48_000L), events.take(3).map { it.frame })
    }

    @Test
    fun `the clicks keep the loudness the volume control left them at`() {
        // The accent is synthesised to a 0.9 peak and played at the fixed 0.8 gain; a plain beat at 0.7 of that.
        val (_, audio) = renderSeconds(MetronomeConfig(bpm = 120), sampleRate)
        assertEquals(0.72f, audio.take(24_000).maxOf { abs(it) }, 0.001f)
        assertEquals(0.504f, audio.drop(24_000).maxOf { abs(it) }, 0.001f)
    }

    @Test
    fun `a silent session renders silence and counts its clicks`() {
        // Listen to me's tick switched off (since 2026-11-27): the session runs and says its clicks, and nothing is heard.
        val config = MetronomeConfig(bpm = 120)
        val (heard, _) = renderSeconds(config, sampleRate)
        val renderer = MetronomeRenderer(sampleRate, audible = false)
        val buffer = FloatArray(block)
        val events = mutableListOf<ClickEvent>()
        repeat(sampleRate / block) {
            events += renderer.render(buffer, config)
            assertTrue("every sample is silence", buffer.all { it == 0f })
        }
        assertEquals(heard.map { it.frame }, events.map { it.frame })
    }

    /** Renders 2.5 s at 120 (clicks 0 to 4, one every 50 blocks) and says, block by block, whether anything is heard. */
    private fun heardByBlock(renderer: MetronomeRenderer): Pair<List<ClickEvent>, List<Boolean>> {
        val config = MetronomeConfig(bpm = 120)
        val buffer = FloatArray(block)
        val events = mutableListOf<ClickEvent>()
        val loud = mutableListOf<Boolean>()
        repeat(250) {
            events += renderer.render(buffer, config)
            loud += buffer.any { it != 0f }
        }
        return events to loud
    }

    @Test
    fun `told that two clicks sound, it sounds two and reports every click`() {
        // Play's count-in (since 2026-11-28): its ticks sound, the click on beat one and those after it do not.
        val (events, loud) = heardByBlock(MetronomeRenderer(sampleRate, sounding = 2))
        assertEquals("every click is reported", listOf(0L, 24_000L, 48_000L, 72_000L, 96_000L), events.map { it.frame })
        assertTrue("the first click sounds", loud[0])
        assertTrue("the second click sounds, from its start", loud[50])
        assertTrue("and rings out past its first block", loud[51])
        assertTrue("nothing is heard from the third click on", loud.drop(100).none { it })
    }

    @Test
    fun `with nothing said every click sounds`() {
        val (_, loud) = heardByBlock(MetronomeRenderer(sampleRate))
        assertTrue(loud[100])
        assertTrue(loud[150])
        assertTrue(loud[200])
    }
}
