// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.perform

import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.score.Articulation
import hr.bertlab.fluteassistant.domain.score.Breath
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
import hr.bertlab.fluteassistant.domain.score.randomPickup
import hr.bertlab.fluteassistant.domain.score.randomScore
import hr.bertlab.fluteassistant.domain.score.s
import hr.bertlab.fluteassistant.domain.score.score
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * Play of a part (spec `2026-12-15-flute-play-a-part-design.md`, "Play with a part"; plan Task 2): the whole tune's
 * performance cut to the part's time by [Performance.window]. Every expectation is worked by hand or read from the whole
 * tune's own moments, never from the window.
 */
class PerformanceWindowTest {

    /** A quarter lasts 500 ms, a click is a quarter. */
    private val pulse = Pulse(120)

    private fun t(ticks: Int) = PianoTime(ticks)

    private fun key(midi: Int, start: Int, end: Int, hand: Hand = Hand.UPPER) = PianoNote(Pitch.of(midi), t(start), t(end - start), hand)

    private fun piano(vararg notes: PianoNote) = PianoPart.of(notes.toList())

    private fun Sounding.marked(loudness: Loudness? = null, hairpin: Hairpin? = null, fermata: Boolean = false) =
        copy(marks = Marks(loudness = loudness, hairpin = hairpin, fermata = fermata))

    private fun perform(items: List<LineItem>, piano: PianoPart = PianoPart.EMPTY) = Performance.of(items, piano, pulse, Duration.ZERO)

    /** Where step [first] starts in the whole's time: its first moment. */
    private fun startOf(whole: Performance, first: Int): Long = whole.moments.first { it.index >= first }.atMs

    /** Where a part ending at [last] ends in the whole's time: the next step's start, or the whole's end. */
    private fun endOf(whole: Performance, last: Int, throughEnd: Boolean): Long =
        if (throughEnd) whole.lengthMs else whole.moments.firstOrNull { it.index > last }?.atMs ?: whole.lengthMs

    private fun PlayMoment.starts() = asks.filter { it is PlayAsk.FluteOn || it is PlayAsk.FluteGlide || it is PlayAsk.PianoOn }

    /**
     * Two parts with a hairpin and a fermata, 4/4 at 120. The flute (quarters but the last): p and a crescendo on step 0 up
     * to the f on step 4, a fermata on step 3 (its hold is a quarter, 500 ms), a rest on step 5. The piano: a low C held
     * four quarters, notes struck an eighth into a step, on a step and across steps, one past the flute's end.
     */
    private val items: List<LineItem> = listOf(
        n(60, 4).marked(Loudness.P, Hairpin.CRESCENDO),
        n(62, 4),
        n(64, 4),
        n(65, 4).marked(fermata = true),
        n(67, 4).marked(Loudness.F),
        s(4),
        n(69, 4),
        n(71, 8),
    )
    private val twoParts = piano(
        key(48, 0, 192, Hand.LOWER), key(64, 24, 72), key(67, 96, 288), key(55, 192, 384, Hand.LOWER), key(60, 384, 480),
    )

    @Test
    fun `every moment inside the window is the whole's, shifted`() {
        val whole = perform(items, twoParts)
        for ((steps, throughEnd) in listOf(0..0 to false, 2..5 to false, 3..7 to true, 5..6 to false, 1..7 to true)) {
            val window = whole.window(steps, throughEnd)
            val from = startOf(whole, steps.first)
            val to = endOf(whole, steps.last, throughEnd)
            val inside = whole.moments.filter { it.atMs > from && it.atMs < to }.map { it.copy(atMs = it.atMs - from) }
            assertTrue("$steps has moments inside", inside.isNotEmpty())
            assertEquals("$steps", inside, window.moments.filter { it.atMs > 0 && it.atMs < window.lengthMs })
            assertEquals("$steps", 0L, window.moments.first().atMs)
            assertEquals("$steps", to - from, window.lengthMs)
            assertEquals("$steps in time order", window.moments.map { it.atMs }.sorted(), window.moments.map { it.atMs })
        }
    }

    @Test
    fun `a part ends where its last step ends`() {
        // Quarters at 120: step n starts at n * 500, but after the fermata on step 3 (a held quarter) everything is 500 later.
        val whole = perform(items, twoParts)
        assertEquals(listOf(0L, 500L, 1000L, 1500L, 2500L, 3000L, 3500L, 4000L), (0..7).map { startOf(whole, it) })
        assertEquals(1000L, whole.window(1..2, throughEnd = false).lengthMs) // 1500 - 500
        assertEquals(1500L, whole.window(2..3, throughEnd = false).lengthMs) // 2500 - 1000: the hold is inside it
        assertEquals(500L, whole.window(0..0, throughEnd = false).lengthMs)
        assertEquals(1000L, whole.window(4..5, throughEnd = false).lengthMs) // 3500 - 2500
        // The last moment stands at its end and is the part's end only: no start, no step, no click.
        val last = whole.window(1..2, throughEnd = false).moments.last()
        assertEquals(1000L, last.atMs)
        assertTrue(last.starts().isEmpty())
        assertNull(last.pianoStep)
        assertFalse(last.click)
    }

    @Test
    fun `a piano key ringing across the part's start is struck again there`() {
        // Quarters at 120, the low C held four quarters (2000 ms); a note struck on the part's start, one let go on it, and
        // an E the left hand holds that the right hand strikes again on it.
        val flute = List(6) { n(60 + it, 4) }
        val keys = piano(key(48, 0, 192, Hand.LOWER), key(64, 0, 48), key(55, 48, 96), key(52, 0, 192, Hand.LOWER), key(52, 48, 96))
        val whole = perform(flute, keys)
        assertEquals(1, whole.moments.single { it.atMs == 500L }.asks.count { it == PlayAsk.PianoOn(52) })
        val first = whole.window(1..2, throughEnd = false).moments.first()
        assertEquals(0L, first.atMs)
        // The flute's note, the keys struck there, once each, and the C that was ringing, struck again; the E let go on it is not heard.
        assertEquals(1, first.asks.count { it == PlayAsk.PianoOn(48) })
        assertEquals(1, first.asks.count { it == PlayAsk.PianoOn(52) })
        assertEquals(1, first.asks.count { it == PlayAsk.PianoOn(55) })
        assertEquals(setOf(PlayAsk.FluteOn(61), PlayAsk.PianoOn(55), PlayAsk.PianoOn(52), PlayAsk.PianoOn(48)), first.asks.toSet())
        assertEquals(4, first.asks.size)
        assertTrue(first.asks.none { it is PlayAsk.PianoOff })
        // Another part of the same tune, past the C's end: no C.
        val later = whole.window(4..5, throughEnd = true).moments.first()
        assertEquals(listOf<PlayAsk>(PlayAsk.FluteOn(64)), later.asks)
    }

    @Test
    fun `a piano key ringing at the part's end is let go there`() {
        val flute = List(6) { n(60 + it, 4) }
        // The low C rings on past the part (to 2000 ms); a G is let go exactly at its end (1500 ms) and a note is struck there.
        val keys = piano(key(48, 0, 192, Hand.LOWER), key(67, 48, 144), key(72, 144, 192))
        val whole = perform(flute, keys)
        val window = whole.window(1..2, throughEnd = false)
        assertEquals(1000L, window.lengthMs)
        val end = window.moments.last()
        assertEquals(1000L, end.atMs)
        // What the whole lets go there, then the key still sounding; nothing struck, and nothing let go twice.
        assertEquals(listOf<PlayAsk>(PlayAsk.PianoOff(67), PlayAsk.PianoOff(48)), end.asks)
        // The animal stays on the part's last step, with no click: nothing hops past it.
        assertEquals(2, end.index)
        assertEquals(Duration.ZERO, end.at)
        assertFalse(end.click)
        assertNull(end.pianoStep)
        // A flute note slurred on past the part is let go at its end too.
        val slurred = perform(listOf(n(60, 4), n(62, 4), n(64, 4), n(65, 4, slurred = true)))
        assertEquals(listOf<PlayAsk>(PlayAsk.FluteGlide(65)), slurred.moments.single { it.atMs == 1500L }.asks)
        assertEquals(listOf<PlayAsk>(PlayAsk.FluteOff), slurred.window(1..2, throughEnd = false).moments.last().asks)
    }

    @Test
    fun `a part that starts on a joined note strikes it`() {
        val joined = listOf(n(60, 4), n(62, 4), n(64, 4, slurred = true), n(65, 4))
        val whole = perform(joined)
        assertEquals(listOf<PlayAsk>(PlayAsk.FluteGlide(64)), whole.moments.single { it.index == 2 && it.atMs == 1000L }.asks)
        assertEquals(listOf<PlayAsk>(PlayAsk.FluteOn(64)), whole.window(2..3, throughEnd = true).moments.first().asks)
        // The level and the swell it glided with come along.
        val marked = listOf(
            n(60, 4).marked(Loudness.MP),
            n(62, 4),
            n(64, 4, slurred = true).marked(Loudness.P, Hairpin.CRESCENDO),
            n(65, 4).marked(Loudness.F),
        )
        val glide = perform(marked).moments.single { it.index == 2 && it.atMs == 1000L }.asks.single() as PlayAsk.FluteGlide
        assertEquals(Levels.OF.getValue(Loudness.P), glide.level)
        assertEquals(PlayAsk.Swell(Levels.OF.getValue(Loudness.F), 420), glide.swell) // to its end: 500 less its 80 ms gap
        assertEquals(
            listOf<PlayAsk>(PlayAsk.FluteOn(64, glide.level, glide.swell)),
            perform(marked).window(2..3, throughEnd = true).moments.first().asks,
        )
    }

    @Test
    fun `a loudness and a hairpin set before the part play at their level in it`() {
        // p at step 0 and a crescendo from it to the f at step 4.
        val marked = items.take(6)
        val whole = perform(marked)
        val levels = Levels.of(marked)!!
        assertEquals(Levels.OF.getValue(Loudness.P), levels[0])
        assertTrue("the crescendo has taken it up by step 3", levels[3] > levels[0] && levels[3] < Levels.OF.getValue(Loudness.F))
        val window = whole.window(3..4, throughEnd = false)
        val asks = window.moments.flatMap { it.asks }.filterIsInstance<PlayAsk.FluteOn>()
        assertEquals(listOf(65, 67), asks.map { it.midi })
        assertEquals(levels[3], asks[0].level)
        assertEquals(levels[4], asks[1].level)
        assertEquals(Levels.OF.getValue(Loudness.F), asks[1].level)
        assertNotEquals(1f, asks[0].level)
    }

    @Test
    fun `a fermata inside the part holds as in the whole`() {
        // Quarters at 120 with a fermata on step 1: its hold is a quarter, so step 2 starts at 1500 and no click falls at 1000.
        val held = listOf(n(60, 4), n(62, 4).marked(fermata = true), n(64, 4), n(65, 4))
        val whole = perform(held)
        val inWhole = whole.window(0..2, throughEnd = false)
        assertEquals(listOf(0L, 420L, 500L, 1420L, 1500L, 1920L, 2000L), inWhole.moments.map { it.atMs })
        assertEquals(2000L, inWhole.lengthMs)
        assertEquals(listOf(true, false, true, false, true, false, false), inWhole.moments.map { it.click })
        // The note is let go at 500 + 1000 - 80, through the hold.
        assertEquals(listOf<PlayAsk>(PlayAsk.FluteOff), inWhole.moments[3].asks)
        val shifted = whole.window(1..2, throughEnd = false)
        assertEquals(listOf(0L, 920L, 1000L, 1420L, 1500L), shifted.moments.map { it.atMs })
        assertEquals(1500L, shifted.lengthMs)
        // A part that ends before the fermata plays as the whole does.
        assertEquals(listOf(0L, 420L, 500L), whole.window(0..0, throughEnd = false).moments.map { it.atMs })
    }

    @Test
    fun `the piano step shown at the part's start is the one sounding there`() {
        // Quarters at 120; piano steps at 0, 1000 and 2000 ms (ticks 0, 96, 192), the first a chord.
        val flute = List(6) { n(60 + it, 4) }
        val keys = piano(key(48, 0, 96, Hand.LOWER), key(64, 0, 96), key(50, 96, 192), key(52, 192, 288))
        val whole = perform(flute, keys)
        assertEquals(listOf(0L to 0, 1000L to 1, 2000L to 2), whole.moments.filter { it.pianoStep != null }.map { it.atMs to it.pianoStep })
        // Its own step, where one begins on the part's start.
        assertEquals(1, whole.window(2..3, throughEnd = false).moments.first().pianoStep)
        assertEquals(0, whole.window(0..1, throughEnd = false).moments.first().pianoStep)
        // The latest begun, where none does: step 0 at 500 ms, step 1 at 1500 ms, step 2 at 2500 ms.
        assertEquals(0, whole.window(1..2, throughEnd = false).moments.first().pianoStep)
        assertEquals(1, whole.window(3..4, throughEnd = false).moments.first().pianoStep)
        assertEquals(2, whole.window(5..5, throughEnd = true).moments.first().pianoStep)
        // Later moments keep the whole's own.
        assertEquals(listOf(500L to 1), whole.window(1..2, throughEnd = false).moments.drop(1).filter { it.pianoStep != null }.map { it.atMs to it.pianoStep })
        // A tune with no piano shows none.
        assertNull(perform(flute).window(2..3, throughEnd = false).moments.first().pianoStep)
    }

    @Test
    fun `a part ending on the flute's last step plays the piano on to its end`() {
        // Three quarters of flute over a low C held six: Play rests the flute to the piano's end (scoreToPlay).
        val child = score(n(60, 4), n(62, 4), n(64, 4)).copy(piano = piano(key(48, 0, 288, Hand.LOWER), key(67, 144, 240)))
        val played = Performance.scoreToPlay(child)
        assertEquals(4, played.line.items.size)
        val whole = Performance.of(played.line.items, played.piano, pulse, played.startAt)
        assertEquals(3000L, whole.lengthMs)
        // The child's line ends on step 2: through the end, the window takes the piano's six quarters from the part's start.
        val through = whole.window(1..2, throughEnd = true)
        assertEquals(whole.lengthMs - 500, through.lengthMs)
        assertEquals(2500L, through.lengthMs)
        assertEquals(PlayAsk.PianoOff(48), through.moments.last().asks.single())
        assertEquals(2500L, through.moments.last().atMs)
        // The piano's G is struck on its own time and let go at its own (1500 and 2500 ms in the whole).
        assertEquals(listOf(1000L, 2000L), through.moments.filter { PlayAsk.PianoOn(67) in it.asks || PlayAsk.PianoOff(67) in it.asks }.map { it.atMs })
        // Not through the end, the same part stops where the rest begins (1500 ms in the whole): the low C let go there, and
        // the G, struck on that very time, never heard.
        val stopped = whole.window(1..2, throughEnd = false)
        assertEquals(1000L, stopped.lengthMs)
        assertEquals(listOf<PlayAsk>(PlayAsk.PianoOff(48)), stopped.moments.last().asks)
        assertEquals(1000L, stopped.moments.last().atMs)
        assertTrue(stopped.moments.none { PlayAsk.PianoOn(67) in it.asks || PlayAsk.PianoOff(67) in it.asks })
        // With no step after the part (a performance with no rest, a line that ends in a breath), the window runs to the end either way.
        val bare = perform(listOf(n(60, 4), n(62, 4), Breath), piano(key(48, 0, 288, Hand.LOWER)))
        assertEquals(3000L, bare.lengthMs)
        assertEquals(bare.window(1..1, throughEnd = true).moments, bare.window(1..1, throughEnd = false).moments)
        assertEquals(2500L, bare.window(1..1, throughEnd = false).lengthMs)
    }

    @Test
    fun `a child's line that ends in a breath still has its part end on the last step`() {
        // Two quarters of flute and a breath over a low C held six quarters, and a G held on the way to the end.
        val child = score(n(60, 4), n(62, 4), Breath).copy(piano = piano(key(48, 0, 288, Hand.LOWER), key(67, 144, 240)))
        val line = child.line.items
        assertEquals(listOf(n(60, 4), n(62, 4), Breath), line)
        // The part 1..1 ends on the last step. The line's last index is the breath's, so that comparison is false; "no note
        // or rest follows the part in the child's line, a breath not counting" is the caller's flag.
        assertEquals(false, 1 == line.lastIndex)
        assertEquals(true, line.drop(1 + 1).all { it is Breath })
        val played = Performance.scoreToPlay(child)
        val rest = played.line.items.indexOfFirst { it is Silence }
        assertEquals(listOf(n(60, 4), n(62, 4), Breath), played.line.items.take(3)) // the breath stays, the rest follows it
        assertEquals(3, rest)
        val whole = Performance.of(played.line.items, played.piano, pulse, played.startAt)
        assertEquals(3000L, whole.lengthMs)
        // Through the end: the window plays the piano's tail, to its end (3000 less the part's start at 500).
        val through = whole.window(1..1, throughEnd = true)
        assertEquals(2500L, through.lengthMs)
        assertEquals(listOf<PlayAsk>(PlayAsk.PianoOff(48)), through.moments.last().asks)
        assertEquals(2500L, through.moments.last().atMs)
        assertEquals(listOf(1000L, 2000L), through.moments.filter { PlayAsk.PianoOn(67) in it.asks || PlayAsk.PianoOff(67) in it.asks }.map { it.atMs })
        // Not through the end (the flag the line's last index gives): it stops where Play's rest begins, at 1000 ms.
        val stopped = whole.window(1..1, throughEnd = false)
        assertEquals(500L, stopped.lengthMs)
        assertEquals(listOf<PlayAsk>(PlayAsk.PianoOff(48)), stopped.moments.last().asks)
        assertTrue(stopped.moments.none { PlayAsk.PianoOn(67) in it.asks })
    }

    private fun Sounding.tenuto() = copy(marks = Marks(articulations = setOf(Articulation.TENUTO)))

    @Test
    fun `a part that starts right after a tenuto note does not let it go`() {
        // A tenuto note has no gap: its end is the next step's moment, ends first. The window has nothing to end there.
        val tune = perform(listOf(n(60, 4).tenuto(), n(62, 4), n(64, 4)))
        assertEquals(listOf(PlayAsk.FluteOff, PlayAsk.FluteOn(62)), tune.moments.single { it.atMs == 500L }.asks)
        val first = tune.window(1..2, throughEnd = true).moments.first()
        assertEquals(listOf<PlayAsk>(PlayAsk.FluteOn(62)), first.asks)
        assertEquals(1, first.index)
    }

    @Test
    fun `a part that ends on a tenuto note lets it go once, at the part's last place`() {
        // A half note with a click inside it (at 1000 ms, a quarter in), tenuto: it ends where the next step begins.
        val tune = perform(listOf(n(60, 4), n(62, 8).tenuto(), n(64, 4)))
        assertEquals(listOf(PlayAsk.FluteOff, PlayAsk.FluteOn(64)), tune.moments.single { it.atMs == 1500L }.asks)
        val window = tune.window(0..1, throughEnd = false)
        assertEquals(1500L, window.lengthMs)
        assertEquals(PlayMoment(1500, 1, Duration.QUARTER, click = false, pianoStep = null, asks = listOf(PlayAsk.FluteOff)), window.moments.last())
        assertEquals(1, window.moments.count { PlayAsk.FluteOff in it.asks && it.atMs == 1500L })
        assertEquals(listOf(0L, 420L, 500L, 1000L, 1500L), window.moments.map { it.atMs })
    }

    @Test
    fun `a part that starts on the rest after a tenuto note opens with no ask`() {
        // The tenuto note's end is the rest's moment: the window has nothing to end there and nothing to start. The moment still
        // moves the animal and falls with its click; the view model asks the sound nothing of a moment with no ask
        // (`FluteViewModel.togglePlayback`: `if (asks.isNotEmpty())`).
        val tune = perform(listOf(n(60, 4).tenuto(), s(4), n(64, 4)))
        assertEquals(listOf<PlayAsk>(PlayAsk.FluteOff), tune.moments.single { it.atMs == 500L }.asks)
        val first = tune.window(1..2, throughEnd = true).moments.first()
        assertEquals(PlayMoment(0, 1, Duration.ZERO, click = true, pianoStep = null, asks = emptyList()), first)
    }

    @Test
    fun `a piano key struck twice before the part is carried once and let go once`() {
        // Two hands strike the low C, at 0 and at 250 ms; it sounds on to the later end (2000 ms), across the part's start.
        val keys = piano(key(48, 0, 192, Hand.LOWER), key(48, 24, 144))
        val flute = List(6) { n(60 + it, 4) }
        val whole = perform(flute, keys)
        assertEquals(listOf(0L, 250L), whole.moments.filter { PlayAsk.PianoOn(48) in it.asks }.map { it.atMs })
        assertEquals(listOf(2000L), whole.moments.filter { PlayAsk.PianoOff(48) in it.asks }.map { it.atMs })
        val window = whole.window(1..2, throughEnd = false)
        assertEquals(1, window.moments.sumOf { m -> m.asks.count { it == PlayAsk.PianoOn(48) } })
        assertEquals(1, window.moments.first().asks.count { it == PlayAsk.PianoOn(48) })
        // It rings across the part's end, so the closing moment lets it go, once.
        assertEquals(1, window.moments.sumOf { m -> m.asks.count { it == PlayAsk.PianoOff(48) } })
        assertEquals(listOf<PlayAsk>(PlayAsk.PianoOff(48)), window.moments.last().asks)
    }

    @Test
    fun `a range that is no step of the line gives no moment`() {
        val whole = perform(items, twoParts)
        assertTrue(whole.window(-3..-1, throughEnd = false).moments.isEmpty())
        assertTrue(whole.window(-3..-1, throughEnd = true).moments.isEmpty())
        assertTrue(whole.window(3..1, throughEnd = false).moments.isEmpty()) // an empty range
        assertTrue(whole.window(20..25, throughEnd = false).moments.isEmpty())
        assertEquals(0L, whole.window(20..25, throughEnd = true).lengthMs)
        // One that reaches past the line is cut to it: the same as the part to its last step.
        val tail = whole.window(6..9, throughEnd = false)
        assertEquals(whole.window(6..7, throughEnd = true).moments, tail.moments)
        assertEquals(whole.window(6..7, throughEnd = true).lengthMs, tail.lengthMs)
    }

    @Test
    fun `a part of the whole tune is the whole performance`() {
        val whole = perform(items, twoParts)
        val all = whole.window(0..items.lastIndex, throughEnd = true)
        assertEquals(whole.moments, all.moments)
        assertEquals(whole.lengthMs, all.lengthMs)
        // The same of tunes with no piano, with one, with pickups and in every time signature.
        val random = Random(20261215)
        repeat(200) { run ->
            val time = TimeSignature.entries[run % TimeSignature.entries.size]
            val tune = randomScore(random, time, pickup = if (run % 3 == 0) randomPickup(random, time) else Duration.ZERO)
            val runPulse = Pulse(40 + random.nextInt(161), time)
            var at = Duration.ZERO
            val notes = mutableListOf<PianoNote>()
            for (item in tune.line.items) {
                if (item is Sounding && run % 2 == 0) notes += PianoNote(Pitch.of(item.pitch.midi - 12), PianoTime.of(at), PianoTime.of(item.duration), Hand.LOWER)
                at += item.duration
            }
            val performance = Performance.of(tune.line.items, PianoPart.of(notes), runPulse, tune.startAt)
            val window = performance.window(0..tune.line.items.lastIndex, throughEnd = true)
            assertEquals("run $run", performance.moments, window.moments)
            assertEquals("run $run", performance.lengthMs, window.lengthMs)
        }
    }
}
