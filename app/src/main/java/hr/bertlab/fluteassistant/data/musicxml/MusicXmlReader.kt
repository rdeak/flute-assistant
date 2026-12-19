// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.data.musicxml

import hr.bertlab.fluteassistant.domain.engrave.Engraver
import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import hr.bertlab.fluteassistant.domain.metronome.TempoBand
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.score.KeySignature
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Score
import org.xmlpull.v1.XmlPullParserException
import java.io.IOException
import java.io.StringReader

/** The text is not XML, or holds no part to read. */
class MusicXmlException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * MusicXML text read into a score (spec 2026-11-26, "The file"), leniently: the books' reader. It reads through the parser
 * an opened file is read with ([MusicXmlParser], since stage 2: one line of the first part, its first staff and voice,
 * the highest note of a chord, whole-bar rests and a `forward` as silences; its second part is the book's piano) and ignores what that could not hold: a note
 * it cannot write is left out, a time the metronome has not is 4/4, a key signature the app does not write is none. The
 * speed is brought onto the knob's ring, and what it read goes through [Engraver.regular], so it is always a regular
 * score: a book is never refused.
 */
object MusicXmlReader {
    /**
     * Throws [MusicXmlException] when [text] is not XML or holds no part, and for whatever else the parser trips on (a
     * character reference too large for a character, since the final review of 2026-11-26): never anything else.
     */
    fun read(text: String): Score = try {
        parse(text)
    } catch (e: XmlPullParserException) {
        throw MusicXmlException("not XML: ${e.message}", e)
    } catch (e: IOException) {
        throw MusicXmlException("not readable: ${e.message}", e)
    } catch (e: RuntimeException) {
        throw MusicXmlException("not readable: ${e.message}", e)
    }

    private fun parse(text: String): Score {
        val read = MusicXmlParser.parse(MusicXmlParser.newParser().apply { setInput(StringReader(text)) })
        if (read.parts == 0) throw MusicXmlException("no part")
        val beat = read.time ?: TimeSignature.FOUR_FOUR
        val key = read.fifths?.takeIf { it in KeySignature.WRITTEN }?.let(::KeySignature) ?: KeySignature.NONE
        val pickup = MusicXmlParser.pickupOf(read.measures, read.firstImplicit, Engraver.bar(beat))
        val piano = if (read.parts < 2) PianoPart.EMPTY else pianoOf(text)
        // Onto the speed knob's ring, as opening a book brings its speed (and the schema's tempo is never below nothing).
        return Engraver.regular(Score(beat, TempoBand.clamp(read.tempo ?: MetronomeConfig.DEFAULT_BPM), read.measures, key, pickup, piano))
    }

    /**
     * A book's piano, its second part ([MusicXmlWriter]), each bar where the bars before it end (never where the flute's
     * do: the flute's may be shorter), its end where the last bar's does. Whatever it trips on costs the book only its
     * piano (spec `2026-12-08-flute-piano-design.md`, "In a book").
     */
    private fun pianoOf(text: String): PianoPart = try {
        var at = PianoTime.ZERO
        val bars = PianoParser.bars(MusicXmlParser.newParser().apply { setInput(StringReader(text)) }, BOOK)
        PianoParser.part(bars.map { bar -> (at to bar).also { at += bar.length } })
    } catch (e: Exception) {
        PianoPart.EMPTY
    }

    /** A book's parts: the flute the first, the piano the second. */
    private val BOOK = Roles(flute = 0, piano = listOf(1), shared = false)
}
