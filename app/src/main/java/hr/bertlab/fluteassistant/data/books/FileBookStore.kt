// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.data.books

import androidx.core.util.AtomicFile
import hr.bertlab.fluteassistant.core.log.LogTags
import hr.bertlab.fluteassistant.core.log.Logger
import hr.bertlab.fluteassistant.data.musicxml.MusicXmlException
import hr.bertlab.fluteassistant.data.musicxml.MusicXmlReader
import hr.bertlab.fluteassistant.data.musicxml.MusicXmlWriter
import hr.bertlab.fluteassistant.di.ApplicationScope
import hr.bertlab.fluteassistant.di.BooksDir
import hr.bertlab.fluteassistant.di.IoDispatcher
import hr.bertlab.fluteassistant.domain.flute.BookStore
import hr.bertlab.fluteassistant.domain.flute.Songbook
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.settings.SettingsStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The shelf's books as MusicXML files, `book_0.musicxml` to `book_5.musicxml` in [dir] (`files/books`); an empty book
 * has no file (spec 2026-11-26, "Storage and the one-time conversion"). Every disk access runs on one thread taken from
 * [io], loads too, in the order asked, so a load follows every save asked before it. A save is started at once on
 * [scope], which outlives the screen, and written to a temporary file that then takes the old one's place
 * ([AtomicFile]): the process dying in the middle leaves the whole old book or the whole new one. [AtomicFile] only logs a
 * rename that failed, so a write counts once the file on disk is what was written. A save of the tune the store last
 * wrote to that book is no write.
 *
 * The first load converts what older builds kept in the settings ([LegacyBooks]): each book that is not empty and has no
 * file yet is written, and each book's old key goes once its file is there (since the final review of 2026-11-26: book
 * by book, so a book wiped after its conversion stays wiped); a book whose write failed keeps its key, so the next load
 * tries again, and shows its tune all the same, so what the child writes into it starts from it. That key goes with the
 * first save of the book the disk takes, its file written or, for a wipe, gone (since the review of 2026-11-27: an
 * empty save left the key, and the next start wrote the wiped tune back). A conversion never
 * writes an old tune over a file already there. A file that cannot be read is an empty book, left where it is until
 * that book is written to, an empty save being no write; the other five are not affected.
 */
@Singleton
class FileBookStore @Inject constructor(
    @param:BooksDir private val dir: File,
    private val settings: SettingsStore,
    private val logger: Logger,
    @IoDispatcher io: CoroutineDispatcher,
    @param:ApplicationScope private val scope: CoroutineScope,
) : BookStore {

    private val disk = io.limitedParallelism(1)

    /** The books whose file could not be read: an empty save leaves the file (touched on [disk] only). */
    private val unreadable = mutableSetOf<Int>()

    /**
     * The tune this store last wrote to each book's file, none when it wrote none or the file is gone (touched on [disk]
     * only): a save of that tune again is no write. A quick tap saves at the press and at the release, and a book left
     * after a new beat is saved twice.
     */
    private val written = arrayOfNulls<Score>(Songbook.SIZE)

    /**
     * The books whose conversion failed at the last load, their old keys still stored (touched on [disk] only): the
     * first save of one that the disk takes removes its key ([settled]).
     */
    private val unconverted = mutableSetOf<Int>()

    override suspend fun loadScores(): List<Score> = withContext(disk) {
        val failed = convert()
        List(Songbook.SIZE) { failed[it] ?: read(it) }
    }

    override fun save(index: Int, score: Score) {
        scope.launch(disk) { write(index, score) }
    }

    override suspend fun saveNow(index: Int, score: Score): Boolean = scope.async(disk) { write(index, score) }.await()

    private fun file(index: Int) = File(dir, "book_$index.musicxml")

    /** Converts the old strings that are left; gives the scores of the books whose write failed, by index. */
    private fun convert(): Map<Int, Score> {
        val stored = settings.loadStoredTunes()
        if (stored.isEmpty) return emptyMap()
        val open = settings.loadOpenBook()
        // The old single tune still stored, with no book's string beside it, is a phone from before the shelf whose
        // book 0 the disk has not taken yet, whatever book was opened since (the review of 2026-11-28): every build
        // with a shelf removed that key as it stored its first open book, and this store removes it with book 0. An
        // open book stored by leaving book 0 after its write failed is no shelf of old strings.
        val shelf = open.takeUnless { stored.tune != null && stored.books.all { it == null } }
        val scores = LegacyBooks.scores(shelf, stored, settings.loadMetronomeConfig())
        var books = 0
        val failed = mutableMapOf<Int, Score>()
        val done = mutableSetOf<Int>()
        unconverted.clear() // this load's own writes are counted here
        scores.forEachIndexed { index, score ->
            when {
                score.isEmpty || file(index).isFile -> done += index
                write(index, score) -> {
                    books++
                    done += index
                }
                else -> failed[index] = score
            }
        }
        clearOldKeys(done, open)
        unconverted += failed.keys
        logger.i(LogTags.FLUTE, "flute.books_converted", "books" to books, "failed" to failed.size)
        return failed
    }

    /**
     * Removes the old keys of [books], each on the disk the new way or with nothing to write, [open] being the open
     * book as stored. The old single tune is book 0's: its key goes with book 0 and never before it (since the review
     * of 2026-11-28: it went as soon as an open book was stored, and with it a tune the disk had not taken), and with
     * no open book stored book 0 is opened in that edit.
     */
    private fun clearOldKeys(books: Set<Int>, open: Int?) {
        settings.clearStoredTunes(books, tune = 0 in books, openBook = if (open == null && 0 in books) 0 else null)
    }

    /** The disk holds book [index] as it was last saved, its file written or gone: an old key it still had goes. */
    private fun settled(index: Int) {
        if (unconverted.remove(index)) clearOldKeys(setOf(index), settings.loadOpenBook())
    }

    /** Book [index]'s score; an empty one when it has no file or one that cannot be read (logged, and left in place). */
    private fun read(index: Int): Score = try {
        MusicXmlReader.read(String(AtomicFile(file(index)).readFully(), Charsets.UTF_8)).also { unreadable -= index }
    } catch (_: FileNotFoundException) {
        Score()
    } catch (e: IOException) {
        unreadable(index, e)
    } catch (e: MusicXmlException) {
        unreadable(index, e)
    }

    private fun unreadable(index: Int, error: Exception): Score {
        unreadable += index
        written[index] = null
        logger.w(LogTags.FLUTE, "flute.book_unreadable", "book" to index, error = error)
        return Score()
    }

    /** Writes [score] as book [index] (an empty score removes its file); says whether the disk now holds it. */
    private fun write(index: Int, score: Score): Boolean {
        val file = file(index)
        val atomic = AtomicFile(file)
        if (score.isEmpty) {
            if (index in unreadable) return true // not the child's: left in place until the book is written to
            written[index] = null
            atomic.delete()
            if (!file.exists()) {
                settled(index)
                return true
            }
            logger.w(LogTags.FLUTE, "flute.book_save_failed", "book" to index, error = IOException("$file was not removed"))
            return false
        }
        if (written[index] == score) return true // the file holds it already
        unreadable -= index
        written[index] = null
        val bytes = MusicXmlWriter.write(score).toByteArray(Charsets.UTF_8)
        var out: FileOutputStream? = null
        return try {
            out = atomic.startWrite()
            out.write(bytes)
            atomic.finishWrite(out)
            out = null
            // The bytes, not their count (the review of 2026-11-28): an old file left by a rename that failed is as long
            // as the new one whenever only a note's letter changed.
            if (!file.isFile || !file.readBytes().contentEquals(bytes)) throw IOException("$file was not written")
            written[index] = score
            settled(index)
            true
        } catch (e: IOException) {
            out?.let(atomic::failWrite)
            logger.w(LogTags.FLUTE, "flute.book_save_failed", "book" to index, error = e)
            false
        }
    }
}
