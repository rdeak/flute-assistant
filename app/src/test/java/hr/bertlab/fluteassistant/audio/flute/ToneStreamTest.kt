// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.flute

import hr.bertlab.fluteassistant.fakes.FakeLogger
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ChannelResult
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/**
 * The stream's own thread over an output that only counts what it is given, and takes it no faster than the test lets
 * it ([Gate]): the test says how much sound may pass before it acts, so nothing depends on how fast a thread runs,
 * and what was written is the same on every run. When the output opens and closes, and what it is given meanwhile.
 */
class ToneStreamTest {

    /**
     * How much sound the outputs may take. Closed at first: a stream that has been sent a note waits at its first
     * block. [allow] lets so much more through and returns when the stream has taken it and waits again; [open] lets
     * everything through.
     */
    private class Gate {
        private val frames = Semaphore(0)
        private var opened = false

        fun take(count: Int) = frames.acquire(count)

        fun allow(ms: Int) {
            frames.release(ms * RATE / 1000 / BLOCK * BLOCK)
            val until = System.nanoTime() + TimeUnit.SECONDS.toNanos(WAIT_S)
            while (frames.availablePermits() >= BLOCK || !frames.hasQueuedThreads()) {
                check(System.nanoTime() < until) { "the stream never took $ms ms" }
                Thread.sleep(1)
            }
        }

        fun open() {
            if (opened) return
            opened = true
            frames.release(Int.MAX_VALUE / 2)
        }
    }

    /** Counts what it is given: how much, how much of it was a note, and where the last sound was. */
    private class Output(private val gate: Gate, override val isInitialized: Boolean) : ToneOutput {
        override val sampleRate = RATE
        override val blockFrames = BLOCK
        override val bufferFrames = 4 * BLOCK
        override val capacityFrames = 4 * BLOCK
        override val underruns = 0
        val closed = CountDownLatch(1)

        @Volatile var playing = false
        @Volatile var frames = 0L
        @Volatile var loud = 0L
        @Volatile var lastSound = -1L

        override fun play() {
            playing = true
        }

        override fun write(block: FloatArray, offset: Int, count: Int): Int {
            gate.take(count)
            var heard = loud
            var last = lastSound
            for (i in 0 until count) {
                val level = abs(block[offset + i])
                if (level > 0.1f) heard++
                if (level > 0f) last = frames + i
            }
            loud = heard
            lastSound = last
            frames += count
            return count
        }

        override fun close() = closed.countDown()

        /** How long the silence it was given last is, in ms. */
        val silentMs: Long get() = (frames - 1 - lastSound) * 1000 / RATE

        /** How long it went on sounding after its frame [at], in ms. */
        fun soundedMsAfter(at: Long): Long = (lastSound - at) * 1000 / RATE
    }

    private val logger = FakeLogger()
    private val gate = Gate()
    private val outputs = CopyOnWriteArrayList<Output>()
    private var failures = 0
    private var stream: ToneStream? = null

    private fun stream(
        idleCloseMs: Int?,
        initialized: Boolean = true,
        samples: FluteSamples = appFluteSamples,
        steadyNotes: Boolean = false,
        newQueue: () -> Channel<ToneCommand> = { Channel(Channel.UNLIMITED) },
    ): ToneStream = ToneStream(
        logger, samples, "TEST", event = "reference", threadName = "ToneStreamTest", idleCloseMs = idleCloseMs, steadyNotes = steadyNotes,
        newQueue = newQueue,
    ) {
        if (failures > 0) {
            failures--
            throw IllegalStateException("no output")
        }
        Output(gate, initialized).also(outputs::add)
    }.also { stream = it }

    @After
    fun close() {
        stream?.close()
        gate.open()
    }

    private fun await(what: String, condition: () -> Boolean) {
        val until = System.nanoTime() + TimeUnit.SECONDS.toNanos(WAIT_S)
        while (!condition()) {
            check(System.nanoTime() < until) { "never: $what" }
            Thread.sleep(2)
        }
    }

    /** The [index]th output the stream opened, once it has given it back. */
    private fun closedOutput(index: Int): Output {
        await("output $index opens") { outputs.size > index }
        assertTrue("output $index closes", outputs[index].closed.await(WAIT_S, TimeUnit.SECONDS))
        return outputs[index]
    }

    /** The tuner's note and the notes game's: nobody opens or closes their stream. */
    @Test
    fun `a note opens a closed stream, rings out, and the stream closes itself`() {
        val stream = stream(idleCloseMs = 2000)
        assertFalse(stream.isOpen)
        stream.send(ToneCommand.On(440.0, 0.5f, lengthMs = 300))
        assertTrue(stream.isOpen)

        gate.open()
        val output = closedOutput(0)
        await("the stream knows it is closed") { !stream.isOpen }
        assertTrue(output.playing)
        assertTrue("the note sounded", output.loud > RATE / 10)
        val soundedMs = output.lastSound * 1000 / RATE
        assertTrue("the note and its room: $soundedMs ms", soundedMs in 1300L..2500L)
        // Two seconds with nothing to play, and the buffer of silence a closing stream writes (27 ms).
        assertTrue("silent ${output.silentMs} ms before it closed", output.silentMs in 2000L..2060L)
        assertEquals(1, logger.events("reference.track_open").size)
        assertEquals(1, logger.events("reference.track_closed").size)
        assertTrue(logger.events("reference.error").isEmpty())
    }

    @Test
    fun `a note after it closed itself opens it again`() {
        val stream = stream(idleCloseMs = 2000)
        gate.open()
        stream.send(ToneCommand.On(440.0, 0.5f, lengthMs = 300))
        closedOutput(0)
        await("the stream knows it is closed") { !stream.isOpen }

        stream.send(ToneCommand.On(660.0, 0.5f, lengthMs = 300))
        val second = closedOutput(1)
        assertTrue("the second note sounded", second.loud > RATE / 10)
        assertEquals(2, outputs.size)
    }

    /** A note asked for while the last one's room rings is played on the same output, and the two seconds start again. */
    @Test
    fun `a note while it is open is played on the same output`() {
        val stream = stream(idleCloseMs = 2000)
        stream.send(ToneCommand.On(440.0, 0.5f, lengthMs = 300))
        gate.allow(1000) // the first note is over, and its room rings
        val output = outputs.single()
        val first = output.loud
        assertTrue("the first note sounded", first > RATE / 10)
        stream.send(ToneCommand.On(660.0, 0.5f, lengthMs = 300))
        gate.open()

        assertTrue(closedOutput(0) === output)
        assertEquals(1, outputs.size)
        assertTrue("the second note sounded", output.loud - first > RATE / 10)
        assertTrue("silent ${output.silentMs} ms before it closed", output.silentMs in 2000L..2060L)
    }

    /** The flute tab's: open while the tab shows, however long nothing is played. */
    @Test
    fun `a stream that does not close itself stays open until it is closed, and closing hushes it`() {
        val stream = stream(idleCloseMs = null)
        stream.open()
        gate.allow(10_000) // ten seconds of silence
        val output = outputs.single()
        assertTrue(stream.isOpen)
        assertEquals(1L, output.closed.count)
        assertEquals(-1L, output.lastSound)

        stream.send(ToneCommand.On(440.0, 0.5f)) // held
        gate.allow(1000)
        assertTrue("the note sounds", output.loud > RATE / 2)
        val at = output.frames
        stream.close()
        assertFalse(stream.isOpen)
        gate.open()
        assertTrue(output.closed.await(WAIT_S, TimeUnit.SECONDS))
        // The block it waited with, and then the hush (120 ms): a note cut where it stood would end with that block.
        val fadedMs = output.soundedMsAfter(at)
        assertTrue("the note faded for $fadedMs ms", fadedMs in 100L..130L)
        assertTrue("it ends on a buffer of silence: ${output.silentMs} ms", output.silentMs >= 4 * BLOCK * 1000L / RATE)
    }

    /** A note off or a hush is for what sounds: on a closed stream there is nothing, and no output opens for it. */
    @Test
    fun `a note off or a hush never opens a closed stream`() {
        val stream = stream(idleCloseMs = 2000)
        stream.send(ToneCommand.Off)
        stream.send(ToneCommand.Hush)
        assertFalse(stream.isOpen)
        assertTrue(outputs.isEmpty())
    }

    @Test
    fun `a hush silences the note and the stream closes itself two seconds on`() {
        val stream = stream(idleCloseMs = 2000)
        stream.send(ToneCommand.On(440.0, 0.5f)) // held: it would sound for ever
        gate.allow(1000)
        val at = outputs.single().frames
        stream.send(ToneCommand.Hush)
        gate.open()

        val output = closedOutput(0)
        val fadedMs = output.soundedMsAfter(at)
        assertTrue("the note faded for $fadedMs ms", fadedMs in 100L..130L)
        assertTrue("silent ${output.silentMs} ms before it closed", output.silentMs in 2000L..2060L)
    }

    @Test
    fun `an output that will not open is reported, and the next note tries again`() {
        failures = 1
        val stream = stream(idleCloseMs = 2000)
        gate.open()
        stream.send(ToneCommand.On(440.0, 0.5f, lengthMs = 300))
        await("the failed stream is closed") { !stream.isOpen }
        assertEquals("exception", logger.events("reference.error").single()["reason"])
        assertTrue(outputs.isEmpty())

        stream.send(ToneCommand.On(440.0, 0.5f, lengthMs = 300))
        assertTrue("the note sounded", closedOutput(0).loud > RATE / 10)
    }

    @Test
    fun `an output that cannot play is reported and given back`() {
        val stream = stream(idleCloseMs = 2000, initialized = false)
        stream.send(ToneCommand.On(440.0, 0.5f, lengthMs = 300))
        val output = closedOutput(0)
        await("the failed stream is closed") { !stream.isOpen }
        assertEquals("track_uninitialised", logger.events("reference.error").single()["reason"])
        assertFalse(output.playing)
        assertEquals(0L, output.frames)
    }

    /** The tuner's player reads the notes when it is made, so its first note waits only for its track. */
    @Test
    fun `preloading reads every note the stream plays, once, and opens nothing`() {
        fun reading(read: MutableList<String>) = FluteSamples { name ->
            read += name
            File("src/main/assets/${FluteSamples.FOLDER}", name).inputStream()
        }
        // The tuner's: the files, their steady notes and the list.
        val steady = CopyOnWriteArrayList<String>()
        val stream = stream(idleCloseMs = 2000, samples = reading(steady), steadyNotes = true)
        stream.preload()
        await("the thirteen files, their steady notes and their list are read") { steady.size >= 27 }
        assertEquals("each once", 27, steady.toSet().size)
        assertEquals(13, steady.count { it.endsWith("-steady.wav") })
        assertEquals(1, steady.count { it == "notes.txt" })
        assertFalse(stream.isOpen)
        assertTrue(outputs.isEmpty())

        // The flute's: no steady note, which it never plays.
        val flute = CopyOnWriteArrayList<String>()
        val keys = ToneStream(logger, reading(flute), "TEST", event = "tone", threadName = "ToneStreamTest-keys") { Output(gate, true) }
        keys.preload()
        await("the thirteen files and their list are read") { flute.size >= 14 }
        Thread.sleep(50) // were it to read on, it would have by now
        assertEquals("each once, and no steady note", 14, flute.toSet().size)
        assertEquals(14, flute.size)
        assertTrue(flute.none { it.endsWith("-steady.wav") })
    }

    /** The flute's keys play the flute's own notes only: a steady note that cannot be read is the tuner's trouble, not theirs. */
    @Test
    fun `a stream of the flute's own notes plays though a steady note cannot be read`() {
        val noSteady = FluteSamples { name ->
            if (name.endsWith("-steady.wav")) throw java.io.FileNotFoundException(name)
            File("src/main/assets/${FluteSamples.FOLDER}", name).inputStream()
        }
        gate.open()
        val keys = stream(idleCloseMs = 2000, samples = noSteady)
        keys.send(ToneCommand.On(440.0, 0.5f, lengthMs = 300))
        assertTrue("the note sounded", closedOutput(0).loud > RATE / 10)
        assertTrue(logger.events("reference.error").isEmpty())

        val tuner = stream(idleCloseMs = 2000, samples = noSteady, steadyNotes = true)
        tuner.send(ToneCommand.On(440.0, 0.5f, lengthMs = 300, steady = true))
        await("the stream that could not read its notes is closed") { !tuner.isOpen }
        assertEquals("load_failed", logger.events("reference.error").single()["reason"])
        assertEquals(1, outputs.size)
    }

    /**
     * A queue whose first reader stops as it reaches for it, until [resume]: where a render thread stands between seeing
     * that it still runs and taking what is queued.
     */
    private class HeldChannel(
        private val delegate: Channel<ToneCommand> = Channel(Channel.UNLIMITED)
    ) : Channel<ToneCommand> by delegate {
        val reached = CountDownLatch(1)
        val resume = CountDownLatch(1)

        override fun tryReceive(): ChannelResult<ToneCommand> {
            if (reached.count > 0) {
                reached.countDown()
                resume.await(WAIT_S, TimeUnit.SECONDS)
            }
            return delegate.tryReceive()
        }
    }

    // The child leaves the flute's tab and comes straight back with a key pressed. The thread that is closing had seen,
    // a moment before, that it still ran, and was reaching for its queue: with one queue for the stream it took the new
    // note there, played it on the output it was closing and hushed it, and the new thread never saw it (the review of
    // 2026-12-02: a blip instead of the held note). Each thread has its own queue now, made as it opens.
    @Test
    fun `a note sent to a stream opened again is not taken by the thread that is closing`() {
        val held = HeldChannel()
        val queues = ArrayDeque<Channel<ToneCommand>>(listOf(held))
        val stream = stream(idleCloseMs = null, newQueue = { queues.removeFirstOrNull() ?: Channel(Channel.UNLIMITED) })
        stream.open()
        assertTrue("the first thread reaches for its queue", held.reached.await(WAIT_S, TimeUnit.SECONDS))

        stream.close()
        stream.open()
        stream.send(ToneCommand.On(440.0, 0.5f))
        held.resume.countDown()
        gate.open()

        assertEquals("the note never sounds on the output that was closing", 0L, closedOutput(0).loud)
        await("the note sounds on the stream it was sent to") { outputs.size == 2 && outputs[1].loud > RATE / 10 }
    }

    private companion object {
        const val RATE = 48_000
        const val BLOCK = 256
        const val WAIT_S = 20L
    }

    /** The flute's stream with a piano whose files cannot be read (since 2026-12-08): the flute plays, one line says why. */
    @Test
    fun `a piano whose files cannot be read leaves the flute sounding`() {
        val broken = PianoSamples { throw IOException("no piano") }
        val stream = ToneStream(logger, appFluteSamples, "TEST", event = "tone", threadName = "ToneStreamTest", piano = broken) {
            Output(gate, isInitialized = true).also(outputs::add)
        }.also { stream = it }
        stream.preparePiano()
        await("the piano's files tried") { logger.events("tone.error").isNotEmpty() }
        stream.preparePiano() // a tune with a piano on the stage again: not tried again
        stream.send(ToneCommand.Together(listOf(ToneCommand.On(440.0, 0.5f), ToneCommand.PianoOn(60))))
        gate.allow(200)
        assertTrue(outputs.single().loud > 0)
        assertEquals("piano_load_failed", logger.events("tone.error").single()["reason"])
    }

    /** The final review of 2026-12-09: an Error while reading the piano (out of memory on a small phone) is told, not the app's end. */
    @Test
    fun `a piano that runs out of memory while it loads is told once and ends nothing`() {
        val starved = PianoSamples { throw OutOfMemoryError("no room for the piano") }
        val stream = ToneStream(logger, appFluteSamples, "TEST", event = "tone", threadName = "ToneStreamTest", piano = starved) {
            Output(gate, isInitialized = true).also(outputs::add)
        }.also { stream = it }
        stream.preparePiano()
        await("the piano's files tried") { logger.events("tone.error").isNotEmpty() }
        assertEquals("piano_load_failed", logger.events("tone.error").single()["reason"])
    }
}
