// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalViewConfiguration
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

/**
 * What this holds sees no touch until a double tap's time has passed since it came up (`doubleTapTimeoutMillis`; nothing shows it):
 * the second tap of a double tap, whose first tap brought this up, must not press what now stands under the finger. The notes tab's
 * grid of games has it (2026-12-03: the ⬅️ that closes a game, and Hold card's Not now, lie where a tile stands once the grid comes
 * up), and since 2026-12-22 the scales game's pictures and stickers (each comes up where what opened it stood), a scales round that
 * a sticker started (its name button would save another range) or the microphone card that comes in its place, and the notes game's staff (`NoteStaff`: it comes up where the
 * tile that opened the game stood, and a touch there is an answer).
 *
 * It is a pointer filter in the initial pass that consumes every touch while the wait lasts, so nothing under it sees the press (no
 * press look, no click), and a press that began in the wait does not become a click when it is let go after it, as a slow double
 * tap's second tap is. The wait is the caller's place in the composition: it starts when that place comes up and is not started
 * again while it stays (the grid and `OpenGame` keep it above their two layouts, so a turn of the phone neither starts it again nor gives it a
 * second one). A screen reader's own activation is not a touch and is not held back; nor is what stands outside (the ⬅️, the
 * phone's Back).
 */
@Composable
internal fun Modifier.seesNoTouchForADoubleTap(): Modifier {
    val waitMillis = LocalViewConfiguration.current.doubleTapTimeoutMillis
    var waited by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(waitMillis.milliseconds)
        waited = true
    }
    return pointerInput(waited) {
        if (waited) return@pointerInput
        awaitPointerEventScope {
            while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
        }
    }
}
