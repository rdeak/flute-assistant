// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.tuner

import hr.bertlab.fluteassistant.audio.TONE_VOLUME
import hr.bertlab.fluteassistant.audio.flute.ToneOutput
import hr.bertlab.fluteassistant.audio.flute.appFluteSamples
import hr.bertlab.fluteassistant.audio.flute.levelMovesDb
import hr.bertlab.fluteassistant.domain.tuner.NoteMath
import hr.bertlab.fluteassistant.fakes.FakeLogger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/**
 * The player the tuner and the notes game are given, whole, over an output that keeps what it is written: what a
 * child hears when the tuner's window is tapped.
 */
class AudioTrackReferenceTonePlayerTest {

    /** Keeps what it is given, as fast as the stream renders it. */
    private class Output : ToneOutput {
        override val sampleRate = RATE
        override val blockFrames = 256
        override val bufferFrames = 1024
        override val capacityFrames = 1024
        override val isInitialised = true
        override val underruns = 0
        val closed = CountDownLatch(1)
        private val blocks = ArrayList<FloatArray>()

        override fun play() = Unit

        override fun write(block: FloatArray, offset: Int, count: Int): Int {
            blocks += block.copyOfRange(offset, offset + count)
            return count
        }

        override fun close() = closed.countDown()

        /** Everything written, once the output is closed. */
        fun played(): FloatArray {
            assertTrue("the stream closes itself", closed.await(20, TimeUnit.SECONDS))
            val all = FloatArray(blocks.sumOf { it.size })
            var at = 0
            for (block in blocks) {
                block.copyInto(all, at)
                at += block.size
            }
            return all
        }
    }

    private val logger = FakeLogger()
    private val outputs = CopyOnWriteArrayList<Output>()
    private val player = AudioTrackReferenceTonePlayer(logger, appFluteSamples) { Output().also(outputs::add) }

    /** The [index]th output the player's stream opened: a note opens one, on the stream's own thread. */
    private fun output(index: Int): Output {
        val until = System.nanoTime() + TimeUnit.SECONDS.toNanos(20)
        while (outputs.size <= index) {
            check(System.nanoTime() < until) { "output $index never opened" }
            Thread.sleep(2)
        }
        return outputs[index]
    }

    /**
     * The flute's own held note wavers, as its flutist played it (c1 by 3.4 dB four times a second), and the user heard
     * it at the tuner on 2026-12-01: "it does not produce steady c1". The tuner's note, and the notes game's, is the
     * flute's steady one: its pitch held, its level moving by 1 dB (held quite still it was "a boat siren").
     */
    @Test
    fun `its note is the flute's steady one`() {
        for ((index, note) in listOf(60 to TUNER_MS, 64 to TUNER_MS, 72 to NOTES_GAME_MS).withIndex()) {
            val (midi, ms) = note
            player.play(NoteMath.midiToFrequency(midi), durationMs = ms, volume = TONE_VOLUME)
            val played = output(index).played()
            val first = played.indexOfFirst { abs(it) > 0.01f }
            assertTrue("$midi sounded", first >= 0)
            val moves = played.copyOfRange(first, first + RATE * ms / 1000).levelMovesDb(RATE, 300, ms - 50)
            // Made to move by 1 dB, its overtones coming and going gently; frozen it would be under a quarter of one.
            assertTrue("$midi moves $moves dB while it is held", moves in 0.5..1.5)
        }
        assertEquals(3, outputs.size)
        assertTrue(logger.events("reference.error").isEmpty())
    }

    @Test
    fun `a note of no length opens nothing`() {
        player.play(440.0, durationMs = 0, volume = TONE_VOLUME)
        player.stop()
        Thread.sleep(50)
        assertTrue(outputs.isEmpty())
    }

    private companion object {
        const val RATE = 48_000

        /** `TunerViewModel.REFERENCE_TONE_MS` and `NotesViewModel.NOTE_MS`. */
        const val TUNER_MS = 2000
        const val NOTES_GAME_MS = 900
    }
}
