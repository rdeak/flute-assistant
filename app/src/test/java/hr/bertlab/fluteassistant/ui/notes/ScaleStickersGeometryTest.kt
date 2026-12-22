// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import hr.bertlab.fluteassistant.domain.notes.ScaleItems
import hr.bertlab.fluteassistant.domain.notes.ScaleKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The numbers of a page of stickers ([ScaleStickersGeometry]): their sizes on the phones the layouts are drawn for, and the pages' heights. */
class ScaleStickersGeometryTest {

    /** The card's inside upright at the tab's least height on a 360 and a 411 dp phone, and under the title on the sideways phones. */
    private val upright360 = DpSize(314.dp, 424.dp)
    private val upright411 = DpSize(365.dp, 424.dp)

    @Test
    fun `every thing of a kind is in one group of its page`() {
        ScaleKind.entries.forEach { kind -> assertEquals(ScaleItems.of(kind), stickerGroups(kind).flatMap { it.items }) }
    }

    @Test
    fun `upright five stickers stand in a line, 50 dp wide at 360 and 61 at 411, and 54 tall`() {
        ScaleKind.entries.forEach { kind ->
            val narrow = ScaleStickersGeometry.keys(kind, upright360, sideways = false)
            assertEquals("$kind", ScaleStickersGeometry.Keys(5, 50.dp, 54.dp, 8.dp), narrow)
            assertEquals("$kind", 61.dp, ScaleStickersGeometry.keys(kind, upright411, sideways = false).width)
        }
    }

    @Test
    fun `on its side the nine majors stand in one line, 39 dp wide at 640 and 54 tall`() {
        ScaleKind.entries.forEach { kind ->
            val keys = ScaleStickersGeometry.keys(kind, DpSize(426.dp, 288.dp), sideways = true)
            assertEquals("$kind", ScaleStickersGeometry.Keys(9, 39.dp, 54.dp, 5.dp), keys)
        }
    }

    /** The least the page needs, the stickers 48 dp tall, is under the room there is, so nothing scrolls; the scales' page needs the most. */
    @Test
    fun `every page fits the tab at its least height and a phone on its side`() {
        ScaleKind.entries.forEach { kind ->
            assertTrue("$kind upright", ScaleStickersGeometry.minHeight(kind, sideways = false) <= 424.dp)
            assertTrue("$kind sideways", ScaleStickersGeometry.minHeight(kind, sideways = true) <= 288.dp)
            assertTrue("$kind", ScaleStickersGeometry.minHeight(kind, sideways = false) <= ScaleStickersGeometry.minHeight(ScaleKind.SCALE, sideways = false))
        }
    }

    @Test
    fun `a short card lowers the stickers to 48 dp and no further`() {
        val least = ScaleStickersGeometry.minHeight(ScaleKind.SCALE, sideways = false)
        listOf(least, least - 100.dp).forEach { height ->
            assertEquals(48.dp, ScaleStickersGeometry.keys(ScaleKind.SCALE, DpSize(314.dp, height), sideways = false).height)
        }
        assertEquals("a wide card makes no wide stickers", 64.dp, ScaleStickersGeometry.keys(ScaleKind.SCALE, DpSize(900.dp, 900.dp), sideways = false).width)
    }

    /** Two neighbors' tap areas meet halfway across the gap between them: 48 dp wide wherever a sticker and its gap are that much. */
    @Test
    fun `a sticker with its gap is 48 dp across upright at 360`() {
        val keys = ScaleStickersGeometry.keys(ScaleKind.SCALE, upright360, sideways = false)
        assertTrue(keys.width >= 48.dp && keys.height >= 48.dp)
    }
}
