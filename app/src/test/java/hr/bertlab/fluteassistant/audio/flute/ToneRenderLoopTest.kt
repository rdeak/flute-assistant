// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.flute

import hr.bertlab.fluteassistant.domain.perform.PlayAsk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlinx.coroutines.channels.Channel
import kotlin.math.abs

class ToneRenderLoopTest {

    private val sampleRate = 48_000
    private val commands = Channel<ToneCommand>(Channel.UNLIMITED)
    private val synth = SustainedToneSynth(sampleRate, appFluteSamples)
    private val loop = ToneRenderLoop(synth, commands, sampleRate, blockFrames = 256, bufferFrames = 1024)

    private fun run(running: Boolean, blocks: Int) = repeat(blocks) { assertTrue(loop.next(running)) }

    @Test
    fun `while running it applies the queued commands and renders`() {
        assertTrue(loop.next(running = true))
        assertTrue(loop.block.all { it == 0f })
        commands.trySend(ToneCommand.On(440.0, 0.5f))
        run(running = true, blocks = 20) // 107 ms: a1 has spoken
        assertTrue(commands.isEmpty)
        assertTrue(loop.block.any { abs(it) > 0.1f })
        commands.trySend(ToneCommand.Off)
        run(running = true, blocks = 40) // 213 ms: the note is down its release, its room rings
        assertTrue(!synth.isSilent)
        run(running = true, blocks = 400) // 2.1 s more, past the room
        assertTrue(synth.isSilent)
        assertTrue(loop.block.all { it == 0f })
    }

    /** Your turn's start: the microphone must not hear a note or the rooms that ring, so the loop passes a hush on. */
    @Test
    fun `a hush silences a note within 120 ms`() {
        commands.trySend(ToneCommand.On(440.0, 0.5f))
        run(running = true, blocks = 60)
        commands.trySend(ToneCommand.Off)
        commands.trySend(ToneCommand.On(660.0, 0.5f))
        run(running = true, blocks = 10) // a room under a held note
        commands.trySend(ToneCommand.Hush)
        run(running = true, blocks = sampleRate * SustainedToneSynth.HUSH_MS / 1000 / 256 + 1)
        assertTrue(commands.isEmpty)
        assertTrue(synth.isSilent)
        commands.trySend(ToneCommand.On(440.0, 0.5f)) // and the voice is there for the next key
        run(running = true, blocks = 20)
        assertTrue(loop.block.any { abs(it) > 0.1f })
    }

    /** The tuner's note and the notes game's: the length goes with the note, and the synth ends it. */
    @Test
    fun `the loop passes a note's length on`() {
        commands.trySend(ToneCommand.On(440.0, 0.5f, lengthMs = 200))
        run(running = true, blocks = 30) // 160 ms: it sounds
        assertTrue(loop.block.any { abs(it) > 0.1f })
        run(running = true, blocks = 60) // 320 ms more: it has let itself go, and its room rings
        assertTrue(!synth.isSilent)
        assertTrue(loop.block.all { abs(it) < 0.1f })
        run(running = true, blocks = 450) // 2.4 s more, past the room
        assertTrue(synth.isSilent)
    }

    /** Play's one-note hairpin: a note's swell, struck or glided to, goes with it (since 2026-12-10). */
    @Test
    fun `the loop passes a swell on`() {
        fun direct(play: SustainedToneSynth.() -> Unit): FloatArray {
            val synth = SustainedToneSynth(sampleRate, appFluteSamples).apply(play)
            return FloatArray(100 * 256).also(synth::render)
        }
        fun looped(command: ToneCommand): FloatArray {
            commands.trySend(command)
            val out = FloatArray(100 * 256)
            repeat(100) {
                assertTrue(loop.next(running = true))
                loop.block.copyInto(out, it * 256)
            }
            return out
        }
        val struck = looped(ToneCommand.On(440.0, 0.2f, swellTo = 0.5f, swellMs = 400))
        assertTrue("struck", struck.contentEquals(direct { noteOn(440.0, 0.2f, swellTo = 0.5f, swellMs = 400) }))
        assertTrue("not without it", !struck.contentEquals(direct { noteOn(440.0, 0.2f) }))
        commands.trySend(ToneCommand.Off)
        repeat(1000) { loop.next(running = true) } // its room rings out
        val glided = looped(ToneCommand.Glide(440.0, 0.2f, swellTo = 0.5f, swellMs = 400))
        assertTrue("glided with nothing held", glided.contentEquals(direct { glide(440.0, 0.2f, swellTo = 0.5f, swellMs = 400) }))
    }

    /** The tuner's note and the notes game's are steady ones: that too goes with the note. */
    @Test
    fun `the loop passes on that a note is steady`() {
        fun played(steady: Boolean): FloatArray {
            val direct = SustainedToneSynth(sampleRate, appFluteSamples).apply { noteOn(440.0, 0.5f, lengthMs = 600, steady = steady) }
            return FloatArray(100 * 256).also(direct::render)
        }
        commands.trySend(ToneCommand.On(440.0, 0.5f, lengthMs = 600, steady = true))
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
        commands.trySend(ToneCommand.Hush) // asked for, though nothing sounds
        run(running = true, blocks = 1)
        assertEquals(0L, loop.idleMs)
        commands.trySend(ToneCommand.On(440.0, 0.5f, lengthMs = 100))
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
        commands.trySend(ToneCommand.On(440.0, 0.5f))
        run(running = true, blocks = 10)
        commands.trySend(ToneCommand.On(660.0, 0.5f)) // a press meant for the loop that replaced this one
        var blocks = 0
        while (loop.next(running = false)) assertTrue("the retired loop should end", ++blocks < 1000)
        assertEquals(ToneCommand.On(660.0, 0.5f), commands.tryReceive().getOrNull())
        assertTrue(commands.isEmpty)
        assertTrue(synth.isSilent)
    }

    /** A closed loop does not wait for the rooms to ring out (a second and more): it hushes them. */
    @Test
    fun `a retired loop hushes a note and the rooms that ring`() {
        commands.trySend(ToneCommand.On(440.0, 0.5f))
        run(running = true, blocks = 60)
        commands.trySend(ToneCommand.Off)
        commands.trySend(ToneCommand.On(660.0, 0.5f))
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
        commands.trySend(ToneCommand.On(440.0, 0.5f))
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

    // The flute's stream with a piano (since 2026-12-08): what Play asks for at one moment comes as one command.

    private val duetCommands = Channel<ToneCommand>(Channel.UNLIMITED)
    private val duetFlute = SustainedToneSynth(sampleRate, appFluteSamples)
    private val piano = PianoSynth(sampleRate, appPianoSamples)
    private val duet = ToneRenderLoop(duetFlute, duetCommands, sampleRate, blockFrames = 256, bufferFrames = 1024, piano = piano)

    /** [blocks] blocks of [loop], with [asks] queued before the block of the same index (one moment each). */
    private fun played(loop: ToneRenderLoop, queue: Channel<ToneCommand>, blocks: Int, asks: Map<Int, List<PlayAsk>>): FloatArray {
        val out = FloatArray(blocks * 256)
        for (b in 0 until blocks) {
            asks[b]?.let { queue.trySend(ToneCommand.of(it, 0.5f)) }
            assertTrue(loop.next(running = true))
            loop.block.copyInto(out, b * 256)
        }
        return out
    }

    /** What the flute alone plays: a loop with no piano, asked the flute's part of [asks]. */
    private fun fluteAlone(blocks: Int, asks: Map<Int, List<PlayAsk>>): FloatArray {
        val queue = Channel<ToneCommand>(Channel.UNLIMITED)
        val alone = ToneRenderLoop(SustainedToneSynth(sampleRate, appFluteSamples), queue, sampleRate, blockFrames = 256, bufferFrames = 1024)
        return played(alone, queue, blocks, asks.mapValues { (_, it) -> it.filter { ask -> ask !is PlayAsk.PianoOn && ask !is PlayAsk.PianoOff } })
    }

    @Test
    fun `a flute and a piano note asked together start in the same block`() {
        val asks = mapOf(0 to listOf(PlayAsk.FluteOn(69), PlayAsk.PianoOn(60)))
        val both = played(duet, duetCommands, 1, asks)
        assertTrue(duetCommands.isEmpty)
        assertFalse(duetFlute.isSilent)
        assertFalse(piano.isSilent)
        assertFalse("the piano is in the first block", both.contentEquals(fluteAlone(1, asks)))
    }

    @Test
    fun `with no piano note the block is the flute's, bit for bit`() {
        val flute = mapOf(0 to listOf(PlayAsk.FluteOn(69)), 120 to listOf(PlayAsk.FluteGlide(72)), 200 to listOf(PlayAsk.FluteOff))
        assertTrue(played(duet, duetCommands, 300, flute).contentEquals(fluteAlone(300, flute)))
        // And once a piano note has rung out, the flute's again.
        val withPiano = mapOf(0 to listOf(PlayAsk.FluteOn(69), PlayAsk.PianoOn(72)), 10 to listOf(PlayAsk.PianoOff(72)))
        val queue = Channel<ToneCommand>(Channel.UNLIMITED)
        val loop = ToneRenderLoop(SustainedToneSynth(sampleRate, appFluteSamples), queue, sampleRate, 256, 1024, piano = PianoSynth(sampleRate, appPianoSamples))
        val both = played(loop, queue, 200, withPiano)
        val alone = fluteAlone(200, withPiano)
        val rungOut = 10 * 256 + sampleRate * 300 / 1000 // the key let go, and 300 ms
        assertFalse(both.copyOfRange(0, rungOut).contentEquals(alone.copyOfRange(0, rungOut)))
        assertTrue(both.copyOfRange(rungOut, both.size).contentEquals(alone.copyOfRange(rungOut, alone.size)))
    }

    @Test
    fun `a piano not loaded yet is silent and the flute sounds`() {
        val unread = PianoSynth(sampleRate, PianoSamples { error("not read yet") })
        val queue = Channel<ToneCommand>(Channel.UNLIMITED)
        val loop = ToneRenderLoop(SustainedToneSynth(sampleRate, appFluteSamples), queue, sampleRate, 256, 1024, piano = unread)
        val asks = mapOf(0 to listOf(PlayAsk.FluteOn(69), PlayAsk.PianoOn(60), PlayAsk.PianoOn(64)))
        val out = played(loop, queue, 40, asks)
        assertTrue(unread.isSilent)
        assertTrue(out.any { abs(it) > 0.1f })
        assertTrue(out.contentEquals(fluteAlone(40, asks)))
    }

    @Test
    fun `hush silences a held chord`() {
        played(duet, duetCommands, 20, mapOf(0 to listOf(PlayAsk.PianoOn(60), PlayAsk.PianoOn(64), PlayAsk.PianoOn(67))))
        assertTrue(duet.block.any { abs(it) > 0.01f })
        duetCommands.trySend(ToneCommand.Hush)
        repeat(sampleRate * SustainedToneSynth.HUSH_MS / 1000 / 256 + 1) { assertTrue(duet.next(running = true)) }
        assertTrue(piano.isSilent) // within the hush's time; its last block holds the fade's end
        assertTrue(duet.next(running = true))
        assertTrue(duet.block.all { it == 0f })
    }

    @Test
    fun `a closing stream fades a held chord out`() {
        played(duet, duetCommands, 10, mapOf(0 to listOf(PlayAsk.FluteOn(69), PlayAsk.PianoOn(48), PlayAsk.PianoOn(55), PlayAsk.PianoOn(64))))
        var blocks = 0
        while (duet.next(running = false)) assertTrue("the retired loop should end", ++blocks < 1000)
        val hushBlocks = sampleRate * SustainedToneSynth.HUSH_MS / 1000 / 256 + 1
        assertTrue("$blocks blocks", blocks <= hushBlocks + 1024 / 256 + 2)
        assertTrue(piano.isSilent)
        assertTrue(duetFlute.isSilent)
    }

    @Test
    fun `an idle stream does not close under a ringing piano`() {
        played(duet, duetCommands, 94, mapOf(0 to listOf(PlayAsk.PianoOn(48))))
        assertEquals(0L, duet.idleMs)
        duetCommands.trySend(ToneCommand.of(listOf(PlayAsk.PianoOff(48)), 0.5f))
        var blocks = 0
        while (!piano.isSilent) {
            assertTrue(duet.next(running = true))
            assertTrue("the key should die away", ++blocks < 1000)
        }
        repeat(94) { assertTrue(duet.next(running = true)) }
        assertTrue("${duet.idleMs} ms", duet.idleMs in 501L..507L)
    }

    @Test
    fun `asks become the voice's commands, in order`() {
        assertEquals(
            ToneCommand.Together(
                listOf(
                    ToneCommand.Off,
                    ToneCommand.PianoOff(60),
                    ToneCommand.On(440.0, 0.5f),
                    ToneCommand.Glide(440.0, 0.5f),
                    ToneCommand.PianoOn(64),
                ),
            ),
            ToneCommand.of(
                listOf(PlayAsk.FluteOff, PlayAsk.PianoOff(60), PlayAsk.FluteOn(69), PlayAsk.FluteGlide(69), PlayAsk.PianoOn(64)),
                0.5f,
            ),
        )
    }
}
