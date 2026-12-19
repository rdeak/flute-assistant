// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import android.content.ActivityNotFoundException
import androidx.activity.result.ActivityResultLauncher

/**
 * Opens Android's own file picker for the flute's Load drawer's 📂 (since 2026-12-11; the credits' Open a tune file until
 * then), every type offered: a phone may label a MusicXML
 * file anything, and the check says what is not a tune. False, and nothing else, when the phone has no picker (its
 * Files app switched off or left out): the launch throws there, and uncaught it closed the app (the review of
 * 2026-11-27), as [openInBrowser] does nothing on a phone with no browser.
 */
fun ActivityResultLauncher<Array<String>>.pickAnyFile(): Boolean = try {
    launch(arrayOf("*/*"))
    true
} catch (e: ActivityNotFoundException) {
    false
}
