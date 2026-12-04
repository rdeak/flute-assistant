// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

// The Play listing's phone pictures and feature graphic, which scripts/store-shots.ts draws from the app's own captures
// (the user's pick of 2026-12-02: each picture in its own note colour, white words, the phone large, and a round
// magnifier on the one thing that matters; spec docs/superpowers/specs/2026-12-02-store-and-site-refresh-design.md).
// The words are in src/i18n/<lang>.ts (`store`); the home page shows the same pictures.

/** Play's phone picture (9:16), drawn at a third of its size and photographed at device scale 3. */
export const STORE_W = 1080;
export const STORE_H = 1920;
export const STORE_SCALE = 3;
/** The feature graphic. */
export const FG_W = 1024;
export const FG_H = 500;

export type StoreShotId = 'listen' | 'write' | 'tuner' | 'hold' | 'metronome' | 'find' | 'fingers' | 'tunes';

export interface StoreShot {
  id: StoreShotId;
  /** The background: Listen to me's blue, then the note colours C to B (ui/theme/Color.kt), so the row is a rainbow. */
  colour: string;
  /**
   * The capture it shows, 1080 × 1920 with the app's 864-wide screen in the middle: one of the app's raw captures
   * (docs/release/play-listing/captures/<lang>/<capture>.jpg) or one of the guide's own (src/assets/guide/<lang>/<guide>.jpg).
   */
  input: { capture: string } | { guide: string };
  /** What the magnifier shows: a circle of radius r around (x, y) in the capture. */
  lens: { x: number; y: number; r: number };
}

/** In the order Play shows them, Listen to me first; Play takes at most eight. */
export const storeShots: readonly StoreShot[] = [
  { id: 'listen', colour: '#1F5FBF', input: { guide: 'listen' }, lens: { x: 500, y: 925, r: 170 } },
  { id: 'write', colour: '#FF4C4C', input: { capture: '1-flute' }, lens: { x: 720, y: 640, r: 200 } },
  { id: 'tuner', colour: '#E06E00', input: { guide: 'which' }, lens: { x: 541, y: 1132, r: 260 } },
  { id: 'hold', colour: '#B08800', input: { guide: 'hold' }, lens: { x: 537, y: 1270, r: 260 } },
  // The knob and its animal, clear of the tempo figure: a cut figure ("20") would read as another tempo.
  { id: 'metronome', colour: '#00A52C', input: { capture: '2-metronome' }, lens: { x: 790, y: 850, r: 130 } },
  // The game asks a random note, so the magnifier shows what every round has: “That's it!”, the note asked and the flames.
  { id: 'find', colour: '#009E9B', input: { capture: '4-notes' }, lens: { x: 520, y: 520, r: 230 } },
  { id: 'fingers', colour: '#AB6EFF', input: { capture: '5-fingers' }, lens: { x: 533, y: 596, r: 230 } },
  // The shelf with a library tune waiting for its book (2026-12-02, the user's "go ahead" to an eighth picture for MusicXML).
  { id: 'tunes', colour: '#FF39A8', input: { guide: 'books' }, lens: { x: 330, y: 560, r: 200 } },
];

/** The seven note keys on the feature graphic, as the app names them in each language: Croatian says H for B (values-hr note_names_natural). */
export const graphicKeys = {
  en: ['C', 'D', 'E', 'F', 'G', 'A', 'B'],
  hr: ['C', 'D', 'E', 'F', 'G', 'A', 'H'],
};

/** The file name Play's pictures go under, numbered in their order: 1-listen … 8-tunes. */
export function storeFile(id: StoreShotId): string {
  return `${storeShots.findIndex((s) => s.id === id) + 1}-${id}`;
}
