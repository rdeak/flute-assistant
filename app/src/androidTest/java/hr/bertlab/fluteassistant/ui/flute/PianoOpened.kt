// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

/**
 * A first screen as the screen tests written before 2026-12-17 mean it: a tune's piano open, its lines under the flute's.
 * Since then the piano opens folded (spec `2026-12-17-flute-first-screen-focus-design.md`), and those classes' hosts pass
 * every state through here, so they keep testing the open duet; the folded page is `FirstScreenFocusTest`'s. A tune with
 * no piano is drawn the same either way.
 */
internal fun FluteUiState.pianoOpened(): FluteUiState = copy(pianoOpen = true)
