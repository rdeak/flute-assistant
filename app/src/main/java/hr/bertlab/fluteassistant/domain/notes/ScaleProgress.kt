// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.notes

/**
 * How well the child knows each [ScaleKey], as fifths of its sticker: a round with every note heard and none shown fills a
 * fifth, a round with a shown note takes one back (never below empty), a round with a note the phone did not hear but none
 * shown leaves it as it was, and a key at [LEARNED_AT] is learned for good (a round no
 * longer changes it, as a known note of [NoteProgress] loses nothing). A key never met is simply absent and a count of
 * zero is never kept, so two progresses that mean the same are equal. Never reset: the scales game's own sticker, apart
 * from the notes' sticker book.
 */
data class ScaleProgress(val fifths: Map<ScaleKey, Int> = emptyMap()) {

    /** The fifths of [key]'s sticker, 0 when it has none. */
    fun fifthsOf(key: ScaleKey): Int = fifths[key] ?: 0

    /** Whether [key]'s sticker is full. */
    fun isLearned(key: ScaleKey): Boolean = fifthsOf(key) >= LEARNED_AT

    /**
     * The progress after a round of [key]: a fifth less when a note was [shown]; else, when a note went [unheard] (the phone
     * did not hear it and took it as played), the same, neither more nor less (the user's ruling of 2026-12-03: a skipped
     * note must not earn a fifth in a memory game, and the phone's miss must not cost one); else a fifth more. A learned key
     * keeps its fifths.
     */
    fun afterRound(key: ScaleKey, shown: Boolean, unheard: Boolean = false): ScaleProgress {
        if (isLearned(key)) return this
        if (!shown && unheard) return this
        val now = if (shown) fifthsOf(key) - 1 else fifthsOf(key) + 1
        return if (now <= 0) ScaleProgress(fifths - key) else ScaleProgress(fifths + (key to now))
    }

    /** `"<NAME>:<fifths>"` for every key above 0: the shape stored in the settings. */
    fun encode(): Set<String> =
        fifths.filterValues { it > 0 }.map { (key, count) -> "${key.name}:$count" }.toSet()

    companion object {
        /** The fifths at which a key is learned: its sticker is full. */
        const val LEARNED_AT = 5

        /** Nothing learned yet. */
        val EMPTY = ScaleProgress()

        /**
         * Reads what [encode] wrote, leniently as [NoteProgress.decode] does: null or empty is [EMPTY], an entry that is
         * not `NAME:count` or whose name is no key is dropped, a count is clamped to `0..LEARNED_AT`, and a zero is not kept.
         */
        fun decode(entries: Set<String>?): ScaleProgress {
            if (entries.isNullOrEmpty()) return EMPTY
            val fifths = entries.mapNotNull { entry ->
                val parts = entry.split(':')
                if (parts.size != 2) return@mapNotNull null
                val key = ScaleKey.entries.firstOrNull { it.name == parts[0] } ?: return@mapNotNull null
                val count = parts[1].toIntOrNull()?.coerceIn(0, LEARNED_AT) ?: return@mapNotNull null
                if (count > 0) key to count else null
            }.toMap()
            return ScaleProgress(fifths)
        }
    }
}
