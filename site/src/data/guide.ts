// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

// The practice guide's structure (/guide/), the same in every language: a chapter per tab of the app, a card per view
// of a tab, what each card practises and which picture it shows. The words are in src/i18n/guide/<lang>.ts.
// A view of the app that changes takes its card and its picture with it (site/README.md).
import type { FeatureId } from '../i18n/types';

/** A view of the app the guide tells about, in the order the page shows them. */
export const cardIds = [
  'write', 'play', 'listen', 'speed', 'books',
  'ring',
  'which', 'tune', 'howtotune',
  'find', 'hear', 'hold', 'scales', 'pick',
  'chart',
] as const;
export type GuideCardId = (typeof cardIds)[number];

/** What a view practises: the one list every card picks from. */
export const skillIds = ['beat', 'lengths', 'reading', 'ear', 'intune', 'tone', 'fingerings', 'slurs', 'piece', 'memory'] as const;
export type GuideSkill = (typeof skillIds)[number];

/** The chapters, in the app's tab order. */
export const chapters: { id: FeatureId; cards: GuideCardId[] }[] = [
  { id: 'flute', cards: ['write', 'play', 'listen', 'speed', 'books'] },
  { id: 'metronome', cards: ['ring'] },
  { id: 'tuner', cards: ['which', 'tune', 'howtotune'] },
  { id: 'notes', cards: ['find', 'hear', 'hold', 'scales', 'pick'] },
  { id: 'fingers', cards: ['chart'] },
];

/** One to three skills a card, the first the one it is most for. */
export const cardSkills: Record<GuideCardId, GuideSkill[]> = {
  write: ['reading', 'lengths'],
  play: ['ear', 'piece'],
  listen: ['beat', 'lengths', 'slurs'],
  speed: ['beat'],
  books: ['piece'],
  ring: ['beat'],
  which: ['fingerings', 'intune'],
  tune: ['intune', 'tone'],
  howtotune: ['intune'],
  find: ['reading'],
  hear: ['ear', 'reading'],
  hold: ['tone'],
  scales: ['memory', 'fingerings'],
  pick: ['reading'],
  chart: ['fingerings'],
};

/**
 * A card's picture: the app's raw capture of a tab (docs/release/play-listing/captures), or one of the
 * guide's own (src/assets/guide/<lang>/<name>.jpg, from `tools/play-screenshots.sh guide`).
 */
export const cardShot: Record<GuideCardId, { store: FeatureId } | { guide: string }> = {
  write: { store: 'flute' },
  play: { guide: 'play' },
  listen: { guide: 'listen' },
  speed: { guide: 'speed' },
  books: { guide: 'books' },
  ring: { store: 'metronome' },
  which: { guide: 'which' },
  tune: { store: 'tuner' },
  howtotune: { guide: 'howtotune' },
  find: { store: 'notes' },
  hear: { guide: 'hear' },
  hold: { guide: 'hold' },
  scales: { guide: 'scales' },
  pick: { guide: 'pick' },
  chart: { store: 'fingers' },
};

/**
 * The grown-ups' corner after the chapters (the credits, behind a long press on the robot): its picture, one of the
 * guide's own (src/assets/guide/<lang>/credits.jpg, from `tools/play-screenshots.sh guide credits`).
 */
export const cornerShot = 'credits';

/** A practice session's steps, each a card: tune, long notes, hear the piece, play it with the beat, notes, fingers. */
export const routine: GuideCardId[] = ['tune', 'hold', 'play', 'listen', 'find', 'chart'];
