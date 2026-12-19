// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.ui.common.KEY_DEPTH
import hr.bertlab.fluteassistant.ui.common.KEY_GAP
import hr.bertlab.fluteassistant.ui.common.KEY_HEIGHT
import hr.bertlab.fluteassistant.ui.common.SidewaysGeometry
import hr.bertlab.fluteassistant.ui.common.TabSide
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The writing screen's keys (plan `2026-12-10-flute-tab-redesign.md`, stage 4; spec "The writing screen (upright)"): the
 * octave pills 48 dp tall, the letter keys taking what the 257 dp box leaves (call 6: 89 on the least tab, 122 on an
 * A55, since stage 5 gave the top row its 8 dp of air and took the gap under it; 94 and 127 before), never under 58 and on a tablet never taller than twice their width, and the tools in three groups, each tool at most
 * 50 wide (on a tablet a letter key's width) and the groups at least 16 apart.
 */
class WritingKeysGeometryTest {

    /** The keys' row on an upright phone [tabWidth] wide: the tab less its sides. */
    private fun row(tabWidth: Float) = tabWidth - 2 * TabSide.value

    /** What the keys hold, top to bottom: the pills' row, the letters' row, the gap, the tools' row. */
    private fun content(sizes: WritingKeysGeometry.Sizes) =
        sizes.pill + WritingKeysGeometry.PILL_DEPTH + WritingKeysGeometry.UNDER_PILLS +
            sizes.letter + KEY_DEPTH + SidewaysGeometry.KEY_ROW_GAPS + sizes.tool + KEY_DEPTH

    /**
     * A tool's width and the room between two groups on a row [width] wide, as `FluteKeys` lays them out from [sizes]: six
     * tools, a key gap inside each group (three of them), and the two group gaps share what is left.
     */
    private fun tools(sizes: WritingKeysGeometry.Sizes, width: Float, gap: Float = KEY_GAP): Pair<Float, Float> {
        val tool = WritingKeysGeometry.toolWidth(width, gap, sizes.toolMaxWidth)
        return tool to (width - 6 * tool - 3 * gap) / 2
    }

    /** A letter key's width on a row [width] wide: seven keys, six gaps. */
    private fun letterWidth(width: Float, gap: Float = KEY_GAP) = (width - 6 * gap) / 7

    @Test
    fun `at 618 x 360 the pills are 48 and the letters at least 58, and everything fits`() {
        // What the writing screen leaves the keys on the least tab: 618 less its padding, the top row (67, the first screen's),
        // the box's card and the gap over the keys.
        val keys = WritingKeysGeometry.keysRoom(618f)
        assertEquals(228f, keys, 0.001f)
        val sizes = WritingKeysGeometry.of(keys, row(360f), zoom = 1f)
        assertEquals(48f, sizes.pill, 0f)
        assertTrue("the letters are at least 58, were ${sizes.letter}", sizes.letter >= KEY_HEIGHT)
        assertEquals("call 6: 89 at 618", 89f, sizes.letter, 0.001f)
        assertEquals("the tools keep a key's height", KEY_HEIGHT, sizes.tool, 0f)
        assertEquals("the keys fill what the screen leaves, no more", keys, content(sizes), 0.001f)
        assertEquals("on a phone a tool is at most 50 wide", WritingKeysGeometry.TOOL_MAX_WIDTH, sizes.toolMaxWidth, 0f)
    }

    @Test
    fun `on a phone the letters take all the rest`() {
        // The A55's tab (651) and a taller phone's: no cap on a phone (call 6), every dp over the least goes to the letters.
        val a55 = WritingKeysGeometry.of(WritingKeysGeometry.keysRoom(651f), row(412f), zoom = 1f)
        assertEquals("call 6: 122 on the A55", 122f, a55.letter, 0.001f)
        assertEquals(WritingKeysGeometry.keysRoom(651f), content(a55), 0.001f)
        val tall = WritingKeysGeometry.of(WritingKeysGeometry.keysRoom(760f), row(412f), zoom = 1f)
        assertEquals(231f, tall.letter, 0.001f)
        assertEquals(KEY_HEIGHT, tall.tool, 0f)
        assertEquals(48f, tall.pill, 0f)
    }

    @Test
    fun `on a short tab the letters keep 58 and the keys their least`() {
        val least = WritingKeysGeometry.of(WritingKeysGeometry.leastHeight, row(360f), zoom = 1f)
        assertEquals(KEY_HEIGHT, least.letter, 0f)
        assertEquals(WritingKeysGeometry.leastHeight, content(least), 0.001f)
        val under = WritingKeysGeometry.of(150f, row(360f), zoom = 1f)
        assertEquals("never under 58", KEY_HEIGHT, under.letter, 0f)
    }

    @Test
    fun `on a tablet a letter key is never taller than twice its width`() {
        // An upright tablet's logical tab is 560 wide; its keys' row is 520, a key (520 - 36) / 7 wide.
        val keyWidth = (row(560f) - 6 * KEY_GAP) / 7
        val tall = WritingKeysGeometry.of(400f, row(560f), zoom = 1.43f)
        assertEquals(2 * keyWidth, tall.letter, 0.001f)
        // Under the cap the letters take the rest, as on a phone.
        val short = WritingKeysGeometry.of(250f, row(560f), zoom = 1.14f)
        assertEquals(250f - (WritingKeysGeometry.leastHeight - KEY_HEIGHT), short.letter, 0.001f)
        // A phone is never capped: the same room at zoom 1 gives the whole rest.
        assertEquals(400f - (WritingKeysGeometry.leastHeight - KEY_HEIGHT), WritingKeysGeometry.of(400f, row(560f), zoom = 1f).letter, 0.001f)
    }

    @Test
    fun `the tools' row fits 360 dp with groups at least 16 apart and each tool at most 50`() {
        for ((width, gap) in listOf(row(360f) to KEY_GAP, row(412f) to KEY_GAP, 372f to KEY_GAP, 304f to 4f, row(560f) to KEY_GAP)) {
            val sizes = WritingKeysGeometry.of(WritingKeysGeometry.leastHeight, width, zoom = 1f, keyGap = gap)
            val (tool, groupGap) = tools(sizes, width, gap)
            assertTrue("$width: a tool is at most 50, was $tool", tool <= WritingKeysGeometry.TOOL_MAX_WIDTH)
            assertTrue("$width: the groups are at least 16 apart, were $groupGap", groupGap >= WritingKeysGeometry.GROUP_GAP_MIN - 0.001f)
        }
        // At 360 dp the tools are a little narrower than 50, and the groups exactly 16 apart; at 412 they are 50.
        val narrow = WritingKeysGeometry.of(WritingKeysGeometry.leastHeight, row(360f), zoom = 1f)
        val (narrowTool, narrowGap) = tools(narrow, row(360f))
        assertEquals(45f, narrowTool, 0.001f)
        assertEquals(16f, narrowGap, 0.001f)
        val a55 = WritingKeysGeometry.of(WritingKeysGeometry.leastHeight, row(412f), zoom = 1f)
        val (a55Tool, a55Gap) = tools(a55, row(412f))
        assertEquals(50f, a55Tool, 0.001f)
        assertEquals(27f, a55Gap, 0.001f)
    }

    @Test
    fun `on a tablet the tools keep their 72 and a letter key's width`() {
        // Spec "The tools: at least today's height": until stage 4 a tablet's tools were 72 tall (logical) and a key wide. The
        // 10 inch tablet's logical tab is 560 x 745.5, the 8 inch's 560 x 707.8 (`TabletGeometry.tabZoom`).
        for ((tab, zoom) in listOf(745.5f to 1.43f, 707.8f to 1.14f)) {
            val room = WritingKeysGeometry.keysRoom(tab)
            val sizes = WritingKeysGeometry.of(room, row(560f), zoom)
            assertEquals("$tab: the tools 72 tall", 72f, sizes.tool, 0.001f)
            assertEquals("$tab: the letters at their cap", 2 * letterWidth(row(560f)), sizes.letter, 0.001f)
            val (tool, groupGap) = tools(sizes, row(560f))
            assertEquals("$tab: a tool a letter key's width", letterWidth(row(560f)), tool, 0.001f)
            assertTrue("$tab: the groups at least 16 apart, were $groupGap", groupGap >= WritingKeysGeometry.GROUP_GAP_MIN)
            assertTrue("$tab: the keys inside their room", content(sizes) <= room + 0.001f)
        }
        // Where the letters' cap leaves less than the tools' 14, they take what it leaves; under the cap they keep 58. At any
        // room the zoomed keys fill no more than it (from the least up; under it the screen scrolls to the least).
        var room = WritingKeysGeometry.leastHeight
        while (room <= 400f) {
            val sizes = WritingKeysGeometry.of(room, row(560f), zoom = 1.2f)
            assertTrue("$room: the tools between 58 and 72, were ${sizes.tool}", sizes.tool in KEY_HEIGHT..72f)
            assertTrue("$room: the keys inside their room, were ${content(sizes)}", content(sizes) <= room + 0.001f)
            room += 0.5f
        }
        val tight = WritingKeysGeometry.of(WritingKeysGeometry.leastHeight - KEY_HEIGHT + 2 * letterWidth(row(560f)) + 5f, row(560f), zoom = 1.2f)
        assertEquals("the cap leaves 5: the tools take it", KEY_HEIGHT + 5f, tight.tool, 0.001f)
        // A phone's tools stay a key's 58 and at most 50 wide, however tall its tab.
        val phone = WritingKeysGeometry.of(WritingKeysGeometry.keysRoom(760f), row(412f), zoom = 1f)
        assertEquals(KEY_HEIGHT, phone.tool, 0f)
        assertEquals(WritingKeysGeometry.TOOL_MAX_WIDTH, phone.toolMaxWidth, 0f)
    }

    @Test
    fun `on its side the keys take upright's rule on the column's height`() {
        // Since stage 5 (2026-12-11): the column is the writing card's height, the tab less the margins and the row (277 at
        // 360 tall, 328 at 411); the pills 48, the tools 58 and the letters the rest, 138 and 189, the tools in their groups.
        for ((column, width, gap, letter) in listOf(Quad(277f, 304f, 4f, 138f), Quad(328f, 372f, KEY_GAP, 189f))) {
            val sizes = WritingKeysGeometry.of(column, width, zoom = 1f, keyGap = gap)
            assertEquals(WritingKeysGeometry.PILL, sizes.pill, 0f)
            assertEquals(letter, sizes.letter, 0.001f)
            assertEquals(KEY_HEIGHT, sizes.tool, 0f)
            val (tool, groupGap) = tools(sizes, width, gap)
            assertTrue("$width: a tool at most 50, was $tool", tool <= WritingKeysGeometry.TOOL_MAX_WIDTH)
            assertTrue("$width: the groups at least 16 apart, were $groupGap", groupGap >= WritingKeysGeometry.GROUP_GAP_MIN - 0.001f)
        }
    }

    private data class Quad(val column: Float, val width: Float, val gap: Float, val letter: Float)

    @Test
    fun `the least keys' height is 197`() {
        assertEquals(197f, WritingKeysGeometry.leastHeight, 0.001f)
    }
}
