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
import javax.inject.Inject
import javax.inject.Singleton

/**
 * A file Android handed the app (a "view" of a MusicXML file, since stage 2, spec `2026-11-26-musicxml-tunes-in-design.md`,
 * "The file's way in"): read at once, off the main thread, while the app may still read the address; checked
 * ([OpenedFile.check]) and offered to the flute through the [TuneInbox] (into the open slot since 2026-12-10; to the shelf before). Nothing is copied to storage. It logs how the file
 * was labeled and how many bytes it had (`flute.file_open`) and, for a refusal, why (`flute.file_refused`), never its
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
     * Reads [uri], labeled [type] by its sender (null for none), checks it and offers what it is. One that cannot be
     * opened at all is not a tune. Only the file opened last is offered, whichever read ends last (a slow drive).
     */
    fun open(uri: Uri, type: String?) = open(uri) { type }

    /**
     * Reads [uri], a file picked in Android's own picker, which hands over no label: the file's provider is asked for
     * it, with the read (the review of 2026-11-30: asked by the picker's callback, a slow or far provider held the screen).
     */
    fun openPicked(uri: Uri) = open(uri) { context.contentResolver.getType(uri) }

    /** [open], the label asked for ([label]) off the caller's thread, with the read; one that cannot be asked is none. */
    internal fun open(uri: Uri, label: () -> String?) {
        val mine = synchronized(lock) {
            inbox.expect()
            ++newest
        }
        scope.launch(io) {
            val type = try {
                label()
            } catch (e: Exception) {
                null // the provider will not say: no permission to ask it, or it is gone
            }
            var bytes = 0L
            val reading = try {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val counted = MusicXmlFile.Counted(stream)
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
            if (opened is Opened.Refused) {
                // Why, never what (since 2026-12-02): which gaps, an out-of-range key, double signs, notes under c¹, an
                // uneven bar, the steps written out. No word or note of the file.
                val cause = opened.cause
                logger.i(
                    LogTags.FLUTE, "flute.file_refused",
                    "reason" to opened.reason.name.lowercase(),
                    "gaps" to cause.gaps.takeIf { it.isNotEmpty() }?.joinToString(",") { it.name.lowercase() },
                    "key" to cause.key,
                    "doubles" to cause.doubles,
                    "below" to cause.belowStaff,
                    "uneven" to cause.uneven,
                    "steps" to cause.steps,
                )
            }
            synchronized(lock) { if (mine == newest) inbox.offer(opened) }
        }
    }

    /** The app was put away: a read still going offers nothing, and a tune the flute has not yet taken is let go. */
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
}
