// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasParent
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.ComposeTestRule
import hr.bertlab.fluteassistant.ui.common.assertWhole
import org.junit.Assert.assertTrue

/**
 * Every note name the flute's staff draws now is whole (`assertWhole`), and there is at least one: since 2026-12-17 a step
 * widens for its name (four more languages, the user's pick B), so "Sol⁴" and "cis³" keep their octave figure.
 */
internal fun ComposeTestRule.assertStaffNamesWhole(case: String) {
    val names = onAllNodes(hasParent(hasTestTag(NAME_TAG)) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true)
    val count = names.fetchSemanticsNodes().size
    assertTrue("$case: the staff draws names", count > 0)
    for (i in 0 until count) assertWhole("$case: name $i", names[i])
}
