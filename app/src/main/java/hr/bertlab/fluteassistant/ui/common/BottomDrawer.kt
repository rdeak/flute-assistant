// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import hr.bertlab.fluteassistant.ui.theme.FluteTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * A sheet that comes up from the bottom of the room it is given, over a scrim (since 2026-12-10, plan
 * `2026-12-10-flute-tab-redesign.md`, call 11; the flute's slot drawer). Compose it last over the screen it covers, so its
 * Back is asked first, and turn off the Back of a screen under it that a turn can compose after it (the last handler added
 * is asked first). It closes ([onDismiss]) on Back, on a tap on the scrim, on a swipe down past half its height (or
 * a quick flick) and on a screen reader's dismiss action; a little drag springs back. The scrim takes every touch, so nothing under it is reached, and says
 * nothing to a screen reader. A screen reader hears [title] as the card comes (its pane title, never drawn: the flute's
 * slot drawer's "Books", the user's yes of 2026-12-10).
 *
 * The app's own sheet and not Material's `ModalBottomSheet`, which Task 5 tried first: that one is a window of its own,
 * which the tab's zoom on a tablet (`MainFrame`'s density) does not reach, and on the JVM its room was not the tab's, its
 * scrim took no tap and a 20 px drag closed it. This one is laid out in the tab, so it zooms with it, takes the text size
 * the tab takes and stands beside the rail on a phone on its side.
 *
 * The card is the tab's card ([FluteTheme]'s card colour, its pale border), round at its top corners, with a handle; what it
 * holds ([content]) stands in a column [DrawerSide] in from its sides.
 */
@Composable
fun BottomDrawer(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = FluteTheme.colors
    val scope = rememberCoroutineScope()
    var height by remember { mutableIntStateOf(0) }
    // How far the card stands below its place: it comes up from its own height, and a drag down moves it. Until its height
    // is known it stands below the room. The rise starts once and is not keyed on the height: a new height while it rises
    // (what it holds measured again) must not stop it short.
    val drop = remember { Animatable(0f) }
    var rising by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val first = snapshotFlow { height }.first { it > 0 }
        drop.snapTo(first.toFloat())
        rising = true
        drop.animateTo(0f, tween(RISE_MS))
    }
    BackHandler(onBack = onDismiss)
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Scrim)
                .clearAndSetSemantics { }
                .pointerInput(onDismiss) { detectTapGestures { onDismiss() } },
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .onSizeChanged { height = it.height }
                .graphicsLayer { translationY = if (rising) drop.value else size.height }
                .semantics {
                    isTraversalGroup = true
                    // Said as it opens, since the control that opened it leaves the tree (the final review of stage 2, m6).
                    paneTitle = title
                    // A screen reader's way to close it besides Back, as Material's sheet has (the final review of stage 2).
                    dismiss { onDismiss(); true }
                }
                .draggable(
                    orientation = Orientation.Vertical,
                    state = rememberDraggableState { delta ->
                        scope.launch { drop.snapTo((drop.value + delta).coerceAtLeast(0f)) }
                    },
                    onDragStopped = { velocity ->
                        if (drop.value > height / 2f || velocity > FLICK_PX_PER_S) {
                            onDismiss()
                        } else {
                            drop.animateTo(0f, tween(RISE_MS))
                        }
                    },
                )
                .clip(DrawerShape)
                .background(colors.card)
                .border(OutlineWidth, colors.border, DrawerShape)
                // A tap on the card outside what it holds is no tap on the scrim.
                .pointerInput(Unit) { detectTapGestures { } },
        ) {
            Box(
                Modifier
                    .padding(vertical = HandleAir)
                    .size(HandleWidth, HandleHeight)
                    .background(colors.mutedText.copy(alpha = HANDLE_ALPHA), RoundedCornerShape(HandleHeight / 2)),
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = DrawerSide, end = DrawerSide, bottom = DrawerFoot),
                content = content,
            )
        }
    }
}

/** The card's top corners, Material's sheet's. */
private val DrawerShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

/** The room either side of what the drawer holds, the tab's own sides ([TabSide]), and under it. */
val DrawerSide = TabSide
private val DrawerFoot = 20.dp

/** The handle, Material's sheet's: a short bar in the room over what it holds. */
private val HandleWidth = 32.dp
private val HandleHeight = 4.dp
private val HandleAir = 12.dp
private const val HANDLE_ALPHA = 0.4f

/** What [BottomDrawer] adds over and under its content: the handle's row (the handle and its air over and under it) and the foot. */
internal val DrawerChrome = HandleAir * 2 + HandleHeight + DrawerFoot

/** The screen a drawer always leaves over itself, under the scrim, for a tap that closes it: what its content is sized under. */
internal val ScrimRoom = 48.dp

/** Material's scrim: black at 32 %, by day and by night. */
private val Scrim = Color.Black.copy(alpha = 0.32f)

/** How long the card takes to come up, or to spring back after a little drag. */
private const val RISE_MS = 250

/** A flick down this fast closes the drawer however little it moved: Material's sheet's threshold. */
private const val FLICK_PX_PER_S = 1250f
