// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.flute

import java.util.Queue

/** What the UI asks of the flute voice; queued for the render thread, which applies them before each block. */
internal sealed interface ToneCommand {
    /**
     * A note until [Off], or with [lengthMs] one that lets itself go after it; [steady] for a note that is listened to
     * for its pitch, which then does not waver as the flute's own does (the tuner's note and the notes game's are both).
     */
    data class On(
        val frequencyHz: Double,
        val amplitude: Float,
        val lengthMs: Int = SustainedToneSynth.HELD,
        val steady: Boolean = false,
    ) : ToneCommand
    data class Glide(val frequencyHz: Double, val amplitude: Float) : ToneCommand
    data object Off : ToneCommand
    data object Hush : ToneCommand
}

/**
 * The render thread's loop body, pure Kotlin so the close path can be tested on the JVM: while
 * [running] it applies the queued commands and renders the next block into [block]; once it is
 * not, it hushes what sounds (a note and the rooms that ring: bounded), then writes one track buffer's worth of
 * silence so the end of the fade is played out rather than flushed with the track, and then
 * says it is done. A retired loop never touches the queue, and the queue is the loop's own:
 * when the child leaves the tab and comes straight back, the successor is already serving the
 * keys from another (`ToneStream`; a turn of the phone does not close the player). [idleMs] is for a stream that
 * closes itself when it has nothing to play ([ToneStream]).
 */
internal class ToneRenderLoop(
    private val synth: SustainedToneSynth,
    private val commands: Queue<ToneCommand>,
    private val sampleRate: Int,
    blockFrames: Int,
    bufferFrames: Int,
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
            synth.render(block)
            idleFrames = if (asked || !synth.isSilent) 0 else idleFrames + block.size
            return true
        }
        if (!synth.isSilent && released < releaseBlocks) {
            released++
            synth.hush()
            synth.render(block)
            return true
        }
        if (tailed < tailBlocks) {
            tailed++
            block.fill(0f)
            return true
        }
        return false
    }

    /** Applies what is queued; true when there was something. */
    private fun applyCommands(): Boolean {
        var asked = false
        while (true) {
            when (val command = commands.poll() ?: return asked) {
                is ToneCommand.On -> synth.noteOn(command.frequencyHz, command.amplitude, command.lengthMs, command.steady)
                is ToneCommand.Glide -> synth.glide(command.frequencyHz, command.amplitude)
                ToneCommand.Off -> synth.noteOff()
                ToneCommand.Hush -> synth.hush()
            }
            asked = true
        }
    }
}
