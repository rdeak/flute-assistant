// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.flute

import hr.bertlab.fluteassistant.audio.SoftLimiter
import hr.bertlab.fluteassistant.domain.perform.PlayAsk
import hr.bertlab.fluteassistant.domain.tuner.NoteMath
import kotlinx.coroutines.channels.Channel

/**
 * What the UI asks of the flute voice, and of the piano beside it in the flute's stream (since 2026-12-08); queued for
 * the render thread, which applies them before each block.
 */
internal sealed interface ToneCommand {
    /**
     * A note until [Off], or with [lengthMs] one that lets itself go after it; [steady] for a note that is listened to
     * for its pitch, which then does not waver as the flute's own does (the tuner's note and the notes game's are both).
     * With [swellTo], Play's one-note hairpin: its level moves evenly there over [swellMs] ([SustainedToneSynth.noteOn]).
     */
    data class On(
        val frequencyHz: Double,
        val amplitude: Float,
        val lengthMs: Int = SustainedToneSynth.HELD,
        val steady: Boolean = false,
        val swellTo: Float? = null,
        val swellMs: Int = 0,
    ) : ToneCommand
    /** A slurred note ([SustainedToneSynth.glide]), its level moving to [amplitude], and with [swellTo] on from there. */
    data class Glide(val frequencyHz: Double, val amplitude: Float, val swellTo: Float? = null, val swellMs: Int = 0) : ToneCommand
    data object Off : ToneCommand

    /** Both voices quiet at once: [SustainedToneSynth.hush] and [PianoSynth.hush]. */
    data object Hush : ToneCommand

    /** The piano's key [midi] struck ([PianoSynth.noteOn]). */
    data class PianoOn(val midi: Int) : ToneCommand

    /** The piano's key [midi] let go. */
    data class PianoOff(val midi: Int) : ToneCommand

    /** Every piano key let go: each dies away as a key let go does. */
    data object PianoAllOff : ToneCommand

    /**
     * Play's moment: [commands] applied in order before one block, so all of it starts together. One queued command,
     * since two could fall either side of a block.
     */
    data class Together(val commands: List<ToneCommand>) : ToneCommand

    /** Whether it starts a sound: one that does opens a closed stream. */
    val starts: Boolean
        get() = this is On || this is Glide || this is PianoOn || (this is Together && commands.any { it.starts })

    companion object {
        /**
         * Play's [asks] at one moment as one command, the flute's notes at [amplitude] times each ask's level (a share of
         * the part's volume, since 2026-12-09; 1, so [amplitude] itself, in a tune with no loudness mark), and a swell's
         * level so too (since 2026-12-10).
         */
        fun of(asks: List<PlayAsk>, amplitude: Float): Together {
            fun swellTo(swell: PlayAsk.Swell?): Float? = swell?.let { amplitude * it.to }
            fun swellMs(swell: PlayAsk.Swell?): Int = swell?.ms?.toInt() ?: 0
            return Together(
                asks.map {
                    when (it) {
                        is PlayAsk.FluteOn ->
                            On(NoteMath.midiToFrequency(it.midi), amplitude * it.level, swellTo = swellTo(it.swell), swellMs = swellMs(it.swell))
                        is PlayAsk.FluteGlide ->
                            Glide(NoteMath.midiToFrequency(it.midi), amplitude * it.level, swellTo(it.swell), swellMs(it.swell))
                        PlayAsk.FluteOff -> Off
                        is PlayAsk.PianoOn -> PianoOn(it.midi)
                        is PlayAsk.PianoOff -> PianoOff(it.midi)
                    }
                },
            )
        }
    }
}

/**
 * The render thread's loop body, pure Kotlin so the close path can be tested on the JVM: while
 * `running` it applies the queued commands and renders the next block into [block]; once it is
 * not, it hushes what sounds (a note and the rooms that ring: bounded), then writes one track buffer's worth of
 * silence so the end of the fade is played out rather than flushed with the track, and then
 * says it is done. A retired loop never touches the queue, and the queue is the loop's own:
 * when the child leaves the tab and comes straight back, the successor is already serving the
 * keys from another (`ToneStream`; a turn of the phone does not close the player). [idleMs] is for a stream that
 * closes itself when it has nothing to play ([ToneStream]).
 *
 * With a [piano] (the flute's stream only, since 2026-12-08) its keys are added after the flute's block, and the sum is
 * limited ([SoftLimiter]) in a block where the piano sounds; where it does not, the block is the flute's, bit for bit.
 * The piano too is hushed, keeps the stream from idling while it rings, and fades as the loop closes.
 */
internal class ToneRenderLoop(
    private val synth: SustainedToneSynth,
    private val commands: Channel<ToneCommand>,
    private val sampleRate: Int,
    blockFrames: Int,
    bufferFrames: Int,
    private val piano: PianoSynth? = null,
) {
    val block = FloatArray(blockFrames)

    private var idleFrames = 0L

    /** How long, in audio rendered, nothing has sounded and nothing was asked for. */
    val idleMs: Long get() = idleFrames * 1000 / sampleRate

    /** After close, at most this many blocks are rendered while what sounds is hushed. */
    private val releaseBlocks = (sampleRate.toLong() * SustainedToneSynth.HUSH_MS * 2 / 1000 / blockFrames).toInt() + 2
    private var released = 0

    /** Then this many silent blocks: the track buffer still holds the end of the fade, and pause + flush would drop it. */
    private val tailBlocks = bufferFrames / blockFrames + 1
    private var tailed = 0

    /** Fills [block] with the next audio; false once, after [running] went false, the hush and the silent tail are written. */
    fun next(running: Boolean): Boolean {
        if (running) {
            val asked = applyCommands()
            render()
            idleFrames = if (asked || !isSilent) 0 else idleFrames + block.size
            return true
        }
        if (!isSilent && released < releaseBlocks) {
            released++
            synth.hush()
            piano?.hush()
            render()
            return true
        }
        if (tailed < tailBlocks) {
            tailed++
            block.fill(0f)
            return true
        }
        return false
    }

    private val isSilent: Boolean get() = synth.isSilent && piano?.isSilent != false

    /** The flute's block, and the piano added where it sounds, the sum limited. */
    private fun render() {
        synth.render(block)
        if (piano == null || piano.isSilent) return
        piano.addTo(block)
        for (i in block.indices) block[i] = SoftLimiter.limit(block[i])
    }

    /** Applies what is queued; true when there was something. */
    private fun applyCommands(): Boolean {
        var asked = false
        while (true) {
            val command = commands.tryReceive().getOrNull() ?: break
            apply(command)
            asked = true
        }
        return asked
    }

    private fun apply(command: ToneCommand) {
        when (command) {
            is ToneCommand.On -> synth.noteOn(command.frequencyHz, command.amplitude, command.lengthMs, command.steady, command.swellTo, command.swellMs)
            is ToneCommand.Glide -> synth.glide(command.frequencyHz, command.amplitude, command.swellTo, command.swellMs)
            ToneCommand.Off -> synth.noteOff()
            ToneCommand.Hush -> {
                synth.hush()
                piano?.hush()
            }
            is ToneCommand.PianoOn -> piano?.noteOn(command.midi)
            is ToneCommand.PianoOff -> piano?.noteOff(command.midi)
            ToneCommand.PianoAllOff -> piano?.allOff()
            is ToneCommand.Together -> for (i in command.commands.indices) apply(command.commands[i])
        }
    }
}
