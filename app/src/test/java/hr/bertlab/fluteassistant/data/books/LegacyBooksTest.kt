// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.data.books

import hr.bertlab.fluteassistant.domain.edit.HoldLength.DOTTED_HALF
import hr.bertlab.fluteassistant.domain.edit.HoldLength.EIGHTH
import hr.bertlab.fluteassistant.domain.edit.HoldLength.HALF
import hr.bertlab.fluteassistant.domain.edit.HoldLength.QUARTER
import hr.bertlab.fluteassistant.domain.edit.HoldLength.WHOLE
import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import hr.bertlab.fluteassistant.domain.metronome.TempoBand
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.Silence
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.note
import hr.bertlab.fluteassistant.domain.score.s
import hr.bertlab.fluteassistant.domain.settings.StoredTunes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What the builds before MusicXML stored becomes (the one-time conversion, spec 2026-11-26): `TuneTest`'s decoding cases
 * and `SongbookTest`'s `decode` and `restore`, each read as the line of the score it is converted to.
 */
class LegacyBooksTest {
    private val config = MetronomeConfig()

    /** Book 0's line when it is stored as [text] at [bpm] in 4/4. */
    private fun line(text: String, bpm: Int = 100): List<LineItem> =
        LegacyBooks.scores(0, StoredTunes(listOf("$bpm;FOUR_FOUR;$text") + List(5) { null }, null), config)[0].line.items

    private fun empty(score: Score, time: TimeSignature, tempo: Int) {
        assertTrue(score.line.items.isEmpty())
        assertEquals(time, score.time)
        assertEquals(tempo, score.tempo)
    }

    // ---- The plan's cases ----

    @Test
    fun `presses tied by the join key are the one note they were drawn as`() =
        assertEquals(listOf(n(60, 6), n(62, 4)), line("60:2,60:1:s,62:2"))

    @Test
    fun `rests side by side are one silence and a breath that opens a tune is dropped`() =
        assertEquals(listOf(n(60, 4), s(12), Breath, n(62, 1)), line("b,60:2,r:2,r:4,b,62:1:16"))

    @Test
    fun `old held milliseconds keep their rhythm`() =
        assertEquals(listOf(n(60, 2), n(62, 4), n(64, 8)), line("60:300,62:500,64:1000")) // at the book's 100

    @Test
    fun `a book keeps its beat and speed`() {
        val score = LegacyBooks.scores(0, StoredTunes(listOf("72;SIX_EIGHT;60:2") + List(5) { null }, null), config)[0]
        assertEquals(TimeSignature.SIX_EIGHT, score.time)
        assertEquals(72, score.tempo)
    }

    /** A damaged speed (the final review: `-5` wrote a file the schema refuses) is brought onto the knob's ring. */
    @Test
    fun `a speed off the ring is brought onto it`() {
        val scores = LegacyBooks.scores(0, StoredTunes(listOf("-5;FOUR_FOUR;60:2", "999;FOUR_FOUR;60:2") + List(4) { null }, null), config)
        assertEquals(TempoBand.MIN_BPM, scores[0].tempo)
        assertEquals(TempoBand.MAX_BPM, scores[1].tempo)
    }

    // ---- TuneTest's decoding ----

    @Test
    fun `half beats are read as lengths`() {
        assertEquals(listOf(note(60, EIGHTH), note(67, QUARTER), note(69, DOTTED_HALF), note(84, WHOLE)), line("60:1,67:2,69:6,84:8"))
        assertTrue(line("").isEmpty())
    }

    @Test
    fun `a tune saved as held times becomes lengths at the tempo given`() {
        assertEquals(listOf(note(60, EIGHTH), note(62, QUARTER), note(64, HALF), note(65, WHOLE)), line("60:300,62:450,64:1000,65:2000", bpm = 120))
        assertEquals(listOf(note(60, QUARTER)), line("60:450")) // 0.75 of a beat
    }

    @Test
    fun `decode drops what it cannot read, rounds odd lengths and ignores a pause field`() =
        assertEquals(listOf(note(60, QUARTER), note(72, HALF), note(74, HALF)), line("60:2,x:1,97:2,67,72:4:150, ,74:3,76:0,77:-2", bpm = 120))

    @Test
    fun `rests and breaths next to notes, rests side by side one silence`() =
        assertEquals(listOf(n(60, 4), s(2), n(67, 8), Breath, s(28)), line("60:2,r:1,67:4,b,r:6,r:8", bpm = 120))

    @Test
    fun `rests and breaths are read leniently`() =
        assertEquals(listOf(s(20), Breath, s(8)), line("r:2,r:20,r,r:0,r:x, b ,r:3:150", bpm = 120))

    @Test
    fun `no two breaths in a row, notes off the flute dropped, the cap kept`() {
        assertEquals(listOf(n(60, 4), Breath, s(8), Breath), line("b,60:2,b,97:2,b,r:4,b,b"))
        assertEquals(200, line(List(125) { "r:2,b" }.joinToString(",")).size)
        assertEquals(200, line(List(250) { "60:2" }.joinToString(",")).size)
        assertEquals(listOf(n(62, 8)), line("97:2,62:4"))
        assertEquals(listOf(n(96, 4), n(85, 4)), line("96:2,97:2,59:2,85:2"))
    }

    @Test
    fun `a third field s reads as joined and any other is ignored`() {
        assertEquals(listOf(n(60, 4), n(62, 4, slurred = true)), line("60:2,62:2:s"))
        assertEquals(listOf(n(60, 4), n(62, 4)), line("60:2,62:2:x"))
    }

    @Test
    fun `a join is dropped where the step before is not a note`() {
        assertEquals(listOf(n(60, 4)), line("60:2:s"))
        assertEquals(listOf(s(4), n(62, 4)), line("r:2,62:2:s"))
        assertEquals(listOf(n(60, 4), Breath, n(62, 4)), line("60:2,b,62:2:s"))
    }

    @Test
    fun `black notes are kept and notes outside c4 to c7 dropped`() =
        assertEquals(listOf(n(66, 4), n(70, 8)), line("66:2,97:2,59:2,70:4"))

    @Test
    fun `a sixteenth is an eighth's value with its marker`() {
        assertEquals(listOf(n(60, 1), n(62, 1, slurred = true), s(1)), line("60:1:16,62:1:s:16,r:1:16"))
        assertEquals(listOf(n(60, 4), s(8)), line("60:2:16,r:4:16")) // the marker means nothing on a longer value
    }

    @Test
    fun `a held time from before lengths were snapped never becomes a sixteenth`() =
        assertEquals(listOf(n(60, 2)), line("60:300", bpm = 60))

    // ---- SongbookTest's decode and restore ----

    @Test
    fun `a missing or broken book falls back to the metronome's speed and beat`() {
        val config = MetronomeConfig(bpm = 80, timeSignature = TimeSignature.SIX_EIGHT)
        val scores = LegacyBooks.scores(0, StoredTunes(listOf(null, "garbage", "x;NINE_NINE;60:2", null, null, null), null), config)
        empty(scores[0], TimeSignature.SIX_EIGHT, 80)
        empty(scores[1], TimeSignature.SIX_EIGHT, 80)
        assertEquals(listOf(n(60, 4)), scores[2].line.items)
        assertEquals(TimeSignature.SIX_EIGHT, scores[2].time)
        assertEquals(80, scores[2].tempo)
    }

    @Test
    fun `an old tune's ms are read at the book's own bpm`() {
        // 1000 ms at 60 bpm is one beat: a quarter; at the metronome's 120 it would be a half.
        val scores = LegacyBooks.scores(0, StoredTunes(listOf("60;FOUR_FOUR;60:1000") + List(5) { null }, null), MetronomeConfig(bpm = 120))
        assertEquals(listOf(n(60, 4)), scores[0].line.items)
    }

    @Test
    fun `the oldest builds' single tune becomes the first book at the metronome's speed and beat`() {
        val config = MetronomeConfig(bpm = 90, timeSignature = TimeSignature.THREE_FOUR)
        val scores = LegacyBooks.scores(null, StoredTunes(List(6) { null }, "60:2,67:4"), config)
        assertEquals(listOf(n(60, 4), n(67, 8)), scores[0].line.items)
        assertEquals(TimeSignature.THREE_FOUR, scores[0].time)
        assertEquals(90, scores[0].tempo)
        assertEquals(6, scores.size)
        assertTrue(scores.drop(1).all { it.isEmpty })
    }

    @Test
    fun `nothing stored at all gives six empty books`() {
        val config = MetronomeConfig(bpm = 70, timeSignature = TimeSignature.TWO_FOUR)
        val scores = LegacyBooks.scores(null, StoredTunes(List(6) { null }, null), config)
        assertEquals(6, scores.size)
        scores.forEach { empty(it, TimeSignature.TWO_FOUR, 70) }
    }

    @Test
    fun `the old tune is ignored once a shelf was stored, even with every book empty`() =
        assertTrue(LegacyBooks.scores(3, StoredTunes(List(6) { null }, "60:2"), MetronomeConfig()).all { it.isEmpty })

    @Test
    fun `each stored book is read and a short shelf padded with empty ones`() {
        val config = MetronomeConfig(bpm = 100)
        val scores = LegacyBooks.scores(2, StoredTunes(listOf("96;THREE_FOUR;60:2", null, "70;TWO_FOUR;72:8"), null), config)
        assertEquals(6, scores.size)
        assertEquals(listOf(n(60, 4)), scores[0].line.items)
        assertEquals(TimeSignature.THREE_FOUR, scores[0].time)
        assertEquals(96, scores[0].tempo)
        empty(scores[1], TimeSignature.FOUR_FOUR, 100)
        assertEquals(listOf(n(72, 16)), scores[2].line.items)
        assertEquals(TimeSignature.TWO_FOUR, scores[2].time)
        assertEquals(70, scores[2].tempo)
        scores.drop(3).forEach { empty(it, TimeSignature.FOUR_FOUR, 100) }
    }
}
