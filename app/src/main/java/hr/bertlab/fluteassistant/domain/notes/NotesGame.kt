// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.notes

/**
 * The four games on the notes tab: [FIND] puts a note on the staff and asks where it sits,
 * [HEAR] plays a short phrase and asks for it back, note by note, since 2026-11-28 [HOLD]
 * asks for one note held on the real flute while a balloon grows ([HoldGame]), and since 2026-12-03 [SCALES] asks for a
 * scale or an arpeggio played from memory on the real flute, waiting for each note ([ScaleGame]). Nothing stores the
 * choice since 2026-12-03 (the tab opens on its grid every time), but an entry's name is what the log writes
 * (`notes.round game=HEAR`, `notes.game game=hear`) and those lines are read by scripts and old sessions, so never
 * rename an entry, and append a new one last. [listens]: the game hears the real flute, so it needs the microphone.
 */
enum class NotesGame(val listens: Boolean = false) { FIND, HEAR, HOLD(listens = true), SCALES(listens = true) }
