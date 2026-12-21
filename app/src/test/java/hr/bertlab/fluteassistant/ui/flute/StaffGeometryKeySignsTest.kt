// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.domain.score.KeySignature
import hr.bertlab.fluteassistant.domain.tuner.Accidental
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Where each key sign stands along the staff, pinned as numbers (since 2026-12-03, when the places moved to
 * `ui/common/KeySignaturePlaces`: `StaffGeometryTest` checks the signs are distinct and clear of the time figures, not
 * where they are). A sign is centered in its own room after the clef: `CLEF_RIGHT + KEY_SIGN_ROOM * (index + 0.5)`,
 * with `CLEF_RIGHT` 38.6496 (the font's clef, 2.684 spaces wide, a space 18 dp, drawn at 0.8) and `KEY_SIGN_ROOM` 10.
 * These are the numbers drawn on the flute tab today: a change to one is a change to the picture.
 */
class StaffGeometryKeySignsTest {

    private val firstThree = listOf(43.6496f, 53.6496f, 63.6496f) // 38.6496 + 10 * 0.5, 1.5, 2.5

    private fun assertXs(expected: List<Float>, signs: List<StaffGeometry.KeySign>) {
        assertEquals("how many signs", expected.size, signs.size)
        expected.forEachIndexed { index, x -> assertEquals("sign $index", x, signs[index].x, 0.001f) }
    }

    @Test
    fun `three sharps are centered in their rooms after the clef`() {
        val signs = StaffGeometry.keySigns(KeySignature(3))
        assertXs(firstThree, signs)
        assertEquals(listOf(10, 7, 11), signs.map { it.place })
        assertEquals(listOf(Accidental.SHARP), signs.map { it.sign }.distinct())
    }

    @Test
    fun `two flats are centered in their rooms after the clef`() {
        val signs = StaffGeometry.keySigns(KeySignature(-2))
        assertXs(firstThree.take(2), signs)
        assertEquals(listOf(6, 9), signs.map { it.place })
        assertEquals(listOf(Accidental.FLAT), signs.map { it.sign }.distinct())
    }
}
