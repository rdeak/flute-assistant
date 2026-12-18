// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

// The words drawn in the Play listing's pictures, a file per language beside the listing's text
// (docs/release/play-listing/text/<lang>/pictures.json; since 2026-12-18, out of the website's language files, so the
// listing speaks a language before the website does): each picture's caption, the feature graphic's two lines and its
// seven note keys as the app names them. scripts/store-shots.ts draws them; the tests read them.
import { existsSync, readFileSync } from 'node:fs';
import { join, relative } from 'node:path';
import type { StoreShotId } from '../src/data/store.ts';
import { repo } from './og-inputs.ts';

/** The languages the Play listing is in, in the order the listing's docs name them. */
export const LISTING_LANGS = ['en', 'hr', 'de', 'es', 'it', 'fr'] as const;
export type ListingLang = (typeof LISTING_LANGS)[number];

export interface PictureWords {
  /** Each picture's caption, one or two lines. No "free", "best", "new", call to action or emoji (Google Play's rules). */
  captions: Record<StoreShotId, string[]>;
  /** The feature graphic's headline, two lines. */
  graphic: string[];
  /** The graphic's seven note keys, C to B, as the app names them in this language. */
  keys: string[];
}

/** A language's picture words; a language with none is an error, never another language's. */
export function pictureWords(lang: string): PictureWords {
  const file = join(repo, 'docs', 'release', 'play-listing', 'text', lang, 'pictures.json');
  if (!existsSync(file)) throw new Error(`No picture words for ${lang}: ${relative(repo, file)}`);
  return JSON.parse(readFileSync(file, 'utf8')) as PictureWords;
}
