// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.notes

import kotlin.math.floor

/**
 * Where a balloon stands: [WAITING] for its note, [GROWING] while the note sounds, [FLOWN] full: it pops (until the
 * child's first test, 2026-11-28, it floated away; the name stays, as the log's `flown` and the key `hold_flown` do),
 * [DROPPED] its air going out after the note stopped too early: it shrinks, and never pops.
 */
enum class HoldPhase { WAITING, GROWING, FLOWN, DROPPED }

/**
 * What the tab's one line says in Hold; `ui/common/Labels.kt` turns it into words. [PLAY] waiting, [BREATHE] between
 * two balloons, [STEADY] while she holds (never 💨: that is the app's sign for faster air), [DONE] let go; why a
 * balloon dropped or did not grow: [TOO_SHORT], [OUT_OF_AIR] (it faded first), [GENTLER_AIR] (the octave above, or
 * pushed), [FASTER_AIR] (the octave below), [CHECK_FINGERS] (another note); and the tuner's two for sound with no note,
 * [COME_CLOSER] and [CLEAR_NOTE].
 */
enum class HoldLine {
    PLAY, BREATHE, STEADY, DONE, TOO_SHORT, OUT_OF_AIR, GENTLER_AIR, FASTER_AIR, CHECK_FINGERS, COME_CLOSER, CLEAR_NOTE,
}

/**
 * How a balloon ended, for the log and a kept round ([word]): let go, or why its air went out (the cause its line names).
 */
enum class BalloonEnd(val word: String) {
    FLOWN("flown"), SHORT("short"), OUT_OF_AIR("out_of_air"), OCTAVE_UP("octave_up"), OCTAVE_DOWN("octave_down"), OTHER_NOTE("other_note"),
}

/** How the balloon of [before] ended on the frame that made this state; null when it was neither let go nor dropped then. */
fun HoldState.endedFrom(before: HoldState): BalloonEnd? = when {
    phase == before.phase -> null
    phase == HoldPhase.FLOWN -> BalloonEnd.FLOWN
    phase != HoldPhase.DROPPED -> null
    else -> when (line) {
        HoldLine.OUT_OF_AIR -> BalloonEnd.OUT_OF_AIR
        HoldLine.GENTLER_AIR -> BalloonEnd.OCTAVE_UP
        HoldLine.FASTER_AIR -> BalloonEnd.OCTAVE_DOWN
        HoldLine.CHECK_FINGERS -> BalloonEnd.OTHER_NOTE
        HoldLine.TOO_SHORT, HoldLine.PLAY, HoldLine.BREATHE, HoldLine.STEADY, HoldLine.DONE, HoldLine.COME_CLOSER,
        HoldLine.CLEAR_NOTE -> BalloonEnd.SHORT
    }
}

/** A balloon that flew this round: its note, the beats it held, and whether at the first try. */
data class Flight(val midi: Int, val beats: Int, val firstTry: Boolean)

/**
 * Everything the screen shows of Hold. Immutable; [HoldGame] hands out a new one a frame.
 *
 * [midi]: the balloon's note. [beats]: the length it asks, [fullMs] in ms (every balloon a full bar, [HoldRules.beats]).
 * [heldMs]: the stretch's clock; after a drop, how far it got, until the balloon grows
 * again. [heard]: another note or octave sounding, the bubble beside the balloon. [pushed]: tight; [pushedMs]: how long
 * this balloon's last stretch was pushed, for the log. [retry]: this balloon has dropped before. [flown]: the notes that
 * keep their balloon, for good; [flewThisRound]: those that got it this round.
 */
data class HoldState(
    val midi: Int,
    val beats: Int,
    val fullMs: Double,
    val phase: HoldPhase = HoldPhase.WAITING,
    val heldMs: Double = 0.0,
    val heard: Int? = null,
    val line: HoldLine = HoldLine.PLAY,
    val pushed: Boolean = false,
    val pushedMs: Double = 0.0,
    val retry: Boolean = false,
    val flights: List<Flight> = emptyList(),
    val roundOver: Boolean = false,
    val flown: Set<Int> = emptySet(),
    val flewThisRound: Set<Int> = emptySet(),
) {
    /** How full the balloon is, in beats: [heldMs] over the beat, never past [beats]. */
    val beatsFull: Double get() = (heldMs * beats / fullMs).coerceAtMost(beats.toDouble())

    /** Whole beats of the last stretch: the rings lit after a drop. */
    val reached: Int get() = floor(beatsFull + EPSILON).toInt()

    /** The balloons flown at the first try: the round's "right first time". */
    val score: Int get() = flights.count { it.firstTry }

    /** The notes this round's balloons asked, in order. */
    val asked: Set<Int> get() = flights.mapTo(linkedSetOf()) { it.midi }

    private companion object {
        /** Room for a sum of frame hops to miss a whole beat by a rounding error. */
        const val EPSILON = 1e-6
    }
}
