// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.notes

/**
 * This set with [item] switched, as a picker switches it: added, or taken out unless it is the last one left, which
 * stays on (the set itself is given back then). The notes picker's notes ([StaffNotes.toggled]), and the things and the
 * forms the scales game practises ([ScaleChoice]).
 */
internal fun <T> Set<T>.toggledKeepingOne(item: T): Set<T> = when {
    item !in this -> this + item
    size > 1 -> this - item
    else -> this
}
