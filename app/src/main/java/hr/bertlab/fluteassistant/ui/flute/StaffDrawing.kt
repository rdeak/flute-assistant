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
import hr.bertlab.fluteassistant.ui.flute.StaffGeometry.BAND_ALPHA
import hr.bertlab.fluteassistant.ui.flute.StaffGeometry.BAND_BOTTOM
import hr.bertlab.fluteassistant.ui.flute.StaffGeometry.BAND_RADIUS
import hr.bertlab.fluteassistant.ui.flute.StaffGeometry.BAND_TOP
import hr.bertlab.fluteassistant.ui.flute.StaffGeometry.BAR_LINE_WIDTH
import hr.bertlab.fluteassistant.ui.flute.StaffGeometry.BOTTOM_LINE_Y
import hr.bertlab.fluteassistant.ui.flute.StaffGeometry.MIDDLE_LINE_Y
import hr.bertlab.fluteassistant.ui.flute.StaffGeometry.TOP_LINE_Y
import hr.bertlab.fluteassistant.ui.flute.StaffGeometry.yOf
import hr.bertlab.fluteassistant.ui.theme.Sun

// What one step draws on the staff: its notes with their stems, flags, signs and ties, or its rest.

/** The strokes, made once: a step on a running staff is drawn again at every frame the row scrolls. */
private val LitRingStroke = Stroke(StaffGeometry.LIT_RING_WIDTH)
private val TieStroke = Stroke(StaffGeometry.TIE_WIDTH, cap = StrokeCap.Round)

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
            // The current note, in its ring, is its letter's stronger shade (since the evening of 2026-11-30, the user's
            // pick C; spec `2026-11-30-flute-current-note-colour-design.md`); every other note is the staff's ink.
            val color = if (lit) ink.litNote(item.midi) else ink.line
            if (lit) pieces.forEach { (cx, _) -> drawLitRing(Offset(cx, yOf(position)), StaffGeometry.LIT_RADIUS, StaffGeometry.litShare(cx, slid)) }
            pieces.forEachIndexed { at, (cx, length) ->
                // A lit head that has slid out with its ring is not drawn: a whole note's is wider than the others
                // and stood a dp inside the row's edge, and a dotted half's dot beside it.
                if (lit && StaffGeometry.litShare(cx, slid) == 0f) return@forEachIndexed
                drawNote(cx, position, length, ink, color, signed = at == 0 && sign != null, stemTop = stemTops[at])
            }
            drawTies(layout.heads, yOf(position), color)
            if (sign != null) {
                drawStaffSymbol(ink, symbolOf(sign), layout.heads.first() - StaffGeometry.SIGN_X, yOf(position), StaffGeometry.SIGN_SHARE, color = color)
            }
        }
        is Silence -> {
            if (lit) pieces.forEach { (cx, length) -> drawLitRing(Offset(cx, StaffGeometry.restLitY(length)), StaffGeometry.REST_LIT_RADIUS, StaffGeometry.litShare(cx, slid)) }
            pieces.forEach { (cx, length) -> if (!lit || StaffGeometry.litShare(cx, slid) > 0f) drawRest(cx, length, ink) }
        }
        Breath -> Unit
    }
}

/**
 * The yellow ring round a playing or chosen step (since 2026-11-28; a yellow disc before), centred on [centre], its outer
 * edge [outer] from it and [StaffGeometry.LIT_RING_WIDTH] wide, at [alpha]. In the staff's own dp, so it scales with what
 * it rings, which is drawn as when it is not lit.
 */
internal fun DrawScope.drawLitRing(centre: Offset, outer: Float, alpha: Float = 1f) = drawCircle(
    Sun,
    radius = outer - StaffGeometry.LIT_RING_WIDTH / 2,
    center = centre,
    alpha = alpha,
    style = LitRingStroke,
)

/**
 * One note at [position] in the music font's symbols (since 2026-11-24, spec `2026-11-24-flute-staff-music-symbols-design.md`),
 * all of it in the staff's ink as a book prints it, the font's own shapes with no letter's colour and no edge (since
 * 2026-11-30, the user's "like paper"; spec `2026-11-30-flute-notes-like-paper-design.md`, which took back the notes'
 * own colours of 2026-11-28, as those had taken back 2026-11-24's coloured heads inside an ink edge): a stem up on the
 * right (none for a whole note) and an eighth's flag (a dotted eighth's too) or a sixteenth's two (since 2026-11-25); a
 * beamed piece's stem ([stemTop], the beam's top edge over it) runs up into its beam, with no flag; a filled head
 * (sixteenth to dotted quarter) and an open one (half, dotted half, whole), whose hollow shows the card as a book's
 * does; a dotted value's dot (the dotted quarter's and the dotted eighth's since 2026-11-25, drawn only by a split or a
 * tie run). All of it is drawn in [color]: the staff's ink, but for the current note, in its ring ([drawLitRing]),
 * which is its letter's stronger shade (since the evening of 2026-11-30, the user's pick C; spec
 * `2026-11-30-flute-current-note-colour-design.md`). Its ledger lines are the staff's, always in the ink.
 */
private fun DrawScope.drawNote(cx: Float, position: Int, length: NoteValue, ink: StaffInk, color: Color, signed: Boolean, stemTop: Float? = null) {
    val y = yOf(position)
    for (ledger in StaffNotes.ledgerLinesFor(position)) {
        val ly = yOf(ledger)
        drawLine(ink.line, Offset(cx - StaffGeometry.ledgerLeft(signed), ly), Offset(cx + StaffGeometry.LEDGER_HALF, ly), StaffGeometry.LINE_WIDTH)
    }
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
    for (sign in StaffGeometry.keySigns(key)) drawStaffSymbol(ink, symbolOf(sign.sign), sign.x, yOf(sign.place), StaffGeometry.SIGN_SHARE)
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

/** The font's symbol for [sign]. */
private fun symbolOf(sign: Accidental): String = when (sign) {
    Accidental.SHARP -> MusicSymbols.SHARP
    Accidental.FLAT -> MusicSymbols.FLAT
    Accidental.NATURAL -> MusicSymbols.NATURAL
}

/** The ties between the heads of one note, centred at [heads] at height [y], in [color]: the staff's ink, or the current note's shade (since 2026-11-30): always under them, away from the stems. */
private fun DrawScope.drawTies(heads: List<Float>, y: Float, color: Color) {
    for ((from, to) in heads.zipWithNext()) drawPath(tiePath(from, to, y), color, style = TieStroke)
}

/**
 * One piece of a rest centred on [cx] in the music font's symbols, in the staff's ink (since 2026-11-24; `mutedText`
 * before), lit or not: a playing or chosen one has its ring round it ([drawLitRing]). The eighth and the quarter rest stand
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
