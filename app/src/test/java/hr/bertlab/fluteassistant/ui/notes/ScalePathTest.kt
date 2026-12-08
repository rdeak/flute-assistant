// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import hr.bertlab.fluteassistant.domain.notes.ChromaticScale
import hr.bertlab.fluteassistant.domain.notes.ScaleFrames.G_MAJOR
import hr.bertlab.fluteassistant.domain.notes.ScaleFrames.game
import hr.bertlab.fluteassistant.domain.notes.ScaleGame
import hr.bertlab.fluteassistant.domain.notes.ScaleItem
import hr.bertlab.fluteassistant.domain.notes.ScaleMark
import hr.bertlab.fluteassistant.domain.notes.ScaleState
import hr.bertlab.fluteassistant.domain.notes.SeventhChord
import hr.bertlab.fluteassistant.domain.scales.Mode
import hr.bertlab.fluteassistant.domain.scales.Scale
import hr.bertlab.fluteassistant.domain.scales.ScaleNotes
import hr.bertlab.fluteassistant.domain.scales.Shape
import hr.bertlab.fluteassistant.domain.scales.Span
import hr.bertlab.fluteassistant.domain.score.Letter
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.ui.flute.FluteSound
import hr.bertlab.fluteassistant.ui.flute.ListenPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

/**
 * The scales game from sound (2026-12-03): a synthetic flute in a room ([FluteSound.line], [FluteSound.timed]), framed as
 * the engine frames it and run through the real detector ([ListenPath.frames]), heard by the [ScaleGame] the app runs,
 * with its own tracker ([ScaleGame.TRACKER_RULES]). G major from G4 over one octave, 350 ms a note, unless named otherwise.
 */
class ScalePathTest {

    private val rate = FluteSound.RATE
    private val gMajor = ScaleNotes.of(G_MAJOR)

    /** The state of [game] after hearing [samples] as the phone would. */
    private fun hear(game: ScaleGame, samples: FloatArray): ScaleState {
        ListenPath.frames(samples, rate).frames.forEach { game.onFrame(it) }
        return game.state
    }

    /** [notes] as [FluteSound.line] takes them, each [ms] long. */
    private fun line(notes: List<Pitch>, ms: Int = 350) = notes.map { it.midi to ms }

    /** Every note of [notes] played at the first try, in order, and the round over. */
    private fun assertAllFirst(notes: List<Pitch>, state: ScaleState) {
        assertEquals(state.played.toString(), notes, state.played.map { it.pitch })
        assertTrue(state.played.toString(), state.played.all { it.mark == ScaleMark.FIRST })
        assertEquals(0, state.missCount)
        assertTrue(state.roundOver)
    }

    @Test
    fun `tongued, all first tries`() {
        assertAllFirst(gMajor, hear(game(), FluteSound.render(FluteSound.line(line(gMajor), changeStopMs = 60))))
    }

    @Test
    fun `slurred, all first tries`() {
        assertAllFirst(gMajor, hear(game(), FluteSound.render(FluteSound.line(line(gMajor)))))
    }

    @Test
    fun `through a breath's dip on every change, all first tries`() {
        assertAllFirst(gMajor, hear(game(), FluteSound.render(FluteSound.line(line(gMajor), changeDipDb = 12.0))))
    }

    @Test
    fun `blown 40 cents sharp, all first tries`() {
        assertAllFirst(gMajor, hear(game(), FluteSound.render(FluteSound.line(line(gMajor), cents = 40.0))))
    }

    @Test
    fun `D major and F major slurred 40 cents flat, all first tries`() {
        // With the shared tracker's five-frame median both stalled at the seventh of fifteen notes, seven or eight misses.
        for (tonic in listOf(Pitch(Letter.D, 0, 4), Pitch(Letter.F, 0, 4))) {
            val scale = Scale(tonic, Mode.MAJOR, Span.OCTAVE, Shape.SCALE)
            val notes = ScaleNotes.of(scale)
            assertAllFirst(notes, hear(game(scale), FluteSound.render(FluteSound.line(line(notes), cents = -40.0))))
        }
    }

    /**
     * The eight rounds the game asks besides the scales and arpeggios (2026-12-04, spec `2026-12-04-scales-lighter-pick-design.md`,
     * "The new kinds in a round"): the chromatic scale from G over an octave and from D, C-sharp and F over two octaves, the dominant
     * sevenths in G, A and B-flat and the diminished seventh from E-flat over two octaves. Named as the log names them. The two tests
     * below keep a part of the 252 rounds a one-off test played on 2026-12-04 (350 and 200 ms a note, from 45 cents flat to 45 sharp,
     * every note a first try; it took 45 s): each round tongued and slurred in tune, and slurred and quick at the two ends.
     */
    private val newRounds: List<Pair<String, Scale>> = listOf<Pair<ScaleItem, Span>>(
        ChromaticScale.FROM_G to Span.OCTAVE,
        ChromaticScale.FROM_D to Span.TWO_OCTAVES,
        ChromaticScale.FROM_C_SHARP to Span.TWO_OCTAVES,
        ChromaticScale.FROM_F to Span.TWO_OCTAVES,
        SeventhChord.DOMINANT_IN_G to Span.TWO_OCTAVES,
        SeventhChord.DOMINANT_IN_A to Span.TWO_OCTAVES,
        SeventhChord.DOMINANT_IN_B_FLAT to Span.TWO_OCTAVES,
        SeventhChord.DIMINISHED_FROM_E_FLAT to Span.TWO_OCTAVES,
    ).map { (item, span) -> "${item.storedName} over ${span.name}" to item.scale(span) }

    /**
     * Every one of [newRounds] played as [sound] makes it (from the round's notes) and heard by a game of its own, every note a first
     * try. The rounds that were not are all named, with how many notes the game credited, their marks (fi first try, se second, sh shown)
     * and its misses, before the test fails once.
     */
    private fun assertNewRoundsFirstTries(how: String, sound: (List<Pitch>) -> DoubleArray) {
        val failures = newRounds.mapNotNull { (name, scale) ->
            val notes = ScaleNotes.of(scale)
            val state = hear(game(scale), FluteSound.render(sound(notes)))
            if (runCatching { assertAllFirst(notes, state) }.isSuccess) return@mapNotNull null
            val marks = state.played.joinToString(" ") { it.mark.word.take(2) }
            "$name, $how: ${state.played.size} of ${notes.size} credited, marks $marks, ${state.missCount} misses"
        }
        assertTrue("${failures.size} of ${newRounds.size} rounds missed a note:\n" + failures.joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun `the eight new rounds, tongued and slurred, all first tries`() {
        assertNewRoundsFirstTries("tongued, 350 ms") { FluteSound.line(line(it), changeStopMs = 60) }
        assertNewRoundsFirstTries("slurred, 350 ms") { FluteSound.line(line(it)) }
    }

    @Test
    fun `the eight new rounds slurred and quick, 45 cents flat and 45 sharp, all first tries`() {
        assertNewRoundsFirstTries("slurred, 200 ms, 45 cents flat") { FluteSound.line(line(it, ms = 200), cents = -45.0) }
        assertNewRoundsFirstTries("slurred, 200 ms, 45 cents sharp") { FluteSound.line(line(it, ms = 200), cents = 45.0) }
    }

    @Test
    fun `C major's semitone steps, slurred, skip nothing`() {
        val scale = Scale(Pitch(Letter.C, 0, 5), Mode.MAJOR, Span.OCTAVE, Shape.SCALE)
        val cMajor = ScaleNotes.of(scale)
        val state = hear(game(scale), FluteSound.render(FluteSound.line(line(cMajor))))
        assertTrue(state.played.toString(), state.played.none { it.heard == null })
        assertAllFirst(cMajor, state)
    }

    @Test
    fun `a wrong note held among them is one miss and the scale goes on`() {
        // F5 before C5: neither the note before C5 (B4) nor the one after it (D5).
        val played = line(gMajor.take(3)) + (77 to 350) + line(gMajor.drop(3))
        val state = hear(game(), FluteSound.render(FluteSound.line(played, changeStopMs = 60)))
        assertEquals(state.played.toString(), gMajor, state.played.map { it.pitch })
        assertEquals(state.played.toString(), listOf(3), state.played.indices.filter { state.played[it].mark == ScaleMark.SECOND })
        assertEquals(1, state.played.count { it.mark != ScaleMark.FIRST })
        assertEquals(1, state.missCount)
        assertTrue(state.roundOver)
    }

    @Test
    fun `a quick soft note the phone does not hear takes the faint star`() {
        val quick = 3 // C5, 50 ms between B4 and D5
        var at = 500
        val notes = gMajor.mapIndexed { i, pitch ->
            val ms = if (i == quick) 50 else 300
            FluteSound.Played(pitch.midi, at, ms).also { at += ms + 60 }
        }
        val state = hear(game(), FluteSound.render(FluteSound.timed(notes, totalMs = at + 400)))
        assertEquals(state.played.toString(), gMajor, state.played.map { it.pitch })
        assertNull(state.played[quick].heard)
        assertEquals(ScaleMark.SECOND, state.played[quick].mark)
        assertTrue(state.played.toString(), state.played.filterIndexed { i, _ -> i != quick }.all { it.mark == ScaleMark.FIRST && it.heard != null })
        assertEquals(0, state.missCount)
    }

    @Test
    fun `a voice before the tonic plays no note`() {
        // Before the tonic nothing is a miss, so this pins only that the voice credits no note. Its glide tops out at 260 Hz,
        // which the tracker names C4, inside the flute's range: after the tonic that costs a miss in a round that goes down
        // to C4 or D4, and in none that stays higher (`ScaleRules.lowestSlip`, the sweep of 2026-12-03 over the recorded runs).
        val state = hear(game(), voice())
        assertTrue(state.played.isEmpty())
        assertEquals(0, state.misses)
    }

    /** `HoldPathTest`'s voice: two seconds of a voice gliding from 180 to 260 Hz and back, with a voice's harmonics, over quiet noise. */
    private fun voice(): FloatArray {
        val n = 3 * rate
        val noise = Random(3)
        var phase = 0.0
        return FloatArray(n) { i ->
            val t = i.toDouble() / rate
            val sounding = t in 0.5..2.5
            val f = 180.0 + 80.0 * sin(PI * (t - 0.5) / 2.0)
            phase += 2 * PI * f / rate
            val v = if (sounding) 0.2 * (sin(phase) + 0.6 * sin(2 * phase) + 0.4 * sin(3 * phase) + 0.2 * sin(5 * phase)) else 0.0
            (v + 10.0.pow(-50.0 / 20.0) * noise.nextGaussian()).toFloat()
        }
    }
}
