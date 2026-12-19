// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.notes

/**
 * A count for each of some things as the settings keep it, one `"<name>:<count>"` string each: the sticker book's notes
 * ([NoteProgress]) and the scales game's things ([ScaleProgress], a set a kind) are stored alike and read back alike, leniently.
 */
internal object StoredCounts {

    /** `"<name>:<count>"` for every count above 0, [name] saying how a thing is written. */
    fun <K> encode(counts: Map<K, Int>, name: (K) -> String): Set<String> =
        counts.filterValues { it > 0 }.map { (key, count) -> "${name(key)}:$count" }.toSet()

    /**
     * Reads what [encode] wrote: null or empty is nothing, an entry that is not `name:count` or whose name [key] does not
     * know (it answers null) is dropped, a count is clamped to `0..most`, and a zero is not kept.
     */
    fun <K> decode(entries: Set<String>?, most: Int, key: (String) -> K?): Map<K, Int> {
        if (entries.isNullOrEmpty()) return emptyMap()
        return entries.mapNotNull { entry ->
            val parts = entry.split(':')
            if (parts.size != 2) return@mapNotNull null
            val thing = key(parts[0]) ?: return@mapNotNull null
            val count = parts[1].toIntOrNull()?.coerceIn(0, most) ?: return@mapNotNull null
            if (count > 0) thing to count else null
        }.toMap()
    }
}
