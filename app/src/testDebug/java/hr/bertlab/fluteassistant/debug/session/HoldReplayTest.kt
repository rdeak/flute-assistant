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
import org.junit.Assume.assumeTrue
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
        // G4 held 2.6 s (it flies at two beats), then 1.5 s (it drops).
        val played = listOf(FluteSound.Played(67, 500, 2600), FluteSound.Played(67, 4600, 1500))
        val samples = FluteSound.render(FluteSound.timed(played, totalMs = 7000, toneDb = -10.0))
        val rate = FluteSound.RATE
        val seed = 11L
        val tracker = NoteOnsetTracker()
        val game = HoldGame(setOf(67), emptySet(), Random(seed), TWO, tracker)
        val recorder = FileSessionRecorder(folder.root, facts, FakeLogger())
        recorder.hold.start(setOf(67), game.rules, tracker.rules, tracker.floor, seed, previous = null)
        recorder.opened(rate, "MIC")
        recorder.samples(samples, samples.size)
        for (frame in ListenPath.frames(samples, rate).frames) {
            val state = game.onFrame(frame)
            recorder.hold.frame(frame, checkNotNull(game.result), tracker.sounding, tracker.floor, state)
        }
        recorder.hold.end(game.state)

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
        val game = HoldGame(setOf(67), emptySet(), Random(3L), TWO, tracker)
        recorder.hold.start(setOf(67), game.rules, tracker.rules, tracker.floor, 3L, previous = null)
        recorder.opened(FluteSound.RATE, "MIC")
        recorder.samples(samples, samples.size)
        for (frame in ListenPath.frames(samples, FluteSound.RATE).frames) {
            val state = game.onFrame(frame)
            recorder.hold.frame(frame, checkNotNull(game.result), tracker.sounding, tracker.floor, state)
        }
        recorder.hold.end(game.state)
        val session = HoldSession.load(File(folder.root, "sessions").listFiles()!!.single())
        assertEquals("flown", HoldReplay.replay(session).single().end)
        assertTrue("three beats asked of 2.6 s: it drops", HoldReplay.replay(session, TWO.copy(beats = 3)).single().end != "flown")
    }

    /**
     * A tool that happens to be a test, as `SessionReplayTest` is: the Hold rounds named by `-Psession=` (one `-hold`
     * folder, or a folder of them such as `sessions`), relative to the repository root, replayed under the rules each
     * names, with `replay.txt` written into each: the phone's balloons beside the replay's. Skipped without one. It never
     * fails on a difference: a round recorded by an older build ran older rules (the climb from two beats, before the
     * child's first test), and its replay is today's game.
     */
    @Test
    fun `replays the hold rounds named by fa session`() {
        val path = System.getProperty("fa.session").orEmpty()
        assumeTrue("no -Psession=<folder> given", path.isNotBlank())
        val named = File(path)
        val rounds = if (HoldSession.isHold(named)) listOf(named) else named.listFiles().orEmpty().filter { HoldSession.isHold(it) }.sorted()
        assumeTrue("no -hold folder at $path", rounds.isNotEmpty())
        for (dir in rounds) {
            val session = HoldSession.load(dir)
            val report = HoldReplay.report(session)
            File(dir, "replay.txt").writeText(report + "\n")
            println(report)
        }
    }

    @Test
    fun `a round recorded by an older build loads`() {
        // The child's first rounds (2026-11-28, before the final review's fixes): a stair, a climb's rules, no pushedMs,
        // a reopened line with no samples.
        val dir = File(folder.root, "2026-11-28_08-36-50-hold").apply { mkdirs() }
        val samples = FluteSound.render(FluteSound.timed(listOf(FluteSound.Played(67, 500, 2600)), totalMs = 4000, toneDb = -10.0))
        WavWriter(File(dir, FileSessionRecorder.AUDIO), FluteSound.RATE).use { it.write(samples, samples.size) }
        File(dir, FileSessionRecorder.LOG).writeText(
            """
            session.start at=2026-11-28T08:36:50+01:00 kind=hold notes="67" stair=2 seed=9 previous=none floor=none
            session.rules minBeats=2 maxBeats=4 roundLength=5
            session.reopened frame=40 rate=48000 source=MIC
            session.balloon frame=60 midi=67 beats=2 heldMs=2000.00 end=flown retry=false
            session.end frames=90 flights=67:2:first
            """.trimIndent() + "\n",
        )
        val session = HoldSession.load(dir)
        assertEquals(listOf(HoldSession.Balloon(67, 2, "flown", null)), session.balloons)
        assertEquals(listOf(Reopened(40, null)), session.reopened)
        assertTrue(HoldReplay.report(session).isNotBlank())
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
        val game = HoldGame(setOf(67), emptySet(), Random(9L), TWO, tracker)
        val recorder = FileSessionRecorder(folder.root, facts, FakeLogger())
        recorder.hold.start(setOf(67), game.rules, tracker.rules, tracker.floor, 9L, previous = null)
        fun hear(samples: FloatArray, frames: Int) {
            recorder.opened(rate, "MIC")
            recorder.samples(samples, samples.size)
            for (frame in ListenPath.frames(samples, rate).frames.take(frames)) {
                val state = game.onFrame(frame)
                recorder.hold.frame(frame, checkNotNull(game.result), tracker.sounding, tracker.floor, state)
            }
        }
        hear(first, frames = 40) // Pick opened 1.7 s in, the note still sounding, its last hops never heard
        // The microphone closed under the growing balloon, which waits again (`HoldGame.stopped`, since 2026-12-22: it
        // dropped as "short" on the second opening's first frames), as the view model tells the game.
        game.stopped()
        hear(second, frames = Int.MAX_VALUE)
        recorder.hold.end(game.state)
        val session = HoldSession.load(File(folder.root, "sessions").listFiles()!!.single())
        assertEquals(listOf("flown"), session.balloons.map { it.end })
        assertEquals(session.balloons, HoldReplay.replay(session))
    }

    private companion object {
        /** Balloons of two beats: these rounds are about the recording, and two beats are quicker to synthesize. */
        val TWO = HoldRules(beats = 2)
    }
}
