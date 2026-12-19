// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant

import android.content.Intent
import android.net.Uri

/**
 * Which start of [MainActivity] reads a file (since stage 2, spec `2026-11-26-musicxml-tunes-in-design.md`, "The file's
 * way in"): a "view" of an address, once. Not an activity brought back with its saved state (the language switch, a
 * process brought back), and not a task picked from Recents after its activity was gone: Android then starts the task's
 * first intent again, marked [Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY] (after a reboot, an update, or Back on
 * Android 7 to 11), and the tune opened yesterday must not come in again (the final review, C1; since 2026-12-10 it would write over the open slot).
 */
internal object ViewIntent {
    /** The address to read and the type its sender gave it, none for none. */
    data class File(val uri: Uri, val type: String?)

    /** The file [intent] asks the app to read, or null; [restored] when the activity came back with its saved state. */
    fun fileOf(intent: Intent?, restored: Boolean): File? {
        if (restored || intent?.action != Intent.ACTION_VIEW) return null
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return null
        return intent.data?.let { File(it, intent.type) }
    }
}
