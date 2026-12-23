// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned

/** The parts of the app the tour lights (since 2026-12-23, `ui/tour`), each marked where it is drawn with [tourTarget]. */
enum class TourTarget {
    PLAY,

    /** The flute's staff on the first screen and in Play and Listen to me, with the room a chosen part's band takes; in writing the page, either part's. */
    LINES,

    /** The first screen's speed knob with its animal. */
    SPEED_KNOB,
    KEY_G,
    YOUR_TURN,

    /** The four tabs that are not open, as one. */
    OTHER_TABS,
    LOGO,
    TEMPO_RING,
    METRONOME_PLAY,
    TUNER_WINDOW,
    TUNE_PILL,
    MIC_YES,
    GAMES_FINGER,
    GAMES_FLUTE,
    GAME_LINE,
    SCALE_CHOICES,
    LETTER_KEYS,
    FIRST_CHART,

    /** Play's two pictures, the switches of the piano and the flute (since 2026-12-23, as all that follow). */
    NAP_PIANO,
    NAP_FLUTE,

    /** Writing's seven letter keys, as one. */
    FLUTE_KEYS,
    WRITE_OK,

    /** The row of Listen to me's stars and arrows. */
    MARKS_ROW,
    SLOT_COVERS,
    LOAD_TILES,
}

/**
 * Where the marked parts stand on the screen now, in the root's pixels: a part says its own place as it is laid out and takes it
 * back as it leaves, so the tour holds no place in numbers. Several parts marked alike are one ([boundsOf] is round them all).
 */
@Stable
class TourTargets {
    private val places = mutableStateMapOf<Pair<TourTarget, Any>, Rect>()
    private val presses = mutableMapOf<TourTarget, () -> Unit>()

    /** The part the tour lights now, which brings itself into view where its screen scrolls; null for none. */
    var lit by mutableStateOf<TourTarget?>(null)

    fun boundsOf(target: TourTarget): Rect? = places.entries
        .filter { it.key.first == target && !it.value.isEmpty }
        .map { it.value }
        .reduceOrNull { a, b -> Rect(minOf(a.left, b.left), minOf(a.top, b.top), maxOf(a.right, b.right), maxOf(a.bottom, b.bottom)) }

    internal fun place(target: TourTarget, part: Any, bounds: Rect) {
        places[target to part] = bounds
    }

    internal fun leave(target: TourTarget, part: Any) {
        places.remove(target to part)
    }

    internal fun pressIs(target: TourTarget, press: (() -> Unit)?) {
        if (press == null) presses.remove(target) else presses[target] = press
    }

    /** A screen reader's press of a part that brought its own ([tourTarget]); false where it brought none. */
    fun press(target: TourTarget): Boolean = presses[target]?.let { it(); true } ?: false
}

/** The app's marked parts, for whoever shows the tour; null where none can (a test of one screen). */
val LocalTourTargets = staticCompositionLocalOf<TourTargets?> { null }

/**
 * Marks this as a part the tour can light; null marks nothing. It draws and takes nothing. [press] is for a part whose press only its
 * screen can do (the microphone card's question): the tour hides the screen from a screen reader, whose press on the light it is then.
 */
@Composable
fun Modifier.tourTarget(target: TourTarget?, press: (() -> Unit)? = null): Modifier {
    val targets = LocalTourTargets.current
    if (targets == null || target == null) return this
    val part = remember { Any() }
    val view = remember { BringIntoViewRequester() }
    DisposableEffect(targets, target) { onDispose { targets.leave(target, part) } }
    if (press != null) {
        val now by rememberUpdatedState(press)
        DisposableEffect(targets, target) {
            targets.pressIs(target) { now() }
            onDispose { targets.pressIs(target, null) }
        }
    }
    val lit = targets.lit == target
    LaunchedEffect(lit) { if (lit) view.bringIntoView() }
    return bringIntoViewRequester(view).onGloballyPositioned { targets.place(target, part, it.boundsInRoot()) }
}
