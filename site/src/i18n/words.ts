// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

// The site's languages and their words, with no picture, so a script or a test run by node alone can import them
// (./index.ts adds each language's name, Open Graph locale and Play badge for the pages). Imports carry `.ts` for node.
import type { Strings } from './types.ts';
import { en } from './en.ts';
import { hr } from './hr.ts';
import { es } from './es.ts';
import { it } from './it.ts';
import { de } from './de.ts';
import { fr } from './fr.ts';

/** In the app's menu order (its flags); the first is the default, whose pages have no prefix. */
export const langCodes = ['en', 'hr', 'es', 'it', 'de', 'fr'] as const;

export type Lang = (typeof langCodes)[number];

export const words: Record<Lang, Strings> = { en, hr, es, it, de, fr };

/**
 * Whether a language's text needs Nunito's latin-ext file, which its pages then preload: only a letter the latin file
 * lacks counts (č ć đ š ž); œ is in both, and the latin file draws it (test/languages.test.ts checks every word).
 */
export const extendedLatin: Record<Lang, boolean> = { en: false, hr: true, es: false, it: false, de: false, fr: false };
