// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.notes

import hr.bertlab.fluteassistant.domain.scales.Mode
import hr.bertlab.fluteassistant.domain.scales.Scale
import hr.bertlab.fluteassistant.domain.scales.Span
import kotlin.random.Random

/** One round of the scales game: the [scale] (tonic, mode, span, shape) of one [item], as [ScaleChoice.turns] draws it. */
data class ScaleTurn(val item: ScaleItem, val scale: Scale)

/**
 * What the child picked to practise in the scales game (since 2026-12-04, spec `2026-12-04-scales-lighter-pick-design.md`, "What
 * can be chosen" and "How far"; it was keys, scale and/or arpeggio, forms and one range for all on 2026-12-03): the chosen
 * [items] of the four kinds, which [forms] a minor scale takes, and each thing's range ([ranges], only those she moved from the
 * first: [rangeOf]). At least one thing stays chosen over all four pages together and at least one form, and the forms hold
 * only what the picker offers ([FORMS]); a page may be empty.
 *
 * The turns are worked out in a fixed order ([ScaleItems.ALL]'s, forms as [FORMS] lists them), never in the order the sets
 * happen to iterate: SharedPreferences hands sets back in no order, and a round drawn from a seed must replay.
 */
data class ScaleChoice(val items: Set<ScaleItem>, val forms: Set<Mode>, val ranges: Map<ScaleItem, Span> = emptyMap()) {

    init {
        require(items.isNotEmpty() && forms.isNotEmpty()) { "a scales choice keeps at least one thing and one form: $this" }
        require(FORMS.containsAll(forms)) { "a form the picker does not offer: $this" }
    }

    /** The chosen things in Pick's order (scales, arpeggios, chromatic scales, sevenths, each page in its order): the turns and Pick's beads go by it. */
    val inOrder: List<ScaleItem> get() = ScaleItems.ALL.filter { it in items }

    /** The chosen things of [kind], in its page's order. */
    fun of(kind: ScaleKind): List<ScaleItem> = ScaleItems.of(kind).filter { it in items }

    /** [item] switched on or off; the last thing chosen, of any kind, stays on ([toggledKeepingOne]). Its range is kept either way. */
    fun toggled(item: ScaleItem): ScaleChoice = copy(items = items.toggledKeepingOne(item))

    /** [mode] switched on or off; the last form stays on, and a mode that is no minor form changes nothing. */
    fun toggledForm(mode: Mode): ScaleChoice = if (mode in FORMS) copy(forms = forms.toggledKeepingOne(mode)) else this

    /** How far [item] goes: its stored range if it can take it, else its first (one octave). */
    fun rangeOf(item: ScaleItem): Span = ranges[item]?.takeIf { it in item.spans } ?: item.spans.first()

    /**
     * [item] one range further, and round again to its first after its furthest. A thing back at its first keeps no entry, as a
     * progress keeps no zero, so two choices that mean the same are equal.
     */
    fun further(item: ScaleItem): ScaleChoice {
        val next = item.spans[(item.spans.indexOf(rangeOf(item)) + 1) % item.spans.size]
        return copy(ranges = if (next == item.spans.first()) ranges - item else ranges + (item to next))
    }

    /**
     * [item]'s turns over its range: one, but a minor key's scale one for each chosen form, in [FORMS]' order (a minor's arpeggio
     * is one, the natural minor's, whatever the forms).
     */
    fun turnsOf(item: ScaleItem): List<ScaleTurn> {
        val span = rangeOf(item)
        if (item !is KeyScale || !item.minor) return listOf(ScaleTurn(item, item.scale(span)))
        return FORMS.filter { it in forms }.map { form -> ScaleTurn(item, item.scale(span, form)) }
    }

    /**
     * The round the name button starts after [turn] (2026-12-04, spec `2026-12-04-scales-lighter-pick-design.md`, "How far"): the
     * same thing in the same form at the range this choice holds for it now, never drawn, so a minor's harmonic round goes on as the
     * harmonic. A form this choice no longer holds gives the thing's first turn, so the turn and the choice never have to agree.
     */
    fun again(turn: ScaleTurn): ScaleTurn {
        val turns = turnsOf(turn.item)
        return turns.firstOrNull { it.scale.mode == turn.scale.mode } ?: turns.first()
    }

    /** Every turn this choice allows, in Pick's order ([inOrder]). */
    fun turns(): List<ScaleTurn> = inOrder.flatMap(::turnsOf)

    /**
     * The turn after [previous]: drawn with [random] among [turns] but [previous], when that leaves one; with a single
     * turn it comes again, and a [previous] this choice no longer holds (the choice changed) leaves them all.
     */
    fun next(previous: ScaleTurn?, random: Random): ScaleTurn {
        val all = turns()
        val others = previous?.let { all - it } ?: all
        return (if (all.size > 1) others else all).random(random)
    }

    /** The stored names of the chosen things of [kind] (a set: the store keeps no order, and [turns] asks for none). */
    fun encode(kind: ScaleKind): Set<String> = items.filter { it.kind == kind }.mapTo(mutableSetOf()) { it.storedName }

    /** The form names stored under `scale_forms`. */
    fun encodeForms(): Set<String> = forms.mapTo(mutableSetOf()) { it.name }

    /** `"<KIND>/<storedName>:<SPAN>"` for each thing not at its first range, chosen or not: what is stored under `scale_ranges`. */
    fun encodeRanges(): Set<String> = ranges.keys.filter { rangeOf(it) != it.spans.first() }
        .mapTo(mutableSetOf()) { "${it.kind.name}$KIND_END${it.storedName}$NAME_END${rangeOf(it).name}" }

    companion object {
        // FORMS stays above DEFAULT: its init reads it while the companion is still being set up.
        /** The forms of the minor the picker offers, in its order. */
        val FORMS = listOf(Mode.NATURAL_MINOR, Mode.HARMONIC_MINOR, Mode.MELODIC_MINOR)

        /** A fresh install: G major's scale, in the natural minor's form, one octave (no range stored). */
        val DEFAULT = ScaleChoice(setOf(KeyScale(ScaleKey.G_MAJOR)), setOf(Mode.NATURAL_MINOR))

        private const val KIND_END = '/'
        private const val NAME_END = ':'

        /**
         * Reads what the `encode` functions wrote, leniently as the practice notes are read. A kind's set never stored (null, or
         * no entry in [chosen]) is its page of [DEFAULT] (G major's scale for the scales, nothing for the others); a stored set
         * is read as it is, a name its page does not know dropped, one stored empty staying empty; and only when all four come
         * out empty is the choice [DEFAULT]'s. Forms as before: a name that is no minor form is dropped, and none left is
         * [DEFAULT]'s. A range entry that does not parse, names no thing, names a range the thing cannot take, or names its
         * first is dropped. Names are looked up in the lists, never `valueOf`.
         */
        fun decode(chosen: Map<ScaleKind, Set<String>?>, forms: Set<String>?, ranges: Set<String>?): ScaleChoice = ScaleChoice(
            items = ScaleKind.entries.flatMap { kind ->
                val stored = chosen[kind]
                if (stored == null) DEFAULT.of(kind) else ScaleItems.of(kind).filter { it.storedName in stored }
            }.toSet().ifEmpty { DEFAULT.items },
            forms = FORMS.filter { it.name in forms.orEmpty() }.toSet().ifEmpty { DEFAULT.forms },
            ranges = ranges.orEmpty().mapNotNull(::rangeEntry).toMap(),
        )

        /** One `"<KIND>/<storedName>:<SPAN>"` entry as a thing and its range, or null for one [decode] drops. */
        private fun rangeEntry(entry: String): Pair<ScaleItem, Span>? {
            val parts = entry.split(NAME_END)
            if (parts.size != 2) return null
            val names = parts[0].split(KIND_END)
            if (names.size != 2) return null
            val kind = ScaleKind.entries.firstOrNull { it.name == names[0] } ?: return null
            val item = ScaleItems.named(kind, names[1]) ?: return null
            val span = Span.entries.firstOrNull { it.name == parts[1] } ?: return null
            return (item to span).takeIf { span in item.spans && span != item.spans.first() }
        }
    }
}
