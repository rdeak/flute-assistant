// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import hr.bertlab.fluteassistant.domain.notes.ScaleChoice
import hr.bertlab.fluteassistant.domain.notes.ScaleKey
import org.junit.Assert.assertEquals
import org.junit.Test

class ScalePickBeadsTest {

    // What a bead says is its key's label (`scaleKeyLabel`), from the note names of the language: `LabelsTest` holds its words
    // in both languages, and that no two keys share one.

    private fun choiceOf(vararg keys: ScaleKey) = ScaleChoice.DEFAULT.copy(keys = keys.toSet())

    @Test
    fun `a fresh install has G major's bead and no plain one`() {
        assertEquals(BeadKeys(listOf(ScaleKey.G_MAJOR), more = false), beadKeys(ScaleChoice.DEFAULT))
    }

    @Test
    fun `five keys are five beads and a sixth key is the plain bead`() {
        val five = listOf(ScaleKey.C_MAJOR, ScaleKey.G_MAJOR, ScaleKey.D_MAJOR, ScaleKey.A_MAJOR, ScaleKey.E_MAJOR)
        assertEquals(BeadKeys(five, more = false), beadKeys(choiceOf(*five.toTypedArray())))
        assertEquals(BeadKeys(five, more = true), beadKeys(choiceOf(*(five + ScaleKey.F_MAJOR).toTypedArray())))
    }

    @Test
    fun `the beads follow the picker's order, majors then minors, whatever order the keys were chosen in`() {
        val chosen = listOf(ScaleKey.F_MINOR, ScaleKey.A_MINOR, ScaleKey.E_FLAT_MAJOR, ScaleKey.C_MAJOR, ScaleKey.F_SHARP_MINOR, ScaleKey.D_MAJOR, ScaleKey.B_MINOR)
        val shown = beadKeys(choiceOf(*chosen.toTypedArray()))
        assertEquals(listOf(ScaleKey.C_MAJOR, ScaleKey.D_MAJOR, ScaleKey.E_FLAT_MAJOR, ScaleKey.A_MINOR, ScaleKey.B_MINOR), shown.keys)
        assertEquals(true, shown.more)
    }

    @Test
    fun `all seventeen keys are the first five and the plain bead`() {
        val all = beadKeys(choiceOf(*ScaleKey.entries.toTypedArray()))
        assertEquals(ScaleKey.entries.take(5), all.keys)
        assertEquals(true, all.more)
    }
}
