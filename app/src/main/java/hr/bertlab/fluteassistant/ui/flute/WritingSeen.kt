// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

/**
 * When a writing row looks at where it stands (`TuneStaff.kt`'s `WritingRowPlace`): the flute's writing staff's since
 * 2026-12-12 (spec `2026-12-12-flute-writing-caret-and-length-round-design.md`, "The staff's place") and, since 2026-12-15, the
 * piano's writing row's (spec `2026-12-15-piano-caret-design.md`, "What is shared"), one rule for both. [T] is what the row
 * shows (the flute's line, the piano's part); a held step is the step a key holds, on a chosen step too.
 *
 * A write is the content changed, or a key let go (while it was held only its head was followed, so the caret may stand past
 * the edge, and the release need not change the content); it waits to be looked at until [looked], so one a newer change
 * cancelled is looked at again. A chosen step holds the row: a key held on it changes the content under it, and the choice
 * let go moves nothing. A tap is the caret or the choice changed while the content stayed and no key was held, before or now.
 */
internal class WritingSeen<T> {
    private var content: T? = null
    private var pending = false
    private var held: Int? = null
    private var tap: Tap<T>? = null

    /** The row came with [content], a key holding step [held] (or none): nothing waits. */
    fun came(content: T, held: Int?) {
        this.content = content
        this.held = held
    }

    /** Whether the row is to look at where it stands now that it shows [content], step [chosen] chosen and step [held] held. */
    fun wrote(content: T, chosen: Int?, held: Int?): Boolean {
        if (this.content != content) {
            this.content = content
            pending = true
        }
        if (this.held != null && held == null) pending = true
        this.held = held
        if (chosen != null) {
            pending = false
            return false
        }
        return pending
    }

    /** The row has looked: nothing waits. Not reached when a newer change cancels the look, which looks again. */
    fun looked() {
        pending = false
    }

    /** Whether the row now showing [content] with the caret at [caret], [chosen] and [held] has seen a tap since the last ask. */
    fun tapped(content: T, caret: Int?, chosen: Int?, held: Int?): Boolean {
        val was = tap
        tap = Tap(content, caret, chosen, held)
        return was != null && was.content == content && was.held == null && held == null &&
            (was.caret != caret || was.chosen != chosen)
    }

    private data class Tap<T>(val content: T, val caret: Int?, val chosen: Int?, val held: Int?)
}
