// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.ui.common.FINGERING_ASPECT_RATIO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The first screen's page (plan `2026-12-10-flute-tab-redesign.md`, call 4): the staves are drawn at the largest size at
 * which every running screen fits the page under the speed row, capped at today's running sizes, and never under 0.8.
 * Each rule is checked on the least tab (618 dp tall, a 360 dp phone: the page 288 wide inside) and on the A55 (651
 * tall, 412 wide: 340 inside).
 */
class PageGeometryTest {

    /** The tab's height and the page's inside width on a 360 dp and a 412 dp phone. */
    private val phones = listOf(618f to 288f, 651f to 340f)

    /** Up to c³ (no room over the staff), up to c⁴ (63), and either with marks under it (24). */
    private val tunes = listOf(0f to 0f, 63f to 0f, 0f to 24f, 63f to 24f)

    /** What Listen to me holds under the flute: the gap, the fingering at the page's width, the gap and the line. */
    private fun listenRoom(width: Float) = 12f + width / FINGERING_ASPECT_RATIO + 12f + 28f

    private fun flute(scale: Float, needed: Float, under: Float) = (StaffGeometry.TOTAL_HEIGHT + needed + under) * scale

    private fun soloContent(scale: Float, width: Float, needed: Float, under: Float) = flute(scale, needed, under) + listenRoom(width)

    /** Play of a duet: the flute, the line between the halves and the piano's card; Listen to me's room is less. */
    private fun duetContent(scale: Float, width: Float, needed: Float, under: Float) =
        maxOf(flute(scale, needed, under) + 28f + PianoGeometry.CARD, soloContent(scale, width, needed, under))

    @Test
    fun `the page's inside is the tab less its padding, the speed row, the gap over Play, Play and its shadow and the page's padding`() {
        // 618 - 20 - 59 - 16 - (84 + 8) - 32: the plan's arithmetic for call 4's table.
        assertEquals(399f, PageGeometry.pageInner(618f), 0.001f)
        assertEquals(432f, PageGeometry.pageInner(651f), 0.001f)
        assertEquals(59f, PageGeometry.SPEED_ROW, 0f)
    }

    @Test
    fun `solo scale is the largest at which Listen to me's staff, fingering and line fit`() {
        for ((tab, width) in phones) for ((needed, under) in tunes) {
            val inner = PageGeometry.pageInner(tab)
            val s = PageGeometry.scale(inner, width, needed, under, piano = false)
            if (s == PageGeometry.LEAST_SCALE) continue // below the least: the next test
            assertTrue("$tab $needed $under: $s fits", soloContent(s, width, needed, under) <= inner + 0.01f)
            if (s != StaffGeometry.runningScale(needed)) {
                assertTrue("$tab $needed $under: ${s + 0.01f} does not", soloContent(s + 0.01f, width, needed, under) > inner)
            }
        }
    }

    @Test
    fun `solo scale never passes today's running scale`() {
        for (needed in listOf(0f, 63f)) {
            val inner = PageGeometry.pageInner(1000f)
            assertEquals(StaffGeometry.runningScale(needed), PageGeometry.scale(inner, 340f, needed, 0f, piano = false), 0f)
        }
    }

    @Test
    fun `duet scale fits the flute, the line and the piano and never passes the duet cap`() {
        for ((tab, width) in phones) for ((needed, under) in tunes) {
            val inner = PageGeometry.pageInner(tab)
            val s = PageGeometry.scale(inner, width, needed, under, piano = true)
            if (s == PageGeometry.LEAST_SCALE) continue
            assertTrue("$tab $needed $under: $s fits", duetContent(s, width, needed, under) <= inner + 0.01f)
            if (s != StaffGeometry.duetCap(needed)) {
                assertTrue("$tab $needed $under: ${s + 0.01f} does not", duetContent(s + 0.01f, width, needed, under) > inner)
            }
        }
        for (needed in listOf(0f, 63f)) {
            val inner = PageGeometry.pageInner(1000f)
            assertEquals(StaffGeometry.duetCap(needed), PageGeometry.scale(inner, 340f, needed, 0f, piano = true), 0f)
        }
    }

    @Test
    fun `below the least the scale is 0_8 and the page does not fit`() {
        val short = PageGeometry.pageInner(560f)
        assertEquals(0.8f, PageGeometry.scale(short, 288f, 0f, 0f, piano = true), 0f)
        assertFalse(PageGeometry.fits(short, 288f, 0f, 0f, piano = true))
        assertEquals(0.8f, PageGeometry.scale(short, 288f, 63f, 0f, piano = false), 0f)
        assertFalse(PageGeometry.fits(short, 288f, 63f, 0f, piano = false))
        // A duet up to c⁴ on the least tab scrolls 35 dp (call 4's table).
        val least = PageGeometry.pageInner(618f)
        assertEquals(0.8f, PageGeometry.scale(least, 288f, 63f, 0f, piano = true), 0f)
        assertFalse(PageGeometry.fits(least, 288f, 63f, 0f, piano = true))
        assertEquals(35f, duetContent(0.8f, 288f, 63f, 0f) - least, 0.01f)
    }

    @Test
    fun `a page that has its scale fits`() {
        for ((tab, width) in phones) {
            val inner = PageGeometry.pageInner(tab)
            assertTrue(PageGeometry.fits(inner, width, 0f, 0f, piano = false))
            assertTrue(PageGeometry.fits(inner, width, 63f, 24f, piano = false))
            assertTrue(PageGeometry.fits(inner, width, 0f, 0f, piano = true))
        }
    }

    @Test
    fun `split gives each part its content and half the spare`() {
        for ((tab, width) in phones) for ((needed, under) in listOf(0f to 0f, 0f to 24f)) {
            val inner = PageGeometry.pageInner(tab) + 40f // room to spare
            val s = PageGeometry.scale(inner, width, needed, under, piano = true)
            val split = PageGeometry.split(inner, s, needed, under)
            assertEquals(inner, split.flute + split.divider + split.piano, 0.01f)
            assertEquals(PageGeometry.LINE, split.divider, 0f)
            val spare = inner - flute(s, needed, under) - PageGeometry.LINE - PianoGeometry.CARD
            assertEquals(flute(s, needed, under) + spare / 2, split.flute, 0.01f)
            assertEquals(PianoGeometry.CARD + spare / 2, split.piano, 0.01f)
        }
    }

    @Test
    fun `a solo tune up to c3 is drawn at 1_1 or more at 618 x 360`() {
        val s = PageGeometry.scale(PageGeometry.pageInner(618f), 288f, 0f, 0f, piano = false)
        assertTrue("$s", s >= 1.1f)
        // The table's figures (call 4): about 1.17 here and 1.26 on the A55.
        assertEquals(1.17f, s, 0.01f)
        assertEquals(1.26f, PageGeometry.scale(PageGeometry.pageInner(651f), 340f, 0f, 0f, piano = false), 0.01f)
    }
}
