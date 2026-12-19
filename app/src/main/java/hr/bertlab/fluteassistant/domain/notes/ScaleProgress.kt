// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.notes

/**
 * How well the child knows each thing of the scales game ([ScaleItem]: since 2026-12-04 a key's scale and its arpeggio are two
 * stickers, filled by their own rounds, where a key's one sticker filled from both before), as fifths of its sticker: a round
 * with every note heard and none shown fills a fifth, a round with a shown note takes one back (never below empty), a round with
 * a note the phone did not hear but none shown leaves it as it was, and a thing at [LEARNED_AT] is learned for good (a round no
 * longer changes it, as a known note of [NoteProgress] loses nothing). A thing never met is simply absent and a count of
 * zero is never kept, so two progresses that mean the same are equal. Never reset: the scales game's own stickers, apart
 * from the notes' sticker book.
 */
data class ScaleProgress(val fifths: Map<ScaleItem, Int> = emptyMap()) {

    /** The fifths of [item]'s sticker, 0 when it has none. */
    fun fifthsOf(item: ScaleItem): Int = fifths[item] ?: 0

    /** Whether [item]'s sticker is full. */
    fun isLearned(item: ScaleItem): Boolean = fifthsOf(item) >= LEARNED_AT

    /**
     * The progress after a round of [item]: a fifth less when a note was [shown]; else, when a note went [unheard] (the phone
     * did not hear it and took it as played), the same, neither more nor less (the user's ruling of 2026-12-03: a skipped
     * note must not earn a fifth in a memory game, and the phone's miss must not cost one); else a fifth more. A learned thing
     * keeps its fifths.
     */
    fun afterRound(item: ScaleItem, shown: Boolean, unheard: Boolean = false): ScaleProgress {
        if (isLearned(item)) return this
        if (!shown && unheard) return this
        val now = if (shown) fifthsOf(item) - 1 else fifthsOf(item) + 1
        return if (now <= 0) ScaleProgress(fifths - item) else ScaleProgress(fifths + (item to now))
    }

    /** `"<storedName>:<fifths>"` for every thing of [kind] above 0: the shape stored in the settings, one set a kind. */
    fun encode(kind: ScaleKind): Set<String> = StoredCounts.encode(fifths.filterKeys { it.kind == kind }) { it.storedName }

    companion object {
        /** The fifths at which a thing is learned: its sticker is full. */
        const val LEARNED_AT = 5

        /** Nothing learned yet. */
        val EMPTY = ScaleProgress()

        /**
         * Reads what [encode] wrote, a set for each kind, leniently as [NoteProgress.decode] does: a kind never stored (null, or
         * no entry) or stored empty has nothing, an entry that is not `name:count` or whose name its kind's page does not know is
         * dropped, a count is clamped to `0..LEARNED_AT`, and a zero is not kept. The scales' set is `scale_progress`, which
         * held each key's one sticker on 2026-12-03: it reads as the scales' stickers.
         */
        fun decode(stored: Map<ScaleKind, Set<String>?>): ScaleProgress = ScaleProgress(
            ScaleKind.entries.flatMap { kind ->
                StoredCounts.decode(stored[kind], LEARNED_AT) { name -> ScaleItems.named(kind, name) }.toList()
            }.toMap(),
        )
    }
}
