// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.perform

import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.bar
import hr.bertlab.fluteassistant.domain.score.click

/**
 * A fermata's hold (since 2026-12-09, spec `2026-12-09-flute-marks-and-dynamics-design.md`, "Play"): written time stops
 * where item [index] ends, [at] from the line's start, for [length] of written time, its note or rest going on.
 */
data class FermataHold(val index: Int, val at: Duration, val length: Duration)

/** Where a line's fermatas hold Play, and for how long. */
object Holds {
    /**
     * The holds of [items] (a line in order) in [time]: one for each item with a fermata, as long as the item, at least a
     * click and at most a bar.
     */
    fun of(items: List<LineItem>, time: TimeSignature): List<FermataHold> {
        var end = Duration.ZERO
        return items.mapIndexedNotNull { index, item ->
            end += item.duration
            if (!item.marks.fermata) null else FermataHold(index, end, item.duration.coerceIn(time.click, time.bar))
        }
    }
}
