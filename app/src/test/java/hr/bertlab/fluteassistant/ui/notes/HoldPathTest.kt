// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import hr.bertlab.fluteassistant.audio.metronome.ClickSynth
import hr.bertlab.fluteassistant.audio.metronome.ClickVariant
import hr.bertlab.fluteassistant.domain.notes.HoldFrames.game
import hr.bertlab.fluteassistant.domain.notes.HoldGame
import hr.bertlab.fluteassistant.domain.notes.HoldLine
import hr.bertlab.fluteassistant.domain.notes.HoldPhase
import hr.bertlab.fluteassistant.domain.notes.HoldState
import hr.bertlab.fluteassistant.ui.flute.FluteSound
import hr.bertlab.fluteassistant.ui.flute.ListenPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Hold from sound (2026-11-28): synthetic flute in a room ([FluteSound.held]), framed as the engine frames it and run
 * through the real detector ([ListenPath.frames]), heard by the [HoldGame] the app runs. The note starts 500 ms in.
 */
class HoldPathTest {

    private val rate = FluteSound.RATE

    /** Every state of [game] hearing [samples] as the phone would. */
    private fun hear(game: HoldGame, samples: FloatArray): List<HoldState> =
        ListenPath.frames(samples, rate).frames.map { game.onFrame(it) }

    /** The note's level as the clicks are mixed against: the 99th percentile of |sample| while it sounds, 4.4 s from 500 ms. */
    private fun level(samples: FloatArray): Float =
        (500 * rate / 1000 until (500 + 4400) * rate / 1000).map { abs(samples[it]) }.sorted().let { it[((it.size - 1) * 0.99).toInt()] }

    @Test
    fun `a four-beat G with breath noise flies`() {
        val sound = FluteSound.render(FluteSound.held(67, 4400, floorDb = -25.0))
        val states = hear(game(67, beats = 4), sound)
        assertTrue(states.any { it.phase == HoldPhase.FLOWN })
    }

    @Test
    fun `the metronome's click on every beat neither ends the note nor pushes it`() {
        val sound = FluteSound.render(FluteSound.held(67, 4400, floorDb = -25.0))
        val click = ClickSynth.render(ClickVariant.BEAT, rate)
        val level = level(sound)
        for (beat in 0..4) FluteSound.mixClick(sound, click, (500 + beat * 1000) * rate / 1000, level)
        val states = hear(game(67, beats = 4), sound)
        val flown = states.first { it.phase == HoldPhase.FLOWN }
        assertEquals(0.0, flown.pushedMs, 0.0)
        assertTrue(states.none { it.phase == HoldPhase.DROPPED })
    }

    @Test
    fun `a note that stops after three beats of four drops`() {
        // The clock starts when the phone is sure of the note, a little after she began: three beats and a little more.
        val states = hear(game(67, beats = 4), FluteSound.render(FluteSound.held(67, 3300)))
        val dropped = states.last()
        assertEquals(HoldPhase.DROPPED, dropped.phase)
        assertEquals(3, dropped.reached)
        assertEquals(HoldLine.TOO_SHORT, dropped.line)
    }

    @Test
    fun `a note that fades over its last half second says out of air`() {
        val states = hear(game(67, beats = 4), FluteSound.render(FluteSound.held(67, 2500, fadeDb = 12.0, fadeMs = 500)))
        val dropped = states.last()
        assertEquals(HoldPhase.DROPPED, dropped.phase)
        assertEquals(HoldLine.OUT_OF_AIR, dropped.line)
    }

    @Test
    fun `a swell of 6 dB that goes 10 cents sharp is pushed`() {
        val sound = FluteSound.held(67, 4400, swellDb = 6.0, swellCents = 10.0, swellAtMs = 1500)
        val states = hear(game(67, beats = 4), FluteSound.render(sound))
        assertTrue(states.any { it.pushed && it.line == HoldLine.GENTLER_AIR })
        assertTrue(states.any { it.phase == HoldPhase.FLOWN })
    }

    @Test
    fun `a steady note is never pushed`() {
        val states = hear(game(67, beats = 4), FluteSound.render(FluteSound.held(67, 4400)))
        assertTrue(states.none { it.pushed })
    }

    @Test
    fun `a voice talking grows nothing`() {
        val states = hear(game(67, beats = 4), glidingVoice(rate))
        assertTrue(states.none { it.phase == HoldPhase.GROWING })
        assertEquals(HoldPhase.WAITING, states.last().phase)
        assertEquals(0.0, states.last().heldMs, 0.0)
    }

}
