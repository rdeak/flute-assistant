// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.playback

import hr.bertlab.fluteassistant.audio.metronome.MetronomePlayer
import hr.bertlab.fluteassistant.audio.metronome.PlaybackState
import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** What [MetronomeService]'s notification follows ([shownConfig]): the metronome tab's playback, never a run's tick. */
class MetronomeServiceTest {
    private val config = MetronomeConfig(bpm = 90)

    @Test
    fun `a run's tick ends the notification`() = runTest {
        // The engine goes from the tab's session to a run's with no idle between: the notification must still go.
        val playback = flowOf(
            PlaybackState(1, config, MetronomePlayer.Owner.METRONOME),
            PlaybackState(2, config, MetronomePlayer.Owner.RUN),
        )
        assertEquals(listOf(config, null), playback.shownConfig().toList())
    }

    @Test
    fun `the tab's playback is shown and an idle engine is not`() = runTest {
        val playback = flowOf(null, PlaybackState(1, config), PlaybackState(1, config.copy(bpm = 100)), null)
        assertEquals(listOf(null, config, config.copy(bpm = 100), null), playback.shownConfig().toList())
    }
}
