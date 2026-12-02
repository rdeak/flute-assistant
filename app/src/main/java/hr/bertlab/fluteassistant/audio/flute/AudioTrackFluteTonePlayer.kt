// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.flute

import hr.bertlab.fluteassistant.audio.toneAmplitude
import hr.bertlab.fluteassistant.core.log.LogTags
import hr.bertlab.fluteassistant.core.log.Logger
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [FluteTonePlayer] on a [ToneStream], open from [open] until [close]: it writes silence while no note is held, so a
 * press never waits for a track to open, and every call here only queues what the render thread is to do, so the UI
 * thread never blocks. How the stream renders, fades on [close] and overlaps a new [open] is told there.
 *
 * Logs under [LogTags.FLUTE]: `tone.track_open` (rate, block and buffer frames), `tone.track_closed` (underruns) and
 * every failure as `tone.error` (`load_failed` when the flute's notes cannot be read).
 */
@Singleton
class AudioTrackFluteTonePlayer @Inject constructor(logger: Logger, samples: FluteSamples) : FluteTonePlayer {

    private val stream = ToneStream(logger, samples, LogTags.FLUTE, event = "tone", threadName = "FluteAudio")

    override fun open() = stream.open()

    override fun noteOn(frequencyHz: Double, volume: Float) = stream.send(ToneCommand.On(frequencyHz, toneAmplitude(volume)))

    override fun glide(frequencyHz: Double, volume: Float) = stream.send(ToneCommand.Glide(frequencyHz, toneAmplitude(volume)))

    override fun noteOff() = stream.send(ToneCommand.Off)

    override fun hush() = stream.send(ToneCommand.Hush)

    override fun close() = stream.close()
}
