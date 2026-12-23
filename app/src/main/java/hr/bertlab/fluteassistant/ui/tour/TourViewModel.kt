// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.tour

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import hr.bertlab.fluteassistant.core.log.LogTags
import hr.bertlab.fluteassistant.core.log.Logger
import hr.bertlab.fluteassistant.domain.settings.SettingsStore
import hr.bertlab.fluteassistant.domain.tour.Tour
import hr.bertlab.fluteassistant.domain.tour.TourKind
import hr.bertlab.fluteassistant.domain.tour.TourStop
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

/**
 * The [Tour] that stands, null for none (since 2026-12-23): its rules are `domain/tour`'s, and this keeps it over a turn, stores
 * that the first one was seen once it is over, and logs it (`FA.Tour`). What a stop does in a tab is `AppTour`'s.
 */
@HiltViewModel
class TourViewModel @Inject constructor(private val settings: SettingsStore, private val logger: Logger) : ViewModel() {

    private val _tour = MutableStateFlow<Tour?>(null)
    val tour: StateFlow<Tour?> = _tour.asStateFlow()

    /** How it was left before its last stop, for the log's last line. */
    private var left: String? = null

    /** A tour begins, the [first] of a new install or one the robot was asked for, its stops less [without]; nothing while one stands. */
    fun start(kind: TourKind, first: Boolean = false, without: Set<TourStop> = emptySet()) {
        if (_tour.value != null) return
        left = null
        logger.i(LogTags.TOUR, "tour.start", "tab" to kind.name.lowercase(), "how" to if (first) "first" else "robot")
        move(Tour(kind, first, without = without))
    }

    fun done(stop: TourStop) = move(_tour.value?.done(stop))

    fun quickTap() = move(_tour.value?.quickTap())

    /** The app was put away. */
    fun interrupted() {
        val next = _tour.value?.interrupted()
        if (next == null) left = left ?: "away"
        move(next)
    }

    /** ✕ or Back ([how], as the log says it): the first tour's robot, or out. */
    fun close(how: String) {
        left = left ?: how
        move(_tour.value?.close())
    }

    /** Out at once, with no robot: a file came. */
    fun leave(how: String) {
        left = how
        move(null)
    }

    private fun move(next: Tour?) {
        val now = _tour.value
        if (next == now) return
        _tour.value = next
        if (next == null) {
            if (now?.first == true) settings.saveTourSeen()
            logger.i(LogTags.TOUR, "tour.end", "how" to (left ?: "done"))
        } else if (next.stop != now?.stop) {
            logger.d(LogTags.TOUR, "tour.stop", "name" to next.stop.name.lowercase())
        }
    }
}
