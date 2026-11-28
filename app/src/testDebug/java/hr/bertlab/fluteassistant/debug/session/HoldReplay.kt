// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.debug.session

import hr.bertlab.fluteassistant.audio.tuner.AudioRecordTunerEngine
import hr.bertlab.fluteassistant.domain.listen.NoteOnsetTracker
import hr.bertlab.fluteassistant.domain.notes.HoldGame
import hr.bertlab.fluteassistant.domain.notes.HoldRules
import hr.bertlab.fluteassistant.domain.notes.endedFrom
import hr.bertlab.fluteassistant.ui.flute.ListenPath
import java.util.Locale
import kotlin.random.Random

/**
 * A kept Hold round ([HoldSession]) run again on the laptop (since 2026-11-28): its audio framed the engine's way and
 * through the real detector ([ListenPath.frames]), each opening of the microphone apart and only as far as the round got
 * with it ([framesOf]), a tracker seeded with the room's floor the round began with, and a
 * [HoldGame] under [rules] (the round's own unless a sweep gives others) drawing its notes from the round's seed.
 */
object HoldReplay {

    /** The balloons of [session] replayed, in order, as the phone's `session.balloon` lines give them. */
    fun replay(session: HoldSession, rules: HoldRules = session.rules): List<HoldSession.Balloon> {
        val tracker = NoteOnsetTracker(session.trackerRules, session.floor)
        val game = HoldGame(session.notes, emptySet(), Random(session.seed), rules, tracker, session.previous)
        val balloons = mutableListOf<HoldSession.Balloon>()
        for (frame in framesOf(session)) {
            val before = game.state
            val after = game.onFrame(frame)
            after.endedFrom(before)?.let {
                val pushed = logged(after.pushedMs).takeIf { session.balloons.all { b -> b.pushedMs != null } }
                balloons += HoldSession.Balloon(before.midi, before.beats, it.word, pushed)
            }
        }
        return balloons
    }

    /**
     * The frames the round heard: each opening of the microphone framed apart from an empty window (the engine starts
     * each one so), and only as many as the round processed before the next opening and before its end (hops tapped and
     * never heard are not the round's). A round recorded before its reopened lines said where in the audio (the final
     * review of 2026-11-28) is cut where its frames would put it, which is where the engine's hops were unless some were
     * tapped and never heard.
     */
    private fun framesOf(session: HoldSession): List<hr.bertlab.fluteassistant.domain.listen.PitchFrame> {
        val audio = session.audio
        val hop = AudioRecordTunerEngine.HOP_SIZE.toLong()
        val starts = listOf(HoldSession.Reopened(0, 0L)) + session.reopened.map { it.copy(sample = it.sample ?: it.frame * hop) }
        val ends = starts.drop(1).map { it.frame } + (session.frames ?: Int.MAX_VALUE)
        return starts.zip(ends).flatMap { (start, endFrame) ->
            val from = checkNotNull(start.sample).toInt().coerceAtMost(audio.samples.size)
            val next = starts.getOrNull(starts.indexOf(start) + 1)?.sample ?: audio.samples.size.toLong()
            val samples = audio.samples.copyOfRange(from, next.toInt().coerceIn(from, audio.samples.size))
            ListenPath.frames(samples, audio.sampleRate).frames.take((endFrame - start.frame).coerceAtLeast(0))
        }
    }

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
