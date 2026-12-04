// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import hr.bertlab.fluteassistant.domain.notes.PlayedNote
import hr.bertlab.fluteassistant.domain.notes.ScaleChoice
import hr.bertlab.fluteassistant.domain.notes.ScaleKey
import hr.bertlab.fluteassistant.domain.notes.ScaleMark
import hr.bertlab.fluteassistant.domain.notes.ScaleProgress
import hr.bertlab.fluteassistant.domain.notes.ScaleState
import hr.bertlab.fluteassistant.domain.notes.ScaleTurn
import hr.bertlab.fluteassistant.domain.scales.Mode
import hr.bertlab.fluteassistant.domain.scales.Scale
import hr.bertlab.fluteassistant.domain.scales.ScaleNotes
import hr.bertlab.fluteassistant.domain.scales.Shape
import hr.bertlab.fluteassistant.domain.scales.Span

/**
 * The scales game as the screen gets it, for the screen tests (the upright ones, the sideways ones and the tablets'): [key]'s
 * scale in [mode] over [span] with [played] notes played, the first [firstTries] at the first try (all of them by default) and
 * the rest at the second, [misses] on the note asked and the round over once it [over]. What the phone says of the microphone is
 * not the game's state: a test hands `NotesContent` a `MicAccess` for that.
 */
internal fun scalesUiState(
    key: ScaleKey = ScaleKey.G_MAJOR,
    mode: Mode = Mode.MAJOR,
    span: Span = Span.OCTAVE,
    shape: Shape = Shape.SCALE,
    played: Int = 0,
    misses: Int = 0,
    missCount: Int = misses,
    over: Boolean = false,
    summaryUp: Boolean = false,
    firstTries: Int? = null,
    failed: Boolean = false,
    progress: ScaleProgress = ScaleProgress.EMPTY,
    startProgress: ScaleProgress = progress,
    choice: ScaleChoice = ScaleChoice.DEFAULT,
): ScaleUiState {
    val scale = Scale(key.tonicFor(span), mode, span, shape)
    val notes = ScaleNotes.of(scale)
    val count = if (over) notes.size else played
    val round = ScaleState(
        notes = notes,
        played = notes.take(count).mapIndexed { index, pitch ->
            PlayedNote(pitch, pitch.midi, if (firstTries == null || index < firstTries) ScaleMark.FIRST else ScaleMark.SECOND)
        },
        misses = if (over) 0 else misses,
        missCount = missCount,
    )
    return ScaleUiState(
        turn = ScaleTurn(key, scale), round = round, choice = choice, progress = progress, startProgress = startProgress,
        summaryUp = summaryUp, micFailed = failed,
    )
}
