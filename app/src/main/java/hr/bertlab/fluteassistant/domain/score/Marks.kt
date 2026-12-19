// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.score

/** A mark on a written note's head (MusicXML's `notations/articulations`): staccato, accent, tenuto. */
enum class Articulation { STACCATO, ACCENT, TENUTO }

/** How loud from here (MusicXML's `direction/dynamics`), softest first: pp to ff, the six the child types. */
enum class Loudness { PP, P, MP, MF, F, FF }

/** A hairpin starting here (MusicXML's `direction/wedge`): louder or softer up to the next loudness mark. */
enum class Hairpin { CRESCENDO, DIMINUENDO }

/**
 * What a book prints on a note or a rest besides its pitch and length (since 2026-12-09, spec
 * `2026-12-09-flute-marks-and-dynamics-design.md`): its [articulations] (a rest has none), a [fermata], the [loudness]
 * that starts at it and a [hairpin] that starts at it. A hairpin has no end of its own: it runs to the next item with a
 * loudness or a hairpin, else to the tune's end. [NONE], the default everywhere, is a note of before.
 */
data class Marks(
    val articulations: Set<Articulation> = emptySet(),
    val fermata: Boolean = false,
    val loudness: Loudness? = null,
    val hairpin: Hairpin? = null,
) {
    /** True with no mark at all. */
    val isEmpty: Boolean get() = this == NONE

    /** These marks on a rest or a silence: no articulations. */
    val onRest: Marks get() = if (articulations.isEmpty()) this else copy(articulations = emptySet())

    /**
     * The marks of two items joined into one ([Line.order]: a tie typed with ⌒, a silence grown beside another): the
     * articulations are these, the loudness and the hairpin these or else [next]'s, the fermata either's.
     */
    fun joinedWith(next: Marks): Marks =
        if (next.isEmpty) this else Marks(articulations, fermata || next.fermata, loudness ?: next.loudness, hairpin ?: next.hairpin)

    /**
     * [joinedWith], with the articulations of both: two sets of marks read for one note (a direction's and the note's own,
     * a chord's notes').
     */
    fun unitedWith(other: Marks): Marks = joinedWith(other).let { it.copy(articulations = articulations + other.articulations) }

    /**
     * The marks one written piece of an item with these marks carries, as a book prints them: the articulations, the
     * loudness and the hairpin on the [first] piece, the fermata on the [last], none on any other.
     */
    fun onPiece(first: Boolean, last: Boolean): Marks = when {
        isEmpty || first && last -> this
        first -> copy(fermata = false)
        last -> if (fermata) Marks(fermata = true) else NONE
        else -> NONE
    }

    companion object {
        val NONE = Marks()
    }
}

/** A hairpin from line item [from] to the item it ends at, [to] (the next with a loudness mark or a hairpin), or to the tune's end (null). */
data class HairpinSpan(val from: Int, val to: Int?, val kind: Hairpin)

/**
 * The hairpins of [items], a line in order: each runs from its item to the next item with a loudness mark or a hairpin,
 * else to the end (the spec's "a hairpin has no end of its own"), so erasing the mark it ended at carries it on to the next
 * or the end. The one walk: the staff draws these (`ui/flute/StaffStickers`) and Play sounds them (`domain/perform/Levels`).
 */
fun hairpins(items: List<LineItem>): List<HairpinSpan> {
    val spans = ArrayList<HairpinSpan>()
    var next: Int? = null
    for (at in items.indices.reversed()) {
        val marks = items[at].marks
        marks.hairpin?.let { spans += HairpinSpan(at, next, it) }
        if (marks.loudness != null || marks.hairpin != null) next = at
    }
    return spans.asReversed()
}
