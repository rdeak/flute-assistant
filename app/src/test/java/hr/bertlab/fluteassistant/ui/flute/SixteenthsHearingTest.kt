// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.domain.flute.BeatRun
import hr.bertlab.fluteassistant.domain.flute.StepMark
import hr.bertlab.fluteassistant.domain.metronome.TempoBand
import hr.bertlab.fluteassistant.domain.perform.Pulse
import hr.bertlab.fluteassistant.domain.perform.Timetable
import hr.bertlab.fluteassistant.domain.score.n
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.roundToInt

/**
 * How well "Your turn" hears sixteenths (2026-11-25, spec `2026-11-25-flute-sixteenths-design.md`, "Your turn"): measured,
 * not changed. At each animal's speed, a bar of eight sixteenths on changing notes, tongued and slurred, and on one note
 * tongued, played on the synthesized flute ([FluteSound.line]) on the beat, through the real detector and tracker
 * ([ListenPath]) and the beat run (since Task 12 of 2026-11-27, when the run that waited for each note went; it measured
 * this first). The table goes to `build/reports/sixteenths-hearing.txt` for the user; the cases it shows fully heard are
 * pinned below it, so a change that loses them shows.
 */
class SixteenthsHearingTest {

    private val rate = FluteSound.RATE

    private data class Case(val band: TempoBand, val name: String, val midis: List<Int>, val stopMs: Int, val bpm: Int = band.fromBpm)

    /** What the run made of a case: its [marks], and how many notes the tracker began ([onsets]). */
    private data class Result(val case: Case, val marks: Map<Int, StepMark>, val onsets: Int) {
        /** The notes heard as themselves: not another note, nor nothing, nor a repeat heard as the note before held on. */
        val heard: Int get() = marks.values.count { it != StepMark.OTHER && it != StepMark.NOTHING && it != StepMark.RETRY }
        val firstTry: Int get() = marks.values.count { it == StepMark.FIRST_TRY }
        val full: Boolean get() = heard == case.midis.size && onsets >= case.midis.size
    }

    private val changing = listOf(60, 62, 64, 65, 67, 65, 64, 62)
    private val same = List(8) { 71 }

    /** Each animal's slowest speed, the one the pins hold at. */
    private fun cases(): List<Case> = TempoBand.entries.flatMap { band -> casesAt(band, band.fromBpm) }

    /** Each animal's fastest speed too, for the table: a band spans many tempos (the final review of 2026-11-25). */
    private fun fastest(): List<Case> = TempoBand.entries.flatMap { band -> casesAt(band, band.untilBpm - if (band == TempoBand.entries.last()) 0 else 1) }

    private fun casesAt(band: TempoBand, bpm: Int) = listOf(
        Case(band, "changing notes, tongued (30 ms)", changing, stopMs = 30, bpm = bpm),
        Case(band, "changing notes, slurred", changing, stopMs = 0, bpm = bpm),
        Case(band, "one note, tongued (30 ms)", same, stopMs = 30, bpm = bpm),
    )

    /**
     * [case] played on the beat, no tick: the line's first note, after its 500 ms of the room, on the tune's first click
     * (the clocks put the count-in's first click that much before it, before the recording began).
     */
    private fun hear(case: Case): Result {
        val bpm = case.bpm
        val sixteenthMs = (15_000.0 / bpm).roundToInt()
        val tune = case.midis.map { n(it, 1) }
        val timetable = Timetable.of(tune, Pulse(bpm))
        val samples = FluteSound.line(case.midis.map { it to sixteenthMs }, changeStopMs = case.stopMs)
        val anchorMs = 500 - timetable.msAt(0.0)
        val steps = mutableListOf<BeatRun.Step>()
        val run = ListenPath.runBeat(
            ListenPath.frames(FluteSound.render(samples), rate), tune, timetable,
            clockMs = { it * timetable.pulse.clickMs + anchorMs }, tickHeard = false, steps = steps,
        )
        return Result(case, run.marks, steps.count { it.row.onset != null })
    }

    @Test
    fun `the table of sixteenths heard at each speed`() {
        val results = (cases() + fastest()).sortedBy { it.bpm }.map(::hear)
        val table = buildString {
            appendLine("Your turn on eight sixteenths on the beat, synthesized flute (SixteenthsHearingTest)")
            appendLine("speed       bpm  sixteenth  tune                               heard  first try  onsets")
            for (r in results) {
                appendLine(
                    "%-10s  %3d  %6d ms  %-33s  %3d/8  %6d/8  %6d".format(
                        r.case.band.name.lowercase(), r.case.bpm, (15_000.0 / r.case.bpm).roundToInt(),
                        r.case.name, r.heard, r.firstTry, r.onsets,
                    ),
                )
            }
        }
        File("build/reports").mkdirs()
        File("build/reports/sixteenths-hearing.txt").writeText(table)
        println(table)
    }

    /**
     * What the first measurement (2026-11-25) heard in full, pinned: every case at the snail's, the turtle's and the duck's
     * slowest speed (40, 60, 80), and changing notes tongued at the rabbit's (100); the table also shows each band's fastest.
     * Slurred or repeated at the rabbit's and anything at the cheetah's were not (the table): the listening is unchanged in
     * this work, and those are the user's to decide on.
     */
    @Test
    fun `sixteenths are heard in full up to the duck, and tongued on changing notes at the rabbit`() {
        val held = cases().filter { it.band <= TempoBand.DUCK || (it.band == TempoBand.RABBIT && it.midis == changing && it.stopMs > 0) }
        assertEquals(10, held.size)
        for (case in held) {
            val result = hear(case)
            assertTrue("${case.band} ${case.name}: ${result.marks}, ${result.onsets} onsets", result.full)
        }
    }
}
