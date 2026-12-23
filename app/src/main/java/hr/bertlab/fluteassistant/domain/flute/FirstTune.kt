// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.flute

import hr.bertlab.fluteassistant.domain.engrave.Engraver
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.Hand
import hr.bertlab.fluteassistant.domain.score.KeySignature
import hr.bertlab.fluteassistant.domain.score.PianoNote
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.Sounding

/**
 * The one tune the app brings: Twinkle, Twinkle, which a new install finds in slot 1 (since 2026-12-22, spec
 * `2026-12-22-onboarding-tour-design.md`), so the first tap on Play makes music. An ordinary tune from then on, changed or
 * erased like any other. The melody is public domain (1761). Since 2026-12-23 it has a piano under it (spec
 * `2026-12-23-robot-help-per-view-design.md`), the app's own.
 */
object FirstTune {
    /** Calm, and still the rabbit's. */
    const val BPM = 100

    /** The first line's steps: what the tour's first Play plays. */
    val FIRST_LINE = 0..6

    /** The steps the tour's robot chooses itself, for a child whose hold will not come: the third to the fifth. */
    val TRICKY = 2..4

    val score: Score = run {
        val star = listOf(67, 67, 74, 74, 76, 76, 74, 72, 72, 71, 71, 69, 69, 67)
        val sky = listOf(74, 74, 72, 72, 71, 71, 69)
        val notes = star + sky + sky + star
        val items = notes.mapIndexed { i, midi ->
            Sounding(Pitch.of(midi), if (i % LINE_NOTES == LINE_NOTES - 1) Duration.HALF else Duration.QUARTER)
        }
        Engraver.write(items, TimeSignature.FOUR_FOUR, BPM, key = KeySignature(1)).copy(piano = piano())
    }

    /**
     * Its piano: a chord each half bar ([CHORDS], two a bar), the root held low and two notes answering over it on the half's
     * second beat, all under the flute.
     */
    private fun piano(): PianoPart {
        val half = PianoTime(2 * PianoTime.PER_QUARTER)
        val quarter = PianoTime(PianoTime.PER_QUARTER)
        return PianoPart.of(
            CHORDS.filterNot(Char::isWhitespace).flatMapIndexed { i, chord ->
                val start = PianoTime(i * half.ticks)
                val (root, answer) = when (chord) {
                    'G' -> 43 to listOf(59, 62)
                    'C' -> 48 to listOf(60, 64)
                    else -> 50 to listOf(60, 66)
                }
                listOf(PianoNote(Pitch.of(root), start, half, Hand.LOWER)) +
                    answer.map { PianoNote(Pitch.of(it), start + quarter, quarter, Hand.UPPER) }
            },
        )
    }

    /**
     * Whether Twinkle goes into slot 1 now. On an untouched new install alone: the question was never asked ([state]), the app
     * was never updated on this phone ([neverUpdated]), no setting of any kind was stored ([settingsEmpty], so a backup brought
     * onto a new phone gets none, tunes or not) and the slots are empty. Once it was due it stays so until the disk holds it,
     * however many settings are stored by then; once settled it never is again, so an erased Twinkle does not come back.
     */
    fun due(state: FirstTuneState, neverUpdated: Boolean, settingsEmpty: Boolean, slotsEmpty: Boolean): Boolean = when (state) {
        FirstTuneState.UNKNOWN -> neverUpdated && settingsEmpty && slotsEmpty
        FirstTuneState.DUE -> slotsEmpty
        FirstTuneState.SETTLED -> false
    }

    private const val LINE_NOTES = 7
    private const val CHORDS = "GG CG CG DG  GD GD GD GD  GG CG CG DG"
}

/** The question of the first tune: never asked, answered yes with the disk not holding it yet, or closed for good. */
enum class FirstTuneState { UNKNOWN, DUE, SETTLED }
