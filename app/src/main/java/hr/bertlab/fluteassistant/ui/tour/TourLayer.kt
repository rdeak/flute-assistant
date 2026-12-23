// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.tour

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.compose.rememberNavigationEventDispatcherOwner
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.domain.tour.Tour
import hr.bertlab.fluteassistant.domain.tour.TourStop
import hr.bertlab.fluteassistant.ui.common.AnnouncedLine
import hr.bertlab.fluteassistant.ui.common.AppIcons
import hr.bertlab.fluteassistant.ui.common.AppLogo
import hr.bertlab.fluteassistant.ui.common.ChunkyButton
import hr.bertlab.fluteassistant.ui.common.Emoji
import hr.bertlab.fluteassistant.ui.common.HelpYellow
import hr.bertlab.fluteassistant.ui.common.LocalTourTargets
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import hr.bertlab.fluteassistant.ui.common.TourTargets
import hr.bertlab.fluteassistant.ui.common.asTextSize
import hr.bertlab.fluteassistant.ui.common.reduceMotion
import hr.bertlab.fluteassistant.ui.common.shrinkToWholeWords
import hr.bertlab.fluteassistant.ui.theme.InkOnFill
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** The way a tour was left before its last stop. */
enum class TourExit { X, BACK }

internal const val TOUR_TAG = "tour"
internal const val TOUR_LIT_TAG = "tour_lit"
internal const val TOUR_ROBOT_TAG = "tour_robot"
internal const val TOUR_SAY_TAG = "tour_say"
internal const val TOUR_LINE_TAG = "tour_line"

/**
 * The app's frame ([frame]) with the tour over it while one stands ([tour]; since 2026-12-23, spec
 * `2026-12-22-onboarding-tour-design.md`). The frame has one call site, so a tour that comes or goes disposes nothing in it. Under
 * a tour it is silent to a screen reader, as a screen under a `BottomDrawer` is, and only the light in the dark layer lets a
 * finger through to it ([TourLayer]). Its own ways back (a stop, writing's) are off with it: the last one added is asked first,
 * and the writing screen opens under a tour that already stands.
 *
 * What the stops do is the caller's: [onTap], a tap the tour took itself; [onReader], a screen reader's press of the lit part;
 * [onQuickTap], a tap where a hold is asked for; [onClose], ✕ or the phone's Back.
 */
@Composable
internal fun TourStage(
    tour: Tour?,
    sideways: Boolean,
    onTap: (TourStop) -> Unit,
    onReader: (TourStop) -> Unit,
    onQuickTap: () -> Unit,
    onClose: (TourExit) -> Unit,
    frame: @Composable () -> Unit,
) {
    val targets = remember { TourTargets() }
    val stop = tour?.stop
    SideEffect { targets.lit = stop?.target }
    val quick by rememberUpdatedState(onQuickTap)
    val frameBack = rememberNavigationEventDispatcherOwner(enabled = tour == null)
    CompositionLocalProvider(LocalTourTargets provides targets) {
        Box(
            Modifier
                .fillMaxSize()
                .then(if (stop == TourStop.CHOOSE) Modifier.quickTaps(targets) { quick() } else Modifier),
        ) {
            Box(if (stop != null) Modifier.fillMaxSize().clearAndSetSemantics { } else Modifier.fillMaxSize()) {
                CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides frameBack, content = frame)
            }
            // A tour just over takes the touches a moment longer: a child's quick second tap opened what the light had been on.
            var guarded by remember { mutableStateOf(false) }
            LaunchedEffect(stop == null) {
                if (stop == null && guarded) delay(OVER_MS)
                guarded = stop != null
            }
            if (stop == null && guarded) Box(Modifier.fillMaxSize().pointerInput(Unit) { takeAll() })
            if (stop != null) TourLayer(stop, targets, sideways, onTap, { if (!targets.press(it.target)) onReader(it) }, onClose)
        }
    }
}

/** Takes every touch and does nothing with it. */
private suspend fun PointerInputScope.takeAll() =
    awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } }

/** Tells a quick tap in the light, seen before the screen sees it and never taken from it. */
private fun Modifier.quickTaps(targets: TourTargets, onQuickTap: () -> Unit): Modifier = pointerInput(targets) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val inLight = targets.lit?.let(targets::boundsOf)?.contains(down.position) == true
        while (true) {
            val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
            if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) break
            if (!change.pressed) {
                if (inLight && change.uptimeMillis - down.uptimeMillis < viewConfiguration.longPressTimeoutMillis) onQuickTap()
                break
            }
        }
    }
}

/**
 * The dark layer over the whole app with one opening round the lit part, the yellow ring, the hand, the robot with its bubble
 * and the ✕. Touches: four boxes round the opening take them and do nothing, so the lit control under it gets the child's
 * finger itself (one box with a hole would not do: a touch that hits a box reaches nothing under it, wherever the box is
 * see-through). A stop whose tap the tour takes itself has a box in the opening too ([takesTap]). At the robot
 * ([TourStop.HELP]) the whole window is that box.
 */
@Composable
private fun TourLayer(
    stop: TourStop,
    targets: TourTargets,
    sideways: Boolean,
    onTap: (TourStop) -> Unit,
    onReader: (TourStop) -> Unit,
    onClose: (TourExit) -> Unit,
) {
    val help = stop == TourStop.HELP
    val line = stringResource(stop.wordRes(sideways))
    // The robot's bubble stays for a moment whatever is tapped: a quick second tap on the ✕ or the tabs sent it away unread.
    var held by remember(stop) { mutableStateOf(help) }
    LaunchedEffect(stop) {
        delay(HELP_LEAST_MS)
        held = false
    }
    val tap by rememberUpdatedState { if (!held) onTap(stop) }
    val read by rememberUpdatedState { if (stop.shownOnly) onTap(stop) else onReader(stop) }
    BackHandler { onClose(TourExit.BACK) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    var safe by remember { mutableStateOf<Rect?>(null) }
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .testTag(TOUR_TAG)
            .semantics { isTraversalGroup = true }
            .onGloballyPositioned { origin = it.boundsInRoot().topLeft },
    ) {
        val density = LocalDensity.current
        val width = constraints.maxWidth.toFloat()
        val height = constraints.maxHeight.toFloat()
        val air = with(density) { (if (help) TourGeometry.LOGO_AIR else TourGeometry.LIT_AIR).dp.toPx() }
        val ringRoom = with(density) { TourGeometry.RING.dp.toPx() }
        // In this layer's pixels, its ring inside the window.
        val lit = targets.boundsOf(stop.target)?.translate(-origin.x, -origin.y)?.inflate(air)?.intersect(Rect(0f, 0f, width, height).deflate(ringRoom))
            ?.takeUnless { it.isEmpty }
        val blocks = Modifier.pointerInput(Unit) { takeAll() }
        val takes = Modifier.pointerInput(Unit) { detectTapGestures { tap() } }
        when {
            help -> Box(Modifier.fillMaxSize().then(takes))
            lit == null -> Box(Modifier.fillMaxSize().then(blocks))
            else -> {
                Box(Modifier.at(Rect(0f, 0f, width, lit.top)).then(blocks))
                Box(Modifier.at(Rect(0f, lit.bottom, width, height)).then(blocks))
                Box(Modifier.at(Rect(0f, lit.top, lit.left, lit.bottom)).then(blocks))
                Box(Modifier.at(Rect(lit.right, lit.top, width, lit.bottom)).then(blocks))
            }
        }
        val corner = with(density) { (if (help) TourGeometry.LOGO_CORNER else TourGeometry.CORNER).dp.toPx() }
        Canvas(Modifier.fillMaxSize()) {
            val hole = lit?.let { RoundRect(it, CornerRadius(minOf(corner, it.height / 2))) }
            val dark = Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(Rect(Offset.Zero, size))
                hole?.let(::addRoundRect)
            }
            drawPath(dark, Dark, alpha = DARK_ALPHA)
            if (hole != null) {
                val ring = TourGeometry.RING.dp.toPx()
                val round = Rect(hole.left, hole.top, hole.right, hole.bottom).inflate(ring / 2)
                drawRoundRect(HelpYellow, round.topLeft, round.size, CornerRadius(hole.topLeftCornerRadius.x + ring / 2), Stroke(ring))
            }
        }
        // The lit part to a finger, where the tour takes the tap, and to a screen reader, where there is something to do.
        if (lit != null && stop.hand != TourHand.NONE || help) {
            Box(
                Modifier
                    .at(lit ?: Rect(0f, 0f, width, height))
                    .testTag(TOUR_LIT_TAG)
                    .semantics {
                        contentDescription = line
                        role = Role.Button
                        onClick { read(); true }
                    }
                    .then(if (stop.takesTap && !help) takes else Modifier),
            )
        }
        if (lit != null) Hand(stop.hand, lit)
        // What stands clear of the phone's own bars.
        Box(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .onGloballyPositioned { safe = it.boundsInRoot().translate(-origin.x, -origin.y) },
        ) {
            safe?.let { inner ->
                val window = with(density) { Size(inner.width.toDp().value, inner.height.toDp().value) }
                val part = lit?.let { it.deflate(air).translate(-inner.left, -inner.top).toDp(density.density) }
                Say(stop, line, part, window)
            }
            if (!help) {
                val key = safe?.let { inner ->
                    val part = lit?.deflate(air)?.translate(-inner.left, -inner.top)?.toDp(density.density)
                    TourGeometry.closeKey(Size(inner.width / density.density, inner.height / density.density), part)
                }
                ChunkyButton(
                    onClick = { onClose(TourExit.X) },
                    color = Color.White,
                    modifier = Modifier
                        .align(if (key != null) Alignment.TopStart else Alignment.TopEnd)
                        .then(if (key != null) Modifier.offset(key.left.dp, key.top.dp) else Modifier.padding(top = TourGeometry.CLOSE_TOP.dp, end = TourGeometry.MARGIN.dp))
                        .size(TourGeometry.CLOSE.dp),
                ) {
                    Icon(AppIcons.Close, stringResource(R.string.tour_close), Modifier.size(28.dp), tint = InkOnFill)
                }
            }
        }
    }
}

/** The tour takes the tap in the light itself: where it only shows, and on the lines, where a tap anywhere in the light opens writing. */
private val TourStop.takesTap: Boolean get() = shownOnly || this == TourStop.CHANGE

/**
 * The robot and its line, in the room beside [lit] ([TourGeometry.room]), the two in dp in the [window] less the phone's bars.
 * With nothing lit yet they stand in the middle. At [TourStop.HELP] the bubble alone, its tip up to the robot in the corner.
 */
@Composable
private fun Say(stop: TourStop, line: String, lit: Rect?, window: Size) {
    val help = stop == TourStop.HELP
    val room = lit?.let { TourGeometry.room(TourGeometry.withHand(stop.hand, it, window), window) }
    val rect = room?.rect ?: Rect(TourGeometry.MARGIN, 0f, window.width - TourGeometry.MARGIN, window.height)
    val compact = room?.compact == true
    val stacked = rect.width < TourGeometry.ROW_LEAST
    val alignment = when (room?.side) {
        TourSide.OVER -> Alignment.BottomStart
        TourSide.UNDER -> Alignment.TopStart
        TourSide.BESIDE -> if (rect.left >= lit.right) Alignment.CenterStart else Alignment.CenterEnd
        null -> Alignment.Center
    }
    Box(Modifier.offset(rect.left.dp, rect.top.dp).size(rect.width.dp, rect.height.dp), contentAlignment = alignment) {
        val middle = lit?.let { it.center.x - rect.left }
        val place = Modifier
            .then(
                when {
                    middle == null || room?.side == TourSide.BESIDE -> Modifier
                    help -> Modifier.padding(start = (lit.left - rect.left).coerceAtLeast(0f).dp)
                    else -> Modifier.middleAt(middle.dp)
                },
            )
            .testTag(TOUR_SAY_TAG)
        // One call whose words change from stop to stop, so a screen reader is told each.
        val bubble: @Composable () -> Unit = {
            AnnouncedLine(line, sayOnArrival = true) { hidden -> Bubble(line, tip = (middle ?: 0f).dp.takeIf { help }, lines = if (stacked) 4 else if (compact) 1 else 2, side = if (stacked) 8.dp else 16.dp, modifier = hidden) }
        }
        when {
            help -> Box(place) { bubble() }
            stacked -> Column(place, Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
                Robot()
                bubble()
            }
            else -> Row(place, Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                Robot(if (compact) 50.dp else 64.dp)
                bubble()
            }
        }
    }
}

@Composable
private fun Robot(size: Dp = 64.dp) {
    val shape = RoundedCornerShape(size * 0.27f)
    AppLogo(contentDescription = null, Modifier.testTag(TOUR_ROBOT_TAG).size(size).clip(shape).border(OutlineWidth, InkOnFill, shape))
}

/** The white bubble by day and by night, its words in dp so that large text cannot push it out; [side] is the air at its ends, and a [tip] goes up to what it speaks for. */
@Composable
private fun Bubble(line: String, tip: Dp?, lines: Int, side: Dp, modifier: Modifier) {
    val shape = RoundedCornerShape(22.dp)
    Box(
        Modifier
            .padding(bottom = BubbleDepth)
            .drawBehind {
                drawRoundRect(InkOnFill, Offset(0f, BubbleDepth.toPx()), size, CornerRadius(22.dp.toPx()))
                if (tip != null) {
                    val half = 11.dp.toPx()
                    val x = tip.toPx().coerceIn(half * 3, size.width - half * 3)
                    val up = Path().apply {
                        moveTo(x - half, half)
                        lineTo(x, -half)
                        lineTo(x + half, half)
                    }
                    drawPath(up, Color.White)
                    drawPath(up, InkOnFill, style = Stroke(OutlineWidth.toPx()))
                }
            }
            .background(Color.White, shape)
            .border(OutlineWidth, InkOnFill, shape),
    ) {
        if (tip != null) {
            // The tip's foot, open to the bubble: the outline does not run between them.
            Canvas(Modifier.matchParentSize()) {
                val half = 11.dp.toPx() - OutlineWidth.toPx()
                val x = tip.toPx().coerceIn(11.dp.toPx() * 3, size.width - 11.dp.toPx() * 3)
                drawRect(Color.White, Offset(x - half, 0f), Size(half * 2, OutlineWidth.toPx() * 1.5f))
            }
        }
        val style = MaterialTheme.typography.titleLarge.copy(color = InkOnFill, lineHeight = 1.2.em, lineBreak = LineBreak.Heading)
        Text(
            text = line,
            style = style,
            maxLines = lines,
            autoSize = shrinkToWholeWords(LineFloor, LineSize.asTextSize()),
            modifier = modifier.testTag(TOUR_LINE_TAG).padding(horizontal = side, vertical = 10.dp).widthIn(max = 340.dp),
        )
    }
}

/** 👆 on the [lit] part: it bobs for a tap and slides for a hold, and stands still where the phone has animations off. */
@Composable
private fun Hand(hand: TourHand, lit: Rect) {
    if (hand == TourHand.NONE) return
    val move = if (reduceMotion()) {
        0f
    } else {
        val moving = rememberInfiniteTransition(label = "hand")
        val ms = if (hand == TourHand.SLIDE) 1400 else 500
        moving.animateFloat(0f, 1f, infiniteRepeatable(tween(ms), if (hand == TourHand.SLIDE) RepeatMode.Restart else RepeatMode.Reverse), label = "hand").value
    }
    val slide = hand == TourHand.SLIDE
    Box(
        Modifier
            .layout { measurable, constraints ->
                val placeable = measurable.measure(Constraints())
                val window = Size(constraints.maxWidth.toDp().value, constraints.maxHeight.toDp().value)
                val at = TourGeometry.hand(hand, lit.toDp(density), window)
                layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(at.left.dp.roundToPx(), at.top.dp.roundToPx()) }
            }
            .graphicsLayer {
                if (slide) translationX = move * SlideLength.toPx() else translationY = -move * 10.dp.toPx()
            },
    ) {
        Emoji("👆", HandSize)
    }
}

/** At [rect], in pixels of the box it is in, and as large. */
private fun Modifier.at(rect: Rect): Modifier = layout { measurable, constraints ->
    val left = rect.left.roundToInt()
    val top = rect.top.roundToInt()
    val width = (rect.right.roundToInt() - left).coerceAtLeast(0)
    val height = (rect.bottom.roundToInt() - top).coerceAtLeast(0)
    val placeable = measurable.measure(Constraints.fixed(width, height))
    layout(width, height) { placeable.place(left, top) }
}

/** Its middle at [x] of the room's width, moved in where that would leave the room. */
private fun Modifier.middleAt(x: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minWidth = 0))
    val left = (x.toPx() - placeable.width / 2f).roundToInt().coerceIn(0, maxOf(0, constraints.maxWidth - placeable.width))
    layout(placeable.width, placeable.height) { placeable.place(left, 0) }
}

private fun Rect.toDp(density: Float): Rect = Rect(left / density, top / density, right / density, bottom / density)

private val Dark = Color(0xFF0B1030)
private const val DARK_ALPHA = 0.72f
private const val HELP_LEAST_MS = 600L

/** How long the touches are taken after a tour is over: past a quick second tap, short of the child's next one. */
internal const val OVER_MS = 400L

private val BubbleDepth = 5.dp
private val LineSize = 22.dp
private val LineFloor = 13.dp
private val HandSize = TourGeometry.HAND.dp
private val SlideLength = 92.dp
