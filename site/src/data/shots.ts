// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

import type { FeatureId } from '../i18n/types';

/** The app's raw capture of each tab (docs/release/play-listing/captures/<lang>/), as tools/play-screenshots.sh names it (no extension). */
export const captureFile: Record<FeatureId, string> = {
  flute: '1-flute',
  metronome: '2-metronome',
  tuner: '3-tuner',
  notes: '4-notes',
  fingers: '5-fingers',
};

/** The emoji each tab is tagged with on the site. */
export const featureEmoji: Record<FeatureId, string> = {
  flute: '🎵',
  metronome: '🥁',
  tuner: '👂',
  notes: '🎼',
  fingers: '🖐️',
};
