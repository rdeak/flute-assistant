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
 * up to 1.7 times this (the tool prints each note's): at [TONE_VOLUME] about 0.82, under full scale; at a volume of 1
 * a few would pass it, so raise the volume only with this lowered.
 */
internal const val TONE_PEAK = 0.6f

/** The amplitude a tone is rendered at for a [volume] in 0..1: the peak of a sine as loud ([TONE_PEAK]). */
internal fun toneAmplitude(volume: Float): Float = TONE_PEAK * volume.coerceIn(0f, 1f)
