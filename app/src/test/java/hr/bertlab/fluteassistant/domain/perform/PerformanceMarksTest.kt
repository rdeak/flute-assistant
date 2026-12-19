// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.perform

import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.score.Articulation
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.Hairpin
import hr.bertlab.fluteassistant.domain.score.Hand
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.Loudness
import hr.bertlab.fluteassistant.domain.score.Marks
import hr.bertlab.fluteassistant.domain.score.PianoNote
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Silence
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.randomScore
import hr.bertlab.fluteassistant.domain.score.s
import hr.bertlab.fluteassistant.domain.score.sum
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * Play with marks (spec `2026-12-09-flute-marks-and-dynamics-design.md`, "Play"; plan Task 8): staccato, tenuto and an
 * accent on a note, a fermata's hold for both parts. A tune with none plays as before (`PerformanceTest`, untouched).
 */
class PerformanceMarksTest {

    /** A quarter lasts 1000 ms. */
    private val slow = Pulse(60)

    private fun Sounding.with(vararg articulations: Articulation, fermata: Boolean = false) =
        copy(marks = Marks(articulations.toSet(), fermata = fermata))

    private fun play(vararg items: LineItem, pulse: Pulse = slow, piano: PianoPart = PianoPart.EMPTY) =
        Performance.of(items.toList(), piano, pulse, Duration.ZERO)

    private fun Performance.at(ms: Long): PlayMoment = moments.single { it.atMs == ms }

    private fun Performance.offs(): List<Long> = moments.filter { PlayAsk.FluteOff in it.asks }.map { it.atMs }

    private fun key(midi: Int, start: Int, end: Int) = PianoNote(Pitch.of(midi), PianoTime(start), PianoTime(end - start), Hand.LOWER)

    @Test
    fun `a staccato note ends at half its length, never under 60 ms`() {
        assertEquals(listOf(500L, 1920L), play(n(60, 4).with(Articulation.STACCATO), n(62, 4)).offs())
        // A sixteenth at 120 a minute, 125 ms: half is 62 (62.5 rounded down).
        assertEquals(62L, play(n(60, 1).with(Articulation.STACCATO), pulse = Pulse(120)).offs().single())
        // At 160, 94 ms: half is 47, so 60.
        assertEquals(60L, play(n(60, 1).with(Articulation.STACCATO), pulse = Pulse(160)).offs().single())
        // At 200, 75 ms: never later than the note's own end without a mark (75 less its 18 ms gap).
        val plain = play(n(60, 1), pulse = Pulse(200)).offs().single()
        assertEquals(57L, plain)
        assertEquals(plain, play(n(60, 1).with(Articulation.STACCATO), pulse = Pulse(200)).offs().single())
    }

    @Test
    fun `staccato and tenuto on one note sound three quarters of it`() {
        assertEquals(750L, play(n(60, 4).with(Articulation.STACCATO, Articulation.TENUTO), n(62, 4)).offs().first())
    }

    @Test
    fun `a staccato note slurred on is let go and the next struck`() {
        val played = play(n(60, 4).with(Articulation.STACCATO), n(62, 4, slurred = true))
        assertTrue(PlayAsk.FluteOff in played.at(500).asks)
        assertEquals(listOf(PlayAsk.FluteOn(62)), played.at(1000).asks)
        // Unmarked, the same two glide, with no end between.
        val slurred = play(n(60, 4), n(62, 4, slurred = true))
        assertEquals(listOf(PlayAsk.FluteGlide(62)), slurred.at(1000).asks)
        assertEquals(listOf(1920L), slurred.offs())
    }

    @Test
    fun `a tenuto note has no end gap`() {
        val played = play(n(60, 4).with(Articulation.TENUTO), n(62, 4))
        val next = played.at(1000)
        assertEquals(listOf(PlayAsk.FluteOff, PlayAsk.FluteOn(62)), next.asks)
        assertEquals("the moment is the next step's", 1, next.index)
        assertEquals(Duration.ZERO, next.at)
        assertTrue(next.click)
        // On the last step it ends with the tune.
        val last = play(n(60, 4), n(62, 4).with(Articulation.TENUTO))
        assertEquals(listOf(920L, 2000L), last.offs())
        assertEquals(2000L, last.lengthMs)
        // Before a rest, the rest begins as it ends.
        val beforeRest = play(n(60, 4).with(Articulation.TENUTO), s(4), n(62, 4))
        assertEquals(1, beforeRest.at(1000).index)
        assertEquals(listOf(PlayAsk.FluteOff), beforeRest.at(1000).asks)
    }

    @Test
    fun `an accented note asks one level up`() {
        val played = play(n(60, 4), n(62, 4).with(Articulation.ACCENT))
        assertEquals(listOf(PlayAsk.FluteOn(60, Levels.OF.getValue(Loudness.MF))), played.at(0).asks)
        assertEquals(PlayAsk.FluteOn(62, Levels.OF.getValue(Loudness.F)), played.at(1000).asks.last())
    }

    private fun loud(midi: Int, loudness: Loudness?, hairpin: Hairpin? = null, vararg articulations: Articulation, fermata: Boolean = false, slurred: Boolean = false) =
        n(midi, 4, slurred = slurred).copy(marks = Marks(articulations.toSet(), fermata = fermata, loudness = loudness, hairpin = hairpin))

    @Test
    fun `a hairpin over one note swells over its sound`() {
        val p = Levels.OF.getValue(Loudness.P)
        val mf = Levels.OF.getValue(Loudness.MF)
        val f = Levels.OF.getValue(Loudness.F)
        val cresc = Hairpin.CRESCENDO
        // Struck, to its end (its gap off); the next note at the next mark.
        val plain = play(loud(60, Loudness.P, cresc), loud(62, Loudness.F))
        assertEquals(listOf(PlayAsk.FluteOn(60, p, PlayAsk.Swell(f, 920))), plain.at(0).asks)
        assertEquals(PlayAsk.FluteOn(62, f), plain.at(1000).asks.last())
        // Through a fermata's hold; staccato, to its half.
        assertEquals(PlayAsk.Swell(f, 1920), (play(loud(60, Loudness.P, cresc, fermata = true), loud(62, Loudness.F)).at(0).asks.single() as PlayAsk.FluteOn).swell)
        assertEquals(PlayAsk.Swell(f, 500), (play(loud(60, Loudness.P, cresc, Articulation.STACCATO), loud(62, Loudness.F)).at(0).asks.single() as PlayAsk.FluteOn).swell)
        // Slurred on: to the next note's start; a slurred note glides in and swells.
        assertEquals(PlayAsk.Swell(f, 1000), (play(loud(60, Loudness.P, cresc), loud(62, Loudness.F, slurred = true)).at(0).asks.single() as PlayAsk.FluteOn).swell)
        val glided = play(loud(60, null), loud(62, Loudness.P, cresc, slurred = true), loud(64, Loudness.F))
        assertEquals(listOf(PlayAsk.FluteGlide(62, p, PlayAsk.Swell(f, 920))), glided.at(1000).asks)
        // On the last note, two steps on.
        assertEquals(PlayAsk.FluteOn(62, p, PlayAsk.Swell(mf, 920)), play(loud(60, Loudness.F), loud(62, Loudness.P, cresc)).at(1000).asks.last())
        // A hairpin over two notes moves note by note, as before: no swell.
        val two = play(loud(60, Loudness.P, cresc), loud(62, null), loud(64, Loudness.F))
        assertTrue(two.moments.flatMap { it.asks }.none { (it as? PlayAsk.FluteOn)?.swell != null })
    }

    @Test
    fun `a fermata adds its hold`() {
        val plain = play(n(60, 4), n(62, 4), n(64, 4), n(65, 4))
        val held = play(n(60, 4), n(62, 4).with(fermata = true), n(64, 4), n(65, 4))
        // Every moment after the held note's start comes a quarter later, but the held note's own end.
        val before = plain.moments.filter { it.atMs <= 1000 }
        assertEquals(before, held.moments.filter { it.atMs <= 1000 })
        val after = plain.moments.filter { it.atMs >= 2000 }.map { it.copy(atMs = it.atMs + 1000) }
        assertEquals(after, held.moments.filter { it.atMs >= 3000 })
        assertEquals(plain.lengthMs + 1000, held.lengthMs)
        // No click falls in the hold, and the note goes on through it: its end is at 3000 less its gap.
        assertTrue(held.moments.none { it.atMs in 1001..2999 && it.click })
        assertEquals(listOf(920L, 2920L, 3920L, 4920L), held.offs())
        // The animal stays on the held note through it.
        assertTrue(held.moments.filter { it.atMs in 1000..2999 }.all { it.index == 1 })
    }

    @Test
    fun `the piano's notes sounding at a fermata's end are held with it`() {
        // Two quarters of flute, the second held: a key ending with it, one across its end, one starting at it.
        val piano = PianoPart.of(listOf(key(48, 0, 96), key(52, 48, 144), key(55, 96, 144)), PianoTime(144))
        val held = play(n(60, 4), n(62, 4).with(fermata = true), n(64, 4), piano = piano)
        fun whenAsked(ask: PlayAsk) = held.moments.single { ask in it.asks }.atMs
        assertEquals(0L, whenAsked(PlayAsk.PianoOn(48)))
        assertEquals("ends with the hold", 3000L, whenAsked(PlayAsk.PianoOff(48)))
        assertEquals(1000L, whenAsked(PlayAsk.PianoOn(52)))
        assertEquals(4000L, whenAsked(PlayAsk.PianoOff(52)))
        assertEquals("starts after the hold", 3000L, whenAsked(PlayAsk.PianoOn(55)))
    }

    @Test
    fun `a fermata on the last step, on a rest or in an octave slur lengthens Play and the piano's tail comes after`() {
        assertEquals(3000L, play(n(60, 4), n(62, 4).with(fermata = true)).lengthMs)
        assertEquals(3000L, play(n(60, 4), s(4).copy(marks = Marks(fermata = true))).lengthMs)
        val octave = play(n(60, 4).with(fermata = true), n(72, 4, slurred = true))
        assertEquals(listOf(PlayAsk.FluteGlide(72)), octave.at(2000).asks)
        assertEquals("the note goes on into the glide", listOf(2920L), octave.offs())
        // The piano goes on two quarters past the line: after the hold.
        val piano = PianoPart.of(listOf(key(48, 0, 192)), PianoTime(192))
        val tail = play(n(60, 4), n(62, 4).with(fermata = true), piano = piano)
        assertEquals(5000L, tail.moments.single { PlayAsk.PianoOff(48) in it.asks }.atMs)
        assertEquals(5000L, tail.lengthMs)
    }

    @Test
    fun `a staccato with a fermata is silent through the hold`() {
        val played = play(n(60, 4).with(Articulation.STACCATO, fermata = true), n(62, 4))
        assertEquals(listOf(500L, 2920L), played.offs())
        assertTrue(played.moments.none { it.atMs in 501..1999 })
        assertEquals(listOf(PlayAsk.FluteOn(62)), played.at(2000).asks)
    }

    @Test
    fun `moments stay in order with random fermatas and a piano`() {
        val random = Random(20261209)
        repeat(200) { run ->
            val time = TimeSignature.entries[run % TimeSignature.entries.size]
            val items = randomScore(random, time).line.items.map {
                val marks = Marks(
                    articulations = if (it is Sounding && random.nextInt(4) == 0) setOf(Articulation.entries.random(random)) else emptySet(),
                    fermata = random.nextInt(5) == 0,
                )
                when (it) {
                    is Sounding -> it.copy(marks = marks)
                    is Silence -> it.copy(marks = marks)
                    else -> it
                }
            }
            val ticks = PianoTime.of(items.map { it.duration }.sum()).ticks
            val keys = List(random.nextInt(12)) {
                val start = random.nextInt(ticks + 48)
                key(36 + random.nextInt(36), start, start + 1 + random.nextInt(192))
            }
            val pulse = Pulse(40 + random.nextInt(161), time)
            val played = Performance.of(items, PianoPart.of(keys, PianoTime(keys.maxOfOrNull { it.end.ticks } ?: 0)), pulse, Duration.ZERO)
            val times = played.moments.map { it.atMs }
            assertEquals("run $run", times.sorted().distinct(), times)
            assertTrue("run $run", played.lengthMs >= (times.lastOrNull() ?: 0L))
            // The flute's time is its steps' and their holds'.
            val steps = Playback.steps(items, pulse, Duration.ZERO, Holds.of(items, time))
            assertTrue("run $run", played.lengthMs >= steps.sumOf { it.durationMs + it.holdMs })
            // A flute note sounds until its own end: every Off follows an On or a glide.
            var sounding = false
            for (m in played.moments) for (ask in m.asks) when (ask) {
                is PlayAsk.FluteOn, is PlayAsk.FluteGlide -> sounding = true
                PlayAsk.FluteOff -> { assertTrue("run $run at ${m.atMs}", sounding); sounding = false }
                else -> Unit
            }
        }
    }
}
