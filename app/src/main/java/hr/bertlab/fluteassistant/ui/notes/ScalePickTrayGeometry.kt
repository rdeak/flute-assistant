// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import hr.bertlab.fluteassistant.domain.notes.ScaleItem
import hr.bertlab.fluteassistant.domain.notes.ScaleKind
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import hr.bertlab.fluteassistant.ui.common.SidewaysGeometry
import kotlin.math.ceil
import kotlin.math.round

/**
 * Which bead stands in which row of the scales game's Pick button (2026-12-08, spec
 * `2026-12-08-scales-bigger-staff-and-pick-tray-design.md`, "The tray" and "A phone on its side"). Plain lists of cells and plain
 * numbers in dp, so the JVM tests pin them and the screens only read them.
 *
 * Every chosen thing is a bead. The kinds stand in [ScaleKind]'s order, each led by its emoji, its [KindMark]. A kind with nothing
 * chosen has no mark.
 *
 * Upright ([tray]) the beads are 20 dp, in one or two rows: the button's own height. A choice that needs a third row at 20 dp is laid
 * out again with beads of 16 dp, in as many rows as it needs. The button grows by how much those rows are taller than two rows of 20 dp
 * ([growth]): 13 dp for three rows of 16. A kind that fits a row, but not what is left of the row before it, starts the next row. A
 * kind longer than a row goes on in the next, which begins with a bead. A mark never ends a row: it moves to the next with its first
 * bead. Nothing chosen is left out.
 *
 * On a phone's side ([corner]) the button is a narrow column in the corner. Each kind has a row of its own, its mark first. It goes
 * on under it in rows of beads only, which stand under the kind's first bead. The beads are the largest of 20, 16 and 12 dp at which
 * everything fits the room given. Where even 12 dp do not hold everything, the rows that fit are shown and the plain bead [More]
 * ends the last. That is the summary, where Again shares the column, at 360 dp tall: thirteen things are all shown at 12 dp there and
 * forty-two end in "…" (at 411 dp tall everything is shown), the one place the choice is not shown whole. [More] stands after the last
 * thing kept where that row has room for one more cell, and takes the last cell's place where it has not. It never stands where nothing
 * is left out.
 *
 * [tray] needs a room at least a mark, a gap and a bead wide (44 dp at 20 dp beads), or a mark would end a row.
 *
 * The upright tray's button has its numbers here too (2026-12-08, "The hero row upright"): its face, shadow and corner ([FACE], [DEPTH],
 * [FACE_CORNER]), where it stands under the name button ([UNDER_NAME], [HERO_FOOT]), what it holds across ([SIDE], [BACKPACK],
 * [WORD_GAP], [RULE_GAP], [RULE]: [INSETS]), and so the room its rows are laid out in ([beadsRoom]).
 *
 * So has the corner button's, Pick in the column on a phone's side: its frame is `SidewaysGeometry`'s, the notes games' too
 * ([SidewaysGeometry.PICK_FACE] and the rest), what it spends down its face besides its rows is [CORNER_WORD],
 * [SidewaysGeometry.PICK_WORD_GAP] and [CORNER_EDGE] twice, and the air the column keeps from its neighbours is [CORNER_AIR]
 * ([cornerAirOver], [cornerAirUnder]). From them the face's height for its rows ([cornerFaceHeight]) and the rows' room, across the column
 * ([cornerRowsRoom]) and down a face that may be so tall ([cornerBeadsRoom]).
 */
internal object ScalePickTrayGeometry {
    /** A bead across, and the air between two beads of a row: the sizes of the tray, and of the corner where it has the room. */
    const val BEAD = 20f
    const val BEAD_GAP = 4f

    /** The next size, which the tray takes when 20 dp needs more than [HOME_ROWS] rows, and the corner when 20 dp does not fit. */
    const val BEAD_SMALL = 16f
    const val BEAD_SMALL_GAP = 3f

    /** The corner's last size. */
    const val BEAD_LEAST = 12f
    const val BEAD_LEAST_GAP = 2f

    /** The air before a kind's emoji that does not begin its row. */
    const val KIND_GAP = 12f

    /** Between two rows of the tray, and between two of the corner button. */
    const val ROW_GAP = 5f
    const val CORNER_ROW_GAP = 4f

    /** The rows of 20 dp beads the tray's own height holds. */
    const val HOME_ROWS = 2

    /** The tray's face and its shadow's room under it: the name button's. A tray taller than [HOME_ROWS] rows of [BEAD] grows by [growth]. */
    const val FACE = 60f
    const val DEPTH = 4f

    /**
     * The face's corners' radius: half the 60 dp face, fixed, so a 60 dp tray is the name button's pill and a grown one keeps these corners
     * rather than half-circle ends (Claude's call of 2026-12-08, where the drawing's grown tray had them: with half-circle ends all forty-two
     * things on a 360 dp phone in Croatian, six rows, put the top row's last bead 5.1 dp into the outline, 70.1 dp from the end's centre
     * where the outline's inside is 65).
     */
    const val FACE_CORNER = FACE / 2

    /** From the name button's shadow to the tray's face. */
    const val UNDER_NAME = 8f

    /**
     * What the hero row keeps under a 60 dp button's shadow, and over its face: its 76 dp less the face and the shadow, halved (6 dp).
     * The tray keeps as much under its own shadow, so the card stands as far under it as it stands under the notes' Pick.
     */
    val HERO_FOOT: Float get() = (HeroRowHeight.value - FACE - DEPTH) / 2

    /** In from the outline at the tray's two ends. */
    const val SIDE = 14f

    /** The backpack's picture, and the gap from it to the word. */
    const val BACKPACK = 20f
    const val WORD_GAP = 4f

    /** The rule after the word: the air either side of it, its width, and how far its ends stand in from the outline, as drawn. */
    const val RULE_GAP = 11f
    const val RULE = 1.5f
    const val RULE_INSET = 9f

    /** The word's size and its line, in sp: the drawing's 16 on a 20 sp line, where the Pick button's word is 20 sp. */
    const val WORD_SIZE = 16f
    const val WORD_LINE = 20f

    /**
     * The ring on the thing being played, out from the bead's outline: the sun's yellow, then ink round it. These are its widths at the
     * 20 dp bead ([BEAD]); a smaller bead's ring is the same share of it ([ringSun], [ringInk]).
     */
    const val RING_SUN = 2f
    const val RING_INK = 1.5f

    /**
     * The ring's two widths for a bead [bead] dp across (2026-12-08): the same share of it as at 20 dp, 1.6 and 1.2 at 16, 1.2 and 0.9 at 12.
     * The 3.5 dp of the 20 dp bead's ring lay 1.5 dp over each neighbour of a 12 dp bead, across the corner's 2 dp gap; scaled, the ring of
     * every size reaches no more than a tenth of a dp past the gap it stands in.
     */
    fun ringSun(bead: Float): Float = RING_SUN * bead / BEAD

    fun ringInk(bead: Float): Float = RING_INK * bead / BEAD

    /** The air the column keeps between the corner button and the ⬅️ above it and, with Again under it, between its shadow and Again. */
    const val CORNER_AIR = 8f

    /**
     * The word's row in the corner button: the backpack's text box, as the notes games' sideways Pick button has it. A phone's emoji box is
     * about 1.37 times its size, 32.9 dp for the 24 dp backpack, where the JVM's is 1.2 (28.8). The row was counted as 29 until 2026-12-08,
     * and on the emulator it held the box to 29 dp, cut the backpack's foot and stood it 2 dp low against its word (`NotesSidewaysTest`
     * reads both buttons' word rows by pixels). The corner holds the row to this, so larger text takes none of the rows' room.
     */
    const val CORNER_WORD = 33f

    /**
     * What the corner button's face keeps over its content and under it, each, from the outer edge (the outline's 3 dp is part of it): the
     * content is centred in the face, so this is half of what the face spends besides the word's row and the gap under it, not an edge of
     * its own either side. It is 13.5 dp (15.5 until 2026-12-08, with the 29 dp row), which is also the edge one thing leaves in the least
     * face (84 dp: 57 dp of word row, gap and a 20 dp row between), so the button spends 64 dp besides its rows as it did, the bead table
     * is as it was and a grown button's word stands where the least one's does.
     *
     * The room is for the word's top corners: the box of the longest word (Croatian's "Odaberi", which in the 100 dp column fills its row,
     * 6 dp from the face's side) against the inside of the 30 dp curve. The word's box is centred in its row, so it stands under the row's
     * top by what the row has over it: 2.75 dp on the JVM (a box of 27.5 dp), 1.6 on a phone (29.9). On the JVM it is where it was with the
     * 29 dp row and its 15.5 dp edge (16.25 dp from the face's top); on a phone it stands 0.4 dp nearer the top than that row held it, and
     * the corner's larger-text case in `NotesSidewaysTest` passes on the emulator all the same. Measured on the JVM at every phone, 1x to 2x
     * the text, the question and the summary (the box is the same at every text size, the word shrinks into its room), with the 29 dp row:
     * at an edge of 13 dp the box came 0.17 dp past the curve at 915 x 411 and 0.13 dp inside it at 640 x 360; at 15.5, which stands the box
     * where it stands now on the JVM, the nearest it comes is 1.03 dp inside the curve (640 x 360, Croatian; 1.07 at 915 x 411, 1.76 at
     * 595 x 360, 2.23 at 800 x 360, English 3.78 and more), 1.5 dp inside the test's own pass line, and the test asks 1 dp of that. A 12 dp bead in a foot's corner needs 9.3 dp from the outer edge, which this
     * keeps by 4.
     */
    const val CORNER_EDGE = 13.5f

    /**
     * The corner's word row from the face's sides, wider than the notes games' sideways Pick's ([SidewaysGeometry.PICK_WORD_SIDE], 6 dp,
     * which stays as it was; since 2026-12-17, four more languages). The word's box is as tall as its font, up to the row's [CORNER_WORD],
     * and centred in the row, so a box that tall stands [CORNER_EDGE] under the face's top; its top corner clears the inside of the 30 dp
     * curve (27 dp from its centre) by the test's 1 dp, give or take the pixel grid's half, only from about 9.3 dp from the side. At 6 a
     * word that fills the row at nearly its full size (Spanish "Elegir", Italian "Scegli", French "Choisir" on a 915 x 411 phone) came up
     * to 1.7 dp past that; a short word ("Pick") stands clear of the sides, and a long one ("Odaberi", "Wählen") shrinks, its box shorter,
     * and now a little more.
     */
    const val CORNER_WORD_SIDE = 9.5f

    /** All the tray takes across but its word and its beads: both ends' outline and [SIDE], the backpack, its gap, the rule and its air. */
    val INSETS: Float get() = insets(0f)

    /** [INSETS] as drawn with pixels [pixel] dp across: each a padding, a width or a spacer of its own, so each a whole number of them ([whole]). */
    private fun insets(pixel: Float): Float =
        2 * whole(OutlineWidth.value + SIDE, pixel) + whole(BACKPACK, pixel) + whole(WORD_GAP, pixel) + 2 * whole(RULE_GAP, pixel) + whole(RULE, pixel)

    /**
     * [length] dp as the screen draws it with pixels [pixel] dp across: rounded up to a whole pixel, so what is counted is never less than
     * what is drawn (Compose rounds each to the nearest). With no [pixel] (0) the plain dp.
     */
    private fun whole(length: Float, pixel: Float): Float = if (pixel <= 0f) length else ceil(length / pixel - PIXEL_EPSILON) * pixel

    /** What a length already a whole number of pixels may be over one in floating point, so it is not rounded up a pixel more. */
    private const val PIXEL_EPSILON = 0.001f

    /**
     * The beads' room in a tray [row] dp wide whose word is [word] dp wide at the text's normal size: what [tray] lays the rows out in. About
     * 256 dp on a 411 dp phone in English (its row 371 dp, "Pick" about 33) and 176 on a 360 dp one in Croatian (320, "Odaberi" about 62).
     * Given a [pixel]'s size, the insets are counted in whole pixels, as drawn (since 2026-12-17).
     */
    fun beadsRoom(row: Float, word: Float, pixel: Float = 0f): Float = row - insets(pixel) - word

    /** A place in a row: a kind's emoji, a chosen thing's bead, or the plain "…" bead (the corner only). */
    sealed interface Cell

    /** A kind's emoji, as wide as a bead. */
    data class KindMark(val kind: ScaleKind) : Cell

    /** A chosen thing's bead. */
    data class Thing(val item: ScaleItem) : Cell

    /** The plain "…" bead that ends a corner's last row where the beads do not all fit. */
    data object More : Cell

    /** A thing's bead [bead] dp tall is as wide: its label fits it (the geometry's own, where no label is measured). */
    val SQUARE: (ScaleItem, Float) -> Float = { _, bead -> bead }

    /**
     * [rows] of cells at beads [bead] dp across and [gap] apart, [rowGap] between rows; [indent] whether a row that begins with a bead
     * stands under its kind's first bead (the corner's), which is one bead and one gap in from where a row begins. A thing in [wide] is
     * that many dp across, a bead widened into a pill for its label (`PickBead`; since 2026-12-17, four more languages: a 12 dp bead
     * holds no "Sol" at its label's floor).
     */
    data class Tray(
        val bead: Float,
        val gap: Float,
        val rowGap: Float,
        val indent: Boolean,
        val rows: List<List<Cell>>,
        val wide: Map<ScaleItem, Float> = emptyMap(),
    ) {
        /** What [cell] takes across: a bead, or its pill's width. */
        fun cellWidth(cell: Cell): Float = (cell as? Thing)?.let { wide[it.item] } ?: bead

        /** The rows and the gaps between: none for no rows. */
        val height: Float get() = stackHeight(rows.size, bead, rowGap)

        /**
         * What [row] takes across: its cells, [gap] between two neighbours and [KIND_GAP] before a mark that does not begin the row,
         * and the indent of a corner's row that begins with a bead (the plain bead is one).
         */
        fun widthOf(row: List<Cell>): Float {
            if (row.isEmpty()) return 0f
            var width = row.sumOf { cellWidth(it).toDouble() }.toFloat()
            if (indent && row.first() !is KindMark) width += bead + gap
            for (i in 1 until row.size) width += if (row[i] is KindMark) KIND_GAP else gap
            return width
        }
    }

    /** What [rows] rows of [bead] dp take down, [rowGap] between them. */
    private fun stackHeight(rows: Int, bead: Float, rowGap: Float): Float = if (rows == 0) 0f else rows * bead + (rows - 1) * rowGap

    /** The chosen things by kind, in [ScaleKind]'s order and each kind's in the order given; a kind with none is left out. */
    private fun byKind(chosen: List<ScaleItem>): List<Pair<ScaleKind, List<Thing>>> =
        ScaleKind.entries.mapNotNull { kind ->
            chosen.filter { it.kind == kind }.takeIf { it.isNotEmpty() }?.let { kind to it.map(::Thing) }
        }

    /**
     * Upright: [chosen] (`ScaleChoice.inOrder`) in a room [width] dp wide, at 20 dp and 4, or at 16 dp and 3 where that needs more
     * than [HOME_ROWS] rows. The corner's [More] never stands in it.
     *
     * Beads of 16 dp can come out in two rows. They are chosen because 20 dp needed a third, and 16 dp may need no more than two
     * (the seventeen scales and the four chromatic scales in 259 dp: three rows at 20, two at 16). A caller must not take 16 dp to
     * mean three rows or more: [growth] is the height's own, and it is 0 for two rows.
     */
    fun tray(chosen: List<ScaleItem>, width: Float, beadWidth: (ScaleItem, Float) -> Float = SQUARE, pixel: Float = 0f): Tray {
        val home = trayAt(chosen, width, BEAD, BEAD_GAP, beadWidth, pixel)
        return if (home.rows.size <= HOME_ROWS) home else trayAt(chosen, width, BEAD_SMALL, BEAD_SMALL_GAP, beadWidth, pixel)
    }

    /** The things of [chosen] whose bead of [bead] dp is wider than tall, by [beadWidth]: a [Tray]'s [Tray.wide]. */
    private fun wideAt(chosen: List<ScaleItem>, bead: Float, beadWidth: (ScaleItem, Float) -> Float): Map<ScaleItem, Float> =
        chosen.associateWith { beadWidth(it, bead) }.filterValues { it > bead }

    /**
     * The rows of [chosen] in [width] dp, with beads of [bead] and gaps of [gap]. Given a [pixel]'s size every cell and gap is counted in
     * whole pixels, as drawn ([whole]), so a row that fits only in plain dp breaks; the tray keeps its plain sizes for drawing.
     */
    private fun trayAt(chosen: List<ScaleItem>, width: Float, bead: Float, gap: Float, beadWidth: (ScaleItem, Float) -> Float, pixel: Float): Tray {
        val wide = wideAt(chosen, bead, beadWidth)
        val mark = whole(bead, pixel)
        val space = whole(gap, pixel)
        val kindGap = whole(KIND_GAP, pixel)
        fun across(thing: Thing) = whole(wide[thing.item] ?: bead, pixel)
        val rows = mutableListOf<MutableList<Cell>>()
        var used = 0f // what the last row takes across
        fun newRow(first: Cell) {
            rows += mutableListOf(first)
            used = mark
        }
        for ((kind, beads) in byKind(chosen)) {
            val whole = mark + beads.sumOf { (space + across(it)).toDouble() }.toFloat()
            if (rows.isEmpty()) {
                newRow(KindMark(kind))
            } else {
                val markAndFirst = kindGap + mark + space + across(beads.first())
                // Whole into what is left of the row; else a kind that fits a row of its own starts the next; else it goes on in the next
                // row, from here where its mark and its first bead fit.
                val stays = if (whole <= width) used + kindGap + whole <= width else used + markAndFirst <= width
                if (stays) {
                    rows.last() += KindMark(kind)
                    used += kindGap + mark
                } else {
                    newRow(KindMark(kind))
                }
            }
            for (thing in beads) {
                if (used + space + across(thing) <= width) {
                    rows.last() += thing
                    used += space + across(thing)
                } else {
                    newRow(thing)
                    used = across(thing)
                }
            }
        }
        return Tray(bead, gap, ROW_GAP, indent = false, rows, wide)
    }

    /**
     * What the tray's button is taller by than its own height, which holds [HOME_ROWS] rows of [BEAD]: nothing up to that, then the
     * rows past it (all forty-two things make it 34 dp, on a 411 dp phone).
     */
    fun growth(tray: Tray): Float = (tray.height - stackHeight(HOME_ROWS, BEAD, ROW_GAP)).coerceAtLeast(0f)

    /**
     * On its side: a kind a row, in a room [width] by [height] dp. The beads are the largest of 20 dp, 16 and 12 whose rows fit
     * [height]. Where none do, the first rows of the 12 dp layout that fit are kept (one at least) and [More] ends the last of them:
     * after its last thing where the row has room for one more cell (its width with the cell still fits [width]), in the place of its
     * last cell where it has not. Where the cut keeps every row there is (one row taller than its room), nothing is dropped and no
     * [More] stands: it is there only where a thing is hidden. An empty [chosen] is the empty layout, whatever the room.
     */
    fun corner(chosen: List<ScaleItem>, width: Float, height: Float, beadWidth: (ScaleItem, Float) -> Float = SQUARE): Tray {
        if (chosen.isEmpty()) return cornerAt(chosen, width, BEAD, BEAD_GAP, beadWidth)
        val larger = sequenceOf(BEAD to BEAD_GAP, BEAD_SMALL to BEAD_SMALL_GAP).map { (bead, gap) -> cornerAt(chosen, width, bead, gap, beadWidth) }
        larger.firstOrNull { it.height <= height }?.let { return it }
        val least = cornerAt(chosen, width, BEAD_LEAST, BEAD_LEAST_GAP, beadWidth)
        if (least.height <= height) return least
        val kept = (1..least.rows.size).lastOrNull { stackHeight(it, least.bead, least.rowGap) <= height } ?: 1
        if (kept >= least.rows.size) return least
        val last = least.rows[kept - 1]
        val withMore = last + More
        val end = if (least.widthOf(withMore) <= width) withMore else last.dropLast(1) + More
        return least.copy(rows = least.rows.take(kept - 1) + listOf(end))
    }

    /**
     * The room for the corner button's rows across (2026-12-08, spec `2026-12-08-scales-bigger-staff-and-pick-tray-design.md`, "A phone on its
     * side"): the column's width less [SidewaysGeometry.PICK_DOT_INSET] either side, as the notes games' dots keep it, 98 dp in the 116 dp
     * column and 82 in the 100 dp one. A column is a whole number of dp, and a layout can report it a pixel off (99.98), so the width is
     * rounded: a row of a mark and five 12 dp beads is exactly 82 dp, and is not one bead short for a pixel. [corner]'s [width].
     */
    fun cornerRowsRoom(columnWidth: Float): Float = round(columnWidth) - 2 * SidewaysGeometry.PICK_DOT_INSET

    /** What the corner button spends down its face besides its rows. */
    private val CORNER_SPENT: Float get() = CORNER_WORD + SidewaysGeometry.PICK_WORD_GAP + 2 * CORNER_EDGE

    /**
     * The corner button's face for [tray]'s rows: what they and the word take ([CORNER_SPENT]), and [SidewaysGeometry.PICK_FACE] at the least.
     * A single row taller than its room is the only layout [corner] can hand over that does not fit: the face takes it whole.
     */
    fun cornerFaceHeight(tray: Tray): Float = maxOf(SidewaysGeometry.PICK_FACE, CORNER_SPENT + tray.height)

    /** The beads' room, [corner]'s height, in a face that may be [room] tall. */
    fun cornerBeadsRoom(room: Float): Float = room - CORNER_SPENT

    /**
     * The air the column keeps over the corner button, in the room it is given from the ⬅️ down: [CORNER_AIR] where its foot stands on the
     * column's (the question). Where it is [centred] in its room (the summary, with Again under it) the shadow ([SidewaysGeometry.PICK_DEPTH])
     * must stay [CORNER_AIR] from Again, so the room is cut the same on both sides: the face keeps [CORNER_AIR] from the ⬅️ and its shadow
     * [CORNER_AIR] from Again.
     */
    fun cornerAirOver(centred: Boolean): Float = if (centred) CORNER_AIR + SidewaysGeometry.PICK_DEPTH else CORNER_AIR

    /** The air under it: none where its foot stands on the column's, the shadow hanging in the column's own foot, and as over it where centred. */
    fun cornerAirUnder(centred: Boolean): Float = if (centred) CORNER_AIR + SidewaysGeometry.PICK_DEPTH else 0f

    /** One size of the corner: a kind's mark and as many beads after it as a row has room for (one at least), the rest under them. */
    /**
     * A kind a row at beads [bead] dp across and [gap] apart, its mark first and its beads after it while they fit [width], the rest of
     * the kind in rows under its first bead; each bead as wide as [beadWidth] says, and at least one a row.
     */
    private fun cornerAt(chosen: List<ScaleItem>, width: Float, bead: Float, gap: Float, beadWidth: (ScaleItem, Float) -> Float): Tray {
        val wide = wideAt(chosen, bead, beadWidth)
        val rows = byKind(chosen).flatMap { (kind, beads) ->
            val rows = mutableListOf<MutableList<Cell>>(mutableListOf(KindMark(kind)))
            // The mark, or the indent under it, then each bead after a gap.
            var used = bead
            for (thing in beads) {
                val across = wide[thing.item] ?: bead
                if (used + gap + across > width && rows.last().any { it is Thing }) {
                    rows += mutableListOf<Cell>()
                    used = bead
                }
                rows.last() += thing
                used += gap + across
            }
            rows
        }
        return Tray(bead, gap, CORNER_ROW_GAP, indent = true, rows, wide)
    }
}
