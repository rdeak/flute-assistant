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
import kotlin.math.abs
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

    /** Each channel within one step of 255 of [other]'s. */
    private fun Color.isNearly(other: Color) =
        abs(red - other.red) <= 1f / 255 && abs(green - other.green) <= 1f / 255 && abs(blue - other.blue) <= 1f / 255

    @Test
    fun `the note colours are the user's pick, Rainbow`() {
        // The user, 2026-12-01: "go with a" (spec 2026-12-01-note-colours-rainbow-design.md). The pastels before: git 72de4ef5.
        assertEquals(
            listOf(0xFFFF4C4C, 0xFFE06E00, 0xFFB08800, 0xFF00A52C, 0xFF009E9B, 0xFFAB6EFF, 0xFFFF39A8).map { Color(it) },
            NoteLetterColors,
        )
        assertEquals("one colour a letter", 7, NoteLetterColors.toSet().size)
        assertEquals(NoteLetterColors, LightFluteColors.litNote)
        assertEquals(NoteLetterColors, DarkFluteColors.litNote)
    }

    @Test
    fun `every note colour reads on both cards, beside the night's lines and under its name`() {
        // A hundredth of slack under the weakest: 3.27 on the white card, 4.32 at night, 3.03 beside the lines, 4.60 ink.
        NoteLetterColors.forEachIndexed { letter, colour ->
            assertContrast("letter $letter on the day's card", contrast(colour, LightFluteColors.card), 3.25f)
            assertContrast("letter $letter on the night's card", contrast(colour, DarkFluteColors.card), 4.3f)
            assertContrast("letter $letter beside the night's lines", contrast(colour, DarkFluteColors.text), 3f)
            assertContrast("the name on letter $letter", contrast(InkOnFill, colour), 4.5f)
        }
    }

    @Test
    fun `the current note reads on the lit rectangle and the staff's lines stand out on it in both themes`() {
        // Rainbow (2026-12-01) on the lit rectangle (2026-12-12): 2.90 to 1 at worst by day, 3.00 at night on the dark gold
        // (2.99 on the grey the night's translucent band made). The pastels read 1.22 by day (E, the band's own Sun). A
        // hundredth of slack under 2.5, the floor of the emulator's lit-E test. The lines, drawn again over it: 9 to 1 at night.
        for (theme in themes) {
            val band = theme.colors.litBand
            assertEquals("${theme.name}: the rectangle is solid", 1f, band.alpha)
            NoteLetterColors.forEachIndexed { letter, colour ->
                assertContrast("${theme.name} letter $letter on the lit rectangle", contrast(colour, band), 2.49f)
            }
            assertContrast("${theme.name}: the lines on the rectangle", contrast(theme.colors.text, band), 9f)
            assertContrast("${theme.name}: the rectangle shows on the card", contrast(band, theme.colors.card), 1.1f)
        }
    }

    @Test
    fun `the speed ring is one sky blue that grows with the speed`() {
        // The user, 2026-12-01: "ring A" (spec 2026-12-01-speed-ring-and-off-keys-design.md); a pastel rainbow before.
        assertEquals(listOf(0xFFD9E8FF, 0xFFC1D8FF, 0xFFA6C6FF, 0xFF88B1F7, 0xFF6A9AEC).map { Color(it) }, LightFluteColors.tempoBands)
        assertEquals(listOf(0xFF34406E, 0xFF3B4B82, 0xFF435796, 0xFF4B63AA, 0xFF5470BE).map { Color(it) }, DarkFluteColors.tempoBands)
        LightFluteColors.tempoBands.zipWithNext { slow, fast -> assertTrue("by day deeper as it gets faster", fast.luminance() < slow.luminance()) }
        DarkFluteColors.tempoBands.zipWithNext { slow, fast -> assertTrue("at night brighter as it gets faster", fast.luminance() > slow.luminance()) }
    }

    @Test
    fun `an off key's name reads on its grey key in both themes`() {
        // Since 2026-12-01 ("keys B"): the muted text, whole, on the track's grey; 5.87 to 1 by day and 6.59 at night.
        for (theme in themes) {
            assertContrast("${theme.name}: an off key's name", contrast(theme.colors.mutedText, theme.colors.track), 4.5f)
        }
    }

    @Test
    fun `the tuner's tick is Play's deep green`() {
        // The user, 2026-12-01: "tick B" (spec 2026-12-01-tick-tints-chosen-design.md): 1.66 to 1 from F, where #22A35A was 1.01.
        assertEquals(ActionGo, InTuneGreen)
        assertContrast("the white tick on it", contrast(Color.White, InTuneGreen), 4.5f)
        assertContrast("the tick's disc beside F's bubble", contrast(InTuneGreen, NoteLetterColors[3]), 1.6f)
    }

    @Test
    fun `the tints of notes not yet learned are candy in both themes`() {
        // The user, 2026-12-01: "tints B" (spec 2026-12-01-tick-tints-chosen-design.md): each letter's own hue, by day and
        // at night, where the 0.3 mix of the Rainbow colours went dusty by day (E beige) and purple-grey at night.
        assertEquals(listOf(0xFFFFE0DC, 0xFFFEE1D1, 0xFFFDE6AF, 0xFFC9F6CA, 0xFFACF8F5, 0xFFECE3FF, 0xFFFFDDEB).map { Color(it) }, LightFluteColors.noteTints)
        assertEquals(listOf(0xFF733A36, 0xFF6F3F20, 0xFF5F4A0C, 0xFF2F5831, 0xFF005957, 0xFF544272, 0xFF6E3952).map { Color(it) }, DarkFluteColors.noteTints)
        // The name on a tint (`labelOn`: ink on a ground over 0.2, the theme's text otherwise): 12.1 and 7.6 to 1 at worst.
        LightFluteColors.noteTints.forEachIndexed { letter, tint ->
            assertTrue("day tint $letter is a light ground", tint.luminance() > 0.2f)
            assertContrast("the name on day tint $letter", contrast(InkOnFill, tint), 4.5f)
        }
        DarkFluteColors.noteTints.forEachIndexed { letter, tint ->
            assertTrue("night tint $letter is a dark ground", tint.luminance() < 0.2f)
            assertContrast("the name on night tint $letter", contrast(DarkFluteColors.text, tint), 4.5f)
        }
    }

    @Test
    fun `what is chosen has its own colour with ink on it`() {
        // The user, 2026-12-01: "b light, a dark" (spec 2026-12-01-tick-tints-chosen-design.md): sky by day, a light pill
        // at night, so yellow (Sun) means what is happening now. Ink on it 10.5 and 14.1 to 1; by day 1.44 from a plain
        // white pill, as Sun was 1.38.
        assertEquals(Color(0xFFC1D8FF), LightFluteColors.chosen)
        assertEquals(Color(0xFFF4F6FF), DarkFluteColors.chosen)
        for (theme in themes) {
            assertContrast("${theme.name}: ink on the chosen colour", contrast(InkOnFill, theme.colors.chosen), 4.5f)
            assertContrast("${theme.name}: the chosen colour beside a plain pill", contrast(theme.colors.chosen, theme.colors.raised), 1.4f)
        }
    }

    @Test
    fun `the tuning guide's push-in arrow reads on its card in both themes`() {
        // The final review of 2026-12-01: in the tick's deep green it read 2.63 to 1 on the night card. By day it keeps
        // that green (5.42), at night the Sound switch's light green, `Go` (8.6), as `PullOrange` beside it reads 3.98.
        assertEquals(InTuneGreen, LightFluteColors.goArrow)
        assertEquals(Go, DarkFluteColors.goArrow)
        for (theme in themes) {
            assertContrast("${theme.name}: the push-in arrow on the card", contrast(theme.colors.goArrow, theme.colors.card), 3f)
        }
    }

    @Test
    fun `the lit rectangle is the colours the user picked`() {
        // By day the held band's soft yellow, Sun at 0.35 on the white card, made solid (the user's pick A, 2026-12-12).
        assertEquals(Color(0xFFFFF2BB), LightFluteColors.litBand)
        assertTrue(Sun.copy(alpha = 0.35f).compositeOver(LightFluteColors.card).isNearly(LightFluteColors.litBand))
        // At night a dark gold, Sun's hue (the user's "looks good, go", 2026-12-12), where Sun at 0.15 on the navy was grey.
        assertEquals(Color(0xFF504200), DarkFluteColors.litBand)
    }

    /**
     * The writing staff's caret (since 2026-12-12, spec `2026-12-12-flute-writing-caret-and-length-round-design.md`): Listen
     * to me's blue by day and a light blue at night, at least 3 to 1 on the card as a thin line must be, and never the
     * staff's ink, so it is not read as a bar line.
     */
    @Test
    fun `the caret reads on the card and is not the staff's ink in both themes`() {
        assertEquals(ActionListen, LightFluteColors.caret)
        assertEquals(Color(0xFF8DB6FF), DarkFluteColors.caret)
        for (theme in themes) {
            assertContrast("${theme.name}: the caret on the card", contrast(theme.colors.caret, theme.colors.card), 3f)
            assertTrue("${theme.name}: the caret is not the ink", !theme.colors.caret.isNearly(theme.colors.text))
        }
    }

    /**
     * The chosen part's band (since 2026-12-15, spec `2026-12-15-flute-play-a-part-design.md`, "The part and its band"): the
     * chosen sky by day and a deep blue at night (the page's #3A5A9A at 0.75 over the card), under the staff's ink, which
     * must read on it as text does; its ✕ is the caret on the card's colour, white by day.
     */
    @Test
    fun `the band's night fill keeps the ink readable`() {
        assertEquals(Color(0xFFC1D8FF), LightFluteColors.partBand)
        assertEquals(Color(0xFF344E86), DarkFluteColors.partBand)
        assertTrue(Color(0xFF3A5A9A).copy(alpha = 0.75f).compositeOver(DarkFluteColors.card).isNearly(DarkFluteColors.partBand))
        assertEquals(Color.White, LightFluteColors.card)
        for (theme in themes) {
            assertContrast("${theme.name}: the ink on the band", contrast(theme.colors.text, theme.colors.partBand), 4.5f)
            assertContrast("${theme.name}: the band's edge on the band", contrast(theme.colors.caret, theme.colors.partBand), 3f)
            assertContrast("${theme.name}: the ✕ on its fill", contrast(theme.colors.caret, theme.colors.card), 3f)
        }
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
