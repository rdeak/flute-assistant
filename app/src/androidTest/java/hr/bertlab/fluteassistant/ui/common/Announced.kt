// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onNodeWithText

/**
 * A tab's one line showing [visible] is said to a screen reader as [said] ([AnnouncedLine], since 2026-12-02): its spoken
 * layer has those words as a polite live region, and the visible text, emoji and all, is hidden from the screen reader.
 * It looks once a line said on arrival or said again has its words back ([SAY_ANEW_MS] from now).
 */
fun ComposeTestRule.assertAnnounced(visible: String, said: String) {
    mainClock.advanceTimeBy(SAY_ANEW_MS + 50)
    onNode(
        hasContentDescription(said) and SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite),
        useUnmergedTree = true,
    ).assertExists("\"$visible\" is said as \"$said\", politely")
    onNodeWithText(visible, useUnmergedTree = true)
        .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.HideFromAccessibility))
}
