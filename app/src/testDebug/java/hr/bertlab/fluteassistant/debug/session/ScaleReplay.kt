// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.debug.session

import hr.bertlab.fluteassistant.domain.listen.NoteOnsetTracker
import hr.bertlab.fluteassistant.domain.notes.ScaleGame
import hr.bertlab.fluteassistant.domain.notes.ScaleRules

/**
 * A kept scales round ([ScaleSession]) run again on the laptop (since 2026-12-03): its audio framed the engine's way and
 * through the real detector, each opening of the microphone apart and only as far as the round got with it
 * ([Openings.frames]), a tracker seeded with the room's floor the round began with under the rules it ran with, and a
 * [ScaleGame] over the round's scale under [rules] (the round's own unless a sweep gives others).
 */
object ScaleReplay {

    /**
     * The notes of [session] credited again, in order, as the phone's `session.note` lines give them. The replay stops at
     * the round's last note: the view model records nothing after it, and the game's state stays frozen there.
     */
    fun replay(session: ScaleSession, rules: ScaleRules = session.rules): List<ScaleSession.Note> {
        val game = ScaleGame(session.pitches, rules, tracker(session))
        val credited = mutableListOf<ScaleSession.Note>()
        for ((i, frame) in Openings.frames(session.audio, session.reopened, session.frames).withIndex()) {
            if (game.state.roundOver) break
            val before = game.state.played.size
            val after = game.onFrame(frame)
            for (index in before until after.played.size) {
                val note = after.played[index]
                credited += ScaleSession.Note(i + 1, index, note.pitch.midi, note.heard, note.mark.word)
            }
        }
        return credited
    }

    /** The tracker a replay starts with: the rules the round ran its tracker under, and the room's floor it began with. */
    internal fun tracker(session: ScaleSession): NoteOnsetTracker = NoteOnsetTracker(session.trackerRules, session.floor)

    /** One line a note, the phone's and the replay's side by side. */
    fun report(session: ScaleSession, rules: ScaleRules = session.rules): String {
        val replayed = replay(session, rules)
        val lines = (0 until maxOf(replayed.size, session.notes.size)).map { i ->
            val phone = session.notes.getOrNull(i)
            val again = replayed.getOrNull(i)
            val mark = if (phone == again) " " else "*"
            "$mark ${i + 1}: phone ${phone?.let(::spell) ?: "-"}, replay ${again?.let(::spell) ?: "-"}"
        }
        val head = "${session.dir.name}: ${session.notes.size} notes, ${lines.count { it.startsWith("*") }} differ"
        val rules = (session.older - ScaleSession.NOTES).takeIf { it.isNotEmpty() }
            ?.let { "recorded under rules this build no longer has (${it.joinToString(", ")}): the replay is today's game, not the phone's" }
        val notes = "recorded with notes this build spells differently: the replay plays today's notes for the scale, not the phone's"
            .takeIf { ScaleSession.NOTES in session.older }
        return (listOfNotNull(head, rules, notes) + lines).joinToString("\n")
    }

    private fun spell(n: ScaleSession.Note) = "${n.wanted} heard ${n.heard ?: "none"} ${n.mark} at row ${n.frame}"
}
