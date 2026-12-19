// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

// The link-preview cards (Open Graph): what WhatsApp, Viber, Facebook or a message shows when a page's address is
// shared. One card a page and a language, 1200 × 630, drawn by scripts/og-cards.ts in the page's own language: the
// app's name, the page's headline, three trust chips and two of the app's pictures on phones. Every word on a card
// comes from the site's strings and every picture is one the guide already shows, so a card says nothing the page
// does not. src/assets/og/cards.json records the words each card was drawn with; test/og.test.ts fails when the
// strings have moved on without the cards.
import type { Strings } from '../i18n/types';
import type { GuideCardId } from './guide';

export const OG_WIDTH = 1200;
export const OG_HEIGHT = 630;

/** The pages with a card of their own; another page (the privacy policy, 404) shares its language's home card. */
export type OgPage = 'home' | 'guide' | 'tunes';
export const ogPages: readonly OgPage[] = ['home', 'guide', 'tunes'];

interface OgCard {
  headline: (t: Strings) => string;
  /** Two of the guide's cards, whose pictures the card shows: the front phone first. */
  shots: readonly [GuideCardId, GuideCardId];
}

export const ogCards: Record<OgPage, OgCard> = {
  // The hero's heading, Listen to me (the hero's picture since 2026-12-02) and a tune written on the staff.
  home: { headline: (t) => t.hero.title, shots: ['listen', 'write'] },
  // Listen to me's stars and Hold's balloon: the two views where a child's own playing is heard.
  guide: { headline: (t) => t.guide.title, shots: ['listen', 'hold'] },
  // The slot drawer's six numbered books, a downloaded tune in the open one, and a tune on the staff.
  tunes: { headline: (t) => t.tunes.metaTitle, shots: ['books', 'write'] },
};

/** The page whose card a page shows. */
export function ogPageOf(page: string | undefined): OgPage {
  return (ogPages as readonly string[]).includes(page ?? '') ? (page as OgPage) : 'home';
}

/** The words on a card: its headline and the hero's first three chips (free, no ads, works offline). */
export function ogText(t: Strings, page: OgPage): { headline: string; chips: string[] } {
  return { headline: ogCards[page].headline(t), chips: t.hero.chips.slice(0, 3) };
}

/** The card's alt text: its headline, then what its front picture shows. */
export function ogAlt(t: Strings, page: OgPage): string {
  const headline = ogCards[page].headline(t);
  return `${headline}. ${t.guide.cards[ogCards[page].shots[0]].shotAlt}`;
}
