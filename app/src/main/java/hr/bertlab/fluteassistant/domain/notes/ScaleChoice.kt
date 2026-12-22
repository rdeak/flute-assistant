// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.notes

import hr.bertlab.fluteassistant.domain.scales.Mode
import hr.bertlab.fluteassistant.domain.scales.Scale
import hr.bertlab.fluteassistant.domain.scales.Span

/** One round of the scales game: the [scale] (tonic, mode, span, shape) of one [item], as [ScaleChoice.turnOf] makes it. */
data class ScaleTurn(val item: ScaleItem, val scale: Scale)

/**
 * How the scales game plays the thing whose sticker she taps (since 2026-12-22, spec `2026-12-22-scales-tap-to-play-design.md`: what she
 * taps is what she plays; from 2026-12-03 until then it also held a list of chosen things, which the rounds were drawn from): the one
 * [form] of the minor every minor scale takes, one of [FORMS], and how far each thing goes ([ranges], only those she moved from the first:
 * [rangeOf]).
 */
data class ScaleChoice(val form: Mode, val ranges: Map<ScaleItem, Span> = emptyMap()) {

    init {
        require(form in FORMS) { "a form the stickers' page does not offer: $this" }
    }

    /** This with [mode] as the one form; a mode that is no minor form changes nothing. */
    fun withForm(mode: Mode): ScaleChoice = if (mode in FORMS) copy(form = mode) else this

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
     * The round of [item] over its range, a minor key's scale in [form]: the chosen one, or the one the round already has (the name
     * button's, so a harmonic round goes on as the harmonic). Everything else takes no form ([ScaleItem.scale]).
     */
    fun turnOf(item: ScaleItem, form: Mode = this.form): ScaleTurn = ScaleTurn(item, item.scale(rangeOf(item), form))

    /** The form's name, stored under `scale_forms`: a set, as the builds that let several be on together wrote it. */
    fun encodeForms(): Set<String> = setOf(form.name)

    /** `"<KIND>/<storedName>:<SPAN>"` for each thing not at its first range: what is stored under `scale_ranges`. */
    fun encodeRanges(): Set<String> = ranges.keys.filter { rangeOf(it) != it.spans.first() }
        .mapTo(mutableSetOf()) { "${it.kind.name}$KIND_END${it.storedName}$NAME_END${rangeOf(it).name}" }

    companion object {
        // FORMS stays above DEFAULT: its init reads it while the companion is still being set up.
        /** The forms of the minor the scales' stickers offer, in their order. */
        val FORMS = listOf(Mode.NATURAL_MINOR, Mode.HARMONIC_MINOR, Mode.MELODIC_MINOR)

        /** A fresh install: the natural minor, everything over one octave (no range stored). */
        val DEFAULT = ScaleChoice(Mode.NATURAL_MINOR)

        private const val KIND_END = '/'
        private const val NAME_END = ':'

        /**
         * Reads what the `encode` functions wrote, leniently as the practice notes are read. The form is the first of [FORMS] among the
         * stored names, as a phone from before 2026-12-22 may hold several; none stored, or none this build knows, is [DEFAULT]'s. A
         * range entry that does not parse, names no thing, names a range the thing cannot take, or names its first is dropped. Names
         * are looked up in the lists, never `valueOf`.
         */
        fun decode(forms: Set<String>?, ranges: Set<String>?): ScaleChoice = ScaleChoice(
            form = FORMS.firstOrNull { it.name in forms.orEmpty() } ?: DEFAULT.form,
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
