// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import android.graphics.Paint
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.edit.Sticker
import hr.bertlab.fluteassistant.domain.edit.StickerGroup
import hr.bertlab.fluteassistant.domain.score.Articulation
import hr.bertlab.fluteassistant.domain.score.Loudness
import hr.bertlab.fluteassistant.ui.common.MusicSymbols
import hr.bertlab.fluteassistant.ui.common.TapKey
import hr.bertlab.fluteassistant.ui.common.drawMusicSymbol
import hr.bertlab.fluteassistant.ui.common.rememberMusicPaint
import hr.bertlab.fluteassistant.ui.theme.FluteTheme

/**
 * The sticker key and its second face (since 2026-12-09, spec `2026-12-09-flute-marks-and-dynamics-design.md`, "The keys"):
 * every picture is the music font's, drawn in dp at a fixed size, so large text does not grow it out of its key, and
 * smaller only where its key is narrower than the picture.
 */

/** The test tag on each sticker picture, so a test can measure them. */
internal const val STICKER_PICTURE_TAG = "sticker_picture"

/** The sticker key's picture: a fermata over a p (picture A of the companion, `marks-side.html`). */
private val KeyPictureWidth = 30.dp
private val KeyPictureHeight = 38.dp

/** A sticker's picture on a letter key, and a group's on its pill. */
private val StickerPictureWidth = 38.dp
private val StickerPictureHeight = 30.dp
private val GroupPictureWidth = 64.dp
private val GroupPictureHeight = 26.dp

/** The music font's em for each picture, as the companion drew them. */
private const val KEY_FERMATA_EM = 36f
private const val KEY_P_EM = 40f
private const val KEY_MARK_GAP = 6f
private const val NOTE_EM = 40f
private const val ONE_LETTER_EM = 46f
private const val TWO_LETTERS_EM = 40f
private const val GROUP_EM = 34f
private const val GROUP_LOUD_EM = 38f
private const val HEAD_GAP = 2.5f

/** A notehead's width and height in staff spaces (the font's black head: 1.18 wide, a space tall). */
private const val HEAD_WIDTH = 1.18f
private const val HEAD_HEIGHT = 1f

/**
 * The sticker key, the last of the tools' first group (since 2026-12-11; in their third column before): [open] (the face showing) it is down in its ring, as the ♯♭ key waiting;
 * off (a gray key) while [enabled] is false, with no step to put a sticker on, unless it is down.
 */
@Composable
internal fun StickerKey(open: Boolean, enabled: Boolean, onStickers: () -> Unit, modifier: Modifier = Modifier) {
    val ink = FluteTheme.colors.text
    val paint = rememberMusicPaint()
    TapKey(stringResource(R.string.flute_stickers), down = open, onTap = onStickers, modifier = modifier, enabled = enabled) {
        StickerPicture(KeyPictureWidth, KeyPictureHeight) { drawKeyFace(paint, ink) }
    }
}

/** A sticker on the face, in a letter key's place: a plain key with its picture; off (a gray key) where it writes nothing. */
@Composable
internal fun StickerFaceKey(sticker: Sticker, off: Boolean, onSticker: (Sticker) -> Unit, modifier: Modifier = Modifier) {
    val ink = FluteTheme.colors.text
    val paint = rememberMusicPaint()
    TapKey(stringResource(stickerWord(sticker)), down = false, onTap = { onSticker(sticker) }, modifier = modifier, enabled = !off) {
        StickerPicture(StickerPictureWidth, StickerPictureHeight) { drawSticker(paint, sticker, ink) }
    }
}

/** A group's picture on its pill: an accent, a dot, a line and a fermata for [StickerGroup.NOTE]; p, a wedge and f for loud and soft. */
@Composable
internal fun StickerGroupPicture(group: StickerGroup, ink: Color) {
    val paint = rememberMusicPaint()
    StickerPicture(GroupPictureWidth, GroupPictureHeight) { drawGroup(paint, group, ink) }
}

/** [group]'s name, a pill's to a screen reader. */
@StringRes
internal fun groupWord(group: StickerGroup): Int = when (group) {
    StickerGroup.NOTE -> R.string.flute_stickers_on_note
    StickerGroup.LOUD -> R.string.flute_stickers_loud
}

/** [sticker]'s name, its key's to a screen reader: the mark's own word, and "Hairpin" for the hairpin. */
@StringRes
internal fun stickerWord(sticker: Sticker): Int = when (sticker) {
    Sticker.STACCATO -> articulationWord(Articulation.STACCATO)
    Sticker.ACCENT -> articulationWord(Articulation.ACCENT)
    Sticker.TENUTO -> articulationWord(Articulation.TENUTO)
    Sticker.FERMATA -> R.string.flute_sticker_fermata
    Sticker.HAIRPIN -> R.string.flute_sticker_hairpin
    else -> loudnessWord(Loudness.valueOf(sticker.name))
}

/**
 * A picture drawn in a box of [width] by [height] dp, in dp: never larger, and scaled down whole where its place is
 * narrower or lower.
 */
@Composable
private fun StickerPicture(width: Dp, height: Dp, draw: DrawScope.() -> Unit) {
    Canvas(
        Modifier
            .testTag(STICKER_PICTURE_TAG)
            .sizeIn(maxWidth = width, maxHeight = height)
            .aspectRatio(width / height),
    ) {
        scale(size.width / width.value, pivot = Offset.Zero) { draw() }
    }
}

/** Picture A: the fermata over a p, both centered, the pair in the middle of the key's picture. */
private fun DrawScope.drawKeyFace(paint: Paint, ink: Color) {
    val fermataRise = KEY_FERMATA_EM / 4 * MusicSymbols.FERMATA_RISE
    val pRise = KEY_P_EM / 4 * MusicSymbols.P_RISE
    val pDrop = KEY_P_EM / 4 * MusicSymbols.P_DROP
    val top = (KeyPictureHeight.value - (fermataRise + KEY_MARK_GAP + pRise + pDrop)) / 2
    val middle = KeyPictureWidth.value / 2
    val fermataBase = top + fermataRise
    drawMusicSymbol(paint, MusicSymbols.FERMATA_ABOVE, middle, fermataBase, KEY_FERMATA_EM, ink, Paint.Align.CENTER)
    drawLoud(paint, Loudness.P, middle, fermataBase + KEY_MARK_GAP + pRise, KEY_P_EM, ink)
}

/** [sticker] as its key shows it: a black head with its mark under it (the fermata over it), a loudness mark, or a crescendo. */
private fun DrawScope.drawSticker(paint: Paint, sticker: Sticker, ink: Color) {
    val cx = StickerPictureWidth.value / 2
    val cy = StickerPictureHeight.value / 2
    val space = NOTE_EM / 4
    val head = HEAD_HEIGHT * space
    when (sticker) {
        Sticker.STACCATO, Sticker.ACCENT, Sticker.TENUTO -> {
            val articulation = Articulation.valueOf(sticker.name)
            val mark = space * when (articulation) {
                Articulation.STACCATO -> MusicSymbols.STACCATO_DROP
                Articulation.ACCENT -> MusicSymbols.ACCENT_DROP
                Articulation.TENUTO -> MusicSymbols.TENUTO_DROP
            }
            val top = cy - (head + HEAD_GAP + mark) / 2
            drawHead(paint, cx, top + head / 2, ink)
            drawMusicSymbol(paint, MarkGeometry.symbol(articulation), cx, top + head + HEAD_GAP, NOTE_EM, ink, Paint.Align.CENTER)
        }
        Sticker.FERMATA -> {
            val mark = space * MusicSymbols.FERMATA_RISE
            val top = cy - (mark + HEAD_GAP + head) / 2
            drawMusicSymbol(paint, MusicSymbols.FERMATA_ABOVE, cx, top + mark, NOTE_EM, ink, Paint.Align.CENTER)
            drawHead(paint, cx, top + mark + HEAD_GAP + head / 2, ink)
        }
        Sticker.HAIRPIN -> drawWedge(cx, cy, 30f, 13f, ink, 2.2f)
        else -> {
            val loudness = Loudness.valueOf(sticker.name)
            val em = if (sticker == Sticker.P || sticker == Sticker.F) ONE_LETTER_EM else TWO_LETTERS_EM
            val rise = em / MarkGeometry.LOUD_SPACE / 4 * MarkGeometry.loudRise(loudness)
            val drop = em / MarkGeometry.LOUD_SPACE / 4 * MarkGeometry.loudDrop(loudness)
            drawLoud(paint, loudness, cx, cy + (rise - drop) / 2, em, ink)
        }
    }
}

/** A group's pill picture, centered: the note group's four marks in a row, or p, a small crescendo and f. */
private fun DrawScope.drawGroup(paint: Paint, group: StickerGroup, ink: Color) {
    val cx = GroupPictureWidth.value / 2
    val cy = GroupPictureHeight.value / 2
    when (group) {
        StickerGroup.NOTE -> {
            val space = GROUP_EM / 4
            val accent = space * MusicSymbols.ACCENT_WIDTH
            val tenuto = space * MusicSymbols.TENUTO_WIDTH
            val fermata = space * MusicSymbols.FERMATA_WIDTH
            val dot = 2f
            val gap = 4f
            var x = cx - (accent + gap + dot * 2 + gap + tenuto + gap + fermata) / 2
            drawMusicSymbol(paint, MusicSymbols.ACCENT_BELOW, x, cy - space * MusicSymbols.ACCENT_DROP / 2, GROUP_EM, ink)
            x += accent + gap
            drawCircle(ink, dot, Offset(x + dot, cy))
            x += dot * 2 + gap
            drawRect(ink, Offset(x, cy - 0.9f), Size(tenuto, 1.8f))
            x += tenuto + gap
            val rise = space * MusicSymbols.FERMATA_RISE
            drawMusicSymbol(paint, MusicSymbols.FERMATA_ABOVE, x, cy + rise / 2, GROUP_EM, ink)
        }
        StickerGroup.LOUD -> {
            val space = GROUP_LOUD_EM / 4
            val pBase = cy + space * (MusicSymbols.P_RISE - MusicSymbols.P_DROP) / 2
            val fBase = cy + space * (MusicSymbols.F_RISE - MusicSymbols.F_DROP) / 2
            drawLoud(paint, Loudness.P, cx - 21f, pBase, GROUP_LOUD_EM, ink)
            drawWedge(cx, cy, 17f, 10f, ink, 2f)
            drawLoud(paint, Loudness.F, cx + 22f, fBase, GROUP_LOUD_EM, ink)
        }
    }
}

/** A black head with its middle on ([x], [y]), at the stickers' em. */
private fun DrawScope.drawHead(paint: Paint, x: Float, y: Float, ink: Color) =
    drawMusicSymbol(paint, MusicSymbols.NOTE_BLACK, x - NOTE_EM / 4 * HEAD_WIDTH / 2, y, NOTE_EM, ink)

/** [loudness]'s mark at [em], its ink's middle on [x] (the italic letters lean past their advance), its baseline on [baseline]. */
private fun DrawScope.drawLoud(paint: Paint, loudness: Loudness, x: Float, baseline: Float, em: Float, ink: Color) {
    val middle = MarkGeometry.loudInk(loudness).middle * em / 4 / MarkGeometry.LOUD_SPACE
    drawMusicSymbol(paint, MarkGeometry.symbol(loudness), x - middle, baseline, em, ink)
}

/** A crescendo's wedge, [width] by [height] around ([cx], [cy]), its point on the left, as the staff draws one. */
private fun DrawScope.drawWedge(cx: Float, cy: Float, width: Float, height: Float, ink: Color, stroke: Float) {
    val wedge = Path().apply {
        moveTo(cx + width / 2, cy - height / 2)
        lineTo(cx - width / 2, cy)
        lineTo(cx + width / 2, cy + height / 2)
    }
    drawPath(wedge, ink, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
}
