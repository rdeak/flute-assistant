// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.debug.session

import hr.bertlab.fluteassistant.audio.metronome.ClickSynth
import hr.bertlab.fluteassistant.audio.metronome.ClickVariant
import hr.bertlab.fluteassistant.audio.tuner.AudioRecordTunerEngine
import hr.bertlab.fluteassistant.domain.flute.BeatRun
import hr.bertlab.fluteassistant.domain.perform.Pulse
import hr.bertlab.fluteassistant.domain.perform.Timetable
import hr.bertlab.fluteassistant.domain.score.Duration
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
    private fun record(latencyMs: Double = 120.0) {
        val timetable = Timetable.of(tune, pulse)
        val notes = tune.mapIndexed { i, item ->
            FluteSound.Played(item.midi, (timetable.msAt(i.toDouble()) + latencyMs).toInt(), (0.85 * pulse.clickMs).toInt())
        }
        val flute = FluteSound.render(FluteSound.timed(notes, (timetable.msAt(8.0) + latencyMs).toInt()))
        val level = flute.map { abs(it) }.sorted()[(flute.size * 0.99).toInt()]
        val samples = flute.copyOf()
        var k = 0
        while (true) {
            val at = ((k * pulse.clickMs + latencyMs) * rate / 1000).toInt()
            if (at >= samples.size) break
            val click = ClickSynth.render(if (k % 4 == 0) ClickVariant.ACCENT else ClickVariant.BEAT, rate)
            for (i in click.indices) if (at + i < samples.size) samples[at + i] += click[i] * 4 * level / 0.9f
            k++
        }
        val setup = BeatRun.Setup(tune, timetable)
        val recorder = FileSessionRecorder(folder.root, facts, FakeLogger())
        recorder.start(setup)
        recorder.opened(rate, "MIC")
        val run = BeatRun(setup)
        val hop = AudioRecordTunerEngine.HOP_SIZE
        var nowMs = 0.0
        var click = 0
        var timed = false
        for ((i, frame) in ListenPath.framesWithClicks(samples, rate).frames.withIndex()) {
            recorder.samples(samples.copyOfRange(i * hop, (i + 1) * hop), hop)
            nowMs += frame.hopMs
            while (click * pulse.clickMs < nowMs) {
                val clockMs = click * pulse.clickMs + latencyMs
                run.onClick(click, clockMs)
                recorder.click(click, clockMs)
                click++
            }
            val step = run.onFrame(frame)
            recorder.frame(step.row)
            if (!timed && !step.listening.countIn) {
                recorder.timing(run.timing)
                timed = true
            }
            if (run.isOver) break
        }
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
