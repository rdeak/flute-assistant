// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.tour

/**
 * One stop of a tour: one lit part of the screen, one short line, one thing to do (since 2026-12-23, spec
 * `docs/superpowers/specs/2026-12-22-onboarding-tour-design.md`). What is lit and what the robot says are `ui/tour`'s; what a
 * stop waits for in the app is each tab's.
 */
enum class TourStop(
    /** The tour itself takes the tap in the light, and the app does nothing with it. */
    val shownOnly: Boolean = false,
) {
    /** Play is tapped: Twinkle's first line. */
    HEAR,

    /** It plays. */
    LISTEN,

    /** A hold and a slide choose some notes. */
    CHOOSE,

    /** Play is tapped: only those. */
    HEAR_PART,

    /** They play. */
    PART,

    /** Where the tune is made slower: the speed knob, which opens nothing here (since 2026-12-23, the user's yes). */
    SLOWER(shownOnly = true),

    /** A tap on the lines opens writing. */
    CHANGE,

    /** The lit key adds a note. */
    ADD_NOTE,
    YOUR_TURN(shownOnly = true),
    MORE_TABS(shownOnly = true),

    /** The robot in its corner: the first tour's end alone. */
    HELP(shownOnly = true),

    // The metronome's.
    SPEED,
    BEAT,

    // The tuner's.
    NAME_NOTE(shownOnly = true),
    IN_TUNE(shownOnly = true),

    /** The microphone card, the tuner's and two games': the tap is the real one. */
    LET_ME_HEAR,

    // The games'.
    BY_FINGER(shownOnly = true),
    BY_FLUTE(shownOnly = true),
    GAME_LINE(shownOnly = true),
    PICK_ONE(shownOnly = true),

    // The Fingers tab's.
    LETTERS,
    CHART(shownOnly = true),

    // An open view of Tunes (since 2026-12-23, spec `2026-12-23-robot-help-per-view-design.md`). Play's:
    FOLLOW(shownOnly = true),

    /** The piano's picture is tapped, and it sleeps. */
    PIANO_NAP,

    /** Again, and it wakes. */
    PIANO_WAKE,

    /** The flute's is tapped: the child plays it. */
    FLUTE_NAP,

    // Writing's.
    HOLD_KEY(shownOnly = true),
    FIX_NOTE(shownOnly = true),
    WRITE_OK(shownOnly = true),

    // Listen to me's.
    LAND(shownOnly = true),
    MARKS(shownOnly = true),

    // The two drawers' and the speed panel's.
    SIX_TUNES(shownOnly = true),
    NEW_TUNES(shownOnly = true),
    RING(shownOnly = true),
}

/** A tour, by the screen it is for, and its stops in order. */
enum class TourKind(vararg stops: TourStop) {
    TUNES(
        TourStop.HEAR, TourStop.LISTEN, TourStop.CHOOSE, TourStop.HEAR_PART, TourStop.PART, TourStop.SLOWER, TourStop.CHANGE,
        TourStop.ADD_NOTE, TourStop.YOUR_TURN, TourStop.MORE_TABS,
    ),
    METRONOME(TourStop.SPEED, TourStop.BEAT),
    TUNER(TourStop.NAME_NOTE, TourStop.IN_TUNE),
    MIC_CARD(TourStop.LET_ME_HEAR),
    GAMES(TourStop.BY_FINGER, TourStop.BY_FLUTE),
    GAME(TourStop.GAME_LINE),
    SCALE_PAGE(TourStop.PICK_ONE),
    FINGERS(TourStop.LETTERS, TourStop.CHART),
    PLAY(TourStop.FOLLOW, TourStop.PIANO_NAP, TourStop.PIANO_WAKE, TourStop.FLUTE_NAP),
    WRITING(TourStop.HOLD_KEY, TourStop.FIX_NOTE, TourStop.WRITE_OK),
    LISTEN(TourStop.LAND, TourStop.MARKS),
    SLOTS(TourStop.SIX_TUNES),
    LOAD(TourStop.NEW_TUNES),
    SPEED(TourStop.RING);

    val stops: List<TourStop> = stops.toList()

    /** The help with a view of Tunes that is open (since 2026-12-23): it leaves the child where it found them. */
    val ofView: Boolean get() = this in PLAY..SPEED
}

/**
 * A tour in progress, at stop [at] of its [kind]'s. The [first] one, which starts by itself on a new install, ends at the robot
 * ([TourStop.HELP]), whichever way it is left; one played again ends after its last stop. A stop with nothing to point at now is
 * left out of it ([without]). Null is no tour.
 */
data class Tour(val kind: TourKind, val first: Boolean = false, val at: Int = 0, val quickTaps: Int = 0, val without: Set<TourStop> = emptySet()) {

    private val stops: List<TourStop> get() = kind.stops - without + if (first) listOf(TourStop.HELP) else emptyList()

    val stop: TourStop get() = stops[at]

    /** [stop] is done: the next one, or null at the end. A stop that does not stand (told twice) changes nothing. */
    fun done(stop: TourStop): Tour? = when {
        stop != this.stop -> this
        at == stops.lastIndex -> null
        else -> to(at + 1)
    }

    /** ✕ or the phone's Back. */
    fun close(): Tour? = if (first && stop != TourStop.HELP) to(stops.lastIndex) else null

    /** A tap where a hold was asked for: the second one makes the robot choose ([choosesItself]). */
    fun quickTap(): Tour = if (stop == TourStop.CHOOSE) copy(quickTaps = quickTaps + 1) else this

    val choosesItself: Boolean get() = stop == TourStop.CHOOSE && quickTaps >= 2

    /** The app was put away: a tune that played has stopped, so its Play is asked for again. An open view's help is over. */
    fun interrupted(): Tour? = when {
        kind.ofView -> null
        stop == TourStop.LISTEN || stop == TourStop.PART -> to(at - 1)
        else -> this
    }

    private fun to(at: Int): Tour = copy(at = at, quickTaps = 0)
}
