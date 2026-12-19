// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import java.util.Random
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

/**
 * Two seconds of a voice gliding from 180 to 260 Hz and back, with a voice's harmonics, over quiet noise, at [rate]: what the
 * listening games must not take for a flute's note.
 */
internal fun glidingVoice(rate: Int): FloatArray {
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
