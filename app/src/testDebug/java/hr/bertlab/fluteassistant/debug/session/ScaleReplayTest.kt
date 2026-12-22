// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.debug.session

import hr.bertlab.fluteassistant.domain.listen.NoteOnsetTracker
import hr.bertlab.fluteassistant.domain.notes.ScaleFrames.G_MAJOR
import hr.bertlab.fluteassistant.domain.notes.ScaleGame
import hr.bertlab.fluteassistant.domain.scales.ScaleNotes
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.fakes.FakeLogger
import hr.bertlab.fluteassistant.ui.flute.FluteSound
import hr.bertlab.fluteassistant.ui.flute.ListenPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.math.PI
import kotlin.math.sin

/**
 * A scales round kept by the debug build (2026-12-03) replays on the laptop as the phone ran it: [ScaleReplay] frames the
 * round's audio the engine's way and runs the game under the rules, the scale and the room's floor the round's log keeps.
 */
class ScaleReplayTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val facts = FileSessionRecorder.Facts(app = "2.1.0", code = 1, device = "Samsung A55", sdk = 35)
    private val rate = FluteSound.RATE
    private val gNotes = ScaleNotes.of(G_MAJOR)

    /** [notes] as [FluteSound.line] takes them, each [ms] long. */
    private fun line(notes: List<Pitch>, ms: Int = 350) = notes.map { it.midi to ms }

    /** A round of G major recorded as the view model records it: its start, then the frames of each opening, then its end. */
    private inner class Round(
        floor: Float? = null,
        seed: Long? = 5L,
        val recorder: FileSessionRecorder = FileSessionRecorder(folder.root, facts, FakeLogger()),
    ) {
        val tracker = NoteOnsetTracker(ScaleGame.TRACKER_RULES, floor)
        val game = ScaleGame(gNotes, tracker = tracker)

        init {
            recorder.scales.start(G_MAJOR, game.rules, tracker.rules, tracker.floor, seed = seed, previous = null)
        }

        /** One opening of the microphone: [frames] of its [samples] heard; the view model calls nothing once the round is over. */
        fun hear(samples: FloatArray, frames: Int = Int.MAX_VALUE) {
            recorder.opened(rate, "MIC")
            recorder.samples(samples, samples.size)
            for (frame in ListenPath.frames(samples, rate).frames.take(frames)) {
                if (game.state.roundOver) break
                val state = game.onFrame(frame)
                recorder.scales.frame(frame, checkNotNull(game.result), tracker.sounding, tracker.floor, state)
            }
        }

        fun end(): ScaleSession {
            recorder.scales.end(game.state)
            return ScaleSession.load(File(folder.root, "sessions").listFiles()!!.single())
        }
    }

    /** G major with F5 held where C5 is wanted: neither the note before C5 nor the one after it, so one miss on C5. */
    private val withOneWrongNote = FluteSound.render(
        FluteSound.line(line(gNotes.take(3)) + (77 to 350) + line(gNotes.drop(3)), changeStopMs = 60),
    )

    /** Since 2026-12-22 a sticker's tap says the scale and nothing is drawn, so a round has no seed. */
    @Test
    fun `a round with no seed reads back and replays`() {
        val round = Round(seed = null)
        round.hear(withOneWrongNote)
        val session = round.end()
        assertNull(session.seed)
        assertNull(session.previous)
        assertEquals(G_MAJOR, session.scale)
        assertEquals(session.notes, ScaleReplay.replay(session))
    }

    @Test
    fun `a round written by the recorder replays to the same notes`() {
        val round = Round()
        round.hear(withOneWrongNote)
        val session = round.end()
        assertEquals(gNotes.size, session.notes.size)
        assertEquals("the wrong note held cost C5 its star", listOf(3), session.notes.filter { it.mark == "second" }.map { it.index })
        assertEquals(session.notes, ScaleReplay.replay(session))
        assertEquals(G_MAJOR, session.scale)
        assertNull(session.previous)
        assertNull("a round that began with no floor says none", session.floor)
        assertEquals(5L, session.seed)
        assertEquals(gNotes, session.pitches)
        assertTrue(ScaleReplay.report(session), ScaleReplay.report(session).startsWith("${session.dir.name}: ${gNotes.size} notes, 0 differ"))
    }

    @Test
    fun `a replay runs under the rules given`() {
        val round = Round()
        round.hear(withOneWrongNote)
        val session = round.end()
        assertEquals(1, ScaleReplay.replay(session).count { it.mark == "second" })
        val patient = ScaleReplay.replay(session, session.rules.copy(strayMs = 400.0))
        assertEquals("a stray that holds 350 ms is no wrong note when 400 is asked", gNotes.size, patient.size)
        assertTrue(patient.toString(), patient.all { it.mark == "first" })
        assertTrue(ScaleReplay.report(session, session.rules.copy(strayMs = 400.0)).contains("1 differ"))
    }

    /**
     * Pick opened mid-round closes the microphone and keeps the recording; the engine starts each opening on an empty
     * window and the round heard only the frames it processed: a replay frames each opening apart, as far as the round got.
     */
    @Test
    fun `a round heard over two openings of the microphone replays as it ran`() {
        val round = Round()
        // Pick opened 1.7 s in: the scale goes on in the audio, its later notes never heard.
        round.hear(FluteSound.render(FluteSound.line(line(gNotes.take(9)), changeStopMs = 60)), frames = 40)
        val reached = round.game.state.index
        assertTrue("some notes were played in the first opening: $reached", reached in 2 until gNotes.size - 3)
        round.hear(FluteSound.render(FluteSound.line(line(gNotes.drop(reached)), changeStopMs = 60)))
        val session = round.end()
        assertEquals(1, session.reopened.size)
        assertEquals(gNotes.size, session.notes.size)
        assertTrue(session.notes.toString(), session.notes.all { it.mark == "first" })
        assertEquals(session.notes, ScaleReplay.replay(session))
    }

    @Test
    fun `a replay starts from the floor the round began with`() {
        // A round after another's: the tracker still held the room's floor the one before learned.
        val round = Round(floor = 0.31f)
        round.hear(withOneWrongNote)
        val session = round.end()
        assertEquals(0.31f, session.floor)
        assertEquals(0.31f, ScaleReplay.tracker(session).floor)
        assertEquals(session.trackerRules, ScaleReplay.tracker(session).rules)
    }

    /**
     * Sine tones one straight after the other, the phase running on: [Tone] (Hz, milliseconds, amplitude). Amplitude 0.25 is
     * a level of 0.75 on the engine's 0..1 scale, 0.0224 a level of 0.40.
     */
    private data class Tone(val hz: Double, val ms: Int, val amplitude: Double)

    private fun sines(vararg tones: Tone): FloatArray {
        val out = ArrayList<Float>()
        var phase = 0.0
        for (tone in tones) repeat(tone.ms * rate / 1000) {
            out += (tone.amplitude * sin(phase)).toFloat()
            phase += 2 * PI * tone.hz / rate
        }
        return out.toFloatArray()
    }

    /**
     * G4 (the tonic) slurred to a D5 held where A4 is wanted, with a dip to a level of 0.40 inside the D5 (a gate blinking
     * on a soft stretch), then A4. A room floor of 0.4 taken from the round before makes the dip a gap, which ends the
     * D5 and lets it begin again as a second wrong note: A4 is then shown. With no floor the dip is only a tongue's stop, and
     * the D5 going on is the one miss: A4 is a second try.
     */
    private val dipInAWrongNote = sines(
        Tone(391.995, 600, 0.25), Tone(587.330, 500, 0.25), Tone(587.330, 213, 0.0224), Tone(587.330, 700, 0.25),
        Tone(0.0, 300, 0.0), Tone(440.0, 600, 0.25),
    )

    @Test
    fun `a replay under the floor the round began with hears what the phone heard`() {
        val loud = Round(floor = 0.4f)
        loud.hear(dipInAWrongNote)
        val withFloor = loud.end()
        assertEquals(listOf(0, 1), withFloor.notes.map { it.index })
        assertEquals("the floor made the dip a gap: two misses on A4, and it was shown", "shown", withFloor.notes[1].mark)
        assertEquals(withFloor.notes, ScaleReplay.replay(withFloor))
    }

    @Test
    fun `the same sound with no floor to begin with is a different round`() {
        val round = Round()
        round.hear(dipInAWrongNote)
        val without = round.end()
        assertEquals(listOf(0, 1), without.notes.map { it.index })
        assertEquals("with no floor the dip is a tongue's stop and the D5 goes on: one miss", "second", without.notes[1].mark)
        assertEquals(without.notes, ScaleReplay.replay(without))
    }

    @Test
    fun `a round whose microphone opened twice with nothing heard between replays as it ran`() {
        // Pick opened and closed at once: two reopened lines at the same row and the same sample.
        val round = Round()
        round.hear(FluteSound.render(FluteSound.line(line(gNotes.take(9)), changeStopMs = 60)), frames = 40)
        val reached = round.game.state.index
        round.recorder.opened(rate, "MIC")
        round.hear(FluteSound.render(FluteSound.line(line(gNotes.drop(reached)), changeStopMs = 60)))
        val session = round.end()
        assertEquals(2, session.reopened.size)
        assertEquals("the two lines are equal", session.reopened[0], session.reopened[1])
        assertEquals(gNotes.size, session.notes.size)
        assertEquals(session.notes, ScaleReplay.replay(session))
    }

    @Test
    fun `a round drawn with other notes than the scale spells now is told`() {
        val round = Round()
        round.hear(withOneWrongNote)
        val session = round.end()
        assertTrue("the notes of a scale as it is written today are no old rule", session.older.isEmpty())
        val log = File(session.dir, FileSessionRecorder.LOG)
        log.writeText(log.readText().replace(gNotes.joinToString(" ") { it.midi.toString() }, gNotes.drop(1).joinToString(" ") { it.midi.toString() }))
        val other = ScaleSession.load(session.dir)
        assertEquals(listOf("notes"), other.older)
        val report = ScaleReplay.report(other)
        assertTrue(report, report.contains("recorded with notes this build spells differently"))
        assertFalse("it is no rule", report.contains("rules this build no longer has"))
        // A rule the round ran under and this build lacks is still told as a rule.
        log.writeText(log.readText().replace("session.rules ", "session.rules oldRule=3 "))
        val both = ScaleReplay.report(ScaleSession.load(session.dir))
        assertTrue(both, both.contains("recorded under rules this build no longer has (oldRule)"))
    }

    @Test
    fun `a round's recording ends at its last note`() {
        // The audio goes on after the last note (the microphone closed a moment later), and the view model calls the
        // recorder with nothing more once the round is over: its last row is the one that credited the last note.
        val round = Round()
        round.hear(FluteSound.render(FluteSound.line(line(gNotes) + (77 to 350), changeStopMs = 60)))
        val session = round.end()
        assertEquals(session.notes.last().frame, session.frames)
        assertEquals(session.frames, File(session.dir, FileSessionRecorder.FRAMES).readLines().size - 1)
        assertEquals(session.notes, ScaleReplay.replay(session))
    }

    @Test
    fun `a scale folder is neither a beat run nor a hold round`() {
        val round = Round()
        round.hear(withOneWrongNote)
        val session = round.end()
        assertTrue(ScaleSession.isScale(session.dir))
        assertFalse(BeatSession.isBeat(session.dir))
        assertFalse(HoldSession.isHold(session.dir))
    }

    /**
     * A tool that happens to be a test, as `HoldReplayTest`'s is: the scales rounds named by `-Psession=` (one `-scale`
     * folder, or a folder of them such as `sessions`), relative to the repository root, replayed under the rules each
     * names, with `replay.txt` written into each: the phone's notes beside the replay's. Skipped without one. It never
     * fails on a difference: a round recorded by an older build ran older rules, and its replay is today's game.
     */
    @Test
    fun `replays the scale rounds named by fa session`() {
        val path = System.getProperty("fa.session").orEmpty()
        assumeTrue("no -Psession=<folder> given", path.isNotBlank())
        val named = File(path)
        val rounds = if (ScaleSession.isScale(named)) listOf(named) else named.listFiles().orEmpty().filter { ScaleSession.isScale(it) }.sorted()
        assumeTrue("no -scale folder at $path", rounds.isNotEmpty())
        for (dir in rounds) {
            val session = ScaleSession.load(dir)
            val report = ScaleReplay.report(session)
            File(dir, "replay.txt").writeText(report + "\n")
            println(report)
        }
    }
}
