// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import hr.bertlab.fluteassistant.domain.notes.ChromaticScale
import hr.bertlab.fluteassistant.domain.notes.KeyArpeggio
import hr.bertlab.fluteassistant.domain.notes.KeyScale
import hr.bertlab.fluteassistant.domain.notes.ScaleChoice
import hr.bertlab.fluteassistant.domain.notes.ScaleItem
import hr.bertlab.fluteassistant.domain.notes.ScaleItems
import hr.bertlab.fluteassistant.domain.notes.ScaleKey
import hr.bertlab.fluteassistant.domain.notes.SeventhChord
import org.junit.Assert.assertEquals
import org.junit.Test

class ScalePickBeadsTest {

    // What a bead says is its thing's label (`scaleItemLabel`), from the note names of the language: `LabelsTest` holds its words
    // in both languages, and that no two keys share one.

    private fun choiceOf(vararg items: ScaleItem) = ScaleChoice.DEFAULT.copy(items = items.toSet())

    private fun scales(vararg keys: ScaleKey): List<ScaleItem> = keys.map(::KeyScale)

    @Test
    fun `a fresh install has G major's bead and no plain one`() {
        assertEquals(BeadItems(scales(ScaleKey.G_MAJOR), more = false), beadItems(ScaleChoice.DEFAULT))
    }

    @Test
    fun `five things are five beads and a sixth is the plain bead`() {
        val five = scales(ScaleKey.C_MAJOR, ScaleKey.G_MAJOR, ScaleKey.D_MAJOR, ScaleKey.A_MAJOR, ScaleKey.E_MAJOR)
        assertEquals(BeadItems(five, more = false), beadItems(choiceOf(*five.toTypedArray())))
        assertEquals(BeadItems(five, more = true), beadItems(choiceOf(*(five + KeyScale(ScaleKey.F_MAJOR)).toTypedArray())))
    }

    @Test
    fun `the beads follow the picker's order, majors then minors, whatever order the keys were chosen in`() {
        val chosen = scales(ScaleKey.F_MINOR, ScaleKey.A_MINOR, ScaleKey.E_FLAT_MAJOR, ScaleKey.C_MAJOR, ScaleKey.F_SHARP_MINOR, ScaleKey.D_MAJOR, ScaleKey.B_MINOR)
        val shown = beadItems(choiceOf(*chosen.toTypedArray()))
        assertEquals(scales(ScaleKey.C_MAJOR, ScaleKey.D_MAJOR, ScaleKey.E_FLAT_MAJOR, ScaleKey.A_MINOR, ScaleKey.B_MINOR), shown.items)
        assertEquals(true, shown.more)
    }

    @Test
    fun `the beads go scales, arpeggios, chromatic scales, sevenths, whatever order they were chosen in`() {
        val shown = beadItems(
            choiceOf(SeventhChord.DIMINISHED_FROM_E_FLAT, ChromaticScale.FROM_C_SHARP, KeyArpeggio(ScaleKey.D_MAJOR), KeyScale(ScaleKey.E_MINOR), SeventhChord.DOMINANT_IN_A),
        )
        assertEquals(
            listOf(KeyScale(ScaleKey.E_MINOR), KeyArpeggio(ScaleKey.D_MAJOR), ChromaticScale.FROM_C_SHARP, SeventhChord.DOMINANT_IN_A, SeventhChord.DIMINISHED_FROM_E_FLAT),
            shown.items,
        )
        assertEquals(false, shown.more)
    }

    @Test
    fun `all forty-two things are the first five scales and the plain bead`() {
        val all = beadItems(choiceOf(*ScaleItems.ALL.toTypedArray()))
        assertEquals(scales(*ScaleKey.entries.take(5).toTypedArray()), all.items)
        assertEquals(true, all.more)
    }
}
