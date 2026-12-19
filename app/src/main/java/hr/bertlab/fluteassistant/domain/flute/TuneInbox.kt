// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.flute

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * What came in from outside, until the flute takes it (since stage 2, spec `2026-11-26-musicxml-tunes-in-design.md`; it
 * waited here for the shelf until 2026-12-10, and since then the flute's view model takes it as it comes, once the books
 * are read, into the open slot): an opened file's tune or its refusal, one at a time, in memory only. One for the whole
 * app, below the screens: the activity's file opener fills it, the flute's view model reads it and empties it as it takes it.
 */
class TuneInbox {
    private val waiting = MutableStateFlow<Opened?>(null)

    /** What waits: null for nothing. */
    val opened: StateFlow<Opened?> = waiting.asStateFlow()

    /** [opened] waits, taking the place of what waited before. */
    fun offer(opened: Opened) {
        waiting.value = opened
    }

    /** Nothing waits. */
    fun clear() {
        waiting.value = null
    }
}
