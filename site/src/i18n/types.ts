// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

// Every word the site shows, for one language. A new language is a new file that satisfies this
// type (TypeScript names any missing text) plus a line in ./index.ts.

export type FeatureId = 'flute' | 'metronome' | 'tuner' | 'notes' | 'fingers';

export interface Feature {
  id: FeatureId;
  /** The tab's name in the app, in this language. */
  name: string;
  title: string;
  text: string;
  points: string[];
  shotAlt: string;
}

export interface Strings {
  meta: { title: string; description: string; ogImageAlt: string };
  skipLink: string;
  languageMenu: string;
  /** The small Play button in the header. */
  getApp: string;
  hero: {
    eyebrow: string;
    title: string;
    lead: string;
    chips: string[];
    platform: string;
    shotAlt: string;
  };
  badgeAlt: string;
  features: { title: string; lead: string; items: Feature[] };
  parents: {
    title: string;
    lead: string;
    items: { icon: string; title: string; text: string }[];
    privacyLink: string;
  };
  teachers: { title: string; text: string; share: string; shareText: string; copied: string };
  faq: { title: string; items: { q: string; a: string }[] };
  cta: { title: string; text: string; qr: string; qrAlt: string };
  footer: {
    madeBy: string;
    contact: string;
    privacy: string;
    home: string;
    playTrademark: string;
    robot: string;
  };
  privacy: { title: string; description: string; back: string };
  /** The tune library page: the tunes in site/public/musicxml, A to Z, filtered by level and length. */
  tunes: {
    title: string;
    description: string;
    lead: string;
    /** How a parent comes back from the app. */
    how: string;
    levelLabel: string;
    lengthLabel: string;
    all: string;
    /** The Length filter's three pills, short to long. */
    lengths: [string, string, string];
    /** For screen readers, {n} the level. */
    levelSpoken: string;
    /** For screen readers, short to long. */
    lengthSpoken: [string, string, string];
    /** The word for tunes in the count, by Intl.PluralRules of the total ("74 tunes"). */
    noun: { one: string; few?: string; other: string };
    /** The same word after "of" in countSome, where a language declines it ("5 od 71 pjesme"). */
    nounOf: { one: string; few?: string; other: string };
    /** {total} and {noun}; {n} the tunes the filters leave. */
    countAll: string;
    countSome: string;
    /** The alphabet's label for screen readers. */
    jump: string;
    /** When no tune fits the filters chosen. */
    empty: string;
  };
  /** The banner a visitor whose browser asks for this language sees on another language's page. */
  suggest: { text: string; open: string; dismiss: string };
  notFound: { title: string; text: string; home: string };
  /** For search engines and AI tools: the structured data and llms.txt. */
  app: { description: string; features: string[] };
}
