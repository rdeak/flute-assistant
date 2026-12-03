// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import hr.bertlab.fluteassistant.domain.notes.ScaleChoice
import hr.bertlab.fluteassistant.domain.notes.ScaleKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class ScalePickBeadsTest {

    /** The `scale_keys` labels of the language in res/[values] (`values`, `values-hr`), read from the app's own strings file. */
    private fun keyLabels(values: String): List<String> {
        val file = listOf("src/main/res/$values/strings.xml", "app/src/main/res/$values/strings.xml").map(::File).first { it.isFile }
        val arrays = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).getElementsByTagName("string-array")
        val array = (0 until arrays.length).map { arrays.item(it) as Element }.single { it.getAttribute("name") == "scale_keys" }
        val items = array.getElementsByTagName("item")
        return (0 until items.length).map { items.item(it).textContent.trim() }
    }

    /**
     * A bead says its key's whole label (the final review of 2026-12-03): with its first letter alone E and E♭, A and A♭ majors and
     * f and f♯ minors were one bead, one colour and one letter, which a colour-blind child could not tell apart, and B♭ read "B".
     */
    @Test
    fun `each bead says its key's whole label, so no two keys share a bead, in both languages`() {
        val expected = mapOf(
            "values" to listOf("C", "G", "D", "A", "E", "F", "B♭", "E♭", "A♭", "a", "e", "b", "f♯", "d", "g", "c", "f"),
            "values-hr" to listOf("C", "G", "D", "A", "E", "F", "B", "Es", "As", "a", "e", "h", "fis", "d", "g", "c", "f"),
        )
        for ((values, labels) in expected) {
            val beads = beadLabels(ScaleKey.entries, keyLabels(values))
            assertEquals(values, labels, beads)
            assertEquals("$values: every key its own bead", ScaleKey.entries.size, beads.toSet().size)
            for ((one, other) in listOf(
                ScaleKey.E_MAJOR to ScaleKey.E_FLAT_MAJOR, ScaleKey.A_MAJOR to ScaleKey.A_FLAT_MAJOR, ScaleKey.F_MINOR to ScaleKey.F_SHARP_MINOR,
            )) {
                assertNotEquals("$values: $one and $other", beadLabels(listOf(one), keyLabels(values)), beadLabels(listOf(other), keyLabels(values)))
            }
        }
    }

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
