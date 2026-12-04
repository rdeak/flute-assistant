// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.tuner

import hr.bertlab.fluteassistant.domain.listen.PitchFrame
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/** Microphone pitch-tracking engine. */
interface TunerEngine {
    /**
     * A cold flow: collecting it opens the microphone and emits a [PitchFrame] roughly every
     * 40 ms, every frame in order, buffered rather than conflated, because the flute's "Your turn"
     * counts frames (a gap is two in a row) and a busy main thread must not lose it one;
     * cancelling the collector releases the microphone.
     * Fails with [SecurityException] when RECORD_AUDIO has not been granted.
     *
     * With [finer], each frame also carries its hop read a second time, four frames to the hop ([PitchFrame.finer],
     * `FinerFrames`): Listen to me's short notes are heard by them (since 2026-12-02). It costs about as much again as
     * the frames themselves, so the tuner and Hold do not ask.
     */
    fun pitchFrames(finer: Boolean = false): Flow<PitchFrame>
}

/**
 * Hears the microphone in [scope] until the job is cancelled: every frame of [TunerEngine.pitchFrames] to [onFrame], in
 * order. [onEnd] when the frames end by themselves and [onFailed] when the microphone fails (it would not open); a cancelled
 * job calls neither. The one way the tuner, the flute's Listen to me and the notes tab's listening games listen (since
 * 2026-12-03; each view model had its own copy). A flow that fails before its first suspension has called [onFailed] by the
 * time the job is handed back, and the job is over then.
 */
fun TunerEngine.listenIn(
    scope: CoroutineScope,
    finer: Boolean = false,
    onFrame: (PitchFrame) -> Unit,
    onEnd: () -> Unit = {},
    onFailed: (Exception) -> Unit,
): Job = scope.launch {
    try {
        pitchFrames(finer).collect { onFrame(it) }
        onEnd()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        onFailed(e)
    }
}
