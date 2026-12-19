// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.notes

import hr.bertlab.fluteassistant.domain.score.Pitch

/**
 * How a note of the scale was played, for the dots, the summary and the log ([word], `notes.scale_note`'s `mark`):
 * [FIRST] at the first try (a star), [SECOND] after one miss, or not heard by the phone and taken as played when she
 * played the note after it; [SHOWN] after the note was shown (a faint star).
 */
enum class ScaleMark(val word: String) { FIRST("first"), SECOND("second"), SHOWN("shown") }

/**
 * What the tab's one line says in the scales game ([ScaleState.line]); `ScalesScreen.kt` turns it into words. [START] before
 * the tonic ("🪈 Start on D4"), [NEXT] after a right note, [TRY_AGAIN] after the first miss on a note, [THIS_ONE] once it is
 * shown ("👀 This one: F♯5"), [DONE] after the last note.
 */
enum class ScaleLine { START, NEXT, TRY_AGAIN, THIS_ONE, DONE }

/** A note of the scale as it was played: its written [pitch], the note [heard] (null when the phone did not hear it) and its [mark]. */
data class PlayedNote(val pitch: Pitch, val heard: Int?, val mark: ScaleMark)

/**
 * Everything the screen shows of a scales round. Immutable; [ScaleGame] hands out a new one a frame.
 *
 * [notes]: the round's written notes, up and back. [played]: the notes played so far, in order. [misses]: the misses on
 * the wanted note (none again once it is played). [missCount]: every miss of the round, which shakes the slot each time
 * it grows. [sounding]: the note the tracker hears now, null between notes (the screen stays awake only while one sounds).
 *
 * Where she is, whether the round is over and what the line says are worked out from those ([index], [roundOver], [line]),
 * never kept beside them, so no state can say one thing in its notes and another on its line.
 */
data class ScaleState(
    val notes: List<Pitch>,
    val played: List<PlayedNote> = emptyList(),
    val misses: Int = 0,
    val missCount: Int = 0,
    val sounding: Int? = null,
) {
    /** Where she is: the place of the wanted note. */
    val index: Int get() = played.size

    /** The note wanted next; null once the round is over. */
    val wanted: Pitch? get() = notes.getOrNull(index)

    /** The last note is played: the round is over, and frames change nothing more. */
    val roundOver: Boolean get() = played.size == notes.size

    /**
     * What the line says: that the round is done, else what the misses on the wanted note ask (try again after one, this
     * one once it is shown), else to start on the tonic or to play the next note.
     */
    val line: ScaleLine
        get() = when {
            roundOver -> ScaleLine.DONE
            revealed -> ScaleLine.THIS_ONE
            misses == 1 -> ScaleLine.TRY_AGAIN
            index == 0 -> ScaleLine.START
            else -> ScaleLine.NEXT
        }

    /** The wanted note is shown, after a second miss on it. */
    val revealed: Boolean get() = misses >= 2

    /** The slot draws the wanted note's head: the tonic is given, and a shown note too. */
    val headGiven: Boolean get() = index == 0 || revealed

    /**
     * The notes credited since there were [count] of them, each with its place in the round: what one frame added, which
     * can be two (a note the phone did not hear, then the one she played after it).
     */
    fun playedSince(count: Int): List<IndexedValue<PlayedNote>> = played.withIndex().drop(count)

    /** The notes played at the first try: the round's score. */
    val score: Int get() = played.count { it.mark == ScaleMark.FIRST }

    /** Whether any note had to be shown this round. */
    val anyShown: Boolean get() = played.any { it.mark == ScaleMark.SHOWN }

    /** Whether a note went unheard: the phone did not hear it and took it as played (its dot faint; no fifth for the round). */
    val anyUnheard: Boolean get() = played.any { it.heard == null }
}
