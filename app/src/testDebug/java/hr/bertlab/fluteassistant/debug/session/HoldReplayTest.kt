// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.debug.session

import hr.bertlab.fluteassistant.domain.listen.NoteOnsetTracker
import hr.bertlab.fluteassistant.domain.notes.HoldGame
import hr.bertlab.fluteassistant.domain.notes.HoldRules
import hr.bertlab.fluteassistant.fakes.FakeLogger
import hr.bertlab.fluteassistant.ui.flute.FluteSound
import hr.bertlab.fluteassistant.ui.flute.ListenPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.random.Random

/**
 * A Hold round kept by the debug build (2026-11-28) replays on the laptop as the phone ran it: [HoldReplay] frames the
 * round's audio the engine's way and runs the game under the rules, the seed and the room's floor the round's log keeps.
 */
class HoldReplayTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val facts = FileSessionRecorder.Facts(app = "2.1.0", code = 1, device = "Samsung A55", sdk = 35)

    @Test
    fun `a round written by the recorder replays to the same balloons`() {
        // G4 held 2.6 s (it flies at two beats), then 1.5 s (the next asks three: it drops).
        val played = listOf(FluteSound.Played(67, 500, 2600), FluteSound.Played(67, 4600, 1500))
        val samples = FluteSound.render(FluteSound.timed(played, totalMs = 7000, toneDb = -10.0))
        val rate = FluteSound.RATE
        val seed = 11L
        val tracker = NoteOnsetTracker()
        val game = HoldGame(setOf(67), 2, emptySet(), Random(seed), tracker = tracker)
        val recorder = FileSessionRecorder(folder.root, facts, FakeLogger())
        recorder.start(setOf(67), 2, game.rules, tracker.rules, tracker.floor, seed, previous = null)
        recorder.opened(rate, "MIC")
        recorder.samples(samples, samples.size)
        for (frame in ListenPath.frames(samples, rate).frames) {
            val state = game.onFrame(frame)
            recorder.frame(frame, checkNotNull(game.result), tracker.sounding, tracker.floor, state)
        }
        recorder.end(game.state)

        val session = HoldSession.load(File(folder.root, "sessions").listFiles()!!.single())
        val replayed = HoldReplay.replay(session)
        assertEquals(listOf("flown", "short"), session.balloons.map { it.end })
        assertEquals(session.balloons, replayed)
    }

    @Test
    fun `a replay runs under the rules given`() {
        val played = listOf(FluteSound.Played(67, 500, 2600))
        val samples = FluteSound.render(FluteSound.timed(played, totalMs = 4000, toneDb = -10.0))
        val tracker = NoteOnsetTracker()
        val recorder = FileSessionRecorder(folder.root, facts, FakeLogger())
        val game = HoldGame(setOf(67), 2, emptySet(), Random(3L), tracker = tracker)
        recorder.start(setOf(67), 2, game.rules, tracker.rules, tracker.floor, 3L, previous = null)
        recorder.opened(FluteSound.RATE, "MIC")
        recorder.samples(samples, samples.size)
        for (frame in ListenPath.frames(samples, FluteSound.RATE).frames) {
            val state = game.onFrame(frame)
            recorder.frame(frame, checkNotNull(game.result), tracker.sounding, tracker.floor, state)
        }
        recorder.end(game.state)
        val session = HoldSession.load(File(folder.root, "sessions").listFiles()!!.single())
        assertEquals("flown", HoldReplay.replay(session).single().end)
        assertTrue("three beats asked of 2.6 s: it drops", HoldReplay.replay(session, HoldRules(minBeats = 3)).single().end != "flown")
    }

    /** The phone's own rounds, pulled into the repository's `sessions/` folder (never in git): each replays as it ran. */
    @Test
    fun `every recorded hold round replays as the phone ran it`() {
        // The unit tests run in app/: the repository's root is one up (a wrong path would pass as "none there").
        assertTrue("the repository root", File("../settings.gradle.kts").isFile)
        val rounds = File("../sessions").listFiles { f -> f.isDirectory && f.name.endsWith("-hold") && File(f, "audio.wav").isFile }.orEmpty()
        for (dir in rounds.sortedBy { it.name }) {
            val session = HoldSession.load(dir)
            assertEquals(dir.name, session.balloons, HoldReplay.replay(session))
        }
    }

    /** Audio after the round's last frame (a session left open while another tab listened) is not the round's. */
    @Test
    fun `a replay stops where the round ended`() {
        val played = listOf(FluteSound.Played(67, 500, 2600), FluteSound.Played(67, 4600, 3600))
        val samples = FluteSound.render(FluteSound.timed(played, totalMs = 9000, toneDb = -10.0))
        val rate = FluteSound.RATE
        val frames = ListenPath.frames(samples, rate).frames
        val tracker = NoteOnsetTracker()
        val game = HoldGame(setOf(67), 2, emptySet(), Random(5L), tracker = tracker)
        val recorder = FileSessionRecorder(folder.root, facts, FakeLogger())
        recorder.start(setOf(67), 2, game.rules, tracker.rules, tracker.floor, 5L, previous = null)
        recorder.opened(rate, "MIC")
        recorder.samples(samples, samples.size) // all of it, the second note too
        for (frame in frames.take(frames.size / 2)) { // but the round heard only the first half
            val state = game.onFrame(frame)
            recorder.frame(frame, checkNotNull(game.result), tracker.sounding, tracker.floor, state)
        }
        recorder.end(game.state)
        val session = HoldSession.load(File(folder.root, "sessions").listFiles()!!.single())
        assertEquals(listOf("flown"), session.balloons.map { it.end })
        assertEquals(session.balloons, HoldReplay.replay(session))
    }

    /**
     * Pick opened mid-round closes the microphone and keeps the recording; the engine starts each opening on an empty
     * window and the round heard only the frames it processed: a replay frames each opening apart, as far as the round got.
     */
    @Test
    fun `a round heard over two openings of the microphone replays as it ran`() {
        val rate = FluteSound.RATE
        val first = FluteSound.render(FluteSound.timed(listOf(FluteSound.Played(67, 500, 3000)), totalMs = 4000, toneDb = -10.0))
        val second = FluteSound.render(FluteSound.timed(listOf(FluteSound.Played(67, 1000, 2600)), totalMs = 4000, toneDb = -10.0))
        val tracker = NoteOnsetTracker()
        val game = HoldGame(setOf(67), 2, emptySet(), Random(9L), tracker = tracker)
        val recorder = FileSessionRecorder(folder.root, facts, FakeLogger())
        recorder.start(setOf(67), 2, game.rules, tracker.rules, tracker.floor, 9L, previous = null)
        fun hear(samples: FloatArray, frames: Int) {
            recorder.opened(rate, "MIC")
            recorder.samples(samples, samples.size)
            for (frame in ListenPath.frames(samples, rate).frames.take(frames)) {
                val state = game.onFrame(frame)
                recorder.frame(frame, checkNotNull(game.result), tracker.sounding, tracker.floor, state)
            }
        }
        hear(first, frames = 40) // Pick opened 1.7 s in, the note still sounding, its last hops never heard
        hear(second, frames = Int.MAX_VALUE)
        recorder.end(game.state)
        val session = HoldSession.load(File(folder.root, "sessions").listFiles()!!.single())
        assertEquals(listOf("short", "flown"), session.balloons.map { it.end })
        assertEquals(session.balloons, HoldReplay.replay(session))
    }
}
