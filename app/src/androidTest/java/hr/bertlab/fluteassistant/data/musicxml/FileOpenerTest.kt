// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.data.musicxml

import android.content.Context
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import hr.bertlab.fluteassistant.domain.flute.Opened
import hr.bertlab.fluteassistant.domain.flute.Refusal
import hr.bertlab.fluteassistant.domain.flute.TuneInbox
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.fakes.FakeLogger
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.coroutines.CoroutineContext

/**
 * A file Android hands the app, read off the main thread, checked and offered to the shelf (stage 2, spec "The file's
 * way in"), on real files under the test's cache folder: the same on the JVM (Robolectric) and on the emulator. What is
 * logged says how the file was labeled and how many bytes it had, never its name or address.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class FileOpenerTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val inbox = TuneInbox()
    private lateinit var dir: File

    private val logger = FakeLogger()
    private val logged: List<String> get() = logger.lines

    @Before
    fun setUp() {
        dir = File(context.cacheDir, "opener_test").apply {
            deleteRecursively()
            mkdirs()
        }
    }

    @After
    fun tearDown() {
        dir.deleteRecursively()
    }

    /** An opener that reads on the test's own scope: `advanceUntilIdle` runs only foreground work, not `backgroundScope`'s. */
    private fun TestScope.opener() = FileOpener(context, inbox, logger, StandardTestDispatcher(testScheduler), this)

    @Test
    fun a_good_file_is_offered_as_a_tune() = runTest {
        val tune = score(n(67, 4), n(69, 4))
        val file = File(dir, "tune.musicxml").apply { writeText(MusicXmlWriter.write(tune)) }
        opener().open(Uri.fromFile(file), "application/vnd.recordare.musicxml+xml")
        advanceUntilIdle()
        assertEquals(Opened.Tune(tune), inbox.opened.value)
    }

    /** Since 2026-12-02 the log says why (spec `2026-12-02-file-spelling-reading-design.md`): a triplet is a gap. */
    @Test
    fun a_triplet_file_logs_its_gap() = runTest {
        // A quarter marked as a triplet's (three in the time of two): a value the app cannot write yet.
        val triplet = MusicXmlWriter.write(score(n(67, 4))).replaceFirst(
            "</type>",
            "</type><time-modification><actual-notes>3</actual-notes><normal-notes>2</normal-notes></time-modification>",
        )
        val file = File(dir, "tune.musicxml").apply { writeText(triplet) }
        opener().open(Uri.fromFile(file), null)
        advanceUntilIdle()
        assertEquals(Refusal.NOT_WRITTEN_YET, (inbox.opened.value as Opened.Refused).reason)
        assertEquals("value", logger.events.last().fields["gaps"])
    }

    @Test
    fun a_key_past_seven_signs_logs_its_fifths() = runTest {
        val file = File(dir, "tune.musicxml").apply { writeText(MusicXmlWriter.write(score(n(67, 4))).replace("<fifths>0</fifths>", "<fifths>8</fifths>")) }
        opener().open(Uri.fromFile(file), null)
        advanceUntilIdle()
        assertEquals(Refusal.NOT_WRITTEN_YET, (inbox.opened.value as Opened.Refused).reason)
        assertEquals(8, logger.events.last().fields["key"])
    }

    @Test
    fun a_file_with_a_low_note_is_offered_as_a_refusal_and_logged() = runTest {
        val file = File(dir, "Grandma's secret tune.musicxml").apply { writeText(MusicXmlWriter.write(score(n(59, 4)))) }
        opener().open(Uri.fromFile(file), null)
        advanceUntilIdle()
        assertEquals(Refusal.OFF_THE_FLUTE, (inbox.opened.value as Opened.Refused).reason)
        assertEquals(listOf("flute.file_open", "flute.file_refused"), logger.events.map { it.event })
        assertEquals("flute.file_open type=none bytes=${file.length()}", logged.first())
        // The cause beside the reason (since 2026-12-02); LogLine writes a null as "none" on the phone.
        assertEquals(
            mapOf("reason" to "off_the_flute", "gaps" to null, "key" to null, "doubles" to 0, "below" to 0, "uneven" to false, "steps" to 1),
            logger.events.last().fields,
        )
        assertTrue("no line names the file", logged.none { "secret" in it || "opener_test" in it })
    }

    /**
     * Two files in flight (M2): the one opened last is the one offered, even when the first one's read ends after it (a
     * slow drive). The reads run last in, first out here, so the first file's read ends last.
     */
    @Test
    fun the_file_opened_last_is_the_one_offered() = runTest {
        val reads = ArrayDeque<Runnable>()
        val lastInFirstOut = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) = reads.addFirst(block)
        }
        val first = File(dir, "first.musicxml").apply { writeText(MusicXmlWriter.write(score(n(67, 4)))) }
        val second = File(dir, "second.musicxml").apply { writeText(MusicXmlWriter.write(score(n(69, 4)))) }
        val opener = FileOpener(context, inbox, logger, lastInFirstOut, this)
        opener.open(Uri.fromFile(first), null)
        opener.open(Uri.fromFile(second), null)
        while (reads.isNotEmpty()) reads.removeFirst().run()
        advanceUntilIdle()
        assertEquals(Opened.Tune(score(n(69, 4))), inbox.opened.value)
    }

    /**
     * The app put away before a slow read ends (M1: the parent went Home): nothing is offered, so the next person to
     * open the app finds no tune waiting.
     */
    @Test
    fun a_read_that_ends_after_the_app_was_put_away_is_not_offered() = runTest {
        val file = File(dir, "tune.musicxml").apply { writeText(MusicXmlWriter.write(score(n(67, 4)))) }
        val opener = opener()
        opener.open(Uri.fromFile(file), null)
        opener.forget()
        advanceUntilIdle()
        assertEquals(null, inbox.opened.value)
    }

    /**
     * Android's picker covers the app, which is put away (`forget` on onStop) before the picked file's address comes: a
     * read begun after that is the newest and is offered (the final review of 2026-12-11, Important 2: the flute's Load
     * drawer's 📂 depends on it).
     */
    @Test
    fun a_file_picked_after_the_app_was_put_away_is_offered() = runTest {
        val tune = score(n(67, 4), n(69, 4))
        val file = File(dir, "tune.musicxml").apply { writeText(MusicXmlWriter.write(tune)) }
        val opener = opener()
        opener.forget()
        opener.openPicked(Uri.fromFile(file))
        advanceUntilIdle()
        assertEquals(Opened.Tune(tune), inbox.opened.value)
    }

    @Test
    fun putting_the_app_away_lets_a_waiting_tune_go() = runTest {
        inbox.offer(Opened.Tune(score(n(67, 4))))
        opener().forget()
        assertEquals(null, inbox.opened.value)
    }

    /** The type a sender gave is logged only as one of the types the app is offered for, else `other` (M9). */
    @Test
    fun a_type_the_app_is_not_offered_for_is_logged_as_other() = runTest {
        val file = File(dir, "tune.musicxml").apply { writeText(MusicXmlWriter.write(score(n(67, 4)))) }
        opener().open(Uri.fromFile(file), "text/plain; name=Grandma's secret tune")
        advanceUntilIdle()
        assertEquals("flute.file_open type=other bytes=${file.length()}", logged.first())
    }

    /**
     * A picked file's label is its provider's to give, and a slow or far one takes its time (the review of 2026-11-30:
     * asked by the picker's callback, it held the screen): it is asked with the read, never by the caller.
     */
    @Test
    fun a_label_is_asked_with_the_read_not_by_the_caller() = runTest {
        val file = File(dir, "tune.musicxml").apply { writeText(MusicXmlWriter.write(score(n(67, 4)))) }
        var asked = false
        opener().open(Uri.fromFile(file)) {
            asked = true
            "application/xml"
        }
        assertFalse("asked by the caller", asked)
        advanceUntilIdle()
        assertEquals("flute.file_open type=application/xml bytes=${file.length()}", logged.first())
    }

    /** A provider that will not say (no permission to ask, or gone) leaves the label none, and the file is read all the same. */
    @Test
    fun a_label_that_cannot_be_asked_is_none_and_the_file_is_read() = runTest {
        val tune = score(n(67, 4))
        val file = File(dir, "tune.musicxml").apply { writeText(MusicXmlWriter.write(tune)) }
        opener().open(Uri.fromFile(file)) { throw SecurityException("no") }
        advanceUntilIdle()
        assertEquals("flute.file_open type=none bytes=${file.length()}", logged.first())
        assertEquals(Opened.Tune(tune), inbox.opened.value)
    }

    /** A file picked in Android's picker goes the way a file opened with the app goes; a plain file has no provider to label it. */
    @Test
    fun a_picked_file_is_offered_as_a_tune() = runTest {
        val tune = score(n(67, 4), n(69, 4))
        val file = File(dir, "tune.musicxml").apply { writeText(MusicXmlWriter.write(tune)) }
        opener().openPicked(Uri.fromFile(file))
        advanceUntilIdle()
        assertEquals(Opened.Tune(tune), inbox.opened.value)
        assertEquals("flute.file_open type=none bytes=${file.length()}", logged.first())
    }

    @Test
    fun an_address_that_cannot_be_opened_is_not_a_tune() = runTest {
        opener().open(Uri.fromFile(File(dir, "missing.musicxml")), "application/xml")
        advanceUntilIdle()
        assertEquals(Opened.Refused(Refusal.NOT_A_TUNE), inbox.opened.value)
    }
}
