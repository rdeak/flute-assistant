// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.flute

import hr.bertlab.fluteassistant.audio.DUET_VOLUME
import hr.bertlab.fluteassistant.domain.flute.FirstTune
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Twinkle with its piano into a file for the ear (`build/reports/piano/first-tune.wav`), and clean at its own speed and at 1.3 times it. */
class FirstTuneSoundTest {

    @Test
    fun `Twinkle and its piano are not bent by the limiter`() {
        assertTrue(FirstTune.score.piano.hasNotes)
        for (bpm in listOf(FirstTune.BPM, 130)) {
            val mix = mixDuet(FirstTune.score, bpm, DUET_VOLUME, PIANO_LEVEL)
            if (bpm == FirstTune.BPM) writeWav(File("build/reports/piano").apply { mkdirs() }.resolve("first-tune.wav"), mix.samples, 48_000)
            println("first tune at $bpm: ${mix.cleanDb} dB, loudest ${mix.loudest}")
            assertTrue("at $bpm only ${mix.cleanDb} dB", mix.cleanDb >= CLEAN_DB)
        }
    }
}
