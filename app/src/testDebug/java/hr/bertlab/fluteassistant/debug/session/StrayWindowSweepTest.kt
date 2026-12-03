// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.debug.session

import hr.bertlab.fluteassistant.debug.session.StrayWindowSweep.Steps
import hr.bertlab.fluteassistant.domain.edit.HoldLength.HALF
import hr.bertlab.fluteassistant.domain.edit.HoldLength.QUARTER
import hr.bertlab.fluteassistant.domain.flute.StepMark
import hr.bertlab.fluteassistant.domain.listen.NoteOnsetTracker
import hr.bertlab.fluteassistant.domain.listen.PitchFrame
import hr.bertlab.fluteassistant.domain.notes.HoldFrames.quiet
import hr.bertlab.fluteassistant.domain.notes.HoldFrames.tone
import hr.bertlab.fluteassistant.domain.notes.ScaleGame
import hr.bertlab.fluteassistant.domain.notes.ScaleRules
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.note
import hr.bertlab.fluteassistant.domain.score.rest
import hr.bertlab.fluteassistant.ui.flute.ListenPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.Locale

/**
 * The sweep of the scales game's stray window (`ScaleRules.strayMs`) over the recordings of Listen to me on the beat and
 * of Hold (2026-12-03): the way [StrayWindowSweep] counts, tested on hand-made frames, and the tool itself, which is a
 * test only because that is what runs the app's classes on the JVM: skipped without `-Psession=`, and it never fails on
 * a value.
 */
class StrayWindowSweepTest {

    private val hop = PitchFrame.DEFAULT_HOP_MS
    private val three = ScaleGame.TRACKER_RULES
    private val g4 = 67
    private val a4 = 69
    private val b4 = 71
    private val c5 = 72
    private val d5 = 74
    private val e5 = 76

    /** Frames and the step the phone's clock put each in, built a segment at a time. */
    private class Heard {
        val frames = mutableListOf<PitchFrame>()
        val slots = mutableListOf<Int>()

        fun add(slot: Int, segment: List<PitchFrame>) = apply {
            frames += segment
            repeat(segment.size) { slots += slot }
        }

        /** [midi] held [ms] and tongued, in the room's quiet after it, while the phone says step [slot]. */
        fun tongued(slot: Int, midi: Int, ms: Double = 300.0) = add(slot, tone(midi, ms) + quiet(100.0))
    }

    private fun steps(vararg midis: Int): Steps = StrayWindowSweep.stepsOf(midis.map { note(it, QUARTER) })

    private fun run(heard: Heard, steps: Steps, rules: ScaleRules = ScaleRules()) =
        StrayWindowSweep.run(heard.frames, heard.slots.toIntArray(), steps, floor = null, rules = rules, trackerRules = three)

    @Test
    fun `a pitch written again is one step, and a rest or a breath belongs to the step before it`() {
        val tune = listOf(note(g4, QUARTER), note(g4, QUARTER), rest(HALF), note(g4, QUARTER), note(a4, QUARTER), Breath, note(a4, QUARTER), note(b4, QUARTER))
        val steps = StrayWindowSweep.stepsOf(tune)
        assertEquals(listOf(g4, a4, b4), steps.pitches.map { it.midi })
        assertEquals(listOf(listOf(0, 1, 3), listOf(4, 6), listOf(7)), steps.items)
        assertEquals(listOf(0, 0, 0, 0, 1, 1, 1, 2), steps.stepOfItem.toList())
    }

    @Test
    fun `a rest before the first note belongs to no step`() {
        val steps = StrayWindowSweep.stepsOf(listOf(rest(QUARTER), note(g4, QUARTER), note(a4, QUARTER)))
        assertEquals(listOf(-1, 0, 1), steps.stepOfItem.toList())
    }

    @Test
    fun `a stray that holds the window is a miss on the step she was playing, and a longer window forgives it`() {
        val heard = Heard().tongued(0, g4).tongued(1, a4).tongued(2, d5) // D5 held where B4 is wanted
            .tongued(2, b4)
        val steps = steps(g4, a4, b4)
        val strict = run(heard, steps)
        assertEquals(listOf(0, 0, 1), strict.misses.toList())
        val miss = strict.log.single()
        assertEquals(2, miss.step)
        assertEquals(d5, miss.midi)
        assertTrue(miss.placed)
        assertTrue("held from its onset to the frame that judged it: ${miss.heldFrames}", miss.heldFrames in 4..6)
        assertEquals(listOf(true, true, true), strict.reached.toList())
        val tally = StrayWindowSweep.Tally().also { it.add(steps, mapOf(0 to StepMark.FIRST_TRY, 1 to StepMark.FIRST_TRY, 2 to StepMark.FIRST_TRY), strict) }
        assertEquals("the tonic's step is a warm-up: not judged", 2, tally.starred.judged)
        assertEquals(1, tally.starred.withMiss)
        assertEquals(50.0, tally.starred.per100, 1e-9)
        val patient = run(heard, steps, ScaleRules(strayMs = 400.0))
        assertEquals(listOf(0, 0, 0), patient.misses.toList())
    }

    @Test
    fun `a miss on a step the phone heard another note in is a wrong note caught`() {
        val heard = Heard().tongued(0, g4).tongued(1, a4).tongued(2, d5).tongued(2, b4)
        val steps = steps(g4, a4, b4)
        val tally = StrayWindowSweep.Tally().also { it.add(steps, mapOf(0 to StepMark.FIRST_TRY, 1 to StepMark.FIRST_TRY, 2 to StepMark.OTHER), run(heard, steps)) }
        assertEquals(1, tally.other.judged)
        assertEquals(1, tally.other.withMiss)
        assertEquals(0, tally.starred.withMiss)
    }

    @Test
    fun `a step with no mark is not counted`() {
        val heard = Heard().tongued(0, g4).tongued(1, a4).tongued(2, b4)
        val steps = steps(g4, a4, b4)
        val tally = StrayWindowSweep.Tally().also { it.add(steps, mapOf(0 to StepMark.FIRST_TRY), run(heard, steps)) }
        assertEquals(1, tally.starred.steps)
        assertEquals("the tonic only: a warm-up", 0, tally.starred.judged)
        assertEquals("FIRST_TRY is also a right note", 1, tally.right.steps)
        assertEquals(0, tally.other.steps)
    }

    @Test
    fun `a note the phone did not hear is credited and counted as unheard`() {
        // A4 never sounds: B4 is the note after the wanted one, so the game takes A4 as played (no note heard) and credits B4.
        val heard = Heard().tongued(0, g4).tongued(2, b4)
        val out = run(heard, steps(g4, a4, b4))
        assertEquals(3, out.credited)
        assertEquals(1, out.unheard)
        assertEquals(0, out.restarts)
    }

    @Test
    fun `a game left two steps behind the slot starts again there and counts no miss for the notes it skipped`() {
        // She plays G4, then C5 D5 E5 where A4 is wanted; the phone puts them in steps 3, 4, 5. Left alone the game would
        // miss C5 on A4, and D5 and E5 as well.
        val heard = Heard().tongued(0, g4).tongued(3, c5).tongued(4, d5).tongued(5, e5)
        val steps = steps(g4, a4, b4, c5, d5, e5)
        val out = run(heard, steps)
        assertEquals(1, out.restarts)
        assertEquals(listOf(0, 0, 0, 0, 0, 0), out.misses.toList())
        assertEquals(0, out.unplaced)
        assertTrue("its first step is a warm-up", out.excluded[3])
        assertEquals(listOf(false, false, true, false, false), (1..5).map { out.excluded[it] })
        assertTrue(out.reached[5])
    }

    @Test
    fun `a miss far from the slot is left out, not counted for the step the game waits on`() {
        // The phone's slot runs a step ahead of the game's (she plays late): within one, counted. Two ahead: restarted.
        // A game that cannot restart (the slot beyond the tune's end is no step) leaves its misses unplaced.
        val heard = Heard().tongued(0, g4).tongued(-1, d5) // no slot for the stray: nothing says where she was
        val steps = steps(g4, a4, b4)
        val out = run(heard, steps)
        assertEquals(listOf(0, 0, 0), out.misses.toList())
        assertEquals(1, out.unplaced)
        assertEquals("the unplaced miss is on the step the game waited for", listOf(0, 1, 0), out.unplacedAt.toList())
        val tally = StrayWindowSweep.Tally().also { it.add(steps, mapOf(0 to StepMark.FIRST_TRY, 1 to StepMark.FIRST_TRY), out) }
        assertEquals("no placed miss", 0, tally.starred.withMiss)
        assertEquals("but a starred step the game missed with the slot saying nothing", 1, tally.starred.withUnplaced)
        assertEquals(1, tally.right.withUnplaced)
        assertEquals(1, tally.right.unplacedMisses)
    }

    @Test
    fun `an attack stray that the balloon's note follows within 300 ms is counted, with how long it held`() {
        // G#4 for five frames, then G4. With the tracker's lock of three frames the stray is named on the third, steady
        // on two more; two unsteady frames follow before G4 locks, on the third frame of it.
        val frames = quiet(200.0) + tone(68, 5 * hop) + tone(g4, 600.0)
        val others = StrayWindowSweep.others(frames, IntArray(frames.size) { g4 }, three, floor = null, highCents = ScaleRules().highCents)
        val strays = StrayWindowSweep.attackStrays(others)
        assertEquals(1, strays.size)
        assertEquals(2 * hop, strays.single().lengthMs!!, 1e-6)
        assertEquals(5 * hop, strays.single().untilOwnMs!!, 1e-6)
    }

    @Test
    fun `a sharp attack the game credits is no other note, and a note nothing follows is no attack stray`() {
        // G4 70 cents sharp is named G#4 and locked 70 over G4: the right note blown high, no stray. Then D5, which no G4 follows.
        val frames = quiet(200.0) + tone(68, 600.0, cents = -30.0) + quiet(200.0) + tone(d5, 600.0)
        val others = StrayWindowSweep.others(frames, IntArray(frames.size) { g4 }, three, floor = null, highCents = ScaleRules().highCents)
        assertEquals(others.toString(), 1, others.size)
        assertNull("the balloon's note never came", others.single().untilOwnMs)
        assertTrue(others.single().lengthMs!! > 300.0)
        assertTrue(StrayWindowSweep.attackStrays(others).isEmpty())
    }

    @Test
    fun `a note the balloon's note follows later than an attack is another note but no stray`() {
        // D5 for 400 ms, then G4: it was a note she left (and corrected), not an attack.
        val frames = quiet(200.0) + tone(d5, 400.0) + tone(g4, 600.0)
        val others = StrayWindowSweep.others(frames, IntArray(frames.size) { g4 }, three, floor = null, highCents = ScaleRules().highCents)
        assertEquals(others.toString(), 1, others.size)
        assertTrue(others.single().untilOwnMs!! > StrayWindowSweep.FOLLOW_MS)
        assertTrue(StrayWindowSweep.attackStrays(others).isEmpty())
    }

    @Test
    fun `a window judges the notes that held to a steady frame at least as long after their onset`() {
        assertTrue(StrayWindowSweep.Other(128.0, null).judgedAt(120.0))
        assertTrue(StrayWindowSweep.Other(128.0, null).judgedAt(128.0))
        assertTrue(!StrayWindowSweep.Other(128.0, null).judgedAt(150.0))
        assertTrue(StrayWindowSweep.Other(0.0, 128.0).judgedAt(0.0))
        assertTrue("a note with no steady frame is judged at no window", !StrayWindowSweep.Other(null, null).judgedAt(0.0))
    }

    @Test
    fun `percentiles take the nearest rank`() {
        val sorted = (1..100).map { it.toDouble() }
        assertEquals(50.0, StrayWindowSweep.percentile(sorted, 0.5)!!, 0.0)
        assertEquals(99.0, StrayWindowSweep.percentile(sorted, 0.99)!!, 0.0)
        assertEquals(100.0, StrayWindowSweep.percentile(sorted, 1.0)!!, 0.0)
        assertNull(StrayWindowSweep.percentile(emptyList(), 0.5))
    }

    @Test
    fun `the lowest onsets of a session are listed with how long they sounded`() {
        val frames = quiet(200.0) + tone(61, 400.0) + quiet(200.0) + tone(g4, 400.0)
        val low = StrayWindowSweep.lowOnsets(frames, 60..62, three, floor = null)
        assertEquals(1, low.size)
        assertEquals(61, low.single().midi)
        assertTrue(low.single().heldMs in 300.0..450.0)
    }

    /**
     * The tool: `-Psession=<folder>` names a folder of recordings (`sessions`), `-Psweep=strayMs=<v1>,<v2>,...` the values
     * (60, 90, 120, 150, 180 and 240 when none). Every beat run in it is played by a [ScaleGame] over its tune at each
     * value, under the scales game's tracker (smoothing 3) and under the shared default's (5), counted against the marks the
     * phone gave; every Hold round gives its attack strays. The table goes to `build/reports/stray-window.txt`, the misses
     * it counts to `stray-window-detail.txt` and, for the two questions the rules carry about a voice, the low onsets in
     * sessions whose music never goes there to `stray-window-voice.txt`. The recordings are a child's playing: read, never copied.
     */
    @Test
    fun `sweeps the stray window over the recordings named by fa session`() {
        val path = System.getProperty("fa.session").orEmpty()
        assumeTrue("no -Psession=<folder of sessions> given", path.isNotBlank())
        val spec = System.getProperty("fa.sweep").orEmpty().ifBlank { "strayMs=60,90,120,150,180,240" }
        require(spec.startsWith("strayMs=")) { "-Psweep= names the stray window: strayMs=<v1>,<v2>,..." }
        val values = spec.substringAfter('=').split(',').map { it.toDouble() }
        val dirs = File(path).listFiles { f -> f.isDirectory }.orEmpty().sortedBy { it.name }
        val beats = dirs.filter { BeatSession.isBeat(it) }
        val holds = dirs.filter { HoldSession.isHold(it) }
        assumeTrue("no beat run or Hold round at $path", beats.isNotEmpty() || holds.isNotEmpty())
        val smoothings = listOf(ScaleGame.TRACKER_RULES.smoothing, NoteOnsetTracker.Rules().smoothing).distinct()
        fun trackerAt(smoothing: Int) = ScaleGame.TRACKER_RULES.copy(smoothing = smoothing)
        val sweep = Sweep(values, smoothings)
        for (dir in beats) sweep.addBeat(dir, ::trackerAt)
        for (dir in holds) sweep.addHold(dir, ::trackerAt)
        File("build/reports").mkdirs()
        val table = sweep.table(beats.size, holds.size)
        File("build/reports/stray-window.txt").writeText(table)
        File("build/reports/stray-window-detail.txt").writeText(sweep.detail.joinToString("\n") + "\n")
        File("build/reports/stray-window-voice.txt").writeText(sweep.voice.joinToString("\n") + "\n")
        println(table)
    }

    /** One run of the tool: the counts per smoothing and value, the strays per smoothing, what was found by hand-reading. */
    private class Sweep(val values: List<Double>, val smoothings: List<Int>) {
        val tallies = mutableMapOf<Triple<Int, Double, Boolean>, StrayWindowSweep.Tally>() // smoothing, strayMs, tick on
        val others = mutableMapOf<Int, MutableList<StrayWindowSweep.Other>>()
        val detail = mutableListOf<String>()
        val voice = mutableListOf<String>()
        var skipped = 0

        fun addBeat(dir: File, trackerAt: (Int) -> NoteOnsetTracker.Rules) {
            val session = BeatSession.load(dir)
            val marks = session.ended
            if (session.rows.isEmpty() || marks.isNullOrEmpty()) {
                skipped++
                return
            }
            val steps = StrayWindowSweep.stepsOf(session.setup.tune)
            if (steps.pitches.isEmpty()) {
                skipped++
                return
            }
            val frames = ListenPath.frames(session.audio.samples, session.audio.sampleRate).frames.take(session.rows.size)
            val slots = IntArray(frames.size) { i -> session.rows[i].slot?.let { steps.stepOfItem.getOrNull(it) } ?: -1 }
            val tick = session.setup.tickHeard
            for (smoothing in smoothings) {
                for (value in values) {
                    val outcome = StrayWindowSweep.run(frames, slots, steps, session.setup.floor, ScaleRules(strayMs = value), trackerAt(smoothing))
                    tallies.getOrPut(Triple(smoothing, value, tick)) { StrayWindowSweep.Tally() }.add(steps, marks, outcome)
                    for (miss in outcome.log) {
                        val mark = marks[steps.items[miss.step].first()]
                        detail += "smoothing=$smoothing strayMs=${value.toInt()} ${dir.name} tick=$tick row=${miss.frame} step=${miss.step} " +
                            "note=${steps.pitches[miss.step].midi} mark=${mark ?: "none"} heard=${miss.midi} heldRows=${miss.heldFrames} placed=${miss.placed}"
                    }
                }
            }
            voiceCheck(dir.name, steps.pitches.minOf { it.midi }, frames, session.setup.floor, trackerAt(smoothings.first()))
        }

        fun addHold(dir: File, trackerAt: (Int) -> NoteOnsetTracker.Rules) {
            val session = HoldSession.load(dir)
            val lines = File(dir, FileSessionRecorder.FRAMES).readLines().filter { it.isNotBlank() }
            val column = lines.first().split(',').indexOf("midi")
            val balloon = lines.drop(1).map { it.split(',')[column].toInt() }.toIntArray()
            val frames = HoldReplay.framesOf(session).take(balloon.size)
            if (frames.isEmpty()) return
            for (smoothing in smoothings) {
                others.getOrPut(smoothing) { mutableListOf() } +=
                    StrayWindowSweep.others(frames, balloon, trackerAt(smoothing), session.floor, ScaleRules().highCents)
            }
            voiceCheck(dir.name, balloon.min(), frames, session.floor, trackerAt(smoothings.first()))
        }

        /** The onsets named C4 to D4 in a session whose music never goes that low: a voice, or a note she had no business playing. */
        private fun voiceCheck(name: String, lowest: Int, frames: List<PitchFrame>, floor: Float?, rules: NoteOnsetTracker.Rules) {
            if (lowest <= LOW.last) return
            for (o in StrayWindowSweep.lowOnsets(frames, LOW, rules, floor)) {
                voice += "$name lowest=$lowest frame=${o.frame} midi=${o.midi} heldMs=${fmt(o.heldMs)} level=${fmt(o.level.toDouble())}"
            }
        }

        fun table(beats: Int, holds: Int): String {
            val out = StringBuilder()
            out.appendLine("stray window sweep: $beats beat runs ($skipped without marks or rows skipped), $holds Hold rounds")
            out.appendLine("smoothing 3 is the scales game's tracker, 5 the shared default; a miss is counted on the step the game waits for while it is within one of the phone's slot")
            out.appendLine()
            out.appendLine("Hold: onsets of another note than the balloon's (ms); length = onset to the last steady frame of that note (what the window must outlast)")
            out.appendLine("  attack stray = the balloon's note follows within ${StrayWindowSweep.FOLLOW_MS.toInt()} ms (so its length and the percentiles are capped by it); later = within ${StrayWindowSweep.LOOK_MS.toInt()} ms; never = not within")
            for (smoothing in smoothings) {
                val all = others[smoothing].orEmpty()
                val classes = listOf(
                    "attack stray" to StrayWindowSweep.attackStrays(all),
                    "later" to all.filter { it.untilOwnMs != null && it.untilOwnMs > StrayWindowSweep.FOLLOW_MS },
                    "never" to all.filter { it.untilOwnMs == null },
                )
                for ((label, list) in classes) {
                    val s = list.mapNotNull { it.lengthMs }.sorted()
                    fun p(x: Double) = StrayWindowSweep.percentile(s, x)?.let(::fmt) ?: "none"
                    out.appendLine("  smoothing=$smoothing $label: n=${list.size} (${list.count { it.lengthMs == null }} with no steady frame) length median=${p(0.5)} p90=${p(0.9)} p99=${p(0.99)} max=${s.lastOrNull()?.let(::fmt) ?: "none"}")
                }
            }
            out.appendLine("  the notes of other onsets a window judges as wrong notes (later and never, not the attack strays):")
            for (smoothing in smoothings) {
                val wrong = others[smoothing].orEmpty().filter { it.untilOwnMs == null || it.untilOwnMs > StrayWindowSweep.FOLLOW_MS }
                out.appendLine("  smoothing=$smoothing of ${wrong.size}: " + values.joinToString(" ") { "${it.toInt()}=${wrong.count { o -> o.judgedAt(it) }}" })
            }
            out.appendLine()
            out.appendLine("Beat runs: starred = marked FIRST_TRY; right = every mark of the right note (FIRST_TRY EARLY LATE SHORT LONG HIGH LOW TONGUED); other = marked OTHER")
            out.appendLine("  falls = steps with a miss the slot placed, judged = steps the game waited for, not a warm-up; per100 = falls per hundred judged")
            out.appendLine("  unplaced = steps (and misses) of the same kind with a miss while the slot said she was two steps or more from the step waited for: not in falls")
            out.appendLine("  credited = notes the game credited, unheard = of them the notes the phone did not hear (taken as played when she played the note after)")
            for (smoothing in smoothings) for (value in values) {
                out.appendLine("smoothing=$smoothing strayMs=${value.toInt()}")
                for ((label, tick) in listOf("all" to null, "tick on" to true, "tick off" to false)) {
                    val t = StrayWindowSweep.Tally()
                    val parts = tallies.filterKeys { it.first == smoothing && it.second == value && (tick == null || it.third == tick) }.values
                    fun sum(of: (StrayWindowSweep.Tally) -> StrayWindowSweep.Count, into: StrayWindowSweep.Count) = parts.forEach {
                        val c = of(it)
                        into.steps += c.steps; into.judged += c.judged; into.withMiss += c.withMiss; into.misses += c.misses
                        into.withUnplaced += c.withUnplaced; into.unplacedMisses += c.unplacedMisses
                    }
                    sum({ it.starred }, t.starred); sum({ it.right }, t.right); sum({ it.other }, t.other)
                    t.unplaced = parts.sumOf { it.unplaced }
                    t.restarts = parts.sumOf { it.restarts }
                    t.credited = parts.sumOf { it.credited }
                    t.unheard = parts.sumOf { it.unheard }
                    out.appendLine(
                        "  $label: starred falls=${t.starred.withMiss} judged=${t.starred.judged}/${t.starred.steps} per100=${fmt(t.starred.per100)} misses=${t.starred.misses}" +
                            " unplaced steps=${t.starred.withUnplaced} misses=${t.starred.unplacedMisses}" +
                            " | right falls=${t.right.withMiss} judged=${t.right.judged}/${t.right.steps} per100=${fmt(t.right.per100)} misses=${t.right.misses}" +
                            " unplaced steps=${t.right.withUnplaced} misses=${t.right.unplacedMisses}" +
                            " | other caught=${t.other.withMiss}/${t.other.judged} (of ${t.other.steps})" +
                            " | unplaced=${t.unplaced} restarts=${t.restarts} | credited=${t.credited} unheard=${t.unheard}",
                    )
                }
            }
            return out.toString()
        }

        private fun fmt(x: Double) = String.format(Locale.ROOT, "%.1f", x)
    }

    private companion object {
        /** C4 to D4: where a child's voice talks, which the flute's range takes in at its bottom. */
        val LOW = 60..62
    }
}
