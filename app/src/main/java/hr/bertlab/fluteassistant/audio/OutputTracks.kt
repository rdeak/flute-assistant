// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import kotlin.math.max

/**
 * What every sound the app plays is to the system: media, so the OS routes it to the speaker or to
 * wired or Bluetooth headphones and the phone's media volume sets its loudness.
 */
internal fun mediaPlaybackAttributes(): AudioAttributes = AudioAttributes.Builder()
    .setUsage(AudioAttributes.USAGE_MEDIA)
    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
    .build()

/** Mono float PCM, the one format the app plays. */
internal fun monoFloatFormat(sampleRate: Int): AudioFormat = AudioFormat.Builder()
    .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
    .setSampleRate(sampleRate)
    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
    .build()

/** The device's own output rate, so the mixer does not resample; 48 kHz when the system does not say. */
internal fun nativeOutputSampleRate(): Int =
    AudioTrack.getNativeOutputSampleRate(AudioManager.STREAM_MUSIC).takeIf { it > 0 } ?: DEFAULT_SAMPLE_RATE

/**
 * A streaming [AudioTrack] for a render thread that writes small blocks with blocking writes: the
 * native rate, float PCM and PERFORMANCE_MODE_LOW_LATENCY (API 26+) for the fast mixer path.
 * [blockFrames] is what the thread renders at a time. The track's buffer is asked for at twice the
 * minimum and [capacityFrames] is the size it then has (the track's own figure, which may be more
 * than was asked). What is rendered is heard once everything queued before it has played, and with
 * blocking writes that is the whole of the buffer in use, however small the block: so the stream
 * uses a part of it, [bufferFrames], three blocks at first and a block more whenever the track ran
 * dry ([BufferTuner], since 2026-12-02; all of it before, 160 ms on the phone the app is tested on,
 * `metronome.track_open` there: 7680 frames at 48 kHz). The render thread writes through [write].
 */
internal class LowLatencyStream private constructor(
    val track: AudioTrack,
    val sampleRate: Int,
    val blockFrames: Int,
    /** The track's whole buffer: the most [bufferFrames] can come to. */
    val capacityFrames: Int,
) {
    /** False when the system gave a track that cannot play: [close] it and give up. */
    val isInitialized: Boolean get() = track.state == AudioTrack.STATE_INITIALIZED

    private val tuner = BufferTuner(blockFrames, capacityFrames)

    /** How much of the track's buffer is in use: what stands between a block rendered and its sound. */
    var bufferFrames: Int = capacityFrames
        private set

    init {
        use(tuner.startFrames(learnedFrames))
    }

    /**
     * Takes [count] samples of [block] from [offset], waiting for room: how many it took, or a negative error. A track
     * that ran dry since the block before gets a block more of its buffer, and the streams after this one start there.
     */
    fun write(block: FloatArray, offset: Int, count: Int): Int {
        val written = track.write(block, offset, count, AudioTrack.WRITE_BLOCKING)
        val wanted = tuner.afterWrite(track.underrunCount, bufferFrames)
        if (wanted != bufferFrames) {
            use(wanted)
            learnedFrames = maxOf(learnedFrames, bufferFrames)
        }
        return written
    }

    /** Asks the track to use [frames] of its buffer; a track that will not say what it then uses keeps what it has. */
    private fun use(frames: Int) {
        if (!isInitialized || frames == bufferFrames) return
        val got = runCatching { track.setBufferSizeInFrames(frames) }.getOrDefault(0)
        if (got > 0) bufferFrames = got
    }

    /** Drops what is still queued and gives the track back. */
    fun close() {
        val _ = runCatching {
            track.pause()
            track.flush()
            track.stop()
        }
        track.release()
    }

    companion object {
        /**
         * What a stream had to grow its buffer to, for the streams opened after it: the metronome's next start and
         * the flute's next opening are on the same phone. Kept while the app runs; 0 until one has grown.
         */
        @Volatile
        internal var learnedFrames = 0

        /** Opens the track; throws a [RuntimeException] when the device refuses the format. */
        fun open(): LowLatencyStream {
            val sampleRate = nativeOutputSampleRate()
            val minBufferBytes = AudioTrack.getMinBufferSize(
                sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT,
            ).takeIf { it > 0 } ?: (sampleRate / 10 * BYTES_PER_FRAME)
            val blockFrames = (minBufferBytes / BYTES_PER_FRAME / 2).coerceIn(128, 1024)
            val bufferBytes = max(minBufferBytes * 2, blockFrames * 4 * BYTES_PER_FRAME)

            val builder = AudioTrack.Builder()
                .setAudioAttributes(mediaPlaybackAttributes())
                .setAudioFormat(monoFloatFormat(sampleRate))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(bufferBytes)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                builder.setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            }
            val track = builder.build()
            return LowLatencyStream(track, sampleRate, blockFrames, track.bufferFrames(asked = bufferBytes / BYTES_PER_FRAME))
        }

        /**
         * The size the track's buffer has, which Android may make larger than [asked]: the most a closing tone
         * stream has to play out. [asked] where the track cannot say.
         */
        private fun AudioTrack.bufferFrames(asked: Int): Int {
            if (state != AudioTrack.STATE_INITIALIZED) return asked
            return runCatching { bufferSizeInFrames }.getOrNull()?.takeIf { it > 0 } ?: asked
        }
    }
}

private const val DEFAULT_SAMPLE_RATE = 48_000
private const val BYTES_PER_FRAME = Float.SIZE_BYTES // mono float
