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
        // 618 - 20 - 67 - 16 - (84 + 8) - 32: the stage 5 addendum's table (399 and 432 before the knob's air).
        assertEquals(391f, PageGeometry.pageInner(618f), 0.001f)
        assertEquals(424f, PageGeometry.pageInner(651f), 0.001f)
        assertEquals(59f, PageGeometry.SPEED_ROW, 0f)
    }

    @Test
    fun `solo scale is the largest at which the flute's part and the strip fit`() {
        for (tab in tabs) for ((needed, under) in tunes) {
            val inner = PageGeometry.pageInner(tab)
            val s = PageGeometry.scale(inner, needed, under, piano = null)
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
            assertEquals(StaffGeometry.runningScale(needed), PageGeometry.scale(inner, needed, 0f, piano = null), 0f)
        }
    }

    @Test
    fun `duet scale fits the flute, the band and the piano and never passes the duet cap`() {
        for (tab in tabs) for ((needed, under) in tunes) {
            val inner = PageGeometry.pageInner(tab)
            val s = PageGeometry.scale(inner, needed, under, piano = PianoGeometry.CARD)
            if (s == PageGeometry.LEAST_SCALE) continue
            assertTrue("$tab $needed $under: $s fits", duetContent(s, needed, under) <= inner + 0.01f)
            if (s != StaffGeometry.duetCap(needed)) {
                assertTrue("$tab $needed $under: ${s + 0.01f} does not", duetContent(s + 0.01f, needed, under) > inner)
            }
        }
        for (needed in listOf(0f, 63f)) {
            val inner = PageGeometry.pageInner(1000f)
            assertEquals(StaffGeometry.duetCap(needed), PageGeometry.scale(inner, needed, 0f, piano = PianoGeometry.CARD), 0f)
        }
    }

    @Test
    fun `below the least the scale is 0_8 and the page does not fit`() {
        val short = PageGeometry.pageInner(560f)
        assertEquals(0.8f, PageGeometry.scale(short, 0f, 0f, piano = PianoGeometry.CARD), 0f)
        assertFalse(PageGeometry.fits(short, 0f, 0f, piano = PianoGeometry.CARD))
        val shorter = PageGeometry.pageInner(480f)
        assertEquals(0.8f, PageGeometry.scale(shorter, 63f, 0f, piano = null), 0f)
        assertFalse(PageGeometry.fits(shorter, 63f, 0f, piano = null))
        // A duet up to c⁴ on the least tab scrolls 43 dp (the stage 5 addendum's table; 35 before the knob's air).
        val least = PageGeometry.pageInner(618f)
        assertEquals(0.8f, PageGeometry.scale(least, 63f, 0f, piano = PianoGeometry.CARD), 0f)
        assertFalse(PageGeometry.fits(least, 63f, 0f, piano = PianoGeometry.CARD))
        assertEquals(43f, duetContent(0.8f, 63f, 0f) - least, 0.01f)
    }

    @Test
    fun `a page that has its scale fits`() {
        for (tab in tabs) {
            val inner = PageGeometry.pageInner(tab)
            assertTrue(PageGeometry.fits(inner, 0f, 0f, piano = null))
            assertTrue(PageGeometry.fits(inner, 63f, 24f, piano = null))
            assertTrue(PageGeometry.fits(inner, 0f, 0f, piano = PianoGeometry.CARD))
        }
    }

    @Test
    fun `split gives each part its content and half the spare`() {
        for (tab in tabs) for ((needed, under) in listOf(0f to 0f, 0f to 24f)) {
            val inner = PageGeometry.pageInner(tab) + 40f // room to spare
            val s = PageGeometry.scale(inner, needed, under, piano = PianoGeometry.CARD)
            val split = PageGeometry.split(inner, s, needed, under, PianoGeometry.CARD, namesRow = true)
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
            assertEquals(StaffGeometry.runningScale(0f), PageGeometry.scale(PageGeometry.pageInner(tab), 0f, 0f, piano = null), 0f)
        }
    }

    /**
     * The flute alone stands as near the middle of the page as the 🎹 ＋ strip under it allows (since 2026-12-11, the user's
     * "distribute empty space"): the spare is shared above and below the flute's part, and where half of it is less than
     * the strip the part rises until the strip fits under it; with no spare it stands at the top.
     */
    @Test
    fun `the flute alone stands as near the middle as the strip allows`() {
        // The A55, up to c³ at the cap: 424 - 342.67 = 81.33 spare, the strip's 48 under: 33.33 over the part.
        val a55 = PageGeometry.pageInner(651f)
        val s = PageGeometry.scale(a55, 0f, 0f, piano = null)
        assertEquals(a55 - flute(s, 0f, 0f) - PageGeometry.PIANO_STRIP, PageGeometry.fluteTop(a55, s, 0f, 0f), 0.01f)
        // A tall page: half the spare over the part, as much under it.
        val tall = PageGeometry.pageInner(1000f)
        val t = PageGeometry.scale(tall, 0f, 0f, piano = null)
        assertEquals((tall - flute(t, 0f, 0f)) / 2, PageGeometry.fluteTop(tall, t, 0f, 0f), 0.01f)
        // Every tune on both tabs: the strip fits under the part, and the part is never over the page's top.
        for (tab in tabs) for ((needed, under) in tunes) {
            val inner = PageGeometry.pageInner(tab)
            val scale = PageGeometry.scale(inner, needed, under, piano = null)
            val top = PageGeometry.fluteTop(inner, scale, needed, under)
            assertTrue("$tab $needed $under: $top", top >= 0f)
            assertTrue("$tab $needed $under: the strip under the part", top + flute(scale, needed, under) + PageGeometry.PIANO_STRIP <= inner + 0.01f)
        }
        // A page too short for both: the part at the top.
        val short = PageGeometry.pageInner(480f)
        assertEquals(0f, PageGeometry.fluteTop(short, PageGeometry.scale(short, 63f, 0f, piano = null), 63f, 0f), 0f)
    }

    // ---- Stage 5 (the addendum, 2026-12-11): the knob's air, and a phone on its side ----

    @Test
    fun `upright the knob's air takes 8 dp from the page, 391 at 618, 424 on an A55`() {
        assertEquals(8f, PageGeometry.ROW_AIR, 0f)
        assertEquals(67f, PageGeometry.ROW, 0f)
        assertEquals(PageGeometry.pageInner(618f) + 8f, 618f - 20f - 59f - 16f - 92f - 32f, 0.001f)
    }

    /** On its side the tab less the margins over and under, the row and the page's padding. */
    @Test
    fun `on its side the page's inside is 245 at 360 and 296 on an A55`() {
        assertEquals(245f, PageGeometry.sidewaysInner(360f), 0.001f)
        assertEquals(296f, PageGeometry.sidewaysInner(411f), 0.001f)
    }

    /**
     * The fifth drawing: the piano at its least (112.5), the flute as large as both then allow, nothing scrolls; since
     * 2026-12-11 (the user's pick A) with no names row, whose room (the pills and the gap under them, 42) goes to the music:
     * 0.49 at 360 and 0.72 on an A55, where it was 0.41 and 0.61 with names that could not be whole.
     */
    @Test
    fun `on its side a duet has no names row and both parts are in view, the flute 0_49 at 360 and 0_72 on an A55`() {
        val least = PianoGeometry.LEAST_CARD
        val small = PageGeometry.sidewaysInner(360f)
        assertFalse(PageGeometry.namesRow(least, sideways = true))
        assertEquals((245f - 28f - 112.5f) / 215f, PageGeometry.scale(small, 0f, 0f, least, sideways = true), 0.0001f)
        assertTrue(PageGeometry.fits(small, 0f, 0f, least, sideways = true))
        val a55 = PageGeometry.sidewaysInner(411f)
        assertEquals((296f - 28f - 112.5f) / 215f, PageGeometry.scale(a55, 0f, 0f, least, sideways = true), 0.0001f)
        // Every tune on both: in view, the page filled (a duet up to c⁴ with marks at 360 is 0.35).
        for (inner in listOf(small, a55)) for ((needed, under) in tunes) {
            assertTrue("$inner $needed $under", PageGeometry.fits(inner, needed, under, least, sideways = true))
            val s = PageGeometry.scale(inner, needed, under, least, sideways = true)
            assertEquals("$inner $needed $under: all of the page", inner, PageGeometry.content(s, needed, under, least, namesRow = false), 0.01f)
        }
    }

    /**
     * On its side a duet has no names row whatever the page and the tune (2026-12-11, the user's pick A): a tablet's taller
     * page too, where weighing whole names against the page made the row come and go with the tune (the review of that day).
     * Upright, the flute alone and Listen to me (a flute-only page) keep it.
     */
    @Test
    fun `on its side a duet has no names row on every page, and every other page keeps it`() {
        for (tab in listOf(360f, 411f, 500f, 528f)) for (piano in listOf(PianoGeometry.LEAST_CARD, PianoGeometry.CARD)) {
            assertFalse("$tab dp tall, the piano $piano", PageGeometry.namesRow(piano, sideways = true))
            val inner = PageGeometry.sidewaysInner(tab)
            for ((needed, under) in tunes) {
                val most = (inner - PageGeometry.BAND - piano) / (StaffGeometry.totalHeight(namesRow = false) + needed + under)
                val s = PageGeometry.scale(inner, needed, under, piano, sideways = true)
                assertEquals("$tab $piano $needed $under", most.coerceIn(PageGeometry.SIDEWAYS_LEAST, StaffGeometry.duetCap(needed)), s, 0.0001f)
            }
        }
        assertTrue("upright", PageGeometry.namesRow(PianoGeometry.CARD, sideways = false))
        assertTrue("the flute alone on its side", PageGeometry.namesRow(null, sideways = true))
        assertTrue("the flute alone upright", PageGeometry.namesRow(null, sideways = false))
    }

    @Test
    fun `on its side the flute alone never scrolls on a phone, 0_77 at 360, c4 with marks 0_57`() {
        val small = PageGeometry.sidewaysInner(360f)
        assertEquals((245f - 48f) / 257f, PageGeometry.scale(small, 0f, 0f, null, sideways = true), 0.0001f)
        assertEquals((245f - 48f) / 344f, PageGeometry.scale(small, 63f, 24f, null, sideways = true), 0.0001f)
        for (tab in listOf(360f, 411f)) for ((needed, under) in tunes) {
            assertTrue("$tab $needed $under", PageGeometry.fits(PageGeometry.sidewaysInner(tab), needed, under, null, sideways = true))
        }
        // The cap is upright's: a tall tab on its side (a tablet's zoomed one) draws no larger than today's running scale.
        assertEquals(StaffGeometry.runningScale(0f), PageGeometry.scale(PageGeometry.sidewaysInner(900f), 0f, 0f, null, sideways = true), 0f)
    }

    /** Below [PageGeometry.SIDEWAYS_LEAST] the page is as tall as its content and the screen scrolls (ruling R3). */
    @Test
    fun `on its side under 0_3 the page scrolls`() {
        assertEquals(0.3f, PageGeometry.SIDEWAYS_LEAST, 0f)
        // A piano crowding its lines (150) under a tune up to c⁴ with marks on a phone 360 dp tall, with no names row: 0.22 by
        // the rule, drawn at 0.3, 23.6 dp past the page. With no high note or mark the same piano fits (0.31).
        val small = PageGeometry.sidewaysInner(360f)
        assertEquals(0.3f, PageGeometry.scale(small, 63f, 24f, PianoGeometry.CARD, sideways = true), 0f)
        assertFalse(PageGeometry.fits(small, 63f, 24f, PianoGeometry.CARD, sideways = true))
        assertEquals(23.6f, PageGeometry.content(0.3f, 63f, 24f, PianoGeometry.CARD, namesRow = false) - small, 0.01f)
        assertTrue(PageGeometry.fits(small, 0f, 0f, PianoGeometry.CARD, sideways = true))
        // Upright keeps its floor of 0.8.
        assertEquals(0.8f, PageGeometry.scale(small, 0f, 0f, PianoGeometry.CARD), 0f)
    }

    @Test
    fun `on its side split gives the piano its least and half the spare`() {
        val inner = PageGeometry.sidewaysInner(411f)
        val least = PianoGeometry.LEAST_CARD
        val s = PageGeometry.scale(inner, 0f, 0f, least, sideways = true)
        val split = PageGeometry.split(inner, s, 0f, 0f, least, namesRow = false)
        assertEquals(inner, split.flute + split.divider + split.piano, 0.01f)
        assertEquals(least, split.piano, 0.01f)
        // A tablet's taller page shares its spare as upright does.
        val tall = inner + 40f
        val t = PageGeometry.split(tall, s, 0f, 0f, least, namesRow = false)
        assertEquals(least + 20f, t.piano, 0.01f)
    }
}
