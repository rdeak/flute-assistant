// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.times
import hr.bertlab.fluteassistant.domain.notes.ScaleKind
import kotlin.math.floor

/**
 * The numbers of the stickers of a kind (2026-12-22, `ScaleStickers.kt`, spec `2026-12-22-scales-tap-to-play-design.md`, "The stickers"),
 * counted in one place so the card's height is exact: the page fits the notes tab at its minimum with nothing scrolling (360 x 602 dp
 * upright, a card of 314 x 424 dp inside; 640 x 360 on its side, 288 dp under the title).
 *
 * Down the card: [TOP_PAD], the groups ([stickerGroups]: a label over its lines of stickers) [GROUP_GAP] apart, on the scales' page the
 * chips Minor as under them, and [BOTTOM_PAD]. Upright five stickers stand in a line and the chips have their label over them; on its side
 * the nine majors stand in one line and the label beside the chips. The stickers take what height is left, up to [MAX_KEY_HEIGHT].
 */
internal object ScaleStickersGeometry {

    /** The card's side room, inside its outline, and the gap between two stickers of a line: narrower on its side, where nine stand in one. */
    val SIDE_PAD = 14.dp
    val KEY_GAP = 8.dp
    val SIDE_KEY_GAP = 5.dp

    /** Down the card. [LABEL_GAP] is a star's hang ([NoteKeyOverhang]), so a learned sticker's star stays off the label's words. */
    val TOP_PAD = 10.dp
    val BOTTOM_PAD = 6.dp
    val LABEL = 24.dp
    val LABEL_GAP = NoteKeyOverhang
    val LINE_GAP = 5.dp
    val GROUP_GAP = 10.dp

    /** A chip and its shadow, and the room between the chips and their label over them (their tap areas reach 8 dp past them). */
    val CHIP_HEIGHT = 32.dp
    val CHIP_DEPTH = 3.dp
    val CHIP_ROW = CHIP_HEIGHT + CHIP_DEPTH
    val CHIP_LABEL_GAP = 4.dp

    /** The least a tap target is, either way: the platform's own. Every sticker and chip takes taps in at least this (`HitAreas`). */
    val MIN_TOUCH = 48.dp

    /** A sticker's size: at least a tap target each way upright; the drawing's 54 at most, and no wider than looks like a sticker. */
    val MIN_KEY_HEIGHT = 48.dp
    val MAX_KEY_HEIGHT = 54.dp
    val MAX_KEY_WIDTH = 64.dp

    /** Upright's line, and on its side the longest one there is, the nine majors. */
    private const val COLUMNS = 5
    private const val SIDE_COLUMNS = 9

    /** The stickers' grid: [columns] to a line, each [width] by [height], [gap] apart. */
    data class Keys(val columns: Int, val width: Dp, val height: Dp, val gap: Dp) {
        /** A whole line's width: the page's block, whose labels and chips start and end with it. */
        val line: Dp get() = columns * width + (columns - 1) * gap
    }

    /** What [kind]'s page takes down the card but its stickers' own heights, with [columns] to a line. */
    private fun fixed(kind: ScaleKind, columns: Int, sideways: Boolean): Dp {
        val groups = stickerGroups(kind)
        val lines = lines(kind, columns)
        val forms = when {
            !kind.hasForms -> 0.dp
            sideways -> GROUP_GAP + CHIP_ROW
            else -> GROUP_GAP + LABEL + CHIP_LABEL_GAP + CHIP_ROW
        }
        return TOP_PAD + groups.size * (LABEL + LABEL_GAP) + lines * NoteKeyDepth + (lines - groups.size) * LINE_GAP +
            (groups.size - 1) * GROUP_GAP + forms + BOTTOM_PAD
    }

    private fun lines(kind: ScaleKind, columns: Int): Int = stickerGroups(kind).sumOf { (it.items.size + columns - 1) / columns }

    private fun columns(sideways: Boolean) = if (sideways) SIDE_COLUMNS else COLUMNS

    /**
     * [kind]'s stickers in a card with [room] inside: as wide as the line leaves each and as tall as the page leaves, in whole dp. The
     * width is the same on every page, and the height only gives way where a page is short of room.
     */
    fun keys(kind: ScaleKind, room: DpSize, sideways: Boolean): Keys {
        val columns = columns(sideways)
        val gap = if (sideways) SIDE_KEY_GAP else KEY_GAP
        val width = floor(((room.width - 2 * SIDE_PAD - (columns - 1) * gap) / columns).value).dp
        val height = floor(((room.height - fixed(kind, columns, sideways)) / lines(kind, columns)).value).dp
        return Keys(columns, width.coerceIn(1.dp, MAX_KEY_WIDTH), height.coerceIn(MIN_KEY_HEIGHT, MAX_KEY_HEIGHT), gap)
    }

    /** The least height [kind]'s page needs, its stickers at [MIN_KEY_HEIGHT]: under it the page scrolls. */
    fun minHeight(kind: ScaleKind, sideways: Boolean): Dp {
        val columns = columns(sideways)
        return fixed(kind, columns, sideways) + lines(kind, columns) * MIN_KEY_HEIGHT
    }
}
