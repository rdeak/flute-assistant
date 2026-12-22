// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.debug.session

import hr.bertlab.fluteassistant.domain.listen.NoteOnsetTracker
import hr.bertlab.fluteassistant.domain.listen.PitchFrame
import hr.bertlab.fluteassistant.domain.notes.HoldGame
import hr.bertlab.fluteassistant.domain.notes.HoldRules
import hr.bertlab.fluteassistant.domain.notes.endedFrom
import java.util.Locale
import kotlin.random.Random

/**
 * A kept Hold round ([HoldSession]) run again on the laptop (since 2026-11-28): its audio framed the engine's way and
 * through the real detector (`ListenPath.frames`), each opening of the microphone apart and only as far as the round got
 * with it ([framesOf]), a tracker seeded with the room's floor the round began with, and a
 * [HoldGame] under `rules` (the round's own unless a sweep gives others) drawing its notes from the round's seed.
 */
object HoldReplay {

    /** The balloons of [session] replayed, in order, as the phone's `session.balloon` lines give them. */
    fun replay(session: HoldSession, rules: HoldRules = session.rules): List<HoldSession.Balloon> {
        val tracker = NoteOnsetTracker(session.trackerRules, session.floor)
        val game = HoldGame(session.notes, emptySet(), Random(session.seed), rules, tracker, session.previous)
        val balloons = mutableListOf<HoldSession.Balloon>()
        for ((opening, frames) in Openings.each(session.audio, session.reopened, session.frames).withIndex()) {
            // The microphone closed before it opened again: a balloon growing then waits again, as the view model tells the game.
            if (opening > 0) game.stopped()
            for (frame in frames) {
                val before = game.state
                val after = game.onFrame(frame)
                after.endedFrom(before)?.let {
                    val pushed = logged(after.pushedMs).takeIf { session.balloons.all { b -> b.pushedMs != null } }
                    balloons += HoldSession.Balloon(before.midi, before.beats, it.word, pushed)
                }
            }
        }
        return balloons
    }

    /** The frames the round heard ([Openings.frames]: each opening of the microphone apart, only as far as the round got). */
    internal fun framesOf(session: HoldSession): List<PitchFrame> =
        Openings.frames(session.audio, session.reopened, session.frames)

    /** [ms] as the log writes it, two decimals: what a replay compares with. */
    private fun logged(ms: Double): Double = String.format(Locale.ROOT, "%.2f", ms).toDouble()

    /** One line a balloon, the phone's and the replay's side by side. */
    fun report(session: HoldSession, rules: HoldRules = session.rules): String {
        val replayed = replay(session, rules)
        val lines = (0 until maxOf(replayed.size, session.balloons.size)).map { i ->
            val phone = session.balloons.getOrNull(i)
            val again = replayed.getOrNull(i)
            val mark = if (phone == again) " " else "*"
            "$mark ${i + 1}: phone ${phone?.let(::spell) ?: "-"}, replay ${again?.let(::spell) ?: "-"}"
        }
        val head = "${session.dir.name}: ${session.balloons.size} balloons, ${lines.count { it.startsWith("*") }} differ"
        val older = session.older.takeIf { it.isNotEmpty() }
            ?.let { "recorded under rules this build no longer has (${it.joinToString(", ")}): the replay is today's game, not the phone's" }
        return (listOfNotNull(head, older) + lines).joinToString("\n")
    }

    private fun spell(b: HoldSession.Balloon) = "${b.midi}/${b.beats} ${b.end}" + (b.pushedMs?.let { " pushed $it ms" } ?: "")
}
