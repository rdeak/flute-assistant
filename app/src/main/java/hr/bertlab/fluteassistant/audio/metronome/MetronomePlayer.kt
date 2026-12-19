// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.metronome

import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * A click that has been queued to the audio output.
 * @property audibleAtNanos the [System.nanoTime] at which the click will actually be heard,
 * so the UI can flash exactly when the sound comes out of the speaker rather than when it was
 * written into the (latency-adding) audio buffer.
 * @property sessionId the playback session (see [MetronomePlayer.start]) this click belongs to,
 * so consumers can discard events still in flight from a session that has already stopped.
 */
data class BeatEvent(val click: ClickEvent, val audibleAtNanos: Long, val sessionId: Long) {

    /**
     * How long from [nowNanos] until the click is heard, in ms: what the metronome's light and the flute's animal wait
     * before they show it. Never more than [MAX_WAIT_MS], so a bogus audio timestamp freezes nothing.
     */
    fun msUntilAudible(nowNanos: Long = System.nanoTime()): Long = ((audibleAtNanos - nowNanos) / 1_000_000).coerceIn(0L, MAX_WAIT_MS)

    companion object {
        const val MAX_WAIT_MS = 1_000L
    }
}

/** What the engine is playing right now, and for whom ([owner]). */
data class PlaybackState(val sessionId: Long, val config: MetronomeConfig, val owner: MetronomePlayer.Owner = MetronomePlayer.Owner.METRONOME)

/** The metronome audio engine. All methods are safe to call from the main thread and never block. */
interface MetronomePlayer {
    /**
     * Who a session ticks for: the metronome tab, or a run (since 2026-11-27): the flute's Listen to me, the count-in
     * before its Play (since 2026-11-28), a round of the notes tab's Hold. A run's session is its own from its first
     * click, and the tab shows none of it.
     */
    enum class Owner { METRONOME, RUN }

    /** Hot stream of clicks as they are scheduled; the UI uses it for the visual indicator. */
    val beatEvents: Flow<BeatEvent>

    /**
     * The current session with its settings, or null while idle. Lets a controller created
     * later (a new screen after the old one was closed, the background service) pick up a
     * session that is already running. For the end of a session rely on [sessionEnded].
     */
    val playback: StateFlow<PlaybackState?>

    /**
     * Emits a session id whenever that session ends, for any reason: [stop], audio focus lost,
     * headphones unplugged, or the output failed. An event stream (not a state) so that a
     * session that starts and fails within the same frame is never conflated away.
     */
    val sessionEnded: Flow<Long>

    /**
     * Starts playback from beat 1 with the given settings for [owner] (just applies them if already playing for the
     * metronome tab and [owner] is the tab). For another owner, or for [Owner.RUN] always, a running session is ended
     * first ([sessionEnded] says so) and the new one starts from beat 1: a run's tick is its own, from its count-in.
     * [audible] false: the session is scheduled and reports its clicks as any other, and nothing is heard (Listen to me's
     * tick switched off, since 2026-11-27).
     * [sounding]: how many of the session's clicks are heard, counted from its first; the rest are scheduled and reported
     * as any other and are silent (the count-in before Play, since 2026-11-28, whose tick ends where the tune begins).
     * Every click, when nothing is said.
     * [holds] (since 2026-12-10, a run's tick at its tune's fermatas): the tick is silent through each and every later
     * click comes that much later, numbered as without it ([ClickScheduler]); none, when nothing is said.
     * @return the session id tagged on every [BeatEvent] of this run, or [NO_SESSION] if the
     * engine could not start (for example, audio focus was refused during a phone call).
     */
    fun start(
        config: MetronomeConfig,
        owner: Owner = Owner.METRONOME,
        audible: Boolean = true,
        sounding: Int = Int.MAX_VALUE,
        holds: List<ClickHold> = emptyList(),
    ): Long

    /** Applies new settings without interrupting playback; the next click is re-timed if needed. */
    fun update(config: MetronomeConfig)

    fun stop()

    companion object {
        const val NO_SESSION = -1L
    }
}
