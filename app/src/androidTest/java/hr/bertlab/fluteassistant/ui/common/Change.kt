// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import androidx.compose.ui.test.junit4.ComposeTestRule

/**
 * Test helper: a [change] to state the one composition reads (the phone it is shown on, its language, a turn), made on the
 * UI thread, and the wait until it is drawn. `setContent` runs once a test, so what a test moves is state.
 */
fun ComposeTestRule.change(change: () -> Unit) {
    runOnIdle(change)
    waitForIdle()
}
