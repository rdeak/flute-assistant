// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.flute.Book
import hr.bertlab.fluteassistant.domain.flute.Songbook
import hr.bertlab.fluteassistant.ui.common.BottomDrawer
import hr.bertlab.fluteassistant.ui.common.DrawerSide
import hr.bertlab.fluteassistant.ui.common.LocalSideways
import hr.bertlab.fluteassistant.ui.common.SidewaysGeometry

/** Between two tiles upright, across and down (the mockup's 12). */
private val TileGap = 12.dp

/** Between two tiles on a phone on its side: the margin the sideways screens keep. */
private val SidewaysTileGap = SidewaysGeometry.MARGIN.dp

/** A tile's height to its width: the mockup's 146 to 116. */
private const val TILE_TALL = 146f / 116f

/** What [BottomDrawer] adds over and under its content: the handle's row (4 dp and 12 over and under it) and 20 under. */
internal val DrawerChrome = 28.dp + 20.dp

/** The screen a drawer (this one and the Load drawer) always leaves over itself, under the scrim, for a tap that closes it. */
internal val ScrimRoom = 48.dp

/**
 * The slot drawer (since 2026-12-10, spec `2026-12-10-flute-tab-redesign-design.md`, "The slot drawer"): the [Songbook.SIZE]
 * slots as big tiles in a [BottomDrawer] over the tab, three by two upright and six in one row on a phone on its side
 * ([LocalSideways]), in their numbers' order, 1 to 6. Each tile is a book's cover ([BookCover]: its number over its first
 * notes, a dashed label for an empty slot, the piano for a slot of only a piano), the [openBook]'s in the chosen colour
 * (`FluteColors.chosen`). A tap on a tile is [onSlot] with its index, the open one's too; the phone's Back, a swipe down and
 * a tap outside are [onDismiss], which changes nothing. No word on it, and no number but the slots' own (a sweet each until
 * 2026-12-12); a screen reader hears each tile as "Book 2, 3 notes", "Book 3, empty" or "Book 1, open now". It replaced the
 * shelf screen, whose books were the same covers.
 *
 * A tile is as wide as its share of the drawer and [TILE_TALL] times that tall, less where the room would not hold the rows
 * under [ScrimRoom] of the screen; sizes are in dp, so large text grows nothing.
 */
@Composable
internal fun SlotDrawer(books: List<Book>, openBook: Int, onSlot: (Int) -> Unit, onDismiss: () -> Unit) {
    val sideways = LocalSideways.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val columns = if (sideways) Songbook.SIZE else Songbook.SIZE / 2
        val rows = Songbook.SIZE / columns
        val gap = if (sideways) SidewaysTileGap else TileGap
        val tileWidth = (maxWidth - DrawerSide * 2 - gap * (columns - 1)) / columns
        val room = (maxHeight - ScrimRoom - DrawerChrome - gap * (rows - 1)) / rows
        val tileHeight = minOf(tileWidth * TILE_TALL, room).coerceAtLeast(0.dp)
        BottomDrawer(title = stringResource(R.string.flute_slots_title), onDismiss = onDismiss) {
            Column(
                verticalArrangement = Arrangement.spacedBy(gap),
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup(),
            ) {
                (0 until Songbook.SIZE).chunked(columns).forEach { row ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(gap),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(tileHeight),
                    ) {
                        row.forEach { index ->
                            BookCover(
                                slot = index,
                                book = books.getOrElse(index) { Book() },
                                open = index == openBook,
                                onClick = { onSlot(index) },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                            )
                        }
                    }
                }
            }
        }
    }
}
