// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

/** Whether motion is removed, when a test or a preview says so; null: what the phone says ([reduceMotion]). */
val LocalReduceMotion = staticCompositionLocalOf<Boolean?> { null }

/**
 * Whether the phone's "remove animations" is on (its animator duration scale is 0), since 2026-11-28 for the notes tab's
 * balloon: what only moves (a rise, a wobble, a tremble, sparkles) then jumps or is left out, and what says something
 * (a size) follows the state at once. [LocalReduceMotion] overrides it.
 */
@Composable
fun reduceMotion(): Boolean = LocalReduceMotion.current ?: run {
    val resolver = LocalContext.current.contentResolver
    remember(resolver) { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}
