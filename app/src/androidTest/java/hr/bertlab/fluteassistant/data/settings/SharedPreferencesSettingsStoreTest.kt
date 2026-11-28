// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.data.settings

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.notes.NoteProgress
import hr.bertlab.fluteassistant.domain.notes.NotesGame
import hr.bertlab.fluteassistant.domain.settings.StoredTunes
import hr.bertlab.fluteassistant.domain.settings.ThemeChoice
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestName
import org.junit.runner.RunWith

/**
 * The settings store on a real SharedPreferences file: which book is open, the tunes older builds stored (read once by
 * the conversion to book files, `FileBookStoreTest`), the theme, the notes game. The store is built over a [ContextWrapper] that hands out a throwaway
 * file, one per test, so the app's own settings are never touched. A "fresh store" over the same
 * file name is given the framework's cached SharedPreferences instance (the process keeps one per
 * file), so these tests check the key layout and the encoding, not that the bytes reached the disk.
 */
@RunWith(AndroidJUnit4::class)
class SharedPreferencesSettingsStoreTest {

    @get:Rule
    val testName = TestName()

    private val target: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var fileName: String
    private lateinit var raw: SharedPreferences

    @Before
    fun setUp() {
        fileName = "settings_test_" + testName.methodName
        target.deleteSharedPreferences(fileName)
        raw = target.getSharedPreferences(fileName, Context.MODE_PRIVATE)
    }

    @After
    fun tearDown() {
        target.deleteSharedPreferences(fileName)
    }

    /** A new store over the throwaway file: what the app builds again after a restart. */
    private fun store() = SharedPreferencesSettingsStore(
        object : ContextWrapper(target) {
            override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences =
                baseContext.getSharedPreferences(fileName, mode)
        },
    )

    // Since 2026-11-26 the books are MusicXML files (FileBookStoreTest): the store keeps which book is open and gives the
    // tunes older builds stored to the one-time conversion, once.

    @Test
    fun the_open_book_is_none_until_one_is_stored() {
        assertEquals(null, store().loadOpenBook())
        store().saveOpenBook(3)
        assertEquals(3, store().loadOpenBook())
    }

    @Test
    fun the_tunes_older_builds_stored_are_read_as_they_are_and_cleared_in_one_edit() {
        assertTrue(store().loadStoredTunes().isEmpty)
        assertTrue(raw.edit().putString("tune", "60:2,67:4").putString("book_2", "96;THREE_FOUR;60:2").putInt("open_book", 2).commit())
        val stored = store().loadStoredTunes()
        assertEquals(StoredTunes(listOf(null, null, "96;THREE_FOUR;60:2", null, null, null), "60:2,67:4"), stored)
        assertFalse(stored.isEmpty)
        store().clearStoredTunes(books = setOf(2), tune = true, openBook = null)
        assertTrue(store().loadStoredTunes().isEmpty)
        assertFalse(raw.contains("tune"))
        assertFalse(raw.contains("book_2"))
        assertEquals("which book is open stays", 2, store().loadOpenBook())
    }

    /** Book by book (the final review of 2026-11-26): only the keys named go, with the open book in the same edit. */
    @Test
    fun the_old_tunes_are_cleared_book_by_book() {
        assertTrue(raw.edit().putString("tune", "60:2").putString("book_2", "96;THREE_FOUR;60:2").putString("book_4", "60;FOUR_FOUR;62:2").commit())
        store().clearStoredTunes(books = setOf(2), tune = false, openBook = null)
        assertEquals(StoredTunes(listOf(null, null, null, null, "60;FOUR_FOUR;62:2", null), "60:2"), store().loadStoredTunes())
        assertNull(store().loadOpenBook())
        store().clearStoredTunes(books = setOf(4), tune = true, openBook = 0)
        assertTrue(store().loadStoredTunes().isEmpty)
        assertEquals(0, store().loadOpenBook())
    }

    @Test
    fun a_fresh_install_follows_the_phone_s_theme() {
        assertEquals(ThemeChoice.SYSTEM, store().loadTheme())
    }

    @Test
    fun the_chosen_theme_comes_back_after_a_restart() {
        store().saveTheme(ThemeChoice.DARK)
        assertEquals(ThemeChoice.DARK, store().loadTheme())
    }

    @Test
    fun an_unknown_theme_name_falls_back_to_the_phone_s() {
        assertTrue(raw.edit().putString("theme", "SEPIA").commit())
        assertEquals(ThemeChoice.SYSTEM, store().loadTheme())
    }

    // ---- The notes tab: the open game and the sticker book ----

    @Test
    fun notes_game_round_trips_and_an_unknown_name_is_find() {
        store().saveNotesGame(NotesGame.HEAR)
        assertEquals(NotesGame.HEAR, store().loadNotesGame())

        assertTrue(raw.edit().putString("notes_game", "BANANA").commit())
        assertEquals(NotesGame.FIND, store().loadNotesGame())
    }

    @Test
    fun note_progress_round_trips_and_garbage_is_dropped() {
        store().saveNoteProgress(NoteProgress(mapOf(60 to 3)))
        assertEquals(NoteProgress(mapOf(60 to 3)), store().loadNoteProgress())

        assertTrue(raw.edit().putStringSet("note_progress", setOf("abc", "62:2")).commit())
        assertEquals(NoteProgress(mapOf(62 to 2)), store().loadNoteProgress())
    }

    // ---- Hold (2026-11-28): the game, the length it asks and the notes that keep their balloon ----

    @Test
    fun hold_beats_are_two_until_saved_and_then_kept() {
        assertEquals(2, store().loadHoldBeats())
        store().saveHoldBeats(4)
        assertEquals(4, store().loadHoldBeats())
    }

    @Test
    fun hold_beats_out_of_range_read_as_two() {
        assertTrue(raw.edit().putInt("hold_beats", 9).commit())
        assertEquals(2, store().loadHoldBeats())
        assertTrue(raw.edit().putInt("hold_beats", 1).commit())
        assertEquals(2, store().loadHoldBeats())
        assertTrue(raw.edit().putString("hold_beats", "3").commit())
        assertEquals(2, store().loadHoldBeats())
    }

    @Test
    fun hold_flown_keeps_notes_of_the_staff_only() {
        assertEquals(emptySet<Int>(), store().loadHoldFlown())
        assertTrue(raw.edit().putStringSet("hold_flown", setOf("60", "61", "x", "84")).commit())
        assertEquals(setOf(60, 84), store().loadHoldFlown())
        store().saveHoldFlown(setOf(62, 64))
        assertEquals(setOf(62, 64), store().loadHoldFlown())
    }

    @Test
    fun the_hold_game_is_kept_by_name() {
        store().saveNotesGame(NotesGame.HOLD)
        assertEquals(NotesGame.HOLD, store().loadNotesGame())
        assertEquals("HOLD", raw.getString("notes_game", null))
    }

    /** Listen to me's tick (since 2026-11-27): on until it is switched off, and kept across starts. */
    @Test
    fun the_tick_is_on_until_it_is_switched_off_and_stays_off() {
        assertTrue(store().loadListenTick())
        store().saveListenTick(false)
        assertFalse(store().loadListenTick())
        store().saveListenTick(true)
        assertTrue(store().loadListenTick())
    }
}
