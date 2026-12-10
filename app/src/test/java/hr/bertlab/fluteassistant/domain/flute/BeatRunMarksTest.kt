// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.flute

import hr.bertlab.fluteassistant.domain.listen.PitchFrame
import hr.bertlab.fluteassistant.domain.score.Articulation
import hr.bertlab.fluteassistant.domain.score.Hairpin
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.Loudness
import hr.bertlab.fluteassistant.domain.score.Marks
import hr.bertlab.fluteassistant.domain.score.Silence
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.s
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * Your turn with marks (spec `2026-12-09-flute-marks-and-dynamics-design.md`, "Your turn", rule 7 mark by mark; the test
 * build's approach 3, plan Task 9): written time stays, a staccato note is never too short, a fermata's never too long and
 * the note after it never late; accent, tenuto and loudness change nothing. At 60 a minute: on time is within 250 ms.
 */
class BeatRunMarksTest {

    private fun Sounding.with(vararg articulations: Articulation, fermata: Boolean = false) =
        copy(marks = Marks(articulations.toSet(), fermata = fermata))

    private fun Silence.held() = copy(marks = Marks(fermata = true))

    /** A sound: [midi] from [from] to [to] clicks into the tune; [start] and [end], when known, its note's time. */
    private data class Played(val midi: Int, val from: Double, val to: Double, val start: Double = from, val end: Double = to)

    private fun marks(tune: List<LineItem>, played: List<Played>): Map<Int, StepMark> = judged(tune, played).first

    /** The run's marks, and every mark it gave as it went, by step. */
    private fun judged(tune: List<LineItem>, played: List<Played>): Pair<Map<Int, StepMark>, List<Pair<Int, StepMark>>> {
        val play = BeatPlay(*tune.toTypedArray())
        for (p in played) play.sound(p.midi, p.from, p.to)
        val run = play.play()
        return run.marks to play.steps.flatMap { step -> step.given.map { it.index to it.mark } }
    }

    @Test
    fun `a staccato note played short is not too short`() {
        val played = listOf(Played(60, 0.0, 1.0), Played(62, 2.0, 4.0))
        assertEquals(StepMark.SHORT, marks(listOf(n(60, 8), n(62, 8)), played)[0])
        assertEquals(StepMark.FIRST_TRY, marks(listOf(n(60, 8).with(Articulation.STACCATO), n(62, 8)), played)[0])
    }

    @Test
    fun `a fermata note held long is not too long`() {
        val played = listOf(Played(60, 0.0, 3.5), Played(62, 3.5, 5.0))
        assertEquals(StepMark.LONG, marks(listOf(n(60, 8), n(62, 8)), played)[0])
        val (marks, given) = judged(listOf(n(60, 8).with(fermata = true), n(62, 8)), played)
        assertEquals(StepMark.FIRST_TRY, marks[0])
        assertTrue("$given", given.none { it == 0 to StepMark.LONG })
    }

    @Test
    fun `the note after a fermata is not late, and is still early when early`() {
        val late = listOf(Played(60, 0.0, 1.4), Played(62, 1.5, 2.0), Played(64, 2.0, 3.0))
        assertEquals(StepMark.LATE, marks(listOf(n(60, 4), n(62, 4), n(64, 4)), late)[1])
        val held = listOf(n(60, 4).with(fermata = true), n(62, 4), n(64, 4))
        assertEquals(StepMark.FIRST_TRY, marks(held, late)[1])
        val early = listOf(Played(60, 0.0, 0.55), Played(62, 0.6, 2.0), Played(64, 2.0, 3.0))
        assertEquals(StepMark.EARLY, marks(held, early)[1])
    }

    @Test
    fun `a fermata on a rest forgives the note after it`() {
        val played = listOf(Played(60, 0.0, 0.9), Played(62, 2.5, 3.0), Played(64, 3.0, 4.0))
        assertEquals(StepMark.LATE, marks(listOf(n(60, 4), s(4), n(62, 4), n(64, 4)), played)[2])
        assertEquals(StepMark.FIRST_TRY, marks(listOf(n(60, 4), s(4).held(), n(62, 4), n(64, 4)), played)[2])
    }

    // The final review of 2026-12-09: Play lets a staccato note go and strikes the next one fresh, slurred to it or not
    // (`Playback.steps`), so a child who plays the page so is not told to join them.
    @Test
    fun `no scissors after a staccato note slurred on`() {
        val played = listOf(Played(60, 0.0, 0.5), Played(62, 1.0, 2.0), Played(64, 2.0, 3.0))
        assertEquals(StepMark.TONGUED, marks(listOf(n(60, 4), n(62, 4, slurred = true), n(64, 4)), played)[1])
        val staccato = listOf(n(60, 4).with(Articulation.STACCATO), n(62, 4, slurred = true), n(64, 4))
        assertEquals(mapOf(0 to StepMark.FIRST_TRY, 1 to StepMark.FIRST_TRY, 2 to StepMark.FIRST_TRY), marks(staccato, played))
    }

    // The final review of 2026-12-09: a hold eats the rest after it, so the note after the rest comes late as well.
    @Test
    fun `a rest after a fermata passes its forgiveness on`() {
        val played = listOf(Played(60, 0.0, 1.4), Played(62, 2.5, 3.0), Played(64, 3.0, 4.0))
        assertEquals(StepMark.LATE, marks(listOf(n(60, 4), s(4), n(62, 4), n(64, 4)), played)[2])
        assertEquals(StepMark.FIRST_TRY, marks(listOf(n(60, 4).with(fermata = true), s(4), n(62, 4), n(64, 4)), played)[2])
        assertEquals(
            "a note between them stops it",
            StepMark.LATE,
            marks(listOf(n(60, 2).with(fermata = true), n(65, 2), s(4), n(62, 4), n(64, 4)), listOf(Played(60, 0.0, 0.45), Played(65, 0.5, 0.95)) + played.drop(1))[3],
        )
    }

    // The review's question: Play strikes the second note of a staccato octave slur fresh; Your turn keeps one slot for both.
    @Test
    fun `a staccato on the first note of an octave slur, played as Play plays it, earns stars`() {
        val tune = listOf(n(60, 4).with(Articulation.STACCATO), n(72, 4, slurred = true), n(64, 4))
        val played = listOf(Played(60, 0.0, 0.5), Played(72, 1.0, 1.9), Played(64, 2.0, 3.0))
        assertEquals(mapOf(0 to StepMark.FIRST_TRY, 2 to StepMark.FIRST_TRY), marks(tune, played))
    }

    @Test
    fun `marks in an octave slur count for the slot`() {
        // c and the c above it, slurred: one slot two beats long, at the first's index.
        val short = listOf(Played(60, 0.0, 0.9), Played(64, 2.0, 3.0))
        assertEquals(StepMark.SHORT, marks(listOf(n(60, 4), n(72, 4, slurred = true), n(64, 4)), short)[0])
        val staccato = listOf(n(60, 4), n(72, 4, slurred = true).with(Articulation.STACCATO), n(64, 4))
        assertEquals(StepMark.FIRST_TRY, marks(staccato, short)[0])

        val long = listOf(Played(60, 0.0, 3.0), Played(64, 3.0, 3.9), Played(65, 3.9, 5.0))
        val plain = marks(listOf(n(60, 4), n(72, 4, slurred = true), n(64, 4), n(65, 4)), long)
        assertEquals(StepMark.LONG, plain[0])
        assertEquals(StepMark.LATE, plain[2])
        val held = marks(listOf(n(60, 4), n(72, 4, slurred = true).with(fermata = true), n(64, 4), n(65, 4)), long)
        assertEquals(StepMark.FIRST_TRY, held[0])
        assertEquals(StepMark.FIRST_TRY, held[2])
        assertEquals("only the note after the hold is forgiven", StepMark.LATE, held[3])
    }

    @Test
    fun `accent tenuto and loudness change nothing`() {
        val tune = listOf(n(60, 4), n(62, 8), n(64, 4), s(4), n(65, 4), n(67, 4, slurred = true), n(69, 8))
        val played = listOf(
            Played(60, 0.3, 1.2), Played(62, 1.5, 2.2), Played(64, 3.0, 5.5), Played(65, 5.7, 6.0), Played(67, 6.9, 7.5), Played(69, 7.5, 9.2),
        )
        val marked = tune.mapIndexed { i, item ->
            when (item) {
                is Sounding -> item.copy(
                    marks = Marks(
                        if (i % 2 == 0) setOf(Articulation.ACCENT) else setOf(Articulation.TENUTO, Articulation.ACCENT),
                        loudness = Loudness.entries[i % Loudness.entries.size],
                        hairpin = if (i % 3 == 0) Hairpin.CRESCENDO else null,
                    ),
                )
                else -> item
            }
        }
        val before = judged(tune, played)
        assertTrue("the tune has remarks to keep: ${before.first}", before.first.values.any { it != StepMark.FIRST_TRY })
        assertEquals(before, judged(marked, played))
    }

    /** A random tune, the same with random marks, and a random playing of it in written time: one round of the two below. */
    private fun round(random: Random): Triple<List<LineItem>, List<LineItem>, List<Played>> {
        val pitches = listOf(60, 62, 64, 65, 67, 69, 71, 72)
        val tune = List(random.nextInt(3, 7)) {
            if (random.nextDouble() < 0.15) s(4) else n(pitches.random(random), listOf(2, 4, 8, 12).random(random), slurred = random.nextDouble() < 0.2)
        }
        val play = BeatPlay(*tune.toTypedArray())
        val played = mutableListOf<Played>()
        var free = -0.5
        for (slot in play.timetable.slots) {
            if (slot.item !is Sounding || random.nextDouble() < 0.1) continue
            val from = maxOf(slot.start + random.nextDouble(-0.5, 0.9), free + 0.05)
            val to = from + (slot.end - slot.start) * random.nextDouble(0.2, 2.0)
            played += Played((slot.item as Sounding).midi, from, to, slot.start, slot.end)
            free = to
        }
        val marked = tune.map { item ->
            val fermata = random.nextDouble() < 0.3
            when (item) {
                is Sounding -> item.copy(
                    marks = Marks(
                        Articulation.entries.filter { random.nextDouble() < 0.3 }.toSet(),
                        fermata = fermata,
                        loudness = Loudness.entries.random(random).takeIf { random.nextDouble() < 0.3 },
                    ),
                )
                is Silence -> item.copy(marks = Marks(fermata = fermata))
                else -> item
            }
        }
        return Triple(tune, marked, played)
    }

    @Test
    fun `a marked tune is never judged harsher`() {
        val random = Random(20261209)
        val forgivenSeen = mutableSetOf<StepMark>()
        repeat(60) { round ->
            val (tune, marked, played) = round(random)
            val plain = marks(tune, played)
            val withMarks = marks(marked, played)
            for (index in plain.keys + withMarks.keys) {
                val was = plain[index]
                val now = withMarks[index]
                val forgiven = was in FORGIVEN && now != null && harshness(now) < harshness(was!!)
                assertTrue("round $round, step $index: $was, marked $now\n$tune\n$marked\n$played", now == was || forgiven)
                if (forgiven) forgivenSeen += was!!
            }
        }
        assertEquals("the random playing reaches every rule", FORGIVEN, forgivenSeen)
    }

    // Since 2026-12-10 (plan Task 11) Your turn's tick waits through each fermata's hold: the same promise on that time.
    // The unmarked playing is laid on the waited time as a child who plays the page plays it: each sound begun as far from
    // its own note's time as it was and as long, a fermata's note sounding on through its own hold when it reached it
    // (another note's hold it never sounds through: that child would be holding a note through the next one's pause).
    // Only playings whose every sound begins in its own note's time, or up to half a click before it, are laid so: one
    // pushed into a later note's time by the sounds before it is no one note's playing, and its place on the waited time
    // is a guess. The frames are a hop apart (42.7 ms) and a hold, whole clicks of 1000 ms, moves a sound to another place
    // between them, so a step whose unmarked mark changes when the playing moves by a part of a hop, up to a hop, either
    // way stands on the frames' edge and is not compared.
    @Test
    fun `a marked tune on the tick that waits is never judged harsher`() {
        val random = Random(20261210)
        // ✂️ too: the note after a staccato note is never ✂️ (rule 7), which these rounds reach.
        val forgivable = FORGIVEN + StepMark.TONGUED
        val forgivenSeen = mutableSetOf<StepMark>()
        var holdsSeen = 0
        var compared = 0
        var rounds = 0
        repeat(200) { round ->
            val (tune, marked, played) = round(random)
            if (played.any { it.from < it.start - 0.5 || it.from >= it.end }) return@repeat
            rounds++
            val plain = marks(tune, played)
            val hop = PitchFrame.DEFAULT_HOP_MS / 1000.0
            val nearby = listOf(-1.0, -0.75, -0.5, -0.25, 0.25, 0.5, 0.75, 1.0).map { part ->
                marks(tune, played.map { it.copy(from = it.from + part * hop, to = it.to + part * hop) })
            }
            val held = BeatPlay(*marked.toTypedArray(), holds = true)
            val table = held.timetable
            holdsSeen += table.holds.size
            val clickMs = table.pulse.clickMs
            for (p in played) {
                val fromMs = table.msAt(p.start) + (p.from - p.start) * clickMs
                val ownHolds = table.holds.filter { it.at > p.start && it.at <= p.end && it.at <= p.to }.sumOf { it.ms }
                held.soundMs(p.midi, fromMs, fromMs + (p.to - p.from) * clickMs + ownHolds)
            }
            val withMarks = held.play().marks
            for (index in plain.keys + withMarks.keys) {
                val was = plain[index]
                if (nearby.any { it[index] != was }) continue
                compared++
                val now = withMarks[index]
                val forgiven = was in forgivable && now != null && harshness(now) < harshness(was!!)
                assertTrue("round $round, step $index: $was, marked $now\n$tune\n$marked\n$played", now == was || forgiven)
                if (forgiven) forgivenSeen += was!!
            }
        }
        assertTrue("enough rounds: $rounds", rounds >= 60)
        assertTrue("the rounds have holds: $holdsSeen", holdsSeen >= 40)
        assertTrue("most steps are compared: $compared", compared >= 200)
        assertTrue("the random playing reaches every rule: $forgivenSeen", forgivenSeen.containsAll(FORGIVEN))
    }

    private companion object {
        /** The marks a mark can forgive. */
        val FORGIVEN = setOf(StepMark.SHORT, StepMark.LONG, StepMark.LATE)

        /** A heard note's mark by its strength, the strongest highest (`BeatRun.heardMark`'s order). */
        fun harshness(mark: StepMark): Int = when (mark) {
            StepMark.SHORT, StepMark.LONG -> 5
            StepMark.EARLY, StepMark.LATE -> 4
            StepMark.TONGUED -> 3
            StepMark.HIGH, StepMark.LOW -> 2
            StepMark.RETRY -> 1
            StepMark.FIRST_TRY -> 0
            StepMark.OTHER, StepMark.NOTHING -> 6
        }
    }
}
