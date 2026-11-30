// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

// The files a link-preview card is drawn from (its two pictures and the icon) and their fingerprints, which
// scripts/og-cards.ts records in src/assets/og/cards.json and test/og.test.ts compares: a renewed screenshot or guide
// picture fails the test until the cards are drawn again, as changed words do.
import { createHash } from 'node:crypto';
import { existsSync, readFileSync } from 'node:fs';
import { join, relative } from 'node:path';
import { ogCards, type OgPage } from '../src/data/og.ts';
import { cardShot, type GuideCardId } from '../src/data/guide.ts';
import { storeShotFile } from '../src/data/shots.ts';

export const site = join(import.meta.dirname, '..');
export const repo = join(site, '..');
export const defaultLang = 'en';
export const icon = join(repo, 'docs', 'release', 'play-listing', 'icon-512.png');

/** A guide card's picture in a language, or the English one: a tab's Play screenshot or one of the guide's own. */
export function picture(lang: string, id: GuideCardId): string {
  const shot = cardShot[id];
  const file = (l: string) =>
    'store' in shot
      ? join(repo, 'docs', 'release', 'play-listing', 'screenshots', l, `${storeShotFile[shot.store]}.jpg`)
      : join(site, 'src', 'assets', 'guide', l, `${shot.guide}.jpg`);
  const found = [file(lang), file(defaultLang)].find(existsSync);
  if (!found) throw new Error(`No picture for ${id} in ${lang} or ${defaultLang}`);
  return found;
}

/** Each input of a card, by its path in the repository, with the start of its SHA-256. */
export function inputPrints(lang: string, page: OgPage): Record<string, string> {
  const files = [...ogCards[page].shots.map((id) => picture(lang, id)), icon];
  return Object.fromEntries(
    files.map((file) => [relative(repo, file), createHash('sha256').update(readFileSync(file)).digest('hex').slice(0, 16)]),
  );
}
