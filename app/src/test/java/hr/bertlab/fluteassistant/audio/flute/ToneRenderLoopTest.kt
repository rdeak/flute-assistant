// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.flute

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.abs

class ToneRenderLoopTest {

    private val sampleRate = 48_000
    private val commands = ConcurrentLinkedQueue<ToneCommand>()
    private val synth = SustainedToneSynth(sampleRate, appFluteSamples)
    private val loop = ToneRenderLoop(synth, commands, sampleRate, blockFrames = 256, bufferFrames = 1024)

    private fun run(running: Boolean, blocks: Int) = repeat(blocks) { assertTrue(loop.next(running)) }

    @Test
    fun `while running it applies the queued commands and renders`() {
        assertTrue(loop.next(running = true))
        assertTrue(loop.block.all { it == 0f })
        commands.add(ToneCommand.On(440.0, 0.5f))
        run(running = true, blocks = 20) // 107 ms: a1 has spoken
        assertTrue(commands.isEmpty())
        assertTrue(loop.block.any { abs(it) > 0.1f })
        commands.add(ToneCommand.Off)
        run(running = true, blocks = 40) // 213 ms: the note is down its release, its room rings
        assertTrue(!synth.isSilent)
        run(running = true, blocks = 400) // 2.1 s more, past the room
        assertTrue(synth.isSilent)
        assertTrue(loop.block.all { it == 0f })
    }

    /** Your turn's start: the microphone must not hear a note or the rooms that ring, so the loop passes a hush on. */
    @Test
    fun `a hush silences a note within 120 ms`() {
        commands.add(ToneCommand.On(440.0, 0.5f))
        run(running = true, blocks = 60)
        commands.add(ToneCommand.Off)
        commands.add(ToneCommand.On(660.0, 0.5f))
        run(running = true, blocks = 10) // a room under a held note
        commands.add(ToneCommand.Hush)
        run(running = true, blocks = sampleRate * SustainedToneSynth.HUSH_MS / 1000 / 256 + 1)
        assertTrue(commands.isEmpty())
        assertTrue(synth.isSilent)
        commands.add(ToneCommand.On(440.0, 0.5f)) // and the voice is there for the next key
        run(running = true, blocks = 20)
        assertTrue(loop.block.any { abs(it) > 0.1f })
    }

    /** The tuner's note and the notes game's: the length goes with the note, and the synth ends it. */
    @Test
    fun `the loop passes a note's length on`() {
        commands.add(ToneCommand.On(440.0, 0.5f, lengthMs = 200))
        run(running = true, blocks = 30) // 160 ms: it sounds
        assertTrue(loop.block.any { abs(it) > 0.1f })
        run(running = true, blocks = 60) // 320 ms more: it has let itself go, and its room rings
        assertTrue(!synth.isSilent)
        assertTrue(loop.block.all { abs(it) < 0.1f })
        run(running = true, blocks = 450) // 2.4 s more, past the room
        assertTrue(synth.isSilent)
    }

    /** The tuner's note and the notes game's are steady ones: that too goes with the note. */
    @Test
    fun `the loop passes on that a note is steady`() {
        fun played(steady: Boolean): FloatArray {
            val direct = SustainedToneSynth(sampleRate, appFluteSamples).apply { noteOn(440.0, 0.5f, lengthMs = 600, steady = steady) }
            return FloatArray(100 * 256).also(direct::render)
        }
        commands.add(ToneCommand.On(440.0, 0.5f, lengthMs = 600, steady = true))
        val out = FloatArray(100 * 256)
        repeat(100) {
            assertTrue(loop.next(running = true))
            loop.block.copyInto(out, it * 256)
        }
        assertTrue("the steady note", out.contentEquals(played(steady = true)))
        assertTrue("not the flute's own", !out.contentEquals(played(steady = false)))
    }

    /** What a stream that closes itself counts: silence in which nothing was asked for. */
    @Test
    fun `it counts how long nothing has sounded and nothing was asked for`() {
        run(running = true, blocks = 94)
        assertEquals(501L, loop.idleMs) // 94 blocks of 256 at 48 kHz
        commands.add(ToneCommand.Hush) // asked for, though nothing sounds
        run(running = true, blocks = 1)
        assertEquals(0L, loop.idleMs)
        commands.add(ToneCommand.On(440.0, 0.5f, lengthMs = 100))
        run(running = true, blocks = 94) // the note and some of its room
        assertEquals(0L, loop.idleMs)
        var blocks = 0
        while (!synth.isSilent) {
            run(running = true, blocks = 1)
            assertTrue("the room should end", ++blocks < 1000)
        }
        run(running = true, blocks = 94)
        assertTrue("${loop.idleMs} ms", loop.idleMs in 501L..507L) // from the block the room ended in
    }

    /** Rotation: this loop was closed with a note sounding while its successor already serves the keys. */
    @Test
    fun `a retired loop leaves the queue to its successor`() {
        commands.add(ToneCommand.On(440.0, 0.5f))
        run(running = true, blocks = 10)
        commands.add(ToneCommand.On(660.0, 0.5f)) // a press meant for the loop that replaced this one
        var blocks = 0
        while (loop.next(running = false)) assertTrue("the retired loop should end", ++blocks < 1000)
        assertEquals(listOf<ToneCommand>(ToneCommand.On(660.0, 0.5f)), commands.toList())
        assertTrue(synth.isSilent)
    }

    /** A closed loop does not wait for the rooms to ring out (a second and more): it hushes them. */
    @Test
    fun `a retired loop hushes a note and the rooms that ring`() {
        commands.add(ToneCommand.On(440.0, 0.5f))
        run(running = true, blocks = 60)
        commands.add(ToneCommand.Off)
        commands.add(ToneCommand.On(660.0, 0.5f))
        run(running = true, blocks = 10) // a room under a held note
        var blocks = 0
        while (loop.next(running = false)) blocks++
        val hushBlocks = sampleRate * SustainedToneSynth.HUSH_MS / 1000 / 256 + 1
        assertTrue("$blocks blocks", blocks <= hushBlocks + 1024 / 256 + 2)
        assertTrue(synth.isSilent)
    }

    /** The track's buffer still holds the end of the fade when the last sample is rendered; flushing it would click. */
    @Test
    fun `after the fade reaches silence it writes one track buffer of silence before it ends`() {
        commands.add(ToneCommand.On(440.0, 0.5f))
        run(running = true, blocks = 10)
        var silentBlocks = 0
        var blocks = 0
        while (true) {
            val wasSilent = synth.isSilent
            if (!loop.next(running = false)) break
            assertTrue("the retired loop should end", ++blocks < 1000)
            if (wasSilent) {
                assertTrue(loop.block.all { it == 0f })
                silentBlocks++
            }
        }
        assertEquals(1024 / 256 + 1, silentBlocks)
    }
}
