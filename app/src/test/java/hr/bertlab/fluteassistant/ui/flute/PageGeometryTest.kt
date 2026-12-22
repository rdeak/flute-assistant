// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.domain.engrave.StaffLine
import hr.bertlab.fluteassistant.domain.score.Hand
import hr.bertlab.fluteassistant.domain.score.PianoNote
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.score
import kotlin.random.Random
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

    /** The flute alone at rest, upright: the words row (since 2026-12-17), its part and the 🎹 strip under it. */
    private fun soloContent(scale: Float, needed: Float, under: Float) =
        PageGeometry.WORDS_ROW + flute(scale, needed, under) + PageGeometry.PIANO_STRIP

    /** The flute's part beside the piano: its names row and no marks row (since 2026-12-11, the strip went to the music). */
    private fun duetFlute(scale: Float, needed: Float, under: Float) =
        (StaffGeometry.NAMES_TOP + StaffGeometry.PILL_HEIGHT + StaffGeometry.PILL_ARC_ROOM + needed + under) * scale

    /** A duet: the flute, the band between the halves and the piano's card. */
    private fun duetContent(scale: Float, needed: Float, under: Float) = duetFlute(scale, needed, under) + 28f + PianoGeometry.CARD

    /** The page's piano's lines on its side as the first screen asks for them, the scale they leave the page, and what its row then needs. */
    private fun assertTheLinesHoldTheRow(duet: Score, tab: Float, density: Float, drawsHigh: Int? = null) {
        val needed = StaffGeometry.roomOver(duet)
        val under = MarkGeometry.under(duet.line.items)
        val inner = PageGeometry.sidewaysInner(tab)
        val height = PageGeometry.sidewaysPiano(duet, inner, needed, under, density)
        val scale = PageGeometry.scale(inner, needed, under, height, sideways = true)
        val drawn = PianoGeometry.rowPage(duet, StaffLine.of(duet), scale, density)
        if (drawsHigh != null) {
            assertTrue("$tab at $density: the row draws the high note at $scale", drawn.chords.any { chord -> chord.notes.any { it.pitch.midi == drawsHigh } })
        }
        val needs = PianoGeometry.sidewaysHeight(drawn)
        assertTrue("$tab at $density, the page at $scale: the lines are $height tall and what the row draws needs $needs", needs <= height + 0.001f)
    }

    /**
     * On its side the piano's lines are as tall as they need (ruling R1) and the page's scale goes by them, so they must hold
     * what the row then draws. Under the flute's sixteenths the row is at its widest, 19 dp for a triplet sixteenth at the
     * page's full size, and on the A55 (411 dp tall) a high note that long after another is drawn
     * (the review of 2026-12-22: asked on a row of a dp a tick, it was left out of the count, and drawn out of its lines'
     * room). On a phone 360 dp tall the page is too small to draw it; the next test holds whatever is drawn there.
     */
    @Test
    fun `on its side the piano's lines hold a fast high note the row draws`() {
        val duet = score(List(16) { n(72, 1) }).copy(
            piano = PianoPart.of(
                listOf(
                    PianoNote(Pitch.of(72), PianoTime(0), PianoTime(8), Hand.UPPER),
                    PianoNote(Pitch.of(88), PianoTime(8), PianoTime(8), Hand.UPPER),
                    PianoNote(Pitch.of(48), PianoTime(0), PianoTime(4 * PianoTime.PER_QUARTER), Hand.LOWER),
                ),
            ),
        )
        for (density in listOf(2f, 2.625f, 3f)) assertTheLinesHoldTheRow(duet, tab = 411f, density, drawsHigh = 88)
    }

    /** And whatever the tune: random flute lines over random pianos with notes as close as a twenty-fourth of a quarter. */
    @Test
    fun `on its side the piano's lines hold what the row draws, whatever the tune`() {
        val random = Random(22)
        repeat(300) {
            val values = List(4 + random.nextInt(20)) { listOf(1, 1, 2, 2, 3, 4, 6, 8).random(random) }
            val ticks = values.sum() * PianoTime.PER_QUARTER / 4
            val notes = List(1 + random.nextInt(24)) {
                val midi = random.nextInt(PianoPart.LOWEST, PianoPart.HIGHEST + 1)
                PianoNote(Pitch.of(midi), PianoTime(2 * random.nextInt(ticks / 2)), PianoTime(listOf(4, 6, 8, 12, 24, 48).random(random)), if (midi >= 60) Hand.UPPER else Hand.LOWER)
            }
            val duet = score(values.map { n(60 + random.nextInt(37), it) }).copy(piano = PianoPart.of(notes))
            for (tab in listOf(360f, 411f)) assertTheLinesHoldTheRow(duet, tab, density = 2.625f)
        }
    }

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
        // A duet up to c⁴ on the least tab scrolls 26.2 dp: 43 with the marks row (the stage 5 addendum's table; 35 before
        // the knob's air), until the strip went to the music (2026-12-11).
        val least = PageGeometry.pageInner(618f)
        assertEquals(0.8f, PageGeometry.scale(least, 63f, 0f, piano = PianoGeometry.CARD), 0f)
        assertFalse(PageGeometry.fits(least, 63f, 0f, piano = PianoGeometry.CARD))
        assertEquals(26.2f, duetContent(0.8f, 63f, 0f) - least, 0.01f)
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
            assertEquals(inner, split.flute + PageGeometry.BAND + split.piano, 0.01f)
            val spare = inner - duetFlute(s, needed, under) - PageGeometry.BAND - PianoGeometry.CARD
            assertEquals(duetFlute(s, needed, under) + spare / 2, split.flute, 0.01f)
            assertEquals(PianoGeometry.CARD + spare / 2, split.piano, 0.01f)
        }
    }

    @Test
    fun `a solo tune up to c3 is drawn at today's running scale on the A55 and at 1_23 on the least tab`() {
        // With the page holding only the music (2026-12-11) both reached the cap; 1.17 and 1.26 while it held Listen to me's
        // room. Since the words row (2026-12-17) the least tab's is 1.23: (391 - 28 - 48) / 257.
        assertEquals(StaffGeometry.runningScale(0f), PageGeometry.scale(PageGeometry.pageInner(651f), 0f, 0f, piano = null), 0f)
        assertEquals((391f - 28f - 48f) / 257f, PageGeometry.scale(PageGeometry.pageInner(618f), 0f, 0f, piano = null), 0.0001f)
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
        // Every tune on both tabs: the strip fits under the part, and the part is never over the words row's foot.
        for (tab in tabs) for ((needed, under) in tunes) {
            val inner = PageGeometry.pageInner(tab)
            val scale = PageGeometry.scale(inner, needed, under, piano = null)
            val top = PageGeometry.fluteTop(inner, scale, needed, under)
            assertTrue("$tab $needed $under: $top", top >= PageGeometry.WORDS_ROW)
            assertTrue("$tab $needed $under: the strip under the part", top + flute(scale, needed, under) + PageGeometry.PIANO_STRIP <= inner + 0.01f)
        }
        // A page too short for both: the part at the top (the screen scrolls before this: it never lays a page out shorter
        // than its content).
        val short = PageGeometry.pageInner(480f)
        assertEquals(0f, PageGeometry.fluteTop(short, PageGeometry.scale(short, 63f, 0f, piano = null), 63f, 0f), 0f)
        // On its side there is no words row (the words are in the knob's row): the part may stand at the top.
        assertEquals(0f, PageGeometry.fluteTop(short, PageGeometry.scale(short, 63f, 0f, null, sideways = true), 63f, 0f, wordsRow = PageGeometry.wordsRow(null, sideways = true)), 0f)
    }

    // ---- Stage 5 (the addendum, 2026-12-11): the knob's air, and a phone on its side ----

    @Test
    fun `upright the knob's air takes 8 dp from the page, 391 at 618, 424 on an A55`() {
        assertEquals(8f, PageGeometry.ROW_AIR, 0f)
        assertEquals(67f, PageGeometry.ROW, 0f)
        assertEquals(618f - 20f - 59f - 16f - 92f - 32f, PageGeometry.pageInner(618f) + 8f, 0.001f)
    }

    /** On its side the tab less the margins over and under, the row and the page's padding. */
    @Test
    fun `on its side the page's inside is 245 at 360 and 296 on an A55`() {
        assertEquals(245f, PageGeometry.sidewaysInner(360f), 0.001f)
        assertEquals(296f, PageGeometry.sidewaysInner(411f), 0.001f)
    }

    /**
     * The fifth drawing: the piano at its least (112.5), the flute as large as both then allow, nothing scrolls; since
     * 2026-12-11 (the user's pick A) with no names row, whose room (the pills and the gap under them, 42) goes to the music,
     * and since that evening no marks row either (26, the user: "give it to music"): 0.55 at 360 and 0.82 on an A55, where
     * it was 0.49 and 0.72 with the marks row, and 0.41 and 0.61 with names that could not be whole.
     */
    @Test
    fun `on its side a duet has no names row and both parts are in view, the flute 0_55 at 360 and 0_82 on an A55`() {
        val least = PianoGeometry.LEAST_CARD
        val small = PageGeometry.sidewaysInner(360f)
        assertFalse(PageGeometry.namesRow(least, sideways = true))
        assertEquals((245f - 28f - 112.5f) / 189f, PageGeometry.scale(small, 0f, 0f, least, sideways = true), 0.0001f)
        assertTrue(PageGeometry.fits(small, 0f, 0f, least, sideways = true))
        val a55 = PageGeometry.sidewaysInner(411f)
        assertEquals((296f - 28f - 112.5f) / 189f, PageGeometry.scale(a55, 0f, 0f, least, sideways = true), 0.0001f)
        // Every tune on both: in view, the page filled (a duet up to c⁴ with marks at 360 is 0.38).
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
                val most = (inner - PageGeometry.BAND - piano) / (StaffGeometry.totalHeight(namesRow = false, marksRow = false) + needed + under)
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
        // A piano crowding its lines (150) under a tune up to c⁴ with marks on a phone 360 dp tall, with no names row and no
        // marks row: 0.24 by the rule, drawn at 0.3, 15.8 dp past the page (23.6 with the marks row, until the strip went to
        // the music, 2026-12-11). With no high note or mark the same piano fits (0.35).
        val small = PageGeometry.sidewaysInner(360f)
        assertEquals(0.3f, PageGeometry.scale(small, 63f, 24f, PianoGeometry.CARD, sideways = true), 0f)
        assertFalse(PageGeometry.fits(small, 63f, 24f, PianoGeometry.CARD, sideways = true))
        assertEquals(15.8f, PageGeometry.content(0.3f, 63f, 24f, PianoGeometry.CARD, namesRow = false) - small, 0.01f)
        assertTrue(PageGeometry.fits(small, 0f, 0f, PianoGeometry.CARD, sideways = true))
        // Upright keeps its floor of 0.8.
        assertEquals(0.8f, PageGeometry.scale(small, 0f, 0f, PianoGeometry.CARD), 0f)
    }

    // ---- The last run (2026-12-11): a page with the piano has no marks row ----

    /**
     * The marks stand on Listen to me's screen alone, which never shows the piano (since 2026-12-11), so a page with the piano
     * has no marks row, upright or on its side: the user, "give it to music". The flute alone keeps it.
     */
    @Test
    fun `a page with the piano has no marks row`() {
        assertFalse(PageGeometry.marksRow(120f))
        assertFalse(PageGeometry.marksRow(PianoGeometry.CARD))
        assertTrue(PageGeometry.marksRow(null))
    }

    /**
     * The strip goes to the music: a duet upright on the least tab and on its side at 640 x 360 is drawn larger than the same
     * page would be with the flute's marks row in it, each worked out from the page's content.
     */
    @Test
    fun `the strip goes to the music`() {
        val upright = Triple(PageGeometry.pageInner(618f), PianoGeometry.CARD, false)
        val onItsSide = Triple(PageGeometry.sidewaysInner(360f), PianoGeometry.LEAST_CARD, true)
        for ((inner, piano, sideways) in listOf(upright, onItsSide)) for ((needed, under) in listOf(0f to 0f, 0f to 24f)) {
            val case = "${if (sideways) "on its side" else "upright"} $needed $under"
            val namesRow = PageGeometry.namesRow(piano, sideways)
            val s = PageGeometry.scale(inner, needed, under, piano, sideways)
            // The page's content is a straight line in the scale: what it holds at no scale, and how much it grows by one. With
            // the marks row in it the flute's part is that much taller, and the rest of the page as it is.
            fun withMarksRow(scale: Float) = PageGeometry.content(scale, needed, under, piano, namesRow) +
                PageGeometry.flute(scale, needed, under, namesRow, marksRow = true) - PageGeometry.flute(scale, needed, under, namesRow, marksRow = false)
            val fixed = withMarksRow(0f)
            val withStrip = (inner - fixed) / (withMarksRow(1f) - fixed)
            assertTrue("$case: $s fits", PageGeometry.content(s, needed, under, piano, namesRow) <= inner + 0.01f)
            assertTrue("$case: $s is larger than $withStrip, the page with the marks row", s > withStrip + 0.01f)
        }
    }

    @Test
    fun `on its side split gives the piano its least and half the spare`() {
        val inner = PageGeometry.sidewaysInner(411f)
        val least = PianoGeometry.LEAST_CARD
        val s = PageGeometry.scale(inner, 0f, 0f, least, sideways = true)
        val split = PageGeometry.split(inner, s, 0f, 0f, least, namesRow = false)
        assertEquals(inner, split.flute + PageGeometry.BAND + split.piano, 0.01f)
        assertEquals(least, split.piano, 0.01f)
        // A tablet's taller page shares its spare as upright does.
        val tall = inner + 40f
        val t = PageGeometry.split(tall, s, 0f, 0f, least, namesRow = false)
        assertEquals(least + 20f, t.piano, 0.01f)
    }
    // ---- The words row (since 2026-12-17, spec `2026-12-17-flute-first-screen-focus-design.md`) ----

    /**
     * An upright flute-alone page keeps a row at its top for the words that say what a tap and a hold do (the piano folded,
     * or none), so the flute and the 🎹 strip share what is left; the flute never stands above the row's foot.
     */
    @Suppress("KotlinMisorderedAssertEqualsArguments")
    @Test
    fun `an upright flute-alone page keeps the words row over the flute and the strip under it`() {
        val height = StaffGeometry.totalHeight(namesRow = true, marksRow = true)
        val scale = PageGeometry.scale(391f, 0f, 0f, piano = null)
        assertEquals((391f - PageGeometry.WORDS_ROW - PageGeometry.PIANO_STRIP) / height, scale, 0.001f)
        assertEquals(1.23f, scale, 0.005f)
        assertTrue(PageGeometry.fluteTop(391f, scale, 0f, 0f) >= PageGeometry.WORDS_ROW)
    }

    /** The row is an upright flute-alone page's alone: beside an open piano there are no words (pick B), and on its side they stand in the knob's row. */
    @Test
    fun `the words row is on an upright flute-alone page only`() {
        assertTrue(PageGeometry.wordsRow(null, sideways = false))
        assertFalse(PageGeometry.wordsRow(PianoGeometry.CARD, sideways = false))
        assertFalse(PageGeometry.wordsRow(null, sideways = true))
        assertFalse(PageGeometry.wordsRow(PianoGeometry.LEAST_CARD, sideways = true))
    }

    /** A tune with room over its part stands where it stood: the row comes out of the air over the flute. */
    @Test
    fun `a tune with room stands where it stood`() {
        val a55 = PageGeometry.pageInner(651f)
        val scale = PageGeometry.scale(a55, 0f, 0f, piano = null)
        assertEquals(StaffGeometry.runningScale(0f), scale, 0f)
        val spare = a55 - PageGeometry.flute(scale, 0f, 0f, namesRow = true)
        val today = minOf(spare / 2, spare - PageGeometry.PIANO_STRIP)
        assertTrue(today >= PageGeometry.WORDS_ROW)
        assertEquals(today, PageGeometry.fluteTop(a55, scale, 0f, 0f), 0.01f)
    }
    /**
     * The page as laid out can be a dp shorter than the inside its scale was worked out for (the rows over and under it are
     * rounded to whole pixels: 390.28 on a 360 x 618 phone at 2.625, against 391). Where the flute then fills the page, the
     * strip still stands under the part: the words row's air gives way, by under a dp, never the strip.
     */
    @Test
    fun `a page a dp short of its inside still has the strip under the part`() {
        val scale = PageGeometry.scale(391f, 0f, 0f, piano = null)
        val laidOut = 390.28f
        val top = PageGeometry.fluteTop(laidOut, scale, 0f, 0f)
        assertTrue("$top", top + flute(scale, 0f, 0f) + PageGeometry.PIANO_STRIP <= laidOut + 0.01f)
        assertTrue("$top: under a dp into the words row's air", top >= PageGeometry.WORDS_ROW - 1f)
    }

    /**
     * The flute's 🗑️ (since 2026-12-17): its middle in the room before the first step, never so far right that its 48 dp touch
     * box reaches the first step's (a hold there chooses the part), and never further left than `least`.
     */
    @Test
    fun `the flute's bin stands in the room before the first step and its touch box never reaches it`() {
        // Room enough: the middle of the room before the first step (four sharps at 1: 97 dp).
        assertEquals(48.5f, PageGeometry.binMiddle(partStart = 0f, clip = 97f, least = 9f)!!, 0.01f)
        // At the room's half under 24 dp (the plain clip at 0.8, 45.6 dp): the touch box's right on the first step's left.
        assertEquals(45.6f - 24f, PageGeometry.binMiddle(partStart = 0f, clip = 45.6f, least = 9f)!!, 0.01f)
        // A gutter before the part: the same, that far in.
        assertEquals(40f + 45.6f - 24f, PageGeometry.binMiddle(partStart = 40f, clip = 45.6f, least = 9f)!!, 0.01f)
        // Drawn so small on its side that the key would have to stand left of least (over the card's outline): none, as the
        // words where they do not fit.
        assertEquals(null, PageGeometry.binMiddle(partStart = 0f, clip = 20f, least = 9f))
        assertEquals(9f, PageGeometry.binMiddle(partStart = 0f, clip = 33f, least = 9f)!!, 0.01f)
        // Upright the page is never drawn under 0.8, so the key always stands there.
        val upright = StaffGeometry.NOTES_CLIP * PageGeometry.LEAST_SCALE
        assertTrue(PageGeometry.binMiddle(partStart = 0f, clip = upright, least = 9f) != null)
        for (clip in listOf(30f, 40f, 45.6f, 48f, 57f, 97f, 127f)) {
            val middle = PageGeometry.binMiddle(partStart = 0f, clip = clip, least = -100f)!!
            assertTrue("$clip: the touch box clear of the first step", middle + PageGeometry.TOUCH / 2 <= clip + 0.001f)
        }
    }

    /**
     * The final review of stage 2: down the part, the flute's bin stands on the names row's middle, but never so low that its
     * touch box (its face and its shadow) passes the part's foot, and none where its face would come within [PageGeometry.BIN_AIR] of the
     * clef's foot over it.
     */
    @Test
    fun `the flute's bin stands on the names row, inside its part and clear of the clef`() {
        fun height(scale: Float, needed: Float = 0f, under: Float = 0f, marksRow: Boolean = true) =
            tuneStaffHeight(scale, needed, under, namesRow = true, marksRow = marksRow).value
        // At 1, the flute alone: on the names row's middle.
        assertEquals(207f, PageGeometry.binDown(1f, 0f, 0f, height(1f))!!, 0.01f)
        // Beside an open piano at 0.8 (no marks row: 29 dp under the middle): lifted to keep its box in the part.
        assertEquals(height(0.8f, marksRow = false) - 24f, PageGeometry.binDown(0.8f, 0f, 0f, height(0.8f, marksRow = false))!!, 0.01f)
        // The least phone on its side, a tune up to c⁴ (MIDI 96) at 0.62: it stands.
        val c4 = StaffGeometry.roomOver(score(n(96, 4)).line.items)
        assertTrue(PageGeometry.binDown(0.62f, c4, 0f, height(0.62f, c4)) != null)
        // At 0.49 its face would touch the clef's foot: none.
        assertEquals(null, PageGeometry.binDown(0.49f, 0f, 0f, height(0.49f)))
        for (scale in (30..200 step 5).map { it / 100f }) {
            for (needed in listOf(0f, c4)) for (under in listOf(0f, 24f)) for (marksRow in listOf(true, false)) {
                val foot = height(scale, needed, under, marksRow)
                val middle = PageGeometry.binDown(scale, needed, under, foot)
                val case = "$scale, $needed over, $under under, marks row $marksRow"
                if (scale >= PageGeometry.LEAST_SCALE) assertTrue("$case: upright it always stands", middle != null)
                if (middle == null) continue
                assertTrue("$case: inside the part", middle + PageGeometry.TOUCH / 2 <= foot + 0.001f)
                assertTrue(
                    "$case: clear of the clef's foot",
                    middle - PageGeometry.BIN_FACE / 2 >= (needed + StaffGeometry.CLEF_FOOT_Y) * scale + PageGeometry.BIN_AIR - 0.001f,
                )
            }
        }
    }
}
