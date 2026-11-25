// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.flute

import hr.bertlab.fluteassistant.domain.flute.NoteLength.DOTTED_HALF
import hr.bertlab.fluteassistant.domain.flute.NoteLength.EIGHTH
import hr.bertlab.fluteassistant.domain.flute.NoteLength.HALF
import hr.bertlab.fluteassistant.domain.flute.NoteLength.QUARTER
import hr.bertlab.fluteassistant.domain.flute.NoteLength.SIXTEENTH
import hr.bertlab.fluteassistant.domain.flute.NoteLength.WHOLE
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TuneTest {

    @Test
    fun `a hold makes the nearest length, split halfway between two`() {
        assertEquals(SIXTEENTH, NoteLength.ofBeats(0.0))
        assertEquals(QUARTER, NoteLength.ofBeats(0.75))
        assertEquals(QUARTER, NoteLength.ofBeats(1.49))
        assertEquals(HALF, NoteLength.ofBeats(1.5))
        assertEquals(DOTTED_HALF, NoteLength.ofBeats(2.5))
        assertEquals(WHOLE, NoteLength.ofBeats(3.5))
        assertEquals(WHOLE, NoteLength.ofBeats(12.0))
    }

    @Test
    fun `lengths follow the tempo`() {
        val pulse = Pulse(120)
        assertEquals(500.0, pulse.quarterMs, 0.001)
        assertEquals(EIGHTH, Tune.lengthOf(374, pulse))
        assertEquals(QUARTER, Tune.lengthOf(375, pulse))
        assertEquals(QUARTER, Tune.lengthOf(749, pulse))
        assertEquals(HALF, Tune.lengthOf(750, pulse))
        assertEquals(EIGHTH, Tune.lengthOf(749, Pulse(60))) // the same hold is shorter at a slower tempo
        assertEquals(250L, Tune.durationMs(EIGHTH, pulse))
        assertEquals(2000L, Tune.durationMs(WHOLE, pulse))
        assertEquals(1500L, Tune.durationMs(QUARTER, Pulse(40)))
    }

    @Test
    fun `in eighths time a click is an eighth note, as the metronome counts`() {
        val sixEight = Pulse(120, TimeSignature.SIX_EIGHT)
        assertEquals(500.0, sixEight.clickMs, 0.001)
        assertEquals(1000.0, sixEight.quarterMs, 0.001)
        assertEquals(500L, Tune.durationMs(EIGHTH, sixEight)) // one click
        assertEquals(3000L, Tune.durationMs(DOTTED_HALF, sixEight)) // a full bar: six clicks
        assertEquals(EIGHTH, Tune.lengthOf(500, sixEight)) // held for one click
        assertEquals(QUARTER, Tune.lengthOf(1000, sixEight)) // two clicks
        assertEquals(listOf(375L, 750L, 1500L, 2500L, 3500L), Tune.growAtMs(sixEight))
        assertEquals(1000L, Tune.durationMs(HALF, Pulse(60, TimeSignature.TWO_TWO))) // 2/2 clicks half notes
    }

    @Test
    fun `a bar lasts as long as the metronome's bar in every time signature`() {
        for (signature in TimeSignature.entries) {
            val pulse = Pulse(100, signature)
            val metronomeBarMs = signature.beatsPerBar * pulse.clickMs
            assertEquals(signature.name, metronomeBarMs, Bars.sixteenthsPerBar(signature) * pulse.sixteenthMs, 0.001)
        }
    }

    @Test
    fun `a held note grows exactly when its release would make the longer length`() {
        for (bpm in listOf(40, 70, 97, 120, 133, 200)) {
            for (signature in listOf(TimeSignature.FOUR_FOUR, TimeSignature.SIX_EIGHT, TimeSignature.TWO_TWO)) {
                val pulse = Pulse(bpm, signature)
                for ((step, at) in Tune.growAtMs(pulse).withIndex()) {
                    assertEquals("$pulse, step $step", NoteLength.entries[step + 1], Tune.lengthOf(at, pulse))
                    assertEquals("$pulse, step $step", NoteLength.entries[step], Tune.lengthOf(at - 1, pulse))
                }
            }
        }
    }

    @Test
    fun `the gap is short and never more than a quarter of the note`() {
        assertEquals(80L, Tune.gapMs(500))
        assertEquals(37L, Tune.gapMs(150))
    }

    @Test
    fun `encode and decode round-trip in half beats`() {
        val notes = listOf(TuneNote(60, EIGHTH), TuneNote(67, QUARTER), TuneNote(69, DOTTED_HALF), TuneNote(84, WHOLE))
        assertEquals("60:1,67:2,69:6,84:8", Tune.encode(notes))
        assertEquals(notes, Tune.decode("60:1,67:2,69:6,84:8", legacyBpm = 120))
        assertEquals("", Tune.encode(emptyList()))
        assertTrue(Tune.decode("", legacyBpm = 120).isEmpty())
    }

    @Test
    fun `a tune saved as held times becomes lengths at the tempo given`() {
        assertEquals(
            listOf(TuneNote(60, EIGHTH), TuneNote(62, QUARTER), TuneNote(64, HALF), TuneNote(65, WHOLE)),
            Tune.decode("60:300,62:450,64:1000,65:2000", legacyBpm = 120),
        )
        assertEquals(listOf(TuneNote(60, QUARTER)), Tune.decode("60:450", legacyBpm = 100)) // 0.75 of a beat
    }

    @Test
    fun `decode drops what it cannot read, rounds odd lengths and ignores a pause field`() {
        assertEquals(
            listOf(TuneNote(60, QUARTER), TuneNote(72, HALF), TuneNote(74, HALF)),
            Tune.decode("60:2,x:1,97:2,67,72:4:150, ,74:3,76:0,77:-2", legacyBpm = 120),
        )
    }

    @Test
    fun `rests and breaths round-trip next to notes`() {
        val items = listOf(TuneNote(60, QUARTER), TuneRest(EIGHTH), TuneNote(67, HALF), TuneBreath, TuneRest(DOTTED_HALF), TuneRest(WHOLE))
        assertEquals("60:2,r:1,67:4,b,r:6,r:8", Tune.encode(items))
        assertEquals(items, Tune.decode("60:2,r:1,67:4,b,r:6,r:8", legacyBpm = 120))
    }

    @Test
    fun `decode reads rests and breaths leniently`() {
        assertEquals(
            listOf(TuneRest(QUARTER), TuneRest(WHOLE), TuneBreath, TuneRest(HALF)),
            Tune.decode("r:2,r:20,r,r:0,r:x, b ,r:3:150", legacyBpm = 120),
        )
    }

    @Test
    fun `sanitize keeps rests and breaths but never two breaths in a row`() {
        assertEquals(
            listOf(TuneBreath, TuneNote(60, QUARTER), TuneBreath, TuneRest(HALF), TuneBreath),
            Tune.sanitize(
                listOf(TuneBreath, TuneNote(60, QUARTER), TuneBreath, TuneNote(97, QUARTER), TuneBreath, TuneRest(HALF), TuneBreath, TuneBreath),
            ),
        )
        assertEquals(200, Tune.sanitize(List(250) { if (it % 2 == 0) TuneRest(QUARTER) else TuneBreath }).size)
    }

    @Test
    fun `sanitize keeps offered notes and caps`() {
        assertEquals(200, Tune.sanitize(List(250) { TuneNote(60, QUARTER) }).size)
        assertEquals(listOf(TuneNote(62, HALF)), Tune.sanitize(listOf(TuneNote(97, QUARTER), TuneNote(62, HALF))))
    }

    @Test
    fun `sanitize keeps every note to c7 and drops one above`() {
        assertEquals(listOf(TuneNote(96, QUARTER), TuneNote(85, QUARTER)), Tune.sanitize(listOf(TuneNote(96, QUARTER), TuneNote(97, QUARTER), TuneNote(59, QUARTER), TuneNote(85, QUARTER))))
    }

    // ---- Joined notes (2026-11-16, the ⌒ key): a third field on the note joined to the one before ----

    @Test
    fun `a joined note is stored with a third field`() {
        assertEquals("60:2,62:2:s", Tune.encode(listOf(TuneNote(60, QUARTER), TuneNote(62, QUARTER, joined = true))))
    }

    @Test
    fun `a third field s reads as joined and any other is ignored`() {
        assertEquals(listOf(TuneNote(60, QUARTER), TuneNote(62, QUARTER, joined = true)), Tune.decode("60:2,62:2:s", 60))
        assertEquals(listOf(TuneNote(60, QUARTER), TuneNote(62, QUARTER)), Tune.decode("60:2,62:2:x", 60))
    }

    @Test
    fun `a join is dropped where the step before is not a note`() {
        assertEquals(listOf(TuneNote(60, QUARTER)), Tune.decode("60:2:s", 60))
        assertEquals(listOf(TuneRest(QUARTER), TuneNote(62, QUARTER)), Tune.decode("r:2,62:2:s", 60))
        assertEquals(listOf(TuneNote(60, QUARTER), TuneBreath, TuneNote(62, QUARTER)), Tune.decode("60:2,b,62:2:s", 60))
    }

    // ---- Black notes (2026-11-16): stored as their MIDI number, kept when they are the flute's ----

    @Test
    fun `black notes are kept and notes outside c4 to c7 dropped`() {
        val tune = Tune.decode("66:2,97:2,59:2,70:4", 60)
        assertEquals(listOf(TuneNote(66, QUARTER), TuneNote(70, HALF)), tune)
        assertEquals("66:2,70:4", Tune.encode(tune))
    }

    @Test
    fun `every string an old build writes reads and saves byte-identical`() {
        val strings = listOf(
            "60:1,62:2,64:4,65:6,67:8", "r:1,r:2,r:4,r:6,r:8", "b,60:2,62:2:s,b", "60:2,60:2:s,62:4:s",
            "60:2,61:2,63:4,66:2,68:2,70:1", "72:2:x", // an unknown third field is ignored and not written back
        )
        for (s in strings) assertEquals(s.replace(":x", ""), Tune.encode(Tune.decode(s, legacyBpm = 100)))
    }

    @Test
    fun `a hold under 0_375 beats is a sixteenth`() {
        // 2026-11-25, the teacher's ask, the user's pick A: a quick tap writes a sixteenth, the line halfway to an eighth.
        assertEquals(SIXTEENTH, NoteLength.ofBeats(0.374))
        assertEquals(EIGHTH, NoteLength.ofBeats(0.375))
        assertEquals(EIGHTH, NoteLength.ofBeats(0.749))
        assertEquals(QUARTER, NoteLength.ofBeats(0.75))
    }

    @Test
    fun `a sixteenth is stored as an eighth's value with its marker`() {
        val tune = listOf(TuneNote(60, SIXTEENTH), TuneNote(62, SIXTEENTH, joined = true), TuneRest(SIXTEENTH))
        assertEquals("60:1:16,62:1:s:16,r:1:16", Tune.encode(tune))
        assertEquals(tune, Tune.decode("60:1:16,62:1:s:16,r:1:16", legacyBpm = 100))
    }

    @Test
    fun `the marker means nothing on a longer value`() =
        assertEquals(listOf(TuneNote(60, QUARTER), TuneRest(HALF)), Tune.decode("60:2:16,r:4:16", legacyBpm = 100))

    @Test
    fun `an old build reads a sixteenth as an eighth and drops nothing`() =
        assertEquals(
            listOf(TuneNote(60, EIGHTH), TuneNote(62, EIGHTH, joined = true), TuneRest(EIGHTH)),
            decodeAsV202("60:1:16,62:1:s:16,r:1:16", legacyBpm = 100),
        )

    @Test
    fun `a held time from before lengths were snapped never becomes a sixteenth`() {
        // 300 ms at 60 is 0.3 of a beat, a sixteenth on today's scale: a very old book must read as it always did.
        assertEquals(listOf(TuneNote(60, EIGHTH)), Tune.decode("60:300", legacyBpm = 60))
    }

    /** v2.0.2's `Tune.decode` (git show v2.0.2), copied: what an older build installed over this one makes of a new string. */
    private fun decodeAsV202(text: String, legacyBpm: Int): List<TuneItem> = Tune.sanitize(
        text.split(",").mapNotNull { entry ->
            val fields = entry.split(":").map(String::trim)
            if (fields[0] == "b") return@mapNotNull TuneBreath
            if (fields.size < 2) return@mapNotNull null
            val value = fields[1].toIntOrNull()?.takeIf { it > 0 } ?: return@mapNotNull null
            if (fields[0] == "r") return@mapNotNull TuneRest(NoteLength.ofHalfBeats(value))
            val midi = fields[0].toIntOrNull() ?: return@mapNotNull null
            val length = if (value <= 8) NoteLength.ofHalfBeats(value) else Tune.lengthOf(value.toLong(), Pulse(legacyBpm))
            TuneNote(midi, length, joined = fields.getOrNull(2) == "s")
        },
    )
}
