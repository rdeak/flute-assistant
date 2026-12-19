// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import hr.bertlab.fluteassistant.domain.score.KeySignature
import hr.bertlab.fluteassistant.domain.tuner.Accidental
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KeySignaturePlacesTest {

    @Test
    fun `seven sharps stand on F C G D A E B`() {
        val placed = KeySignaturePlaces.of(KeySignature(7))
        assertEquals(listOf(10, 7, 11, 8, 5, 9, 6), placed.map { it.place })
        assertEquals(listOf(Accidental.SHARP), placed.map { it.sign }.distinct())
    }

    @Test
    fun `seven flats stand on B E A D G C F`() {
        val placed = KeySignaturePlaces.of(KeySignature(-7))
        assertEquals(listOf(6, 9, 5, 8, 4, 7, 3), placed.map { it.place })
        assertEquals(listOf(Accidental.FLAT), placed.map { it.sign }.distinct())
    }

    @Test
    fun `three sharps are the first three`() {
        assertEquals(listOf(10, 7, 11), KeySignaturePlaces.of(KeySignature(3)).map { it.place })
    }

    @Test
    fun `two flats are the first two`() {
        assertEquals(listOf(6, 9), KeySignaturePlaces.of(KeySignature(-2)).map { it.place })
    }

    @Test
    fun `no key signature has no signs`() {
        assertTrue(KeySignaturePlaces.of(KeySignature.NONE).isEmpty())
    }
}
