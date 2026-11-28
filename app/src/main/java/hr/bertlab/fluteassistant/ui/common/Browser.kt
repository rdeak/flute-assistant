// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri

/**
 * Opens [url] in the phone's browser, in a task of its own, so the app stays as it was under it (since stage 2: the
 * credits' Tune library and, since 2026-11-28, their website address: the only ways out of the app a grown-up's long
 * press leads to). False, and nothing else, when the
 * phone has no browser. The app itself fetches nothing: it has no internet permission.
 */
fun Context.openInBrowser(url: String): Boolean = try {
    startActivity(
        Intent(Intent.ACTION_VIEW, url.toUri())
            .addCategory(Intent.CATEGORY_BROWSABLE)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
    true
} catch (e: ActivityNotFoundException) {
    false
}
