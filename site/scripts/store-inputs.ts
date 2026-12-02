// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

// The files the Play listing's pictures are drawn from and their fingerprints, which scripts/store-shots.ts records in
// docs/release/play-listing/store.json and test/store.test.ts compares: a renewed capture fails the test until the
// pictures are drawn again, as changed words do.
import { createHash } from 'node:crypto';
import { existsSync, readFileSync } from 'node:fs';
import { join, relative } from 'node:path';
import { storeFile, storeShots, type StoreShotId } from '../src/data/store.ts';
import { icon, repo, site } from './og-inputs.ts';

export const listing = join(repo, 'docs', 'release', 'play-listing');

/** The start of a file's SHA-256. */
const print = (file: string) => createHash('sha256').update(readFileSync(file)).digest('hex').slice(0, 16);

/**
 * The capture a picture shows in a language. Never another language's: a Croatian listing shows the Croatian app,
 * so a missing capture is an error.
 */
export function storeInput(lang: string, id: StoreShotId): string {
  const shot = storeShots.find((s) => s.id === id);
  if (!shot) throw new Error(`No store picture ${id}`);
  const file =
    'capture' in shot.input
      ? join(listing, 'captures', lang, `${shot.input.capture}.jpg`)
      : join(site, 'src', 'assets', 'guide', lang, `${shot.input.guide}.jpg`);
  if (!existsSync(file)) throw new Error(`No capture for ${id} in ${lang}: ${relative(repo, file)}`);
  return file;
}

/** Each input of a language's pictures (its captures and the icon), by its path in the repository, with the start of its SHA-256. */
export function storeInputPrints(lang: string): Record<string, string> {
  const files = [...storeShots.map((s) => storeInput(lang, s.id)), icon];
  return Object.fromEntries(files.map((file) => [relative(repo, file), print(file)]));
}

/** The pictures drawn for a language (the eight and the feature graphic), by path, with the start of their SHA-256. */
export function storeOutputPrints(lang: string): Record<string, string> {
  const files = [
    ...storeShots.map((s) => join(listing, 'screenshots', lang, `${storeFile(s.id)}.jpg`)),
    join(listing, 'feature-graphic', `${lang}.jpg`),
  ];
  return Object.fromEntries(files.filter(existsSync).map((file) => [relative(repo, file), print(file)]));
}

/** The drawing itself (the pages' layout and the Chrome it runs): a change to either draws the pictures again. */
export function storeScriptPrints(): Record<string, string> {
  const files = [join(site, 'scripts', 'store-shots.ts'), join(site, 'scripts', 'chrome.ts')];
  return Object.fromEntries(files.map((file) => [relative(repo, file), print(file)]));
}
