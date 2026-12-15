// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

/**
 * Chooses the flute's step at [index] as the child does since 2026-12-12 (the user's pick C): a tap puts the caret after
 * a step, and a tap on the step it already stands after chooses it, so one tap or two. Each tap sounds the step.
 */
internal fun FluteViewModel.choose(index: Int) {
    repeat(2) { if (state.value.selected != index) onStepTapped(index) }
}
