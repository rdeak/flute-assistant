// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.listen

/**
 * Whether a note faded away before it stopped: Listen to me's rule of 2026-11-13 for "😮‍💨 Maybe out of air?", in
 * `BeatRun` since 2026-11-27 and shared with the notes tab's Hold since 2026-11-28. Pure Kotlin.
 */
object Fade {
    /** The share of its own level a note's last frames fall under when it faded away. */
    const val RATIO = 0.85f

    /** The frames at a note's end the fade is judged on, and the fewest of its own before them to judge against. */
    const val FRAMES = 3

    /**
     * [levels]: the note's counted frames' levels, oldest first, the [gap] frames of its end included. True when the last
     * [FRAMES] frames before the gap fell under [ratio] of the median of the frames before them; false for a note too
     * short to say.
     */
    fun faded(levels: List<Float>, gap: Int, ratio: Float = RATIO): Boolean {
        val own = levels.dropLast(gap + FRAMES)
        if (own.size < FRAMES) return false
        val end = levels.dropLast(gap).takeLast(FRAMES).average()
        return end < ratio * own.sorted()[own.size / 2]
    }
}
