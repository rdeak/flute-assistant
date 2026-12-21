// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.tuner

import android.Manifest
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import hr.bertlab.fluteassistant.core.log.AndroidLogger
import hr.bertlab.fluteassistant.domain.listen.PitchFrame
import hr.bertlab.fluteassistant.ui.common.needsDevice
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * The engine's [AudioTap] on a real microphone (the emulator's: silence under `-no-audio`, which
 * is enough, the hops still come). Every hop the detector sees reaches the tap, and none after
 * the collector canceled: the debug build's session recorder keeps the hops, and a "Your turn"
 * run started within one hop (43 ms) of the one before must not begin with that run's last hop.
 */
@RunWith(AndroidJUnit4::class)
class AudioRecordTunerEngineTest {

    private class CountingTap : AudioTap {
        @Volatile var canceled = false
        @Volatile var opened = false
        @Volatile var closed = false
        val hops = AtomicInteger()
        val late = AtomicInteger()

        override fun opened(sampleRate: Int, source: String) {
            opened = true
        }

        override fun samples(chunk: FloatArray, count: Int) {
            hops.incrementAndGet()
            if (canceled) late.incrementAndGet()
        }

        override fun closed() {
            closed = true
        }
    }

    @Test
    fun theTapGetsEveryHopAndNoneAfterTheCollectorCancels() = runBlocking {
        assumeTrue("granting a runtime permission needs API 28", Build.VERSION.SDK_INT >= 28)
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        instrumentation.uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.RECORD_AUDIO)
        val tap = CountingTap()
        val engine = AudioRecordTunerEngine(context, AndroidLogger(debuggable = true), tap)
        val frames = AtomicInteger()

        val job = launch { engine.pitchFrames().collect { frames.incrementAndGet() } }
        withTimeout(10.seconds) { while (frames.get() < 10) delay(20.milliseconds) }
        // cancel() marks the engine's producer canceled before it returns; the hop its blocking
        // read is in the middle of returns up to 43 ms later and must not reach the tap.
        job.cancel()
        tap.canceled = true
        job.join()

        assertTrue("the tap was told the microphone opened", tap.opened)
        assertTrue("the tap was told the microphone closed", tap.closed)
        assertEquals("hops handed to the tap after the collector canceled", 0, tap.late.get())
        assertTrue("the tap saw every frame the collector got (${tap.hops.get()} of ${frames.get()})", tap.hops.get() >= frames.get())
    }

    /**
     * Each hop says when its last sample was taken, on `System.nanoTime`'s clock (Listen to me times the metronome's clicks
     * against it, since 2026-11-27): rising by about a hop from one frame to the next, every hop from the first stamped one
     * on (the first may come before the recorder's timestamps settle). A device's recorder only: the JVM's has no clock.
     */
    @Test
    fun aHopSaysWhenItWasTaken() = runBlocking {
        needsDevice()
        assumeTrue("granting a runtime permission needs API 28", Build.VERSION.SDK_INT >= 28)
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        instrumentation.uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.RECORD_AUDIO)
        val engine = AudioRecordTunerEngine(context, AndroidLogger(debuggable = true), CountingTap())
        val frames = java.util.Collections.synchronizedList(mutableListOf<PitchFrame>())

        val job = launch { engine.pitchFrames().collect { frames += it } }
        withTimeout(10.seconds) { while (frames.size < 30) delay(20.milliseconds) }
        job.cancel()
        job.join()

        val stamped = frames.toList().dropWhile { it.capturedAtNanos == null }
        assertTrue("stamped ${stamped.size} of ${frames.size}", stamped.size >= frames.size - 3)
        assertTrue("once stamped, every hop is", stamped.all { it.capturedAtNanos != null })
        val gaps = stamped.zipWithNext { a, b -> (b.capturedAtNanos!! - a.capturedAtNanos!!) / 1e6 - b.hopMs }
        assertTrue("each hop's stamp rises by about a hop: ${gaps.map { "%.1f".format(it) }}", gaps.sorted()[gaps.size / 2].let { abs(it) < 5.0 })
    }
}
