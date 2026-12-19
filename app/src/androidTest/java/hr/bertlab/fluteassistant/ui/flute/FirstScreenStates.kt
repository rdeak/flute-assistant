// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.performTouchInput
import hr.bertlab.fluteassistant.domain.flute.Listening
import hr.bertlab.fluteassistant.domain.flute.WrongNote
import hr.bertlab.fluteassistant.domain.perform.Performance
import hr.bertlab.fluteassistant.domain.score.Score

/**
 * Test helper: [rest] as Play shows it, on step [index] (on [stone] of its count-in while it counts in): the score Play
 * plays where it is not the book's, and the piano's first step sounding where the tune has a piano.
 */
internal fun playing(rest: FluteUiState, index: Int = 0, stone: Int? = null): FluteUiState = rest.copy(
    playing = Playing(index, stone = stone),
    playScore = Performance.scoreToPlay(rest.score).takeIf { it != rest.score },
    pianoStep = 0.takeIf { rest.hasPiano },
    beatLead = rest.score.time.beatsPerBar,
)

/** Test helper: a run of Listen to me on [score]'s first note, played [wrong] ("Check your fingers") or not. */
internal fun listening(score: Score, wrong: Boolean = false): FluteUiState =
    FluteUiState(score = score, listening = Listening(index = 0, wrong = WrongNote(0, 64).takeIf { wrong }), beatLead = score.time.beatsPerBar)

/** Test helper: a finger held on [node] at [at] (its own place, in px) past the long press's time, then lifted. */
internal fun ComposeTestRule.holdOn(node: SemanticsNodeInteraction, at: TouchInjectionScope.() -> Offset) {
    node.performTouchInput {
        down(at())
        advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
        up()
    }
    waitForIdle()
}
