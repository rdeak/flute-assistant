// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.flute

import hr.bertlab.fluteassistant.domain.score.Score

/**
 * Where the shelf's books are kept (since 2026-11-26, the MusicXML stage: a file per book; spec
 * `2026-11-26-musicxml-score-model-design.md`, "Storage and the one-time conversion"). Which book is open stays a setting
 * (`SettingsStore.saveOpenBook`).
 */
interface BookStore {
    /** The six books' scores, an empty one for a book with no file. The first call converts what older builds stored. */
    suspend fun loadScores(): List<Score>

    /** Writes [score] as book [index] (an empty score: no file), after every save asked before it. Returns at once. */
    fun save(index: Int, score: Score)

    /** [save], waited for (since 2026-12-22, for the first tune): whether the disk holds the book now. */
    suspend fun saveNow(index: Int, score: Score): Boolean
}
