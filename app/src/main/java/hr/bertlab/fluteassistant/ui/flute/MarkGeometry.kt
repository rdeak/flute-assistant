// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.domain.engrave.BeamedPiece
import hr.bertlab.fluteassistant.domain.engrave.LineMark
import hr.bertlab.fluteassistant.domain.engrave.StaffLine
import hr.bertlab.fluteassistant.domain.engrave.StepPart
import hr.bertlab.fluteassistant.domain.notes.StaffNotes
import hr.bertlab.fluteassistant.domain.score.Articulation
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.Loudness
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.ui.common.MusicSymbols
import kotlin.math.abs

/**
 * Where the marks stand on the flute's staff and how much room they need under it (since 2026-12-09, spec
 * `2026-12-09-flute-marks-and-dynamics-design.md`, "The staff" and "The room under the staff"), in the staff's dp at
 * scale 1, as [StaffGeometry]. Every number is a first value, to be looked at on the A55.
 *
 * Stems are always up, so staccato and tenuto stand under the head, staccato nearest, each in a space when it falls on a
 * staff line; an accent under the staff, or under the head and its marks when that is lower; the fermata over the stem or
 * the staff, whichever is higher. pp to ff stand on one line under the staff, [LOUD_OVER_NAMES] over the names' top,
 * which moves down by the room under the staff ([under]); a hairpin is drawn on that line. A tune with nothing under the
 * staff needs no room, and is drawn as before.
 */
internal object MarkGeometry {
    /** The marks at the heads' em; pp to ff at three quarters of the staff's (drawing 2's sizes). */
    const val MARK_SHARE = StaffGeometry.HEAD_SHARE
    const val LOUD_SHARE = 0.75f

    /** A staff space at the marks' size, and at the loudness marks'. */
    const val MARK_SPACE = StaffGeometry.LINE_GAP * MARK_SHARE
    const val LOUD_SPACE = StaffGeometry.LINE_GAP * LOUD_SHARE

    /** The air between a head and the first mark under it, between two marks, and the accent's top under the staff's bottom line. */
    const val MARK_AIR = 2.2f
    const val MARKS_APART = 2f
    const val ACCENT_UNDER_STAFF = 4f

    /** A staccato or tenuto whose middle comes this near a line moves to the middle of the space under it. */
    const val LINE_DODGE = 3.2f

    /** The air under a fermata's foot, over the stem or the staff. */
    const val FERMATA_AIR = 4f

    /**
     * pp to ff's baseline over the names' top: 12, so the deepest of them (mf) keeps [NAMES_AIR] over the names (the plan's
     * first value, 11, left mf 2.1 dp over them).
     */
    const val LOUD_OVER_NAMES = 12f

    /**
     * A hairpin: its middle [HAIRPIN_OVER_BASE] over the loudness line's baseline, [HAIRPIN_OPEN] open at its wide end,
     * ending [HAIRPIN_END_AIR] before the next mark, and starting [HAIRPIN_LEAD] before its head when its item has no
     * loudness mark.
     */
    const val HAIRPIN_OVER_BASE = 6.5f
    const val HAIRPIN_OPEN = 12f
    const val HAIRPIN_END_AIR = 3f
    const val HAIRPIN_LEAD = 6f

    /** A hairpin's stroke, and the least length it is drawn at: one with less room between its marks is drawn this long, centered. */
    const val HAIRPIN_WIDTH = 1.6f
    const val HAIRPIN_LEAST = 8f

    /**
     * Under a slur the marks stand inside it (the spec's "my call"): a slur whose end head has marks starts or ends
     * [SLUR_UNDER_MARKS] under their foot, and the room under the staff counts [SLUR_ROOM] for a slur under a note, its
     * marks or a loudness mark, which then stands under the slur.
     */
    const val SLUR_UNDER_MARKS = 2.5f
    const val SLUR_ROOM = 10f

    /** Nothing under the staff comes within [NAMES_AIR] of the names; the staff stands at most [UNDER_MOST] higher for it. */
    const val NAMES_AIR = 3f
    const val UNDER_MOST = 24f

    /** The font's symbol for [articulation], hanging under its baseline. */
    fun symbol(articulation: Articulation): String = when (articulation) {
        Articulation.STACCATO -> MusicSymbols.STACCATO_BELOW
        Articulation.ACCENT -> MusicSymbols.ACCENT_BELOW
        Articulation.TENUTO -> MusicSymbols.TENUTO_BELOW
    }

    /** The font's symbol for [loudness]. */
    fun symbol(loudness: Loudness): String = when (loudness) {
        Loudness.PP -> MusicSymbols.DYNAMIC_PP
        Loudness.P -> MusicSymbols.DYNAMIC_P
        Loudness.MP -> MusicSymbols.DYNAMIC_MP
        Loudness.MF -> MusicSymbols.DYNAMIC_MF
        Loudness.F -> MusicSymbols.DYNAMIC_F
        Loudness.FF -> MusicSymbols.DYNAMIC_FF
    }

    /** How tall [articulation] is drawn: it hangs from its top, its baseline. */
    fun markHeight(articulation: Articulation): Float = MARK_SPACE * when (articulation) {
        Articulation.STACCATO -> MusicSymbols.STACCATO_DROP
        Articulation.ACCENT -> MusicSymbols.ACCENT_DROP
        Articulation.TENUTO -> MusicSymbols.TENUTO_DROP
    }

    /** How far [loudness]'s mark reaches over its baseline, and under it. */
    fun loudRise(loudness: Loudness): Float = LOUD_SPACE * when (loudness) {
        Loudness.PP, Loudness.P, Loudness.MP -> MusicSymbols.P_RISE
        Loudness.MF -> MusicSymbols.MF_RISE
        Loudness.F, Loudness.FF -> MusicSymbols.F_RISE
    }

    fun loudDrop(loudness: Loudness): Float = LOUD_SPACE * when (loudness) {
        Loudness.PP, Loudness.P, Loudness.MP -> MusicSymbols.P_DROP
        Loudness.MF -> MusicSymbols.MF_DROP
        Loudness.F, Loudness.FF -> MusicSymbols.F_DROP
    }

    /** Where [loudness]'s ink starts and ends from its origin, in the staff's dp. */
    fun loudInk(loudness: Loudness): MusicSymbols.LoudInk {
        val ink = when (loudness) {
            Loudness.PP -> MusicSymbols.PP_INK
            Loudness.P -> MusicSymbols.P_INK
            Loudness.MP -> MusicSymbols.MP_INK
            Loudness.MF -> MusicSymbols.MF_INK
            Loudness.F -> MusicSymbols.F_INK
            Loudness.FF -> MusicSymbols.FF_INK
        }
        return MusicSymbols.LoudInk(ink.left * LOUD_SPACE, ink.right * LOUD_SPACE)
    }

    /** The fermata's width, centered over its head. */
    fun fermataWidth(): Float = MARK_SPACE * MusicSymbols.FERMATA_WIDTH

    /** The fermata's height, foot to top. */
    fun fermataHeight(): Float = MARK_SPACE * (MusicSymbols.FERMATA_RISE + MusicSymbols.FERMATA_DROP)

    /**
     * Each mark under [item]'s head and the y of its middle, nearest first: staccato, tenuto, then the accent. A staccato
     * or tenuto whose middle comes within [LINE_DODGE] of a line it would cross stands in the middle of the space under
     * that line; the accent stands under the staff, or under what is over it when that is lower. None for a silence (a
     * rest carries none) or a breath.
     */
    fun underMarks(item: LineItem): List<Pair<Articulation, Float>> {
        if (item !is Sounding || item.marks.articulations.isEmpty()) return emptyList()
        val articulations = item.marks.articulations
        val head = StaffGeometry.yOf(item.pitch.place)
        val lines = STAFF_LINES + StaffNotes.ledgerLinesFor(item.pitch.place).map(StaffGeometry::yOf)
        val placed = mutableListOf<Pair<Articulation, Float>>()
        var top = head + StaffGeometry.HEAD_RY + MARK_AIR
        for (articulation in listOf(Articulation.STACCATO, Articulation.TENUTO)) {
            if (articulation !in articulations) continue
            val half = markHeight(articulation) / 2
            var middle = top + half
            lines.firstOrNull { abs(it - middle) < LINE_DODGE }?.let { line -> middle = line + StaffGeometry.STEP }
            placed += articulation to middle
            top = middle + half + MARKS_APART
        }
        if (Articulation.ACCENT in articulations) {
            val accentTop = maxOf(top, StaffGeometry.BOTTOM_LINE_Y + ACCENT_UNDER_STAFF)
            placed += Articulation.ACCENT to accentTop + markHeight(Articulation.ACCENT) / 2
        }
        return placed
    }

    /**
     * The top of [item]'s fermata: its foot [FERMATA_AIR] over its stem's top (stems are up) or the staff's top line,
     * whichever is higher; a rest's over the staff. None without one, and none on a breath. Under a beam the stem is drawn up
     * to the beam: [beam] is how high the beam stands over the fermata (`fermataBeams`), and the fermata stands over that
     * where it is higher than the note's own stem (since 2026-12-22: it stood through the grown stem, under the beam).
     */
    fun fermataTop(item: LineItem, beam: Float? = null): Float? {
        if (item == Breath || !item.marks.fermata) return null
        val staffTop = StaffGeometry.TOP_LINE_Y - StaffGeometry.LINE_WIDTH / 2
        val over = when (item) {
            is Sounding -> minOf(ownStemTop(item), staffTop, beam ?: Float.POSITIVE_INFINITY)
            else -> staffTop
        }
        return over - FERMATA_AIR - fermataHeight()
    }

    /** The top of [note]'s own stem, [StaffGeometry.STEM_REACH] over its head, to the stem's edge. */
    private fun ownStemTop(note: Sounding): Float = StaffGeometry.yOf(note.pitch.place) - StaffGeometry.STEM_REACH - StaffGeometry.STEM_WIDTH / 2

    /**
     * The top of the highest own stem among [pieces], a beam's, in [tune]: no beam stands higher over its notes
     * ([StaffGeometry.beamLine] runs through its higher end's own top, or flat at the group's highest), wherever the row
     * puts its stems.
     */
    fun highestStemTop(pieces: Collection<BeamedPiece>, tune: List<LineItem>): Float = pieces.minOf { ownStemTop(tune[it.step] as Sounding) }

    /**
     * The highest of [tune]'s fermatas' tops ([fermataTop]); none without one. Asked before the row is laid out (the room
     * over the staff sets the staff's size), so with [line], the tune's, a fermata over a note whose last piece is under a
     * beam is counted over its group's highest own stem ([highestStemTop]).
     */
    fun highestFermata(tune: List<LineItem>, line: StaffLine? = null): Float? {
        val beamed = HashMap<Int, Float>()
        if (line != null) {
            val last = line.marks.filterIsInstance<LineMark.Step>().associate { step -> step.index to step.parts.count { it is StepPart.Length } - 1 }
            for (beam in line.beams) {
                val top = highestStemTop(beam.pieces, tune)
                for (piece in beam.pieces) if (piece.piece == last[piece.step]) beamed[piece.step] = top
            }
        }
        return tune.withIndex().mapNotNull { (at, item) -> fermataTop(item, beamed[at]) }.minOrNull()
    }

    /** pp to ff's baseline with [under] of room under the staff: [LOUD_OVER_NAMES] over the names' top, which moves down by it. */
    fun loudBaseline(under: Float): Float = StaffGeometry.NAMES_TOP + under - LOUD_OVER_NAMES

    /** The top of a hairpin on the loudness line with [under] of room under the staff. */
    fun hairpinTop(under: Float): Float = loudBaseline(under) - HAIRPIN_OVER_BASE - HAIRPIN_OPEN / 2

    /** The staff's five lines' heights, which a mark under a head keeps off ([underMarks]). */
    private val STAFF_LINES = StaffNotes.LINE_POSITIONS.map(StaffGeometry::yOf)

    /** The foot of the lowest mark under [item]'s head; none without one. */
    fun marksFoot(item: LineItem): Float? = marksFoot(underMarks(item))

    /** The foot of the lowest of the marks [placed] under a head ([underMarks]); none without one. */
    fun marksFoot(placed: List<Pair<Articulation, Float>>): Float? = placed.maxOfOrNull { (articulation, middle) -> middle + markHeight(articulation) / 2 }

    /**
     * The lowest [item] draws under the staff's middle: the bottom line, its head and its marks under it, and when it is
     * under a slur ([slurred]) the slur's room under those.
     */
    fun lowest(item: LineItem, slurred: Boolean = false): Float {
        val line = StaffGeometry.BOTTOM_LINE_Y + StaffGeometry.LINE_WIDTH / 2
        if (item !is Sounding) return line
        val head = StaffGeometry.yOf(item.pitch.place) + StaffGeometry.HEAD_RY
        val low = maxOf(head, marksFoot(item) ?: head) + if (slurred) SLUR_ROOM else 0f
        return maxOf(line, low)
    }

    /** Whether the item at [at] of [tune] is under a slur: joined to the note before it, or the next note joined to it. */
    private fun slurred(tune: List<LineItem>, at: Int): Boolean =
        tune[at] is Sounding && ((tune[at] as Sounding).slurred || (tune.getOrNull(at + 1) as? Sounding)?.slurred == true)

    /**
     * The room [tune] needs under the staff: what its marks need to keep [NAMES_AIR] over the names, and what the loudness
     * line needs to stand under the notes and marks over it (a loudness mark under its own item, a hairpin under every item
     * it runs under: from its item, or from just after its item's loudness mark, to the next item with a loudness mark or a
     * hairpin, or to the end); under a slur, the slur's room under them ([SLUR_ROOM]), the slur keeping
     * [StaffGeometry.SLUR_PILL_AIR] over the names; none with nothing under the staff, at most [UNDER_MOST].
     */
    fun under(tune: List<LineItem>): Float {
        val lineAtNone = loudBaseline(0f)
        var need = 0f
        var hairpin = false // a hairpin runs under this item
        for ((at, item) in tune.withIndex()) {
            val marks = item.marks
            if (marks.loudness != null || marks.hairpin != null) hairpin = marks.hairpin != null
            val slurred = slurred(tune, at)
            marksFoot(item)?.let { foot ->
                val air = if (slurred) SLUR_ROOM + StaffGeometry.SLUR_PILL_AIR else NAMES_AIR
                need = maxOf(need, foot + air - StaffGeometry.NAMES_TOP)
            }
            if (marks.loudness == null && !hairpin) continue
            val lowest = lowest(item, slurred) + MARK_AIR
            marks.loudness?.let { need = maxOf(need, lowest + loudRise(it) - lineAtNone) }
            if (hairpin && marks.loudness == null) need = maxOf(need, lowest - hairpinTop(0f))
        }
        return need.coerceIn(0f, UNDER_MOST)
    }
}
