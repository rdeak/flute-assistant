// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.engrave

import hr.bertlab.fluteassistant.domain.edit.HoldLength
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.Hand
import hr.bertlab.fluteassistant.domain.score.NoteValue
import hr.bertlab.fluteassistant.domain.score.PianoNote
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.rest
import hr.bertlab.fluteassistant.domain.score.score
import org.junit.Assert.assertEquals
import org.junit.Test

/** What of a piano part Play's piano card draws ([PianoPage]): the spec's three rules and its rests. */
class PianoPageTest {

    /** A dp a tick: a moment's x is its time. */
    private val tickWide: (PianoTime) -> Float = { it.ticks.toFloat() }

    private fun note(midi: Int, start: Int, length: Int = 48, hand: Hand = Hand.UPPER) = PianoNote(Pitch.of(midi), PianoTime(start), PianoTime(length), hand)

    /** Four bars of 4/4 rest on the flute's line, and [notes] on the piano. */
    private fun withPiano(vararg notes: PianoNote, end: Int = 0): Score =
        score(List(4) { rest(HoldLength.WHOLE) }).copy(piano = PianoPart.of(notes.toList(), PianoTime(end)))

    private fun starts(page: PianoPage, hand: Hand = Hand.UPPER) = page.chords.filter { it.hand == hand }.map { it.start.ticks }

    @Test
    fun `two moments 11 dp apart - the stronger stays, at 12 both`() {
        // 37 is no beat's, 48 is the second beat: 11 apart, the beat stays though it comes later.
        assertEquals(listOf(48), starts(PianoPage.of(withPiano(note(72, 37, 11), note(74, 48)), tickWide)))
        assertEquals(listOf(36, 48), starts(PianoPage.of(withPiano(note(72, 36, 12), note(74, 48)), tickWide)))
        // A bar's start over a half beat, a half beat over what is no beat's.
        assertEquals(listOf(192), starts(PianoPage.of(withPiano(note(72, 186, 6), note(74, 192)), tickWide)))
        assertEquals(listOf(24), starts(PianoPage.of(withPiano(note(72, 24, 6), note(74, 30, 18)), tickWide)))
        // Of two moments of one strength, the one on the left.
        assertEquals(listOf(4), starts(PianoPage.of(withPiano(note(72, 4, 6), note(74, 10, 6)), tickWide)))
        // Each hand is spaced on its own.
        val hands = PianoPage.of(withPiano(note(72, 0, 5), note(48, 5, 43, Hand.LOWER)), tickWide)
        assertEquals(listOf(0), starts(hands))
        assertEquals(listOf(5), starts(hands, Hand.LOWER))
    }

    /** The final review of 2026-12-09: a held note is drawn as a book prints it, a head tied in at each bar it is held into. */
    @Test
    fun `a note held over bar lines is a tied head at the start of each bar it sounds in`() {
        // A C3 from the third beat for two bars: a half in its bar, a whole tied into the next, a half tied into the third.
        val held = PianoPage.of(withPiano(note(48, 96, 384, Hand.LOWER)), tickWide)
        assertEquals(
            listOf(
                PianoChord(PianoTime(96), Hand.LOWER, listOf(note(48, 96, 96, Hand.LOWER))),
                PianoChord(PianoTime(192), Hand.LOWER, listOf(note(48, 192, 192, Hand.LOWER)), tiedIn = setOf(48)),
                PianoChord(PianoTime(384), Hand.LOWER, listOf(note(48, 384, 96, Hand.LOWER)), tiedIn = setOf(48)),
            ),
            held.chords,
        )
        // Held under a chord struck at the bar's start: one chord, the held note's head tied in, the struck one not.
        val under = PianoPage.of(withPiano(note(48, 96, 192, Hand.LOWER), note(55, 192, 96, Hand.LOWER)), tickWide)
        assertEquals(
            PianoChord(PianoTime(192), Hand.LOWER, listOf(note(48, 192, 96, Hand.LOWER), note(55, 192, 96, Hand.LOWER)), tiedIn = setOf(48)),
            under.chords.single { it.start == PianoTime(192) },
        )
        // A note that ends on a bar line ties into nothing; one too high to draw is drawn in no bar.
        assertEquals(listOf(96), starts(PianoPage.of(withPiano(note(72, 96, 96)), tickWide)))
        assertEquals(emptyList<Int>(), starts(PianoPage.of(withPiano(note(96, 96, 384)), tickWide)))
    }

    /** A held note never pushes a struck one out, and a head tied in from nothing drawn is drawn as struck (the advisor, 2026-12-09). */
    @Test
    fun `a moment of tied heads only ranks after every struck one, and a tie from nothing drawn is struck`() {
        // A C♯3 struck 11 dp before the bar line and held over it: its struck head stays, its tied head 11 dp on goes.
        val anticipated = PianoPage.of(withPiano(note(49, 181, 96, Hand.LOWER)), tickWide)
        assertEquals(listOf(PianoChord(PianoTime(181), Hand.LOWER, listOf(note(49, 181, 11, Hand.LOWER)))), anticipated.chords)
        // A note struck 11 dp after a bar start that only a held note's tied head has: the struck one stays.
        val after = PianoPage.of(withPiano(note(48, 96, 192, Hand.LOWER), note(55, 203, 48, Hand.LOWER)), tickWide)
        assertEquals(listOf(96, 203), starts(after, Hand.LOWER))
        // A C♯3 struck 6 dp before a bar line where a G2 is struck: the bar's chord stays and the C♯ in it, whose head
        // before is not drawn, is struck there (its sign, lit with its chord), not tied from nothing.
        val pushed = PianoPage.of(withPiano(note(49, 186, 96, Hand.LOWER), note(43, 192, 48, Hand.LOWER)), tickWide)
        assertEquals(
            listOf(PianoChord(PianoTime(192), Hand.LOWER, listOf(note(43, 192, 48, Hand.LOWER), note(49, 192, 90, Hand.LOWER)))),
            pushed.chords,
        )
        // A held note a few ticks over a bar line, with room: its tied head is drawn.
        val over = PianoPage.of(withPiano(note(60, 96, 100)), tickWide)
        assertEquals(listOf(setOf<Int>(), setOf(60)), over.chords.map { it.tiedIn })
    }

    @Test
    fun `of four notes in a hand the lowest and the highest are drawn, of three all`() {
        val four = PianoPage.of(withPiano(note(60, 0), note(64, 0), note(67, 0), note(72, 0)), tickWide)
        assertEquals(listOf(60, 72), four.chords.single().notes.map { it.pitch.midi })
        val three = PianoPage.of(withPiano(note(60, 0), note(64, 0), note(67, 0)), tickWide)
        assertEquals(listOf(60, 64, 67), three.chords.single().notes.map { it.pitch.midi })
        // Four in one hand and three in the other at one moment: each hand counts its own.
        val both = PianoPage.of(
            withPiano(note(60, 0), note(64, 0), note(67, 0), note(72, 0), note(43, 0, hand = Hand.LOWER), note(47, 0, hand = Hand.LOWER), note(50, 0, hand = Hand.LOWER)),
            tickWide,
        )
        assertEquals(listOf(43, 47, 50), both.chords.single { it.hand == Hand.LOWER }.notes.map { it.pitch.midi })
        assertEquals(listOf(60, 72), both.chords.single { it.hand == Hand.UPPER }.notes.map { it.pitch.midi })
    }

    @Test
    fun `F6 is drawn on the upper staff and G6 is not, G1 on the lower and F1 is not`() {
        val page = PianoPage.of(
            withPiano(note(89, 0), note(91, 192), note(31, 0, hand = Hand.LOWER), note(29, 192, hand = Hand.LOWER)),
            tickWide,
        )
        assertEquals(listOf(89), page.chords.filter { it.hand == Hand.UPPER }.flatMap { it.notes }.map { it.pitch.midi })
        assertEquals(listOf(31), page.chords.filter { it.hand == Hand.LOWER }.flatMap { it.notes }.map { it.pitch.midi })
        // A moment with nothing left to draw takes no place: the note 11 after G6 is drawn.
        val after = PianoPage.of(withPiano(note(91, 192, 11), note(74, 203, 37)), tickWide)
        assertEquals(listOf(203), starts(after))
        // Below the upper staff too, and the out-of-range note of a chord goes before the four are counted.
        val low = PianoPage.of(withPiano(note(50, 0), note(60, 0), note(64, 0), note(67, 0)), tickWide)
        assertEquals(listOf(60, 64, 67), low.chords.single().notes.map { it.pitch.midi })
        assertEquals(listOf(52), PianoPage.of(withPiano(note(52, 0)), tickWide).chords.single().notes.map { it.pitch.midi })
    }

    @Test
    fun `a silent bar is a whole-bar rest in its hand, a shorter silence of both hands its rest`() {
        val page = PianoPage.of(
            withPiano(
                note(72, 0, 192), // bar 1: the upper hand alone
                note(72, 192, 48), note(48, 192, 48, Hand.LOWER), // bar 2: both a quarter, both silent a quarter, both a half
                note(74, 288, 96), note(50, 288, 96, Hand.LOWER),
                note(76, 384, 48), note(52, 384, 192, Hand.LOWER), // bar 3: the upper hand silent while the lower sounds
            ),
            tickWide,
        )
        // After a pickup a bar starts where the pickup ends: a quarter's pickup in 3/4, the upper hand silent in the bar
        // after it, the lower hand a half in it and silent the quarter after.
        val pickup = score(List(3) { rest(HoldLength.DOTTED_HALF) }, time = TimeSignature.THREE_FOUR, pickup = Duration.QUARTER)
            .copy(piano = PianoPart.of(listOf(note(72, 0, 48), note(48, 48, 96, Hand.LOWER)), PianoTime(192)))
        assertEquals(
            listOf(
                PianoRest(PianoTime(0), Hand.LOWER, NoteValue.WHOLE, wholeBar = true),
                PianoRest(PianoTime(48), Hand.UPPER, NoteValue.WHOLE, wholeBar = true),
                PianoRest(PianoTime(144), Hand.LOWER, NoteValue.QUARTER, wholeBar = false),
            ),
            PianoPage.of(pickup, tickWide).rests,
        )
        assertEquals(
            listOf(
                PianoRest(PianoTime(0), Hand.LOWER, NoteValue.WHOLE, wholeBar = true),
                PianoRest(PianoTime(240), Hand.UPPER, NoteValue.QUARTER, wholeBar = false),
                PianoRest(PianoTime(240), Hand.LOWER, NoteValue.QUARTER, wholeBar = false),
            ),
            page.rests,
        )
        // A bar both hands are silent in is a whole-bar rest in each; a shorter silence is written as the app writes
        // rests, by the beat (`Engraver.rests`), in each hand that has no whole-bar rest.
        val silent = PianoPage.of(withPiano(note(72, 0, 48), note(72, 432, 24), end = 576), tickWide)
        assertEquals(
            listOf(
                PianoRest(PianoTime(0), Hand.LOWER, NoteValue.WHOLE, wholeBar = true),
                PianoRest(PianoTime(48), Hand.UPPER, NoteValue.DOTTED_HALF, wholeBar = false),
                PianoRest(PianoTime(192), Hand.UPPER, NoteValue.WHOLE, wholeBar = true),
                PianoRest(PianoTime(192), Hand.LOWER, NoteValue.WHOLE, wholeBar = true),
                PianoRest(PianoTime(384), Hand.UPPER, NoteValue.QUARTER, wholeBar = false),
                PianoRest(PianoTime(384), Hand.LOWER, NoteValue.WHOLE, wholeBar = true),
                PianoRest(PianoTime(456), Hand.UPPER, NoteValue.EIGHTH, wholeBar = false),
                PianoRest(PianoTime(480), Hand.UPPER, NoteValue.HALF, wholeBar = false),
            ),
            silent.rests,
        )
    }
}
