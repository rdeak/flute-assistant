// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import android.graphics.Paint
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.res.ResourcesCompat
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.score.NoteValue
import hr.bertlab.fluteassistant.domain.tuner.Accidental

/**
 * The music symbols the staves draw from the bundled font (the piano's bass clef and down flag since 2026-12-09, and the
 * same day the marks under and over a head and the loudness marks, [MARKS]), `res/font/flute_music.otf`: a cut of Steinberg's Bravura
 * (SIL OFL 1.1, renamed "Flute Assistant Music"; `tools/cut-music-font.py`, `NOTICE`), since 2026-11-24 (specs
 * `2026-11-24-fingers-music-symbols-and-book-chart-design.md`, `2026-11-24-flute-staff-music-symbols-design.md`,
 * `2026-11-24-notes-staff-music-symbols-design.md`). The Fingers tab's staff (`ui/fingers/SymbolStaff`), the flute
 * tab's (`ui/flute/StaffGeometry`) and the notes game's (`ui/notes/NoteStaffSymbols`) all read them here.
 *
 * Sizes are in staff spaces (line gaps), measured with fontTools on Bravura 1.482; a SMuFL em is four of them, and each
 * symbol's baseline is its line (the clef's G line, a note's or a sign's own line, a rest's middle line). `MusicSymbolsTest`
 * checks them against the bundled font.
 */
object MusicSymbols {
    /** The symbols, by their SMuFL names. */
    const val G_CLEF = "\uE050"
    const val F_CLEF = "\uE062"
    const val NOTE_BLACK = "\uE0A4"
    const val NOTE_HALF = "\uE0A3"
    const val NOTE_WHOLE = "\uE0A2"
    const val FLAG_EIGHTH = "\uE240"
    const val FLAG_EIGHTH_DOWN = "\uE241"
    const val FLAG_SIXTEENTH = "\uE242"
    const val REST_WHOLE = "\uE4E3"
    const val REST_HALF = "\uE4E4"
    const val REST_QUARTER = "\uE4E5"
    const val REST_EIGHTH = "\uE4E6"
    const val REST_SIXTEENTH = "\uE4E7"
    const val SHARP = "\uE262"
    const val FLAT = "\uE260"
    const val NATURAL = "\uE261"
    const val DOT = "\uE1E7"
    const val BREATH = "\uE4CE"

    /** The marks under a head (stems are up), the fermata over it, and the loudness marks (since 2026-12-09). */
    const val STACCATO_BELOW = "\uE4A3"
    const val ACCENT_BELOW = "\uE4A1"
    const val TENUTO_BELOW = "\uE4A5"
    const val FERMATA_ABOVE = "\uE4C0"
    const val DYNAMIC_P = "\uE520"
    const val DYNAMIC_F = "\uE522"
    const val DYNAMIC_PP = "\uE52B"
    const val DYNAMIC_MP = "\uE52C"
    const val DYNAMIC_MF = "\uE52D"
    const val DYNAMIC_FF = "\uE52F"

    /** The notes' symbols the font must hold: what `tools/cut-music-font.py` keeps, with [MARKS]. */
    val ALL: List<String> = listOf(
        G_CLEF, NOTE_BLACK, NOTE_HALF, NOTE_WHOLE, FLAG_EIGHTH, FLAG_SIXTEENTH, REST_WHOLE, REST_HALF, REST_QUARTER,
        REST_EIGHTH, REST_SIXTEENTH, SHARP, FLAT, NATURAL, DOT, BREATH, F_CLEF, FLAG_EIGHTH_DOWN,
    )

    /** The marks' symbols the font must hold (since 2026-12-09): twenty-eight with [ALL]. */
    val MARKS: List<String> = listOf(
        STACCATO_BELOW, ACCENT_BELOW, TENUTO_BELOW, FERMATA_ABOVE, DYNAMIC_PP, DYNAMIC_P, DYNAMIC_MP, DYNAMIC_MF, DYNAMIC_F, DYNAMIC_FF,
    )

    /** The treble clef: its width, its reach over and under its G line, and where along it its highest point stands. */
    const val CLEF_WIDTH = 2.684f
    const val CLEF_RISE = 4.392f
    const val CLEF_DROP = 2.632f
    const val CLEF_TOP_X = 1.82f

    /**
     * The bass clef (since 2026-12-09, the piano's lower staff): its width and its reach over and under its F line, the
     * staff's second from the top.
     */
    const val F_CLEF_WIDTH = 2.736f
    const val F_CLEF_RISE = 1.048f
    const val F_CLEF_DROP = 2.54f

    /** The heads: a black or half head's width, a whole head's, and half a head's height. */
    const val NOTE_WIDTH = 1.18f
    const val WHOLE_WIDTH = 1.688f
    const val NOTE_HALF_HEIGHT = 0.5f

    /** An eighth's flag, hanging from its stem's top: its width and how far it hangs. */
    const val FLAG_WIDTH = 1.056f
    const val FLAG_DROP = 3.24f

    /** An eighth's flag on a stem down (since 2026-12-09, the piano's), rising from its stem's foot: its width and how far it rises. */
    const val FLAG_DOWN_WIDTH = 1.224f
    const val FLAG_DOWN_RISE = 3.232f

    /** A sixteenth's two flags (since 2026-11-25), hanging from its stem's top: their width, their reach over it and how far they hang. */
    const val FLAG_SIXTEENTH_WIDTH = 1.116f
    const val FLAG_SIXTEENTH_RISE = 0.008f
    const val FLAG_SIXTEENTH_DROP = 3.252f

    /** The half and the whole rest's block: its width, and its reach over and under its line (Bravura's boxes). */
    const val REST_BLOCK_WIDTH = 1.132f
    const val REST_WHOLE_RISE = 0.036f
    const val REST_WHOLE_DROP = 0.54f
    const val REST_HALF_RISE = 0.568f
    const val REST_HALF_DROP = 0.008f

    /** The quarter rest's width, and its reach over and under the middle line. */
    const val REST_QUARTER_WIDTH = 1.08f
    const val REST_QUARTER_RISE = 1.492f
    const val REST_QUARTER_DROP = 1.5f

    /** The eighth rest's width (since 2026-12-15: the piano's lit rectangle holds the rests it covers). */
    const val REST_EIGHTH_WIDTH = 1.0f

    /** The sixteenth rest (since 2026-11-25): its width and its reach over and under the middle line. */
    const val REST_SIXTEENTH_WIDTH = 1.28f
    const val REST_SIXTEENTH_RISE = 0.716f
    const val REST_SIXTEENTH_DROP = 2.0f

    /** The signs: each one's width and its reach over and under its note's line. */
    const val SHARP_WIDTH = 0.996f
    const val SHARP_RISE = 1.4f
    const val SHARP_DROP = 1.392f
    const val FLAT_WIDTH = 0.904f
    const val FLAT_TOP = 1.756f
    const val FLAT_DROP = 0.7f
    const val NATURAL_WIDTH = 0.672f
    const val NATURAL_RISE = 1.364f
    const val NATURAL_DROP = 1.34f

    /** The dot after a dotted note, and the breath's comma (its reach over its baseline). */
    const val DOT_WIDTH = 0.4f
    const val BREATH_WIDTH = 0.61f
    const val BREATH_RISE = 1.004f

    /**
     * The marks under a head (since 2026-12-09): each one's width and how far it hangs under its baseline, its top (none
     * reaches over it).
     */
    const val STACCATO_WIDTH = 0.336f
    const val STACCATO_DROP = 0.336f
    const val ACCENT_WIDTH = 1.356f
    const val ACCENT_DROP = 0.976f
    const val TENUTO_WIDTH = 1.352f
    const val TENUTO_DROP = 0.192f

    /** The fermata over a head: its width and its reach over its baseline, its foot (it hangs 0.012 under it). */
    const val FERMATA_WIDTH = 2.42f
    const val FERMATA_RISE = 1.316f
    const val FERMATA_DROP = 0.012f

    /**
     * The loudness marks: each one's width (its advance), its reach over and under its baseline, and where its ink starts
     * and ends from its origin ([LoudInk]): the italic letters lean past their advance on the left.
     */
    const val P_WIDTH = 1.46f
    const val F_WIDTH = 1.456f
    const val PP_WIDTH = 2.908f
    const val MP_WIDTH = 3.304f
    const val MF_WIDTH = 3.188f
    const val FF_WIDTH = 2.436f
    const val P_RISE = 1.096f
    const val P_DROP = 0.568f
    const val F_RISE = 1.776f
    const val F_DROP = 0.608f
    const val MF_RISE = 1.724f
    const val MF_DROP = 0.66f

    /** Where a loudness mark's ink starts ([left]) and ends ([right]) from its origin, in staff spaces. */
    data class LoudInk(val left: Float, val right: Float) {
        val middle: Float get() = (left + right) / 2
    }

    val P_INK = LoudInk(-0.356f, 1.464f)
    val F_INK = LoudInk(-0.564f, 1.456f)
    val PP_INK = LoudInk(-0.328f, 2.912f)
    val MP_INK = LoudInk(-0.08f, 3.3f)
    val MF_INK = LoudInk(-0.08f, 3.272f)
    val FF_INK = LoudInk(-0.54f, 2.44f)

    /**
     * What fills the whole note's hollow with the letter's colour on the Fingers tab's staff, its radii in staff spaces: a
     * round oval midway in the ring where the ring is thinnest, measured on the font's outline.
     */
    const val WHOLE_HOLLOW_RX = 0.70f
    const val WHOLE_HOLLOW_RY = 0.46f

    /** A SMuFL em: four line gaps of [gap]. */
    fun em(gap: Float): Float = 4 * gap

    /** The font's symbol for a rest [value] long: a dotted one's is its plain one's, the dot drawn beside it. */
    fun restOf(value: NoteValue): String = when (value) {
        NoteValue.WHOLE -> REST_WHOLE
        NoteValue.HALF, NoteValue.DOTTED_HALF -> REST_HALF
        NoteValue.QUARTER, NoteValue.DOTTED_QUARTER -> REST_QUARTER
        NoteValue.EIGHTH, NoteValue.DOTTED_EIGHTH -> REST_EIGHTH
        NoteValue.SIXTEENTH -> REST_SIXTEENTH
    }

    /** [restOf]'s width in staff spaces: a whole and a half rest are the block's, the others each their own. */
    fun restWidthOf(value: NoteValue): Float = when (value) {
        NoteValue.WHOLE, NoteValue.HALF, NoteValue.DOTTED_HALF -> REST_BLOCK_WIDTH
        NoteValue.QUARTER, NoteValue.DOTTED_QUARTER -> REST_QUARTER_WIDTH
        NoteValue.EIGHTH, NoteValue.DOTTED_EIGHTH -> REST_EIGHTH_WIDTH
        NoteValue.SIXTEENTH -> REST_SIXTEENTH_WIDTH
    }

    /** The font's symbol for [sign]. */
    fun of(sign: Accidental): String = when (sign) {
        Accidental.SHARP -> SHARP
        Accidental.FLAT -> FLAT
        Accidental.NATURAL -> NATURAL
    }

    /** [sign]'s width in staff spaces: the sharp is the widest, the natural the narrowest. */
    fun widthOf(sign: Accidental): Float = when (sign) {
        Accidental.SHARP -> SHARP_WIDTH
        Accidental.FLAT -> FLAT_WIDTH
        Accidental.NATURAL -> NATURAL_WIDTH
    }
}

/** A paint that draws the music font, anti-aliased: one per context, handed to [drawMusicSymbol]. */
@Composable
fun rememberMusicPaint(): Paint {
    val context = LocalContext.current
    return remember(context) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = ResourcesCompat.getFont(context, R.font.flute_music)
            isSubpixelText = true // a symbol stands exactly where its hollow's oval does
        }
    }
}

/**
 * Draws [symbol] (one of [MusicSymbols]) in [color] at text size [em], its baseline on [baseline] and [x] where [align]
 * says, on the native canvas, so the draw scope's own scale applies (a staff drawn in dp draws its symbols in dp). With
 * [edge], the symbol's outline is stroked [edgeWidth] wide in that colour after the fill: the notes game's heads, whose
 * edge keeps a yellow head in sight. Leaves [paint] filling.
 */
fun DrawScope.drawMusicSymbol(
    paint: Paint,
    symbol: String,
    x: Float,
    baseline: Float,
    em: Float,
    color: Color,
    align: Paint.Align = Paint.Align.LEFT,
    edge: Color? = null,
    edgeWidth: Float = 0f,
) {
    val canvas = drawContext.canvas.nativeCanvas
    paint.textSize = em
    paint.textAlign = align
    paint.style = Paint.Style.FILL
    paint.color = color.toArgb()
    canvas.drawText(symbol, x, baseline, paint)
    if (edge != null) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = edgeWidth
        paint.color = edge.toArgb()
        canvas.drawText(symbol, x, baseline, paint)
        paint.style = Paint.Style.FILL
    }
}

/**
 * [symbol] drawn as its outline path, for a symbol too tall for the text renderer's glyph cache: Android 7 to 8.1's
 * renderer drops a glyph taller than its cache texture ("Font size too large to fit in cache"), where a path always
 * draws. The notes game's clef is one (about 470 px tall on a phone, more on a dense one or a tablet); the other
 * symbols are a fraction of that and go through [drawMusicSymbol]. Nothing is drawn at an [em] of 0 or less.
 */
fun DrawScope.drawMusicSymbolPath(
    paint: Paint,
    symbol: String,
    x: Float,
    baseline: Float,
    em: Float,
    color: Color,
    align: Paint.Align = Paint.Align.LEFT,
) {
    if (em <= 0f) return
    paint.textSize = em
    paint.textAlign = align
    val outline = android.graphics.Path()
    paint.getTextPath(symbol, 0, symbol.length, x, baseline, outline)
    drawPath(outline.asComposePath(), color)
}
