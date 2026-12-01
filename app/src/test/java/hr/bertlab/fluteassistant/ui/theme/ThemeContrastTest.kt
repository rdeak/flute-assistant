// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import hr.bertlab.fluteassistant.ui.common.NEIGHBOUR_ALPHA
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min

/**
 * The palette's text pairings that are not "ink on a bright fill", WCAG 2.x: 4.5:1 for small text,
 * 3:1 for large (24 sp bold and up). Found by the light theme's audit of 2026-11-11.
 */
class ThemeContrastTest {

    private val themes = listOf(
        Theme("light", LightFluteColors, dark = false),
        Theme("dark", DarkFluteColors, dark = true),
    )

    private class Theme(val name: String, val colors: FluteColors, val dark: Boolean)

    private fun contrast(a: Color, b: Color): Float {
        val la = a.luminance()
        val lb = b.luminance()
        return (max(la, lb) + 0.05f) / (min(la, lb) + 0.05f)
    }

    private fun assertContrast(what: String, ratio: Float, least: Float) {
        assertTrue("$what is $ratio:1, needs $least:1", ratio >= least)
    }

    @Test
    fun `the current note's colours read on their card and beside the staff's lines in both themes`() {
        // A hundredth of slack: the weakest are 3.501 by day and 5.002 at night.
        val least = mapOf("light" to 3.49f, "dark" to 4.99f)
        for (theme in themes) {
            val notes = theme.colors.litNote
            assertEquals("${theme.name}: one colour a letter", 7, notes.toSet().size)
            notes.forEachIndexed { letter, colour ->
                assertContrast("${theme.name} letter $letter on the card", contrast(colour, theme.colors.card), least.getValue(theme.name))
                assertContrast("${theme.name} letter $letter beside the lines", contrast(colour, theme.colors.text), 2.5f)
            }
        }
    }

    @Test
    fun `the current note's colours are the ones the user picked`() {
        assertEquals(
            listOf(0xFFED5356, 0xFFDC6702, 0xFFAE8106, 0xFF169E27, 0xFF00998F, 0xFF9A77D2, 0xFFD95E97).map { Color(it) },
            LightFluteColors.litNote,
        )
        assertEquals(
            listOf(0xFFFF6768, 0xFFF57404, 0xFFC39104, 0xFF33B03C, 0xFF0DACA1, 0xFFAB88E4, 0xFFEC6FA8).map { Color(it) },
            DarkFluteColors.litNote,
        )
    }

    @Test
    fun `a note held under its key reads on the held step's band in both themes`() {
        // The band is weaker at night (the user's "ok", the evening of 2026-11-30): every letter about 3 to 1 on it
        // (3.03 at worst; 2.0 at the day's strength). A hundredth of slack, as above.
        for (theme in themes) {
            val band = theme.colors.heldBand.compositeOver(theme.colors.card)
            theme.colors.litNote.forEachIndexed { letter, colour ->
                assertContrast("${theme.name} letter $letter on the held band", contrast(colour, band), 2.99f)
            }
        }
    }

    @Test
    fun `the held band is the sun at the strengths the user picked`() {
        assertEquals(Sun.copy(alpha = 0.35f), LightFluteColors.heldBand)
        assertEquals(Sun.copy(alpha = 0.2f), DarkFluteColors.heldBand)
    }

    @Test
    fun `the error line can be read on the card and on the page in both themes`() {
        for (theme in themes) {
            val error = theme.colors.toColorScheme(theme.dark).error
            assertContrast("${theme.name} error on the card", contrast(error, theme.colors.card), 4.5f)
            assertContrast("${theme.name} error on the page", contrast(error, theme.colors.page), 4.5f)
        }
    }

    @Test
    fun `text on the error colour can be read in both themes`() {
        for (theme in themes) {
            val scheme = theme.colors.toColorScheme(theme.dark)
            assertContrast("${theme.name} onError on error", contrast(scheme.onError, scheme.error), 4.5f)
        }
    }

    @Test
    fun `the tempo wheel's neighbours reach large text contrast on every ground`() {
        for (theme in themes) {
            val faded = theme.colors.mutedText.copy(alpha = NEIGHBOUR_ALPHA)
            for ((ground, colour) in listOf(
                "the dial's centre" to theme.colors.track,
                "the card" to theme.colors.card,
                "the page" to theme.colors.page,
            )) {
                assertContrast("${theme.name} neighbour on $ground", contrast(faded.compositeOver(colour), colour), 3f)
            }
        }
    }
}
