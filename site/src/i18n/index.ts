// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

// The languages the site is in, and the links every page builds from them.
//
// To add a language: write its words file satisfying Strings and add it to ./words.ts, give it a line in each table
// below (TypeScript names a missing one), add it to the sitemap's locales in astro.config.mjs, write its
// docs/release/privacy-policy.<code>.md and add Google's badge in it as src/assets/badges/google-play-<code>.png
// (site/README.md, "Adding a language"). The pages need no change.
import type { ImageMetadata } from 'astro';
import { extendedLatin, langCodes, words, type Lang } from './words';
import type { Strings } from './types';
import badgeEn from '../assets/badges/google-play-en.png';
import badgeHr from '../assets/badges/google-play-hr.png';
import badgeEs from '../assets/badges/google-play-es.png';
import badgeIt from '../assets/badges/google-play-it.png';
import badgeDe from '../assets/badges/google-play-de.png';
import badgeFr from '../assets/badges/google-play-fr.png';

export type { Strings, FeatureId, Guide, GuideCard } from './types';
export type { Lang } from './words';

export interface Language {
  code: Lang;
  /** The language's own name, as the language menu shows it. */
  name: string;
  /** Open Graph locale. */
  ogLocale: string;
  strings: Strings;
  /** Google's official "Get it on Google Play" badge in this language. */
  badge: ImageMetadata;
  /** Whether its text needs the latin-ext font file (č ć đ š ž), which its pages then preload. */
  extendedLatin: boolean;
}

const names: Record<Lang, string> = {
  en: 'English',
  hr: 'Hrvatski',
  es: 'Español',
  it: 'Italiano',
  de: 'Deutsch',
  fr: 'Français',
};

const ogLocales: Record<Lang, string> = { en: 'en_GB', hr: 'hr_HR', es: 'es_ES', it: 'it_IT', de: 'de_DE', fr: 'fr_FR' };

const badges: Record<Lang, ImageMetadata> = { en: badgeEn, hr: badgeHr, es: badgeEs, it: badgeIt, de: badgeDe, fr: badgeFr };

/** In menu order (./words.ts). The first is the default: its pages have no prefix and it is x-default. */
export const languages: readonly Language[] = langCodes.map((code) => ({
  code,
  name: names[code],
  ogLocale: ogLocales[code],
  strings: words[code],
  badge: badges[code],
  extendedLatin: extendedLatin[code],
}));

export const defaultLang: Lang = 'en';

export function language(code: Lang): Language {
  return languages.find((l) => l.code === code)!;
}

/** The pages each language has. */
export type Page = 'home' | 'privacy' | 'tunes' | 'guide';

/** Site-relative path of a page in a language: '/', '/hr/', '/privacy/', '/hr/privacy/', '/tunes/', '/hr/tunes/', '/guide/', '/hr/guide/'. */
export function pagePath(lang: Lang, page: Page): string {
  const prefix = lang === defaultLang ? '/' : `/${lang}/`;
  return page === 'home' ? prefix : `${prefix}${page}/`;
}

/** getStaticPaths for a page that exists in every language: the default language at the root. */
export function langPaths() {
  return languages.map((l) => ({
    params: { lang: l.code === defaultLang ? undefined : l.code },
    props: { lang: l.code as Lang },
  }));
}

export const PACKAGE_ID = 'hr.bertlab.fluteassistant';

/**
 * Where a Play link sits, so the Play Console can tell which one brought a visit; `llms` is the
 * link in /llms.txt, the one an AI assistant quotes; `guide` the badge under the practice guide; `tunes` the one on the
 * tune library, on phones.
 */
export type Placement = 'header' | 'hero' | 'cta' | 'qr' | 'llms' | 'guide' | 'tunes';

/**
 * The Play listing, tagged with where the visit came from (utm_source=website,
 * utm_campaign=<lang>-<placement>). The tags go twice: as top-level parameters, which the Play
 * Console's acquisition reports read from links to a listing, and encoded in `referrer`, which Play
 * hands to the installed app's Install Referrer. Play ignores what it does not use.
 */
export function playUrl(lang: Lang, placement: Placement): string {
  const url = new URL('https://play.google.com/store/apps/details');
  const tags = { utm_source: 'website', utm_campaign: `${lang}-${placement}` };
  url.searchParams.set('id', PACKAGE_ID);
  url.searchParams.set('hl', lang);
  for (const [key, value] of Object.entries(tags)) url.searchParams.set(key, value);
  url.searchParams.set('referrer', new URLSearchParams(tags).toString());
  return url.toString();
}

export const CONTACT_EMAIL = 'robert.deak@bertlab.hr';
export const PUBLISHER = 'Bertlab d.o.o.';
export const APP_NAME = 'Flute Assistant';
/** Spellings people search for that are not the name; structured data only, never on the page. */
export const APP_ALTERNATE_NAMES = ['Flute Assistent', 'FluteAssistant'];
