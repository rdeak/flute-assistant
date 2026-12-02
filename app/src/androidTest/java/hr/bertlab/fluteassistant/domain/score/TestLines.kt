// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.score

import hr.bertlab.fluteassistant.domain.edit.HoldLength
import hr.bertlab.fluteassistant.domain.engrave.Engraver
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.tuner.FluteRange
import kotlin.random.Random

// Short hands for the line items a test writes its tune with. Here, under androidTest, so the JVM tests (which
// compile this folder too) and the emulator's see them both.

/** A sounding note of [midi], [sixteenths] long, slurred to the note before it when [slurred]. */
fun n(midi: Int, sixteenths: Int, slurred: Boolean = false): Sounding = Sounding(Pitch.of(midi), Duration(sixteenths), slurred)

/** This length in sixteenths, a plain number for a test's expectation (since 2026-11-26, `Duration`). */
val Duration.sixteenths: Int get() = this / Duration.SIXTEENTH

/** A silence [sixteenths] long. */
fun s(sixteenths: Int): Silence = Silence(Duration(sixteenths))

/** A sounding note of [midi] as long as a hold of [length] makes, slurred to the note before it when [joined]. */
fun note(midi: Int, length: HoldLength, joined: Boolean = false): Sounding = Sounding(Pitch.of(midi), length.duration, joined)

/** A silence as long as a hold of [length] makes. */
fun rest(length: HoldLength): Silence = Silence(length.duration)

/**
 * [items] put in order and written in [time]'s bars at [tempo], as the keys write them (`Engraver.write`), under [key]
 * and after a [pickup] (none: a full first bar).
 */
fun score(
    vararg items: LineItem,
    time: TimeSignature = TimeSignature.FOUR_FOUR,
    tempo: Int = 100,
    key: KeySignature = KeySignature.NONE,
    pickup: Duration = Duration.ZERO,
): Score = Engraver.write(items.toList(), time, tempo, key, pickup)

/**
 * A random score as the keys could write it, in [time] at a tempo of 40 to 200: up to 30 items, notes of the flute's
 * range (its black ones too, so signs) from a sixteenth to tied notes of 40 sixteenths, slurs, silences, breaths; under
 * [key] and after a [pickup] (none by default).
 */
fun randomScore(
    random: Random,
    time: TimeSignature,
    key: KeySignature = KeySignature.NONE,
    pickup: Duration = Duration.ZERO,
): Score {
    val items = List(random.nextInt(31)) {
        when (random.nextInt(8)) {
            0 -> Breath
            1 -> s(1 + random.nextInt(40))
            else -> n(FluteRange.midiRange.random(random), 1 + random.nextInt(40), slurred = random.nextBoolean())
        }
    }
    return Engraver.write(items, time, 40 + random.nextInt(161), key, pickup)
}

/** A key signature the app writes (two flats to three sharps), drawn from [random]. */
fun randomKey(random: Random): KeySignature = KeySignature(KeySignature.WRITTEN.random(random))

/** None, or a pickup of an eighth to a half that is shorter than a bar of [time], drawn from [random]. */
fun randomPickup(random: Random, time: TimeSignature): Duration =
    listOf(0, 2, 4, 6, 8).map { Duration(it) }.filter { it < Engraver.bar(time) }.random(random)

/** [items] put in order and written in [time]'s bars at [tempo], under [key] and after a [pickup]: [score] for a list. */
fun score(
    items: List<LineItem>,
    time: TimeSignature = TimeSignature.FOUR_FOUR,
    tempo: Int = 100,
    key: KeySignature = KeySignature.NONE,
    pickup: Duration = Duration.ZERO,
): Score = Engraver.write(items, time, tempo, key, pickup)
