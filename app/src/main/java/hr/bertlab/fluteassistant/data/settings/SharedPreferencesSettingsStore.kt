// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.data.settings

import android.content.Context
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import hr.bertlab.fluteassistant.domain.flute.Songbook
import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.notes.NoteProgress
import hr.bertlab.fluteassistant.domain.notes.ScaleChoice
import hr.bertlab.fluteassistant.domain.notes.ScaleProgress
import hr.bertlab.fluteassistant.domain.notes.StaffNotes
import hr.bertlab.fluteassistant.domain.settings.SettingsStore
import hr.bertlab.fluteassistant.domain.settings.StoredTunes
import hr.bertlab.fluteassistant.domain.settings.ThemeChoice
import hr.bertlab.fluteassistant.domain.tuner.FluteRange
import hr.bertlab.fluteassistant.domain.tuner.TunerMode
import javax.inject.Inject
import javax.inject.Singleton

/** [SettingsStore] on top of SharedPreferences; no extra dependency needed for a few values. */
@Singleton
class SharedPreferencesSettingsStore @Inject constructor(
    @ApplicationContext context: Context,
) : SettingsStore {

    private val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    override fun loadMetronomeConfig(): MetronomeConfig = MetronomeConfig(
        timeSignature = enumOrDefault(prefs.getString(KEY_TIME_SIGNATURE, null), TimeSignature.FOUR_FOUR),
    ).withBpm(prefs.getInt(KEY_BPM, MetronomeConfig.DEFAULT_BPM))

    override fun saveMetronomeConfig(config: MetronomeConfig) = prefs.edit {
        putInt(KEY_BPM, config.bpm)
        putString(KEY_TIME_SIGNATURE, config.timeSignature.name)
    }

    override fun loadTargetNote(): Int = prefs.getInt(KEY_TARGET_NOTE, FluteRange.DEFAULT_TARGET)

    override fun saveTargetNote(midi: Int) = prefs.edit { putInt(KEY_TARGET_NOTE, midi) }

    override fun loadTunerMode(): TunerMode =
        enumOrDefault(prefs.getString(KEY_TUNER_MODE, null), TunerMode.IDENTIFY)

    override fun saveTunerMode(mode: TunerMode) = prefs.edit { putString(KEY_TUNER_MODE, mode.name) }

    // Stored as decimal strings in a string set; copied out, since the set SharedPreferences
    // returns must not be touched, and anything that is not a number is dropped.
    override fun loadPracticeNotes(): Set<Int> =
        prefs.getStringSet(KEY_PRACTICE_NOTES, null)?.mapNotNull { it.toIntOrNull() }?.toSet()
            ?: StaffNotes.DEFAULT_PRACTICE

    override fun savePracticeNotes(notes: Set<Int>) =
        prefs.edit { putStringSet(KEY_PRACTICE_NOTES, notes.map(Int::toString).toSet()) }

    override fun loadNoteSound(): Boolean = prefs.getBoolean(KEY_NOTE_SOUND, true)

    override fun saveNoteSound(enabled: Boolean) = prefs.edit { putBoolean(KEY_NOTE_SOUND, enabled) }

    override fun loadListenTick(): Boolean = prefs.getBoolean(KEY_LISTEN_TICK, true)

    override fun saveListenTick(on: Boolean) = prefs.edit { putBoolean(KEY_LISTEN_TICK, on) }

    override fun loadTickLag(): Double? = if (prefs.contains(KEY_TICK_LAG)) prefs.getFloat(KEY_TICK_LAG, 0f).toDouble() else null

    override fun saveTickLag(ms: Double) = prefs.edit { putFloat(KEY_TICK_LAG, ms.toFloat()) }

    override fun loadHoldFlown(): Set<Int> =
        prefs.getStringSet(KEY_HOLD_FLOWN, null)?.mapNotNull { it.toIntOrNull() }?.filter { it in StaffNotes.ALL }?.toSet()
            ?: emptySet()

    override fun saveHoldFlown(notes: Set<Int>) = prefs.edit { putStringSet(KEY_HOLD_FLOWN, notes.map(Int::toString).toSet()) }

    // Decoded leniently; decode only reads the set SharedPreferences returns, which must not be
    // touched.
    override fun loadNoteProgress(): NoteProgress =
        NoteProgress.decode(prefs.getStringSet(KEY_NOTE_PROGRESS, null))

    override fun saveNoteProgress(progress: NoteProgress) =
        prefs.edit { putStringSet(KEY_NOTE_PROGRESS, progress.encode()) }

    // The scales game's pick, one string set a part and a string for the span, decoded leniently; the sets are only
    // read, never touched. A save writes all four parts in one edit.
    override fun loadScaleChoice(): ScaleChoice = ScaleChoice.decode(
        prefs.getStringSet(KEY_SCALE_KEYS, null),
        prefs.getStringSet(KEY_SCALE_PLAY, null),
        prefs.getStringSet(KEY_SCALE_FORMS, null),
        prefs.getString(KEY_SCALE_SPAN, null),
    )

    override fun saveScaleChoice(choice: ScaleChoice) = prefs.edit {
        putStringSet(KEY_SCALE_KEYS, choice.encodeKeys())
        putStringSet(KEY_SCALE_PLAY, choice.encodePlay())
        putStringSet(KEY_SCALE_FORMS, choice.encodeForms())
        putString(KEY_SCALE_SPAN, choice.encodeSpan())
    }

    override fun loadScaleProgress(): ScaleProgress = ScaleProgress.decode(prefs.getStringSet(KEY_SCALE_PROGRESS, null))

    override fun saveScaleProgress(progress: ScaleProgress) =
        prefs.edit { putStringSet(KEY_SCALE_PROGRESS, progress.encode()) }

    override fun saveOpenBook(index: Int) = prefs.edit { putInt(KEY_OPEN_BOOK, index) }

    override fun loadOpenBook(): Int? = if (prefs.contains(KEY_OPEN_BOOK)) prefs.getInt(KEY_OPEN_BOOK, 0) else null

    override fun loadStoredTunes(): StoredTunes =
        StoredTunes(List(Songbook.SIZE) { prefs.getString(bookKey(it), null) }, prefs.getString(KEY_TUNE, null))

    override fun clearStoredTunes(books: Set<Int>, tune: Boolean, openBook: Int?) = prefs.edit {
        books.forEach { remove(bookKey(it)) }
        if (tune) remove(KEY_TUNE)
        if (openBook != null) putInt(KEY_OPEN_BOOK, openBook)
    }

    override fun loadTheme(): ThemeChoice = enumOrDefault(prefs.getString(KEY_THEME, null), ThemeChoice.SYSTEM)

    override fun saveTheme(choice: ThemeChoice) = prefs.edit { putString(KEY_THEME, choice.name) }

    private fun bookKey(index: Int) = "book_$index"

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String?, default: T): T =
        enumValues<T>().firstOrNull { it.name == name } ?: default

    private companion object {
        const val FILE = "settings"
        const val KEY_BPM = "bpm"
        const val KEY_TIME_SIGNATURE = "time_signature"
        const val KEY_TARGET_NOTE = "target_note"
        const val KEY_TUNER_MODE = "tuner_mode"
        const val KEY_PRACTICE_NOTES = "practice_notes"
        const val KEY_NOTE_SOUND = "note_sound"
        const val KEY_LISTEN_TICK = "listen_tick"
        const val KEY_TICK_LAG = "tick_lag_ms"
        const val KEY_NOTE_PROGRESS = "note_progress"
        const val KEY_HOLD_FLOWN = "hold_flown"
        const val KEY_SCALE_KEYS = "scale_keys"
        const val KEY_SCALE_PLAY = "scale_play"
        const val KEY_SCALE_FORMS = "scale_forms"
        const val KEY_SCALE_SPAN = "scale_span"
        const val KEY_SCALE_PROGRESS = "scale_progress"
        const val KEY_OPEN_BOOK = "open_book"
        const val KEY_THEME = "theme"

        // Keys no code reads or writes any more; a phone may still hold their values. Never reuse a name:
        //   "notes_game": the notes tab's game, remembered until 2026-12-03, when the tab began to open on its grid every time.
        //   "hold_beats": Hold's climb of beats, until 2026-11-28.

        /** The single tune of builds before the shelf; read once to migrate it into book 0, then removed. */
        const val KEY_TUNE = "tune"
    }
}
