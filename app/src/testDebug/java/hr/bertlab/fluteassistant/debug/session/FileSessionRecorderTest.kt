// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.debug.session

import hr.bertlab.fluteassistant.core.log.LogLine
import hr.bertlab.fluteassistant.core.log.LogTags
import hr.bertlab.fluteassistant.domain.edit.HoldLength.HALF
import hr.bertlab.fluteassistant.domain.edit.HoldLength.QUARTER
import hr.bertlab.fluteassistant.domain.flute.BeatFrame
import hr.bertlab.fluteassistant.domain.flute.BeatRun
import hr.bertlab.fluteassistant.domain.flute.MarkChange
import hr.bertlab.fluteassistant.domain.flute.StepMark
import hr.bertlab.fluteassistant.domain.listen.FrameDecision
import hr.bertlab.fluteassistant.domain.listen.Hearing
import hr.bertlab.fluteassistant.domain.listen.NoteOnsetTracker
import hr.bertlab.fluteassistant.domain.listen.PitchFrame
import hr.bertlab.fluteassistant.domain.listen.TunerAdvice
import hr.bertlab.fluteassistant.domain.notes.Flight
import hr.bertlab.fluteassistant.domain.notes.HoldLine
import hr.bertlab.fluteassistant.domain.notes.HoldPhase
import hr.bertlab.fluteassistant.domain.notes.HoldRules
import hr.bertlab.fluteassistant.domain.notes.HoldState
import hr.bertlab.fluteassistant.domain.perform.Pulse
import hr.bertlab.fluteassistant.domain.perform.Timetable
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.note
import hr.bertlab.fluteassistant.domain.score.rest
import hr.bertlab.fluteassistant.fakes.FakeLogger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * [FileSessionRecorder]: the folder, the header, the frame table, the audio and the teed log of a run on the beat (the
 * only run since Task 12 of 2026-11-27, when the old run's start and frame table went).
 */
class FileSessionRecorderTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val logger = FakeLogger()
    private val facts = FileSessionRecorder.Facts(app = "1.0.2", code = 1, device = "Google Pixel 7", sdk = 34)
    private var now = 1_762_366_330_000L // 2025-11-05 18:32:10 UTC, give or take the zone
    private val tune = listOf(note(71, QUARTER), rest(HALF), Breath, note(72, QUARTER))
    private val pulse = Pulse(90)

    /** A run over [tune] at [pulse], the rules at their defaults. */
    private val setup = BeatRun.Setup(tune, Timetable.of(tune, pulse))

    private fun recorder(root: File = folder.root) = FileSessionRecorder(root, facts, logger) { now }

    private fun frame(
        f: Double? = 493.883, p: Double = 0.9123, level: Float = 0.41234f, minLevel: Float = 0.3f, clickAtMs: Double? = null,
        decision: FrameDecision = FrameDecision.SHOWN, sounding: Int? = 71, onset: NoteOnsetTracker.Onset? = NoteOnsetTracker.Onset(71, fresh = true),
        floor: Float? = null, slot: Int? = 0, heardNow: Int? = null, advice: TunerAdvice = TunerAdvice.NONE, hearing: Hearing = Hearing.CLEAR,
        given: List<MarkChange> = emptyList(),
    ) = BeatFrame(PitchFrame(f, p, level, minLevel, clickAtMs = clickAtMs), decision, sounding, onset, floor, slot, heardNow, advice, hearing, given)

    private fun sessions(root: File = folder.root) = File(root, "sessions").listFiles().orEmpty().sortedBy { it.name }

    private fun lines(dir: File) = File(dir, "session.log").readLines()

    @Test
    fun `a run makes a folder with the three files and says where`() {
        val r = recorder()
        r.start(setup)
        r.opened(48_000, "MIC")
        r.frame(frame())
        r.end(mapOf(0 to StepMark.FIRST_TRY))
        val dir = sessions().single()
        assertTrue(dir.name, Regex("""\d{4}-\d{2}-\d{2}_\d{2}-\d{2}-\d{2}""").matches(dir.name))
        assertEquals(setOf("audio.wav", "frames.csv", "session.log"), dir.list()!!.toSet())
        val open = logger.events("session.open").single()
        assertEquals(LogTags.FLUTE, open.tag)
        assertEquals(dir.path, open["path"])
    }

    @Test
    fun `the rules written down are the ones the run was given`() {
        val r = recorder()
        val moved = setup.copy(
            rules = NoteOnsetTracker.Rules(minLevel = 0.3f, stepFromSounding = false),
            run = BeatRun.Rules(lengthSlack = 1.0, onsetLagMs = 0.0),
        )
        r.start(moved)
        r.end(emptyMap())
        val rules = lines(sessions().single())[1].removePrefix("session.rules ").split(' ').associate { it.substringBefore('=') to it.substringAfter('=') }
        assertEquals("0.3", rules["minLevel"])
        assertEquals("0", rules["stepFromSounding"])
        assertEquals("1.0", rules["lengthSlack"])
        assertEquals("0.0", rules["onsetLagMs"])
        assertEquals("a rule not moved keeps its default", "25.0", rules["tuneCents"])
    }

    @Test
    fun `the header names the facts, the rules, the pulse and every tune item`() {
        val r = recorder()
        r.start(setup.copy(floor = 0.2345f))
        r.opened(48_000, "UNPROCESSED")
        r.end(emptyMap())
        val lines = lines(sessions().single())
        val start = lines[0]
        assertTrue(start, start.startsWith("session.start at=") && start.endsWith(" app=1.0.2 code=1 device=\"Google Pixel 7\" sdk=34 floor=0.2345 run=beat tick=true tickLag=none"))
        // ISO 8601 with the phone's offset; at +00:00 (a CI runner, a phone in Lisbon) SimpleDateFormat writes Z.
        assertTrue(start, Regex("""session\.start at=\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(Z|[+-]\d{2}:\d{2}) .*""").matches(start))
        val rules = lines[1].removePrefix("session.rules ").split(' ').associate { it.substringBefore('=') to it.substringAfter('=') }
        assertEquals(NoteOnsetTracker.Rules().fields().size + BeatRun.Rules().fields().size, rules.size)
        assertEquals("1", rules["stepFromSounding"])
        assertEquals("0.85", rules["gate"])
        assertEquals("0.002", rules["floorRise"])
        assertEquals("0.12", rules["stopDrop"])
        assertEquals("1.5", rules["lengthSlack"])
        assertEquals("1.5", rules["longSlack"])
        assertEquals("3000.0", rules["maxNeedMs"])
        assertEquals("75.0", rules["highCents"])
        assertEquals("25.0", rules["tuneCents"])
        assertEquals("3", rules["tuneFrames"])
        assertEquals("0.25", rules["slurStopDrop"])
        assertEquals("35", rules["finishFrames"])
        assertNull("the old run's rules went with it in Task 12", rules["shortMovesOn"])
        assertEquals("session.pulse bpm=90 time=4/4 countIn=4", lines[2])
        assertEquals("session.tune index=0 note=71 sixteenths=4", lines[3])
        assertEquals("session.tune index=1 rest=8", lines[4])
        assertEquals("session.tune index=2 breath=true", lines[5])
        assertEquals("session.tune index=3 note=72 sixteenths=4", lines[6])
        assertEquals("session.audio rate=48000 source=UNPROCESSED window=4096 hop=2048", lines[7])
    }

    @Test
    fun `the pulse line names the start only when there is a pickup`() {
        val r = recorder()
        r.start(setup.copy(timetable = Timetable.of(tune, pulse, Duration(14))))
        r.opened(48_000, "UNPROCESSED")
        r.end(emptyMap())
        val (_, pulseLine) = LogLine.parse(lines(sessions().single())[2])
        assertEquals("14", pulseLine["start"])
    }

    @Test
    fun `a frame is one csv row at the stated precision`() {
        val r = recorder()
        r.start(setup)
        r.opened(48_000, "MIC")
        r.frame(frame(clickAtMs = 12.5, heardNow = 71, advice = TunerAdvice.SOONER))
        r.frame(
            frame(
                f = null, p = 0.0, level = 0.05f, minLevel = 0.04f, decision = FrameDecision.SILENT, sounding = null, onset = null,
                floor = 0.05f, slot = null, advice = TunerAdvice.COME_CLOSER, hearing = Hearing.QUIET_UNCLEAR,
            ),
        )
        r.end(emptyMap())
        val csv = File(sessions().single(), "frames.csv").readLines()
        assertEquals("frame,ms,f,p,level,minLevel,click,decision,sounding,onset,slot,heardNow,advice,hearing,floor,given", csv[0])
        assertEquals("1,42.67,493.88,0.912,0.4123,0.3000,12.50,SHOWN,71,fresh,0,71,SOONER,CLEAR,,", csv[1])
        assertEquals("2,85.33,,0.000,0.0500,0.0400,,SILENT,,,,,COME_CLOSER,QUIET_UNCLEAR,0.0500,", csv[2])
        assertEquals(3, csv.size)
    }

    @Test
    fun `a step onset and a fresh one are spelled out`() {
        val r = recorder()
        r.start(setup)
        r.opened(48_000, "MIC")
        r.frame(frame(onset = NoteOnsetTracker.Onset(72, fresh = false)))
        r.frame(frame(onset = NoteOnsetTracker.Onset(72, fresh = true)))
        r.end(emptyMap())
        val csv = File(sessions().single(), "frames.csv").readLines()
        val onset = csv.first().split(',').indexOf("onset")
        assertEquals(listOf("step", "fresh"), csv.drop(1).map { it.split(',')[onset] })
    }

    @Test
    fun `ms follows the opened rate`() {
        val r = recorder()
        r.start(setup)
        r.opened(44_100, "MIC")
        r.frame(frame())
        r.end(emptyMap())
        assertEquals("46.44", File(sessions().single(), "frames.csv").readLines()[1].split(',')[1])
        assertEquals(44_100, WavFile.read(File(sessions().single(), "audio.wav")).sampleRate)
    }

    @Test
    fun `audio is written only between start and end`() {
        val r = recorder()
        r.samples(floatArrayOf(9f, 9f), 2) // nothing open: ignored
        r.start(setup)
        r.opened(48_000, "MIC")
        r.samples(floatArrayOf(0.1f, 0.2f, 0.3f), 3)
        r.end(emptyMap())
        r.samples(floatArrayOf(9f, 9f), 2)
        r.closed()
        val audio = WavFile.read(File(sessions().single(), "audio.wav"))
        assertEquals(listOf(0.1f, 0.2f, 0.3f), audio.samples.toList())
        assertEquals(48_000, audio.sampleRate)
    }

    @Test
    fun `a teed line carries the frame count, its tag and level, and the audio line the microphone`() {
        val r = recorder()
        r.line(LogTags.FLUTE, 'd', "flute.idle") // nothing open: dropped
        r.start(setup)
        r.line(LogTags.FLUTE, 'd', "flute.listen notes=2")
        r.opened(48_000, "MIC")
        r.frame(frame())
        r.frame(frame())
        r.line(LogTags.FLUTE, 'd', "flute.given index=0 mark=first_try heard=71")
        r.line(LogTags.TUNER, 'i', "mic.close")
        r.end(emptyMap())
        val lines = lines(sessions().single())
        assertEquals("flute.listen frame=0 tag=FA.Flute level=d notes=2", lines[7])
        assertEquals("session.audio rate=48000 source=MIC window=4096 hop=2048", lines[8])
        assertEquals("flute.given frame=2 tag=FA.Flute level=d index=0 mark=first_try heard=71", lines[9])
        assertEquals("mic.close frame=2 tag=FA.Tuner level=i", lines[10])
        assertFalse(lines.any { it.startsWith("flute.idle") })
    }

    @Test
    fun `a microphone opened again inside one run keeps the first one's audio and says so`() {
        val r = recorder()
        r.start(setup)
        r.opened(48_000, "MIC")
        r.samples(floatArrayOf(0.1f), 1)
        r.frame(frame())
        r.opened(44_100, "UNPROCESSED")
        r.samples(floatArrayOf(0.2f, 0.3f), 2)
        r.end(emptyMap())
        val dir = sessions().single()
        val audio = WavFile.read(File(dir, "audio.wav"))
        assertEquals(listOf(0.1f, 0.2f, 0.3f), audio.samples.toList())
        assertEquals(48_000, audio.sampleRate)
        val lines = lines(dir)
        assertEquals(1, lines.count { it.startsWith("session.audio ") })
        assertEquals("session.reopened frame=1 samples=1 rate=44100 source=UNPROCESSED", lines[lines.size - 2])
    }

    @Test
    fun `the files are closed even when the end line cannot be written`() {
        // Stands in for a disk that fills at the very end: the marks cannot be spelled, so the end
        // line fails, and the audio's header must still be patched (a leaked writer never patches it).
        val poison = object : Map<Int, StepMark> by emptyMap() {
            override val entries: Set<Map.Entry<Int, StepMark>> get() = throw IllegalStateException("no marks")
        }
        val r = recorder()
        r.start(setup)
        r.opened(48_000, "MIC")
        r.samples(FloatArray(2048), 2048)
        r.frame(frame())
        r.end(poison)
        val dir = sessions().single()
        assertEquals("no marks", logger.events("session.error").single()["message"])
        val header = File(dir, "audio.wav").readBytes()
        val dataBytes = (header[40].toInt() and 0xff) or ((header[41].toInt() and 0xff) shl 8) or ((header[42].toInt() and 0xff) shl 16) or ((header[43].toInt() and 0xff) shl 24)
        assertEquals("the data size the closed writer patched in", 2048 * 4, dataBytes)
        now += 1_000
        r.start(setup) // the failed run is over: a new one gets its own folder
        r.end(emptyMap())
        assertEquals(2, sessions().size)
    }

    @Test
    fun `the end line has the marks and the wav its length`() {
        val r = recorder()
        r.start(setup)
        r.opened(48_000, "MIC")
        r.samples(FloatArray(2048), 2048)
        r.frame(frame())
        r.samples(FloatArray(2048), 2048)
        r.frame(frame())
        r.end(mapOf(0 to StepMark.FIRST_TRY, 3 to StepMark.RETRY))
        val dir = sessions().single()
        assertEquals("session.end frames=2 marks=0:FIRST_TRY,3:RETRY", lines(dir).last())
        assertEquals(4096, WavFile.read(File(dir, "audio.wav")).samples.size)
    }

    @Test
    fun `a run with no microphone still closes cleanly`() {
        val r = recorder()
        r.start(setup)
        r.end(emptyMap())
        val dir = sessions().single()
        val audio = WavFile.read(File(dir, "audio.wav"))
        assertEquals(0, audio.samples.size)
        assertEquals(48_000, audio.sampleRate)
        assertEquals("session.end frames=0 marks=", lines(dir).last())
        assertEquals(1, File(dir, "frames.csv").readLines().size)
    }

    @Test
    fun `the newest twenty sessions are kept`() {
        val r = recorder()
        val made = mutableListOf<String>()
        repeat(FileSessionRecorder.KEEP + 1) {
            r.start(setup)
            r.end(emptyMap())
            made += sessions().last().name
            now += 1_000
        }
        assertEquals("the oldest run's folder is gone, the newest twenty stand", made.drop(1), sessions().map { it.name })
        now -= 1_000L * (FileSessionRecorder.KEEP + 1)
        r.start(setup) // a start at the oldest time again: its folder was deleted, so this makes it anew, not a `_2`
        r.end(emptyMap())
        assertEquals(listOf(made[0]) + made.drop(2), sessions().map { it.name })
    }

    @Test
    fun `two runs in one second get their own folders`() {
        val r = recorder()
        repeat(2) {
            r.start(setup)
            r.end(emptyMap())
        }
        val names = sessions().map { it.name }
        assertEquals(2, names.size)
        assertEquals(names[0] + "_2", names[1])
    }

    @Test
    fun `a root that cannot be written drops the session without throwing`() {
        val file = folder.newFile("not-a-folder")
        val r = recorder(root = file)
        r.start(setup)
        r.opened(48_000, "MIC")
        r.samples(FloatArray(10), 10)
        r.frame(frame())
        r.line(LogTags.FLUTE, 'd', "flute.given")
        r.end(emptyMap())
        assertEquals(1, logger.events("session.error").size)
        assertTrue(logger.events("session.open").isEmpty())
        assertTrue(file.isFile)
    }

    @Test
    fun `a failure of any kind inside the recorder is logged once and never thrown`() {
        // The recorder must never disturb the run on a child's phone: a bug in it is a log line, not a crash.
        val r = FileSessionRecorder(folder.root, facts, logger) { throw IllegalStateException("no clock") }
        r.start(setup)
        r.opened(48_000, "MIC")
        r.frame(frame())
        r.end(emptyMap())
        assertEquals(1, logger.events("session.error").size)
        assertEquals("no clock", logger.events("session.error").single()["message"])
        assertTrue(sessions().isEmpty())
    }

    @Test
    fun `a start while a run is open closes the one before`() {
        val r = recorder()
        r.start(setup)
        r.frame(frame())
        now += 1_000
        r.start(setup)
        r.end(emptyMap())
        val dirs = sessions()
        assertEquals(2, dirs.size)
        assertEquals("session.end frames=1 marks=", lines(dirs[0]).last())
        assertEquals("session.end frames=0 marks=", lines(dirs[1]).last())
    }

    @Test
    fun `what was given on a frame is the last cell of its row`() {
        val r = recorder()
        r.start(setup)
        r.frame(frame())
        r.frame(frame(given = listOf(MarkChange(0, StepMark.LONG))))
        r.end(emptyMap())
        val rows = File(sessions().single(), "frames.csv").readLines()
        assertTrue(rows[0], rows[0].endsWith(",given"))
        assertTrue(rows[1], rows[1].endsWith(","))
        assertTrue(rows[2], rows[2].endsWith(",0:LONG"))
    }

    // ---- A beat run (Listen to me on the beat, since 2026-11-27) ----

    private val beatSetup = BeatRun.Setup(
        tune, Timetable.of(tune, pulse), floor = 0.0123f, run = BeatRun.Rules(onTimeMinMs = 100.0), tickHeard = false,
    )

    private fun beatFrame(given: List<MarkChange> = emptyList()) = frame(clickAtMs = 12.5, heardNow = 71, advice = TunerAdvice.SOONER, given = given)

    @Test
    fun `a beat run's header says run beat, its rules, its count-in`() {
        val r = recorder()
        r.start(beatSetup)
        r.end(emptyMap())
        val log = lines(sessions().single())
        val (_, start) = LogLine.parse(log.first { it.startsWith("session.start") })
        assertEquals("beat", start["run"])
        assertEquals("false", start["tick"])
        val (_, rules) = LogLine.parse(log.first { it.startsWith("session.rules") })
        assertEquals("100.0", rules["onTimeMinMs"])
        assertEquals(NoteOnsetTracker.Rules().fields().toMap() + BeatRun.Rules(onTimeMinMs = 100.0).fields().toMap(), rules)
        val (_, pulseLine) = LogLine.parse(log.first { it.startsWith("session.pulse") })
        assertEquals(mapOf("bpm" to "90", "time" to "4/4", "countIn" to "4"), pulseLine)
        assertEquals(4, log.count { it.startsWith("session.tune") })
        assertEquals(FileSessionRecorder.BEAT_HEADER, File(sessions().single(), "frames.csv").readLines().first())
    }

    @Test
    fun `a click is written with the rows before it`() {
        val r = recorder()
        r.start(beatSetup)
        repeat(97) { r.frame(beatFrame()) }
        r.click(4, 4180.5)
        r.end(emptyMap())
        assertTrue(lines(sessions().single()).contains("session.click click=4 clock=4180.50 frame=97"))
    }

    @Test
    fun `a click the clocks could not time says none`() {
        val r = recorder()
        r.start(beatSetup)
        r.click(0, null)
        r.timing(BeatRun.Timing.NONE, null)
        r.end(emptyMap())
        val log = lines(sessions().single())
        assertTrue(log.contains("session.click click=0 clock=none frame=0"))
        assertTrue(log.contains("session.timing source=none lag=none"))
    }

    @Test
    fun `a row keeps what was given on it`() {
        val r = recorder()
        r.start(beatSetup)
        r.frame(beatFrame(given = listOf(MarkChange(1, StepMark.LATE), MarkChange(0, StepMark.LONG))))
        r.end(emptyMap())
        val csv = File(sessions().single(), "frames.csv").readLines()
        val columns = csv.first().split(',')
        val row = csv[1].split(',')
        assertEquals("1:LATE;0:LONG", row[columns.indexOf("given")])
        assertEquals("12.50", row[columns.indexOf("click")])
        assertEquals("SOONER", row[columns.indexOf("advice")])
    }

    // ---- Hold's rounds (2026-11-28): a folder of their own kind ----

    private val holdRules = HoldRules()
    private val trackerRules = NoteOnsetTracker.Rules()

    /** A balloon of G4 asking two beats, in [phase], [heldMs] grown. */
    private fun balloon(phase: HoldPhase = HoldPhase.WAITING, heldMs: Double = 0.0, line: HoldLine = HoldLine.PLAY, flights: List<Flight> = emptyList()) =
        HoldState(midi = 67, beats = 2, fullMs = 2000.0, phase = phase, heldMs = heldMs, line = line, flights = flights)

    private fun holdFrame(f: Double? = 392.0) = PitchFrame(f, 0.97, 0.75f)

    private fun startHold(r: FileSessionRecorder) = r.start(setOf(67, 60), holdRules, trackerRules, 0.25f, seed = 7L, previous = 64)

    @Test
    fun `a hold round is kept in a folder of its own kind`() {
        val r = recorder()
        startHold(r)
        val dir = sessions().single()
        assertTrue(dir.name, dir.name.endsWith("-hold"))
        val start = LogLine.parse(lines(dir).first { it.startsWith("session.start") }).second
        assertEquals("hold", start["kind"])
        assertEquals("60 67", start["notes"])
        assertNull("no climb since the child's first test: every balloon is a full bar", start["stair"])
        assertEquals("7", start["seed"])
        assertEquals("64", start["previous"])
        assertEquals("0.2500", start["floor"])
        val rules = LogLine.parse(lines(dir).first { it.startsWith("session.rules") }).second
        assertEquals("0.075", rules["pushLevel"])
        assertEquals("0.85", rules["gate"])
        assertEquals(FileSessionRecorder.HOLD_HEADER, File(dir, "frames.csv").readLines().first())
    }

    @Test
    fun `a hold round's frames and balloons are written`() {
        val r = recorder()
        startHold(r)
        r.opened(48_000, "MIC")
        val onset = NoteOnsetTracker.Result(FrameDecision.SHOWN, NoteOnsetTracker.Onset(67, fresh = true), lockHz = 392.0)
        val shown = NoteOnsetTracker.Result(FrameDecision.SHOWN, null)
        r.frame(holdFrame(), onset, 67, 0.25f, balloon(HoldPhase.GROWING, line = HoldLine.STEADY))
        r.frame(holdFrame(), shown, 67, 0.25f, balloon(HoldPhase.GROWING, heldMs = 1990.0, line = HoldLine.STEADY))
        val flown = balloon(HoldPhase.FLOWN, heldMs = 2000.0, line = HoldLine.DONE, flights = listOf(Flight(67, 2, true)))
        r.frame(holdFrame(), shown, 67, 0.25f, flown)
        r.end(flown)
        val dir = sessions().single()
        val rows = File(dir, "frames.csv").readLines()
        assertEquals(4, rows.size)
        assertEquals("1,42.67,392.00,0.970,0.7500,0.7500,SHOWN,67,fresh,67,2,GROWING,0.00,,STEADY,0,0.2500", rows[1])
        val balloon = LogLine.parse(lines(dir).single { it.startsWith("session.balloon") }).second
        assertEquals(
            mapOf("frame" to "3", "midi" to "67", "beats" to "2", "heldMs" to "2000.00", "end" to "flown", "retry" to "false", "pushedMs" to "0.00"),
            balloon,
        )
        assertEquals("session.end frames=3 flights=67:2:first", lines(dir).last())
    }

    @Test
    fun `twenty of each kind are kept`() {
        val r = recorder()
        repeat(3) {
            r.start(setup)
            r.end(emptyMap())
            now += 1_000
        }
        repeat(FileSessionRecorder.KEEP + 5) {
            startHold(r)
            r.end(balloon())
            now += 1_000
        }
        assertEquals(FileSessionRecorder.KEEP, sessions().count { it.name.endsWith("-hold") })
        assertEquals("the beat runs are untouched", 3, sessions().count { !it.name.endsWith("-hold") })
        repeat(FileSessionRecorder.KEEP + 5) {
            r.start(setup)
            r.end(emptyMap())
            now += 1_000
        }
        assertEquals(FileSessionRecorder.KEEP, sessions().count { !it.name.endsWith("-hold") })
        assertEquals("and the other way round", FileSessionRecorder.KEEP, sessions().count { it.name.endsWith("-hold") })
    }

    @Test
    fun `a hold round's failure is the notes tab's`() {
        val r = recorder(root = folder.newFile("not-a-folder"))
        startHold(r)
        assertEquals(LogTags.NOTES, logger.events("session.error").single().tag)
    }
}
