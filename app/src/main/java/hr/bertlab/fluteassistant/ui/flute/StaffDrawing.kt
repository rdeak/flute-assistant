// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import android.graphics.Paint
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import hr.bertlab.fluteassistant.domain.engrave.LineMark
import hr.bertlab.fluteassistant.domain.engrave.StepPart
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.KeySignature
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.NoteValue
import hr.bertlab.fluteassistant.domain.score.Silence
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.ui.common.MusicSymbols
import hr.bertlab.fluteassistant.ui.common.drawLedgerLines
import hr.bertlab.fluteassistant.ui.common.drawMusicSymbol
import hr.bertlab.fluteassistant.ui.flute.StaffGeometry.BAND_RADIUS
import hr.bertlab.fluteassistant.ui.flute.StaffGeometry.BAR_LINE_WIDTH
import hr.bertlab.fluteassistant.ui.flute.StaffGeometry.BOTTOM_LINE_Y
import hr.bertlab.fluteassistant.ui.flute.StaffGeometry.MIDDLE_LINE_Y
import hr.bertlab.fluteassistant.ui.flute.StaffGeometry.TOP_LINE_Y
import hr.bertlab.fluteassistant.ui.flute.StaffGeometry.yOf

// What one step draws on the staff: its notes with their stems, flags, signs and ties, or its rest.

/** The strokes, made once: a step on a running staff is drawn again at every frame the row scrolls. */
private val TieStroke = Stroke(StaffGeometry.TIE_WIDTH, cap = StrokeCap.Round)

/**
 * Draws one step where [layout] puts its pieces, in dp: the current step's rectangle first ([drawLitBand], [lit] or
 * [growing] under a held key), under all of the step. The pieces in [stemTops] (their ordinals among the step's lengths,
 * since 2026-11-25) are joined to their neighbours by a beam (`BeamLayer`): each draws its stem up to the y given and no
 * flag. [slid]: on a running staff, how far the step's start has slid out at the row's left, for a lit head to go with it
 * ([StaffGeometry.litShare]).
 */
internal fun DrawScope.drawStep(
    item: LineItem,
    step: LineMark.Step,
    layout: StaffGeometry.StepLayout,
    lit: Boolean,
    growing: Boolean,
    ink: StaffInk,
    stemTops: Map<Int, Float> = emptyMap(),
    slid: Float = 0f,
    under: Float = 0f,
    namesRow: Boolean = true,
) {
    if (lit || growing) {
        drawLitBand(layout.width, (item as? Sounding)?.let { yOf(it.pitch.place) }, ink, under, namesRow, MarkGeometry.marksFoot(item))
    }
    for (x in layout.bars) drawLine(ink.line, Offset(x, TOP_LINE_Y), Offset(x, BOTTOM_LINE_Y), BAR_LINE_WIDTH)
    // Each piece's head centre and length.
    val pieces = layout.heads.zip(step.parts.filterIsInstance<StepPart.Length>().map { it.length })
    val sign = step.sign
    when (item) {
        is Sounding -> {
            val position = item.pitch.place // a black note on its letter's place
            // The current note, on its rectangle, is its letter's colour, its name's (since 2026-12-01, Rainbow, the colour
            // of its name pill; a stronger shade from the evening of 2026-11-30); every other note is the staff's ink.
            val color = if (lit) ink.litNote(item.pitch) else ink.line
            pieces.forEachIndexed { at, (cx, length) ->
                // A lit head that has slid out is not drawn: a whole note's is wider than the others and stood a dp
                // inside the row's edge in its letter's colour, and a dotted half's dot beside it.
                if (lit && StaffGeometry.litShare(cx, slid) == 0f) return@forEachIndexed
                drawNote(cx, position, length, ink, color, signed = at == 0 && sign != null, stemTop = stemTops[at])
            }
            drawTies(layout.heads, yOf(position), color)
            if (sign != null) {
                drawStaffSymbol(ink, MusicSymbols.of(sign), layout.heads.first() - StaffGeometry.SIGN_X, yOf(position), StaffGeometry.SIGN_SHARE, color = color)
            }
        }
        is Silence -> {
            pieces.forEach { (cx, length) -> if (!lit || StaffGeometry.litShare(cx, slid) > 0f) drawRest(cx, length, ink) }
        }
        Breath -> Unit
    }
    // The marks and loud and soft (since 2026-12-09), in the staff's ink whether the note is lit or not.
    drawStickers(item, layout.heads, ink, under)
}

/**
 * The yellow rectangle behind the current step and its name (since 2026-12-12; [StaffGeometry.LIT_AIR] says why and what
 * it took the place of), [width] dp wide from the step's left, its top and foot by the head at [headY] (null for a rest)
 * and, with no names row, the step's own marks under the staff ([marksFoot]): [StaffGeometry.litTop], [StaffGeometry.litBottom]. It is solid (`FluteColors.litBand`), and the staff's five lines are
 * drawn under the steps, so they are drawn again over it here, as `TuneStaff` draws them: they stay the staff's ink inside
 * it. Whatever else the step draws comes after, over it.
 */
internal fun DrawScope.drawLitBand(width: Float, headY: Float?, ink: StaffInk, under: Float, namesRow: Boolean, marksFoot: Float? = null) {
    drawLitRect(0f, StaffGeometry.litTop(headY), width, StaffGeometry.litBottom(headY, under, namesRow, marksFoot), ink.band)
    for (line in 0..4) {
        val y = TOP_LINE_Y + line * StaffGeometry.LINE_GAP
        drawLine(ink.line, Offset(0f, y), Offset(width, y), StaffGeometry.LINE_WIDTH)
    }
}

/**
 * The lit rectangle itself (the flute staff's [drawLitBand], and since 2026-12-15 the piano's writing stage, `PianoWriting`, and
 * Play's piano step, `PianoStaff`), from ([left], [top]) to ([right], [bottom]) in [color] (`FluteColors.litBand`) with [radius] corners. Every number is in the
 * draw scope's own units, the corners' too: the flute's staff draws in dp at rest, as [atStaff] scales its canvas, where the
 * default [BAND_RADIUS] is dp; the piano's stage and Play's piano draw in pixels and hand their [BAND_RADIUS] in pixels.
 */
internal fun DrawScope.drawLitRect(left: Float, top: Float, right: Float, bottom: Float, color: Color, radius: Float = BAND_RADIUS) {
    drawRoundRect(
        color,
        topLeft = Offset(left, top),
        size = Size(right - left, bottom - top),
        cornerRadius = CornerRadius(radius),
    )
}

/**
 * One note at [position] in the music font's symbols (since 2026-11-24, spec `2026-11-24-flute-staff-music-symbols-design.md`),
 * all of it in [color]: the staff's ink as a book prints it, the font's own shapes with no edge (since
 * 2026-11-30, the user's "like paper"; spec `2026-11-30-flute-notes-like-paper-design.md`, which took back the notes'
 * own colours of 2026-11-28, as those had taken back 2026-11-24's coloured heads inside an ink edge): a stem up on the
 * right (none for a whole note) and an eighth's flag (a dotted eighth's too) or a sixteenth's two (since 2026-11-25); a
 * beamed piece's stem ([stemTop], the beam's top edge over it) runs up into its beam, with no flag; a filled head
 * (sixteenth to dotted quarter) and an open one (half, dotted half, whole), whose hollow shows the card as a book's
 * does (the lit rectangle, under the current note); a dotted value's dot (the dotted quarter's and the dotted eighth's since 2026-11-25, drawn only by a split or a
 * tie run). All of it is drawn in [color]: the staff's ink, but for the current note, on its rectangle ([drawLitBand]),
 * which is its letter's colour (since 2026-12-01, Rainbow, the colour of its name pill; a stronger shade from the evening
 * of 2026-11-30). Its ledger lines are the staff's, always in the ink.
 */
private fun DrawScope.drawNote(cx: Float, position: Int, length: NoteValue, ink: StaffInk, color: Color, signed: Boolean, stemTop: Float? = null) {
    val y = yOf(position)
    drawLedgerLines(ink.line, position, cx, StaffGeometry.ledgerLeft(signed), StaffGeometry.LEDGER_HALF, StaffGeometry.LINE_WIDTH, StaffGeometry::yOf)
    if (length != NoteValue.WHOLE) {
        val stemX = cx + StaffGeometry.STEM_X
        if (stemTop != null) {
            // Into the beam's middle, square, so the beam over it hides its end at any slant.
            val end = stemTop + StaffGeometry.BEAM_THICKNESS / 2
            drawLine(color, Offset(stemX, y - StaffGeometry.STEM_START), Offset(stemX, end), StaffGeometry.STEM_WIDTH, cap = StrokeCap.Butt)
        } else {
            val top = y - StaffGeometry.STEM_REACH
            drawLine(color, Offset(stemX, y - StaffGeometry.STEM_START), Offset(stemX, top), StaffGeometry.STEM_WIDTH, cap = StrokeCap.Round)
            val flag = when (length) {
                NoteValue.SIXTEENTH -> MusicSymbols.FLAG_SIXTEENTH
                NoteValue.EIGHTH, NoteValue.DOTTED_EIGHTH -> MusicSymbols.FLAG_EIGHTH
                else -> null
            }
            if (flag != null) drawStaffSymbol(ink, flag, stemX - StaffGeometry.STEM_WIDTH / 2, top, StaffGeometry.FLAG_SHARE, Paint.Align.LEFT, color)
        }
    }
    when (length) {
        NoteValue.SIXTEENTH, NoteValue.EIGHTH, NoteValue.DOTTED_EIGHTH, NoteValue.QUARTER, NoteValue.DOTTED_QUARTER ->
            drawStaffSymbol(ink, MusicSymbols.NOTE_BLACK, cx, y, StaffGeometry.HEAD_SHARE, color = color)
        NoteValue.HALF, NoteValue.DOTTED_HALF -> drawStaffSymbol(ink, MusicSymbols.NOTE_HALF, cx, y, StaffGeometry.HEAD_SHARE, color = color)
        NoteValue.WHOLE -> drawStaffSymbol(ink, MusicSymbols.NOTE_WHOLE, cx, y, StaffGeometry.WHOLE_SHARE, color = color)
    }
    if (length.dotted) {
        val dotY = if (StaffGeometry.onLine(position)) y - StaffGeometry.STEP else y
        drawStaffSymbol(ink, MusicSymbols.DOT, cx + StaffGeometry.DOT_X, dotY, StaffGeometry.DOT_SHARE, color = color)
    }
}

/**
 * [key]'s signs after the clef (since stage 2), each centred in its room ([StaffGeometry.keySigns]) at a note's sign's
 * size, in the staff's ink, as every note's own sign but the current note's is (since 2026-11-30). In the staff's own
 * dp, as the clef is drawn.
 */
internal fun DrawScope.drawKeySignature(ink: StaffInk, key: KeySignature) {
    for (sign in StaffGeometry.keySigns(key)) drawStaffSymbol(ink, MusicSymbols.of(sign.sign), sign.x, yOf(sign.place), StaffGeometry.SIGN_SHARE)
}

/** One of the staff's symbols in [color] (the staff's ink unless one is given), at [share] of the staff's em, its baseline on [y]. */
private fun DrawScope.drawStaffSymbol(
    ink: StaffInk,
    symbol: String,
    x: Float,
    y: Float,
    share: Float,
    align: Paint.Align = Paint.Align.CENTER,
    color: Color = ink.line,
) = drawMusicSymbol(ink.symbols, symbol, x, y, StaffGeometry.EM * share, color, align)

/** The ties between the heads of one note, centred at [heads] at height [y], in [color]: the staff's ink, or the current note's shade (since 2026-11-30): always under them, away from the stems. */
private fun DrawScope.drawTies(heads: List<Float>, y: Float, color: Color) {
    for ((from, to) in heads.zipWithNext()) drawPath(tiePath(from, to, y), color, style = TieStroke)
}

/**
 * One piece of a rest centred on [cx] in the music font's symbols, in the staff's ink (since 2026-11-24; `mutedText`
 * before), lit or not: a playing or chosen one stands on its rectangle ([drawLitBand]). The eighth and the quarter rest stand
 * on the middle line at [StaffGeometry.REST_SHARE] (the sixteenth rest too, since 2026-11-25, as a book sets it); the
 * half rest sits on the middle line and the whole rest hangs from the line above it at [StaffGeometry.REST_BLOCK_SHARE],
 * the width drawn before; a dotted half rest's dot stands where it stood, and a dotted quarter rest's (since 2026-11-25)
 * in the same place by its quarter rest.
 */
private fun DrawScope.drawRest(cx: Float, length: NoteValue, ink: StaffInk) {
    val m = MIDDLE_LINE_Y
    fun rest(symbol: String, y: Float, share: Float) = drawStaffSymbol(ink, symbol, cx, y, share)
    when (length) {
        NoteValue.SIXTEENTH -> rest(MusicSymbols.REST_SIXTEENTH, m, StaffGeometry.REST_SHARE)
        NoteValue.EIGHTH, NoteValue.DOTTED_EIGHTH -> rest(MusicSymbols.REST_EIGHTH, m, StaffGeometry.REST_SHARE)
        NoteValue.QUARTER, NoteValue.DOTTED_QUARTER -> rest(MusicSymbols.REST_QUARTER, m, StaffGeometry.REST_SHARE)
        NoteValue.HALF, NoteValue.DOTTED_HALF -> rest(MusicSymbols.REST_HALF, m, StaffGeometry.REST_BLOCK_SHARE)
        NoteValue.WHOLE -> rest(MusicSymbols.REST_WHOLE, m - StaffGeometry.LINE_GAP, StaffGeometry.REST_BLOCK_SHARE)
    }
    if (length.dotted) {
        drawStaffSymbol(ink, MusicSymbols.DOT, cx + StaffGeometry.REST_DOT_X, m - StaffGeometry.STEP, StaffGeometry.DOT_SHARE)
    }
}
