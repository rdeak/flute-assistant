// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.settings

import hr.bertlab.fluteassistant.domain.flute.FirstTuneState
import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import hr.bertlab.fluteassistant.domain.notes.NoteProgress
import hr.bertlab.fluteassistant.domain.notes.ScaleChoice
import hr.bertlab.fluteassistant.domain.notes.ScaleProgress
import hr.bertlab.fluteassistant.domain.tuner.TunerMode

/**
 * Small key-value persistence for "where the user left off": the last metronome settings, the note the tuner tunes to
 * and its mode, the notes the reading game asks and how well each note is known, how the scales game plays a scale and how
 * well each thing is known, which book of the flute tab's shelf is open (the books themselves are files since 2026-11-26,
 * `BookStore`), the day or night choice. Synchronous by design (tiny values, read once at ViewModel creation).
 */
interface SettingsStore {
    /** Nothing was ever stored, not one setting: a new install's (since 2026-12-22, `FirstTune.due`). */
    fun isEmpty(): Boolean
    fun loadMetronomeConfig(): MetronomeConfig
    fun saveMetronomeConfig(config: MetronomeConfig)
    /** The note the tuner measures against, as a MIDI number (see FluteRange); not clamped here. */
    fun loadTargetNote(): Int
    fun saveTargetNote(midi: Int)
    fun loadTunerMode(): TunerMode
    fun saveTunerMode(mode: TunerMode)
    /** The notes the reading game asks, as MIDI numbers (see StaffNotes); not sanitized here. */
    fun loadPracticeNotes(): Set<Int>
    fun savePracticeNotes(notes: Set<Int>)
    /** Whether the reading game sounds the note when it is found; true by default. */
    fun loadNoteSound(): Boolean
    fun saveNoteSound(enabled: Boolean)
    /** Whether Listen to me ticks (since 2026-11-27, the bell in the flute's speed panel): true until it is switched off. */
    fun loadListenTick(): Boolean
    fun saveListenTick(on: Boolean)
    /**
     * How long after its clocks' time this phone's microphone hears its own tick, in ms, as a run of Listen to me last
     * measured it (since 2026-12-02, `BeatRun.heardLagMs`); null until one has. The phone's own, so it is kept across
     * the app's starts: a run whose count-in cannot measure it starts from this.
     */
    fun loadTickLag(): Double?
    fun saveTickLag(ms: Double)
    /** The sticker book: how well each note is known, decoded leniently (see NoteProgress). */
    fun loadNoteProgress(): NoteProgress
    fun saveNoteProgress(progress: NoteProgress)
    /**
     * How the scales game plays a tapped thing (since 2026-12-22 the minor's one form and each thing's range): decoded leniently,
     * [ScaleChoice.DEFAULT] until one is stored (see ScaleChoice.decode).
     */
    fun loadScaleChoice(): ScaleChoice
    fun saveScaleChoice(choice: ScaleChoice)
    /** The scales game's stickers: how well each thing is known (a key's scale and its arpeggio apart), decoded leniently (see ScaleProgress). */
    fun loadScaleProgress(): ScaleProgress
    fun saveScaleProgress(progress: ScaleProgress)
    /** The notes that flew a balloon for a full bar in Hold, kept for good; an entry that is no note of the staff is dropped. */
    fun loadHoldFlown(): Set<Int>
    fun saveHoldFlown(notes: Set<Int>)
    /** Stores which book is open, 0 until Songbook.SIZE. */
    fun saveOpenBook(index: Int)
    /** Which book is open, as stored; null when no shelf was ever stored. */
    fun loadOpenBook(): Int?
    /**
     * The tunes as the builds before the book files stored them (since 2026-11-26 the books are MusicXML files,
     * `BookStore`): read once, by the one-time conversion; each null once [clearStoredTunes] removed it.
     */
    fun loadStoredTunes(): StoredTunes
    /**
     * Removes, in one edit, the old keys of [books] (each written as a file, or with nothing to write), the old single
     * tune's when [tune], and stores [openBook] as the open book when it is not null (since the final review of
     * 2026-11-26: book by book).
     */
    fun clearStoredTunes(books: Set<Int>, tune: Boolean, openBook: Int?)
    /** The child's day or night choice; [ThemeChoice.SYSTEM] until one is made. */
    fun loadTheme(): ThemeChoice
    fun saveTheme(choice: ThemeChoice)
    /** How far the question of the first tune has come (since 2026-12-22); [FirstTuneState.UNKNOWN] until it is asked. */
    fun loadFirstTune(): FirstTuneState
    fun saveFirstTune(state: FirstTuneState)
    /** Whether the first tour is over for this phone (since 2026-12-22): seen to its end, closed, or never due. */
    fun loadTourSeen(): Boolean
    fun saveTourSeen()
}

/**
 * What builds before the book files kept of the shelf: each book's string under `book_0` to `book_5` ([books], null for
 * none) and the single [tune] of the builds before the shelf.
 */
data class StoredTunes(val books: List<String?>, val tune: String?) {
    /** Nothing is left to convert. */
    val isEmpty: Boolean get() = tune == null && books.all { it == null }
}
