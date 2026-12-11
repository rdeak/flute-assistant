// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The first screen's page (plan `2026-12-10-flute-tab-redesign.md`, call 4): the staves are drawn at the largest size at
 * which every screen fits the page under the speed row, capped at today's running sizes, and never under 0.8. Since
 * 2026-12-11 the page holds only the music (the run's words stand in the speed row's place and Listen to me shows no
 * fingering): with the flute alone the most it holds is the flute's part and the 🎹 ＋ strip at rest, with a piano the two
 * halves and the band between. Each rule is checked on the least tab (618 dp tall, a 360 dp phone) and on the A55 (651).
 */
class PageGeometryTest {

    /** The least tab's height and the A55's. */
    private val tabs = listOf(618f, 651f)

    /** Up to c³ (no room over the staff), up to c⁴ (63), and either with marks under it (24). */
    private val tunes = listOf(0f to 0f, 63f to 0f, 0f to 24f, 63f to 24f)

    private fun flute(scale: Float, needed: Float, under: Float) = (StaffGeometry.TOTAL_HEIGHT + needed + under) * scale

    /** The flute alone at rest: its part and the 🎹 ＋ strip under it. */
    private fun soloContent(scale: Float, needed: Float, under: Float) = flute(scale, needed, under) + PageGeometry.PIANO_STRIP

    /** A duet: the flute, the band between the halves and the piano's card. */
    private fun duetContent(scale: Float, needed: Float, under: Float) = flute(scale, needed, under) + 28f + PianoGeometry.CARD

    @Test
    fun `the page's inside is the tab less its padding, the speed row, the gap over Play, Play and its shadow and the page's padding`() {
        // 618 - 20 - 59 - 16 - (84 + 8) - 32: the plan's arithmetic for call 4's table.
        assertEquals(399f, PageGeometry.pageInner(618f), 0.001f)
        assertEquals(432f, PageGeometry.pageInner(651f), 0.001f)
        assertEquals(59f, PageGeometry.SPEED_ROW, 0f)
    }

    @Test
    fun `solo scale is the largest at which the flute's part and the strip fit`() {
        for (tab in tabs) for ((needed, under) in tunes) {
            val inner = PageGeometry.pageInner(tab)
            val s = PageGeometry.scale(inner, needed, under, piano = false)
            if (s == PageGeometry.LEAST_SCALE) continue // below the least: the next test
            assertTrue("$tab $needed $under: $s fits", soloContent(s, needed, under) <= inner + 0.01f)
            if (s != StaffGeometry.runningScale(needed)) {
                assertTrue("$tab $needed $under: ${s + 0.01f} does not", soloContent(s + 0.01f, needed, under) > inner)
            }
        }
    }

    @Test
    fun `solo scale never passes today's running scale`() {
        for (needed in listOf(0f, 63f)) {
            val inner = PageGeometry.pageInner(1000f)
            assertEquals(StaffGeometry.runningScale(needed), PageGeometry.scale(inner, needed, 0f, piano = false), 0f)
        }
    }

    @Test
    fun `duet scale fits the flute, the band and the piano and never passes the duet cap`() {
        for (tab in tabs) for ((needed, under) in tunes) {
            val inner = PageGeometry.pageInner(tab)
            val s = PageGeometry.scale(inner, needed, under, piano = true)
            if (s == PageGeometry.LEAST_SCALE) continue
            assertTrue("$tab $needed $under: $s fits", duetContent(s, needed, under) <= inner + 0.01f)
            if (s != StaffGeometry.duetCap(needed)) {
                assertTrue("$tab $needed $under: ${s + 0.01f} does not", duetContent(s + 0.01f, needed, under) > inner)
            }
        }
        for (needed in listOf(0f, 63f)) {
            val inner = PageGeometry.pageInner(1000f)
            assertEquals(StaffGeometry.duetCap(needed), PageGeometry.scale(inner, needed, 0f, piano = true), 0f)
        }
    }

    @Test
    fun `below the least the scale is 0_8 and the page does not fit`() {
        val short = PageGeometry.pageInner(560f)
        assertEquals(0.8f, PageGeometry.scale(short, 0f, 0f, piano = true), 0f)
        assertFalse(PageGeometry.fits(short, 0f, 0f, piano = true))
        val shorter = PageGeometry.pageInner(480f)
        assertEquals(0.8f, PageGeometry.scale(shorter, 63f, 0f, piano = false), 0f)
        assertFalse(PageGeometry.fits(shorter, 63f, 0f, piano = false))
        // A duet up to c⁴ on the least tab scrolls 35 dp (call 4's table).
        val least = PageGeometry.pageInner(618f)
        assertEquals(0.8f, PageGeometry.scale(least, 63f, 0f, piano = true), 0f)
        assertFalse(PageGeometry.fits(least, 63f, 0f, piano = true))
        assertEquals(35f, duetContent(0.8f, 63f, 0f) - least, 0.01f)
    }

    @Test
    fun `a page that has its scale fits`() {
        for (tab in tabs) {
            val inner = PageGeometry.pageInner(tab)
            assertTrue(PageGeometry.fits(inner, 0f, 0f, piano = false))
            assertTrue(PageGeometry.fits(inner, 63f, 24f, piano = false))
            assertTrue(PageGeometry.fits(inner, 0f, 0f, piano = true))
        }
    }

    @Test
    fun `split gives each part its content and half the spare`() {
        for (tab in tabs) for ((needed, under) in listOf(0f to 0f, 0f to 24f)) {
            val inner = PageGeometry.pageInner(tab) + 40f // room to spare
            val s = PageGeometry.scale(inner, needed, under, piano = true)
            val split = PageGeometry.split(inner, s, needed, under)
            assertEquals(inner, split.flute + split.divider + split.piano, 0.01f)
            assertEquals(PageGeometry.BAND, split.divider, 0f)
            val spare = inner - flute(s, needed, under) - PageGeometry.BAND - PianoGeometry.CARD
            assertEquals(flute(s, needed, under) + spare / 2, split.flute, 0.01f)
            assertEquals(PianoGeometry.CARD + spare / 2, split.piano, 0.01f)
        }
    }

    @Test
    fun `a solo tune up to c3 is drawn at today's running scale on the least tab and the A55`() {
        // With the page holding only the music (2026-12-11) both reach the cap; 1.17 and 1.26 while it held Listen to me's room.
        for (tab in tabs) {
            assertEquals(StaffGeometry.runningScale(0f), PageGeometry.scale(PageGeometry.pageInner(tab), 0f, 0f, piano = false), 0f)
        }
    }

    /**
     * The flute alone stands as near the middle of the page as the 🎹 ＋ strip under it allows (since 2026-12-11, the user's
     * "distribute empty space"): the spare is shared above and below the flute's part, and where half of it is less than
     * the strip the part rises until the strip fits under it; with no spare it stands at the top.
     */
    @Test
    fun `the flute alone stands as near the middle as the strip allows`() {
        // The A55, up to c³ at the cap: 432 - 342.67 = 89.33 spare, the strip's 48 under: 41.33 over the part.
        val a55 = PageGeometry.pageInner(651f)
        val s = PageGeometry.scale(a55, 0f, 0f, piano = false)
        assertEquals(a55 - flute(s, 0f, 0f) - PageGeometry.PIANO_STRIP, PageGeometry.fluteTop(a55, s, 0f, 0f), 0.01f)
        // A tall page: half the spare over the part, as much under it.
        val tall = PageGeometry.pageInner(1000f)
        val t = PageGeometry.scale(tall, 0f, 0f, piano = false)
        assertEquals((tall - flute(t, 0f, 0f)) / 2, PageGeometry.fluteTop(tall, t, 0f, 0f), 0.01f)
        // Every tune on both tabs: the strip fits under the part, and the part is never over the page's top.
        for (tab in tabs) for ((needed, under) in tunes) {
            val inner = PageGeometry.pageInner(tab)
            val scale = PageGeometry.scale(inner, needed, under, piano = false)
            val top = PageGeometry.fluteTop(inner, scale, needed, under)
            assertTrue("$tab $needed $under: $top", top >= 0f)
            assertTrue("$tab $needed $under: the strip under the part", top + flute(scale, needed, under) + PageGeometry.PIANO_STRIP <= inner + 0.01f)
        }
        // A page too short for both: the part at the top.
        val short = PageGeometry.pageInner(480f)
        assertEquals(0f, PageGeometry.fluteTop(short, PageGeometry.scale(short, 63f, 0f, piano = false), 63f, 0f), 0f)
    }
}
