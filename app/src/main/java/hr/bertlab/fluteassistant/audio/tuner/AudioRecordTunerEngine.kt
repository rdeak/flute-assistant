// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.tuner

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTimestamp
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import hr.bertlab.fluteassistant.audio.nanosAt
import hr.bertlab.fluteassistant.core.log.LogTags
import hr.bertlab.fluteassistant.core.log.Logger
import hr.bertlab.fluteassistant.domain.listen.PitchFrame
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max

/**
 * Captures microphone audio with [AudioRecord] and runs the flute-tuned [YinPitchDetector]
 * ([YinPitchDetector.forFlute]) on a sliding window.
 *
 * - Prefers the UNPROCESSED source (no AGC / noise suppression) when the device supports it,
 *   because automatic gain and suppression distort the signal a tuner wants to analyze; on a
 *   phone without it, [FALLBACK_SOURCE].
 * - Analysis window: 4096 samples, advanced by 2048 per frame (~43 ms at 48 kHz).
 * - Runs on [Dispatchers.IO] (the reads block), which buffers the frames (64 deep) rather than
 *   conflating them, so a busy main thread delays a frame but never loses one: the flute's "Your
 *   turn" counts frames (a gap is two in a row). The microphone is released when the collector
 *   cancels.
 * - Logs `mic.open` (source, rate, buffer) and `mic.close` under [LogTags.TUNER]; failures
 *   propagate to the collector, which logs them.
 * - Since 2026-11-27 (Listen to me on the beat) each frame also says where the metronome's click begins in its hop
 *   ([ClickFinder]) and when its last sample was taken on `System.nanoTime`'s clock, from the recorder's own timestamp.
 * - Since 2026-12-02, asked for them, each frame carries its hop read a second time, finer ([FinerFrames]): Listen to
 *   me's short notes.
 */
@Singleton
class AudioRecordTunerEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val logger: Logger,
    private val tap: AudioTap,
) : TunerEngine {

    override fun pitchFrames(finer: Boolean): Flow<PitchFrame> = flow {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            throw SecurityException("Microphone permission not granted")
        }

        val sampleRate = pickSampleRate()
        val detector = YinPitchDetector.forFlute(sampleRate, bufferSize = WINDOW_SIZE)
        val window = FloatArray(WINDOW_SIZE)
        val chunk = FloatArray(HOP_SIZE)
        var frames = 0

        // Nothing between the open and the try that releases it: whatever fails after this, the microphone is given back.
        val record = openRecorder(sampleRate)
        try {
            val source = sourceName(record.audioSource)
            logger.i(
                LogTags.TUNER, "mic.open",
                "source" to source, "unprocessedSupported" to unprocessedSupported(),
                "rate" to record.sampleRate, "bufferFrames" to record.bufferSizeInFrames,
                "window" to WINDOW_SIZE, "hop" to HOP_SIZE,
            )
            tap.opened(record.sampleRate, source)
            record.startRecording()
            check(record.recordingState == AudioRecord.RECORDSTATE_RECORDING) { "Microphone is busy" }
            val finder = ClickFinder(record.sampleRate)
            val finerFrames = if (finer) FinerFrames(record.sampleRate) else null
            val stamp = AudioTimestamp()
            var framesRead = 0L
            while (currentCoroutineContext().isActive) {
                val read = record.read(chunk, 0, HOP_SIZE, AudioRecord.READ_BLOCKING)
                // The collector may have canceled during the read: that hop is nobody's, least of
                // all the tap's, where it would open the next run's recording (if one started
                // within 43 ms) with a hop of this one.
                if (!currentCoroutineContext().isActive) break
                if (read <= 0) throw IllegalStateException("Microphone read failed (code $read)")
                framesRead += read
                tap.samples(chunk, read)

                // Slide the analysis window left and append the new samples.
                System.arraycopy(window, read, window, 0, WINDOW_SIZE - read)
                System.arraycopy(chunk, 0, window, WINDOW_SIZE - read, read)

                val estimate = detector.detect(window)
                frames++
                emit(
                    PitchFrame(
                        frequency = estimate?.frequency,
                        probability = estimate?.probability ?: 0.0,
                        level = FrameLevels.level(window),
                        // The window advanced by what was read: that is the frame's hop, for its quietest stretch too.
                        minLevel = FrameLevels.minLevel(window, read),
                        hopMs = PitchFrame.hopMsAt(record.sampleRate, read),
                        clickAtMs = finder.find(window, read),
                        capturedAtNanos = capturedAt(record, stamp, framesRead),
                        finer = finerFrames?.of(window, read),
                    ),
                )
            }
        } finally {
            val _ = runCatching { record.stop() }
            record.release()
            tap.closed()
            logger.i(LogTags.TUNER, "mic.close", "frames" to frames)
        }
    }.flowOn(Dispatchers.IO) // blocking reads belong on IO, which buffers the frames for the collector

    /**
     * `System.nanoTime`'s clock at the last of the [framesRead] samples read so far: the recorder's own timestamp stamps a
     * frame of its own, so the sample is reached from it at the recorder's rate. Null when the recorder cannot say.
     */
    private fun capturedAt(record: AudioRecord, stamp: AudioTimestamp, framesRead: Long): Long? {
        if (record.getTimestamp(stamp, AudioTimestamp.TIMEBASE_MONOTONIC) != AudioRecord.SUCCESS) return null
        return stamp.nanosAt(framesRead - 1, record.sampleRate)
    }

    private fun pickSampleRate(): Int =
        PREFERRED_SAMPLE_RATES.firstOrNull { rate ->
            AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_FLOAT) > 0
        } ?: PREFERRED_SAMPLE_RATES.last()

    // Permission is verified at the top of pitchFrames() before this is reached.
    @SuppressLint("MissingPermission")
    private fun openRecorder(sampleRate: Int): AudioRecord {
        val minBytes = AudioRecord.getMinBufferSize(
            sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_FLOAT,
        )
        val record = AudioRecord.Builder()
            .setAudioSource(preferredSource())
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                    .build(),
            )
            .setBufferSizeInBytes(max(minBytes, WINDOW_SIZE * Float.SIZE_BYTES * 2))
            .build()
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            throw IllegalStateException("Microphone could not be opened")
        }
        return record
    }

    private fun preferredSource(): Int =
        if (unprocessedSupported()) MediaRecorder.AudioSource.UNPROCESSED else FALLBACK_SOURCE

    private fun unprocessedSupported(): Boolean {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        return audioManager?.getProperty(AudioManager.PROPERTY_SUPPORT_AUDIO_SOURCE_UNPROCESSED) == "true"
    }

    private fun sourceName(source: Int): String = when (source) {
        MediaRecorder.AudioSource.UNPROCESSED -> "UNPROCESSED"
        MediaRecorder.AudioSource.VOICE_RECOGNITION -> "VOICE_RECOGNITION"
        MediaRecorder.AudioSource.MIC -> "MIC"
        else -> source.toString()
    }

    companion object {
        /** Samples the detector sees at once; public so the replay of a recorded session frames audio the same way. */
        const val WINDOW_SIZE = YinPitchDetector.DEFAULT_BUFFER_SIZE
        /** Samples read, and the window advanced, per frame: about 43 ms at 48 kHz. */
        const val HOP_SIZE = PitchFrame.HOP_SAMPLES
        private val PREFERRED_SAMPLE_RATES = intArrayOf(48_000, 44_100)

        /**
         * The source on a phone with no UNPROCESSED one: MIC, which a phone's maker shapes with gain control and noise
         * suppression, and on which every level rule was set (the phone the app is tested on is such a phone:
         * `mic.open` there says `unprocessedSupported=false`).
         *
         * VOICE_RECOGNITION, which Android's compatibility rules require to have both off by default (CDD 5.4.2), was
         * tried on that phone on 2026-12-02, each sound recorded through both sources turn about (the review of that
         * day; `ui/tuner/DESIGN.md`, "The microphone's source"). For it: the phone's own tick reaches it 47 ms after
         * the clocks' time, where MIC hears it 70 ms after, and its levels are the sound's own. Against it, as the
         * rules stand: the same notes come in 6 dB quieter from the phone's own speaker and 11 dB quieter from a
         * speaker at a distance, so of the frames the child's recorded runs count as her note 13 to 25 in a hundred
         * would fall under Listen to me's floor (`MIN_LEVEL`); and the room's noise is not taken out, so a quiet note
         * is lost some 10 dB sooner. It is this one word and every level rule set again on a flute's levels through
         * it, not this word alone.
         */
        const val FALLBACK_SOURCE = MediaRecorder.AudioSource.MIC
    }
}
