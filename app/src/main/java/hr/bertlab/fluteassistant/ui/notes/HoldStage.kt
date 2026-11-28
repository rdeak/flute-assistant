// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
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
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.notes.HoldPhase
import hr.bertlab.fluteassistant.domain.notes.HoldRules
import hr.bertlab.fluteassistant.domain.notes.HoldState
import hr.bertlab.fluteassistant.ui.common.NoteBubble
import hr.bertlab.fluteassistant.ui.common.asTextSize
import hr.bertlab.fluteassistant.ui.common.noteColor
import hr.bertlab.fluteassistant.ui.common.noteLabel
import hr.bertlab.fluteassistant.ui.common.noteText
import hr.bertlab.fluteassistant.ui.common.reduceMotion
import hr.bertlab.fluteassistant.ui.theme.FluteTheme
import hr.bertlab.fluteassistant.ui.theme.InkOnFill
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * What [HoldStage] draws now, after its motion; a test reads it ([BalloonDrawnKey]). [beats]: the balloon's size, in
 * beats. [rise]: 0 on its peg, 1 gone up out of the card. [turn]: the wobble of a drop, in degrees. [shake]: the tremble
 * of a pushed note, in dp. [sparkles]: the two ✨ of a balloon let go. [lit]: the rings lit in the note's colour.
 */
internal data class BalloonDrawn(val beats: Float, val rise: Float, val turn: Float, val shake: Float, val sparkles: Boolean, val lit: Int)

internal val BalloonDrawnKey = SemanticsPropertyKey<BalloonDrawn>("BalloonDrawn")
private var SemanticsPropertyReceiver.balloonDrawn by BalloonDrawnKey

/**
 * Hold's card (spec "The screen, upright"), from its foot up: the peg; a dashed ring for each beat the balloon asks, the
 * last in ink, the size to fill; the rings she filled in the note's colour; the balloon in [noteColor] with an ink
 * outline and its name, growing with it; and the tuner's bubble for another note heard, beside it. The whole picture at
 * [scale] ([HoldGeometry]).
 *
 * Motion: while it grows the size follows the round, eased between frames so it does not step; let go, it rises out of
 * the card over the let-go with two ✨; dropped, it shrinks to small with a wobble; pushed, it trembles. With the
 * phone's "remove animations" ([reduceMotion]) the size still follows the state, and the rest jumps or is left out.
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
    val colors = FluteTheme.colors
    Canvas(
        modifier.clearAndSetSemantics {
            contentDescription = description
            balloonDrawn = drawn
        },
    ) {
        val look = BalloonLook(noteColor(round.midi), colors.outline, colors.text, colors.border)
        drawPeg(look)
        drawRings(round.beats, drawn.lit, scale, look)
        if (drawn.rise < 1f) drawBalloon(drawn, scale, name, measurer, look)
        if (drawn.sparkles) drawSparkles(round.beats, scale, measurer)
    }
}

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
    val rise: () -> Float,
    val turn: () -> Float,
    val shake: () -> Float,
    val sparkles: () -> Boolean,
    val lit: Int,
) {
    fun drawn() = BalloonDrawn(beats(), rise(), turn(), shake(), sparkles(), lit)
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
    val flying = round.phase == HoldPhase.FLOWN
    val rise = remember { Animatable(0f) }
    LaunchedEffect(flying, round.flights.size, reduce) {
        when {
            !flying -> rise.snapTo(0f)
            reduce -> rise.snapTo(1f)
            else -> {
                rise.snapTo(0f)
                rise.animateTo(1f, tween(LET_GO_MS, easing = RiseEasing))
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
        rise = { rise.value },
        turn = { turn.value },
        shake = { tremble?.value ?: 0f },
        sparkles = { flying && !reduce && rise.value < SPARKLES_UNTIL },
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
private const val SPARKLES_UNTIL = 0.9f

/** Slow off the peg, then away: the mockups' cubic-bezier(.5, 0, .9, .6). */
private val RiseEasing = CubicBezierEasing(0.5f, 0f, 0.9f, 0.6f)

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

/** The balloon at its size now, risen, turned and trembling as [drawn] says, with its name growing with it. */
private fun DrawScope.drawBalloon(drawn: BalloonDrawn, scale: Float, name: androidx.compose.ui.text.AnnotatedString, measurer: TextMeasurer, look: BalloonLook) {
    val k = knot()
    val (rxDp, ryDp) = HoldGeometry.radii(drawn.beats.toDouble()).let { (x, y) -> x * scale to y * scale }
    val rx = rxDp.dp.toPx()
    val ry = ryDp.dp.toPx()
    val up = drawn.rise * (k.y + 2 * HoldGeometry.RY_FULL.dp.toPx() * scale + 60.dp.toPx())
    translate(left = drawn.shake.dp.toPx(), top = -up) {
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
            val font = 28f * (1f + 0.22f * drawn.beats) * max(0.9f, scale)
            val text = measurer.measure(name, TextStyle(color = InkOnFill, fontSize = font.dp.toSp(), fontWeight = FontWeight.Bold))
            drawText(text, topLeft = Offset(k.x - text.size.width / 2f, k.y - ry - text.size.height / 2f))
        }
    }
}

/** Two ✨ by the full ring's top as the balloon is let go. */
private fun DrawScope.drawSparkles(beats: Int, scale: Float, measurer: TextMeasurer) {
    val k = knot()
    val (rx, ry) = HoldGeometry.radii(beats.toDouble()).let { (x, y) -> (x * scale).dp.toPx() to (y * scale).dp.toPx() }
    val top = k.y - 2 * ry
    val big = measurer.measure("✨", TextStyle(fontSize = 26.dp.toSp()))
    val small = measurer.measure("✨", TextStyle(fontSize = 22.dp.toSp()))
    drawText(big, topLeft = Offset(k.x - rx - big.size.width, top + 4.dp.toPx()))
    drawText(small, topLeft = Offset(k.x + rx + 4.dp.toPx(), (top - small.size.height / 2f).coerceAtLeast(0f).roundToInt().toFloat()))
}
