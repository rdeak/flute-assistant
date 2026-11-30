// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio

/**
 * How loud every tone the app plays is, in 0..1: the tuner's reference note, the notes game's
 * notes and the flute's keys and playback. Fixed: the app has no volume control, the phone's
 * buttons do that.
 */
const val TONE_VOLUME = 0.8f

/**
 * How loud a tone is at full volume: the peak of a sine as loud, a comfortable level, about where the metronome's
 * clicks sit. Since the flute's voice is a recording (2026-11-28, `audio/flute/FluteSamples`) a note's own peaks reach
 * up to 1.85 times this, where the tool holds a tongued accent (it prints each recording's): at [TONE_VOLUME] about
 * 0.89, just under [SoftLimiter]'s knee; at a volume of 1
 * a few would pass it, so raise the volume only with this lowered. The two notes of a glide sound together, and their
 * peaks met (D4 to E4 at 1.04, the review of 2026-11-30): the voice goes through [SoftLimiter], whose knee a held note
 * at [TONE_VOLUME] stays under, so only such a meeting is touched.
 */
internal const val TONE_PEAK = 0.6f

/** The amplitude a tone is rendered at for a [volume] in 0..1: the peak of a sine as loud ([TONE_PEAK]). */
internal fun toneAmplitude(volume: Float): Float = TONE_PEAK * volume.coerceIn(0f, 1f)
