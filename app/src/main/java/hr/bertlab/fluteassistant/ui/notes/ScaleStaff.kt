// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import android.graphics.Paint.Align as GlyphAlign
import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.engrave.Engraver
import hr.bertlab.fluteassistant.domain.notes.ScaleState
import hr.bertlab.fluteassistant.domain.notes.StaffNotes
import hr.bertlab.fluteassistant.domain.scales.ScaleNotes
import hr.bertlab.fluteassistant.domain.scales.Shape
import hr.bertlab.fluteassistant.domain.score.KeySignature
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.tuner.Accidental
import hr.bertlab.fluteassistant.ui.common.KeySignaturePlaces
import hr.bertlab.fluteassistant.ui.common.MusicSymbols
import hr.bertlab.fluteassistant.ui.common.NamePill
import hr.bertlab.fluteassistant.ui.common.drawLedgerLines
import hr.bertlab.fluteassistant.ui.common.drawMusicSymbol
import hr.bertlab.fluteassistant.ui.common.drawMusicSymbolPath
import hr.bertlab.fluteassistant.ui.common.drawStaffLines
import hr.bertlab.fluteassistant.ui.common.drawTextCentred
import hr.bertlab.fluteassistant.ui.common.noteColor
import hr.bertlab.fluteassistant.ui.common.noteText
import hr.bertlab.fluteassistant.ui.common.reduceMotion
import hr.bertlab.fluteassistant.ui.common.rememberMusicPaint
import hr.bertlab.fluteassistant.ui.notes.ScaleStaffGeometry.MARGIN
import hr.bertlab.fluteassistant.ui.notes.ScaleStaffGeometry.PILL_HEIGHT
import hr.bertlab.fluteassistant.ui.notes.ScaleStaffGeometry.PILL_WIDTH
import hr.bertlab.fluteassistant.ui.notes.ScaleStaffGeometry.SHAKE_DP
import hr.bertlab.fluteassistant.ui.notes.ScaleStaffGeometry.SHAKE_MS
import hr.bertlab.fluteassistant.ui.notes.ScaleStaffGeometry.SLIDE_MS
import hr.bertlab.fluteassistant.ui.theme.FluteTheme
import hr.bertlab.fluteassistant.ui.theme.InkOnFill
import hr.bertlab.fluteassistant.ui.theme.Sun

/**
 * A note standing on the scales game's staff: its [pitch], the [sign] it is written with (the round's rule, as if the
 * round were one bar: `Engraver.signsInOneBar`) and whether it is [shown], the note the slot gives (the tonic at the
 * start, or a note after its second miss) and not one she has played.
 */
internal data class DrawnHead(val pitch: Pitch, val sign: Accidental?, val shown: Boolean)

/**
 * What [ScaleStaff] draws, as the tests read it ([ScaleStaffDrawnKey]): the notes [heads] that stand on the staff, the
 * played ones then the given one, whether the slot [slotAsks] with its ❓, and the [keySigns] after the clef. Not the
 * motion: that is [ScaleStaffMotion].
 */
internal data class ScaleStaffDrawn(val heads: List<DrawnHead>, val slotAsks: Boolean, val keySigns: List<KeySignaturePlaces.Placed>)

/**
 * The staff's motion now, for a test ([ScaleStaffMotionKey]): the slot's [shake] in dp (a miss: 0 when still), the [count] of
 * notes the row stands at (a whole number at rest, between two while a note slides in), the [slide] still to go, the
 * notes played less that count (0 once it has arrived), and where the slot stands in dp from the card's left, before a
 * shake, which is not the count's: on the newest column while the row fills and on the last once it is full.
 */
internal data class ScaleStaffMotion(val shake: Float, val slide: Float, val count: Float, val slotX: Float)

/** A name pill's name as drawn, for a test ([ScalePillNamesKey]): its size and its width at that size, in dp. */
internal data class ScalePillName(val font: Float, val width: Float)

internal val ScalePillNamesKey = SemanticsPropertyKey<List<ScalePillName>>("ScalePillNames")
private var SemanticsPropertyReceiver.scalePillNames by ScalePillNamesKey

/** What a pill's name has across: the pill less its outline either side and 1 dp of air either side (31 dp). */
private const val PILL_NAME_ROOM = PILL_WIDTH - 2 * ScaleStaffGeometry.PILL_OUTLINE - 2

/** The least a pill's name shrinks to, in dp. */
private const val PILL_NAME_FLOOR = 11f

/** The pill's name's style at [font] dp, its colour given where it is drawn. */
private fun Density.pillStyle(font: Float) = TextStyle(fontSize = font.dp.toSp(), fontWeight = FontWeight.ExtraBold)

/**
 * The size a pill's [name] is drawn at: [ScaleStaffGeometry.PILL_FONT] where it has the room ([PILL_NAME_ROOM]), else lowered by room ÷ width,
 * to [PILL_NAME_FLOOR] at the least (2026-12-17, four more languages: "Sol♯⁴" ran over the pill's dashed outline).
 */
private fun fitPillName(name: AnnotatedString, measurer: TextMeasurer, density: Density): ScalePillName = with(density) {
    fun widthAt(font: Float) = measurer.measure(name, pillStyle(font), maxLines = 1, softWrap = false).size.width.toDp().value
    val full = ScaleStaffGeometry.PILL_FONT
    val whole = widthAt(full)
    if (whole <= PILL_NAME_ROOM) return ScalePillName(full, whole)
    val font = maxOf(PILL_NAME_FLOOR, full * PILL_NAME_ROOM / whole * PILL_FIT_MARGIN)
    ScalePillName(font, widthAt(font))
}

/** A shrunk name a little under the measure, so rounding in the text never costs it its last pixel. */
private const val PILL_FIT_MARGIN = 0.97f

internal val ScaleStaffDrawnKey = SemanticsPropertyKey<ScaleStaffDrawn>("ScaleStaffDrawn")
internal val ScaleStaffMotionKey = SemanticsPropertyKey<ScaleStaffMotion>("ScaleStaffMotion")
private var SemanticsPropertyReceiver.scaleStaffDrawn by ScaleStaffDrawnKey
private var SemanticsPropertyReceiver.scaleStaffMotion by ScaleStaffMotionKey

/**
 * The scales game's compact running staff (spec `2026-12-03-notes-scales-game-design.md`, "What she sees"; the user's pick
 * A of the mockups): the music font's clef and the key signature, the notes she has played as filled heads in their
 * letters' colours with the ink edge (Hear's heads, no stems and no lengths: this game says nothing of rhythm), each with
 * its name in a pill under it, and the next place as Hear's ❓ slot, a pale yellow capsule with a dashed outline. The
 * tonic stands in the slot at the start, and so does a note after its second miss, with its head, its sign and a dashed
 * pill and no ❓. The newest notes stand at the right; once the columns are full ([ScaleStaffGeometry.columns]) each new
 * note slides the row a column to the left and the oldest goes off under the clef's side. Ledger lines run from c1 to
 * c4, and a sign is the round's as if it were one bar (so a natural follows a sharp that has gone off the staff).
 * Everything stands at a size in dp (the lines 16 dp apart at most, since 2026-12-08); the staff keeps its own 10 dp margins, so the card
 * holding it is padded 0.
 *
 * Motion: a miss shakes the slot (6 dp each way, 300 ms, each time the round's misses grow) and a new note slides the row
 * (250 ms). With the phone's "remove animations" ([reduceMotion]) neither moves: the row jumps and the slot stands still.
 * For a screen reader it is one node named by the round's shape, "Your scale" or "Your arpeggio" (since the final review of
 * 2026-12-03; never the notes: nothing to give away, and the dots say how far). The key signature is the turn's scale's
 * (`ScaleNotes.keyFor`), worked out once a turn.
 */
@Composable
internal fun ScaleStaff(scales: ScaleUiState, modifier: Modifier = Modifier) {
    val key = remember(scales.turn) { ScaleNotes.keyFor(scales.turn.scale) }
    ScaleStaff(scales.round, key, modifier, scales.turn.scale.shape)
}

/** [ScaleStaff] for a [round] under a [key] said apart: what the game's own staff draws, and what a test of the staff alone hands it. */
@Composable
internal fun ScaleStaff(round: ScaleState, key: KeySignature, modifier: Modifier = Modifier, shape: Shape = Shape.SCALE) {
    val description = stringResource(staffName(shape))
    val signs = remember(round.notes, key) { Engraver.signsInOneBar(round.notes, key) }
    val places = remember(round.notes) { ScaleStaffGeometry.places(round.notes) }
    val motion = rememberScaleMotion(round, reduceMotion())
    val played = round.played.size
    val colors = FluteTheme.colors
    val measurer = rememberTextMeasurer(cacheSize = TEXT_CACHE)
    val symbols = rememberMusicPaint()
    BoxWithConstraints(modifier) {
        val columns = ScaleStaffGeometry.columns(maxWidth.value, key)
        val firstDp = ScaleStaffGeometry.firstColumnX(maxWidth.value, key)
        val slotDp = ScaleStaffGeometry.slotX(played, columns, firstDp)
        val drawn = ScaleStaffGeometry.drawn(round, key, signs, columns)
        val window = ScaleStaffGeometry.shownPlayed(round.played.size, columns)
        // The older notes beside the window, drawn while the row slides them off (clipped away once the row has arrived).
        val olderFrom = maxOf(0, window.first - ScaleStaffGeometry.OLDER_HEADS)
        val older = (olderFrom until window.first).map { DrawnHead(round.played[it].pitch, signs.getOrNull(it), shown = false) }
        val sprites = older + drawn.heads
        val names = sprites.map { noteText(it.pitch) }
        // Not named density: the canvas below reads its own.
        val screen = LocalDensity.current
        val pillNames = remember(names, screen) { names.map { fitPillName(it, measurer, screen) } }
        Canvas(
            Modifier.fillMaxSize().clearAndSetSemantics {
                contentDescription = description
                scaleStaffDrawn = drawn
                scalePillNames = pillNames
                val count = motion.count()
                scaleStaffMotion = ScaleStaffMotion(motion.shake(), played - count, count, slotDp)
            },
        ) {
            val d = density
            fun px(dp: Float) = dp * d
            val frame = ScaleStaffGeometry.frame(size.height / d, places)
            val gap = frame.lineGap
            val gapPx = px(gap)
            val line = px(ScaleStaffGeometry.LINE_WIDTH)
            val headEm = ScaleStaffGeometry.glyphEm(gapPx)
            val ledgerHalf = px(ScaleStaffGeometry.ledgerHalf(gap))
            fun yOf(place: Int) = px(frame.yOf(place))

            // The staff's five lines, between the margins, then the clef (solid ink, as the mockup drew it: no note passes over
            // it on this staff, so Hear's reason for a faint one does not hold) and the key signature.
            drawStaffLines(colors.text, px(MARGIN), size.width - px(MARGIN), line, ::yOf)
            drawMusicSymbolPath(
                symbols, MusicSymbols.G_CLEF, px(ScaleStaffGeometry.clefX(gap)), yOf(StaffNotes.G_LINE),
                headEm,
                colors.text,
            )
            drawn.keySigns.forEachIndexed { index, placed ->
                drawMusicSymbol(
                    symbols, MusicSymbols.of(placed.sign), px(ScaleStaffGeometry.keySignX(gap, index)), yOf(placed.place), headEm,
                    colors.text, GlyphAlign.CENTER,
                )
            }

            // Where the row stands now, at the count it is drawn at, and the slot, on the newest column, with its shake.
            val count = motion.count()
            val slotX = px(slotDp + motion.shake())

            // A head with its ledger lines and its sign, and the name pill under its column, which is clipped at [namesFrom] on the left.
            fun note(sprite: DrawnHead, name: AnnotatedString, font: Float, centreX: Float, namesFrom: Float) {
                val y = yOf(sprite.pitch.place)
                drawLedgerLines(colors.text, sprite.pitch.place, centreX, ledgerHalf, width = line, yOf = ::yOf)
                sprite.sign?.let { sign ->
                    drawMusicSymbol(
                        symbols, MusicSymbols.of(sign), centreX + px(ScaleStaffGeometry.signOffset(sign, gap)), y, headEm, colors.text, GlyphAlign.CENTER,
                    )
                }
                drawMusicSymbol(
                    symbols, MusicSymbols.NOTE_BLACK, centreX, y, headEm, noteColor(sprite.pitch), GlyphAlign.CENTER,
                    edge = colors.outline, edgeWidth = px(ScaleStaffGeometry.headEdge(gap)),
                )
                // Her own note: the letter's colour filled. The note the slot gives: a dashed outline in the colour, the card's fill.
                clipRect(left = namesFrom) {
                    val pill = Offset(centreX - px(PILL_WIDTH) / 2, px(frame.pillsTop))
                    val pillSize = Size(px(PILL_WIDTH), px(PILL_HEIGHT))
                    val corner = CornerRadius(NamePill.corner(pillSize.height))
                    if (sprite.shown) {
                        val half = px(ScaleStaffGeometry.PILL_OUTLINE) / 2
                        drawRoundRect(colors.card, pill, pillSize, corner)
                        drawRoundRect(
                            noteColor(sprite.pitch), pill + Offset(half, half), Size(pillSize.width - 2 * half, pillSize.height - 2 * half),
                            CornerRadius(NamePill.corner(pillSize.height) - half),
                            style = Stroke(
                                px(ScaleStaffGeometry.PILL_OUTLINE),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(px(ScaleStaffGeometry.PILL_DASH_ON), px(ScaleStaffGeometry.PILL_DASH_OFF))),
                            ),
                        )
                    } else {
                        drawRoundRect(noteColor(sprite.pitch), pill, pillSize, corner)
                    }
                    val text = measurer.measure(
                        name,
                        pillStyle(font).copy(color = if (sprite.shown) colors.text else InkOnFill),
                        maxLines = 1,
                        softWrap = false,
                    )
                    drawText(text, topLeft = Offset(centreX - text.size.width / 2f, pill.y + (pillSize.height - text.size.height) / 2f))
                }
            }

            // The slot, Hear's: a pale yellow capsule with a dashed ink outline, the ❓ in it or the note it gives.
            if (!round.roundOver) {
                val half = px(ScaleStaffGeometry.slotHalfWidth(gap))
                val topLeft = Offset(slotX - half, px(frame.slotTop))
                val slot = Size(half * 2, px(frame.slotBottom - frame.slotTop))
                drawSlot(
                    topLeft, slot, Sun.copy(alpha = SLOT_FILL_ALPHA), colors.text,
                    Stroke(
                        px(ScaleStaffGeometry.SLOT_STROKE),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(px(SLOT_DASH_ON.toFloat()), px(SLOT_DASH_OFF.toFloat()))),
                    ),
                )
                if (drawn.slotAsks) {
                    val question = measurer.measure(QUESTION_EMOJI, TextStyle(fontSize = px(ScaleStaffGeometry.QUESTION_SIZE).toSp()))
                    drawTextCentred(question, Offset(slotX, topLeft.y + slot.height / 2))
                }
            }
            // The notes she has played: clipped at the key signature's side, so the oldest slides off and never over the clef; the heads,
            // signs and ledger lines just right of where the ledger line of the column gone off ends (a first column's sign stands whole). The names are
            // clipped at their column's edge, narrower than that: a sign hangs over the column before, but the pill of a column gone off
            // the left is not seen.
            val namesFrom = px(ScaleStaffGeometry.pillsClipLeft(firstDp))
            clipRect(left = px(ScaleStaffGeometry.clipLeft(firstDp, gap))) {
                sprites.forEachIndexed { index, sprite ->
                    if (!sprite.shown) {
                        note(sprite, names[index], pillNames[index].font, px(ScaleStaffGeometry.headX(olderFrom + index, count, columns, firstDp)), namesFrom)
                    }
                }
            }
            // The note the slot gives stands whole, shaken or not: its name is not clipped.
            sprites.lastOrNull()?.takeIf { it.shown }?.let { note(it, names.last(), pillNames.last().font, slotX, namesFrom = 0f) }
        }
    }
}

/** The motion of [round]'s staff: each value read where it is used, in the picture and in a test's read of the semantics. */
private class ScaleMotion(
    val shake: () -> Float,
    /** The count of notes the row is drawn at: the notes played, or between two numbers while a note slides in. */
    val count: () -> Float,
)

/**
 * The motion of [round]'s staff. One value moves the row, the count of notes it is drawn at, and each note played retargets
 * it ([SLIDE_MS]) from wherever it stands, so a second note inside the first one's slide goes on from there and never
 * jumps the row back. Two notes at once, a round that began again and [reduce] (the phone's "remove animations") put it
 * where the notes are ([ScaleStaffGeometry.drawnCount]). A miss shakes the slot ([SHAKE_MS]) each time the round's
 * [ScaleState.missCount] grows, never for the count a round comes up with; [reduce] leaves it out. Until the effect that
 * starts a slide has run, the row reads as where it was, so it never shows its end position for a frame first.
 */
@Composable
private fun rememberScaleMotion(round: ScaleState, reduce: Boolean): ScaleMotion {
    val played = round.played.size
    var seen by remember { mutableIntStateOf(played) }
    val position = remember { Animatable(played.toFloat()) }
    val shake = remember { Animatable(0f) }
    var shaken by remember { mutableIntStateOf(round.missCount) }
    LaunchedEffect(played, reduce) {
        val step = played - seen
        seen = played
        if (reduce || step !in 0..1) {
            position.snapTo(played.toFloat())
        } else {
            position.animateTo(played.toFloat(), tween(SLIDE_MS, easing = FastOutSlowInEasing))
        }
    }
    LaunchedEffect(round.missCount, reduce) {
        val misses = round.missCount
        val shakes = misses > shaken && !reduce
        shaken = misses
        if (shakes) {
            shake.snapTo(0f)
            shake.animateTo(
                0f,
                keyframes {
                    durationMillis = SHAKE_MS
                    -SHAKE_DP at 40
                    SHAKE_DP at 110
                    -SHAKE_DP * 2 / 3 at 180
                    SHAKE_DP / 3 at 240
                },
            )
        }
    }
    return ScaleMotion(
        shake = { shake.value },
        count = { ScaleStaffGeometry.drawnCount(played, seen, position.value, reduce) },
    )
}

/** How many text layouts the staff keeps: a row of names, the ❓ and a slide's every frame, where the default of eight re-laid them. */
private const val TEXT_CACHE = 24

/** What a screen reader calls the staff of a round of [shape]: an arpeggio's (the sevenths are one too), or a scale's. */
@StringRes
private fun staffName(shape: Shape): Int = when (shape) {
    Shape.ARPEGGIO, Shape.DOMINANT_SEVENTH, Shape.DIMINISHED_SEVENTH -> R.string.scale_staff_arpeggio
    Shape.SCALE, Shape.CHROMATIC -> R.string.scale_staff
}
