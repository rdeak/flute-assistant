// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.metronome

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import hr.bertlab.fluteassistant.audio.metronome.MetronomePlayer
import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.settings.MetronomeSettings
import hr.bertlab.fluteassistant.playback.BackgroundPlayback
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds

/**
 * Unidirectional data flow: the screen renders [state] and calls the intent methods below.
 * Engine calls are forwarded synchronously; the last-used settings are kept by [MetronomeSettings],
 * which stores them, so they survive process death.
 *
 * The ViewModel is a controller, not the owner, of playback: the engine is an app-wide
 * singleton kept alive by [BackgroundPlayback], so the metronome keeps running when the
 * screen is closed and a new ViewModel simply adopts the session that is already playing.
 */
@HiltViewModel
class MetronomeViewModel @Inject constructor(
    private val player: MetronomePlayer,
    private val metronome: MetronomeSettings,
    private val backgroundPlayback: BackgroundPlayback,
) : ViewModel() {

    /**
     * Session id of the playback run we started; events from any other run are ignored. Declared before [_state],
     * whose first value adopts a session already playing ([initialState]).
     */
    private var activeSession = MetronomePlayer.NO_SESSION

    private val _state = MutableStateFlow(initialState())
    val state: StateFlow<MetronomeUiState> = _state.asStateFlow()

    private var notificationsAsked = false

    /**
     * Whether the screen is to ask the phone now to let the app show notifications: yes the first time it is asked, and
     * never again while this view model lives, which a visit to another tab does not end. The screen kept this itself
     * until 2026-12-22, in state that goes with the tab: a child who went to the tuner and came back was asked again.
     */
    fun asksForNotifications(): Boolean = !notificationsAsked.also { notificationsAsked = true }

    /** Last-used settings, unless the engine is already running: then its settings win. */
    private fun initialState(): MetronomeUiState {
        // A player already running (the service kept it going after the screen closed) knows what
        // it plays, so the settings take that, which they hold anyway unless the app was restarted.
        // A run of the flute's Listen to me ticking is not the tab's: it is not adopted (since 2026-11-27).
        var running = player.playback.value?.takeIf { it.owner == MetronomePlayer.Owner.METRONOME }
        // A tour whose Activity went leaves its speed in the one [MetronomeSettings] and maybe its bar ticking: neither is the child's.
        if (metronome.putBack() && running != null) {
            player.stop()
            running = null
        }
        if (running != null) {
            activeSession = running.sessionId
            metronome.update { running.config }
        }
        return MetronomeUiState(config = metronome.config.value, isPlaying = running != null)
    }

    init {
        // The tempo and the beat have one owner ([MetronomeSettings]). Whoever changes them, the
        // ring here or a book opened on the flute, the screen and a running player follow.
        viewModelScope.launch { metronome.config.collect(::follow) }
        // The engine can stop on its own (audio focus lost, headphones unplugged, output failure).
        viewModelScope.launch {
            player.sessionEnded.collect { session ->
                if (session == activeSession) showStopped()
            }
        }
        viewModelScope.launch {
            player.beatEvents.collect { event ->
                if (event.sessionId != activeSession) return@collect
                // Hold the visual until the click is actually audible (compensates output latency).
                val waitMillis = event.msUntilAudible()
                if (waitMillis > 0) delay(waitMillis.milliseconds)
                // Playback may have stopped while we waited: never light an LED on a stopped metronome.
                if (event.sessionId != activeSession || !_state.value.isPlaying) return@collect
                _state.update { it.copy(currentBeat = event.click.beatIndex, beatPulse = it.beatPulse + 1) }
            }
        }
    }

    // ---- Transport -------------------------------------------------------------------------

    fun togglePlayback() {
        if (_state.value.isPlaying) stop() else start()
    }

    /** Starts the click; false when the phone refuses it. */
    internal fun start(): Boolean {
        val session = player.start(_state.value.config)
        if (session == MetronomePlayer.NO_SESSION) {
            _state.update { it.copy(userMessage = MetronomeMessage.AUDIO_UNAVAILABLE) }
            return false
        }
        activeSession = session
        backgroundPlayback.start()
        _state.update { it.copy(isPlaying = true, currentBeat = NO_BEAT) }
        return true
    }

    private fun stop() {
        player.stop()
        showStopped()
    }

    /** The run we started is over, by Stop or by the engine itself: its events no longer count and no beat is lit. */
    private fun showStopped() {
        activeSession = MetronomePlayer.NO_SESSION
        _state.update { it.copy(isPlaying = false, currentBeat = NO_BEAT) }
    }

    // ---- The tour --------------------------------------------------------------------------

    private var touring = false

    /** The robot's tour of the tab begins: a click that runs stops, and the speed and beat are only put aside ([MetronomeSettings.putAside]). */
    fun beginTour() {
        if (_state.value.isPlaying) stop()
        metronome.putAside()
        touring = true
    }

    /** It is over, by any way: silent, at the child's own speed and beat. Nothing with no tour. */
    fun endTour() {
        if (!touring) return
        touring = false
        if (_state.value.isPlaying) stop()
        metronome.putBack()
        follow(metronome.config.value)
    }

    // ---- Settings --------------------------------------------------------------------------

    fun setBpm(bpm: Int) = change { it.withBpm(bpm) }

    fun setTimeSignature(timeSignature: TimeSignature) = change { it.copy(timeSignature = timeSignature) }

    private fun change(transform: (MetronomeConfig) -> MetronomeConfig) {
        metronome.update(transform)
        follow(metronome.config.value) // at once, not a dispatch later: the ring is under a finger
    }

    /** Shows [config] and hands it to a running player; nothing happens when it is already shown. */
    private fun follow(config: MetronomeConfig) {
        if (config == _state.value.config) return
        _state.update { it.copy(config = config) }
        if (_state.value.isPlaying) player.update(config)
    }

    fun dismissMessage() = _state.update { it.copy(userMessage = null) }

    /**
     * The tour goes with the screen (since 2026-12-23), or its speed would stay and nothing be stored again. Nothing else: closing
     * the screen must not stop the metronome. Playback ends from the Stop button, the notification, the task being swiped away, or
     * the engine itself.
     */
    override fun onCleared() = endTour()
}
