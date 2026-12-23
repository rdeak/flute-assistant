// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.data.settings

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import hr.bertlab.fluteassistant.domain.flute.FirstTuneState
import hr.bertlab.fluteassistant.domain.notes.ChromaticScale
import hr.bertlab.fluteassistant.domain.notes.KeyArpeggio
import hr.bertlab.fluteassistant.domain.notes.KeyScale
import hr.bertlab.fluteassistant.domain.notes.NoteProgress
import hr.bertlab.fluteassistant.domain.notes.ScaleChoice
import hr.bertlab.fluteassistant.domain.notes.ScaleKey
import hr.bertlab.fluteassistant.domain.notes.ScaleProgress
import hr.bertlab.fluteassistant.domain.notes.SeventhChord
import hr.bertlab.fluteassistant.domain.scales.Mode
import hr.bertlab.fluteassistant.domain.scales.Span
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

    @Test
    fun a_new_store_is_empty_and_any_setting_fills_it() {
        assertTrue(store().isEmpty())
        store().loadMetronomeConfig() // reading stores nothing
        assertTrue(store().isEmpty())
        store().saveTheme(ThemeChoice.DARK)
        assertFalse(store().isEmpty())
    }

    @Test
    fun the_first_tune_and_the_seen_tour_are_kept() {
        assertEquals(FirstTuneState.UNKNOWN, store().loadFirstTune())
        assertFalse(store().loadTourSeen())
        store().saveFirstTune(FirstTuneState.DUE)
        store().saveTourSeen()
        assertEquals(FirstTuneState.DUE, store().loadFirstTune())
        assertTrue(store().loadTourSeen())
    }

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

    // ---- The notes tab: the sticker book ----

    @Test
    fun note_progress_round_trips_and_garbage_is_dropped() {
        store().saveNoteProgress(NoteProgress(mapOf(60 to 3)))
        assertEquals(NoteProgress(mapOf(60 to 3)), store().loadNoteProgress())

        assertTrue(raw.edit().putStringSet("note_progress", setOf("abc", "62:2")).commit())
        assertEquals(NoteProgress(mapOf(62 to 2)), store().loadNoteProgress())
    }

    // ---- Hold (2026-11-28): the notes that keep their balloon ----

    @Test
    fun hold_flown_keeps_notes_of_the_staff_only() {
        assertEquals(emptySet<Int>(), store().loadHoldFlown())
        assertTrue(raw.edit().putStringSet("hold_flown", setOf("60", "61", "x", "84")).commit())
        assertEquals(setOf(60, 84), store().loadHoldFlown())
        store().saveHoldFlown(setOf(62, 64))
        assertEquals(setOf(62, 64), store().loadHoldFlown())
    }

    // ---- The scales game (2026-12-03): the choice and each thing's sticker (things of four kinds since 2026-12-04) ----

    @Test
    fun a_fresh_store_gives_the_default_scale_choice_and_no_scale_progress() {
        assertEquals(ScaleChoice.DEFAULT, store().loadScaleChoice())
        assertEquals(ScaleProgress.EMPTY, store().loadScaleProgress())
        assertTrue("nothing is written until something is saved", raw.all.isEmpty())
    }

    @Test
    fun the_form_the_ranges_and_a_progress_of_all_four_kinds_read_back_as_saved_under_their_own_keys() {
        val eMinor = KeyScale(ScaleKey.E_MINOR)
        val choice = ScaleChoice(
            Mode.HARMONIC_MINOR,
            mapOf(eMinor to Span.TWELFTH, SeventhChord.DOMINANT_IN_B_FLAT to Span.TWO_OCTAVES, ChromaticScale.FROM_G to Span.TWO_OCTAVES),
        )
        val progress = ScaleProgress(
            mapOf(KeyScale(ScaleKey.D_MAJOR) to 2, eMinor to 5, KeyArpeggio(ScaleKey.D_MAJOR) to 1, ChromaticScale.FROM_F to 3, SeventhChord.DIMINISHED_FROM_E_FLAT to 4),
        )

        store().saveScaleChoice(choice)
        store().saveScaleProgress(progress)

        assertEquals(choice, store().loadScaleChoice())
        assertEquals(progress, store().loadScaleProgress())
        assertEquals(
            setOf("scale_forms", "scale_ranges", "scale_progress", "scale_arpeggio_progress", "scale_chromatic_progress", "scale_seventh_progress"),
            raw.all.keys,
        )
        assertEquals(setOf("HARMONIC_MINOR"), raw.getStringSet("scale_forms", null))
        assertEquals(
            setOf("SCALE/E_MINOR:TWELFTH", "SEVENTH/DOMINANT_IN_B_FLAT:TWO_OCTAVES", "CHROMATIC/FROM_G:TWO_OCTAVES"),
            raw.getStringSet("scale_ranges", null),
        )
        assertEquals(setOf("D_MAJOR:2", "E_MINOR:5"), raw.getStringSet("scale_progress", null))
        assertEquals(setOf("D_MAJOR:1"), raw.getStringSet("scale_arpeggio_progress", null))
        assertEquals(setOf("FROM_F:3"), raw.getStringSet("scale_chromatic_progress", null))
        assertEquals(setOf("DIMINISHED_FROM_E_FLAT:4"), raw.getStringSet("scale_seventh_progress", null))
    }

    /**
     * What 2.2.0 and 2.2.1 store (2026-12-19 and -22): the chosen things of four kinds, several forms, ranges and stickers. The first form in the
     * page's order is the one, every range and sticker is as it was, and the chosen things stay on the phone, read and written by nothing.
     */
    @Test
    fun a_phone_from_2_2_0_keeps_its_stickers_and_its_ranges() {
        val chosen = mapOf(
            "scale_keys" to setOf("D_MAJOR", "E_MINOR"), "scale_arpeggios" to setOf("G_MAJOR"),
            "scale_chromatic" to setOf("FROM_G"), "scale_sevenths" to emptySet(),
        )
        val stickers = mapOf(
            "scale_progress" to setOf("D_MAJOR:2", "E_MINOR:5"), "scale_arpeggio_progress" to setOf("G_MAJOR:1"),
            "scale_chromatic_progress" to setOf("FROM_G:3"), "scale_seventh_progress" to setOf("DOMINANT_IN_G:4"),
        )
        val ranges = setOf("SCALE/E_MINOR:TWELFTH", "SEVENTH/DOMINANT_IN_G:TWO_OCTAVES")
        val editor = raw.edit().putStringSet("scale_forms", setOf("MELODIC_MINOR", "HARMONIC_MINOR")).putStringSet("scale_ranges", ranges)
        (chosen + stickers).forEach { (key, names) -> editor.putStringSet(key, names) }
        assertTrue(editor.commit())

        val choice = store().loadScaleChoice()
        val stored = mapOf(KeyScale(ScaleKey.E_MINOR) to Span.TWELFTH, SeventhChord.DOMINANT_IN_G to Span.TWO_OCTAVES)
        assertEquals(ScaleChoice(Mode.HARMONIC_MINOR, stored), choice)
        val progress = store().loadScaleProgress()
        assertEquals(
            ScaleProgress(
                mapOf(
                    KeyScale(ScaleKey.D_MAJOR) to 2, KeyScale(ScaleKey.E_MINOR) to 5, KeyArpeggio(ScaleKey.G_MAJOR) to 1,
                    ChromaticScale.FROM_G to 3, SeventhChord.DOMINANT_IN_G to 4,
                ),
            ),
            progress,
        )

        store().saveScaleChoice(choice.withForm(Mode.NATURAL_MINOR))
        store().saveScaleProgress(progress)
        assertEquals(ScaleChoice(Mode.NATURAL_MINOR, stored), store().loadScaleChoice())
        assertEquals("one form stored", setOf("NATURAL_MINOR"), raw.getStringSet("scale_forms", null))
        assertEquals(ranges, raw.getStringSet("scale_ranges", null))
        (chosen + stickers).forEach { (key, names) -> assertEquals(key, names, raw.getStringSet(key, null)) }
    }

    @Test
    fun what_the_build_of_2026_12_03_stored_reads_as_its_form_and_its_stickers() {
        assertTrue(
            raw.edit()
                .putStringSet("scale_keys", setOf("A_MINOR", "D_MAJOR", "H_MAJOR"))
                .putStringSet("scale_play", setOf("SCALE", "ARPEGGIO"))
                .putStringSet("scale_forms", setOf("MAJOR", "MELODIC_MINOR"))
                .putString("scale_span", "TWO_OCTAVES")
                .putStringSet("scale_progress", setOf("A_MINOR:9", "H_MAJOR:2", "G_MAJOR:x", "D_MAJOR:2"))
                .commit(),
        )

        val choice = store().loadScaleChoice()
        assertEquals("its form, and every range the first", ScaleChoice(Mode.MELODIC_MINOR), choice)
        assertEquals(ScaleProgress(mapOf(KeyScale(ScaleKey.A_MINOR) to 5, KeyScale(ScaleKey.D_MAJOR) to 2)), store().loadScaleProgress())

        store().saveScaleChoice(choice.further(KeyArpeggio(ScaleKey.D_MAJOR)))
        assertEquals("the old values are left as they were, and not written again", setOf("SCALE", "ARPEGGIO"), raw.getStringSet("scale_play", null))
        assertEquals("TWO_OCTAVES", raw.getString("scale_span", null))
        assertEquals(setOf("A_MINOR", "D_MAJOR", "H_MAJOR"), raw.getStringSet("scale_keys", null))
    }

    @Test
    fun a_scale_choice_stored_by_another_build_reads_leniently() {
        assertTrue(
            raw.edit()
                .putStringSet("scale_forms", setOf("MAJOR", "MELODIC_MINOR"))
                .putStringSet("scale_ranges", setOf("SCALE/A_MINOR:FOUR_OCTAVES", "SEVENTH/DIMINISHED_FROM_E_FLAT:TWELFTH", "nonsense", "SCALE/A_MINOR"))
                .putStringSet("scale_chromatic_progress", setOf("FROM_G:9", "FROM_X:2", "G_MAJOR:2"))
                .commit(),
        )

        assertEquals(ScaleChoice(Mode.MELODIC_MINOR), store().loadScaleChoice())
        assertEquals(ScaleProgress(mapOf(ChromaticScale.FROM_G to 5)), store().loadScaleProgress())
    }

    @Test
    fun saving_the_scale_choice_leaves_the_other_settings_alone() {
        store().saveTheme(ThemeChoice.DARK)
        store().saveNoteProgress(NoteProgress(mapOf(60 to 3)))

        store().saveScaleChoice(ScaleChoice.DEFAULT.withForm(Mode.MELODIC_MINOR))

        assertEquals(ThemeChoice.DARK, store().loadTheme())
        assertEquals(NoteProgress(mapOf(60 to 3)), store().loadNoteProgress())
    }

    /** How late this phone hears its own tick (since 2026-12-02): nothing until a run measured it, then kept across starts. */
    @Test
    fun the_ticks_lateness_is_kept_once_a_run_measured_it() {
        assertNull(store().loadTickLag())
        store().saveTickLag(69.25)
        assertEquals(69.25, store().loadTickLag()!!, 1e-3)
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
