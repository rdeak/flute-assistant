// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.edit

import hr.bertlab.fluteassistant.domain.engrave.Engraver
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.perform.Playback
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.Hand
import hr.bertlab.fluteassistant.domain.score.Measure
import hr.bertlab.fluteassistant.domain.score.NoteValue
import hr.bertlab.fluteassistant.domain.score.PianoNote
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Rest
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.randomPickup
import hr.bertlab.fluteassistant.domain.score.randomScore
import hr.bertlab.fluteassistant.domain.score.s
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.domain.tuner.NoteSpelling
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * The flute's changes keep the piano (spec, "The piano part"): every key, a new beat, a file's check and a book's reading
 * make a new `Score` with the same piano part, and wiping the flute's line leaves a tune that is not empty.
 */
class PianoCarriedTest {

    private val piano = PianoPart.of(
        listOf(
            PianoNote(Pitch.of(48), PianoTime.ZERO, PianoTime(192), Hand.LOWER),
            PianoNote(Pitch.of(64), PianoTime(48), PianoTime(96), Hand.UPPER),
        ),
        end = PianoTime(384),
    )

    private val withPiano = score(n(72, 4), n(74, 4), s(4), n(76, 8)).copy(piano = piano)

    private val quarter = Playback.durationMs(HoldLength.QUARTER.duration, ScoreWriter.WRITING_PULSE)

    /** The letter key of the white note [midi], after choosing its octave (as `ScoreWriterTest` names a key). */
    private fun ScoreWriter.key(midi: Int): Int {
        chooseOctave(Math.floorDiv(midi - 60, 12) + 1)
        return NoteSpelling.letterOf(midi)
    }

    /** Presses the key of [midi] (null: the rest key) at [at], holds it for [heldMs] and lets go. */
    private fun ScoreWriter.tap(midi: Int?, at: Long, heldMs: Long = quarter) {
        press(midi?.let { key(it) }, at)
        release(at + heldMs)
    }

    @Test
    fun `every key keeps the piano`() {
        val writer = ScoreWriter(withPiano)
        var now = 0L
        fun kept(what: String, change: () -> Unit) {
            val before = writer.score
            change()
            assertNotSame("$what changed nothing", before, writer.score)
            assertSame(what, piano, writer.score.piano)
            now += 10_000
        }
        kept("a note") { writer.tap(77, now) }
        kept("a rest") { writer.tap(null, now) }
        kept("a breath") { writer.breath() }
        kept("⌒") { writer.join(); writer.tap(79, now) }
        kept("♯♭") { writer.sign(); writer.tap(77, now) }
        kept("erase") { writer.erase() }
        kept("a chosen step replaced") { writer.select(0); writer.tap(81, now) }
        kept("a chosen step erased") { writer.select(1); writer.erase() }
    }

    @Test
    fun `wiping the flute keeps the piano and the tune is not empty`() {
        val writer = ScoreWriter(withPiano)
        repeat(10) { writer.erase() }
        assertTrue(writer.tune.isEmpty())
        assertSame(piano, writer.score.piano)
        assertFalse(writer.score.isEmpty)
        // The next note starts a flute line beside it.
        writer.tap(72, 0L)
        assertSame(piano, writer.score.piano)
    }

    @Test
    fun `a new beat, a file's check and a book's reading keep it`() {
        val writer = ScoreWriter(withPiano)
        assertTrue(writer.retime(TimeSignature.THREE_FOUR))
        assertSame(piano, writer.score.piano)
        assertSame(piano, Engraver.adopt(withPiano).piano)
        // Bars that are not full: not one the app writes, so the book's reading writes it again.
        val uneven = Score(measures = List(3) { Measure(listOf(Rest(NoteValue.QUARTER))) }, piano = piano)
        val read = Engraver.regular(uneven)
        assertNotSame(uneven, read)
        assertSame(piano, read.piano)
        // A line that ends inside the pickup's bar is written whole again.
        val underPickup = score(n(72, 4), n(74, 4), pickup = Duration.QUARTER).copy(piano = piano)
        assertSame(piano, Engraver.replace(underPickup, listOf(n(72, 2))).piano)
    }

    @Test
    fun `500 random changes keep it`() {
        val random = Random(20261209)
        val times = listOf(TimeSignature.TWO_FOUR, TimeSignature.THREE_FOUR, TimeSignature.FOUR_FOUR)
        var changes = 0
        repeat(20) { run ->
            val time = times.random(random)
            val pickup = if (run % 2 == 1) randomPickup(random, time) else Duration.ZERO
            val writer = ScoreWriter(randomScore(random, time, pickup = pickup).copy(piano = piano))
            var now = 0L
            repeat(25) {
                when (random.nextInt(9)) {
                    0 -> writer.tap(null, now, 1L + random.nextInt(2000))
                    1 -> writer.breath()
                    2 -> writer.join()
                    3 -> writer.sign()
                    4 -> writer.erase()
                    5 -> if (writer.tune.isNotEmpty()) writer.select(random.nextInt(writer.tune.size))
                    6 -> writer.retime(times.random(random))
                    else -> writer.tap(60 + random.nextInt(37), now, 1L + random.nextInt(2000))
                }
                assertSame("run $run, change $it", piano, writer.score.piano)
                changes++
                now += 5_000
            }
        }
        assertTrue(changes == 500)
    }
}
