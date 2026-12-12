// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.ui.common.openInBrowser

/** The Load drawer's two ways out (since 2026-12-11): what its 🌍 tile does ([web]) and what its 📂 tile does ([file]). */
internal class LoadWays(val web: () -> Unit, val file: () -> Unit)

/**
 * The Load drawer's two ways out, wired where a test can compose them (`FluteScreen` needs Hilt's view model, as
 * `FileCameEffect` is the frame's seam). 🌍 tells the view model the pick ([pick] `WEB`, which closes the drawer and logs
 * `flute.load_pick`), then opens the website's tunes page in the app's language (`credits_library_url`, the name the spec
 * gives it) in the phone's default browser, not a Custom Tab, and says whether a browser took it ([libraryOpened]:
 * `flute.library_open`, false on a phone with none). 📂 tells the pick ([pick] `FILE`), then opens Android's own file picker
 * ([openFile], `MainActivity`'s `pickAnyFile`): the file it brings goes the way every file goes, into the open slot. Each
 * opens only when [pick] says it acted: a second tap in the same frame, after the first closed the drawer, opens nothing (the
 * final review of 2026-12-11).
 */
@Composable
internal fun rememberLoadWays(pick: (LoadPick) -> Boolean, libraryOpened: (Boolean) -> Unit, openFile: () -> Unit): LoadWays {
    val context = LocalContext.current
    val url = stringResource(R.string.credits_library_url)
    val onPick by rememberUpdatedState(pick)
    val onOpened by rememberUpdatedState(libraryOpened)
    val onFile by rememberUpdatedState(openFile)
    return remember(context, url) {
        LoadWays(
            web = { if (onPick(LoadPick.WEB)) onOpened(context.openInBrowser(url)) },
            file = { if (onPick(LoadPick.FILE)) onFile() },
        )
    }
}
