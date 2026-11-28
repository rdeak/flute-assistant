// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import android.graphics.Paint
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import hr.bertlab.fluteassistant.domain.engrave.LineMark
import hr.bertlab.fluteassistant.domain.engrave.StepPart
import hr.bertlab.fluteassistant.domain.notes.StaffNotes
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.KeySignature
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.NoteValue
import hr.bertlab.fluteassistant.domain.score.Silence
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.domain.tuner.Accidental
import hr.bertlab.fluteassistant.ui.common.MusicSymbols
import hr.bertlab.fluteassistant.ui.common.drawMusicSymbol
import hr.bertlab.fluteassistant.ui.common.noteColor
import hr.bertlab.fluteassistant.ui.flute.StaffGeometry.BAND_ALPHA
import hr.bertlab.fluteassistant.ui.flute.StaffGeometry.BAND_BOTTOM
import hr.bertlab.fluteassistant.ui.flute.StaffGeometry.BAND_RADIUS
import hr.bertlab.fluteassistant.ui.flute.StaffGeometry.BAND_TOP
import hr.bertlab.fluteassistant.ui.flute.StaffGeometry.BAR_LINE_WIDTH
import hr.bertlab.fluteassistant.ui.flute.StaffGeometry.BOTTOM_LINE_Y
import hr.bertlab.fluteassistant.ui.flute.StaffGeometry.MIDDLE_LINE_Y
import hr.bertlab.fluteassistant.ui.flute.StaffGeometry.TOP_LINE_Y
import hr.bertlab.fluteassistant.ui.flute.StaffGeometry.yOf
import hr.bertlab.fluteassistant.ui.theme.InkOnFill
import hr.bertlab.fluteassistant.ui.theme.Sun

// What one step draws on the staff: its notes with their stems, flags, signs and ties, or its rest.

/**
 * Draws one step where [layout] puts its pieces, in dp: the band and the rings first, so no piece's ring covers another
 * piece's head. The pieces in [stemTops] (their ordinals among the step's lengths, since 2026-11-25) are joined to their
 * neighbours by a beam (`BeamLayer`): each draws its stem up to the y given and no flag. [slid]: on a running staff, how
 * far the step's start has slid out at the row's left, for a lit head's yellow to go with it ([StaffGeometry.litShare]).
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
) {
    if (growing) {
        drawRoundRect(
            Sun.copy(alpha = BAND_ALPHA),
            topLeft = Offset(1f, BAND_TOP),
            size = Size(layout.width - 2f, BAND_BOTTOM - BAND_TOP),
            cornerRadius = CornerRadius(BAND_RADIUS),
        )
    }
    for (x in layout.bars) drawLine(ink.line, Offset(x, TOP_LINE_Y), Offset(x, BOTTOM_LINE_Y), BAR_LINE_WIDTH)
    // Each piece's head centre and length.
    val pieces = layout.heads.zip(step.parts.filterIsInstance<StepPart.Length>().map { it.length })
    val sign = step.sign
    when (item) {
        is Sounding -> {
            val position = item.pitch.place // a black note on its letter's place
            if (lit) pieces.forEach { (cx, _) -> drawCircle(Sun, StaffGeometry.LIT_RADIUS, Offset(cx, yOf(position)), alpha = StaffGeometry.litShare(cx, slid)) }
            pieces.forEachIndexed { at, (cx, length) ->
                // A lit head that has slid out with its yellow is not drawn: a whole note's is wider than the others
                // and stood a dp inside the row's edge, and a dotted half's dot beside it.
                if (lit && StaffGeometry.litShare(cx, slid) == 0f) return@forEachIndexed
                drawNote(cx, item.midi, position, length, ink, signed = at == 0 && sign != null, lit = lit, stemTop = stemTops[at])
            }
            drawTies(layout.heads, yOf(position), ink.line)
            if (sign != null) drawStaffSymbol(ink, symbolOf(sign), layout.heads.first() - StaffGeometry.SIGN_X, yOf(position), StaffGeometry.SIGN_SHARE)
        }
        is Silence -> {
            if (lit) pieces.forEach { (cx, length) -> drawCircle(Sun, StaffGeometry.REST_LIT_RADIUS, Offset(cx, StaffGeometry.restLitY(length)), alpha = StaffGeometry.litShare(cx, slid)) }
            pieces.forEach { (cx, length) -> if (!lit || StaffGeometry.litShare(cx, slid) > 0f) drawRest(cx, length, ink, lit) }
        }
        Breath -> Unit
    }
}

/**
 * One note at [position] in the music font's symbols (since 2026-11-24, the user's pick A2: ink as a book prints it, the
 * colour in the heads; spec `2026-11-24-flute-staff-music-symbols-design.md`): its ledger lines, a stem up on the right
 * (none for a whole note) and an eighth's flag (a dotted eighth's too) or a sixteenth's two (since 2026-11-25) in the
 * staff's ink; a beamed piece's stem ([stemTop], the beam's top edge
 * over it) runs up into its beam, with no flag; a filled head (sixteenth to dotted quarter) in the
 * letter's colour with an ink edge, which keeps a yellow E in sight on the lit disc; an open head (half, dotted half, whole)
 * in ink with its hollow in the letter's colour; a dotted value's dot in ink (the dotted quarter's and the dotted eighth's
 * since 2026-11-25, drawn only by a split or a tie run). On a [lit] step (the yellow disc behind it) an open head's
 * ring takes the dark ink a bright fill takes ([InkOnFill]) in both themes: the night's light ink would vanish on the
 * yellow (the final review, 2026-11-24).
 */
private fun DrawScope.drawNote(cx: Float, midi: Int, position: Int, length: NoteValue, ink: StaffInk, signed: Boolean, lit: Boolean, stemTop: Float? = null) {
    val y = yOf(position)
    for (ledger in StaffNotes.ledgerLinesFor(position)) {
        val ly = yOf(ledger)
        drawLine(ink.line, Offset(cx - StaffGeometry.ledgerLeft(signed), ly), Offset(cx + StaffGeometry.LEDGER_HALF, ly), StaffGeometry.LINE_WIDTH)
    }
    val color = noteColor(midi)
    if (length != NoteValue.WHOLE) {
        val stemX = cx + StaffGeometry.STEM_X
        if (stemTop != null) {
            // Into the beam's middle, square, so the beam over it hides its end at any slant.
            val end = stemTop + StaffGeometry.BEAM_THICKNESS / 2
            drawLine(ink.line, Offset(stemX, y - StaffGeometry.STEM_START), Offset(stemX, end), StaffGeometry.STEM_WIDTH, cap = StrokeCap.Butt)
        } else {
            val top = y - StaffGeometry.STEM_REACH
            drawLine(ink.line, Offset(stemX, y - StaffGeometry.STEM_START), Offset(stemX, top), StaffGeometry.STEM_WIDTH, cap = StrokeCap.Round)
            val flag = when (length) {
                NoteValue.SIXTEENTH -> MusicSymbols.FLAG_SIXTEENTH
                NoteValue.EIGHTH, NoteValue.DOTTED_EIGHTH -> MusicSymbols.FLAG_EIGHTH
                else -> null
            }
            if (flag != null) drawStaffSymbol(ink, flag, stemX - StaffGeometry.STEM_WIDTH / 2, top, StaffGeometry.FLAG_SHARE, Paint.Align.LEFT)
        }
    }
    when (length) {
        NoteValue.SIXTEENTH, NoteValue.EIGHTH, NoteValue.DOTTED_EIGHTH, NoteValue.QUARTER, NoteValue.DOTTED_QUARTER -> drawMusicSymbol(
            ink.symbols, MusicSymbols.NOTE_BLACK, cx, y, StaffGeometry.EM * StaffGeometry.HEAD_SHARE, color, Paint.Align.CENTER,
            edge = ink.outline, edgeWidth = StaffGeometry.HEAD_EDGE,
        )
        NoteValue.HALF, NoteValue.DOTTED_HALF -> {
            val gap = StaffGeometry.LINE_GAP * StaffGeometry.HEAD_SHARE
            rotate(MusicSymbols.HALF_HOLLOW_TURN, pivot = Offset(cx, y)) {
                hollow(cx, y, MusicSymbols.HALF_HOLLOW_RX * gap, MusicSymbols.HALF_HOLLOW_RY * gap, color)
            }
            drawStaffSymbol(ink, MusicSymbols.NOTE_HALF, cx, y, StaffGeometry.HEAD_SHARE, color = if (lit) InkOnFill else ink.line)
        }
        NoteValue.WHOLE -> {
            val gap = StaffGeometry.LINE_GAP * StaffGeometry.WHOLE_SHARE
            hollow(cx, y, MusicSymbols.WHOLE_HOLLOW_RX * gap, MusicSymbols.WHOLE_HOLLOW_RY * gap, color)
            drawStaffSymbol(ink, MusicSymbols.NOTE_WHOLE, cx, y, StaffGeometry.WHOLE_SHARE, color = if (lit) InkOnFill else ink.line)
        }
    }
    if (length.dotted) {
        val dotY = if (StaffGeometry.onLine(position)) y - StaffGeometry.STEP else y
        drawStaffSymbol(ink, MusicSymbols.DOT, cx + StaffGeometry.DOT_X, dotY, StaffGeometry.DOT_SHARE)
    }
}

/** An open head's hollow, filled with the letter's colour under the head's symbol: an oval of radii [rx] by [ry]. */
private fun DrawScope.hollow(cx: Float, y: Float, rx: Float, ry: Float, color: Color) =
    drawOval(color, Offset(cx - rx, y - ry), Size(rx * 2, ry * 2))

/**
 * [key]'s signs after the clef (since stage 2), each centred in its room ([StaffGeometry.keySigns]) in ink at a note's
 * sign's size, drawn as a note's sign is. In the staff's own dp, as the clef is drawn.
 */
internal fun DrawScope.drawKeySignature(ink: StaffInk, key: KeySignature) {
    for (sign in StaffGeometry.keySigns(key)) drawStaffSymbol(ink, symbolOf(sign.sign), sign.x, yOf(sign.place), StaffGeometry.SIGN_SHARE)
}

/** One of the staff's symbols in [color] (its ink unless the step is lit), at [share] of the staff's em, its baseline on [y]. */
private fun DrawScope.drawStaffSymbol(
    ink: StaffInk,
    symbol: String,
    x: Float,
    y: Float,
    share: Float,
    align: Paint.Align = Paint.Align.CENTER,
    color: Color = ink.line,
) = drawMusicSymbol(ink.symbols, symbol, x, y, StaffGeometry.EM * share, color, align)

/** The font's symbol for [sign]. */
private fun symbolOf(sign: Accidental): String = when (sign) {
    Accidental.SHARP -> MusicSymbols.SHARP
    Accidental.FLAT -> MusicSymbols.FLAT
    Accidental.NATURAL -> MusicSymbols.NATURAL
}

/** The ties between the heads of one note, centred at [heads] at height [y], in [color] (the staff's ink since 2026-11-24): always under them, away from the stems. */
private fun DrawScope.drawTies(heads: List<Float>, y: Float, color: Color) {
    for ((from, to) in heads.zipWithNext()) drawPath(tiePath(from, to, y), color, style = Stroke(StaffGeometry.TIE_WIDTH, cap = StrokeCap.Round))
}

/**
 * One piece of a rest centred on [cx] in the music font's symbols, in the staff's ink (since 2026-11-24; `mutedText`
 * before), or on a [lit] step in the dark ink a bright fill takes ([InkOnFill]): the eighth and the quarter rest on the
 * middle line at [StaffGeometry.REST_SHARE], so the quarter stays inside its lit ring (the sixteenth rest too, since
 * 2026-11-25, as a book sets it); the half rest sitting on the middle
 * line and the whole rest hanging from the line above it at [StaffGeometry.REST_BLOCK_SHARE], the width drawn before; a
 * dotted half rest's dot where it stood, and a dotted quarter rest's (since 2026-11-25) in the same place by its quarter rest.
 */
private fun DrawScope.drawRest(cx: Float, length: NoteValue, ink: StaffInk, lit: Boolean) {
    val m = MIDDLE_LINE_Y
    val color = if (lit) InkOnFill else ink.line
    fun rest(symbol: String, y: Float, share: Float) = drawStaffSymbol(ink, symbol, cx, y, share, color = color)
    when (length) {
        NoteValue.SIXTEENTH -> rest(MusicSymbols.REST_SIXTEENTH, m, StaffGeometry.REST_SHARE)
        NoteValue.EIGHTH, NoteValue.DOTTED_EIGHTH -> rest(MusicSymbols.REST_EIGHTH, m, StaffGeometry.REST_SHARE)
        NoteValue.QUARTER, NoteValue.DOTTED_QUARTER -> rest(MusicSymbols.REST_QUARTER, m, StaffGeometry.REST_SHARE)
        NoteValue.HALF, NoteValue.DOTTED_HALF -> rest(MusicSymbols.REST_HALF, m, StaffGeometry.REST_BLOCK_SHARE)
        NoteValue.WHOLE -> rest(MusicSymbols.REST_WHOLE, m - StaffGeometry.LINE_GAP, StaffGeometry.REST_BLOCK_SHARE)
    }
    if (length.dotted) {
        drawStaffSymbol(ink, MusicSymbols.DOT, cx + StaffGeometry.REST_DOT_X, m - StaffGeometry.STEP, StaffGeometry.DOT_SHARE, color = color)
    }
}
