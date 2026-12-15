// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.edit

import hr.bertlab.fluteassistant.domain.engrave.EngraverMarksTest
import hr.bertlab.fluteassistant.domain.perform.Playback
import hr.bertlab.fluteassistant.domain.score.Articulation.ACCENT
import hr.bertlab.fluteassistant.domain.score.Articulation.STACCATO
import hr.bertlab.fluteassistant.domain.score.Articulation.TENUTO
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.Hairpin
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.Loudness
import hr.bertlab.fluteassistant.domain.score.Marks
import hr.bertlab.fluteassistant.domain.score.Silence
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.s
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.domain.tuner.NoteSpelling
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * The keys keep a step's marks (spec `2026-12-09-flute-marks-and-dynamics-design.md`, "A note written again keeps its
 * marks"): a letter on a chosen step changes its pitch and length and keeps them; the rest key keeps its fermata and
 * loudness; a breath carries none; a tie typed with ⌒ keeps the first note's.
 */
class ScoreWriterMarksTest {
    private val marked = Marks(setOf(STACCATO, ACCENT), fermata = true, loudness = Loudness.MF, hairpin = Hairpin.CRESCENDO)
    private val quarter = Playback.durationMs(HoldLength.QUARTER.duration, ScoreWriter.WRITING_PULSE)

    private fun writer(vararg items: LineItem) = ScoreWriter(score(*items))

    private fun ScoreWriter.key(midi: Int): Int {
        chooseOctave(Math.floorDiv(midi - 60, 12) + 1)
        return NoteSpelling.letterOf(midi)
    }

    @Test
    fun `a letter on a chosen marked note keeps its marks`() {
        val writer = writer(n(60, 4), n(62, 4).copy(marks = marked), n(64, 4))
        writer.choose(1)
        writer.press(writer.key(67), 0)
        writer.release(quarter * 2)
        assertEquals(Sounding(n(67, 8).pitch, n(67, 8).duration, marks = marked), writer.tune[1])
    }

    @Test
    fun `the rest key on a chosen marked note keeps its fermata and loudness and drops its articulations`() {
        val writer = writer(n(60, 4), n(62, 4).copy(marks = marked), n(64, 4))
        writer.choose(1)
        writer.press(null, 0)
        writer.release(quarter)
        assertEquals(s(4).copy(marks = marked.copy(articulations = emptySet())), writer.tune[1])
    }

    @Test
    fun `a held key growing on a chosen step keeps its marks`() {
        val writer = writer(n(60, 4), s(4).copy(marks = Marks(fermata = true, loudness = Loudness.P)), n(64, 4))
        writer.choose(1)
        writer.press(null, 0)
        writer.grow(HoldLength.HALF)
        assertEquals(s(8).copy(marks = Marks(fermata = true, loudness = Loudness.P)), writer.tune[1])
        val notes = writer(n(60, 4).copy(marks = marked), n(64, 4))
        notes.choose(0)
        notes.press(notes.key(62), 0)
        notes.grow(HoldLength.WHOLE)
        assertEquals(n(62, 16).copy(marks = marked), notes.tune[0])
    }

    @Test
    fun `a tie typed with join keeps the first note's marks`() {
        val writer = writer(n(60, 4), n(67, 4).copy(marks = marked))
        assertTrue(writer.join())
        writer.press(writer.key(67), 0)
        writer.release(quarter)
        assertEquals(listOf(n(60, 4), n(67, 8).copy(marks = marked)), writer.tune)
    }

    @Test
    fun `a breath on a chosen marked step carries none`() {
        val writer = writer(n(60, 4).copy(marks = Marks(setOf(TENUTO))), n(62, 4).copy(marks = marked), n(64, 4))
        writer.choose(1)
        assertTrue(writer.breath().replaced)
        assertEquals(listOf(n(60, 4).copy(marks = Marks(setOf(TENUTO))), Breath, n(64, 4)), writer.tune)
    }

    @Test
    fun `a sticker with nothing chosen goes on the step before the caret`() {
        val writer = writer(n(60, 4), n(62, 4), Breath, n(64, 4))
        writer.tapStep(2) // the caret after the breath
        assertEquals(1, writer.stickerTarget())
        assertEquals(1, ScoreWriter.stickerTarget(writer.tune, null, caret = 3))
        writer.stickers()
        writer.stick(Sticker.FERMATA)
        assertTrue(writer.tune[1].marks.fermata)
        assertEquals("the caret stays", 3, writer.caret)
        writer.placeCaret(0)
        assertNull("nothing before the caret", writer.stickerTarget())
        assertFalse(ScoreWriter.canStick(writer.tune, null, caret = 0, Sticker.FERMATA))
        assertFalse(writer.stickers().open)
    }

    /**
     * Random key presses on random marked lines: no mark ever appears, and one leaves only with its step (🧽, a breath in
     * its place), through the rest key (its articulations), or when two items join (the second's, where the first has its
     * own: [Marks.joinedWith]).
     */
    @Test
    fun `random presses on a marked line never lose a mark but where the spec drops one`() {
        val random = Random(8)
        repeat(400) {
            val items = List(random.nextInt(12)) {
                when (random.nextInt(6)) {
                    0 -> Breath
                    1 -> s(1 + random.nextInt(12)).copy(marks = EngraverMarksTest.randomMarks(random, rest = true))
                    else -> n(60 + random.nextInt(37), 1 + random.nextInt(12), slurred = random.nextBoolean())
                        .copy(marks = EngraverMarksTest.randomMarks(random, rest = false))
                }
            }
            val writer = ScoreWriter(score(items))
            var now = 0L
            repeat(30) {
                val old = writer.tune
                val chosen = writer.selected
                val allowed = mutableMapOf<String, Int>()
                fun allow(item: LineItem?, only: (String) -> Boolean = { true }) {
                    atoms(item).filter(only).forEach { allowed.merge(it, 1, Int::plus) }
                }
                // The second of two items that may join loses its articulations, and what the first has a kind of: a
                // step written in another's place may become a note or a silence, so any two neighbours may join.
                fun allowJoin(first: LineItem?, second: LineItem?) {
                    if (first == null || second == null || first == Breath || second == Breath) return
                    val have = atoms(first).map(::kindOf)
                    allow(second) { kindOf(it) == "art" || kindOf(it) in have }
                }
                when (random.nextInt(9)) {
                    0, 1, 2 -> { // a key held and let go, at the caret or on the chosen step
                        val key = if (random.nextInt(5) == 0) null else random.nextInt(7)
                        if (key != null) writer.chooseOctave(1 + random.nextInt(4))
                        if (chosen != null) {
                            if (key == null) allow(old[chosen]) { it.startsWith("art") }
                            allowJoin(old.getOrNull(chosen - 1), old[chosen])
                            allowJoin(old[chosen], old.getOrNull(chosen + 1))
                        }
                        writer.press(key, now)
                        writer.release(now + random.nextLong(30, 2_000))
                    }
                    3 -> old.indices.randomOrNull(random)?.let { writer.tapStep(it) }
                    4 -> writer.join()
                    5 -> writer.sign()
                    6 -> {
                        if (chosen != null) allow(old[chosen])
                        writer.breath()
                    }
                    else -> {
                        val at = chosen ?: (writer.caret - 1)
                        if (at >= 0) {
                            allow(old[at])
                            allowJoin(old.getOrNull(at - 1), old.getOrNull(at + 1))
                        }
                        writer.erase()
                    }
                }
                now += 3_000
                val before = count(old)
                val after = count(writer.tune)
                for (atom in before.keys + after.keys) {
                    val was = before[atom] ?: 0
                    val now2 = after[atom] ?: 0
                    assertTrue("no $atom appears: $old -> ${writer.tune}", now2 <= was)
                    assertTrue("$atom lost: $old -> ${writer.tune}", now2 >= was - (allowed[atom] ?: 0))
                }
            }
        }
    }

    private fun kindOf(atom: String): String = atom.substringBefore(':')

    /** Each mark of [item] as a word: `art:STACCATO`, `fermata:`, `loud:P` (any loudness counts as one kind), `hairpin:…`. */
    private fun atoms(item: LineItem?): List<String> {
        val marks = item?.marks ?: return emptyList()
        return marks.articulations.map { "art:$it" } +
            listOfNotNull("fermata:".takeIf { marks.fermata }, marks.loudness?.let { "loud:$it" }, marks.hairpin?.let { "hairpin:$it" })
    }

    private fun count(items: List<LineItem>): Map<String, Int> = items.flatMap(::atoms).groupingBy { it }.eachCount()
}
