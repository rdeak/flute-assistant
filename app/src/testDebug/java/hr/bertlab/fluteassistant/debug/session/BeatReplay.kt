// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.debug.session

import hr.bertlab.fluteassistant.domain.flute.BeatFrame
import hr.bertlab.fluteassistant.domain.flute.BeatRun
import hr.bertlab.fluteassistant.domain.flute.StepMark
import hr.bertlab.fluteassistant.ui.flute.ListenPath
import java.util.Locale
import kotlin.math.abs

/**
 * A recorded beat run ([BeatSession]) heard again on the laptop: its audio framed as the engine frames it, the clicks
 * found in the sound again ([ListenPath.framesWithClicks]), each click told to the run before the row it was told before
 * on the phone, under the rules recorded or others ([report]), or a rule swept over values ([sweep]).
 */
object BeatReplay {

    /**
     * What a replay gave: its rows, its marks, where its clicks' time came from, how long after the clocks' time its beat
     * stood ([lagMs], `BeatRun.tickLagMs`) and what its own sound said of that for the next run ([heardLagMs]).
     */
    class Replayed(
        val rows: List<BeatFrame>,
        val marks: Map<Int, StepMark>,
        val timing: BeatRun.Timing,
        val lagMs: Double? = null,
        val heardLagMs: Double? = null,
    ) {
        /** `timing=<source> lag=<ms|none> heard=<ms|none>`. */
        val timed: String get() = "timing=${timing.name.lowercase(Locale.ROOT)} lag=${ms(lagMs)} heard=${ms(heardLagMs)}"

        private fun ms(value: Double?) = value?.let { String.format(Locale.ROOT, "%.1f", it) } ?: "none"
    }

    fun replay(session: BeatSession, rules: BeatRun.Rules = session.setup.run): Replayed {
        val frames = ListenPath.framesWithClicks(session.audio.samples, session.audio.sampleRate).frames
        val run = BeatRun(session.setup.copy(run = rules))
        val rows = mutableListOf<BeatFrame>()
        var next = 0
        for ((i, frame) in frames.withIndex()) {
            if (session.rows.isNotEmpty() && i >= session.rows.size) break // the phone's run ended here
            while (next < session.clicks.size && session.clicks[next].frame <= i) {
                session.clicks[next].let { run.onClick(it.click, it.clockMs) }
                next++
            }
            rows += run.onFrame(frame).row
        }
        return Replayed(rows, run.marks, run.timing, run.tickLagMs, run.heardLagMs)
    }

    /** The replay under [rules] against the phone's rows and marks, as `replay.txt` holds it (`replay-all.sh` reads it). */
    fun report(session: BeatSession, rules: BeatRun.Rules = session.setup.run): String {
        val replayed = replay(session, rules)
        val out = StringBuilder()
        val pulse = session.setup.timetable.pulse
        out.appendLine(
            "session: ${session.dir.name} run=beat bpm=${pulse.bpm} time=${pulse.timeSignature.label} rows=${session.rows.size} " +
                "clicks=${session.clicks.size} tick=${session.setup.tickHeard}",
        )
        val differing = session.rows.indices.filter { it >= replayed.rows.size || !same(session.rows[it], replayed.rows[it]) }
        out.appendLine(if (differing.isEmpty()) "diff: none" else "diff: first=${differing.first() + 1} count=${differing.size}")
        differing.take(5).forEach { i ->
            out.appendLine("  frame ${i + 1}: phone ${cells(session.rows[i])} replay ${replayed.rows.getOrNull(i)?.let(::cells) ?: "none"}")
        }
        out.appendLine("replay:")
        out.appendLine("  ${replayed.timed} marks=${Session.spell(replayed.marks)}")
        out.appendLine("phone:")
        out.appendLine("  marks=${session.ended?.let(Session::spell) ?: "none"}")
        session.pin?.let { out.appendLine("pin:\n  marks=${Session.spell(it)}") }
        return out.toString()
    }

    /** `<rule>=<v1>,<v2>`: the marks a replay gives with the rule at each value, the rest as recorded. */
    fun sweep(session: BeatSession, spec: String): String {
        val name = spec.substringBefore('=')
        require(name in BeatRun.Rules.NAMES) { "no beat run rule named $name" }
        return spec.substringAfter('=').split(',').joinToString("\n", postfix = "\n") { value ->
            val replayed = replay(session, session.setup.run.with(name, value.toDouble()))
            "$name=$value ${replayed.timed} marks=${Session.spell(replayed.marks)}"
        }
    }

    /** Whether two rows say the same: what the tracker and the run made of the frame, the click found in it included. */
    private fun same(a: BeatFrame, b: BeatFrame): Boolean =
        a.decision == b.decision && a.sounding == b.sounding && a.onset == b.onset && a.slot == b.slot &&
            a.given == b.given && clickSame(a.frame.clickAtMs, b.frame.clickAtMs)

    /** The table keeps a click's place to the hundredth of a ms. */
    private fun clickSame(a: Double?, b: Double?): Boolean = if (a == null || b == null) a == b else abs(a - b) < 0.006

    private fun cells(row: BeatFrame): String =
        "${row.decision} sounding=${row.sounding} onset=${row.onset} slot=${row.slot} " +
            "click=${row.frame.clickAtMs} given=${row.given}"
}
