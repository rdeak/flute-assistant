// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.tuner

import android.Manifest
import android.app.Application
import android.media.MediaRecorder
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.bertlab.fluteassistant.domain.listen.PitchFrame
import hr.bertlab.fluteassistant.fakes.FakeLogger
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowAudioRecord
import kotlin.math.PI
import kotlin.math.sin

/**
 * The frames [AudioRecordTunerEngine] makes of what its recorder reads. On the JVM only: Robolectric's recorder reads
 * what the test hands it, hop by hop, a short read among them, which no device gives on demand.
 */
@RunWith(AndroidJUnit4::class)
class AudioRecordTunerEngineFramesTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val hop = AudioRecordTunerEngine.HOP_SIZE

    @After
    fun tearDown() = ShadowAudioRecord.clearSource()

    private val logger = FakeLogger()

    /** The source each recorder was opened with (`MediaRecorder.AudioSource`). */
    private val openedWith = mutableListOf<Int>()

    /** What the tap was told the microphone is. */
    private val tapped = mutableListOf<String>()
    private val tap = object : AudioTap {
        override fun opened(sampleRate: Int, source: String) {
            tapped += source
        }
        override fun samples(chunk: FloatArray, count: Int) = Unit
        override fun closed() = Unit
    }

    /** The engine's frames for [reads], each what one read of the recorder gives; silence after them. */
    private fun framesOf(vararg reads: FloatArray, finer: Boolean = false): List<PitchFrame> {
        shadowOf(context).grantPermissions(Manifest.permission.RECORD_AUDIO)
        val script = ArrayDeque(reads.toList())
        ShadowAudioRecord.setSourceProvider { record ->
            openedWith += record.audioSource
            object : ShadowAudioRecord.AudioRecordSource {
                override fun readInFloatArray(buffer: FloatArray, offset: Int, size: Int, blocking: Boolean): Int {
                    val read = script.removeFirstOrNull()
                    if (read == null) {
                        buffer.fill(0f, offset, offset + size)
                        return size
                    }
                    read.copyInto(buffer, offset)
                    return read.size
                }
            }
        }
        val engine = AudioRecordTunerEngine(context, logger, tap)
        return runBlocking { engine.pitchFrames(finer).take(reads.size).toList() }
    }

    /** [count] samples of an a1, silent in [silent]. */
    private fun note(count: Int, silent: IntRange = IntRange.EMPTY): FloatArray =
        FloatArray(count) { i -> if (i in silent) 0f else (0.3 * sin(2 * PI * 440.0 * i / 48_000)).toFloat() }

    // A read that gives less than a hop moves the window by what it gave, and the frame says so (`hopMs`, the click
    // finder's span). Its quietest stretch was still looked for over a whole hop's length, so in samples the frame
    // before had judged: a tongued stop heard there was heard again (the review of 2026-12-02). What was read holds no
    // whole stretch here, and then the quietest is the window's own level (`FrameLevels.minLevel`).
    @Test
    fun `a short read's quietest stretch is looked for in what was read`() {
        val short = hop / 4
        val frames = framesOf(
            note(hop),
            note(hop, silent = hop / 4 until 3 * hop / 4), // a tongued stop, a stretch long
            note(short),
        )
        val (_, stop, after) = frames
        assertTrue("the stop is heard in its own frame: ${stop.minLevel} against ${stop.level}", stop.minLevel < stop.level - 0.3f)
        assertEquals("the short read's frame says how far the window moved", PitchFrame.hopMsAt(48_000, short), after.hopMs, 1e-9)
        assertEquals("and does not hear the stop again", after.level, after.minLevel, 0f)
    }

    // Listen to me asks for each hop read a second time, finer ([FinerFrames]); the tuner and Hold do not, and pay nothing.
    @Test
    fun `asked for them, each frame carries its hop's four finer frames`() {
        val plain = framesOf(note(hop), note(hop))
        assertTrue(plain.all { it.finer == null })
        val asked = framesOf(note(hop), note(hop), note(hop / 4), finer = true)
        assertEquals(listOf(4, 4, 1), asked.map { it.finer!!.size })
        for (frame in asked) assertEquals(frame.hopMs, frame.finer!!.sumOf { it.hopMs }, 1e-9)
        // The hop's last finer frame reads that read alone (each read here starts its tone anew, so the others straddle a seam).
        val last = asked[1].finer!!.last()
        assertTrue("the note is in the finer frames too: ${last.frequency}", last.frequency != null && kotlin.math.abs(last.frequency!! - 440.0) < 5.0)
    }

    // A phone with no UNPROCESSED source (Robolectric's is one, and so is the phone the app is tested on) is heard
    // through MIC, the source every level rule was set on. VOICE_RECOGNITION, which Android requires to have gain
    // control and noise reduction off, was tried on that phone on 2026-12-02 and is not a change of one word: the
    // same notes come in 6 to 11 dB quieter through it, so a quarter of what the child's recorded runs count as her
    // note would fall under Listen to me's floor (`AudioRecordTunerEngine.FALLBACK_SOURCE` has the measure).
    @Test
    fun `a phone with no unprocessed source is heard through MIC, the source its level rules were set on`() {
        framesOf(note(hop))

        assertEquals(listOf(MediaRecorder.AudioSource.MIC), openedWith.distinct())
        assertEquals("the log names it", "MIC", logger.events("mic.open").single()["source"])
        assertEquals("and so does a recorded session", listOf("MIC"), tapped)
    }
}
