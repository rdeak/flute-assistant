// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

// Every word the site shows, for one language. A new language is a new file that satisfies this
// type (TypeScript names any missing text) plus a line in ./index.ts.

import type { GuideCardId, GuideSkill } from '../data/guide';
import type { StoreShotId } from '../data/store';
import type { HomeCardId } from '../data/home';

export type FeatureId = 'flute' | 'metronome' | 'tuner' | 'notes' | 'fingers';

/** One view of the app in the practice guide: its name and the first three of a card's four parts. */
export interface GuideCard {
  title: string;
  /** What your child does. */
  does: string;
  /** Why it works this way. */
  why: string;
  /** How to use it. */
  how: string;
  shotAlt: string;
}

/**
 * The practice guide (/guide/): how each view of the app helps a child practise. Its structure, the same in every
 * language, is src/data/guide.ts; a card's fourth part, what it practises, is that file's skills named here.
 */
export interface Guide {
  meta: { title: string; description: string };
  /** The page's short name, in the footer and in links to it. */
  nav: string;
  title: string;
  lead: string;
  /** A practice session, step by step; each step links to its card (the cards of `routine` in src/data/guide.ts). */
  routine: { title: string; lead: string; steps: Partial<Record<GuideCardId, string>> };
  /** The small headings of a card's four parts. */
  parts: { does: string; why: string; how: string; practises: string };
  skills: Record<GuideSkill, string>;
  chapters: Record<FeatureId, { title: string; lead: string }>;
  cards: Record<GuideCardId, GuideCard>;
  /**
   * The grown-ups' corner: the credits, behind a long press on the robot. It is no tab's view and not a child's, so it
   * is a section of its own after the chapters, with a pill beside theirs, its own part labels and no skills.
   */
  corner: {
    /** The pill's name and the section's tag. */
    nav: string;
    title: string;
    lead: string;
    /** The one card's heading. */
    card: string;
    parts: { has: string; why: string; how: string };
    has: string;
    why: string;
    how: string;
    shotAlt: string;
    /** After the card, how it goes for the child: a heading, a line, and the link that opens an email to us. */
    feedback: { title: string; text: string; link: string };
  };
  /** At the end of each chapter, the link back to the chapter list at the top. */
  toChapters: string;
  /** Under the last chapter, beside the way to Google Play. */
  cta: { title: string; text: string };
}

export interface Strings {
  meta: { title: string; description: string };
  skipLink: string;
  languageMenu: string;
  /** The small Play button in the header. */
  getApp: string;
  /** What a screen reader calls the header's links (to the guide and the tune library) and the footer's. */
  nav: { main: string; footer: string };
  hero: {
    eyebrow: string;
    title: string;
    lead: string;
    /** The first three are the link-preview cards' chips (src/data/og.ts). */
    chips: string[];
    platform: string;
  };
  badgeAlt: string;
  /**
   * What the Play listing's pictures say to a screen reader on the home page, which shows them (src/data/store.ts, drawn
   * by scripts/store-shots.ts). The words drawn in them are the listing's own since 2026-12-18
   * (docs/release/play-listing/text/<lang>/pictures.json, scripts/listing-words.ts).
   */
  store: {
    /** For screen readers: the caption's words, then what the picture shows. */
    alts: Record<StoreShotId, string>;
    graphicAlt: string;
  };
  /** Each tab's name in the app, in this language. */
  tabs: Record<FeatureId, string>;
  /** How Listen to me works, the home page's first section after the hero: three steps and why. */
  listen: { title: string; steps: { title: string; text: string }[]; why: string };
  /**
   * The other screens, a card each (src/data/home.ts); `more` is each card's link to its card of the guide, `library`
   * the tunes card's link to the tune library. In a card's text, {count} is the library's count ("87 tunes", from the list).
   */
  screens: {
    title: string;
    lead: string;
    more: string;
    library: string;
    cards: Record<HomeCardId, { title: string; text: string }>;
  };
  /** For parents and for flute teachers; the teachers' card links to the guide and shares the page. */
  who: {
    title: string;
    parents: { title: string; points: string[]; guide: string };
    teachers: { title: string; points: string[]; guide: string; share: string; shareText: string; copied: string };
  };
  /** Made for every child: colour-blind children, TalkBack, day and night and sideways. Only what is true today. */
  access: { title: string; items: { icon: string; title: string; text: string }[] };
  /** The grown-up promises as one row of chips, and the way to the privacy policy. */
  promises: { title: string; items: { icon: string; text: string }[]; privacyLink: string };
  /** An answer may mark [[words]] as a link to the tune library, [[words|guide]] to the practice guide (src/i18n/inline.ts). */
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
    /** The page's name, as the header, the footer and the app's credits call it. */
    title: string;
    /** The <title> in search results and link previews: what a family searches for, not the page's name. */
    metaTitle: string;
    /** For search results and link previews; {count} is the count line's "87 tunes" (describeLibrary). */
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
    /** The scales and arpeggios after the tunes (public/scales, src/data/scales.ts): no exam board is ever named. */
    scales: {
      /** The link to the section under the page's lead. */
      jump: string;
      title: string;
      lead: string;
      /** A grade's heading, {n} its number. */
      grade: string;
      scale: string;
      arpeggio: string;
      tongued: string;
      /** After ⌒, which is drawn before it and hidden from screen readers. */
      slurred: string;
      /** A row's range, under its key. */
      octave: string;
      twelfth: string;
      twoOctaves: string;
      /** In a key's name: "G major", "G-dur". */
      major: string;
      minor: string;
      natural: string;
      harmonic: string;
      melodic: string;
      /** Rows of their own (since 2026-12-03): {note} the first note, lower case in Croatian ("cis"). */
      chromatic: string;
      /** {Note} the key's tonic, capitalised ("G", "B"). */
      dominantSeventh: string;
      diminishedSeventh: string;
    };
  };
  guide: Guide;
  /** The banner a visitor whose browser asks for this language sees on another language's page. */
  suggest: { text: string; open: string; dismiss: string };
  notFound: { title: string; text: string; home: string };
  /** For search engines and AI tools: the structured data and llms.txt; `accessibility` the structured data's accessibilitySummary. */
  app: { description: string; features: string[]; accessibility: string };
}
