// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.debug.session

import hr.bertlab.fluteassistant.audio.tuner.AudioRecordTunerEngine
import hr.bertlab.fluteassistant.domain.flute.BeatRun
import hr.bertlab.fluteassistant.domain.perform.Holds
import hr.bertlab.fluteassistant.domain.perform.Pulse
import hr.bertlab.fluteassistant.domain.perform.Timetable
import hr.bertlab.fluteassistant.domain.score.Articulation
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.Marks
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.s
import hr.bertlab.fluteassistant.fakes.FakeLogger
import hr.bertlab.fluteassistant.ui.flute.FluteSound
import hr.bertlab.fluteassistant.ui.flute.ListenPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.math.abs

/** [BeatReplay]: a beat run kept by the debug build's recorder hears the same on the laptop ([BeatSession]). */
class BeatReplayTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val facts = FileSessionRecorder.Facts(app = "1.0.2", code = 1, device = "Google Pixel 7", sdk = 34)
    private val rate = FluteSound.RATE
    private val tune = listOf(n(60, 4), n(62, 4), n(64, 4), n(65, 4))
    private val pulse = Pulse(80)

    private fun sessions() = File(folder.root, "sessions").listFiles().orEmpty().sortedBy { it.name }

    /**
     * Quarters c d e f at 80 on the beat as the child hears it, the tick heard [latencyMs] after it is due at four times
     * the flute's level: recorded through the recorder as the app records a run (the engine's samples hop by hop, each
     * click told before its frame with the clocks' time, the timing once the count-in is over).
     */
    private fun record(latencyMs: Double = 120.0, tickLagMs: Double? = null) = record(tune, latencyMs, tickLagMs) { i -> i.toDouble() to 0.85 }

    /**
     * [tune] played as the child hears it, the tick heard [latencyMs] after it is due: its note k from [played]'s first
     * clicks into the tune for its second clicks (the notes of [tune] in order, each a [Sounding]). With [holds] the run's
     * tick waits through the tune's fermatas, as Your turn's does since 2026-12-10, and the places are on that time.
     */
    private fun record(
        tune: List<LineItem>,
        latencyMs: Double,
        tickLagMs: Double? = null,
        holds: Boolean = false,
        played: (Int) -> Pair<Double, Double>,
    ) {
        val timetable = Timetable.of(tune, pulse, Duration.ZERO, if (holds) Holds.of(tune, pulse.timeSignature) else emptyList())
        val dueMs = { k: Int -> timetable.msAt((k - timetable.countIn).toDouble()) }
        val notes = tune.mapIndexed { i, item ->
            val (from, clicks) = played(i)
            FluteSound.Played((item as Sounding).midi, (timetable.msAt(from) + latencyMs).toInt(), (clicks * pulse.clickMs).toInt())
        }
        val flute = FluteSound.render(FluteSound.timed(notes, (timetable.msAt(8.0) + latencyMs).toInt()))
        val level = flute.map { abs(it) }.sorted()[(flute.size * 0.99).toInt()]
        val samples = FluteSound.withTicks(flute, pulse, latencyMs, level, dueMs)
        val setup = BeatRun.Setup(tune, timetable, tickLagMs = tickLagMs)
        val recorder = FileSessionRecorder(folder.root, facts, FakeLogger())
        recorder.start(setup)
        recorder.opened(rate, "MIC")
        val steps = mutableListOf<BeatRun.Step>()
        val run = ListenPath.runBeat(
            ListenPath.framesWithClicks(samples, rate), setup, clockMs = { dueMs(it) + latencyMs }, steps = steps, recorder = recorder,
        )
        // The engine's samples, the hops the run heard.
        val hop = AudioRecordTunerEngine.HOP_SIZE
        for (i in steps.indices) recorder.samples(samples.copyOfRange(i * hop, (i + 1) * hop), hop)
        recorder.end(run.marks)
    }

    @Test
    fun `a recorded beat run replays to the same rows and marks`() {
        record()
        val dir = sessions().single()
        assertTrue(BeatSession.isBeat(dir))
        val report = BeatReplay.report(BeatSession.load(dir))
        assertTrue(report, report.lines().any { it.startsWith("diff: none") })
        assertTrue(report, report.contains("marks=0:FIRST_TRY,1:FIRST_TRY,2:FIRST_TRY,3:FIRST_TRY"))
    }

    // A marked tune's session (since 2026-12-09, plan Task 9) keeps the marks that change the judging, so its replay judges
    // alike: c, a staccato half, played as a short quarter, is no ⏳; d, a fermata held two beats, no ✋; e after it, a beat
    // late, no ➡️. Unmarked, the same playing earns all three.
    @Test
    fun `a marked session replays its marks`() {
        val marked = listOf(
            n(60, 8).copy(marks = Marks(setOf(Articulation.STACCATO))),
            n(62, 4).copy(marks = Marks(fermata = true)),
            n(64, 4),
            n(65, 4),
        )
        val played = listOf(0.0 to 0.8, 2.0 to 2.0, 4.0 to 0.85, 5.0 to 0.85)
        record(marked, latencyMs = 120.0) { played[it] }
        val dir = sessions().single()
        val session = BeatSession.load(dir)
        assertEquals(marked.map { it.marks }, session.setup.tune.map { it.marks })
        val report = BeatReplay.report(session)
        assertTrue(report, report.lines().any { it.startsWith("diff: none") })
        assertTrue(report, report.contains("marks=0:FIRST_TRY,1:FIRST_TRY,2:FIRST_TRY,3:LATE"))

        dir.deleteRecursively()
        record(marked.map { (it as Sounding).copy(marks = Marks.NONE) }, latencyMs = 120.0) { played[it] }
        val plain = BeatReplay.report(BeatSession.load(sessions().single()))
        assertTrue(plain, plain.contains("marks=0:SHORT,1:LONG,2:LATE,3:LATE"))
    }

    // A run whose tick waited at its fermatas (since 2026-12-10, plan Task 11) says so on its pulse line, and its replay
    // waits through the same holds: d, a fermata held through its hold, and e and f on the tick that came back after it,
    // replay to the same rows and the same stars.
    @Test
    fun `a session whose tick waited replays through the holds`() {
        val held = listOf(n(60, 4), n(62, 4).copy(marks = Marks(fermata = true)), n(64, 4), n(65, 4))
        // In written clicks, laid on the waited time: d (a quarter, its hold a quarter) sounds through its hold, nearly two
        // clicks, and e begins when the tick comes back, three clicks after c.
        val played = listOf(0.0 to 0.85, 1.0 to 1.85, 2.0 to 0.85, 3.0 to 0.85)
        record(held, latencyMs = 120.0, holds = true) { played[it] }
        val dir = sessions().single()
        val session = BeatSession.load(dir)
        assertEquals(1, session.setup.timetable.holds.size)
        val report = BeatReplay.report(session)
        assertTrue(report, report.lines().any { it.startsWith("diff: none") })
        assertTrue(report, report.contains("marks=0:FIRST_TRY,1:FIRST_TRY,2:FIRST_TRY,3:FIRST_TRY"))
    }

    // What an earlier run measured of the tick's lateness is part of what a run ran under (2026-12-02): a session writes
    // it down and a replay starts from it, as the phone did.
    @Test
    fun `a session says what its run was told of the tick's lateness, and a replay starts from it`() {
        record(tickLagMs = 69.3)
        val dir = sessions().single()
        val start = File(dir, FileSessionRecorder.LOG).readLines().first { it.startsWith("session.start") }
        assertTrue(start, start.endsWith(" tickLag=69.30"))
        assertEquals(69.3, BeatSession.load(dir).setup.tickLagMs!!, 0.01)
        val report = BeatReplay.report(BeatSession.load(dir))
        assertTrue(report, report.lines().any { it.startsWith("diff: none") })
    }

    @Test
    fun `a session whose run was told nothing of it says none`() {
        record()
        val dir = sessions().single()
        assertTrue(File(dir, FileSessionRecorder.LOG).readLines().first { it.startsWith("session.start") }.endsWith(" tickLag=none"))
        assertEquals(null, BeatSession.load(dir).setup.tickLagMs)
    }

    /**
     * A folder the old run wrote (until 2026-11-27; its recorder went in Task 12): not a beat session, and read by [Session]
     * for its tune, floor and pickup, as `TickTargetTest` reads it, its lengths as holds' names before 2026-11-26.
     */
    @Test
    fun `a session of the old run is not a beat session, and only the old reader takes it`() {
        val old = folder.newFolder("2026-11-05_17-01-39")
        File(old, FileSessionRecorder.LOG).writeText(
            "session.start at=2026-11-05T17:01:39+01:00 app=1.0.2 code=1 floor=0.2000\n" +
                "session.pulse bpm=60 time=4/4 start=12\n" +
                "session.tune index=0 note=71 length=QUARTER\n" +
                "session.tune index=1 rest=4\n" +
                "session.end frames=0 marks=0:FIRST_TRY\n",
        )
        WavWriter(File(old, FileSessionRecorder.AUDIO), rate).close()
        assertFalse(BeatSession.isBeat(old))
        val session = Session.load(old)
        assertEquals(listOf(n(71, 4), s(4)), session.tune)
        assertEquals(0.2f, session.floor)
        assertEquals(Duration(12), session.startAt)
        record()
        val beat = sessions().single()
        assertTrue(BeatSession.isBeat(beat))
        assertTrue("a beat folder is BeatSession's", runCatching { Session.load(beat) }.isFailure)
    }
}
