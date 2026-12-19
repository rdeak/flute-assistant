// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import android.graphics.Paint
import android.graphics.Rect
import androidx.core.content.res.ResourcesCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import hr.bertlab.fluteassistant.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The bundled music font (a cut of Bravura, `tools/cut-music-font.py`) against what the staves draw from it (spec
 * `2026-11-24-flute-staff-music-symbols-design.md`, part 1 and 2): a bad cut, or a re-cut from another Bravura, fails here
 * and not on a phone.
 */
@RunWith(AndroidJUnit4::class)
class MusicSymbolsTest {

    private fun paint(): Paint {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val typeface = ResourcesCompat.getFont(context, R.font.flute_music)
        assertNotNull("the font loads", typeface)
        return Paint().apply { this.typeface = typeface }
    }

    @Test
    fun the_font_has_every_symbol_the_staves_draw() {
        assertEquals(18, MusicSymbols.ALL.size)
        val paint = paint()
        MusicSymbols.ALL.forEach { assertTrue("U+%04X is in the font".format(it.first().code), paint.hasGlyph(it)) }
    }

    /**
     * An advance is the font's own number; text bounds are the outline's control box, a little larger than the curves'
     * own extent that fontTools measured (the clef's foot: 2.69 against 2.632), so they get more room.
     */
    @Test
    fun the_symbols_have_the_measured_sizes() {
        val paint = paint().apply { textSize = 4 * GAP } // a SMuFL em is four line gaps
        fun bounds(text: String) = Rect().also { paint.getTextBounds(text, 0, text.length, it) }
        fun width(name: String, expected: Float, symbol: String) = assertEquals(name, expected, paint.measureText(symbol) / GAP, 0.01f)
        fun rise(name: String, expected: Float, symbol: String) = assertEquals(name, expected, -bounds(symbol).top / GAP, 0.1f)
        fun drop(name: String, expected: Float, symbol: String) = assertEquals(name, expected, bounds(symbol).bottom / GAP, 0.1f)
        with(MusicSymbols) {
            width("the clef's width", CLEF_WIDTH, G_CLEF)
            rise("the clef's rise", CLEF_RISE, G_CLEF)
            drop("the clef's drop", CLEF_DROP, G_CLEF)
            width("the bass clef's width", F_CLEF_WIDTH, F_CLEF)
            rise("the bass clef's rise", F_CLEF_RISE, F_CLEF)
            drop("the bass clef's drop", F_CLEF_DROP, F_CLEF)
            width("the down flag's width", FLAG_DOWN_WIDTH, FLAG_EIGHTH_DOWN)
            rise("the down flag's rise", FLAG_DOWN_RISE, FLAG_EIGHTH_DOWN)
            width("a black head's width", NOTE_WIDTH, NOTE_BLACK)
            width("a half head's width", NOTE_WIDTH, NOTE_HALF)
            width("a whole head's width", WHOLE_WIDTH, NOTE_WHOLE)
            drop("a black head's half height", NOTE_HALF_HEIGHT, NOTE_BLACK)
            width("the flag's width", FLAG_WIDTH, FLAG_EIGHTH)
            drop("the flag's drop", FLAG_DROP, FLAG_EIGHTH)
            width("the sixteenth's flags' width", FLAG_SIXTEENTH_WIDTH, FLAG_SIXTEENTH)
            drop("the sixteenth's flags' drop", FLAG_SIXTEENTH_DROP, FLAG_SIXTEENTH)
            width("the sixteenth rest's width", REST_SIXTEENTH_WIDTH, REST_SIXTEENTH)
            rise("the sixteenth rest's rise", REST_SIXTEENTH_RISE, REST_SIXTEENTH)
            drop("the sixteenth rest's drop", REST_SIXTEENTH_DROP, REST_SIXTEENTH)
            width("the quarter rest's width", REST_QUARTER_WIDTH, REST_QUARTER)
            width("the eighth rest's width", REST_EIGHTH_WIDTH, REST_EIGHTH)
            rise("the quarter rest's rise", REST_QUARTER_RISE, REST_QUARTER)
            drop("the quarter rest's drop", REST_QUARTER_DROP, REST_QUARTER)
            width("the half rest's width", REST_BLOCK_WIDTH, REST_HALF)
            width("the whole rest's width", REST_BLOCK_WIDTH, REST_WHOLE)
            rise("the whole rest's rise", REST_WHOLE_RISE, REST_WHOLE)
            drop("the whole rest's drop", REST_WHOLE_DROP, REST_WHOLE)
            rise("the half rest's rise", REST_HALF_RISE, REST_HALF)
            drop("the half rest's drop", REST_HALF_DROP, REST_HALF)
            width("the sharp's width", SHARP_WIDTH, SHARP)
            rise("the sharp's rise", SHARP_RISE, SHARP)
            drop("the sharp's drop", SHARP_DROP, SHARP)
            width("the flat's width", FLAT_WIDTH, FLAT)
            rise("the flat's top", FLAT_TOP, FLAT)
            drop("the flat's drop", FLAT_DROP, FLAT)
            width("the natural's width", NATURAL_WIDTH, NATURAL)
            rise("the natural's rise", NATURAL_RISE, NATURAL)
            drop("the natural's drop", NATURAL_DROP, NATURAL)
            width("the dot's width", DOT_WIDTH, DOT)
            width("the comma's width", BREATH_WIDTH, BREATH)
            rise("the comma's rise", BREATH_RISE, BREATH)
        }
    }

    /** The marks and the loudness marks (since 2026-12-09, spec `2026-12-09-flute-marks-and-dynamics-design.md`, "The staff"). */
    @Test
    fun the_font_has_the_ten_marks() {
        assertEquals(10, MusicSymbols.MARKS.size)
        assertEquals(28, (MusicSymbols.ALL + MusicSymbols.MARKS).toSet().size)
        val paint = paint()
        MusicSymbols.MARKS.forEach { assertTrue("U+%04X is in the font".format(it.first().code), paint.hasGlyph(it)) }
    }

    @Test
    fun the_marks_have_the_measured_sizes() {
        val paint = paint().apply { textSize = 4 * GAP }
        fun bounds(text: String) = Rect().also { paint.getTextBounds(text, 0, text.length, it) }
        fun width(name: String, expected: Float, symbol: String) = assertEquals(name, expected, paint.measureText(symbol) / GAP, 0.01f)
        fun rise(name: String, expected: Float, symbol: String) = assertEquals(name, expected, -bounds(symbol).top / GAP, 0.1f)
        fun drop(name: String, expected: Float, symbol: String) = assertEquals(name, expected, bounds(symbol).bottom / GAP, 0.1f)
        fun ink(name: String, expected: MusicSymbols.LoudInk, symbol: String) {
            assertEquals("$name's left", expected.left, bounds(symbol).left / GAP, 0.1f)
            assertEquals("$name's right", expected.right, bounds(symbol).right / GAP, 0.1f)
        }
        with(MusicSymbols) {
            width("the staccato's width", STACCATO_WIDTH, STACCATO_BELOW)
            drop("the staccato's drop", STACCATO_DROP, STACCATO_BELOW)
            width("the accent's width", ACCENT_WIDTH, ACCENT_BELOW)
            drop("the accent's drop", ACCENT_DROP, ACCENT_BELOW)
            width("the tenuto's width", TENUTO_WIDTH, TENUTO_BELOW)
            drop("the tenuto's drop", TENUTO_DROP, TENUTO_BELOW)
            width("the fermata's width", FERMATA_WIDTH, FERMATA_ABOVE)
            rise("the fermata's rise", FERMATA_RISE, FERMATA_ABOVE)
            drop("the fermata's drop", FERMATA_DROP, FERMATA_ABOVE)
            width("p's width", P_WIDTH, DYNAMIC_P)
            width("f's width", F_WIDTH, DYNAMIC_F)
            width("pp's width", PP_WIDTH, DYNAMIC_PP)
            width("mp's width", MP_WIDTH, DYNAMIC_MP)
            width("mf's width", MF_WIDTH, DYNAMIC_MF)
            width("ff's width", FF_WIDTH, DYNAMIC_FF)
            for (symbol in listOf(DYNAMIC_P, DYNAMIC_PP, DYNAMIC_MP)) {
                rise("a p's rise", P_RISE, symbol)
                drop("a p's drop", P_DROP, symbol)
            }
            for (symbol in listOf(DYNAMIC_F, DYNAMIC_FF)) {
                rise("an f's rise", F_RISE, symbol)
                drop("an f's drop", F_DROP, symbol)
            }
            rise("mf's rise", MF_RISE, DYNAMIC_MF)
            drop("mf's drop", MF_DROP, DYNAMIC_MF)
            ink("p", P_INK, DYNAMIC_P)
            ink("f", F_INK, DYNAMIC_F)
            ink("pp", PP_INK, DYNAMIC_PP)
            ink("mp", MP_INK, DYNAMIC_MP)
            ink("mf", MF_INK, DYNAMIC_MF)
            ink("ff", FF_INK, DYNAMIC_FF)
        }
    }

    private companion object {
        /** One line gap at the size the metrics are read at, in px. */
        const val GAP = 100f
    }
}
