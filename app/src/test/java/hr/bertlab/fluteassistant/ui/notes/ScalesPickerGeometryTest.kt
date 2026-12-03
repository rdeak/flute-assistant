// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScalesPickerGeometryTest {

    /** The picker's room: the card's width, 20 a side of the phone, and its height with the dots gone. */
    private fun room(phone: Int, card: Int) = DpSize((phone - 40).dp, card.dp)

    @Test
    fun `a 411 dp phone stands six stickers to a line as the drawing has them`() {
        val keys = ScalesPickerGeometry.keys(room(411, 430))
        assertEquals(6, keys.columns)
        assertTrue("a sticker is ${keys.width} wide, about the drawing's 42", keys.width.value in 42f..46f)
    }

    @Test
    fun `a 360 dp phone stands five to a line, each still a key to press`() {
        val keys = ScalesPickerGeometry.keys(room(360, 430))
        assertEquals(5, keys.columns)
        assertTrue("a sticker is ${keys.width} wide", keys.width >= ScalesPickerGeometry.MIN_KEY_WIDTH)
    }

    @Test
    fun `the stickers are as tall as the card allows in whole dp, between the least and the most`() {
        assertEquals(36.dp, ScalesPickerGeometry.keys(room(411, 430)).height)
        assertEquals(ScalesPickerGeometry.MAX_KEY_HEIGHT, ScalesPickerGeometry.keys(room(411, 481)).height) // a tab of 653 dp: the Galaxy A55's
        assertEquals(ScalesPickerGeometry.MIN_KEY_HEIGHT, ScalesPickerGeometry.keys(room(411, 300)).height)
        val grown = listOf(430, 460, 500, 560).map { ScalesPickerGeometry.keys(room(411, it)).height }
        assertEquals("a taller card never shrinks a sticker", grown.sorted(), grown)
    }

    @Test
    fun `the picker fits the tab at its minimum on both phones with its stickers at least the least`() {
        // 602 dp of tab less 20 of padding, the back row 48, the hero row 76 and two gaps of 14: 430 dp of card.
        listOf(360, 411, 412).forEach { phone ->
            val card = room(phone, 430)
            assertTrue("at $phone dp the picker needs ${ScalesPickerGeometry.minHeight(card)}", ScalesPickerGeometry.minHeight(card) <= 430.dp)
        }
    }

    @Test
    fun `a sticker is never wider than the most, however wide the card`() {
        assertEquals(ScalesPickerGeometry.MAX_KEY_WIDTH, ScalesPickerGeometry.keys(room(800, 430)).width)
    }
}
