// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.flute

import android.media.AudioTrack
import android.os.Process
import hr.bertlab.fluteassistant.audio.LowLatencyStream
import hr.bertlab.fluteassistant.audio.writeFully
import hr.bertlab.fluteassistant.core.log.Logger
import java.io.IOException
import kotlinx.coroutines.channels.Channel
import java.util.concurrent.atomic.AtomicBoolean

/** Where a [ToneStream] plays: a streaming track on a phone ([TrackToneOutput]), a counter in the tests. */
internal interface ToneOutput {
    val sampleRate: Int

    /** What the thread renders at a time. */
    val blockFrames: Int

    /** How much of its buffer the output uses now: what stands between a block and its sound. */
    val bufferFrames: Int

    /** The most its buffer can hold: what a closing stream plays out. */
    val capacityFrames: Int

    /** False when the system gave an output that cannot play. */
    val isInitialized: Boolean
    val underruns: Int

    fun play()

    /** Takes [count] samples of [block] from [offset], waiting for room: how many it took, or a negative error. */
    fun write(block: FloatArray, offset: Int, count: Int): Int

    /** Drops what is still queued and gives the output back. */
    fun close()
}

/** [ToneOutput] on a streaming [AudioTrack] ([LowLatencyStream]). */
internal class TrackToneOutput private constructor(private val stream: LowLatencyStream) : ToneOutput {
    override val sampleRate: Int get() = stream.sampleRate
    override val blockFrames: Int get() = stream.blockFrames
    override val bufferFrames: Int get() = stream.bufferFrames
    override val capacityFrames: Int get() = stream.capacityFrames
    override val isInitialized: Boolean get() = stream.isInitialized
    override val underruns: Int get() = stream.track.underrunCount

    override fun play() = stream.track.play()

    override fun write(block: FloatArray, offset: Int, count: Int): Int = stream.write(block, offset, count)

    override fun close() = stream.close()

    companion object {
        /**
         * For the thread that will write: its priority, URGENT_AUDIO, and then the track. Throws a [RuntimeException]
         * when the device refuses the format.
         */
        fun open(): ToneOutput {
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
            return TrackToneOutput(LowLatencyStream.open())
        }
    }
}

/**
 * The flute's voice on an output of its own, after the metronome's player: a dedicated thread renders small blocks with
 * [SustainedToneSynth] (the flute's files, [FluteSamples], all of whose notes it reads before its output opens, so
 * no note waits for a file) and writes them with blocking writes from [open] until [close], writing silence while
 * nothing sounds, so a note never waits for a track to open. What is asked of the voice reaches the thread through a
 * lock-free queue drained before every block ([send]), so the caller never waits for the sound. Media attributes, no
 * audio focus request: a metronome left running keeps ticking under it.
 *
 * On [close] the thread hushes what sounds and plays the output's buffer out before it gives the output back
 * ([ToneRenderLoop]), so closing fades rather than clicks; the caller never waits for that, and a new [open] meanwhile
 * (the child leaves the flute's tab and comes straight back; a turn of the phone does not close it) starts its own
 * output at once rather than waiting for the fade, with a queue of its own ([newQueue]), so the two overlap for a
 * fraction of a second and a note sent to the new one is the new one's. Every block is
 * written in full ([writeFully]), even through a route rebuild.
 *
 * With [steadyNotes] it reads the files' steady notes too, before its output opens, as it reads the files: for the
 * stream that plays those (the tuner's). The flute's own stream does not, so a steady note that cannot be read is
 * never the keys' trouble.
 *
 * With [idleCloseMs] nobody need close it: a stream that has had nothing to play for that long closes itself, and the
 * next note opens it again (the tuner's note and the notes game's: they come now and then, and an open output that
 * writes silence keeps the phone's audio awake).
 *
 * With a [piano] (the flute's stream, since 2026-12-08) a piano plays beside the flute ([PianoSynth], in
 * [ToneRenderLoop]): its files are read by [preparePiano] on a thread of their own, and until they are its keys are
 * silent. The flute never waits for them, and a piano that cannot be read leaves the flute as it is.
 *
 * Logs under [tag], its events named after [event]: `<event>.track_open` (rate, block, buffer and capacity frames: the
 * buffer is the part of the track's in use, `audio/BufferTuner`), `<event>.track_closed` (underruns, and the buffer
 * frames it ended with) and every failure as `<event>.error` (`load_failed` when the flute's notes cannot
 * be read, `piano_load_failed` when the piano's cannot, `track_uninitialised`, `write_failed`, `exception`).
 */
internal class ToneStream(
    private val logger: Logger,
    private val samples: FluteSamples,
    private val tag: String,
    private val event: String,
    private val threadName: String,
    private val idleCloseMs: Int? = null,
    private val steadyNotes: Boolean = false,
    private val piano: PianoSamples? = null,
    private val newQueue: () -> Channel<ToneCommand> = { Channel(Channel.UNLIMITED) },
    private val openOutput: () -> ToneOutput = TrackToneOutput::open,
) {
    // Guarded by synchronized(this). A thread is held here only while it is meant to run: close(),
    // a stream closing itself and the thread's own exit all clear it. What is asked of the voice is queued for the
    // thread held here and for no other: each has a queue of its own.
    private var thread: RenderThread? = null

    /** True from [open], or the first note, until [close] or until it closed itself. */
    val isOpen: Boolean
        @Synchronized get() = thread != null

    /**
     * Reads the flute's notes now, on a thread of its own, so that the first note need not wait for the files (some
     * tenths of a second on a phone, once for the app). It opens nothing. A file that cannot be read is told by the
     * note that then needs it (`load_failed`).
     */
    fun preload() {
        Thread({ val _ = runCatching { samples.loadAll(steadyNotes) } }, "$threadName-load").apply { isDaemon = true }.start()
    }

    /** Set by the first [preparePiano]: the piano's files are read once, or tried once. */
    private val pianoAsked = AtomicBoolean(false)

    /**
     * Reads the piano's files on a thread of its own, once for the app (some 5 MB): until then its keys are silent. Files
     * that cannot be read are told once (`piano_load_failed`) and not tried again; the flute plays on. It opens nothing.
     */
    fun preparePiano() {
        val samples = piano ?: return
        if (samples.isLoaded || !pianoAsked.compareAndSet(false, true)) return
        Thread({
            try {
                samples.load()
            } catch (e: Throwable) { // IOException, a file the reader cannot take, or no memory for 5 MB: never the app's end
                logger.w(tag, "$event.error", "reason" to "piano_load_failed", "message" to e.message, error = e)
            }
        }, "$threadName-piano").apply { isDaemon = true }.start()
    }

    /** Starts the output, silent; idempotent. */
    @Synchronized
    fun open() {
        if (thread != null) return
        thread = RenderThread(newQueue()).also { it.start() }
    }

    /**
     * Queues [command] for the render thread. One that starts a sound opens a closed stream first; one that ends a
     * sound is dropped there, where nothing sounds. Under the lock a stream closes itself under, so a note is never
     * left in a queue nobody reads.
     */
    @Synchronized
    fun send(command: ToneCommand) {
        if (command.starts) open()
        thread?.commands?.trySend(command) // no thread: an end of a sound where nothing sounds
    }

    /** Silences the voice and releases the output; idempotent. */
    @Synchronized
    fun close() {
        val current = thread ?: return
        current.running = false // the thread hushes what sounds, then exits; no join on the caller
        thread = null
    }

    /** A stream with nothing to play closes itself, unless something was asked of it meanwhile. */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Synchronized
    private fun closeIfIdle(idle: RenderThread) {
        if (thread !== idle || !idle.commands.isEmpty) return
        idle.running = false
        thread = null
    }

    /** Called by a render thread when it finishes for any reason, so a failed open is retried by the next note. */
    @Synchronized
    private fun onThreadExited(exited: RenderThread) {
        if (thread === exited) thread = null
    }

    /**
     * A render thread and what is asked of it, [commands]: its own, made as the stream opens, so a thread that is
     * closing never takes a note sent to the one opened after it. With one queue for the stream it could (until
     * 2026-12-02): it sees that it still runs, the stream is closed, opened and sent a note, and only then does it
     * reach for the queue, plays the note on the output it is closing and hushes it.
     */
    private inner class RenderThread(val commands: Channel<ToneCommand>) : Thread(threadName) {

        @Volatile
        var running = true

        init {
            isDaemon = true
        }

        override fun run() {
            var output: ToneOutput? = null
            try {
                samples.loadAll(steadyNotes) // read once for the app; a new thread finds them read
                output = openOutput() // may throw on unsupported formats
                val sampleRate = output.sampleRate
                if (!output.isInitialized) {
                    logger.w(tag, "$event.error", "reason" to "track_uninitialised", "rate" to sampleRate)
                    return
                }
                logger.d(
                    tag, "$event.track_open",
                    "rate" to sampleRate, "blockFrames" to output.blockFrames, "bufferFrames" to output.bufferFrames,
                    "capacityFrames" to output.capacityFrames,
                )

                // The silent tail is as long as the buffer can come to: it may have grown by the time the stream closes.
                val loop = ToneRenderLoop(
                    SustainedToneSynth(sampleRate, samples), commands, sampleRate, output.blockFrames, output.capacityFrames,
                    piano?.let { PianoSynth(sampleRate, it) },
                )

                output.play()
                while (loop.next(running)) {
                    val written = writeFully(loop.block, running = { running }) { block, offset, count ->
                        output.write(block, offset, count)
                    }
                    if (written < 0) {
                        logger.w(tag, "$event.error", "reason" to "write_failed", "code" to written)
                        break
                    }
                    if (written == 0) break // told to close while the route was being rebuilt
                    if (idleCloseMs != null && running && loop.idleMs >= idleCloseMs) closeIfIdle(this)
                }
            } catch (e: IOException) {
                logger.w(tag, "$event.error", "reason" to "load_failed", "message" to e.message, error = e)
            } catch (e: RuntimeException) {
                // UnsupportedOperationException / IllegalArgumentException from the builder,
                // IllegalStateException from play(): report and stop instead of killing the process.
                logger.w(tag, "$event.error", "reason" to "exception", "message" to e.message, error = e)
            } finally {
                output?.let {
                    logger.d(tag, "$event.track_closed", "underruns" to it.underruns, "bufferFrames" to it.bufferFrames)
                    it.close()
                }
                onThreadExited(this)
            }
        }
    }
}
