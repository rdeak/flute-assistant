// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.data.musicxml

import org.xmlpull.v1.XmlPullParser

/**
 * Which of a file's parts is played as what, by their places in the file (the first `part` is 0): the [flute]'s line is
 * read from one part, and the [piano] from the parts in its list, its first the upper hand. [shared]: the file is only a
 * piano, whose right hand's tune is the flute's ([MusicXmlParts.roles]).
 */
internal data class Roles(val flute: Int, val piano: List<Int>, val shared: Boolean) {
    companion object {
        /** A file with no piano: the flute is its first part, as before there was a piano. */
        val FLUTE_ALONE = Roles(0, emptyList(), false)
    }
}

/** Reads a file's parts for their [Roles] (spec `2026-12-08-flute-piano-design.md`, "From a file"). */
internal object MusicXmlParts {
    /** The words a part's name calls a keyboard by, in any case. */
    private val KEYBOARD_NAMES = listOf("piano", "klavir")

    /** The words a part's name calls a flute by, in any case: such a part is never a keyboard by its program alone. */
    private val FLUTE_NAMES = listOf("flute", "flauta", "flauto", "flöte", "flûte", "piccolo")

    /** The General MIDI programs of the pianos, MusicXML's numbering. */
    private val PIANO_PROGRAMS = 1..8

    /**
     * The roles in [parser]'s input, which it must have; throws whatever the parser throws. The piano is the first part
     * with two staves or more; with none, the first that calls itself a keyboard (an `instrument-sound` of
     * `keyboard.`, or "piano" or "klavir" in its part or instrument name), with the next such part as its lower hand;
     * with none of those, the same by a MIDI program 1 to 8, which some programs give every part, so a part whose name
     * or sound says it is a flute is not a keyboard by it (the final review of 2026-12-09). The flute is the first other part. With no other part the piano's first part is the flute's
     * too, [Roles.shared]; with no piano, [Roles.FLUTE_ALONE].
     */
    fun roles(parser: XmlPullParser): Roles {
        val keyboards = mutableSetOf<String>() // by a name or a sound
        val byProgram = mutableSetOf<String>() // by a program alone, not named or sounding as a flute
        var listed: String? = null // the `score-part` being read, by its id
        var keyboard = false
        var program = false
        var flutey = false // named or sounding as a flute
        val parts = mutableListOf<Seen>()
        var inPart = false
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            when (parser.eventType) {
                XmlPullParser.START_TAG -> {
                    MusicXmlParser.checkDepth(parser)
                    when (parser.name) {
                        "score-part" -> {
                            listed = parser.getAttributeValue(null, "id").orEmpty()
                            keyboard = false
                            program = false
                            flutey = false
                        }
                        "part-name", "instrument-name" -> if (listed != null) {
                            val name = parser.nextText().lowercase()
                            if (KEYBOARD_NAMES.any { it in name }) keyboard = true
                            if (FLUTE_NAMES.any { it in name }) flutey = true
                        }
                        "instrument-sound" -> if (listed != null) {
                            val sound = parser.nextText().trim()
                            if (sound.startsWith("keyboard.")) keyboard = true
                            if (sound.startsWith("wind.flutes")) flutey = true
                        }
                        "midi-program" -> if (listed != null && parser.nextText().trim().toIntOrNull() in PIANO_PROGRAMS) program = true
                        "part" -> {
                            parts += Seen(parser.getAttributeValue(null, "id"))
                            inPart = true
                        }
                        "staves" -> if (inPart) {
                            parser.nextText().trim().toIntOrNull()?.let { parts.last().staves = maxOf(parts.last().staves, it) }
                        }
                    }
                }
                XmlPullParser.END_TAG -> when (parser.name) {
                    "score-part" -> {
                        if (keyboard) listed?.let { keyboards += it }
                        if (!keyboard && program && !flutey) listed?.let { byProgram += it }
                        listed = null
                    }
                    "part" -> inPart = false
                }
            }
        }
        val called = keyboards.ifEmpty { byProgram }
        val calls = parts.map { it.id != null && it.id in called }
        val twoStaves = parts.indexOfFirst { it.staves >= 2 }
        val piano = when {
            twoStaves >= 0 -> listOf(twoStaves)
            else -> {
                val first = calls.indexOf(true)
                if (first < 0) emptyList() else listOfNotNull(first, (first + 1 until parts.size).firstOrNull { calls[it] })
            }
        }
        val flute = parts.indices.firstOrNull { it !in piano }
        return when {
            piano.isEmpty() -> Roles.FLUTE_ALONE
            flute == null -> Roles(piano.first(), piano, shared = true)
            else -> Roles(flute, piano, shared = false)
        }
    }

    /** A `part` as met: its [id] and the most staves it has. */
    private class Seen(val id: String?) {
        var staves = 1
    }
}
