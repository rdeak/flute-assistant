// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.debug.session

import hr.bertlab.fluteassistant.audio.metronome.ClickSynth
import hr.bertlab.fluteassistant.audio.metronome.ClickVariant
import hr.bertlab.fluteassistant.domain.flute.BeatRun
import hr.bertlab.fluteassistant.domain.listen.PitchFrame
import hr.bertlab.fluteassistant.domain.perform.Pulse
import hr.bertlab.fluteassistant.domain.perform.Timetable
import hr.bertlab.fluteassistant.ui.flute.FluteSound
import hr.bertlab.fluteassistant.ui.flute.ListenPath
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * A tool that happens to be a test, run by hand as [SessionReplayTest] is (skipped with no `-Psession=`): the spec's
 * target for the tick (Listen to me on the beat, "The tick"), on the recorded sessions under the folder `-Psession=`
 * names: the old run's, recorded with no tick until 2026-11-27 ([Session]; a beat run's folder already holds the tick and
 * is skipped, as [Session.load] refuses it, and so is a Hold or a scales round's: neither is a run). In each it hears
 * where the beat run finds notes beginning, mixes `ClickSynth`'s click on each of those starts at four times the
 * recording's level (the 99th percentile of |sample|), and hears it again with the clicks heard; it fails when more than
 * one note start in a hundred is lost or any moves by more than a frame. The run's clicks are put where they were mixed:
 * a pulse of one click a minute, each click told to the run, at its own moment, before its frame. The numbers go to
 * `build/reports/tick-target.txt`.
 */
class TickTargetTest {

    @Test
    fun `clicks on the note starts lose no more than one in a hundred and move none by more than a frame`() {
        val path = System.getProperty("fa.session").orEmpty()
        assumeTrue("no -Psession=<folder of sessions> given", path.isNotBlank())
        val all = File(path).listFiles { f ->
            f.isDirectory && File(f, "audio.wav").isFile && File(f, "session.log").isFile && !HoldSession.isHold(f) && !ScaleSession.isScale(f)
        }!!.sortedBy { it.name }
        // -Psweep=<count> takes that many sessions spread over the folder; -Psweep=<rule>=<v1>,<v2> sweeps a run rule.
        val sweep = System.getProperty("fa.sweep").orEmpty()
        val want = sweep.toIntOrNull() ?: all.size
        val swept = sweep.split('=').takeIf { it.size == 2 }?.let { (name, values) -> values.split(',').map { BeatRun.Rules().with(name, it.toDouble()) } }
        val lines = (swept ?: listOf(BeatRun.Rules())).map { rules -> target(all, want, rules) }
        File("build/reports").mkdirs()
        File("build/reports/tick-target.txt").writeText(lines.joinToString("\n") { it.second } + "\n" + lines.joinToString("") { it.third })
        println(lines.joinToString("\n") { it.second })
        val (passes, summary) = lines.first().let { it.first to it.second }
        assertTrue(summary, passes || swept != null)
    }

    /** The target over [want] of [all] under [rules]: whether it holds, the one-line summary, the per-session lines. */
    private fun target(all: List<File>, want: Int, rules: BeatRun.Rules): Triple<Boolean, String, String> {
        val dirs = if (want >= all.size) all else List(want) { all[it * all.size / want] }
        var starts = 0
        var lost = 0
        var worstShift = 0.0
        val shifts = sortedMapOf<Int, Int>()
        var skipped = 0
        val out = StringBuilder()
        for (dir in dirs) {
            val session = runCatching { Session.load(dir) }.getOrNull()
            if (session == null || session.audio.samples.size < session.audio.sampleRate) {
                skipped++
                continue
            }
            val rate = session.audio.sampleRate
            val samples = session.audio.samples
            val timetable = Timetable.of(session.tune, Pulse(1), session.startAt)
            val base = began(ListenPath.frames(samples, rate).frames, timetable, session, clicks = emptyList(), rules = rules)
            val loud = samples.map { abs(it) }.sorted()[((samples.size - 1) * 0.99).toInt()]
            val mixed = samples.copyOf()
            val click = ClickSynth.render(ClickVariant.BEAT, rate)
            for (start in base) FluteSound.mixClick(mixed, click, (start * rate / 1000).toInt().coerceAtLeast(0), loud)
            val mixedSteps = mutableListOf<BeatRun.Step>()
            val heard = began(ListenPath.framesWithClicks(mixed, rate).frames, timetable, session, clicks = base, steps = mixedSteps, rules = rules)
            val hop = PitchFrame.hopMsAt(rate)
            var lostHere = 0
            for (start in base) {
                val near = heard.minByOrNull { abs(it - start) }
                if (near == null || abs(near - start) > 300) {
                    lostHere++
                    continue
                }
                val shift = abs(near - start) / hop
                worstShift = maxOf(worstShift, shift)
                shifts.merge(((near - start) / hop).roundToInt(), 1, Int::plus)
                if (shift > 0.5 && out.lines().count { it.startsWith("  moved") } < 2) {
                    val at = (start / hop).toInt()
                    for (i in (at - 2)..(at + 5)) mixedSteps.getOrNull(i)?.let { s ->
                        out.appendLine("    frame $i ends ${String.format(Locale.ROOT, "%.1f", (i + 1) * hop)}: ${s.row.decision} sounding=${s.row.sounding} onset=${s.row.onset} began=${s.began} click=${s.row.frame.clickAtMs}")
                    }
                    out.appendLine("  moved ${dir.name}: base ${String.format(Locale.ROOT, "%.1f", start)} heard ${String.format(Locale.ROOT, "%.1f", near)} (${String.format(Locale.ROOT, "%+.2f", (near - start) / hop)} frames)")
                }
            }
            starts += base.size
            lost += lostHere
            out.appendLine("${dir.name}: ${base.size} starts, $lostHere lost")
        }
        val changed = rules.fields().zip(BeatRun.Rules().fields()).filter { it.first != it.second }
            .joinToString(" ") { "${it.first.first}=${it.first.second}" }.ifEmpty { "the rules as they are" }
        val summary = "$changed: tick target over ${dirs.size - skipped} sessions ($skipped skipped): $starts note starts, $lost lost " +
            "(${String.format(Locale.ROOT, "%.2f", 100.0 * lost / maxOf(1, starts))}%), shifts in frames $shifts, the worst " +
            String.format(Locale.ROOT, "%.2f", worstShift)
        return Triple(lost * 100 <= starts && worstShift <= 1.0 + 1e-6, summary, out.toString())
    }

    /**
     * Where the beat run heard notes begin in [frames], ms on its clock: with [clicks], the tick heard and click k told
     * to the run at its own moment just before the frame it falls in; with none, the tick not heard and no click told.
     */
    private fun began(
        frames: List<PitchFrame>, timetable: Timetable, session: Session, clicks: List<Double>,
        steps: MutableList<BeatRun.Step>? = null, rules: BeatRun.Rules = BeatRun.Rules(),
    ): List<Double> {
        val run = BeatRun(BeatRun.Setup(session.tune, timetable, floor = session.floor, run = rules, tickHeard = clicks.isNotEmpty()))
        val starts = mutableListOf<Double>()
        var nowMs = 0.0
        var next = 0
        for (frame in frames) {
            nowMs += frame.hopMs
            while (next < clicks.size && clicks[next] < nowMs) {
                // Click `next` heard at its own moment: the run's click grid is put there (the next is a minute on).
                run.onClick(next, clicks[next])
                next++
            }
            val step = run.onFrame(frame)
            steps?.add(step)
            step.began?.let { starts += it }
        }
        return starts
    }
}
