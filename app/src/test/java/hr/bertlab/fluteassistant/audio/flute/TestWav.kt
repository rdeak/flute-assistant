// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.flute

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt

/** Writes [samples], one channel at [rate], as a 16-bit WAV [file]: what a test rendered, for the ear. */
internal fun writeWav(file: File, samples: FloatArray, rate: Int) {
    val bytes = ByteBuffer.allocate(44 + 2 * samples.size).order(ByteOrder.LITTLE_ENDIAN)
    bytes.put("RIFF".toByteArray()).putInt(36 + 2 * samples.size).put("WAVE".toByteArray())
    bytes.put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(1).putInt(rate).putInt(rate * 2).putShort(2).putShort(16)
    bytes.put("data".toByteArray()).putInt(2 * samples.size)
    for (v in samples) bytes.putShort((v.coerceIn(-1f, 1f) * 32767).roundToInt().toShort())
    file.writeBytes(bytes.array())
}
