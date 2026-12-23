// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.data.books

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.core.util.AtomicFile
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import hr.bertlab.fluteassistant.data.musicxml.MusicXmlWriter
import hr.bertlab.fluteassistant.data.settings.SharedPreferencesSettingsStore
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.Hand
import hr.bertlab.fluteassistant.domain.score.KeySignature
import hr.bertlab.fluteassistant.domain.score.PianoNote
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.s
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.fakes.FakeLogger
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestName
import org.junit.runner.RunWith
import java.io.File

/**
 * The books as MusicXML files and the one-time conversion of the strings older builds stored (spec 2026-11-26, "Storage
 * and the one-time conversion"), on real files under the test's cache folder and a throwaway preferences file, one of
 * each per test, so the app's own books and settings are never touched.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class FileBookStoreTest {

    @get:Rule
    val testName = TestName()

    private val target: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var prefsName: String
    private lateinit var raw: SharedPreferences
    private lateinit var dir: File
    private val logger = FakeLogger()
    private val logged: List<String> get() = logger.lines

    @Before
    fun setUp() {
        prefsName = "books_test_" + testName.methodName
        target.deleteSharedPreferences(prefsName)
        raw = target.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
        dir = File(target.cacheDir, "books_test_" + testName.methodName).apply { deleteRecursively() }
    }

    @After
    fun tearDown() {
        target.deleteSharedPreferences(prefsName)
        dir.deleteRecursively()
    }

    private val settings by lazy {
        SharedPreferencesSettingsStore(
            object : ContextWrapper(target) {
                override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences =
                    baseContext.getSharedPreferences(prefsName, mode)
            },
        )
    }

    private fun TestScope.store() = FileBookStore(dir, settings, logger, StandardTestDispatcher(testScheduler), backgroundScope)

    private fun file(index: Int) = File(dir, "book_$index.musicxml")

    private val a = score(n(67, 4), n(69, 8))
    private val b = score(n(72, 2), n(74, 6), time = TimeSignature.THREE_FOUR, tempo = 88)

    @Test
    fun a_saved_book_is_read_back() = runTest {
        val store = store()
        store.save(1, a)
        val scores = store.loadScores()
        assertEquals(a, scores[1])
        assertTrue(scores.filterIndexed { i, _ -> i != 1 }.all { it == Score() })
    }

    @Test
    fun saveNow_says_whether_the_disk_holds_the_book() = runTest {
        assertTrue(store().saveNow(0, a))
        assertEquals(a, store().loadScores()[0])
        dir.deleteRecursively()
        dir.writeText("no folder") // nothing can be written under a file
        assertFalse(store().saveNow(0, b))
    }

    @Test
    fun a_book_with_a_key_signature_and_a_pickup_loads_as_it_was_saved() = runTest {
        val tune = score(n(62, 4), n(67, 8), n(66, 4), n(65, 4), time = TimeSignature.THREE_FOUR, key = KeySignature(1), pickup = Duration.QUARTER)
        val store = store()
        store.save(2, tune)
        advanceUntilIdle()
        assertEquals(tune, store().loadScores()[2]) // a store that reads the file afresh
    }

    @Test
    fun an_empty_score_removes_its_file() = runTest {
        val store = store()
        store.save(1, a)
        store.save(1, Score())
        advanceUntilIdle()
        assertFalse(file(1).exists())
    }

    /**
     * A quick tap saves at the press and at the release, and a book is saved when it is left: the tune the file already
     * holds is not written a second time. Seen by a mark put in the file, which only a write would take away.
     */
    @Test
    fun a_save_of_the_tune_the_file_holds_writes_nothing() = runTest {
        val store = store()
        store.save(1, a)
        advanceUntilIdle()
        file(1).writeText("mark")
        store.save(1, a.copy())
        advanceUntilIdle()
        assertEquals("the same tune again: no write", "mark", file(1).readText())
        store.save(1, b)
        advanceUntilIdle()
        assertEquals("another tune is written", b, store().loadScores()[1])
    }

    /** A book that holds only a piano (a file of a piano alone, its tune wiped) is a book: its file stays, and it reads back. */
    @Test
    fun a_book_with_only_a_piano_is_kept_and_comes_back() = runTest {
        val piano = PianoPart.of(
            listOf(PianoNote(Pitch.of(60), PianoTime.ZERO, PianoTime(96), Hand.UPPER), PianoNote(Pitch.of(43), PianoTime(48), PianoTime(240), Hand.LOWER)),
        )
        val tune = Score(time = TimeSignature.THREE_FOUR, tempo = 88, piano = piano)
        val store = store()
        store.save(1, tune)
        advanceUntilIdle()
        assertTrue(file(1).exists())
        assertEquals(tune, store().loadScores()[1])
    }

    /** A wiped book has no file, so the tune it held is written again when it comes back. */
    @Test
    fun a_wiped_book_takes_the_tune_it_held_again() = runTest {
        val store = store()
        store.save(1, a)
        store.save(1, Score())
        store.save(1, a)
        advanceUntilIdle()
        assertEquals(a, store().loadScores()[1])
    }

    @Test
    fun the_last_of_several_saves_is_what_is_stored() = runTest {
        val store = store()
        store.save(0, a)
        store.save(0, b)
        assertEquals(b, store.loadScores()[0])
    }

    @Test
    fun the_old_strings_are_converted_once_and_their_keys_removed() = runTest {
        assertTrue(raw.edit().putInt("open_book", 0).putString("book_0", "100;FOUR_FOUR;60:2,62:2").putString("book_3", "80;THREE_FOUR;r:2,64:4").commit())
        val store = store()
        val scores = store.loadScores()
        assertEquals(listOf(n(60, 4), n(62, 4)), scores[0].line.items)
        assertEquals(TimeSignature.FOUR_FOUR to 100, scores[0].time to scores[0].tempo)
        assertEquals(listOf(s(4), n(64, 8)), scores[3].line.items)
        assertEquals(TimeSignature.THREE_FOUR to 80, scores[3].time to scores[3].tempo)
        assertTrue(settings.loadStoredTunes().isEmpty)
        assertTrue(logged.toString(), "flute.books_converted books=2 failed=0" in logged)
        val written = listOf(file(0).lastModified(), file(3).lastModified())
        logger.events.clear()
        assertEquals(scores, store.loadScores())
        assertEquals(written, listOf(file(0).lastModified(), file(3).lastModified()))
        assertTrue("nothing to convert the second time: $logged", logged.none { it.startsWith("flute.books_converted") })
    }

    @Test
    fun the_oldest_builds_single_tune_becomes_the_first_book() = runTest {
        assertTrue(raw.edit().putString("tune", "60:2,62:2").commit())
        val scores = store().loadScores()
        assertEquals(listOf(n(60, 4), n(62, 4)), scores[0].line.items)
        assertEquals(0, settings.loadOpenBook())
        assertTrue(settings.loadStoredTunes().isEmpty)
    }

    @Test
    fun a_conversion_cut_short_runs_again_and_does_not_write_over_a_newer_file() = runTest {
        assertTrue(raw.edit().putInt("open_book", 0).putString("book_0", "100;FOUR_FOUR;60:2").putString("book_3", "80;THREE_FOUR;64:4").commit())
        // A directory where book 3's file goes, with something in it, so its write cannot land (a full disk's stand-in).
        assertTrue(File(file(3), "in-the-way").let { it.parentFile!!.mkdirs() && it.createNewFile() })
        val store = store()
        val first = store.loadScores()
        assertEquals("the book that could not be written shows its tune all the same", listOf(n(64, 8)), first[3].line.items)
        assertTrue(logged.toString(), "flute.books_converted books=1 failed=1" in logged)
        assertTrue(logged.toString(), logged.any { it.startsWith("flute.book_save_failed book=3") })
        assertEquals("the key of the book written goes, the other stays", listOf(null, null, null, "80;THREE_FOUR;64:4", null, null), settings.loadStoredTunes().books)
        val newer = score(n(72, 16))
        store.save(0, newer)
        assertTrue(file(3).deleteRecursively())
        val scores = store.loadScores()
        assertEquals("a file already there is never written over", newer, scores[0])
        assertEquals(listOf(n(64, 8)), scores[3].line.items)
        assertEquals(TimeSignature.THREE_FOUR to 80, scores[3].time to scores[3].tempo)
        assertTrue(settings.loadStoredTunes().isEmpty)
    }

    /** A book written in a session where its conversion failed (the final review): written once, kept, never lost. */
    @Test
    fun a_book_whose_conversion_failed_keeps_its_tune_when_it_is_written_to() = runTest {
        assertTrue(raw.edit().putInt("open_book", 3).putString("book_3", "80;THREE_FOUR;64:4").commit())
        assertTrue(File(file(3), "in-the-way").let { it.parentFile!!.mkdirs() && it.createNewFile() })
        val store = store()
        assertEquals(listOf(n(64, 8)), store.loadScores()[3].line.items)
        assertTrue(file(3).deleteRecursively()) // the disk has room again
        val longer = score(n(64, 8), n(65, 4), time = TimeSignature.THREE_FOUR, tempo = 80)
        store.save(3, longer)
        assertEquals(longer, store.loadScores()[3])
        assertTrue(settings.loadStoredTunes().isEmpty)
    }

    /** A converted book the child wipes stays wiped when a conversion cut short runs again (the final review). */
    @Test
    fun a_converted_book_wiped_stays_wiped_when_the_conversion_runs_again() = runTest {
        assertTrue(raw.edit().putInt("open_book", 0).putString("book_0", "100;FOUR_FOUR;60:2").putString("book_3", "80;THREE_FOUR;64:4").commit())
        assertTrue(File(file(3), "in-the-way").let { it.parentFile!!.mkdirs() && it.createNewFile() })
        val store = store()
        store.loadScores()
        store.save(0, Score()) // the child wipes book 0
        advanceUntilIdle()
        assertTrue(file(3).deleteRecursively())
        val scores = store.loadScores()
        assertEquals(Score(), scores[0])
        assertEquals(listOf(n(64, 8)), scores[3].line.items)
    }

    /**
     * A book whose conversion failed keeps its old key, so the next start can try again; once the child wipes that book
     * the key goes with it (the review of 2026-11-27: an empty save left it, and the next start wrote the old tune back).
     */
    @Test
    fun a_book_whose_conversion_failed_stays_wiped_once_it_is_wiped() = runTest {
        assertTrue(raw.edit().putInt("open_book", 3).putString("book_3", "80;THREE_FOUR;64:4").commit())
        assertTrue(File(file(3), "in-the-way").let { it.parentFile!!.mkdirs() && it.createNewFile() })
        val store = store()
        assertEquals(listOf(n(64, 8)), store.loadScores()[3].line.items)
        assertTrue(file(3).deleteRecursively()) // the disk has room again
        store.save(3, Score()) // the child erases every note
        advanceUntilIdle()
        assertEquals(Score(), store().loadScores()[3]) // the next start
        assertTrue(settings.loadStoredTunes().isEmpty)
    }

    /** The same book written to and then wiped before the next start: its file is there, so its old key goes at once. */
    @Test
    fun a_book_whose_conversion_failed_loses_its_old_key_once_it_is_written() = runTest {
        assertTrue(raw.edit().putInt("open_book", 3).putString("book_3", "80;THREE_FOUR;64:4").commit())
        assertTrue(File(file(3), "in-the-way").let { it.parentFile!!.mkdirs() && it.createNewFile() })
        val store = store()
        store.loadScores()
        assertTrue(file(3).deleteRecursively())
        store.save(3, score(n(64, 8), n(65, 4), time = TimeSignature.THREE_FOUR, tempo = 80))
        advanceUntilIdle()
        assertTrue("its file is there: the old key goes", settings.loadStoredTunes().isEmpty)
        store.save(3, Score())
        advanceUntilIdle()
        assertEquals(Score(), store().loadScores()[3])
    }

    /** The oldest builds' single tune, book 0 with no shelf stored, goes the same way, and the shelf counts as stored. */
    @Test
    fun the_oldest_builds_single_tune_stays_wiped_once_its_book_is_wiped() = runTest {
        assertTrue(raw.edit().putString("tune", "60:2,62:2").commit())
        assertTrue(File(file(0), "in-the-way").let { it.parentFile!!.mkdirs() && it.createNewFile() })
        val store = store()
        assertEquals(listOf(n(60, 4), n(62, 4)), store.loadScores()[0].line.items)
        assertTrue(file(0).deleteRecursively())
        store.save(0, Score())
        advanceUntilIdle()
        assertEquals(Score(), store().loadScores()[0])
        assertTrue(settings.loadStoredTunes().isEmpty)
        assertEquals(0, settings.loadOpenBook())
    }

    /**
     * The oldest builds' single tune the disk has not taken yet is still book 0's at the next start, whatever book was
     * opened since (the review of 2026-11-28): the open book stored on leaving book 0 made the phone look like one with
     * a shelf, where the single tune is ignored, and the tune went with its key, never stored the new way.
     */
    @Test
    fun the_oldest_builds_single_tune_waits_for_the_disk_when_another_book_was_opened() = runTest {
        assertTrue(raw.edit().putString("tune", "60:2,62:2").commit())
        assertTrue(File(file(0), "in-the-way").let { it.parentFile!!.mkdirs() && it.createNewFile() })
        val first = store()
        val tune = first.loadScores()[0]
        assertEquals(listOf(n(60, 4), n(62, 4)), tune.line.items)
        first.save(0, tune) // the child leaves book 0 for book 3: its save fails too, and book 3 is the open one
        advanceUntilIdle()
        settings.saveOpenBook(3)
        val second = store().loadScores() // the next start, the disk still full
        assertEquals("the tune still shows in book 0", listOf(n(60, 4), n(62, 4)), second[0].line.items)
        assertEquals("and its key is kept", "60:2,62:2", settings.loadStoredTunes().tune)
        assertTrue(file(0).deleteRecursively()) // the disk has room again
        assertEquals(listOf(n(60, 4), n(62, 4)), store().loadScores()[0].line.items)
        assertTrue("its file is there: the old key goes", file(0).isFile && settings.loadStoredTunes().isEmpty)
        assertEquals("the book the child opened stays the open one", 3, settings.loadOpenBook())
    }

    /**
     * A write counts only when the file on disk is the bytes written (the review of 2026-11-28): `AtomicFile` only logs
     * a rename that failed, and the old file then has the new one's length whenever only a note's letter changed. The
     * folder here takes no new name, so the temporary file, there already, is written and cannot take the book's place.
     */
    @Test
    fun a_write_that_did_not_take_the_old_files_place_does_not_count() = runTest {
        val c = score(n(60, 4))
        val d = score(n(62, 4))
        assertEquals("only the letter differs", MusicXmlWriter.write(c).length, MusicXmlWriter.write(d).length)
        val store = store()
        store.save(1, c)
        advanceUntilIdle()
        assertTrue(File(dir, "book_1.musicxml.new").createNewFile())
        assertTrue(dir.setWritable(false))
        try {
            assumeTrue("a folder this user cannot write to (not root)", !dir.canWrite())
            store.save(1, d)
            advanceUntilIdle()
        } finally {
            assertTrue(dir.setWritable(true))
        }
        assertTrue(logged.toString(), logged.any { it.startsWith("flute.book_save_failed book=1") })
        store.save(1, d) // the same tune again is written, since the disk never took it
        advanceUntilIdle()
        assertEquals(d, store().loadScores()[1])
    }

    /** A file whose numbers are not numbers (the final review: `NaN` crashed every start) loads, and so do the others. */
    @Test
    fun a_book_with_a_number_that_is_not_one_loads_and_so_do_the_others() = runTest {
        val store = store()
        store.save(0, a)
        advanceUntilIdle()
        file(2).writeText(MusicXmlWriter.write(b).replace(Regex("tempo=\"[^\"]*\""), "tempo=\"NaN\"").replace(Regex("<per-minute>[^<]*"), "<per-minute>NaN"))
        val scores = store.loadScores()
        assertEquals(a, scores[0])
        assertEquals(b.line.items, scores[2].line.items)
    }

    /** An unreadable book's file stays until the book is written to: an empty save is not a write (the final review). */
    @Test
    fun an_unreadable_book_is_not_removed_by_an_empty_save() = runTest {
        assertTrue(dir.mkdirs())
        file(2).writeText("garbage")
        val store = store()
        store.loadScores()
        store.save(2, Score())
        advanceUntilIdle()
        assertEquals("garbage", file(2).readText())
        store.save(2, a)
        store.save(2, Score())
        advanceUntilIdle()
        assertFalse("written to, the book is the child's again", file(2).exists())
    }

    /** A wiped book whose file cannot go says so (the final review): the old tune would come back at the next start. */
    @Test
    fun a_delete_that_fails_is_logged() = runTest {
        assertTrue(File(file(1), "in-the-way").let { it.parentFile!!.mkdirs() && it.createNewFile() })
        store().save(1, Score())
        advanceUntilIdle()
        assertTrue(logged.toString(), logged.any { it.startsWith("flute.book_save_failed book=1") })
    }

    @Test
    fun a_file_that_cannot_be_read_is_an_empty_book_and_is_left_where_it_is() = runTest {
        assertTrue(dir.mkdirs())
        file(2).writeText("garbage")
        assertEquals(Score(), store().loadScores()[2])
        assertEquals("garbage", file(2).readText())
        assertTrue(logged.toString(), logged.any { it.startsWith("flute.book_unreadable book=2") })
    }

    @Test
    fun a_save_left_half_done_does_not_harm_the_book() = runTest {
        val store = store()
        store.save(0, a)
        advanceUntilIdle()
        AtomicFile(file(0)).startWrite().use { it.write("<score".toByteArray()) } // the process died before finishWrite
        assertEquals(a, store.loadScores()[0])
    }

    @Test
    fun a_book_written_by_hand_that_is_not_regular_comes_back_regular() = runTest {
        assertTrue(dir.mkdirs())
        val overFull = MusicXmlWriter.write(score(n(67, 8), time = TimeSignature.TWO_FOUR))
            .replace("<duration>8</duration>", "<duration>16</duration>")
            .replace("<type>half</type>", "<type>whole</type>")
        file(4).writeText(overFull)
        assertEquals(score(n(67, 16), time = TimeSignature.TWO_FOUR), store().loadScores()[4])
    }
}
