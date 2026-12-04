// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.notes

import hr.bertlab.fluteassistant.domain.scales.Mode
import hr.bertlab.fluteassistant.domain.scales.Scale
import hr.bertlab.fluteassistant.domain.scales.Shape
import hr.bertlab.fluteassistant.domain.scales.Span
import kotlin.random.Random

/** One round of the scales game: the [scale] (tonic, mode, span, shape) of one [key], as [ScaleChoice.turns] draws it. */
data class ScaleTurn(val key: ScaleKey, val scale: Scale)

/**
 * What the child picked to practise in the scales game (spec `2026-12-03-notes-scales-game-design.md`, "Pick"): the
 * [keys], what to [play] of each (a scale, an arpeggio or both), which [forms] a minor scale takes and how far the
 * scale climbs ([span]). Each part is never empty and holds only what the picker offers ([PLAYS], [FORMS]): the toggles
 * keep the last one, [decode] falls back to the default for a part with nothing readable in it.
 *
 * The turns are worked out in a fixed order (keys as [ScaleKey] lists them, each key's scales before its arpeggio, forms
 * as [FORMS] lists them), never in the order the sets happen to iterate: SharedPreferences hands sets back in no order,
 * and a round drawn from a seed must replay.
 */
data class ScaleChoice(val keys: Set<ScaleKey>, val play: Set<Shape>, val forms: Set<Mode>, val span: Span) {

    init {
        require(keys.isNotEmpty() && play.isNotEmpty() && forms.isNotEmpty()) { "a scales choice keeps at least one of each: $this" }
        require(PLAYS.containsAll(play) && FORMS.containsAll(forms)) { "a play or a form the picker does not offer: $this" }
    }

    /** The chosen keys in the picker's order, majors then minors ([ScaleKey]'s): what the turns and Pick's beads go by. */
    val keysInOrder: List<ScaleKey> get() = ScaleKey.entries.filter { it in keys }

    /** [key] switched on or off; the last key stays on ([toggledKeepingOne]). */
    fun toggledKey(key: ScaleKey): ScaleChoice = copy(keys = keys.toggledKeepingOne(key))

    /** [shape] switched on or off; the last play stays on, and a shape the picker does not offer changes nothing. */
    fun toggledPlay(shape: Shape): ScaleChoice = if (shape in PLAYS) copy(play = play.toggledKeepingOne(shape)) else this

    /** [mode] switched on or off; the last form stays on, and a mode that is no minor form changes nothing. */
    fun toggledForm(mode: Mode): ScaleChoice = if (mode in FORMS) copy(forms = forms.toggledKeepingOne(mode)) else this

    fun withSpan(span: Span): ScaleChoice = copy(span = span)

    /**
     * Every turn this choice allows, in a fixed order. A major key gives a scale and/or an arpeggio, [forms] ignored. A
     * minor key gives one scale for each chosen form and, whatever the forms, one arpeggio (the natural minor's: an
     * arpeggio does not change with the form). Each starts on [ScaleKey.tonicFor] the [span].
     */
    fun turns(): List<ScaleTurn> = keysInOrder.flatMap { key ->
        PLAYS.filter { it in play }.flatMap { shape ->
            modesOf(key, shape).map { mode -> ScaleTurn(key, Scale(key.tonicFor(span), mode, span, shape)) }
        }
    }

    /**
     * The turn after [previous]: drawn with [random] among [turns] but [previous], when that leaves one; with a single
     * turn it comes again, and a [previous] this choice no longer holds (the choice changed) leaves them all.
     */
    fun next(previous: ScaleTurn?, random: Random): ScaleTurn {
        val all = turns()
        val others = previous?.let { all - it } ?: all
        return (if (all.size > 1) others else all).random(random)
    }

    /** The key names stored under `scale_keys` (a set: the store keeps no order, and [turns] asks for none). */
    fun encodeKeys(): Set<String> = keys.mapTo(mutableSetOf()) { it.name }

    /** The play names stored under `scale_play`. */
    fun encodePlay(): Set<String> = play.mapTo(mutableSetOf()) { it.name }

    /** The form names stored under `scale_forms`. */
    fun encodeForms(): Set<String> = forms.mapTo(mutableSetOf()) { it.name }

    /** The span's name, stored under `scale_span`. */
    fun encodeSpan(): String = span.name

    private fun modesOf(key: ScaleKey, shape: Shape): List<Mode> = when {
        !key.minor -> listOf(Mode.MAJOR)
        shape == Shape.ARPEGGIO -> listOf(Mode.NATURAL_MINOR)
        else -> FORMS.filter { it in forms }
    }

    companion object {
        // PLAYS and FORMS stay above DEFAULT: its init reads them while the companion is still being set up.
        /** What the picker offers to play, in its order. */
        val PLAYS = listOf(Shape.SCALE, Shape.ARPEGGIO)

        /** The forms of the minor the picker offers, in its order. */
        val FORMS = listOf(Mode.NATURAL_MINOR, Mode.HARMONIC_MINOR, Mode.MELODIC_MINOR)

        /** A fresh install: G major, as a scale, in the natural minor's form, over one octave. */
        val DEFAULT = ScaleChoice(setOf(ScaleKey.G_MAJOR), setOf(Shape.SCALE), setOf(Mode.NATURAL_MINOR), Span.OCTAVE)

        /**
         * Reads what the `encode` functions wrote, leniently as the practice notes are read: a name that is no key, play,
         * form or span (or one of the wrong kind: `CHROMATIC` as a play, `MAJOR` as a form) is dropped, and a part left
         * with nothing, or never stored (null), is [DEFAULT]'s. Looks names up in the lists, never `valueOf`.
         */
        fun decode(keys: Set<String>?, play: Set<String>?, forms: Set<String>?, span: String?): ScaleChoice = ScaleChoice(
            keys = ScaleKey.entries.filter { it.name in keys.orEmpty() }.toSet().ifEmpty { DEFAULT.keys },
            play = PLAYS.filter { it.name in play.orEmpty() }.toSet().ifEmpty { DEFAULT.play },
            forms = FORMS.filter { it.name in forms.orEmpty() }.toSet().ifEmpty { DEFAULT.forms },
            span = Span.entries.firstOrNull { it.name == span } ?: DEFAULT.span,
        )
    }
}
