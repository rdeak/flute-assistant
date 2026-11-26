// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.data.musicxml

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import hr.bertlab.fluteassistant.core.log.LogTags
import hr.bertlab.fluteassistant.core.log.Logger
import hr.bertlab.fluteassistant.di.ApplicationScope
import hr.bertlab.fluteassistant.di.IoDispatcher
import hr.bertlab.fluteassistant.domain.flute.FileReading
import hr.bertlab.fluteassistant.domain.flute.Opened
import hr.bertlab.fluteassistant.domain.flute.OpenedFile
import hr.bertlab.fluteassistant.domain.flute.Refusal
import hr.bertlab.fluteassistant.domain.flute.TuneInbox
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.io.FilterInputStream
import java.io.InputStream
import javax.inject.Inject
import javax.inject.Singleton

/**
 * A file Android handed the app (a "view" of a MusicXML file, since stage 2, spec `2026-11-26-musicxml-tunes-in-design.md`,
 * "The file's way in"): read at once, off the main thread, while the app may still read the address; checked
 * ([OpenedFile.check]) and offered to the shelf through the [TuneInbox]. Nothing is copied to storage. It logs how the file
 * was labelled and how many bytes it had (`flute.file_open`) and, for a refusal, why (`flute.file_refused`), never its
 * name or address.
 */
@Singleton
class FileOpener @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val inbox: TuneInbox,
    private val logger: Logger,
    @param:IoDispatcher private val io: CoroutineDispatcher,
    @param:ApplicationScope private val scope: CoroutineScope,
) {
    private val lock = Any()

    /** The newest read's number: only it may offer, and [forget] makes every read in flight an old one. */
    private var newest = 0L

    /**
     * Reads [uri], labelled [type] by its sender (null for none), checks it and offers what it is. One that cannot be
     * opened at all is not a tune. Only the file opened last is offered, whichever read ends last (a slow drive).
     */
    fun open(uri: Uri, type: String?) {
        val mine = synchronized(lock) { ++newest }
        scope.launch(io) {
            var bytes = 0L
            val reading = try {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val counted = Counted(stream)
                    MusicXmlFile.read(counted).also { bytes = counted.count }
                }
            } catch (e: Exception) {
                null // no such address, or no permission to read it any more
            } ?: FileReading.Unreadable
            logger.i(LogTags.FLUTE, "flute.file_open", "type" to logged(type), "bytes" to bytes)
            // The check never throws on what the reader gives; one catch keeps "never throws" true for the whole way.
            val opened = try {
                OpenedFile.check(reading)
            } catch (e: Exception) {
                Opened.Refused(Refusal.NOT_A_TUNE)
            }
            if (opened is Opened.Refused) logger.i(LogTags.FLUTE, "flute.file_refused", "reason" to opened.reason.name.lowercase())
            synchronized(lock) { if (mine == newest) inbox.offer(opened) }
        }
    }

    /** The app was put away: a read still going offers nothing, and a tune waiting is let go. */
    fun forget() = synchronized(lock) {
        newest++
        inbox.clear()
    }

    /** [type] as logged: one of the types the app is offered for, `none`, or `other` (a sender's text is never logged). */
    private fun logged(type: String?): String = when (type) {
        null -> "none"
        in OFFERED_TYPES -> type
        else -> "other"
    }

    private companion object {
        /** The types the manifest offers the app for (MusicXML's two, and five general ones for a named file). */
        val OFFERED_TYPES = setOf(
            "application/vnd.recordare.musicxml+xml", "application/vnd.recordare.musicxml", "application/octet-stream",
            "application/xml", "text/xml", "application/zip", "application/x-zip-compressed",
        )
    }

    /** [input], counting the bytes read from it. */
    private class Counted(input: InputStream) : FilterInputStream(input) {
        var count = 0L
            private set

        override fun read(): Int = super.read().also { if (it >= 0) count++ }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int = super.read(buffer, offset, length).also { if (it > 0) count += it }
    }
}
