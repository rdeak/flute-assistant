// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.data.musicxml

import hr.bertlab.fluteassistant.domain.flute.Opened
import hr.bertlab.fluteassistant.domain.flute.OpenedFile
import java.io.File
import java.text.Normalizer

/**
 * The website's tune list read from `site/src/data/tunes.ts`, and the app's check over the tunes it may publish
 * ([LibraryTunesTest]). Test code: the app itself never reads the site.
 */
internal object LibraryGate {
    /** One entry of the list: its file's name and its source line, empty for none. */
    data class Entry(val file: String, val source: String)

    /** A name as the site compares it: a Mac may store a name decomposed. */
    fun same(name: String): String = Normalizer.normalize(name, Normalizer.Form.NFC)

    /**
     * The objects of the `entries` array in [text], in order, each its `file` and `source`. Strings may be in `'`, `"` or
     * a backtick, with `\` escapes; an object may hold others (a `title`). A field it cannot read fails, never skips.
     */
    fun entries(text: String): List<Entry> {
        val open = Regex("""entries\s*(?::[^=]*)?=\s*\[""").find(text) ?: error("no entries array")
        return objects(text, open.range.last + 1).map { body ->
            Entry(field(body, "file") ?: error("an entry with no file: $body"), field(body, "source") ?: error("an entry with no source: $body"))
        }
    }

    /** The sourced entries' files in [folder] that the app does not open as a tune, each with the reason. */
    fun refused(folder: File, entries: List<Entry>): List<String> =
        entries.filter { it.source.isNotBlank() }.mapNotNull { entry ->
            val file = folder.listFiles()!!.firstOrNull { same(it.name) == same(entry.file) } ?: return@mapNotNull "${entry.file} (no file)"
            when (val opened = OpenedFile.check(file.inputStream().use { MusicXmlFile.read(it) })) {
                is Opened.Tune -> null
                is Opened.Refused -> "${entry.file} (${opened.reason})"
            }
        }

    /** The top-level `{ … }` objects of the array whose first element starts at [from], up to its closing `]`. */
    private fun objects(text: String, from: Int): List<String> {
        val found = mutableListOf<String>()
        var depth = 0
        var start = -1
        var at = from
        while (at < text.length) {
            val c = text[at]
            when {
                c == '\'' || c == '"' || c == '`' -> at = endOfString(text, at)
                text.startsWith("//", at) || text.startsWith("/*", at) -> at = endOfComment(text, at)
                c == '{' -> if (depth++ == 0) start = at
                c == '}' -> if (--depth == 0) found += text.substring(start + 1, at)
                c == ']' && depth == 0 -> return found
            }
            at++
        }
        error("the entries array does not close")
    }

    /** The index of the quote that closes the string opening at [at]. */
    private fun endOfString(text: String, at: Int): Int {
        var i = at + 1
        while (text[i] != text[at]) i += if (text[i] == '\\') 2 else 1
        return i
    }

    /** The index of the last character of the comment starting at [at]: a line's end, or a block comment's slash. */
    private fun endOfComment(text: String, at: Int): Int =
        if (text.startsWith("//", at)) text.indexOf('\n', at).let { if (it < 0) text.length - 1 else it }
        else text.indexOf("*/", at + 2).let { if (it < 0) text.length - 1 else it + 1 }

    /** The string value of [name] at the top level of an entry's [body], unescaped; null when it has none. */
    private fun field(body: String, name: String): String? {
        var depth = 0
        var at = 0
        while (at < body.length) {
            val c = body[at]
            when {
                c == '\'' || c == '"' || c == '`' -> at = endOfString(body, at)
                body.startsWith("//", at) || body.startsWith("/*", at) -> at = endOfComment(body, at)
                c == '{' -> depth++
                c == '}' -> depth--
                depth == 0 && body.startsWith(name, at) && (at == 0 || !body[at - 1].isLetterOrDigit()) -> {
                    val value = Regex("""\G\s*:\s*(['"`])""").find(body, at + name.length)
                    if (value != null) {
                        val quote = value.range.last
                        return unescape(body.substring(quote + 1, endOfString(body, quote)))
                    }
                }
            }
            at++
        }
        return null
    }

    private fun unescape(raw: String): String = Regex("""\\(.)""").replace(raw) { it.groupValues[1] }
}
