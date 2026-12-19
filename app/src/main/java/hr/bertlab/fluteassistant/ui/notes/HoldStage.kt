// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.notes.HoldPhase
import hr.bertlab.fluteassistant.domain.notes.HoldRules
import hr.bertlab.fluteassistant.domain.notes.HoldState
import hr.bertlab.fluteassistant.ui.common.NoteBubble
import hr.bertlab.fluteassistant.ui.common.asTextSize
import hr.bertlab.fluteassistant.ui.common.drawTextCentred
import hr.bertlab.fluteassistant.ui.common.noteColor
import hr.bertlab.fluteassistant.ui.common.noteLabel
import hr.bertlab.fluteassistant.ui.common.noteName
import hr.bertlab.fluteassistant.ui.common.noteText
import hr.bertlab.fluteassistant.ui.common.reduceMotion
import hr.bertlab.fluteassistant.ui.theme.FluteTheme
import hr.bertlab.fluteassistant.ui.theme.InkOnFill
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * What [HoldStage] draws now, after its motion; a test reads it ([BalloonDrawnKey]). [beats]: the balloon's size, in
 * beats. [pop]: 0 a balloon on its peg, to [POP_AT] swelling, then popped, its confetti falling until 1. [turn]: the
 * wobble of a drop, in degrees. [shake]: the tremble of a pushed note, in dp. [confetti]: the pop's confetti is drawn.
 * [lit]: the rings lit in the note's colour.
 */
internal data class BalloonDrawn(val beats: Float, val pop: Float, val turn: Float, val shake: Float, val confetti: Boolean, val lit: Int) {
    /** Whether the balloon itself is drawn: until it pops. */
    val whole: Boolean get() = pop < POP_AT
}

internal val BalloonDrawnKey = SemanticsPropertyKey<BalloonDrawn>("BalloonDrawn")
private var SemanticsPropertyReceiver.balloonDrawn by BalloonDrawnKey

/**
 * The balloon's name as drawn, for a test ([BalloonNameKey]): the size it is drawn at ([font]) and the one the balloon's growth gives it
 * ([full]), its [width] at [font], and the body's half width [rx] and half height [ry] before the pop's swell, all in dp.
 */
internal data class BalloonName(val font: Float, val full: Float, val width: Float, val rx: Float, val ry: Float)

internal val BalloonNameKey = SemanticsPropertyKey<BalloonName>("BalloonName")
private var SemanticsPropertyReceiver.balloonName by BalloonNameKey

/**
 * The balloon's name laid out at the size its growth gives it ([text]), the share of that size it is drawn at ([shrunk]: 1 where it
 * fits), and what a test reads of it.
 */
private class FittedName(val text: TextLayoutResult, val shrunk: Float, val drawn: BalloonName)

/**
 * The balloon's [name] [beats] into its breath at [scale]: 28 dp before a breath, 22 % more a beat, at [scale] but never under 0.9 of it,
 * and lowered where it is wider than the body's inside ([HoldGeometry.nameFont]; English and Croatian keep their size).
 *
 * A growing balloon's name has a new size every frame, so it is laid out once a frame (since 2026-12-19): a lowered name is that one
 * layout drawn smaller ([FittedName.shrunk]), where it was laid out a second time at its own size. Its size is the same figure as
 * before, and its width now exactly the room's share [HoldGeometry.nameFont] leaves it. (Guessing the width from one measure, to
 * lay out only at the lowered size, was tried the same day: a guess was up to 8.5 % off the measure, by the rounding of the letters'
 * places.)
 */
private fun fitBalloonName(name: AnnotatedString, beats: Float, scale: Float, measurer: TextMeasurer, density: Density): FittedName =
    with(density) {
        val full = 28f * (1f + 0.22f * beats) * max(0.9f, scale)
        val (rx, ry) = HoldGeometry.radii(beats.toDouble()).let { (x, y) -> x * scale to y * scale }
        val text = measurer.measure(name, TextStyle(color = InkOnFill, fontSize = full.dp.toSp(), fontWeight = FontWeight.Bold))
        val width = text.size.width.toDp().value
        val font = HoldGeometry.nameFont(full, width, rx, ry, HoldGeometry.OUTLINE)
        FittedName(text, font / full, BalloonName(font, full, width * (font / full), rx, ry))
    }

/**
 * Hold's card (spec "The screen, upright"), from its foot up: the peg; a dashed ring for each beat the balloon asks, the
 * last in ink, the size to fill; the rings she filled in the note's colour; the balloon in [noteColor] with an ink
 * outline and its name, growing with it; and the tuner's bubble for another note heard, beside it. The whole picture at
 * [scale] ([HoldGeometry]).
 *
 * Motion: while it grows the size follows the round, eased between frames so it does not step; full, it swells a
 * little and pops, and its confetti, in its colour, bursts out and falls over the let-go (the child's idea at her first
 * test, 2026-11-28: it rose out of the card with two ✨ until then); dropped, it shrinks to small with a wobble and never
 * pops; pushed, it trembles. With the phone's "remove animations" ([reduceMotion]) the size still follows the state, and
 * the rest jumps or is left out: a full balloon is gone at once, with no confetti.
 * For a screen reader it is one node, "Balloon for G4", and the bubble another; no count. The motion is read in the
 * picture alone ([BalloonPicture]) and the bubble's place at layout, so an animation frame redraws the picture and does
 * not compose the stage again (the final review of 2026-11-28).
 */
@Composable
internal fun HoldStage(round: HoldState, scale: Float, modifier: Modifier = Modifier) {
    val motion = rememberBalloonMotion(round, reduceMotion())
    BoxWithConstraints(modifier) {
        BalloonPicture(round, scale, motion, Modifier.fillMaxSize())
        round.heard?.let { heard ->
            val label = noteLabel(heard)
            val width = maxWidth
            val height = maxHeight
            NoteBubble(
                midi = heard,
                size = BubbleSize,
                fontSize = BubbleFont.asTextSize(),
                modifier = Modifier
                    // Beside the balloon at its size now, inside the card.
                    .offset {
                        val (rx, ry) = HoldGeometry.radii(motion.beats().toDouble())
                        val x = min(width / 2 + (rx * scale).dp + BubbleGap, width - BubbleSize)
                        val y = (height - HoldGeometry.KNOT_RISE.dp - (ry * scale).dp - BubbleSize / 2).coerceIn(0.dp, height - BubbleSize)
                        IntOffset(x.roundToPx(), y.roundToPx())
                    }
                    .semantics { contentDescription = label },
            )
        }
    }
}

/** The picture of [HoldStage], its motion read here: it alone composes again as the balloon moves. */
@Composable
private fun BalloonPicture(round: HoldState, scale: Float, motion: BalloonMotion, modifier: Modifier) {
    val drawn = motion.drawn()
    val description = stringResource(R.string.hold_balloon, noteLabel(round.midi))
    val name = noteText(round.midi)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val fitted = remember(name, drawn.beats, scale, density) { fitBalloonName(name, drawn.beats, scale, measurer, density) }
    val colors = FluteTheme.colors
    Canvas(
        modifier.clearAndSetSemantics {
            contentDescription = description
            balloonDrawn = drawn
            balloonName = fitted.drawn
        },
    ) {
        val look = BalloonLook(noteColor(round.midi), colors.outline, colors.text, colors.border)
        drawPeg(look)
        drawRings(round.beats, drawn.lit, scale, look)
        if (drawn.whole) drawBalloon(drawn, scale, fitted, look)
        if (drawn.confetti) drawConfetti(round.beats, drawn.pop, scale, look)
    }
}

/**
 * Hold's balloon standing still, the picture of Hold's tile on the notes tab's grid: [drawBalloon] as the card draws it
 * before a breath (the smallest, [HoldGeometry.RX0] by [HoldGeometry.RY0] at [STILL_SCALE]), in [midi]'s colour with
 * its letter alone, its knot, tie and string, and no peg, rings or motion. The knot stands [HoldGeometry.KNOT_RISE] over
 * the canvas's foot as in the card, and the whole is moved [STILL_DROP] down to stand in the middle of a 100 dp picture.
 * Makes no semantics: the tile hides its picture from a screen reader, and its word names the game.
 */
@Composable
internal fun BalloonStill(midi: Int, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val colors = FluteTheme.colors
    val name = AnnotatedString(noteName(midi))
    val density = LocalDensity.current
    val fitted = remember(name, density) { fitBalloonName(name, 0f, STILL_SCALE, measurer, density) }
    Canvas(modifier) {
        val look = BalloonLook(noteColor(midi), colors.outline, colors.text, colors.border)
        translate(top = STILL_DROP.dp.toPx()) {
            drawBalloon(BalloonDrawn(beats = 0f, pop = 0f, turn = 0f, shake = 0f, confetti = false, lit = 0), STILL_SCALE, fitted, look)
        }
    }
}

/** The still balloon's scale: a body of 42 x 50 dp, as the grid's mockup drew it, and its knot, tie and string under it inside 100 dp. */
private const val STILL_SCALE = 0.8f

/** How far the still balloon is moved down in its picture: its body's top is 4 dp from the top and its string's end 14 from the foot of 100 dp, centred. */
private const val STILL_DROP = 5f

private val BubbleSize = 56.dp
private val BubbleFont = 22.dp
private val BubbleGap = 8.dp

/**
 * The balloon's colours: its [fill] (the note's), the [ink] outline round what is filled, the [line] of the outline to
 * fill, the string and the peg (the words' colour: ink by day, light at night, where ink on the night card all but
 * vanished at Gate 1's render), and the pale [border] of the rings to come.
 */
private class BalloonLook(val fill: Color, val ink: Color, val line: Color, val border: Color)

/** The balloon's motion, each value read where it is used: [drawn] where the picture is composed. */
private class BalloonMotion(
    val beats: () -> Float,
    val pop: () -> Float,
    val turn: () -> Float,
    val shake: () -> Float,
    val confetti: () -> Boolean,
    val lit: Int,
) {
    fun drawn() = BalloonDrawn(beats(), pop(), turn(), shake(), confetti(), lit)
}

/** The motion of [round]'s balloon; [reduce]: the phone's "remove animations". */
@Composable
private fun rememberBalloonMotion(round: HoldState, reduce: Boolean): BalloonMotion {
    val target = when (round.phase) {
        HoldPhase.GROWING -> round.beatsFull
        HoldPhase.FLOWN -> round.beats.toDouble()
        HoldPhase.WAITING, HoldPhase.DROPPED -> 0.0
    }.toFloat()
    val size = remember { Animatable(target) }
    LaunchedEffect(target, round.phase, reduce) {
        when {
            reduce -> size.snapTo(target)
            round.phase == HoldPhase.GROWING -> size.animateTo(target, tween(GROW_EASE_MS, easing = LinearEasing))
            round.phase == HoldPhase.DROPPED -> size.animateTo(target, tween(DROP_MS, easing = FastOutSlowInEasing))
            else -> size.snapTo(target)
        }
    }
    val full = round.phase == HoldPhase.FLOWN
    val pop = remember { Animatable(0f) }
    LaunchedEffect(full, round.flights.size, reduce) {
        when {
            !full -> pop.snapTo(0f)
            reduce -> pop.snapTo(1f)
            else -> {
                pop.snapTo(0f)
                pop.animateTo(1f, tween(LET_GO_MS, easing = LinearEasing))
            }
        }
    }
    val dropped = round.phase == HoldPhase.DROPPED
    val turn = remember { Animatable(0f) }
    LaunchedEffect(dropped, reduce) {
        turn.snapTo(0f)
        if (dropped && !reduce) {
            turn.animateTo(
                0f,
                keyframes {
                    durationMillis = DROP_MS
                    -9f at 150
                    8f at 350
                    -4f at 550
                },
            )
        }
    }
    val tremble = if (round.pushed && !reduce) {
        rememberInfiniteTransition(label = "tight").animateFloat(
            initialValue = -TREMBLE,
            targetValue = TREMBLE,
            animationSpec = infiniteRepeatable(tween(TREMBLE_MS, easing = LinearEasing), RepeatMode.Reverse),
            label = "tremble",
        )
    } else {
        null
    }
    // After a drop the retry may ask fewer beats than she filled: its own outline stays ink, so the size to fill shows.
    val lit = when (round.phase) {
        HoldPhase.GROWING, HoldPhase.FLOWN -> round.reached
        HoldPhase.WAITING, HoldPhase.DROPPED -> minOf(round.reached, round.beats - 1)
    }
    return BalloonMotion(
        beats = { size.value },
        pop = { pop.value },
        turn = { turn.value },
        shake = { tremble?.value ?: 0f },
        confetti = { full && !reduce && pop.value >= POP_AT && pop.value < 1f },
        lit = lit,
    )
}

private val RULES = HoldRules()
private val LET_GO_MS = RULES.letGoMs.toInt()
private val DROP_MS = RULES.dropMs.toInt()

/** How long the size takes to catch up with a new frame's: a few frames, so it grows smoothly and never lags behind. */
private const val GROW_EASE_MS = 120
private const val TREMBLE = 1.5f
private const val TREMBLE_MS = 45

/** The share of the let-go the full balloon swells for before it pops (about a tenth of a second). */
internal const val POP_AT = 0.1f

/** How much bigger it swells before it pops. */
private const val SWELL = 0.08f

/** The knot's place: the card's middle, [HoldGeometry.KNOT_RISE] over its foot. */
private fun DrawScope.knot(): Offset = Offset(size.width / 2, size.height - HoldGeometry.KNOT_RISE.dp.toPx())

private fun DrawScope.drawPeg(look: BalloonLook) {
    val k = knot()
    drawLine(look.border, Offset(k.x - 20.dp.toPx(), k.y + 35.dp.toPx()), Offset(k.x + 20.dp.toPx(), k.y + 35.dp.toPx()), 4.dp.toPx(), StrokeCap.Round)
    drawCircle(look.line, 4.5.dp.toPx(), Offset(k.x, k.y + 32.dp.toPx()))
}

/** A dashed ring for each of [beats], the last in ink; the first [lit] in the note's colour. */
private fun DrawScope.drawRings(beats: Int, lit: Int, scale: Float, look: BalloonLook) {
    val k = knot()
    for (beat in 1..beats) {
        val (rx, ry) = HoldGeometry.radii(beat.toDouble()).let { (x, y) -> (x * scale).dp.toPx() to (y * scale).dp.toPx() }
        val topLeft = Offset(k.x - rx, k.y - 2 * ry)
        val oval = Size(2 * rx, 2 * ry)
        val style = when {
            beat <= lit -> Stroke(5.dp.toPx())
            beat == beats -> dashed(3f, 9f, 8f)
            else -> dashed(2.5f, 6f, 7f)
        }
        val color = when {
            beat <= lit -> look.fill
            beat == beats -> look.line
            else -> look.border
        }
        drawOval(color, topLeft, oval, style = style)
    }
}

private fun DrawScope.dashed(width: Float, on: Float, off: Float) =
    Stroke(width.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(on.dp.toPx(), off.dp.toPx())))

/** The balloon at its size now, swelling, turned and trembling as [drawn] says, with its [name] ([fitBalloonName]) growing with it. */
private fun DrawScope.drawBalloon(drawn: BalloonDrawn, scale: Float, name: FittedName, look: BalloonLook) {
    val k = knot()
    val swell = 1f + SWELL * (drawn.pop / POP_AT).coerceIn(0f, 1f)
    val (rxDp, ryDp) = HoldGeometry.radii(drawn.beats.toDouble()).let { (x, y) -> x * scale * swell to y * scale * swell }
    val rx = rxDp.dp.toPx()
    val ry = ryDp.dp.toPx()
    translate(left = drawn.shake.dp.toPx()) {
        rotate(drawn.turn, pivot = k) {
            val string = Path().apply {
                moveTo(k.x, k.y + 10.dp.toPx())
                relativeQuadraticTo(6.dp.toPx(), 6.dp.toPx(), 0f, 11.dp.toPx())
                relativeQuadraticTo(-6.dp.toPx(), 6.dp.toPx(), 0f, 11.dp.toPx())
            }
            drawPath(string, look.line, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
            val tie = Path().apply {
                moveTo(k.x, k.y - 2.dp.toPx())
                lineTo(k.x - 6.dp.toPx(), k.y + 10.dp.toPx())
                lineTo(k.x + 6.dp.toPx(), k.y + 10.dp.toPx())
                close()
            }
            drawPath(tie, look.fill)
            drawPath(tie, look.ink, style = Stroke(3.dp.toPx(), join = StrokeJoin.Round))
            val body = Offset(k.x - rx, k.y - 2 * ry)
            drawOval(look.fill, body, Size(2 * rx, 2 * ry))
            drawOval(look.ink, body, Size(2 * rx, 2 * ry), style = Stroke(3.dp.toPx()))
            // The shine, up and left.
            val shine = Offset(k.x - rx * 0.42f, k.y - ry * 1.42f)
            rotate(24f, pivot = shine) {
                drawOval(Color.White.copy(alpha = 0.55f), Offset(shine.x - rx * 0.17f, shine.y - ry * 0.24f), Size(rx * 0.34f, ry * 0.48f))
            }
            val middle = Offset(k.x, k.y - ry)
            if (name.shrunk == 1f) drawTextCentred(name.text, middle) else scale(name.shrunk, pivot = middle) { drawTextCentred(name.text, middle) }
        }
    }
}

/**
 * The pop of a full balloon of [beats], [pop] of the way through the let-go: a few ink strokes flash out round it, and
 * its confetti, in its colour, a paler tint and a few in ink, bursts out from its skin, falls a little and fades.
 */
private fun DrawScope.drawConfetti(beats: Int, pop: Float, scale: Float, look: BalloonLook) {
    val k = knot()
    val (rx, ry) = HoldGeometry.radii(beats.toDouble()).let { (x, y) -> (x * scale).dp.toPx() to (y * scale).dp.toPx() }
    val middle = Offset(k.x, k.y - ry)
    val t = ((pop - POP_AT) / (1f - POP_AT)).coerceIn(0f, 1f)
    if (t < FLASH_UNTIL) {
        val flash = 1f - t / FLASH_UNTIL
        for (i in 0 until FLASH_STROKES) {
            val a = (i * 2 * PI / FLASH_STROKES + PI / FLASH_STROKES).toFloat()
            val from = 1.08f + 0.25f * t / FLASH_UNTIL
            val to = from + 0.22f
            drawLine(
                look.line.copy(alpha = flash),
                Offset(middle.x + cos(a) * rx * from, middle.y + sin(a) * ry * from),
                Offset(middle.x + cos(a) * rx * to, middle.y + sin(a) * ry * to),
                4.dp.toPx(),
                StrokeCap.Round,
            )
        }
    }
    val out = 1f - (1f - t) * (1f - t) // fast out, then slowing
    val fall = FALL.dp.toPx() * scale * t * t
    val alpha = ((1f - t) / (1f - FADE_FROM)).coerceIn(0f, 1f)
    val pale = lerp(look.fill, Color.White, 0.45f)
    val piece = Size(PIECE_W.dp.toPx() * max(0.8f, scale), PIECE_H.dp.toPx() * max(0.8f, scale))
    CONFETTI.forEachIndexed { i, (angle, reach) ->
        val a = Math.toRadians(angle.toDouble()).toFloat()
        val r = SKIN + (reach - SKIN) * out
        val centre = Offset(middle.x + cos(a) * rx * r, middle.y + sin(a) * ry * r + fall)
        val color = when (i % 4) {
            3 -> look.line
            1 -> pale
            else -> look.fill
        }
        rotate(angle + SPIN * t * (if (i % 2 == 0) 1 else -1), pivot = centre) {
            drawRoundRect(
                color.copy(alpha = alpha),
                Offset(centre.x - piece.width / 2, centre.y - piece.height / 2),
                piece,
                CornerRadius(1.5.dp.toPx()),
            )
        }
    }
}

/** Each piece's direction from the balloon's middle, in degrees, and how far it flies in its radii. */
private val CONFETTI = listOf(
    -90f to 1.7f, -72f to 1.35f, -54f to 1.8f, -36f to 1.45f, -18f to 1.75f, 0f to 1.4f, 18f to 1.7f, 36f to 1.35f,
    54f to 1.6f, 72f to 1.3f, 90f to 1.15f, 108f to 1.3f, 126f to 1.6f, 144f to 1.35f, 162f to 1.7f, 180f to 1.4f,
    198f to 1.75f, 216f to 1.45f, 234f to 1.8f, 252f to 1.35f,
)

/** Where the confetti starts, in the balloon's radii: at its skin, where it bursts. */
private const val SKIN = 0.85f

/** The confetti's size, in dp at scale 1, how far it falls over the let-go, and how far it spins, in degrees. */
private const val PIECE_W = 16f
private const val PIECE_H = 8f
private const val FALL = 90f
private const val SPIN = 260f

/** The pop's ink strokes: how many, and the share of the burst they last. */
private const val FLASH_STROKES = 8
private const val FLASH_UNTIL = 0.3f

/** The share of the burst after which the confetti fades. */
private const val FADE_FROM = 0.6f
