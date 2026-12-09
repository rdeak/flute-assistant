// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.perform

import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.Hand
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.PianoNote
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.Silence
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.randomPickup
import hr.bertlab.fluteassistant.domain.score.randomScore
import hr.bertlab.fluteassistant.domain.score.score
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Play's one timetable for the flute and the piano (spec `2026-12-08-flute-piano-design.md`, "Hearing it"). */
class PerformanceTest {

    /** What the child sees and hears at one ms: where the animal stands, how many clicks it hopped, what sounded. */
    private data class Seen(val ms: Long, val index: Int, val at: Duration, val beats: Int, val calls: List<String>)

    /** Play as it was before the piano (the loop of `FluteViewModel.togglePlayback` until 2026-12-08), what it showed and played. */
    private fun oldPlay(items: List<LineItem>, pulse: Pulse, startAt: Duration): Pair<List<Seen>, Long> {
        val seen = mutableListOf<Seen>()
        var beats = 0
        var t = 0L
        for (step in Playback.steps(items, pulse, startAt)) {
            if (step.clickAtStart) beats++
            val call = when {
                step.midi == null -> null
                step.joined -> "glide ${step.midi}"
                else -> "on ${step.midi}"
            }
            seen += Seen(t, step.index, Duration.ZERO, beats, listOfNotNull(call))
            var at = Duration.ZERO
            for (moment in step.inside) {
                if (moment.at == null) {
                    seen += Seen(t + moment.atMs, step.index, at, beats, listOf("off"))
                } else {
                    at = moment.at
                    beats++
                    seen += Seen(t + moment.atMs, step.index, at, beats, emptyList())
                }
            }
            t += step.durationMs
        }
        // Several things at one ms are one moment: what it ends on, and everything it played.
        val merged = seen.groupBy { it.ms }.map { (ms, all) -> all.last().copy(ms = ms, calls = all.flatMap { it.calls }.sorted()) }
        return merged to t
    }

    /** The same of a performance. */
    private fun played(performance: Performance): List<Seen> {
        var beats = 0
        return performance.moments.map { m ->
            if (m.click) beats++
            val calls = m.asks.mapNotNull {
                when (it) {
                    is PlayAsk.FluteOn -> "on ${it.midi}"
                    is PlayAsk.FluteGlide -> "glide ${it.midi}"
                    PlayAsk.FluteOff -> "off"
                    else -> null
                }
            }
            Seen(m.atMs, m.index, m.at, beats, calls.sorted())
        }
    }

    private fun t(ticks: Int) = PianoTime(ticks)

    private fun piano(vararg notes: PianoNote, end: Int = 0) = PianoPart.of(notes.toList(), t(end))

    private fun key(midi: Int, start: Int, end: Int, hand: Hand = Hand.UPPER) = PianoNote(Pitch.of(midi), t(start), t(end - start), hand)

    @Test
    fun `with no piano the moments are Playback's, to the ms`() {
        val random = Random(20261209)
        repeat(200) { run ->
            val time = TimeSignature.entries[run % TimeSignature.entries.size]
            val tune = randomScore(random, time, pickup = if (run % 3 == 0) randomPickup(random, time) else Duration.ZERO)
            val pulse = Pulse(40 + random.nextInt(161), time)
            val performance = Performance.of(tune.line.items, PianoPart.EMPTY, pulse, tune.startAt)
            val (seen, lengthMs) = oldPlay(tune.line.items, pulse, tune.startAt)
            assertEquals("run $run", seen, played(performance))
            assertEquals("run $run", lengthMs, performance.lengthMs)
            assertTrue(performance.moments.all { it.pianoStep == null })
        }
    }

    @Test
    fun `notes written together are one moment`() {
        val random = Random(73)
        repeat(100) { run ->
            val time = TimeSignature.entries[run % TimeSignature.entries.size]
            val tune = randomScore(random, time)
            var at = Duration.ZERO
            val notes = mutableListOf<PianoNote>()
            for (item in tune.line.items) {
                if (item is Sounding) notes += PianoNote(Pitch.of(item.pitch.midi - 12), PianoTime.of(at), PianoTime.of(item.duration), Hand.LOWER)
                at += item.duration
            }
            val performance = Performance.of(tune.line.items, PianoPart.of(notes), Pulse(73, time), tune.startAt)
            val ons = performance.moments.filter { m -> m.asks.any { it is PlayAsk.PianoOn } }
            val fluteOns = performance.moments.filter { m -> m.asks.any { it is PlayAsk.FluteOn || it is PlayAsk.FluteGlide } }
            assertEquals("run $run", fluteOns, ons)
        }
        // A piano note on a click inside a long flute note falls with the click.
        val whole = score(n(72, 16))
        val performance = Performance.of(whole.line.items, piano(key(60, 48, 96)), Pulse(73), whole.startAt)
        val struck = performance.moments.single { m -> PlayAsk.PianoOn(60) in m.asks }
        assertTrue(struck.click)
        assertEquals(Duration.QUARTER, struck.at)
        assertEquals(1, performance.moments.count { it.atMs == struck.atMs })
    }

    @Test
    fun `a triplet falls at its thirds`() {
        val quarter = score(n(72, 4))
        val performance = Performance.of(quarter.line.items, piano(key(60, 0, 16), key(62, 16, 32), key(64, 32, 48)), Pulse(120), quarter.startAt)
        assertEquals(listOf(0L, 167L, 333L), performance.moments.filter { m -> m.asks.any { it is PlayAsk.PianoOn } }.map { it.atMs })
        // The animal stays on the flute's note, and only the beat's click hops it.
        assertTrue(performance.moments.all { it.index == 0 && it.at == Duration.ZERO })
        assertEquals(listOf(true, false, false, false, false), performance.moments.map { it.click }) // and the note's end, and the line's
    }

    @Test
    fun `every piano key struck is let go, the last at the end`() {
        val tune = score(n(72, 4), n(74, 4), n(76, 8))
        val performance = Performance.of(tune.line.items, piano(key(48, 0, 192, Hand.LOWER), key(64, 48, 96), key(67, 96, 192)), Pulse(100), tune.startAt)
        val asks = performance.moments.flatMap { it.asks }
        assertEquals(asks.count { it is PlayAsk.PianoOn }, asks.count { it is PlayAsk.PianoOff })
        val last = performance.moments.last()
        assertEquals(performance.lengthMs, last.atMs)
        assertEquals(setOf(PlayAsk.PianoOff(48), PlayAsk.PianoOff(67)), last.asks.toSet())
        // In a moment, what ends comes first.
        val middle = performance.moments.single { m -> PlayAsk.PianoOn(67) in m.asks }
        assertEquals(listOf(PlayAsk.PianoOff(64), PlayAsk.FluteOn(76), PlayAsk.PianoOn(67)), middle.asks.filter { it !is PlayAsk.FluteOff })
    }

    @Test
    fun `a key the other hand holds is struck again and ends with the later`() {
        val tune = score(n(72, 16))
        val performance = Performance.of(tune.line.items, piano(key(60, 0, 192, Hand.LOWER), key(60, 48, 96)), Pulse(60), tune.startAt)
        val piano = performance.moments.filter { m -> m.asks.any { it is PlayAsk.PianoOn || it is PlayAsk.PianoOff } }
        assertEquals(listOf(0L, 1000L, 4000L), piano.map { it.atMs })
        assertEquals(
            listOf(listOf(PlayAsk.PianoOn(60)), listOf(PlayAsk.PianoOn(60)), listOf(PlayAsk.PianoOff(60))),
            piano.map { m -> m.asks.filter { it is PlayAsk.PianoOn || it is PlayAsk.PianoOff } },
        )
    }

    @Test
    fun `each piano step starts at its moment`() {
        val tune = score(n(72, 16))
        val part = piano(key(60, 0, 48), key(64, 96, 144), end = 192)
        val performance = Performance.of(tune.line.items, part, Pulse(60), tune.startAt)
        assertEquals(4, part.steps.size)
        assertEquals(
            listOf(0L to 0, 1000L to 1, 2000L to 2, 3000L to 3),
            performance.moments.filter { it.pianoStep != null }.map { it.atMs to it.pianoStep },
        )
    }

    @Test
    fun `the flute rests to the piano's end`() {
        val tune = score(n(72, 4), n(74, 4), n(76, 4), n(77, 4))
        assertSame(tune, Performance.scoreToPlay(tune))
        val withPiano = tune.copy(piano = piano(key(48, 0, 8 * 48, Hand.LOWER)))
        val played = Performance.scoreToPlay(withPiano)
        assertEquals(tune.line.items + Silence(Duration.WHOLE), played.line.items)
        assertSame(withPiano.piano, played.piano)
        // A piano that ends within the flute's line adds nothing.
        val short = tune.copy(piano = piano(key(48, 0, 48, Hand.LOWER)))
        assertSame(short, Performance.scoreToPlay(short))
        // An end between two sixteenths: the rest reaches past it.
        val triplet = tune.copy(piano = piano(key(48, 0, 4 * 48 + 16, Hand.LOWER)))
        assertEquals(tune.line.items + Silence(Duration.EIGHTH), Performance.scoreToPlay(triplet).line.items)
        // A piano with an end and no note (a book's silent piano, kept as written) is no piano to Play: the tune as before.
        val silent = tune.copy(piano = PianoPart.of(emptyList(), end = PianoTime(16 * 48)))
        assertSame(silent, Performance.scoreToPlay(silent))
    }

    @Test
    fun `a piano alone is one silence in the flute's line`() {
        val alone = Score(piano = piano(key(60, 0, 48), key(48, 48, 6 * 48, Hand.LOWER)))
        val played = Performance.scoreToPlay(alone)
        assertEquals(listOf<LineItem>(Silence(Duration.QUARTER * 6)), played.line.items)
        val performance = Performance.of(played.line.items, played.piano, Pulse(60), played.startAt)
        assertEquals(6000L, performance.lengthMs)
        assertEquals(PlayAsk.PianoOff(48), performance.moments.last().asks.single())
    }
}
