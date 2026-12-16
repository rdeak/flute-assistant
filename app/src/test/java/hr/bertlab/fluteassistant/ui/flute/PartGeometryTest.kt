// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import hr.bertlab.fluteassistant.ui.common.StageCorner
import hr.bertlab.fluteassistant.ui.common.StagePadding
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

/**
 * Where the chosen part's ✕ stands on its band (spec `2026-12-15-flute-play-a-part-design.md`, "The ✕"), and when the words
 * that say how to choose a part fit whole.
 */
class PartGeometryTest {

    @Test
    fun `the clear key stands at the band's right end`() {
        assertEquals(200f, PartGeometry.closeX(bandLeft = 100f, bandRight = 200f, viewLeft = 0f, viewRight = 400f))
    }

    @Test
    fun `the clear key stays in view while the band runs past the page`() {
        assertEquals(400f - PartGeometry.CLOSE / 2, PartGeometry.closeX(bandLeft = 100f, bandRight = 600f, viewLeft = 0f, viewRight = 400f))
    }

    @Test
    fun `the clear key stands on the middle of a narrow band`() {
        assertEquals(110f, PartGeometry.closeX(bandLeft = 100f, bandRight = 120f, viewLeft = 0f, viewRight = 400f))
    }

    @Test
    fun `a band out of view has no clear key`() {
        assertNull(PartGeometry.closeX(bandLeft = 500f, bandRight = 600f, viewLeft = 0f, viewRight = 400f))
        assertNull(PartGeometry.closeX(bandLeft = -300f, bandRight = -20f, viewLeft = 0f, viewRight = 400f))
    }

    @Test
    fun `over a sliver of band at the row's left the clear key stays half a key in from the clip`() {
        // The row starts at 50, after the clef: the ✕ stays off the clef.
        assertEquals(50f + PartGeometry.CLOSE / 2, PartGeometry.closeX(bandLeft = -100f, bandRight = 56f, viewLeft = 50f, viewRight = 400f))
    }

    @Test
    fun `a narrow band's clear key is clamped on both sides`() {
        // Its middle at the clip, then at the row's right edge: half a ✕ in from each.
        assertEquals(50f + PartGeometry.CLOSE / 2, PartGeometry.closeX(bandLeft = 40f, bandRight = 60f, viewLeft = 50f, viewRight = 400f))
        assertEquals(400f - PartGeometry.CLOSE / 2, PartGeometry.closeX(bandLeft = 390f, bandRight = 410f, viewLeft = 50f, viewRight = 400f))
    }

    @Test
    fun `on a row too narrow for both clamps the right one wins`() {
        // A row 20 wide, under a ✕: half a ✕ in from its left is 14, from its right 6.
        assertEquals(20f - PartGeometry.CLOSE / 2, PartGeometry.closeX(bandLeft = 0f, bandRight = 20f, viewLeft = 0f, viewRight = 20f))
    }

    @Test
    fun `words as wide as their box fit whole`() {
        assertTrue(PartGeometry.wordsFit(wordsWidth = 200f, wordsHeight = 37f, boxWidth = 200f, boxHeight = 48f))
        assertTrue(PartGeometry.wordsFit(wordsWidth = 150f, wordsHeight = 37f, boxWidth = 200f, boxHeight = 48f))
    }

    @Test
    fun `words a part of a pixel wider than their box do not fit`() {
        assertFalse(PartGeometry.wordsFit(wordsWidth = 200.2f, wordsHeight = 37f, boxWidth = 200f, boxHeight = 48f))
        assertFalse(PartGeometry.wordsFit(wordsWidth = 260f, wordsHeight = 37f, boxWidth = 200f, boxHeight = 48f))
    }

    @Test
    fun `the padding is taken from both sides of the box`() {
        assertTrue(PartGeometry.wordsFit(wordsWidth = 176f, wordsHeight = 37f, boxWidth = 200f, boxHeight = 48f, padding = 12f))
        assertFalse(PartGeometry.wordsFit(wordsWidth = 177f, wordsHeight = 37f, boxWidth = 200f, boxHeight = 48f, padding = 12f))
    }

    @Test
    fun `words as tall as their box fit whole and a box a pixel shorter leaves them out`() {
        // The stage 1 gate (2026-12-16): the shortest box built was 19.2 dp for a 19.1 dp line at the floor, 0.1 dp to spare.
        // A line is laid out whole pixels tall, its measure rounded up, as across.
        assertTrue("as tall", PartGeometry.wordsFit(wordsWidth = 150f, wordsHeight = 37f, boxWidth = 200f, boxHeight = 37f))
        assertTrue("taller", PartGeometry.wordsFit(wordsWidth = 150f, wordsHeight = 37f, boxWidth = 200f, boxHeight = 38f))
        assertTrue("a part of a pixel under it", PartGeometry.wordsFit(wordsWidth = 150f, wordsHeight = 36.4f, boxWidth = 200f, boxHeight = 37f))
        assertFalse("a pixel shorter", PartGeometry.wordsFit(wordsWidth = 150f, wordsHeight = 37f, boxWidth = 200f, boxHeight = 36f))
        assertFalse("a part of a pixel over it", PartGeometry.wordsFit(wordsWidth = 150f, wordsHeight = 37.2f, boxWidth = 200f, boxHeight = 37f))
    }

    @Test
    fun `each handle hangs under the band's foot, outward of its end, its point at the end`() {
        // The first one left of its end, the last one right of its: a handle's middle half a handle out and half a handle down.
        assertEquals(100f - PartGeometry.HANDLE / 2, PartGeometry.handleX(tip = 100f, left = true))
        assertEquals(200f + PartGeometry.HANDLE / 2, PartGeometry.handleX(tip = 200f, left = false))
        assertEquals(300f + PartGeometry.HANDLE / 2, PartGeometry.handleY(foot = 300f))
    }

    @Test
    fun `in a duet the band's foot leaves a whole handle and the slack above the card's outline`() {
        // A page whose inside ends at 500 dp, in a card that pads it 16 dp and draws a 3 dp outline: the card shows 13 dp under
        // the page's inside, so a 24 dp handle with 1 dp to spare hangs from 12 dp over it.
        assertEquals(1f, PartGeometry.SLACK)
        assertEquals(488f, PartGeometry.duetFoot(innerBottom = 500f, padding = 16f, outline = 3f))
        // With the app's card, a handle hung from that foot ends SLACK over the outline's inner edge.
        val foot = PartGeometry.duetFoot(innerBottom = 500f, padding = StagePadding.value, outline = OutlineWidth.value)
        assertEquals(500f + StagePadding.value - OutlineWidth.value - PartGeometry.SLACK, PartGeometry.handleY(foot) + PartGeometry.HANDLE / 2)
    }

    @Test
    fun `a turned last handle at the row's very end stands inside the card's round corner with half the slack to spare`() {
        // The stage 1 gate: the emulator drew this handle 0.71 dp past the arc where the JVM reckoned 0.46, its foot then a
        // handle over the outline. The row's end at the page's inner right, the handle turned (left of its end), on the duet's
        // foot: its round stays inside the outline's inner arc by at least half the slack, which a device's whole pixels keep.
        val inner = 380f
        val cardRight = PartGeometry.shows(inner, padding = StagePadding.value, outline = OutlineWidth.value)
        val cardBottom = PartGeometry.shows(500f, padding = StagePadding.value, outline = OutlineWidth.value)
        val corner = (StageCorner - OutlineWidth).value
        val x = PartGeometry.handleX(tip = inner, left = true)
        val y = PartGeometry.handleY(PartGeometry.duetFoot(500f, padding = StagePadding.value, outline = OutlineWidth.value))
        val out = hypot(x - (cardRight - corner), y - (cardBottom - corner)) + PartGeometry.HANDLE / 2 - corner
        assertTrue("the round $out dp past the arc", out <= -PartGeometry.SLACK / 2)
        // A handle's foot alone over the outline, as before the gate, left it past the arc.
        val before = hypot(x - (cardRight - corner), y + PartGeometry.SLACK - (cardBottom - corner)) + PartGeometry.HANDLE / 2 - corner
        assertTrue("before: $before dp past the arc", before > 0f)
    }

    @Test
    fun `in a duet the band's foot stands under the piano's lines whatever the piano`() {
        // The piano's lines keep at least MIN_BOTTOM spaces, a space never under LEAST_GAP, under the lower staff's bottom line
        // inside their card (PianoGeometry.fit), and their card never reaches under the page's inside (a page with no spare is
        // as tall as what it holds): so the bottom line stands at least that much over the page's inside, and the foot, which
        // goes by the page alone, under it by what is left (4.75 dp).
        val inner = 500f
        val lowestLine = inner - PianoGeometry.MIN_BOTTOM * PianoGeometry.LEAST_GAP
        val foot = PartGeometry.duetFoot(innerBottom = inner, padding = StagePadding.value, outline = OutlineWidth.value)
        assertTrue("the foot ${inner - foot} dp over the page's inside, the line at least ${inner - lowestLine}", foot > lowestLine)
    }

    @Test
    fun `a finger on both handles takes the one whose middle is the nearer, the first on a tie`() {
        assertTrue(PartGeometry.nearerIsFirst(first = 100f, last = 130f, x = 114f))
        assertFalse(PartGeometry.nearerIsFirst(first = 100f, last = 130f, x = 116f))
        assertTrue(PartGeometry.nearerIsFirst(first = 100f, last = 130f, x = 115f))
        // Both hanging left of their ends at the card's right side: the last's middle can stand left of the finger too.
        assertFalse(PartGeometry.nearerIsFirst(first = 88f, last = 123f, x = 140f))
    }

    @Test
    fun `the last handle hangs left of its end where hanging right the card's side would cut it`() {
        // A page 380 dp inside, a card padding it by 16 and drawing a 3 dp outline: the card shows to 393. Its foot far above
        // the card's bottom corner, as with the flute alone, where only the side can cut it.
        val cardRight = PartGeometry.shows(380f, padding = 16f, outline = 3f)
        assertEquals(393f, cardRight)
        val cardBottom = PartGeometry.shows(500f, padding = 16f, outline = 3f)
        val corner = 32f - 3f
        val foot = 400f
        // Hanging right it takes a handle's width past its end: whole with the slack to spare up to an end at 368, turned past it.
        assertFalse(PartGeometry.lastHangsLeft(tip = 368f, foot, cardRight, cardBottom, corner))
        assertTrue(PartGeometry.lastHangsLeft(tip = 368.5f, foot, cardRight, cardBottom, corner))
        assertTrue(PartGeometry.lastHangsLeft(tip = 380f, foot, cardRight, cardBottom, corner))
        // Turned, it stands left of its end, as the first one does.
        assertEquals(380f - PartGeometry.HANDLE / 2, PartGeometry.handleX(tip = 380f, left = true))
    }

    @Test
    fun `with its foot on the outline the last handle also turns where the card's round corner would cut it`() {
        // The duet: the band's foot a handle and the slack over the outline's inner edge, within the corner's height.
        val cardRight = PartGeometry.shows(380f, padding = 16f, outline = 3f)
        val cardBottom = PartGeometry.shows(500f, padding = 16f, outline = 3f)
        val corner = 32f - 3f
        val foot = PartGeometry.duetFoot(500f, padding = 16f, outline = 3f)
        // Hanging right, its round stays inside the corner's arc while its middle stands no further right than the arc's
        // middle: an end up to the arc's radius and half a handle in from the card's side.
        val last = cardRight - corner - PartGeometry.HANDLE / 2
        assertFalse(PartGeometry.lastHangsLeft(tip = last, foot, cardRight, cardBottom, corner))
        assertTrue(PartGeometry.lastHangsLeft(tip = last + 0.5f, foot, cardRight, cardBottom, corner))
        // Within a handle's height of the corner's foot but higher up: its middle over the arc's middle, so the side alone.
        val high = cardBottom - corner - PartGeometry.HANDLE
        assertFalse(PartGeometry.lastHangsLeft(tip = last + 10f, high, cardRight, cardBottom, corner))
        // The side still turns it, whatever the corner.
        assertTrue(PartGeometry.lastHangsLeft(tip = 380f, high, cardRight, cardBottom, corner))
    }

    @Test
    fun `a handle leaves the card past its side or past its round corner's arc`() {
        // A card showing to 393 across and 513 down, its corners 29 round: the arc's middle at 364, 484. Each asked with the
        // slack to spare: the side at 392, the arc 28 round.
        val inside = { x: Float, y: Float -> !PartGeometry.leavesCard(x, y, cardRight = 393f, cardBottom = 513f, corner = 29f) }
        assertTrue("a circle the slack in from the side", inside(380f, 300f))
        assertFalse("nearer the side than the slack", inside(380.5f, 300f))
        assertTrue("the arc's middle", inside(364f, 484f))
        // Half a handle and the slack less than the arc's radius from its middle, down and right: 16 dp along the diagonal.
        val along = 16f / kotlin.math.sqrt(2f)
        assertTrue("on the arc less the slack", inside(364f + along - 0.01f, 484f + along - 0.01f))
        assertFalse("past it", inside(364f + along + 0.2f, 484f + along + 0.2f))
        assertTrue("under the arc's middle but left of it", inside(363f, 500f))
    }

    @Test
    fun `with the flute alone the band's foot stands under the names, but never lower than a handle over the strip`() {
        assertEquals(268f, PartGeometry.soloFoot(namesFoot = 268f, stripTop = 340f))
        assertEquals(264f, PartGeometry.soloFoot(namesFoot = 268.9f, stripTop = 288f))
        assertEquals(264f, PartGeometry.soloFoot(namesFoot = 264f, stripTop = 288f))
    }

    @Test
    fun `a handle hung from either foot never reaches past the card's bottom or the strip's top`() {
        // What leavesCard leaves out: its bottom. The card's visible bottom under a duet's band, the strip's top under a flute
        // alone's, whatever the page and wherever the names end.
        for (inner in listOf(240f, 333.3f, 500f, 871.25f)) {
            val shows = PartGeometry.shows(inner, padding = StagePadding.value, outline = OutlineWidth.value)
            val duet = PartGeometry.duetFoot(inner, padding = StagePadding.value, outline = OutlineWidth.value)
            assertTrue("with a piano, a page to $inner: the handle's bottom ${duet + PartGeometry.HANDLE}, the card's $shows", duet + PartGeometry.HANDLE <= shows)
            val strip = inner - PageGeometry.PIANO_STRIP
            for (names in listOf(strip - 80f, strip - PartGeometry.HANDLE, strip - 10f, strip + 5f)) {
                val solo = PartGeometry.soloFoot(names, strip)
                assertTrue("flute alone, names to $names: the handle's bottom ${solo + PartGeometry.HANDLE}, the strip's top $strip", solo + PartGeometry.HANDLE <= strip)
            }
        }
    }

    @Test
    fun `a handle's touch target is a finger tall under its foot, but ends where the strip or the card begins`() {
        // Under a foot at 264: the drawn handle from 264 to 288, its target from 252 to 300, cut at what stands under the band.
        assertEquals(300f, PartGeometry.touchFoot(foot = 264f, floor = 400f))
        assertEquals(288f, PartGeometry.touchFoot(foot = 264f, floor = 288f))
        // In a duet the floor is the card's outline, a handle and the slack under the foot: the drawn handle stays whole.
        val inner = 500f
        val foot = PartGeometry.duetFoot(inner, padding = 16f, outline = 3f)
        assertEquals(foot + PartGeometry.HANDLE + PartGeometry.SLACK, PartGeometry.touchFoot(foot, floor = PartGeometry.shows(inner, padding = 16f, outline = 3f)))
    }

    @Test
    fun `a handle shows while its end is in the row's view, and not past it`() {
        assertTrue(PartGeometry.tipInView(tip = 50f, viewLeft = 50f, viewRight = 400f))
        assertTrue(PartGeometry.tipInView(tip = 400f, viewLeft = 50f, viewRight = 400f))
        assertFalse(PartGeometry.tipInView(tip = 49.9f, viewLeft = 50f, viewRight = 400f))
        assertFalse(PartGeometry.tipInView(tip = 400.1f, viewLeft = 50f, viewRight = 400f))
    }

    @Test
    fun `a finger near the row's edge scrolls it that way, elsewhere not`() {
        // A row from 50 (its clip) to 400: within the edge zone of either side, or past it, the row scrolls that way.
        assertEquals(-1, PartGeometry.edge(x = 50f + PartGeometry.EDGE_ZONE - 0.1f, left = 50f, right = 400f))
        assertEquals(-1, PartGeometry.edge(x = 10f, left = 50f, right = 400f))
        assertEquals(0, PartGeometry.edge(x = 50f + PartGeometry.EDGE_ZONE, left = 50f, right = 400f))
        assertEquals(0, PartGeometry.edge(x = 225f, left = 50f, right = 400f))
        assertEquals(0, PartGeometry.edge(x = 400f - PartGeometry.EDGE_ZONE, left = 50f, right = 400f))
        assertEquals(1, PartGeometry.edge(x = 400f - PartGeometry.EDGE_ZONE + 0.1f, left = 50f, right = 400f))
        assertEquals(1, PartGeometry.edge(x = 430f, left = 50f, right = 400f))
    }
}
