// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import hr.bertlab.fluteassistant.domain.notes.NotesRound
import hr.bertlab.fluteassistant.domain.notes.StaffNotes

/**
 * The notes tab's round as the screen tests hand it to `NotesContent` (upright, on its side and on a tablet): a round in
 * progress asking [midi], with the default notes chosen, in a game that is open (not on the grid). A test copies it for
 * another game or a round further on.
 */
internal fun asking(midi: Int = 60) = NotesRound(practiceNotes = StaffNotes.DEFAULT_PRACTICE, currentMidi = midi, gameOpen = true)

/** The tab as a visit opens it: the grid of games, no game open. */
internal fun grid() = NotesRound(practiceNotes = StaffNotes.DEFAULT_PRACTICE, currentMidi = 60)
