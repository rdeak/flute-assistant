// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.LayerOutsets
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import hr.bertlab.fluteassistant.ui.theme.ActionGo
import hr.bertlab.fluteassistant.ui.theme.ActionStop
import hr.bertlab.fluteassistant.ui.theme.FluteTheme
import hr.bertlab.fluteassistant.ui.theme.InkOnFill
import hr.bertlab.fluteassistant.ui.theme.OnAction

/** Width of the ink outline around everything that can be pressed. */
val OutlineWidth = 3.dp

/** How far a pressed thing sinks onto its shadow. */
internal val PressDepth = 3.dp

/** A raised thing's shadow below it, unless it says its own: a [ChunkyButton]'s, and a key's drawn with [chunky] itself. */
val ChunkyDepth = 4.dp

/** Opacity of something that cannot be pressed right now. */
private const val DISABLED_ALPHA = 0.45f

/**
 * Fades this to [DISABLED_ALPHA] unless [enabled], with the [chunky] shadow [depth] below it. A faded
 * layer is drawn through an offscreen buffer that stops at its bounds, so the buffer is made that
 * much taller; `Modifier.alpha` would cut the shadow off flat along the bottom edge.
 */
internal fun Modifier.fadedUnless(enabled: Boolean, depth: Dp): Modifier =
    if (enabled) {
        this
    } else {
        graphicsLayer {
            alpha = DISABLED_ALPHA
            outsets = LayerOutsets(bottom = depth)
        }
    }

/**
 * The app's one pressable look: a [color] fill in [shape] with a thick [outline] and a solid
 * shadow [depth] below it, in the outline colour. While [pressed] it sinks onto its shadow.
 * Only draws; the caller adds the gesture. The shadow is drawn outside the bounds, so leave
 * [depth] of room below.
 */
fun Modifier.chunky(
    shape: Shape,
    color: Color,
    outline: Color,
    depth: Dp,
    pressed: Boolean = false,
): Modifier = this
    .drawBehind {
        if (depth > 0.dp) {
            val shadow = shape.createOutline(size, layoutDirection, this)
            translate(top = depth.toPx()) { drawOutline(shadow, outline) }
        }
    }
    .graphicsLayer { translationY = if (pressed) minOf(PressDepth, depth).toPx() else 0f }
    .clip(shape)
    .background(color)
    .border(OutlineWidth, outline, shape)

/**
 * A [chunky] button. Plain by default; pass [selected] to make it one option of a group
 * (a radio button or a tab) or [checked] to make it an on/off choice, so assistive
 * technology hears the state. [color] fills it; text on a bright fill is ink, on the plain
 * raised colour it is the theme's text colour. A disabled button fades to [DISABLED_ALPHA].
 */
@Composable
fun ChunkyButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    color: Color = FluteTheme.colors.raised,
    depth: Dp = ChunkyDepth,
    enabled: Boolean = true,
    selected: Boolean? = null,
    checked: Boolean? = null,
    role: Role = when {
        selected != null -> Role.RadioButton
        checked != null -> Role.Checkbox
        else -> Role.Button
    },
    interactionSource: MutableInteractionSource? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val colors = FluteTheme.colors
    val contentColor = if (color == colors.raised || color == colors.card || color == Color.Transparent) colors.text else InkOnFill
    val gesture = when {
        selected != null -> Modifier.selectable(selected, source, indication = null, enabled, role, onClick)
        checked != null -> Modifier.toggleable(checked, source, indication = null, enabled, role) { onClick() }
        else -> Modifier.clickable(source, indication = null, enabled, onClickLabel = null, role, onClick)
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fadedUnless(enabled, depth)
            .chunky(shape, color, colors.outline, depth, pressed && enabled)
            .then(gesture),
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor, content = { content() })
    }
}

/**
 * The big full-width action at the bottom of a screen: a drawn icon and one word, both white,
 * on a deep pill ([ActionGo] for Play, OK, Again and Yes, [ActionStop] for Stop), so the most
 * important button on each screen has the strongest contrast. Two such pills do not fit side by
 * side on a phone with the word beside the icon; [stacked] puts the icon over the word, as the
 * tab bar's buttons stack an emoji over a word, at the same height, the word shrinking a step
 * or two at a narrow width or large text rather than being cut short (the flute's Play and
 * Your turn). Sideways the button is taller than [BigActionHeight] ([height]), and the icon and word
 * grow with it, to read from a music stand. Buttons that stand together on a phone on its side share one [wordSize]
 * ([rememberSharedWordSize], since stage 5 of the flute's redesign): the word that size, centred on up to two balanced lines.
 */
@Composable
fun BigActionButton(
    icon: ImageVector,
    text: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    stacked: Boolean = false,
    height: Dp = BigActionHeight,
    shape: Shape = CircleShape,
    wordSize: TextUnit? = null,
) {
    val tall = height > BigActionHeight
    ChunkyButton(
        onClick = onClick,
        color = color,
        shape = shape,
        depth = BIG_ACTION_DEPTH.dp,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .height(height),
    ) {
        if (stacked) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(IconToWord)) {
                Icon(icon, contentDescription = null, tint = OnAction, modifier = Modifier.size(iconSize(height)))
                if (wordSize != null) {
                    Text(text, style = bigActionWordStyle(wordSize), color = OnAction, maxLines = 2, modifier = Modifier.padding(horizontal = WordSide))
                } else {
                    val wordStyle = MaterialTheme.typography.titleMedium
                    Text(
                        text,
                        style = if (tall) wordStyle.copy(lineHeight = 30.sp) else wordStyle,
                        color = OnAction,
                        maxLines = 1,
                        autoSize = shrinkTo(WordFloor, if (tall) BigActionTallWord else 18.sp),
                        modifier = Modifier.padding(horizontal = WordSide),
                    )
                }
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Icon(icon, contentDescription = null, tint = OnAction, modifier = Modifier.size(32.dp))
                Text(
                    text,
                    style = MaterialTheme.typography.headlineMedium,
                    color = OnAction,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * The height of a [BigActionButton] upright and its shadow's depth; the round summary counts the height in the room
 * it needs, and its tests check it (the flute's sideways geometry counted both under its keys until stage 5 of its
 * redesign, 2026-12-11, when Play left writing on its side).
 */
internal const val BIG_ACTION_HEIGHT = 84f
internal const val BIG_ACTION_DEPTH = 8f
internal val BigActionHeight = BIG_ACTION_HEIGHT.dp

/** A stacked button's word at the most where the button is taller than [BigActionHeight]: its own, and one shared ([rememberSharedWordSize]). */
internal val BigActionTallWord = 26.sp

/**
 * The size the words of stacked big buttons that stand together share (since stage 5 of the flute's redesign, 2026-12-11;
 * the user, of Play and Listen to me on a phone on its side: "this can be probably in two lines so ite has same font
 * size?"): the largest, at most [max], by half a sp, at which every one of [words] stands whole on up to two balanced lines
 * ([bigActionWordStyle], no word split) in the room a stacked [BigActionButton] [width] by [height] gives its word (its
 * width less [WordSide] each side, in whole pixels as the layout rounds them; its height less the icon, the gap and
 * [WordAir]), and never under the words' floor ([WordFloor], a size in dp).
 */
@Composable
internal fun rememberSharedWordSize(words: List<String>, width: Dp, height: Dp, max: TextUnit): TextUnit {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val base = MaterialTheme.typography.titleMedium
    return remember(words, width, height, max, density, base, measurer) {
        val floor = with(density) { WordFloor.toSp() }.value
        // Each of the button's width and its word's paddings is rounded to whole pixels by itself.
        val room = with(density) { Constraints(maxWidth = (width.roundToPx() - WordSide.roundToPx() * 2).coerceAtLeast(0)) }
        val tall = with(density) { (height - iconSize(height) - IconToWord - WordAir).toPx() }
        var size = max.value
        while (size > floor) {
            val style = wordStyle(base, size.sp)
            val fits = words.all { word ->
                val layout = measurer.measure(word, style, maxLines = 2, constraints = room)
                val whole = (0 until layout.lineCount - 1).all { word[layout.getLineEnd(it) - 1].isWhitespace() }
                whole && !layout.hasVisualOverflow && layout.size.height <= tall
            }
            if (fits) break
            size -= 0.5f
        }
        maxOf(size, floor).sp
    }
}

/** A big button's word at [size] when it shares one ([BigActionButton]'s `wordSize`): centred, on balanced lines. */
@Composable
internal fun bigActionWordStyle(size: TextUnit): TextStyle = wordStyle(MaterialTheme.typography.titleMedium, size)

/** A stacked big button's icon: larger on a button taller than [BigActionHeight]. */
private fun iconSize(height: Dp): Dp = if (height > BigActionHeight) 34.dp else 28.dp

/** A stacked big button's gap between its icon and its word, its word's padding at each side, and its least air over and under the two. */
private val IconToWord = 2.dp
private val WordSide = 8.dp
private val WordAir = 16.dp

private fun wordStyle(base: TextStyle, size: TextUnit): TextStyle =
    base.copy(fontSize = size, lineHeight = size * 1.15f, lineBreak = LineBreak.Heading, textAlign = TextAlign.Center)
