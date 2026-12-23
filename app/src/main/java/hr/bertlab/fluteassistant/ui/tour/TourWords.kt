// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.tour

import androidx.annotation.StringRes
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.tour.TourStop
import hr.bertlab.fluteassistant.ui.common.TourTarget

/** What the robot says at a stop. On a phone [sideways] the tabs stand at the side, so "down here" is "over here". */
@StringRes
internal fun TourStop.wordRes(sideways: Boolean): Int = when (this) {
    TourStop.HEAR -> R.string.tour_hear
    TourStop.LISTEN -> R.string.tour_listen
    TourStop.CHOOSE -> R.string.tour_choose
    TourStop.HEAR_PART -> R.string.tour_hear_part
    TourStop.PART -> R.string.tour_part
    TourStop.SLOWER -> R.string.tour_slower
    TourStop.CHANGE -> R.string.tour_change
    TourStop.ADD_NOTE -> R.string.tour_add_note
    TourStop.YOUR_TURN -> R.string.tour_your_turn
    TourStop.MORE_TABS -> if (sideways) R.string.tour_more_tabs_side else R.string.tour_more_tabs
    TourStop.HELP -> R.string.tour_help
    TourStop.SPEED -> R.string.tour_speed
    TourStop.BEAT -> R.string.tour_beat
    TourStop.NAME_NOTE -> R.string.tour_name_note
    TourStop.IN_TUNE -> R.string.tour_in_tune
    TourStop.LET_ME_HEAR -> R.string.tour_let_me_hear
    TourStop.BY_FINGER -> R.string.tour_by_finger
    TourStop.BY_FLUTE -> R.string.tour_by_flute
    TourStop.GAME_LINE -> R.string.tour_game_line
    TourStop.PICK_ONE -> R.string.tour_pick_one
    TourStop.LETTERS -> R.string.tour_letters
    TourStop.CHART -> R.string.tour_chart
    TourStop.FOLLOW -> R.string.tour_follow
    TourStop.PIANO_NAP -> R.string.tour_piano_nap
    TourStop.PIANO_WAKE -> R.string.tour_piano_wake
    TourStop.FLUTE_NAP -> R.string.tour_flute_nap
    TourStop.HOLD_KEY -> R.string.tour_hold_key
    TourStop.FIX_NOTE -> R.string.tour_fix_note
    TourStop.WRITE_OK -> R.string.tour_write_ok
    TourStop.LAND -> R.string.tour_land
    TourStop.MARKS -> R.string.tour_marks
    TourStop.SIX_TUNES -> R.string.tour_slots
    TourStop.NEW_TUNES -> R.string.tour_new_tunes
    TourStop.RING -> R.string.tour_speed
}

/** The part of the screen a stop lights. */
internal val TourStop.target: TourTarget
    get() = when (this) {
        TourStop.HEAR, TourStop.HEAR_PART -> TourTarget.PLAY
        TourStop.LISTEN, TourStop.CHOOSE, TourStop.PART, TourStop.CHANGE, TourStop.FOLLOW, TourStop.FIX_NOTE, TourStop.LAND -> TourTarget.LINES
        TourStop.SLOWER -> TourTarget.SPEED_KNOB
        TourStop.ADD_NOTE -> TourTarget.KEY_G
        TourStop.YOUR_TURN -> TourTarget.YOUR_TURN
        TourStop.MORE_TABS -> TourTarget.OTHER_TABS
        TourStop.HELP -> TourTarget.LOGO
        TourStop.SPEED, TourStop.RING -> TourTarget.TEMPO_RING
        TourStop.BEAT -> TourTarget.METRONOME_PLAY
        TourStop.NAME_NOTE -> TourTarget.TUNER_WINDOW
        TourStop.IN_TUNE -> TourTarget.TUNE_PILL
        TourStop.LET_ME_HEAR -> TourTarget.MIC_YES
        TourStop.BY_FINGER -> TourTarget.GAMES_FINGER
        TourStop.BY_FLUTE -> TourTarget.GAMES_FLUTE
        TourStop.GAME_LINE -> TourTarget.GAME_LINE
        TourStop.PICK_ONE -> TourTarget.SCALE_CHOICES
        TourStop.LETTERS -> TourTarget.LETTER_KEYS
        TourStop.CHART -> TourTarget.FIRST_CHART
        TourStop.PIANO_NAP, TourStop.PIANO_WAKE -> TourTarget.NAP_PIANO
        TourStop.FLUTE_NAP -> TourTarget.NAP_FLUTE
        TourStop.HOLD_KEY -> TourTarget.FLUTE_KEYS
        TourStop.WRITE_OK -> TourTarget.WRITE_OK
        TourStop.MARKS -> TourTarget.MARKS_ROW
        TourStop.SIX_TUNES -> TourTarget.SLOT_COVERS
        TourStop.NEW_TUNES -> TourTarget.LOAD_TILES
    }

/**
 * What the drawn hand shows on the lit part: a tap in its middle or, off a button's word, at its end or from below; a slide;
 * nothing to do but listen.
 */
internal enum class TourHand { TAP, TAP_END, TAP_LOW, SLIDE, NONE }

internal val TourStop.hand: TourHand
    get() = when (this) {
        TourStop.LISTEN, TourStop.PART, TourStop.HELP -> TourHand.NONE
        TourStop.CHOOSE, TourStop.SPEED -> TourHand.SLIDE
        TourStop.HEAR, TourStop.HEAR_PART, TourStop.YOUR_TURN, TourStop.BEAT, TourStop.SIX_TUNES -> TourHand.TAP_END
        TourStop.NAME_NOTE, TourStop.IN_TUNE, TourStop.LET_ME_HEAR, TourStop.GAME_LINE, TourStop.LETTERS, TourStop.CHART,
        TourStop.PIANO_NAP, TourStop.PIANO_WAKE, TourStop.FLUTE_NAP, TourStop.WRITE_OK, TourStop.MARKS, TourStop.RING,
        TourStop.HOLD_KEY, TourStop.SLOWER,
        -> TourHand.TAP_LOW
        else -> TourHand.TAP
    }
